package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BudgetedQueryR927;
import com.ethk3.novaonepro.ResearchMainlineContributionAuditR922;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;

/** R18 has one row per proposal/confirmation/trade path. A policy is not a trade key.
 * Query the immutable decision owner, including on pages beyond the graph display cap.
 * This reader has no writer, learner, eligibility or settlement entry point. */
final class ExactGraphR24 {
    private ExactGraphR24(){}
    private static final String MISSING="MISSING_SOURCE:r974_exact_real_receipt";
    private static final String JOIN=" FROM r30r1_proposal p "
            +" LEFT JOIN r30r1_consume c ON c.proposal_id=p.proposal_id"
            +" LEFT JOIN r27_policy s ON s.policy_hash=c.child_policy_hash"
            +" LEFT JOIN r30_frozen_confirm f ON f.policy_hash=c.child_policy_hash"
            +" LEFT JOIN r27_certificate k ON k.policy_hash=f.registration_experiment_id"
            +" LEFT JOIN r27_eprocess e ON e.policy_hash=f.registration_experiment_id";
    private static final String REAL=" LEFT JOIN r974_exact_real_receipt h ON h.candidate_id='"
            +MainlineFreezeProofR31.PREFIX+"'||f.registration_experiment_id AND length(f.registration_experiment_id)>0";
    private static final String BASE="SELECT p.run_id,p.proposal_id,c.child_policy_hash,s.state,f.task_key,"
            +"f.state,f.verified,f.registration_experiment_id,k.status,e.state";
    private static final String[] SCOPE={"p.run_id","p.proposal_id","c.child_policy_hash","f.task_key","f.registration_experiment_id"};
    private static final String[] SCOPE_REAL={"h.candidate_id","h.model_hash","h.certificate_hash","h.target_issue",
            "h.authorization_hash","CAST(h.trade_id AS TEXT)","h.proof_hash"};
    private static final String[] LABELS={"analysisRun","proposal","childHash","admissionState","confirmationTask",
            "confirmationState","verified","experiment","certificateStatus","sequentialState",
            "candidateId","modelHash","certificateHash","targetIssue","authorizationKey","tradeId","predictionProof"};

    private static String reason(Map<String,Object> r,boolean available){
        if(!available)return MISSING;
        if(r.get("childHash")==null)return "NO_CHILD_AT_SNAPSHOT";
        if(r.get("confirmationTask")==null)return "CHILD_WITHOUT_FROZEN_CONFIRMATION";
        if(!Integer.valueOf(1).equals(r.get("verified")))return "CONFIRMATION_NOT_VERIFIED";
        if(r.get("experiment")==null||"".equals(r.get("experiment")))return "NO_REGISTERED_EXPERIMENT";
        if(r.get("candidateId")!=null)return "ORIGINAL_AUTHORIZATION_TRADE_OR_RANK_MISMATCH";
        if(!"ACTIVE".equals(r.get("certificateStatus")))return "NO_CURRENT_ACTIVE_CERTIFICATE";
        return "NO_EXACT_REAL_RECEIPT"; // missing receipt cannot prove an explicit PASS
    }
    private static boolean same(Map<String,Object> r,Map<String,Object> receipt){
        if(receipt==null||!Integer.valueOf(1).equals(r.get("verified")))return false;
        for(String k:Arrays.asList("modelHash","targetIssue","tradeId","certificateHash","predictionProof"))
            if(r.get(k)==null||!r.get(k).equals(receipt.get(k)))return false;
        return Objects.equals(r.get("authorizationKey"),receipt.get("authorizationHash"))
                &&Objects.equals(r.get("candidateId"),receipt.get("policy"))
                &&(MainlineFreezeProofR31.PREFIX+r.get("experiment")).equals(receipt.get("policy"));
    }

