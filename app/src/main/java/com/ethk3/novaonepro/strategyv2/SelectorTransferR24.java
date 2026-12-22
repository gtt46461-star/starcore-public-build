package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.*;

/**
 * The pre-halving lanes already retain their own syntax and comparison
 * history. Add one question about the previous action rule, derived from
 * its independently recomputed triple stream. No SELECT response or
 * fitted parameter is passed to the new solver.
 */
final class SelectorTransferR24 {
    static final String KEY="selectorQuestionR24";
    private SelectorTransferR24(){}
    static void capture(Map<String,Object> stats,Map<String,Object> review,
                        EvalContextR27 c,PolicySpecR27 s,ReplayEvaluatorR27.Trace actual,
                        ReplayEvaluatorR27.Trace repeated){
        if(actual==null||stats.get(ActionDriftLedgerR24.KEY)==null)return;
        Object receipt=object(stats.get(ActionDriftLedgerR24.KEY)).get(s.policyHash());
        if(receipt==null)return;
        var d=ActionDriftLedgerR24.decode(receipt,s.meta.generation,c.data.datasetHash);
        if(!d.selection)return;
        var proof=FormulaExecutionR24.measure(c,s,s.meta.generation,actual);
        var v=(List<?>)receipt;
        check(proof!=null&&proof.proof.equals(v.get(4))&&s.position==number(v.get(5)));
        ActionDriftR24.verify(v.get(6),c,repeated);
        review.put(KEY,Arrays.asList(s.policyHash(),v));
    }
    static void bind(Map<String,Object> stats,Map<String,Object> item,Map<?,?> result){
        // All four lineages begin with a copy of the old slot. A new
        // executed policy replaces the owner even if it has NO timing
        // fault. Never leave its predecessor's question on the new owner.
        // A wait/rejection leaves the previous donor and receipt intact.
        if(!result.containsKey(KEY)){
            if(Boolean.TRUE.equals(result.get("executed"))){
                check(Boolean.FALSE.equals(result.get("formal"))&&item.get("policy")!=null);
                item.remove(KEY);
            }
            return;
        }
        var q=InductionReadbackR24.list(result.get(KEY),2);
        check(Boolean.TRUE.equals(result.get("executed"))&&Boolean.FALSE.equals(result.get("formal"))&&
                q.get(0).equals(item.get("policy"))&&hash(q.get(1)).equals(
                        hash(object(stats.get(ActionDriftLedgerR24.KEY)).get(q.get(0)))));
        item.put(KEY,q);
    }
    static Object question(Map<?,?> item,PolicySpecR27 p){
        if(item==null||item.get(KEY)==null)return null;
        var q=InductionReadbackR24.list(item.get(KEY),2);
        var receipt=InductionReadbackR24.list(q.get(1),7);
        check(p!=null&&p.policyHash().equals(q.get(0))&&number(receipt.get(0))==p.meta.generation&&
                number(receipt.get(5))==p.position&&ActionDriftR24.read(receipt.get(6)).selection);
        return q;
    }
    static Object from(Map<?,?> plan){
        Object v=plan.containsKey("direction")?plan.get("direction"):plan.get("origin");
        if(!(v instanceof Map))return null;
        var origin=object(v);
        if(origin.get(KEY)==null)return null;
        var q=InductionReadbackR24.list(origin.get(KEY),2);
        check(q.get(0).equals(origin.get("parent")));
        var receipt=InductionReadbackR24.list(q.get(1),7);
        int born=Math.toIntExact(number(receipt.get(0)));
        check(born>=0&&born<number(plan.get("generation"))&&ActionDriftLedgerR24.decode(receipt,born,
                (String)plan.get("dataset")).selection);
        return q;
    }
    static void charge(Map<?,?> plan,List<Long> units,int stop){
        if(from(plan)!=null)units.add(Math.multiplyExact(InvariantRuleR24.WORK,stop));
    }
    static RuleProgramR24 fit(List<RuleInductionR24.Example> observations,int avoid,
                              Map<String,Object> r,boolean transfer){
        if(transfer){
            // The training recipe is decided before observing these
            // examples. No retry using a second algorithm after a veto.
            r.put("available",observations.size());
            if(observations instanceof SetRegimeR24.Ordered)
                r.put(SetRegimeR24.CALENDAR,((SetRegimeR24.Ordered)observations).clock.receipt());
            return InvariantRuleR24.learn(observations,avoid,r);
        }
        var tree=RuleInductionR24.learn(observations,avoid,r);
        return tree!=null?tree:RuleTensorR24.learn(observations,avoid,r);
    }
    static void describe(StringBuilder text,Map<String,Object> plan,Map<String,Object> predicate){
        Object source=from(plan);
        check((source!=null)==predicate.containsKey(InvariantRuleR24.KEY));
        if(source==null)return;
        var q=(List<?>)source;
        var v=(List<?>)q.get(1);
        check(hash(q).equals(predicate.get(KEY)));
        text.append("\n继承时机问题 · 第 ").append(v.get(0)).append(" 代 ")
                .append(((String)q.get(0)),0,12);
        ActionDriftR24.describe(text,v.get(6));InvariantRuleR24.describe(text,predicate);
    }
}
