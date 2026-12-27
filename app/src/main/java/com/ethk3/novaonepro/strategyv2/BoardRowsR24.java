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
        Arrays.fill(work,0.);
        for(int i=0;i<K;i++){
            if((masks[i]&~MASK)!=0||Integer.bitCount(masks[i])!=3)
                throw new IllegalArgumentException("R24_FIELD_GEOMETRY");
            work[N*i]=1.;
        }
        // The maximum excluding one row is the runner-up only for its
        // winning row. Equal maxima retain a second copy. Walk columns in
        // issue order so the pressure and spill sums keep their old order.
        for(int j=0;j<K;j++){
            double first=0.,second=0.;
            int best=-1;
            for(int i=0;i<K;i++){
                double a=p[i*K+j];
                if(a>first||Double.isNaN(a)){
                    second=first;first=a;best=i;
                }else second=Math.max(second,a);
            }
            for(int i=0;i<K;i++){
                int b=N*i;
                double a=p[i*K+j],alt=i==best?second:first;
                if((masks[i]&(1<<j))!=0){
                    work[b]=Math.min(work[b],a);
                    work[b+1]+=alt-a;
                }else{
                    work[b+2]=Math.max(work[b+2],a);
                    work[b+5]+=Math.max(0.,a-alt);
                }
            }
        }
        for(int i=0;i<K;i++){
            int m=masks[i],b=N*i;
            // Reversing the row pair swaps the two factors of the same
            // product. Earlier opponents have already contributed in order.
            for(int r=i+1;r<K;r++){
                int other=masks[r],u=m&~other,v=other&~m;
                int shared=Integer.bitCount(m&other);
                work[b+4]+=shared;
                work[N*r+4]+=shared;
                double left=0.,right=0.;
                for(int j=0;j<K;j++){
                    int a=((u>>>j)&1)-((v>>>j)&1);
                    left+=a*p[i*K+j];right-=a*p[K*r+j];
                }
                double pair=left*right;
                work[b+3]+=pair;
                work[N*r+3]+=pair;
            }
            work[b]-=work[b+2];
            work[b+2]=work[b+4];
            work[b+4]=t==0?0:Integer.bitCount(members(t-1,i)&m);
            for(int k=0;k<N;k++)mean[k]+=work[b+k];
        }
        for(int i=0;i<K;i++){
            int bits=masks[i];
            for(int k=0;k<N;k++)if(K*work[N*i+k]>mean[k]+1e-14)bits|=1<<(k+K);
            matrix[t*K+i]=(char)bits;
        }
    }
}
