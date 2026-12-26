package com.ethk3.novaonepro;

import java.util.*;
import com.ethk3.novaonepro.research.slowstage.*;
import com.ethk3.novaonepro.FrozenRouteLedger.Arm;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.SettlementReceipt35Test.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static org.junit.Assert.*;
import org.junit.Test;

public final class TrialPipeline35Test {
    static String next(String i){return TargetIssueResolver.next(i).targetIssue;}
    static Models.Draw draw(Fixture f,String issue,int n,boolean settle){
        var d=rows(issue,1).get(0);d.id=f.d.id+n;
        for(int k=0;k<10;k++)d.numbers[k]=(k+10-n%10)%10+1;
        tx(f.main,()->add(f.main,d,true));
        if(settle)settlement(f,d);
        return d;
    }
    static void settlement(Fixture f,Models.Draw d){
        var db=f.main;
        String rev=sha("trial-settlement-"+d.issue),hash=DrawHashR36.sha256V2(d);long due=d.openTime;
        tx(db,()->{
            db.execSQL("INSERT INTO "+TASK+"(target_issue,draw_issue,status,created_at,updated_at,completed_at,draw_hash,settlement_hash)"
                +" VALUES(?,?,?,?,?,?,?,?)",new Object[]{d.issue,d.issue,NO,due+150,due+200,due+200,hash,rev});
            assertTrue(RuntimeEventLedgerR926.appendWithinTransaction(db,
                RuntimeEventHooksR926.settlementEventR35(d.issue,rev,NO,hash)));
        });
    }
    static void first(Fixture f){
        setup(f.main);f.insert();f.run(1000);var a=f.run(1001);
        assertEquals(a.toString(),"DURABLE",a.get("actionAck"));
        assertEquals(a.toString(),"DURABLE",a.get("trialAck"));
        assertNotNull(f.connection.trials().action(TARGET));
    }
    @Test public void temporaryWeightsEqualIndependentlyLearnedCheckpointAndRealNextRead()throws Exception{
        try(var f=new Fixture(48)){
            first(f);var store=f.connection.trials();
            String current=TARGET,previous="seed";int projections=0;
            for(int n=1;n<=5;n++){
                long t=n*60000L;draw(f,current,n,true);
                assertEquals("DURABLE",f.run(t+250).get("receiptAck"));
                var early=f.run(t+251);String upcoming=next(current);
                assertEquals(early.toString(),"DURABLE",early.get("trialAck"));
                assertEquals(previous,store.head());assertNull(store.versionFor(current));
                assertNull(store.projection(upcoming));
                var action=store.action(upcoming);
                if(n>=2)assertEquals(early.toString(),"ELIGIBLE",action.reason);
                f.run(t+3999);assertNull(store.projection(upcoming));
                var inline=f.run(t+4000);
                if(n>=2){
                    assertEquals(inline.toString(),"DURABLE",inline.get("projectionAck"));
                    assertEquals("TEMPORARY_ONLY",inline.get("projection"));
                    projections++;
                }
                assertEquals(previous,store.head());
                var projected=store.projection(upcoming);
                f.run(t+4200);assertEquals(previous,store.head());
                f.run(t+6000);var update=f.run(t+7000);
                assertNotNull(update.toString(),store.versionFor(current));
                var published=store.model(store.head());
                assertEquals(previous,published.prior);assertTrue(published.continuous);
                assertEquals(StageClock.due(current),published.through);
                var weights=TrialStateR35.Models.from(published);
                assertEquals(n,weights.count);
                for(Arm arm:Arm.values()){
                    long expected=arm==Arm.frozen?0:n;
                    assertEquals(expected,weights.get(arm).bank.count);
                    assertEquals(expected,weights.get(arm).slow.count);
                    assertEquals(expected,weights.get(arm).dynamics.labels);
                }
                if(n>=2)assertEquals(projected.temporary,com.ethk3.novaonepro.strategyv2.StatsR27.sha256(
                        weights.get(Arm.inline).encode()));
                assertEquals(action.digest,store.action(upcoming).digest);
                previous=store.head();f.run(t+24000);assertEquals(previous,store.head());
                current=upcoming;
            }
            assertEquals(4,projections);assertEquals("4",f.sql("SELECT count(*) FROM s35_trial_inline"));
            assertEquals("5",f.sql("SELECT count(*) FROM s35_trial_learn"));
            assertEquals("0",f.sql("SELECT count(*) FROM s35_trial_selected WHERE real_allowed<>0"));
            f.stop();
            try(var c=f.open()){
                assertEquals(previous,c.trials().head());
                String i=TARGET;
                for(int k=0;k<5;k++){
                    var s=c.recorded(GAME,i);assertNotNull(s);
                    var replay=TrialPipelineR35.replay(c,s);
                    assertEquals(StageClock.due(i),replay.input.due);
                    if(k>=2)assertEquals(c.trials().projection(i).temporary,replay.get(Arm.inline).modelHash);
                    i=next(i);
                }
                assertEquals(5,TrialStateR35.Models.from(c.trials().model(previous)).count);
                assertNull(c.trials().next(f.clock.get()));
            }
            System.out.println("SYNTHETIC_TRIAL OPEN_DATABASE five receipts, four projected equals real publication, head="+previous);
        }
    }
    @Test public void lateResultRebuildsOrderedWeightsAndNeverReopensChoice()throws Exception{
        try(var f=new Fixture(48)){
            first(f);var store=f.connection.trials();
            var missing=draw(f,TARGET,1,false);
            f.run(60250);f.run(60251);
            String mid=next(TARGET),later=next(mid);
            String evidence=store.action(mid).digest;
            draw(f,mid,2,true);f.run(120250);f.run(120251);
            f.run(126000);f.run(127000);
            assertNull(store.versionFor(TARGET));assertNotNull(store.versionFor(mid));
            String old=store.head();var checkpoint=store.model(old);
            settlement(f,missing);
            for(int t=131000;t<=144000;t+=1000){
                var out=f.run(t);assertNull(out.toString(),out.get("trialError"));
            }
            assertNotNull(store.versionFor(TARGET));assertNotEquals(old,store.head());
            assertEquals(old,store.model(store.head()).prior);
            assertEquals(evidence,store.action(mid).digest);
            assertArrayEquals(checkpoint.copy(),store.model(old).copy());
            var observed=TrialStateR35.Models.from(store.model(store.head()));
            var expected=new TrialStateR35.Models();
            for(String i:new String[]{TARGET,mid}){
                var sample=f.connection.recorded(GAME,i);
                expected=expected.update(TrialPipelineR35.replay(f.connection,sample),TrialStateR35.truth(sample));
            }
            assertArrayEquals(expected.encode(),observed.encode());
            assertTrue(observed.continuous());assertEquals(2,observed.count);
            assertEquals("2",f.sql("SELECT count(*) FROM s35_trial_learn"));
            assertNull(store.projection(later));
            System.out.println("SYNTHETIC_REORDER "+mid+" then "+TARGET+" equals calendar fit "+observed.digest());
        }
    }
    @Test public void killedAfterTrialCommitMustReplayBeforeVisibility()throws Exception{
        try(var f=new Fixture(24)){
            first(f);draw(f,TARGET,1,true);f.run(60250);f.run(60251);
            f.run(66000);f.stop();f.clock.set(P+68000);
            int[] calls={0};String version;
            try(var cut=Calendar35Test.fixture(f.f,f.owner,()->{
                if(++calls[0]==2)throw new IllegalStateException("SYNTHETIC_TRIAL_EXIT");
                return f.clock.get();
            })){
                var worker=new TrialLearningR35();
                var failure=assertThrows(IllegalStateException.class,()->worker.update(cut,f.main,f.clock::get,new HashMap<>()));
                assertEquals("SYNTHETIC_TRIAL_EXIT",failure.getMessage());
                version=cut.trials().head();
                assertNotEquals("seed",version);
                assertThrows(IllegalStateException.class,()->cut.trials().model(version));
            }
            f.clock.addAndGet(2500L);
            try(var reopen=f.open()){
                var out=new HashMap<String,Object>();var worker=new TrialLearningR35();
                assertTrue(worker.update(reopen,f.main,f.clock::get,out));
                assertEquals(Boolean.TRUE,out.get("trialLearnReopened"));
                assertFalse(worker.update(reopen,f.main,f.clock::get,out));
                assertEquals(version,reopen.trials().head());
                assertEquals(f.clock.get(),reopen.trials().model(version).published);
                assertEquals("1",f.sql("SELECT count(*) FROM s35_trial_learn"));
                assertEquals("1",f.sql("SELECT count(*) FROM s35_reopened WHERE event='TRIAL_LEARN'"));
            }
        }
    }
    @Test public void firstTwentyThreeAndLateFramesCannotAcquireAnEarlyAction()throws Exception{
        for(boolean bg:new boolean[]{false,true})try(var f=new Fixture(bg?48:23)){
            setup(f.main);f.insert();f.run(bg?5001:1100);var out=f.run(bg?5002:1101);
            assertEquals(out.toString(),"DURABLE",out.get("trialAck"));
            assertEquals("PASS",out.get("trialAll"));
            assertEquals("BACKGROUND",out.get("trialWhy"));
            assertEquals("1",f.sql("SELECT count(*) FROM s35_trial_selected WHERE early=0 AND n=0"));
            draw(f,TARGET,1,true);f.run(60250);f.run(60251);f.run(66000);f.run(67000);
            var store=f.connection.trials();var model=TrialStateR35.Models.from(store.model(store.head()));
            assertEquals(0,model.get(Arm.front).slow.count);
            assertEquals(1,model.get(Arm.slowbg).slow.count);
            assertEquals(0,model.get(Arm.slowbg).bank.count);
            assertEquals(1,model.get(Arm.expertbg).bank.count);
            assertEquals(0,model.get(Arm.all).dynamics.labels);
            assertEquals("0",f.sql("SELECT length(observation) FROM s35_trial_learn"));
        }
    }
    @Test public void pendingProjectionIsVetoedAfterSourceRevisionOrExpiry()throws Exception{
        for(boolean expired:new boolean[]{false,true})try(var f=new Fixture(24)){
            first(f);draw(f,TARGET,1,true);f.run(60250);f.run(60251);f.run(66000);f.run(67000);
            var store=f.connection.trials();var head=store.head();
            String previous=next(TARGET),upcoming=next(previous);
            draw(f,previous,2,true);f.run(120250);f.run(120251);
            assertEquals("ELIGIBLE",store.action(upcoming).reason);
            if(!expired)tx(f.main,()->f.main.execSQL("UPDATE "+TASK+" SET settlement_hash=? WHERE target_issue=?",
                    new Object[]{sha("dispute"),previous}));
            var out=f.run(expired?125001:124000);
            if(!expired)assertTrue(out.toString(),f.connection.quarantined(GAME));
            assertNull(store.projection(upcoming));
            assertEquals("0",f.sql("SELECT count(*) FROM s35_trial_inline"));
            assertEquals(head,store.head());
            assertEquals("1",f.sql("SELECT count(*) FROM s35_trial_learn"));
        }
    }
}
