package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.CELL;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.*;

/**
 * Induce coordinates, not a target position, from the TRAIN prefix.
 * A change of rows and the inverse change of columns agree about fixed
 * points but need not agree about the other ninety assignments. Compare
 * their conditional responses on two non-overlapping calendar intervals.
 * No rank, hit, selected position or outcome from the later race is used.
 */
final class BoardMotionAxesR24 {
    static final String KEY="conditionalTransportAxes";
    static final int CUES=4,WORDS=2*MAX_LAG,ARMS=2*WORDS;
    static final long HEAP=640L<<10,WORK=65536;
    static int signed(int j){return (j&1)==0?j/2+1:-(j/2+1);}
    static final class Segment {
        // A whole permutation is one response. All transforms use exactly
        // the same eligible dates, including those with the longest lag.
        final int[] matrix=new int[ARMS*CELL*(CUES+1)],cue=new int[CUES];
        final long[] sum=new long[CUES],square=new long[CUES];
        final int[] location=new int[K],recent=new int[K],earlier=new int[K];
        final BoardPairAxesR24 pairs;
        Segment(){this(false);}
        Segment(boolean paired){pairs=paired?new BoardPairAxesR24():null;}
        int n;
        void add(int[][] stream,int[] y,int t){
            long a=movement(stream[t-3],stream[t-2]),b=movement(stream[t-2],stream[t-1]);
            Arrays.fill(cue,0);
            for(int i=0;i<K;i++){
                int u=at(a,i),v=at(b,i);
                cue[0]+=BoardMotionTreeR24.cycle(i,b);
                if(u==v)cue[1]++;
                if(at(b,u)==i)cue[2]++;
                if(at(b,u)==at(a,v))cue[3]++;
                recent[stream[t-1][i]-1]=i;
            }
            for(int j=0;j<CUES;j++){sum[j]+=cue[j];square[j]+=(long)cue[j]*cue[j];}
            if(pairs!=null)pairs.add(cue);
            for(int i=0;i<K;i++)location[i]=recent[y[i]-1];
            for(int lag=1;lag<=MAX_LAG;lag++){
                int[] past=stream[t-1-lag],current=stream[t-1];
                for(int i=0;i<K;i++)earlier[past[i]-1]=i;
                int q=2*(lag-1);
                for(int i=0;i<K;i++){
                    int j=location[i];
                    point(q,earlier[current[i]-1],j);
                    point(q+1,recent[past[i]-1],j);
                    point(WORDS+q,i,earlier[y[i]-1]);
                    point(WORDS+q+1,i,recent[past[j]-1]);
                }
            }
            n++;
        }
        private void point(int arm,int i,int j){
            if(pairs!=null)pairs.point(arm,i*K+j);
            int x=arm*(CUES+1)*CELL+i*K+j;
            matrix[x]++;
            for(int f=0;f<CUES;f++)matrix[x+=CELL]+=cue[f];
        }
        double sd(int f){return StrictMath.sqrt(Math.max(0.,(double)n*square[f]-(double)sum[f]*sum[f]));}
        // Frobenius product of the two centered cross-moments. For
        // independent responses its expectation is zero even for a
        // persistent marginal preference. A reversal contributes negatively.
        double agreement(Segment other,int arm){
            if(pairs!=null)return BoardPairAxesR24.agreement(this,other,arm);
            if(n<K||other.n<K)return Double.NEGATIVE_INFINITY;
            double score=0.;
            int start=arm*(CUES+1)*CELL;
            for(int f=0;f<CUES;f++){
                double denom=sd(f)*other.sd(f);if(!(denom>0.))continue;
                double dot=0.;
                for(int k=start;k<start+CELL;k++){
                    int j=k+(f+1)*CELL;
                    double u=matrix[j]-matrix[k]*((double)sum[f]/n);
                    double v=other.matrix[j]-other.matrix[k]*((double)other.sum[f]/other.n);
                    dot+=u*v;
                }
                score+=dot/denom;
            }
            return score;
        }
    }
    final Segment earlier,later;
    int row,column;
    double rowFit,colFit;
    BoardMotionAxesR24(BoardGrowthR24 g,int start,int fit,int a,int b){
        this(g,start,fit,a,b,false);
    }
    BoardMotionAxesR24(BoardGrowthR24 g,int start,int fit,int a,int b,boolean paired){
        earlier=new Segment(paired);later=new Segment(paired);
        if(start<g.c.split.trainFrom||fit>g.c.split.trainTo||fit<=start||ReplayEvaluatorR27.allowedRowsR24(fit)!=fit)
            throw new IllegalArgumentException("R24_TREE_AXIS_CUTOFF");
        var d=g.c.data;
        int middle=start+(fit-start)/2;
        for(int t=start+MAX_LAG+1;t<fit;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            if(!g.allowed(t,t<middle?middle:fit)||visible(d,t,MAX_LAG+1)<MAX_LAG+1)continue;
            (t<middle?earlier:later).add(d.draws,g.c.labels[t],t);
        }
        if(paired){earlier.pairs.prepare(earlier);later.pairs.prepare(later);}
        row=a;column=b;
        for(int k=0;k<WORDS;k++){
            double x=earlier.agreement(later,k),y=earlier.agreement(later,WORDS+k);
            if(x>rowFit){row=signed(k);rowFit=x;}
            if(y>colFit){column=signed(k);colFit=y;}
        }
    }
    List<Object> evidence(){
        return Arrays.asList(earlier.n,later.n,row,column,Double.toHexString(rowFit),Double.toHexString(colFit));
    }
}
