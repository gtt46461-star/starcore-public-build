package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** Reopen all the pinned originals before the original gate after a restart.
 * A fresh hash over substituted JSON is not an independent source. Never
 * turn cancellation, storage failure or capacity pressure into a rejection. */
final class ProposalOriginR35 {
    private final SQLiteDatabase db;
    private final EvalContextR27 ctx;
    private final MatrixForecastR35 forecasts;
    ProposalOriginR35(SQLiteDatabase db,EvalContextR27 ctx){
        this.db=db;this.ctx=ctx;this.forecasts=new MatrixForecastR35(ctx);
    }

    private String verified;
    String current(String id,PolicySpecR27 child){
        verified=null;
        try{
            return validate(id,child)?verified:null;
        }catch(IllegalArgumentException|IndexOutOfBoundsException|ClassCastException invalid){
            return null;
        }
    }
    // The potentially expensive replay runs on a reader. Freeze its
    // exact bytes across the queue and recheck the original digest in
    // the same transaction that consumes it. consume() then hashes the
    // payload again within this transaction.
    static void fence(ResearchWriteQueueR27.Batch b,String id,String verified){
        b.guardBefore(db->{
            try(Cursor c=db.rawQuery("SELECT payload_hash FROM r30r1_proposal WHERE proposal_id=? AND state='READY'",
                    new String[]{id})){
                if(!c.moveToFirst()||!verified.equals(c.getString(0)))throw new ResearchStoreR30R1.StaleResearch();
            }
            return 0;
        });
    }

