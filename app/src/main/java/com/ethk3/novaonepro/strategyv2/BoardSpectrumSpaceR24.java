package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.CELL;

/**
 * Exact disintegration of the uniform distribution on S10. A class is a
 * set of complete legal outcomes. Edges within a class have their actual
 * combinatorial multiplicity. They are never ten independent samples.
 */
final class BoardSpectrumSpaceR24 {
    static final int TOTAL=3628800,BINS=1+K*(K-1)/2;
    final int[] size=new int[BINS];
    final int[][] edges=new int[BINS][CELL];
    final double[][] probability=new double[BINS][CELL];
    final boolean crossings;
    private static final class Order { static final BoardSpectrumSpaceR24 INSTANCE=new BoardSpectrumSpaceR24(true); }
    private static final class Orbit { static final BoardSpectrumSpaceR24 INSTANCE=new BoardSpectrumSpaceR24(false); }
    static BoardSpectrumSpaceR24 space(boolean crossings){return crossings?Order.INSTANCE:Orbit.INSTANCE;}

    private BoardSpectrumSpaceR24(boolean crossings){
        this.crossings=crossings;
        if(crossings)inversions();else cycles();
        int all=0;
        for(int b=0;b<BINS;b++){
            if(size[b]<1)throw new IllegalStateException("EMPTY_SPECTRUM_BIN");
            all+=size[b];
            for(int i=0;i<K;i++){
                int row=0,col=0;
                for(int j=0;j<K;j++){
                    int m=edges[b][i*K+j];row+=m;col+=edges[b][j*K+i];
                    if(m<0)throw new IllegalStateException("SPECTRUM_EDGE");
                    probability[b][i*K+j]=(double)m/size[b];
                }
                if(row!=size[b]||col!=size[b])throw new IllegalStateException("SPECTRUM_PROJECTION");
            }
        }
        if(all!=TOTAL)throw new IllegalStateException("SPECTRUM_CARDINALITY");
    }

    // F[mask][k] counts possible ordered prefixes. R counts completions,
    // including every crossing between the prefix and the suffix.
    // Choosing j after mask adds the number of already chosen larger ranks.
    private void inversions(){
        int full=(1<<K)-1;
        int[][] f=new int[1<<K][BINS],r=new int[1<<K][BINS];
        f[0][0]=r[full][0]=1;
        for(int m=0;m<full;m++){
            for(int missing=full^m;missing!=0;missing&=missing-1){
                int bit=missing&-missing,after=m|bit;
                int add=Integer.bitCount(m&-bit);
                for(int h=0;h<BINS-add;h++)f[after][h+add]+=f[m][h];
            }
        }
        for(int m=full-1;m>=0;m--){
            int row=Integer.bitCount(m);
            for(int missing=full^m;missing!=0;missing&=missing-1){
                int bit=missing&-missing,after=m|bit;
                int add=Integer.bitCount(m&-bit);
                int edge=row*K+Integer.numberOfTrailingZeros(bit);
                for(int h=0;h<BINS-add;h++){
                    int suffix=r[after][h];
                    if(suffix==0)continue;
                    r[m][h+add]+=suffix;
                    for(int k=0;k<BINS-h-add;k++)edges[k+h+add][edge]+=f[m][k]*suffix;
                }
            }
        }
        for(int b=0;b<BINS;b++){
            if(f[full][b]!=r[0][b])throw new IllegalStateException("SPECTRUM_ORDER");
            size[b]=f[full][b];
        }
    }

    // Anchor 0 is fixed before the reveal. Its orbit has length l.
    // The remaining n=10-l elements have c cycles, counted by unsigned
    // Stirling numbers of the first kind. A fixed non-anchor must be
    // outside the orbit, leaving one fewer residual element and cycle.
    static int bin(int length,int c){
        int n=K-length;
        return n==0?0:n*(n-1)/2+c;
    }
    private void cycles(){
        int[][] s=new int[K+1][K+1];
        s[0][0]=1;
        for(int n=1;n<=K;n++)for(int c=1;c<=n;c++)
            s[n][c]=s[n-1][c-1]+(n-1)*s[n-1][c];
        int ways=1;
        for(int length=1;length<=K;length++){
            int n=K-length;
            if(length>1)ways*=n+1;
            for(int c=n==0?0:1;c<=n;c++){
                int b=bin(length,c),total=size[b]=ways*s[n][c];
                int anchor=length==1?total:0;
                int jump=(total-anchor)/(K-1);
                int stay=n==0?0:ways*n*s[n-1][c-1]/(K-1);
                int other=(total-jump-stay)/(K-2);
                for(int i=0;i<K;i++)for(int j=0;j<K;j++)
                    edges[b][i*K+j]=i==0||j==0?(i==j?anchor:jump):(i==j?stay:other);
            }
        }
    }
    static int orbit(int[] p,int i){
        int n=1;
        for(int j=p[i];j!=i;j=p[j])if(++n>K)throw new IllegalArgumentException("NOT_PERMUTATION");
        return n;
    }
    int classify(int[] p,int pivot){
        int seen=0,rank=0;
        for(int j:p){
            if(j<0||j>=K||(seen&(1<<j))!=0)throw new IllegalArgumentException("SPECTRUM_INVALID_ROW");
            rank+=Integer.bitCount(seen>>>j);seen|=1<<j;
        }
        if(seen!=(1<<K)-1||pivot<0||pivot>=K)throw new IllegalArgumentException("SPECTRUM_INVALID_DIM");
        if(crossings)return rank;
        seen=0;int c=0;
        for(int i=0;i<K;i++)if((seen&(1<<i))==0){
            c++;
            int j=i;
            do{seen|=1<<j;j=p[j];}while(j!=i);
        }
        return bin(orbit(p,pivot),c-1);
    }
    static int reindex(int i,int pivot){return i==0?pivot:i==pivot?0:i;}
}
