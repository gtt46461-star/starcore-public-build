package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.EpochFilterR24.N;

/**
 * Target the actual K3 boundary, separately from full-permutation fit.
 * Each source challenges the unmodified allocation on the same ten rows.
 * For d rows with different K3s, let D be the candidate indicator matrix
 * minus the reference. Each row sums to zero. Under a uniform permutation,
 * E <D,Y> = 0 even if all rows compete for the same symbols. Thus
 *   1 + <D,Y> / (1+d)
 * is a strictly positive density ratio on complete assignments. There is
 * one increment per draw, no independence assumption on its ten outcomes.
 * It updates the choice filter only. Never multiply these observations
 * into the assignment posterior (which sees the very same draw).
 */
final class BoardChoiceR24 {
    static final String OP="field_k3_paired",ABI="R24_K3_PAIRED_1";
    static final String NAME="全盘分配与三号码成组对照";
    static final String DETAIL="封存十个位置的候选三号码和分配基准。只在同一位置比较不同组合，汇总整期净改进。按到达时间收取反馈，下一期再选位置和三号码。";
    static final long COST=81920L;
    static final int REF=N-1,OFF=REF*K;
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return OP.equals(BoardPreferenceR24.base(n));
    }
    static final class Receipt {
        final int[] masks=new int[N*K];
        int issued;
    }
    final EpochFilterR24 ledger=new EpochFilterR24();
    final double[] posterior=new double[N],duration=new double[EpochFilterR24.H],credit=new double[N],value=new double[N];
    final int[] changes=new int[REF],won=new int[REF],lost=new int[REF];
    final double[] applied=new double[N];
    int moved,better,worse;
    // source[N-1] here is the complete forecast, which may include a
    // uniform component. Uniform mass never gets an arbitrary tie-broken K3.
    void propose(Ticket q,double[] fields,double[] base,double[] p){
        if(q.choice==null)q.choice=new Receipt();
        var s=q.choice;s.issued=q.issued;
        for(int i=0;i<K;i++){
            s.masks[OFF+i]=top(p,i*K);
            for(int h=0;h<REF;h++)s.masks[h*K+i]=top(fields,h*CELL+i*K);
        }
        ledger.forecast(q.issued,posterior,duration);
        // Preserve the original model in the absence of any positive
        // evidence. Redistribute only posterior mass above the no-change
        // alternative. The coefficients form a convex combination of
        // valid assignment laws; neither row nor column is renormalised.
        double keep=1.;
        for(int h=0;h<REF;h++){
            credit[h]=Math.max(0.,posterior[h]-posterior[REF]);
            keep-=credit[h];
        }
        if(keep< -1.e-12)throw new IllegalStateException("R24_K3_SHARE");
        credit[REF]=Math.max(0.,keep);
        if(keep==1.)return;
        for(int j=0;j<CELL;j++){
            double z=credit[REF]*p[j];
            for(int h=0;h<REF;h++)z+=credit[h]*fields[h*CELL+j];
            p[j]=z;
        }
        // Update disagreement for the actual reweighted prediction.
        // The original scores on q.hidden still belong to the first filter.
        for(int h=0;h<N;h++)base[h]=credit[REF]*base[h]+(h==REF?0.:credit[h]);
    }
    void seal(Ticket q){
        if(q.choice==null||q.choice.issued!=q.issued)throw new IllegalStateException("R24_K3_BIND");
        ledger.register(q.issued);
        for(int h=0;h<N;h++)applied[h]+=credit[h];
    }
    static int diff(int a,int b,int label){return ((a>>>(label-1))&1)-((b>>>(label-1))&1);}
    static double ratio(int[] masks,int offset,int[] y){
        int d=0,gain=0;
        for(int i=0;i<K;i++){
            int a=masks[offset+i],b=masks[OFF+i];
            if(a!=b){d++;gain+=diff(a,b,y[i]);}
        }
        return 1.+gain/(1.+d);
    }
    void reveal(Ticket q,int[] y){
        if(q.choice==null||q.choice.issued!=q.issued)throw new IllegalStateException("R24_K3_REVEAL");
        int[] m=q.choice.masks;
        for(int h=0;h<REF;h++)value[h]=ratio(m,h*K,y);
        value[REF]=1.;
        ledger.reveal(q.issued,value);
        for(int i=0;i<K;i++){
            int b=m[OFF+i];
            for(int h=0;h<REF;h++)if(m[h*K+i]!=b){
                changes[h]++;
                int z=diff(m[h*K+i],b,y[i]);
                if(z>0)won[h]++;else if(z<0)lost[h]++;
            }
            if(q.masks[i]!=b){
                moved++;
                int z=diff(q.masks[i],b,y[i]);
                if(z>0)better++;else if(z<0)worse++;
            }
        }
    }
}
