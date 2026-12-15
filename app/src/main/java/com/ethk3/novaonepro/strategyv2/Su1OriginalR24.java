package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TrainingCodeIdentityR964;
import com.ethk3.novaonepro.V51Models;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.EvidenceLoopSU1.*;

/** AD01. Identity and replay of one research original. A valid original does
 * not grant authority. No archive access or inference in the choice writer. */
final class Su1OriginalR24 {
    static final class Unavailable extends IllegalStateException {
        Unavailable(String why){super("SU1_ORIGINAL_"+why);}
    }
    static void require(boolean ok,String why){if(!ok)throw new Unavailable(why);}

    final Cohort cohort;
    final String target,opportunity,prediction,family;
    final long sequence;

    private Su1OriginalR24(Cohort c,String target,String family){
        cohort=c;this.target=target;this.family=family;
        sequence=LiveShadowLoopSU1.sequence(target);
        opportunity=HashingSU1.fields("SU1_OPPORTUNITY_V1",c.id,target);
        prediction=HashingSU1.fields("SU1_PREDICTION_V1",opportunity,c.child);
    }

    static Su1OriginalR24 locate(SQLiteDatabase db,String strategy,String target,String family){
        try(Cursor c=db.rawQuery(Su1EvidenceQueueR24.SELECT+
                ",c.family_root_hash,c.claim_kind,c.protocol_hash,c.protocol_json,c.claim_id,"+
                "r.last_issue,r.policy_revision,r.state FROM su1_eval_cohort c "+
                "LEFT JOIN su1_cohort_runtime r ON r.cohort_id=c.cohort_id "+
                "WHERE c.strategy_id=? AND c.first_issue=? AND c.evidence_role='RESEARCH_FUTURE' LIMIT 2",
                new String[]{strategy,target})){
            if(!c.moveToFirst())return null;
            Cohort item=new Cohort(c);
            Su1OriginalR24 key=new Su1OriginalR24(item,target,family);
            String kind=c.getString(9),protocol=c.getString(10);
            String claim=HashingSU1.fields("SU1_CLAIM_V1",strategy,"null",protocol,kind,item.role);
            require(family.equals(c.getString(8))&&"PARENT_CHILD".equals(kind)&&item.parent==null&&
                    item.planned==1&&item.registered==key.sequence-1&&item.first==key.sequence&&
                    HashingSU1.text(c.getString(11)).equals(protocol)&&claim.equals(c.getString(12))&&
                    HashingSU1.fields("SU1_COHORT_V1",claim).equals(item.id)&&target.equals(c.getString(13))&&
                    PromotionPipelineSU1.POLICY.equals(c.getString(14))&&"OPEN".equals(c.getString(15)),"COHORT");
            require(!c.moveToNext(),"AMBIGUOUS");
            return key;
        }
    }

    boolean sameQueue(SQLiteDatabase db){
        Su1OriginalR24 now=locate(db,cohort.child,target,family);
        return now!=null&&cohort.id.equals(now.cohort.id)&&cohort.created==now.cohort.created;
    }

    /** Rebuild at the stored cutoff. A fresh call to capture has another
     * cutoff even when every source issue and availability time is unchanged. */
    EventFrameSU1 originalFrame(SQLiteDatabase db,EventFrameSU1 current) {
        require(current.targetIssue==Long.parseLong(target)&&current.sourceEpoch.equals(cohort.epoch),"FRAME");
        long at;
        try(Cursor c=db.rawQuery("SELECT s.captured_at,p.snapshot_hash FROM su1_prediction p "+
                "LEFT JOIN su1_snapshot s ON s.snapshot_hash=p.snapshot_hash WHERE p.prediction_id=?",
                new String[]{prediction})){
            if(!c.moveToFirst())return null;
            at=c.getLong(0);
            require(!c.isNull(0)&&at>=cohort.created&&at<=current.cutoff&&at>=current.sourceAvailableAt&&
                    at<current.targetOpenTime,"CUTOFF");
            String hash=HashingSU1.fields("SU1_FRAME_V1",target,""+current.targetOpenTime,""+at,current.sourceVersionHash);
            require(hash.equals(c.getString(1)),"SNAPSHOT");
        }
        if(at==current.cutoff)return current;
        long[] issues=new long[current.size()],available=new long[current.size()];
        for(int i=0;i<issues.length;i++){issues[i]=current.issue(i);available[i]=current.availableAt(i);}
        return new EventFrameSU1(current.targetIssue,current.targetOpenTime,at,current.sourceEpoch,
                issues,available,current.history(),current.sourceGeneration);
    }

    Prediction score(SQLiteDatabase db,EventFrameSU1 frame,BudgetTokenSU1 budget){
        if(db.inTransaction())throw new IllegalStateException("SU1_PREFLIGHT_REPLAY_IN_WRITER");
        int[][] history=frame.history();
        try(AtomLiftSU1 atoms=new AtomLiftSU1(history)){
            return EvidenceLoopSU1.prepare(db,cohort.child,frame,history,atoms,new ScoreHistoryCacheSU1(2048,frame),budget);
        }
    }

