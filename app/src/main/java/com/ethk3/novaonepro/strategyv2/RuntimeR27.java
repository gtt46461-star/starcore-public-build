package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** R27 research runtime: the single owner of the R27 research tasks on ResearchPoolR27 (docs/02 2.4: new system is
 * the Owner; the R26 coordinator keeps the legacy R26 tasks on its own thread). Tasks:
 * r27-replay-dataset, r27-evolution, r27-live, r27-atoms, r27-atomnet, r27-abi, r27-calibration, r27-chart-cache,
 * r27-legacy-export, r27-health. Every slice reports a WaitKindR27 reason through the pool. */
public final class RuntimeR27 implements AutoCloseable {
    public static final int DATASET_ROWS = 5000, REFRESH_NEW_ROWS = 360, LIVE_REBASE_ROWS = 6500;
    public static final String LOOP = "MAIN_REPAIR1"; // MAIN stays readable by the pre-repair APK
    final DbStore store; final ResearchPoolR27 pool;
    private final HealthTask healthTaskR31;
    private final String enclosingSession;
    private final java.util.Set<String> registeredTasksR341 = new java.util.LinkedHashSet<>();
    private final java.util.concurrent.atomic.AtomicBoolean startInitiatedR341 = new java.util.concurrent.atomic.AtomicBoolean();
    private volatile boolean stoppedR341;
    private boolean resourceCachesClosedR31;
    // Evolution dataset snapshot (rebound only between generations).
    volatile ReplayDatasetR27 evoData; volatile FeatureCacheR27 evoCache; volatile ReplayDatasetR27 pendingData; volatile FeatureCacheR27 pendingCache;
    volatile EvolutionLoopR27 evo;
    volatile String recoveredLegacyCursor;
    // Live dataset grows by appending; family streams continue incrementally.
    ReplayDatasetR27 liveData; FeatureCacheR27 liveCache;
    final MatrixWarmR24 warmMatrices=new MatrixWarmR24();
    /** Live positions share one cache tied to the source revision, schema, feature ABI and exact replay bytes. */
    volatile String liveCacheKeyR30 = "";
    // Golden set and operator ABI (semantic ABI).
    volatile ReplayDatasetR27 golden; volatile FeatureCacheR27 goldenCache; volatile Map<String, String> operatorAbi; volatile String operatorAbiHash;
    // Atom replay frame and states.
    volatile AtomReplayR27.Frame frame; volatile String frameDataset = ""; int frameCursor; double[][] frameValues; boolean[][] framePresent; int[] frameHit, framePos, frameActual; String[] frameIssue;
    final Map<Integer, String> atomStates = new HashMap<>();
    volatile AtomNetTrainerR27 atomNet; volatile String atomNetDataset = "";
    FtrlR27 atomFtrl; String atomTrainedThrough = "";

    // Single observatory task; the source page and model study each keep their durable cursor.
    private boolean modelStudyTurn;
    synchronized boolean nextModelStudyTurnR335() { modelStudyTurn=!modelStudyTurn; return modelStudyTurn; }

    int calibrationIndexR30;
    String calibrationStampR24="",calibrationRunStampR24="";
    long calibrationHeadR24=-1,calibrationRunHeadR24=-1,lastCalibrationR24;
    static final class AtomPublicationR30 {final AtomNetSessionR30 state;final ModelSurfaceProviderR30.FrozenModelRef model;AtomPublicationR30(AtomNetSessionR30 state,ModelSurfaceProviderR30.FrozenModelRef model){this.state=state;this.model=model;}}
    volatile AtomPublicationR30 atomPublicationR30;
    void publishAtomStateR30(AtomNetSessionR30 state){ModelSurfaceProviderR30.FrozenModelRef ref=state.ready()?new ModelSurfaceProviderR30.FrozenModelRef(state.trainer.net.encode(),state.trainedThroughOrdinal(),System.currentTimeMillis()):null;atomPublicationR30=new AtomPublicationR30(state,ref);atomSessionR30=state;}
    void publishAtomStateR31(AtomNetSessionR30 state, ModelSurfaceProviderR30.FrozenModelRef persisted) {
        if(state==null)throw new IllegalArgumentException("R31_ATOM_PUBLICATION_STATE_REQUIRED");
        // V2 publishes new inference weights only at complete issue boundaries.
        // Legacy callers may still supply a matching partial model; it is checked
        // for consistency but never becomes an inference input.
        if(state.consumableR31()&&persisted==null||persisted!=null&&(!state.ready()
                ||persisted.trainedThroughOrdinal!=state.trainedThroughOrdinal()
                ||!persisted.weightsHash.equals(StatsR27.sha256(state.trainer.net.encode()))))
            throw new IllegalArgumentException("R31_ATOM_PUBLICATION_STATE_MISMATCH");
        ModelSurfaceProviderR30.FrozenModelRef consumable=state.consumableR31()?persisted:null;
        if(!state.consumableR31()){
            AtomPublicationR30 prior=atomPublicationR30;
            consumable=prior==null||!prior.state.datasetHash.equals(state.datasetHash)?null:prior.model;
        }
        atomPublicationR30=new AtomPublicationR30(state,consumable);
        atomSessionR30=state;
    }
    /** Cold-start only. The store has already decoded and verified the original
     * complete publication and its exact weights; keep it while resuming a newer
     * partial optimizer checkpoint or a validation phase. */
    void restoreAtomStateR32(AtomNetSessionR30 state,ModelSurfaceProviderR30.FrozenModelRef recovered){
        if(state==null)throw new IllegalArgumentException("R32_ATOM_RESTORE_STATE_REQUIRED");
        if(recovered!=null){
            if(state.completeIssue.isEmpty()||recovered.trainedThroughOrdinal>TargetIssueResolver.sequenceOrdinalSU1(state.completeIssue)
                    ||recovered.trainedThroughOrdinal<state.observedThroughOrdinal)
                throw new IllegalArgumentException("R32_ATOM_RESTORE_MODEL_AFTER_COMPLETE_WATERMARK");
            if(state.consumableR31()&&recovered.trainedThroughOrdinal==state.trainedThroughOrdinal()
                    &&!recovered.weightsHash.equals(StatsR27.sha256(state.trainer.net.encode())))
                throw new IllegalArgumentException("R32_ATOM_RESTORE_CURRENT_WEIGHTS_MISMATCH");
        }
        atomPublicationR30=new AtomPublicationR30(state,recovered);
        atomSessionR30=state;
    }
    final AtomSampleIndexR24 atomSampleOffsetsR24=new AtomSampleIndexR24();
    volatile AtomNetSessionR30 atomSessionR30; AtomInputPlanR23 atomPlanR24; long atomUnitsR30;

    private static volatile RuntimeR27 active;
    public static RuntimeR27 active() { return active; }
    private final CreationProgressR24 progressR24=new CreationProgressR24();
    private volatile CandidateBatchR24 batchR24;
    public CandidateBatchR24 savedCandidatesR24(String dataset,int generation,int phase,long updated){
        CandidateBatchR24 v=batchR24;
        return !stoppedR341&&active==this&&v!=null&&v.matches(dataset,generation,phase,updated)?v:null;
    }

    /** Phase-two telemetry is transient. Read only for the same committed cursor. */
    public String creationProgressR24(String dataset,int generation,long updated){
        if(stoppedR341||active!=this)return "";
        return progressR24.describe(dataset,generation,updated,System.nanoTime());
    }

    static List<String> taskIdsR341() {
        return java.util.Arrays.asList("r27-replay-dataset", "r27-live", "r27-evolution", "r27-abi", "r27-atoms",
                "r27-atomnet", "r27-atomnet-archive", "r27-calibration", "r27-chart-cache", "r27-observatory-r1",
                "r27-study-r1", "r27-matrices-r1", "r27-legacy-export", "r27-health");
    }

    private void register(ResearchPoolR27.Task task) {
        if (!registeredTasksR341.add(task.id())) throw new IllegalArgumentException("R341_DUPLICATE_R27_TASK:" + task.id());
        pool.register(task);
    }

    public RuntimeR27(DbStore store, String session) {
        this.store = store;
        enclosingSession = session;
        CooperativeContinuationR26.threadStartHook = () -> android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        pool = new ResearchPoolR27(store, session, ResearchPoolR27.defaultThreads());
        register(new DatasetTask()); register(new LiveTask()); register(new EvolutionTask()); register(new AbiTask());
        register(new AtomsTask()); register(new AtomNetTask()); register(new AtomNetArchiveTask()); register(new CalibrationTask()); register(new ChartTask());
        healthTaskR31=new HealthTask();
        register(new ObservatoryTask()); register(new ResearchStudyTask()); register(new MatrixProductionTask()); register(new LegacyExportTask()); register(healthTaskR31);
    }
    public void start() {
        if (stoppedR341 || !startInitiatedR341.compareAndSet(false, true)) return;
        try {
            if (!registeredTasksR341.equals(new java.util.LinkedHashSet<>(taskIdsR341())))
                throw new IllegalStateException("R341_INTEGRITY_R27_REGISTRATION_DECLARATION_CHANGED");
            RuntimeCoordinatorR26.requireRegistrationR341(store.readable(), enclosingSession);
            pool.start();
            synchronized (RuntimeR27.class) { if (!stoppedR341) active = this; }
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }
    public ResearchPoolR27 pool() { return pool; }
    @Override public void close() {
        stoppedR341 = true;
        synchronized (RuntimeR27.class) { if (active == this) active = null; }
        pool.close();
    }

    /** The coordinator calls this only after its own worker/probe and this entire pool have exited.
     * Closing a session requests cancellation; it must not recycle shared cache storage while used. */
    synchronized boolean releaseTerminatedCachesR31() {
        if(resourceCachesClosedR31)return true;
        if(!pool.resourcesTerminatedR31())return false;
        calculationsR24.clear();
        EvolutionLoopR27 loop=evo;
        if(loop!=null){loop.close();if(!loop.resourcesClosedR31())return false;}
        if(healthTaskR31.q08!=null){healthTaskR31.q08.close();healthTaskR31.q08=null;}
        java.util.Set<FeatureCacheR27> caches=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<FeatureCacheR27,Boolean>());
        for(FeatureCacheR27 cache:new FeatureCacheR27[]{evoCache,pendingCache,liveCache,goldenCache})
            if(cache!=null&&caches.add(cache))cache.close();
        evo=null;evoCache=null;pendingCache=null;liveCache=null;goldenCache=null;
        warmMatrices.close();
        evoData=null;pendingData=null;liveData=null;golden=null;liveCacheKeyR30="";
        // This drops owned references. Heap/array reclamation requires an actual later observation.
        resourceCachesClosedR31=true;
        return true;
    }

    private FeatureCacheR27 featureCacheR31(ReplayDatasetR27 data,int capacity) {
        FeatureCacheR27 cache=new FeatureCacheR27(data,capacity);
        String abi=operatorAbiHash;
        if(abi!=null)cache.bindSharedFeaturesR31(abi);
        return cache;
    }

    /** Called by the pool only after the revoked task's continuation has actually terminated.
     * Discard computation drafts, retaining committed evidence and the last published immutable model. */
    public synchronized void invalidateTaskDraftR31(String task) {
        switch(task) {
            case "r27-evolution":
                // A lease owns its computation. DatasetTask publishes these inputs only after COMMIT.
                // The next evolution owner reopens the durable cursor before using either input.
                if (evo != null) evo.close();
                evo = null;
                recoveredLegacyCursor = null;
                break;
            case "r27-live":
                if(liveCache!=null)liveCache.close();
                warmMatrices.close();
                liveData=null;liveCache=null;liveCacheKeyR30="";
                break;
            case "r27-atoms":
                // frameCursor can advance before score publication. Rebuild this derived input on cancellation.
                frame=null;frameDataset="";frameCursor=0;frameValues=null;framePresent=null;
                frameHit=null;framePos=null;frameActual=null;frameIssue=null;
                // atomStates/derived are committed publications, and remain available to their consumers.
                break;
            case "r27-atomnet":
                atomSessionR30=null;atomPlanR24=null;atomUnitsR30=0;atomSampleOffsetsR24.clear();
                atomNet=null;atomFtrl=null;atomNetDataset="";atomTrainedThrough="";
                // atomPublicationR30 remains the last immutable committed prediction reference.
                break;
            case "r27-atomnet-archive": // independent durable per-publication archive attempts
                break;
            case "r27-calibration":calibrationIndexR30=0;break;
            case "r27-replay-dataset": // immutable dataset references are published only after commit
            case "r27-abi": // ensureGolden publishes a complete immutable bundle
            case "r27-chart-cache": // lastBuilt changes only after successful publication
            case "r27-health": // attempt counters are observations, not model/checkpoint state
            case "r27-legacy-export":
            case "r27-study-r1":
            case "r27-matrices-r1":
            case "r27-observatory-r1": // each step reads its durable cursor/result
                break;
            default:throw new IllegalArgumentException("R31_UNKNOWN_TASK_DRAFT:"+task);
        }
    }

    static String latestIssue(SQLiteDatabase ro) { try (Cursor c = ro.rawQuery("SELECT issue FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1", null)) { return c.moveToFirst() ? c.getString(0) : null; } }
    static long latestOpen(SQLiteDatabase ro) { try (Cursor c = ro.rawQuery("SELECT open_time FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1", null)) { return c.moveToFirst() ? c.getLong(0) : 0; } }
    static void submit(ResearchPoolR27.Worker w, String op, ResearchWriteQueueR27.Batch b) throws InterruptedException {
        submit(w,op,b,false);
    }
    static void submit(ResearchPoolR27.Worker w,String op,ResearchWriteQueueR27.Batch b,boolean freezeWrite)throws InterruptedException {
        submit(w,op,b,freezeWrite,null);
    }
    static void submit(ResearchPoolR27.Worker w,String op,ResearchWriteQueueR27.Batch b,
                       boolean freezeWrite,String ownerInputSnapshot)throws InterruptedException {
        submit(w,op,b,freezeWrite,ownerInputSnapshot,null);
    }

