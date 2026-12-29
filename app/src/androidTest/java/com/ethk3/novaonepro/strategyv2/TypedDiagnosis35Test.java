package com.ethk3.novaonepro.strategyv2;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.FileInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public final class TypedDiagnosis35Test {
    private static byte[] bytes(File file) throws IOException {
        byte[] data=new byte[(int)file.length()];
        try(DataInputStream in=new DataInputStream(new FileInputStream(file))){
            in.readFully(data);
            assertEquals(-1,in.read());
        }
        return data;
    }
    private static void original(SQLiteDatabase db) {
        for(String sql:StrategySchemaSU2.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS su2_diag_"))db.execSQL(sql);
        assertEquals(-1,DiagnosisStoreSU2.diagnosedSequence(db));
        assertTrue(DiagnosisStoreSU2.loadLedger(db).entries.isEmpty());
        DiagnosisStoreSU2.saveSnapshot(db,2500,DiagnosticLedger35Test.BODY,20);
        DiagnosisStoreSU2.saveLedger(db,DiagnosticLedger35Test.ledger(),2500,20);
    }
    private static void rejectMaintenance(SQLiteDatabase db,String message) {
        try{
            DiagnosisStoreSU2.loadLedger(db);
            fail("Rejected state would have been replaced");
        }catch(IllegalStateException wrong){
            assertEquals(message,wrong.getMessage());
        }
    }
    private static void withSequence(Object seq, int type, boolean valid) throws Exception {
        File original=File.createTempFile("r35-typed-ledger",".db",
                InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir());
        try {
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(original,null)) {
                db.beginTransaction();
                try{
                    original(db);
                    db.execSQL("UPDATE su2_diag_state SET diagnosed_sequence=? WHERE singleton=1",new Object[]{seq});
                    db.setTransactionSuccessful();
                } finally { db.endTransaction(); }
            }
            byte[] previous=bytes(original);
            for(int pass=0;pass<2;pass++) {
                try(SQLiteDatabase db=SQLiteDatabase.openDatabase(original.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)) {
                    try(Cursor c=db.rawQuery("SELECT diagnosed_sequence,ledger_text FROM main.su2_diag_state WHERE singleton=1",null)) {
                        assertTrue(c.moveToFirst());
                        assertEquals(type,c.getType(0));
                        assertEquals(DiagnosticLedger35Test.ledger().text(),c.getString(1));
                        assertFalse(c.moveToNext());
                    }
                    String[] report=DiagnosisStoreSU2.report(db);
                    JSONObject response=new JSONObject(report[1]);
                    System.out.println("TYPED_LEDGER type="+type+" value="+seq+" read="+pass+" state="+response.optString("status")+" stage="+response.optString("failureStage")+" sections="+response.has("r30Sections"));
                    if(valid) {
                        assertEquals(2500L,DiagnosisStoreSU2.diagnosedSequence(db));
                        assertEquals(1,DiagnosisStoreSU2.loadLedger(db).entries.size());
                        assertFalse(response.has("failureStage"));
                        assertEquals(9,response.getJSONArray("r30Sections").length());
                        assertEquals(1,response.getInt("ledger_entries"));
                    } else {
                        assertEquals("UNKNOWN",response.optString("status"));
                        assertEquals("LEDGER_SEQUENCE",response.optString("failureStage"));
                        assertFalse(response.has("r30Sections"));
                        assertTrue(response.isNull("records"));
                        assertTrue(report[0].contains("LEDGER_SEQUENCE"));
                        rejectMaintenance(db,"SU2_LEDGER_SEQUENCE");
                        try{
                            DiagnosisStoreSU2.diagnosedSequence(db);
                            fail("Sequence checkpoint was coerced");
                        }catch(IllegalStateException wrong){
                            assertEquals("SU2_LEDGER_SEQUENCE",wrong.getMessage());
                        }
                    }
                }
                assertArrayEquals(previous,bytes(original));
            }
        } finally {SQLiteDatabase.deleteDatabase(original);}
    }
    @Test public void integerSequenceRemainsReadable() throws Exception {
        withSequence(2500L,Cursor.FIELD_TYPE_INTEGER,true);
        withSequence("2500",Cursor.FIELD_TYPE_INTEGER,true);
    }
    @Test public void fractionalSequenceCannotBorrowTheNearestSnapshot() throws Exception {
        withSequence(2500.75d,Cursor.FIELD_TYPE_FLOAT,false);
    }
    @Test public void prefixOfTextCannotBindLedgerToSnapshot() throws Exception {
        withSequence("2500-other",Cursor.FIELD_TYPE_STRING,false);
    }
    @Test public void blobSequenceCannotBorrowAnotherSnapshot() throws Exception {
        withSequence("2500".getBytes(StandardCharsets.UTF_8),Cursor.FIELD_TYPE_BLOB,false);
    }
    @Test public void blobBodiesAndWrongCurrentOrPriorIdentifiersStayUnavailable() throws Exception {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            original(db);
            db.execSQL("UPDATE su2_diag_state SET ledger_text=CAST(ledger_text AS BLOB)");
            DiagnosticLedger35Test.invalid(db,"LEDGER_BODY");
            rejectMaintenance(db,"SU2_LEDGER_TEXT_TYPE");
            DiagnosisStoreSU2.saveLedger(db,DiagnosticLedger35Test.ledger(),2499,20);
            DiagnosticLedger35Test.invalid(db,"LEDGER_SEQUENCE");
            rejectMaintenance(db,"SU2_SNAPSHOT_LEDGER_MISMATCH");
            DiagnosisStoreSU2.saveLedger(db,DiagnosticLedger35Test.ledger(),2500,20);
            db.execSQL("UPDATE su2_diag_snapshot SET snapshot=CAST(snapshot AS BLOB)");
            DiagnosticLedger35Test.invalid(db,"READ_SNAPSHOT");
            rejectMaintenance(db,"SU2_SNAPSHOT_STORAGE_TYPE");
            DiagnosisStoreSU2.saveSnapshot(db,2500,DiagnosticLedger35Test.BODY,20);
            DiagnosisStoreSU2.saveSnapshot(db,2000,DiagnosticLedger35Test.BODY,20);
            DiagnosticLedger35Test.invalid(db,"LEDGER_BODY");
            rejectMaintenance(db,"SU2_SNAPSHOT_SEQUENCE");
            DiagnosisStoreSU2.saveSnapshot(db,2000,DiagnosticLedger35Test.BODY.replace("2500","2000"),20);
            assertEquals(2,DiagnosisStoreSU2.loadLedger(db).snaps.size());
            assertFalse(new JSONObject(DiagnosisStoreSU2.report(db)[1]).has("failureStage"));
        }
    }
    @Test public void settlementRollsBackWithoutRewritingInvalidOriginal() throws Exception {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            original(db);
            String text=DiagnosticLedger35Test.ledger().text();
            db.execSQL("INSERT INTO su2_diag_shadow VALUES('S4|','child','base',2450,'ACTIVE')");
            db.execSQL("UPDATE su2_diag_state SET diagnosed_sequence='2500-other'");
            db.beginTransaction();
            try{
                db.execSQL("UPDATE su2_diag_state SET updated_at=999");
                DiagnosisStoreSU2.settleShadows(db);
                fail("Settlement accepted an invalid ledger checkpoint");
            }catch(IllegalStateException expected){
                assertEquals("SU2_LEDGER_SEQUENCE",expected.getMessage());
            }finally{db.endTransaction();}
            try(Cursor c=db.rawQuery("SELECT diagnosed_sequence,ledger_text,updated_at FROM su2_diag_state",null)){
                assertTrue(c.moveToFirst());
                assertEquals("2500-other",c.getString(0));
                assertEquals(text,c.getString(1));
                assertEquals(20,c.getLong(2));
                assertFalse(c.moveToNext());
            }
            DiagnosticLedger35Test.invalid(db,"LEDGER_SEQUENCE");
        }
    }
}