    static final class Replay {
        final String seal,record,source,snapshot;
        final long generation,deadline,cutoff;
        final Prediction p;
        Replay(String seal,String record,EventFrameSU1 f,Prediction p){
            this.seal=seal;this.record=record;source=f.sourceVersionHash;snapshot=f.contentHash;
            generation=f.sourceGeneration;deadline=f.targetOpenTime;cutoff=f.cutoff;this.p=p;
        }
        boolean exact(CertificateSU1.Authority a){
            return a!=null&&p.id.equals(a.strategy)&&p.artifact.equals(a.artifact)&&
                    p.calibrated!=null&&Double.isFinite(p.calibrated)&&p.calibrated>=0&&p.calibrated<=1&&
                    a.calibration!=null&&a.calibration.equals(p.calibration);
        }
        boolean action(V51Models.PositionAction x){
            return x!=null&&p.position==x.position&&p.numbers[0]==x.n1&&p.numbers[1]==x.n2&&p.numbers[2]==x.n3;
        }
    }

    // A single primary-key lookup. rowSeal binds nullable fields and the exact
    // binary doubles (SQLite's text conversion rounds decimal probabilities).
    private static final String ROW=
            "SELECT p.opportunity_id,p.strategy_id,p.snapshot_hash,p.target_issue,p.captured_at,"+ // 0
            "p.position,p.n1,p.n2,p.n3,p.prediction_mask,p.raw_k3_score,p.selected_hit_p,"+ // 5
            "p.calibration_hash,p.probability_hash,p.period_state_hash,p.trained_through_sequence,"+ // 12
            "p.input_through_sequence,p.record_hash,s.game,s.target_issue,s.target_open_time,"+ // 16
            "s.source_max_issue,s.source_available_at,s.captured_at,s.source_epoch,s.source_version_hash,"+ // 21
            "s.payload_hash,o.cohort_id,o.target_issue,o.sequence_ordinal,o.opportunity_ordinal,"+ // 26
            "o.declared_at,o.deadline_at,o.source_epoch,o.eligibility_hash,o.role,"+ // 31
            "v.program_hash,v.artifact_hash,v.selector_hash,v.calibration_hash,v.calibration_state,"+ // 36
            "m.program_hash,m.protocol_hash,m.weights_hash,m.training_report_hash,m.trained_through_sequence,"+ // 41
            "r.kernel_hash,r.canonical_text,r.coverage,r.margin_gate,v.created_sequence,v.strategy_role,m.model_kind,"+ // 46
            "v.action_contract_hash,v.state_initial_hash,m.encoder_hash,v.codec,r.parent_id "+
            "FROM su1_prediction p JOIN su1_snapshot s ON s.snapshot_hash=p.snapshot_hash "+
            "JOIN su1_opportunity o ON o.opportunity_id=p.opportunity_id "+
            "JOIN su1_strategy_version v ON v.strategy_id=p.strategy_id "+
            "JOIN su1_runtime_program r ON r.strategy_id=v.strategy_id "+
            "JOIN su1_model_artifact m ON m.artifact_hash=v.artifact_hash "+
            "WHERE p.prediction_id=? AND NOT EXISTS(SELECT 1 FROM su1_opportunity_outcome z "+
            "WHERE z.opportunity_id=p.opportunity_id) AND NOT EXISTS(SELECT 1 FROM su1_settlement z "+
            "WHERE z.prediction_id=p.prediction_id)";

    static String[] originalValues(String prediction,Cursor c){
        String[] values=new String[c.getColumnCount()+2];
        values[0]="SU1_PREDICTION_FULL_R24";values[1]=prediction;
        for(int i=0;i<c.getColumnCount();i++)
            values[i+2]=c.isNull(i)?"N":"V"+(i==10||i==11||i==48?Double.toHexString(c.getDouble(i)):c.getString(i));
        return values;
    }
    private String rowSeal(Cursor c){
        return HashingSU1.fields(originalValues(prediction,c));
    }
    static java.util.List<String> atIssue(SQLiteDatabase db,String prediction){
        try(Cursor c=db.rawQuery(ROW,new String[]{prediction})){
            require(c.moveToFirst(),"ORIGINAL_ROW");
            String[] values=originalValues(prediction,c);
            require(!c.moveToNext(),"AMBIGUOUS_ORIGINAL_ROW");
            return java.util.Arrays.asList(values);
        }
    }

    String readSeal(SQLiteDatabase db,long now){
        try(Cursor c=db.rawQuery(ROW,new String[]{prediction})){
            require(c.moveToFirst()&&c.getLong(4)<=now&&now<c.getLong(20),"STALE");
            return rowSeal(c);
        }
    }

    private static void local(SQLiteDatabase db,String hash,String payload){
        require(payload.equals(CampaignStateSU1.localBlob(db,hash)),"PAYLOAD");
    }

