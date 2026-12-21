package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.OrderDiscoveryR24.ABI;
import static com.ethk3.novaonepro.strategyv2.OrderDiscoveryR24.SEARCH;
import static com.ethk3.novaonepro.strategyv2.OrderDiscoveryR24.PLAN;
import static com.ethk3.novaonepro.strategyv2.OrderDiscoveryR24.REVIEW;
import static com.ethk3.novaonepro.strategyv2.RankTransportR24.Cut;

/** Reconcile the stored source, clock, routing and paired comparisons.
 * The account view and the research screen keep their distinct denominators.
 */
final class OrderReceiptR24 {
    static boolean keep(String k){return SEARCH.equals(k)||PLAN.equals(k)||REVIEW.equals(k);}
    static boolean any(Map<String,Object> m){return m.containsKey(SEARCH)||m.containsKey(PLAN)||m.containsKey(REVIEW);}
    static void research(Map<String,Object> m){
        check(Boolean.FALSE.equals(m.get("formal"))&&Boolean.FALSE.equals(m.get("independent")));
    }
    static void header(Map<String,Object> m,int gen,String source){
        research(m);
        check(ABI.equals(m.get("version"))&&source.equals(m.get("dataset"))
                &&gen==count(m,"generation",Integer.MAX_VALUE));
        int depth=count(m,"depth",BirthGateR27.MAX_DEPTH);check(depth>=2);
    }
    private static int number(Object x){
        check(x instanceof Integer||x instanceof Long);
        long n=((Number)x).longValue();check(n>=-3000000&&n<=3000000);return (int)n;
    }
    private static int n(List<?> list,int k){
        int v=number(list.get(k));check(v>=0&&v<=10000);return v;
    }
    static void route(StringBuilder out,Map<String,Object> m){
        int length=count(m,"span",10000),paired=count(m,"joint",length),alone=count(m,"alone",length);
        check(paired+alone+count(m,"gap",length)==length);
        int closed=count(m,"closed",paired);
        check(closed+count(m,"expired",paired)+count(m,"voided",paired)+count(m,"open",paired)==paired);
        int trained=count(m,"trained",closed);
        check(closed==trained+count(m,"stale",closed)+count(m,"unused",closed));
        int active=count(m,"scheduled",paired),total=count(m,"planned",length);
        check(total==active+count(m,"fallback",alone));
        int due=count(m,"due",Math.min(active,closed)),fitted=count(m,"credited",Math.min(trained,due));
        check(fitted==count(m,"localFits",trained)&&fitted==count(m,"treeFits",trained));
        int changes=count(m,"reordered",due),won=count(m,"won",changes),lost=count(m,"lost",changes);
        check(won+lost<=changes&&count(m,"depth",OrderTreeR24.DEPTH)>=0);
        int late=count(m,"late",closed),retired=count(m,"retired",trained);
        count(m,"restarts",length);count(m,"switches",active);count(m,"splits",active);
        int issued=0,resolved=0,swapped=0,raised=0,harmed=0;
        for(var raw:list(m.get("experts"),OrderTreeR24.EXPERTS)){
            var line=list(raw,7);
            int a=n(line,0),b=n(line,1),v=n(line,2),u=n(line,3),w=n(line,4);
            check(u+w<=v&&v<=b&&b<=a);
            issued+=a;resolved+=b;swapped+=v;raised+=u;harmed+=w;
            finite(line.get(5));finite(line.get(6));
        }
        check(issued==paired&&resolved==closed&&swapped==changes&&raised==won&&harmed==lost);
        out.append("\n训练与筛选合计 · 双方可评分 ").append(paired).append(" 期 · 到账 ").append(closed)
                .append(" 期 · 迟到 ").append(late).append(" 期 · 出手期训练 ").append(fitted).append(" 次");
        out.append("\n换号已结 ").append(changes).append(" 次 · 增加命中 ").append(won)
                .append(" 次 · 损失命中 ").append(lost).append(" 次 · 模型重建 ").append(retired).append(" 次");
    }
    static void factorial(StringBuilder out,Map<String,Object> m,int total){
        var v=list(m.get("cells"),4);
        int a=number(v.get(0)),u=number(v.get(1)),z=number(v.get(2)),b=number(v.get(3));
        same(m.get("rankAtFixedClock"),Arrays.asList(u-a,b-z));
        same(m.get("clockAtFixedRank"),Arrays.asList(a-z,u-b));
        int delta=u-a-b+z;
        same(m.get("interaction"),delta);same(m.get("unit"),"EXPOSED_NET_TENTHS");
        int paired=count(m,"common",total),x=count(m,"onlyClock",total),y=count(m,"onlyRank",total);
        check(paired+x+y<=total);
        int coverage=number(m.get("coverageDelta"));check(coverage>=-30*x-69*y&&coverage<=69*x+30*y);
        for(int k:new int[]{a,u,z,b})check(k>=-30*paired&&k<=69*paired);
        out.append("\n共同可评分 ").append(paired).append(" 期");
        if(paired>0)out.append(String.format(Locale.ROOT,
                " · 固定甲时机换用乙顺序 %+.1f · 固定乙时机换回甲顺序 %+.1f（开发单位）",(u-a)/10.,(z-b)/10.));
    }
    static boolean tail(Map<String,Object> receipt,int span){
        boolean effect=CircuitReceiptR24.payment(receipt,span);
        int acts=count(receipt,"actions",span),ref=count(receipt,"parentActions",span);
        int hits=count(receipt,"hits",acts),base=count(receipt,"parentHits",ref);
        int both=count(receipt,"joint",span);
        boolean eligible=count(receipt,"valid",span)>=60&&both>=6&&acts>=15&&ref>=15
                &&count(receipt,"changed",both)>0&&count(receipt,"rescued",both)>=count(receipt,"harmed",both)
                &&number(receipt.get("netDeltaTenths"))>0&&100*hits>=35*acts&&hits*ref>base*acts
                &&count(receipt,"longest",acts)<=count(receipt,"parentLongest",ref);
        same(receipt.get("pass"),eligible);
        return effect&&eligible;
    }
    static void append(StringBuilder out,Map<String,Object> r,int gen,String source){
        if(!any(r))return;
        if(r.containsKey(SEARCH)){
            var report=row(r.get(SEARCH));header(report,gen,source);
            same(report.get("scope"),"EXPOSED_COHORT_TRAIN_PREFIX");
            int all=count(report,"union",Integer.MAX_VALUE),eligible=count(report,"eligible",all);
            out.append("\n\n选时和排序 · 可组合来源 ").append(eligible).append('/').append(all);
            String state=(String)report.get("state");
            if("BUDGET_WAIT".equals(state))out.append(" · 等待预算");
            else if("NO_PARTNERS".equals(state))out.append(" · 缺少同位置来源");
            else{
                int pairs=count(report,"examined",Integer.MAX_VALUE),tried=count(report,"supported",pairs);
                int blocked=count(report,"rejectedClock",pairs);
                check(pairs<=(long)eligible*(eligible-1)&&tried+blocked+count(report,"excluded",pairs)<=pairs);
                same(state,tried>0?"QUESTION":"NO_SUPPORTED_PAIR");
                same(report.get("paid"),report.get("quote"));
                out.append(" · 三段样本和时机均合格的配对 ").append(tried).append('/').append(pairs)
                        .append(" · 因出手比例排除 ").append(blocked).append(" 对");
            }
        }
        if(!r.containsKey(PLAN)){check(!r.containsKey(REVIEW));return;}
        var p=row(r.get(PLAN));header(p,gen,source);
        same(p.get("scope"),"EXPOSED_COHORT_TRAIN_PREFIX");
        String state=(String)p.get("state");
        if(!"PROPOSED".equals(state)){
            check(!r.containsKey(REVIEW)&&Arrays.asList("BUDGET_WAIT","DEPTH","READOUT_RANGE","CONTRACT").contains(state));
            out.append("\n上轮配对未形成可执行公式");return;
        }
        var s=PolicySpecR27.parse((String)p.get("formula"));
        check(OrderStudyR24.tracks(s)&&s.meta.operator.equals(OrderStudyR24.OP+s.ast.op)
                &&s.meta.generation==gen&&s.meta.parents.size()==2&&RankTransportR24.complete(s)
                &&s.fullJson().equals(p.get("formula"))&&s.policyHash().equals(p.get("child"))
                &&s.ast.op.equals(p.get("law"))&&s.position>0&&s.position<=10);
        for(String h:s.meta.parents)check(h.matches("[a-f0-9]{64}"));
        check(!s.meta.parents.get(0).equals(s.meta.parents.get(1)));
        int stop=count(p,"tailFrom",10000),end=count(p,"tailTo",10000);
        int span=end-stop;check(span>0&&span<=512);
        var t=row(p.get("tail"));var u=row(p.get("tailTransfer"));
        boolean supported=tail(t,span)&tail(u,span);same(supported,p.get("supported"));
        for(String field:new String[]{"actions","hits","longest"})same(t.get(field),u.get(field));
        var m=row(r.get(REVIEW));research(m);same(OrderDiscoveryR24.hash(p),m.get("plan"));
        out.append("\n第 ").append(s.position).append(" 位 · ")
                .append(RankTransportR24.TENSOR.equals(s.ast.op)?"双序交互":"有向循环")
                .append(" · 公式 ").append(s.policyHash(),0,12);
        out.append("\n选时来源 ").append(s.meta.parents.get(0),0,10)
                .append(" · 排序来源 ").append(s.meta.parents.get(1),0,10);
        int acts=count(t,"actions",span),hits=count(t,"hits",acts);
        out.append("\n训练尾段 ").append(acts==0?"无出手样本":hits+"/"+acts)
                .append(supported?" · 通过对照":" · 未通过对照");
        boolean entered="BORN".equals(m.get("admission"));same(m.get("executed"),entered);
        if("NOT_EXECUTED".equals(m.get("state"))){
            check(!entered&&!m.containsKey("result"));same(m.get("passed"),false);
            out.append("\n未进入筛选");return;
        }
        same(m.get("scope"),"EXPOSED_COHORT_SELECT");
        var values=row(m.get("result"));var score=new Score(values,count(values,"opportunities",10000));
        out.append(entered?"\n筛选段":"\n仅作对照").append(" · 可评分 ").append(score.valid).append('/').append(score.n);
        if(score.acts>0)out.append(String.format(Locale.ROOT,
                " · 命中 %d/%d（%.2f%%） · 最长连失 %d 次",score.hits,score.acts,100.*score.hits/score.acts,
                values.get("longestObservedActionLosses")));
        else out.append(" · 无出手样本");
        var process=row(m.get("process"));same(process.get("span"),end+score.n);
        route(out,process);factorial(out,row(m.get("factorial")),score.n);
        var arms=new LinkedHashMap<String,Boolean>();
        arms.put("CLOCK_PARENT",true);arms.put("RANK_PARENT",true);arms.put("RECIPROCAL",false);
        for(Cut k:OrderStudyR24.ARMS)arms.put(k.name(),k==Cut.TRANSFER||k==Cut.ADDITIVE);
        boolean gained=CircuitReceiptR24.controls(out,m,score,arms,false);
        long attempts=Math.multiplyExact(1L+gen,Math.multiplyExact(
                (long)count(p,"examined",Integer.MAX_VALUE)*OrderStudyR24.LAWS.size(),4+OrderStudyR24.ARMS.size()));
        same(m.get("attempts"),attempts);
        var timing=ChronologyControlR24.reopen(m.get("calendar"),score,attempts);
        boolean pass=entered&&supported&&gained&&timing.passed()&&score.acts>0
                &&100L*score.acts>=15L*score.n&&100L*score.hits>=35L*score.acts
                &&count(values,"longestObservedActionLosses",score.acts)<=CertificateGateR27.MAX_LOSS_STREAK;
        same(m.get("passed"),pass);
        same(m.get("state"),entered?pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN":"STUDY_ONLY");
        out.append(pass?" · 通过开发检验，仍需独立验证":" · 尚未证明稳定增益");
    }
}
