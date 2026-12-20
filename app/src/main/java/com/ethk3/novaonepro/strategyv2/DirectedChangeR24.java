package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.InnovationTransportR24.*;

/**
 * Online cross-covariance of pre-issue error states and the subsequently
 * observed rank axes at the target. The regression is fitted on previous
 * settlements only. At most one incoming edge per response axis gets a
 * vote. The Gaussian description-length comparison only chooses features
 * for search. It is not a test of qualification or a future p-value.
 *
 * A signed change is tested on the *issued* conditional categorical
 * probabilities for the two orientations of this learned field. One
 * predictive log ratio per revealed issue, even if all axes are active.
 */
final class DirectedChangeR24 {
    private final double[] mx=new double[R],sx=new double[R],my=new double[D],sy=new double[D];
    private final double[] covariance=new double[R*D],delta=new double[R];
    private final double[] value=new double[D],peak=new double[D];
    private final int[] source=new int[D];
    private int count;
    private double reversal;

    void reset(){
        count=0;reversal=0.;
        for(double[] a:new double[][]{mx,sx,my,sy,covariance})Arrays.fill(a,0.);
    }
    // Welford bivariate moments. No raw outcome is retained.
    void update(Receipt ticket,int winner){
        if(!ticket.hasPrevious)return;
        double[] x=ticket.state,y=ticket.x;
        count++;
        for(int i=0;i<R;i++){
            double dx=x[1+i]-mx[i];
            mx[i]+=dx/count;
            sx[i]+=dx*(x[1+i]-mx[i]);delta[i]=dx;
        }
        for(int j=0;j<D;j++){
            double observed=y[winner*D+j],dy=observed-my[j];
            my[j]+=dy/count;sy[j]+=dy*(observed-my[j]);
            double b=observed-my[j];
            for(int i=0;i<R;i++)covariance[i*D+j]+=delta[i]*b;
        }
    }

    void forecast(Receipt ticket){
        ticket.dominant=-1;ticket.links=0;ticket.offset=0.;
        Arrays.fill(ticket.shift,0.);
        if(!ticket.hasPrevious||count<3)return;
        // Two extra regression parameters (selected edge and coefficient)
        // cost log(R*D) and .5 log(n+1). Ridge protects tiny variances.
        double penalty=StrictMath.log(R*D)+.5*StrictMath.log1p(count);
        double threshold=-StrictMath.expm1(-2.*penalty/count);
        Arrays.fill(source,-1);Arrays.fill(peak,threshold);
        for(int i=0;i<R;i++)for(int j=0;j<D;j++){
            double xy=covariance[i*D+j];
            double explained=xy*xy/((1.+sx[i])*(1.+sy[j]));
            if(explained>peak[j]){peak[j]=explained;source[j]=i;}
        }
        double strongest=0.;
        Arrays.fill(value,0.);
        for(int j=0;j<D;j++){
            int i=source[j];if(i<0)continue;
            int link=i*D+j;
            double beta=covariance[link]/(1.+sx[i]);
            double gain=-.5*count*StrictMath.log1p(-peak[j])-penalty;
            double movement=beta*(ticket.state[1+i]-mx[i]);
            value[j]=movement*(-StrictMath.expm1(-gain))*count/(1.+sy[j]);
            if(gain>strongest){strongest=gain;ticket.dominant=link;}
            ticket.links++;
        }
        if(ticket.links==0)return;
        double positive=0.,negative=0.;
        for(int i=0;i<K;i++){
            double raw=0.;
            for(int j=0;j<D;j++)raw+=ticket.x[i*D+j]*value[j];
            // Limit the impact of collinear axes on a single event. Both
            // alternatives are frozen before the winning slot is visible.
            double z=raw/StrictMath.sqrt(ticket.links);
            double tilt=StrictMath.copySign(StrictMath.log(StrictMath.abs(z)+StrictMath.sqrt(1+z*z)),z);
            ticket.shift[i]=tilt;
            positive+=StrictMath.exp(tilt);negative+=StrictMath.exp(-tilt);
        }
        ticket.offset=StrictMath.log(positive/negative);
    }
    // Log likelihood ratio of the opposite orientation against the
    // precommitted one. There is no update without a saved edge.
    boolean change(Receipt ticket,int winner){
        if(ticket.links==0)return false;
        reversal=Math.max(0.,reversal+ticket.offset-2*ticket.shift[winner]);
        return reversal>StrictMath.log(2.+count);
    }
}
