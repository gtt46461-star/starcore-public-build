package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PositionFlowR24.*;

/**
 * Paired intervention evidence for one formula instance. A label pays
 * for exactly the difference of two decisions on that same issue.
 * Both decisions, their covariates and the predicted improvement are
 * frozen before either outcome. The ledger is confined to research
 * and never supplies an independent future count or permission.
 */
final class FlowLedgerR24 {
    static final int SOURCE=0,RANK=1,TIME=2,BOTH=3;
    static final int[] FROM={SOURCE,SOURCE,SOURCE,RANK,TIME},TO={RANK,TIME,BOTH,BOTH,BOTH};
    static final int TESTS=FROM.length,DIM=W+4;
    static final double PRICE=StrictMath.log(2.*TESTS);
    static final class Frame {
        final double[] covariates=new double[TESTS*DIM],expanding=new double[TESTS],local=new double[TESTS];
        final int[] decision=new int[4],epoch=new int[TESTS];
        final double[] mass=new double[4];
        int used,asked,choice,reference,exchange;
    }
    // Online least squares on realized differences in payout. A
    // separate instance estimates each contrast. Identical decisions
    // consume no observation. Neither fit may inspect an outcome at
    // prediction time, including after delayed feedback.
    private static final class Fit {
        final double[] beta=new double[DIM],inverse=new double[DIM*DIM],z=new double[DIM];
        double evidence,high;
        int epoch;
        Fit(){clear();}
        void clear(){
            Arrays.fill(beta,0.);Arrays.fill(inverse,0.);
            for(int j=0;j<DIM;j++)inverse[j*DIM+j]=1.;
            epoch++;high=evidence=0.;
        }
        double estimate(double[] x,int off){
            double q=0.;
            for(int j=0;j<DIM;j++)q+=x[off+j]*beta[j];
            return q;
        }
        // Bounded non-negative fraction of comparison evidence put at
        // risk. Zero when the earlier data favor the unmodified source.
        double fraction(double[] x,int off){
            double q=estimate(x,off);
            if(!Double.isFinite(q))throw new IllegalStateException("R24_FLOW_ESTIMATE");
            return q<=0.?0.:q/(1.+q);
        }
        void update(double[] x,int off,double fraction,double payoff){
            evidence+=StrictMath.log1p(fraction*payoff);
            if(!Double.isFinite(evidence))throw new IllegalStateException("R24_FLOW_EVIDENCE");
            high=Math.max(evidence,high);
            double denom=1.;
            for(int i=0;i<DIM;i++){
                double sum=0.;
                for(int j=0;j<DIM;j++)sum+=inverse[DIM*i+j]*x[off+j];
                z[i]=sum;denom+=sum*x[off+i];
            }
            if(!(denom>=1.-1.e-9))throw new IllegalStateException("R24_FLOW_LEVERAGE");
            double err=(payoff-estimate(x,off))/denom;
            for(int i=0;i<DIM;i++){
                beta[i]+=err*z[i];
                for(int j=0;j<=i;j++){
                    double n=inverse[i*DIM+j]-z[i]*z[j]/denom;
                    inverse[i*DIM+j]=inverse[j*DIM+i]=n;
                }
            }
        }
    }
    private final Fit[] expanding=new Fit[TESTS],local=new Fit[TESTS];
    private final boolean adaptive,conditional;
    final int[] samples=new int[TESTS],chosen=new int[4],netTenths=new int[TESTS];
    int changes,retired,stale;
    FlowLedgerR24(boolean renew,boolean covariates){
        adaptive=renew;conditional=covariates;
        for(int j=0;j<TESTS;j++){expanding[j]=new Fit();local[j]=new Fit();}
    }
    void clear(){for(int j=0;j<TESTS;j++){expanding[j].clear();local[j].clear();}}
    private static double mean(double[] x,int offset,int mask){
        double value=0.;
        for(int m=mask;m!=0;m&=m-1)value+=x[offset+Integer.numberOfTrailingZeros(m)];
        return value/3.;
    }
    private void contrast(Frame f,double[] x,int j){
        // A rank change on an already active opportunity cannot
        // finance the combined change on a newly opened one. A
        // removed opportunity, or an unchanged triple, supplies no
        // observation on the interaction either.
        if(j>=2&&(f.decision[SOURCE]!=0||f.decision[TIME]==0
                ||f.decision[BOTH]==0||f.decision[BOTH]==f.decision[TIME]))return;
        int a=FROM[j],b=TO[j],p=f.decision[a],q=f.decision[b];
        // If a new time would activate a previously held issue,
        // query the rank model using both complete triples. Do not
        // give its original-calendar account a fictitious settlement.
        if(p==q){
            if(j!=0||p!=0||f.decision[TIME]==0||f.reference==f.exchange)return;
            p=f.reference;q=f.exchange;
        }else f.used|=1<<j;
        int offset=j*DIM;
        f.asked|=1<<j;
        double[] u=f.covariates;
        u[offset]=1.;
        if(conditional){
            // Compare the surfaces of both issued triples. A hold
            // contributes zero exposure. No digit ID is a feature.
            for(int w=0;w<W;w++)
                u[offset+1+w]=(mean(x,w*K,q)-mean(x,w*K,p))/4.;
            u[offset+1+W]=f.mass[b]-f.mass[a];
            u[offset+2+W]=(p==0?1.:q==0?-1.:0.);
            u[offset+3+W]=Integer.bitCount(p&q)/3.;
        }else Arrays.fill(u,offset+1,offset+DIM,0.);
        f.expanding[j]=expanding[j].fraction(u,offset);
        f.epoch[j]=local[j].epoch;
        f.local[j]=adaptive?local[j].fraction(u,offset):0.;
    }
    double support(Frame f,int j){
        if((f.asked&(1<<j))==0)return 0.;
        double best=0.;
        if(f.expanding[j]>0.&&expanding[j].evidence>PRICE)
            best=f.expanding[j]*(expanding[j].evidence-PRICE);
        if(f.local[j]>0.&&local[j].evidence>PRICE)
            best=Math.max(best,f.local[j]*(local[j].evidence-PRICE));
        return best;
    }
    int select(Frame f,double[] x,boolean allowRank,boolean allowTime){
        f.used=f.asked=0;
        for(int j=0;j<TESTS;j++)contrast(f,x,j);
        double rank=allowRank?support(f,0):0.,time=allowTime?support(f,1):0.;
        if(rank>0.&&time>0.&&support(f,2)>0.&&support(f,3)>0.&&support(f,4)>0.)f.choice=BOTH;
        else{
            if((f.used&1)==0)rank=0.;
            f.choice=rank==0.&&time==0.?SOURCE:rank>=time?RANK:TIME;
        }
        chosen[f.choice]++;
        if(f.choice!=SOURCE)changes++;
        return f.choice;
    }
    static int reward(int mask,int bit){return mask==0?0:(mask&bit)==0?-30:69;}
    void post(Frame f,int y){
        if(y<0||y>=K)throw new IllegalArgumentException("R24_FLOW_WINNER");
        for(int j=0;j<TESTS;j++){
            if((f.used&(1<<j))==0)continue;
            int delta=reward(f.decision[TO[j]],1<<y)-reward(f.decision[FROM[j]],1<<y);
            netTenths[j]+=delta;samples[j]++;
            double q=delta/99.;
            expanding[j].update(f.covariates,j*DIM,f.expanding[j],q);
            if(!adaptive)continue;
            if(local[j].epoch!=f.epoch[j]){stale++;continue;}
            local[j].update(f.covariates,j*DIM,f.local[j],q);
            if(local[j].high-local[j].evidence>PRICE){
                local[j].clear();retired++;
            }
        }
    }
}
