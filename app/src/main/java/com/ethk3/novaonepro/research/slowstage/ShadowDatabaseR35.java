package com.ethk3.novaonepro.research.slowstage;

import android.database.sqlite.SQLiteDatabase;
import android.database.Cursor;
import android.content.Context;
import com.ethk3.novaonepro.RuntimeObservationScopeR341;
import java.io.File;

/** Private, non-WAL, single primary. The main publication owner intentionally
 * requires recursive_triggers=OFF. It neither opens nor mutates this ledger. */
public final class ShadowDatabaseR35 {
    private ShadowDatabaseR35(){}
    static String identity(SQLiteDatabase main){
        String owner=RuntimeObservationScopeR341.databaseIdentity(main);
        if(owner==null||!owner.matches("[a-f0-9-]{36}"))throw new IllegalStateException("R35_DB_ID_UNRESOLVED");
        return owner;
    }
    static File file(Context app,String owner){
        if(owner==null||!owner.matches("[a-f0-9-]{36}"))throw new IllegalArgumentException("R35_DB_OWNER");
        return new File(app.getNoBackupFilesDir(),"s35-"+owner+".sqlite");
    }
    private static SQLiteDatabase handle(File path,boolean read){
        int flags=(read?SQLiteDatabase.OPEN_READONLY:SQLiteDatabase.CREATE_IF_NECESSARY)
                |SQLiteDatabase.NO_LOCALIZED_COLLATORS;
        SQLiteDatabase db=SQLiteDatabase.openDatabase(path.getAbsolutePath(),null,flags,damaged->{
            // The platform default corruption handler deletes files. Preserve
            // a damaged original for diagnosis and suspend its consumer.
            throw new IllegalStateException("R35_CORRUPT_LEDGER_PRESERVED");
        });
        try{
            if(!read)db.disableWriteAheadLogging();
            db.setForeignKeyConstraintsEnabled(true);
            // Android 10 skips framework foreign-key setup on an OPEN_READONLY
            // connection. This connection-local pragma does not write the file.
            if(read)configure(db,"foreign_keys=ON");
            configure(db,"recursive_triggers=ON");
            if(!read)configure(db,"synchronous=FULL");
            settings(db,read);
            return db;
        }catch(RuntimeException failure){db.close();throw failure;}
    }
    private static void configure(SQLiteDatabase db,String setting){
        if(android.os.Build.VERSION.SDK_INT>=33)db.execPerConnectionSQL("PRAGMA "+setting,null);
        else db.execSQL("PRAGMA "+setting);
    }
    static String value(SQLiteDatabase db,String sql,String... bindings){
        try(Cursor c=db.rawQuery(sql,bindings.length==0?null:bindings)){
            return c.moveToFirst()?c.getString(0):null;
        }
    }
    static void settings(SQLiteDatabase db,boolean read){
        String foreign=value(db,"PRAGMA foreign_keys"),recursive=value(db,"PRAGMA recursive_triggers");
        String journal=value(db,"PRAGMA journal_mode"),sync=read?"READ_ONLY":value(db,"PRAGMA synchronous");
        if(!"1".equals(foreign)||!"1".equals(recursive)||journal==null
                ||"wal".equalsIgnoreCase(journal)||(!read&&!"2".equals(sync)))
            throw new IllegalStateException("R35_UNSAFE_CONNECTION|foreign="+foreign+"|recursive="+recursive
                    +"|journal="+journal+"|sync="+sync);
    }
    static void verify(SQLiteDatabase db,String owner){
        settings(db,db.isReadOnly());
        if(db.getVersion()!=ShadowSchemaR35.REVISION)throw new IllegalStateException("R35_LEDGER_REVISION");
        verifyVersion(db,owner,ShadowSchemaR35.REVISION);
    }
    private static void verifyVersion(SQLiteDatabase db,String owner,int version){
        com.ethk3.novaonepro.ExactSchemaR35 expected=ShadowSchemaR35.schema(version);
        expected.verify(db);
        String extra="SELECT name FROM sqlite_master WHERE name NOT GLOB 'sqlite_*' AND name<>'android_metadata' "
                +"AND name NOT IN ("+String.join(",",java.util.Collections.nCopies(expected.names().length,"?"))+") LIMIT 1";
        if(value(db,extra,expected.names())!=null)throw new IllegalStateException("R35_UNKNOWN_ATTACHMENT");
        try(Cursor c=db.rawQuery("SELECT owner,version,fingerprint FROM s35_identity WHERE singleton=1",null)){
            if(!c.moveToFirst()||!owner.equals(c.getString(0))||c.getInt(1)!=1
                    ||!ShadowSchemaR35.V1.fingerprint.equals(c.getString(2))||c.moveToNext())
                throw new IllegalStateException("R35_LEDGER_BINDING");
        }
        if(version>1)try(Cursor c=db.rawQuery("SELECT version,previous,fingerprint FROM s35_upgrade ORDER BY version",null)){
            for(int n=2;n<=version;n++)
                if(!c.moveToNext()||c.getInt(0)!=n||!ShadowSchemaR35.schema(n-1).fingerprint.equals(c.getString(1))
                        ||!ShadowSchemaR35.schema(n).fingerprint.equals(c.getString(2)))
                    throw new IllegalStateException("R35_UNVERIFIED_UPGRADE");
            if(c.moveToNext())throw new IllegalStateException("R35_FOREIGN_UPGRADE");
        }
        try(Cursor c=db.rawQuery("SELECT game,issue,lane,frame_id,version,received,result FROM s35_pending LIMIT 1",null)){
            c.moveToFirst();
        }
    }
    static void migrate(SQLiteDatabase db,String owner){
        if(!db.inTransaction())throw new IllegalStateException("R35_MIGRATION_TX");
        settings(db,false);
        if(db.getVersion()==0){
            if(value(db,"SELECT name FROM sqlite_master WHERE name NOT GLOB 'sqlite_*' AND name<>'android_metadata' LIMIT 1")!=null)
                throw new IllegalStateException("R35_UNSEALED_PARTIAL_LEDGER");
            ShadowSchemaR35.V1.installMissing(db);
            db.execSQL("INSERT INTO s35_identity VALUES(1,?,?,?)",new Object[]{owner,1,ShadowSchemaR35.V1.fingerprint});
            db.setVersion(1);
        }
        for(int old=db.getVersion();old<ShadowSchemaR35.REVISION;old++){
            verifyVersion(db,owner,old);
            ShadowSchemaR35.schema(old+1).installMissing(db);
            if(old==5)TrialIndexR35.migrate(db);
            db.execSQL("INSERT INTO s35_upgrade VALUES(?,?,?)",new Object[]{old+1,
                    ShadowSchemaR35.schema(old).fingerprint,ShadowSchemaR35.schema(old+1).fingerprint});
            db.setVersion(old+1);
        }
        verify(db,owner);
    }
    static SQLiteDatabase open(File path,String owner){
        SQLiteDatabase db=handle(path,false);
        try{
            db.beginTransaction();
            try{migrate(db,owner);db.setTransactionSuccessful();}
            finally{db.endTransaction();}
            try(SQLiteDatabase independent=readOnly(path,owner)){
                if(value(independent,"PRAGMA foreign_key_check")!=null)
                    throw new IllegalStateException("R35_LEDGER_FK_DRIFT");
            }
            return db;
        }catch(RuntimeException failure){db.close();throw failure;}
    }
    /** Diagnostic reader for an existing private file. No creation, repair,
     * upgrade or fallback to a writable connection during an export. */
    public static File reportFile(Context app,String owner){
        return file(app,owner);
    }
    public static SQLiteDatabase readOnly(File path,String owner){
        SQLiteDatabase db=handle(path,true);
        try{verify(db,owner);return db;}
        catch(RuntimeException failure){db.close();throw failure;}
    }
}
