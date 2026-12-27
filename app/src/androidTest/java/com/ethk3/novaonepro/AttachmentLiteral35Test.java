package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class AttachmentLiteral35Test {
    private static final String TRIGGER="CREATE TRIGGER IF NOT EXISTS cp8_audit35 BEFORE INSERT ON draws "
            +"WHEN NEW.code='don''t  alter' BEGIN SELECT RAISE(ABORT,'not IF NOT EXISTS here'); END";
    private static void check(SQLiteDatabase db,String sql){
        SchemaDomainCoordinatorR926.requireExactR31Definitions(db,"R35_TEST",new String[]{sql});
    }

    @Test public void ddlLayoutCanVaryButQuotedValuesAndIdentifiersRemainExact() {
        try(var db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE draws(code TEXT)");
            db.execSQL(TRIGGER.replace(" BEGIN ","\n  BEGIN \n"));
            check(db,TRIGGER);
            for(String wrong:new String[]{TRIGGER.replace("  alter"," alter"),
                    TRIGGER.replace("not IF NOT EXISTS here","not here")})
                assertThrows(DatabaseCoordinator.SchemaPendingR31.class,()->check(db,wrong));
            String ddl="CREATE TABLE IF NOT EXISTS quoted(\"a  b\" TEXT,[c  d] TEXT,`e  f` INT)";
            db.execSQL(ddl);check(db,ddl);
            for(String two:new String[]{"a  b","c  d","e  f"})
                assertThrows(DatabaseCoordinator.SchemaPendingR31.class,
                        ()->check(db,ddl.replace(two,two.replace("  "," "))));
        }
    }
    @Test public void incompatibleAttachmentCannotRunTheOwnerOrStampItsJournal(){
        try(var db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE draws(code TEXT)");
            db.execSQL("INSERT INTO draws VALUES('untouched')");
            db.execSQL(TRIGGER.replace("  alter"," alter"));
            db.beginTransaction();
            try{
                boolean[] entered={false};
                assertThrows(DatabaseCoordinator.SchemaPendingR31.class,
                        ()->SchemaDomainCoordinatorR926.migrateR3251ResearchAttachments(db,
                        new String[]{TRIGGER},new String[0],x->entered[0]=true));
                assertFalse(entered[0]);
            }finally{db.endTransaction();}
            try(var row=db.rawQuery("SELECT code FROM draws",null)){
                assertTrue(row.moveToFirst());assertEquals("untouched",row.getString(0));assertFalse(row.moveToNext());
            }
        }
    }
}
