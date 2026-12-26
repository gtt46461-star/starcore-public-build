package com.ethk3.novaonepro;

import java.io.*;
import java.util.Arrays;

/**
 * Isolated public slow model. Each component is a law on permutations, not
 * ten independent draws. A board with m matches has mass 3^m/Z. Restricting
 * one or two sites leaves a smaller board with some distinguished edges
 * removed. This makes both single-ticket and joint probabilities exact.
 */
final class SlowFilter {
    static final String ABI="R35.permutation.12lag.2flow.lambda2.share015.v1";
    static final int K=15;
    private static final double SHARE=.015;
    private static final double[][] Z=new double[11][11];
    private static final double[] POWER=new double[11];
    static {
        // Expanding the product of (1+2*indicator) gives
        // Z(n,r)=Z(n,r-1)+2*Z(n-1,r-1), where Z(n,0)=n!.
        Z[0][0]=1;POWER[0]=1;
        for(int n=1;n<=10;n++){
            POWER[n]=3*POWER[n-1];Z[n][0]=n*Z[n-1][0];
            for(int r=1;r<=n;r++)Z[n][r]=Z[n][r-1]+2*Z[n-1][r-1];
        }
    }
    private static void check(boolean ok){if(!ok)throw new IllegalArgumentException("R35_SLOW_LAW");}
    static void permutation(int[] y){
        check(y!=null&&y.length==10);int seen=0;
        for(int k:y){check(k>=0&&k<10);seen|=1<<k;}
        check(seen==1023);
    }
    static final class Inputs {
        private final byte[] boards=new byte[K*10],inverse=new byte[K*10];
        Inputs(VisibleMatrixSnapshot m){
            for(int lag=1;lag<=12;lag++)for(int site=0;site<10;site++)
                set(lag,site,m.token(lag,site));
            // Transport the latest token along the last one- and two-step
            // site permutations. Both hypotheses are fixed before the label.
            for(int site=0;site<10;site++)for(int step=1;step<=2;step++){
                int destination=inverse[10+boards[10*(step+1)+site]];
                set(12+step,destination,boards[10+site]);
            }
            validate();
        }
        Inputs(DataInput in)throws IOException{
            for(int j=1;j<K;j++)for(int d=0;d<10;d++)set(j,d,in.readUnsignedByte());
            validate();
        }
        void write(DataOutput out)throws IOException{out.write(boards,10,boards.length-10);}
        int token(int component,int site){return boards[10*component+site];}
        private void set(int j,int d,int k){
            check(k>=0&&k<10);boards[j*10+d]=(byte)k;inverse[j*10+k]=(byte)d;
        }
        private void validate(){
            for(int j=1;j<K;j++)for(int d=0;d<10;d++)check(inverse[j*10+token(j,d)]==d);
        }
        double likelihood(int j,int[] draw){
            if(j==0)return 1d/Z[10][0];
            int m=0;for(int i=0;i<10;i++)if(token(j,i)==draw[i])m++;
            return POWER[m]/Z[10][10];
        }
        double single(int j,int site,int digit){
            if(j==0)return .1;
            return (token(j,site)==digit?3*Z[9][9]:Z[9][8])/Z[10][10];
        }
        double pair(int j,int d,int a,int e,int b){
            if(d==e)return a==b?single(j,d,a):0;
            if(a==b)return 0;
            if(j==0)return 1d/90;
            int removed=(1<<d)|(1<<e)|(1<<inverse[10*j+a])|(1<<inverse[10*j+b]);
            int matches=(token(j,d)==a?1:0)+(token(j,e)==b?1:0);
            return POWER[matches]*Z[8][10-Integer.bitCount(removed)]/Z[10][10];
        }
    }
    private final double[] posterior;
    final long count;
    SlowFilter(){
        count=0;posterior=new double[K];Arrays.fill(posterior,1d/K);
    }
    private SlowFilter(long count,double[] w){
        this.count=count;posterior=w;
        check(count>=0&&count<Long.MAX_VALUE&&w.length==K);
        double total=0;
        for(double x:w){check(x>0d&&x<=1d);total+=x;}
        check(Math.abs(total-1d)<1e-12);
    }
    double weight(int j){return posterior[j];}
    private double prior(int j){return (1-SHARE)*posterior[j]+SHARE/K;}
    void write(DataOutput out)throws IOException{
        out.writeLong(count);for(double x:posterior)out.writeDouble(x);
    }
    static SlowFilter read(DataInput in)throws IOException{
        long count=in.readLong();double[] p=new double[K];
        for(int j=0;j<K;j++)p[j]=in.readDouble();
        return new SlowFilter(count,p);
    }
    double[] predict(Inputs x){
        double[] result=new double[100];
        for(int j=0;j<K;j++){
            double w=prior(j);
            for(int i=0;i<100;i++)result[i]+=w*x.single(j,i/10,i%10);
        }
        return result;
    }
    double both(Inputs x,int a,int b){
        int d=a>>>10,e=b>>>10,sa=a&1023,sb=b&1023;
        check(d<10&&e<10&&Integer.bitCount(sa)==3&&Integer.bitCount(sb)==3);
        double mass=0;
        for(int j=0;j<K;j++){
            double sum=0;
            for(int i=sa;i!=0;i&=i-1)for(int k=sb;k!=0;k&=k-1)
                sum+=x.pair(j,d,Integer.numberOfTrailingZeros(i),e,Integer.numberOfTrailingZeros(k));
            mass+=prior(j)*sum;
        }
        return mass;
    }
    SlowFilter applyReceipt(Inputs original,int[] draw){
        permutation(draw);double[] w=new double[K];double norm=0;
        for(int j=0;j<K;j++){
            w[j]=prior(j)*original.likelihood(j,draw);norm+=w[j];
        }
        check(Double.isFinite(norm)&&norm>0);
        for(int j=0;j<K;j++)w[j]/=norm;
        return new SlowFilter(count+1,w);
    }
}
