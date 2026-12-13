package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.TransactionSchemaCacheR941.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class SchemaHitR24AndroidTest {
    @Test public void cacheReadCannotRepublishAndChangingVersionStillInvalidatesIt(){
        String owner="TEST_ONLY_R24";
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            Scope initial=enter(db);
            try{
                db.beginTransaction();
                try{
                    assertFalse(readyCommitted(db,owner));
                    db.execSQL("CREATE TABLE r24_t(v INTEGER)");
                    markCommitted(db,owner);
                    assertTrue(initial.verified.containsKey(owner));
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                afterCommit(initial);
            }finally{leave(initial);}
            for(int i=0;i<5;i++){
                Scope hit=enter(db);
                try{
                    db.beginTransaction();
                    try{
                        assertTrue(readyCommitted(db,owner));
                        assertTrue(readyCommitted(db,owner));
                        assertTrue(hit.verified.isEmpty());
                        if(i>=3){
                            db.execSQL("ALTER TABLE r24_t ADD COLUMN more INTEGER");
                            assertFalse(readyCommitted(db,owner));
                            if(i==3){markCommitted(db,"UNCOMMITTED");continue;}
                        }
                        db.setTransactionSuccessful();
                    }finally{db.endTransaction();}
                    afterCommit(hit);
                }finally{leave(hit);}
            }
            Scope changed=enter(db);
            try{
                db.beginTransaction();
                try{
                    assertFalse(readyCommitted(db,owner));
                    assertFalse(readyCommitted(db,"UNCOMMITTED"));
                }finally{db.endTransaction();}
            }finally{leave(changed);}
        }
    }
}
