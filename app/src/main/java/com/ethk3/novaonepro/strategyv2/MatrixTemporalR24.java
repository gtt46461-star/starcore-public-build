package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** Resolve one registered comparison in the same revision as the scheduled
 * evidence. Never borrow the most recently written row of another dataset. */
final class MatrixTemporalR24 {
    private MatrixTemporalR24(){}
    private static final String SQL="SELECT m.payload_json,m.from_ordinal,r.run_id,r.recorded_at,r.from_ordinal,"
            +"r.through_ordinal,r.contract_hash,r.summary_json,m.measure_key,m.parent_hash "
            +"FROM r30r1_research_measure m JOIN r30r1_analysis_run r ON r.run_id=m.run_id "
            +"WHERE m.kind='MODEL_PAIR_FROZEN' AND m.block_id=? AND r.role='ONLINE_RESEARCH' "
            +"AND r.status='ONLINE_MODEL_ROLE_REGISTERED' AND r.policy_hash=? AND r.dataset_hash=? "
            +"AND r.source_revision=? AND r.source_commit=? AND m.to_ordinal=m.from_ordinal "
            +"AND m.from_ordinal BETWEEN r.from_ordinal AND r.through_ordinal "
            +"AND m.mean_gain IS NULL AND m.lower95 IS NULL AND m.upper95 IS NULL AND m.evaluated_calendar_issues=0 "
            +"AND length(CAST(m.payload_json AS BLOB)) BETWEEN 2 AND 32768 ";
    static void receipt(Map<?,?> p,String window,long target){
        // Verify the original hash, the actual two probability vectors and
        // both frozen models before using the clock deltas.
        try{ModelReplayStudyR30R1.verified(JsonR27.write(p));}
        catch(IllegalStateException|NullPointerException|ClassCastException|IndexOutOfBoundsException malformed){
            throw invalid("FREEZE_RECEIPT");
        }
        equal(window,p.get("windowId"),"WINDOW_ID");
        check(number(p.get("targetOrdinal"))==target,"TEMPORAL_TARGET");
        equal(TargetIssueResolver.fromSequenceOrdinalSU1(target),p.get("targetIssue"),"TEMPORAL_ISSUE");
        check(number(p.get("position"))>=1&&number(p.get("position"))<=10,"TEMPORAL_POSITION");
        hash(p.get("positionedInputHashR24"));hash(p.get("historyHash"));
        check(!hash(p.get("currentModelHash")).equals(hash(p.get("previousModelHash"))),"DUPLICATE_MODEL");
        long through=number(p.get("featureThrough")),available=number(p.get("featureAvailableAt")),
                prepared=number(p.get("preparedAt")),registered=number(p.get("windowRegisteredAt"));
        check(through>=0&&through<target&&available>0&&registered>0&&prepared>registered
                &&available<=prepared&&prepared<=number(p.get("frozenAt")),"FEATURE_CLOCK");
        for(String model:new String[]{"current","previous"}){
            check(number(p.get(model+"AvailableAt"))>0&&number(p.get(model+"AvailableAt"))<=prepared
                    &&number(p.get(model+"Through"))>=0&&number(p.get(model+"Through"))<target,"MODEL_CLOCK");
        }
    }

    private static Map<String,Object> read(SQLiteDatabase db,String dataset,long revision,String source,
                                           String run,String key,long now){
        ResearchInputPinR30R1.requireReady(db);
        String query=SQL+"AND ("+ResearchInputPinR30R1.validRunSql("r")+")"
                +(run==null?"":" AND r.run_id=? AND m.measure_key=?")
                +" ORDER BY m.from_ordinal DESC,r.recorded_at DESC,m.measure_key,r.run_id LIMIT 1";
        List<String> args=new ArrayList<>(Arrays.asList(ModelReplayStudyR30R1.VERSION,
                HashingSU1.text(AtomNetSessionR30.OWNER),dataset,Long.toString(revision),source));
        if(run!=null){args.add(run);args.add(key);}
        try(Cursor q=db.rawQuery(query,args.toArray(new String[0]))){
            if(!q.moveToFirst())return null;
            long first=q.getLong(4),target=q.getLong(1);
            check(first>1&&first+1439==q.getLong(5),"REGISTRATION_RANGE");
            String original=OnlineResearchWindowR30R1.registrationR24(first);
            equal(original,q.getString(7),"REGISTRATION");
            String hash=HashingSU1.text(original);
            equal(hash,q.getString(6),"REGISTRATION_HASH");
            String window=HashingSU1.fields(OnlineResearchWindowR30R1.VERSION,dataset,hash,source);
            equal(window,q.getString(2),"REGISTRATION_OWNER");
            Map<?,?> p=map(JsonR27.parse(q.getString(0)));
            receipt(p,window,target);
            equal(p.get("currentModelHash"),q.getString(9),"MODEL_OWNER");
            equal("MODEL_PAIR_FROZEN:"+target+":P"+number(p.get("position")),q.getString(8),"MEASURE_KEY");
            check(number(p.get("windowRegisteredAt"))==q.getLong(3)&&number(p.get("frozenAt"))<=now,"REGISTERED_AT");
            Map<String,Object> out=new LinkedHashMap<>();
            out.put("sourceRun",window);
            out.put("registrationHash",hash);
            out.put("sourceMeasure",q.getString(8));
            out.put("originalReceipt",p);
            return out;
        }
    }

    static MatrixTensorR30R1.Tensor tensor(SQLiteDatabase db,String dataset,long revision){
        Map<String,Object> d=read(db,dataset,revision,BuildConfig.SOURCE_COMMIT_R26,null,null,System.currentTimeMillis());
        if(d==null)return null;
        Map<?,?> p=map(d.get("originalReceipt"));
        long target=number(p.get("targetOrdinal")),frozen=number(p.get("frozenAt")),deadline=number(p.get("deadlineAt"));
        double[][] v={{frozen-number(p.get("currentAvailableAt")),deadline-frozen},
                      {frozen-number(p.get("previousAvailableAt")),deadline-frozen}};
        return new MatrixTensorR30R1.Tensor("TEMPORAL_PRECEDENCE","ONLINE_RESEARCH",dataset,hash(p.get("currentModelHash")),
                TargetIssueResolver.fromSequenceOrdinalSU1(target-1),TargetIssueResolver.fromSequenceOrdinalSU1(target),revision,
                Arrays.asList("CURRENT_MODEL","PREVIOUS_MODEL"),
                Arrays.asList("AVAILABLE_BEFORE_FREEZE_MS","FREEZE_BEFORE_DEADLINE_MS"),
                v,new long[][]{{1,1},{1,1}},d);
    }
    static void reopen(SQLiteDatabase db,MatrixContractR24 v,String source,long now){
        Map<String,Object> evidence=read(db,v.dataset,v.revision,source,hash(v.details.get("sourceRun")),
                String.valueOf(v.details.get("sourceMeasure")),now);
        check(evidence!=null,"REGISTRATION_RECEIPT_MISSING");
        for(String field:evidence.keySet())equal(evidence.get(field),v.details.get(field),"TEMPORAL_ORIGIN");
    }
}
