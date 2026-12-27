package com.ethk3.novaonepro.r952;

import android.app.Application;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowStatFs;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.SearchR24Host.*;

/** Actual schema owner, writer, bundled assets, CP12 selection, queue and CP9
 * training. Linux SDK-34 SQLite. No Android timing or live authority. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,shadows={ShadowReopenR24Host.HostBlocks.class,
        ShadowReopenR24Host.RealDirectorySync.class,ShadowReopenR24Host.RealHostElapsed.class,
        SearchR24Host.CpuClock.class},packageName="com.starcore.research.r13.inspection")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class CatalogOwnerR35Host {
    private static final String PAIR=FactorStudyR24.TABLE;
    @Test public void actualCatalog()throws Exception{
        Application app=RuntimeEnvironment.getApplication();
        ShadowReopenR24Host.setup(app);
        ExecutorService worker=Executors.newSingleThreadExecutor();
        try{
            worker.submit(()->{
                File root=app.getDataDir().getCanonicalFile();
                FileStore fs=Files.getFileStore(root.toPath());
                int b=ShadowStatFs.BLOCK_SIZE;
                ShadowStatFs.registerStats(root,Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getTotalSpace()/b)),
                        Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUnallocatedSpace()/b)),
                        Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUsableSpace()/b)));
                run(app,System.getProperty("r35.study"));return true;
            }).get(3600,TimeUnit.SECONDS);
        }finally{worker.shutdownNow();}
    }
    // Separate offline schema construction from the one live registration.
    // The independent Android test keeps its original 150 second boot gate.
    private static DbStore registrationFixture(Application app)throws Exception{
        long start=System.nanoTime();
        DbStore store=new DbStore(app);
        boolean ready=false;
        try{
            while(!ResearchSchemaCoordinatorR926.ensureToReady(store.coordinatorForResearchR952(),8)){
                assertTrue(ResearchSchemaCoordinatorR926.summary(),System.nanoTime()-start<900_000_000_000L);
                Thread.sleep(15);
            }
            long elapsed=TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start);
            System.out.println("R35_HOST_SCHEMA_MS "+elapsed+" withinOriginalSetup="+(elapsed<=150000));
            ready=true;
            return store;
        }finally{if(!ready)store.close();}
    }
    private static String importOne(DbStore store){
        serviceWriter(store);
        ResearchWorkBudgetR927.Scope budget=ResearchWorkBudgetR927.enter(850);
        try{return MolecularToolWorldR947.importSeedBatchCP4(store,System.nanoTime()+775000000L);}
        catch(ResearchWorkBudgetR927.Yield pause){return "YIELD:"+pause.getMessage();}
        finally{ResearchWorkBudgetR927.leave(budget);}
    }
    private static long pulse(SQLiteDatabase db){return RuleStreamR24.number(db,"SELECT pulse FROM r24_rule_turn");}
    private static void prior(DbStore store){
        String source=store.getLatestDrawIssue();
        serviceWriter(store);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R35_HOST_PRIOR",db->{
            for(int p=1;p<=6;p++){
                CandidateAstR952 g=new CandidateAstR952(CandidateAstR952.Operator.RECENCY_BLEND,p,120);
                String intent=ResearchIntentLedgerR952.put(db,"FUTURE_DEFICIT","","N=0","STRICT_K3_HIT,BRIER","RECENCY_BLEND",1,source);
                db.execSQL("INSERT INTO r952_candidate(candidate_id,intent_id,ast,structural_hash,parent_id,state,"
                        +"future_n,created_issue,may_create_real,created_at) VALUES(?,?,?,?,'','NURSERY',0,?,0,?)",
                        new Object[]{"prior-"+p,intent,g.canonical,g.structuralHash,source,System.currentTimeMillis()});
            }
            return 6;
        });
    }
    /** A slow schema unit may yield across launches. The existing harness
     * closes the DbStore on failure. Never skip the original checks or claim
     * a first-start pass for a resumed run. */
    private static DbStore openAtom(Application app){
        for(int launch=1;;launch++){
            try{return R343TrainingNativeTest.open(app);}
            catch(AssertionError waiting){
                String reason=String.valueOf(waiting.getMessage());
                if(launch>=3||!reason.startsWith("INITIALIZING|cursor=")||!reason.endsWith("|error="))throw waiting;
                System.out.println("ATOM_OPEN FIRST_START_FAILED retryAfterClose="+launch+" reason="+reason);
            }
        }
    }
    private static void run(Application app,String which)throws Exception{
        System.out.println("R35_STUDY "+which+" SYNTHETIC HISTORICAL ONLY NO CURSOR OVERRIDE");
        if(Arrays.asList("atom","atomlive").contains(which)){
            com.ethk3.novaonepro.strategyv2.AtomOwnerR35Host.run(()->openAtom(app),which);return;
        }
        if(Arrays.asList("learner","crowded","handoff").contains(which)){LearnerR35Host.run(app,which);return;}
        if("origins".equals(which)){
            var prune=new com.ethk3.novaonepro.strategyv2.PruneLinkR24AndroidTest();
            prune.originalHarmfulArmRestartsGateAndReopensOneConsumption();
            System.out.println("R35_HOST_PRUNE ORIGINAL_REOPEN PASS");
            var frontier=new com.ethk3.novaonepro.strategyv2.TypedFrontierR24AndroidTest();
            frontier.lateArrivalBacklogDuplicateChildAndRealReceipt();
            frontier.malformedCooldownStaleDonorAndScopeReset();
            frontier.originalBirthGateRestoresAndPreservesOlderRejection();
            frontier.previousSelectorIsNotConsumedTwiceAndTargetInvalidationDoesNotBlameDonor();
            System.out.println("R35_HOST_TYPED FOUR_ORIGINAL_CASES PASS");
            return;
        }
        if("graph".equals(which)){
            Path destination=Path.of(Objects.requireNonNull(System.getenv("R35_HOST_OUTPUT")));
            try{
                new com.ethk3.novaonepro.strategyv2.GraphStudyR24AndroidTest().originalEventsAndGatesForEachView();
            }finally{
                try(DirectoryStream<Path> files=Files.newDirectoryStream(app.getCacheDir().toPath(),"r24-evidence-*.zip")){
                    for(Path capture:files)Files.copy(capture,destination.resolve("host-"+capture.getFileName()));
                }
            }
            return;
        }
        DbStore store="registered".equals(which)?registrationFixture(app):R343TrainingNativeTest.open(app);
        try{
            SQLiteDatabase db=store.readable();
            if("registered".equals(which)){
                com.ethk3.novaonepro.strategyv2.RegisteredLiveR24AndroidTest.exercise(store);
                assertTrue(count(db,"r35_promotion")>0);
                return;
            }
            if("foundry".equals(which)){
                com.ethk3.novaonepro.strategyv2.FoundryOwner35Test.exercise(store);
                return;
            }
            assertEquals(0,count(db,"draws"));
            assertEquals(0,count(db,"r952_candidate"));
            for(int i=0;i<3500&&!AtomCatalogImportCP12.completeCP12(db);i++){
                String value=importOne(store);
                if(i%64==0)System.out.println("ATOM "+i+" "+value);
            }
            assertTrue(AtomCatalogImportCP12.completeCP12(db));
            assertEquals(25350,count(db,"research_atom_spec_v2"));
            List<Models.Draw> history=syntheticMinimum();
            for(Models.Draw d:history){d.openTime=StageClock.due(d.issue);d.fetchTime=d.openTime+100;}
            assertEquals(541,R344B05CheckpointNativeTest.saveHistory(store,history));
            if(!"catalog".equals(which))prior(store);
            System.out.println("R35_PRIOR candidates="+count(db,"r952_candidate")+" pulse="+pulse(db));
        }finally{store.close();}
        store=R343TrainingNativeTest.open(app);
        try{
            SQLiteDatabase db=store.readable();String result="";
            for(int i=0;i<5000;i++){
                if("pair".equals(which)&&pulse(db)>=42&&count(db,PAIR)==0)break;
                if("catalog".equals(which)&&ModernSeedFactoryCP12.completeCP12(db)
                        &&count(db,"r24_seed_index")==4200)break;
                if("pair".equals(which)&&count(db,PAIR+" WHERE pair=0 AND state='REGISTERED'")==2)break;
                if("owner".equals(which)&&count(db,STUDY)>0&&count(db,FACTOR+" WHERE a.pair=0")==2)break;
                serviceWriter(store);
                if("owner".equals(which)){
                    ResearchWorkBudgetR927.Scope budget=ResearchWorkBudgetR927.enter(850);
                    try{result="DIRECTOR_ADVANCED="+ResearchDirectorR952.pulse(store,850);}
                    catch(ResearchWorkBudgetR927.Yield pause){result="YIELD";}
                    finally{ResearchWorkBudgetR927.leave(budget);}
                }else if(!ResearchDirectorR952.trainingQueueHasCapacityR65(db)&&!"catalog".equals(which)){
                    drainOne(store);result="TRAIN";
                }else result=importOne(store);
                if(i%32==0||result.startsWith("FACTOR")||result.startsWith("RULE"))
                    System.out.println("R35_IMPORT "+i+" "+pulse(db)+" "+result+" pairArms="+count(db,PAIR)+" "+meter(db));
            }
            System.out.println("R35_READBACK pulse="+pulse(db)+" "+meter(db)+" pairArms="+count(db,PAIR)
                    +" fitted="+count(db,FACTOR)+" rules="+count(db,STUDY));
            if("catalog".equals(which)){
                assertEquals(4200,ModernSeedFactoryCP12.verifiedMaterializedCountR343(db));
                assertEquals(4200,count(db,"r24_seed_index"));
                assertTrue(count(db,"r24_rule_compile")>=20);
            }else{
                assertEquals(6,count(db,"r952_candidate WHERE candidate_id LIKE 'prior-%' AND future_n=0 AND may_create_real=0"));
                assertEquals("Upgrade must get an ordinary paired study",2,count(db,PAIR+" WHERE pair=0 AND state='REGISTERED'"));
            }
            assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
        }finally{store.close();}
        if("catalog".equals(which))return;
        store=R343TrainingNativeTest.open(app);
        try{
            SQLiteDatabase db=store.readable();
            for(int i=0;i<2400&&count(db,FACTOR+" WHERE a.pair=0")<2;i++){
                drainOne(store);
                if(i%32==0)System.out.println("R35_TRAIN "+i+" completedArms="+count(db,FACTOR));
            }
            assertEquals(2,count(db,FACTOR+" WHERE a.pair=0 AND x.train_n=300 AND x.validation_n=120"
                    +" AND x.gradient_steps>0 AND x.weights_changed=1 AND c.future_n=0 AND c.may_create_real=0"));
            assertEquals(1,count(db,"(SELECT a.input,a.calendar FROM "+FACTOR+
                    " WHERE a.pair=0 GROUP BY a.input,a.calendar HAVING count(DISTINCT a.ast_hash)=2 AND count(DISTINCT x.model)=2)"));
            assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
            if("owner".equals(which))assertTrue(count(db,STUDY)>0);
            FactorSeedR35.requireMatched(db,0);
            assertEquals(2,count(db,FACTOR+" JOIN r35_atom_fit o ON o.artifact=x.artifact AND o.protocol=x.protocol"
                    +" WHERE a.pair=0 AND o.train_seen>0 AND o.validation_seen>0"));
            assertEquals(6,count(db,FACTOR+" JOIN r35_atom_input i ON i.protocol=x.protocol"
                    +" WHERE a.pair=0 AND i.origin='DRAW'"));
            assertEquals(0,count(db,"r35_atom_score"));
            Map<String,Object> observed=TrainingEvidenceR24.report(db);
            assertTrue(observed.containsKey("atomPathsR35"));
            assertTrue(observed.containsKey("seedConversionR35"));
            System.out.println("R35_MODEL_INPUT "+observed.get("atomPathsR35")+" "+observed.get("seedConversionR35"));
            System.out.println("R35_PAIR_REOPEN input="+read(db,"SELECT input FROM "+PAIR+" WHERE pair=0 LIMIT 1")
                    +" changed=2 noReal=true");
        }finally{store.close();}
    }
}
