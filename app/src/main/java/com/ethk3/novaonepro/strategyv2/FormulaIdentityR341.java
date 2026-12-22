package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.ResearchSemanticsGeneratedR967;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Additional research identities. The existing policy hash and executable bytes remain authoritative. */
public final class FormulaIdentityR341 {
    private static final String VERSION = "R341_EXECUTABLE_FORMULA_1";
    private static final Set<String> COMMUTATIVE = new HashSet<>(Arrays.asList("add", "mul", "max", "min",RankTableR24.OP,SwitchTreeR24.OP,BoundaryRankR24.OP,PairedClockR24.OP,OpportunityClockR24.OP));
    private static final Set<String> POSITION_INPUT = new HashSet<>(Arrays.asList(
            "freq", "freqnb", "fdecay", "gap", "gaprank", "meangap", "oddeven", "bigsmall",
            "cross", "crosscond", "model_surface", "neighbor","perm_route","renewal_odds","expert_share","route_mlp","regime_transport","slot_match","path_lift","slot_word","slot_cycle",ReceiptMatrixR24.TRANSITION,ReceiptMatrixR24.ORBIT,
            ReceiptStreamR24.ROUTE,ReceiptStreamR24.NET,ReceiptStreamR24.MATCH,ReceiptStreamR24.PATH));
    private FormulaIdentityR341() {}

    public static final class Abi {
        final String numerical, feature;
        public Abi(String numerical, String feature) {
            this.numerical = numerical;
            this.feature = feature;
        }
    }

    static final Abi CURRENT = new Abi(ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256, "R27_DRAW_AND_MODEL_FEATURES_1");

    public static byte[] canonical(PolicyAstR27.Node node, Abi abi) {
        PolicyAstR27.type(node);
        String reason = PolicyAstR27.rangeAndCausality(node);
        if (reason != null) throw new IllegalArgumentException(reason);
        return JsonR27.write(Arrays.asList(VERSION, abi.numerical, abi.feature, normalize(node).toString()))
                .getBytes(StandardCharsets.UTF_8);
    }

    static String normalizedPolicy(PolicySpecR27 spec) {
        return StatsR27.sha256(JsonR27.write(Arrays.asList(VERSION, CURRENT.numerical, CURRENT.feature, normalizedModel(spec))));
    }
    // Compare programs with identical meaning under this compiler even
    // if their original receipts came from different application builds.
    // This key never replaces a signed policy ID or a numerical ABI.
    static String programR24(PolicySpecR27 spec) {
        return StatsR27.sha256(JsonR27.write(Arrays.asList("R24_PROGRAM_1",normalizedModel(spec))));
    }
    static String originalProgramR24(PolicySpecR27 spec){
        return StatsR27.sha256(JsonR27.write(Arrays.asList("R24_PROGRAM_1",modelWithSource(spec,spec.ast))));
    }
    private static Map<String,Object> normalizedModel(PolicySpecR27 spec){
        return modelWithSource(spec,SourceBindingR24.program(spec));
    }
    private static Map<String,Object> modelWithSource(PolicySpecR27 spec,PolicyAstR27.Node node){
        // The input manifest is derived from the AST too. Rebuild both
        // from the same bound tree, or a renamed leaf survives in inputs.
        Map<String, Object> executable = (spec.ast==node?spec:spec.withAst(node,spec.meta)).executable();
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("ast", spec.rule == PolicySpecR27.Rule.RANDOM ? spec.ast.toString() : normalize(node).toString());
        executable.put("model", model);
        return executable;
    }

