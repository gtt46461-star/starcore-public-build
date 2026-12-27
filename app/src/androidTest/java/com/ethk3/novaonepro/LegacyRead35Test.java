package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ChartScopeR24AndroidTest.*;

public final class LegacyRead35Test {
    private static void original(SQLiteDatabase db){
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty)");
        db.execSQL("CREATE TABLE "+S+"(target_issue TEXT,position,n1,n2,n3,actual_number,hit_label,pre_draw_frozen,settled)");
        db.execSQL("CREATE TABLE "+ExplorationLaneR83.TABLE+"(target_issue TEXT,position,n1,n2,n3,action TEXT)");
        for(int i=1;i<=28;i++){
            Object[] args={issue(i)};
            db.execSQL("INSERT INTO draws VALUES(?,2,1,3,4,5,6,7,8,9,10,0)",args);
            db.execSQL("INSERT INTO "+S+" VALUES(?,1,1,2,3,2,1,1,1)",args);
            db.execSQL("INSERT INTO "+ExplorationLaneR83.TABLE+" VALUES(?,1,1,2,3,'EXPLORE')",args);
        }
    }
    @Test public void browsingNeverClaimsAutomaticPosition(){
        try(var db=SQLiteDatabase.create(null)){
            original(db);
            for(String id:ChartRegistryR31.R83_DRAW_INPUT){
                if(id.equals("r83_omission_heat"))continue;
                var a=new ChartsRepositoryR27.Page(db);
                var b=new ChartsRepositoryR27.Page(db,1);
                var auto=a.read(id,null);var manual=b.read(id,null);
                assertTrue(id,auto.window.contains("最近有效影子记录"));
                assertTrue(id+" "+manual.window,manual.window.contains("手选"));
                assertFalse(id,manual.window.contains("最近有效影子记录"));
                assertNotEquals(id,ChartVisitsR24.digest(auto),ChartVisitsR24.digest(manual));
                assertEquals(id,issue(28),a.observation.get("positionIssueR35"));
                assertEquals(id,1,a.observation.get("positionR35"));
                assertNull(id,b.observation.get("positionIssueR35"));
            }
        }
    }
    @Test public void rejectFractionalOrAmbiguousAutoSelectorsAndKeepOmissionIndependent(){
        try(var db=SQLiteDatabase.create(null)){
            original(db);
            db.execSQL("UPDATE "+S+" SET position=1.75");
            var page=new ChartsRepositoryR27.Page(db);
            assertEquals("WAITING_POSITION",page.read("r83_number_line",null).status);
            assertTrue(page.read("r83_omission_heat",null).canDraw());
            db.execSQL("UPDATE "+S+" SET position=1");
            db.execSQL("INSERT INTO "+S+" VALUES(?,4,1,2,3,4,0,1,1)",new Object[]{issue(28)});
            var bad=new ChartsRepositoryR27.Page(db);
            assertEquals("READ_ERROR",bad.read("r83_number_line",null).status);
            assertTrue(new ChartsRepositoryR27.Page(db,4).read("r83_number_line",null).canDraw());
        }
    }
    @Test public void sameOriginalsForCalendarAndMatchedCurve(){
        try(var db=SQLiteDatabase.create(null)){
            original(db);
            var valid=ChartsRepositoryR83.shadowSettlements(db,null,true,600);
            assertEquals(28,valid.hits.size());assertTrue(valid.coverage,valid.coverage.contains("28/28"));
            for(String table:List.of(S,ExplorationLaneR83.TABLE)){
                db.execSQL("UPDATE "+table+" SET n1=n2 WHERE target_issue=?",new Object[]{issue(1)});
                db.execSQL("UPDATE "+table+" SET n3=4294967299 WHERE target_issue=?",new Object[]{issue(2)});
                db.execSQL("UPDATE "+table+" SET position=1.5 WHERE target_issue=?",new Object[]{issue(3)});
            }
            db.execSQL("UPDATE "+S+" SET actual_number=2.5 WHERE target_issue=?",new Object[]{issue(4)});
            var paired=ChartsRepositoryR83.shadowSettlements(db,null,true,600);
            assertEquals(24,paired.hits.size());assertEquals(4,paired.rejectedPairs);
            assertTrue(paired.coverage,paired.coverage.contains("24/28"));
            assertEquals(issue(5),paired.issues.get(0));
            var graph=new ChartsRepositoryR27.Page(db).read("r83_act_hit",null);
            assertTrue(graph.window,graph.window.contains("24/28"));
            assertEquals("PARTIAL_SHADOW_PAIRING",graph.status);
            assertEquals(5,graph.points.size());
            assertEquals(paired.issues,ChartsRepositoryR83.shadowSettlements(db,null,false,600).issues);
        }
    }
    @Test public void badDrawDoesNotMasqueradeAsAnEmptyOrVerifiedSource(){
        try(var db=SQLiteDatabase.create(null)){
            original(db);
            var page=new ChartsRepositoryR27.Page(db);
            page.read("r83_number_line",null);
            String first=(String)page.observation.get("drawWindowSha256R35");
            assertNotNull(first);
            assertEquals(64,first.length());
            assertEquals(28,page.observation.get("drawWindowRowsR35"));
            db.execSQL("UPDATE draws SET n3=4,n4=3 WHERE issue=?",new Object[]{issue(1)});
            var newer=new ChartsRepositoryR27.Page(db);
            newer.read("r83_number_line",null);
            assertNotEquals(first,newer.observation.get("drawWindowSha256R35"));
            db.execSQL("UPDATE draws SET n1=1 WHERE issue=?",new Object[]{issue(1)});
            var results=ChartReadbackR24.capture(db,new CancellationSignal(),true,null,null);
            for(String id:ChartRegistryR31.R83_DRAW_INPUT){
                Map<?,?> row=(Map<?,?>)results.get(id);
                assertEquals(id,"READ_ERROR",row.get("status"));assertNull(id,row.get("produced"));
                assertNotEquals(id,Boolean.TRUE,row.get("verifiedSource"));assertNull(row.get("drawWindowSha256R35"));
            }
            assertTrue(new ChartsRepositoryR27.Page(db).read("r83_all_hit",null).canDraw());
        }
    }
}
