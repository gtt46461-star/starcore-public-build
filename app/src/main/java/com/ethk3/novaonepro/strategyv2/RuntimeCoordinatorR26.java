package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.*;
import java.util.*;

/** User-session research owner. Power, screen and network class are not eligibility inputs.
 * All writes use DbStore's existing coordinator; claims are durable and fenced. */
public final class RuntimeCoordinatorR26 implements AutoCloseable {
    private static final String MODERN_CONTINUITY_TASK = "modern-research-continuity";
    private static volatile RuntimeCoordinatorR26 active;
    private static final ThreadLocal<Claim> WRITING_CLAIM=new ThreadLocal<>();
    public static void checkThreadFence(SQLiteDatabase db){Claim c=WRITING_CLAIM.get();if(c!=null)requireFence(db,c);}
    private final DbStore store;private final String owner=UUID.randomUUID().toString();
    private final String initialStartupDependencyR342;
    private volatile String startupStateR342 = "STARTING", startupReasonR342 = "OWNER_INITIALIZATION";
    private final Object signal=new Object();private volatile boolean cancelled,closeStore;
    private final Thread worker;private int slot;private volatile RuntimeR27 r27;private long lastIncumbentSeq=-1;private long heartbeat;private String recordedSessionState;private boolean strategyStorageReady;private volatile boolean retentionProtectionReadyR31;private volatile String resourceBlocked;private volatile long resourceChecked;
    private final CapabilityServiceR26 service=new CapabilityServiceR26();
    private volatile Claim executingClaimR31;
    private volatile RuntimePowerLeaseR26 powerLease;
    private final MemoryBudgetR31 memoryBudgetR31=MemoryBudgetR31.processBudget();
    private volatile java.util.Map<String,Object> memoryObservationR31=java.util.Collections.emptyMap();
    private volatile java.util.Map<String,Object> memoryRecoveryDecisionR31=java.util.Collections.emptyMap();
    private volatile java.util.Map<String,Object> memoryRecoveryAttemptR31=java.util.Collections.emptyMap();
    private volatile MemoryControlStateR31 memoryControlR31;
    private volatile long memoryTrimRequestsR31;private volatile String memoryTrimFailureR31;
    private volatile long memoryPressureSinceR31;private long lastOwnerHealthRequestR31,nextMemoryTrimR31;
    private static final String[] SLOTS={"P1","P2","P2","P3"};
    public static final class Claim {
        public final String task,owner,lane;public final long fence,cursor;private long completedEventCursor=-1,workerCpuMillis;private String reason;
        private long commitChunkR31;
        private int committedDevelopmentUnits;
        private String lastCommittedDevelopment = "";
        final java.util.concurrent.atomic.AtomicLong preparedR344=new java.util.concurrent.atomic.AtomicLong();
        final java.util.concurrent.atomic.AtomicLong admittedR344=new java.util.concurrent.atomic.AtomicLong();
        String artifactAtClaimR31;
        volatile ExecutionGrantR24 executionR24;
        public synchronized long nextCommitChunkR31(){return commitChunkR31++;}
        public void inheritCommitChunksR31(Claim previous){if(previous==null||!task.equals(previous.task)||!owner.equals(previous.owner))return;long value;synchronized(previous){value=previous.commitChunkR31;}synchronized(this){commitChunkR31=Math.max(commitChunkR31,value);}}
        public void advanceCursorTo(long value){if(value<cursor)throw new IllegalArgumentException("R26_TASK_CURSOR_BACKWARDS");completedEventCursor=value;}
        public void addWorkerCpuMillis(long value){workerCpuMillis+=Math.max(0,value);}
        public void reason(String reason){this.reason=reason;}
        Claim(String task,String owner,long fence,long cursor){this(task,owner,fence,cursor,null);}
        Claim(String task,String owner,long fence,long cursor,String lane){this.task=task;this.owner=owner;this.fence=fence;this.cursor=cursor;this.lane=lane;}
    }
    public RuntimeCoordinatorR26(DbStore store){this(store, startupDependencyRevisionR342(store));}
    public RuntimeCoordinatorR26(DbStore store, String startupDependency){this.store=Objects.requireNonNull(store);initialStartupDependencyR342=Objects.requireNonNull(startupDependency);ResearchPoolR27.installComputeBudgetR31();worker=new Thread(this::run,"starcore-r26-continuous-research");worker.setDaemon(true);synchronized(RuntimeCoordinatorR26.class){RuntimeCoordinatorR26 previous=active;if(previous!=null&&!previous.resourcesTerminatedR31()){previous.close();throw new IllegalStateException("R31_PREVIOUS_OWNER_DRAINING");}active=this;}worker.start();}

    /** A repaired source, committed recovery or changed schema re-arms this owner's circuit. */
    public static String startupDependencyRevisionR342(DbStore store) {
        List<Object> identity = new ArrayList<>();
        identity.add(BuildConfig.SOURCE_COMMIT_R26);
        SQLiteDatabase db = store.readable();
        identity.add(RuntimeObservationScopeR341.databaseIdentity(db));
        identity.add(observedScalarR342(db, "PRAGMA main.schema_version"));
        if (SchemaR27.tableExists(db, "r31_startup_checkpoint_source"))
            identity.add(observedScalarR342(db, "SELECT generation FROM r31_startup_checkpoint_source WHERE singleton=1"));
        if (CheckpointRecoveryR335.ready(db))
            identity.add(observedScalarR342(db, "SELECT coalesce(max(updated_seq),0) FROM r335_checkpoint_recovery "
                    + "WHERE status='BYTES_RESTORED_NOT_MODEL_ACCEPTED'"));
        return StatsR27.sha256(JsonR27.write(identity));
    }

    private static Long observedScalarR342(SQLiteDatabase db, String statement) {
        try (Cursor row = db.rawQuery(statement, null)) {
            return row.moveToFirst() && !row.isNull(0) ? row.getLong(0) : null;
        }
    }
    static void bindBackgroundClaim(Claim claim){WRITING_CLAIM.set(claim);}
    static void unbindBackgroundClaimR31(){WRITING_CLAIM.remove();}
    static Claim currentClaimR30(){return WRITING_CLAIM.get();}
    public static void recordOwnedArtifactR30(SQLiteDatabase db,String operation){Claim claim=WRITING_CLAIM.get();if(claim!=null&&!claim.task.startsWith("r27-"))ResearchStoreR30R1.afterOwnedArtifact(db,operation,claim);}
    /** Pause signal for numerical continuation workers. R27-005: the minutes-long realtime-analysis pressure gate is
     * no longer a pause reason; only stop, real resources and the millisecond settlement write window are. */
    static boolean hasCriticalPressure(){RuntimeCoordinatorR26 a=active;return a!=null&&(a.cancelled||a.resourceBlocked!=null)||SettlementExecutionGateR819.isActive();}
    public boolean liveOwnerR24(DbStore expected){
        RuntimeR27 runtime=r27;
        return expected==store&&active==this&&isRunning()&&runtime!=null&&!runtime.pool().isClosed();
    }
    public boolean wakeLiveR24(DbStore expected,long target,long until,LiveOpeningR24.Listener listener){
        RuntimeR27 runtime=r27;
        if(runtime==null||!liveOwnerR24(expected)||hasCriticalPressure()||listener==null
                ||SystemClock.elapsedRealtime()>=until||runtime!=r27
                ||!runtime.openingR24.attach(target,until,listener))return false;
        runtime.pool().wake("r27-live");
        return true;
    }
    public void detachLiveR24(LiveOpeningR24.Listener listener){
        RuntimeR27 runtime=r27;
        if(runtime!=null)runtime.openingR24.detach(listener);
    }
    public static void wake(){RuntimeCoordinatorR26 a=active;if(a!=null)synchronized(a.signal){a.signal.notifyAll();}}
    /** R27-005: research computation no longer yields to the realtime-pressure gate for whole minutes. Only user stop,
     * interruption and real resources (memory, thermal) pre-empt a slice; writes yield in millisecond windows. */
    private boolean preempt(){return cancelled||Thread.currentThread().isInterrupted()||resourceBlocked!=null;}
    private final ThermalPolicyR29 thermalR29 = new ThermalPolicyR29();
    private long thermalSampleAtR29; private double thermalHeadroomR29 = Double.NaN;
    /** Immutable resource observation. Watermarks and an actually denied request are different facts. */
    public static final class MemoryControlStateR31 {
        static final long OVERDUE_MS=120_000,RECENT_DENIAL_MS=15_000;
        public final String heapPressure,optionalAdmissionStatus,optionalWaitEvidence,reason;
        public final boolean heapLimited,optionalLimited,optionalObservationKnown,optionalCapacityExhausted,recentOptionalDenial,limitParallelism,
                heapOverTwoMinutes,optionalOverTwoMinutes,constraintOverTwoMinutes,optionalAdmissionRecovered;
        public final long sampledElapsedMs,sampledProcessNanos,heapSinceElapsedMs,optionalSinceElapsedMs,constraintSinceElapsedMs,
                heapAgeMs,optionalCapacityAgeMs,constraintAgeMs,optionalRecoveryElapsedMs;
        public final Long actualDenialEpisodeAgeMs,lastDenialAgeMs;
        private final java.util.Map<String,Object> data;
        private MemoryControlStateR31(java.util.Map<String,Object> memory,long elapsed,long processNanos,MemoryControlStateR31 previous){
            sampledElapsedMs=elapsed;sampledProcessNanos=processNanos;
            Object pressure=memory.get("pressure");heapPressure=pressure instanceof String?(String)pressure:"UNKNOWN";
            heapLimited="SOFT".equals(heapPressure)||"EMERGENCY".equals(heapPressure);
            Object status=memory.get("optionalAdmissionStatus");optionalAdmissionStatus=status instanceof String?(String)status:"UNKNOWN";
            Long headroom=number(memory,"optionalUnallocatedHeadroomBytes"),since=number(memory,"optionalWaitSinceNanos"),last=number(memory,"optionalLastDeniedAtNanos"),bytes=number(memory,"optionalLastDeniedRequestedBytes");
            optionalObservationKnown=status instanceof String&&!"UNKNOWN".equals(status)&&memory.get("optionalDenialStillBlocking") instanceof Boolean&&headroom!=null&&headroom>=0;
            boolean denied=Boolean.TRUE.equals(memory.get("optionalDenialStillBlocking"));
            boolean validLast=last!=null&&last!=0&&processNanos-last>=0&&bytes!=null&&bytes>0;
            boolean validEpisode=denied&&validLast&&since!=null&&since!=0&&last-since>=0&&processNanos-since>=0;
            optionalCapacityExhausted=headroom!=null&&headroom==0;
            optionalLimited=denied||optionalCapacityExhausted;
            lastDenialAgeMs=validLast?(processNanos-last)/1_000_000L:null;
            recentOptionalDenial=denied&&lastDenialAgeMs!=null&&lastDenialAgeMs<=RECENT_DENIAL_MS;
            actualDenialEpisodeAgeMs=validEpisode?(processNanos-since)/1_000_000L:null;
            optionalWaitEvidence=denied&&!validLast?"DENIAL_METADATA_INCOMPLETE_OR_PROCESS_CLOCK_MISMATCH":recentOptionalDenial?"RECENT_ACTUAL_DENIAL_LAST_REQUEST_STILL_BLOCKED":denied?"LAST_ACTUAL_DENIED_REQUEST_RECHECK_STILL_BLOCKED_NOT_THREAD_WAIT_PROOF":optionalCapacityExhausted?"ZERO_OPTIONAL_HEADROOM_WITHOUT_ACTIVE_DENIAL_PROOF":optionalObservationKnown?"NO_CURRENT_OPTIONAL_CONSTRAINT":"OPTIONAL_ADMISSION_OBSERVATION_UNKNOWN";
            heapSinceElapsedMs=heapLimited&&previous!=null&&previous.heapLimited?previous.heapSinceElapsedMs:heapLimited?elapsed:0;
            optionalSinceElapsedMs=optionalLimited&&previous!=null&&previous.optionalLimited?previous.optionalSinceElapsedMs:optionalLimited?elapsed:0;
            heapAgeMs=heapLimited?elapsedAge(elapsed,heapSinceElapsedMs):0;
            optionalCapacityAgeMs=optionalLimited?Math.max(elapsedAge(elapsed,optionalSinceElapsedMs),actualDenialEpisodeAgeMs==null?0:actualDenialEpisodeAgeMs):0;
            limitParallelism=heapLimited||optionalLimited;
            constraintSinceElapsedMs=limitParallelism&&previous!=null&&previous.limitParallelism?previous.constraintSinceElapsedMs:limitParallelism?elapsed:0;
            constraintAgeMs=limitParallelism?Math.max(elapsedAge(elapsed,constraintSinceElapsedMs),Math.max(heapAgeMs,optionalCapacityAgeMs)):0;
            heapOverTwoMinutes=heapLimited&&heapAgeMs>=OVERDUE_MS;optionalOverTwoMinutes=optionalLimited&&optionalCapacityAgeMs>=OVERDUE_MS;constraintOverTwoMinutes=limitParallelism&&constraintAgeMs>=OVERDUE_MS;
            boolean knownAvailable="AVAILABLE".equals(optionalAdmissionStatus)&&Boolean.FALSE.equals(memory.get("optionalDenialStillBlocking"))&&headroom!=null&&headroom>0;
            optionalAdmissionRecovered=previous!=null&&previous.optionalLimited&&!optionalLimited&&knownAvailable;
            optionalRecoveryElapsedMs=optionalAdmissionRecovered?elapsed:previous==null?0:previous.optionalRecoveryElapsedMs;
            String failure=memory.get("sampleFailure") instanceof String?(String)memory.get("sampleFailure"):"";
            reason=!failure.isEmpty()?"MEMORY_MEASUREMENT_UNAVAILABLE":"EMERGENCY".equals(heapPressure)?"MEMORY_EMERGENCY_WATERMARK":"SOFT".equals(heapPressure)?"MEMORY_HEAP_WATERMARK_LIMITED":!optionalObservationKnown?"MEMORY_OPTIONAL_ADMISSION_OBSERVATION_UNKNOWN":optionalLimited?(optionalOverTwoMinutes?"OPTIONAL_MEMORY_ADMISSION_OVER_TWO_MINUTES:":"OPTIONAL_MEMORY_ADMISSION_LIMITED:")+optionalAdmissionStatus:"NORMAL".equals(heapPressure)?"NO_CURRENT_MEMORY_CONSTRAINT":"MEMORY_OBSERVATION_UNKNOWN";
            java.util.Map<String,Object> out=new java.util.LinkedHashMap<>();out.put("heapPressure",heapPressure);out.put("optionalAdmissionStatus",optionalAdmissionStatus);out.put("optionalAdmissionObservationKnown",optionalObservationKnown);out.put("optionalWaitEvidence",optionalWaitEvidence);out.put("reason",reason);out.put("limitResearchParallelism",limitParallelism);out.put("optionalCapacityExhausted",optionalCapacityExhausted);out.put("recentActualOptionalDenial",recentOptionalDenial);out.put("heapWatermarkPressureAgeMs",heapAgeMs);out.put("heapWatermarkPressureOverTwoMinutes",heapOverTwoMinutes);out.put("optionalAdmissionCapacityAgeMs",optionalCapacityAgeMs);out.put("optionalAdmissionConstraintOverTwoMinutes",optionalOverTwoMinutes);out.put("lastActualDenialAgeMs",lastDenialAgeMs);out.put("actualDenialCapacityEpisodeAgeMs",actualDenialEpisodeAgeMs);out.put("memoryConstraintAgeMs",constraintAgeMs);out.put("memoryConstraintOverTwoMinutes",constraintOverTwoMinutes);out.put("optionalAdmissionRecoveredOnThisObservation",optionalAdmissionRecovered);out.put("lastOptionalAdmissionRecoveryElapsedMs",optionalRecoveryElapsedMs);out.put("recoveryEvidence","CURRENT_MEASURED_ADMISSION_RECHECK_ONLY_NOT_HEAP_RELEASE_OR_MODEL_PROGRESS");out.put("heapReleaseEvidence","NOT_ESTABLISHED_BY_ADMISSION_CONTROL");out.put("sampleElapsedMs",elapsed);out.put("sampleProcessNanos",processNanos);out.put("ageClocks","CONTROLLER_AGES=BOOT_ELAPSED_MS; DENIAL_EPISODE=PROCESS_MONOTONIC_NS; ONLY_DURATIONS_COMBINED");out.put("resumeCondition","Current denied request fits measured admission/headroom; heap latch separately follows <=0.60 and OS lowMemory != true");out.put("actionPolicy","ONE_RESEARCH_WORKER_AND_EXISTING_100MS_QUANTA; BOUNDED_CACHE_TRIM; CONTROLLED_COLLECTOR_REQUEST_ONLY_AFTER_REAL120S_OPTIONAL_HEAP_WAIT; NO_TASK_REVOKE_NO_REALTIME_STOP");data=java.util.Collections.unmodifiableMap(out);
        }
        public static MemoryControlStateR31 observe(java.util.Map<String,Object> memory,long elapsedMs,long processNanos,MemoryControlStateR31 previous){return new MemoryControlStateR31(memory,elapsedMs,processNanos,previous);}
        public java.util.Map<String,Object> asMap(){return data;}
        private static Long number(java.util.Map<String,Object> memory,String key){Object value=memory.get(key);return value instanceof Number?((Number)value).longValue():null;}
        private static long elapsedAge(long now,long before){return Math.max(0,now-before);}
    }
    /** Small sample consumed even when the health query cannot acquire optional working memory. */
    MemoryControlStateR31 sampleMemoryControlR31(long elapsedMs){
        java.util.Map<String,Object> sample=memoryBudgetR31.sample();
        MemoryControlStateR31 control=MemoryControlStateR31.observe(sample,elapsedMs,System.nanoTime(),memoryControlR31);memoryControlR31=control;
        memoryPressureSinceR31=control.constraintSinceElapsedMs;
        java.util.Map<String,Object> observed=new java.util.LinkedHashMap<>(sample);observed.put("runtimeMemoryControl",control.asMap());
        java.util.Map<String,Object> recovery=new java.util.LinkedHashMap<>();
        recovery.put("lastDecision",memoryRecoveryDecisionR31==null?java.util.Collections.emptyMap():memoryRecoveryDecisionR31);
        recovery.put("lastActualAttempt",memoryRecoveryAttemptR31==null?java.util.Collections.emptyMap():memoryRecoveryAttemptR31);
        recovery.put("evidence","COLLECTOR_REQUEST_AND_ACTUAL_MEASUREMENTS_ONLY; NOT_TASK_PROGRESS_OR_GUARANTEED_HEAP_RELEASE");
        observed.put("runtimeMemoryRecovery",java.util.Collections.unmodifiableMap(recovery));memoryObservationR31=java.util.Collections.unmodifiableMap(observed);
        return control;
    }
    /** Only the background control loop invokes recovery, after a real two-minute wait.
     * Admission, REALTIME work and the numerical evaluator never request collection. */
    MemoryControlStateR31 recoverOverdueMemoryR31(MemoryControlStateR31 control){
        if(!control.optionalOverTwoMinutes)return control;
        try{
            java.util.Map<String,Object> result=memoryBudgetR31.recoverAgedOptionalHeapR31(owner,
                    ()->!cancelled&&!Thread.currentThread().isInterrupted()&&WRITING_CLAIM.get()==null
                            &&!SettlementExecutionGateR819.isActive()&&!store.readable().inTransaction());
            memoryRecoveryDecisionR31=result;
            if(Boolean.TRUE.equals(result.get("attempted")))memoryRecoveryAttemptR31=result;
        }catch(RuntimeException failed){
            Error fatal=FailureDispositionR31.processFatalCause(failed);if(fatal!=null)throw fatal;
            java.util.Map<String,Object> result=new java.util.LinkedHashMap<>();result.put("attempted",false);
            result.put("outcome","CONTROL_RECOVERY_FAILED");result.put("reason",RuntimeFaultEvidenceR31.clean(failed.getClass().getSimpleName()+":"+failed.getMessage(),192));
            memoryRecoveryDecisionR31=java.util.Collections.unmodifiableMap(result);
        }
        return sampleMemoryControlR31(SystemClock.elapsedRealtime());
    }
    private void resources(){
        long mono=SystemClock.elapsedRealtime();if(mono-resourceChecked<1000)return;resourceChecked=mono;String reason=null;
        android.app.ActivityManager manager=(android.app.ActivityManager)store.contextForR26().getSystemService(android.content.Context.ACTIVITY_SERVICE);
        Boolean systemLowMemory=null;
        if(manager!=null){android.app.ActivityManager.MemoryInfo memory=new android.app.ActivityManager.MemoryInfo();manager.getMemoryInfo(memory);systemLowMemory=memory.lowMemory;if(memory.lowMemory)reason="MEMORY_PRESSURE";}
        int thermalStatus=-1;
        if(android.os.Build.VERSION.SDK_INT>=29){
            android.os.PowerManager power=(android.os.PowerManager)store.contextForR26().getSystemService(android.content.Context.POWER_SERVICE);
            if(power!=null){
                thermalStatus=power.getCurrentThermalStatus();
                if(android.os.Build.VERSION.SDK_INT>=30&&mono-thermalSampleAtR29>=10_000){
                    thermalSampleAtR29=mono;
                    try{thermalHeadroomR29=power.getThermalHeadroom(0);}catch(RuntimeException unsupported){thermalHeadroomR29=Double.NaN;}
                }
            }
        }
        thermalR29.update(thermalStatus,thermalHeadroomR29,mono);
        if(systemLowMemory!=null)memoryBudgetR31.observeSystemLowMemory(systemLowMemory);
        MemoryControlStateR31 memoryControl=sampleMemoryControlR31(mono);java.util.Map<String,Object> memory=memoryObservationR31;
        if(memoryControl.limitParallelism&&mono>=nextMemoryTrimR31){memoryTrimRequestsR31++;try{FeatureCacheR27.trimRegisteredCachesR31();memoryTrimFailureR31=null;}catch(RuntimeException failed){Error fatal=FailureDispositionR31.processFatalCause(failed);if(fatal!=null)throw fatal;memoryTrimFailureR31=RuntimeFaultEvidenceR31.clean(failed.getClass().getSimpleName()+":"+failed.getMessage(),192);}nextMemoryTrimR31=mono+30_000;}
        memoryControl=recoverOverdueMemoryR31(memoryControl);memory=memoryObservationR31;
        String pressure=memoryControl.heapPressure;
        int memoryWorkers=memory.get("recommendedParallelism") instanceof Number?((Number)memory.get("recommendedParallelism")).intValue():1;
        if(memoryControl.limitParallelism)memoryWorkers=Math.min(memoryWorkers,1);
        RuntimeR27 runtime=r27;if(runtime!=null){runtime.pool().setThermalLimit(Math.min(thermalR29.workers,memoryWorkers),thermalR29.reason+"|MEMORY:"+memoryControl.reason);runtime.pool().setMemoryPressureR31(memoryControl.limitParallelism);}
        if("EMERGENCY".equals(pressure))reason="MEMORY_EMERGENCY:"+memory.get("reason")+";resume="+memory.get("resumeCondition");
        if(memory.get("sampleFailure") instanceof String&&!((String)memory.get("sampleFailure")).isEmpty())reason="MEMORY_MEASUREMENT_UNAVAILABLE";
        if(thermalR29.paused())reason=thermalR29.reason;
        if(Runtime.getRuntime().maxMemory()<(64L<<20))reason="MEMORY_PRESSURE:JVM_HEAP_BELOW_64M_RESEARCH_MINIMUM";
        resourceBlocked=reason;
    }
    private void sessionBlocked(String reason){long now=System.currentTimeMillis();String state=reason==null?"RUNNING":"BLOCKED:"+reason;if(state.equals(recordedSessionState)&&now-heartbeat<1000)return;store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(controlContextR31("R26_SESSION_STATUS"),db->{db.execSQL("UPDATE r26_session SET state=?,heartbeat=? WHERE session_id=? AND user_enabled=1",new Object[]{state,now,owner});return 0;});heartbeat=now;recordedSessionState=state;}

