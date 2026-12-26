package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ResearchEvaluationRunR967;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.Map;
import static com.ethk3.novaonepro.r952.OnlineStreamR24.*;

/** Start only a newly refitted, published development version. A pre-upgrade
 * artifact supplies lineage, never a guessed optimizer or retroactive frame. */
final class OnlineRestartR35 {
    private OnlineRestartR35(){}
    private static final String ORIGIN=" FROM r952_artifact a JOIN r952_candidate c ON c.candidate_id=a.candidate_id"
            +" JOIN "+ResearchEvaluationRunR967.EVAL+" e ON e.learner_id=a.candidate_id AND e.source_artifact=a.artifact_hash"
            +" AND e.model_hash=a.payload_hash LEFT JOIN "+BASE+" b ON b.artifact=a.artifact_hash"
            +" LEFT JOIN "+TrainingEvidenceR24.FIT+" f ON f.artifact=a.artifact_hash";
    private static final String ORIGINAL=" a.training_kind='DEVELOPMENT_AST3'";
    private static final String RUNNING="EXISTS(SELECT 1 FROM "+BASE+" z JOIN "+HEAD+" h ON z.stream=h.stream"
            +" WHERE z.candidate=a.candidate_id)";
    private static final String BLOCKED="c.state IN('QUARANTINED','QUALITY_PRUNED','RESOURCE_RETIRED')";
    private static final String WINDOW="b.mode='WINDOW_ONLY' AND b.candidate=a.candidate_id AND b.ast=c.structural_hash"
            +" AND b.model_hash=e.model_hash AND b.validation_last=e.trained_until_issue";
    static boolean needs(SQLiteDatabase db,String candidate,String ast,String through){
        String sql="SELECT 1"+ORIGIN+" WHERE "+ORIGINAL+" AND a.candidate_id=? AND c.structural_hash=?"
                +" AND e.trained_until_issue<? AND NOT "+BLOCKED+" AND NOT "+RUNNING
                +" AND ((b.stream IS NULL AND f.artifact IS NULL) OR ("+WINDOW+")) LIMIT 1";
        try(Cursor c=db.rawQuery(sql,new String[]{candidate,ast,through})){return c.moveToFirst();}
    }
    static boolean activate(SQLiteDatabase db,OnlineStateR24.Seed seed,String version,String frozen,String first){
        if(!db.inTransaction())throw new IllegalStateException("R35_REFIT_TX");
        if(seed==null||"WINDOW_ONLY".equals(seed.mode)||!TargetIssueResolver.isValid(first)
                ||first.compareTo(seed.until)<=0||!frozen.startsWith(ResearchEvaluationRunR967.PREFIX)
                ||!needs(db,seed.candidate,seed.ast,seed.until))return false;
        String sql="SELECT f.selected_steps FROM "+RollingFrozenPublisherR343.TABLE+" p"
                +" JOIN "+TrainingEvidenceR24.FIT+" f ON f.artifact=p.version_id AND f.candidate=p.learner_id"
                +" AND f.role='ROLLING_REFIT' AND f.protocol=p.protocol_hash AND f.receipt=p.training_receipt_hash"
                +" AND f.model=p.model_hash JOIN "+TrainingEvidenceR24.USE+" u ON u.artifact=f.artifact AND u.model=f.model"
                +" AND u.frozen=p.frozen_id AND u.first_issue=p.first_issue AND u.applied IS NULL"
                +" JOIN "+ResearchEvaluationRunR967.EVAL+" e ON e.candidate_id=u.frozen AND e.model_hash=u.model"
                +" AND e.learner_id=f.candidate AND e.source_artifact=p.source_artifact AND e.created_issue=u.first_issue"
                +" AND e.trained_until_issue=f.trained_until WHERE p.version_id=? AND p.frozen_id=? AND p.first_issue=?"
                +" AND p.ast_hash=? AND f.candidate=? AND f.trained_until=? AND f.protocol=? AND f.receipt=? AND f.model=?";
        try(Cursor c=db.rawQuery(sql,new String[]{version,frozen,first,seed.ast,seed.candidate,seed.until,
                seed.protocol,seed.validation,seed.model})){
            if(!c.moveToFirst()||c.isNull(0)||c.getLong(0)!=seed.steps||c.moveToNext())return false;
        }
        remember(db,seed,version);
        open(db,seed.stream,frozen,first);
        return true;
    }
    static void report(SQLiteDatabase db,Map<String,Object> out){
        if(!installed(db)||!FeatureProofR24.exists(db,ResearchEvaluationRunR967.EVAL))return;
        out.put("onlineRefit",TrainingEvidenceR24.rows(db,"SELECT a.candidate_id,a.artifact_hash,e.candidate_id AS original_frozen,"
                +"CASE WHEN "+BLOCKED+" THEN 'RETIRED' WHEN "+RUNNING+" THEN 'HEAD_EXISTS'"
                +" WHEN b.stream IS NULL AND f.artifact IS NULL THEN 'NO_LEGACY_ANCHOR_WAIT_ROLLING_REFIT'"
                +" WHEN "+WINDOW+" THEN 'WINDOW_ONLY_WAIT_ROLLING_REFIT' ELSE 'ANCHOR_INTEGRITY_HOLD' END AS disposition"
                +ORIGIN+" WHERE "+ORIGINAL+" ORDER BY e.created_at DESC,e.candidate_id LIMIT 64"));
        out.put("onlineRefitStarted",TrainingEvidenceR24.rows(db,"SELECT b.candidate,b.artifact,b.model_hash,h.first_issue,"
                +"h.next_issue,h.state,h.train_n,v.steps AS selected_steps FROM "+BASE+" b JOIN "+HEAD+" h ON h.stream=b.stream"
                +" JOIN "+VERSION+" v ON v.version=b.stream AND v.stream=b.stream JOIN "+TrainingEvidenceR24.FIT+" f"
                +" ON f.artifact=b.artifact AND f.model=b.model_hash AND f.role='ROLLING_REFIT'"
                +" ORDER BY h.first_issue DESC,b.stream LIMIT 64"));
    }
}
