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
}
