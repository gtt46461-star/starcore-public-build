package com.ethk3.novaonepro;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ArbitrationR24AndroidTest {
    private static final String TARGET="202610010010",W="R958-F-tests",C=V51ChecksumEngine.sha256("test"),R="r974_prediction_rejection";
    static SQLiteDatabase sample(boolean winner){
        SQLiteDatabase db=SQLiteDatabase.create(null);
        return populate(db,winner);
    }
    static SQLiteDatabase populate(SQLiteDatabase db,boolean winner){
        SelectionReceiptR24.ensure(db);RealConsentR24.ensure(db);CertificateOriginR24.ensure(db);
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
        db.execSQL("CREATE TABLE trades(_id,target_issue,action,stat_scope,contract_status,is_realtime_real)");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+
                "(target_issue,decision_action,reject_code,pre_draw_frozen,settled,hit_label)");
        db.execSQL("CREATE TABLE "+UnifiedResearchChoiceR932.TABLE+
                "(target_issue TEXT PRIMARY KEY,bundle_hash,consumer,candidate_id,certificate_hash,roster_hash,frozen_at)");
        db.execSQL("CREATE TABLE "+R+"(target_issue,candidate_id,certificate_hash,reason,recorded_at,"+
                "PRIMARY KEY(target_issue,candidate_id,certificate_hash))");
        long at=System.currentTimeMillis()-1000;
        var f=new SelectionReceiptR24(TARGET,C,at);
        String id=winner?W:"",cert=winner?C:"",consumer=winner?RealConsentR24.INVENTED:"";
        var failures=new ArrayList<String[]>();
        failures.add(new String[]{"R958-F-a",C,"OUTSIDE_STATIC_DOMAIN_OR_RUN"});
        if(winner){
            failures.add(new String[]{"R958-F-b",C,ArbitrationR24.LATER});
            failures.add(new String[]{"ROUTE_ONLY_SU1","",ArbitrationR24.LATER});
        }
        var plan=new ArbitrationR24.Plan(C,failures);
        long frozen=System.currentTimeMillis()+1;
        db.beginTransaction();
        try{
            for(String[] row:failures)db.execSQL("INSERT INTO "+R+" VALUES(?,?,?,?,?)",
                    new Object[]{TARGET,row[0],row[1],row[2],frozen});
            db.execSQL("INSERT INTO "+UnifiedResearchChoiceR932.TABLE+" VALUES(?,?,?,?,?,?,?)",
                    new Object[]{TARGET,C,consumer,id,cert,plan.roster,frozen});
            plan.insert(db,TARGET);f.freeze(db,id,cert,plan.roster,frozen);
            RealConsentR24.freeze(db,new RealConsentR24.State(RealConsentR24.OFF),TARGET,C,consumer,id,cert,plan.roster,at,frozen);
            db.execSQL("INSERT INTO "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" VALUES(?,'SHADOW','MODEL_NOT_PROVEN',1,1,1)",new Object[]{TARGET});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        return db;
    }
    static ArbitrationR24 review(SQLiteDatabase db){return ArbitrationR24.read(db,TARGET,System.currentTimeMillis()+10,null);}
    @Test public void originalSelectionUnderDisabledScopeCannotBePresentedAsReal(){
        try(var db=sample(true)){
            var x=review(db);
            assertEquals(4,x.events.size());assertEquals(W,x.winner);
            assertEquals(RealConsentR24.OFF,x.consent);assertEquals(0,x.generation);
            assertEquals("SHADOW|MODEL_NOT_PROVEN",x.ledger);
            assertNull(x.net);assertNull(x.details().get("formalHit"));
            assertEquals(-1,x.trade);assertEquals("VERIFIED",x.original);
            assertEquals("SELECTED",x.events.get(0).disposition);
            assertEquals("REJECTED",x.events.get(1).disposition);
            assertEquals("NOT_PREFLIGHTED",x.events.get(2).disposition);
            assertEquals("ROUTE",x.events.get(3).disposition);
            assertEquals(x.details(),review(db).details());
            var list=AssetDirectoryR24.load(db,AssetDirectoryR24.POOL,"",new android.os.CancellationSignal());
            assertEquals(TARGET,list.issue);assertEquals("",list.earlier);assertEquals("",list.later);
            assertEquals(5,list.cards.size());assertTrue(list.cards.get(0).title.contains("用户关闭"));
            assertTrue(list.cards.get(3).title.contains("未预检"));
            assertFalse(list.summary.contains("正式已结"));assertFalse(list.summary.contains("盈亏"));
        }
    }
    @Test public void noWinnerAndChangingOrDeletingALoserAreDistinct(){
        try(var db=sample(false)){
            var x=review(db);assertEquals("",x.winner);assertEquals(-1,x.generation);assertEquals(1,x.events.size());
            assertTrue(AssetDirectoryR24.load(db,AssetDirectoryR24.POOL,TARGET,
                    new android.os.CancellationSignal()).summary.contains("无胜出项"));
            db.execSQL("DELETE FROM "+R);
            assertThrows(IllegalArgumentException.class,()->AssetDirectoryR24.load(db,AssetDirectoryR24.POOL,
                    TARGET,new android.os.CancellationSignal()));
            assertThrows(IllegalArgumentException.class,()->review(db));
        }
        try(var db=sample(true)){
            db.execSQL("UPDATE "+R+" SET reason='SUBSTITUTED' WHERE candidate_id='R958-F-b'");
            assertThrows(IllegalArgumentException.class,()->review(db));
        }
    }
    @Test public void replacingOpeningGenerationOrTradeBreaksReadback(){
        try(var db=sample(true)){
            assertThrows(RuntimeException.class,()->db.execSQL("UPDATE "+ArbitrationR24.TABLE+" SET events=1"));
            db.execSQL("DROP TRIGGER r24_selection_no_update");
            db.execSQL("UPDATE "+RealConsentR24.TABLE+" SET generation=4");
            assertThrows(IllegalArgumentException.class,()->review(db));
        }
        try(var db=sample(true)){
            db.execSQL("UPDATE "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" SET decision_action='BET'");
            assertThrows(IllegalArgumentException.class,()->review(db));
        }
        try(var db=sample(true)){
            db.execSQL("UPDATE "+UnifiedResearchChoiceR932.TABLE+" SET roster_hash='new'");
            assertThrows(IllegalArgumentException.class,()->review(db));
        }
    }
}