    private static PolicyAstR27.Node normalize(PolicyAstR27.Node node) {
        if (node.leaf()) return node;
        PolicyAstR27.Node[] children = new PolicyAstR27.Node[node.kids.length];
        for (int i = 0; i < children.length; i++) children[i] = normalize(node.kids[i]);
        if (node.op.equals("neg") && children.length == 1 && children[0].op.equals("neg")
                && children[0].kids.length == 1
                && PolicyAstR27.type(children[0].kids[0]) == PolicyAstR27.Type.SCORE) return children[0].kids[0];
        if ((children.length == 2 && COMMUTATIVE.contains(node.op)||ActionSetR24.kind(node.op))
                && children[0].toString().compareTo(children[1].toString()) > 0) {
            PolicyAstR27.Node swap = children[0];
            children[0] = children[1];
            children[1] = swap;
        }
        return new PolicyAstR27.Node(node.op, node.ints, node.param, children);
    }

    /**
     * The durable executable shape includes its selector for compatibility.
     * The creation census asks a different question. An edit to the payout
     * clock, location, fitted scale, optimizer or scalar is never a new
     * mathematical mechanism, even if the action sequence changed.
     */
    static boolean graphChangeR24(PolicySpecR27 parent,PolicySpecR27 child){
        if(child.meta!=null&&child.meta.operator!=null&&!MutationOpsR27.structural(child.meta.operator))return false;
        var before=normalize(SourceBindingR24.program(parent));
        var after=normalize(SourceBindingR24.program(child));
        if(before.toString().equals(after.toString()))return false;
        String a=shape(before,0,new HashSet<>());
        String b=shape(after,0,new HashSet<>());
        return !a.equals(b);
    }

    static String structure(PolicySpecR27 spec) {
        Set<Integer> external = new HashSet<>();
        String shape = shape(normalize(spec.ast), spec.position, external);
        return StatsR27.sha256(JsonR27.write(Arrays.asList(VERSION, shape, external.size(), spec.rule.name(),
                spec.fitTemperature, SetIntersectionPolicyR30.exact(spec))));
    }

    private static String shape(PolicyAstR27.Node node, int target, Set<Integer> sources) {
        if(MatrixProgramR24.head(node.op))return MatrixProgramR24.topology(node,false);
        String operator = node.op;
        if(ActionSetR24.kind(node.op)){
            operator+=":"+OrbitSpectrumR24.shape(OrbitSpectrumR24.TRANSPORT,ActionSetR24.address(node,3));
        }else if(LagWordR24.kind(node.op)){
            operator+=":"+LagWordR24.topology(LagWordR24.word(node));
        }else if(TripleRuleR24.kind(node.op)){
            operator+=":"+TripleRuleR24.topology(TripleRuleR24.rule(node));
        }else if(RelationCircuitR24.kind(node.op)){
            operator+=":"+RelationCircuitR24.form(RelationCircuitR24.word(node),true);
        }else if(OrthogonalPathR24.accepts(node.op)){
            operator+=":"+OrthogonalPathR24.family(node);
        }else if(MotionWordR24.kind(node.op)){
            operator+=":"+MotionWordR24.text(node.ints[0],node.ints[1],true);
        }else if(SubsetTransportR24.kind(node.op)){
            operator+=":"+SubsetTransportR24.shape(node);
        }else if(OrbitSpectrumR24.kind(node.op)){
            operator+=":"+OrbitSpectrumR24.shape(node.op,node.ints[1]);
        }else if (node.ints.length > 0 && POSITION_INPUT.contains(operator)) {
            int source = node.ints[0];
            if (source != target) sources.add(source);
            operator += source == target ? ":TARGET" : ":OTHER_POSITION";
            if (PermutationWordR24.supports(node.op)) operator += ":" + PermutationWordR24.shape(node.op, node.ints[1]);
        } else if (node.ints.length > 0 && operator.equals("family")) {
            operator += ':' + Integer.toString(node.ints[0]);
        }
        List<String> children = new ArrayList<>();
        for (PolicyAstR27.Node child : node.kids) children.add(shape(child, target, sources));
        if(ActionSetR24.kind(node.op))Collections.sort(children.subList(0,2));
        if (COMMUTATIVE.contains(node.op)) Collections.sort(children);
        return operator + children;
    }

