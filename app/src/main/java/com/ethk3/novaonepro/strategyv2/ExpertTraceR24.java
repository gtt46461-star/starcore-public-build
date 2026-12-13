package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;

/** One deterministic selection ticket per attempt. Audit-only experts retain
 * the original prescription but never get an executable gate receipt. */
public final class ExpertTraceR24 {
    private ExpertTraceR24(){}
    public static final String STEP="R24_EXPERT_GATE_1";
    static final String FIELD="expertTicketR24",VERSION="EXPERT_CHOICE_V1";
    static final String DDL="CREATE TABLE IF NOT EXISTS r24_expert_gate(ticket TEXT PRIMARY KEY,"+
            "source TEXT NOT NULL,dataset TEXT NOT NULL,generation INTEGER NOT NULL,child TEXT NOT NULL,"+
            "outcome TEXT NOT NULL,reason TEXT NOT NULL,recorded INTEGER NOT NULL,proof TEXT NOT NULL)";
    public static void install(SQLiteDatabase db){db.execSQL(DDL);}

    static String issue(ExpertProposalsR27.Proposal p,String data,int generation,int draw,int ordinal,
                        ResearchContextR30R1 research){
        Map<String,Object> m=new LinkedHashMap<>(p.sourceInputs);
        m.put("version",VERSION);m.put("datasetHash",data);m.put("source",BuildConfig.SOURCE_COMMIT_R26);
        m.put("draw",draw);m.put("ordinal",ordinal);m.put("generation",generation);
        m.put("program",p.spec==null?null:p.spec.fullJson());
        Map<String,Double> weights=research==null?Collections.emptyMap():research.expertWeightsR335();
        if(!weights.isEmpty())m.put("sourceRunR09",research.expertSourceR24());
        m.put("chance",weights.isEmpty()?1.0/ExpertProposalsR27.EXPERTS.length:weights.get(p.expert));
        p.sourceInputs=Collections.unmodifiableMap(m);
        return StatsR27.sha256(p.json());
    }
    static String proof(String ticket,String source,String data,int generation,String child,String outcome,String reason,long now){
        return StatsR27.sha256(JsonR27.write(Arrays.asList(VERSION,ticket,source,data,generation,child,outcome,reason,now)));
    }
    static void gate(ResearchWriteQueueR27.Batch b,String ticket,String data,int generation,
                     String child,String outcome,String reason,long now){
        String source=BuildConfig.SOURCE_COMMIT_R26;
        ResearchContractR30R1.sha(ticket);ResearchContractR30R1.sha(child);
        if(reason==null)reason="";
        if(reason.length()>1024)reason=reason.substring(0,1024);
        String proof=proof(ticket,source,data,generation,child,outcome,reason,now);
        b.add("INSERT INTO r24_expert_gate VALUES(?,?,?,?,?,?,?,?,?)",
                ticket,source,data,generation,child,outcome,reason,now,proof);
    }
}
