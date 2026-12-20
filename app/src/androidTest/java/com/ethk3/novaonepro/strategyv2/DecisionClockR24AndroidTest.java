package com.ethk3.novaonepro.strategyv2;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;

/** The selection receipt cannot by itself manufacture a live certificate. */
@RunWith(AndroidJUnit4.class)
public final class DecisionClockR24AndroidTest {
    static void install(SQLiteDatabase db){
        tx(db,()->{
            for(String ddl:SchemaR27.DDL)db.execSQL(ddl);
            MainlineChoiceStoreR31.ensureSchemaR31(db);
            DecisionClockR24.ensure(db);
        });
    }
    static MainlineChoiceStoreR31.Choice record(SQLiteDatabase db,long target,long fence,long now){
        var c=MainlineChoiceStoreR31.appendChoice(db,ID,ID,"gate",StatsR27.sha256("cert"+target),
                StatsR27.sha256("model"),9,target,fence,now);
        DecisionClockR24.seal(db,target,c,now,"SELECTED");
        return c;
    }
    @Test public void rollbackRetryRevocationAndNextPeriodUseDistinctReceipts(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            install(db);
            db.beginTransaction();
            try{
                record(db,ORD,33,AT);
                assertTrue(DecisionClockR24.locked(db,ORD));
            }finally{db.endTransaction();}
            assertFalse(DecisionClockR24.locked(db,ORD));
            assertNull(MainlineChoiceStoreR31.current(db));
            tx(db,()->record(db,ORD,34,AT+10));
            var c=MainlineChoiceStoreR31.current(db);
            assertTrue(DecisionClockR24.selected(db,ORD,c,AT+10));
            assertFalse(DecisionClockR24.selected(db,ORD+1,c,AT+10));
            assertFalse(DecisionClockR24.selected(db,ORD,c,AT));
            assertThrows(RuntimeException.class,()->tx(db,()->record(db,ORD,34,AT+10)));
            assertEquals(1,value(db,"SELECT count(*) FROM "+DecisionClockR24.TABLE));
            tx(db,()->MainlineChoiceStoreR31.revoke(db,c.choiceId,"TEST_REVOKED",10,AT+20));
            assertNull(MainlineChoiceStoreR31.current(db));
            install(db);
            assertTrue(DecisionClockR24.locked(db,ORD));
            assertThrows(RuntimeException.class,()->tx(db,()->record(db,ORD,35,AT+30)));
            assertNull(MainlineChoiceStoreR31.current(db));
            tx(db,()->record(db,ORD+1,36,AT+60000));
            assertEquals(2,value(db,"SELECT count(*) FROM "+DecisionClockR24.TABLE));
            assertTrue(DecisionClockR24.selected(db,ORD+1,MainlineChoiceStoreR31.current(db),AT+60000));
            assertNull(MainlineFreezeProofR31.read(db,ORD+1,AT+60000));
        }
    }
    @Test public void aFallbackCannotBeReopenedByAnotherNotification(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            install(db);
            tx(db,()->{
                var c=MainlineChoiceStoreR31.appendChoice(db,null,null,"gate","","",9,ORD,31,AT);
                DecisionClockR24.seal(db,ORD,c,AT,"NO_CURRENT_CERTIFICATE");
            });
            var c=MainlineChoiceStoreR31.current(db);
            assertTrue(c.fallback());
            assertTrue(DecisionClockR24.locked(db,ORD));
            assertFalse(DecisionClockR24.selected(db,ORD,c,AT));
            assertThrows(RuntimeException.class,()->tx(db,()->record(db,ORD,32,AT+1)));
            assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM "+DecisionClockR24.TABLE));
            assertThrows(RuntimeException.class,()->db.execSQL("UPDATE "+DecisionClockR24.TABLE+" SET decision='SELECTED'"));
            assertEquals(1,value(db,"SELECT count(*) FROM "+DecisionClockR24.TABLE));
            assertTrue(MainlineChoiceStoreR31.current(db).fallback());
            assertEquals(c.choiceId,MainlineChoiceStoreR31.current(db).choiceId);
        }
    }
    @Test public void eachNewDrawRetainsOnlyTheSealedIdentityForFreshComparison(){
        for(String mode:new String[]{"normal","withdrawn","expired","unsealed","otherContract"}){
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                install(db);
                assertNull(StablePoolR24.previousSelection(db,ORD,10,AT));
                tx(db,()->{
                    String gate=CertificateGateR27.GATE_VERSION+"|"+CertificateGateR27.contract().get("contractHash");
                    var c=MainlineChoiceStoreR31.appendChoice(db,ID,ID,"otherContract".equals(mode)?"legacy":gate,
                            StatsR27.sha256("cert"),StatsR27.sha256("model"),9,ORD,34,AT);
                    if(!"unsealed".equals(mode))DecisionClockR24.seal(db,ORD,c,AT,"SELECTED");
                });
                assertNull(StablePoolR24.previousSelection(db,ORD-1,10,AT+1));
                assertNull(StablePoolR24.previousSelection(db,ORD,9,AT+1));
                assertNull(StablePoolR24.previousSelection(db,ORD,10,AT-1));
                assertNull(StablePoolR24.previousSelection(db,ORD+1,10,AT+1));
                if("normal".equals(mode))assertEquals(ID,StablePoolR24.previousSelection(db,ORD,10,AT+1));
                tx(db,()->{
                    if("withdrawn".equals(mode))
                        MainlineChoiceStoreR31.revoke(db,MainlineChoiceStoreR31.current(db).choiceId,"MANUAL",10,AT+2);
                    else MainlineChoiceStoreR31.reconcileRevocationR31(db,"expired".equals(mode)?9:10,AT+2);
                });
                assertEquals("normal".equals(mode)?ID:null,StablePoolR24.previousSelection(db,ORD,10,AT+2));
                assertNull(StablePoolR24.previousSelection(db,ORD,11,AT+2));
                assertNull(MainlineChoiceStoreR31.effectiveChoice(db,AT+3));
                assertNull(MainlineChoiceStoreR31.current(db));
                assertEquals(0,value(db,"SELECT count(*) FROM r27_certificate"));
                assertNull(new StablePoolR24(ORD,StablePoolR24.previousSelection(db,ORD,10,AT+3))
                        .decide(java.util.Collections.emptyList()).choice);
            }
        }
    }
}
