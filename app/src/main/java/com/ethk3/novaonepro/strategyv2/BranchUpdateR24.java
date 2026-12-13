package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** One parent readout and its own causal online state. Each evaluation starts at row zero,
 * including when the consumer asks only for the last row. No state is shared across peers,
 * label permutations, replays, or a resumed history. */
final class BranchUpdateR24 {
    private BranchUpdateR24() {}

    static Node branch(PolicySpecR27 s, double temperature, boolean learn) {
        return op("adapt", s.ast, constant(temperature), constant(learn ? s.lr : 0),
                constant(learn ? s.forget : 0));
    }

    static boolean present(Node n) {
        if ("adapt".equals(n.op)) return true;
        for (Node child : n.kids) if (present(child)) return true;
        return false;
    }

    // A branch on its own, disabled learners and wrappers are useful for an ablation
    // but are never eligible registrations. The outer readout has no third updater.
    static boolean complete(PolicySpecR27 s) {
        Node graph = s.ast;
        if (graph.kids.length != 2 || !Arrays.asList("min", "max", "mul", "sub").contains(graph.op) ||
                s.fitTemperature || s.temperature != 1 || s.lr != 0 || s.forget != 0 ||
                s.rule == PolicySpecR27.Rule.RANDOM || s.meta == null ||
                !"F_STACK".equals(s.meta.operator) || s.meta.parents.size() != 2 ||
                s.meta.parents.get(0) == null || s.meta.parents.get(1) == null ||
                s.meta.parents.get(0).equals(s.meta.parents.get(1))) return false;
        for (Node branch : graph.kids) {
            if (!"adapt".equals(branch.op) || validate(branch) != null ||
                    !(branch.kids[2].param > 0)) return false;
        }
        return !graph.kids[0].kids[0].equals(graph.kids[1].kids[0]);
    }

    static String validate(Node n) {
        if (n.kids.length != 4) return "TYPE:ADAPT_ARITY";
        for (int i = 1; i < 4; i++) {
            Node x = n.kids[i];
            if (!"c".equals(x.op) || x.ints.length != 0 || x.kids.length != 0 ||
                    !Double.isFinite(x.param)) return "TYPE:ADAPT_LITERAL";
        }
        double tau = n.kids[1].param, lr = n.kids[2].param, forget = n.kids[3].param;
        if (tau < .05 || tau > 20 || lr < 0 || lr > .5 || forget < 0 || forget > .5
                || (lr == 0 && forget != 0)) return "RANGE:ADAPT_READOUT";
        boolean input = false;
        for (Node x : nodes(n.kids[0])) {
            if ("adapt".equals(x.op) || "randu".equals(x.op) ||
                    x.op.startsWith("set_intersection")) return "TYPE:ADAPT_SOURCE";
            if (x.leaf() && !"c".equals(x.op)) input = true;
        }
        return input ? null : "TYPE:ADAPT_NO_DATA";
    }

    static void evaluate(Node n, ScoreInputR31 input, double[] out, ReplayDatasetR27 data,
                         int position, int[][] labels, int to) {
        String invalid = validate(n);
        if (invalid != null) throw new IllegalArgumentException(invalid);
        if (to < 0 || to > data.size() || !pos(position)) throw new IllegalArgumentException("ADAPT_SCOPE");
        double tau = n.kids[1].param, lr = n.kids[2].param, forget = n.kids[3].param;
        double[] z = new double[10], bias = new double[10], p = new double[10];
        Arrays.fill(out, Double.NaN);
        for (int t = 0; t < to; t++) {
            if ((t & 31) == 0) CooperativeContinuationR26.poll();
            if (data.causal.reset(t)) Arrays.fill(bias, 0);
            if (!data.causal.label(t) || !ReplayEvaluatorR27.standardizeScopedR31(input, t, z)) continue;
            ReplayEvaluatorR27.softmax(z, tau, bias, p);
            System.arraycopy(p, 0, out, t * 10, 10);
            // No target, including the last prediction, is needed to emit its own row.
            if (lr == 0 || t + 1 == to || data.causal.placeholder(t)) continue;
            if (labels == null || t >= labels.length || labels[t] == null ||
                    labels[t].length < position || !pos(labels[t][position - 1]))
                throw new IllegalArgumentException("ADAPT_MISSING_LABEL@" + t);
            ReplayEvaluatorR27.updateR24(bias, lr, forget, labels[t][position - 1] - 1, p);
        }
    }
}
