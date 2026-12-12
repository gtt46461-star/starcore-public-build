package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.AtomReplayR27;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Test-only calendars and disposable SQLite files. A staged fixture cannot grant eligibility. */
@RunWith(AndroidJUnit4.class)
public final class AtomLedgerR24AndroidTest {
    static final long BASE=1770000000000L;
    private static ReplayDatasetR27 data(){
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        long first=TargetIssueResolver.sequenceOrdinalSU1("202606010001");
        for(int i=0;i<82;i++){
            long o=i+first+(i>=30?1:0),at=BASE+60000L*(o-first);
            int[] p=new int[10];for(int j=0;j<10;j++)p[j]=(i+j)%10+1;
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(o),o,p,at,
                at+(i==55?64000:200),ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    static void schema(SQLiteDatabase db){
        db.beginTransaction();
        try{
            for(String ddl:AtomNetStoreR30.DDL)db.execSQL(ddl);
            for(String ddl:AtomNetPublicationR31.DDL)db.execSQL(ddl);
            db.execSQL(ResearchSchemaR30R1.DDL[0]);db.execSQL(ResearchSchemaR30R1.DDL[1]);
            db.execSQL("CREATE TABLE draws(issue TEXT,open_time INTEGER,first_seen_at INTEGER,dirty INTEGER,"
                +"n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
            db.execSQL("CREATE TABLE r27_history_import(issue TEXT,ordinal INTEGER,numbers TEXT,status TEXT)");
            ResearchSourceJournalR31.ensureSchemaR31(db);
            AtomInputStoreR24.install(db);AtomPredrawR24.install(db);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    private static void apply(SQLiteDatabase db,ResearchWriteQueueR27.Batch b)throws Exception{
        db.beginTransaction();
        try{
            if(b.before!=null)assertTrue(b.before.call(db)>=0);
            for(ResearchWriteQueueR27.Op op:b.ops)db.execSQL(op.sql,op.args);
            if(b.after!=null)assertTrue(b.after.call(db)>=0);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static String count(SQLiteDatabase db,String table){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM "+table,null)){assertTrue(c.moveToFirst());return c.getString(0);}
    }
    private static File file()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();
        return File.createTempFile("r24-ledger-",".db",context.getCacheDir());
    }
    @Test public void originalDatasetReceiptPersistsAndDamagedPublicationCannotTrain()throws Exception{
        File f=file();
        ReplayDatasetR27 d=data();
        AtomInputPlanR23 plan=AtomInputPlanR23.prepare(d,d.knownAtR31[81]);
        AtomNetSessionR30 s=AtomNetSessionR30.causal(plan,87);
        assertEquals(54,plan.sourceRow(6));
        String publication=HashingSU1.text("fixture-pub");
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                schema(db);
                ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
                AtomInputStoreR24.begin(b,plan,s,BASE+6000000);
                apply(db,b);
                for(int j=0;j<7;j++){
                    ResearchWriteQueueR27.Batch row=new ResearchWriteQueueR27.Batch();
                    s.materializedSamples+=AtomNetRuntimeR30.appendPositionInputs(row,plan,s);s.cachePeriod++;
                    for(int k=0;k<10;k++){
                        Object[] vals=row.ops.get(k).args.clone();
                        String hash=AtomNetPublicationR31.sampleHash(vals);vals[0]=publication;
                        db.execSQL("INSERT INTO r31_atomnet_sample_stage VALUES(?,?,?,?,?,?,?,?)",
                            new Object[]{publication,vals[1],vals[2],vals[3],vals[4],vals[5],vals[6],hash});
                    }
                    ResearchWriteQueueR27.Op receipt=row.ops.get(10);
                    db.execSQL(receipt.sql,receipt.args);
                }
                db.execSQL("INSERT INTO r31_atomnet_publication VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,'PREPARED',?,NULL)",
                    new Object[]{publication,AtomNetPublicationR31.VERSION,AtomNetSessionR30.OWNER,s.datasetHash,"",
                            HashingSU1.text("fixture-state"),new byte[]{1},null,null,null,null,s.observedThroughOrdinal,70,0,70,
                            70*182*8,HashingSU1.text("fixture-digest"),null,null,BASE});
                try{AtomNetStoreR30.samples(db,s,plan).get(60);fail("unpublished");}
                catch(IllegalStateException expected){assertTrue(String.valueOf(expected.getMessage()).contains("MISSING"));}
                db.execSQL("UPDATE r31_atomnet_publication SET status='PUBLISHED',published_at=?",new Object[]{BASE+1});
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.toString(),null,SQLiteDatabase.OPEN_READONLY)){
                ReplayDatasetR27 original=AtomNetStoreR30.dataset(db,s.datasetHash);
                assertEquals(d.datasetHash,original.datasetHash);
                AtomInputPlanR23 recovered=AtomInputStoreR24.reopen(db,original,s);
                AtomNetSessionR30.Samples read=AtomNetStoreR30.samples(db,s,recovered);
                read.prefetch(new int[]{60,11,69,5,60});
                assertEquals(AtomNetSessionR30.eventKey(d.issues[54],1),read.get(60).issue);
                assertEquals(d.draws[54][9]-1,read.get(69).cls);
                assertEquals("7",count(db,"r24_atom_input"));
                assertEquals("70",count(db,"r31_atomnet_sample_stage"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void freezeOnceSettleThreeHeadsAndHoldEarlierUnseenOrdinal()throws Exception{
        File f=file();
        ReplayDatasetR27 d=data();
        AtomInputPlanR23 p=AtomInputPlanR23.prepare(d,d.knownAtR31[81]);
        AtomNetSessionR30 state=AtomNetSessionR30.causal(p,233);
        long target=d.ordinals[81]+1,open=d.openTimeR31[81]+60000,cutoff=open-15000,at=open-12000;
        String issue=TargetIssueResolver.fromSequenceOrdinalSU1(target);
        String nextIssue=TargetIssueResolver.fromSequenceOrdinalSU1(target+1);
        ReplayDatasetR27 slot=d.append(new ReplayDatasetR27.Row(issue,target,
            new int[]{1,2,3,4,5,6,7,8,9,10},open,-1,ReplayDatasetR27.READER_ABI_R31,"TARGET_UNOBSERVED"));
        OnlineResearchWindowR30R1.Window window=new OnlineResearchWindowR30R1.Window(
                HashingSU1.text("test-window"),target,target+1439,cutoff-20000);
        OnlineResearchWindowR30R1.Label label=new OnlineResearchWindowR30R1.Label(issue,open,open+500,window,
                HashingSU1.text("test-draw"),HashingSU1.text("test-settlement"),open+600,"COMPLETED");
        ModelSurfaceProviderR30.FrozenModelRef model=new ModelSurfaceProviderR30.FrozenModelRef(
                state.trainer.net.encode(),target-1,cutoff-1000);
        AtomReplayR27.VisibleFrame frame=AtomReplayR27.buildAsOf(slot,82,cutoff);
        assertNotNull(frame);
        AtomPredrawR24.Inputs inputs=AtomPredrawR24.Inputs.from(frame.frame);inputs.live=true;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                schema(db);
                db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                    window.id,state.datasetHash,HashingSU1.text(AtomNetSessionR30.OWNER),"ONLINE_RESEARCH",
                    "fixture-commit",234,window.first,window.last,HashingSU1.text("fixture-contract"),
                    OnlineResearchWindowR30R1.STATUS,"{}",window.registeredAt});
                assertEquals(issue,OnlineResearchWindowR30R1.firstOwed(db,state.datasetHash,d.issues[81],""));
                assertEquals(issue,OnlineResearchWindowR30R1.firstOwed(db,state.datasetHash,d.issues[81],issue));
                ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
                for(int j=0;j<10;j++){
                    AtomNetR27.Out pred=state.trainer.net.forward(inputs.values[j],null);
                    inputs.predictions[j]=new AtomReliabilityR24.Position(pred.pHit,pred.pClass,inputs.frequency[j]);
                    List<Object> prob=new ArrayList<>();
                    for(double v:pred.pClass)prob.add(v);
                    batch.add("INSERT INTO r30_atomnet_forecast VALUES(?,?,?,?,?,?,?,?)",
                            issue,j+1,model.modelHash,target-1,JsonR27.write(prob),pred.pHit,at,open);
                }
                AtomPredrawR24.calibrate(db,state.datasetHash,window,target,cutoff,inputs);
                AtomPredrawR24.stage(batch,state,slot,82,frame,inputs,cutoff,at,open,234,1,window,model);
                apply(db,batch);
                assertEquals("10",count(db,"r30_atomnet_forecast"));assertEquals("1",count(db,"r24_atom_predraw"));
                try{db.execSQL("UPDATE r24_atom_predraw SET revision=235");fail("changed input");}
                catch(android.database.sqlite.SQLiteException immutable){assertTrue(immutable.getMessage().contains("R24_ATOM_ORIGINAL"));}
                try{AtomPredrawR24.stage(batch,state,slot,82,frame,inputs,cutoff,open,open,234,1,window,model);fail("late");}
                catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("CLOCK"));}
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.toString(),null,SQLiteDatabase.OPEN_READWRITE)){
                AtomPredrawR24.Inputs read=AtomPredrawR24.load(db,state,label);
                assertEquals(inputs.receipt,read.receipt);
                assertEquals(cutoff,read.cutoff);
                ResearchWriteQueueR27.Batch feedback=new ResearchWriteQueueR27.Batch();
                for(int j=0;j<10;j++){
                    assertArrayEquals(inputs.values[j],read.values[j],0);
                    AtomPredrawR24.feedback(feedback,state,label,read,j,(j+2)%10,235,open+1000);
                }
                apply(db,feedback);
                try(Cursor c=db.rawQuery("SELECT count(*),sum(selected),count(calibrated),sum(class_logloss)"
                        +" FROM r24_atom_feedback WHERE role='CALIBRATION'",null)){
                    assertTrue(c.moveToFirst());assertEquals(10,c.getInt(0));assertEquals(1,c.getInt(1));
                    assertEquals(0,c.getInt(2));assertTrue(c.getDouble(3)>0);
                }
                assertEquals(nextIssue,OnlineResearchWindowR30R1.firstOwed(db,state.datasetHash,issue,""));
                db.execSQL("INSERT INTO r34_atomnet_unavailable_label VALUES(?,?,?,?,?,?,?)",
                        new Object[]{state.datasetHash,nextIssue,window.id,236,open+60500,"TEST_TERMINAL",open+61000});
                assertEquals(TargetIssueResolver.fromSequenceOrdinalSU1(target+2),
                        OnlineResearchWindowR30R1.firstOwed(db,state.datasetHash,issue,""));
                db.execSQL("UPDATE r30_atomnet_forecast SET p_hit=-1 WHERE position=1");
                try{AtomPredrawR24.load(db,state,label);fail("corrupt original");}
                catch(IllegalStateException expected){assertTrue(expected.getMessage().contains("HIT_HEAD"));}
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
