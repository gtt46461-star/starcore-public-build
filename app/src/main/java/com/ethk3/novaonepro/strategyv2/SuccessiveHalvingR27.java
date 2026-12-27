package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.List;

/** R27-026 successive-halving elimination on H_SELECT (docs/05 5.5). Replaces the 120-live-label Wilson pruning
 * contract of ResearchPruningR965. Eliminated candidates are not deleted: the caller archives them as RETIRED with
 * the round and reason returned here. */
public final class SuccessiveHalvingR27 {
    private SuccessiveHalvingR27() {}
    public static final double MIN_ACT = 0.01, MAX_ACT = 0.60, BRIER_SLACK = 0.005, WORST_BLOCK_MIN = 0.22;

    public static final class Candidate {
        public final PolicySpecR27 spec; public final ReplayEvaluatorR27.Trace trace; public final double temperature;
        public String retiredRound, retiredReason; public ReplayScoreR27 select;
        public Candidate(PolicySpecR27 spec, ReplayEvaluatorR27.Trace trace, double temperature) { this.spec = spec; this.trace = trace; this.temperature = temperature; }
    }

    public static final class Result {
        final StableSelectionR24.Log selectionR24=new StableSelectionR24.Log();
        public final List<Candidate> survivors = new ArrayList<>(), retired = new ArrayList<>(); public final int[] roundIn = new int[3]; }

    // Local to one invocation. Candidate identity fixes the exact trace, snapshot,
    // model, state origin and decision temperature. No reuse across calls.
    private static final class Measure {
        final ReplayScoreR27 score;
        final double reference;
        StableSelectionR24.Profile profile;
        Measure(Candidate c,int from,int to){
            score=ReplayScoreR27.of(SplitR27.SELECT,c.trace,from,to);
            reference=ReplayScoreR27.constantBrier(c.trace,from,to);
        }
    }

    public static Result run(List<Candidate> in, SplitR27 split) {
        return run(in,split,null);
    }
    static Result run(List<Candidate> in, SplitR27 split,ReplayDatasetR27 data) {
        Result res = new Result(); List<Candidate> alive = new ArrayList<>(in);
        var exposure=new SelectionExposureR35(split);
        res.selectionR24.exposure=exposure;
        var measures=new java.util.IdentityHashMap<Candidate,Measure>();
        for (int round = 0; round < 3; round++) {
            res.roundIn[round] = alive.size();
            var audit=res.selectionR24.rounds[round];audit.entered=alive.size();
            var profiles=new ArrayList<StableSelectionR24.Profile>();
            var complete=new ArrayList<StableSelectionR24.Profile>();
            int from=exposure.starts[round],to=split.selectTo;
            if(round>0&&from!=exposure.starts[round-1])measures.clear();
            List<Candidate> ok = new ArrayList<>(); final List<String> hashes = new ArrayList<>();
            final double[] u = new double[alive.size()];
            for (Candidate c : alive) {
                CooperativeContinuationR26.poll();
                exposure.primary(c.trace);
                Measure m=measures.computeIfAbsent(c,k->new Measure(k,from,to));
                ReplayScoreR27 s=m.score;
                if (round == 2) c.select = s;
                String reason = null;
                double reference=m.reference;
                if (s.actRate() < MIN_ACT) reason = "ACT_RATE_LT_1PCT";
                else if (s.actRate() > MAX_ACT) reason = "ACT_RATE_GT_60PCT";
                else if (round >= 1 && s.brier > reference + BRIER_SLACK) reason = "BRIER_WORSE_THAN_CONSTANT_0_30";
                else if (round >= 2 && Double.isFinite(s.worstBlockHr) && s.worstBlockHr < WORST_BLOCK_MIN) reason = "WORST_720_BLOCK_HR_LT_22PCT";
                if (reason != null) { c.retiredRound = "R" + round; c.retiredReason = reason; res.retired.add(c); }
                else {
                    if(m.profile==null)m.profile=StableSelectionR24.assess(c.spec,c.trace,from,to,s,reference,data);
                    var profile=m.profile;
                    profiles.add(profile);
                    var longer=StableSelectionR24.continuity(c,profile,split,from,data,exposure);
                    complete.add(longer);
                    if(longer!=null)audit.consistent++;
                    if(StableSelectionR24.level(profile)==2)audit.stable++;
                    u[ok.size()] = s.pairedUMean;
                    hashes.add(c.spec.policyHash());
                    ok.add(c);
                }
            }
            final List<Candidate> sorted = new ArrayList<>(ok);
            List<Integer> order = new ArrayList<>(); for (int i = 0; i < sorted.size(); i++) order.add(i);
            var referenceOrder=new ArrayList<>(order);
            referenceOrder.sort((i,j)->StableSelectionR24.raw(u[i],hashes.get(i),u[j],hashes.get(j)));
            order.sort((i,j)->StableSelectionR24.screen(profiles.get(i),complete.get(i),u[i],hashes.get(i),
                    profiles.get(j),complete.get(j),u[j],hashes.get(j)));
            // New quality checks still run. Re-checking an already exposed
            // set never justifies a second proportional cull.
            int keep=exposure.finish(alive.size())?(sorted.size()+1)/2:sorted.size();
            audit.passed=sorted.size();audit.kept=keep;
            boolean[] base=new boolean[order.size()];
            for(int i=0;i<keep;i++)base[referenceOrder.get(i)]=true;
            alive = new ArrayList<>();
            for (int k = 0; k < order.size(); k++) {
                Candidate c = sorted.get(order.get(k));
                if(k<keep){
                    if(!base[order.get(k)])audit.changed++;
                    if(complete.get(order.get(k))!=null)audit.consistentKept++;
                    alive.add(c);
                }else{
                    c.retiredRound="R"+round;
                    c.retiredReason=base[order.get(k)]?StableSelectionR24.BELOW:"BELOW_HALF_BY_PAIRED_U";
                    res.retired.add(c);
                }
            }
            if (alive.isEmpty()) break;
        }
        for (Candidate c : alive) if (c.select == null) c.select = ReplayScoreR27.of(SplitR27.SELECT, c.trace, split.selectFrom, split.selectTo);
        res.survivors.addAll(alive);
        return res;
    }
}
