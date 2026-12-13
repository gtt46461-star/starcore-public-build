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
@Config(sdk=34,manifest=Config.NONE, shadows={ShadowReopenR24Host.HostBlocks.class,ShadowReopenR24Host.RealDirectorySync.class,ShadowReopenR24Host.RealHostElapsed.class}, packageName="com.starcore.research.r13.inspection")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class SearchR24Host {
    static long count(SQLiteDatabase db,String sql){return RuleStreamR24.number(db,"SELECT count(*) FROM "+sql);}
    static String read(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){return c.moveToFirst()?c.getString(0):null;}
    }
    @Test public void ordinaryImportAfterLegacyBoundary()throws Exception{
        Application app=RuntimeEnvironment.getApplication();
        ShadowReopenR24Host.setup(app);
        java.util.concurrent.ExecutorService exec=java.util.concurrent.Executors.newSingleThreadExecutor();
        try{exec.submit(()->{
            if(Boolean.getBoolean("r24.foundry")){
                // Robolectric reports zero bytes for unregistered paths. The
                // publication fixture opens a new DB below the host cache root.
                java.io.File root=app.getCacheDir().getCanonicalFile();
                java.nio.file.FileStore fs=java.nio.file.Files.getFileStore(root.toPath());
                final int unit=org.robolectric.shadows.ShadowStatFs.BLOCK_SIZE;
                org.robolectric.shadows.ShadowStatFs.registerStats(root,
                        Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getTotalSpace()/unit)),
                        Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUnallocatedSpace()/unit)),
                        Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUsableSpace()/unit)));
                System.out.println("HOST_STATFS "+fs.getUsableSpace());
                java.util.List<String> families=new java.util.ArrayList<>(
                        com.ethk3.novaonepro.strategyv2.FamilyRegistryR26.ALL_FAMILIES_R31);
                families.remove("F23");
                com.ethk3.novaonepro.strategyv2.R26PublicationDeviceTest.exerciseControlsR24(224,families);
            }else exercise(app);
            return true;
        }).get(1800,java.util.concurrent.TimeUnit.SECONDS);}
        finally{exec.shutdownNow();}
    }
    static String turn(DbStore store){
        long until=System.nanoTime()+8000000000L;
        return MolecularToolWorldR947.importSeedBatchCP4(store,until);
    }
    static final String Q=ResearchTaskQueueR967.TABLE,W=RuleStreamR24.WORK;
    static String meter(SQLiteDatabase db){
        return "INDEX="+count(db,RuleStreamR24.INDEX)+" PROGRAM="+count(db,RuleSearchR24.PROGRAM)
                +" REGISTERED="+count(db,W+" WHERE state='REGISTERED'")
                +" ALL="+read(db,"SELECT group_concat(state||'/'||reason||'/'||n) FROM (SELECT state,reason,count(*) n FROM "+W+" GROUP BY state,reason)");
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
                ResearchWorkBudgetR927.Scope scope=ResearchWorkBudgetR927.enter(1800);
                try{ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,System.nanoTime()+1800000000L);}
                catch(ResearchWorkBudgetR927.Yield pause){}
                catch(DatabaseCoordinator.WriteRejectedR31 e){if(!ModernSeedFactoryCP12.retryableTurnR24(e))throw e;}
                finally{ResearchWorkBudgetR927.leave(scope);}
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
