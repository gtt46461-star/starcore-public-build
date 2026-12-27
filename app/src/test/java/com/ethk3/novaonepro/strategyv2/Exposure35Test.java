package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.SuccessiveHalvingR27.*;
import static com.ethk3.novaonepro.strategyv2.StableSelectionR24Test.tape;

/** Synthetic calendars aligned to the immutable 414 selection probe. */
public final class Exposure35Test {
    static ReplayDatasetR27 dated(int rows){
        var x=new ArrayList<ReplayDatasetR27.Row>();
        var source=ReplayDatasetR27.synthetic(rows,713,null);
        for(int i=0;i<rows;i++)x.add(new ReplayDatasetR27.Row("S"+(1_000_000_000+i),i,source.draws[i]));
        return ReplayDatasetR27.of(x);
    }
    static List<Candidate> input(ReplayDatasetR27 d,int n,int hits){
        SplitR27 s=SplitR27.of(d,null);
        var out=new ArrayList<Candidate>();
        for(int j=0;j<n;j++)out.add(tape(d.size(),s.selectTo,hits,hits,j+1));
        return out;
    }
    @Test public void twoHundredTwelveRepeatedNeverCountAsThreeIndependentSamples(){
        var d=dated(2160);var s=SplitR27.of(d,null);assertEquals(212,s.selectSize());
        var r=run(input(d,32,45),s,d);
        assertEquals(16,r.survivors.size());assertArrayEquals(new int[]{32,16,16},r.roundIn);
        assertEquals(16,r.retired.size());
        for(var c:r.survivors)assertEquals(212,c.select.nSched);
    }
    @Test public void sameUnionAtEndKeepsHardGateButDoesNotHalveAgain(){
        var d=dated(5000);var s=SplitR27.of(d,null);assertEquals(1059,s.selectSize());
        var r=run(input(d,32,45),s,d);
        assertEquals(8,r.survivors.size());assertArrayEquals(new int[]{32,16,8},r.roundIn);
        for(var c:r.survivors)assertEquals(1059,c.select.nSched);
    }
    @Test public void repeatedRangeStillChecksBrierAndWorstBlock(){
        var d=dated(2160);var s=SplitR27.of(d,null);
        var odds=input(d,1,45);
        Arrays.fill(odds.get(0).trace.pHit,.95);
        assertEquals("BRIER_WORSE_THAN_CONSTANT_0_30",run(odds,s,d).retired.get(0).retiredReason);
        var poor=input(d,1,20);
        assertEquals("WORST_720_BLOCK_HR_LT_22PCT",run(poor,s,d).retired.get(0).retiredReason);
        var empty=input(d,1,41);Arrays.fill(empty.get(0).trace.act,false);
        assertEquals("ACT_RATE_LT_1PCT",run(empty,s,d).retired.get(0).retiredReason);
        var full=input(d,1,41);Arrays.fill(full.get(0).trace.act,true);
        assertEquals("ACT_RATE_GT_60PCT",run(full,s,d).retired.get(0).retiredReason);
    }
    @Test public void repeatedOrUnusedOlderRowsDoNotTriggerAnotherCut(){
        var d=dated(5000);var s=SplitR27.of(d,null);
        var values=input(d,32,45);
        for(var c:values)Arrays.fill(c.trace.skipped,s.selectFrom,s.selectTo-500,true);
        assertEquals(16,run(values,s,d).survivors.size());
        for(var c:values)c.trace.skipped[s.selectFrom]=false;
        assertEquals(8,run(values,s,d).survivors.size());
    }
    @Test public void failedTieBreakStillExposesItsLabels(){
        var d=dated(5000);var s=SplitR27.of(d,null);
        var values=input(d,32,45);
        for(var c:values){
            var t=c.trace;
            Arrays.fill(t.act,false);Arrays.fill(t.u,0.);Arrays.fill(t.hit,(byte)0);
            // 100 actions and 36 wins force an early look. No actions
            // in the older part, so the full stability test must fail.
            for(int i=0;i<100;i++){
                int k=s.selectTo-500+5*i;
                t.act[k]=true;t.hit[k]=(byte)((i+1)*36/100-i*36/100);t.u[k]=t.hit[k]-.30;
            }
        }
        var r=run(values,s,d);
        assertEquals(0,r.selectionR24.rounds[0].consistent);
        assertEquals(16,r.survivors.size());
        var log=new SelectionExposureR35.Reader(r.selectionR24.exposure.record(d.datasetHash,9),d.datasetHash,9);
        assertEquals(1059,log.advance(32,32));assertEquals(0,log.advance(16,16));
    }
    @SuppressWarnings("unchecked")
    @Test public void exposureMasksReopenAndRejectBothRelabelAndDoubleCharge(){
        var d=dated(2160);var s=SplitR27.of(d,null);
        var facts=new LinkedHashMap<String,Object>();
        StableSelectionR24.record(facts,List.of(),run(input(d,32,45),s,d),7,d.datasetHash);
        var copy=(Map<String,Object>)JsonR27.parse(JsonR27.write(facts));
        StringBuilder text=new StringBuilder();StableSelectionR24.append(text,copy,7,d.datasetHash);
        assertTrue(text.toString().contains("新增开发标签 212"));
        assertTrue(text.toString().contains("仅复核门槛"));
        var record=(Map<String,Object>)copy.get(StableSelectionR24.KEY);
        var rounds=(List<List<Object>>)record.get("rounds");
        rounds.get(1).set(2,8);
        assertThrows(IllegalStateException.class,()->StableSelectionR24.append(new StringBuilder(),copy,7,d.datasetHash));
        rounds.get(1).set(2,16);
        var watch=(List<?>)((List<?>)record.get("exposure")).get(0);
        var exposed=(List<List<Object>>)watch.get(2);
        exposed.get(1).set(5,212);
        assertThrows(IllegalStateException.class,()->StableSelectionR24.append(new StringBuilder(),copy,7,d.datasetHash));
    }
    @SuppressWarnings("unchecked")
    @Test public void earlierLogsKeepOriginalHalfRule(){
        var d=dated(5000);
        var facts=new LinkedHashMap<String,Object>();
        StableSelectionR24.record(facts,List.of(),new Result(),2,d.datasetHash);
        var report=(Map<String,Object>)facts.get(StableSelectionR24.KEY);
        for(String old:List.of(StableSelectionR24.ABI,StableSelectionR24.EARLIER)){
            report.put("scope",old);
            report.put("rounds",List.of(List.of(32,32,16,0,0),List.of(16,16,8,0,0),List.of(8,8,4,0,0)));
            StableSelectionR24.append(new StringBuilder(),facts,2,d.datasetHash);
            report.put("rounds",List.of(List.of(32,32,16,0,0),List.of(16,16,16,0,0),List.of(16,16,8,0,0)));
            assertThrows(IllegalStateException.class,()->StableSelectionR24.append(new StringBuilder(),facts,2,d.datasetHash));
        }
    }
}