    static String structure(ModelGenomeSU2 genome) {
        List<Object> members = new ArrayList<>();
        for (ModelGenomeSU2.Member member : genome.members) {
            Map<String, Object> graph = new LinkedHashMap<>();
            graph.put("implementation", member.kind);
            switch (member.kind) {
                case "R26F01":
                    graph.put("cross", member.params.getOrDefault("cross", "true"));
                    graph.put("lagEdges",member.params.getOrDefault("lags","3"));
                    break;
                case "R26F02":
                    graph.put("factors", member.params.getOrDefault("factors", "true"));
                    graph.put("graph", member.params.getOrDefault("graph", "0"));
                    break;
                case "R26F03": case "R26F04": case "R26F05": case "R26F06": case "R26F07":
                    graph.put("graph", member.params.getOrDefault("graph", "0"));
                    break;
                case "R26F08":
                    graph.put("transition", member.params.getOrDefault("transition", "true"));
                    if (!"false".equals(graph.get("transition"))) {
                        graph.put("latentStates", member.params.getOrDefault("K", ModelEvolutionSU2.centralParams("HMM").get("K")));
                    }
                    break;
                case "R26F13": case "R26F14":
                    graph.put("executedFormula",member.params.getOrDefault("formula","0"));
                    break;
                case "R26F19":
                    for (String key : Arrays.asList("tensor", "position", "state")) graph.put(key, member.params.get(key));
                    break;
                case "R26F20":
                    graph.put("fragmentImplementation", member.params.getOrDefault("fragments", "legacy"));
                    graph.put("retrieval", member.params.getOrDefault("retrieval", "MATCH"));
                    break;
                default:
                    break;
            }
            members.add(graph);
        }
        return StatsR27.sha256(JsonR27.write(Arrays.asList(VERSION, members, genome.pool, genome.sink, genome.calibrated)));
    }

    static String origin(PolicySpecR27 spec) {
        if (spec.meta == null) return "REGISTERED_SEED";
        if ("LEGACY_SEED".equals(spec.meta.operator)||ExpertOriginR24.imported(spec)) return "IMPORTED_SEED";
        if (ExpertOriginR24.parameterDraft(spec)) return "EXPERT_PARAMETER_DRAFT";
        if (spec.meta.parents.isEmpty()) return "ROOT_PROPOSAL_AWAITING_FIRST_EVALUATION";
        return "PARENTED_PROPOSAL";
    }

    public static final class NodeEdit {
        public final String path, before, after;
        NodeEdit(String path, String before, String after) {
            this.path = path;
            this.before = before;
            this.after = after;
        }
        Map<String, String> fields() {
            Map<String, String> result = new LinkedHashMap<>();
            result.put("path", path); result.put("beforeSubtreeSha256", before); result.put("afterSubtreeSha256", after);
            return result;
        }
    }

    public static List<NodeEdit> diff(PolicyAstR27.Node parent, PolicyAstR27.Node child) {
        List<NodeEdit> changes = new ArrayList<>();
        diff(normalize(parent), normalize(child), "root", changes);
        return Collections.unmodifiableList(changes);
    }

    static PolicyAstR27.Node revertSingleEditR341(PolicyAstR27.Node parent,PolicyAstR27.Node child){
        List<NodeEdit> edits=new ArrayList<>();
        diff(parent,child,"root",edits);
        if(edits.size()!=1)return null;
        return restoreSubtreeR341(parent,child,edits.get(0).path.split("/"),1);
    }

    private static PolicyAstR27.Node restoreSubtreeR341(PolicyAstR27.Node parent,PolicyAstR27.Node child,String[] path,int depth){
        if(depth==path.length)return parent;
        int branch=Integer.parseInt(path[depth]);
        PolicyAstR27.Node[] children=child.kids.clone();
        children[branch]=restoreSubtreeR341(parent.kids[branch],children[branch],path,depth+1);
        return new PolicyAstR27.Node(child.op,child.ints,child.param,children);
    }

