package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.RuntimeEventContractR952;
import com.ethk3.novaonepro.strategyv2.*;
import static com.ethk3.novaonepro.FrozenTradeR24.*;

/** Follow only the original target. Never substitute a newer, unrelated model,
 * a replay checkpoint, or a residual-monitor receipt for a learning step. */
final class ExposureFeedbackR24 {
    static boolean hash(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    static void follow(SQLiteDatabase db,ExposureRowsR24.Period r,FrozenTradeR24 t,ExposureResultR24 k,String terminal){
        try{
            try(Cursor c=db.rawQuery("SELECT t.draw_hash,x.seal FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t "+
                    "JOIN "+ExactOriginR24.TABLE+" x ON x.target_issue=t.target_issue WHERE t.target_issue=? AND t.settlement_hash=?"+
                    " AND t.status='COMPLETED'",new String[]{r.issue,terminal})){
                if(!c.moveToFirst()||!k.draw.equals(c.getString(0))||!k.origin.equals(c.getString(1))||c.moveToNext()){
                    r.conflict("DRAW_OR_ORIGIN_MISMATCH");r.submitted=false;r.hit=-1;r.pnl=0;return;
                }
            }
            if(!DeploymentR24.table(db,"r31_feedback_event")||!DeploymentR24.table(db,"r31_feedback_receipt")){
                r.feedback="FEEDBACK_BOOK_MISSING";
            }else{
                r.feedback=RuntimeSchemaR26.residualReceiptR24(db,r.issue,k.draw,t.record,k.hit);
            }
            switch(t.route){
                case R958:r.next=learner(db,t,k,terminal);break;
                case SU2:r.next=league(db,t,k);break;
                case R31_R27:r.next=registered(db,t,k);break;
                case SU1:r.next=strategy(db,t,k);break;
                default:r.next="UNKNOWN_SOURCE";
            }
        }catch(IllegalArgumentException|ClassCastException malformed){
            if(r.feedback.isEmpty())r.feedback="ORIGINAL_FEEDBACK_MALFORMED";
            r.next="RESEARCH_STEP_UNVERIFIED";
        }
    }

    private static String league(SQLiteDatabase db,FrozenTradeR24 t,ExposureResultR24 k){
        if(!DeploymentR24.table(db,"r31_feedback_event")||!DeploymentR24.table(db,"r31_feedback_receipt")||
                !DeploymentR24.table(db,"r26_checkpoint_artifact")||!DeploymentR24.table(db,"r26_consumption"))return "CHECKPOINT_BOOK_MISSING";
        String key=t.candidate.substring(CertificateSU2.PREFIX.length());
        try(Cursor c=db.rawQuery("SELECT a.artifact_hash,a.parent_hash,a.checkpoint_hash FROM r31_feedback_event e "+
                "JOIN r31_feedback_receipt r ON r.event_id=e.event_id AND r.source_hash=e.source_hash "+
                "JOIN r26_consumption m ON m.event_id=e.legacy_event_id AND m.policy_hash=r.policy_hash AND m.scope=r.scope "+
                "AND m.checkpoint_hash=r.checkpoint_hash JOIN r26_checkpoint_artifact a ON a.checkpoint_hash=m.checkpoint_hash "+
                "AND a.trained_through=e.issue_ordinal AND a.policy_hash=m.policy_hash AND a.source_hash=e.source_hash "+
                "AND a.artifact_hash=r.artifact_hash WHERE e.kind='DRAW_LABEL_REVEALED' AND e.issue=? AND e.source_hash=? "+
                "AND e.issue_ordinal=? AND r.policy_hash=? AND r.scope='REVEALED_LIVE_LABEL' "+
                "AND r.consumer_version=r.policy_hash||'|R26_CHECKPOINT_RECEIPT_V1' LIMIT 2",
                new String[]{t.target,k.draw,Long.toString(t.seq),key})){
            if(!c.moveToFirst())return "WAITING_SAME_POLICY_CHECKPOINT";
            String id=c.getString(0);
            return hash(id)&&hash(c.getString(2))&&!c.getString(2).equals(c.getString(1))&&!c.moveToNext()?id:"AMBIGUOUS_CHECKPOINT";
        }
    }

    private static String learner(SQLiteDatabase db,FrozenTradeR24 t,ExposureResultR24 k,String terminal){
        if(!DeploymentR24.table(db,"r952_artifact"))return "MODEL_BOOK_MISSING";
        try(Cursor c=db.rawQuery("SELECT f.learner_id,o.delivery_hash,o.label_hash,o.state,a.parent_hash,a.artifact_hash,"+
                "a.payload_hash,a.model_payload,a.numeric_updates FROM r958_frozen_candidate f "+
                "JOIN r952_research_outbox o ON o.candidate_id=f.learner_id AND o.target_issue=? AND o.settlement_hash=? "+
                "JOIN r952_candidate_predraw p ON p.target_issue=o.target_issue AND p.candidate_id=o.candidate_id "+
                "AND p.settled=1 AND p.proof_error='' AND p.label_hash=o.label_hash AND p.settlement_hash=o.settlement_hash "+
                "LEFT JOIN r952_artifact a ON a.delivery_hash=o.delivery_hash AND a.candidate_id=o.candidate_id "+
                "AND a.target_issue=o.target_issue WHERE f.candidate_id=? AND f.model_hash=? LIMIT 2",
                new String[]{t.target,terminal,t.candidate,t.model})){
            if(!c.moveToFirst())return "NO_LINKED_SAME_TARGET_LEARNER";
            if(!"COMPLETED".equals(c.getString(3)))return "RESEARCH_DELIVERY_PENDING";
            String learner=c.getString(0),delivery=c.getString(1),label=c.getString(2),artifact=c.getString(5);
            if(!hash(artifact)||!hash(label)||c.isNull(7)||c.getLong(8)<=0||
                    !RuntimeEventContractR952.deliveryHash(t.target,learner,terminal,label).equals(delivery)||
                    !V51ChecksumEngine.sha256(c.getString(7)).equals(c.getString(6))||
                    !artifact.equals(V51ChecksumEngine.sha256("R958_ARTIFACT|"+learner+'|'+c.getString(4)+'|'+t.target+'|'+
                            delivery+'|'+c.getString(6)))||c.moveToNext())return "ARTIFACT_OR_INPUT_CONFLICT";
            return artifact;
        }
    }

    private static String registered(SQLiteDatabase db,FrozenTradeR24 t,ExposureResultR24 k){
        if(!DeploymentR24.table(db,"r27_live_frozen"))return "FUTURE_BOOK_MISSING";
        try(Cursor c=db.rawQuery("SELECT f.hit,f.act,f.position,f.n1,f.n2,f.n3,e.last_ordinal FROM r27_live_frozen f "+
                "LEFT JOIN r27_eprocess e ON e.policy_hash=f.policy_hash WHERE f.policy_hash=? AND f.target_issue=? AND f.target_ordinal=?",
                new String[]{t.structure,t.target,Long.toString(t.seq)})){
            if(!c.moveToFirst()||c.getInt(0)<0)return "WAITING_QUALIFICATION_LABEL";
            if(c.getInt(0)!=k.hit||c.getInt(1)!=1||c.getInt(2)!=t.position||c.getInt(3)!=t.n1||
                    c.getInt(4)!=t.n2||c.getInt(5)!=t.n3)return "QUALIFICATION_LABEL_CONFLICT";
            if(c.getLong(6)<t.seq)return "WAITING_PAID_QUALIFICATION_PREFIX";
        }
        if(DeploymentR24.table(db,"r27_calibration_version_r24")){
            try(Cursor c=db.rawQuery("SELECT input_hash,output_hash,originals FROM r27_calibration_version_r24 "+
                    "WHERE experiment_id=? AND published_at>=? ORDER BY published_at LIMIT 2",
                    new String[]{t.structure,Long.toString(k.settled)})){
                while(c.moveToNext()){
                    String raw=c.getString(2);
                    if(!HashingSU1.text(raw).equals(c.getString(0))||!hash(c.getString(1)))return "VERSION_SOURCE_CONFLICT";
                    var data=(java.util.Map<?,?>)JsonR27.parse(raw);
                    if(t.structure.equals(data.get("policy"))&&data.get("through") instanceof Number&&
                            ((Number)data.get("through")).longValue()==t.seq)
                        return "VALIDATION_VERSION:"+c.getString(1);
                }
            }
        }
        return "PAID_PREFIX_NO_NEW_VERSION";
    }
    private static String strategy(SQLiteDatabase db,FrozenTradeR24 t,ExposureResultR24 k){
        if(!DeploymentR24.table(db,"su1_settlement"))return "STRATEGY_BOOK_MISSING";
        String prediction=text(child(t.facts,"prediction"),"prediction_id");
        try(Cursor c=db.rawQuery("SELECT s.actual,s.hit,s.label_hash,s.settlement_id,s.canonical_draw_hash,s.legacy_settlement_hash,"+
                "d.open_time,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10 FROM su1_settlement s "+
                "JOIN draws d ON d.issue=CAST(s.target_issue AS TEXT) WHERE s.prediction_id=? AND s.target_issue=?",
                new String[]{prediction,t.target})){
            if(!c.moveToFirst())return "WAITING_SU1_SETTLEMENT";
            StringBuilder source=new StringBuilder("SU1_CANONICAL_DRAW_V1|").append(t.target).append('|').append(c.getLong(6));
            for(int i=7;i<=16;i++)source.append('|').append(c.getInt(i));
            String blob=HashingSU1.text(source.toString());
            String label=HashingSU1.fields("SU1_LABEL_V1",prediction,blob,c.getString(5),String.valueOf(k.actual));
            if(k.actual!=c.getInt(0)||k.hit!=c.getInt(1)||!label.equals(c.getString(2))||!blob.equals(c.getString(4))||
                    !HashingSU1.fields("SU1_SETTLEMENT_V1",label).equals(c.getString(3)))return "SU1_LABEL_CONFLICT";
            return "SU1_LABEL_NO_LINKED_SUCCESSOR";
        }
    }
    private ExposureFeedbackR24(){}
}
