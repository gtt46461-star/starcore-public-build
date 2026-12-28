package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class InstalledScope35Test {
    private static Map<String,Object> measure(String id,String owner,Map<String,Object> source) {
        var input=new ReportR27.R30Input(Collections.emptyMap(),Collections.emptyMap(),
                Collections.singletonMap(owner,source),Collections.emptyList());
        var result=new LinkedHashMap<String,Object>();
        MetricEvaluatorR29.currentMeasurement(input,id,result);
        return result;
    }
    @Test public void currentSourceCannotReuseMeasurementsFromThePriorInstall(){
        Map<String,Object> b=new LinkedHashMap<>();
        b.put("schema","R29_BASELINE_IDENTITY_1");b.put("status","MEASURED");
        b.put("versionCode",(long)BuildConfig.VERSION_CODE);b.put("versionName",BuildConfig.VERSION_NAME);
        b.put("applicationId",BuildConfig.APPLICATION_ID);b.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
        b.put("releaseManifestSha256",BuildConfig.RELEASE_MANIFEST_SHA256);
        b.put("installedApkSha256",StatsR27.sha256("fixture APK"));
        b.put("signingCertificateSha256",StatsR27.sha256("fixture public certificate"));
        assertEquals("PARTIAL",measure("M01","baselineIdentity",b).get("status"));
        Map<String,Object> bad=new LinkedHashMap<>();
        bad.put("versionCode",BuildConfig.VERSION_CODE-1L);bad.put("status","INCOMPLETE");
        bad.put("versionName",BuildConfig.VERSION_NAME+".old");
        bad.put("applicationId",BuildConfig.APPLICATION_ID+".other");
        bad.put("sourceCommit","e60d20a39ad3fcd6173761779d892e885d47242a");
        bad.put("releaseManifestSha256",StatsR27.sha256("prior manifest"));
        bad.put("schema",null);
        for(var v:bad.entrySet()){
            var stale=new LinkedHashMap<>(b);stale.put(v.getKey(),v.getValue());
            var observed=measure("M01","baselineIdentity",stale);
            assertEquals(v.getKey(),"FAIL",observed.get("status"));assertNull(observed.get("value"));
        }
    }
    @Test public void failedLedgerCannotReportFullRecordCoverage()throws Exception{
        var row=LegacyContinuityR27.preservation(R29BaselineTest.asset(),Collections.emptyMap());
        var measured=measure("M02","legacyPreservation",row);
        assertEquals("PARTIAL",measured.get("status"));assertEquals(1832L,measured.get("denominator"));
        row.put("ledgerComplete",false);
        var failed=measure("M02","legacyPreservation",row);
        assertEquals("FAIL",failed.get("status"));
        assertNull(failed.get("value"));assertNull(failed.get("numerator"));assertNull(failed.get("denominator"));
    }
}
