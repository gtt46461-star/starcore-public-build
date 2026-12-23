package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** R27-021 scoring program AST (docs/04 4.2). Immutable nodes, canonical S-expression text, vectorized
 * point-in-time evaluation over a whole replay dataset (one double[T*10] per node), and a small type system
 * (PROB / FLAG / RISK / SCORE / CONST) so that probabilities, indicators and risks are not silently mixed. */
public final class PolicyAstR27 {
    private PolicyAstR27() {}

    public enum Type { PROB, FLAG, RISK, SCORE, CONST }

    /** Leaf name -> {int-parameter count, result type}. */
    static final Map<String, Object[]> LEAVES = new HashMap<>();
    static final Map<String, Integer> ARITY = new HashMap<>();
    static {
        for(String name:MatrixProgramR24.SOURCES)LEAVES.put(name,new Object[]{2,Type.SCORE});
        for(String name:MatrixProgramR24.OPS)ARITY.put(name,2);
        for(String name:MatrixProgramR24.LAWS)ARITY.put(name,1);
        for(String name:BoardProgramR24.OPS)LEAVES.put(name,new Object[]{2,Type.PROB});
        LEAVES.put(BoardNeuralR24.OP,new Object[]{2,Type.PROB});
        LEAVES.put(BoardInnovationR24.OP,new Object[]{2,Type.PROB});
        LEAVES.put(BoardMotionTreeR24.OP,new Object[]{2,Type.PROB});
        LEAVES.put(BoardInteractionR24.OP,new Object[]{2,Type.PROB});
        LEAVES.put(BoardSpectrumR24.CYCLE,new Object[]{2,Type.PROB});
        LEAVES.put(BoardSpectrumR24.ORDER,new Object[]{2,Type.PROB});
        LEAVES.put(BoardCohortR24.OP,new Object[]{2,Type.PROB});
        LEAVES.put(BoardMotifR24.OP,new Object[]{2,Type.PROB});
        LEAVES.put(BoardContrastR24.OP,new Object[]{2,Type.PROB});
        LEAVES.put(BoardPreferenceR24.OP,new Object[]{3,Type.PROB});
        LEAVES.put(BoardBlendR24.OP,new Object[]{BoardBlendR24.WIDTH,Type.PROB});
        Object[][] leaves = {
            {"perm_route",1,Type.PROB},{"renewal_odds",1,Type.PROB},
            {"expert_share",1,Type.PROB},{"route_mlp",1,Type.PROB},
            {"regime_transport",1,Type.PROB},
            {ReceiptStreamR24.ROUTE,1,Type.PROB},{ReceiptStreamR24.NET,1,Type.PROB},
            {ReceiptStreamR24.MATCH,1,Type.PROB},{ReceiptStreamR24.PATH,1,Type.PROB},
            {ReceiptMatrixR24.TRANSITION,1,Type.PROB},{ReceiptMatrixR24.ORBIT,1,Type.PROB},
            {"slot_match",1,Type.PROB},{"path_lift",1,Type.PROB},
            {LagWordR24.SYMMETRIC,2,Type.PROB},{LagWordR24.ALTERNATING,2,Type.PROB},
            {TripleRuleR24.SLOT,2,Type.PROB},{TripleRuleR24.TURN,2,Type.PROB},
            {RelationCircuitR24.SWAP,2,Type.PROB},{RelationCircuitR24.CYCLE,2,Type.PROB},
            {OrthogonalPathR24.VOTE_ORDER,2,Type.PROB},{OrthogonalPathR24.VOTE_REWIRE,2,Type.PROB},{OrthogonalPathR24.VOTE_ORBIT,2,Type.PROB},
            {OrthogonalPathR24.ROW_ORDER,2,Type.PROB},{OrthogonalPathR24.ROW_REWIRE,2,Type.PROB},{OrthogonalPathR24.ROW_ORBIT,2,Type.PROB},
            {OrthogonalPathR24.ORDER,2,Type.PROB},{OrthogonalPathR24.REWIRE,2,Type.PROB},{OrthogonalPathR24.ORBIT,2,Type.PROB},
            {MotionWordR24.OUTER,2,Type.PROB},{MotionWordR24.INNER,2,Type.PROB},
            {SubsetTransportR24.PAIR,2,Type.PROB},{SubsetTransportR24.TRIPLE,2,Type.PROB},
            {OrbitSpectrumR24.MOMENTS,2,Type.PROB},{OrbitSpectrumR24.MOVING,2,Type.PROB},
            {OrbitSpectrumR24.KERNEL,2,Type.PROB},{OrbitSpectrumR24.TRANSPORT,2,Type.PROB},
            {"slot_word",2,Type.FLAG},{"slot_cycle",2,Type.PROB},
            {"freq", 2, Type.PROB}, {"fdecay", 2, Type.PROB}, {"freqnb", 2, Type.PROB}, {"gap", 1, Type.RISK}, {"gaprank", 1, Type.RISK},
            {"meangap", 2, Type.RISK}, {"trans1", 0, Type.PROB}, {"trans2", 0, Type.PROB}, {"cross", 2, Type.FLAG}, {"crosscond", 1, Type.PROB},
            {"repeat", 0, Type.FLAG}, {"neighbor", 1, Type.FLAG}, {"oddeven", 2, Type.PROB}, {"bigsmall", 2, Type.PROB}, {"sumbucket", 0, Type.PROB},
            {"regime", 1, Type.RISK}, {"knn", 2, Type.PROB}, {"family", 1, Type.PROB}, {"model_surface",1,Type.PROB}, {"set_intersection",2,Type.FLAG}, {"set_intersection_when_repeat",2,Type.FLAG}, {"randu", 1, Type.SCORE}};
        for (Object[] l : leaves) LEAVES.put((String) l[0], new Object[] {l[1], l[2]});
        for (String u : new String[] {"neg", "abs", "log1p", "sqrt", "sigmoid", "tanh", "rank", "zscore", "lagdiff"}) ARITY.put(u, 1);
        for (String b : new String[] {"add", "sub", "mul", "div", "max", "min"}) ARITY.put(b, 2);
        ARITY.put("softmax", 1); ARITY.put("ema", 1); ARITY.put("mix", 2); ARITY.put("if", 4); ARITY.put("adapt", 4);ARITY.put(BranchUpdateR24.STATE,4);
        ARITY.put(TrajectoryTreeR24.OFFSET,1);ARITY.put(TrajectoryTreeR24.ENCOUNTER,1);
        ARITY.put(DrawAlgebraR24.EVEN,1);ARITY.put(DrawAlgebraR24.ODD,1);
        ARITY.put(HankelScreenR24.POINT,2);ARITY.put(HankelScreenR24.PATH,2);
        ARITY.put(AllocationPolicyR24.PAIR,2);ARITY.put(AllocationPolicyR24.CYCLE,2);
        ARITY.put(FactorLawR24.RANK,2);ARITY.put(FactorLawR24.PATH,2);ARITY.put(FactorLawR24.TRIPLE,3);
        ARITY.put(RankSurfaceR24.JOINT,2);ARITY.put(RankSurfaceR24.AREA,2);ARITY.put(RankSurfaceR24.TENSOR,3);
        ARITY.put(ArrivalPathR24.PATH,1);ARITY.put(ArrivalPathR24.WINDOW,1);
        ARITY.put(ActionSetR24.COVER,4);ARITY.put(ActionSetR24.EXCHANGE,4);ARITY.put(ActionSetR24.INNOVATION,4);ARITY.put(ActionSetR24.PARTITION,4);ARITY.put(ActionSetR24.RESPONSE,4);ARITY.put(ActionSetR24.ASSIGN,4);ARITY.put(ActionSetR24.RELATION,4);ARITY.put(ActionSetR24.PAIRED,4);
        ARITY.put(SlateCreditR24.OP,9);
        ARITY.put(RankPartitionR24.OP,9);
        ARITY.put(RankTransportR24.TENSOR,9);ARITY.put(RankTransportR24.WALK,9);
        ARITY.put(FlowPolicyR24.TREE,6);ARITY.put(FlowPolicyR24.PROJECTION,6);
        ARITY.put(ClockExchangeR24.NAME,4);
        ARITY.put(RankResponseR24.OP,4);ARITY.put(RankResponseR24.TIME,4);ARITY.put(RankResponseR24.ORDER,4); ARITY.put(SwitchTreeR24.OP, 2); ARITY.put(BoundaryRankR24.OP, 2); ARITY.put(PairedClockR24.OP, 2); ARITY.put(OpportunityClockR24.OP, 2); ARITY.put(RankDestinationR24.OP,1); ARITY.put(EpisodeRankR24.OP, 1); ARITY.put(EpisodeRankR24.GUARDED, 1); ARITY.put(RankTableR24.OP, 2);
    }
    /** Operators that carry one real parameter (trainable constant). */
    static boolean hasParam(String op) { return ClockExchangeR24.kind(op) || op.equals("softmax") || op.equals("ema") || op.equals("mix") || op.equals("c"); }

    public static final class Node {
        public final String op; public final int[] ints; public final double param; public final Node[] kids; public final int modelPositions;
        public Node(String op, int[] ints, double param, Node... kids) { this.op = op; this.ints = ints == null ? new int[0] : ints.clone(); this.param = param; this.kids = kids == null ? new Node[0] : kids.clone(); int mask=BoardNeuralR24.encoded(op,this.ints)?BoardNeuralR24.ALL:op.equals("model_surface")&&this.ints.length==1&&pos(this.ints[0])?1<<(this.ints[0]-1):0;for(Node k:this.kids)mask|=k.modelPositions;modelPositions=mask; }
        public boolean leaf() { return LEAVES.containsKey(op) || op.equals("c"); }
        public int size() { int s = 1; for (Node k : kids) s += k.size(); return s; }
        public int depth() { int d = 0; for (Node k : kids) d = Math.max(d, k.depth()); return d + 1; }
        public int constants() { int s = hasParam(op) ? 1 : 0; for (Node k : kids) s += k.constants(); return s; }
        @Override public String toString() { StringBuilder b = new StringBuilder(); print(this, b); return b.toString(); }
        @Override public boolean equals(Object o) { return o instanceof Node && toString().equals(o.toString()); }
        @Override public int hashCode() { return toString().hashCode(); }
    }

