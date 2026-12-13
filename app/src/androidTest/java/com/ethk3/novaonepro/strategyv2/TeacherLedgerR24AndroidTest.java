package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.LegacyTeacherOwnerR26;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyIdentityR26.sha256;
import static com.ethk3.novaonepro.strategyv2.TeacherLedgerR24.*;

/** Real SHA-256 pinned archive bytes on controlled inputs. The job never writes
 * an official or independent-future result. */
@RunWith(AndroidJUnit4.class)
public final class TeacherLedgerR24AndroidTest {
    private static Context app(){return ApplicationProvider.getApplicationContext();}

    private static void tx(SQLiteDatabase db,Runnable job) {
        db.beginTransaction();
        try{job.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    private static void reject(Runnable job,String reason) {
        try{job.run();fail(reason);}
        catch(RuntimeException e){assertTrue(e.toString(),e.toString().contains(reason));}
    }

    private static String one(SQLiteDatabase db,String sql) {
        try(Cursor c=db.rawQuery(sql,null)) {
            assertTrue(sql,c.moveToFirst());
            String value=c.getString(0);
            assertFalse(c.moveToNext());
            return value;
        }
    }

    static Map<String,Object> captured(SQLiteDatabase db) {
        ReportSnapshotR30.Query q=new ReportSnapshotR30.Query(ReportSnapshotR30.metadata(db),new ArrayList<>());
        TeacherReportR24.register(q);
        Map<String,Object> inputs=new LinkedHashMap<>();
        try(Cursor c=db.rawQuery(q.sql(),null)) {
            assertTrue(c.moveToFirst());
            for(int i=0;i<q.cells.size();i++) inputs.put(q.cells.get(i).key,c.isNull(i)?null:c.getString(i));
            assertFalse(c.moveToNext());
        }
        return TeacherReportR24.describe(inputs);
    }

    private static Source publish(SQLiteDatabase db) {
        assertNull(captured(db).get("bound"));
        Source original=LegacyTeacherOwnerR26.originalR24(app());
        install(db);
        install(db);
        for(String sql:RuntimeSchemaR26.DDL)
            if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_checkpoint_receipt("))db.execSQL(sql);
        assertNull(boundSource(db,original.binding));
        tx(db,()->original.publish(db,1L));
        assertTrue(original.matches(db));
        assertNull(boundSource(db,original.binding));
        LegacyTeacherOwnerR26.register(app());
        tx(db,()->original.confirm(db,FamilyRegistryR26.legacyBinding(),2L));
        tx(db,()->{original.publish(db,3L);original.confirm(db,FamilyRegistryR26.legacyBinding(),4L);});
        assertEquals(original.id,boundSource(db,original.binding));
        return original;
    }

    @Test public void originalAssetAndCommittedConsumerMustAgree() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)) {
            Source s=publish(db);
            Map<String,Object> captured=captured(db);
            assertEquals(Boolean.TRUE,captured.get("bound"));
            assertNull(captured.get("distilled"));
            assertFalse(JsonR27.write(captured).contains(s.weights));
            assertFalse(JsonR27.write(captured).contains(s.program));
            assertEquals(1,Integer.parseInt(one(db,"SELECT count(*) FROM "+SOURCE)));
            assertEquals(1,Integer.parseInt(one(db,"SELECT count(*) FROM "+BIND)));
            for(String key:s.binding.keySet()) {
                Map<String,String> changed=new TreeMap<>(s.binding);
                changed.put(key,sha256("not original"));
                assertNull(boundSource(db,changed));
                reject(()->new Source(changed,s.program,s.weights,s.trained,s.at),"R24_TEACHER_");
                reject(()->tx(db,()->s.confirm(db,changed,4L)),"BIND_TX");
            }
            reject(()->new Source(s.binding,s.program+" ",s.weights,s.trained,s.at),"ORIGINAL_PROGRAM");
            reject(()->new Source(s.binding,s.program,s.weights+" ",s.trained,s.at),"ORIGINAL_WEIGHTS");
            reject(()->new Source(s.binding,s.program,s.weights,s.trained,s.at+1),"TRAINING_CUTOFF");
            reject(()->new Source(s.binding,s.program,s.weights,"202609041422",s.at),"TRAINING_CUTOFF");
            for(String table:Arrays.asList(SOURCE,BIND)) {
                reject(()->db.execSQL("INSERT OR REPLACE INTO "+table+" SELECT * FROM "+table),"TEACHER_DUPLICATE");
                reject(()->db.execSQL("UPDATE "+table+" SET created=9"),"TEACHER_IMMUTABLE");
                reject(()->db.execSQL("DELETE FROM "+table),"TEACHER_ORIGINAL_REQUIRED");
            }
            // Damaged pre-existing database, so verify bytes independently of its triggers.
            db.execSQL("DROP TRIGGER "+SOURCE+"_fixed");
            db.execSQL("UPDATE "+SOURCE+" SET domain='UNRELATED_TARGET_ROLE'");
            assertNull(boundSource(db,s.binding));
            assertNull(captured(db).get("bound"));
            db.execSQL("UPDATE "+SOURCE+" SET domain=?, program=program||' '",new Object[]{DOMAIN});
            assertNull(boundSource(db,s.binding));
            assertFalse(s.matches(db));
            assertNull(captured(db).get("bound"));
            reject(()->tx(db,()->s.publish(db,5L)),"PUBLICATION_DRIFT");
        }
    }

