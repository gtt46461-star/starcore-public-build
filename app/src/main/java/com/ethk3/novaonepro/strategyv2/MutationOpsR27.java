package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.List;

/** R27-025 mutation operators (docs/05 5.3). Every child records its operator; structural operators are flagged.
 * NO_OP detection is done by the evolution loop: a child whose 500-row behavior signature equals its parent's is
 * recorded as NO_OP, not counted and not replayed. */
public final class MutationOpsR27 {
    private MutationOpsR27() {}
    public static final String[] OPS = {"M_CONST", "M_WINDOW", "M_LEAF", "M_SUBTREE", "M_HOIST", "M_WRAP", "M_PRUNE", "M_FAMILY", "M_GATE", "M_SELECTOR", "M_UPDATER"};
    /** Default operator weights; the stagnation response lowers M_CONST/M_WINDOW when NO_OP is frequent (docs/05 5.8). */
    public static double[] defaultWeights() { return new double[] {1.5, 1.0, 1.5, 1.2, 0.5, 0.8, 0.6, 0.5, 0.6, 0.8, 0.5}; }
    public static boolean structural(String op) {
        switch (op) { case "M_CONST": case "M_WINDOW": case "M_SELECTOR": case "M_UPDATER": case ArrivalStudyR24.CLOCK: case RuleStudyR24.OP: case ConfidenceRepairR24.OP: case "RESEARCH_TEMPERATURE": return false; default: return true; }
    }
    static final String[] ALL_KINDS = {"freq", "fdecay", "freqnb", "gap", "gaprank", "meangap", "trans1", "trans2", "cross", "crosscond", "repeat", "neighbor", "oddeven", "bigsmall", "sumbucket", "knn"};

    /** Measures, for pruning, the relative H_SELECT log-loss increase (fraction) of the pruned program (smaller = less useful). */
    public interface Contribution { double lossIncreaseWithout(PolicySpecR27 spec, int nodeIndex); }

    public static PolicySpecR27 mutate(PolicySpecR27 parent, String op, StatsR27.SplitMix r, IdeaFamilyR27.Context ctx, Contribution contribution) {
        if(BoardProgramR24.root(parent))return ctx==null||ctx.board==null?null:ctx.board.create(r,parent,null);
        if(op.equals("M_PRUNE")&&ctx!=null&&ctx.research!=null){ctx.research.begin();PolicySpecR27 measured=ctx.research.measuredPrune(parent,ctx.generation);if(measured!=null)return measured;}
        FailureProfileR30 profile = FailureProfileR30.forParent(parent,ctx);
        for (int attempt = 0; attempt < 8; attempt++) {
            PolicySpecR27 child = attempt(parent,op,r,ctx,contribution,profile);
            if(child==null)return null;
            // Only resample growth. A window or constant correction to an old
            // large input is still a valid experiment. The unchanged birth
            // gate checks all candidates, including such historical variants.
            if(("M_WRAP".equals(op)||"M_SUBTREE".equals(op)||"M_GATE".equals(op))
                    &&!BirthGateR27.fitsR24(child.ast,ctx==null?BirthGateR27.MAX_DEPTH:ctx.maxDepth)){
                // A new root above a saturated graph can never fit, no
                // matter how many times the side branch is regenerated.
                if("M_GATE".equals(op)&&!"if".equals(parent.ast.op)&&
                        parent.ast.depth()>=(ctx==null?BirthGateR27.MAX_DEPTH:ctx.maxDepth))return null;
                continue;
            }
            if(!parent.policyHash().equals(child.policyHash()) && FailureProfileR30.legal(child)
                    && RouteGuardR24.reject(child.ast)==null
                    && StructureGeneratorRegistryR30.usableR23(child.ast)
                    && StructureGeneratorRegistryR30.orderedEditsR24(parent.ast,child.ast))return child;
        }
        return null; // no legal offspring; the birth gate is never relaxed
    }

