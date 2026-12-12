package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.DevelopmentProductionCP12.*;
import static org.junit.Assert.*;

/** TP02. Only the preemption, timestamps and input digits are provided by
 * the fixture. Exercise the real claim, feature encoder, CAS and lease yield.
 * Close/reopen is orderly eviction, never evidence for an unobserved kill. */
@RunWith(AndroidJUnit4.class)
public class PreparedTurnsR24AndroidTest {
    static final String QUEUE=ResearchTaskQueueR967.TABLE,TRAIN="TRAIN_CANDIDATE";
    static final String ROWS="research_training_feature_row_cp11";
    static File fresh()throws IOException{
        Context c=ApplicationProvider.getApplicationContext();
        return File.createTempFile("prepared-r24-", ".db",c.getCacheDir());
    }
    static SQLiteDatabase open(File f){return SQLiteDatabase.openOrCreateDatabase(f,null);}
    static AtomSpecCP4 original()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(context.getAssets().open("cp4_atom_registry.jsonl"),"UTF-8"))){
            return AtomSpecCP4.fromAssetLine(r.readLine());
        }
    }
    static void setupQueue(SQLiteDatabase db,int n){
        tx(db,()->{
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
            db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY)");
            db.execSQL("CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY,ast,structural_hash)");
            db.execSQL("CREATE TABLE research_training_protocol_v2(protocol_hash TEXT PRIMARY KEY,candidate_id,"
                    +"input_hash,protocol_json,validation_first,validation_last,train_n,seed,ast_hash,feature_manifest_hash)");
            db.execSQL("CREATE TABLE research_training_input_v2(input_hash TEXT PRIMARY KEY,byte_count,relative_path)");
            ResearchTaskQueueR967.schema(db);TrainingSliceR24.install(db);FeatureProofR24.queue(db);
            DevelopmentProductionCP12.schema(db);
            String input=sha("fixture");
            db.execSQL("INSERT INTO research_training_input_v2 VALUES(?,4096,?)",new Object[]{input,input+TrainingCasCP12.INPUT_SUFFIX});
            for(int i=0;i<n;i++){
                String id="Turn"+i,graph=sha("graph"+id),manifest=sha("features"+id);
                Map<String,Object> data=new TreeMap<>();
                data.put("inputHash",input);data.put("astHash",graph);data.put("manifestHash",manifest);
                String json=StrictCanonicalJson.writeContext(data),seq=sha(json);
                db.execSQL("INSERT INTO r952_candidate VALUES(?,?,?)",new Object[]{id,"fixture",graph});
                db.execSQL("INSERT INTO research_training_protocol_v2 VALUES(?,?,?,?,?,?,1200,1,?,?)",
                        new Object[]{seq,id,input,json,issue(1201),issue(1320),graph,manifest});
                ResearchTaskQueueR967.enqueue(db,TRAIN,id,issue(0),seq,input,"ACTION_"+id);
            }
        });
    }
    static Lease claim(SQLiteDatabase db,long now,boolean prefer){
        Lease[] current=new Lease[1];
        tx(db,()->current[0]=prefer?ResearchTaskQueueR967.claimDevelopmentR24(db,now)
                :ResearchTaskQueueR967.claim(db,TRAIN,now));
        return current[0];
    }
    static FeatureRow feature(Lease l,AtomSpecCP4 atom,int i){
        try(AtomWindowCP4 w=new AtomWindowCP4(RuntimeMemoryGuardR811.algorithmAtomMatrixBudget())){
            w.append(i,i%10);
            AtomEvaluatorCP4.Result a=AtomEvaluatorCP4.evaluate(atom.mathSpec,w,null,i+1);
            assertTrue(a.present);assertEquals(i%10==0?1:0,a.value,0);
            DevelopmentTrainerCP9.Row row=new DevelopmentTrainerCP9.Row(issue(i),sha("raw"+i),
                    new double[]{a.value},new boolean[]{true},1+i%10);
            return FeatureRow.of(l,i,"TRAIN",row,sha("receipt"+i));
        }
    }
    static long count(Map<String,Object> m,String key){return ((Number)m.get(key)).longValue();}
    static long lost(Map<String,Object> m){
        long n=0;for(String key:new String[]{"aborted","evicted","mismatch","replaced","trimmed"})n+=count(m,key);
        return n;
    }
    static void ledger(Map<String,Object> start,int published){
        Map<String,Object> end=inventoryR24();
        assertEquals(published,count(end,"publicationReturned")-count(start,"publicationReturned"));
        assertEquals(0,count(end,"currentlyComputing"));
        assertEquals(count(start,"cached")+count(end,"computed")-count(start,"computed"),
                published+count(end,"cached")+lost(end)-lost(start));
        assertNull(end.get("previousProcessUnverified"));
    }
    private static void run(int n,boolean prefer,boolean restart)throws Exception{
        trimPreparedR24();File f=fresh();SQLiteDatabase db=open(f);
        AtomSpecCP4 atom=original();
        Map<String,Object> start=inventoryR24();
        try{
            setupQueue(db,n);long time=System.currentTimeMillis();
            int writes=0;
            for(int k=0;k<160;k++){
                if(restart&&k==79){
                    ledger(start,writes);trimPreparedR24();db.close();db=open(f);
                }
                SQLiteDatabase store=db;
                long now=time+1000L*(k+1);
                Lease l=claim(db,now,prefer);assertNotNull(l);
                Protocol p=readProtocol(db,l);
                PreparedFeaturePageR77 hit=takePreparedFeaturesR77(l,db.getPath());
                if(hit==null){
                    FeaturePrefix before=readPrefix(db,l,p,p.trainN+120);
                    PreparedFeaturePageR77 page=new PreparedFeaturePageR77(l,db.getPath(),before);
                    assertTrue(page.add(feature(l,atom,before.next)));retainPreparedFeaturesR77(page);
                    tx(db,()->assertTrue(ResearchTaskQueueR967.yield(store,l,l.cursor,"REALTIME_PRIORITY",250)));
                }else{
                    assertTrue(l.generation>hit.originalGeneration);
                    tx(db,()->assertTrue(commitFeaturePage(store,l,p,hit.before,hit.rows,hit.nextHash)));
                    hit.release("PUBLISHED");writes++;
                }
                // Advance the scheduling timestamps only. Do not move a row cursor or lease.
                db.execSQL("UPDATE "+QUEUE+" SET updated_at=?,available_at=? WHERE task_id=? AND status='YIELDED'",
                        new Object[]{now,now+250,l.id});
                assertTrue(hintsR24(db.getPath()).size()<=4);
                ledger(start,writes);
            }
            db.close();db=open(f);
            int total=Integer.parseInt(value(db,"SELECT count(*) FROM "+ROWS));
            int min=Integer.parseInt(value(db,"SELECT min(n) FROM (SELECT t.task_id,count(r.row_index) n FROM "
                    +QUEUE+" t LEFT JOIN "+ROWS+" r ON r.task_id=t.task_id GROUP BY t.task_id)"));
            assertEquals(writes,total);
            assertEquals(!prefer&&n>4?0:restart?79:80,total);
            if(prefer){
                assertTrue(min>0);
                assertEquals("160",value(db,"SELECT max(turn) FROM "+PreparedTurnsR24.SERVICE));
                assertEquals(n,PreparedTurnsR24.waits(db,time+161000).size());
                assertEquals("0",value(db,"SELECT count(*) FROM "+PreparedTurnsR24.SERVICE+" WHERE prefer<>(turn+1)%2"));
            }
            if(!prefer&&n>4)assertEquals(156,count(inventoryR24(),"evicted")-count(start,"evicted"));
            if(restart)assertEquals(1,count(inventoryR24(),"trimmed")-count(start,"trimmed"));
            android.util.Log.i("R24_TP02","tasks="+n+" prefer="+prefer+" restart="+restart+" written="+total+
                    " min="+min+" lost="+(lost(inventoryR24())-lost(start)));
        }finally{trimPreparedR24();db.close();SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void fourReady()throws Exception{run(4,false,false);run(4,true,false);run(4,true,true);}
    @Test public void fiveReady()throws Exception{run(5,false,false);run(5,true,false);run(5,true,true);}
    @Test public void sixteenReady()throws Exception{run(16,false,false);run(16,true,false);run(16,true,true);}

    private static PreparedFeaturePageR77 preempt(SQLiteDatabase db,Lease l)throws Exception{
        Protocol p=readProtocol(db,l);
        PreparedFeaturePageR77 page=new PreparedFeaturePageR77(l,db.getPath(),readPrefix(db,l,p,p.trainN+120));
        assertTrue(page.add(feature(l,original(),0)));
        retainPreparedFeaturesR77(page);
        tx(db,()->assertTrue(ResearchTaskQueueR967.yield(db,l,l.cursor,"REALTIME_PRIORITY",250)));
        return page;
    }
    @Test public void mismatchedOrPriorGenerationCannotPublish()throws Exception{
        for(String mode:new String[]{"INPUT","CURSOR","PATH","GENERATION","ACTION"}){
            File f=fresh();
            try(SQLiteDatabase db=open(f)){
                setupQueue(db,1);Lease first=claim(db,System.currentTimeMillis(),true);
                preempt(db,first);
                if("INPUT".equals(mode)||"ACTION".equals(mode)){
                    // A deliberately corrupted replacement connection identity.
                    db.execSQL("DROP TRIGGER r967_task_identity");
                    db.execSQL("UPDATE "+QUEUE+" SET "+("INPUT".equals(mode)?"input_hash":"authority_ref")+"=?",new Object[]{sha("wrong")});
                }
                if("CURSOR".equals(mode))db.execSQL("UPDATE "+QUEUE+" SET cursor='corrupt'");
                Lease after=claim(db,System.currentTimeMillis()+1000,true);
                assertNotNull(after);
                assertNull(mode,takePreparedFeaturesR77("GENERATION".equals(mode)?first:after,
                        "PATH".equals(mode)?db.getPath()+".other":db.getPath()));
                assertEquals("0",value(db,"SELECT count(*) FROM "+ROWS));
                tx(db,()->{
                    assertFalse(ResearchTaskQueueR967.owns(db,first));
                    assertTrue(ResearchTaskQueueR967.owns(db,after));
                    assertTrue(ResearchTaskQueueR967.yield(db,after,after.cursor,"TEST",0));
                });
            }finally{trimPreparedR24();SQLiteDatabase.deleteDatabase(f);}
        }
    }
    @Test public void terminalPredecessorCannotBeBypassed()throws Exception{
        File f=fresh();
        try(SQLiteDatabase db=open(f)){
            setupQueue(db,1);
            Lease l=claim(db,System.currentTimeMillis(),true);
            preempt(db,l);
            tx(db,()->{
                ResearchTaskQueueR967.enqueue(db,TRAIN,l.candidate,issue(-1),l.sequence,l.inputHash,l.authorityRef);
                Lease parent=ResearchTaskQueueR967.claimDevelopmentR24(db,System.currentTimeMillis()+2000);
                assertNotNull(parent);assertNotEquals(parent.id,l.id);
                assertTrue(ResearchTaskQueueR967.failTerminalCP12(db,parent,"FIXTURE_INCOMPATIBLE"));
            });
            assertNull(claim(db,System.currentTimeMillis()+3000,true));
            assertTrue(PreparedTurnsR24.waits(db,System.currentTimeMillis()+3000).isEmpty());
            assertEquals("0",value(db,"SELECT count(*) FROM "+ROWS));
        }finally{trimPreparedR24();SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void rollbackThenRevalidateNewOwnerAndReadExactlyOneRow()throws Exception{
        File f=fresh();
        try{
            try(SQLiteDatabase db=open(f)){
                setupQueue(db,1);
                Lease first=claim(db,System.currentTimeMillis(),true);
                PreparedFeaturePageR77 prepared=preempt(db,first);
                Lease l=claim(db,System.currentTimeMillis()+1000,true);
                assertSame(prepared,takePreparedFeaturesR77(l,db.getPath()));
                db.execSQL("CREATE TRIGGER fixture_abort BEFORE INSERT ON research_training_feature_cursor_cp12"
                        +" BEGIN SELECT RAISE(ABORT,'fixture cursor fault'); END");
                Protocol p=readProtocol(db,l);
                try{
                    tx(db,()->commitFeaturePage(db,l,p,prepared.before,prepared.rows,prepared.nextHash));
                    fail();
                }catch(android.database.sqlite.SQLiteConstraintException expected){
                    assertTrue(expected.toString(),expected.toString().contains("fixture cursor fault"));
                }
                assertEquals("0",value(db,"SELECT count(*) FROM "+ROWS));
                db.execSQL("DROP TRIGGER fixture_abort");
                retainPreparedFeaturesR77(prepared);
                tx(db,()->assertTrue(ResearchTaskQueueR967.yield(db,l,l.cursor,"FAULT",250)));
                Lease next=claim(db,System.currentTimeMillis()+2000,true);
                assertSame(prepared,takePreparedFeaturesR77(next,db.getPath()));
                tx(db,()->assertTrue(commitFeaturePage(db,next,p,prepared.before,prepared.rows,prepared.nextHash)));
                prepared.release("PUBLISHED");
                tx(db,()->{assertFalse(ResearchTaskQueueR967.owns(db,next));assertFalse(ResearchTaskQueueR967.owns(db,l));});
            }
            try(SQLiteDatabase r=open(f)){
                assertEquals("1",value(r,"SELECT count(*) FROM "+ROWS));
                assertEquals("1",value(r,"SELECT next_index FROM research_training_feature_cursor_cp12"));
                assertEquals("ok",value(r,"PRAGMA quick_check"));
            }
        }finally{trimPreparedR24();SQLiteDatabase.deleteDatabase(f);}
    }
}
