package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;

/** Ten-position learner on the existing task/writer. Each unit is at most one original 64-sample batch.
 * Every phase, position cursor, shuffle, Adam, dropout RNG and replay sample survives a lossless checkpoint.
 * The R29 codec is an inner optimizer container only; this outer ABI/owner never overwrites a legacy model. */
public final class AtomNetSessionR30 {
    public static final String ABI = AtomNetR27.POSITION_INPUT_ABI, LEGACY_OWNER="ATOMNET_TEN_R30", PRIOR_OWNER = "ATOMNET_TEN_R30_REPAIR1", OWNER="ATOMNET_TEN_R24_PIT1";
    static final String LEGACY_LEARNING_PROTOCOL="R30_REPAIR_REPLAY_RULE1_UNIFORM63_OR_OLD48_RECENT15_FROM_PREREGISTERED_ONLINE_NEGATIVE_FIXED64_BLOCKS";
    public static final String LEARNING_PROTOCOL="R341_TRAIN_AND_PREREGISTERED_SETTLED_ONLINE_RESEARCH_REPLAY_1";
    public String replayPolicy="UNIFORM_63",replayEvidenceRun="";public long replayPolicyChanges;
    public interface Samples { AtomNetTrainerR27.Sample get(int sample); default void prefetch(int[] indices) { } }
    public final String datasetHash;
    public final int trainCount, selectCount, holdoutCount, input;
    public final long observedThroughOrdinal;
    public final String observedThrough;
    public AtomNetTrainerR27 trainer;
    public FtrlR27 ftrl;
    public String phase = "TRAIN", completeIssue = "", partialIssue = "";
    String partialInputHashR341 = "";
    boolean replayRolesBoundR341 = true;
    public int nextPosition = 1, epoch, offset, step, bad, fillOffset;
    public long onlineObservedOrdinal, pretrainSamples, materializedSamples, materializeMs, trainingMs, units;
    public int cachePeriod = 24;
    public double best = Double.POSITIVE_INFINITY, lastLr = AtomNetTrainerR27.LR0;
    RankSelectionR24 ranking;
    String protocolR24(){return ranking==null?LEARNING_PROTOCOL:RankSelectionR24.PROTOCOL;}
    private String namespaceR24(String v6){return ranking==null?v6:RankSelectionR24.namespace(v6);}
    // Formats 1–5 have a physical cachePeriod starting at 24. Only format 6
    // and later can represent a zero-based dense index in the recorded-time namespace.
    String originalDataset="",planHash="",featureManifest="";
    long sourceRevision=-1,planAt,trainBoundary,selectBoundary;
    int excludedRows,lateTrainLabels,lateSelectLabels;
    boolean denseR24(){return !planHash.isEmpty();}
    int cacheEndR24(){return (denseR24()?0:com.ethk3.novaonepro.AtomReplayR27.MIN_ROWS)+(trainCount+selectCount)/10;}
    public static AtomNetSessionR30 causal(AtomInputPlanR23 plan,long revision){
        return buildR24(plan,revision,false);
    }
    static AtomNetSessionR30 rankedR24(AtomInputPlanR23 plan,long revision){
        return buildR24(plan,revision,true);
    }
    private static AtomNetSessionR30 buildR24(AtomInputPlanR23 plan,long revision,boolean rank){
        String base=plan.namespace(revision);
        AtomNetSessionR30 s=new AtomNetSessionR30(rank?RankSelectionR24.namespace(base):base,plan.observedThrough,plan.observedOrdinal,
                17+com.ethk3.novaonepro.AtomReplayR27.eligible().length,
                plan.trainRows*10,plan.selectRows*10,plan.holdoutRows*10);
        s.originalDataset=plan.source;s.planHash=plan.planHash;s.featureManifest=AtomInputPlanR23.MANIFEST;
        s.sourceRevision=revision;s.planAt=plan.asOf;s.trainBoundary=plan.trainBoundary;s.selectBoundary=plan.boundary;
        s.excludedRows=plan.shortOrLate;s.lateTrainLabels=plan.lateTrainLabels;s.lateSelectLabels=plan.lateSelectLabels;
        if(rank){
            s.ranking=new RankSelectionR24();
            s.trainer.net.startRankingR24();s.bestNet=s.trainer.net.encode();
        }
        s.cachePeriod=0;
        s.validateCheckpointR335();
        return s;
    }
    void requirePlanR24(AtomInputPlanR23 plan){
        if(plan==null||!denseR24()||!planHash.equals(plan.planHash)||!originalDataset.equals(plan.source)||
                !datasetHash.equals(namespaceR24(plan.namespace(sourceRevision)))||!featureManifest.equals(AtomInputPlanR23.MANIFEST)
                ||trainBoundary!=plan.trainBoundary||selectBoundary!=plan.boundary||observedThroughOrdinal!=plan.observedOrdinal
                ||!observedThrough.equals(plan.observedThrough)||holdoutCount!=plan.holdoutRows*10
                ||trainCount!=plan.trainRows*10||selectCount!=plan.selectRows*10||plan.asOf!=planAt
                ||excludedRows!=plan.shortOrLate||lateTrainLabels!=plan.lateTrainLabels||lateSelectLabels!=plan.lateSelectLabels)
            throw new IllegalArgumentException("R24_ATOM_PLAN_MISMATCH");
    }
    int[] order;
    byte[] bestNet;
    StatsR27.Moments loss = new StatsR27.Moments(); double brier;
    StatsR27.Moments hitHeadGainR341=new StatsR27.Moments();
    public final List<AtomNetTrainerR27.Epoch> receipts = new ArrayList<>();
    public boolean legacyValidationOriginUnknown,needsValidationRoleMigration;

