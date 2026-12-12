package com.ethk3.novaonepro.r952;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.V51ChecksumEngine;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class FamilyWakeR24AndroidTest {
    @Test public void prefixWakeIsDurableIdempotentAndNeverRegistersOrCertifies(){
        String prefix=V51ChecksumEngine.sha256("typed fixture version 1");
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.beginTransaction();
            try{
                ModernFamilyFactoryCP12.schema(db);
                db.execSQL("UPDATE "+ModernFamilyFactoryCP12.CURSOR+" SET last_reason='WAIT_FEATURE_SEED'");
                for(int i=0;i<2;i++)FamilyWakeR24.observe(db,prefix,101,4);
                assertEquals(5,scalar(db,"SELECT COUNT(*) FROM r24_family_wake WHERE due=1"));
                db.execSQL("UPDATE r24_family_wake SET due=0,selected_at=1 WHERE family='NEURAL'");
                FamilyWakeR24.observe(db,prefix,101,4);
                assertEquals(4,scalar(db,"SELECT COUNT(*) FROM r24_family_wake WHERE due=1"));
                db.execSQL("UPDATE "+ModernFamilyFactoryCP12.CURSOR+" SET last_reason='WAIT_HISTORY' WHERE family='TREE'");
                FamilyWakeR24.observe(db,V51ChecksumEngine.sha256("typed fixture version 2"),102,5);
                assertEquals(4,scalar(db,"SELECT COUNT(*) FROM r24_family_wake WHERE due=1 AND material_generation=5"));
                assertEquals(0,scalar(db,"SELECT count(*) FROM "+ModernFamilyFactoryCP12.CREATION));
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            assertEquals(0,scalar(db,"SELECT sum(next_variant) FROM "+ModernFamilyFactoryCP12.CURSOR));
        }
    }
    private static int scalar(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getInt(0);}
    }
}
