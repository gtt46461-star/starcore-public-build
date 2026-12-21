package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.*;
import static com.ethk3.novaonepro.strategyv2.SetReliabilityR24.MASK;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.row;

public final class SetExchangeR24Test {
    @Test public void sharedResultsCannotPromoteAnyChangeAndAnUnpaidClaimExpires(){
        var log=new SetExchangeR24.Log();
        var v=new SetExchangeR24(log);
        int[] swap={11,25,56};
        for(int j=0;j<150;j++){
            int m=swap[j%3];
            assertFalse(v.propose(7,m,j%2==0));
            v.settle(j%3!=2&&j%2==0?0:9);
            v.settle(3);
            v.propose(7,m,false);
            v.discard();v.settle(3);
        }
        assertEquals(150,log.groups[0].paid);
        assertEquals(0,log.groups[0].better+log.groups[0].worse);
        assertEquals(0,log.skippedWins+log.saved);
        for(var t:v.test)assertEquals(Double.NEGATIVE_INFINITY,t.up,0.);
        var text=new StringBuilder();
        SetExchangeR24.describe(text,log.record(),150,0,0,0);
        assertTrue(text.toString().contains("拟换 3 个号码"));
        assertThrows(IllegalArgumentException.class,()->v.propose(7,7,true));
        assertThrows(IllegalArgumentException.class,()->v.propose(7,3,true));
    }
    @Test public void swapsEarnSupportAndLoseItOnNewResultsWithoutDoubleBooking(){
        var log=new SetExchangeR24.Log();
        var v=new SetExchangeR24(log);
        int plus=0,minus=0;
        for(int j=0;j<100;j++){
            boolean adopt=v.propose(7,11,true);
            if(j==0||j==99)assertFalse(adopt);
            if(j==39)assertTrue(adopt);
            if(adopt){if(j<40)plus++;else minus++;}
            v.settle(j<40?3:2);v.settle(3);
        }
        assertTrue(plus>0&&minus>0&&log.saved>0&&log.skippedWins>0);
        assertEquals(40,plus+log.skippedWins);
        assertEquals(60,minus+log.saved);
        var page=row(JsonR27.parse(JsonR27.write(log.record())));
        int n=plus+minus,p=plus,m=minus;
        SetExchangeR24.describe(new StringBuilder(),page,100,n,p,m);
        page.put("missed",100);
        assertThrows(RuntimeException.class,()->SetExchangeR24.describe(new StringBuilder(),page,100,n,p,m));
        v.clear();
        for(int j=0;j<16;j++){v.propose(7,11,true);v.settle(3);}
        assertTrue(v.propose(7,11,true));v.clear();v.settle(2);
        assertFalse(v.propose(7,11,true));
        assertEquals(116,log.groups[0].paid);
    }
    @Test public void differentConditionsCanDisagreeWithThePooledResult(){
        var v=new SetExchangeR24(new SetExchangeR24.Log());
        for(int i=0;i<100;i++){v.propose(7,11,(i&1)==0);v.settle((i&1)==0?3:2);}
        assertTrue(v.propose(7,11,true));assertEquals(5,v.backer);
        assertFalse(v.propose(7,11,false));
        assertFalse(v.propose(7,25,true));
        assertTrue(v.propose(7,11,true));
    }
    @Test public void realMatrixMixKeepsThenReplacesTheThirdDigitAfterAProof(){
        Scale[] s=new Scale[MARKS.length];
        for(int j=0;j<2;j++)s[j]=new Scale(MARKS[j],0);
        MatrixContextR24 c=new MatrixContextR24(s,0);
        var log=new MatrixProductsR24.Log();
        var v=new MatrixProductsR24(c,MatrixPolicyR24.Cut.FULL,log);
        var seal=new SetReliabilityR24(true);
        s[0].issue.ready=true;
        s[0].issue.x[3*D]=1.;c.earlier[0].issue.x[3*D]=1.;
        var b=v.bands[0];
        // Fix a single-column positive association before the first
        // issue. Only future paired answers are allowed to admit it.
        b.order.beta[0]=1.;b.order.evidence.odds=5.;
        for(int i=0;i<48;i++){
            double[] p={.19,.18,.13,.12,.08,.07,.07,.06,.05,.05};
            v.issue(s,c,100,p);
            int top=seal.seal(p,0);
            if(i==0)assertEquals(7,top&MASK);
            if(i==47)assertEquals(11,top&MASK);
            assertEquals(v.selected,top&MASK);
            v.calibrate(top,.5);v.settle(i,3);
        }
        assertTrue(log.actual.won>0&&log.exchange.skippedWins>0);
        assertEquals(48,log.actual.won+log.exchange.skippedWins);
        assertEquals(log.actual.won,log.actual.changed);
        log.check(48,48);
        SetExchangeR24.describe(new StringBuilder(),log.exchange.record(),48,log.actual.changed,log.actual.won,0);
    }
}
