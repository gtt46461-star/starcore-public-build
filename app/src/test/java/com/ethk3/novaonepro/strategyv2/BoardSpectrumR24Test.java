package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.TAG;
import static com.ethk3.novaonepro.strategyv2.BoardSpectrumR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardSpectrumSpaceR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardSpectrumWindowsR24.*;

/** Synthetic process checks a capability, never an estimate of future wins. */
public final class BoardSpectrumR24Test {
    @Test public void onlySealedArrivalsInsideEachOrdinalWindowCanTrain(){
        var learner=new BoardSpectrumWindowsR24(space(true));
        var a=new Stamp();var b=new Stamp();
        learner.predict(a,4,5);
        learner.predict(b,5,2);
        assertEquals(0,a.mix,0.);
        var old=a.mass.clone();
        try{learner.reveal(b,8,5);fail();}catch(IllegalArgumentException expected){}
        learner.reveal(b,8,6);
        learner.reveal(a,9,6);
        assertArrayEquals(old,a.mass,0.);
        for(int i=0;i<MODELS;i++)assertEquals(1.,learner.evidence[i],1e-12);
        for(var w:learner.history){assertEquals(2,w.n);assertEquals(1,w.pair[5*BINS+9]);}
        try{learner.reveal(a,9,7);fail();}catch(IllegalArgumentException expected){}
        learner.tick(14);assertEquals(2,learner.history[0].n);
        learner.tick(15);assertEquals(1,learner.history[0].n);
        learner.tick(16);assertEquals(0,learner.history[0].n);
        learner.predict(a,16,0);
        learner.reveal(a,45,117);
        assertEquals(0,learner.history[1].n);
        assertEquals(3,learner.history[2].n);
        learner.tick(1016);assertEquals(1,learner.history[2].n);
        learner.tick(1017);assertEquals(0,learner.history[2].n);
        learner.tick(4113);assertEquals(0,learner.history[3].n);
        learner.predict(b,4113,2);
        for(int j=0;j<MODELS;j++)for(int k=0;k<BINS;k++)
            assertEquals(learner.reference[k],b.mass[j*BINS+k],1.e-15);
    }
    @Test public void conditionalDependenceChangesPredictionsEvenWithUnchangedMarginalCounts(){
        var m=new BoardSpectrumWindowsR24(space(true));
        for(int t=0;t<300;t++){
            var q=new Stamp();
            m.predict(q,t,t%2);
            m.reveal(q,(t%2)*45,t+1);
        }
        var q=new Stamp();
        m.predict(q,300,0);
        assertTrue(q.mix>0.);
        assertTrue(m.combined[0]>m.combined[45]);
        assertEquals(q.mass[0],q.mass[45],0.);
        m.predict(q,300,1);
        assertTrue(m.combined[0]<m.combined[45]);
        // A change of sign has to travel through the same delayed receipts.
        for(int t=300;t<640;t++){
            m.predict(q,t,t%2);m.reveal(q,(1-t%2)*45,t+1);
        }
        m.predict(q,640,1);assertTrue(m.combined[0]>m.combined[45]);
    }
    static PolicySpecR27 spec(String law){
        return policy(PolicyAstR27.leaf(law,TAG|1,TAG),IdeaFamilyR27.meta(
                BoardSpectrumR24.family(law),"GENERATE",0,413,"controlled permutation process"));
    }
    static ReplayDatasetR27 process(int n){
        var d=ReplayDatasetR27.synthetic(n,24601,null);var random=new Random(297);
        int[][] x=new int[n][];
        for(int t=0;t<n;t++){
            if(t<2||random.nextInt(5)==0){x[t]=d.draws[t].clone();continue;}
            int[] earlier=new int[K];for(int i=0;i<K;i++)earlier[x[t-2][i]-1]=i;
            boolean reverse=random.nextInt(5)==0;
            x[t]=new int[K];
            for(int i=0;i<K;i++){
                int j=earlier[x[t-1][i]-1];
                x[t][i]=x[t-1][reverse?K-1-j:j];
            }
            int i=random.nextInt(K),j=random.nextInt(K);
            int a=x[t][i];x[t][i]=x[t][j];x[t][j]=a;
        }
        return d.withDraws(x);
    }
    static void legal(double[] p){
        for(int i=0;i<K;i++){
            double a=0.,b=0.;
            for(int j=0;j<K;j++){
                a+=p[i*K+j];b+=p[j*K+i];
                assertTrue(p[i*K+j]>0.&&p[i*K+j]<=1.);
            }
            assertEquals(1.,a,1.e-8);assertEquals(1.,b,1.e-8);
        }
    }
    @Test public void actualTenPositionPoliciesRoundTripReplayAndPredict(){
        var d=process(1460);
        int t=d.size()-1;
        Set<String> hashes=new HashSet<>();
        for(String law:List.of(CYCLE,ORDER)){
            var s=spec(law);assertTrue(contract(s));assertTrue(FormulaMechanismR24.applicationInput(s));
            assertTrue(hashes.add(s.policyHash()));assertTrue(s.canonical().contains(ABI));
            assertEquals(s.fullJson(),PolicySpecR27.parse(s.fullJson()).fullJson());
            assertFalse(valid(PolicyAstR27.leaf(law,1,0)));
            assertFalse(valid(PolicyAstR27.leaf(law,TAG|1,TAG|1)));
            assertTrue(FormulaDescriptionR24.windows(s.ast).contains("4096"));
            int code=CYCLE.equals(law)?CYCLE_CODE:ORDER_CODE;
            int gene=BoardPreferenceR24.code(code,1,2,1);
            assertTrue(valid(PolicyAstR27.leaf(BoardPreferenceR24.OP,TAG|1,TAG,gene)));
            assertEquals(law,BoardPreferenceR24.provider(BoardPreferenceR24.law(gene)));
            var a=new BoardFieldR24.Stream(s.ast,d);
            var b=new BoardFieldR24.Stream(PolicyAstR27.leaf(TRANSPORT,TAG|1,TAG),d);
            int actions=0,changes=0,rows=0;
            for(int i=0;i<=t;i++){
                var q=a.advance(d.draws,i,true);var old=b.advance(d.draws,i,true);
                if(q!=null){
                    legal(a.p);
                    if(old!=null&&a.chosen>=0&&b.chosen>=0){
                        rows|=1<<a.chosen;actions++;
                        if(a.chosen!=b.chosen||q.masks[a.chosen]!=old.masks[b.chosen])changes++;
                    }
                }
            }
            System.out.println("PROBE whole "+law+" rows="+Integer.bitCount(rows)+" choices="+actions+" changes="+changes);
            assertTrue(a.spectrum.counts.changed>0&&changes>0&&Integer.bitCount(rows)>1);
            try(var f=new FeatureCacheR27(d);var other=new FeatureCacheR27(d)){
                var gate=new BirthGateR27(f,SplitR27.of(d,null).trainTo).checkCandidate(s);
                assertTrue(gate.detail,gate.ok);
                var z=ReplayEvaluatorR27.run(s,f,d.draws,1.,0,d.size());
                BoardFieldR24.Frame[] frame={null};
                double[] raw=ReplayEvaluatorR27.predictNext(s,other,1.,null,null,frame);
                assertNotNull(frame[0]);assertEquals(z.at(t),frame[0].selected);
                assertArrayEquals(a.p,frame[0].values,0.);assertArrayEquals(a.rank,frame[0].merit,0.);
                assertEquals(z.at(t),raw[14],0.);assertEquals(z.act[t]?1.:0.,raw[13],0.);
                for(int i=0;i<3;i++)assertEquals(z.k3[3*t+i],raw[10+i],0.);
            }
        }
        assertTrue(valid(BoardBlendR24.join(spec(CYCLE).ast,spec(ORDER).ast,true)));
    }

