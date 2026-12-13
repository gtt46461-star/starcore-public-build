package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class DriftWindowR24Test {
    static ReplayDatasetR27 sample(int gap){
        ReplayDatasetR27 orig=ReplayDatasetR27.synthetic(4800,924,null);
        SplitR27 s=SplitR27.of(orig,null);
        int turn=s.selectTo-256;
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int i=0;i<orig.size();i++){
            int[] draw=new int[10];
            for(int j=0;j<10;j++)draw[j]=(j+(i<turn?1:2))%10+1;
            long o=orig.ordinals[i]-(i<turn?gap:0);
            rows.add(new ReplayDatasetR27.Row("S"+o,o,draw));
        }
        return ReplayDatasetR27.of(rows);
    }
    static Map<String,Object> compute(ReplayDatasetR27 d){
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            return ResearchObservatoryR30R1.compute("R15",c,Collections.emptyList(),1);
        }
    }
    @Test @SuppressWarnings("unchecked") public void same512RowsSameValuesButCalendarHoleKeepsOldJsAndBlocksRequest(){
        ReplayDatasetR27 d=sample(0),g=sample(3);
        SplitR27 a0=SplitR27.of(d,null),a1=SplitR27.of(g,null);
        assertEquals(a0.selectFrom,a1.selectFrom);assertEquals(a0.selectTo,a1.selectTo);assertEquals(a0.trainTo,a1.trainTo);assertEquals(a0.holdoutTo,a1.holdoutTo);
        Map<String,Object> good=compute(d),gap=compute(g);
        Map<?,?> meta=(Map<?,?>)gap.get(DriftWindowR24.KEY);
        assertEquals(Arrays.asList(256,256),meta.get("rows"));assertEquals(3L,meta.get("missingCount"));
        assertEquals(1,((List<?>)meta.get("missingRanges")).size());
        for(int i=0;i<10;i++){
            Map<?,?> a=(Map<?,?>)((List<?>)good.get("points")).get(i),b=(Map<?,?>)((List<?>)gap.get("points")).get(i);
            assertEquals(a.get("value"),b.get("value"));assertEquals(true,a.get("inputAlarm"));
            assertEquals(true,b.get("rowThresholdCrossed"));assertEquals(false,b.get("inputAlarm"));
        }
        assertTrue(DriftWindowR24.requests((Map<?,?>)JsonR27.parse(JsonR27.write(good)),d));
        assertFalse(DriftWindowR24.requests(gap,g));
        gap.put(DriftWindowR24.KEY,good.get(DriftWindowR24.KEY));gap.put("points",good.get("points"));
        assertFalse(DriftWindowR24.requests(gap,g));assertFalse(DriftWindowR24.requests(gap,d));
        ((Map<String,Object>)((List<?>)good.get("points")).get(2)).put("value",.123);
        assertFalse(DriftWindowR24.requests(good,d));
    }
}
