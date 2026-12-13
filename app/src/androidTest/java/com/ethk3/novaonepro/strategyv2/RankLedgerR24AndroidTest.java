package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.*;

/** Isolated, exposed 82-row calendar. Does not register a prospective claim. */
@RunWith(AndroidJUnit4.class)
public final class RankLedgerR24AndroidTest {
    private static void setup(SQLiteDatabase db){
        schema(db);
        db.execSQL(ModelArtifactR29.DDL);db.execSQL(ModelArtifactR29.LEGACY_DDL);
        for(String ddl:SchemaR27.DDL)if(ddl.contains("r27_chart_cache(")||ddl.contains("r27_atomnet_epoch("))db.execSQL(ddl);
        for(String ddl:ResearchSchemaR30R1.DDL)if(ddl.contains("CREATE TABLE")&&ddl.contains("r30r1_research_measure("))db.execSQL(ddl);
    }
    static File local()throws IOException{
        Context context=ApplicationProvider.getApplicationContext();
        return File.createTempFile("rank-ledger-r24-",".db",context.getCacheDir());
    }
    static final long AT=BASE+10000000;
    // The same staged-sample fixture as AtomLedgerR24AndroidTest. Only the inputs
    // are staged. We do not manufacture a signed model or a publication time for one.
    static void stage(SQLiteDatabase db,AtomNetSessionR30 s,AtomInputPlanR23 plan)throws Exception{
        ResearchWriteQueueR27.Batch init=new ResearchWriteQueueR27.Batch();
        AtomInputStoreR24.begin(init,plan,s,AT);
        apply(db,init);
        String publication=HashingSU1.text("rank-input-fixture");
        db.beginTransaction();
        try{
            for(int i=0;i<plan.rows();i++){
                ResearchWriteQueueR27.Batch row=new ResearchWriteQueueR27.Batch();
                s.materializedSamples+=AtomNetRuntimeR30.appendPositionInputs(row,plan,s);
                s.cachePeriod++;
                for(int p=0;p<10;p++){
                    Object[] v=row.ops.get(p).args;
                    String hash=AtomNetPublicationR31.sampleHash(v);
                    db.execSQL("INSERT INTO r31_atomnet_sample_stage VALUES(?,?,?,?,?,?,?,?)",
                        new Object[]{publication,v[1],v[2],v[3],v[4],v[5],v[6],hash});
                }
                ResearchWriteQueueR27.Op receipt=row.ops.get(10);db.execSQL(receipt.sql,receipt.args);
            }
            db.execSQL("INSERT INTO r31_atomnet_publication VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,'PREPARED',?,NULL)",
                    new Object[]{publication,AtomNetPublicationR31.VERSION,AtomNetSessionR30.OWNER,s.datasetHash,"",
                        HashingSU1.text("fixture-no-model"),new byte[]{1},null,null,null,null,s.observedThroughOrdinal,
                        s.materializedSamples,0,s.materializedSamples,s.materializedSamples*s.input*8,
                        HashingSU1.text("fixture-input-only"),null,null,AT});
            db.execSQL("UPDATE r31_atomnet_publication SET status='PUBLISHED',published_at=?",new Object[]{AT+1});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    @Test public void selectLedgerSameTransactionRestartAndReadOnlyReproduction()throws Exception{
        File f=local();
        ReplayDatasetR27 d=data();
        AtomInputPlanR23 plan=AtomInputPlanR23.prepare(d,d.knownAtR31[81]);
        AtomNetSessionR30 s=AtomNetSessionR30.rankedR24(plan,88);
        int receipts=0;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                setup(db);stage(db,s,plan);
                while(!s.ready()){
                    assertTrue(s.units<2000);
                    s.work(AtomNetStoreR30.samples(db,s,plan));
                    if(s.ranking.receipt==null&&!s.ready())continue;
                    ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
                    String checkpoint=AtomNetStoreR30.checkpointWithIdentity(b,s,AT+10+s.units);
                    if(receipts==0){
                        // Kill the write after the final insert but before commit. No
                        // optimizer head, chart row or receipt may leak through.
                        db.beginTransaction();
                        try{for(ResearchWriteQueueR27.Op op:b.ops)db.execSQL(op.sql,op.args);}
                        finally{db.endTransaction();}
                        assertEquals("0",count(db,"r24_rank_validation"));
                        assertEquals("0",count(db,"r29_model_checkpoint"));
                        assertEquals("0",count(db,"r27_chart_cache"));
                    }
                    apply(db,b);
                    if(s.ranking.receipt!=null){
                        receipts++;
                        assertTrue(RankLedgerR24.verify(db,s.datasetHash,s.ranking.lastSequence,checkpoint,s.ranking.last));
                        assertFalse(RankLedgerR24.verify(db,s.datasetHash,s.ranking.lastSequence,
                                HashingSU1.text("wrong state"),s.ranking.last));
                    }
                    AtomNetSessionR30 original=AtomNetStoreR30.restore(db);
                    assertArrayEquals(s.encode(),original.encode());
                    s=original;
                }
                assertEquals(s.epoch+1,receipts);
                assertEquals(Integer.toString(receipts),count(db,"r24_rank_validation"));
                try{db.execSQL("UPDATE r24_rank_validation SET role='HOLDOUT'");fail("overwritten");}
                catch(RuntimeException expected){assertTrue(expected.getMessage().contains("R24_RANK_IMMUTABLE"));}
                try{db.execSQL("INSERT OR REPLACE INTO r24_rank_validation SELECT * FROM r24_rank_validation");fail("replace");}
                catch(RuntimeException expected){assertTrue(expected.getMessage().contains("R24_RANK_DUPLICATE"));}
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.toString(),null,SQLiteDatabase.OPEN_READONLY)){
                AtomNetSessionR30 read=AtomNetStoreR30.restore(db);
                assertTrue(read.consumableR31());
                AtomNetSessionR30.Samples input=AtomNetStoreR30.samples(db,read);
                RankEvaluationR24 replay=new RankEvaluationR24();
                for(int i=read.trainCount;i<read.trainCount+read.selectCount;i++){
                    AtomNetTrainerR27.Sample sample=input.get(i);
                    replay.observe(sample,read.trainer.net.rawR24(sample.x),read.input);
                }
                assertEquals(read.ranking.winner.source,replay.source);
                assertEquals(read.ranking.accepted.stream,replay.stream);
                assertEquals(read.best,replay.cross.mean,0);
                GenerationWindowR24.Page plots=TrainingWindowR24.page(db,false,read.datasetHash,0,null,null);
                assertEquals(2,plots.axes.size());
                assertTrue(plots.body,plots.axes.get(0).canDraw()&&plots.axes.get(1).canDraw());
                int end=plots.axes.get(0).points.size()-1;
                assertEquals(read.best,plots.axes.get(0).points.get(end).value,0);
                assertEquals(((Number)replay.summary().get("rankedK3Brier")).doubleValue(),
                        plots.axes.get(1).points.get(end).value,0);
                assertEquals(replay.cross.n,plots.axes.get(0).points.get(end).n);
                assertTrue(plots.body.contains("Adam 步"));
                assertEquals(read.ranking.accepted.appliedBrier(),replay.appliedBrier(),0);
                try{input.get(read.trainCount+read.selectCount);fail("holdout");}
                catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("PROTECTED"));}
                System.out.println("R24_RANK_SQL_COMMIT receipts="+receipts+" draws="+replay.cross.n
                        +" rows="+replay.rows+" ce="+read.best+" ranking="+replay.stream+" developmentOnly=true");
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                // Out-of-band media corruption, despite the append-only trigger.
                db.execSQL("DROP TRIGGER r24_rank_validation_no_UPDATE");
                db.execSQL("UPDATE r24_rank_validation SET role='HOLDOUT'");
                GenerationWindowR24.Page rejected=TrainingWindowR24.page(db,false,"",0,null,null);
                assertEquals(2,rejected.axes.size());assertFalse(rejected.axes.get(0).canDraw());
                assertFalse(rejected.axes.get(1).canDraw());
                try{AtomNetStoreR30.restore(db);fail("wrong role");}
                catch(IllegalStateException bad){assertEquals("R24_RANK_RECEIPT_MISMATCH",bad.getMessage());}
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
