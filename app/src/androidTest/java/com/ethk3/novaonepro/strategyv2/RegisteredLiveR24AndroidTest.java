package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.R343TypedRuleDonorAndroidTest.TEST_OWNER;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Isolated clock / writer integration. No production certificate, authorization
 * or financial action is created. These results are excluded from future evidence. */
@RunWith(AndroidJUnit4.class)
public class RegisteredLiveR24AndroidTest {
    private static Models.Draw draw(long ordinal,long opened){
        Models.Draw d=new Models.Draw();
        d.issue=TargetIssueResolver.fromSequenceOrdinalSU1(ordinal);
        d.openTime=opened;d.fetchTime=opened+1;
        List<Integer> slots=new ArrayList<>();for(int i=1;i<=10;i++)slots.add(i);
        Collections.shuffle(slots,new Random(ordinal));
        for(int i=0;i<10;i++)d.numbers[i]=slots.get(i);
        return d;
    }
    private static long count(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(sql,c.moveToFirst());return c.getLong(0);}
    }
    static void bind(DbStore store){
        R344B05CheckpointNativeTest.drainWriter(store);
        RuntimeCoordinatorR26.bindBackgroundClaim(R343TypedRuleDonorAndroidTest.claim(store,"r27-live"));
    }
    @Test public void nextFutureTargetActuallyUsesTheRegisteredExperiment()throws Exception{
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);try{
                Field173NativeEvidence.prepareResearchSchema(store);
                exercise(store,checks);
            }finally{store.close();}
        });
    }
    public static void exercise(DbStore store)throws Exception{exercise(store,null);}
    private static void exercise(DbStore store,Field173NativeEvidence.Checks checks)throws Exception{
        // The runtime schema owner runs after the business research schema.
        var migration=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"R344_B05_CHECKPOINT_FIXTURE_SCHEMA");
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration,writer->{
            RuntimeSchemaR26.ensure(writer);SchemaR27.ensure(writer);return 0;
        });
        SQLiteDatabase db=store.readable();
        assertEquals(0,count(db,"SELECT count(*) FROM draws"));
        long head=TargetIssueResolver.sequenceOrdinalSU1("202611290749");
        long anchor=System.currentTimeMillis()-2000L;
        List<Models.Draw> rows=new ArrayList<>();
        for(int i=80;i>0;i--)rows.add(draw(head-i,anchor-i*60_000L));
        assertEquals(80,store.saveDraws(rows));
        var dev=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                RuntimeCoordinatorR26.controlContextR31("R344_B05_CASE_CLAIM"),
                writer->RegistrationQueueR24AndroidTest.pending(writer,false,32,1,StatsR27.sha256("test-dataset")));
        String policy=dev.champion.policyHash;
        try(RuntimeR27 owner=new RuntimeR27(store,TEST_OWNER)){
            ResearchPoolR27.Worker w=owner.pool().new Worker(db,"W09-live-research-test");
            R344B05CheckpointNativeTest.drainWriter(store);
            assertEquals(1,store.saveDraws(Collections.singletonList(draw(head,System.currentTimeMillis()-10))));
            bind(store);
            try{
                RuntimeR27.serveRegistrationR24(db,2,null,s->StatsR27.sha256("test ABI"),(op,b)->RuntimeR27.submit(w,op,b));
                assertNotNull(RegistrationProofR24.reopen(db,dev,StatsR27.sha256("test ABI")));
                long first=QualificationInboxR29.calendarStart(db,policy);
                assertEquals(head+1,first);
                long deadline=RuntimeR27.latestOpen(db)+60000;
                String issue=RuntimeR27.latestIssue(db);
                System.out.println("R24_GD1 registered first="+first+" prior="+issue+" deadlineLeft="+(deadline-System.currentTimeMillis()));
                assertEquals(1,LiveShadowsR27.freeze(owner,w,issue,head,deadline));
                assertEquals(0,LiveShadowsR27.freeze(owner,w,issue,head,deadline));
                var fact=FreezeReturnR24.one(db,policy,first);
                assertNotNull(fact);
                assertNull(fact.predraw());
                assertTrue(fact.f.frozen||fact.hold());
                assertEquals(1,count(db,"SELECT count(*) FROM r27_opportunity WHERE scheduled=1 AND frozen=1 AND settled=0"));
                assertEquals(0,count(db,"SELECT count(*) FROM r29_qual_receipt"));
                System.out.println("R24_GD1 predraw proof="+fact.proof+" act="+fact.f.act);
            }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
            var first=FreezeReturnR24.one(db,policy,head+1);
            long wait=first.end.wall+LiveShadowsR27.FREEZE_MARGIN_MS+100-System.currentTimeMillis();
            if(wait>0)Thread.sleep(wait); // real predraw lead in this controlled clock case
            assertEquals(1,store.saveDraws(Collections.singletonList(draw(head+1,System.currentTimeMillis()-2))));
            bind(store);
            try{
                // Exercise the production order. The first pass must consume
                // T, even though one paid opportunity cannot certify anyone.
                owner.new LiveTask().step(w);
                assertEquals(0,LiveShadowsR27.settle(owner,w,head+1));
                assertEquals(0,LiveShadowsR27.qualify(owner,w,head+1));
                assertEquals(1,count(db,"SELECT count(*) FROM r27_opportunity WHERE scheduled=1 AND frozen=1 AND settled=1"));
                try(Cursor c=db.rawQuery("SELECT gates_json FROM r27_certificate WHERE policy_hash=?",new String[]{policy})){
                    assertTrue(c.moveToFirst());
                    Map<?,?> gates=(Map<?,?>)JsonR27.parse(c.getString(0));
                    assertEquals(head+1,gates.get("throughOrdinal"));
                    System.out.println("R24_D127 head="+(head+1)+" paid="+gates.get("qualificationPrefix"));
                    assertEquals(head+1,gates.get("qualificationPrefix"));
                    Map<?,?> clock=(Map<?,?>)gates.get("decisionClockR24");
                    assertNotNull(clock);
                    assertEquals(first.f.ordinal,clock.get("registeredFirst"));
                    assertEquals(head+2,clock.get("decisionTarget"));
                    assertEquals(head+1,clock.get("drawHead"));
                    assertEquals(head+1,clock.get("paidThrough"));
                    assertEquals(1L,clock.get("consumed"));
                }
                assertNull(MainlineFreezeProofR31.read(db,head+2,System.currentTimeMillis()));
                assertTrue(DecisionClockR24.locked(db,head+2));
                var selected=MainlineChoiceStoreR31.current(db);
                assertTrue(selected.fallback());
                assertEquals(head+2,selected.effectiveFromOrdinal);
                owner.new LiveTask().step(w);
                assertEquals(selected.choiceId,MainlineChoiceStoreR31.current(db).choiceId);
                assertEquals(1,count(db,"SELECT count(*) FROM "+DecisionClockR24.TABLE+" WHERE id="+(head+2)));
                assertEquals(1,count(db,"SELECT count(*) FROM r27_live_frozen WHERE target_ordinal="+(head+2)));
                assertFalse(DecisionClockR24.locked(db,head+3));
                var settled=FreezeReturnR24.one(db,policy,head+1);
                assertTrue(settled.valid());
                assertEquals(first.proof,settled.proof);
                assertEquals(1,count(db,"SELECT count(*) FROM r29_qual_receipt"));
                assertEquals(1,count(db,"SELECT n FROM r27_eprocess WHERE last_ordinal="+(head+1)));
                assertEquals(0,count(db,"SELECT count(*) FROM r27_certificate WHERE status='ACTIVE'"));
                if(checks!=null){
                    long paid=count(db,"SELECT count(*) FROM r29_qual_receipt");
                    long active=count(db,"SELECT count(*) FROM r27_certificate WHERE status='ACTIVE'");
                    checks.require(settled.valid()&&paid==1&&active==0,"controlled shadow registration and settlement");
                    checks.database("ENGINEERING_SYNTHETIC",TargetIssueResolver.fromSequenceOrdinalSU1(head+1),
                            head,RuntimeObservationScopeR341.databaseIdentity(db));
                    checks.record("registeredFirst",first.f.ordinal);
                    checks.record("policyHash",policy);
                    checks.record("nextDecision",selected.choiceId);
                    checks.record("receiptCount",paid);
                    checks.record("verdict",settled.verdict.seal);
                    checks.record("originalProof",first.proof);
                    checks.record("activeCertificates",active);
                }
                System.out.println("R24_GD1 controlled label="+settled.verdict.seal+" receipts=1 originalProof="+first.proof+" formal=0");
            }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
        }
    }
}