    @Test public void modifyingTheUnseenSuffixCannotChangeAnyForecastComponent(){
        var d=process(670);var altered=d.draws.clone();
        for(int t=521;t<altered.length;t++){
            altered[t]=altered[t].clone();
            for(int i=0;i<K;i++)altered[t][i]=1+altered[t][i]%K;
        }
        var e=d.withDraws(altered);
        for(String op:List.of(CYCLE,ORDER)){
            var a=new BoardFieldR24.Stream(spec(op).ast,d);var b=new BoardFieldR24.Stream(spec(op).ast,e);
            for(int t=0;t<=521;t++){
                a.advance(d.draws,t,true);b.advance(e.draws,t,true);
                assertArrayEquals(a.p,b.p,0.);assertArrayEquals(a.rank,b.rank,0.);
                assertEquals(a.chosen,b.chosen);
            }
            assertTrue(a.spectrum.counts.active>0);
            int received=a.spectrum.counts.received;
            for(int t=522;t<570;t++)a.advance(d.draws,t,false);
            assertEquals(received+1,a.spectrum.counts.received);
        }
    }
    // Exact test counts exercise the evidence reader only. No such counts
    // are stored in the APK or supplied as results to the generator.
    @Test public void acceptsVerifiedTrainingLiftOnlyBelowThreePointsAndOnlyOnCommonDates(){
        var early=BoardActionPairR24.Window.read(List.of(100,0,100,13,8,3,0,0,0,0,30,35,0));
        var later=BoardActionPairR24.Window.read(List.of(100,0,100,15,10,3,0,0,0,0,30,37,0));
        var edge=BoardActionPairR24.Window.read(List.of(100,0,100,15,11,3,0,0,0,0,30,38,0));
        var cherry=BoardActionPairR24.Window.read(List.of(120,0,100,10,4,1,20,11,0,0,30,44,0));
        assertTrue(FieldDuelR24.accept(early,later));
        assertFalse(FieldDuelR24.accept(early,edge));
        assertTrue(BoardActionPairR24.retain(early,cherry,true));
        assertFalse(FieldDuelR24.accept(early,cherry));
        for(String law:List.of(CYCLE,ORDER)){
            var candidate=PolicyAstR27.leaf(law,TAG|1,TAG);
            var control=PolicyAstR27.leaf(TRANSPORT,TAG|1,TAG);
            var record=Arrays.<Object>asList(BoardSpectrumR24.ABI,candidate.toString(),control.toString(),
                    List.of(400,380,55,12),early.values(),later.values(),false,true);
            var proof=new BoardSpectrumTrialR24.Totals();
            proof.add(record);
            assertArrayEquals(new long[]{1,400,380,55,1,200,28,18,6,200,72,200,60},proof.values);
            record.set(6,true);proof.add(record);assertEquals(1,proof.values[4]);
            record.set(5,edge.values());
            assertThrows(RuntimeException.class,()->new BoardSpectrumTrialR24.Totals().add(record));
        }
    }
    @Test public void fundedGrowthStudiesPersistBothOutcomesWithoutCreditingRejectedQuestions(){
        var d=process(2520);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,stats);
            var rng=new StatsR27.SplitMix(91);
            var accepted=new ArrayList<PolicySpecR27>();
            var entries=new ArrayList<SuccessiveHalvingR27.Candidate>();
            for(String law:List.of(CYCLE,ORDER)){
                var child=g.create(rng,null,null,law);
                var trial=g.trials.get(g.trials.size()-1);
                assertEquals(law,trial.get("domain"));assertEquals("H_TRAIN",trial.get("scope"));
                assertTrue(trial.containsKey(BoardSpectrumAxesR24.KEY));
                System.out.println("PROBE spectrum "+law+" state="+trial.get("state")+" duel="+trial.get(BoardSpectrumTrialR24.KEY));
                var proof=new BoardSpectrumTrialR24.Totals();
                proof.add(trial.get(BoardSpectrumTrialR24.KEY));
                assertTrue(proof.values[1]>0);assertEquals(law,proof.op);
                if(child!=null){
                    assertEquals(1,proof.values[4]);
                    accepted.add(child);
                    entries.add(new SuccessiveHalvingR27.Candidate(child,c.selectTrace(child,1.),1.));
                }else assertEquals(0,proof.values[4]);
            }
            g.bind(accepted);
            BoardProcessNoteR24.record(stats,0,d.datasetHash,SuccessiveHalvingR27.run(entries,c.split,d));
            stats.put("generation",0L);stats.put("datasetHash",d.datasetHash);
            ResearchSheetR24.seal(stats);
            String summary=DiscoverySummaryR24.describe(0,d.datasetHash,JsonR27.write(stats));
            assertTrue(summary,summary.contains(title(CYCLE)+" · 训练对照 1 条"));
            assertTrue(summary,summary.contains(title(ORDER)+" · 训练对照 1 条"));
        }
    }
}
