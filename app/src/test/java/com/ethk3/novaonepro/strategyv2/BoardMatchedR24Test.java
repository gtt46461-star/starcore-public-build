package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardMatchedR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

public final class BoardMatchedR24Test {
    static PolicySpecR27 matched(PolicySpecR27 p){
        return BoardProgramR24.policy(offer(p),IdeaFamilyR27.meta("I10","REPAIR",p.meta.generation+1,3,
                "fixture",p.policyHash()));
    }
    @Test public void intactIncumbentsIncludingOrdinaryAndLearnedRoleReadouts(){
        for(var old:List.of(BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0),
                BoardFieldR24Test.contract(BoardOrderR24.OP,0,2),
                BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE),
                BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE|BoardRoutingR24.MARK))){
            var s=matched(old);
            assertEquals(old.ast,restore(s.ast));
            assertEquals(s.policyHash(),PolicySpecR27.parse(s.fullJson()).policyHash());
            assertNotEquals(old.policyHash(),s.policyHash());
            assertEquals(ABI,s.inputs().get("positionChoice"));
            assertTrue(BoardRoutingR24.member(s.ast));
            assertFalse(BoardSignalR24.member(s.ast));
            assertFalse(BoardPreferenceR24.validGene(s.ast.ints[2]^Integer.lowestOneBit(MARK)));
            assertFalse(supported(s));
            assertThrows(IllegalArgumentException.class,()->offer(s));
            var peer=BoardFieldR24Test.contract(BoardProgramR24.RELATION,1,3);
            var audit=new LineageProgramsR24(new LineageProgramsR24.Program(s,1),
                    List.of(new LineageProgramsR24.Program(old,1)),
                    new LineageProgramsR24.Program(peer,1),null,null);
            var id=audit.roles.get("REMOVE_ROLE_CONTEST");
            assertEquals(old.policyHash(),audit.unique.get(id).spec.policyHash());
        }
        assertFalse(supported(BoardRoutingR24Test.spec(BoardSignalR24Test.gene())));
    }
    @Test public void predictionAndResumedPairAgreeOnTheExactCalendar(){
        var d=CausalRowsR24Test.dataset(1431,328,694,1431).withDraws(ReplayDatasetR27.synthetic(1431,78813,null).draws);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            for(var p:List.of(BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,1),
                    BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE|BoardRoutingR24.MARK))){
                var s=matched(p);
                var a=ReplayEvaluatorR27.run(p,f,d.draws,1.,0,c.split.selectTo);
                var b=ReplayEvaluatorR27.run(s,f,d.draws,1.,0,c.split.selectTo);
                assertArrayEquals(a.skipped,b.skipped);assertArrayEquals(a.act,b.act);
                var protocol=PairedReplayRunnerR30R1.Protocol.RETRAIN_REMOVED;
                var pair=BoardPairR24Test.pair(s,c,protocol);
                while(!pair.complete()){
                    pair.advance(c,213);
                    pair=PairedReplayRunnerR30R1.restore(pair.snapshot(),c);
                }
                int n=0;
                for(int i=c.split.selectFrom;i<c.split.selectTo;i++){
                    int v=Integer.parseInt(pair.boardProof.substring(4*i,4*i+4),16);
                    if(b.skipped[i]){assertEquals(0,v);continue;}
                    assertEquals(b.at(i),(v>>>10)&15);
                    assertEquals(b.act[i],(v&BoardPairR24.TAKE)!=0);
                    int mask=0;
                    for(int h=0;h<3;h++)mask|=1<<b.k3[3*i+h];
                    assertEquals(mask,v&1023);
                    if(b.act[i])n++;
                }
                assertTrue(n>4);
            }
        }
    }
    @Test public void sameDateMeansBothQualifyAndTheParentScoreOwnsTheRing(){
        var p=matched(BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,1));
        var ring=new ReplayEvaluatorR27.SelectorStateR31(p);
        var ref=new BoardSignalR24.Clock();
        var floating=new BoardSignalR24.Clock();
        int avoid=0,changed=0,dates=0;
        for(int t=0;t<1000;t++){
            double a=.31+(t%13)*.01;
            double q=ref.preview(t,a)?.65:a;
            boolean x=ref.take(t,a);
            if(x){dates++;changed++;}
            assertEquals(x,choose(ring,t,null,q,a));
            if(floating.take(t,q)!=x)avoid++;
            assertArrayEquals(ref.ring,ring.ring,0.);
        }
        assertTrue(changed>100);
        assertTrue("separate history must matter",avoid>0);
        assertTrue(ref.preview(1000,.6));
        assertFalse(choose(ring,1000,null,.3,.6));
        assertThrows(IllegalArgumentException.class,()->choose(ring,1001,null,.7,Double.NaN));
        System.out.println("PROBE R24_SAME_DAY dates="+dates+" alteredByUnprotectedHistory="+avoid);
    }
    @Test public void excludedSitesContributeContextButNoOutcomeOrExposure(){
        var m=new BoardSignalR24.Conditional();
        var rng=new Random(611);double[] z=new double[10];
        for(int i=0;i<10;i++)z[i]=rng.nextGaussian();
        for(int bits=1;bits<1024;bits++){
            int hits=bits&0x125;
            double score=m.score(z,0,hits,bits);double[] old=m.marginal.clone();
            double sum=0.;int n=0;double at=0.;
            for(int set=bits;;set=(set-1)&bits){
                if(Integer.bitCount(set)==Integer.bitCount(hits)){
                    double v=0.;for(int i=0;i<10;i++)v+=((set>>>i)&1)*z[i];
                    if(set==hits)at=StrictMath.exp(v);
                    sum+=StrictMath.exp(v);n++;
                }
                if(set==0)break;
            }
            assertEquals(StrictMath.log(n*at/sum),score,2.e-12);
            double[] noise=z.clone();
            for(int i=0;i<10;i++)if(((bits>>>i)&1)==0){
                noise[i]=8.;assertEquals(0.,old[i],0.);
            }
            assertEquals(score,m.score(noise,0,hits|(1023^bits),bits),0.);
            assertArrayEquals(old,m.marginal,0.);
        }
    }
    @Test public void branchRequiresExactLockAndRefusesAlteredDecisionBreakdown(){
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,1);
        var d=BoardFieldR24Test.moving(3100,1250,3,7,5);
        var split=SplitR27.of(d,null);
        try(var f=new FeatureCacheR27(d);var ctx=new EvalContextR27(f,split,null)){
            var stats=new LinkedHashMap<String,Object>();
            var g=new BoardGrowthR24(ctx,CouplingGrowthR24Test.budget(),1,stats);
            var offer=BoardMatchedR24.offer(p);
            var trial=new LinkedHashMap<String,Object>();
            trial.put("scope","H_TRAIN");trial.put("positions",1023);
            var chosen=BoardActionPairR24.challenge(g,p.ast,offer,p,"I10",split.trainTo/2,3*split.trainTo/4,trial);
            var proof=(Map<?,?>)trial.get(BoardActionPairR24.KEY);
            assertEquals(ABI,proof.get("sameDate"));
            var early=BoardActionPairR24.Window.read(proof.get("before"));
            var late=BoardActionPairR24.Window.read(proof.get("after"));
            assertTrue(BoardActionPairR24.identical(early)&&BoardActionPairR24.identical(late));
            assertEquals(offer.equals(chosen),BoardActionPairR24.sameDate(early,late));
            var note=new LinkedHashMap<String,Object>();
            BoardActionPairR24.publish(note,List.of(trial));
            var text=new StringBuilder();BoardActionPairR24.append(text,note);
            assertTrue(text.toString(),text.toString().contains("同日换位对照"));
            trial.put(BoardActionPairR24.KEY,alter(proof));
            assertThrows(RuntimeException.class,()->BoardActionPairR24.publish(note,List.of(trial)));
        }
    }
    static Map<Object,Object> alter(Map<?,?> proof){
        var m=new LinkedHashMap<Object,Object>(proof);m.put("lateDecision",List.of(99,99,99,99,99));return m;
    }
    @Test public void allTenSitesCanReplaceTheIncumbentUntilTheRegimeBreaks(){
        var g=new BoardMatchedR24();
        int switches=0,positions=0,held=0;
        for(int t=0;t<650;t++){
            int goal=t%K,anchor=(goal+5)%K;
            var q=new BoardFieldR24.Ticket();
            double[] p=new double[K*K],rank=new double[K];
            q.issued=t;
            Arrays.fill(rank,.1);rank[anchor]=.15;
            for(int i=0;i<K;i++){
                q.masks[i]=7;
                double m=q.mass[i]=.32+(t%13)*.01+(i==goal?.1:0.);
                for(int j=0;j<K;j++)p[i*K+j]=j<3?m/3.:(1.-m)/7.;
            }
            g.predict(q,p,rank,10000+t);
            var s=q.signal;
            int site=BoardFieldR24.best(rank);
            assertEquals(site,s.chosen);
            assertEquals(anchor,s.anchor);
            assertEquals(s.reference,s.submitted);
            if(site!=anchor){
                assertTrue(s.reference);
                assertTrue((s.eligible&(1<<site))!=0);
                assertEquals(goal,site);
                if(t<420){switches++;positions|=1<<site;}
            }
            if(t>=500&&s.submitted&&site==anchor)held++;
            int[] y=new int[K];
            for(int i=0;i<K;i++)y[(i+(t<420?goal:anchor))%K]=i+1;
            assertTrue(ReplayDatasetR27.legal(y));
            g.settle(q,y,t+1);
        }
        System.out.println("PROBE R24_MATCHED positions="+positions+" switches="+switches+" heldOnReversal="+held);
        assertEquals(1023,positions);assertTrue(switches>30);assertTrue(held>20);
    }
    @Test public void irreplaceableSameDateAccounting(){
        var a=BoardSignalR24Test.period(30,6);var b=BoardSignalR24Test.period(30,7);
        assertTrue(BoardActionPairR24.sameDate(a,b));
        b.add(false,true,true,0,1);
        assertFalse(BoardActionPairR24.sameDate(a,b));
        b=BoardSignalR24Test.period(30,7);b.add(true,false,true,0,0);
        assertFalse(BoardActionPairR24.sameDate(a,b));
        b=BoardSignalR24Test.period(30,7);b.rescued--;
        assertFalse(BoardActionPairR24.sameDate(a,b));
    }
}
