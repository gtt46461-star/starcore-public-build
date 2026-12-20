package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** R27-025 crossover (docs/05 5.4): X_SUBTREE swaps a type-compatible subtree; X_INPUT keeps A's model with B's
 * feature parameters (source positions/windows) and target position. Parent weights may be inherited by the loop;
 * parent scores never are — children run their own replay. */
public final class CrossoverOpsR27 {
    private CrossoverOpsR27() {}

    /** Restricted static cross. The development scheduler owns the independent behavioral
     * deduplication and comparison, then the ordinary writer rechecks registration. */
    static PolicySpecR27 branchR24(PolicySpecR27 left, PolicySpecR27 right, String operation,
                                    long seed, java.util.Set<String> registered) {
        PolicySpecR27 child = BranchR23.propose(left, right, operation, seed, registered);
        if (child == null || child.ast.depth() > BirthGateR27.MAX_DEPTH ||
                child.ast.size() > BirthGateR27.MAX_NODES) return null;
        return child;
    }

    public static PolicySpecR27 subtree(PolicySpecR27 a, PolicySpecR27 b, StatsR27.SplitMix r, int gen) {
        return subtree(a,b,r,gen,null);
    }
    public static PolicySpecR27 subtree(PolicySpecR27 a, PolicySpecR27 b, StatsR27.SplitMix r, int gen, EvalContextR27 ctx) {
        if(a.policyHash().equals(b.policyHash()))return null;
        FailureProfileR30 profile = ctx == null ? FailureProfileR30.missing(a) : ctx.failureProfile(a);
        FailureProfileR30 donorProfile = ctx == null ? FailureProfileR30.missing(b) : ctx.failureProfile(b);
        List<PolicyAstR27.Node> na = PolicyAstR27.nodes(a.ast), nb = PolicyAstR27.nodes(b.ast);
        List<Integer> targets = profile.prioritize(na,MutationOpsR27.indices(na,n -> !"c".equals(n.op)));
        if(targets.isEmpty())return null;
        for (int attempt = 0; attempt < 8; attempt++) {
            int i = targets.get(r.nextInt(targets.size())); PolicyAstR27.Node donor = nb.get(r.nextInt(nb.size()));
            if(i==0 || donor.equals(na.get(i))) continue;
            PolicyAstR27.Type want, got;
            try { want = PolicyAstR27.type(na.get(i)); got = PolicyAstR27.type(donor); } catch (IllegalArgumentException e) { continue; }
            if (want != got && want != PolicyAstR27.Type.SCORE && got != PolicyAstR27.Type.SCORE) continue;
            PolicySpecR27 child = a.withAst(PolicyAstR27.replace(a.ast, i, donor), meta(a, b, "X_SUBTREE", r, gen, "子树交叉：A的第" + i + "节点换成B的子树；" + profile.reason() + "；donor_" + donorProfile.reason()));
            if (validCrossR23(a,b,child,false)) return child;
        }
        return null;
    }

    public static PolicySpecR27 input(PolicySpecR27 a, PolicySpecR27 b, StatsR27.SplitMix r, int gen) {
        return input(a,b,r,gen,null);
    }
    public static PolicySpecR27 input(PolicySpecR27 a, PolicySpecR27 b, StatsR27.SplitMix r, int gen, EvalContextR27 ctx) {
        if(a.policyHash().equals(b.policyHash()))return null;
        FailureProfileR30 profile = ctx == null ? FailureProfileR30.missing(a) : ctx.failureProfile(a);
        FailureProfileR30 donorProfile = ctx == null ? FailureProfileR30.missing(b) : ctx.failureProfile(b);
        List<PolicyAstR27.Node> leavesB = new ArrayList<>();
        for (PolicyAstR27.Node n : PolicyAstR27.nodes(b.ast)) if (n.leaf() && !n.op.equals("c") && n.ints.length > 0) leavesB.add(n);
        PolicyAstR27.Node ast = a.ast; List<PolicyAstR27.Node> na = PolicyAstR27.nodes(ast);
        List<Integer> targets = profile.prioritize(na,MutationOpsR27.indices(na,n -> n.leaf() && !"c".equals(n.op)));
        for (int i : targets) {
            PolicyAstR27.Node n = na.get(i);
            if (!n.leaf() || n.op.equals("c")) continue;
            for (PolicyAstR27.Node m : leavesB) {
                if (!m.op.equals(n.op) || Arrays.equals(m.ints,n.ints))continue;
                PolicyAstR27.Node edit=PolicyAstR27.replace(ast,i,m);
                PolicySpecR27 child=new PolicySpecR27(edit,b.position,a.rule,a.program,a.threshold,a.rate,a.temperature,
                        a.fitTemperature,a.lr,a.forget,meta(a,b,"X_INPUT",r,gen,
                        "X_INPUT index="+i+" "+profile.reason()+" donor_"+donorProfile.reason()));
                if(validCrossR23(a,b,child,true))return child;
            }
        }
        return null;
    }
    static boolean validCrossR23(PolicySpecR27 a,PolicySpecR27 b,PolicySpecR27 child,boolean input){
        if((!input&&!BirthGateR27.fitsR24(child.ast,BirthGateR27.MAX_DEPTH))||!FailureProfileR30.legal(child))return false;
        if(child.ast.equals(a.ast)||child.ast.equals(b.ast))return false;
        if(!StructureGeneratorRegistryR30.usableR23(child.ast))return false;
        return input ? StructureGeneratorRegistryR30.preservedR23(a.ast,child.ast)
                     : StructureGeneratorRegistryR30.orderedEditsR24(a.ast,child.ast);
    }

    static PolicySpecR27.Meta meta(PolicySpecR27 a, PolicySpecR27 b, String op, StatsR27.SplitMix r, int gen, String reason) {
        return new PolicySpecR27.Meta(a.meta == null ? "I09" : a.meta.idea, op, Arrays.asList(a.policyHash(), b.policyHash()), gen, r.state, reason);
    }
}
