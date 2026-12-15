package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchConsumptionStoreR31.object;

/** Original proposal, rule, birth and evaluation joins on Android builds without SQLite JSON1.
 * Each cursor is streaming. Sorting the business keys in SQL keeps both distinct counts bounded. */
final class RuleUseReportR24 {
    private RuleUseReportR24(){}
    private static final String SQL=" FROM r30r1_proposal p JOIN r30r1_analysis_run a ON a.run_id=p.run_id ";
    private static final String SELECT=" WHERE p.kind='TYPED_GENERATION_RULE' AND a.status='COMMITTED'"+
            " AND a.role='SELECT' AND a.source_commit=? ";
    private static final String CONSUMER="ORIGINAL_BIRTH_GATE_R30_REPAIR1";
    private static final String BIRTH="SELECT u.child_hash,u.rule_id,u.dataset_hash,u.source_run,u.proposal_id,u.generation,"+
            "u.receipt_hash,c.receipt_hash,p.payload_json,m.payload_json,"+
            "EXISTS(SELECT 1 FROM r27_replay_score s WHERE s.policy_hash=u.child_hash AND s.dataset_hash=u.dataset_hash"+
            " AND s.split=? AND s.n_sched>0 AND s.computed_at>=u.created_at)"+SQL+
            " JOIN "+AtomPublicationStoreR31.RULE_USES_R342+" u ON u.proposal_id=p.proposal_id"+
            " AND u.source_run=p.run_id AND u.dataset_hash=a.dataset_hash"+
            " JOIN "+AtomPublicationStoreR31.RULES_R342+" g ON g.rule_id=u.rule_id AND g.dataset_hash<>u.dataset_hash"+
            " AND a.from_ordinal>g.through_ordinal"+
            " JOIN r30r1_consume c ON c.proposal_id=u.proposal_id AND c.child_policy_hash=u.child_hash"+
            " AND c.source_generation=u.generation AND c.consumer_version='"+CONSUMER+"'"+
            " JOIN r30r1_research_measure m ON m.run_id=u.source_run AND m.measure_key='CONSUMED_BY:'||u.proposal_id"+
            " AND m.kind='RESEARCH_SOURCE_CONSUMPTION' AND m.parent_hash=u.child_hash"+
            " AND m.block_id='ORIGINAL_BIRTH_GATE_RECEIPT'"+SELECT+" AND p.state='CONSUMED' ORDER BY u.child_hash";

    static Map<String,Object> payload(String raw){
        if(raw==null||raw.length()>524288)throw new IllegalArgumentException("RULE_USE_PAYLOAD_LENGTH");
        return object(JsonR27.parse(raw));
    }
    private static final class Origin{
        final String dataset;
        final long through;
        Origin(Cursor c){dataset=c.getString(0);through=c.getLong(1);}
    }
    static long[] transfers(SQLiteDatabase db){
        String previous=null;
        long rows=0,datasets=0;
        var rules=new LinkedHashMap<String,Origin>(128,.75f,true);
        try(Cursor c=db.rawQuery("SELECT a.dataset_hash,a.from_ordinal,p.payload_json"+SQL+SELECT+
                " ORDER BY a.dataset_hash",new String[]{BuildConfig.SOURCE_COMMIT_R26})){
            while(c.moveToNext()){
                var dataset=c.getString(0);
                Map<String,Object> p;
                try{p=payload(c.getString(2));}catch(IllegalArgumentException malformed){continue;}
                if(dataset==null||!dataset.equals(p.get("ruleTransferDataset"))||!(p.get("typedRule") instanceof String))continue;
                String id=(String)p.get("typedRule");
                Origin rule=rules.get(id);
                if(rule==null){
                    try(Cursor r=db.rawQuery("SELECT dataset_hash,through_ordinal FROM "+AtomPublicationStoreR31.RULES_R342+
                            " WHERE rule_id=?",new String[]{id})){
                        if(!r.moveToFirst())continue;
                        rule=new Origin(r);
                    }
                    rules.put(id,rule);
                    if(rules.size()>128)rules.remove(rules.keySet().iterator().next());
                }
                if(dataset.equals(rule.dataset)||c.getLong(1)<=rule.through)continue;
                rows++;
                if(!dataset.equals(previous)){previous=dataset;datasets++;}
            }
        }
        return new long[]{rows,datasets};
    }
    static long[] births(SQLiteDatabase db){
        long born=0,scored=0;
        String previous=null,lastScored=null;
        try(Cursor c=db.rawQuery(BIRTH,new String[]{SplitR27.SELECT,BuildConfig.SOURCE_COMMIT_R26})){
            while(c.moveToNext()){
                String child=c.getString(0),id=c.getString(1),dataset=c.getString(2),run=c.getString(3),proposal=c.getString(4);
                String generation=Long.toString(c.getLong(5));
                Map<String,Object> p,m;
                try{p=payload(c.getString(8));m=payload(c.getString(9));}catch(IllegalArgumentException malformed){continue;}
                if(!child.equals(p.get("candidateHash"))||!id.equals(p.get("typedRule"))
                        ||!dataset.equals(p.get("ruleTransferDataset")))continue;
                String use=HashingSU1.fields("R342_RULE_BORN_USE",id,dataset,run,proposal,child,generation);
                String receipt=ResearchContractR30R1.hash(proposal+'|'+child+'|'+generation+'|'+CONSUMER);
                if(!use.equals(c.getString(6))||!use.equals(m.get("typedRuleUseReceipt"))||
                        !receipt.equals(c.getString(7))||!receipt.equals(m.get("receiptHash")))continue;
                if(!child.equals(previous)){previous=child;born++;}
                if(c.getInt(10)==1&&!child.equals(lastScored)){lastScored=child;scored++;}
            }
        }
        return new long[]{born,scored};
    }
    static long[] receipts(SQLiteDatabase db){
        long rows=0,validated=0;
        try(Cursor c=db.rawQuery("SELECT m.payload_json FROM r30r1_research_measure m"+
                " JOIN r30r1_analysis_run r ON r.run_id=m.run_id WHERE m.kind='RESEARCH_SOURCE_CONSUMPTION'"+
                " AND r.source_commit=?",new String[]{BuildConfig.SOURCE_COMMIT_R26})){
            while(c.moveToNext()){
                Object result=payload(c.getString(0)).get("resultContractR31");rows++;
                if(result instanceof Map){
                    Object ok=((Map<?,?>)result).get("validated");
                    if(Boolean.TRUE.equals(ok)||ok instanceof Number&&((Number)ok).doubleValue()==1.0)validated++;
                }
            }
        }
        return new long[]{rows,validated};
    }
}
