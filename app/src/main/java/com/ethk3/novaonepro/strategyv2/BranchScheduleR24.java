package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** One existing crossover or fusion slot per mode. Rejections feed the next operator
 * choice but never spend a confirmation or replace the incumbent. The cursor carries
 * one sealed receipt per mode, not its entire ancestry. */
final class BranchScheduleR24 {
    private static final String[] OPS = {"max","min","mul","sub","sub"};
    static final String ONLINE = "onlineBranchR24", STATIC = "staticBranchR24";
    final Map<String,Object> record;
    final String hash;
    private final PolicySpecR27 authorized;

    private BranchScheduleR24(Map<String,Object> body, PolicySpecR27 candidate) {
        record = Collections.unmodifiableMap(new LinkedHashMap<>(body));
        hash = StatsR27.sha256(JsonR27.write(record));
        authorized = candidate;
    }

    Map<String,Object> snapshot() {
        Map<String,Object> out = new LinkedHashMap<>();
        out.put("record", record);
        out.put("sha256", hash);
        return out;
    }

    static BranchScheduleR24 restore(Object value, String mode) {
        if (value == null) return null;
        if (value instanceof Map) {
            Map<?,?> data = (Map<?,?>)value;
            Object body = data.get("record");
            if (body instanceof Map) {
                @SuppressWarnings("unchecked") Map<String,Object> saved = (Map<String,Object>)body;
                BranchScheduleR24 entry = new BranchScheduleR24(saved, null);
                if (entry.hash.equals(data.get("sha256")) && mode.equals(saved.get("mode")) &&
                        BranchTrialR24.VERSION.equals(saved.get("version")) &&
                        saved.get("generation") instanceof Number && saved.get("direction") instanceof Number &&
                        entry.direction() >= 0 && entry.direction() < OPS.length &&
                        saved.get("state") instanceof String) return entry;
            }
        }
        throw new IllegalArgumentException("R24_BRANCH_CHECKPOINT_MISMATCH");
    }

    private int direction() { return ((Number)record.get("direction")).intValue(); }
    private int generation() { return ((Number)record.get("generation")).intValue(); }
    private boolean failed() {
        return !"REVIEW_AT_BIRTH_GATE".equals(record.get("state")) ||
                !"BORN".equals(record.get("gate")) || !"SURVIVED".equals(record.get("selection"));
    }

    static PolicySpecR27 proposed(BranchScheduleR24 step) {
        return step == null ? null : step.authorized;
    }

    private static boolean eligible(PolicySpecR27 p, boolean learn, int generation) {
        if (p == null || p.meta == null || p.meta.generation >= generation) return false;
        if (learn) return FusionOpsR27.trainableR24(p);
        return p.rule == PolicySpecR27.Rule.ALWAYS && p.temperature == 1 && !p.fitTemperature &&
                p.lr == 0 && p.forget == 0 && p.threshold == 0 && p.rate == 1 &&
                !BranchUpdateR24.present(p.ast) && FailureProfileR30.legal(p) &&
                PolicyAstR27.type(p.ast) == PolicyAstR27.Type.SCORE;
    }

    private static boolean compatible(PolicySpecR27 a, PolicySpecR27 b, boolean learn) {
        if (a.position != b.position || a.ast.equals(b.ast)) return false;
        if (learn) return !a.meta.idea.equals(b.meta.idea) &&
                Math.max(a.ast.depth(), b.ast.depth()) + 2 <= BirthGateR27.MAX_DEPTH &&
                a.ast.size() + b.ast.size() + 9 <= BirthGateR27.MAX_NODES &&
                a.ast.constants() + b.ast.constants() + 6 <= BirthGateR27.MAX_CONSTANTS;
        return CrossoverOpsR27.branchR24(a,b,"max",0,Collections.emptySet()) != null;
    }

    static boolean canStudy(PolicySpecR27 a,PolicySpecR27 b,int generation,int depth){
        return eligible(a,true,generation)&&eligible(b,true,generation)
                &&Math.max(a.ast.depth(),b.ast.depth())+2<=depth&&compatible(a,b,true);
    }

    static BranchScheduleR24 attempt(boolean learn, List<PolicySpecR27> pool, Set<String> occupied,
                                      EvalContextR27 ctx, int generation, long seed,
                                      BranchScheduleR24 last, CreationBudgetR31 budget) {
        return attempt(learn,pool,occupied,ctx,generation,seed,last,budget,
                Collections.emptyList(),BirthGateR27.MAX_DEPTH);
    }

