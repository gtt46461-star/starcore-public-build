package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.AtomReplayR27;
import com.ethk3.novaonepro.TargetIssueResolver;
import org.junit.Test;
import static org.junit.Assert.*;

public final class AtomTrafficR24Test {
    @Test public void nextOpenHasStrictMarginsAndRealCalendarBoundary(){
        long open=1700000000000L;
        String issue="202612231440";
        long n=TargetIssueResolver.sequenceOrdinalSU1(issue);
        long last=open+60000-LiveShadowsR27.FREEZE_MARGIN_MS;
        var due=AtomTrafficR24.due(issue,open,n,last-1);
        assertNotNull(due);assertEquals(n+1,due.ordinal);
        assertEquals("202612240001",due.target);assertEquals(open+60000,due.deadline);
        assertNull(AtomTrafficR24.due(issue,open,n,last));
        assertNull(AtomTrafficR24.due(issue,open,n,open-1));
        assertNull(AtomTrafficR24.due(issue,open,n+1,open));
    }
    @Test public void malformedOrUnrepresentableClocksNeverEnterHistory(){
        long open=1700000000000L;
        for(String head:new String[]{null,"202612231441","202612230000","201912311440","210012311440","202602300001","?"})
            assertNull(AtomTrafficR24.due(head,open,0,open));
        assertNull(AtomTrafficR24.due("202612230001",Long.MAX_VALUE-1,0,Long.MAX_VALUE));
        assertNull(AtomTrafficR24.due("202612230001",0,0,0));
    }
    @Test public void forecastNeedsSameCompleteHistoryEvenWhenHeadMatches(){
        for(int count:new int[]{1,23,24,480,544}){
            ReplayDatasetR27 d=CausalRowsR24Test.dataset(count,-1,-1,count);
            int i=count-1;
            var due=AtomTrafficR24.due(d.issues[i],d.openTimeR31[i],d.ordinals[i],d.openTimeR31[i]+5000);
            assertNotNull(due);assertEquals(count>=AtomReplayR27.MIN_ROWS,due.sameSource(d));
            assertFalse(due.sameSource(CausalRowsR24Test.dataset(count+1,-1,-1,count)));
            d.openTimeR31[i]++;assertFalse(due.sameSource(d));
        }
    }
    @Test public void aReorderedDrawWithTheOldSettlementHashCannotTrain(){
        String issue="202612230001";
        String h=HashingSU1.text("R815_DRAW_V2|"+issue+"|1|2|3|4|5|6|7|8|9|10");
        var y=new OnlineResearchWindowR30R1.Label(issue,100,150,null,h,h,151,"COMPLETED");
        assertTrue(AtomTrafficR24.matches(y,new int[]{1,2,3,4,5,6,7,8,9,10}));
        assertFalse(AtomTrafficR24.matches(y,new int[]{1,2,3,4,5,6,7,8,10,9}));
        assertFalse(AtomTrafficR24.matches(y,new int[]{1,2,3,4,5,6,7,8,9,9}));
    }
}
