package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.SwitchTreeR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public final class SwitchTreeR24Test {
    private static double[] series(ReplayDatasetR27 data,double[] a,double[] b,int[][] labels,
                                   int to,Cut cut,Audit audit){
        double[] v=new double[10*data.size()];
        try(var left=ScopedScoresR31.legacy(a);var right=ScopedScoresR31.legacy(b)){
            fill(data,1,left,right,labels,to,v,cut,audit);
        }
        return v;
    }

    static final class Fixture {
        final double[] a,b;
        final ReplayDatasetR27 d;
        final int[][] y;
        Fixture(int n,int kind){
            d=ReplayDatasetR27.synthetic(n,89411,null);a=new double[n*10];b=a.clone();
            y=new int[n][];
            for(int t=0;t<n;t++){
                var x=t==0?new int[]{1,2,3,4,5,6,7,8,9,10}:d.draws[t-1];
                for(int j=0;j<10;j++){
                    a[10*t+x[j]-1]=9-j;b[10*t+x[j]-1]=j;
                }
                int band=kind==0?t%2:kind==1?(t/160)%2:(t<700?t%2:0);
                int best=band==0?x[0]:x[9];
                var r=y[t]=x.clone();
                if(band!=0){r[9]=x[0];r[0]=best;}
            }
        }
        int correct(Cut cut,Audit audit,int from,int to){
            double[] s=series(d,a,b,y,d.size(),cut,audit);int good=0;
            for(int i=0;i<d.size();i++){
                double sum=0;int winner=0;
                for(int j=0;j<10;j++){
                    assertTrue(Double.isFinite(s[10*i+j])&&s[10*i+j]>=0);
                    sum+=s[10*i+j];
                    if(s[10*i+j]>s[10*i+winner])winner=j;
                }
                assertEquals(1,sum,1e-12);
                if(i>=from&&i<to&&winner+1==y[i][0])good++;
            }
            return good;
        }
    }
    @Test public void recurringFailureNeedsASplitAndCanReturnToOneSource(){
        for(int i=0;i<3;i++){
            var f=new Fixture(1600,i);
            var audit=new Audit();
            int full=f.correct(Cut.FULL,audit,160,1600);
            int flat=f.correct(Cut.NO_SPLITS,null,160,1600);
            int freeze=f.correct(Cut.FROZEN,null,160,1600);
            assertEquals(1599,audit.settled);assertEquals(1,audit.pending);
            String s=Arrays.asList(i,full,flat,freeze,audit.partitioned,audit.returned,audit.changes).toString();
            System.out.println("SYNTHETIC_SWITCH "+s);
            if(i==0){
                assertTrue(s,audit.peakBranch>.9&&audit.partitioned>1200);
                assertTrue(s,full>flat+500&&audit.loss<audit.rootLoss);
            }
            if(i==1)assertTrue(s,full>freeze+420);
            if(i==2)assertTrue(s,audit.returned>0&&audit.started>0);
            assertTrue(s,full>1300);
        }
    }
    @Test public void onlyEarlierSettledReceiptsCanChangeTheNextVector(){
        var f=new Fixture(400,0);
        var d=CausalRowsR24Test.dataset(400,288,130,400);
        var a=new Audit();var s=series(d,f.a,f.b,f.y,400,Cut.FULL,a);
        assertEquals(400,a.scored);assertEquals(398,a.settled);assertEquals(1,a.expired);
        assertEquals(1,a.late);assertEquals(1,a.cleared);assertEquals(1,a.pending);
        int[][] flip=f.y.clone();
        flip[130]=f.y[130].clone();
        int tmp=flip[130][0];flip[130][0]=flip[130][9];flip[130][9]=tmp;
        var perturbed=series(d,f.a,f.b,flip,400,Cut.FULL,null);
        assertArrayEquals(Arrays.copyOf(s,1320),Arrays.copyOf(perturbed,1320),0);
        assertFalse(Arrays.equals(Arrays.copyOfRange(s,1320,1330),Arrays.copyOfRange(perturbed,1320,1330)));
        assertArrayEquals(Arrays.copyOfRange(s,2880,s.length),Arrays.copyOfRange(perturbed,2880,s.length),0);
        double[] prefix=series(d,f.a,f.b,f.y,233,Cut.FULL,null);
        assertArrayEquals(Arrays.copyOf(prefix,2330),Arrays.copyOf(s,2330),0);
        assertTrue(Double.isNaN(prefix[2330]));
        var reversed=series(d,f.b,f.a,f.y,400,Cut.FULL,null);
        assertArrayEquals(s,reversed,1e-12);
        f.a[2401]=Double.NaN;
        assertTrue(Double.isNaN(series(d,f.a,f.b,f.y,400,Cut.FULL,null)[2404]));
    }
    @Test public void editedActionRatePreservesItsClockAndCantCountAsGraphBirth(){
        var base=ScoreCalendarR24.register(PermutationSearchR24.policy(0,1,2,0,0,0));
        var rng=new StatsR27.SplitMix(190);
        int count=0;
        for(int i=0;i<300;i++){
            var q=IdeaI13SelectorOnlyR27.selector(base,rng,null);
            if(ScoreCalendarR24.quantile(q)){
                assertTrue(ScoreCalendarR24.uses(q));count++;
            }
            assertFalse(FormulaIdentityR341.graphChangeR24(base,q));
            assertEquals(new FormulaMechanismR24(base).strategy,new FormulaMechanismR24(q).strategy);
        }
        assertTrue(count>60);
        assertFalse(FormulaIdentityR341.graphChangeR24(base,
                base.withSelector(2,PolicySpecR27.Rule.MARGIN,.02,0,base.meta)));
        assertTrue(FormulaIdentityR341.graphChangeR24(base,
                base.withAst(op(OP,base.ast,leaf("crosscond",3)),base.meta)));
    }
    @Test public void executableLearnerHasDistinctBehaviorCostAndFrozenIdentity(){
        var d=ReplayDatasetR27.synthetic(1000,311,null);
        var p=PermutationSearchR24.policy(0,1,2,0,0,0);
        var q=p.withAst(op(OP,p.ast,leaf("crosscond",3)),p.meta);
        assertEquals(Type.PROB,type(q.ast));
        assertNotEquals(p.policyHash(),q.policyHash());
        assertEquals(q.policyHash(),PolicySpecR27.parse(q.fullJson()).policyHash());
        assertTrue(new FormulaMechanismR24(q).substantive);
        assertTrue(BirthGateR27.candidateContract(q).ok);
        assertTrue(CreationBudgetR31.costUnits(q,d.size())>=WORK*d.size());
        assertTrue(PermutationLearnerR24.present(q.ast));
        assertThrows(IllegalArgumentException.class,()->type(op(OP,p.ast,constant(0))));
        try(var cache=new FeatureCacheR27(d)){
            double[] scores=ReplayEvaluatorR27.scores(q,cache);
            var a=ReplayEvaluatorR27.scores(p,cache);
            var b=ReplayEvaluatorR27.scores(q.withAst(q.ast.kids[1],q.meta),cache);
            double[] fixed=series(d,a,b,d.draws,d.size(),Cut.FULL,null);
            assertArrayEquals(fixed,scores,0);
            assertFalse(Arrays.equals(fixed,series(d,a,b,d.draws,d.size(),Cut.STATIC_MIX,null)));
        }
    }
}
