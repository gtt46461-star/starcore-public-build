package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;

/** One decision uses exactly T-registeredFirst+1 receipts. A lag or a hole
 * remains visible on the whole exposure calendar and conveys no authority. */
final class DecisionClockR24 {
    static final String KEY="decisionClockR24";
    static Map<String,Object> record(long first,long head,long through,long n){
        Map<String,Object> clock=new LinkedHashMap<>();
        clock.put("registeredFirst",first);
        clock.put("drawHead",head);
        clock.put("paidThrough",through);
        clock.put("decisionTarget",head==Long.MAX_VALUE?null:Long.valueOf(head+1));
        clock.put("consumed",n);
        clock.put("opportunities",first<=0||head<first?0L:head-first+1);
        return clock;
    }

    static boolean exact(Object original,long target,Map<?,?> binding){
        if(!(original instanceof Map)||binding==null||!"BOUND".equals(binding.get("state"))||
                !(binding.get("calendar") instanceof Map)||!(binding.get("eprocess") instanceof Map)||target<2)return false;
        var calendar=(Map<?,?>)binding.get("calendar");
        var paid=(Map<?,?>)binding.get("eprocess");
        if(!(calendar.get("first_ordinal") instanceof Long)||!(paid.get("n") instanceof Long)
                ||!(paid.get("last_ordinal") instanceof Long))return false;
        long first=(Long)calendar.get("first_ordinal"),head=target-1;
        long n=(Long)paid.get("n"),last=(Long)paid.get("last_ordinal");
        return first>0&&head>=first&&last==head&&n==head-first+1&&
                record(first,head,last,n).equals(original);
    }

    static final String TABLE="r27_first_selection_r24";
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(id INTEGER PRIMARY KEY,choice_id TEXT NOT NULL,"+
                "policy_hash TEXT NOT NULL,certificate_digest TEXT NOT NULL,source_revision INTEGER NOT NULL,"+
                "selection_fence INTEGER NOT NULL,decided_at INTEGER NOT NULL,decision TEXT NOT NULL,receipt TEXT NOT NULL)");
        ResearchDutyR24.protect(db,TABLE);
    }

    // This is a one-shot record of the original chooser. It is never a
    // substitute source for a model, certificate, authorization or freeze.
    static boolean locked(SQLiteDatabase db,long target){
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+TABLE+" WHERE id=?",new String[]{Long.toString(target)})){
            return c.moveToFirst();
        }
    }

    static String hash(long target,MainlineChoiceStoreR31.Choice choice,long decided,String decision){
        return FreezeReturnR24.hash("FIRST_SELECTION_1",target,choice.choiceId,choice.policyHash,
                choice.certificateDigest,choice.sourceRevision,choice.selectionFence,decided,decision);
    }

    static void seal(SQLiteDatabase db,long target,MainlineChoiceStoreR31.Choice choice,long at,String decision){
        if(!db.inTransaction()||choice.effectiveFromOrdinal!=target||at<=0)
            throw new IllegalStateException("R24_INVALID_FIRST_SELECTION");
        db.execSQL("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{target,choice.choiceId,
                choice.policyHash,choice.certificateDigest,choice.sourceRevision,choice.selectionFence,
                at,decision,hash(target,choice,at,decision)});
    }

    static boolean selected(SQLiteDatabase db,long target,MainlineChoiceStoreR31.Choice choice,long created){
        if(choice==null||choice.fallback()||choice.effectiveFromOrdinal!=target||!SchemaR27.tableExists(db,TABLE))return false;
        try(Cursor c=db.rawQuery("SELECT decided_at,decision,receipt FROM "+TABLE+
                " WHERE id=? AND choice_id=? AND policy_hash=? AND certificate_digest=? AND source_revision=? AND selection_fence=?",
                new String[]{Long.toString(target),choice.choiceId,choice.policyHash,choice.certificateDigest,
                        Long.toString(choice.sourceRevision),Long.toString(choice.selectionFence)})){
            return c.moveToFirst()&&created==c.getLong(0)&&"SELECTED".equals(c.getString(1))&&
                    hash(target,choice,created,"SELECTED").equals(c.getString(2));
        }
    }

    static String firstProblem(SQLiteDatabase db,String policy,long target,long deadline,long at){
        if(!MainlineChoiceStoreR31.ready(db)||!MainlineFreezeProofR31.ready(db))return "WAIT_MAINLINE_SCHEMA";
        if(at<=0||target<=1||deadline<=at||deadline-at<=LiveShadowsR27.FREEZE_MARGIN_MS)return "DECISION_WINDOW_CLOSED";
        String base=TargetIssueResolver.fromSequenceOrdinalSU1(target-1);
        String issue=TargetIssueResolver.fromSequenceOrdinalSU1(target);
        if(!TargetIssueResolver.exact(base,issue).valid||!LiveShadowsR27.sameDrawHead(db,base,deadline))return "DRAW_HEAD_CHANGED";
        try(Cursor c=db.rawQuery("SELECT 1 FROM draws WHERE issue=? LIMIT 1",new String[]{issue})){
            if(c.moveToFirst())return "TARGET_OBSERVED";
        }
        try(Cursor c=db.rawQuery("SELECT 1 FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=?",
                new String[]{policy,Long.toString(target)})){
            if(c.moveToFirst())return "ALREADY_FROZEN_NO_RETROACTIVE_GRANT";
        }
        return null;
    }

    private DecisionClockR24(){}
}