    public static Node leaf(String name, int... ints) { return new Node(name, ints, 0); }
    public static Node constant(double v) { return new Node("c", null, v); }
    public static Node op(String op, Node... kids) { return new Node(op, null, 0, kids); }
    public static Node op(String op, double param, Node... kids) { return new Node(op, null, param, kids); }

    // ------------------------------------------------------------------ text
    static void print(Node n, StringBuilder b) {
        b.append('(').append(n.op);
        if (hasParam(n.op)) b.append(' ').append(num(n.param));
        for (int i : n.ints) b.append(' ').append(i);
        for (Node k : n.kids) { b.append(' '); print(k, b); }
        b.append(')');
    }
    /** Lossless decimal text: Double.toString round-trips exactly; never truncated (R27-021). */
    static String num(double v) { if (!Double.isFinite(v)) throw new IllegalArgumentException("R27_NONFINITE_CONSTANT"); return Double.toString(v); }

    /** R31-B07-C02: the import budget (64 KiB UTF-8, depth 64, 4096 nodes) is charged before each recursion, so a
     * deep or huge input is refused with a typed error instead of a StackOverflowError or OOM. The formal birth
     * limits stay in BirthGateR27 and are never widened by this import budget. */
    public static final int IMPORT_MAX_BYTES = 64 * 1024, IMPORT_MAX_DEPTH = 64, IMPORT_MAX_NODES = 4096;
    public static final class ParseBudget {
        final int maxBytes, maxDepth, maxNodes; int nodes;
        public ParseBudget(int maxBytes, int maxDepth, int maxNodes) {
            if (maxBytes < 1 || maxBytes > IMPORT_MAX_BYTES || maxDepth < 1 || maxDepth > IMPORT_MAX_DEPTH || maxNodes < 1 || maxNodes > IMPORT_MAX_NODES)
                throw new IllegalArgumentException("R31_AST_BUDGET_WIDER_THAN_IMPORT");
            this.maxBytes = maxBytes; this.maxDepth = maxDepth; this.maxNodes = maxNodes;
        }
        public static ParseBudget importBudget() { return new ParseBudget(IMPORT_MAX_BYTES, IMPORT_MAX_DEPTH, IMPORT_MAX_NODES); }
    }
    static int utf8Bytes(String s, int stopAfter) {
        int bytes = 0;
        for (int i = 0; i < s.length() && bytes <= stopAfter; i++) {
            char c = s.charAt(i);
            if (c < 0x80) bytes++; else if (c < 0x800) bytes += 2;
            else if (Character.isHighSurrogate(c) && i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) { bytes += 4; i++; }
            else bytes += 3;
        }
        return bytes;
    }
    public static Node parse(String text) { return parse(text, ParseBudget.importBudget()); }
    public static Node parse(String text, ParseBudget budget) {
        if (text == null || budget == null) throw new IllegalArgumentException("R31_AST_INPUT_REQUIRED");
        if (utf8Bytes(text, budget.maxBytes) > budget.maxBytes) throw new IllegalArgumentException("R31_AST_BYTES_EXCEEDED");
        int[] at = {0}; Node n = parse(text, at, budget, 1); skip(text, at);
        if (at[0] != text.length()) throw new IllegalArgumentException("R27_AST_TRAILING");
        return n;
    }
    private static double finiteParameter(String token) {
        double v;
        try { v = Double.parseDouble(token); } catch (NumberFormatException invalid) { throw new IllegalArgumentException("R27_AST_PARAMETER:" + token, invalid); }
        if (!Double.isFinite(v)) throw new IllegalArgumentException("R27_NONFINITE_CONSTANT");
        return v;
    }
    private static void skip(String s, int[] at) { while (at[0] < s.length() && Character.isWhitespace(s.charAt(at[0]))) at[0]++; }
    private static String token(String s, int[] at) {
        skip(s, at); int st = at[0];
        while (at[0] < s.length() && !Character.isWhitespace(s.charAt(at[0])) && s.charAt(at[0]) != '(' && s.charAt(at[0]) != ')') at[0]++;
        if (st == at[0]) throw new IllegalArgumentException("R27_AST_TOKEN@" + st);
        return s.substring(st, at[0]);
    }
    private static Node parse(String s, int[] at, ParseBudget budget, int depth) {
        if (depth > budget.maxDepth) throw new IllegalArgumentException("R31_AST_DEPTH_EXCEEDED");
        if (++budget.nodes > budget.maxNodes) throw new IllegalArgumentException("R31_AST_NODES_EXCEEDED");
        skip(s, at);
        if (at[0] >= s.length() || s.charAt(at[0]) != '(') throw new IllegalArgumentException("R27_AST_OPEN@" + at[0]);
        at[0]++;
        String op = token(s, at);
        if (!LEAVES.containsKey(op) && !ARITY.containsKey(op) && !op.equals("c")) throw new IllegalArgumentException("R27_AST_UNKNOWN_OP:" + op);
        double param = 0; List<Integer> ints = new ArrayList<>(); List<Node> kids = new ArrayList<>();
        if (hasParam(op)) param = finiteParameter(token(s, at));
        while (true) {
            skip(s, at);
            if (at[0] >= s.length()) throw new IllegalArgumentException("R27_AST_EOF");
            char c = s.charAt(at[0]);
            if (c == ')') { at[0]++; break; }
            if (c == '(') kids.add(parse(s, at, budget, depth + 1));
            else { String value = token(s, at); try { ints.add(Integer.parseInt(value)); } catch (NumberFormatException invalid) { throw new IllegalArgumentException("R27_AST_INT:" + value, invalid); } }
        }
        int[] iv = new int[ints.size()]; for (int i = 0; i < iv.length; i++) iv[i] = ints.get(i);
        return new Node(op, iv, param, kids.toArray(new Node[0]));
    }

    // ------------------------------------------------------------------ checks
    /** Static type. Throws IllegalArgumentException("TYPE:...") on an illegal combination. */
    public static Type type(Node n) {
        if(MatrixProgramR24.kind(n.op)){
            if(!MatrixProgramR24.valid(n))throw new IllegalArgumentException("TYPE:MATRIX_PROGRAM:"+n.op);
            return Type.PROB;
        }
        if (n.op.equals("c")) {
            if (n.kids.length != 0 || n.ints.length != 0 || !Double.isFinite(n.param)) {
                throw new IllegalArgumentException("TYPE:CONSTANT_SHAPE");
            }
            return Type.CONST;
        }
        Object[] lf = LEAVES.get(n.op);
        if (lf != null) { if (n.kids.length != 0 || n.ints.length != (Integer) lf[0]) throw new IllegalArgumentException("TYPE:LEAF_SHAPE:" + n.op); return (Type) lf[1]; }
        Integer arity = ARITY.get(n.op);
        if (arity == null || n.kids.length != arity || n.ints.length != 0 && !RankTransportR24.kind(n.op)) throw new IllegalArgumentException("TYPE:ARITY:" + n.op);
        Type[] k = new Type[n.kids.length];
        for (int i = 0; i < k.length; i++) k[i] = type(n.kids[i]);
        if(RankTransportR24.kind(n.op)){
            String error=RankTransportR24.validate(n);
            if(error!=null||k[0]==Type.CONST||k[1]==Type.CONST)
                throw new IllegalArgumentException(error==null?"TYPE:TRANSPORT_CONSTANT":error);
            return Type.PROB;
        }
        if(TrajectoryTreeR24.kind(n.op)){
            String problem=TrajectoryTreeR24.invalid(n);
            if(problem!=null)throw new IllegalArgumentException(problem);
            return Type.PROB;
        }
        if(DrawAlgebraR24.kind(n.op)){
            String problem=BondForecastR24.invalid(n);
            if(problem!=null)throw new IllegalArgumentException(problem);
            return Type.PROB;
        }
        if(RankSurfaceR24.kind(n.op)){
            String problem=RankSurfaceR24.invalid(n);
            if(problem!=null)throw new IllegalArgumentException(problem);
            return Type.PROB;
        }
        if(SlateCreditR24.OP.equals(n.op)||RankPartitionR24.OP.equals(n.op)){
            String problem=SlateCreditR24.invalid(n);
            if(problem!=null)throw new IllegalArgumentException("TYPE:"+problem);
            return Type.PROB;
        }
        if(ArrivalPathR24.kind(n.op)){
            String problem=ArrivalPathR24.invalid(n);
            if(problem!=null)throw new IllegalArgumentException(problem);
            return k[0];
        }
        switch (n.op) {
            case ActionSetR24.COVER:case ActionSetR24.EXCHANGE:case ActionSetR24.INNOVATION:case ActionSetR24.ASSIGN:case ActionSetR24.PAIRED:case ActionSetR24.RELATION:case ActionSetR24.RESPONSE:case ActionSetR24.PARTITION:{
                String problem=ActionSetR24.validate(n);
                if(problem!=null)throw new IllegalArgumentException(problem);
                if(k[0]==Type.CONST||k[1]==Type.CONST)throw new IllegalArgumentException("TYPE:ACTION_CONSTANT");
                return Type.PROB;
            }
            case RankTableR24.OP:
                if(k[0]==Type.CONST||k[1]==Type.CONST)
                    throw new IllegalArgumentException("TYPE:RANK_TABLE_CONSTANT");
                return Type.PROB;
            case FlowPolicyR24.TREE:case FlowPolicyR24.PROJECTION:{
                String problem=FlowPolicyR24.validate(n);
                if(problem!=null)throw new IllegalArgumentException(problem);
                return Type.PROB;
            }
            case RankResponseR24.OP:case RankResponseR24.TIME:case RankResponseR24.ORDER:{
                String problem=RankResponseR24.validate(n);
                if(problem!=null)throw new IllegalArgumentException(problem);
                return Type.PROB;
            }
            case ClockExchangeR24.NAME:{
                String problem=ClockExchangeR24.validate(n);
                if(problem!=null||k[0]==Type.CONST)throw new IllegalArgumentException(problem==null?"TYPE:EXCHANGE_CONSTANT":problem);
                return Type.PROB;
            }
            case RankDestinationR24.OP:
            case EpisodeRankR24.GUARDED:
            case EpisodeRankR24.OP:
                if(k[0]==Type.CONST)throw new IllegalArgumentException("TYPE:EPISODE_CONSTANT");
                return Type.PROB;
            case OpportunityClockR24.OP:
            case PairedClockR24.OP:
            case BoundaryRankR24.OP:
                if(k[0]==Type.CONST||k[1]==Type.CONST)
                    throw new IllegalArgumentException("TYPE:BOUNDARY_CONSTANT");
                return Type.PROB;
            case SwitchTreeR24.OP:
                if(k[0]==Type.CONST||k[1]==Type.CONST)
                    throw new IllegalArgumentException("TYPE:SWITCH_TREE_CONSTANT");
                return Type.PROB;
            case "add": case "sub": {
                if (k[0] == Type.CONST) return k[1]; if (k[1] == Type.CONST) return k[0];
                if (k[0] == Type.SCORE || k[1] == Type.SCORE) return Type.SCORE;
                if (k[0] != k[1]) throw new IllegalArgumentException("TYPE:MIXED_" + k[0] + "_" + k[1] + "_IN_" + n.op);
                return k[0];
            }
            case "mix": if (k[0] != k[1] && k[0] != Type.SCORE && k[1] != Type.SCORE) throw new IllegalArgumentException("TYPE:MIX_" + k[0] + "_" + k[1]); return k[0] == k[1] ? k[0] : Type.SCORE;
            case "if": if (k[2] != k[3] && k[2] != Type.SCORE && k[3] != Type.SCORE) throw new IllegalArgumentException("TYPE:IF_BRANCH_" + k[2] + "_" + k[3]); return k[2] == k[3] ? k[2] : Type.SCORE;
            case BranchUpdateR24.STATE:case "adapt": {
                String invalid = BranchUpdateR24.validate(n);
                if (invalid != null) throw new IllegalArgumentException(invalid);
                return Type.PROB;
            }
            case "softmax": if (k[0] == Type.CONST) throw new IllegalArgumentException("TYPE:SOFTMAX_CONST"); return Type.PROB;
            case "log1p": case "sqrt": if (k[0] == Type.SCORE) throw new IllegalArgumentException("TYPE:" + n.op + "_NEEDS_NONNEGATIVE"); return Type.SCORE;
            default: return Type.SCORE;
        }
    }