    private static PolicySpecR27 attempt(PolicySpecR27 parent, String op, StatsR27.SplitMix r, IdeaFamilyR27.Context ctx, Contribution contribution, FailureProfileR30 profile) {
        PolicyAstR27.Node ast = parent.ast; List<PolicyAstR27.Node> all = PolicyAstR27.nodes(ast);
        String idea = parent.meta == null ? "I09" : parent.meta.idea; int gen = ctx == null ? 0 : ctx.generation;
        PolicySpecR27.Meta m = new PolicySpecR27.Meta(idea, op, java.util.Collections.singletonList(parent.policyHash()), gen, r.state, reason(op) + "；" + profile.reason());
        switch (op) {
            case "M_CONST": {
                List<Integer> idx = indices(all, n -> PolicyAstR27.hasParam(n.op));
                if (idx.isEmpty()) return null;
                int i = idx.get(r.nextInt(idx.size())); PolicyAstR27.Node n = all.get(i);
                double c = n.param + (0.1 * Math.abs(n.param) + 0.01) * r.gaussian();
                if (n.op.equals("mix") || n.op.equals("ema")) c = StatsR27.clamp(c, 0, 1);
                return parent.withAst(PolicyAstR27.replace(ast, i, PolicyAstR27.withParam(n, IdeaFamilyR27.Grow.round(c))), m);
            }
            case "M_WINDOW": {
                List<Integer> idx = indices(all, n -> windowed(n) >= 0);
                if (idx.isEmpty()) return null;
                idx = profile.prioritize(all,idx);
                int i = idx.get(r.nextInt(idx.size())); PolicyAstR27.Node n = all.get(i); int slot = windowed(n);
                int[] ints = n.ints.clone(); int w = java.util.Arrays.binarySearch(FeatureCacheR27.WINDOWS, ints[slot]);
                if(w<0)return null;
                PolicyAstR27.Node edited=moveWindowR22(ast,i,slot,w,r.chance(0.5)?1:-1);
                return edited==null?null:parent.withAst(edited,m);
            }
            case "M_LEAF": {
                List<Integer> idx = indices(all, n -> n.leaf() && !n.op.equals("c"));
                if (idx.isEmpty()) return null;
                idx = profile.prioritize(all,idx);
                int i = idx.get(r.nextInt(idx.size()));
                return parent.withAst(PolicyAstR27.replace(ast, i, IdeaFamilyR27.Grow.leaf(IdeaFamilyR27.Grow.pick(ALL_KINDS, ctx, r), parent.position, r)), m);
            }
            case "M_SUBTREE": {
                List<Integer> idx = profile.prioritize(all,indices(all,n -> !n.op.equals("c")));
                int i = idx.get(r.nextInt(idx.size()));
                return parent.withAst(PolicyAstR27.replace(ast, i, IdeaFamilyR27.Grow.tree(ALL_KINDS, parent.position, 1 + r.nextInt(3), false, ctx, r)), m);
            }
            case "M_HOIST": {
                List<Integer> idx = indices(all, n -> !n.leaf());
                if (idx.size() < 2) return null;
                idx = profile.prioritize(all,new ArrayList<>(idx.subList(1,idx.size())));
                int i = idx.get(r.nextInt(idx.size()));
                return parent.withAst(all.get(i), m);
            }
            case "M_WRAP": {
                List<Integer> idx = profile.prioritize(all,indices(all,n -> !n.op.equals("c")));
                int i = idx.get(r.nextInt(idx.size())); PolicyAstR27.Node n = all.get(i); double u = r.nextDouble();
                PolicyAstR27.Node w = u < 0.25 ? PolicyAstR27.op("sigmoid", n) : u < 0.5 ? PolicyAstR27.op("rank", n) : u < 0.75 ? PolicyAstR27.op("ema", IdeaFamilyR27.Grow.round(0.1 + 0.8 * r.nextDouble()), n)
                        : RouteGuardR24.route(PolicyAstR27.leaf("regime", IdeaFamilyR27.Grow.window(r)), PolicyAstR27.constant(0.1), n, PolicyAstR27.op("zscore", IdeaFamilyR27.Grow.leaf("freq", parent.position, r)));
                return parent.withAst(PolicyAstR27.replace(ast, i, w), m);
            }
            case "M_PRUNE": {
                if (contribution == null) {
                    if (ctx == null || ctx.evaluation == null) return null;
                    contribution = new PruneStudyR24(parent,ctx.evaluation);
                }
                List<Integer> idx = indices(all, n -> PruneStudyR24.firstValue(n) >= 0);
                if (idx.isEmpty()) return null;
                int best = -1;
                double least = Double.POSITIVE_INFINITY;
                PolicySpecR27 chosen = null;
                for (int i : profile.prioritize(all,idx)) {
                    PolicyAstR27.Node node = all.get(i);
                    int start = PruneStudyR24.firstValue(node);
                    for (int k = 1; k >= 0; k--) {
                        PolicyAstR27.Node replacement = PolicyAstR27.replace(ast,i,node.kids[start + k]);
                        PolicySpecR27 candidate = parent.withAst(replacement,m);
                        if (!PruneStudyR24.legal(parent,candidate)) continue;
                        double inc = contribution.lossIncreaseWithout(candidate,i);
                        if (Double.isFinite(inc) && inc < least) {
                            least = inc;
                            best = i;
                            chosen = candidate;
                        }
                    }
                }
                if (chosen == null || least >= 0.01) return null;
                return contribution instanceof PruneStudyR24 ?
                        ((PruneStudyR24)contribution).select(chosen,best) : chosen;
            }
            case "M_FAMILY": {
                List<Integer> idx = indices(all, n -> n.leaf() && !n.op.equals("c"));
                if (idx.isEmpty()) return null;
                idx = profile.prioritize(all,idx);
                int i = idx.get(r.nextInt(idx.size()));
                return parent.withAst(PolicyAstR27.replace(ast, i, IdeaFamilyR27.Grow.leaf("family", parent.position, r)), m);
            }
            case "M_GATE": {
                if (ast.op.equals("if")) return parent.withAst(ast.kids[2], m); // remove gate
                PolicyAstR27.Node alt = IdeaFamilyR27.Grow.tree(ALL_KINDS, parent.position, 2, false, ctx, r);
                return parent.withAst(PolicyAstR27.op("if", PolicyAstR27.leaf("regime", profile.ready() ? profile.window : IdeaFamilyR27.Grow.window(r)), PolicyAstR27.constant(IdeaFamilyR27.Grow.round(0.05 + 0.15 * r.nextDouble())), ast, alt), m);
            }
            case "M_SELECTOR": {
                int pos = r.chance(0.2) ? IdeaFamilyR27.Grow.pos(r) : parent.position;
                if (profile.ready() && parent.position == profile.position) pos = 1 + (parent.position - 1 + 1 + r.nextInt(9)) % 10;
                if (ScoreCalendarR24.quantile(parent) || parent.rule == PolicySpecR27.Rule.RANDOM)
                    return parent.withSelector(pos, ScoreCalendarR24.uses(parent)||ctx!=null&&ctx.scoreClock()
                            ? PolicySpecR27.Rule.SCORE_QUANTILE : PolicySpecR27.Rule.QUANTILE, 0, IdeaFamilyR27.Grow.round(StatsR27.clamp(parent.rate * Math.exp(0.4 * r.gaussian()), 0.02, 0.5)), m);
                double th = IdeaFamilyR27.Grow.round(StatsR27.clamp(parent.threshold + 0.03 * r.gaussian(), 0, 0.3));
                return parent.withSelector(pos, parent.rule, th, parent.rate, m);
            }
            case "M_UPDATER": {
                if (SetIntersectionPolicyR30.exact(parent) || BranchUpdateR24.present(parent.ast)) return null;
                // Multiplying a disabled learner by noise cannot turn it on. Reuse the
                // ordinary birth range and classify this as an updater variant only.
                if (parent.lr == 0) {
                    double rate = IdeaFamilyR27.Grow.round(.002 + .03 * r.nextDouble());
                    double decay = parent.forget > 0 ? parent.forget :
                            IdeaFamilyR27.Grow.round(.002 + .02 * r.nextDouble());
                    return parent.withUpdater(rate,decay,m);
                }
                double lr = IdeaFamilyR27.Grow.round(StatsR27.clamp(parent.lr * Math.exp(0.5 * r.gaussian()), 0, 0.2));
                double fg = IdeaFamilyR27.Grow.round(StatsR27.clamp(parent.forget * Math.exp(0.5 * r.gaussian()), 0, 0.2));
                return parent.withUpdater(lr, fg, m);
            }
            default: throw new IllegalArgumentException("R27_UNKNOWN_MUTATION:" + op);
        }
    }

