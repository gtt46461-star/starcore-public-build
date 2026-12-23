package com.ethk3.novaonepro.strategyv2;

import java.util.List;

/** R27-023 I11 组合互补族: 多个弱且不相关策略的加权/门控组合. */
public final class IdeaI11ComplementaryEnsembleR27 implements IdeaFamilyR27 {
    static final String[] KINDS = {"freq","gap","trans1","cross"};
    static final String[] DYNAMICS={"perm_route","renewal_odds","path_lift","crosscond","trans2"};
    public String id() { return "I11"; }
    public String nameZh() { return "组合互补族"; }
    public String coreIdea() { return "多个弱且不相关策略的加权/门控组合"; }
    static int gen(IdeaFamilyR27.Context ctx) { return ctx == null ? 0 : ctx.generation; }
    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {
        if(ctx!=null&&ctx.board!=null)return BoardParentsR24.ordinary(ctx,id(),r);
        int tp = IdeaFamilyR27.Grow.pos(r);
        if (ctx != null && ctx.archive.size() >= 2) {
            PolicySpecR27 a = ctx.archive.get(r.nextInt(ctx.archive.size())), b = ctx.archive.get(r.nextInt(ctx.archive.size()));
            if (IdeaFamilyR27.Grow.scoreParent(a,2) && IdeaFamilyR27.Grow.scoreParent(b,2)
                    && a.position==b.position && !a.ast.equals(b.ast) && !a.policyHash().equals(b.policyHash())) {
                // A standalone proposal is a draft only. In the running loop,
                // never wrap two score graphs in a raw mix and silently lose
                // their fitted temperatures and separate online updaters.
                if(ctx.evaluation==null){
                    PolicyAstR27.Node ast=PolicyAstR27.op("mix",IdeaFamilyR27.Grow.round(0.3+0.4*r.nextDouble()),
                            PolicyAstR27.op("zscore",a.ast),PolicyAstR27.op("zscore",b.ast));
                    if(BirthGateR27.fitsR24(ast,ctx.maxDepth))
                        return a.withAst(ast,IdeaFamilyR27.meta(id(),"F_STACK",gen(ctx),r.state,
                                "双亲打分草案，尚未进行配对实验",a.policyHash(),b.policyHash()));
                }else if(ctx.nominatedR24.size()<16&&BranchScheduleR24.canStudy(a,b,gen(ctx),ctx.maxDepth)){
                    List<String> pair=a.policyHash().compareTo(b.policyHash())<0?
                            java.util.Arrays.asList(a.policyHash(),b.policyHash()):
                            java.util.Arrays.asList(b.policyHash(),a.policyHash());
                    if(!ctx.nominatedR24.contains(pair))ctx.nominatedR24.add(pair);
                }
            }
        }
        // Keep the family's independent discovery seat even when no valid
        // archive pair is available. Each side has its own source vocabulary.
        int depth=ctx!=null&&ctx.maxDepth<4?1:2;
        PolicyAstR27.Node ast=PolicyAstR27.op("add",
                IdeaFamilyR27.Grow.tree(KINDS,tp,depth,true,ctx,r),
                IdeaFamilyR27.Grow.tree(DYNAMICS,tp,depth,true,ctx,r));
        return IdeaFamilyR27.Grow.spec(ast, tp, r, IdeaFamilyR27.meta(id(), "GENERATE", gen(ctx), r.state, "互补组合：基准特征与迁移或再现过程联合打分"));
    }
    public PolicySpecR27 mutate(PolicySpecR27 p, StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {
        if(BoardProgramR24.root(p))return ctx==null||ctx.board==null?null:ctx.board.create(r,p,null);
        return IdeaFamilyR27.Grow.swapLeaf(p, KINDS, id(), gen(ctx), ctx, r);
    }
}