    Replay replay(SQLiteDatabase db,EventFrameSU1 frame,Prediction p,SnapshotPayloadSU1 payload,
                  CertificateSU1.Authority authority,long now){
        if(db.inTransaction())throw new IllegalStateException("SU1_REPLAY_READ_ONLY");
        require(sameQueue(db)&&frame.targetIssue==Long.parseLong(target)&&cohort.epoch.equals(frame.sourceEpoch)
                &&eligible(db,cohort,frame)&&p.id.equals(cohort.child),"CANDIDATE");
        String probabilities=HashingSU1.text(p.probabilities),state=HashingSU1.text(p.state);
        String record=EvidenceLoopSU1.record(prediction,p,frame,probabilities,state);
        String manifest=HashingSU1.text(payload.manifest),weights,report,seal;
        long through=LiveShadowLoopSU1.sequence(""+frame.sourceMaxIssue);
        try(Cursor c=db.rawQuery(ROW,new String[]{prediction})){
            require(c.moveToFirst(),"MISSING");
            require(opportunity.equals(c.getString(0))&&p.id.equals(c.getString(1))&&frame.contentHash.equals(c.getString(2))
                    &&target.equals(c.getString(3))&&c.getLong(4)>=frame.cutoff&&c.getLong(4)>=cohort.created
                    &&c.getLong(4)<=now&&now<frame.targetOpenTime,"TIME_OR_KEY");
            require(p.position==c.getInt(5)&&p.numbers[0]==c.getInt(6)&&p.numbers[1]==c.getInt(7)
                    &&p.numbers[2]==c.getInt(8)&&p.mask==c.getInt(9)&&Double.isFinite(p.raw)&&!c.isNull(10)
                    &&Double.compare(p.raw,c.getDouble(10))==0&&
                    (p.calibrated==null?c.isNull(11):!c.isNull(11)&&Double.compare(p.calibrated,c.getDouble(11))==0)
                    &&Objects.equals(p.calibration,c.getString(12)),"OUTPUT");
            require(probabilities.equals(c.getString(13))&&state.equals(c.getString(14))&&p.trained<=through
                    &&through<sequence&&p.trained==c.getLong(15)&&through==c.getLong(16)&&record.equals(c.getString(17)),"RECORD");
            require("Binance1-PK10".equals(c.getString(18))&&target.equals(c.getString(19))
                    &&frame.targetOpenTime==c.getLong(20)&&frame.sourceMaxIssue==c.getLong(21)
                    &&frame.sourceAvailableAt==c.getLong(22)&&frame.cutoff==c.getLong(23)
                    &&frame.sourceEpoch.equals(c.getString(24))&&frame.sourceVersionHash.equals(c.getString(25))
                    &&manifest.equals(c.getString(26)),"PIT");
            require(cohort.id.equals(c.getString(27))&&target.equals(c.getString(28))&&sequence==c.getLong(29)
                    &&1==c.getLong(30)&&cohort.created==c.getLong(31)&&frame.targetOpenTime==c.getLong(32)
                    &&cohort.epoch.equals(c.getString(33))&&HashingSU1.fields(PromotionPipelineSU1.POLICY,cohort.id,target)
                    .equals(c.getString(34))&&cohort.role.equals(c.getString(35)),"OPPORTUNITY");
            String program=HashingSU1.text(ProgramTreeSU1.PROTOCOL+"|"+c.getString(47));
            String selector=HashingSU1.fields("SU1_CAUSAL_QUANTILE_V1",Double.toHexString(c.getDouble(48)),
                    String.valueOf(c.getInt(49)==1),"720|50|LINEAR");
            weights=c.getString(43);report=c.getString(44);
            require(program.equals(c.getString(36))&&p.artifact.equals(c.getString(37))&&selector.equals(c.getString(38))
                    &&Objects.equals(p.calibration,c.getString(39))&&program.equals(c.getString(41))
                    &&HashingSU1.fields("SU1_INTERPRETED_ARTIFACT_V1",c.getString(42),program,weights,report).equals(p.artifact)
                    &&p.trained==c.getLong(45)&&TrainingCodeIdentityR964.SHA256.equals(c.getString(46))
                    &&c.getLong(50)<=through&&"CANDIDATE".equals(c.getString(51))
                    &&StrategyRepositorySU1.ACTION.equals(c.getString(53))&&StrategyRepositorySU1.UPDATE.equals(c.getString(54))
                    &&"SU1".equals(c.getString(56)),"MODEL");
            if(authority!=null)require(authority.program.equals(program)&&authority.selector.equals(selector)&&
                    "FROZEN".equals(c.getString(40))&&c.getDouble(48)>=.999&&authority.family.equals(family),"CERTIFICATE");
            seal=rowSeal(c);
        }
        local(db,probabilities,p.probabilities);local(db,state,p.state);
        local(db,manifest,payload.manifest);
        for(Map.Entry<String,String> chunk:payload.chunks.entrySet())local(db,chunk.getKey(),chunk.getValue());
        CampaignStateSU1.localBlob(db,weights);
        CampaignStateSU1.localBlob(db,report);
        Replay replay=new Replay(seal,record,frame,p);
        if(authority!=null)require(replay.exact(authority),"CALIBRATION");
        return replay;
    }
}
