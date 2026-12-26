package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

/** A missed turn is not a completed turn. This belongs to the existing
 * IMPORT wheel. One compensated visit is followed by ordinary service,
 * including after a crash while repaying a previously missed visit. */
public final class ImportDutyR35 {
    public static final String DUTY="r35_import_duty", OUTCOME="r35_import_step";
    public static final String RULE="RULE",BOUND="BOUND";
    private ImportDutyR35(){}
    static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("IMPORT_DUTY",new String[]{
            "CREATE TABLE "+DUTY+"(owner TEXT PRIMARY KEY CHECK(owner IN('RULE','BOUND')),"
                    +"generation INTEGER NOT NULL CHECK(generation>=1),owed INTEGER NOT NULL CHECK(owed IN(0,1)),"
                    +"priority INTEGER NOT NULL CHECK(priority IN(0,1)),since INTEGER NOT NULL,due INTEGER NOT NULL,"
                    +"offered INTEGER NOT NULL,reason TEXT NOT NULL)",
            "CREATE TABLE "+OUTCOME+"(owner TEXT NOT NULL,phase TEXT NOT NULL,cause TEXT NOT NULL,detail TEXT NOT NULL,"
                    +"first_at INTEGER NOT NULL,last_at INTEGER NOT NULL,attempts INTEGER NOT NULL CHECK(attempts>0),"
                    +"next_at INTEGER NOT NULL,PRIMARY KEY(owner,phase,cause))"});
    public static void ensure(SQLiteDatabase db){DOMAIN.ensure(db);}
    static boolean active(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name IN(?,?,?)",
                new String[]{DUTY,OUTCOME,PostDeliveryR35.CURSOR})){
            int found=0;
            while(c.moveToNext())found|=DUTY.equals(c.getString(0))?1:OUTCOME.equals(c.getString(0))?2:4;
            if(found==0)return false;
            if((found&3)!=3)throw new IllegalStateException("R35_IMPORT_DUTY_INCOMPLETE");
            return true;
        }
    }
    private static void check(boolean okay){
        if(!okay)throw new IllegalStateException("R35_IMPORT_DUTY_CAS");
    }
    public static boolean offer(SQLiteDatabase db,String owner,boolean ordinary,long now){
        if(!active(db))return ordinary;
        DOMAIN.require(db);
        long seen=0,since=now;
        boolean paying=false;
        try(Cursor c=db.rawQuery("SELECT generation,owed,priority,since,due,reason FROM "+DUTY+" WHERE owner=?",
                new String[]{owner})){
            if(c.moveToFirst()){
                seen=c.getLong(0);
                if(c.getInt(1)==1){
                    since=c.getLong(3);
                    paying=c.getInt(2)==0&&c.getLong(4)<=now;
                    if(ordinary||paying)note(db,owner,"REOPEN",c.getString(5),"generation="+seen,now,now);
                }
            }
        }
        if(!ordinary&&!paying)return false;
        if(seen==0)db.execSQL("INSERT INTO "+DUTY+" VALUES(?,1,1,0,?,?,?,'NOT_CALLED')",
                new Object[]{owner,now,now,now});
        else db.execSQL("UPDATE "+DUTY+" SET generation=generation+1,owed=1,priority=?,since=?,due=?,offered=?,"
                +"reason='NOT_CALLED' WHERE owner=? AND generation=?",new Object[]{paying?1:0,since,now,now,owner,seen});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){check(c.moveToFirst()&&c.getInt(0)==1);}
        return true;
    }
    public static boolean paying(SQLiteDatabase db,String owner){
        if(!active(db))return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+DUTY+" WHERE owner=? AND owed=1 AND priority=1",new String[]{owner})){
            return c.moveToFirst();
        }
    }
    public static long generation(SQLiteDatabase db,String owner){
        if(!active(db))return 0;
        try(Cursor c=db.rawQuery("SELECT generation FROM "+DUTY+" WHERE owner=?",new String[]{owner})){
            return c.moveToFirst()?c.getLong(0):0;
        }
    }
    public static void reached(SQLiteDatabase db,String owner,long generation,String cause,String detail,long now,long due,boolean retry){
        if(!active(db))return;
        DOMAIN.require(db);
        db.execSQL("UPDATE "+DUTY+" SET owed=?,reason=?,due=? WHERE owner=? AND generation=?",
                new Object[]{retry?1:0,cause,due,owner,generation});
        if(generation>0)try(Cursor c=db.rawQuery("SELECT changes()",null)){
            check(c.moveToFirst());
            if(c.getInt(0)!=1){
                note(db,owner,"STALE",cause,detail,now,due);
                return;
            }
        }
        note(db,owner,"VISIT",cause,detail,now,due);
    }
    public static void note(SQLiteDatabase db,String owner,String phase,String cause,String detail,long now,long due){
        if(!active(db))return;
        DOMAIN.require(db);
        check(owner!=null&&phase!=null&&cause!=null&&detail!=null&&cause.length()<=96);
        if(detail.length()>512)detail=detail.substring(0,512);
        db.execSQL("INSERT OR IGNORE INTO "+OUTCOME+" VALUES(?,?,?,?,?,?,1,?)",
                new Object[]{owner,phase,cause,detail,now,now,due});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){
            check(c.moveToFirst());
            if(c.getInt(0)==1)return;
        }
        db.execSQL("UPDATE "+OUTCOME+" SET detail=?,last_at=?,attempts=attempts+1,next_at=?"
                +" WHERE owner=? AND phase=? AND cause=?",new Object[]{detail,now,due,owner,phase,cause});
    }
    public static String code(String detail){
        int end=0;
        while(end<detail.length()&&end<80){
            char c=detail.charAt(end);
            if(c!='_'&&(c<'A'||c>'Z')&&(c<'0'||c>'9'))break;
            end++;
        }
        if(detail.matches("[0-9a-f]{64}"))return "REGISTERED_TASK";
        return end==0?"OTHER":detail.substring(0,end);
    }
}
