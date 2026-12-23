package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/**
 * Translate an expert's question to a typed experiment. This does not pick
 * an answer. BoardGrowth fits the coordinate words and tests the alternatives
 * with the original training labels and the same costs as other offspring.
 * Existing selectors never receive a physical position numbered zero.
 */
final class ExpertBoardR24 {
    static final String KEY="jointExpertR24",ABI="R24_JOINT_EXPERT_PATH_1";
    private ExpertBoardR24(){}
    static boolean executable(String id){
        switch(id){
            case "E03": case "E04": case "E05": case "E06": case "E07":
            case "E08": case "E09": case "E10": case "E11": case "E12": case "E13": return true;
            default:return false;
        }
    }
    private static String distinct(String current,String first,String next){
        return first.equals(current)?next:first;
    }
    static String familyLaw(String id,PolicyAstR27.Node parent){
        String old=parent==null?null:BoardBlendR24.blend(parent)?BoardBlendR24.OP:BoardPreferenceR24.base(parent);
        switch(id){
            case "E03":return distinct(old,BoardSequenceR24.SWITCH,BoardProcessR24.BRANCH);
            case "E04":return distinct(old,BoardAdaptiveR24.GRAPH,BoardProcessR24.PRODUCT);
            case "E05":return distinct(old,EXCHANGE,BoardSequenceR24.LINK);
            case "E06":return distinct(old,BoardCohortR24.OP,COMPATIBLE);
            case "E07":return distinct(old,BoardMotifR24.OP,BoardSequenceR24.PATH);
            case "E08":return distinct(old,BoardProcessR24.PRODUCT,BoardContrastR24.OP);
            case "E09":return distinct(old,BoardInnovationR24.OP,BoardAdaptiveR24.LOCAL);
            case "E10":return BoardBlendR24.OP;
            case "E11":return distinct(old,BoardSequenceR24.LINK,BoardProcessR24.PRODUCT);
            case "E12":return distinct(old,BoardOrderR24.OP,BoardAdaptiveR24.LOCAL);
            case "E13":return distinct(old,BoardAdaptiveR24.ORBIT,BoardSequenceR24.SWITCH);
            default:throw new IllegalArgumentException("R24_EXPERT_AUDIT_ONLY");
        }
    }
    static String question(String id){
        switch(id){
            case "E03":return "不同排列状态需要不同的预测分支";
            case "E04":return "短窗变化能沿长窗中的跨位路径传递";
            case "E05":return "位置间对同一号码的竞争能改变联合分配";
            case "E06":return "多个位置的组合迁移包含单行之外的信息";
            case "E07":return "两条历史路径的交汇有重复利用的结构";
            case "E08":return "组合历史映射可改善整盘概率分布";
            case "E09":return "此前完整盘面的残差有可复用的方向";
            case "E10":return "两种不同的整盘学习器在分段测试中存在互补";
            case "E11":return "较早的跨位置映射能迁移到新一轮分配";
            case "E12":return "校正过度集中的评分能改善整盘概率";
            case "E13":return "排列结构改变时，旧位置关系需要重新估计";
            default:throw new IllegalArgumentException("R24_EXPERT_NAME");
        }
    }
    static boolean eligible(PolicySpecR27 p){
        return root(p)&&contract(p)&&p.meta!=null&&!PolicyContractR30.controlOnly(p);
    }
    private static PolicySpecR27 combine(IdeaFamilyR27.Context ctx,StatsR27.SplitMix r){
        var a=ctx.champion;
        if(BoardBlendR24.blend(a.ast)||a.rule!=PolicySpecR27.Rule.SCORE_QUANTILE)return null;
        var pool=new ArrayList<PolicySpecR27>();
        if(ctx.archive==null)return null;
        for(var b:ctx.archive){
            if(!eligible(b)||b.meta.generation>=ctx.generation||b.rule!=PolicySpecR27.Rule.SCORE_QUANTILE
                    ||BoardBlendR24.blend(b.ast)||underlying(a.ast).equals(underlying(b.ast)))continue;
            if(ctx.board.used.contains(BoardBlendR24.contest(a.ast,b.ast).toString()))continue;
            pool.add(b);
        }
        if(pool.isEmpty())return null;
        pool.sort(Comparator.comparing(PolicySpecR27::policyHash));
        return ctx.board.combine(r,a,pool.get(r.nextInt(pool.size())));
    }
    static List<ExpertProposalsR27.Proposal> propose(String id,String cluster,IdeaFamilyR27.Context ctx,StatsR27.SplitMix r){
        PolicySpecR27 a=ctx.champion;
        var g=ctx.board;
        if(!executable(id)||!eligible(a)||a.meta.generation>=ctx.generation||g==null||
                ctx.evaluation==null||g.c!=ctx.evaluation||g.generation!=ctx.generation)
            return ExpertProposalsR27.audit(id,cluster,"缺少本代可执行的十位父公式或完整训练上下文");
        String law=familyLaw(id,a.ast);
        int start=g.trials.size();
        var child="E10".equals(id)?combine(ctx,r):g.expert(r,a,law);
        if(child==null){
            String wait=g.trials.size()>start?String.valueOf(g.trials.get(start).get("state")):
                    "E10".equals(id)?"缺少可比较的第二种整盘机制或训练额度":"训练范围或预算不足";
            return ExpertProposalsR27.audit(id,cluster,"十位实验未产出程序 · "+wait);
        }
        var trial=g.issued.get(child.ast);
        if(trial==null||!"PROPOSED".equals(trial.get("state"))||!law.equals(trial.get("domain"))||
                !child.meta.parents.equals(trial.get("parents"))||!child.meta.parents.contains(a.policyHash())||
                !child.ast.toString().equals(trial.get("program"))||child.policyHash().equals(a.policyHash()))
            throw new IllegalStateException("R24_EXPERT_PROPOSAL_IDENTITY");
        String hypothesis=question(id);
        var p=child.withMeta(new PolicySpecR27.Meta("EXPERT:"+id,"EXPERT_PROPOSAL",child.meta.parents,
                ctx.generation,r.state,hypothesis+" · "+child.meta.reason));
        var list=ExpertProposalsR27.one(id,cluster,hypothesis,explain(p.ast),
                "在历史训练段比较十位映射路径，逐期沿用各自冻结的概率分布",
                "完整配对区间未见稳定改善时不增加专家权重，独立未来另验",p);
        if(list.get(0).spec!=null){
            Map<String,Object> source=new LinkedHashMap<>();
            source.put("version",ABI);source.put("domain",law);source.put("scope","H_TRAIN");
            source.put("positions",1023);source.put("champion",a.policyHash());
            source.put("cutoffs",trial.get("cuts"));source.put("candidate",child.policyHash());
            source.put("lineage",child.meta.parents);
            list.get(0).sourceInputs=Collections.singletonMap(KEY,source);
        }
        return list;
    }
    static boolean receipt(Map<?,?> src,PolicySpecR27 p,String expert){
        if(!executable(expert)||!eligible(p)||!(src.get(KEY) instanceof Map)||src.get("failureProfile")!=null)return false;
        var r=(Map<?,?>)src.get(KEY);
        if(!ABI.equals(r.get("version"))||!"H_TRAIN".equals(r.get("scope"))||
                !(r.get("positions") instanceof Integer||r.get("positions") instanceof Long)||
                ((Number)r.get("positions")).longValue()!=1023L||
                !p.policyHash().equals(r.get("candidate"))||!p.meta.parents.equals(r.get("lineage"))||
                !p.meta.parents.contains(r.get("champion"))||!r.get("champion").equals(src.get("contextChampionR24")))return false;
        boolean fusion="E10".equals(expert);
        if(fusion!=BoardBlendR24.blend(p.ast)||p.meta.parents.size()!=(fusion?2:1))return false;
        if(!(fusion?BoardBlendR24.OP:BoardPreferenceR24.base(p.ast)).equals(r.get("domain")))return false;
        if(!(r.get("cutoffs") instanceof List))return false;
        List<?> cuts=(List<?>)r.get("cutoffs");
        if(cuts.size()!=(fusion?4:5))return false;
        long last=-1;
        for(Object v:cuts){
            if(!(v instanceof Long||v instanceof Integer)||((Number)v).longValue()<=last)return false;
            last=((Number)v).longValue();
        }
        return true;
    }
}
