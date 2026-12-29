package com.ethk3.novaonepro;

import java.util.Collections;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.BuildIdentity.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;

/** Use a fresh, isolated fixture. The inspection package must decline production identity.
 * The original owner fixture also runs the positive and refusal paths with its existing inputs. */
public final class IdentityRoute35AndroidTest {
    @Test public void inspectionCannotStandInForAProductionIdentity(){
        DbStore store=DeferredFlow35AndroidTest.store("route"+UUID.randomUUID().toString().replace("-","").substring(0,16));
        try{
            assertTrue("inspection is not the original application",isHardBlock(verifyAndPersist(store.contextForR26(),store)));
            assertTrue(isHardBlock(currentStatus(store)));
            assertEquals("",NaturalDeploymentR24.identity(store.readable(),Long.MAX_VALUE));
        }finally{store.close();}
    }

    public static void exerciseOwner(DbStore store){
        assertEquals(AppConfig.PACKAGE_NAME,store.contextForR26().getPackageName());
        var context=store.contextForR26();
        var db=store.readable();
        var checks=verifyReport(context);
        for(CheckResult check:checks.checks)
            if(!check.passed)System.out.println("R35_INSTALL_REJECT "+check.id);
        assertEquals(STATUS_OK,checks.status);
        String observed=verifyAndPersist(context,store);
        assertEquals(STATUS_OK,observed);
        assertEquals(observed,currentStatus(store));
        assertEquals(10,checkedInstall(db,Long.MAX_VALUE).size());
        long verified=Long.parseLong(store.getState(STATE_VERIFIED_AT,""));
        assertTrue(checkedInstall(db,verified-1).isEmpty());
        var gate=new DecisionGateEngine();
        var history=rows(BASE,240);
        var accepted=gate.decide(store,null,history,Collections.emptyList(),Collections.emptyList(),observed);
        assertNotNull(accepted);
        assertEquals(AppConfig.DECISION_HOLD,accepted.decision);
        assertFalse(accepted.reasonSummary,accepted.reasonSummary.contains("V48_BUILD_IDENTITY_BLOCK"));
        db.execSQL("CREATE TRIGGER identity_test_ignore BEFORE INSERT ON "+DbHelper.TABLE_APP_STATE+
                " WHEN NEW.state_key='"+STATE_VERIFIED_AT+"' BEGIN SELECT RAISE(IGNORE); END");
        String rejected=verifyAndPersist(context,store);
        assertTrue(rejected,rejected.startsWith("BUILD_IDENTITY_ERROR:"));
        assertEquals(Long.toString(verified),store.getState(STATE_VERIFIED_AT,""));
        var denied=gate.decide(store,null,history,Collections.emptyList(),Collections.emptyList(),rejected);
        assertTrue(denied.reasonSummary,denied.reasonSummary.contains("V48_BUILD_IDENTITY_BLOCK"));
        db.execSQL("DROP TRIGGER identity_test_ignore");
        db.execSQL("UPDATE "+DbHelper.TABLE_APP_STATE+" SET state_value='1' WHERE state_key=?",new Object[]{STATE_HARD_BLOCK});
        assertTrue(isHardBlock(currentStatus(store)));
        assertEquals(STATUS_OK,verifyAndPersist(context,store));
        db.execSQL("UPDATE "+DbHelper.TABLE_APP_STATE+" SET state_value=CAST(state_value AS BLOB) WHERE state_key=?",
                new Object[]{STATE_PACKAGE});
        assertTrue(isHardBlock(currentStatus(store)));
        assertEquals(STATUS_OK,verifyAndPersist(context,store));
        db.execSQL("UPDATE "+DbHelper.TABLE_APP_STATE+" SET updated_at=updated_at+10 WHERE state_key=?",
                new Object[]{STATE_CODE_FINGERPRINT});
        assertTrue(isHardBlock(currentStatus(store)));
        assertEquals(STATUS_OK,verifyAndPersist(context,store));
        db.execSQL("UPDATE "+DbHelper.TABLE_APP_STATE+" SET state_value='different' WHERE state_key=?",new Object[]{STATE_DETAIL});
        assertTrue(isHardBlock(currentStatus(store)));
        store.setState("r811_schema_revision","old");
        assertTrue(isHardBlock(verifyAndPersist(context,store)));
        assertEquals("1",store.getState(STATE_HARD_BLOCK,"0"));
        store.setState("r811_schema_revision",Integer.toString(AppConfig.R811_SCHEMA_REVISION));
        assertEquals(STATUS_OK,verifyAndPersist(context,store));
        assertEquals(STATUS_OK,currentStatus(store));
        assertEquals("0",AnalysisAttempts35Test.text(db,"SELECT COUNT(*) FROM trades"));
        // The existing host owner models the production package. A registration
        // digest binds the installed observation only and is never a future row.
        String finalTime=store.getState(STATE_VERIFIED_AT,"");
        String expected=com.ethk3.novaonepro.strategyv2.HashingSU1.fields("INSTALLED_PREREGISTRATION_R24",
                AppConfig.PACKAGE_NAME,V51BuildManifest.VERSION_NAME,BuildConfig.SOURCE_COMMIT_R26,
                finalTime,checks.fingerprint);
        assertEquals(expected,NaturalDeploymentR24.identity(db,Long.MAX_VALUE));
        assertEquals("",NaturalDeploymentR24.identity(db,Long.parseLong(finalTime)-1));
        assertEquals("0",AnalysisAttempts35Test.text(db,"SELECT COUNT(*) FROM draws"));
        db.execSQL("UPDATE "+DbHelper.TABLE_APP_STATE+" SET state_value='prior.package' WHERE state_key=?",
                new Object[]{STATE_PACKAGE});
        assertEquals("",NaturalDeploymentR24.identity(db,Long.MAX_VALUE));
        assertTrue(isHardBlock(currentStatus(store)));
        System.out.println("R35_ROUTE_PROBE admitted="+accepted.blockCode+" failedRefresh="+denied.blockCode+" trades=0");
    }
}
