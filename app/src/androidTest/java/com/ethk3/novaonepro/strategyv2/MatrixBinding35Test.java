package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ResearchEvolutionStoreR930;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.*;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.MatrixResearchR30R1.*;

@SuppressWarnings({"unchecked","rawtypes"})
public final class MatrixBinding35Test {
    static final String FLOW="CROSS_POSITION_FLOW",REVERSE="REVERSE_REASONING",POSITION="NUMBER_POSITION_COMPATIBILITY";
    static void reject(MatrixTensorR30R1.Tensor t,boolean flow){
        Map m=(Map)JsonR27.parse(t.payload);List v=(List)m.get("values");
        int n=((Number)((List)((List)m.get("support")).get(0)).get(0)).intValue();
        assertTrue(n>10);
        double delta=flow?1.0/n:.25/(n+10);
        for(int row=0;row<=1;row++){
            List values=(List)v.get(row);
            values.set(0,((Number)values.get(0)).doubleValue()+(row==0?delta:-delta));
        }
        String wire=JsonR27.write(m);
        try{MatrixContractR24.original(t.kind,wire,StatsR27.sha256(wire));fail("accepted impossible "+t.kind+" despite rehash");}
        catch(IllegalArgumentException expected){assertTrue(expected.getMessage(),expected.getMessage().contains("MATRIX_CONTRACT"));}
    }
    static MatrixTensorR30R1.Tensor tensor(EvalContextR27 ctx,String kind,long revision)throws Exception{
        OutcomeR31 outcome=produceOrdinary(kind,ctx,Collections.emptyList(),revision,null,null);
        assertEquals(outcome.reason,StatusR31.PRODUCED,outcome.status);
        return outcome.tensor.scheduledR24(StatsR27.sha256(kind));
    }
    @Test public void targetRowsMustAlsoConserveEveryLag()throws Exception{arithmetic(true);}
    @Test public void reverseLaplaceCountsMustBeIntegers()throws Exception{arithmetic(false);}
    static void arithmetic(boolean flow)throws Exception{
        File f=ResearchDutyR24AndroidTest.file();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            ReplayDatasetR27 data=PinColdR24AndroidTest.create(db,1400,false);
            try(FeatureCacheR27 cache=new FeatureCacheR27(data)){
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null);
                reject(tensor(ctx,flow?FLOW:REVERSE,1),flow);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    static void publish(SQLiteDatabase db,MatrixTensorR30R1.Tensor t)throws Exception{
        ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
        MatrixTensorR30R1.append(batch,t,System.currentTimeMillis());apply(db,batch);
    }
    @Test public void trueBindingAndPlausibleDifferentPermutationOnReopen()throws Exception{
        for(boolean alter:new boolean[]{false,true}){
            File f=ResearchDutyR24AndroidTest.file();
            try{
                ReplayDatasetR27 data;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    data=PinColdR24AndroidTest.create(db,1400,false);ResearchEvolutionStoreR930.createSchema(db);
                }
                try(FeatureCacheR27 cache=new FeatureCacheR27(data)){
                    EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null);
                    List<String> expected=new ArrayList<>();
                    try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                        long revision=ResearchInputPinR30R1.revision(db,data.datasetHash);
                        int at=ctx.split.selectTo-2;
                        int[] original=data.draws[at];
                        try{
                            if(alter){int[] changed=original.clone();changed[0]=original[1];changed[1]=original[0];data.draws[at]=changed;}
                            for(String kind:Arrays.asList(FLOW,POSITION,REVERSE)){
                                MatrixTensorR30R1.Tensor t=tensor(ctx,kind,revision);publish(db,t);
                                expected.add(MatrixTensorR30R1.researchRun(t));
                            }
                        }finally{data.draws[at]=original;}
                    }
                    try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                        var runs=ResearchContextR30R1.read(db,ctx).sourceRunsR31();
                        int accepted=0;
                        for(String id:expected)if(runs.contains(id))accepted++;
                        System.out.println("SYNTHETIC_SOURCE_MATRIX alter="+alter+" accepted="+accepted);
                        assertEquals(alter?0:3,accepted);
                    }
                }
            }finally{SQLiteDatabase.deleteDatabase(f);}
        }
    }
    @Test public void exactBoundaryMissingPredecessorAndAChangedFuture()throws Exception{
        long base=TargetIssueResolver.sequenceOrdinalSU1("202609151412");
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        StatsR27.SplitMix rng=new StatsR27.SplitMix(196);
        for(int i=0;i<3000;i++){
            if(i==2040)continue;
            String issue=TargetIssueResolver.fromSequenceOrdinalSU1(base+i);
            long due=StageClock.due(issue);
            rows.add(new ReplayDatasetR27.Row(issue,base+i,ReplayDatasetR27.randomPermutation(rng),
                    due,due+3999,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        ReplayDatasetR27 data=ReplayDatasetR27.of(rows);
        try(FeatureCacheR27 cache=new FeatureCacheR27(data)){
            EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null);
            int end=ctx.split.selectTo;
            assertTrue(end<data.size());
            for(String kind:Arrays.asList(FLOW,POSITION,REVERSE)){
                MatrixTensorR30R1.Tensor legal=tensor(ctx,kind,42);
                Map<?,?> frame=(Map<?,?>)JsonR27.parse(legal.payload);
                MatrixOriginalR35.verify(kind,frame,ctx);
                long known=data.knownAtR31[end-1];
                data.knownAtR31[end-1]++;
                try{
                    OutcomeR31 late=produceOrdinary(kind,ctx,Collections.emptyList(),42,null,null);
                    assertEquals(StatusR31.WAITING_SOURCE,late.status);assertNull(late.tensor);
                    assertEquals("R35_MATRIX_INPUT_NOT_VISIBLE",late.reason);
                    try{MatrixOriginalR35.verify(kind,frame,ctx);fail("retroactive receipt");}
                    catch(IllegalArgumentException expected){assertEquals(late.reason,expected.getMessage());}
                }finally{data.knownAtR31[end-1]=known;}
                long opened=data.openTimeR31[end-1];
                try{
                    data.openTimeR31[end-1]=opened-900;data.knownAtR31[end-1]=opened-100;
                    assertEquals(StatusR31.WAITING_SOURCE,produceOrdinary(kind,ctx,Collections.emptyList(),42,null,null).status);
                    data.openTimeR31[end-1]=opened+1000;data.knownAtR31[end-1]=opened+4100;
                    assertEquals(StatusR31.WAITING_SOURCE,produceOrdinary(kind,ctx,Collections.emptyList(),42,null,null).status);
                }finally{data.openTimeR31[end-1]=opened;data.knownAtR31[end-1]=known;}
                long future=data.openTimeR31[end];int[] numbers=data.draws[end];
                try{
                    data.openTimeR31[end]=1;data.draws[end]=null;
                    assertEquals(legal.hash,tensor(ctx,kind,42).hash);
                    MatrixOriginalR35.verify(kind,frame,ctx);
                }finally{data.openTimeR31[end]=future;data.draws[end]=numbers;}
            }
        }
    }
}
