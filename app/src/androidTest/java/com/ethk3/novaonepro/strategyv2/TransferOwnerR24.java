package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.TransferBranchR24;
import static org.junit.Assert.*;

/** Claim the real feedback task in an isolated application store. */
public final class TransferOwnerR24 {
    private TransferOwnerR24(){}
    public static RuntimeCoordinatorR26.Claim claim(DbStore store){
        String owner="SYNTHETIC_R24_TRANSFER_"+java.util.UUID.randomUUID();
        return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R24_FEEDBACK_SESSION",db->{
            RuntimeCoordinatorR26.registerSessionR34(db,owner);
            var lease=RuntimeCoordinatorR26.claimWithinR31(db,"feedback",owner,"P2",null);
            assertNotNull(lease);
            RuntimeCoordinatorR26.requireFence(db,lease);
            return lease;
        });
    }
    public static void advance(DbStore store){
        var lease=claim(store);
        int effects=TransferBranchR24.advance(store,lease);
        System.out.println("R24_TRANSFER_EFFECTS "+effects);
        assertEquals(0,TransferBranchR24.advance(store,lease));
    }
}
