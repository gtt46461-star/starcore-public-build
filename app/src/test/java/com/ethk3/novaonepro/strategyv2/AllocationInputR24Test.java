package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;

public final class AllocationInputR24Test {
    static double[] values(Random rng){
        double[] v=new double[CELLS];for(int j=0;j<CELLS;j++)v[j]=rng.nextGaussian();return v;
    }
    @Test public void anchorEveryShiftToTheDonorAndReopenGapsOnlyWhenRevealed(){
        int n=883;
        var d=RankSurfaceR24Test.data(n,641,221,8,-1,false);
        for(boolean timely:new boolean[]{false,true}){
            var a=leaf("crosscond",2);var b=leaf("fdecay",9,128);
            assertEquals(1,shift(a,9,8).ints[0]);assertEquals(10,shift(a,9,7).ints[0]);
            assertEquals(2,a.ints[0]);assertEquals(128,shift(b,9,1).ints[1]);
            var input=new AllocationInputR24(a,b,d,9,d.draws,n,timely);
            var x=new double[10*n];var y=x.clone();
            var mode=timely?ArrivalPathR24.Cut.ON_TIME_ONLY:ArrivalPathR24.Cut.FULL;
            ArrivalPathR24.fill(op(ArrivalPathR24.PATH,a),d,9,d.draws,n,x,mode,null);
            ArrivalPathR24.fill(op(ArrivalPathR24.WINDOW,b),d,9,d.draws,n,y,mode,null);
            assertThrows(IllegalArgumentException.class,()->input.read(1));
            for(int i=0;i<n;i++){
                input.read(i);
                for(int j=0;j<N;j++){
                    assertEquals(x[N*i+j],input.path[80+j],0.);
                    assertEquals(y[N*i+j],input.context[80+j],0.);
                }
            }
            assertEquals(timely?0:10,input.transition.late);
            assertEquals(input.transition.late,input.observation.late);
            assertTrue(input.transition.restarts>=10);
            assertThrows(IllegalArgumentException.class,()->input.read(n-1));
        }
    }
    @Test public void twoProductsHaveDistinctInteractionsAndNoRowOrColumnIntercept(){
        Random r=new Random(443);
        double[][] span={values(r),values(r)};
        for(int j=0;j<2;j++){project(span[j]);assertTrue(residual(span[j],span,j));}
        double[] x=new double[CELLS],y=x.clone();
        product(span[0],span[1],x);contract(span[0],span[1],span[0],y);
        assertTrue(residual(x,span,2));assertTrue(residual(y,span,2));
        assertTrue(Math.abs(inner(x,y))<.99*CELLS);
        for(var v:new double[][]{span[0],span[1],x,y}){
            assertEquals(CELLS,inner(v,v),1.e-10);
            for(int i=0;i<N;i++){
                double row=0,col=0;for(int j=0;j<N;j++){row+=v[i*N+j];col+=v[j*N+i];}
                assertEquals(0.,row,1.e-11);assertEquals(0.,col,1.e-11);
            }
        }
        for(var v:span){assertEquals(0.,inner(v,x),1.e-10);assertEquals(0.,inner(v,y),1.e-10);}
        for(int i=0;i<CELLS;i++)y[i]=3.*(i%N)-7.*(i/N);
        project(y);assertFalse(normalize(y));
        for(double v:y)assertEquals(0.,v,0.);
    }
    @Test public void compareEveryMarginalAndJointNormalizerToIndependentLogDomainInference(){
        Random rng=new Random(90291);
        var exact=new AllocationMassR24();
        double[] p=new double[CELLS],q=p.clone();
        for(int i=0;i<35;i++){
            double[] s=values(rng);double[][] scores=new double[N][N];
            for(int j=0;j<CELLS;j++)scores[j/N][j%N]=s[j];
            var ref=ExactPermutationR26.infer(scores,null);
            assertEquals(ref.logZ,exact.infer(s,p,false),1.e-10);
            for(int a=0;a<N;a++){
                double col=0.,row=0.;
                for(int b=0;b<N;b++){
                    assertEquals(ref.marginal[a][b],p[a*N+b],1.e-11);
                    row+=p[a*N+b];col+=p[b*N+a];
                    s[a*N+b]+=a-b;
                }
                assertEquals(1.,col,1.e-12);assertEquals(1.,row,1.e-12);
            }
            exact.infer(s,q,false);assertArrayEquals(p,q,1.e-12);
            exact.infer(s,q,true);assertFalse(Arrays.equals(p,q));
        }
        double[] s=new double[CELLS];s[7]=Double.NaN;
        assertThrows(IllegalArgumentException.class,()->exact.infer(s,q,false));
        s[7]=1000;
        assertThrows(IllegalArgumentException.class,()->exact.infer(s,q,false));
    }
}
