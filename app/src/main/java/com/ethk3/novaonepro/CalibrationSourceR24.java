package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.JSONException;
import org.json.JSONObject;

/** Reopen R958 and FULL1200 originals in the same indexed read as the labels.
 * A later training head is never substituted for the enrolled model. */
final class CalibrationSourceR24 {
    private final FrozenCandidateAdapterR958.Frozen frozen;
    private final String program;
    private CalibrationSourceR24(FrozenCandidateAdapterR958.Frozen frozen) {
        this.frozen=frozen;
        program=V51ChecksumEngine.sha256(frozen.ast.canonical);
    }

    static CalibrationSourceR24 open(SQLiteDatabase db,String key,String structure,String first) {
        if(!ResearchEvaluationRunR967.versioned(key))return null;
        if(!key.startsWith("algorithm:"))throw CalibrationInputR24.invalid("CANDIDATE");
        FrozenCandidateAdapterR958.Frozen f=FrozenCandidateAdapterR958.load(db,key.substring(10));
        if(f==null||!structure.equals(f.structure)||!ResearchEvaluationRunR967.eligibleEvaluation(f,
                ResearchEvaluationRunR967.exactFrozenRunR343(db,f.run,f.learner,first),first))
            throw CalibrationInputR24.invalid("ENDPOINT");
        return new CalibrationSourceR24(f);
    }

    static final String COLUMNS=
            ",p.captured_at,p.input_hash,p.context_hash,e.score_hash,e.payload,e.proof_hash,e.frozen_at,e.elapsed_ns,"
            +"(p.record_hash=o.prediction_hash AND p.position=o.position AND p.n1=o.n1 AND p.n2=o.n2 AND p.n3=o.n3"
            +" AND p.score=o.raw_score AND p.proof_error='' AND e.prediction_hash=o.prediction_hash"
            +" AND e.input_hash=p.input_hash AND e.structural_hash=o.structure_hash AND e.action_count=1200"
            +" AND (p.settled=0 OR (p.settled=1 AND p.hit=o.hit))) ";
    static final String JOINS=
            "LEFT JOIN "+FrozenCandidateAdapterR958.PREDRAW+" p ON p.target_issue=o.target_issue"
            +" AND p.candidate_id=substr(o.candidate_key,11) "
            +"LEFT JOIN "+CandidateExecutionAuditR932.TABLE+" e ON e.target_issue=o.target_issue"
            +" AND e.candidate_key=o.candidate_key ";

    void verify(Cursor c, StringBuilder evidence) {
        long captured=c.getLong(41),execution=c.getLong(47),at=c.getLong(4);
        String target=c.getString(0), input=c.getString(42), scoreHash=c.getString(44);
        String proof=c.getString(46),prediction=c.getString(3);
        if(c.getInt(49)!=1||captured<frozen.createdAt||execution<captured||at<execution
                ||c.getLong(48)<=0||!CalibrationInputR24.hash(input)||!CalibrationInputR24.hash(scoreHash)
                ||!CalibrationInputR24.hash(proof)||c.isNull(45)||!proof.equals(V51ChecksumEngine.sha256(c.getString(45))))
            throw CalibrationInputR24.invalid("EXECUTION");
        if(frozen.ast.formatVersion==3&&!CalibrationInputR24.hash(c.getString(43)))
            throw CalibrationInputR24.invalid("CONTEXT");
        int ordinal=K3ActionSpaceEngine.globalOrdinal(c.getInt(23),c.getInt(28),c.getInt(29),c.getInt(30));
        if(ordinal<0||!prediction.equals(V51ChecksumEngine.sha256("R958_FROZEN_PREDRAW|"+frozen.id
                +'|'+target+'|'+input+'|'+scoreHash+'|'+ordinal)))throw CalibrationInputR24.invalid("PREDICTION");
        try {
            JSONObject original=new JSONObject(c.getString(45));
            if(!CandidateExecutionAuditR932.REVISION.equals(original.getString("revision"))
                    ||!c.getString(24).equals(original.getString("candidate_key"))
                    ||!frozen.structure.equals(original.getString("structural_hash"))
                    ||!program.equals(original.getString("program_hash"))
                    ||!frozen.modelHash.equals(original.getString("state_hash"))
                    ||!TargetIssueResolver.previous(target).equals(original.getString("base_issue"))
                    ||!target.equals(original.getString("target_issue"))
                    ||!input.equals(original.getString("input_hash"))
                    ||!prediction.equals(original.getString("prediction_hash"))
                    ||!scoreHash.equals(original.getString("score_hash"))
                    ||ordinal!=original.getInt("selected_ordinal")
                    ||!Double.toHexString(c.getDouble(1)).equals(original.getString("selected_score_hex"))
                    ||original.getInt("action_count")!=1200)
                throw CalibrationInputR24.invalid("PROOF");
        } catch(JSONException bad) { throw CalibrationInputR24.invalid("PROOF_JSON"); }
        evidence.append('|').append(proof).append(':').append(c.getString(43))
                .append(':').append(captured).append(':').append(execution).append(':').append(c.getLong(48));
    }
}
