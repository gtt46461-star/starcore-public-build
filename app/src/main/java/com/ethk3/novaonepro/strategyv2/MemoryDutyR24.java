package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** R17. Coalesce repeat requests only after the paired experiment really
 * committed. The exact input, component, protocol and generation define
 * the opportunity. A checkpoint retry is not another request. */
public final class MemoryDutyR24 {
    public static final String STEP="NEGATIVE_COMPONENT_REQUESTS_R24_1";
    static final String TABLE="r24_component_request";
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(input TEXT PRIMARY KEY,run TEXT NOT NULL UNIQUE,"+
                "mechanism TEXT NOT NULL,dataset TEXT NOT NULL,revision INTEGER NOT NULL,source TEXT NOT NULL,"+
                "abi TEXT NOT NULL,prior_input TEXT,negative INTEGER NOT NULL,first_gen INTEGER NOT NULL,"+
                "last_gen INTEGER NOT NULL,reoffers INTEGER NOT NULL,completed INTEGER NOT NULL,"+
                "checkpoint TEXT NOT NULL,analysis TEXT NOT NULL,support INTEGER NOT NULL,upper95 REAL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_prior_mechanism ON "+TABLE+
                "(mechanism,source,abi,negative,completed DESC,input)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_previous_request ON "+TABLE+"(prior_input)");
    }
    static String input(String dataset,String parent,String path,long revision){
        return StatsR27.sha256("PAIRED_STUDY_64_4_200_V1|"+dataset+'|'+parent+'|'+path+'|'+revision+'|'+BuildConfig.SOURCE_COMMIT_R26);
    }
    static String mechanism(String parent,String path){return StatsR27.sha256(parent+"|"+path);}
    static void complete(SQLiteDatabase db,ResearchWriteQueueR27.Batch b,PairedReplayRunnerR30R1 runner,int generation,long now){
        if(runner.protocol!=PairedReplayRunnerR30R1.Protocol.RETRAIN_REMOVED||!runner.complete())return;
        ResearchContractR30R1 c=runner.contract;
        equal(input(c.datasetHash,c.policyHash,runner.path,c.sourceRevision),c.inputHash,"REQUEST_KEY");
        equal(BuildConfig.SOURCE_COMMIT_R26,c.sourceCommit,"REQUEST_CODE");
        equal(FrozenConfirmationR30.currentSemantics(),c.abi,"REQUEST_ABI");
        String m=mechanism(c.policyHash,runner.path),last=null;
        try(Cursor q=db.rawQuery("SELECT input FROM "+TABLE+" WHERE mechanism=? AND source=? AND abi=? AND negative=1 "+
                "AND input!=? AND (dataset!=? OR revision!=?) AND completed<=? ORDER BY completed DESC,input LIMIT 1",
                new String[]{m,c.sourceCommit,c.abi,c.inputHash,c.datasetHash,Long.toString(c.sourceRevision),Long.toString(c.availableAt)})){
            if(q.moveToFirst())last=q.getString(0);
        }
        ResearchGainR30R1.Estimate e=runner.gain().estimate();
        String run=PruneLinkR24.id(c,e.analysisContractHash,runner.path);
        boolean negative=e.supported()&&e.upper95<0&&e.missingIssues==0&&e.incompleteFullBlocks==0;
        if(!negative&&last==null)return;
        b.add("INSERT OR IGNORE INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                c.inputHash,run,m,c.datasetHash,c.sourceRevision,c.sourceCommit,c.abi,last,negative?1:0,generation,generation,0,now,
                StatsR27.sha256(runner.snapshot()),e.analysisContractHash,e.evaluatedIssues,e.upper95);
        b.guardAfter(w->{
            try(Cursor q=w.rawQuery("SELECT 1 FROM "+TABLE+" x JOIN r30r1_analysis_run r ON r.run_id=x.run AND "+
                    "r.source_commit=x.source AND r.source_revision=x.revision AND r.dataset_hash=x.dataset "+
                    "WHERE x.input=? AND x.run=? AND x.mechanism=? AND x.abi=? AND x.negative=? AND r.status='COMMITTED' "+
                    "AND r.policy_hash=? AND r.role='SELECT' AND r.contract_hash=?",
                    new String[]{c.inputHash,run,m,c.abi,negative?"1":"0",c.policyHash,e.analysisContractHash})){
                check(q.moveToFirst(),"REQUEST_JOIN");
            }
            return 0;
        });
    }
    static boolean offer(SQLiteDatabase db,ResearchWriteQueueR27.Batch batch,EvalContextR27 ctx,PolicySpecR27 parent,
                         String path,long revision,int generation,String key,Map<String,Object> done){
        if(!"DONE".equals(done.get("status"))||!PruneLinkR24.PROTOCOL.equals(done.get("protocol")))return false;
        String input=input(ctx.data.datasetHash,parent.policyHash(),path,revision);
        if(!input.equals(key))return false;
        // The checkpoint was already reduced at completion. Compare the exact
        // bytes and both original arms. Rebuild all blocks only on consumption.
        String run,mechanism=mechanism(parent.policyHash(),path);
        String sql="SELECT x.run,x.checkpoint,x.analysis,x.support,x.upper95,m.payload_json,r.summary_json,l.payload_json,"+
                "p.state FROM "+TABLE+" x JOIN r30r1_analysis_run r ON r.run_id=x.run "+
                "AND r.source_commit=x.source AND r.source_revision=x.revision AND r.dataset_hash=x.dataset "+
                "AND r.status='COMMITTED' AND r.role='SELECT' AND r.contract_hash=x.analysis "+
                "JOIN r30r1_research_measure m ON m.run_id=x.run AND m.parent_hash=r.policy_hash AND m.kind='FAILURE_MEMORY' "+
                "AND m.evaluated_calendar_issues=x.support AND m.upper95=x.upper95 AND m.upper95<0 "+
                "AND m.from_ordinal=r.from_ordinal AND m.to_ordinal=r.through_ordinal AND length(m.payload_json)<=16384 "+
                "JOIN r30r1_research_measure l ON l.run_id=x.run AND l.measure_key='R06' AND l.kind='COMPONENT_VIEW_LINK' "+
                "AND l.parent_hash=r.policy_hash AND length(l.payload_json)<4096 AND l.block_id='RETRAIN_REMOVED' "+
                "JOIN r30r1_research_measure a ON a.run_id=x.run AND a.measure_key=? AND a.kind='ATOM_PAIRED_GAIN' "+
                "AND a.parent_hash=r.policy_hash AND a.payload_json=r.summary_json AND a.evaluated_calendar_issues=x.support "+
                "AND a.mean_gain=m.mean_gain AND a.lower95=m.lower95 AND a.upper95=x.upper95 "+
                "JOIN r27_policy p ON p.policy_hash=r.policy_hash WHERE x.input=? AND x.mechanism=? AND x.source=? AND x.abi=? "+
                "AND x.negative=1 AND x.dataset=? AND x.revision=? AND x.last_gen<? AND r.policy_hash=? "+
                "AND r.from_ordinal=? AND r.through_ordinal=? AND m.measure_key=? AND length(CAST(r.summary_json AS BLOB))<=1179648";
        try(Cursor q=db.rawQuery(sql,new String[]{path,key,mechanism,BuildConfig.SOURCE_COMMIT_R26,FrozenConfirmationR30.currentSemantics(),
                ctx.data.datasetHash,Long.toString(revision),Integer.toString(generation),parent.policyHash(),
                Long.toString(ctx.data.ordinals[ctx.split.selectFrom]),Long.toString(ctx.data.ordinals[ctx.split.selectTo-1]),
                "FAILURE_MEMORY:"+path})){
            if(!q.moveToFirst())return false;
            run=q.getString(0);
            if(!ResearchActionPolicyR33.skipRefuted(mechanism,mechanism,ctx.data.datasetHash,ctx.data.datasetHash,revision,revision,
                    "LIVE".equals(q.getString(8)),q.getLong(3),200,q.getDouble(4)))return false;
            equal(q.getString(1),StatsR27.sha256(PruneLinkR24.text(done,"checkpoint")),"REPLAY_CHANGED");
            Map<?,?> index=map(JsonR27.parse(q.getString(7))),n=map(JsonR27.parse(q.getString(5)));
            equal(index.get("productHash"),StatsR27.sha256(q.getString(6)),"MEMORY_ORIGINAL");
            equal(q.getString(2),index.get("analysis"),"MEMORY_ANALYSIS");
            equal(run,index.get("run"),"MEMORY_ARM");equal(path,index.get("componentPath"),"MEMORY_PATH");
            equal(mechanism,n.get("mechanismHash"),"MEMORY_MECHANISM");equal(input,n.get("inputHash"),"MEMORY_INPUT");
            equal(FrozenConfirmationR30.currentSemantics(),n.get("sourceAbi"),"MEMORY_ABI");
            equal(Boolean.FALSE,n.get("familyPermanentlyDisabled"),"MEMORY_FAMILY");
            for(String field:Arrays.asList("componentPath","counterfactualHash","loss","mean","lower95","upper95",
                    "evaluatedIssues","completeBlocks"))
                PruneLinkR24.exact(n.get(field),index.get(field),"MEMORY_INDEX");
            check(q.getLong(3)==number(n.get("evaluatedIssues"))&&q.getDouble(4)==JsonR27.num(n.get("upper95"))&&
                    number(n.get("completeBlocks"))>=4&&number(n.get("missingIssues"))==0&&
                    number(n.get("incompleteFullBlocks"))==0,"MEMORY_SUPPORT");
        }
        batch.guardBefore(w->{ResearchInputPinR30R1.require(w,ctx.data.datasetHash,revision);return 0;});
        batch.add("UPDATE "+TABLE+" SET last_gen=?,reoffers=reoffers+1 WHERE input=? AND run=? AND negative=1 AND last_gen<?",
                generation,input,run,generation);
        return true;
    }
    static void numbers(SQLiteDatabase db,Map<String,Object> item,ResearchContractR30R1 c,String run){
        item.put("actualCpuSavingsNs",null);
        item.put("repeatedEquivalentRequests",null);item.put("skippedDuplicateStudies",null);
        item.put("completedRetests",null);item.put("previousNegativeInput",null);
        try(Cursor q=db.rawQuery("SELECT x.reoffers,x.prior_input,(SELECT count(*) FROM "+TABLE+" y WHERE y.prior_input=x.input) "+
                "FROM "+TABLE+" x WHERE x.input=? AND x.run=? AND x.negative=1 AND x.abi=? AND x.source=? AND "+
                "x.dataset=? AND x.revision=? AND x.reoffers>=0 AND x.reoffers<=x.last_gen-x.first_gen",
                new String[]{c.inputHash,run,c.abi,c.sourceCommit,c.datasetHash,Long.toString(c.sourceRevision)})){
            if(!q.moveToFirst())return;
            item.put("repeatedEquivalentRequests",q.getLong(0));item.put("skippedDuplicateStudies",q.getLong(0));
            item.put("previousNegativeInput",q.getString(1));item.put("completedRetests",q.getLong(2));
        }
    }
}
