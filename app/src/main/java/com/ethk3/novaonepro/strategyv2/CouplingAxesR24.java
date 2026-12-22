package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import java.util.*;

/**
 * Training-only choice of coordinates for new conditional programs.
 * Each recorded outcome updates a 10 x 10 joint table per source slot.
 * In the categorical table both coordinates are symbols. In the orbit
 * table the coordinates are cycle length and the previous location of
 * the target. Further tables track edges, matching contexts and paths. Remove both
 * marginals before comparing two disjoint intervals. A stable association
 * contributes with the same sign; a reversal pays a negative contribution.
 */
final class CouplingAxesR24 {
    static final int K=10,D=K*K;
    static final int[] WIDTH={10,100,360,1000,2000,4000,8000};
    static boolean usable(EvalContextR27 c,int t,int end){
        var d=c.data;
        if(t>=end||!inputsKnown(c,t))return false;
        if(d.legacyIdentityR31)return true;
        long before=d.causal.before(t);
        long cut=d.causal.before(end);
        return cut>before&&d.recordedDrawKnownByR341(t,cut);
    }
    static final class Table {
        final int[] row=new int[K],col=new int[K],joint=new int[D];
        int count;
        void add(int x,int y){joint[K*x+y]++;row[x]++;col[y]++;count++;}
        double centered(int i){
            return joint[i]-row[i/K]*(double)col[i%K]/count;
        }
        double agreement(Table tail){
            if(count<5||tail.count<5)return 0.;
            double xy=0.,xx=count,yy=tail.count;
            for(int i=0;i<D;i++){
                double x=centered(i),y=tail.centered(i);
                xy+=x*y;xx+=x*x;yy+=y*y;
            }
            return xy/StrictMath.sqrt(xx*yy);
        }
    }
    static final int SYMBOL=0,CYCLE=1,EDGE=2,MATCH=3,PATH=4,SURFACES=5;

    // Calendar boundaries depend on whether the inputs were actually
    // available before each prediction. Never inspect an outcome value or
    // shift a cut to rescue a weak result. No example crosses a gap.
    static boolean inputsKnown(EvalContextR27 c,int t){
        var d=c.data;
        if(t<3||!d.consecutive(t,3)||d.causal.placeholder(t))return false;
        if(d.legacyIdentityR31)return true;
        long before=d.causal.before(t);
        return before>0&&d.recordedDrawKnownByR341(t-3,before)
                &&d.recordedDrawKnownByR341(t-2,before)&&d.recordedDrawKnownByR341(t-1,before);
    }
    static int[] boundaries(EvalContextR27 c){
        int start=c.split.trainFrom,end=c.split.trainTo,n=0;
        if(ReplayEvaluatorR27.allowedRowsR24(end)!=end)throw new IllegalArgumentException("R24_COUPLING_SCOPE");
        for(int t=start;t<end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(inputsKnown(c,t))n++;
        }
        if(n<240)return null;
        int a=start,b=start,count=0;
        for(int t=start;t<end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(!inputsKnown(c,t))continue;
            count++;
            if(count==(int)(2L*n/5))a=t+1;
            if(count==(int)(4L*n/5)){b=t+1;break;}
        }
        return new int[]{a,b};
    }

