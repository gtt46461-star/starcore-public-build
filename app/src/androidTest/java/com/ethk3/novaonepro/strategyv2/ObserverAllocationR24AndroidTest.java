package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static org.junit.Assert.*;

/** Engineering control. Use pinned synthetic history, a controlled three-program
 * population, the real page writer and a cold checkpoint read before allocation. */
@RunWith(AndroidJUnit4.class)
public final class ObserverAllocationR24AndroidTest {
    private static EvolutionLoopR27.Member member(EvolutionLoopR27 loop,Node formula,int position){
        var m=new EvolutionLoopR27.Member();
        m.spec=new PolicySpecR27(formula,position,PolicySpecR27.Rule.ALWAYS,0,0,1,false,0,0,
                IdeaFamilyR27.meta("I01","TEST",0,30,"probe"));
        m.tau=1;m.island=EvolutionLoopR27.island(m.spec);
        loop.refresh(m);loop.population.add(m);
        return m;
    }

    private static String publish(DbStore store,ResearchPoolR27.Worker worker,ReplayDatasetR27 d,
                                   RuntimeCoordinatorR26.Claim claim) throws Exception {
        String name=RuntimeR27.LOOP;
        var expected=EvolutionPublicationStoreR31.CursorState.capture(worker.ro,name);
        assertEquals(d.datasetHash,expected.dataset);
        var sink=new StoreR27.EvolutionSink(name,d.issues[d.size()-1]);
        try(var cache=new FeatureCacheR27(d);
            var controlled=new EvolutionLoopR27(new EvolutionLoopR27.Config(),cache,sink,System::currentTimeMillis)){
            Node first=leaf("freq",2,32);
            var a=member(controlled,first,2);
            var b=member(controlled,op("mul",constant(2),first),2);
            var c=member(controlled,first,3);
            assertFalse(a.hash().equals(b.hash()));
            assertNotNull(a.selectActionsR24);assertEquals(a.selectActionsR24,b.selectActionsR24);
            assertFalse(c.selectActionsR24.equals(a.selectActionsR24));
            assertTrue(new PolicyContrastR24(a.trace,controlled.context()).actions>0);
            controlled.generation=Math.toIntExact(expected.generation+1);
            sink.batch.add("INSERT OR REPLACE INTO r27_evolution_cursor(loop,generation,step,dataset_hash,rng_state,snapshot,updated_at) VALUES(?,?,?,?,?,?,?)",
                    name,controlled.generation,controlled.step,d.datasetHash,controlled.rng.state,
                    controlled.snapshot(),System.currentTimeMillis());
            try(var prepared=RuntimeR27.prepareEvolutionPublicationR344(worker.ro,sink,claim,BuildConfig.SOURCE_COMMIT_R26,expected)){
                // An otherwise plausible raw submission must be refused before
                // any writer sequence is taken, including on a valid lease.
                for(String op:new String[]{"EVOLUTION_STAGING_9_0","EVOLUTION_STEP_"+EvolutionLoopR27.STEPS[9]}){
                    try{
                        RuntimeR27.submit(worker,op,new ResearchWriteQueueR27.Batch(),false,prepared.id);
                        fail("Missing payload registration accepted");
                    }catch(IllegalStateException expectedFailure){
                        assertEquals("R24_EVOLUTION_ADMISSION_REQUIRED",expectedFailure.getMessage());
                    }
                }
                RuntimeR27.stageEvolutionR24(worker,prepared,9).publish();
            }
        }
        var cursor=EvolutionPublicationStoreR31.CursorState.capture(store.readable(),name);
        assertEquals(expected.generation+1,cursor.generation);
        assertTrue(cursor.snapshot.startsWith(EvolutionPublicationStoreR31.SNAPSHOT_PREFIX));
        return EvolutionPublicationStoreR31.resolveSnapshot(store.readable(),cursor.snapshot);
    }

    private static Map<String,String> read(SQLiteDatabase db){
        Map<String,String> kept=new TreeMap<>();
        try(Cursor c=db.rawQuery("SELECT policy_hash,spec_json,base_policy FROM r27_live_shadow WHERE status=?",
                new String[]{RuntimeR27.OBSERVE})){
            while(c.moveToNext()){
                assertEquals(RuntimeR27.observerId(c.getString(2)),c.getString(0));
                assertNull(kept.put(c.getString(0),c.getString(1)));
            }
        }
        return kept;
    }