    private static void submitReplayDataset(ResearchPoolR27.Worker worker,DatabaseCoordinator.ReplayDatasetPhaseR344 phase,
                                            ResearchWriteQueueR27.Batch batch,String sourceIdentity)throws InterruptedException {
        submit(worker,phase.operation,batch,false,sourceIdentity,phase);
    }

    /** The immutable batch survives writer backoff. Session/fence are audit facts, not a new experiment key. */
    private static void submit(ResearchPoolR27.Worker w,String op,ResearchWriteQueueR27.Batch b,
                               boolean freezeWrite,String ownerInputSnapshot,
                               DatabaseCoordinator.ReplayDatasetPhaseR344 phase)throws InterruptedException {
        submit(w,op,b,freezeWrite,ownerInputSnapshot,phase,null,-1);
    }

    private static void submit(ResearchPoolR27.Worker w,String op,ResearchWriteQueueR27.Batch b,
                               boolean freezeWrite,String ownerInputSnapshot,
                               DatabaseCoordinator.ReplayDatasetPhaseR344 phase,SubmissionSourceR24 source,int page)throws InterruptedException {
        RuntimeCoordinatorR26.Claim claim=RuntimeCoordinatorR26.currentClaimR30();
        if(claim==null)throw new IllegalStateException("R31_DEPENDENCY_TASK_CLAIM_REQUIRED");
        if(source!=null){
            if(phase!=null||freezeWrite)throw new IllegalArgumentException("R24_EVOLUTION_SOURCE_SCOPE");
            source.require(claim,op,ownerInputSnapshot,page);
        }else if(op.startsWith("EVOLUTION_STAGING_")||op.startsWith("EVOLUTION_STEP_")){
            throw new IllegalStateException("R24_EVOLUTION_ADMISSION_REQUIRED");
        }
        final long sequence=claim.nextCommitChunkR31();
        String latest=source==null?latestIssue(w.ro):source.latest;
        Map<String,Object> input=new LinkedHashMap<>();input.put("task",claim.task);input.put("committedWorkCursor",claim.cursor);
        input.put("sourceRevision",source==null?SchemaR27.liveSourceRevision(w.ro):source.revision);input.put("latestVisibleIssue",latest);
        input.put("ownerInputSnapshot",ownerInputSnapshot);
        // Input scope is explicit: owner snapshots bind the actual frozen dataset/checkpoint when supplied.
        input.put("scope",ownerInputSnapshot==null?"TASK_CHECKPOINT_AND_SOURCE_ADMISSION_SNAPSHOT":"OWNER_IMMUTABLE_INPUT_SNAPSHOT");
        final String inputHash=HashingSU1.text(JsonR27.write(input));
        final String operatorVersion="R31_RESEARCH_WRITE_V1|"+BuildConfig.SOURCE_WORKTREE_SHA256_R31;
        final String commitKey=HashingSU1.text(claim.task+"|"+op+"|"+inputHash+"|"+sequence+"|"+operatorVersion);
        final ResearchWriteQueueR27.ImmutableBatch prepared=op.startsWith("EVOLUTION_STAGING_")
                ?b.prepareEvolutionR24(op,commitKey,claim.task,claim.owner,claim.fence,inputHash,sequence,operatorVersion)
                :b.prepareR31(op,commitKey,claim.task,claim.owner,claim.fence,inputHash,sequence,operatorVersion);
        final byte[] preparedIdentity=prepared.payloadHash.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        CommitEnvelopeR30R1 envelope=new CommitEnvelopeR30R1(commitKey,claim.fence,0,preparedIdentity);
        // Immutable, no writer or service slot yet. Never start a large
        // transaction at the very end of a computation turn.
        if(CooperativeContinuationR26.installed()
                && (op.startsWith("EVOLUTION_STAGING_") || op.startsWith("EVOLUTION_STEP_")))
            CooperativeContinuationR26.yieldPreparedWrite();
        for(;;){
            if(w.cancelled()||Thread.currentThread().isInterrupted())throw new InterruptedException("R27_CANCELLED");
            CommitEnvelopeR30R1.Outcome outcome=envelope.attempt((id,fence,revision,state)->
                    w.writes().submit(op,prepared,w::cancelled,freezeWrite,phase)
                            ?CommitEnvelopeR30R1.Outcome.COMMITTED:CommitEnvelopeR30R1.Outcome.RETRY_LATER);
            if(outcome==CommitEnvelopeR30R1.Outcome.COMMITTED){envelope.publishedState();return;}
            CooperativeContinuationR26.yieldPreparedWrite();
        }
    }

