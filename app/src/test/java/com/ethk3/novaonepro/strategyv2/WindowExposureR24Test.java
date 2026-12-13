package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.strategyv2.ResearchActionPolicyR33.Window;

@SuppressWarnings("unchecked")
public class WindowExposureR24Test {
    static Window pick(int lookback,long support,double value,String endpoint,double baseline){
        return ResearchActionPolicyR33.structuralWindow(Collections.singletonList(
            new Window(4,lookback,support,value,endpoint,baseline)),Collections.singleton(lookback),200,.1);
    }
    @Test public void eachScaleCountsIndependentCalendarOpportunities(){
        ReplayDatasetR27 data=CausalRowsR24Test.dataset(1200,-1,-1,1300);
        for(int w:StructureStudyR30R1.WINDOWS){
            for(int n:new int[]{199,200}){
                WindowExposureR24 index=new WindowExposureR24(data,700,700+n,w);
                assertEquals(n,index.count);
                assertEquals(n,Arrays.stream(index.support).sum());
                assertEquals(1,index.ranges.size());
                for(int k=0;k<3;k++){
                    String endpoint=StructureStudyR30R1.TARGETS[k];
                    double baseline=StructureStudyR30R1.baseline(k);
                    Map<String,Object> cell=new LinkedHashMap<>();
                    index.cell(cell,1,k);
                    assertEquals(n,cell.get("eligibleSelectIssueCount"));
                    assertEquals(w,cell.get("lookbackRows"));
                    assertNull(pick(w,n,baseline,endpoint,baseline));
                    assertNull(pick(w,n,.8,endpoint,baseline+.1));
                    assertNull(pick(w,n,.8,"other",baseline));
                    double p=(w+1.0)/(w+(k==2?10:2));
                    assertEquals(n==200,pick(w,n,p,endpoint,baseline)!=null);
                }
                System.out.println("R24_R01 lookback="+w+" support="+index.count+" hash="+index.digest);
            }
        }
        ReplayDatasetR27 gap=CausalRowsR24Test.dataset(1200,820,-1,1300);
        ReplayDatasetR27 late=CausalRowsR24Test.dataset(1200,-1,819,1300);
        for(ReplayDatasetR27 d:new ReplayDatasetR27[]{gap,late}){
            WindowExposureR24 index=new WindowExposureR24(d,700,900,8);
            assertEquals(191,index.count);assertEquals(2,index.ranges.size());
            assertEquals(120,new WindowExposureR24(d,700,900,512).count);
        }
    }

    @Test public void trappedHoldoutAndDayRolloverUseTheDeclaredCutoff(){
        ReplayDatasetR27 data=CausalRowsR24Test.dataset(3000,-1,-1,3100);
        assertEquals("202001020001",WindowExposureR24.target(data,11));
        try(FeatureCacheR27 f=new FeatureCacheR27(data);
            EvalContextR27 ctx=new EvalContextR27(f,SplitR27.of(data,null),null)){
            int end=ctx.split.selectTo;
            assertTrue(end<data.size()-1);
            Map<String,Object> frame=ResearchObservatoryR30R1.compute("R01",ctx,Collections.emptyList(),7);
            long base=data.ordinals[end-1];
            assertEquals(base+1,frame.get("futureHypothesisTargetOrdinal"));
            assertEquals(TargetIssueResolver.next(data.issues[end-1]).targetIssue,frame.get("hypothesisTargetIssue"));
            List<Map<String,Object>> cells=(List<Map<String,Object>>)frame.get("cells");
            assertEquals(120,cells.size());
            for(Map<String,Object> cell:cells){
                assertEquals(base,cell.get("forecastBaseOrdinal"));
                assertEquals(base+1,cell.get("forecastTargetOrdinal"));
                assertEquals((long)(end-ctx.split.selectFrom),cell.get("eligibleSelectIssueCount"));
            }
            cells.get(0).put("eligibleSelectIssueCount",512L);
            ResearchWriteQueueR27.Batch batch=ResearchObservatoryR30R1.product("R01","STRUCTURE_STATE",ctx,7,frame,1,8210);
            Object[] run=batch.ops.get(0).args;
            Map<String,Object> source=(Map<String,Object>)JsonR27.parse((String)run[10]);
            assertEquals("WINDOW_OPPORTUNITY_SUPPORT",assertThrows(IllegalArgumentException.class,()->
                WindowAuthorityR24.check(ctx,"R01",(String)run[0],source,(Map<?,?>)source.get("frame"),
                 (String)run[8],7,8210,((Number)run[6]).longValue(),base,(String)run[2],"STRUCTURE_STATE",8210)).getMessage());
        }
    }
}
