package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import com.ethk3.novaonepro.strategyv2.PolicyAstR27.ScoreInputR31;

/**
 * Joint empirical rank likelihood, learned prequentially on two arbitrary
 * score graphs. Exposures and successes are digit-specific (ten exposures,
 * one success per settled row). Neither coordinate is a number identity.
 * The cells back off to both row and column estimates. Every forecast is
 * normalized before evaluation. Frozen predictions, never refitted ones,
 * determine how much weight each time scale gets on subsequent draws.
 */
final class RankTableR24 {
    static final String OP="rank_table", ABI="R24_JOINT_RANK_POSTERIOR_1";
    static final int BYTES=65536, WORK=2048, WAIT=64;
    private static final int[] SPAN={12,64,320,1600};
    private static final int BANDS=SPAN.length, WIDTH=4, JOINT=WIDTH*WIDTH;
    private static final int CELLS=JOINT+2*WIDTH;
    private static final double[] STEP=new double[BANDS];
    static{
        for(int k=0;k<BANDS;k++)STEP[k]=StrictMath.pow(.5,1.0/SPAN[k]);
    }
    enum Cut { FULL, FROZEN, MARGINALS, NO_ADAPTATION }
    static final class Audit {
        int scored,settled,discarded,delayed,missing,cleared,pending;
        double movement;
        final double[] weights=new double[BANDS];
    }
    private final double[][] n=new double[BANDS][CELLS],hits=new double[BANDS][CELLS];
    private final double[] logCredit=new double[BANDS],weight=new double[BANDS];
    private final double[] x=new double[10],y=new double[10];
    private final int[][] queue=new int[WAIT][10];
    private final double[][] forecast=new double[WAIT][BANDS*10];
    private final int[] active=new int[WAIT];
    private final Cut cut;
    private final Audit audit;
    private final int tp;
    private int waiting;
    private RankTableR24(int target,Cut mode,Audit stats){
        cut=mode;audit=stats;tp=target-1;
        Arrays.fill(weight,1.0/BANDS);
    }
    static boolean present(PolicyAstR27.Node x){
        if(OP.equals(x.op))return true;
        for(var child:x.kids)if(present(child))return true;
        return false;
    }
    /** Zero-based average ranks. Tied inputs never introduce a digit-index preference. */
    static int bucket(double[] row,int j){
        int greater=0,tied=0;
        for(double z:row){
            if(z>row[j])greater++;
            else if(z==row[j])tied++;
        }
        int twice=greater*2+tied-1;
        return twice<2?0:twice<6?1:twice<12?2:3;
    }
    private void gap(){
        if(audit!=null){audit.cleared++;audit.discarded+=waiting;}
        waiting=0;
        for(int k=0;k<BANDS;k++){
            Arrays.fill(n[k],0);Arrays.fill(hits[k],0);
            logCredit[k]=0;weight[k]=1.0/BANDS;
        }
    }
    private void tick(){
        for(int k=0;k<BANDS;k++){
            for(int j=0;j<CELLS;j++){n[k][j]*=STEP[k];hits[k][j]*=STEP[k];}
            logCredit[k]*=.99;
        }
    }
    private static int rowCell(int code){return JOINT+code/WIDTH;}
    private static int colCell(int code){return JOINT+WIDTH+code%WIDTH;}
    private void settle(int index,int truth,int age){
        int[] feature=queue[index];
        for(int k=0;k<BANDS;k++){
            double v=age==1?1:StrictMath.pow(STEP[k],age-1);
            for(int j=0;j<10;j++){
                int code=feature[j],a=rowCell(code),b=colCell(code);
                n[k][code]+=v;n[k][a]+=v;n[k][b]+=v;
                if(j==truth){hits[k][code]+=v;hits[k][a]+=v;hits[k][b]+=v;}
            }
            // Online mixture loss measured on the vector actually emitted.
            double prob=forecast[index][k*10+truth];
            logCredit[k]+=StrictMath.pow(.99,age-1)*StrictMath.log(10*prob);
        }
        if(audit!=null){audit.settled++;if(age!=1)audit.delayed++;}
    }
    private void mature(ReplayDatasetR27 d,int[][] labels,int t){
        int remaining=0;
        long at=d.causal.before(t);
        for(int i=0;i<waiting;i++){
            int prior=active[i],age=t-prior;
            if(age<1||age>WAIT)throw new IllegalStateException("R24_RANK_QUEUE");
            if(d.legacyIdentityR31||d.recordedDrawKnownByR341(prior,at)){
                int truth=labels[prior][tp]-1;
                if(truth<0||truth>=10)throw new IllegalArgumentException("R24_RANK_LABEL");
                settle(prior%WAIT,truth,age);
                LearningStepsR24.observed(t);
            }else if(age<WAIT)active[remaining++]=prior;
            else if(audit!=null)audit.discarded++;
        }
        waiting=remaining;
    }
    private void reweight(){
        double high=Double.NEGATIVE_INFINITY,total=0;
        for(double v:logCredit)high=Math.max(v,high);
        for(double v:logCredit)total+=StrictMath.exp(.5*(v-high));
        for(int k=0;k<BANDS;k++){
            double next=cut==Cut.NO_ADAPTATION?1.0/BANDS:
                    .04/BANDS+.96*StrictMath.exp(.5*(logCredit[k]-high))/total;
            if(audit!=null)audit.movement+=Math.abs(next-weight[k]);
            weight[k]=next;
        }
    }
    private void issue(int t,double[] out){
        int off=10*t,slot=t%WAIT;
        int[] feature=queue[slot];
        double[] saved=forecast[slot];
        for(int j=0;j<10;j++)feature[j]=bucket(x,j)*WIDTH+bucket(y,j);
        reweight();
        Arrays.fill(out,off,off+10,0);
        for(int k=0;k<BANDS;k++){
            int start=k*10;
            double total=0;
            for(int j=0;j<10;j++){
                int z=feature[j],a=rowCell(z),b=colCell(z);
                double pa=(hits[k][a]+2)/(n[k][a]+20);
                double pb=(hits[k][b]+2)/(n[k][b]+20);
                double prior=.5*(pa+pb);
                double prob=cut==Cut.MARGINALS?prior:(hits[k][z]+16*prior)/(n[k][z]+16);
                saved[start+j]=prob;total+=prob;
            }
            for(int j=0;j<10;j++){
                saved[start+j]/=total;
                out[off+j]+=weight[k]*saved[start+j];
            }
        }
        if(cut!=Cut.FROZEN)active[waiting++]=t;
        if(audit!=null)audit.scored++;
    }
    static void fill(ReplayDatasetR27 d,int target,ScoreInputR31 left,ScoreInputR31 right,
                     int[][] labels,int to,double[] out,Cut cut,Audit audit){
        if(target<1||target>10||labels.length<to||to<0||to>d.size()||out.length<10*to||cut==null)
            throw new IllegalArgumentException("R24_RANK_TABLE_DOMAIN");
        RankTableR24 learner=new RankTableR24(target,cut,audit);
        Arrays.fill(out,Double.NaN);
        for(int t=0;t<to;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            if(t>0&&!d.consecutive(t,1))learner.gap();
            learner.tick();
            learner.mature(d,labels,t);
            left.copyRow(t,learner.x);right.copyRow(t,learner.y);
            boolean ok=true;
            for(int j=0;j<10;j++)if(!Double.isFinite(learner.x[j])||!Double.isFinite(learner.y[j]))ok=false;
            if(!ok){if(audit!=null)audit.missing++;continue;}
            learner.issue(t,out);
        }
        if(audit!=null){
            audit.pending=learner.waiting;
            System.arraycopy(learner.weight,0,audit.weights,0,BANDS);
        }
    }
    static void evaluate(FeatureCacheR27 cache,int target,ScoreInputR31 left,ScoreInputR31 right,
                         int[][] labels,int to,double[] out,boolean critical,boolean frozen){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var state=cache.memoryBudgetR31().tryAcquire(OP,kind,BYTES,()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(MemoryBudgetR31.Lease lease=state.lease){
            fill(cache.data,target,left,right,labels,to,out,frozen?Cut.FROZEN:Cut.FULL,null);
        }
    }
}
