package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.fingerprint;
import static org.junit.Assert.*;

/** Same hash as the original single-string implementation, including embedded separators. */
@RunWith(AndroidJUnit4.class)
public final class CatalogSeal35Test {
    private static String check(SQLiteDatabase db,SchemaDomainCoordinatorR926.Contract contract){
        String old=SchemaFingerprintAndroidTest.original(db,contract);
        assertEquals(old,fingerprint(db,contract));
        return old;
    }
    @Test public void retainExactOldSealsAcrossRollbackAndLargeUnicodeBodies() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var contract=new SchemaDomainCoordinatorR926.Contract("跨期|测试",414,
                    new String[]{"root","q|x","q"," 跨期 ","other"});
            String empty=check(db,contract);
            db.execSQL("CREATE TABLE root(v TEXT)");
            db.execSQL("CREATE TABLE \"q|x\"(\"x|q\" TEXT)");
            db.execSQL("CREATE TABLE q(v TEXT)");
            db.execSQL("CREATE TABLE \" 跨期 \"(v TEXT)");
            StringBuilder sql=new StringBuilder();
            for(int i=0;i<4000;i++)sql.append("跨|𝟡:\n");
            String prefix="CREATE TRIGGER slow BEFORE UPDATE ON root BEGIN SELECT '";
            String suffix="'; END";
            db.execSQL(prefix+sql+suffix);
            db.execSQL("CREATE TRIGGER \"slow|root|z\" BEFORE UPDATE ON root BEGIN SELECT 1; END");
            db.execSQL("CREATE TRIGGER \"slow|root|A\" BEFORE UPDATE ON root BEGIN SELECT 2; END");
            String sealed=check(db,contract);
            assertNotEquals(empty,sealed);
            db.beginTransaction();
            try{
                db.execSQL("DROP TRIGGER slow");
                db.execSQL(prefix+sql+" "+suffix);
                assertNotEquals(sealed,check(db,contract));
            }finally{db.endTransaction();}
            assertEquals(sealed,check(db,contract));
            db.execSQL("CREATE TRIGGER outside AFTER DELETE ON q BEGIN SELECT 1; END");
            assertNotEquals(sealed,check(db,contract));
        }
    }
    @Test public void oneOwnerCannotChangeAnotherOwnersPackagedDeclaration(){
        for(boolean live:new boolean[]{true,false}){
            var first=live?SchemaDomainCoordinatorR926.criticalContract():SchemaDomainCoordinatorR926.researchContract();
            String[] names=first.objects.clone();
            String hash=new SchemaDomainCoordinatorR926.Contract(first.domain,first.revision,names).contractHash;
            assertEquals(hash,first.contractHash);
            first.objects[0]="mutated";
            var next=live?SchemaDomainCoordinatorR926.criticalContract():SchemaDomainCoordinatorR926.researchContract();
            assertNotSame(first.objects,next.objects);
            assertArrayEquals(names,next.objects);
            assertEquals(hash,next.contractHash);
        }
    }
    @Test public void recoveredFileRevalidatesSameVersionAndLiteralOnAnotherConnection()throws Exception{
        java.io.File file=java.io.File.createTempFile("r35seal",".db");
        var contract=new SchemaDomainCoordinatorR926.Contract("live",414,new String[]{"input"});
        try{
            String saved;
            try(var writer=SQLiteDatabase.openOrCreateDatabase(file,null)){
                writer.execSQL("CREATE TABLE input(code TEXT)");
                writer.execSQL("INSERT INTO input VALUES('retained')");
                writer.execSQL("CREATE TRIGGER tr AFTER INSERT ON input BEGIN SELECT 'two  spaces'; END");
                saved=check(writer,contract);
            }
            try(var restored=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals(saved,check(restored,contract));
                int version;
                try(var read=restored.rawQuery("PRAGMA schema_version",null)){
                    assertTrue(read.moveToFirst());version=read.getInt(0);
                }
                try(var writer=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    writer.execSQL("DROP TRIGGER tr");
                    writer.execSQL("CREATE TRIGGER tr AFTER INSERT ON input BEGIN SELECT 'two spaces'; END");
                    writer.execSQL("PRAGMA schema_version="+version);
                }
                assertNotEquals(saved,check(restored,contract));
                try(var data=restored.rawQuery("SELECT code FROM input",null)){
                    assertTrue(data.moveToFirst());assertEquals("retained",data.getString(0));assertFalse(data.moveToNext());
                }
            }
        }finally{file.delete();}
    }
}
