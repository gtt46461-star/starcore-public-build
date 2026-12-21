package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.HankelProgramR24.Cut;
import static com.ethk3.novaonepro.strategyv2.HankelPartitionR24.*;

public final class HankelBoundaryR24Test {
    // Enumerate tree partitions independently of the lattice, with
    // exact beta-binomial leaf probabilities in ordinary arithmetic.
    private static double joint(int[] x,int[] y,int n,int mask,int value){
        int r=0,s=0;
        double p=1.;
        for(int j=0;j<n;j++)if((x[j]&mask)==value){
            p*=(.5+(y[j]==1?r:s))/(1.+r+s);
            if(y[j]==1)r++;else s++;
        }
        if(r+s<2||mask==SETS-1)return p;
        double split=0.;
        for(int bit=1;bit<SETS;bit*=2)if((mask&bit)==0)
            split+=joint(x,y,n,mask|bit,value)*joint(x,y,n,mask|bit,value|bit);
        return .5*(p+split/(AXES-Integer.bitCount(mask)));
    }
    @Test public void posteriorIntegratesAllSplitOrdersAndForgetsClearedLabels(){
        var fit=new HankelPartitionR24(Cut.NO_CHANGE);
        int[] x={13,2,13,16,29,29,11,13,4,7,4,24,21,2,1,30,1,17,10,4,13};
        int[] y=new int[x.length];
        for(int i=0;i<x.length;i++){
            double base=joint(x,y,i,0,0);y[i]=1;
            double p=joint(x,y,i+1,0,0)/base;
            assertEquals(p,fit.forecast(x[i]),2.e-13);
            assertEquals(p,fit.forecast(x[i]),2.e-13);
            assertEquals(i,fit.known());
            y[i]=Integer.bitCount(x[i])%2;
            fit.learn(x[i],y[i]);
            assertEquals(StrictMath.log(joint(x,y,i+1,0,0)),fit.logEvidence(),2.e-13);
        }
        fit.clear();assertEquals(0,fit.known());assertEquals(0.,fit.logEvidence(),0.);
        for(int code=0;code<SETS;code++)assertEquals(.5,fit.forecast(code),2.e-14);
        assertThrows(IllegalArgumentException.class,()->fit.forecast(SETS));
        assertThrows(IllegalArgumentException.class,()->fit.learn(0,-1));
    }
    @Test public void interactionAndAReversalAreLearnedOnLaterLabelsOnly(){
        var full=new HankelPartitionR24(Cut.FULL);
        var pooled=new HankelPartitionR24(Cut.NO_SUBSET);
        var stable=new HankelPartitionR24(Cut.NO_CHANGE);
        var random=new Random(9344621);
        double[] gains=new double[2];
        int[] right=new int[2];
        for(int t=0;t<1024;t++){
            int phase=t/512;
            int code=random.nextInt(SETS);
            double a=full.forecast(code),b=pooled.forecast(code),c=stable.forecast(code);
            int y=phase^((code>>>1)&1)^((code>>>4)&1);
            if(t%512>=256){
                double alt=phase==0?b:c;
                gains[phase]+=StrictMath.log(y==1?a/alt:(1.-a)/(1.-alt));
                if((a>.5)==(y==1))right[phase]++;
            }
            full.learn(code,y);pooled.learn(code,y);stable.learn(code,y);
        }
        for(int h=0;h<2;h++){
            assertTrue(Arrays.toString(right),right[h]>=250);
            assertTrue(Arrays.toString(gains),gains[h]>0.);
        }
        assertTrue(full.populated>SETS);
        assertEquals(CELLS,full.populated);
    }
    private static HankelIssueR24 ticket(int n){
        var f=new HankelIssueR24();f.time=n;f.emitted=true;f.window.used=1;
        double[] odds={.32,.22,.14,.12,.06,.05,.04,.03,.015,.005};
        System.arraycopy(odds,0,f.full.p,0,10);
        f.full.k3=7;
        var b=f.window.initial;b.copy(f.full);b.k3=11;
        b.p[2]=odds[3];b.p[3]=odds[2];
        return f;
    }
    @Test public void disjointSeatsRespectTimeTiesSpectrumAndTheLabelThatWasIssued(){
        var a=new HankelBoundaryR24(0,Cut.FULL);
        var first=ticket(1);var next=ticket(2);
        var raw=first.full.p.clone();
        assertArrayEquals(raw,a.issue(first),0.);
        assertArrayEquals(raw,a.issue(next),0.);
        a.settle(next,3);
        assertEquals(1,a.learned);
        assertEquals(0,a.restored);
        assertArrayEquals(raw,first.full.p,0.);
        var third=ticket(3);
        assertArrayEquals(third.window.initial.p,a.issue(third),0.);
        assertArrayEquals(raw,third.full.p,0.);
        a.settle(first,2);
        assertEquals(2,a.learned);
        double expected=StrictMath.log(.25*.26*.26/(.12*.14));
        assertEquals(expected,a.logGain,1.e-12);
        a.settle(third,3);
        assertEquals(1,a.won);assertEquals(0,a.lost);
        a.settle(third,3);
        assertEquals(3,a.learned);
        var fourth=ticket(4);
        assertArrayEquals(fourth.window.initial.p,a.issue(fourth),0.);
        a.settle(fourth,0);assertEquals(3,a.learned);
        var tie=ticket(5);tie.full.p[2]=tie.full.p[3]=.13;
        assertArrayEquals(tie.full.p,a.issue(tie),0.);
        a.settle(tie,2);assertEquals(1,a.ties);assertEquals(3,a.learned);
        a.clear();assertArrayEquals(raw,a.issue(ticket(6)),0.);
        var off=new HankelBoundaryR24(0,Cut.NO_BOUNDARY);
        assertArrayEquals(raw,off.issue(ticket(7)),0.);
        assertEquals(0,off.questions);a.check();off.check();
    }
    @Test public void threeOverlappingPredictionsYieldOnlyOneInformativeOutcome(){
        var a=new HankelBoundaryR24(4,Cut.FULL);
        for(int t=0;t<16;t++){
            var f=ticket(t);
            var b=f.window.initial;b.copy(f.full);
            for(int i=0;i<3;i++){
                double v=b.p[i];b.p[i]=b.p[i+3];b.p[i+3]=v;
            }
            b.k3=56;
            var x=a.issue(f).clone();var y=f.full.p.clone();
            Arrays.sort(x);Arrays.sort(y);assertArrayEquals(x,y,0.);
            a.settle(f,3+t%3);
        }
        assertEquals(48,a.slots);
        assertEquals(16,a.learned);
        assertEquals(15,a.won);
        assertEquals(0,a.lost);
        assertEquals(45,a.swaps);
        a.check();
    }
}
