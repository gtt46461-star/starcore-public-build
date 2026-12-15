package com.ethk3.novaonepro;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class TradeWireR24AndroidTest {
    @Test public void realSerializerRetainsTheOwnerContractAcrossReopen()throws Exception{
        DbStore store=new DbStore(ApplicationProvider.getApplicationContext());
        try{
            String contract=V51ChecksumEngine.sha256("contract"),compiled=V51ChecksumEngine.sha256("compiled");
            Models.Trade before=new Models.Trade();
            before.baseIssue="202611050044";before.targetIssue="202611050045";before.position=3;
            before.setNumbers(1,3,7);before.action="BET";before.statScope="REAL_TRADE";
            before.sourceType="REALTIME";before.isRealtimeReal=1;before.candidateHash=compiled;
            before.contractDecisionId=V51ChecksumEngine.sha256("id");
            before.authorizationId=OwnerLedgerR24AndroidTest.wire();before.authorizationValid=1;
            before.authorizedMode="BET";before.authorizedAt=1700000000000L;
            before.snapshotMaxIssue=before.trainedUntilIssue=before.baseIssue;
            before.createdAt=before.betTime=before.authorizedAt+1;
            before.rawP=.412;
            before.finalP=before.calibratedP=before.authorizationProbability=.367;
            before.contractStatus=ControlledRealContractAuditR922.FORMAL_EXACT_STATUS;
            before.contractValid=1;before.laneCandidate="CONTROLLED_PROBE";
            before.preDrawReasonFingerprint=before.v46ContractHash=contract;
            var encode=DbStore.class.getDeclaredMethod("tradeToValues",Models.Trade.class);encode.setAccessible(true);
            var decode=DbStore.class.getDeclaredMethod("readTrade",Cursor.class);decode.setAccessible(true);
            var values=(ContentValues)encode.invoke(store,before);
            values.put("_id",37L);
            assertEquals(contract,values.getAsString("pre_draw_reason_fingerprint"));
            assertEquals(contract,values.getAsString("v46_final_contract_hash"));
            assertEquals(before.laneCandidate,values.getAsString("v46_lane"));
            reopenInstalledSchema(store,values,before,decode);
            try(MatrixCursor cursor=new MatrixCursor(values.keySet().toArray(new String[0]))){
                var row=cursor.newRow();
                for(String name:cursor.getColumnNames())row.add(values.get(name));
                assertTrue(cursor.moveToFirst());
                Models.Trade after=(Models.Trade)decode.invoke(store,cursor);
                assertEquals(before.laneCandidate,after.laneCandidate);
                assertEquals(before.v46ContractHash,after.v46ContractHash);
                assertEquals(contract,after.preDrawReasonFingerprint);
                assertEquals(before.authorizationId,after.authorizationId);
                assertEquals(before.authorizedAt,after.authorizedAt);
                assertEquals(before.finalP,after.authorizationProbability,0);
                assertEquals(before.contractDecisionId,after.contractDecisionId);
                assertEquals(before.candidateHash,after.candidateHash);
                assertEquals(before.contractStatus,after.contractStatus);
                assertEquals(before.k3Mask,after.k3Mask);
            }
        }finally{store.close();}
    }

    // Exercise Android's real table, affinity and filtering without touching the owner's ledger.
    private static void reopenInstalledSchema(DbStore store,ContentValues values,Models.Trade original,
                                              java.lang.reflect.Method decode)throws Exception{
        android.content.Context app=ApplicationProvider.getApplicationContext();
        java.io.File copy=java.io.File.createTempFile("r24-wire-", ".db",app.getCacheDir());
        String schema;
        try(Cursor c=store.readable().rawQuery("SELECT sql FROM sqlite_master WHERE type='table' AND name=?",
                new String[]{DbHelper.TABLE_TRADES})){
            assertTrue(c.moveToFirst());schema=c.getString(0);
        }
        try{
            var filter=DbStore.class.getDeclaredMethod("filterValuesForTable",android.database.sqlite.SQLiteDatabase.class,
                    String.class,ContentValues.class);
            filter.setAccessible(true);
            try(var db=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(copy,null)){
                db.execSQL(schema);
                var actual=(ContentValues)filter.invoke(store,db,DbHelper.TABLE_TRADES,values);
                assertEquals(37,db.insertOrThrow(DbHelper.TABLE_TRADES,null,actual));
            }
            try(var db=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(copy,null);
                Cursor c=db.rawQuery(TradeHistoryR24.ORIGINAL_OWNER,new String[]{original.targetIssue});
                Cursor all=db.rawQuery("SELECT * FROM "+DbHelper.TABLE_TRADES,null)){
                assertTrue(all.moveToFirst());
                Models.Trade after=(Models.Trade)decode.invoke(store,all);
                assertEquals(original.snapshotMaxIssue,after.snapshotMaxIssue);
                assertEquals(original.trainedUntilIssue,after.trainedUntilIssue);
                assertEquals(original.rawP,after.rawP,0.0);
                assertEquals(original.createdAt,after.createdAt);
                assertEquals(original.baseIssue,after.baseIssue);
                assertEquals(original.position,after.position);
                assertEquals(original.k3Mask,after.k3Mask);
                assertEquals(original.laneCandidate,after.laneCandidate);
                assertEquals(original.v46ContractHash,after.v46ContractHash);
                assertEquals(original.preDrawReasonFingerprint,after.preDrawReasonFingerprint);
                assertEquals(original.authorizedAt,after.authorizedAt);
                assertEquals(original.authorizationProbability,after.authorizationProbability,0.0);
                assertEquals(original.contractDecisionId,after.contractDecisionId);
                assertTrue(TradeHistoryR24.owner(c,37,original.baseIssue,original.candidateHash,
                        original.v46ContractHash,original.contractDecisionId,original.authorizationId,3,1,3,7,
                        original.finalP,original.rawP,original.createdAt));
            }
        }finally{android.database.sqlite.SQLiteDatabase.deleteDatabase(copy);}
    }

    @Test public void archiveRulesCompileAgainstInstalledTables(){
        DbStore store=new DbStore(ApplicationProvider.getApplicationContext());
        try{
            // This cold-start probe times the full migration on CPU-only emulators.
            // The 180 s observation and the application's real deadlines remain separate.
            long started=System.nanoTime(),limit=started+2_400_000_000_000L;boolean first=true;
            while(!ResearchSchemaCoordinatorR926.ensureToReady(store.coordinatorForResearchR952(),8)){
                if(first&&System.nanoTime()-started>=180_000_000_000L){
                    first=false;android.util.Log.i("R24Migration","over180s "+ResearchSchemaCoordinatorR926.summary());
                }
                if(System.nanoTime()>=limit)fail(ResearchSchemaCoordinatorR926.summary());
                android.os.SystemClock.sleep(15);
            }
            android.util.Log.i("R24Migration","readyMs="+(System.nanoTime()-started)/1_000_000L);
            var db=store.readable();int seen=0;
            assertTrue(AuditRetentionR24.installed(db));
            for(var rule:RetentionTableRegistryCP12.ALL_INSTALLED){
                if(!AuditRetentionR24.revised(rule.table))continue;
                try(Cursor c=db.rawQuery("SELECT rowid FROM "+rule.table+" WHERE "+rule.eligibleSql+" LIMIT 1",
                        rule.args("202001010001",1577836800000L))){
                    assertFalse(rule.table,c.moveToFirst());seen++;
                }
            }
            assertEquals(AuditRetentionR24.INPUTS.size()+4,seen);
            long ordinal=TargetIssueResolver.sequenceOrdinalSU1("202001010001");
            var schedule=ExposureReportR24.schedule(db,System.currentTimeMillis(),null);
            assertTrue(new ExposureRowsR24(db,schedule,ordinal,ordinal+1,null).collect().isEmpty());
            assertNotNull(ExposureSegmentsR24.fence(db,"202001010001","202001010002"));
        }finally{store.close();}
    }
}
