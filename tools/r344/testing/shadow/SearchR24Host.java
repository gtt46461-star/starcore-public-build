package com.ethk3.novaonepro.r952;
import android.app.Application;
import android.system.Os;
import android.system.ErrnoException;
import android.system.OsConstants;
import java.nio.channels.FileChannel;
import org.robolectric.shadow.api.Shadow;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.R343TypedRuleDonorAndroidTest;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Local control only. Elapsed time is measured on Linux and is never an Android timing observation. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE, shadows={ShadowReopenR24Host.HostBlocks.class,ShadowReopenR24Host.RealDirectorySync.class,ShadowReopenR24Host.RealHostElapsed.class,SearchR24Host.CpuClock.class}, packageName="com.starcore.research.r13.inspection")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class SearchR24Host {
    @Implements(android.os.Debug.class)
    public static final class CpuClock{
        @Implementation public static long threadCpuTimeNanos(){
            return java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
        }
    }
    static long count(SQLiteDatabase db,String sql){return RuleStreamR24.number(db,"SELECT count(*) FROM "+sql);}
    static String read(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){return c.moveToFirst()?c.getString(0):null;}
    }
    @Test public void ordinaryImportAfterLegacyBoundary()throws Exception{
        Application app=RuntimeEnvironment.getApplication();
        ShadowReopenR24Host.setup(app);
        java.util.concurrent.ExecutorService exec=java.util.concurrent.Executors.newSingleThreadExecutor();
        try{exec.submit(()->{
            String pin=System.getProperty("r24.pin");
            if(Boolean.getBoolean("r24.foundry")||Boolean.getBoolean("r24.minimum")||pin!=null){
                // Robolectric reports zero bytes for unregistered paths. The
                // publication fixture opens a new DB below the host cache root.
                java.io.File root=((pin!=null||Boolean.getBoolean("r24.minimum"))?app.getDataDir():app.getCacheDir()).getCanonicalFile();
                java.nio.file.FileStore fs=java.nio.file.Files.getFileStore(root.toPath());
                final int unit=org.robolectric.shadows.ShadowStatFs.BLOCK_SIZE;
                org.robolectric.shadows.ShadowStatFs.registerStats(root,
                        Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getTotalSpace()/unit)),
                        Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUnallocatedSpace()/unit)),
                        Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUsableSpace()/unit)));
                System.out.println("HOST_STATFS "+fs.getUsableSpace());
                if(pin!=null){
                    // Run the original case body only. No instrumentation
                    // context or Android acceptance event is produced here.
                    Field173NativeEvidence.CheckedCase task=switch(pin){
                        case "expert" -> R344B06TrainingNativeTest.expertR24();
                        case "five" -> R344B06TrainingNativeTest.runtimeOwnerR24();
                        case "conflict" -> com.ethk3.novaonepro.strategyv2.R344PreparedDatasetTest.groupedCaseR24(true);
                        case "grouped" -> com.ethk3.novaonepro.strategyv2.R344PreparedDatasetTest.groupedCaseR24();
                        case "allocation" -> com.ethk3.novaonepro.strategyv2.ObserverAllocationR24AndroidTest.allocationR24();
                        case "unregistered" -> R343TypedRuleDonorAndroidTest.qualificationStudyR24(false);
                        case "qualification" -> R343TypedRuleDonorAndroidTest.qualificationStudyR24();
                        case "observers" -> R343TypedRuleDonorAndroidTest.observersR24();
                        case "resume" -> R343TypedRuleDonorAndroidTest.pinFlowR24(true);
                        case "pin" -> R343TypedRuleDonorAndroidTest.pinReopenR24();
                        case "refusal" -> R343TypedRuleDonorAndroidTest.pinRefusalR24();
                        case "cold" -> R343TypedRuleDonorAndroidTest.coldStartR24();
                        default -> throw new IllegalArgumentException("Unknown local control");
                    };
                    var checks=new Field173NativeEvidence.Checks();
                    long start=System.nanoTime();
                    task.run(app,checks);
                    checks.verifyComplete();
                    DbStore store=new DbStore(app);
                    try{
                        SQLiteDatabase db=store.readable();
                        assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
                        if("expert".equals(pin)||"five".equals(pin)){
                            String trained=ResearchTaskQueueR967.TABLE+" t JOIN r952_artifact a ON a.artifact_hash=t.result_hash"
                                    +" JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash"
                                    +" AND d.protocol_hash=t.stream_seq JOIN "+ResearchEvaluationRunR967.EVAL
                                    +" e ON e.learner_id=t.candidate_id AND e.source_artifact=a.artifact_hash"
                                    +" AND e.model_hash=a.payload_hash JOIN r952_candidate c ON c.candidate_id=t.candidate_id"
                                    +" WHERE t.status='COMPLETED' AND t.kind='TRAIN_CANDIDATE' AND c.future_n=0"
                                    +" AND c.may_create_real=0 AND a.training_kind='DEVELOPMENT_AST3'";
                            long n=count(db,trained);
                            assertEquals(0,count(db,ResearchPlatformStoreR929.TABLE_CERTIFICATE));
                            if("expert".equals(pin)){
                                assertEquals(3L,n);
                                assertEquals(900L,count(db,FrozenCandidateAdapterR958.PREDRAW));
                            }else assertTrue(n>=5);
                            System.out.println("HOST_PIN_ONLY "+pin+" frozen="+n+" caseMs="
                                    +(System.nanoTime()-start)/1000000+" no_real=true");
                            return true;
                        }
                        System.out.println("HOST_PIN_ONLY "+pin+" generations="+count(db,"r27_generation")
                                +" policies="+count(db,"r27_policy")+" replays="+count(db,"r27_replay_score")
                                +" lineage="+count(db,"r27_lineage")+" no_real=true");
                    }finally{store.close();}
                    return true;
                }
                if(Boolean.getBoolean("r24.minimum")){minimum(app);return true;}
                if(Boolean.getBoolean("r24.duty")){
                    new com.ethk3.novaonepro.strategyv2.R26PublicationDeviceTest().learnerOwnsOneStudyAcrossCampaignsR24();
                    return true;
                }
                java.util.List<String> families=new java.util.ArrayList<>(
                        com.ethk3.novaonepro.strategyv2.FamilyRegistryR26.ALL_FAMILIES_R31);
                com.ethk3.novaonepro.strategyv2.R26PublicationDeviceTest.exerciseControlsR24(224,families);
            }else exercise(app);
            return true;
        }).get("five".equals(System.getProperty("r24.pin"))?4800:1800,java.util.concurrent.TimeUnit.SECONDS);}
        finally{exec.shutdownNow();}
    }
    // This isolated fixture drives individual production lanes. Restore the
    // durable writer drain normally serviced by the outer scheduler instead
    // of spinning on refused admissions, purging records or raising a limit.
    static void serviceWriter(DbStore store){
        if(com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31.deferResearch()){
            R344B05CheckpointNativeTest.drainWriter(store);
            System.out.println("R24_CONTROL_WRITER_DRAINED");
        }
    }
    static String turn(DbStore store){
        serviceWriter(store);
        long until=System.nanoTime()+8000000000L;
        return MolecularToolWorldR947.importSeedBatchCP4(store,until);
    }
    static final String Q=ResearchTaskQueueR967.TABLE,W=RuleStreamR24.WORK;
    static String meter(SQLiteDatabase db){
        return "INDEX="+count(db,RuleStreamR24.INDEX)+" PROGRAM="+count(db,RuleSearchR24.PROGRAM)
                +" REGISTERED="+count(db,W+" WHERE state='REGISTERED'")
                +" ALL="+read(db,"SELECT group_concat(state||'/'||reason||'/'||n) FROM (SELECT state,reason,count(*) n FROM "+W+" GROUP BY state,reason)");
    }
    static void drainOne(DbStore store){
        serviceWriter(store);
        ResearchWorkBudgetR927.Scope scope=ResearchWorkBudgetR927.enter(1800);
        try{ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,System.nanoTime()+1800000000L);}
        catch(ResearchWorkBudgetR927.Yield pause){}
        catch(DatabaseCoordinator.WriteRejectedR31 e){if(!ModernSeedFactoryCP12.retryableTurnR24(e))throw e;}
        finally{ResearchWorkBudgetR927.leave(scope);}
    }
    static List<Models.Draw> syntheticMinimum(){
        // Synthetic regimes only. All graph inputs are taken from the previous
        // rows. Training and validation do not imply prospective success.
        Random generator=new Random(541031L);
        List<Models.Draw> history=new ArrayList<>();
        long start=System.currentTimeMillis()-540L*60000L-2000;
        for(int i=0;i<541;i++){
            Models.Draw d=new Models.Draw();
            d.issue=String.format(Locale.US,"20260910%04d",i+1);
            d.openTime=start+i*60000L;d.fetchTime=d.openTime+100;
            int shift=generator.nextInt(10);
            if(generator.nextInt(100)<72)shift=(i/37%2==0?8:4);
            for(int j=0;j<10;j++)d.numbers[j]=(j+shift)%10+1;
            assertTrue(d.isValid());history.add(d);
        }
        return history;
    }
    static void minimum(Application app)throws Exception{
        System.out.println("FRESH_541 SYNTHETIC HOST NO EXISTING DATABASE NO CURSOR OVERRIDES NO REAL");
        String source;DbStore store=R343TrainingNativeTest.open(app);
        try{
            SQLiteDatabase db=store.readable();
            assertEquals(0,count(db,"draws"));assertEquals(0,count(db,"r952_candidate"));
            assertEquals(0,count(db,"r24_fit_evidence"));
            boolean imported=false;
            for(int i=0;i<4000;i++){
                if(AtomCatalogImportCP12.completeCP12(db)){imported=true;break;}
                String result=turn(store);
                if(i%100==0)System.out.println("ATOM_MINIMUM "+i+" "+result);
            }
            assertTrue("Atom registry did not finish",imported);
            System.out.println("FRESH_CATALOG "+count(db,"research_atom_spec_v2"));
            assertEquals(0,count(db,"r952_candidate"));
            serviceWriter(store);
            assertEquals(541,R344B05CheckpointNativeTest.saveHistory(store,syntheticMinimum()));
            assertEquals(541,count(db,"draws"));source=store.getLatestDrawIssue();
            factorTurn(store,false);
            assertEquals(1,count(db,FactorStudyR24.TABLE+" WHERE pair=0 AND state='REGISTERED'"));
        }finally{store.close();}
        store=R343TrainingNativeTest.open(app);
        try{
            SQLiteDatabase db=store.readable();
            assertEquals(source,store.getLatestDrawIssue());
            for(int i=0;i<900&&count(db,FACTOR+" WHERE a.pair=0")<2;i++){
                long registered=count(db,FactorStudyR24.TABLE+" WHERE pair=0 AND state='REGISTERED'");
                String status="";
                if(registered<2&&ResearchDirectorR952.trainingQueueHasCapacityR65(db))status=turn(store);
                else drainOne(store);
                if(i%16==0)System.out.println("FRESH_TRAIN "+i+" "+registered+" "+status+" "+read(db,
                        "SELECT group_concat(kind||'/'||status||'/'||cursor||'/'||coalesce(last_error,'')) FROM "+Q
                        +" WHERE kind IN('TRAIN_CANDIDATE','FREEZE_CANDIDATE') AND status NOT IN('DONE','COMMITTED','COMPLETED')"));
            }
            assertEquals(2,count(db,FACTOR+" WHERE a.pair=0 AND a.source='"+source+"' AND t.position=3"
                    +" AND x.train_n=300 AND x.validation_n=120 AND x.gradient_steps>0 AND x.weights_changed=1"
                    +" AND t.calendar=a.calendar AND c.future_n=0 AND c.may_create_real=0"));
            assertEquals(1,count(db,"(SELECT a.input,a.calendar FROM "+FACTOR+
                    " WHERE a.pair=0 GROUP BY a.input,a.calendar HAVING count(DISTINCT a.ast_hash)=2 AND count(DISTINCT x.model)=2)"));
            assertEquals(541,count(db,"draws"));
            String future=TargetIssueResolver.next(source).targetIssue;
            assertEquals(2,count(db,FACTOR+" WHERE a.pair=0 AND u.first_issue='"+future+"' AND u.applied IS NULL"));
            System.out.println("FRESH_FIRST_ELIGIBLE "+future+" ageMs="+(System.currentTimeMillis()-store.getLatestDraw().openTime));
            ShadowCycleAndroidTest.exerciseSearchReadout(store,future);
            for(int i=0;i<160&&count(db,FACTOR+" WHERE a.pair=0 AND u.applied IS NOT NULL")<2;i++){
                String progress=ResearchLearningContinuityR912.pulse(store,1000L).status;
                if(i%5==0)System.out.println("FRESH_CAPTURE "+i+" "+progress);
            }
            assertEquals(2,count(db,FACTOR+" WHERE a.pair=0 AND u.applied IS NOT NULL"));
            try(Cursor c=db.rawQuery("SELECT a.arm,x.model,u.applied_issue,u.record_hash,a.input,a.calendar,a.protocol,"
                    +"a.ast_hash,t.distinct_actions,t.actions,s.ce,s.hits,x.train_n,x.gradient_steps,x.selected_steps,"
                    +"x.weights_changed,x.receipt,x.validation_n FROM "+FACTOR+" WHERE a.pair=0 ORDER BY a.side",null)){
                while(c.moveToNext()){
                    assertEquals(future,c.getString(2));
                    assertEquals(c.getString(3),ShadowCycleAndroidTest.verifyDevelopmentProofR24(store,future,c.getString(1)));
                    StringJoiner row=new StringJoiner(" ");
                    for(int j=0;j<c.getColumnCount();j++)row.add(c.getColumnName(j)+"="+c.getString(j));
                    System.out.println("FIRST_541 "+row+" actionsVerified=1200");
                }
            }
            assertNull(store.getDrawByIssue(future));assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
            // Drive the ordinary training wheel beyond the first frozen
            // forecast to pay both timing obligations. The development
            // frontier must be found again after a database reopen.
            for(int i=0;i<180&&count(db,FactorFrontierR24.FINAL)==0;i++){
                drainOne(store);
                if(i%10==0)System.out.println("R24_DEV_FRONTIER "+i+" "+read(db,
                        "SELECT group_concat(state||'/'||pass_no||'/'||next_index||'/'||reason) FROM "+DevelopmentScreenR24.CLOCK)
                        +" gaps="+read(db,"SELECT group_concat(why) FROM "+FactorFrontierR24.WAIT));
            }
            assertEquals(1,count(db,FactorFrontierR24.FINAL));
        }finally{store.close();}
        store=R343TrainingNativeTest.open(app);
        try{
            SQLiteDatabase db=store.readable();
            long now=System.currentTimeMillis();
            var comparison=new FactorFrontierR24.Group(db,0,now,null);
            comparison.verify(db,now);
            assertEquals(2,count(db,FactorFrontierR24.POINT+" WHERE pair=0"));
            for(var p:comparison.points){
                assertEquals(120,p.audit.selected);
                assertFalse(p.audit.canGrant);assertFalse(p.audit.independent);
                System.out.println("R24_QF02_REOPEN "+p.arm+" "+p.audit.identity+" "+comparison.outcomes[p.side]
                        +" count="+p.audit.selected+" hits="+p.audit.hits+" p95="+p.time.p95+" comparison="+comparison.comparison);
            }
            assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
        }finally{store.close();}
    }
    static void exercise(Application app)throws Exception{
        String task=null;
        {DbStore store=R343TrainingNativeTest.open(app);try{
            SQLiteDatabase db=store.readable();
            System.out.println("HOST ONLY, SYNTHETIC PREDRAW AND LEGACY CURSOR BOUNDARY. NO FUTURE EVIDENCE");
            assertEquals(1,ModernSeedFactoryCP12.verifiedMaterializedCountR343(db));
            assertEquals(15,count(db,ModernFamilyFactoryCP12.CURSOR));
            assertTrue(ModernFamilyFactoryCP12.hasOpenVariantsR342(db));
            // Reproduce the old terminal scheduler state only. No fake creation
            // or success rows. New work and cursor advancement belong to production.
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_TEST_BOUNDARY",w->{
                w.execSQL("UPDATE "+ModernFamilyFactoryCP12.CURSOR+" SET next_variant=40");return true;
            });
            assertFalse(ModernFamilyFactoryCP12.hasOpenVariantsR342(db));
            assertEquals(0,count(db,W));assertEquals(0,count(db,RuleSearchR24.PROGRAM));
            assertThrows(IllegalArgumentException.class,()->ModernFamilyFactoryCP12.prepare(db,CandidateAstR952.Family.FREQUENCY,40));
            System.out.println("BOUNDARY "+meter(db));
            for(int i=1;i<=140;i++){
                String result=turn(store);
                if(i%8==0||result.startsWith("RULE")||result.length()==64)System.out.println("IMPORT "+i+" "+result+" "+meter(db));
                if(result.matches("[a-f0-9]{64}")){task=result;break;}
            }
            assertNotNull(meter(db),task);
            assertEquals(task,read(db,"SELECT task_id FROM "+W+" WHERE state='REGISTERED'"));
            assertEquals("TRAIN_CANDIDATE",read(db,"SELECT kind FROM "+Q+" WHERE task_id='"+task+"'"));
            assertEquals(1,count(db,CreationLedgerR24.FORM));
        }finally{store.close();}}
        {DbStore store=R343TrainingNativeTest.open(app);try{
            SQLiteDatabase db=store.readable();String prefix=meter(db);
            assertEquals(task,read(db,"SELECT task_id FROM "+W+" WHERE state='REGISTERED'"));
            for(int i=0;i<64&&count(db,W+" WHERE state='REGISTERED'")<3;i++){
                String result=turn(store);
                if(i%8==0||result.startsWith("RULE")||result.length()==64)System.out.println("RESUME "+i+" "+result+" "+meter(db));
            }
            assertNotEquals(prefix,meter(db));assertEquals(3,count(db,W+" WHERE state='REGISTERED'"));
            String joined=W+" w JOIN "+RuleStreamR24.STREAM+" s ON s.rule=w.rule AND s.position=w.position";
            System.out.println("EXPERIMENT "+read(db,"SELECT group_concat(s.program||'/'||w.position||'/'||w.left_entry||'/'||w.right_entry) FROM "+joined+" WHERE w.state='REGISTERED'"));
            assertEquals("3",read(db,"SELECT count(DISTINCT rule) FROM "+W+" WHERE state='REGISTERED'"));
            assertEquals("1",read(db,"SELECT count(DISTINCT left_entry||'/'||right_entry) FROM "+W+" WHERE state='REGISTERED'"));
            fit(store,3);
            System.out.println("REDIRECTS "+count(db,RuleReactionR24.REQUEST));
            assertEquals(3,count(db,RuleReactionR24.REQUEST));
        }finally{store.close();}}
        {DbStore store=R343TrainingNativeTest.open(app);try{
            SQLiteDatabase db=store.readable();
            for(int i=0;i<64&&count(db,RuleReactionR24.RECEIPT)<3;i++){
                String result=turn(store);
                if(result.startsWith("RULE")||result.length()==64)System.out.println("REDIRECT "+i+" "+result+" "+meter(db));
            }
            assertEquals(3,count(db,RuleReactionR24.RECEIPT));
            assertEquals(0,count(db,RuleReactionR24.REQUEST+" r JOIN "+RuleReactionR24.RECEIPT+
                    " u USING(id) JOIN "+RuleSearchR24.DESIGN+" d ON d.mechanism=u.mechanism WHERE d.question=r.question"));
            assertEquals(3,count(db,RuleReactionR24.RECEIPT+" WHERE mechanism<>without_signal"));
            System.out.println("REDIRECTS_USED "+read(db,"SELECT group_concat(p.program) FROM "+RuleReactionR24.RECEIPT+
                    " u JOIN "+RuleSearchR24.PROGRAM+" p ON u.rule=p.rule"));
            String target=ShadowCycleAndroidTest.appendSearchBaseR24(store);
            ShadowCycleAndroidTest.exerciseSearchReadout(store,target);
            for(int i=0;i<16&&count(db,STUDY+" WHERE u.applied IS NOT NULL")<3;i++){
                String state=ResearchLearningContinuityR912.pulse(store,1000L).status;
                System.out.println("SCORE "+i+" "+state+" "+count(db,STUDY+" WHERE u.applied IS NOT NULL"));
            }
            assertEquals(3,count(db,STUDY+" WHERE u.applied IS NOT NULL"));
            try(Cursor c=db.rawQuery("SELECT x.model,u.record_hash,u.applied_issue FROM "+STUDY,null)){
                while(c.moveToNext()){
                    assertEquals(target,c.getString(2));
                    assertEquals(c.getString(1),ShadowCycleAndroidTest.verifyDevelopmentProofR24(store,target,c.getString(0)));
                    System.out.println("FIRST_DEVELOPMENT_USE "+c.getString(0)+" "+target+" "+c.getString(1)+" actions=1200");
                }
            }
            assertNull(store.getDrawByIssue(target));
            assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
            for(int i=0;i<160&&count(db,RuleTrialR24.TRIAL)<16;i++)turn(store);
            System.out.println("IMPORT_MILESTONE "+meter(db));
            assertTrue(count(db,RuleTrialR24.TRIAL)>=16);
            assertTrue(count(db,W+" WHERE state='REGISTERED'")>3);
            assertEquals(15,count(db,ModernFamilyFactoryCP12.CURSOR+" WHERE next_variant=40"));
            assertTrue(ModernSeedFactoryCP12.verifiedMaterializedCountR343(db)>651);
            assertEquals(16,RuleStreamR24.number(db,"SELECT count(DISTINCT mechanism) FROM "+RuleTrialR24.TRIAL));
            String sixteenth=read(db,"SELECT ast FROM "+RuleTrialR24.TRIAL+" ORDER BY rowid LIMIT 1 OFFSET 15");
            assertTrue(sixteenth.matches("[0-9a-f]{64}"));
            System.out.println("IMPORT_MECHANISM16 "+sixteenth);
            factorTurn(store,false);
        }finally{store.close();}}
        {DbStore store=R343TrainingNativeTest.open(app);try{
            factorTurn(store,true);
            SQLiteDatabase db=store.readable();
            assertEquals(4,count(db,FACTOR+" WHERE x.gradient_steps>0 AND x.validation_n=120 AND x.weights_changed=1"
                    +" AND c.future_n=0 AND c.may_create_real=0 AND a.calendar=t.calendar AND t.position=3"));
            assertEquals(2,count(db,FactorStudyR24.TABLE+" a JOIN "+FactorStudyR24.TABLE
                    +" b ON a.pair=b.pair AND a.side=0 AND b.side=1 AND a.source=b.source AND a.input=b.input"
                    +" AND a.protocol<>b.protocol AND a.ast_hash<>b.ast_hash AND a.calendar=b.calendar"));
            try(Cursor c=db.rawQuery("SELECT a.arm,a.source,a.ast_hash,t.calendar,t.distinct_actions,t.actions,"
                    +"s.ce,s.hits,x.train_n,x.gradient_steps,x.selected_steps,x.weights_changed,x.model,x.receipt,u.first_issue FROM "+FACTOR+" ORDER BY a.pair,a.side",null)){
                while(c.moveToNext()){
                    StringJoiner line=new StringJoiner(" ");
                    for(int i=0;i<c.getColumnCount();i++)line.add(c.getColumnName(i)+"="+c.getString(i));
                    System.out.println("PAIRED_FIT "+line);
                }
            }
            java.util.Map<String,Object> report=new java.util.TreeMap<>();
            FactorStudyR24.report(db,report);
            assertFalse(report.toString(),report.toString().contains("NOT_COMPARABLE"));
            assertTrue(report.containsKey("pairedFactorResearch"));
            String future=ShadowCycleAndroidTest.appendSearchBaseR24(store);
            ShadowCycleAndroidTest.exerciseSearchReadout(store,future);
            for(int i=0;i<80&&count(db,FACTOR+" WHERE u.applied IS NOT NULL")<4;i++){
                String result=ResearchLearningContinuityR912.pulse(store,1000L).status;
                if(i%4==0)System.out.println("PAIR_CAPTURE "+i+" "+count(db,FACTOR+" WHERE u.applied IS NOT NULL")+" "+result);
            }
            assertEquals(4,count(db,FACTOR+" WHERE u.applied IS NOT NULL"));
            try(Cursor c=db.rawQuery("SELECT a.arm,x.model,u.applied_issue,u.record_hash FROM "+FACTOR,null)){
                while(c.moveToNext()){
                    assertEquals(future,c.getString(2));
                    assertEquals(c.getString(3),ShadowCycleAndroidTest.verifyDevelopmentProofR24(store,future,c.getString(1)));
                    System.out.println("FIRST_FACTOR_USE "+c.getString(0)+" "+c.getString(1)+" "+future+" "+c.getString(3)+" actions=1200");
                }
            }
            assertNull(store.getDrawByIssue(future));
            assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
        }finally{store.close();}}
    }
    static final String STUDY="r24_program_form f JOIN r24_program_trace t ON f.protocol=t.protocol"
            +" JOIN r24_screen_score s ON t.artifact=s.artifact JOIN r24_fit_evidence x ON x.artifact=s.artifact"
            +" JOIN r24_fit_use u ON u.artifact=x.artifact AND u.model=x.model JOIN r952_candidate c ON c.candidate_id=x.candidate"
            +" JOIN r24_rule_work w ON w.ast_hash=c.structural_hash AND w.state='REGISTERED'";
    static final String FACTOR=STUDY.substring(0,STUDY.indexOf(" JOIN r24_rule_work"))+
            " JOIN "+FactorStudyR24.TABLE+" a ON a.ast_hash=c.structural_hash AND a.protocol=f.protocol AND a.state='REGISTERED'";
    static void factorTurn(DbStore store,boolean reopened){
        SQLiteDatabase db=store.readable();
        for(int i=0;i<2000;i++){
            long registered=count(db,FactorStudyR24.TABLE+" WHERE state='REGISTERED'");
            if(!reopened&&registered>=1)return;
            if(registered>=4&&count(db,FACTOR)>=4)break;
            if(registered<4&&ResearchDirectorR952.trainingQueueHasCapacityR65(db)){
                String value=turn(store);
                if(value.startsWith("FACTOR"))System.out.println("FACTOR_IMPORT "+value);
            }else{
                drainOne(store);
            }
            if(i%40==0)System.out.println("PAIR_DRAIN "+i+" "+read(db,"SELECT group_concat(arm||'/'||state||'/'||reason) FROM "+FactorStudyR24.TABLE)
                    +" applied="+count(db,FACTOR)+" "+meter(db));
        }
        assertEquals(4,count(db,FACTOR));
    }
    static void fit(DbStore store,int expected)throws Exception {
        SQLiteDatabase db=store.readable();
        long started=System.nanoTime();
        int budget=1800;
        for(int i=0;i<4000;i++){
            ResearchWorkBudgetR927.Scope scope=ResearchWorkBudgetR927.enter(budget);
            try{ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,System.nanoTime()+budget*1000000L);}
            catch(ResearchWorkBudgetR927.Yield pause){}
            catch(DatabaseCoordinator.WriteRejectedR31 e){if(!ModernSeedFactoryCP12.retryableTurnR24(e))throw e;}
            finally{ResearchWorkBudgetR927.leave(scope);}
            if(i%12==0){
                String summary=read(db,"SELECT group_concat(kind||'/'||status||'/'||cursor||'/'||coalesce(last_error,'')) FROM "+Q
                        +" WHERE kind IN('TRAIN_CANDIDATE','FREEZE_CANDIDATE')");
                System.out.println("TRAIN_TURN "+i+" wall_ms="+(System.nanoTime()-started)/1000000L+" "+summary);
                assertFalse(summary,summary.contains("FAILED_TERMINAL"));
            }
            if(count(db,STUDY)>=expected)break;
            if(i%4==0)Thread.sleep(12);
        }
        assertEquals(expected,count(db,STUDY));
        try(Cursor c=db.rawQuery("SELECT w.rule,f.ast,f.mechanism,t.calendar,t.result,t.distinct_actions,s.ce,s.hits,s.worst,"
                +"x.train_n,x.gradient_steps,x.selected_steps,x.weights_changed,x.model,x.receipt,u.first_issue,u.applied_issue,c.future_n,c.may_create_real"
                +" FROM "+STUDY+" ORDER BY w.rule",null)){
            while(c.moveToNext()){
                StringJoiner out=new StringJoiner(" ");
                for(int i=0;i<c.getColumnCount();i++)out.add(c.getColumnName(i)+"="+c.getString(i));
                System.out.println("LEARNER "+out);
                assertTrue(c.getInt(10)>0);assertEquals(0,c.getInt(17));assertEquals(0,c.getInt(18));assertTrue(c.isNull(16));
            }
        }
        assertEquals("1",read(db,"SELECT count(DISTINCT t.calendar) FROM "+STUDY));
        assertEquals(expected,Integer.parseInt(read(db,"SELECT count(DISTINCT f.structure) FROM "+STUDY)));
        assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
    }
}
