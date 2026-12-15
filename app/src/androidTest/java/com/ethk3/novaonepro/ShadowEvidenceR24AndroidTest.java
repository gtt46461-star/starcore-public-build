package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.LegacyHandoffR24AndroidTest.*;

/** Manufactured inputs for production reader controls, never quality data. */
@RunWith(AndroidJUnit4.class)
public final class ShadowEvidenceR24AndroidTest {
    static final String H=DbHelper.TABLE_R35_SHADOW_OBSERVATION,L=DbHelper.TABLE_R35_OOS_LABEL,
            V=V51Repository.SELECTED,A=V51Repository.AUTH,D=DrawDependencyInputCP12.SOURCE;
    static void schema(SQLiteDatabase db){
        db.beginTransaction();
        try{setup(db);db.setTransactionSuccessful();}finally{db.endTransaction();}
        db.execSQL("ALTER TABLE "+CORE+" ADD draw_issue");
        db.execSQL("ALTER TABLE "+CORE+" ADD completed_at");
        db.execSQL("CREATE TABLE "+D+"(issue TEXT PRIMARY KEY,dirty,open_time,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,first_seen_at,draw_hash_v2)");
        db.execSQL("CREATE TABLE trades(target_issue,action,stat_scope)");
        db.execSQL("CREATE TABLE "+H+"(target_issue TEXT PRIMARY KEY,base_issue,commit_at,deadline_at,settled,predictability,"+
                "position,n1,n2,n3,record_hash,snapshot_hash,history_hash,action_space_hash,runtime_version,bundle_hash,contract_hash,"+
                "authorization_hash,game_code,decision_action,lane,reject_code,model_proven,selected_hit_p,history_max_issue,"+
                "pre_draw_frozen,request_at,settlement_hash,hit_label,actual_number,settled_at)");
        db.execSQL("CREATE TABLE "+A+"(target_issue,artifact_bundle_hash,cohort_id,probability_owner,rank_owner,decision_id,"+
                "record_hash,game_code,bundle_hash,contract_hash,authorization_hash)");
        db.execSQL("CREATE TABLE "+V+"(target_issue TEXT PRIMARY KEY,domain_id,record_hash,game_code,lane,decision_action,reject_code,"+
                "selected_hit_p,predictability,position,n1,n2,n3,contract_hash,bundle_hash,authorization_hash,decision_id,settled,settlement_hash,result)");
        db.execSQL("CREATE TABLE "+L+"(target_issue TEXT PRIMARY KEY,settled_at,provenance_hash,record_hash,game_code,selected_hit_p,brier,"+
                "prediction_created_at,base_issue,strict_oos,pre_draw_frozen,position,n1,n2,n3,actual_number,hit_label,draw_open_time)");
    }
    static void put(SQLiteDatabase db,int i,double rank,boolean paid,boolean hit){
        String target=issue(i),base=issue(i-1);
        long opened=1767225600000L+60000L*i,seen=opened+11,committed=opened-5000,end=opened+40;
        String frozen=hash("f"+target),snapshot=hash("body"+target),space=hash("space"+target),history=hash("past"+target);
        String game=V51Repository.GAME_CODE,artifact=hash("model"),contract=hash("contract"+target),bundle=hash("bundle"+target);
        String selected=hash("R36_SNAPSHOT|"+target+'|'+history+'|'+bundle+'|'+contract+'|'+space);
        String id=hash("V51_DECISION|"+target+'|'+contract+'|'+artifact);
        String auth="V51AUTH|"+id+'|'+contract+'|'+hash("compiled")+
                "|SHADOW|MODEL_NOT_PROVEN|"+(committed-1)+'|'+hash("test-only");
        String draw=hash("R815_DRAW_V2|"+target+"|1|2|3|4|5|6|7|8|9|10");
        String proof=hash("R36_OOS_PROVENANCE|"+frozen+'|'+snapshot+'|'+space+'|'+history+'|'+draw+'|'+seen);
        int position=hit?1:6,result=hit?1:0;
        String terminal=hash("terminal"+target),label=paid?hash(proof+'|'+position+'|'+result):"";
        db.execSQL("INSERT INTO "+H+" VALUES(?,?,?,?,?,?,?,1,2,3,?,?,?,?,'revA',?,?,?,?,'SHADOW','SHADOW',"+
                "'MODEL_NOT_PROVEN',0,-1,?,1,?,?,?,?,?)",new Object[]{target,base,committed,opened-3000,paid?1:0,rank,
                position,frozen,snapshot,history,space,bundle,contract,auth,game,base,committed-30,label,
                paid?result:-1,paid?position:-1,paid?end:0});
        db.execSQL("INSERT INTO "+A+" VALUES(?,?,'cohort','ownerP','ownerRank',?,?,?,?,?,?)",
                new Object[]{target,artifact,id,selected,game,bundle,contract,auth});
        db.execSQL("INSERT INTO "+V+" VALUES(?,'domain',?,?,'SHADOW','SHADOW','MODEL_NOT_PROVEN',-1,?,?,1,2,3,?,?,?,?,?,?,?)",
                new Object[]{target,selected,game,rank,position,contract,bundle,auth,id,paid?1:0,label,paid?(hit?"HIT":"MISS"):""});
        if(!paid)return;
        db.execSQL("INSERT INTO "+D+" VALUES(?,0,?,1,2,3,4,5,6,7,8,9,10,?,?)",new Object[]{target,opened,seen,draw});
        db.execSQL("INSERT INTO "+L+" VALUES(?,?,?,?,?,-1,-1,?,?,1,1,?,1,2,3,?,?,?)",
                new Object[]{target,end,proof,label,game,committed,base,position,position,result,opened});
        var receipt=new IssueClosureContractR906.Receipt(target,draw,frozen,label,terminal,
                IssueClosureContractR906.Eligibility.ELIGIBLE_PREDRAW,IssueClosureContractR906.CoreStatus.COMPLETED,
                position,result,end+3);
        db.execSQL("INSERT INTO "+CORE+" VALUES(?,'COMPLETED',?,?,?,?)",new Object[]{target,draw,terminal,target,end+2});
        db.execSQL("INSERT INTO "+MIRROR+" VALUES(?,?,?,'COMPLETED',?,?,'ELIGIBLE_PREDRAW','COMPLETED',?,?,?,?)",
                new Object[]{target,draw,terminal,frozen,label,position,result,end+3,receipt.recordHash});
    }
    @Test public void retainMissPendingAndSplitProgramVersions(){
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            put(db,1,.7,true,false);put(db,1441,.8,true,true);put(db,1442,.7,true,false);put(db,1443,.9,false,true);
            var x=ShadowEvidenceR24.read(db,null);
            assertEquals(x.gaps.toString(),4,x.accepted);assertEquals(2,x.studies.size());
            var view=AssetDirectoryR24.load(db,AssetDirectoryR24.SHADOW,"",new CancellationSignal());
            assertTrue(view.summary.contains("4 / 4"));
            assertTrue(view.cards.stream().anyMatch(row->row.title.contains("1/2 · 50.00%")));
            assertTrue(view.cards.stream().anyMatch(row->row.detail.contains("当日待结 1")));
            var study=x.studies.get(1);
            assertEquals(3,study.high.n);assertEquals(2,study.high.paid);assertEquals(1,study.high.hits);
            assertEquals(.5,study.high.rate(),1e-14);assertNull(study.details().get("brier"));
            db.execSQL("UPDATE "+H+" SET runtime_version='revB' WHERE target_issue=?",new Object[]{issue(1441)});
            db.execSQL("UPDATE "+V+" SET domain_id='' WHERE target_issue=?",new Object[]{issue(1442)});
            var y=ShadowEvidenceR24.read(db,null);
            assertEquals(3,y.studies.size());assertEquals(1,y.unknown);
            assertTrue(y.studies.get(0).archive());assertEquals(1,y.studies.get(0).all.hits);
            assertEquals(0,y.studies.get(1).all.hits+y.studies.get(2).all.hits);
        }
    }
    @Test public void everyOwnerMismatchIsADisclosedGap(){
        try(var db=SQLiteDatabase.create(null)){
            schema(db);put(db,9,.95,true,false);
            assertEquals(1,ShadowEvidenceR24.read(db,null).accepted);
            for(String sql:new String[]{
                    "UPDATE "+V+" SET predictability=.1","UPDATE "+H+" SET model_proven=1",
                    "UPDATE "+A+" SET artifact_bundle_hash=hex(randomblob(32))","UPDATE "+A+" SET decision_id='x'",
                    "UPDATE "+D+" SET n1=n2","UPDATE "+D+" SET first_seen_at=first_seen_at+1",
                    "UPDATE "+H+" SET deadline_at=commit_at","UPDATE "+H+" SET selected_hit_p=.30",
                    "UPDATE "+L+" SET hit_label=1","UPDATE "+CORE+" SET settlement_hash='same'",
                    "UPDATE "+MIRROR+" SET actual_number=3","UPDATE "+H+" SET settled=0",
                    "INSERT INTO trades SELECT target_issue,'BET','REAL_TRADE' FROM "+H}){
                db.beginTransaction();
                try{
                    db.execSQL(sql);
                    var x=ShadowEvidenceR24.read(db,null);
                    assertEquals(sql,0,x.accepted);assertEquals(1,x.attempted);assertEquals(1,x.excluded.size());
                    assertTrue(x.studies.isEmpty());
                }finally{db.endTransaction();}
            }
            var stop=new CancellationSignal();stop.cancel();
            assertThrows(android.os.OperationCanceledException.class,()->ShadowEvidenceR24.read(db,stop));
        }
    }
    @Test public void repeatedOriginalMustNotIncreaseDenominator(){
        try(var db=SQLiteDatabase.create(null)){
            schema(db);put(db,1,.7,true,true);
            db.execSQL("INSERT INTO "+A+" SELECT * FROM "+A);
            assertThrows(IllegalArgumentException.class,()->ShadowEvidenceR24.read(db,null));
        }
    }
}
