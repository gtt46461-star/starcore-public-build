package com.ethk3.novaonepro.strategyv2;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.DatabaseCoordinator.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.strategyv2.OnlineStructureR24AndroidTest.*;
import static org.junit.Assert.*;

/** The instrumentation runner grants one data directory to each class.
 * This scenario intentionally uses the same ending issue as the receipt
 * test. It needs a separate store, including its revision and journal. */
@RunWith(AndroidJUnit4.class)
public final class StructureCalendarR24AndroidTest {
    @Test public void currentCalendarComesFromCanonicalRowsAndExpiresOnKnownAtCorrection()throws Exception{
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try{
                var writer=store.coordinatorForResearchR952();
                var migration=WriteContext.of(WriteClass.MIGRATION,"R24_LIVE_STRUCTURE_PREPARE");
                long open=System.currentTimeMillis()-800,deadline=open+60_000;
                writer.runAtomicWriteOrThrowF01(migration,db->{
                    setup(db);
                    assertEquals("0",AtomLedgerR24AndroidTest.count(db,"draws"));
                    for(int i=-510;i<=0;i++)insert(db,i,open);
                    return 0;
                });
                var db=store.readable();
                assertEquals("511",AtomLedgerR24AndroidTest.count(db,"draws"));
                long revision=SchemaR27.liveSourceRevision(db),schema=SchemaR27.liveSourceSchemaVersion(db);
                assertNull(LiveShadowsR27.matchStructure(db,()->true,ORD,deadline,revision,schema));
                assertNull(LiveShadowsR27.matchStructure(db,()->false,ORD,deadline,revision,schema+1));
                assertNull(LiveShadowsR27.matchStructure(db,()->false,ORD-1,deadline,revision,schema));
                var current=LiveShadowsR27.matchStructure(db,()->false,ORD,deadline,revision,schema);
                assertNotNull(current);assertTrue(current.available>300);assertEquals(ORD,current.through);
                assertEquals(StoreR27.loadDatasetThrough(db,RuntimeR27.DATASET_ROWS,LAST).datasetHash,current.source);
                assertEquals(revision,current.revision);
                writer.runAtomicWriteOrThrowF01(migration,db2->{
                    db2.execSQL("UPDATE draws SET first_seen_at=? WHERE issue=?",new Object[]{deadline+1,LAST});
                    return 0;
                });
                long newRevision=SchemaR27.liveSourceRevision(db);
                assertTrue(newRevision>revision);
                assertNull(LiveShadowsR27.matchStructure(db,()->false,ORD,deadline,revision,schema));
                assertNull(LiveShadowsR27.matchStructure(db,()->false,ORD,deadline,newRevision,schema));
                checks.require(current.score>0,"Resolved the pending structure from settled positions");
                checks.record("syntheticCalendar",current.seal);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",RuntimeObservationScopeR341.databaseIdentity(db),
                        "Controlled migration and known-at correction only. No independent future or booking.");
            }finally{store.close();}
        });
    }
}
