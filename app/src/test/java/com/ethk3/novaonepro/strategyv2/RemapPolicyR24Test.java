package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.RemapPolicyR24.Cut;

public final class RemapPolicyR24Test {
    static final String[] ARMS={OUTER,INNER};
    static PolicySpecR27 candidate(String op,int left,int right){
        return new PolicySpecR27(leaf(op,left,right),2,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,
                1,false,0,0,IdeaFamilyR27.meta("I05","R24_MOTION_TEST",1,981,"induced"));
    }
    // Construct a law in slot coordinates. No calls into the fitting
    // solver, word interpreter or production motion encoder.
    static int at(int[] a,int y){
        for(int j=0;j<K;j++)if(a[j]==y)return j;
        throw new AssertionError();
    }
    static ReplayDatasetR27 generate(boolean outer,int n,int turn,int seed,int scramble){
        return generate(outer,n,turn,seed,scramble,false);
    }
    static ReplayDatasetR27 generate(boolean outer,int n,int turn,int seed,int scramble,boolean mixed){
        return generate(outer,n,turn,seed,scramble,mixed,0);
    }
    static ReplayDatasetR27 generate(boolean outer,int n,int turn,int seed,int scramble,boolean mixed,int period){
        var index=CausalRowsR24Test.dataset(n,-1,-1,n);
        var rng=new Random(seed);
        int[][] d=new int[n][K];
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        int[] left=new int[K],right=new int[K];
        RemapTensorR24Test.shuffle(rng,left);RemapTensorR24Test.shuffle(rng,right);
        for(int t=0;t<n;t++){
            if(t==turn||period>0&&t>0&&t%period==0){
                RemapTensorR24Test.shuffle(rng,left);RemapTensorR24Test.shuffle(rng,right);
            }
            if(t<5||rng.nextInt(7)<2){
                RemapTensorR24Test.shuffle(rng,d[t]);
                for(int i=0;i<K;i++)d[t][i]++;
            }else for(int i=0;i<K;i++){
                int j=outer?left[i]:i;
                j=at(d[t-2],d[t-1][j]);
                if(!outer){
                    j=left[j];
                    // A history with several equiprobable old maps
                    // can occupy all three seats after the switch.
                    if(mixed&&t<turn)j=(j+t%3)%K;
                }
                j=at(d[t-2],d[t-3][j]);
                d[t][i]=d[t-1][outer?right[j]:j];
            }
            int[] values=d[t].clone();
            if(scramble>0)for(int k=0;k<K;k++)values[k]=(values[k]-1+scramble)%10+1;
            rows.add(new ReplayDatasetR27.Row(index.issues[t],index.ordinals[t],values,
                    index.openTimeR31[t],index.openTimeR31[t]+50000,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    static double[] run(ReplayDatasetR27 d,String law,int end,Cut cut,RemapPolicyR24.Audit a){
        double[] result=new double[d.size()*10];
        RemapPolicyR24.fill(leaf(law,1,66),d,2,d.draws,end,result,cut,a);
        return result;
    }
    static int[] evaluate(ReplayDatasetR27 d,double[] p,int from,int end){
        int[] counts=new int[3];
        for(int t=from;t<end;t++){
            if(Double.isNaN(p[t*K]))continue;
            int truth=d.draws[t][1]-1;
            double own=p[t*K+truth];int greater=0,atLeast=0;
            for(int k=0;k<K;k++){
                if(p[t*K+k]>own)greater++;
                if(p[t*K+k]>=own)atLeast++;
            }
            counts[0]++;if(greater<3)counts[1]++;if(atLeast<=3)counts[2]++;
        }
        return counts;
    }
    @Test public void changedGeometryTriggersARealReplacementBeforeNewLabelsArrive(){
        int n=1480,turn=910;
        for(String op:ARMS){
            var d=generate(OUTER.equals(op),n,turn,8137,0);
            var a=new RemapPolicyR24.Audit();
            var posterior=run(d,op,n,Cut.FULL,a);
            var first=evaluate(d,posterior,450,turn);
            var after=evaluate(d,posterior,turn+125,n);
            var prior=evaluate(d,run(d,op,n,Cut.LIFETIME,null),turn+125,n);
            var opposite=evaluate(d,run(d,op,n,Cut.OTHER,null),450,turn);
            String details=op+Arrays.asList(Arrays.toString(first),Arrays.toString(after),Arrays.toString(prior),
                    Arrays.toString(opposite),a.relayed,a.changes,a.altered,a.wins,a.losses,a.targetGain,a.allGain);
            System.out.println("R24_REMAP_SYNTHETIC "+details);
            for(int[] counts:new int[][]{first,after}){
                assertTrue(details,counts[0]>300&&counts[1]*10>=counts[0]*6);
                assertEquals(details,counts[1],counts[2]);
            }
            assertTrue(details,first[1]>opposite[1]+60);
            // With one former map and K=3, both the old and the new
            // winner can fit simultaneously. Require fewer next-label
            // log losses there. Also test the crowded case separately.
            if(OUTER.equals(op))assertTrue(details,after[1]>prior[1]+40);
            assertTrue(details,a.changes>0&&a.relayed>0&&a.wins>a.losses&&a.targetGain>0);
            assertTrue(a.openings>0&&a.rebuilds>0&&a.exposure[0]>1000);
            assertEquals(n-4,a.settled);assertEquals(a.settled,a.fitSteps);
        }
    }
    @Test public void occupiedSeatsAreDisplacedAfterAChange(){
        int n=1710,turn=1320;
        var d=generate(false,n,turn,8137,0,true);
        var a=new RemapPolicyR24.Audit();
        int[] fresh=evaluate(d,run(d,INNER,n,Cut.FULL,a),turn+110,n);
        int[] prior=evaluate(d,run(d,INNER,n,Cut.LIFETIME,null),turn+110,n);
        String detail=Arrays.toString(fresh)+Arrays.toString(prior);
        System.out.println("R24_REMAP_CROWDED "+detail);
        assertTrue(detail,fresh[0]>250&&prior[0]>250&&fresh[1]>prior[1]+40);
        assertTrue(a.targetGain>0&&a.relayed>0&&a.wins>a.losses);
    }
    @Test public void wrongClockDoesNotModifyPreviousForecastAndNoFeedbackIsFlat(){
        int n=650,until=336;
        var d=ReceiptMatrixR24Test.mixed(n,402,-1,316);
        var tamper=ReceiptMatrixR24Test.mixed(n,402,until,316);
        for(String op:ARMS){
            var a=new RemapPolicyR24.Audit();
            double[] p=run(d,op,n,Cut.FULL,a);
            assertTrue(a.unavailable>0&&a.resets>0&&a.delayed>0&&a.expired>0&&a.issued>0);
            assertArrayEquals(Arrays.copyOf(p,10*(until+1)),
                    Arrays.copyOf(run(tamper,op,n,Cut.FULL,null),10*(until+1)),0.);
            var earlier=run(d,op,until,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(p,10*until),Arrays.copyOf(earlier,10*until),0.);
            for(int i=10*until;i<earlier.length;i++)assertTrue(Double.isNaN(earlier[i]));
            var locked=new RemapPolicyR24.Audit();
            for(double value:run(d,op,n,Cut.FROZEN,locked))assertTrue(Double.isNaN(value));
            assertEquals(0,locked.fitSteps);assertEquals(0,locked.issued);
            var only=new RemapPolicyR24.Audit();run(d,op,n,Cut.ON_TIME,only);
            assertEquals(0,only.delayed);
        }
    }
    @Test public void digitNamesDoNotAffectTheHiddenSubstitution(){
        for(String op:ARMS){
            var d=generate(OUTER.equals(op),585,290,932,0);
            var shifted=generate(OUTER.equals(op),585,290,932,7);
            var x=run(d,op,585,Cut.FULL,null);var p=run(shifted,op,585,Cut.FULL,null);
            for(int t=0;t<585;t++)for(int k=0;k<K;k++)assertEquals(x[t*K+k],p[t*K+(k+7)%10],0.);
        }
    }
    @Test public void replayAndLiveUseOneExecutableAndOneProbabilityLaw(){
        Set<String> ideas=new HashSet<>(),strategies=new HashSet<>();
        for(String op:ARMS){
            var spec=candidate(op,1,66);
            var same=PolicySpecR27.parse(spec.fullJson());
            assertTrue(BirthGateR27.candidateContract(same).ok);
            assertEquals(same.policyHash(),spec.policyHash());
            assertTrue(ReplayEvaluatorR27.nativeProbabilityR24(spec.ast));
            assertEquals(Type.PROB,type(spec.ast));
            assertNotNull(rangeAndCausality(leaf(op,0,3)));
            assertTrue(CreationBudgetR31.costUnits(spec,1)>RemapPolicyR24.work(op));
            var law=new FormulaMechanismR24(spec);
            assertTrue(law.substantive);assertTrue(ideas.add(law.idea));assertTrue(strategies.add(law.strategy));
            assertEquals(law.strategy,new FormulaMechanismR24(candidate(op,2,71)).strategy);
            assertNotEquals(law.strategy,new FormulaMechanismR24(candidate(op,push(1,3),66)).strategy);
            var d=generate(OUTER.equals(op),1001,-1,8137,0);
            var seq=new ArrayList<ReplayDatasetR27.Row>();
            for(int i=0;i<1000;i++)seq.add(new ReplayDatasetR27.Row(d.issues[i],d.ordinals[i],d.draws[i],
                    d.openTimeR31[i],d.knownAtR31[i],ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
            seq.add(new ReplayDatasetR27.Row("PLACEHOLDER",d.ordinals[1000],d.draws[5].clone()));
            var live=ReplayDatasetR27.of(seq);
            try(var f=new FeatureCacheR27(d);var g=new FeatureCacheR27(live)){
                var replay=ReplayEvaluatorR27.run(spec,f,d.draws,1,0,d.size());
                double[] issued=ReplayEvaluatorR27.predictNext(same,g,1);
                assertFalse(replay.skipped[1000]);
                for(int j=0;j<K;j++)assertEquals(replay.lastProbs[j],issued[j],0.);
                for(int j=0;j<3;j++)assertEquals(replay.k3[3000+j],issued[K+j],0.);
                assertEquals(replay.act[1000]?1.:0.,issued[13],0.);
                var verdict=new BirthGateR27(f,d.size()).checkCandidate(same);
                assertTrue(String.valueOf(verdict),verdict.ok);
            }
        }
    }

    @Test public void maskedWordCannotSurviveInTheOddsFeatures(){
        var d=generate(true,786,407,913,0);
        for(String op:ARMS){
            for(Cut cut:new Cut[]{Cut.NO_WORD_A,Cut.NO_WORD_B,Cut.IDENTITY}){
                int a=cut==Cut.NO_WORD_B?1:65,b=cut==Cut.NO_WORD_A?66:2;
                var lhs=new RemapPolicyR24.Audit();
                var rhs=new RemapPolicyR24.Audit();
                double[] x=run(d,op,d.size(),cut,lhs);
                double[] y=new double[d.size()*K];
                RemapPolicyR24.fill(leaf(op,a,b),d,2,d.draws,d.size(),y,cut,rhs);
                assertArrayEquals(x,y,0.);
                assertEquals(JsonR27.write(RemapStudyR24.facts(lhs)),JsonR27.write(RemapStudyR24.facts(rhs)));
                assertTrue(lhs.issued>0&&lhs.pairSteps>0);
            }
        }
    }
    @Test public void everyFailedInputHasOneDisjointCause(){
        var d=ReceiptMatrixR24Test.mixed(911,509,-1,316);
        var c=new OrbitSpectrumR24.Clock(d);
        int anchor=0,missing=0,delayed=0;
        for(int i=0;i<d.size();i++){
            c.advance(i);
            if(!c.visible(i-1))anchor++;
            else if(i-12<c.first)missing++;
            else if(!c.visible(i-8)||!c.visible(i-9)||!c.visible(i-11)||!c.visible(i-12))delayed++;
        }
        var audit=new RemapPolicyR24.Audit();
        RemapPolicyR24.fill(leaf(INNER,8,11),d,1,d.draws,d.size(),new double[K*d.size()],Cut.FULL,audit);
        assertEquals(anchor,audit.noAnchor);assertEquals(delayed,audit.unreleased);
        assertEquals(missing,audit.insufficient);
        assertEquals(anchor+delayed+missing,audit.unavailable);
        assertTrue(anchor>0&&missing>0&&delayed>0);
    }
}
