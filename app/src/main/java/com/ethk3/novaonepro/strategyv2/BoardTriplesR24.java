package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.CELL;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.SPANS;

/**
 * K3 overlap in the part of the 120-set space orthogonal to EVERY
 * singleton and pair incidence. Each position has a 120-set field of
 * symbols and each symbol a second 120-set field of competing positions.
 * We project each horizon separately before measuring the overlap.
 * Labels, selectors, and archived realized returns have no input here.
 */
final class BoardTriplesR24 {
    private BoardTriplesR24(){}
    static final String OP="field_triplet_overlap";
    static final String NAME="三码组合与三位置组合的独立贡献";
    static final String IDEA="把每行与每列的 120 种三元组合扣除单项及成对贡献，分别比较短中期和长期的剩余共同支持。";

    // For W[triple,pair]=1(pair contained in triple), the least-squares
    // residual of x_i*x_j*x_k is x_i*x_j*x_k - a_ij - a_ik - a_jk.
    // Let b=W' x, s_i=sum_{j!=i} a_ij. The normal equation is
    // (K-4)*a_ij+s_i+s_j=b_ij. Its vertex sums cost K*(K-1)/2 edges.
    // Centring each vector before cubing removes only lower-order terms.
    // Store x on the diagonal and a in the strict upper triangle.
    static void fit(double[] p,int start,int stride,int span,double[] axis,double[] s){
        double total=0.,power=0.;
        for(int i=0;i<K;i++){
            double v=axis[i*K+i]=p[start+i*stride]-1./K;
            total+=v;power+=v*v;
        }
        // Shrink the direction when its norm is below the nominal
        // multinomial sampling noise of a horizon. No preferred digit.
        double scale=1./StrictMath.sqrt(power+(1.-1./K)/span);
        for(int i=0;i<K;i++)axis[i*K+i]*=scale;
        total*=scale;
        Arrays.fill(s,0.);double sum=0.;
        for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
            double u=axis[i*K+i],v=axis[j*K+j];
            double b=axis[i*K+j]=u*v*(total-u-v);
            s[i]+=b;s[j]+=b;sum+=2.*b;
        }
        sum/=3.*(K-2);
        for(int i=0;i<K;i++)s[i]=(s[i]-sum)/(2.*K-6.);
        for(int i=0;i<K;i++)for(int j=i+1;j<K;j++)
            axis[i*K+j]=(axis[i*K+j]-s[i]-s[j])/(K-4.);
    }

    static double residual(double[] x,int i,int j,int k){
        return x[i*K+i]*x[j*K+j]*x[k*K+k]-x[i*K+j]-x[i*K+k]-x[j*K+k];
    }

    // Equality of complete sets. Count each triple exactly once and
    // credit only its three members. The downstream projection removes
    // support common to an entire row or column. Both signs are learned.
    static void shared(BoardGeometryR24 state,int h){
        boolean transpose=(h&1)==1;
        int first=h&~1,step=transpose?K:1;
        Arrays.fill(state.out,0.);
        double[] a=state.work,b=state.other;
        for(int site=0;site<K;site++){
            int start=transpose?site:site*K;
            fit(state.table,first*CELL+start,step,SPANS[first],a,state.r);
            fit(state.table,(first+1)*CELL+start,step,SPANS[first+1],b,state.r);
            for(int i=0;i<K-2;i++)for(int j=i+1;j<K-1;j++)for(int k=j+1;k<K;k++){
                double v=residual(a,i,j,k)*residual(b,i,j,k);
                state.out[start+i*step]+=v;
                state.out[start+j*step]+=v;
                state.out[start+k*step]+=v;
            }
        }
    }
}
