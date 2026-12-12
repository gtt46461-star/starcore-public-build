package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import android.content.Context;
import com.ethk3.novaonepro.*;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.DevelopmentScreenR24.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.issue;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.sha;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.tx;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;

/** Only synthetic measurements for SQL selection tests. The replay case measures
 * actual calls to a trained graph. Neither kind of fixture is a prospective result. */
@RunWith(AndroidJUnit4.class)
public final class DevelopmentScreenR24AndroidTest {
    static final String DEV=TrainingEvidenceR24.DEV,MECH="FREQUENCY|FIXED_GRAPH",ENV=sha("test machine");
    static File file()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        return File.createTempFile("screen-r24",".db",app.getCacheDir());
    }
    static void add(SQLiteDatabase db,String who,String key,int start,boolean good,String mechanism,String calendar)
            throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        for(int i=0;i<120;i++){
            out.writeUTF(issue(start+i));out.writeUTF(sha("row"+(start+i)));
            for(int k=0;k<10;k++)out.writeDouble(k==(good?9:0)?.55:.05);
            out.writeByte(9);
        }
        byte[] tape=bytes.toByteArray();
        Score score=new Score(tape,TrainingCasCP12.hex(TrainingCasCP12.sha().digest(tape)));
        tx(db,()->{
            db.execSQL("INSERT INTO "+PLAN+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                    sha(key),who,sha("input"),DEV,mechanism,sha(who),1,score.first,score.last,calendar,POLICY});
            score.insert(db,key,who,DEV,sha(key),sha("model"),11);
            assertEquals(key,value(db,"SELECT artifact FROM "+SCORE+" WHERE artifact='"+key+"'"));
        });
    }
    static void finishTimes(SQLiteDatabase db,String env,long ns){
        Clock clock;long now=100000;
        while((clock=Clock.read(db,env,now))!=null){
            Clock c=clock;long[] times=new long[Math.min(24,120-c.index)];
            Arrays.fill(times,ns);long at=now++;
            tx(db,()->assertTrue(c.save(db,times,"",false,at)));
        }
        tx(db,()->{while(compare(db,200000)){}});
    }
    static void pair(SQLiteDatabase db,int from,String calendar)throws Exception{
        add(db,"weak","loser"+from,from,false,MECH,calendar);finishTimes(db,ENV,50);
        add(db,"strong","peer"+from,from,true,MECH,calendar);finishTimes(db,ENV,25);
    }
    @Test public void multipleLossesRequireTwoDisjointWindowsAndTheSameEnvironment()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            install(db);install(db);pair(db,0,"first");
            assertEquals("1",value(db,"SELECT count(*) FROM "+LOSS));
            assertEquals("0",value(db,"SELECT count(*) FROM "+RETIRE));
            pair(db,119,"overlap");
            assertEquals("2",value(db,"SELECT count(*) FROM "+LOSS));
            assertEquals("0",value(db,"SELECT count(*) FROM "+RETIRE));
            add(db,"weak","third",220,false,MECH,"C");finishTimes(db,ENV,50);
            add(db,"strong","otherFamily",220,true,"LINEAR","C");finishTimes(db,ENV,1);
            add(db,"strong","otherSchedule",220,true,MECH,"C2");finishTimes(db,ENV,1);
            add(db,"strong","otherHost",220,true,MECH,"C");finishTimes(db,sha("B"),1);
            add(db,"strong","slower",220,true,MECH,"C");finishTimes(db,ENV,60);
            assertEquals("2",value(db,"SELECT count(*) FROM "+LOSS));
            add(db,"strong","ready",220,true,MECH,"C");
            assertEquals("0",value(db,"SELECT count(*) FROM "+RETIRE));
            finishTimes(db,ENV,49);
            assertEquals("loser0|third",value(db,"SELECT window1||'|'||window2 FROM "+RETIRE));
            assertEquals("ready",value(db,"SELECT peer FROM "+LOSS+" WHERE loser='third'"));
            Map<String,Object> report=new LinkedHashMap<>();DevelopmentScreenR24.report(db,report);
            assertEquals(1,((List<?>)report.get("screenArchives")).size());
            assertEquals("10",value(db,"SELECT count(*) FROM "+SCORE));
        }
    }
    @Test public void interruptedTimingUsesExactlyFiveFullPassesAndRejectsStaleWrites()throws Exception{
        File f=file();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            install(db);add(db,"unit","original",1,false,MECH,"A");
            Clock first=Clock.read(db,ENV,1);long[] page={1,2,3};
            db.beginTransaction();try{assertTrue(first.save(db,page,"",false,1));}finally{db.endTransaction();}
            assertEquals("0",value(db,"SELECT count(*) FROM "+RUN));
            tx(db,()->{
                assertTrue(first.save(db,page,"",false,1));
                assertFalse(first.save(db,page,"",false,1));
            });
        }
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            assertEquals(3,Clock.read(db,ENV,5).index);
            assertEquals(0,Clock.read(db,sha("new device"),5).index);
            finishTimes(db,ENV,2);
            assertEquals("600",value(db,"SELECT sum(sample_n) FROM "+RUN));
            assertEquals("240",value(db,"SELECT median_ns FROM "+CLOCK));
            assertNull(Clock.read(db,ENV,Long.MAX_VALUE));
            try{db.execSQL("UPDATE "+CLOCK+" SET median_ns=0");fail("completed cost changed");}
            catch(android.database.sqlite.SQLiteException expected){}
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void servingOrderRotatesAndUsesOnlyTheSelectedDevelopmentProduct()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            install(db);
            db.execSQL("CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY,ast TEXT,structural_hash TEXT,state TEXT,created_at INTEGER)");
            db.execSQL("CREATE TABLE research_training_protocol_v2(candidate_id TEXT,protocol_hash TEXT,validation_last TEXT)");
            db.execSQL("CREATE TABLE research_development_receipt_v2(protocol_hash TEXT,receipt_hash TEXT,artifact_hash TEXT)");
            db.execSQL("CREATE TABLE "+RollingLearnerR343.HEAD+"(candidate_id,version_id,through_issue,last_reason,updated_at)");
            db.execSQL("CREATE TABLE "+RollingLearnerR343.VERSION+"(candidate_id,state)");
            db.execSQL("CREATE TABLE "+RollingDutyR24.INDEX+"(candidate,last_offer_at)");
            for(String name:new String[]{"weak","strong","explore"}){
                db.execSQL("INSERT INTO r952_candidate VALUES(?,'AST3:test',?,'ACTIVE',1)",new Object[]{name,sha(name)});
                db.execSQL("INSERT INTO research_training_protocol_v2 VALUES(?,?,?)",new Object[]{name,sha(name),issue(0)});
                db.execSQL("INSERT INTO research_development_receipt_v2 VALUES(?,?,?)",new Object[]{sha(name),sha(name),name});
                add(db,name,name,0,name.equals("strong"),name.equals("explore")?"LINEAR":MECH,"A");
                finishTimes(db,ENV,20);
            }
            List<String[]> list=order(db,8000,issue(140));
            assertEquals(3,list.size());assertEquals("strong",list.get(0)[0]);assertEquals("3",list.get(0)[9]);
            db.execSQL("INSERT INTO "+ROUTE+" VALUES(?,1)",new Object[]{MECH});
            assertEquals("explore",order(db,8001,issue(140)).get(0)[0]);
            db.execSQL("INSERT INTO "+RollingLearnerR343.VERSION+" VALUES('explore','FEATURES')");
            db.execSQL("UPDATE r952_candidate SET state='QUARANTINED' WHERE candidate_id='strong'");
            assertEquals("weak",order(db,8002,issue(140)).get(0)[0]);
            assertEquals(0,order(db,8003,issue(0)).size());
        }
    }
    @Test public void replayRealFrozenGraphAndRejectAChangedFeature()throws Exception{
        String h=sha("inference"),p=sha("protocol"),artifact=sha("fit");
        List<Row> rows=new ArrayList<>();boolean[] present=new boolean[10];Arrays.fill(present,true);
        for(int i=0;i<420;i++){
            double[] v=new double[10];v[i%10]=1;
            rows.add(new Row(issue(i<300?i-420:i-419),sha("feature"+i),v,present,1+i%10));
        }
        Modern shape=new Modern(ModelKind.FIXED_GRAPH,CandidateAstR952.Family.RULE,10,0,0,300,61,issue(0),h,h,h,h,
            new double[0],new double[0],new double[0],new int[0],new double[0],new int[0],new int[0],
            new double[0],Collections.emptyList());
        Dataset data=new Dataset(shape,p,h,Collections.emptyList(),Collections.emptyList(),rows,300);
        State s=start(data);while(!s.complete())assertTrue(step(data,s));
        Model trained=finish(data,s,h);TrainingEvidenceR24.Fit fit=new TrainingEvidenceR24.Fit(data,s,trained);
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            TrainingEvidenceR24.install(db);
            tx(db,()->{
                db.execSQL("CREATE TABLE r952_artifact(artifact_hash,candidate_id,model_payload,payload_hash)");
                db.execSQL("CREATE TABLE "+ResearchTaskQueueR967.TABLE+"(task_id,kind,candidate_id,stream_seq,input_hash,status)");
                db.execSQL("CREATE TABLE research_training_feature_row_cp11(row_index INTEGER,target_issue,actual_number INTEGER,"
                        +"raw_row_hash,feature_payload,feature_hash,source_receipt_hash,role,task_id)");
                db.execSQL("INSERT INTO "+PLAN+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                        p,"candidate",h,DEV,"RULE|FIXED_GRAPH",h,1,fit.score.first,fit.score.last,sha("calendar"),POLICY});
                db.execSQL("INSERT INTO r952_artifact VALUES(?,'candidate',?,?)",
                        new Object[]{artifact,trained.payload(),trained.hash()});
                db.execSQL("INSERT INTO "+ResearchTaskQueueR967.TABLE+" VALUES('task','TRAIN_CANDIDATE','candidate',?,?,'COMPLETED')",
                        new Object[]{p,h});
                fit.commit(db,artifact,"candidate",DEV,p,h,trained.hash(),1);
                for(int i=300;i<420;i++){
                    Row r=rows.get(i);
                    byte[] payload=DevelopmentProductionCP12.encode(r.valuesCopy(),r.presentCopy());
                    String hash=DevelopmentProductionCP12.featureHashCP12("task",p,h,i,"VALIDATION",r.issue,r.actual,
                            h,r.inputHash,payload);
                    db.execSQL("INSERT INTO research_training_feature_row_cp11 VALUES(?,?,?,?,?,?,?,'VALIDATION','task')",
                            new Object[]{i,r.issue,r.actual,r.inputHash,payload,hash,h});
                }
            });
            Clock c=Clock.read(db,ENV,1);
            assertNull(sample(db,c,System.nanoTime()-1));
            long[] first=sample(db,c,Long.MAX_VALUE);
            assertEquals(24,first.length);
            tx(db,()->assertTrue(c.save(db,first,"",false,2)));
            Clock second=Clock.read(db,ENV,2);
            db.execSQL("UPDATE research_training_feature_row_cp11 SET actual_number=1 WHERE row_index=324");
            try{sample(db,second,Long.MAX_VALUE);fail("changed post-cut label");}
            catch(IllegalArgumentException conflict){assertEquals("R24_SCREEN_SOURCE_CHANGED",conflict.getMessage());}
            db.execSQL("UPDATE research_training_feature_row_cp11 SET actual_number=5 WHERE row_index=324");
            for(int page=1;page<25;page++){
                Clock cursor=Clock.read(db,ENV,2000);
                long[] cost=sample(db,cursor,Long.MAX_VALUE);assertEquals(24,cost.length);
                tx(db,()->assertTrue(cursor.save(db,cost,"",false,100)));
            }
            assertEquals("600",value(db,"SELECT sum(sample_n) FROM "+RUN));
            assertEquals("1",value(db,"SELECT count(*) FROM "+CLOCK+" WHERE median_ns>0 AND state='READY'"));
            assertEquals("0",value(db,"SELECT count(*) FROM "+RETIRE));
        }
    }
}
