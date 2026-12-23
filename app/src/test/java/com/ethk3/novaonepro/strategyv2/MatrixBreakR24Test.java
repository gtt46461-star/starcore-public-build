package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.TripleSwitchR24.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24.*;

public final class MatrixBreakR24Test {
    private static final byte[] ID={0,1,2,3,4,5,6,7,8,9};
    @Test public void pairLogPreservesRoundingAcrossSparseAndDenseChannels(){
        for(int a=1;a<=259;a+=2)for(int b=1;b<=259;b+=2)
            assertEquals(Double.doubleToRawLongBits(StrictMath.log((2.*a)/(a+b))),
                    Double.doubleToRawLongBits(MatrixBreakR24.logRatio(a,b)));
        for(int a:new int[]{1,127,129,20001,16385*16385})
            for(int b:new int[]{3,125,127,129,197*153,16383*16383})
                assertEquals(StrictMath.log((2.*a)/(a+b)),MatrixBreakR24.logRatio(a,b),0.);
    }
    static int[] permutation(int a,int b){
        int[] r=new int[K];
        for(int i=0;i<K;i++)r[i]=1+(a*i+b)%K;
        return r;
    }
    @Test public void unchangedMarginalsButReversedThirdProductHasAChange(){
        var m=new MatrixBreakR24(1024,0,255,true);
        var stable=new MatrixBreakR24(1024,0,255,true);
        var lower=new MatrixBreakR24(1024,0,127,true);
        int first=-1,law=-1;
        for(int t=0;t<1024;t++){
            int cell=t&7,parity=Integer.bitCount(cell)&1;
            int[] x=permutation(1,parity),y=permutation(1,parity^(t>=512?1:0));
            assertNull(stable.offer(t,cell,x,ID,0));
            assertNull(lower.offer(t,cell,y,ID,0));
            var picked=m.offer(t,cell,y,ID,0);
            if(picked!=null&&first<0){
                first=t;law=m.channel;assertTrue(m.gain>0.);
                assertTrue(picked.now.n==m.span&&picked.old.n==m.span);
            }
        }
        assertTrue(first>=512&&first<576);
        assertEquals(MatrixBreakR24.PRODUCTS+6,law);
    }
    @Test public void edgeChangeSurvivesUniformCoordinateMarginals(){
        var test=new MatrixBreakR24(1024,3,1,true);
        var omit=new MatrixBreakR24(1024,3,1,false);
        int found=-1;
        for(int t=0;t<1024;t++){
            int[] v=permutation(t>=512?3:1,t%10);
            assertNull(omit.offer(t,0,v,ID,0));
            if(test.offer(t,0,v,ID,0)!=null&&found<0){
                assertTrue(test.channel>=K&&test.channel<MatrixBreakR24.PRODUCTS);
                found=t;
            }
        }
        assertTrue(found>=512&&found<640);
    }
    @Test public void noCompressionOfGapsAndNoUseOfUnavailableFutureRows(){
        var m=new MatrixBreakR24(1024,3,255,true);
        for(int t=0;t<300;t++)assertNull(m.offer(t,0,permutation(1,2),ID,0));
        // The last sample on the old side is more than a full block away.
        for(int t=2048;t<2350;t++)assertNull(m.offer(t,0,permutation(1,7),ID,0));
        m.clear();
        assertNull(m.offer(1,4,permutation(1,9),ID,0));
        assertThrows(IllegalArgumentException.class,()->m.offer(1,4,permutation(1,9),ID,0));
        var a=new Audit();var d=TriplePolicyR24Test.changes(360,250,112,-1,127);
        TriplePolicyR24Test.run(d,SLOT,251,Cut.FULL,a);
        assertTrue(a.backfilled>200);assertEquals(0,a.regimes+a.timely+a.lawUpdates);
    }
    @Test public void stationaryThreeWayMappingDoesNotManufactureChanges(){
        int n=2400;
        var d=TriplePolicyR24Test.changes(n,0,n,-1,74293);
        var audit=new Audit();
        TriplePolicyR24Test.run(d,SLOT,n,Cut.FULL,audit);
        assertEquals(0,audit.regimes);
        assertEquals(0,audit.lawUpdates+audit.lawSwitches);
    }
    @Test public void transferReusesStructureButExcludesOldForecastCounts(){
        var c=new ResponsePartitionR24.Compiler();
        int[] past=law(105,35),next=new int[80];
        // Same partition, opposite output sets, only two distinct labels.
        for(int j=0;j<8;j++)next[10*j+((105>>j)&1)]=1;
        var x=c.propose(past,next,255,true);
        assertTrue(c.inherited);assertEquals(2,x.size);
        assertEquals(8,Arrays.stream(x.n).sum());
        for(int k=0;k<8;k++){
            double[] p=new double[10];x.issue(k,p,0);
            assertTrue(p[(105>>k)&1]>.45);
            assertEquals(p[2],p[6],0.);
        }
        c.propose(past,next,255,false);assertFalse(c.inherited);
        c.propose(past,next,127,true);assertFalse(c.inherited);
    }
    @Test public void disappearingAdvantageRequiresSuccessBeforeFailure(){
        var state=new ResponseShockR24();var p=new double[10];
        Arrays.fill(p,.01);p[0]=p[1]=p[2]=.31;
        for(int i=0;i<90;i++)assertFalse(state.pay(i,0,8,7,p,0,1.,0));
        state.clear();
        for(int i=0;i<40;i++)assertFalse(state.pay(i,i%8,i%3,7,p,0,1.,0));
        assertFalse(state.pay(40,0,9,7,p,0,1.,0));
        boolean changed=false;
        for(int i=41;i<50&&!changed;i++)changed=state.pay(i,i%8,9,7,p,0,1.,0);
        assertTrue(changed);assertTrue(state.gain>0.);
        assertEquals(40,Arrays.stream(state.prefix).sum());
        assertEquals(state.volume,Arrays.stream(state.suffix).sum());
        state.clear();
        assertEquals(0,Arrays.stream(state.all).sum());
        assertFalse(state.pay(100,0,8,7,p,0,1.,0));
    }
    static int[] law(int bits,int strength){
        int[] response=new int[8*K];
        for(int cell=0;cell<8;cell++)for(int x=0;x<3;x++)
            response[K*cell+x+6*((bits>>cell)&1)]=strength;
        return response;
    }
    @Test public void partitionsAreLearnedFromResponsesAndObeyFeatureRemoval(){
        var compiler=new ResponsePartitionR24.Compiler();
        var child=new ResponsePartitionR24();
        for(int within:new int[]{0,1,15,42,57,90,105,120}){
            compiler.compile(law(within,40),255,child);
            assertEquals(within==0?1:2,child.size);
            for(int i=0;i<8;i++)for(int j=0;j<8;j++)
                assertEquals(((within>>i)&1)==((within>>j)&1),child.route[i]==child.route[j]);
            if(within!=0)assertTrue(child.extra>0.);
        }
        compiler.compile(law(105,40),127,child);assertEquals(1,child.size);
        compiler.compile(law(105,40),129,child);assertEquals(2,child.size);
        compiler.compile(law(105,40),1,child);assertEquals(1,child.size);
        for(int x:child.route)assertEquals(0,x);
    }
    @Test public void newPartitionMustBeatIncumbentProspectivelyAndCannotInheritOldTickets(){
        var signal=new MatrixBreakR24(1000,0,255,true);
        var c=new ResponsePartitionR24.Compiler();
        var w=new MatrixBreakR24.Window(8);
        w.now.n=240;System.arraycopy(law(105,10),0,w.now.response,0,80);
        signal.channel=MatrixBreakR24.PRODUCTS+6;signal.gain=12.;signal.span=256;
        var b=new TripleSwitchR24(Cut.FULL,1000);var a=new Audit();
        var p=new double[WIDTH_P];var keys=new int[HEADS];
        b.induce(signal,w,c,a);
        assertEquals(BASE,b.selected);assertEquals(0,a.support);
        // The incumbent always puts 0,1,2 first. The program places
        // 6,7,8 first in state zero. Only post-birth exclusive wins count.
        int paid=0;
        while(b.selected==BASE&&paid<40){
            b.forecast(0,p,0);
            for(int j=0;j<LEARNED;j++)for(int k=0;k<K;k++)
                p[j*K+k]=k<3?.17:.07;
            double factor=b.seal(p,0,keys,0);
            b.settle(0,p,0,6+paid%3,b.epoch,b.version,b.selected,a,keys,0,factor);
            paid++;
        }
        assertEquals(LEARNED,b.selected);assertEquals(1,a.lawSwitches);
        assertTrue(paid>1);assertEquals(paid,a.positive);assertEquals(paid,a.support);
        b.induce(signal,w,c,a);
        int oldLane=b.generated[0].version;
        b.forecast(0,p,0);
        double factor=b.seal(p,0,keys,0);
        b.induce(signal,w,c,a);
        assertEquals(oldLane,b.generated[0].version);
        int before=Arrays.stream(b.generated[1].n).sum();
        int u=a.lawUpdates;
        b.settle(0,p,0,0,b.epoch,b.version,b.selected,a,keys,0,factor);
        assertEquals(before,Arrays.stream(b.generated[1].n).sum());
        assertEquals(u+1,a.lawUpdates);assertEquals(LEARNED,b.selected);
        assertEquals(1,a.switches);
    }
    @Test public void commonHitsCommonLossesAndAmbiguityNeverVote(){
        var duel=new RankDuelR24(7);
        for(int y:new int[]{0,1,4,5,6,7,8,9})duel.pay(7,11,y,true);
        assertEquals(0,duel.size);
        duel.pay(7,0,1,true);duel.pay(0,7,1,true);
        assertEquals(0,duel.size);
        duel.pay(7,11,2,true);duel.pay(7,11,3,true);
        assertEquals(2,duel.size);assertTrue(duel.score(true)<0.);
        var h=new SetReliabilityR24(false);
        assertEquals(0,h.seal(new double[]{.3,.2,.1,.1,.05,.05,.05,.05,.05,.05},0));
    }
    @Test public void miscalibratedModelsLoseConfidenceWhileRankSetsStayIntact(){
        var good=new SetReliabilityR24(false);var bad=new SetReliabilityR24(false);
        double[] p={.21,.21,.21,.07,.07,.07,.04,.04,.04,.04};
        int k=0,u=0;
        for(int j=0;j<200;j++){
            k=good.seal(p,0);u=bad.seal(p,0);
            assertEquals(k,u);assertEquals(7,k&1023);
            good.learn(k,p,0,j%3);bad.learn(u,p,0,3+j%7);
        }
        assertTrue(good.shrink(k)>.8&&bad.shrink(u)<.2);
        bad.clear();
        assertEquals(.5,bad.shrink(bad.seal(p,0)),1.e-10);
    }
    @Test public void excludingASensorAlsoRemovesItsTurn(){
        var d=TriplePolicyR24Test.changes(80,0,100,-1,98);
        var q=new TripleRuleR24(TriplePolicyR24Test.code());
        var path=new LagWordR24(LagWordR24.edge(0,1)).new Coordinates(d,d.size());
        var f=new Frame();var g=new Frame();
        for(int t=0;t<d.size();t++){
            path.release(t);if(!q.ready(path,t))continue;
            f.read(q,path,t,true);g.read(q,path,t,true,1);
            assertEquals(f.cell&~2,g.cell);
            assertFalse(Arrays.equals(f.slot,g.slot));
            for(int k=0;k<K;k++)assertEquals(k,g.digit[g.slot[k]]);
        }
    }
}
