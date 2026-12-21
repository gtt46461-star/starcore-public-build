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
        check(ClockExchangeR24.joint(s.ast.op)&&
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
        boolean exchange=ClockExchangeR24.kind(s.ast.op);
        if(exchange){
            r.put("exchange",result.get("exchange"));r.put("sameSchedule",result.get("sameSchedule"));
        }
        for(Object raw:list(result.get("controls"),exchange?9:6)){
            var arm=row(raw);
            arms.add(Arrays.asList(arm.get("arm"),arm.get("summary"),arm.get("better")));
        }
        r.put("controls",arms);r.put("seal",ResearchSignalR24.hash(r));
        if(stats.containsKey(KEY))same(stats.get(KEY),r);else stats.put(KEY,r);
    }
    private static int n(List<?> v,int index,int max){
        long k=ResearchSignalR24.number(v.get(index));check(k>=0&&k<=max);return (int)k;
    }
    private static void activity(StringBuilder text,Object record,int end,boolean exchange){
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
        if(exchange)text.append("\n有窗口支持换号的期数 ").append(mixed).append('/').append(eligible);
        else text.append("\n有证据参与混合 ").append(mixed).append('/').append(eligible)
                .append("，实际调整 ").append(gated).append("，改号得失 +").append(saved).append("/−").append(lost);
        var report=list(a.get(11),MARKS.length);
        int votes=0;
        for(int h=0;h<MARKS.length;h++){
            var item=list(report.get(h),4);check(n(item,0,10000)==MARKS[h]);
            int active=n(item,1,Math.min(eligible,Math.max(0,end-MARKS[h])));
            int paid=n(item,2,Math.min(onTime,active)),weight=n(item,3,active*3);
            if(!exchange)check(weight==0||paid>=10);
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
    private static void calendar(StringBuilder text,Map<?,?> r,int end,int length,Score full,Score original){
        var record=list(r.get("record"),16);
        var c=list(r.get("exchange"),13);
        check(ClockExchangeR24.VERSION.equals(c.get(0)));
        double rate=finite(c.get(1));
        check(rate>0&&rate<1&&full.acts==original.acts&&full.valid==original.valid);
        int predictions=n(c,2,end),actions=n(c,3,predictions),offered=n(c,4,actions);
        int executed=n(c,5,offered),closed=n(c,6,executed),saved=n(c,7,closed),lost=n(c,8,closed-saved);
        int gaps=n(c,9,executed-closed),originalOnly=n(c,10,predictions);
        check(predictions==originalOnly+n(record,1,end)&&executed-closed-gaps<=1);
        var pair=list(r.get("sameSchedule"),4);
        int unchanged=n(pair,0,full.acts),different=n(pair,1,full.acts-unchanged);
        int plus=n(pair,2,different),minus=n(pair,3,different-plus);
        check(unchanged+different==full.acts&&full.acts<=length&&different<=executed&&
                full.hits-original.hits==plus-minus&&plus<=full.hits&&minus<=original.hits);
        text.append(String.format(Locale.ROOT,"\n锁定原式前 %.2f%% 的条件 · 本次筛选同出手 %d 期",rate*100.,full.acts))
                .append("，换号 ").append(different).append(" 期，挽回 ").append(plus).append("，损失 ").append(minus);
        text.append("\n含训练期 · 提议 ").append(offered).append("，实际采用 ").append(executed)
                .append("，按时复核 ").append(closed).append("（+").append(saved).append("/−").append(lost).append("）");
        var windows=list(record.get(11),MARKS.length);
        var movement=list(c.get(11),MARKS.length);
        var path=list(c.get(12),7);
        int frames=n(path,0,end),trained=n(path,1,frames),switched=n(path,2,Math.max(0,frames-1));
        int steps=n(path,3,trained*RankDestinationR24.EXPERTS);
        check(frames==n(record,8,end)&&steps>=trained*RankDestinationR24.A);
        double fitted=finite(path.get(4)),equal=finite(path.get(5));
        if(trained==0)check(fitted==0&&equal==0);
        var leading=list(path.get(6),MARKS.length);
        int total=0;
        text.append("\n完整分配矩阵学习 ").append(trained).append('/').append(frames).append(" 期，主窗口切换 ").append(switched);
        if(trained>0)text.append(String.format(Locale.ROOT,"，相对等权的平均对数得分变化 %+.5f",(fitted-equal)/trained));
        text.append("\n各窗口主导期数 / 含断点前已结样本的期数");
        for(int h=0;h<MARKS.length;h++){
            var period=list(movement.get(h),4);var winner=list(leading.get(h),2);
            int active=n(list(windows.get(h),4),1,end);
            int offeredHere=n(period,1,active*RankDestinationR24.A);
            n(period,2,offeredHere);
            int reused=n(period,3,active),lead=n(winner,1,active);
            check(n(period,0,10000)==MARKS[h]&&n(winner,0,10000)==MARKS[h]);
            total+=lead;
            if(h%3==0)text.append('\n');else text.append(" · ");
            text.append(MARKS[h]).append(" 期 ");
            if(active==0)text.append("无样本");else text.append(lead).append('/').append(reused);
        }
        check(total==frames);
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
        boolean exchange=r.containsKey("exchange");
        check(exchange==r.containsKey("sameSchedule"));
        activity(text,r.get("record"),end,exchange);
        text.append("\n仅筛选段 · 新式命中 ");
        var full=new Score(r.get("full"),length);
        countText(text,full);
        var controls=list(r.get("controls"),exchange?9:6);
        String[] keys={"RETIRED_PARENT","RENEWAL","NO_INTERACTION","NO_BALANCE","SHORT_ONLY","NO_GATE","NO_ARCHIVE","NO_CONTEXT","ORIGINAL_ASSIGNMENT"};
        String[] names={"原式","原名次转移","移除交互","移除整列约束","仅短中期",exchange?"移除换号保护":"移除时机保护","断点清空","移除窗口学习","原分配模型"};
        if(exchange)calendar(text,r,end,length,full,new Score(list(controls.get(0),3).get(1),length));
        boolean passed=Boolean.TRUE.equals(r.get("passed"));
        for(int j=0;j<controls.size();j++){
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
