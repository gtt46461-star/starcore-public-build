package com.ethk3.novaonepro.strategyv2;

import java.util.List;

/** R27-023 I10 失败修复族: 针对上一代冠军在 H_SELECT 的失败簇做局部结构修改. */
public final class IdeaI10FailureRepairR27 implements IdeaFamilyR27 {
    static final String[] KINDS = {"freq","gap","trans1","cross","crosscond","fdecay"};
    public String id() { return "I10"; }
    public String nameZh() { return "失败修复族"; }
    public String coreIdea() { return "针对上一代冠军在 H_SELECT 的失败簇做局部结构修改"; }
    static int gen(IdeaFamilyR27.Context ctx) { return ctx == null ? 0 : ctx.generation; }
    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {
        PolicySpecR27 incumbent=ctx==null?null:ctx.champion;
        if(BoardProgramR24.root(incumbent)){
            if(!BoardProgramR24.contract(incumbent))throw new IllegalArgumentException("REPAIR_BOARD_SCOPE");
            if(ctx.board!=null){
                PolicySpecR27 repair=ctx.board.repair(r,incumbent);
                if(repair!=null)return repair;
            }
            // An unfunded or unidentifiable repair cannot claim parentage.
            // Keep the ordinary independent generator as a separate birth.
            incumbent=null;
        }
        int tp = incumbent!=null ? incumbent.position : IdeaFamilyR27.Grow.pos(r);
        PolicyAstR27.Node alt = IdeaFamilyR27.Grow.tree(KINDS, tp, 2 + r.nextInt(2), false, ctx, r);
        if (incumbent==null) return IdeaFamilyR27.Grow.spec(alt, tp, r, IdeaFamilyR27.meta(id(), "GENERATE", gen(ctx), r.state, "失败修复：尚无冠军，生成替代打分"));
        String cluster = ctx.failureCluster == null ? "" : ctx.failureCluster;
        PolicySpecR27 parent=incumbent;
        // The observed cluster is computed on the 128-period regime only.
        // Its low side may be vetoed by the existing conditional K3 readout.
        // No inner set may emit a partial score when the intersection abstains.
        if ("REGIME_LOW".equals(cluster) && "set_intersection".equals(parent.ast.op)
                && parent.ast.ints[1]==128 && FailureProfileR30.legal(parent)) {
            return SetIntersectionPolicyR30.conditional(tp,parent.ast.ints[0],128,
                    IdeaFamilyR27.meta(id(),"REPAIR",gen(ctx),r.state,
                            "H_SELECT 低重复状态较弱，仅在同窗高重复状态保留原精确三号交集，仍允许弃权",parent.policyHash()));
        }
        if (cluster.isEmpty() || !IdeaFamilyR27.Grow.scoreParent(parent,1)
                || 3+parent.ast.size()+alt.size()>64 || alt.depth()>7) {
            return IdeaFamilyR27.Grow.spec(alt,tp,r,IdeaFamilyR27.meta(id(),"GENERATE",gen(ctx),r.state,
                    "无可嵌入的同窗失败簇，独立提议新评分，未继承父策略或资格"));
        }
        boolean low = cluster.endsWith("LOW");
        PolicyAstR27.Node champ = ctx.champion.ast;
        PolicyAstR27.Node gate = PolicyAstR27.leaf("regime", 128), thr = PolicyAstR27.constant(0.1);
        PolicyAstR27.Node ast = RouteGuardR24.route(gate, thr, low ? champ : alt, low ? alt : champ);
        return ctx.champion.withAst(ast, IdeaFamilyR27.meta(id(), "REPAIR", gen(ctx), r.state, "失败簇" + cluster + "：在该状态下改用替代子打分", ctx.champion.policyHash()));
    }
    public PolicySpecR27 mutate(PolicySpecR27 p, StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {
        if(BoardProgramR24.root(p))return ctx==null||ctx.board==null?null:ctx.board.repair(r,p);
        return IdeaFamilyR27.Grow.swapLeaf(p, KINDS, id(), gen(ctx), ctx, r);
    }
}
