package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.WriterHoldLedgerR30;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.Test;
import static com.ethk3.novaonepro.BuildIdentity.*;
import static org.junit.Assert.*;

/** Run alone on a fresh inspection database. Test the real verifier and SQLite owner. */
public final class IdentityBatch35AndroidTest {
    private static final String[] FIELDS={STATE_STATUS,STATE_DETAIL,STATE_PACKAGE,STATE_VERSION_NAME,
            STATE_EXPECTED_VERSION_NAME,STATE_STRATEGY,STATE_VERIFIED_AT,STATE_HARD_BLOCK,STATE_CODE_FINGERPRINT};
    private static final String TABLE=DbHelper.TABLE_APP_STATE;
    static long count(String op){
        long n=0;
        for(var s:WriterHoldLedgerR30.snapshot())if(op.equals(s.operation))n+=s.count();
        return n;
    }
    static Map<String,String> rows(SQLiteDatabase db){
        var out=new LinkedHashMap<String,String>();
        try(Cursor c=db.rawQuery("SELECT state_key,state_value,updated_at FROM main."+TABLE+
                " WHERE state_key IN(?,?,?,?,?,?,?,?,?) ORDER BY state_key",FIELDS)){
            while(c.moveToNext()){
                assertEquals(Cursor.FIELD_TYPE_STRING,c.getType(1));
                assertEquals(Cursor.FIELD_TYPE_INTEGER,c.getType(2));
                assertNull(out.put(c.getString(0),c.getLong(2)+"|"+c.getString(1)));
            }
        }
        assertEquals(FIELDS.length,out.size());
        return out;
    }
    @Test public void failureAtTheSixthFieldCannotPublishAnIdentityAssembledFromTwoInstalls(){
        String lane="proof"+UUID.randomUUID().toString().replace("-","").substring(0,16);
        DbStore store=DeferredFlow35AndroidTest.store(lane);
        try{
            SQLiteDatabase db=store.readable();
            var old=new LinkedHashMap<String,String>();
            for(String f:FIELDS)old.put(f,"prior-"+f);
            store.setStates(old);
            Map<String,String> before=rows(db);
            db.execSQL("CREATE TRIGGER identity_test_abort BEFORE INSERT ON "+TABLE+
                    " WHEN NEW.state_key='"+STATE_STRATEGY+"' BEGIN SELECT RAISE(ABORT,'IDENTITY_SIXTH'); END");
            long oldWrites=count("R914_TELEMETRY_STATE"),oldBatches=count("R914_TELEMETRY_STATE_BATCH");
            String result=verifyAndPersist(store.contextForR26(),store);
            Map<String,String> after=rows(db);
            int changed=0;
            for(String f:FIELDS)if(!before.get(f).equals(after.get(f)))changed++;
            System.out.println("R35_IDENTITY_PROBE changed="+changed+" single="+(count("R914_TELEMETRY_STATE")-oldWrites)
                    +" batch="+(count("R914_TELEMETRY_STATE_BATCH")-oldBatches)+" status="+result);
            assertEquals("partial identity after failure",0,changed);
            assertTrue(result,result.startsWith("BUILD_IDENTITY_ERROR:"));
            assertEquals(oldBatches+1,count("R914_TELEMETRY_STATE_BATCH"));
            assertEquals(oldWrites,count("R914_TELEMETRY_STATE"));
            assertFalse(isBetCompatible(result));
            db.execSQL("DROP TRIGGER identity_test_abort");
            store.setState("r811_schema_revision","revision-mismatch");
            String blocked=verifyAndPersist(store.contextForR26(),store);
            assertTrue(blocked,blocked.startsWith("BUILD_IDENTITY_HARD_BLOCK:R811_SCHEMA_REVISION="));
            assertEquals("1",store.getState(STATE_HARD_BLOCK,"absent"));
            assertEquals(blocked,store.getState(STATE_STATUS,"absent"));
            Map<String,String> persisted=rows(db);
            String stamp=persisted.get(STATE_STATUS).split("[|]",2)[0];
            for(String f:FIELDS){
                assertNotEquals(before.get(f),persisted.get(f));
                assertTrue(f,persisted.get(f).startsWith(stamp+"|"));
            }
            store.setState("r811_schema_revision",Integer.toString(AppConfig.R811_SCHEMA_REVISION));
            String verified=verifyAndPersist(store.contextForR26(),store);
            assertFalse(verified,verified.startsWith("BUILD_IDENTITY_ERROR:"));
            assertEquals(verified,store.getState(STATE_STATUS,"none"));
            assertEquals(isHardBlock(verified)?"1":"0",store.getState(STATE_HARD_BLOCK,"none"));
            assertEquals(store.contextForR26().getPackageName(),store.getState(STATE_PACKAGE,"none"));
            assertFalse(NaturalDeploymentR24.identity(db,Long.MAX_VALUE).length()>0);
            Map<String,String> finalRows=rows(db);
            try(SQLiteDatabase reopen=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals(finalRows,rows(reopen));
                assertEquals("ok",AnalysisAttempts35Test.text(reopen,"PRAGMA integrity_check"));
                assertEquals("",AnalysisAttempts35Test.text(reopen,"PRAGMA foreign_key_check"));
            }
        }finally{store.close();}
    }
}
