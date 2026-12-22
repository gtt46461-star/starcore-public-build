package com.ethk3.novaonepro.strategyv2;

import java.util.List;

/** R27-023 I09 符号公式族: 自动写出可读公式（ramped half-and-half）. */
public final class IdeaI09SymbolicFormulaR27 implements IdeaFamilyR27 {
    static final String[] KINDS = {"freq","fdecay","gap","gaprank","meangap","trans1","trans2","cross","crosscond","repeat","neighbor","oddeven","bigsmall","sumbucket"};
    public String id() { return "I09"; }
    public String nameZh() { return "符号公式族"; }
    public String coreIdea() { return "自动写出可读公式（ramped half-and-half）"; }
    static int gen(IdeaFamilyR27.Context ctx) { return ctx == null ? 0 : ctx.generation; }
    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {
        if(ctx!=null&&ctx.research!=null){
            PolicySpecR27 measured=ctx.research.moleculeHypothesisR24(ctx,r);
            if(measured!=null)return measured;
        }
        if(ctx!=null&&ctx.board!=null){
            String law=(ctx.generation&1)==0?BoardProcessR24.PRODUCT:BoardAdaptiveR24.GRAPH;
            return ctx.board.create(r,null,null,law);
        }
        int tp = IdeaFamilyR27.Grow.pos(r);
        PolicyAstR27.Node ast = IdeaFamilyR27.Grow.tree(KINDS, tp, 1 + r.nextInt(ctx == null ? 4 : Math.max(1, Math.min(4, ctx.maxDepth - 1))), r.chance(0.5), ctx, r);
        return IdeaFamilyR27.Grow.spec(ast, tp, r, IdeaFamilyR27.meta(id(), "GENERATE", gen(ctx), r.state, "自动写出可读公式（ramped half-and-half）"));
    }
    public PolicySpecR27 mutate(PolicySpecR27 p, StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {
        if(BoardProgramR24.root(p))return ctx==null||ctx.board==null?null:ctx.board.create(r,p,null);
        return IdeaFamilyR27.Grow.swapLeaf(p, KINDS, id(), gen(ctx), ctx, r);
    }
}
