package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BudgetedQueryR927;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;
import static com.ethk3.novaonepro.strategyv2.FrozenConfirmationStoreR30.*;

/** The R11 detail recomputes the historical comparison without evaluating a policy
 * on the holdout again. A recorded abstention has zero utility. Unknowns stay unknown. */
final class ConfirmationReadR24 {
    private ConfirmationReadR24(){}
    private static final String COLUMNS="SELECT task_key,policy_hash,state,verified,registration_state,"
            +"registration_experiment_id,result_json,dataset_hash FROM r30_frozen_confirm";
    private static final String FILTER=" WHERE task_key=? OR policy_hash=? OR dataset_hash=? OR registration_experiment_id=?";
    private static void require(boolean ok,String reason){
        if(!ok)throw new IllegalArgumentException("R11_"+reason);
    }
    private static Map<?,?> fields(Object obj){
        return obj instanceof Map?(Map<?,?>)obj:Collections.emptyMap();
    }
    private static Map<?,?> source(Map<String,Object> row){
        return fields(fields(row.get("result")).get("pairedImprovementR31"));
    }

    static void page(SQLiteDatabase db,Map<String,Object> f,String filter,long offset,int limit){
        f.put("role","CONFIRM");f.put("formalReadOnly",true);
        f.put("series",Collections.singletonList("历史确认 · 子代与亲本同机会效用差"));
        if(filter!=null&&filter.startsWith("task/")){
            opportunities(db,f,filter.substring(5),offset,limit);
            return;
        }
        boolean all=filter==null||filter.isEmpty();String where=all?"":FILTER;
        List<String> args=new ArrayList<>();
        if(!all)args.addAll(Collections.nCopies(4,filter));
        try(Cursor c=BudgetedQueryR927.query(db,"SELECT count(*) FROM r30_frozen_confirm"+where,args.toArray(new String[0]))){
            require(c.moveToFirst(),"SCOPE");f.put("totalRows",c.getLong(0));
        }
        args.add(String.valueOf(limit));args.add(String.valueOf(offset));
        boolean hasPair=false;
        try(Cursor c=BudgetedQueryR927.query(db,COLUMNS+where+" ORDER BY completed_at DESC,created_at DESC,task_key LIMIT ? OFFSET ?",
                args.toArray(new String[0]))){
            while(c.moveToNext()){
                Map<String,Object> row=confirmationPointR11(c);
                Map<?,?> basis=source(row);
                if(row.get("value")!=null){
                    if(basis.containsKey("version")||basis.containsKey("packetSha256")||basis.containsKey("childTraceSha256")){
                        try{
                            FrozenConfirmationR30.Task task=boundTask(db,c.getString(0),row);
                            traceIdentity(db,task,task.previous,basis.get("parentTraceSha256"));
                            traceIdentity(db,task,task.champion,basis.get("childTraceSha256"));
                            row.put("originalScope","BOUND_PAIR_OPEN_TASK_TO_RECOMPUTE");
                            row.put("detailKey","task/"+task.key);
                            row.put("details",row.get("details")+" · 逐期复算键 task/"+task.key);
                        }catch(IllegalArgumentException|InvalidPacket invalid){
                            row.put("pairStatus","UNVERIFIED_ORIGINAL_LINK");row.put("n",-1);row.put("value",null);
                            row.put("lower",null);row.put("upper",null);
                            row.put("details","历史确认原件未通过核对 · "+c.getString(0)+" · "+invalid.getMessage());
                        }
                    }else{
                        row.put("originalScope","LEGACY_SUMMARY_WITHOUT_TRACE_BINDING");
                        row.put("details",row.get("details")+" · 旧汇总，缺逐期轨迹绑定");
                    }
                }
                hasPair|=row.get("value")!=null;
                points(f).add(row);
            }
        }
        if(!hasPair){
            f.put("status","INSUFFICIENT");f.put("reason","NO_ORIGINAL_HISTORICAL_PAIRED_VALUE");
        }
        finish(f,offset);
    }
    private static void finish(Map<String,Object> f,long offset){
        int n=points(f).size();f.put("pageRows",n);f.put("pageOffset",offset);
        f.put("moreOriginals",offset+n<(Long)f.get("totalRows"));
    }
    private static FrozenConfirmationR30.Task boundTask(SQLiteDatabase db,String key,Map<String,Object> row){
        Map<?,?> basis=source(row);
        FrozenConfirmationR30.Task task=task(db,key);
        require(task.previous!=null&&task.previous.policyHash.equals(row.get("parentHash"))
                &&task.champion.policyHash.equals(row.get("childHash"))&&task.datasetHash.equals(row.get("datasetHash"))
                &&task.from>=0&&task.to>task.from&&!task.previous.control&&!task.champion.control
                &&task.datasetHash.equals(task.previous.evaluationDatasetHash)&&task.datasetHash.equals(task.champion.evaluationDatasetHash)
                &&StatsR27.sha256(task.json()).equals(basis.get("packetSha256"))
                &&Objects.equals(row.get("verified"),fields(row.get("result")).get("verified")),"TASK");
        return task;
    }
    private static void traceIdentity(SQLiteDatabase db,FrozenConfirmationR30.Task task,
            FrozenConfirmationR30.Policy p,Object expected){
        try(Cursor c=BudgetedQueryR927.query(db,"SELECT policy_hash,temperature,trace_hash FROM r30_confirm_trace "
                +"WHERE experiment_id=? AND dataset_hash=? AND block_id=?",
                new String[]{p.experimentId,task.datasetHash,String.valueOf(task.block)})){
            require(c.moveToFirst()&&p.policyHash.equals(c.getString(0))&&p.temperature==c.getDouble(1)
                    &&Objects.equals(c.getString(2),expected)&&expected!=null&&!c.moveToNext(),"TRACE_KEY");
        }
    }
    private static double utility(ReplayEvaluatorR27.Trace trace,ReplayDatasetR27 data,int t){
        if(trace.skipped[t]){require(!trace.act[t],"SKIPPED_ACTION");return 0;}
        int start=t*3,a=trace.k3[start],b=trace.k3[start+1],c=trace.k3[start+2];
        require(a>=0&&a<b&&b<c&&c<10&&Double.isFinite(trace.pHit[t])&&trace.pHit[t]>=0&&trace.pHit[t]<=1.00000001,"K3");
        int y=data.draws[t][trace.at(t)-1]-1;
        require(trace.hit[t]==(y==a||y==b||y==c?1:0),"OUTCOME");
        return trace.act[t]?trace.hit[t]-StatsR27.BASE:0;
    }
    private static Map<String,Object> prediction(ReplayEvaluatorR27.Trace trace,int t,double u){
        Map<String,Object> p=map();
        p.put("position",trace.skipped[t]?trace.position:trace.at(t));p.put("skipped",trace.skipped[t]);p.put("act",trace.act[t]);p.put("utility",u);
        if(!trace.skipped[t]){
            p.put("numbers",Arrays.asList(trace.k3[t*3]+1,trace.k3[t*3+1]+1,trace.k3[t*3+2]+1));
            p.put("hit",trace.hit[t]);p.put("pHit",trace.pHit[t]);
        }
        return p;
    }
    private static ReplayEvaluatorR27.Trace trace(SQLiteDatabase db,FrozenConfirmationR30.Task task,
            FrozenConfirmationR30.Policy policy,Object expected,int n){
        traceIdentity(db,task,policy,expected);
        try(Cursor c=BudgetedQueryR927.query(db,"SELECT trace_json FROM r30_confirm_trace WHERE experiment_id=? AND dataset_hash=? AND block_id=?",
                new String[]{policy.experimentId,task.datasetHash,String.valueOf(task.block)})){
            require(c.moveToFirst()&&!c.isNull(0),"TRACE_MISSING");
            String text=c.getString(0);require(StatsR27.sha256(text).equals(expected),"TRACE_BYTES");
            ReplayEvaluatorR27.Trace tr=decode(text,n);
            require(tr.from==task.from&&tr.to==task.to&&tr.position==policy.spec().position
                    &&tr.temperature==policy.temperature&&text.equals(encode(task,tr)),"TRACE");
            return tr;
        }
    }

