package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.AnalysisRequestStoreR36.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class RequestSourceR24AndroidTest {
    static final String Q=DbHelper.TABLE_R36_ANALYSIS_REQUEST;
    static String issue(int i){return "2026121200"+(i<10?"0":"")+i;}
    static SQLiteDatabase prepare(){
        SQLiteDatabase db=SQLiteDatabase.create(null);
        db.execSQL("CREATE TABLE draws(_id,issue TEXT PRIMARY KEY,open_time,fetch_time,source_line,"
                +"n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty INTEGER,dirty_reason,first_seen_at,"
                +"draw_hash_version,draw_hash_v2,raw_json)");
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
        DrawDependencyInputCP12.schemaWithinMigration(db);
        db.execSQL("CREATE TABLE "+Q+"(target_issue TEXT PRIMARY KEY,status TEXT,deadline_at INTEGER,"
                +"lease_until INTEGER,lease_owner TEXT,request_at INTEGER,finished_at INTEGER,next_attempt_at INTEGER,"
                +"last_stage TEXT,error_code TEXT,repair_version TEXT,last_transition_at INTEGER)");
        db.execSQL("CREATE INDEX idx_r36_analysis_status ON "+Q+"(status,lease_until,request_at)");
        return db;
    }
    static void seed(SQLiteDatabase db,int i,String state,long until,long deadline,int dirty,boolean archived) {
        String key=issue(i);
        db.execSQL("INSERT INTO "+Q+"(target_issue,status,deadline_at,lease_until,lease_owner)"
                +" VALUES(?,?,?,?,'original')",new Object[]{key,state,deadline,until});
        if(archived)db.execSQL("INSERT INTO "+DrawDependencyInputCP12.TABLE
                +" VALUES(1,?,1,1,'row',1,2,3,4,5,6,7,8,9,10,0,'',1,1,'d','i',1)",new Object[]{key});
        if(dirty>=0)db.execSQL("INSERT INTO draws(issue,dirty) VALUES(?,?)",new Object[]{key,dirty});
    }
    static void check(SQLiteDatabase db,int i,String state,boolean transitioned){
        try(Cursor c=db.rawQuery("SELECT status,lease_owner,lease_until,error_code,finished_at FROM "+Q+
                " WHERE target_issue=?",new String[]{issue(i)})){
            assertTrue(c.moveToFirst());assertEquals("request "+i,state,c.getString(0));
            assertEquals(transitioned?"":"original",c.getString(1));
            if(transitioned){
                assertEquals(0,c.getLong(2));
                assertEquals("SUPERSEDED_BY:"+issue(10)+"|generation=7|request=next",c.getString(3));
                assertEquals(1000,c.getLong(4));
            }else assertTrue(c.isNull(3));
        }
    }
    @Test public void olderIndexedRequestsRespectAuthorityAndLeaseBoundaries(){
        try(SQLiteDatabase db=prepare()){
            seed(db,1,REQUESTED,0,1001,0,false);
            seed(db,2,RETRY_WAIT,0,1001,-1,true);
            seed(db,3,REQUESTED,0,1001,1,true);
            seed(db,4,REQUESTED,0,1001,-1,false);
            seed(db,5,RUNNING,999,1001,0,true);
            seed(db,6,RUNNING,1000,999,0,false);
            seed(db,7,CANONICAL_COMMITTED,0,999,0,false);
            seed(db,8,REQUESTED,0,1000,-1,false);
            seed(db,9,FAILED_TERMINAL,0,900,0,false);
            seed(db,10,REQUESTED,0,999,0,false);
            seed(db,11,REQUESTED,0,999,0,false);
            db.beginTransaction();
            try{
                expireSupersededPendingWithinTransaction(db,issue(10),7,"next",1000);
                for(int i:new int[]{1,2,5,8})check(db,i,EXPIRED,true);
                for(int i:new int[]{3,4,10,11})check(db,i,REQUESTED,false);
                check(db,6,RUNNING,false);check(db,7,CANONICAL_COMMITTED,false);check(db,9,FAILED_TERMINAL,false);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
    }
    @Test public void rollbackLeavesOriginalPendingRequest(){
        try(SQLiteDatabase db=prepare()){
            seed(db,2,REQUESTED,0,1001,-1,true);
            db.beginTransaction();
            try{expireSupersededPendingWithinTransaction(db,issue(10),7,"next",1000);check(db,2,EXPIRED,true);}
            finally{db.endTransaction();}
            check(db,2,REQUESTED,false);
        }
    }
}
