package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/** Historical construction receipt. No history row supplies a prospective
 * utility or increments the independent e-process. */
final class ControlOriginR24 {
    static final String KEY="independentControlsR24";
    static final String BASE="CONTROL_I00",SHUFFLED="CONTROL_NULL";
    static boolean requested(FrozenConfirmationR30.Task t){
        return t.i00!=null||t.nullPolicy!=null||t.nullRequired;
    }
    static boolean complete(FrozenConfirmationR30.Task t){
        if(!t.nullRequired||t.i00==null||t.nullPolicy==null||t.champion.control||t.champion.shuffled||
                !t.i00.control||t.i00.shuffled||t.i00.labelSeed!=0||!t.nullPolicy.control||!t.nullPolicy.shuffled||
                t.selectionProcessR31==null||!t.datasetHash.equals(t.champion.evaluationDatasetHash)
                ||!t.datasetHash.equals(t.i00.evaluationDatasetHash)||t.datasetHash.equals(t.nullPolicy.evaluationDatasetHash)
                ||!ResearchDutyR24.hex(t.nullPolicy.evaluationDatasetHash)||
                new HashSet<>(Arrays.asList(t.champion.policyHash,t.i00.policyHash,t.nullPolicy.policyHash)).size()!=3)return false;
        var random=t.i00.spec();
        return random.rule==PolicySpecR27.Rule.RANDOM&&"I00".equals(random.meta.idea)&&"randu".equals(random.ast.op)
                &&random.rate>0&&random.rate<=1&&t.champion.spec().rule!=PolicySpecR27.Rule.RANDOM
                &&t.frozenAt>0&&t.block>=0&&t.from>=0&&t.to>t.from;
    }
    static String trace(FrozenConfirmationR30.Task t,ReplayEvaluatorR27.Trace rows){
        return StatsR27.sha256(FrozenConfirmationStoreR30.encode(t,rows));
    }
    static String digest(FrozenConfirmationR30.Task t,String candidate,String baseline,String shuffled){
        return FreezeReturnR24.hash("R24_CONFIRMED_CONTROL_SOURCE_1",t.key,StatsR27.sha256(t.json()),t.datasetHash,
                t.i00.experimentId,t.nullPolicy.experimentId,t.nullPolicy.labelSeed,t.nullPolicy.evaluationDatasetHash,
                t.block,t.from,t.to,candidate,baseline,shuffled);
    }
    static void record(FrozenConfirmationR30.Task t,EvalContextR27 ctx,Map<String,Object> report,
                       ReplayEvaluatorR27.Trace candidate,String baseline,String shuffled){
        if(!complete(t)||baseline==null||shuffled==null||!PairedEnrollmentR24.exactPacket(t,ctx.data))return;
        // The read owner checked the permutation on the frozen TRAIN/SELECT
        // range. Never shuffle the subsequent confirmation or future targets.
        report.put(KEY,digest(t,trace(t,candidate),baseline,shuffled));
    }
    private static String trace(SQLiteDatabase db,FrozenConfirmationR30.Task t,FrozenConfirmationR30.Policy p,long done){
        try(Cursor c=db.rawQuery("SELECT policy_hash,temperature,trace_json,trace_hash,recorded_at "+
                "FROM r30_confirm_trace WHERE experiment_id=? AND dataset_hash=? AND block_id=? "+
                "AND length(CAST(trace_json AS BLOB)) BETWEEN 2 AND 524288",
                new String[]{p.experimentId,t.datasetHash,String.valueOf(t.block)})){
            if(!c.moveToFirst()||!p.policyHash.equals(c.getString(0))||Double.compare(p.temperature,c.getDouble(1))!=0
                    ||c.getLong(4)>done||!ConfirmReadStoreR30.committed(db,t,p,c.getLong(4))
                    ||!StatsR27.sha256(c.getString(2)).equals(c.getString(3)))return null;
            return c.getString(3);
        }
    }
    final String proof,report,packet;
    final long done;
    private ControlOriginR24(String proof,String report,String packet,long done){
        this.proof=proof;this.report=report;this.packet=packet;this.done=done;
    }
    /** Only the completed registration worker reads the three traces. Save
     * their identity before entering the writer and check for concurrent edits. */
    static ControlOriginR24 read(SQLiteDatabase db,FrozenConfirmationR30.Task t){
        if(!complete(t))return null;
        try(Cursor c=db.rawQuery("SELECT packet_json,result_json,completed_at,created_at FROM r30_frozen_confirm "+
                "WHERE task_key=? AND state='DONE' AND verified=1 AND policy_hash=? AND dataset_hash=? AND block_id=?",
                new String[]{t.key,t.champion.policyHash,t.datasetHash,String.valueOf(t.block)})){
            if(!c.moveToFirst()||!t.json().equals(c.getString(0))||c.getLong(3)<t.frozenAt
                    ||c.getLong(2)<c.getLong(3)||c.getLong(2)>System.currentTimeMillis())return null;
            String report=c.getString(1);
            var result=MetricEvaluatorR29.map(JsonR27.parse(report));
            if(!Boolean.TRUE.equals(result.get("verified"))||!"COMPLETED".equals(result.get("status"))
                    ||!Boolean.TRUE.equals(result.get("confirmationOutsideEvolution"))||!t.key.equals(result.get("taskKey"))
                    ||!t.datasetHash.equals(result.get("datasetHash"))||PairedEnrollmentR24.n(result,"holdoutBlock")!=t.block
                    ||PairedEnrollmentR24.n(result,"frozenAt")!=t.frozenAt||!(result.get(KEY) instanceof String))return null;
            long done=c.getLong(2);
            String a=trace(db,t,t.champion,done),b=trace(db,t,t.i00,done),z=trace(db,t,t.nullPolicy,done);
            if(a==null||b==null||z==null)return null;
            String proof=digest(t,a,b,z);
            return proof.equals(result.get(KEY))?new ControlOriginR24(proof,report,c.getString(0),done):null;
        }
    }
    boolean current(SQLiteDatabase db,FrozenConfirmationR30.Task t,long at,String head,long first){
        var s=t.selectionProcessR31;
        if(s==null||at<done||!FrozenConfirmationR30.currentSemantics().equals(t.researchSemanticHash)
                ||!PairedEnrollmentR24.usable(s,com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1(head),first)
                ||!t.datasetHash.equals(s.get("datasetHash"))||t.generation!=PairedEnrollmentR24.n(s,"generation")
                ||!t.sourceCommit.equals(s.get("sourceCommit"))||!t.researchSemanticHash.equals(s.get("semanticAbi"))
                ||!ImprovementStoreR31.VERSION.equals(s.get("protocol"))||!(s.get("selectionStateSha256") instanceof String)
                ||!ResearchDutyR24.hex((String)s.get("selectionStateSha256")))return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM r30_frozen_confirm WHERE task_key=? AND result_json=? AND packet_json=?"+
                " AND state='DONE' AND verified=1 AND completed_at=?",new String[]{t.key,report,packet,String.valueOf(done)})){
            return c.moveToFirst();
        }
    }
}
