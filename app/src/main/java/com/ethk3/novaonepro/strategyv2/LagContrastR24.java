package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;

/** One matched difference per issue and target, not one observation per
 * possible edge or pair of positions. The two donor horizons are equal.
 * Comparing against a second donor cancels query-only difficulty. Remove
 * first-order alignment and the donor's stationary-slot indicator before
 * attributing any explanatory power to the remaining two coordinates.
 * These are formation statistics, never performance or qualification. */
final class LagContrastR24 {
    static final int P=6;
    static final class Normal {
        final double[] data=new double[P*P];
        int n;
        void add(int[] z){
            for(int j=0;j<P;j++)if(z[j]!=0)
                for(int i=0;i<=j;i++)data[j*P+i]+=z[j]*z[i];
            n++;
        }
        int quotient(double[] a){
            System.arraycopy(data,0,a,0,data.length);
            int rank=0;
            for(int i=0;i<3;i++){
                double norm=a[i*P+i];
                if(norm<=Math.max(1.,data[i*P+i])*1.e-10)continue;
                rank++;
                for(int k=i+1;k<P;k++){
                    double b=a[k*P+i]/norm;
                    for(int j=i+1;j<=k;j++)a[k*P+j]-=b*a[j*P+i];
                }
            }
            return rank;
        }
    }
    static final class Fit {
        double beta,local,training,transport,confirmation;
        final double[] a=new double[P*P];
        final int[] rank=new int[3];
        boolean solve(Normal[] moments){
            if(moments[0].n<2*P||moments[1].n<2*P)return false;
            for(int j=0;j<3;j++){
                // An absent or singular third block rejects the chosen
                // hypothesis. It must never surface the runner-up.
                if(j==2&&moments[j].n<2*P)break;
                rank[j]=moments[j].quotient(a);
                double x=a[3*P+3],y=a[4*P+3],z=a[4*P+4];
                double u=a[5*P+3],v=a[5*P+4],w=a[5*P+5];
                if(x+z<1.e-8||w<1.e-8){if(j==2)break;return false;}
                if(j==0){
                    // The two residuals have different scales. Use their
                    // own design energies to regularize the full 2x2 fit.
                    double b=1.+P/(double)moments[0].n;
                    double l=b*x+1.e-9,h=b*z+1.e-9,det=l*h-y*y;
                    if(det<=0.)return false;
                    beta=(h*u-y*v)/det;local=(l*v-y*u)/det;
                }
                // No training of this coefficient in the two later blocks.
                double gain=(2.*(u*beta+v*local)-x*beta*beta-2.*y*beta*local-z*local*local)/w;
                require(Double.isFinite(gain));
                if(j==0)training=gain;
                if(j==1)transport=gain;
                if(j==2)confirmation=gain;
            }
            return training>0.;
        }
    }
    final int[][] first=new int[K][P];
    final int[] other=new int[P],q=new int[K],truth=new int[K];
    final boolean oriented;
    final Normal[][] cells=new Normal[K][3];
    LagContrastR24(boolean exterior){
        oriented=exterior;
        for(var target:cells)Arrays.setAll(target,i->new Normal());
    }
    void begin(LagWordR24.Coordinates path,int a,int t){
        for(int p=0;p<K;p++)truth[p]=path.inverse[a*K+path.data.draws[t][p]-1];
    }
    void donor(LagWordR24.Coordinates path,int a,int j,int r,int fold,boolean second){
        int now=K*a,old=K*j,f=0,c=0;
        for(int p=0;p<K;p++){
            int k=q[p]=path.back[old+path.permutation[now+p]];
            if(p==k)f++;
            else if(k<p&&q[k]==p)c++;
        }
        int pair=LagProjectionR24.pair(f,c,oriented);
        for(int p=0;p<K;p++){
            int digit=path.data.draws[r][p]-1;
            int slot=path.inverse[old+digit];
            boolean matched=oriented?path.permutation[now+truth[p]]==path.permutation[old+slot]:truth[p]==slot;
            int[] z=second?other:first[p];
            z[0]=f;z[1]=q[p]==p?1:0;z[2]=slot==p?1:0;
            z[3]=pair;z[4]=q[p]==p?f-1:q[q[p]]==p?(oriented?-1:1):0;
            z[5]=matched?1:0;
            if(second){
                for(int i=0;i<P;i++)z[i]=first[p][i]-z[i];
                cells[p][fold].add(z);
            }
        }
    }
    int rows(int fold){return cells[0][fold].n;}
}
