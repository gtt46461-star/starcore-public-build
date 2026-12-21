package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;
import static com.ethk3.novaonepro.strategyv2.LagPolicyR24.*;

public final class LagPolicyR24Test {
    static final long W=compose(edge(0,1));
    static void swap(int[] a,int i,int j){int v=a[i];a[i]=a[j];a[j]=v;}
    /** Only the joint movement of two disjoint pairs determines which
     * three of six slots can supply the test label. Neither pair alone
     * determines that group. Slot names change with every old assignment.
     * No production rank code, learner or character formula generates it. */
    static ReplayDatasetR27 pairStream(int n,int delay,int turn,int gap,int seed){
        var time=CausalRowsR24Test.dataset(n,gap,-1,n);
        var rng=new Random(seed);
        int[][] draws=new int[n][K];boolean[] flags=new boolean[n];
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int t=0;t<n;t++){
            int[] d=draws[t];
            if(t==0)for(int i=0;i<K;i++)d[i]=i+1;
            else System.arraycopy(draws[t-1],0,d,0,K);
            boolean a=rng.nextBoolean(),b=rng.nextBoolean();
            flags[t]=a^b;
            if(a)swap(d,0,1);if(b)swap(d,2,3);
            int j=t-delay;
            if(j>=0){
                int index=4+rng.nextInt(3)+((flags[j]^(t>=turn))?3:0);
                int label=draws[j][index];int k=4;
                while(d[k]!=label)k++;
                swap(d,4,k);
            }
            for(int k=9;k>5;k--)swap(d,k,5+rng.nextInt(k-4));
            long at=time.openTimeR31[t],known=at+(delay-1)*60000L+500L;
            rows.add(new ReplayDatasetR27.Row(time.issues[t],time.ordinals[t],d.clone(),at,known,
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    static double[] run(ReplayDatasetR27 d,String law,long code,int to,Cut mode,Audit audit){
        var out=new double[d.size()*K];fill(ast(law,code),d,5,d.draws,to,out,mode,audit);return out;
    }
    static int[] results(ReplayDatasetR27 d,double[] raw,int from,int to){
        int hits=0,acts=0,loss=0,worst=0;
        for(int t=from;t<to;t++){
            if(!d.causal.label(t)||Double.isNaN(raw[t*K]))continue;
            int label=d.draws[t][4]-1,count=0;
            for(int k=0;k<K;k++)if(raw[t*K+k]>raw[t*K+label]||raw[t*K+k]==raw[t*K+label]&&k<label)count++;
            acts++;
            if(count<3){hits++;loss=0;}else worst=Math.max(worst,++loss);
        }
        return new int[]{hits,acts,worst};
    }
    static ReplayDatasetR27 changed(ReplayDatasetR27 d,int at,int late,int add){
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int t=0;t<d.size();t++){
            int[] a=d.draws[t].clone();
            if(t>=at)swap(a,2,4);
            rows.add(new ReplayDatasetR27.Row(d.issues[t],d.ordinals[t],a,d.openTimeR31[t],
                    d.knownAtR31[t]+(t==late?60000L*add:0L),
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    @Test public void delayedEvidenceStartsAtItsRealHorizonAndASealedCutoffCannotBeRewritten(){
        int delay=7,n=680,t=310;
        var d=pairStream(n,delay,n,355,227);
        var fork=changed(d,t-delay+1,-1,0);
        for(String law:new String[]{SYMMETRIC,ALTERNATING}){
            var a=new Audit();var raw=run(d,law,W,n,Cut.FULL,a);
            var partial=run(fork,law,W,t+1,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(raw,(t+1)*K),Arrays.copyOf(partial,(t+1)*K),0.);
            for(int i=(t+1)*K;i<partial.length;i++)assertTrue(Double.isNaN(partial[i]));
            assertTrue(a.issued>400);assertEquals(a.issued,a.returned);
            assertEquals(a.maxLag,delay);assertEquals(a.trained,a.late);
            assertEquals(a.queries[2],a.tickets);assertEquals(1,a.cleared);
            assertTrue(a.voided>0&&a.open>0);
            assertTrue(a.samples[0]>0&&a.samples[1]>0&&a.samples[2]==0);
            for(int j=355;j<355+delay;j++)assertTrue(Double.isNaN(raw[j*K]));
            var no=new Audit();run(d,law,W,n,Cut.IMMEDIATE,no);
            assertEquals(0,no.tickets);
            var frozen=new Audit();run(d,law,W,n,Cut.FROZEN,frozen);
            assertEquals(0,frozen.issued);assertEquals(0,frozen.trained);
            var instant=new Audit();run(d,law,W,n,Cut.ON_TIME,instant);
            assertEquals(0,instant.issued);assertEquals(0,instant.trained);
        }
    }
    @Test public void expiryOutOfOrderDisclosureAndNoReuseOfATicketAtWraparound(){
        int n=1600;
        var d=pairStream(n,1,700,-1,6392);
        var late=changed(d,n,131,WAIT+10);
        var original=new Audit();run(d,SYMMETRIC,W,n,Cut.FULL,original);
        var a=new Audit();var x=run(late,SYMMETRIC,W,n,Cut.FULL,a);
        assertEquals(0,original.expired);assertEquals(1,a.expired);
        assertTrue(a.tickets>WAIT&&a.trained>WAIT);
        assertEquals(2,a.maxLag);
        var other=changed(late,131,-1,0);var v=run(other,SYMMETRIC,W,132,Cut.FULL,null);
        assertArrayEquals(Arrays.copyOf(x,132*K),Arrays.copyOf(v,132*K),0.);
        // Arrival at the ring boundary still fails if the original TRAIN
        // cutoff passed first. Slot reuse cannot change its eligibility.
        var sealed=changed(d,n,131,WAIT-1);var excluded=new Audit();
        assertFalse(sealed.causal.label(131));
        run(sealed,SYMMETRIC,W,n,Cut.FULL,excluded);
        assertEquals(1,excluded.expired);assertEquals(0,excluded.late);
        var onEdge=changed(d,n,81,WAIT-1);var b=new Audit();
        assertTrue(onEdge.causal.label(81));
        run(onEdge,SYMMETRIC,W,n,Cut.FULL,b);
        assertEquals(0,b.expired);assertEquals(1,b.late);assertEquals(1,b.open);
    }
    @Test public void typedProgramReplaysExactlyAtTheLivePlaceholderAndChargesItsWork(){
        int n=601;var d=pairStream(n,4,n,-1,312);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<n-1;i++)rows.add(d.rowR31(i));
        rows.add(new ReplayDatasetR27.Row("PLACEHOLDER",d.ordinals[n-1],d.draws[0].clone()));
        var live=ReplayDatasetR27.of(rows);
        // The receipt of the target itself belongs to the future. Its
        // timestamp affects whether it can be *scored*, never the issue.
        // Preserve all clocks and all other receipts up to the cutoff.
        assertFalse(d.causal.label(n-1));
        var settled=changed(d,n,n-1,-3);
        assertTrue(settled.causal.label(n-1));
        try(var f=new FeatureCacheR27(settled);var fc=new FeatureCacheR27(live);
            var c=new EvalContextR27(f,SplitR27.of(settled,null),null)){
            for(String law:new String[]{SYMMETRIC,ALTERNATING}){
                var x=ast(law,compose(edge(0,2),edge(3,1),edge(4,0)));
                var anonymous=new PolicySpecR27(x,5,PolicySpecR27.Rule.SCORE_QUANTILE,0.,.35,1.,false,0.,0.,null);
                assertTrue(PolicyContractR30.violations(anonymous).contains("PROVENANCE_MISSING"));
                var s=anonymous.withMeta(new PolicySpecR27.Meta("I04","TYPED_HORIZON",null,0,143,"lag program test"));
                assertTrue(BirthGateR27.candidateContract(s).ok);
                assertTrue(CreationBudgetR31.costUnits(s,10)>=10L*WORK);
                assertTrue(PermutationLearnerR24.present(s.ast));
                assertEquals(s.policyHash(),PolicySpecR27.parse(s.fullJson()).policyHash());
                assertFalse(new FormulaMechanismR24(s).strategy.isEmpty());
                var tr=c.selectTrace(s,1.);
                var out=ReplayEvaluatorR27.predictNext(s,fc,1.);
                assertFalse(tr.skipped[n-1]);
                var raw=run(d,law,word(x),n,Cut.FULL,null);
                assertArrayEquals(Arrays.copyOfRange(raw,(n-1)*K,n*K),tr.lastProbs,0.);
                assertArrayEquals(tr.lastProbs,Arrays.copyOf(out,K),0.);
                for(int k=0;k<3;k++)assertEquals(tr.k3[3*(n-1)+k],out[10+k],0.);
                assertEquals(tr.act[n-1]?1.:0.,out[13],0.);
            }
        }
    }
    @Test public void sameHorizonConditionalPairRecoveryIsTestedAgainstEveryFirstOrderTerm(){
        int n=2050,delay=7,turn=1040;
        var d=pairStream(n,delay,turn,-1,3663);
        for(String law:new String[]{SYMMETRIC,ALTERNATING}){
            for(Cut cut:new Cut[]{Cut.FULL,Cut.SINGLE,Cut.PAIR_ONLY,Cut.NO_LOCAL,Cut.NO_FACTOR}){
                var a=new Audit();var x=run(d,law,W,n,cut,a);
                var pre=results(d,x,540,turn);var post=results(d,x,n-500,n);
                System.out.println("R24_SYNTHETIC_PAIR "+law+" "+cut+" "+Arrays.toString(pre)+" "+
                        Arrays.toString(post)+" switched="+a.moved+" retired="+a.retired);
                assertTrue(a.interactions>1200);
                if(cut==Cut.FULL)assertTrue(pre[1]>470&&post[1]>470);
                if(law.equals(SYMMETRIC)){
                    if(cut==Cut.SINGLE)assertTrue(pre[0]<320&&post[0]<320);
                    if(cut==Cut.FULL||cut==Cut.PAIR_ONLY)
                        assertTrue(pre[0]>400&&post[0]>400);
                }
            }
        }
    }
}
