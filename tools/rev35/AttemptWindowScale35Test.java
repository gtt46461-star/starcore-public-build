package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.AttemptWindow35Test.*;

/** Large, isolated host fixture. Keep the old and new statements on identical files. */
public final class AttemptWindowScale35Test {
    private static String plan(SQLiteDatabase db,String label,String query,String... args){
        List<String> lines=new ArrayList<>();
        try(Cursor c=db.rawQuery("EXPLAIN QUERY PLAN "+query,args)){
            while(c.moveToNext())lines.add(c.getString(3));
        }
        String result=String.join(" | ",lines);
        System.out.println("R35_PLAN "+label+" "+result);
        return result;
    }

    @Test public void sparseFieldCountAndEmptyTailReadOriginalRowsWithinTheSameBudget()throws Exception{
        File dir=job();
        // 121 request/canonical pairs + 3 exclusions + 24 late duplicates
        // + 1 REJECTED - 1 absent canonical + unrelated event pages.
        try(SQLiteDatabase db=make(dir,121,1224024-269,true)){
            try(Cursor c=db.rawQuery("SELECT count(*),max(seq) FROM "+EVENT,null)){
                assertTrue(c.moveToFirst());assertEquals(1224024,c.getInt(0));
            }
            try(Cursor c=db.rawQuery("SELECT count(DISTINCT attempt_id) FROM "+EVENT+
                    " WHERE seq>(SELECT max(seq)-4096 FROM "+EVENT+") AND game_code=? AND created_at>=100 AND event_type='REQUESTED' AND attempt_id<>''",new String[]{GAME})){
                assertTrue(c.moveToFirst());assertEquals(24,c.getInt(0));
            }
            plan(db,"414",RuntimeAttemptObservabilityR926.ACCEPTANCE_WINDOW,GAME,"100",Integer.toString(RELEASE));
            assertTrue(plan(db,"bound",AttemptWindowR35.BOUNDS,"1200000").contains("INTEGER PRIMARY KEY"));
            assertTrue(plan(db,"match",AttemptWindowR35.MATCHES,"1191809","1200000",GAME,"100").contains("INTEGER PRIMARY KEY"));
            plan(db,"detail",AttemptWindowR35.detailSql(2),"id-1","id-2",Integer.toString(RELEASE));
            compare(dir,db,"REQUESTED=121|FAILED_OR_UNMEASURED=6");
            verifyCounts(dir);
        }
    }

    private static void verifyCounts(File dir)throws Exception{
        var body=saved(new File(dir,CURSOR));
        assertEquals(1224024,body.getLong("scanned"));
        assertEquals(120,body.getLong("distinct"));
        assertEquals(155,body.getLong("pages"));
    }

    @Test public void denseWindowDoesNotRescanThePrefix()throws Exception{
        File dir=job(),file=new File(dir,"snapshot.db");
        try(SQLiteDatabase ignored=make(dir,120,0,false)){}
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            db.execSQL("WITH RECURSIVE x(i) AS (VALUES(1) UNION ALL SELECT i+1 FROM x WHERE i<923708) INSERT INTO "+EVENT+
                    " SELECT 999+i,?,'i','id-'||((i%120)+1),'REQUESTED',100 FROM x",new Object[]{GAME});
            db.execSQL("ANALYZE");
        }
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.toString(),null,SQLiteDatabase.OPEN_READONLY)){
            compare(dir,db,"COMPLETE_120");
            assertEquals(8192,saved(new File(dir,CURSOR)).getLong("scanned"));
        }
    }
}
