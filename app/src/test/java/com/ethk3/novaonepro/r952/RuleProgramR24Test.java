package com.ethk3.novaonepro.r952;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class RuleProgramR24Test {
    @Test public void orderedPairsAreAppendStableAndDoNotWrap(){
        Set<Long> seen=new HashSet<>();
        long offset=0;
        for(int n=2;n<=420;n++){
            for(int added=0;added<2*(n-1);added++){
                int[] xy=RuleProgramR24.pair(offset++);
                assertEquals(n,Math.max(xy[0],xy[1]));
                assertTrue(Math.min(xy[0],xy[1])>=1);assertNotEquals(xy[0],xy[1]);
                assertTrue(seen.add(((long)xy[0]<<32)+xy[1]));
            }
            assertEquals(n*(n-1),seen.size());
        }
        long start=4097L*4096;
        assertArrayEquals(new int[]{4098,1},RuleProgramR24.pair(start));
        assertArrayEquals(new int[]{4096,4097},RuleProgramR24.pair(start-1));
        assertThrows(IllegalArgumentException.class,()->RuleProgramR24.pair(-1));
        assertThrows(IllegalArgumentException.class,()->RuleProgramR24.pair(Long.MAX_VALUE));
    }
    @Test public void structuralEquivalenceAndDirectionSurviveNestedOperators(){
        Set<String> programs=new HashSet<>();
        for(String s:RuleStreamR24.RECIPES)assertTrue(programs.add(new RuleProgramR24(s).id));
        assertEquals(4,programs.size());
        assertEquals(new RuleProgramR24("R L ADD").id,new RuleProgramR24("L R ADD").id);
        assertNotEquals(new RuleProgramR24("R L SUBTRACT").id,new RuleProgramR24("L R SUBTRACT").id);
        assertEquals(new RuleProgramR24("L R MAXIMUM L ABS_DIFFERENCE").id,
                new RuleProgramR24("L R L MAXIMUM ABS_DIFFERENCE").id);
        assertFalse(new RuleProgramR24("L R MAXIMUM L ABS_DIFFERENCE").symmetric);
        for(String s:new String[]{"","L","L L ADD","R L","L R CALL","L R ADD R","L ADD R","R R SUBTRACT L ADD",
                "L R MULTIPLY R L MULTIPLY SUBTRACT","R L RANDOM","L  R ADD","L R ADD "})
            assertThrows(s,IllegalArgumentException.class,()->new RuleProgramR24(s));
    }
    @Test public void reviewBoundariesAreStrict(){
        long first=1800000000000L,limit=RollingReviewR24.KEEP_MS;
        assertFalse(RollingReviewR24.timely(first,first-1));
        assertTrue(RollingReviewR24.timely(first,first));
        assertTrue(RollingReviewR24.timely(first,first+limit-1));
        assertFalse(RollingReviewR24.timely(first,first+limit));
    }
}
