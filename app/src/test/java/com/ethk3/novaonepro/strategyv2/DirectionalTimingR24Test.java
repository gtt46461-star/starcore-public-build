package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.DirectionalTimingR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24Test.run;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.DEEP;

@SuppressWarnings("unchecked")
public class DirectionalTimingR24Test {
    @Test public void anExpensiveAdditionCannotBorrowFromProfitableSuppression(){
        var p=new Pair();
        for(int j=0;j<64;j++){
            p.pay(true,false,0);p.pay(false,true,j%4==0?1:0);
            p.pay(true,true,1);
        }
        assertEquals(64,p.sides[0].n);
        assertTrue(p.sides[CLOSE].positive());assertFalse(p.sides[OPEN].positive());
        for(int j=0;j<64;j++)p.pay(false,true,1);
        assertTrue(p.sides[OPEN].positive());
        for(int j=0;j<8;j++)p.pay(false,true,0);
        assertFalse(p.sides[OPEN].positive());assertTrue(p.sides[CLOSE].positive());
        p.clear();assertFalse(p.sides[CLOSE].positive());
    }
    @Test public void postSelectionAndRunProtectionHaveIndependentVetoes(){
        var log=new DirectionalTimingR24.Log();var g=new DirectionalTimingR24(log);
        var h=new WindowTimingR24.Head(new WindowTimingR24.Account());
        h.other=h.preview=true;
        assertFalse(g.issue(true,false,h));
        assertEquals(1,log.decision[OPEN][MATCH]);
        g.settle(true,false,1);
        for(int j=0;j<24;j++)h.sides.pay(false,true,1);
        assertFalse(g.issue(false,false,h));
        assertEquals(1,log.decision[OPEN][ROUTER]);
        // The strongest offer still pays during suspension. In this
        // experiment the nominees do not act until they earn permission.
        g.settle(false,false,1);
        for(int j=1;j<8;j++){
            assertFalse(g.issue(false,false,h));g.settle(false,false,1);
        }
        assertTrue(g.issue(false,false,h));g.settle(false,true,0);
        // A miss can revoke the posterior first. Pay matched offers
        // while suspended until the posterior has recovered. Even then
        // the active loss run remains longer than the reference.
        for(int k=0;k<16&&!g.actual.sides[OPEN].positive();k++){
            assertFalse(g.issue(false,false,h));g.settle(false,false,1);
        }
        assertTrue(g.actual.sides[OPEN].positive());
        assertFalse(g.issue(false,false,h));assertEquals(1,log.decision[OPEN][RUN]);
        g.settle(false,false,1);
        assertFalse(g.issue(true,true,null));g.settle(true,true,1);
        assertTrue(g.issue(false,false,h));g.settle(false,true,1);
        g.clear();assertFalse(g.issue(false,false,h));assertEquals(0,g.losses);
    }
    @Test public void anUnchangedPrefixCannotSpendLaterEvidenceAndReaderRejectsInventedActions(){
        var d=MatrixContextR24Test.regime(1000,0,588);
        var a=new Audit();var y=run(DEEP,d,1000,Cut.FULL,a);var b=new Audit();
        var z=run(DEEP,d,1000,Cut.NO_DIRECTION_PROOF,b);
        assertArrayEquals(Arrays.copyOf(y,5770),run(DEEP,d,577,Cut.FULL,new Audit()),0.);
        assertEquals(a.hits,b.hits);
        assertEquals(a.shocks,b.shocks);assertEquals(a.changes,b.changes);
        var rank=new SetReliabilityR24(true);
        for(int at=0;at<z.length;at+=10)
            assertEquals(rank.seal(y,at),rank.seal(z,at));
        var r=(Map<String,Object>)JsonR27.parse(JsonR27.write(a.windows.record()));
        var note=new StringBuilder();TimingReceiptR24.show(note,r);
        assertTrue(note.toString().contains("连失保护"));
        var m=(Map<String,Object>)r.get("schedules");
        var array=(List<?>)m.get("direction");
        var open=(List<Object>)array.get(0);open.set(7,222222);
        assertThrows(IllegalStateException.class,()->TimingReceiptR24.show(note,r));
        m.remove("direction");
        assertThrows(IllegalStateException.class,()->TimingReceiptR24.show(note,r));
        TimingReceiptR24.show(note,r,false);
    }
}