    private static void opportunities(SQLiteDatabase db,Map<String,Object> f,String key,long offset,int limit){
        Map<String,Object> row;
        try(Cursor c=BudgetedQueryR927.query(db,COLUMNS+" WHERE task_key=?",new String[]{key})){
            require(c.moveToFirst(),"NO_PAIR");
            row=confirmationPointR11(c);
        }
        require(row.get("value")!=null,"NOT_PAIRED");
        FrozenConfirmationR30.Task task=boundTask(db,key,row);
        Map<?,?> basis=source(row);
        ReplayDatasetR27 data=originalDataset(db,task);
        require(task.to<=data.size()&&Long.valueOf(data.ordinals[task.from]).equals(row.get("windowFrom"))
                &&Long.valueOf(data.ordinals[task.to-1]).equals(row.get("windowTo")),"CALENDAR");
        ReplayEvaluatorR27.Trace p=trace(db,task,task.previous,basis.get("parentTraceSha256"),data.size());
        ReplayEvaluatorR27.Trace c=trace(db,task,task.champion,basis.get("childTraceSha256"),data.size());
        Map<String,Object> computed=VerifiedImprovementR31.developmentReceipt(task.previous.policyHash,task.champion.policyHash,p,c,task.from,task.to);
        require(JsonR27.write(computed).equals(JsonR27.write(basis.get("pairedSelectCompatibleDescription"))),"MEASURE_DRIFT");
        int losses=0,wins=0,ties=0,skipped=0,bothPass=0;
        long missing=0;
        for(int t=task.from;t<task.to;t++){
            if(t>task.from){
                require(data.ordinals[t]>data.ordinals[t-1],"ORDER");
                missing+=data.ordinals[t]-data.ordinals[t-1]-1;
            }
            double pu=utility(p,data,t),cu=utility(c,data,t),delta=cu-pu;
            require(pu==p.u[t]&&cu==c.u[t],"UTILITY");
            if(p.skipped[t]||c.skipped[t])skipped++;
            else if(!p.act[t]&&!c.act[t])bothPass++;
            if(delta<0)losses++;else if(delta>0)wins++;else ties++;
            if(t-task.from<offset||t-task.from>=offset+limit)continue;
            Map<String,Object> item=point(String.valueOf(data.issues[t]),delta,1,"历史确认 · 同期子代效用减亲本效用");
            item.put("ordinal",data.ordinals[t]);item.put("parent",prediction(p,t,pu));item.put("child",prediction(c,t,cu));
            item.put("parentActual",p.position==0&&p.skipped[t]?null:data.draws[t][p.at(t)-1]);
            item.put("childActual",c.position==0&&c.skipped[t]?null:data.draws[t][c.at(t)-1]);
            points(f).add(item);
        }
        f.put("taskKey",task.key);f.put("parentHash",task.previous.policyHash);f.put("childHash",task.champion.policyHash);
        f.put("datasetHash",task.datasetHash);f.put("recomputed",computed);
        f.put("positive",wins);f.put("negative",losses);f.put("ties",ties);f.put("skippedEither",skipped);
        f.put("bothAbstained",bothPass);f.put("calendarGaps",missing);
        f.put("totalRows",(long)task.to-task.from);
        f.put("scope","HISTORICAL_CONFIRM_ONLY");f.put("formalSettlement",null);f.put("independentFutureQuality",null);
        finish(f,offset);
    }
}
