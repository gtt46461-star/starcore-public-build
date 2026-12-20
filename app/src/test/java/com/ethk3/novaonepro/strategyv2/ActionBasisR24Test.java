package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24Test.run;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Mathematical fixtures only. No synthetic row is stored as a forecast. */
public class ActionBasisR24Test {
    @Test public void inverseReversesAllDirectionalResponsesAndOnlyThose(){
        var random=new Random(323);double[] x=new double[40],g=new double[10];
        double[] a=new double[12],b=new double[12];
        for(int t=0;t<100;t++){
            int[] p=new int[10],q=new int[10];
            for(int i=0;i<10;i++){
                int j=random.nextInt(i+1);p[i]=p[j];p[j]=i;
                g[i]=random.nextGaussian();
            }
            for(int i=0;i<40;i++)x[i]=random.nextDouble();
            OrbitSpectrumR24.invert(p,q);
            ActionBasisR24.contrast(x,g,p,a);ActionBasisR24.contrast(x,g,q,b);
            for(int i=0;i<12;i++)assertEquals(a[i],b[i^1],1.e-12);
        }
    }
    @Test public void alreadyExplainedCrossProductsAreRemovedBeforeDiscoveringALag(){
        var model=new ActionBasisR24.Projection();var rng=new Random(648);
        double[] x=new double[4];double error=0;
        for(int i=0;i<4000;i++){
            for(int j=0;j<4;j++)x[j]=rng.nextGaussian();
            model.add(x,0,x[0]*x[2]-x[1]*x[3]+2*x[2]);
        }
        model.solve();
        for(int i=0;i<500;i++){
            for(int j=0;j<4;j++)x[j]=rng.nextGaussian();
            error+=Math.abs(model.predict(x,0)-(x[0]*x[2]-x[1]*x[3]+2*x[2]));
        }
        assertTrue(error/500<.002);
    }
    private static Map<String,Object> derive(ReplayDatasetR27 d,String role,Set<Integer> avoid,int cut){
        var out=new LinkedHashMap<String,Object>();
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var a=RetiredQuestionR24Test.base(1);
            var b=new PolicySpecR27(leaf("knn",2,5),1,a.rule,0,.3,1,false,0,0,a.meta);
            ActionBasisR24.select(c,new PolicySpecR27[]{a,b},role,1,cut,0,0,avoid,out);
        }
        return out;
    }
    @Test public void suffixReplacementCannotAlterPathAndFailedEdgesAreNotReadmitted(){
        var d=OrbitMemoryR24Test.planted(5000);var split=SplitR27.of(d,null);
        int end=ArrivalStudyR24.cuts(d,0,split.trainTo)[1];
        int[][] alternate=d.draws.clone();
        for(int i=end;i<d.size();i++)alternate[i]=d.draws[d.size()-1-i];
        var d2=d.withDraws(alternate);
        for(String role:new String[]{COVER,EXCHANGE}){
            var p=derive(d,role,Collections.emptySet(),end);
            assertEquals("ALIGNED_RESIDUAL",p.get("state"));int key=(Integer)p.get("path");
            assertEquals(JsonR27.write(p),JsonR27.write(derive(d2,role,Collections.emptySet(),end)));
            assertNotEquals(key,derive(d,role,Collections.singleton(key),end).get("path"));
            assertEquals("NO_VISIBLE_PREFIX",derive(d,role,Collections.emptySet(),1).get("state"));
            assertThrows(IllegalStateException.class,()->derive(d,role,Collections.emptySet(),split.trainTo+1));
        }
    }
    static final class Fixture {
        final ReplayDatasetR27 d;
        final double[] a,b;
        Fixture(int n){
            var raw=ReplayDatasetR27.synthetic(n,77,null);var rows=new int[n][];
            a=new double[n*10];b=new double[n*10];var rng=new Random(81);
            int[] p=new int[10],q=new int[10],inv=new int[10],map=new int[10];
            double[] z=new double[10],x=new double[10*D];
            for(int t=0;t<n;t++){
                rows[t]=raw.draws[t].clone();
                for(int j=0;j<10;j++)a[10*t+j]=z[j]=rng.nextGaussian();
                ranks(z,x,0);
                for(int j=0;j<10;j++)b[10*t+j]=z[j]=rng.nextGaussian();
                ranks(z,x,2);
                if(t<3)continue;
                int[] prev=rows[t-1];
                OrbitSpectrumR24.relative(prev,rows[t-2],p,inv);
                OrbitSpectrumR24.relative(prev,rows[t-3],q,inv);
                for(int i=0;i<10;i++)map[i]=q[p[i]];
                transport(x,prev,map,inv);
                // A three-way parity interaction. None of the individual
                // ranks or orbit coordinates carries the complete answer.
                int win=0;double max=-100;
                for(int j=0;j<10;j++){
                    int i=j*D;double score=x[i]*x[i+2]*x[i+5];
                    if(score>max){max=score;win=j+1;}
                }
                for(int j=0;j<10;j++)if(rows[t][j]==win){
                    rows[t][j]=rows[t][0];rows[t][0]=win;break;
                }
            }
            d=raw.withDraws(rows);
        }
        int hits(String role,Cut cut){
            var pred=run(role,d,a,b,d.draws,d.size(),cut,null);
            double[] z=new double[10];int hits=0;
            for(int t=d.size()/2;t<d.size();t++){
                System.arraycopy(pred,t*10,z,0,10);
                if(Double.isFinite(z[0])&&(top(z)&(1<<(d.draws[t][0]-1)))!=0)hits++;
            }
            return hits;
        }
    }
    @Test public void nonlinearOrientedRelationCannotBeReplacedBySingleRanks(){
        var x=new Fixture(2100);
        for(String role:new String[]{COVER,EXCHANGE}){
            int full=x.hits(role,Cut.FULL);
            assertTrue(role+" full="+full,full>420);
            for(Cut c:new Cut[]{Cut.NO_LEFT,Cut.NO_RIGHT,Cut.NO_ORBIT,Cut.LINEAR,Cut.QUADRATIC}){
                int partial=x.hits(role,c);
                assertTrue(role+" "+c+" "+full+" <= "+partial,full>partial);
            }
        }
    }
}
