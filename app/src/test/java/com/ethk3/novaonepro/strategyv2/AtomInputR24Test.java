package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.AtomReplayR27;
import static org.junit.Assert.*;
import java.io.*;
import java.util.*;
import org.junit.Test;

public class AtomInputR24Test {
    private static AtomNetSessionR30 restart(AtomNetSessionR30 s){
        byte[] b=s.encode();
        AtomNetSessionR30 recovered=AtomNetSessionR30.decode(b,StatsR27.sha256(b));
        assertArrayEquals(b,recovered.encode());
        return recovered;
    }
    @Test public void samePhysicalBoundariesLateLabelGapAndPublicArrayTamper(){
        ReplayDatasetR27 d=CausalRowsR24Test.dataset(180,80,115,180);
        AtomInputPlanR23 p=AtomInputPlanR23.prepare(d,d.knownAtR31[179]);
        assertEquals(126,p.trainTo);assertEquals(180,p.selectTo);
        assertEquals(77,p.trainRows);assertEquals(54,p.selectRows);
        assertEquals(25,p.shortOrLate);
        assertEquals(79,p.sourceRow(55));assertEquals(104,p.sourceRow(56));
        assertEquals(24,p.depth(56));assertEquals(126,p.sourceRow(77));
        assertEquals(117,p.sourceRow(68));assertEquals(37,p.depth(68));
        assertEquals(10,p.read(d,68,p.planHash).frame.rows());
        assertNotEquals(p.namespace(1),p.namespace(2));
        assertThrows(IllegalArgumentException.class,()->p.read(d,0,p.source));
        assertThrows(IllegalArgumentException.class,()->p.read(d,p.rows(),p.planHash));
        long time=d.knownAtR31[0];d.knownAtR31[0]++;
        assertThrows(IllegalArgumentException.class,()->p.read(d,0,p.planHash));
        assertThrows(IllegalArgumentException.class,()->AtomInputPlanR23.prepare(d,d.knownAtR31[179]));
        d.knownAtR31[0]=time;
        int[] future=d.draws[179];d.draws[179]=d.draws[178];
        assertThrows(IllegalArgumentException.class,()->p.read(d,0,p.planHash));
        d.draws[179]=future;
        assertEquals(p.clock(68),AtomInputPlanR23.prepare(d,p.asOf).clock(68));
        ReplayDatasetR27 bad=CausalRowsR24Test.dataset(180,-1,125,180);
        AtomInputPlanR23 q=AtomInputPlanR23.prepare(bad,bad.knownAtR31[179]);
        assertEquals(1,q.lateTrainLabels);assertEquals(0,q.lateSelectLabels);
        assertThrows(IllegalStateException.class,()->AtomInputPlanR23.prepare(bad,bad.knownAtR31[62]));
        assertThrows(IllegalStateException.class,()->AtomInputPlanR23.prepare(ReplayDatasetR27.synthetic(150,101,new int[0]),p.asOf));
    }
    @Test public void sourceLabelAndFutureAreNeverFeatures(){
        ReplayDatasetR27 a=CausalRowsR24Test.dataset(80,-1,-1,80),b=CausalRowsR24Test.dataset(80,-1,-1,24);
        AtomInputPlanR23 x=AtomInputPlanR23.prepare(a,a.knownAtR31[79]),y=AtomInputPlanR23.prepare(b,b.knownAtR31[79]);
        AtomReplayR27.VisibleFrame ax=x.frame(0),by=y.frame(0);
        assertEquals(ax.historyHash,by.historyHash);assertEquals(x.clock(0),y.clock(0));
        assertNotEquals(x.clock(1),y.clock(1));
        for(int j=0;j<10;j++){
            assertArrayEquals(ax.frame.values[j],by.frame.values[j],0);
            assertArrayEquals(ax.frame.k3[j],by.frame.k3[j]);
            assertNotEquals(ax.frame.actual[j],by.frame.actual[j]);
        }
        AtomNetSessionR30 s=AtomNetSessionR30.causal(x,44);
        assertEquals(0,s.cachePeriod);assertEquals(24,x.sourceRow(0));
        assertThrows(IllegalArgumentException.class,()->s.requirePlanR24(y));
        s.cachePeriod=24;
        assertThrows(IllegalArgumentException.class,()->restart(s));
    }
    @Test public void yieldingKeepsEveryDenseSampleAndDoesNotCombineRoles()throws Exception{
        var d=CausalRowsR24Test.dataset(144,-1,-1,144);
        var p=AtomInputPlanR23.prepare(d,d.knownAtR31[143]);
        var base=AtomNetSessionR30.rankedR24(p,745);
        var next=restart(base);
        var original=new ResearchWriteQueueR27.Batch();
        int priorWrites=0,turns=0;
        long[] clock={0};
        while(base.cachePeriod<p.rows()){
            int count=AtomNetRuntimeR30.materializeR24(original,p,base,()->false,
                    ()->clock[0]+=40_000_000L,null);
            assertTrue(count>0&&count<=30);priorWrites++;
        }
        var consolidated=new ResearchWriteQueueR27.Batch();
        int[] parked={0};
        while(next.cachePeriod<p.rows()){
            var before=restart(next);
            int start=next.cachePeriod;
            int got=AtomNetRuntimeR30.materializeR24(consolidated,p,next,()->false,
                    ()->clock[0]+=40_000_000L,()->parked[0]++);
            assertTrue(got>0&&got<=120);
            assertEquals(p.role(start),p.role(next.cachePeriod-1));
            AtomNetProgressR33.validatePlan(before,next,p,got);
            next=restart(next);turns++;
        }
        assertEquals(p.rows()*11,consolidated.ops.size());
        assertEquals(original.ops.size(),consolidated.ops.size());
        for(int i=0;i<original.ops.size();i++)
            assertArrayEquals(original.ops.get(i).args,consolidated.ops.get(i).args);
        assertArrayEquals(base.encode(),next.encode());
        assertEquals((p.trainRows+11)/12+(p.selectRows+11)/12,turns);
        assertTrue(priorWrites>turns&&parked[0]>0);
        System.out.println("PROBE ATOM_FRAMES testClock samples="+base.materializedSamples+
                " isolated="+priorWrites+" grouped="+turns+" pauses="+parked[0]);
    }
    @Test public void trueWorkerResumesAndCancelledWorkCannotMovePublishedHead()throws Exception{
        var d=CausalRowsR24Test.dataset(102,-1,-1,102);
        var plan=AtomInputPlanR23.prepare(d,d.knownAtR31[101]);
        var published=AtomNetSessionR30.rankedR24(plan,321);
        var before=published.encode();
        var next=restart(published);var b=new ResearchWriteQueueR27.Batch();
        long[] clock={0};int rounds=0;
        String owner="r24-dense-unit";
        try(var job=new CooperativeContinuationR26<Integer>("page",()->AtomNetRuntimeR30.materializeR24(
                b,plan,next,()->false,()->clock[0]+=50_000_000L,CooperativeContinuationR26::yieldComputationR24),
                ()->false,null,System::nanoTime,owner)){
            while(true){
                var slice=job.slice(100);
                assertArrayEquals(before,published.encode());
                if(slice.error!=null)throw new AssertionError(slice.error);
                if(slice.done){assertEquals(120,(int)slice.result);break;}
                assertTrue(++rounds<600);
            }
        }
        assertTrue(rounds>=5);
        assertTrue(CooperativeContinuationR26.awaitOwnerStopped(owner,5000));
        assertEquals(132,b.ops.size());
        AtomNetProgressR33.validatePlan(published,next,plan,120);
        var abandoned=restart(published);
        boolean[] revoked={false};
        assertThrows(java.util.concurrent.CancellationException.class,()->AtomNetRuntimeR30.materializeR24(
                new ResearchWriteQueueR27.Batch(),plan,abandoned,()->revoked[0],
                ()->clock[0]+=100_000_000L,()->revoked[0]=true));
        assertArrayEquals(before,published.encode());
        assertThrows(IllegalStateException.class,()->AtomNetRuntimeR30.materializeR24(
                new ResearchWriteQueueR27.Batch(),plan,abandoned,()->false,System::nanoTime,null));
    }
    static void same(AtomNetSessionR30 s,AtomNetSessionR30 t){
        assertEquals(s.trainer.rng.state,t.trainer.rng.state);
        assertArrayEquals(s.trainer.net.encode(),t.trainer.net.encode());
        // Wall time is observed, never model input. Compare the entire remaining codec.
        long a=t.materializeMs,b=t.trainingMs;
        t.materializeMs=s.materializeMs;t.trainingMs=s.trainingMs;
        assertArrayEquals(s.encode(),t.encode());
        t.materializeMs=a;t.trainingMs=b;
    }
    static void sameGradient(AtomNetR27.OptimizerStep a,AtomNetR27.OptimizerStep b){
        assertNotNull(a);assertNotNull(b);
        assertEquals(a.inputHash,b.inputHash);assertEquals(a.adamStep,b.adamStep);
        assertEquals(a.parametersBefore,b.parametersBefore);assertEquals(a.parametersAfter,b.parametersAfter);
        assertNotEquals(a.parametersBefore,a.parametersAfter);
        assertEquals(a.gradientNorm,b.gradientNorm,0);assertEquals(a.parameterChange,b.parameterChange,0);
        assertEquals(a.batchLoss,b.batchLoss,0);
    }
    @Test public void denseSamplesContinuousAndSegmentedAdamReplayAndFirstInference()throws Exception{
        ReplayDatasetR27 d=CausalRowsR24Test.dataset(44,-1,-1,44);
        AtomInputPlanR23 plan=AtomInputPlanR23.prepare(d,d.knownAtR31[43]);
        AtomNetSessionR30 a=AtomNetSessionR30.causal(plan,317);
        List<AtomNetTrainerR27.Sample> rows=new ArrayList<>();
        assertThrows(IllegalStateException.class,()->a.work(rows::get));
        for(int k=0;k<plan.rows();k++){
            AtomNetSessionR30 prior=restart(a);
            ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
            assertEquals(10,AtomNetRuntimeR30.appendPositionInputs(b,plan,a));
            assertEquals(11,b.ops.size());
            String all=(String)b.ops.get(10).args[9];
            assertEquals(640,all.length());
            for(int j=0;j<10;j++){
                Object[] v=b.ops.get(j).args;
                assertEquals(rows.size(),v[1]);assertEquals(plan.issue(k),v[2]);assertEquals(j+1,v[3]);
                String hash=AtomNetPublicationR31.sampleHash(v);
                Map<Integer,String> proof=Collections.singletonMap(k,all);
                AtomInputStoreR24.verify(plan,proof,rows.size(),(String)v[2],hash);
                int wrong=k*10+(j+1)%10;
                assertThrows(IllegalStateException.class,()->AtomInputStoreR24.verify(plan,proof,wrong,(String)v[2],hash));
                double[] x=new double[a.input];
                try(DataInputStream in=new DataInputStream(new ByteArrayInputStream((byte[])v[4]))){
                    for(int i=0;i<x.length;i++)x[i]=in.readDouble();assertEquals(-1,in.read());
                }
                rows.add(new AtomNetTrainerR27.Sample(x,(int)v[5],(int)v[6],AtomNetSessionR30.eventKey((String)v[2],j+1)));
            }
            a.cachePeriod++;a.materializedSamples+=10;
            AtomNetProgressR33.validatePlan(prior,a,plan,10);
            assertThrows(IllegalStateException.class,()->AtomNetProgressR33.validatePlan(prior,a,plan,9));
        }
        AtomNetSessionR30 b=restart(a);
        while(!a.ready()){
            assertTrue(a.units<1000);
            long steps=a.step;
            assertEquals(a.work(rows::get),b.work(rows::get));
            if(steps!=a.step)sameGradient(a.trainer.net.lastStep(),b.trainer.net.lastStep());
            same(a,b);
            if(b.units%7==1||b.ready())b=restart(b);
        }
        assertTrue(a.consumableR31());assertTrue(b.consumableR31());
        assertArrayEquals(a.trainer.net.forward(rows.get(0).x,null).pClass,b.trainer.net.forward(rows.get(0).x,null).pClass,0);
        String issue="202001020034",key=StatsR27.sha256("one visible input");
        long o=a.observedThroughOrdinal+1;
        for(int i=1;i<=10;i++){
            AtomNetTrainerR27.Sample s=new AtomNetTrainerR27.Sample(rows.get(i).x,1,i-1,AtomNetSessionR30.eventKey(issue,i));
            checkRejects(b,s,issue,o,i,key);
            a.online(s,issue,o,i,key);b.online(s,issue,o,i,key);
            sameGradient(a.trainer.net.lastStep(),b.trainer.net.lastStep());
            assertEquals(i==10,a.consumableR31());assertEquals(i==10,b.consumableR31());
            same(a,b);
            if(i==6||i==10)b=restart(b);
        }
        assertEquals(10,a.trainer.onlineSteps);assertEquals(issue,a.completeIssue);
        assertArrayEquals(a.trainer.net.forward(rows.get(1).x,null).pClass,b.trainer.net.forward(rows.get(1).x,null).pClass,0);
        String complete=checkpoint(a),resumed=checkpoint(b);
        assertEquals(complete,resumed);
        System.out.println("R24_REVIEW continuous "+complete+" "+HashingSU1.bytes(a.trainer.net.encode()));
        System.out.println("R24_REVIEW resumed "+resumed+" "+HashingSU1.bytes(b.trainer.net.encode()));
        System.out.println("R24_INTERRUPTION train="+a.step+" online="+a.trainer.onlineSteps+" completed="+a.completeIssue+
            " hash="+HashingSU1.bytes(a.trainer.net.encode())+" TEST_ONLY");
    }
    // Normalize only two observational wall counters on a decoded copy.
    // Rejected operations below must preserve even those counters byte for byte.
    static String checkpoint(AtomNetSessionR30 session){
        AtomNetSessionR30 copy=restart(session);copy.materializeMs=0;copy.trainingMs=0;
        return HashingSU1.bytes(copy.encode());
    }
    static void reject(AtomNetSessionR30 s,String id,String reason,Runnable call,int position){
        byte[] before=s.encode();
        IllegalStateException failure=assertThrows(IllegalStateException.class,call::run);
        assertEquals(reason,failure.getMessage());assertArrayEquals(before,s.encode());
        if(position==2)System.out.println("R24_REVIEW "+id+" "+checkpoint(s)+" "+HashingSU1.bytes(s.trainer.net.encode()));
    }
    static void checkRejects(AtomNetSessionR30 s,AtomNetTrainerR27.Sample sample,String issue,long o,int p,String key){
        reject(s,"rewind","R22_ATOMNET_ORDINAL_MISMATCH",()->s.online(sample,issue,o-1,p,key),p);
        if(p<10){
            AtomNetTrainerR27.Sample future=new AtomNetTrainerR27.Sample(sample.x,sample.y,sample.cls,
                    AtomNetSessionR30.eventKey(issue,p+1));
            reject(s,"reordered","R30_POSITION_CURSOR",()->s.online(future,issue,o,p+1,key),p);
        }
        if(p>1){
            // A different ordinal with an otherwise correct next position is a distinct fault.
            reject(s,"ordinalWithinIssue","R22_ATOMNET_ORDINAL_MISMATCH",()->s.online(sample,issue,o+1,p,key),0);
            AtomNetTrainerR27.Sample prior=new AtomNetTrainerR27.Sample(sample.x,sample.y,sample.cls,
                    AtomNetSessionR30.eventKey(issue,p-1));
            reject(s,"repeatedPosition","R30_POSITION_CURSOR",()->s.online(prior,issue,o,p-1,key),p);
            reject(s,"changedInput","R341_ATOMNET_TEN_POSITION_INPUT_MISMATCH",
                    ()->s.online(sample,issue,o,p,StatsR27.sha256("other")),p);
        }
    }
}
