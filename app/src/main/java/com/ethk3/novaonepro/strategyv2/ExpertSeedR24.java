package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/**
 * An expert does not need an incumbent in order to run a funded TRAIN study.
 * Start from an observed path, never a randomly assigned physical position.
 * Selection history belongs to the tested base law, before the optional site
 * readout. Neither historical band grants a parent or deployment credit.
 */
final class ExpertSeedR24 {
    static final String KEY="jointSeedR24",ABI="R24_JOINT_EXPERT_SEED_1";
    private ExpertSeedR24(){}
    private static PolicySpecR27 pair(IdeaFamilyR27.Context ctx,StatsR27.SplitMix r){
        if(ctx.archive==null)return null;
        var pool=new ArrayList<PolicySpecR27>();
        for(var a:ctx.archive)if(ExpertBoardR24.eligible(a)&&a.meta.generation<ctx.generation&&
                a.rule==PolicySpecR27.Rule.SCORE_QUANTILE&&!BoardBlendR24.blend(a.ast))pool.add(a);
        pool.sort(Comparator.comparing(PolicySpecR27::policyHash));
        return ctx.board.join(pool,r);
    }
    static List<ExpertProposalsR27.Proposal> propose(String id,String cluster,IdeaFamilyR27.Context ctx,StatsR27.SplitMix r){
        var g=ctx.board;
        if(!ExpertBoardR24.executable(id)||g==null||ctx.evaluation==null||g.c!=ctx.evaluation||
                g.generation!=ctx.generation||root(ctx.champion))
            return ExpertProposalsR27.audit(id,cluster,"暂无可核对的十位训练上下文");
        boolean fusion="E10".equals(id);
        String law=ExpertBoardR24.familyLaw(id,null);
        int start=g.trials.size();
        var draft=fusion?pair(ctx,r):g.create(r,null,null,law);
        if(draft==null){
            String why=g.trials.size()>start?String.valueOf(g.trials.get(start).get("state")):
                    fusion?"缺少两种可配对的历史整盘公式或训练额度":"历史训练范围或额度不足";
            return ExpertProposalsR27.audit(id,cluster,"十位初创未产出程序 · "+why);
        }
        var t=g.issued.get(draft.ast);
        if(t==null||!"PROPOSED".equals(t.get("state"))||!law.equals(t.get("domain"))||
                !draft.meta.parents.equals(t.get("parents"))||!draft.ast.toString().equals(t.get("program"))||
                draft.meta.parents.size()!=(fusion?2:0)||!"H_TRAIN".equals(t.get("scope")))
            throw new IllegalStateException("R24_SEED_SOURCE");
        String hypothesis=ExpertBoardR24.question(id);
        var p=draft.withMeta(new PolicySpecR27.Meta("EXPERT:"+id,"EXPERT_PROPOSAL",draft.meta.parents,
                ctx.generation,r.state,hypothesis+" · "+draft.meta.reason));
        var proposals=ExpertProposalsR27.one(id,cluster,hypothesis,explain(p.ast),
                fusion?"两种历史整盘公式与等权对照分别比较":"用训练段找到跨期路径，按揭晓时点检验十位联合分配",
                "缺少完整的同期对照不授予归因增益，独立未来另验",p);
        var result=proposals.get(0);
        if(result.spec==null)return proposals;
        Map<String,Object> inputs=new LinkedHashMap<>(),ticket=new LinkedHashMap<>();
        ticket.put("version",ABI);ticket.put("domain",law);ticket.put("scope","H_TRAIN");
        ticket.put("positions",1023);ticket.put("cutoffs",t.get("cuts"));
        ticket.put("candidate",draft.policyHash());ticket.put("lineage",draft.meta.parents);
        if(fusion){
            ticket.put("arms",Arrays.asList(t.get("armA"),t.get("armB")));
            ticket.put("paired",t.get("n"));
        }else{
            inputs.put(ExpertOriginR24.DRAFT,draft.fullJson());
            Map<?,?> race=(Map<?,?>)t.get(BoardRaceR24.KEY);
            if(race==null||!BoardRaceR24.ABI.equals(race.get("abi")))
                throw new IllegalStateException("R24_SEED_RACE");
            ticket.put("base",race.get("selected"));
            ticket.put("early",race.get("early"));ticket.put("late",race.get("late"));
        }
        inputs.put(KEY,ticket);
        result.sourceInputs=inputs;
        return proposals;
    }
    private static int count(Object x){
        if(!(x instanceof Integer||x instanceof Long))return -1;
        long v=((Number)x).longValue();return v<0||v>Integer.MAX_VALUE?-1:(int)v;
    }
    private static boolean band(Object raw,int limit){
        if(!(raw instanceof List)||((List<?>)raw).size()!=5)return false;
        var a=(List<?>)raw;int n=count(a.get(0)),acted=count(a.get(1)),hits=count(a.get(2));
        int total=count(a.get(3)),sites=count(a.get(4));
        return hits>=0&&hits<=acted&&acted<=n&&n<=limit&&hits<=total&&total<=9L*acted+hits&&
                sites>=0&&sites<=1023&&Integer.bitCount(sites)<=acted&&(acted==0)==(sites==0);
    }
    static boolean receipt(Map<?,?> src,PolicySpecR27 p,String id){
        if(!ExpertBoardR24.eligible(p)||!ExpertBoardR24.executable(id)||!(src.get(KEY) instanceof Map)||
                src.containsKey(ExpertBoardR24.KEY)||src.containsKey(ExpertOriginR24.IMPORT)||
                src.get("failureProfile")!=null||!p.meta.parents.isEmpty()&&p.meta.parents.contains(src.get("contextChampionR24")))return false;
        var t=(Map<?,?>)src.get(KEY);boolean fusion="E10".equals(id);
        String law=ExpertBoardR24.familyLaw(id,null);
        if(!ABI.equals(t.get("version"))||!"H_TRAIN".equals(t.get("scope"))||
                !law.equals(t.get("domain"))||count(t.get("positions"))!=1023||
                !p.policyHash().equals(t.get("candidate"))||!p.meta.parents.equals(t.get("lineage"))||
                p.meta.parents.size()!=(fusion?2:0)||fusion!=BoardBlendR24.blend(p.ast))return false;
        if(!(t.get("cutoffs") instanceof List))return false;
        var cuts=(List<?>)t.get("cutoffs");int k=cuts.size();
        if(k!=(fusion?4:5))return false;
        int last=-1;
        for(Object v:cuts){int at=count(v);if(at<=last)return false;last=at;}
        int middle=count(cuts.get(k-2)),before=middle-count(cuts.get(k-3)),after=last-middle;
        if(fusion){
            if(src.containsKey(ExpertOriginR24.DRAFT)||!(t.get("paired") instanceof List)||
                    !Arrays.asList(BoardBlendR24.arm(p.ast,0).toString(),BoardBlendR24.arm(p.ast,1).toString()).equals(t.get("arms")))return false;
            var n=(List<?>)t.get("paired");
            return n.size()==2&&count(n.get(0))>=24&&count(n.get(0))<=before&&
                    count(n.get(1))>=24&&count(n.get(1))<=after;
        }
        if(!(src.get(ExpertOriginR24.DRAFT) instanceof String)||!law.equals(BoardPreferenceR24.base(p.ast))||
                !underlying(p.ast).toString().equals(t.get("base"))||
                !band(t.get("early"),before)||!band(t.get("late"),after))return false;
        String doc=(String)src.get(ExpertOriginR24.DRAFT);
        var base=ExpertOriginR24.read(doc);
        return doc.equals(base.fullJson())&&base.meta!=null&&base.meta.parents.isEmpty()&&
                "GENERATE".equals(base.meta.operator)&&base.meta.generation==p.meta.generation&&
                family(law).equals(base.meta.idea)&&base.withMeta(p.meta).fullJson().equals(p.fullJson());
    }
}
