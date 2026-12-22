package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24Test.run;
import static com.ethk3.novaonepro.strategyv2.ResponseFieldR24.*;

/** Synthetic mechanism fixtures. No wins in these tests enter a qualification record. */
public final class ResponseFieldR24Test {
    private static final int[] HORIZONS={10,100,360,1000,2000,4000,8000};
    static double[] x(int t){
        double[] z=new double[InnovationTransportR24.R];
        double a=(t%23-11)*.0625,b=(t%101-50)*.015625;
        z[0]=a;z[8]=-a;z[16]=b;z[24]=-b;
        return z;
    }
    @Test public void sevenExactIntervalsWithOutOfOrderDisclosuresWrapAndReset(){
        int n=8140;
        var log=new Log();var r=new ResponseFieldR24(n,Cut.FULL,log);
        var state=new double[InnovationTransportR24.STATE];
        int[] known=new int[n];
        for(int i=0;i<n;i++)known[i]=i+(i%19==0?31:i%7==0?7:1);
        int first=0;
        for(int t=0;t<n;t++){
            boolean gap=t==8117;if(gap)first=t;
            r.advance(t,gap);
            for(int i=t-1;i>=Math.max(first,t-31);i--)if(t==known[i])r.receive(i,x(i));
            if(t<40||t%251==0||t>=7998&&t<8004||t>8114){
                for(int j=0;j<H;j++){
                    int width=HORIZONS[j];
                    for(boolean recent:new boolean[]{true,false}){
                        int start=t-(recent?width/2:width),end=t-(recent?0:width/2);
                        int count=0;double sum=0.;
                        for(int i=Math.max(start,first);i<end;i++)if(known[i]<=t){
                            sum+=(i%23-11)*.0625;count++;
                        }
                        assertEquals(count,r.count(j,recent));assertEquals(sum,r.sum(j,recent,0),0.);
                    }
                }
            }
            if(t==8117)assertFalse(r.issue(state));else r.issue(state);
            for(double v:state)assertTrue(Double.isFinite(v));
        }
        assertEquals(7,log.peak);assertEquals(117,log.visible[6]);
        assertTrue(log.used>7800&&log.contrasts>7800);
        assertEquals(log.used,Arrays.stream(log.led).sum());
        var note=new StringBuilder();
        ResponseFieldR24.describe(note,JsonR27.parse(JsonR27.write(log.values())),n,n);
        assertTrue(note.toString().contains("8000 · 117"));
        assertThrows(IllegalStateException.class,()->r.receive(n-1,x(n-1)));
        assertThrows(IllegalStateException.class,()->r.advance(n+1,false));
    }
    @Test public void delayedOutcomesCannotRedefineAnIssuedField(){
        int n=949;var d=ReceiptMatrixR24Test.mixed(n,451,-1,209);
        var f=new SwitchTreeR24Test.Fixture(n,493);
        Arrays.fill(f.b,1710,1800,Double.NaN);
        var audit=new Audit();var original=run(RESPONSE,d,f.a,f.b,d.draws,n,Cut.FULL,audit);
        assertTrue(audit.late>0&&audit.expired>0&&audit.resets>0&&audit.response.trained>100);
        assertTrue(audit.response.partialInputs>0&&audit.response.partialUpdates>100);
        assertTrue(audit.response.partialInputs+audit.response.issued<=n);
        assertTrue(audit.response.trained<=audit.learned);
        var originalArm=run(INNOVATION,d,f.a,f.b,d.draws,n,Cut.FULL,null);
        for(int t=0;t<n;t++)if(Double.isNaN(originalArm[t*10])&&t>=10)
            assertTrue("partial row "+t,Double.isNaN(original[t*10]));
        for(int end:new int[]{121,248,451,650,n}){
            var labels=d.draws.clone();
            for(int i=0;i<n;i++)if(i>=end-1||!d.recordedDrawKnownByR341(i,d.causal.before(end-1)))labels[i]=null;
            var replay=run(RESPONSE,d,f.a,f.b,labels,end,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(original,end*K),Arrays.copyOf(replay,end*K),0.);
            for(int i=end*K;i<n*K;i++)assertTrue(Double.isNaN(replay[i]));
        }
        var frozen=new Audit();run(RESPONSE,d,f.a,f.b,new int[n][],n,Cut.FROZEN,frozen);
        assertEquals(0,frozen.learned);assertNull(frozen.response);
        assertArrayEquals(original,run(RESPONSE,d,f.a,f.b,d.draws,n,Cut.FULL,null),0.);
    }
    @Test public void frozenTwoErrorComparatorExactlyMatchesTheExistingFormula(){
        var d=ReplayDatasetR27.synthetic(515,543,null);
        try(var cache=new FeatureCacheR27(d)){
            var node=ActionSetR24Test.model(RESPONSE);var old=ActionSetR24Test.model(INNOVATION);
            var a=PolicyAstR27.eval(node.kids[0],cache,1);var b=PolicyAstR27.eval(node.kids[1],cache,1);
            var raw=PolicyAstR27.eval(node,cache,1);
            assertArrayEquals(raw,run(RESPONSE,d,a,b,d.draws,d.size(),Cut.FULL,null),0.);
            var own=ActionStudyR24.controls(RESPONSE);
            var ref=own[own.length-1];
            assertEquals("TWO_ERRORS",ref.name());assertEquals(old,ref.model(node));
            assertEquals(Cut.FULL,ref.mode);assertThrows(IllegalStateException.class,()->ref.model(old));
            assertArrayEquals(PolicyAstR27.eval(old,cache,1),run(ref.model(node).op,d,a,b,d.draws,d.size(),ref.mode,null),0.);
            assertFalse(FormulaMechanismR24.describe(node,true).equals(FormulaMechanismR24.describe(old,true)));
            for(var arm:own){
                var scores=run(arm.model(node).op,d,a,b,d.draws,d.size(),arm.mode,null);
                assertFalse(arm.name(),Arrays.equals(raw,scores));
            }
            assertEquals(10,ActionStudyR24.controls(RESPONSE).length);
            assertEquals(9,ActionStudyR24.controls(INNOVATION).length);
        }
    }
    @Test public void distantInformationCanChangeTheStateEvenWithIdenticalLastTickets(){
        var a=new ResponseFieldR24(640,Cut.FULL,new Log());
        var b=new ResponseFieldR24(640,Cut.FULL,new Log());
        double[] u=new double[InnovationTransportR24.STATE],v=u.clone();
        for(int t=0;t<640;t++){
            a.advance(t,false);b.advance(t,false);
            if(t>0){
                a.receive(t-1,x(t-1));b.receive(t-1,t<400?x((t*37)%401):x(t-1));
            }
            a.issue(u);b.issue(v);
        }
        for(int scale=0;scale<2;scale++)for(boolean recent:new boolean[]{false,true})
            assertEquals(a.sum(scale,recent,0),b.sum(scale,recent,0),0.);
        assertFalse(Arrays.equals(u,v));
    }
    @Test public void aJointRegressionHandlesRepeatedSignalsAndDoesNotReuseEarlierFits(){
        var r=new Ridge();double[] gram=new double[N*N],rhs=new double[N];
        gram[0]=gram[N]=gram[N+1]=1.;rhs[0]=rhs[1]=1.;
        r.update(gram,rhs,1.,1.);r.fit();
        assertEquals(1./3.,r.weight[0],1e-12);assertEquals(1./3.,r.weight[1],1e-12);
        r.clear();r.fit();assertArrayEquals(new double[N],r.weight,0.);
        gram[0]=-2.;r.update(gram,rhs,1.,1.);
        assertThrows(IllegalStateException.class,r::fit);
    }
}
