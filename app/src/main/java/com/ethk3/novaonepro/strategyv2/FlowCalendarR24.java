package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PositionFlowR24.K;
import static com.ethk3.novaonepro.strategyv2.FlowLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.FlowPolicyR24.Cut;

/** Conditional decision comparisons. All four actions preview the SAME
 * preceding calendar. Only the chosen, immutable probability vector
 * advances that calendar. This class never owns a formal decision.
 */
final class FlowCalendarR24 {
    private final ScoreCalendarR24 calendar=new ScoreCalendarR24();
    private final boolean timed;
    private final double criterion;
    private final double[] ring=new double[ReplayEvaluatorR27.QUANTILE_WINDOW];
    private int head,count;
    private final int[] order=new int[K],trial=new int[K],check=new int[K];
    private final double[] rank=new double[K],time=new double[K];
    private final double[] flat=new double[K];
    final FlowLedgerR24 ledger;
    int observed,activated,held,shifted;
    FlowCalendarR24(boolean score,double threshold,Cut mode){
        timed=score;criterion=threshold;
        ledger=new FlowLedgerR24(mode!=Cut.EXPANDING,mode!=Cut.NO_CONDITION);
        Arrays.fill(flat,.1);
    }
    void clear(){ledger.clear();}
    void begin(ReplayDatasetR27 d,int row){
        if(d.causal.reset(row)&&!d.consecutive(row,1)){
            calendar.clear();head=count=0;Arrays.fill(ring,0.);
        }
    }
    private int proposal(Frame f,int arm,long issue,double[] p){
        ReplayEvaluatorR27.top3(p,check);
        int mask=(1<<check[0])|(1<<check[1])|(1<<check[2]);
        double mass=p[check[0]]+p[check[1]]+p[check[2]];
        f.mass[arm]=timed?Math.min(1.,mass):mass;
        boolean act=timed?calendar.preview(issue,f.mass[arm],ring,head,count,criterion)
                :mass-StatsR27.BASE>=criterion;
        f.decision[arm]=act?mask:0;
        return mask;
    }
    void decide(Frame f,FlowProofR24.Frame q,double[] x,long issue,Cut mode){
        double[] original=q.neutral?flat:q.source;
        FlowProofR24.sort(original,order);FlowProofR24.sort(q.published,trial);
        for(int i=0;i<K;i++){
            rank[trial[i]]=original[order[i]];
            time[order[i]]=q.published[trial[i]];
        }
        // The deployed tie breaker can assign a boundary bin to a
        // different digit. A time-only trial must preserve all K3.
        ReplayEvaluatorR27.top3(time,check);
        if(check[0]!=order[0]||check[1]!=order[1]||check[2]!=order[2])
            System.arraycopy(original,0,time,0,K);
        f.reference=proposal(f,SOURCE,issue,original);
        f.exchange=proposal(f,RANK,issue,rank);
        proposal(f,TIME,issue,time);
        proposal(f,BOTH,issue,q.published);
        if(f.mass[SOURCE]!=f.mass[RANK])throw new IllegalStateException("R24_FLOW_EXPOSURE");
        int choice=ledger.select(f,x,mode!=Cut.TIME,mode!=Cut.ORDER);
        if(mode==Cut.NO_LEDGER||mode==Cut.TRIAL_ORDER||mode==Cut.TRIAL_TIME){
            int alternative=mode==Cut.TRIAL_ORDER?RANK:mode==Cut.TRIAL_TIME?TIME:BOTH;
            ledger.chosen[choice]--;ledger.chosen[alternative]++;
            if(choice==SOURCE)ledger.changes++;
            choice=f.choice=alternative;
        }
        double[] readout=choice==SOURCE?original:choice==RANK?rank:choice==TIME?time:q.published;
        if(choice!=BOTH)System.arraycopy(readout,0,q.published,0,K);
        q.issued=proposal(f,choice,issue,q.published);
        if(f.decision[SOURCE]==0&&f.decision[choice]!=0)activated++;
        if(f.decision[SOURCE]!=0&&f.decision[choice]==0)held++;
        if(f.reference!=q.issued)shifted++;
        observed++;
        if(timed){
            boolean accepted=calendar.decide(issue,f.mass[choice],ring,head,count,criterion);
            if(accepted!=(f.decision[choice]!=0))throw new IllegalStateException("R24_FLOW_COUNTERFACTUAL");
            ring[head]=f.mass[choice];head=(head+1)%ring.length;count=Math.min(ring.length,count+1);
        }
    }
}
