package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.AtomReplayR27;
import com.ethk3.novaonepro.TargetIssueResolver;
import android.database.Cursor;
import java.util.*;

/** Runs on r27-atomnet only. Prepare/replay/train outside the sole short writer transaction. */
public final class AtomNetRuntimeR30 {
    private AtomNetRuntimeR30(){}
    static ResearchPoolR27.Outcome step(RuntimeR27 rt,ResearchPoolR27.Worker w)throws Exception{
        AtomNetPublicationR31.requireConsumerSchemaR342(w.ro);
        AtomNetSessionR30 saved=rt.atomSessionR30;
        if(saved!=null){
            if(!saved.denseR24())return ResearchPoolR27.Outcome.idle("ATOMNET_LEGACY_CURSOR_ISOLATED",0,-1);
            if(!AtomInputStoreR24.admitted(w.ro,saved))
                return reopenCorrected(rt,w,saved);
            OnlineResearchWindowR30R1.register(w,saved.datasetHash);
            // Forecast before a training slice can yield, using only the last committed complete model.
            // Partial positions and validation do not prevent this independent read-only consumer.
            if(forecastModelR32(rt,saved)!=null)forecast(rt,w,saved);
        }
        // R32.5 archive maintenance has its own fenced task; an old damaged segment
        // must not become a prerequisite for restoring or training this learner.
        if(saved==null){
            // Cold start: a published checkpoint may be a file reference. Register this database's owned
            // checkpoint directory first instead of relying on another module having called forStore earlier.
            CheckpointArtifactsR26.forStore(w.store());
            String restoringHead=AtomNetPublicationR31.currentStateHash(w.ro);
            saved=AtomNetStoreR30.restore(w.ro);
            if(saved!=null){
                if(!saved.denseR24())return ResearchPoolR27.Outcome.idle("ATOMNET_LEGACY_CURSOR_ISOLATED",0,-1);
                if(!AtomInputStoreR24.admitted(w.ro,saved))return reopenCorrected(rt,w,saved);
                ReplayDatasetR27 restoredData=AtomNetStoreR30.dataset(w.ro,saved.datasetHash);
                AtomInputPlanR23 restoredPlan=AtomInputStoreR24.reopen(w.ro,restoredData,saved);
                ModelSurfaceProviderR30.FrozenModelRef restoredModel=AtomNetStoreR30.publicationModelR31(w.ro,saved);
                if(!restoringHead.equals(AtomNetPublicationR31.currentStateHash(w.ro)))
                    return ResearchPoolR27.Outcome.idle("COLD_ATOMNET_SOURCE_CHANGED_RETRY",0,-1);
                rt.atomPlanR24=restoredPlan;rt.restoreAtomStateR32(saved,restoredModel);
                return ResearchPoolR27.Outcome.progress(1,saved.units);
            }
            if(rt.evoData==null)return ResearchPoolR27.Outcome.idle("DEPENDENCY(r27-replay-dataset)",0,-1);
            AtomSourceR35 choice;
            try{choice=AtomSourceR35.cold(w.ro,rt.evoData,rt.evoCache,rt.pendingCache);}
            catch(IllegalStateException waiting){
                if(!String.valueOf(waiting.getMessage()).startsWith("R23_"))throw waiting;
                return ResearchPoolR27.Outcome.idle(waiting.getMessage(),0,-1);
            }
            if(choice==null)return ResearchPoolR27.Outcome.idle("DEPENDENCY(ATOMNET_EXACT_SOURCE_PIN)",0,-1);
            AtomInputPlanR23 plan=choice.plan;
            saved=AtomNetSessionR30.rankedR24(plan,choice.revision);
            if(!AtomInputStoreR24.admitted(w.ro,saved))
                return ResearchPoolR27.Outcome.idle("DEPENDENCY(ATOMNET_REPIN_SOURCE)",0,-1);
            try(MemoryBudgetR31.Lease work=AtomNetPublicationR31.workReservationR31(saved)){
                ResearchWriteQueueR27.Batch start=new ResearchWriteQueueR27.Batch();long now=System.currentTimeMillis();AtomInputStoreR24.begin(start,plan,saved,now);
                try(AtomNetPublicationR31.Prepared publication=AtomNetPublicationR31.prepare(w.store(),w.ro,start,saved,now,"")){
                    stage(w,publication);publication.verifyPrepared(w.ro);RuntimeR27.submit(w,"ATOMNET_R30_INIT",publication.publicationBatch(start,saved),false,publication.id);
                    // The detached plan becomes visible only after an independent persisted readback.
                    AtomNetSessionR30 committed=AtomNetStoreR30.restore(w.ro);
                    if(committed==null||!publication.stateHash.equals(StatsR27.sha256(committed.encode())))
                        throw new IllegalStateException("R24_ATOM_INIT_READBACK");
                    rt.atomPlanR24=AtomInputStoreR24.reopen(w.ro,AtomNetStoreR30.dataset(w.ro,committed.datasetHash),committed);
                    rt.publishAtomStateR31(committed,publication.model);return ResearchPoolR27.Outcome.progress(1,0);
                }
            }
        }
        AtomInputPlanR23 plan=rt.atomPlanR24;
        if(plan==null)rt.atomPlanR24=plan=AtomInputStoreR24.reopen(w.ro,AtomNetStoreR30.dataset(w.ro,saved.datasetHash),saved);
        saved.requirePlanR24(plan);
        try(MemoryBudgetR31.Lease work=AtomNetPublicationR31.workReservationR31(saved)){
        final String expectedCheckpointR31=AtomNetPublicationR31.currentStateHash(w.ro);
        if(!saved.partialIssue.isEmpty()&&saved.partialInputHashR341.isEmpty())
            return recoverUnboundPartialR341(rt,w,saved,expectedCheckpointR31);
        final AtomNetProgressR33.Frame progressBeforeR33=progressFrameR33(saved);
        // Copy before computing: no failed/cancelled write can mutate the committed/published learner.
        byte[] previous=saved.encode();
        if(!AtomStepR35.sameParent(w.ro,expectedCheckpointR31,previous)){
            rt.atomSessionR30=null;rt.atomPlanR24=null;rt.atomSampleOffsetsR24.clear();
            return ResearchPoolR27.Outcome.idle("R35_ATOM_REOPEN_DURABLE_PARENT",0,-1);
        }
        AtomNetSessionR30 next=AtomNetSessionR30.decode(previous,StatsR27.sha256(previous));
        next.bindReplayRolesR341();
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();long now=System.currentTimeMillis();int n=0;ModelReplayStudyR30R1.ReplayDecision replayDecision=null;
        String trainingSource="H_TRAIN|"+saved.epoch+"|"+saved.offset;
        String onlineWindow=null;
        // Formal confirmation labels never enter the optimizer. Materializing their unused
        // feature rows used to delay the first gradient without supplying a consumer.
        // Existing original holdout rows remain intact; new work stops at SELECT.
        int end=next.cacheEndR24();
        boolean verifiedEvaluation=false;
        if(next.cachePeriod<end){
            long begin=System.nanoTime();
            n=materializeR24(b,plan,next,w::cancelled,CooperativeContinuationR26::computeClockR24,
                    CooperativeContinuationR26.installed()?CooperativeContinuationR26::yieldComputationR24:null);
            // Keep the original wall elapsed metric comparable across upgrades.
            next.materializeMs+=(System.nanoTime()-begin)/1_000_000L;
        }else if(!next.ready()){
            long began=CooperativeContinuationR26.computeClockR24();
            var samples=AtomNetStoreR30.samples(w.ro,next,plan,rt.atomSampleOffsetsR24);
            java.util.function.BooleanSupplier stop=()->w.cancelled()||
                    CooperativeContinuationR26.computeClockR24()-began>=80_000_000L;
            if(!next.needsValidationRoleMigration&&next.phase.startsWith("EVAL_")){
                n=evaluateR24(next,samples,stop);
                verifiedEvaluation=true;
            }else n=next.researchSliceR24(samples,stop);
        }else{
            final long sourceRevision=SchemaR27.liveSourceRevision(w.ro);
            String owed=OnlineResearchWindowR30R1.firstOwed(w.ro,next.datasetHash,next.completeIssue,next.partialIssue);
            if(owed==null)return ResearchPoolR27.Outcome.idle("WAIT_NEXT_REGISTERED_WINDOW",next.trainer.onlineSteps,-1);
            OnlineResearchWindowR30R1.Label label=OnlineResearchWindowR30R1.nextLabel(w.ro,next.datasetHash,next.completeIssue,owed);
            if(label==null)return ResearchPoolR27.Outcome.idle("WAIT_OLDEST_REGISTERED_DRAW:"+owed,next.trainer.onlineSteps,-1);
            if(label.excludedNoPredraw()&&next.partialIssue.isEmpty())
                return recordUnavailableR341(w,b,sourceRevision,label,next,"VERIFIED_TERMINAL_WITHOUT_PREDRAW",now);
            if(!label.authoritative())return ResearchPoolR27.Outcome.idle(
                    "WAITING_EXACT_AUTHORITATIVE_SETTLEMENT:"+label.issue,next.trainer.onlineSteps,-1);
            long ordinal=TargetIssueResolver.sequenceOrdinalSU1(label.issue);
            label.window.require(ordinal,label.seen);
            if(label.settledAt>now||label.seen>now)return ResearchPoolR27.Outcome.idle(
                    "WAITING_SETTLEMENT_CLOCK:"+label.issue,next.trainer.onlineSteps,-1);
            final String dataset=next.datasetHash,window=label.window.id;
            AtomPredrawR24.Inputs frozen=AtomPredrawR24.load(w.ro,next,label);
            ReplayDatasetR27 recent=AtomTrafficR24.labelRows(w.ro,label,frozen);
            if(recent==null)return ResearchPoolR27.Outcome.idle("ONLINE_LABEL_SOURCE_CHANGED",next.trainer.onlineSteps,-1);
            int t=recent.size()-1;
            if(frozen==null){
                if(!next.partialIssue.isEmpty())return ResearchPoolR27.Outcome.idle(
                        "BLOCKED_PARTIAL_ISSUE_PIT_INPUT_MISSING",next.trainer.onlineSteps,-1);
                // A late reconstruction never gets credited as a predraw result. Persist it
                // separately and read the original through the independent reader before Adam.
                long cutoff=label.open-LiveShadowsR27.FREEZE_MARGIN_MS;
                AtomReplayR27.VisibleFrame rebuilt=cutoff>0?AtomReplayR27.buildAsOf(recent,t,cutoff):null;
                if(rebuilt==null)return recordUnavailableR341(w,b,sourceRevision,label,next,
                        "INSUFFICIENT_VISIBLE_CONSECUTIVE_PREDRAW_CONTEXT",now);
                AtomPredrawR24.Inputs input=AtomPredrawR24.Inputs.from(rebuilt.frame);
                requireLabel(b,sourceRevision,label);
                AtomInputStoreR24.guard(b,next);
                AtomPredrawR24.stage(b,next,recent,t,rebuilt,input,cutoff,now,label.open,sourceRevision,
                        SchemaR27.liveSourceSchemaVersion(w.ro),label.window,null);
                RuntimeR27.submit(w,"ATOMNET_REBUILD_RESEARCH_ONLY",b);
                return ResearchPoolR27.Outcome.progress(1,next.trainer.onlineSteps);
            }
            String inputHash=HashingSU1.fields("R24_SETTLED_TEN_POSITION_SET",dataset,window,
                    label.issue,label.drawHash,label.settlementHash,frozen.receipt);
            if(!next.partialIssue.isEmpty()&&!inputHash.equals(next.partialInputHashR341))
                return ResearchPoolR27.Outcome.idle("BLOCKED_PARTIAL_INPUT_IDENTITY:"+label.issue,next.trainer.onlineSteps,-1);
            int p=next.nextPosition-1;
            int cls=recent.draws[t][p]-1,hit=AtomReliabilityR24.hit(frozen.frequency[p],cls);
            double[] x=frozen.values[p];
            if(frozen.live){
                AtomPredrawR24.feedback(b,next,label,frozen,p,cls,sourceRevision,now);
                settle(b,w,label.issue,p+1,hit,now);
            }
            requireLabel(b,sourceRevision,label);
            replayDecision=ModelReplayStudyR30R1.allocateReplay(w.ro,next,b);
            next.online(new AtomNetTrainerR27.Sample(x,hit,cls,AtomNetSessionR30.eventKey(label.issue,p+1)),label.issue,ordinal,p+1,inputHash);
            trainingSource=AtomNetSessionR30.eventKey(label.issue,p+1);
             onlineWindow=window+"|"+frozen.history+"|"+label.drawHash+"|"+label.settlementHash+"|"+frozen.receipt;
            n=1;
        }
        if(!verifiedEvaluation)AtomNetProgressR33.validate(progressBeforeR33,progressFrameR33(next),n);
        AtomNetProgressR33.validatePlan(saved,next,plan,n);
        try(AtomNetPublicationR31.Prepared publication=AtomNetPublicationR31.prepare(w.store(),w.ro,b,next,System.currentTimeMillis(),expectedCheckpointR31)){
            boolean inline=publication.trainingOnly(next);
            if(!inline)stage(w,publication);
            publication.verifyPrepared(w.ro);
            ModelReplayStudyR30R1.recordReplayDecision(b,next,replayDecision,publication.stateHash);
            AtomStepR35 transition=optimizer(b,next,publication,expectedCheckpointR31,trainingSource,onlineWindow,now);
            try{RuntimeR27.submit(w,"ATOMNET_R30_SLICE",publication.publicationBatch(b,next,inline),false,publication.id);}catch(IllegalStateException changed){if(QualificationInboxR29.precondition(changed))return ResearchPoolR27.Outcome.idle("DEPENDENCY(NEURAL_SOURCE_CHANGED_PREPARED_RETRY)",saved.trainer.onlineSteps,-1);throw changed;}
            AtomStepR35.verifyCommitted(w.ro,publication,next,transition);
            rt.publishAtomStateR31(next,publication.model);
        }
        if(forecastModelR32(rt,next)!=null)forecast(rt,w,next);
        return ResearchPoolR27.Outcome.progress(n,++rt.atomUnitsR30);
        }
    }
    /**
     * Evaluation has no gradient or publication of its own until the end
     * of one split. Combine consecutive, individually verified evaluation
     * pages on the private copy only. Keep the existing CPU deadline, the
     * 64-row prefetch, and the 120-row numerical cursor contract per page.
     * Stop on the first receipt even if another page could fit. The enclosing
     * publication is still fenced to the previous durable state hash.
     */
    static int evaluateR24(AtomNetSessionR30 s,AtomNetSessionR30.Samples samples,
                           java.util.function.BooleanSupplier yieldNow){
        final String phase=s.phase;
        if(s.needsValidationRoleMigration||!phase.startsWith("EVAL_")||
                !s.denseR24()||s.cachePeriod!=s.cacheEndR24())
            throw new IllegalArgumentException("R24_EVAL_BATCH_DOMAIN");
        int bound=phase.equals("EVAL_TRAIN")?s.trainCount:s.selectCount;
        int total=0;
        for(int page=0;page<8;page++){
            if(page!=0){
                if(yieldNow.getAsBoolean())break;
                CooperativeContinuationR26.poll();
            }
            var before=progressFrameR33(s);
            int n=s.researchSliceR24(samples,yieldNow);
            var after=progressFrameR33(s);
            AtomNetProgressR33.validate(before,after,n);
            int cursor=before.offset+n;
            boolean complete=cursor==bound;
            if(n<1||cursor>bound||before.trained!=after.trained||before.online!=after.online||
                    before.materialized!=after.materialized||before.fill!=after.fill||
                    (complete?after.offset!=0||phase.equals(after.phase)||s.receipts.size()!=1:
                        cursor!=after.offset||!phase.equals(after.phase)||!s.receipts.isEmpty()||
                        before.epoch!=after.epoch))
                throw new IllegalStateException("R24_EVAL_BATCH_BOUNDARY");
            total+=n;
            if(complete||n<120)break;
        }
        return total;
    }
    /**
     * Work on a detached state and a private unpublished batch only. A parked
     * worker can finish at most one existing publication page across grants.
     * A cancelled page is discarded by the caller. Readers can only see the
     * previous complete checkpoint, never a half-prepared ten-position frame.
     */
    static int materializeR24(ResearchWriteQueueR27.Batch batch,AtomInputPlanR23 plan,
                              AtomNetSessionR30 next,java.util.function.BooleanSupplier cancelled,
                              java.util.function.LongSupplier clock,Runnable park){
        next.requirePlanR24(plan);
        final int first=next.cachePeriod,end=next.cacheEndR24();
        if(first<0||end!=plan.rows()||first>=end||next.materializedSamples!=first*10L)
            throw new IllegalStateException("R24_ATOM_OPEN_PAGE_CURSOR");
        int boundary=first<plan.trainRows?plan.trainRows:end;
        int stop=Math.min(boundary,first+AtomNetPublicationR31.MAX_SAMPLES/10);
        long since=clock.getAsLong();
        while(next.cachePeriod<stop){
            CooperativeContinuationR26.poll();
            if(cancelled.getAsBoolean())throw new java.util.concurrent.CancellationException("R24_ATOM_PAGE_CANCELLED");
            if(appendPositionInputs(batch,plan,next)!=10)throw new IllegalStateException("R24_ATOM_TEN_REQUIRED");
            next.cachePeriod++;
            if(next.cachePeriod<stop&&clock.getAsLong()-since>=100_000_000L){
                if(park==null)break;
                park.run();
                since=clock.getAsLong();
            }
        }
        if(cancelled.getAsBoolean())throw new java.util.concurrent.CancellationException("R24_ATOM_PAGE_CANCELLED");
        int count=10*(next.cachePeriod-first);
        next.materializedSamples+=count;
        return count;
    }
    static int appendPositionInputs(ResearchWriteQueueR27.Batch batch,AtomInputPlanR23 plan,AtomNetSessionR30 state){
        return AtomInputStoreR24.append(batch,plan,state);
    }
    /** Original pre-v6 control for isolated, pre-existing engineering fixtures only.
     * No production claim enters this branch. Rebuild v6 solely through the recorded-time plan. */
    public static int appendPositionInputs(ResearchWriteQueueR27.Batch batch,ReplayDatasetR27 data,AtomNetSessionR30 state){
        if(state.denseR24())return appendPositionInputs(batch,AtomInputPlanR23.prepare(data,state.planAt),state);
        if(!state.datasetHash.equals(data.datasetHash))throw new IllegalArgumentException("ATOMNET_DATASET_SUBSTITUTION");
        int row=state.cachePeriod;
        AtomReplayR27.Frame frame=AtomReplayR27.build(data,row,row+1);
        for(int pos=0;pos<10;pos++){
            if(frame.values[pos]==null)throw new IllegalStateException("R30_POSITION_MISSING_INPUT:"+row+":"+(pos+1));
            double[] inputs=AtomNetR27.positionedInput(AtomReplayR27.features(frame.values[pos],frame.present[pos],true),pos+1);
            AtomNetStoreR30.sample(batch,state.datasetHash,(row-AtomReplayR27.MIN_ROWS)*10+pos,data.issues[row],
                    pos+1,inputs,frame.hit[pos],frame.actual[pos]-1);
        }
        return 10;
    }

