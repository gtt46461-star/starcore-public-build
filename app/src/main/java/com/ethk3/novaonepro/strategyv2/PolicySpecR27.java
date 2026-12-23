package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** R27-021 complete executable strategy: inputs + model + readout + selector + updater (+ meta).
 * policyHash = SHA-256 of the canonical JSON of the five executable sections; meta (lineage, reason, idea family)
 * never changes the identity, so two births with identical behavior-defining text are the same policy. */
public final class PolicySpecR27 {
    public static final String SCHEMA = "R27_POLICY_SPEC_1";
    public enum Rule { MARGIN, ALWAYS, RANDOM, QUANTILE, SCORE_QUANTILE, CONDITIONAL }

    public final PolicyAstR27.Node ast;
    /** Selector: target position, act rule and its threshold (MARGIN: top-3 mass − 0.30 ≥ threshold; RANDOM: act w.p. rate;
     * QUANTILE: act when the top-3 mass is within the top `rate` share of its own previous 200 masses.
     * SCORE_QUANTILE keeps valid pre-draw scores on a 200-issue clock, independently of late labels. */
    public final int position; public final Rule rule; public final double threshold, rate;
    /** Readout: initial temperature, and whether the temperature is fitted on H_TRAIN. */
    public final double temperature; public final boolean fitTemperature;
    /** Updater: online per-number bias learning rate and forgetting (both fixed at birth; applied identically in replay and live). */
    public final double lr, forget;
    public final Meta meta;
    final RuleProgramR24 program;

    PolicySpecR27 withProgram(RuleProgramR24 logic,double declaredRate,Meta m){
        return new PolicySpecR27(ast,position,Rule.CONDITIONAL,logic,0,declaredRate,temperature,
                fitTemperature,lr,forget,m);
    }

    public static final class Meta {
        public final String idea, operator, reason; public final List<String> parents; public final int generation; public final long seed;
        public Meta(String idea, String operator, List<String> parents, int generation, long seed, String reason) {
            this.idea = idea; this.operator = operator; this.parents = parents == null ? Collections.<String>emptyList() : Collections.unmodifiableList(new ArrayList<>(parents));
            this.generation = generation; this.seed = seed; this.reason = reason == null ? "" : reason;
        }
    }

    public PolicySpecR27(PolicyAstR27.Node ast, int position, Rule rule, double threshold, double rate, double temperature, boolean fitTemperature, double lr, double forget, Meta meta) {
        this(ast,position,rule,null,threshold,rate,temperature,fitTemperature,lr,forget,meta);
    }
    PolicySpecR27(PolicyAstR27.Node ast,int position,Rule rule,RuleProgramR24 program,double threshold,
                  double rate,double temperature,boolean fitTemperature,double lr,double forget,Meta meta){
        if((rule==Rule.CONDITIONAL)!=(program!=null))throw new IllegalArgumentException("R24_RULE_MISSING_OR_FOREIGN");
        this.program=program;
        this.ast = ast; this.position = position; this.rule = rule; this.threshold = threshold; this.rate = rate;
        this.temperature = temperature; this.fitTemperature = fitTemperature; this.lr = lr; this.forget = forget; this.meta = meta;
    }

    public PolicySpecR27 withAst(PolicyAstR27.Node a, Meta m) { return new PolicySpecR27(a, position, rule, program, threshold, rate, temperature, fitTemperature, lr, forget, m); }
    public PolicySpecR27 withSelector(int p, Rule r, double th, double rt, Meta m) { return new PolicySpecR27(ast, p, r, r==Rule.CONDITIONAL?program:null, th, rt, temperature, fitTemperature, lr, forget, m); }
    public PolicySpecR27 withUpdater(double l, double f, Meta m) { return new PolicySpecR27(ast, position, rule, program, threshold, rate, temperature, fitTemperature, l, f, m); }
    public PolicySpecR27 withMeta(Meta m) { return new PolicySpecR27(ast, position, rule, program, threshold, rate, temperature, fitTemperature, lr, forget, m); }

