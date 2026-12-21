package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.RemapPolicyR24.*;

/**
 * Learn the incremental information in each duration on prior issues.
 * X0 is the centered lifetime assignment. For k>0, Xk is the
 * short-horizon assignment minus that lifetime assignment.
 * A target projection H has row s equal to X[s], and each other row
 * equal to -X[s]/9. It is an orthogonal projector on the subspace of
 * matrices with zero row and column sums. In particular,
 * <HX, HY> = <X, HY> = 10/9 <X[s],Y[s]>.
 *
 * On each complete matching minimize
 *   ||Y - P - sum b_k Xk - sum c_k H Xk||^2,
 * with identity ridge on the coefficients. Each permutation adds a
 * single loss. A long/short common component is not rewarded twice.
 * The corrections and their contrasts are frozen before observing Y.
 */
final class RemapBalanceR24 {
    static final int DIM=2*MAX;
    static final class Receipt {
        final double[] issued=new double[CELLS];
        int epoch;
    }
    private final double[] normal=new double[DIM*DIM],rhs=new double[DIM],beta=new double[DIM];
    private final double[] work=new double[DIM*DIM];
    private final double[] features=new double[MAX*CELLS];
    private final int slot;
    private final boolean target,contrast;
    private int epoch;
    private double decline,credit,localCredit;
    int gains,changes,discarded,resets,learned;
    double pairedLoss,targetLoss;
    RemapBalanceR24(int s,Cut mode){
        slot=s;target=mode!=Cut.GLOBAL;contrast=mode!=Cut.NO_DETAIL;
        clear();
    }
    void clear(){
        Arrays.fill(normal,0.);Arrays.fill(rhs,0.);Arrays.fill(beta,0.);
        for(int k=0;k<DIM;k++)normal[k*DIM+k]=1.;
        epoch++;decline=credit=localCredit=0.;
    }
    boolean ready(){return credit>0.&&localCredit>0.;}
    private int features(int read,double[] frames){
        int active=0;
        for(int k=0;k<(contrast?MAX:1);k++)if((read&(1<<k))!=0){
            boolean nonzero=false;
            for(int u=0;u<CELLS;u++){
                double y=frames[k*CELLS+u]-(k==0?.1:frames[u]);
                features[k*CELLS+u]=y;
                if(Math.abs(y)>1.e-13)nonzero=true;
            }
            if(nonzero)active|=1<<k;
        }
        return active;
    }
    private void solve(){
        for(int i=0;i<DIM;i++){
            double s=rhs[i];
            for(int j=0;j<=i;j++){
                double h=normal[i*DIM+j];
                for(int k=0;k<j;k++)h-=work[i*DIM+k]*work[j*DIM+k];
                if(i==j){
                    if(!(h>0.))throw new IllegalStateException("R24_REMAP_GRAM");
                    work[i*DIM+j]=StrictMath.sqrt(h);
                }else{
                    work[i*DIM+j]=h/work[j*DIM+j];
                    s-=beta[j]*work[i*DIM+j];
                }
            }
            beta[i]=s/work[i*DIM+i];
        }
        for(int i=DIM-1;i>=0;i--){
            double x=beta[i];
            for(int j=i+1;j<DIM;j++)x-=work[j*DIM+i]*beta[j];
            beta[i]=x/work[i*DIM+i];
            if(!Double.isFinite(beta[i]))throw new IllegalStateException("R24_REMAP_BETA");
        }
    }
    void predict(int read,double[] frames,int choice,Receipt f){
        int active=features(read,frames);f.epoch=epoch;
        System.arraycopy(frames,choice*CELLS,f.issued,0,CELLS);
        boolean local=false;
        for(int k=0;k<MAX;k++)if((active&(1<<k))!=0){
            double b=beta[k],c=beta[k+MAX];
            if(k>0&&Math.abs(b+c)>1.e-12)local=true;
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                int u=i*K+j;
                double one=features[k*CELLS+u],focused=features[k*CELLS+slot*K+j];
                f.issued[u]+=b*one+c*(i==slot?focused:-focused/(K-1));
            }
        }
        if(local)changes++;
        // All contrasts have zero row and column sums. Move along
        // the same ray to the interior of the assignment polytope
        // if the raw residual predicts a negative coordinate.
        double min=1.;
        for(double q:f.issued)min=Math.min(min,q);
        if(min<1.e-12){
            double offset=1.e-12-min;
            for(int u=0;u<CELLS;u++)f.issued[u]=(f.issued[u]+offset)/(1.+K*offset);
        }
    }
    void learn(int read,double[] frames,int choice,Receipt f,int[] answer,boolean renew){
        if(epoch!=f.epoch){discarded++;return;}
        int active=features(read,frames);
        if(active==0)return;
        double gain=0.,focused=0.;
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int u=i*K+j;
            double y=answer[i]==j?1.:0.,prior=y-frames[choice*CELLS+u],current=y-f.issued[u];
            double score=prior*prior-current*current;
            gain+=score/K;if(i==slot)focused+=score;
        }
        pairedLoss+=gain;targetLoss+=focused;
        if(gain>0.)gains++;
        // Decisions that already have a verified local replacement
        // cannot contribute credit for overriding the lifetime fit.
        if(choice==0){credit+=gain;localCredit+=focused;}
        decline=Math.min(0.,decline+gain);
        // The loss range per complete issue is [-2,2]. A local
        // recession may retire the correction, never the incumbent.
        if(renew&&decline < -2.*StrictMath.log(2.*MAX)){
            resets++;clear();return;
        }
        learned++;
        for(int a=0;a<MAX;a++)if((active&(1<<a))!=0){
            double score=0.,focus=0.;
            int x=a*CELLS;
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                int u=i*K+j;
                double h=features[x+u]*((answer[i]==j?1.:0.)-frames[choice*CELLS+u]);
                score+=h;
                if(i==slot&&target)focus+=h;
            }
            rhs[a]+=score;rhs[a+MAX]+=focus*K/(K-1);
            for(int b=0;b<=a;b++)if((active&(1<<b))!=0){
                int y=b*CELLS;
                double total=0.,local=0.;
                for(int u=0;u<CELLS;u++)total+=features[x+u]*features[y+u];
                if(target)for(int u=slot*K;u<(slot+1)*K;u++)local+=features[x+u]*features[y+u];
                local*=K/(K-1.);
                normal[a*DIM+b]+=total;
                normal[(a+MAX)*DIM+b+MAX]+=local;
                normal[(a+MAX)*DIM+b]+=local;
                if(a!=b)normal[(b+MAX)*DIM+a]+=local;
            }
        }
        solve();
    }
    double[] coefficients(){return beta.clone();}
}