    static void page(SQLiteDatabase db,Map<String,Object> f,String filter,long offset,int limit){
        if(offset<0||limit<1||limit>40)throw new IllegalArgumentException("R18_PAGE");
        f.put("role","FUTURE");f.put("formalReadOnly",true);
        boolean available;
        try(Cursor c=db.rawQuery("SELECT 1 FROM main.sqlite_master WHERE type='table' AND name='r974_exact_real_receipt'",null)){
            available=c.moveToFirst();
        }
        f.put("settlementAttributionScope",available?"EXACT_REAL_DECISION_AND_AUTHORITATIVE_DRAW_READBACK":MISSING);
        f.put("naturalQualityState","EVALUATE_INDEPENDENT_REGISTERED_FUTURE_RECEIPTS");
        String from=JOIN+(available?REAL:"");
        List<String> args=new ArrayList<>();
        if(filter!=null&&!filter.isEmpty()){
            List<String> cols=new ArrayList<>(Arrays.asList(SCOPE));
            if(available)cols.addAll(Arrays.asList(SCOPE_REAL));
            from+=" WHERE ("+String.join("=? OR ",cols)+"=?)";
            args.addAll(Collections.nCopies(cols.size(),filter));
        }
        String count="SELECT COUNT(*),COUNT(DISTINCT p.proposal_id),COUNT(DISTINCT c.child_policy_hash),"
                +"COUNT(DISTINCT f.task_key)"+(available?",COUNT(DISTINCT h.trade_id)":"")+from;
        try(Cursor c=BudgetedQueryR927.query(db,count,args.toArray(new String[0]))){
            if(!c.moveToFirst())throw new IllegalStateException("R18_NO_SCOPE");
            f.put("totalRows",c.getLong(0));f.put("distinctProposals",c.getLong(1));
            f.put("distinctChildren",c.getLong(2));f.put("distinctConfirmations",c.getLong(3));
            f.put("distinctReceiptTrades",available?c.getLong(4):null);
        }
        String projection=BASE+(available?",h.candidate_id,h.model_hash,h.certificate_hash,h.target_issue,"
                +"h.authorization_hash,h.trade_id,h.proof_hash":",NULL,NULL,NULL,NULL,NULL,NULL,NULL");
        String order=" ORDER BY p.created_at DESC,p.proposal_id,f.task_key"
                +(available?",h.target_issue DESC,h.trade_id DESC":"")+" LIMIT ? OFFSET ?";
        args.add(String.valueOf(limit));args.add(String.valueOf(offset));
        Set<String> targets=new LinkedHashSet<>();List<Map<String,Object>> paths=new ArrayList<>();
        try(Cursor q=BudgetedQueryR927.query(db,projection+from+order,args.toArray(new String[0]))){
            while(q.moveToNext()){
                Map<String,Object> r=point(q.getString(1),q.isNull(2)?0:1,1,"从分析、子代、确认到原交易逐键匹配");
                for(int i=0;i<LABELS.length;i++){
                    if(q.isNull(i))r.put(LABELS[i],null);
                    else if(i==6)r.put(LABELS[i],q.getInt(i));
                    else if(i==15)r.put(LABELS[i],q.getLong(i));
                    else r.put(LABELS[i],q.getString(i));
                }
                String issue=(String)r.get("targetIssue");
                if(TargetIssueResolver.isValid(issue))targets.add(issue);
                paths.add(r);
            }
        }
        Map<String,Map<String,Object>> exact=ResearchMainlineContributionAuditR922.exactAtTargetsR24(db,targets);
        Set<String> keys=new HashSet<>();
        for(Map<String,Object> r:paths){
            Map<String,Object> resolved=exact.get(r.get("targetIssue"));
            Map<String,Object> receipt=same(r,resolved)?resolved:null;
            String key=StatsR27.sha256(JsonR27.write(Arrays.asList(r.get("analysisRun"),r.get("proposal"),r.get("childHash"),
                    r.get("confirmationTask"),r.get("experiment"),r.get("candidateId"),r.get("modelHash"),
                    r.get("certificateHash"),r.get("targetIssue"),r.get("authorizationKey"),r.get("tradeId"))));
            if(!keys.add(key))throw new IllegalStateException("R18_DUPLICATE_PATH");
            r.put("originalPathR24",key);r.put("realAuthorization",receipt==null?null:receipt.get("authorizationHash"));
            r.put("attributedRealSettlement",receipt);
            r.put("attributionReason",receipt==null?reason(r,available):"MATCHED_ORIGINAL_POLICY_MODEL_AUTHORIZATION_AND_TRADE_KEYS");
            r.put("lastStage",receipt==null?r.get("attributionReason"):receipt.get("state"));
            points(f).add(r);
        }
        f.put("pageOffset",offset);f.put("pageRows",paths.size());
        f.put("moreOriginals",offset+paths.size()<(Long)f.get("totalRows"));
        f.put("receiptTradeScope","DISTINCT_ORIGINAL_CANDIDATES_BEFORE_AUTHORIZATION_CHECK_NOT_SETTLEMENTS");
        f.put("uniqueRealOwner","DecisionGateEngine_AND_SettlementEngine");f.put("naturalQuality","NOT_PROVEN");
    }
}
