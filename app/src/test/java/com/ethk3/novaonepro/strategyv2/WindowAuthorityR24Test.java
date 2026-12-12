package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import static org.junit.Assert.*;
import org.junit.Test;

/** Uses the real producer and the two journal INSERTs. */
public final class WindowAuthorityR24Test {
    private static void rejected(String expected,Runnable task){
        try{task.run();fail(expected);}
        catch(IllegalArgumentException invalid){assertEquals("WINDOW_"+expected,invalid.getMessage());}
    }
    @Test @SuppressWarnings("unchecked")
    public void sourceMatchAndPointInTimeAreCheckedOutsideChartCache(){
        ReplayDatasetR27 data=ReplayDatasetR27.synthetic(3000,30,new int[0]);
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            for(String view:List.of("R01","R02")){
                Map<String,Object> product=ResearchObservatoryR30R1.compute(view,ctx,Collections.emptyList(),9);
                String kind=ResearchMeasureKindR31.fromViewId(view).name();
                ResearchWriteQueueR27.Batch b=ResearchObservatoryR30R1.product(view,kind,ctx,9,product,10,2200);
                Object[] run=b.ops.get(0).args, row=b.ops.get(1).args;
                assertEquals(run[10],row[11]);assertNotEquals(run[10],b.ops.get(2).args[3]);
                Map<String,Object> source=(Map<String,Object>)JsonR27.parse((String)run[10]);
                Map<?,?> frame=(Map<?,?>)source.get("frame");
                String input=(String)run[8],policy=(String)run[2];
                long from=((Number)run[6]).longValue(),to=((Number)run[7]).longValue();
                Runnable check=()->WindowAuthorityR24.check(ctx,view,(String)run[0],source,frame,input,9,2200,from,to,policy,kind,2200);
                check.run();
                rejected("VISIBILITY",()->WindowAuthorityR24.check(ctx,view,(String)run[0],source,frame,input,9,2200,from,to,policy,kind,2199));
                rejected("PREFIX",()->WindowAuthorityR24.check(ctx,view,(String)run[0],source,frame,input,9,2200,from+1,to,policy,kind,2201));
                rejected("CONTRACT",()->WindowAuthorityR24.check(ctx,view,(String)run[0],source,frame,input,11,2200,from,to,policy,kind,2201));
                rejected("CONTRACT",()->WindowAuthorityR24.check(ctx,view,StatsR27.sha256("alias"),source,frame,input,9,2200,from,to,policy,kind,2201));
                Map<String,Object> cell=(Map<String,Object>)((List<?>)frame.get("cells")).get(0);
                cell.put("window",4096);rejected("INPUT",check);
            }
        }
    }
    @Test public void recomputeSupportAndIntervalFromOriginalCalendarBlocks(){
        ResearchGainR30R1 gain=new ResearchGainR30R1(20,300,64,4,200,ResearchGainR30R1.Loss.BINARY_BRIER);
        for(long i=20;i<=300;i++)gain.add(i,.4,.12+i*.00001);
        ResearchGainR30R1.Estimate e=gain.estimate();
        Map<String,Object> c=new HashMap<>();
        c.put("analysisContractHash",e.analysisContractHash);c.put("lossTarget",e.loss.name());c.put("status",e.status);
        c.put("lower95",e.lower95);c.put("upper95",e.upper95);c.put("meanPairedGain",e.meanBlockGain);
        c.put("positionSamples",2810);c.put("calendarIssues",281);c.put("missingIssues",0);c.put("completeBlocks",4);
        c.put("excludedTailIssues",25);List<Map<String,Object>> blocks=new ArrayList<>(gain.blocks());c.put("blocks",blocks);
        Runnable check=()->WindowAuthorityR24.blockProof(c,e.analysisContractHash,20,300);
        check.run();
        c.put("lower95",e.upper95+.1);rejected("INTERVAL",check);c.put("lower95",e.lower95);
        c.put("completeBlocks",5);rejected("SUPPORT",check);c.put("completeBlocks",4);
        blocks.set(1,blocks.get(2));rejected("BLOCK_RANGE",check);blocks.remove(4);rejected("BLOCK_COUNT",check);
        c.put("analysisContractHash",StatsR27.sha256("another analysis"));rejected("BLOCK_CONTRACT",check);
    }
}