    private static int rejectAlteredIndexes() {
        String[] alterations={
                "",
                "CREATE INDEX r29_base_history_r24 ON r27_live_shadow(global_index,base_policy)",
                "CREATE UNIQUE INDEX r29_base_history_r24 ON r27_live_shadow(base_policy,global_index)",
                "CREATE INDEX r29_base_history_r24 ON r27_live_shadow(base_policy,global_index) WHERE status IS NOT NULL",
                "CREATE INDEX r29_base_history_r24 ON r27_live_shadow(base_policy COLLATE NOCASE,global_index)",
                "CREATE INDEX r29_base_history_r24 ON r27_live_shadow(base_policy,global_index DESC)",
                "CREATE INDEX unreviewed ON r27_live_shadow(status)"
        };
        int rejected=0;
        for(String ddl:alterations){
            try(SQLiteDatabase test=SQLiteDatabase.create(null)){
                test.execSQL("CREATE TABLE r27_live_shadow(policy_hash TEXT PRIMARY KEY,status TEXT,base_policy TEXT,global_index INTEGER)");
                test.execSQL("CREATE INDEX r29_shadow_index_r24 ON r27_live_shadow(global_index)");
                test.execSQL("CREATE INDEX r29_role_r24 ON r27_live_shadow(status,policy_hash)");
                if(ddl.contains("unreviewed")){
                    test.execSQL("CREATE INDEX r29_base_history_r24 ON r27_live_shadow(base_policy,global_index)");
                    assertEquals(4,ObserverPublicationStoreR31.verifiedShadowIndexesR24(test).size());
                }
                if(!ddl.isEmpty())test.execSQL(ddl);
                try{
                    ObserverPublicationStoreR31.verifiedShadowIndexesR24(test);
                    fail("Altered index accepted");
                }catch(ObserverPublicationStoreR31.Dependency rejectedIndex){
                    assertTrue(rejectedIndex.getMessage().contains("R31_OBSERVER_UNREVIEWED_INDEX_ENVELOPE"));
                    rejected++;
                }
            }
        }
        return rejected;
    }

    @Test public void lateRejectionCannotBecomeAnAbsentFirstBirth() throws Exception {
        Field173NativeEvidence.run(R344PreparedDatasetTest.groupedCaseR24(true));
    }

    @Test public void reopenedCheckpointPublishesDistinctTracksOnce() throws Exception {
        Field173NativeEvidence.run(allocationR24());
    }

    public static Field173NativeEvidence.CheckedCase allocationR24(){
        return (app,checks)->{
            checks.equal(7,rejectAlteredIndexes(),"Unknown or altered observer keys rejected");
            DbStore store=new DbStore(app);
            try{
                String dataset=R343TypedRuleDonorAndroidTest.publishPinnedCursor(store);
                SQLiteDatabase db=store.readable();
                for(int unit=0;unit<300&&!LifecycleSchemaR31.ready(db);unit++){
                    store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                            DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                                    "R31_LIFECYCLE_SCHEMA_UNIT"),tx->LifecycleSchemaR31.advanceWithinMigration(tx).ready);
                }
                assertTrue(LifecycleSchemaR31.ready(db));
                assertTrue(ImprovementStoreR31.ready(db));
                R26PublicationDeviceTest.serviceControlBacklogR24(store);
                var d=ResearchInputPinR30R1.forDatasetOwnerR24(db,dataset).pin.data;
                checks.equal(4,ObserverPublicationStoreR31.verifiedShadowIndexesR24(db).size(),"Exact installed index contracts");
                checks.equal(dataset,d.datasetHash,"Verified pinned history");
                try(RuntimeR27 runtime=new RuntimeR27(store,R343TypedRuleDonorAndroidTest.TEST_OWNER)){
                    var worker=runtime.pool().new Worker(db,"R24-choice-publication");
                    var claim=R343TypedRuleDonorAndroidTest.claim(store,"r27-evolution");
                    RuntimeCoordinatorR26.bindBackgroundClaim(claim);
                    try{
                        String saved=publish(store,worker,d,claim);
                        try(var cache=new FeatureCacheR27(d);
                            var restored=EvolutionLoopR27.restore(saved,new EvolutionLoopR27.Config(),cache,null,System::currentTimeMillis)){
                            checks.equal(3,restored.population.size(),"All programs survived checkpoint");
                            checks.equal(2,ObserverTrajectoryR24.census(restored.population).get("distinctTracks"),
                                    "One trajectory alias and two distinct choices");
                            var order=new ArrayList<>(restored.population);
                            order.sort((a,b)->a.u!=b.u?Double.compare(b.u,a.u):a.hash().compareTo(b.hash()));
                            Map<String,String> expected=new TreeMap<>();
                            Set<String> signatures=new HashSet<>();
                            for(var m:order)if(signatures.add(m.selectActionsR24))
                                expected.put(RuntimeR27.observerId(m.hash()),m.spec.fullJson());
                            checks.equal(2,expected.size(),"Ranked representatives");
                            try(var frozen=ObserverPublicationStoreR31.freeze(restored,claim,()->false);
                                var p=ObserverPublicationStoreR31.prepare(db,frozen,claim,()->false)){
                                Map<?,?> groups=(Map<?,?>)p.envelope.get("explorationTracksR24");
                                checks.equal(1,groups.get("sameTrajectory"),"Shared exploratory slot");
                                checks.equal(2,groups.get("selected"),"Allocated exploratory slots");
                            }
                            runtime.refreshObservers(worker,restored);
                            checks.equal(expected,read(db),"Published exact programs");
                            runtime.refreshObservers(worker,restored);
                            checks.equal(expected,read(db),"Retry kept the same roster");
                            try(Cursor c=db.rawQuery("SELECT count(*) FROM r27_eprocess",null)){
                                assertTrue(c.moveToFirst());checks.equal(0,c.getInt(0),"No formal experiment");
                            }
                            checks.record("allocation",Map.of("synthetic",true,"programs",3,"unique",2,"indexRejections",7,
                                    "observers",new ArrayList<>(expected.keySet()),"formal",0));
                            checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",
                                    RuntimeObservationScopeR341.databaseIdentity(db),"Observer allocation has no target draw");
                        }
                    }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
                }
            }finally{store.close();}
        };
    }
}
