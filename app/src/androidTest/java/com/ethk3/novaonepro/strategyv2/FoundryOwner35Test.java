package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.KernelLedgerR35.*;

/** Real engine, production writer and durable checkpoint files. Isolated fixture, no real decisions. */
public final class FoundryOwner35Test {
    private static long number(SQLiteDatabase db,String query){
        try(Cursor c=db.rawQuery(query,null)){assertTrue(query,c.moveToFirst());return c.getLong(0);}
    }
    private static long turn(DbStore store)throws Exception{
        if(WriterHoldFaultsR31.deferResearch())R344B05CheckpointNativeTest.drainWriter(store);
        RuntimeCoordinatorR26.Claim claim=R343TypedRuleDonorAndroidTest.claim(store,"r27-synthetic-foundry-r35");
        RuntimeCoordinatorR26.bindBackgroundClaim(claim);
        try{return FoundryCampaignR26.step(store,()->claim,new BudgetTokenSU1(30000,100000000,()->false));}
        finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
    }
    public static void exercise(DbStore store)throws Exception{
        DatabaseCoordinator.WriteContext migrate=DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.MIGRATION,"R35_SYNTHETIC_FOUNDRY_SCHEMA");
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migrate,w->{
            RuntimeSchemaR26.ensure(w);
            SchemaR27.ensure(w);
            R31FixtureSchemaOwners.installSu1WithinWriterR31(w);
            StrategySchemaSU2.ensure(w);
            HypothesisStoreR31.installWithinMigrationR31(w);
            return 0;
        });
        for(int page=0;page<16&&!ColdRebirthSchemaR34.readyR342(store.readable());page++){
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migrate,w->{
                LifecycleSchemaR31.advanceColdRebirthWithinMigrationR342(w);return 0;
            });
        }
        ColdRebirthSchemaR34.require(store.readable());
        SQLiteDatabase db=store.readable();
        assertEquals(0,number(db,"SELECT count(*) FROM draws"));
        long base=TargetIssueResolver.sequenceOrdinalSU1("202610220001");
        List<Models.Draw> history=new ArrayList<>();
        for(int i=0;i<128;i++){
            Models.Draw d=new Models.Draw();
            d.issue=TargetIssueResolver.fromSequenceOrdinalSU1(base+i);
            d.openTime=StageClock.due(d.issue);d.fetchTime=d.openTime+500;d.numbers=new int[10];
            for(int j=0;j<10;j++)d.numbers[j]=1+(j*3+i%7+i*i)%10;
            history.add(d);
        }
        assertEquals(history.size(),store.saveDraws(history));
        assertNotNull(FoundryCampaignR26.capture(store));
        assertEquals(0,turn(store));
        assertEquals(10,number(db,"SELECT count(*) FROM "+OFFER));
        assertEquals(5,number(db,"SELECT count(*) FROM "+OFFER+" o JOIN r26_candidate c "
                +"ON c.campaign_id=o.campaign AND c.policy_hash=o.policy AND c.status='READY' WHERE o.chosen=1"));
        assertEquals(0,number(db,"SELECT count(*) FROM "+USE));
        long seeds=number(db,"SELECT count(*) FROM r26_candidate WHERE operation='REGISTERED_SEED'");
        long accepted=0,steps=0;
        for(int n=0;n<180;n++){
            long worked=turn(store);steps+=worked;
            accepted=number(db,"SELECT count(DISTINCT e.kind) FROM "+USE+" e JOIN r26_candidate c ON c.policy_hash=e.policy "
                    +"WHERE e.kind LIKE 'R26F%' AND e.kind<>'R26F23' AND c.operation='REGISTERED_SEED' AND e.result IN('TRAINED','OBSERVED_TRANSITION','NO_OPTIMIZER_STEP')");
            if(n%10==0)System.out.println("R35_FOUNDRY_OWNER slice="+n+" steps="+steps+" seedKinds="+accepted+" issued="+seeds);
            if(accepted==23&&number(db,"SELECT count(*) FROM "+USE+" WHERE kind='MATCHING'")>0)break;
        }
        assertEquals(23L,accepted);
        assertEquals(5,number(db,"SELECT count(*) FROM "+USE+" e JOIN "+OFFER+" o "
                +"ON e.campaign=o.campaign AND e.policy=o.policy AND e.topology=o.topology WHERE o.chosen=1 AND e.result='TRAINED'"));
        assertEquals(1,number(db,"SELECT count(DISTINCT kernel) FROM "+USE+" WHERE kind IN('MATCHING','R26F17')"));
        assertEquals(2,number(db,"SELECT count(DISTINCT checkpoint) FROM "+USE+" WHERE kind IN('MATCHING','R26F17')"));
        assertEquals(0,number(db,"SELECT count(*) FROM "+USE+" e WHERE NOT EXISTS(SELECT 1 FROM r26_checkpoint_receipt r "
                +"WHERE r.checkpoint_hash=e.checkpoint AND r.policy_hash=e.policy AND r.state_hash=e.checkpoint_state)"));
        if(FamilyRegistryR26.legacyBinding().isEmpty())assertEquals(0,number(db,"SELECT count(*) FROM "+USE+" WHERE kind='R26F23'"));
        assertEquals(0,number(db,"SELECT count(*) FROM "+DbHelper.TABLE_REAL_TRADE_LEDGER));
        System.out.println("R35_FOUNDRY_FIRST_TRAIN SYNTHETIC reached="+accepted+" teacher="+FamilyRegistryR26.dependencyR31("F23")
                +" roles="+number(db,"SELECT count(*) FROM "+USE)+" explored="+number(db,"SELECT count(*) FROM "+FIRST)+" trade=0");
    }
    @Test public void actualOwnerFirstUse()throws Exception{
        R26RuntimeDeviceTest.Sandbox app=new R26RuntimeDeviceTest.Sandbox(ApplicationProvider.getApplicationContext());
        DbStore store=new DbStore(app);
        try{
            long deadline=System.nanoTime()+1800000000000L;
            while(!ResearchSchemaCoordinatorR926.ensureToReady(store.coordinatorForResearchR952(),8)){
                if(System.nanoTime()>=deadline)throw new AssertionError(ResearchSchemaCoordinatorR926.summary());
                android.os.SystemClock.sleep(15);
            }
            exercise(store);
        }finally{store.close();R26RuntimeDeviceTest.remove(app.root);}
    }
}