    private static ResearchPoolR27.Outcome reopenCorrected(RuntimeR27 rt,ResearchPoolR27.Worker w,
            AtomNetSessionR30 prior)throws Exception{
        // Pending migrations and missing proofs are not corrections. Only a positively
        // invalidated pin and an independently committed replacement can supersede a head.
        FeatureCacheR27 replacement=rt.evoCache;
        if(replacement==null||replacement.readbackR24()==null||replacement.data.datasetHash.equals(prior.originalDataset)
                ||ResearchInputPinR30R1.loadCurrentResult(w.ro,prior.originalDataset).state!=ResearchInputPinR30R1.LoadState.SOURCE_INVALIDATED)
            return ResearchPoolR27.Outcome.idle("DEPENDENCY(ATOMNET_SOURCE_REPAIR_OR_VERIFIED_PIN)",0,-1);
        long revision=((Number)replacement.readbackR24().get("revision")).longValue();
        ReplayPinReadbackR24.verify(w.ro,replacement.data,revision,false);
        String expected=StatsR27.sha256(prior.encode());
        ResearchWriteQueueR27.Batch b=AtomInputStoreR24.invalidate(prior,expected,replacement.data.datasetHash,revision);
        RuntimeR27.submit(w,"ATOMNET_R24_INVALIDATED_PIN",b);
        rt.atomPublicationR30=null;rt.atomSessionR30=null;rt.atomPlanR24=null;rt.atomSampleOffsetsR24.clear();
        return ResearchPoolR27.Outcome.progress(1,0);
    }
    public static void appendOptimizer(ResearchWriteQueueR27.Batch b,AtomNetSessionR30 next,AtomNetPublicationR31.Prepared publication,
                                       String expectedCheckpointR31,String trainingSource,String onlineWindow,long now){
            optimizer(b,next,publication,expectedCheckpointR31,trainingSource,onlineWindow,now);
    }
    private static AtomStepR35 optimizer(ResearchWriteQueueR27.Batch b,AtomNetSessionR30 next,AtomNetPublicationR31.Prepared publication,
                                         String expectedCheckpointR31,String trainingSource,String onlineWindow,long now){
            AtomNetR27.OptimizerStep optimizer=next.trainer.net.lastStep();
            if(optimizer!=null){
                String input=onlineWindow==null?optimizer.inputHash:HashingSU1.fields(optimizer.inputHash,onlineWindow);
                String role=onlineWindow==null?SplitR27.TRAIN:"ONLINE_RESEARCH";
                b.add("INSERT OR IGNORE INTO r34_atomnet_optimizer_step VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    publication.id,expectedCheckpointR31,publication.stateHash,next.datasetHash,
                    role,trainingSource,input,optimizer.adamStep,
                    optimizer.batchSize,optimizer.gradientNorm,optimizer.parameterChange,optimizer.batchLoss,now);
                AtomStepR35 transition=ResearchProvenanceGraphR30R1.optimizerParametersR342(b,next,optimizer,publication.id,
                    expectedCheckpointR31,publication.stateHash,role,trainingSource,input,now);
                if(onlineWindow!=null)ResearchProvenanceGraphR30R1.onlineInputsR341(b,next,publication.id,
                    publication.stateHash,onlineWindow,trainingSource,input,now);
                return transition;
            }
            return null;
    }