    /** Windows and leaf kinds the program reads (docs/04 4.1 "inputs"). */
    public Map<String, Object> inputs() {
        TreeSet<String> leaves = new TreeSet<>(); TreeSet<Long> windows = new TreeSet<>();
        for (PolicyAstR27.Node n : PolicyAstR27.nodes(ast)) if (n.leaf() && !n.op.equals("c")) {
            leaves.add(n.op);
            if(MatrixProgramR24.ROLLING.contains(n.op))windows.add((long)n.ints[1]-n.ints[0]+1);
            switch (n.op) { case "freq": case "freqnb": case "meangap": case "oddeven": case "bigsmall": windows.add((long) n.ints[1]); break; case "set_intersection_when_repeat": case "set_intersection":windows.add((long)n.ints[0]);windows.add((long)n.ints[1]);break; case "regime": windows.add((long) n.ints[0]); break; default: break; }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("leaves", new ArrayList<Object>(leaves)); m.put("windows", new ArrayList<Object>(windows)); m.put("missing",SetIntersectionPolicyR30.exact(this)?"ABSTAIN_SET_SUPPORT_OR_HISTORY_GAP":"SKIPPED_GAP");
        if(adaptiveFieldR24()){
            ArrayList<Long> scales=new ArrayList<>();
            for(int h:BoardFieldR24.SPANS)scales.add((long)h);
            m.put("windows",scales);
            m.put("windowBasis","EXPONENTIAL_HALF_LIVES");
            m.put("requiredSuffix",(long)BoardProgramR24.need(ast));
            if(BoardJourneyR24.arms(ast)>0){
                m.put(BoardJourneyR24.KEY,BoardJourneyR24.ABI);
                if(BoardScalePathR24.armsWithPath(ast)>0)m.put("ordinalPath",BoardScalePathR24.VERSION);
                m.put("movementWindows",java.util.Arrays.asList(10L,100L,1000L,4096L));
            }
            m.put("positions",1023L);
            m.put("forecastWarmup",24L);
            if(BoardRoutingR24.member(ast))m.put("positionChoice",BoardMatchedR24.member(ast)?BoardMatchedR24.ABI:BoardSignalR24.member(ast)?BoardSignalR24.ABI:"PAIRED_ROLE_ROUTING_1");
            if(SiteContrastR24.arms(ast)>0)m.put("siteBaseline",SiteContrastR24.ABI);
            if(PermutationCreditR24.arms(ast)>0)m.put(PermutationCreditR24.KEY,PermutationCreditR24.ABI);
            if(BoardEpochR24.member(ast))m.put("jointEpochs",BoardEpochR24.ABI);
            if(BoardMotionTreeR24.scalar(ast))m.put("jointMotionTree",BoardMotionTreeR24.ABI);
        if(BoardSpectrumR24.member(ast))m.put("jointPermutationPosterior",BoardSpectrumR24.ABI);
            if(BoardInteractionR24.member(ast))m.put("jointInteractionTree",BoardInteractionR24.ABI);
            if(BoardChoiceR24.member(ast))m.put("jointK3Comparison",BoardChoiceR24.ABI);
            if(BoardNeuralR24.member(ast))m.put("jointAtomNet",BoardNeuralR24.ABI);
            if(BoardOrderR24.member(ast))m.put("jointRanks",BoardOrderR24.ABI);
            if(BoardInnovationR24.member(ast))m.put("jointInnovation",BoardInnovationR24.ABI);
            if(BoardCohortR24.member(ast))m.put("jointSubsets",BoardCohortR24.ABI);
            if(BoardMotifR24.member(ast))m.put("jointMotif",BoardMotifR24.ABI);
            if(BoardContrastR24.member(ast))m.put("jointContrast",BoardContrastR24.ABI);
        }
        return m;
    }
    private boolean adaptiveFieldR24(){
        // New opcodes alone carry the richer schema. Previously frozen
        // formulas must continue to resolve to their original hashes.
        return BoardProgramR24.root(this)&&BoardProgramR24.valid(ast)&&(BoardEpochR24.member(ast)||BoardAdaptiveR24.member(ast)||BoardProcessR24.member(ast)||BoardRoutingR24.member(ast)||BoardAssignmentR24.covers(ast)||BoardJourneyR24.arms(ast)>0);
    }

    public Map<String, Object> executable() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schema", SCHEMA);
        root.put("inputs", inputs());
        Map<String, Object> model = new LinkedHashMap<>(); model.put("ast", ast.toString()); root.put("model", model);
        Map<String, Object> readout = new LinkedHashMap<>(); readout.put("temperature", temperature); readout.put("fitTemperature", fitTemperature); readout.put("surface",SetIntersectionPolicyR30.exact(this)?"TARGET_POSITION_HARD_INTERSECTION_K3_V1":ReplayEvaluatorR27.nativeProbabilityR24(ast)?"TARGET_POSITION_LOG_POSTERIOR_R24":"TARGET_POSITION_SOFTMAX_OTHERS_UNIFORM"); root.put("readout", readout);
        Map<String, Object> sel = new LinkedHashMap<>(); sel.put("position", (long) position); sel.put("rule", rule.name()); sel.put("threshold", threshold); sel.put("rate", rate); sel.put("k", 3L); if(program!=null)sel.put(RuleProgramR24.KEY,program.code()); root.put("selector", sel);
        Map<String, Object> up = new LinkedHashMap<>(); up.put("lr", lr); up.put("forget", forget); up.put("rule",SetIntersectionPolicyR30.exact(this)?"NO_UPDATE_FIXED_CONDITIONAL_SET_V1":"PER_NUMBER_BIAS_SGD_V1"); root.put("updater", up);
        if(adaptiveFieldR24()){
            readout.put("surface","ALL_TEN_DELAYED_ASSIGNMENT_K3_V1");
            up.put("rule",BoardSpectrumR24.member(ast)?"DELAYED_PERMUTATION_POSTERIOR_1":BoardInnovationR24.member(ast)?"DELAYED_TWO_SIDED_GRADIENT_1":BoardCohortR24.member(ast)?"DELAYED_SUBSET_RIDGE_1":BoardMotifR24.member(ast)?"DELAYED_PROJECTION_ADVICE_1":BoardContrastR24.member(ast)?"DELAYED_RECTANGLE_ADVICE_1":BoardNeuralR24.member(ast)?"DELAYED_NEURAL_ASSIGNMENT_PATH_1":BoardOrderR24.member(ast)?"DELAYED_RANK_MATCHING_GRADIENT_1":"ENDPOINT_RIDGE_WITH_SITE_MIXTURE_V1");
        }
        return root;
    }

