package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import java.util.Map;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/** Choose a temporal argument from two disjoint visible prefixes.
 * A draw contributes a single character in each representation. No
 * position is picked here. The executable must still face both later
 * segments of H_TRAIN, H_SELECT, and the ordinary confirmation gates.
 */
final class CohortDiscoveryR24 {
    private CohortDiscoveryR24(){}
    static void add(int[] relative,int[] score){
        int seen=0,one=0,two=0,three=0;
        for(int i=0;i<K;i++)if((seen&(1<<i))==0){
            int j=i,n=0;
            do{seen|=1<<j;j=relative[j];n++;}while(j!=i);
            if(n==1)one++;
            if(n==2)two++;
            if(n==3)three++;
        }
        int pairs=one*(one-1)/2+two;
        score[0]+=pairs-one;
        score[1]+=one*(one-1)*(one-2)/6+one*two+three-pairs;
        score[2]++;
    }
    static int[][] measure(BoardGrowthR24 g,int start,int end){
        int[][] sums=new int[2*MAX_LAG][3];
        int[] inverse=new int[K],actual=new int[K],relative=new int[K];
        for(int t=start;t<end;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            if(!g.allowed(t,end))continue;
            int depth=Math.min(t-start,visible(g.c.data,t,MAX_LAG+1));
            if(depth<2)continue;
            int[] previous=g.c.data.draws[t-1],y=g.c.labels[t];
            if(!ReplayDatasetR27.legal(y))throw new IllegalArgumentException("COHORT_LABEL");
            for(int i=0;i<K;i++)inverse[previous[i]-1]=i;
            for(int i=0;i<K;i++)actual[i]=inverse[y[i]-1];
            for(int lag=1;lag<depth;lag++){
                int[] earlier=g.c.data.draws[t-1-lag];
                // P maps the earlier slots to the most recent slots.
                // Compare P and its inverse with the observed movement.
                for(int i=0;i<K;i++)relative[inverse[earlier[i]-1]]=actual[i];
                add(relative,sums[2*lag-1]);
                for(int i=0;i<K;i++)relative[i]=inverse[earlier[actual[i]]-1];
                add(relative,sums[2*lag-2]);
            }
        }
        return sums;
    }
    static int propose(BoardGrowthR24 g,Map<String,Object> record){
        int start=g.c.split.trainFrom,end=g.c.split.trainTo;
        var clock=new BoardCalendarR24(g.c,start,end,MAX_LAG+1,24);
        int cut=clock.cut(1,8),stop=clock.cut(1,4);
        var left=measure(g,start,cut);
        var right=measure(g,cut,stop);
        record.put("split",Arrays.asList(start,cut,stop,end));
        record.put("views",Arrays.asList(45,120));
        record.put("positions",1023);
        int winner=0,order=0,tested=0;
        double best=0.;
        for(int i=0;i<left.length;i++){
            if(left[i][2]<16||right[i][2]<16)continue;
            tested++;
            for(int j=0;j<2;j++){
                double a=left[i][j]/StrictMath.sqrt(left[i][2]);
                double b=right[i][j]/StrictMath.sqrt(right[i][2]);
                if(a*b<=0.)continue;
                double strength=Math.min(Math.abs(a),Math.abs(b));
                if(strength<=best)continue;
                best=strength;order=j+2;winner=(i/2+1)*(i%2==0?1:-1);
                record.put("samples",Arrays.asList(left[i][2],right[i][2]));
                record.put("components",Arrays.asList(a,b));
            }
        }
        record.put("supportedDirections",tested);
        record.put("order",order);
        record.put("cue",winner);
        return winner;
    }
}
