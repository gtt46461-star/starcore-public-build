package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public final class DiagnosticLedger35Test {
    static final String BODY="SU2DIAG\t1\ndataset\tfixture\nseq\t2500\ncontmat\t4\t0\t0\ngen\tc1\tF15\t0.30\t300\t0.35\t300\t1\nop\tMUTATE\t0.25\n";
    private static void schema(SQLiteDatabase db){
        for(String s:StrategySchemaSU2.DDL)if(s.startsWith("CREATE TABLE IF NOT EXISTS su2_diag_"))db.execSQL(s);
    }
    static UpgradeDiagnosisSU2.Ledger ledger(){
        var doc=UpgradeDiagnosisSU2.parse(BODY);
        var l=new UpgradeDiagnosisSU2.Ledger();
        l.update(UpgradeDiagnosisSU2.diagnose(doc).findings,doc.seq);
        return l;
    }
    static void invalid(SQLiteDatabase db,String code)throws Exception{
        var raw=DiagnosisStoreSU2.report(db);
        JSONObject r=new JSONObject(raw[1]);
        System.out.println("SYNTHETIC_DIAGNOSIS expected="+code+" actual="+r.optString("failureStage")+" status="+r.optString("status"));
        assertEquals(code,"UNKNOWN",r.optString("status"));
        assertEquals(code,r.optString("failureStage"));
        assertTrue(r.isNull("records"));
        assertTrue(raw[0].contains(code));
    }
    @Test public void doNotConvertMissingSnapshotIntoEmptyHistory()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            DiagnosisStoreSU2.saveLedger(db,ledger(),2500,20);
            invalid(db,"LEDGER_WITHOUT_SNAPSHOT");
        }
    }
    @Test public void snapshotCannotAcquireAnEmptyLedger()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            DiagnosisStoreSU2.saveSnapshot(db,2500,BODY,20);
            invalid(db,"LEDGER_SEQUENCE");
        }
    }
    @Test public void refuseAnotherSequenceOrAlteredBody()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            DiagnosisStoreSU2.saveLedger(db,ledger(),2499,20);
            DiagnosisStoreSU2.saveSnapshot(db,2500,BODY,20);
            invalid(db,"LEDGER_SEQUENCE");
            DiagnosisStoreSU2.saveLedger(db,ledger(),2500,20);
            for(String body:new String[]{BODY.replace("2500","2501"),BODY+"seq\t2500\n",BODY.replace("seq\t2500\n","")}){
                DiagnosisStoreSU2.saveSnapshot(db,2500,body,20);
                invalid(db,"SNAPSHOT_SEQUENCE");
            }
        }
    }
    @Test public void malformedLedgerCannotBeSilentlyReduced()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            DiagnosisStoreSU2.saveSnapshot(db,2500,BODY,20);
            for(String body:new String[]{"","SU2LEDGER\t0","SU2LEDGER\t1\nUNKNOWN\tb","SU2LEDGER\t1\nE\tX"}){
                db.execSQL("INSERT OR REPLACE INTO su2_diag_state VALUES(1,?,2500,20)",new Object[]{body});
                invalid(db,"LEDGER_BODY");
            }
        }
    }
    @Test public void validOriginalSurvivesTwoReopens()throws Exception{
        File f=File.createTempFile("r35-ledger",".db",InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir());
        var bound=ledger();
        assertFalse(bound.entries.isEmpty());
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            schema(db);
            db.beginTransaction();
            try{
                DiagnosisStoreSU2.saveLedger(db,bound,2500,20);
                DiagnosisStoreSU2.saveSnapshot(db,2500,BODY,20);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
        String[] first=null;
        for(int i=0;i<2;i++){
            try(var db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                var raw=DiagnosisStoreSU2.report(db);
                var doc=new JSONObject(raw[1]);
                assertFalse(raw[1].substring(0,Math.min(150,raw[1].length())),doc.has("failureStage"));
                assertEquals(2500,DiagnosisStoreSU2.diagnosedSequence(db));
                var observed=DiagnosisStoreSU2.loadLedger(db);
                assertEquals(bound.text()+"N\t2500\t"+BODY.getBytes(java.nio.charset.StandardCharsets.UTF_8).length+"\n",observed.text());
                assertEquals(1,observed.snaps.size());
                assertEquals(BODY,observed.snaps.get(0)[1]);
                var sections=doc.getJSONArray("r30Sections");
                int located=0;
                for(int j=0;j<sections.length();j++){
                    JSONObject section=sections.getJSONObject(j);
                    if("LEDGER".equals(section.getString("section"))){
                        assertEquals(bound.entries.size(),section.getInt("records"));
                        assertEquals("RECORDED_UNVALIDATED",section.getString("status"));
                        located++;
                    }
                }
                assertEquals(1,located);
                if(first==null)first=raw;else assertArrayEquals(first,raw);
                System.out.println("SYNTHETIC_DIAGNOSIS valid sequence=2500 ledger="+bound.entries.size()+" read="+i);
            }
        }
    }
}
