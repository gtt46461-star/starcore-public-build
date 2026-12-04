package com.ethk3.novaonepro;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import com.ethk3.novaonepro.strategyv2.StrategySchemaSU2;
import java.security.MessageDigest;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class R344B11DeliveryNativeTest {
    private static final String CERT =
            "d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7";

    @Test public void reopensInstalledIdentityAndCommittedRuntimeReceipt() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            PackageInfo installed = app.getPackageManager().getPackageInfo(
                    app.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
            checks.equal(ReleaseManifestR926.APPLICATION_ID, installed.packageName, "original production package");
            checks.equal((long) BuildConfig.VERSION_CODE, installed.getLongVersionCode(), "sealed version code");
            checks.equal(BuildConfig.VERSION_NAME, installed.versionName, "sealed version name");
            android.content.pm.Signature[] signers = installed.signingInfo.getApkContentsSigners();
            checks.equal(1, signers.length, "single production signer");
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(signers[0].toByteArray());
            String certificate = lowerHex(digest);
            checks.equal(CERT, certificate, "original release certificate");
            DbStore initial = new DbStore(app);
            String database;
            String expectedStatus;
            try {
                Field173NativeEvidence.prepareResearchSchema(initial);
                initial.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                        DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                                "R344_B11_ORIGINAL_STARTUP_SCHEMA"), db -> {
                            RuntimeSchemaR26.ensure(db);
                            StrategySchemaSU2.ensure(db);
                            SchemaR27.ensure(db);
                            return null;
                        });
                expectedStatus = BuildIdentity.verifyAndPersist(app, initial);
                checks.equal(BuildIdentity.STATUS_OK, expectedStatus, "installed runtime reports the original valid build identity");
                database = initial.readable().getPath();
            } finally {
                initial.close();
            }
            try (SQLiteDatabase reopened = SQLiteDatabase.openDatabase(database,null,SQLiteDatabase.OPEN_READONLY);
                 android.database.Cursor status = reopened.rawQuery("SELECT state_value FROM "
                         + DbHelper.TABLE_APP_STATE + " WHERE state_key=?", new String[]{BuildIdentity.STATE_STATUS})) {
                checks.require(status.moveToFirst(), "original build verifier committed a durable status");
                String persisted = status.getString(0);
                checks.equal(expectedStatus, persisted, "read same signed identity from persisted state");
                checks.require(!status.moveToNext(), "one durable build identity status");
                checks.record("installedVersion", installed.getLongVersionCode());
                checks.record("installedVersionName", installed.versionName);
                checks.record("sourceCommit", BuildConfig.SOURCE_COMMIT_R26);
                checks.record("certificate", certificate);
                checks.record("runtimeStatus", persisted);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC", RuntimeObservationScopeR341.databaseIdentity(reopened),
                        "signed application startup and independently reopened runtime receipt");
            }
        });
    }

    private static String lowerHex(byte[] bytes) {
        char[] result = new char[bytes.length * 2];
        String digits = "0123456789abcdef";
        for (int i=0; i<bytes.length; i++) {
            int value = bytes[i] & 0xff;
            result[2*i] = digits.charAt(value >>> 4);
            result[2*i+1] = digits.charAt(value & 0xf);
        }
        return new String(result);
    }
}
