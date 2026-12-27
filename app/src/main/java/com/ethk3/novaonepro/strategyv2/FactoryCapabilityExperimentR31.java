package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** Resumable isolated experiment using the actual factory (family/expert birth,
 * mutation/fusion, birth gate, selection, independent confirmation and unchanged
 * certificate gates). The old four-program kernel experiment remains separate.
 * One step is checkpointed by the existing fenced HEALTH writer. */
public final class FactoryCapabilityExperimentR31 implements AutoCloseable {
    public static final String VERSION="R24_FULL_FACTORY_3_INDEPENDENT_FUTURE",NAMESPACE="SYNTHETIC_FULL_FACTORY_R31";
    public static final int REPLICATES=20,WARM=3000,FUTURE=6000,GENERATIONS=3;
    private final String source;
    private final int tier;
    private final String design;
    private final Map<String,Object> preflight;
    private String inputSha;
    private Map<String,Object> generator;
    private int trial;private long computeWallNanos,stepStarted;
    private String loopState;
    private Ledger ledger=new Ledger();
    private final List<Map<String,Object>> results=new ArrayList<>();
    private Map<String,Object> pendingArtifact;
    private transient EvolutionLoopR27 loop;private transient FeatureCacheR27 cache;
    private transient ReplayDatasetR27 full;
    private final Object lifecycle=new Object();private boolean running,retired;
    public FactoryCapabilityExperimentR31(String source){this(source,0);}
    FactoryCapabilityExperimentR31(String source,int tier){
        if(source==null||source.isEmpty())throw new IllegalArgumentException("FACTORY_SOURCE");
        FactoryDesignR24.tier(tier);this.source=source;this.tier=tier;design=protocolHash(tier);
        preflight=FactoryDesignR24.preflight(tier);
    }
    int tier(){return tier;}
    public String source(){return source;}
    public static Map<String,Object> protocol(){return protocol(0);}
    static Map<String,Object> protocol(int tier){
        Map<String,Object> p=new LinkedHashMap<>();p.put("version",VERSION);p.put("namespace",NAMESPACE);p.put("replicatesPerArm",REPLICATES);p.put("warmRows",WARM);p.put("futureRows",FUTURE);p.put("generations",GENERATIONS);p.put("seedBase",710000L);p.put("signalStrength",FactoryDesignR24.strength(tier));p.put("design",FactoryDesignR24.contract(tier));p.put("signalPosition",3);p.put("farUpper95Budget",.15);p.put("powerLower95Floor",.70);
        p.put("futureWindowRule","FIXED_PRE_REGISTERED_6000_PERIODS;E_PROCESS_TERMINAL_STATE_NEVER_SHORTENS_RISK_OR_MIN_SUPPORT_EVALUATION");
        List<String> arms=new ArrayList<>();for(ResearchCapabilityExperimentR31.Arm arm:ResearchCapabilityExperimentR31.Arm.values())if(tier==0||arm==ResearchCapabilityExperimentR31.Arm.SIGNAL)arms.add(arm.name());p.put("arms",arms);
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();p.put("births",cfg.births);p.put("familyMinimum",cfg.minPerFamily);p.put("populationCap",cfg.populationCap);p.put("recursiveNullControl",cfg.nullControl);p.put("i00PerGeneration",cfg.i00PerGeneration);p.put("creationCostUnits",cfg.creationCostUnits);p.put("creationSliceUnits",cfg.creationSliceUnits);
        List<String> families=new ArrayList<>();for(IdeaFamilyR27 f:EvolutionLoopR27.FAMILIES)families.add(f.getClass().getName());p.put("factoryFamilies",families);p.put("semantics",FrozenConfirmationR30.currentSemantics());p.put("certificateContract",CertificateGateR27.contract());p.put("confirmationRule","ORIGINAL_FROZEN_CONFIRMATION_OUTSIDE_EVOLUTION");p.put("realPermission",false);return Collections.unmodifiableMap(p);
    }
    public static String protocolHash(){return protocolHash(0);}
    static String protocolHash(int tier){return StatsR27.sha256(JsonR27.write(protocol(tier)));}
    public boolean complete(){return trial==FactoryDesignR24.count(tier);}
    private ResearchCapabilityExperimentR31.Arm arm(){return tier!=0?ResearchCapabilityExperimentR31.Arm.SIGNAL:ResearchCapabilityExperimentR31.Arm.values()[trial/REPLICATES];}
    private long seed(){return 710000L+trial%REPLICATES;}
    private static final class BrokenInput extends IllegalStateException {
        BrokenInput(String code){super(code);}
    }
    private void ensureEngine(){
        if(loop!=null)return;
        int[][] draws=ResearchCapabilityExperimentR31.generateStream(arm(),FactoryDesignR24.data(tier,arm(),seed()),
                WARM+FUTURE,3,FactoryDesignR24.strength(tier));
        String observed=FactoryDesignR24.content(draws);
        if(inputSha!=null&&!observed.equals(inputSha))throw new BrokenInput("R24_FACTORY_INPUT_CHANGED");
        for(var past:results)if(observed.equals(past.get("inputSha256")))throw new BrokenInput("R24_FACTORY_DUPLICATE_INPUT");
        inputSha=observed;
        // This predeclared probe is never read by any search stage.
        generator=FactoryDesignR24.probe(draws);
        full=ResearchCapabilityExperimentR31.dataset(arm(),draws);
        List<ReplayDatasetR27.Row> warm=new ArrayList<>();for(int i=0;i<WARM;i++)warm.add(new ReplayDatasetR27.Row(full.issues[i],full.ordinals[i],full.draws[i]));
        cache=new FeatureCacheR27(ReplayDatasetR27.of(warm));EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();cfg.seed=FactoryDesignR24.search(tier,arm(),seed());
        loop=loopState==null?new EvolutionLoopR27(cfg,cache,ledger,()->0L):EvolutionLoopR27.restore(loopState,cfg,cache,ledger,()->0L);
        loop.sourceCommit=source; // Only synthetic stores receive this runner's outputs.
    }
    public void step(){
        synchronized(lifecycle){if(retired)throw new java.util.concurrent.CancellationException("FACTORY_RUNNER_CLOSED");if(running)throw new IllegalStateException("FACTORY_STEP_IN_FLIGHT");running=true;}
        long began=System.nanoTime();stepStarted=began;int startedTrial=trial;pendingArtifact=null;
        try{
            if(complete())return;
            ensureEngine();
            if(loop.generation<GENERATIONS){loop.step();loopState=loop.snapshot();return;}
            finish();
        }catch(BrokenInput corrupt){
            // This is not an outcome on a valid precommitted trial. Preserve
            // the old checkpoint for isolation instead of advancing its cursor.
            throw corrupt;
        }catch(RuntimeException failed){
            FailureDispositionR31.Disposition disposition=FailureDispositionR31.classify(failed).disposition;
            if(disposition==FailureDispositionR31.Disposition.CANCELLED||disposition==FailureDispositionR31.Disposition.DEPENDENCY||disposition==FailureDispositionR31.Disposition.STALE_OWNER)throw failed;
            Map<String,Object> row=baseResult();row.put("status","FAILED");row.put("fault",failed.getClass().getName()+":"+String.valueOf(failed.getMessage()));record(row);
        }finally{if(trial==startedTrial)computeWallNanos+=Math.max(0,System.nanoTime()-began);boolean release;synchronized(lifecycle){running=false;release=retired;}if(release)releaseEngine();}
    }
    private Map<String,Object> baseResult(){Map<String,Object> r=new LinkedHashMap<>();r.put("protocolHash",design);r.put("sourceCommit",source);r.put("namespace",NAMESPACE);r.put("arm",arm().name());r.put("seed",seed());
        FactoryDesignR24.addIdentity(r,tier,arm(),seed(),inputSha);
        r.put("generatorCheck",generator);r.put("realPermission",false);r.put("naturalQualityEligible",false);return r;}
    private void finish(){
        Map<String,Object> row=baseResult();
        if(loop.champion==null||loop.pendingConfirmation==null){row.put("status","NOT_DETECTED");row.put("reason","NO_ELIGIBLE_FACTORY_CHAMPION_OR_FROZEN_CONFIRMATION");record(row);return;}
        FrozenConfirmationR30.Task frozen=loop.pendingConfirmation;
        Map<String,ReplayEvaluatorR27.Trace> traces=new HashMap<>();
        FrozenConfirmationR30.Result confirm=FrozenConfirmationR30.evaluate(frozen,loop.context(),loop.ledger(),new FrozenConfirmationR30.Evidence(){
            public ReplayEvaluatorR27.Trace load(FrozenConfirmationR30.Task task,FrozenConfirmationR30.Policy policy){return traces.get(policy.experimentId);}
            public void save(FrozenConfirmationR30.Task task,FrozenConfirmationR30.Policy policy,ReplayEvaluatorR27.Trace trace){traces.put(policy.experimentId,trace);}
        });
        row.put("confirmation",confirm.report);row.put("selectedHash",frozen.champion.policyHash);
        if(!confirm.verified){row.put("status","NOT_DETECTED");row.put("reason","ORIGINAL_INDEPENDENT_CONFIRMATION_NOT_VERIFIED");record(row);return;}
        try(FeatureCacheR27 future=new FeatureCacheR27(full)){
            ReplayEvaluatorR27.Trace actual=ReplayEvaluatorR27.run(frozen.champion.spec(),future,full.draws,frozen.champion.temperature,WARM,full.size());
            SequentialQualificationR27.State sequential=new SequentialQualificationR27.State(NAMESPACE+":"+design+":"+trial,1,SelectorPolicyR30.registeredRate(frozen.champion.spec()));
            // Statistical boundary crossing is not completion of the fixed risk
            // window. observe() preserves its first terminal verdict while all
            // future opportunities still contribute support/calibration/streaks.
            int evaluatedTo=full.size();row.put("fixedFutureWindow",observeFixedFuture(sequential,actual,full.ordinals,WARM,evaluatedTo));
            ReplayScoreR27 score=ReplayScoreR27.of("SYNTHETIC_FUTURE",actual,WARM,evaluatedTo);row.put("futureFrom",full.ordinals[WARM]);row.put("futureThrough",full.ordinals[evaluatedTo-1]);
            CertificateGateR27.Evidence evidence=new CertificateGateR27.Evidence();evidence.policyHash=frozen.champion.policyHash;evidence.sequentialState=sequential.state;evidence.acts=sequential.acts;evidence.hits=sequential.hits;evidence.logE=sequential.logUp;evidence.ece=score.ece;evidence.calibrationQuality=CertificateGateR27.calibrationQuality(score.ece);evidence.worstBlock=score.worstBlockHr;evidence.maxLosingStreak=score.maxLosingStreak;evidence.abiEquivalent=frozen.researchSemanticHash.equals(FrozenConfirmationR30.currentSemantics());
            evidence.pairedLcbVsI00=paired(actual,frozen.i00,future,evaluatedTo);evidence.pairedLcbVsNull=paired(actual,frozen.nullPolicy,future,evaluatedTo);
            CertificateGateR27.Verdict verdict=CertificateGateR27.evaluate(evidence);row.put("qualification",sequential.json());row.put("certificateGates",verdict.gates);row.put("certificateFailures",verdict.failing);row.put("status",verdict.active?"DETECTED":"NOT_DETECTED");row.put("futureScore",score.json());
        }
        record(row);
    }
    static Map<String,Object> observeFixedFuture(SequentialQualificationR27.State state,ReplayEvaluatorR27.Trace trace,long[] ordinals,int from,int to){
        if(from<0||to>ordinals.length||to-from!=FUTURE||state.n!=0)throw new IllegalArgumentException("FACTORY_FIXED_FUTURE_WINDOW");
        long boundaryOrdinal=-1,boundaryActs=-1;String previous=state.state;
        for(int i=from;i<to;i++){
            state.observe(ordinals[i],!trace.skipped[i]&&trace.act[i],trace.hit[i]>0);
            if(boundaryOrdinal<0&&SequentialQualificationR27.ACCUMULATING.equals(previous)&&!SequentialQualificationR27.ACCUMULATING.equals(state.state)){boundaryOrdinal=ordinals[i];boundaryActs=state.acts;}
            previous=state.state;
        }
        if(state.n!=FUTURE)throw new IllegalStateException("FACTORY_FIXED_FUTURE_ORDINALS_NOT_UNIQUE");
        Map<String,Object> result=new LinkedHashMap<>();result.put("registeredPeriods",FUTURE);result.put("observedPeriods",state.n);result.put("firstBoundaryOrdinal",boundaryOrdinal<0?null:boundaryOrdinal);result.put("firstBoundaryActs",boundaryActs<0?null:boundaryActs);result.put("firstBoundaryVerdict",state.state);result.put("riskAndControlsEvaluatedThrough",ordinals[to-1]);result.put("earlyStopping",false);return result;
    }
    private double paired(ReplayEvaluatorR27.Trace actual,FrozenConfirmationR30.Policy control,FeatureCacheR27 future,int to){
        if(control==null)return Double.NaN;
        if(control.shuffled){
            ReplayDatasetR27 shuffled=ReplayEvaluatorR27.shuffledDataset(full,loop.context().split.trainFrom,loop.context().split.selectTo,control.labelSeed);
            try(FeatureCacheR27 originalControl=new FeatureCacheR27(shuffled)){ReplayEvaluatorR27.Trace other=ReplayEvaluatorR27.run(control.spec(),originalControl,shuffled.draws,control.temperature,WARM,to);return ReplayScoreR27.paired(actual,other,WARM,to).lcb(StatsR27.Z95_ONE_SIDED);}
        }
        ReplayEvaluatorR27.Trace other=ReplayEvaluatorR27.run(control.spec(),future,full.draws,control.temperature,WARM,to);return ReplayScoreR27.paired(actual,other,WARM,to).lcb(StatsR27.Z95_ONE_SIDED);
    }
    private void record(Map<String,Object> row){
        String text=JsonR27.write(ledger.json());row.put("candidateLedgerSha256",StatsR27.sha256(text));row.put("candidates",ledger.policies.size());row.put("searchEvents",ledger.events.size());row.put("computeWallNanos",computeWallNanos+Math.max(0,System.nanoTime()-stepStarted));row.put("costScope","ACTUAL_HOST_OR_DEVICE_WORKING_THREAD_WALL_TIME; NOT_PROCESS_CPU");
        pendingArtifact=new LinkedHashMap<>(row);pendingArtifact.put("candidateLedger",ledger.json());results.add(row);trial++;loopState=null;inputSha=null;generator=null;releaseEngine();ledger=new Ledger();computeWallNanos=0;
    }
    public Map<String,Object> pendingArtifact(){return pendingArtifact;}
    public Map<String,Object> summary(){
        Map<String,Object> m=new LinkedHashMap<>();m.put("version",VERSION);m.put("namespace",NAMESPACE);m.put("sourceCommit",source);m.put("protocol",protocol(tier));m.put("protocolHash",design);m.put("plannedTrials",FactoryDesignR24.count(tier));
        boolean distinct=FactoryDesignR24.independent(results,tier);
        m.put("distinctRandomizationUnits",distinct);m.put("designSensitivity",preflight);m.put("completedTrials",results.size());
        long failures=0;for(Map<String,Object> row:results)if("FAILED".equals(row.get("status")))failures++;
        m.put("failedTrials",failures);m.put("status",failures>0?"FAULTED":complete()?"COMPLETE_MEASURED_REQUIRES_REGISTERED_POWER_ASSESSMENT":"RUNNING_INCOMPLETE");m.put("trialResults",new ArrayList<>(results));
        List<Object> groups=new ArrayList<>(),stages=new ArrayList<>();
        for(ResearchCapabilityExperimentR31.Arm a:ResearchCapabilityExperimentR31.Arm.values()){
            if(tier!=0&&a!=ResearchCapabilityExperimentR31.Arm.SIGNAL)continue;
            if(distinct)stages.add(FactoryDesignR24.funnel(results,a));
            long n=0,detected=0,faults=0;for(Map<String,Object> row:results)if(a.name().equals(row.get("arm"))){n++;if("DETECTED".equals(row.get("status")))detected++;if("FAILED".equals(row.get("status")))faults++;}
            Map<String,Object> group=new LinkedHashMap<>();group.put("arm",a.name());group.put("completed",n);group.put("failures",faults);group.put("detected",detected);group.put("independentTrialInterval",distinct&&faults==0&&n==REPLICATES?NullPipelineSimulationR30.binomial(detected,n):null);groups.add(group);
        }m.put("arms",groups);m.put("detectionStages",stages);
        long nullN=0,falseAlarms=0,signalN=0,detected=0;
        for(Map<String,Object> row:results){String a=String.valueOf(row.get("arm"));if(a.equals("NULL_UNIFORM")||a.equals("NULL_TIME_SHUFFLED")||a.equals("SIGNAL_DISABLED")){nullN++;if("DETECTED".equals(row.get("status")))falseAlarms++;}if(a.equals("SIGNAL")){signalN++;if("DETECTED".equals(row.get("status")))detected++;}}
        Double far=nullN==0?null:ResearchCapabilityExperimentR31.clopperPearsonUpper(falseAlarms,nullN,.05),power=signalN==0?null:ResearchCapabilityExperimentR31.clopperPearsonLower(detected,signalN,.05);
        if(!distinct||!complete()||failures!=0){far=null;power=null;}
        m.put("falseAlarmUpper95",far);m.put("signalPowerLower95",power);m.put("meetsRegisteredExperiment",complete()&&failures==0&&far!=null&&power!=null&&far<=.15&&power>=.70);
        m.put("currentGeneration",loop==null?null:loop.generation);m.put("currentStep",loop==null?null:loop.step);m.put("realPermission",false);m.put("naturalQuality","NOT_PROVEN_SYNTHETIC_ONLY");return m;
    }
    public String snapshot(){return serialize(false);}
    String storeSnapshot(){return serialize(true);}
    private String serialize(boolean compact){Map<String,Object> m=new LinkedHashMap<>();m.put("version",VERSION);m.put("source",source);m.put("protocolHash",design);m.put("tier",tier);m.put("inputSha256",inputSha);m.put("trial",trial);m.put("computeWallNanos",computeWallNanos);m.put("loopState",loopState);m.put("ledger",ledger.json());m.put("results",compact?FactoryDesignR24.compact(results):results);
        m.put("pendingArtifact",compact?null:pendingArtifact);return JsonR27.writeCursorR24(m);}
    @SuppressWarnings("unchecked") public static FactoryCapabilityExperimentR31 restore(String text){
        Map<String,Object> m=(Map<String,Object>)JsonR27.parseCursorR24(text);if(!VERSION.equals(m.get("version"))||!(m.get("tier") instanceof Long))throw new IllegalArgumentException("FACTORY_PROTOCOL_CHANGED");
        int tier=Math.toIntExact((Long)m.get("tier"));
        if(!protocolHash(tier).equals(m.get("protocolHash")))throw new IllegalArgumentException("FACTORY_PROTOCOL_CHANGED");
        FactoryCapabilityExperimentR31 x=new FactoryCapabilityExperimentR31((String)m.get("source"),tier);x.inputSha=(String)m.get("inputSha256");x.trial=((Number)m.get("trial")).intValue();if(x.trial<0||x.trial>FactoryDesignR24.count(tier))throw new IllegalArgumentException("FACTORY_CURSOR");x.computeWallNanos=((Number)m.get("computeWallNanos")).longValue();x.loopState=(String)m.get("loopState");x.ledger=Ledger.restore((Map<String,Object>)m.get("ledger"));for(Object row:(List<?>)m.get("results"))x.results.add((Map<String,Object>)row);x.pendingArtifact=(Map<String,Object>)m.get("pendingArtifact");if(x.results.size()!=x.trial||!FactoryDesignR24.independent(x.results,tier))throw new IllegalArgumentException("FACTORY_TRIAL_JOURNAL");
        for(int i=0;i<x.results.size();i++){
            var r=x.results.get(i);
            var arm=tier==0?ResearchCapabilityExperimentR31.Arm.values()[i/REPLICATES]:ResearchCapabilityExperimentR31.Arm.SIGNAL;
            if(!arm.name().equals(r.get("arm"))||!Long.valueOf(710000L+i%REPLICATES).equals(r.get("seed"))||
                    !x.design.equals(r.get("protocolHash"))||!x.source.equals(r.get("sourceCommit")))
                throw new IllegalArgumentException("FACTORY_TRIAL_ORDER");
        }
        if((x.loopState==null)!=(x.inputSha==null)||x.loopState!=null&&(!FactoryDesignR24.digest(x.inputSha)||x.complete()))throw new IllegalArgumentException("R24_FACTORY_MISSING_INPUT");
        return x;
    }
    /**
     * One preassigned offline slot. Its ordinal selects only the registered arm, RNGs
     * and sequence namespace. No prefix is ever manufactured for a worker. Workers
     * have their own data, ledger, model and clock and cannot publish a summary.
     * Only acceptNext can extend the original ordered checkpoint, one row at a time.
     */
    static final class Independent implements AutoCloseable {
        private final FactoryCapabilityExperimentR31 run;
        private final int ordinal;
        Independent(String source,int tier,int index){
            if(index<0||index>=FactoryDesignR24.count(tier))throw new IllegalArgumentException("FACTORY_SLOT");
            run=new FactoryCapabilityExperimentR31(source,tier);
            run.trial=ordinal=index;
        }
        boolean finished(){return run.pendingArtifact!=null;}
        void advance(){
            if(finished())throw new IllegalStateException("FACTORY_ALREADY_PAID");
            run.step();
        }
        String checkpoint(){
            Map<String,Object> body=new LinkedHashMap<>();
            body.put("slot",ordinal);body.put("source",run.source);body.put("design",run.design);
            body.put("wall",run.computeWallNanos);body.put("input",run.inputSha);
            body.put("engine",run.loopState);body.put("ledger",run.ledger.json());
            body.put("completed",run.pendingArtifact);
            String text=JsonR27.writeCursorR24(body);
            return StatsR27.sha256(text)+"\n"+text;
        }
        @SuppressWarnings("unchecked") void resume(String text){
            if(run.loop!=null||run.inputSha!=null||finished()||run.computeWallNanos!=0
                    ||text.length()<66||text.charAt(64)!='\n'
                    ||!StatsR27.sha256(text.substring(65)).equals(text.substring(0,64)))
                throw new IllegalArgumentException("FACTORY_WORKER_CHECKPOINT");
            Map<String,Object> m=(Map<String,Object>)JsonR27.parseCursorR24(text.substring(65));
            if(!Long.valueOf(ordinal).equals(m.get("slot"))||!run.design.equals(m.get("design"))
                    ||!run.source.equals(m.get("source")))throw new IllegalArgumentException("FACTORY_WORKER_SCOPE");
            run.inputSha=(String)m.get("input");
            run.loopState=(String)m.get("engine");
            run.ledger=Ledger.restore((Map<String,Object>)m.get("ledger"));
            run.computeWallNanos=(Long)m.get("wall");
            run.pendingArtifact=(Map<String,Object>)m.get("completed");
            if(run.computeWallNanos<0||(run.loopState==null)!=(run.inputSha==null)
                    ||run.inputSha!=null&&(!FactoryDesignR24.digest(run.inputSha)||finished()))
                throw new IllegalArgumentException("FACTORY_WORKER_STATE");
            if(finished())run.validateSlot(run.pendingArtifact);
        }
        @Override public void close(){run.close();}
    }

