package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * One immutable row of matching geometry per position per issue, before
 * labels are visible. The low ten bits store the issued K3. The other six
 * compare each row to the simultaneous board, with no absolute site index
 * in the coordinate system. The selected row is never re-optimized here.
 */
final class BoardRowsR24 {
    static final String[] AXES={"局部边界","替代分配压力","候选拥挤","相互排斥",
            "跨期保留","边际外溢"};
    static final int N=6, MASK=(1<<K)-1;
    final char[] matrix;
    private final double[] work=new double[N*K],mean=new double[N];
    BoardRowsR24(int n){
        matrix=new char[Math.multiplyExact(K,n)];
    }
    int members(int t,int i){return matrix[t*K+i]&MASK;}
    int coordinates(int t,int i){return matrix[t*K+i]>>>K;}
    void capture(int t,double[] p,int[] masks){
        Arrays.fill(mean,0.);
        for(int i=0;i<K;i++){
            int row=i*K,m=masks[i];
            if((m&~MASK)!=0||Integer.bitCount(m)!=3)throw new IllegalArgumentException("R24_FIELD_GEOMETRY");
            double inside=1.,outside=0.,shadow=0.,spill=0.;
            for(int j=0;j<K;j++){
                double a=p[row+j],alt=0.;
                for(int r=0;r<K;r++)if(r!=i)alt=Math.max(alt,p[K*r+j]);
                if((m&(1<<j))!=0){
                    inside=Math.min(inside,a);
                    shadow+=alt-a;
                }else{
                    outside=Math.max(outside,a);
                    spill+=Math.max(0.,a-alt);
                }
            }
            int crowd=0;
            double exclusion=0.;
            for(int r=0;r<K;r++)if(r!=i){
                // For each competing assignment, contrast its two exclusive
                // sets in *both* probability rows. Shared cells cancel.
                int other=masks[r],u=m&~other,v=other&~m;
                crowd+=Integer.bitCount(m&other);
                double left=0.,right=0.;
                for(int j=0;j<K;j++){
                    int a=((u>>>j)&1)-((v>>>j)&1);
                    left+=a*p[row+j];right-=a*p[K*r+j];
                }
                exclusion+=left*right;
            }
            int old=t==0?0:members(t-1,i);
            int b=N*i;
            work[b]=inside-outside;
            work[b+1]=shadow;
            work[b+2]=crowd;
            work[b+3]=exclusion;
            work[b+4]=Integer.bitCount(old&m);
            work[b+5]=spill;
            for(int k=0;k<N;k++)mean[k]+=work[b+k];
        }
        for(int i=0;i<K;i++){
            int bits=masks[i];
            for(int k=0;k<N;k++)if(K*work[N*i+k]>mean[k]+1e-14)bits|=1<<(k+K);
            matrix[t*K+i]=(char)bits;
        }
    }
}
