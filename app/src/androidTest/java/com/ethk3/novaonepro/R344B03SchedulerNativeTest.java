package com.ethk3.novaonepro;

import android.app.Instrumentation;
import android.content.Context;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.R344PreparedDatasetTest;
import com.ethk3.novaonepro.strategyv2.RuntimeCoordinatorR26;
import com.ethk3.novaonepro.strategyv2.RuntimeR27;
import java.io.File;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public final class R344B03SchedulerNativeTest {
    private static Context app() {return InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();}
    public static void emit(String key,JSONObject document) {
        Bundle status=new Bundle();status.putString(key,document.toString());
        InstrumentationRegistry.getInstrumentation().sendStatus(2,status);
    }

    /** Executed on the accepted predecessor. Cold-open and cover stages reuse the same routed private database. */
    @Test public void seedLegacySize() throws Exception {
        Context app=app();
        assertTrue(app.getApplicationInfo().dataDir.contains("/r30-instrumentation/R344-b03-cover-"));
        DbStore store=new DbStore(app);
        try{
            SQLiteDatabase db=store.readable();
            String path=db.getPath();
            assertTrue(path.startsWith(app.getApplicationInfo().dataDir+"/"));
            assertTrue("5GB fixture needs 5.1GB usable",new File(path).getUsableSpace()>5100000000L);
            Field173NativeEvidence.prepareResearchSchema(store);
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                    DatabaseCoordinator.WriteClass.MIGRATION,"R344_FIXTURE_OLD_SCHEMA"),tx->{
                com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.ensure(tx);
                com.ethk3.novaonepro.strategyv2.SchemaR27.ensure(tx);
                tx.execSQL("CREATE TABLE r344_engineering_size(id INTEGER PRIMARY KEY,data BLOB NOT NULL)");
                return null;
            });
            // Physical SQLite payload, on a disposable emulator. Commit one 8 MiB input at a time.
            try(SQLiteDatabase fill=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READWRITE)){
                for(int row=1;row<=597;row++){
                    fill.execSQL("INSERT INTO r344_engineering_size VALUES(?,zeroblob(8388608))",new Object[]{row});
                    if(row%16==0)checkpoint(fill);
                }
                checkpoint(fill);
            }
            JSONObject original=sizeFacts(db);
            assertTrue(original.getLong("logicalPayloadBytes")>=5000000000L);
            assertTrue(original.getLong("databaseFileBytes")>=5000000000L);
            original.put("installedVersion",app.getPackageManager().getPackageInfo(app.getPackageName(),0).getLongVersionCode());
            // Instrumentation is compiled from the candidate, while these assets belong to the installed predecessor.
            try (java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(
                    app.getAssets().open("diagnostics/build-identity-r31.json"),java.nio.charset.StandardCharsets.UTF_8))) {
                StringBuilder identity=new StringBuilder();
                for(String line;(line=reader.readLine())!=null;) {
                    assertTrue("Bounded installed identity",identity.length()+line.length()<131072);
                    identity.append(line);
                }
                original.put("source",new JSONObject(identity.toString()).getString("source_commit"));
            }
            emit("r344Legacy",original);
        }finally{store.close();}
    }

    private static void checkpoint(SQLiteDatabase db){
        try(android.database.Cursor c=db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)",null)){assertTrue(c.moveToFirst());}
    }

    public static JSONObject sizeFacts(SQLiteDatabase db) throws Exception {
        long rows=DatabaseUtils.longForQuery(db,"SELECT count(*) FROM r344_engineering_size",null);
        long bytes=DatabaseUtils.longForQuery(db,"SELECT sum(length(data)) FROM r344_engineering_size",null);
        return new JSONObject().put("fixture","DISPOSABLE_SQLITE_SIZE_FIXTURE").put("rows",rows)
                .put("logicalPayloadBytes",bytes).put("databaseFileBytes",new File(db.getPath()).length())
                .put("schemaVersion",db.getVersion())
                .put("verifiedSentinels",DatabaseUtils.longForQuery(db,"SELECT count(*) FROM r344_engineering_size WHERE id IN(1,299,597) AND hex(substr(data,4097,4))='00000000'",null));
    }

    @Test public void stopAfterCommittedUnit() throws Exception {R344PreparedDatasetTest.stopAfterCommittedUnit();}
    @Test public void observeColdReady() throws Exception {
        Context app=app();
        long start=SystemClock.elapsedRealtimeNanos();
        DbStore store=new DbStore(app);
        long mainReady=SystemClock.elapsedRealtimeNanos();
        ServiceHeartbeatStore service=new ServiceHeartbeatStore(app);
        service.setUserEnabled(true);
        RuntimeCoordinatorR26 owner=null;
        try{
            owner=new RuntimeCoordinatorR26(store);
            long deadline=SystemClock.elapsedRealtime()+240000;
            while ((owner.r27()==null || owner.r27()!=RuntimeR27.active()
                    || owner.healthSnapshotR31().processLiveness.equals("ALIVE_OWNER_INITIALIZING"))
                    && owner.isRunning() && SystemClock.elapsedRealtime()<deadline) SystemClock.sleep(40);
            assertNotNull("Research runtime registered",owner.r27());
            assertEquals(RuntimeR27.active(),owner.r27());
            RuntimeCoordinatorR26.RuntimeHealthSnapshot health=owner.healthSnapshotR31();
            assertTrue(owner.isRunning());
            assertFalse(health.processLiveness.equals("ALIVE_OWNER_INITIALIZING"));
            java.util.Map<?,?> readyReceipt=null;
            Object frames=StartupStageJournalR341.snapshot(app,"research").get("frames");
            for(Object frame:(java.util.List<?>)frames){
                java.util.Map<?,?> row=(java.util.Map<?,?>)frame;
                if(health.ownerEpoch.equals(row.get("owner")) && "OWNER_READY".equals(row.get("stage"))
                        && "END".equals(row.get("record")) && "VERIFIED".equals(row.get("outcome")))readyReceipt=row;
            }
            assertNotNull("This owner closed its startup journal",readyReceipt);
            long researchReady=SystemClock.elapsedRealtimeNanos();
            JSONObject actual=sizeFacts(store.readable());
            actual.put("mainReadyNs",mainReady-start).put("researchReadyNs",researchReady-start);
            actual.put("source",BuildConfig.SOURCE_COMMIT_R26).put("pid",android.os.Process.myPid());
            actual.put("epoch",ProcessBootIdentityR906.id()).put("owner",health.ownerEpoch).put("ownerReady",readyReceipt.get("outcome"));
            emit("r344Ready",actual);
        }finally{
            service.setUserEnabled(false);
            if(owner!=null)owner.closeAndReleaseStore();else store.close();
        }
    }
    @Test public void rejectsChangedStartupProof() throws Exception {R344PreparedDatasetTest.startupNegatives();}
    @Test public void retriesSamePreparedCursor() throws Exception {R344PreparedDatasetTest.backlogRetry();}
    @Test public void excludesEmptyResearchAndForeignFault() throws Exception {R344PreparedDatasetTest.placeholderRejected();}
    @Test public void joinsGroupedConsumption() throws Exception {R344PreparedDatasetTest.groupedConsumption();}
    @Test public void joinsOwnedOriginalAndReceipt() throws Exception {R344PreparedDatasetTest.realArtifactFunnel();}
}