    /** Parameter ranges (RANGE) and causality (CAUSAL). Returns null when legal, else "RANGE:..."/"CAUSAL:...". */
    public static String rangeAndCausality(Node n) {
        if(BoardProgramR24.kind(n.op))return BoardProgramR24.valid(n)?null:"RANGE:BOARD_WORD";
        if(MatrixProgramR24.kind(n.op))return MatrixProgramR24.valid(n)?null:"RANGE:MATRIX_PROGRAM:"+n.op;
        if(RankTransportR24.kind(n.op)){
            String error=RankTransportR24.validate(n);
            if(error!=null)return error;
        }
        if (hasParam(n.op) && (!Double.isFinite(n.param) || Math.abs(n.param) > 1000)) return "RANGE:PARAM:" + n.op;
        switch (n.op) {
            case "set_intersection_when_repeat": case "set_intersection": if(!window(n.ints[0])||!window(n.ints[1])||n.ints[0]>=n.ints[1])return "RANGE:SET_SOURCE_WINDOWS";break;
            case TrajectoryTreeR24.OFFSET:case TrajectoryTreeR24.ENCOUNTER:{
                String problem=TrajectoryTreeR24.invalid(n);
                if(problem!=null)return problem;
                break;
            }
            case DrawAlgebraR24.EVEN:case DrawAlgebraR24.ODD:{
                String problem=BondForecastR24.invalid(n);
                if(problem!=null)return problem;
                break;
            }
            case HankelScreenR24.POINT:case HankelScreenR24.PATH:
            case AllocationPolicyR24.PAIR:case AllocationPolicyR24.CYCLE:
            case FactorLawR24.RANK:case FactorLawR24.PATH:case FactorLawR24.TRIPLE:
            case RankSurfaceR24.JOINT:case RankSurfaceR24.AREA:case RankSurfaceR24.TENSOR:{
                String problem=RankSurfaceR24.invalid(n);
                if(problem!=null)return problem;
                break;
            }
            case RankPartitionR24.OP:case SlateCreditR24.OP:{
                String problem=SlateCreditR24.invalid(n);
                if(problem!=null)return problem;
                break;
            }
            case ArrivalPathR24.PATH:case ArrivalPathR24.WINDOW:{
                String problem=ArrivalPathR24.invalid(n);
                if(problem!=null)return problem;
                break;
            }
            case FlowPolicyR24.TREE:case FlowPolicyR24.PROJECTION:{
                String problem=FlowPolicyR24.validate(n);
                if(problem!=null)return problem;
                break;
            }
            case RankResponseR24.OP:case RankResponseR24.TIME:case RankResponseR24.ORDER:{
                String problem=RankResponseR24.validate(n);
                if(problem!=null)return problem;
                break;
            }
            case ClockExchangeR24.NAME:{
                String problem=ClockExchangeR24.validate(n);
                if(problem!=null)return problem;
                break;
            }
            case BranchUpdateR24.STATE:case "adapt": {
                String invalid = BranchUpdateR24.validate(n);
                if (invalid != null) return invalid;
                break;
            }
            case ActionSetR24.COVER:case ActionSetR24.EXCHANGE:case ActionSetR24.INNOVATION:case ActionSetR24.ASSIGN:case ActionSetR24.PAIRED:case ActionSetR24.RELATION:case ActionSetR24.RESPONSE:case ActionSetR24.PARTITION:{
                String problem=ActionSetR24.validate(n);
                if(problem!=null)return problem;
                break;
            }
            case "softmax": if (n.param < 0.05 || n.param > 20) return "RANGE:TEMPERATURE"; break;
            case "ema": case "mix": if (n.param < 0 || n.param > 1) return "RANGE:ALPHA"; break;
            case "freq": case "freqnb": case "meangap": case "oddeven": case "bigsmall": if (!pos(n.ints[0]) || !window(n.ints[1])) return "RANGE:" + n.op; break;
            case "fdecay": if (!pos(n.ints[0]) || Arrays.binarySearch(FeatureCacheR27.HALF_LIVES, n.ints[1]) < 0) return "RANGE:fdecay"; break;
            case ReceiptStreamR24.ROUTE:case ReceiptStreamR24.NET:case ReceiptStreamR24.MATCH:case ReceiptStreamR24.PATH:
            case "perm_route": case "renewal_odds": case "expert_share": case "regime_transport": case "slot_match": case "path_lift": case "route_mlp":
            case ReceiptMatrixR24.TRANSITION: case ReceiptMatrixR24.ORBIT:
            case "model_surface": case "gap": case "gaprank": case "crosscond": case "neighbor": if (!pos(n.ints[0])) return "RANGE:" + n.op; break;
            case SubsetTransportR24.PAIR:case SubsetTransportR24.TRIPLE:
                if(!SubsetTransportR24.valid(n))return "RANGE:"+n.op;
                break;
            case OrbitSpectrumR24.MOMENTS:case OrbitSpectrumR24.MOVING:
            case OrbitSpectrumR24.KERNEL:case OrbitSpectrumR24.TRANSPORT:
                if(!OrbitSpectrumR24.valid(n))return "RANGE:"+n.op;
                break;
            case RelationCircuitR24.SWAP:case RelationCircuitR24.CYCLE:
                if(!RelationCircuitR24.valid(n))return "RANGE:"+n.op;
                break;
            case LagWordR24.SYMMETRIC:case LagWordR24.ALTERNATING:
                if(!LagWordR24.valid(n))return "RANGE:"+n.op;
                break;
            case TripleRuleR24.SLOT:case TripleRuleR24.TURN:
                if(!TripleRuleR24.valid(n))return "RANGE:"+n.op;
                break;
            case OrthogonalPathR24.ORDER:case OrthogonalPathR24.REWIRE:case OrthogonalPathR24.ORBIT:
            case OrthogonalPathR24.VOTE_ORDER:case OrthogonalPathR24.VOTE_REWIRE:case OrthogonalPathR24.VOTE_ORBIT:
            case OrthogonalPathR24.ROW_ORDER:case OrthogonalPathR24.ROW_REWIRE:case OrthogonalPathR24.ROW_ORBIT:
                if(!OrthogonalPathR24.legal(n))return "RANGE:"+n.op;
                break;
            case MotionWordR24.INNER:case MotionWordR24.OUTER:
                if(!MotionWordR24.valid(n))return "RANGE:"+n.op;
                break;
            case "slot_word": case "slot_cycle":
                if (!PermutationWordR24.valid(n.op, n.ints[0], n.ints[1])) return "RANGE:" + n.op;
                break;
            case "cross": if (!pos(n.ints[0])) return "RANGE:cross"; if (n.ints[1] < 1) return "CAUSAL:LAG_" + n.ints[1]; if (n.ints[1] > 3) return "RANGE:LAG"; break;
            case "regime": if (!window(n.ints[0])) return "RANGE:regime"; break;
            case "knn": if (n.ints[0] < 2 || n.ints[0] > 6 || n.ints[1] < 5 || n.ints[1] > 60) return "RANGE:knn"; break;
            case "family": if (!FAMILY_LEAVES.contains(n.ints[0])) return "RANGE:family"; break;
            default: break;
        }
        for (Node k : n.kids) { String r = rangeAndCausality(k); if (r != null) return r; }
        return null;
    }
    static boolean pos(int p) { return p >= 1 && p <= 10; }
    static boolean window(int w) { return Arrays.binarySearch(FeatureCacheR27.WINDOWS, w) >= 0; }
    /** R26 families exposed as AST leaves (asLeaf). F01/F02/F09/F17 measured 2.4–7 ms per period on a PC (above the
     * 5 ms birth cost gate or the per-generation budget on a phone), so they stay in the R26 foundry, not in the AST. */
    public static final List<Integer> FAMILY_LEAVES = Collections.unmodifiableList(Arrays.asList(8, 11, 12, 20, 21));

