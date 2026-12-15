package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;

/** A frozen calibration is a new identity. The structural ancestor (when
 * present) was chosen before confirmation, never after comparing outcomes.
 * Otherwise its own uncalibrated candidate is the mandatory comparator. */
final class Su1ParentClaimR24 {
    private Su1ParentClaimR24(){}
    private static final String ANCESTRY =
            " FROM su1_lineage l JOIN su1_strategy_version pv ON pv.strategy_id=l.parent_strategy_id"+
            " WHERE pv.strategy_role='CANDIDATE' AND l.child_strategy_id=";

    static String declared(SQLiteDatabase db,String child){
        String sql="SELECT coalesce(k.parent_id,a.source_strategy),EXISTS(SELECT 1"+ANCESTRY+"k.strategy_id)"+
                " FROM su1_runtime_program k LEFT JOIN su1_calibration_attempt a ON a.calibrated_strategy=k.strategy_id"+
                " WHERE k.strategy_id=? LIMIT 2";
        try(var c=db.rawQuery(sql,new String[]{child})){
            if(!c.moveToFirst())return "";
            String parent=c.getString(0);boolean required=c.getInt(1)==1;
            if(c.moveToNext())return "";
            if(parent==null)return required?"":null;
            if(child.equals(parent)||!required||!StrategyRepositorySU1.exists(db,
                    "SELECT 1"+ANCESTRY+"? AND l.parent_strategy_id=?",child,parent))return "";
            return parent;
        }
    }

    static final String CALENDAR =
            " pc.strategy_id=c.strategy_id AND pc.evidence_role='CONFIRM' AND pc.claim_kind='PARENT_CHILD'"+
            " AND pc.family_root_hash=c.family_root_hash AND pc.first_issue=c.first_issue"+
            " AND pc.planned_opportunities=c.planned_opportunities AND pc.registered_sequence=c.registered_sequence"+
            " AND pc.look_schedule_json=c.look_schedule_json AND pe.result_state='PASS'";
    // A previously unpaired baseline must neither be re-labelled nor
    // monopolise the issuer's LIMIT 1 while later trials have both proofs.
    static final String ELIGIBLE =
            " AND (NOT EXISTS(SELECT 1"+ANCESTRY+"c.strategy_id) OR EXISTS(SELECT 1 FROM su1_eval_cohort pc"+
            " JOIN su1_evidence_look pe ON pe.cohort_id=pc.cohort_id WHERE"+CALENDAR+
            " AND pc.parent_strategy_id=coalesce(k.parent_id,(SELECT source_strategy FROM su1_calibration_attempt"+
            " WHERE calibrated_strategy=c.strategy_id))))";

    static final class Claim {
        final String evidence,chain,metrics;
        Claim(String e,String c,String m){evidence=e;chain=c;metrics=m;}
    }
    static Claim resolve(SQLiteDatabase db,String child,String baseline,String family){
        String parent=declared(db,child);
        if("".equals(parent))return null;
        String sql=parent==null?"SELECT e.evidence_hash,e.source_chain_hash,e.metrics_json":
                "SELECT pe.evidence_hash,pe.source_chain_hash,pe.metrics_json";
        sql+=" FROM su1_eval_cohort c JOIN su1_evidence_look e ON e.cohort_id=c.cohort_id";
        if(parent!=null)sql+=" JOIN su1_eval_cohort pc ON pc.strategy_id=c.strategy_id"+
                " JOIN su1_evidence_look pe ON pe.cohort_id=pc.cohort_id";
        sql+=" WHERE c.strategy_id=? AND e.evidence_hash=? AND c.family_root_hash=?"+
                " AND c.claim_kind='VS_NULL_BASELINE' AND c.evidence_role='CONFIRM' AND e.result_state='PASS'";
        if(parent!=null)sql+=" AND"+CALENDAR+" AND pc.parent_strategy_id=?";
        String[] args=parent==null?new String[]{child,baseline,family}:new String[]{child,baseline,family,parent};
        try(var c=db.rawQuery(sql+" LIMIT 2",args)){
            if(!c.moveToFirst())return null;
            Claim claim=new Claim(c.getString(0),c.getString(1),c.getString(2));
            return c.moveToNext()?null:claim;
        }
    }
    static boolean bound(SQLiteDatabase db,String child,String baseline,String family,String evidence,String chain){
        Claim claim=resolve(db,child,baseline,family);
        return claim!=null&&claim.evidence.equals(evidence)&&claim.chain.equals(chain);
    }
}
