package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.RelationFrameR24.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeNetworkR24.Receipt;
import static com.ethk3.novaonepro.strategyv2.CircuitElectionR24.Race;

/**
 * Learns where a proposed exchange of numbers is useful. Each input
 * couples an invariant of the disclosed circuit with a contrast of its
 * contested edges. A pair of opposite effects can have zero marginal
 * correlation on both sides. A single additive score cannot recover it.
 *
 * The logistic response is conditional on a decisive swap. Its natural
 * gradient uses a full accumulated information matrix, not independent
 * votes by opponents or by swapped edges. The subsequently issued subset
 * must separately pay for its ranks, calibration and coverage. The model
 * never certifies itself and its response is never an order.
 */
final class CircuitResponseR24 {
    static final int SIDE=5,DIM=SIDE*SIDE;
    static final double CHARGE=StrictMath.log(2.*SIDE*SIDE);
    static final class Note {
        final double[] x=new double[DIM];
        int epoch;
        boolean paired,selected;
        double score,variance,probability;
    }
    static final class Hessian {
        final double[] weights=new double[DIM],ax=new double[DIM];
        final double[][] inverse=new double[DIM][DIM];
        void reset(){
            Arrays.fill(weights,0.);
            for(int i=0;i<DIM;i++){Arrays.fill(inverse[i],0.);inverse[i][i]=1.;}
        }
        double direction(double[] x){
            double q=0.;
            for(int i=0;i<DIM;i++){
                double v=0.;
                for(int j=0;j<DIM;j++)v+=inverse[i][j]*x[j];
                ax[i]=v;q+=v*x[i];
            }
            need(q>=-1.e-10&&Double.isFinite(q));
            return Math.max(0.,q);
        }
        void issue(Note n){
            double sum=0.;
            for(int j=0;j<DIM;j++)sum+=weights[j]*n.x[j];
            n.variance=direction(n.x);n.score=sum;
            n.probability=1./(1.+StrictMath.exp(-Math.max(-30.,Math.min(30.,sum))));
            n.selected=sum>0.&&sum*sum>n.variance;
        }
        void accept(Note n,int win){
            // The derivative is at the issued forecast. The inverse
            // incorporates any observations actually available by now.
            double q=direction(n.x);
            double v=n.probability*(1.-n.probability),z=1.+q*v;
            for(int i=0;i<DIM;i++){
                weights[i]+=ax[i]*(win-n.probability)/z;
                for(int j=0;j<=i;j++)inverse[j][i]=inverse[i][j]-=ax[i]*ax[j]*v/z;
            }
        }
    }
    final Hessian fit=new Hessian();
    final Race resolved=new Race(),late=new Race(),direct=new Race();
    final double[] basis=new double[SIDE],margin=new double[SIDE];
    int epoch,offered,forecast,observed,decisive,reversals,vetoes,opened,won,lost,shared;
    double evidence,high,spent;
    CircuitResponseR24(){reset();}
    void reset(){
        epoch++;fit.reset();resolved.clear();late.clear();direct.clear();
        evidence=high=0.;
    }
    static double cell(double[] x,int i,int j,int a,int b,int channel){
        return x[(i*K+a)*WIDTH+channel]+x[(j*K+b)*WIDTH+channel]
                -x[(i*K+b)*WIDTH+channel]-x[(j*K+a)*WIDTH+channel];
    }
    void encode(Note n,double[] x,Receipt before,Receipt after,int i,boolean additive){
        n.epoch=epoch;n.selected=false;
        n.paired=before.mask!=0&&after.mask!=0&&before.mask!=after.mask;
        if(!n.paired)return;
        Arrays.fill(basis,0.);Arrays.fill(margin,0.);basis[0]=margin[0]=1.;
        // Alignment of the two inputs, reversal symmetry, skew action
        // and dependence on the actual elapsed clock of the operator.
        for(int r=0;r<K;r++)for(int j=0;j<K;j++){
            int k=(r*K+j)*WIDTH;
            basis[1]+=x[k+L]*x[k+B];
            basis[2]+=x[k+R]*x[k+S];
            basis[3]+=x[k+D]*(x[k+L]*x[(j*K+r)*WIDTH+B]-x[k+B]*x[(j*K+r)*WIDTH+L]);
            basis[4]+=x[k+H]*x[k+R];
        }
        basis[1]/=K-1.;basis[2]/=K-1.;basis[3]=soft(basis[3]);basis[4]/=K-1.;
        double total=0.;
        int in=after.mask&~before.mask,out=before.mask&~after.mask;
        // Condition each addition on an original removal. The remaining
        // position is not known yet, so integrate all legal opponents
        // with information weights at the issued two-input fit.
        for(int a=0;a<K;a++)if((in&(1<<a))!=0)
            for(int b=0;b<K;b++)if((out&(1<<b))!=0)for(int j=0;j<K;j++)if(j!=i){
                double z=before.value[K*i+a]+before.value[K*j+b]-before.value[K*i+b]-before.value[K*j+a];
                double p=1./(1.+StrictMath.exp(-z)),w=p*(1.-p);total+=w;
                margin[1]+=w*cell(x,i,j,a,b,D);
                margin[2]+=w*cell(x,i,j,a,b,M);
                margin[3]+=w*cell(x,i,j,a,b,S);
                margin[4]+=w*(cell(x,i,j,a,b,T)+cell(x,i,j,a,b,R));
            }
        need(total>0.);
        for(int j=1;j<SIDE;j++)margin[j]=soft(margin[j]/total);
        outer(n,basis,margin,additive);
        issue(n);
    }
    void issue(Note n){
        need(n.epoch==epoch&&n.paired);
        fit.issue(n);offered++;if(n.selected)forecast++;
    }
    static double soft(double x){return x/(1.+Math.abs(x));}
    static void outer(Note n,double[] basis,double[] margin,boolean additive){
        for(int a=0;a<SIDE;a++)for(int b=0;b<SIDE;b++)
            n.x[a*SIDE+b]=additive&&a!=0&&b!=0?0.:basis[a]*margin[b];
    }
    double grade(Note n,boolean delayed){
        if(!n.selected||n.epoch!=epoch)return 0.;
        var local=delayed?late:direct;
        if(local.n>=K&&local.win<local.loss&&local.likelihood<0.){vetoes++;return 0.;}
        return Math.max(0.,Math.min(resolved.value(),resolved.rank-CircuitElectionR24.COST-CHARGE));
    }
    boolean accept(Note n,Receipt a,Receipt b,int y,boolean delayed,boolean used){
        if(!n.paired||n.epoch!=epoch)return false;
        observed++;
        int x=(a.mask>>>y)&1,z=(b.mask>>>y)&1;
        if(n.selected){
            resolved.update(a,b,y);(delayed?late:direct).update(a,b,y);
            if(used){
                opened++;if(x<z)won++;else if(z<x)lost++;else shared++;
            }
        }
        if(x==z)return false;
        decisive++;
        fit.accept(n,z);
        double delta=StrictMath.log(2.*(z==1?n.probability:1.-n.probability));
        evidence+=delta;spent+=delta;high=Math.max(high,evidence);
        if(high-evidence>=CHARGE){reversals++;reset();}
        return true;
    }
    int[] facts(){
        need(forecast<=offered&&observed<=offered&&decisive<=observed&&reversals<=decisive
                &&opened==won+lost+shared&&opened<=forecast&&Double.isFinite(spent));
        return new int[]{offered,forecast,observed,decisive,reversals,vetoes,opened,won,lost,shared};
    }
}
