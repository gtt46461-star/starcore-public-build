package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import android.content.Context;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.DatabaseCoordinator.CommitOutcome;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import static com.ethk3.novaonepro.r952.TrainingPagesR24.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Only temporary SQLite files. No live outbox, draw, or formal action. */
@RunWith(AndroidJUnit4.class)
public final class TrainingPagesR24AndroidTest {
    private static final String ISSUE="202610020017", TRAIN="TRAIN_CANDIDATE";
    private static final String TASK=ResearchTaskQueueR967.TABLE;
    private static final String HASH=V51ChecksumEngine.sha256("R342 development fixture");
    private static DevelopmentTrainerCP9.Dataset fixture(){
        int n=300;
        String hash=V51ChecksumEngine.sha256("R342 development fixture");
        List<DevelopmentTrainerCP9.Row> rows=new ArrayList<>();
        String issue="202611250001";
        for(int i=0;i<n+120;i++){
            if(i==n)issue=TargetIssueResolver.next(issue).targetIssue;
            rows.add(new DevelopmentTrainerCP9.Row(issue,V51ChecksumEngine.sha256(issue),
                    new double[]{(i%20)/20.0}, new boolean[]{true},1+i%10));
            if(i+1<n+120)issue=TargetIssueResolver.next(issue).targetIssue;
        }
        CandidateCompilerR952.Modern shape=new CandidateCompilerR952.Modern(
                CandidateCompilerR952.ModelKind.SOFTMAX_LINEAR,CandidateAstR952.Family.LINEAR,
                2,1,0,n,61L,issue,hash,hash,hash,hash,
                new double[]{0},new double[]{1},new double[30],new int[0],new double[0],
                new int[0],new int[0],new double[0],Collections.emptyList());
        DevelopmentTrainerCP9.Dataset data=new DevelopmentTrainerCP9.Dataset(shape,hash,hash,
                Collections.singletonList("n0"),Collections.singletonList("MASK"),rows,n);
        return data;
    }
    private static long read(SQLiteDatabase db,String sql,String task){
        try(Cursor c=db.rawQuery(sql,new String[]{task})){
            assertTrue(c.moveToFirst());long value=c.getLong(0);assertFalse(c.moveToNext());return value;
        }
    }
    private static CommitOutcome external(SQLiteDatabase db,Page p){
        try{return DatabaseCoordinator.readPageR24(db,p.op,p.id);}
        catch(IllegalStateException unavailable){
            if(db.isOpen())throw unavailable;
            return CommitOutcome.UNKNOWN;
        }
    }
    /** No write was offered to the coordinator. Do not coerce this into a rollback. */
    private static final class Unsubmitted extends IllegalStateException
            implements com.ethk3.novaonepro.strategyv2.FailureDispositionR31.ClassifiedFailure {
        Unsubmitted(Throwable cause){super(cause);}
        public String failureCategory(){return "DEPENDENCY";}
        public String operation(){return NUMERICAL;}
        public String phase(){return "BEFORE_SUBMISSION";}
        public String commitOutcomeName(){return "NOT_SUBMITTED";}
    }
    private static Throwable writerFailure(String kind,Throwable cause){
        if("NONE".equals(kind))return null;
        if("NOT_SUBMITTED".equals(kind))return new Unsubmitted(cause);
        boolean hard=kind.equals("BUG")||kind.equals("INTEGRITY");
        return new DatabaseCoordinator.WriteRejectedR31(hard?kind:"DEPENDENCY",NUMERICAL,"BODY",
                hard?CommitOutcome.ROLLED_BACK:CommitOutcome.valueOf(kind),cause);
    }
    @Test public void nestedFailuresReachTrainingCallerWithoutRetryingHardErrors(){
        String[] outer={"NOT_SUBMITTED","ROLLED_BACK","COMMITTED","COMMITTED_DIAGNOSTIC_FAILED","UNKNOWN"};
        String[] inner={"NONE","INTEGRITY","BUG","NOT_SUBMITTED","ROLLED_BACK","COMMITTED",
                "COMMITTED_DIAGNOSTIC_FAILED","UNKNOWN"};
        Map<String,String> direct=new HashMap<>();
        for(String a:outer)for(String b:inner){
            Throwable fault=writerFailure(a,writerFailure(b,null));
            String why=TrainingInfrastructurePolicyR343.reason(fault);
            String key=a+"|"+b;
            assertNull(direct.put(key,why));
            System.out.println("R24_FAILURE_POLICY "+key+"|"+why+"|"+(fault.getCause()==null?1:2));
        }
        assertEquals(40,direct.size());
        // Independently construct new cause chains in the other order and pass
        // them through the training caller, including its own fallback rules.
        for(String b:inner)for(String a:outer){
            Throwable fault=writerFailure(a,writerFailure(b,null));
            String why=ResearchTrainingHookRegistryR952.infrastructureWaitReasonCP12(fault);
            int depth=0;
            for(Throwable p=fault;p!=null;p=p.getCause())depth++;
            String key=a+"|"+b;
            boolean hard=b.equals("BUG")||b.equals("INTEGRITY");
            assertEquals(key,hard,why.isEmpty());
            assertEquals(key,direct.remove(key),why);
            System.out.println("R24_FAILURE_CALLER "+key+"|"+why+"|"+depth);
        }
        assertTrue(direct.isEmpty());
    }

