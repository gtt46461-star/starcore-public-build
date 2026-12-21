package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;

/** Keep the exposed rank-repair study readable on the actual research
 * sheet, including a negative result. Do not reclassify recalled parent
 * outcomes or a counterfactual model vote as a live account event. */
final class RankDestinationNoteR24 {
    static final String KEY="destinationReadbackR24";
    private RankDestinationNoteR24(){}
    static void write(Map<String,Object> stats,EvalContextR27 c,PolicySpecR27 s,
                      Map<String,Object> result){
        if(!result.containsKey("destination"))return;
        var q=row(stats.get(EpisodeStudyR24.PREVIOUS));var plan=row(stats.get(EpisodeStudyR24.KEY));
        check(s.ast.op.equals(RankDestinationR24.OP)&&
                Boolean.FALSE.equals(q.get("formal"))&&Boolean.FALSE.equals(result.get("formal"))&&
                s.policyHash().equals(plan.get("child"))&&ResearchSignalR24.hash(plan).equals(result.get("plan")));
        var r=new LinkedHashMap<String,Object>();
        r.put("dataset",c.data.datasetHash);r.put("gen",s.meta.generation);
        r.put("formal",false);r.put("independent",false);r.put("through",c.split.selectTo);
        r.put("selectFrom",c.split.selectFrom);
        r.put("slot",s.position);r.put("policy",s.policyHash());r.put("source",q.get("parent"));
        r.put("question",plan.get(ActionDriftR24.KEY));
        r.put("record",result.get("destination"));
        r.put("full",result.get("full"));r.put("state",result.get("state"));r.put("passed",result.get("passed"));
        var arms=new ArrayList<Object>();
        for(Object raw:list(result.get("controls"),6)){
            var arm=row(raw);
            arms.add(Arrays.asList(arm.get("arm"),arm.get("summary"),arm.get("better")));
        }
        r.put("controls",arms);r.put("seal",ResearchSignalR24.hash(r));
        if(stats.containsKey(KEY))same(stats.get(KEY),r);else stats.put(KEY,r);
    }
    private static int n(List<?> v,int index,int max){
        long k=ResearchSignalR24.number(v.get(index));check(k>=0&&k<=max);return (int)k;
    }
    private static void activity(StringBuilder text,Object record,int end){
        var a=list(record,16);check(RankDestinationR24.ABI.equals(a.get(0)));
        int issued=n(a,1,end),settled=n(a,2,issued),late=n(a,3,settled);
        int expired=n(a,4,issued),open=n(a,5,RankDestinationR24.WAIT),skipped=n(a,6,end);
        int resets=n(a,7,end),eligible=n(a,8,issued),mixed=n(a,9,eligible),onTime=n(a,10,settled);
        check(settled+expired+open==issued&&issued+skipped==end&&onTime+late==settled);
        int gated=n(a,13,issued),saved=n(a,14,gated),lost=n(a,15,gated-saved);
        text.append("\n预测 ").append(issued).append("，已知结果 ").append(settled)
                .append("（迟到 ").append(late).append("），待揭晓 ").append(open)
                .append("，到期或随断点清除 ").append(expired).append("，无预测 ").append(skipped)
                .append("，断点 ").append(resets);
        text.append("\n有证据参与混合 ").append(mixed).append('/').append(eligible)
                .append("，实际调整 ").append(gated).append("，改号得失 +").append(saved).append("/−").append(lost);
        var report=list(a.get(11),MARKS.length);
        int votes=0;
        for(int h=0;h<MARKS.length;h++){
            var item=list(report.get(h),4);check(n(item,0,10000)==MARKS[h]);
            int active=n(item,1,Math.min(eligible,Math.max(0,end-MARKS[h])));
            int paid=n(item,2,Math.min(onTime,active)),weight=n(item,3,active*3);
            check(weight==0||paid>=10);
            votes+=weight;
            if(h==0||h%3==1)text.append('\n');else text.append(" · ");
            text.append(MARKS[h]).append(" 期 ");
            if(active==0)text.append("未形成可测窗口");
            else text.append("按时复核 ").append(paid).append('/').append(active);
        }
        var axes=list(a.get(12),3);int total=0;
        text.append("\n位置路径获权次数");
        for(int j=0;j<3;j++){
            int w=n(axes,j,eligible*MARKS.length);total+=w;
            text.append(j==0?" 单步 ":j==1?" · 顺向 ":" · 反向 ").append(w);
        }
        check(votes==total&&total>=mixed&&total<=mixed*RankDestinationR24.EXPERTS);
    }
    private static void countText(StringBuilder out,Score score){
        if(score.acts==0)out.append("无出号样本");
        else out.append(String.format(Locale.ROOT,"%d/%d（%.2f%%）",score.hits,score.acts,100.*score.hits/score.acts));
    }
    static void append(StringBuilder text,Map<String,Object> stats,int gen,String source){
        if(!stats.containsKey(KEY))return;
        var r=new LinkedHashMap<>(row(stats.get(KEY)));
        var seal=r.remove("seal");
        check(ResearchSignalR24.hash(r).equals(seal)&&Boolean.FALSE.equals(r.get("formal"))&&
                Boolean.FALSE.equals(r.get("independent"))&&source.equals(r.get("dataset"))&&
                count(r,"gen",Integer.MAX_VALUE)==gen&&gen>0);
        int end=count(r,"through",10000),length=end-count(r,"selectFrom",end),slot=count(r,"slot",10);
        check(length>0&&slot>=1);
        String p=(String)r.get("policy"),parent=(String)r.get("source");
        check(p.matches("[0-9a-f]{64}")&&parent.matches("[0-9a-f]{64}")&&!p.equals(parent));
        var drift=ActionDriftR24.read(r.get("question"));check(drift.ordering());
        text.append("\n整列去向 · 第 ").append(slot).append(" 位 · 原式 ").append(parent,0,12)
                .append(" → 新式 ").append(p,0,12);
        ActionDriftR24.describe(text,drift.values());
        text.append("\n训练至筛选的累计学习记录");
        activity(text,r.get("record"),end);
        text.append("\n仅筛选段 · 新式命中 ");
        var full=new Score(r.get("full"),length);
        countText(text,full);
        var controls=list(r.get("controls"),6);
        String[] keys={"RETIRED_PARENT","RENEWAL","NO_INTERACTION","NO_BALANCE","SHORT_ONLY","NO_GATE"};
        String[] names={"原式","原名次转移","移除交互","移除整列约束","仅短中期","移除时机保护"};
        boolean passed=Boolean.TRUE.equals(r.get("passed"));
        for(int j=0;j<keys.length;j++){
            var v=list(controls.get(j),3);
            check(keys[j].equals(v.get(0))&&v.get(2) instanceof Boolean);
            var other=new Score(v.get(1),length);
            if(j==0)check(other.acts>=drift.actions&&other.hits>=drift.hits&&
                    other.acts-other.hits>=drift.actions-drift.hits);
            if(passed)check(Boolean.TRUE.equals(v.get(2))&&full.hits*(long)other.acts>other.hits*(long)full.acts);
            text.append(j%2==0?"\n":" · ").append(names[j]).append(' ');countText(text,other);
        }
        same(r.get("passed"),passed);same(r.get("state"),passed?"DEVELOPMENT_RECOVERY":"NO_RELIABLE_RECOVERY");
        if(passed)check(full.acts>0&&100L*full.hits>=35L*full.acts);
        text.append(passed?"\n通过开发检验，未计入正式结算":"\n未证明排序改善");
    }
}
