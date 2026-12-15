package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.PostQueueR24;

/** Minimal original draw and reference owners for disposable native databases. */
public final class RollingFixtureR24 {
    private RollingFixtureR24(){}
    public static void source(SQLiteDatabase db){
        db.execSQL("CREATE TABLE draws(_id INTEGER PRIMARY KEY,issue TEXT UNIQUE,open_time INTEGER,"
                +"fetch_time INTEGER,source_line TEXT,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty INTEGER,"
                +"dirty_reason TEXT,first_seen_at INTEGER,draw_hash_version INTEGER,draw_hash_v2 TEXT,raw_json TEXT)");
        DrawDependencyInputCP12.schemaWithinMigration(db);PostQueueR24.install(db);
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+"(target_issue,pre_draw_frozen,settled)");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_TRADES+"(target_issue,settled)");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB+"(target_issue,status)");
        db.execSQL("CREATE TABLE v57_research_input_pin_r967(task_id,source_table,source_issue)");
    }
    public static void save(SQLiteDatabase db,Models.Draw d){
        Object[] args=new Object[15];args[0]=d.issue;args[1]=d.openTime;args[2]=d.openTime+10;
        for(int i=0;i<10;i++)args[i+3]=d.numbers[i];
        args[13]=d.openTime+10;args[14]=DrawHashR36.sha256V2(d);
        db.execSQL("INSERT INTO draws(_id,issue,open_time,fetch_time,source_line,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty,dirty_reason,first_seen_at,draw_hash_version,draw_hash_v2,raw_json) VALUES(NULL,?,?,?,'LOCAL',?,?,?,?,?,?,?,?,?,?,0,'',?,2,?,'')",args);
    }
    public static void evict(SQLiteDatabase db,String issue){
        long id;
        try(Cursor c=db.rawQuery("SELECT _id FROM draws WHERE issue=?",new String[]{issue})){
            if(!c.moveToFirst())throw new AssertionError(issue);id=c.getLong(0);
        }
        String hash=DrawDependencyInputCP12.preserveIfReferencedWithinWrite(db,id,issue);
        if(hash==null)throw new AssertionError("UNPINNED");
        db.execSQL("DELETE FROM draws WHERE issue=?",new Object[]{issue});
        DrawDependencyInputCP12.verifyEvictedWithinWrite(db,issue,hash);
    }
    public static int release(SQLiteDatabase db){return DrawDependencyInputCP12.releaseConsumedWithinWrite(db,1);}
}
