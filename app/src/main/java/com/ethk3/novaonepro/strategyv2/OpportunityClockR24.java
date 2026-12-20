package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import com.ethk3.novaonepro.AppConfig;

/**
 * Separate what to rank from when to use it. Four counterfactuals share
 * one past score clock. Only the chosen distribution advances that clock.
 * A returned label grades all four frozen choices at once even if the
 * published choice was to wait. These are shadow calculations inside an
 * expression; they never insert a ticket, access a wallet or book a trade.
 */
final class OpportunityClockR24 {
    static final String OP="opportunity_rank",ABI="R24_CAUSAL_OPPORTUNITY_1";
    static final int BYTES=96*1024,WORK=2048;
    static final double RATE=.30;
    private static final int K=10,ARMS=4,MODES=3;
    private static final int[] HALF={36,216,1296,7776};
    private static final int H=HALF.length;
    // Units of one hit minus one miss. Holds have zero payoff.
    private static final double BREAK=AppConfig.MISS_LOSS/(AppConfig.WIN_NET_PROFIT+AppConfig.MISS_LOSS);
    static final class Prediction {
        final double[] confidence=new double[ARMS],distribution=new double[ARMS*K];
        final boolean[] acts=new boolean[ARMS],valid=new boolean[ARMS];
        final int[] masks=new int[ARMS];
        int situation,selected,row=-1;
    }
    static final class Audit {
        final int[] sampled=new int[ARMS],used=new int[ARMS];
        int settled,scored,gated,epochs;
        int act,referenceAct,hits,referenceHits,saved,lost;
        long timeTenths;
    }
    private final double[][] raw=new double[ARMS][K];
    private final int[][] rank=new int[ARMS][K];
    private final double[] logits=new double[K],p=new double[K];
    private final double[] ring=new double[ReplayEvaluatorR27.QUANTILE_WINDOW];
    private int head,size;
    private final ScoreCalendarR24 calendar=new ScoreCalendarR24();
    private final Audit audit;
    private static final class Track{
        // Paired gain and magnitude for the changes that actually
        // disagree. Long runs of identical decisions cannot buy support.
        final double[] delta=new double[ARMS*H],variation=new double[ARMS*H],
                trials=new double[ARMS*H],calibration=new double[ARMS*H];
        int at=-1;
        void clear(){
            Arrays.fill(delta,0);Arrays.fill(variation,0);Arrays.fill(trials,0);Arrays.fill(calibration,0);
            at=-1;
        }
        void advance(int t){
            if(at==t)return;
            if(at>t)throw new IllegalStateException("R24_CLOCK_ORDER");
            if(at>=0)for(int h=0;h<H;h++){
                double r=StrictMath.pow(.5,(t-at)/(double)HALF[h]);
                for(int k=1;k<ARMS;k++){
                    int i=k*H+h;
                    delta[i]*=r;variation[i]*=r*r;trials[i]*=r;calibration[i]*=r;
                }
            }
            at=t;
        }
        void see(int k,double gain,double proper,boolean difference,int lag){
            for(int h=0;h<H;h++){
                int i=k*H+h;
                double w=StrictMath.pow(.5,lag/(double)HALF[h]);
                delta[i]+=w*gain;variation[i]+=w*w*gain*gain;
                if(difference)trials[i]+=w;
                calibration[i]+=w*proper;
            }
        }
        double merit(int k){
            // No claim of test significance. Require positive long and
            // medium evidence against the unchanged ranking, no material
            // recent reversal, and no loss of calibration over the long run.
            int i=k*H;
            if(delta[i]<-StrictMath.sqrt(1+variation[i])||delta[i+1]<0||calibration[i+3]<-1e-10)return 0;
            double score=Double.POSITIVE_INFINITY;
            for(int h=2;h<H;h++){
                double floor=delta[i+h]-StrictMath.sqrt(1+variation[i+h]);
                if(floor<=0||trials[i+h]<6)return 0;
                score=Math.min(score,floor/(trials[i+h]+12));
            }
            return score;
        }
    }
    private final Track[] history=new Track[MODES+1];
    OpportunityClockR24(Audit a){
        audit=a;
        Arrays.setAll(history,i->new Track());
    }
    void clear(){
        for(Track t:history)t.clear();
        head=size=0;Arrays.fill(ring,0);calendar.clear();
        if(audit!=null)audit.epochs++;
    }
    private void read(Prediction f,long issue,int k){
        // Reproduce the root readout (native log posterior, unit scale,
        // no external digit bias) including tie-breaking and rounding.
        for(int j=0;j<K;j++)logits[j]=StrictMath.log(raw[k][j]);
        ReplayEvaluatorR27.softmax(logits,1,null,p);
        System.arraycopy(p,0,f.distribution,k*K,K);
        int[] order=rank[k];ReplayEvaluatorR27.top3(p,order);
        f.masks[k]=(1<<order[0])|(1<<order[1])|(1<<order[2]);
        double confidence=f.confidence[k]=Math.min(1,p[order[0]]+p[order[1]]+p[order[2]]);
        f.acts[k]=calendar.preview(issue,confidence,ring,head,size,RATE);
        // Complete the ordering of the omitted slots for the two
        // permutations that change only one of the competing factors.
        for(int j=3;j<K;j++){
            int w=j;
            for(int i=j+1;i<K;i++){
                int a=order[i],b=order[w];
                if(p[a]>p[b]||p[a]==p[b]&&a<b)w=i;
            }
            int v=order[w];order[w]=order[j];order[j]=v;
        }
    }
    void decide(Prediction f,ReplayDatasetR27 d,int t,int situation,double[] incumbent,double[] proposal){
        long issue=d.ordinals[t];int start=t*K;
        f.situation=situation;f.row=t;
        System.arraycopy(incumbent,0,raw[0],0,K);
        System.arraycopy(proposal,start,raw[3],0,K);
        read(f,issue,0);read(f,issue,3);
        for(int j=0;j<K;j++){
            raw[1][rank[3][j]]=raw[0][rank[0][j]];
            raw[2][rank[0][j]]=raw[3][rank[3][j]];
        }
        read(f,issue,1);read(f,issue,2);
        Track global=history[MODES],local=history[situation];
        global.advance(t);local.advance(t);
        Arrays.fill(f.valid,false);
        int winner=0;double best=0;
        for(int k=1;k<ARMS;k++){
            // Do not claim a pure switch when a tie also changed
            // the target mask, or when a rounding tie moved the action.
            int mask=(k&1)==0?0:3,clock=(k&2)==0?0:3;
            if(f.masks[k]!=f.masks[mask]||f.acts[k]!=f.acts[clock])continue;
            boolean timing=f.acts[k]!=f.acts[0];
            // A permutation of equal masses may change the final bit
            // of the softmax normalizer. Never learn a timing switch
            // from that rounding difference at the quantile boundary.
            if(timing&&Math.abs(f.confidence[k]-f.confidence[0])<=1e-12)continue;
            f.valid[k]=true;
            boolean ranking=f.acts[k]&&f.masks[k]!=f.masks[0];
            if(!timing&&!ranking)continue;
            if(audit!=null)audit.sampled[k]++;
            double gain=Math.min(local.merit(k),global.merit(k));
            if(gain>best){best=gain;winner=k;}
        }
        f.selected=winner;
        double mass=f.confidence[winner];
        if(calendar.decide(issue,mass,ring,head,size,RATE)!=f.acts[winner])
            throw new IllegalStateException("R24_CLOCK_INCONSISTENT");
        ring[head]=mass;head=(head+1)%ring.length;size=Math.min(ring.length,size+1);
        System.arraycopy(raw[winner],0,proposal,start,K);
        if(audit!=null){
            audit.scored++;audit.used[winner]++;
            if(f.acts[0]!=f.acts[winner]||f.masks[0]!=f.masks[winner])audit.gated++;
        }
    }
    private static int hit(Prediction f,int k,int bit){return (f.masks[k]&bit)==0?0:1;}
    void settle(Prediction f,int label,int issued,int now){
        if(f.row!=issued||now<=issued||label<0||label>=K)
            throw new IllegalArgumentException("R24_OPPORTUNITY_TICKET");
        int bit=1<<label;
        Track global=history[MODES],local=history[f.situation];
        global.advance(now);local.advance(now);
        int base=hit(f,0,bit);double pnl=f.acts[0]?base-BREAK:0;
        for(int k=1;k<ARMS;k++){
            if(!f.valid[k])continue;
            int own=hit(f,k,bit);
            double gain=(f.acts[k]?own-BREAK:0)-pnl;
            boolean changed=f.acts[0]!=f.acts[k]||f.acts[0]&&f.masks[k]!=f.masks[0];
            // A new rank can change the binary event itself. Both log
            // scores must refer to exactly the same observed category.
            double proper=StrictMath.log(f.distribution[k*K+label])-StrictMath.log(f.distribution[label]);
            global.see(k,gain,proper,changed,now-1-issued);
            local.see(k,gain,proper,changed,now-1-issued);
        }
        if(audit!=null){
            audit.settled++;
            int k=f.selected,own=hit(f,k,bit);
            if(f.acts[k]){
                audit.act++;audit.hits+=own;
                if(own>base)audit.saved++;if(own<base)audit.lost++;
            }
            if(f.acts[0]){audit.referenceAct++;audit.referenceHits+=base;}
            audit.timeTenths+=((f.acts[k]?1:0)-(f.acts[0]?1:0))*(99*base-30);
        }
        f.row=-1;
    }
}