    @Test public void independentReceiptAndActualCheckpointAll45()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("receipt-matrix",".db",context.getCacheDir());
        Set<String> seen=new HashSet<>();
        int resumes=0,acks=0,holds=0,quarantined=0;
        DevelopmentTrainerCP9.Dataset data=fixture();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            db.beginTransaction();
            try{
                ResearchTaskQueueR967.schema(db);
                install(db);install(db);
                db.execSQL("CREATE TABLE research_task_checkpoint_v2(task_id TEXT PRIMARY KEY,input_hash TEXT,"
                        +"lease_generation INTEGER,payload_hash TEXT,partial_payload BLOB)");
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            int number=0;
            for(String vector:cells()){
                String[] f=vector.split("[|]");
                assertTrue(seen.add(f[0]+"|"+f[1]+"|"+f[2]));
                String candidate="TEST_R24_"+(++number);
                String task;Page p;
                db.beginTransaction();
                try{
                    task=ResearchTaskQueueR967.enqueue(db,TRAIN,candidate,ISSUE,HASH,HASH,"R24-FIXTURE-ACTION");
                    ResearchTaskQueueR967.pin(db,task,"draws",ISSUE);
                    Lease previous=ResearchTaskQueueR967.claimFor(db,TRAIN,candidate,System.currentTimeMillis());
                    assertNotNull(previous);
                    p=new Page(previous,NUMERICAL,1,"STEP|1",V51ChecksumEngine.sha256(task));
                    p.insert(db,previous);
                    if("COMMITTED".equals(f[1]))db.execSQL("INSERT INTO r31_commit_receipt VALUES(?,?,?,?,?,?,?,?,?,?)",
                            new Object[]{p.id.commitKey,p.id.payloadHash,p.op,task,previous.owner,previous.generation,HASH,1,ABI,1});
                    if("MATCH".equals(f[2])){
                        db.execSQL("INSERT INTO research_task_checkpoint_v2 VALUES(?,?,?,?,?)",
                                new Object[]{task,HASH,previous.generation,p.output,null});
                        p.applied(db);
                    }else if("OTHER".equals(f[2])){
                        db.execSQL("INSERT INTO r24_training_applied VALUES(?,?,?,?,?,?)",
                                new Object[]{p.id.commitKey,task,"other",p.output,p.after,1});
                    }
                    db.execSQL("UPDATE r24_training_page SET declaration=? WHERE task_id=?",new Object[]{f[0],task});
                    assertTrue(ResearchTaskQueueR967.yield(db,previous,"MATCH".equals(f[2])?p.after:p.before,
                            "INFRA_COMMIT_RESOLUTION_REQUIRED",0));
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                Lease lease;
                db.beginTransaction();
                try{
                    lease=ResearchTaskQueueR967.claimFor(db,TRAIN,candidate,System.currentTimeMillis());
                    assertNotNull(lease);db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                CommitOutcome observed;Receipt original;
                try(SQLiteDatabase r=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    p=pending(r,task);assertNotNull(p);original=p.business(r);
                    if("UNKNOWN".equals(f[1]))r.close();
                    observed=external(r,p);
                }
                assertEquals(vector,f[1],observed.name());assertEquals(vector,f[2],original.name());
                Resolution decision;
                db.beginTransaction();
                try{
                    decision=decide(db,p,lease,observed,original,false,System.currentTimeMillis());
                    assertEquals(vector,f[3],decision.name());
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                String state;long steps=0;
                switch(decision){
                    case ACK_ONLY:acks++;state="YIELDED";break;
                    case HOLD:holds++;state="WAIT_INPUT";break;
                    case QUARANTINE:quarantined++;state="WAIT_INPUT";break;
                    default:
                        resumes++;state="RUNNING";
                        assertEquals(1,read(db,"SELECT COUNT(*) FROM "+ResearchTaskQueueR967.PIN+" WHERE task_id=?",task));
                        requirePermission(db,lease);
                        DevelopmentTrainerCP9.State s=DevelopmentTrainerCP9.start(data);
                        for(int i=0;i<359;i++)DevelopmentTrainerCP9.step(data,s);
                        byte[] snapshot=DevelopmentTrainerCP9.checkpoint(data,s);
                        steps=DevelopmentTrainerCP9.restore(data,snapshot).optimizerSteps();
                        db.beginTransaction();
                        try{
                            Page resumed=new Page(lease,NUMERICAL,s.rowCursor(),"RESUMED|"+s.rowCursor(),
                                    TrainingCasCP12.hex(TrainingCasCP12.sha().digest(snapshot)));
                            resumed.insert(db,lease);
                            assertEquals(0,read(db,"SELECT COUNT(*) FROM research_task_checkpoint_v2 WHERE task_id=?",task));
                            db.execSQL("INSERT INTO research_task_checkpoint_v2 VALUES(?,?,?,?,?)",
                                    new Object[]{task,lease.inputHash,lease.generation,resumed.output,snapshot});
                            resumed.applied(db);
                            assertTrue(ResearchTaskQueueR967.yield(db,lease,resumed.after,"TRAIN_SLICE",250));
                            db.execSQL("INSERT INTO r31_commit_receipt VALUES(?,?,?,?,?,?,?,?,?,?)",
                                    new Object[]{resumed.id.commitKey,resumed.id.payloadHash,resumed.op,task,lease.owner,
                                        lease.generation,HASH,resumed.id.chunkSeq,ABI,2});
                            state="YIELDED";db.setTransactionSuccessful();
                        }finally{db.endTransaction();}
                }
                // Both lines contain measurements only. The registered vector is not a result.
                System.out.println("R24_PAGE_RETURN "+p.declared+"|"+observed.name()+"|"
                        +original.name()+"|"+decision.name()+"|"+steps+"|"+state);
                assertEquals(vector,"RESUME_PINNED_ONCE".equals(f[3])?1L:0L,steps);
                try(SQLiteDatabase r=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    assertEquals(vector,1,read(r,"SELECT COUNT(*) FROM "+TASK+" WHERE status='"+state+"' AND task_id=?",task));
                    assertEquals(vector,1,read(r,"SELECT COUNT(*) FROM r24_training_page WHERE checks=1 AND state='"
                            +decision.name()+"' AND task_id=?",task));
                    assertEquals(vector,("COMMITTED".equals(f[1])?1:0)+steps,read(r,"SELECT COUNT(*) FROM r31_commit_receipt WHERE task_id=?",task));
                    assertEquals(vector,("MISSING".equals(f[2])?0:1)+steps,read(r,"SELECT COUNT(*) FROM r24_training_applied WHERE task_id=?",task));
                    assertEquals(vector,("MATCH".equals(f[2])?1:0)+steps,read(r,"SELECT COUNT(*) FROM research_task_checkpoint_v2 WHERE task_id=?",task));
                    // Reconstruct the outcome on a separate read-only connection. Look for
                    // a numerical checkpoint even when the original invocation reported no step.
                    try(Cursor c=r.rawQuery("SELECT p.detail,p.state,p.checks,t.status,b.partial_payload"
                            +" FROM r24_training_page p JOIN "+TASK+" t ON t.task_id=p.task_id"
                            +" LEFT JOIN research_task_checkpoint_v2 b ON b.task_id=p.task_id"
                            +" WHERE p.page_key=? AND p.task_id=?",new String[]{p.id.commitKey,task})){
                        assertTrue(c.moveToFirst());
                        String[] detail=c.getString(0).split("[|]",-1);
                        assertEquals(4,detail.length);
                        String action=c.getString(1);
                        assertEquals("R24_"+action,detail[3]);
                        long persistedSteps=c.isNull(4)?0:
                                DevelopmentTrainerCP9.restore(data,c.getBlob(4)).optimizerSteps();
                        String status=c.getString(3);
                        assertEquals(steps,persistedSteps);
                        assertEquals(1,c.getInt(2));
                        assertEquals(decision.name(),action);
                        assertEquals(state,status);
                        assertFalse(c.moveToNext());
                        System.out.println("R24_PAGE_REOPEN "+detail[0]+"|"+detail[1]+"|"
                                +detail[2]+"|"+action+"|"+persistedSteps+"|"+status);
                    }
                    if(steps>0)try(Cursor c=r.rawQuery("SELECT partial_payload FROM research_task_checkpoint_v2 WHERE task_id=?",new String[]{task})){
                        assertTrue(c.moveToFirst());assertEquals(steps,DevelopmentTrainerCP9.restore(data,c.getBlob(0)).optimizerSteps());
                    }
                }
                db.beginTransaction();
                try{
                    try{decide(db,p,lease,observed,original,false,System.currentTimeMillis());fail(vector+" duplicate replay");}
                    catch(IllegalStateException rejected){assertTrue(rejected.getMessage().startsWith("R24_"));}
                }finally{db.endTransaction();}
                android.util.Log.i("R24_PAGES",vector+"|steps="+steps+"|task="+state);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
        assertEquals(45,seen.size());assertEquals(3,resumes);assertEquals(5,acks);assertEquals(15,holds);assertEquals(22,quarantined);
    }
    private static String[] cells(){return new String[]{
        "COMMITTED_DIAGNOSTIC_FAILED|COMMITTED|MATCH|ACK_ONLY",
        "COMMITTED_DIAGNOSTIC_FAILED|COMMITTED|MISSING|HOLD",
        "COMMITTED_DIAGNOSTIC_FAILED|COMMITTED|OTHER|QUARANTINE",
        "COMMITTED_DIAGNOSTIC_FAILED|ROLLED_BACK|MATCH|QUARANTINE",
        "COMMITTED_DIAGNOSTIC_FAILED|ROLLED_BACK|MISSING|QUARANTINE",
        "COMMITTED_DIAGNOSTIC_FAILED|ROLLED_BACK|OTHER|QUARANTINE",
        "COMMITTED_DIAGNOSTIC_FAILED|UNKNOWN|MATCH|HOLD",
        "COMMITTED_DIAGNOSTIC_FAILED|UNKNOWN|MISSING|HOLD",
        "COMMITTED_DIAGNOSTIC_FAILED|UNKNOWN|OTHER|QUARANTINE",
        "COMMITTED|COMMITTED|MATCH|ACK_ONLY",
        "COMMITTED|COMMITTED|MISSING|HOLD",
        "COMMITTED|COMMITTED|OTHER|QUARANTINE",
        "COMMITTED|ROLLED_BACK|MATCH|QUARANTINE",
        "COMMITTED|ROLLED_BACK|MISSING|QUARANTINE",
        "COMMITTED|ROLLED_BACK|OTHER|QUARANTINE",
        "COMMITTED|UNKNOWN|MATCH|HOLD",
        "COMMITTED|UNKNOWN|MISSING|HOLD",
        "COMMITTED|UNKNOWN|OTHER|QUARANTINE",
        "NOT_SUBMITTED|COMMITTED|MATCH|ACK_ONLY",
        "NOT_SUBMITTED|COMMITTED|MISSING|HOLD",
        "NOT_SUBMITTED|COMMITTED|OTHER|QUARANTINE",
        "NOT_SUBMITTED|ROLLED_BACK|MATCH|QUARANTINE",
        "NOT_SUBMITTED|ROLLED_BACK|MISSING|RESUME_PINNED_ONCE",
        "NOT_SUBMITTED|ROLLED_BACK|OTHER|QUARANTINE",
        "NOT_SUBMITTED|UNKNOWN|MATCH|HOLD",
        "NOT_SUBMITTED|UNKNOWN|MISSING|HOLD",
        "NOT_SUBMITTED|UNKNOWN|OTHER|QUARANTINE",
        "ROLLED_BACK|COMMITTED|MATCH|ACK_ONLY",
        "ROLLED_BACK|COMMITTED|MISSING|HOLD",
        "ROLLED_BACK|COMMITTED|OTHER|QUARANTINE",
        "ROLLED_BACK|ROLLED_BACK|MATCH|QUARANTINE",
        "ROLLED_BACK|ROLLED_BACK|MISSING|RESUME_PINNED_ONCE",
        "ROLLED_BACK|ROLLED_BACK|OTHER|QUARANTINE",
        "ROLLED_BACK|UNKNOWN|MATCH|HOLD",
        "ROLLED_BACK|UNKNOWN|MISSING|HOLD",
        "ROLLED_BACK|UNKNOWN|OTHER|QUARANTINE",
        "UNKNOWN|COMMITTED|MATCH|ACK_ONLY",
        "UNKNOWN|COMMITTED|MISSING|HOLD",
        "UNKNOWN|COMMITTED|OTHER|QUARANTINE",
        "UNKNOWN|ROLLED_BACK|MATCH|QUARANTINE",
        "UNKNOWN|ROLLED_BACK|MISSING|RESUME_PINNED_ONCE",
        "UNKNOWN|ROLLED_BACK|OTHER|QUARANTINE",
        "UNKNOWN|UNKNOWN|MATCH|HOLD",
        "UNKNOWN|UNKNOWN|MISSING|HOLD",
        "UNKNOWN|UNKNOWN|OTHER|QUARANTINE"
    };}
}
