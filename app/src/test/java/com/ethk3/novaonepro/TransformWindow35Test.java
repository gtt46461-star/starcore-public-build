package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;
import com.ethk3.novaonepro.DatabaseCoordinator.WriteClass;
import com.ethk3.novaonepro.DatabaseCoordinator.WriteContext;
import com.ethk3.novaonepro.research.slowstage.StageClock;

public final class TransformWindow35Test {
    @Test public void scopeRequiresIdleWriterExactTurnAndNoExistingDeadline(){
        int accepted=0;
        for(WriteClass kind:WriteClass.values())
            for(String op:new String[]{"R26_RUNTIME_SCHEMA","R26_RUNTIME_SCHEMA_RETRY","R34_RUNTIME_BASE","LIVE_FREEZE"})
                for(int flags=0;flags<16;flags++){
                    WriteContext c=WriteContext.of(kind,op);
                    if((flags&4)!=0)c=c.withDeadlineMonoMs(123L);
                    if(DatabaseCoordinator.canParkTransformR35(c,(flags&1)!=0,(flags&2)!=0,(flags&8)!=0?123L:null)){
                        accepted++;
                        assertEquals(1,flags);assertEquals(WriteClass.MIGRATION,kind);
                        assertEquals("R26_RUNTIME_SCHEMA",op);
                    }
                }
        assertEquals(1,accepted);
    }
    @Test public void pauseStopsAtOriginalBoundaryEvenAcrossTheYear(){
        long due=StageClock.due("202701010001");
        for(int start=-5001;start<=5001;start++){
            long spent=0;
            for(int i=0;i<201;i++){
                long delta=DatabaseCoordinator.transformPauseR35(due+start+spent,spent);
                if(delta==0)break;
                assertTrue(delta>0 && delta<=50);
                spent+=delta;
            }
            assertEquals(start>=-5000 && start<5000?5000-start:0,spent);
        }
    }
    @Test public void stuckInvalidOrJumpingWallCannotExtendWaitOrCreateAGrant(){
        long due=StageClock.due("202612291439");
        assertEquals(0,DatabaseCoordinator.transformPauseR35(0,0));
        assertEquals(0,DatabaseCoordinator.transformPauseR35(due,-1));
        assertEquals(1,DatabaseCoordinator.transformPauseR35(due,9999));
        assertEquals(0,DatabaseCoordinator.transformPauseR35(due,10000));
        assertEquals(0,DatabaseCoordinator.transformPauseR35(due,Long.MAX_VALUE));
        assertTrue(DatabaseCoordinator.calendarReservedR35(due,false,0));
        assertTrue(DatabaseCoordinator.timedSchemaR24(WriteClass.MIGRATION,"R26_RUNTIME_SCHEMA",false));
    }
}