    static BranchScheduleR24 attempt(boolean learn, List<PolicySpecR27> pool, Set<String> occupied,
                                      EvalContextR27 ctx, int generation, long seed,
                                      BranchScheduleR24 last, CreationBudgetR31 budget,
                                      List<List<String>> nominations,int depth) {
        if (ctx.labels != ctx.data.draws || ctx.split.selectTo - ctx.split.selectFrom < 256 ||
                generation < 1) return null;
        String mode = learn ? ONLINE : STATIC;
        if (last != null && (last.generation() >= generation || !mode.equals(last.record.get("mode"))))
            throw new IllegalStateException("R24_BRANCH_SEQUENCE");
        Map<String,PolicySpecR27> byHash = new TreeMap<>();
        for (PolicySpecR27 p : pool) if (eligible(p,learn,generation)) byHash.put(p.policyHash(), p);
        if (byHash.size() < 2) return null;
        // Use a generation-local stream, never a draw from the existing operator stream
        // just to find out whether a branch is available.
        ArrayList<PolicySpecR27> parents = new ArrayList<>(byHash.values());
        int begin = new StatsR27.SplitMix(seed).nextInt(parents.size());
        PolicySpecR27 a = null, b = null;
        int nominated=-1;
        // Look identities up again in the current eligible archive. A
        // nomination cannot introduce a parent or authorize its graph.
        if(learn)for(int i=0;i<nominations.size();i++){
            List<String> pair=nominations.get(i);
            if(pair.size()!=2)continue;
            PolicySpecR27 first=byHash.get(pair.get(0)),second=byHash.get(pair.get(1));
            if(canStudy(first,second,generation,depth)){
                a=first;b=second;nominated=i;break;
            }
        }
        outer: for (int i = 0; a==null&&i < parents.size(); i++) {
            CooperativeContinuationR26.poll();
            PolicySpecR27 first = parents.get((begin+i)%parents.size());
            for (int j = i+1; j < parents.size(); j++) {
                PolicySpecR27 second = parents.get((begin+j)%parents.size());
                if (Math.max(first.ast.depth(),second.ast.depth())+(learn?2:1)<=depth
                        &&compatible(first, second, learn)) {
                    a = first; b = second;
                    break outer;
                }
            }
        }
        if (a == null) return null;
        if (a.policyHash().compareTo(b.policyHash()) > 0) { PolicySpecR27 tmp=a; a=b; b=tmp; }
        // Charge a conservative number of node-row units for 20 position probes,
        // branch and drop controls, separate calibration and the final independent recheck.
        long units = 64L * (a.ast.size() + b.ast.size() + (learn ? 9 : 1)) * ctx.split.selectTo;
        Map<String,Object> m = new LinkedHashMap<>();
        m.put("version",BranchTrialR24.VERSION);
        m.put("mode", mode);
        m.put("generation", generation);
        m.put("dataset", ctx.data.datasetHash);
        m.put("previousTrial", last == null ? null : last.hash);
        m.put("previousState", last == null ? null : last.record.get("state"));
        m.put("previousGate", last == null ? null : last.record.get("gate"));
        m.put("previousSelection", last == null ? null : last.record.get("selection"));
        m.put("previousReason", last == null ? null : last.record.get("selectionReason"));
        m.put("seed", seed);
        m.put("qualification",false);
        if(learn&&!nominations.isEmpty())m.put("selectedI11Nomination",nominated);
        int direction = 0;
        String reason = "COMBINE_DISTINCT_FAILURES";
        if (last != null) {
            Object state = last.record.get("state");
            if ("DEFERRED_COMPARISON_BUDGET".equals(state) || "DEFERRED".equals(last.record.get("selection")) ||
                    "NEED_FAILURE_WITNESS".equals(state) || "INSUFFICIENT_COMMON_ISSUES".equals(state)) {
                direction = last.direction();
                reason = "RETRY_MISSING_INPUT_OR_BUDGET";
            } else if (last.failed()) {
                boolean fixed = "NO_GAIN_OVER_FIXED_ENSEMBLE".equals(state);
                direction = fixed && last.direction() < 3 ? 3 : (last.direction() + 1) % OPS.length;
                reason = fixed ? "TEST_DIRECTIONAL_CONTRAST" : "REPLACE_FAILED_OPERATOR";
            } else {
                direction = last.direction();
                reason = "TRANSFER_TO_OTHER_PARENTS";
            }
        }
        if (direction == 4) { PolicySpecR27 tmp = a; a = b; b = tmp; }

        m.put("direction",direction);
        m.put("decision",reason);
        m.put("operation",OPS[direction]);
        m.put("parents",Arrays.asList(a.policyHash(), b.policyHash()));
        m.put("parentPrograms", Arrays.asList(a.fullJson(),b.fullJson()));
        m.put("reservedNodeRows",units);
        if (!budget.reserveComparisonR24(learn ? "I11" : a.meta.idea, units))
            return reject(m, "DEFERRED_COMPARISON_BUDGET");
        FailureProfileR30 left = ctx.failureProfile(a), right = ctx.failureProfile(b);
        m.put("errorWindows",Arrays.asList(left.json(),right.json()));
        if (!left.ready() || !right.ready() || left.nAct <= left.hits || right.nAct <= right.hits)
            return reject(m, "NEED_FAILURE_WITNESS");
        PolicySpecR27 raw = learn ? FusionOpsR27.pairedR24(a,b,ctx.temperature(a),ctx.temperature(b),
                OPS[direction],seed,generation) : CrossoverOpsR27.branchR24(a,b,OPS[direction],seed,occupied);
        if (raw == null) return reject(m,"NO_LEGAL_DISTINCT_GRAPH");
        m.put("child",raw.policyHash());
        m.put("childProgram",raw.fullJson());
        if (occupied.contains(raw.policyHash())) return reject(m,"GRAPH_ALREADY_REGISTERED");
        BranchTrialR24.Trial trial = BranchTrialR24.compare(raw,a,b,ctx);
        m.put("comparison",trial.receipt);
        m.put("state",trial.state);
        if (!trial.admitted()) return new BranchScheduleR24(m,null);
        PolicySpecR27.Meta meta = raw.meta;
        PolicySpecR27 proposal = raw.withMeta(new PolicySpecR27.Meta(meta.idea,meta.operator,meta.parents,
                meta.generation, seed, meta.reason + " | " + left.reason() + " | " + right.reason()
                + " R24_COMPARED=" + StatsR27.sha256(JsonR27.write(trial.receipt))));
        m.put("authorizedProgram",StatsR27.sha256(proposal.fullJson()));
        return new BranchScheduleR24(m,proposal);
    }

