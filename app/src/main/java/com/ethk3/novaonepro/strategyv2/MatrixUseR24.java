package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/**
 * One exact edge per (source run, CONSUMED_BY:proposal), keyed by the original
 * research measure primary key. Multiple runs in one proposal remain distinct.
 * A shared analysis_run_id on a different snapshot grants no attribution.
 */
final class MatrixUseR24 {
    private MatrixUseR24(){}
    static final String KEY="matrixUseR24",REFERENCES="matrixReferencesR24";
    private static Map<String,Object> edge(Map<?,?> plan,String proposal,String child,String run){
        Object view=map(plan.get("sourceViews")).get(run);
        if(!(view instanceof String)||!((String)view).startsWith("MATRIX:"))return null;
        String kind=((String)view).substring(7);
        MatrixRegistryR30.require("R930:"+kind);
        Map<?,?> contract=map(map(plan.get("sourceContracts")).get(run));
        String matrix=hash(map(plan.get("sourceInputs")).get(run));
        String dataset=hash(plan.get("datasetHash"));
        equal(matrix,contract.get("input"),"REFERENCE_DIGEST");
        equal(dataset,contract.get("dataset"),"REFERENCE_DATASET");
        equal("SELECT",contract.get("role"),"REFERENCE_ROLE");
        check(number(contract.get("revision"))==number(plan.get("sourceRevision"))
                &&number(contract.get("through"))<number(plan.get("decisionOrdinal"))
                &&number(contract.get("available"))<=number(plan.get("preparedAt")),"REFERENCE_PIT");
        equal(BuildConfig.SOURCE_COMMIT_R26,contract.get("source"),"REFERENCE_SOURCE");
        equal(MatrixAuthorityR24.run(matrix,BuildConfig.SOURCE_COMMIT_R26),run,"REFERENCE_RUN");
        boolean actual=false;
        for(Object entry:list(plan.get("usages"))){
            Map<?,?> use=map(entry);
            if(child.equals(use.get("childHash"))&&list(use.get("sourceRuns")).contains(run)
                    &&"STRUCTURE_OR_PARAMETER_CHANGED".equals(use.get("effect"))
                    &&dataset.equals(use.get("datasetHash"))&&number(use.get("sourceRevision"))==number(plan.get("sourceRevision"))
                    &&!list(use.get("parents")).contains(child))actual=true;
        }
        check(actual,"NO_EXECUTED_TRANSFORMATION");
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("version","R24_MATRIX_CHILD_REFERENCE_1");out.put("proposalId",hash(proposal));
        out.put("childPolicyHash",hash(child));out.put("sourceRun",hash(run));
        out.put("sourceHash",hash(map(plan.get("sourceHashes")).get(run)));
        out.put("matrixHash",matrix);out.put("matrixKind",kind);out.put("dataset",dataset);
        out.put("sourceRevision",number(plan.get("sourceRevision")));out.put("cutoff",number(contract.get("through")));
        out.put("decisionOrdinal",number(plan.get("decisionOrdinal")));out.put("consumerVersion",ResearchConsumptionStoreR31.VERSION);
        return out;
    }
    static void prepare(Map<String,Object> plan,PolicySpecR27 child,List<String> refs){
        check(new HashSet<>(refs).size()==refs.size(),"REFERENCE_DUPLICATE");
        String id=ResearchContextR30R1.proposal(child,hash(plan.get("datasetHash")),refs);
        Map<String,Object> edges=new LinkedHashMap<>();
        for(String run:refs){
            Map<String,Object> item=edge(plan,id,child.policyHash(),run);
            if(item!=null)edges.put(run,item);
        }
        if(!edges.isEmpty())plan.put(REFERENCES,edges);
    }
    static Map<String,Object> consumed(SQLiteDatabase db,String view,String run,String proposal,String child,
                                       String consumer,Map<?,?> payload,String original,boolean writing){
        Map<?,?> plan=map(payload.get("actionContractR31"));
        equal(view,map(plan.get("sourceViews")).get(run),"REFERENCE_VIEW");
        Map<String,Object> e=edge(plan,proposal,child,run);
        check(e!=null,"REFERENCE_MISSING");
        equal(child,hash(payload.get("candidateHash")),"REFERENCE_CHILD");
        List<?> refs=list(payload.get("sourceRuns"));
        check(refs.contains(run)&&refs.size()<=4&&refs.size()==new HashSet<>(refs).size(),"REFERENCE_USE");
        if(plan.containsKey(REFERENCES))equal(e,map(plan.get(REFERENCES)).get(run),"REFERENCE_PLAN");
        else if(writing)throw invalid("REFERENCE_PLAN_MISSING");
        String kind=(String)e.get("matrixKind"),matrix=(String)e.get("matrixHash");
        equal(StatsR27.sha256(original),e.get("sourceHash"),"REFERENCE_ORIGINAL");
        if(writing)MatrixAuthorityR24.requireOriginal(db,run,kind,matrix,original);
        else MatrixAuthorityR24.reopen(db,kind,matrix,BuildConfig.SOURCE_COMMIT_R26,original);
        e.put("consumerVersion",ResearchConsumptionStoreR31.VERSION+":"+consumer);
        e.put("referenceHash",StatsR27.sha256(JsonR27.write(e)));
        return e;
    }

