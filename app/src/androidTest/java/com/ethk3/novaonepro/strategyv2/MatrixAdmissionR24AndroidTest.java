package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.DatabaseCoordinator.CommitOutcome;
import com.ethk3.novaonepro.DatabaseCoordinator.WriteRejectedR31;
import org.junit.Test;

import static org.junit.Assert.*;

public final class MatrixAdmissionR24AndroidTest {
    @Test public void onlyExplicitBacklogRollbacksBeforeOriginalDeadlineCanReenter(){
        String put="R930_MATRIX_SNAPSHOT_PUT", queue="RESOURCE_QUEUE", phase="ADMISSION";
        IllegalStateException backlog=new IllegalStateException(
                "R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN");
        int n=0;
        for(CommitOutcome state:CommitOutcome.values())
            for(String operation:new String[]{put,"OTHER"})
                for(String kind:new String[]{queue,"DISK_FULL"})
                    for(String step:new String[]{phase,"TRANSACTION"})
                        for(Throwable cause:new Throwable[]{backlog,null,new IllegalStateException("other")})
                            for(long at:new long[]{99L,100L,101L,-1L}){
                                WriteRejectedR31 rejection=new WriteRejectedR31(kind,operation,step,state,cause);
                                boolean retry=ReportMatrixExerciseR24.backlog(rejection,at,100L);
                                assertEquals(state==CommitOutcome.ROLLED_BACK&&put.equals(operation)
                                        &&queue.equals(kind)&&phase.equals(step)&&cause==backlog&&at==99L,retry);
                                if(retry)n++;
                            }
        assertEquals(1,n);
    }
}
