package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class IndexCensusR24AndroidTest {
    private static final String A="CREATE INDEX IF NOT EXISTS fixture_target ON info(target_issue)";
    private static final String B="CREATE INDEX IF NOT EXISTS fixture_pair ON info(pos,n)";
    private static final String C="CREATE INDEX IF NOT EXISTS fixture_where ON info(pos) WHERE name='Name'";
    private static final LegacyDdlR31.IndexSetR24 plan=new LegacyDdlR31.IndexSetR24(Arrays.asList(A,B,C));
    private static SQLiteDatabase fresh(){
        SQLiteDatabase db=SQLiteDatabase.create(null);
        db.execSQL("CREATE TABLE info(target_issue TEXT, pos INTEGER,n INTEGER,name TEXT)");
        db.execSQL("INSERT INTO info VALUES('202611020002',1,3,'Name')");
        return db;
    }
    private static long scalar(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    private static void advance(SQLiteDatabase db,boolean readOnly,int changes,boolean done){
        try(LegacyDdlR31.Scope s=new LegacyDdlR31.Scope(db,readOnly)){
            try{
                plan.advance(db);s.check();
                assertTrue("partial journal must yield",done);
            }catch(LegacyDdlR31.Pending pending){assertFalse("unexpected yield "+pending,done);}
            assertEquals(changes,s.statements);
        }
    }
    private static void mismatch(SQLiteDatabase db){
        try(LegacyDdlR31.Scope s=new LegacyDdlR31.Scope(db,false)){
            try{plan.advance(db);fail("same name, wrong contract");}
            catch(IllegalStateException expected){assertTrue(expected.getMessage().startsWith("LEGACY_DDL_DEFINITION_DRIFT:"));}
            try{s.check();fail("owner failure must be sticky");}
            catch(IllegalStateException expected){assertTrue(expected.getMessage().startsWith("LEGACY_DDL_DEFINITION_DRIFT:"));}
            assertEquals(0,s.statements);
        }
    }
    @Test public void oneMutationPerTurnAndReadOnlyNeverRepairs(){
        try(SQLiteDatabase db=fresh()){
            advance(db,true,0,false);
            for(int i=1;i<=3;i++){
                advance(db,false,1,i==3);
                assertEquals(i,scalar(db,"SELECT count(*) FROM sqlite_master WHERE type='index'"));
            }
            advance(db,true,0,true);
            advance(db,false,0,true);
            assertEquals(1,scalar(db,"SELECT count(*) FROM info WHERE name='Name' AND n=3"));
            db.execSQL("DROP INDEX fixture_pair");
            db.execSQL("CREATE INDEX fixture_pair ON info(n,pos)");
            mismatch(db);
            assertEquals(3,scalar(db,"SELECT count(*) FROM sqlite_master WHERE type='index'"));
        }
    }
    @Test public void rollbackOrAnotherDatabaseCannotReuseAValidCatalog(){
        try(SQLiteDatabase db=fresh();SQLiteDatabase other=fresh()){
            db.execSQL(A);db.execSQL(B);
            db.beginTransaction();
            try{db.execSQL(C);advance(db,true,0,true);}finally{db.endTransaction();}
            advance(db,true,0,false);
            db.execSQL(C.replace("'Name'","'name'"));
            mismatch(db);
            other.execSQL(A);other.execSQL(B);other.execSQL(C);
            assertEquals(scalar(other,"PRAGMA schema_version"),scalar(db,"PRAGMA schema_version"));
            advance(other,true,0,true);
            mismatch(db);
            other.execSQL("CREATE TEMP TABLE temp_probe(id)");
            advance(other,true,0,true);
        }
    }
    @Test public void rejectDuplicateOrNonIndexOriginalsAndNoScope(){
        try{new LegacyDdlR31.IndexSetR24(Arrays.asList(A,A));fail();}
        catch(IllegalArgumentException expected){assertEquals("LEGACY_INDEX_SET_IDENTITY",expected.getMessage());}
        try{new LegacyDdlR31.IndexSetR24(Collections.singletonList("CREATE TABLE info(x)"));fail();}
        catch(IllegalArgumentException expected){assertEquals("LEGACY_INDEX_SET_IDENTITY",expected.getMessage());}
        try(SQLiteDatabase db=fresh()){
            try{plan.advance(db);fail();}
            catch(IllegalStateException expected){assertEquals("LEGACY_DDL_WRONG_HANDLE",expected.getMessage());}
            assertEquals(0,scalar(db,"SELECT count(*) FROM sqlite_master WHERE type='index'"));
        }
    }
}
