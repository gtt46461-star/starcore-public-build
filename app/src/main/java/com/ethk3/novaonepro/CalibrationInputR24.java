package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.regex.Pattern;

/** A calibration replay has to repeat the action, not just the caller's hash. */
final class CalibrationInputR24 {
    private CalibrationInputR24() {}
    private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");
    static boolean hash(String x) { return x != null && HASH.matcher(x).matches(); }
    static IllegalStateException invalid(String cause) {
        return new IllegalStateException("R24_CAL_INPUT_"+cause);
    }

    static void requirePrediction(SQLiteDatabase db, FrozenCandidateAdapterR958.Frozen frozen, String target,
                                  String record, String input, K3ActionSpaceEngine.ActionIdentity selected,
                                  double score, String context, String contextHash, long deadline) {
        try(Cursor c=db.rawQuery("SELECT record_hash,input_hash,position,n1,n2,n3,score,captured_at,"
                +"frozen_context=?,context_hash,settled,proof_error FROM "+FrozenCandidateAdapterR958.PREDRAW
                +" WHERE candidate_id=? AND target_issue=?",new String[]{context,frozen.id,target})){
            if(!c.moveToFirst()||!record.equals(c.getString(0))||!input.equals(c.getString(1))
                    ||c.getInt(2)!=selected.position||c.getInt(3)!=selected.n1
                    ||c.getInt(4)!=selected.n2||c.getInt(5)!=selected.n3||c.isNull(6)
                    ||Double.compare(score,c.getDouble(6))!=0||c.getLong(7)<=0
                    ||c.getLong(7)<frozen.createdAt||c.getLong(7)>=deadline||c.getInt(8)!=1
                    ||!contextHash.equals(c.getString(9))||c.getInt(10)!=0||!"".equals(c.getString(11))
                    ||c.moveToNext())throw new IllegalStateException("R958_EVAL_REPLAY_CONFLICT");
        }
    }

    static boolean captured(SQLiteDatabase db, String study, String key, String structure, String bundle,
                            String selector, String target, String prediction, double score,
                            int position, int first, int second, int third, long cutoff) {
        try(Cursor c=db.rawQuery("SELECT prediction_hash,raw_score,candidate_key,structure_hash,bundle_hash,"
                +"selection_hash,position,n1,n2,n3,frozen_at,hit FROM "+CandidateCalibrationR932.OBS
                +" WHERE study_hash=? AND target_issue=?", new String[]{study,target})) {
            if(!c.moveToFirst())return false;
            if(!prediction.equals(c.getString(0)) || c.isNull(1) || Double.compare(score,c.getDouble(1))!=0
                    || !key.equals(c.getString(2)) || !structure.equals(c.getString(3))
                    || !bundle.equals(c.getString(4)) || !selector.equals(c.getString(5))
                    || position!=c.getInt(6) || first!=c.getInt(7) || second!=c.getInt(8) || third!=c.getInt(9)
                    || c.getLong(10)<=0 || c.getLong(10)>=cutoff || c.getInt(11)!=-1 || c.moveToNext())
                throw new IllegalStateException("R932_CAL_OBSERVATION_DRIFT");
            return true;
        }
    }

    // Append-only projection to the existing single indexed pass over the 241 dates.
    static final String COLUMNS=",o.candidate_key,o.structure_hash,o.bundle_hash,o.selection_hash,o.n1,o.n2,o.n3"
        +",COALESCE(d.n1,rd.n1),COALESCE(d.n2,rd.n2),COALESCE(d.n3,rd.n3),COALESCE(d.n4,rd.n4)"
        +",COALESCE(d.n5,rd.n5),COALESCE(d.n6,rd.n6),COALESCE(d.n7,rd.n7),COALESCE(d.n8,rd.n8)"
        +",COALESCE(d.n9,rd.n9),COALESCE(d.n10,rd.n10) ";

    static void verify(Cursor c, String key, String structure, String bundle, String selector,
                       int position, int hit, long openTime, StringBuilder evidence) {
        if(!key.equals(c.getString(24)) || !structure.equals(c.getString(25))
                || !bundle.equals(c.getString(26)) || !selector.equals(c.getString(27)))
            throw invalid("VERSION");
        int a=c.getInt(28),b=c.getInt(29),d=c.getInt(30);
        if(!hash(c.getString(3)) || c.isNull(1) || c.isNull(2) || position<1 || position>10
                || !DecisionGateEngine.b12K3(a,b,d))throw invalid("ACTION");
        int mask=0;
        for(int i=31;i<=40;i++){
            int n=c.getInt(i);
            if(n<1 || n>10 || (mask & (1<<n))!=0) throw invalid("DRAW");
            mask |= 1<<n;
            evidence.append((char)('A'+n));
        }
        int actual=c.getInt(30+position);
        if(hit!=((actual==a||actual==b||actual==d)?1:0))throw invalid("LABEL");
        evidence.append(':').append(openTime).append(':').append(c.getLong(4))
                .append(':').append(a).append(':').append(b).append(':').append(d);
    }

    static boolean sameSample(CandidateCalibrationR932.FitSnapshot a, CandidateCalibrationR932.FitSnapshot b){
        return a.evidenceHash.equals(b.evidenceHash) && a.key.equals(b.key)
                && java.util.Arrays.equals(a.issues,b.issues) && java.util.Arrays.equals(a.scores,b.scores)
                && java.util.Arrays.equals(a.hits,b.hits) && java.util.Arrays.equals(a.positions,b.positions)
                && java.util.Arrays.equals(a.championP,b.championP)
                && java.util.Arrays.equals(a.championHits,b.championHits);
    }
}
