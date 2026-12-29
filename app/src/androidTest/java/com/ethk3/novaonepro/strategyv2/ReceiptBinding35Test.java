package com.ethk3.novaonepro.strategyv2;
import android.database.sqlite.SQLiteDatabase;
import java.util.Map;
import java.util.LinkedHashMap;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ReceiptBinding35Test {
    private static void fixture(SQLiteDatabase db){
        for(String s:StrategySchemaSU2.DDL)if(s.startsWith("CREATE TABLE IF NOT EXISTS su2_diag_"))db.execSQL(s);
        for(String s:DiagnosisSchemaR335.DDL)db.execSQL(s);
        DiagnosisStoreSU2.saveSnapshot(db,2500,DiagnosticLedger35Test.BODY,20);
        DiagnosisStoreSU2.saveLedger(db,DiagnosticLedger35Test.ledger(),2500,20);
    }
    private static void invalid(SQLiteDatabase db){
        Map<String,Object> value=DiagnosisRefitReportR335.capture(db);
        assertEquals(Boolean.FALSE,value.get("qualificationGranted"));
        assertEquals("UNKNOWN_REFERENCE_READ_FAILED",value.get("currentLedgerReference"));
        assertFalse(value.containsKey("currentLedgerCase"));
        assertFalse(value.containsKey("currentLedgerReceiptHash"));
    }
    @Test public void invalidCheckpointMustNotBeReportedAsAValidLedgerWithNoS5(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);
            assertEquals("NO_S5_CASE",DiagnosisShadowReceiptR335.readback(db).get("state"));
            db.execSQL("UPDATE su2_diag_state SET diagnosed_sequence='2500-other'");
            try{
                Map<String,Object> r=DiagnosisShadowReceiptR335.readback(db);
                fail("Invalid source was labelled "+r.get("state"));
            }catch(IllegalStateException bad){
                assertEquals("SU2_LEDGER_SEQUENCE",bad.getMessage());
            }
        }
    }
    @Test public void refitReferenceCannotComeFromAnotherCheckpoint(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);
            assertEquals("UNKNOWN_OR_NOT_YET_RECEIVED",DiagnosisRefitReportR335.capture(db).get("currentLedgerReference"));
            db.execSQL("UPDATE su2_diag_state SET diagnosed_sequence=2500.75");
            invalid(db);
            db.execSQL("UPDATE su2_diag_state SET diagnosed_sequence=2499");
            invalid(db);
            db.execSQL("UPDATE su2_diag_state SET diagnosed_sequence=2500, ledger_text=CAST(ledger_text AS BLOB)");
            invalid(db);
        }
    }
    @Test public void emptyStoreIsDistinctFromOrphanedOriginals() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            for(String s:StrategySchemaSU2.DDL)if(s.startsWith("CREATE TABLE IF NOT EXISTS su2_diag_"))db.execSQL(s);
            for(String s:DiagnosisSchemaR335.DDL)db.execSQL(s);
            assertEquals("NO_PERSISTED_LEDGER",DiagnosisShadowReceiptR335.readback(db).get("state"));
            assertEquals("UNKNOWN_OR_NOT_YET_RECEIVED",DiagnosisRefitReportR335.capture(db).get("currentLedgerReference"));
            DiagnosisStoreSU2.saveLedger(db,DiagnosticLedger35Test.ledger(),2500,20);
            invalid(db);
            try{DiagnosisStoreSU2.loadLedger(db);fail("Orphan ledger accepted");}
            catch(IllegalStateException expected){assertEquals("SU2_SNAPSHOT_LEDGER_MISMATCH",expected.getMessage());}
            db.execSQL("DELETE FROM su2_diag_state");
            DiagnosisStoreSU2.saveSnapshot(db,2500,DiagnosticLedger35Test.BODY,20);
            invalid(db);
            try{DiagnosisStoreSU2.loadLedger(db);fail("Orphan snapshot accepted");}
            catch(IllegalStateException expected){assertEquals("SU2_SNAPSHOT_LEDGER_MISMATCH",expected.getMessage());}
        }
    }
    @Test public void invalidSourceCannotAttachAnUnownedRefitReceipt() throws Exception {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);
            Map<String,Object> source=new LinkedHashMap<>(),receipt=new LinkedHashMap<>(),state=new LinkedHashMap<>();
            String key=HashingSU1.text("missing-synthetic-original");
            source.put("refitOriginalHash",HashingSU1.text("absent-original"));
            source.put("checkpointHash",HashingSU1.text("absent-checkpoint"));
            receipt.put("refitOriginalKey",key);
            receipt.put("source",source);
            state.put("receipt",receipt);
            state.put("receiptHash",HashingSU1.text(JsonR27.write(receipt)));
            UpgradeDiagnosisSU2.Entry entry=new UpgradeDiagnosisSU2.Entry();
            entry.code="S5";entry.scope="";entry.first=entry.last=2500;
            entry.seen=1;entry.sev="S";entry.status="NEW";entry.s5StateR335=JsonR27.write(state);
            UpgradeDiagnosisSU2.Ledger ledger=DiagnosticLedger35Test.ledger();
            ledger.entries.put(entry.key(),entry);
            DiagnosisStoreSU2.saveLedger(db,ledger,2500,20);
            Map<String,Object> projection=DiagnosisRefitReportR335.capture(db);
            assertEquals("ORIGINAL_MISSING",projection.get("currentLedgerReference"));
            assertEquals(key,projection.get("currentLedgerCase"));
            assertEquals(Boolean.FALSE,projection.get("qualificationGranted"));
            String orphan="SU2LEDGER\t1\nX5\tS5\t\t"+entry.s5StateR335+"\n";
            String extra="X5\tS5\t\t"+entry.s5StateR335+"\n";
            for(String bad:new String[]{orphan,ledger.text()+extra,ledger.text().replace(extra,"X5\tS5\t\t\n")}){
                db.execSQL("UPDATE su2_diag_state SET ledger_text=?",new Object[]{bad});
                invalid(db);
                DiagnosticLedger35Test.invalid(db,"LEDGER_BODY");
            }
            state.put("receiptHash",HashingSU1.text("different-receipt"));
            entry.s5StateR335=JsonR27.write(state);
            DiagnosisStoreSU2.saveLedger(db,ledger,2500,21);
            invalid(db);
        }
    }
    @Test public void boundedMetadataNeverReadsOversizeTextOrTempShadowTables() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);
            db.execSQL("CREATE TEMP TABLE su2_diag_state AS SELECT * FROM main.su2_diag_state");
            db.execSQL("CREATE TEMP TABLE su2_diag_snapshot AS SELECT * FROM main.su2_diag_snapshot");
            db.execSQL("UPDATE temp.su2_diag_state SET diagnosed_sequence=2500.75");
            db.execSQL("UPDATE temp.su2_diag_snapshot SET snapshot='other'");
            assertEquals("NO_S5_CASE",DiagnosisShadowReceiptR335.readback(db).get("state"));
            assertEquals(2500L,DiagnosisStoreSU2.diagnosedSequence(db));
            assertEquals(1,DiagnosisStoreSU2.loadLedger(db).snaps.size());
            char[] large=new char[90000];
            java.util.Arrays.fill(large,'核');
            db.execSQL("UPDATE main.su2_diag_state SET ledger_text=?",new Object[]{"SU2LEDGER\t1\nP5\t"+new String(large)});
            invalid(db);
            assertEquals("R335_REFIT_REPORT_LEDGER_DISPLAY_BOUND",DiagnosisRefitReportR335.capture(db).get("referenceError"));
        }
    }
}
