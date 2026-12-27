package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.HashingSU1;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ExposureSequence35Test {
    private static final String HASH=HashingSU1.text("R35_SYNTHETIC_TEST_NO_TRADE");
    private static final String[] CANDIDATES={"R958-F-"+HASH,"SU1-F-"+HASH,"R31-R27-"+HASH,"SU2-F-"+HASH};
    static ExposureRowsR24.Period row(long n,int lane,int y){
        var r=new ExposureRowsR24.Period(TargetIssueResolver.fromSequenceOrdinalSU1(n),n);
        r.candidate=CANDIDATES[lane];
        r.hit=y;r.proof=HASH;
        if(y>=0){r.feedback=HASH;r.next=HASH;}
        return r;
    }
    @Test public void orderedOutcomesAcrossDaysLanesAndInactivePeriodsNeverResetByOmission(){
        long end=TargetIssueResolver.sequenceOrdinalSU1("202612311440");
        var risk=new ExposureRiskR35();
        // 0,pending,0,0,1,0. The omitted periods are never tickets.
        risk.accept(row(end-1,0,0));risk.accept(row(end,1,-1));
        risk.accept(row(end+2,2,0));risk.accept(row(end+8,3,0));
        risk.accept(row(end+11,1,1));risk.accept(row(end+21,3,0));
        var x=risk.report(HASH,23,17);
        assertEquals(6L,x.get("submitted"));assertEquals(5L,x.get("settled"));assertEquals(1L,x.get("pending"));
        assertEquals(5L,x.get("residualConsumption"));assertEquals(5L,x.get("modelUpdates"));
        assertEquals(6L,x.get("paused"));assertEquals(1L,x.get("currentSettledMisses"));
        assertEquals(3L,x.get("longestSettledMisses"));
        assertEquals(4L,x.get("longestIfPendingMiss"));
        assertEquals(2L,x.get("longestIfPendingHit"));
        assertEquals(1/6d,x.get("hitRateWorst"));assertEquals(2/6d,x.get("hitRateBest"));
        var lanes=(Map<?,?>)x.get("byRoute");
        assertEquals(4,lanes.size());
        assertEquals(2L,((Map<?,?>)lanes.get("SU2")).get("longestSettledMisses"));
        assertEquals(1L,((Map<?,?>)lanes.get("R31_R27")).get("misses"));
        assertEquals(1L,((Map<?,?>)lanes.get("SU1")).get("pending"));
        assertThrows(IllegalArgumentException.class,()->risk.accept(row(end+21,1,1)));
        assertThrows(IllegalArgumentException.class,()->risk.accept(row(end,0,1)));
        assertThrows(IllegalArgumentException.class,()->risk.accept(row(end+22,0,2)));
        assertEquals(x,risk.report(HASH,23,17));
    }
    @Test public void allFourTierBoundariesAreIntegerComparisonsIncludingPending(){
        var risk=new ExposureRiskR35();
        for(int i=1;i<=100;i++)risk.accept(row(i,i%4,i<=34?1:i<=37?-1:0));
        var r=risk.report(HASH,500,100);
        var tiers=(Map<?,?>)r.get("descriptiveTiersPercent");
        assertEquals("AT_OR_ABOVE_EVEN_IF_ALL_MISS",tiers.get("34"));
        assertEquals("PENDING_DEPENDENT",tiers.get("35"));
        assertEquals("PENDING_DEPENDENT",tiers.get("37"));
        assertEquals("BELOW_EVEN_IF_ALL_HIT",tiers.get("40"));
        assertEquals(.2,r.get("calendarCoverage"));assertEquals(1.0,r.get("activeCoverage"));
        assertEquals(true,r.get("calendarFloorMet"));assertEquals(false,r.get("calendarTargetMet"));
        assertThrows(IllegalArgumentException.class,()->risk.report(HASH,500,99));
    }
    @Test public void lackOfOutcomesIsNeverZeroQualityOrZeroDrawdown(){
        var risk=new ExposureRiskR35();
        var empty=risk.report(HASH,10,10);
        assertNull(empty.get("settledHitRate"));assertNull(empty.get("longestIfPendingMiss"));
        assertNull(empty.get("hitRateWorst"));assertNull(empty.get("netPnlBest"));
        risk.accept(row(15,0,-1));
        var only=risk.report(HASH,10,10);
        assertNull(only.get("longestSettledMisses"));assertNull(only.get("settledWilson95"));
        assertEquals(0d,only.get("hitRateWorst"));assertEquals(1d,only.get("hitRateBest"));
    }
}
