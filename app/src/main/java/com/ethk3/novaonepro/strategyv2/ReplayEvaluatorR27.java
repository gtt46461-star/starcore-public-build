package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** R27-015 prequential (walk-forward) evaluator, docs/03 3.3. One pass over rows: features(≤t−1) → predict →
 * record against draw t → online update with the rule fixed at birth. The temperature is the only quantity fitted,
 * and only on H_TRAIN rows. The identical code path produces live predictions (see {@link #predictNext}), so replay
 * and live outputs are bit-identical on the same inputs (H02). */
public final class ReplayEvaluatorR27 {
    private ReplayEvaluatorR27() {}
    static final double[] TEMPERATURES = {0.25, 0.5, 1, 2, 4, 8, 16};
    public static final int QUANTILE_WINDOW = 200;
    private static final ThreadLocal<Integer> EVOLUTION_LIMIT_R30 = new ThreadLocal<>();
    static Integer enterEvolutionR30(int to) {
        Integer old = EVOLUTION_LIMIT_R30.get(); EVOLUTION_LIMIT_R30.set(old == null ? to : Math.min(old,to)); return old;
    }
    static void leaveEvolutionR30(Integer old) { if (old == null) EVOLUTION_LIMIT_R30.remove(); else EVOLUTION_LIMIT_R30.set(old); }
    static int allowedRowsR24(int requested) {
        Integer limit = EVOLUTION_LIMIT_R30.get();
        return limit == null ? requested : Math.min(requested, limit);
    }

    static void checkEvolutionRangeR30(int to) {
        Integer limit = EVOLUTION_LIMIT_R30.get();
        if (limit != null && to > limit) throw new IllegalStateException("R30_CONFIRM_DURING_EVOLUTION");
    }

    /** Per-row outputs of one pass. Rows outside [from,to) or unavailable rows are marked skipped. */
    public static final class Trace {
        public final int from, to, position; public final double temperature;
        public final boolean[] skipped, act; public final byte[] hit; public final int[] k3; public final double[] pHit, pActual, u;
        public final double[] bias = new double[10], lastProbs = new double[10];
        public final double[][] probabilityRows;
        final byte[] physical;
        BoardRoutingR24.Impact routing;
        byte[] switchReasons;
        BoardOrderAuditR24 order;
        int auditFrom;
        // A development comparison needs the original ten-class loss.
        // pActual and the displayed K3 mass cannot reconstruct it.
        double[] selectLossR35;
        double lossR35(int row){
            if(selectLossR35==null||row<auditFrom||row>=to||skipped[row])return Double.NaN;
            return selectLossR35[row-auditFrom];
        }
        int foldStartR35=-1,foldCutR35=-1;
        String foldLockR35;
        /** Domain 0 is never an array index or an action. */
        public int at(int t){
            if(position!=BoardProgramR24.DOMAIN)return position;
            int p=physical[t];
            if(p<1||p>10)throw new IllegalStateException("R24_BOARD_UNBOUND_POSITION");
            return p;
        }
        void bind(int t,int p){
            if(physical==null||p<1||p>10||physical[t]!=0)
                throw new IllegalArgumentException("R24_BOARD_POSITION");
            physical[t]=(byte)p;
        }
        // Only populated by a real development fit and its following replay.
        int fittedSamplesR24=-1,changedTrainingStepsR24=-1;
        Trace(int n,int from,int to,int position,double temperature){this(n,from,to,position,temperature,false);}
        Trace(int n, int from, int to, int position, double temperature,boolean capture) {
            physical=position==BoardProgramR24.DOMAIN?new byte[n]:null;
            probabilityRows=capture?new double[n][]:null;
            this.from = from; this.to = to; this.position = position; this.temperature = temperature;
            skipped = new boolean[n]; act = new boolean[n]; hit = new byte[n]; k3 = new int[n * 3]; pHit = new double[n]; pActual = new double[n]; u = new double[n];
            Arrays.fill(skipped, true);
        }
        /** Behavior signature row: -1 when not acting, else the encoded sorted K3 (for duplicate/NO_OP checks). */
        public int signature(int t) { return skipped[t] || !act[t] ? -1 : (position==0?(at(t)-1)*1000:0)+k3[t * 3] * 100 + k3[t * 3 + 1] * 10 + k3[t * 3 + 2]; }
    }

    // ---------------------------------------------------------------- R30-B03-01 PIT guard on every replay sample
    /** Simulated replay clock: one planned period per minute; the deadline of row t is its planned draw time. */
    static final long REPLAY_PERIOD_MS_R30 = 60_000L;
    /** Replay PIT violations waiting to be written to r30_pit_violation by the next research freeze batch. */
    static final java.util.concurrent.ConcurrentLinkedQueue<Object[]> PIT_VIOLATIONS_R30 = new java.util.concurrent.ConcurrentLinkedQueue<>();
    static final int PIT_QUEUE_CAP_R30 = 4096;
    /** Test-only counter-example: the replay sample with this ordinal claims a model trained through its target. */
    static volatile long pitInjectOrdinalR30 = Long.MIN_VALUE;
    private static final ThreadLocal<PitGuardR30.Freeze> PIT_FREEZE_R30 = new ThreadLocal<PitGuardR30.Freeze>() { @Override protected PitGuardR30.Freeze initialValue() { return new PitGuardR30.Freeze(); } };

    /** Returns true when replay sample t may be counted; otherwise the violation is queued and the sample is skipped. */
    static boolean pitReplaySampleR30(PolicySpecR27 spec, ReplayDatasetR27 data, int t, int[] k3, double[] p) {
        return pitReplaySampleR30(spec,data,t,k3,p,spec.position);
    }
    static boolean pitReplaySampleR30(PolicySpecR27 spec,ReplayDatasetR27 data,int t,int[] k3,double[] p,int physical){
        long target = data.ordinals[t], through = target - 1;
        if (target == pitInjectOrdinalR30) through = target;
        PitGuardR30.Freeze f = PIT_FREEZE_R30.get();
        f.replay = true; f.targetOrdinal = target; f.trainedThroughOrdinal = through; f.featureThroughOrdinal = target - 1;
        f.position = physical; f.k3 = k3; f.probabilities = p;
        // simulated clock: row with ordinal o is drawn at (o+1)·P (positive for ordinal 0); the model trained through
        // ordinal m is available once draw m exists, i.e. at (m+1)·P.
        f.deadlineAt = (target + 1) * REPLAY_PERIOD_MS_R30; f.frozenAt = f.deadlineAt - PitGuardR30.MIN_MARGIN_MS; f.preparedAt = f.frozenAt;
        f.modelAvailableAt = (Math.min(through, target - 1) + 1) * REPLAY_PERIOD_MS_R30; f.featureAvailableAt = f.modelAvailableAt;
        java.util.List<String> v = PitGuardR30.check(f);
        if (v.isEmpty()) return true;
        if (PIT_VIOLATIONS_R30.size() < PIT_QUEUE_CAP_R30)
            for (String code : v) PIT_VIOLATIONS_R30.add(new Object[] {spec.ast.toString().hashCode() + ":" + spec.position, target, code, "REPLAY"});
        return false;
    }

    // ---------------------------------------------------------------- R30-B03-06 unified evaluation entry
    /** The single replay scoring entry: one walk-forward pass and the score of {@code role} (H_TRAIN, H_SELECT or
     * H_CONFIRM). H_CONFIRM is read only through {@link HoldoutLedgerR27#confirm} (once per candidate and dataset hash). */
    public static ReplayScoreR27 evaluate(PolicySpecR27 spec, EvalContextR27 ctx, String role, double tau, HoldoutLedgerR27 ledger) {
        Trace tr = evaluateTrace(spec, ctx, role, tau, ledger);
        SplitR27 sp = ctx.split;
        int from = SplitR27.TRAIN.equals(role) ? sp.trainFrom : SplitR27.SELECT.equals(role) ? sp.selectFrom : sp.holdoutFrom;
        return ReplayScoreR27.of(ReplayScoreR27.storedSplit(role), tr, from, tr.to);
    }

    /** Role-checked trace used by the real selection/halving path and by evaluate(). Low-level run() also serves
     * live prediction and synthetic ABI probes, which do not carry a research split. */
    public static Trace evaluateTrace(PolicySpecR27 spec, EvalContextR27 ctx, String role, double tau, HoldoutLedgerR27 ledger) {
        return evaluateTrace(spec,ctx,role,tau,ledger,spec.policyHash(),false);
    }
    /** Independently frozen controls have their own experiment identity (including label-view seed and fitted
     * temperature). They do not overwrite a main candidate's reservation or spend its exposure budget. */
    public static Trace confirmTrace(PolicySpecR27 spec, EvalContextR27 ctx, double tau, HoldoutLedgerR27 ledger, String experimentId, boolean control) {
        if (!control && !spec.policyHash().equals(experimentId) || control && !experimentId.startsWith("CONTROL_"))
            throw new IllegalArgumentException("R30_CONFIRM_EXPERIMENT_IDENTITY");
        return evaluateTrace(spec,ctx,SplitR27.CONFIRM,tau,ledger,experimentId,control);
    }
    public static Trace selectTraceWithProbabilities(PolicySpecR27 spec,EvalContextR27 ctx,double tau){
        return evaluateTrace(spec,ctx,SplitR27.SELECT,tau,null,spec.policyHash(),false,true);
    }
    private static Trace evaluateTrace(PolicySpecR27 spec,EvalContextR27 ctx,String role,double tau,HoldoutLedgerR27 ledger,String experimentId,boolean control){
        return evaluateTrace(spec,ctx,role,tau,ledger,experimentId,control,false);
    }
    private static Trace evaluateTrace(PolicySpecR27 spec, EvalContextR27 ctx, String role, double tau, HoldoutLedgerR27 ledger, String experimentId, boolean control,boolean capture) {
        SplitR27 sp = ctx.split; int to;
        if (SplitR27.TRAIN.equals(role)) to = sp.trainTo;
        else if (SplitR27.SELECT.equals(role)) to = sp.selectTo;
        else if (SplitR27.CONFIRM.equals(role) || SplitR27.HOLDOUT.equals(role)) {
            if (!sp.holdoutAvailable) throw new IllegalStateException("R30_CONFIRM_UNAVAILABLE");
            if (ledger == null) throw new IllegalStateException("R30_CONFIRM_WITHOUT_LEDGER");
            checkEvolutionRangeR30(sp.holdoutTo); // refuse before spending or committing an exposure
            ledger.confirm(experimentId, ctx.data.datasetHash, sp.holdoutBlock, sp.holdoutFrom, sp.holdoutTo, control);
            to = sp.holdoutTo;
        } else throw new IllegalArgumentException("R30_UNKNOWN_ROLE:" + role);
        boolean sealed=SplitR27.CONFIRM.equals(role)||SplitR27.HOLDOUT.equals(role);
        try(PolicyAstR27.ScopedScoresR31 scores=ctx.borrowScoresR24(spec, to)){
            return runInputR31(spec,scores,ctx.data,ctx.labels,tau,sp.trainFrom,to,capture,
                    SplitR27.SELECT.equals(role)?sp.trainTo:-1,false,null,sealed&&sp.isolated()?sp:null);
        }
    }

    public static double[] scores(PolicySpecR27 spec, FeatureCacheR27 f) { return PolicyAstR27.eval(spec.ast, f, spec.position); }

    /** Fits the softmax temperature on H_TRAIN rows by grid search on log-loss (bias held at zero). */
    public static double fitTemperature(PolicySpecR27 spec, double[] scores, int[][] labels, int trainFrom, int trainTo) {
        checkEvolutionRangeR30(trainTo);
        try(PolicyAstR27.ScopedScoresR31 input=PolicyAstR27.ScopedScoresR31.legacy(scores)){return fitTemperatureScopedR31(spec,input,labels,trainFrom,trainTo);}
    }
    static double fitTemperatureScopedR31(PolicySpecR27 spec,PolicyAstR27.ScoreInputR31 scores,int[][] labels,int trainFrom,int trainTo){
        return fitTemperatureScopedR31(spec,scores,labels,trainFrom,trainTo,null);
    }
    static double fitTemperatureScopedR31(PolicySpecR27 spec,PolicyAstR27.ScoreInputR31 scores,int[][] labels,int trainFrom,int trainTo,ReplayDatasetR27 source){
        return fitTemperatureScopedR31(spec,scores,labels,trainFrom,trainTo,source,null);
    }
    static double fitTemperatureScopedR31(PolicySpecR27 spec,PolicyAstR27.ScoreInputR31 scores,
            int[][] labels,int trainFrom,int trainTo,ReplayDatasetR27 source,int[] selectedCount){
        return fitTemperatureScopedR31(spec,scores,labels,trainFrom,trainTo,source,selectedCount,null);
    }
    /** Optional TRAIN-only audit. Expose the exact losses used by the existing
     * fit, with no second scoring pass and no new search degree of freedom. */
    static double fitTemperatureScopedR31(PolicySpecR27 spec,PolicyAstR27.ScoreInputR31 scores,
            int[][] labels,int trainFrom,int trainTo,ReplayDatasetR27 source,int[] selectedCount,
            double[] losses) {
        if(losses!=null && losses.length!=TEMPERATURES.length)throw new IllegalArgumentException("TEMPERATURE_GRID");
        if(selectedCount!=null)selectedCount[0]=0;
        checkEvolutionRangeR30(trainTo);
        if(SetIntersectionPolicyR30.exact(spec))return 1;
        if (!spec.fitTemperature) return spec.temperature;
        double best = spec.temperature, bestLoss = Double.POSITIVE_INFINITY; double[] z = new double[10], p = new double[10];
        int grid=0;
        for (double mult : TEMPERATURES) {
            double tau = spec.temperature * mult, loss = 0; int n = 0;
            for (int t = trainFrom; t < trainTo; t++) {
                if((t&127)==0)CooperativeContinuationR26.poll();
                if (source!=null&&!source.causal.label(t))continue;
                if (!logitsR24(spec.ast,scores,t,z)) continue;
                if(RankResponseR24.unit(spec.ast,tau,null))scores.copyRow(t,p);else softmax(z, tau, null, p);
                loss -= Math.log(Math.max(1e-12, p[labels[t][spec.position - 1] - 1])); n++;
            }
            if(losses!=null)losses[grid++]=n>0?loss/n:Double.NaN;
            if (n > 0 && loss / n < bestLoss - 1e-12) { bestLoss = loss / n; best = tau; if(selectedCount!=null)selectedCount[0]=n; }
        }
        return best;
    }

    /** Full pass: rows [0,to) are processed online; outputs are recorded for rows [from,to). */
    public static Trace run(PolicySpecR27 spec, FeatureCacheR27 f, int[][] labels, double temperature, int from, int to) {
        checkEvolutionRangeR30(to);
        try(PolicyAstR27.ScopedScoresR31 scores=PolicyAstR27.evalLabeledR24(spec.ast, f, spec.position, labels, to)){return runInputR31(spec,scores,f.data,labels,temperature,from,to,false);}
    }

    public static Trace run(PolicySpecR27 spec,double[] scores,ReplayDatasetR27 data,int[][] labels,double temperature,int from,int to){
        return run(spec,scores,data,labels,temperature,from,to,false);
    }
    private static Trace run(PolicySpecR27 spec, double[] scores, ReplayDatasetR27 data, int[][] labels, double temperature, int from, int to,boolean capture) {
        checkEvolutionRangeR30(to);
        // A plain array does not bind the labels which trained the two branches.
        if (BranchUpdateR24.present(spec.ast)||PermutationLearnerR24.present(spec.ast)) {
            try (FeatureCacheR27 f = new FeatureCacheR27(data);
                 PolicyAstR27.ScopedScoresR31 in = PolicyAstR27.evalLabeledR24(spec.ast, f, spec.position, labels, to)) {
                return runInputR31(spec, in, data, labels, temperature, from, to, capture);
            }
        }
        try(PolicyAstR27.ScopedScoresR31 input=PolicyAstR27.ScopedScoresR31.legacy(scores)){return runInputR31(spec,input,data,labels,temperature,from,to,capture);}
    }
    static Trace runScopedR31(PolicySpecR27 spec,PolicyAstR27.ScoreInputR31 scores,ReplayDatasetR27 data,int[][] labels,double temperature,int from,int to){return runInputR31(spec,scores,data,labels,temperature,from,to,false);}
    static Trace runBirthProbeR341(PolicySpecR27 spec, PolicyAstR27.ScoreInputR31 scores,
            ReplayDatasetR27 data, int from, int to) {
        return runInputR31(spec, scores, data, data.draws, spec.temperature, from, to, true);
    }
    /** Same causal selector in ordinary replay and resumable component studies. */
    static final class SelectorStateR31 {
        final PolicySpecR27 spec;final double[] ring=new double[QUANTILE_WINDOW];int filled,head;
        final ScoreCalendarR24 calendar;
        final RuleProgramR24.Frame frame;
        BoardTimingR24 joint;
        final ScoreCalendarR24 origin;
        final double[] baseline;
        SelectorStateR31(PolicySpecR27 spec){
            this.spec=spec;
            calendar=RuleProgramR24.timed(spec)?new ScoreCalendarR24():null;
            origin=BoardTimingR24.uses(spec)?new ScoreCalendarR24():null;
            baseline=origin==null?null:new double[QUANTILE_WINDOW];
            frame=origin==null&&RuleProgramR24.uses(spec)?new RuleProgramR24.Frame(spec.program.inputs()):null;
        }
        void beginRow(ReplayDatasetR27 d,int row){
            if(joint!=null)joint.advance(row);
            if(frame!=null&&spec.program.needsDraws())frame.bind(d,row);
            if(!d.causal.reset(row))return;
            // Only the independent mass history can cross a label delay.
            // Every real gap clears it. Bias, features and labels are separate.
            if(calendar!=null&&d.consecutive(row,1))return;
            filled=head=0;
            if(calendar!=null){calendar.clear();Arrays.fill(ring,0);}
            if(origin!=null){origin.clear();Arrays.fill(baseline,0);}
        }
        void beforeResume(ReplayDatasetR27 d,int cursor){
            if(calendar!=null)calendar.beforeResume(head,filled,d,cursor);
        }
        boolean step(long ordinal,double mass){return step(ordinal,mass,null);}
        private static double rankMass(double mass){
            if(!Double.isFinite(mass)||mass<0||mass>1+1e-12)throw new IllegalArgumentException("R24_SCORE_DOMAIN");
            return Math.min(1,mass);
        }
        private void append(double mass){
            ring[head]=mass;head=(head+1)%QUANTILE_WINDOW;filled=Math.min(QUANTILE_WINDOW,filled+1);
        }
        void scorePrefix(long ordinal,double mass){
            if(spec.rule!=PolicySpecR27.Rule.SCORE_QUANTILE||BoardMatchedR24.root(spec.ast)||spec.program!=null)
                throw new IllegalArgumentException("R24_DEPENDENT_SCORE_PREFIX");
            mass=rankMass(mass);
            calendar.stampOnly(ordinal,mass,head,filled);
            append(mass);
        }
        boolean step(long ordinal,double mass,double[] probabilities){
            boolean act;
            switch(spec.rule){
                case ALWAYS:act=true;break;
                case RANDOM:long gate=spec.ast.toString().hashCode()*0x9E3779B97F4A7C15L;act=unit(gate^(ordinal*0xBF58476D1CE4E5B9L))<spec.rate;break;
                case CONDITIONAL:
                    if(origin!=null){
                        if(joint==null||joint.last<0||joint.d.ordinals[joint.last]!=ordinal)
                            throw new IllegalStateException("R24_JOINT_CLOCK_REQUIRED");
                        double priority=joint.utility(joint.last,mass);
                        double raw=Math.min(1.,mass);
                        boolean reference=origin.decide(ordinal,raw,baseline,head,filled,spec.rate);
                        baseline[head]=raw;
                        boolean ranked=calendar.decide(ordinal,priority,ring,head,filled,spec.rate);
                        act=joint.accept(ranked,reference);
                        mass=priority;
                        break;
                    }
                    mass=Math.min(1,mass);
                    // Compute both decisions from exactly the same prior ring.
                    // evaluate advances the clock, preview must precede it.
                    boolean original=spec.program.anchored()
                            &&calendar.preview(ordinal,mass,ring,head,filled,OpportunityClockR24.RATE);
                    act=calendar.evaluate(frame,ordinal,mass,probabilities,ring,head,filled)
                            &&(!spec.program.needsDraws()||frame.available(ordinal))&&spec.program.choose(frame.x,original);
                    break;
                case SCORE_QUANTILE:
                    mass=rankMass(mass);
                    act=calendar.decide(ordinal,mass,ring,head,filled,spec.rate);
                    break;
                case QUANTILE:int below=0;for(int i=0;i<filled;i++)if(ring[i]<mass)below++;act=filled>=50&&below>=(1-spec.rate)*filled;break;
                default:act=mass-StatsR27.BASE>=spec.threshold;break;
            }
            if(RuleProgramR24.ring(spec))append(mass);
            return act;
        }
        Map<String,Object> snapshot(){
            if(origin!=null)throw new IllegalStateException("R24_JOINT_FULL_PREFIX_REQUIRED");
            Map<String,Object> m=new LinkedHashMap<>();m.put("policy",spec.policyHash());m.put("filled",filled);m.put("head",head);m.put("ring",ring.clone());if(calendar!=null)calendar.write(m);return m;}
        void restore(Map<?,?> m){
            if(origin!=null)throw new IllegalStateException("R24_JOINT_FULL_PREFIX_REQUIRED");
            if(m==null||!spec.policyHash().equals(m.get("policy"))||!(m.get("filled") instanceof Number)||!(m.get("head") instanceof Number)||!(m.get("ring") instanceof List))throw new IllegalArgumentException("PAIRED_SELECTOR_STATE_IDENTITY");
            int f=((Number)m.get("filled")).intValue(),h=((Number)m.get("head")).intValue();List<?> values=(List<?>)m.get("ring");
            if(f<0||f>QUANTILE_WINDOW||h<0||h>=QUANTILE_WINDOW||values.size()!=QUANTILE_WINDOW||(f<QUANTILE_WINDOW&&h!=f))throw new IllegalArgumentException("PAIRED_SELECTOR_STATE_CURSOR");
            for(int i=0;i<ring.length;i++){Object value=values.get(i);if(!(value instanceof Number))throw new IllegalArgumentException("PAIRED_SELECTOR_STATE_VALUE");double v=((Number)value).doubleValue();if(!Double.isFinite(v)||v<0||v>1)throw new IllegalArgumentException("PAIRED_SELECTOR_STATE_VALUE");ring[i]=v;}
            if(calendar!=null){
                if(!(((Number)m.get("filled")).doubleValue()==f&&((Number)m.get("head")).doubleValue()==h))
                    throw new IllegalArgumentException("R24_SCORE_CURSOR");
                for(int j=f;j<ring.length;j++)if(ring[j]!=0)throw new IllegalArgumentException("R24_SCORE_TAIL");
                calendar.read(m,h,f);
            }
            else if(m.containsKey(ScoreCalendarR24.KEY))throw new IllegalArgumentException("PAIRED_SELECTOR_TYPE");
            filled=f;head=h;
        }
    }
    private static Trace runInputR31(PolicySpecR27 spec,PolicyAstR27.ScoreInputR31 scores,ReplayDatasetR27 data,int[][] labels,double temperature,int from,int to,boolean capture){
        return runInputR31(spec,scores,data,labels,temperature,from,to,capture,-1);
    }
    private static Trace runInputR31(PolicySpecR27 spec,PolicyAstR27.ScoreInputR31 scores,ReplayDatasetR27 data,
            int[][] labels,double temperature,int from,int to,boolean capture,int trainingEnd){
        return runInputR31(spec,scores,data,labels,temperature,from,to,capture,trainingEnd,false);
    }
    // Parent traces used only for the probability-average control of a
    // score-clock fusion. A skipped row can carry its pre-draw probability
    // vector here but cannot contribute a hit, loss, online update or fee.
    /**
     * Several selectors, a single score graph. No shared selector state,
     * bias, mask, hits or receipts. Either one TRAIN replay after the
     * formation cut, or one SELECT panel. A cold read opens a new loan.
     */
    static final class RulePassR24 implements AutoCloseable {
        private final EvalContextR27 context;
        private final PolicySpecR27 parent;
        private final double tau;
        private final boolean train;
        private final PolicyAstR27.ScopedScoresR31 input;
        private boolean closed;
        private int uses;
        private final long publication;
        RulePassR24(EvalContextR27 context,PolicySpecR27 parent,double tau,boolean train){
            // Only the ten-position training path has a single archived
            // publication for both rule decisions. A single-position model
            // or an unverified score table is still not a rule input.
            boolean board=train&&tau==1.&&parent.ast.modelPositions==1023&&BoardProgramR24.root(parent)
                    &&BoardProgramR24.contract(parent)&&BoardNeuralR24.member(parent.ast);
            if(context.labels!=context.data.draws||!Double.isFinite(tau)||tau<=0||
                    parent.ast.modelPositions!=0&&!board||SetIntersectionPolicyR30.exact(parent))
                throw new IllegalArgumentException("R24_RULE_INPUT");
            this.context=context;this.parent=parent;this.tau=tau;this.train=train;
            publication=context.cache.modelSourceVersion();
            input=context.borrowScoresR24(parent,train?context.split.trainTo:context.split.selectTo);
            if(board&&(input.board==null||changed())){
                input.close();
                throw new ModelSurfaceProviderR30.Blocked("BOARD_RULE_PUBLICATION_CHANGED");
            }
        }
        private boolean changed(){
            return parent.ast.modelPositions!=0&&publication!=context.cache.modelSourceVersion();
        }
        private void checkVersion(){
            if(changed())throw new ModelSurfaceProviderR30.Blocked("BOARD_RULE_PUBLICATION_CHANGED");
        }
        Trace apply(PolicySpecR27 rule){
            if(closed)throw new IllegalStateException("R24_RULE_CLOSED");
            if(rule.position!=parent.position||!parent.ast.equals(rule.ast)
                    ||rule.lr!=parent.lr||rule.forget!=parent.forget
                    ||rule.temperature!=parent.temperature||rule.fitTemperature!=parent.fitTemperature
                    ||SetIntersectionPolicyR30.exact(rule)||context.labels!=context.data.draws)
                throw new IllegalArgumentException("R24_RULE_MISMATCH");
            checkVersion();
            var s=context.split;
            uses++;
            var result=runInputR31(rule,input,context.data,context.labels,tau,s.trainFrom,
                    train?s.trainTo:s.selectTo,train,s.trainTo,train);
            checkVersion();
            return result;
        }
        BoardFieldR24.Tape fieldRows(){
            if(closed||!train||!BoardProgramR24.root(parent)||input.board==null)
                throw new IllegalArgumentException("BOARD_RULE_PANEL");
            checkVersion();
            return input.board;
        }
        int uses(){return uses;}
        public void close(){if(!closed){closed=true;input.close();}}
    }

    static Trace ruleTrainR24(PolicySpecR27 spec,EvalContextR27 ctx,double tau,int end){
        if(ctx.labels!=ctx.data.draws||end<=ctx.split.trainFrom||end>ctx.split.trainTo)
            throw new IllegalArgumentException("R24_RULE_SCOPE");
        try(var scores=ctx.borrowScoresR24(spec,end)){
            return runInputR31(spec,scores,ctx.data,ctx.labels,tau,ctx.split.trainFrom,end,true,end,true);
        }
    }
    static Trace controlScoresR24(PolicySpecR27 spec,EvalContextR27 ctx){
        SplitR27 sp=ctx.split;
        double tau=ctx.temperature(spec);
        try(var scores=ctx.borrowScoresR24(spec,sp.selectTo)){
            return runInputR31(spec,scores,ctx.data,ctx.labels,tau,
                    sp.trainFrom,sp.selectTo,true,sp.trainTo,true);
        }
    }
    private static Trace runInputR31(PolicySpecR27 spec,PolicyAstR27.ScoreInputR31 scores,ReplayDatasetR27 data,
            int[][] labels,double temperature,int from,int to,boolean capture,int trainingEnd,boolean average){
        return runInputR31(spec,scores,data,labels,temperature,from,to,capture,trainingEnd,average,null);
    }
    // The durable signature is a sorted set. A live comparison additionally
    // needs the original third-ranked digit. Capture it before sorting and
    // never infer a rank from a serialized action set.
    static Trace rankedControlR24(PolicySpecR27 spec,PolicyAstR27.ScoreInputR31 scores,ReplayDatasetR27 data,
            int[][] labels,double temperature,int from,int to,byte[] third){
        if(third==null||third.length!=to)throw new IllegalArgumentException("R24_RANKED_CONTROL_SCOPE");
        Arrays.fill(third,(byte)-1);
        return runInputR31(spec,scores,data,labels,temperature,from,to,false,-1,false,third);
    }
    private static Trace runInputR31(PolicySpecR27 spec,PolicyAstR27.ScoreInputR31 scores,ReplayDatasetR27 data,
            int[][] labels,double temperature,int from,int to,boolean capture,int trainingEnd,boolean average,byte[] third){
        return runInputR31(spec,scores,data,labels,temperature,from,to,capture,trainingEnd,average,third,null);
    }
    private static Trace runInputR31(PolicySpecR27 spec,PolicyAstR27.ScoreInputR31 scores,ReplayDatasetR27 data,
            int[][] labels,double temperature,int from,int to,boolean capture,int trainingEnd,boolean average,byte[] third,SplitR27 folds){
        checkEvolutionRangeR30(to);
        BoardFieldR24.Tape field=scores instanceof PolicyAstR27.ScopedScoresR31?
                ((PolicyAstR27.ScopedScoresR31)scores).board:null;
        if(BoardProgramR24.root(spec)||spec.position==0||field!=null){
            if(!BoardProgramR24.contract(spec)||!BoardProgramR24.root(spec)||field==null||
                    field.position.length<to||temperature!=1)
                throw new IllegalArgumentException("R24_FIELD_SCORE_SCOPE");
        }
        Trace tr = new Trace(data.size(), from, to, spec.position, temperature,capture);
        FoldStudyR35.Clock clock=folds==null?null:new FoldStudyR35.Clock(data,folds,tr);
        if(field!=null&&field.originalSite!=null&&!BoardBlendR24.blend(spec.ast)&&BoardRoutingR24.member(spec.ast))
            tr.routing=new BoardRoutingR24.Impact();
        if(field!=null&&field.order!=null)tr.order=new BoardOrderAuditR24();
        if(field!=null&&field.reasons!=null&&BoardMatchedR24.root(spec.ast))
            tr.switchReasons=Arrays.copyOf(field.reasons,to);
        // The serving trace includes the fitting prefix for stateful
        // training. Comparisons in a SELECT report start only after it.
        tr.auditFrom=Math.max(from,trainingEnd);
        if(trainingEnd>=0){
            tr.changedTrainingStepsR24=0;
            if(tr.auditFrom<to)tr.selectLossR35=new double[to-tr.auditFrom];
        }
        double[] z = new double[10], p = new double[10]; int[] order = new int[10],sortedK3=new int[3],guardK3=new int[3];
        SelectorStateR31 selector=new SelectorStateR31(spec);
        if(selector.origin!=null)selector.joint=new BoardTimingR24(spec.program.joint,data,labels,field);
        // Only the last live row is observable here. Scores before it
        // still run the complete model, causal clock, probability and PIT
        // checks. Their unused quantile votes have no feedback edge.
        final boolean singleVote=field!=null&&from==to-1&&to==data.size()&&data.causal.placeholder(from)
                &&spec.rule==PolicySpecR27.Rule.SCORE_QUANTILE&&spec.program==null&&!BoardMatchedR24.root(spec.ast)
                &&trainingEnd<0&&!capture&&!average&&third==null;
        for (int t = 0; t < to; t++) {
            if((t&31)==0)CooperativeContinuationR26.poll();
            if(clock!=null)clock.before(t);
            selector.beginRow(data,t);
            if(data.causal.reset(t))Arrays.fill(tr.bias,0);
            // In the score-only clock, a pre-draw mass is computable even if the
            // target is unavailable. Never use that target for training or credit.
            boolean label=data.causal.label(t);
            if(!label&&selector.calendar==null&&!average)continue;
            if (!logitsR24(spec.ast,scores,t,z)) continue;
            int pos=field==null?spec.position:field.at(t);
            if(field!=null)tr.bind(t,pos);
            int tp=pos-1;
            if(SetIntersectionPolicyR30.exact(spec)||RankResponseR24.unit(spec.ast,temperature,tr.bias))scores.copyRow(t,p);
            else softmax(z, temperature, tr.bias, p);
            if(!label&&average&&selector.calendar==null){
                top3(p,order);
                for(int k=0;k<3;k++)guardK3[k]=order[k]+1;
                Arrays.sort(guardK3);
                if(t>=from&&pitReplaySampleR30(spec,data,t,guardK3,p,pos))tr.probabilityRows[t]=p.clone();
                continue;
            }
            boolean selected=false;
            if(t>=from||RuleProgramR24.ring(spec)){
                top3(p,order);
                if(selector.calendar!=null){
                    for(int k=0;k<3;k++)guardK3[k]=order[k]+1;
                    Arrays.sort(guardK3);
                    if(!pitReplaySampleR30(spec,data,t,guardK3,p,pos))continue;
                }
                double k3mass=p[order[0]]+p[order[1]]+p[order[2]];
                if(singleVote&&t<from)selector.scorePrefix(data.ordinals[t],k3mass);
                else selected=BoardMatchedR24.root(spec.ast)?
                        BoardMatchedR24.choose(selector,data.ordinals[t],p,k3mass,field.parentScore[t]):
                        selector.step(data.ordinals[t],k3mass,p);
            }
            if(!label){
                if(average&&t>=from)tr.probabilityRows[t]=p.clone();
                continue;
            }
            int y = labels[t][tp] - 1;
            if (t >= from) {
                top3(p, order);
                int a = order[0], b = order[1], c = order[2];
                double mass = p[a] + p[b] + p[c];
                boolean act=selected;
                int[] s = sortedK3;s[0]=a;s[1]=b;s[2]=c;Arrays.sort(s);
                // R30-B03-01: a sample failing the PIT guard stays skipped (not counted); the online state still advances.
                guardK3[0]=s[0]+1;guardK3[1]=s[1]+1;guardK3[2]=s[2]+1;
                if (selector.calendar!=null||pitReplaySampleR30(spec, data, t, guardK3, p, pos)) {
                if(tr.probabilityRows!=null)tr.probabilityRows[t]=p.clone();
                if(third!=null)third[t]=(byte)c;
                tr.skipped[t] = false; tr.act[t] = act; tr.k3[t * 3] = s[0]; tr.k3[t * 3 + 1] = s[1]; tr.k3[t * 3 + 2] = s[2];
                boolean h = y == a || y == b || y == c; tr.hit[t] = (byte) (h ? 1 : 0);
                tr.pHit[t] = Math.min(1, mass); tr.pActual[t] = p[y];
                if(tr.selectLossR35!=null&&t>=tr.auditFrom)
                    tr.selectLossR35[t-tr.auditFrom]=FusionStudyR30R1.loss(p,y+1);
                tr.u[t] = act ? (h ? 1 : 0) - StatsR27.BASE : 0;
                if(t>=tr.auditFrom&&tr.routing!=null)tr.routing.count(field,t,labels[t],pos,h,act);
                if(t>=tr.auditFrom&&tr.order!=null)tr.order.add(field,t,labels[t]);
                if (t == to - 1) System.arraycopy(p, 0, tr.lastProbs, 0, 10);
                }
            }
            if(data.causal.placeholder(t))continue;
            // Online update: identical in every segment and in live operation (registered rule).
            if(updateAndCompare(tr.bias,spec.lr,spec.forget,y,p)&&t>=from&&t<trainingEnd){
                tr.changedTrainingStepsR24++;
                LearningStepsR24.observed(t);
            }
        }
        return tr;
    }

    /** Live prediction for the row after the dataset. The caller appends a placeholder row so that the feature
     * cache has a slot; by the PIT invariant its content cannot influence the result. Returns the 10 probabilities
     * at the target position in [0..9], then K3 (3 ints as doubles), then act (0/1). Only dynamic programmes append a physical position at index 14. */
    public static double[] predictNext(PolicySpecR27 spec, FeatureCacheR27 withPlaceholder, double temperature) {
        return predictNext(spec,withPlaceholder,temperature,null);
    }
    static double[] predictNext(PolicySpecR27 spec,FeatureCacheR27 withPlaceholder,double temperature,
                                MatrixWarmR24 prepared) {
        return predictNext(spec,withPlaceholder,temperature,prepared,null);
    }
    static double[] predictNext(PolicySpecR27 spec,FeatureCacheR27 withPlaceholder,double temperature,
                                MatrixWarmR24 prepared,ForecastWindowR24.Capture explanation) {
        return predictNext(spec,withPlaceholder,temperature,prepared,explanation,null);
    }
    static double[] predictNext(PolicySpecR27 spec,FeatureCacheR27 withPlaceholder,double temperature,
                                MatrixWarmR24 prepared,ForecastWindowR24.Capture explanation,BoardFieldR24.Frame[] capture){
        int last = withPlaceholder.data.size() - 1;
        checkEvolutionRangeR30(last+1);
        int[][] labels = withPlaceholder.data.draws;
        Trace tr;try(PolicyAstR27.ScopedScoresR31 scores=prepared==null
                ?PolicyAstR27.evalRealtimeScopedR31(spec.ast,withPlaceholder,spec.position)
                :prepared.input(spec,withPlaceholder)){
            tr=runInputR31(spec,scores,withPlaceholder.data,labels,temperature,last,last+1,false);
            if(explanation!=null&&!tr.skipped[last]&&ForecastWindowR24.tracked(spec.ast))
                explanation.receive(scores.window);
            if(capture!=null){
                capture[0]=tr.skipped[last]||scores.board==null?null:scores.board.last;
                if(capture[0]!=null&&capture[0].selected!=tr.at(last))throw new IllegalStateException("R24_BOARD_FREEZE_HEAD");
            }
        }
        double[] out = new double[spec.position==0?15:14];
        if (tr.skipped[last]) { Arrays.fill(out, Double.NaN); return out; }
        if(spec.position==0)out[14]=tr.at(last);
        System.arraycopy(tr.lastProbs, 0, out, 0, 10);
        out[10] = tr.k3[last * 3]; out[11] = tr.k3[last * 3 + 1]; out[12] = tr.k3[last * 3 + 2]; out[13] = tr.act[last] ? 1 : 0;
        return out;
    }

    // Only new, normalized probability roots opt in. With tau=1
    // and zero bias this reproduces the posterior. Row-standardizing
    // 0.10001 versus 0.09999 would turn estimation noise into conviction.
    // A descendant arithmetic operator restores ordinary score semantics.
    static boolean nativeProbabilityR24(PolicyAstR27.Node root){
        return BoardProgramR24.kind(root.op)||RankTransportR24.kind(root.op)||MatrixProgramR24.head(root.op)||TripleRuleR24.kind(root.op)||LagWordR24.kind(root.op)||RelationCircuitR24.kind(root.op)||OrthogonalPathR24.accepts(root.op)||MotionWordR24.kind(root.op)||FlowPolicyR24.kind(root.op)||RankSurfaceR24.kind(root.op)||ActionSetR24.kind(root.op)||SubsetTransportR24.kind(root.op)||OrbitSpectrumR24.kind(root.op)||DrawAlgebraR24.kind(root.op)||TrajectoryTreeR24.kind(root.op)||SwitchTreeR24.OP.equals(root.op)||ReceiptMatrixR24.supports(root.op)||ReceiptStreamR24.kind(root.op)||SlateCreditR24.OP.equals(root.op)||RankPartitionR24.OP.equals(root.op)||BoundaryRankR24.kind(root.op)||EpisodeRankR24.kind(root.op)||RankResponseR24.kind(root.op);
    }
    static boolean logitsR24(PolicyAstR27.Node root,PolicyAstR27.ScoreInputR31 s,int t,double[] z){
        if(!nativeProbabilityR24(root))return standardizeScopedR31(s,t,z);
        s.copyRow(t,z);return logDistributionR24(z);
    }
    static boolean logitsR24(PolicyAstR27.Node root,double[] scores,int t,double[] z){
        if(!nativeProbabilityR24(root))return standardize(scores,t,z);
        System.arraycopy(scores,t*10,z,0,10);return logDistributionR24(z);
    }
    private static boolean logDistributionR24(double[] z){
        double total=0;
        for(int i=0;i<10;i++){
            if(!(z[i]>0&&z[i]<=1))return false;
            total+=z[i];z[i]=StrictMath.log(z[i]);
        }
        return Math.abs(total-1)<=1.e-9;
    }
    static boolean standardize(double[] s, int t, double[] z) {
        int o = t * 10; double m = 0;
        for (int j = 0; j < 10; j++) { double x = s[o + j]; if (Double.isNaN(x) || Double.isInfinite(x)) return false; m += x; }
        m /= 10; double v = 0;
        for (int j = 0; j < 10; j++) { double d = s[o + j] - m; v += d * d; }
        double sd = Math.sqrt(v / 10);
        for (int j = 0; j < 10; j++) z[j] = sd < 1e-12 ? 0 : (s[o + j] - m) / sd;
        return true;
    }
    static boolean standardizeScopedR31(PolicyAstR27.ScoreInputR31 s,int t,double[] z){
        int o=t*10;double m=0;for(int j=0;j<10;j++){double x=s.at(o+j);if(Double.isNaN(x)||Double.isInfinite(x))return false;m+=x;}m/=10;double v=0;for(int j=0;j<10;j++){double d=s.at(o+j)-m;v+=d*d;}double sd=Math.sqrt(v/10);for(int j=0;j<10;j++)z[j]=sd<1e-12?0:(s.at(o+j)-m)/sd;return true;
    }

    static void updateR24(double[] bias, double lr, double forget, int y, double[] p) {
        updateAndCompare(bias,lr,forget,y,p);
    }
    private static boolean updateAndCompare(double[] bias,double lr,double forget,int y,double[] p){
        boolean changed=false;
        for(int k=0;k<10;k++){
            double before=bias[k];
            bias[k] = bias[k] * (1 - forget) + lr * ((k == y ? 1 : 0) - p[k]);
            changed|=before!=bias[k];
        }
        return changed;
    }

    static void softmax(double[] z, double tau, double[] bias, double[] p) {
        double mx = Double.NEGATIVE_INFINITY;
        for (int j = 0; j < 10; j++) { p[j] = tau * z[j] + (bias == null ? 0 : bias[j]); mx = Math.max(mx, p[j]); }
        double sum = 0;
        for (int j = 0; j < 10; j++) { p[j] = Math.exp(p[j] - mx); sum += p[j]; }
        for (int j = 0; j < 10; j++) p[j] /= sum;
    }

    /** Stable top-3 (ties → lower number). */
    static void top3(double[] p, int[] order) {
        for (int i = 0; i < 10; i++) order[i] = i;
        for (int i = 0; i < 3; i++) {
            int best = i;
            for (int j = i + 1; j < 10; j++) if (p[order[j]] > p[order[best]] || (p[order[j]] == p[order[best]] && order[j] < order[best])) best = j;
            int x = order[i]; order[i] = order[best]; order[best] = x;
        }
    }

    static double unit(long z) { z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L; z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL; z ^= z >>> 31; return (z >>> 11) * 0x1.0p-53; }

    /** Labels permuted within each segment over [from,to) (shuffled-label control, docs/05 5.7). Rows elsewhere keep real labels. */
    public static int[][] shuffledLabels(ReplayDatasetR27 d, int from, int to, long seed) {
        int[][] l = new int[d.size()][];
        System.arraycopy(d.draws,0,l,0,d.size());
        StatsR27.SplitMix rng = new StatsR27.SplitMix(seed);
        int s = from;
        while (s < to) {
            int e = s; while (e < to && d.segment[e] == d.segment[s]) { if((e&255)==0) CooperativeContinuationR26.poll(); e++; }
            for (int i = e - 1; i > s; i--) { if((i&255)==0) CooperativeContinuationR26.poll(); int j = s + rng.nextInt(i - s + 1); int[] x = l[i]; l[i] = l[j]; l[j] = x; }
            s = e;
        }
        return l;
    }
    /** Permute complete control draw rows, so features and outcomes share one synthetic history. */
    public static ReplayDatasetR27 shuffledDataset(ReplayDatasetR27 d, int from, int to, long seed) {
        return d.withDraws(shuffledLabels(d,from,to,seed));
    }
}
