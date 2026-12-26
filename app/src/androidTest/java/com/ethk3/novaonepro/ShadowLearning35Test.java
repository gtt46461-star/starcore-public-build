package com.ethk3.novaonepro;

import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.SettlementReceipt35Test.*;
import static org.junit.Assert.*;
import org.junit.Test;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.research.slowstage.StageClock.Lane;
import java.util.*;
import com.ethk3.novaonepro.research.slowstage.Calendar35Test;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;

public final class ShadowLearning35Test {
    static Models.Draw settle(Fixture f){
        setup(f.main);
        f.insert();f.run(1000);assertEquals("DURABLE",f.run(1001).get("actionAck"));
        var d=reveal(f,true);
        task(f.main,d);
        var r=f.run(60250);assertEquals(r.toString(),"DURABLE",r.get("receiptAck"));
        assertNull(f.connection.pending(GAME,null,DUE+250));
        assertEquals(TARGET,f.connection.pending(GAME,null,DUE+251).issue);
        return d;
    }
    @Test public void firstFuturePredictionReopensTheDurablePosteriorAndDoesNotRewriteOlderStarts()throws Exception{
        try(var f=new Fixture(24)){
            var d=settle(f);
            f.run(60251);
            String next=TargetIssueResolver.next(TARGET).targetIssue;
            String first=f.sql("SELECT digest FROM s35_action WHERE issue='"+TARGET+"'");
            var result=f.run(66000);
            String key=f.connection.version(GAME);
            System.out.println("SYNTHETIC selected="+TARGET+" durableModel="+key+" learn="+result.get("learnAck"));
            assertNotEquals(result.toString(),"seed",key);
            var model=f.connection.model(GAME,key);
            assertEquals(TARGET,model.issue);assertEquals("seed",model.prior);
            assertEquals(DUE+250,model.feedback);
            assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_learn"));
            assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_pending"));
            double[] a=ResearchSurfaceR35.concentrations(model.bytes());
            for(int p=0;p<10;p++)for(int v=0;v<10;v++)assertEquals(d.numbers[p]==v+1?2d:1d,a[p*10+v],0);
            f.run(72000);f.run(92000);f.stop();
            try(var reopen=f.open()){
                assertArrayEquals(model.bytes(),reopen.model(GAME,key).bytes());
                assertEquals(first,ResearchSurfaceR35.replay(reopen,ShadowFrameR35.read(reopen,GAME,TARGET,Lane.EARLY)).digest);
                assertNull(reopen.pending(GAME,null,DUE+50000));
                assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_learn"));
                String actual=f.sql("SELECT version FROM s35_frame WHERE issue='"+next+"' AND lane='EARLY'");
                assertEquals("seed",actual);
                // The already frozen target must remain on its old parent.
                var newlyOpened=rows(next,1).get(0);
                newlyOpened.id=d.id+1;
                tx(f.main,()->SourceHistory35Test.add(f.main,newlyOpened,true));
                String target=TargetIssueResolver.next(next).targetIssue;
                var worker=new ShadowPipelineR35(()->f.main,f.clock::get,()->f.clock.get()-P+500000L,()->0L);
                Map<String,Object> trace=new LinkedHashMap<>();
                for(int k=0;k<2;k++){
                    f.clock.set(P+121000+k);
                    worker.turn(reopen,reopen.advance(GAME,f.clock.get(),4),"new_session",trace);
                }
                assertEquals(trace.toString(),"DURABLE",trace.get("actionAck"));
                var later=ShadowFrameR35.read(reopen,GAME,target,Lane.EARLY);
                assertEquals(key,later.version);
                var forecast=ResearchSurfaceR35.replay(reopen,later);
                var absent=ResearchSurfaceR35.predict(later.source.history(),
                        ResearchSurfaceR35.concentrations(ShadowFrameR35.seed()));
                assertFalse(Arrays.equals(absent,forecast.probabilities));
                System.out.println("SYNTHETIC posterior first read target="+target+" prior="+key+" mass="
                        +forecast.probabilities[0]+" cold="+absent[0]+" proof="+forecast.digest);
                assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_score"));
                assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_selected WHERE real_allowed<>0"));
            }
        }
    }
    @Test public void sameClockOrDisputedRevisionCannotAdvanceTheCheckpoint()throws Exception{
        try(var f=new Fixture(24)){
            settle(f);
            assertFalse(ShadowLearningR35.update(f.main,f.connection,f.clock::get,new HashMap<>()));
            assertEquals("seed",f.connection.version(GAME));
            tx(f.main,()->f.main.execSQL("UPDATE "+TASK+" SET settlement_hash=?",new Object[]{SourceHistory35Test.sha("replacement")}));
            var out=f.run(67000);
            assertNotNull(out.toString(),out.get("error"));
            assertTrue(f.connection.quarantined(GAME));
            assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_learn"));
            assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_score"));
            assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_pending"));
            assertEquals(TERMINAL,f.sql("SELECT revision FROM s35_source"));
        }
    }
    @Test public void processLostAfterCommitReplaysTheIdenticalStepAndOnlyBoundsItsReturn()throws Exception{
        try(var f=new Fixture(24)){
            settle(f);f.stop();f.clock.set(DUE+8001L);
            int[] calls={0};String version;
            try(var crash=Calendar35Test.fixture(f.f,f.owner,()->{
                if(++calls[0]==2)throw new IllegalStateException("SYNTHETIC_PROCESS_GONE");
                return f.clock.get();
            })){
                var sample=crash.pending(GAME,null,f.clock.get());
                var step=new ShadowLearningR35.Step(crash,sample,"seed");
                version=step.next;
                var failure=assertThrows(IllegalStateException.class,()->step.commit(crash,f.clock.get()));
                assertEquals("SYNTHETIC_PROCESS_GONE",failure.getMessage());
                assertTrue(crash.learned(GAME,TARGET));
                assertEquals("UNCERTAIN",crash.readAck(GAME,TARGET,"LEARN").state);
                assertThrows(IllegalStateException.class,()->crash.model(GAME,step.next));
            }
            f.clock.addAndGet(3500L);
            try(var open=f.open()){
                var out=new HashMap<String,Object>();
                assertTrue(ShadowLearningR35.update(f.main,open,f.clock::get,out));
                assertEquals("LEARN",out.get("reopened"));
                assertFalse(ShadowLearningR35.update(f.main,open,f.clock::get,out));
                assertEquals(f.clock.get(),open.model(GAME,version).published);
                assertEquals("1",f.sql("SELECT count(*) FROM s35_learn"));
                assertEquals("1",f.sql("SELECT count(*) FROM s35_reopened WHERE event='LEARN'"));
                assertEquals("1",f.sql("SELECT count(*) FROM s35_score"));
                assertEquals(version,open.version(GAME));
            }
        }
    }
    @Test public void lostReceiptConfirmationIsNotReleasedUntilIndependentReopen()throws Exception{
        try(var f=new Fixture(24)){
            setup(f.main);f.insert();f.run(1200);f.run(1201);
            var d=reveal(f,true);task(f.main,d);
            f.stop();f.clock.set(DUE+300);
            int[] calls={0};
            try(var crash=Calendar35Test.fixture(f.f,f.owner,()->{
                if(++calls[0]==2)throw new IllegalStateException("SYNTHETIC_RECEIPT_EXIT");
                return f.clock.get();
            })){
                assertThrows(IllegalStateException.class,()->SettlementReceiptR35.deliver(f.main,crash,TARGET,
                        f.clock::get,new HashMap<>()));
                assertEquals(TARGET,crash.interrupted(GAME,"RECEIPT"));
                assertNull(crash.pending(GAME,null,DUE+5000L));
            }
            try(var open=f.open()){
                f.clock.set(DUE+8100);
                assertTrue(ShadowLearningR35.update(f.main,open,f.clock::get,new HashMap<>()));
                assertNull(open.pending(GAME,null,DUE+8100));
                assertNotNull(open.pending(GAME,null,DUE+8101));
                f.clock.incrementAndGet();
                assertTrue(ShadowLearningR35.update(f.main,open,f.clock::get,new HashMap<>()));
                assertTrue(open.learned(GAME,TARGET));
                assertFalse(ShadowLearningR35.update(f.main,open,f.clock::get,new HashMap<>()));
                assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_reopened"));
            }
        }
    }
    @Test public void backgroundCanTeachOnlyWhenEarlyExpiredAndBothMissedNeverTeach()throws Exception{
        for(boolean available:new boolean[]{true,false})try(var f=new Fixture(24)){
            setup(f.main);f.insert();
            if(available){
                assertEquals("MISSED",f.run(5001).get("early"));
                assertEquals("DURABLE",f.run(5002).get("actionAck"));
            }else{
                f.run(59000);
                assertEquals("MISSED",f.connection.status(GAME,TARGET,Lane.BACKGROUND));
            }
            var d=reveal(f,true);task(f.main,d);
            var r=f.run(60250);
            assertEquals(available?"DURABLE":null,r.get("receiptAck"));
            var after=f.run(66000);
            assertEquals(after.toString(),available?"BACKGROUND":null,after.get("learnLane"));
            f.stop();
            try(var reopened=f.open()){
                assertEquals(available,reopened.learned(GAME,TARGET));
                assertEquals(available?"1":"0",f.sql("SELECT COUNT(*) FROM s35_learn WHERE lane='BACKGROUND'"));
                assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_learn WHERE lane='EARLY'"));
                assertEquals(available?"1":"0",f.sql("SELECT COUNT(*) FROM s35_score"));
                assertNull(reopened.pending(GAME,null,DUE+7000));
            }
        }
    }
}
