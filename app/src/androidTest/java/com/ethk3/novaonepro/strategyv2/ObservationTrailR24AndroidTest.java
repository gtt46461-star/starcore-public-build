package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.OpportunityR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;

public final class ObservationTrailR24AndroidTest {
    private static ObservationTrailR24 read(SQLiteDatabase db){
        var r=ObservationTrailR24.read(db,new CancellationSignal());
        assertEquals("",r.error);
        return r;
    }
    static void count(ObservationTrailR24.Step row,int n,int settled,int pending,int skipped,int missed,int unknown){
        assertEquals(n,row.scheduled);
        assertEquals(settled,row.settled);
        assertEquals(pending,row.waiting());
        assertEquals(skipped,row.skipped());
        assertEquals(missed,row.late);
        assertEquals(unknown,row.unknown());
    }
    @Test public void ordinaryObserversStayPartitionedWhenOneRetriesRetiresOrNeverFreezes()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setup(db,true);
            assertTrue(read(db).steps.isEmpty());
            var normal=add(db,"OBSERVE_REPAIR1","one",0);
            var pending=add(db,"OBSERVE","waiting",0);
            var nominated=add(db,"ACTIVE","shadow",2);
            var only=add(db,"CONTROL_I00","base",3);
            var skipped=add(db,"OBSERVE","held",0);
            var missed=add(db,"OBSERVE","missed",0);
            apply(db,registration(List.of(pending)),true);
            stage(db,List.of(normal,nominated,only),false,false);
            stage(db,List.of(skipped),false,true);
            stage(db,List.of(missed),true,false);
            // The transaction returned no writer receipt. Even a complete
            // forecast row in that case may never be counted as on-time.
            db.execSQL("INSERT INTO r27_live_frozen SELECT ?,target_ordinal,target_issue,position,probabilities,n1,n2,n3,"+
                    "act,status,frozen_at,deadline_at,hit,settled_at FROM r27_live_frozen WHERE policy_hash=?",
                    new Object[]{pending.id,normal.id});
            var r=read(db);assertEquals(24,r.steps.size());
            count(r.total,4,0,1,1,1,1);
            assertEquals(ISSUE,r.steps.get(23).issue);
            db.execSQL("UPDATE r27_live_shadow SET status='RETIRED_TO_ARCHIVE'");
            draw(db,0);finish(db);finish(db);
            count(read(db).total,4,1,0,1,1,1);
            assertThrows(android.database.sqlite.SQLiteException.class,()->
                    db.execSQL("DELETE FROM r29_freeze_return_r24 WHERE policy_hash=?",new Object[]{normal.id}));
            count(read(db).total,4,1,0,1,1,1);
            assertEquals(1,value(db,"SELECT count(*) FROM r29_freeze_verdict_r24 WHERE policy_hash='"+normal.id+"'"));
        }
    }
    @Test public void latePageGapsDoNotCollapseToAdjacentDatesOrReassignLegacyCounts()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setup(db,true);
            db.execSQL("INSERT INTO r27_opportunity VALUES(?,?,5,5,3,5,0,1)",new Object[]{ORD,ISSUE});
            assertTrue(read(db).steps.isEmpty());
            var one=add(db,"OBSERVE","pending",0);
            for(int i:new int[]{0,1,24}){
                var b=new ResearchWriteQueueR27.Batch();
                OpportunityR24.register(b,List.of(one),ORD+i,issue(i),AT);
                apply(db,b,true);
            }
            var r=read(db);
            count(r.total,2,0,0,0,0,2);
            assertEquals(issue(1),r.steps.get(0).issue);
            assertEquals(issue(24),r.steps.get(23).issue);
            assertEquals(0,r.steps.get(9).scheduled);
            assertTrue(r.steps.get(9).describe().contains("无观察登记"));
            assertThrows(android.database.sqlite.SQLiteException.class,()->
                    db.execSQL("UPDATE "+OpportunityR24.TABLE+" SET target_issue=? WHERE target_ordinal=?",new Object[]{ISSUE,ORD+1}));
            db.execSQL("INSERT INTO "+OpportunityR24.TABLE+" VALUES(?,?,?,'OBSERVER','OBSERVE',?)",
                    new Object[]{one.id,ORD+2,ISSUE,AT});
            var bad=ObservationTrailR24.read(db,new CancellationSignal());
            assertFalse(bad.error.isEmpty());assertTrue(bad.steps.isEmpty());
        }
    }
    @Test public void noSchemaAndCancelledSnapshotAreDifferentFromAnEmptyRoster(){
        try(var db=SQLiteDatabase.create(null)){
            var c=new CancellationSignal();
            assertFalse(ObservationTrailR24.read(db,c).error.isEmpty());
            c.cancel();
            assertThrows(OperationCanceledException.class,()->ObservationTrailR24.read(db,c));
            assertThrows(IllegalArgumentException.class,()->new ObservationTrailR24.Step(ISSUE,2,2,1,1,1));
        }
    }
}
