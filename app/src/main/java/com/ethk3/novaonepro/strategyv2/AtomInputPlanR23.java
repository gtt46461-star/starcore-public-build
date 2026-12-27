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
    public final String source;
    private final ReplayDatasetR27 data;
    public final long asOf,trainBoundary,observedOrdinal;
    public final String observedThrough;
    public final int holdoutRows, trainTo, selectTo;
    public static final String MANIFEST=manifest();
    private static String manifest(){
        StringBuilder m=new StringBuilder("R24_PIT_ATOMS_GROUP7_ELIGIBLE165_POS10_MASK05_V1|")
                .append(CausalRowsR24.ABI).append('|').append(AtomNetR27.POSITION_INPUT_ABI);
        for(com.ethk3.novaonepro.GenesisSchemaRegistryR915.AtomSpec a:
                com.ethk3.novaonepro.GenesisSchemaRegistryR915.atoms()){
            m.append('|').append(HashingSU1.fields(a.id,a.name,a.group,a.windowSpec,a.valueType,a.valueRange,
                ""+a.version,a.leakagePolicy,a.updateTiming,a.evidenceStage,""+a.productionScoreEligible()));
        }
        return StatsR27.sha256(m.toString());
    }
    public String namespace(long revision){
        return namespace(source,planHash,asOf,revision,MANIFEST,trainRows,selectRows);
    }
    static String namespace(String src,String plan,long at,long revision,String features,int train,int select){
        if(revision<0||at<=0||train<=0||select<=0||train+select>5000)
            throw new IllegalArgumentException("R24_PLAN_REVISION");
        return HashingSU1.fields("R24_ATOMNET_DENSE_V1",ABI,AtomNetR27.POSITION_INPUT_ABI,
                HashingSU1.sha(src),HashingSU1.sha(plan),""+at,""+revision,HashingSU1.sha(features),
                SplitR27.TRAIN,""+train,SplitR27.SELECT,""+select);
    }
    private static ReplayDatasetR27 checkedCopy(ReplayDatasetR27 source){
        // The legacy DTO has public arrays. Rehash an owned deep copy including the
        // source clocks before admitting any of it, even on an identity cache hit.
        ReplayDatasetR27 copy=source.withDraws(source.draws);
        if(copy.rejectedRows!=0||!source.datasetHash.equals(copy.datasetHash)
            ||!source.provenanceHashR31.equals(copy.provenanceHashR31))
            throw new IllegalArgumentException("R23_INPUT_CHANGED");
        for(int i=0;i<copy.size();i++)if(i>0&&copy.ordinals[i]<=copy.ordinals[i-1]
            ||!copy.issues[i].equals(source.issues[i])||copy.ordinals[i]!=source.ordinals[i])
            throw new IllegalArgumentException("R23_INPUT_SEQUENCE");
        return copy;
    }
    public final String planHash;
    public final int trainRows,selectRows,shortOrLate,lateTrainLabels,lateSelectLabels;
    public final long boundary;
    public static AtomInputPlanR23 prepare(ReplayDatasetR27 data,long asOf){
        if(data==null||data.size()==0||data.size()>5000||data.rejectedRows!=0||asOf<=0)
            throw new IllegalArgumentException("R23_INPUT_DATASET");
        data=checkedCopy(data);
        return new AtomInputPlanR23(data,SplitR27.of(data,null),asOf);
    }
    static void requireClock(ReplayDatasetR27 d,int trained,int first,int end){
        if(trained<0||first<0||end<0||trained>d.size()||first>d.size()||end>d.size())
            throw new IllegalStateException("R23_WAIT_SPLIT_CLOCK_OUT_OF_RANGE");
        if(first>=end)throw new IllegalStateException("R23_WAIT_SPLIT_CLOCK_SELECT_EMPTY");
        if(trained!=first)throw new IllegalStateException("R23_WAIT_SPLIT_CLOCK_TRAIN_GAP");
        if(!d.provenanceRecordedR31[first]||d.openTimeR31[first]<=5000)
            throw new IllegalStateException("R23_WAIT_SPLIT_CLOCK_FIRST_OPEN");
    }
    private AtomInputPlanR23(ReplayDatasetR27 d,SplitR27 s,long asOf){
        data=d;source=d.datasetHash;this.asOf=asOf;
        trainTo=s.trainTo;selectTo=s.selectTo;holdoutRows=s.holdoutSize();
        int[] r=new int[d.size()],w=new int[d.size()];
        int nt=0,ns=0,skip=0,lateT=0,lateS=0;
        requireClock(d,s.trainTo,s.selectFrom,s.selectTo);
        long trainCut=Math.min(asOf,d.openTimeR31[s.selectFrom]-5000L);
        if(s.selectTo<d.size()&&d.openTimeR31[s.selectTo]<=5000)
            throw new IllegalStateException("R23_WAIT_HOLDOUT_CLOCK");
        long selectCut=s.selectTo==d.size()?asOf:Math.min(asOf,d.openTimeR31[s.selectTo]-5000L);
        if(trainCut>=selectCut)throw new IllegalStateException("R23_WAIT_LABEL_CUTOFF");
        boundary=selectCut;trainBoundary=trainCut;
        observedThrough=d.issues[s.holdoutTo-1];observedOrdinal=d.ordinals[s.holdoutTo-1];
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
    public String issue(int dense){return data.issues[row[dense]];}
    public String role(int dense){return dense<trainRows?SplitR27.TRAIN:SplitR27.SELECT;}
    public long cutoff(int dense){return data.openTimeR31[row[dense]]-5000;}
    String clock(int dense){
        CausalRowsR24.Window w=data.causal.window(row[dense],AtomReplayR27.HISTORY,cutoff(dense),MANIFEST);
        if(w.contiguous!=depth[dense])throw new IllegalStateException("R24_ATOM_CLOCK_DEPTH");
        return w.identity;
    }
    String receipt(String namespace,int dense,String history,String clock,String samples){
        return HashingSU1.fields(namespace,role(dense),""+dense,""+sourceRow(dense),issue(dense),
              ""+depth(dense),""+cutoff(dense),history,clock,samples);
    }
    byte[] payload(){return data.originalBytesR31();}
    public AtomReplayR27.VisibleFrame read(ReplayDatasetR27 frozen,int dense,String expected){
        if(frozen==null||!planHash.equals(expected)||!source.equals(frozen.datasetHash)||dense<0||dense>=row.length)
            throw new IllegalArgumentException("R23_INPUT_IDENTITY");
        ReplayDatasetR27 verified=checkedCopy(frozen);
        if(!data.provenanceHashR31.equals(verified.provenanceHashR31))
            throw new IllegalArgumentException("R23_INPUT_PROVENANCE");
        return frame(dense);
    }
    private final java.util.concurrent.atomic.AtomicReference<com.ethk3.novaonepro.AtomRollingR24> reader=
            new java.util.concurrent.atomic.AtomicReference<>();
    AtomReplayR27.VisibleFrame frame(int dense){
        int i=row[dense];
        ReplayDatasetR27 frozen=data;
        var loan=reader.getAndSet(null);
        if(loan==null)loan=new com.ethk3.novaonepro.AtomRollingR24(frozen);
        AtomReplayR27.VisibleFrame v=loan.read(i,frozen.openTimeR31[i]-5000L);
        reader.compareAndSet(null,loan);
        if(v==null||v.frame.from!=depth[dense]||v.frame.rows()!=10)
            throw new IllegalStateException("R23_INPUT_CHANGED");
        return v;
    }
}
