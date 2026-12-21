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
        boolean matrix=!claims.isEmpty()&&routed(claims.keySet().iterator().next());
        String[] laws=matrix?ROUTED:TYPES;
        need(Arrays.asList(laws).containsAll(claims.keySet()));
        for(String law:laws){
            if(!claims.containsKey(law))continue;
            var claim=row(claims.get(law));var actual=row(outcomes.get(law));
            PolicySpecR27 s=PolicySpecR27.parse((String)claim.get("formula"));
            need(tracks(s)&&legal(s.ast)&&s.meta.generation==gen&&law.equals(s.ast.op)
                    &&s.policyHash().equals(claim.get("policy"))&&s.policyHash().equals(actual.get("policy")));
            var observations=bands(claim.get("bands"),recent);
            out.append("\n").append(OrthogonalPathR24.describe(s.ast)).append(" · 位置 ").append(s.position)
                    .append(" · ").append(s.policyHash(),0,10).append(" · ").append(claim.get("origin"))
                    .append("，可用关系 ").append(observations.n()).append(" 期");
            if(matrix)PathRevisionR24.show(out,claim,s,stop);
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
            var arms=row(actual.get("controls"));
            var expected=matrix?TRANSFER_ARMS:ARMS;
            need(arms.size()==expected.length);
            int a=number(measure.get("actions")),h=number(measure.get("hits"));
            int missing=number(measure.get("unscored")),held=number(measure.get("holds"));
            need(span==number(measure.get("opportunities"))&&missing+held+a==span&&h<=a&&
                    number(proof.get("acts"))==a&&number(proof.get("hits"))==h);
            for(var arm:expected){
                var control=list(arms.get(arm.name()),2);
                need(number(row(control.get(0)).get("opportunities"))==span&&number(row(control.get(1)).get("valid"))<=span);
            }
            if(matrix){
                if(s.program!=null){
                    var clock=list(actual.get("clockControl"),3);
                    need(PathRevisionR24.parentClock(s).policyHash().equals(clock.get(0)));
                    need(list(clock.get(1),8).get(7) instanceof Boolean&&clock.get(2) instanceof Boolean);
                    if(Boolean.TRUE.equals(actual.get("extend")))need(Boolean.TRUE.equals(clock.get(2)));
                }else need(!actual.containsKey("clockControl"));
                int waiting=number(actual.get("waitingAtClose"));
                need(waiting<=missing&&finite(actual.get("historicalTenths"))==PathPairR24.net(a,h));
                var returns=row(actual.get("pairedTenths"));need(returns.keySet().equals(arms.keySet()));
                for(String name:returns.keySet()){
                    var equivalent=PathPairR24.read(returns.get(name));
                    var control=row(list(arms.get(name),2).get(1));
                    need(equivalent.a.valid+equivalent.b.valid==number(control.get("valid"))&&
                            equivalent.a.common+equivalent.b.common==number(control.get("commonActions")));
                }
                var comparison=PathPairR24.read(returns.get("SCALAR"));
                need(digest(comparison.picks()).equals(digest(actual.get("changedPicks"))));
                out.append(String.format(Locale.ROOT,"\n  历史筛选盈亏 %+.1f，截止未见结果 %d 期，未计正式账",
                        PathPairR24.net(a,h)/10.,waiting));
                var fields=list(actual.get("channels"),5);
                var groups=list(fields.get(4),PathTransferR24.ROUTES);
                int count=number(fields.get(0)),due=number(fields.get(1)),changes=number(fields.get(2));
                need(number(groups.get(0))+number(groups.get(1))+number(groups.get(2))==count&&
                        count==number(log.get(3))&&changes<=count&&due<=count);
                finite(fields.get(3));
                out.append("\n  主导次数　原路径 ").append(number(groups.get(0))).append("，去向 ").append(number(groups.get(1)))
                    .append("，来源 ").append(number(groups.get(2))).append("，收到反馈 ").append(due).append(" 期");
                var marks=list(actual.get("changedPicks"),4);
                int common=number(marks.get(0)),changed=number(marks.get(1)),plus=number(marks.get(2)),minus=number(marks.get(3));
                var pair=row(list(arms.get("SCALAR"),2).get(1));
                need(common==number(pair.get("commonActions"))&&common<=a&&plus+minus<=changed&&changed<=common
                        &&(common==0?pair.get("hitDifference")==null:
                        Math.abs(finite(pair.get("hitDifference"))-(plus-minus)/(double)common)<1.e-9));
                out.append("\n  与原算法同时出号 ").append(common).append(" 期，其中改号 ").append(changed)
                    .append(" 期，改中 ").append(plus).append(" 期，改错 ").append(minus).append(" 期");
                out.append(String.format(Locale.ROOT,
                        "\n  对照净差　换号 %+.1f，改变出号时机 %+.1f，前后半段 %+.1f / %+.1f",
                        (comparison.a.rank()+comparison.b.rank())/10.,(comparison.a.timing()+comparison.b.timing())/10.,
                        comparison.a.netGain()/10.,comparison.b.netGain()/10.));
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
                    case "WEAKER_THAN_CONTROL":out.append("同段未显示对照优势");break;
                    case "INSUFFICIENT_PROPER_SCORE_OR_COVERAGE":out.append("概率评分或覆盖不足");break;
                    default:throw new IllegalArgumentException("R24_PATH_STATE");
                }
            }
        }
    }
    private PathReceiptR24(){}
}