    public String canonical() { return JsonR27.write(executable()); }
    private String hash;
    public String policyHash() { if (hash == null) hash = StatsR27.sha256(canonical()); return hash; }

    public Map<String, Object> metaJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        if (meta == null) return m;
        m.put("idea", meta.idea); m.put("operator", meta.operator); m.put("parents", new ArrayList<Object>(meta.parents));
        m.put("generation", (long) meta.generation); m.put("seed", meta.seed); m.put("reason", meta.reason);
        return m;
    }
    private Map<String,Object> documentR24(){
        Map<String,Object> m=new LinkedHashMap<>(executable());
        m.put("meta",metaJson());
        return m;
    }
    public String fullJson(){return JsonR27.write(documentR24());}
    /** Only a private, uncommitted evolution draft may suspend during encoding. */
    String draftJsonR24(){return JsonR27.writeCursorR24(documentR24());}

    @SuppressWarnings("unchecked")
    public static PolicySpecR27 parse(String json) {
        Map<String, Object> m = (Map<String, Object>) JsonR27.parse(json);
        if (!SCHEMA.equals(m.get("schema"))) throw new IllegalArgumentException("R27_POLICY_SCHEMA");
        Map<String, Object> model = (Map<String, Object>) m.get("model"), readout = (Map<String, Object>) m.get("readout"), sel = (Map<String, Object>) m.get("selector"), up = (Map<String, Object>) m.get("updater");
        Meta meta = null;
        Map<String, Object> mm = (Map<String, Object>) m.get("meta");
        if (mm != null && !mm.isEmpty()) {
            List<String> parents = new ArrayList<>(); for (Object o : (List<Object>) mm.get("parents")) parents.add((String) o);
            meta = new Meta((String) mm.get("idea"), (String) mm.get("operator"), parents, (int) JsonR27.num(mm.get("generation")), ((Number) mm.get("seed")).longValue(), (String) mm.get("reason"));
        }
        return new PolicySpecR27(PolicyAstR27.parse((String) model.get("ast")), (int) JsonR27.num(sel.get("position")), Rule.valueOf((String) sel.get("rule")),
                sel.containsKey(RuleProgramR24.KEY)?RuleProgramR24.parse(sel.get(RuleProgramR24.KEY)):null,
                JsonR27.num(sel.get("threshold")), JsonR27.num(sel.get("rate")), JsonR27.num(readout.get("temperature")), (Boolean) readout.get("fitTemperature"),
                JsonR27.num(up.get("lr")), JsonR27.num(up.get("forget")), meta);
    }

    public String describeZh() {
        String act = program!=null?program.describe():rule == Rule.ALWAYS ? "每期出手" : rule == Rule.RANDOM ? "随机出手(率" + rate + ")" : rule == Rule.SCORE_QUANTILE ? "最近200期至少50个先前评分，前三概率和位于前" + rate + "才出手" : rule == Rule.QUANTILE ? "置信度处于近200期前" + rate + "时出手" : "前三概率和超出0.30达" + threshold + "才出手";
        return (BoardProgramR24.root(this)?"十位联选":"第"+position+"位")+" K3；打分=" + PolicyAstR27.describe(ast) + "；" + act + "；在线学习率" + lr + "，遗忘" + forget;
    }
}
