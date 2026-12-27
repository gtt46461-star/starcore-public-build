package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.LineageReviewR24.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;

/** Deterministic controlled test, disconnected from all external actions.
 * The clock ahead of the device is deliberately ineligible at the device clock. */
@RunWith(AndroidJUnit4.class)
public class LineageDecisionR24AndroidTest {
    static void offer(SQLiteDatabase db,ResearchWriteQueueR27.Batch b,FrozenConfirmationR30.Task task,
                      ReplayDatasetR27 data,long historical)throws Exception{
        offer(db,b,task,data,historical,false);
    }
    static void offer(SQLiteDatabase db,ResearchWriteQueueR27.Batch b,FrozenConfirmationR30.Task task,
                      ReplayDatasetR27 data,long historical,boolean permutation)throws Exception{
        for(var s:MainlineChoiceStoreR31.DDL)db.execSQL(s);
        var child=task.champion.spec();
        record(db,child);
        try(var cache=new FeatureCacheR27(data)){
            var loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),cache,null,System::currentTimeMillis);
            loop.sourceCommit=BuildConfig.SOURCE_COMMIT_R26;loop.generation=task.generation;
            loop.creation.record(child.meta.idea,"attempts",21);
            loop.champion=child;loop.championTau=task.champion.temperature;
            PolicySpecR27 reference=signal(1);
            // Separate controlled scenario. Three prior slots determine the
            // reference set, with the same causal online updater and position.
            // The one-slot adaptive comparator remains the negative case.
            if(permutation)reference=reference.withAst(op("zscore",op("add",leaf("cross",2,1),
                    op("add",leaf("cross",3,1),leaf("cross",4,1)))),reference.meta);
            member(loop,child,task.champion.temperature,.19);member(loop,reference,1,.02);
            loop.pendingConfirmation=task;
            if(historical==0)LineageLedgerR24.offer(b,db,loop,null);
            else{
                var proposal=new Offer(new LineageSourceR24(db,task,null).compile(db,loop));
                b.guardAfter(w->{proposal.commit(w,historical);return 0;});
            }
        }
    }
    static void controlledSubsequentPeriod(SQLiteDatabase db,Window w,int i,long epoch)throws Exception{
        var p=new Period(db,w,i,"ok",epoch);
        p.pay(db);
        long ord=w.from+i;
        var label=SupportRowsR24.labels(db,ord,ord).get(p.issue);
        assertNotNull(label);
        var b=new ResearchWriteQueueR27.Batch();
        for(String id:w.ids()){
            var f=FreezeReturnR24.one(db,id,ord);
            var v=new FreezeReturnR24.Verdict(f,label,p.deadline+5000);
            assertEquals("VALID",v.reason);
            v.append(b,f);
            b.add("UPDATE r27_live_frozen SET hit=?,settled_at=? WHERE policy_hash=? AND target_ordinal=? AND hit=-1",
                    v.hit,v.settled,id,ord);
        }
        apply(db,b,true);
    }
    @Test public void originalConfirmationCannotSpendAnotherProgramsCalendarOrAChangedReceipt()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var t=ControlSupportR24AndroidTest.confirmed(db,System.currentTimeMillis()-2000,true);
            assertNotNull(text(db,"SELECT state FROM "+REQUEST),read(db,t.key));
            ControlSupportR24AndroidTest.serve(db);
            var id=text(db,"SELECT registration_experiment_id FROM r30_frozen_confirm WHERE task_key=?",t.key);
            var scope=ControlRegistryR24.scope(db,id);
            assertNotNull(scope);
            assertEquals("PENDING_FIXED_WINDOW",LineageDecisionR24.evaluate(db,scope,scope.first,System.currentTimeMillis()).reason);
            var w=book(db);
            assertNotNull(w);assertEquals(2,w.e.arms);
            apply(db,LineageObserverR24.route(db,w.at+1),true);
            long epoch=w.at+60000;
            for(int i=0;i<720;i++)controlledSubsequentPeriod(db,w,i,epoch);
            long at=RuntimeR27.latestOpen(db)+25000;
            for(int i=0;i<=PAGES;i++){
                var b=step(db,at);assertNotNull("stage "+i,b);apply(db,b,true);
            }
            var result=LineageDecisionR24.evaluate(db,scope,w.to,at);
            assertNull(result.reason,result.reason);
            Object receipt=JsonR27.parse(JsonR27.write(result.binding));
            assertTrue(LineageDecisionR24.valid(db,id,receipt,w.to,at));
            assertFalse(LineageDecisionR24.valid(db,id,receipt,w.to-1,at));
            System.out.println("R24_QUALITY_CONTROLLED "+JsonR27.write(java.util.Arrays.asList(
                    "qualityDecision","Q06|positive",true,LineageDecisionR24.valid(db,id,receipt,w.to,at))));
            assertFalse(LineageDecisionR24.valid(db,id,receipt,w.to,System.currentTimeMillis()));
            assertFalse(LineageDecisionR24.valid(db,scope.pair.random.id,receipt,w.to,at));
            assertFalse(LineageDecisionR24.valid(db,scope.pair.shuffled.id,receipt,w.to,at));
            var amended=new TreeMap<>(result.binding);amended.put("ticket",999L);
            assertFalse(LineageDecisionR24.valid(db,id,amended,w.to,at));
            assertFalse(LineageDecisionR24.valid(db,id,null,w.to,at));
            assertEquals(0,number(db,"SELECT count(*) FROM r27_certificate"));
            assertEquals(0,number(db,"SELECT count(*) FROM "+DbHelper.TABLE_TRADES));
            db.beginTransaction();
            try{
                db.execSQL("UPDATE r27_live_shadow SET temperature=temperature+0.01 WHERE policy_hash=?",new Object[]{id});
                assertFalse(LineageDecisionR24.valid(db,id,receipt,w.to,at));
            }finally{db.endTransaction();}
            assertTrue(LineageDecisionR24.valid(db,id,receipt,w.to,at));
            db.execSQL("INSERT INTO r30_pit_violation VALUES(?,?,'FORCED_INPUT_CHANGE','LIVE',?)",
                    new Object[]{w.ids()[1],w.from+104,at+1});
            assertFalse(LineageDecisionR24.valid(db,id,receipt,w.to,at+1));
            System.out.println("R24_QUALITY_CONTROLLED "+JsonR27.write(java.util.Arrays.asList(
                    "qualityDecision","Q06|negative",false,LineageDecisionR24.valid(db,id,receipt,w.to,at+1))));
            assertNull(step(db,at+2));
        }
    }
}