    private static BranchScheduleR24 reject(Map<String,Object> m, String reason) {
        m.put("state",reason);
        return new BranchScheduleR24(m,null);
    }

    BranchScheduleR24 update(String key, String state) {
        Map<String,Object> m = new LinkedHashMap<>(record);
        m.put(key, state);
        return new BranchScheduleR24(m,authorized);
    }

    boolean current(int g) { return generation() == g; }
    boolean matches(PolicySpecR27 s) {
        return s != null && s.policyHash().equals(record.get("child"));
    }

    boolean permits(PolicySpecR27 candidate, Map<String,PolicySpecR27> parents, int generation, EvalContextR27 ctx) {
        if (!current(generation) || !matches(candidate) ||
                !"REVIEW_AT_BIRTH_GATE".equals(record.get("state")) ||
                !ctx.data.datasetHash.equals(record.get("dataset")) ||
                !candidate.meta.parents.equals(record.get("parents")) ||
                !StatsR27.sha256(candidate.fullJson()).equals(record.get("authorizedProgram")) ||
                !hash.equals(StatsR27.sha256(JsonR27.write(record)))) return false;
        PolicySpecR27 a = parents.get(candidate.meta.parents.get(0));
        PolicySpecR27 b = parents.get(candidate.meta.parents.get(1));
        if (a == null || b == null || !Arrays.asList(a.fullJson(), b.fullJson()).equals(record.get("parentPrograms")))
            return false;
        if (authorized == candidate) return true;
        // An interrupted step must recover from actual parent programs and the bound cohort.
        BranchTrialR24.Trial replay = BranchTrialR24.compare(candidate,a,b,ctx);
        return replay.admitted() && JsonR27.write(replay.receipt).equals(JsonR27.write(record.get("comparison")));
    }
}
