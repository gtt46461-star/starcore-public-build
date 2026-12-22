package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/**
 * Learn the two ends of a whole-field transfer together. In each disjoint
 * TRAIN prefix a target is a permutation Y from physical position to the
 * previous position of the revealed member. U and V are historical maps
 * known before this forecast. C(U,V) counts the edges of U Y V' in that
 * frame. A row and a column always receive one observation per issue.
 *
 * I01 estimates the cross-block inner product of the departures from a
 * uniform transfer. I02 projects onto antisymmetric matrices first: the
 * net current along directed cycles, cancelling reversible exchanges.
 * Each statistic uses one and the same issue set for all designs. No
 * top-three hit, betting return or per-position winner enters discovery.
 * The identified pair still has to face each single-arm law in the two
 * subsequent blocks and every normal selection gate.
 */
final class FieldAxesR24 {
    static final String ABI="DISJOINT_FIELD_TRANSFER_1";
    static final int CELLS=K*K,MIN=16,SIDES=1+2*MAX_LAG;
    static final long FIXED=4194304L;
    private FieldAxesR24(){}
    static int signed(int index){
        return index==0?0:(index%2==0?-index/2:(index+1)/2);
    }
    static int wordAt(int i){return i==0?0:extend(0,signed(i));}

    static final class Selection {
        final int row,column;
        final double both,first,second,identity;
        Selection(int i,int j,double score,double a,double b,double base){
            row=signed(i);column=signed(j);both=score;first=a;second=b;identity=base;
        }
        double incremental(){return both-Math.max(0.,Math.max(identity,Math.max(first,second)));}
    }

    static final class Block {
        final int width;
        final int[] counts;
        final int[][] map,after;
        final int[] inverse=new int[K],scratch=new int[K];
        int n;
        Block(int lag){
            if(lag<1||lag>MAX_LAG)throw new IllegalArgumentException("FIELD_AXES_DEPTH");
            width=1+2*lag;
            counts=new int[width*width*CELLS];
            map=new int[width][K];after=new int[width][K];
        }
        void add(ReplayDatasetR27 data,int t,int[] label){
            if(!ReplayDatasetR27.legal(label)||visible(data,t,(width+1)/2)<(width+1)/2)
                throw new IllegalArgumentException("FIELD_AXES_SOURCE");
            int[] before=data.draws[t-1];
            for(int i=0;i<K;i++)inverse[before[i]-1]=i;
            for(int v=0;v<width;v++){
                BoardProgramR24.map(data,t,wordAt(v),map[v],scratch);
                for(int i=0;i<K;i++)after[v][i]=map[v][inverse[label[i]-1]];
            }
            int offset=0;
            for(int u=0;u<width;u++){
                if((u&15)==0)CooperativeContinuationR26.poll();
                int[] rows=map[u];
                for(int v=0;v<width;v++,offset+=CELLS){
                    int[] cols=after[v];
                    for(int i=0;i<K;i++)counts[offset+K*rows[i]+cols[i]]++;
                }
            }
            n++;
        }
        void collect(BoardGrowthR24 g,int from,int end){
            int depth=(width+1)/2;
            for(int t=from+depth;t<end;t++){
                if((t&31)==0)CooperativeContinuationR26.poll();
                if(g.allowed(t,end)&&visible(g.c.data,t,depth)==depth)add(g.c.data,t,g.c.labels[t]);
            }
        }
        double overlap(Block other,int i,int j,boolean flow){
            if(width!=other.width||n==0||other.n==0)throw new IllegalArgumentException("FIELD_AXES_CALENDAR");
            int offset=(i*width+j)*CELLS;
            long num=0;
            if(flow){
                for(int u=0;u<K;u++)for(int v=0;v<u;v++){
                    int a=offset+u*K+v,b=offset+v*K+u;
                    num+=(long)(counts[a]-counts[b])*(other.counts[a]-other.counts[b]);
                }
                return num/(2.*n*other.n);
            }
            for(int a=offset;a<offset+CELLS;a++)num+=(long)counts[a]*other.counts[a];
            return (num-(long)n*other.n)/((double)n*other.n);
        }
        Selection identify(Block other,boolean flow){
            if(n<MIN||other.n<MIN)return null;
            double[] left=new double[width],right=new double[width];
            double base=overlap(other,0,0,flow);
            for(int k=1;k<width;k++){
                left[k]=overlap(other,k,0,flow);
                right[k]=overlap(other,0,k,flow);
            }
            Selection best=null;double gain=0.;boolean tied=false;
            for(int a=1;a<width;a++){
                CooperativeContinuationR26.poll();
                for(int b=1;b<width;b++){
                    // Two distinct time edges. The identity and both
                    // single-arm references use exactly the same disclosures.
                    if((a+1)/2==(b+1)/2)continue;
                    double joint=overlap(other,a,b,flow);
                    if(joint<=0.)continue;
                    double delta=joint-Math.max(0.,Math.max(base,Math.max(left[a],right[b])));
                    if(delta>gain+1e-12){
                        best=new Selection(a,b,joint,left[a],right[b],base);
                        gain=delta;tied=false;
                    }else if(Math.abs(delta-gain)<=1e-12)tied=true;
                }
            }
            return tied?null:best;
        }
    }
    static int available(BoardGrowthR24 g,int from,int end){
        int[] ages=new int[MAX_LAG+2];
        for(int t=from+1;t<end;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            if(g.allowed(t,end))ages[Math.min(t-from,visible(g.c.data,t,MAX_LAG+1))]++;
        }
        int total=0;
        for(int n=MAX_LAG+1;n>=3;n--)if((total+=ages[n])>=MIN)return n-1;
        return 0;
    }
    static Selection learn(BoardGrowthR24 g,boolean flow,Map<String,Object> record){
        var c=g.c;
        int start=c.split.trainFrom,end=c.split.trainTo;
        var clock=new BoardCalendarR24(c,start,end,MAX_LAG+1,24);
        int cut=clock.cut(1,8),stop=clock.cut(1,4);
        int depth=Math.min(available(g,start,cut),available(g,cut,stop));
        record.put("probe",ABI);record.put("positions",1023);
        record.put("objective",flow?"ANTISYMMETRIC_CURRENT":"CENTERED_TRANSPORT");
        record.put("split",Arrays.asList(start,cut,stop,end));
        record.put("maxLag",depth);
        if(depth<2){record.put("discovery","INSUFFICIENT_HISTORY");return null;}
        Block left=new Block(depth),right=new Block(depth);
        left.collect(g,start,cut);right.collect(g,cut,stop);
        record.put("periods",Arrays.asList(left.n,right.n));
        record.put("cellsPerPeriod",CELLS);record.put("directions",4*depth*(depth-1));
        var pair=left.identify(right,flow);
        if(pair==null){record.put("discovery","NO_UNIQUE_INCREMENT");return null;}
        record.put("discovery","CROSS_BLOCK_PAIR");
        record.put("arguments",Arrays.asList(pair.row,pair.column));
        record.put("agreement",Arrays.asList(pair.both,pair.first,pair.second,pair.identity));
        return pair;
    }
}
