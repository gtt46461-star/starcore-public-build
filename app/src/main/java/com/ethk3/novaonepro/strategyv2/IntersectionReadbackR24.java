package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.QualificationCaseR24.*;
import static com.ethk3.novaonepro.strategyv2.QualificationTrialR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.hash;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.hex;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.require;

/** Independently reopens a single stored development comparison for the snapshot.
 * This checks the failed look, committed plan, page chain and exact summary.
 * It does not re-fetch labels, authorize the programs or assign future credit. */
final class IntersectionReadbackR24 {
    private IntersectionReadbackR24(){}
    static final String KEY="intersectionReadbackR24";
    static final String VERIFIED="DEVELOPMENT_PAGE_CHAIN_VERIFIED";

    static Map<String,Object> reopen(SQLiteDatabase db,String id){
        require(hex(id),"I14_REPORT_ID");
        try(Cursor r=db.rawQuery("SELECT t.case_id,t.owner_proof,t.hypothesis,t.engine,t.stage,t.version,"
                +"t.source,t.revision,t.first,t.last,t.opening,t.offset,t.expected,t.programs,t.contract,t.proof,"
                +"t.created,z.state,z.summary,z.proof,z.finished,w.status,w.trial,w.hypothesis"
                +" FROM "+PLAN+" t JOIN "+RESULT+" z ON z.id=t.id JOIN "+WORK+" w ON w.id=t.case_id"
                +" WHERE t.id=? AND length(CAST(t.programs AS BLOB))<=32768"
                +" AND length(CAST(t.contract AS BLOB))<=16384 AND length(CAST(z.summary AS BLOB))<=4096",
                new String[]{id})){
            require(r.moveToFirst(),"I14_REPORT_SOURCE");
            for(int k=0;k<24;k++)require(r.getType(k)==((k>=7&&k<=12)||k==16||k==20?
                    Cursor.FIELD_TYPE_INTEGER:Cursor.FIELD_TYPE_STRING),"I14_REPORT_TYPE");
            String state=r.getString(17);
            require(R27.equals(r.getString(3))&&"FIXED_GRAPH_SELECT".equals(r.getString(4))
                    &&state.equals(r.getString(21))&&id.equals(r.getString(22))
                    &&r.getString(2).equals(r.getString(23)),"I14_REPORT_WORK");
            Original o=read(db,r.getString(0),r.getString(1),state);
            StrictIntersectionR24.Arms arms=new StrictIntersectionR24.Arms(o);
            Object obj=JsonR27.parse(r.getString(14));
            require(obj instanceof Map,"I14_REPORT_CONTRACT");
            Object origin=((Map<?,?>)obj).get("sourceProvenance");
            long first=r.getLong(8),last=r.getLong(9),opening=r.getLong(10),start=r.getLong(11),n=r.getLong(12);
            require(origin instanceof String&&hex((String)origin)&&hex(r.getString(6))&&r.getLong(7)>=0
                    &&first>0&&last>=first&&opening>0&&r.getLong(16)>=opening&&r.getLong(20)>=r.getLong(16)
                    &&start>=StrictIntersectionR24.LONG&&n>=arms.h.minimumSupport&&n<=arms.h.budgetUnits/3
                    &&start<=Integer.MAX_VALUE-n,"I14_REPORT_RANGE");
            Contract t=new Contract(o,R27,"FIXED_GRAPH_SELECT",arms.h.id,r.getString(6),r.getLong(7),
                    first,last,opening,(int)start,(int)n,arms.programs(),arms.protocol((int)n,(String)origin),r.getString(5));
            require(t.id.equals(id)&&t.proof.equals(r.getString(15))&&t.hypothesis.equals(r.getString(2))
                    &&t.programs.equals(r.getString(13))&&t.contract.equals(r.getString(14)),"I14_REPORT_PIN");
            StrictIntersectionR24.Progress progress=StrictIntersectionR24.restored(db,t);
            Map<String,Object> summary=progress.summary();
            String payload=JsonR27.write(summary),result=hash(t.proof,state,payload);
            require(state.equals(progress.state())&&payload.equals(r.getString(18))&&result.equals(r.getString(19))
                    &&!r.moveToNext(),"I14_REPORT_RECOMPUTE");
            Map<String,Object> receipt=new LinkedHashMap<>();
            receipt.put("verification",VERIFIED);receipt.put("role",ROLE);
            receipt.put("policy",o.policy);receipt.put("trial",id);receipt.put("status",state);
            receipt.put("source",t.source);receipt.put("revision",t.revision);
            receipt.put("version",t.version);receipt.put("ownerProof",o.proof);
            receipt.put("planProof",t.proof);receipt.put("resultProof",result);
            receipt.put("first",first);receipt.put("last",last);
            receipt.put("pages",(n-1)/StrictIntersectionR24.PAGE+1);
            receipt.put("summary",summary);
            return receipt;
        }
    }

    static void append(SQLiteDatabase db,List<Map<String,Object>> trials,Map<String,Object> report){
        // Keep the existing raw rows. Never replace a damaged latest result with an older success.
        for(Map<String,Object> row:trials){
            if(!R27.equals(row.get("engine"))||row.get("state")==null
                    ||"SOURCE_CHANGED_RETRY_WITH_NEW_PIN".equals(row.get("state")))continue;
            String id=String.valueOf(row.get("id"));
            try{
                report.put(KEY,reopen(db,id));
            }catch(IllegalArgumentException|IllegalStateException failure){
                if(failure instanceof IllegalStateException&&(failure.getMessage()==null||
                        !(failure.getMessage().startsWith("R24_STUDY_")||
                          failure.getMessage().startsWith("R24_ARCHIVE_"))))throw failure;
                Map<String,Object> denied=new LinkedHashMap<>();
                denied.put("verification","DEVELOPMENT_PAGE_CHAIN_UNVERIFIED");
                denied.put("trial",id);denied.put("role",ROLE);
                report.put(KEY,denied);
            }
            return;
        }
    }
}
