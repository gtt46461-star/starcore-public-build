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
            if(stored.meta!=null&&DirectedFlowR35.OP.equals(stored.meta.operator))
                check(detail.containsKey(KEY)&&stored.fullJson().equals(document),"STUDY_FLOW");
        }
    }
}
