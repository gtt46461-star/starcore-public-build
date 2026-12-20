package com.ethk3.novaonepro.strategyv2;

/** A rejection belongs to one input. Only the gate's exact short-input
 * observation can request another evaluation on a different dataset. */
public final class RejectedInputR24 {
    private static final String PREFIX="BIRTH_REJECTED(OUTPUT):AVAILABLE_ROWS=";
    private static final int LIMIT=BirthGateR27.PROBE/2;
    private static final String VALUE="CAST(substr(state_reason,"+(PREFIX.length()+1)+") AS INTEGER)";

    // Called in the read, publication preparation and writer predicates.
    // A GLOB ending in [0-9]* also matches non-digit tails. Round-trip the
    // integer, including the prefix. Keep the one dataset parameter last.
    static final String RETRY =
            "state='REJECTED' AND typeof(dataset_hash)='text' AND length(dataset_hash)=64"
            +" AND instr(dataset_hash,char(0))=0 AND dataset_hash NOT GLOB '*[^0-9a-f]*'"
            +" AND typeof(state_reason)='text' AND length(state_reason) BETWEEN "+(PREFIX.length()+1)
            +" AND "+(PREFIX.length()+Integer.toString(LIMIT-1).length())
            +" AND instr(state_reason,char(0))=0 AND "+VALUE+" BETWEEN 0 AND "+(LIMIT-1)
            +" AND state_reason=('"+PREFIX+"'||"+VALUE+")"
            // Some older databases only have the policy row. If an attempt
            // already exists, INSERT OR IGNORE must not conceal a conflict.
            +" AND NOT EXISTS(SELECT 1 FROM r26_evolution old_attempt"
            +" WHERE old_attempt.attempt_id='R27:REJECTED:'||r27_policy.policy_hash||':'||r27_policy.dataset_hash"
            +" AND (old_attempt.policy_hash IS NOT r27_policy.policy_hash"
            +" OR old_attempt.operation IS NOT r27_policy.state_reason"
            +" OR old_attempt.category NOT IN ('BIRTH_REJECTION','ORIGINAL_INPUT_REJECTION')"
            +" OR old_attempt.behavior_novel<>0 OR old_attempt.research_accepted<>0"
            +" OR old_attempt.prospective_qualified<>0 OR old_attempt.verified_improvement<>0))"
            +" AND dataset_hash<>?";

    private RejectedInputR24(){}

    static void verifyOriginal(String policy,String expectedShape,String document,String recordedShape){
        if(recordedShape!=null&&!expectedShape.equals(recordedShape))throw new ResearchStoreR30R1.StaleResearch();
        try{
            PolicySpecR27 prior=PolicySpecR27.parse(document);
            if(!policy.equals(prior.policyHash())||!expectedShape.equals(FormulaIdentityR341.structure(prior)))
                throw new ResearchStoreR30R1.StaleResearch();
        }catch(IllegalArgumentException|ClassCastException|NullPointerException|IndexOutOfBoundsException malformed){
            throw new ResearchStoreR30R1.StaleResearch();
        }
    }

    /** Descriptive only. Neither a grant nor a reference to the live ledger. */
    static int count(String dataset,String reason){
        if(dataset==null||dataset.length()!=64||!dataset.matches("[0-9a-f]{64}")||
                reason==null||!reason.startsWith(PREFIX)||reason.length()<=PREFIX.length())return -1;
        int value=0;
        for(int i=PREFIX.length();i<reason.length();i++){
            char c=reason.charAt(i);
            if(c<'0'||c>'9'||i>PREFIX.length()&&value==0)return -1;
            value=10*value+c-'0';
            if(value>=LIMIT)return -1;
        }
        return value;
    }

    public static String note(String dataset,String reason,boolean conflict){
        int rows=count(dataset,reason);
        String label="生成阶段已拒绝";
        if(rows>=0){
            label+=" · 可用行数 "+rows;
            if(!conflict)label+=" · 仅限新数据集重新审核";
        }else if(reason!=null){
            if(reason.startsWith("BIRTH_REJECTED(TOO_COMPLEX):"))label+=" · 复杂度超限";
            else if(reason.startsWith("BIRTH_REJECTED(COST):"))label+=" · 计算成本超限";
            else if(reason.startsWith("BIRTH_REJECTED(RANGE):"))label+=" · 参数超出范围";
            else if(reason.startsWith("BIRTH_REJECTED(DUPLICATE):"))label+=" · 已有等价策略";
            else if(reason.startsWith("BIRTH_REJECTED(CAUSAL):"))label+=" · 输入时序未通过";
            else if(reason.startsWith("BIRTH_REJECTED(TYPE):"))label+=" · 公式结构未通过";
            else if(reason.startsWith("BIRTH_REJECTED(OUTPUT):"))label+=" · 输出或输入证据未通过";
        }
        return label+(conflict?" · 评分冲突，已隔离":" · 未进入历史筛选");
    }
}