    private boolean validate(String id,PolicySpecR27 child){
        if(child==null||child.meta==null||ResearchInputPinR30R1.invalid(db,ctx.data.datasetHash))return false;
        long rev=ResearchInputPinR30R1.revision(db,ctx.data.datasetHash);
        String primary,parent,kind,raw;
        long created;
        try(Cursor c=db.rawQuery("SELECT p.run_id,p.parent_hash,p.kind,p.payload_hash,p.created_at,"+
                "CASE WHEN length(CAST(p.payload_json AS BLOB))<=524288 THEN p.payload_json END "+
                "FROM r30r1_proposal p WHERE p.proposal_id=? AND state='READY'",new String[]{id})){
            if(!c.moveToFirst())return false;
            primary=c.getString(0);parent=c.getString(1);kind=c.getString(2);created=c.getLong(4);raw=c.getString(5);
            if(raw==null||!StatsR27.sha256(raw).equals(c.getString(3)))return false;
            verified=c.getString(3);
        }
        Map<?,?> payload=map(JsonR27.parse(raw));
        String hash=child.policyHash();
        equal(hash,payload.get("candidateHash"),"ORIGIN_POLICY");
        List<String> refs=ResearchContextR30R1.references(child);
        if(!"SUPPORTED_RESEARCH_HYPOTHESIS".equals(kind)){
            if(!refs.isEmpty())return false;
            // Measured pruning rewrites only metadata when it attaches
            // its generation. Its separate arm check remains mandatory.
            Object program=payload.get("candidate");
            if(!(program instanceof String)||!hash.equals(PolicySpecR27.parse((String)program).policyHash()))return false;
            try(Cursor c=db.rawQuery("SELECT source_commit,summary_json FROM r30r1_analysis_run "+
                    "WHERE run_id=? AND status='COMMITTED' AND dataset_hash=? AND source_revision=?",
                    new String[]{primary,ctx.data.datasetHash,Long.toString(rev)})){
                return c.moveToFirst()&&ResearchStoreR30R1.currentSource(c.getString(0),c.getString(1));
            }
        }
        if(refs.isEmpty()||new HashSet<>(refs).size()!=refs.size())return false;
        equal(refs.get(0),primary,"ORIGIN_PRIMARY");
        equal(ResearchContextR30R1.proposal(child,ctx.data.datasetHash,refs),id,"ORIGIN_ID");
        equal(child.meta.parents.isEmpty()?StatsR27.sha256("NO_PARENT_NEW_HYPOTHESIS"):
                child.meta.parents.get(0),parent,"ORIGIN_PARENT");
        equal(child.fullJson(),payload.get("candidate"),"ORIGIN_PROGRAM");
        equal(refs,payload.get("sourceRuns"),"ORIGIN_RUNS");
        equal(child.meta.idea,payload.get("consumer"),"ORIGIN_IDEA");
        equal("SELECT",payload.get("role"),"ORIGIN_ROLE");
        Map<?,?> plan=map(payload.get("actionContractR31"));
        equal(ResearchConsumptionStoreR31.VERSION,plan.get("version"),"ORIGIN_VERSION");
        equal(ctx.data.datasetHash,plan.get("datasetHash"),"ORIGIN_DATASET");
        equal("POSITION:"+child.position,plan.get("target"),"ORIGIN_TARGET");
        check(number(plan.get("sourceRevision"))==rev&&number(plan.get("preparedAt"))==created
                &&number(plan.get("decisionOrdinal"))==Math.addExact(ctx.data.ordinals[ctx.data.size()-1],1),"ORIGIN_BOUNDARY");
        for(String key:Arrays.asList("sourceViews","sourceInputs","sourceHashes","sourceContracts"))
            equal(new HashSet<>(refs),map(plan.get(key)).keySet(),"ORIGIN_KEYS");
        for(String run:refs)source(run,plan,child,rev,created);
        return true;
    }
    private void source(String run,Map<?,?> plan,PolicySpecR27 child,long revision,long prepared){
        CooperativeContinuationR26.poll();
        Object name=map(plan.get("sourceViews")).get(run);
        check(name instanceof String&&!ResearchActionPolicyR33.READ_ONLY.contains(name),"ORIGIN_VIEW");
        String view=(String)name;
        String sql="SELECT m.measure_key,NULL,r.run_id,NULL,r.contract_hash,r.recorded_at,r.from_ordinal,"+
                "r.through_ordinal,r.policy_hash,m.kind,m.from_ordinal,m.to_ordinal,m.parent_hash,m.rowid,m.evaluated_calendar_issues "+
                "FROM r30r1_analysis_run r JOIN r30r1_research_measure m ON m.run_id=r.run_id "+
                "WHERE r.run_id=? AND m.measure_key=? AND r.dataset_hash=? AND r.source_revision=? "+
                "AND r.source_commit=? AND r.status='COMMITTED' AND r.role='SELECT'";
        try(Cursor c=db.rawQuery(sql,new String[]{run,view,ctx.data.datasetHash,Long.toString(revision),BuildConfig.SOURCE_COMMIT_R26})){
            check(c.moveToFirst()&&c.getLong(5)<=prepared,"ORIGIN_MISSING");
            String raw=ResearchBytesR24.original(db,c);
            equal(StatsR27.sha256(raw),map(plan.get("sourceHashes")).get(run),"ORIGIN_BYTES");
            Map<?,?> record=map(JsonR27.parse(raw)),frame=map(record.get("frame"));
            equal(record.get("sourceContract"),map(plan.get("sourceContracts")).get(run),"ORIGIN_CONTRACT");
            equal(record.get("inputHash"),map(plan.get("sourceInputs")).get(run),"ORIGIN_INPUT");
            equal(StatsR27.sha256(JsonR27.write(frame)),c.getString(4),"ORIGIN_BODY");
            check(ResearchStoreR30R1.currentSource(BuildConfig.SOURCE_COMMIT_R26,raw),"ORIGIN_ABI");
            if(view.startsWith("MATRIX:"))
                MatrixAuthorityR24.action(db,ctx,view,run,raw,c.getString(4),revision,c.getLong(5),prepared,forecasts);
            if("R03".equals(view)){
                equal(StatsR27.sha256(ResearchObservatoryR30R1.VERSION+"|R335|R03|"+revision+'|'+c.getString(4)
                        +'|'+BuildConfig.SOURCE_COMMIT_R26),run,"ORIGIN_LAG_OWNER");
                LagResearchR24.validate(frame,ctx,revision);
            }
            if("R03".equals(view)||LagResearchR24.MATRIX.equals(view))
                LagResearchR24.verifySelected(child,view,run,plan,raw);
        }
    }
}
