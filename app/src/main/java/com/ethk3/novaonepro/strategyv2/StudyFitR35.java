package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** Independent ledger check. Retirement does not erase a development
 * attempt. A fixed policy replay has no inferred optimizer step. */
final class StudyFitR35 {
    static final String KEY="executionR35";
    private StudyFitR35(){}

    static Map<String,Object> link(FormulaExecutionR24.Record r){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("proof",r.proof);m.put("trace",r.trace);
        m.put("trainFrom",r.start);m.put("trainThrough",r.cut);
        m.put("selectFrom",r.first);m.put("selectThrough",r.last);
        m.put("trainRows",r.train);m.put("fittedSamples",r.fit);
        m.put("trainingStepsChanged",r.changed);m.put("scored",r.scored);
        m.put("trainedAndUsed",r.trained()&&r.used()&&r.acts>0);
        return m;
    }
    // Keep the study row bounded. The complete ordered losses remain in
    // the matching generation, including every unsuccessful attempt.
    static Map<String,Object> comparison(Map<?,?> row,String execution){
        var link=new LinkedHashMap<String,Object>();
        for(String key:new String[]{"slot","program","result","units","opportunities","actions","hits",
                "parentSet","weakest","mean","lower"})if(row.containsKey(key))link.put(key,row.get(key));
        link.put("trial",StatsR27.sha256(JsonR27.write(row)));
        link.put("receipt",pairProof(link,execution));
        return link;
    }
    private static String pairProof(Map<?,?> link,String execution){
        var body=new LinkedHashMap<>(link);body.remove("receipt");
        return StatsR27.sha256(JsonR27.write(Arrays.asList("STUDY_PAIRS_R35_1",execution,body)));
    }
    static boolean actual(Map<?,?> m){
        return m.containsKey(KEY)&&Boolean.TRUE.equals(map(m.get(KEY)).get("trainedAndUsed"));
    }

    static void verify(SQLiteDatabase db,String proposal,String child,String dataset,int generation,Map<?,?> detail){
        FormulaExecutionR24.Record r;
        try(Cursor c=db.rawQuery("SELECT "+FormulaExecutionR24.COLUMNS+" FROM "+FormulaExecutionR24.TABLE+
                " WHERE policy=? AND dataset=? AND generation=?",new String[]{child,dataset,Integer.toString(generation)})){
            if(!c.moveToFirst()){
                check(!detail.containsKey(KEY),"STUDY_EXECUTION_MISSING");
                return; // Historic trace without counters cannot earn an optimizer receipt.
            }
            r=FormulaExecutionR24.Record.read(c);
        }
        if(detail.containsKey(KEY))
            equal(JsonR27.write(link(r)),JsonR27.write(detail.get(KEY)),"STUDY_EXECUTION");
        check(r.scored==number(detail.get("observed"))&&r.acts==number(detail.get("actions"))
                &&r.hits==number(detail.get("hits"))&&r.scored-r.acts==number(detail.get("passes"))
                &&r.tau.equals(Double.toHexString(JsonR27.num(detail.get("temperature")))),"STUDY_COUNTS");
        equal("DEVELOPMENT_SELECT_ONLY",detail.get("scope"),"STUDY_ROLE");
        String sql="SELECT c.consumer_version,c.receipt_hash,q.payload_hash,"+
                "CASE WHEN length(CAST(q.payload_json AS BLOB))<=524288 THEN q.payload_json END,"+
                "CASE WHEN length(CAST(p.spec_json AS BLOB))<=524288 THEN p.spec_json END "+
                "FROM r30r1_consume c JOIN r30r1_proposal q ON q.proposal_id=c.proposal_id "+
                "JOIN r27_policy p ON p.policy_hash=c.child_policy_hash AND p.birth_generation=c.source_generation "+
                "WHERE c.proposal_id=? AND c.child_policy_hash=? AND c.source_generation=? "+
                "AND p.dataset_hash=? AND q.state='CONSUMED'";
        try(Cursor c=db.rawQuery(sql,new String[]{proposal,child,Integer.toString(generation),dataset})){
            check(c.moveToFirst()&&c.getString(3)!=null&&c.getString(4)!=null,"STUDY_OWNER");
            equal(ResearchContractR30R1.hash(proposal+'|'+child+'|'+generation+'|'+c.getString(0)),c.getString(1),"STUDY_RECEIPT");
            equal(StatsR27.sha256(c.getString(3)),c.getString(2),"STUDY_PAYLOAD");
            Map<?,?> payload=map(JsonR27.parse(c.getString(3)));
            equal(child,payload.get("candidateHash"),"STUDY_CANDIDATE");
            Object document=payload.get("candidate");
            check(document instanceof String,"STUDY_DOCUMENT");
            PolicySpecR27 stored=PolicySpecR27.parse(c.getString(4)),candidate=PolicySpecR27.parse((String)document);
            equal(child,stored.policyHash(),"STUDY_POLICY");
            equal(child,candidate.policyHash(),"STUDY_GRAPH");
            check(stored.position==number(detail.get("position")),"STUDY_POSITION");
            List<String> parents=stored.meta==null?Collections.emptyList():stored.meta.parents;
            equal(parents.isEmpty()?null:parents.get(0),detail.get("parent"),"STUDY_PARENT");
            if(detail.containsKey(DevelopmentPairsR35.KEY)){
                var link=map(detail.get(DevelopmentPairsR35.KEY));
                equal(pairProof(link,r.proof),link.get("receipt"),"STUDY_PAIRS_RECEIPT");
                equal(StatsR27.sha256(stored.fullJson()),link.get("program"),"STUDY_PAIRS_PROGRAM");
                hash(link.get("trial"));
                if(link.containsKey("opportunities"))
                    check(number(link.get("opportunities"))==r.scored&&number(link.get("actions"))==r.acts
                        &&number(link.get("hits"))==r.hits,"STUDY_PAIRS_REPLAY");
                if(link.containsKey("parentSet"))
                    equal(DevelopmentPairsR35.parentKey(parents),link.get("parentSet"),"STUDY_PAIRS_SET");
                if(DevelopmentPairsR35.COMPLETE.equals(link.get("result")))
                    check(parents.contains(link.get("weakest"))&&real(link.get("lower"))<=real(link.get("mean")),"STUDY_PAIRS_LIMIT");
                else check(!link.containsKey("mean")&&!link.containsKey("lower"),"STUDY_PAIRS_UNSUPPORTED");
            }
            if(stored.meta!=null&&DirectedFlowR35.OP.equals(stored.meta.operator))
                check(detail.containsKey(KEY)&&stored.fullJson().equals(document),"STUDY_FLOW");
        }
    }
}
