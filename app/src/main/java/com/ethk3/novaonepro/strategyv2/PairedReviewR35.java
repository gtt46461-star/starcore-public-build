package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;

/** Immutable, compact read-back for the two legacy chapters. Never rerun
 * selection or pool evidence across programs, arms or time windows. */
public final class PairedReviewR35 {
    public final String state, proof, text;
    public final int observations,controls,rescued,lost;
    public final boolean available;

    private PairedReviewR35(String state,String proof,String text,int n,int k,int rescued,int lost) {
        this.state=state;this.proof=proof;this.text=text;observations=n;controls=k;
        this.rescued=rescued;this.lost=lost;available=!proof.isEmpty();
    }
    public static PairedReviewR35 unavailable(String state){
        return new PairedReviewR35(state,"","\n配对原件不可用 | "+state+"\n",0,0,0,0);
    }
    private static int count(Map<?,?> m,String key){
        return Math.toIntExact(((Number)m.get(key)).longValue());
    }
    public static PairedReviewR35 read(SQLiteDatabase copy,long now,boolean future,CancellationSignal stop){
        stop.throwIfCanceled();
        if(!copy.isReadOnly())throw new IllegalArgumentException("R35_EXPECTED_READ_ONLY");
        var data=future?LineageReportR35.capture(copy,now,true,stop):CardReportR35.capture(copy,true,stop);
        stop.throwIfCanceled();
        return future?challenge(data):development(data);
    }
    private static PairedReviewR35 development(Map<String,Object> data){
        String state=(String)data.get("state");
        if(!data.containsKey("arms"))return unavailable(state+" | "+data.get("reason"));
        var b=new StringBuilder("\n开发日历 TRAIN，仅研究。各臂的试验机会分开计算。\n");
        b.append(state).append(" | ").append(data.get("reason")).append(" | ").append(data.get("receipt"))
                .append("\n第").append(data.get("round")).append("轮 ").append(data.get("first")).append("..").append(data.get("through"))
                .append("\n读取预算 ").append(data.get("readPlan")).append("\n首次使用 ").append(data.get("firstUse"))
                .append("\n后继预算 ").append(data.get("nextPlan")).append('\n');
        int n=0,k=0,won=0,lost=0;
        var all=(Map<?,?>)data.get("arms");
        for(String name:new String[]{"FEEDBACK","FIXED"}){
            var arm=(Map<?,?>)all.get(name);
            b.append(name).append(" | 机会 ").append(arm.get("opportunities")).append(" | 命中/出手 ")
                    .append(arm.get("hits")).append('/').append(arm.get("acts")).append(" | 全对照净增试验 ")
                    .append(arm.get("allControlsImproved")).append('/').append(arm.get("trials"))
                    .append(" | Brier ").append(arm.get("brier")).append(" | ").append(arm.get("status")).append('\n');
            var pairs=(Map<?,?>)arm.get("controls");
            for(var pair:pairs.entrySet()){
                var p=(Map<?,?>)pair.getValue();
                b.append(pair.getKey()).append(" 对照试验 ").append(p.get("compared"))
                        .append(" | 救回/损失/同失/同中/非共同出手 ").append(p.get("rescues")).append('/')
                        .append(p.get("regressions")).append('/').append(p.get("commonMisses")).append('/')
                        .append(p.get("commonHits")).append('/').append(p.get("notBothActive"))
                        .append(" | 各段净增×10 ").append(JsonR27.write(p.get("netTenthsByBlock"))).append('\n');
            }
            if("FEEDBACK".equals(name)){
                n=count(arm,"opportunities");k=pairs.size();
                var baseline=(Map<?,?>)pairs.get("NAIVE");
                won=count(baseline,"rescues");lost=count(baseline,"regressions");
            }
        }
        return new PairedReviewR35(state,(String)data.get("receipt"),b.toString(),n,k,won,lost);
    }
    private static PairedReviewR35 challenge(Map<String,Object> data){
        String state=(String)data.get("state");
        var doc=(Map<?,?>)data.get("details");
        if(doc==null)return unavailable(state+" | "+data.get("reason")+
                (data.containsKey("pages")?" | 已结页 "+data.get("pages")+"/"+data.get("requiredPages"):""));
        var comparisons=(Map<?,?>)doc.get("comparisons");
        var roles=(Map<?,?>)doc.get("roles");
        var b=new StringBuilder("\n预登记未来对照，单窗结论不签发证书。\n");
        b.append(state).append(" | ").append(data.get("proof"))
                .append("\n试验 ").append(data.get("ticket")).append(" | ").append(data.get("from")).append("..").append(data.get("through"))
                .append("\n子代 ").append(doc.get("child")).append(" | ").append(doc.get("mechanism")).append('\n');
        int support=Integer.MAX_VALUE;
        for(var pair:comparisons.entrySet()){
            var m=(Map<?,?>)pair.getValue();
            StringJoiner names=new StringJoiner("+");
            for(var r:roles.entrySet())if(pair.getKey().equals(r.getValue()))names.add(String.valueOf(r.getKey()));
            b.append(names).append(" | ").append(pair.getKey()).append(" | ").append(m.get("state"))
                    .append(" | 配对 ").append(m.get("reviewed")).append('/').append(m.get("expected"))
                    .append(" | 救回/损失/同失/同中 ").append(m.get("onlyChildHit")).append('/')
                    .append(m.get("onlyComparatorHit")).append('/').append(m.get("bothMiss")).append('/').append(m.get("bothHit"))
                    .append(" | 全机会净增/下界 ").append(m.get("allOpportunityDelta")).append('/').append(m.get("adjustedLower"))
                    .append(" | 缺口 ").append(m.get("gaps")).append(" | 否决 ").append(m.get("veto")).append('\n');
            support=Math.min(support,count(m,"reviewed"));
        }
        b.append("四段与校准 ").append(JsonR27.write(doc.get(LineageRiskR35.KEY))).append('\n');
        if(comparisons.isEmpty())return unavailable("MISSING_COMPARISONS");
        return new PairedReviewR35(state,(String)data.get("proof"),b.toString(),support,comparisons.size(),0,0);
    }
}
