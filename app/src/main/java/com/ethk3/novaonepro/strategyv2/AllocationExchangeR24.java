package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationWordR24.Ticket;

/**
 * Test the changes of membership caused by the newest term against
 * the same issued model without it. No number, nominal digit group,
 * observation timestamp or final return is a predictor. Pair the two
 * lists of exclusive digits in their own priority order. At most ONE
 * of those disjoint pairs can receive a label from the target.
 *
 * The ten issued values can only be reassigned within those pairs.
 * The whole ordered score spectrum, the top-three mass and the score
 * quantile clock stay fixed. All comparisons are made before reveal.
 */
final class AllocationExchangeR24 {
    static final int RAW=7,WIDTH=RAW*(RAW+1)/2,SEATS=3;
    static final int BYTES=96*1024,WORK=32768;
    static final class Choice {
        final double[] x=new double[RAW*SEATS],estimate=new double[SEATS];
        final int[] added=new int[SEATS],held=new int[SEATS];
        final double[] output=new double[N];
        int accepted,width,epoch,source,reduced,selected,at;
    }
    // Online regularized conditional contrast. The quadratic expansion
    // is the symmetric tensor of the six measurements and the intercept.
    // Recursively update the entire inverse information matrix, including
    // off-diagonals. The data select both direction and interactions.
    static final class Fit {
        final int dim;
        final double[] phi=new double[WIDTH],direction=new double[WIDTH];
        final double[] inverse=new double[WIDTH*WIDTH],beta=new double[WIDTH];
        double forecast,uncertainty,utility,noise;
        int observations;
        Fit(boolean linear){dim=linear?RAW:WIDTH;clear();}
        void clear(){
            Arrays.fill(inverse,0.);Arrays.fill(beta,0.);
            for(int j=0;j<dim;j++)inverse[j*WIDTH+j]=1.;
            observations=0;utility=noise=0.;
        }
        void read(double[] x,int begin){
            int index=RAW;
            System.arraycopy(x,begin,phi,0,RAW);
            if(dim>RAW)for(int k=1;k<RAW;k++)for(int i=1;i<=k;i++){
                phi[index++]=x[begin+i]*x[begin+k];
            }
            double score=0.,v=0.;
            for(int i=0;i<dim;i++){
                double dot=0.;
                for(int j=0;j<dim;j++)dot+=inverse[i*WIDTH+j]*phi[j];
                direction[i]=dot;
                score+=beta[i]*phi[i];v+=phi[i]*dot;
            }
            if(!(v>0.&&Double.isFinite(score+v)))throw new IllegalStateException("R24_SWAP_CURVATURE");
            forecast=score;uncertainty=v;
        }
        double issued(){return Math.max(-1.,Math.min(1.,forecast));}
        boolean approve(){
            // Require positive prequential reduction of squared error
            // relative to no preference as well as conditional support.
            return utility>StrictMath.sqrt(noise)&&forecast>StrictMath.sqrt(uncertainty);
        }
        void learn(double[] x,int begin,double issued,int winning){
            if(winning!=1&&winning!=-1||Math.abs(issued)>1.||!Double.isFinite(issued))
                throw new IllegalArgumentException("R24_SWAP_RESPONSE");
            double gain=issued*(2.*winning-issued);
            utility+=gain;noise+=gain*gain;observations++;
            // Settlement order may differ from issue order. Score the
            // frozen estimate above and fit from the current matrix.
            read(x,begin);
            double scale=1./(1.+uncertainty),residual=winning-forecast;
            for(int i=0;i<dim;i++){
                double step=scale*direction[i];
                beta[i]+=step*residual;
                for(int j=0;j<=i;j++){
                    double v=inverse[i*WIDTH+j]-step*direction[j];
                    inverse[i*WIDTH+j]=inverse[j*WIDTH+i]=v;
                }
            }
        }
    }
    private final Fit fit;
    private final boolean baseline;
    private final int[] a=new int[N],b=new int[N],sorted=new int[N];
    int epoch,comparable,different,seats,taken,settled,exclusive,learned,obsolete;
    int addedWins,addedLosses,reversedWins,reversedLosses,ties;
    double change;
    AllocationExchangeR24(boolean linear,boolean baseline){fit=new Fit(linear);this.baseline=baseline;}
    void reset(){epoch++;fit.clear();}
    static int mask(double[] values,int[] order){
        ReplayEvaluatorR27.top3(values,order);
        return (1<<order[0])|(1<<order[1])|(1<<order[2]);
    }
    static boolean clearBoundary(double[] v,int[] order){
        double last=v[order[SEATS-1]];
        for(int j=SEATS;j<N;j++)if(last-v[order[j]]<=1.e-12)return false;
        return true;
    }
    static double ratio(double a,double b){return (a-b)/(a+b);}
    static double limit(double x){return x/(1.+Math.abs(x));}
    // Geometry of the changed field. One measurement concerns the
    // other nine rows' competition for the two exclusive digits and
    // one measures the direction of the conditional displacement there.
    static void coordinates(Choice c,int slot,Ticket t,int target,double[] reduced){
        int k=slot*RAW,x=c.added[slot],y=c.held[slot],row=target*N;
        int last=t.depth-1;
        double[] raw=t.basis[last];
        double others=0.,association=0.,shape=0.;
        for(int r=0;r<N;r++)if(r!=target){
            int offset=r*N;
            double p=t.law[offset+x],q=t.law[offset+y];
            others+=p*p-q*q;
            double lead=raw[offset+x]-raw[offset+y];
            association+=lead*(p-q);
            shape+=t.basis[0][offset+x]*t.basis[1][offset+y]
                    -t.basis[0][offset+y]*t.basis[1][offset+x];
        }
        c.x[k]=1.;
        c.x[k+1]=ratio(t.law[row+x],t.law[row+y]);
        c.x[k+2]=ratio(reduced[y],reduced[x]);
        c.x[k+3]=limit(t.beta[last]*(raw[row+x]-raw[row+y]));
        c.x[k+4]=others;
        c.x[k+5]=limit(association);
        c.x[k+6]=limit(shape/N);
    }
    void choose(Choice c,Ticket t,int target,double[] prior){
        c.at=t.time;c.width=0;c.epoch=epoch;c.accepted=0;
        System.arraycopy(t.law,N*target,c.output,0,N);
        c.selected=c.source=mask(c.output,a);
        c.reduced=mask(prior,b);
        if(!clearBoundary(c.output,a)||!clearBoundary(prior,b)){ties++;return;}
        comparable++;
        if(c.source==c.reduced)return;
        different++;
        int j=0;
        for(int i=0;i<SEATS;i++){
            if((c.reduced&1<<a[i])!=0)continue;
            while((c.source&1<<b[j])!=0)j++;
            int x=a[i],y=b[j++],pair=c.width++;
            seats++;
            c.added[pair]=x;c.held[pair]=y;
            coordinates(c,pair,t,target,prior);
            fit.read(c.x,pair*RAW);
            c.estimate[pair]=fit.issued();
            if(!baseline&&fit.approve()){
                c.accepted|=1<<pair;
                taken++;
            }else{
                double value=c.output[x];c.output[x]=c.output[y];c.output[y]=value;
                c.selected^=(1<<x)|(1<<y);
            }
        }
        if(mask(c.output,sorted)!=c.selected)throw new IllegalStateException("R24_EXCHANGE_SET");
        for(int i=0;i<SEATS;i++)if(t.law[N*target+a[i]]!=c.output[sorted[i]])
            throw new IllegalStateException("R24_EXCHANGE_CLOCK");
    }
    double release(Choice c,Ticket t,int target,int actual,int now,boolean live){
        if(c.at!=t.time||now<=t.time||c.at<0||actual<0||actual>=N)
            throw new IllegalStateException("R24_EXCHANGE_PENDING");
        c.at=-1;
        if(c.width==0)return 0.;
        settled++;
        int observed=1<<actual;
        for(int i=0;i<c.width;i++){
            if(actual!=c.added[i]&&actual!=c.held[i])continue;
            exclusive++;
            int result=actual==c.added[i]?1:-1;
            if((c.accepted&1<<i)!=0){
                if(result>0)addedWins++;else addedLosses++;
            }else{
                if(result<0)reversedWins++;else reversedLosses++;
            }
            if(live&&c.epoch==epoch&&!baseline){
                fit.learn(c.x,i*RAW,c.estimate[i],result);learned++;
            }else obsolete++;
            break;
        }
        if(((c.source^c.reduced)&observed)==0&&c.output[actual]!=t.law[target*N+actual])
            throw new IllegalStateException("R24_NON_EXCLUSIVE_CREDIT");
        double delta=StrictMath.log(c.output[actual]/t.law[target*N+actual]);
        change+=delta;
        return delta;
    }
    List<Object> record(){
        return Arrays.asList(comparable,different,seats,taken,settled,exclusive,learned,obsolete,
                addedWins,addedLosses,reversedWins,reversedLosses,ties,change);
    }
}