    /** Family-specific mutations use exactly the same measured target and contract boundary. */
    static PolicySpecR27 familyLeaf(PolicySpecR27 parent, String[] kinds, String idea, int gen, IdeaFamilyR27.Context ctx, StatsR27.SplitMix r) {
        FailureProfileR30 profile = FailureProfileR30.forParent(parent,ctx);
        List<PolicyAstR27.Node> nodes = PolicyAstR27.nodes(parent.ast);
        List<Integer> leaves = profile.prioritize(nodes,indices(nodes,n -> n.leaf() && !"c".equals(n.op)));
        if (leaves.isEmpty()) return null;
        for (int attempt = 0; attempt < 8; attempt++) {
            int at = leaves.get(r.nextInt(leaves.size()));
            PolicyAstR27.Node leaf = IdeaFamilyR27.Grow.leaf(IdeaFamilyR27.Grow.pick(kinds,ctx,r),parent.position,r);
            PolicySpecR27 child = parent.withAst(PolicyAstR27.replace(parent.ast,at,leaf),IdeaFamilyR27.meta(idea,"M_LEAF",gen,r.state,"思路族专属叶子替换；" + profile.reason(),parent.policyHash()));
            if (FailureProfileR30.legal(child)&&!child.policyHash().equals(parent.policyHash())) return child;
        }
        return null;
    }

