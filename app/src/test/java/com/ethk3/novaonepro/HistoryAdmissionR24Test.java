package com.ethk3.novaonepro;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;
import com.ethk3.novaonepro.DatabaseCoordinator.CommitOutcome;
import com.ethk3.novaonepro.DatabaseCoordinator.WriteRejectedR31;

public final class HistoryAdmissionR24Test {
    private static final String PAGE="R914_DRAW_HISTORY_BATCH";
    private static final String DEBT="R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN";
    private static final String LIVE="R32_PREDRAW_SUFFIX";
    private static WriteRejectedR31 exact(){
        return new WriteRejectedR31("RESOURCE_QUEUE",PAGE,"ADMISSION",CommitOutcome.ROLLED_BACK,
                new IllegalStateException(DEBT));
    }
    private static Integer call(DatabaseCoordinator.WriteCallable<Integer> page){
        try{return page.call(null);}
        catch(RuntimeException e){throw e;}
        catch(Exception e){throw new AssertionError(e);}
    }
    @Test public void exactRollbackOnlyOneOfAllAdmissionVariantsMayReenter(){
        int cases=0,allowed=0;
        for(String op:new String[]{PAGE,LIVE})
        for(String source:new String[]{PAGE,LIVE})
        for(String phase:new String[]{"ADMISSION","CALLBACK","COMMIT","READBACK"})
        for(String category:new String[]{"RESOURCE_QUEUE","DEPENDENCY","INTEGRITY"})
        for(CommitOutcome fate:CommitOutcome.values())
        for(Throwable cause:new Throwable[]{new IllegalStateException(DEBT),new IllegalStateException(DEBT+" "),
                new IllegalArgumentException(DEBT),null})
        for(boolean progress:new boolean[]{true,false}){
            WriteRejectedR31 reject=new WriteRejectedR31(category,source,phase,fate,cause);
            AtomicInteger enters=new AtomicInteger(),drained=new AtomicInteger(),commits=new AtomicInteger();
            boolean eligible=PAGE.equals(op)&&op.equals(source)&&phase.equals("ADMISSION")
                    && category.equals("RESOURCE_QUEUE") && fate==CommitOutcome.ROLLED_BACK
                    && cause instanceof IllegalStateException && DEBT.equals(cause.getMessage());
            try{
                int rows=HistoryAdmissionR24.submit(op,db->{commits.incrementAndGet();return 8;},
                        (name,page)->{assertEquals(op,name);if(enters.incrementAndGet()==1)throw reject;return call(page);},
                        ()->{drained.incrementAndGet();return progress;});
                assertTrue(eligible&&progress);
                assertEquals(8,rows);allowed++;
            }catch(WriteRejectedR31 failed){
                assertFalse(eligible&&progress);assertSame(reject,failed);
            }
            assertEquals(eligible?1:0,drained.get());
            assertEquals(eligible&&progress?2:1,enters.get());
            assertEquals(eligible&&progress?1:0,commits.get());
            cases++;
        }
        assertEquals(1536,cases); assertEquals(1,allowed);
    }

    @Test public void nestedRefusalCannotReenterAfterBodyOrCommit(){
        for(boolean during:new boolean[]{false,true}){
            WriteRejectedR31 fail=exact();
            AtomicInteger body=new AtomicInteger();
            try{
                HistoryAdmissionR24.submit(PAGE,db->{body.incrementAndGet();if(during)throw fail;return 8;},
                        (name,page)->{call(page);throw fail;},()->{fail("drain after entry");return true;});
                fail();
            }catch(WriteRejectedR31 actual){assertSame(fail,actual);}
            assertEquals(1,body.get());
        }
    }

    @Test public void secondFailureRetainsBothCausesAndStops(){
        for(boolean badDrain:new boolean[]{true,false}){
            AtomicInteger tries=new AtomicInteger();
            WriteRejectedR31 first=exact(),second=exact();
            try{
                HistoryAdmissionR24.submit(PAGE,db->8,
                        (name,page)->{throw tries.incrementAndGet()==1?first:second;},
                        ()->{if(badDrain)throw second;return true;});
                fail();
            }catch(WriteRejectedR31 failed){
                assertSame(second,failed);
                assertArrayEquals(new Throwable[]{first},failed.getSuppressed());
            }
            assertEquals(badDrain?1:2,tries.get());
        }
    }

    @Test public void committedPrefixIsNeverRunTwice(){
        int[] effects=new int[3];AtomicInteger attempt=new AtomicInteger(),drain=new AtomicInteger();
        int inserted=0;
        for(int turn=0;turn<3;turn++){
            int pageIndex=turn;
            inserted+=HistoryAdmissionR24.submit(PAGE,db->{effects[pageIndex]++;return 8;},
                (name,page)->{if(attempt.incrementAndGet()==2)throw exact();return call(page);},
                ()->{drain.incrementAndGet();return true;});
        }
        assertArrayEquals(new int[]{1,1,1},effects);assertEquals(24,inserted);
        assertEquals(4,attempt.get());assertEquals(1,drain.get());
    }

    @Test public void idleDebtControlCannotHoldTheOwnerOrAssumeProgress() {
        AtomicInteger slices = new AtomicInteger();
        HistoryAdmissionR24.makeRoom(() -> true, () -> true, () -> {slices.incrementAndGet(); return 4;}, () -> 100L);
        assertEquals(8, slices.get());
        slices.set(0);
        HistoryAdmissionR24.makeRoom(() -> true, () -> slices.get() < 6,
                () -> {slices.incrementAndGet(); return 4;}, () -> 100L);
        assertEquals(6, slices.get());
        slices.set(0);
        HistoryAdmissionR24.makeRoom(() -> slices.get() == 0, () -> true,
                () -> {slices.incrementAndGet(); return 4;}, () -> 100L);
        assertEquals(1, slices.get());
        for (int refused : new int[]{0, -1}) {
            slices.set(0);
            HistoryAdmissionR24.makeRoom(() -> true, () -> true,
                    () -> {slices.incrementAndGet(); return refused;}, () -> 100L);
            assertEquals(1, slices.get());
        }
        HistoryAdmissionR24.makeRoom(() -> false, () -> true, () -> {throw new AssertionError();}, () -> 0L);
        HistoryAdmissionR24.makeRoom(() -> true, () -> false, () -> {throw new AssertionError();}, () -> 0L);
    }

    @Test public void clockOrInterruptionStopsBeforeTheNextDrain() {
        for (int tick : new int[]{-1, 800, 801}) {
            AtomicInteger clock = new AtomicInteger(50);
            HistoryAdmissionR24.makeRoom(() -> true, () -> true,
                    () -> {throw new AssertionError();}, () -> clock.getAndAdd(tick));
        }
        AtomicInteger slices = new AtomicInteger();
        HistoryAdmissionR24.makeRoom(() -> true, () -> true,
                () -> {slices.incrementAndGet(); return 4;}, () -> 200L * slices.get());
        assertEquals(4, slices.get());
        try {
            slices.set(0);
            HistoryAdmissionR24.makeRoom(() -> true, () -> true,
                    () -> {slices.incrementAndGet(); Thread.currentThread().interrupt(); return 4;}, () -> 50L);
            assertTrue(Thread.currentThread().isInterrupted());
            assertEquals(1, slices.get());
        } finally {
            Thread.interrupted();
        }
    }
}
