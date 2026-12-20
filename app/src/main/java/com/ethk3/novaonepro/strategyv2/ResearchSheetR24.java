package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.AppConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.hash;

/** Read only. Describe the exact fitted protocol, sealed before storage.
 * An exposed comparison, including a successful one, grants no standing
 * on a live account. Never recompute or display a favourable subset. */
final class ResearchSheetR24 {
    static final String KEY="mechanismReceiptR24";
    private ResearchSheetR24(){}
    private static boolean any(Map<String,Object> m){
        if(m.containsKey(TrajectoryStudyR24.KEY)||m.containsKey(RuleStudyR24.KEY)||
                m.containsKey(TrajectoryStudyR24.PAIR)||m.containsKey(RuleStudyR24.PAIR)||
                m.containsKey(TrajectoryStudyR24.NEXT)||m.containsKey(BondStudyR24.NEXT))return true;
        for(String f:BondStudyR24.FIELDS)if(m.containsKey(BondStudyR24.KEY+f)||m.containsKey(BondStudyR24.PAIR+f))return true;
        return false;
    }
    private static String pin(Map<String,Object> record){
        var selected=new LinkedHashMap<String,Object>();
        for(String k:record.keySet())if(!KEY.equals(k)&&DiscoveryPagesR24.keep(k))selected.put(k,record.get(k));
        return hash(Arrays.asList("R24_DISCOVERY_ORIGINAL_1",false,selected));
    }
    static void seal(Map<String,Object> m){
        if(any(m))m.put(KEY,pin(m));
    }
    private static final int BOUND=10000;
    private static void frame(Map<String,Object> plan,int gen,String source,String scope){
        check(Boolean.FALSE.equals(plan.get("formal"))&&gen==count(plan,"generation",Integer.MAX_VALUE));
        if(source!=null)check(source.equals(plan.get("dataset")));
        if(scope!=null)check(scope.equals(plan.get("scope")));
    }
    private static void verify(Map<String,Object> row,String key){
        var body=new LinkedHashMap<>(row);
        check(hashWithout(body,key).equals(row.get(key)));
    }
    private static String hashWithout(Map<String,Object> body,String key){
        body.remove(key);return hash(body);
    }
    private static String name(String kind){
        switch(kind){
            case DrawAlgebraR24.EVEN:return "对称配对";
            case DrawAlgebraR24.ODD:return "有向交换";
            case OrbitSpectrumR24.KERNEL:return "整列复现";
            case OrbitSpectrumR24.TRANSPORT:return "共同坐标转移";
            default:throw new IllegalStateException();
        }
    }
    private static String reason(Object state){
        check(state instanceof String);
        switch((String)state){
            case "NO_PAIRED_HISTORY":case "NO_ASSIGNMENT_HISTORY":case "NO_VISIBLE_PREFIX":
            case "INSUFFICIENT_MOVEMENT_HISTORY":return "开奖前可见的历史不足";
            case "NO_SUPPORTED_DISTANCES":case "NO_COMMON_ASSIGNMENTS":case "NO_COMMON_WINDOWS":
                return "缺少共同可比时段";
            case "NO_ALIGNED_INTERACTION":return "前后段的关系不一致";
            case "CONTRACT":return "未通过公式检查";
            case "BUDGET_WAIT":return "等待计算预算";
            case "NO_SUPPORTED_CONDITION":return "未找到证据足够的分支";
            case "UNCHANGED_RULE":return "选择条件与原式相同";
            default:return "本轮未形成候选";
        }
    }
    private static void verdict(StringBuilder out,Map<String,Object> plan,Object raw,int controls){
        if(!"PROPOSED".equals(plan.get("state"))){
            check(raw==null);out.append(" · ").append(reason(plan.get("state")));return;
        }
        var m=row(raw);
        check(hash(plan).equals(m.get("plan"))&&Boolean.FALSE.equals(m.get("formal"))
                &&plan.get("scope").equals(m.get("scope")));
        if("NOT_EXECUTED".equals(m.get("state"))){
            check(Boolean.FALSE.equals(m.get("passed")));out.append(" · 未执行筛选");return;
        }
        var score=row(m.get("full"));
        var f=new Score(score,count(score,"opportunities",BOUND));
        boolean conditional=controls<0;
        var tests=(List<?>)m.get(conditional?"arms":"controls");
        check(conditional?tests.size()>=1&&tests.size()<=5:tests.size()==controls);
        boolean pass=Boolean.TRUE.equals(m.get("passed"));
        check(m.get("passed") instanceof Boolean&&(pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN").equals(m.get("state")));
        check(!pass||Boolean.TRUE.equals(plan.get("trainGain"))&&f.acts>0&&100L*f.hits>=35L*f.acts);
        out.append("\n筛选 ").append(f.n).append(" 期 · ").append(tests.size()).append(" 项对照");
        if(f.acts==0)out.append(" · 无出号");
        else{
            double net=AppConfig.WIN_PNL_K3*f.hits+AppConfig.MISS_PNL_K3*(f.acts-f.hits);
            out.append(String.format(Locale.ROOT," · 命中 %d/%d（%.2f%%） · 回算 %+.2f 分",
                    f.hits,f.acts,100.*f.hits/f.acts,net));
            out.append(" · 最长连失 ").append(count(score,"longestObservedActionLosses",f.acts));
        }
        out.append(pass?" · 通过本项历史比较":!Boolean.TRUE.equals(plan.get("trainGain"))?
                " · 训练留段未通过":" · 对照或稳定性未通过");
    }

    private static void matrix(StringBuilder out,Map<String,Object> r,int gen,String source){
        var memo=r.get(BondStudyR24.NEXT);
        if(memo==null){
            for(String f:BondStudyR24.FIELDS)check(!r.containsKey(BondStudyR24.KEY+f)&&!r.containsKey(BondStudyR24.PAIR+f));
            return;
        }
        var memory=row(memo);frame(memory,gen,source,null);verify(memory,"seal");
        var active=list(memory.get("recent"),10*BondStudyR24.FIELDS.size());
        int offset=0;
        for(String f:BondStudyR24.FIELDS){
            Object raw=r.get(BondStudyR24.KEY+f),result=r.get(BondStudyR24.PAIR+f);
            check(hash(Arrays.asList(raw,result)).equals(memory.get(f)));
            int index=offset;offset+=10;
            if(raw==null){check(result==null);continue;}
            var plan=row(raw);
            frame(plan,gen,null,"EXPOSED_MATRIX_DISCOVERY");
            check(f.equals(plan.get("channel"))&&memory.get("clock").equals(plan.get("clock")));
            int position=count(plan,"target",10);check(position>=1);
            boolean orbit=OrbitSpectrumR24.kind(f);
            out.append("\n第 ").append(position).append(" 位 · ").append(name(f));
            if("PROPOSED".equals(plan.get("state"))){
                int key=count(plan,"path",Integer.MAX_VALUE);
                check(BondStudyR24.validCode(f,key));
                var spec=orbit?OrbitFitR24.policy(f,gen,position,key):
                        BondInductionR24.policy(f,position,gen,key>>>16,key&65535);
                check(spec.policyHash().equals(plan.get("child")));
                long status=ResearchSignalR24.number(active.get(index+position-1));
                check(status==key||status==-key);
                if(status>0)check(Boolean.TRUE.equals(row(result).get("passed")));
                out.append(" · ").append(status>0?"本代保留":"未保留");
                out.append("\n").append(PolicyAstR27.describe(orbit?spec.ast:spec.ast.kids[0]));
                var forward=row(plan.get("forward"));check(Boolean.FALSE.equals(forward.get("formal")));
                int offered=count(forward,"offered",BOUND),updates=count(forward,"updateRows",offered);
                int issued=count(forward,"issued",offered);
                int settled=count(forward,"settled",Math.min(issued,updates));
                int delayed=count(forward,"delayed",updates);
                out.append("\n训练可用 ").append(offered).append(" 期 · 已更新 ").append(updates)
                        .append(" 期（含迟到 ").append(delayed).append("） · 已核对预测 ").append(settled).append(" 期");
                int wins=0;
                for(Object q:list(plan.get("held"),3)){
                    var ok=row(q).get("passed");check(ok instanceof Boolean);if(Boolean.TRUE.equals(ok))wins++;
                }
                check((wins==3)==Boolean.TRUE.equals(plan.get("trainGain")));
                out.append(" · 留段通过 ").append(wins).append("/3");
            }
            verdict(out,plan,result,orbit?8:9);
        }
    }
    private static void trajectory(StringBuilder out,Map<String,Object> r,int gen,String source){
        if(!r.containsKey(TrajectoryStudyR24.KEY)){
            check(r.get(TrajectoryStudyR24.NEXT)==null&&r.get(TrajectoryStudyR24.PAIR)==null);return;
        }
        var plan=row(r.get(TrajectoryStudyR24.KEY));var m=row(r.get(TrajectoryStudyR24.NEXT));
        frame(plan,gen,source,"EXPOSED_TRAJECTORY_DEVELOPMENT");frame(m,gen,source,null);verify(m,"digest");
        Object pair=r.get(TrajectoryStudyR24.PAIR);
        check(hash(plan).equals(m.get("plan"))&&hash(pair).equals(m.get("verdict")));
        int position=count(plan,"target",10);check(position>0);
        out.append("\n第 ").append(position).append(" 位 · 轨迹学习");
        if("PROPOSED".equals(plan.get("state"))){
            int key=count(plan,"path",(1<<24)-1),word=key&65535,head=key>>>16;
            int slot=head%80/8+1;
            check(head<160&&head%8==(word&7)&&PermutationWordR24.valid(PermutationWordR24.PATH,slot,word));
            var node=PolicyAstR27.op(head<80?TrajectoryTreeR24.OFFSET:TrajectoryTreeR24.ENCOUNTER,
                    PolicyAstR27.leaf(PermutationWordR24.PATH,slot,word));
            check(TrajectoryInductionR24.policy(node,position,gen).policyHash().equals(plan.get("child")));
            var growth=row(plan.get("growth"));check(Boolean.FALSE.equals(growth.get("formal")));
            out.append("\n").append(PolicyAstR27.describe(node));
            out.append("\n实际学习 ").append(count(growth,"receipts",BOUND)).append(" 期 · 提出组合 ")
                    .append(count(growth,"newCompositions",Integer.MAX_VALUE)).append(" 个 · 启用 ")
                    .append(count(growth,"activated",Integer.MAX_VALUE)).append(" 次 · 撤销 ")
                    .append(count(growth,"rolledBack",Integer.MAX_VALUE)).append(" 次");
        }
        verdict(out,plan,pair,5);
    }
    private static void condition(StringBuilder out,Map<String,Object> r,int gen,String source){
        Object raw=r.get(RuleStudyR24.KEY),v=r.get(RuleStudyR24.PAIR);
        if(raw==null){check(v==null);return;}
        var plan=row(raw);frame(plan,gen,source,"EXPOSED_RULE_COMPARISON");
        out.append("\n出号条件");
        if(plan.containsKey("available"))out.append(" · 训练可用 ").append(count(plan,"available",BOUND)).append(" 期");
        if(plan.containsKey("code")){
            var p=RuleProgramR24.parse(plan.get("code"));
            check(p.depth()==count(plan,"depth",RuleProgramR24.MAX_DEPTH));
            out.append("\n").append(p.describe());
        }
        verdict(out,plan,v,-1);
    }
    static String read(Map<String,Object> r,int gen,String source){
        if(!any(r)){check(!r.containsKey(KEY));return "";}
        check(pin(r).equals(r.get(KEY)));
        StringBuilder text=new StringBuilder("历史机制检验 · 回算与正式盈亏分开");
        matrix(text,r,gen,source);
        trajectory(text,r,gen,source);
        condition(text,r,gen,source);
        return text.toString();
    }
}
