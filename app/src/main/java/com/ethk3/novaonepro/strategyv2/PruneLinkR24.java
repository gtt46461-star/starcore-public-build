package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;

/** The component owns the numerical evidence. R06 addresses that component
 * without copying its mass. A later preparation is carried by the candidate
 * checkpoint, never by rewriting the original proposal. */
public final class PruneLinkR24 {
    static final String KIND="COMPONENT_VIEW_LINK",VIEW="R06",KEY="armPreparationR24",PROTOCOL="RETRAIN_REMOVED";
    private static final String VERSION="R06_ORIGINAL_ARM_1";
    private PruneLinkR24(){}
    static void check(boolean valid,String reason){if(!valid)throw new IllegalArgumentException("R06_"+reason);}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object raw){
        check(raw instanceof Map,"OBJECT");return (Map<String,Object>)raw;
    }
    static Map<String,Object> decode(String json){return map(JsonR27.parse(json));}
    static String text(Map<?,?> m,String key){
        Object raw=m.get(key);check(raw instanceof String,key);return (String)raw;
    }
    static long value(Map<?,?> m,String key){return ReportResearchConsumptionR343.num(m,key);}
    static void exact(Object a,Object b,String reason){check(JsonR27.write(a).equals(JsonR27.write(b)),reason);}
    static String hash(String s){return StatsR27.sha256(s);}
    static String id(ResearchContractR30R1 contract,String analysis,String path){
        return contract.key("PAIRED_COMPONENT_ANALYSIS_V1|"+analysis+"|"+path);
    }
    static String index(String run,String original,Map<String,Object> d,String analysis){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("version",VERSION);m.put("view",VIEW);m.put("run",run);
        m.put("protocol",PROTOCOL);m.put("productHash",hash(original));m.put("analysis",analysis);
        m.put("parentHash",map(d.get("sourceContract")).get("policy"));
        for(String k:Arrays.asList("componentPath","counterfactualHash","loss","mean","lower95","upper95","evaluatedIssues","completeBlocks"))
            m.put(k,d.get(k));
        return JsonR27.write(m);
    }

    static void append(ResearchWriteQueueR27.Batch b,ResearchContractR30R1 contract,String run,
                       Map<String,Object> details,String analysis){
        String original=JsonR27.write(details),path=text(details,"componentPath");
        String address=index(run,original,details,analysis);
        b.guardBefore(db->{
            try(Cursor q=db.rawQuery("SELECT 1 FROM r30r1_analysis_run WHERE run_id=?",new String[]{run})){
                if(q.moveToFirst())check(address.equals(reopen(db,run,original,contract.policyHash,path,analysis)),"RETRY_CHANGED");
            }
            return 0;
        });
        b.add("INSERT OR IGNORE INTO r30r1_research_measure VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",run,VIEW,KIND,contract.policyHash,
                PROTOCOL,contract.fromOrdinal,contract.throughOrdinal,0,null,null,null,address);
        final com.ethk3.novaonepro.DatabaseCoordinator.WriteCallable<Integer> last=b.after;
        b.after=db->{
            check(address.equals(reopen(db,run,original,contract.policyHash,path,analysis)),"WRITE_CHANGED");
            return last==null?0:last.call(db);
        };
    }

    private static String reopen(SQLiteDatabase db,String run,String original,String owner,String path,String analysis){
        String sql="SELECT x.payload_json,m.evaluated_calendar_issues,m.mean_gain,m.lower95,m.upper95 FROM r30r1_analysis_run r JOIN r30r1_research_measure m ON m.run_id=r.run_id "+
                "JOIN r30r1_research_measure x ON x.run_id=r.run_id WHERE r.run_id=? AND r.role='SELECT' AND r.status='COMMITTED' "+
                "AND r.policy_hash=? AND r.contract_hash=? AND r.summary_json=? AND m.kind='ATOM_PAIRED_GAIN' AND m.measure_key=? "+
                "AND m.parent_hash=r.policy_hash AND m.payload_json=r.summary_json AND m.block_id='REGISTERED_CALENDAR_BLOCKS' "+
                "AND m.from_ordinal=r.from_ordinal AND m.to_ordinal=r.through_ordinal AND x.from_ordinal=r.from_ordinal AND x.to_ordinal=r.through_ordinal "+
                "AND x.measure_key='R06' AND x.parent_hash=m.parent_hash AND x.kind=? AND x.block_id=? AND length(x.payload_json)<4096 "+
                "AND x.evaluated_calendar_issues=0 AND x.mean_gain IS NULL AND x.lower95 IS NULL AND x.upper95 IS NULL";
        try(Cursor c=db.rawQuery(sql,new String[]{run,owner,analysis,original,path,KIND,PROTOCOL})){
            check(c.moveToFirst(),"ORIGINAL_LINK");
            Map<String,Object> d=decode(original);
            check(c.getLong(1)==value(d,"evaluatedIssues"),"ORIGINAL_SUPPORT");
            int i=2;
            for(String k:Arrays.asList("mean","lower95","upper95")){
                Object v=d.get(k);
                check(v==null?c.isNull(i):!c.isNull(i)&&c.getDouble(i)==JsonR27.num(v),"ORIGINAL_GAIN");
                i++;
            }
            return c.getString(0);
        }
    }
    static String prepare(SQLiteDatabase db,EvalContextR27 ctx,String proposal,Map<String,Object> payload,
                          String original,Map<String,Object> details,int generation,long preparedAt){
        String path=text(payload,"componentPath"),analysis=text(payload,"analysisContractHash"),run=text(details,"runId");
        ResearchContractR30R1 contract=PairedReplayRunnerR30R1.contractParse(map(details.get("sourceContract")));
        check(PROTOCOL.equals(details.get("protocol"))&&run.equals(id(contract,analysis,path)),"PROTOCOL_OR_RUN");
        check(index(run,original,details,analysis).equals(reopen(db,run,original,contract.policyHash,path,analysis)),"INDEX");
        ResearchInputPinR30R1.requireRun(db,run);
        PairedReplayRunnerR30R1 restored=PairedReplayRunnerR30R1.restore(text(details,"checkpoint"),ctx);
        check(restored.complete()&&restored.protocol==PairedReplayRunnerR30R1.Protocol.RETRAIN_REMOVED&&
                restored.path.equals(path)&&restored.parent.policyHash().equals(contract.policyHash)&&
                restored.without.policyHash().equals(payload.get("candidateHash")),"ORIGINAL_ARMS");
        ResearchAdviceR30R1 decision=restored.advice();
        check(decision.action==ResearchAdviceR30R1.Action.PRUNE_COMPONENT&&proposal.equals(decision.proposalId)&&
                decision.analysisContractHash.equals(analysis)&&decision.evidenceKey.equals(payload.get("evidenceKey")),"NON_NEGATIVE_OR_DIFFERENT_ARM");
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("version",VERSION);m.put("run",run);m.put("proposal",proposal);m.put("parent",contract.policyHash);
        m.put("path",path);m.put("child",restored.without.policyHash());m.put("target","POSITION:"+restored.parent.position);
        m.put("original",hash(original));m.put("generation",generation);m.put("preparedAt",preparedAt);
        m.put("decisionOrdinal",Math.addExact(ctx.data.ordinals[ctx.data.size()-1],1));
        return JsonR27.write(m);
    }

    public static String details(SQLiteDatabase db,String run,String analysis,String dataset,Map<String,Object> frame){
        ResearchContractR30R1 c=PairedReplayRunnerR30R1.contractParse(map(frame.get("sourceContract")));
        String path=text(frame,"componentPath"),child=text(frame,"counterfactualHash");
        check(dataset.equals(c.datasetHash)&&c.policyHash.equals(frame.get("parentHash"))&&run.equals(frame.get("runId"))
                &&run.equals(id(c,analysis,path)),"FRAME_IDENTITY");
        String proposal=hash(c.key("PAIRED_COMPONENT_ADVICE_V1|"+analysis)+'|'+path+"|PRUNE_COMPONENT");
        StringBuilder note=new StringBuilder("父策略 ").append(c.policyHash).append("\n移除路径 ").append(path)
                .append("\n移除后候选 ").append(child).append("\n分析记录 ").append(run);
        try(Cursor q=db.rawQuery("SELECT state,substr(reason,1,320),payload_hash,CASE WHEN length(payload_json)<=262144 THEN payload_json END "+
                "FROM r30r1_proposal WHERE run_id=? AND parent_hash=? AND proposal_id=? AND kind='PRUNE_COMPONENT'",
                new String[]{run,c.policyHash,proposal})){
            if(!q.moveToFirst()){
                check(!"PRUNE_COMPONENT".equals(frame.get("advice")),"MISSING_PROPOSAL");
                return note+"\n未形成移除提案，未记录子代出生";
            }
            String state=q.getString(0),json=q.getString(3);
            check(proposal.equals(frame.get("proposalId"))&&json!=null&&hash(json).equals(q.getString(2)),"PROPOSAL_DIGEST");
            Map<String,Object> raw=decode(json);
            check(path.equals(raw.get("componentPath"))&&child.equals(raw.get("candidateHash"))&&
                    analysis.equals(raw.get("analysisContractHash")),"PROPOSAL_EDGE");
            note.append("\n提案 ").append(proposal).append("\n").append(state).append(" · ").append(q.getString(1));
            if(!"CONSUMED".equals(state))return note+"\n此提案尚无已验证的出生记录";
        }
        Map<String,Object> row=ReportResearchConsumptionR343.armReceipt(db,run,proposal);
        check(child.equals(row.get("child"))&&dataset.equals(row.get("dataset")),"CHILD_EDGE");
        note.append("\n已核对出生记录 · 第 ").append(value(row,"generation")).append(" 代\n子策略 ").append(child);
        try(Cursor q=db.rawQuery("SELECT state,substr(state_reason,1,320) FROM r27_policy WHERE policy_hash=? AND dataset_hash=?",
                new String[]{child,dataset})){
            check(q.moveToFirst(),"MISSING_CHILD");
            note.append("\n当前阶段 ").append(q.getString(0)).append(" · ").append(q.getString(1));
        }
        int seen=0;
        try(Cursor q=db.rawQuery("SELECT split,n_sched,n_act,hits,paired_u_mean,paired_u_lcb FROM r27_replay_score "+
                "WHERE policy_hash=? AND dataset_hash=? ORDER BY CASE split WHEN 'H_TRAIN' THEN 0 WHEN 'H_SELECT' THEN 1 ELSE 2 END LIMIT 3",
                new String[]{child,dataset})){
            while(q.moveToNext()){
                ++seen;
                note.append("\n历史 ").append(q.getString(0)).append(" · 机会 ").append(q.getLong(1))
                        .append(" · 命中 ").append(q.getLong(3)).append(" / ").append(q.getLong(2))
                        .append(" · 配对效用 ").append(q.getDouble(4)).append(" · 下界 ")
                        .append(q.isNull(5)?"未记录":String.valueOf(q.getDouble(5)));
            }
        }
        if(seen==0)note.append("\n暂无本数据集下的子代回放结果");
        return note+"\n出生与历史回放均不能证明未来有效。";
    }

    static String budget(String draft,long units){
        Map<String,Object> m=decode(draft);check(units>0,"EMPTY_BUDGET");m.put("budget",units);
        m.put("seal",hash(JsonR27.write(m)));return JsonR27.write(m);
    }

    static void verify(String run,String proposal,String child,int generation,Map<?,?> payload,
                       String original,String address,Map<String,Object> prep,PolicySpecR27 actual){
        Map<String,Object> d=decode(original),seal=new LinkedHashMap<>(prep);
        Object signed=seal.remove("seal");check(hash(JsonR27.write(seal)).equals(signed),"SEAL");
        String analysis=text(payload,"analysisContractHash"),path=text(payload,"componentPath");
        ResearchContractR30R1 c=PairedReplayRunnerR30R1.contractParse(map(d.get("sourceContract")));
        check(run.equals(id(c,analysis,path))&&run.equals(d.get("runId"))&&path.equals(d.get("componentPath"))&&
                PROTOCOL.equals(d.get("protocol"))&&Boolean.TRUE.equals(d.get("supported"))&&
                index(run,original,d,analysis).equals(address),"COMPONENT_EDGE");
        check(VERSION.equals(prep.get("version"))&&run.equals(prep.get("run"))&&proposal.equals(prep.get("proposal"))&&
                child.equals(prep.get("child"))&&c.policyHash.equals(prep.get("parent"))&&value(prep,"generation")==generation&&
                path.equals(prep.get("path"))&&hash(original).equals(prep.get("original"))&&value(prep,"budget")>0,"PREPARATION");
        c.requireAdvice(value(prep,"decisionOrdinal"),value(prep,"preparedAt"));
        PolicySpecR27 parent=PolicySpecR27.parse(text(d,"parent"));
        PolicySpecR27 reduced=DirectedResearchPolicyR30R1.counterfactualR31(parent,path,generation);
        check(parent.policyHash().equals(c.policyHash)&&child.equals(reduced.policyHash())&&child.equals(actual.policyHash())&&
                actual.position==parent.position&&("POSITION:"+parent.position).equals(prep.get("target"))&&
                child.equals(d.get("counterfactualHash"))&&child.equals(payload.get("candidateHash"))&&
                child.equals(PolicySpecR27.parse(text(payload,"candidate")).policyHash())&&actual.meta!=null&&
                "MEASURED_PRUNE".equals(actual.meta.operator)&&actual.meta.generation==generation&&
                Collections.singletonList(c.policyHash).equals(actual.meta.parents),"NOT_ORIGINAL_REMOVAL");
        String advice=c.key("PAIRED_COMPONENT_ADVICE_V1|"+analysis);
        check(advice.equals(payload.get("evidenceKey"))&&hash(advice+'|'+path+"|PRUNE_COMPONENT").equals(proposal),"PROPOSAL");
        check(value(d,"evaluatedIssues")>=200&&value(d,"completeBlocks")>=4&&
                value(d,"evaluatedIssues")==64L*value(d,"completeBlocks"),"SUPPORT");
        double lo=JsonR27.num(d.get("lower95")),hi=JsonR27.num(d.get("upper95")),mean=JsonR27.num(d.get("mean"));
        check(Double.isFinite(lo)&&Double.isFinite(hi)&&Double.isFinite(mean)&&lo<=mean&&mean<=hi&&hi<0,"BOUND");
        check(("selector".equals(path)?"OPPORTUNITY_K3_UTILITY_LOSS":"MULTICLASS_BRIER_HALF").equals(d.get("loss")),"LOSS");
    }

    /** Called by the original post-BORN writer only. The old proposal
     * and its stored hash remain unchanged. The contract below is merged
     * in memory and its address and preparation accompany the receipt. */
    static Map<?,?> action(SQLiteDatabase db,String run,String proposal,String child,int generation,Map<?,?> raw,
                           String original,String preparation,Map<String,Object> link){
        if(preparation==null){
            if(raw.containsKey("analysisContractHash")&&raw.containsKey("componentPath"))
                throw new IllegalArgumentException("R06_PREPARATION_REQUIRED");
            return raw;
        }
        Map<String,Object> prep=decode(preparation),d=decode(original),c=map(d.get("sourceContract"));
        String address=reopen(db,run,original,text(c,"policy"),text(raw,"componentPath"),text(raw,"analysisContractHash"));
        try(Cursor q=db.rawQuery("SELECT spec_json FROM r27_policy WHERE policy_hash=? AND dataset_hash=? AND birth_generation=? AND state='BORN'",
                new String[]{child,text(c,"dataset"),Integer.toString(generation)})){
            check(q.moveToFirst(),"NOT_BORN");
            verify(run,proposal,child,generation,raw,original,address,prep,PolicySpecR27.parse(q.getString(0)));
        }
        try(Cursor q=db.rawQuery("SELECT spec_json FROM r27_policy WHERE policy_hash=? AND dataset_hash=?",
                new String[]{text(c,"policy"),text(c,"dataset")})){
            check(q.moveToFirst()&&PolicySpecR27.parse(q.getString(0)).policyHash().equals(c.get("policy")),"PARENT_DATASET");
        }
        Map<String,Object> plan=new LinkedHashMap<>();
        plan.put("version",ResearchConsumptionStoreR31.VERSION);plan.put("datasetHash",c.get("dataset"));plan.put("sourceRevision",c.get("revision"));
        plan.put("sourceViews",Collections.singletonMap(run,VIEW));plan.put("sourceContracts",Collections.singletonMap(run,c));
        plan.put("sourceHashes",Collections.singletonMap(run,hash(original)));plan.put("sourceInputs",Collections.singletonMap(run,c.get("input")));
        for(String k:Arrays.asList("target","decisionOrdinal","budget","preparedAt"))plan.put(k,prep.get(k));
        plan.put("beforeHash",c.get("policy"));plan.put("usages",Collections.singletonList("MEASURED_PRUNE"));
        Map<String,Object> product=new LinkedHashMap<>(map(raw));product.put("actionContractR31",plan);
        link.put(KEY,prep);link.put("componentIndexR24",hash(address));
        return product;
    }
}