    final double[][] effect=new double[SURFACES][K];
    final int[] support=new int[WIDTH.length],right=new int[WIDTH.length];
    final int[] sources=new int[3];
    int eligible;
    private static int orbit(int[] move,int source){
        int v=move[source],n=1;
        while(v!=source){
            if(n>=K)throw new IllegalArgumentException("R24_COUPLING_NONPERMUTATION");
            n++;v=move[v];
        }
        return n-1;
    }
    static final class Frame {
        final int[] old=new int[K],now=new int[K],move=new int[K],older=new int[K];
        final int[] keys=new int[K*SURFACES];
        void read(ReplayDatasetR27 d,int target,int t){
            int[] a=d.draws[t-2],b=d.draws[t-1];
            for(int j=0;j<K;j++){
                old[a[j]-1]=j;now[b[j]-1]=j;older[d.draws[t-3][j]-1]=j;
            }
            for(int j=0;j<K;j++)move[j]=old[b[j]-1];
            for(int j=0;j<K;j++){
                keys[SYMBOL*K+j]=b[j]-1;
                keys[CYCLE*K+j]=orbit(move,j);
                keys[EDGE*K+j]=move[j];
                keys[MATCH*K+j]=(move[target-1]+move[j])%K;
                keys[PATH*K+j]=move[older[a[j]-1]];
            }
        }
        int coordinate(int axis,int digit){return axis<K?digit:now[digit];}
        void learn(Table[] cells,int y){
            for(int i=0;i<cells.length;i++)cells[i].add(keys[i],coordinate(i,y));
        }
    }
    CouplingAxesR24(EvalContextR27 c,int target,int start,int end){
        if(target<1||target>K||start<c.split.trainFrom||end>c.split.trainTo||start>=end
                ||ReplayEvaluatorR27.allowedRowsR24(end)!=end)throw new IllegalArgumentException("R24_COUPLING_SCOPE");
        var d=c.data;
        int run=0;
        for(int t=start;t<end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(!usable(c,t,end)){run=0;continue;}
            eligible++;run++;
            for(int h=0;h<WIDTH.length;h++)if(run>=WIDTH[h])right[h]=t+1;
        }
        if(eligible<10)return;
        // Each scale uses the last complete uninterrupted interval, with
        // a penalty for age in actual issue ordinals. A late batch can no
        // longer make all coordinates equal by blanking the last month.
        var frame=new Frame();
        Table[][][] cells=new Table[WIDTH.length][2][K*SURFACES];
        for(int h=0;h<WIDTH.length;h++)if(right[h]>0)
            for(Table[] side:cells[h])for(int j=0;j<side.length;j++)side[j]=new Table();
        for(int t=start;t<end;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            boolean prepared=false;
            for(int h=0;h<WIDTH.length;h++){
                int w=WIDTH[h],lag=right[h]-t;
                if(lag<=0||lag>w)continue;
                if(!prepared){frame.read(d,target,t);prepared=true;}
                frame.learn(cells[h][lag>w/2?0:1],c.labels[t][target-1]-1);
                support[h]++;
            }
        }
        for(int h=0;h<WIDTH.length;h++){
            if(right[h]==0)continue;
            if(support[h]!=WIDTH[h])throw new IllegalStateException("R24_COUPLING_GAP");
            long age=d.ordinals[end-1]-d.ordinals[right[h]-1];
            double reliability=WIDTH[h]/(100.+WIDTH[h]+age);
            for(int r=0;r<SURFACES;r++)for(int j=0;j<K;j++){
                int q=K*r+j;
                effect[r][j]+=reliability*cells[h][0][q].agreement(cells[h][1][q]);
            }
        }
    }

    // The categorical solver and the ranking solver use different
    // observation spaces. For ranking, a source is itself a permutation
    // edge. The third coordinate must then add a higher-order relation.
    int third(int k,boolean rank){
        int h=effect[PATH][k]>effect[MATCH][k]?PATH:MATCH;
        return !rank&&effect[EDGE][k]>effect[h][k]?EDGE:h;
    }
    Node[] inputs(boolean rank){
        int i=sources[0]-1,k=sources[2]-1;
        String first=!rank?ReceiptMatrixR24.TRANSITION:
                effect[SYMBOL][i]>0.&&effect[EDGE][i]>0.?PermutationLearnerR24.NET:PermutationLearnerR24.ROUTE;
        int h=third(k,rank);
        String third=h==PATH?TemporalMatrixR24.PATH:h==MATCH?TemporalMatrixR24.MATCH:RegimeSwitchR24.OP;
        return new Node[]{op("zscore",leaf(first,sources[0])),op("zscore",leaf(ReceiptMatrixR24.ORBIT,sources[1])),
                op("zscore",leaf(third,sources[2]))};
    }
}
