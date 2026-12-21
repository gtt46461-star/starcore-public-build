package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.Scale;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.Cut;
import static com.ethk3.novaonepro.strategyv2.SetExchangeR24.*;

/** Test laws are deliberately constructed; none are performance claims. */
public final class ExchangeContextR24Test {
    static Scale[] pair(){
        var s=new Scale[MARKS.length];
        for(int i=0;i<2;i++){
            s[i]=new Scale(MARKS[i],9);s[i].issue.ready=true;
        }
        return s;
    }
    static void move(Scale[] a,boolean toward){
        for(int j=0;j<2;j++){
            var p=a[j].issue.p;
            Arrays.fill(p,.075);
            p[2]=p[3]=.05;p[((j==0)==toward)?3:2]=.35;
        }
    }
    static boolean ask(SetExchangeR24 m,Scale[] s){
        return m.propose(7,11,false,FragmentFitR24Test.target(2),FragmentFitR24Test.target(3),s);
    }
    @Test public void opposedShortAndLongHorizonsWithIdenticalAveragesSeparateBeforeTheOutcome(){
        var a=pair();var v=new SetExchangeR24(new Log());
        var pooled=new SetExchangeR24(new Log(),Cut.NO_EXCHANGE_CONTEXT);
        int changed=0,won=0,lost=0;
        var rng=new Random(9509);
        // Same incumbent, alternative, coverage, concentration, marginal
        // result and scale average. Only the direction between windows differs.
        for(int j=0;j<800;j+=2){
            boolean plus=rng.nextBoolean();
            for(boolean choose:new boolean[]{plus,!plus}){
                move(a,choose);
                assertEquals(.4,a[0].issue.p[2]+a[1].issue.p[2],1.e-14);
                boolean accepted=ask(v,a);
                assertFalse(ask(pooled,a));
                if(j<8)assertFalse(accepted);
                if(j>=600)assertEquals(choose,accepted);
                if(accepted){changed++;if(choose)won++;else lost++;}
                move(a,!choose); // changing a later input cannot rewrite the sealed coordinates
                v.settle(choose?3:2);pooled.settle(choose?3:2);
                v.settle(choose?2:3);
            }
        }
        assertEquals(800,v.audit.trained);assertEquals(0,pooled.audit.trained);
        assertEquals(400,v.audit.groups[0].better);assertEquals(400,v.audit.groups[0].worse);
        assertTrue(v.audit.groups[FAVOUR].backed>0&&v.audit.gain>0.);
        assertTrue(won>lost);assertEquals(changed,won+lost);
        var text=new StringBuilder();
        describe(text,v.audit.record(),800,changed,won,lost,true);
        assertTrue(text.toString().contains("分窗口换号学习"));
    }
    @Test public void delayedMissingSharedAndSingleWindowCannotCreateEvidence(){
        var a=pair();var v=new SetExchangeR24(new Log());
        for(int i=0;i<64;i++){
            move(a,true);
            assertFalse(ask(v,a));v.discard();v.settle(3);
            assertFalse(ask(v,a));v.settle(i%2);
        }
        assertEquals(64,v.audit.exposures);assertEquals(0,v.audit.trained);
        a[1].issue.ready=false;
        for(int i=0;i<128;i++){ask(v,a);v.settle(i%2==0?3:2);}
        assertEquals(64,v.audit.exposures);assertEquals(0,v.audit.trained);
        assertEquals(0,v.audit.groups[FAVOUR].paid+v.audit.groups[AGAINST].paid);
        v.clear();a[1].issue.ready=true;assertFalse(ask(v,a));v.settle(3);
        assertEquals(1,v.audit.trained);assertFalse(ask(v,a));
    }
    @Test public void recoveringAnEditAfterAReversalMustSpendFreshEvidenceTwice(){
        var v=new SetExchangeR24(new Log());
        var hold=new SetExchangeR24(new Log(),Cut.NO_RECENT_DEFENSE);
        int won=0,lost=0,count=0;
        for(int cycle=0;cycle<2;cycle++){
            int n=cycle==0?768:300;
            for(int j=0;j<n;j++){
                boolean more=v.propose(7,11,true);
                if(j==0)assertFalse(more);
                if(j>100)assertTrue(more);
                if(more)won++;
                hold.propose(7,11,true);hold.settle(3);
                v.settle(3);count++;
            }
            int old=lost;
            for(int i=0;i<48;i++){
                if(v.propose(7,11,true))lost++;
                assertTrue(hold.propose(7,11,true));
                v.settle(2);hold.settle(2);count++;
            }
            assertTrue(lost>old&&lost-old<32);
            assertFalse(v.propose(7,11,true));v.discard();
            // Shared results and expired proposals cannot shorten the suspension.
            for(int j=0;j<32;j++){
                assertFalse(v.propose(7,11,true));v.settle(0);count++;
                assertFalse(v.propose(7,11,true));v.discard();v.settle(3);
            }
        }
        assertTrue(v.audit.stopped>=2&&v.audit.restored>0&&v.audit.paused>0);
        assertEquals(0,hold.audit.stopped);
        describe(new StringBuilder(),v.audit.record(),count,won+lost,won,lost,true);
    }
    @Test public void currentReceiptRejectsMissingContextOrFabricatedRecovery(){
        var m=new Log().record();
        m.put("local",Arrays.asList(0,0,0,0,1,0.));
        assertThrows(IllegalStateException.class,()->describe(new StringBuilder(),m,0,0,0,0,true));
        m.remove("local");
        m.put("groups",((List<?>)m.get("groups")).subList(0,LEGACY));
        describe(new StringBuilder(),m,0,0,0,0,false);
        assertThrows(IllegalStateException.class,()->describe(new StringBuilder(),m,0,0,0,0,true));
    }
}
