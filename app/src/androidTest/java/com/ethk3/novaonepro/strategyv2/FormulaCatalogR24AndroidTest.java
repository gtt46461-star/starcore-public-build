package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.file;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.FormulaCatalogR24.*;

@RunWith(AndroidJUnit4.class)
public final class FormulaCatalogR24AndroidTest {
    private static PolicySpecR27 spec(int i,boolean reverse){
        Node a=leaf("perm_route",1+i%10),b=leaf("cross",1+i/10,1+i%3);
        return SymbolicInductionR24.executable(reverse?op("add",b,a):op("add",a,b),
                1,0,i,"R24_TEST_ONLY_FORMULA");
    }
    static void setup(SQLiteDatabase db){
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        install(db);install(db);
    }
    private static void archive(SQLiteDatabase db,int id,String state){
        PolicySpecR27 p=spec(id,false);
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                new Object[]{p.policyHash(),p.fullJson(),"I09",0,"OLD","past",state,"archived",1,2});
    }
    static void stale(SQLiteDatabase db,ResearchWriteQueueR27.Batch b)throws Exception{
        try{apply(db,b);fail("uncommitted source alias");}catch(ResearchStoreR30R1.StaleResearch expected){}
    }
    @Test public void wholeLibraryPagesSurviveUpgradeAndOldRejectionsStaySeparate()throws Exception{
        File f=file();
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                setup(db);
                for(int i=0;i<50;i++)archive(db,i,i==43?"REJECTED":"RETIRED");
                Page first=prepareImport(db);assertEquals(24,first.end.visited);
                assertThrows(IllegalStateException.class,()->new FormulaCatalogR24(db));
                db.execSQL("UPDATE r27_policy SET state='ACTIVE' WHERE state='RETIRED'");
                stale(db,first.batch);assertEquals("0",value(db,"SELECT count(*) FROM "+TABLE));
                db.execSQL("UPDATE r27_policy SET state='RETIRED' WHERE state='ACTIVE'");
                apply(db,first.batch);stale(db,first.batch);
                assertEquals("24",value(db,"SELECT visited FROM "+MIGRATION));
            }
            for(int i=1;i<3;i++)try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                Page page=prepareImport(db);assertEquals(i==2,page.end.closed);apply(db,page.batch);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertNull(prepareImport(db));
                assertEquals("49",value(db,"SELECT indexed FROM "+MIGRATION));
                assertEquals("49",value(db,"SELECT count(*) FROM "+TABLE+" WHERE actions='' AND probe=''"));
                FormulaCatalogR24 catalog=new FormulaCatalogR24(db);
                for(int i=0;i<50;i++){
                    assertNotEquals(spec(i,false).policyHash(),spec(i,true).policyHash());
                    assertEquals(i==43?null:spec(i,false).policyHash(),catalog.program(spec(i,true)));
                }
                assertNull(catalog.program(spec(50,false)));
                assertNull(catalog.duplicate("past",1,new int[]{1,4,7}));
                db.execSQL("UPDATE "+TABLE+" SET proof='corrupt'");
                assertThrows(IllegalStateException.class,()->catalog.program(spec(1,false)));
                db.execSQL("UPDATE "+MIGRATION+" SET visited=0");
                assertThrows(IllegalStateException.class,()->prepareImport(db));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void oneAtomicPublicationDifferentNumbersAndWindowsRemainScoped()throws Exception{
        File f=file();
        int[] trace={123,3456,7129};
        String scope="a|PROBE_ROWS_0_100|ROLE_TRAIN_PROBE";
        PolicySpecR27 old=spec(0,false),variant=spec(1,false);
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                setup(db);apply(db,prepareImport(db).batch);
                FormulaCatalogR24 catalog=new FormulaCatalogR24(db);
                Entry entry=new Entry(old,new FormulaMechanismR24(old),scope,trace);
                assertTrue(catalog.firstIdea(entry));assertTrue(catalog.firstStrategy(entry));
                assertFalse(catalog.firstIdea(entry));assertFalse(catalog.firstStrategy(entry));
                ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
                catalog.protect(b);entry.append(b);
                new EvolutionPublicationSqlR31.Shape(db,INSERT,b.ops);
                ResearchWriteQueueR27.Batch obsolete=new ResearchWriteQueueR27.Batch();
                catalog.protect(obsolete);
                new Entry(variant,new FormulaMechanismR24(variant),scope,trace).append(obsolete);
                apply(db,b);stale(db,obsolete);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                FormulaCatalogR24 reopened=new FormulaCatalogR24(db);
                assertEquals(old.policyHash(),reopened.program(spec(0,true)));
                assertNull(reopened.program(variant));
                assertEquals(old.policyHash(),reopened.duplicate(scope,1,trace));
                assertNull(reopened.duplicate(scope,2,trace));
                assertNull(reopened.duplicate(scope.replace("TRAIN","SELECT"),1,trace));
                assertNull(reopened.duplicate(scope.replace("100","101"),1,trace));
                assertNull(reopened.duplicate(scope,1,new int[]{123,3456,7130}));
                assertNull(reopened.duplicate(scope,1,new int[0]));
                Entry changed=new Entry(variant,new FormulaMechanismR24(variant),scope,trace);
                assertFalse(reopened.firstIdea(changed));assertFalse(reopened.firstStrategy(changed));
                assertEquals("1",value(db,"SELECT count(*) FROM "+TABLE));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
