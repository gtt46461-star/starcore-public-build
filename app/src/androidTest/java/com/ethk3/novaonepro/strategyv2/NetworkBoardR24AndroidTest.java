package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.AtomReplayR27;
import com.ethk3.novaonepro.DbHelper;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.*;

/** Entirely synthetic, inside a disposable database. */
@RunWith(AndroidJUnit4.class)
public final class NetworkBoardR24AndroidTest {
    public static String fill(SQLiteDatabase db,boolean live,int positions)throws Exception{
        return fill(db,live,positions,positions>0);
    }
    static String fill(SQLiteDatabase db,boolean live,int positions,boolean opened)throws Exception{
        schema(db);
        for(String ddl:SchemaR27.sourceRevisionDefinitionsR31())db.execSQL(ddl);
        db.execSQL("INSERT INTO r30_live_source_revision VALUES(1,234)");
        db.execSQL("ALTER TABLE draws ADD COLUMN draw_hash_v2 TEXT");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R36_SETTLEMENT_TASK+
                "(target_issue TEXT,draw_issue TEXT,draw_hash TEXT,status TEXT,settlement_hash TEXT,completed_at INTEGER)");
        ReplayDatasetR27 d=data();
        AtomInputPlanR23 p=AtomInputPlanR23.prepare(d,d.knownAtR31[81]);
        AtomNetSessionR30 state=AtomNetSessionR30.rankedR24(p,233);
        long target=d.ordinals[81]+1,open=d.openTimeR31[81]+60000,cutoff=open-15000,at=open-12000;
        String issue=TargetIssueResolver.fromSequenceOrdinalSU1(target);
        ReplayDatasetR27 slot=d.append(new ReplayDatasetR27.Row(issue,target,
            new int[]{1,2,3,4,5,6,7,8,9,10},open,-1,ReplayDatasetR27.READER_ABI_R31,"TARGET_UNOBSERVED"));
        var window=new OnlineResearchWindowR30R1.Window(HashingSU1.text("card-window"),target,target+1439,cutoff-20000);
        var label=new OnlineResearchWindowR30R1.Label(issue,open,open+500,window,
                HashingSU1.text("R815_DRAW_V2|"+issue+"|3|4|5|6|7|8|9|10|1|2"),HashingSU1.text("card-settlement"),open+600,"COMPLETED");
        var model=new ModelSurfaceProviderR30.FrozenModelRef(state.trainer.net.encode(),target-1,cutoff-1000);
        var frame=AtomReplayR27.buildAsOf(slot,82,cutoff);
        var inputs=AtomPredrawR24.Inputs.from(frame.frame);inputs.live=live;
        if(positions>=0)db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
            window.id,state.datasetHash,HashingSU1.text(AtomNetSessionR30.OWNER),"ONLINE_RESEARCH",
            "fixture-commit",234,window.first,window.last,window.id,OnlineResearchWindowR30R1.STATUS,"{}",window.registeredAt});
        var b=new ResearchWriteQueueR27.Batch();
        if(live){
            for(int j=0;j<10;j++){
                var pred=state.trainer.net.forward(inputs.values[j],null);
                inputs.predictions[j]=new AtomReliabilityR24.Position(pred.pHit,pred.pClass,inputs.frequency[j]);
                List<Object> prob=new ArrayList<>();for(double v:pred.pClass)prob.add(v);
                b.add("INSERT INTO r30_atomnet_forecast VALUES(?,?,?,?,?,?,?,?)",
                    issue,j+1,model.modelHash,target-1,JsonR27.write(prob),pred.pHit,at,open);
            }
            AtomPredrawR24.calibrate(db,state.datasetHash,positions<0?null:window,target,cutoff,inputs);
        }
        AtomPredrawR24.stage(b,state,slot,82,frame,inputs,cutoff,live?at:open+1000,open,234,1,
                positions<0?null:window,live?model:null);
        apply(db,b);
        if(live&&opened){
            var original=AtomPredrawR24.load(db,state,label);
            var feedback=new ResearchWriteQueueR27.Batch();
            db.execSQL("INSERT INTO draws VALUES(?,?,?,0,3,4,5,6,7,8,9,10,1,2,?)",
                    new Object[]{issue,open,label.seen,label.drawHash});
            db.execSQL("INSERT INTO "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" VALUES(?,?,?,?,?,?)",new Object[]{
                    issue,issue,label.drawHash,label.settlementStatus,label.settlementHash,label.settledAt});
            for(int j=0;j<positions;j++)AtomPredrawR24.feedback(feedback,state,label,original,j,(j+2)%10,235,open+1000);
            apply(db,feedback);
        }
        return issue;
    }
    static NetworkBoardR24.Page read(SQLiteDatabase db){
        var c=NetworkBoardR24.read(db,new CancellationSignal());
        assertNotNull(c);assertFalse(c.error);
        assertEquals(c.scans,c.draws.size()+c.rebuilt+c.invalid);return c;
    }
    @Test public void fullyLinkedOriginalSurvivesReopenAndRejectsMismatchedSettlement()throws Exception{
        File file=File.createTempFile("network-record-",".db",androidx.test.core.app.ApplicationProvider
                .<android.content.Context>getApplicationContext().getCacheDir());
        try{
            String issue;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){issue=fill(db,true,10);}
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                var page=read(db);assertEquals(1,page.draws.size());var d=page.draws.get(0);
                assertEquals(issue,d.issue);assertTrue(d.complete());assertEquals(10,d.feedback());
                assertEquals((d.chosen+1)%10+1,d.opened());assertTrue(page.score("CALIBRATION").contains("/1"));
                assertEquals("无记录",page.score("RESEARCH_CHECK"));
                for(int j=0;j<10;j++){
                    assertEquals(3,Integer.bitCount(d.mask(j)));
                    assertTrue(d.mass(d.chosen-1)>=d.mass(j));
                }
                assertEquals(((d.mask(d.chosen-1)>>(d.opened()-1))&1)!=0,d.hit());
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READWRITE)){
                db.execSQL("UPDATE "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" SET settlement_hash='changed'");
                assertEquals(1,read(db).invalid);assertTrue(read(db).draws.isEmpty());
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void sevenFeedbackRowsCannotCountAndADamagedForecastIsExcluded()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fill(db,true,7);
            var page=read(db);assertEquals(1,page.draws.size());var d=page.draws.get(0);
            assertFalse(d.complete());assertEquals(7,d.feedback());assertEquals(0,d.opened());
            assertFalse(d.hit());assertEquals("待结",page.score("CALIBRATION"));
            db.execSQL("UPDATE r30_atomnet_forecast SET p_hit=2 WHERE position=10");
            assertEquals(1,read(db).invalid);assertTrue(read(db).draws.isEmpty());
        }
    }
    @Test public void openingAndLearningClocksAreNotInterchangeable()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fill(db,true,0);
            var a=read(db).draws.get(0);
            assertEquals("等待开奖结算",a.status());assertFalse(a.complete());
        }
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fill(db,true,0,true);
            var p=read(db);
            assertEquals("已开奖 · 等待十位反馈",p.draws.get(0).status());
            assertEquals(0,p.draws.get(0).opened());assertEquals("待结",p.score("CALIBRATION"));
            db.execSQL("UPDATE draws SET n9=2,n10=1");
            assertEquals(1,read(db).invalid);
        }
    }
    @Test public void olderBackfillsCannotPushARecentForecastOutOfThePage()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String issue=fill(db,true,10);
            // Intentionally invalid copies simulate 61 late older receipts.
            // They must remain excluded and cannot hide a recent valid row.
            long last=TargetIssueResolver.sequenceOrdinalSU1(issue);
            for(int j=1;j<=61;j++){
                db.execSQL("INSERT INTO r24_atom_predraw SELECT namespace,?,?,window_id,kind,model,through_ordinal,"
                        +"model_at,revision,schema_revision,cutoff,latest_known,frozen_at,deadline,history,clock,"
                        +"manifest,depth,chosen_position,inputs,receipt FROM r24_atom_predraw WHERE target=?",
                        new Object[]{TargetIssueResolver.fromSequenceOrdinalSU1(last-j),last-j,issue});
            }
            var p=read(db);assertEquals(60,p.scans);assertEquals(59,p.invalid);
            assertEquals(issue,p.draws.get(0).issue);assertEquals(1,p.draws.size());assertTrue(p.draws.get(0).complete());
            db.execSQL("INSERT INTO r33_atomnet_progress_head VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{AtomNetSessionR30.OWNER,"pub",HashingSU1.text("new-batch"),"state","abi",
                    "MATERIALIZE",0,10,0,0,0,0,"","",1,null,1000});
            assertEquals(0,read(db).scans);assertTrue(read(db).draws.isEmpty());
        }
    }
    @Test public void feedbackFromADifferentSettlementCannotReceivePartialCredit()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fill(db,true,7);
            db.execSQL("UPDATE "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" SET settlement_hash=?",
                    new Object[]{HashingSU1.text("different-completed-receipt")});
            var p=read(db);assertEquals(1,p.invalid);assertTrue(p.draws.isEmpty());
        }
    }
    @Test public void rebuildNeverBecomesAnObservedForecast()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fill(db,false,0);
            var p=read(db);assertTrue(p.draws.isEmpty());assertEquals(1,p.rebuilt);
            CancellationSignal stopped=new CancellationSignal();stopped.cancel();
            assertThrows(OperationCanceledException.class,()->NetworkBoardR24.read(db,stopped));
        }
    }
    @Test public void aFreezeOutsideAWindowHasNoOutcomeCredit()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fill(db,true,-1);
            var p=read(db);assertEquals(1,p.draws.size());
            assertTrue(p.draws.get(0).status().contains("登记窗外"));assertFalse(p.draws.get(0).complete());
            assertEquals("无记录",p.score("RESEARCH_CHECK"));
        }
    }
}
