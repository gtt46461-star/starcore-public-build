package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Query the original detached snapshot cells and pass their actual values to the M31 owner. */
public final class WriterWindowScope35Test {
    private static SQLiteDatabase create(){
        SQLiteDatabase db=SQLiteDatabase.create(null);
        db.execSQL("CREATE TABLE r30_writer_hold(critical INTEGER,count INTEGER,over_hard INTEGER)");
        return db;
    }
    private static Map<String,Object> read(SQLiteDatabase db) {
        var table=new ReportSnapshotR30.Table("r30_writer_hold");
        try(var col=db.rawQuery("PRAGMA table_info(r30_writer_hold)",null)){
            while(col.moveToNext())table.columns.put(col.getString(1),col.getString(2));
        }
        var query=new ReportSnapshotR30.Query(Map.of(table.name,table),new ArrayList<>());
        ReportSnapshotR30.metrics(query,System.currentTimeMillis(),db);
        Map<String,Object> facts=new HashMap<>();
        for(var cell:query.cells)if(cell.key.equals("writerHardViolations")||cell.key.equals("writerWindows")){
            try(var c=db.rawQuery("SELECT "+cell.sql,null)){
                assertTrue(c.moveToFirst());
                facts.put(cell.key,c.isNull(0)?null:c.getLong(0));
            }
        }
        assertEquals(2,facts.size());
        return facts;
    }
    private static void check(Map<String,Object> facts,String expected,Long value){
        var watermark=Map.<String,Object>of("factsReadAt",52L);
        var diagnosis=DiagnosisRulesR30.evaluate(facts,Collections.emptyMap(),watermark,Collections.emptyList());
        var found=((List<?>)diagnosis.get("findings")).stream().map(x->(Map<?,?>)x)
                .filter(x->"WRITER_HARD".equals(x.get("id"))).findFirst().orElseThrow();
        var evidence=(Map<?,?>)found.get("evidence");
        System.out.println("SYNTHETIC_WRITER_WINDOW "+facts+" -> "+found.get("status"));
        assertEquals("M07",found.get("metric"));assertEquals(expected,found.get("status"));
        assertEquals(value,evidence.get("value"));
        assertSame(watermark,evidence.get("snapshotWatermark"));
        assertEquals(value==null?"NONE":"DIRECT_SNAPSHOT_COUNT_NOT_CAUSAL_OR_QUALITY_PROOF",found.get("strength"));
        assertEquals(16,diagnosis.get("expectedRules"));
    }
    @Test public void zeroAndCriticalOnlyCannotClearBackgroundWriters(){
        try(var db=create()){
            check(read(db),"UNKNOWN",null);
            db.execSQL("INSERT INTO r30_writer_hold VALUES(1,14,0)");
            check(read(db),"UNKNOWN",null);
            db.execSQL("INSERT INTO r30_writer_hold VALUES(0,7,0)");
            check(read(db),"CLEAR_IN_CAPTURED_SCOPE",0L);
            db.execSQL("INSERT INTO r30_writer_hold VALUES(0,4,2),(0,3,1)");
            check(read(db),"DETECTED",3L);
        }
    }
    @Test public void malformedWindowsAndOldLayoutsCannotClear(){
        for(String bad:List.of("0,0,0","0,-1,0","0,1,NULL","0,2,0.1","0,2,'broken'","0,2,-2","NULL,2,0","0,2,3")){
            try(var db=create()){
                db.execSQL("INSERT INTO r30_writer_hold VALUES("+bad+")");
                check(read(db),"UNKNOWN",null);
            }
        }
        try(var db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r30_writer_hold(over_hard INTEGER)");
            db.execSQL("INSERT INTO r30_writer_hold VALUES(0)");
            check(read(db),"UNKNOWN",null);
        }
    }
    @Test public void preUpgradeEmptyFactDoesNotOverruleTheDenominator(){
        check(Map.of("writerWindows",0L,"writerHardViolations",0L),"UNKNOWN",null);
        check(Map.of("writerHardViolations",0L),"UNKNOWN",null);
        check(Map.of("writerWindows",Double.NaN,"writerHardViolations",0L),"UNKNOWN",null);
        check(Map.of("writerHardViolations",2L),"DETECTED",2L);
    }
}
