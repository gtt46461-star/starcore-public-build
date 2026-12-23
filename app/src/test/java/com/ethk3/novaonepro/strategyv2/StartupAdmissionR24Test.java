package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DatabaseCoordinator.CommitOutcome;
import com.ethk3.novaonepro.DatabaseCoordinator.WriteRejectedR31;
import com.ethk3.novaonepro.StartupStageJournalR341.Stage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public final class StartupAdmissionR24Test {
    private static final String OP="R26_RUNTIME_SCHEMA";
    static WriteRejectedR31 denied(){return new WriteRejectedR31("TEMP_TIMEOUT",OP,"WAIT",CommitOutcome.ROLLED_BACK,null);}
    static <T> T invoke(DatabaseCoordinator.WriteCallable<T> job){
        try{return job.call(null);}catch(RuntimeException failure){throw failure;}catch(Exception e){throw new AssertionError(e);}
    }
    @Test public void sameStepOnlyAndNoReplayAfterEntry(){
        var delays=new ArrayList<Long>();
        var gate=new StartupAdmissionR24(()->false,delays::add);
        gate.begin();
        gate.enter(Stage.UPGRADE_TRANSFORM);
        var admitted=new AtomicInteger();
        var body=new AtomicInteger();
        int r=gate.run(OP,job->{
            if(admitted.incrementAndGet()<3)throw denied();
            return invoke(job);
        },db->body.incrementAndGet());
        assertEquals(1,r);
        assertEquals(1,body.get());
        assertEquals(Arrays.asList(35L,70L),delays);
        assertTrue(gate.current().contains("步内重试 2 次"));
        try{
            gate.run(OP,StartupAdmissionR24Test::invoke,db->{body.incrementAndGet();throw denied();});
            fail("replayed");
        }catch(WriteRejectedR31 expected){assertEquals(2,body.get());}
        assertEquals(2,delays.size());
        gate.audit("VERIFY",12,95,false);
        assertTrue(gate.current().contains("12 / 95"));
        gate.priority();
        assertTrue(gate.current().contains("结算"));
    }
    @Test public void wholeTurnAndCancellationAreBounded(){
        var tries=new AtomicInteger();
        var gate=new StartupAdmissionR24(()->false,value->{});
        gate.begin();
        for(int step=0;step<4;step++){
            try{gate.run(OP,job->{tries.incrementAndGet();throw denied();},db->0);fail();}
            catch(WriteRejectedR31 ok){}
        }
        assertEquals(10,tries.get());
        var stop=new AtomicBoolean();
        var halt=new StartupAdmissionR24(stop::get,x->stop.set(true));
        halt.begin();
        try{halt.run(OP,job->{tries.incrementAndGet();throw denied();},db->0);fail();}
        catch(IllegalStateException end){assertEquals("R34_STARTUP_CANCELLED",end.getMessage());}
        assertEquals(11,tries.get());
    }
    @Test public void wrongOperationFailedBodyUnknownCommitAndUnstructuredDiagnosticsAreRejected(){
        int accepted=0;
        for(String op:new String[]{OP,"LIVE","R31_UPGRADE_A","R34_RETENTION_UNIT"})
            for(String phase:new String[]{"WAIT","ADMISSION","BEFORE_SQL","BEGIN","BODY","COMMIT","READBACK"})
                for(String category:new String[]{"TEMP_TIMEOUT","LOCK_BUSY","INTEGRITY","DEPENDENCY"})
                    for(CommitOutcome outcome:CommitOutcome.values()){
                        var f=new WriteRejectedR31(category,op,phase,outcome,null);
                        if(StartupAdmissionR24.retry(op,f)){
                            accepted++;
                            assertEquals(OP,op);assertEquals(CommitOutcome.ROLLED_BACK,outcome);
                            assertTrue(Arrays.asList("WAIT","ADMISSION","BEGIN","BEFORE_SQL").contains(phase));
                            assertTrue(category.equals("TEMP_TIMEOUT")||category.equals("LOCK_BUSY"));
                        }
                    }
        assertEquals(8,accepted);
        assertFalse(StartupAdmissionR24.retry("R34_RUNTIME_BASE",denied()));
        assertEquals("TEMP_TIMEOUT:ROLLED_BACK:R26_RUNTIME_SCHEMA:WAIT",
                StartupAdmissionR24.detail(new RuntimeException("secret",denied()),"TEMP_TIMEOUT","ROLLED_BACK"));
        var corrupt=new WriteRejectedR31("TEMP_TIMEOUT","user/path","SQL sample",CommitOutcome.ROLLED_BACK,null);
        assertEquals("TEMP_TIMEOUT:ROLLED_BACK:UNKNOWN:UNKNOWN",StartupAdmissionR24.detail(corrupt,"TEMP_TIMEOUT","ROLLED_BACK"));
    }
}
