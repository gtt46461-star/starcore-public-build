package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.*;

public class DrawAlgebraR24Test {
    static double[] edge(int i,int j,boolean odd){
        double[] a=new double[WIDTH];a[i*K+j]=1;a[j*K+i]=odd?-1:1;
        project(a,0,odd,new double[K]);return a;
    }
    @Test public void additiveEndpointsCannotBecomePairEvidence(){
        int[] b={7,-2,15,0,8,11,-3,9,0,-1};
        var random=new Random(8402);
        for(boolean odd:new boolean[]{false,true}){
            double[] x=new double[WIDTH],r=new double[K];
            for(int i=0;i<K;i++)for(int j=0;j<K;j++)
                x[i*K+j]=i==j?5.e9:b[i]+(odd?-b[j]:b[j]);
            project(x,0,odd,r);
            for(double a:x)assertEquals(0,a,1.e-12);
            double total=0;
            for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
                var e=edge(i,j,odd);total+=e[i*K+j];
                if(odd)assertEquals(.8,e[i*K+j],1.e-12);
                else assertEquals(7./9,e[i*K+j],1.e-12);
            }
            assertEquals(odd?36:35,total,1.e-12);
            for(int i=0;i<x.length;i++)x[i]=random.nextDouble()-.5;
            project(x,0,odd,r);
            for(int i=0;i<K;i++){
                double sum=0;
                for(int j=0;j<K;j++){
                    assertEquals(x[i*K+j],(odd?-1:1)*x[j*K+i],0);
                    sum+=x[i*K+j];
                }
                assertEquals(0,x[i*K+i],0);assertEquals(0,sum,1.e-12);
            }
            double[] twice=x.clone();project(twice,0,odd,r);assertArrayEquals(x,twice,1.e-12);
        }
    }
    private static double explicit(int[] first,int[] second,boolean odd){
        double trace=0;
        for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
            double[] unit=edge(first[i],first[j],odd);
            trace+=unit[K*second[i]+second[j]];
        }
        return trace/(odd?36:35);
    }
    @Test public void fastCharacterEqualsDirectProjectionOfAllFortyFiveEdges(){
        var sim=new Similarity();var identity=identity();
        sim.read(identity,identity);
        assertEquals(1,sim.linear,0);assertEquals(1,sim.affinity,0);assertEquals(1,sim.flux,0);
        int[] swapped={1,0,3,2,5,4,7,6,9,8};
        sim.read(identity,swapped);
        assertEquals(0,sim.singles);assertEquals(5,sim.swaps);
        assertEquals(1./7,sim.affinity,0);assertEquals(-1./9,sim.flux,0);
        var d=ReplayDatasetR27.synthetic(300,392,null);
        var f=new Frame();
        for(int t=4;t<d.size();t++){
            assertTrue(f.load(d,t,4));
            sim.read(f.maps[2],f.maps[5]);
            assertEquals(explicit(f.maps[2],f.maps[5],false),sim.affinity,1.e-13);
            assertEquals(explicit(f.maps[2],f.maps[5],true),sim.flux,1.e-13);
            for(int i=0;i<K;i++)for(int j=0;j<6;j+=2){
                assertEquals(i,f.maps[j+1][f.maps[j][i]]);
                assertEquals(d.draws[t-1-j/2][i],d.draws[t-2-j/2][f.maps[j][i]]);
            }
        }
    }
    @Test public void jointCoordinatesUseOnlyTheKnownCalendarAndSurviveRelabelling(){
        var d=ReceiptMatrixR24Test.mixed(2010,670,-1,3341);
        var alt=ReceiptMatrixR24Test.mixed(2010,670,1947,3341);
        int[][] map=new int[d.size()][10];
        for(int t=0;t<d.size();t++)for(int i=0;i<K;i++)map[t][i]=11-d.draws[t][i];
        var perm=d.withDraws(map);
        var a=new Frame();var b=new Frame();
        double[] x=new double[END],y=new double[END];
        int delayed=0,full=0,wait=0;
        for(int t=0;t<d.size();t++){
            boolean ok=a.coordinates(d,t,x);
            if(t<=1947){
                assertEquals(ok,b.coordinates(alt,t,y));if(ok)assertArrayEquals(x,y,0);
            }
            assertEquals(ok,b.coordinates(perm,t,y));
            if(!ok){wait++;continue;}
            assertArrayEquals(x,y,0);
            assertTrue(d.consecutive(t,t-a.source+3));
            for(int r=a.source;r>a.source-4;r--)assertTrue(d.recordedDrawKnownByR341(r,d.causal.before(t)));
            if(a.source==t-1)full++;else delayed++;
            if(full==1)assertEquals(false,a.explain(d).get("formal"));
        }
        assertTrue(wait>0&&full>0&&delayed>0);
    }
    @Test public void rawConditionalRuleActuallyConsumesTheSameInputsInTheEvaluator(){
        var d=ReceiptMatrixR24Test.mixed(1842,460,-1,9811);
        var p=RuleProgramR24Test.policy(new RuleProgramR24(
                RuleProgramR24.compare(RuleProgramR24.TEST,25,27,0),RuleProgramR24.TAKE,RuleProgramR24.WAIT));
        var frame=new Frame();double[] x=new double[END];
        assertTrue(p.program.needsDraws());
        try(var cache=new FeatureCacheR27(d)){
            var tr=ReplayEvaluatorR27.run(p,cache,d.draws,1,0,d.size());
            int acts=0;
            for(int i=0;i<d.size();i++){
                if(tr.act[i]){acts++;assertTrue(frame.coordinates(d,i,x));assertTrue(x[25]>x[27]);}
            }
            assertTrue(acts>0);
        }
    }
}
