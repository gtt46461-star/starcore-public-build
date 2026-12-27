package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DatabaseCoordinator;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.OpportunityR24AndroidTest.*;

public final class ObserverPagesR24AndroidTest {
    @Test public void observersAndControlsAloneCannotOpenQualificationEvenAfterRetirement(){
        try(var db=SQLiteDatabase.create(null)){
            setup(db,false);
            for(String sql:SchemaR27.DDL)db.execSQL(sql);
            assertTrue(LiveShadowsR27.emptyFieldR24(db));
            for(String status:new String[]{"OBSERVE","OBSERVE_REPAIR1","CONTROL_I00","CONTROL_NULL"}){
                add(db,status,"o-"+status,0);
                assertTrue(status,LiveShadowsR27.emptyFieldR24(db));
            }
            for(String status:new String[]{"ACTIVE","ACTIVE_REPAIR1"}){
                var active=add(db,status,"a-"+status,1);
                assertFalse(status,LiveShadowsR27.emptyFieldR24(db));
                db.execSQL("UPDATE r27_live_shadow SET status='RETIRED' WHERE policy_hash=?",new Object[]{active.id});
                assertTrue(status,LiveShadowsR27.emptyFieldR24(db));
            }
        }
    }
    @Test public void beforeScoringAllMembersAreScheduledAndLatePagesCannotEraseEarlyFreezes()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setup(db,true);
            long now=System.currentTimeMillis(),deadline=now+60000;
            db.execSQL("INSERT INTO draws(issue,open_time,dirty) VALUES(?,?,0)",new Object[]{issue(-1),now});
            var members=new ArrayList<LiveShadowsR27.Shadow>();
            for(int i=0;i<9;i++)members.add(add(db,"OBSERVE_REPAIR1","group-"+i,0));
            var plan=new ObserverPagesR24(members,ORD);
            var b=plan.roster(issue(-1),deadline,now);
            assertTrue(plan.samePending(db));
            assertFalse(new ObserverPagesR24(members.subList(0,8),ORD).samePending(db));
            apply(db,b,false);
            assertEquals(0,value(db,"SELECT count(*) FROM "+OpportunityR24.TABLE));
            apply(db,b,true);
            counts(db,"OBSERVER",9,0,0,0,0,1);
            var early=plan.page(0,now,deadline);
            assertEquals(3,early.size());
            ObserverPagesR24.requireCurrent(db,early,ORD);
            stage(db,early,false,false);counts(db,"OBSERVER",9,3,3,0,0,1);
            // At the inclusive five-second cutoff all remaining scheduled
            // positions take the ordinary explicit missed-deadline pathway.
            assertFalse(plan.samePending(db));
            assertTrue(new ObserverPagesR24(plan.order.subList(3,9),ORD).samePending(db));
            var late=plan.page(early.size(),deadline-5000,deadline);
            assertEquals(6,late.size());
            stage(db,late,true,false);counts(db,"OBSERVER",9,3,3,0,6,1);
            apply(db,registration(members),true);counts(db,"OBSERVER",9,3,3,0,6,1);
            assertEquals(0,value(db,"SELECT count(*) FROM r27_opportunity"));
            assertEquals(0,value(db,"SELECT count(*) FROM r29_qual_calendar WHERE experiment_id<>'"+ID+"'"));
        }
    }
    @Test public void retiredArmKeepsScheduleButCannotUseOldStatus()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setup(db,true);
            var a=add(db,"OBSERVE","early",0);var b=add(db,"OBSERVE","other",0);
            var both=List.of(a,b);
            apply(db,registration(both),true);
            db.execSQL("UPDATE r27_live_shadow SET status='OBSERVE_REPAIR1_RETIRED' WHERE policy_hash=?",new Object[]{a.id});
            ObserverPagesR24.requireCurrent(db,List.of(b),ORD);
            assertThrows(IllegalStateException.class,()->ObserverPagesR24.requireCurrent(db,both,ORD));
            counts(db,"OBSERVER",2,0,0,0,0,1);
            assertThrows(IllegalArgumentException.class,()->new ObserverPagesR24(List.of(a,a),ORD));
            assertThrows(IllegalArgumentException.class,()->new ObserverPagesR24(List.of(a,add(db,"CONTROL_NULL","control",0)),ORD));
            assertNotEquals(new ObserverPagesR24(both,ORD).order.get(0),new ObserverPagesR24(both,ORD+1).order.get(0));
            assertEquals(0,value(db,"SELECT count(*) FROM r27_live_frozen"));
        }
    }
    @Test public void noUnknownOutcomeCanMasqueradeAsAConfirmedRosterRollback(){
        for(var state:DatabaseCoordinator.CommitOutcome.values()){
            var error=new DatabaseCoordinator.WriteRejectedR31("BUG","R27_OBSERVE_ROSTER_R24","END",state,
                    new IllegalStateException("R27_WRITE_PRECONDITION:OBSERVE_ROSTER_R24"));
            assertEquals(state==DatabaseCoordinator.CommitOutcome.ROLLED_BACK,ObserverPagesR24.rolledBackRoster(error));
            assertFalse(ObserverPagesR24.rolledBackRoster(new DatabaseCoordinator.WriteRejectedR31(
                    "BUG","R27_OTHER","END",state,error.getCause())));
            assertFalse(ObserverPagesR24.rolledBackRoster(new DatabaseCoordinator.WriteRejectedR31(
                    "BUG","R27_OBSERVE_ROSTER_R24","END",state,new IllegalStateException("R27_WRITE_PRECONDITION:OTHER"))));
            assertFalse(ObserverPagesR24.rolledBackRoster(new DatabaseCoordinator.WriteRejectedR31(
                    "BUG","R27_OBSERVE_ROSTER_R24","END",state,new IllegalStateException("OTHER"))));
        }
    }
}
