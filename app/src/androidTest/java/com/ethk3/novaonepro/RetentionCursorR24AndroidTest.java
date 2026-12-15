package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;

public class RetentionCursorR24AndroidTest {
    static String issue(int i){return "20261101"+(1000+i);}
    static int release(SQLiteDatabase db,boolean keep,int limit){
        db.beginTransaction();
        try{
            int count=DrawDependencyInputCP12.releaseConsumedWithinWrite(db,limit);
            if(keep)db.setTransactionSuccessful();
            return count;
        }finally{db.endTransaction();}
    }
    static int remaining(SQLiteDatabase db){
        try(var c=db.rawQuery("SELECT count(*) FROM "+DrawDependencyInputCP12.TABLE,null)){
            c.moveToFirst();return c.getInt(0);
        }
    }
    static void seed(SQLiteDatabase db,int n){
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
        RollingFixtureR24.source(db);
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R36_SETTLEMENT_TASK+"(target_issue TEXT PRIMARY KEY,draw_issue,draw_hash,status,settlement_hash,completed_at)");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R811_DRAW_CANONICAL+"(target_issue TEXT PRIMARY KEY)");
        db.execSQL("CREATE TABLE "+ResearchTaskQueueR967.TABLE+"(kind,status,task_id)");
        db.beginTransaction();
        try{
            for(int i=1;i<=n;i++){
                Models.Draw d=new Models.Draw();d.openTime=70000L*i;d.issue=issue(i);
                for(int j=0;j<10;j++)d.numbers[j]=j+1;
                RollingFixtureR24.save(db,d);
                db.execSQL("INSERT INTO trades VALUES(?,0)",new Object[]{d.issue});
                RollingFixtureR24.evict(db,d.issue);
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static void done(SQLiteDatabase db,int i){
        db.execSQL("UPDATE trades SET settled=1 WHERE target_issue=?",new Object[]{issue(i)});
    }
    @Test public void pinnedPrefixLimitsChecksAsWellAsDeletes(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            seed(db,25);done(db,9);done(db,24);
            assertEquals(0,release(db,false,8));
            assertEquals(0,release(db,true,8));
            assertEquals(25,remaining(db));
            assertEquals(1,release(db,false,8));
            assertEquals(25,remaining(db));
            assertEquals(1,release(db,true,8));
            done(db,1);
            assertEquals(1,release(db,true,8));
            assertEquals(1,release(db,true,8)); // end -> beginning
            assertEquals(22,remaining(db));
            for(int i=0;i<6;i++)assertEquals(0,release(db,true,8));
            assertEquals(22,remaining(db));
        }
    }
    @Test public void cursorGivesNoReleasePermissionAndCannotStrandLateWork(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            seed(db,45);done(db,45);
            assertEquals(0,release(db,true,999));
            db.execSQL("INSERT OR REPLACE INTO app_state VALUES('r24_dependency_sweep','wrong',123)");
            assertEquals(0,release(db,true,4));
            for(int i=1;i<=44;i++)done(db,i);
            for(int i=0;i<49;i++)assertTrue(release(db,true,1)<=1);
            assertEquals(0,remaining(db));
            assertEquals(0,release(db,true,1));
        }
    }
    @Test public void queueTrimPreservesOldDebtAndRetainedLiveRows(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
            db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY)");
            db.execSQL("INSERT INTO draws VALUES(?)",new Object[]{issue(2)});
            com.ethk3.novaonepro.r952.PostQueueR24.install(db);
            for(int i=1;i<=48;i++){
                db.execSQL("INSERT INTO r24_post_retry(source,target,candidate,terminal,state,input_hash,updated_at)"+
                        " VALUES('BRIDGE',?,'c','t',?,'hash',1)",new Object[]{issue(i),i==1?"RETRY":
                        i==4?"RUNNING":i==6?"REGISTERED":i%2==0?"DONE":"REJECTED"});
            }
            for(int attempt=0;attempt<2;attempt++){
                db.beginTransaction();
                try{
                    assertEquals(32,com.ethk3.novaonepro.r952.PostQueueR24.trim(db,issue(47)));
                    assertEquals(10,com.ethk3.novaonepro.r952.PostQueueR24.trim(db,issue(47)));
                    assertEquals(0,com.ethk3.novaonepro.r952.PostQueueR24.trim(db,issue(47)));
                    try(var c=db.rawQuery("SELECT target FROM r24_post_retry ORDER BY target",null)){
                        for(int n:new int[]{1,2,4,6,47,48}){
                            assertTrue(c.moveToNext());assertEquals(issue(n),c.getString(0));
                        }
                        assertFalse(c.moveToNext());
                    }
                    if(attempt==1)db.setTransactionSuccessful();
                }finally{db.endTransaction();}
            }
        }
    }
}
