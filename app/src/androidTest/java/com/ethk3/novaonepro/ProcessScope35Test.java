package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.JsonR27;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ProcessScope35Test {
    static RuntimeObservationScopeR341 sample(String db,String epoch,long t){
        return new RuntimeObservationScopeR341("a".repeat(64),"b".repeat(40),epoch,"kernel-test",db,
                1800000000000L+t,t,null);
    }
    static final String OLD="0".repeat(24),NOW="1".repeat(24);
    @Test public void oldProcessMayNotCertifyCurrentHealthEvenOnSameBoot(){
        try(var db=SQLiteDatabase.create(null)){
            db.beginTransaction();
            try{
                RuntimeObservationScopeR341.installWithinTransaction(db);
                db.execSQL("CREATE TABLE "+RuntimeEventLedgerR926.TABLE_EVENT+
                        "(seq INTEGER PRIMARY KEY,target_issue TEXT,event_type TEXT,stage TEXT,event_id TEXT,payload_hash TEXT,game_code TEXT)");
                String id=RuntimeObservationScopeR341.databaseIdentity(db);
                String key="e".repeat(64);
                db.execSQL("INSERT INTO "+RuntimeEventLedgerR926.TABLE_EVENT+
                        " VALUES(1,'202612250529','SETTLED','COMMIT',?,?,?)",new Object[]{key,key,ReleaseManifestR926.GAME_CODE});
                var old=sample(id,OLD,300);
                db.execSQL("INSERT INTO "+RuntimeObservationScopeR341.EVENT_SCOPE+" VALUES(?,?,?,?,?,?,220,1800000000220)",
                        new Object[]{key,old.releaseId,old.sourceCommit,OLD,old.bootId,id});
                String start=JsonR27.write(sample(id,OLD,100).exportEnvelope()),end=JsonR27.write(old.exportEnvelope());
                var ok=RuntimeObservationScopeR341.businessReceiptsR344(db,start,end,true,sample(id,OLD,310));
                assertEquals("SCOPED_BUSINESS_RECEIPTS_OBSERVED",ok.get("status"));
                var after=RuntimeObservationScopeR341.businessReceiptsR344(db,start,end,true,sample(id,NOW,315));
                System.out.println("SYNTHETIC old process after restart="+after.get("status"));
                assertFalse(after.containsKey("receipts"));
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
    }

    @Test public void nativeExitSummaryRejectsDamagedForeignAndPreStartRecords(){
        String db=UUID.randomUUID().toString();
        var owner=sample(db,OLD,200);
        byte[] proof=ProcessExitR35.encode(owner,112,"main");
        long at=owner.sampleWallAt+500;
        var decoded=ProcessExitR35.decode(proof,112,"main",at);
        assertEquals(128,proof.length);assertEquals(owner.releaseId,decoded.get("releaseId"));
        assertEquals(OLD,decoded.get("processEpoch"));assertEquals(db,decoded.get("databaseIdentity"));
        assertNull(ProcessExitR35.decode(proof,113,"main",at));
        assertNull(ProcessExitR35.decode(proof,112,"other",at));
        assertNull(ProcessExitR35.decode(proof,112,"main",owner.sampleWallAt-1));
        assertNull(ProcessExitR35.decode(null,112,"main",at));
        proof[16]^=1;
        assertNull(ProcessExitR35.decode(proof,112,"main",at));
        String unbound=JsonR27.write(sample(RuntimeObservationScopeR341.UNRESOLVED,OLD,100).exportEnvelope());
        String assigned=RuntimeObservationScopeR341.bindProcessStartR35(unbound,owner);
        assertNotNull(assigned);
        assertEquals(JsonR27.write(sample(db,OLD,100).exportEnvelope()),assigned);
        assertNull(RuntimeObservationScopeR341.bindProcessStartR35(unbound,sample(db,NOW,300)));
        assertNull(RuntimeObservationScopeR341.bindProcessStartR35(assigned,sample(UUID.randomUUID().toString(),OLD,300)));
    }
}
