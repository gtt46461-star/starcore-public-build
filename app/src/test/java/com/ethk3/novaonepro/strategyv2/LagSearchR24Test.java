package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;
import static com.ethk3.novaonepro.strategyv2.LagPolicyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.LagSearchR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;

public final class LagSearchR24Test {
    @Test public void transferFitCannotBeChosenByThirdBlockOrSelect(){
        var d=pairStream(2600,5,2600,-1,8723);
        int n=1350;
        var a=new LagPairsR24(d,0,n);
        var b=new LagPairsR24(changed(d,n-4,-1,0),0,n);
        assertEquals(digest(a.report()),digest(b.report()));
        assertTrue(a.delayed>1000&&a.delayed==a.count);
        var x=new LagSearchR24(a,SYMMETRIC,0,Collections.emptySet());
        var y=new LagSearchR24(b,SYMMETRIC,0,Collections.emptySet());
        var z=new LagSearchR24(new LagPairsR24(changed(d,a.cut[2],-1,0),0,n),SYMMETRIC,0,Collections.emptySet());
        for(var trial:new LagSearchR24[]{x,y,z})trial.search(0,0);
        assertEquals(digest(x.report()),digest(y.report()));assertNotNull(x.choice);
        assertEquals(x.choice.program,z.choice.program);assertEquals(x.choice.position,z.choice.position);
        assertEquals(x.choice.merit,z.choice.merit,0.);
        assertTrue(x.checked.size()>=60&&x.checked.size()<=CAP&&x.positions>=x.supported);
        System.out.println("PROBE SEARCH "+x.checked.size()+" "+x.supported+" "+JsonR27.write(x.choice.view()));
    }
    @Test public void rejectDegenerateAndLateWordsWithoutInventingObservations(){
        int n=1440;
        var d=pairStream(2100,7,2200,601,72634);
        var b=new LagPairsR24(d,0,n);
        var c=b.evaluate(W,false);
        assertEquals(1,b.breaks);assertTrue(b.unresolved>0&&b.count>950);
        for(int i=0;i<b.count;i++){
            int t=b.prior[i],g=b.horizon[i];
            assertEquals(7,g);assertEquals(t-g,b.anchor[i]);
            assertTrue(b.far[i]-g>=b.early[i]&&b.near[i]<=b.anchor[i]&&b.far[i]<b.near[i]);
            assertTrue(RankRepairR24.known(d,t,b.cut[b.fold(t)+1]));
        }
        for(int j=0;j<3;j++){
            assertTrue(c.rows(j)>200&&c.rows(j)<=b.support[j]);
            assertEquals(0,b.evaluate(edge(0,31),true).rows(j));
        }
        var m=new LagContrastR24.Normal[3];Arrays.setAll(m,i->new LagContrastR24.Normal());
        for(var k:m)for(int i=0;i<50;i++)k.add(new int[]{i,0,i,i*2,-i,i&1});
        assertFalse(new LagContrastR24.Fit().solve(m));
        // A missing third block is not a veto during proposal ranking.
        for(int j=0;j<2;j++){
            m[j]=new LagContrastR24.Normal();
            for(int i=0;i<100;i++)m[j].add(new int[]{i,0,0,i%2,i%3,i%2});
        }
        var fit=new LagContrastR24.Fit();
        assertTrue(fit.solve(m));assertTrue(fit.transport>.9);assertEquals(0.,fit.confirmation,0.);
    }
    @Test public void actualIssueClockVersusACompactedOrPrematurelyVisibleAnchor(){
        var d=pairStream(1350,3,1350,-1,6449);
        int n=860,j=168;
        var a=new LagPairsR24(d,0,n);
        var b=new LagPairsR24(changed(d,n,j,75),0,n);
        var query=a.new Cursor(W);var late=b.new Cursor(W);
        assertTrue(b.visible.disclosed[j]);
        long at=d.causal.before(j+4);
        assertTrue(query.ok(j+1,j+4,0,at));
        assertFalse(late.ok(j+1,j+4,0,at));
        assertTrue(late.ok(j+1,j+79,0,d.causal.before(j+79)));
        var x=a.evaluate(W,true);var y=b.evaluate(W,true);
        assertTrue(x.rows(0)>y.rows(0));
    }
    @Test public void parentsAreExecutableWordsAndPriorAttemptsStayInTheSearchCharge(){
        var d=pairStream(1530,1,1530,-1,692);
        var p=new LagPairsR24(d,0,894);
        long r=compose(edge(0,7),edge(5,8),edge(2,9),edge(1,3),edge(0,1));
        assertEquals(r,inverse(inverse(r)));assertEquals(0,join(r,edge(1,0)));
        assertFalse(valid(replace(r,0,edge(0,5))));
        assertEquals(4,size(remove(r,3)));
        var s=new LagSearchR24(p,ALTERNATING,4,Collections.singleton((long)edge(0,1)));
        s.search(r,edge(6,0));
        assertTrue(s.checked.size()<=CAP&&s.checked.size()>80);
        assertEquals(1,s.seen);
        for(long v:s.checked)assertTrue(valid(v));
        if(s.choice!=null)assertTrue(s.choice.program!=edge(0,1));
        assertTrue(s.checked.contains(join(r,edge(6,0))));
    }
}
