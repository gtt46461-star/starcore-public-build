package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original;

/** Everything here is synthetic and outside operational performance. */
@RunWith(AndroidJUnit4.class)
public final class CalibrationCarryR24AndroidTest {
    static Fit matching(SQLiteDatabase db,Original world){
        long t=System.nanoTime();
        var warm=new Fit(db,world.shadow,null);
        long checkpoint=System.nanoTime();
        var full=world.fit(db);
        long finish=System.nanoTime();
        assertEquals(full.originals,warm.originals);
        assertEquals(full.input,warm.input);
        assertEquals(full.result.a,warm.result.a,0);
        assertEquals(full.result.b,warm.result.b,0);
        assertEquals(full.result.ece,warm.result.ece,0);
        assertEquals(full.result.validationRows,warm.result.validationRows);
        assertEquals(JsonR27.write(full.result.quality),JsonR27.write(warm.result.quality));
        assertEquals(QualificationCalibrationR24.summary(full),QualificationCalibrationR24.summary(warm));
        assertTrue(warm.pages.refreshed<=2*CalibrationCarryR24.PAGE);
        assertTrue(warm.pages.dirty.size()<=2);
        System.out.println("R24_CARRY controlled=true validation="+warm.result.validationRows+
                " rechecked="+warm.pages.refreshed+" warmNs="+(checkpoint-t)+" fullNs="+(finish-checkpoint)+
                " hash="+warm.input);
        return warm;
    }
    @Test public void nextPaidPeriodReopensWithoutTheEvolutionContext()throws Exception{
        File f=File.createTempFile("sealed-calibration-",".db");
        try{
            try(SQLiteDatabase initial=SQLiteDatabase.openOrCreateDatabase(f,null);Original w=new Original(initial,160)){
                apply(initial,w.plan(initial,"PUBLISHED"),true);
                var old=MainlineFreezeProofR31.calibrationBinding(initial,w.policy);
                assertEquals("BOUND",old.get("state"));
                assertThrows(Gap.class,()->new Fit(initial,w.shadow,null));
                w.extend(initial,160,161);
                assertFalse(MainlineFreezeProofR31.calibrationStillCommitted(initial,old));
                try(SQLiteDatabase read=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    var warm=matching(read,w);
                    assertEquals(1,warm.pages.refreshed);
                    var b=new ResearchWriteQueueR27.Batch();
                    assertEquals("PUBLISHED",prepare(b,warm,System.nanoTime()));
                    apply(read,b,true);
                    assertEquals("BOUND",MainlineFreezeProofR31.calibrationBinding(read,w.policy).get("state"));
                    assertEquals(2,value(read,"SELECT count(*) FROM "+VERSION));
                    apply(read,w.plan(read,"IDENTICAL_CHECK"),true);
                }
                w.extend(initial,161,162);
                assertEquals(2,matching(initial,w).pages.refreshed);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void changedOrMissingPagesAreNeverTrusted()throws Exception{
        for(String sql:new String[]{"DELETE FROM "+CalibrationCarryR24.TABLE+" WHERE slot=-1",
                "UPDATE "+CalibrationCarryR24.TABLE+" SET payload=zeroblob(length(payload)) WHERE slot=1",
                "UPDATE "+CalibrationCarryR24.TABLE+" SET hi=hi+1 WHERE slot=0",
                "UPDATE "+CalibrationCarryR24.TABLE+" SET original=lower(hex(zeroblob(32))) WHERE slot=0"}){
            try(SQLiteDatabase db=SQLiteDatabase.create(null);Original w=new Original(db,67)){
                apply(db,w.plan(db,"PUBLISHED"),true);
                db.execSQL(sql);w.extend(db,67,68);
                assertThrows(Gap.class,()->new Fit(db,w.shadow,null));
                assertEquals(1,value(db,"SELECT count(*) FROM "+VERSION));
                apply(db,w.plan(db,"PUBLISHED"),true);
                w.extend(db,68,69);
                assertEquals(5,matching(db,w).pages.refreshed);
            }
        }
    }
    @Test public void backlogAndCorrectionWaitForFreshOriginals()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original w=new Original(db,64)){
            apply(db,w.plan(db,"PUBLISHED"),true);
            w.extend(db,64,66);
            assertThrows(Gap.class,()->new Fit(db,w.shadow,null));
            apply(db,w.plan(db,"PUBLISHED"),true);
            w.extend(db,66,67);
            var batch=new ResearchWriteQueueR27.Batch();
            assertEquals("PUBLISHED",prepare(batch,matching(db,w),System.nanoTime()));
            db.execSQL("UPDATE r27_live_frozen SET settled_at=settled_at+1 WHERE target_ordinal="+Original.FIRST);
            assertThrows(Gap.class,()->apply(db,batch,true));
            assertThrows(Gap.class,()->new Fit(db,w.shadow,null));
            assertEquals(2,value(db,"SELECT count(*) FROM "+VERSION));
        }
    }

    @Test public void liveWorkerAdvancesQualifiedPrefixExactlyOnce()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original w=new Original(db,0,.31)){
            DecisionClockR24.ensure(db);
            long preparationStart=System.currentTimeMillis();
            long shift=preparationStart-Original.OPEN-60000L*319-1000;
            w.extend(db,0,249,4,shift);
            apply(db,w.plan(db,"PUBLISHED"),true);
            var old=MainlineFreezeProofR31.calibrationBinding(db,w.policy);
            assertEquals("BOUND",old.get("state"));
            w.extend(db,249,250,4,shift);
            var st=StoreR27.readEprocess(db,w.policy);
            assertEquals(250,st.acts);assertEquals(100,st.hits);System.out.println("R24_CARRY_GATE controlled=true logUp="+st.logUp+" target="+st.threshold());
            assertEquals(SequentialQualificationR27.ACCUMULATING,st.state);
            assertTrue(st.logUp<st.threshold());
            w.extend(db,250,319,4,shift);
            apply(db,w.plan(db,"PUBLISHED"),true);
            // Heavy controlled prefix creation can take several minutes on
            // an emulated CPU. Admit a *new* final controlled period only
            // now. No old freeze is moved, no deadline is extended and the
            // original test of the prior 319 paid opportunities is retained.
            long finalOpen=System.currentTimeMillis()-1000;
            long priorOpen=RuntimeR27.latestOpen(db);
            assertTrue(finalOpen>=priorOpen+60000);
            w.extend(db,319,320,4,finalOpen-Original.OPEN-60000L*319);
            assertEquals(finalOpen,RuntimeR27.latestOpen(db));
            st=StoreR27.readEprocess(db,w.policy);
            assertEquals(320,st.acts);assertEquals(128,st.hits);
            System.out.println("R24_CARRY_GATE controlled=true logUp="+st.logUp+" target="+st.threshold());
            assertEquals(SequentialQualificationR27.QUALIFIED,st.state);
            long head=Original.FIRST+319,deadline=RuntimeR27.latestOpen(db)+60000;
            assertFalse(MainlineFreezeProofR31.calibrationStillCommitted(db,old));
            QualificationInboxR29.Commit save=(operation,batch)->{
                assertEquals("CALIBRATION",operation);
                apply(db,batch,true);return true;
            };
            assertEquals(0,CalibrationCarryR24.advance(db,head,System.currentTimeMillis(),save));
            assertEquals(0,CalibrationCarryR24.advance(db,head-1,deadline,save));
            long offered=System.currentTimeMillis();
            long writes=CalibrationCarryR24.advance(db,head,deadline,save);
            long finished=System.currentTimeMillis();
            System.out.println("R24_CARRY_REAL_CLOCK controlled=true preparationMs="+(finalOpen+1000-preparationStart)
                    +" priorOpen="+priorOpen+" headOpen="+finalOpen+" offered="+offered+" returned="+finished
                    +" deadline="+deadline+" margin="+LiveShadowsR27.FREEZE_MARGIN_MS+" writes="+writes);
            assertEquals("remaining ms at offer="+(deadline-offered)+" at return="+(deadline-finished),1,writes);
            assertTrue(finished<deadline-LiveShadowsR27.FREEZE_MARGIN_MS);
            assertEquals(0,CalibrationCarryR24.advance(db,head,deadline,save));
            var current=MainlineFreezeProofR31.calibrationBinding(db,w.policy);
            assertEquals("BOUND",current.get("state"));
            assertEquals(head,current.get("prefixThrough"));
            assertEquals(w.fit(db).input,current.get("inputSha256"));
            assertEquals(3,value(db,"SELECT count(*) FROM "+VERSION));
            assertEquals(0,value(db,"SELECT count(*) FROM r27_certificate"));
        }
    }

    @Test public void aHighHitRateWithMiscalibratedPredictionsNeverProducesABinding()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original w=new Original(db,0)){
            w.extend(db,0,250,7,0);
            var st=StoreR27.readEprocess(db,w.policy);
            assertEquals(175,st.hits);assertEquals(250,st.acts);
            assertEquals(SequentialQualificationR27.QUALIFIED,st.state);
            var fit=w.fit(db);
            assertTrue(fit.result.ece>CertificateGateR27.MAX_ECE);
            apply(db,w.plan(db,"PUBLISHED"),true);
            assertEquals("WAIT_CALIBRATION_BINDING",MainlineFreezeProofR31.calibrationBinding(db,w.policy).get("state"));
        }
    }

    @Test public void withdrawalAfterSchedulingDoesNotRefreshThePublication()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original w=new Original(db,50)){
            var stamp=CalibrationCarryR24.watermark(db);
            apply(db,w.plan(db,"PUBLISHED"),true);
            w.extend(db,50,51);
            assertNotEquals(stamp,CalibrationCarryR24.watermark(db));
            var pending=matching(db,w);
            var batch=new ResearchWriteQueueR27.Batch();
            assertEquals("PUBLISHED",prepare(batch,pending,System.nanoTime()));
            db.execSQL("UPDATE r27_live_shadow SET status='RETIRED_TO_ARCHIVE' WHERE policy_hash=?",new Object[]{w.policy});
            assertThrows(Gap.class,()->apply(db,batch,true));
            apply(db,w.plan(db,"CALIBRATION_EXPERIMENT_CHANGED"),true);
            assertEquals(1,value(db,"SELECT count(*) FROM "+VERSION));
            assertFalse(CalibrationCarryR24.alreadyReviewed(db,w.policy));
        }
    }
}