    // ------------------------------------------------------------------ evaluation
    /** Vectorized PIT evaluation for target position tp: returns double[T*10] (NaN = unavailable). */
    public static double[] eval(Node n, FeatureCacheR27 f, int tp) {
        if(BoardProgramR24.kind(n.op)||!LEAVES.containsKey(n.op)||MatrixProgramR24.kind(n.op)||PermutationLearnerR24.scoped(n.op)
                ||PermutationWordR24.supports(n.op)||SubsetTransportR24.kind(n.op)||OrbitSpectrumR24.kind(n.op)||OrthogonalPathR24.accepts(n.op)||MotionWordR24.kind(n.op)||RelationCircuitR24.kind(n.op)||TripleRuleR24.kind(n.op)||LagWordR24.kind(n.op)){
            try(ScopedScoresR31 scores=evalScopedR31(n,f,tp)){
                return scores.copyForPublicCaller();
            }
        }
        double[] values=evalNode(n,f,tp);
        if(n.modelPositions!=0){if(LEAVES.containsKey(n.op))values=values.clone();f.maskMissingModelRows(values,n.modelPositions);}
        return values;
    }

    interface ScoreInputR31 {double at(int index);void copyRow(int row,double[] target);}
    /** Private evaluation values never escape as a mutable array. Only public compatibility copies do. */
    static final class ScopedScoresR31 implements AutoCloseable,ScoreInputR31 {
        private double[] values;private SharedFeatureStoreR31.Reader shared;private ScratchPoolR31 pool;private ScratchBlockR31 block;private boolean closed;
        ForecastWindowR24.Frame window;
        BoardFieldR24.Tape board;
        private ScopedScoresR31(double[] legacy){values=legacy;}
        private ScopedScoresR31(SharedFeatureStoreR31.Reader reader){shared=reader;}
        private ScopedScoresR31(ScratchPoolR31 pool,ScratchBlockR31 block){this.pool=pool;this.block=block;values=block.values;}
        public double at(int index){open();return shared==null?values[index]:shared.doubleAt(index);}
        public void copyRow(int row, double[] target) {
            copyRange(row * 10, target, 0, 10);
        }
        private void copyRange(int from, double[] target, int to, int count) {
            open();
            if (shared == null) System.arraycopy(values, from, target, to, count);
            else shared.copyRangeTo(from, target, to, count);
        }
        private void open(){if(closed)throw new IllegalStateException("R31_SCORE_READER_CLOSED");}
        void resumeMatrixR24(MatrixWarmR24.Draft draft,ReplayDatasetR27 data,ScoreInputR31 parent){
            open();
            if(pool==null||block==null||shared!=null)throw new IllegalStateException("R24_REQUIRES_PRIVATE_SCRATCH");
            draft.complete(data,values,parent);
            if(draft.paths!=null)window=draft.paths.forecast();
            if(draft.field!=null)board=draft.sites;
        }
        void resumeTransportR24(MatrixWarmR24.Draft draft,ReplayDatasetR27 data,ScoreInputR31 a,ScoreInputR31 b){
            open();
            if(pool==null||block==null||shared!=null||draft.joint==null||draft.done<=0
                    ||data.size()*10>values.length)throw new IllegalStateException("R24_TRANSPORT_RESUME");
            var cursor=draft.joint.cursor;
            cursor.resume(data,draft.done);
            System.arraycopy(draft.values,0,values,0,draft.done*10);
            Arrays.fill(values,draft.done*10,values.length,Double.NaN);
            for(int t=draft.done;t<data.size();t++){
                if((t&7)==0)CooperativeContinuationR26.poll();
                cursor.step(t,data.draws,a,b,values);
            }
            window=cursor.decision();
        }
        double[] copyForPublicCaller(){open();double[] copy=new double[shared==null?values.length:shared.length()];if(shared==null)System.arraycopy(values,0,copy,0,copy.length);else shared.copyTo(copy,0);return copy;}
        static ScopedScoresR31 legacy(double[] values){return new ScopedScoresR31(values);}
        @Override public void close(){if(!closed){closed=true;values=null;if(shared!=null){shared.close();shared=null;}if(pool!=null){pool.release(block);pool=null;block=null;}}}
    }
    private static final class ScratchBlockR31 {final double[] values;final MemoryBudgetR31.Lease lease;final SharedFeatureStoreR31.PrivateWorkingR31 shared;final long bytes;boolean busy=true;ScratchBlockR31(double[] values,MemoryBudgetR31.Lease lease,SharedFeatureStoreR31.PrivateWorkingR31 shared,long bytes){this.values=values;this.lease=lease;this.shared=shared;this.bytes=bytes;}void close(){if(shared!=null)shared.close();else lease.close();}}
    /** Each busy block has exactly one scope. Idle blocks are reconstructible and pressure-trimmable. */
    static final class ScratchPoolR31 implements AutoCloseable {
        private final MemoryBudgetR31 memory;private final SharedFeatureStoreR31 shared;private final int length;private final long capacity;private final java.util.List<ScratchBlockR31> blocks=new java.util.ArrayList<>();private long bytes,pending,allocations,reuses;private boolean closed;
        ScratchPoolR31(MemoryBudgetR31 memory,int length){this(memory,length,null);}
        ScratchPoolR31(MemoryBudgetR31 memory,int length,SharedFeatureStoreR31 shared){this.memory=memory;this.shared=shared;this.length=length;capacity=Math.max(128,Math.min(16L<<20,memory.heapLimitR24()/32));}
        ScopedScoresR31 borrow(){return borrow(false);}
        ScopedScoresR31 borrow(boolean critical){
            CooperativeContinuationR26.poll();long needed=128L+8L*length;
            synchronized(this){if(closed)throw new java.util.concurrent.CancellationException("R31_AST_SCRATCH_CLOSED");for(ScratchBlockR31 b:blocks)if(!b.busy){b.busy=true;reuses++;return new ScopedScoresR31(this,b);}if(needed>capacity-bytes-pending)throw new MemoryBudgetR31.CapacityWait(MemoryBudgetR31.WaitReason.DECLARED_CAPACITY);pending+=needed;}
            MemoryBudgetR31.Lease lease=null;SharedFeatureStoreR31.PrivateWorkingR31 working=null;boolean adopted=false;
            try{double[] array;if(shared!=null){working=shared.borrowPrivateWorkingR31("ast-private-scratch",length,()->Thread.currentThread().isInterrupted(),critical);array=working.exclusiveValuesR31();}else{MemoryBudgetR31.Admission admission=memory.tryAcquire("ast-private-scratch",critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.FEATURE_CACHE,needed,()->Thread.currentThread().isInterrupted());if(!admission.acquired())throw new MemoryBudgetR31.CapacityWait(admission.reason);lease=admission.lease;array=new double[length];lease.allocatedPrimitiveArrayR31(array);lease.closeWhenPrivateBackingCollectedR31(array);}ScratchBlockR31 block=new ScratchBlockR31(array,lease,working,needed);
                synchronized(this){if(closed)throw new java.util.concurrent.CancellationException("R31_AST_SCRATCH_CLOSED");blocks.add(block);bytes+=needed;if(working==null||working.allocatedBackingR31())allocations++;else reuses++;adopted=true;return new ScopedScoresR31(this,block);}
            }finally{ synchronized(this){pending-=needed;}if(!adopted){if(working!=null)working.close();else if(lease!=null)lease.close();}}
        }
        synchronized void release(ScratchBlockR31 block){if(!block.busy)throw new IllegalStateException("R31_AST_SCRATCH_DOUBLE_RELEASE");block.busy=false;if(closed||block.shared!=null){blocks.remove(block);bytes-=block.bytes;block.close();}}
        synchronized void trimUnused(){java.util.Iterator<ScratchBlockR31> iterator=blocks.iterator();while(iterator.hasNext()){ScratchBlockR31 b=iterator.next();if(!b.busy){iterator.remove();bytes-=b.bytes;b.close();}}}
        synchronized Map<String,Object> snapshot(){Map<String,Object> out=new java.util.LinkedHashMap<>();int active=0;for(ScratchBlockR31 b:blocks)if(b.busy)active++;out.put("estimatedRetainedBytes",bytes);out.put("pendingAllocationBytes",pending);out.put("byteCapacity",capacity);out.put("blocks",blocks.size());out.put("busyBlocks",active);out.put("allocations",allocations);out.put("reuses",reuses);out.put("actualHeapReleasedBytes",null);return out;}
        @Override public synchronized void close(){closed=true;trimUnused();}
    }
    static ScopedScoresR31 evalScopedR31(Node n,FeatureCacheR27 f,int tp){
        return evalLabeledR24(n, f, tp, f.data.draws, f.data.size());
    }
    static ScopedScoresR31 freshDestinationR24(Node n,FeatureCacheR27 f,int tp,ScoreInputR31 parent){
        ReplayEvaluatorR27.checkEvolutionRangeR30(f.data.size());
        ScopedScoresR31 result=f.scratchPoolR31().borrow(true);
        boolean complete=false;
        try{
            RankDestinationR24.evaluate(n,f,tp,parent,f.data.draws,f.data.size(),result.values,true,false);
            complete=true;
            return result;
        }finally{if(!complete)result.close();}
    }
    static ScopedScoresR31 evalRealtimeScopedR31(Node n,FeatureCacheR27 f,int tp){return evalScopedR31(n,f,tp,true,f.data.draws,ReplayEvaluatorR27.allowedRowsR24(f.data.size()));}

