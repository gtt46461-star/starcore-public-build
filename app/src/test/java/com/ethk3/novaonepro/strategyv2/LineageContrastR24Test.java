package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LineageContrastR24.*;

public class LineageContrastR24Test {
    static Arm arm(int value,long cpu){return new Arm(value,cpu,value==HOLD?0:.6);}
    static LineageContrastR24 caseOf(int count,long cpu){
        var pair=new LineageContrastR24();
        for(int i=0;i<count;i++){
            int k=i%10;
            pair.add(arm(k==0?HOLD:k==1?MISS:HIT,cpu),arm(k==2?HOLD:k==3?HIT:MISS,12));
        }
        return pair;
    }
    @Test public void twoDifferentPositionsCountOnlyJointActsForConditionalDifference(){
        var pair=caseOf(720,11);
        var q=pair.evaluate(1,6);
        assertEquals("PAIRED_ADVANTAGE",q.get("state"));
        assertEquals(72,q.get("bothHit"));assertEquals(72,q.get("bothMiss"));
        assertEquals(72,q.get("onlyChildActs"));assertEquals(72,q.get("onlyComparatorActs"));
        assertEquals(0,q.get("onlyComparatorHit"));assertEquals(432,q.get("onlyChildHit"));
        assertEquals(576,q.get("jointActs"));
        assertEquals(.75,(Double)q.get("jointNet"),0);
        assertEquals(.7,(Double)q.get("allOpportunityDelta"),1e-15);
        assertTrue((Double)q.get("adjustedLower")<.7);
        assertTrue((Double)q.get("jointLower")>0);
        assertEquals("NO_UPGRADE",caseOf(720,13).evaluate(1,6).get("state"));
        assertThrows(IllegalStateException.class,()->pair.add(arm(MISS,1),arm(MISS,1)));
    }
    @Test public void threeLoneWinsNotEvidenceAndMissingDoesNotEqualAbstaining(){
        assertEquals(.125,independentEqualWinTail(3,0),0);
        var x=new LineageContrastR24();
        for(int i=0;i<720;i++)x.add(arm(HIT,1),arm(i<3?MISS:HIT,1));
        var q=x.evaluate(1,1);
        assertEquals("NO_UPGRADE",q.get("state"));assertEquals(1,q.get("discordantBlocks"));
        assertTrue(((List<?>)q.get("veto")).contains("SPARSE_BLOCKS"));
        assertEquals("INCOMPLETE",caseOf(719,1).evaluate(1,1).get("state"));
        assertThrows(IllegalArgumentException.class,()->new LineageContrastR24().add(arm(HOLD,1),null));
        assertThrows(IllegalArgumentException.class,()->arm(2,1));
        assertThrows(IllegalArgumentException.class,()->arm(HIT,0));
    }
    @Test public void repeatQueriesDoNotSpendFreshErrorBudget(){
        var x=caseOf(720,12);
        var a=x.evaluate(2,3);assertEquals(a,x.evaluate(2,3));
        assertTrue((Double)a.get("adjustedLower")>(Double)x.evaluate(3,3).get("adjustedLower"));
        assertEquals(SequentialQualificationR27.alpha(2),alpha(2,3)*9,1e-14);
        assertTrue(alpha(2,3)<alpha(2,2));assertTrue(alpha(2,3)<alpha(1,3));
        assertThrows(IllegalArgumentException.class,()->alpha(0,3));
        assertThrows(IllegalArgumentException.class,()->alpha(1,0));
    }
}
