package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixReceiptR24.n;

/** A policy covering the entire board has a domain, never a position 0.
 * Bind its SELECT breakdown to the execution before the trace is released.
 * A forecast without a signal has no exposure. */
final class BoardDriftR24 {
    private BoardDriftR24(){}
    static final String ABI="TEN_SITE_DRIFT_1";
    static List<Object> capture(List<Object> old,FormulaExecutionR24.Record receipt,
                                EvalContextR27 c,ReplayEvaluatorR27.Trace r,ActionDriftR24 drift){
        int[] selected=new int[10],correct=new int[10];
        int prior=0,turns=0,acts=0,wins=0;
        for(int t=c.split.selectFrom;t<c.split.selectTo;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            if(r.skipped[t]||!r.act[t])continue;
            check(RankRepairR24.known(c.data,t,c.split.selectTo));
            int physical=r.at(t),mask=MemberChoicesR24.choice(r,t);
            int label=c.labels[t][physical-1];
            check(physical>=1&&physical<=10&&label>=1&&label<=10&&Integer.bitCount(mask)==3);
            int h=mask>>>(label-1)&1;
            check(h==r.hit[t]);
            selected[physical-1]++;correct[physical-1]+=h;
            acts++;wins+=h;
            if(prior>0&&prior!=physical)turns++;
            prior=physical;
        }
        check(acts==receipt.acts&&acts==drift.actions&&wins==receipt.hits&&wins==drift.hits);
        List<Object> sites=new ArrayList<>();
        for(int i=0;i<10;i++)sites.add(Arrays.asList(selected[i],correct[i]));
        List<Object> extended=new ArrayList<>(old);
        List<Object> body=Arrays.asList(ABI,receipt.policy,turns,sites);
        extended.add(Arrays.asList(body,ResearchSignalR24.hash(Arrays.asList(old,body))));
        return extended;
    }
    static void append(StringBuilder text,String policy,List<?> raw,ActionDriftR24 drift){
        text.append(" · 十位联选");
        if(raw.size()==7){
            text.append(" · 旧记录未保存各位次数");
            return;
        }
        var pair=list(raw.get(7),2);
        var body=list(pair.get(0),4);
        same(ABI,body.get(0));same(policy,body.get(1));
        same(ResearchSignalR24.hash(Arrays.asList(raw.subList(0,7),body)),pair.get(1));
        int turns=n(body,2),count=0,acts=0,wins=0,most=0;
        var sites=list(body.get(3),10);
        var summary=new StringJoiner("　");
        for(int i=0;i<10;i++){
            var site=list(sites.get(i),2);
            int a=n(site,0),h=n(site,1);
            check(h<=a&&a<=drift.actions);
            if(a>0){
                count++;most=Math.max(most,a);
                summary.add((i+1)+" 位 "+h+"/"+a);
            }
            acts+=a;wins+=h;
        }
        check(acts==drift.actions&&wins==drift.hits&&count>0&&turns>=count-1&&turns<acts&&turns<=2*(acts-most));
        text.append(" · 涉及 ").append(count).append(" 位，换位 ").append(turns).append(" 次")
                .append("\n原选命中 / 信号　").append(summary);
    }
}
