package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static org.junit.Assert.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardSignalR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

public final class BoardSignalR24Test {
    static int gene(){return BoardRoutingR24Test.GENE|BoardRoutingR24.MARK|MARK;}
    @Test public void allSubsetSizesAgainstExhaustiveConditionalDistribution(){
        var model=new Conditional();
        var rng=new Random(455);
        double[] z=new double[K];
        for(int step=0;step<3;step++){
            for(int j=0;j<K;j++)z[j]=step==0?0.:step==1?rng.nextGaussian():j%2==0?-8.:8.;
            for(int k=0;k<=K;k++){
                int hits=(1<<k)-1,n=0;
                double log=model.score(z,0,hits);
                double[] m=new double[K];
                double sum=0.,seen=0.;
                for(int b=0;b<1024;b++)if(Integer.bitCount(b)==k){
                    double v=0.;
                    for(int i=0;i<K;i++)v+=z[i]*((b>>>i)&1);
                    double w=StrictMath.exp(v);
                    if(b==hits)seen=w;
                    for(int i=0;i<K;i++)m[i]+=w*((b>>>i)&1);
                    sum+=w;n++;
                }
                assertEquals(StrictMath.log(n*seen/sum),log,2.e-12);
                for(int j=0;j<K;j++)assertEquals(m[j]/sum,model.marginal[j],2.e-12);
            }
        }
        assertThrows(IllegalArgumentException.class,()->model.score(z,0,1024));
    }
    @Test public void immutableHashesModelTagsAndNoSilentLegacyRepair(){
        var a=BoardRoutingR24Test.spec(gene());
        var b=BoardRoutingR24Test.spec(gene()^MARK);
        var plain=BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE);
        assertEquals(ABI,a.inputs().get("positionChoice"));
        assertEquals(1023L,a.inputs().get("positions"));
        assertNotEquals(b.policyHash(),a.policyHash());
        assertEquals(plain.ast.ints[2],BoardRoutingR24.original(gene()));
        assertEquals(a.policyHash(),PolicySpecR27.parse(a.fullJson()).policyHash());
        assertFalse(BoardPreferenceR24.validGene(gene()^Integer.lowestOneBit(MARK)));
        assertFalse(BoardPreferenceR24.validGene(gene()^BoardRoutingR24.MARK));
        assertTrue(BoardProgramR24.contract(a));
        assertTrue(member(BoardBlendR24.join(a.ast,BoardFieldR24Test.contract(BoardProgramR24.RELATION,0,1).ast,true)));
        assertFalse(member(b.ast));
    }
    /** The diagnostic fixture makes a shared role rotate through all sites.
     * No outcome enters before issue. Constant-size sets make it possible
     * to improve the selected row without lifting the board-wide mean. */
    static final class Moving {
        final Ticket ticket=new Ticket();
        final double[] v=new double[K*K],rank=new double[K];
        final int t,anchor,target;
        Moving(int at){
            t=at;anchor=(7*t+3)%10;target=(anchor+5)%10;
            ticket.issued=t;ticket.duel=new BoardPreferenceR24.Receipt();
            Arrays.fill(rank,.10);rank[anchor]=.15;
            for(int j=0;j<K;j++){
                ticket.duel.x[j]=j==target?.9:-.1;
                ticket.masks[j]=7;
                double m=.31+.01*(t%13);
                for(int k=0;k<K;k++)v[10*j+k]=k<3?m/3.:(1.-m)/7.;
            }
        }
        int issue(BoardSignalR24 l){
            l.predict(ticket,100000L+t,v,ticket.duel.x,rank);
            assertEquals(ticket.signal.chosen,best(rank));
            return best(rank);
        }
        int hits(boolean reverse){
            int winner=reverse?anchor:target;
            return (1<<winner)|(1<<((winner+1)%K))|(1<<((winner+2)%K));
        }
    }
    @Test public void sameDateSelectionLearnsMovingRoleThenWithdrawsOnReversal(){
        var l=new BoardSignalR24();int swaps=0,scope=0,revoked=0;
        for(int t=0;t<650;t++){
            var row=new Moving(t);
            int chosen=row.issue(l);
            assertEquals(t,l.settled);
            var s=row.ticket.signal;
            assertEquals(s.reference,s.submitted);
            if(!s.submitted||l.signals<24)assertEquals(row.anchor,chosen);
            if(chosen!=row.anchor){
                assertTrue(s.reference&&s.submitted);
                assertEquals(row.target,chosen);
                if(t<420){swaps++;scope|=1<<chosen;}
            }
            if(t>=500&&s.submitted&&chosen==row.anchor)revoked++;
            l.settle(row.ticket,row.hits(t>=420),t+1);
        }
        assertTrue("moving="+swaps,swaps>42);assertEquals(1023,scope);
        assertTrue("veto="+revoked,revoked>25);
        assertTrue(l.signals<l.settled);
        System.out.println("PROBE R24_SIGNAL_SYNTHETIC earlySwitches="+swaps+" laterVeto="+revoked+" trials="+l.signals);
    }
    @Test public void lateRejectedAndUninformativeResultsCannotTrainTheWrongTicket(){
        var l=new BoardSignalR24();
        for(int t=0;t<105;t++){
            var row=new Moving(t);
            row.issue(l);
            assertThrows(IllegalStateException.class,()->l.settle(row.ticket,7,row.t));
            l.settle(row.ticket,(t&1)==0?0:1023,t+1);
            assertThrows(IllegalStateException.class,()->l.settle(row.ticket,7,row.t+2));
        }
        var earlier=new Moving(115);var later=new Moving(116);
        earlier.issue(l);later.issue(l);
        assertTrue(earlier.ticket.signal.reference&&later.ticket.signal.reference);
        l.settle(later.ticket,1023,117);
        for(var h:l.scales)assertArrayEquals(new double[6],h.w,0.);
        l.settle(earlier.ticket,earlier.hits(false),126);
        assertTrue(l.scales[0].w[0]>0);
        assertTrue(l.scales[0].w[0]<l.scales[3].w[0]);
        assertEquals(0,l.switches);
    }
    @Test public void replayCalendarMatchesIssuedTicketsAndOriginLabelCannotLeak(){
        var p=BoardRoutingR24Test.spec(gene());
        var d=BoardFieldR24Test.moving(885,406,4,6,2);
        try(var cache=new FeatureCacheR27(d)){
            var ref=ReplayEvaluatorR27.run(p,cache,d.draws,1.,0,d.size());
            var stream=new Stream(p.ast,d);
            int checks=0,acts=0;
            for(int t=0;t<d.size();t++){
                var q=stream.advance(d.draws,t,t+1<d.size());
                if(q==null||stream.chosen<0)continue;
                assertEquals(ref.at(t),1+stream.chosen);
                assertFalse(ref.skipped[t]);
                assertEquals("ordinal "+d.ordinals[t],ref.act[t],q.signal.submitted);
                if(ref.act[t])acts++;
                assertTrue(BoardReferenceR24.capture(q).valid(stream.chosen+1));
                checks++;
            }
            assertTrue(checks>700);assertTrue(acts>60);
            double[] x=new double[d.size()*10],y=x.clone();
            int cut=629;
            var alt=d.draws.clone();alt[cut-1]=d.draws[cut-1].clone();
            int[] row=alt[cut-1];int tmp=row[3];row[3]=row[9];row[9]=tmp;
            var dirty=d.withDraws(alt);
            var f=new Stream(p.ast,d).run(d.draws,cut,x,false);
            var g=new Stream(p.ast,dirty).run(dirty.draws,cut,y,false);
            assertArrayEquals(x,y,0.);assertArrayEquals(f.position,g.position);
            assertArrayEquals(f.last.merit,g.last.merit,0.);
            assertEquals(f.last.reference.prior,g.last.reference.prior);
        }
    }
    static BoardActionPairR24.Window period(int old,int added){
        var s=new BoardActionPairR24.Window();
        for(int i=0;i<100;i++)s.add(true,true,i>=old&&i<old+added,i<old?1:0,i<old+added?1:0);
        return s;
    }
    @Test public void exactAbsoluteAndRelativeActionGatesBothApply(){
        var a=period(30,5);
        assertTrue(BoardActionPairR24.retain(a,period(32,5),true));
        assertFalse(BoardActionPairR24.retain(a,period(29,5),true));
        assertTrue(BoardActionPairR24.retain(a,period(33,5),false));
        assertFalse(BoardActionPairR24.retain(a,period(33,5),true));
    }
}
