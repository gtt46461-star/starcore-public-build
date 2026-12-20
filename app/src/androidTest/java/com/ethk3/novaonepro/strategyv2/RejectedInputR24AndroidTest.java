package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.database.Cursor;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

@RunWith(AndroidJUnit4.class)
public final class RejectedInputR24AndroidTest {
    private static final String PREFIX="BIRTH_REJECTED(OUTPUT):AVAILABLE_ROWS=";
    private static final String NEW=StatsR27.sha256("new test window"), OLD=StatsR27.sha256("old test window");
    private static final PolicySpecR27 SPEC=ExpertOriginR24AndroidTest.base(2);
    private static final String HASH=SPEC.policyHash();
    private static SQLiteDatabase fresh(){
        SQLiteDatabase db=SQLiteDatabase.create(null);
        for(String s:SchemaR27.DDL)db.execSQL(s);
        for(String s:RuntimeSchemaR26.DDL)if(s.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(s);
        return db;
    }
    private static void row(SQLiteDatabase db,String source,String reason){
        db.execSQL("INSERT OR REPLACE INTO r27_policy VALUES(?,?,?,?,?,?,'REJECTED',?,1,1)",
            new Object[]{HASH,SPEC.fullJson(),SPEC.meta.idea,2,"s",source,reason});
    }
    private static boolean barred(SQLiteDatabase db,String source){
        return StoreR27.recordedPolicies(db,Collections.singleton(HASH),source).contains(HASH);
    }
    private static StoreR27.EvolutionSink next(){
        var sink=new StoreR27.EvolutionSink("MAIN","later");
        sink.admitted(SPEC,"RETEST",3,NEW,"ROOT_PROPOSAL_AWAITING_FIRST_EVALUATION",false);
        return sink;
    }
    private static String scalar(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getString(0);}
    }
    private static void denied(SQLiteDatabase db)throws Exception{
        try{apply(db,next().preparedRowsR24(db));fail("malformed admission reached writer");}
        catch(ResearchStoreR30R1.StaleResearch expected){}
        assertEquals("REJECTED",scalar(db,"SELECT state FROM r27_policy"));
        assertEquals("0",scalar(db,"SELECT count(*) FROM r26_evolution WHERE attempt_id LIKE '%:BORN:%'"));
    }
    @Test public void rejectNonCanonicalCountAndBadScopeBeforeReadAndAtCommit()throws Exception{
        try(var db=fresh()){
            for(String suffix:List.of("","01","00","1suffix","1.0","1 "," 1","-1","+1","250","500","1\n2",
                    "0\u0000x","999999999999999999999999","3:OTHER")){
                row(db,OLD,PREFIX+suffix);
                assertTrue("suffix="+suffix,barred(db,NEW));
                denied(db);
            }
            for(String source:List.of(OLD.toUpperCase(Locale.ROOT),"",OLD+"0",OLD.substring(1),
                    OLD.substring(0,63)+"g",OLD+"\u0000")){
                row(db,source,PREFIX+"0");assertTrue(barred(db,NEW));denied(db);
            }
        }
    }
    @Test public void conflictingOriginalMustNotBeSwallowedByIgnore()throws Exception{
        try(var db=fresh()){
            row(db,OLD,PREFIX+"0");
            var prepared=next().preparedRowsR24(db);
            db.execSQL(StoreR27.R26_EVOLUTION_INSERT,new Object[]{"R27:REJECTED:"+HASH+":"+OLD,"campaign",HASH,
                    null,PREFIX+"2","BIRTH_REJECTION","shape",0});
            assertTrue(barred(db,NEW));
            try{apply(db,prepared);fail("different original replaced");}catch(ResearchStoreR30R1.StaleResearch expected){}
            denied(db);
            assertEquals(PREFIX+"2",scalar(db,"SELECT operation FROM r26_evolution"));
            assertEquals(PREFIX+"0",scalar(db,"SELECT state_reason FROM r27_policy"));
        }
    }
    @Test public void unrelatedProgramOrStructureMustNotBorrowAnAvailableRowRejection()throws Exception{
        try(var db=fresh()){
            row(db,OLD,PREFIX+"4");
            var before=next().preparedRowsR24(db);
            db.execSQL("UPDATE r27_policy SET spec_json=?",
                    new Object[]{ExpertOriginR24AndroidTest.base(3).fullJson()});
            try{apply(db,before);fail("replaced original reached writer");}
            catch(ResearchStoreR30R1.StaleResearch expected){}
            denied(db);
            row(db,OLD,PREFIX+"4");
            before=next().preparedRowsR24(db);
            db.execSQL(StoreR27.R26_EVOLUTION_INSERT,new Object[]{"R27:REJECTED:"+HASH+":"+OLD,"campaign",HASH,
                    null,PREFIX+"4","BIRTH_REJECTION",StatsR27.sha256("unrelated graph"),0});
            try{apply(db,before);fail("conflicting prior shape reached writer");}
            catch(ResearchStoreR30R1.StaleResearch expected){}
            denied(db);
            assertEquals("1",scalar(db,"SELECT count(*) FROM r26_evolution"));
        }
    }
    @Test public void freshDatasetStillNeedsAnIntactUnusedInput()throws Exception{
        try(var db=fresh()){
            for(int count:new int[]{0,1,9,10,99,100,249}){
                row(db,OLD,PREFIX+count);
                assertTrue(barred(db,OLD));assertFalse(barred(db,NEW));
            }
            var first=next().preparedRowsR24(db);
            row(db,OLD,PREFIX+"1x");
            try{apply(db,first);fail("stale retry");}catch(ResearchStoreR30R1.StaleResearch expected){}
            row(db,OLD,PREFIX+"249");
            db.execSQL(StoreR27.R26_EVOLUTION_INSERT,new Object[]{"R27:REJECTED:"+HASH+":"+OLD,"campaign",HASH,
                    null,PREFIX+"249","BIRTH_REJECTION",FormulaIdentityR341.structure(SPEC),0});
            var retry=next().preparedRowsR24(db);
            apply(db,retry);
            assertEquals("BORN",scalar(db,"SELECT state FROM r27_policy"));
            assertEquals(NEW,scalar(db,"SELECT dataset_hash FROM r27_policy"));
            assertEquals("1",scalar(db,"SELECT count(*) FROM r26_evolution WHERE operation='"+PREFIX+"249'"));
            assertTrue(barred(db,NEW));assertTrue(barred(db,OLD));
            try{apply(db,retry);fail("double admission");}catch(ResearchStoreR30R1.StaleResearch expected){}
            assertEquals("2",scalar(db,"SELECT count(*) FROM r26_evolution"));
        }
    }
}
