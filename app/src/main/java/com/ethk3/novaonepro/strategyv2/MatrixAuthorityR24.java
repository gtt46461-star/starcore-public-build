package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** Original typed record, measure and snapshot must agree. A cache is only
 * a lookup hint. Bad content invalidates this one frame, never a sibling. */
final class MatrixAuthorityR24 {
    private MatrixAuthorityR24(){}
    private static final String CURRENT=BuildConfig.SOURCE_COMMIT_R26;
    private static final String JOIN=" FROM research_matrix_snapshot_r930 s "
        +" JOIN r30r1_analysis_run r ON r.run_id=? AND r.contract_hash=s.matrix_hash "
        +" AND r.dataset_hash=s.bundle_hash AND r.policy_hash=s.graph_hash AND r.source_revision=s.source_revision "
        +" AND r.role=s.role AND r.status='COMMITTED' AND r.recorded_at=s.frozen_at "
        +" JOIN r30r1_research_measure m ON m.run_id=r.run_id AND m.measure_key='MATRIX:'||s.kind "
        +" AND m.parent_hash=r.policy_hash AND m.kind='MATRIX_'||s.kind AND m.block_id='TYPED_MATRIX_ORIGINAL_SOURCE' "
        +" AND m.from_ordinal=r.from_ordinal AND m.to_ordinal=r.through_ordinal AND m.evaluated_calendar_issues=0 "
        +" AND m.mean_gain IS NULL AND m.lower95 IS NULL AND m.upper95 IS NULL AND m.payload_json=r.summary_json "
        +" WHERE s.matrix_hash=? AND s.snapshot_hash=s.matrix_hash AND s.kind=? AND s.producer_version=? "
        +" AND s.model_hash=s.graph_hash AND s.created_at=s.frozen_at AND s.input_stage='TYPED_RESEARCH' "
        +" AND length(CAST(s.payload_json AS BLOB)) BETWEEN 2 AND 262144 "
        +" AND length(CAST(r.summary_json AS BLOB)) BETWEEN 2 AND 264192";
    static String run(String matrixHash,String source){
        return StatsR27.sha256("MATRIX_TYPED_ORIGINAL_RUN1|"+matrixHash+'|'+source);
    }
    // The original was parsed and replayed before preparing the proposal.
    // Recheck the immutable bytes and indexed owner in the BORN transaction.
    static void requireOriginal(SQLiteDatabase db,String run,String kind,String digest,String original){
        equal(run(digest,CURRENT),run,"BIRTH_RUN");
        try(Cursor q=db.rawQuery("SELECT s.payload_json,r.summary_json,s.analysis_run_id"+JOIN+
                " AND r.source_commit=? AND s.present_cells>0",new String[]{run,digest,kind,MatrixTensorR30R1.VERSION,CURRENT})){
            check(q.moveToFirst(),"BIRTH_SNAPSHOT");
            equal(digest,StatsR27.sha256(q.getString(0)),"BIRTH_DIGEST");
            equal(original,q.getString(1),"BIRTH_ORIGINAL");
            if(!kind.equals("COUNTERFACTUAL"))equal(run,q.getString(2),"BIRTH_OWNER");
        }
    }
    private static final String READ="SELECT s.payload_json,s.target_issue,s.max_source_issue,s.input_hash,"
        +"s.present_cells,s.analysis_run_id,r.dataset_hash,r.policy_hash,r.role,r.source_commit,r.source_revision,"
        +"r.from_ordinal,r.through_ordinal,r.summary_json,r.recorded_at"+JOIN;