    @Override public void close(){synchronized(signal){cancelled=true;}if(healthControlExecutorR31().cancelQueued("health:"+owner))healthProbePendingR31.set(false);RuntimeR27 runtime=r27;if(runtime!=null)runtime.pool().setResource("USER_STOP");LegacyGenerationR26.cancel(owner);LegacyReplayContinuationR26.cancel(owner);TaskContinuationR26.cancel(owner);wake();worker.interrupt();}
    /** The service must not close a shared connection while a slice is draining. */
    public void closeAndReleaseStore(){closeStore=true;close();if(resourcesTerminatedR31())store.close();}
    public boolean isRunning(){return !cancelled && worker.isAlive();}
    public static java.util.Map<String,Object> activeHealthObservationR31(){RuntimeCoordinatorR26 runtime=active;if(runtime!=null){java.util.Map<String,Object> out=new java.util.LinkedHashMap<>(runtime.healthSnapshotR31().asMap());out.put("scope","PER_PID");return java.util.Collections.unmodifiableMap(out);}java.util.Map<String,Object> out=new java.util.LinkedHashMap<>();out.put("scope","PER_PID");out.put("status","UNKNOWN");out.put("reason","MAIN_RUNTIME_OWNER_NOT_IN_THIS_PID");out.put("processPid",android.os.Process.myPid());out.put("researchHealth","UNKNOWN");return java.util.Collections.unmodifiableMap(out);}
    /** Cached immutable observation; a service/UI caller never performs a database query here. */
    public static final class RuntimeHealthSnapshot {
        public final String snapshotId,ownerEpoch,poolGeneration,bootId,processLiveness,researchHealth,lastArtifactHash,reason;
        public final long sampleWallMs,sampleElapsedMs;
        /** pending counts tasks with known pending input; heterogeneous work units are never added together. */
        public final Long latestSourceOrdinal,lastArtifactOrdinal,pending;
        public final int quarantined,needsFix,stalled,unknownTaskCount,knownPendingTaskCount;
        public final boolean pendingKnown;
        public final java.util.List<java.util.Map<String,Object>> tasksImmutable;
        private final java.util.Map<String,Object> data;
        RuntimeHealthSnapshot(String owner,String boot,long wall,long elapsed,String process,String health,String why,
                              Long latest,Long artifactOrdinal,String artifactHash,int quarantine,int fixes,int stalled,int unknown,
                              int knownPending,java.util.List<java.util.Map<String,Object>> tasks){
            this(owner,boot,wall,elapsed,process,health,why,latest,artifactOrdinal,artifactHash,quarantine,fixes,stalled,unknown,knownPending,tasks,java.util.Collections.emptyMap());
        }
        private RuntimeHealthSnapshot(String owner,String boot,long wall,long elapsed,String process,String health,String why,Long latest,Long artifactOrdinal,String artifactHash,int quarantine,int fixes,int stalled,int unknown,int knownPending,java.util.List<java.util.Map<String,Object>> tasks,java.util.Map<String,Object> control){
            ownerEpoch=owner;poolGeneration=owner;bootId=boot;sampleWallMs=wall;sampleElapsedMs=elapsed;processLiveness=process;researchHealth=health;reason=why;
            latestSourceOrdinal=latest;lastArtifactOrdinal=artifactOrdinal;lastArtifactHash=artifactHash;quarantined=quarantine;needsFix=fixes;this.stalled=stalled;unknownTaskCount=unknown;knownPendingTaskCount=knownPending;
            pendingKnown=unknown==0;pending=pendingKnown?(long)knownPending:null;
            java.util.List<java.util.Map<String,Object>> immutable=new java.util.ArrayList<>();for(java.util.Map<String,Object> task:tasks)immutable.add(java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(task)));tasksImmutable=java.util.Collections.unmodifiableList(immutable);
            java.util.Map<String,Object> values=new java.util.LinkedHashMap<>();values.put("version","R31_RUNTIME_HEALTH_1");values.put("ownerEpoch",ownerEpoch);values.put("poolGeneration",poolGeneration);values.put("bootId",bootId);values.put("sampleWallMs",sampleWallMs);values.put("sampleElapsedMs",sampleElapsedMs);values.put("processLiveness",processLiveness);values.put("researchHealth",researchHealth);values.put("reason",reason);values.put("latestSourceOrdinal",latestSourceOrdinal);values.put("lastArtifactOrdinal",lastArtifactOrdinal);values.put("lastArtifactHash",lastArtifactHash);values.put("pending",pending);values.put("pendingUnit","TASKS_WITH_PENDING_INPUT_NOT_SUM_OF_WORK_UNITS");values.put("pendingKnown",pendingKnown);values.put("knownPendingTaskCount",knownPendingTaskCount);values.put("quarantined",quarantined);values.put("needsFix",needsFix);values.put("stalled",stalled);values.put("unknownTaskCount",unknownTaskCount);values.put("tasks",tasksImmutable);values.put("scope","One bounded read snapshot; owner heartbeat/attempts are not artifact progress or model quality.");
            values.put("control",freezeHealthValueR31(control));snapshotId=StatsR27.sha256(JsonR27.write(values));values.put("snapshotId",snapshotId);data=java.util.Collections.unmodifiableMap(values);
        }
        public java.util.Map<String,Object> asMap(){return data;}
        RuntimeHealthSnapshot withControl(java.util.Map<String,Object> control){return new RuntimeHealthSnapshot(ownerEpoch,bootId,sampleWallMs,sampleElapsedMs,processLiveness,researchHealth,reason,latestSourceOrdinal,lastArtifactOrdinal,lastArtifactHash,quarantined,needsFix,stalled,unknownTaskCount,knownPendingTaskCount,tasksImmutable,control);}
    }
    private static Object freezeHealthValueR31(Object value){
        if(value instanceof java.util.Map){java.util.Map<String,Object> copy=new java.util.LinkedHashMap<>();for(java.util.Map.Entry<?,?> entry:((java.util.Map<?,?>)value).entrySet())copy.put(String.valueOf(entry.getKey()),freezeHealthValueR31(entry.getValue()));return java.util.Collections.unmodifiableMap(copy);}
        if(value instanceof java.util.List){java.util.List<Object> copy=new java.util.ArrayList<>();for(Object item:(java.util.List<?>)value)copy.add(freezeHealthValueR31(item));return java.util.Collections.unmodifiableList(copy);}return value;
    }
    public static final String HEALTH_QUERY_R31="SELECT substr(t.task_id,1,128),substr(t.status,1,32),substr(t.owner,1,128),t.fence,substr(t.blocked_reason,1,256),substr(t.wait_kind,1,64),substr(p.owner_version,1,64),substr(p.work_unit,1,32),p.work_cursor,p.known_latest,p.pending,p.last_commit_clock_ordinal,p.completed_input_ordinal,substr(p.artifact_identity,1,128),p.updated_at,substr(p.session_id,1,128),p.fence,c.level,substr(c.fingerprint,1,128),substr(c.half_open_owner,1,128),substr(l.boot_id,1,64),l.deadline_elapsed_ms,(SELECT substr(issue,1,20) FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1),length(t.task_id)>128 FROM r26_task t LEFT JOIN r30r1_task_progress p ON p.task_id=t.task_id LEFT JOIN r31_task_control c ON c.task_id=t.task_id LEFT JOIN r31_task_lease l ON l.task_id=t.task_id AND l.owner_epoch IS t.owner AND l.fence=t.fence ORDER BY t.task_id LIMIT 129";
    public static final long HEALTH_WORKING_ESTIMATE_R31=128L*(4096L+1400L*4L);
    /** Exposed for the same production query to be exercised by native-SQLite host and Android fixtures. */
    public static RuntimeHealthSnapshot captureHealthSnapshotR31(SQLiteDatabase db,String owner,String boot,long wall,long elapsed,String process,String resource){
        java.util.List<java.util.Map<String,Object>> tasks=new java.util.ArrayList<>();java.util.Set<String> seen=new java.util.HashSet<>();
        Long latest=null,lastArtifactOrdinal=null;String lastArtifactHash=null,failure=null;long latestArtifactTime=-1;int quarantined=0,fixes=0,stalled=0,unknown=0,pendingTasks=0,active=0,dependent=0;
        try(Cursor rows=db.rawQuery(HEALTH_QUERY_R31,null)){
            Map<String,Map<String,Object>> ownedWork=ResearchStoreR30R1.ownedWorkR344(db,owner);
            while(rows.moveToNext()){
                if(tasks.size()==128){failure="TASK_CATALOG_EXCEEDS_128_ROW_BOUND";unknown++;break;}
                String id=rows.getString(0),status=rows.getString(1),blocked=rows.getString(4),waitKind=rows.getString(5);seen.add(id);
                if(latest==null&&!rows.isNull(22)&&TargetIssueResolver.isValid(rows.getString(22)))latest=TargetIssueResolver.sequenceOrdinalSU1(rows.getString(22));
                ResearchTaskRegistryR30R1.Entry entry=rows.getInt(23)==0?ResearchTaskRegistryR30R1.all().get(id):null;String sourceFailure=null;Long workPending=null,clock=null,committedInput=null;
                boolean current=entry!=null&&ResearchTaskRegistryR30R1.VERSION.equals(rows.getString(6))&&entry.unit.name().equals(rows.getString(7))&&!rows.isNull(13)&&!rows.getString(13).isEmpty();
                if(current){
                    if(!rows.isNull(10)&&rows.getLong(10)>=0)workPending=rows.getLong(10);
                    if(!rows.isNull(11)&&rows.getLong(11)>=0)clock=rows.getLong(11);
                    if(!rows.isNull(12)&&rows.getLong(12)>=0)committedInput=rows.getLong(12);
                    if(clock!=null&&latest!=null&&clock>latest){current=false;workPending=null;sourceFailure="COMMIT_CLOCK_AHEAD_OF_SOURCE";}
                    if(workPending!=null&&latest!=null){
                        if((id.equals("r27-live")||id.equals("legacy-replay")||id.equals("live-model-training"))&&committedInput!=null&&latest>=committedInput)workPending=latest-committedInput;
                        else if(id.equals("r27-replay-dataset")&&!rows.isNull(8)&&latest>=rows.getLong(8))workPending=RefreshClockR24.pending(rows.getLong(8),latest);
                        else if(id.equals(ColdRebirthR34.TASK))workPending=ColdRebirthR34.pendingParentsForHealth(db);
                        else if(workPending==0&&entry.unit!=TaskProgressR30R1.Unit.TIME_TICK&&(clock==null||latest>clock)){workPending=null;sourceFailure="PENDING_ZERO_IS_FROM_OLDER_SOURCE_WATERMARK";}
                    }
                    if(workPending==null&&sourceFailure==null)sourceFailure="OWNER_PENDING_NOT_MATERIALIZED";
                }else if(entry!=null&&id.equals(ColdRebirthR34.TASK)){workPending=ColdRebirthR34.pendingParentsForHealth(db);sourceFailure=workPending==null?"COLD_REBIRTH_SCHEMA_UNAVAILABLE":null;}
                else sourceFailure=entry==null?"UNREGISTERED_TASK_ID":"NO_CURRENT_TYPED_PROGRESS_OR_WORK_UNIT_MISMATCH";
                boolean resourceWait=WaitKindR27.RESOURCE.equals(waitKind);
                boolean dependency=WaitKindR27.DEPENDENCY.equals(waitKind)||blocked!=null&&(blocked.startsWith("DEPENDENCY")||blocked.startsWith("WAITING_"));
                boolean validLease="RUNNING".equals(status)&&boot.equals(rows.getString(20))&&!rows.isNull(21)&&rows.getLong(21)>elapsed;
                String state;
                if("DISABLED".equals(status))state="DISABLED";
                else if("QUARANTINED".equals(status)){state="QUARANTINED";quarantined++;}
                else if("NEEDS_FIX".equals(status)||"ERROR".equals(status)||"FAILED".equals(status)){state="NEEDS_FIX";fixes++;}
                else if("CANCELLING".equals(status))state="DRAINING_NOT_TERMINATED";
                else if("COMMIT_UNCERTAIN".equals(status))state="COMMIT_RESOLUTION_REQUIRED";
                else if(resourceWait){state="RESOURCE_WAIT";dependent++;}
                else if(dependency){state="WAITING_DEPENDENCY";dependent++;}
                else if(workPending==null||latest==null){state="UNKNOWN";unknown++;}
                else if(workPending>0&&clock!=null&&latest>=clock&&latest-clock>=TaskLivenessR30.STALL_PERIODS){state="STALLED";stalled++;}
                else if(workPending>0&&clock==null){state="UNKNOWN";unknown++;sourceFailure="LAST_DURABLE_COMMIT_CLOCK_UNKNOWN";}
                else if(workPending==0)state="IDLE_WAITING_INPUT";
                else{state=validLease?"RUNNING":"BACKLOG";active++;}
                if(workPending==null&&!(state.equals("UNKNOWN")))unknown++;
                if(workPending!=null&&workPending>0&&!dependency&&!resourceWait&&!"DISABLED".equals(status))pendingTasks++;
                String artifact=current?rows.getString(13):null;
                Map<String,Object> work=ownedWork.get(id);
                String verifiedHash=work==null?null:(String)work.get("lastArtifactHash");
                Long verifiedAt=work==null?null:(Long)work.get("recordedAt");
                Long verifiedOrdinal=work==null?null:(Long)work.get("throughOrdinal");
                if(verifiedAt!=null && verifiedAt>latestArtifactTime){latestArtifactTime=verifiedAt;lastArtifactOrdinal=verifiedOrdinal;lastArtifactHash=verifiedHash;}
                java.util.Map<String,Object> row=new java.util.LinkedHashMap<>();row.put("taskId",id);row.put("rawSchedulerState",status);row.put("state",state);row.put("ownerEpoch",rows.getString(2));row.put("fence",rows.getLong(3));row.put("workUnit",entry==null?null:entry.unit.name());row.put("pending",workPending);row.put("pendingKnown",workPending!=null);row.put("lastArtifactClockOrdinal",verifiedOrdinal);row.put("lastArtifactHash",verifiedHash);row.put("artifactCommittedAt",verifiedAt);row.put("typedProgressIdentity",artifact);row.put("typedProgressClockOrdinal",clock);row.put("completedInputOrdinal",committedInput);row.put("sourceFailure",sourceFailure);row.put("blockedReason",RuntimeFaultEvidenceR31.clean(blocked,256));row.put("leaseValid",validLease);row.put("dependencyMissing",dependency);row.put("quarantineLevel",rows.isNull(17)?null:rows.getLong(17));row.put("faultFingerprint",rows.getString(18));row.put("halfOpenOwner",rows.getString(19));
                Boolean hasArtifact=verifiedHash!=null?Boolean.TRUE:null;
                if(work!=null && verifiedHash==null && artifact==null && Long.valueOf(0).equals(work.get("unverified"))
                        && !Boolean.TRUE.equals(work.get("olderObjectsOutsideWindow")) && !Boolean.TRUE.equals(work.get("artifactsUnavailable")))hasArtifact=Boolean.FALSE;
                row.put("currentOwnerArtifact",hasArtifact);
                row.put("hasArtifact",hasArtifact);
                row.put("workFunnelR344",work);
                row.put("funnelOwnerEpoch",owner);
                row.put("schedulerStatusOwner",rows.getString(2));
                row.put("ownerFaultFingerprint",work==null?null:work.get("currentFaultFingerprint"));
                row.put("faultAttribution",work!=null && work.containsKey("currentFaultFingerprint")
                        ?"CURRENT_OWNER_AND_FENCE":rows.isNull(18)?null:"DURABLE_TASK_CONTROL_OWNER_NOT_PROVEN");
                tasks.add(row);
            }
            for(String registered:ResearchTaskRegistryR30R1.all().keySet())if(!seen.contains(registered))unknown++;
        }catch(RuntimeException source){failure="HEALTH_SOURCE_UNAVAILABLE:"+source.getClass().getSimpleName();unknown=Math.max(1,ResearchTaskRegistryR30R1.all().size()-tasks.size());}
        boolean broken=quarantined>0||fixes>0;for(java.util.Map<String,Object> row:tasks)broken|=row.get("state").equals("DRAINING_NOT_TERMINATED")||row.get("state").equals("COMMIT_RESOLUTION_REQUIRED");
        String health=broken?"DEGRADED":resource!=null?"RESOURCE_PAUSED":stalled>0?"STALLED":unknown>0?"UNKNOWN":active>0?"PROGRESS_PENDING":dependent>0?"WAITING_DEPENDENCY_OR_RESOURCE":"IDLE_WAITING_INPUT";
        if(process.contains("DRAINING")||process.contains("STOPPED"))health="OWNER_DRAINING_OR_STOPPED";
        String why=failure!=null?failure:broken?"AUTHORITATIVE_TASK_FAULT_OR_DRAINING":stalled>0?"READY_PENDING_WITHOUT_DURABLE_PROGRESS_FOR_FIVE_PERIODS":resource!=null?resource:unknown>0?"CURRENT_PENDING_OR_SOURCE_EVIDENCE_MISSING":"PER_TASK_TYPED_COMMIT_AND_INPUT_FACTS";
        return new RuntimeHealthSnapshot(owner,boot,wall,elapsed,process,health,why,latest,lastArtifactOrdinal,lastArtifactHash,quarantined,fixes,stalled,unknown,pendingTasks,tasks);
    }
    private volatile RuntimeHealthSnapshot healthSnapshotR31;
    private final java.util.concurrent.atomic.AtomicBoolean healthProbePendingR31=new java.util.concurrent.atomic.AtomicBoolean();
    private final java.util.Map<String,Long> nextTaskRecoveryR31=new java.util.HashMap<>();
    private final java.util.Map<String,String> lastStalledArtifactR31=new java.util.HashMap<>();
    private final java.util.Map<String,String> lastRecoveryArtifactR31=new java.util.HashMap<>();
    private final java.util.Map<String,Claim> drainingTasksR31=new java.util.HashMap<>();
    private long healthControlRequestsR31,healthControlRunsR31,healthTaskRevokesR31;
    private volatile String lastHealthControlReasonR31="NOT_REQUESTED",lastHealthControlFailureR31;
    private static final class HealthControlHolderR31{static final BoundedResearchExecutorR31 INSTANCE=new BoundedResearchExecutorR31(1,1024,MemoryBudgetR31.processBudget(),r->{Thread thread=new Thread(r,"starcore-r31-health-controller");thread.setDaemon(true);return thread;});}
    private static BoundedResearchExecutorR31 healthControlExecutorR31(){return HealthControlHolderR31.INSTANCE;}
    @SuppressWarnings("unchecked") private static java.util.Map<String,Object> memoryControlFactsR31(java.util.Map<String,Object> memory){Object facts=memory.get("runtimeMemoryControl");return facts instanceof java.util.Map?(java.util.Map<String,Object>)facts:java.util.Collections.emptyMap();}
    private void appendMemoryControlFactsR31(java.util.Map<String,Object> control,java.util.Map<String,Object> memory){
        java.util.Map<String,Object> facts=memoryControlFactsR31(memory);control.put("memoryControl",facts);
        control.put("memoryRecovery",memory.getOrDefault("runtimeMemoryRecovery",java.util.Collections.emptyMap()));
        control.put("memoryPressureAgeMs",facts.getOrDefault("memoryConstraintAgeMs",0L));control.put("memoryPressureOverTwoMinutes",facts.getOrDefault("memoryConstraintOverTwoMinutes",false));control.put("memoryPressureScope","ANY_OBSERVED_HEAP_WATERMARK_OR_OPTIONAL_ADMISSION_CONSTRAINT_NOT_HEAP_RELEASE");
        control.put("memoryCacheTrimRequests",memoryTrimRequestsR31);control.put("memoryCacheTrimFailure",memoryTrimFailureR31);control.put("memoryTrimReleaseEvidence","REFERENCE_TRIM_REQUEST_ONLY_NOT_MEASURED_HEAP_RELEASE");
    }
    public RuntimeHealthSnapshot healthSnapshotR31(){
        if (!"READY".equals(startupStateR342)) {
            return new RuntimeHealthSnapshot(owner,IssueTimelineWriterR30.bootId(),System.currentTimeMillis(),
                    SystemClock.elapsedRealtime(),isRunning()?"ALIVE_OWNER_INITIALIZING":"ALIVE_OWNER_DRAINING_OR_STOPPED",
                    "STARTUP_" + startupStateR342,startupReasonR342,null,null,null,0,0,0,
                    EXPECTED_TASKS_R341.size(),0,Collections.emptyList());
        }
        RuntimeHealthSnapshot current=healthSnapshotR31;
        if(current==null)current=new RuntimeHealthSnapshot(owner,IssueTimelineWriterR30.bootId(),System.currentTimeMillis(),SystemClock.elapsedRealtime(),isRunning()?"ALIVE_OWNER_RUNNING":"ALIVE_OWNER_DRAINING_OR_STOPPED","UNKNOWN","HEALTH_PROBE_NOT_YET_SAMPLED",null,null,null,0,0,0,ResearchTaskRegistryR30R1.all().size(),0,java.util.Collections.emptyList());
        boolean stale=SystemClock.elapsedRealtime()-current.sampleElapsedMs>10_000;
        java.util.Map<String,Object> memory=memoryObservationR31,facts=memoryControlFactsR31(memory);String pressure=String.valueOf(memory.get("pressure"));
        boolean memoryLimited=Boolean.TRUE.equals(facts.get("limitResearchParallelism"))||"SOFT".equals(pressure);
        if(!cancelled&&!stale&&resourceBlocked==null&&!memoryLimited&&lastHealthControlFailureR31==null&&facts.isEmpty())return current;
        boolean memoryUnknown=Boolean.FALSE.equals(facts.get("optionalAdmissionObservationKnown"));
        String health=cancelled?"OWNER_DRAINING_OR_STOPPED":current.quarantined>0||current.needsFix>0?"DEGRADED":resourceBlocked!=null?"RESOURCE_PAUSED":memoryLimited?"RESOURCE_LIMITED":memoryUnknown?"UNKNOWN_RESOURCE_OBSERVATION":stale?"STALE_HEALTH_OBSERVATION":current.researchHealth;
        String why=cancelled?"OWNER_STOP_REQUESTED":resourceBlocked!=null?resourceBlocked:memoryLimited||memoryUnknown?String.valueOf(facts.getOrDefault("reason","MEMORY_HEAP_WATERMARK_LIMITED")):stale?"CONTROL_SAMPLE_OLDER_THAN_TWO_TICKS":lastHealthControlFailureR31!=null?lastHealthControlFailureR31:current.reason;
        RuntimeHealthSnapshot merged=new RuntimeHealthSnapshot(owner,current.bootId,current.sampleWallMs,current.sampleElapsedMs,isRunning()?"ALIVE_OWNER_RUNNING":"ALIVE_OWNER_DRAINING_OR_STOPPED",health,why,current.latestSourceOrdinal,current.lastArtifactOrdinal,current.lastArtifactHash,current.quarantined,current.needsFix,current.stalled,stale?Math.max(1,current.unknownTaskCount):current.unknownTaskCount,current.knownPendingTaskCount,current.tasksImmutable);
        java.util.Map<String,Object> control=new java.util.LinkedHashMap<>();Object previous=current.asMap().get("control");if(previous instanceof java.util.Map)for(java.util.Map.Entry<?,?> entry:((java.util.Map<?,?>)previous).entrySet())control.put(String.valueOf(entry.getKey()),entry.getValue());control.put("memory",memory);appendMemoryControlFactsR31(control,memory);control.put("resourceReason",resourceBlocked);control.put("resourceObservedElapsedMs",resourceChecked);control.put("taskFactsAreCached",true);control.put("lastControlAdmissionFailure",lastHealthControlFailureR31);return merged.withControl(control);
    }
    public RuntimeHealthSnapshot reconcileResearchHealthR31(String reason){
        synchronized(signal){if(cancelled||!"READY".equals(startupStateR342))return healthSnapshotR31();healthControlRequestsR31++;if(!healthProbePendingR31.compareAndSet(false,true))return healthSnapshotR31();}lastHealthControlReasonR31=RuntimeFaultEvidenceR31.clean(reason,128);
        try{healthControlExecutorR31().submit("health:"+owner,512,HEALTH_WORKING_ESTIMATE_R31,()->{try{
            RuntimeHealthSnapshot observed=captureHealthSnapshotR31(store.readable(),owner,IssueTimelineWriterR30.bootId(),System.currentTimeMillis(),SystemClock.elapsedRealtime(),isRunning()?"ALIVE_OWNER_RUNNING":"ALIVE_OWNER_DRAINING_OR_STOPPED",resourceBlocked);
            if(observed.lastArtifactHash!=null && store.contextForR26()!=null) {
                for(java.util.Map<String,Object> task:observed.tasksImmutable) {
                    if(observed.lastArtifactHash.equals(task.get("lastArtifactHash")) && task.get("artifactCommittedAt") instanceof Number
                            && Boolean.TRUE.equals(task.get("currentOwnerArtifact"))
                            && !"TIME_TICK".equals(task.get("workUnit"))) {
                        new com.ethk3.novaonepro.ServiceHeartbeatStore(store.contextForR26()).observeResearchArtifactR335(
                                (String)task.get("taskId"),observed.lastArtifactHash,((Number)task.get("artifactCommittedAt")).longValue());
                    }
                }
            }
            healthControlRunsR31++;lastHealthControlFailureR31=null;
            if(!cancelled){try{ResearchPoolR27.recoverOneR31(store,owner);synchronized(signal){signal.notifyAll();}reconcileStalledTasksR31(observed);}catch(RuntimeException controlFailure){lastHealthControlFailureR31=RuntimeFaultEvidenceR31.capture(controlFailure,"HEALTH_CONTROL").category;}}
            java.util.Map<String,Object> control=new java.util.LinkedHashMap<>();synchronized(signal){control.put("requestCount",healthControlRequestsR31);}control.put("observedControlRuns",healthControlRunsR31);control.put("taskRevocations",healthTaskRevokesR31);control.put("pendingActualDrains",drainingTasksR31.size());control.put("requestReason",lastHealthControlReasonR31);control.put("controlFailure",lastHealthControlFailureR31);
            control.put("currentRegistrationVerifiedR341", registrationVerifiedR341);
            control.put("currentResearchWorkersReadyR341", researchWorkersReadyR341 && !cancelled);
            control.put("nextClaimEligibleElapsedR341", nextClaimEligibleR341);
            control.put("claimWaitR341", claimWaitR341);
            control.put("memory",memoryBudgetR31.snapshot());appendMemoryControlFactsR31(control,memoryObservationR31);control.put("executor",healthControlExecutorR31().snapshot());control.put("workingEstimateBasis","128_BOUNDED_ROWS_WITH_CAPPED_TEXT_AND_MAP_ALLOWANCE_NOT_MEASURED_PEAK_OR_SQLITE_NATIVE");control.put("result","OBSERVATION_AND_CONTROL_REQUESTS_ONLY_NOT_RECOVERED_UNTIL_NEW_DURABLE_ARTIFACT");healthSnapshotR31=observed.withControl(control);
        }catch(RuntimeException sourceFailure){healthSnapshotR31=new RuntimeHealthSnapshot(owner,IssueTimelineWriterR30.bootId(),System.currentTimeMillis(),SystemClock.elapsedRealtime(),isRunning()?"ALIVE_OWNER_RUNNING":"ALIVE_OWNER_DRAINING_OR_STOPPED","UNKNOWN","HEALTH_SOURCE_UNAVAILABLE:"+sourceFailure.getClass().getSimpleName(),null,null,null,0,0,0,ResearchTaskRegistryR30R1.all().size(),0,java.util.Collections.emptyList());
        }catch(Error fatal){lastHealthControlFailureR31="HEALTH_CONTROL_FATAL:"+fatal.getClass().getSimpleName();healthSnapshotR31=new RuntimeHealthSnapshot(owner,IssueTimelineWriterR30.bootId(),System.currentTimeMillis(),SystemClock.elapsedRealtime(),isRunning()?"ALIVE_OWNER_RUNNING":"ALIVE_OWNER_DRAINING_OR_STOPPED","UNKNOWN",lastHealthControlFailureR31,null,null,null,0,0,0,ResearchTaskRegistryR30R1.all().size(),0,java.util.Collections.emptyList());throw fatal;
        }finally{healthProbePendingR31.set(false);}return null;});}catch(java.util.concurrent.RejectedExecutionException capacity){lastHealthControlFailureR31=RuntimeFaultEvidenceR31.clean(capacity.getMessage(),128);healthProbePendingR31.set(false);}
        return healthSnapshotR31();
    }
    private void cancelTaskComputationR31(Claim claim){
        if(claim.task.equals("legacy-generation"))LegacyGenerationR26.cancel(owner);
        else if(claim.task.equals("legacy-replay"))LegacyReplayContinuationR26.cancel(owner);
        CooperativeContinuationR26.requestTaskCancellationR31(owner,"starcore-r26-"+claim.task);ResearchPoolR27.cancelTaskHelpersR31(claim);
    }
    private void reconcileStalledTasksR31(RuntimeHealthSnapshot snapshot){
        java.util.Iterator<java.util.Map.Entry<String,Claim>> pending=drainingTasksR31.entrySet().iterator();
        while(pending.hasNext()){
            Claim old=pending.next().getValue();cancelTaskComputationR31(old);Claim executing=executingClaimR31;
            if(executing!=null&&executing.task.equals(old.task))continue;
            if(!CooperativeContinuationR26.isTaskTerminatedR31(owner,"starcore-r26-"+old.task)||!ResearchPoolR27.helpersTerminatedR31(old))continue;
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(controlContextR31("R31_HEALTH_R26_DRAINED"),db->{db.execSQL("UPDATE r26_task SET status='READY',wait_kind='HALF_OPEN',blocked_reason='ACTUAL_TASK_COMPUTATION_TERMINATED' WHERE task_id=? AND owner=? AND fence=? AND status='CANCELLING'",new Object[]{old.task,owner,old.fence+1});return 0;});ResearchPoolR27.clearTaskHelperCancellationR31(old);pending.remove();
        }
        RuntimeR27 runtime=r27;
        if(resourceBlocked!=null||Boolean.TRUE.equals(memoryControlFactsR31(memoryObservationR31).get("limitResearchParallelism")))return;
        for(java.util.Map<String,Object> task:snapshot.tasksImmutable){
            String id=(String)task.get("taskId"),state=(String)task.get("state"),artifact=(String)task.get("lastArtifactHash");long fence=((Number)task.get("fence")).longValue();
            if(!owner.equals(task.get("ownerEpoch")))continue;
            if(id.startsWith("r27-")&&runtime==null)continue;
            if(id.startsWith("r27-")&&state.equals("DRAINING_NOT_TERMINATED")&&runtime!=null){runtime.pool().reconcileTaskRecoveryR31(id,fence);continue;}
            if(!state.equals("STALLED"))continue;
            if(runtime!=null&&id.startsWith("r27-"))runtime.pool().wake(id);
            String previous=lastStalledArtifactR31.put(id,artifact);if(!java.util.Objects.equals(previous,artifact)||previous==null)continue;
            // A resumed long chunk must be able to finish. Repeated observation of the same durable
            // checkpoint wakes it but does not restart it every control interval.
            if(java.util.Objects.equals(lastRecoveryArtifactR31.get(id),artifact))continue;
            if(nextTaskRecoveryR31.getOrDefault(id,0L)>snapshot.sampleElapsedMs||drainingTasksR31.containsKey(id))continue;
            boolean revoked;
            if(id.startsWith("r27-")&&runtime!=null)revoked=runtime.pool().requestTaskRecoveryR31(id,fence,artifact,"STALLED_FIVE_PERIODS_TWO_OBSERVATIONS");
            else{
                Integer changed=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(controlContextR31("R31_HEALTH_R26_REVOKE"),db->{db.execSQL("UPDATE r26_task SET status='CANCELLING',fence=fence+1,lease_until=0,wait_kind='CANCELLED',blocked_reason='CONTROLLED_STALLED_TASK_RECOVERY' WHERE task_id=? AND owner=? AND fence=? AND status IN ('RUNNING','READY','YIELDED','BLOCKED') AND NOT EXISTS(SELECT 1 FROM r30r1_task_progress p WHERE p.task_id=r26_task.task_id AND p.artifact_identity IS NOT ?)",new Object[]{id,owner,fence,artifact});int rows;try(Cursor count=db.rawQuery("SELECT changes()",null)){rows=count.moveToFirst()?count.getInt(0):0;}if(rows==1)db.execSQL("UPDATE r31_task_lease SET deadline_elapsed_ms=0,next_elapsed_ms=0 WHERE task_id=? AND owner_epoch=? AND fence=?",new Object[]{id,owner,fence});return rows;});
                revoked=changed!=null&&changed==1;if(revoked){Claim old=new Claim(id,owner,fence,0);drainingTasksR31.put(id,old);cancelTaskComputationR31(old);}
            }
            if(revoked){healthTaskRevokesR31++;lastRecoveryArtifactR31.put(id,artifact);nextTaskRecoveryR31.put(id,snapshot.sampleElapsedMs+30_000);break;}
        }
    }
    public boolean isCpuLeaseHeld(){RuntimePowerLeaseR26 lease=powerLease;return lease!=null&&lease.isHeld();}
    public long cpuLeaseRenewals(){RuntimePowerLeaseR26 lease=powerLease;return lease==null?0:lease.renewals();}
    public static void requireFence(SQLiteDatabase db,Claim claim){try(Cursor c=db.rawQuery("SELECT 1 FROM r26_task t JOIN r26_session s ON s.session_id=t.owner JOIN r31_task_lease l ON l.task_id=t.task_id AND l.owner_epoch=t.owner AND l.fence=t.fence WHERE t.task_id=? AND t.owner=? AND t.fence=? AND t.status='RUNNING' AND l.boot_id=? AND l.deadline_elapsed_ms>? AND s.user_enabled=1 AND s.state='RUNNING'",new String[]{claim.task,claim.owner,String.valueOf(claim.fence),IssueTimelineWriterR30.bootId(),String.valueOf(SystemClock.elapsedRealtime())})){if(!c.moveToFirst())throw new IllegalStateException("R26_STALE_FENCE_OR_LEASE_OR_SESSION");}}
    static DatabaseCoordinator.WriteContext controlContextR31(String operation){return DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.RESEARCH_CONTROL,operation);}
    public static final String CLAIM_CAS_R31="UPDATE r26_task SET owner=?,fence=?,status='RUNNING',lease_until=?,last_served=? WHERE task_id=? AND owner IS ? AND fence=? AND status=?";
    static Claim claimWithinR31(SQLiteDatabase db,String task,String owner,String lane,Claim prepared){
        long wall=System.currentTimeMillis(),mono=SystemClock.elapsedRealtime();String boot=IssueTimelineWriterR30.bootId();
        try(Cursor s=db.rawQuery("SELECT 1 FROM r26_session WHERE session_id=? AND user_enabled=1 AND state='RUNNING'",new String[]{owner})){if(!s.moveToFirst())return null;}
        long fence,cursor;String beforeOwner,status;
        try(Cursor row=db.rawQuery("SELECT fence,cursor,owner,status FROM r26_task WHERE task_id=?",new String[]{task})){if(!row.moveToFirst())return null;fence=row.getLong(0);cursor=row.getLong(1);beforeOwner=row.getString(2);status=row.getString(3);}
        if(!java.util.Arrays.asList("READY","YIELDED","BLOCKED","RUNNING").contains(status))return null;
        long until=0,next=0;String leaseBoot="";
        // Android rawQuery binds each selectionArg with bindString, which rejects null.
        // A freshly registered task intentionally has no owner; keep that SQL NULL
        // distinct from both an empty owner and the literal string "null".
        String leaseOwnerPredicate=beforeOwner==null?"owner_epoch IS NULL":"owner_epoch IS ?";
        String[] leaseArgs=beforeOwner==null?new String[]{task,String.valueOf(fence)}:
                new String[]{task,beforeOwner,String.valueOf(fence)};
        try(Cursor lease=db.rawQuery("SELECT boot_id,deadline_elapsed_ms,next_elapsed_ms FROM r31_task_lease WHERE task_id=? AND "+leaseOwnerPredicate+" AND fence=?",leaseArgs)){if(lease.moveToFirst()){leaseBoot=lease.getString(0);until=lease.getLong(1);next=lease.getLong(2);}}
        if(prepared!=null){
            if(!owner.equals(beforeOwner)||prepared.fence!=fence||!boot.equals(leaseBoot)||until<=mono)throw new IllegalStateException("R31_STALE_PREPARED_LEASE");
        }else if(boot.equals(leaseBoot)&&(until>mono||next>mono))return null;
        long nextFence=prepared==null?fence+1:fence;
        db.execSQL(CLAIM_CAS_R31,new Object[]{owner,nextFence,wall+30_000,wall,task,beforeOwner,fence,status});
        try(Cursor changed=db.rawQuery("SELECT changes()",null)){if(!changed.moveToFirst()||changed.getInt(0)!=1)return null;}
        db.execSQL("INSERT OR REPLACE INTO r31_task_lease(task_id,owner_epoch,fence,boot_id,deadline_elapsed_ms,next_elapsed_ms) VALUES(?,?,?,?,?,0)",new Object[]{task,owner,nextFence,boot,mono+30_000});
        db.execSQL("UPDATE r31_task_control SET half_open_fence=? WHERE task_id=? AND half_open_owner=?",new Object[]{nextFence,task,owner});
        if(prepared!=null)return prepared;
        Claim result=new Claim(task,owner,nextFence,cursor,lane);
        if(SchemaR27.tableExists(db,"r30r1_task_progress"))try(Cursor artifact=db.rawQuery("SELECT artifact_identity FROM r30r1_task_progress WHERE task_id=?",new String[]{task})){if(artifact.moveToFirst())result.artifactAtClaimR31=artifact.getString(0);}
        return result;
    }
    static void releaseLeaseR31(SQLiteDatabase db,Claim claim,long nextDelay,boolean keepPrepared){
        long mono=SystemClock.elapsedRealtime();db.execSQL("UPDATE r31_task_lease SET deadline_elapsed_ms=?,next_elapsed_ms=? WHERE task_id=? AND owner_epoch=? AND fence=? AND boot_id=?",new Object[]{keepPrepared?mono+30_000:0,keepPrepared?0:mono+nextDelay,claim.task,claim.owner,claim.fence,IssueTimelineWriterR30.bootId()});
    }
    /** R31-B12-C01: the production startup schema owner as one journaled overlay-install upgrade (also run by the HOST upgrade matrix). */
    /** Prepare the complete original comparison before the startup writer. An
     * uncut legacy archive keeps its original equality path, including on a
     * fresh install before a keep directory has ever existed. */
    public static StartupCheckpointIdentityR31.Prepared prepareStartupCheckpointR31(DbStore store){
        SQLiteDatabase read=store.readable();
        if(!KeepArchiveRetirementR31.MODE.equals(KeepArchiveRetirementR31.mode(read,StartupCheckpointIdentityR31.SOURCE)))return null;
        if(!StartupCheckpointIdentityR31.ready(read))throw new DatabaseCoordinator.SchemaPendingR31("R31_STARTUP_CHECKPOINT","DECLARED_SOURCE_IDENTITY_NOT_READY");
        try{return StartupCheckpointIdentityR31.preparePreservingHotRowsR342(read,new java.io.File(store.contextForR26().getFilesDir(),"r31-keep"));}
        catch(CheckpointDependencyR341.SourceWait missing) {
            if (missing.state == CheckpointDependencyR341.State.CONFLICT)
                throw new IllegalStateException("R341_INTEGRITY_CHECKPOINT_SOURCE:" + missing.getMessage(), missing);
            throw new IllegalStateException("DEPENDENCY:R341_STARTUP_CHECKPOINT_SOURCE:" + missing.getMessage(), missing);
        }
        catch(java.io.IOException unavailable){throw new IllegalStateException("DEPENDENCY:R31_STARTUP_CHECKPOINT_ORIGINAL_COMPARISON",unavailable);}
    }
    public static SchemaDomainCoordinatorR926.UpgradeSpecR31 startupUpgradeSpecR31(String owner){return startupUpgradeSpecR31(owner,null);}
    public static SchemaDomainCoordinatorR926.UpgradeSpecR31 startupUpgradeSpecR31(String owner,StartupCheckpointIdentityR31.Prepared startup){
        // R31-B12-C01: the startup schema owner runs inside the overlay-install upgrade journal (PREPARE..CLEANUP,
        // protected roots verified inside the TRANSFORM commit). Steady starts re-enter only the idempotent owner.
        SchemaDomainCoordinatorR926.Step startupSchemaR31=db->{
            if (startup != null) ResearchRetentionStoreR30.preservePreparedStartupCheckpoint(db, startup);
            RuntimeSchemaR26.ensure(db);SchemaR27.ensure(db);ResearchRetentionStoreR30.ensureProtected(db,startup);SchemaDomainCoordinatorR926.migrateR31WarmPublication(db);
            // R27.1: tasks quarantined only by the fixed continuation-quantum bug get their normal retry back.
            // R31 inherited quarantines are recovered one fenced half-open probe at a time.
            registerSessionR34(db,owner);
            };
        return new SchemaDomainCoordinatorR926.UpgradeSpecR31("R26_RUNTIME_SCHEMA",SchemaR27.REVISION,
                BuildConfig.SOURCE_COMMIT_R26+"|"+ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256,SchemaDomainCoordinatorR926.PROTECTED_ROOTS_R31,
                SchemaDomainCoordinatorR926.UPGRADE_MIN_FREE_BYTES_R31,null,startupSchemaR31,null);
    }
    private static final Map<String, String> EXPECTED_TASKS_R341 = expectedTasksR341();
    private static final String REGISTRATION_R341 = "r341_current_task_registration";
    private volatile boolean registrationVerifiedR341;
    private volatile boolean researchWorkersReadyR341;

    private static Map<String, String> expectedTasksR341() {
        Map<String, String> tasks = new LinkedHashMap<>();
        for (String id : new String[]{"schema", "schema-base", "lifecycle-schema", "kernel", "shadow-recover", "evidence-recover", "evidence-quality", "sealed-planner", "su1-certificate", "su2-mainline", "su2-certificate", "qualification", "aggregate-evidence", "feedback", "seed-incumbent", "incumbent-forecast"}) tasks.put(id, "P1");
        for (String id : new String[]{"calibration", "legacy-generation", "legacy-replay", "warm-candidates", ColdRebirthR34.TASK, "publish-models", "live-model-training", "live-forecast-preparation", "foundry-su2", "foundry-su1", "ablation", "campaign-audit"}) tasks.put(id, "P2");
        tasks.put(MODERN_CONTINUITY_TASK, "P2");
        for (String id : new String[]{"artifact-retention", "archive", "retention", "diagnosis", "daily-close"}) tasks.put(id, "P3");
        for (int i = 1; i <= 16; i++) tasks.put(String.format(Locale.ROOT, "expert-E%02d", i), "P2");
        for (String id : RuntimeR27.taskIdsR341()) tasks.put(id, "R27");
        return Collections.unmodifiableMap(tasks);
    }

    static boolean declaresTaskR341(String task) { return EXPECTED_TASKS_R341.containsKey(task); }

    private static String registrationManifestR341() {
        Map<String, Object> manifest = new LinkedHashMap<>();
        for (Map.Entry<String, String> task : EXPECTED_TASKS_R341.entrySet()) {
            String id = task.getKey(), lane = task.getValue();
            String schema = "R27".equals(lane) ? "R27_BASE" : "schema".equals(id) ? "R26_RUNTIME_BASE" : "STRATEGY_STORAGE";
            if (ColdRebirthR34.TASK.equals(id)) schema = "COLD_REBIRTH_SCHEMA";
            if ("r27-atomnet-archive".equals(id)) schema = "ATOMNET_ARCHIVE_SCHEMA";
            if (MODERN_CONTINUITY_TASK.equals(id)) schema = "R811_RESEARCH_AND_CP12_OWNER_TABLES";
            String input = ColdRebirthR34.TASK.equals(id) ? "PRESERVED_PARENT_WITH_PIT_HISTORY"
                    : "r27-atomnet".equals(id) ? "PINNED_DATASET_AND_CHECKPOINT"
                    : "r27-replay-dataset".equals(id) || MODERN_CONTINUITY_TASK.equals(id) ? "CANONICAL_DRAW_HISTORY" : "TASK_SPECIFIC";
            manifest.put(id, Arrays.asList(lane, schema, input));
        }
        return JsonR27.write(manifest);
    }

    static void requireRegistrationR341(SQLiteDatabase db, String owner) {
        if (!SchemaR27.tableExists(db, REGISTRATION_R341))
            throw new DatabaseCoordinator.SchemaPendingR31("R341_SESSION", "REGISTRATION_RECEIPT_MISSING");
        try (Cursor status = db.rawQuery("SELECT r.manifest_hash,r.expected_count,s.user_enabled,s.state"
                + " FROM " + REGISTRATION_R341 + " r JOIN r26_session s ON s.session_id=r.session_id"
                + " WHERE r.session_id=?", new String[]{owner})) {
            if (!status.moveToFirst() || !StatsR27.sha256(registrationManifestR341()).equals(status.getString(0))
                    || status.getInt(1) != EXPECTED_TASKS_R341.size() || status.getInt(2) != 1 || !"RUNNING".equals(status.getString(3)))
                throw new DatabaseCoordinator.SchemaPendingR31("R341_SESSION", "REGISTRATION_INCOMPLETE:" + owner);
        }
        Map<String, String> missing = new LinkedHashMap<>(EXPECTED_TASKS_R341);
        String slots = String.join(",", Collections.nCopies(missing.size(), "?"));
        try (Cursor rows = db.rawQuery("SELECT task_id,lane FROM r26_task WHERE registered_at>0 AND task_id IN ("+slots+")",
                missing.keySet().toArray(new String[0]))) {
            while (rows.moveToNext()) {
                if (!rows.getString(1).equals(missing.remove(rows.getString(0))))
                    throw new IllegalStateException("R341_INTEGRITY_TASK_OWNER_MISMATCH:" + rows.getString(0));
            }
        }
        if (!missing.isEmpty()) throw new DatabaseCoordinator.SchemaPendingR31("R341_SESSION", "REGISTRATION_INCOMPLETE:" + missing.keySet());
    }

    static void registerSessionR34(SQLiteDatabase db,String owner) {
            RuntimeSchemaR26.bindCapabilitySource(db,ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256);long now=System.currentTimeMillis();
            // A new process has a new monotonic epoch. Leases remain wall-clock bounded and fenced.
            java.util.List<Object> interrupted=new java.util.ArrayList<>();
            try(Cursor previous=db.rawQuery("SELECT session_id,heartbeat,state FROM r26_session WHERE user_enabled=1 AND session_id<>? ORDER BY heartbeat DESC LIMIT 16",new String[]{owner})){while(previous.moveToNext()){java.util.Map<String,Object> gap=new java.util.LinkedHashMap<>();gap.put("sessionId",previous.getString(0));gap.put("lastPersistedHeartbeat",previous.getLong(1));gap.put("previousState",previous.getString(2));gap.put("recoveredAt",now);gap.put("unobservedIntervalMs",Math.max(0,now-previous.getLong(1)));gap.put("cause","UNKNOWN_PROCESS_OR_SERVICE_GAP_NOT_PROVEN_CONTINUOUS");interrupted.add(gap);}}
            java.util.Map<String,Object> recovery=new java.util.LinkedHashMap<>();recovery.put("version","R30_REPAIR_LIFECYCLE_1");recovery.put("newSession",owner);recovery.put("recoveredAt",now);recovery.put("interruptedSessions",interrupted);recovery.put("scope","Observed persisted gaps only. OEM force stop and killed-process time are not service uptime; resume uses durable artifacts and invalidates prior leases.");
            db.execSQL("INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES('r30-lifecycle','last-recovery',?,?)",new Object[]{JsonR27.write(recovery),now});
            db.execSQL("UPDATE r26_session SET state='INTERRUPTED',user_enabled=0 WHERE user_enabled=1 AND session_id<>?", new Object[]{owner});
            db.execSQL("UPDATE r31_task_lease SET deadline_elapsed_ms=0,next_elapsed_ms=0 WHERE owner_epoch<>? AND EXISTS("
                    + "SELECT 1 FROM r26_task t WHERE t.task_id=r31_task_lease.task_id AND t.owner=r31_task_lease.owner_epoch"
                    + " AND t.fence=r31_task_lease.fence AND t.status IN ('RUNNING','CANCELLING'))", new Object[]{owner});
            db.execSQL("UPDATE r26_task SET status='YIELDED',lease_until=0,fence=fence+1,owner=NULL WHERE status IN ('RUNNING','CANCELLING') AND owner IS NOT ?", new Object[]{owner});
            db.execSQL("INSERT OR REPLACE INTO r26_session VALUES(?,1,?,'RUNNING',?,coalesce((SELECT actual_progress FROM r26_session WHERE session_id=?),0))",new Object[]{owner,IssueTimelineWriterR30.bootId(),now,owner});
            for (Map.Entry<String, String> task : EXPECTED_TASKS_R341.entrySet()) {
                db.execSQL("INSERT OR IGNORE INTO r26_task(task_id,lane,mechanism,registered_at) VALUES(?,?,?,?)",
                        new Object[]{task.getKey(),task.getValue(),task.getKey(),now});
                db.execSQL("UPDATE r26_task SET registered_at=? WHERE task_id=? AND registered_at=0",
                        new Object[]{now,task.getKey()});
            }
            for(int i=1;i<=24;i++)registerCapability(db,String.format(Locale.ROOT,"F%02d",i),"FAMILY");
            for(int i=1;i<=16;i++)registerCapability(db,String.format(Locale.ROOT,"E%02d",i),"EXPERT");
            db.execSQL("UPDATE r26_task SET status='BLOCKED',blocked_reason='WAITING_SELF_CONTAINED_STRATEGY_STORAGE',next_at=0 WHERE task_id<>'schema' AND lane<>'R27' AND status NOT IN ('QUARANTINED','NEEDS_FIX','RUNNING','CANCELLING')");
            db.execSQL("CREATE TABLE IF NOT EXISTS " + REGISTRATION_R341
                    + "(session_id TEXT PRIMARY KEY,manifest_hash TEXT NOT NULL,expected_count INTEGER NOT NULL,registered_at INTEGER NOT NULL)");
            db.execSQL("INSERT OR REPLACE INTO " + REGISTRATION_R341 + " VALUES(?,?,?,?)",
                    new Object[]{owner,StatsR27.sha256(registrationManifestR341()),EXPECTED_TASKS_R341.size(),now});
    }
    private StartupStageJournalR341 startupJournal;
    private String startupAttempt;
    private volatile StartupAdmissionR24 admissionR24;

    /** Current process only. No disk read and no liveness/learning credit. */
    public static String startupWorkR24(){
        RuntimeCoordinatorR26 a=active;
        if(a==null||!a.isRunning()||"READY".equals(a.startupStateR342))return "";
        StartupAdmissionR24 gate=a.admissionR24;
        String work=gate==null?"":gate.current();
        return a==active&&a.isRunning()&&!"READY".equals(a.startupStateR342)?work:"";
    }
    private <T> T startupWriteR24(DatabaseCoordinator.WriteContext context,DatabaseCoordinator.WriteCallable<T> body){
        if(context.writeClass!=DatabaseCoordinator.WriteClass.MIGRATION||context.deadlineMonoMs!=0)
            throw new IllegalArgumentException("R24_STARTUP_CONTEXT");
        return admissionR24.run(context.operation,task->store.coordinatorForResearchR952()
                .runAtomicWriteOrThrowF01(context,task),body);
    }
    private void publishStartupR342(ServiceHeartbeatStore user, String state, String reason) {
        startupReasonR342 = reason;
        startupStateR342 = state;
        user.markResearchStartupR342(state, reason);
    }

    private <T> T startupStage(StartupStageJournalR341.Stage stage, java.util.function.Supplier<T> operation) {
        admissionR24.enter(stage);
        StartupStageJournalR341.Token phase = startupJournal.begin(owner, startupAttempt, stage, null);
        try {
            T result = operation.get();
            startupJournal.end(phase, StartupStageJournalR341.Outcome.VERIFIED, stage.name() + "_RETURNED", 0L);
            return result;
        } catch (RuntimeException | Error failure) {
            startupJournal.recordUncaught(phase, failure);
            throw failure;
        }
    }

    private void installCheckpointReaderPrerequisitesR341() {
        SQLiteDatabase db = store.readable();
        if (!KeepArchiveRetirementR31.MODE.equals(KeepArchiveRetirementR31.mode(db, StartupCheckpointIdentityR31.SOURCE))) return;
        if (!SchemaR27.tableExists(db, StartupCheckpointIdentityR31.SOURCE))
            throw new DatabaseCoordinator.SchemaPendingR31("R31_STARTUP_CHECKPOINT", "PROTECTED_SOURCE_TABLE_MISSING");
        if (!ResearchRetentionStoreR30.startupBootMarkerReadyR342(db)) {
            startupWriteR24(
                    DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION, "R342_STARTUP_BOOT_MARKER")
                            .withWorkload(0, 0, 1, 1, true),
                    tx -> { ResearchRetentionStoreR30.installStartupBootMarkerR342(tx); return null; });
        }
        for (int step = 0; step <= StartupCheckpointIdentityR31.ddlR31().length + 1; step++) {
            if (cancelled) throw new IllegalStateException("R34_STARTUP_CANCELLED");
            try { if (StartupCheckpointIdentityR31.ready(db)) return; }
            catch (DatabaseCoordinator.SchemaPendingR31 incomplete) { /* The schema owner compares the actual definition below. */ }
            LifecycleSchemaR31.Result result = startupWriteR24(
                    DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION, "R341_STARTUP_CHECKPOINT_GUARD")
                            .withWorkload(0, 0L, 1, 1, true),
                    LifecycleSchemaR31::advanceStartupCheckpointWithinMigration);
            if (result.ready && StartupCheckpointIdentityR31.ready(db)) return;
            await(20L);
        }
        throw new DatabaseCoordinator.SchemaPendingR31("R31_STARTUP_CHECKPOINT", "SOURCE_GUARD_UNFINISHED");
    }

    private String prepareStartupSchemaR34(DatabaseCoordinator.StartupRetentionTurnR343 ddlTurn) {
        StartupCheckpointIdentityR31.Prepared checkpoint = startupStage(StartupStageJournalR341.Stage.CHECKPOINT_PREPARE,
                () -> {
                    installCheckpointReaderPrerequisitesR341();
                    if (ResearchRetentionStoreR30.startupEvidenceReadBackR342(store.readable()) != null) return null;
                    return prepareStartupCheckpointR31(store);
                });
        if (checkpoint != null) {
            admissionR24.enter(StartupStageJournalR341.Stage.CHECKPOINT_PRESERVE);
            StartupStageJournalR341.Token phase = startupJournal.begin(owner, startupAttempt,
                    StartupStageJournalR341.Stage.CHECKPOINT_PRESERVE, null);
            try {
                DatabaseCoordinator.WriteContext context = DatabaseCoordinator.WriteContext.of(
                        DatabaseCoordinator.WriteClass.MIGRATION, "R34_STARTUP_CHECKPOINT")
                        .withWorkload(checkpoint.sourceRows, 64 * 1024L, 9, 0, true);
                startupWriteR24(context, db -> {
                    ResearchRetentionStoreR30.preservePreparedStartupCheckpoint(db, checkpoint);
                    return null;
                });
                String receipt = ResearchRetentionStoreR30.startupEvidenceReadBackR342(store.readable());
                if (receipt == null) throw new DatabaseCoordinator.SchemaPendingR31(
                        "R34_STARTUP_CHECKPOINT", "BOOT_RECEIPT_READBACK_PENDING");
                startupJournal.end(phase, StartupStageJournalR341.Outcome.COMMITTED, receipt, 0L);
            } catch (RuntimeException | Error unavailable) {
                startupJournal.recordUncaught(phase, unavailable);
                throw unavailable;
            }
        }
        startupStage(StartupStageJournalR341.Stage.RUNTIME_BASE, () -> {
            SchemaDomainCoordinatorR926.prepareResearchFunnelR344(store.readable(),store.coordinatorForResearchR952(),()->cancelled);
            if (cancelled) throw new IllegalStateException("R34_STARTUP_CANCELLED");
            if (RetentionMigrationR34.runtimeBaseCurrent(store.readable())) return 0;
            return admissionR24.run("R34_RUNTIME_BASE",store.coordinatorForResearchR952()::runRuntimeBaseMigrationR344,db -> {
                if (!RetentionMigrationR34.runtimeBaseCurrent(db)) {
                    RuntimeSchemaR26.ensure(db);
                    SchemaR27.ensure(db);
                }
                return 0;
            });
        });
        String retentionPlan = startupStage(StartupStageJournalR341.Stage.RETENTION_PLAN, () -> {
            String audited = RetentionMigrationR34.prepare(store, owner, () -> cancelled, () -> await(20),
                    startupJournal, startupAttempt, ddlTurn, admissionR24);
            if (cancelled || audited == null) throw new IllegalStateException("R34_STARTUP_CANCELLED");
            return audited;
        });
        startupStage(StartupStageJournalR341.Stage.CHECKPOINT_POST_MIGRATION, () ->
            startupWriteR24(
            DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION, "R34_STARTUP_CHECKPOINT_READY"),
            db -> { ResearchRetentionStoreR30.preserveAfterMigrationR34(db); return 0; }));
        return retentionPlan;
    }
    /** Startup may spend several turns preparing SU1 while a backlog blocks
     * regular research. Only these additive journal domains are needed to
     * record faults. Never stamp the rest of the startup migration here. */
    static boolean recoverDrainSchemaR24(DbStore store){
        if(DatabaseCoordinator.startupOwnerBusyR24())return false;
        DatabaseCoordinator owner=store.coordinatorForResearchR952();
        try(DatabaseCoordinator.StartupRetentionTurnR343 turn=owner.startupRetentionTurnR343()){
            if(!turn.acquire()||DatabaseCoordinator.startupOwnerBusyR24())return false;
            return Boolean.TRUE.equals(owner.runAtomicWriteOrThrowF01(
                    DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"R26_RUNTIME_SCHEMA"),db->{
                SchemaDomainCoordinatorR926.migrateR31Observations(db);
                SchemaDomainCoordinatorR926.migrateR31WriteProtocol(db);
                return true;
            }));
        }
    }

    private long nextTeacherBindingRetryR342;

    private volatile boolean teacherReadBackR24;
    private void ensureTeacherBindingR342(){
        if(teacherReadBackR24 && FamilyRegistryR26.dependencyR31("F23").isEmpty())return;
        long now=SystemClock.elapsedRealtime();
        if(now<nextTeacherBindingRetryR342)return;
        nextTeacherBindingRetryR342=now+60_000L;
        try{
            LegacyTeacherOwnerR26.registerRuntimeR24(store);
            teacherReadBackR24=true;
            store.trySetTelemetryStatesR77(java.util.Collections.singletonMap("r26_teacher_blocked",""));
        }catch(RuntimeException blocked){
            Error fatal=FailureDispositionR31.processFatalCause(blocked);
            if(fatal!=null)throw fatal;
            android.util.Log.w("STARCORE_R26","Original F23 teacher remains unavailable",blocked);
            String detail=blocked.getClass().getSimpleName()+":"+java.util.Objects.toString(blocked.getMessage(),"");
            store.trySetTelemetryStatesR77(java.util.Collections.singletonMap("r26_teacher_blocked",
                    detail.substring(0,Math.min(240,detail.length()))));
        }
    }

    private void initialize(){
        // The live Context is an explicit authority for this private directory.
        // A missing directory is never invented by a read-side SQLite pathname.
        java.io.File keepDirectoryR31=new java.io.File(store.contextForR26().getFilesDir(),"r31-keep");
        if(keepDirectoryR31.isDirectory())try{KeepMigrationStoreR31.registerLiveRoot(store.readable(),keepDirectoryR31);}
        catch(java.io.IOException invalidRoot){throw new IllegalStateException("DEPENDENCY:R31_KEEP_LIVE_ROOT",invalidRoot);}
        // R30-B00-03: retire R29 CP07-CP16 Root triggers / independent RP before any worker starts (idempotent, no-op on CP06 data).
        try{String foldR30=R29FoldBackR30.run(store);if(!"NONE".equals(foldR30))android.util.Log.i("STARCORE_R30","R29 fold-back "+foldR30);}
        catch(Exception foldFailedR30){
            Error fatal=FailureDispositionR31.processFatalCause(foldFailedR30);
            if(fatal!=null)throw fatal;
            android.util.Log.e("STARCORE_R30","R29 fold-back incomplete; research waits for recovery",foldFailedR30);
            store.setState("r30_foldback_error",String.valueOf(foldFailedR30));
            // Use the existing startup retry. Starting a worker here could
            // consume a copied prefix while the previous route is still live.
            var pending=new DatabaseCoordinator.SchemaPendingR31("R30_FOLDBACK_STATE","ROUTE_UNVERIFIED");
            pending.initCause(foldFailedR30);
            throw pending;
        }
        ensureTeacherBindingR342();
        try (DatabaseCoordinator.StartupRetentionTurnR343 ddlTurn =
                     store.coordinatorForResearchR952().startupRetentionTurnR343()) {
            if (!ddlTurn.acquire()) {
                if (Thread.currentThread().isInterrupted()) throw new IllegalStateException("R34_STARTUP_CANCELLED");
                throw new DatabaseCoordinator.SchemaPendingR31("R34_STARTUP", "WAIT_EXISTING_LEGACY_DDL_SLICE");
            }
            initializeProtectedRuntimeR343(ddlTurn);
        }
        retentionProtectionReadyR31=true;
        ReplayBurstSchedulerSU1.cancel(store.contextForR26());
    }
    private void initializeProtectedRuntimeR343(DatabaseCoordinator.StartupRetentionTurnR343 ddlTurn) {
        // Keep the accepted proof and the registration that consumes it in one
        // schema turn. SQLite writes still enter their individual original transactions.
        String retentionPlan = prepareStartupSchemaR34(ddlTurn);
        SchemaDomainCoordinatorR926.UpgradeSpecR31 original=startupUpgradeSpecR31(owner,null);
        SchemaDomainCoordinatorR926.UpgradeSpecR31 upgradeR31=new SchemaDomainCoordinatorR926.UpgradeSpecR31(
            original.id,original.revision,original.contractHash,original.roots,original.requiredFreeBytes,
            original.disk,db->{
                if(!RetentionMigrationR34.runtimeBaseCurrent(db))
                    SchemaDomainCoordinatorR926.migrateR31WarmPublication(db);
                registerSessionR34(db,owner);
                RetentionMigrationR34.sealRuntimeBase(db, retentionPlan);
            },original.cleanup);
        admissionR24.enter(StartupStageJournalR341.Stage.UPGRADE_TRANSFORM);
        StartupStageJournalR341.Token upgrade = startupJournal.begin(owner, startupAttempt,
                StartupStageJournalR341.Stage.UPGRADE_TRANSFORM, original.contractHash);
        SchemaDomainCoordinatorR926.UpgradeOutcomeR31 upgradedR31;
        try{upgradedR31=SchemaDomainCoordinatorR926.runUpgradeR31(null,(label,body)->startupWriteR24(
                DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,label),db->{body.run(db);return 0;}),upgradeR31);}
        catch (RuntimeException | Error failure) { startupJournal.recordUncaught(upgrade, failure); throw failure; }
        catch (Exception failure) {
            startupJournal.recordUncaught(upgrade, failure);
            throw new IllegalStateException("R31_UPGRADE_FAILED", failure);
        }
        if ("BLOCKED_LOW_DISK".equals(upgradedR31.state)) {
            startupJournal.end(upgrade, StartupStageJournalR341.Outcome.WAIT_RESOURCE, "BLOCKED_LOW_DISK", 0L);
            throw new IllegalStateException("R31_UPGRADE_BLOCKED_LOW_DISK:DEPENDENCY");
        }
        startupJournal.end(upgrade, StartupStageJournalR341.Outcome.VERIFIED, upgradedR31.state, 0L);
        startupStage(StartupStageJournalR341.Stage.SESSION_REGISTER, () -> {
            requireRegistrationR341(store.readable(), owner);
            registrationVerifiedR341 = true;
            return null;
        });
    }
    private static void registerCapability(SQLiteDatabase db,String id,String kind){
        String implementation=kind.equals("EXPERT")?ExpertWorkshopR26.implementation(id):FamilyRegistryR26.implementation(id);String state=implementation.isEmpty()?"BLOCKED":"EXECUTABLE";
        String reason=kind.equals("EXPERT")&&!implementation.isEmpty()?"Concrete resumable paired experiment or evidence audit; full proposal and expert acceptance pending":implementation.isEmpty()?"Full R26 mechanism integration and decisive experiments pending; no fallback substituted":"Concrete numerical kernel registered; complete family experiments and natural quality pending";
        db.execSQL("INSERT OR REPLACE INTO r26_capability(mechanism,kind,implementation,state,reason,last_progress) VALUES(?,?,?,?,?,coalesce((SELECT last_progress FROM r26_capability WHERE mechanism=?),0))",new Object[]{id,kind,implementation,state,reason,id});
    }
    static Cursor claimableLaneTasksR335(SQLiteDatabase db,String lane,boolean schemaOnly,String boot,long nowElapsed) {
        String sql = "SELECT t.task_id FROM r26_task t WHERE t.lane=? AND t.status IN ('READY','YIELDED','BLOCKED','RUNNING')"
                + " AND NOT EXISTS (SELECT 1 FROM r31_task_lease l WHERE l.task_id=t.task_id AND l.owner_epoch IS t.owner"
                + " AND l.fence=t.fence AND l.boot_id=? AND (l.deadline_elapsed_ms>? OR l.next_elapsed_ms>?))";
        if (schemaOnly) sql += " AND t.task_id='schema'";
        sql += " ORDER BY t.last_served,t.task_id";
        if (!lane.equals("P2")) sql += " LIMIT 1";
        String elapsed = Long.toString(nowElapsed);
        return db.rawQuery(sql,new String[]{lane,boot,elapsed,elapsed});
    }
    private boolean lifecycleReadyR335;
    private long nextModernContinuityTurnElapsed;
    private Claim claim(){
        // R27-008: right after a new draw the incumbent forecast for the next target is prepared first, so the
        // freeze is a small write long before the open time instead of INCUMBENT_MISSING_AFTER_OPEN.
        if(strategyStorageReady){long seq=latestSequence();if(seq>0&&seq!=lastIncumbentSeq){Claim first=claimTask("incumbent-forecast","P1");if(first!=null){lastIncumbentSeq=seq;return first;}}}
        long now = SystemClock.elapsedRealtime();
        if (strategyStorageReady && store.coordinatorForResearchR952().isR811ResearchSchemaReady()
                && now >= nextModernContinuityTurnElapsed) {
            nextModernContinuityTurnElapsed = now + 1000L;
            Claim modern = claimTask(MODERN_CONTINUITY_TASK, "P2");
            if (modern != null) return modern;
        }
        // R30-B01-06: once per scheduling round, a ready task that TaskLivenessR30 classifies STALLED is claimed first.
        if(strategyStorageReady&&stallRoundR30++%SLOTS.length==0){Claim boosted=claimStalledR30();if(boosted!=null)return boosted;}
        // Dependency-blocked tasks are not ready work. Polling forty of them between migration
        // units made a fresh installation spend minutes without reaching its first model sample.
        if (strategyStorageReady && !lifecycleReadyR335 && stallRoundR30 % SLOTS.length == 2) {
            Claim migration = claimTask("lifecycle-schema","P1");
            if (migration != null) return migration;
        }
        for(int attempt=0;attempt<SLOTS.length;attempt++){
            String lane=attempt==0&&service.needsP2()?"P2":SLOTS[slot++%SLOTS.length];
            Claim result=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(controlContextR31("R26_TASK_CLAIM"),db->{
                String id=null;
                int liveModels=1;if(lane.equals("P2")&&strategyStorageReady)try(Cursor count=db.rawQuery("SELECT count(*) FROM r26_live_model WHERE status='ACTIVE'",null)){if(count.moveToFirst())liveModels=Math.max(1,count.getInt(0));}
                Set<String> unserved=new HashSet<>();if(lane.equals("P2")&&strategyStorageReady)try(Cursor capabilities=db.rawQuery("SELECT mechanism FROM r26_capability WHERE last_progress=0 AND implementation<>''",null)){while(capabilities.moveToNext())unserved.add(capabilities.getString(0));}
                int bestPriority=Integer.MAX_VALUE;double best=Double.POSITIVE_INFINITY;
                try(Cursor c=claimableLaneTasksR335(db,lane,!strategyStorageReady,IssueTimelineWriterR30.bootId(),SystemClock.elapsedRealtime())){
                    while(c.moveToNext()){double score=lane.equals("P2")?service.score(c.getString(0),CapabilityServiceR26.weight(c.getString(0),FamilyRegistryR26.EXECUTABLE.size(),liveModels)):0;int priority=lane.equals("P2")&&CapabilityServiceR26.firstService(c.getString(0),unserved)?0:1;if(priority<bestPriority||priority==bestPriority&&score<best){id=c.getString(0);best=score;bestPriority=priority;}}
                }
                if(id==null)return null;
                return claimWithinR31(db,id,owner,lane,null);
            });if(result!=null)return result;
        }return null;
    }
    private long stallRoundR30,stallFactsCheckedR30;private boolean stallFactsR30;
    private volatile long nextClaimEligibleR341;
    private volatile String claimWaitR341 = "";
    /** R30-B01-06: STALLED = pending>0 and >=5 draws since the task's last commit (TaskLivenessR30). Without the
     * pending/last_committed_seq facts every task is UNKNOWN, so nothing is boosted (no guessed stall). */
    private Claim claimStalledR30(){
        final long latest=latestSequence();if(latest<0)return null;
        if(!ResearchStoreR30R1.ready(store.readable()))return null;
        return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(controlContextR31("R26_TASK_CLAIM"),db->{
            long now=System.currentTimeMillis();
            try(Cursor c=db.rawQuery("SELECT t.task_id,t.fence,t.cursor,t.lane,t.status,coalesce(t.blocked_reason,''),p.pending,p.last_commit_clock_ordinal FROM r26_task t JOIN r30r1_task_progress p ON p.task_id=t.task_id WHERE t.lane<>'R27' AND t.status IN ('READY','YIELDED','BLOCKED') AND p.pending IS NOT NULL AND p.last_commit_clock_ordinal IS NOT NULL AND p.owner_version=? ORDER BY t.last_served,t.task_id",new String[]{ResearchTaskRegistryR30R1.VERSION})){
                while(c.moveToNext()){
                    String reason=c.getString(5);long seq=c.getLong(7);
                    TaskLivenessR30.State st=TaskLivenessR30.classify(c.getLong(6),seq<0?-1:Math.max(0,latest-seq),reason.startsWith("DEPENDENCY")||reason.startsWith("WAITING_"),reason.contains("WAITING_NEW_DRAW"),false);
                    if(st!=TaskLivenessR30.State.STALLED)continue;
                    String id=c.getString(0);long fence=c.getLong(1)+1,cursor=c.getLong(2);String lane=c.getString(3);
                    Claim result=claimWithinR31(db,id,owner,lane,null);if(result!=null)return result;
                }
            }
            return null;
        });
    }
    private long latestSequence(){try{Models.Draw latest=store.getLatestDraw();return latest==null||!TargetIssueResolver.isValid(latest.issue)?-1:TargetIssueResolver.sequenceOrdinalSU1(latest.issue);}catch(RuntimeException e){return -1;}}
    private Claim claimTask(String task,String lane){
        return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(controlContextR31("R27_PRIORITY_CLAIM"),db->{long now=System.currentTimeMillis();
            try(Cursor c=db.rawQuery("SELECT fence,cursor FROM r26_task WHERE task_id=? AND status IN ('READY','YIELDED','BLOCKED')",new String[]{task})){
                if(!c.moveToFirst())return null;long fence=c.getLong(0)+1,cursor=c.getLong(1);
                return claimWithinR31(db,task,owner,lane,null);}});
    }
    public RuntimeR27 r27(){return r27;}
    private void run(){
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        com.ethk3.novaonepro.StallStacksR27.start();
        try{
            ServiceHeartbeatStore user=new ServiceHeartbeatStore(store.contextForR26());if(!user.isUserEnabled()){cancelled=true;return;}
            powerLease=new RuntimePowerLeaseR26(store.contextForR26(),owner);powerLease.keepAlive();
            startupJournal = StartupStageJournalR341.open(store.contextForR26(), "research");
            startupJournal.bindDatabaseR35(com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()));
            startupJournal.recoverOpenAttempts(IssueTimelineWriterR30.bootId(), ProcessBootIdentityR906.id());
            admissionR24=new StartupAdmissionR24(()->cancelled||!user.isUserEnabled(),this::await);
            publishStartupR342(user, "STARTING", "OWNER_INITIALIZATION");
            boolean initialized = false;
            String dependency = initialStartupDependencyR342;
            int unchangedWaits=0;
            while (!cancelled && !initialized) {
                if (!user.isUserEnabled()) { cancelled = true; break; }
                // This owner has no DDL turn, writer, journal token or transaction yet.
                // A new boot can coincide with the initial draw. Let the active owner
                // publish first, then recheck user enablement and cancellation as usual.
                if (DatabaseCoordinator.startupOwnerBusyR24()) {
                    admissionR24.priority();
                    await(20L);
                    continue;
                }
                powerLease.keepAlive();
                admissionR24.begin();
                startupAttempt = java.util.UUID.randomUUID().toString();
                StartupStageJournalR341.Token attempt = startupJournal.begin(owner, startupAttempt,
                        StartupStageJournalR341.Stage.OWNER_BEGIN, dependency);
                try {
                    initialize();
                    startupJournal.end(attempt, StartupStageJournalR341.Outcome.VERIFIED, "SESSION_READ_BACK", 0L);
                    initialized = true;
                } catch (RuntimeException | Error retry) {
                    startupJournal.recordUncaught(attempt, retry);
                    StartupStageJournalR341.Outcome startupOutcome = StartupStageJournalR341.classify(retry);
                    FailureDispositionR31.Decision disposition = FailureDispositionR31.classify(retry);
                    String detail=StartupAdmissionR24.detail(retry,disposition.category,String.valueOf(disposition.commitOutcome));
                    admissionR24.rejected(detail);
                    publishStartupR342(user, startupOutcome.name(),detail);
                    if (startupOutcome == StartupStageJournalR341.Outcome.FATAL
                            || startupOutcome == StartupStageJournalR341.Outcome.BUG) throw retry;
                    if (startupOutcome == StartupStageJournalR341.Outcome.INTERRUPTED) {
                        cancelled = true;
                        break;
                    }
                    RuntimeFaultEvidenceR31 startupFault = RuntimeFaultEvidenceR31.capture(retry, "R26_STARTUP");
                    android.util.Log.w("STARCORE_R26", "initialization " + startupOutcome + " " + disposition.category
                            + " " + startupFault.operation + "/" + startupFault.phase + " "
                            + RuntimeFaultEvidenceR31.clean(startupFault.causeChainJson, 800));
                    // Preserve the next owner retry of the guarded, idempotent startup steps.
                    String observed=startupDependencyRevisionR342(store);
                    if (!observed.equals(dependency)) unchangedWaits=0;
                    dependency=observed;
                    long delay=SchemaUnitPlanR34.retryDelayMs(SchemaUnitPlanR34.Wait.WRITER_BUSY,unchangedWaits);
                    unchangedWaits=Math.min(5,unchangedWaits+1);
                    await(delay);
                    if (!cancelled) {
                        observed=startupDependencyRevisionR342(store);
                        if (!observed.equals(dependency)) unchangedWaits=0;
                        dependency=observed;
                    }
                }
            }
            // R27-003/009: DbStore → P0 (service) → research scheduler. The R27 pool owns the R27 tasks.
            if (!cancelled) startupStage(StartupStageJournalR341.Stage.OWNER_READY, () -> {
                RuntimeR27 runtime = new RuntimeR27(store, owner);
                r27 = runtime;
                runtime.start();
                researchWorkersReadyR341 = RuntimeR27.active() == runtime;
                if (researchWorkersReadyR341 && registrationVerifiedR341) publishStartupR342(user, "READY", "SESSION_AND_WORKERS_OBSERVED");
                return null;
            });
            while(!cancelled){
            if(!user.isUserEnabled()){cancelled=true;break;}powerLease.keepAlive();
            resources();if(SystemClock.elapsedRealtime()-lastOwnerHealthRequestR31>=5000){lastOwnerHealthRequestR31=SystemClock.elapsedRealtime();reconcileResearchHealthR31("OWNER_FIVE_SECOND_CONTROL_TICK");}CooperativeContinuationR26.reapTerminated();ResearchPoolR27.recoverOneR31(store,owner);
            RuntimeR27 pool=r27;if(pool!=null)pool.pool().setResource(resourceBlocked);
            if(preempt()){try{sessionBlocked(resourceBlocked==null?"STOPPING":resourceBlocked);}catch(RuntimeException busy){android.util.Log.w("STARCORE_R26","blocked receipt retry",busy);}await(250);continue;}
            try{sessionBlocked(null);}catch(RuntimeException busy){android.util.Log.w("STARCORE_R26","session status retry",busy);}
            long remainingClaimWait = nextClaimEligibleR341 - SystemClock.elapsedRealtime();
            if (remainingClaimWait > 0L) { await(Math.min(250L, remainingClaimWait)); continue; }
            Claim claim;
            try {
                claim = claim();
                claimWaitR341 = "";
                nextClaimEligibleR341 = 0L;
            } catch (RuntimeException failure) {
                FailureDispositionR31.Decision disposition = FailureDispositionR31.classify(failure);
                if (disposition.disposition == FailureDispositionR31.Disposition.FAULT
                        || disposition.disposition == FailureDispositionR31.Disposition.FATAL) throw failure;
                claimWaitR341 = disposition.category;
                nextClaimEligibleR341 = SystemClock.elapsedRealtime() + 250L;
                android.util.Log.w("STARCORE_R26", "dispatch waiting " + claimWaitR341);
                continue;
            }
            if(claim==null){await(250);continue;}long start=SystemClock.elapsedRealtime(),cpu=SystemClock.currentThreadTimeMillis();long delta=0;String reason=null;Throwable failed=null;
            try{executingClaimR31=claim;WRITING_CLAIM.set(claim);BudgetTokenSU1 budget=new BudgetTokenSU1((int)CooperativeContinuationR26.SLICE_MS,3000000,this::preempt);ExecutionBudgetR26.enter(budget);delta=execute(claim,budget);reason=claim.reason;}
            catch(BudgetTokenSU1.Yield yield){reason=resourceBlocked!=null?resourceBlocked:"SLICE_BUDGET";}
            catch(Exception failure){Error processFatal=FailureDispositionR31.processFatalCause(failure);if(processFatal!=null)throw processFatal;failed=failure;FailureDispositionR31.Decision disposition=FailureDispositionR31.classify(failure);reason=disposition.category;if(disposition.disposition==FailureDispositionR31.Disposition.CANCELLED&&Thread.currentThread().isInterrupted())cancelled=true;}
            finally{ExecutionBudgetR26.leave();WRITING_CLAIM.remove();executingClaimR31=null;}
            // R27-006: a real wait kind instead of the blanket DATA_NOT_READY.
            final WaitKindR27.Wait wait=WaitKindR27.classify(delta,reason,failed,claim.cursor,latestSequence(),resourceBlocked,false);
            final String waitStack=failed==null?null:ResearchPoolR27.stack(failed);final Throwable sliceFailure=failed;
            if(failed!=null)reason=failed.getClass().getSimpleName()+":"+String.valueOf(failed.getMessage());else if(reason==null&&delta==0)reason=wait.blockedReason();
            final long work=delta,nextCursor=claim.completedEventCursor>=0?claim.completedEventCursor:claim.cursor+delta,elapsed=SystemClock.elapsedRealtime()-start,cpuMs=Math.max(0,SystemClock.currentThreadTimeMillis()-cpu)+claim.workerCpuMillis;final String blocked=elapsed>2*CooperativeContinuationR26.SLICE_MS?"CAPACITY_FAIL:UNSLICED_KERNEL:"+elapsed+"ms|"+reason:reason;
            if(elapsed>2*CooperativeContinuationR26.SLICE_MS)android.util.Log.w("STARCORE_R26","task="+claim.task+"|wallMs="+elapsed+"|cpuMs="+cpuMs+"|"+blocked);
            service.served(claim.task,claim.lane,cpuMs);
            boolean taskReceiptCommittedR31=recordClaimR31(claim,work,nextCursor,cpuMs,elapsed,blocked,wait,sliceFailure);
            ResearchPoolR27.observeAttemptR31(store,claim.task,claim.owner,claim,"COMPUTE_OR_PUBLISH",sliceFailure,work,cpuMs,taskReceiptCommittedR31,wait.kind,false);
            // Empty maintenance work waits for its next data event, never spins to fabricate progress.
            if(delta==0)await(10);
        }}catch(Exception failure){android.util.Log.e("STARCORE_R26","runtime blocked",failure);try{store.setState("r26_runtime_error",failure.toString());}catch(Exception ignored){}}
        finally{beginStopR31();}
    }
    private boolean recordClaimR31(Claim claim,long work,long nextCursor,long cpuMs,long elapsed,String blocked,WaitKindR27.Wait wait,Throwable failure){
        try{store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(controlContextR31("R26_TASK_RECEIPT"),db->{
            requireFence(db,claim);long now=System.currentTimeMillis();FailureDispositionR31.Decision disposition=failure==null?null:FailureDispositionR31.classify(failure);
            String status=blocked==null||blocked.startsWith("COOPERATIVE")?"YIELDED":"BLOCKED";
            if(disposition!=null&&disposition.requiresCommitResolution)status="COMMIT_UNCERTAIN";
            if(disposition!=null&&disposition.disposition==FailureDispositionR31.Disposition.FATAL)status="NEEDS_FIX";
            db.execSQL("UPDATE r26_task SET cursor=CASE WHEN ?>0 THEN max(cursor,?) ELSE cursor END,status=?,lease_until=0,next_at=?,blocked_reason=?,last_progress=CASE WHEN ?>0 THEN ? ELSE last_progress END,steps=steps+CASE WHEN ?>0 THEN 1 ELSE 0 END,last_cpu_ms=?,wait_kind=?,wait_detail=?,wait_since=CASE WHEN wait_kind=? THEN wait_since ELSE ? END,first_progress_at=CASE WHEN first_progress_at=0 AND ?>0 THEN ? ELSE first_progress_at END WHERE task_id=? AND owner=? AND fence=? AND status='RUNNING'",new Object[]{work,nextCursor,status,now+(work>0?0:1000),blocked,work,now,work,cpuMs,wait.kind,wait.detail,wait.kind,now,work,now,claim.task,claim.owner,claim.fence});
            try(Cursor changed=db.rawQuery("SELECT changes()",null)){if(!changed.moveToFirst()||changed.getInt(0)!=1)throw new IllegalStateException("R31_STALE_RECEIPT_IGNORED");}
            releaseLeaseR31(db,claim,work>0?0:1000,false);
            if(disposition!=null&&disposition.consumesFaultBudget())ResearchPoolR27.recordFaultBudgetR31(db,claim,failure,now);
            if(failure==null)ResearchPoolR27.recordDurableRecoveryR31(db,claim);
            db.execSQL("INSERT INTO r26_progress(task_id,fence,cursor_before,cursor_after,cpu_ms,blocked_reason,recorded_at) VALUES(?,?,?,?,?,?,?)",new Object[]{claim.task,claim.fence,claim.cursor,nextCursor,cpuMs,blocked,now});
            db.execSQL("DELETE FROM r26_progress WHERE receipt_id<(SELECT max(receipt_id)-4096 FROM r26_progress)");
            ServiceTotalsR26.record(db,owner,cpuMs,elapsed,elapsed>2*CooperativeContinuationR26.SLICE_MS);
            db.execSQL("UPDATE r26_session SET heartbeat=?,actual_progress=actual_progress+? WHERE session_id=?",new Object[]{now,work,owner});return 0;
        });return true;}catch(RuntimeException receipt){if(FailureDispositionR31.classify(receipt).disposition!=FailureDispositionR31.Disposition.STALE_OWNER)android.util.Log.w("STARCORE_R31","R26 task receipt deferred: "+receipt.getClass().getSimpleName());return false;}
    }
    private volatile RuntimeR27 drainingRuntimeR31;private volatile String stopStateR31="RUNNING",stopCacheReleaseFailureR31;
    private void beginStopR31(){
        synchronized(signal){cancelled=true;}RuntimeR27 runtime=r27;drainingRuntimeR31=runtime;r27=null;if(runtime!=null)runtime.close();
        LegacyGenerationR26.cancel(owner);LegacyReplayContinuationR26.cancel(owner);TaskContinuationR26.cancel(owner);
        // This is the dedicated owner cleanup boundary. Preserve cancellation everywhere else; clear only so
        // the fenced session revocation is allowed to acquire its own short writer transaction.
        boolean interrupted=Thread.interrupted();
        try{store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(controlContextR31("R26_SESSION_STOP"),db->{
            db.execSQL("UPDATE r26_session SET state='DRAINING',user_enabled=0,heartbeat=? WHERE session_id=?",new Object[]{System.currentTimeMillis(),owner});
            db.execSQL("UPDATE r26_task SET status='CANCELLING',lease_until=0,fence=fence+1 WHERE owner=? AND status='RUNNING'",new Object[]{owner});
            db.execSQL("UPDATE r31_task_lease SET deadline_elapsed_ms=0 WHERE owner_epoch=?",new Object[]{owner});return 0;
        });}catch(RuntimeException unavailable){android.util.Log.w("STARCORE_R31","session revocation unacknowledged; old owner still cannot be replaced");}
        long end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        boolean r26Stopped=CooperativeContinuationR26.awaitOwnerStopped(owner,Math.max(0,(end-System.nanoTime())/1_000_000L));
        boolean poolStopped=runtime==null||runtime.pool().awaitResourcesTerminatedR31(Math.max(0,(end-System.nanoTime())/1_000_000L));
        stopStateR31=r26Stopped&&poolStopped?"DRAINING_CACHE_RELEASE_PENDING":"DRAINING_NOT_TERMINATED";
        RuntimePowerLeaseR26 lease=powerLease;if(lease!=null)lease.close();
        if(interrupted)Thread.currentThread().interrupt();
        STOP_REAPER_R31.schedule(()->finishStopR31(),100,java.util.concurrent.TimeUnit.MILLISECONDS);
    }
    private static final java.util.concurrent.ScheduledExecutorService STOP_REAPER_R31=java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r->{Thread thread=new Thread(r,"starcore-r31-session-controller");thread.setDaemon(true);return thread;});
    private void finishStopR31(){
        if(worker.isAlive()||healthProbePendingR31.get()||!healthControlExecutorR31().ownerTerminated("health:"+owner)||!CooperativeContinuationR26.awaitOwnerStopped(owner,0)||drainingRuntimeR31!=null&&!drainingRuntimeR31.pool().resourcesTerminatedR31()){
            stopStateR31="DRAINING_NOT_TERMINATED";STOP_REAPER_R31.schedule(()->finishStopR31(),1,java.util.concurrent.TimeUnit.SECONDS);return;
        }
        try{
            RuntimeR27 runtime=drainingRuntimeR31;
            if(runtime!=null&&!runtime.releaseTerminatedCachesR31()){stopStateR31="DRAINING_CACHE_RELEASE_PENDING";STOP_REAPER_R31.schedule(()->finishStopR31(),1,java.util.concurrent.TimeUnit.SECONDS);return;}
            stopCacheReleaseFailureR31=null;
        }catch(RuntimeException releaseFailure){Error fatal=FailureDispositionR31.processFatalCause(releaseFailure);if(fatal!=null)throw fatal;stopCacheReleaseFailureR31=RuntimeFaultEvidenceR31.clean(releaseFailure.getClass().getSimpleName()+":"+releaseFailure.getMessage(),256);stopStateR31="DRAINING_CACHE_RELEASE_FAILED";STOP_REAPER_R31.schedule(()->finishStopR31(),1,java.util.concurrent.TimeUnit.SECONDS);return;}
        stopStateR31="TERMINATED";synchronized(RuntimeCoordinatorR26.class){if(active==this)active=null;}if(closeStore)store.close();
    }
    private boolean resourcesTerminatedR31(){return !worker.isAlive()&&!healthProbePendingR31.get()&&healthControlExecutorR31().ownerTerminated("health:"+owner)&&"TERMINATED".equals(stopStateR31);}
    public String stopStateR31(){return stopStateR31;}
    public java.util.Map<String,Object> stopSnapshotR31(){java.util.Map<String,Object> out=new java.util.LinkedHashMap<>();out.put("owner",owner);out.put("state",stopStateR31);out.put("cacheReleaseFailure",stopCacheReleaseFailureR31);out.put("cacheReleaseEvidence","OWNED_CACHES_CLOSED_ONLY_AFTER_ACTUAL_WORKER_EXIT_NOT_HEAP_FREE_PROOF");out.put("continuations",ResearchPoolR27.continuationSnapshotsR31(owner));RuntimeR27 runtime=drainingRuntimeR31;if(runtime!=null)out.put("pool",runtime.pool().shutdownSnapshotR31());return out;}
    private void await(long ms){synchronized(signal){try{if(!cancelled)signal.wait(ms);}catch(InterruptedException e){if(!cancelled)Thread.currentThread().interrupt();}}}
    static final long SCHEMA_BATCH_MS=800;
    private long execute(Claim c,BudgetTokenSU1 budget)throws Exception{
        if(c.task.equals("schema")){
            if(strategyStorageReady)return 0;
            if(!StrategySchemaSU1.ready(store.readable())){
                // R27.1: a fresh install has ~265 journaled units; one unit per scheduler pass kept every research task
                // waiting for hours on device. Apply units back-to-back for up to SCHEMA_BATCH_MS per slice (below the
                // 2×SLICE_MS capacity limit; ~54 ms per unit was measured on device); each unit is
                // still its own short transaction (background writer class, so P0 fetch/draw writes go first).
                long until=SystemClock.elapsedRealtime()+SCHEMA_BATCH_MS;int units=0;ResearchSchemaCoordinatorR926.StepResult result;
                do{result=ResearchSchemaCoordinatorR926.ensureStrategyStorageOneStep(store.coordinatorForResearchR952());
                    // R27.2 (device: 152/265 units in 12 min): a busy writer retries inside this slice instead of failing it.
                    if(result.cause!=null&&ResearchWriteQueueR27.writerBusy(result.cause)){SystemClock.sleep(20);continue;}
                    if(result.cause!=null)throw new IllegalStateException("R26_STRATEGY_SCHEMA",result.cause);
                    if(result.status.equals("STRATEGY_UNIT_COMMITTED")||result.ready)units++;else break;
                }while(!result.ready&&!preempt()&&SystemClock.elapsedRealtime()<until);
                c.reason((units>0?"COOPERATIVE_":"")+result.status+":units="+units+":"+result.detail);return units;
            }
            if(!StrategySchemaSU2.ready(store.readable())){
                boolean installed=store.coordinatorForResearchR952().tryStrategySchemaSU2R24(db->{
                    requireFence(db,c);
                    StrategySchemaSU2.ensure(db);
                    CertificateRevocationR30.ensure(db);
                    ResearchRetentionStoreR30.ensureProtected(db);
                    SchemaDomainCoordinatorR926.migrateR31WarmPublication(db);
                    IncumbentLoopSU2.seedWithin(db,1);
                });
                if(!installed)c.reason("WAITING_STRATEGY_SCHEMA_OWNER");
                return installed?1:0;
            }
            ProgramModelSU2.register();store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(controlContextR31("R26_STRATEGY_DEPENDENCIES_READY"),db->{requireFence(db,c);db.execSQL("UPDATE r26_task SET status='READY',next_at=0,blocked_reason=NULL WHERE blocked_reason='WAITING_SELF_CONTAINED_STRATEGY_STORAGE'");return 0;});strategyStorageReady=true;return 1;
        }
        if(c.task.equals("schema-base")){
            if(!strategyStorageReady){c.reason("WAITING_SELF_CONTAINED_STRATEGY_STORAGE");return 0;}
            if(store.coordinatorForResearchR952().isR811ResearchSchemaReady())return 0;
            ResearchSchemaCoordinatorR926.StepResult result=ResearchSchemaCoordinatorR926.ensureOneStepResult(store.coordinatorForResearchR952());c.reason("LEGACY_SCHEMA:"+result.status+":"+ResearchSchemaCoordinatorR926.summary()+":"+result.detail);return result.ready?1:0;
        }
        if(!strategyStorageReady){c.reason("WAITING_SELF_CONTAINED_STRATEGY_STORAGE");return 0;}
        if(c.task.equals("lifecycle-schema")){
            long until = SystemClock.elapsedRealtime() + SCHEMA_BATCH_MS;
            int units = 0;
            LifecycleSchemaR31.Result result;
            do {
                try { budget.checkpointOrYield(); }
                catch (BudgetTokenSU1.Yield pause) { if (units == 0) throw pause; break; }
                boolean coldPending = !ColdRebirthSchemaR34.readyR342(store.readable())
                        || !LifecycleSchemaR31.coldRebirthMigrationCommittedR342(store.readable());
                boolean rulePending = !LifecycleSchemaR31.typedRuleMigrationCommittedR342(store.readable());
                result = store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                    DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"R31_LIFECYCLE_SCHEMA_UNIT")
                            .withWorkload(0, 0L, 1, 1, true), db -> {
                            requireFence(db,c);
                            if (coldPending) return LifecycleSchemaR31.advanceColdRebirthWithinMigrationR342(db);
                            if (rulePending) return LifecycleSchemaR31.advanceTypedRuleWithinMigrationR342(db);
                            return LifecycleSchemaR31.advanceWithinMigration(db);
                        });
                lifecycleReadyR335 = !coldPending && !rulePending && result.ready;
                if (!result.committedUnit) break;
                units++;
                c.reason("COOPERATIVE_LIFECYCLE_SCHEMA_UNIT_COMMITTED:"+result.object);
            } while (!lifecycleReadyR335 && !preempt() && SystemClock.elapsedRealtime() < until);
            if (units == 0) c.reason("WAITING_NEW_LIFECYCLE_SCHEMA_OBJECTS");
            return units;
        }
        ProgramModelSU2.register();Models.Draw latest=store.getLatestDraw();
        if(latest==null||!TargetIssueResolver.isValid(latest.issue)) { c.reason("WAITING_CANONICAL_DRAW_HISTORY"); return 0; }
        long seq=TargetIssueResolver.sequenceOrdinalSU1(latest.issue);String target=TargetIssueResolver.next(latest.issue).targetIssue;
        if(c.task.startsWith("expert-"))return TaskContinuationR26.step(store,c,budget,seq+1);
        switch(c.task){
            case MODERN_CONTINUITY_TASK: return runModernContinuity(c, budget);
            case "legacy-generation":return LegacyGenerationR26.step(store,c,budget);
            case "legacy-replay":return LegacyReplayContinuationR26.step(store,c,budget);
            case "artifact-retention":return ArtifactMaintenanceR26.step(store,c,budget);
            case "seed-incumbent":IncumbentLoopSU2.seed(store,seq+1);c.completedEventCursor=seq;return 1;
            case "qualification":return CertificateSU2.maintainOne(store,seq+1);
            case "aggregate-evidence":return EvidenceAccumulatorR26.stepOne(store,c,budget,seq+1);
            case "incumbent-forecast":{if(c.cursor>=seq)return 0;long done=TaskContinuationR26.step(store,c,budget,seq+1);if(done>0)c.advanceCursorTo(seq);return done;}
            case "warm-candidates":return TaskContinuationR26.step(store,c,budget,seq+1);
            case "cold-rebirth-r34":return TaskContinuationR26.step(store,c,budget,seq+1);
            case "publish-models":return TaskContinuationR26.step(store,c,budget,seq+1);
            case "live-forecast-preparation":return TaskContinuationR26.step(store,c,budget,seq+1);
            case "live-model-training":return TaskContinuationR26.step(store,c,budget,seq+1);
            case "foundry-su2":ensureTeacherBindingR342();return TaskContinuationR26.step(store,c,budget,seq+1);
            case "feedback":{
                long bridged=RuntimeSchemaR26.reconcileFeedbackR31(store,c,budget);
                boolean consumed=ResearchFeedbackSU1.drainOne(store);
                budget.checkpointOrYield();
                int advanced=TransferBranchR24.advance(store,c);
                c.reason("FEEDBACK_DISPATCH:bridge="+bridged+",legacyConsumption="+(consumed?1:0)
                        +",transferTransactions="+advanced);
                return bridged+(consumed?1:0)+advanced;
            }
            case "ablation":return ModelAblationStoreSU1.advanceOne(store,budget)?1:0;
            case "campaign-audit":return CampaignAuditStoreSU1.advanceOne(store,budget)?1:0;
            case "foundry-su1":ensureTeacherBindingR342();return TaskContinuationR26.step(store,c,budget,seq+1);
            default:break;
        }
        if(!c.task.equals("retention")&&!store.coordinatorForResearchR952().isR811ResearchSchemaReady()){c.reason("WAITING_LEGACY_RESEARCH_SCHEMA:"+ResearchSchemaCoordinatorR926.summary());return 0;}
        // A persisted event cursor prevents repeated maintenance over unchanged evidence.
        if(c.cursor>=seq&&!c.task.equals("retention")){
            // A completed scheduler event is not a receipt for each
            // prediction. Revisit this period when another page is due.
            if("evidence-recover".equals(c.task)&&EvidenceLoopSU1.continuation(store,latest,target,budget)){
                c.reason("SU1_EVIDENCE_PAGE");return 1;
            }
            return 0;
        }
        budget.checkpointOrYield();
        switch(c.task){
            case "kernel":KernelTransitionSU1.ensure(store,seq);break;
            case "shadow-recover":LiveShadowLoopSU1.recover(store,8);break;
            case "evidence-recover":
                EvidenceLoopSU1.recover(store);
                budget.checkpointOrYield();
                if(System.currentTimeMillis()<TargetIssueResolver.predrawDeadlineWallR20261008(latest))
                    EvidenceLoopSU1.capture(store,target);
                break;
            case "evidence-quality":EvidenceQualitySU1.maintain(store);break;
            case "sealed-planner":SealedPlannerSU1.maintain(store);break;
            case "calibration":CalibrationPipelineSU1.maintain(store);break;
            case "su1-certificate":CertificateSU1.maintain(store);MainlineHeadSU1.maintain(store);break;
            case "su2-mainline":MainlineBridgeSU2.chooseIfDue(store,seq+1);break;
            case "su2-certificate":CertificateSU2.maintain(store,seq+1);break;
            case "archive":ArchiveStoreSU1.maintain(store);break;
            case "diagnosis":MatrixStoreSU2.maintain(store,target);DiagnosisStoreSU2.maintain(store,target);break;
            case "retention":{
                return retentionStepR30(c,budget,seq);
            }
            case "daily-close":store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.RESEARCH_DATA,"R26_DAILY_CLOSE"),db->{requireFence(db,c);LiveShadowLoopSU1.closeDays(db,Integer.parseInt(latest.issue.substring(0,8)));return 0;});break;
            default:throw new IllegalStateException("R26_UNKNOWN_TASK:"+c.task);
        }
        c.completedEventCursor=seq;return 1;
    }

    /** The original writer calls this only after its transaction returns committed. */
    public static void observeCommittedDevelopmentR344(ResearchTaskQueueR967.Lease lease, String stage) {
        Claim outer=WRITING_CLAIM.get();
        if(outer==null || !MODERN_CONTINUITY_TASK.equals(outer.task))return;
        outer.committedDevelopmentUnits++;
        outer.lastCommittedDevelopment=stage+"|"+lease.id+"|"+lease.generation;
    }

    private long runModernContinuity(Claim claim, BudgetTokenSU1 budget) {
        nextModernContinuityTurnElapsed = SystemClock.elapsedRealtime() + 1000L;
        if (!store.coordinatorForResearchR952().isR811ResearchSchemaReady()) {
            claim.reason("WAITING_LEGACY_RESEARCH_SCHEMA:" + ResearchSchemaCoordinatorR926.summary());
            return 0;
        }
        budget.checkpointOrYield();
        long slice;
        if (budget.tryConsume(850_000L)) slice = 850L;
        else if (budget.tryConsume(600_000L)) slice = 600L;
        else {
            claim.reason("YIELD_CP12_REMAINING_SLICE");
            return 0;
        }
        long started=System.nanoTime();
        ResearchLearningContinuityR912.Result review = ResearchLearningContinuityR912.pulse(store, slice);
        long left=Math.max(0L,slice-(System.nanoTime()-started)/1_000_000L);
        // A lane can stay pending across many real pages. Only an observed commit
        // on this exact outer claim can credit that work before the lane closes.
        int units=Math.max(review.completedLanes,claim.committedDevelopmentUnits);
        String detail=review.status;
        if(claim.committedDevelopmentUnits>0){
            detail+="|developmentCommitted="+claim.lastCommittedDevelopment;
            nextModernContinuityTurnElapsed=SystemClock.elapsedRealtime()+250L;
        }
        claim.reason((units > 0 ? "COOPERATIVE_" : "") + detail);
        store.trySetTelemetryStatesR77(Collections.singletonMap("r344_runtime_training_admission",
                BuildConfig.SOURCE_COMMIT_R26+"|"+claim.task+'|'+owner+'|'+claim.fence+'|'+slice+'|'+left+'|'+detail));
        return units;
    }
    /** One recoverable maintenance phase per service slice, never all old maintenance inside one writer. */
    private long retentionStepR30(Claim claim,BudgetTokenSU1 budget,long latest)throws Exception{
        // Existing permanent archive guards remain active while the dedicated
        // lifecycle owner installs its separate storage. No business DDL here.
        if(LifecycleSchemaR31.ready(store.readable())){
            long keep=KeepMigrationStoreR31.step(store,claim,budget);
            if(keep>0){claim.reason("COOPERATIVE_KEEP_LIFECYCLE_COMMITTED_UNIT:"+claim.reason);return keep;}
        }
        SQLiteDatabase read=store.readable();try(Cursor c=read.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='r27_chart_cache'",null)){if(!c.moveToFirst()){claim.reason("WAITING_R27_RETENTION_CHECKPOINT_SCHEMA");return 0;}}
        RetentionR26.Checkpoint checkpoint=RetentionR26.checkpoint(read);if(checkpoint.phase==0&&checkpoint.lastCompletedSequence>=latest){claim.reason("WAITING_NEW_DRAW");return 0;}
        long cycle=checkpoint.phase==0?latest:checkpoint.cycleSequence;
        // A persisted reference cutover must never fall back to the legacy DELETE.
        // Preparation and full CAS readback happen before taking any writer lock.
        if(checkpoint.phase==GapReferenceR31.RUNTIME_PHASE&&GapReferenceR31.MODE.equals(GapReferenceR31.mode(read))){
            if(!LifecycleSchemaR31.ready(read)||!GapReferenceR31.active(read)){
                claim.reason("SCHEMA_PENDING:R31_GAP_REFERENCE_LIFECYCLE");return 0;
            }
            long work=GapReferenceR31.advance(store,claim,budget,checkpoint,cycle);
            if(work>0)claim.completedEventCursor=claim.cursor+1;
            return work;
        }
        final RetentionRulesSU2.PreparedFold fold=checkpoint.phase==0?RetentionRulesSU2.prepareFold(read,cycle+1):null;
        budget.checkpointOrYield();
        if(checkpoint.phase==RetentionR26.PHASES_R30_REPAIR+2){ResearchRetentionR30.Result result=ResearchRetentionStoreR30.step(store,claim);claim.reason(result.state);if(result.state.equals("MORE_RECOMPUTABLE_WORK"))return Math.max(1,result.filesDeleted);}
        try(WarmCandidateR26.PreparedPreservationR31 warm=checkpoint.phase==4?WarmCandidateR26.preparePreservationR31(read):null;
            WarmCandidateR26.PreparedInitializerPruneR31 initializers=checkpoint.phase==5?WarmCandidateR26.prepareInitializerPruneR31(read):null){
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.RETENTION,"R26_RETENTION_PHASE_"+checkpoint.phase),db->{
            requireFence(db,claim);RetentionR26.Checkpoint current=RetentionR26.checkpoint(db);if(!Objects.equals(checkpoint.original,current.original))throw new IllegalStateException("R30_RETENTION_PHASE_SOURCE_CHANGED");
            if(!retentionProtectionReadyR31||!SchemaR27.tableExists(db,"r30_retention_archive_index"))throw new IllegalStateException("SCHEMA_PENDING:RETENTION_PROTECTION");
            if(checkpoint.phase==0)RetentionRulesSU2.commitFold(db,fold,System.currentTimeMillis());
            else if(checkpoint.phase==1)RetentionRulesSU2.pruneResearchGenomes(db);
            else if(checkpoint.phase==4)WarmCandidateR26.applyPreparedPreservationR31(db,warm);
            else if(checkpoint.phase==5)WarmCandidateR26.applyPreparedInitializerPruneR31(db,initializers);
            else if(checkpoint.phase<RetentionR26.PHASES_R30_REPAIR+2)RetentionR26.pruneStep(db,cycle+1,checkpoint.phase-2);
            requireFence(db,claim);
            if((warm==null||!warm.more)&&(initializers==null||!initializers.more))RetentionR26.commitCheckpoint(db,checkpoint,cycle,fold==null?null:fold.stepHash,fold==null?-1:fold.throughOrdinal);return 0;
        });
        }
        // Legacy task cursor is a work counter here; typed progress in B03 separates it from the calendar.
        claim.completedEventCursor=claim.cursor+1;claim.reason("COOPERATIVE_RETENTION_PHASE:"+checkpoint.phase);return 1;
    }
}
