package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * R31-B08-C05: typed object projection of a stored research measure. ResearchObservatoryR30R1.product writes the
 * observatory rows with top-level mean_gain/lower95/upper95 = NULL; the object-level measured values live in
 * payload_json.frame.points. This projects value/lower/upper/n and the node cost of each object together with the
 * hash of the original payload. A NULL stays NULL (never 0), an unknown per-object CPU stays UNKNOWN, and a unit or
 * kind that does not match its schema is refused rather than plotted.
 */
public final class ResearchMeasureProjectionR31 {
    private ResearchMeasureProjectionR31() {}
    public static final String SCHEMA = "R30_REPAIR_OBSERVATORY_SOURCE_V1", UNKNOWN = "UNKNOWN";
    public static final String NODE_COST_SCOPE = "AST_NODE_COMPLEXITY_ONLY_CPU_UNKNOWN_NOT_POOL_CPU";

    public static final class ObjectRow {
        public final String label, parentHash, childHash, operator, originalSha256; public final Double value, lower, upper; public final long n;
        public final Long nodeCost; public final Object perObjectCpuNs; public final ResearchMeasureKindR31 kind; public final String unit;
        ObjectRow(ResearchMeasureKindR31 kind, String label, Double value, Double lower, Double upper, long n, Long nodeCost, Object cpu, String parent, String child, String operator, String sha, String actualUnit) {
            this.kind = kind; this.unit = actualUnit; this.label = label; this.value = value; this.lower = lower; this.upper = upper; this.n = n; this.nodeCost = nodeCost;
            this.perObjectCpuNs = cpu; this.parentHash = parent; this.childHash = child; this.operator = operator; this.originalSha256 = sha;
        }
        public Map<String, Object> json() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("kind", kind.name()); m.put("unit", unit); m.put("label", label); m.put("value", value); m.put("lower", lower); m.put("upper", upper); m.put("n", n);
            m.put("nodeCost", nodeCost); m.put("perObjectCpuNs", perObjectCpuNs); m.put("parentHash", parentHash); m.put("childHash", childHash); m.put("operator", operator);
            if (kind == ResearchMeasureKindR31.RESEARCH_BUDGET) {
                m.put("legacyUnit", kind.unit);
                if (CPU_MS.equals(unit)||UNKNOWN_BUDGET_UNIT.equals(unit)) {
                    m.put("pendingWork",CPU_MS.equals(unit)&&n>=0?n:null);
                    m.put("originalCounter",n<0?null:n);
                    m.put("n",null);
                }
            }
            m.put("originalPayloadSha256", originalSha256);
            return m;
        }
    }

    static Double number(Object o, String field) {
        if (o == null) return null;
        if (!(o instanceof Number)) throw new IllegalArgumentException("R31_PROJECTION_NOT_NUMBER:" + field);
        double d = ((Number) o).doubleValue(); if (!Double.isFinite(d)) throw new IllegalArgumentException("R31_PROJECTION_NONFINITE:" + field);
        return d;
    }

    static final String CPU_MS = "SESSION_TASK_CPU_MS";
    static final String UNKNOWN_BUDGET_UNIT = "UNKNOWN_BUDGET_UNIT";
    static String unitFor(ResearchMeasureKindR31 kind, Map<?,?> frame) {
        if (kind != ResearchMeasureKindR31.RESEARCH_BUDGET) return kind.unit;
        if (Collections.singletonList("本会话计算CPU毫秒").equals(frame.get("series"))
                && frame.get("actualTaskCpu") instanceof List) return CPU_MS;
        return UNKNOWN_BUDGET_UNIT;
    }

    /** Object rows of one stored measure (kind column + payload_json). */
    @SuppressWarnings("unchecked")
    public static List<ObjectRow> projectObjects(String kindColumn, String payloadJson) {
        ResearchMeasureKindR31 kind = ResearchMeasureKindR31.parseCanonical(kindColumn);
        Object parsed = JsonR27.parse(payloadJson);
        if (!(parsed instanceof Map)) throw new IllegalArgumentException("R31_PROJECTION_PAYLOAD");
        Map<String, Object> source = (Map<String, Object>) parsed;
        if (kind.viewId != null && !kind.viewId.equals(source.get("viewId"))) throw new IllegalArgumentException("R31_PROJECTION_VIEW_KIND_MISMATCH:" + source.get("viewId") + "/" + kind);
        if (!(source.get("frame") instanceof Map)) throw new IllegalArgumentException("R31_PROJECTION_SCHEMA:NO_FRAME");
        Map<?,?> frame = (Map<?,?>)source.get("frame");
        String unit = unitFor(kind,frame);
        Map<String,Double> costs = new HashMap<>();
        Set<String> projectedTasks=new HashSet<>();
        String session=null;boolean previousSessionUnknown=false;
        if (CPU_MS.equals(unit)) for (Object raw : (List<?>)frame.get("actualTaskCpu")) {
            if (!(raw instanceof Map)) throw new IllegalArgumentException("R16_CPU_ROW");
            Map<?,?> cost = (Map<?,?>)raw;
            Object measured=cost.get("actualContinuationCpuNs");
            if(!(measured instanceof Long||measured instanceof Integer))
                throw new IllegalArgumentException("R16_CPU_CLOCK");
            Object sid=cost.get("session");
            if(sid==null){
                if(session!=null)throw new IllegalArgumentException("R16_CPU_MIXED_SESSION");
                previousSessionUnknown=true;
            }else{
                if(!(sid instanceof String)||((String)sid).isEmpty()||previousSessionUnknown
                        ||session!=null&&!session.equals(sid))throw new IllegalArgumentException("R16_CPU_MIXED_SESSION");
                session=(String)sid;
            }
            Double ns = number(measured,"actualContinuationCpuNs");
            if (!(cost.get("task") instanceof String) || ((String)cost.get("task")).trim().isEmpty() || ns == null || ns < 0 ||
                    costs.put((String)cost.get("task"),ns/1000000.0) != null)
                throw new IllegalArgumentException("R16_CPU_SOURCE");
        }
        Object points = frame.get("points");
        if (!(points instanceof List)) throw new IllegalArgumentException("R31_PROJECTION_SCHEMA:NO_POINTS");
        String sha = StatsR27.sha256(payloadJson); List<ObjectRow> out = new ArrayList<>();
        for (Object o : (List<Object>) points) {
            if (!(o instanceof Map)) throw new IllegalArgumentException("R31_PROJECTION_POINT");
            Map<String, Object> p = (Map<String, Object>) o;
            Long nodeCost = p.get("nodeCost") == null ? null : ((Number) p.get("nodeCost")).longValue();
            Object cpu = p.get("perObjectCpuNs") instanceof Number ? (Object) ((Number) p.get("perObjectCpuNs")).longValue() : UNKNOWN;
            long n = p.get("n") instanceof Number ? ((Number) p.get("n")).longValue() : CPU_MS.equals(unit)?-1:0;
            if (CPU_MS.equals(unit)) {
                if(!(p.get("label") instanceof String)||!projectedTasks.add((String)p.get("label")))
                    throw new IllegalArgumentException("R16_CPU_TASK_ID");
                if(p.get("n")!=null&&(!(p.get("n") instanceof Long||p.get("n") instanceof Integer)||n< -1))
                    throw new IllegalArgumentException("R16_INVALID_PENDING");
                if(n>=0&&p.get("progressSession")!=null&&!Objects.equals(session,p.get("progressSession")))
                    throw new IllegalArgumentException("R16_PROGRESS_SESSION");
                if (!Objects.equals(costs.get(p.get("label")),number(p.get("value"),"value")))
                    throw new IllegalArgumentException("R16_CPU_VALUE_MISMATCH");
                if (p.get("unit")!=null && !CPU_MS.equals(p.get("unit")))
                    throw new IllegalArgumentException("R16_CPU_UNIT_MISMATCH");
            } else validateUnits(kind,p);
            out.add(new ObjectRow(kind, String.valueOf(p.get("label")), number(p.get("value"), "value"), number(p.get("lower"), "lower"), number(p.get("upper"), "upper"), n, nodeCost, cpu,
                    p.get("parentHash") instanceof String ? (String) p.get("parentHash") : null, p.get("childHash") instanceof String ? (String) p.get("childHash") : null,
                    p.get("operator") instanceof String ? (String) p.get("operator") : null, sha, unit));
        }
        return Collections.unmodifiableList(out);
    }
    /** R10 rows: paired gain per issue with AST node cost; CPU per object stays UNKNOWN until a CPU receipt exists. */
    public static List<ObjectRow> operatorGainCost(String kindColumn, String payloadJson) {
        if (!ResearchMeasureKindR31.OPERATOR_GAIN_COST.name().equals(kindColumn)) throw new IllegalArgumentException("R31_PROJECTION_NOT_OPERATOR_GAIN_COST:" + kindColumn);
        return projectObjects(kindColumn, payloadJson);
    }

    /** The generation writer stores before/after operator weights under the same measure kind as the R16 view. */
    static List<Map<String,Object>> appliedBudget(String run, String role, String payload) {
        Object parsed = JsonR27.parse(payload);
        if (!(parsed instanceof Map)) throw new IllegalArgumentException("BUDGET_RECEIPT_SHAPE");
        Map<?,?> receipt = (Map<?,?>)parsed;
        Object version = receipt.get("version");
        boolean withPriors = "RESEARCH_PAIRED_BUDGET2_R335".equals(version);
        if (!withPriors && !"RESEARCH_PAIRED_BUDGET1".equals(version))
            throw new IllegalArgumentException("BUDGET_RECEIPT_VERSION");
        if (!"SELECT".equals(role) || !role.equals(receipt.get("role")) || !run.equals(receipt.get("sourceRun")))
            throw new IllegalArgumentException("BUDGET_RECEIPT_SOURCE");
        List<?> before = operatorWeights(receipt, "beforeWeights");
        List<?> after = operatorWeights(receipt, "afterWeights");
        List<?> priors = withPriors ? operatorWeights(receipt, "fixedPriors") : null;
        List<Map<String,Object>> result = new ArrayList<>();
        for (int i = 0; i < MutationOpsR27.OPS.length; i++) {
            Map<String,Object> entry = new LinkedHashMap<>();
            entry.put("operator", MutationOpsR27.OPS[i]);
            entry.put("beforeWeight", before.get(i));
            entry.put("afterWeight", after.get(i));
            if (priors != null) entry.put("fixedPrior", priors.get(i));
            result.add(entry);
        }
        return result;
    }

    private static List<?> operatorWeights(Map<?,?> receipt, String name) {
        Object raw = receipt.get(name);
        if (!(raw instanceof List) || ((List<?>)raw).size() != MutationOpsR27.OPS.length)
            throw new IllegalArgumentException("BUDGET_RECEIPT_OPERATOR_COUNT:" + name);
        List<?> weights = (List<?>)raw;
        for (Object item : weights) {
            Double value = number(item, name);
            if (value == null || value < 0) throw new IllegalArgumentException("BUDGET_RECEIPT_WEIGHT:" + name);
        }
        return weights;
    }
    /** Units of a point must be the ones its kind declares. */
    public static void validateUnits(ResearchMeasureKindR31 kind, Map<String, Object> point) {
        Object declared = point.get("unit");
        if (declared != null && !kind.unit.equals(declared)) throw new IllegalArgumentException("R31_PROJECTION_UNIT_MISMATCH:" + declared + "/" + kind.unit);
        if (kind == ResearchMeasureKindR31.OPERATOR_GAIN_COST) {
            if (!NODE_COST_SCOPE.equals(point.get("costScope"))) throw new IllegalArgumentException("R31_PROJECTION_UNIT_MISMATCH:costScope=" + point.get("costScope"));
            if (!(point.get("nodeCost") instanceof Number) || ((Number) point.get("nodeCost")).longValue() < 1) throw new IllegalArgumentException("R31_PROJECTION_NODE_COST");
            if (point.get("perObjectCpuNs") != null && !(point.get("perObjectCpuNs") instanceof Number)) throw new IllegalArgumentException("R31_PROJECTION_CPU_UNIT");
        }
    }
}
