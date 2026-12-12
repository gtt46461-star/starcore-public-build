package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbHelper;
import java.util.*;

/**
 * Observe CP8's own revisions. No modification to the source triggers or
 * settlement protocol. The journal is an invalidation hint, never an input.
 * On an eviction where the old key no longer resolves, readers discard the index.
 */
public final class WindowClockR24 {
    public static final String STEP="R24_CP8_WINDOW_INVALIDATION_V1";
    static final String REV="research_row_revision_v2",CLOCK="r24_window_clock",RING="r24_window_invalidated";
    static final String PRE="r958_frozen_predraw",AUTH=DbHelper.TABLE_R811_DRAW_CANONICAL,TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    static final int SIZE=64;
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CLOCK+"(id INTEGER PRIMARY KEY CHECK(id=1),"
                +"token INTEGER NOT NULL CHECK(token>=0),witness INTEGER NOT NULL CHECK(witness>=0))");
        db.execSQL("INSERT OR IGNORE INTO "+CLOCK+" VALUES(1,0,0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+RING+"(slot INTEGER PRIMARY KEY CHECK(slot>=0 AND slot<64),"
                +"token INTEGER NOT NULL,item TEXT NOT NULL,issue TEXT NOT NULL)");
    }
    public static Set<String> objects(){return new HashSet<>(Arrays.asList("r24_window_in","r24_window_out"));}
    private static String ddl(boolean add){
        String ref=add?"NEW":"OLD",name=ref+".source_table",id=ref+".source_rowid";
        StringBuilder cases=new StringBuilder("CASE "+name),names=new StringBuilder();
        for(String table:new String[]{"draws",AUTH,TASK,PRE}){
            if(names.length()>0)names.append(',');
            names.append("'").append(table).append("'");
            cases.append(" WHEN '").append(table).append("' THEN (SELECT ")
                    .append("draws".equals(table)?"issue":"target_issue").append(" FROM ").append(table)
                    .append(" WHERE rowid=").append(id).append(")");
        }
        // A DELETE after the source has gone cannot prove the old key.
        // On UPDATE the rowid alone cannot prove that the original period did not change.
        String issue=add?"coalesce("+cases+" END,'')":"''";
        return "CREATE TRIGGER r24_window_"+(add?"in AFTER INSERT":"out AFTER DELETE")+" ON "+REV
                +" WHEN "+name+" IN ("+names+") BEGIN UPDATE "+CLOCK+" SET token=token+1,"
                +"witness=witness+CASE WHEN "+name+" IN ('"+TASK+"','"+PRE+"') THEN 1 ELSE 0 END WHERE id=1;"
                +" DELETE FROM "+RING+" WHERE slot=(SELECT token%64 FROM "+CLOCK+" WHERE id=1);"
                +" INSERT INTO "+RING+"(slot,token,item,issue) SELECT token%64,token,"+name+","
                +issue+" FROM "+CLOCK+" WHERE id=1; END";
    }
    public static void attach(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException("R24_WINDOW_OWNER");
        install(db);
        for(boolean add:new boolean[]{true,false})db.execSQL(ddl(add).replace("CREATE TRIGGER ","CREATE TRIGGER IF NOT EXISTS "));
        if(!exact(db))throw new IllegalStateException("R24_WINDOW_GUARDS");
    }
    public static boolean exact(SQLiteDatabase db){
        if(!FeatureProofR24.exists(db,CLOCK)||!FeatureProofR24.exists(db,RING))return false;
        int seen=0;
        try(Cursor c=db.rawQuery("SELECT name,sql FROM sqlite_master WHERE type='trigger' AND tbl_name=?"
                +" AND name IN ('r24_window_in','r24_window_out')",new String[]{REV})){
            while(c.moveToNext()){
                if(!ddl(c.getString(0).equals("r24_window_in")).equals(c.getString(1)))return false;
                seen++;
            }
        }
        return seen==2;
    }
    static WindowClockR24 read(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT token,witness,"
                +"(SELECT state_value FROM app_state WHERE state_key='cp12_training_history_generation'),"
                +"(SELECT state_value FROM app_state WHERE state_key='r343_rolling_canonical_epoch') FROM "+CLOCK+" WHERE id=1",null)){
            if(!c.moveToFirst()||c.isNull(2)||c.isNull(3))throw new IllegalStateException("R24_WINDOW_CLOCK_MISSING");
            return new WindowClockR24(c.getLong(0),c.getLong(1),Long.parseLong(c.getString(2)),Long.parseLong(c.getString(3)));
        }
    }
    final long token,witness,generation,canonical;
    private WindowClockR24(long t,long w,long g,long c){token=t;witness=w;generation=g;canonical=c;}
    boolean same(WindowClockR24 other,boolean bound){
        return generation==other.generation&&canonical==other.canonical&&(!bound||witness==other.witness);
    }
}
