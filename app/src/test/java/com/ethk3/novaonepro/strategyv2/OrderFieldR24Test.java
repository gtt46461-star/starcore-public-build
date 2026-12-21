package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.OrderFieldR24.*;

public final class OrderFieldR24Test {
    static double[] random(Random r){
        double[] v=new double[K];double sum=0.;
        for(int i=0;i<K;i++){v[i]=1.+r.nextDouble();sum+=v[i];}
        for(int i=0;i<K;i++)v[i]/=sum;
        return v;
    }
    @Test public void normalEquationsRecoverTheMultivariateBatchAfterArbitraryArrivals(){
        var r=new Random(991);var x=new OrderFieldR24();
        for(boolean paths:new boolean[]{true,false}){
            var state=new OrderFitR24();
            double[][] h=new double[DIM][DIM];double[] b=new double[DIM];
            for(int i=0;i<DIM;i++)h[i][i]=1.;
            for(int t=0;t<134;t++){
                var p=random(r);var q=random(r);int y=r.nextInt(K);
                x.prepare(p,q,paths,true,true);
                for(int j=0;j<DIM;j++){
                    double mean=0.;
                    for(int i=0;i<K;i++){
                        double a=x.x[i][j];mean+=a;b[j]+=a*((i==y?1.:0.)-p[i]);
                        for(int k=0;k<DIM;k++)h[j][k]+=a*x.x[i][k];
                    }
                    assertEquals(0.,mean,1.e-12);
                }
                state.accept(x,p,y);
            }
            assertEquals(134,state.observations);
            for(int j=0;j<DIM;j++){
                double v=0.;
                for(int i=0;i<DIM;i++)v+=h[j][i]*state.beta[i];
                assertEquals(b[j],v,1.e-10);
                for(int k=0;k<DIM;k++){
                    double z=0.;
                    for(int i=0;i<DIM;i++)z+=h[j][i]*state.inverse[i][k];
                    assertEquals(j==k?1.:0.,z,1.e-11);
                }
            }
            state.clear();assertEquals(0,state.observations);
            assertArrayEquals(new double[DIM],state.beta,0.);
        }
    }
    @Test public void tiesStochasticTransportAndOrbitGeometrySurviveAnArbitraryRelabeling(){
        var r=new Random(144);
        for(int t=0;t<100;t++){
            double[] p=random(r),q=random(r),a=new double[K],b=new double[K];
            p[0]=p[4]=(p[0]+p[4])/2.;
            if(t%2==0)q[3]=q[7]=(q[3]+q[7])/2.;
            var alias=CircuitPolicyR24Test.shuffle(r);
            for(int i=0;i<K;i++){a[alias[i]]=p[i];b[alias[i]]=q[i];}
            var before=new OrderFieldR24();var after=new OrderFieldR24();
            before.prepare(p,q,true,true,true);after.prepare(a,b,true,true,true);
            assertEquals(OrderTreeR24.region(before,true,false),OrderTreeR24.region(after,true,false));
            for(int i=0;i<K;i++){
                double row=0.,col=0.;
                for(int j=0;j<K;j++){row+=before.p[K*i+j];col+=before.p[K*j+i];}
                assertEquals(1.,row,1.e-13);assertEquals(1.,col,1.e-13);
                assertArrayEquals(before.x[i],after.x[alias[i]],1.e-13);
            }
        }
    }
    @Test public void codeChargesBothChildrenAndOneLeafCanNeverCountAsTwoLabels(){
        var tree=new OrderTreeR24();
        double[][] p={{.7,.1,.2},{.1,.7,.2},{.4,.4,.2},{.3,.3,.4}};
        int a=1<<OrderTreeR24.DEPTH,b=a+a/2;
        assertEquals(0,tree.elect(a,false,0));
        for(int t=0;t<34;t++){
            for(int y=0;y<2;y++){
                int leaf=y==0?a:b;
                assertFalse(tree.observe(leaf,p,y,tree.elect(leaf,false,0),0,true));
                if(t==0)assertFalse(tree.nodes[1].split);
            }
        }
        assertTrue(tree.nodes[1].split);
        assertEquals(68,tree.nodes[1].seen);
        assertEquals(34,tree.nodes[b].seen);
        assertEquals(0,tree.elect(a,false,0));assertEquals(1,tree.elect(b,false,0));
        int epoch=tree.epoch;tree.clear();assertTrue(tree.epoch>epoch);
        assertEquals(0,tree.elect(b,false,0));assertFalse(tree.nodes[1].split);
    }
}
