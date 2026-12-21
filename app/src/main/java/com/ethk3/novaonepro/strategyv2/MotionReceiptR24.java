package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/** Reopen the original development ledgers. Never infer a live return
 * from an execution count, an exploratory comparison or a fitted tail. */
final class MotionReceiptR24 {
    static boolean keep(String key){
        if(MotionLineageR24.PLAN.equals(key)||MotionLineageR24.REVIEW.equals(key))return true;
        for(String op:FlowStudyR24.LAWS)if((FlowStudyR24.KEY+op).equals(key)||(FlowStudyR24.PAIR+op).equals(key))return true;
        return false;
    }
    static boolean any(Map<String,Object> r){
        for(String key:r.keySet())if(keep(key))return true;
        return false;
    }
    private static int n(List<?> v,int k){
        Object x=v.get(k);check(x instanceof Integer||x instanceof Long);
        long t=((Number)x).longValue();check(t>=0&&t<=10000);return (int)t;
    }
    private static void status(Map<String,Object> m){
        check(Boolean.FALSE.equals(m.get("formal"))&&Boolean.FALSE.equals(m.get("independent")));
    }
    private static int checkedArms(Score full,Map<String,Object> review,boolean flow){
        List<? extends Enum<?>> expected=flow?FlowStudyR24.ARMS:RemapStudyR24.ARMS;
        int compared=0,k=0;
        for(Object raw:list(review.get("controls"),expected.size())){
            var item=row(raw);
            String name=expected.get(k++).name();
            check(name.equals(item.get("cut")));
            var paired=row(item.get("pair"));
            var diff=new Contrast(full,item.get("result"),paired);
            if(count(paired,"changed",full.n)>0)compared++;
            if(Boolean.TRUE.equals(item.get(flow?"improved":"rankGain")))check(diff.won);
            if(!flow){
                var actions=row(item.get("differences"));
                check(count(actions,"hits",full.acts)==full.hits&&count(actions,"actions",full.valid)==full.acts);
                int together=count(paired,"commonActions",full.acts);
                check(count(actions,"joint",full.acts)==together);
                int a=count(actions,"rescued",together),b=count(actions,"harmed",together);
                int trades=count(actions,"changed",together);
                int valid=count(paired,"valid",full.valid);
                int timed=count(item,"retimed",valid-together);
                int ranked=count(item,"reorders",valid);
                check(a+b<=trades&&trades<=ranked&&count(paired,"changed",valid)==trades+timed);
                boolean time=Boolean.TRUE.equals(item.get("timeGain"));
                check(item.get("timeGain") instanceof Boolean&&item.get("rankGain") instanceof Boolean);
                if(time)check(timed>0&&ranked==0&&valid==full.valid&&valid>=200&&together>=30
                        &&!Boolean.TRUE.equals(item.get("rankGain"))&&valid==count(row(item.get("result")),"valid",full.n));
                same(paired.get("hitDifference"),PolicyContrastR24.ratio(a-b,together));
            }
        }
        check(compared==count(review,"compared",expected.size()));
        return compared;
    }
    private static void totals(StringBuilder text,Map<String,Object> m,Map<String,Object> plan,boolean flow){
        var record=row(m.get("result"));
        int opportunities=count(record,"opportunities",10000);
        var s=new Score(record,opportunities);
        int count=checkedArms(s,m,flow);
        boolean real=Boolean.TRUE.equals(m.get("executed"));
        boolean passed=Boolean.TRUE.equals(m.get("passed"));
        check(m.get("executed") instanceof Boolean&&m.get("passed") instanceof Boolean);
        check(real=="BORN".equals(m.get("admission"))&&
                (real?passed?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN":"STUDY_ONLY").equals(m.get("state")));
        if(passed)check(real&&Boolean.TRUE.equals(row(plan.get("tail")).get("passed"))
                &&s.acts>0&&s.hits*100L>=35L*s.acts
                &&count(record,"longestObservedActionLosses",s.acts)<=CertificateGateR27.MAX_LOSS_STREAK);
        text.append(real?"\n筛选段":"\n仅作对照，未入选").append(" · 共 ").append(opportunities)
                .append(" 期 · 可评分 ").append(s.valid).append(" · 观望 ").append(s.valid-s.acts)
                .append(" · 出手 ").append(s.acts).append(" 次");
        if(s.acts==0)text.append(" · 无命中样本");
        else text.append(String.format(Locale.ROOT,"\n命中 %d/%d（%.2f%%） · 最长连失 %d 次",
                s.hits,s.acts,100.*s.hits/s.acts,count(record,"longestObservedActionLosses",s.acts)));
        text.append(" · 完整 720 期窗口 ").append(s.blocks);
        if(s.worst!=null)text.append(String.format(Locale.ROOT," · 最低 %.2f%%",s.worst*100));
        text.append("\n有行为差异的对照 ").append(count).append(" 组 · ")
                .append(!real?"不参与晋级":passed?"通过开发检验，仍需独立验证":"未证实稳定增益");
        if(!flow)visibility(text,row(m.get("process")),s);
    }
    private static void visibility(StringBuilder out,Map<String,Object> p,Score score){
        var counts=list(p.get("selection"),7);
        int sum=0;
        for(int j=1;j<=6;j++)sum+=n(counts,j);
        check(sum==n(counts,0)&&sum==score.n&&score.valid<=n(counts,6));
        out.append("\n筛选段未评分 ").append(sum-score.valid).append(" 期 · 缺上期 ").append(n(counts,1))
                .append(" · 路径不连续 ").append(n(counts,2)).append(" · 尚不可见 ").append(n(counts,3))
                .append(" · 无法区分前三名 ").append(n(counts,4)+n(counts,5))
                .append(" · 其余未评分 ").append(n(counts,6)-score.valid);
        var days=list(p.get("calendar"),6);
        var paid=list(p.get("payments"),6);
        var holes=list(p.get("unavailable"),3);
        check(n(days,0)==n(days,1)+n(days,2)&&n(days,2)==n(days,3)+n(days,4)+n(days,5)
                &&n(days,1)==n(holes,0)+n(holes,1)+n(holes,2));
        check(n(days,2)==n(paid,0)+n(paid,2)+n(paid,3)+n(paid,4)&&n(paid,1)<=n(paid,0));
        var ranks=list(p.get("seats"),8);
        check(n(ranks,5)+n(ranks,6)<=n(ranks,4)&&n(ranks,4)<=n(paid,0));
        out.append("\n训练和筛选全段 · 已反馈 ").append(n(paid,0)).append(" 次 · 延后 ").append(n(paid,1))
                .append(" · 换号 ").append(n(ranks,4)).append(" 次（新增命中 ")
                .append(n(ranks,5)).append("，丢失 ").append(n(ranks,6)).append("）");
    }
    private static void motion(StringBuilder out,Map<String,Object> r,int gen,String source,String op){
        boolean flow=FlowPolicyR24.kind(op);
        Object a=r.get(flow?FlowStudyR24.KEY+op:MotionLineageR24.PLAN);
        Object b=r.get(flow?FlowStudyR24.PAIR+op:MotionLineageR24.REVIEW);
        if(a==null){check(b==null);return;}
        var plan=row(a);status(plan);
        check((flow?FlowPolicyR24.ABI:MotionWordR24.ABI).equals(plan.get("version")));
        check((flow?"EXPOSED_RETIREMENT":"TRAIN_INDUCTION").equals(plan.get("scope")));
        check(op.equals(plan.get("law"))&&gen==count(plan,"generation",Integer.MAX_VALUE));
        check(source.equals(plan.get("dataset")));
        out.append("\n\n").append(flow?FlowPolicyR24.TREE.equals(op)?"退役重建 · 位置转移分支":"退役重建 · 位置残差投影"
                :MotionWordR24.INNER.equals(op)?"自动生成 · 路径内配准":"自动生成 · 双端配准");
        if(!"PROPOSED".equals(plan.get("state"))){
            check(b==null);
            out.append(" · ").append("BUDGET_WAIT".equals(plan.get("state"))?"等待计算预算":"本轮未形成候选");
            return;
        }
        var m=row(b);status(m);
        check(MotionLineageR24.digest(plan).equals(m.get("plan")));
        check(plan.get("child") instanceof String&&((String)plan.get("child")).matches("[0-9a-f]{64}"));
        out.append(" · 公式 ").append(((String)plan.get("child")).substring(0,12));
        if(!flow){
            var s=PolicySpecR27.parse((String)plan.get("formula"));
            var search=row(plan.get("search"));
            check(RemapStudyR24.tracks(s)&&s.meta.operator.equals(RemapStudyR24.OP+op)&&s.ast.op.equals(op)
                    &&s.fullJson().equals(plan.get("formula"))&&s.policyHash().equals(plan.get("child"))
                    &&s.meta.generation==gen&&s.meta.parents.isEmpty()&&s.position==count(search,"target",10)
                    &&MotionWordR24.valid(s.ast)&&op.equals(MotionLineageR24.law(gen))
                    &&MotionLineageR24.research(m)&&source.equals(m.get("dataset"))
                    &&gen==count(m,"generation",Integer.MAX_VALUE)&&plan.get("build").equals(m.get("build"))
                    &&plan.get("split").equals(m.get("split"))&&plan.get("version").equals(m.get("version")));
            check(new MotionInductionR24.Program(op,s.ast.ints[0],s.ast.ints[1]).wire().equals(search.get("form")));
            int tested=count(search,"examined",2*MotionWordR24.MASK);
            int learned=count(search,"identified",tested);
            check(learned>0);
            out.append("\n第 ").append(s.position).append(" 位置 · ").append(MotionWordR24.describe(s.ast))
                    .append("\n训练前段识别 ").append(learned).append('/').append(tested)
                    .append(" 条路径");
            var tail=row(plan.get("tail"));
            int tailSize=count(tail,"to",10000)-count(tail,"from",10000);
            check(count(search,"to",10000)==count(tail,"from",10000)&&count(tail,"span",10000)==tailSize);
            int used=count(tail,"actions",count(tail,"known",tailSize));
            int hits=count(tail,"hits",used);
            out.append("\n训练尾段 ").append(tailSize).append(" 期 · ");
            if(used>0)out.append("命中 ").append(hits).append('/').append(used);
            else out.append("无出手样本");
            out.append(Boolean.TRUE.equals(tail.get("passed"))?" · 通过尾段对照":" · 未通过尾段对照");
        }
        if("NOT_EXECUTED".equals(m.get("state"))){
            check(Boolean.FALSE.equals(m.get("passed"))&&Boolean.FALSE.equals(m.get("executed"))
                    &&!m.containsKey("result")&&!m.containsKey("controls"));
            out.append("\n本轮没有执行记录");return;
        }
        totals(out,m,plan,flow);
        if(flow){
            var p=row(m.get("process"));int issued=count(p,"issued",10000);
            int learned=count(p,"settled",issued);
            check(issued==learned+count(p,"pending",issued)+count(p,"abandoned",issued)+count(p,"expired",issued));
            var swaps=list(p.get("exchanges"),2);
            check(n(swaps,0)+n(swaps,1)<=learned);
            out.append("\n训练和筛选全段 · 已反馈 ").append(learned).append(" 次 · 换号新增命中 ")
                    .append(n(swaps,0)).append(" · 丢失 ").append(n(swaps,1));
        }
    }
    static void append(StringBuilder out,Map<String,Object> r,int gen,String source){
        motion(out,r,gen,source,MotionLineageR24.law(gen));
        for(String op:FlowStudyR24.LAWS)motion(out,r,gen,source,op);
    }
    private MotionReceiptR24(){}
}