    @SuppressWarnings("unchecked")
    private void validateSlot(Map<String,Object> row){
        var entry=arm();
        var candidate=(Map<String,Object>)row.get("candidateLedger");
        if(!entry.name().equals(row.get("arm"))||!Long.valueOf(seed()).equals(row.get("seed"))
                ||!source.equals(row.get("sourceCommit"))||!design.equals(row.get("protocolHash"))
                ||!NAMESPACE.equals(row.get("namespace"))||!Boolean.FALSE.equals(row.get("realPermission"))
                ||!Boolean.FALSE.equals(row.get("naturalQualityEligible"))
                ||!FactoryDesignR24.same(row,tier,entry,seed())||candidate==null
                ||!StatsR27.sha256(JsonR27.write(candidate)).equals(row.get("candidateLedgerSha256"))
                ||!Arrays.asList("FAILED","DETECTED","NOT_DETECTED").contains(row.get("status")))
            throw new IllegalStateException("FACTORY_INVALID_ORIGINAL");
        int[][] data=ResearchCapabilityExperimentR31.generateStream(entry,FactoryDesignR24.data(tier,entry,seed()),
                WARM+FUTURE,3,FactoryDesignR24.strength(tier));
        if(!FactoryDesignR24.content(data).equals(row.get("inputSha256")))
            throw new IllegalStateException("FACTORY_INPUT_NOT_REGISTERED");
    }

