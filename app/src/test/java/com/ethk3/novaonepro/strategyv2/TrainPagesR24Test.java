package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ResearchPoolR27.Outcome;

/** Worker scheduling checks, no substitutions for the on-device writer. */
public class TrainPagesR24Test {
    static final class Worker implements TrainPagesR24.Page {
        final List<Long> sealed=new ArrayList<>();
        long clock,until=100;
        int failAt=-1;
        boolean stop,preempt;
        public Outcome run(){
            clock+=21;
            if(failAt==sealed.size())throw new IllegalStateException("TEST_ROLLBACK");
            if(preempt)until+=100;
            sealed.add((long)sealed.size()+1);
            return Outcome.progress(64,sealed.size());
        }
        Outcome runPages()throws Exception{
            return TrainPagesR24.train(this,()->!stop,()->until,()->clock);
        }
    }
    @Test public void consumeSpareTimeOnceAndKeepExactBatchBoundaries()throws Exception{
        Worker w=new Worker();
        var done=w.runPages();
        assertEquals(List.of(1L,2L,3L,4L),w.sealed);
        assertEquals(256,done.units);assertEquals(4L,done.cursor);assertTrue(w.clock<w.until);
        w.until+=100;w.stop=true;
        assertEquals(64,w.runPages().units);
        w.stop=false;w.preempt=true;
        assertEquals(64,w.runPages().units);
        assertEquals(6,w.sealed.size());
    }
    @Test public void rollbackDoesNotDuplicateTheTwoCommittedPages()throws Exception{
        Worker w=new Worker();w.failAt=2;
        assertThrows(IllegalStateException.class,w::runPages);
        assertEquals(List.of(1L,2L),w.sealed);
        w.until=w.clock+100;w.failAt=-1;
        assertEquals(6L,w.runPages().cursor);
        assertEquals(List.of(1L,2L,3L,4L,5L,6L),w.sealed);
    }
    @Test public void noGrantWaitAndTailBatchTerminateRun()throws Exception{
        Worker w=new Worker();w.until=0;
        assertEquals(64,w.runPages().units);
        var idle=Outcome.idle("SOURCE_CHANGED",4,5);
        assertSame(idle,TrainPagesR24.train(()->idle,()->true,()->100,()->0));
        assertEquals(7,TrainPagesR24.train(()->Outcome.progress(7,1),()->true,()->100,()->0).units);
        int[] n={0};
        var after=TrainPagesR24.train(()->++n[0]==1?w.run():idle,()->true,()->1000,()->w.clock);
        assertEquals(2,n[0]);assertEquals(64,after.units);assertEquals(2L,after.cursor);
    }
    @Test public void aRepeatedProgressCursorCannotClaimTwice(){
        int[] now={0};
        assertThrows(IllegalStateException.class,()->TrainPagesR24.train(
                ()->Outcome.progress(64,3),()->true,()->200,()->now[0]++));
    }
}
