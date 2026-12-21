package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TripleFitR24.*;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;

public final class TripleFitR24Test {
    @Test public void omittedTermsStayOutOfScoresAndTheWholeCurvatureMatrix(){
        for(int j=0;j<D;j++)for(int k=0;k<D;k++){
            int v=0;for(int[] row:WALSH)v+=row[j]*row[k];
            assertEquals(j==k?D:0,v);
        }
        for(int k=0;k<3;k++){
            var b=new TripleFitR24(without(k));
            double[] p=new double[2*K];
            for(int i=0;i<89;i++){
                int cell=i*7%8;
                b.issue(cell,p,0);b.issue(cell^(1<<k),p,K);
                for(int j=0;j<K;j++)assertEquals(p[j],p[K+j],0.);
                b.update(cell,p,0,(i/3)%K,true,true);
            }
            for(int i=0;i<D;i++)if((i&(1<<k))!=0){
                for(int j=0;j<D;j++)assertEquals(0.,b.inverse[i*D+j],0.);
                for(int j=0;j<K;j++)assertEquals(0.,b.theta[j*D+i],0.);
            }
        }
    }
    static double[] normalize(double[] z){
        double[] out=z.clone();double total=0.;
        for(int k=0;k<K;k++)total+=out[k]=Math.exp(z[k]);
        for(int k=0;k<K;k++)out[k]/=total;
        return out;
    }
    @Test public void frozenConditionalRankGradientIsExactAndProper(){
        var b=new TripleFitR24(EVERYTHING);
        double[] z={.7,-.2,.13,-.85,.25,-.65,-.49,.62,-.03,.14};
        double[] p=normalize(z),total=new double[K];
        for(int y=0;y<K;y++){
            b.derivative(p,0,y,true);
            double[] g=b.g.clone();
            for(int j=0;j<K;j++){
                double h=1.e-5;
                var left=z.clone();var right=z.clone();left[j]-=h;right[j]+=h;
                double slope=(b.derivative(normalize(right),0,y,true)-b.derivative(normalize(left),0,y,true))/(2.*h);
                assertEquals(slope,g[j],1.e-9);total[j]+=p[y]*g[j];
            }
        }
        assertArrayEquals(new double[K],total,1.e-12);
    }
    @Test public void woodburyMatchesDirectAccumulationAfterEveryObservation(){
        var b=new TripleFitR24(LOWER);
        double[] p=new double[K],f=new double[D*D];
        for(int i:b.active)f[i*D+i]=D;
        for(int t=0;t<180;t++){
            int x=(t*t+3*t+1)%8;
            b.issue(x,p,0);double high=0.;
            for(double v:p)high=Math.max(high,v*(1.-v));
            for(int i:b.active)for(int j:b.active)f[i*D+j]+=2.*high*WALSH[x][i]*WALSH[x][j];
            b.update(x,p,0,t%10,false,true);
            for(int i:b.active)for(int j:b.active){
                double sum=0.;
                for(int k:b.active)sum+=b.inverse[i*D+k]*f[k*D+j];
                assertEquals(i==j?1.:0.,sum,3.e-12);
            }
        }
        assertFalse(Arrays.equals(b.theta,new double[D*K]));
    }
    @Test public void onlyTheThirdMixedDifferenceCanRecoverAUniformInteraction(){
        int[] hits=new int[2];
        int[] kind={LOWER,EVERYTHING};
        for(int b=0;b<kind.length;b++){
            var f=new TripleFitR24(kind[b]);double[] p=new double[K];
            int cells=0;
            for(int t=0;t<3000;t++){
                int x=(t*3+t/8)%8,y=2+((Integer.bitCount(x)&1)*3)+t/8%3;
                f.issue(x,p,0);
                if(t>=2040){
                    double delta=p[2]+p[3]+p[4]-p[5]-p[6]-p[7];
                    if(delta*(y>=5?-1.:1.)>.3)hits[b]++;
                    cells|=1<<x;
                }
                f.update(x,p,0,y,true,true);
            }
            assertEquals(255,cells);
        }
        assertEquals(0,hits[0]);assertEquals(960,hits[1]);
    }
}
