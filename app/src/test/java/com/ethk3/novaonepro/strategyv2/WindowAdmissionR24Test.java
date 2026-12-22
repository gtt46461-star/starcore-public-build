package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.WindowAdmissionR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;

public final class WindowAdmissionR24Test {
    static final class Rig {
        final ReplayDatasetR27 data=ReplayDatasetR27.synthetic(1400,27,new int[]{});
        final Log audit=new Log();
        final WindowAdmissionR24 gate=new WindowAdmissionR24(data.size(),
                PolicyAstR27.leaf(OrthogonalPathR24.VOTE_ORDER,1,2),4,audit);
        final double[] base={.6,.5,.4,.3,-.3,-.3,-.3,-.3,-.3,-.3};
        final double[] alternative={.6,.5,.3,.4,-.3,-.3,-.3,-.3,-.3,-.3};
        final Ticket ticket=new Ticket();
        int row;
        boolean step(int outcome){
            int t=row++;
            gate.begin(data,t);ticket.begin();
            gate.post(ticket,base,alternative,data.ordinals[t],t,false);
            boolean used=ticket.use;
            if(ticket.changed){
                assertEquals(7,ticket.prior);assertEquals(11,ticket.alternative);
                assertArrayEquals(alternative,ticket.offer,0.);
            }
            gate.remember(t,ticket,outcome,base);
            for(int h=0;h<MARKS.length;h++){
                if(t>=MARKS[h])gate.change(t-MARKS[h],h,-1);
                gate.change(t,h,1);
            }
            assertEquals(used,ticket.use);
            return used;
        }
    }
    @Test public void gainsMustSurviveTwoSeparateIntervalsAndWithdrawAfterReversal(){
        var a=new Rig();var b=new Rig();
        for(int t=0;t<500;t++){
            boolean first=a.step(3);
            assertEquals(first,b.step(3));
            if(t<MARKS[1])assertFalse(first);
        }
        assertTrue(a.audit.applied>0);assertEquals(a.audit.applied,a.audit.good);
        assertEquals(a.step(2),b.step(3));
        for(int t=501;t<999;t++)a.step(2);
        assertFalse(a.step(2));
        assertEquals(500,a.audit.plus);assertEquals(500,a.audit.minus);
        assertEquals(1000,a.audit.seen);assertEquals(1000,a.audit.proposed);
        assertEquals(a.audit.applied,Arrays.stream(a.audit.ages).sum());
        assertTrue(a.audit.bad<100);assertTrue(a.audit.bad>0);
    }
    @Test public void tiesAndSharedHitsCannotManufactureEvidenceForASwap(){
        var r=new Rig();
        for(int t=0;t<500;t++)assertFalse(r.step(t%2==0?1:7));
        assertEquals(500,r.audit.proposed);
        assertEquals(0,r.audit.plus+r.audit.minus+r.audit.applied);
        r.alternative[3]=r.alternative[2];
        assertFalse(r.step(2));assertFalse(r.ticket.changed);
        assertEquals(500,r.audit.seen);
    }
    @Test public void pastAdvantageAloneCannotOverrideARecentUninformativePeriod(){
        var r=new Rig();
        for(int t=0;t<550;t++)r.step(3);
        assertTrue(r.audit.applied>0);
        for(int t=550;t<920;t++)r.step(0);
        assertFalse(r.step(3));assertEquals(-1,r.audit.age);
        assertEquals(551,r.audit.plus);assertEquals(0,r.audit.minus);
    }
}