    public AtomNetSessionR30(String dataset, String through, long ordinal, int in, int train, int select, int holdout) {
        this(dataset,through,ordinal,in,train,select,holdout,false);
    }
    private AtomNetSessionR30(String dataset,String through,long ordinal,int in,int train,int select,int holdout,
                               boolean restoring){
        if (train <= 0 || select <= 0 || holdout < 0) throw new IllegalArgumentException("R30_TRAIN_SPLITS");
        datasetHash=dataset; observedThrough=through; observedThroughOrdinal=ordinal; input=in;
        trainCount=train; selectCount=select; holdoutCount=holdout;
        if(restoring)return; // decode supplies and validates all three objects below
        trainer=new AtomNetTrainerR27(in,27); ftrl=new FtrlR27(7,.05,1,1e-4,1e-3);
        bestNet=trainer.net.encode();
    }
    private void shuffle() {
        if(ranking!=null)ranking.shuffleSeed=trainer.rng.state;
        order=permutationR24(trainCount,trainer.rng);
    }
    static int[] permutationR24(int trainCount,StatsR27.SplitMix rng){
        int[] order = new int[trainCount]; for(int i=0;i<order.length;i++) order[i]=i;
        for(int i=order.length-1;i>0;i--) {int j=rng.nextInt(i+1),v=order[i];order[i]=order[j];order[j]=v;}
        return order;
    }
    /**
     * A writer turn may contain several evaluation-only pages from the same
     * split. Never combine optimizer steps, label feedback, replay fill, phase
     * transitions, or evaluation receipts. Every individual fetch still obeys
     * both the 64-row read limit and the independent control inference bound.
     */
    int researchSliceR24(Samples samples,java.util.function.BooleanSupplier yield){
        if(needsValidationRoleMigration||!phase.startsWith("EVAL_"))return work(samples);
        String startPhase=phase;
        int examined=0;
        do{
            int n=work(samples,120-examined);
            if(n<=0||n>120-examined)throw new IllegalStateException("R24_ATOM_EVAL_PAGE_BOUND");
            examined+=n;
            if(examined==120||!phase.equals(startPhase)||yield.getAsBoolean())break;
            CooperativeContinuationR26.poll();
        }while(true);
        return examined;
    }
    /** @return actual samples consumed; bounded by the original batch budget. */
    public int work(Samples samples) {return work(samples,64);}
    private int work(Samples samples,int remaining) {
        if(denseR24()&&cachePeriod!=cacheEndR24())throw new IllegalStateException("R24_INCOMPLETE_FEATURE_SET");
        if(ranking!=null)ranking.receipt=null;
        receipts.clear(); long start=System.nanoTime(); int n=0;
        if(needsValidationRoleMigration){
            // Preserve the optimizer/RNG/position state. Old formal validation receipts are not research rewards.
            trainer.lastCheckLogloss=Double.NaN;trainer.lastCheckSe=Double.NaN;trainer.sinceCheck=0;
            if(phase.equals("EVAL_HOLD"))transition("EVAL_DEVELOPMENT_VALIDATION");
            else if(phase.equals("EVAL_ONLINE_HOLD"))transition("EVAL_ONLINE_DEVELOPMENT_VALIDATION");
            else if(phase.equals("ONLINE"))transition("EVAL_DEVELOPMENT_VALIDATION");
            needsValidationRoleMigration=false;
        }
        if ("TRAIN".equals(phase)) {
            if(order==null) shuffle();
            n=Math.min(AtomNetTrainerR27.BATCH,trainCount-offset);
            samples.prefetch(Arrays.copyOfRange(order,offset,offset+n));
            double[][] x=new double[n][];int[] y=new int[n],c=new int[n];
            for(int k=0;k<n;k++){AtomNetTrainerR27.Sample s=samples.get(order[offset+k]);
                if(ranking!=null)RankEvaluationR24.input(s,order[offset+k]%10+1,input);
                x[k]=s.x;y[k]=s.y;c[k]=s.cls;if(epoch==0)ftrl.update(Arrays.copyOf(s.x,7),s.y);}
            int total=AtomNetTrainerR27.MAX_EPOCHS*((trainCount+63)/64);
            lastLr=AtomNetTrainerR27.LR_MIN+.5*(AtomNetTrainerR27.LR0-AtomNetTrainerR27.LR_MIN)*(1+Math.cos(Math.PI*step/(double)total));
            trainer.net.trainBatch(x,y,c,lastLr,trainer.rng);step++;offset+=n;pretrainSamples+=n;
            if(offset==trainCount) transition("EVAL_TRAIN");
        } else if(phase.startsWith("EVAL_")) {
            int from="EVAL_TRAIN".equals(phase)?0:trainCount;
            int count="EVAL_TRAIN".equals(phase)?trainCount:selectCount;
            if(phase.contains("DEVELOPMENT_VALIDATION")){from=trainCount;count=selectCount;}
            boolean controls=ranking!=null&&RankSelectionR24.CONTROL_PHASE.equals(phase);
            n=Math.min(remaining,Math.min(controls?64/RankControlsR24.VARIANTS:64,count-offset));int[] indices=new int[n];for(int k=0;k<n;k++)indices[k]=from+offset+k;samples.prefetch(indices);
            for(int k=0;k<n;k++) {
                AtomNetTrainerR27.Sample s=samples.get(from+offset+k);
                AtomNetR27.Out output=trainer.net.rawR24(s.x);
                double p=output.pHit;
                if(ranking!=null&&from==trainCount)ranking.page.observe(s,output,input);
                if(controls)ranking.controls.observe(trainer.net,s,output);
                loss.add(-Math.log(Math.max(1e-12,s.y==1?p:1-p)));brier+=(p-s.y)*(p-s.y);
                if(phase.endsWith("DEVELOPMENT_VALIDATION")){
                    double reference=StatsR27.BASE-s.y,error=p-s.y;
                    hitHeadGainR341.add(reference*reference-error*error);
                }
            }
            offset+=n;
            if(offset==count) finishEvaluation();
        } else if("FILL".equals(phase)) {
            int seedCount=Math.min(trainCount,AtomNetTrainerR27.REPLAY);
            n=Math.min(64,seedCount-fillOffset);int[] indices=new int[n];
            for(int k=0;k<n;k++)indices[k]=AtomNetTrainerR27.replaySeedIndexR341(fillOffset+k,trainCount,seedCount);
            samples.prefetch(indices);
            for(int index:indices)trainer.remember(samples.get(index));fillOffset+=n;
            if(fillOffset==seedCount){
                phase="ONLINE";
                if(completeIssue.isEmpty()){completeIssue=observedThrough;onlineObservedOrdinal=observedThroughOrdinal;}
            }
        }
        trainingMs+=(System.nanoTime()-start)/1_000_000L;units++;return n;
    }
    private void finishEvaluation() {
        String split="EVAL_TRAIN".equals(phase)?SplitR27.TRAIN:"EVAL_SELECT".equals(phase)?SplitR27.SELECT:"DEVELOPMENT_VALIDATION_SELECT";
        double mean=loss.n==0?Double.NaN:loss.mean,br=loss.n==0?Double.NaN:brier/loss.n;
        receipts.add(new AtomNetTrainerR27.Epoch(trainer.nextEpochReceipt++,split,mean,br));
        if("EVAL_TRAIN".equals(phase)) transition("EVAL_SELECT");
        else if(ranking!=null)ranking.finish(this);
        else if("EVAL_SELECT".equals(phase)) {
            if(mean<best-1e-6){best=mean;bad=0;bestNet=trainer.net.encode();}else bad++;
            epoch++;
            if(epoch>=AtomNetTrainerR27.MAX_EPOCHS||bad>=AtomNetTrainerR27.PATIENCE){
                trainer.net=AtomNetR27.decode(bestNet);trainer.onlineLr=lastLr*.1;trainer.checkpoint=trainer.net.encode();
                transition("EVAL_DEVELOPMENT_VALIDATION");
            }else{order=null;transition("TRAIN");}
        } else if("EVAL_ONLINE_DEVELOPMENT_VALIDATION".equals(phase)) {
            boolean degrade=Double.isFinite(trainer.lastCheckLogloss)&&mean>trainer.lastCheckLogloss+2*Math.max(loss.se(),trainer.lastCheckSe);
            if(degrade){trainer.net=AtomNetR27.decode(trainer.checkpoint);trainer.onlineLr*=.5;}
            else{trainer.net.bindHitReadoutR341(hitHeadGainR341);trainer.lastCheckLogloss=mean;trainer.lastCheckSe=loss.se();trainer.checkpoint=trainer.net.encode();}
            trainer.sinceCheck=0;transition("ONLINE");
        } else {
            trainer.lastCheckLogloss=mean;trainer.lastCheckSe=loss.se();trainer.sinceCheck=0;
            trainer.net.bindHitReadoutR341(hitHeadGainR341);trainer.checkpoint=trainer.net.encode();
            transition("FILL");
        }
    }
    void transition(String next){phase=next;offset=0;loss=new StatsR27.Moments();hitHeadGainR341=new StatsR27.Moments();brier=0;}

