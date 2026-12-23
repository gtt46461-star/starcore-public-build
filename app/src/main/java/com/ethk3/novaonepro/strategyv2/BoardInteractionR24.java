package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardMotionTreeR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.CELL;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * Discover a change in how one whole-board movement modifies the response
 * to another. Marginal associations alone cannot explain a four-cell
 * contrast. The fitted pair, the two marginal controls and the pooled control
 * are all fixed before either verification interval opens.
 */
final class BoardInteractionR24 {
    static final String OP="field_interaction_tree",ABI="R24_FACTOR_CONTRAST_1";
    static final String NAME="整盘双因素条件树";
    static final String DETAIL="从四个窗口的整盘迁移中找出两项共同起作用的条件。前后训练段需出现方向一致的交互，"
            +"随后两段均要优于合并模型及两个单因素对照。新分支独立学习，校正权重由逐期误差决定。";
    static final int CODE=80,LIMIT=FEATURES+FEATURES*(FEATURES-1)/2;
    static final long EXTRA=8192L;
    private BoardInteractionR24(){}
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return OP.equals(BoardPreferenceR24.base(n));
    }
    static int index(int i,int j){
        if(i<0||j<=i||j>=FEATURES)throw new IllegalArgumentException("R24_FACTOR_PAIR");
        return FEATURES+j*(j-1)/2+i;
    }
    static int second(int code){
        if(code<FEATURES||code>=LIMIT)throw new IllegalArgumentException("R24_FACTOR_INDEX");
        int j=1;while(FEATURES+j*(j+1)/2<=code)j++;
        return j;
    }
    static int first(int code){int j=second(code);return code-FEATURES-j*(j-1)/2;}
    static int quadrant(double dx,double dy){
        if(!Double.isFinite(dx)||!Double.isFinite(dy))return -1;
        return (dx>0.?2:0)|(dy>0.?1:0);
    }
    static int group(int q){return q<0?-1:q==0||q==3?0:1;}
    static int branch(double[] x,int code,double cut,double other){
        if(code<FEATURES)return Double.isFinite(x[code])?(x[code]<=cut?0:1):-1;
        return group(quadrant(x[first(code)]-cut,x[second(code)]-other));
    }
    /** Keep one bit vector and one complete permutation for each of the
     * disjoint discovery dates. No capture from the validation blocks. */
    static final class Fit {
        final int[] above=new int[GROW],labels=new int[GROW*K];
        int excluded;
        void observe(int row,double[] threshold,double[] values,int[] y){
            int mask=0;
            for(int i=0;i<FEATURES;i++){
                if(!Double.isFinite(threshold[i])||!Double.isFinite(values[i]))excluded|=1<<i;
                else if(values[i]>threshold[i])mask|=1<<i;
            }
            above[row]=mask;
            System.arraycopy(y,0,labels,K*row,K);
        }
        // Difference of differences is zero for P(Y|a,b)=M+U(a)+V(b),
        // even when the four quadrants have very different support.
        static double contrast(int[] v,int[] n,int offset,int k){
            return v[offset*CELL+k]/(double)n[offset]-v[(offset+1)*CELL+k]/(double)n[offset+1]
                    -v[(offset+2)*CELL+k]/(double)n[offset+2]+v[(offset+3)*CELL+k]/(double)n[offset+3];
        }
        static double agreement(int[] cells,int[] counts){
            double a=0.,b=0.;
            for(int q=0;q<4;q++){
                if(counts[q]<2||counts[q+4]<2)return 0.;
                a+=1./counts[q];b+=1./counts[q+4];
            }
            double dot=0.;
            for(int k=0;k<CELL;k++)dot+=contrast(cells,counts,0,k)*contrast(cells,counts,4,k);
            return dot/StrictMath.sqrt(a*b);
        }
        Contrast propose(double[] cut){
            int[] cells=new int[8*CELL],n=new int[8],kept=new int[cells.length],sizes=new int[8];
            double best=0.;int id=-1;
            for(int j=1;j<FEATURES;j++){
                if((j&7)==0)CooperativeContinuationR26.poll();
                for(int i=0;i<j;i++){
                    if(((1<<i|1<<j)&excluded)!=0)continue;
                    Arrays.fill(cells,0);Arrays.fill(n,0);
                    for(int t=0;t<GROW;t++){
                        int q=(t<GROW/2?0:4)+2*((above[t]>>>i)&1)+((above[t]>>>j)&1);
                        n[q]++;
                        for(int r=0;r<K;r++)cells[q*CELL+r*K+labels[t*K+r]]++;
                    }
                    double score=agreement(cells,n);
                    if(score>best){
                        best=score;id=index(i,j);
                        System.arraycopy(cells,0,kept,0,cells.length);
                        System.arraycopy(n,0,sizes,0,n.length);
                    }
                }
            }
            return id<0?null:new Contrast(id,cut[first(id)],cut[second(id)],kept,sizes,best);
        }
    }
    /** Winning against the pooled prediction alone is insufficient
     * when one factor already explains the apparent effect. */
    static final class Contrast extends Proposal {
        final double agreement;
        final double[][] marginal=new double[4][CELL];
        final double[][] edge=new double[2][2],variance=new double[2][2];
        final int[][] support=new int[2][4];
        Contrast(int id,double firstCut,double secondCut,int[] counts,int[] n,double score){
            super(id,firstCut,secondCut);
            agreement=score;
            // Same symmetric prior in every comparison. Each distribution
            // is a mixture of permutation matrices and the uniform board.
            fit(both,counts,n,15);
            fit(left,counts,n,9);fit(right,counts,n,6);
            fit(marginal[0],counts,n,3);fit(marginal[1],counts,n,12);
            fit(marginal[2],counts,n,5);fit(marginal[3],counts,n,10);
        }
        static void fit(double[] p,int[] cells,int[] sizes,int include){
            int total=0;Arrays.fill(p,1.);
            for(int i=0;i<8;i++)if((include&(1<<(i%4)))!=0){
                total+=sizes[i];
                for(int k=0;k<CELL;k++)p[k]+=cells[i*CELL+k];
            }
            for(int k=0;k<CELL;k++)p[k]/=(total+K);
        }
        @Override void verify(int branch,double[] x,int[] outcome){
            int q=quadrant(x[first(index)]-cut,x[second(index)]-other);
            int block=settled/BLOCK;
            if(q<0||branch!=group(q)||block>1)throw new IllegalStateException("R24_FACTOR_OWNER");
            support[block][q]++;
            double[] pred=branch==0?left:right;
            for(int a=0;a<2;a++){
                double[] control=marginal[a==0?q/2:2+q%2];
                compare(outcome,pred,control,edge[block],variance[block],a);
            }
            super.verify(branch,x,outcome);
        }
        @Override boolean wins(){
            if(!super.wins())return false;
            for(int b=0;b<2;b++){
                for(int n:support[b])if(n<2)return false;
                for(int a=0;a<2;a++)if(!(edge[b][a]>StrictMath.sqrt(variance[b][a])))return false;
            }
            return true;
        }
        @Override double lower(){
            double min=super.lower();
            for(int b=0;b<2;b++)for(int a=0;a<2;a++)min=Math.min(min,edge[b][a]);
            return min;
        }
    }
}
