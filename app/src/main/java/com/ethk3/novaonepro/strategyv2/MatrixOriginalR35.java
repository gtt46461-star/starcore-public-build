package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.research.slowstage.WindowMatrixR35;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** Replay the measured R930 SELECT cells from pinned rows. The recorded
 * target span and the lagged predecessor halo have different denominators.
 * This historical diagnostic has no live action or timing authority. */
final class MatrixOriginalR35 {
    private static final String POSITION="NUMBER_POSITION_COMPATIBILITY",FLOW="CROSS_POSITION_FLOW",
            REVERSE="REVERSE_REASONING";
    private static final int[] LAGS={1,2,5,10};
    private MatrixOriginalR35(){}

    /** Producer visits the ten actual transitions, avoiding a scan of all 100 edges per lag. */
    static void flow(ReplayDatasetR27 d,int from,int end,double[][] values,long[][] n){
        int[] source=new int[10],support=new int[4];
        for(int t=from;t<end;t++){
            if((t&63)==0)ExecutionBudgetR26.poll();
            for(int j=0;j<LAGS.length;j++){
                int lag=LAGS[j];
                if(!d.consecutive(t,lag))continue;
                support[j]++;
                for(int p=0;p<10;p++)source[d.draws[t-lag][p]-1]=p;
                for(int p=0;p<10;p++)values[p][4*source[d.draws[t][p]-1]+j]++;
            }
        }
        for(int p=0;p<10;p++)for(int col=0;col<40;col++){
            int count=support[col%4];n[p][col]=count;
            if(count>0)values[p][col]=values[p][col]/count-.1;
        }
    }
    // SELECT may contain historical data with a different calendar or
    // explicitly unknown timestamps. It is never a substitute for the live
    // freeze. For a scheduled source, the last admissible millisecond is
    // P+3999, even if the API returned early or late. Do not read a timestamp
    // from a following holdout row to determine this cutoff.
    private static long through(ReplayDatasetR27 d,int end){
        long opened=d.openTimeR31[end-1];
        check(opened>0&&opened<=Long.MAX_VALUE-4000L,"SELECT_END_CLOCK");
        long planned=StageClock.due(d.issues[end-1]);
        if(opened>=planned-999L&&opened<=planned+999L)return planned+3999L;
        // An off-calendar laboratory series is historical SELECT only. Its
        // time axis must remain internally consistent through the last row.
        return opened+3999L;
    }
    static void requireVisible(String kind,ReplayDatasetR27 d,int from,int end){
        if(d.legacyIdentityR31)return;
        long max=through(d,end),nominal=max-3999L;
        boolean scheduled=nominal==StageClock.due(d.issues[end-1]);
        int halo=FLOW.equals(kind)?10:REVERSE.equals(kind)?1:0;
        for(int i=Math.max(0,from-halo);i<end;i++){
            if((i&63)==0)ExecutionBudgetR26.poll();
            if(i<from){
                // Only predecessors that actually feed a supported pair count.
                boolean used=false;
                for(int lag:LAGS)if(lag<=halo&&i+lag>=from&&i+lag<end&&d.consecutive(i+lag,lag))used=true;
                if(!used)continue;
            }
            long expected=nominal-60000L*(d.ordinals[end-1]-d.ordinals[i]);
            if(!d.recordedDrawKnownByR341(i,max)||d.openTimeR31[i]<expected-999L||d.openTimeR31[i]>expected+999L
                    ||scheduled&&d.knownAtR31[i]<expected)
                throw new IllegalArgumentException("R35_MATRIX_INPUT_NOT_VISIBLE");
        }
    }
    private static WindowMatrixR35.Cut common(ReplayDatasetR27 d,int from,int end){
        // No synthetic timestamp is assigned to legacy data. It is rechecked
        // by the direct enumerator, with no recorded-window claim.
        int width=end-from;
        if(width<11||d.legacyIdentityR31||!d.consecutive(end-1,width-1))return null;
        long bound=through(d,end);
        WindowMatrixR35 ring=new WindowMatrixR35(width);
        int[] zeroBased=new int[10];
        for(int i=from;i<end;i++){
            if((i&63)==0)ExecutionBudgetR26.poll();
            for(int p=0;p<10;p++)zeroBased[p]=d.draws[i][p]-1;
            ring.append(d.ordinals[i],d.knownAtR31[i],zeroBased);
        }
        return ring.cut(d.ordinals[end-1]+1,bound+1);
    }
    static void verify(String kind,Map<?,?> frame,EvalContextR27 ctx){
        if(!POSITION.equals(kind)&&!FLOW.equals(kind)&&!REVERSE.equals(kind))return;
        MatrixContractR24 original=new MatrixContractR24(kind,frame);
        ReplayDatasetR27 d=ctx.data;
        int end=ctx.split.selectTo,from=REVERSE.equals(kind)?ctx.split.selectFrom:Math.max(ctx.split.selectFrom,end-256);
        check(ctx.labels==d.draws&&from>=0&&from<end&&end<=d.size(),"ORIGINAL_SELECT");
        check(original.through==d.ordinals[end-1]&&number(original.details.get("fromOrdinal"))==d.ordinals[from]
                &&original.calendar==end-from,"ORIGINAL_CALENDAR");
        equal(d.datasetHash,original.dataset,"ORIGINAL_DATASET");
        requireVisible(kind,d,from,end);
        if(REVERSE.equals(kind)){
            int p=(int)number(original.details.get("targetPosition"))-1;
            int q=(int)number(original.details.get("sourcePosition"))-1;
            int[][] hits=new int[10][10];int[] support=new int[10];
            for(int i=from;i<end;i++){
                if(i==0||d.ordinals[i]-d.ordinals[i-1]!=1)continue;
                int x=d.draws[i-1][q]-1,y=d.draws[i][p]-1;
                support[x]++;hits[y][x]++;
            }
            for(int x=0;x<10;x++)for(int y=0;y<10;y++){
                check(original.counts[y][x]==support[x],"REVERSE_ORIGINAL_SUPPORT");
                if(support[x]>0)near(original.values[y][x]*(support[x]+10)-1,hits[y][x]);
            }
            return;
        }
        WindowMatrixR35.Cut cut=common(d,from,end);
        if(POSITION.equals(kind)){
            int[][] observed=new int[10][10];
            for(int i=from;i<end;i++)for(int p=0;p<10;p++)observed[d.draws[i][p]-1][p]++;
            for(int k=0;k<10;k++)for(int p=0;p<10;p++){
                near(original.values[k][p]*(end-from+10)-1,observed[k][p]);
                if(cut!=null)check(cut.count(10*p+k)==observed[k][p],"POSITION_TRANSPOSE");
            }
            return;
        }
        for(int j=0;j<4;j++){
            int lag=LAGS[j],support=0;
            int[] counts=new int[100],halo=new int[100];
            for(int i=from;i<end;i++){
                if((i&63)==0)ExecutionBudgetR26.poll();
                int prior=i-lag;
                if(prior<0||d.ordinals[i]-d.ordinals[prior]!=lag)continue;
                support++;
                for(int q=0;q<10;q++)for(int p=0;p<10;p++)if(d.draws[prior][q]==d.draws[i][p]){
                    counts[10*q+p]++;
                    if(prior<from)halo[10*q+p]++;
                }
            }
            for(int q=0;q<10;q++)for(int p=0;p<10;p++){
                int col=4*q+j,cell=10*q+p;
                check(original.counts[p][col]==support,"FLOW_ORIGINAL_SUPPORT");
                if(support>0)near((original.values[p][col]+.1)*support,counts[cell]);
                if(cut!=null)check(cut.count(100+j*100+cell)+halo[cell]==counts[cell],"FLOW_INTERNAL_AND_HALO");
            }
        }
    }
}