    static Map<?,?> reopen(SQLiteDatabase db,String kind,String matrix,String source,String expectOriginal){
        hash(matrix);
        String run=run(matrix,source);
        try(Cursor c=db.rawQuery(READ,new String[]{run,matrix,kind,MatrixTensorR30R1.VERSION})){
            check(c.moveToFirst(),"NO_ORIGINAL");
            String payload=c.getString(0),summary=c.getString(13);
            if(expectOriginal!=null)equal(expectOriginal,summary,"MEASURE_CHANGED");
            equal(matrix,StatsR27.sha256(payload),"DIGEST");
            equal(source,c.getString(9),"SOURCE_CHANGED");
            Map<?,?> frame=map(JsonR27.parse(payload));
            equal(payload,JsonR27.write(frame),"CANONICAL");
            equal(source,frame.get("sourceCommitR24"),"SOURCE_VERSION");
            MatrixContractR24 v=new MatrixContractR24(kind,frame);
            equal(c.getString(1),frame.get("effectiveAfterIssue"),"EFFECTIVE");
            equal(c.getString(2),frame.get("inputThrough"),"THROUGH");
            equal(c.getString(3),frame.get("inputHash"),"INPUT");
            check(c.getInt(4)==v.total&&v.total>0,"COVERAGE");
            Object origin=v.details.get("runId");
            equal(origin==null?run:origin,c.getString(5),"ANALYSIS_RUN");
            equal(v.dataset,c.getString(6),"OWNER_DATASET");equal(v.policy,c.getString(7),"OWNER_POLICY");
            equal(v.role,c.getString(8),"OWNER_ROLE");
            check(c.getLong(10)==v.revision&&c.getLong(11)==v.through&&c.getLong(12)==v.through,"OWNER_REVISION");
            check(c.getLong(14)>0,"OBSERVED_AT");
            if(kind.equals("COUNTERFACTUAL")||kind.equals("COUNTER_EVIDENCE")||kind.equals("CAUSAL_SUPPORT"))
                MatrixCounterR24.reopen(db,v,source,c.getLong(14));
            if(kind.equals("EVOLUTION_CREDIT"))MatrixCreditR24.reopen(db,v,source,c.getLong(14));
            if(kind.equals("TEMPORAL_PRECEDENCE"))MatrixTemporalR24.reopen(db,v,source,c.getLong(14));
            Map<?,?> record=map(JsonR27.parse(summary));
            equal(summary,JsonR27.write(record),"RUN_CANONICAL");
            equal(matrix,record.get("matrixHash"),"ORIGINAL_MATRIX");
            equal(matrix,record.get("inputHash"),"ORIGINAL_INPUT");
            equal(origin,record.get("originalAnalysisRun"),"ORIGINAL_RUN");
            equal(frame,record.get("frame"),"FRAME");
            Map<?,?> owner=map(record.get("sourceContract"));
            equal(v.dataset,owner.get("dataset"),"DATASET");equal(v.policy,owner.get("policy"),"POLICY");
            equal(v.role,owner.get("role"),"ROLE");
            equal(FrozenConfirmationR30.currentSemantics(),owner.get("abi"),"SEMANTICS");
            equal(source,owner.get("source"),"COMMIT");equal(matrix,owner.get("input"),"ORIGINAL_HASH");
            check(v.through==number(owner.get("from"))&&v.through==number(owner.get("through"))
                    &&v.revision==number(owner.get("revision"))&&c.getLong(14)==number(owner.get("available")),"BOUNDARY");
            return frame;
        }
    }