    private static ResearchPoolR27.Outcome recoverUnboundPartialR341(RuntimeR27 rt,ResearchPoolR27.Worker worker,
            AtomNetSessionR30 prior,String expected)throws Exception {
        AtomNetSessionR30 base=AtomNetStoreR30.legacyPartialBaseR341(worker.ro,prior,expected);
        if(base==null)return ResearchPoolR27.Outcome.idle("BLOCKED_LEGACY_PARTIAL_BASE_UNVERIFIED:"+prior.partialIssue,prior.trainer.onlineSteps,-1);
        base.bindReplayRolesR341();
        long now=System.currentTimeMillis();
        ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
        batch.add("INSERT OR IGNORE INTO r29_legacy_model_checkpoint(owner,artifact_hash,artifact,trained_through,online_steps,learning_rate,last_check_logloss,archived_at,reason)"
                +" SELECT owner,state_hash,artifact,trained_through,?,?,NULL,?,'R341_LEGACY_PARTIAL_ORIGINAL_PRESERVED_BEFORE_EXACT_ANCESTOR_REPLAY'"
                +" FROM r29_model_checkpoint WHERE owner=? AND state_hash=?",prior.trainer.onlineSteps,prior.trainer.onlineLr,now,AtomNetSessionR30.OWNER,expected);
        try(AtomNetPublicationR31.Prepared publication=AtomNetPublicationR31.prepare(worker.store(),worker.ro,batch,base,now,expected)){
            stage(worker,publication);
            publication.verifyPrepared(worker.ro);
            try{RuntimeR27.submit(worker,"ATOMNET_LEGACY_PARTIAL_REPLAY_BASE",publication.publicationBatch(batch,base),false,publication.id);}
            catch(IllegalStateException stale){
                if(!QualificationInboxR29.precondition(stale))throw stale;
                return ResearchPoolR27.Outcome.idle("LEGACY_PARTIAL_HEAD_CHANGED_RETRY",prior.trainer.onlineSteps,-1);
            }
            rt.publishAtomStateR31(base,publication.model);
            return ResearchPoolR27.Outcome.progress(1,++rt.atomUnitsR30);
        }
    }
    private static ResearchPoolR27.Outcome recordUnavailableR341(ResearchPoolR27.Worker w,ResearchWriteQueueR27.Batch batch,
            long revision,OnlineResearchWindowR30R1.Label label,AtomNetSessionR30 state,String reason,long now)throws Exception {
        requireLabel(batch,revision,label);
        batch.add("INSERT OR IGNORE INTO r34_atomnet_unavailable_label VALUES(?,?,?,?,?,?,?)",
            state.datasetHash,label.issue,label.window.id,revision,label.seen,reason,now);
        try { RuntimeR27.submit(w,"ATOMNET_ONLINE_UNAVAILABLE_INPUT",batch); }
        catch(IllegalStateException stale) {
            if(!QualificationInboxR29.precondition(stale))throw stale;
            return ResearchPoolR27.Outcome.idle("ONLINE_LABEL_CHANGED_RETRY:"+label.issue,state.trainer.onlineSteps,-1);
        }
        return ResearchPoolR27.Outcome.progress(1,state.trainer.onlineSteps);
    }
    private static void requireLabel(ResearchWriteQueueR27.Batch batch,long revision,OnlineResearchWindowR30R1.Label label){
        batch.guardBefore(db->revision>=0&&SchemaR27.liveSourceRevision(db)==revision
                &&SchemaR27.liveSourceTriggersValid(db)&&ResearchInputPinR30R1.runValid(db,label.window.id)
                &&OnlineResearchWindowR30R1.matchesSettledLabel(db,label)?0:-1);
    }
    private static AtomNetProgressR33.Frame progressFrameR33(AtomNetSessionR30 s){
        return new AtomNetProgressR33.Frame(s.datasetHash,s.phase,s.materializedSamples,s.pretrainSamples,s.trainer.onlineSteps,s.epoch,s.offset,s.fillOffset,s.nextPosition,s.completeIssue,s.partialIssue);
    }
    private static void stage(ResearchPoolR27.Worker w,AtomNetPublicationR31.Prepared publication)throws InterruptedException{
        int chunk=0;for(ResearchWriteQueueR27.Batch staging:publication.stagingBatches())RuntimeR27.submit(w,"ATOMNET_R31_STAGE_"+chunk,staging,false,publication.id+"|STAGE|"+(chunk++));
    }
    static void settle(ResearchWriteQueueR27.Batch batch,ResearchPoolR27.Worker w,String issue,int position,int hit,long now){
        String suffix=String.format(java.util.Locale.ROOT,"_R30_P%02d",position);
        try(Cursor c=w.ro.rawQuery("SELECT p_hit FROM r30_atomnet_forecast WHERE target_issue=? AND position=? AND frozen_at<deadline_at",new String[]{issue,Integer.toString(position)})){
            if(c.moveToFirst()){double p=c.getDouble(0);batch.add("INSERT OR IGNORE INTO r27_brier_pair VALUES(?,?,?,?,?,?,?,?)",issue,"FUTURE","ATOMNET"+suffix,p,.3,hit,(.3-hit)*(.3-hit)-(p-hit)*(p-hit),now);}
        }
        long ordinal;try{ordinal=TargetIssueResolver.sequenceOrdinalSU1(issue);}catch(RuntimeException fixture){return;}
        if(position!=(int)Math.floorMod(ordinal,10L)+1)return;
        for(String model:new String[]{"ATOMNET","FTRL"})try(Cursor c=w.ro.rawQuery("SELECT p_model FROM r27_atomnet_pending WHERE target_issue=? AND model=? AND frozen_at<deadline_at",new String[]{issue,model})){
            if(c.moveToFirst()){double p=c.getDouble(0);batch.add("INSERT OR IGNORE INTO r27_brier_pair VALUES(?,?,?,?,?,?,?,?)",issue,"FUTURE",model,p,.3,hit,(.3-hit)*(.3-hit)-(p-hit)*(p-hit),now);}
        }
    }
    static ModelSurfaceProviderR30.FrozenModelRef forecastModelR32(RuntimeR27 rt,AtomNetSessionR30 state){
        RuntimeR27.AtomPublicationR30 publication=rt.atomPublicationR30;
        return publication==null||publication.state!=state?null:publication.model;
    }
    static void forecast(RuntimeR27 rt,ResearchPoolR27.Worker w,AtomNetSessionR30 state)throws Exception{
        // Only a model published after a complete issue may be consumed. The learner can independently be
        // training positions 1..9 or validating; its mutable network and watermark are not prediction inputs.
        ModelSurfaceProviderR30.FrozenModelRef modelRef=forecastModelR32(rt,state);
        if(modelRef==null)return;
        var pending=AtomTrafficR24.pending(w.ro,modelRef.trainedThroughOrdinal,System.currentTimeMillis());
        if(pending==null)return;
        long targetOrdinal=pending.ordinal,deadline=pending.deadline;
        String target=pending.target;
        long revision=SchemaR27.liveSourceRevision(w.ro),schema=SchemaR27.liveSourceSchemaVersion(w.ro);
        if(revision<0||schema<0||!SchemaR27.liveSourceTriggersValid(w.ro))return;
        ReplayDatasetR27 recent=StoreR27.loadDataset(w.ro,AtomReplayR27.HISTORY+64);
        if(!pending.sameSource(recent))return;
        long decision=System.currentTimeMillis();
        if(decision>=deadline-LiveShadowsR27.FREEZE_MARGIN_MS||modelRef.availableAt>decision)return;
        ReplayDatasetR27 slot=recent.append(new ReplayDatasetR27.Row(target,targetOrdinal,new int[]{1,2,3,4,5,6,7,8,9,10},
                deadline,-1L,ReplayDatasetR27.READER_ABI_R31,"TARGET_UNOBSERVED"));
        AtomReplayR27.VisibleFrame visible=AtomReplayR27.buildAsOf(slot,slot.size()-1,decision);
        if(visible==null)return;
        AtomReplayR27.Frame frame=visible.frame;
        if(forecastModelR32(rt,state)!=modelRef)return; // do not mix two committed publications
        AtomBoardR35 board=new AtomBoardR35(w.ro,modelRef,targetOrdinal,visible.historyHash);
        boolean completeCurrent=state.consumableR31()&&modelRef.trainedThroughOrdinal==state.trainedThroughOrdinal()
                &&modelRef.weightsHash.equals(StatsR27.sha256(state.trainer.net.encode()));
        AtomPredrawR24.Inputs inputs=AtomPredrawR24.Inputs.from(frame);
        inputs.live=true;
        String modelHash=modelRef.modelHash;long prepared=System.currentTimeMillis();ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
        OnlineResearchWindowR30R1.Window researchWindow=OnlineResearchWindowR30R1.find(w.ro,state.datasetHash,targetOrdinal);
        ModelSurfaceProviderR30.FrozenModelRef previous=researchWindow==null?null:ModelReplayStudyR30R1.previous(w.ro,modelRef,targetOrdinal,prepared);
        for(int i=0;i<10;i++){
            if(frame.values[i]==null) return;
            double[] x=inputs.values[i];
            long preparedAt=System.currentTimeMillis();
            if(preparedAt>=deadline-LiveShadowsR27.FREEZE_MARGIN_MS)return;
            ModelSurfaceProviderR30.Pit pit=new ModelSurfaceProviderR30.Pit(targetOrdinal,recent.ordinals[recent.size()-1],i+1,visible.historyHash,x,visible.lastKnownAt,preparedAt,preparedAt,deadline);
            ModelSurfaceProviderR30.Prediction prediction=board.predict(pit);
            ModelSurfaceProviderR30.Surface surface=prediction.surface;
            ModelReplayStudyR30R1.appendRequestedR335(w.ro,batch,researchWindow,pit,surface,previous);
            ModelSurfaceStoreR30.surface(batch,surface,i==0?modelRef:null);
            inputs.predictions[i]=new AtomReliabilityR24.Position(prediction.hit,surface.probabilities(),inputs.frequency[i]);
        }
        AtomPredrawR24.calibrate(w.ro,state.datasetHash,researchWindow,targetOrdinal,decision,inputs);
        long at=System.currentTimeMillis();
        if(at>=deadline-LiveShadowsR27.FREEZE_MARGIN_MS||forecastModelR32(rt,state)!=modelRef)return;
        for(int i=0;i<10;i++){
            double[] x=inputs.values[i];
            AtomReliabilityR24.Position prediction=inputs.predictions[i];
            List<Object> p=new ArrayList<>();for(double value:prediction.classes())p.add(value);
            batch.add("INSERT OR IGNORE INTO r30_atomnet_forecast VALUES(?,?,?,?,?,?,?,?)",target,i+1,modelHash,modelRef.trainedThroughOrdinal,JsonR27.write(p),prediction.frequencyHit,at,deadline);
            if(i+1==(int)Math.floorMod(targetOrdinal,10L)+1){
                batch.add("INSERT OR IGNORE INTO r27_atomnet_pending VALUES(?,?,?,?,?)",target,"ATOMNET",prediction.frequencyHit,at,deadline);
                // FTRL has no immutable prior reference. Never bind its partially updated draft to the old
                // AtomNet publication. It remains eligible at a complete, matching learner boundary.
                String trainedThrough=TargetIssueResolver.fromSequenceOrdinalSU1(modelRef.trainedThroughOrdinal);
                batch.add("INSERT OR IGNORE INTO r29_atomnet_forecast VALUES(?,?,?,?,?,?,?)",target,"ATOMNET",modelHash,trainedThrough,AtomNetSessionR30.ABI,at,deadline);
                if(completeCurrent){
                    batch.add("INSERT OR IGNORE INTO r27_atomnet_pending VALUES(?,?,?,?,?)",target,"FTRL",state.ftrl.predict(Arrays.copyOf(x,7)),at,deadline);
                    batch.add("INSERT OR IGNORE INTO r29_atomnet_forecast VALUES(?,?,?,?,?,?,?)",target,"FTRL",modelHash,trainedThrough,AtomNetSessionR30.ABI,at,deadline);
                }
            }
        }
        final String sourceIssue=recent.issues[recent.size()-1];
        batch.guardBefore(tx->LiveShadowsR27.sameDrawHead(tx,sourceIssue,deadline)&&System.currentTimeMillis()<deadline-LiveShadowsR27.FREEZE_MARGIN_MS&&revision==SchemaR27.liveSourceRevision(tx)&&schema==SchemaR27.liveSourceSchemaVersion(tx)&&SchemaR27.liveSourceTriggersValid(tx)?0:-1);
        batch.guardAfter(batch.before);
        if(state.denseR24()){
            AtomInputStoreR24.guard(batch,state);
            AtomPredrawR24.stage(batch,state,slot,slot.size()-1,visible,inputs,decision,at,deadline,revision,schema,researchWindow,modelRef);
        }
        board.guard(batch);
        try{
            RuntimeR27.submit(w,"ATOMNET_R30_FORECAST",batch);
            if(board.check(w.ro)<0)throw new ModelSurfaceProviderR30.Blocked("TEN_POSITION_REOPEN");
            AtomPredrawR24.verifyOriginal(w.ro,target,inputs,modelHash,modelRef.trainedThroughOrdinal,at,deadline);
        }catch(IllegalStateException late){if(!QualificationInboxR29.precondition(late))throw late;}
    }
}