    private static FoundryCampaignR26.Snapshot inputs() {
        int count=45;
        FoundryCampaignR26.Snapshot s=new FoundryCampaignR26.Snapshot();
        s.issues=new long[count];
        s.opened=new long[count];
        s.available=new long[count];
        s.draws=new int[count][10];
        s.ordinal=new long[count];
        for(int i=0;i<count;i++) {
            s.issues[i]=202610270001L+i;
            s.opened[i]=1793059200000L+60000L*i;
            s.available[i]=s.opened[i]+1L;
            s.ordinal[i]=i+1;
            for(int p=0;p<10;p++)s.draws[i][p]=(i+p)%10+1;
        }
        s.through=count;
        return s;
    }

    private static Map<String,Object> audit(FoundryCampaignR26.Snapshot s,int i) {
        LegacyTeacherOwnerR26.enter(s.issues,s.opened,s.available,s.draws,i);
        try{return LegacyTeacherOwnerR26.auditCurrentFrame();}
        finally{LegacyTeacherOwnerR26.leave();}
    }

    @Test public void teacherInputRespectsAvailabilityGapAndFutureSuffix() {
        LegacyTeacherOwnerR26.register(app());
        FoundryCampaignR26.Snapshot s=inputs();
        String none="INSUFFICIENT_CAUSAL_INPUT";
        assertEquals(none,audit(s,23).get("availability"));
        Map<String,Object> proof=audit(s,40);
        assertEquals("ORIGINAL_VM_EXECUTED",proof.get("availability"));
        s.draws[40]=s.draws[41].clone();
        s.draws[44]=s.draws[1].clone();
        assertEquals(proof,audit(s,40));
        s.available[39]=s.opened[40]-5000;
        assertEquals(none,audit(s,40).get("availability"));
        s.available[39]--;
        assertEquals(proof,audit(s,40));
        s.available[39]=s.opened[39]-1;
        assertEquals(none,audit(s,40).get("availability"));
        s=inputs();
        s.issues[40]++;
        assertEquals(none,audit(s,40).get("availability"));
        s=inputs();
        s.issues[35]--;
        assertEquals(none,audit(s,40).get("availability"));
        s=inputs();
        for(int i=0;i<s.issues.length;i++)s.issues[i]=202609040001L+i;
        assertEquals(none,audit(s,40).get("availability"));
        s=inputs();
        long shift=s.opened[40]-(STATE_AT+5000);
        for(int i=0;i<s.issues.length;i++){s.opened[i]-=shift;s.available[i]-=shift;}
        assertEquals(none,audit(s,40).get("availability"));
    }