    static void action(SQLiteDatabase db,EvalContextR27 ctx,String view,String run,String original,
                       String matrix,long revision,long recorded,long prepared,MatrixForecastR35 forecasts){
        String kind=view.substring("MATRIX:".length());
        equal(run(matrix,CURRENT),run,"CONSUMER_RUN");
        Map<?,?> frame=reopen(db,kind,matrix,CURRENT,original);
        equal(ctx.data.datasetHash,frame.get("datasetHash"),"ACTIVE_DATASET");
        check(number(frame.get("sourceRevision"))==revision&&recorded<=prepared,"ACTIVE_REVISION");
        long through=number(frame.get("inputThroughOrdinal"));
        check(through<=ctx.data.ordinals[ctx.split.selectTo-1],"FUTURE");
        if(kind.equals("FEEDBACK")||kind.equals("STUDENT_ERROR")){
            Map<?,?> m=map(map(frame.get("details")).get(ActLedgerR24.KEY));
            ActLedgerR24.require(m,ctx.data.datasetHash,hash(frame.get("policyHash")),revision,CURRENT,ctx);
        }
        if("INVARIANCE".equals(kind)){
            int a=ctx.split.trainFrom,b=ctx.split.trainTo;
            check(a>=0&&b>a&&b<=ctx.split.selectFrom,"ACTIVE_TRAIN_RANGE");
            for(Object record:list(map(frame.get("details")).get("transforms"))){
                Map<?,?> pair=map(record);
                check(number(pair.get("trainingFrom"))==ctx.data.ordinals[a]
                        &&number(pair.get("trainingThrough"))==ctx.data.ordinals[b-1]
                        &&number(pair.get("trainingRows"))==b-a,"ACTIVE_TRAIN_WINDOW");
            }
        }
        MatrixOriginalR35.verify(kind,frame,ctx);
        if(detailsCalendar(frame)){
            Map<?,?> d=map(frame.get("details"));
            int start=MatrixResearchR30R1.STUDENT_KINDS_R31.contains(kind)
                    ||MatrixResearchR30R1.SOURCE_ONLY_KINDS_R31.contains(kind)
                    ?Math.max(ctx.split.selectFrom,ctx.split.selectTo-256):ctx.split.selectFrom;
            check(start<ctx.split.selectTo&&ctx.data.ordinals[start]==number(d.get("fromOrdinal"))
                    &&ctx.split.selectTo-start==number(d.get("calendarIssues"))
                    &&through==ctx.data.ordinals[ctx.split.selectTo-1],"ACTIVE_CALENDAR");
        }
        forecasts.verify(kind,frame);
    }
    private static boolean detailsCalendar(Map<?,?> frame){
        return map(frame.get("details")).containsKey("calendarIssues");
    }
    private static final String OBSERVATION="MATRIX_OBSERVATION_R24";
    private static String waitingFrame(Map<?,?> receipt){
        Map<String,Object> fields=new LinkedHashMap<>();
        for(String name:Arrays.asList("matrixId","inputIdentity","datasetHash","sourceRevision","role","producerVersion",
                "status","statusR31","reason","sourceCommitR24","semanticsR24","windowStartR24","windowEndR24"))
            fields.put(name,receipt.get(name));
        return JsonR27.write(fields);
    }
    static void appendWait(ResearchWriteQueueR27.Batch b,EvalContextR27 ctx,Map<String,Object> receipt,long at){
        receipt.put("windowStartR24",ctx.data.ordinals[ctx.split.selectFrom]);
        receipt.put("windowEndR24",ctx.data.ordinals[ctx.split.selectTo-1]);
        String original=waitingFrame(receipt);
        String hash=StatsR27.sha256(original);
        receipt.put("waitingObservationR24",hash);
        b.add("INSERT OR IGNORE INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",hash,ctx.data.datasetHash,
                StatsR27.sha256(OBSERVATION),receipt.get("role"),CURRENT,receipt.get("sourceRevision"),
                receipt.get("windowStartR24"),receipt.get("windowEndR24"),hash,OBSERVATION,original,at);
    }
    static boolean waiting(SQLiteDatabase db,String kind,Map<?,?> receipt,String dataset,long revision){
        String hash=hash(receipt.get("waitingObservationR24"));
        String frame=waitingFrame(receipt);
        if(!("R930:"+kind).equals(receipt.get("matrixId"))||!CURRENT.equals(receipt.get("sourceCommitR24"))
                ||!FrozenConfirmationR30.currentSemantics().equals(receipt.get("semanticsR24"))
                ||!MatrixTensorR30R1.VERSION.equals(receipt.get("producerVersion"))
                ||!dataset.equals(receipt.get("datasetHash"))||revision!=number(receipt.get("sourceRevision"))
                ||receipt.get("matrixHash")!=null||!hash.equals(StatsR27.sha256(frame)))return false;
        try(Cursor c=db.rawQuery("SELECT from_ordinal,through_ordinal,role,summary_json FROM r30r1_analysis_run r "
                +"WHERE run_id=? AND status=? AND source_commit=? AND dataset_hash=? AND source_revision=? "
                +"AND contract_hash=run_id AND policy_hash=? AND ("+ResearchInputPinR30R1.validRunSql("r")+")",
                new String[]{hash,OBSERVATION,CURRENT,dataset,String.valueOf(revision),StatsR27.sha256(OBSERVATION)})){
            return c.moveToFirst()&&c.getLong(0)==number(receipt.get("windowStartR24"))
                    &&c.getLong(1)==number(receipt.get("windowEndR24"))&&c.getString(2).equals(receipt.get("role"))
                    &&frame.equals(c.getString(3));
        }
    }
    static boolean canSkip(SQLiteDatabase db,String kind,String identity,Map<?,?> receipt,String dataset,long revision){
        if(!MatrixResearchR30R1.decidedR31(receipt,identity)||!CURRENT.equals(receipt.get("sourceCommitR24"))
                ||!FrozenConfirmationR30.currentSemantics().equals(receipt.get("semanticsR24"))||!MatrixTensorR30R1.VERSION.equals(receipt.get("producerVersion"))
                ||!dataset.equals(receipt.get("datasetHash"))||!("R930:"+kind).equals(receipt.get("matrixId")))return false;
        try{
            if(revision!=number(receipt.get("sourceRevision")))return false;
            if("WAITING_STUDENT".equals(receipt.get("statusR31"))){
                return MatrixResearchR30R1.STUDENT_KINDS_R31.contains(kind)
                        &&"MATRIX_ORIGINAL_STUDENT_UNAVAILABLE".equals(receipt.get("reason"))
                        &&waiting(db,kind,receipt,dataset,revision);
            }
            if(!"PRODUCED".equals(receipt.get("statusR31"))||!"PRODUCED".equals(receipt.get("status"))
                    ||receipt.get("reason")!=null)return false;
            String matrix=hash(receipt.get("matrixHash"));
            equal(run(matrix,CURRENT),receipt.get("originalResearchRun"),"RECEIPT_RUN");
            Map<?,?> frame=reopen(db,kind,matrix,CURRENT,null);
            return dataset.equals(frame.get("datasetHash"))&&revision==number(frame.get("sourceRevision"))
                    &&identity.equals(frame.get("dependencyR24"))&&frame.get("rows").equals(receipt.get("axisRows"))
                    &&frame.get("columns").equals(receipt.get("axisColumns"))
                    &&number(frame.get("presentCells"))==number(receipt.get("presentCells"));
        }catch(IllegalArgumentException|IndexOutOfBoundsException|ClassCastException invalid){
            return false;
        }
    }

    /** Short publication check, executed only after all INSERT OR IGNORE statements.
     * A conflicting immutable row cannot be reported as a successful new tensor. */
    static void published(SQLiteDatabase db,MatrixTensorR30R1.Tensor t,String run){
        try(Cursor c=db.rawQuery("SELECT 1"+JOIN+" AND s.payload_json=? AND s.analysis_run_id=? "
                +"AND r.source_commit=? AND s.input_hash=? AND s.present_cells=? AND s.bundle_hash=? "
                +"AND s.target_issue=? AND s.max_source_issue=? AND s.graph_hash=? AND r.through_ordinal=? "
                +"AND r.from_ordinal=r.through_ordinal AND r.source_revision=? AND r.role=?",
                new String[]{run,t.hash,t.kind,MatrixTensorR30R1.VERSION,t.payload,t.analysisRun==null?run:t.analysisRun,
                    CURRENT,t.inputHash,Integer.toString(t.presentCells),t.datasetHash,t.targetIssue,t.throughIssue,t.policyHash,
                    Long.toString(t.throughOrdinal),Long.toString(t.revision),t.role})){
            if(!c.moveToFirst())throw new ResearchStoreR30R1.StaleResearch();
        }
    }
}
