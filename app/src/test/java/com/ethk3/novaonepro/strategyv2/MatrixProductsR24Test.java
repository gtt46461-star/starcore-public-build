package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.D;
import static com.ethk3.novaonepro.strategyv2.MatrixProductsR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24Test.run;
import static com.ethk3.novaonepro.strategyv2.MatrixContextR24Test.regime;
import static com.ethk3.novaonepro.strategyv2.SetReliabilityR24.MASK;

/** Controlled data and analytical checks, never qualification results. */
public final class MatrixProductsR24Test {
    static double[] series(int n,long seed){
        var r=new Random(seed);
        var x=new double[n];
        for(int i=0;i<n;i++)x[i]=r.nextDouble()*1.8-.9;
        return x;
    }
    static double[] prior(){
        var base=new double[K];
        for(int k=0;k<K;k++)base[k]=(1.+k)/55.;
        return base;
    }
    static double loss(Band b,boolean win){
        b.calibrate(73,.58,.48);
        return -Math.log(win?b.estimate:1.-b.estimate);
    }
    @Test public void twoDifferentLossesAgreeWithAllPartialDerivatives(){
        var b=new Band(0,new MatrixProductsR24.Record());
        double[] x=series(K*D,7),y=series(K*D,43),base=prior();
        double[] w=b.order.beta,h=b.trust.beta;
        System.arraycopy(series(L,415),0,w,0,L);
        System.arraycopy(series(L,611),0,h,0,L);
        b.start(x,y,base,new SetReliabilityR24(true));
        double[] g=new double[L];b.issued.rankGradient(g,7);
        double eps=1.e-5;
        for(int j=0;j<L;j++){
            double start=w[j];
            w[j]=start+eps;b.issued.predict(base,w);double hi=-Math.log(b.issued.p[7]);
            w[j]=start-eps;b.issued.predict(base,w);double lo=-Math.log(b.issued.p[7]);
            w[j]=start;assertEquals((hi-lo)/(2.*eps),g[j],1.e-8);
        }
        for(boolean win:new boolean[]{false,true}){
            loss(b,win);b.confidenceGradient(g,win);
            for(int j=0;j<L;j++){
                double start=h[j];h[j]=start+eps;double hi=loss(b,win);
                h[j]=start-eps;double lo=loss(b,win);
                h[j]=start;assertEquals((hi-lo)/(2.*eps),g[j],1.e-8);
            }
        }
    }
    @Test public void nearFlatRanksCanStillLearnWhenAnAlreadySelectedSetIsReliable(){
        var b=new Band(0,new MatrixProductsR24.Record());
        double[] x=new double[K*D],y=new double[K*D],g=new double[L];
        x[0]=1.;var seal=new SetReliabilityR24(true);
        double raw=.30003;
        for(int t=0;t<100;t++){
            boolean hit=t%2==0;y[1]=hit?1.:-1.;
            b.start(x,y,prior(),seal);
            b.calibrate(7,raw,.4);
            if(t==0)assertEquals(.4,b.rho,0.);
            if(t>60){
                assertTrue(hit?b.estimate>.7:b.estimate<.1);
                assertTrue(hit?b.q>b.old:b.q<b.old);
                assertTrue(b.q>.3&&b.q<raw);
                assertTrue(b.clock>0.);
            }
            b.settle(prior(),7,7,hit?0:9,g);
        }
        assertTrue(b.report.event>0.&&b.report.quadratic>0.);
        b.clear();assertEquals(0,b.exposures);
        b.start(x,y,prior(),seal);b.calibrate(7,raw,.4);
        assertEquals(0.,b.clock,0.);assertEquals(.4,b.rho,0.);
        Arrays.fill(y,0.);b.trust.beta[1]=1.;
        b.start(x,y,prior(),seal);b.calibrate(7,.3,.4);
        assertEquals(.3,b.estimate,0.);assertEquals(.4,b.rho,0.);
    }
    @Test public void everyPairOfFieldsUsesIndependentCenteringAndTheSealedSet(){
        double[] x=series(K*D,72),y=series(K*D,36);
        Row r=new Row();r.form(x,y);
        double[] v=new double[L];r.setFeatures(v,26);
        for(int j=0;j<D;j++)for(int h=0;h<D;h++){
            double expected=0.;
            for(int k=0;k<K;k++){
                double val=0.;
                for(int a=0;a<K;a++)for(int b=0;b<K;b++)
                    val+=(x[k*D+j]-x[a*D+j])*(y[k*D+h]-y[b*D+h])/(K*K);
                assertEquals(val,r.z[k*L+j*D+h],1.e-12);
                expected+=val*(k==1||k==3||k==4?1./3:-1./7);
            }
            assertEquals(expected,v[j*D+h],1.e-12);
        }
        Arrays.fill(y,.8);r.form(x,y);
        for(double z:r.z)assertEquals(0.,z,1.e-14);
        assertThrows(IllegalArgumentException.class,()->r.setFeatures(v,3));
    }
    @Test public void interactionLearnsTheSignOfAPairWithNoSingleFieldEffect(){
        for(int polarity:new int[]{-1,1}){
            var b=new Band(0,new MatrixProductsR24.Record());
            double[] x=new double[K*D],y=new double[K*D],base=prior(),g=new double[L];
            var chooser=new SetReliabilityR24(true);
            for(int t=0;t<128;t++){
                int u=2*(t&1)-1,v=2*((t>>1)&1)-1;
                x[2]=x[D+2]=u*.6;
                y[5]=v*.6;y[D+5]=-v*.6;
                b.start(x,y,base,chooser);
                int a=u*v*polarity==1?0:1;
                if(t>=80)assertTrue(b.issued.p[a]>b.issued.p[1-a]);
                b.issued.rankGradient(g,a);b.order.train(g);
                assertEquals(0.,b.share,0.); // no paid comparisons in this exercise
            }
            assertTrue(polarity*b.order.beta[2*D+5]>0.);
            for(int j=0;j<L;j++)if(j!=2*D+5)assertEquals(0.,b.order.beta[j],0.);
        }
    }
    @Test public void earnedShareCanReturnToZeroAndCannotBeInheritedAcrossGaps(){
        var e=new Evidence();assertEquals(0.,e.weight(0),0.);
        e.pay(2.);assertTrue(e.weight(0)>e.weight(1));
        e.pay(.25);assertEquals(0.,e.weight(0),0.);
        e.pay(4.);assertTrue(e.weight(0)>0.);
        e.clear();assertEquals(0,e.paid);assertEquals(0.,e.weight(0),0.);
    }
    @Test public void trainingOnlyRowsCannotBuyAVoteOrRetroactivelyIssueATicket(){
        var d=regime(1500,1210,1500);
        var a=new Audit();run(MEMORY,d,1211,Cut.FULL,a);
        var log=a.windows.products;
        assertEquals(0,log.actual.paid);
        for(int j=0;j<log.bands.length;j++){
            var b=log.bands[j];
            if(j<=2)assertTrue(b.rows>0);else assertEquals(0,b.rows);
            assertEquals(0,b.rankOn+b.timeOn+b.won+b.lost+b.changed+b.paid);
        }
        var later=new Audit();run(MEMORY,d,d.size(),Cut.FULL,later);
        assertTrue(later.windows.products.actual.paid>0);
        assertEquals(log.bands[0].rows,later.windows.products.bands[0].rows);
    }
    @Test public void timingCanMoveConfidenceButNeverTheOrderAtAnyLaterPeriod(){
        var d=regime(1450,0,870);
        var a=new Audit();var nt=new Audit();var nr=new Audit();
        var full=run(DEEP,d,d.size(),Cut.FULL,a);
        var raw=run(DEEP,d,d.size(),Cut.NO_CROSS_CONFIDENCE,nt);
        var off=run(DEEP,d,d.size(),Cut.NO_CROSS_RANK,nr);
        var uncapped=new Audit();
        var free=run(DEEP,d,d.size(),Cut.NO_EXCHANGE_PROOF,uncapped);
        var r=a.windows.products.actual;
        int moved=0,switched=0,unconfirmed=0;
        var seal=new SetReliabilityR24(true);
        for(int i=0;i<d.size()*K;i+=K){
            if(!Arrays.equals(full,i,i+K,raw,i,i+K))moved++;
            int set=seal.seal(full,i)&MASK;
            assertEquals(set,seal.seal(raw,i)&MASK);
            if(set!=(seal.seal(off,i)&MASK))switched++;
            if((seal.seal(free,i)&MASK)!=(seal.seal(off,i)&MASK))unconfirmed++;
        }
        System.out.println("PROBE SYNTHETIC PRODUCTS paid="+r.paid+" rank="+r.rankOn+
                " confidence="+r.timeOn+" sets="+switched+" unguarded="+unconfirmed+" masses="+moved);
        assertTrue(r.rankOn>0&&r.timeOn>0&&moved>0);
        // This fixture has no repeatable improvement from its proposed
        // exchanges. The same learner without the paired guard swaps.
        assertEquals(0,switched);
        assertTrue(unconfirmed>0&&uncapped.windows.products.actual.changed>0);
        assertTrue(a.windows.products.exchange.groups[0].paid>0);
        assertEquals(0,r.changed);
        assertEquals(0,nt.windows.products.actual.timeOn);
        assertEquals(0,nr.windows.products.actual.rankOn);
        assertEquals(0,nr.windows.products.actual.changed);
        assertEquals(a.changes,nt.changes);assertEquals(a.shocks,nt.shocks);
        assertEquals(r.changed,nt.windows.products.actual.changed);
        assertArrayEquals(Arrays.copyOf(full,870*K),run(DEEP,d,870,Cut.FULL,new Audit()),0.);
        var alt=regime(1450,0,1450);
        assertArrayEquals(Arrays.copyOf(full,871*K),run(DEEP,alt,871,Cut.FULL,new Audit()),0.);
    }
}