    static String reason(String op) {
        switch (op) {
            case "M_CONST": return "常数高斯扰动"; case "M_WINDOW": return "窗口换到相邻尺度"; case "M_LEAF": return "替换叶子"; case "M_SUBTREE": return "随机子树替换";
            case "M_HOIST": return "用子树替换整棵树(简化)"; case "M_WRAP": return "子树外包一层变换"; case "M_PRUNE": return "删除消融贡献最小的分支"; case "M_FAMILY": return "叶子替换为家族模型调用";
            case "M_GATE": return "加/删状态门控"; case "M_SELECTOR": return "只改出手阈值/位置"; case "M_UPDATER": return "改在线学习率/遗忘率"; default: return op;
        }
    }

    // Reflect at a boundary. Never convert a valid ordered difference into identical operands.
    static PolicyAstR27.Node moveWindowR22(PolicyAstR27.Node ast,int i,int slot,int w,int direction){
        if(ast==null||i<0||i>=ast.size())return null;
        PolicyAstR27.Node n=PolicyAstR27.nodes(ast).get(i);
        if((direction!=1 && direction!=-1) || w<0 || w>=FeatureCacheR27.WINDOWS.length
                || slot<0 || slot>=n.ints.length || windowed(n)!=slot || n.ints[slot]!=FeatureCacheR27.WINDOWS[w])return null;
        if(!StructureGeneratorRegistryR30.usableR23(ast))return null;
        for(int sign:new int[]{direction,-direction}){
            int next=w+sign;
            if(next<0 || next>=FeatureCacheR27.WINDOWS.length)continue;
            int[] args=n.ints.clone();
            args[slot]=FeatureCacheR27.WINDOWS[next];
            PolicyAstR27.Node edited=PolicyAstR27.replace(ast,i,PolicyAstR27.withInts(n,args));
            if(StructureGeneratorRegistryR30.usableR23(edited)
                    && StructureGeneratorRegistryR30.preservedR23(ast,edited))return edited;
        }
        return null;
    }
    static int windowed(PolicyAstR27.Node n) {
        switch (n.op) { case "freq": case "freqnb": case "meangap": case "oddeven": case "bigsmall": return 1; case "regime": return 0; default: return -1; }
    }
    interface Pred { boolean test(PolicyAstR27.Node n); }
    static List<Integer> indices(List<PolicyAstR27.Node> all, Pred p) { List<Integer> out = new ArrayList<>(); for (int i = 0; i < all.size(); i++) if (p.test(all.get(i))) out.add(i); return out; }

    public static String pick(double[] weights, StatsR27.SplitMix r) {
        if(weights==null||weights.length!=OPS.length)throw new IllegalArgumentException("OPERATOR_DIMENSION");
        double sum=0;
        int last=-1;
        for(int i=0;i<weights.length;i++){
            double w=weights[i];
            if(!Double.isFinite(w)||w<0)throw new IllegalArgumentException("OPERATOR_MASS");
            if(w>0)last=i;
            sum+=w;
        }
        if(last<0||!Double.isFinite(sum))throw new IllegalArgumentException("OPERATOR_TOTAL");
        double u=r.nextDouble()*sum;
        for(int i=0;i<weights.length;i++)if(weights[i]>0){
            u-=weights[i];
            if(u<=0)return OPS[i];
        }
        return OPS[last]; // rounding residue must stay inside the enabled set
    }
}
