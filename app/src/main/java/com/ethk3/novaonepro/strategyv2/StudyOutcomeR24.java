package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** Development labels only. A completed TRAIN + SELECT pass is attached
 * to the exact proposal. Late qualification and any money ledger live
 * elsewhere. The original consumption alone creates no row here. */
public final class StudyOutcomeR24 {
    public static final String STEP="R24_STUDY_DEVELOPMENT_1";
    static final String TABLE="r24_study_development";
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(proposal TEXT PRIMARY KEY,training_id TEXT NOT NULL UNIQUE,"+
                "child TEXT NOT NULL,dataset TEXT NOT NULL,generation INTEGER NOT NULL,train_through INTEGER NOT NULL,"+
                "select_through INTEGER NOT NULL,detail TEXT NOT NULL,checksum TEXT NOT NULL,completed INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_trained_child ON "+TABLE+"(child,dataset,generation)");
    }
    static String id(String proposal,String child,String dataset,int gen){
        return StatsR27.sha256("TRAIN_AND_SELECT_R24_1|"+proposal+"|"+child+"|"+dataset+"|"+gen);
    }
    private static Map<String,Object> evaluate(EvalContextR27 ctx,ReplayEvaluatorR27.Trace t,ReplayEvaluatorR27.Trace base){
        long n=0,acts=0,hits=0,common=0,both=0,h0=0,h1=0,passes=0,oldPass=0;
        double brier=0,loss0=0,loss1=0,baseline=0;
        for(int i=ctx.split.selectFrom;i<ctx.split.selectTo;i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            if(t.skipped[i])continue;
            n++;
            double x=t.pHit[i]-t.hit[i];
            if(t.act[i]){acts++;hits+=t.hit[i];brier+=x*x;}
            if(base==null||base.skipped[i])continue;
            common++;if(!t.act[i])passes++;if(!base.act[i])oldPass++;
            if(!base.act[i]||!t.act[i])continue;
            double y=base.pHit[i]-base.hit[i];
            both++;loss0+=y*y;loss1+=x*x;h0+=base.hit[i];h1+=t.hit[i];baseline+=t.hit[i]==1?.49:.09;
        }
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("opportunities",ctx.split.selectTo-ctx.split.selectFrom);
        m.put("observed",n);m.put("actions",acts);m.put("hits",hits);m.put("passes",n-acts);
        m.put("brier",acts==0?null:brier/acts);
        if(base!=null){
            m.put("commonRows",common);m.put("commonActs",both);
            m.put("priorPassCount",oldPass);m.put("nextPassCount",passes);
            m.put("priorHits",h0);m.put("nextHits",h1);
            m.put("priorBrier",both==0?null:loss0/both);
            m.put("nextBrier",both==0?null:loss1/both);
            m.put("matchedBaseline",both==0?null:baseline/both);
            m.put("jointCoverage",common==0?null:(double)both/common);
        }
        return m;
    }
    static void trained(SQLiteDatabase db,ResearchWriteQueueR27.Batch b,List<EvolutionLoopR27.Pending> pending,
                        EvalContextR27 ctx,int gen){
        String dataset=ctx.data.datasetHash;
        for(EvolutionLoopR27.Pending p:pending){
            if(!"BORN".equals(p.state)||p.researchProposal==null||p.trace==null||!Double.isFinite(p.tau))continue;
            ReplayEvaluatorR27.Trace t=p.trace;
            if(t.from!=ctx.split.trainFrom||t.to!=ctx.split.selectTo||t.position!=p.spec.position||t.temperature!=p.tau)continue;
            CooperativeContinuationR26.poll();
            String child=p.spec.policyHash(),proposal=p.researchProposal,training=id(proposal,child,dataset,gen);
            String parent=p.spec.meta==null||p.spec.meta.parents.isEmpty()?null:p.spec.meta.parents.get(0);
            ReplayEvaluatorR27.Trace base=null;
            if(parent!=null&&ActChangeR24.OP.equals(p.spec.meta.operator)){
                String prior;
                try(Cursor r=db.rawQuery("SELECT spec_json FROM r27_policy WHERE policy_hash=?",new String[]{parent})){
                    check(r.moveToFirst(),"TRAIN_PARENT");prior=r.getString(0);
                }
                PolicySpecR27 owner=PolicySpecR27.parse(prior);equal(parent,owner.policyHash(),"TRAIN_OWNER");
                check(owner.position==p.spec.position,"TRAIN_TARGET");
                base=ctx.selectTrace(owner,ctx.temperature(owner));
            }
            Map<String,Object> m=evaluate(ctx,t,base);
            long trainThrough=ctx.data.ordinals[ctx.split.trainTo-1],selectThrough=ctx.data.ordinals[ctx.split.selectTo-1];
            m.put("trainingId",training);m.put("child",child);m.put("parent",parent);m.put("position",p.spec.position);
            m.put("trainFrom",ctx.data.ordinals[t.from]);m.put("trainThrough",trainThrough);
            m.put("selectFrom",ctx.data.ordinals[ctx.split.selectFrom]);m.put("selectThrough",selectThrough);
            m.put("temperature",p.tau);m.put("scope","DEVELOPMENT_SELECT_ONLY");m.put("independentFuture",false);
            String detail=JsonR27.write(m),proof=StatsR27.sha256(detail);
            b.add("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?)",proposal,training,child,dataset,gen,
                    trainThrough,selectThrough,detail,proof,System.currentTimeMillis());
            b.guardAfter(write->{
                try(Cursor q=write.rawQuery("SELECT 1 FROM "+TABLE+" t JOIN r30r1_consume c ON c.proposal_id=t.proposal "+
                        "AND c.child_policy_hash=t.child AND c.source_generation=t.generation JOIN r27_policy p ON "+
                        "p.policy_hash=t.child AND p.dataset_hash=t.dataset AND p.birth_generation=t.generation "+
                        "WHERE t.proposal=? AND t.training_id=? AND t.checksum=? AND p.state='BORN'",
                        new String[]{proposal,training,proof})){
                    check(q.moveToFirst(),"TRAIN_JOIN");
                }
                return 0;
            });
        }
    }
    static final class Summary {
        final Map<String,Long> byView=new LinkedHashMap<>();
        final List<Map<String,Object>> recent=new ArrayList<>();
        int unverified;
        void add(SQLiteDatabase db,String view,Map<String,Object> row){
            try{
                String key=hash(row.get("proposal"));
                Map<?,?> receipt=read(db,key,hash(row.get("child")),hash(row.get("dataset")),
                        Math.toIntExact(number(row.get("generation"))));
                if(receipt==null)return;
                byView.put(view,byView.get(view)+1L);
                if(recent.size()<8){
                    Map<String,Object> entry=new LinkedHashMap<>();entry.put("view",view);
                    entry.put("proposal",key);entry.put("development",receipt);recent.add(entry);
                }
            }catch(RuntimeException invalid){unverified++;}
        }
        void finish(SQLiteDatabase db,Map<String,Object> out,boolean complete){
            boolean schema=false;
            try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{TABLE})){
                schema=c.moveToFirst();
            }catch(RuntimeException unavailable){unverified++;}
            out.put("developmentTrainedByView",schema&&complete&&unverified==0?byView:null);
            out.put("developmentTrainingUnverified",unverified);
            out.put("developmentTrainingSample",recent);
        }
    }
    static Map<?,?> read(SQLiteDatabase db,String proposal,String child,String dataset,int generation){
        try(Cursor q=db.rawQuery("SELECT training_id,CASE WHEN length(detail)<=16384 THEN detail END,checksum,train_through,select_through FROM "+TABLE+
                " WHERE proposal=? AND child=? AND dataset=? AND generation=?",
                new String[]{proposal,child,dataset,Integer.toString(generation)})){
            if(!q.moveToFirst())return null;
            String raw=q.getString(1),training=id(proposal,child,dataset,generation);
            equal(training,q.getString(0),"TRAIN_KEY");equal(StatsR27.sha256(raw),q.getString(2),"TRAIN_DIGEST");
            Map<?,?> m=map(JsonR27.parse(raw));
            equal(training,m.get("trainingId"),"TRAIN_ACTUAL");equal(child,m.get("child"),"TRAIN_CHILD");
            check(number(m.get("trainThrough"))==q.getLong(3)&&number(m.get("selectThrough"))==q.getLong(4)
                    &&q.getLong(3)<q.getLong(4)&&Boolean.FALSE.equals(m.get("independentFuture")),"TRAIN_PERIODS");
            return m;
        }
    }
}