    static void verifyPersistentLink(SQLiteDatabase db,String run,String proposal,String child,Map<String,Object> link){
        if(!link.containsKey(FirstBirthR24.KEY)&&(!(link.get("resultContractR31") instanceof Map)
                ||!map(link.get("resultContractR31")).containsKey(KEY)))return;
        try(Cursor q=db.rawQuery("SELECT payload_json FROM r30r1_research_measure WHERE run_id=? AND measure_key=?"
                +" AND kind='RESEARCH_SOURCE_CONSUMPTION' AND parent_hash=? AND block_id='ORIGINAL_BIRTH_GATE_RECEIPT'",
                new String[]{run,"CONSUMED_BY:"+proposal,child})){
            check(q.moveToFirst(),"REFERENCE_NOT_PERSISTED");
            // INSERT OR IGNORE is idempotent only for the identical original.
            equal(JsonR27.write(link),q.getString(0),"REFERENCE_KEY_CONFLICT");
        }
    }

    static final class Counts {
        final Map<String,Set<String>> snapshots=new LinkedHashMap<>(),proposals=new LinkedHashMap<>();
        final Map<String,Long> newest=new LinkedHashMap<>();
        final List<Map<String,Object>> references=new ArrayList<>();
        int legacy,unresolved;
        void add(SQLiteDatabase db,Map<String,Object> row,String view){
            Map<?,?> typed=map(ReportResearchConsumptionR343.json(row,"payload").get("resultContractR31"));
            Map<String,Object> payload=ReportResearchConsumptionR343.json(row,"proposal_payload");
            String run=hash(row.get("run")),child=hash(row.get("child")),proposal=hash(row.get("proposal"));
            Map<String,Object> proof=consumed(db,view,run,proposal,child,(String)row.get("consumer"),payload,(String)row.get("original"),false);
            boolean historical=!typed.containsKey(KEY);
            if(historical){
                check(!map(payload.get("actionContractR31")).containsKey(REFERENCES),"REFERENCE_DELETED");
                legacy++;
            }else equal(proof,typed.get(KEY),"REFERENCE_STORED");
            check(number(row.get("consumed_at"))>0,"REFERENCE_CLOCK");
            String kind=(String)proof.get("matrixKind");
            receipts.add(proposal+"|"+run);
            snapshots.computeIfAbsent(kind,k->new LinkedHashSet<>()).add(hash(proof.get("matrixHash")));
            proposals.computeIfAbsent(kind,k->new LinkedHashSet<>()).add(proposal);
            newest.put(kind,Math.max(newest.getOrDefault(kind,0L),number(row.get("consumed_at"))));
            if(references.size()<12){
                proof.put("method",historical?"REBUILT_FROM_UNIQUE_ORIGINAL":"VERIFIED_SAME_BIRTH_TRANSACTION");
                references.add(proof);
            }
        }
        final Map<String,Set<String>> mentioned=new LinkedHashMap<>();
        final Set<String> receipts=new HashSet<>(),unresolvedBorn=new HashSet<>();
        int proposalRows,badProposals;
        boolean proposalComplete=true;
        // Distinguish a mention in a proposal from an adopted child. In particular
        // a retained proposal may outlive one of its source receipts. Inspect the
        // complete list, not all snapshots sharing the first id.
        void proposals(SQLiteDatabase db){
            String sql="SELECT p.proposal_id,p.state,p.payload_hash,CASE WHEN length(p.payload_json)<=?+0 THEN p.payload_json END"
                    +" FROM r30r1_proposal p JOIN r30r1_analysis_run anchor ON anchor.run_id=p.run_id "
                    +"WHERE p.kind='SUPPORTED_RESEARCH_HYPOTHESIS' AND anchor.source_commit=? "
                    +"ORDER BY p.created_at DESC,p.proposal_id LIMIT "+(ReportResearchConsumptionR343.MAX_ROWS+1);
            int bytes=0;
            try(Cursor q=db.rawQuery(sql,new String[]{String.valueOf(ReportResearchConsumptionR343.MAX_CELL_CHARS),BuildConfig.SOURCE_COMMIT_R26})){
                while(q.moveToNext()){
                    if(proposalRows>=ReportResearchConsumptionR343.MAX_ROWS){proposalComplete=false;break;}
                    String payload=q.getString(3);
                    if(payload!=null&&(bytes+=payload.length())>ReportResearchConsumptionR343.MAX_TOTAL_CHARS){proposalComplete=false;break;}
                    proposalRows++;
                    try{
                        check(payload!=null&&StatsR27.sha256(payload).equals(q.getString(2)),"PROPOSAL_DIGEST");
                        String id=hash(q.getString(0));
                        Map<?,?> saved=map(JsonR27.parse(payload));
                        List<?> sources=list(saved.get("sourceRuns"));
                        check(!sources.isEmpty()&&sources.size()<=4&&new HashSet<>(sources).size()==sources.size(),"PROPOSAL_RUNS");
                        boolean born="CONSUMED".equals(q.getString(1));
                        Map<?,?> plan=saved.get("actionContractR31") instanceof Map?map(saved.get("actionContractR31")):Collections.emptyMap();
                        Map<?,?> views=plan.get("sourceViews") instanceof Map?map(plan.get("sourceViews")):Collections.emptyMap();
                        for(Object item:sources){
                            String run=hash(item);
                            Object view=views.get(run);
                            if(!(view instanceof String)){
                                // The absence of a typed edge cannot confer a matrix identity.
                                if(born)unresolvedBorn.add(id+"|"+run);
                                continue;
                            }
                            if(!((String)view).startsWith("MATRIX:"))continue;
                            String kind=((String)view).substring(7);
                            MatrixRegistryR30.require("R930:"+kind);
                            mentioned.computeIfAbsent(kind,k->new LinkedHashSet<>()).add(id);
                            if(born&&!receipts.contains(id+"|"+run))unresolvedBorn.add(id+"|"+run);
                        }
                    }catch(IllegalArgumentException|ClassCastException bad){badProposals++;proposalComplete=false;}
                }
            }catch(android.database.sqlite.SQLiteException missing){proposalComplete=false;}
        }
        void finish(SQLiteDatabase db,Map<String,Object> out){
            proposals(db);
            Map<String,Map<String,Object>> byKind=new LinkedHashMap<>();
            Set<String> reviewed=new LinkedHashSet<>(mentioned.keySet());
            reviewed.addAll(snapshots.keySet());
            int n=0;
            for(String kind:reviewed){
                Map<String,Object> row=new LinkedHashMap<>();
                long refs=mentioned.getOrDefault(kind,Collections.emptySet()).size();
                long actual=proposals.getOrDefault(kind,Collections.emptySet()).size();
                row.put("proposalReferenceCount",proposalComplete?refs:null);
                row.put("proposalReferenceLowerBound",refs);
                row.put("consumedSnapshotCount",(long)snapshots.getOrDefault(kind,Collections.emptySet()).size());
                row.put("exactChildReceipts",actual);
                row.put("lastConsumedAt",newest.get(kind));
                row.put("futureEffect",null);
                byKind.put(kind,row);n+=actual;
            }
            out.put("proposalRowsScannedR24",proposalRows);
            out.put("proposalScanCompleteR24",proposalComplete);
            out.put("proposalRejectsR24",badProposals);
            out.put("consumedProposalSourcesPendingR24",unresolvedBorn.size());
            out.put("matrixReferencesByKindR24",byKind);
            Map<String,Map<String,Object>> verified=new LinkedHashMap<>();
            for(String kind:snapshots.keySet())verified.put(kind,byKind.get(kind));
            out.put("matrixByKindR24",verified);
            out.put("verifiedMatrixReferencesR24",references);
            out.put("omittedMatrixReferencesR24",Math.max(0,n-references.size()));
            out.put("uniqueLegacyRebuildsR24",legacy);out.put("unprovenMatrixReferencesR24",Math.max(unresolved,unresolvedBorn.size()));
        }
    }
}
