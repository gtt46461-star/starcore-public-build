package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/** Summaries of the exact forecast before a failed challenger loses its
 * trace. They include holds for diagnosis only. The execution receipt
 * remains authoritative for the actions, curve and policy identity. */
final class ActionDriftLedgerR24 {
    static final String KEY="exposedActionDifferencesR24";
    private ActionDriftLedgerR24(){}
    static void offer(Map<String,Object> stats,EvalContextR27 c,int gen,PolicySpecR27 p,
                      ReplayEvaluatorR27.Trace trace){
        if(c.split.selectSize()<2*WinEnvelopeR24.WIDTH||!FormulaMechanismR24.structural(p))return;
        var change=ActionDriftR24.observe(c,trace);
        if(change==null)return;
        var proof=FormulaExecutionR24.measure(c,p,gen,trace);
        if(proof==null)return;
        // Copy on write. Existing checkpoints and a suspended quantum
        // must not observe mutations through a shared map.
        var records=new LinkedHashMap<String,Object>();
        if(stats.containsKey(KEY))records.putAll(row(stats.get(KEY)));
        List<Object> v=Arrays.asList(gen,c.data.datasetHash,false,false,proof.proof,p.position,change.values());
        if(BoardProgramR24.root(p))v=BoardDriftR24.capture(v,proof,c,trace,change);
        Object old=records.put(p.policyHash(),v);
        // An interrupted pre-upgrade generation may have the earlier
        // seven-field receipt. Compare its entire content before upgrading.
        if(old!=null)same(old,v.size()==8&&old instanceof List&&((List<?>)old).size()==7?v.subList(0,7):v);
        stats.put(KEY,records);
    }
    static ActionDriftR24 decode(Object raw,int gen,String dataset){
        return decode(list(raw,7),gen,dataset,false);
    }
    private static ActionDriftR24 decode(List<?> v,int gen,String dataset,boolean allowBoard){
        check(MatrixReceiptR24.n(v,0)==gen&&dataset.equals(v.get(1))
                &&Boolean.FALSE.equals(v.get(2))&&Boolean.FALSE.equals(v.get(3))
                &&v.get(4) instanceof String&&((String)v.get(4)).matches("[a-f0-9]{64}"));
        int pos=MatrixReceiptR24.n(v,5);check(pos>=1&&pos<=10&&v.size()==7||allowBoard&&pos==BoardProgramR24.DOMAIN);
        return ActionDriftR24.read(v.get(6));
    }
    static void append(StringBuilder text,Map<String,Object> stats,int gen,String dataset){
        if(!stats.containsKey(KEY))return;
        var map=row(stats.get(KEY));check(!map.isEmpty());
        text.append("\n总胜率达标但分段不稳的结构公式 · ").append(map.size()).append(" 条");
        for(var key:new TreeSet<>(map.keySet())){
            check(key.matches("[a-f0-9]{64}"));
            var raw=map.get(key);
            var a=list(raw,raw instanceof List&&((List<?>)raw).size()==8?8:7);
            var change=decode(a,gen,dataset,true);
            text.append("\n公式 ").append(key,0,12);
            if(MatrixReceiptR24.n(a,5)==BoardProgramR24.DOMAIN)BoardDriftR24.append(text,key,a,change);
            else text.append(" · 第 ").append(a.get(5)).append(" 位");
            ActionDriftR24.describe(text,a.get(6));
        }
    }
}
