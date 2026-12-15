package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.Map;

/** Same package bridge for the isolated native readback. No permission or writer of its own. */
public final class FactoryArchiveProbeR24 {
    private FactoryArchiveProbeR24(){}
    public static String stage(SQLiteDatabase db, ResearchWriteQueueR27.Batch batch,
                               EvidenceContractStoreR31.Registration r,Map<String,Object> row,long at){
        return FactoryCapabilityStoreR31.original(db,batch,r,row,at);
    }
    public static String reopen(SQLiteDatabase db,EvidenceContractStoreR31.Registration r,Map<String,Object> row){
        return FactoryCapabilityStoreR31.verifyPrimary(db,r,(String)row.get("arm"),((Number)row.get("seed")).longValue());
    }
}
