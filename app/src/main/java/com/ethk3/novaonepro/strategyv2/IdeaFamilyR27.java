package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** R27-023 idea family ("思路族", docs/04 4.3): a generator, a family-specific mutation and a leaf prior.
 * Implementations are the IdeaI00…IdeaI13 classes in this package (kept flat so the host protocol compile, which
 * compiles strategyv2/*.java, keeps working). */
public interface IdeaFamilyR27 {
    String id();
    String nameZh();
    String coreIdea();
    PolicySpecR27 generate(StatsR27.SplitMix rng, Context ctx);
    /** Main-pool proposal boundary: generators must return complete contracts with their own provenance. */
    default PolicySpecR27 propose(StatsR27.SplitMix rng, Context ctx) {
        if(ctx!=null&&ctx.research!=null)ctx.research.begin();
        PolicySpecR27 spec = generate(rng, ctx);
        // An unfunded or unsupported whole-board proposal has no executable.
        // Keep its slot and rejection reason for the ordinary birth gate.
        // No annotation, replacement formula or null-policy registration.
        if(spec==null&&ctx!=null&&ctx.board!=null&&(this instanceof IdeaI01FrequencyReversionR27
                ||this instanceof IdeaI02GapCycleR27||this instanceof IdeaI03TransitionChainR27
                ||this instanceof IdeaI04CrossPositionR27||this instanceof IdeaI05PermutationConsistencyR27
                ||this instanceof IdeaI06RegimeSwitchR27||this instanceof IdeaI07FragmentRetrievalR27
                ||this instanceof IdeaI08NeuralRepresentationR27||this instanceof IdeaI09SymbolicFormulaR27
                ||this instanceof IdeaI10FailureRepairR27||this instanceof IdeaI11ComplementaryEnsembleR27
                ||this instanceof IdeaI12LegacyAssetR27||this instanceof IdeaI13SelectorOnlyR27
                ||this instanceof SetIntersectionPolicyR30||this instanceof StructureGeneratorRegistryR30.Generator))return null;
        // Register the correct clock at birth only. An existing parent,
        // a directed repair and an imported receipt keep their own rule.
        if(spec!=null&&spec.meta!=null&&spec.rule==PolicySpecR27.Rule.QUANTILE
                &&spec.meta.parents.isEmpty()&&"GENERATE".equals(spec.meta.operator)
                &&ctx!=null&&ctx.scoreClock())spec=ScoreCalendarR24.register(spec);
        if(ctx!=null&&ctx.research!=null)spec=ctx.research.annotate(spec);
        List<String> violations;
        try { violations = PolicyContractR30.violations(spec); }
        catch (RuntimeException malformed) { throw new IllegalStateException("R30_GENERATOR_CONTRACT:" + id() + ":MALFORMED_PROGRAM", malformed); }
        if (!violations.isEmpty()) throw new IllegalStateException("R30_GENERATOR_CONTRACT:" + id() + ":" + violations);
        PolicySpecR27.Meta m = spec.meta;
        String idea=(this instanceof SetIntersectionPolicyR30||this instanceof StructureGeneratorRegistryR30.Generator)&&BoardProgramR24.root(spec)
                ?BoardGeometryR24.describe(BoardPreferenceR24.base(spec.ast)):coreIdea();
        return spec.withMeta(new PolicySpecR27.Meta(m.idea, m.operator, m.parents, m.generation, m.seed, m.reason + "；" + id() + "：" + idea));
    }
    /** Family-specific mutation; may return null to defer to the generic operators. */
    PolicySpecR27 mutate(PolicySpecR27 parent, StatsR27.SplitMix rng, Context ctx);

    /** Everything a generator may read. All of it is derived from H_TRAIN/H_SELECT only. */
    final class Context {
        public int generation, maxDepth = BirthGateR27.MAX_DEPTH;
        public double championActRate = 0.15;
        public PolicySpecR27 champion;
        /** Champion's H_SELECT failure cluster (I10), e.g. "REGIME_LOW". */
        public String failureCluster = "";
        private EvalContextR27 measured;
        private boolean delayed;
        boolean scoreClock(){
            if(evaluation==null)return false;
            if(measured!=evaluation){
                delayed=ScoreCalendarR24.delayedTrain(evaluation);
                measured=evaluation;
            }
            return delayed;
        }
        public List<PolicySpecR27> archive = Collections.emptyList();
        // Only proposals. A fitted pair must go through the actual comparison
        // schedule, never inherit an archive member's qualification.
        final List<List<String>> nominatedR24 = new java.util.ArrayList<>();
        /** Legacy seeds exported by LegacyPolicyExportR27 (I12). */
        public List<PolicySpecR27> legacySeeds = Collections.emptyList();
        /** Atom-state weight per leaf kind (USEFUL ×2, HARMFUL ×0.25; docs/07 7.1). */
        AtomSamplingR24 sampling;
        IntersectionSupportR24 intersectionSupport;
        public java.util.Map<String, Double> leafWeight = new java.util.HashMap<>();
        /** Derived atoms / molecules usable as leaves (docs/07 7.1-3, 7.2). */
        public List<PolicyAstR27.Node> derivedLeaves = Collections.emptyList();
        /** Current dataset's role-checked evaluator; selectors and repair profiles use H_TRAIN/H_SELECT only. */
        public EvalContextR27 evaluation;
        CouplingGrowthR24 couplings;
        BoardGrowthR24 board;
        boolean compareOriginalR24;
        public ResearchContextR30R1 research;
    }

    static PolicySpecR27.Meta meta(String idea, String op, int gen, long seed, String reason, String... parents) {
        return new PolicySpecR27.Meta(idea, op, Arrays.asList(parents), gen, seed, reason);
    }

    /** Typed random program construction (ramped half-and-half) used by all generators. */
    final class Grow {
        private Grow() {}
        static final String[] UNARY = {"neg", "abs", "sigmoid", "tanh", "rank", "zscore", "lagdiff"};
        static final String[] BINARY = {"add", "sub", "mul", "max", "min"};

        public static int window(StatsR27.SplitMix r) { return FeatureCacheR27.WINDOWS[r.nextInt(5)]; }
        public static int pos(StatsR27.SplitMix r) { return 1 + r.nextInt(10); }

        /** Random leaf of the given kind with legal parameters; src defaults to the target position half the time. */
        public static PolicyAstR27.Node leaf(String kind, int tp, StatsR27.SplitMix r) {
            // Retain the original number of RNG draws. A cross-source
            // conditional draw genuinely leaves the target position.
            double choice=r.nextDouble();
            int src = choice<0.5 ? tp : pos(r);
            if("crosscond".equals(kind)&&tp>=1&&tp<=10&&src==tp){
                // Conditional on reverting to self, each half of this
                // uniform input is itself uniform. Map onto the other 9.
                int j=1+(int)(9.*(choice*2.-(choice>=.5?1.:0.)));
                src=j>=tp?j+1:j;
            }
            switch (kind) {
                case "freq": case "freqnb": case "meangap": case "oddeven": case "bigsmall": return PolicyAstR27.leaf(kind, src, window(r));
                case "fdecay": return PolicyAstR27.leaf(kind, src, FeatureCacheR27.HALF_LIVES[r.nextInt(3)]);
                case "model_surface": return PolicyAstR27.leaf(kind,tp);
                case "perm_route": case "renewal_odds": case "expert_share": case "regime_transport": case "slot_match": case "path_lift": case "route_mlp":
                case "gap": case "gaprank": case "crosscond": case "neighbor": return PolicyAstR27.leaf(kind, src);
                case "cross": return PolicyAstR27.leaf(kind, src, 1 + r.nextInt(3));
                case "regime": return PolicyAstR27.leaf(kind, window(r));
                case "knn": return PolicyAstR27.leaf(kind, 2 + r.nextInt(4), 10 + r.nextInt(41));
                case "family": return PolicyAstR27.leaf(kind, PolicyAstR27.FAMILY_LEAVES.get(r.nextInt(PolicyAstR27.FAMILY_LEAVES.size())));
                case "randu": return PolicyAstR27.leaf(kind, r.nextInt(1 << 20));
                default: return PolicyAstR27.leaf(kind);
            }
        }

        public static String pick(String[] kinds, Context ctx, StatsR27.SplitMix r) {
            double[] w = new double[kinds.length]; double s = 0;
            for (int i = 0; i < kinds.length; i++) { Double x = ctx == null ? null : ctx.leafWeight.get(kinds[i]); w[i] = x == null ? 1 : x; s += w[i]; }
            double sample=r.nextDouble(),u=sample*s;
            int selected=kinds.length-1;
            for (int i = 0; i < kinds.length; i++) { u -= w[i]; if (u <= 0) {selected=i;break;} }
            if(ctx!=null&&ctx.sampling!=null)ctx.sampling.draw(kinds,sample,selected);
            return kinds[selected];
        }

        // A final K3 intersection has an abstention state and the adaptive
        // pair has its own update path. Neither is a numeric feature.
        static boolean embeddable(PolicyAstR27.Node tree, int room) {
            if(tree==null || room<1 || tree.op.startsWith("set_intersection") || BranchUpdateR24.kind(tree.op))return false;
            for(PolicyAstR27.Node child:tree.kids)if(!embeddable(child,room-1))return false;
            return true;
        }
        static boolean scoreParent(PolicySpecR27 p,int levels) {
            return p!=null && !PolicyContractR30.controlOnly(p) && embeddable(p.ast,8-levels)
                    && FailureProfileR30.legal(p);
        }
        /** Grows a SCORE-typed tree over the given leaf kinds; every leaf is wrapped by zscore so sums are type-safe. */
        public static PolicyAstR27.Node tree(String[] kinds, int tp, int depth, boolean full, Context ctx, StatsR27.SplitMix r) {
            int room=ctx==null?BirthGateR27.MAX_DEPTH:Math.min(ctx.maxDepth,BirthGateR27.MAX_DEPTH);
            return grow(kinds,tp,depth,full,ctx,r,room);
        }
        static PolicyAstR27.Node grow(String[] kinds,int tp,int depth,boolean full,Context ctx,
                                      StatsR27.SplitMix r,int room){
            if (depth <= 1 || (!full && r.chance(0.3))) {
                if (ctx != null && !ctx.derivedLeaves.isEmpty() && r.chance(0.1)) {
                    var node=ctx.derivedLeaves.get(r.nextInt(ctx.derivedLeaves.size()));
                    if (embeddable(node,room) && BirthGateR27.fitsR24(node,room) && !BoardProgramR24.present(node) && PolicyAstR27.type(node)==PolicyAstR27.Type.SCORE) return node;
                }
                return PolicyAstR27.op("zscore", leaf(pick(kinds, ctx, r), tp, r));
            }
            double u = r.nextDouble();
            if (u < 0.25) return PolicyAstR27.op(UNARY[r.nextInt(UNARY.length)], grow(kinds,tp,depth-1,full,ctx,r,room-1));
            if (u < 0.75) return SourceBindingR24.join(BINARY[r.nextInt(BINARY.length)], grow(kinds,tp,depth-1,full,ctx,r,room-1), grow(kinds,tp,depth-1,full,ctx,r,room-1));
            if (u < 0.85) return PolicyAstR27.op("mix", round(r.nextDouble()), grow(kinds,tp,depth-1,full,ctx,r,room-1), grow(kinds,tp,depth-1,full,ctx,r,room-1));
            if (u < 0.92) return PolicyAstR27.op("ema", round(0.05 + 0.9 * r.nextDouble()), grow(kinds,tp,depth-1,full,ctx,r,room-1));
            return PolicyAstR27.op("mul", PolicyAstR27.constant(round(0.25 + 2 * r.nextDouble())), grow(kinds,tp,depth-1,full,ctx,r,room-1));
        }

        public static double round(double x) { return Math.round(x * 1000) / 1000.0; }

        public static PolicySpecR27 spec(PolicyAstR27.Node ast, int tp, StatsR27.SplitMix r, PolicySpecR27.Meta m) {
            boolean quantile = r.chance(0.75);
            double threshold = quantile ? 0 : round(0.01 + 0.12 * r.nextDouble()), rate = quantile ? round(0.05 + 0.25 * r.nextDouble()) : 0;
            return new PolicySpecR27(ast, tp, quantile ? PolicySpecR27.Rule.QUANTILE : PolicySpecR27.Rule.MARGIN, threshold, rate, 1.0, true, round(0.002 + 0.03 * r.nextDouble()), round(0.002 + 0.02 * r.nextDouble()), m);
        }

        /** Leaf-swap mutation restricted to the family's own kinds (family-specific operator). */
        public static PolicySpecR27 swapLeaf(PolicySpecR27 parent, String[] kinds, String idea, int gen, Context ctx, StatsR27.SplitMix r) {
            return MutationOpsR27.familyLeaf(parent,kinds,idea,gen,ctx,r);
        }
    }
}
