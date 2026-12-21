package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixLineageR24.PLAN;
import static com.ethk3.novaonepro.strategyv2.MatrixLineageR24.REVIEW;
import static com.ethk3.novaonepro.strategyv2.MatrixLineageR24.research;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.Cut;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;

/** Readback for the existing paged research UI. A transfer score is not
 * a hit, a calibrated forecast is not an action, an exposure is not a
 * future qualification and no amount here is a formal settlement. */
final class MatrixReceiptR24 {
    static boolean keep(String key){return PLAN.equals(key)||REVIEW.equals(key);}
    static boolean any(Map<String,Object> record){return record.containsKey(PLAN)||record.containsKey(REVIEW);}
    static int n(List<?> values,int i){
        Object v=values.get(i);check(v instanceof Integer||v instanceof Long);
        long x=((Number)v).longValue();check(x>=0&&x<=1000000);return (int)x;
    }
    private static void windows(StringBuilder text,Map<String,Object> w,int issued,int closed,int late){
        var p=list(w.get("paired"),7);var g=list(w.get("gain"),3);
        int seen=n(p,0),paid=n(p,1),swaps=n(p,2),won=n(p,3),lost=n(p,4);
        check(seen<=issued&&paid<=seen&&paid<=closed-late&&swaps<=paid&&won+lost<=swaps
                &&n(p,5)+won==n(p,6)+lost&&n(p,6)<=paid&&n(p,5)<=paid);
        int last=MotionLineageR24.number(w.get("latest"));
        int rows=count(w,"continuous",10000);check(rows<=last||last==-1&&rows==0);
        text.append("\n窗口校正 · 同期可比较 ").append(paid).append(" 次，换号 ").append(swaps)
                .append(" 次，新增命中 ").append(won).append(" 次，损失 ").append(lost).append(" 次");
        text.append(String.format(Locale.ROOT,"\n对数得分变化 %+.4f，概率平方误差减少 %+.4f",finite(g.get(0)),finite(g.get(1))));
        if(last<0)text.append("\n没有完整单步预测");
        else text.append("\n最近一次单步预测前连续可见 ").append(rows).append(" 期");
        double mass=finite(g.get(2));check(mass>=0.&&mass<=1.);
        var marks=list(w.get("windows"),MatrixScalesR24.MARKS.length);
        for(int j=0;j<marks.size();j++){
            var q=list(marks.get(j),6);int width=n(q,0),used=n(q,1),trained=n(q,2);
            double weight=finite(q.get(4));mass+=weight;
            check(width==MatrixScalesR24.MARKS[j]&&trained<=used&&trained<=paid&&used<=seen&&n(q,3)<=10000
                    &&weight>=0.&&weight<=1.&&(weight==0.||width<=rows&&used>0));
            double gain=finite(q.get(5));
            if(used==0&&n(q,3)==0&&width>1000)continue;
            text.append("\n").append(MatrixScalesR24.title(width)).append(" ").append(width).append(" 期");
            text.append(" · 历史补训 ").append(n(q,3)).append(" 次，参与 ").append(used)
                    .append(" 次，按时结算 ").append(trained).append(" 次");
            if(weight>0.)text.append(String.format(Locale.ROOT,"，最近权重 %.2f%%",100.*weight));
            if(trained>0)text.append(String.format(Locale.ROOT,"，对数得分差 %+.4f",gain));
        }
        check(close(mass,last==-1?0.:1.));
    }
    static void process(StringBuilder text,Map<String,Object> m,int end){
        var c=list(m.get("calendar"),5);var r=list(m.get("receipts"),6);
        var h=list(m.get("history"),4);var after=list(m.get("afterCut"),2);
        int tickets=n(c,2),issued=n(c,4),closed=n(r,0),late=n(r,5),trained=n(r,4);
        check(n(c,0)==end&&n(c,1)+tickets==end&&tickets==n(c,3)+issued
                &&tickets==closed+n(r,1)+n(r,2)+n(r,3)&&closed==trained&&late<=closed
                &&n(h,0)<=n(c,1)&&n(after,0)<=n(h,0)&&n(after,1)<=trained
                &&n(h,1)<=trained+n(h,0)&&n(h,2)<=trained+n(h,0));
        var horizon=list(m.get("horizons"),2);
        var before=list(horizon.get(0),4);var paid=list(horizon.get(1),4);
        int total=0,due=0;
        for(int j=0;j<4;j++){check(n(before,j)>=n(paid,j));total+=n(before,j);due+=n(paid,j);}
        check(total==tickets&&due==closed);
        var changes=list(m.get("changes"),7);var routing=list(m.get("routing"),5);
        var pred=list(m.get("predictions"),4);var probs=list(m.get("calibration"),4);
        check(n(changes,0)<=closed-late&&n(changes,1)+n(changes,2)==n(changes,3)
            &&n(changes,3)<=n(changes,0)&&n(changes,4)<=n(changes,3)&&n(changes,5)<=2*trained
            &&n(changes,6)<=n(changes,0)&&n(routing,1)<=n(routing,0)&&n(routing,2)<=n(routing,0)
            &&n(routing,3)<=n(routing,2)&&finite(routing.get(4))>=0.);
        check(n(pred,0)<=issued&&n(pred,0)<=closed&&n(pred,1)+n(pred,2)==n(pred,0)&&n(pred,3)<=n(pred,2));
        for(int j=0;j<4;j++)check(finite(probs.get(j))>=0&&finite(probs.get(j))<=n(pred,0)+1.e-8);
        text.append("\n训练和筛选合计 · 逐期更新 ").append(trained).append(" 次，历史补训 ").append(n(h,0))
                .append(" 次，跨分段后才可用于训练 ").append(n(after,0)+n(after,1)).append(" 次");
        text.append("\n位置结构变化 ").append(n(changes,1)).append(" 次，原预测失效信号 ").append(n(changes,2))
                .append(" 次，切换 ").append(n(routing,2)).append(" 次，恢复长期模型 ").append(n(routing,3)).append(" 次");
        windows(text,row(m.get("windows")),issued,closed,late);
    }
    private static boolean validate(Map<String,Object> bank,PolicySpecR27 s){
        var chosen=row(bank.get("selected"));var cuts=list(bank.get("cuts"),4);
        same(bank.get("basisDigest"),digest(bank.get("basis")));
        same(chosen.get("program"),s.ast.toString());same(chosen.get("position"),s.position);
        same(chosen.get("broader"),MatrixProgramR24.topology(s.ast,true));
        same(chosen.get("specific"),MatrixProgramR24.topology(s.ast,false));
        same(bank.get("parents"),s.meta.parents);
        int attempts=count(bank,"attempts",count(bank,"limit",1000));
        int valid=count(bank,"transfers",attempts),failed=count(bank,"rejected",attempts);
        check(valid>0&&valid+failed+count(bank,"repeated",attempts)+count(bank,"malformed",attempts)==attempts);
        var candidates=list(bank.get("candidates"),valid+failed);
        double best=0.;Object first=null;
        for(Object o:candidates){
            var m=row(o);if(m.get("score")==null)continue;
            double score=finite(m.get("score"));
            if(score>best){best=score;first=m.get("program");}
        }
        check(best>0.&&close(best,finite(chosen.get("score"))));same(first,chosen.get("program"));
        var folds=list(chosen.get("folds"),3);
        double merit=Double.POSITIVE_INFINITY;
        boolean confirmed=false;
        for(int j=0;j<3;j++){
            var band=list(folds.get(j),3);
            int support=n(band,0),onTime=n(band,1);
            check(support<=n(cuts,j+1)-n(cuts,j)&&onTime<=support);
            if(j<2){
                check(support>=(j==0?48:24));
                merit=Math.min(merit,finite(band.get(2))/support);
            }else{
                check(support==onTime);confirmed=support>=24&&finite(band.get(2))>0.;
            }
        }
        check(close(merit,best));same(bank.get("confirmed"),confirmed);return confirmed;
    }
    static void append(StringBuilder text,Map<String,Object> record,int generation,String dataset){
        if(!any(record))return;
        var plans=MatrixLineageR24.plans(record);var reviews=row(record.get(REVIEW));
        check(!plans.isEmpty());int seen=0;
        for(int i=0;i<plans.size();i++){
            var p=row(plans.get(i));check(research(p)&&"TRAIN".equals(p.get("scope")));
            same(p.get("generation"),generation);same(p.get("dataset"),dataset);same(p.get("index"),i);
            text.append("\n\n多窗口矩阵 · 第 ").append(i+1).append(" 项");
            String phase=(String)p.get("state");
            if(!"PROPOSED".equals(phase)){
                check(!reviews.containsKey(Integer.toString(i)));
                check("NO_TRANSFER".equals(phase)||"CONTRACT".equals(phase)||"BUDGET_WAIT".equals(phase));
                text.append("BUDGET_WAIT".equals(phase)?" · 等待本轮计算资源":" · 未产生可用组合");
                continue;
            }
            seen++;
            var s=PolicySpecR27.parse((String)p.get("formula"));
            var m=row(reviews.get(Integer.toString(i)));
            check(MatrixProgramR24.valid(s.ast)&&MatrixStudyR24.index(s)==i&&s.meta.generation==generation
                    &&s.fullJson().equals(p.get("formula"))&&s.ast.op.equals(p.get("law"))
                    &&s.policyHash().equals(p.get("child"))&&research(m)&&digest(p).equals(m.get("plan")));
            for(String k:new String[]{"generation","dataset","split","build"})same(m.get(k),p.get(k));
            var bank=row(p.get("bank"));boolean confirmed=validate(bank,s);
            text.append(" · 公式 ").append(s.policyHash().substring(0,12)).append("\n第 ").append(s.position)
                    .append(" 位 · ").append(MatrixProgramR24.explain(s.ast));
            text.append("\n前两段新增解释量为正 ").append(bank.get("transfers")).append('/').append(bank.get("attempts"))
                    .append(confirmed?" · 第三段方向一致":" · 第三段未支持");
            if("NOT_EXECUTED".equals(m.get("state"))){
                check(Boolean.FALSE.equals(m.get("executed"))&&Boolean.FALSE.equals(m.get("passed"))
                        &&!"BORN".equals(m.get("admission")));text.append("\n未执行 · ").append(m.get("admission"));continue;
            }
            boolean active=Boolean.TRUE.equals(m.get("executed"));
            check(m.get("executed") instanceof Boolean&&active=="BORN".equals(m.get("admission"))
                    &&"EXPOSED_SELECT".equals(m.get("scope")));
            var result=row(m.get("result"));var score=new Score(result,count(result,"opportunities",10000));
            var tail=row(p.get("tail"));
            text.append(active?"\n历史筛选":"\n仅作对照").append(" · 可评分 ").append(score.valid).append('/').append(score.n)
                    .append(" · 观望 ").append(score.valid-score.acts).append(" 期");
            if(score.acts>0)text.append(String.format(Locale.ROOT,
                    "\n命中 %d/%d（%.2f%%） · 最长连失 %d 次 · 历史估算净额 %+.1f",
                    score.hits,score.acts,100.*score.hits/score.acts,result.get("longestObservedActionLosses"),
                    (99L*score.hits-30L*score.acts)/10.));
            else text.append("\n无出手样本");
            process(text,row(m.get("process")),count(tail,"to",10000)+score.n);
            var expr=new MatrixExpressionR24(s.ast.kids[0]);
            var keys=new LinkedHashMap<String,Boolean>();
            for(int j=0;j<expr.root;j++)keys.put("REMOVE_"+j,true);
            for(Cut mode:Cut.values())if(mode!=Cut.FULL)keys.put(mode.name(),false);
            if(s.program!=null)keys.put("REFERENCE_CLOCK",false);
            var parents=list(m.get("parents"),s.meta.parents.size());
            for(int j=0;j<parents.size();j++){
                same(list(parents.get(j),4).get(0),s.meta.parents.get(j));
                keys.put("SOURCE_"+j,true);
            }
            boolean ok=CircuitReceiptR24.controls(text,m,score,keys,false);
            var arms=list(m.get("controls"),keys.size());
            boolean joint=true;
            for(int j:new int[]{expr.left[expr.root],expr.right[expr.root]})
                joint&=Boolean.TRUE.equals(row(row(arms.get(j)).get("paid")).get("contributes"));
            same(joint,m.get("transfer"));
            long rules=((Number)row(p.get("predicate")).get("comparisons")).longValue();
            int tries=count(bank,"limit",1000);
            long fee=Math.multiplyExact((tries*10+rules)*(expr.root+Cut.values().length+6L),generation+1L);
            var calendar=ChronologyControlR24.reopen(m.get("calendar"),score,Math.multiplyExact(fee,plans.size()));
            boolean passed=active&&confirmed&&joint&&ok&&calendar.passed()&&Boolean.TRUE.equals(tail.get("passed"))
                    &&score.acts>0&&score.acts*100L>=score.n*15L&&score.hits*100L>=35L*score.acts
                    &&count(result,"longestObservedActionLosses",score.acts)<=CertificateGateR27.MAX_LOSS_STREAK;
            same(passed,m.get("passed"));
            same(m.get("state"),!active?"STUDY_ONLY":passed?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
            text.append(passed?" · 仅通过开发段比较":" · 尚无可靠增益");
        }
        check(reviews.size()==seen);
    }
    private MatrixReceiptR24(){}
}