    static ScopedScoresR31 transportColumn(EvalContextR27 c,int target,int source,int end,RegimeSwitchR24.Audit audit){
        if(c.labels!=c.data.draws||end<=0||end>c.split.trainTo||ReplayEvaluatorR27.allowedRowsR24(end)!=end)
            throw new IllegalArgumentException("R24_TRANSPORT_TRAIN_PREFIX");
        ScopedScoresR31 scores=c.cache.scratchPoolR31().borrow(false);
        boolean complete=false;
        try{
            c.cache.permutationIntoR24(RegimeSwitchR24.OP,target,source,c.labels,end,false,false,scores.values,audit);
            complete=true;
            return scores;
        }finally{if(!complete)scores.close();}
    }
    static ScopedScoresR31 evalLabeledR24(Node n, FeatureCacheR27 f, int tp, int[][] labels, int to) {
        return evalScopedR31(n, f, tp, false, labels, ReplayEvaluatorR27.allowedRowsR24(to));
    }

    private static ScopedScoresR31 evalScopedR31(Node n, FeatureCacheR27 f, int tp, boolean critical,
                                                  int[][] labels, int to) {
        return evalScopedR31(n,f,tp,critical,labels,to,false);
    }
    private static ScopedScoresR31 evalScopedR31(Node n,FeatureCacheR27 f,int tp,boolean critical,
                                                  int[][] labels,int to,boolean freezeUpdates) {
        CooperativeContinuationR26.poll();ScopedScoresR31 result=null;ScopedScoresR31[] k=new ScopedScoresR31[n.kids.length];boolean complete=false;
        try{
            if(BoardProgramR24.kind(n.op)){
                result=f.scratchPoolR31().borrow(critical);
                result.board=BoardFieldR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                complete=true;return result;
            }
            if(MatrixProgramR24.kind(n.op)){
                if(!MatrixProgramR24.valid(n))throw new IllegalArgumentException("TYPE:MATRIX_PROGRAM:"+n.op);
                result=f.scratchPoolR31().borrow(critical);
                MatrixPolicyR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                complete=true;return result;
            }
            if(LEAVES.containsKey(n.op)){
                int a=n.ints.length>0?n.ints[0]:0,b=n.ints.length>1?n.ints[1]:0;if(n.op.equals("regime")){b=a;a=0;}
                if(LagWordR24.kind(n.op)){
                    result=f.scratchPoolR31().borrow(critical);
                    LagPolicyR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                    complete=true;return result;
                }
                if(TripleRuleR24.kind(n.op)){
                    result=f.scratchPoolR31().borrow(critical);
                    TriplePolicyR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                    complete=true;return result;
                }
                if(RelationCircuitR24.kind(n.op)){
                    result=f.scratchPoolR31().borrow(critical);
                    CircuitPolicyR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                    complete=true;return result;
                }
                if(OrthogonalPathR24.accepts(n.op)){
                    result=f.scratchPoolR31().borrow(critical);
                    result.window=PathMarketR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                    complete=true;return result;
                }
                if(MotionWordR24.kind(n.op)){
                    result=f.scratchPoolR31().borrow(critical);
                    RemapPolicyR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                    complete=true;return result;
                }
                if(SubsetTransportR24.kind(n.op)){
                    result=f.scratchPoolR31().borrow(critical);
                    SubsetTransportR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                    complete=true;return result;
                }
                if(OrbitSpectrumR24.kind(n.op)){
                    result=f.scratchPoolR31().borrow(critical);
                    OrbitMemoryR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                    complete=true;return result;
                }
                if (PermutationWordR24.supports(n.op)) {
                    // A training prefix must never construct later frames, even when
                    // the full replay has already been evaluated by another caller.
                    result=f.scratchPoolR31().borrow(critical);
                    PermutationWordR24.fill(f.data,n.op,a,b,to,result.values);
                    complete=true;return result;
                }
                if(PermutationLearnerR24.scoped(n.op)){
                    // Never share learned tensors between a shuffled-label null,
                    // the training prefix, the development slice and a live read.
                    result=f.scratchPoolR31().borrow(critical);
                    f.permutationIntoR24(n.op,tp,a,labels,to,critical,freezeUpdates,result.values);
                    complete=true;return result;
                }
                if(n.op.equals("family")){result=f.scratchPoolR31().borrow(critical);f.familyIntoR31(tp,a,result.values,critical);complete=true;return result;}
                SharedFeatureStoreR31.Reader reader=f.acquireLeafR31(n.op,tp,a,b,critical);result=reader==null?ScopedScoresR31.legacy(f.leafWithPriorityR31(n.op,tp,a,b,critical)):new ScopedScoresR31(reader);
                if(n.modelPositions!=0){ScopedScoresR31 copy=f.scratchPoolR31().borrow(critical);System.arraycopy(result.values,0,copy.values,0,copy.values.length);result.close();result=copy;}
            }else{
                if(TrajectoryTreeR24.kind(n.op)){
                    result=f.scratchPoolR31().borrow(critical);
                    TrajectoryTreeR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                    complete=true;return result;
                }
                if(DrawAlgebraR24.kind(n.op)){
                    result=f.scratchPoolR31().borrow(critical);
                    BondForecastR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                    complete=true;return result;
                }
                if(RankSurfaceR24.kind(n.op)){
                    result=f.scratchPoolR31().borrow(critical);
                    try(var a=f.scratchPoolR31().borrow(critical);var b=f.scratchPoolR31().borrow(critical)){
                        RankSurfaceR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates,a.values,b.values);
                    }
                    complete=true;return result;
                }
                if(ArrivalPathR24.kind(n.op)){
                    result=f.scratchPoolR31().borrow(critical);
                    ArrivalPathR24.evaluate(n,f,tp,labels,to,result.values,critical,freezeUpdates);
                    complete=true;return result;
                }
                int inputs = (SlateCreditR24.OP.equals(n.op)||RankPartitionR24.OP.equals(n.op))?3:(RankTransportR24.kind(n.op)||ActionSetR24.kind(n.op))?2:(BranchUpdateR24.kind(n.op)||FlowPolicyR24.kind(n.op)||RankResponseR24.kind(n.op)||ClockExchangeR24.kind(n.op)) ? 1 : k.length;
                boolean freezeChild=freezeUpdates||n.op.equals("adapt")&&n.kids[2].param==0;
                for(int i=0;i<inputs;i++)k[i]=evalScopedR31(n.kids[i],f,tp,critical,labels,to,freezeChild);
                result = f.scratchPoolR31().borrow(critical);
                double[] scores = result.values;
                switch (n.op) {
                    case ActionSetR24.COVER:case ActionSetR24.EXCHANGE:case ActionSetR24.INNOVATION:case ActionSetR24.ASSIGN:case ActionSetR24.PAIRED:case ActionSetR24.RELATION:case ActionSetR24.RESPONSE:case ActionSetR24.PARTITION:
                        result.window=ActionSetR24.evaluate(n,f,tp,k[0],k[1],labels,to,scores,critical,freezeUpdates);
                        break;
                    case RankPartitionR24.OP:
                        RankPartitionR24.evaluate(n,f,tp,k,labels,to,scores,critical,
                                freezeUpdates?RankPartitionR24.Cut.FROZEN:RankPartitionR24.Cut.FULL,null);
                        break;
                    case SlateCreditR24.OP:
                        SlateCreditR24.evaluate(n,f,tp,k,labels,to,scores,critical,
                                freezeUpdates?SlateCreditR24.Cut.FROZEN:SlateCreditR24.Cut.FULL,null);
                        break;
                    case RankTableR24.OP:
                        RankTableR24.evaluate(f,tp,k[0],k[1],labels,to,scores,critical,freezeUpdates);
                        break;
                    case FlowPolicyR24.TREE:case FlowPolicyR24.PROJECTION:
                        FlowPolicyR24.evaluate(n,f,tp,k[0],labels,to,scores,critical,freezeUpdates);
                        break;
                    case RankTransportR24.TENSOR:case RankTransportR24.WALK:
                        RankTransportR24.evaluate(n,f,tp,k[0],k[1],labels,to,scores,critical,freezeUpdates);
                        break;
                    case RankResponseR24.OP:case RankResponseR24.TIME:case RankResponseR24.ORDER:
                        RankResponseR24.evaluate(n,f,tp,k[0],labels,to,scores,critical,freezeUpdates);
                        break;
                    case ClockExchangeR24.NAME:
                    case RankDestinationR24.OP:
                        RankDestinationR24.evaluate(n,f,tp,k[0],labels,to,scores,critical,freezeUpdates);
                        break;
                    case EpisodeRankR24.GUARDED:
                    case EpisodeRankR24.OP:
                        EpisodeRankR24.evaluate(f,tp,k[0],labels,to,scores,critical,freezeUpdates,
                                EpisodeRankR24.GUARDED.equals(n.op));
                        break;
                    case OpportunityClockR24.OP:
                    case PairedClockR24.OP:
                    case BoundaryRankR24.OP:
                        BoundaryRankR24.evaluate(f,tp,k[0],k[1],labels,to,scores,critical,freezeUpdates,
                                n.op);
                        break;
                    case SwitchTreeR24.OP:
                        SwitchTreeR24.evaluate(f,tp,k[0],k[1],labels,to,scores,critical,freezeUpdates);
                        break;
                    case BranchUpdateR24.STATE:case "adapt":
                        BranchUpdateR24.evaluate(n, k[0], scores, f.data, tp, labels, to);
                        break;
                    case "c":
                        Arrays.fill(scores, n.param);
                        break;
                    case "rank":
                        rowWiseScopedR31(k[0], scores, 0, 0);
                        break;
                    case "zscore":
                        rowWiseScopedR31(k[0], scores, 1, 0);
                        break;
                    case "softmax":
                        rowWiseScopedR31(k[0], scores, 2, n.param);
                        break;
                    case "lagdiff":
                        lagDifferences(k[0], f.data, scores);
                        break;
                    case "ema":
                        movingAverage(k[0], n.param, scores);
                        break;
                    default:
                        elementwise(n.op, n.param, k, scores);
                }
            }
            if(n.modelPositions!=0)f.maskMissingModelRows(result.values,n.modelPositions);complete=true;return result;
        }finally{for(ScopedScoresR31 child:k)if(child!=null)child.close();if(!complete&&result!=null)result.close();}
    }
    // Copy at most 16 periods per input while retaining the scoped reader for the complete expression.
    private static final int VECTOR_BLOCK = 160;

    private static void elementwise(String operation, double parameter, ScopedScoresR31[] inputs, double[] result) {
        Integer arity = ARITY.get(operation);
        if (arity == null || inputs.length != arity) throw new IllegalArgumentException("R27_AST_EVAL:" + operation);
        int width = Math.min(VECTOR_BLOCK, result.length);
        double[] right = inputs.length > 1 ? new double[width] : null;
        double[] whenTrue = inputs.length == 4 ? new double[width] : null;
        double[] whenFalse = inputs.length == 4 ? new double[width] : null;
        for (int start = 0; start < result.length; start += VECTOR_BLOCK) {
            CooperativeContinuationR26.poll();
            int count = Math.min(VECTOR_BLOCK, result.length - start);
            inputs[0].copyRange(start, result, start, count);
            if (right != null) inputs[1].copyRange(start, right, 0, count);
            if (whenTrue != null) {
                inputs[2].copyRange(start, whenTrue, 0, count);
                inputs[3].copyRange(start, whenFalse, 0, count);
            }
            switch (operation) {
                case "neg":
                    for (int i = 0; i < count; i++) result[start + i] = -result[start + i];
                    break;
                case "abs":
                    for (int i = 0; i < count; i++) result[start + i] = Math.abs(result[start + i]);
                    break;
                case "log1p":
                    for (int i = 0; i < count; i++) result[start + i] = Math.log1p(Math.abs(result[start + i]));
                    break;
                case "sqrt":
                    for (int i = 0; i < count; i++) result[start + i] = Math.sqrt(Math.abs(result[start + i]));
                    break;
                case "sigmoid":
                    for (int i = 0; i < count; i++) result[start + i] = 1 / (1 + Math.exp(-result[start + i]));
                    break;
                case "tanh":
                    for (int i = 0; i < count; i++) result[start + i] = Math.tanh(result[start + i]);
                    break;
                case "add":
                    for (int i = 0; i < count; i++) result[start + i] = result[start + i] + right[i];
                    break;
                case "sub":
                    for (int i = 0; i < count; i++) result[start + i] = result[start + i] - right[i];
                    break;
                case "mul":
                    for (int i = 0; i < count; i++) result[start + i] = result[start + i] * right[i];
                    break;
                case "div":
                    for (int i = 0; i < count; i++) result[start + i] = Math.abs(right[i]) < 1e-9 ? 0 : result[start + i] / right[i];
                    break;
                case "max":
                    for (int i = 0; i < count; i++) result[start + i] = Math.max(result[start + i], right[i]);
                    break;
                case "min":
                    for (int i = 0; i < count; i++) result[start + i] = Math.min(result[start + i], right[i]);
                    break;
                case "mix":
                    for (int i = 0; i < count; i++) result[start + i] = parameter * result[start + i] + (1 - parameter) * right[i];
                    break;
                case "if":
                    for (int i = 0; i < count; i++) result[start + i] = result[start + i] > right[i] ? whenTrue[i] : whenFalse[i];
                    break;
                default:
                    throw new IllegalArgumentException("R27_AST_EVAL:" + operation);
            }
        }
    }

    private static void lagDifferences(ScopedScoresR31 input, ReplayDatasetR27 data, double[] result) {
        double[] previous = new double[10];
        double[] current = new double[10];
        Arrays.fill(result, Double.NaN);
        for (int row = 0; row < data.size(); row++) {
            if ((row & 15) == 0) CooperativeContinuationR26.poll();
            input.copyRow(row, current);
            if (row > 0 && data.consecutive(row, 1)) {
                for (int digit = 0; digit < 10; digit++) {
                    result[row * 10 + digit] = current[digit] - previous[digit];
                }
            }
            double[] spare = previous;
            previous = current;
            current = spare;
        }
    }

    private static void movingAverage(ScopedScoresR31 input, double weight, double[] result) {
        double[] state = new double[10];
        double[] current = new double[10];
        boolean[] initialized = new boolean[10];
        for (int row = 0; row < result.length / 10; row++) {
            if ((row & 15) == 0) CooperativeContinuationR26.poll();
            input.copyRow(row, current);
            for (int digit = 0; digit < 10; digit++) {
                double value = current[digit];
                if (!Double.isNaN(value)) {
                    state[digit] = initialized[digit] ? weight * value + (1 - weight) * state[digit] : value;
                    initialized[digit] = true;
                }
                result[row * 10 + digit] = initialized[digit] ? state[digit] : Double.NaN;
            }
        }
    }

    static void zScoreRowR24(double[] x,double[] v,int o){
        double m=0,s=0;
        for(int j=0;j<10;j++)m+=x[j];
        m/=10;
        for(int j=0;j<10;j++)s+=(x[j]-m)*(x[j]-m);
        s=Math.sqrt(s/10);
        for(int j=0;j<10;j++)v[o+j]=s<1e-12?0:(x[j]-m)/s;
    }
    private static void rowWiseScopedR31(ScoreInputR31 input,double[] v,int mode,double temperature){
        double[] x=new double[10];for(int t=0;t<v.length/10;t++){if((t&31)==0)CooperativeContinuationR26.poll();input.copyRow(t,x);int o=t*10;boolean bad=false;for(int j=0;j<10;j++)if(Double.isNaN(x[j]))bad=true;
            if(bad){for(int j=0;j<10;j++)v[o+j]=Double.NaN;continue;}
            if(mode==0){for(int j=0;j<10;j++){int r=0;for(int i=0;i<10;i++)if(x[i]<x[j]||(x[i]==x[j]&&i<j))r++;v[o+j]=r/9.0;}}
            else if(mode==1)zScoreRowR24(x,v,o);
            else{double mx=Double.NEGATIVE_INFINITY;for(int j=0;j<10;j++)mx=Math.max(mx,x[j]*temperature);double z=0;for(int j=0;j<10;j++){v[o+j]=Math.exp(x[j]*temperature-mx);z+=v[o+j];}for(int j=0;j<10;j++)v[o+j]/=z;}
        }
    }
    private static double[] evalNode(Node n,FeatureCacheR27 f,int tp) {
        CooperativeContinuationR26.poll();
        int len = f.data.size() * 10;
        if (n.op.equals("c")) { double[] v = new double[len]; Arrays.fill(v, n.param); return v; }
        if (LEAVES.containsKey(n.op)) {
            int a = n.ints.length > 0 ? n.ints[0] : 0, b = n.ints.length > 1 ? n.ints[1] : 0;
            if (n.op.equals("regime")) { b = a; a = 0; }
            return f.leaf(n.op, tp, a, b);
        }
        if((n.op.equals("rank")||n.op.equals("zscore")||n.op.equals("softmax"))&&n.kids.length==1&&LEAVES.containsKey(n.kids[0].op)) {
            Node leaf=n.kids[0];int a=leaf.ints.length>0?leaf.ints[0]:0,b=leaf.ints.length>1?leaf.ints[1]:0;if(leaf.op.equals("regime")){b=a;a=0;}
            try(SharedFeatureStoreR31.Reader input=f.acquireLeafR31(leaf.op,tp,a,b)) {
                if(input!=null){double[] output=new double[len];rowWiseSharedR31(input,output,n.op.equals("rank")?0:n.op.equals("zscore")?1:2,n.param);return output;}
            }
        }
        double[][] k = new double[n.kids.length][];
        for (int i = 0; i < k.length; i++) k[i] = eval(n.kids[i], f, tp);
        double[] v = new double[len];
        double p = n.param;
        switch (n.op) {
            case "neg": for (int i = 0; i < len; i++) v[i] = -k[0][i]; break;
            case "abs": for (int i = 0; i < len; i++) v[i] = Math.abs(k[0][i]); break;
            case "log1p": for (int i = 0; i < len; i++) v[i] = Math.log1p(Math.abs(k[0][i])); break;
            case "sqrt": for (int i = 0; i < len; i++) v[i] = Math.sqrt(Math.abs(k[0][i])); break;
            case "sigmoid": for (int i = 0; i < len; i++) v[i] = 1 / (1 + Math.exp(-k[0][i])); break;
            case "tanh": for (int i = 0; i < len; i++) v[i] = Math.tanh(k[0][i]); break;
            case "add": for (int i = 0; i < len; i++) v[i] = k[0][i] + k[1][i]; break;
            case "sub": for (int i = 0; i < len; i++) v[i] = k[0][i] - k[1][i]; break;
            case "mul": for (int i = 0; i < len; i++) v[i] = k[0][i] * k[1][i]; break;
            case "div": for (int i = 0; i < len; i++) { double d = k[1][i]; v[i] = Math.abs(d) < 1e-9 ? 0 : k[0][i] / d; } break;
            case "max": for (int i = 0; i < len; i++) v[i] = Math.max(k[0][i], k[1][i]); break;
            case "min": for (int i = 0; i < len; i++) v[i] = Math.min(k[0][i], k[1][i]); break;
            case "mix": for (int i = 0; i < len; i++) v[i] = p * k[0][i] + (1 - p) * k[1][i]; break;
            case "if": for (int i = 0; i < len; i++) v[i] = k[0][i] > k[1][i] ? k[2][i] : k[3][i]; break;
            case "rank": rowWise(k[0], v, 0, 0); break;
            case "zscore": rowWise(k[0], v, 1, 0); break;
            case "softmax": rowWise(k[0], v, 2, p); break;
            case "lagdiff": {
                Arrays.fill(v, Double.NaN);
                for (int t = 1; t < f.data.size(); t++) if (f.data.consecutive(t, 1)) for (int j = 0; j < 10; j++) v[t * 10 + j] = k[0][t * 10 + j] - k[0][(t - 1) * 10 + j];
                break;
            }
            case "ema": {
                double[] e = new double[10]; boolean[] init = new boolean[10];
                for (int t = 0; t < f.data.size(); t++) for (int j = 0; j < 10; j++) {
                    double x = k[0][t * 10 + j];
                    if (Double.isNaN(x)) { v[t * 10 + j] = init[j] ? e[j] : Double.NaN; continue; }
                    e[j] = init[j] ? p * x + (1 - p) * e[j] : x; init[j] = true; v[t * 10 + j] = e[j];
                }
                break;
            }
            default: throw new IllegalArgumentException("R27_AST_EVAL:" + n.op);
        }
        return v;
    }

    /** mode 0 rank/9, 1 z-score, 2 softmax(temperature). A row with any NaN stays NaN. */
    private static void rowWise(double[] x, double[] v, int mode, double temperature) {
        for (int t = 0; t < x.length / 10; t++) {
            if((t&31)==0)CooperativeContinuationR26.poll();
            int o = t * 10; boolean bad = false;
            for (int j = 0; j < 10; j++) if (Double.isNaN(x[o + j])) bad = true;
            if (bad) { for (int j = 0; j < 10; j++) v[o + j] = Double.NaN; continue; }
            if (mode == 0) {
                for (int j = 0; j < 10; j++) { int r = 0; for (int i = 0; i < 10; i++) if (x[o + i] < x[o + j] || (x[o + i] == x[o + j] && i < j)) r++; v[o + j] = r / 9.0; }
            } else if (mode == 1) {
                double m = 0, s = 0; for (int j = 0; j < 10; j++) m += x[o + j]; m /= 10;
                for (int j = 0; j < 10; j++) s += (x[o + j] - m) * (x[o + j] - m); s = Math.sqrt(s / 10);
                for (int j = 0; j < 10; j++) v[o + j] = s < 1e-12 ? 0 : (x[o + j] - m) / s;
            } else {
                double mx = Double.NEGATIVE_INFINITY; for (int j = 0; j < 10; j++) mx = Math.max(mx, x[o + j] * temperature);
                double z = 0; for (int j = 0; j < 10; j++) { v[o + j] = Math.exp(x[o + j] * temperature - mx); z += v[o + j]; }
                for (int j = 0; j < 10; j++) v[o + j] /= z;
            }
        }
    }

    private static void rowWiseSharedR31(SharedFeatureStoreR31.Reader input,double[] v,int mode,double temperature) {
        double[] x=new double[10];
        for (int t = 0; t < input.length() / 10; t++) {
            if((t&31)==0)CooperativeContinuationR26.poll();
            int o = t * 10;input.copyRangeTo(o,x,0,10);boolean bad = false;
            for (int j = 0; j < 10; j++) if (Double.isNaN(x[j])) bad = true;
            if (bad) { for (int j = 0; j < 10; j++) v[o + j] = Double.NaN; continue; }
            if (mode == 0) {
                for (int j = 0; j < 10; j++) { int r = 0; for (int i = 0; i < 10; i++) if (x[i] < x[j] || (x[i] == x[j] && i < j)) r++; v[o + j] = r / 9.0; }
            } else if (mode == 1) {
                double m = 0, s = 0; for (int j = 0; j < 10; j++) m += x[j]; m /= 10;
                for (int j = 0; j < 10; j++) s += (x[j] - m) * (x[j] - m); s = Math.sqrt(s / 10);
                for (int j = 0; j < 10; j++) v[o + j] = s < 1e-12 ? 0 : (x[j] - m) / s;
            } else {
                double mx = Double.NEGATIVE_INFINITY; for (int j = 0; j < 10; j++) mx = Math.max(mx, x[j] * temperature);
                double z = 0; for (int j = 0; j < 10; j++) { v[o + j] = Math.exp(x[j] * temperature - mx); z += v[o + j]; }
                for (int j = 0; j < 10; j++) v[o + j] /= z;
            }
        }
    }

    // ------------------------------------------------------------------ structure helpers for operators
    /** Pre-order list of all nodes (paths are indices into this list). */
    public static List<Node> nodes(Node root) { List<Node> out = new ArrayList<>(); collect(root, out); return out; }
    private static void collect(Node n, List<Node> out) { out.add(n); for (Node k : n.kids) collect(k, out); }
    /** Replaces the pre-order node at index target by replacement. */
    public static Node replace(Node root, int target, Node replacement) { int[] at = {0}; return replace(root, target, replacement, at); }
    private static Node replace(Node n, int target, Node r, int[] at) {
        if (at[0]++ == target) return r;
        Node[] kids = new Node[n.kids.length]; boolean changed = false;
        for (int i = 0; i < kids.length; i++) { kids[i] = replace(n.kids[i], target, r, at); changed |= kids[i] != n.kids[i]; }
        return changed ? new Node(n.op, n.ints, n.param, kids) : n;
    }
    public static Node withParam(Node n, double p) { return new Node(n.op, n.ints, p, n.kids); }
    public static Node withInts(Node n, int... ints) { return new Node(n.op, ints, n.param, n.kids); }

    /** Main information source class for the MAP-Elites descriptor (docs/05 5.2). */
    public static int sourceClass(Node root) {
        if(MatrixProgramR24.present(root))return 7;
        int[] c = new int[8];
        for (Node n : nodes(root)) {
            switch (n.op) {
                case "freq": case "fdecay": case "freqnb": case "oddeven": case "bigsmall": c[0]++; break;
                case "gap": case "gaprank": case "meangap": c[1]++; break;
                case "trans1": case "trans2": case "repeat": case "sumbucket": c[2]++; break;
                case ReceiptStreamR24.ROUTE:case ReceiptStreamR24.NET:case ReceiptStreamR24.MATCH:case ReceiptStreamR24.PATH:
                case ReceiptMatrixR24.TRANSITION: case ReceiptMatrixR24.ORBIT:
                case SubsetTransportR24.PAIR:case SubsetTransportR24.TRIPLE:
                case "cross": case "crosscond": case "neighbor": c[3]++; break;
                case "regime": case "if": c[4]++; break;
                case "knn": c[5]++; break;
                case "family": c[6]++; break;
                case "mix": c[7]++; break;
                default: break;
            }
        }
        int best = 0; for (int i = 1; i < 8; i++) if (c[i] > c[best]) best = i;
        return best;
    }
    public static final String[] SOURCE_NAMES = {"频率", "遗漏", "转移", "跨位置", "状态", "检索", "神经/家族", "组合"};

    /** Chinese rendering for the lineage dialog (docs/04 4.7 readability). */
    public static String describe(Node n) {
        if(MatrixProgramR24.kind(n.op))return MatrixProgramR24.explain(n);
        switch (n.op) {
            case "c": return num(n.param);
            case "set_intersection_when_repeat": return "过去"+n.ints[1]+"期重复状态>0.1时的精确交集；条件不满足或不足3弃权";
            case "set_intersection": return "本位近"+n.ints[0]+"期与两邻位近"+n.ints[1]+"期K3精确交集(不足3弃权)";
            case "freq": return "第" + n.ints[0] + "位近" + n.ints[1] + "期频率";
            case "fdecay": return "第" + n.ints[0] + "位衰减频率(半衰期" + n.ints[1] + ")";
            case "freqnb": return "第" + n.ints[0] + "位邻位近" + n.ints[1] + "期频率";
            case "gap": return "第" + n.ints[0] + "位遗漏";
            case "gaprank": return "第" + n.ints[0] + "位遗漏排名";
            case "meangap": return "第" + n.ints[0] + "位近" + n.ints[1] + "期平均间隔";
            case ActionSetR24.COVER:case ActionSetR24.EXCHANGE:case ActionSetR24.INNOVATION:case ActionSetR24.ASSIGN:case ActionSetR24.PAIRED:case ActionSetR24.RELATION:case ActionSetR24.RESPONSE:case ActionSetR24.PARTITION:
                return (ActionSetR24.COVER.equals(n.op)?"三号组合覆盖学习":ActionSetR24.PAIRED.equals(n.op)?"双轨排序贡献学习":ActionSetR24.RELATION.equals(n.op)?"双段位置关系核学习":ActionSetR24.ASSIGN.equals(n.op)?"十位置联合指派与窗口切换":ActionSetR24.RESPONSE.equals(n.op)?"十位置多期误差回归":ActionSetR24.INNOVATION.equals(n.op)?"十位置误差传递学习":ActionSetR24.PARTITION.equals(n.op)?"共同与分歧号码的条件分解":"入选边界换位学习")
                        +"（"+describe(n.kids[0])+" × "+describe(n.kids[1])+"，"
                        +OrbitSpectrumR24.explain(leaf(OrbitSpectrumR24.TRANSPORT,ActionSetR24.address(n,2),ActionSetR24.address(n,3)))+"）";
            case BoardOrderR24.OP:case BoardNeuralR24.OP:case BoardContrastR24.OP:case BoardMotifR24.OP:case BoardCohortR24.OP:case BoardInnovationR24.OP:
            case BoardProcessR24.PRODUCT:case BoardProcessR24.BRANCH:
            case BoardAdaptiveR24.LOCAL:case BoardAdaptiveR24.ORBIT:case BoardAdaptiveR24.GRAPH:
            case BoardGeometryR24.ODDS:case BoardGeometryR24.ORDER:case BoardGeometryR24.PASSAGE:
            case BoardGeometryR24.REGRET:case BoardGeometryR24.MODE:case BoardGeometryR24.COMMON:
            case BoardTriplesR24.OP:
            case BoardSpectrumR24.CYCLE:case BoardSpectrumR24.ORDER:
            case BoardInteractionR24.OP:case BoardMotionTreeR24.OP:case BoardSequenceR24.LINK:case BoardSequenceR24.PATH:case BoardSequenceR24.SWITCH:case BoardEpochR24.OP:case BoardChoiceR24.OP:
            case BoardBlendR24.OP:
            case BoardProgramR24.TRANSPORT:case BoardProgramR24.POOL:case BoardProgramR24.RELATION:
            case BoardProgramR24.EXCHANGE:case BoardProgramR24.COMPATIBLE:case BoardPreferenceR24.OP:
                return BoardProgramR24.explain(n);
            case RankPartitionR24.OP: return "分组校准与成员重排（从序号 "+SlateCreditR24.first(n)+" 开始，只在结果可见后更新）";
            case SlateCreditR24.OP: return "前三名分歧学习（从序号 "+SlateCreditR24.first(n)+" 开始比较拟合、等权和分组结果）"
                    +"\n"+describe(n.kids[0])+"，"+describe(n.kids[1])+"，"+describe(n.kids[2]);
            case RankTableR24.OP: return "联合排序后验（"+describe(n.kids[0])+"，"+describe(n.kids[1])+"，按已结误差加权）";
            case BranchUpdateR24.STATE:return "保留亲本内部逐期学习（"+describe(n.kids[0])+"）";
            case TrajectoryTreeR24.OFFSET:return "相对位移轨迹的条件选择树（"+describe(n.kids[0])+"）";
            case TrajectoryTreeR24.ENCOUNTER:return "换位及回返轨迹的条件选择树（"+describe(n.kids[0])+"）";
            case DrawAlgebraR24.EVEN:return "去端点效应后的对称配对场（"+describe(n.kids[0])+"）";
            case DrawAlgebraR24.ODD:return "去势差后的有向交换场（"+describe(n.kids[0])+"）";
            case FactorLawR24.RANK:case FactorLawR24.PATH:case FactorLawR24.TRIPLE:
                return "逐期分支学习（"+describe(op(FactorLawR24.source(n.op),n.kids))+"，按反馈增删分支）";
            case HankelScreenR24.POINT:case HankelScreenR24.PATH:
                return (HankelScreenR24.POINT.equals(n.op)?"多尺度对称交互":"跨期有向面积")
                        +"（"+describe(n.kids[0])+"，"+describe(n.kids[1])+"，逐期学习、确认与撤回）";
            case AllocationPolicyR24.PAIR:case AllocationPolicyR24.CYCLE:
                return (AllocationPolicyR24.PAIR.equals(n.op)?"双位互换与逐项乘积":"三位轮换与矩阵路径")
                        +"（"+describe(n.kids[0])+"，"+describe(n.kids[1])+"，全排列约束）";
            case RankSurfaceR24.TENSOR:
                return "条件转移与观测强度、间隔的三元分解（"+describe(n.kids[0])+" × "+describe(n.kids[1])
                        +" × "+describe(n.kids[2])+"，剥离单项及两两作用）";
            case RankSurfaceR24.JOINT:case RankSurfaceR24.AREA:
                return (RankSurfaceR24.JOINT.equals(n.op)?"条件名次曲面":"连续三期名次轨迹的有向面积")
                        +"（"+describe(n.kids[0])+" × "+describe(n.kids[1])+"，单项与交互分窗学习）";
            case ArrivalPathR24.PATH:return "来源转移与目标矩阵的条件路径求和（"+describe(n.kids[0])+"）";
            case ArrivalPathR24.WINDOW:return "截至本期已到达的历史窗口（"+describe(n.kids[0])+"）";
            case FlowPolicyR24.TREE:return "位置流分组（"+describe(n.kids[0])+"，按条件差异学习分支和组内名次）";
            case FlowPolicyR24.PROJECTION:return "位置流联合投影（"+describe(n.kids[0])+"，联合估计位置搬运和两步路径的残差）";
            case RankTransportR24.TENSOR:case RankTransportR24.WALK:
                return (RankTransportR24.TENSOR.equals(n.op)?"双序交互":"有向循环")
                        +"（选时 "+describe(n.kids[0])+"，排序 "+describe(n.kids[1])+"，逐期复核）";
            case RankResponseR24.OP:return "条件排名校准（"+describe(n.kids[0])+"，依据原分数形态和已到结果同时更新排名与置信度）";
            case RankResponseR24.TIME:return "条件排名校准的时机对照（保留原排名）";
            case RankResponseR24.ORDER:return "条件排名校准的排序对照（保留原概率档位）";
            case ClockExchangeR24.NAME: return "保留原式出手条件的换号研究（"+describe(n.kids[0])+"，按历史分配和同一期的改号净收益选择窗口）";
            case RankDestinationR24.OP: return "位置与名次联合分配（"+describe(n.kids[0])+"，按过去多期的单步、顺向及反向路径估计整列去向）";
            case EpisodeRankR24.GUARDED: return "原排序与转移排序对照（"+describe(n.kids[0])+"，按已结算时段选择是否替换排名和时机）";
            case EpisodeRankR24.OP: return "排名转移学习（"+describe(n.kids[0])+"，按连续漏选时长与前次开奖号码的名次变化学习后续分布）";
            case OpportunityClockR24.OP: return "逐期比较换号和时机（"+describe(n.kids[0])+"，"+describe(n.kids[1])+"，分别比较原排名、换号、改变时机及合并后的表现）";
            case PairedClockR24.OP: return "逐期对照前三名（"+describe(n.kids[0])+"，"+describe(n.kids[1])+"，用已到达结果判断换号得失并修正置信度）";
            case BoundaryRankR24.OP: return "前三名分界学习（"+describe(n.kids[0])+"，"+describe(n.kids[1])+"，结算后学习漏选与误选之间的差异）";
            case SwitchTreeR24.OP: return "分支切换树（"+describe(n.kids[0])+"，"+describe(n.kids[1])+"，按两路逐期结算选择条件分支或回退总体）";
            case SubsetTransportR24.PAIR:case SubsetTransportR24.TRIPLE:
                return (SubsetTransportR24.order(n.op)==2?"二阶":"三阶")+"子集条件分布与组内归属，位置偏移从目标位计 1，目标组 "+
                        SubsetTransportR24.positions(n.ints[0])+"，条件组 "+SubsetTransportR24.positions(n.ints[1]);
            case ReceiptStreamR24.ROUTE:return "按到账顺序与近期连续段学习第"+n.ints[0]+"位的位置转移";
            case ReceiptStreamR24.NET:return "第"+n.ints[0]+"位的双层路由网络，按已结预测更新长短模型权重";
            case ReceiptStreamR24.MATCH:return "第"+n.ints[0]+"位的全排列匹配，比较补齐记录与连续段";
            case ReceiptStreamR24.PATH:return "第"+n.ints[0]+"位的两步路径相对一步转移的增益，比较补齐记录与连续段";
            case ReceiptMatrixR24.TRANSITION: return "按到账时间学习第"+n.ints[0]+"位到本位的实际间隔转移";
            case ReceiptMatrixR24.ORBIT: return "按第"+n.ints[0]+"位所在排列循环长度学习本位落点与实际间隔";
            case "trans1": return "本位一阶转移";
            case "trans2": return "本位二阶转移";
            case "cross": return "第" + n.ints[0] + "位滞后" + n.ints[1] + "期号码";
            case "crosscond": return "第" + n.ints[0] + "位→本位条件转移";
            case "repeat": return "上期本位重复";
            case OrbitSpectrumR24.MOMENTS:case OrbitSpectrumR24.MOVING:
            case OrbitSpectrumR24.KERNEL:case OrbitSpectrumR24.TRANSPORT:return OrbitSpectrumR24.explain(n);
            case LagWordR24.SYMMETRIC:case LagWordR24.ALTERNATING:return LagWordR24.describe(n);
            case TripleRuleR24.SLOT:case TripleRuleR24.TURN:return TripleRuleR24.describe(n);
            case RelationCircuitR24.SWAP:case RelationCircuitR24.CYCLE:return RelationCircuitR24.describe(n);
            case OrthogonalPathR24.ORDER:case OrthogonalPathR24.REWIRE:case OrthogonalPathR24.ORBIT:
            case OrthogonalPathR24.VOTE_ORDER:case OrthogonalPathR24.VOTE_REWIRE:case OrthogonalPathR24.VOTE_ORBIT:
            case OrthogonalPathR24.ROW_ORDER:case OrthogonalPathR24.ROW_REWIRE:case OrthogonalPathR24.ROW_ORBIT:return OrthogonalPathR24.describe(n);
            case MotionWordR24.INNER:case MotionWordR24.OUTER:return MotionWordR24.describe(n);
            case "slot_word": case "slot_cycle": return PermutationWordR24.explain(n.op,n.ints[0],n.ints[1]);
            case "perm_route": return "排列位置迁移（来源第"+n.ints[0]+"位）";
            case "renewal_odds": return "等待时间与再现概率（参照第"+n.ints[0]+"位）";
            case "expert_share": return "逐期损失加权（参照第"+n.ints[0]+"位）";
            case "regime_transport": return "跨尺度迁移与逆向排列（参照第"+n.ints[0]+"位，按开奖前冻结概率的已结误差切换）";
            case "slot_match": return "多尺度排列互斥匹配（参照第"+n.ints[0]+"位）";
            case "path_lift": return "复合路径相对一阶迁移的增益（参照第"+n.ints[0]+"位）";
            case "route_mlp": return "位置迁移残差网络（来源第"+n.ints[0]+"位）";
            case "neighbor": return "第" + n.ints[0] + "位上期邻号";
            case "oddeven": return "第" + n.ints[0] + "位奇偶同类率";
            case "bigsmall": return "第" + n.ints[0] + "位大小同类率";
            case "sumbucket": return "前三位和值条件分布";
            case "regime": return "近" + n.ints[0] + "期重复体制";
            case "knn": return "相似片段(W=" + n.ints[0] + ",k=" + n.ints[1] + ")";
            case "family": return String.format(Locale.ROOT, "家族F%02d", n.ints[0]);
            case "randu": return "随机基线噪声";
            default: {
                StringBuilder b = new StringBuilder(n.op);
                if (hasParam(n.op)) b.append('[').append(num(n.param)).append(']');
                b.append('(');
                for (int i = 0; i < n.kids.length; i++) { if (i > 0) b.append(", "); b.append(describe(n.kids[i])); }
                return b.append(')').toString();
            }
        }
    }
}
