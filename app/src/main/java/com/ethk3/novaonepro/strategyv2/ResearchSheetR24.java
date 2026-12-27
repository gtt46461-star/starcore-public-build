package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.AppConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.hash;

/** Read only. Describe the exact fitted protocol, sealed before storage.
 * An exposed comparison, including a successful one, grants no standing
 * on a live account. Never recompute or display a favourable subset. */
final class ResearchSheetR24 {
    static final String KEY="mechanismReceiptR24",DOMAIN="R24_DISCOVERY_ORIGINAL_1";
    private ResearchSheetR24(){}
    private static boolean any(Map<String,Object> m){
        if(m.containsKey(BoardParentsR24.KEY)||m.containsKey(BoardNominationR24.KEY)||m.containsKey(BoardTimingR24.KEY)||m.containsKey(BoardProcessNoteR24.KEY))return true;
        if(m.containsKey(PathStudyR24.PLAN)||m.containsKey(PathStudyR24.RESULT)||m.containsKey(RankDestinationNoteR24.KEY)||m.containsKey(DiscoveryTurnR24.KEY)||m.containsKey(StableSelectionR24.KEY)||m.containsKey(ActionDriftLedgerR24.KEY))return true;
        if(MatrixReceiptR24.any(m)||TripleReceiptR24.any(m)||LagReceiptR24.any(m)||OrderReceiptR24.any(m)||CircuitReceiptR24.any(m)||MotionReceiptR24.any(m)||SurfaceReceiptR24.any(m))return true;
        if(m.containsKey(ActionStudyR24.NEXT)||m.containsKey(ProposalDiversityR24.KEY))return true;
        for(String role:ActionStudyR24.ROLES)if(m.containsKey(ActionStudyR24.KEY+role)||m.containsKey(ActionStudyR24.PAIR+role))return true;
        if(m.containsKey(TrajectoryStudyR24.KEY)||m.containsKey(RuleStudyR24.KEY)||
                m.containsKey(TrajectoryStudyR24.PAIR)||m.containsKey(RuleStudyR24.PAIR)||
                m.containsKey(TrajectoryStudyR24.NEXT)||m.containsKey(BondStudyR24.NEXT))return true;
        for(String f:BondStudyR24.FIELDS)if(m.containsKey(BondStudyR24.KEY+f)||m.containsKey(BondStudyR24.PAIR+f))return true;
        return false;
    }
    private static String pin(Map<String,Object> record){
        var selected=new LinkedHashMap<String,Object>();
        for(String k:record.keySet())if(!KEY.equals(k)&&DiscoveryPagesR24.keep(k))selected.put(k,record.get(k));
        return hash(Arrays.asList(DOMAIN,false,selected));
    }
    static void requireSeal(Map<String,Object> record){
        check(pin(record).equals(record.get(KEY)));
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
    static void verdict(StringBuilder out,Map<String,Object> plan,Object raw,int controls){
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
        int max=plan.containsKey(MaskRepairR24.KEY)?6:5;
        check(conditional?tests.size()>=1&&tests.size()<=max:tests.size()==controls);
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

    static void pairedReadout(StringBuilder out,Map<String,Object> v,int issued,int scored){
        check(PairedTransportR24.ABI.equals(v.get("abi"))&&count(v,"matched",issued)==scored);
        int base=count(v,"baseOnly",issued);
        int aligned=count(v,"actionable",issued-base);
        check(aligned+base==issued&&scored<=aligned);
        int active=count(v,"learned",aligned),proposals=count(v,"proposed",aligned);
        int changed=count(v,"reordered",proposals);
        int up=count(v,"exchangeGains",Math.min(scored,changed));
        int down=count(v,"exchangeLosses",Math.min(scored,changed)-up);
        int moves=count(v,"switched",Math.max(0,issued-1));
        int kinds=count(v,"structures",Math.min(active*PairedTransportR24.H,(1<<ContrastBasisR24.N)-1));
        check((active>0)==(kinds>0));
        int full=count(v,"fullOnlyHit",scored),linear=count(v,"linearOnlyHit",scored-full);
        var windows=list(v.get("windows"),PairedTransportR24.H);
        var terms=list(v.get("lead"),ContrastBasisR24.N);
        out.append("\n训练内比较 · 已揭晓 ").append(scored).append(" 期 · 仅完整模型命中 ").append(full)
                .append(" · 仅线性命中 ").append(linear);
        out.append("\n暂沿用原式 ").append(base).append(" 期 · 可比较 ").append(aligned)
                .append(" 期 · 提议换位 ").append(proposals).append(" 次");
        out.append("\n实际换位 ").append(changed).append(" 次 · 换位多中 ").append(up)
                .append(" 次 · 少中 ").append(down).append(" 次");
        out.append("\n拟合修正 ").append(active).append(" 次")
                .append(" 次 · 用过 ").append(kinds).append(" 种特征组合");
        int seen=0;
        out.append("\n窗口切换 ").append(moves).append(" 次");
        for(int i=0;i<PairedTransportR24.H;i++){
            long k=ResearchSignalR24.number(windows.get(i));
            check(k>=0&&k<=issued-seen);seen+=k;
            if(k>0)out.append(" · ").append(PairedTransportR24.span(i)).append(" 期主导 ").append(k).append(" 次");
        }
        check(seen==aligned);seen=0;
        for(int i=0;i<ContrastBasisR24.N;i++){
            long k=ResearchSignalR24.number(terms.get(i));
            check(k>=0&&k<=active-seen);seen+=k;
            if(k>0)out.append("\n主窗口首选 ").append(ContrastBasisR24.term(i)).append(" ").append(k).append(" 次");
        }
        double loss=finite(v.get("logLoss")),ref=finite(v.get("poolLoss"));
        double a=finite(v.get("fullLoss")),b=finite(v.get("linearLoss"));
        for(double value:new double[]{loss,ref,a,b})check(value>=0&&value<=scored*StrictMath.log(1.e12)+1.e-7);
        if(scored>0)out.append(String.format(Locale.ROOT,
                "\n平均对数损失（越低越好）\n修正 %.4f · 等权 %.4f · 完整 %.4f · 线性 %.4f",
                loss/scored,ref/scored,a/scored,b/scored));
    }
    private static void cycles(StringBuilder text,Map<String,Object> r,int opened,int n,int settled,int target){
        check(CycleLawR24.ABI.equals(r.get("abi"))&&Boolean.FALSE.equals(r.get("formal")));
        check(opened==count(r,"opened",BOUND));
        int patterns=count(r,"created",opened),width=count(r,"maxClasses",CycleLawR24.CLASSES);
        check(opened==0?patterns==0&&width==0:patterns>0&&width>0);
        int matched=count(r,"matched",opened-patterns);
        int ordered=count(r,"ordered",n);
        check(ordered+count(r,"outOfOrder",n)==n);
        int paired=count(r,"scored",n);check(paired==settled);
        int comparisons=count(r,"comparisons",matched*CycleLawR24.BLOCKS);
        int favored=count(r,"recentFavored",Math.min(comparisons,matched));
        long last=ResearchSignalR24.number(r.get("latest"));
        check(favored==0?last==-1:last>=0&&last<BOUND);
        double weight=finite(r.get("restartMass")),diff=finite(r.get("variation"));
        double past=finite(r.get("orderedHistory")),used=finite(r.get("effectiveRows"));
        check(weight>=0&&weight<=matched&&diff>=0&&diff<=weight+1e-6);
        check(past>=0&&past<=(double)matched*ordered&&used>=0&&used<=past+1e-6);
        check(comparisons>0?past>0:past==0&&weight==0&&diff==0);
        double local=finite(r.get("issuedNLL")),whole=finite(r.get("pooledNLL"));
        check(paired==0?local==0&&whole==0:local>0&&whole>0);
        text.append("\n环结构复用 ").append(matched).append("/").append(opened)
                .append(" 期 · 最多 ").append(width).append(" 类有向关系");
        text.append("\n按结构比较 ").append(comparisons).append(" 个时段边界 · 近期权重过半 ")
                .append(favored).append(" 期");
        if(past>0)text.append(String.format(Locale.ROOT," · 加权保留历史 %.1f%%",100*used/past));
        if(matched>0)text.append(CycleLawR24.explain(r.get("example"),target,n,opened));
        else check(r.get("example")==null);
        if(paired>0)text.append(String.format(Locale.ROOT,
                "\n环路核对 %d 期 · 近期与长期组合损失 %.4f · 仅用长期 %.4f",paired,local/paired,whole/paired));
    }
    static void moments(StringBuilder out,Map<String,Object> plan,Object raw){
        var result=row(raw);
        var record=row(plan.get("forward"));
        if(!OrbitSpectrumR24.ABI.equals(plan.get("abi"))){
            check(OrbitSpectrumR24.PRIOR_ABI.equals(plan.get("abi"))&&!record.containsKey("moments")
                    &&!result.containsKey("assignmentControls"));
            return;
        }
        var r=row(record.get("moments"));
        check(ExchangeMemoryR24.ABI.equals(r.get("abi"))&&Boolean.FALSE.equals(r.get("formal")));
        int n=count(r,"deposits",BOUND),opened=count(r,"opened",BOUND);
        check(n==count(record,"updateRows",opened)&&opened==count(record,"offered",BOUND));
        int trials=count(r,"contrasts",n*ExchangeMemoryR24.FIELDS),changes=count(r,"changes",Math.min(trials,n));
        int old=count(r,"earlierReceipts",n),ambiguous=count(r,"overlap",n);
        int paired=count(r,"pairedRows",count(record,"settled",n));
        long sum=0;
        for(Object k:list(r.get("axes"),ExchangeMemoryR24.FIELDS)){
            long i=ResearchSignalR24.number(k);check(i>=0&&i<=changes);sum+=i;
        }
        check(sum==changes);
        long start=ResearchSignalR24.number(r.get("firstKnown")),end=ResearchSignalR24.number(r.get("lastKnown"));
        check(changes==0?start==-1&&end==-1:start>=0&&end>=start&&end<BOUND);
        double peak=finite(r.get("peak"));check(changes==0?peak==0:peak>0);
        double total=0;
        for(Object w:list(r.get("mass"),ExchangeMemoryR24.MODELS)){
            double m=finite(w);check(m>=0&&m<=opened+1e-8);total+=m;
        }
        check(close(total,opened));
        double mixed=finite(r.get("issuedNLL")),kernel=finite(r.get("kernelNLL"));
        check(paired==0?mixed==0&&kernel==0:mixed>0&&kernel>0);
        out.append("\n整列计数 ").append(n).append(" 次 · 分布比较 ").append(trials)
                .append(" 次 · 窗口切换 ").append(changes).append(" 次");
        if(changes>0)out.append("（最近在训练行 ").append(end+1).append(" 收到反馈）");
        out.append("\n到达次序重叠，暂缓比较 ").append(ambiguous).append(" 次 · 仅入长期计数 ").append(old).append(" 期");
        if(paired>0)out.append(String.format(Locale.ROOT,
                "\n共同核对 %d 期 · 整列平均对数损失 %.4f · 原记忆 %.4f（越低越好）",
                paired,mixed/paired,kernel/paired));
        else out.append("\n整列联合评分暂无样本");
        cycles(out,row(r.get("orbits")),opened,n,count(record,"settled",n),count(plan,"target",10));
        if("NOT_EXECUTED".equals(result.get("state"))){check(!result.containsKey("assignmentControls"));return;}
        int opportunities=count(row(result.get("full")),"opportunities",BOUND);
        var original=new HashSet<>(Arrays.asList("NO_KERNEL","ORDER_TWO","RECENT","STATIC_TIME",
                "NO_DELAY","NO_FEEDBACK","TARGET_ONLY",
                OrbitSpectrumR24.TRANSPORT.equals(plan.get("channel"))?"NO_FRAME":"MOVING_FRAME"));
        for(Object v:list(result.get("controls"),8))check(original.remove(row(v).get("arm")));
        check(original.isEmpty());
        out.append("\n另核对 4 项整列记忆对照");
        var types=new HashSet<String>();
        for(Object v:list(result.get("assignmentControls"),4)){
            var control=row(v);
            var arm=(String)control.get("arm");
            check(BondStudyR24.extra(arm)&&types.add(arm));
            String title=arm.equals("NO_SEGMENT")?"关闭切换":arm.equals("NO_AXES")?"不变换坐标":
                    arm.equals("NO_ORBITS")?"关闭环路学习":"仅用原记忆";
            var stats=new Score(control.get("compared"),opportunities);
            check(control.get("loss") instanceof Boolean&&control.get("gain") instanceof Boolean);
            if(Boolean.TRUE.equals(control.get("loss")))check(Boolean.FALSE.equals(result.get("passed")));
            out.append("\n").append(title).append(" · ");
            if(stats.acts==0)out.append("无出号");
            else out.append("命中 ").append(stats.hits).append("/").append(stats.acts);
        }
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
                var spec=orbit?OrbitFitR24.policy(f,gen,position,key,OrbitSpectrumR24.PRIOR_ABI.equals(plan.get("abi"))):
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
                if(orbit)moments(out,plan,result);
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
        if(plan.containsKey(ActionDriftR24.KEY))ActionDriftR24.describe(out,plan.get(ActionDriftR24.KEY));
        SetRegimeR24.describe(out,plan);
        InvariantRuleR24.describe(out,plan);
        if(plan.containsKey("unrestricted"))SetRegimeR24.describe(out,row(plan.get("unrestricted")));
        if(plan.containsKey("timingRepair")){
            out.append(" · 追查原式时机损失").append(CalendarSplitR24.directions(plan));
            for(Object o:list(plan.get("effects"),2)){
                var pair=list(o,2);long rank=ResearchSignalR24.number(pair.get(0));
                double time=finite(pair.get(1));
                out.append(String.format(Locale.ROOT,"（换号 %+d，时机 %+.2f）",rank,time));
            }
            if(v!=null){
                var result=row(v);
                Object extra=result.get(ActionRepairR24.PANEL);
                if(Boolean.TRUE.equals(result.get("passed")))check(extra!=null&&Boolean.TRUE.equals(row(extra).get("passed")));
                if(extra!=null){
                    var panel=row(extra);
                    check(Boolean.FALSE.equals(panel.get("formal"))&&"REPEAT_ACTION_CONTROLS".equals(panel.get("scope"))
                            &&plan.get("child").equals(panel.get("policy"))&&plan.get("ticket").equals(panel.get("source")));
                    ActionRepairR24.verifyCost(panel);
                    if("BUDGET_WAIT".equals(panel.get("state"))){
                        check(Boolean.FALSE.equals(panel.get("passed")));out.append(" · 等待原排序对照预算");
                    }else{
                        list(panel.get("controls"),ActionStudyR24.controls((String)panel.get("role")).length+2);
                        out.append(Boolean.TRUE.equals(panel.get("passed"))?" · 原排序复核通过":" · 原排序复核未通过");
                    }
                }
            }
        }
        if(plan.containsKey(MaskRepairR24.KEY)){
            check(plan.containsKey("timingRepair"));
            var broad=row(plan.get("unrestricted"));
            if(broad.containsKey(RuleTensorR24.KEY))out.append(RuleTensorR24.describe(broad));
            out.append(MaskRepairR24.describe(plan));
            if("PROPOSED".equals(plan.get("state"))){
                for(Object delta:list(plan.get("maskChanges"),3))
                    MaskRepairR24.detail(delta,Boolean.TRUE.equals(plan.get("trainGain")));
                if(v!=null&&!"NOT_EXECUTED".equals(row(v).get("state"))){
                    var result=row(v);
                    out.append("\n同式筛选段 · ").append(MaskRepairR24.detail(result.get("maskChanges"),
                            Boolean.TRUE.equals(result.get("passed"))));
                }
            }
        }
        if(plan.containsKey(RuleTensorR24.KEY)){
            check(plan.containsKey("timingRepair"));out.append(RuleTensorR24.describe(plan));
        }
        if(plan.containsKey("available"))out.append(" · 训练可用 ").append(count(plan,"available",BOUND)).append(" 期");
        if(plan.containsKey("code")){
            var p=RuleProgramR24.parse(plan.get("code"));
            check(p.depth()==count(plan,"depth",RuleProgramR24.MAX_DEPTH));
            out.append("\n").append(p.describe());
        }
        verdict(out,plan,v,-1);
    }
    private static void action(StringBuilder out,Map<String,Object> r,int gen,String source){
        if(r.get(ActionStudyR24.NEXT)!=null){
            var ticket=row(r.get(ActionStudyR24.NEXT));frame(ticket,gen,source,null);verify(ticket,"seal");
            check(ActionSetR24.ABI.equals(ticket.get("abi")));
            var left=PolicySpecR27.parse((String)row(ticket.get("left")).get("formula"));
            var right=PolicySpecR27.parse((String)row(ticket.get("right")).get("formula"));
            check(left.position==right.position&&ActionSetR24.diverse(left.ast,right.ast)
                    &&left.policyHash().equals(row(ticket.get("left")).get("id"))
                    &&right.policyHash().equals(row(ticket.get("right")).get("id")));
            int common=count(ticket,"overlap",BOUND),diff=count(ticket,"disagreements",common);
            check(diff>0);
            out.append("\n下一轮配对 · 第 ").append(left.position).append(" 位 · 共同可评 ").append(common)
                    .append(" 期 · 前三分歧 ").append(diff).append(" 期");
            if(ticket.containsKey(ActionStudyR24.DESIGNS)){
                var designs=row(ticket.get(ActionStudyR24.DESIGNS));
                check(!designs.containsKey(ActionSetR24.COVER)&&ActionStudyR24.ROLES.containsAll(designs.keySet()));
                PairDesignR24.validate(ticket,ActionSetR24.COVER,BOUND);
                for(String role:ActionStudyR24.ROLES){
                    if(!designs.containsKey(role))continue;
                    var other=row(designs.get(role));
                    var method=PairDesignR24.validate(other,role,BOUND);
                    var sources=ActionStudyR24.parents(other,role,BOUND,true);
                    String label=ActionSetR24.PARTITION.equals(role)?"共同与分歧":
                            ActionSetR24.PAIRED.equals(role)?"双轨排序":ActionSetR24.RELATION.equals(role)?"双段关系核":ActionSetR24.ASSIGN.equals(role)?"联合指派":ActionSetR24.RESPONSE.equals(role)?"多期误差回归":ActionSetR24.INNOVATION.equals(role)?"跨期误差":"单号换位";
                    out.append("\n").append(label).append(" · 第 ").append(sources[0].position)
                            .append(" 位 · 前后段共同可评 ").append(PairDesignR24.size(method.early))
                            .append(" / ").append(PairDesignR24.size(method.late))
                            .append(" · 父式 ").append(sources[0].policyHash(),0,8)
                            .append(" 与 ").append(sources[1].policyHash(),0,8);
                }
            }
        }
        for(String role:ActionStudyR24.ROLES){
            Object raw=r.get(ActionStudyR24.KEY+role),v=r.get(ActionStudyR24.PAIR+role);
            if(raw==null){check(v==null);continue;}
            var plan=row(raw);frame(plan,gen,source,"EXPOSED_ACTION_COMPARISON");
            check(ActionSetR24.ABI.equals(plan.get("abi"))&&role.equals(plan.get("role")));
            out.append(ActionSetR24.COVER.equals(role)?"\n三号组合覆盖":ActionSetR24.PAIRED.equals(role)?"\n双轨排序贡献学习":ActionSetR24.RELATION.equals(role)?"\n双段位置关系核":ActionSetR24.ASSIGN.equals(role)?"\n十位置联合指派":ActionSetR24.RESPONSE.equals(role)?"\n十位置多期误差回归":ActionSetR24.INNOVATION.equals(role)?"\n十位置误差传递":ActionSetR24.PARTITION.equals(role)?"\n共同与分歧号码的条件分解":"\n入选边界换位");
            out.append(" · 第 ").append(count(plan,"target",10)).append(" 位");
            int n=ActionStudyR24.controls(role).length+2;
            if("PROPOSED".equals(plan.get("state"))){
                int path=count(plan,"path",Integer.MAX_VALUE);
                var basis=row(plan.get("basis"));
                check(ActionBasisR24.supported(path)&&path==count(basis,"path",Integer.MAX_VALUE)
                        &&"ALIGNED_RESIDUAL".equals(basis.get("state")));
                int prefix=count(basis,"stop",BOUND);
                check(prefix==ResearchSignalR24.number(list(plan.get("cuts"),6).get(1))
                        &&count(basis,"middle",prefix-1)>0);
                var aligned=list(basis.get("common"),2);
                for(Object count:aligned)check(ResearchSignalR24.number(count)>=ActionBasisR24.MIN);
                var spans=list(basis.get("periods"),2);
                out.append(" · 误差路径 ").append(spans.get(0)).append(" 期与 ").append(spans.get(1))
                        .append(" 期 · 分段支持 ").append(aligned.get(0)).append(" / ").append(aligned.get(1));
                var f=row(plan.get("forward"));int issued=count(f,"emitted",BOUND);
                int trained=count(f,"trained",BOUND),late=count(f,"late",trained);
                int changed=count(f,"changed",issued),wins=count(f,"wins",issued),losses=count(f,"losses",issued-wins);
                check(wins+losses<=trained&&count(f,"same",issued)+changed==issued);
                count(f,"rescued",wins);count(f,"discarded",losses);
                if(ActionSetR24.PAIRED.equals(role)){
                    pairedReadout(out,row(f.get("pairedTransport")),issued,wins+losses);
                }else check(!f.containsKey("pairedTransport"));
                if(ActionSetR24.RELATION.equals(role)){
                    var metric=row(f.get("relationKernel"));
                    check(RelationalKernelR24.ABI.equals(metric.get("abi")));
                    int scored=count(metric,"scored",trained);
                    int positive=count(metric,"conditional",issued),pooled=count(metric,"pooled",issued);
                    int moves=count(metric,"switches",Math.max(0,issued-1));
                    int reorders=count(metric,"reordered",issued);
                    check(positive+pooled==issued&&scored>=wins+losses);
                    count(metric,"moved",trained*RelationalKernelR24.H);
                    count(metric,"expired",BOUND);
                    var windows=list(metric.get("windows"),RelationalKernelR24.H);
                    var directions=list(metric.get("axes"),3);
                    double loss=finite(metric.get("loss")),ref=finite(metric.get("marginalLoss"));
                    double cross=finite(metric.get("crossMass"));
                    double limit=scored*StrictMath.log(32010.)+1.e-7;
                    check(cross>=0.&&cross<=positive+1.e-7&&loss>=0&&ref>=0&&loss<=limit&&ref<=limit);
                    int used=0;
                    out.append("\n主导窗口（期数 / 次数）");
                    for(int j=0;j<RelationalKernelR24.H;j++){
                        long leads=ResearchSignalR24.number(windows.get(j));
                        check(leads>=0&&leads<=issued-used);used+=leads;
                        if(leads>0)out.append(" · ").append(RelationalKernelR24.width(j)).append(" / ").append(leads);
                    }
                    check(used==issued);used=0;
                    out.append("\n前后段共同支持 ").append(positive).append(" 次 · 合并估计 ").append(pooled)
                            .append(" 次 · 窗口切换 ").append(moves).append(" 次");
                    for(int j=0;j<3;j++){
                        long count=ResearchSignalR24.number(directions.get(j));
                        check(count>=0&&count<=positive-used);used+=count;
                        if(count>0)out.append("\n").append(RelationalKernelR24.axis(j)).append("主导 ").append(count).append(" 次");
                    }
                    check(used==positive);
                    out.append("\n与同窗合并分布相比，前三变化 ").append(reorders).append(" 次");
                    if(scored>0)out.append(String.format(Locale.ROOT,"\n已比较 %d 期 · 平均对数损失 %.4f（同窗合并 %.4f）",scored,loss/scored,ref/scored));
                }else check(!f.containsKey("relationKernel"));
                if(ActionSetR24.ASSIGN.equals(role)){
                    var a=row(f.get("assignment"));check(AssignmentR24.ABI.equals(a.get("abi")));
                    int seen=count(a,"framed",issued),scored=count(a,"compared",trained);
                    check(seen==issued&&scored>=wins+losses);
                    int moves=count(a,"changed",Math.max(0,issued-1)),renew=count(a,"renewals",scored);
                    double loss=finite(a.get("loss")),base=finite(a.get("nullLoss"));
                    check(loss>=0&&loss<=scored*StrictMath.log(10010.)+1.e-8
                            &&Math.abs(base-scored*StrictMath.log(10.))<=1.e-7);
                    var windows=list(a.get("windows"),AssignmentR24.H);
                    var axes=list(a.get("coordinates"),AssignmentR24.AXES);
                    int sum=0;
                    out.append("\n主导窗口（期数 / 次数）");
                    for(int j=0;j<AssignmentR24.H;j++){
                        long leads=ResearchSignalR24.number(windows.get(j));
                        check(leads>=0&&leads<=issued-sum);sum+=leads;
                        if(leads>0)out.append(" · ").append(AssignmentR24.span(j)).append(" / ").append(leads);
                    }
                    check(sum==issued);sum=0;
                    out.append("\n主导映射");
                    for(int j=0;j<AssignmentR24.AXES;j++){
                        long leaders=ResearchSignalR24.number(axes.get(j));
                        check(leaders>=0&&leaders<=issued-sum);sum+=leaders;
                        if(leaders>0)out.append(" · ").append(AssignmentR24.route(j)).append(" ").append(leaders);
                    }
                    check(sum==issued);
                    out.append("\n单期损失已比较 ").append(scored).append(" 期 · 主项切换 ").append(moves)
                            .append(" 次 · 权重重置 ").append(renew).append(" 次");
                    if(scored>0)out.append(String.format(Locale.ROOT," · 平均对数损失 %.4f（等概率 %.4f）",loss/scored,base/scored));
                }else check(!f.containsKey("assignment"));
                if(ActionSetR24.PARTITION.equals(role)){
                    check(ContrastPartitionR24.ABI.equals(f.get("partition")));
                    int grown=count(f,"partitionGrowth",trained*6),pruned=count(f,"partitionPruned",grown);
                    int joint=count(f,"partitionJoint",grown),nested=count(f,"partitionNested",grown-joint);
                    int resets=count(f,"partitionRestarts",trained);
                    int retired=count(f,"partitionStale",trained-resets);
                    check(grown-pruned<=6);
                    int paired=count(f,"partitionPaired",trained);
                    int tied=count(f,"partitionTied",trained);
                    int resolved=count(f,"partitionResolved",tied);
                    check(tied+paired==trained);
                    var overlap=list(f.get("partitionOverlap"),4);
                    var groups=list(f.get("partitionGroups"),4);
                    var hit=list(f.get("partitionCommonHits"),4);
                    int labels=0,trials=0,shared=0;
                    for(int k=0;k<4;k++){
                        long stratum=ResearchSignalR24.number(overlap.get(k)),w=ResearchSignalR24.number(hit.get(k));
                        long nLabel=ResearchSignalR24.number(groups.get(k));
                        check(stratum>=0&&stratum<=paired&&w>=0&&w<=stratum&&nLabel>=0&&nLabel<=paired);
                        check(k!=0||w==0);
                        trials+=(int)stratum;shared+=(int)w;labels+=(int)nLabel;
                    }
                    check(trials==paired&&labels==paired&&shared==ResearchSignalR24.number(groups.get(3)));
                    long same=ResearchSignalR24.number(overlap.get(3));
                    check(ResearchSignalR24.number(groups.get(1))+ResearchSignalR24.number(groups.get(2))
                            <=paired-same);
                    out.append("\n训练段双式都有明确三号的已揭晓期数 ").append(paired)
                            .append("，共同选中 ").append(shared)
                            .append("，仅甲 ").append(groups.get(1)).append("，仅乙 ").append(groups.get(2))
                            .append("，均未选中 ").append(groups.get(0));
                    out.append("\n另有 ").append(tied).append(" 期存在并列，其中 ").append(resolved)
                            .append(" 期按席位比例保留了组间差异");
                    out.append("\n三号完全一致 ");
                    if(same>0)out.append(hit.get(3)).append(" / ").append(same);
                    else out.append("无样本");
                    out.append(" · 建立条件分支 ").append(grown).append("，含组合 ").append(joint)
                            .append("，深入细分 ").append(nested).append("，已移除 ").append(pruned)
                            .append("，局部重学 ").append(resets).append("，迟到仅更新长期 ").append(retired);
                }
                if(ActionSetR24.transported(role)){
                    if(ActionSetR24.RESPONSE.equals(role)){
                        ResponseFieldR24.describe(out,f.get("scaleRegression"),issued,trained);
                    }
                    check(InnovationTransportR24.ABI.equals(f.get("transition")));
                    var matched=list(basis.get("laggedSamples"),2);
                    var samples=list(basis.get("samples"),2);
                    int dim=count(basis,"laggedDimension",4*ActionBasisR24.M);
                    check(dim==4*ActionBasisR24.M);
                    int h=0;
                    for(Object rawRow:list(basis.get("response"),2)){
                        long rows=ResearchSignalR24.number(matched.get(h));
                        check(rows<=ResearchSignalR24.number(samples.get(h))
                                &&rows>=ResearchSignalR24.number(aligned.get(h)));
                        for(Object value:list(rawRow,dim))finite(value);
                        h++;
                    }
                    int prior=count(f,"priorEpoch",trained),restarts=count(f,"restarts",trained-prior);
                    int active=count(f,"localLead",issued),directed=count(f,"oriented",issued);
                    int linked=count(f,"linked",BOUND),slots=count(f,"positions",1023);
                    int reversed=count(f,"reversals",restarts);
                    check((linked>0)==(slots!=0)&&reversed<=linked&&Integer.bitCount(slots)<=linked);
                    int with=count(f,"comparedLink",Math.min(Math.min(linked,active),trained));
                    int adjusted=count(f,"changedLink",with),saved=count(f,"savedLink",Math.min(adjusted,wins));
                    int lost=count(f,"lostLink",Math.min(adjusted-saved,losses));
                    int blocks=count(f,"treeLearned",BOUND),bulk=count(f,"treeBulk",blocks);
                    int grown=count(f,"treeGrown",10*blocks),pruned=count(f,"treePruned",grown);
                    int treeDepth=count(f,"treeDepth",TransportTreeR24.LEVELS);
                    int forecasts=count(f,"treePredicted",BOUND);
                    int paired=count(f,"treeCompared",Math.min(forecasts,Math.min(issued,trained)));
                    int switched=count(f,"treeChanged",paired),improved=count(f,"treeSaved",Math.min(switched,wins));
                    int harmed=count(f,"treeLost",Math.min(switched-improved,losses));
                    check(grown-pruned<=(1L+count(f,"resets",BOUND))*(TransportTreeR24.CAPACITY-10)&&treeDepth<=grown);
                    int offers=count(f,"treeOffers",forecasts);
                    int ranked=count(f,"treeRanked",offers);
                    int added=count(f,"treeAdded",forecasts),dropped=count(f,"treeDropped",forecasts-added);
                    int treeChanges=count(f,"treeReversed",trained*2);
                    int casesAdd=count(f,"treeAddsSettled",added),casesDrop=count(f,"treeDropsSettled",dropped);
                    int hitAdd=count(f,"treeAddsHit",casesAdd),hitDrop=count(f,"treeDropsHit",casesDrop);
                    check(switched<=ranked&&casesAdd+casesDrop<=paired);
                    out.append(" · 条件树学到 ").append(blocks).append(" 个连续窗口（间隔超过 8 期才可见 ")
                            .append(bulk).append(" 个，仅训练） · 新分支 ").append(grown).append("，回收 ")
                            .append(pruned).append("，最深 ").append(treeDepth).append(" 层");
                    out.append(" · 条件树参与计算 ").append(forecasts).append(" 期 · 同期去树可比 ")
                            .append(paired).append(" 次，换号 ").append(switched).append(" 次，转中 ")
                            .append(improved).append(" 次，转失 ").append(harmed).append(" 次");
                    out.append(" · 建议换号 ").append(offers).append("，采用 ").append(ranked)
                            .append(" · 单独评估时机，新增 ").append(added).append("，减少 ").append(dropped)
                            .append(" · 新增已知 ").append(casesAdd).append(" 期，其中命中 ").append(hitAdd)
                            .append(" · 省略已知 ").append(casesDrop).append(" 期，其中原可命中 ").append(hitDrop)
                            .append(" · 分歧关系重学 ").append(treeChanges).append(" 次");
                    out.append(" · 训练段同一期去掉校正可比 ").append(with).append(" 次 · 校正换号 ")
                            .append(adjusted).append(" 次 · 转中 ").append(saved).append(" 次 · 转失 ")
                            .append(lost).append(" 次");
                    out.append(" · 位置关联 ").append(linked).append(" 期 · 涉及 ").append(Integer.bitCount(slots))
                            .append(" 个主导位置 · 反向触发 ").append(reversed).append(" 次");
                    out.append(" · 顺序关系参与 ").append(directed).append(" 期 · 近期模型出号 ")
                            .append(active).append(" 期 · 近期重建 ").append(restarts)
                            .append(" 次 · 仅更新长期的旧段反馈 ").append(prior).append(" 次");
                }
                int held=0;
                for(Object fold:list(plan.get("held"),3)){
                    Object ok=row(fold).get("passed");check(ok instanceof Boolean);if(Boolean.TRUE.equals(ok))held++;
                }
                check((held==3)==Boolean.TRUE.equals(plan.get("trainGain")));
                out.append(" · 训练更新 ").append(trained).append(" 次（迟到 ").append(late)
                        .append("） · 前三异于双方 ").append(changed).append("/").append(issued)
                        .append(" · 留段通过 ").append(held).append("/3");
            }
            verdict(out,plan,v,n);
            if(v==null||"NOT_EXECUTED".equals(row(v).get("state")))continue;
            var result=row(v);var score=row(result.get("full"));
            var full=new Score(score,count(score,"opportunities",BOUND));
            var controls=list(result.get("controls"),n);
            int k=0;
            for(Object item:controls){
                var m=row(item);
                String arm=k==0?"LEFT":k==1?"RIGHT":ActionStudyR24.controls(role)[k-2].name();
                check(arm.equals(m.get("arm"))&&m.get("gain") instanceof Boolean);
                var control=new Score(m.get("control"),full.n);var x=row(m.get("exchanges"));
                int both=count(x,"compared",Math.min(control.valid,full.acts)),different=count(x,"changed",both);
                int added=count(x,"won",different),lost=count(x,"lost",different-added);
                int single=count(x,"one",different),rescued=count(x,"added",Math.min(added,single));
                int dropped=count(x,"removed",Math.min(lost,single-rescued));
                int swaps=count(x,"third",single),gain=count(x,"thirdWon",Math.min(rescued,swaps));
                int miss=count(x,"thirdLost",Math.min(dropped,swaps-gain));
                int opened=count(x,"opened",both),held=count(x,"held",control.acts);
                int extra=count(x,"openedHits",opened),omitted=count(x,"heldHits",held);
                int rank=added-lost;
                double time=extra-omitted-StatsR27.BASE*(opened-held);
                check(rank==ResearchSignalR24.number(x.get("rankGain"))&&Math.abs(time-finite(x.get("timeGain")))<1.e-9);
                var paired=row(m.get("paired"));int valid=count(paired,"valid",Math.min(control.valid,full.valid));
                int common=count(paired,"commonActions",Math.min(control.acts,full.acts));
                check(common+opened==both&&common+opened+held<=valid&&common+held<=control.acts);
                if(valid!=0)check(Math.abs(rank+time-valid*finite(paired.get("meanUtilityDifference")))<1.e-8);
                if(Boolean.TRUE.equals(result.get("passed")))check(Boolean.TRUE.equals(m.get("gain"))&&added>lost);
                boolean aligned=CalendarSplitR24.KEY.equals(result.get("attribution"));
                check(aligned==x.containsKey(CalendarSplitR24.KEY)&&
                        (aligned||!result.containsKey("attribution")));
                if(aligned){
                    var split=CalendarSplitR24.read(x.get(CalendarSplitR24.KEY));
                    split.verify(x,paired);
                    out.append(k==0?"\n与父式甲同日比":k==1?"\n与父式乙同日比":
                            "\n结构对照 · "+CalendarSplitR24.label(arm));
                    split.describe(out);
                }
                if(k<2){
                    check(plan.get(k==0?"left":"right").equals(m.get("id")));
                    if(!aligned)out.append(k==0?"\n与父式甲同日比":"\n与父式乙同日比");
                    out.append("\n按新式出手期 · 可比 ").append(both)
                            .append(" 次 · 新增命中 ").append(added).append(" · 丢失命中 ").append(lost)
                            .append(" · 仅换第三名 ").append(swaps).append(" 次（得 ").append(gain)
                            .append("，失 ").append(miss).append("）");
                    out.append(String.format(Locale.ROOT,"\n按新式出手期换号净命中 %+d · 固定对照号码的时机差 %+.2f（按 30%% 基准折算）",rank,time));
                }else check(m.get("id")==null);
                k++;
            }
        }
    }
    static String read(Map<String,Object> r,int gen,String source){
        if(!any(r)){check(!r.containsKey(KEY));return "";}
        requireSeal(r);
        StringBuilder text=new StringBuilder();
        begin(text,r,gen,source);
        SurfaceReceiptR24.append(text,r,gen,source);
        PathReceiptR24.append(text,r,gen,source);
        end(text,r,gen,source);
        return text.toString();
    }
    static void begin(StringBuilder text,Map<String,Object> r,int gen,String source){
        text.append("历史机制检验 · 仅用于研究，未计入正式结算");
        BoardProcessNoteR24.append(text,r,gen,source);
        BoardParentsR24.append(text,r,gen,source);
        BoardActionNoteR24.append(text,r,gen,source);
        StableSelectionR24.append(text,r,gen,source);
        BoardNominationR24.append(text,r,gen,source);
        CoverageStudyR35.append(text,r,gen,source);
        ActionDriftLedgerR24.append(text,r,gen,source);
        RankDestinationNoteR24.append(text,r,gen,source);
        DiscoveryTurnR24.append(text,r,gen,source);
        matrix(text,r,gen,source);
        trajectory(text,r,gen,source);
        condition(text,r,gen,source);
        action(text,r,gen,source);
        relations(text,r,gen,source);
    }
    static void relations(StringBuilder text,Map<String,Object> r,int gen,String source){
        MotionReceiptR24.append(text,r,gen,source);
        CircuitReceiptR24.append(text,r,gen,source);
        OrderReceiptR24.append(text,r,gen,source);
        LagReceiptR24.append(text,r,gen,source);
        TripleReceiptR24.append(text,r,gen,source);
        MatrixReceiptR24.append(text,r,gen,source);
    }
    static void end(StringBuilder text,Map<String,Object> r,int gen,String source){
        if(r.containsKey(ProposalDiversityR24.KEY)){
            var event=row(r.get(ProposalDiversityR24.KEY));
            frame(event,gen,source,ProposalDiversityR24.SCOPE);
            text.append(ProposalDiversityR24.describe(event));
        }
    }
}
