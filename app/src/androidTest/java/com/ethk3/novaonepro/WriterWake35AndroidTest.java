package com.ethk3.novaonepro;

import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

import static org.junit.Assert.*;

public final class WriterWake35AndroidTest {
    @Test public void backlogAfterSettlementWakesTheOwnerWithoutReplayingTheBody()throws Exception{
        FutureTask<Void> worker=new FutureTask<>(()->{
            DbStore store=new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            var db=store.readable();
            var writer=store.coordinatorForResearchR952();
            ArrayList<Runnable> scheduled=new ArrayList<>();
            ArrayList<Long> delays=new ArrayList<>();
            AtomicInteger turns=new AtomicInteger(),bodies=new AtomicInteger();
            FaultControlLoopR334 loop=new FaultControlLoopR334(2000L,()->100L,
                    new FaultControlLoopR334.Scheduler(){
                        public boolean postDelayed(Runnable r,long delay){
                            assertTrue(writer.outsideWriterR24());
                            assertFalse(db.inTransaction());
                            delays.add(delay);scheduled.add(r);return true;
                        }
                        public void remove(Runnable r){scheduled.remove(r);}
                    },()->{
                        if(turns.incrementAndGet()>1)WriterHoldFaultsR31.drainControlSliceR32(store);
                    });
            try{
                assertNull("use a fresh isolated database",store.getLatestDraw());
                // Consume the legitimate five-second fairness turn. A newly opened
                // idle store may admit its first research write even under pressure.
                assertEquals(Integer.valueOf(1),writer.runAtomicWriteOrThrowF01(
                        "SYNTHETIC_SU1_PREOPEN",w->{
                            try(var row=w.rawQuery("SELECT count(*) FROM draws",null)){
                                assertTrue(row.moveToFirst());assertEquals(0,row.getInt(0));
                            }
                            return 1;
                        }));
                DatabaseCoordinator.attachFaultControlR35(loop);
                loop.start();scheduled.remove(0).run();
                assertEquals(Arrays.asList(0L,2000L),delays);
                Runnable stale=scheduled.get(0);
                for(int n=0;n<29;n++)WriterHoldFaultsR31.observe("R35_POSTOPEN_FIXTURE",false,0,211,
                        false,DatabaseCoordinator.CommitOutcome.COMMITTED);
                assertTrue(WriterHoldFaultsR31.deferResearch());
                String operation="SYNTHETIC_SU1_POSTOPEN";
                DatabaseCoordinator.WriteCallable<Integer> body=w->bodies.incrementAndGet();
                for(int i=0;i<2;i++){
                    var refusal=assertThrows(DatabaseCoordinator.WriteRejectedR31.class,
                            ()->writer.runAtomicWriteOrThrowF01(operation,body));
                    assertEquals(operation,refusal.operation);
                    assertEquals("RESOURCE_QUEUE",refusal.category);
                    assertEquals("ADMISSION",refusal.phase);
                    assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,refusal.commitOutcome);
                    assertEquals("R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN",refusal.getCause().getMessage());
                }
                assertEquals(0,bodies.get());
                assertEquals(Arrays.asList(0L,2000L,50L),delays);
                stale.run();assertEquals(1,turns.get());assertEquals(1,scheduled.size());
                for(int i=0;i<18&&WriterHoldFaultsR31.hasWorkR35();i++)scheduled.remove(0).run();
                assertFalse(WriterHoldFaultsR31.snapshot().toString(),WriterHoldFaultsR31.deferResearch());
                try(var row=db.rawQuery("SELECT count(*),count(DISTINCT event_id) FROM r31_runtime_fault "
                        +"WHERE operation='R35_POSTOPEN_FIXTURE'",null)){
                    assertTrue(row.moveToFirst());assertEquals(29,row.getInt(0));assertEquals(29,row.getInt(1));
                }
                assertEquals(0,bodies.get());
                assertEquals(Integer.valueOf(1),writer.runAtomicWriteOrThrowF01(operation,body));
                assertEquals(1,bodies.get());
            }finally{
                DatabaseCoordinator.detachFaultControlR35(loop);
                loop.stop();store.close();
            }
            return null;
        });
        new Thread(worker,"r35-postopen-backlog").start();
        worker.get(180,TimeUnit.SECONDS);
    }
}
