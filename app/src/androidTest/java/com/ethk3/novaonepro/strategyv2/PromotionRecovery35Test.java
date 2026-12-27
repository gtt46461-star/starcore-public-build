package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.PromotionBookR35;
import com.ethk3.novaonepro.RollingFixtureR24;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.ExpertOriginR24AndroidTest.base;
import static com.ethk3.novaonepro.strategyv2.PromotionLedger35Test.*;
import static com.ethk3.novaonepro.PromotionBookR35.*;

public final class PromotionRecovery35Test {
    @Test public void priorBudgetSurvivesUpgradeAndDamagedLiveTables()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                setup(db,true);
                assertFalse(SchemaR27.tableExists(db,TRIAL));
                tx(db,()->{
                    db.execSQL("UPDATE r27_live_shadow SET global_index=81 WHERE policy_hash=?",new Object[]{ID});
                    db.execSQL("UPDATE r27_eprocess SET global_index=81,n=412,acts=128,hits=47,alpha=?",
                            new Object[]{SequentialQualificationR27.alpha(81)});
                });
                PromotionBookR35.ensure(db);
                assertEquals(412,StoreR27.readEprocess(db,ID).n);
                assertEquals("LEGACY_RESERVED",PromotionLedgerR35.binding(db,ID));
                assertEquals(0,value(db,"SELECT count(*) FROM "+TRIAL));
                assertEquals(81,value(db,"SELECT max(global_index) FROM "+LEGACY));
                tx(db,()->{
                    db.execSQL("DELETE FROM r27_live_shadow");
                    db.execSQL("DELETE FROM r27_eprocess");
                    db.execSQL("DELETE FROM r29_qual_calendar");
                });
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                tx(db,()->{
                    for(String sql:FrozenConfirmationStoreR30.DDL)db.execSQL(sql);
                    for(String sql:ResearchSchemaR30R1.DDL)db.execSQL(sql);
                    ConfirmationQueueR24.ensure(db);
                });
                RollingFixtureR24.save(db,sample(-1,new int[]{1,2,3,4,5,6,7,8,9,10}));
                var p=base(4);
                reject("OCCUPIED",()->add(db,p,1,ABI,ID));
                add(db,p,1,ABI,p.policyHash());
                assertEquals(82,StoreR27.readEprocess(db,p.policyHash()).globalIndex);
                assertEquals(0,StoreR27.readEprocess(db,p.policyHash()).n);
                assertEquals(64,PromotionLedgerR35.binding(db,p.policyHash()).length());
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void preparationRollsBackAndReopeningCannotSpendTwice()throws Exception {
        File file=ResearchDutyR24AndroidTest.file();
        var p=base(2);String id=p.policyHash();
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                prepare(db);db.beginTransaction();
                try{
                    StoreR27.insertShadow(db,p,1,"CONTROLLED_EXPERIMENT",ABI,id,id,()->OPEN-50000);
                    assertEquals(1,value(db,"SELECT count(*) FROM "+TRIAL));
                }finally{db.endTransaction();}
            }
            String receipt;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(String source:new String[]{TRIAL,"r27_live_shadow","r27_eprocess","r29_qual_calendar"})
                    assertEquals(0,value(db,"SELECT count(*) FROM "+source));
                add(db,p,1,ABI,id);receipt=PromotionLedgerR35.binding(db,id);
                assertEquals(64,receipt.length());
                assertEquals(FIRST,value(db,"SELECT first_ordinal FROM "+TRIAL));
                for(String sql:new String[]{"UPDATE "+TRIAL+" SET alpha=.99","DELETE FROM "+TRIAL,
                        "INSERT OR REPLACE INTO "+TRIAL+" SELECT * FROM "+TRIAL,
                        "UPDATE "+LEGACY+" SET global_index=999","DELETE FROM "+LEGACY}){
                    try{db.execSQL(sql);fail(sql);}
                    catch(RuntimeException e){assertTrue(e.toString(),e.toString().contains("R35_RECEIPT_IMMUTABLE"));}
                }
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                PromotionBookR35.ensure(db);
                tx(db,()->StoreR27.insertShadow(db,p,1,"CONTROLLED_EXPERIMENT",ABI,id,id,()->{
                    throw new AssertionError("must keep the initial calendar, not consult a new clock");
                }));
                assertEquals(receipt,PromotionLedgerR35.binding(db,id));
                assertEquals(1,value(db,"SELECT count(*) FROM "+TRIAL));
                db.execSQL("UPDATE r29_qual_calendar SET first_ordinal=first_ordinal+1");
                assertEquals("",PromotionLedgerR35.binding(db,id));
                reject("IDENTITY",()->add(db,p,1,ABI,id));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void overflowNeverWrapsAndWrongWriterNeverStarts(){
        try(var db=SQLiteDatabase.create(null)){
            prepare(db);var first=base(2);var other=base(3);
            reject("_TX",()->StoreR27.insertShadow(db,first,1,"CONTROLLED_EXPERIMENT",ABI,first.policyHash(),first.policyHash()));
            add(db,first,1,ABI,first.policyHash());
            db.execSQL("UPDATE r27_eprocess SET global_index=9223372036854775807");
            reject("EXHAUSTED",()->add(db,other,1,ABI,other.policyHash()));
            assertEquals(1,value(db,"SELECT count(*) FROM "+TRIAL));
            assertEquals(1,value(db,"SELECT count(*) FROM r29_qual_calendar"));
        }
    }
    @Test public void originalPairedScopeIsUnavailableWithWrongAlphaOrProgram()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var scope=PairedCalendarR24AndroidTest.historical(db);
            assertEquals(3,value(db,"SELECT count(*) FROM "+TRIAL));
            assertEquals(3,value(db,"SELECT count(DISTINCT global_index) FROM "+TRIAL));
            for(String id:scope.ids()){
                String prior=PromotionLedgerR35.binding(db,id);
                assertEquals(64,prior.length());
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE r27_eprocess SET alpha=.42 WHERE policy_hash=?",new Object[]{id});
                    assertEquals("",PromotionLedgerR35.binding(db,id));
                    assertNull(ControlRegistryR24.scope(db,scope.id));
                }finally{db.endTransaction();}
                assertNotNull(ControlRegistryR24.scope(db,scope.id));
                assertEquals(prior,PromotionLedgerR35.binding(db,id));
            }
        }
    }
}
