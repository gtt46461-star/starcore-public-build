package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankOddsR24.*;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.*;

public final class RankOddsR24Test {
    static double[] base(){return new double[]{.05,.15,.01,.09,.20,.10,.08,.12,.04,.16};}
    static double[] neutral(){
        double[] p=new double[K];Arrays.fill(p,.1);return p;
    }
    static double[][] one(){
        var x=new double[DIM][K];
        for(int d=0;d<K;d++)x[7][d]=d<5?-1.:1.;
        return x;
    }
    static double[] prior(){return new double[]{0.,0.,0.,0.,0.,-1.,0.,0.};}
    @Test public void forecastRecreatesFullMixtureOfNormalizedLawsAndScoresOnlyTheIssuedExposure(){
        var m=new RankOddsR24(true);
        var rng=new Random(733);double[][] x=new double[DIM][K];
        for(int t=0;t<200;t++){
            var f=new Frame();double[] p=base(),v=new double[DIM];
            for(int i=0;i<DIM;i++){
                v[i]=rng.nextDouble()*2.-1.;
                for(int j=0;j<K;j++)x[i][j]=rng.nextDouble()*2.-1.;
            }
            assertTrue(m.issue(f,t,x,p,true,v));
            double[] due=new double[PATHS],expected=base();
            int actual=rng.nextInt(K);
            double sum=0.;
            for(int k=0;k<PATHS;k++){
                double w=Math.exp(m.odds(k))/PATHS;
                double b=m.coefficient(k)*v[k/DIM];
                double[] p0=base();double total=0;
                for(int j=0;j<K;j++){
                    double value=p0[j]*(1.+b*f.residual[k%DIM][j]);
                    assertTrue(value>0.);total+=value;expected[j]+=value*w;
                    if(j==actual)due[k]=m.odds(k)+Math.log(value/p0[j]);
                }
                assertEquals(1.,total,1.e-13);sum+=w;
            }
            for(int j=0;j<K;j++)expected[j]/=1+sum;
            assertArrayEquals(expected,p,1.e-13);
            int old=m.resets;m.settle(f,t+1,actual);
            if(old==m.resets)for(int k=0;k<PATHS;k++)assertEquals(due[k],m.odds(k),1.e-12);
            assertThrows(IllegalStateException.class,()->m.settle(f,301,actual));
        }
    }
    @Test public void singleSignedInteractionCanPayTheWholeSearchWithoutMarginalEvidence(){
        var m=new RankOddsR24(false);
        var none=new Frame();var x=one();var a=neutral();
        assertFalse(m.issue(none,0,x,a,false,null));
        m.settle(none,1,8);
        int direction=5*DIM+7;int paid=0;
        for(int t=1;t<=81;t++){
            var f=new Frame();var p=neutral();boolean earlier=m.odds(direction)>PRICE;
            boolean active=m.issue(f,t,x,p,false,prior());
            assertEquals(earlier,active);
            if(!active)assertArrayEquals(neutral(),p,0.);
            else{paid++;assertTrue(p[6]>p[3]);}
            m.settle(f,t+1,6);
            for(int k=0;k<PATHS;k++)if(k!=direction)assertEquals(0.,m.odds(k),0.);
        }
        assertEquals(paid,m.alone);assertTrue(paid>40);assertEquals(direction,m.edge);
        assertEquals(81,m.samples(direction));assertTrue(m.coefficient(direction)<0);
        m.clear();var f=new Frame();assertFalse(m.issue(f,94,x,neutral(),false,prior()));
        assertEquals(0,m.samples(direction));
    }
    @Test public void markArrivingAfterReversalIsChargedToItsRetiredEdgeOnly(){
        var m=new RankOddsR24(true);var fixed=new RankOddsR24(false);
        var x=one();var delayed=new Frame();int direction=5*DIM+7;
        for(int t=0;t<160;t++)for(var learner:Arrays.asList(m,fixed)){
            var f=new Frame();
            learner.issue(f,t,x,neutral(),false,prior());
            if(t==99){
                if(learner==m)delayed=f;
                continue;
            }
            learner.settle(f,t+1,t<100?9:0);
        }
        assertEquals(1,m.resets);assertEquals(0,fixed.resets);
        assertTrue(m.coefficient(direction)>0&&fixed.coefficient(direction)<0);
        double now=m.odds(direction);
        int count=m.samples(direction),other=m.samples(1);
        m.settle(delayed,161,8);
        assertEquals(now,m.odds(direction),0.);assertEquals(count,m.samples(direction));
        assertEquals(1,m.stale);assertEquals(other+1,m.samples(1));
    }
    @Test public void repeatedUnsettledInputsAndIdenticalRanksCanNeverFitFromFutureSupport(){
        var m=new RankOddsR24(true);var x=one();
        for(int t=0;t<100;t++)assertFalse(m.issue(new Frame(),t,x,neutral(),false,prior()));
        assertEquals(0,m.scored);
        for(double[] u:x)Arrays.fill(u,1.);
        for(int t=0;t<600;t++){
            var f=new Frame();assertFalse(m.issue(f,t,x,neutral(),false,prior()));
            m.settle(f,t+1,t%10);
        }
        assertEquals(0,m.changed);assertEquals(0,m.dominant);assertEquals(0,m.resets);
    }
}
