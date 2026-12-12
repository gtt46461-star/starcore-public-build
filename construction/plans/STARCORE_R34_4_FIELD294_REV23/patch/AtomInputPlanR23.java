package com.ethk3.novaonepro.strategyv2;
import com.ethk3.novaonepro.AtomReplayR27;
import java.util.Arrays;

/** Release candidate helper. Build once off the hot path over the immutable dataset.
 * Never overwrite an earlier dataset's cache. The caller must persist a new plan identity.
 */
public final class AtomInputPlanR23 {
    public static final String ABI="R23_RECORDED_CONSECUTIVE_ROWS_V1";
    private final int[] row;
    private final int[] depth;
    private final String source;
    public final String planHash;
    public final int trainRows,selectRows,shortOrLate,lateTrainLabels,lateSelectLabels;
    public final long boundary;
    public static AtomInputPlanR23 prepare(ReplayDatasetR27 data,long asOf){
        if(data==null||data.size()==0||data.size()>5000||data.rejectedRows!=0||asOf<=0)
            throw new IllegalArgumentException("R23_INPUT_DATASET");
        return new AtomInputPlanR23(data,SplitR27.of(data,null),asOf);
    }
    private AtomInputPlanR23(ReplayDatasetR27 d,SplitR27 s,long asOf){
        source=d.datasetHash;
        int[] r=new int[d.size()],w=new int[d.size()];
        int nt=0,ns=0,skip=0,lateT=0,lateS=0;
        if(s.selectFrom>=s.selectTo||s.trainTo!=s.selectFrom||s.selectTo>d.size()
                ||d.openTimeR31[s.selectFrom]<=5000)throw new IllegalStateException("R23_WAIT_SPLIT_CLOCK");
        long trainCut=Math.min(asOf,d.openTimeR31[s.selectFrom]-5000L);
        if(s.selectTo<d.size()&&d.openTimeR31[s.selectTo]<=5000)
            throw new IllegalStateException("R23_WAIT_HOLDOUT_CLOCK");
        long selectCut=s.selectTo==d.size()?asOf:Math.min(asOf,d.openTimeR31[s.selectTo]-5000L);
        if(trainCut>=selectCut)throw new IllegalStateException("R23_WAIT_LABEL_CUTOFF");
        boundary=selectCut;
        StringBuilder receipt=new StringBuilder(ABI).append('|').append(source).append('|').append(s.trainTo)
                .append('|').append(s.selectTo).append('|').append(trainCut).append('|').append(selectCut);
        for(int i=AtomReplayR27.MIN_ROWS;i<s.selectTo;i++){
            if((i&31)==0)ExecutionBudgetR26.poll();
            long at=d.openTimeR31[i]-5000L;
            if(at<=0)throw new IllegalStateException("R23_UNRECORDED_TARGET_CLOCK");
            int k=0;
            while(k<AtomReplayR27.HISTORY&&k<i){
                int j=i-k-1;
                if(d.ordinals[i]-d.ordinals[j]!=k+1||!d.recordedDrawKnownByR341(j,at))break;
                k++;
            }
            if(k<AtomReplayR27.MIN_ROWS){skip++;continue;}
            boolean training=i<s.trainTo;
            if(!d.recordedDrawKnownByR341(i,training?trainCut:selectCut)){
                if(training)lateT++;else lateS++;
                continue;
            }
            r[nt+ns]=i;w[nt+ns]=k;
            if(training)nt++;else ns++;
            receipt.append('|').append(i).append(':').append(k).append(':').append(training?'T':'S');
        }
        if(nt==0||ns==0)throw new IllegalStateException("R23_WAIT_VALID_TRAIN_SELECT");
        trainRows=nt;selectRows=ns;shortOrLate=skip;lateTrainLabels=lateT;lateSelectLabels=lateS;
        row=Arrays.copyOf(r,nt+ns);depth=Arrays.copyOf(w,nt+ns);
        planHash=StatsR27.sha256(receipt.toString());
    }
    public int sourceRow(int dense){return row[dense];}
    public int depth(int dense){return depth[dense];}
    public int rows(){return row.length;}
    public AtomReplayR27.VisibleFrame read(ReplayDatasetR27 frozen,int dense,String expected){
        if(!planHash.equals(expected)||!source.equals(frozen.datasetHash)||dense<0||dense>=row.length)
            throw new IllegalArgumentException("R23_INPUT_IDENTITY");
        int i=row[dense];
        AtomReplayR27.VisibleFrame v=AtomReplayR27.buildAsOf(frozen,i,frozen.openTimeR31[i]-5000L);
        if(v==null||v.frame.from!=depth[dense]||v.frame.rows()!=10)
            throw new IllegalStateException("R23_INPUT_CHANGED");
        return v;
    }
}
