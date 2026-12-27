package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public final class ChartVisitScope35Test {
    static Map<String,Object> visit(String id,Map<?,?> read){
        var event=new LinkedHashMap<String,Object>();event.put("view",id);
        event.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);event.put("versionCode",BuildConfig.VERSION_CODE);
        event.put("observedAt",System.currentTimeMillis());event.put("failure","");
        event.put("visibleMarks",1);event.put("drawnMarks",2);event.put("columnPage",0);
        event.put("displaySha256",read.get("displaySha256"));event.put("originalSha256R35",read.get("originalSha256R35"));
        return event;
    }
    static Map<String,Object> journal(Map<String,Object> event){
        var result=new LinkedHashMap<String,Object>();result.put("rows",Collections.singletonList(event));
        result.put("status","CHECKSUM_VERIFIED");return result;
    }
    static Map<?,?> read(SQLiteDatabase db,String id,Object journal){
        return (Map<?,?>)ChartReadbackR24.capture(db,null,true,null,journal).get(id);
    }
    @Test public void unchangedPixelsFromARevisedSourceNeverBorrowTheOldVisit(){
        try(var db=SQLiteDatabase.create(null)){
            LegacyRead35Test.original(db);
            String id="r83_number_line";
            var one=read(db,id,null);
            var event=visit(id,one);
            var seen=read(db,id,journal(event));
            assertEquals(true,seen.get("shown"));
            db.execSQL("UPDATE draws SET n3=4,n4=3 WHERE issue=?",new Object[]{ChartScopeR24AndroidTest.issue(1)});
            var two=read(db,id,journal(event));
            assertEquals(one.get("displaySha256"),two.get("displaySha256"));
            assertNotEquals(one.get("drawWindowSha256R35"),two.get("drawWindowSha256R35"));
            assertNull("a different source is not a confirmed visit",two.get("shown"));
            assertNull(two.get("lastMatchingVisit"));
            assertNotNull(one.get("originalSha256R35"));
            assertNotEquals(one.get("originalSha256R35"),two.get("originalSha256R35"));
            assertEquals(true,read(db,id,journal(visit(id,two))).get("shown"));
            event.remove("originalSha256R35");
            assertNull(read(db,id,journal(event)).get("shown"));
        }
    }
    @Test public void constantHitCurveStillNeedsTheSameFrozenTriples(){
        try(var db=SQLiteDatabase.create(null)){
            LegacyRead35Test.original(db);
            String id="r83_act_hit";
            var one=read(db,id,null);
            var event=visit(id,one);
            assertEquals(true,read(db,id,journal(event)).get("shown"));
            for(String table:List.of(ChartScopeR24AndroidTest.S,ExplorationLaneR83.TABLE))
                db.execSQL("UPDATE "+table+" SET n3=5 WHERE target_issue=?",new Object[]{ChartScopeR24AndroidTest.issue(2)});
            var two=read(db,id,journal(event));
            assertEquals(one.get("displaySha256"),two.get("displaySha256"));
            assertNull(two.get("shown"));
            assertNotEquals(one.get("originalSha256R35"),two.get("originalSha256R35"));
            assertEquals("EXPLORATION_ISSUE",two.get("windowUnitR35"));
            assertEquals(28L,two.get("windowRowsR35"));assertEquals(0L,two.get("rejectedIssuesR35"));
            assertEquals(ChartScopeR24AndroidTest.issue(1),two.get("firstSourceIssueR35"));
            assertEquals(ChartScopeR24AndroidTest.issue(28),two.get("lastSourceIssueR35"));
        }
    }
    @Test public void failedMatchingSourceCannotKeepAPreviousVisit(){
        try(var db=SQLiteDatabase.create(null)){
            LegacyRead35Test.original(db);String id="r83_number_line";
            var page=new ChartsRepositoryR27.Page(db);
            var panel=page.read(id,null);
            var row=new LinkedHashMap<String,Object>(page.observation);
            var evidence=journal(visit(id,read(db,id,null)));
            ChartReadbackR24.record(row,id,panel,true,evidence);
            assertEquals(true,row.get("shown"));
            ChartReadbackR24.record(row,id,panel,false,evidence);
            assertNull(row.get("shown"));assertNull(row.get("lastMatchingVisit"));
            assertNull(row.get("originalSha256R35"));assertNull(row.get("shownScope"));
            assertNull(row.get("produced"));assertEquals(false,row.get("verifiedSource"));
        }
    }
    @Test public void fractionalMarksAndTruncatedBuildCodesDoNotProveAVisit(){
        try(var db=SQLiteDatabase.create(null)){
            LegacyRead35Test.original(db);
            String id="r83_number_line";
            var one=read(db,id,null);
            for(String key:List.of("visibleMarks","drawnMarks","versionCode","observedAt")){
                var wrong=visit(id,one);
                wrong.put(key,((Number)wrong.get(key)).doubleValue()+.5);
                assertNull(key,read(db,id,journal(wrong)).get("shown"));
            }
            var excessive=visit(id,one);excessive.put("drawnMarks",4294967297L);
            assertNull(read(db,id,journal(excessive)).get("shown"));
            var wrapped=visit(id,one);wrapped.put("versionCode",4294967296L+BuildConfig.VERSION_CODE);
            assertNull(read(db,id,journal(wrapped)).get("shown"));
        }
    }
}
