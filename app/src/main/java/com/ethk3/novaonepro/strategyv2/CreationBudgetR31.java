package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * R31-B07-C03: finite creation budget of one evolution loop. It is a deterministic ledger, persisted in the loop
 * snapshot, so an allocation, its seed, the funnel and operator credit are identical before and after a restart.
 *
 * <ul>
 * <li>Allocation keeps a minimum exploration for every available family inside the round budget; a family that
 * cannot run carries its dependency reason instead of silently starving. Device pressure shrinks the slice,
 * never removes the minimum of a family.</li>
 * <li>The funnel is one row per family: attempts / contract_valid / unique / duplicate / replayed / dev_survivor /
 * confirm_queued, plus deferred and cost units, so a large attempt count cannot hide where candidates stop.</li>
 * <li>Operator credit is paired development gain minus cost, booked once per parent/child experiment key; a sparse
 * operator (support below {@link #MIN_CREDIT_SUPPORT}) stays at the exploration prior (0), never a fabricated gain.</li>
 * <li>Replay admission is charged in deterministic cost units (program size x evaluated rows); the generation total
 * never exceeds {@link #generationCostUnits} and no single slice exceeds {@link #sliceCostUnits}, so an expensive,
 * low-value candidate is deferred with a reason while research continues in the next generation.</li>
 * </ul>
 */
public final class CreationBudgetR31 {
    private static final String LEGACY = "R31_CREATION_BUDGET_V1";
    public static final String VERSION = "R35_CREATION_BUDGET_V2";
    public static final int MIN_CREDIT_SUPPORT = 3;
    public static final String[] STAGES = {"attempts", "contractValid", "unique", "duplicate", "replayed", "deferred", "devSurvivor", "confirmQueued", "costUnits", "rounds"};

    public final long seed;
    public final long generationCostUnits, sliceCostUnits;
    private final Map<String, long[]> funnel = new TreeMap<>();
    private final Map<String, String> dependency = new TreeMap<>();
    CreditBookR35 credit=new CreditBookR35();
    void scopeR35(EvalContextR27 ctx,String commit){credit.bind(CreditBookR35.scope(ctx,commit));}
    private long spentThisGeneration, deferredTotal, duplicateCreditRefusals;
    private int allocationGeneration = -1;
    // Paid study arms and actual candidate replays share one cap. Legacy
    // cursors have a known total but cannot prove which work paid it.
    private long openingCostR35, replayCostR35, studyCostR35, legacyCostR35, largestSliceR35;
    long replayCostR35(){return replayCostR35;}
    long studyCostR35(){return studyCostR35;}
    long legacyCostR35(){return legacyCostR35;}
    long openingCostR35(){return openingCostR35;}
    private final Map<String, Integer> lastAllocation = new TreeMap<>();

    public CreationBudgetR31(long seed, long generationCostUnits, long sliceCostUnits) {
        if (generationCostUnits <= 0 || sliceCostUnits <= 0 || sliceCostUnits > generationCostUnits) throw new IllegalArgumentException("R31_CREATION_BUDGET_LIMITS");
        this.seed = seed; this.generationCostUnits = generationCostUnits; this.sliceCostUnits = sliceCostUnits;
    }

    private long[] row(String family) {
        long[] r = funnel.get(family);
        if (r == null) { r = new long[STAGES.length]; funnel.put(family, r); }
        return r;
    }
    private static int stage(String name) { for (int i = 0; i < STAGES.length; i++) if (STAGES[i].equals(name)) return i; throw new IllegalArgumentException("R31_FUNNEL_STAGE:" + name); }
    public void record(String family, String stage, long amount) { if (amount < 0) throw new IllegalArgumentException("R31_FUNNEL_NEGATIVE"); int column=stage(stage);long[] r=row(family == null ? "UNKNOWN" : family);
        r[column]=Math.addExact(r[column],amount); }
    public long count(String family, String stage) { long[] r = funnel.get(family); return r == null ? 0 : r[stage(stage)]; }
    public long total(String stage) { int i = stage(stage); long n = 0; for (long[] r : funnel.values()) n = Math.addExact(n,r[i]); return n; }
    public String dependencyReason(String family) { return dependency.getOrDefault(family, ""); }

    /**
     * Allocates `total` proposals of one generation. Each available family first receives `minimum` (at least one
     * under pressure), the remainder follows completed credit (bounded at 4x minimum per family) and then a fixed
     * seeded rotation, so the result depends only on (seed, generation, inputs). `pressure` in [0,1) shrinks the
     * total proportionally; it never removes a family. Without `fill` the unassigned remainder is left to the
     * operator stage (mutation/crossover/fusion/experts) of the same generation.
     */
    public Map<String, Integer> allocate(int generation, List<String> families, Map<String, String> unavailable, Map<String, Integer> credit, int total, int minimum, double pressure, boolean fill) {
        if(generation<0||generation<allocationGeneration)throw new IllegalArgumentException("R35_CREATION_STALE_GENERATION");
        if(replayRoom!=null)throw new IllegalStateException("R35_CREATION_RESERVATION_OPEN");
        if (!(pressure >= 0 && pressure < 1)) throw new IllegalArgumentException("R31_CREATION_PRESSURE");
        Map<String, Integer> out = new LinkedHashMap<>(); List<String> available = new ArrayList<>();
        for (String f : families) {
            String reason = unavailable == null ? null : unavailable.get(f);
            if (reason != null && !reason.isEmpty()) { dependency.put(f, reason); out.put(f, 0); row(f); }
            else { dependency.remove(f); available.add(f); }
        }
        // A configured zero minimum stays zero; a positive minimum shrinks under pressure but never below one.
        int floor = minimum <= 0 ? 0 : Math.max(1, (int) Math.floor(minimum * (1 - pressure)));
        int budget = Math.max(floor * available.size(), (int) Math.floor(total * (1 - pressure)));
        for (String f : available) out.put(f, floor);
        int rest = budget - floor * available.size(); long creditSum = 0;
        if (credit != null) for (Integer c : credit.values()) creditSum += Math.max(0, c == null ? 0 : c); // denominator: every credited family, control included
        int remaining = rest;
        if (creditSum > 0) for (String f : available) {
            int bonus = (int) Math.min(Math.min(floor * 4L, remaining), Math.round(rest * Math.max(0, credit.getOrDefault(f, 0)) / (double) creditSum));
            out.put(f, out.get(f) + bonus); remaining -= bonus;
        }
        int assigned = 0; for (String f : available) assigned += out.get(f);
        if (fill && !available.isEmpty()) {
            StatsR27.SplitMix rotation = new StatsR27.SplitMix(seed ^ (generation * 0x9E3779B97F4A7C15L));
            int start = rotation.nextInt(available.size());
            for (int i = 0; assigned < budget; i++, assigned++) { String f = available.get((start + i) % available.size()); out.put(f, out.get(f) + 1); }
        }
        if(generation!=allocationGeneration){
            resetChargesR35();
            for (String f : available) record(f, "rounds", 1);
        }
        allocationGeneration = generation; lastAllocation.clear(); lastAllocation.putAll(out);
        return Collections.unmodifiableMap(out);
    }
    /** Commission actual executable I09 branches at the same budget.
     * Unspent capacity first. Only a discretionary unit can be reassigned.
     * A pressured minimum of zero and the ordinary family cap are binding. */
    Map<String,Integer> reserveMechanisms(Map<String,Integer> neutral,int total,int minimum,double pressure,int proposals){
        if(!lastAllocation.equals(neutral)||proposals<0)throw new IllegalArgumentException("R24_ALLOCATION_BASELINE");
        String f=MechanismStudyR24.GENERATOR;
        if(proposals==0||minimum<=0||!neutral.containsKey(f))return neutral;
        int floor=Math.max(1,(int)Math.floor(minimum*(1-pressure)));
        int limit=Math.max(floor*neutral.size(),(int)Math.floor(total*(1-pressure)));
        int remaining=limit;
        for(int n:neutral.values())remaining-=n;
        for(int i=0;i<proposals&&lastAllocation.get(f)<floor*5;i++){
            if(remaining>0)remaining--;
            else{
                String donor=null;int largest=floor;
                for(Map.Entry<String,Integer> e:lastAllocation.entrySet())
                    if(!e.getKey().equals(f)&&e.getValue()>largest){largest=e.getValue();donor=e.getKey();}
                if(donor==null)break;
                lastAllocation.put(donor,largest-1);
            }
            lastAllocation.put(f,lastAllocation.get(f)+1);
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(lastAllocation));
    }
    public Map<String, Integer> lastAllocation() { return Collections.unmodifiableMap(lastAllocation); }
    public int allocationGeneration() { return allocationGeneration; }

    /** Deterministic replay cost of one candidate. */
    public static long costUnits(PolicySpecR27 spec, int rows) {
        long size=Math.max(1,spec.ast.size());
        if(BoardProgramR24.root(spec)||RankTransportR24.present(spec.ast)||MatrixProgramR24.present(spec.ast)||TripleRuleR24.present(spec.ast)||LagWordR24.present(spec.ast)||RelationCircuitR24.present(spec.ast)||OrthogonalPathR24.uses(spec.ast)||MotionWordR24.present(spec.ast)||FlowPolicyR24.present(spec.ast)||RankSurfaceR24.present(spec.ast)||ActionSetR24.present(spec.ast)||RankTableR24.present(spec.ast)||SwitchTreeR24.present(spec.ast)||ReceiptMatrixR24.present(spec.ast)||ReceiptStreamR24.present(spec.ast)||SlateCreditR24.present(spec.ast)||RankPartitionR24.present(spec.ast)||BoundaryRankR24.present(spec.ast)||TrajectoryTreeR24.present(spec.ast)||SubsetTransportR24.present(spec.ast)||OrbitSpectrumR24.present(spec.ast)||BondForecastR24.present(spec.ast)||ArrivalPathR24.present(spec.ast)||RankResponseR24.present(spec.ast)||EpisodeRankR24.present(spec.ast)){
            for(PolicyAstR27.Node node:PolicyAstR27.nodes(spec.ast)){
                if(ActionSetR24.kind(node.op))size+=ActionSetR24.units(node.op);
                if(RankTableR24.OP.equals(node.op))size+=RankTableR24.WORK;
                if(SwitchTreeR24.OP.equals(node.op))size+=SwitchTreeR24.WORK;
                if(ReceiptMatrixR24.supports(node.op))size+=ReceiptMatrixR24.WORK;
                if(ReceiptStreamR24.kind(node.op))size+=ReceiptStreamR24.WORK;
                if(BoardProgramR24.kind(node.op))size+=(BoardBlendR24.blend(node)?3L:1L)*
                        (BoardEpochR24.units(node)+BoardScalePathR24.cost(node));
                size+=SiteContrastR24.arms(node)*SiteContrastR24.WORK;
                size+=PermutationCreditR24.arms(node)*PermutationCreditR24.WORK;
                if(BoardMatchedR24.member(node))size+=(BoardBlendR24.blend(node)?2L:1L)*(BoardSignalR24.WORK+4096L);
                if(BoardSignalR24.member(node))size+=(BoardBlendR24.blend(node)?2L:1L)*BoardSignalR24.WORK;
                if(RankPartitionR24.OP.equals(node.op))size+=RankPartitionR24.WORK;
                if(SlateCreditR24.OP.equals(node.op))size+=SlateCreditR24.WORK;
                if(BoundaryRankR24.kind(node.op))size+=BoundaryRankR24.WORK;
                if(PairedClockR24.OP.equals(node.op)||OpportunityClockR24.OP.equals(node.op))size+=PairedClockR24.WORK;
                if(OpportunityClockR24.OP.equals(node.op))size+=OpportunityClockR24.WORK;
                if(TrajectoryTreeR24.kind(node.op))size+=TrajectoryTreeR24.WORK;
                if(SubsetTransportR24.kind(node.op))size+=SubsetTransportR24.WORK;
                if(OrbitSpectrumR24.kind(node.op))size+=OrbitSpectrumR24.enriched(node.op)?OrbitMemoryR24.WORK:OrbitMemoryR24.BASE_WORK;
                if(DrawAlgebraR24.kind(node.op))size+=BondForecastR24.WORK;
                if(RankSurfaceR24.kind(node.op))size+=FactorLawR24.work(node.op);
                if(ArrivalPathR24.kind(node.op))size+=ArrivalPathR24.WORK;
                if(FlowPolicyR24.kind(node.op))size+=FlowPolicyR24.WORK;
                if(RankTransportR24.kind(node.op))size+=RankTransportR24.WORK;
                if(LagWordR24.kind(node.op))size+=LagPolicyR24.WORK;
                if(MatrixProgramR24.head(node.op))size+=MatrixPolicyR24.work(node);
                if(TripleRuleR24.kind(node.op))size+=TriplePolicyR24.WORK;
                if(RelationCircuitR24.kind(node.op))size+=CircuitPolicyR24.WORK;
                if(OrthogonalPathR24.accepts(node.op))size+=PathMarketR24.cost(node);
                if(MotionWordR24.kind(node.op))size+=RemapPolicyR24.work(node.op);
                if(RankResponseR24.kind(node.op))size+=RankResponseR24.WORK;
                if(ClockExchangeR24.kind(node.op))size+=RankDestinationR24.WORK+ClockExchangeR24.UNITS;
                else if(RankDestinationR24.OP.equals(node.op))size+=RankDestinationR24.WORK;
                else if(EpisodeRankR24.kind(node.op))size+=EpisodeRankR24.WORK;
                if(EpisodeRankR24.GUARDED.equals(node.op))size+=OpportunityClockR24.WORK;
            }
        }
        if(RuleProgramR24.uses(spec)){
            size+=1024;
            size+=spec.program.setCost();
            if(spec.program.anchored())size+=2L*ReplayEvaluatorR27.QUANTILE_WINDOW;
        }
        return size*Math.max(1,rows);
    }
    // Step 2 must not spend the replay capacity of an earlier proposal
    // on the search for its successor. This guard lasts only within one
    // atomic birth step. It books no hypothetical cost or admission.
    private ReplayRoom replayRoom;
    final class ReplayRoom implements AutoCloseable {
        final int rows;
        long held,blocked;
        ReplayRoom(int rows,List<PolicySpecR27> existing){
            if(rows<=0||replayRoom!=null)throw new IllegalStateException("R24_REPLAY_SCOPE");
            this.rows=rows;
            for(var p:existing)protect(p);
        }
        private void protect(PolicySpecR27 p){
            if(p==null||p.ast==null)return;
            // Invalid operator output is allowed to reach the ordinary
            // rejection gate. It cannot require an unlimited reservation.
            long units;
            try{units=costUnits(p,rows);}
            catch(RuntimeException bad){
                if(BirthGateR27.candidateContract(p).ok)throw bad;
                return;
            }
            // Such a candidate cannot be admitted under the slice rule.
            if(units>0&&units<=sliceCostUnits)held=Math.addExact(held,units);
        }
        long available(){
            long left=generationCostUnits-spentThisGeneration;
            // One further slot up to the legal slice ceiling. It is
            // replaced by the actual cost if a proposal is produced.
            if(left<=held||left-held<=sliceCostUnits)return 0;
            return left-held-sliceCostUnits;
        }
        public void close(){
            if(replayRoom!=this)throw new IllegalStateException("R24_REPLAY_SCOPE");
            replayRoom=null;
        }
    }
    ReplayRoom protectReplayR24(int rows,List<PolicySpecR27> existing){
        return replayRoom=new ReplayRoom(rows,existing);
    }
    void protectCandidateR24(PolicySpecR27 s){
        if(replayRoom!=null)replayRoom.protect(s);
    }
    long availableComparisonR24(){
        return replayRoom==null?generationCostUnits-spentThisGeneration:replayRoom.available();
    }
    long blockedComparisonsR24(){
        return deferredTotal+(replayRoom==null?0:replayRoom.blocked);
    }
    // Check the ENTIRE list before the first charge. Cold verification
    // reads paid work. In particular it never pays a second time.
    boolean quoteR24(long total,long largest,boolean cold){
        if(largest<=0||total<largest)throw new IllegalArgumentException("R24_QUOTE");
        if(largest<=sliceCostUnits&&total<=generationCostUnits){
            if(cold)return total<=spentThisGeneration;
            if(total<=availableComparisonR24())return true;
        }
        if(!cold&&replayRoom!=null)replayRoom.blocked++;
        return false;
    }
    /** Standalone study budgets have no generation number. A numbered
     * production budget can only advance by an explicit new allocation. */
    public void beginGeneration() {
        if(allocationGeneration!=-1||replayRoom!=null)throw new IllegalStateException("R35_CREATION_RESET");
        resetChargesR35();
    }
    private void resetChargesR35(){
        checkBalanceR35();
        openingCostR35=total("costUnits");
        spentThisGeneration=replayCostR35=studyCostR35=legacyCostR35=largestSliceR35=0;
    }
    private void chargeR35(String family,long units,boolean replay){
        if(units>Long.MAX_VALUE-openingCostR35-spentThisGeneration)
            throw new IllegalStateException("R35_CREATION_COST_OVERFLOW");
        record(family,"costUnits",units);
        if(replay)replayCostR35+=units;
        else studyCostR35+=units;
        largestSliceR35=Math.max(largestSliceR35,units);
        spentThisGeneration+=units;
    }
    void checkBalanceR35(){
        if(allocationGeneration < -1 || spentThisGeneration<0 || spentThisGeneration>generationCostUnits ||
                openingCostR35<0 || replayCostR35<0 || studyCostR35<0 || legacyCostR35<0 ||
                replayCostR35>spentThisGeneration || studyCostR35>spentThisGeneration-replayCostR35 ||
                legacyCostR35!=spentThisGeneration-replayCostR35-studyCostR35 ||
                largestSliceR35<0 || largestSliceR35>sliceCostUnits ||
                largestSliceR35>Math.max(replayCostR35,studyCostR35) ||
                (largestSliceR35==0 && spentThisGeneration!=legacyCostR35) ||
                total("costUnits")-openingCostR35!=spentThisGeneration)
            throw new IllegalArgumentException("R35_CREATION_UNBALANCED");
    }
    private String receiptR35(){
        return StatsR27.sha256(JsonR27.write(Arrays.asList("R35_COST_V1",seed,generationCostUnits,sliceCostUnits,
                allocationGeneration,openingCostR35,replayCostR35,studyCostR35,legacyCostR35,largestSliceR35,
                spentThisGeneration,lastAllocation)));
    }
    private static long unitsR35(Object value){
        if(!(value instanceof Long || value instanceof Integer) || ((Number)value).longValue()<0)
            throw new IllegalArgumentException("R35_CREATION_UNITS");
        return ((Number)value).longValue();
    }
    /** Charges a candidate if it fits the slice and the remaining generation budget; otherwise records a deferral. */
    public boolean admit(String family, long units) {
        if (units <= 0) throw new IllegalArgumentException("R31_CREATION_COST");
        if (units > sliceCostUnits || units > availableComparisonR24()) { record(family, "deferred", 1); deferredTotal++; return false; }
        chargeR35(family,units,true); record(family,"replayed",1); return true;
    }
    /** Reserve the study before replaying its arms. It is neither a new candidate replay
     * nor a surviving child and must not increase either counter. */
    boolean reserveComparisonR24(String family, long units) {
        if (units <= 0) throw new IllegalArgumentException("R24_COMPARISON_COST");
        if (units > sliceCostUnits || units > availableComparisonR24()) {
            record(family, "deferred", 1);
            deferredTotal++;
            return false;
        }
        chargeR35(family,units,false);
        return true;
    }

    public long spentThisGeneration() { return spentThisGeneration; }
    public long deferredTotal() { return deferredTotal; }

    /** Books one completed paired experiment. Returns false (and adds nothing) for a repeated experiment key. */
    public boolean creditOperator(String op, String parentHash, String childHash, String windowKey, double pairedGain, double costPenalty) {
        if (!Double.isFinite(pairedGain) || !Double.isFinite(costPenalty) || costPenalty < 0) throw new IllegalArgumentException("R31_OPERATOR_CREDIT_VALUE");
        String key=credit.key(op,parentHash,childHash,windowKey);
        boolean repeated=credit.contains(key);
        boolean applied=credit.book(op,key,pairedGain,costPenalty);
        if(repeated)duplicateCreditRefusals++;
        return applied;
    }
    /** Mean net gain once supported; the exploration prior (0) while sparse. */
    public double operatorCredit(String op) {
        return operatorSupport(op)<MIN_CREDIT_SUPPORT?0:credit.mean(op);
    }
    double operatorFactorR24(String op) {
        return operatorSupport(op)<MIN_CREDIT_SUPPORT ? 1 :
                1 + Math.max(-.5, Math.min(2, operatorCredit(op) * 10));
    }
    public long operatorSupport(String op) { return (long)credit.support(op); }
    void acceptR35(CreationBudgetR31 checked){
        if(!checked.credit.partition().equals(credit.partition()))throw new IllegalStateException("R35_CREDIT_REBIND");
        credit=checked.credit;duplicateCreditRefusals=checked.duplicateCreditRefusals;
    }
    public long duplicateCreditRefusals() { return duplicateCreditRefusals; }

    /** Operator weights modulated by supported net credit; sparse operators keep their prior weight. A fixed 25%
     * exploration mass is always retained, so no operator is permanently starved. */
    public double[] weighted(double[] prior, String[] ops) {
        if (prior.length != ops.length) throw new IllegalArgumentException("R31_OPERATOR_WEIGHT_SHAPE");
        double[] raw = prior.clone(); boolean changed = false;
        for (int i = 0; i < ops.length; i++) if (operatorSupport(ops[i]) >= MIN_CREDIT_SUPPORT) { raw[i] *= operatorFactorR24(ops[i]); changed = true; }
        if (!changed) return prior;
        double sum = 0; for (double w : raw) sum += Math.max(.001, w);
        double[] out = new double[raw.length]; for (int i = 0; i < out.length; i++) out[i] = .25 / out.length + .75 * Math.max(.001, raw[i]) / sum;
        return out;
    }

    /** Non-champion members without an active job, certificate or audit reference are retired. */
    public static List<String> retirable(Collection<String> members, String championHash, Set<String> referenced) {
        List<String> out = new ArrayList<>();
        for (String h : members) if (!h.equals(championHash) && (referenced == null || !referenced.contains(h))) out.add(h);
        return out;
    }

    public Map<String, Object> json() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("version", VERSION); m.put("seed", seed); m.put("generationCostUnits", generationCostUnits); m.put("sliceCostUnits", sliceCostUnits);
        Map<String, Object> f = new LinkedHashMap<>();
        for (Map.Entry<String, long[]> e : funnel.entrySet()) { Map<String, Object> r = new LinkedHashMap<>(); for (int i = 0; i < STAGES.length; i++) r.put(STAGES[i], e.getValue()[i]); f.put(e.getKey(), r); }
        m.put("funnel", f); m.put("dependency", new LinkedHashMap<String, Object>(dependency));
        credit.write(m);
        m.put("spentThisGeneration", spentThisGeneration); m.put("deferredTotal", deferredTotal); m.put("duplicateCreditRefusals", duplicateCreditRefusals);
        checkBalanceR35();
        m.put("allocationGeneration", (long) allocationGeneration);
        m.put("chargesR35",Arrays.asList(openingCostR35,replayCostR35,studyCostR35,legacyCostR35,largestSliceR35,receiptR35()));
        Map<String, Object> a = new LinkedHashMap<>(); for (Map.Entry<String, Integer> e : lastAllocation.entrySet()) a.put(e.getKey(), (long) e.getValue()); m.put("lastAllocation", a);
        return m;
    }
    @SuppressWarnings("unchecked")
    public static CreationBudgetR31 restore(Object raw) {
        if (!(raw instanceof Map)) throw new IllegalArgumentException("R31_CREATION_BUDGET_SNAPSHOT");
        Map<String, Object> m = (Map<String, Object>) raw;
        boolean legacy=LEGACY.equals(m.get("version"));
        if(legacy==m.containsKey("chargesR35"))throw new IllegalArgumentException("R35_CREATION_VERSION_SHAPE");
        if (!legacy && !VERSION.equals(m.get("version"))) throw new IllegalArgumentException("R31_CREATION_BUDGET_VERSION");
        CreationBudgetR31 b = new CreationBudgetR31(((Number) m.get("seed")).longValue(), ((Number) m.get("generationCostUnits")).longValue(), ((Number) m.get("sliceCostUnits")).longValue());
        for (Map.Entry<String, Object> e : ((Map<String, Object>) m.get("funnel")).entrySet()) { long[] r = b.row(e.getKey()); Map<String, Object> v = (Map<String, Object>) e.getValue(); for (int i = 0; i < STAGES.length; i++) r[i] = unitsR35(v.get(STAGES[i])); }
        for (Map.Entry<String, Object> e : ((Map<String, Object>) m.get("dependency")).entrySet()) b.dependency.put(e.getKey(), (String) e.getValue());
        b.credit=CreditBookR35.read(m);
        b.spentThisGeneration = unitsR35(m.get("spentThisGeneration")); b.deferredTotal = ((Number) m.get("deferredTotal")).longValue(); b.duplicateCreditRefusals = ((Number) m.get("duplicateCreditRefusals")).longValue();
        Object opened=m.get("allocationGeneration");
        if(!(opened instanceof Integer || opened instanceof Long) || ((Number)opened).longValue() < -1 ||
                ((Number)opened).longValue()>Integer.MAX_VALUE)throw new IllegalArgumentException("R35_CREATION_GENERATION");
        b.allocationGeneration=((Number)opened).intValue();
        for (Map.Entry<String, Object> e : ((Map<String, Object>) m.get("lastAllocation")).entrySet()) b.lastAllocation.put(e.getKey(), ((Number) e.getValue()).intValue());
        if(m.containsKey("chargesR35")){
            if(!(m.get("chargesR35") instanceof List))throw new IllegalArgumentException("R35_CREATION_RECEIPT");
            List<?> v=(List<?>)m.get("chargesR35");
            if(v.size()!=6)throw new IllegalArgumentException("R35_CREATION_RECEIPT");
            b.openingCostR35=unitsR35(v.get(0)); b.replayCostR35=unitsR35(v.get(1));
            b.studyCostR35=unitsR35(v.get(2)); b.legacyCostR35=unitsR35(v.get(3)); b.largestSliceR35=unitsR35(v.get(4));
            if(!b.receiptR35().equals(v.get(5)))throw new IllegalArgumentException("R35_CREATION_RECEIPT");
        }else{
            b.legacyCostR35=b.spentThisGeneration;
            b.openingCostR35=b.total("costUnits")-b.legacyCostR35;
        }
        b.checkBalanceR35();
        return b;
    }
}