    /** Exactly one new position plus the original 63 replay samples. Base issue and position cursor commit together. */
    public void online(AtomNetTrainerR27.Sample sample,String issue,long ordinal,int position) {
        online(sample,issue,ordinal,position,HashingSU1.fields("ENGINEERING_COMPATIBLE_SESSION_INPUT",datasetHash,issue));
    }

    void online(AtomNetTrainerR27.Sample sample,String issue,long ordinal,int position,String inputHash) {
        if(!"ONLINE".equals(phase)||position!=nextPosition||position<1||position>10
                ||(!partialIssue.isEmpty()&&!partialIssue.equals(issue))||issue.compareTo(completeIssue)<=0
                ||!sample.issue.equals(eventKey(issue,position)))throw new IllegalStateException("R30_POSITION_CURSOR");
        if(inputHash==null||!inputHash.matches("[0-9a-f]{64}")
                ||(!partialIssue.isEmpty()&&!inputHash.equals(partialInputHashR341))) {
            throw new IllegalStateException("R341_ATOMNET_TEN_POSITION_INPUT_MISMATCH");
        }
        // All ten positions consume one and the same ordinal. Reject a torn cursor before replay RNG or Adam moves.
        if(ordinal<=observedThroughOrdinal || (partialIssue.isEmpty()
                ? ordinal<=onlineObservedOrdinal : ordinal!=onlineObservedOrdinal))
            throw new IllegalStateException("R22_ATOMNET_ORDINAL_MISMATCH");
        if(ranking!=null){
            RankEvaluationR24.input(sample,position,input);
            ranking.receipt=null;
        }
        trainer.online(sample,"OLD48_RECENT15".equals(replayPolicy));ftrl.update(Arrays.copyOf(sample.x,7),sample.y);
        partialIssue=issue;partialInputHashR341=inputHash;onlineObservedOrdinal=ordinal;nextPosition++;
        if(nextPosition==11){completeIssue=issue;partialIssue="";partialInputHashR341="";nextPosition=1;
            if(trainer.sinceCheck>=10L*AtomNetTrainerR27.CHECK_EVERY)transition("EVAL_ONLINE_DEVELOPMENT_VALIDATION");
        }
    }

