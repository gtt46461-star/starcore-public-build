package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** R27-028/029 interruptible evolution loop (docs/05 5.6). One call to {@link #step()} executes exactly one of nine
 * steps; the full state is serializable ({@link #snapshot()} / {@link #restore}) so that a killed process resumes at
 * the last completed step without re-registering births or lineage. All randomness is drawn from a persisted
 * SplitMix64 state.
 *
 * R30: selection and adaptation read H_TRAIN/H_SELECT only. Immutable comparison packets are evaluated by
 * FrozenConfirmationR30 outside this loop; the same original paired tests against the previous, I00 and
 * shuffled-label champions govern the independent verdict. No verdict feeds back into evolutionary selection. */
public final class EvolutionLoopR27 implements AutoCloseable {
    public static final String[] STEPS = {"", "DATASET", "BIRTH", "GATE", "REPLAY", "HALVING", "HOLDOUT", "RECORD", "PROMOTE", "MIGRATE_ABLATE"};

    public static final class Config {
        public int births = 128, populationCap = 256, liveCap = 32, i00PerGeneration = 8, minPerFamily = 2, migrateEvery = 5, ablateEvery = 20, derivedEvery = 50;
        public double mutationShare = 0.60, crossoverShare = 0.20, fusionShare = 0.10, expertShare = 0.10, nullShare = 0.10;
        public boolean nullControl = true;
        public long seed = 27;
        /** R31-B07-C03: finite replay budget per generation and per slice, in deterministic cost units
         * (program size x evaluated rows); pressure in [0,1) shrinks proposals and never removes a family minimum. */
        public long creationCostUnits = 1L << 40, creationSliceUnits = 1L << 32;
        public double creationPressure = 0;
    }

    /** Persistence target. The Android store wraps each step's calls and the cursor in one write transaction; every
     * call is keyed (policy hash / edge key / generation) so a repeated step cannot duplicate a record. */
    public interface Sink {
        void policy(PolicySpecR27 spec, String state, String reason, int generation, String datasetHash);
        default void catalog(FormulaCatalogR24.Entry row){throw new IllegalStateException("R24_CATALOG_SINK_REQUIRED");}
        default void admitted(PolicySpecR27 spec, String reason, int generation, String datasetHash,
                String category, boolean behaviorNovel) {
            policy(spec,"BORN",reason,generation,datasetHash);
        }
        default void development(EvalContextR27 ctx,PolicySpecR27 spec,int generation,ReplayEvaluatorR27.Trace trace){}
        void lineage(String child, String parent, String role, String operator, int generation);
        void score(String policyHash, String datasetHash, ReplayScoreR27 score);
        void generation(Map<String, Object> record);
        void promote(PolicySpecR27 spec, double temperature, int generation, String reason);
        void demote(String policyHash, String reason);
        void expert(ExpertProposalsR27.Proposal p, int generation);
        void ablation(int generation, String championHash, List<Object[]> rows);
        void holdoutLook(long block, String policyHash);
        void behaviorDuplicate(BehaviorSignatureR30.Duplicate duplicate);
    }
    public interface Clock { long now(); }

    public static final IdeaFamilyR27[] FAMILIES = FamilyLoadR24.obtain(false);

    /** A population member; its trace is transient and rebuilt deterministically when missing. */
    public static final class Member implements IslandModelR27.Member {
        public PolicySpecR27 spec; public double tau, u, lcb, hr, actRate, brier; public String island; public int[] sig; public int cell;
        transient ReplayEvaluatorR27.Trace trace;
        transient MemberChoicesR24 kept;
        transient DevelopmentPairsR35.Readout readoutR35;
        transient TrainingProbeR35 boundProbe;
        // H_SELECT only. Recomputed at every cold restore and dataset rebind.
        transient String selectActionsR24;
        transient StableSelectionR24.Profile stabilityR24;
        public String island() { return island; } public double selectU() { return u; } public String hash() { return spec.policyHash(); }
    }
    static final class Pending { transient String verifiedProposalR35; transient TrainingProbeR35 boundProbe; PolicySpecR27 spec; String state = "NEW", reason = "",researchProposal,componentPreparationR24,expertTicketR24; int[] sig; double tau = Double.NaN; boolean structural; transient ReplayEvaluatorR27.Trace trace; }

    // ------------------------------------------------------------------ state
    public final Config cfg; private Sink sink; private final Clock clock;
    /** The Android runtime binds a fresh per-step sink (one atomic batch per step). */
    public void setSink(Sink s) { sink = s; }
    transient EvolutionEvaluationR24 evaluations;
    private EvalContextR27 ctx; private BirthGateR27 gate; private final HoldoutLedgerR27 ledger = new HoldoutLedgerR27();
    private final Object lifecycleR31=new Object();
    private int activeUsesR31;
    private boolean closeRequestedR31,resourcesClosingR31,resourcesClosedR31;
    private void enterUseR31(){synchronized(lifecycleR31){if(closeRequestedR31)throw new java.util.concurrent.CancellationException("R31_EVOLUTION_CLOSED");activeUsesR31++;}}
    private EvalContextR27 reserveCloseR31(){if(!closeRequestedR31||activeUsesR31!=0||resourcesClosingR31||resourcesClosedR31)return null;resourcesClosingR31=true;return ctx;}
    private void closeContextR31(EvalContextR27 release){if(release==null)return;try{release.close();synchronized(lifecycleR31){resourcesClosedR31=true;}}finally{synchronized(lifecycleR31){resourcesClosingR31=false;}}}
    private void leaveUseR31(){EvalContextR27 release;synchronized(lifecycleR31){if(activeUsesR31<1)throw new IllegalStateException("R31_EVOLUTION_SCOPE_ACCOUNTING");activeUsesR31--;release=reserveCloseR31();}closeContextR31(release);}
    /** The caller owns the supplied FeatureCache; only this loop's context is retired here.
     * Accepted helper bodies retain their scope until their actual finally exits. */
    @Override public void close(){EvalContextR27 release;synchronized(lifecycleR31){closeRequestedR31=true;release=reserveCloseR31();}closeContextR31(release);}
    public boolean resourcesClosedR31(){synchronized(lifecycleR31){return resourcesClosedR31;}}
    public int generation, step = 1; public final StatsR27.SplitMix rng;
    public final List<Member> population = new ArrayList<>();
    private final List<TrainingProbeR35.Held> heldProbesR35 = new ArrayList<>();
    List<TrainingProbeR35.Held> heldProbesR35(){return Collections.unmodifiableList(heldProbesR35);}
    String behaviorOwnerR35(int[] signature,int position){return gate.duplicateOf(signature,position);}
    public final EliteArchiveR27 archive = new EliteArchiveR27();
    private String proposalGrantR24;
    private List<Pending> pending = new ArrayList<>();

    CandidateBatchR24 committedCandidatesR24(EvolutionPublicationStoreR31.CursorState cursor){
        if(!cursor.exists||generation!=cursor.generation||step!=cursor.step||rng.state!=cursor.rng
                ||(step!=3&&step!=4)||!cursor.dataset.equals(ctx.data.datasetHash))return null;
        return new CandidateBatchR24(cursor.dataset,generation,step,cursor.updatedAt,pending);
    }
    ResearchContextR30R1 researchContext;
    String typedRuleScanR17;
    String typedDraftR24="",typedTicketR24="";
    private transient TypedDeliveryR24 typedDeliveryR24;
    List<ResearchStoreR30R1.Ready> directedResearch=Collections.emptyList();
    private Set<String> recordedBirthCandidates = Collections.emptySet();
    transient FormulaCatalogR24 catalogR24;
    // A detached replay has no SQLite catalog. Its own cursor must still
    // remember programs admitted before halving, including retired ones.
    // Never copy the Android library into memory or trust this map in its place.
    private static final String LOCAL_PROGRAMS = "detachedBirthProgramsR24";
    private final Map<String,String> detachedPrograms = new LinkedHashMap<>();
    // SQLite indexes every admitted action fingerprint, including retired
    // programs. Mirror its exact scoped key in the detached cursor too.
    private static final String LOCAL_ACTIONS = "detachedBirthActionsR24";
    private final Map<String,String> detachedActions = new LinkedHashMap<>();
    private String priorActions(String scope,int position,int[] signature) {
        if(catalogR24!=null)return catalogR24.duplicate(scope,position,signature);
        if(detachedActions.isEmpty())return null;
        return detachedActions.get(FormulaCatalogR24.behavior(scope,position,signature));
    }
    private String priorProgram(PolicySpecR27 spec){
        if(catalogR24!=null)return catalogR24.program(spec);
        return detachedPrograms.isEmpty()?null:detachedPrograms.get(FormulaIdentityR341.programR24(spec));
    }
    private void reopenPrograms(Map<String,Object> snapshot) {
        if(!snapshot.containsKey(LOCAL_PROGRAMS)){
            if(snapshot.containsKey(LOCAL_ACTIONS))throw new IllegalArgumentException("R24_DETACHED_ORPHAN");
            return;
        }
        Object raw=snapshot.get(LOCAL_PROGRAMS);
        if(!(raw instanceof Map))throw new IllegalArgumentException("R24_DETACHED_CATALOG");
        Set<String> policies=new HashSet<>();
        for(Map.Entry<?,?> e:((Map<?,?>)raw).entrySet()){
            CooperativeContinuationR26.poll();
            if(!(e.getKey() instanceof String)||!(e.getValue() instanceof String)
                    ||!policies.add((String)e.getValue()))throw new IllegalArgumentException("R24_DETACHED_PROGRAM");
            detachedPrograms.put(ResearchContractR30R1.sha((String)e.getKey()),ResearchContractR30R1.sha((String)e.getValue()));
        }
        if(!snapshot.containsKey(LOCAL_ACTIONS))return;
        Object actions=snapshot.get(LOCAL_ACTIONS);
        if(!(actions instanceof Map))throw new IllegalArgumentException("R24_DETACHED_ACTIONS");
        for(Map.Entry<?,?> e:((Map<?,?>)actions).entrySet()){
            CooperativeContinuationR26.poll();
            if(!(e.getKey() instanceof String)||!(e.getValue() instanceof String)
                    ||!policies.remove(e.getValue()))throw new IllegalArgumentException("R24_DETACHED_PROBE");
            detachedActions.put(ResearchContractR30R1.sha((String)e.getKey()),(String)e.getValue());
        }
    }
    void bindCatalogR24(android.database.sqlite.SQLiteDatabase read,ResearchWriteQueueR27.Batch batch){
        if(step!=3)throw new IllegalStateException("R24_CATALOG_PHASE");
        catalogR24=new FormulaCatalogR24(read);
        catalogR24.protect(batch);
    }
    transient PathArchiveR24.Source pathSourceR24;
    private transient ResearchIntakeR24 experienceR24;
    private transient android.database.sqlite.SQLiteDatabase cardReadR35;
    private transient CardPublicationR35.Prepared cardRowsR35;
    void stageObserverLearningR24(android.database.sqlite.SQLiteDatabase db){
        if(step!=2)throw new IllegalStateException("R24_RESEARCH_READ_PHASE");
        induction.readObserver(db,ctx);
        experienceR24=new ResearchIntakeR24(db);
        cardReadR35=RankedResultR24.has(db,com.ethk3.novaonepro.CardLedgerR35.EPOCH)?db:null;
    }
    Set<String> admissionInputsR24(){
        Set<String> candidates = new HashSet<>();
        for (Pending candidate : pending) {
            // An import may contain the entire cold generation. Hash each
            // graph independently, outside any cursor or write transaction.
            CooperativeContinuationR26.poll();
            if (BirthGateR27.candidateContract(candidate.spec).ok) candidates.add(candidate.spec.policyHash());
        }
        CooperativeContinuationR26.poll();
        return candidates;
    }
    void revalidateResearchAdmissions(android.database.sqlite.SQLiteDatabase db){
        recordedBirthCandidates = StoreR27.recordedPolicies(db, admissionInputsR24(), ctx.data.datasetHash);
        // An earlier input shortage may permit an ordinary numerical retry.
        // An R03-style first-birth proposal separately promises an absent row.
        // A recorded rejection is still a row. Stop it before staging BORN.
        Set<String> firstOnly=new java.util.LinkedHashSet<>();
        for(Pending p:pending)if(p.researchProposal!=null&&p.spec!=null
                &&p.spec.meta!=null&&p.spec.meta.parents.isEmpty()){
            CooperativeContinuationR26.poll();
            firstOnly.add(p.spec.policyHash());
        }
        if(!firstOnly.isEmpty())recordedBirthCandidates.addAll(StoreR27.recordedPolicies(db,firstOnly,null));
        MechanismReplayR24.revalidate(db,genStats,pending,ctx.data.datasetHash);
        typedDeliveryR24=typedTicketR24.isEmpty()?null:
                new TypedDeliveryR24(db,typedTicketR24,ctx.data.datasetHash,generation,pending);
        ProposalOriginR35 origin=new ProposalOriginR35(db,ctx);
        for(Pending p:pending)if(p.researchProposal!=null){
            CooperativeContinuationR26.poll();
            p.verifiedProposalR35=origin.current(p.researchProposal,p.spec);
            if(p.verifiedProposalR35==null){
                p.state="RESEARCH_STALE";p.reason="SOURCE_OR_PROPOSAL_CHANGED_BEFORE_ORIGINAL_GATE";
            }
        }
    }
    void stageResearchHypotheses(ResearchWriteQueueR27.Batch b,long now){
        induction.bind(b);
        if(cardRowsR35!=null)cardRowsR35.append(b);
        cardRowsR35=null;cardReadR35=null;
        if(experienceR24!=null){
            experienceR24.guard(b);
            experienceR24=null;
        }
        if(researchContext!=null)researchContext.appendBudgetReceipt(b,generation,
                ctx.data.ordinals[ctx.split.selectFrom],ctx.data.ordinals[ctx.split.selectTo-1],genStats);
        BudgetUseR35.stage(b,genStats,generation,researchContext);
        if(researchContext==null)return;
        for(Pending p:pending)if(p.researchProposal==null){
            CooperativeContinuationR26.poll();
            p.researchProposal=researchContext.stageBoundR31(b,p.spec,ctx,creation.sliceCostUnits,now);
        }
        if(!typedDraftR24.isEmpty()){
            typedTicketR24=researchContext.stageTransfersR24(b,generation,pending);
            if(typedTicketR24.isEmpty()){
                typedRuleScanR17=typedDraftR24;typedDraftR24="";
            }
        }
    }
    @SuppressWarnings("unchecked")
    void registerResearchSurvivorsR24(ResearchWriteQueueR27.Batch batch){
        if(step!=6)throw new IllegalStateException("R24_DISCOVERY_RECEIPT_PHASE");
        // Expose no partial set of obligations if a later lane conflicts.
        ResearchWriteQueueR27.Batch staged=new ResearchWriteQueueR27.Batch();
        DiscoveryDutyR24.registerCurrent(staged,(Map<String,Object>)genStats.get(InductionLedgerR24.KEY),
                ctx,generation,population);
        Object extra=genStats.get(DiscoveryCohortR24.KEY);
        if(extra!=null)for(Map<String,Object> row:(List<Map<String,Object>>)extra)
            DiscoveryDutyR24.registerCurrent(staged,row,ctx,generation,population);
        batch.ops.addAll(staged.ops);
    }
    void commitActualTrainingR24(ResearchWriteQueueR27.Batch batch,android.database.sqlite.SQLiteDatabase db){
        commitActualTrainingR24(batch);
        var comparisons=DevelopmentPairsR35.open(genStats,ctx,generation,creation,pending);
        StudyOutcomeR24.trained(db,batch,pending,ctx,generation,comparisons);
        BudgetUseR35.finish(batch,genStats,ctx.data.datasetHash,generation,comparisons);
        MechanismReplayR24.append(batch,genStats,ctx.data.datasetHash,generation);
    }
    void commitActualTrainingR24(ResearchWriteQueueR27.Batch batch){
        ExecutionGrantR24.trained(batch,pending,ctx,generation);
    }
    void commitResearchAdmissions(ResearchWriteQueueR27.Batch batch,long now){
        var enrolled=ExecutionGrantR24.births(batch,pending,ctx.data.datasetHash,generation,proposalGrantR24);
        for(Pending p:pending)if(p.expertTicketR24!=null){
            ExpertTraceR24.gate(batch,p.expertTicketR24,ctx.data.datasetHash,generation,
                    p.spec.policyHash(),p.state,p.reason,now);
        }
        for(Pending p:pending)if(p.researchProposal!=null){
        if("BORN".equals(p.state)){
            if(p.verifiedProposalR35!=null)ProposalOriginR35.fence(batch,p.researchProposal,p.verifiedProposalR35);
            ResearchStoreR30R1.consume(batch,p.researchProposal,p.spec.policyHash(),generation,
                    "ORIGINAL_BIRTH_GATE_R30_REPAIR1",now,p.componentPreparationR24);
        }
        else {
            ActChangeR24.refusal(batch,p.spec);
            batch.add("UPDATE r30r1_proposal SET state=?,reason=? WHERE proposal_id=? AND state='READY'","RESEARCH_STALE".equals(p.state)?"STALE":"REJECTED",p.state+":"+p.reason,p.researchProposal);
        }
    }
        if(!typedTicketR24.isEmpty()){
            if(typedDeliveryR24==null)throw new IllegalStateException("R24_TYPED_GATE_REOPEN_REQUIRED");
            typedDeliveryR24.publish(batch,now);
            typedRuleScanR17=typedDraftR24;typedTicketR24=typedDraftR24="";typedDeliveryR24=null;
        }
        // Wait for any directed producer to take ownership before
        // sealing the immutable enrollment inside the same gate write.
        ReplayGrantR35.enroll(batch,enrolled,ctx.data.datasetHash,generation);
    }
    public PolicySpecR27 champion, previousChampion; public double championTau = 1, previousTau = 1;
    public final List<PolicySpecR27> live = new ArrayList<>(); public final Map<String, Double> liveTau = new HashMap<>();
    public final NullEvolutionR27 nullEvolution = new NullEvolutionR27();
    public PolicySpecR27 i00Champion; public double i00Tau = 1;
    public final Map<String, long[]> counters = new LinkedHashMap<>();
    public final Map<String, Integer> familySurvivors = new HashMap<>();
    public double[] opWeights = MutationOpsR27.defaultWeights();
    private Map<String,Object> operatorRequestR24;
    private boolean firstAllocationR24=true;
    private boolean operatorScaleR24;
    public int gateMaxDepth = BirthGateR27.MAX_DEPTH, depthCooldown, generationsWithoutVerified;
    public Map<String, Object> lastRecord = new LinkedHashMap<>();
    public List<PolicySpecR27> legacySeeds = Collections.emptyList();
    transient AtomSamplingR24.Source atomSourceR24;
    public Map<String, Double> leafWeight = new HashMap<>();
    public List<PolicyAstR27.Node> derivedLeaves = new ArrayList<>();
    private long startedAt;
    public FrozenConfirmationR30.Task pendingConfirmation;
    /** Supplied by Android; pure-Java controls/tests deliberately carry an explicit unbound provenance. */
    public String sourceCommit = "HOST_UNBOUND";
    public boolean confirmationDispatched;
    public int generationsWithoutSelectImprovement;
    private double bestSelectSeen = Double.NEGATIVE_INFINITY;
    private BranchScheduleR24 staticBranch, onlineBranch;
    private DiscoveryCohortR24 induction = new DiscoveryCohortR24();
    private PermutationSearchR24 permutation = new PermutationSearchR24();
    private final Map<String, Object> genStats = new LinkedHashMap<>();
    public CreationBudgetR31 creation;
    public static final String[] COUNTERS = {"attempts", "uniquePolicies", "structuralCandidates", "behaviorNovel", "researchAccepted", "prospectiveQualified", "verifiedImprovements"};

    public EvolutionLoopR27(Config cfg, FeatureCacheR27 cache, Sink sink, Clock clock) {
        this.cfg = cfg; this.sink = sink; this.clock = clock; this.rng = new StatsR27.SplitMix(cfg.seed);
        for (String c : COUNTERS) counters.put(c, new long[1]);
        creation = new CreationBudgetR31(cfg.seed, cfg.creationCostUnits, cfg.creationSliceUnits);
        bind(cache);
        try{creation.scopeR35(ctx,sourceCommit);}
        catch(RuntimeException|Error cancelled){ctx.close();throw cancelled;}
    }

    private void bind(FeatureCacheR27 cache) {
        SplitR27 split = SplitR27.of(cache.data, ledger.degradedBlocks());
        EvalContextR27 next=new EvalContextR27(cache,split,null);BirthGateR27 nextGate;
        try{
            if(!population.isEmpty())throw new IllegalStateException("R35_REBIND_REQUIRED");
            nextGate=new BirthGateR27(cache,split.trainTo);nextGate.setMaxDepth(gateMaxDepth);
        }
        catch(RuntimeException|Error failed){next.close();throw failed;}
        EvalContextR27 previous=ctx;ctx=next;gate=nextGate;if(previous!=null)previous.close();
    }
    private static void transferR35(Member dest,Member staged){
        dest.tau=staged.tau;dest.u=staged.u;dest.lcb=staged.lcb;dest.hr=staged.hr;
        dest.actRate=staged.actRate;dest.brier=staged.brier;dest.cell=staged.cell;
        dest.boundProbe=staged.boundProbe;dest.sig=staged.sig;
        dest.trace=staged.trace;dest.kept=staged.kept;dest.readoutR35=staged.readoutR35;
        dest.selectActionsR24=staged.selectActionsR24;dest.stabilityR24=staged.stabilityR24;
    }

    private static boolean probeR35(Member m,BirthGateR27 index,List<TrainingProbeR35.Held> held){
        String refusal;
        try{
            BirthGateR27.Verdict result=index.check(m.spec);
            if(result.ok){
                m.boundProbe=new TrainingProbeR35(index,m.spec,result);
                m.sig=m.boundProbe.copy();
                return true;
            }
            refusal=result.code()+":"+result.detail;
        }catch(RuntimeException failure){
            var classification=FailureDispositionR31.classify(failure);
            if(!"MISSING_SOURCE".equals(classification.category)&&!"DEPENDENCY".equals(classification.category))
                throw failure;
            refusal=classification.category+":"+String.valueOf(failure.getMessage());
        }
        held.add(new TrainingProbeR35.Held(m.spec,m.island,m.tau,refusal,index.probeConfigurationR24()));
        return false;
    }

    /** Daily-close. Build both TRAIN and SELECT evidence before publication.
     * A cancelled rebind leaves the old data, members and gate intact. */
    public void rebind(FeatureCacheR27 cache) {
        enterUseR31();
        EvalContextR27 next=null;
        try{
            if(step!=1)throw new IllegalStateException("R27_REBIND_MID_GENERATION");
            synchronized(lifecycleR31){if(activeUsesR31!=1)throw new IllegalStateException("R31_EVOLUTION_REBIND_WHILE_BUSY");}
            SplitR27 split=SplitR27.of(cache.data,ledger.degradedBlocks());
            next=new EvalContextR27(cache,split,null);
            BirthGateR27 index=new BirthGateR27(cache,split.trainTo);
            index.setMaxDepth(gateMaxDepth);
            List<Member> originals=new ArrayList<>(population);
            for(var h:heldProbesR35)originals.add(h.resume());
            List<Member> keep=new ArrayList<>(),fresh=new ArrayList<>();
            List<TrainingProbeR35.Held> held=new ArrayList<>();
            for(Member original:originals){
                CooperativeContinuationR26.poll();
                Member m=new Member();m.spec=original.spec;m.island=original.island;m.tau=original.tau;
                if(!probeR35(m,index,held))continue;
                m.tau=next.temperature(m.spec);
                m.boundProbe.register(index,m.spec);
                keep.add(original);fresh.add(m);
            }
            for(Member m:fresh){CooperativeContinuationR26.poll();refreshR35(m,next,index,true);}
            CooperativeContinuationR26.poll();
            String nextCredit=CreditBookR35.scope(next,sourceCommit);
            EvalContextR27 previous=ctx;
            synchronized(lifecycleR31){
                if(activeUsesR31!=1||closeRequestedR31)throw new java.util.concurrent.CancellationException("R35_REBIND_LOST");
                for(int n=0;n<keep.size();n++)transferR35(keep.get(n),fresh.get(n));
                population.clear();population.addAll(keep);heldProbesR35.clear();heldProbesR35.addAll(held);
                creation.credit.bind(nextCredit);
                ctx=next;gate=index;next=null;
                bestSelectSeen=Double.NEGATIVE_INFINITY;generationsWithoutSelectImprovement=0;
            }
            previous.close();
        }finally{
            if(next!=null)next.close();
            leaveUseR31();
        }
    }
    /** A corrected development input cannot complete its old generation. No exposure, model, RNG or alpha is reset. */
    TypedDeliveryR24 closingInvalidTransfersR24(android.database.sqlite.SQLiteDatabase db){
        return typedTicketR24.isEmpty()?null:
                new TypedDeliveryR24(db,typedTicketR24,ctx.data.datasetHash,generation,pending);
    }
    void restartInvalidDevelopmentInput(){reservedSequenceR24=admittedControlR24=null;genStats.remove(CONTROL_R24);induction.invalidate();permutation.discardUnfinished();typedTicketR24=typedDraftR24="";typedDeliveryR24=null;pending.clear();directedResearch=Collections.emptyList();pendingConfirmation=null;confirmationDispatched=false;step=1;generation++;}
    public EvalContextR27 context() { return ctx; }
    // Package-private hooks for HOST tests (H05/H12).
    void gateRegister(String hash, int[] sig) { gate.register(hash, sig); }
    void addPendingForTest(PolicySpecR27 s) { Pending p = new Pending(); p.spec = s; p.structural = s != null && (s.meta == null || MutationOpsR27.structural(s.meta.operator)); pending.add(p); }
    String pendingState(String hash) { for (Pending p : pending) if (pendingSpecJson(p) != null && p.spec.policyHash().equals(hash)) return p.state; return null; }
    public HoldoutLedgerR27 ledger() { return ledger; }
    private void count(String k, long d) { counters.get(k)[0] += d; }
    public long counter(String k) { return counters.get(k)[0]; }

    // ------------------------------------------------------------------ steps
    public void runGeneration() { do { CooperativeContinuationR26.poll(); step(); } while (step != 1); }

    public void step() {
        enterUseR31();try {
        Integer previousLimit = ReplayEvaluatorR27.enterEvolutionR30(ctx.split.selectTo);
        try { stepInsideEvolution(); } finally { ReplayEvaluatorR27.leaveEvolutionR30(previousLimit); }
        }finally{leaveUseR31();}
    }

    private void stepInsideEvolution() {
        // R31-B07-C03: a step that does not finish (resource wait, cancellation, fault) leaves the creation ledger
        // exactly as persisted, so a retried step cannot double count attempts, admissions or credit.
        Map<String, Object> creationBefore = creation.json();
        Map<String,Object> inductionBefore = step==2||induction.active()?induction.snapshot():null;
        Map<String,Object> scheduleBefore = step==2||permutation.active()?permutation.snapshot():null;
        double[] operatorBefore=opWeights;
        boolean scaleBefore=operatorScaleR24,firstBefore=firstAllocationR24;
        long rngBefore=rng.state;
        Map<String,Object> requestBefore=operatorRequestR24;
        Map<String,Object> statsBefore=step==2?new LinkedHashMap<>(genStats):null;
        int pendingBefore=pending.size();
        try { stepSwitchR31(); }
        catch (RuntimeException | Error unfinished) {
            if(statsBefore!=null)cardRowsR35=null;
            creation = CreationBudgetR31.restore(creationBefore);
            operatorRequestR24=requestBefore;
            if(statsBefore!=null){
                opWeights=operatorBefore;
                operatorScaleR24=scaleBefore;
                firstAllocationR24=firstBefore;
                rng.state=rngBefore;
                genStats.clear();genStats.putAll(statsBefore);
                if(pending.size()>pendingBefore)pending.subList(pendingBefore,pending.size()).clear();
            }
            if(inductionBefore!=null)induction=DiscoveryCohortR24.restore(inductionBefore);
            if(scheduleBefore!=null)permutation=PermutationSearchR24.restore(scheduleBefore);
            throw unfinished;
        }
        step = step == 9 ? 1 : step + 1;
        if (step == 1) generation++;
    }
    private void stepSwitchR31() {
        switch (step) {
            case 1: stepDataset(); break;
            case 2: stepBirth(); break;
            case 3: stepGate(); break;
            case 4: stepReplay(); break;
            case 5: stepHalving(); break;
            case 6: stepHoldout(); break;
            case 7: stepRecord(); break;
            case 8: stepPromote(); break;
            case 9: stepMigrateAblate(); break;
            default: throw new IllegalStateException("R27_EVOLUTION_STEP:" + step);
        }
    }

    void stepDataset() {
        permutation.discardUnfinished();
        Integer firstStudy=DiscoveryTurnR24.carry(genStats,ctx.data.datasetHash,sourceCommit,generation);
        Object jointPrior=JointStudyR24.carry(genStats,ctx,generation);
        Object switchPrior=SwitchStudyR24.carry(genStats,ctx,generation);
        Object trailPrior=TrajectoryStudyR24.carry(genStats,ctx,generation);
        Object surfacePrior=SurfaceDesignR24.carry(genStats,ctx,generation,sourceCommit);
        Object setPrior=ActionStudyR24.carry(genStats,ctx,generation,sourceCommit);
        Object rulePrior=RuleStudyR24.carry(genStats,ctx,generation,sourceCommit);
        Object experienceClock=ResearchSignalR24.readClock(genStats);
        Object boardClock=BoardFeedbackR24.carry(genStats);
        Object bondPrior=BondStudyR24.carry(genStats,ctx,generation);
        Object boundaryPrior=BoundaryStudyR24.carry(genStats,ctx,generation);
        Object readoutPrior=ConfidenceRepairR24.carry(genStats,ctx,generation,sourceCommit);
        Object pathPrior=PathStudyR24.carry(genStats,ctx,generation,sourceCommit);
        Object motionOrigin=MotionLineageR24.carry(genStats,ctx,generation,sourceCommit);
        Object circuitOrigin=CircuitLineageR24.carry(genStats,ctx,generation,sourceCommit);
        Object lagOrigin=LagLineageR24.carry(genStats,ctx,generation,sourceCommit);
        Object matrixOrigin=MatrixLineageR24.carry(genStats,ctx,generation,sourceCommit);
        Object tripleOrigin=TripleLineageR24.carry(genStats,ctx,generation,sourceCommit);
        Object orderOrigin=OrderDiscoveryR24.carry(genStats,ctx,generation,sourceCommit);
        Object rankQuestion=EpisodeStudyR24.carry(genStats,ctx,generation,sourceCommit);
        Object feedback=ResidualFeedbackR24.carry(genStats,ctx,generation);
        Object due=genStats.get(BudgetUseR35.ACTIVE);
        Object study=GeneratorStudyR35.carry(genStats);
        Object failureClock=BoardFailureR35.carry(genStats);
        Object actionClock=BoardTrialHistoryR35.carry(genStats,ctx,generation-1);
        startedAt = clock.now(); genStats.clear(); pending = new ArrayList<>(); pendingConfirmation = null; confirmationDispatched = false;
        if(due!=null)genStats.put(BudgetUseR35.DUE,due);
        if(study!=null)genStats.put(GeneratorStudyR35.PRIOR,study);
        if(failureClock!=null)genStats.put(BoardFailureR35.CLOCK,failureClock);
        if(actionClock!=null)genStats.put(BoardTrialHistoryR35.KEY,actionClock);
        genStats.put("leaderAtOpenR35",champion==null?null:champion.policyHash());
        if(firstStudy!=null)genStats.put(DiscoveryTurnR24.PREVIOUS,firstStudy);
        if(feedback!=null)genStats.put(ResidualFeedbackR24.PREVIOUS,feedback);
        if(jointPrior!=null)genStats.put(JointStudyR24.PREVIOUS,jointPrior);
        if(switchPrior!=null)genStats.put(SwitchStudyR24.PREVIOUS,switchPrior);
        if(boundaryPrior!=null)genStats.put(BoundaryStudyR24.PREVIOUS,boundaryPrior);
        if(surfacePrior!=null)genStats.put(SurfaceDesignR24.PREVIOUS,surfacePrior);
        if(setPrior!=null)genStats.put(ActionStudyR24.PREVIOUS,setPrior);
        if(bondPrior!=null)genStats.put(BondStudyR24.PREVIOUS,bondPrior);
        if(trailPrior!=null)genStats.put(TrajectoryStudyR24.PREVIOUS,trailPrior);
        if(rulePrior!=null)genStats.put(RuleStudyR24.PREVIOUS,rulePrior);
        if(experienceClock!=null)genStats.put(ResearchSignalR24.MEMORY,experienceClock);
        if(boardClock!=null)genStats.put(BoardFeedbackR24.MEMORY,boardClock);
        if(readoutPrior!=null)genStats.put(ConfidenceRepairR24.PREVIOUS,readoutPrior);
        if(pathPrior!=null)genStats.put(PathStudyR24.PREVIOUS,pathPrior);
        if(motionOrigin!=null)genStats.put(MotionLineageR24.PREVIOUS,motionOrigin);
        if(circuitOrigin!=null)genStats.put(CircuitLineageR24.PREVIOUS,circuitOrigin);
        if(lagOrigin!=null)genStats.put(LagLineageR24.PREVIOUS,lagOrigin);
        if(matrixOrigin!=null)genStats.put(MatrixLineageR24.PREVIOUS,matrixOrigin);
        if(tripleOrigin!=null)genStats.put(TripleLineageR24.PREVIOUS,tripleOrigin);
        if(orderOrigin!=null)genStats.put(OrderDiscoveryR24.PREVIOUS,orderOrigin);
        if(rankQuestion!=null)genStats.put(EpisodeStudyR24.PREVIOUS,rankQuestion);
        genStats.put("datasetHash", ctx.data.datasetHash); genStats.put("split", ctx.split.describe());
        if(ctx.cache.readbackR24()!=null)genStats.put("consumedInputR24",ctx.cache.readbackR24());
    }

    IdeaFamilyR27.Context ideaContext() {
        IdeaFamilyR27.Context c = new IdeaFamilyR27.Context();
        c.generation = generation; c.maxDepth = gateMaxDepth; c.champion = champion; c.archive = archive.members(); c.legacySeeds = legacySeeds;
        c.leafWeight = leafWeight; c.derivedLeaves = derivedLeaves;
        c.evaluation = ctx;c.research=researchContext;
        Member ch = find(champion); c.championActRate = ch == null ? 0.15 : Math.max(0.01, ch.actRate);
        c.failureCluster = failureCluster();
        return c;
    }

    // Hold all generator state on this continuation. A pause here neither
    // replays the last proposal nor advances the durable generation cursor.
    transient CreationProgressR24.Session progressR24;
    private void birthProgressR24(String step,List<PolicySpecR27> drafts){
        if(progressR24!=null)progressR24.record(step,drafts,System.nanoTime());
    }
    private static void birthBoundaryR24(String phase){
        CooperativeContinuationR26.phase(phase);
        CooperativeContinuationR26.poll();
    }
    void stepBirth() {
        CooperativeContinuationR26.poll();
        proposalGrantR24=ExecutionGrantR24.origin();
        IdeaFamilyR27.Context ic = ideaContext(); int total = (int) Math.floor(cfg.births * (1 - cfg.creationPressure));
        if(atomSourceR24!=null&&atomSourceR24.dataset.equals(ctx.data.datasetHash)
                &&atomSourceR24.weights.equals(ic.leafWeight))ic.sampling=new AtomSamplingR24(atomSourceR24);
        creation.scopeR35(ctx,sourceCommit);
        OperatorBudgetR24 picks=new OperatorBudgetR24(generation,ctx.data.datasetHash,
            ctx.split.describe(),creation,researchContext,opWeights,operatorRequestR24,firstAllocationR24,
            GeneratorStudyR35.response(genStats.get(GeneratorStudyR35.PRIOR),sourceCommit,generation),
            GeneratorStudyR35.restoreFixed(genStats.get(GeneratorStudyR35.PRIOR),sourceCommit,generation));
        opWeights=picks.probabilities;
        operatorScaleR24=true;
        firstAllocationR24=false;
        operatorRequestR24=null;
        // Every registered main family gets the minimum; a bonus (≤4× minimum) follows recent survivors.
        int familyCount = FAMILIES.length - 1;
        int minTotal = cfg.minPerFamily * familyCount, bonusPool = Math.max(0, Math.min(total / 4, total - minTotal));
        Map<String,Integer> researchCredit=new HashMap<>();
        for(IdeaFamilyR27 family:FAMILIES)
            researchCredit.put(family.id(),researchContext==null?0:researchContext.familyCredit(family.id()));
        var routes=new GeneratorRoutesR35(pending.size());
        List<PolicySpecR27> births=routes.drafts;
        List<String> familyIds = new ArrayList<>(); for (int f = 1; f < FAMILIES.length; f++) familyIds.add(FAMILIES[f].id());
        Map<String,Integer> previous=new java.util.TreeMap<>(creation.lastAllocation());
        Map<String,Integer> neutral=creation.allocate(generation,familyIds,null,researchCredit,
                minTotal+bonusPool,cfg.minPerFamily,cfg.creationPressure,false);
        MechanismStudyR24 plans=researchContext==null?new MechanismStudyR24():researchContext.mechanismsR24;
        ic.board=new BoardGrowthR24(ctx,creation,generation,genStats);
        if(experienceR24!=null)ic.board.field=experienceR24.field;
        birthBoundaryR24("R24_BIRTH_PREPARATION");
        birthProgressR24("分析原子关联",births);
        plans.prepare(ic,rng.state);
        Map<String,Integer> allocation=creation.reserveMechanisms(neutral,minTotal+bonusPool,cfg.minPerFamily,
                cfg.creationPressure,plans.children.size());
        if(!allocation.equals(neutral)){
            plans.commission(neutral,allocation,genStats);
            researchContext.familyBudgetR335(previous,allocation);
        }
        ic.couplings=new CouplingGrowthR24(ctx,creation,generation,gateMaxDepth,genStats,population);
        BoardParentsR24 parentsR24=new BoardParentsR24(ic.board,population);
        BoardFailureR35 failure;
        try(var room=creation.protectReplayR24(Math.max(1,ctx.split.selectSize()),births)){
            failure=new BoardFailureR35(ic.board,population,parentsR24,neutral,sourceCommit);
        }
        Map<String,Integer> generatedByFamily=new LinkedHashMap<>();
        for (int f = 1; f < FAMILIES.length; f++) {
            int n = allocation.get(FAMILIES[f].id());
            int ordinary=neutral.get(FAMILIES[f].id());
            for(int i=0;i<n;i++){
                birthBoundaryR24("R24_BIRTH_GENERATOR");
                if(progressR24!=null)birthProgressR24(FAMILIES[f].id()+"　"+FAMILIES[f].nameZh()+"　"+(i+1)+"/"+n,births);
                if(i>=ordinary)routes.reserve("MECHANISM",FAMILIES[f].id(),plans.children.get(i-ordinary));
                else {
                    if(ic.sampling!=null)ic.sampling.begin(FAMILIES[f].id(),births.size());
                    String id=FAMILIES[f].id();
                    // Keep the first native proposal including any published
                    // network. A second ordinary slot may learn a global
                    // matching law, never displacing a commissioned study.
                    String field=i!=1?null:
                            "I01".equals(id)?BoardAdaptiveR24.LOCAL:
                            "I02".equals(id)?BoardAdaptiveR24.ORBIT:
                            "I04".equals(id)?BoardInnovationR24.OP:
                            "I06".equals(id)?BoardProcessR24.BRANCH:
                            "I07".equals(id)?BoardMotionTreeR24.OP:
                            "I09".equals(id)?(ordinary==2&&(generation&1)==1?BoardProcessR24.PRODUCT:BoardAdaptiveR24.GRAPH):
                            null;
                    if("I08".equals(id)){
                        field=IdeaI08NeuralRepresentationR27.jointSlot(i,ordinary,generation);
                        if(i==1&&ic.board.laws.contains(BoardContrastR24.OP))field=BoardProgramR24.EXCHANGE;
                    }
                    if("I05".equals(id))field=IdeaI05PermutationConsistencyR27.jointSlot(i,ordinary,generation);
                    if("I12".equals(id)&&IdeaI12LegacyAssetR27.jointSlot(i,ordinary,!ic.legacySeeds.isEmpty()))
                        field=BoardMotifR24.OP;
                    // Keep the native symbolic proposal. Alternate the two
                    // independent joint laws if only one seat remains.
                    if(i==2&&"I09".equals(id))field=BoardProcessR24.PRODUCT;
                    PolicySpecR27 created=i==1?ic.couplings.additional(id):null;
                    if(created==null&&field!=null)created=ic.board.create(rng,null,null,field);
                    // Prefer a measured diagnosis even for a single slot.
                    // A vetoed trial cannot quietly turn into a fixed-site child.
                    boolean diagnosed=i==0&&parentsR24.supports(id);
                    if(diagnosed)created=parentsR24.propose(id,rng);
                    if(!diagnosed&&created==null&&field==null&&failure.selected(id,i)){
                        try(var room=creation.protectReplayR24(Math.max(1,ctx.split.selectSize()),births)){
                            created=failure.propose(rng,id,i);
                        }
                        diagnosed=true;
                    }
                    if(i==1&&"I13".equals(id)&&!parentsR24.supports(id))
                        created=BoardActionStudyR24.propose(ic.board,population);
                    if(!diagnosed&&created==null&&field==null){
                        // The only slot of the legacy family is always a
                        // trainable ten-site descendant. The exact imported
                        // comparison may coexist when a second slot exists.
                        ic.compareOriginalR24="I12".equals(id)&&i==0&&ordinary>1;
                        try{created=researchContext==null?FAMILIES[f].propose(rng,ic):researchContext.proposeFamilyR31(FAMILIES[f],rng,ic);}
                        finally{ic.compareOriginalR24=false;}
                    }
                    if(ic.sampling!=null)ic.sampling.finish(created);
                    routes.reserve("FAMILY",id,created);
                }
            }
            generatedByFamily.put(FAMILIES[f].id(),n);
            creation.record(FAMILIES[f].id(), "attempts", n);
        }
        if(ic.sampling!=null){
            ic.sampling.save(genStats,generation,sourceCommit);
            ic.sampling=null;
        }
        birthBoundaryR24("R24_BIRTH_ALLOCATION");
        birthProgressR24("分配研究任务",births);
        int familyBirths = births.size();
        // Experts can propose a complete new program without a surviving parent. Reserve their requested share
        // before allocating the remaining operators; family minima and this quota may exceed a tiny target.
        int ex = cfg.expertShare > 0 ? Math.max(1, (int) Math.floor(total * cfg.expertShare)) : 0;
        int rest = Math.max(0, total - births.size() - ex);
        // Small cohorts do not necessarily have family minima. Spend
        // one available generator proposal on the full permutation if
        // none was produced. Same path in every run including controls.
        if(rest>0&&total>=4&&births.stream().noneMatch(BoardProgramR24::root)){
            var board=ic.board.create(rng,null,null);
            if(routes.offer("STUDY","BOARD_SEED",board))rest--;
        }
        if(rest>0&&total>=4&&(neutral.getOrDefault("I10",0)>0||neutral.getOrDefault("I11",0)>0)){
            try(var room=creation.protectReplayR24(Math.max(1,ctx.split.selectSize()),births)){
                var supplement=failure.supplement(rng,births);
                if(supplement!=null){routes.reserve("STUDY","SECOND_BOARD_SEED",supplement);rest--;}
            }
        }
        failure.publish();
        if(cardReadR35!=null&&ctx.data.foldsR35&&ctx.labels==ctx.data.draws){
            try(var room=creation.protectReplayR24(Math.max(1,ctx.split.selectSize()),births)){
                var cards=new CardStudyR35(ic.board,sourceCommit,genStats);
                cardRowsR35=cards.advance(cardReadR35);
                if(cards.requested()&&rest>0&&routes.offer("STUDY","CARD_COMMISSION",cards.commission()))rest--;
            }
        }
        if(researchContext!=null){
            List<PolicySpecR27> generated=researchContext.freshTransfersR24(
                    researchContext.proposeRuleR342(ctx,generation,rest));
            routes.group("COHORT","TYPED",generated);
            rest-=generated.size();
            String scan=researchContext.nextTypedScanR17(generation);
            if(scan!=null){
                if(researchContext.durableScanR24())typedDraftR24=scan;
                else typedRuleScanR17=scan;
                genStats.put("typedRuleAttemptsR17",new LinkedHashMap<>(researchContext.typedAttemptsR17()));
            }
        }
        birthBoundaryR24("R24_BIRTH_INDUCTION");
        birthProgressR24("推导组合规则",births);
        List<PolicySpecR27> learned=induction.reserve(ctx,generation,rest,gateMaxDepth,creation,cfg.creationPressure);
        routes.group("COHORT","INDUCTION",learned);rest-=learned.size();
        // Independent, discretionary study. Never substitute a pointwise
        // leaf on rejection, or spend a native or commissioned family seat.
        if(rest>0&&neutral.getOrDefault("I07",0)>=2&&ctx.split.trainSize()>=300){
            birthBoundaryR24("R24_BIRTH_FACTOR_CONTRAST");
            birthProgressR24("检验整盘因素交互",births);
            var contrast=ic.board.create(rng,null,null,BoardInteractionR24.OP);
            if(routes.offer("STUDY","BOARD_INTERACTION",contrast))rest--;
        }
        Set<String> lawPeers = new HashSet<>(recordedBirthCandidates);
        for (PolicySpecR27 s : births) if (s != null) {
            CooperativeContinuationR26.poll();
            try { lawPeers.add(s.policyHash()); }
            catch (RuntimeException invalid) { if (BirthGateR27.candidateContract(s).ok) throw invalid; }
        }
        birthBoundaryR24("R24_BIRTH_PERMUTATION");
        birthProgressR24("比较整盘排列",births);
        List<PolicySpecR27> additional = permutation.reserve(ctx,generation,rest,lawPeers);
        routes.group("COHORT","PERMUTATION",additional);
        rest-=additional.size();
        // One discretionary research place after minimum families, transfers,
        // expert reservations and source proposals. Never grow the overall pool.
        if(!additional.isEmpty()&&rest>=8){
            PolicySpecR27 interaction=JointStudyR24.propose(ctx,additional.get(0),generation,
                    gateMaxDepth,creation,genStats);
            if(routes.offer("STUDY","JOINT",interaction))rest--;
        }
        if (!additional.isEmpty()) genStats.put(PermutationSearchR24.KEY,permutation.snapshot());
        // This search has no preselected parent, so a lack of
        // survivors cannot permanently stop discovering new mechanisms.
        if(rest>=8){
            PolicySpecR27 found=BoundaryStudyR24.propose(ctx,generation,gateMaxDepth,creation,genStats);
            if(routes.offer("STUDY","BOUNDARY",found))rest--;
        }
        boolean haveParents = !population.isEmpty();
        if(haveParents&&rest>=8){
            PolicySpecR27 response=SwitchStudyR24.propose(ctx,population,generation,gateMaxDepth,creation,genStats);
            if(routes.offer("STUDY","SWITCH",response))rest--;
        }
        if(rest>=8&&genStats.containsKey(ConfidenceRepairR24.PREVIOUS)){
            PolicySpecR27 revised=ConfidenceRepairR24.propose(ctx,generation,creation,genStats);
            if(routes.offer("STUDY","CONFIDENCE",revised))rest--;
        }
        if(rest>=8&&genStats.containsKey(EpisodeStudyR24.PREVIOUS)){
            PolicySpecR27 renewal=EpisodeStudyR24.propose(ctx,generation,gateMaxDepth,creation,genStats);
            if(routes.offer("STUDY","EPISODE",renewal))rest--;
        }
        if(rest>=8&&genStats.containsKey(ResponseStudyR24.PREVIOUS)){
            PolicySpecR27 calibrated=ResponseStudyR24.propose(ctx,generation,gateMaxDepth,creation,genStats);
            if(routes.offer("STUDY","RESPONSE",calibrated))rest--;
        }
        if(rest>=8&&(genStats.containsKey(EpisodeStudyR24.PREVIOUS)||genStats.containsKey(ConfidenceRepairR24.PREVIOUS))){
            PolicySpecR27 calibrated=ArrivalStudyR24.propose(ctx,generation,gateMaxDepth,creation,genStats);
            if(routes.offer("STUDY","ARRIVAL",calibrated))rest--;
        }
        if(rest>=8){
            PolicySpecR27 trajectory=TrajectoryStudyR24.propose(ctx,generation,gateMaxDepth,creation,genStats,experienceR24);
            if(routes.offer("STUDY","TRAJECTORY",trajectory))rest--;
        }
        if(rest>=8&&genStats.get(RuleStudyR24.PREVIOUS)!=null){
            PolicySpecR27 candidateRule=RuleStudyR24.propose(ctx,generation,creation,genStats);
            if(routes.offer("STUDY","RULE",candidateRule))rest--;
        }
        for(String role:BondStudyR24.FIELDS){
            if(rest<8)break;
            PolicySpecR27 molecule=BondStudyR24.propose(ctx,generation,gateMaxDepth,role,creation,genStats);
            if(routes.offer("STUDY",role,molecule))rest--;
        }
        // Discretionary seats only. Neither the family minima nor the
        // unrelated expert, induction and control commitments are consumed.
        if(pathSourceR24!=null)try{
            var paths=PathStudyR24.propose(ctx,generation,rest,creation,genStats,sourceCommit,pathSourceR24,false);
            routes.group("COHORT","PATH",paths);rest-=paths.size();
        }finally{pathSourceR24=null;}
        boolean flexibleActions=false;
        if(genStats.get(ActionStudyR24.PREVIOUS)!=null){
            for(String role:Arrays.asList(ActionSetR24.COVER,ActionSetR24.EXCHANGE)){
                if(rest<8)break;
                PolicySpecR27 action=ActionStudyR24.propose(ctx,generation,gateMaxDepth,role,creation,genStats);
                if(routes.offer("STUDY",role,action))rest--;
            }
            flexibleActions=rest>=8;
        }
        int mut = haveParents ? (int) Math.round(rest * cfg.mutationShare / 1.0) : 0, cx = haveParents ? (int) Math.round(rest * cfg.crossoverShare) : 0;
        int fu = archive.filled() >= 2 ? (int) Math.round(rest * cfg.fusionShare) : 0;
        // The whole-board pool is a separate mathematical experiment.
        // Never spend its seats using credit earned by scalar recombination.
        var branchBudget=new BranchBudgetR35(creation,picks.record,cx,fu,
                population.stream().noneMatch(m->BoardProgramR24.root(m.spec))
                    &&archive.members().stream().noneMatch(BoardProgramR24::root));
        cx=branchBudget.cross;fu=branchBudget.fusion;
        BranchScheduleR24 crossAttempt = null, fusionAttempt = null;
        try(var diversity=ProposalDiversityR24.open(ctx,population,creation,genStats,generation,mut+2*cx)){
            Map<String,Object> pruneStudies = new LinkedHashMap<>();
            for (int i = 0; i < mut; i++) {
                birthBoundaryR24("R24_BIRTH_MUTATION");
                birthProgressR24("变异",births);
                Member p = population.get(ProposalDiversityR24.draw(diversity,rng,population.size(),0,-1));
                IdeaFamilyR27 fam = family(p.island);
                if(BoardProgramR24.root(p.spec)){
                    PolicySpecR27 rewrite=ic.board.create(rng,p.spec,null);
                    routes.offer("REWRITE",p.island,rewrite);
                    continue;
                }
                PolicySpecR27 c=null;
                if(rng.chance(0.3)&&fam!=null){
                    c=fam.mutate(p.spec,rng,ic);
                    routes.offer("FAMILY_MUTATION",fam.id(),c);
                }
                if (c == null) {
                    String operation = picks.pick(rng);
                    PruneStudyR24 study = "M_PRUNE".equals(operation) ? new PruneStudyR24(p.spec,ctx) : null;
                    c = MutationOpsR27.mutate(p.spec,operation,rng,ic,study);
                    picks.proposal(operation,pending.size()+births.size(),c,p.spec);
                    routes.offer("MUTATION",operation,c);
                    if (study != null && (c == null || "M_PRUNE".equals(c.meta.operator))) {
                        Map<String,Object> result = study.report();
                        pruneStudies.putIfAbsent(StatsR27.sha256(JsonR27.write(result)),result);
                    }
                }
            }
            picks.publish(genStats);
            if (!pruneStudies.isEmpty()) genStats.put("pairedPruningR24",pruneStudies);
            // One bounded slot from each existing allocation. No new draws on the old RNG
            // when no compatible parents exist. In particular, no synthetic parent is minted.
            if ((cx > 0 || fu > 0) && generation > 0) {
                Set<String> occupied = new HashSet<>(recordedBirthCandidates);
                List<PolicySpecR27> available = new ArrayList<>();
                for (Member member : population) {
                    if (occupied.add(member.hash())) available.add(member.spec);
                }
                List<PolicySpecR27> elites = archive.members();
                for (PolicySpecR27 elite : elites) if (occupied.add(elite.policyHash())) available.add(elite);
                if (cx > 0) crossAttempt = BranchScheduleR24.attempt(false, available, occupied,
                        ctx, generation, rng.state, staticBranch, creation,Collections.emptyList(),gateMaxDepth);
                if (fu > 0) fusionAttempt = BranchScheduleR24.attempt(true, elites, occupied,
                        ctx, generation, rng.state, onlineBranch, creation,ic.nominatedR24,gateMaxDepth);
                if(cx>0)routes.offer("BRANCH","CROSS",BranchScheduleR24.proposed(crossAttempt));
                if(fu>0)routes.offer("BRANCH","FUSION",BranchScheduleR24.proposed(fusionAttempt));
            }
            if(!ic.nominatedR24.isEmpty()){
                genStats.put("i11NominationsR24",new ArrayList<>(ic.nominatedR24));
                genStats.put("i11NominationStateR24",fu==0?"NO_FUSION_SLOT":fusionAttempt==null?
                        "NO_ELIGIBLE_STUDY":fusionAttempt.record.get("state"));
            }
            for (int i = crossAttempt == null ? 0 : 1; i < cx; i++) {
                birthBoundaryR24("R24_BIRTH_CROSS");
                birthProgressR24("交叉重组",births);
                int first=ProposalDiversityR24.draw(diversity,rng,population.size(),1,-1);
                int other=ProposalDiversityR24.draw(diversity,rng,population.size(),2,first);
                Member a=population.get(first),b=population.get(other);
                if(BoardProgramR24.root(a.spec)||BoardProgramR24.root(b.spec)){
                    if(BoardProgramR24.root(a.spec)&&BoardProgramR24.root(b.spec)){
                        PolicySpecR27 combined=ic.board.create(rng,a.spec,b.spec);
                        routes.offer("CROSS","BOARD",combined);
                    }else routes.offer("CROSS","INCOMPATIBLE",null);
                    continue;
                }
                boolean subtree=branchBudget.subtree(rng,a.spec,b.spec);
                PolicySpecR27 c = subtree ? CrossoverOpsR27.subtree(a.spec, b.spec, rng, generation, ctx) : CrossoverOpsR27.input(a.spec, b.spec, rng, generation, ctx);
                routes.offer("CROSS",subtree?"X_SUBTREE":"X_INPUT",c);
            }
        }
        for (int i = fusionAttempt == null ? 0 : 1; i < fu; i++) {
            birthBoundaryR24("R24_BIRTH_FUSION");
            birthProgressR24("融合",births);
            var pool=archive.members();
            if(pool.stream().filter(BoardProgramR24::root).limit(2).count()==2
                    &&routes.offer("FUSION","BOARD",ic.board.join(pool,rng)))continue;
            routes.offer("FUSION","ARCHIVE",FusionOpsR27.fuse(pool,ctx,rng,generation,researchContext));
        }
        Map<String,Integer> selectedExperts=new LinkedHashMap<>();
        Map<Integer,String> expertTickets=new LinkedHashMap<>();
        for (int i = 0; i < ex; i++) {
            birthBoundaryR24("R24_BIRTH_EXPERT");
            birthProgressR24("专家提案",births);
            String e = researchContext==null?ExpertProposalsR27.EXPERTS[rng.nextInt(16)][0]:researchContext.expertR335(rng);
            selectedExperts.merge(e,1,Integer::sum);
            int ordinal=0;
            for (ExpertProposalsR27.Proposal p : ExpertProposalsR27.propose(e,ic,rng)) {
                String ticket=ExpertTraceR24.issue(p,ctx.data.datasetHash,generation,i,ordinal++,researchContext);
                sink.expert(p,generation);
                if(p.spec!=null)expertTickets.put(births.size(),ticket);
                routes.offer("EXPERT",e+"/"+i,p.spec);
            }
            if(ordinal==0)routes.offer("EXPERT",e+"/"+i,null);
        }
        genStats.put("generatedByFamilyR344",generatedByFamily);
        genStats.put("selectedExpertsR344",selectedExperts);
        if(researchContext!=null&&!researchContext.expertWeightsR335().isEmpty())genStats.put("expertWeightsR335",new LinkedHashMap<>(researchContext.expertWeightsR335()));
        for(ResearchStoreR30R1.Ready r:directedResearch)routes.reserve("DIRECTED",r.proposal,r.child);
        // Use a free generator slot only. Keep all minimum, expert, study
        // and operator allocations, including the actual source proposal.
        if(births.size()<total&&!additional.isEmpty()&&crossAttempt==null&&fusionAttempt==null){
            PolicySpecR27 correction=ResidualGrowthR24.propose(ctx,additional.get(0),generation,
                    gateMaxDepth,creation,genStats);
            routes.offer("STUDY","RESIDUAL",correction);
        }
        // Preserve every earlier quota. Rotate the remaining generator
        // places against the last completed generation's actual queue.
        DiscoveryTurnR24.submit(ctx,generation,gateMaxDepth,total,flexibleActions,
                creation,genStats,sourceCommit,routes);
        // Each study compares an independently relearnt no-spectrum
        // reference. Preserve all earlier reservations, including typed
        // discovery. Alternate first use of spare generator positions.
        if(ctx.split.trainSize()>=300)for(int turn=0;turn<2&&births.size()<total;turn++){
            String law=((generation+turn)&1)==0?BoardSpectrumR24.CYCLE:BoardSpectrumR24.ORDER;
            if(neutral.getOrDefault(BoardSpectrumR24.family(law),0)==0)continue;
            birthBoundaryR24("R24_BIRTH_PERMUTATION_LAW");
            birthProgressR24("检验"+BoardSpectrumR24.title(law),births);
            var item=ic.board.create(rng,null,null,law);
            routes.offer("SPECTRUM",law,item);
        }
        // An unassigned generator seat only. Whole-field quotas and
        // commissioned discovery tasks retain their original precedence.
        if(researchContext!=null&&births.size()<total){
            birthBoundaryR24("R35_BIRTH_DIRECTED_FLOW");
            try(var room=creation.protectReplayR24(ctx.split.selectSize(),births)){
                PolicySpecR27 flow=researchContext.directedFlowR35(ctx,generation,gateMaxDepth,creation);
                routes.offer("DIRECTED","FLOW",flow);
            }
        }
        // Fill any rounding/operator shortfall from generators so every generation has the configured size.
        for (PolicySpecR27 s : births.subList(familyBirths, births.size())) creation.record(familyR31(s), "attempts", 1); // operator/expert/research births
        while (births.size() < total) {
            birthBoundaryR24("R24_BIRTH_FILL");
            birthProgressR24("补充候选",births);
            IdeaFamilyR27 filler = FAMILIES[1 + rng.nextInt(familyCount)]; routes.reserve("FILL",filler.id(),researchContext==null?filler.propose(rng,ic):researchContext.proposeFamilyR31(filler,rng,ic)); creation.record(filler.id(), "attempts", 1); }
        birthBoundaryR24("R24_BIRTH_BIND");
        birthProgressR24("整理待校验草稿",births);
        ic.couplings.bind(births);ic.board.bind(births);
        int birthIndex=0;
        for (PolicySpecR27 s : births) { Pending p = new Pending(); p.spec = s; p.expertTicketR24=expertTickets.get(birthIndex++); p.structural = s != null && (s.meta == null || MutationOpsR27.structural(s.meta.operator)); for(ResearchStoreR30R1.Ready r:directedResearch)if(s==r.child){p.researchProposal=r.proposal;if(r.arm!=null)p.componentPreparationR24=PruneLinkR24.budget(r.arm,creation.sliceCostUnits);break;}pending.add(p); }
        directedResearch=Collections.emptyList();
        count("attempts", births.size());
        genStats.put("submittedProposals",(long)births.size());
        branchBudget.publish(genStats);
        routes.publish(genStats,ctx.data.datasetHash,generation);
        GeneratorStudyR35.advance(genStats,ctx,creation,generation,sourceCommit,ic,picks,ledger,births);
        genStats.put("mutationInvocations",(long)mut);genStats.put("crossoverInvocations",(long)cx);
        genStats.put("fusionInvocations",(long)fu);genStats.put("expertInvocations",(long)ex);
        genStats.put("births", (long) births.size());
        if (crossAttempt != null) staticBranch = publishTrialR24(crossAttempt);
        if (fusionAttempt != null) onlineBranch = publishTrialR24(fusionAttempt);
    }

    private BranchScheduleR24 publishTrialR24(BranchScheduleR24 trial) {
        genStats.put((String)trial.record.get("mode"),trial.snapshot());
        return trial;
    }

    private BranchScheduleR24 resultR24(BranchScheduleR24 trial, boolean afterSelection) {
        if (trial == null || !trial.current(generation) || trial.record.get("authorizedProgram") == null)
            return trial;
        if (afterSelection) {
            if (!"BORN".equals(trial.record.get("gate"))) return trial;
            for (Member m : population) if (trial.matches(m.spec))
                return publishTrialR24(trial.update("selection","SURVIVED"));
            for (Pending p : pending) if (p.spec != null && p.spec.meta != null &&
                    trial.record.get("parents").equals(p.spec.meta.parents) &&
                    pendingSpecJson(p) != null && trial.matches(p.spec)) {
                boolean deferred = p.state.startsWith("DEFERRED");
                String reason = p.reason == null || p.reason.isEmpty() ? "POPULATION_CAP" : p.reason;
                return publishTrialR24(trial.update("selection",deferred ? "DEFERRED" : "RETIRED")
                        .update("selectionReason",reason));
            }
            return publishTrialR24(trial.update("selection","MISSING"));
        }
        for (Pending p : pending) if (p.spec != null && p.spec.meta != null && trial.record.get("parents").equals(p.spec.meta.parents) && pendingSpecJson(p) != null &&
                trial.record.get("authorizedProgram").equals(StatsR27.sha256(p.spec.fullJson()))) {
            return publishTrialR24(trial.update("gate",p.state).update("gateReason",p.reason));
        }
        return publishTrialR24(trial.update("gate","MISSING_PROPOSAL"));
    }

    private static void recordEquivalentR24(List<Map<String,Object>> samples,String axis,String first,String alias,String scope){
        if(samples.size()>=256)return;
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("matchedBy",axis);row.put("kept",first);row.put("declined",alias);row.put("scope",scope);
        samples.add(row);
    }

    /**
     * Compute fixed-graph probe pages before making any decision or preparing an
     * insert. Rebuilding the entire population, lineage, ablations and SQL for
     * every page made retries quadratic on device. This pass cannot propose,
     * admit, reject or write a policy. Branch trials, pruning, and model-dependent
     * evaluation stay behind their own original checks.
     */
    private void prepareFixedProbesR24(Set<String> existing){
        if(evaluations==null)return;
        String config=gate.probeConfigurationR24();
        Set<String> visited=new HashSet<>();
        for(Pending p:pending){
            CooperativeContinuationR26.poll();
            if(!"NEW".equals(p.state)||p.spec==null||p.spec.meta==null||p.spec.ast==null
                    ||p.spec.ast.modelPositions!=0||"M_PRUNE".equals(p.spec.meta.operator)
                    ||p.spec.meta.reason==null||p.spec.meta.reason.startsWith("R23 score pair ")
                    ||BranchUpdateR24.present(p.spec.ast))continue;
            if(!BirthGateR27.candidateContract(p.spec).ok)continue;
            String policy=p.spec.policyHash();
            if(recordedBirthCandidates.contains(policy)||existing.contains(policy)||!visited.add(policy)
                    ||evaluations.scheduled(p.spec,config))continue;
            if(priorProgram(p.spec)!=null)continue;
            gate.checkCandidate(p.spec,evaluations);
        }
        evaluations.reservePublicationTime();
    }

    void stepGate() {
        BoardTrialHistoryR35.carry(genStats,ctx,generation);
        GeneratorRoutesR35.open(genStats,ctx.data.datasetHash,generation,pending);
        BranchBudgetR35.validateSource(genStats,creation);
        BoardFailureR35.verify(genStats,pending,ctx,generation);
        CardStudyR35.checkDraft(genStats,pending,ctx,generation);
        Set<String> admittedPaths;
        try{admittedPaths=PathStudyR24.reopen(ctx,generation,creation,genStats,sourceCommit,pathSourceR24);}
        finally{pathSourceR24=null;}
        Set<String> existing = new HashSet<>();
        Map<String,PolicySpecR27> parentPrograms = new HashMap<>();
        Set<String> existingShapes = new HashSet<>(), localStrategies=new HashSet<>();
        Map<String,String> admittedPrograms=new LinkedHashMap<>(),admittedActions=new LinkedHashMap<>();
        List<Map<String,Object>> priorEquivalents=new ArrayList<>();
        for(Member m:population){CooperativeContinuationR26.poll();existing.add(m.hash());}
        prepareFixedProbesR24(existing);
        for (Member m : population) {
            CooperativeContinuationR26.poll();
            parentPrograms.put(m.hash(),m.spec);
            existingShapes.add(FormulaIdentityR341.structure(m.spec));
            localStrategies.add(new FormulaMechanismR24(m.spec).strategy);
        }
        for (PolicySpecR27 member : archive.members()) parentPrograms.putIfAbsent(member.policyHash(),member);
        Set<String> seenThisGen = new HashSet<>();
        Set<String> executableThisGen = new HashSet<>();
        List<Map<String,Object>> formulaEvidence = new ArrayList<>();
        List<Pending> bornThisGeneration=new ArrayList<>();List<Object> localBehaviorDuplicates=new ArrayList<>();int localBehaviorDuplicatesTotal=0;
        int rejected = 0, noop = 0, dup = 0, structural = 0, valid=0, behavioral=0; Map<String, Integer> reasons = new LinkedHashMap<>(); researchInfluencedR31 = 0;
        for (Pending p : pending) { CooperativeContinuationR26.poll();
            if("RESEARCH_STALE".equals(p.state)||"SKIPPED_REFUTED".equals(p.state)){rejected++;continue;}
            BirthGateR27.Verdict contract = BirthGateR27.candidateContract(p.spec);
            if (!contract.ok) {
                p.state = "REJECTED"; p.reason = contract.detail; rejected++;
                reasons.merge(contract.detail, 1, Integer::sum);
                if (pendingSpecJson(p) != null) sink.policy(p.spec, "REJECTED", "BIRTH_REJECTED(" + contract.reason + "):" + contract.detail, generation, ctx.data.datasetHash);
                continue;
            }
            // These are newly commissioned births. Never rewrite a stored executable.
            String unreachable=RouteGuardR24.reject(p.spec.ast);
            if(unreachable!=null){
                p.state="REJECTED";p.reason=unreachable;rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,"REJECTED",p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            String familyR31 = familyR31(p.spec); creation.record(familyR31, "contractValid", 1);valid++;
            String h = p.spec.policyHash();
            Map<String,PolicySpecR27> lineage=parentPrograms;
            if(PathStudyR24.tracks(p.spec)?!admittedPaths.contains(p.spec.fullJson()):
                    !PathStudyR24.inherited(p.spec,lineage)){
                p.state="REJECTED";p.reason="UNREPRODUCIBLE_ORTHOGONAL_PATH";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(OrderStudyR24.tracks(p.spec)){
                lineage=OrderStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation,sourceCommit);
                if(lineage==null){
                    p.state="REJECTED";p.reason="UNREPRODUCIBLE_ORDER_SOURCE";rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
            }else if(RankTransportR24.present(p.spec.ast)){
                p.state="REJECTED";p.reason="UNKNOWN_ORDER_SOURCE";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(FlowStudyR24.tracks(p.spec)){
                var original=FlowStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation);
                if(original==null){
                    p.state="REJECTED";p.reason="UNREPRODUCIBLE_POSITION_FLOW";rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
                // A retired source belongs only to this receipt. Do not
                // add it to the generator pool or a sibling's ancestry.
                lineage=Collections.singletonMap(original.policyHash(),original);
            }else if(!FlowStudyR24.inherited(p.spec,lineage)){
                p.state="REJECTED";p.reason="UNKNOWN_FLOW_OPERAND";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(RemapStudyR24.tracks(p.spec)
                    ?!RemapStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation,sourceCommit)
                    :!RemapStudyR24.inherited(p.spec,lineage)){
                p.state="REJECTED";p.reason="UNREPRODUCIBLE_POSITION_REMAP";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(CircuitStudyR24.tracks(p.spec)
                    ?!CircuitStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation,sourceCommit)
                    :!CircuitStudyR24.inherited(p.spec,lineage)){
                p.state="REJECTED";p.reason="UNREPRODUCIBLE_RELATION_CIRCUIT";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(LagStudyR24.tracks(p.spec)
                    ?!LagStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation,sourceCommit)
                    :!LagStudyR24.inherited(p.spec,lineage)){
                p.state="REJECTED";p.reason="UNREPRODUCIBLE_LAG_PATH";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(MatrixStudyR24.tracks(p.spec)){
                lineage=MatrixStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation,sourceCommit);
                if(lineage==null){
                    p.state="REJECTED";p.reason="UNREPRODUCIBLE_MATRIX_STUDY";rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
            }else if(!MatrixStudyR24.inherited(p.spec,lineage)){
                p.state="REJECTED";p.reason="UNKNOWN_MATRIX_EXPRESSION";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(TripleStudyR24.tracks(p.spec)
                    ?!TripleStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation,sourceCommit)
                    :!TripleStudyR24.inherited(p.spec,lineage)){
                p.state="REJECTED";p.reason="UNREPRODUCIBLE_TRIPLE_PATH";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(!SurfaceStudyR24.tracks(p.spec)&&!SurfaceStudyR24.inherited(p.spec,lineage)){
                p.state="REJECTED";p.reason="UNKNOWN_RANK_OPERAND";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(SurfaceStudyR24.tracks(p.spec)){
                var donors=SurfaceStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation);
                if(donors==null){
                    p.state="REJECTED";p.reason="UNREPRODUCIBLE_RANK_GEOMETRY";rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
                for(var donor:donors)parentPrograms.put(donor.policyHash(),donor);
            }
            if(ActionStudyR24.tracks(p.spec)){
                var sources=ActionStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation);
                if(sources==null){
                    p.state="REJECTED";p.reason="UNREPRODUCIBLE_ACTION_SET";rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
                for(var original:sources)parentPrograms.put(original.policyHash(),original);
            }
            if(RuleStudyR24.tracks(p.spec)){
                var original=RuleStudyR24.admitted(genStats,p.spec,ctx,generation,creation);
                if(original==null){
                    p.state="REJECTED";p.reason="UNREPRODUCIBLE_CONDITIONAL_RULE";rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
                parentPrograms.put(original.policyHash(),original);
            }
            if(ResponseStudyR24.tracks(p.spec)){
                var original=ResponseStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation);
                if(original==null){
                    p.state="REJECTED";p.reason="UNREPRODUCIBLE_RANK_RESPONSE";rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,"REJECTED",p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
                parentPrograms.put(original.policyHash(),original);
            }
            if(ArrivalStudyR24.tracks(p.spec)){
                var original=ArrivalStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation);
                if(original==null){
                    p.state="REJECTED";p.reason="UNREPRODUCIBLE_ARRIVAL_REPAIR";rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,"REJECTED",p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
                parentPrograms.put(original.policyHash(),original);
            }
            if(EpisodeStudyR24.tracks(p.spec)){
                var original=EpisodeStudyR24.admitted(genStats,p.spec,ctx,generation,gateMaxDepth,creation);
                if(original==null){
                    p.state="REJECTED";p.reason="UNREPRODUCIBLE_RANK_RENEWAL";rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,"REJECTED",p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
                parentPrograms.put(original.policyHash(),original);
            }
            if(ConfidenceRepairR24.tracks(p.spec)){
                var original=ConfidenceRepairR24.admitted(genStats,p.spec,ctx,generation,creation);
                if(original==null){
                    p.state="REJECTED";p.reason="UNREPRODUCIBLE_CALIBRATION_FAILURE";rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,"REJECTED",p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
                parentPrograms.put(original.policyHash(),original);
            }
            if(TrajectoryStudyR24.tracks(p.spec)&&!TrajectoryStudyR24.admitted(genStats,p.spec,
                    ctx,generation,gateMaxDepth,creation)){
                p.state="REJECTED";p.reason="UNREPRODUCIBLE_TRAJECTORY";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(BondStudyR24.tracks(p.spec)&&!BondStudyR24.admitted(genStats,p.spec,
                    ctx,generation,gateMaxDepth,creation)){
                p.state="REJECTED";p.reason="UNREPRODUCIBLE_BOND";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(BoundaryStudyR24.tracks(p.spec)&&!BoundaryStudyR24.admitted(genStats,p.spec,
                    ctx,generation,gateMaxDepth,creation)){
                p.state="REJECTED";p.reason="UNREPRODUCIBLE_BOUNDARY_GRAPH";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(SwitchStudyR24.tracks(p.spec)&&!SwitchStudyR24.admitted(genStats,population,p.spec,
                    ctx,generation,gateMaxDepth,creation)){
                p.state="REJECTED";p.reason="UNREPRODUCIBLE_SWITCH_TREE";rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if(JointStudyR24.tracks(p.spec)){
                PolicySpecR27 original=JointStudyR24.admitted(genStats,p.spec,bornThisGeneration,
                        ctx,generation,gateMaxDepth,creation);
                if(original==null){
                    p.state="REJECTED";p.reason="UNREPRODUCIBLE_JOINT_RANK";rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,p.state,p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
                parentPrograms.put(original.policyHash(),original);
            }
            if(ResidualGrowthR24.OP.equals(p.spec.meta.operator)){
                PolicySpecR27 parent=ResidualGrowthR24.admitted(genStats.get(ResidualGrowthR24.KEY),
                        genStats.get(ResidualFeedbackR24.PREVIOUS),p.spec,bornThisGeneration,ctx,
                        generation,gateMaxDepth,creation);
                if(parent==null){
                    p.state="REJECTED";
                    p.reason="UNREPRODUCIBLE_RESIDUAL_PARENT";
                    rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    continue;
                }
                parentPrograms.put(parent.policyHash(),parent);
            }
            if ("M_PRUNE".equals(p.spec.meta.operator) && (p.spec.meta.parents.size() != 1 ||
                    !PruneStudyR24.verified(genStats.get("pairedPruningR24"),ctx,
                            parentPrograms.get(p.spec.meta.parents.get(0)),p.spec))) {
                p.state="REJECTED";
                p.reason="NO_REPRODUCIBLE_PARENT_PRUNE";
                rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                sink.policy(p.spec,"REJECTED",p.reason,generation,ctx.data.datasetHash);
                continue;
            }
            if("F_STACK".equals(p.spec.meta.operator)&&"mix".equals(p.spec.ast.op)){
                p.state="REJECTED";
                p.reason="UNMEASURED_ARCHIVE_BLEND";
                rejected++;
                reasons.merge(p.reason,1,Integer::sum);
                continue;
            }
            boolean activeBranches = BranchUpdateR24.present(p.spec.ast);
            boolean staticCross = p.spec.meta.reason.startsWith("R23 score pair ");
            if (activeBranches || staticCross) {
                BranchScheduleR24 trial = activeBranches ? onlineBranch : staticBranch;
                if (trial == null || !trial.permits(p.spec, parentPrograms, generation, ctx)) {
                    p.state="REJECTED";
                    p.reason="BRANCH_NEEDS_MATCHING_COMPARISON";
                    rejected++;
                    reasons.merge(p.reason,1,Integer::sum);
                    sink.policy(p.spec,"REJECTED",p.reason,generation,ctx.data.datasetHash);
                    continue;
                }
            }
            if (recordedBirthCandidates.contains(h)) {
                if (activeBranches || staticCross) for (String parent : p.spec.meta.parents)
                    sink.lineage(h,parent,role(p.spec.meta.operator),p.spec.meta.operator,generation);
                p.state = "DUPLICATE_BEHAVIOR";
                p.reason = "POLICY_HASH_ALREADY_RECORDED";
                dup++;
                creation.record(familyR31, "duplicate", 1);
                continue;
            }
            if (existing.contains(h) || !seenThisGen.add(h)) { p.state = "DUPLICATE_BEHAVIOR"; p.reason = "SAME_POLICY_HASH"; dup++; creation.record(familyR31, "duplicate", 1); continue; }
            CooperativeContinuationR26.poll();
            String executable=FormulaIdentityR341.normalizedPolicy(p.spec);
            if(executableThisGen.contains(executable)) {
                p.state="DUPLICATE_BEHAVIOR";p.reason="EXECUTABLE_EQUIVALENT_IN_GENERATION";
                dup++;creation.record(familyR31,"duplicate",1);continue;
            }
            {
                String prior=priorProgram(p.spec);
                if(prior!=null){
                    p.state="DUPLICATE_BEHAVIOR";p.reason="LIBRARY_EXECUTABLE_EQUIVALENT:"+prior;
                    dup++;creation.record(familyR31,"duplicate",1);
                    recordEquivalentR24(priorEquivalents,"EXECUTABLE",prior,h,"");
                    continue;
                }
            }
            BirthGateR27.Verdict v = gate.checkCandidate(p.spec,evaluations);
            if (!v.ok && v.reason == BirthGateR27.Reason.DUPLICATE) {
                p.state="DUPLICATE_BEHAVIOR";p.reason=v.detail;
                dup++;creation.record(familyR31,"duplicate",1);continue;
            }
            if (!v.ok) { p.state = "REJECTED"; p.reason = v.reason + ":" + v.detail; rejected++; reasons.merge(v.reason.name(), 1, Integer::sum); sink.policy(p.spec, "REJECTED", "BIRTH_REJECTED(" + v.reason + "):" + v.detail, generation, ctx.data.datasetHash); continue; }
            p.boundProbe=new TrainingProbeR35(gate,p.spec,v);
            p.sig=p.boundProbe.copy();
            if(OrderStudyR24.tracks(p.spec)||FlowStudyR24.tracks(p.spec)){
                String same=OrderStudyR24.tracks(p.spec)?OrderStudyR24.duplicate(gate,ctx,p.spec,lineage,p.sig)
                        :FlowStudyR24.duplicate(gate,ctx,p.spec,lineage.get(p.spec.meta.parents.get(0)),p.sig);
                if(same!=null){
                    p.reason=same;
                    if("SIGNATURE_EQUALS_PARENT".equals(same)){p.state="NO_OP";noop++;}
                    else{p.state="DUPLICATE_BEHAVIOR";dup++;}
                    creation.record(familyR31,"duplicate",1);
                    continue;
                }
            }
            if (p.spec.meta != null && p.spec.meta.parents.size() == 1 && !"LEGACY_SEED".equals(p.spec.meta.operator)) {
                int[] parentSig = gate.signatureOf(p.spec.meta.parents.get(0));
                if (parentSig != null && gate.sameTarget(p.spec.meta.parents.get(0),p.spec.position) && Arrays.equals(parentSig, v.signature)) { p.state = "NO_OP"; p.reason = "SIGNATURE_EQUALS_PARENT"; noop++; creation.record(familyR31, "duplicate", 1); continue; }
            }
            {
                String prior=priorActions(gate.evidenceScopeR31(),p.spec.position,v.signature);
                if(prior!=null){
                    p.state="DUPLICATE_BEHAVIOR";p.reason="LIBRARY_SAME_PROBE_ACTIONS:"+prior;
                    dup++;creation.record(familyR31,"duplicate",1);
                    recordEquivalentR24(priorEquivalents,"ACTION_SEQUENCE",prior,h,gate.evidenceScopeR31());
                    continue;
                }
            }
            CooperativeContinuationR26.poll();
            String d = gate.duplicateOf(v.signature,p.spec.position);double localSimilarity=Double.NaN;
            if(d==null)for(Pending sibling:bornThisGeneration)if(sibling.spec.position==p.spec.position||sibling.sig.length==0&&v.signature.length==0){double similarity=BirthGateR27.jaccard(sibling.sig,v.signature);if(similarity>=BirthGateR27.DUPLICATE_JACCARD){d=sibling.spec.policyHash();localSimilarity=similarity;break;}}
            if (d != null) { p.state = "DUPLICATE_BEHAVIOR"; p.reason = "JACCARD>=0.95:" + d; dup++; creation.record(familyR31, "duplicate", 1);
                if(Double.isFinite(localSimilarity))localBehaviorDuplicatesTotal++;if(Double.isFinite(localSimilarity)&&localBehaviorDuplicates.size()<256){Map<String,Object> receipt=new LinkedHashMap<>();receipt.put("keptPolicy",d);receipt.put("droppedPolicy",h);receipt.put("similarity",localSimilarity);receipt.put("droppedPosition",p.spec.position);receipt.put("stage","BIRTH_SAME_GENERATION");receipt.put("datasetHash",ctx.data.datasetHash);receipt.put("probeScope","ORIGINAL_BIRTH_GATE_PROBE_SAME_TARGET_OR_BOTH_NO_ACT");receipt.put("signatureHash",StatsR27.sha256(Arrays.toString(v.signature)));localBehaviorDuplicates.add(receipt);}continue; }
            p.state = "BORN";
            bornThisGeneration.add(p);
            executableThisGen.add(executable);
            CooperativeContinuationR26.poll();
            String shape=FormulaIdentityR341.structure(p.spec);
            String category=FormulaIdentityR341.origin(p.spec);
            List<Object> parentEdits=new ArrayList<>();
            List<String> parentsInFormula=p.spec.meta==null?Collections.emptyList():p.spec.meta.parents;
            boolean allParentsKnown=true, knownChange=!parentsInFormula.isEmpty();
            for(String parentHash:parentsInFormula){
                PolicySpecR27 parent=lineage.get(parentHash);
                if(parent==null){allParentsKnown=false;continue;}
                Map<String,Object> change=new LinkedHashMap<>();
                change.put("parent",parentHash);
                List<Object> edits=new ArrayList<>();
                for(FormulaIdentityR341.NodeEdit edit:FormulaIdentityR341.diff(parent.ast,p.spec.ast)) edits.add(edit.fields());
                change.put("edits",edits);
                String parentShape=FormulaIdentityR341.structure(parent);
                change.put("parentStructure",parentShape);
                parentEdits.add(change);
                boolean graphChanged=FormulaIdentityR341.graphChangeR24(parent,p.spec);
                change.put("graphChanged",graphChanged);
                // Copying either parent is not a new fusion.
                knownChange&=graphChanged;
                CooperativeContinuationR26.poll();
            }
            if(!parentsInFormula.isEmpty()) category=!allParentsKnown?"PARENT_PROGRAM_UNAVAILABLE"
                    :knownChange?"STRUCTURAL_PROPOSAL_AWAITING_PAIRED_ABLATION":"PARAMETER_VARIANT";
            boolean supportedBehavior=v.behavior.supported>0 && p.sig.length>0;
            CooperativeContinuationR26.poll();
            Map<String,Object> ablation=null;
            if(allParentsKnown&&knownChange&&supportedBehavior&&parentsInFormula.size()==1
                    &&!SetIntersectionPolicyR30.exact(p.spec)){
                PolicySpecR27 parent=lineage.get(parentsInFormula.get(0));
                if(parent.position==p.spec.position){
                    PolicyAstR27.Node reverted=FormulaIdentityR341.revertSingleEditR341(parent.ast,p.spec.ast);
                    if(reverted!=null){
                        PolicySpecR27 control=p.spec.withAst(reverted,p.spec.meta);
                        if(FailureProfileR30.legal(control)){
                            ablation=FusionStudyR30R1.componentAblationR341(p.spec,control,ctx);
                            if(((Number)ablation.get("selectionChanges")).intValue()>0)category="STRUCTURAL_PROPOSAL_WITH_PAIRED_ABLATION";
                        }
                    }
                }
            }
            CooperativeContinuationR26.poll();
            FormulaMechanismR24 kind=new FormulaMechanismR24(p.spec);
            FormulaCatalogR24.Entry entry=new FormulaCatalogR24.Entry(p.spec,kind,gate.evidenceScopeR31(),p.sig);
            boolean firstIdea=false,firstStrategy=false;
            if(catalogR24!=null){
                firstIdea=catalogR24.firstIdea(entry);
                firstStrategy=catalogR24.firstStrategy(entry);
                sink.catalog(entry);
            }else{
                admittedPrograms.put(entry.program,entry.policy);
                if(!entry.actions.isEmpty())admittedActions.put(entry.actions,entry.policy);
            }
            if(!kind.substantive&&category.startsWith("ROOT_PROPOSAL"))category="DESCRIPTOR_OR_CONTROL";
            p.structural=(category.startsWith("ROOT_PROPOSAL")||category.startsWith("STRUCTURAL_PROPOSAL"))
                    && kind.substantive && supportedBehavior && existingShapes.add(shape)
                    && localStrategies.add(kind.strategy) && (catalogR24==null||firstStrategy);
            if(p.structural)structural++;
            if(supportedBehavior)behavioral++;
            Map<String,Object> evidence=new LinkedHashMap<>();
            kind.describe(evidence);
            evidence.put("libraryChecked",catalogR24!=null);
            evidence.put("earliestIdeaRecord",firstIdea);evidence.put("earliestStrategyRecord",firstStrategy);
            evidence.put("structuralCandidate",p.structural);evidence.put("effectiveFamilyConfirmed",false);
            evidence.put("program",entry.program);evidence.put("actionSequence",entry.actions);
            evidence.put("policy",h);evidence.put("executable",executable);evidence.put("structure",shape);
            evidence.put("probeScope",gate.evidenceScopeR31());evidence.put("probeSupport",v.behavior.supported);
            evidence.put("probabilityHash",v.behavior.probabilitySha256);evidence.put("decisionHash",v.behavior.decisionSha256);
            evidence.put("generatorR24",p.spec.meta==null?"":p.spec.meta.idea);
            evidence.put("origin",category);evidence.put("parentEdits",parentEdits);
            if(ablation!=null)evidence.put("sameInputUndoEdit",ablation);
            formulaEvidence.add(evidence);
            creation.record(familyR31, "unique", 1);
            // R31-B08-C02: influenced = born with a research reference AND different from every parent (an unchanged child is no consumption).
            if (!ResearchContextR30R1.references(p.spec).isEmpty() && (p.spec.meta == null || !p.spec.meta.parents.contains(h))) researchInfluencedR31++;
            CooperativeContinuationR26.poll();
            sink.admitted(p.spec,p.spec.meta==null?"":p.spec.meta.reason,generation,ctx.data.datasetHash,category,supportedBehavior);
            if (p.spec.meta != null) for (String parent : p.spec.meta.parents) sink.lineage(h, parent, role(p.spec.meta.operator), p.spec.meta.operator, generation);
        }
        List<String> children=new ArrayList<>(bornThisGeneration.size());
        Set<String> parents=new java.util.TreeSet<>();
        for(Pending child:bornThisGeneration){
            CooperativeContinuationR26.poll();
            children.add(child.spec.policyHash());
            if(child.spec.meta!=null)parents.addAll(child.spec.meta.parents);
        }
        if(genStats.get(ResidualGrowthR24.KEY) instanceof Map){
            Object child=((Map<?,?>)genStats.get(ResidualGrowthR24.KEY)).get("child");
            if(child instanceof String)genStats.put("residualGateR24",pendingState((String)child));
        }
        genStats.put("contractValidProposals",(long)valid);
        MechanismStudyR24.account(genStats,pending,ctx,false);
        genStats.put("publishedBirths",(long)children.size());
        genStats.put("birthPolicyHashes",children);
        genStats.put("birthBuildR24",sourceCommit);
        genStats.put("parentCohortHashes",new ArrayList<>(parents));
        genStats.put("researchInfluencedBirths", (long) researchInfluencedR31); researchInfluencedR31 = 0;
        genStats.put("formulaBirthProbe",formulaEvidence);
        genStats.put("priorEquivalenceR24",priorEquivalents);
        if(researchContext!=null)genStats.put("isolatedResearchSources",researchContext.isolatedSourcesR341());
        genStats.put("probeActingDistinctBirths",(long)behavioral);
        genStats.put("probeAbstainingDistinctBirths",(long)(bornThisGeneration.size()-behavioral));
        count("uniquePolicies", seenThisGen.size()); count("structuralCandidates", structural);
        // The serialized historical counter includes the one distinct all-HOLD signature.
        // Evidence of actionable discovery is reported separately and attached to each birth.
        OperatorBudgetR24.closeGate(genStats,pending);
        count("behaviorNovel",bornThisGeneration.size());
        staticBranch = resultR24(staticBranch,false);
        onlineBranch = resultR24(onlineBranch,false);
        genStats.put("rejected", (long) rejected); genStats.put("noOp", (long) noop); genStats.put("duplicates", (long) dup); genStats.put("rejectReasons", new LinkedHashMap<String, Object>(reasons));genStats.put("sameGenerationBehaviorDuplicates",localBehaviorDuplicates);genStats.put("sameGenerationBehaviorDuplicatesTotal",localBehaviorDuplicatesTotal);genStats.put("sameGenerationBehaviorDuplicatesOmitted",Math.max(0,localBehaviorDuplicatesTotal-localBehaviorDuplicates.size()));
        // A paused or rejected gate must not poison a retry.
        detachedPrograms.putAll(admittedPrograms);
        detachedActions.putAll(admittedActions);
    }

    /** Malformed rejected proposals have no valid policy identity; retain their reason in the cursor/generation,
     * without minting a fake identity or crashing while serializing the pending list. */
    private static String pendingSpecJson(Pending p) {
        if (p.spec == null) return null;
        try { return p.spec.fullJson(); }
        catch (RuntimeException invalid) {
            if ("REJECTED".equals(p.state) || !BirthGateR27.candidateContract(p.spec).ok) return null;
            throw invalid;
        }
    }

    static String role(String op) {
        if (op == null) return "PARENT";
        switch (op) { case "F_STACK": return "FUSION_MEMBER"; case "X_SUBTREE": case "X_INPUT": return "CROSSOVER_PARENT"; case "ABI_REBIRTH": return "ABI_REBIRTH"; case "EXPERT_PROPOSAL": return "EXPERT_PARENT"; default: return "PARENT"; }
    }

    /** Optional data-parallel executor for the REPLAY step (the research pool's compute threads). */
    public transient java.util.concurrent.ExecutorService executor;
    /** R27.2: replay runs on one thread while this returns true (set by RuntimeR27 to "P0 analysis/settlement running"). */
    public transient java.util.function.BooleanSupplier serialWhile;
    public final List<Long> candidateReplayMs = new ArrayList<>();

    void stepReplay() {
        enterUseR31();try{stepReplayOwnedR31();}finally{leaveUseR31();}
    }
    private final List<Pending> deferredThisReplayR31 = new ArrayList<>();
    private void stepReplayOwnedR31() {
        long t0 = System.nanoTime(); candidateReplayMs.clear();
        List<Pending> born = new ArrayList<>(); int rows = ctx.split.selectTo - ctx.split.selectFrom; long deferred = 0;
        long replayBefore=creation.replayCostR35();
        for (Pending p : pending) if (p.state.equals("BORN")) {
            long units = CreationBudgetR31.costUnits(p.spec, rows);
            if (creation.admit(familyR31(p.spec), units)) { born.add(p); continue; }
            // R31-B07-C03: over the slice or the generation budget; deferred with its reason, never replayed now.
            p.state = "DEFERRED_CREATION_BUDGET"; p.reason = "R31_CREATION_BUDGET:units=" + units + ":spent=" + creation.spentThisGeneration() + "/" + creation.generationCostUnits; deferred++;
            deferredThisReplayR31.add(p);
        }
        try {
            replayAdmittedR31(born, t0);
            induction.measure(ctx,generation,pending,creation,evaluations);
            permutation.measure(ctx,generation,pending,creation,evaluations);
            ResidualFeedbackR24.measure(genStats,pending,ctx);
            JointStudyR24.measure(genStats,pending,ctx);
            SwitchStudyR24.measure(genStats,pending,ctx);
            BoundaryStudyR24.measure(genStats,pending,ctx);
            ActionStudyR24.measure(genStats,pending,ctx);
            SurfaceStudyR24.measure(genStats,pending,ctx);
            BondStudyR24.measure(genStats,pending,ctx);
            TrajectoryStudyR24.measure(genStats,pending,ctx);
            RuleStudyR24.measure(genStats,pending,ctx,creation);
            ConfidenceRepairR24.measure(genStats,pending,ctx);
            EpisodeStudyR24.measure(genStats,pending,ctx);
            ArrivalStudyR24.measure(genStats,pending,ctx);
            ResponseStudyR24.measure(genStats,pending,ctx);
            FlowStudyR24.measure(genStats,pending,ctx);
            PathStudyR24.measure(genStats,pending,ctx,generation,sourceCommit);
            RemapStudyR24.measure(genStats,pending,ctx,sourceCommit);
            CircuitStudyR24.measure(genStats,pending,ctx,sourceCommit);
            LagStudyR24.measure(genStats,pending,ctx,sourceCommit);
            TripleStudyR24.measure(genStats,pending,ctx,sourceCommit);
            MatrixStudyR24.measure(genStats,pending,ctx,sourceCommit);
            OrderStudyR24.measure(genStats,pending,ctx,sourceCommit);
            long actualUnits=0;
            for(Pending paid:born){
                if(paid.trace==null)throw new IllegalStateException("R35_CREATION_NO_TRACE");
                actualUnits=Math.addExact(actualUnits,CreationBudgetR31.costUnits(paid.spec,rows));
            }
            creation.checkBalanceR35();
            if(actualUnits!=creation.replayCostR35()-replayBefore)
                throw new IllegalStateException("R35_CREATION_REPLAY_COST");
            DevelopmentPairsR35.freeze(genStats,ctx,generation,creation,population,archive,pending);
        }
        catch (RuntimeException | Error unfinished) { for (Pending p : deferredThisReplayR31) { p.state = "BORN"; p.reason = ""; } deferredThisReplayR31.clear(); throw unfinished; }
        // Deferral records are written only once the step has completed (same sink transaction as the cursor).
        for (Pending p : deferredThisReplayR31) sink.policy(p.spec, "RETIRED", "R31_CREATION_BUDGET_DEFERRED:" + p.reason.substring("R31_CREATION_BUDGET:".length()), generation, ctx.data.datasetHash);
        deferredThisReplayR31.clear();
        List<Object> prunedReplay = new ArrayList<>();
        // A legacy replay may lack provenance. It can be evaluated, but cannot
        // claim a paired prune experiment without an explicit operator.
        for (Pending candidate : born) if (candidate.spec.meta != null
                && "M_PRUNE".equals(candidate.spec.meta.operator))
            prunedReplay.add(PruneStudyR24.replay(candidate.spec,candidate.trace,ctx));
        if (!prunedReplay.isEmpty()) genStats.put("pairedPruneReplayR24",prunedReplay);
        // Record all completed comparisons before halving can remove even
        // one child. Production publishes this with the same durable cursor.
        // Detached numerical replay has no sink. Never discard an attributed
        // development result on a detached production cursor.
        for(Pending candidate:born) {
            if(sink!=null) sink.development(ctx,candidate.spec,generation,candidate.trace);
            else if(candidate.spec.meta!=null) throw new IllegalStateException("R24_DEVELOPMENT_SINK_REQUIRED");
        }
        MechanismStudyR24.account(genStats,pending,ctx,true);
        genStats.put("developmentReplayCompleted",(long)born.size());
        genStats.put("creationDeferred", deferred); genStats.put("creationSpentUnits", creation.spentThisGeneration());
        replayStatsR31(t0);
    }
    private void replayAdmittedR31(List<Pending> born, long t0) {
        // A parent continuation already owns its compute permit. The configured serial mode stays on that
        // research parent; executor saturation never falls back onto an arbitrary caller/realtime thread.
        if (evaluations != null || executor == null || (serialWhile != null && serialWhile.getAsBoolean())) {
            for (Pending p : born) { ExecutionBudgetR26.poll(); replayOne(p); }
        } else {
            java.util.ArrayDeque<java.util.concurrent.Future<ReplayResultR31>> inFlight = new java.util.ArrayDeque<>();
            int submitted = 0, applied = 0;
            try {
                while (applied < born.size()) {
                    ExecutionBudgetR26.poll();
                    long admissionStart = System.nanoTime();
                    while (submitted < born.size() && inFlight.size() < 2) {
                        Pending candidate = born.get(submitted);
                        try {
                            inFlight.addLast(executor.submit(() -> {
                                enterUseR31();try {
                                Integer previousLimit = ReplayEvaluatorR27.enterEvolutionR30(ctx.split.selectTo);
                                try { ExecutionBudgetR26.poll(); return calculateReplayR31(candidate); }
                                finally { ReplayEvaluatorR27.leaveEvolutionR30(previousLimit); }
                                }finally{leaveUseR31();}
                            }));
                            submitted++;
                        } catch (java.util.concurrent.RejectedExecutionException capacity) {
                            ExecutionBudgetR26.phase("RESOURCE_WAIT:R31_COMPUTE_CAPACITY_WAIT");
                            // One accepted helper can continue. If none was accepted, give completed helper
                            // wrappers at most 50 ms to return their permits, polling cancellation between waits.
                            if (!inFlight.isEmpty()) break;
                            if (executor.isShutdown() || System.nanoTime() - admissionStart >= 50_000_000L)
                                throw new CooperativeContinuationR26.CapacityUnavailable();
                            ExecutionBudgetR26.poll(); java.util.concurrent.locks.LockSupport.parkNanos(2_000_000L);
                        }
                    }
                    ExecutionBudgetR26.phase("EVOLUTION_REPLAY_HELPER_WAIT");
                    ReplayResultR31 result = awaitReplayR31(inFlight.getFirst());
                    inFlight.removeFirst(); applyReplayR31(born.get(applied++), result);
                }
            } finally {
                // Future cancellation is a request. ResearchPool's task/fence helper group retains resources
                // and prevents another prepared instance until every accepted helper body has actually exited.
                for (java.util.concurrent.Future<?> future : inFlight) if (!future.isDone()) future.cancel(true);
            }
        }
    }
    private void replayStatsR31(long t0) {
        genStats.put("replayMs", (System.nanoTime() - t0) / 1_000_000L);
        List<Long> sorted; synchronized (candidateReplayMs) { sorted = new ArrayList<>(candidateReplayMs); }
        java.util.Collections.sort(sorted);
        genStats.put("candidateReplayP95Ms", sorted.isEmpty() ? null : sorted.get(Math.min(sorted.size() - 1, (int) Math.ceil(sorted.size() * 0.95) - 1)));
    }
    static final class ReplayResultR31 {
        final double tau; final ReplayEvaluatorR27.Trace trace; final long millis;
        ReplayResultR31(double tau, ReplayEvaluatorR27.Trace trace, long millis) { this.tau = tau; this.trace = trace; this.millis = millis; }
    }
    private ReplayResultR31 calculateReplayR31(Pending p) {
        return FormulaExecutionR24.evaluate(ctx,p.spec);
    }
    private void applyReplayR31(Pending p, ReplayResultR31 result) {
        p.tau = result.tau; p.trace = result.trace;
        ActionDriftLedgerR24.offer(genStats,ctx,generation,p.spec,p.trace);
        synchronized (candidateReplayMs) { candidateReplayMs.add(result.millis); }
    }
    private void replayOne(Pending p) {
        applyReplayR31(p,evaluations==null?calculateReplayR31(p):evaluations.replay(p.spec,()->calculateReplayR31(p)));
    }
    private static ReplayResultR31 awaitReplayR31(java.util.concurrent.Future<ReplayResultR31> future) {
        for (;;) {
            ExecutionBudgetR26.poll();
            try { return future.get(20, java.util.concurrent.TimeUnit.MILLISECONDS); }
            catch (java.util.concurrent.TimeoutException pending) { /* next iteration polls the parent quantum */ }
            catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                java.util.concurrent.CancellationException cancelled = new java.util.concurrent.CancellationException("R31_REPLAY_INTERRUPTED");
                cancelled.initCause(interrupted); throw cancelled;
            } catch (java.util.concurrent.ExecutionException failed) {
                Throwable cause = failed.getCause();
                if (cause instanceof RuntimeException) throw (RuntimeException) cause;
                if (cause instanceof Error) throw (Error) cause;
                throw new IllegalStateException("R27_REPLAY_TASK", cause);
            }
        }
    }

    void stepHalving() {
        var pairedCohort=DevelopmentPairsR35.open(genStats,ctx,generation,creation,pending);
        List<SuccessiveHalvingR27.Candidate> cands = new ArrayList<>();
        Map<String, Pending> byHash = new HashMap<>(); retiredReleasedBytesR31 = 0; retiredReleasedR31 = 0; researchPairedGainR31 = 0;
        // Validate all measured lanes before any sink callback or change
        // to a pending reason. One corrupt later lane aborts the whole step.
        Map<Pending,String> screened=new java.util.IdentityHashMap<>(4);
        for(Pending p:pending)if("BORN".equals(p.state)&&PathStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,PathStudyR24.inspect(genStats,p,ctx,generation,sourceCommit));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&ResponseStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,ResponseStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&ArrivalStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,ArrivalStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&EpisodeStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,EpisodeStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&ConfidenceRepairR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,ConfidenceRepairR24.inspect(genStats,p,ctx,generation,creation));
        }
        Map<String,PolicySpecR27> surfaceParents=null;
        for(Pending p:pending)if("BORN".equals(p.state)&&RemapStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,RemapStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation,sourceCommit));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&CircuitStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,CircuitStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation,sourceCommit));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&LagStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,LagStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation,sourceCommit));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&MatrixStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,MatrixStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation,sourceCommit));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&TripleStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,TripleStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation,sourceCommit));
        }
        for(Pending p:pending)if("BORN".equals(p.state)){
            if(OrderStudyR24.tracks(p.spec)){
                CooperativeContinuationR26.poll();
                screened.put(p,OrderStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation,sourceCommit));
            }else if(RankTransportR24.present(p.spec.ast)){
                throw new IllegalStateException("UNKNOWN_ORDER_SOURCE");
            }
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&FlowStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,FlowStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&!OrderStudyR24.tracks(p.spec)&&!FlowStudyR24.tracks(p.spec)
                &&(FlowPolicyR24.present(p.spec.ast)||!SurfaceStudyR24.tracks(p.spec)&&RankSurfaceR24.present(p.spec.ast)
                    ||!RemapStudyR24.tracks(p.spec)&&MotionWordR24.present(p.spec.ast)
                    ||!LagStudyR24.tracks(p.spec)&&LagWordR24.present(p.spec.ast)
                    ||!MatrixStudyR24.tracks(p.spec)&&MatrixProgramR24.present(p.spec.ast)
                    ||!TripleStudyR24.tracks(p.spec)&&TripleRuleR24.present(p.spec.ast)
                    ||!CircuitStudyR24.tracks(p.spec)&&RelationCircuitR24.present(p.spec.ast))){
            if(surfaceParents==null){
                surfaceParents=new HashMap<>();
                for(Member m:population)surfaceParents.put(m.hash(),m.spec);
                for(var m:archive.members())surfaceParents.putIfAbsent(m.policyHash(),m);
            }
            if(!FlowStudyR24.inherited(p.spec,surfaceParents))throw new IllegalStateException("UNKNOWN_FLOW_OPERAND");
            if(!RemapStudyR24.tracks(p.spec)&&!RemapStudyR24.inherited(p.spec,surfaceParents))
                throw new IllegalStateException("UNKNOWN_REMAP_OPERAND");
            if(!CircuitStudyR24.tracks(p.spec)&&!CircuitStudyR24.inherited(p.spec,surfaceParents))
                throw new IllegalStateException("UNKNOWN_CIRCUIT_OPERAND");
            if(!LagStudyR24.tracks(p.spec)&&!LagStudyR24.inherited(p.spec,surfaceParents))
                throw new IllegalStateException("UNKNOWN_LAG_OPERAND");
            if(!MatrixStudyR24.tracks(p.spec)&&!MatrixStudyR24.inherited(p.spec,surfaceParents))
                throw new IllegalStateException("UNKNOWN_MATRIX_OPERAND");
            if(!TripleStudyR24.tracks(p.spec)&&!TripleStudyR24.inherited(p.spec,surfaceParents))
                throw new IllegalStateException("UNKNOWN_TRIPLE_OPERAND");
            if(!SurfaceStudyR24.tracks(p.spec)&&!SurfaceStudyR24.inherited(p.spec,surfaceParents))
                throw new IllegalStateException("UNKNOWN_RANK_OPERAND");
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&SurfaceStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,SurfaceStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&ActionStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,ActionStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&RuleStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,RuleStudyR24.inspect(genStats,p,ctx,generation,creation));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&TrajectoryStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,TrajectoryStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&BondStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,BondStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&BoundaryStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,BoundaryStudyR24.inspect(genStats,p,ctx,generation,gateMaxDepth,creation));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&SwitchStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,SwitchStudyR24.inspect(genStats,population,p,ctx,generation,gateMaxDepth,creation));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&JointStudyR24.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,JointStudyR24.inspect(genStats,pending,p,ctx,generation,gateMaxDepth,creation));
        }
        for (Pending p:pending) if ("BORN".equals(p.state)&&induction.tracks(p.spec)){
            CooperativeContinuationR26.poll();
            screened.put(p,induction.inspectSelection(ctx,p));
        }
        for(Pending p:pending)if("BORN".equals(p.state)&&p.spec!=null&&p.spec.meta!=null
                &&ResidualGrowthR24.OP.equals(p.spec.meta.operator)){
            CooperativeContinuationR26.poll();
            screened.put(p,ResidualFeedbackR24.inspect(genStats,pending,p,ctx,generation,gateMaxDepth,creation));
        }
        for (Pending p : pending) if (p.state.equals("BORN")) {
            CooperativeContinuationR26.poll();
            String retirement=screened.get(p);
            if(retirement!=null){
                p.reason=retirement;
                sink.policy(p.spec,"RETIRED",p.reason,generation,ctx.data.datasetHash);
                Member transientMember=new Member();transientMember.spec=p.spec;
                p.trace=null;releaseRetiredR31(transientMember);
                continue;
            }
            if (p.trace == null) { if (Double.isNaN(p.tau)) p.tau = ctx.temperature(p.spec); p.trace = ctx.selectTrace(p.spec, p.tau); }
            cands.add(new SuccessiveHalvingR27.Candidate(p.spec, p.trace, p.tau)); byHash.put(p.spec.policyHash(), p);
        }
        SuccessiveHalvingR27.Result r = SuccessiveHalvingR27.run(cands, ctx.split,ctx.data);
        CouplingGrowthR24.selected(genStats,pending,r);
        BoardProcessNoteR24.record(genStats,generation,ctx.data.datasetHash,r);
        Map<String, Integer> famSurv = new HashMap<>();
        for (SuccessiveHalvingR27.Candidate c : r.retired) {
            CooperativeContinuationR26.poll();
            sink.policy(c.spec, "RETIRED", c.retiredRound + ":" + c.retiredReason, generation, ctx.data.datasetHash);
            if (c.select != null) sink.score(c.spec.policyHash(), ctx.data.datasetHash, c.select);
            Pending retired = byHash.get(c.spec.policyHash());
            if (retired != null) {
                retired.trace = null;
                if (ResidualGrowthR24.OP.equals(c.spec.meta.operator) || induction.tracks(c.spec) || permutation.tracks(c.spec) || (onlineBranch != null && onlineBranch.matches(c.spec)) ||
                        (staticBranch != null && staticBranch.matches(c.spec)))
                    retired.reason = c.retiredRound + ":" + c.retiredReason;
            }
        }
        for (SuccessiveHalvingR27.Candidate c : r.survivors) {
            CooperativeContinuationR26.poll();
            Pending p = byHash.get(c.spec.policyHash());
            // Only a survivor consumes a transient duplicate signature. Use the
            // original training probe, never the later selection or holdout trace.
            if(p.boundProbe==null||!p.boundProbe.configuration.equals(gate.probeConfigurationR24())){
                BirthGateR27.Verdict checked=gate.check(p.spec);
                if(!checked.ok||checked.signature==null)
                    throw new IllegalStateException("R24_RESTORED_BIRTH_PROBE:"+checked.reason+":"+checked.detail);
                p.boundProbe=new TrainingProbeR35(gate,p.spec,checked);
                p.sig=p.boundProbe.copy();
            }
            Member m = new Member(); m.spec = c.spec; m.tau = c.temperature; m.trace = c.trace; m.boundProbe=p.boundProbe;m.sig=m.boundProbe.copy(); m.island = island(c.spec);
            refreshKept(m);
            creation.record(familyR31(c.spec), "devSurvivor", 1);
            population.add(m); m.boundProbe.register(gate,m.spec);
            sink.policy(c.spec, "ACTIVE", "SURVIVED_R0_R1_R2", generation, ctx.data.datasetHash); sink.score(m.hash(), ctx.data.datasetHash, c.select);
            famSurv.merge(m.island, 1, Integer::sum);
        }
        researchPairedGainR31=DevelopmentPairsR35.book(genStats,generation,creation,pending,pairedCohort,r);
        count("researchAccepted", r.survivors.size());
        genStats.put("researchPairedGainSurvivors", (long) researchPairedGainR31);
        familySurvivors.clear(); familySurvivors.putAll(famSurv);
        // Archive offers and population cap (worst non-elite members leave, archived as RETIRED).
        // Cells are taken against the current champion at offer time so a resumed loop files elites identically (H12).
        BehaviorSignatureR30.Probes probes = BehaviorSignatureR30.probes(ctx.data, ctx.split);
        Map<String,String> fingerprints = behaviorFingerprints(probes, true);
        archive.bindBehavior(fingerprints);
        genStats.put("behaviorProbeSetHash", probes.hash); genStats.put("behaviorProbeCount", (long)probes.rows.length);
        genStats.put("behaviorProbeStatus", probes.ready() ? "READY" : "INSUFFICIENT");
        for (Member m : population) {
            CooperativeContinuationR26.poll();
            m.cell = cellOf(m);
            if (probes.ready()) archive.offer(m.cell, m.spec, m.u, m.tau, fingerprints.get(m.hash()),
                    (signature, kept, dropped) -> sink.behaviorDuplicate(new BehaviorSignatureR30.Duplicate(probes, signature, kept, dropped, "ARCHIVE")));
        }
        population.sort(StableSelectionR24::order);
        int removed = 0;
        for (int pass = 0; pass < 2 && population.size() > cfg.populationCap; pass++)
            for (int i = population.size() - 1; i >= 0 && population.size() > cfg.populationCap; i--) {
                Member m = population.get(i);
                if (pass == 0 && archive.occupies(m.hash())) continue; // elites leave only if nothing else can
                population.remove(i); gate.unregister(m.hash()); removed++; sink.policy(m.spec, "RETIRED", "R3:POPULATION_CAP_STABLE_SELECT", generation, ctx.data.datasetHash);
                releaseRetiredR31(m);
            }
        for (SuccessiveHalvingR27.Candidate c : r.retired) { CooperativeContinuationR26.poll(); Member transientMember = new Member(); transientMember.spec = c.spec; releaseRetiredR31(transientMember); }
        // Released bytes depend on cache warmth (differs after a restore), so they are diagnostics, not generation stats.
        staticBranch = resultR24(staticBranch,true);
        onlineBranch = resultR24(onlineBranch,true);
        induction.finish(pending,population,genStats);
        ResidualFeedbackR24.finish(genStats,population,ctx,generation);
        JointStudyR24.finish(genStats,population,ctx,generation);
        SwitchStudyR24.finish(genStats,population,ctx,generation);
        BoundaryStudyR24.finish(genStats,population,ctx,generation);
        BondStudyR24.finish(genStats,population,ctx,generation);
        TrajectoryStudyR24.finish(genStats,population,ctx,generation);
        Map<String,Object> trials = permutation.finish(pending,population);
        if (trials != null) genStats.put(PermutationSearchR24.KEY,trials);
        genStats.put("survivors", (long) r.survivors.size()); genStats.put("retired", (long) (r.retired.size() + removed));
        genStats.put("funnel", Arrays.asList((long) r.roundIn[0], (long) r.roundIn[1], (long) r.roundIn[2], (long) r.survivors.size()));
        Map<String, Object> fs = new LinkedHashMap<>(); for (Map.Entry<String, Integer> e : famSurv.entrySet()) fs.put(e.getKey(), (long) e.getValue());
        genStats.put("familySurvivors", fs);
        BirthCohortR24.record(genStats,sourceCommit,generation,ctx.split.selectTo-ctx.split.selectFrom,pending,r);
        ConfidenceRepairR24.nominate(genStats,r,ctx,generation);
        ActionStudyR24.nominate(genStats,r,ctx,generation,gateMaxDepth,creation);
        SurfaceDesignR24.nominate(genStats,r,ctx,generation,gateMaxDepth,creation);
        OrderDiscoveryR24.nominate(genStats,r,ctx,generation,gateMaxDepth,creation,sourceCommit);
        genStats.put("creationSpentUnits",creation.spentThisGeneration());
        RuleStudyR24.nominate(genStats,r,ctx,generation);
        EpisodeStudyR24.nominate(genStats,r,ctx,generation);
        MotionLineageR24.nominate(genStats,ctx,generation,sourceCommit);
        CircuitLineageR24.nominate(genStats,ctx,generation,sourceCommit);
        LagLineageR24.nominate(genStats,ctx,generation,sourceCommit);
        TripleLineageR24.nominate(genStats,ctx,generation,sourceCommit);
        MatrixLineageR24.nominate(genStats,ctx,generation,sourceCommit);
        StableSelectionR24.record(genStats,population,r,generation,ctx.data.datasetHash);
        // Retain the complete stability table (including scalar controls)
        // for research. Only a whole-board program may start a new challenge.
        Member best=new BoardNominationR24.Decision(this).record(genStats);
        CoverageStudyR35.record(genStats,pairedCohort,r,ctx,generation);
        if(best!=null&&(champion==null||!best.hash().equals(champion.policyHash()))){
            previousChampion=champion;previousTau=championTau;
            champion=best.spec;championTau=best.tau;
        }
        // The exploration restart counter still measures the original
        // utility objective, independent of which formula led on stability.
        double bestUtility=Double.NEGATIVE_INFINITY;
        for(Member m:population)bestUtility=Math.max(bestUtility,m.u);
        if (!population.isEmpty() && bestUtility > bestSelectSeen + 1e-12) { bestSelectSeen = bestUtility; generationsWithoutSelectImprovement = 0; }
        else generationsWithoutSelectImprovement++;
        scheduleControlsR24();
    }

    // One draw from the main generator names the shuffled sequence. Reserve
    // it before I00 as before. The independent nine-step run cannot influence
    // SELECT. Save SELECT and its ticket together, then execute the whole
    // control before freezing ANY confirmation. Legacy step-six snapshots
    // already contain their completed pipeline and need no ticket.
    static final String CONTROL_R24="reservedSequenceR24";
    private String reservedSequenceR24,admittedControlR24;
    boolean controlDueR24(){return reservedSequenceR24!=null;}
    private int controlsR24(){return Math.max(4,(int)Math.round(cfg.births*cfg.nullShare));}
    private String controlSealR24(String state){
        return StatsR27.sha256(JsonR27.write(Arrays.asList("R24_CONTROL_TICKET_1",generation,
                ctx.data.datasetHash,ctx.data.provenanceHashR31,ctx.split.trainFrom,ctx.split.selectTo,
                cfg.births,Double.toHexString(cfg.nullShare),cfg.i00PerGeneration,controlsR24(),state,
                StatsR27.sha256(admittedControlR24),
                Long.toString(rng.state),champion==null?"":champion.policyHash(),
                i00Champion==null?"":i00Champion.policyHash(),Long.toString(nullEvolution.lastSeed))));
    }
    private void verifyControlR24(){
        if(!controlDueR24()){
            if(admittedControlR24!=null||genStats.containsKey(CONTROL_R24))throw new IllegalStateException("R24_MISSING_CONTROL_TICKET");
            return;
        }
        if(step!=6||admittedControlR24==null||!cfg.nullControl||pendingConfirmation!=null||confirmationDispatched
                ||genStats.containsKey("nullPipelineR30")
                ||!controlSealR24(reservedSequenceR24).equals(genStats.get(CONTROL_R24))
                ||!Long.toString(Long.parseLong(reservedSequenceR24)).equals(reservedSequenceR24))
            throw new IllegalStateException("R24_CONTROL_TICKET_MISMATCH");
    }
    private void scheduleControlsR24(){
        if(controlDueR24()||genStats.containsKey(CONTROL_R24))throw new IllegalStateException("R24_DUPLICATE_CONTROL");
        if(!cfg.nullControl){i00Generation();return;}
        long start=rng.state;
        long seed=rng.nextLong();
        String admission=nullEvolution.prepareR24(ctx.cache,ctx.split,controlsR24(),seed,26);
        i00Generation();
        admittedControlR24=admission;
        reservedSequenceR24=Long.toString(start);
        genStats.put(CONTROL_R24,controlSealR24(reservedSequenceR24));
    }
    private void completeControlsR24(){
        verifyControlR24();
        if(!controlDueR24())return;
        long start=Long.parseLong(reservedSequenceR24);
        long seed=new StatsR27.SplitMix(start).nextLong();
        nullEvolution.resumeR24(ctx.cache,ctx.split,controlsR24(),seed,26,admittedControlR24);
        if(nullEvolution.lastSeed!=seed)throw new IllegalStateException("R24_CONTROL_RANDOM_STREAM_CHANGED");
        Map<String,Object> report=nullEvolution.json();
        genStats.remove(CONTROL_R24);
        genStats.put("nullPipelineR30",report);
        reservedSequenceR24=admittedControlR24=null;
    }

    public long retiredReleasedBytesR31; public int retiredReleasedR31;
    /** R31-B08-C02: births influenced by research, and survivors whose same-window paired SELECT gain over the parent is positive. */
    int researchInfluencedR31, researchPairedGainR31;
    /** R31-B07-C03#A4: a retired non-champion without an archive cell or a sibling sharing its score backing
     * releases its memoized scores, failure profile and trace (real memory, not only a state label). */
    void releaseRetiredR31(Member m) {
        if (champion != null && champion.policyHash().equals(m.hash())) return;
        if (archive.occupies(m.hash())) return;
        String key = m.spec.ast.toString();
        for (Member other : population) if (other.spec.position == m.spec.position && other.spec.ast.toString().equals(key)) return;
        if (champion != null && champion.position == m.spec.position && champion.ast.toString().equals(key)) return;
        long bytes = ctx.releaseRetiredR31(m.spec); m.trace = null; m.kept = null; m.readoutR35=null;
        if (bytes > 0) { retiredReleasedBytesR31 += bytes; retiredReleasedR31++; }
    }

    void i00Generation() {
        IdeaFamilyR27.Context ic = ideaContext(); double best = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < cfg.i00PerGeneration; i++) {
            PolicySpecR27 s = FAMILIES[0].generate(rng, ic); double tau = ctx.temperature(s);
            ReplayScoreR27 sc = ReplayScoreR27.of(SplitR27.SELECT, ctx.selectTrace(s, tau), ctx.split.selectFrom, ctx.split.selectTo);
            if (sc.pairedUMean > best) { best = sc.pairedUMean; i00Champion = s; i00Tau = tau; }
        }
    }

    /** Freeze comparison inputs only. Runtime executes confirmation between calls to step(), outside evolution. */
    void stepHoldout() {
        // A separate, already-owned comparison can still be replayed with
        // its original scalar contract. Every running generation reaches
        // this point at step six with a closed selection and a nomination.
        boolean cohort=step==6||genStats.containsKey(StableSelectionR24.KEY)||genStats.containsKey(BoardNominationR24.KEY);
        boolean offered=!cohort||BoardNominationR24.ready(this,genStats);
        completeControlsR24();
        // A task key is immutable across generations. Freezing a partial
        // packet consumes its only independent block without a valid
        // comparison. Wait without reading the labels or revising an
        // earlier task. The next generation must earn its own nomination.
        String waiting=cfg.nullControl&&nullEvolution.champion==null?"WAIT_SHUFFLED_CONTROL":
                cfg.nullControl&&i00Champion==null?"WAIT_I00_CONTROL":null;
        pendingConfirmation=offered&&waiting==null?FrozenConfirmationR30.freeze(this,clock.now()):null;
        if (pendingConfirmation != null) creation.record(familyR31(champion), "confirmQueued", 1);
        Map<String,Object> h = new LinkedHashMap<>();
        h.put("verified",false); h.put("holdoutBlock",ctx.split.holdoutBlock);
        h.put("status",pendingConfirmation == null ? "INSUFFICIENT" : "FREEZE_REQUESTED");
        h.put("reason",champion == null ? "NO_CHAMPION" : !offered ? "NO_ALL_POSITION_NOMINATION" :
                !ctx.split.holdoutAvailable?"HOLDOUT_UNAVAILABLE":waiting!=null?waiting:
                pendingConfirmation == null ? "HOLDOUT_UNAVAILABLE" : "AWAITING_PACKET_COMMIT");
        if (pendingConfirmation != null) h.put("taskKey",pendingConfirmation.key);
        genStats.put("holdout",h);
    }

    void stepRecord() {
        Map<String, Object> improvement = null;
        // previousChampion remains a control across generations. A change
        // is only observable when this generation opened on that policy.
        boolean changed=champion!=null&&previousChampion!=null
                &&previousChampion.policyHash().equals(genStats.get("leaderAtOpenR35"))
                &&!champion.policyHash().equals(previousChampion.policyHash());
        if (changed) {
            // R31-B07-C04: paired same-opportunity receipt; development evidence never replaces a champion by itself.
            improvement = VerifiedImprovementR31.developmentReceipt(previousChampion.policyHash(), champion.policyHash(), ctx.selectTrace(previousChampion, previousTau), ctx.selectTrace(champion, championTau), ctx.split.selectFrom, ctx.split.selectTo);
        }
        Map<String, Object> rec = new LinkedHashMap<>(genStats);
        // Keep the full private cursor once per checkpoint. Each generation
        // already retains its own compared blocks, issue range and verdict.
        rec.remove(BoardTrialHistoryR35.KEY);
        if (improvement != null) rec.put("pairedImprovementReceiptR31", improvement);
        rec.put("generation", (long) generation); rec.put("startedAt", startedAt); rec.put("finishedAt", clock.now());
        Member ch = find(champion);
        rec.put("championHash", champion == null ? null : champion.policyHash()); rec.put("championSelectU", ch == null ? null : ch.u);
        rec.put("championSelectHr", ch == null ? null : fin(ch.hr)); rec.put("championIdea", champion == null || champion.meta == null ? null : champion.meta.idea);
        rec.put("nullChampionHash", nullEvolution.champion == null ? null : nullEvolution.champion.policyHash());
        rec.put("i00ChampionHash", i00Champion == null ? null : i00Champion.policyHash());
        Map<String, Object> cs = new LinkedHashMap<>(); for (String k : COUNTERS) cs.put(k, counters.get(k)[0]); rec.put("counters", cs);
        rec.put("population", (long) population.size()); rec.put("archiveCells", (long) archive.filled()); rec.put("live", (long) live.size());
        rec.put("diagnosis", diagnose(rec));
        rec.put("leaderChangedR35",changed);
        rec.put("closureR35","PENDING_STEP_9");
        rec.put("observerPopulationR24",ObserverTrajectoryR24.census(population));
        if(operatorRequestR24!=null)rec.put("nextMutationRequestR24",operatorRequestR24);
        ResearchSheetR24.seal(rec);
        lastRecord = rec;
        sink.generation(rec);
    }

    /** Runtime persists this dispatch and its immutable packet atomically with the step cursor. Only the external
     * confirmation stage may register it for FUTURE observation; no verdict feeds back into this loop. */
    void stepPromote() {
        confirmationDispatched = pendingConfirmation != null;
    }

    void stageEventsR35(ResearchWriteQueueR27.Batch b,android.database.sqlite.SQLiteDatabase ro,int gen,int phase,
                        FrozenConfirmationR30.Task original,FrozenConfirmationR30.Result result){
        GenerationEventsR35.stage(b,ro,this,genStats,gen,phase,original,result);
    }

    void stepMigrateAblate() {
        boolean migrate=generation>0&&generation%cfg.migrateEvery==0;
        boolean ablate=champion!=null&&generation>0&&generation%cfg.ablateEvery==0;
        List<Object> moves=new ArrayList<>(),trials=new ArrayList<>();
        Map<Member,String> destinations=new LinkedHashMap<>();
        if (migrate) {
            BehaviorSignatureR30.Probes probes = BehaviorSignatureR30.probes(ctx.data, ctx.split);
            Map<String,String> fingerprints = behaviorFingerprints(probes, false);
            for (String[] mv : IslandModelR27.migrations(population, fingerprints,
                    (signature, kept, dropped) -> sink.behaviorDuplicate(new BehaviorSignatureR30.Duplicate(probes, signature, kept, dropped, "MIGRATION"))))
                for(Member m:population)if(m.hash().equals(mv[0])&&!m.island.equals(mv[1])){
                    if(destinations.put(m,mv[1])!=null)throw new IllegalStateException("R35_MIGRATION_DUPLICATE");
                    moves.add(Arrays.asList(m.hash(),m.island,mv[1]));
                }
        }
        if (ablate) {
            List<Object[]> rows = new ArrayList<>(); List<PolicyAstR27.Node> nodes = PolicyAstR27.nodes(champion.ast);
            ReplayScoreR27 base = ReplayScoreR27.of(SplitR27.SELECT, ctx.selectTrace(champion, championTau), ctx.split.selectFrom, ctx.split.selectTo);
            for (int i = 0; i < nodes.size(); i++) {
                PolicyAstR27.Node n = nodes.get(i);
                if (n.kids.length < 2) continue;
                for (int k = 0; k < 2; k++) {
                    PolicySpecR27 ab = champion.withAst(PolicyAstR27.replace(champion.ast, i, n.kids[1 - k]), null);
                    try {
                        ReplayScoreR27 s = ReplayScoreR27.of(SplitR27.SELECT, ctx.selectTrace(ab, championTau), ctx.split.selectFrom, ctx.split.selectTo);
                        rows.add(new Object[] {(long) i, (long) k, PolicyAstR27.describe(n.kids[k]), s.pairedUMean - base.pairedUMean, s.logloss - base.logloss});
                        double u=s.pairedUMean-base.pairedUMean,l=s.logloss-base.logloss;
                        trials.add(Arrays.asList(i,k,ab.policyHash(),fin(u),fin(l),
                                Double.isFinite(u)&&Double.isFinite(l)?"MEASURED":"NON_FINITE"));
                    } catch (java.util.concurrent.CancellationException|BudgetTokenSU1.Yield|MemoryBudgetR31.CapacityWait
                            |CooperativeContinuationR26.CapacityUnavailable|EvolutionEvaluationR24.Pause interrupted) {
                        throw interrupted;
                    } catch (RuntimeException e) {
                        CooperativeContinuationR26.poll();
                        rows.add(new Object[] {(long) i, (long) k, PolicyAstR27.describe(n.kids[k]), null, null});
                        trials.add(Arrays.asList(i,k,null,null,null,e.getClass().getName()));
                    }
                }
            }
            sink.ablation(generation, champion.policyHash(), rows);
        }
        CooperativeContinuationR26.poll();
        Map<String,Object> close=new LinkedHashMap<>();
        close.put("migrationDue",migrate);close.put("migrated",moves.size());close.put("moves",moves);
        close.put("ablationDue",ablate);close.put("ablations",trials);
        for(var move:destinations.entrySet())move.getKey().island=move.getValue();
        genStats.put("closureR35",close);
        // Stagnation responses (docs/05 5.8): temporary depth cap and operator re-weighting.
        if (depthCooldown > 0 && --depthCooldown == 0) { gateMaxDepth = BirthGateR27.MAX_DEPTH; gate.setMaxDepth(gateMaxDepth); }
    }

    // ------------------------------------------------------------------ helpers
    private Map<String,String> behaviorFingerprints(BehaviorSignatureR30.Probes probes, boolean includeArchive) {
        Map<String,String> out = new HashMap<>();
        if (!probes.ready()) return out;
        for (Member member : population) {
            if(member.kept==null&&member.trace==null)refreshKept(member);
            if(member.kept!=null)member.kept.verify(member,ctx);
            out.put(member.hash(),member.kept==null?BehaviorSignatureR30.fromTrace(probes,member.trace):
                    member.kept.behavior(probes));
        }
        if (includeArchive) for (EliteArchiveR27.Elite elite : archive.snapshot().values()) {
            String hash = elite.spec.policyHash();
            if (!out.containsKey(hash)) out.put(hash, BehaviorSignatureR30.fromTrace(probes, ctx.selectTrace(elite.spec, ctx.temperature(elite.spec))));
        }
        return out;
    }

    // Only materialized main-population members can release probabilities.
    // The negative-control sink still consumes full score outputs when it
    // closes a generation. The independently owned pending traces are
    // retained throughout admission, paired studies and receipt publication.
    void refreshKept(Member m){refreshR35(m,ctx,gate,true);}
    void refresh(Member m){refreshR35(m,ctx,gate,false);}
    private void refreshR35(Member m,EvalContextR27 active,BirthGateR27 index,boolean compact){
        m.kept=null;
        if(m.trace==null)m.trace=active.selectTrace(m.spec,m.tau);
        m.readoutR35=DevelopmentPairsR35.capture(m,active);
        m.selectActionsR24=ObserverTrajectoryR24.signature(m,active);
        var split=active.split;
        ReplayScoreR27 s=ReplayScoreR27.of(SplitR27.SELECT,m.trace,split.selectFrom,split.selectTo);
        m.stabilityR24=StableSelectionR24.assess(m.spec,m.trace,split.selectFrom,split.selectTo,s,
                ReplayScoreR27.constantBrier(m.trace,split.selectFrom,split.selectTo),active.data);
        m.u=s.pairedUMean;m.lcb=s.pairedULcb;m.hr=s.hitRate();m.actRate=s.actRate();m.brier=s.brier;
        m.cell=cellOf(m,index);
        if(compact&&cfg.nullControl&&active.labels==active.data.draws){
            m.kept=new MemberChoicesR24(m,active);m.trace=null;
        }
    }
    int cellOf(Member m){return cellOf(m,gate);}
    private int cellOf(Member m,BirthGateR27 index) {
        int[] champSig=champion==null?null:index.signatureOf(champion.policyHash());
        return EliteArchiveR27.cell(m.actRate,PolicyAstR27.sourceClass(m.spec.ast),
                champSig==null||m.sig==null?0:BirthGateR27.jaccard(m.sig,champSig));
    }
    Member find(PolicySpecR27 s) { if (s == null) return null; for (Member m : population) if (m.hash().equals(s.policyHash())) return m; return null; }
    static String island(PolicySpecR27 s) {
        String idea = s.meta == null ? "I09" : s.meta.idea;
        if (idea.startsWith("EXPERT")) return "I10";
        return IslandModelR27.index(idea) == 8 && !idea.equals("I09") ? "I09" : idea;
    }
    static String familyR31(PolicySpecR27 s) { return s == null || s.meta == null || s.meta.idea == null ? "UNKNOWN" : s.meta.idea; }
    static IdeaFamilyR27 family(String id) { for (IdeaFamilyR27 f : FAMILIES) if (f.id().equals(id)) return f; return null; }
    static Object fin(double d) { return Double.isFinite(d) ? (Object) d : null; }

    /** Explicitly anchored even when there is no current champion. */
    double pruneContribution(PolicySpecR27 parent, PolicySpecR27 pruned, int node) {
        return new PruneStudyR24(parent,ctx).lossIncreaseWithout(pruned,node);
    }

    double pruneContribution(PolicySpecR27 pruned, int node) {
        if (pruned == null || pruned.meta == null || pruned.meta.parents.size() != 1)
            return Double.POSITIVE_INFINITY;
        String source = pruned.meta.parents.get(0);
        for (Member m : population) if (m.hash().equals(source)) return pruneContribution(m.spec,pruned,node);
        return Double.POSITIVE_INFINITY;
    }

    /** I10 failure cluster: the regime half where the champion's H_SELECT hit rate is lowest. */
    String failureCluster() {
        Member ch = find(champion);
        if(ch==null||ch.trace==null&&ch.kept==null)return "";
        if(ch.kept!=null)ch.kept.verify(ch,ctx);
        try(SharedFeatureStoreR31.Reader reader=ctx.cache.acquireLeafR31("regime",0,0,128)){
        double[] reg = reader==null?ctx.cache.leaf("regime", 0, 0, 128):null; int[] acts = new int[2], hits = new int[2];
        for (int t = ctx.split.selectFrom; t < ctx.split.selectTo; t++) {
            if(ch.kept==null?(ch.trace.skipped[t]||!ch.trace.act[t]):ch.kept.decision(t)<=0)continue;
            double regime=reader==null?reg[t*10]:reader.doubleAt(t*10);
            if(Double.isNaN(regime))continue;
            int b = regime > 0.1 ? 1 : 0; acts[b]++; hits[b] += ch.kept==null?ch.trace.hit[t]:ch.kept.result(t);
        }
        if (acts[0] < 10 || acts[1] < 10) return "";
        return hits[0] / (double) acts[0] <= hits[1] / (double) acts[1] ? "REGIME_LOW" : "REGIME_HIGH";
        }
    }

    /** docs/05 5.8 automatic stagnation diagnosis; applies the listed automatic responses. */
    List<Object> diagnose() { return diagnose(genStats); }
    private List<Object> diagnose(Map<String,Object> record) {
        List<Object> out = new ArrayList<>();
        long births = num(genStats.get("births")), rej = num(genStats.get("rejected")), noop = num(genStats.get("noOp"));
        if (births > 0 && rej * 2 > births) out.add("出生拒绝率>50%：按拒绝原因告警 " + genStats.get("rejectReasons"));
        operatorRequestR24=OperatorBudgetR24.request(generation,ctx.data.datasetHash,ctx.split.describe(),births,noop);
        if(operatorRequestR24!=null)out.add("NO_OP比例>30%，下一代申请下调改常数和改窗口的可分配份额");
        if (generationsWithoutSelectImprovement >= 20) {
            out.add("选择段停滞：最近" + generationsWithoutSelectImprovement + "代H_SELECT收益未提高");
            Member ch = find(champion);
            @SuppressWarnings("unchecked") Map<String, Object> h = (Map<String, Object>) genStats.get("holdout");
            if (ch != null && h != null) out.add("选择段无改进：按已有复杂度冷却规则降至4做对照；独立确认结果不参与选参");
            if (depthCooldown == 0) { gateMaxDepth = 4; gate.setMaxDepth(4); depthCooldown = 10; }
        }
        List<int[]> champs = new ArrayList<>();
        for (String isl : IslandModelR27.ISLANDS) { Member best = null; for (Member m : population) if (m.island.equals(isl) && (best == null || m.u > best.u)) best = m; if (best != null && best.sig != null) champs.add(best.sig); }
        double sim = IslandModelR27.championSimilarity(champs);
        if (Double.isFinite(sim) && sim > 0.9) out.add("多样性坍缩：岛冠军行为相似度" + sim + ">0.9");
        long replayMs = num(genStats.get("replayMs")), wall = clock.now() - startedAt;
        if (wall > 30 * 60_000L && replayMs * 5 > wall * 4) out.add("算力不足：回放耗时占比>80%且每代>30分钟；建议减少每代出生数");
        record.put("islandChampionSimilarity", fin(sim));
        return out;
    }
    static long num(Object o) { return o instanceof Number ? ((Number) o).longValue() : 0; }

    // ------------------------------------------------------------------ persistence of the loop itself (r27_evolution_cursor)
    public String snapshot() { return snapshotR24(true); }

    // The wire format always includes the full pending list. Only a fork of
    // the current in-memory owner can copy it outside the nested JSON envelope.
    private String snapshotR24(boolean persistPending) {
        Map<String, Object> s = new LinkedHashMap<>();
        if(proposalGrantR24!=null)s.put("proposalGrantR24",proposalGrantR24);
        s.put("generation", (long) generation); s.put("step", (long) step); s.put("rng", rng.state); s.put("datasetHash", ctx.data.datasetHash);
        s.put("champion", champion == null ? null : champion.fullJson()); s.put("championTau", championTau);
        s.put("previous", previousChampion == null ? null : previousChampion.fullJson()); s.put("previousTau", previousTau);
        s.put("i00", i00Champion == null ? null : i00Champion.fullJson()); s.put("i00Tau", i00Tau);
        s.put("nullChampion", nullEvolution.champion == null ? null : nullEvolution.champion.fullJson()); s.put("nullTau", nullEvolution.championTau); s.put("nullSeed", nullEvolution.lastSeed);
        List<Object> nullPop = new ArrayList<>(); for (SuccessiveHalvingR27.Candidate c : nullEvolution.population) { Map<String, Object> m = new LinkedHashMap<>(); m.put("spec", c.spec.fullJson()); m.put("tau", c.temperature); nullPop.add(m); }
        s.put("nullPopulation", nullPop);
        s.putAll(induction.snapshot());
        s.put(PermutationSearchR24.KEY,permutation.snapshot());
        s.put("nullFullPipeline",nullEvolution.snapshot());
        List<Object> pop = new ArrayList<>();
        for (Member m : population) { CooperativeContinuationR26.poll(); Map<String, Object> x = new LinkedHashMap<>(); x.put("spec", m.spec.fullJson()); x.put("tau", m.tau); x.put("island", m.island); pop.add(x); }
        s.put("population", pop);
        if(!heldProbesR35.isEmpty()){
            List<Object> waits=new ArrayList<>();
            for(var h:heldProbesR35)waits.add(h.wire());
            s.put("probeWaitR35",waits);
        }
        List<Object> arc = new ArrayList<>();
        for (Map.Entry<Integer, EliteArchiveR27.Elite> e : archive.snapshot().entrySet()) { Map<String, Object> x = new LinkedHashMap<>(); x.put("cell", (long) e.getKey()); x.put("spec", e.getValue().spec.fullJson()); x.put("u", e.getValue().u); x.put("tau", e.getValue().tau); arc.add(x); }
        s.put("archive", arc);
        List<Object> pend = new ArrayList<>();
        if(persistPending)for (Pending p : pending) { CooperativeContinuationR26.poll(); Map<String, Object> x = new LinkedHashMap<>(); x.put("spec", pendingSpecJson(p)); x.put("state", p.state); x.put("reason", p.reason); x.put("tau", fin(p.tau)); x.put("structural", p.structural);x.put("researchProposal",p.researchProposal);if(p.expertTicketR24!=null)x.put(ExpertTraceR24.FIELD,p.expertTicketR24);if(p.componentPreparationR24!=null)x.put(PruneLinkR24.KEY,p.componentPreparationR24); pend.add(x); }
        s.put("pending", pend);
        List<Object> lv = new ArrayList<>(); for (PolicySpecR27 p : live) { Map<String, Object> x = new LinkedHashMap<>(); x.put("spec", p.fullJson()); x.put("tau", liveTau.get(p.policyHash())); lv.add(x); }
        s.put("live", lv);
        Map<String, Object> cs = new LinkedHashMap<>(); for (String k : COUNTERS) cs.put(k, counters.get(k)[0]); s.put("counters", cs);
        Map<String, Object> fs = new LinkedHashMap<>(); for (Map.Entry<String, Integer> e : familySurvivors.entrySet()) fs.put(e.getKey(), (long) e.getValue()); s.put("familySurvivors", fs);
        if(operatorRequestR24!=null)s.put("nextMutationRequestR24",operatorRequestR24);
        if(operatorScaleR24)s.put("operatorScaleR24",OperatorBudgetR24.VERSION);
        s.put("opWeights", opWeights); s.put("gateMaxDepth", (long) gateMaxDepth); s.put("depthCooldown", (long) depthCooldown); s.put("noVerified", (long) generationsWithoutVerified);
        s.put("noSelectImprovement",(long)generationsWithoutSelectImprovement); s.put("bestSelectSeen",fin(bestSelectSeen));
        s.put("frozenConfirmation",pendingConfirmation == null ? null : pendingConfirmation.json());
        s.put("confirmationDispatched",confirmationDispatched);
        s.put("sourceCommit",sourceCommit);
        if(!detachedPrograms.isEmpty())s.put(LOCAL_PROGRAMS,detachedPrograms);
        if(!detachedActions.isEmpty())s.put(LOCAL_ACTIONS,detachedActions);
        Map<String, Object> lg = new LinkedHashMap<>(); for (Map.Entry<Long, Set<String>> e : ledger.snapshot().entrySet()) lg.put(Long.toString(e.getKey()), new ArrayList<Object>(e.getValue())); s.put("ledger", lg);
        Map<String, Object> cl = new LinkedHashMap<>(); for (Map.Entry<Long, Set<String>> e : ledger.controlSnapshot().entrySet()) cl.put(Long.toString(e.getKey()), new ArrayList<Object>(e.getValue())); s.put("controlLedger", cl);
        if (onlineBranch != null) s.put(BranchScheduleR24.ONLINE, onlineBranch.snapshot());
        if (staticBranch != null) s.put(BranchScheduleR24.STATIC, staticBranch.snapshot());
        if(controlDueR24()){
            s.put(CONTROL_R24,reservedSequenceR24);
            s.put("admittedControlR24",admittedControlR24);
        }
        s.put("genStats", genStats); s.put("startedAt", startedAt);
        s.put("creationBudgetR31", creation.json());
        if(typedRuleScanR17!=null)s.put("typedRuleScanR17",typedRuleScanR17);
        if(!typedTicketR24.isEmpty()){
            s.put("typedTicketR24",typedTicketR24);s.put("typedDraftR24",typedDraftR24);
        }
        return JsonR27.writeCursorR24(s);
    }

    @SuppressWarnings("unchecked")
    public static EvolutionLoopR27 restore(String json, Config cfg, FeatureCacheR27 cache, Sink sink, Clock clock) {
        return restoreInternal(json,cfg,cache,sink,clock,null);
    }
    /** An in-process retry still needs a fresh graph and signature array. The
     * typed AST parser enforces the original import caps. The remainder of a
     * policy consists only of immutable primitive fields, enums and sealed Meta.
     * No hash, admission verdict or authorisation is copied to the new policy.
     * Preserve the old codec and rejection semantics for malformed proposals. */
    static Pending detachedPendingR24(Pending original) {
        Pending p=new Pending();
        PolicySpecR27 source=original.spec;
        if(BirthGateR27.candidateContract(source).ok){
            String graph=source.ast.toString();
            p.spec=source.withAst(PolicyAstR27.parse(graph),source.meta);
            if(!graph.equals(p.spec.ast.toString())
                    ||source.ast.modelPositions!=p.spec.ast.modelPositions)
                throw new IllegalStateException("R30_PRIVATE_FORK_PENDING");
        }else{
            String wire=pendingSpecJson(original);
            p.spec=spec(wire);
            if(!java.util.Objects.equals(wire,pendingSpecJson(p)))
                throw new IllegalStateException("R30_PRIVATE_FORK_PENDING");
        }
        p.state=original.state;
        p.reason=original.reason;
        p.tau=Double.isFinite(original.tau)?original.tau:Double.NaN;
        p.structural=original.structural;
        p.expertTicketR24=original.expertTicketR24;p.researchProposal=original.researchProposal;p.componentPreparationR24=original.componentPreparationR24;
        p.boundProbe=original.boundProbe;
        p.sig=original.sig==null?null:original.sig.clone();
        p.trace=original.trace;
        return p;
    }

    /** Only a validated in-memory instance can enter this path. Public restore retains full birth/replay checks. */
    EvolutionLoopR27 preparedForkR30() {
        EvolutionLoopR27 copy=restoreInternal(snapshotR24(false),cfg,ctx.cache,null,clock,this);
        try {
        copy.legacySeeds=new ArrayList<>(legacySeeds);copy.derivedLeaves=new ArrayList<>(derivedLeaves);copy.leafWeight=new HashMap<>(leafWeight);
        copy.gate.copyValidatedRegistrationsR30(gate);
        copy.lastRecord=new LinkedHashMap<>(lastRecord);return copy;
        }catch(RuntimeException|Error failed){copy.close();throw failed;}
    }
    @SuppressWarnings("unchecked")
    private static EvolutionLoopR27 restoreInternal(String json,Config cfg,FeatureCacheR27 cache,Sink sink,Clock clock,EvolutionLoopR27 validated) {
        Map<String, Object> s = (Map<String, Object>) JsonR27.parseCursorR24(json);
        EvolutionLoopR27 l = new EvolutionLoopR27(cfg, cache, sink, clock);
        boolean restoredR31=false;try {
        l.reopenPrograms(s);
        if (s.get("sourceCommit") instanceof String) l.sourceCommit=(String)s.get("sourceCommit");
        if (s.get("typedRuleScanR17") instanceof String) l.typedRuleScanR17=(String)s.get("typedRuleScanR17");
        if(s.containsKey("typedTicketR24")){
            l.typedTicketR24=ResearchContractR30R1.sha((String)s.get("typedTicketR24"));
            l.typedDraftR24=(String)s.get("typedDraftR24");
            if(l.typedDraftR24==null||l.typedDraftR24.isEmpty())throw new IllegalStateException("R24_TYPED_DRAFT_MISSING");
        }
        l.proposalGrantR24=(String)s.get("proposalGrantR24");
        l.generation = (int) JsonR27.num(s.get("generation")); l.step = (int) JsonR27.num(s.get("step")); l.rng.state = ((Number) s.get("rng")).longValue();
        for (Map.Entry<String, Object> e : ((Map<String, Object>) s.get("ledger")).entrySet()) for (Object h : (List<Object>) e.getValue()) l.ledger.restore(Long.parseLong(e.getKey()), (String) h);
        if (s.get("controlLedger") instanceof Map) for (Map.Entry<String, Object> e : ((Map<String, Object>) s.get("controlLedger")).entrySet()) for (Object h : (List<Object>) e.getValue()) l.ledger.restoreControl(Long.parseLong(e.getKey()), (String) h);
        l.gateMaxDepth=(int)JsonR27.num(s.get("gateMaxDepth"));
        l.bind(cache);
        if (!cache.data.datasetHash.equals(s.get("datasetHash")) && l.step != 1) throw new IllegalStateException("R27_RESTORE_DATASET_MISMATCH_MID_GENERATION");
        l.champion = spec(s.get("champion")); l.championTau = JsonR27.num(s.get("championTau"));
        l.previousChampion = spec(s.get("previous")); l.previousTau = JsonR27.num(s.get("previousTau"));
        l.i00Champion = spec(s.get("i00")); l.i00Tau = JsonR27.num(s.get("i00Tau"));
        l.nullEvolution.champion = spec(s.get("nullChampion")); l.nullEvolution.championTau = JsonR27.num(s.get("nullTau")); l.nullEvolution.lastSeed = ((Number) s.get("nullSeed")).longValue();
        for (Object o : (List<Object>) s.get("nullPopulation")) { Map<String, Object> m = (Map<String, Object>) o; PolicySpecR27 sp = spec(m.get("spec")); l.nullEvolution.population.add(new SuccessiveHalvingR27.Candidate(sp, null, JsonR27.num(m.get("tau")))); }
        if (s.get("nullFullPipeline") instanceof String) l.nullEvolution.restoreFull((String)s.get("nullFullPipeline"));
        boolean changed=!cache.data.datasetHash.equals(s.get("datasetHash"));
        List<Member> observed=new ArrayList<>();
        for(Object o:(List<Object>)s.get("population")){
            Map<?,?> x=(Map<?,?>)o;Member m=new Member();m.spec=spec(x.get("spec"));m.tau=JsonR27.num(x.get("tau"));
            m.island=(String)x.get("island");observed.add(m);
        }
        if(s.get("probeWaitR35") instanceof List)for(Object x:(List<?>)s.get("probeWaitR35")){
            var h=TrainingProbeR35.Held.read((Map<?,?>)x);
            if(changed)observed.add(h.resume());else l.heldProbesR35.add(h);
        }
        for(Member m:observed){
            CooperativeContinuationR26.poll();
            if(validated==null){
                if(!probeR35(m,l.gate,l.heldProbesR35))continue;
                if(changed)m.tau=l.ctx.temperature(m.spec);
                m.boundProbe.register(l.gate,m.spec);
            }else{
                Member original=validated.find(m.spec);
                if(original==null||changed)throw new IllegalStateException("R30_PRIVATE_FORK_IDENTITY");
                transferR35(m,original);
                m.sig=original.sig==null?null:original.sig.clone();
            }
            l.population.add(m);
        }
        if(validated==null)for (Member m : l.population) l.refreshKept(m);
        for (Object o : (List<Object>) s.get("archive")) { Map<String, Object> x = (Map<String, Object>) o; l.archive.put((int) JsonR27.num(x.get("cell")), new EliteArchiveR27.Elite(spec(x.get("spec")), JsonR27.num(x.get("u")), JsonR27.num(x.get("tau")))); }
        if(validated!=null){
            if(!((List<?>)s.get("pending")).isEmpty())throw new IllegalStateException("R30_PRIVATE_FORK_PENDING");
            for(Pending original:validated.pending){
                CooperativeContinuationR26.poll();
                l.pending.add(detachedPendingR24(original));
            }
        }else for (Object o : (List<Object>) s.get("pending")) { CooperativeContinuationR26.poll();
            Map<String, Object> x = (Map<String, Object>) o; Pending p = new Pending(); p.spec = spec(x.get("spec")); p.state = (String) x.get("state"); p.reason = (String) x.get("reason");
            // Pending signatures are transient. A restored pending row is
            // never registered here. Validate executable bounds immediately
            // and reconstruct the original signature at the sole consumer.
            if ("BORN".equals(p.state)&&(l.step==4||l.step==5)) {
                var invalid=l.gate.structuralProblemR24(p.spec);
                if(invalid!=null)throw new IllegalStateException("R24_INVALID_PENDING_PROGRAM:"+invalid.reason);
            }
            p.tau = x.get("tau") == null ? Double.NaN : JsonR27.num(x.get("tau")); p.structural = (Boolean) x.get("structural");p.expertTicketR24=(String)x.get(ExpertTraceR24.FIELD);p.researchProposal=x.get("researchProposal") instanceof String?(String)x.get("researchProposal"):null;p.componentPreparationR24=(String)x.get(PruneLinkR24.KEY); l.pending.add(p);
        }
        for (Object o : (List<Object>) s.get("live")) { Map<String, Object> x = (Map<String, Object>) o; PolicySpecR27 sp = spec(x.get("spec")); l.live.add(sp); l.liveTau.put(sp.policyHash(), JsonR27.num(x.get("tau"))); }
        for (Map.Entry<String, Object> e : ((Map<String, Object>) s.get("counters")).entrySet()) l.counters.get(e.getKey())[0] = ((Number) e.getValue()).longValue();
        for (Map.Entry<String, Object> e : ((Map<String, Object>) s.get("familySurvivors")).entrySet()) l.familySurvivors.put(e.getKey(), (int) JsonR27.num(e.getValue()));
        l.firstAllocationR24=false;
        l.operatorScaleR24=OperatorBudgetR24.VERSION.equals(s.get("operatorScaleR24"));
        if(s.get("nextMutationRequestR24") instanceof Map)
            l.operatorRequestR24=(Map<String,Object>)s.get("nextMutationRequestR24");
        List<Object> w = (List<Object>) s.get("opWeights"); for (int i = 0; i < w.size(); i++) l.opWeights[i] = JsonR27.num(w.get(i));
        l.gateMaxDepth = (int) JsonR27.num(s.get("gateMaxDepth")); l.gate.setMaxDepth(l.gateMaxDepth); l.depthCooldown = (int) JsonR27.num(s.get("depthCooldown")); l.generationsWithoutVerified = (int) JsonR27.num(s.get("noVerified"));
        if (cache.data.datasetHash.equals(s.get("datasetHash"))) {
            l.generationsWithoutSelectImprovement = s.get("noSelectImprovement") == null ? 0 : (int)JsonR27.num(s.get("noSelectImprovement"));
            l.bestSelectSeen = s.get("bestSelectSeen") == null ? Double.NEGATIVE_INFINITY : JsonR27.num(s.get("bestSelectSeen"));
            if (s.get("frozenConfirmation") instanceof String) l.pendingConfirmation = FrozenConfirmationR30.Task.parse((String)s.get("frozenConfirmation"));
            l.confirmationDispatched = Boolean.TRUE.equals(s.get("confirmationDispatched"));
        }
        l.induction = DiscoveryCohortR24.restore(s);
        l.induction.verifyCursor(l.step,l.generation,(String)s.get("datasetHash"),l.pending);
        l.permutation = PermutationSearchR24.restore(s.get(PermutationSearchR24.KEY));
        l.onlineBranch = BranchScheduleR24.restore(s.get(BranchScheduleR24.ONLINE),BranchScheduleR24.ONLINE);
        l.staticBranch = BranchScheduleR24.restore(s.get(BranchScheduleR24.STATIC),BranchScheduleR24.STATIC);
        l.genStats.putAll((Map<String, Object>) s.get("genStats"));
        BoardTrialHistoryR35.carry(l.genStats,l.ctx,l.step==1?l.generation-1:l.generation);
        BoardFeedbackR24.carry(l.genStats);
        l.startedAt = ((Number) s.get("startedAt")).longValue();
        if (s.get("creationBudgetR31") != null) l.creation = CreationBudgetR31.restore(s.get("creationBudgetR31"));
        if(s.containsKey(CONTROL_R24)){
            if(!(s.get(CONTROL_R24) instanceof String))throw new IllegalStateException("R24_INVALID_CONTROL_TICKET");
            l.reservedSequenceR24=(String)s.get(CONTROL_R24);
        }
        if(s.containsKey("admittedControlR24"))l.admittedControlR24=(String)s.get("admittedControlR24");
        l.verifyControlR24();
        l.creation.scopeR35(l.ctx,l.sourceCommit);
        restoredR31=true;return l;
        }finally{if(!restoredR31)l.close();}
    }
    static PolicySpecR27 spec(Object o) { return o == null ? null : PolicySpecR27.parse((String) o); }
    @SuppressWarnings("unchecked") static int[] ints(Object o) { if (o == null) return null; List<Object> l = (List<Object>) o; int[] a = new int[l.size()]; for (int i = 0; i < a.length; i++) a[i] = (int) JsonR27.num(l.get(i)); return a; }
}
