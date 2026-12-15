package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import org.json.*;

import static com.ethk3.novaonepro.AssetProgressR24.Stage.*;
import static com.ethk3.novaonepro.r952.TrainingEvidenceR24.*;

/** Reopen the trained artifact, its signed-off training receipt and the
 * original frozen use. Publication alone is not model execution. */
public final class ModelRosterR24 {
    private ModelRosterR24(){}
    private static final String SQL="SELECT f.artifact,f.candidate,f.role,f.protocol,f.receipt,f.model,f.kind,"+
            "f.train_n,f.epochs,f.optimizer_steps,f.gradient_steps,f.teacher_steps,f.tree_splits,f.initial_weights,"+
            "f.selected_weights,f.weights_changed,f.trained_until,f.committed,"+
            "CASE f.role WHEN 'DEVELOPMENT' THEN d.receipt_json WHEN 'ROLLING_REFIT' THEN r.receipt_json END,"+
            "CASE f.role WHEN 'DEVELOPMENT' THEN a.model_payload WHEN 'ROLLING_REFIT' THEN r.model_payload END,"+
            "u.frozen,u.first_issue,u.applied_issue,u.record_hash,"+
            "CASE WHEN p.proof_error='' AND e.created_at=u.published AND u.published<=u.applied"+
            " AND u.first_issue>f.trained_until AND u.applied_issue>=u.first_issue AND p.captured_at=u.applied"+
            " AND p.candidate_id=e.candidate_id AND e.model_hash=u.model AND e.learner_id=f.candidate"+
            " AND e.created_issue=u.first_issue AND p.position BETWEEN 1 AND 10 AND p.n1>=1 AND p.n1<p.n2"+
            " AND p.n2<p.n3 AND p.n3<=10 AND x.action_count=1200 AND x.prediction_hash=p.record_hash"+
            " AND p.captured_at<=x.frozen_at AND e.model_payload=CASE f.role WHEN 'DEVELOPMENT' THEN a.model_payload"+
            " WHEN 'ROLLING_REFIT' THEN r.model_payload END THEN 1 ELSE 0 END,"+
            "p.input_hash,p.position,p.n1,p.n2,p.n3,p.score,x.base_issue,x.score_hash,x.proof_hash,"+
            "CASE WHEN length(CAST(x.payload AS BLOB)) BETWEEN 1 AND 262144 THEN x.payload END FROM "+FIT+" f"+
            " LEFT JOIN r952_artifact a ON f.role='DEVELOPMENT' AND a.artifact_hash=f.artifact"+
            " AND a.payload_hash=f.model AND a.candidate_id=f.candidate AND a.development_receipt_hash=f.receipt"+
            " AND a.development_sample_n=f.train_n AND a.created_at=f.committed"+
            " LEFT JOIN research_development_receipt_v2 d ON d.receipt_hash=f.receipt AND d.artifact_hash=a.artifact_hash"+
            " AND d.protocol_hash=f.protocol AND d.validation_hash=a.validation_hash"+
            " LEFT JOIN "+RollingLearnerR343.VERSION+" r ON f.role='ROLLING_REFIT' AND r.version_id=f.artifact"+
            " AND r.model_hash=f.model AND r.protocol_hash=f.protocol AND r.candidate_id=f.candidate"+
            " AND r.receipt_hash=f.receipt AND r.train_n=f.train_n AND r.optimizer_steps=f.optimizer_steps"+
            " LEFT JOIN "+USE+" u ON u.artifact=f.artifact AND u.model=f.model"+
            " LEFT JOIN "+ResearchEvaluationRunR967.EVAL+" e ON e.candidate_id=u.frozen"+
            " LEFT JOIN "+FrozenCandidateAdapterR958.PREDRAW+" p ON p.candidate_id=u.frozen"+
            " AND p.target_issue=u.applied_issue AND p.record_hash=u.record_hash"+
            " LEFT JOIN "+CandidateExecutionAuditR932.TABLE+" x ON x.candidate_key=('algorithm:'||p.candidate_id)"+
            " AND x.structural_hash=e.structural_hash AND x.input_hash=p.input_hash AND x.target_issue=p.target_issue ORDER BY f.artifact";
    private static boolean appliedOriginal(Cursor c){
        if(c.getInt(24)!=1||c.isNull(34)||!Batch2ContractCoreR926.isSha256(c.getString(32))||
                !TargetIssueResolver.exact(c.getString(31),c.getString(22)).valid||
                !V51ChecksumEngine.sha256(c.getString(34)).equals(c.getString(33)))return false;
        int ord=K3ActionSpaceEngine.globalOrdinal(c.getInt(26),c.getInt(27),c.getInt(28),c.getInt(29));
        String hash=V51ChecksumEngine.sha256("R958_FROZEN_PREDRAW|"+c.getString(20)+'|'+c.getString(22)+
                '|'+c.getString(25)+'|'+c.getString(32)+'|'+ord);
        try{
            var p=new JSONObject(c.getString(34));
            return ord>=0&&ord<1200&&hash.equals(c.getString(23))&&hash.equals(p.getString("prediction_hash"))
                    &&p.getInt("selected_ordinal")==ord&&p.getInt("action_count")==1200
                    &&c.getString(32).equals(p.getString("score_hash"))&&c.getString(22).equals(p.getString("target_issue"))
                    &&Double.toHexString(c.getDouble(30)).equals(p.getString("selected_score_hex"));
        }catch(JSONException invalid){return false;}
    }
    private static boolean exact(Cursor c){
        if(c.isNull(18)||c.isNull(19)||!V51ChecksumEngine.sha256(c.getString(18)).equals(c.getString(4))
                ||!V51ChecksumEngine.sha256(c.getString(19)).equals(c.getString(5)))return false;
        if(DEV.equals(c.getString(2))&&!V51ChecksumEngine.sha256("CP8_DEV_ARTIFACT|"+c.getString(1)+'|'+c.getString(3)+
                '|'+c.getString(5)+'|'+c.getString(4)).equals(c.getString(0)))return false;
        if(c.getInt(7)<300||c.getInt(8)<1||c.getLong(9)<0||c.getLong(10)<0||c.getLong(11)<0||
                c.getLong(9)!=c.getLong(10)+c.getLong(11))return false;
        var m=CandidateCompilerR952.Model.parse(c.getString(19)).modern();
        if(m==null||!m.kind.name().equals(c.getString(6))||m.uniqueTrainN!=c.getLong(7)
                ||!m.trainedUntil.equals(c.getString(16))||!m.developmentReceiptHash.equals(c.getString(4)))return false;
        String start=DevelopmentTrainerCP9.initialWeightsHash(m.kind,m.inputDimension,m.featureN,m.expertN,m.seed);
        String end=DevelopmentTrainerCP9.weightHashR24(m.weights());
        int splits=0;
        for(int v:m.treeFeatures())if(v>=0)splits++;
        return start.equals(c.getString(13))&&end.equals(c.getString(14))&&c.getInt(15)==(start.equals(end)?0:1)
                &&c.getInt(12)==splits;
    }
    public static void read(SQLiteDatabase db,AssetProgressR24 out,CancellationSignal stop){
        if(!installed(db)){out.missing(FIT,"NO_FIT_LEDGER");return;}
        try(Cursor c=db.rawQuery(SQL,null,stop)){
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                String artifact=c.getString(0);
                boolean verified;
                try{verified=exact(c);}catch(IllegalArgumentException corrupt){verified=false;}
                if(!verified){out.block(trained,artifact,"MODEL_OR_FIT_RECEIPT_CHANGED");continue;}
                String frozen=c.getString(20),id=frozen==null?"R958_ARTIFACT/"+artifact:frozen;
                String role=c.getString(2)+"|"+c.getString(6)+"|"+c.getInt(7)+"|"+c.getLong(9)+
                        "|"+c.getLong(12)+"|"+c.getInt(15)+"|"+c.getString(16);
                String proof=HashingSU1.fields(artifact,c.getString(1),c.getString(4),c.getString(5),role);
                if(c.getLong(9)==0&&c.getInt(12)==0&&c.getInt(15)==0)
                    out.block(trained,artifact,"FIXED_ASSESSMENT_ONLY");
                else out.add(trained,artifact,id,id,role,proof);
                if(frozen==null)out.block(used,artifact,"NOT_PUBLISHED");
                else if(c.isNull(22))out.block(used,artifact,"NO_FROZEN_USE");
                else if(!appliedOriginal(c))
                    out.block(used,artifact,"FROZEN_USE_CHANGED");
                else out.add(used,artifact,id,id,"PREDRAW|"+c.getString(22),HashingSU1.fields(proof,id,c.getString(23)));
            }
        }
    }
}
