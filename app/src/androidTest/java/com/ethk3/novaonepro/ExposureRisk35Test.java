package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ExposureReportR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public final class ExposureRisk35Test {
    static void sign(Map<String,Object> r){
        r.remove("evidenceSha256");
        r.put("evidenceSha256",HashingSU1.text(JsonR27.write(r)));
    }
    @Test public void digestCannotGiveSyntheticShortWindowANaturalQualityVerdict()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            ten(db,true);
            var initial=ExposureReportR24.read(db,END,null);
            check(initial);
            var changed=new LinkedHashMap<>(initial.formal);
            changed.put("qualityDecision","PASS");
            sign(changed);
            assertFalse("An unsigned decision cannot be promoted even with a matching digest",
                    ExposureReportR24.consistent(changed));
        }
    }
    @Test public void knownAndPendingKeepSeparateBoundsAfterReopening()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            ten(db,true);
            var result=ExposureReportR24.read(db,END,null);
            check(result);
            var risk=(Map<?,?>)result.formal.get("formalRiskR35");
            assertNotNull("Missing duration and pending risk on three real-ledger fixtures",risk);
            assertEquals(1/3d,risk.get("hitRateWorst"));
            assertEquals(2/3d,risk.get("hitRateBest"));
            assertEquals(1L,risk.get("longestSettledMisses"));
            assertEquals(2L,risk.get("longestIfPendingMiss"));
            assertEquals(1L,risk.get("longestIfPendingHit"));
            assertEquals(1L,risk.get("pending"));
            assertEquals(Boolean.FALSE,risk.get("canGrant"));
            var again=ExposureReportR24.read(db,END+MIN,null);
            assertEquals(11L,again.formal.get("periods"));
            assertEquals(risk.get("longestSettledMisses"),((Map<?,?>)again.formal.get("formalRiskR35")).get("longestSettledMisses"));
            var changed=new LinkedHashMap<>(result.formal);
            var edit=new LinkedHashMap<String,Object>();
            risk.forEach((k,v)->edit.put(k.toString(),v));
            edit.put("hitRateBest",1.0);
            changed.put("formalRiskR35",edit);
            sign(changed);
            assertFalse(ExposureReportR24.consistent(changed));
        }
    }
    @Test public void removingConsentCannotHideAnyLaterScheduledTarget()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            ten(db,true);
            db.beginTransaction();
            try{
                RealConsentR24.change(db,null,"",END+1);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            var report=ExposureReportR24.read(db,END+20*MIN,null);
            assertEquals(10,report.periods);
            assertEquals(30,report.allDue);
            assertEquals(20,report.paused);
            assertTrue(ExposureReportR24.consistent(report.formal));
            var metric=ExposureViewsR24AndroidTest.metric(report.formal);
            assertEquals(3L,metric.get("numerator"));
            assertEquals(30L,metric.get("denominator"));
            assertEquals(.10,metric.get("value"));
            assertEquals(.30,metric.get("activeCoverage"));
            assertEquals(20L,metric.get("paused"));
            assertEquals(false,metric.get("targetMet"));
            assertEquals(false,metric.get("observationFloorMet"));
            assertEquals("INSUFFICIENT",metric.get("qualityDecision"));
            var legacy=new LinkedHashMap<>(report.formal);
            legacy.remove("formalRiskR35");
            sign(legacy);
            var before=ExposureViewsR24AndroidTest.metric(legacy);
            assertEquals(10L,before.get("denominator"));
            assertEquals(.30,before.get("value"));
            assertEquals("INSUFFICIENT",before.get("qualityDecision"));
        }
    }
}