    int nextSlot(){
        if(loopState!=null||loop!=null||inputSha!=null||running||retired||trial!=results.size())
            throw new IllegalStateException("FACTORY_PREFIX_NOT_AT_BOUNDARY");
        return trial;
    }

    void acceptNext(Independent worker){
        if(nextSlot()!=worker.ordinal||!worker.finished()||complete())
            throw new IllegalStateException("FACTORY_OUT_OF_ORDER");
        var row=worker.run.pendingArtifact;
        validateSlot(row);
        var receipt=new LinkedHashMap<>(row);
        receipt.remove("candidateLedger");
        var all=new ArrayList<>(results);all.add(receipt);
        if(!FactoryDesignR24.independent(all,tier))throw new IllegalStateException("FACTORY_DUPLICATE_UNIT");
        results.add(receipt);
        pendingArtifact=new LinkedHashMap<>(row);
        trial++;
    }

    private void releaseEngine(){try{if(loop!=null)loop.close();}finally{loop=null;if(cache!=null)cache.close();cache=null;full=null;}}
    @Override public void close(){boolean release;synchronized(lifecycle){retired=true;release=!running;}if(release)releaseEngine();}
    /** All proposals, rejections, scores and lineage are retained as originals. */
    private static final class Ledger implements EvolutionLoopR27.Sink {
        final Map<String,Object> policies=new LinkedHashMap<>();final List<Object> events=new ArrayList<>();
        void event(String kind,Object data){if(events.size()>=20000)throw new IllegalStateException("FACTORY_SEARCH_LEDGER_BOUND");Map<String,Object> e=new LinkedHashMap<>();e.put("kind",kind);e.put("data",data);events.add(e);}
        public void policy(PolicySpecR27 s,String state,String reason,int generation,String dataset){policies.put(s.policyHash(),s.fullJson());event("POLICY",Arrays.asList(s.policyHash(),state,reason,generation,dataset));}
        public void lineage(String child,String parent,String role,String op,int generation){event("LINEAGE",Arrays.asList(child,parent,role,op,generation));}
        public void score(String policy,String dataset,ReplayScoreR27 score){event("SCORE",Arrays.asList(policy,dataset,score.json()));}
        public void generation(Map<String,Object> r){event("GENERATION",new LinkedHashMap<>(r));}
        public void promote(PolicySpecR27 s,double tau,int generation,String reason){throw new IllegalStateException("SYNTHETIC_CANNOT_PROMOTE_REAL");}
        public void demote(String policy,String reason){event("DEMOTE_SYNTHETIC_MEMBER",Arrays.asList(policy,reason));}
        public void expert(ExpertProposalsR27.Proposal p,int generation){event("EXPERT",Arrays.asList(generation,p.json()));}
        public void ablation(int generation,String champion,List<Object[]> rows){event("ABLATION",Arrays.asList(generation,champion,rows));}
        public void holdoutLook(long block,String policy){throw new IllegalStateException("FACTORY_CONFIRMATION_INSIDE_EVOLUTION");}
        public void behaviorDuplicate(BehaviorSignatureR30.Duplicate d){event("BEHAVIOR_DUPLICATE",Arrays.asList(d.datasetHash,d.probeSetHash,d.signature,d.keptPolicy,d.droppedPolicy,d.stage));}
        Map<String,Object> json(){Map<String,Object> m=new LinkedHashMap<>();m.put("policies",policies);m.put("events",events);return m;}
        @SuppressWarnings("unchecked") static Ledger restore(Map<String,Object> m){Ledger l=new Ledger();l.policies.putAll((Map<String,Object>)m.get("policies"));l.events.addAll((List<?>)m.get("events"));return l;}
    }
}