    private static ModelLiveSU2 createLive(ModelGenomeSU2 g,byte[] restored)throws IOException {
        ModelLiveSU2.Hub hub=new ModelLiveSU2.Hub();
        ModelLiveSU2 live=new ModelLiveSU2(g,hub,ModelLiveLoopSU2.START_META,
                ModelLiveLoopSU2.WINDOW,ModelLiveLoopSU2.REFIT,restored!=null);
        if(restored!=null)try(DataInputStream in=new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(restored)))) {
            hub.readInto(in);
            live.readInto(in);
            assertEquals(-1,in.read());
        }
        return live;
    }

    private static byte[] step(ModelLiveSU2 live,FoundryCampaignR26.Snapshot s,int index,Batch batch)throws IOException {
        assertEquals(index,live.hub.t);
        LegacyTeacherOwnerR26.enter(s.issues,s.opened,s.available,s.draws,index);
        try {
            long started=System.nanoTime();
            ModelLiveSU2.Decision decision=live.decide();
            if(batch!=null)batch.predict(live,decision,live.pendingTable(live.hub.t),s,index,
                    started,System.nanoTime()-started);
            live.settle(s.draws[index]);
            live.hub.update(s.draws[index]);
            if(batch==null)return null;
            byte[] checkpoint=FoundryCampaignR26.encode(live.hub,live);
            assertEquals(index==24,batch.encoded(s.draws[index]));
            return checkpoint;
        } finally{LegacyTeacherOwnerR26.leave();}
    }

    private static String save(SQLiteDatabase db,Batch batch,int through,String state,boolean rollback) {
        String hash=sha256("STARCORE_CHECKPOINT_R26_V1|"+batch.policy+"|"+batch.campaign+"|"+batch.parent+
                "|"+through+"|"+state);
        reject(()->tx(db,()->batch.seal(db,hash,through,5L)),"CHECKPOINT_ORPHAN");
        db.beginTransaction();
        try {
            db.execSQL("INSERT INTO r26_checkpoint_receipt VALUES(?,?,?,?,?,?,'EXPOSED_HISTORY',?)",
                    new Object[]{hash,batch.policy,batch.campaign,batch.parent,through,state,5L});
            batch.seal(db,hash,through,5L);
            if(!rollback)db.setTransactionSuccessful();
        } finally {db.endTransaction();}
        return hash;
    }

    private static String stateHash(byte[] bytes){return sha256(Base64.getEncoder().encodeToString(bytes));}
    private static void close(ModelLiveSU2 live){
        for(OnlineModelsSU2.Model student:live.hub.models.values())((DistillationFamilyR26)student).close();
    }

    @Test public void tenPositionsAndRestoredDecisionRequireActualSealedSteps()throws Exception {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)) {
            Source source=publish(db);
            FoundryCampaignR26.Snapshot data=inputs();
            String key=stateHash(data.encode()),campaign=sha256("fixture");
            ModelGenomeSU2 g=FamilyRegistryR26.genome("F23").bindBirth(key,123L);
            ModelLiveSU2 live=createLive(g,null);
            for(int i=0;i<24;i++)step(live,data,i,null);

            String parent,state;
            byte[] checkpoint;
            try(Batch first=Batch.open(db,source.id,campaign,key,g.key(),"","",24,live)) {
                checkpoint=step(live,data,24,first);
                state=stateHash(checkpoint);
                save(db,first,25,state,true);
                assertEquals("0",one(db,"SELECT count(*) FROM "+UPDATE));
                parent=save(db,first,25,state,false);
                assertEquals("1",one(db,"SELECT count(*) FROM "+UPDATE));
                assertEquals("0",one(db,"SELECT count(*) FROM "+USE));
            } finally{close(live);}
            Map<String,Object> trained=captured(db);
            assertEquals(String.valueOf(trained.get("reason")),Boolean.TRUE,trained.get("distilled"));
            assertNull(trained.get("restoredInference"));
            Map<?,?> update=(Map<?,?>)JsonR27.parse(one(db,"SELECT payload FROM "+UPDATE));
            // Independent hard-label training starts with exactly the same
            // prefix. Its step 25 must reproduce the measured control bit for bit.
            try(DistillationFamilyR26 hard=new DistillationFamilyR26(new DistillationFamilyR26.Teacher(){
                public String identity(){return "SYNTHETIC_HARD_LABEL_CONTROL";}
                public double[][] marginal(){return null;}
            })) {
                for(int i=0;i<=24;i++)hard.update(data.draws[i]);
                float[][] prediction=new float[10][10];
                hard.predict(prediction,new float[hard.stateWidth()]);
                List<?> expected=(List<?>)update.get("nextWithHardLabelOnly");
                for(int p=0;p<10;p++)for(int n=0;n<10;n++)
                    assertEquals(prediction[p][n],JsonR27.num(((List<?>)expected.get(p)).get(n)),0);
            }
            List<?> seen=(List<?>)update.get("positions");
            assertEquals(10,seen.size());
            for(int i=0;i<10;i++) {
                Map<?,?> row=(Map<?,?>)seen.get(i);
                assertEquals(i+1,JsonR27.num(row.get("position")),0);
                assertEquals(10,((List<?>)row.get("gradient")).size());
                assertTrue(JsonR27.num(row.get("gradientNorm"))>0);
                assertTrue(JsonR27.num(row.get("weightDeltaNorm"))>0);
                assertTrue(JsonR27.num(row.get("teacherShiftFromHardTarget"))>0);
                assertNotEquals(row.get("preWeights"),row.get("postWeights"));
            }
            assertTrue(JsonR27.num(update.get("jointLossBefore"))>JsonR27.num(update.get("jointLossAfter")));
            ModelLiveSU2 read=createLive(g,checkpoint);
            try(Batch next=Batch.open(db,source.id,campaign,key,g.key(),parent,state,25,read)) {
                byte[] after=step(read,data,25,next);
                save(db,next,26,stateHash(after),true);
                assertEquals("0",one(db,"SELECT count(*) FROM "+USE));
                save(db,next,26,stateHash(after),false);
            } finally{close(read);}
            assertEquals("1",one(db,"SELECT count(*) FROM "+UPDATE+" u JOIN "+USE+" c ON c.id=u.id AND "+
                    "c.model=u.after_model AND c.checkpoint=u.checkpoint AND c.target=u.target+1"));
            Map<?,?> inference=(Map<?,?>)JsonR27.parse(one(db,"SELECT payload FROM "+USE));
            List<?> control=(List<?>)inference.get("maxAbsDeltaWithoutUpdateByPosition");
            assertEquals(10,control.size());
            for(Object delta:control)assertTrue(JsonR27.num(delta)>0);
            assertEquals(state,inference.get("restoredState"));
            assertEquals(10,((List<?>)inference.get("pooled")).size());
            Map<String,Object> proof=captured(db);
            assertEquals(String.valueOf(proof.get("reason")),Boolean.TRUE,proof.get("restoredInference"));
            assertEquals(10,proof.get("positionsChangedAfterUpdate"));
            assertEquals(10,proof.get("positionsChangedByTeacher"));
            assertNull(proof.get("independentPerformance"));
            db.execSQL("UPDATE r26_checkpoint_receipt SET parent_hash='orphaned' WHERE through_sample=26");
            assertNull(captured(db).get("restoredInference"));
            db.execSQL("DELETE FROM r26_checkpoint_receipt");
            assertNull(captured(db).get("distilled"));
        }
    }
}
