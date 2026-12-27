package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

public final class AtomStep35Test {
    static String sha(String text){return StatsR27.sha256(text);}
    static final String PUB=sha("optim-publication"),PRIOR=sha("earlier"),KEY=sha("owned input");
    static void run(SQLiteDatabase db,ResearchWriteQueueR27.Batch b){
        for(var op:b.ops)db.execSQL(op.sql,op.args);
    }
    static void schema(SQLiteDatabase db){
        for(String sql:AtomNetPublicationR31.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r34_atomnet_optimizer_step("))db.execSQL(sql);
        for(String sql:ResearchSchemaR30R1.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r30r1_analysis_run(")
                ||sql.startsWith("CREATE TABLE IF NOT EXISTS r30r1_research_measure("))db.execSQL(sql);
    }
    static ResearchWriteQueueR27.Batch step(boolean online){
        var state=new AtomNetSessionR30(sha("dataset"),"202612010600",111,12,300,100,32);
        int[] cls={1,0,3,9,7,4,6,5,8,2},hit={0,0,1,1,0,1,0,0,1,0};
        double[][] x=new double[10][];
        for(int j=0;j<10;j++)x[j]=AtomNetR27.positionedInput(new double[]{.3*j,.15},j+1);
        state.trainer.net.trainBatch(x,hit,cls,.003,state.trainer.rng);
        var step=state.trainer.net.lastStep();assertTrue(step.parameterChange>0);
        var batch=new ResearchWriteQueueR27.Batch();
        String next=sha("successor"),role=online?"ONLINE_RESEARCH":SplitR27.TRAIN;
        String input=online?HashingSU1.fields(step.inputHash,"actual ten-position source"):step.inputHash;
        batch.add("INSERT OR IGNORE INTO r34_atomnet_optimizer_step VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
            PUB,PRIOR,next,state.datasetHash,role,KEY,input,step.adamStep,step.batchSize,
            step.gradientNorm,step.parameterChange,step.batchLoss,950L);
        ResearchProvenanceGraphR30R1.optimizerParametersR342(batch,state,step,PUB,PRIOR,next,role,KEY,input,950L);
        return batch;
    }
    static boolean transaction(SQLiteDatabase db,ResearchWriteQueueR27.Batch b)throws Exception{
        db.beginTransaction();
        try{
            run(db,b);
            if(b.after!=null&&b.after.call(db)<0)return false;
            db.setTransactionSuccessful();
            return true;
        }finally{db.endTransaction();}
    }
    @Test public void aRepeatedPublicationCannotAcceptAnotherGradientOrIdentity()throws Exception{
        for(boolean online:new boolean[]{false,true})try(var db=SQLiteDatabase.create(null)){
            schema(db);
            var b=step(online);
            assertTrue(transaction(db,b));assertTrue(transaction(db,step(online)));
            db.execSQL("UPDATE r34_atomnet_optimizer_step SET parameter_change=parameter_change+.1");
            assertFalse("a different parameter delta was ignored",transaction(db,step(online)));
        }
    }
    @Test public void missingNumericalTransitionMustRollbackTheGroup()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            db.execSQL("CREATE TRIGGER skip_receipt BEFORE INSERT ON r30r1_research_measure BEGIN SELECT RAISE(IGNORE); END");
            assertFalse("a learner pointer cannot advance without its transition",transaction(db,step(false)));
            assertEquals("0",AtomLedgerR24AndroidTest.count(db,"r34_atomnet_optimizer_step"));
            assertEquals("0",AtomLedgerR24AndroidTest.count(db,"r30r1_analysis_run"));
        }
    }
    @Test public void anIndependentReaderRejectsCorruptCheckpointInputLossAndMeasurement()throws Exception{
        for(String edit:new String[]{
                "UPDATE r34_atomnet_optimizer_step SET previous_state_hash=state_hash",
                "UPDATE r34_atomnet_optimizer_step SET input_hash=source_key",
                "UPDATE r34_atomnet_optimizer_step SET adam_step=adam_step+1",
                "UPDATE r34_atomnet_optimizer_step SET batch_loss=batch_loss+0.1",
                "UPDATE r34_atomnet_optimizer_step SET recorded_at=recorded_at+1",
                "UPDATE r30r1_analysis_run SET role='SELECT'",
                "UPDATE r30r1_analysis_run SET summary_json='{}'",
                "UPDATE r30r1_research_measure SET payload_json='{}'",
                "UPDATE r30r1_research_measure SET evaluated_calendar_issues=10"}){
            File f=ColdPinR24AndroidTest.file();
            try{
                var b=step(false);
                try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){schema(db);assertTrue(transaction(db,b));}
                try(var read=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    assertEquals(Integer.valueOf(0),b.after.call(read));
                }
                try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){db.execSQL(edit);}
                try(var fresh=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    assertEquals(edit,Integer.valueOf(-1),b.after.call(fresh));
                }
            }finally{SQLiteDatabase.deleteDatabase(f);}
        }
    }
}
