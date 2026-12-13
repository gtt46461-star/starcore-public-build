package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** All three component-removal products resolve the same measured original.
 * Replay the fixed per-issue loss pairs before trusting a signed effect. */
final class MatrixCounterR24 {
    private MatrixCounterR24(){}
    private static final String Q="SELECT r.run_id,m.measure_key,r.policy_hash,m.payload_json,r.from_ordinal,r.through_ordinal,"
            +"r.recorded_at,r.contract_hash,m.evaluated_calendar_issues,m.mean_gain,m.lower95,m.upper95 "
            +"FROM r30r1_research_measure m JOIN r30r1_analysis_run r ON r.run_id=m.run_id "
            +"WHERE m.kind='ATOM_PAIRED_GAIN' AND r.role='SELECT' AND r.status='COMMITTED' "
            +"AND m.block_id='REGISTERED_CALENDAR_BLOCKS' AND r.dataset_hash=? AND r.source_revision=? AND r.source_commit=? "
            +"AND r.policy_hash=m.parent_hash AND r.summary_json=m.payload_json AND m.from_ordinal=r.from_ordinal "
            +"AND m.to_ordinal=r.through_ordinal AND length(CAST(r.summary_json AS BLOB)) BETWEEN 2 AND 2097152 ";
    private static void match(Double x,Object measured,Cursor q,int index){
        if(x==null)check(measured==null&&q.isNull(index),"PAIR_NULL");
        else check(!q.isNull(index)&&Math.abs(real(measured)-x)<=1e-12&&Math.abs(q.getDouble(index)-x)<=1e-12,"PAIR_GAIN");
    }
    @SuppressWarnings("unchecked")
    private static Map<String,Object> read(Cursor q,String dataset,long revision,String source,long now){
        String run=q.getString(0),path=q.getString(1),parent=q.getString(2);
        String original=q.getString(3);
        Map<String,Object> row=(Map<String,Object>)map(JsonR27.parse(original));
        equal(hash(row.get("runId")),run,"PAIR_RUN");
        equal(path,row.get("componentPath"),"PAIR_PATH");
        Map<?,?> c=map(row.get("sourceContract"));
        equal(dataset,c.get("dataset"),"PAIR_DATASET");
        equal(source,c.get("source"),"PAIR_SOURCE");
        equal(parent,c.get("policy"),"PAIR_POLICY");
        equal("SELECT",c.get("role"),"PAIR_ROLE");
        equal(FrozenConfirmationR30.currentSemantics(),c.get("abi"),"PAIR_ABI");
        long from=number(c.get("from")),through=number(c.get("through")),recorded=q.getLong(6);
        check(number(c.get("revision"))==revision&&number(c.get("available"))>0&&number(c.get("available"))<=recorded
                &&recorded<=now&&from==q.getLong(4)&&through==q.getLong(5)&&from>=0&&through>=from
                &&through-from<=1000000,"PAIR_TIME");
        hash(c.get("input"));
        ResearchContractR30R1 contract=PairedReplayRunnerR30R1.contractParse(c);
        check(row.get("checkpoint") instanceof String,"PAIR_CHECKPOINT");
        Map<?,?> state=map(JsonR27.parse((String)row.get("checkpoint")));
        equal(PairedReplayRunnerR30R1.VERSION,state.get("version"),"PAIR_VERSION");
        equal(state.remove("stateHash"),StatsR27.sha256(JsonR27.write(state)),"PAIR_STATE");
        equal(c,state.get("contract"),"PAIR_CONTRACT");
        equal(path,state.get("path"),"PAIR_PATH");
        equal(row.get("parent"),state.get("parent"),"PAIR_SPEC");
        check(state.get("parent") instanceof String&&state.get("without") instanceof String,"PAIR_PROGRAM");
        PolicySpecR27 policy=PolicySpecR27.parse((String)state.get("parent"));
        PolicySpecR27 without=PolicySpecR27.parse((String)state.get("without"));
        equal(parent,policy.policyHash(),"PAIR_PARENT");
        equal(hash(row.get("counterfactualHash")),without.policyHash(),"PAIR_CHILD");
        equal(DirectedResearchPolicyR30R1.counterfactualR31(policy,path,Math.toIntExact(number(state.get("generation")))).policyHash(),without.policyHash(),"PAIR_REMOVAL");

        long size=number(state.get("blockPeriods"));
        check(size>=1&&size<=10000,"PAIR_BLOCK");
        ResearchGainR30R1.Loss loss="selector".equals(path)?ResearchGainR30R1.Loss.OPPORTUNITY_K3_UTILITY_LOSS:
                ResearchGainR30R1.Loss.MULTICLASS_BRIER_HALF;
        equal(loss.name(),row.get("loss"),"PAIR_TARGET");
        ResearchGainR30R1 g=new ResearchGainR30R1(from,through,(int)size,4,200,loss);
        long prior=-1;
        List<?> observations=list(state.get("observations"));
        check(observations.size()<=10000&&observations.size()<=number(state.get("cursor")),"PAIR_SIZE");
        for(Object point:observations){
            List<?> observation=list(point);
            check(observation.size()==3,"PAIR_COLUMNS");
            long ordinal=number(observation.get(0));
            check(ordinal>prior,"PAIR_ORDER");prior=ordinal;
            g.add(ordinal,real(observation.get(1)),real(observation.get(2)));
        }
        ResearchGainR30R1.Estimate e=g.estimate();
        equal(e.analysisContractHash,q.getString(7),"PAIR_ESTIMATOR");
        equal(contract.key("PAIRED_COMPONENT_ANALYSIS_V1|"+e.analysisContractHash+'|'+path),run,"PAIR_OWNER");
        equal(e.status,row.get("status"),"PAIR_STATUS");
        equal(e.supported(),row.get("supported"),"PAIR_SUPPORT");
        check(e.evaluatedIssues==q.getLong(8)&&e.evaluatedIssues==number(row.get("evaluatedIssues"))
                &&e.completeBlocks==number(row.get("completeBlocks"))&&e.missingIssues==number(row.get("missingIssues"))
                &&e.excludedTailIssues==number(row.get("excludedTailIssues")),"PAIR_N");
        equal(JsonR27.write(g.blocks()),JsonR27.write(row.get("blocks")),"PAIR_BLOCKS");
        match(e.meanBlockGain,row.get("mean"),q,9);
        match(e.lower95,row.get("lower95"),q,10);
        match(e.upper95,row.get("upper95"),q,11);
        return row;
    }
    private static void compact(Map<String,Object> row){
        row.remove("checkpoint");
        row.put("sourceRun",row.get("runId"));
    }

