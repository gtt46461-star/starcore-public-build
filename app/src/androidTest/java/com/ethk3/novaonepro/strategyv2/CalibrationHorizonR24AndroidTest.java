package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original;

/** Long, synthetic storage and equivalence test, no deployment or future credit. */
@RunWith(AndroidJUnit4.class)
public final class CalibrationHorizonR24AndroidTest {
    @Test public void windowRollsAcrossFiveThousandWithoutReplayingSelect()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original w=new Original(db,0,.31)){
            w.extend(db,0,5000,4,0);
            apply(db,w.plan(db,"PUBLISHED"),true);
            for(int i=5000;i<=5001;i++){
                w.extend(db,i,i+1,4,0);
                var fit=CalibrationCarryR24AndroidTest.matching(db,w);
                assertEquals(5000,fit.result.validationRows);
                assertEquals(2,fit.pages.dirty.size());
                var batch=new ResearchWriteQueueR27.Batch();
                assertEquals("PUBLISHED",CalibrationVersionR24.prepare(batch,fit,System.nanoTime()));
                assertTrue(batch.ops.size()<=64);
                apply(db,batch,true);
            }
            assertTrue(value(db,"SELECT count(*) FROM "+CalibrationCarryR24.TABLE)<=CalibrationCarryR24.MAX_PAGES);
            assertEquals(5002,value(db,"SELECT n FROM r27_eprocess WHERE policy_hash='"+w.policy+"'"));
            System.out.println("R24_CARRY_HORIZON controlledRows=5002 afterPageDrop="+
                    value(db,"SELECT sum(length(payload)) FROM "+CalibrationCarryR24.TABLE)+" bytes");
        }
    }

    @Test public void belowTargetLongStreamRetiresWithoutRenewingCalibration()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original w=new Original(db,5000)){
            var paid=StoreR27.readEprocess(db,w.policy);
            assertEquals(5000,paid.n);
            assertEquals(SequentialQualificationR27.NOT_BETTER,paid.state);
            assertEquals(1,value(db,"SELECT count(*) FROM r27_live_shadow WHERE status='RETIRED_TO_ARCHIVE'"));
            apply(db,w.plan(db,"CALIBRATION_EXPERIMENT_CHANGED"),true);
            assertEquals(0,value(db,"SELECT count(*) FROM "+CalibrationVersionR24.VERSION));
            System.out.println("R24_CARRY_RETIRED controlled=true n="+paid.n+" acts="+paid.acts+" hits="+paid.hits);
        }
    }
}
