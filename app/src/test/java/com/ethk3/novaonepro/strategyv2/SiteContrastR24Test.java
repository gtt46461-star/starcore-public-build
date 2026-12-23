package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardMatchedR24.*;

public final class SiteContrastR24Test {
    static PolicySpecR27 child(PolicySpecR27 base){
        return BoardProgramR24.policy(offer(base,true),IdeaFamilyR27.meta("I10","REPAIR",base.meta.generation+1,91,
                "site contrast",base.policyHash()));
    }
    @Test public void newAndOriginalDoNotShareAnyIdentity(){
        for(var p:List.of(BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0),
                BoardFieldR24Test.contract(BoardNeuralR24.OP,0,1),
                BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE),
                BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE|BoardRoutingR24.MARK))){
            var old=BoardMatchedR24Test.matched(p);
            var s=child(p);
            assertEquals(p.ast,restore(s.ast));assertEquals(p.ast,restore(old.ast));
            assertTrue(SiteContrastR24.root(s.ast));
            assertFalse(SiteContrastR24.root(old.ast));assertFalse(BoardSignalR24.member(s.ast));
            assertEquals(SiteContrastR24.ABI,s.inputs().get("siteBaseline"));
            assertNull(old.inputs().get("siteBaseline"));
            assertNotEquals(s.policyHash(),old.policyHash());
            assertNotEquals(s.policyHash(),p.policyHash());
            assertEquals(s.policyHash(),PolicySpecR27.parse(s.fullJson()).policyHash());
            assertEquals(old.ast.ints[2]^s.ast.ints[2],SiteContrastR24.FLAG);
            for(int flag=SiteContrastR24.FLAG;flag!=0;flag&=flag-1){
                assertFalse(BoardPreferenceR24.validGene(s.ast.ints[2]^Integer.lowestOneBit(flag)));
                assertFalse(BoardPreferenceR24.validGene(old.ast.ints[2]^Integer.lowestOneBit(flag)));
            }
            assertTrue(BoardPreferenceR24.formula(s.ast.ints[2]).contains("四窗"));
            assertTrue(FormulaDescriptionR24.windows(s.ast).contains("各位置平常的评分"));
            assertEquals(SiteContrastR24.WORK*80L,CreationBudgetR31.costUnits(s,80)-CreationBudgetR31.costUnits(old,80));
            assertThrows(IllegalArgumentException.class,()->offer(s,true));
        }
    }
    static double[] probs(int rowShift,int digitShift,int raised){
        double[] p=new double[100];
        for(int i=0;i<K;i++){
            int site=(rowShift+i)%10;
            double m=.34+(i==0?.22:0.)+(i==raised?.08:0.);
            for(int k=0;k<K;k++){
                int head=(k+i+digitShift)%10;
                p[10*site+head]=k<3?m/3.:(1.-m)/7.;
            }
        }
        return p;
    }
    static double[] apply(SiteContrastR24 estimator,long t,double[] p){
        double[] m=new double[10],out=new double[60];int[] masks=new int[10];
        for(int i=0;i<10;i++){
            masks[i]=top(p,i*10);
            m[i]=mass(p,i*10,masks[i]);
        }
        estimator.features(t,masks,p,m,out);
        return out;
    }
    @Test public void aStationaryHighMassDoesNotWinTheInnovationAndTheFieldIsEquivariant(){
        var a=new SiteContrastR24();var b=new SiteContrastR24();
        double[] s=probs(0,0,-1),shifted=probs(3,8,-1);
        for(int i=0;i<128;i++){
            assertArrayEquals(new double[60],apply(a,i,s),1e-10);
            assertArrayEquals(new double[60],apply(b,i,shifted),1e-10);
        }
        for(int i=0;i<32;i++){
            double[] p=probs(0,0,6),x=apply(a,128+i,p);
            double[] y=apply(b,128+i,probs(3,8,6));
            for(int f=0;f<6;f++)for(int j=0;j<K;j++)
                assertEquals(x[10*f+j],y[10*f+(j+3)%10],2e-11);
            if(i==0){
                for(int h=0;h<4;h++)assertEquals(6,best(Arrays.copyOfRange(x,10*h,10*h+10)));
                assertTrue(x[46]>0.);assertTrue(x[56]>0.);
            }else assertTrue(x[6]<x[36]);
        }
        assertThrows(IllegalStateException.class,()->apply(a,159,s));
        double[] bad=s.clone();bad[22]=Double.NaN;
        assertThrows(IllegalArgumentException.class,()->apply(a,160,bad));
        assertArrayEquals(new double[60],apply(a,1_000_000L,s),1e-10);
    }
    @Test public void unselectableForecastsTrainAllSitesWithoutCreatingSwitchOrActionCredit(){
        var x=new BoardMatchedR24(true);
        var old=new BoardMatchedR24();
        for(int t=0;t<100;t++){
            int good=t%10;
            double[] board=probs(0,0,good);
            for(var lane:List.of(x,old)){
                var q=new Ticket();q.issued=t;
                for(int i=0;i<10;i++){
                    q.masks[i]=top(board,i*10);
                    q.mass[i]=mass(board,i*10,q.masks[i]);
                }
                // Equal scores deliberately leave the reference unselectable.
                double[] rank=new double[10];
                lane.predict(q,board,rank,10000+t);
                assertEquals(-1,best(rank));assertFalse(q.signal.reference);
                assertEquals(0,q.signal.eligible);assertFalse(q.signal.submitted);
                int[] y=new int[10];
                for(int i=0;i<10;i++)y[i]=1+(i+4)%10;
                int other=(good+6)%10;
                int tmp=y[good];y[good]=y[other];y[other]=tmp;
                assertTrue(ReplayDatasetR27.legal(y));
                lane.settle(q,y,t+1);
            }
        }
        assertEquals(100,x.model.completeFits);assertEquals(0,old.model.completeFits);
        for(var lane:List.of(x,old)){
            assertEquals(0,lane.model.signals);assertEquals(0,lane.model.switches);
            for(var scale:lane.model.scales){
                assertEquals(0.,scale.positive,0.);assertEquals(0.,scale.negative,0.);
                assertEquals(0.,scale.evidence,0.);assertEquals(0.,scale.mass,0.);
                assertEquals(0.,scale.support(),0.);
            }
        }
        for(var s:x.model.scales)assertTrue(s.w[0]>0.);
        for(var s:old.model.scales)assertArrayEquals(new double[6],s.w,0.);
    }
    @Test public void posteriorFreezesBeforeTheOpeningAndDiscountsObsoleteWindows(){
        var c=new SiteContrastR24.Confidence();
        double[] original=new double[5],later=new double[5],now=new double[5];
        c.freeze(0,original);c.freeze(1,later);
        assertArrayEquals(new double[]{.125,.125,.125,.125,.5},original,0.);
        assertEquals(0.,SiteContrastR24.Confidence.reliability(original,0),0.);
        Arrays.fill(c.logGain,StrictMath.log(.25));
        c.observe(2,0,original);
        assertEquals(StrictMath.log(.625),c.trace,1e-12);
        c.freeze(2,now);
        assertTrue(now[4]>.5);
        for(int h=0;h<4;h++)assertEquals(0.,SiteContrastR24.Confidence.reliability(now,h),0.);
        c.logGain[2]=StrictMath.log(16.);
        c.observe(3,1,later);
        assertArrayEquals(later,original,0.);
        assertEquals(StrictMath.log(.625)+StrictMath.log(.5+.125*(16.+.75)),c.trace,1e-12);
        for(int i=3;i<26;i++){
            c.freeze(i,now);assertEquals(1.,Arrays.stream(now).sum(),1e-12);
            c.observe(i+1,i,now);
        }
        c.freeze(26,now);
        assertTrue(now[2]>.9);assertTrue(SiteContrastR24.Confidence.reliability(now,2)>
                SiteContrastR24.Confidence.reliability(now,0));
        Arrays.fill(c.logGain,StrictMath.log(.01));
        for(int i=26;i<40;i++){c.freeze(i,now);c.observe(i+1,i,now);}
        c.freeze(40,now);
        assertTrue(now[4]>.9);assertEquals(0.,SiteContrastR24.Confidence.reliability(now,2),0.);
        assertThrows(IllegalStateException.class,()->c.observe(40,40,now));
        assertThrows(IllegalStateException.class,()->c.freeze(39,now));
        c.freeze(1_000_000,now);assertArrayEquals(original,now,1e-10);
    }
    @Test public void unqualifiedPeersInformTheFitButCannotCreateAnEligibleWin(){
        var x=new BoardSignalR24.Scale(100);
        var s=new BoardSignalR24.Stamp();
        s.reference=true;s.eligible=3;s.anchor=0;s.picks[0]=1;s.time=2;
        s.design=new double[60];s.design[4]=1.;
        // Neither of the two eligible sites hits. The fifth site does.
        x.update(3,s.design,s,0,16,new BoardSignalR24.Conditional(),true);
        assertTrue(x.w[0]>0.);assertEquals(0.,x.positive+x.negative,0.);
        assertEquals(0.,x.mass,0.);assertEquals(0.,x.support(),0.);
    }
    @Test public void frozenEvidenceDoesNotAbsorbUnknownOrLaterOutcomes(){
        var a=new BoardMatchedR24(true);
        var pending=new ArrayList<Ticket>();
        double[] first=null;
        for(int t=0;t<100;t++){
            Ticket q=new Ticket();q.issued=t;
            double[] p=probs(0,0,t%10),rank=new double[10];
            for(int i=0;i<10;i++){
                q.masks[i]=top(p,10*i);
                rank[i]=q.mass[i]=mass(p,10*i,q.masks[i]);
            }
            a.predict(q,p,rank,6000+t);
            pending.add(q);
            if(t==1)first=q.signal.design.clone();
            assertEquals(0,a.model.settled);
        }
        assertArrayEquals(first,pending.get(1).signal.design,0.);
        int[] y={1,2,3,4,5,6,7,8,9,10};
        for(Ticket q:pending)a.settle(q,y,100);
        assertEquals(100,a.model.settled);
        assertArrayEquals(first,pending.get(1).signal.design,0.);
        assertThrows(IllegalStateException.class,()->a.settle(pending.get(1),y,101));
    }
    @Test public void nonconsecutiveFeedMaintainsExactlyTheSamePreDrawCalendarAfterRestarts(){
        var d=CausalRowsR24Test.dataset(1431,328,694,1431).withDraws(ReplayDatasetR27.synthetic(1431,48087,null).draws);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            for(var p:List.of(BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,1),
                    BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE|BoardRoutingR24.MARK))){
                var s=child(p);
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
    @Test public void allTenSitesCanReplaceTheIncumbentUntilTheRegimeBreaks(){
        var g=new BoardMatchedR24(true);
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
                if(t>=96&&t<420)assertEquals(goal,site);
                if(t<420){switches++;positions|=1<<site;}
            }
            if(t>=500&&s.submitted&&site==anchor)held++;
            int[] y=new int[K];
            for(int i=0;i<K;i++)y[(i+(t<420?goal:anchor))%K]=i+1;
            assertTrue(ReplayDatasetR27.legal(y));
            g.settle(q,y,t+1);
        }
        System.out.println("PROBE SITE_INNOVATION positions="+positions+" switches="+switches+" heldOnReversal="+held);
        assertEquals(1023,positions);assertTrue(switches>30);assertTrue(held>20);
    }

    @Test public void siteShiftDiagnosisNominatesOneExecutableAndARejectionStaysAccountable(){
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,1);
        var d=BoardFieldR24Test.moving(3100,1250,3,7,5);
        var split=SplitR27.of(d,null);
        try(var f=new FeatureCacheR27(d);var ctx=new EvalContextR27(f,split,null)){
            var stats=new LinkedHashMap<String,Object>();
            var g=new BoardGrowthR24(ctx,CouplingGrowthR24Test.budget(),Math.max(1,p.meta.generation+1),stats);
            g.repair(new StatsR27.SplitMix(31),p,true);
            var trial=(Map<?,?>)((List<?>)stats.get(BoardGrowthR24.KEY)).get(0);
            var proof=(Map<?,?>)trial.get(BoardActionPairR24.KEY);
            assertEquals(SiteContrastR24.ABI,proof.get("siteBaseline"));
            assertEquals(SiteContrastR24.ABI,trial.get("siteBaseline"));
            assertEquals(child(p).policyHash(),proof.get("derived"));
            assertEquals(p.policyHash(),proof.get("original"));
            var early=BoardActionPairR24.Window.read(proof.get("before"));
            var late=BoardActionPairR24.Window.read(proof.get("after"));
            assertTrue(BoardActionPairR24.identical(early)&&BoardActionPairR24.identical(late));
            var summary=new LinkedHashMap<String,Object>();
            BoardActionPairR24.publish(summary,List.of(trial));
            var text=new StringBuilder();BoardActionPairR24.append(text,summary);
            assertTrue(text.toString().contains("四窗位置修正"));
            var missing=new LinkedHashMap<Object,Object>(proof);missing.remove("siteBaseline");
            var falseParent=new LinkedHashMap<Object,Object>(trial);falseParent.put(BoardActionPairR24.KEY,missing);
            assertThrows(RuntimeException.class,()->BoardActionPairR24.publish(summary,List.of(falseParent)));
            var invalid=new LinkedHashMap<>(summary);
            invalid.put(BoardActionPairR24.SITE,List.of(SiteContrastR24.ABI,1,1,1,2,0));
            assertThrows(RuntimeException.class,()->BoardActionPairR24.append(new StringBuilder(),invalid));
            var tampered=new LinkedHashMap<Object,Object>(proof);tampered.put("siteBaseline","v0");
            var bad=new LinkedHashMap<Object,Object>(trial);bad.put(BoardActionPairR24.KEY,tampered);
            assertThrows(RuntimeException.class,()->BoardActionPairR24.publish(summary,List.of(bad)));
        }
    }
}
