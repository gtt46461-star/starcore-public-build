package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ReceiptMatrixR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public final class ReceiptMatrixR24Test {
    static final String[] KINDS={TRANSITION,ORBIT};
    static ReplayDatasetR27 mixed(int length,int gap,int shift,int seed){
        var d=CausalRowsR24Test.dataset(length,gap,-1,length);
        var raw=ReplayDatasetR27.synthetic(length,seed,null);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int t=0;t<length;t++){
            long open=d.openTimeR31[t];
            int delay=t%13==3?171:t%7==2?4:t%6==0?2:0;
            long arrival=open+delay*60000L+55000;
            int[] x=raw.draws[t].clone();
            if(t==shift){int k=x[0];x[0]=x[1];x[1]=k;}
            rows.add(new ReplayDatasetR27.Row(d.issues[t],d.ordinals[t],x,open,arrival,
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    static double[] replay(ReplayDatasetR27 d,String kind,Cut mode,int end,Audit counts){
        double[] out=new double[10*d.size()];
        fill(d,kind,1,2,d.draws,end,out,mode,counts);
        return out;
    }
    static int[] slow(ReplayDatasetR27 d,boolean orbit,int until){
        int[] seen=new int[LAGS];
        // Independent O(N*L) enumeration by edge, with its last possible
        // cutoff inside each true contiguous segment.
        int last=until-1;
        for(int t=last;t>=0;t--){
            if(t+1<until&&!d.consecutive(t+1,1))last=t;
            if(t==last)continue;
            long stop=d.causal.before(last);
            if(!d.recordedDrawKnownByR341(t,stop))continue;
            for(int delta=1;delta<=LAGS;delta++){
                if(!d.consecutive(t,delta+(orbit?1:0)))continue;
                if(!d.recordedDrawKnownByR341(t-delta,stop))continue;
                if(orbit&&!d.recordedDrawKnownByR341(t-delta-1,stop))continue;
                seen[delta-1]++;
            }
        }
        return seen;
    }
    @Test public void exactEdgesWithOutOfOrderArrivalsAndNoCreditForExpiredForecasts(){
        var d=mixed(1200,673,-1,8186);
        for(String kind:KINDS){
            Audit all=new Audit();
            var out=replay(d,kind,Cut.FULL,d.size(),all);
            assertArrayEquals(slow(d,ORBIT.equals(kind),d.size()),all.samples);
            assertEquals(1,all.cleared);assertTrue(all.scored>760&&all.settled<all.scored);
            assertTrue(all.late>0&&all.backfilled>0&&all.expired>0&&all.issued[1]>0);
            assertEquals(d.size(),all.scored+all.missing);
            assertTrue(all.settled+all.expired<=all.scored);
            assertTrue(Double.isNaN(out[6730]));
            Audit only=new Audit();replay(d,kind,Cut.ON_TIME_ONLY,d.size(),only);
            assertTrue(only.learned<all.learned);assertEquals(0,only.late);assertEquals(0,only.backfilled);
            var first=new Audit();replay(d,kind,Cut.FIRST_LAG,d.size(),first);
            assertEquals(all.samples[0],first.learned);assertTrue(first.scored<all.scored);
            for(int t=0;t<d.size();t++){
                if(Double.isNaN(out[10*t]))continue;
                double sum=0;
                for(int j=0;j<10;j++){assertTrue(out[10*t+j]>0);sum+=out[10*t+j];}
                assertEquals(1,sum,1.e-12);
            }
        }
    }
    @Test public void lateChangeFirstAppearsAfterRealCutoffAndCannotCrossAGap(){
        int changed=13*14+3;
        var d=mixed(1200,673,-1,341);var other=mixed(1200,673,changed,341);
        int first=changed+172;
        assertTrue(d.recordedDrawKnownByR341(changed,d.causal.before(first)));
        assertFalse(d.recordedDrawKnownByR341(changed,d.causal.before(first-1)));
        for(String kind:KINDS){
            var a=replay(d,kind,Cut.FULL,d.size(),null);
            var b=replay(other,kind,Cut.FULL,d.size(),null);
            assertArrayEquals(Arrays.copyOf(a,10*first),Arrays.copyOf(b,10*first),0);
            assertFalse(Arrays.equals(Arrays.copyOf(a,6730),Arrays.copyOf(b,6730)));
            assertArrayEquals(Arrays.copyOfRange(a,6730,a.length),Arrays.copyOfRange(b,6730,b.length),0);
            var prefix=new Audit();
            double[] cut=replay(d,kind,Cut.FULL,first+7,prefix);
            assertArrayEquals(slow(d,ORBIT.equals(kind),first+7),prefix.samples);
            assertArrayEquals(Arrays.copyOf(a,10*(first+7)),Arrays.copyOf(cut,10*(first+7)),0);
            assertTrue(Double.isNaN(cut[10*(first+7)]));
        }
    }
    @Test public void realAstUsesEachMatrixAndNeverAFullCacheForATruncatedReplay(){
        var d=mixed(800,-1,-1,300);
        var p=SwitchStudyR24Test.seed(2).spec;
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            for(String kind:KINDS){
                Node n=leaf(kind,2);
                var q=p.withAst(n,p.meta);
                assertTrue(BirthGateR27.candidateContract(q).ok);
                assertFalse(BirthGateR27.candidateContract(q.withAst(leaf(kind,11),p.meta)).ok);
                assertEquals(q.policyHash(),PolicySpecR27.parse(q.fullJson()).policyHash());
                assertTrue(CreationBudgetR31.costUnits(q,1)>WORK);
                assertTrue(PermutationLearnerR24.present(n));
                assertEquals(kind.equals(TRANSITION),
                        new FormulaMechanismR24(p).strategy.equals(new FormulaMechanismR24(q).strategy));
                var a=replay(d,kind,Cut.FULL,d.size(),null);
                assertArrayEquals(a,ReplayEvaluatorR27.scores(q,cache),0);
                try(var s=c.borrowScoresR24(q,380)){
                    for(int i=0;i<3800;i++)assertEquals(a[i],s.at(i),0);
                    assertTrue(Double.isNaN(s.at(3800)));
                }
                assertFalse(Arrays.equals(a,replay(d,kind,Cut.ONE_SCALE,d.size(),null)));
                assertFalse(Arrays.equals(a,replay(d,kind,Cut.FROZEN,d.size(),null)));
            }
        }
    }
    @Test public void permutationRelabellingCommutesWithTheLearnedOrbit(){
        var d=mixed(1200,673,-1,1802);int[][] y=new int[d.size()][10];
        for(int i=0;i<d.size();i++)for(int k=0;k<10;k++)y[i][k]=11-d.draws[i][k];
        var original=replay(d,ORBIT,Cut.FULL,d.size(),null);
        var permuted=replay(d.withDraws(y),ORBIT,Cut.FULL,d.size(),null);
        for(int i=0;i<d.size();i++)for(int j=0;j<10;j++)
            assertEquals(original[10*i+j],permuted[10*i+9-j],1.e-14);
    }
}
