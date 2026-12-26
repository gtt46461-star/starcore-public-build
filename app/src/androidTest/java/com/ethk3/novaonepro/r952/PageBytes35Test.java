package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.TrainingPagesR24.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.issue;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.sha;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.tx;
import static com.ethk3.novaonepro.r952.PreparedTurnsR24AndroidTest.open;

public final class PageBytes35Test {
    static final String CP="research_task_checkpoint_v2",PROTOCOL=sha("development-law-a"),INPUT=sha("history-a");
    static DevelopmentTrainerCP9.Dataset data(String protocol,String input,long seed){
        int n=300;
        List<DevelopmentTrainerCP9.Row> rows=new ArrayList<>();
        for(int t=0;t<n+120;t++){
            String id=issue(t+(t<n?0:1));
            rows.add(new DevelopmentTrainerCP9.Row(id,sha(id),new double[]{(t%19)/19.},new boolean[]{true},1+t%10));
        }
        var shape=new CandidateCompilerR952.Modern(CandidateCompilerR952.ModelKind.SOFTMAX_LINEAR,
                CandidateAstR952.Family.LINEAR,2,1,0,n,seed,rows.get(rows.size()-1).issue,
                sha("feature"),sha("normalization"),sha("graph"),sha("receipt"),
                new double[]{0},new double[]{1},new double[30],new int[0],new double[0],
                new int[0],new int[0],new double[0],Collections.emptyList());
        return new DevelopmentTrainerCP9.Dataset(shape,protocol,input,Collections.singletonList("n0"),
                Collections.singletonList("MASK"),rows,n);
    }
    static String digest(byte[] raw){return TrainingCasCP12.hex(TrainingCasCP12.sha().digest(raw));}
    static void schema(SQLiteDatabase db){
        ResearchTaskQueueR967.schema(db);TrainingPagesR24.install(db);TrainingEvidenceR24.install(db);
        db.execSQL("CREATE TABLE research_training_protocol_v2(protocol_hash TEXT PRIMARY KEY,input_hash TEXT,train_n INTEGER)");
        db.execSQL("INSERT INTO research_training_protocol_v2 VALUES(?,?,300)",new Object[]{PROTOCOL,INPUT});
        db.execSQL("CREATE TABLE "+CP+"(task_id TEXT PRIMARY KEY,input_hash TEXT NOT NULL,model_hash TEXT NOT NULL,"
                +"phase TEXT NOT NULL,cursor INTEGER NOT NULL CHECK(cursor>=0),partial_payload BLOB NOT NULL,"
                +"payload_hash TEXT NOT NULL,lease_generation INTEGER NOT NULL CHECK(lease_generation>0),updated_at INTEGER NOT NULL)");
    }
    static Page commit(SQLiteDatabase db,int change){
        var d=data(change==5?sha("foreign-protocol"):PROTOCOL,change==6?sha("foreign-input"):INPUT,61);
        var s=DevelopmentTrainerCP9.start(d);
        for(int k=0;k<381;k++)DevelopmentTrainerCP9.step(d,s);
        assertTrue(s.optimizerSteps()>0);assertFalse(s.complete());
        byte[] state=DevelopmentTrainerCP9.checkpoint(d,s);
        assertEquals(s.optimizerSteps(),DevelopmentTrainerCP9.restore(d,state).optimizerSteps());
        if(change==11)state[state.length-1]^=1; // Recompute outer hash over an invalid inner state.
        String hash=digest(state),candidate="PAGE_"+change;
        String task=ResearchTaskQueueR967.enqueue(db,"TRAIN_CANDIDATE",candidate,issue(450),PROTOCOL,INPUT,"develop");
        var lease=ResearchTaskQueueR967.claimFor(db,"TRAIN_CANDIDATE",candidate,System.currentTimeMillis());
        assertNotNull(lease);
        String cursor=s.phase().name()+"|"+s.epoch()+"|"+s.rowCursor()+"|"+hash;
        var p=new Page(lease,NUMERICAL,s.rowCursor(),cursor,hash);
        p.insert(db,lease);
        db.execSQL("INSERT INTO "+CP+" VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{task,INPUT,hash,s.phase().name(),
                s.rowCursor(),state,hash,lease.generation,System.currentTimeMillis()});
        db.execSQL("INSERT INTO r31_commit_receipt VALUES(?,?,?,?,?,?,?,?,?,?)",
                new Object[]{p.id.commitKey,p.id.payloadHash,p.op,task,lease.owner,lease.generation,INPUT,s.rowCursor(),ABI,1});
        new TrainingEvidenceR24.Slice("start",s.progressR24(d.trainN),0,s.optimizerSteps()+(change==9?1:0),381,1000,false)
                .insert(db,lease,"",hash,System.currentTimeMillis());
        p.applied(db);assertTrue(ResearchTaskQueueR967.yield(db,lease,cursor,"TRAIN_SLICE",0));
        if(change==1){state[state.length/2]^=1;db.execSQL("UPDATE "+CP+" SET partial_payload=?",new Object[]{state});}
        if(change==2)db.execSQL("UPDATE "+CP+" SET phase='VALIDATE'");
        if(change==3)db.execSQL("UPDATE "+CP+" SET cursor=cursor+1");
        if(change==4)db.execSQL("UPDATE "+CP+" SET model_hash=?",new Object[]{sha("another")});
        if(change==7)db.execSQL("UPDATE "+CP+" SET partial_payload=zeroblob(262145)");
        if(change==8)db.execSQL("DELETE FROM "+TrainingEvidenceR24.PAGE);
        if(change==10)db.execSQL("UPDATE research_training_protocol_v2 SET train_n=600");
        return p;
    }
    static void run(int change)throws Exception{
        File f=PreparedTurnsR24AndroidTest.fresh();
        try{
            Page[] saved=new Page[1];
            try(SQLiteDatabase db=open(f)){
                tx(db,()->{schema(db);saved[0]=commit(db,change);});
            }
            boolean initialGood=change==0||change==12;
            Receipt[] read=new Receipt[1];
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                var p=pending(db,saved[0].task);
                assertEquals(saved[0].id.payloadHash,p.id.payloadHash);
                saved[0]=p; // Reconcile the reopened committed declaration, not the earlier intent.
                assertEquals(Receipt.MATCH,p.business(db)); // Historical metadata survived every fault.
                read[0]=p.verified(db);
                assertEquals("fault "+change,initialGood?Receipt.MATCH:Receipt.OTHER,read[0]);
                assertEquals(DatabaseCoordinator.CommitOutcome.COMMITTED,DatabaseCoordinator.readPageR24(db,p.op,p.id));
            }
            try(SQLiteDatabase db=open(f)){
                tx(db,()->{
                    var l=ResearchTaskQueueR967.claimFor(db,"TRAIN_CANDIDATE","PAGE_"+change,System.currentTimeMillis());
                    assertNotNull(l);
                    if(change==12)db.execSQL("UPDATE "+CP+" SET partial_payload=zeroblob(256)");
                    if(change==0||change==1||change==2||change==3||change==4||change==7||change==12){
                        try{
                            var v=TrainingOutputR35.previous(db,l);
                            assertEquals(0,change);
                            assertTrue(DevelopmentTrainerCP9.restore(data(PROTOCOL,INPUT,61),v.bytes).optimizerSteps()>0);
                        }catch(IllegalStateException wrong){assertTrue(change!=0);}
                    }
                    assertEquals(change==0?Resolution.ACK_ONLY:Resolution.QUARANTINE,decideVerified(db,saved[0],l,
                            DatabaseCoordinator.CommitOutcome.COMMITTED,read[0],false,System.currentTimeMillis()));
                });
            }
            try(SQLiteDatabase db=open(f);android.database.Cursor c=db.rawQuery("SELECT p.state,t.status,t.available_at FROM "
                    +PAGE+" p JOIN "+ResearchTaskQueueR967.TABLE+" t USING(task_id)",null)){
                assertTrue(c.moveToFirst());assertEquals(change==0?"ACK_ONLY":"QUARANTINE",c.getString(0));
                assertEquals(change==0?"YIELDED":"WAIT_INPUT",c.getString(1));
                if(change!=0)assertEquals(Long.MAX_VALUE,c.getLong(2));
                assertFalse(c.moveToNext());
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void foreignStepCount()throws Exception{run(9);}
    @Test public void overwrittenTrainSpan()throws Exception{run(10);}
    @Test public void rehashedInvalidBody()throws Exception{run(11);}
    @Test public void changedBetweenReads()throws Exception{run(12);}
    @Test public void intact()throws Exception{run(0);}
    @Test public void editedBytes()throws Exception{run(1);}
    @Test public void foreignPhase()throws Exception{run(2);}
    @Test public void foreignRow()throws Exception{run(3);}
    @Test public void foreignModel()throws Exception{run(4);}
    @Test public void foreignProtocol()throws Exception{run(5);}
    @Test public void foreignInput()throws Exception{run(6);}
    @Test public void oversize()throws Exception{run(7);}
    @Test public void missingSlice()throws Exception{run(8);}
}
