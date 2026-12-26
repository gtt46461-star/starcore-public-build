package com.ethk3.novaonepro;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.lang.reflect.*;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

public final class CoreReadback35Test {
    private static final String TABLE="r35_engineering_core";
    private static ContentValues values(){
        var v=new ContentValues();
        v.put("target","202612270012");v.put("basis","202612270011");
        v.put("stamp",1798300000999L);v.put("position",7);v.put("prob",.123);
        v.putNull("memo");v.put("proof",new byte[]{3,6,9});v.put("record_hash","stable");return v;
    }
    private static void write(SQLiteDatabase db,ContentValues values,String expected)throws Exception{
        Method m=V51Repository.class.getDeclaredMethod("insertOrVerifyHashR36",SQLiteDatabase.class,
                String.class,String.class,String.class,String.class,String.class,ContentValues.class);
        m.setAccessible(true);
        db.beginTransaction();
        try{
            m.invoke(null,db,TABLE,"target","202612270012","record_hash",expected,values);
            db.setTransactionSuccessful();
        }catch(InvocationTargetException bad){
            if(bad.getCause() instanceof RuntimeException)throw (RuntimeException)bad.getCause();
            throw bad;
        }finally{db.endTransaction();}
    }
    private static void test(int fault)throws Exception{
        File f=File.createTempFile("r35-core",".db",androidx.test.core.app.ApplicationProvider.getApplicationContext().getCacheDir());
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                db.execSQL("CREATE TABLE "+TABLE+"(target TEXT PRIMARY KEY,basis TEXT,stamp INTEGER,position INTEGER,"
                        +"prob REAL,memo TEXT,proof BLOB,record_hash TEXT,settled INTEGER DEFAULT 0)");
                write(db,values(),"stable");
                db.execSQL("UPDATE "+TABLE+" SET settled=1");
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                ContentValues v=values();
                if(fault==1)v.put("basis","other");
                if(fault==2)v.put("stamp",1798300000998L);
                if(fault==3)v.put("position",8);
                if(fault==4)v.put("prob",.124);
                if(fault==5)v.put("memo","");
                if(fault==6)v.put("proof",new byte[]{3,6,8});
                try{write(db,v,fault==7?"different":"stable");assertEquals(0,fault);}
                catch(IllegalStateException expected){
                    assertTrue(fault>0);
                    assertTrue(expected.getMessage(),expected.getMessage().startsWith(fault==7?
                            "R36_CORE_HASH_CONFLICT":"R35_CORE_CONTENT_CONFLICT"));
                }
                try(Cursor c=db.rawQuery("SELECT basis,stamp,position,prob,memo,proof,settled FROM "+TABLE,null)){
                    assertTrue(c.moveToFirst());assertEquals("202612270011",c.getString(0));assertEquals(1798300000999L,c.getLong(1));
                    assertEquals(7,c.getInt(2));assertEquals(.123,c.getDouble(3),0);assertTrue(c.isNull(4));
                    assertArrayEquals(new byte[]{3,6,9},c.getBlob(5));assertEquals(1,c.getInt(6));assertFalse(c.moveToNext());
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void replayOnReopen()throws Exception{test(0);}
    @Test public void mismatchedText()throws Exception{test(1);}
    @Test public void mismatchedLong()throws Exception{test(2);}
    @Test public void mismatchedPosition()throws Exception{test(3);}
    @Test public void mismatchedScore()throws Exception{test(4);}
    @Test public void mismatchedNull()throws Exception{test(5);}
    @Test public void mismatchedProof()throws Exception{test(6);}
    @Test public void mismatchedHash()throws Exception{test(7);}
}
