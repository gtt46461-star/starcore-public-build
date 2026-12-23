package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.TAG;

@RunWith(AndroidJUnit4.class)
public final class DraftReadR24AndroidTest {
    private static final String LOOP=RuntimeR27.LOOP,ID=StatsR27.sha256("publication"),DATA=StatsR27.sha256("data");
    private static final long RNG=-8765432100987654321L;
    private static PolicySpecR27 example(){
        return BoardProgramR24.policy(PolicyAstR27.leaf(BoardInteractionR24.OP,TAG,TAG|1),
                IdeaFamilyR27.meta("I07","GENERATE",3,412,"交互"));
    }
    private static String document(int phase){
        var text=new StringBuilder();
        for(int n=0;n<8200;n++)text.append("阶");
        var seed=example();
        var doc=new LinkedHashMap<String,Object>();
        doc.put("generation",3L);doc.put("step",(long)phase);doc.put("rng",RNG);doc.put("datasetHash",DATA);
        doc.put("history",Arrays.asList(text.toString(),Collections.singletonMap("pending","not a list")));
        List<Map<String,Object>> pending=new ArrayList<>();
        for(int i=0;i<3;i++){
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("spec",i==1?null:seed.fullJson());
            row.put("state",phase==3?"NEW":i==0?"BORN":i==1?"REJECTED":"DUPLICATE_BEHAVIOR");
            row.put("unused",Arrays.asList(1,2,3));pending.add(row);
        }
        doc.put("pending",pending);
        return JsonR27.writeCursorR24(doc);
    }
    private static String setup(SQLiteDatabase db,int step,String body)throws Exception{
        db.execSQL("CREATE TABLE r27_evolution_cursor(loop TEXT PRIMARY KEY,generation INTEGER,step INTEGER,dataset_hash TEXT,rng_state INTEGER,snapshot TEXT,updated_at INTEGER)");
        db.execSQL("CREATE TABLE r31_evolution_publication(publication_id TEXT PRIMARY KEY,loop TEXT,generation INTEGER,step INTEGER,dataset_hash TEXT,rng_state INTEGER,state TEXT,snapshot_bytes INTEGER,snapshot_hash TEXT)");
        db.execSQL("CREATE TABLE r31_evolution_value(publication_id TEXT,op_seq INTEGER,arg_index INTEGER,chunk_seq INTEGER,payload BLOB,chunk_hash TEXT)");
        db.execSQL("INSERT INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",new Object[]{LOOP,3,step,DATA,RNG,EvolutionPublicationStoreR31.SNAPSHOT_PREFIX+ID,12345L});
        byte[] b=body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        db.execSQL("INSERT INTO r31_evolution_publication VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{ID,LOOP,3,step,DATA,RNG,"COMPLETE",b.length,StatsR27.sha256(body)});
        for(int at=0;at<b.length;at+=8192){
            byte[] part=Arrays.copyOfRange(b,at,Math.min(at+8192,b.length));
            StringBuilder h=new StringBuilder();
            for(byte v:java.security.MessageDigest.getInstance("SHA-256").digest(part))
                h.append(Character.forDigit((v>>>4)&15,16)).append(Character.forDigit(v&15,16));
            db.execSQL("INSERT INTO r31_evolution_value VALUES(?,-1,0,?,?,?)",new Object[]{ID,at/8192,part,h.toString()});
        }
        return EvolutionPublicationStoreR31.CursorState.capture(db,LOOP).hash();
    }
    public static void installSavedProposals(SQLiteDatabase db)throws Exception{
        setup(db,3,document(3));
    }
    private static DraftReadR24 read(SQLiteDatabase db,String owner,int phase,DraftReadR24 prior){
        return DraftReadR24.read(db,owner,DATA,3,phase,12345L,prior,()->{}).decode(()->{});
    }
    @Test public void committedCursorWithoutLiveOwnerShowsProposalsBeforeScores()throws Exception{
        for(int phase=3;phase<=4;phase++)try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String key=setup(db,phase,document(phase));
            var r=read(db,key,phase,null);
            assertEquals(3,r.batch.slots);assertEquals(2,r.batch.candidates);assertEquals(2,r.batch.joint);
            assertEquals(phase==4?1:0,r.batch.bornJoint);
            assertEquals(1,r.batch.families);assertEquals(1,r.batch.empty);assertEquals(0,r.invalid);
            assertEquals(2,r.proposals.size());
            assertEquals(1,r.joint.ideas);assertEquals(1,r.all.strategies);assertEquals(1,r.all.programs);
            var first=r.proposals.get(0);
            assertEquals(example().policyHash(),first.policy);assertEquals(example().ast.toString(),first.expression);
            assertTrue(first.title().contains("十位联选"));assertFalse(first.method.isEmpty());
            assertEquals(phase==3?"待校验":"重复",r.proposals.get(1).state);
            assertEquals(3,r.proposals.get(1).slot);
            assertSame(r,read(db,key,phase,r));
        }
    }
    @Test public void mixedCursorAndPartialOrSubstitutedManifestCannotReusePage()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String k=setup(db,3,document(3));var page=read(db,k,3,null);
            assertThrows(IllegalStateException.class,()->read(db,k,4,page));
            assertThrows(IllegalStateException.class,()->read(db,StatsR27.sha256("stale"),3,page));
            db.execSQL("UPDATE r31_evolution_publication SET state='PREPARING'");
            assertThrows(IllegalStateException.class,()->read(db,k,3,page));
            db.execSQL("UPDATE r31_evolution_publication SET state='COMPLETE',rng_state=8");
            assertThrows(IllegalStateException.class,()->read(db,k,3,page));
            db.execSQL("UPDATE r31_evolution_publication SET rng_state=?,snapshot_hash=?",new Object[]{RNG,StatsR27.sha256("other")});
            assertThrows(IllegalStateException.class,()->read(db,k,3,page));
        }
    }
    @Test public void cancellationAndCorruptChunksAreNotEmptyLists()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String k=setup(db,3,document(3));
            var calls=new AtomicInteger();
            assertThrows(CancellationException.class,()->DraftReadR24.read(db,k,DATA,3,3,12345L,null,()->{
                if(calls.incrementAndGet()==3)throw new CancellationException();
            }));
            var input=DraftReadR24.read(db,k,DATA,3,3,12345L,null,()->{});
            calls.set(0);
            assertThrows(CancellationException.class,()->input.decode(()->{
                if(calls.incrementAndGet()==5)throw new CancellationException();
            }));
            db.execSQL("UPDATE r31_evolution_value SET payload=zeroblob(8192) WHERE chunk_seq=1");
            assertThrows(IllegalStateException.class,()->read(db,k,3,null));
        }
    }
    @Test public void validDigestWrongBodyOrDuplicateListDoesNotCount()throws Exception{
        String s=document(3);
        for(String changed:Arrays.asList(document(4),s.replace(DATA,ID),s.replace(Long.toString(RNG),"1"),
                s.substring(0,s.length()-1)+",\"pending\":[]}")){
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                String k=setup(db,3,changed);
                assertThrows(IllegalStateException.class,()->read(db,k,3,null));
            }
        }
    }
}