    void bindReplayRolesR341() {
        if(replayRolesBoundR341||!partialIssue.isEmpty())return;
        legacyValidationOriginUnknown|=trainer.onlineSteps>0;
        replayRolesBoundR341=true;
        trainer.buffer.clear();
        if("FILL".equals(phase)||"ONLINE".equals(phase)) {
            phase="FILL";
            fillOffset=0;
        }
    }
    public static String eventKey(String issue,int position){return issue+"@P"+(position<10?"0":"")+position;}
    public String trainedThrough(){return partialIssue.isEmpty()?completeIssue:partialIssue;}
    public long trainedThroughOrdinal(){return Math.max(observedThroughOrdinal,onlineObservedOrdinal);}
    public boolean ready(){return "ONLINE".equals(phase);}
    /** R31-B06-C03: a shared ten-position model is consumable only with no partially trained issue. */
    public boolean consumableR31(){return ready()&&nextPosition==1&&partialIssue.isEmpty()&&(!denseR24()||cachePeriod==cacheEndR24());}
    public Map<String,Object> report(){
        Map<String,Object> r=new LinkedHashMap<>();r.put("abi",ABI);r.put("owner",OWNER);r.put("datasetHash",datasetHash);r.put("phase",phase);
        r.put("samplesPerEligiblePeriod",10L);r.put("maxTrainingSamplesPerSlice",64L);r.put("cachePeriod",(long)cachePeriod);
        r.put("materializedSamples",materializedSamples);r.put("materializeMs",materializeMs);
        r.put("materializeMsPerPeriod",materializedSamples>0?materializeMs/(materializedSamples/10.0):null);
        r.put("samplesPerSecond",materializeMs>0?materializedSamples*1000.0/materializeMs:null);
        r.put("trainingSamplesProcessed",pretrainSamples);r.put("trainingMs",trainingMs);r.put("epoch",(long)epoch);r.put("phaseOffset",(long)offset);
        r.put("onlineSamples",trainer.onlineSteps);r.put("completeIssue",completeIssue);r.put("partialIssue",partialIssue);r.put("nextPosition",(long)nextPosition);
        r.put("trainedThrough",completeIssue.isEmpty()?observedThrough:trainedThrough());r.put("trainedThroughOrdinal",trainedThroughOrdinal());
        int materializeEnd=cacheEndR24();
        r.put("inputNumbering",denseR24()?AtomInputPlanR23.ABI:"LEGACY_PHYSICAL_START_24");
        if(denseR24()){
            r.put("originalDataset",originalDataset);r.put("planHash",planHash);
            r.put("featureManifest",featureManifest);r.put("sourceRevision",sourceRevision);r.put("snapshotAt",planAt);
            r.put("trainRows",trainCount/10);r.put("selectRows",selectCount/10);r.put("excludedShortOrLate",excludedRows);
            r.put("lateTrainLabels",lateTrainLabels);r.put("lateSelectLabels",lateSelectLabels);
            r.put("trainLabelCutoff",trainBoundary);r.put("selectLabelCutoff",selectBoundary);
            r.put("nextSampleIndex",cachePeriod*10);r.put("lastCompletedDenseRow",cachePeriod-1);
            r.put("historicalInput","RECONSTRUCTED_AS_OF");r.put("independentFuture",false);
        }
        r.put("displayPhase",cachePeriod<materializeEnd?"MATERIALIZE":phase);
        r.put("materializationRequiredSamples",(long)trainCount+selectCount);
        r.put("materializationScope","TRAIN_AND_SELECT_ONLY;EXISTING_HOLDOUT_ROWS_RETAINED_NOT_READ_BY_OPTIMIZER");
        r.put("formalHoldoutDatasetSampleCount",holdoutCount);
        r.put("legacyMaterializedFormalHoldoutRows",Math.max(0L,materializedSamples-trainCount-selectCount));
        r.put("inputBoundary",observedThrough);r.put("legacyTrainedThroughIsInputBoundary",completeIssue.isEmpty());
        r.put("weightsTrainedThrough",ready()?trainedThrough():null);
        r.put("weightsTrainedThroughOrdinal",ready()?trainedThroughOrdinal():null);
        r.put("hitHeadReadout",trainer.net.referenceHitReadoutR341()?"REFERENCE_0_30_NO_SUPPORTED_DEVELOPMENT_BRIER_GAIN":"TRAINED_K3_HIT_HEAD");
        // R31-B06-C03: complete watermark advances only after position 10; partial positions are observed, not consumable.
        r.put("completeTrainedThroughIssue",ready()?completeIssue:null);
        r.put("completeTrainedThroughOrdinal",ready()?(partialIssue.isEmpty()?Long.valueOf(trainedThroughOrdinal()):completeIssue.isEmpty()?null:Long.valueOf(com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1(completeIssue))):null);
        r.put("partialObservedIssue",partialIssue.isEmpty()?null:partialIssue);
        r.put("partialInputSha256",partialInputHashR341.isEmpty()?null:partialInputHashR341);
        r.put("replayRoleBinding",replayRolesBoundR341?"TRAIN_THEN_COMMITTED_ONLINE_RESEARCH":"LEGACY_UNSCOPED");
        r.put("partialPositionsCommitted",partialIssue.isEmpty()?0L:(long)(nextPosition-1));
        r.put("consumerModelScope","SHARED_TEN_POSITION_COMPLETE_ISSUE_ONLY");
        r.put("consumable",consumableR31());
        r.put("publicationReady",ready());r.put("learningProtocol",protocolR24());
        if(ranking!=null)r.put("rankValidation",ranking.report(this));
        r.put("replayPolicy",replayPolicy);r.put("replayEvidenceRun",replayEvidenceRun);r.put("replayPolicyChanges",replayPolicyChanges);r.put("replayChangeQuality","REFUTABLE_RESEARCH_ALLOCATION_NOT_A_PROVED_GAIN_NO_MODEL_OR_ALPHA_RESET");r.put("primaryTrainingSamplesCommitted",pretrainSamples+trainer.onlineSteps);
        r.put("trainingCounterScope","PRETRAIN_VISITS_PLUS_NEW_ONLINE_POSITIONS;EXCLUDES_REPLAY_VISITS;NOT_INDEPENDENT_ISSUES");
        r.put("status",materializedSamples>0?"MEASURED":"INSUFFICIENT");r.put("quality","NO_NATURAL_QUALITY_CLAIM");r.put("validationRole","DEVELOPMENT_VALIDATION_FROM_ORIGINAL_SELECT_ONLY");r.put("currentValidationInputPolicy","ORIGINAL_SELECT_ONLY; FORMAL_CONFIRM_AND_FUTURE_TABLES_ARE_NOT_OPTIMIZER_INPUT");r.put("legacyValidationOriginUnknown",legacyValidationOriginUnknown);r.put("needsValidationRoleMigration",needsValidationRoleMigration);r.put("independentTrainingCalendarIssues",independentTrainingCalendarIssuesR335());r.put("independentTrainingCalendarIssuesScope","DISTINCT_HISTORICAL_TRAINING_ISSUES_VISITED_BY_PRETRAIN;NOT_INDEPENDENT_FUTURE_EVIDENCE");return r;
    }
    /** A shuffled first batch visits only a subset of historical TRAIN issues.
     * Repeated positions from one issue count once; later epochs cannot add new issues.
     * Unknown/inconsistent checkpoint history is not replaced by a full-dataset count.
     */
    Long independentTrainingCalendarIssuesR335() {
        if (pretrainSamples == 0) return 0L;
        if (pretrainSamples < 0) return null;
        if (pretrainSamples >= trainCount) return (trainCount + 9L) / 10L;
        if (!"TRAIN".equals(phase) || epoch != 0 || pretrainSamples != offset
                || order == null || order.length != trainCount) return null;
        BitSet issues = new BitSet((trainCount + 9) / 10);
        for (int index = 0; index < offset; index++) {
            int sample = order[index];
            if (sample < 0 || sample >= trainCount) return null;
            issues.set(sample / 10);
        }
        return (long) issues.cardinality();
    }
    public long serializedBoundR31(){return 16384L+(ranking==null?0:3L*RankSelectionR24.MAX_RECEIPT+8192)+3L*(datasetHash.length()+observedThrough.length()+completeIssue.length()+partialIssue.length()+replayEvidenceRun.length())+4L*(order==null?0:order.length)+(bestNet==null?0:bestNet.length)+new ModelArtifactR29(trainer,ftrl,datasetHash,completeIssue.isEmpty()?observedThrough:trainedThrough()).serializedBoundR31();}
    public static AtomNetSessionR30 decode(android.database.sqlite.SQLiteDatabase db,byte[] bytes,String hash){byte[] raw=CheckpointArtifactsR26.resolveSerializedR31(db,bytes);try(MemoryBudgetR31.Lease read=CheckpointArtifactsR26.readReservationR31("session-decode",6L*raw.length+1048576)){return decode(raw,hash);}}
    public byte[] encode(){
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream o=new DataOutputStream(bytes);
            o.writeInt(ranking!=null?0x30A70007:denseR24()?0x30A70006:0x30A70005);o.writeUTF(ABI);o.writeUTF(datasetHash);o.writeUTF(observedThrough);o.writeLong(observedThroughOrdinal);
            for(int v:new int[]{input,trainCount,selectCount,holdoutCount,cachePeriod,epoch,offset,step,bad,fillOffset,nextPosition})o.writeInt(v);
            o.writeUTF(phase);o.writeUTF(completeIssue);o.writeUTF(partialIssue);
            for(long v:new long[]{onlineObservedOrdinal,pretrainSamples,materializedSamples,materializeMs,trainingMs,units,loss.n})o.writeLong(v);
            for(double v:new double[]{best,lastLr,loss.mean,loss.m2,brier})o.writeDouble(v);
            o.writeInt(order==null?0:order.length);if(order!=null)new AtomWireR24().order(o,order);
            ModelArtifactR29.blob(o,bestNet);ModelArtifactR29.blob(o,new ModelArtifactR29(trainer,ftrl,datasetHash,completeIssue.isEmpty()?observedThrough:trainedThrough()).encode());
            o.writeBoolean(legacyValidationOriginUnknown);o.writeBoolean(needsValidationRoleMigration);o.writeUTF(protocolR24());o.writeUTF(replayPolicy);o.writeUTF(replayEvidenceRun);o.writeLong(replayPolicyChanges);
            o.writeBoolean(replayRolesBoundR341);o.writeUTF(partialInputHashR341);
            o.writeLong(hitHeadGainR341.n);o.writeDouble(hitHeadGainR341.mean);o.writeDouble(hitHeadGainR341.m2);
            if(denseR24()){
                o.writeUTF(originalDataset);o.writeUTF(planHash);o.writeUTF(featureManifest);
                o.writeLong(sourceRevision);o.writeLong(planAt);o.writeLong(trainBoundary);o.writeLong(selectBoundary);
                o.writeInt(excludedRows);o.writeInt(lateTrainLabels);o.writeInt(lateSelectLabels);
                if(ranking!=null)ranking.write(o);
            }
            o.close();return bytes.toByteArray();
        }catch(IOException e){throw new IllegalStateException("R30_MODEL_ENCODE",e);}
    }
    public static AtomNetSessionR30 decode(byte[] bytes,String hash){
        if(bytes==null||bytes.length>64<<20||!StatsR27.sha256(bytes).equals(hash))throw new IllegalArgumentException("R30_MODEL_CHECKSUM");
        try{
            DataInputStream d=new DataInputStream(new ByteArrayInputStream(bytes));int format=d.readInt();if(format<0x30A70001||format>0x30A70007||!ABI.equals(d.readUTF()))throw new IOException("ABI");
            String ds=d.readUTF(),through=d.readUTF();long ordinal=d.readLong();int[] v=new int[11];for(int i=0;i<v.length;i++)v[i]=d.readInt();
            if(v[0]<11||v[0]>4096||v[1]<=0||v[1]>1_000_000||v[2]<=0||v[2]>1_000_000||v[3]<0||v[3]>1_000_000)throw new IOException("shape");
            AtomNetSessionR30 s=new AtomNetSessionR30(ds,through,ordinal,v[0],v[1],v[2],v[3],true);
            s.cachePeriod=v[4];s.epoch=v[5];s.offset=v[6];s.step=v[7];s.bad=v[8];s.fillOffset=v[9];s.nextPosition=v[10];
            s.phase=d.readUTF();s.completeIssue=d.readUTF();s.partialIssue=d.readUTF();
            s.onlineObservedOrdinal=d.readLong();s.pretrainSamples=d.readLong();s.materializedSamples=d.readLong();s.materializeMs=d.readLong();s.trainingMs=d.readLong();s.units=d.readLong();s.loss.n=d.readLong();
            s.best=d.readDouble();s.lastLr=d.readDouble();s.loss.mean=d.readDouble();s.loss.m2=d.readDouble();s.brier=d.readDouble();
            int n=d.readInt();
            if(n!=0&&(n!=s.trainCount||n>d.available()/4))throw new IOException("shuffle");
            if(n>0){s.order=new int[n];new AtomWireR24().readPermutation(d,s.order);}
            s.bestNet=ModelArtifactR29.blob(d);byte[] inner=ModelArtifactR29.blob(d);ModelArtifactR29 a=ModelArtifactR29.decode(inner,StatsR27.sha256(inner));if(a.receiptCursorRequiresPersistenceRecovery)throw new IOException("INNER_LEGACY_RECEIPT_CURSOR_REQUIRES_DB_RECOVERY");s.trainer=a.trainer;s.ftrl=a.ftrl;
            if(format>=0x30A70002){s.legacyValidationOriginUnknown=d.readBoolean();s.needsValidationRoleMigration=d.readBoolean();}else{s.legacyValidationOriginUnknown=true;s.needsValidationRoleMigration=true;}
            if(format>=0x30A70003){if(!(format==0x30A70003?LEGACY_LEARNING_PROTOCOL:format==0x30A70007?RankSelectionR24.PROTOCOL:LEARNING_PROTOCOL).equals(d.readUTF()))throw new IOException("learning protocol");s.replayPolicy=d.readUTF();s.replayEvidenceRun=d.readUTF();s.replayPolicyChanges=d.readLong();if(!Arrays.asList("UNIFORM_63","OLD48_RECENT15").contains(s.replayPolicy)||s.replayPolicyChanges<0||(!s.replayEvidenceRun.isEmpty()&&!s.replayEvidenceRun.matches("[0-9a-f]{64}"))||!s.replayPolicy.equals("UNIFORM_63")&&s.replayEvidenceRun.isEmpty())throw new IOException("replay policy");}
            s.replayRolesBoundR341=format>=0x30A70004&&d.readBoolean();
            if(format>=0x30A70004)s.partialInputHashR341=d.readUTF();
            if(format>=0x30A70005){
                s.hitHeadGainR341.n=d.readLong();s.hitHeadGainR341.mean=d.readDouble();s.hitHeadGainR341.m2=d.readDouble();
                if(s.hitHeadGainR341.n<0||s.hitHeadGainR341.n>s.offset||!Double.isFinite(s.hitHeadGainR341.mean)
                        ||!Double.isFinite(s.hitHeadGainR341.m2)||s.hitHeadGainR341.m2<0)throw new IOException("hit readout validation");
            }
            else if(s.phase.endsWith("DEVELOPMENT_VALIDATION"))s.transition(s.phase);
            if(format>=0x30A70006){
                s.originalDataset=d.readUTF();s.planHash=HashingSU1.sha(d.readUTF());s.featureManifest=d.readUTF();
                s.sourceRevision=d.readLong();s.planAt=d.readLong();s.trainBoundary=d.readLong();s.selectBoundary=d.readLong();
                s.excludedRows=d.readInt();s.lateTrainLabels=d.readInt();s.lateSelectLabels=d.readInt();
                if(format==0x30A70007)s.ranking=RankSelectionR24.read(d,s.selectCount,s.phase,s.offset);
                if(!ds.equals(a.datasetHash)||!a.trainedThrough.equals(s.completeIssue.isEmpty()?through:s.trainedThrough()))
                    throw new IOException("R24_INNER_DATASET_OR_CURSOR");
            }
            if(!s.partialInputHashR341.isEmpty()&&(!s.partialInputHashR341.matches("[0-9a-f]{64}")||s.partialIssue.isEmpty()))throw new IOException("partial input identity");
            if(d.available()!=0||s.trainer.net.in!=s.input||s.nextPosition<1||s.nextPosition>10||s.offset<0||s.epoch<0||s.epoch>20||!Arrays.asList("TRAIN","EVAL_TRAIN","EVAL_SELECT","EVAL_HOLD","EVAL_ONLINE_HOLD","EVAL_DEVELOPMENT_VALIDATION","EVAL_ONLINE_DEVELOPMENT_VALIDATION","FILL","ONLINE").contains(s.phase))throw new IOException("cursor");
            s.validateCheckpointR335();
            return s;
        }catch(IOException|RuntimeException e){throw new IllegalArgumentException("R30_MODEL_DECODE",e);}
    }
    /** Shape/checksum alone cannot prove a recoverable cursor. No learned value is changed here. */
    void validateCheckpointR335() {
        if(!protocolR24().equals(trainer.net.protocolR24()))
            throw new IllegalArgumentException("R24_ATOM_WEIGHT_PURPOSE");
        if(ranking!=null)ranking.validate(this);
        long all=(long)trainCount+selectCount+holdoutCount;
        int first=denseR24()?0:com.ethk3.novaonepro.AtomReplayR27.MIN_ROWS;
        if(denseR24()&&(trainCount%10!=0||selectCount%10!=0||holdoutCount%10!=0||all>50000
                ||cachePeriod>cacheEndR24()||cachePeriod*10L!=materializedSamples
                ||cachePeriod<cacheEndR24()&&(!"TRAIN".equals(phase)||pretrainSamples!=0||step!=0||epoch!=0||order!=null)
                ||trainBoundary<=0||trainBoundary>=selectBoundary||selectBoundary>planAt
                ||excludedRows<0||lateTrainLabels<0||lateSelectLabels<0||!replayRolesBoundR341
                ||!partialIssue.isEmpty()&&partialInputHashR341.isEmpty()
                ||trainer.onlineSteps%10!=nextPosition-1||input!=17+com.ethk3.novaonepro.AtomReplayR27.eligible().length
                ||!datasetHash.equals(namespaceR24(AtomInputPlanR23.namespace(originalDataset,planHash,planAt,sourceRevision,
                        featureManifest,trainCount/10,selectCount/10)))))
            throw new IllegalArgumentException("R24_ATOMNET_DENSE_CHECKPOINT_RANGE");
        if(cachePeriod<first||cachePeriod>first+(all+9)/10
                ||pretrainSamples<0||materializedSamples<0||materializedSamples>all
                ||materializeMs<0||trainingMs<0||units<0||step<0||bad<0||fillOffset<0
                ||fillOffset>Math.min(AtomNetTrainerR27.REPLAY,(long)trainCount+selectCount)
                ||trainer.onlineSteps<0||onlineObservedOrdinal<0||loss.n<0
                ||!Double.isFinite(lastLr)||lastLr<=0||Double.isNaN(best)||best==Double.NEGATIVE_INFINITY
                ||!Double.isFinite(loss.mean)||!Double.isFinite(loss.m2)||loss.m2<0
                ||!Double.isFinite(brier)||brier<0)
            throw new IllegalArgumentException("R335_ATOMNET_CHECKPOINT_RANGE");
        int limit="TRAIN".equals(phase)||"EVAL_TRAIN".equals(phase)?trainCount:
                phase.startsWith("EVAL_")?selectCount:0;
        if(offset>limit||order!=null&&order.length!=trainCount
                ||"TRAIN".equals(phase)&&(offset>=trainCount
                    ||epoch>=AtomNetTrainerR27.MAX_EPOCHS||offset>0&&order==null)
                ||nextPosition==1&&!partialIssue.isEmpty()
                ||nextPosition>1&&(partialIssue.isEmpty()||!"ONLINE".equals(phase))
                ||!partialIssue.isEmpty()&&(completeIssue.isEmpty()||partialIssue.compareTo(completeIssue)<=0)
                ||("ONLINE".equals(phase)||"EVAL_ONLINE_DEVELOPMENT_VALIDATION".equals(phase))&&completeIssue.isEmpty()
                ||onlineObservedOrdinal>0&&onlineObservedOrdinal<observedThroughOrdinal)
            throw new IllegalArgumentException("R335_ATOMNET_CHECKPOINT_CURSOR");
    }
}
