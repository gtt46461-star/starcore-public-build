package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeNetworkR24.Receipt;

/**
 * Learn adjacent log-odds increments, not a global hit-rate multiplier.
 * The sufficient statistics are all nine nested rank sets. Their Fisher
 * matrix has nonzero off-diagonals because they refer to ONE outcome.
 * A smooth monotone map preserves the issued order, including every tie.
 * Changing a target marginal this way is equivalent to multiplying each
 * target-row weight in the permanent by its new/old marginal ratio.
 */
final class OrdinalCalibrationR24 {
    static final int N=K-1;
    static final class Note {
        final int[] order=new int[K];
        final double[] derivative=new double[N],mass=new double[N];
        int generation;
        boolean valid;
    }
    final double[] saved=new double[K],gaps=new double[N],weights=new double[N],gradient=new double[N],step=new double[N];
    final double[][] precision=new double[N][N],triangular=new double[N][N];
    int generation,steps;
    OrdinalCalibrationR24(){clear();}
    void clear(){
        Arrays.fill(weights,0.);
        for(int i=0;i<N;i++){Arrays.fill(precision[i],0.);precision[i][i]=1.;}
        generation++;steps=0;
    }
    void apply(Receipt r){
        Note a=r.note;int[] order=a.order;
        a.generation=generation;a.valid=r.mask!=0;
        if(!a.valid)return;
        for(int i=0;i<K;i++){
            need(r.p[i]>0.&&Double.isFinite(r.p[i]));
            int j=i;
            while(j>0&&r.p[order[j-1]]<r.p[i]){order[j]=order[j-1];j--;}
            order[j]=i;
        }
        need(r.mask==((1<<order[0])|(1<<order[1])|(1<<order[2])));
        double scale=0.;
        for(int j=0;j<N;j++){
            double d=StrictMath.log(r.p[order[j]])-StrictMath.log(r.p[order[j+1]]);
            gaps[j]=d;scale+=d*d;
        }
        if(scale<=1.e-22){a.valid=false;return;}
        scale=StrictMath.sqrt(scale);
        System.arraycopy(r.p,0,saved,0,K);
        double z=0.,sum=1.;
        r.p[order[0]]=1.;
        for(int j=0;j<N;j++){
            double gap=gaps[j],derivative=0.;
            if(gap>0.){
                // hypot(d,u)+u is positive and equals d at u=0.
                // Use its conjugate on the subtractive branch.
                double axis=gap/scale,h=1.+Math.abs(weights[j])/3.;
                double u=axis*weights[j]/h,d=StrictMath.hypot(gap,u);
                double v=u>=0.?d+u:gap*gap/(d-u);
                derivative=v/d*axis/(h*h);
                z-=v;
            }
            a.derivative[j]=derivative;
            sum+=r.p[order[j+1]]=StrictMath.exp(z);
        }
        double mass=0.;
        for(int j=0;j<K;j++){
            mass+=r.p[order[j]]/=sum;
            if(j<N)a.mass[j]=Math.min(1.,mass);
        }
        need(Math.abs(mass-1.)<1.e-12);
        // A compressed gap can disappear in floating-point arithmetic.
        // In that event retain the original rank and claim no calibration.
        for(int i=0;i<N;i++)if(gaps[i]>0.&&!(r.p[order[i]]>r.p[order[i+1]])){
            System.arraycopy(saved,0,r.p,0,K);a.valid=false;break;
        }
    }
    boolean observe(Note a,int y){
        if(!a.valid||generation!=a.generation)return false;
        int hit=0;
        for(int i=0;i<N;i++){
            if(a.order[i]==y)hit=1;
            gradient[i]=a.derivative[i]*(hit-a.mass[i]);
            for(int j=0;j<=i;j++){
                // P(rank<=j AND rank<=i) = P(rank<=j) for j<=i.
                double v=precision[i][j]+=a.derivative[i]*a.derivative[j]*a.mass[j]*(1.-a.mass[i]);
                for(int h=0;h<j;h++)v-=triangular[i][h]*triangular[j][h];
                if(i==j){need(v>0.);triangular[i][i]=StrictMath.sqrt(v);}
                else triangular[i][j]=v/triangular[j][j];
            }
        }
        for(int i=0;i<N;i++){
            double v=gradient[i];
            for(int j=0;j<i;j++)v-=triangular[i][j]*step[j];
            step[i]=v/triangular[i][i];
        }
        for(int i=N-1;i>=0;i--){
            double v=step[i];
            for(int j=i+1;j<N;j++)v-=triangular[j][i]*step[j];
            step[i]=v/triangular[i][i];
            weights[i]+=step[i];need(Double.isFinite(weights[i]));
        }
        steps++;return true;
    }
}
