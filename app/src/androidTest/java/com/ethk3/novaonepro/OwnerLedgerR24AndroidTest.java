package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Isolated relational counterexamples. No certificate, decision or authority
 * is issued in this fixture. The Android schema check separately uses DbStore. */
@RunWith(AndroidJUnit4.class)
public class OwnerLedgerR24AndroidTest {
    static final String ISSUE="202610210021",E="r974_exact_real_receipt",T=DbHelper.TABLE_TRADES,
            O=DbHelper.TABLE_R35_SHADOW_OBSERVATION,F="research_exact_probability_f05",
            S=V51Repository.SELECTED,A=V51Repository.AUTH,H=V51Repository.CHAMPION;
    static void row(SQLiteDatabase db,String table,String columns,Object... args){
        db.execSQL("CREATE TABLE "+table+"("+columns+")");
        db.execSQL("INSERT INTO "+table+" VALUES("+String.join(",",java.util.Collections.nCopies(args.length,"?"))+")",args);
    }
    static String wire(){
        String h=V51ChecksumEngine.sha256("controlled");
        return "V51AUTH|"+h+"|"+h+"|"+h+"|BET|NONE|1700000000000|"+h;
    }
    static void fixture(SQLiteDatabase db){
        String game=V51Repository.GAME_CODE,auth=wire();
        row(db,E,"target_issue,trade_id,candidate_id,model_hash,certificate_hash,proof_hash,recipe_hash,"+
                "action_hash,authorization_hash,committed_at",ISSUE,351,"candidate","model","cert","proof","recipe","action",auth,950);
        row(db,T,"_id,target_issue,position,n1,n2,n3,final_p,authorization_probability,action,stat_scope,"+
                "authorization_id,source_type,is_realtime_real",351,ISSUE,2,1,4,7,.42,.42,"BET","REAL_TRADE",auth,"REALTIME",1);
        row(db,F,"game_code,target_issue,trade_id,candidate_id,model_hash,certificate_hash,calibration_hash,"+
                "selection_hash,scope_policy_hash,selected_hit_p,proof_hash,action_hash,authorization_hash,captured_at,committed_at",
                game,ISSUE,351,"candidate","model","cert","cal","sel","scope",.42,"proof","action",auth,900,949);
        row(db,S,"game_code,target_issue,decision_id,position,n1,n2,n3,selected_hit_p,decision_action,reject_code,"+
                "contract_hash,authorization_hash,bundle_hash,record_hash",
                game,ISSUE,"decision",2,1,4,7,.42,"BET","NONE","contract",auth,"bundle","record");
        row(db,A,"game_code,target_issue,decision_id,contract_hash,authorization_hash,bundle_hash,record_hash,"+
                "artifact_bundle_hash,created_at",game,ISSUE,"decision","contract",auth,"bundle","record","baseline",949);
        row(db,O,"game_code,target_issue,base_issue,authorization_hash,contract_hash,bundle_hash,pre_draw_frozen,"+
                "decision_action,reject_code,commit_at,position,n1,n2,n3,selected_hit_p,record_hash,history_hash",
                game,ISSUE,"202610210020",auth,"contract","bundle",1,"BET","NONE",949,2,1,4,7,.42,"canonical","history");
        row(db,H,"target_issue,action_hash",ISSUE,"action");
    }
    static int count(SQLiteDatabase db){
        try(Cursor c=db.rawQuery(V51OwnerReceiptR24.READ,new String[]{V51Repository.GAME_CODE,ISSUE})){
            int count=0;while(c.moveToNext()){assertEquals(25,c.getColumnCount());count++;}
            return count;
        }
    }

    @Test public void onlyCoherentCanonicalRowsJoinAndRolledBackChangesDisappear(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);assertEquals(1,count(db));
            for(String mismatch:new String[]{A+" SET authorization_hash=replace(authorization_hash,'BET','ALT')",
                    A+" SET contract_hash='other'",A+" SET created_at=951",A+" SET record_hash='second'",
                    E+" SET action_hash='other'",E+" SET proof_hash='other'",E+" SET model_hash='model2'",
                    E+" SET certificate_hash='replaced'",E+" SET candidate_id='replaced'",E+" SET trade_id=352",
                    S+" SET position=4",S+" SET n1=8",S+" SET decision_action='HOLD'",
                    O+" SET n2=5",O+" SET bundle_hash='changed'",O+" SET pre_draw_frozen=0",
                    O+" SET decision_action='SHADOW'",O+" SET commit_at=953",O+" SET target_issue='202610210022'",
                    F+" SET selected_hit_p=.41",F+" SET authorization_hash='replaced'",F+" SET game_code='other'",
                    T+" SET authorization_probability=.43",T+" SET n3=6",T+" SET source_type='REPLAY'",
                    T+" SET is_realtime_real=0",T+" SET action='HOLD'",H+" SET action_hash='changed'"}){
                db.beginTransaction();
                try{db.execSQL("UPDATE "+mismatch);assertEquals(mismatch,0,count(db));}
                finally{db.endTransaction();}
                assertEquals(1,count(db));
            }
            db.execSQL("INSERT INTO "+E+" SELECT * FROM "+E);
            assertEquals(2,count(db));
        }
    }
}
