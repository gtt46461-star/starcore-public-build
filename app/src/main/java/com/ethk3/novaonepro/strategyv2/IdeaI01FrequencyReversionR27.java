package com.ethk3.novaonepro.strategyv2;

import java.util.List;

/** I01 跨位分布联立. Descriptor-only programs remain labelled comparison baselines. */
public final class IdeaI01FrequencyReversionR27 implements IdeaFamilyR27 {
    static final String[] KINDS = {"freq","fdecay","freqnb","oddeven","bigsmall"};
    public String id() { return "I01"; }
    public String nameZh() { return "跨位分布联立"; }
    public String coreIdea() { return "学习迁移、循环与路径的联合分布，保留频率基准"; }
    static int gen(IdeaFamilyR27.Context ctx) { return ctx == null ? 0 : ctx.generation; }
    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {
        if(ctx!=null&&ctx.board!=null)
            return ctx.couplings==null?ctx.board.create(r,null,null,BoardAdaptiveR24.LOCAL):
                    ctx.couplings.joint(ctx.board,id(),r);
        int tp = IdeaFamilyR27.Grow.pos(r);
        if(ctx!=null&&ctx.couplings!=null){
            var candidate=ctx.couplings.propose(id(),tp,false,r,null);
            if(candidate!=null)return candidate;
        }
        PolicyAstR27.Node ast = IdeaFamilyR27.Grow.tree(KINDS, tp, 1 + r.nextInt(ctx == null ? 4 : Math.max(1, Math.min(4, ctx.maxDepth - 1))), r.chance(0.5), ctx, r);
        return IdeaFamilyR27.Grow.spec(ast, tp, r, IdeaFamilyR27.meta(id(), "GENERATE", gen(ctx), r.state, "描述基准·频率回归族"));
    }
    public PolicySpecR27 mutate(PolicySpecR27 p, StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {
        if(BoardProgramR24.root(p))return ctx==null||ctx.board==null?null:ctx.board.create(r,p,null);
        if(CouplingGrowthR24.owns(p))return ctx==null||ctx.couplings==null?null:
                ctx.couplings.propose(id(),p.position,false,r,p);
        return IdeaFamilyR27.Grow.swapLeaf(p, KINDS, id(), gen(ctx), ctx, r);
    }
}