    private static void diff(PolicyAstR27.Node prior, PolicyAstR27.Node next, String path, List<NodeEdit> edits) {
        if (prior.toString().equals(next.toString())) return;
        if (!prior.op.equals(next.op) || prior.kids.length != next.kids.length
                || !Arrays.equals(prior.ints, next.ints) || Double.compare(prior.param, next.param) != 0) {
            edits.add(new NodeEdit(path, StatsR27.sha256(prior.toString()), StatsR27.sha256(next.toString())));
            if (!prior.op.equals(next.op) || prior.kids.length != next.kids.length) return;
        }
        for (int i = 0; i < prior.kids.length; i++) diff(prior.kids[i], next.kids[i], path + '/' + i, edits);
    }

    public static final class Behavior {
        public final String probabilitySha256, decisionSha256;
        public final int supported;
        Behavior(String probabilitySha256, String decisionSha256, int supported) {
            this.probabilitySha256 = probabilitySha256;
            this.decisionSha256 = decisionSha256;
            this.supported = supported;
        }
    }

    /** Same canonical JSON bytes as the original two lists. Keep only a
     * short prefix of rows, not one list object for every probe and ten
     * hexadecimal strings for every prediction. */
    private static final class Digest {
        final StringBuilder buffer=new StringBuilder(4096);
        final java.security.MessageDigest sha;
        Digest(String dataset,int position){
            try{sha=java.security.MessageDigest.getInstance("SHA-256");}
            catch(java.security.NoSuchAlgorithmException absent){throw new AssertionError(absent);}
            buffer.append('[').append(JsonR27.write(dataset)).append(',').append(position);
        }
        void flush(){
            sha.update(buffer.toString().getBytes(StandardCharsets.UTF_8));buffer.setLength(0);
        }
        void number(double value){
            long bits=Double.doubleToLongBits(value);
            buffer.append('"');
            int top=60;
            while(top>0&&(bits>>>top)==0)top-=4;
            for(int bit=top;bit>=0;bit-=4)buffer.append("0123456789abcdef".charAt((int)(bits>>>bit)&15));
            buffer.append('"');
        }
        String finish(){
            buffer.append(']');flush();
            for(byte b:sha.digest())buffer.append(Character.forDigit((b>>4)&15,16)).append(Character.forDigit(b&15,16));
            return buffer.toString();
        }
    }
    static Behavior fingerprint(ReplayEvaluatorR27.Trace probe, ReplayDatasetR27 input, int start, int end) {
        Digest probabilities=new Digest(input.datasetHash,probe.position),decisions=new Digest(input.datasetHash,probe.position);
        StringBuilder p=probabilities.buffer,d=decisions.buffer;
        int supported=0;
        for(int row=start;row<end;row++){
            if(((row-start)&15)==0){
                probabilities.flush();decisions.flush();
                CooperativeContinuationR26.poll();
            }
            p.append(",[").append(input.ordinals[row]).append(',');
            d.append(",[").append(input.ordinals[row]).append(',');
            if(probe.skipped[row]){
                p.append("\"MISSING\"]");d.append("\"MISSING\"]");
                continue;
            }
            supported++;
            if(probe.position==0){
                p.append(probe.at(row)).append(',');
                d.append(probe.at(row)).append(',');
            }
            p.append('[');
            double[] values=probe.probabilityRows[row];
            for(int j=0;j<values.length;j++){
                if(j>0)p.append(',');
                probabilities.number(values[j]);
            }
            p.append("]]");
            d.append(probe.act[row]).append(',').append(probe.k3[row*3]).append(',')
                    .append(probe.k3[row*3+1]).append(',').append(probe.k3[row*3+2]).append(']');
        }
        return new Behavior(probabilities.finish(),decisions.finish(),supported);
    }
}
