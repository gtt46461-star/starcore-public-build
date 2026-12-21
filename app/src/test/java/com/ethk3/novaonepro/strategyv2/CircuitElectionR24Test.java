package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.CircuitPolicyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.CircuitElectionR24.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeNetworkR24.Receipt;

public final class CircuitElectionR24Test {
    static Receipt ticket(int start){
        var r=new Receipt();Arrays.fill(r.p,.4/7.);
        for(int i=start;i<start+3;i++){r.mask|=1<<i;r.p[i]=.2;}
        return r;
    }
    @Test public void evidenceFollowsTheNetworkAndLocalDeteriorationIsAVeto(){
        var e=new CircuitElectionR24();
        var a=ticket(0);var b=ticket(0);var c=ticket(4);
        assertEquals(BASE,e.select(false,false,false));
        for(int j=0;j<9;j++)e.settle(a,b,c,4,BASE,false,true);
        assertEquals(BASE,e.select(false,false,false));
        for(int j=0;j<74;j++)e.settle(a,b,c,5,BASE,false,true);
        assertEquals(NETWORK,e.select(false,false,false));
        for(int j=0;j<12;j++)e.settle(a,b,c,0,NETWORK,true,true);
        // Pool enough fresh on-time evidence to restore the global grade.
        for(int j=0;j<25;j++)e.settle(a,b,c,4,NETWORK,false,true);
        assertEquals(NETWORK,e.select(true,true,false));
        assertEquals(BASE,e.select(true,false,false));assertTrue(e.vetoed>0);
        assertEquals(NETWORK,e.select(false,false,false));
        int settled=e.scored[NETWORK],votes=e.common.evidence[0][0].n;
        e.retireNetwork();assertEquals(BASE,e.owner);
        for(int j=0;j<40;j++)e.settle(a,b,c,5,NETWORK,false,false);
        assertEquals(settled+40,e.scored[NETWORK]);
        assertEquals(votes+40,e.common.evidence[0][0].n);
        for(var w:Arrays.asList(e.common,e.instant,e.delayed))
            for(var r:w.evidence[1])assertEquals(0,r.n);
        assertEquals(BASE,e.select(false,true,false));
    }
    @Test public void shorterScaleRecoversALaterAdvantageButAbstentionAndIdenticalSetsCannotVote(){
        var e=new CircuitElectionR24();var a=ticket(0);var b=ticket(4);var c=ticket(4);c.mask=0;
        for(int j=0;j<160;j++)e.settle(a,b,c,0,BASE,false,true);
        for(int j=0;j<26;j++)e.settle(a,b,c,4,BASE,false,true);
        assertEquals(BASE,e.select(false,false,true));assertEquals(LINEAR,e.select(false,false,false));
        assertEquals(0,e.common.evidence[1][0].n);
        e.clear();c.mask=b.mask;
        for(int j=0;j<100;j++)e.settle(b,b,c,j%10,BASE,false,true);
        assertEquals(BASE,e.select(false,false,false));assertEquals(0,e.common.evidence[0][0].win);
    }
    @Test public void roleSpecificLossAndIndependentTrainingSuffixAreReplayed(){
        int n=1140,stop=888;
        var d=planted(n,n,646,n,-1,17,0);var other=planted(n,n,646,stop,-1,17,0);
        var a=CircuitDiscoveryR24Test.find(d,stop,0);var b=CircuitDiscoveryR24Test.find(other,stop,0);
        double last=Double.NaN;
        for(String law:Arrays.asList(SWAP,CYCLE)){
            var x=new CircuitResolverR24(a,law);var y=new CircuitResolverR24(b,law);
            var winner=x.run();assertNotNull(winner);assertNotNull(y.run());
            assertEquals(JsonR27.write(x.receipt()),JsonR27.write(y.receipt()));
            assertThrows(IllegalArgumentException.class,x::run);
            assertEquals(sample(),winner.fit.program);
            assertTrue(winner.conservative>0.&&winner.whole>winner.conservative);
            assertNotEquals(last,winner.scale,0.);last=winner.scale;
            var unobserved=new CircuitResolverR24.Result(winner.fit);
            assertFalse(unobserved.finish(300));
            unobserved.seen=200;unobserved.scale=unobserved.curvature=1.;
            unobserved.hold(1.,0);unobserved.hold(1.,2);assertFalse(unobserved.finish(300));
            unobserved.hold(-.5,1);assertTrue(unobserved.finish(300));assertTrue(unobserved.conservative<0.);
        }
    }
    @Test public void deliberateCrossTermsMustEarnDeploymentAndRemainCausalOnDelayedOutcomes(){
        int n=1053;
        var d=planted(n,579,7227,n,-1,23,0);
        for(String op:Arrays.asList(SWAP,CYCLE)){
            var audit=new CircuitPolicyR24.Audit();
            var p=run(d,op,sample(),n,CircuitPolicyR24.Cut.FULL,audit);
            var ref=run(d,op,sample(),n,CircuitPolicyR24.Cut.NO_MATRIX,null);
            var start=assess(d,p,100,579);var base=assess(d,ref,100,579);
            var e=audit.election;
            System.out.println("PROBE_ELECTION SYNTHETIC "+op+" chosen="+Arrays.toString(e.chosen)
                    +" won="+Arrays.toString(e.wins)+" lost="+Arrays.toString(e.losses)
                    +" before="+Arrays.toString(start)+" base="+Arrays.toString(base));
            assertTrue(start[2]>base[1]&&e.entries>0&&e.chosen[BASE]>0&&e.chosen[NETWORK]+e.chosen[LINEAR]>100);
            assertTrue(e.wins[NETWORK]+e.wins[LINEAR]>e.losses[NETWORK]+e.losses[LINEAR]);
            assertTrue(e.exits>0&&audit.late>0);
            assertEquals(audit.available,e.chosen[BASE]+e.chosen[LINEAR]+e.chosen[NETWORK]);
            assertArrayEquals(Arrays.copyOf(p,580*K),Arrays.copyOf(
                    run(planted(n,579,7227,579,-1,23,0),op,sample(),580,CircuitPolicyR24.Cut.FULL,null),580*K),0.);
        }
    }
}
