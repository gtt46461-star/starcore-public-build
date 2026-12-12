package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** One row for each audited origin, including missing ones. A scheduler
 * hold is evidence of the last examination, never a proof of success.
 * Only the existing R343 owner can create a successor. */
final class RecoveryLineageR24 {
    private RecoveryLineageR24(){}
    private static final String Q=ResearchTaskQueueR967.TABLE,R=TrainingRecoveryR343.TABLE;
    private static final String PREFIX="r343_recovery_hold_";
    private static final long COOLDOWN=60_000L;
    static String readHold(SQLiteDatabase db,String id){
        try(Cursor c=db.rawQuery("SELECT state_value FROM app_state WHERE state_key=?",new String[]{PREFIX+id})){
            return c.moveToFirst()&&!c.isNull(0)?c.getString(0):"";
        }
    }
    static long lastChecked(String s){
        int split=s.indexOf('|');
        if(split<1||split>19||split==s.length()-1)return 0;
        try{
            long when=Long.parseLong(s.substring(0,split));
            return when>0&&when<=Long.MAX_VALUE-COOLDOWN?when:0;
        }catch(NumberFormatException malformed){return 0;}
    }
    static boolean deferred(String s,long now){
        long since=lastChecked(s);
        return since>0&&now>=since&&now-since<COOLDOWN;
    }
    static boolean hold(SQLiteDatabase db,String id,String reason,long now){
        if(!db.inTransaction()||!TrainingRecoveryR343.holdKeysR24().contains(PREFIX+id)
                ||now<=0||now>Long.MAX_VALUE-COOLDOWN||reason==null||reason.isEmpty())
            throw new IllegalStateException("R24_RECOVERY_HOLD_OWNER");
        try(Cursor r=db.rawQuery("SELECT 1 FROM "+Q+" t WHERE t.task_id=? AND kind='TRAIN_CANDIDATE' AND status='FAILED_TERMINAL'"
                +" AND NOT EXISTS(SELECT 1 FROM "+R+" WHERE failed_task_id=t.task_id)",new String[]{id})){
            if(!r.moveToFirst())return false;
        }
        if(deferred(readHold(db,id),now))return false;
        // Exception messages may be supplied by a parser. Persist codes only.
        String safe=reason.matches("[A-Za-z0-9_:.| -]{1,192}")?reason:reason.split(":",2)[0];
        if(!safe.matches("[A-Za-z0-9_:.| -]{1,192}"))safe="RECOVERY_INPUT_OR_CONTRACT_REVIEW";
        String s=now+"|"+safe;
        db.execSQL("INSERT OR REPLACE INTO app_state(state_key,state_value,updated_at) VALUES(?,?,?)",
                new Object[]{PREFIX+id,s,now});
        if(!s.equals(readHold(db,id)))throw new IllegalStateException("R24_RECOVERY_HOLD_NOT_DURABLE");
        return true;
    }
    static Map<String,Object> inspect(SQLiteDatabase db,String[] origin){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("failed",origin[0]);out.put("candidate",origin[1]);out.put("protocol",origin[2]);
        out.put("input",origin[3]);out.put("action",origin[4]);out.put("successor",null);
        out.put("verifiedDevelopment",false);
        try{out.put("resolution",read(db,origin,out));}
        catch(IllegalArgumentException invalid){out.put("resolution","MALFORMED_RECOVERY_RECEIPT");}
        return out;
    }
    private static String read(SQLiteDatabase db,String[] k,Map<String,Object> out){
        String oldCursor,oldGeneration;
        try(Cursor t=db.rawQuery("SELECT candidate_id,stream_seq,input_hash,authority_ref,status,cursor,generation,last_error,kind"
                +" FROM "+Q+" WHERE task_id=?",new String[]{k[0]})){
            if(!t.moveToFirst())return "ORIGINAL_ABSENT";
            oldCursor=t.getString(5);oldGeneration=t.getString(6);
            out.put("oldCursor",oldCursor);out.put("oldGeneration",t.getLong(6));out.put("oldStatus",t.getString(4));
            for(int i=0;i<4;i++)if(!k[i+1].equals(t.getString(i)))return "ORIGINAL_IDENTITY_CONFLICT";
            if(!"FAILED_TERMINAL".equals(t.getString(4))||!TrainingRecoveryR343.REASON.equals(t.getString(7))
                    ||!"TRAIN_CANDIDATE".equals(t.getString(8)))return "ORIGINAL_NOT_INFRASTRUCTURE_FAILURE";
        }
        String hold=readHold(db,k[0]);long since=lastChecked(hold);
        if(since>0){
            out.put("lastChecked",since);
            String code=hold.substring(hold.indexOf('|')+1);
            out.put("lastHold",code.matches("[A-Za-z0-9_:.| -]{1,192}")?code:"OLDER_HOLD_REDACTED");
        }
        String successor;
        try(Cursor c=db.rawQuery("SELECT recovery_id,successor_task_id,candidate_id,protocol_hash,input_hash,ast_hash,action_id,"
                +"reason_hash,receipt_json,receipt_hash FROM "+R+" WHERE failed_task_id=?",new String[]{k[0]})){
            if(!c.moveToFirst()){
                if(since>0)out.put("recheckAfter",since+COOLDOWN);
                String blocker=TrainingRecoveryR343.reviewWithoutSuccessor(db,k);
                return blocker.isEmpty()?"AWAIT_ORIGINAL_SCAN":blocker;
            }
            successor=c.getString(1);
            String json=c.getString(8);
            if(!sha256("R343_INFRA_RECOVERY|"+k[0]+'|'+successor).equals(c.getString(0))
                    ||!k[1].equals(c.getString(2))||!k[2].equals(c.getString(3))||!k[3].equals(c.getString(4))
                    ||!k[4].equals(c.getString(6))||!sha256(TrainingRecoveryR343.REASON).equals(c.getString(7))
                    ||json==null||json.length()>8192||!sha256(json).equals(c.getString(9)))return "RECOVERY_RECEIPT_CONFLICT";
            String canonical=TrainingRecoveryR343.recoveryJson(k[0],successor,k[1],k[2],k[3],c.getString(5),oldCursor,oldGeneration);
            if(!canonical.equals(json))return "RECOVERY_SOURCE_CONFLICT";
            out.put("successor",successor);out.put("recoveryReceipt",c.getString(9));
        }
        String artifact,status;
        try(Cursor c=db.rawQuery("SELECT t.candidate_id,t.stream_seq,t.input_hash,t.authority_ref,t.target_issue,t.status,t.cursor,"
                +"t.generation,t.result_hash,t.available_at,t.attempt_count,t.last_error,coalesce(f.next_index,0),"
                +"(SELECT count(*) FROM research_training_feature_row_cp11 b WHERE b.task_id=t.task_id),"
                +"(SELECT count(*) FROM "+TrainingEvidenceR24.PAGE+" n WHERE n.task=t.task_id AND n.input_hash=t.input_hash)"
                +" FROM "+Q+" t LEFT JOIN research_training_feature_cursor_cp12 f ON f.task_id=t.task_id"
                +" AND f.protocol_hash=t.stream_seq AND f.input_hash=t.input_hash WHERE t.kind='TRAIN_CANDIDATE' AND t.task_id=?",
                new String[]{successor})){
            if(!c.moveToFirst())return "SUCCESSOR_NOT_PRESENT";
            for(int i=0;i<4;i++)if(!k[i+1].equals(c.getString(i)))return "SUCCESSOR_IDENTITY_CONFLICT";
            if(!successor.equals(ResearchTaskQueueR967.naturalKey("TRAIN_CANDIDATE",k[1],c.getString(4),k[2])))
                return "SUCCESSOR_KEY_CONFLICT";
            status=c.getString(5);artifact=c.getString(8);
            out.put("target",c.getString(4));out.put("state",status);out.put("cursor",c.getString(6));
            out.put("generation",c.getLong(7));out.put("availableAt",c.getLong(9));out.put("attempts",c.getInt(10));
            out.put("featureRows",c.getLong(13));out.put("numericPages",c.getLong(14));
            if(c.getString(11).matches("[A-Z0-9_]{1,96}"))out.put("waitReason",c.getString(11));
            if(c.getLong(12)!=c.getLong(13))return "FEATURE_CURSOR_CONFLICT";
        }
        if(!"COMPLETED".equals(status))return "SUCCESSOR_"+status;
        if(!artifact.matches("[a-f0-9]{64}"))return "NO_COMPLETED_ARTIFACT";
        Map<String,Object> check=FrozenCandidateAdapterR958.readLegacyFitR24(db,artifact,k[1],k[2],k[3]);
        if(!Boolean.TRUE.equals(check.get("verified")))return "DEVELOPMENT_READBACK_REJECTED";
        if(!artifact.equals(sha256("CP8_DEV_ARTIFACT|"+k[1]+'|'+k[2]+'|'+check.get("model")+'|'+check.get("receipt"))))
            return "DEVELOPMENT_IDENTITY_CONFLICT";
        out.put("verifiedDevelopment",true);out.put("artifact",artifact);out.put("model",check.get("model"));
        out.put("receipt",check.get("receipt"));out.put("optimizerSteps",check.get("optimizer_steps"));
        try(Cursor c=db.rawQuery("SELECT f.selected_steps,f.weights_changed,u.first_issue,u.applied_issue,u.record_hash"
                +" FROM "+TrainingEvidenceR24.FIT+" f LEFT JOIN "+TrainingEvidenceR24.USE+
                " u ON u.artifact=f.artifact AND u.model=f.model WHERE f.artifact=? AND f.protocol=? AND f.model=?"
                +" AND f.receipt=? AND f.candidate=? AND f.role='DEVELOPMENT'",
                new String[]{artifact,k[2],(String)check.get("model"),(String)check.get("receipt"),k[1]})){
            if(!c.moveToFirst())return "VERIFIED_DEVELOPMENT_ONLY";
            out.put("selectedSteps",c.isNull(0)?null:c.getLong(0));out.put("weightsChanged",c.getInt(1)!=0);
            out.put("frozenAtIssue",c.getString(2));out.put("firstUseIssue",c.getString(3));out.put("record",c.getString(4));
            return c.isNull(2)?"VERIFIED_DEVELOPMENT_ONLY":c.isNull(3)||c.isNull(4)?"FROZEN_WITHOUT_USAGE":"USAGE_RECORDED";
        }
    }
}
