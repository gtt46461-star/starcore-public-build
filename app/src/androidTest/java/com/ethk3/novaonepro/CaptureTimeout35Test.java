package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.GlobalResearchScheduleR932.*;
import static com.ethk3.novaonepro.HistoryContract35Test.TARGET;

public final class CaptureTimeout35Test {
    static final String COST="R952_SANDBOX_COST";
    static final String OP=ResearchCaptureLedgerR932.TABLE, EV=ResearchCaptureLedgerR932.EVENT;
    static void prepare(SQLiteDatabase db,int size) {
        db.execSQL("CREATE TABLE research_capture_reservation_v2("
                +"reservation_id TEXT PRIMARY KEY, candidate_key TEXT NOT NULL, freeze_hash TEXT NOT NULL, "
                +"study_hash TEXT NOT NULL UNIQUE, first_issue TEXT NOT NULL, planned_n INTEGER NOT NULL CHECK(planned_n>0), "
                +"schedule_version TEXT NOT NULL, cost_budget_us INTEGER NOT NULL CHECK(cost_budget_us>0), "
                +"state TEXT NOT NULL CHECK(state IN ('RESERVED','ACTIVE','COMPLETE','FAILED_GAP','RETIRED')), "
                +"next_issue TEXT NOT NULL, generation INTEGER NOT NULL DEFAULT 0, "
                +"last_reason TEXT NOT NULL DEFAULT '', created_at INTEGER NOT NULL)");
        ResearchCaptureLedgerR932.schema(db);
        for(int i=0;i<size;i++){
            db.execSQL("INSERT INTO "+RESERVATION_CP11+" VALUES(?,?,?,?,?,241,?,?,?,?,6,'',?)",
                    new Object[]{"r"+i,"algorithm:id"+i,"f"+i,"s"+i,TARGET,
                        CAPTURE_SCHEDULE_CP11,CAPTURE_COST_US_CP11,i==0?"ACTIVE":"RESERVED",TARGET,i});
            ResearchCaptureLedgerR932.record(db,TARGET,"algorithm:id"+i,"EXECUTION_STARTED",
                    "FROZEN_NUMERIC_FULL1200","",0,false);
        }
    }
    @Test public void aFailedAttemptCannotReenterTheSameOpeningOrAdvanceByStudy() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            prepare(db,2);
            db.execSQL("UPDATE "+RESERVATION_CP11+" SET last_reason=?,generation=7 WHERE reservation_id='r0'",new Object[]{COST});
            assertEquals(1,dueReservationsCP11(db,TARGET).size());
            assertEquals("r1",dueReservationsCP11(db,TARGET).get(0).id);
            CaptureReservationCP11 r=reservationForStudyCP11(db,"s0");
            try{
                tx(db,()->completeReservationCaptureCP11(db,r,r.key,r.freeze,r.study,TARGET,2));
                fail("accepted a repeated capture");
            }catch(IllegalStateException expected){assertEquals("CAPTURE_RESERVATION_CAS_LOST",expected.getMessage());}
        }
    }
    private static final long OVER=com.ethk3.novaonepro.r952.CandidateSandboxR952.MAX_COST_NS+1;
    static String state(SQLiteDatabase db){
        return text(db,"SELECT state||'|'||next_issue||'|'||generation||'|'||last_reason FROM "
                +RESERVATION_CP11+" WHERE reservation_id='r0'");
    }
    @Test public void theReceiptSurvivesReopenAndDoesNotConsumeTheOtherCandidatesSlot()throws Exception {
        File f=File.createTempFile("timeout35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                prepare(db,2);
                CaptureReservationCP11 a=dueReservationsCP11(db,TARGET).get(0);
                tx(db,()->recordTimeoutR35(db,a,TARGET,OVER));
                assertThrows(IllegalStateException.class,()->tx(db,()->recordTimeoutR35(db,a,TARGET,OVER)));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertEquals("ACTIVE|"+TARGET+"|7|"+COST,state(db));
                assertEquals("1",text(db,"SELECT count(*) FROM "+EV+" WHERE status='EXECUTION_FAILED'"));
                String reason=COST+"|ns=50000001|reservation=r0|generation=6";
                assertEquals(reason,text(db,"SELECT reason FROM "+EV+" WHERE status='EXECUTION_FAILED'"));
                assertEquals("1|1|1|0|0|EXECUTION_FAILED|51||"+reason,
                        text(db,"SELECT eligible||'|'||selected||'|'||execution_started||'|'||frozen||'|'||full1200||'|'"
                                +"||status||'|'||cost_ms||'|'||record_hash||'|'||reason FROM "+OP+" WHERE candidate_key='algorithm:id0'"));
                var b=dueReservationsCP11(db,TARGET);
                assertEquals(1,b.size());
                CaptureReservationCP11 r=b.get(0);
                assertEquals("r1",r.id);
                tx(db,()->completeReservationCaptureCP11(db,r,r.key,r.freeze,r.study,TARGET,1));
                assertTrue(dueReservationsCP11(db,TARGET).isEmpty());
                assertEquals("r1",dueReservationsCP11(db,TargetIssueResolver.next(TARGET).targetIssue).get(0).id);
                assertEquals("ACTIVE|"+TARGET+"|7|"+COST,state(db));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void failureDuringEventAppendRollsBackReservationAndOpportunity() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            prepare(db,2);
            db.execSQL("CREATE TRIGGER full_event BEFORE INSERT ON "+EV+" WHEN NEW.status='EXECUTION_FAILED' "
                    +"BEGIN SELECT RAISE(ABORT,'R35_TEST_FULL_EVENT'); END");
            var a=dueReservationsCP11(db,TARGET).get(0);
            assertThrows(RuntimeException.class,()->tx(db,()->recordTimeoutR35(db,a,TARGET,OVER)));
            assertEquals("ACTIVE|"+TARGET+"|6|",state(db));
            assertEquals("2",text(db,"SELECT count(*) FROM "+OP+" WHERE status='EXECUTION_STARTED' AND cost_ms=0"));
            assertEquals("0",text(db,"SELECT count(*) FROM "+EV+" WHERE status='EXECUTION_FAILED'"));
            assertEquals(2,dueReservationsCP11(db,TARGET).size());
            db.execSQL("DROP TRIGGER full_event");
            tx(db,()->recordTimeoutR35(db,a,TARGET,OVER));
            assertEquals(1,dueReservationsCP11(db,TARGET).size());
        }
    }
    @Test public void aSilentlyIgnoredEventDoesNotAcknowledgeFailure() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            prepare(db,1);
            db.execSQL("CREATE TRIGGER lost BEFORE INSERT ON "+EV+" WHEN NEW.status='EXECUTION_FAILED' "
                    +"BEGIN SELECT RAISE(IGNORE); END");
            var a=dueReservationsCP11(db,TARGET).get(0);
            assertEquals("CAPTURE_TIMEOUT_RECEIPT_MISSING",assertThrows(IllegalStateException.class,
                    ()->tx(db,()->recordTimeoutR35(db,a,TARGET,OVER))).getMessage());
            assertEquals("ACTIVE|"+TARGET+"|6|",state(db));
            assertEquals("EXECUTION_STARTED",text(db,"SELECT status FROM "+OP));
            assertEquals(1,dueReservationsCP11(db,TARGET).size());
        }
    }
    @Test public void staleOrUnmeasuredFailureCannotOverwriteFrozenOrChangedResearch() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            prepare(db,2);
            var rows=dueReservationsCP11(db,TARGET);
            var a=rows.get(0);
            var b=rows.get(1);
            assertThrows(IllegalArgumentException.class,()->recordTimeoutR35(db,a,TARGET,OVER));
            assertThrows(IllegalArgumentException.class,()->tx(db,()->recordTimeoutR35(db,a,TARGET,OVER-1)));
            assertThrows(IllegalArgumentException.class,()->tx(db,()->recordTimeoutR35(db,a,TargetIssueResolver.next(TARGET).targetIssue,OVER)));
            db.execSQL("UPDATE "+RESERVATION_CP11+" SET freeze_hash='new' WHERE reservation_id='r0'");
            assertThrows(IllegalStateException.class,()->tx(db,()->recordTimeoutR35(db,a,TARGET,OVER)));
            tx(db,()->ResearchCaptureLedgerR932.record(db,TARGET,b.key,"FROZEN","TEST",
                    V51ChecksumEngine.sha256("test"),9,true));
            assertThrows(IllegalStateException.class,()->tx(db,()->recordTimeoutR35(db,b,TARGET,OVER)));
            assertEquals("1",text(db,"SELECT count(*) FROM "+OP+" WHERE frozen=1 AND full1200=1 AND cost_ms=9"));
            assertEquals("0",text(db,"SELECT count(*) FROM "+EV+" WHERE status='EXECUTION_FAILED'"));
            assertEquals("ACTIVE|"+TARGET+"|6|",state(db));
        }
    }
    @Test public void aTimeoutStillOccupiesCapacityAndCannotHideAnOverflow() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            prepare(db,CAPTURE_ACTIVE_MAX_CP11+1);
            db.execSQL("UPDATE "+RESERVATION_CP11+" SET last_reason=? WHERE reservation_id='r0'",new Object[]{COST});
            assertEquals("CAPTURE_CAPACITY_CORRUPT",assertThrows(IllegalStateException.class,
                    ()->dueReservationsCP11(db,TARGET)).getMessage());
        }
    }
}