    static List<Map<String,Object>> sources(SQLiteDatabase db,EvalContextR27 ctx,long revision,boolean counter){
        String dataset=ctx.data.datasetHash,source=BuildConfig.SOURCE_COMMIT_R26;
        ResearchInputPinR30R1.requireReady(db);
        List<Map<String,Object>> rows=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        String sql=Q+" AND ("+ResearchInputPinR30R1.validRunSql("r")+")"
                +" AND r.from_ordinal=? AND r.through_ordinal=? ORDER BY r.recorded_at DESC,r.run_id DESC LIMIT 16";
        String[] args={dataset,String.valueOf(revision),source,String.valueOf(ctx.data.ordinals[ctx.split.selectFrom]),
                String.valueOf(ctx.data.ordinals[ctx.split.selectTo-1])};
        long now=System.currentTimeMillis();
        try(Cursor q=db.rawQuery(sql,args)){
            while(rows.size()<8&&q.moveToNext()){
                if(CooperativeContinuationR26.installed()&&!db.inTransaction())CooperativeContinuationR26.poll();
                String key=q.getString(2)+":"+q.getString(1);
                // Only the latest observation of a component may speak for it.
                // Never search back to an old negative result after improvement.
                if(!seen.add(key))continue;
                if(counter&&(q.isNull(11)||q.getDouble(11)>=0))continue;
                Map<String,Object> p=read(q,dataset,revision,source,now);
                compact(p);
                rows.add(p);
            }
        }
        return rows;
    }
    static void reopen(SQLiteDatabase db,MatrixContractR24 v,String source,long now){
        ResearchInputPinR30R1.requireReady(db);
        boolean direct=v.kind.equals("COUNTERFACTUAL");
        List<?> rows=direct?Collections.singletonList(v.details):list(v.details.get("sourceReceipts"));
        String sql=Q+" AND ("+ResearchInputPinR30R1.validRunSql("r")+") AND r.run_id=? AND m.measure_key=?";
        for(Object o:rows){
            if(CooperativeContinuationR26.installed()&&!db.inTransaction())CooperativeContinuationR26.poll();
            Map<?,?> p=map(o);
            String[] args={v.dataset,String.valueOf(v.revision),source,hash(p.get("runId")),String.valueOf(p.get("componentPath"))};
            try(Cursor q=db.rawQuery(sql,args)){
                check(q.moveToFirst(),"MISSING_PAIR");
                Map<String,Object> original=read(q,v.dataset,v.revision,source,now);
                if(!direct)compact(original);
                equal(original,p,"PAIRED_ORIGINAL");
            }
        }
    }
}
