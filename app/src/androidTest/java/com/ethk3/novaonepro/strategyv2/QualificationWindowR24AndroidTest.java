package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class QualificationWindowR24AndroidTest {
    static final String ID=StatsR27.sha256("controlled-math");
    static void fixture(SQLiteDatabase db,int n) {
        for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_eprocess("))db.execSQL(sql);
        for(String sql:QualificationInboxR29.DDL)if(sql.startsWith("CREATE TABLE"))db.execSQL(sql);
        db.execSQL("CREATE TABLE r27_live_shadow(policy_hash TEXT PRIMARY KEY,status TEXT)");
        db.execSQL("INSERT INTO r27_live_shadow VALUES(?,'ACTIVE_REPAIR1')",new Object[]{ID});
        db.execSQL("INSERT INTO r29_qual_calendar VALUES(?,301,1,'CONTROLLED')",new Object[]{ID});
        db.execSQL("INSERT INTO r29_qual_cursor VALUES(?,-1,'NONE',?,0,7)",new Object[]{ID,n});
        SequentialQualificationR27.State s=new SequentialQualificationR27.State(ID,13,.19);
        db.beginTransaction();
        try{
            for(int i=1;i<=n;i++){
                int act=i%2,hit=act==0?-1:i%5==0?1:0;
                long ordinal=300+i;
                s.observe(ordinal,act==1,hit==1);
                db.execSQL("INSERT INTO r29_qual_receipt VALUES(?,?,?,?,?,?,?,?,?)",
                    new Object[]{ID,ordinal,"test"+i,act,hit,act==0?0d:hit-StatsR27.BASE,StatsR27.sha256("test"+i),s.state,i});
            }
            db.execSQL("INSERT INTO r27_eprocess VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{ID,13,s.alpha,s.logUp,s.logDown,s.n,s.acts,s.hits,s.sumU,s.sumU2,s.lastOrdinal,s.state,s.targetActRate,7});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static GenerationWindowR24.Page page(SQLiteDatabase db){
        return QualificationWindowR24.page(db,"#13",0,null,null);
    }
    @Test public void allReceiptsRecomputedBeforeProjectionAndGapsBlockRatherThanShorten(){
        for(int n:new int[]{0,1,119,120,121,239,240,241})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db,n);
            GenerationWindowR24.Page p=page(db);
            assertEquals(1,p.count);
            if(n==0){assertTrue(p.body,p.body.contains("等待首份"));continue;}
            assertEquals(p.body,1,p.axes.size());
            assertEquals(Math.min(n,120),p.axes.get(0).points.size());
            assertEquals("test1",p.axes.get(0).points.get(0).label);
            assertEquals("test"+n,p.axes.get(0).points.get(p.axes.get(0).points.size()-1).label);
            assertEquals("READY",ChartCacheR27.eprocess(db).get("status"));
            db.execSQL("DELETE FROM r29_qual_receipt WHERE target_ordinal=301");
            assertTrue(page(db).body.contains("RECEIPT_GAP"));
            assertEquals(0,page(db).axes.size());
            assertEquals("PARTIAL",ChartCacheR27.eprocess(db).get("status"));
        }
    }
    @Test public void cursorStateAlphaAndUnplottedUtilityCorruptionRejectTheExperiment(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db,241);
            for(String sql:new String[]{"UPDATE r29_qual_cursor SET blocked_ordinal=542,blocked_reason='ACT_PENDING_SETTLE'",
                    "UPDATE r27_eprocess SET alpha=alpha*2","UPDATE r29_qual_receipt SET state_after='FABRICATED' WHERE target_ordinal=302",
                    "UPDATE r29_qual_receipt SET u=u+0.01 WHERE target_ordinal=302",
                    "UPDATE r27_eprocess SET log_e_up=log_e_up+0.1","UPDATE r29_qual_cursor SET consumed_total=0"}){
                db.beginTransaction();
                try{
                    db.execSQL(sql);
                    GenerationWindowR24.Page bad=page(db);
                    assertTrue(sql,bad.axes.isEmpty());assertTrue(sql,bad.body.contains("阻断"));
                }finally{db.endTransaction();}
            }
            assertEquals(1,page(db).axes.size());
        }
    }
}
