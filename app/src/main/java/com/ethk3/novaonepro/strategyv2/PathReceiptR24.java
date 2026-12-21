package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PathStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;

/** Detached research projection. No selection or accounting reads this text. */
final class PathReceiptR24 {
    static List<?> list(Object x,int size){need(x instanceof List&&((List<?>)x).size()==size);return (List<?>)x;}
    static double finite(Object x){
        need(x instanceof Number&&Double.isFinite(((Number)x).doubleValue()));
        return ((Number)x).doubleValue();
    }
    static PathInductionR24.Coordinates bands(Object raw,int limit){
        var values=list(raw,MARKS.length);
        var counts=new PathInductionR24.Coordinates();
        for(int i=0;i<values.size();i++){
            var a=list(values.get(i),4);need(number(a.get(0))==MARKS[i]);
            int bound=MARKS[i]-(i>0?MARKS[i-1]:0);
            counts.observations[i]=number(a.get(1));
            counts.response[i]=finite(a.get(2));counts.variance[i]=finite(a.get(3));
            need(counts.observations[i]<=bound&&Math.abs(counts.response[i])<=10.*counts.observations[i]
                    &&counts.variance[i]>=0&&(counts.variance[i]>0)==(counts.observations[i]>0));
        }
        need(counts.n()<=limit);return counts;
    }
    static void append(StringBuilder out,Map<String,Object> full,int gen,String source){
        if(!full.containsKey(PLAN)){need(!full.containsKey(RESULT));return;}
        var p=verify(row(full.get(PLAN)),gen,source);
        var r=verify(row(full.get(RESULT)),gen,source);
        need(p.get("seal").equals(r.get("plan"))&&Objects.equals(p.get("build"),r.get("build"))
                &&p.get("train").equals(r.get("train"))&&p.get("select").equals(r.get("select")));
        var train=list(p.get("train"),2);var select=list(p.get("select"),2);
        int recent=number(p.get("current")),stop=number(train.get(1));
        int span=number(select.get(1))-number(select.get(0));
        need(span>0&&stop==number(select.get(0))&&recent<=stop-number(train.get(0))&&recent>=360);
        var claims=row(p.get("children"));var outcomes=row(r.get("children"));
        need(outcomes.keySet().equals(claims.keySet())&&claims.size()<=number(p.get("room"))&&number(p.get("room"))<=TYPES.length);
        int older=0;
        out.append("\n位置路径组合 · 本轮训练 ").append(recent).append(" 期，筛选 ").append(span).append(" 期");
        if(p.get("clock")!=null){
            var m=list(p.get("clock"),7);
            older=number(m.get(1));int usable=number(m.get(6));
            boolean bundle=PathArchiveR24.BUILT.equals(p.get("original"));
            need((bundle?PathArchiveR24.SEED.equals(m.get(0))&&older==PathArchiveR24.MAX:
                    PathArchiveR24.PUBLISHED.equals(p.get("original"))&&m.get(0) instanceof String&&
                            ResearchDutyR24.hex((String)m.get(0)))&&usable<=older&&usable<=8000&&older<=PathArchiveR24.MAX
                    &&number(m.get(5))<number(p.get("earliest"))&&number(m.get(4))<=number(m.get(5)));
            out.append(bundle?"\n包内训练历史 ":"\n已发布导入历史 ").append(older).append(" 行，断档 ")
                .append(number(m.get(2))).append(" 处，末 8000 个期号内有 ").append(usable).append(" 行");
            if(bundle)out.append("，跨过下一截止时间 ").append(number(m.get(3))).append(" 行");
            out.append("。历史行不增加筛选或独立验证样本。");
        }else out.append("，未使用更早的独立历史段。");
        if(claims.isEmpty())out.append("\n没有得到可复算的路径组合。");
        for(String law:TYPES){
            if(!claims.containsKey(law))continue;
            var claim=row(claims.get(law));var actual=row(outcomes.get(law));
            PolicySpecR27 s=PolicySpecR27.parse((String)claim.get("formula"));
            need(tracks(s)&&legal(s.ast)&&s.meta.generation==gen&&law.equals(s.ast.op)
                    &&s.policyHash().equals(claim.get("policy"))&&s.policyHash().equals(actual.get("policy")));
            var observations=bands(claim.get("bands"),recent);
            out.append("\n").append(OrthogonalPathR24.describe(s.ast)).append(" · 位置 ").append(s.position)
                    .append(" · ").append(s.policyHash(),0,10).append(" · ").append(claim.get("origin"))
                    .append("，可用关系 ").append(observations.n()).append(" 期");
            if(claim.containsKey("challenge")){
                var proposed=PolicyAstR27.parse((String)claim.get("challenge"));
                need(legal(proposed)&&older>0&&law.equals(proposed.op)&&
                        Boolean.valueOf(proposed.equals(s.ast)).equals(claim.get("transferred")));
                var a=bands(claim.get("reference"),older);var b=bands(claim.get("recent"),recent);
                if(!proposed.equals(s.ast))out.append("，旧关系未迁移");
                else{
                    double sign=Math.signum(a.z(5,7));
                    need(sign*a.z(5,7)>1&&sign*a.z(0,5)>1&&sign*b.z(0,7)>0);
                }
            }
            if("NOT_REPLAYED".equals(actual.get("state"))){
                out.append("，未进入筛选回放（").append(actual.get("stage")).append("）。");
                continue;
            }
            need("EXPOSED_SELECT".equals(actual.get("state"))&&s.fullJson().equals(actual.get("formula")));
            var measure=row(actual.get("summary"));var proof=row(actual.get("band"));var log=list(actual.get("training"),10);
            var windows=list(log.get(9),MARKS.length);
            var arms=row(actual.get("controls"));need(arms.size()==ARMS.length);
            int a=number(measure.get("actions")),h=number(measure.get("hits"));
            int missing=number(measure.get("unscored")),held=number(measure.get("holds"));
            need(span==number(measure.get("opportunities"))&&missing+held+a==span&&h<=a&&
                    number(proof.get("acts"))==a&&number(proof.get("hits"))==h);
            for(var arm:ARMS){
                var control=list(arms.get(arm.name()),2);
                need(number(row(control.get(0)).get("opportunities"))==span&&number(row(control.get(1)).get("valid"))<=span);
            }
            int lead=0;
            out.append("\n  各窗口主导期数");
            for(int j=0;j<MARKS.length;j++){
                var w=list(windows.get(j),3);int n=number(w.get(2));
                need(number(w.get(0))==MARKS[j]&&n<=number(w.get(1)));lead+=n;
                if(number(w.get(1))>0)out.append("　").append(MARKS[j]).append("期 ").append(n);
            }
            need(lead==number(log.get(3)));
            if(lead==0)out.append("　无可用窗口");
            out.append("，已学习 ").append(number(log.get(0))).append(" 期，含延迟 ").append(number(log.get(1))).append(" 期");
            out.append("\n  筛选段命中 ").append(h).append('/').append(a);
            if(a==0){need(measure.get("rate")==null);out.append("（无出号样本）");}
            else{
                need(Math.abs(finite(measure.get("rate"))-h/(double)a)<1.e-9);
                out.append(String.format(Locale.ROOT,"（%.2f%%）",100.*h/a));
                out.append("，最长连失 ").append(number(measure.get("longestObservedActionLosses")));
            }
            out.append("，停手 ").append(held).append("，未评分 ").append(missing);
            String why=String.valueOf(actual.get("why"));
            boolean extend="EXPOSED_ONLY_CONTINUE".equals(why);
            need(Boolean.valueOf(extend).equals(actual.get("extend")));
            if(extend){
                need("WITHIN_BAND".equals(proof.get("state"))&&a>=250&&100L*h>=35L*a);
                out.append("。下一代可延伸，仍须独立验证。");
            }else{
                out.append("。重建原因　");
                switch(why){
                    case "OVERALL_BELOW_35":out.append("整体低于 35%");break;
                    case "WINDOW_BELOW_35":out.append("某段低于 35%");break;
                    case "SPREAD_AT_LEAST_3":out.append("相邻胜率相差至少 3 个百分点");break;
                    case "NEED_250_VERIFIED_ACTS":out.append("可核实出号不足 250 次");break;
                    case "WEAKER_THAN_CONTROL":out.append("同段收益弱于对照");break;
                    case "INSUFFICIENT_PROPER_SCORE_OR_COVERAGE":out.append("概率评分或覆盖不足");break;
                    default:throw new IllegalArgumentException("R24_PATH_STATE");
                }
            }
        }
    }
    private PathReceiptR24(){}
}
