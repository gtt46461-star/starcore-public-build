package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.StableSelectionR24.*;
import static com.ethk3.novaonepro.strategyv2.StableSelectionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.WinEnvelopeR24.*;

@SuppressWarnings("unchecked")
public final class RollingBandR24Test {
    private static EvolutionLoopR27.Member track(boolean clumped,int id){
        var c=tape(1000,1000,50,50,id);
        for(int i=0;i<500;i++){
            int t=i*2;
            boolean hit=clumped?(i/125%2==0?i%125<50:i%125>=75):i%5<2;
            c.trace.act[t]=true;
            c.trace.hit[t]=(byte)(hit?1:0);
            c.trace.u[t]=c.trace.hit[t]-.30;
        }
        return member(c,0,1000);
    }
    @Test public void sameLastPairSameMeanDifferentPathAffectsOnlyDevelopmentPreference(){
        var even=track(false,2);var swing=track(true,3);
        var a=even.stabilityR24;var b=swing.stabilityR24;
        assertEquals(2,a.level);assertEquals(2,b.level);
        assertEquals(a.u,b.u,1.e-12);assertEquals(a.hits,b.hits);assertEquals(a.acts,b.acts);
        assertEquals(a.spread,b.spread);assertArrayEquals(a.walk.last,b.walk.last);
        assertEquals(251,a.walk.checks);assertEquals(251,a.walk.passed);
        assertEquals(0.,a.walk.shortfall,0.);assertTrue(b.walk.shortfall>0.);
        assertTrue(b.walk.passed<a.walk.passed&&b.walk.run>0);
        assertTrue(a.guarded>b.guarded);
        assertTrue(compare(a,a.u,"z",b,b.u,"a")<0);
        assertTrue(compare(b,b.u,"a",a,a.u,"z")>0);
        assertTrue(order(even,swing)<0);
        var partial=member(tape(500,500,110,31,7),0,500);
        assertEquals(0,partial.stabilityR24.level);
        assertTrue(order(swing,partial)<0);
    }
    @Test public void incrementalReferenceEveryWidthMatchesWithoutLookingPastTheCurrentSignal(){
        var earlier=new Random(210718);
        for(int n:new int[]{250,251,499,500,501,999,1000,1999,2000,2111}){
            var s=new WinEnvelopeR24();long h=0;
            for(int i=0;i<n-CAP;i++){boolean hit=earlier.nextBoolean();s.add(hit);if(hit)h++;}
            long startHits=h;
            var part=new WinEnvelopeR24();
            int pass=0,run=0,longest=0;
            for(int i=Math.max(0,n-CAP);i<n;i++){
                boolean hit=earlier.nextInt(10)<4;
                s.add(hit);part.add(hit);if(hit)h++;
                // Partial tapes test all pairs currently visible. The
                // total floor still includes the pre-retention prefix.
                if(i-Math.max(0,n-CAP)+1<250)continue;
                var fact=part.review(i+1-Math.max(0,n-CAP),h-startHits);
                boolean ok=tier(h,i+1)>=MIN;
                for(Object r:(List<?>)fact.facts.get("pairs")){
                    var row=(Map<String,Object>)r;
                    ok&=(int)row.get("strictBand")>0&&(int)row.get("lowerTier")>=MIN;
                }
                if(ok){pass++;longest=Math.max(longest,++run);}
                else run=0;
            }
            var w=new RollingBandR24(s.tape(),n,h);
            assertEquals(Math.min(CAP,n)-249,w.checks);
            assertEquals(pass,w.passed);assertEquals(run,w.run);assertEquals(longest,w.longest);
            assertEquals(s.review(n,h).passed(),w.run>0);assertTrue(h>=startHits);
            assertTrue(s.progress(n,h).contains(w.describe()));
            var restore=new WinEnvelopeR24();restore.restore(s.tape(),n,h);
            assertEquals(s.progress(n,h),restore.progress(n,h));
        }
    }
    @Test public void constantOverallRateDoesNotHideAStrictThreePointBreach(){
        String t="H".repeat(48)+"L".repeat(77)+"H".repeat(44)+"L".repeat(81);
        var a=new RollingBandR24(t,250,92);
        assertEquals(320,a.maxSpread);assertEquals(1,a.wide);assertEquals(0,a.deficient);
        assertEquals(0,a.passed);assertEquals(1./125,a.shortfall,0.);
        assertThrows(IllegalArgumentException.class,()->new RollingBandR24(t,250,91));
        assertThrows(IllegalArgumentException.class,()->new RollingBandR24("X"+t.substring(1),250,92));
    }
    @Test public void savedOrderingAndOldSummariesAreReadableButNewReceiptsNeedTheOriginalActions(){
        var m=track(false,2);
        Map<String,Object> map=new LinkedHashMap<>();var data=StatsR27.sha256("fixed");
        record(map,List.of(m),new SuccessiveHalvingR27.Result(),5,data);
        var copy=(Map<String,Object>)JsonR27.parse(JsonR27.write(map));
        StringBuilder b=new StringBuilder();
        append(b,copy,5,data);
        assertTrue(b.toString().contains("符合 251/251"));
        var record=(Map<String,Object>)copy.get(KEY);
        for(String key:List.of("utility","selected")){
            var row=(List<?>)record.get(key);
            var v=(List<?>)row.get(1);
            assertEquals(14,v.size());assertNull(v.get(12));
            v.remove(13);v.remove(12);
        }
        assertThrows(IllegalStateException.class,()->append(new StringBuilder(),copy,5,data));
        record.put("scope",EARLIER);
        StringBuilder old=new StringBuilder();append(old,copy,5,data);
        assertTrue(old.toString().contains("50 → 50"));assertFalse(old.toString().contains("逐次检查"));
    }
}
