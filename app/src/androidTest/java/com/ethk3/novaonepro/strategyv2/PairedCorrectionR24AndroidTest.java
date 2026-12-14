package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PairedCalendarR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.tx;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.LateSegmentR24AndroidTest.target;
import static com.ethk3.novaonepro.strategyv2.PairedFenceR24.*;
import org.junit.runner.RunWith;
import org.junit.Test;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PairedCorrectionR24AndroidTest {
    static ControlRegistryR24.Scope seed(SQLiteDatabase db)throws Exception{
        var scope=historical(db);
        for(int i=0;i<4;i++)add(db,scope,i,-1,Kind.GOOD);
        assertEquals(12,close(db,3));
        return scope;
    }
    @Test public void changedOriginConflictWrongTimeSwapAndChangedVersionRejectAtCommitAndUse()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var scope=seed(db);
            String id=scope.id,a=scope.pair.random.id,z=scope.pair.shuffled.id;
            var b=PairedSupportR27.prepare(db,id,FIRST+3);
            assertNotNull(b);
            for(String sql:new String[]{
                    "UPDATE r30_confirm_trace SET trace_hash='old'",
                    "UPDATE r27_live_shadow SET semantic_abi='old' WHERE policy_hash='"+a+"'",
                    "UPDATE r27_live_shadow SET temperature=0.75 WHERE policy_hash='"+id+"'",
                    "UPDATE r27_eprocess SET target_rate=0.75 WHERE policy_hash='"+id+"'",
                    "UPDATE r29_qual_calendar SET first_ordinal=first_ordinal+1 WHERE experiment_id='"+z+"'",
                    "UPDATE r29_qual_calendar SET origin='LEGACY_FIRST_FREEZE_LOWER_BOUND' WHERE experiment_id='"+a+"'",
                    "UPDATE r27_live_frozen SET target_issue='"+target(0)+"' WHERE policy_hash='"+z+"' AND target_ordinal="+(FIRST+1),
                    "UPDATE r27_live_frozen SET hit=1-hit WHERE policy_hash='"+id+"' AND target_ordinal IN ("+FIRST+","+(FIRST+1)+")",
                    "UPDATE r27_live_shadow SET status='CONTROL_I00' WHERE policy_hash='"+z+"'",
                    "INSERT INTO r29_qual_conflict VALUES('"+a+"',"+FIRST+",'CONFLICT',NULL,'x','collision',1,0)",
                    "UPDATE draws SET n10=9,n9=10 WHERE issue='"+target(1)+"'",
                    "UPDATE draws SET fetch_time=fetch_time+1 WHERE issue='"+target(1)+"'"}){
                db.beginTransaction();
                try{
                    db.execSQL(sql);
                    assertEquals(sql,Integer.valueOf(-1),b.before.call(db));
                }finally{db.endTransaction();}
                db.beginTransaction();
                try{
                    assertEquals(Integer.valueOf(0),b.before.call(db));
                    for(var op:b.ops)db.execSQL(op.sql,op.args);
                    assertEquals(Integer.valueOf(0),b.after.call(db));
                    var v=PairedSupportR27.read(db,id,FIRST+3);
                    assertNull(v.reason,v.reason);
                    db.execSQL(sql);
                    assertFalse(sql,PairedSupportR27.current(db,id,v.record,FIRST,FIRST+3,evidence(v)));
                }finally{db.endTransaction();}
            }
            apply(db,b,true);
            var v=PairedSupportR27.read(db,id,FIRST+3);
            assertNull(v.reason,v.reason);
            assertFalse(PairedSupportR27.current(db,id,null,FIRST,FIRST+3,evidence(v)));
            var swapped=new LinkedHashMap<>(v.record);
            swapped.put("I00",z);swapped.put("shuffled",a);
            assertFalse(PairedSupportR27.current(db,id,swapped,FIRST,FIRST+3,evidence(v)));
            String before=epoch(db);
            tx(db,()->RollingFixtureR24.evict(db,target(1)));
            assertEquals(before,epoch(db));
            assertEquals(4,audit(db,id,3).valid);
            var moved=PairedSupportR27.read(db,id,FIRST+3);
            assertNull(moved.reason,moved.reason);
            assertEquals(v.fold.root,moved.fold.root);
        }
    }

    @Test public void sparseComparisonEvenTwoPerfectMatchesPayOnlyTwoOf250()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var scope=historical(db);
            for(int i=0;i<250;i++)add(db,scope,i,1,i<2?Kind.POLICY_ONLY_WIN:Kind.OMIT);
            assertEquals(502,close(db,249));
            var p=audit(db,scope.id,249);
            assertEquals(250,p.expected);assertEquals(2,p.valid);assertEquals(62,p.gaps[1]);
            assertEquals(186L,p.details.get("notVisited"));
            assertEquals("I00_MISSING",p.reason);
            apply(db,PairedSupportR27.prepare(db,scope.id,FIRST+249),true);
            assertEquals(0,value(db,"SELECT count(*) FROM "+TIP));
            assertNull(PairedSupportR27.read(db,scope.id,FIRST+249).record);
            assertTrue(Double.isNaN(LiveShadowsR27.paired(db,scope.id,scope.pair.random.id)));
        }
    }

    @Test public void lateAt4999EvenWhenFrozenEarlierFailingAcrossThreeRoles()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var scope=historical(db);
            add(db,scope,0,-1,Kind.LATE);
            assertEquals(0,close(db,0));
            var p=audit(db,scope.id,0);
            assertEquals(0,p.valid);
            assertEquals("POLICY_SCHEDULED_MARGIN_MISSED",p.reason);
            assertArrayEquals(new int[]{1,1,1},p.gaps);
        }
    }

    @Test public void calendarEdgesAndEveryProjectedColumnIsMandatory()throws Exception{
        assertEquals("210012311440",TargetIssueResolver.fromSequenceOrdinalSU1(42602400L));
        assertEquals(1441,TargetIssueResolver.sequenceOrdinalSU1("202001020001"));
        assertTrue(PairedSupportR27.calendar(42602400L));
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var s=seed(db);
            for(long o:new long[]{0,42602401L,50000000L,50000001L,Long.MAX_VALUE}){
                assertEquals("CALENDAR",PairedSupportR27.read(db,s.id,o).reason);
                assertNull(PairedSupportR27.prepare(db,s.id,o));
            }
            String q=SupportRowsR24.SQL;
            String tail=q.substring(q.indexOf(" FROM r27_live_frozen f "));
            String[] cols=q.substring(7,q.length()-tail.length()).split(",");
            assertEquals(48,cols.length);
            for(int col=-1;col<cols.length;col++){
                var mutated=cols.clone();
                if(col>=0)mutated[col]="NULL";
                try(var c=db.rawQuery("SELECT "+String.join(",",mutated)+tail,
                        new String[]{s.id,""+FIRST,""+FIRST})){
                    assertTrue(c.moveToFirst());
                    if(col<0)assertNull(SupportRowsR24.fields(c));
                    else assertEquals(cols[col],"MISSING_FIELD",SupportRowsR24.fields(c));
                }
            }
        }
    }

    /** Use temporary read-only projections of damaged restored backups. The
     * installed append-only triggers on the real receipts stay in force. */
    @Test public void deletedOrWrongInternalReceiptAndStateCannotHideBehindValidEnds()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var s=seed(db);
            for(String id:s.ids()){
                for(String col:new String[]{"missing","digest","u","state_after"}){
                    String cond="experiment_id='"+id+"' AND target_ordinal="+(FIRST+2);
                    String[] fields={"experiment_id","target_ordinal","target_issue","act","hit","u","digest","state_after","consumed_at"};
                    for(int n=0;n<fields.length;n++)if(col.equals(fields[n])){
                        String bad=col.equals("u")?"0.75":"'corrupt'";
                        fields[n]="CASE WHEN "+cond+" THEN "+bad+" ELSE "+col+" END AS "+col;
                    }
                    String keep=col.equals("missing")?" WHERE NOT ("+cond+")":"";
                    db.execSQL("CREATE TEMP VIEW r29_qual_receipt AS SELECT "+String.join(",",fields)+" FROM main.r29_qual_receipt"+keep);
                    try{
                        var p=audit(db,s.id,3);
                        assertNotNull(col,p.reason);
                        assertTrue(col,p.reason.equals("E_PROCESS_OR_ROLE_CONFLICT")||p.valid==3);
                        var b=PairedSupportR27.prepare(db,s.id,FIRST+3);
                        assertNotNull(b);
                        apply(db,b,true);
                        assertEquals(0,value(db,"SELECT count(*) FROM "+TIP));
                        assertNull(PairedSupportR27.read(db,s.id,FIRST+3).record);
                    }finally{
                        db.execSQL("DROP VIEW temp.r29_qual_receipt");
                        db.execSQL("DELETE FROM "+DEBT);
                    }
                }
            }
            apply(db,PairedSupportR27.prepare(db,s.id,FIRST+3),true);
            assertNull(PairedSupportR27.read(db,s.id,FIRST+3).reason);
        }
    }

    @Test public void aPermanentlyMissedRegisteredControlClosesOnlyItsPairAndBoundExperiments()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var s=historical(db);
            for(int i=0;i<3;i++)add(db,s,i,1,i==1?Kind.MISSED:Kind.GOOD);
            assertEquals(7,close(db,2));
            var original=ClosedSegmentR24.read(db,s.id);
            assertEquals(3,original.n);
            String unrelated=LateSegmentR24AndroidTest.add(db,64,2,3);
            db.execSQL("INSERT INTO r27_certificate VALUES(?,'ACTIVE','{}','legacy',1,9999999999999,'legacy')",new Object[]{s.id});
            for(int i=0;i<6;i++)LateSegmentR24AndroidTest.repair(db);
            assertEquals(1,value(db,"SELECT count(*) FROM r27_live_shadow WHERE status='SEALED_PERMANENT_FREEZE'"));
            assertEquals(2,value(db,"SELECT count(*) FROM r27_live_shadow WHERE status='SEALED_COMPARISON_GAP'"));
            assertEquals(0,value(db,"SELECT count(*) FROM r27_live_shadow WHERE status IN('CONTROL_I00','CONTROL_NULL')"));
            assertEquals(1,value(db,"SELECT count(*) FROM r27_live_shadow WHERE status='ACTIVE' AND policy_hash='"+unrelated+"'"));
            assertEquals(0,value(db,"SELECT count(*) FROM r27_certificate WHERE status='ACTIVE'"));
            assertEquals(7,value(db,"SELECT count(*) FROM r29_qual_receipt"));
            assertEquals(original.digest,ClosedSegmentR24.read(db,s.id).digest);
            assertEquals(2,value(db,"SELECT count(*) FROM r29_pair_closure_r24"));
            assertEquals(4,value(db,"SELECT max(global_index) FROM r27_eprocess"));
            assertNull(ControlRegistryR24.scope(db,s.id));
            assertTrue(QualificationInboxR29.blockedForCertificate(db,s.id));
        }
    }
}
