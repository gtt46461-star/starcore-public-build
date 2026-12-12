package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ColdStartR24AndroidTest {
    private static String scalar(SQLiteDatabase db,String sql){
        try(Cursor r=db.rawQuery(sql,null)){assertTrue(sql,r.moveToFirst());return r.getString(0);}
    }
    @Test public void freshStoreAndReopenUseIdenticalTables(){
        Context app=ApplicationProvider.getApplicationContext();
        File path=app.getDatabasePath(AppConfig.DB_NAME);
        org.junit.Assume.assumeTrue(path.getPath().contains("/r30-instrumentation/"));
        assertFalse("this test requires a unique sandbox",path.exists());
        long start=SystemClock.elapsedRealtime();
        int columns=0,tables;String schema;
        try(DbHelper helper=new DbHelper(app)){
            SQLiteDatabase db=helper.getWritableDatabase();
            long created=SystemClock.elapsedRealtime();
            assertEquals(AppConfig.DB_VERSION,db.getVersion());
            assertEquals("ok",scalar(db,"PRAGMA quick_check"));
            schema=definition(db);
            assertEquals("1",scalar(db,"SELECT COUNT(*) FROM sqlite_master WHERE name='r24_training_input_scan'"));
            assertEquals("1",scalar(db,"SELECT COUNT(*) FROM sqlite_master WHERE name='r24_family_wake'"));
            tables=Integer.parseInt(scalar(db,"SELECT count(*) FROM sqlite_master WHERE type='table'"));
            try(Cursor list=db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'",null)){
                while(list.moveToNext())try(Cursor c=db.rawQuery("PRAGMA table_info(\""+list.getString(0).replace("\"","\"\"")+"\")",null)){
                    columns+=c.getCount();
                }
            }
            assertTrue(tables>=108);assertTrue(columns>=6057);
            android.util.Log.i("R24_COLD","coldMs="+(created-start)+" tables="+tables+" columns="+columns+" ddl="+schema);
        }
        try(DbHelper helper=new DbHelper(app)){
            SQLiteDatabase db=helper.getWritableDatabase();
            assertEquals(schema,definition(db));
            assertEquals("ok",scalar(db,"PRAGMA integrity_check"));
        }
    }
    private static String definition(SQLiteDatabase db){
        StringBuilder data=new StringBuilder();
        try(Cursor c=db.rawQuery("SELECT type,name,tbl_name,sql FROM sqlite_master ORDER BY type,name",null)){
            while(c.moveToNext())for(int i=0;i<4;i++)data.append(c.getString(i)).append('\n');
        }
        return V51ChecksumEngine.sha256(data.toString());
    }
}
