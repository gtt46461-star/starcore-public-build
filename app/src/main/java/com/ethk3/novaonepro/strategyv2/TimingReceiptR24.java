package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixReceiptR24.n;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.TimingCreditR24.Counts;

/** Recompute the paired accounting before presenting any timing effect. */
final class TimingReceiptR24 {
    static Counts read(Object raw,int closed){
        var data=list(raw,11);
        var c=new Counts();
        c.paid=n(data,0);c.reference=n(data,1);c.hits=n(data,2);
        c.added=n(data,3);c.wrong=n(data,4);c.missed=n(data,5);c.saved=n(data,6);
        check(c.paid==closed&&c.reference<=closed&&c.hits<=c.reference
                &&c.missed<=c.hits&&c.saved<=c.reference-c.hits
                &&c.added+c.wrong<=closed-c.reference);
        // The last two signed integers are recomputed from actual events.
        // Do not use a reported percentage or a gain supplied by the caller.
        same(data,c.values());
        return c;
    }
    static void line(StringBuilder text,Counts paid){
        text.append("，多中 ").append(paid.added).append("，多错 ").append(paid.wrong)
                .append("，漏中 ").append(paid.missed).append("，避错 ").append(paid.saved);
    }
    static int describe(StringBuilder text,Object item,int mark,int closed,int limit){
        var data=list(item,6);check(n(data,0)==mark);
        var own=read(data.get(1),closed);var common=read(data.get(2),closed);
        int changed=n(data,3),used=n(data,4);
        double gain=finite(data.get(5));
        check(changed<=closed&&used<=changed&&common.changes()<=changed&&Math.abs(gain)<=changed+1.e-8);
        if(mark==0){
            check(common.changes()==used&&used==changed&&used<=limit
                    &&own.acts()==common.acts()&&own.correct()==common.correct());
            text.append("\n时机学习 · 训练及筛选的固定三号对比，按时结算 ").append(closed)
                    .append(" 次，采用新时机 ").append(used).append(" 次");
            text.append("\n原日程 ").append(own.hits).append("/").append(own.reference)
                    .append(" → 调整后 ").append(own.correct()).append("/").append(own.acts());
            line(text,own);
            text.append("\n按调整后已有记录逐期比较");line(text,common);
            text.append("\n下列各窗独立对比，重叠期次不相加，未计入正式结算");
        }else if(closed>0){
            text.append("\n").append(mark).append(" 期 · 已反馈 ").append(closed)
                    .append(" 次，采用 ").append(used).append(" 次");
            line(text,own);
            text.append(String.format(Locale.ROOT,"，平方误差减少 %+.5f",gain));
        }
        return used;
    }
    private static void sides(StringBuilder text,Map<String,Object> m,int issued,int paid,int used){
        var directions=list(m.get("direction"),5);
        var live=list(m.get("actual"),6);
        var all=read(live.get(1),paid);
        var actual=read(live.get(2),paid);
        int altered=0,asked=0,closed=0,paidGranted=0,eligible=0;
        text.append("\n分开验证多出号与少出号，均只统计按时反馈的单步比较");
        for(int j=0;j<2;j++){
            var r=list(directions.get(j),9);
            int mismatch=n(r,0),window=n(r,1),choice=n(r,2),run=n(r,3),grant=n(r,4);
            int opportunities=n(r,5),hits=n(r,6),applied=n(r,7),right=n(r,8);
            int aligned=window+choice+run+grant;
            check(aligned<=issued&&opportunities<=aligned&&hits<=opportunities
                    &&right<=applied&&applied<=grant&&right<=hits
                    &&applied-right<=opportunities-hits&&grant-applied<=aligned-opportunities);
            check(right==(j==0?actual.added:actual.missed)
                    &&applied-right==(j==0?actual.wrong:actual.saved));
            asked+=aligned+mismatch;altered+=grant;closed+=opportunities;
            eligible+=aligned;paidGranted+=applied;
            text.append(j==0?"\n增加出号":"\n减少出号").append(" · 同期同号比较 ").append(opportunities)
                    .append(" 次，其中命中 ").append(hits).append(" 次，实际采用并反馈 ").append(applied)
                    .append(" 次\n未采用 · 时钟不一致 ").append(mismatch).append("，本窗数据不足或无增益 ")
                    .append(window).append("，切换后无足够增益 ").append(choice).append("，连失保护 ").append(run);
        }
        check(asked<=issued&&altered==used&&paidGranted==actual.changes()&&closed<=paid&&eligible-closed<=issued-paid);
        int highest=n(directions,2),prior=n(directions,3);
        check(highest<=actual.acts()-actual.correct()&&prior<=all.reference-all.hits&&n(directions,4)<=10000);
        text.append("\n按时单步最长连失 ").append(prior).append(" → ").append(highest);
    }
    static void show(StringBuilder text,Map<String,Object> windows){
        show(text,windows,true);
    }
    static void show(StringBuilder text,Map<String,Object> windows,boolean split){
        var m=row(windows.get("schedules"));
        var p=list(windows.get("paired"),7);int issued=n(p,0),paid=n(p,1);
        check(m.size()==(split?6:5)&&split==m.containsKey("direction")&&WindowTimingR24.ABI.equals(m.get("version"))
                &&count(m,"issued",10000)==issued);
        int picked=count(m,"adjusted",issued);
        int used=describe(text,m.get("actual"),0,paid,picked);
        var schedules=list(m.get("bands"),MARKS.length);
        var measures=list(windows.get("windows"),MARKS.length);
        int total=0;
        for(int i=0;i<MARKS.length;i++){
            int closed=n(list(measures.get(i),6),2);
            check(closed<=paid);
            total+=describe(text,schedules.get(i),MARKS[i],closed,used);
        }
        check(total==used&&picked-used<=issued-paid);
        if(split)sides(text,m,issued,paid,picked);
    }
    private TimingReceiptR24(){}
}
