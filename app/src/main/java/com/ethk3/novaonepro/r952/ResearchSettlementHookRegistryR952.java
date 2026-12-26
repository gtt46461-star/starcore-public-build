package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Models;

/** Post-COMPLETED sidecar only; it never invokes SettlementEngine. */
public final class ResearchSettlementHookRegistryR952 {
    private ResearchSettlementHookRegistryR952() {}
    public static int dispatchCompleted(DbStore store, Models.Draw draw, String settlementHash, long completedAt) {
        if (store == null || draw == null || !draw.isValid()) return 0;
        // Both obligations were registered by the sole settlement writer.
        // A slow migration, model, post queue or diagnostic must not hold that gate.
        if(com.ethk3.novaonepro.SettlementExecutionGateR819.isActive()
                ||com.ethk3.novaonepro.RealtimePressureGateR811.hasActiveCriticalWork()){
            com.ethk3.novaonepro.strategyv2.RuntimeCoordinatorR26.wake();
            return 0;
        }
        try {
            return ResearchDirectorR952.onSettlementCompleted(store, draw, settlementHash, completedAt);
        } catch (RuntimeException failure) {
            // The production terminal already committed. Continuity replays this exact terminal.
            store.setState("r958_settlement_hook_error",draw.issue+"|"+failure.getClass().getSimpleName()+":"+String.valueOf(failure.getMessage()));
            return 0;
        }
    }
}
