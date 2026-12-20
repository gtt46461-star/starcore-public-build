package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/**
 * Learn from the three counterfactual rankings that were actually available
 * before each result. All of them, including holds, are scored against the
 * SAME outcome. No resubmission or settlement is made by this learner.
 *
 * Grade a substitution by paired exclusive wins. Estimate top-three
 * probability separately from relative rank, with shrinkage toward 3/10.
 * Reliability partitions compete by their out-of-sample binary log score.
 */
final class PairedClockR24 {
    static final String OP="credit_rank", ABI="R24_PAIRED_CLOCK_1";
    static final int BYTES=128*1024,WORK=2048;
    private static final int ARMS=3,K=10,LEVELS=3,CONTEXTS=20;
    private static final int[] HALF={18,108,648,3888};
    private static final int H=HALF.length,TRACKS=LEVELS*H;
    static final class Stamp {
        final int[] masks=new int[ARMS],path=new int[LEVELS];
        final double[] predicted=new double[TRACKS*ARMS];
        int selected;
    }
    static final class Audit {
        int observed,issued,changed,both,plus,minus;
        double mass,reference;
    }
    private final int[] time=new int[CONTEXTS];
    private final double[] weights=new double[TRACKS],age=new double[H];
    private final double[] seen=new double[CONTEXTS*H],won=new double[CONTEXTS*H*ARMS],
            distinct=new double[CONTEXTS*H*ARMS];
    private final double[] scores=new double[ARMS*K],posterior=new double[ARMS],error=new double[ARMS];
    private final int[] order=new int[K];
    private final Audit audit;
    PairedClockR24(Audit a){audit=a;clear();}
    void clear(){
        Arrays.fill(time,-1);Arrays.fill(weights,1./TRACKS);
        Arrays.fill(seen,0);Arrays.fill(won,0);Arrays.fill(distinct,0);
    }
    private void advance(int context,int now){
        int old=time[context];time[context]=now;
        if(now==old||old<0)return;
        if(now<old)throw new IllegalStateException("R24_CREDIT_CLOCK");
        for(int h=0;h<H;h++){
            double retain=StrictMath.pow(.5,(double)(now-old)/HALF[h]);
            int index=context*H+h;
            seen[index]*=retain;
            for(int k=0;k<ARMS;k++){
                int slot=index*ARMS+k;
                won[slot]*=retain;distinct[slot]*=retain;
            }
        }
    }
    private static double mass(int mask,double[] p,int offset){
        double sum=0;
        for(int j=0;j<K;j++)if((mask&(1<<j))!=0)sum+=p[j+offset];
        return sum;
    }
    private void ranks(Stamp f,double[] raw,double[] mix,int perGroup,double[] pooled,int row){
        System.arraycopy(pooled,row,scores,0,K);
        for(int arm=1;arm<ARMS;arm++){
            int start=(arm-1)*perGroup,end=start+perGroup;
            double total=0;
            Arrays.fill(scores,K*arm,K*arm+K,0);
            for(int k=start;k<end;k++){
                total+=mix[k];
                for(int j=0;j<K;j++)scores[arm*K+j]+=mix[k]*raw[k*K+j];
            }
            for(int j=0;j<K;j++)scores[arm*K+j]/=total;
        }
        for(int arm=0;arm<ARMS;arm++){
            int start=arm*K;
            for(int j=0;j<K;j++){
                int u=Math.min(3,j);
                while(u>0&&scores[start+j]>scores[start+order[u-1]]){
                    if(u<3)order[u]=order[u-1];
                    u--;
                }
                if(u<3)order[u]=j;
            }
            f.masks[arm]=(1<<order[0])|(1<<order[1])|(1<<order[2]);
        }
    }
    private void estimate(int t,Stamp ticket){
        Arrays.fill(posterior,0);Arrays.fill(error,0);
        for(int level=0;level<LEVELS;level++){
            int id=ticket.path[level];advance(id,t);
            for(int h=0;h<H;h++){
                int tracker=level*H+h,row=id*H+h;
                double denominator=seen[row]+60;
                for(int k=0;k<ARMS;k++){
                    int index=row*ARMS+k;
                    double p=(won[index]+18)/denominator;
                    ticket.predicted[tracker*ARMS+k]=p;
                    posterior[k]+=weights[tracker]*p;
                    error[k]+=weights[tracker]*StrictMath.sqrt(1+distinct[index])/denominator;
                }
            }
        }
    }
    void decide(Stamp f,ReplayDatasetR27 d,int t,double[] raw,double[] mix,int perGroup,double[] pooled){
        int row=t*K;
        ranks(f,raw,mix,perGroup,pooled,row);
        int clock=d.causal.consecutive(t,12)?0:d.causal.consecutive(t,1)?1:2;
        double start=mass(f.masks[0],scores,0);
        int overlap=Integer.bitCount(f.masks[1]&f.masks[2]);
        int strength=start<.31?0:start<.33?1:start<.40?2:3;
        f.path[0]=0;f.path[1]=1+clock;f.path[2]=4+4*overlap+strength;
        estimate(t,f);
        int chosen=0;double best=0;
        for(int arm=1;arm<ARMS;arm++){
            if(f.masks[arm]==f.masks[0])continue;
            double gain=posterior[arm]-posterior[0]-error[arm];
            if(gain>best){best=gain;chosen=arm;}
        }
        f.selected=chosen;
        int base=K*chosen,mask=f.masks[chosen];
        double initial=mass(mask,scores,base);
        // A distribution's largest three entries sum to at least 3/10.
        // Shrink back to the base rate when no lift has been earned.
        // Do not claim that a confidence floor constitutes permission.
        double desired=Math.min(.999999,Math.max(.30,posterior[chosen]));
        if(initial<=.30+1.e-12)desired=.30;
        if(desired<=initial){
            double retain=initial<=.30+1.e-12?0:Math.max(.000001,(desired-.30)/(initial-.30));
            for(int j=0;j<K;j++)pooled[row+j]=.1+retain*(scores[base+j]-.1);
        }else{
            double selected=desired/initial,other=(1-desired)/(1-initial);
            for(int j=0;j<K;j++)pooled[row+j]=scores[base+j]*((mask&(1<<j))==0?other:selected);
        }
        if(audit!=null){
            audit.issued++;audit.reference+=start;audit.mass+=mass(mask,pooled,row);
            if(chosen!=0)audit.changed++;
        }
    }
    void settle(Stamp f,int label,int issued,int now){
        if(now<=issued)throw new IllegalStateException("R24_CREDIT_CURRENT_DRAW");
        int bit=1<<label;boolean base=(f.masks[0]&bit)!=0;
        if(audit!=null){
            audit.observed++;
            if(f.selected!=0){
                boolean own=(f.masks[f.selected]&bit)!=0;
                if(own&&!base)audit.plus++;
                if(!own&&base)audit.minus++;
                if(own&&base)audit.both++;
            }
        }
        double total=0;
        for(int h=0;h<H;h++)age[h]=StrictMath.pow(.5,(double)(now-issued-1)/HALF[h]);
        for(int level=0;level<LEVELS;level++){
            int id=f.path[level];advance(id,now);
            for(int h=0;h<H;h++){
                int row=id*H+h,tracker=level*H+h;
                double score=0;
                seen[row]+=age[h];
                for(int k=0;k<ARMS;k++){
                    int index=row*ARMS+k;
                    boolean good=(f.masks[k]&bit)!=0;
                    double p=f.predicted[tracker*ARMS+k];
                    if(good)won[index]+=age[h];
                    if(base!=good)distinct[index]+=age[h];
                    score+=StrictMath.log(good?p:1-p);
                }
                // The three sets overlap. One issue supplies a single
                // average log score, not three independent trials.
                weights[tracker]*=StrictMath.exp(age[1]*score/ARMS);
                total+=weights[tracker];
            }
        }
        for(int i=0;i<TRACKS;i++)weights[i]=.99*weights[i]/total+.01/TRACKS;
    }
}
