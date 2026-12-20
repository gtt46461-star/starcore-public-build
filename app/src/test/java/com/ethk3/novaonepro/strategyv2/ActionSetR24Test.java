package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;

/** Synthetic fixtures isolate the algebra. They confer no forecast credit. */
public class ActionSetR24Test {
    static final int PATH=OrbitFitR24.key(OrbitSpectrumR24.pair(1,2),PermutationWordR24.append(1,3));
    static Node model(String op){return compose(op,leaf("crosscond",3),leaf("knn",2,5),PATH);}
    static double[] run(String op,ReplayDatasetR27 d,double[] left,double[] right,int[][] y,int end,Cut mode,Audit audit){
        double[] out=new double[d.size()*10];
        try(var a=ScopedScoresR31.legacy(left);var b=ScopedScoresR31.legacy(right)){
            ActionSetR24.fill(model(op),d,1,a,b,y,end,out,mode,audit);
        }
        return out;
    }
    static double[] prob(double[] z){
        double[] p=new double[10];double s=0;
        for(int i=0;i<10;i++)s+=p[i]=Math.exp(z[i]);
        for(int i=0;i<10;i++)p[i]/=s;
        return p;
    }
    @Test public void signedUpdatesDifferentiateBothDeclaredLossesWithFixedIssueWeights(){
        Random r=new Random(1735);
        double[] z=new double[10],g=new double[10],scratch=new double[10];
        for(boolean swap:new boolean[]{false,true})for(int y=0;y<10;y++){
            for(int i=0;i<10;i++)z[i]=r.nextGaussian();
            double[] p=prob(z);int m=top(p);
            assertEquals(3,Integer.bitCount(m));
            assertTrue(objective(swap,false,p,p,7,56,m,y,g)>0);
            assertEquals(0,Arrays.stream(g).sum(),2e-14);
            for(int i=0;i<10;i++){
                double v=z[i],e=1e-5;
                z[i]=v+e;double hi=objective(swap,false,prob(z),p,7,56,m,y,scratch);
                z[i]=v-e;double lo=objective(swap,false,prob(z),p,7,56,m,y,scratch);
                z[i]=v;
                assertEquals(g[i],(lo-hi)/(2*e),2e-9);
            }
            double[] mean=new double[10];
            for(int j=0;j<10;j++){
                objective(swap,false,p,p,7,56,m,j,scratch);
                for(int i=0;i<10;i++)mean[i]+=p[j]*scratch[i];
            }
            for(double v:mean)assertEquals(0,v,1.e-14);
        }
    }
    @Test public void addressRoundTripsWithoutChangingGenericLiteralContract(){
        Node a=leaf("crosscond",3),b=leaf("knn",2,5);
        for(int address:new int[]{PATH,59213515,OrbitFitR24.key(OrbitSpectrumR24.pair(254,255),1739)}){
            for(String kind:new String[]{COVER,EXCHANGE}){
                Node n=compose(kind,a,b,address);
                assertNull(rangeAndCausality(n));assertEquals(address,path(parse(n.toString())));
                assertNotNull(describe(n));
                assertTrue(n.kids[2].param>0&&n.kids[2].param<1);
                assertNotNull(rangeAndCausality(op(kind,a,b,constant(n.kids[2].param+1.e-10),n.kids[3])));
            }
        }
        assertNotNull(rangeAndCausality(constant(1001)));
    }
    @Test public void weakAndDuplicateSourcesAreNotASecondIdea(){
        Node a=leaf("crosscond",3),b=leaf("knn",2,5);
        for(String kind:new String[]{COVER,EXCHANGE}){
            assertEquals(Type.PROB,type(parse(model(kind).toString())));
            for(Node other:new Node[]{a,leaf("crosscond",2),leaf("freq",1,32),constant(4),leaf("trans1"),model(kind)})
                assertThrows(IllegalArgumentException.class,()->compose(kind,a,other,PATH));
            assertThrows(IllegalArgumentException.class,()->compose(kind,b,a,PATH));
            assertThrows(IllegalArgumentException.class,()->compose(kind,a,b,1));
            assertThrows(IllegalArgumentException.class,()->type(op(kind,a,b,constant(1.25),constant(25))));
        }
    }
    @Test public void permutationOfNamesIsNotADecision(){
        double[] scores={7,7,6,6,6,6,4,3,2,1},x=new double[K*D];
        assertEquals(0,top(scores));assertEquals(0,ranks(scores,x,0));
        for(int i=0;i<10;i++)assertEquals(i<2?1:i<6?.25:0,x[i*D+1]+.3,1e-15);
        int n=144;var data=ReplayDatasetR27.synthetic(n,178,null);
        double[] raw=new double[n*10];
        for(String k:new String[]{COVER,EXCHANGE}){
            Audit a=new Audit();
            double[] none=run(k,data,raw,raw,data.draws,n,Cut.FULL,a);
            assertEquals(0,a.issued);assertTrue(a.learned>100);
            for(double v:none)assertTrue(Double.isNaN(v));
        }
    }
    @Test public void lateLabelsExpirationHolesAndColdRestartsArePointInTime(){
        int n=966;var d=ReceiptMatrixR24Test.mixed(n,458,-1,112);
        var f=new SwitchTreeR24Test.Fixture(n,323);
        Arrays.fill(f.a,1530,1560,Double.NaN);
        for(String k:new String[]{COVER,EXCHANGE}){
            Audit a=new Audit();double[] full=run(k,d,f.a,f.b,d.draws,n,Cut.FULL,a);
            assertTrue(a.resets>0&&a.late>0&&a.expired>0);
            assertTrue(a.changed>0&&a.stable>0&&a.issued>300);
            assertTrue(a.learned+a.expired+a.missing<=n);
            assertTrue(a.wins+a.losses<=a.learned);
            int end=341;var y=d.draws.clone();
            Arrays.fill(y,end-1,n,null);
            double[] prefix=run(k,d,f.a,f.b,y,end,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(full,end*10),Arrays.copyOf(prefix,end*10),0);
            for(int i=end*10;i<n*10;i++)assertTrue(Double.isNaN(prefix[i]));
            var frozen=new Audit();
            run(k,d,f.a,f.b,new int[n][],n,Cut.FROZEN,frozen);
            assertEquals(0,frozen.learned);
            assertArrayEquals(full,run(k,d,f.a,f.b,d.draws,n,Cut.FULL,null),0);
        }
    }
    @Test public void scopedAndPublicReadoutsAreTheSameAndEachAblationIsExecutable(){
        var d=ReplayDatasetR27.synthetic(509,901,null);
        try(var cache=new FeatureCacheR27(d)){
            for(String k:new String[]{COVER,EXCHANGE}){
                Node node=model(k);
                var a=eval(node.kids[0],cache,1);var b=eval(node.kids[1],cache,1);
                var full=eval(node,cache,1);
                assertArrayEquals(full,run(k,d,a,b,d.draws,d.size(),Cut.FULL,null),0);
                assertArrayEquals(full,run(k.equals(COVER)?EXCHANGE:COVER,d,a,b,d.draws,d.size(),Cut.OTHER_LOSS,null),0);
                for(Cut cut:Cut.values())if(cut!=Cut.FULL&&cut!=Cut.FROZEN){
                    var audit=new Audit();
                    var ctrl=run(k,d,a,b,d.draws,d.size(),cut,audit);
                    assertTrue(cut.toString(),audit.issued>100);
                    assertFalse(cut.toString(),Arrays.equals(full,ctrl));
                }
            }
        }
    }
}
