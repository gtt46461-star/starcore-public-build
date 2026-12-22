package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AxisProjectionR24.*;
import static com.ethk3.novaonepro.strategyv2.CouplingAxesR24.*;

public class AxisProjectionR24Test {
    @Test public void removingBothOtherSignalsEliminatesAnExactLinearCopy(){
        var scores=new double[3];var shares=new double[3];
        for(boolean independent:new boolean[]{true,false}){
            Block block=new Block();
            for(int t=0;t<96;t++){
                double[] x=new double[N*K];
                x[0]=1.;x[1]=-1.;x[K+2]=1.;x[K+3]=-1.;
                for(int j=0;j<K;j++)x[2*K+j]=x[j]-x[K+j];
                if(independent){x[2*K+4]=1.;x[2*K+5]=-1.;}
                block.add(x,t%3==0?0:4);
            }
            assertEquals(independent,block.residual(2,1,0,scores,shares,0));
            if(!independent){
                assertFalse(block.residual(0,2,1,scores,shares,1));
                assertFalse(block.residual(0,1,1,scores,shares,1));
            }else{
                assertEquals(1./3.,shares[0],1.e-12);
                assertEquals(64./StrictMath.sqrt(96.*.2),scores[0],1.e-9);
            }
        }
    }
    @Test public void causalSplitUsesTheSameOriginalInputClockAndNoSelectionAnswer(){
        var d=TriplePolicyR24Test.changes(5000,0,1300,55,411);var s=SplitR27.of(d,null);
        int[] path=new int[K];Arrays.fill(path,PATH);
        int middle=1000;
        var changed=d.draws.clone();
        for(int t=middle;t<d.size();t++){
            int[] y=changed[t]=d.draws[t].clone();for(int k=0;k<K;k++)y[k]=11-y[k];
        }
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,s,null);var altered=new EvalContextR27(f,s,changed)){
            var a=new AxisProjectionR24(c,3,0,middle,SYMBOL,path);
            var b=new AxisProjectionR24(altered,3,0,middle,SYMBOL,path);
            assertTrue(a.ready());assertTrue(a.seed<a.split&&a.split<middle);
            assertTrue(a.used<a.seed);
            assertArrayEquals(a.first.gradient,b.first.gradient,0.);
            assertArrayEquals(a.second.gradient,b.second.gradient,0.);
            assertArrayEquals(a.first.gram,b.first.gram,0.);
            assertArrayEquals(a.second.gram,b.second.gram,0.);
            assertThrows(IllegalArgumentException.class,()->new AxisProjectionR24(c,3,0,s.trainTo+1,EDGE,path));
            var r=new LinkedHashMap<String,Object>();
            var g=CouplingGrowthR24Test.scope(c,0,r).couplings;
            var out=g.propose("I02",5,true,new StatsR27.SplitMix(29),null);
            assertNotNull(out);g.bind(List.of(out));
            var entry=(Map<?,?>)((List<?>)r.get(CouplingGrowthR24.KEY)).get(0);
            assertEquals(out.policyHash(),entry.get("policy"));
            var p=(Map<?,?>)entry.get("conditionalSources");
            assertEquals("PROJECTED",p.get("state"));assertEquals("H_TRAIN_DISCOVERY_ONLY",p.get("scope"));
            assertEquals(504,p.get("compared"));
            for(Object fraction:(List<?>)p.get("unique")){
                double v=((Number)fraction).doubleValue();assertTrue(v>0.&&v<=1.);
            }
        }
    }
}
