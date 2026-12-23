package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.EpochFilterR24.*;

/**
 * An actual distribution on the 10! complete assignments. Choose an
 * unordered pair of positions uniformly. Draw both endpoints from their
 * transported rows conditional on unequal symbols. Complete the remaining
 * eight sites uniformly without replacement. Average over ALL 45 pairs.
 * The likelihood is for one complete result; the marginal is its exact
 * one-site probability, not ten bets and not a product of marginals.
 */
final class BoardEpochR24 {
    static final String OP="field_pair_epochs",ABI="R24_PAIR_RENEWAL_1";
    static final String NAME="成对分配与在线分段";
    static final String DETAIL="四个时间尺度、跨期迁移和两步片段共同预测十位分配，保留均匀对照。比较 45 对位置的合法分配，按整期开奖更新模型和分段速度，下一期重新选位。";
    static final int PAIRS=K*(K-1)/2,FLAT=N-1,OFFSET=FLAT*CELL;
    static final long EXTRA=56L<<10,TICKET=14L<<10,COST=65536L;
    static boolean kind(String law){return OP.equals(law)||BoardChoiceR24.OP.equals(law);}
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return kind(BoardPreferenceR24.base(n));
    }
    static long units(PolicyAstR27.Node n){
        if(BoardInteractionR24.member(n))return BoardMotionTreeR24.work(BoardInteractionR24.OP);
        if(BoardChoiceR24.member(n))return BoardChoiceR24.COST;
        if(BoardMotionTreeR24.member(n))return BoardMotionTreeR24.COST;
        long cost=BoardSpectrumR24.member(n)?BoardSpectrumR24.COST:BoardInnovationR24.member(n)?BoardInnovationR24.COST:WORK;
        return member(n)?Math.max(COST,cost):cost;
    }
    static long reserve(ReplayDatasetR27 d,int end){
        return EXTRA+TICKET*(new BoardQueueR24(d,end).peak(1)+3L);
    }
    // The six learned matrices are normalized once and sealed on the
    // ticket. No conditioning on how many of the ten positions will hit.
    static void rows(double[] a,int offset){
        for(int i=0;i<CELL;i+=K){
            double sum=0.;
            for(int j=offset+i;j<offset+i+K;j++){
                if(!(a[j]>0.)||!Double.isFinite(a[j]))throw new IllegalArgumentException("R24_PAIR_MATRIX");
                sum+=a[j];
            }
            for(int j=offset+i;j<offset+i+K;j++)a[j]/=sum;
        }
    }
    static double divisor(double[] a,int s,int t){
        double same=0.;
        for(int j=0;j<K;j++)same+=a[s+j]*a[t+j];
        double d=1.-same;
        if(!(d>0.)||!Double.isFinite(d))throw new IllegalArgumentException("R24_PAIR_COLLISION");
        return d;
    }
    static double ratio(double[] a,int offset,int[] y){
        double result=0.;
        for(int i=0;i<K;i++)for(int k=0;k<i;k++){
            int s=offset+i*K,t=offset+k*K;
            result+=a[s+y[i]-1]*a[t+y[k]-1]/divisor(a,s,t);
        }
        return result*K*(K-1)/PAIRS;
    }
    static void marginal(double[] a,int offset,double[] out,int first,double[] residual){
        Arrays.fill(residual,0.);
        Arrays.fill(out,first,first+CELL,0.);
        for(int i=0;i<K;i++)for(int k=0;k<i;k++){
            int s=offset+i*K,t=offset+k*K;
            double d=divisor(a,s,t);
            for(int j=0;j<K;j++){
                double l=a[s+j]*(1.-a[t+j])/d,r=a[t+j]*(1.-a[s+j])/d;
                double other=(1.-l-r)/(K-2);
                residual[j]+=other;
                out[first+i*K+j]+=l-other;out[first+k*K+j]+=r-other;
            }
        }
        for(int i=0;i<CELL;i++)out[first+i]=(out[first+i]+residual[i%K])/PAIRS;
    }

    final EpochFilterR24 filter=new EpochFilterR24();
    final double[] weights=new double[N],durations=new double[H],likelihood=new double[N];
    final double[] fields=new double[N*CELL],residual=new double[K];
    final double[] total=new double[N],clock=new double[H];
    int forecasts;
    double evidence;
    final BoardChoiceR24 choice;
    BoardEpochR24(){this(false);}
    BoardEpochR24(boolean paired){
        choice=paired?new BoardChoiceR24():null;
        Arrays.fill(fields,OFFSET,fields.length,1./K);
    }
    void predict(BoardSequenceR24 model,Ticket q,double[] p){
        if(q.hidden==null)q.hidden=new double[OFFSET+N];
        var f=q.hidden;
        System.arraycopy(q.predictions,0,f,0,H*CELL);
        model.transfer.predict(q,p,f,H*CELL);
        model.fragment.predict(q,p,f,(H+1)*CELL);
        filter.forecast(q.issued,weights,durations);
        Arrays.fill(p,0.);
        for(int h=0;h<N;h++){
            if(h!=FLAT){
                rows(f,h*CELL);
                marginal(f,h*CELL,fields,h*CELL,residual);
            }
            double w=f[OFFSET+h]=weights[h];
            for(int j=0;j<CELL;j++)p[j]+=w*fields[h*CELL+j];
        }
        if(choice!=null)choice.propose(q,fields,weights,p);
    }
    // Risk must use each source's probability of the CURRENT proposed
    // set. A competing method's own top three may be completely different.
    double uncertainty(int i,int mask,double mean){
        double z=0.;
        for(int h=0;h<N;h++){
            double delta=mass(fields,h*CELL+i*K,mask)-mean;
            z+=weights[h]*delta*delta;
        }
        return StrictMath.sqrt(z);
    }
    void seal(Ticket q){
        if(q.masks[0]==0)return;
        filter.register(q.issued);
        if(choice!=null)choice.seal(q);
        for(int h=0;h<N;h++)total[h]+=q.hidden[OFFSET+h];
        for(int h=0;h<H;h++)clock[h]+=durations[h];
        forecasts++;
    }
    void reveal(Ticket q,int[] y){
        if(q.masks[0]==0)return;
        if(!ReplayDatasetR27.legal(y))throw new IllegalArgumentException("R24_EPOCH_ASSIGNMENT");
        double x=0.;
        for(int i=0;i<N;i++){
            double v=likelihood[i]=i==FLAT?1.:ratio(q.hidden,i*CELL,y);
            x+=q.hidden[OFFSET+i]*v;
        }
        filter.reveal(q.issued,likelihood);
        if(choice!=null)choice.reveal(q,y);
        // Log the mixture actually issued, even on a delayed result.
        evidence+=StrictMath.log(x);
    }
}
