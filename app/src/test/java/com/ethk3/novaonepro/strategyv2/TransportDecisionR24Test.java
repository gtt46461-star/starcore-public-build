package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TransportDecisionR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;

public final class TransportDecisionR24Test {
    private static double[] p(double mass){
        double[] a=new double[10];Arrays.fill(a,(1.-mass)/7.);
        a[0]=mass*.43;a[1]=mass*.32;a[2]=mass*.25;
        // Distinct scores below the boundary.
        for(int i=3;i<10;i++)a[i]+=(i-6)*.0001;
        return a;
    }
    private static double[] shift(double[] a,double[] b){
        double[] s=new double[10];
        for(int i=0;i<10;i++)s[i]=StrictMath.log(b[i]/a[i]);
        return s;
    }
    @Test public void aWinningReorderCannotMoveTheClock(){
        Audit audit=new Audit();
        var r=new TransportDecisionR24(audit);
        double[] a=p(.54),b=p(.54),out=new double[10];
        double swap=b[2];b[2]=b[8];b[8]=swap;
        var z=shift(a,b);
        Plan f=new Plan();
        boolean changed=false;
        for(int i=0;i<35;i++){
            boolean applied=r.route(i,a,z,out,f);
            assertEquals(0,f.action);
            assertFalse(f.time);
            if(i==0)assertFalse(applied);
            if(applied){
                changed=true;
                assertTrue(f.order);
                assertEquals(top(b),top(out));
                double[] x=a.clone(),y=out.clone();
                Arrays.sort(x);Arrays.sort(y);assertArrayEquals(x,y,0.);
            }
            r.receive(f,top(applied?out:a),8);
        }
        assertTrue(changed);
        assertEquals(0,audit.treeAdded+audit.treeDropped);
        assertTrue(audit.treeRanked<audit.treeOffers);
    }
    @Test public void disagreementCreditsStayOnTheirOwnTimingAction(){
        for(boolean add:new boolean[]{true,false}){
            var audit=new Audit();
            var r=new TransportDecisionR24(audit);
            double[] a=p(add?.44:.76),b=p(add?.76:.44),out=new double[10];
            var z=shift(a,b);
            var f=new Plan();
            for(int i=0;i<70;i++)assertFalse(r.route(i,p(.54),null,out,f));
            int applied=0;
            for(int i=70;i<89;i++){
                boolean ok=r.route(i,a,z,out,f);
                assertEquals(add?1:-1,f.action);
                assertFalse(f.order);
                assertEquals(f.time,ok);
                if(i==70)assertFalse(ok);
                if(ok){assertEquals(top(a),top(out));assertArrayEquals(b,out,1e-14);applied++;}
                r.receive(f,top(a),add?1:8);
            }
            assertTrue(applied>0);
            assertEquals(applied,add?audit.treeAddsSettled:audit.treeDropsSettled);
            assertEquals(add?applied:0,audit.treeAddsHit);assertEquals(0,audit.treeDropsHit);
            assertFalse(r.route(89,b,shift(b,a),out,f));
            assertEquals(add?-1:1,f.action);
            assertEquals(0,audit.treeRanked);
            r.reset();
            assertFalse(r.route(90,a,z,out,f));assertEquals(0,f.action);
        }
    }
    @Test public void aPreviouslyUsefulOrientationCanReverseAndAnOldReceiptCannotReopenIt(){
        Lane l=new Lane(.5);
        for(int i=0;i<36;i++)assertFalse(l.reveal(l.prediction(),l.epoch,true));
        assertTrue(l.allowed());int old=l.epoch;double delayed=l.prediction();
        for(int i=0;i<12&&l.epoch==old;i++)l.reveal(l.prediction(),l.epoch,false);
        assertNotEquals(old,l.epoch);assertFalse(l.allowed());
        for(int i=0;i<30;i++)assertFalse(l.reveal(delayed,old,true));
        assertEquals(0,l.trials);
        assertFalse(l.allowed());
    }

    @Test public void tiedRankCannotAllocateAnUnjustifiedLargerBin(){
        double[] q=p(.54);
        q[4]=q[6];
        int[] order={0,1,2,9,8,7,6,4,5,3};
        assertFalse(assign(new double[10],q,order,p(.55),order));
    }
}
