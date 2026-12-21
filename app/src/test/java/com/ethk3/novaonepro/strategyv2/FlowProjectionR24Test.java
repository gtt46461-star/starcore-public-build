package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PositionFlowR24.*;

public final class FlowProjectionR24Test {
    @Test public void entireScoreSystemAgreesWithIndependentPairExpansion(){
        var r=new Random(309);
        var model=new FlowProjectionR24(false,false);
        double[] x=new double[W*K],p=new double[K],out=new double[K],beta=new double[W];
        double[] target=new double[W],normal=new double[W*W];
        var f=new FlowProjectionR24.Frame();
        for(int i=0;i<W;i++)normal[W*i+i]=1.;
        for(int t=0;t<281;t++){
            double z=0.;
            for(int d=0;d<K;d++){p[d]=1.e-5+r.nextDouble();z+=p[d];}
            for(int d=0;d<K;d++)p[d]/=z;
            for(int j=0;j<x.length;j++)x[j]=r.nextDouble()*2.-1.;
            Arrays.fill(x,2*K,3*K,.31);
            System.arraycopy(x,0,x,K,K); // exact collinearity
            model.predict(f,p,x,out);FlowTreeR24Test.sum(out);
            if(t==0)assertArrayEquals(p,out,0.);
            int y=r.nextInt(K);
            for(int i=0;i<W;i++){
                for(int d=0;d<K;d++){
                    target[i]+=p[d]*(x[i*K+y]-x[i*K+d]);
                    for(int e=0;e<d;e++){
                        double v=p[d]*p[e]*(x[i*K+d]-x[i*K+e]);
                        for(int j=0;j<W;j++)
                            normal[W*i+j]+=v*(x[j*K+d]-x[j*K+e]);
                    }
                }
            }
            model.learn(f,p,x,y);model.coefficients(beta);
            for(int i=0;i<W;i++){
                double sum=0.;
                for(int j=0;j<W;j++)sum+=normal[i*W+j]*beta[j];
                assertEquals(target[i],sum,5.e-11);
            }
            assertEquals(beta[0],beta[1],2.e-14);
            assertEquals(0.,beta[2],1.e-13);
        }
        assertEquals(281,model.settled);
    }
    @Test public void restartCannotTakeTheTriggerOrAnEarlierDelayedTicket(){
        var model=new FlowProjectionR24(false,true);
        var keep=new FlowProjectionR24(false,false);
        double[] x=FlowTreeR24Test.data(),p=FlowTreeR24Test.equal(),q=new double[K],k=new double[K];
        var f=new FlowProjectionR24.Frame();var g=new FlowProjectionR24.Frame();
        for(int t=0;t<120;t++){
            model.predict(f,p,x,q);keep.predict(g,p,x,k);
            assertArrayEquals(k,q,0.);
            model.learn(f,p,x,0);keep.learn(g,p,x,0);
        }
        assertTrue(q[1]>q[2]&&q[2]>q[9]);
        var delayed=new FlowProjectionR24.Frame();
        model.predict(delayed,p,x,q);
        for(int t=0;model.shifts==0&&t<50;t++){
            model.predict(f,p,x,q);keep.predict(g,p,x,k);
            model.learn(f,p,x,9);keep.learn(g,p,x,9);
        }
        assertEquals(1,model.shifts);
        assertEquals(0,model.age);
        model.learn(delayed,p,x,0);keep.learn(delayed,p,x,0);
        assertEquals(1,model.stale);assertEquals(0,model.age);
        model.predict(f,p,x,q);keep.predict(g,p,x,k);
        assertArrayEquals(p,f.current,0.);
        assertArrayEquals(k,f.expanding,0.);
        for(int t=0;t<32;t++){
            model.predict(f,p,x,q);FlowTreeR24Test.sum(q);
            model.learn(f,p,x,9);
        }
        assertTrue(q[9]>q[1]&&model.weight>.8);
        assertTrue(model.changed>20);
        model.clear();model.predict(f,p,x,q);
        assertArrayEquals(p,q,0.);
        assertThrows(IllegalArgumentException.class,()->model.learn(f,p,x,K));
    }
    @Test public void suppressingOffDiagonalTermsChangesTheSolution(){
        var full=new FlowProjectionR24(false,false);var diag=new FlowProjectionR24(true,false);
        double[] x=FlowTreeR24Test.data(),p=FlowTreeR24Test.equal(),q=new double[K],k=new double[K];
        var f=new FlowProjectionR24.Frame();var g=new FlowProjectionR24.Frame();
        for(int t=0;t<90;t++){
            full.predict(f,p,x,q);diag.predict(g,p,x,k);
            full.learn(f,p,x,t%3);diag.learn(g,p,x,t%3);
        }
        assertTrue(Math.abs(k[0]-q[0])>.005);
        FlowTreeR24Test.sum(q);FlowTreeR24Test.sum(k);
    }
}
