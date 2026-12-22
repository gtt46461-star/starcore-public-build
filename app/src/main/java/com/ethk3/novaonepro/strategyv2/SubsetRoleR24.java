package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.SubsetTransportR24.*;

/**
 * Learn which member will arrive at the target, conditional on a whole
 * receiving set. Share parameters across sets, discounts and hypotheses
 * remain separate. Only differences WITHIN a set can fit this model.
 * Each ticket pins the actual coefficients. At settlement the observed
 * set indexes a branch of that forecast, even after out-of-order arrival.
 */
final class SubsetRoleR24 {
    static final int D=8;
    static final class Frame {
        final int[] move=new int[K],inverse=new int[K],cycle=new int[K],length=new int[K],pos=new int[K];
        int target,group,condition;
        void read(int[] earlier,int[] last,int target,int group,int condition){
            this.target=target;this.group=group;this.condition=condition;
            for(int i=0;i<K;i++)pos[earlier[i]-1]=i;
            for(int i=0;i<K;i++){move[i]=pos[last[i]-1];inverse[move[i]]=i;}
            int seen=0;
            for(int i=0;i<K;i++)if((seen&(1<<i))==0){
                int j=i,bits=0;
                do{
                    if((bits&(1<<j))!=0)throw new IllegalArgumentException("SUBSET_CYCLE");
                    bits|=1<<j;j=move[j];
                }while(j!=i);
                seen|=bits;
                for(int b=bits;b!=0;b&=b-1){
                    j=Integer.numberOfTrailingZeros(b);cycle[j]=bits;length[j]=Integer.bitCount(bits);
                }
            }
        }
        // Directed predecessor/successor relations are different when
        // a long cycle passes through distinct members of the receiving set.
        void fields(Space s,int index,double[] features){
            int mask=s.sets[index];
            for(int j=0;j<s.k;j++){
                int p=s.slots[index*s.k+j],z=j*D;
                features[z]=p==target?1.:0.;
                features[z+1]=p==move[target]?1.:0.;
                features[z+2]=move[p]==target?1.:0.;
                features[z+3]=((group>>>p)&1)-((condition>>>p)&1);
                features[z+4]=(length[p]-length[target])/(double)K;
                features[z+5]=(cycle[p]&1<<target)!=0?1.:0.;
                features[z+6]=((mask>>>move[p])&1)-((mask>>>inverse[p])&1);
                features[z+7]=(Integer.bitCount(cycle[p]&mask)-1.)/(s.k-1);
            }
        }
    }
    final double[] information=new double[D*D],gradient=new double[D],lower=new double[D*D],
            center=new double[D],field=new double[3*D],pdf=new double[3];
    double credit,weight,drawdown;
    int firstOrigin,quarantines;
    // A change costs one fresh conditional model. A 20:1 local loss
    // against equal assignment triggers a restart of that model only.
    // This running comparison never awards deployment or future credit.
    static final double RESTART=StrictMath.log(20.);
    void reset(){
        Arrays.fill(information,0.);Arrays.fill(gradient,0.);credit=0.;weight=0.;
        drawdown=0.;firstOrigin=0;quarantines=0;
    }
    void rebase(double factor){
        for(int i=0;i<information.length;i++)information[i]*=factor;
        for(int i=0;i<D;i++)gradient[i]*=factor;
        credit*=factor;drawdown*=factor;
    }
    // A regularized Fisher step for the conditional multinomial logit.
    // Solve instead of treating correlated motion fields as separate votes.
    void freeze(double factor,double[] beta,int offset){
        for(int i=0;i<D;i++){
            double g=gradient[i];
            for(int j=0;j<=i;j++){
                double x=information[i*D+j]+(i==j?factor:0.);
                for(int k=0;k<j;k++)x-=lower[i*D+k]*lower[j*D+k];
                if(i==j){
                    if(!(x>0.))throw new IllegalStateException("SUBSET_INFORMATION");
                    lower[i*D+j]=StrictMath.sqrt(x);
                }else{
                    lower[i*D+j]=x/lower[j*D+j];
                    g-=lower[i*D+j]*beta[offset+j];
                }
            }
            beta[offset+i]=g/lower[i*D+i];
        }
        for(int i=D-1;i>=0;i--){
            double x=beta[offset+i];
            for(int j=i+1;j<D;j++)x-=lower[j*D+i]*beta[offset+j];
            beta[offset+i]=x/lower[i*D+i];
        }
        // Without a positive prequential log-likelihood advantage over
        // exchangeability the internal choice remains exactly uniform.
        weight=credit>0.?-StrictMath.expm1(-credit/factor):0.;
    }
    void predict(int k,double[] beta,int offset){
        double max=Double.NEGATIVE_INFINITY;
        for(int j=0;j<k;j++){
            double v=0.;
            for(int i=0;i<D;i++)v+=beta[offset+i]*field[j*D+i];
            pdf[j]=v;max=Math.max(max,v);
        }
        double sum=0.;
        for(int j=0;j<k;j++){pdf[j]=StrictMath.exp(pdf[j]-max);sum+=pdf[j];}
        for(int j=0;j<k;j++)pdf[j]/=sum;
    }
    // This comparison is local to a conditional component. It cannot
    // register a hit on a number the enclosing policy never selected.
    void learn(Frame f,Space s,int set,int slot,double[] frozen,int offset,double amount,
               double scale,int origin,int now){
        if(origin<firstOrigin)return;
        f.fields(s,set,field);predict(s.k,frozen,offset);
        int observed=-1;
        Arrays.fill(center,0.);
        for(int j=0;j<s.k;j++){
            if(s.slots[set*s.k+j]==slot)observed=j;
            for(int i=0;i<D;i++)center[i]+=field[j*D+i]/s.k;
        }
        if(observed<0)throw new IllegalArgumentException("SUBSET_MISSING_ROLE");
        double gain=StrictMath.log(Math.max(1.e-12,pdf[observed]*s.k));
        drawdown=Math.max(0.,drawdown-amount*gain);
        if(drawdown>=RESTART*scale){
            // Revoke accumulated credit before another forecast. Keep
            // the joint set learner intact. In-flight tickets from the
            // old role epoch may still settle, but cannot seed the new one.
            int count=quarantines;
            reset();firstOrigin=now;quarantines=count+1;
            return;
        }
        credit+=amount*gain;
        for(int i=0;i<D;i++)gradient[i]+=amount*(field[observed*D+i]-center[i]);
        for(int j=0;j<s.k;j++){
            int z=j*D;
            for(int i=0;i<D;i++){
                double x=amount*(field[z+i]-center[i])/s.k;
                for(int l=0;l<=i;l++)information[i*D+l]+=x*(field[z+l]-center[l]);
            }
        }
    }
}
