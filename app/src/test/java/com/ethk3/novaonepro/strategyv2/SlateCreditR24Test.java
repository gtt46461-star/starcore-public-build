package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static org.junit.Assert.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.SlateCreditR24.*;

public final class SlateCreditR24Test {
    static Node[] axes(){
        return new Node[]{op("zscore",leaf(ReceiptMatrixR24.TRANSITION,2)),
                op("zscore",leaf(ReceiptMatrixR24.ORBIT,3)),op("zscore",leaf(ReceiptStreamR24.PATH,4))};
    }
    @Test public void changingMembershipConservesBothOrdersAndRejectsUnusableGraphs(){
        Random r=new Random(101);
        var p=new Partition();var x=new double[3][10];
        var beta=new double[]{1.,-.8,.4};boolean[] seen=new boolean[4];
        for(int i=0;i<1500;i++){
            for(var v:x)for(int j=0;j<K;j++)v[j]=r.nextGaussian();
            assertTrue(p.form(x,beta,0,0));
            int a=0,b=0;
            for(int q:p.code){a|=1<<(q/10);b|=1<<(q%10);}
            assertEquals(1023,a);assertEquals(a,b);
            assertEquals(3,Integer.bitCount(p.left));assertEquals(3,Integer.bitCount(p.right));
            assertTrue(p.path()>=0&&p.path()<96);seen[p.common]=true;
        }
        assertArrayEquals(new boolean[]{true,true,true,true},seen);
        var node=make(axes(),beta,3621081L);
        assertEquals(3621081L,first(node));assertEquals(Type.PROB,type(node));assertNull(rangeAndCausality(node));
        var dup=axes();dup[2]=op("zscore",leaf(ReceiptStreamR24.PATH,3));
        assertNotNull(invalid(make(dup,beta,200)));
        assertNotNull(invalid(make(axes(),new double[3],200)));
        assertThrows(IllegalArgumentException.class,()->make(axes(),beta,-1));
        Node[] kids=node.kids.clone();kids[8]=constant(.1);
        assertThrows(IllegalArgumentException.class,()->type(op(OP,kids)));
    }
    static double[] run(ReplayDatasetR27 d,int[][] y,int first,Cut cut,Audit audit){
        double[][] data=new double[3][K*d.size()];
        for(int i=0;i<d.size();i++)for(int j=0;j<K;j++){
            data[0][K*i+j]=4.5-j;
            data[1][K*i+j]=data[2][K*i+j]=j-4.5;
        }
        var out=new double[K*d.size()];
        var n=make(axes(),new double[]{1.,0.,0.},d.ordinals[first]);
        try(var a=ScopedScoresR31.legacy(data[0]);var b=ScopedScoresR31.legacy(data[1]);var c=ScopedScoresR31.legacy(data[2])){
            new Stream(n,d,1,y,d.size(),cut,audit).run(new ScopedScoresR31[]{a,b,c},d.size(),out);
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
    @Test public void disagreementLearnsAndReversesFromClosedResultsOnly(){
        var d=ReplayDatasetR27.synthetic(1000,3,null);int[][] y=labels(d,480);
        var a=new Audit();
        var p=run(d,y,100,Cut.FULL,a);
        assertEquals(900,a.issued);assertEquals(899,a.settled);
        assertEquals(380,a.helped);assertEquals(519,a.harmed);
        assertTrue(a.motion>0.&&a.contexts>1&&a.shifted>0);
        for(int i=0;i<101*K;i++)assertTrue(Double.isNaN(p[i]));
        assertTrue(contrast(p,470)>0.);assertTrue(contrast(p,900)<0.);
        var frozen=run(d,y,100,Cut.FROZEN,null);
        assertEquals(0.,contrast(frozen,900),1.e-13);
        assertEquals(0.,contrast(frozen,470),1.e-13);
        int[][] z=labels(d,0);
        for(int i=100;i<d.size();i++)z[i]=y[i];
        assertArrayEquals(p,run(d,z,100,Cut.FULL,null),0.);
    }
    @Test public void anAnswerArrivingAtTheDeadlineCannotRewritePriorComparisons(){
        var d=ReceiptStreamR24Test.stream(52,124);var y=labels(d,105);var z=labels(d,105);
        int u=z[52][0];z[52][0]=z[52][7];z[52][7]=u;
        var audit=new Audit();
        var p=run(d,y,21,Cut.FULL,audit);var q=run(d,z,21,Cut.FULL,null);
        assertEquals(1,audit.late);
        assertArrayEquals(Arrays.copyOf(p,124*K),Arrays.copyOf(q,124*K),0.);
        assertNotEquals(contrast(p,124),contrast(q,124),1.e-12);
        assertArrayEquals(Arrays.copyOfRange(p,195*K,p.length),Arrays.copyOfRange(q,195*K,q.length),0.);
    }
    @Test public void evidenceMustSurviveTheTradingClockAndBothTimeBlocks(){
        var a=new ReplayEvaluatorR27.Trace(80,0,80,1,1.);
        var b=new ReplayEvaluatorR27.Trace(80,0,80,1,1.);
        for(int example=0;example<5;example++){
            var pair=new SlateChallengeR24.Pair();
            for(int i=0;i<80;i++){
                a.skipped[i]=b.skipped[i]=false;a.pActual[i]=example==1?.08:.13;b.pActual[i]=.10;
                a.act[i]=example==2?i%10>=5:i%2==0;b.act[i]=i%2==0;
                a.hit[i]=(byte)(i%10<(example==3?(i>=40?1:9):5)?1:0);
                b.hit[i]=(byte)(i%10<3?1:0);
                if(example==4&&i>15)a.skipped[i]=true;
                pair.add(a,b,i,i>=40);
            }
            assertEquals(pair.audit().toString(),example==0,pair.accepts());
        }
    }
    @Test public void realGenerationNominatesButCannotAutomaticallyReplaceTheParent(){
        var d=TriplePolicyR24Test.changes(5000,0,881,-1,8791);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var ic=CouplingGrowthR24Test.scope(c,0,stats);
            var family=new IdeaI02GapCycleR27();
            var random=new StatsR27.SplitMix(871);
            boolean examined=false;
            for(int k=0;k<10&&!examined;k++){
                var next=family.propose(random,ic);
                for(Object value:(List<?>)stats.get(CouplingGrowthR24.KEY)){
                    Map<?,?> trial=(Map<?,?>)value;
                    if(!trial.containsKey("trainingVeto"))continue;
                    var checks=(List<?>)trial.get("trainingVeto");
                    assertEquals(2,checks.size());
                    boolean kept=true;
                    for(Object proof:checks)kept&=Boolean.TRUE.equals(((Map<?,?>)proof).get("kept"));
                    assertEquals(kept,OP.equals(next.ast.op));
                    assertEquals(kept,trial.get("creditStart")!=null);
                    assertEquals(!kept,next.fitTemperature);
                    examined=true;
                }
            }
            assertTrue(examined);
        }
    }
    @Test public void frozenCalendarAndNextPredictionSurviveReopen(){
        var d=TriplePolicyR24Test.changes(5000,0,881,-1,8791);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var n=make(axes(),new double[]{1.,-.8,.4},d.ordinals[CouplingAxesR24.boundaries(c)[1]]);
            PolicySpecR27 p=SlateChallengeR24.policy(n,1,IdeaFamilyR27.meta("I02","GENERATE",0,871,"test"));
            assertEquals(first(p.ast),d.ordinals[CouplingAxesR24.boundaries(c)[1]]);
            assertEquals(p.fullJson(),PolicySpecR27.parse(p.fullJson()).fullJson());
            assertTrue(BirthGateR27.candidateContract(p).ok);
            assertTrue(FormulaMechanismR24.applicationInput(p));
            assertTrue(new FormulaMechanismR24(p).relation.contains("SLATE_DISAGREEMENT"));
            assertTrue(FormulaDescriptionR24.read(p.policyHash(),p.fullJson()).recipe.contains("前三名分歧"));
            assertTrue(new BirthGateR27(f,c.split.trainTo).checkCandidate(p).ok);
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