    // ------------------------------------------------------------------ r27-replay-dataset (R27-013/016)
    final class DatasetTask implements ResearchPoolR27.Task {
        public String id() { return "r27-replay-dataset"; }
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w) throws Exception {
            // Same process gate as the writer. Avoid re-decoding a 1MiB pinned
            // original while its metadata commit is known to be inadmissible.
            // The actual writer still rechecks, so a race remains fail-closed.
            String latest = latestIssue(w.ro);
            ReplayDatasetR27 cur = pendingData != null ? pendingData : evoData;
            EvolutionPublicationStoreR31.CursorState original = cur == null
                    ? EvolutionPublicationStoreR31.CursorState.capture(w.ro,LOOP) : null;
            boolean currentCursor = original != null && original.exists;
            if(original != null && !currentCursor)original=EvolutionPublicationStoreR31.CursorState.capture(w.ro,"MAIN");
            String admissionHead=latest;
            ResearchInputPinR30R1.LoadResult loaded=null;
            if(admissionHead==null&&original!=null&&original.exists) {
                try(Cursor descriptor=w.ro.rawQuery("SELECT to_issue FROM r27_replay_dataset WHERE dataset_hash=?",new String[]{original.dataset})) {
                    if(descriptor.moveToFirst())admissionHead=descriptor.getString(0);
                }
                if(admissionHead==null&&currentCursor) {
                    loaded=ResearchInputPinR30R1.forDatasetOwnerR24(w.ro,original.dataset);
                    if(loaded.state!=ResearchInputPinR30R1.LoadState.READY)return waitingForExactPinR344(original.dataset,loaded.state.name());
                    ReplayDatasetR27 data=loaded.pin.data;
                    admissionHead=data.issues[data.size()-1];
                }
            }
            if(admissionHead==null)return ResearchPoolR27.Outcome.idle("WAITING_DRAWS",0,0);
            if(WriterHoldFaultsR31.deferResearch()&&!com.ethk3.novaonepro.DatabaseCoordinator.replayDatasetDueR341(admissionHead))
                return ResearchPoolR27.Outcome.idle("DEPENDENCY(WRITER_HOLD_FAULT_BACKLOG)|sourceHead="+admissionHead,0,-1);
            boolean cursorRecovery=original!=null&&original.exists;
            String recoverHash=cursorRecovery?original.dataset:cur==null?ReplayPinReadbackR24.pendingCommit(w.ro,latest):null;
            if(recoverHash!=null) {
                if(loaded==null)loaded=ResearchInputPinR30R1.forDatasetOwnerR24(w.ro,recoverHash);
                if(loaded.state==ResearchInputPinR30R1.LoadState.READY) {
                    ResearchInputPinR30R1.Pin pin=loaded.pin;
                    FeatureCacheR27 recovered=featureCacheR31(pin.data,48);
                    boolean published=false;
                    try {
                        ModelSurfaceStoreR30.bindHistorical(w.ro,recovered);
                        if(cursorRecovery)publishRecoveredReplayKnowledgeR31(w,pin,"RECOVERED_COMMITTED_PIN");
                        // The fresh owner just decoded the immutable original. Still
                        // recheck its source, projection, header and lease before use.
                        publishDatasetInputR335(w,recovered,pin.revision,loaded);
                        com.ethk3.novaonepro.DatabaseCoordinator.replayDatasetUnavailableR341(admissionHead);
                        published=true;
                        return ResearchPoolR27.Outcome.progress(1,pin.data.ordinals[pin.data.size()-1]);
                    }finally{if(!published)recovered.close();}
                }
                if(!cursorRecovery&&loaded.state!=ResearchInputPinR30R1.LoadState.SOURCE_INVALIDATED)
                    return waitingForExactPinR344(recoverHash,loaded.state.name());
                if(currentCursor&&!CorrectedInputR24.eligible(original,loaded.state)
                        &&(loaded.state!=ResearchInputPinR30R1.LoadState.SOURCE_INVALIDATED||original.step!=1L)) {
                    com.ethk3.novaonepro.DatabaseCoordinator.replayDatasetUnavailableR341(admissionHead);
                    return waitingForExactPinR344(original.dataset,loaded.state.name());
                }
            }
            if(latest==null)return ResearchPoolR27.Outcome.idle("WAITING_DRAWS",0,0);
            long latestOrd=TargetIssueResolver.sequenceOrdinalSU1(latest);

            // A previously published larger pin remains available to its unfinished generation.
            // Prepare its bounded successor even when the newest issue has not changed.
            if (cur != null && cur.size() <= DATASET_ROWS && !ResearchInputPinR30R1.invalid(w.ro,cur.datasetHash) && RefreshClockR24.pending(cur.ordinals[cur.size() - 1],latestOrd)==0L
                    && !AtomSourceR35.newClockAvailable(w.ro,cur)) {
                com.ethk3.novaonepro.DatabaseCoordinator.replayDatasetUnavailableR341(latest);
                return ResearchPoolR27.Outcome.idle("NO_NEW_EVENT", cur.ordinals[cur.size() - 1], latestOrd);
            }
            long t0 = System.currentTimeMillis();
            ReplayDatasetBuildR341 prepared=ReplayDatasetBuildR341.read(w.ro);
            if(prepared==null)prepared=ReplayDatasetBuildR341.start(w.ro,latest);
            if(prepared==null)return ResearchPoolR27.Outcome.idle("WAITING_CLEAN_REPLAY_INPUT",0,-1);
            final ReplayDatasetBuildR341 build=prepared;
            if(!build.currentSource(w.ro)){
                ResearchWriteQueueR27.Batch reset=new ResearchWriteQueueR27.Batch();
                build.reset(reset,"CAPTURED_SOURCE_CHANGED_BEFORE_PUBLICATION",t0);
                submitReplayDataset(w,DatabaseCoordinator.ReplayDatasetPhaseR344.SOURCE_RESET,reset,HashingSU1.fields("REPLAY_SOURCE_CHANGED",String.valueOf(build.raw),latest));
                return ResearchPoolR27.Outcome.idle("DEPENDENCY(DATASET_READ_SOURCE_CHANGED)",0,-1);
            }
            if(!build.complete()){
                ResearchWriteQueueR27.Batch staging=new ResearchWriteQueueR27.Batch();
                int staged=build.preparePage(w.ro,staging,t0);
                submitReplayDataset(w,DatabaseCoordinator.ReplayDatasetPhaseR344.PAGE,staging,HashingSU1.fields("REPLAY_PAGE",build.first,build.last,
                    Long.toString(build.source.event),build.cursor,build.phase,Integer.toString(build.pages)));
                return ResearchPoolR27.Outcome.progress(1,build.rows+staged);
            }
            final ResearchSourceJournalR31.DatasetRead captured=build.source;
            final long capturedRevision=captured.revision;
            ReplayDatasetR27 d=build.assemble(w.ro);
            if (d.size() < 3 * SplitR27.BLOCK) {
                com.ethk3.novaonepro.DatabaseCoordinator.replayDatasetUnavailableR341(latest);
                if(!latest.equals(build.last)){
                    ResearchWriteQueueR27.Batch retired=new ResearchWriteQueueR27.Batch();build.retire(retired);
                    submitReplayDataset(w,DatabaseCoordinator.ReplayDatasetPhaseR344.SHORT_INPUT_RETIREMENT,retired,HashingSU1.text(build.raw));
                }
                return ResearchPoolR27.Outcome.idle("WAITING_DRAWS:rows=" + d.size(), d.size(), 3 * SplitR27.BLOCK);
            }
            FeatureCacheR27 c = featureCacheR31(d,48);boolean published=false;
            try{
                ModelSurfaceStoreR30.bindHistorical(w.ro,c);
                SplitR27 sp = SplitR27.of(d, evo == null ? null : evo.ledger().degradedBlocks());
                // A process may die after the canonical input transaction, before publishing its cache.
                // Restore that committed input without manufacturing new timestamps or another receipt.
                ResearchInputPinR30R1.Pin pinned=ResearchInputPinR30R1.loadCurrent(w.ro,d.datasetHash);
                if(pinned!=null){
                    SplitR27 originalSplit=SplitR27.of(d,null);
                    String sealed=originalSplit.describe(),degraded=SplitR27.of(d,java.util.Collections.singleton(originalSplit.holdoutBlock)).describe();
                    try(Cursor saved=w.ro.rawQuery("SELECT from_issue,to_issue,rows,segments,split FROM r27_replay_dataset WHERE dataset_hash=?",new String[]{d.datasetHash})){
                        if(!saved.moveToFirst()||!d.issues[0].equals(saved.getString(0))||!d.issues[d.size()-1].equals(saved.getString(1))||saved.getInt(2)!=d.size()||saved.getInt(3)!=d.segments()||!(sealed.equals(saved.getString(4))||degraded.equals(saved.getString(4))))
                            throw new DatasetPublicationIntegrityR31("PERSISTED_INPUT_HEADER_MISMATCH");
                    }
                    if(w.cancelled()||Thread.currentThread().isInterrupted())throw new InterruptedException("R27_CANCELLED");
                    RuntimeCoordinatorR26.Claim current=RuntimeCoordinatorR26.currentClaimR30();
                    if(current==null)throw new IllegalStateException("R31_DEPENDENCY_TASK_CLAIM_REQUIRED");
                    RuntimeCoordinatorR26.requireFence(w.ro,current);
                    if(ResearchInputPinR30R1.invalid(w.ro,d.datasetHash))throw new ResearchStoreR30R1.StaleResearch();
                    publishRecoveredReplayKnowledgeR31(w,pinned,"RESTORED_PUBLISHED_DATASET");
                    ResearchWriteQueueR27.Batch retired=new ResearchWriteQueueR27.Batch();build.retire(retired);
                    submitReplayDataset(w,DatabaseCoordinator.ReplayDatasetPhaseR344.REUSED_PIN_RETIREMENT,retired,HashingSU1.text(build.raw));
                    publishDatasetInputR335(w,c,pinned.revision);
                    com.ethk3.novaonepro.DatabaseCoordinator.replayDatasetUnavailableR341(latest);
                    published=true;
                    return ResearchPoolR27.Outcome.progress(1,d.ordinals[d.size()-1]);
                }
                ResearchWriteQueueR27.Batch b = new ResearchWriteQueueR27.Batch();
                build.retire(b);
                b.add("INSERT OR IGNORE INTO r27_replay_dataset(dataset_hash,from_issue,to_issue,rows,segments,split,built_at,build_ms) VALUES(?,?,?,?,?,?,?,?)",
                        d.datasetHash, d.issues[0], d.issues[d.size() - 1], d.size(), d.segments(), sp.describe(), System.currentTimeMillis(), System.currentTimeMillis() - t0);
                try(PinPublicationR31.Scope pin=ResearchInputPinR30R1.appendAdmitted(b,w.ro,store.researchInputRootCP11().getParentFile(),d,capturedRevision,System.currentTimeMillis(),captured)){
                    ReplayKnowledgeStoreR31.appendR31(b,d,capturedRevision,"NEW_INPUT_PINNED",System.currentTimeMillis());
                    submitReplayDataset(w,DatabaseCoordinator.ReplayDatasetPhaseR344.PUBLICATION,b,d.datasetHash+"|sourceRevision="+capturedRevision);
                }
                publishDatasetInputR335(w,c,capturedRevision);
                published=true;
                return ResearchPoolR27.Outcome.progress(1, d.ordinals[d.size() - 1]);
            }finally{if(!published)c.close();}
        }
    }

    private static ResearchPoolR27.Outcome waitingForExactPinR344(String hash,String state) {
        return ResearchPoolR27.Outcome.idle("DEPENDENCY(r27-replay-dataset)|expectedPin="+hash+"|pinSourceState="+state,0,-1);
    }

    private static void publishRecoveredReplayKnowledgeR31(ResearchPoolR27.Worker worker,
            ResearchInputPinR30R1.Pin pin,String mode)throws InterruptedException {
        RuntimeCoordinatorR26.Claim claim=RuntimeCoordinatorR26.currentClaimR30();
        if(claim==null)throw new IllegalStateException("R31_DEPENDENCY_TASK_CLAIM_REQUIRED");
        ResearchWriteQueueR27.Batch metadata=new ResearchWriteQueueR27.Batch();
        metadata.guardBefore(db->{
            RuntimeCoordinatorR26.requireFence(db,claim);
            ResearchInputPinR30R1.requirePinned(db,pin);
            return 0;
        });
        String payload=ReplayKnowledgeStoreR31.appendProjectionR31(metadata,pin.data,pin.revision,mode,pin.recordedAt);
        String input=pin.data.datasetHash+"|pinSourceRevision="+pin.revision+"|pinRecordedAt="+pin.recordedAt+"|mode="+mode;
        if(ReplayKnowledgeStoreR31.isPublishedR31(worker.ro,payload,pin.recordedAt)){
            // The projection includes the same input, revision, mode, source and timestamp.
            // Revalidate the active owner and exact input before reusing it.
            requireRecoveredProjection(worker.ro,claim,pin,payload);
            return;
        }
        // Regenerate a displaced projection with the latest durable write bound to the retry.
        try(Cursor receipt=worker.ro.rawQuery("SELECT commit_key FROM r31_commit_receipt ORDER BY rowid DESC LIMIT 1",null)) {
            input+="|materializeAfter="+(receipt.moveToFirst()?receipt.getString(0):"EMPTY");
        }
        submitReplayDataset(worker,DatabaseCoordinator.ReplayDatasetPhaseR344.RECOVERY,metadata,input);
        // A matching receipt skips its original SQL and guards. Admit in-memory
        // consumers only while this owner, original pin and stored projection still agree.
        requireRecoveredProjection(worker.ro,claim,pin,payload);
    }

    private static void requireRecoveredProjection(SQLiteDatabase read,RuntimeCoordinatorR26.Claim claim,
            ResearchInputPinR30R1.Pin pin,String payload) {
        RuntimeCoordinatorR26.requireFence(read,claim);
        ResearchInputPinR30R1.requirePinned(read,pin);
        if(!ReplayKnowledgeStoreR31.isPublishedR31(read,payload,pin.recordedAt))
            throw new ResearchStoreR30R1.StaleResearch();
    }

    private static final class DatasetPublicationIntegrityR31 extends IllegalStateException implements FailureDispositionR31.ClassifiedFailure{
        DatasetPublicationIntegrityR31(String reason){super("R31_DATASET_INPUT_INTEGRITY:"+reason);}
        public String failureCategory(){return "INTEGRITY";}public String operation(){return "REPLAY_DATASET_RESTORE";}
        public String phase(){return "VERIFY_PERSISTED_INPUT";}public String commitOutcomeName(){return "NOT_SUBMITTED";}
    }

    private void publishDatasetInputR335(ResearchPoolR27.Worker worker,FeatureCacheR27 cache,long revision) {
        publishDatasetInputR335(worker,cache,revision,null);
    }
    private void publishDatasetInputR335(ResearchPoolR27.Worker worker,FeatureCacheR27 cache,long revision,
            ResearchInputPinR30R1.LoadResult recovered) {
        cache.attachReadbackR24(recovered==null?ReplayPinReadbackR24.verify(worker.ro,cache.data,revision)
                :ReplayPinReadbackR24.verifyLoaded(worker.ro,cache.data,revision,true,recovered));
        RuntimeCoordinatorR26.Claim current=RuntimeCoordinatorR26.currentClaimR30();
        if(current==null||worker.cancelled())throw new java.util.concurrent.CancellationException("R24_DATASET_LEASE");
        RuntimeCoordinatorR26.requireFence(worker.ro,current);
        installDatasetInputR24(cache);
        pool.wake("r27-evolution");
        if(atomSessionR30==null)pool.wake("r27-atomnet");
    }
    private synchronized void installDatasetInputR24(FeatureCacheR27 cache) {
        if (evoCache == null) {
            evoData = cache.data;
            evoCache = cache;
        } else {
            pendingData = cache.data;
            pendingCache = cache;
        }
    }

    /** COMMIT can succeed just before cancellation suppresses the in-process cursor update. */
    private void recoverCommittedEvolutionInputR335(SQLiteDatabase read,
            EvolutionPublicationStoreR31.CursorState cursor) {
        if (!cursor.exists || cursor.dataset.equals(evoCache.data.datasetHash)) return;
        FeatureCacheR27 restored = pendingCache;
        if (restored == null || !cursor.dataset.equals(restored.data.datasetHash)) {
            ResearchInputPinR30R1.Pin pin = ResearchInputPinR30R1.loadCurrent(read, cursor.dataset);
            // A corrected or legacy input follows the existing audited generation-boundary recovery.
            if (pin == null) return;
            restored = featureCacheR31(pin.data, 48);
            try {
                ModelSurfaceStoreR30.bindHistorical(read, restored);
                // A newer dataset can own the display projection. Never issue a dataset
                // publication under the evolution owner's lease.
                restored.attachReadbackR24(ReplayPinReadbackR24.verify(read,pin.data,pin.revision,false));
            } catch (RuntimeException | Error failure) {
                restored.close();
                throw failure;
            }
        }
        synchronized (this) {
            evoData = restored.data;
            evoCache = restored;
            if (pendingCache == restored) {
                pendingData = null;
                pendingCache = null;
            }
        }
    }

    // ------------------------------------------------------------------ r27-evolution (R27-021..032)
    final EvolutionEvaluationR24.Memory calculationsR24=new EvolutionEvaluationR24.Memory();
    final class EvolutionTask implements ResearchPoolR27.Task {
        public String id() { return "r27-evolution"; }
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w) throws Exception {
            // An already-paid window may receive its last settlement even
            // when the next evolution dataset has not been materialised yet.
            if(ImprovementDebtR24.due(w.ro)&&ImprovementStoreR31.ready(w.ro)){
                ImprovementStoreR31.advanceDueR24(w.ro,(operation,paired)->{
                    try{submit(w,operation,paired);}catch(InterruptedException cancelled){
                        Thread.currentThread().interrupt();
                        throw new java.util.concurrent.CancellationException("R24_PAIR_RECHECK_INTERRUPTED");
                    }
                });
            }
            final EvolutionPublicationStoreR31.CursorState expectedEvolutionCursor=EvolutionPublicationStoreR31.CursorState.capture(w.ro,LOOP);
            ResearchInputPinR30R1.LoadState sourceState=expectedEvolutionCursor.exists
                    ?ResearchInputPinR30R1.currentSourceState(w.ro,expectedEvolutionCursor.dataset):null;
            if(evoCache==null)return waitingForExactPinR344(expectedEvolutionCursor.dataset,
                    sourceState==null?"WAIT_FIRST_PUBLICATION":sourceState.name());
            final boolean coldCorrection=evo==null&&CorrectedInputR24.eligible(expectedEvolutionCursor,sourceState)
                    &&!expectedEvolutionCursor.dataset.equals(evoCache.data.datasetHash);
            if(!coldCorrection&&sourceState!=null&&sourceState!=ResearchInputPinR30R1.LoadState.READY) {
                boolean auditedInvalidation=sourceState==ResearchInputPinR30R1.LoadState.SOURCE_INVALIDATED
                        &&(expectedEvolutionCursor.step==1L||expectedEvolutionCursor.dataset.equals(evoCache.data.datasetHash));
                if(!auditedInvalidation)return waitingForExactPinR344(expectedEvolutionCursor.dataset,sourceState.name());
            }
            if(!coldCorrection&&expectedEvolutionCursor.exists&&expectedEvolutionCursor.step==3){
                FormulaCatalogR24.Page page=FormulaCatalogR24.prepareImport(w.ro);
                if(page!=null){
                    submit(w,"FORMULA_UPGRADE_R24",page.batch,false,page.end.seal);
                    return ResearchPoolR27.Outcome.progress(1,expectedEvolutionCursor.generation*10+3);
                }
            }
            EvolutionLoopR27 committed=evo;
            final boolean restoredObserverBoundaryR31=committed==null;
            final CorrectedInputR24 corrected=coldCorrection?
                    CorrectedInputR24.retire(w.ro,expectedEvolutionCursor,evoCache):null;
            if (committed == null) {
                if(corrected!=null)committed=corrected.boundary;
                else{
                    recoverCommittedEvolutionInputR335(w.ro, expectedEvolutionCursor);
                    committed = restoreOrCreate(w);
                }
                try{
                    if(CooperativeContinuationR26.installed())CooperativeContinuationR26.yieldPreparedWrite();
                    ConfirmReadStoreR30.restore(w.ro, committed.ledger());
                    if(corrected==null&&sourceState==ResearchInputPinR30R1.LoadState.READY)
                        batchR24=committed.committedCandidatesR24(expectedEvolutionCursor);
                    CooperativeContinuationR26.poll();
                }catch(RuntimeException|Error failure){
                    committed.close();throw failure;
                }
            }
            // Recover observer consumption after a committed generation; never rerun the committed step9.
            // A current in-memory loop already acknowledged its refresh and needs no duplicate ACK.
            // On cold start also consume a committed SELECT boundary before
            // spending another claim on holdout. Resume uses the same fence,
            // writer, seat allocation and observer identities as step nine.
            if(corrected==null&&(restoredObserverBoundaryR31&&committed.step==1&&committed.generation>0&&expectedEvolutionCursor.exists
                    &&expectedEvolutionCursor.snapshot.startsWith(EvolutionPublicationStoreR31.SNAPSHOT_PREFIX)
                    ||ObserverPublicationStoreR31.firstObservation(w.ro,committed,expectedEvolutionCursor))
                    &&!ResearchInputPinR30R1.invalid(w.ro,committed.context().data.datasetHash)){
                boolean refreshed=false;
                try{refreshObservers(w,committed);refreshed=true;}
                finally{if(!refreshed&&evo!=committed)committed.close();}
            }
            // A large population can use the remainder of this compute slice.
            // Release it before checking the source schema and the pin. The
            // original publication checks still run under the write fence.
            CooperativeContinuationR26.poll();
            EvolutionLoopR27 loop=committed.preparedForkR30();
            CooperativeContinuationR26.poll();
            TypedDeliveryR24 invalidatedTransfers=corrected==null?null:corrected.transfers;
            if(ResearchInputPinR30R1.invalid(w.ro,loop.context().data.datasetHash)){
                if(corrected!=null)throw new ResearchStoreR30R1.StaleResearch();
                if(pendingCache==null||ResearchInputPinR30R1.invalid(w.ro,pendingCache.data.datasetHash))return ResearchPoolR27.Outcome.idle("DEPENDENCY(CORRECTED_REPLAY_DATASET)",0,-1);
                // Save the original cursor below before abandoning this invalid development generation. Exposure ledger/RNG/population remain.
                invalidatedTransfers=loop.closingInvalidTransfersR24(w.ro);
                loop.restartInvalidDevelopmentInput();
            }

            // Never expose a learner draft or a newly rebound dataset before its artifact transaction succeeds.
            final FeatureCacheR27 selectedCache=loop.step==1&&pendingCache!=null?pendingCache:evoCache;
            final ReplayDatasetR27 selectedData=selectedCache.data;
            if(selectedCache.readbackR24()==null)
                return waitingForExactPinR344(selectedData.datasetHash,"PIN_READBACK_REQUIRED");
            if(loop.context().cache!=selectedCache)loop.rebind(selectedCache);
            ConfirmReadStoreR30.restore(w.ro,loop.ledger());
            loop.executor=null;loop.serialWhile=()->pool.narrow(System.currentTimeMillis());loop.leafWeight=leafWeights();loop.derivedLeaves=ingredientsR24.forDataset(selectedData.datasetHash);
            String birthIssue = selectedData.issues[selectedData.size() - 1];
            StoreR27.EvolutionSink sink = new StoreR27.EvolutionSink(LOOP, birthIssue);
            loop.setSink(sink);
            loop.sourceCommit = BuildConfig.SOURCE_COMMIT_R26;
            ConfirmReadStoreR30.bind(w, loop.ledger());
            int stepBefore = loop.step, genBefore = loop.generation;
            // A separate phase on this same worker: confirmation cannot run inside EvolutionLoop.step().
            for(int scanned=0;scanned<2;scanned++) {
                try {
                    FrozenConfirmationR30.Task queued = FrozenConfirmationStoreR30.nextPending(w.ro);
                    if(queued!=null)confirmFrozen(w,loop,queued);
                    break;
                } catch (FrozenConfirmationStoreR30.InvalidPacket invalid) {
                    // Preserve the packet and its reserved exposure. Other development work can proceed.
                    submit(w,"CONFIRM_RESULT",FrozenConfirmationStoreR30.quarantine(invalid));
                }
            }
            FrozenConfirmationR30.Task confirmTask = null;
            FrozenConfirmationR30.Result confirmResult = null;
            if (stepBefore == 9 && loop.confirmationDispatched && loop.pendingConfirmation != null) {
                try {
                    confirmTask = FrozenConfirmationStoreR30.task(w.ro,loop.pendingConfirmation.key);
                    confirmResult = FrozenConfirmationStoreR30.result(w.ro,confirmTask.key);
                } catch (FrozenConfirmationStoreR30.InvalidPacket invalid) {
                    submit(w,"CONFIRM_RESULT",FrozenConfirmationStoreR30.quarantine(invalid));
                }
            }
            if(stepBefore==2&&!loop.leafWeight.isEmpty()){
                loop.atomSourceR24=AtomSamplingR24.load(w.ro,selectedData.datasetHash);
                loop.leafWeight=loop.atomSourceR24==null?java.util.Collections.emptyMap():loop.atomSourceR24.weights;
            }
            if(stepBefore==2||stepBefore==3)loop.pathSourceR24=new PathArchiveR24.Reader(store,w.ro);
            if(stepBefore==2){loop.stageObserverLearningR24(w.ro);loop.directedResearch=ResearchStoreR30R1.ready(w.ro,loop.context(),loop.generation,4,sink.batch);loop.researchContext=ResearchContextR30R1.readForCandidates(w.ro,loop.context(),loop.typedRuleScanR17,ActionScopeR24.candidates(loop),System.currentTimeMillis());}
            if(stepBefore==3){
                CooperativeContinuationR26.poll();
                loop.revalidateResearchAdmissions(w.ro);
                CooperativeContinuationR26.poll();
                loop.bindCatalogR24(w.ro,sink.batch);
                CooperativeContinuationR26.poll();
            }
            EvolutionEvaluationR24 calculations=EvolutionEvaluationR24.open(w.ro,calculationsR24,expectedEvolutionCursor,loop.context());
            // Persist bounded numerical pages under the current fence without
            // discarding and rebuilding the same generation prefix each time.
            if(calculations!=null)calculations.stream((page,identity)->
                    submit(w,"EVOLUTION_CALCULATION_"+stepBefore,page,false,identity));
            loop.evaluations=calculations;
            if(stepBefore==2 && expectedEvolutionCursor.exists && expectedEvolutionCursor.step==2 &&
                    expectedEvolutionCursor.generation==genBefore && selectedData.datasetHash.equals(expectedEvolutionCursor.dataset)){
                loop.progressR24=progressR24.start(selectedData.datasetHash,genBefore,
                        expectedEvolutionCursor.updatedAt,loop.context().split.trainSize(),System.nanoTime());
            }
            try{loop.step();if(calculations!=null)calculations.reservePublicationTime();}
            catch(EvolutionEvaluationR24.Pause boundary){
                // Drop the private fork and its uncommitted sink. A fresh
                // claim reruns all stateful admissions from the same cursor.
                loop.close();
                // Cache only the unmodified, already durable cursor after
                // successful page publication. Never keep the draft fork.
                try{
                    CooperativeContinuationR26.poll();
                    submit(w,"EVOLUTION_CALCULATION_"+stepBefore,calculations.prepare(),false,calculations.identity());
                    calculations.accepted();
                    if(restoredObserverBoundaryR31&&committed.step==stepBefore&&committed.generation==genBefore
                            &&committed.context().cache==selectedCache&&!w.cancelled()){
                        synchronized(RuntimeR27.this){
                            if(evo==null&&evoCache==selectedCache&&!stoppedR341)evo=committed;
                        }
                    }
                }finally{if(restoredObserverBoundaryR31&&evo!=committed)committed.close();}
                return ResearchPoolR27.Outcome.progress(calculations.prepared(),expectedEvolutionCursor.generation*10+stepBefore);
            }finally{
                if(loop.progressR24!=null){loop.progressR24.close();loop.progressR24=null;}
                loop.evaluations=null;loop.catalogR24=null;
            }
            ResearchWriteQueueR27.Batch b = sink.batch;
            final String preservedLegacy=recoveredLegacyCursor;
            if(preservedLegacy!=null){String id=StatsR27.sha256("LEGACY_CURSOR_RECOVERY|"+preservedLegacy);Map<String,Object> original=new LinkedHashMap<>();original.put("originalSnapshot",preservedLegacy);original.put("reason","Original input snapshot unavailable after tail movement; preserve models/RNG/exposure and restart development at boundary; do not reconstruct old formal outcomes");b.add("INSERT OR IGNORE INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",id,selectedData.datasetHash,StatsR27.sha256("LEGACY_CURSOR_RECOVERY"),"SELECT",BuildConfig.SOURCE_COMMIT_R26,0,0,0,StatsR27.sha256(preservedLegacy),"LEGACY_CURSOR_BOUNDARY_RECOVERY",JsonR27.write(original),System.currentTimeMillis());}
            final long inputRevision=ResearchInputPinR30R1.revision(w.ro,selectedData.datasetHash);
            b.guardBefore(db->{ResearchInputPinR30R1.require(db,selectedData.datasetHash,inputRevision);return 0;});
            if(corrected!=null)corrected.archive(b);
            else if(ResearchInputPinR30R1.invalid(w.ro,committed.context().data.datasetHash)){
                String old=committed.snapshot(),saved=StatsR27.sha256("INVALID_INPUT_CURSOR|"+old);
                b.add("INSERT OR IGNORE INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",saved,committed.context().data.datasetHash,StatsR27.sha256("RECOVERY_CURSOR"),"SELECT",BuildConfig.SOURCE_COMMIT_R26,0,committed.context().data.ordinals[0],committed.context().data.ordinals[committed.context().data.size()-1],StatsR27.sha256(old),"INVALID_INPUT_CURSOR_PRESERVED",old,System.currentTimeMillis());
            }

            if(invalidatedTransfers!=null)invalidatedTransfers.invalidateTarget(b,System.currentTimeMillis());
            if(stepBefore==2)loop.stageResearchHypotheses(b,System.currentTimeMillis());
            if(stepBefore==3)loop.commitResearchAdmissions(b,System.currentTimeMillis());
            if(stepBefore==4)loop.commitActualTrainingR24(b,w.ro);
            if(stepBefore==5)loop.registerResearchSurvivorsR24(b);
            if (stepBefore == 8 && loop.confirmationDispatched) {
                AtomPublicationR30 publication=atomPublicationR30;
                FrozenConfirmationStoreR30.freeze(b,loop.pendingConfirmation,loop.context().data,
                        publication==null?null:publication.model);
                LineageLedgerR24.offer(b,w.ro,loop,publication==null?null:publication.model);
            }
            if (confirmResult != null) FrozenConfirmationStoreR30.generationReport(b,w.ro,genBefore,confirmTask,confirmResult);
            if(stepBefore>=7)loop.stageEventsR35(b,w.ro,genBefore,stepBefore,confirmTask,confirmResult);
            b.add("INSERT OR REPLACE INTO r27_evolution_cursor(loop,generation,step,dataset_hash,rng_state,snapshot,updated_at) VALUES(?,?,?,?,?,?,?)", LOOP, loop.generation, loop.step, selectedData.datasetHash, loop.rng.state, loop.snapshot(), System.currentTimeMillis());
            if (!sink.promotions.isEmpty()) {
                final List<Object[]> promos = sink.promotions;
                b.guardBefore(db -> { for (Object[] p : promos) { PolicySpecR27 s = (PolicySpecR27) p[0]; StoreR27.insertShadow(db, s, (Double) p[1], (String) p[3], semanticAbi(s), s.policyHash(), s.policyHash()); } return 0; });
            }
            try(EvolutionPublicationStoreR31.Prepared publication=prepareEvolutionPublicationR344(w.ro,sink,RuntimeCoordinatorR26.currentClaimR30(),BuildConfig.SOURCE_COMMIT_R26,expectedEvolutionCursor)){
                stageEvolutionR24(w,publication,stepBefore).publish();
            }catch(RuntimeException stale){boolean benign=false;for(Throwable cause=stale;cause!=null&&cause.getCause()!=cause;cause=cause.getCause())if(cause instanceof ResearchStoreR30R1.StaleResearch)benign=true;if(benign)return ResearchPoolR27.Outcome.idle("NO_NEW_EVENT:RESEARCH_SOURCE_RETRY",(long)committed.generation*10+committed.step,-1);throw stale;}
            EvolutionPublicationStoreR31.CursorState consumed=EvolutionPublicationStoreR31.CursorState.capture(w.ro,LOOP);
            if(!consumed.exists||!consumed.dataset.equals(selectedData.datasetHash)
                    ||consumed.step!=loop.step||consumed.generation!=loop.generation)
                throw new DatasetPublicationIntegrityR31("EVOLUTION_CONSUMER_READBACK_MISMATCH");
            batchR24=loop.committedCandidatesR24(consumed);
            if(preservedLegacy!=null&&preservedLegacy.equals(recoveredLegacyCursor))recoveredLegacyCursor=null;
            synchronized(RuntimeR27.this){evoData=selectedData;evoCache=selectedCache;evo=loop;if(pendingCache==selectedCache){pendingCache=null;pendingData=null;}}
            calculationsR24.clear();
            if (stepBefore == 9) refreshObservers(w, loop);
            if (stepBefore == 9) registerConfirmed(w,loop.cfg.liveCap);
            if (stepBefore == 9 && genBefore % 50 == 49) derivedDue = true;
            // Optional forward observer runs only after original confirmation/evolution commits.
            ImprovementStoreR31.advance(w.ro,(operation,paired)->{try{submit(w,operation,paired);}catch(InterruptedException cancelled){Thread.currentThread().interrupt();throw new java.util.concurrent.CancellationException("R31_IMPROVEMENT_CANCELLED");}});
            return ResearchPoolR27.Outcome.progress(1, (long) loop.generation * 10 + loop.step);
        }
    }
    // Freeze the existing rejected-input archive as primary-key writes for grouped publication.
    // The sole writer checks the same predicate again before changing a policy or its archive.
    private static final String BIRTH_ARCHIVE_R344 =
            "INSERT OR IGNORE INTO r26_evolution(attempt_id,campaign_id,policy_hash,operation,category,structure_hash)";
    private static final String BIRTH_SELECT_R344 = BIRTH_ARCHIVE_R344
            + " SELECT 'R27:REJECTED:'||policy_hash||':'||dataset_hash,'R27_'||?,policy_hash,state_reason,"
            + "'ORIGINAL_INPUT_REJECTION',? FROM r27_policy WHERE policy_hash=? AND ";
    private static final String BIRTH_UPDATE_R344 = "UPDATE r27_policy SET spec_json=?,idea_family=?,birth_generation=?,birth_issue=?,"
            + "dataset_hash=?,state='BORN',state_reason=?,updated_at=? WHERE policy_hash=?";

    private static Map<String,List<String>> rejectedBirthInputsR344(SQLiteDatabase db,List<String> policies,
                                                                   String predicate,String dataset) {
        Map<String,List<String>> result=new HashMap<>();
        for(int offset=0;offset<policies.size();offset+=128) {
            List<String> page=policies.subList(offset,Math.min(offset+128,policies.size()));
            String marks=String.join(",",java.util.Collections.nCopies(page.size(),"?"));
            List<String> binds=new ArrayList<>(page);
            binds.add(dataset);
            // Pin the exact document and any existing rejection receipt.
            // A valid short-input reason alone must not authorize replacing a
            // different formula under the same key. The writer compares these
            // bytes with the read snapshot without parsing or scoring formulas.
            try(Cursor rows=db.rawQuery("SELECT policy_hash,dataset_hash,state_reason,spec_json,"
                    +"(SELECT e.structure_hash FROM r26_evolution e WHERE e.attempt_id="
                    +"'R27:REJECTED:'||r27_policy.policy_hash||':'||r27_policy.dataset_hash)"
                    +" FROM r27_policy WHERE policy_hash IN ("+marks+") AND "+predicate,
                    binds.toArray(new String[0]))) {
                while(rows.moveToNext())result.put(rows.getString(0),java.util.Arrays.asList(
                        rows.getString(1),rows.getString(2),rows.getString(3),rows.getString(4)));
            }
        }
        return result;
    }

    /** The page writes and the publish turn share an admitted payload. A caller
     * cannot substitute an operation, id or batch after verification. The live
     * source is opened again by publication() immediately before the final write. */
    static final class StagedEvolutionR24 {
        private final ResearchPoolR27.Worker worker;
        private final EvolutionPublicationStoreR31.Prepared prepared;
        private final SubmissionSourceR24 source;
        private final int step;
        private StagedEvolutionR24(ResearchPoolR27.Worker w,EvolutionPublicationStoreR31.Prepared publication,
                                   int stepBefore,SubmissionSourceR24 staging){
            worker=w;prepared=publication;step=stepBefore;source=staging;
        }
        ResearchWriteQueueR27.Batch publish()throws InterruptedException{
            ResearchWriteQueueR27.Batch batch=prepared.publicationBatch();
            submit(worker,"EVOLUTION_STEP_"+EvolutionLoopR27.STEPS[step],batch,false,prepared.id,
                    null,source.publication(worker.ro,RuntimeCoordinatorR26.currentClaimR30()),-1);
            return batch;
        }
    }

    static StagedEvolutionR24 stageEvolutionR24(ResearchPoolR27.Worker w,
            EvolutionPublicationStoreR31.Prepared publication,int stepBefore)throws InterruptedException{
        if(stepBefore<1||stepBefore>=EvolutionLoopR27.STEPS.length)
            throw new IllegalArgumentException("R24_EVOLUTION_STEP_RANGE");
        SubmissionSourceR24 group=SubmissionSourceR24.forGroup(w.ro,RuntimeCoordinatorR26.currentClaimR30(),publication,stepBefore);
        int publicationSlice=0;
        for(ResearchWriteQueueR27.Batch stage:publication.stagingBatches()){
            submit(w,"EVOLUTION_STAGING_"+stepBefore+"_"+publicationSlice,stage,false,
                    publication.id+"|slice="+publicationSlice,null,group,publicationSlice);
            publicationSlice++;
            CooperativeContinuationR26.poll();
        }
        publication.verifyPrepared(w.ro);
        return new StagedEvolutionR24(w,publication,stepBefore,group);
    }

    static EvolutionPublicationStoreR31.Prepared prepareEvolutionPublicationR344(SQLiteDatabase read,StoreR27.EvolutionSink sink,
            RuntimeCoordinatorR26.Claim claim,String source,EvolutionPublicationStoreR31.CursorState expected) {
        return sink.preparePublicationR31(read,claim,source,expected);
    }

    // Prepare a detached program. Retrying the real publisher and testing a
    // rollback must not modify the original sink's operators or append guards.
    static ResearchWriteQueueR27.Batch prepareBirthWritesR24(SQLiteDatabase read,StoreR27.EvolutionSink sink){
        ResearchWriteQueueR27.Batch copy=new ResearchWriteQueueR27.Batch();
        copy.before=sink.batch.before;copy.after=sink.batch.after;copy.grantRowsR35=sink.batch.grantRowsR35;
        if (read.inTransaction()) throw new IllegalStateException("R31_EVOLUTION_PREPARE_OUTSIDE_TRANSACTION");
        List<ResearchWriteQueueR27.Op> ops=sink.batch.ops;
        List<String> policies=new ArrayList<>();
        String predicate=null,dataset=null;
        for(int i=0;i<ops.size();i++) {
            if((i&31)==0)CooperativeContinuationR26.poll();
            ResearchWriteQueueR27.Op archive=ops.get(i);
            if(!archive.sql.startsWith(BIRTH_SELECT_R344)) continue;
            String where=archive.sql.substring(BIRTH_SELECT_R344.length());
            ResearchWriteQueueR27.Op update=i+1<ops.size()?ops.get(i+1):null;
            if(archive.args.length!=4 || update==null || !update.sql.equals(BIRTH_UPDATE_R344+" AND "+where)
                    || update.args.length!=9 || !archive.args[2].equals(update.args[7]) || !archive.args[3].equals(update.args[4])
                    || !archive.args[3].equals(update.args[8]) || (predicate!=null && (!where.equals(predicate)||!dataset.equals(archive.args[3]))))
                throw new IllegalStateException("R344_BIRTH_ARCHIVE_INPUT_MISMATCH");
            policies.add((String)archive.args[2]);
            dataset=(String)archive.args[3];
            predicate=where;
        }
        if(!policies.isEmpty()) {
            final String where=predicate,input=dataset;
            Map<String,List<String>> rejected=rejectedBirthInputsR344(read,policies,where,input);
            List<ResearchWriteQueueR27.Op> prepared=new ArrayList<>(ops.size());
            java.util.Set<String> seen=new java.util.HashSet<>();
            for(int i=0;i<ops.size();i++) {
                if((i&31)==0)CooperativeContinuationR26.poll();
                ResearchWriteQueueR27.Op op=ops.get(i);
                if(!op.sql.startsWith(BIRTH_SELECT_R344)) { prepared.add(op); continue; }
                ResearchWriteQueueR27.Op update=ops.get(++i);
                String policy=(String)op.args[2];
                List<String> original=rejected.get(policy);
                if(original==null || !seen.add(policy)) continue;
                RejectedInputR24.verifyOriginal(policy,(String)op.args[1],original.get(2),original.get(3));
                prepared.add(new ResearchWriteQueueR27.Op(BIRTH_ARCHIVE_R344+" VALUES(?,?,?,?,?,?)",
                        "R27:REJECTED:"+policy+":"+original.get(0),"R27_"+op.args[0],policy,original.get(1),
                        "ORIGINAL_INPUT_REJECTION",op.args[1]));
                prepared.add(new ResearchWriteQueueR27.Op(BIRTH_UPDATE_R344,java.util.Arrays.copyOf(update.args,8)));
            }
            copy.ops.addAll(prepared);
            // Check the prepared rejection set before any first-birth probes.
            // A late row triggers the existing fresh-input retry, with no claim
            // of absence and no observations from the now obsolete attempt.
            final DatabaseCoordinator.WriteCallable<Integer> originalGuard=copy.before;
            copy.before=db->{
                if(!rejected.equals(rejectedBirthInputsR344(db,policies,where,input)))throw new ResearchStoreR30R1.StaleResearch();
                if(originalGuard==null)return 0;
                Integer result=originalGuard.call(db);
                return result==null||result<0?-1:0;
            };
        }else copy.ops.addAll(ops);
        return copy;
    }

    FrozenConfirmationR30.Result confirmFrozen(ResearchPoolR27.Worker w, EvolutionLoopR27 loop, FrozenConfirmationR30.Task task) throws Exception {
        FrozenConfirmationR30.Result saved = FrozenConfirmationStoreR30.result(w.ro,task.key);
        if (saved != null) return saved;
        FrozenConfirmationStoreR30.Writer writer = (op,batch) -> {
            try { submit(w,op,batch); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException("R30_CONFIRM_WRITE_INTERRUPTED",e); }
        };
        FrozenConfirmationR30.Result result;
        try {
            EvalContextR27 context = task.datasetHash.equals(loop.context().data.datasetHash) ? loop.context() : FrozenConfirmationStoreR30.context(w.ro,task);
            result = FrozenConfirmationR30.evaluate(task,context,loop.ledger(),FrozenConfirmationStoreR30.evidence(w.ro,writer));
        }
        catch (IllegalStateException failure) {
            String reason = String.valueOf(failure.getMessage());
            boolean consumed = false;
            for (Throwable t = failure; t != null && t.getCause() != t; t = t.getCause())
                if (String.valueOf(t.getMessage()).contains(HoldoutLedgerR27.CONFIRM_REUSED) || "R30_CONFIRM_BUDGET_EXHAUSTED".equals(t.getMessage()) ||
                        String.valueOf(t.getMessage()).startsWith("R30_CONFIRM_DATASET_") || "R30_CONFIRM_TRACE_CORRUPT".equals(t.getMessage()) || "R30_CONFIRM_INVALID_CACHED_EVIDENCE".equals(t.getMessage())) consumed = true;
            if (!consumed) throw failure;
            // Process death after a reservation but before durable outcomes is missing evidence, never permission
            // to look again. The independently frozen FUTURE experiment remains separate from this history test.
            result = FrozenConfirmationR30.unavailable(task,reason);
        }
        ResearchWriteQueueR27.Batch batch = new ResearchWriteQueueR27.Batch();
        FrozenConfirmationStoreR30.complete(batch,task,result);
        FrozenConfirmationStoreR30.generationReport(batch,w.ro,task.generation,task,result);
        submit(w,"CONFIRM_RESULT",batch); return result;
    }
    void registerConfirmed(ResearchPoolR27.Worker w, int cap) throws Exception {
        if(operatorAbi==null||!registrationSourceReady(w.ro))return;
        AtomPublicationR30 publication=atomPublicationR30;
        serveRegistrationR24(w.ro,cap,publication==null?null:publication.model,this::semanticAbi,
                (op,batch)->{if(w.cancelled())throw new java.util.concurrent.CancellationException();
                             submit(w,op,batch);});
    }

    interface RegistrationWriterR24 {
        void commit(String operation,ResearchWriteQueueR27.Batch batch)throws Exception;
    }

    static void serveRegistrationR24(SQLiteDatabase ro,int cap,ModelSurfaceProviderR30.FrozenModelRef model,
                                     java.util.function.Function<PolicySpecR27,String> semantic,
                                     RegistrationWriterR24 writer)throws Exception {
        String dependency=ConfirmationQueueR24.dependency(model);
        for(int visited=0;visited<ConfirmationQueueR24.PAGE;visited++){
            FrozenConfirmationR30.Task task;
            try{task=ConfirmationQueueR24.next(ro,System.currentTimeMillis(),dependency);}
            catch(FrozenConfirmationStoreR30.InvalidPacket invalid){
                writer.commit("CONFIRM_REGISTRATION_SOURCE_CHANGED",
                        ConfirmationQueueR24.block(invalid.key,invalid.original,"BLOCKED_PACKET_CHANGED"));
                continue;
            }
            if(task==null)return;
            if(!FrozenConfirmationR30.currentSemantics().equals(task.researchSemanticHash)){
                writer.commit("CONFIRM_REGISTRATION_SOURCE_CHANGED",
                        ConfirmationQueueR24.block(task.key,task.json(),"BLOCKED_SOURCE_CHANGED"));
                continue;
            }
            PolicySpecR27 spec=task.champion.spec();
            var original=LineageDecisionR24.pinned(ro,task,model);
            if(ControlRegistryR24.needsModel(task)&&original==null){
                writer.commit("CONFIRM_DEPENDENCY_WAIT",ConfirmationQueueR24.defer(task,"",System.currentTimeMillis()));
                continue;
            }
            String abi=semantic.apply(spec);
            if(abi==null||abi.isEmpty())return;
            ControlRegistryR24.Plan controls=ControlOriginR24.requested(task)?
                    new ControlRegistryR24.Plan(ro,task,semantic):null;
            if(controls!=null&&!controls.valid()){
                writer.commit("CONFIRM_REGISTRATION_SOURCE_CHANGED",
                        ConfirmationQueueR24.block(task.key,task.json(),"BLOCKED_CONTROL_SOURCE_UNPROVEN"));
                continue;
            }
            try{
                writer.commit("CONFIRMED_FUTURE_REGISTRATION",FrozenConfirmationStoreR30.register(task,abi,cap,original,controls));
                // A terminal decline frees the head in this same bounded pass.
                // An actual new enrollment is the only event that consumes a slot.
                try(Cursor done=ro.rawQuery("SELECT registration_state FROM r30_frozen_confirm WHERE task_key=?",new String[]{task.key})){
                    if(!done.moveToFirst()||"REGISTERED".equals(done.getString(0))||"PENDING".equals(done.getString(0)))return;
                }
            }catch(IllegalStateException failure){
                boolean waitForModel=false,waitForControl=false;
                for(Throwable t=failure;t!=null&&t.getCause()!=t;t=t.getCause()){
                    String reason=String.valueOf(t.getMessage());
                    if(reason.contains("R30_CONFIRM_WAIT_SLOT")||reason.contains("R24_CONFIRM_WAIT_CLOCK"))return;
                    if(reason.contains("R34_CONFIRM_WAIT_IMMUTABLE_PUBLICATION"))waitForModel=true;
                    if(reason.contains("R24_CONFIRM_WAIT_CONTROL_ORIGINALS"))waitForControl=true;
                }
                if(waitForControl){
                    writer.commit("CONFIRM_DEPENDENCY_WAIT",ConfirmationQueueR24.waitControl(task,System.currentTimeMillis()));
                    continue;
                }
                if(!waitForModel)throw failure;
                writer.commit("CONFIRM_DEPENDENCY_WAIT",
                        ConfirmationQueueR24.defer(task,ConfirmationQueueR24.dependency(original),System.currentTimeMillis()));
            }
        }
    }
    volatile boolean derivedDue;
    final ActiveIngredientsR24 ingredientsR24=new ActiveIngredientsR24();

    // ------------------------------------------------------------------ R27.4 observers (every strategy runs every period)
    /** Best evolved candidates (by H_SELECT score) frozen and settled every period as observers. */
    public static final int OBSERVE_CAP = 24;
    public static final String OBSERVE = "OBSERVE_REPAIR1", OBSERVE_RETIRED = "OBSERVE_REPAIR1_RETIRED";
    public static String observerId(String policyHash) { return StatsR27.sha256(OBSERVE + "|" + policyHash); }

    /** Rank only the exploration segment. The immutable FUTURE queue owns its slots until a terminal
     * qualification result, including while a draw is missing or a conflict is being resolved. */
    static Map<String,EvolutionLoopR27.Member> explorationR30(List<EvolutionLoopR27.Member> ranked, Map<String,String> confirmation) {
        Map<String,EvolutionLoopR27.Member> keep = new LinkedHashMap<>();
        var seats=new ObserverTrajectoryR24.Seats(confirmation,0,0);
        for (EvolutionLoopR27.Member m : ranked) {
            if (seats.full()) break;
            String id=observerId(m.hash());
            if (seats.take(id,m.hash(),m.tau,m.selectActionsR24)) keep.put(id,m);
        }
        return keep;
    }

    /** Freeze rank/formulas outside the writer. Only source validation and bounded SQL publish inside it. */
    void refreshObservers(ResearchPoolR27.Worker w, EvolutionLoopR27 loop) throws Exception {
        RuntimeCoordinatorR26.Claim claim=RuntimeCoordinatorR26.currentClaimR30();
        if(claim==null)throw new ObserverPublicationStoreR31.Dependency("R31_OBSERVER_TASK_CLAIM_REQUIRED");
        try(ObserverPublicationStoreR31.FrozenInput input=ObserverPublicationStoreR31.freeze(loop,claim,w::cancelled)){
            for(;;){
                if(w.cancelled())throw new InterruptedException("R27_CANCELLED");
                if(input.completedStep==6&&!ObserverPublicationStoreR31.firstObservation(w.ro,loop,
                        EvolutionPublicationStoreR31.CursorState.capture(w.ro,LOOP)))return;
                try(ObserverPublicationStoreR31.Prepared prepared=ObserverPublicationStoreR31.prepare(w.ro,input,RuntimeCoordinatorR26.currentClaimR30(),w::cancelled)){
                    try{submit(w,"OBSERVERS",prepared.batch,false,prepared.inputSnapshot);return;}
                    catch(RuntimeException changed){
                        FailureDispositionR31.Decision disposition=FailureDispositionR31.classify(changed);
                        boolean rosterChanged=false;
                        java.util.Set<Throwable> seen=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Throwable,Boolean>());
                        for(Throwable cause=changed;cause!=null&&seen.size()<16&&seen.add(cause);cause=cause.getCause())if(cause instanceof ObserverPublicationStoreR31.RosterChanged)rosterChanged=true;
                        if(!rosterChanged||disposition.requiresCommitResolution||disposition.alreadyCommitted)throw changed;
                    }
                }
                // A new registration/retirement is a new readonly roster prepare, not a fault or new experiment.
                if(!CooperativeContinuationR26.installed())throw new ObserverPublicationStoreR31.Dependency("R31_OBSERVER_ROSTER_RETRY_REQUIRES_CONTINUATION");
                CooperativeContinuationR26.yieldPreparedWrite();
            }
        }
    }

    EvolutionLoopR27 restoreOrCreate(ResearchPoolR27.Worker w) {
        CooperativeContinuationR26.poll();
        FamilyLoadR24.obtain(true);
        CooperativeContinuationR26.poll();
        EvolutionLoopR27.Config cfg = new EvolutionLoopR27.Config(); cfg.seed = System.currentTimeMillis();
        String stored=null,dataset=null;
        boolean found;
        try (Cursor c = w.ro.rawQuery("SELECT snapshot,dataset_hash FROM r27_evolution_cursor WHERE loop IN (?,?) ORDER BY CASE loop WHEN ? THEN 0 ELSE 1 END LIMIT 1", new String[] {LOOP,"MAIN",LOOP})) {
            found=c.moveToFirst();
            if(found){stored=c.getString(0);dataset=c.getString(1);}
        }
        if(found){
                final String originalSnapshot=EvolutionPublicationStoreR31.resolveSnapshot(w.ro,stored);
                CooperativeContinuationR26.poll();
                try { return EvolutionLoopR27.restore(originalSnapshot, cfg, evoCache, null, System::currentTimeMillis); }
                catch (RuntimeException mismatch) {
                    if(!evoCache.data.datasetHash.equals(dataset)){
                        EvolutionLoopR27 recovered=RepairCompatibilityR30R1.restoreBoundary(originalSnapshot,cfg,evoCache,null,System::currentTimeMillis);
                        recoveredLegacyCursor=originalSnapshot;return recovered;
                    }
                    throw mismatch; // A damaged cursor must not silently discard the exposure ledger or models.
                }
        }
        EvolutionLoopR27 l = new EvolutionLoopR27(cfg, evoCache, null, System::currentTimeMillis);
        try (Cursor c = w.ro.rawQuery("SELECT max(generation)+1 FROM r27_generation WHERE loop=?", new String[] {LOOP})) { if (c.moveToFirst() && !c.isNull(0)) l.generation = c.getInt(0); }
        return l;
    }

    Map<String, Double> leafWeights() { synchronized (atomStates) { return AtomScoreR27.leafWeights(new HashMap<>(atomStates)); } }

    String semanticAbi(PolicySpecR27 s) {
        Map<String,String> abi=operatorAbi;
        if(abi==null||!abi.keySet().containsAll(SemanticAbiR27.operators(s)))return "";
        return SemanticAbiR27.policyAbi(s,abi);
    }

    // ------------------------------------------------------------------ r27-live (R27-008/032/040/041/042)
    final LiveOpeningR24 openingR24=new LiveOpeningR24();
    final class LiveTask implements ResearchPoolR27.Task {
        public String id() { return "r27-live"; }
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w) throws Exception {
            String latest = latestIssue(w.ro); if (latest == null) return ResearchPoolR27.Outcome.idle("WAITING_DRAWS", 0, 0);
            long latestOrd = TargetIssueResolver.sequenceOrdinalSU1(latest), deadline = latestOpen(w.ro) + 60_000L;
            w.writes().setNextDeadline(deadline);
            // Close T before selecting for T+1. Each owner still uses its
            // own fenced, bounded pages. A missing receipt is a wait, never
            // permission to shorten the calendar or backfill a first freeze.
            long units=LiveShadowsR27.settle(RuntimeR27.this,w,latestOrd);
            units+=LiveShadowsR27.qualify(RuntimeR27.this,w,latestOrd);
            if(!LiveShadowsR27.sameDrawHead(w.ro,latest,deadline))return ResearchPoolR27.Outcome.idle("DRAW_HEAD_CHANGED",latestOrd,latestOrd);
            units+=CalibrationCarryR24.advance(w.ro,latestOrd,deadline,(op,batch)->{
                submit(w,op,batch);return true;
            });
            units+=LiveShadowsR27.certify(RuntimeR27.this,w,latestOrd,deadline);
            units+=LiveShadowsR27.freeze(RuntimeR27.this,w,latest,latestOrd,deadline);
            // The callback only posts a wakeup. It never transfers a selection or a grant.
            openingR24.returned(latestOrd+1);
            units+=LiveShadowsR27.freeze(RuntimeR27.this, w, latest, latestOrd, deadline, LiveShadowsR27.OBSERVE_STATES, false);
            try{units+=QualificationGapRepairR30R1.step(w.ro,(operation,batch)->{submit(w,operation,batch);return true;});}catch(RuntimeException sourceFailure){QualificationGapRepairR30R1.observeFailure(sourceFailure);}
            ensureControls(w);
            // Last, observer only. No impact on a decision already frozen by the original path.
            if(!w.cancelled() && System.currentTimeMillis()<deadline-LiveShadowsR27.FREEZE_MARGIN_MS)
                units+=LiveShadowsR27.freeze(RuntimeR27.this,w,latest,latestOrd,deadline,LiveShadowsR27.PAIR_STATES,false);
            // Separate endpoints and denominators, after every existing formal
            // and shadow consumer. Never a second decision or a wager.
            units+=OnlineStructureR24.run(w,latest,latestOrd,deadline);
            if(!w.cancelled()&&System.currentTimeMillis()<deadline-LiveShadowsR27.FREEZE_MARGIN_MS){
                units+=LiveShadowsR27.freeze(RuntimeR27.this,w,latest,latestOrd,deadline,LineageObserverR24.STATES,false);
            }
            // A model may become publishable long after generation close. Service
            // the very same queue after the live obligations, including on restart.
            if(!w.cancelled() && System.currentTimeMillis()<deadline-LiveShadowsR27.FREEZE_MARGIN_MS){
                EvolutionLoopR27 owner=evo;
                registerConfirmed(w,owner==null?new EvolutionLoopR27.Config().liveCap:owner.cfg.liveCap);
            }
            // A completed generation must not strand its fixed endpoint.
            // Only one observer action, after all real-time obligations.
            if(!w.cancelled()&&!ResearchWriteQueueR27.p0Writing()&&
                    System.currentTimeMillis()<deadline-2*LiveShadowsR27.FREEZE_MARGIN_MS&&
                    latest.equals(latestIssue(w.ro))&&LineageObserverR24.advance(w.ro,(op,batch)->{
                try{submit(w,op,batch);}
                catch(InterruptedException cancelled){
                    Thread.currentThread().interrupt();
                    throw new java.util.concurrent.CancellationException("R24_LINEAGE_CANCELLED");
                }
            }))units++;
            // Spare worker time only. Don't turn speculative computation
            // into a progress receipt or delay a freeze, write or renewal.
            if(liveData!=null&&liveData.ordinals[liveData.size()-1]==latestOrd){
                long startNanos=System.nanoTime();
                warmMatrices.stage(Long.MAX_VALUE,()->w.cancelled()||ResearchWriteQueueR27.p0Writing()
                        ||System.nanoTime()-startNanos>=650_000_000L
                        ||System.currentTimeMillis()>=deadline-2*LiveShadowsR27.FREEZE_MARGIN_MS);
            }
            return units > 0 ? ResearchPoolR27.Outcome.progress(units, latestOrd) : ResearchPoolR27.Outcome.idle("NO_NEW_EVENT", latestOrd, latestOrd);
        }
    }

    static boolean registrationSourceReady(SQLiteDatabase db){
        long head=latestOpen(db),now=System.currentTimeMillis();
        return head>0&&head<=now&&now-head<120_000L;
    }

    /** Keeps one I00 and one shuffled-label control frozen every period next to the shadows (same-period negative controls). */
    void ensureControls(ResearchPoolR27.Worker w) throws Exception {
        EvolutionLoopR27 l = evo; if(l==null||!registrationSourceReady(w.ro))return;
        Object[][] controls = {{"CONTROL_I00", l.i00Champion, l.i00Tau}, {"CONTROL_NULL", l.nullEvolution.champion, l.nullEvolution.championTau}};
        for (Object[] c : controls) {
            final PolicySpecR27 spec = (PolicySpecR27) c[1]; if (spec == null) continue; final String status = (String) c[0];
            boolean have; try (Cursor x = w.ro.rawQuery("SELECT 1 FROM r27_live_shadow WHERE status=?", new String[] {status})) { have = x.moveToFirst(); }
            if (have) continue;
            final double tau = (Double) c[2];String previousId=StatsR27.sha256(status+"|"+spec.policyHash());String previousStatus=QualificationGapRepairR30R1.text(w.ro,"SELECT status FROM r27_live_shadow WHERE policy_hash=?",previousId);
            final String id=LateSegmentR24.closed(previousStatus)?StatsR27.sha256(status+"|"+spec.policyHash()+"|R30_REPAIR_NEW_FUTURE_SEGMENT|"+latestIssue(w.ro)):previousId;
            ResearchWriteQueueR27.Batch b = new ResearchWriteQueueR27.Batch();
            b.guardBefore(db -> {
                try(Cursor locked=db.rawQuery("SELECT 1 FROM r27_live_shadow WHERE policy_hash=? OR status=? LIMIT 1",new String[]{id,status})){
                    if(locked.moveToFirst())return 0;
                }
                StoreR27.insertShadow(db, spec, tau, status + ":same-period negative control", semanticAbi(spec), id, spec.policyHash());
                db.execSQL("UPDATE r27_live_shadow SET status=? WHERE policy_hash=?", new Object[] {status, id}); db.execSQL("UPDATE r27_eprocess SET state='CONTROL_NOT_ELIGIBLE' WHERE policy_hash=?", new Object[] {id}); return 0; });
            submit(w, "LIVE_CONTROL", b);
        }
    }

    /** Live dataset + placeholder for the next target (family streams continue from the previous cache). */
    FeatureCacheR27 liveCacheWithPlaceholder(ResearchPoolR27.Worker w, long latestOrd,
                                             long sourceRevision, long sourceSchema) {
        // Read the bounded source snapshot before reusing a stream: a backfill or correction can change
        // an older row without adding a new head. Incremental numerical state is reused only for an exact prefix.
        ReplayDatasetR27 fresh = StoreR27.loadDataset(w.ro, DATASET_ROWS);
        if (fresh.size() == 0 || fresh.rejectedRows!=0 || fresh.ordinals[fresh.size() - 1] != latestOrd) return null;
        int head=fresh.size()-1;
        if(!fresh.recordedDrawKnownByR341(head,System.currentTimeMillis())
                ||sourceRevision!=SchemaR27.liveSourceRevision(w.ro)
                ||sourceSchema!=SchemaR27.liveSourceSchemaVersion(w.ro))return null;
        final String abi=operatorAbiHash;
        final String sourceKey=abi+"|"+sourceSchema+"|";
        final String preparedKey=sourceKey+sourceRevision+"|"+fresh.datasetHash+"|"+latestOrd;
        final ReplayDatasetR27 previousData;final FeatureCacheR27 previousCache;
        final String previousKey;
        synchronized(this){
            previousData=liveData;previousCache=liveCache;previousKey=liveCacheKeyR30;
            if(previousCache!=null&&preparedKey.equals(previousKey)&&java.util.Objects.equals(abi,operatorAbiHash))
                return previousCache;
        }
        long comparedAt=System.nanoTime();
        int offset=-1;
        if(previousData!=null && previousKey.startsWith(sourceKey) && fresh.ordinals[fresh.size()-1]>previousData.ordinals[previousData.size()-1]){
            offset=java.util.Arrays.binarySearch(previousData.ordinals,fresh.ordinals[0]);
            if(offset>=0 && !matchesLiveOverlapR344(previousData,fresh,offset))offset=-1;
        }
        boolean prefix=offset==0;
        if (previousData != null && !prefix) {
            FeatureCacheR27.REBUILDS_R30.incrementAndGet();
            if (FeatureCacheR27.REBUILD_EVENTS_R30.size() < 256)
                FeatureCacheR27.REBUILD_EVENTS_R30.add(new Object[] {-1, latestOrd, "LIVE_SOURCE_PREFIX_CHANGED", System.currentTimeMillis()});
        }
        ReplayDatasetR27 withSlot = fresh.append(new ReplayDatasetR27.Row("PLACEHOLDER", latestOrd + 1, new int[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10}));
        FeatureCacheR27 c = featureCacheR31(withSlot,64);
        try{
            if(prefix&&previousCache!=null&&previousData.size()>0
                    &&withSlot.causal.feedsNext(previousData.size()-1)==previousCache.data.causal.feedsNext(previousData.size()-1))
                c.extendFromForLiveR31(previousCache);
            if(offset>0 && abi!=null && previousCache!=null)
                c.bindRollingLeavesR344(previousCache,offset,previousData.size()-offset);
            c.recordLiveComparisonR344(offset,System.nanoTime()-comparedAt);
            if(sourceRevision!=SchemaR27.liveSourceRevision(w.ro)
                    ||sourceSchema!=SchemaR27.liveSourceSchemaVersion(w.ro)){
                c.close();return null;
            }
            synchronized(this){
                if(liveData!=previousData||liveCache!=previousCache||!java.util.Objects.equals(abi,operatorAbiHash))
                    throw new java.util.concurrent.CancellationException("R31_STALE_LIVE_CACHE_PREPARATION");
                warmMatrices.bind(fresh,c,abi==null?null:sourceKey);
                liveData=fresh;liveCacheKeyR30=preparedKey;liveCache=c;
            }
        }catch(RuntimeException|Error failed){c.close();throw failed;}
        // r27-live's synchronous prior freeze is finished before it asks for this next cache.
        if(previousCache!=null)previousCache.close();
        return c;
    }

    private static boolean matchesLiveOverlapR344(ReplayDatasetR27 previous,ReplayDatasetR27 fresh,int offset) {
        int count=previous.size()-offset;
        if(count>=fresh.size())return false;
        for(int row=0;row<count;row++){
            int old=row+offset;
            if(previous.ordinals[old]!=fresh.ordinals[row] || !previous.issues[old].equals(fresh.issues[row])
                    || !java.util.Arrays.equals(previous.draws[old],fresh.draws[row])
                    || previous.openTimeR31[old]!=fresh.openTimeR31[row] || previous.knownAtR31[old]!=fresh.knownAtR31[row]
                    || previous.provenanceRecordedR31[old]!=fresh.provenanceRecordedR31[row]
                    || !previous.readerAbiR31[old].equals(fresh.readerAbiR31[row])
                    || !previous.knowledgeScopeR31[old].equals(fresh.knowledgeScopeR31[row]))return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ r27-abi (R27-010/011/012)
    final class AbiTask implements ResearchPoolR27.Task {
        public String id() { return "r27-abi"; }
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w) throws Exception {
            ensureGolden();
            long units = LegacyContinuityR27.step(store, w.ro, golden, operatorAbiHash, w.writes());
            units += recordCacheRebuildsR30(w);
            units += LiveShadowsR27.semanticCheck(RuntimeR27.this, w);
            return units > 0 ? ResearchPoolR27.Outcome.progress(units, units) : ResearchPoolR27.Outcome.idle("NO_NEW_EVENT", 0, 0);
        }
    }
    // B02-C02/C03: an event remains in the producer queue until a durable receipt is observed.
    private static final Object CACHE_REBUILD_DELIVERY_R31=new Object();
    static final int CACHE_REBUILD_ROWS_R31=16,CACHE_REBUILD_BIND_BYTES_R31=8192;
    static final long CACHE_REBUILD_WORKING_BYTES_R31=65536;
    private static PreparedCacheRebuildsR31 pendingCacheRebuildsR31;
    private static boolean cacheRebuildInFlightR31;
    private static long cacheRebuildCommittedR31,cacheRebuildRetriesR31;
    private static final class CacheRebuildDependencyR31 extends IllegalStateException implements FailureDispositionR31.ClassifiedFailure {
        CacheRebuildDependencyR31(String reason){super(reason);}
        public String failureCategory(){return "DEPENDENCY";}public String operation(){return "R27_CACHE_REBUILD";}
        public String phase(){return "PREPARE";}public String commitOutcomeName(){return "NOT_SUBMITTED";}
    }
    private static final class PreparedCacheRebuildsR31 {
        final List<Object[]> originals,rows;
        final MemoryBudgetR31.Lease lease;
        final String inputHash,commitKey;
        PreparedCacheRebuildsR31(List<Object[]> originals,List<Object[]> rows,MemoryBudgetR31.Lease lease){
            this.originals=java.util.Collections.unmodifiableList(originals);this.rows=java.util.Collections.unmodifiableList(rows);this.lease=lease;
            // A nonce distinguishes two genuine events with identical values. Owner/fence are audit only.
            inputHash=HashingSU1.text("CACHE_REBUILD_INPUT_V1|"+java.util.UUID.randomUUID()+"|"+cacheRebuildHashR31(rows));
            commitKey=HashingSU1.text("r27-abi|CACHE_REBUILD|"+inputHash+"|R31_CACHE_REBUILD_EVENTS_V1");
        }
        ResearchWriteQueueR27.ImmutableBatch batch(RuntimeCoordinatorR26.Claim claim){
            ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
            b.guardBefore(db->{requireCacheRebuildSchemaR31(db);RuntimeCoordinatorR26.requireFence(db,claim);return 0;});
            for(Object[] row:rows)b.add("INSERT INTO r30_cache_rebuild(family_index,through_ordinal,reason,recorded_at) VALUES(?,?,?,?)",row);
            return b.prepareR31("CACHE_REBUILD",commitKey,"r27-abi",claim.owner,claim.fence,inputHash,0,"R31_CACHE_REBUILD_EVENTS_V1");
        }
    }
    private static void requireCacheRebuildSchemaR31(SQLiteDatabase db){
        DatabaseCoordinator.requireSchemaObjectsR31(db,"R27_CACHE_REBUILD",new String[][]{
            {"r30_cache_rebuild","id,family_index,through_ordinal,reason,recorded_at"},
            {"r31_commit_receipt","commit_key,payload_hash,operation,task_id,owner_epoch,fence,input_snapshot,chunk_seq,operator_version,committed_at"}},new String[0][]);
    }
    private static long cacheRebuildUtf8BytesR31(String value){
        long n=0;for(int i=0;i<value.length();i++){char c=value.charAt(i);if(c<128)n++;else if(c<2048)n+=2;else if(Character.isHighSurrogate(c)&&i+1<value.length()&&Character.isLowSurrogate(value.charAt(i+1))){n+=4;i++;}else n+=3;if(n>CACHE_REBUILD_BIND_BYTES_R31)return n;}return n;
    }
    private static String cacheRebuildHashR31(List<Object[]> rows){
        try{java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
            java.io.DataOutputStream out=new java.io.DataOutputStream(new java.security.DigestOutputStream(new java.io.OutputStream(){public void write(int b){}},digest));
            out.writeInt(rows.size());for(Object[] row:rows){out.writeInt((Integer)row[0]);out.writeLong((Long)row[1]);byte[] text=((String)row[2]).getBytes(java.nio.charset.StandardCharsets.UTF_8);out.writeInt(text.length);out.write(text);out.writeLong((Long)row[3]);}out.close();
            StringBuilder hex=new StringBuilder(64);for(byte b:digest.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return hex.toString();
        }catch(java.io.IOException|java.security.NoSuchAlgorithmException unavailable){throw new IllegalStateException("R31_CACHE_REBUILD_IDENTITY",unavailable);}
    }
    private static PreparedCacheRebuildsR31 prepareCacheRebuildsR31(){
        if(FeatureCacheR27.REBUILD_EVENTS_R30.peek()==null)return null;
        MemoryBudgetR31.Admission admission=MemoryBudgetR31.processBudget().tryAcquire("r31-cache-rebuild-prepared",MemoryBudgetR31.Kind.QUEUED,CACHE_REBUILD_WORKING_BYTES_R31,()->false);
        if(!admission.acquired())throw new MemoryBudgetR31.CapacityWait(admission.reason);
        boolean retained=false;
        try{
            List<Object[]> originals=new ArrayList<>(CACHE_REBUILD_ROWS_R31),rows=new ArrayList<>(CACHE_REBUILD_ROWS_R31);long bytes=0;
            for(Object[] original:FeatureCacheR27.REBUILD_EVENTS_R30){
                if(rows.size()==CACHE_REBUILD_ROWS_R31)break;
                if(original==null||original.length!=4||!(original[0] instanceof Integer)||!(original[1] instanceof Long)||!(original[2] instanceof String)||!(original[3] instanceof Long))throw new IllegalStateException("R31_CACHE_REBUILD_EVENT_INTEGRITY");
                long next=24+cacheRebuildUtf8BytesR31((String)original[2]);
                if(next>CACHE_REBUILD_BIND_BYTES_R31){if(rows.isEmpty())throw new CacheRebuildDependencyR31("R31_DEPENDENCY_CACHE_REBUILD_EVENT_EXCEEDS_BYTE_BUDGET");break;}
                if(bytes+next>CACHE_REBUILD_BIND_BYTES_R31)break;
                originals.add(original);rows.add(new Object[]{original[0],original[1],original[2],original[3]});bytes+=next;
            }
            if(rows.isEmpty())return null;
            PreparedCacheRebuildsR31 prepared=new PreparedCacheRebuildsR31(originals,rows,admission.lease);retained=true;return prepared;
        }finally{if(!retained)admission.lease.close();}
    }
    /** One finite attempt per ABI slice. Cancellation, rollback and UNKNOWN retain the same input/key.
     * Uncommitted diagnostic events are process-local; this is not a crash-durable training outbox. */
    static long recordCacheRebuildsR30(ResearchPoolR27.Worker w) throws Exception {
        RuntimeCoordinatorR26.Claim claim=RuntimeCoordinatorR26.currentClaimR30();
        if(claim==null||!"r27-abi".equals(claim.task))throw new CacheRebuildDependencyR31("R31_DEPENDENCY_CACHE_REBUILD_CLAIM_REQUIRED");
        synchronized(CACHE_REBUILD_DELIVERY_R31){if(pendingCacheRebuildsR31==null&&FeatureCacheR27.REBUILD_EVENTS_R30.peek()==null)return 0;}
        if(w.cancelled())throw new InterruptedException("R27_CANCELLED");
        requireCacheRebuildSchemaR31(w.ro);RuntimeCoordinatorR26.requireFence(w.ro,claim);
        PreparedCacheRebuildsR31 prepared;
        synchronized(CACHE_REBUILD_DELIVERY_R31){
            if(cacheRebuildInFlightR31)return 0;
            if(pendingCacheRebuildsR31==null)pendingCacheRebuildsR31=prepareCacheRebuildsR31();
            prepared=pendingCacheRebuildsR31;if(prepared==null)return 0;cacheRebuildInFlightR31=true;
        }
        boolean acknowledged=false;
        try{
            if(w.cancelled())throw new InterruptedException("R27_CANCELLED");
            if(!w.writes().submit("CACHE_REBUILD",prepared.batch(claim),w::cancelled))return 0;
            synchronized(CACHE_REBUILD_DELIVERY_R31){
                if(pendingCacheRebuildsR31!=prepared)throw new IllegalStateException("R31_CACHE_REBUILD_ACK_IDENTITY");
                for(Object[] original:prepared.originals)FeatureCacheR27.REBUILD_EVENTS_R30.remove(original);
                pendingCacheRebuildsR31=null;cacheRebuildCommittedR31+=prepared.rows.size();acknowledged=true;
            }
            return prepared.rows.size();
        }finally{
            try{if(acknowledged)prepared.lease.close();}
            finally{synchronized(CACHE_REBUILD_DELIVERY_R31){cacheRebuildInFlightR31=false;if(!acknowledged)cacheRebuildRetriesR31++;}}
        }
    }
    static Map<String,Object> cacheRebuildDeliverySnapshotR31(){
        synchronized(CACHE_REBUILD_DELIVERY_R31){Map<String,Object> out=new LinkedHashMap<>();PreparedCacheRebuildsR31 p=pendingCacheRebuildsR31;
            out.put("queued",FeatureCacheR27.REBUILD_EVENTS_R30.size());out.put("preparedEvents",p==null?0:p.rows.size());out.put("preparedCommitKey",p==null?null:p.commitKey);out.put("inFlight",cacheRebuildInFlightR31);out.put("committedEvents",cacheRebuildCommittedR31);out.put("retainedAttempts",cacheRebuildRetriesR31);out.put("maxEventsPerChunk",CACHE_REBUILD_ROWS_R31);out.put("maxBindBytes",CACHE_REBUILD_BIND_BYTES_R31);out.put("declaredPreparedBytes",p==null?0:p.lease.bytes());out.put("workingEstimate","64KiB_BOUNDED_ROWS_COPY_UTF8_HASH_AND_IMMUTABLE_BATCH_JAVA_ESTIMATE_NOT_MEASURED_HEAP_OR_SQLITE_NATIVE");out.put("durability","PROCESS_LOCAL_UNTIL_SQLITE_RECEIPT; UNCOMMITTED_EVENTS_NOT_PRESERVED_AFTER_PROCESS_DEATH");return java.util.Collections.unmodifiableMap(out);}
    }
    void ensureGolden() throws Exception {
        if (golden != null && operatorAbi != null && operatorAbiHash != null) return;
        final ReplayDatasetR27 prepared;
        try (InputStream in = store.contextForR26().getAssets().open(SemanticAbiR27.GOLDEN_ASSET)) { prepared = SemanticAbiR27.readGolden(in, true); }
        FeatureCacheR27 cache = new FeatureCacheR27(prepared, 64);
        boolean adopted=false;
        try{
            Map<String,String> abi = OperatorGoldenR27.fingerprints(cache);
            String hash = SemanticAbiR27.operatorSetHash(abi);
            store.setState("r27_operator_abi", hash);
            synchronized(this) { goldenCache=cache;operatorAbi=abi;operatorAbiHash=hash;golden=prepared;adopted=true; }
            // Fingerprints above were computed in instance isolation. Only the resulting real operator
            // identity may authorize sharing with other dataset caches.
            for(FeatureCacheR27 existing:new FeatureCacheR27[]{cache,evoCache,pendingCache,liveCache})
                if(existing!=null)existing.bindSharedFeaturesR31(hash);
        }finally{
            if(!adopted)cache.close();
        }
    }

    // ------------------------------------------------------------------ r27-atoms (R27-043/044) and r27-atomnet (R27-033/034/036)
    final class ObservatoryTask implements ResearchPoolR27.Task {public String id(){return "r27-observatory-r1";}public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w)throws Exception{return ResearchObservatoryR30R1.step(RuntimeR27.this,w);}}
    final java.util.concurrent.atomic.AtomicLong qualificationTurnR24=new java.util.concurrent.atomic.AtomicLong();
    final class ResearchStudyTask implements ResearchPoolR27.Task {
        public String id(){return "r27-study-r1";}
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w)throws Exception{return ResearchStudyTaskR30R1.step(RuntimeR27.this,w);}
    }
    final class MatrixProductionTask implements ResearchPoolR27.Task {
        public String id(){return "r27-matrices-r1";}
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w)throws Exception{return MatrixResearchR30R1.step(RuntimeR27.this,w);}
    }

    final class AtomsTask implements ResearchPoolR27.Task {
        public String id() { return "r27-atoms"; }
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w) throws Exception { return AtomWorldR27.atomsStep(RuntimeR27.this, w); }
    }
    final class AtomNetArchiveTask implements ResearchPoolR27.Task {
        public String id() { return "r27-atomnet-archive"; }
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w) throws Exception { return AtomNetSampleArchiveR324.maintenance(w); }
    }
    final class AtomNetTask implements ResearchPoolR27.Task {
        public String id() { return "r27-atomnet"; }
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w) throws Exception { return AtomWorldR27.atomNetStep(RuntimeR27.this, w); }
    }

    // ------------------------------------------------------------------ r27-calibration (R27-037/038)
    final class CalibrationTask implements ResearchPoolR27.Task {
        public String id() { return "r27-calibration"; }
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w) throws Exception { return LiveShadowsR27.calibrate(RuntimeR27.this, w); }
    }

    // ------------------------------------------------------------------ r27-chart-cache (R27-049)
    final class ChartTask implements ResearchPoolR27.Task {
        long lastBuilt;
        public String id() { return "r27-chart-cache"; }
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w) throws Exception {
            if (System.currentTimeMillis() - lastBuilt < 30_000) return ResearchPoolR27.Outcome.idle("NO_NEW_EVENT", 0, 0);
            ResearchWriteQueueR27.Batch b = ChartCacheR27.build(w.ro, RuntimeR27.this);
            long preparedAt=System.currentTimeMillis();ResearchStoreR30R1.appendOwnedProgress(b,ResearchStoreR30R1.calendar(w.ro),new ResearchStoreR30R1.Facts(preparedAt/1000,preparedAt/1000,0L,null,null,HashingSU1.text("CHART_CACHE|"+preparedAt)));
            submit(w, "CHART_CACHE", b, false, "CHART_OBSERVATION|" + preparedAt
                    + "|" + android.os.SystemClock.elapsedRealtime()); lastBuilt = preparedAt;
            return ResearchPoolR27.Outcome.progress(b.ops.size(), lastBuilt / 1000);
        }
    }

    // ------------------------------------------------------------------ r27-legacy-export (R27-019/020)
    final class LegacyExportTask implements ResearchPoolR27.Task {
        public String id() { return "r27-legacy-export"; }
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w) throws Exception {
            return LegacyPolicyExportR27.step(w);
        }
    }

    // ------------------------------------------------------------------ r27-health (R27-006/048)
    final class HealthTask implements ResearchPoolR27.Task {
        private LegacyContinuityR27.InstalledPair installedR35;
        long last, lastSize, lastElapsedR31; boolean assetsCached; final Map<String, Long> fetchFlushed = new HashMap<>();
        NullPipelineSimulationR30 q08;
        public String id() { return "r27-health"; }
        public ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w) throws Exception {
            final long tickElapsed=android.os.SystemClock.elapsedRealtime();
            // Deliver observations before optional maintenance can encounter backlog backpressure.
            WriterHoldFaultsR31.drainOne(store);
            // A bounded slice of new private scratch, independent of the business publication ACK.
            ResearchWriteQueueR27.Batch evolutionCleanup = EvolutionPublicationStoreR31.cleanupSlice(
                    w.ro, LOOP, RuntimeCoordinatorR26.currentClaimR30());
            if (evolutionCleanup != null) {
                String publication = String.valueOf(evolutionCleanup.ops.get(0).args[0]);
                String sliceHash = evolutionCleanup.prepareR31("EVOLUTION_PRIVATE_SCRATCH_CLEANUP",
                        "FINGERPRINT_ONLY", "r27-health", "FINGERPRINT_ONLY", 0, publication,
                        0, "R31_PRIVATE_SCRATCH_SLICE_V1").payloadHash;
                submit(w, "EVOLUTION_PRIVATE_SCRATCH_CLEANUP", evolutionCleanup, false,
                        "NEW_PRIVATE_SCRATCH_ONLY|" + publication + "|slice=" + sliceHash);
            }
            if (lastElapsedR31>0 && tickElapsed>=lastElapsedR31 && tickElapsed-lastElapsedR31<60_000)
                return ResearchPoolR27.Outcome.idle("NO_NEW_EVENT", 0, 0);
            // A low-priority owner samples disk outside every SQLite write transaction.
            // Wall-clock correction must not stop observations for the duration of the jump.
            Map<String,Object> storageObservation=new LinkedHashMap<>();
            try {
                storageObservation.putAll(StorageLedgerR31.sampleIfDue(store.contextForR26().getFilesDir(),
                        "CONTINUOUS_RESEARCH_HEALTH",id(),false));
            } catch(java.io.IOException unavailable) {
                storageObservation.put("status","UNKNOWN_STORAGE_SAMPLE_FAILED");
                storageObservation.put("reason",unavailable.getClass().getSimpleName()+":"+unavailable.getMessage());
                storageObservation.put("regularFileBytes",null);
                storageObservation.put("allocatedBlocksBytes",null);
                storageObservation.put("physicalMeasurementComplete",false);
            }
            MemoryBudgetR31.processBudget().sample();
            pool.diskBudgetR35(storageObservation);
            final Map<String,Object> memoryObservation=MemoryBudgetR31.processBudget().snapshot();
            final long preparedAt=System.currentTimeMillis();w.writes().flush();
            final Map<String,Long> nextFetchFlushed=new HashMap<>(fetchFlushed);
            boolean nextAssetsCached=true;long nextSize=lastSize;
            NullPipelineSimulationR30 nextQ08=q08==null?NullPipelineSimulationStoreR30.load(w.ro,BuildConfig.SOURCE_COMMIT_R26):NullPipelineSimulationR30.restore(q08.snapshot());
            ResearchWriteQueueR27.Batch b = new ResearchWriteQueueR27.Batch();
            long q08Deadline=System.nanoTime()+100_000_000L;
            for(int units=0;units<64&&!nextQ08.complete()&&System.nanoTime()<q08Deadline;units++){
                if(!nextQ08.cheapWorkPending()&&pool.narrow(System.currentTimeMillis()))break;
                nextQ08.step(); // one checkpointable unit, no database writer is held during computation
            }
            NullPipelineSimulationStoreR30.checkpoint(b,nextQ08,preparedAt);
            // The four-program kernel power test and original null pipeline stay
            // intact. This is the independent, resumable full factory experiment.
            FactoryCapabilityStoreR31.advanceIsolated(w.ro,b,BuildConfig.SOURCE_COMMIT_R26,preparedAt,!pool.narrow(System.currentTimeMillis()));
            if (!assetsCached) {
                // R27-053/054: build identity, card registry, source audit and R26→R27 merge status packaged as assets.
                for (String name : new String[] {"build-identity", "r27_cards", "source-audit", "merge-status"}) {
                    String payload;
                    try (InputStream in = store.contextForR26().getAssets().open("r27/" + name + ".json")) {
                        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream(); byte[] chunk = new byte[8192]; int k; while ((k = in.read(chunk)) > 0) buf.write(chunk, 0, k);
                        payload = buf.toString("UTF-8"); JsonR27.parse(payload);
                    } catch (Exception missing) { nextAssetsCached=false; Map<String, Object> m = new LinkedHashMap<>(); m.put("status", "INSUFFICIENT"); m.put("reason", "asset r27/" + name + ".json unavailable: " + missing.getClass().getSimpleName()); payload = JsonR27.write(m); }
                    b.add("INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES('asset',?,?,?)", name, payload, preparedAt);
                }
                Map<String, Object> runtime = new LinkedHashMap<>(); runtime.put("sourceCommit", BuildConfig.SOURCE_COMMIT_R26); runtime.put("versionCode", (long) BuildConfig.VERSION_CODE); runtime.put("versionName", BuildConfig.VERSION_NAME);
                b.add("INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES('asset','runtime-identity',?,?)", JsonR27.write(runtime), preparedAt);
            }
            LegacyContinuityR27.InstalledPair nextInstalled=installedR35;
            if(nextInstalled==null||!nextInstalled.current(w.ro)){
                // Outside the write transaction. A missing pair must be measured
                // again from the installed files, never restored from cached counts.
                nextInstalled=LegacyContinuityR27.InstalledPair.append(b,preparedAt,
                        BaselineIdentityR29.describe(store.contextForR26()),
                        LegacyContinuityR27.preservation(store.contextForR26()));
            }
            // R27-048: fetch write-rejection causes since process start (absolute counts per process; delta-added).
            for (Map.Entry<String, long[]> e : com.ethk3.novaonepro.FetchLedgerR925.rejectCountsR27().entrySet()) {
                long prev = nextFetchFlushed.getOrDefault(e.getKey(), 0L), delta = e.getValue()[0] - prev;
                if (delta <= 0) continue;
                b.add("INSERT OR IGNORE INTO r27_fetch_reject(reason,count,last_issue,last_at) VALUES(?,0,NULL,?)", e.getKey(), e.getValue()[1]);
                b.add("UPDATE r27_fetch_reject SET count=count+?,last_at=? WHERE reason=?", delta, e.getValue()[1], e.getKey());
                nextFetchFlushed.put(e.getKey(), e.getValue()[0]);
            }
            // R27-047: database size and the largest tables (measurement every hour). Archival of old-chain tables is
            // gated on the legacy switch being off after the observation period; history stays queryable.
            if (preparedAt - lastSize > 3_600_000L) { nextSize = preparedAt; b.add("INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES('retention','db_size',?,?)", JsonR27.write(dbSize(w.ro)), preparedAt); }
            // wait_since bookkeeping for alarms is maintained by receipts; here we only stamp alarms for the report.
            List<WaitKindR27.Health> h = health(w.ro, preparedAt); int stuck = 0, never = 0;
            for (WaitKindR27.Health x : h) { if (x.stuck) stuck++; if (x.neverRun) never++; }
            Map<String, Object> m = new LinkedHashMap<>(); m.put("stuck", (long) stuck); m.put("neverRun", (long) never); m.put("checkedAt", preparedAt);
            m.put("workerLimit", (long) pool.workerLimit()); m.put("thermalReason", pool.thermalReason());
            m.put("storageObservationR31",storageObservation);
            m.put("memoryObservationR31",memoryObservation);
            Map<String,Object> caches=new LinkedHashMap<>();
            if(evoCache!=null)caches.put("evolution",evoCache.memorySnapshotR31());
            if(pendingCache!=null)caches.put("pending",pendingCache.memorySnapshotR31());
            if(liveCache!=null)caches.put("live",liveCache.memorySnapshotR31());
            caches.put("liveMatrixWindow",warmMatrices.snapshot());
            m.put("featureCacheObservationR31",caches);
            m.put("observationScopeR31","PER_PID_MEMORY_AND_INTERVAL_DISK; NOT_MODEL_PROGRESS_OR_NATURAL_QUALITY");
            b.add("INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES('health','summary',?,?)", JsonR27.write(m), preparedAt);
            ResearchStoreR30R1.appendOwnedProgress(b,ResearchStoreR30R1.calendar(w.ro),new ResearchStoreR30R1.Facts(preparedAt/1000,preparedAt/1000,0L,null,null,HashingSU1.text("HEALTH|"+preparedAt)));
            submit(w, "HEALTH", b, false, "HEALTH_OBSERVATION|" + IssueTimelineWriterR30.bootId()
                    + "|" + tickElapsed + "|" + preparedAt);
            installedR35=nextInstalled;
            last=preparedAt;lastElapsedR31=tickElapsed;lastSize=nextSize;assetsCached=nextAssetsCached;q08=nextQ08;fetchFlushed.clear();fetchFlushed.putAll(nextFetchFlushed);
            return ResearchPoolR27.Outcome.progress(1, preparedAt / 1000);
        }
    }

    public static List<WaitKindR27.Health> health(SQLiteDatabase db, long now) {
        List<WaitKindR27.Health> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT task_id,wait_kind,wait_detail,wait_since,registered_at,cursor,last_progress FROM r26_task", null)) {
            while (c.moveToNext()) out.add(WaitKindR27.health(c.getString(0), c.getString(1), c.getString(2), c.getLong(3), c.getLong(4), c.getLong(5), c.getLong(6), now));
        } catch (RuntimeException schemaPending) { }
        return out;
    }

    static Map<String, Object> dbSize(SQLiteDatabase db) {
        Map<String, Object> m = new LinkedHashMap<>(); long pages = 0, size = 0;
        try (Cursor c = db.rawQuery("PRAGMA page_count", null)) { if (c.moveToFirst()) pages = c.getLong(0); }
        try (Cursor c = db.rawQuery("PRAGMA page_size", null)) { if (c.moveToFirst()) size = c.getLong(0); }
        m.put("bytes", pages * size); m.put("targetBytes", 1L << 30);
        String legacy = "1"; try (Cursor c = db.rawQuery("SELECT state_value FROM app_state WHERE state_key=?", new String[] {com.ethk3.novaonepro.ResearchLearningContinuityR912.R27_LEGACY_SWITCH})) { if (c.moveToFirst()) legacy = c.getString(0); } catch (RuntimeException e) { }
        m.put("legacyResearchEnabled", legacy); m.put("archival", "1".equals(legacy) ? "PENDING_LEGACY_RETIREMENT(R27-046: parallel observation ≥1440 periods first)" : "ELIGIBLE");
        Map<String, Object> top = new LinkedHashMap<>();
        for (String t : new String[] {"research_evolution_event_v41", "r974_model_lineage", "r967_numeric_training_run", "atomic_tool_context_r943", "research_atom_context_r932", "r26_training_step", "r26_progress", "r27_policy", "r27_live_frozen", "r27_replay_score"})
            try (Cursor c = db.rawQuery("SELECT count(*) FROM " + t, null)) { if (c.moveToFirst()) top.put(t, c.getLong(0)); } catch (RuntimeException absent) { }
        m.put("rows", top); return m;
    }
}
