package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/**
 * Disagreement geometry of two actual forecasts for one position. Neither a
 * digit nor a realized outcome is a feature. A tied digit occupies its whole
 * interval of ranks, so swapping its name with a peer carries no information.
 *
 * A and B are the two (possibly fractional) digit-to-rank permutations.
 * P=A'B transports slots from the first order to the second. It is doubly
 * stochastic even with ties. The tensor experiment uses the two conditional
 * ranks of each digit. The path experiment uses directed walks of P, P' and
 * their failure to commute with the best-three projection. These objects
 * distinguish forecasts with exactly the same top-three mass and overlap.
 */
final class OrderFieldR24 {
    static final int K=10,B=4,CELLS=K*K,DIM=32;
    private static final double[][] BASIS=contrasts();
    static void need(boolean b){if(!b)throw new IllegalArgumentException("R24_ORDER_FIELD");}
    private static double[][] contrasts(){
        // Monotone, head, top/bottom boundary, and extreme-vs-central.
        // Orthogonalize on the fixed ten slots, not on training labels.
        var q=new double[B][K];
        for(int i=0;i<K;i++){
            q[0][i]=2*i-9;q[1][i]=i==0?1:0;q[2][i]=i<3?1:0;
            q[3][i]=(2*i-9)*(2*i-9);
        }
        for(int j=0;j<B;j++){
            double mean=0.;
            for(double z:q[j])mean+=z/K;
            for(int i=0;i<K;i++)q[j][i]-=mean;
            for(int k=0;k<j;k++){
                double d=0.;
                for(int i=0;i<K;i++)d+=q[j][i]*q[k][i];
                for(int i=0;i<K;i++)q[j][i]-=d*q[k][i];
            }
            double n=0.;
            for(double z:q[j])n+=z*z;
            need(n>0.);
            for(int i=0;i<K;i++)q[j][i]/=StrictMath.sqrt(n);
        }
        return q;
    }
    static final class Chart {
        final int[] order=new int[K];
        final double[] slot=new double[CELLS];
        final double[][] coord=new double[K][B];
        double gap,head,spread;
        void read(double[] p){
            sort(p,order);Arrays.fill(slot,0.);
            double total=0.;
            for(double z:p){need(z>0.&&z<=1.);total+=z;}
            need(Math.abs(total-1.)<1.e-9);
            for(int i=0;i<K;){
                int end=i+1;
                while(end<K&&p[order[end]]==p[order[i]])end++;
                for(int j=i;j<end;j++){
                    int x=order[j];
                    Arrays.fill(coord[x],0.);
                    for(int t=i;t<end;t++){
                        slot[K*x+t]=1./(end-i);
                        for(int k=0;k<B;k++)coord[x][k]+=BASIS[k][t]/(end-i);
                    }
                }
                i=end;
            }
            head=p[order[0]]+p[order[1]]+p[order[2]];
            gap=p[order[2]]-p[order[3]];
            spread=p[order[0]]-p[order[9]];
        }
    }
    final Chart a=new Chart(),b=new Chart();
    final double[] p=new double[CELLS],square=new double[CELLS],cube=new double[CELLS];
    final double[][] x=new double[K][DIM];
    // Decreasing values. Ties retain the order used by live top3().
    static void sort(double[] p,int[] order){
        for(int i=0;i<K;i++){
            int j=i;
            while(j>0&&p[order[j-1]]<p[i]){order[j]=order[j-1];j--;}
            order[j]=i;
        }
    }
    static int mask(int[] order){return (1<<order[0])|(1<<order[1])|(1<<order[2]);}
    static void dot(double[] left,double[] right,double[] out,boolean transpose){
        Arrays.fill(out,0.);
        for(int i=0;i<K;i++)for(int r=0;r<K;r++){
            double value=left[transpose?K*r+i:K*i+r];
            if(value!=0.)for(int j=0;j<K;j++)out[K*i+j]+=value*right[K*r+j];
        }
    }
    private static double cut(int i){return i<3?1.:0.;}
    private void walks(int digit,double[] row){
        // For a permutation this is a point on the cycle beginning at
        // the digit's first rank. Averaging the starting ranks extends
        // the operator continuously to exact tie blocks.
        for(int i=0;i<K;i++){
            double w=a.slot[K*digit+i];
            if(w==0.)continue;
            for(int j=0;j<K;j++){
                int u=K*i+j,v=K*j+i;
                double gradient=cut(j)-cut(i);
                row[8]+=w*p[v]*BASIS[0][j];
                row[9]+=w*square[u]*BASIS[0][j];
                row[10]+=w*square[v]*BASIS[0][j];
                row[11]+=w*cube[u]*BASIS[0][j];
                row[12]+=w*p[u]*gradient;
                row[13]+=w*p[v]*gradient;
                row[14]+=w*square[u]*gradient;
                row[15]+=w*cube[u]*gradient;
                row[16]+=w*p[u]*p[v];
                row[17]+=w*square[u]*p[v];
                row[18]+=w*square[u]*square[v];
                row[19]+=w*p[u]*p[v]*gradient;
                row[20]+=w*p[v]*square[u]*gradient;
                row[21]+=w*p[u]*square[v]*gradient;
                row[22]+=w*p[v]*square[u]*(j-i)/K;
                row[23]+=w*p[u]*square[v]*(i-j)/K;
            }
        }
    }
    void prepare(double[] left,double[] right,boolean directed,boolean interaction,boolean shape){
        a.read(left);b.read(right);
        if(directed&&interaction){
            dot(a.slot,b.slot,p,true);dot(p,p,square,false);dot(square,p,cube,false);
        }
        for(int i=0;i<K;i++){
            double[] row=x[i],u=a.coord[i],v=b.coord[i];
            Arrays.fill(row,0.);
            System.arraycopy(u,0,row,0,B);System.arraycopy(v,0,row,B,B);
            if(!interaction)continue;
            if(directed)walks(i,row);
            else for(int j=0;j<B;j++)for(int k=0;k<B;k++)row[8+j*B+k]=u[j]*v[k];
            if(!shape)continue;
            // Coupling to the actual trigger geometry. The same
            // permutation can be harmless in a tie and costly in a split.
            double d=u[2]-v[2],s=u[0]-v[0];
            row[24]=d*a.gap;row[25]=s*b.gap;
            row[26]=d*(a.head-b.head);row[27]=s*(a.head-b.head);
            row[28]=s*(a.spread-b.spread);row[29]=d*(a.spread-b.spread);
            row[30]=d*row[14];row[31]=s*row[21];
        }
        for(int j=0;j<DIM;j++){
            double c=0.,ss=0.;
            for(int i=0;i<K;i++)c+=x[i][j]/K;
            for(int i=0;i<K;i++){x[i][j]-=c;ss+=x[i][j]*x[i][j];}
            // One frame, at most one unit of covariate energy per column.
            if(ss>1.)for(int i=0;i<K;i++)x[i][j]/=StrictMath.sqrt(ss);
        }
    }
    // Assign the original sorted bins to a new order. No rescaling or
    // softmax follows. The actual top 3 with ties must be measured again.
    static void transport(double[] base,int[] from,int[] to,double[] dst){
        need(dst!=base);
        for(int k=0;k<K;k++)dst[to[k]]=base[from[k]];
    }
}
