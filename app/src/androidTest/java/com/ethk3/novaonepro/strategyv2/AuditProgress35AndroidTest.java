package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Historical controls must move their actual cursor before taking an execution credit. */
public final class AuditProgress35AndroidTest {
    private static String text(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){
            assertTrue(sql,c.moveToFirst());return c.getString(0);
        }
    }
    private static String state(SQLiteDatabase db,String table){
        return text(db,"SELECT sum(generation)||'/'||count(checkpoint_hash)||'/'||(SELECT count(*) FROM su1_blob)"
                +"||'/'||(SELECT count(*) FROM su1_search_attempt) FROM "+table);
    }
    private static boolean turn(DbStore store,boolean audit,BudgetTokenSU1 token)throws Exception{
        if(WriterHoldFaultsR31.deferResearch())R344B05CheckpointNativeTest.drainWriter(store);
        String name=audit?"campaign-audit":"ablation";
        var claim=R343TypedRuleDonorAndroidTest.claim(store,"r35-test-"+name);
        RuntimeCoordinatorR26.bindBackgroundClaim(claim);
        try{return audit?CampaignAuditStoreSU1.advanceOne(store,token):ModelAblationStoreSU1.advanceOne(store,token);}
        finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
    }
    private static boolean empty(DbStore store,boolean audit,BudgetTokenSU1 budget)throws Exception{
        String table=audit?"su1_campaign_audit":"su1_model_ablation";
        String before=state(store.readable(),table);
        boolean yielded=false,credited=false;
        try{credited=turn(store,audit,budget);}catch(BudgetTokenSU1.Yield expected){yielded=true;}
        String after=state(store.readable(),table);
        System.out.println("R35_AUDIT_EMPTY table="+table+" before="+before+" after="+after+
                " credited="+credited+" yielded="+yielded);
        return !credited&&yielded&&before.equals(after);
    }
    private static void reject(DbStore store,boolean audit,BudgetTokenSU1 token,String reason)throws Exception{
        String table=audit?"su1_campaign_audit":"su1_model_ablation";
        String before=state(store.readable(),table);
        try{turn(store,audit,token);fail("unexpected audit credit "+reason);}
        catch(RuntimeException refusal){
            Throwable cause=refusal;
            while(cause!=null&&!String.valueOf(cause.getMessage()).contains(reason))cause=cause.getCause();
            if(cause==null)throw refusal;
        }
        assertEquals(reason,before,state(store.readable(),table));
        System.out.println("R35_AUDIT_REFUSED "+reason+" unchanged="+before);
    }
    private static void crossControls(DbStore store)throws Exception{
        var owner=store.coordinatorForResearchR952();
        var db=store.readable();
        String earliest="SELECT a.variant FROM su1_campaign_audit a WHERE NOT EXISTS "+
                "(SELECT 1 FROM su1_campaign_audit_cancelled x WHERE x.source_campaign=a.source_campaign "+
                "AND x.variant=a.variant) ORDER BY a.updated_at,a.source_campaign,a.variant LIMIT 1";
        String stale=text(db,earliest);
        int[] checks={0};
        var racing=new BudgetTokenSU1(60000,50000,()->{
            if(++checks[0]==3){
                owner.runAtomicWriteOrThrowF01("SU1_FOUNDRY_COMMIT",w->{
                    w.execSQL("INSERT INTO su1_campaign_audit_cancelled SELECT source_campaign,variant,"+
                            "'EXECUTION_KERNEL_CHANGED',? FROM su1_campaign_audit WHERE variant=?",
                            new Object[]{System.currentTimeMillis(),stale});return 0;
                });
            }
            return false;
        });
        reject(store,true,racing,"SU1_AUDIT_GENERATION_CAS");
        String other=text(db,earliest);
        assertNotEquals(stale,other);
        String checkpoint=text(db,"SELECT checkpoint_hash FROM su1_campaign_audit WHERE generation=1");
        String dataset=text(db,"SELECT dataset_blob FROM su1_model_ablation");
        int[][] data=CampaignStateSU1.unpack(CampaignStateSU1.localBlob(db,dataset));
        String wrongSeed=new ModelAblationSessionSU1(data,dataset,TrainingCodeIdentityR964.SHA256,12).checkpoint();
        var edit=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                "R35_SYNTHETIC_CROSS_AUDIT");
        owner.runAtomicWriteOrThrowF01(edit,w->{
            w.execSQL("UPDATE su1_campaign_audit SET generation=generation+1,checkpoint_hash=? "+
                    "WHERE variant=? AND generation=0",new Object[]{checkpoint,other});
            assertEquals("1",text(w,"SELECT changes()"));
            String alien=StrategyRepositorySU1.blob(w,wrongSeed,"SU1_MODEL_ABLATION_CHECKPOINT_V1",System.currentTimeMillis());
            w.execSQL("UPDATE su1_model_ablation SET generation=generation+1,checkpoint_hash=? "+
                    "WHERE phase='TRAIN'",new Object[]{alien});
            assertEquals("1",text(w,"SELECT changes()"));return 0;
        });
        reject(store,true,new BudgetTokenSU1(60000,50000,null),"SU1_AUDIT_SELECTED_IDENTITY");
        reject(store,false,new BudgetTokenSU1(60000,50000,null),"SU1_MODEL_AUDIT_PHASE_BINDING");
    }
    private static void seed(DbStore store)throws Exception{
        long until=System.nanoTime()+1800000000000L;
        var owner=store.coordinatorForResearchR952();
        while(!ResearchSchemaCoordinatorR926.ensureToReady(owner,8)){
            assertTrue(ResearchSchemaCoordinatorR926.summary(),System.nanoTime()<until);
            android.os.SystemClock.sleep(15);
        }
        var migration=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                "R35_SYNTHETIC_AUDIT_SETUP");
        owner.runAtomicWriteOrThrowF01(migration,w->{
            RuntimeSchemaR26.ensure(w);SchemaR27.ensure(w);
            R31FixtureSchemaOwners.installSu1WithinWriterR31(w);return 0;
        });
        long base=TargetIssueResolver.sequenceOrdinalSU1("202610220001");
        var history=new ArrayList<Models.Draw>();
        for(int i=0;i<4840;i++){
            var draw=new Models.Draw();
            draw.issue=TargetIssueResolver.fromSequenceOrdinalSU1(base+i);
            draw.openTime=StageClock.due(draw.issue);draw.fetchTime=draw.openTime+200;draw.numbers=new int[10];
            for(int j=0;j<10;j++)draw.numbers[j]=1+(j*3+i%7+i*i)%10;
            history.add(draw);
            if(history.size()==64||i==4839){
                assertEquals(history.size(),store.saveDraws(history));history.clear();
            }
        }
        if(WriterHoldFaultsR31.deferResearch())R344B05CheckpointNativeTest.drainWriter(store);
        var claim=R343TypedRuleDonorAndroidTest.claim(store,"r35-audit-source");
        RuntimeCoordinatorR26.bindBackgroundClaim(claim);
        try(var src=CampaignStateSU1.open(store)){
            assertNotNull(src);assertEquals(4840,src.foundry.valEnd);
            owner.runAtomicWriteOrThrowF01("SU1_FOUNDRY_COMMIT",w->{
                CampaignAuditStoreSU1.enqueue(w,src,System.currentTimeMillis());return 0;
            });
        }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
        assertEquals("5",text(store.readable(),"SELECT count(*) FROM su1_campaign_audit WHERE phase='SEARCH'"));
        assertEquals("1",text(store.readable(),"SELECT count(*) FROM su1_model_ablation WHERE phase='TRAIN'"));
    }
    @Test public void preemptionAndEmptyOptimizerStepsAreNotDurableProgress()throws Exception{
        var app=new R26RuntimeDeviceTest.Sandbox(ApplicationProvider.getApplicationContext());
        DbStore store=new DbStore(app);
        try{
            seed(store);
            boolean job=empty(store,true,new BudgetTokenSU1(60000,1000,()->true));
            boolean model=empty(store,false,new BudgetTokenSU1(60000,1,null));
            assertTrue("both owner paths withheld credit and checkpoint writes",job&&model);
            assertTrue(empty(store,false,new BudgetTokenSU1(60000,500,null)));
            for(boolean audit:new boolean[]{true,false}){
                String table=audit?"su1_campaign_audit":"su1_model_ablation";
                // Keep the optimizer in TRAIN for the subsequent cross-seed
                // test. LOCKED rows already have an immutable frozen hash.
                assertTrue(turn(store,audit,new BudgetTokenSU1(60000,audit?50000:8000,null)));
                if(!audit)assertEquals("TRAIN",text(store.readable(),"SELECT phase FROM "+table));
                String first=state(store.readable(),table);
                assertTrue(first,first.startsWith("1/1/"));
                String hash=text(store.readable(),"SELECT checkpoint_hash FROM "+table+" WHERE generation=1");
                String wire=CampaignStateSU1.localBlob(store.readable(),hash);
                assertEquals(hash,HashingSU1.text(wire));
                var body=com.ethk3.novaonepro.r952.StrictCanonicalJson.readContextObject(wire);
                if(!audit){
                    long steps=0;
                    for(Object v:(List<?>)body.get("updates"))steps+=((Number)v).longValue();
                    assertTrue(steps>0&&steps<384);
                    System.out.println("R35_REAL_OPTIMIZER_STEPS "+steps);
                }else assertTrue(((Number)body.get("attempts")).longValue()>0);
                assertTrue(empty(store,audit,new BudgetTokenSU1(60000,1,null)));
                assertEquals(first,state(store.readable(),table));
                System.out.println("R35_AUDIT_PROGRESS table="+table+" state="+first+" checkpoint="+hash);
            }
            crossControls(store);
            for(String t:new String[]{"su1_campaign_audit_open","su1_certificate","su1_alpha_reservation",
                    "su1_research_pool","trades"})assertEquals(t,"0",text(store.readable(),"SELECT COUNT(*) FROM "+t));
        }finally{store.close();R26RuntimeDeviceTest.remove(app.root);}
    }
}
