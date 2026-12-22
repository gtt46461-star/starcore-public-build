package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static org.junit.Assert.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.RankPartitionR24.*;

public final class RankPartitionR24Test {
    static Node[] axes(){
        return new Node[]{op("zscore",leaf(ReceiptMatrixR24.TRANSITION,2)),
                op("zscore",leaf(ReceiptMatrixR24.ORBIT,3)),op("zscore",leaf(ReceiptStreamR24.PATH,4))};
    }
    static double[] run(ReplayDatasetR27 d,int[][] y,int first,Cut cut,Audit audit){
        double[][] data=new double[3][K*d.size()];
        for(int i=0;i<d.size();i++)for(int j=0;j<K;j++){
            data[0][K*i+j]=4.5-j;
            data[1][K*i+j]=data[2][K*i+j]=j-4.5;
        }
        var out=new double[K*d.size()];
        var n=make(axes(),new double[]{.02,.003,-.009},d.ordinals[first]);
        try(var a=ScopedScoresR31.legacy(data[0]);var b=ScopedScoresR31.legacy(data[1]);var c=ScopedScoresR31.legacy(data[2])){
            new Stream(n,d,1,y,cut,audit).run(new ScopedScoresR31[]{a,b,c},d.size(),out);
        }
        for(int i=0;i<d.size();i++){
            double s=0.;
            for(int j=0;j<K;j++)s+=out[i*K+j];
            if(!Double.isNaN(s))assertEquals(1.,s,1.e-11);
        }
        return out;
    }
    static int[][] labels(ReplayDatasetR27 d,int change){
        int[][] y=new int[d.size()][K];
        for(int t=0;t<y.length;t++)for(int j=0;j<K;j++)y[t][j]=(j+t%3+(t<change?0:7))%K+1;
        return y;
    }
    private static double contrast(double[] p,int t){
        return p[K*t]+p[K*t+1]+p[K*t+2]-p[K*t+7]-p[K*t+8]-p[K*t+9];
    }
    @Test public void anAnswerArrivingAtTheDeadlineCannotRewritePriorComparisons(){
        var d=ReceiptStreamR24Test.stream(52,124);var y=labels(d,105);var z=labels(d,105);
        int u=z[52][0];z[52][0]=z[52][7];z[52][7]=u;
        var audit=new Audit();
        var p=run(d,y,21,Cut.FULL,audit);var q=run(d,z,21,Cut.FULL,null);
        assertEquals(1,audit.late);
        assertEquals(2,peak(d,d.ordinals[21],d.size()));
        assertThrows(IllegalArgumentException.class,()->peak(d,0,d.size()+1));
        assertArrayEquals(Arrays.copyOf(p,124*K),Arrays.copyOf(q,124*K),0.);
        assertNotEquals(contrast(p,124),contrast(q,124),1.e-12);
        assertArrayEquals(Arrays.copyOfRange(p,195*K,p.length),Arrays.copyOfRange(q,195*K,q.length),0.);
    }
    @Test public void untouchedBeforeStartAndSmallCoefficientsAreNotStandardized(){
        var d=ReplayDatasetR27.synthetic(920,437,null);
        var y=labels(d,420);var a=new Audit();
        var p=run(d,y,101,Cut.FULL,a);
        for(int i=0;i<101*K;i++)assertTrue(Double.isNaN(p[i]));
        assertEquals(818,a.settled);
        assertTrue(contrast(p,388)>.45);
        assertTrue(contrast(p,850)<-.1);
        int[][] other=labels(d,0);
        for(int t=101;t<d.size();t++)other[t]=y[t];
        assertArrayEquals(p,run(d,other,101,Cut.FULL,null),0.);
        var raw=run(d,y,101,Cut.SCALE_ONLY,null);
        assertEquals(.026,StrictMath.log(raw[1010]/raw[1011]),1.e-12);
        assertArrayEquals(raw,run(d,other,101,Cut.SCALE_ONLY,null),0.);
        var frozen=run(d,y,101,Cut.FROZEN,null);
        assertArrayEquals(frozen,run(d,labels(d,10),101,Cut.FROZEN,null),0.);
    }
    @Test public void aCommonHitIsNotEvidenceAndDelayedWinsDoNotReopenTheOldRegime(){
        var trial=new MembershipTrialR24();
        int incumbent=7,proposal=11;
        for(int i=0;i<200;i++)trial.settle(i,i+1,incumbent,proposal,i%2==0?1:9);
        assertFalse(trial.active);assertEquals(0,trial.won+trial.lost);
        for(int i=200;i<207;i++)trial.settle(i,i+1,incumbent,proposal,3);
        assertFalse(trial.active);
        trial.settle(207,208,incumbent,proposal,3);assertTrue(trial.active);
        for(int i=208;i<216;i++)trial.settle(i,i+1,incumbent,proposal,2);
        assertFalse(trial.active);assertEquals(2,trial.changes);
        for(int i=0;i<10;i++)trial.settle(70+i,217,incumbent,proposal,3);
        assertFalse(trial.active);assertEquals(0,trial.won+trial.lost);
        assertThrows(IllegalArgumentException.class,()->trial.settle(220,220,incumbent,proposal,2));
        assertThrows(IllegalArgumentException.class,()->trial.settle(220,222,incumbent,1,2));
    }
    @Test public void flatInputsAndTiesNeverPickAnArbitraryDigit(){
        double[] v=new double[K];
        assertEquals(0,top(v,0));
        v[6]=.2;v[1]=.3;v[9]=v[4]=.1;
        assertEquals(0,top(v,0));
        v[4]=.11;
        assertEquals((1<<1)|(1<<4)|(1<<6),top(v,0));
        var inputs=axes();inputs[1]=inputs[0];
        var n=make(inputs,new double[]{1.,.8,.5},17);
        assertThrows(IllegalArgumentException.class,()->type(n));
    }
    @Test public void onlyAnUncontestedFitMayOpenASecondFeedbackProcess(){
        var d=TriplePolicyR24Test.changes(5000,0,881,-1,8791);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            boolean opened=false,rejected=false;
            for(int j=1;j<=10&&(!opened||!rejected);j++){
                var stats=new LinkedHashMap<String,Object>();
                var growth=CouplingGrowthR24Test.scope(c,0,stats).couplings;
                var candidate=growth.propose("I01",j,false,new StatsR27.SplitMix(872),null);
                assertNotNull(candidate);
                var audit=(Map<?,?>)((List<?>)stats.get(CouplingGrowthR24.KEY)).get(0);
                boolean active=OP.equals(candidate.ast.op);
                assertEquals(active,audit.get("partitionStart")!=null);
                if(Boolean.TRUE.equals(audit.get("slateNominated"))){
                    assertTrue(audit.containsKey("trainingVeto"));
                    assertFalse(active);
                    if(audit.get("creditStart")==null){
                        assertTrue(candidate.fitTemperature);rejected=true;
                    }
                }
                if(active){
                    assertNull(audit.get("trainingVeto"));
                    var pair=(List<?>)audit.get("fitVsEqual");
                    int a=(Integer)pair.get(0),b=(Integer)pair.get(1);
                    assertTrue(a-b>Math.sqrt(a+b));
                    assertFalse(candidate.fitTemperature);opened=true;
                }
            }
            assertTrue("no split-eligible fit",opened);
            assertTrue("veto unexercised",rejected);
        }
    }
    @Test public void frozenCalendarAndNextPredictionSurviveReopen(){
        var d=TriplePolicyR24Test.changes(5000,0,881,-1,8791);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var n=make(axes(),new double[]{1.,-.8,.4},d.ordinals[CouplingAxesR24.boundaries(c)[1]]);
            PolicySpecR27 p=SlateChallengeR24.policy(n,1,IdeaFamilyR27.meta("I02","GENERATE",0,871,"test"));
            assertEquals(SlateCreditR24.first(p.ast),d.ordinals[CouplingAxesR24.boundaries(c)[1]]);
            assertEquals(p.fullJson(),PolicySpecR27.parse(p.fullJson()).fullJson());
            assertTrue(BirthGateR27.candidateContract(p).ok);
            assertTrue(FormulaMechanismR24.applicationInput(p));
            assertTrue(new FormulaMechanismR24(p).relation.contains("RANK_PARTITION"));
            assertTrue(FormulaDescriptionR24.read(p.policyHash(),p.fullJson()).recipe.contains("分组校准"));
            var verdict=new BirthGateR27(f,c.split.trainTo).checkCandidate(p);
            assertTrue(verdict.detail,verdict.ok);
            var r=FormulaExecutionR24.evaluate(c,p);
            var m=FormulaExecutionR24.measure(c,p,0,r.trace);
            assertTrue(m.trained());assertTrue(m.scored>0);assertTrue(m.acts>0);
            assertTrue(RepairCompatibilityR30R1.requiresNewParser(p));
            int last=d.size()-1;
            var tr=ReplayEvaluatorR27.run(p,f,d.draws,1.,c.split.selectFrom,d.size());
            assertFalse(tr.skipped[last]);
            try(var fresh=new FeatureCacheR27(d)){
                var next=ReplayEvaluatorR27.predictNext(PolicySpecR27.parse(p.fullJson()),fresh,1.);
                for(int i=0;i<10;i++)assertEquals(tr.lastProbs[i],next[i],0.);
                for(int i=0;i<3;i++)assertEquals(tr.k3[last*3+i],next[i+10],0.);
                assertEquals(tr.act[last]?1.:0.,next[13],0.);
            }
        }
    }
}
