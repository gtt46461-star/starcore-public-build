package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

/**
 * Fresh (format 7) ten-way research ranker. Versions 1–6 continue under their own
 * rules. Changing this contract requires a new namespace and a fresh optimizer.
 * A winning development epoch is never a certificate, incumbent or formal result.
 */
final class RankSelectionR24 {
    static final String PROTOCOL="R24_RANK10_PERIOD_CE1_SAME_SELECT_BR_HALF_ECE10_HIT_GUARD_REPLAY63_V1";
    static String namespace(String legacy){return HashingSU1.fields(PROTOCOL,HashingSU1.sha(legacy));}
    static final int MAX_RECEIPT=32768;
    RankEvaluationR24 page=new RankEvaluationR24(),winner,accepted;
    final static String CONTROL_PHASE="EVAL_DEVELOPMENT_VALIDATION";
    RankControlsR24 controls=new RankControlsR24();
    int selected,lastSequence=-1;
    long shuffleSeed,selectedSeed,selectedRng,acceptedRng,acceptedAdam,acceptedSteps,rollbacks;
    double selectedLr;
    String orderHash="",bestHash="",acceptedHash="",acceptedIssue="",last="";
    // Transient: consumed only in the fenced publication transaction of that pass.
    String receipt;
    static String orderHash(int[] a){
        ByteBuffer bytes=ByteBuffer.allocate(a.length*4);
        for(int x:a)bytes.putInt(x);
        return StatsR27.sha256(bytes.array());
    }
    private static void sameScope(RankEvaluationR24 a,RankEvaluationR24 b){
        if(a==null||b==null||a.rows!=b.rows||!a.source.equals(b.source)
                ||!a.first.equals(b.first)||!a.issue.equals(b.issue))
            throw new IllegalArgumentException("R24_RANK_SELECT_COVERAGE_CHANGED");
    }
    static String verdict(RankEvaluationR24 prior,RankEvaluationR24 r,boolean online){
        r.requireComplete(r.rows);
        if(prior==null){
            if(online)throw new IllegalArgumentException("R24_RANK_NO_REFERENCE");
            return "FIRST_DEVELOPMENT_EPOCH";
        }
        sameScope(prior,r);
        if(online){
            if(r.cross.n<2)return "ROLLBACK_INSUFFICIENT_DRAWS";
            if(r.cross.mean>prior.cross.mean+2*Math.max(prior.cross.se(),r.cross.se()))
                return "ROLLBACK_CLASS_CE";
        }else if(r.cross.mean>=prior.cross.mean-1e-6)return "RETAIN_CLASS_CE";
        // No reduction of the set of positions can improve this comparison.
        // Guard against trading an improved mean score for worse calibration.
        String decline=online?"ROLLBACK_":"RETAIN_";
        if(r.mean(RankEvaluationR24.HALF_BR)>prior.mean(RankEvaluationR24.HALF_BR)+1e-12)
            return decline+"CLASS_BRIER";
        if(r.calibration()>prior.calibration()+1e-12)return decline+"RANK_CALIBRATION";
        if(r.mean(RankEvaluationR24.HIT)<prior.mean(RankEvaluationR24.HIT))
            return decline+"RANKED_HIT";
        if(r.blocks>0&&r.worstLoss>prior.worstLoss+1e-12)return decline+"WORST_720";
        return online?"CONTINUE_RESEARCH_ONLY":"SELECT_LOWER_CLASS_CE";
    }

    void finish(AtomNetSessionR30 s){
        AtomNetTrainerR27 t=s.trainer;
        RankEvaluationR24 r=page;
        r.requireComplete(s.selectCount);
        String phase=s.phase;
        String measuredHash=StatsR27.sha256(t.net.encode());
        long adam=t.net.updatesR24(),rng=t.rng.state;
        double beforeLr=t.onlineLr;
        String priorHash=acceptedHash;
        String reason;
        if("EVAL_SELECT".equals(phase)){
            reason=verdict(winner,r,false);
            if(!reason.startsWith("RETAIN_")){
                winner=r;selected=s.epoch+1;selectedRng=rng;selectedLr=s.lastLr;
                selectedSeed=shuffleSeed;orderHash=orderHash(s.order);
                s.best=r.cross.mean;s.bad=0;s.bestNet=t.net.encode();bestHash=measuredHash;
            }else s.bad++;
            s.epoch++;
            if(s.epoch>=AtomNetTrainerR27.MAX_EPOCHS||s.bad>=AtomNetTrainerR27.PATIENCE){
                // Executed work remains monotonic in step and pretrainSamples.
                // Only the selected epoch contributes parameters to the continuation.
                t.net=AtomNetR27.decode(s.bestNet);
                t.rng.state=selectedRng;
                s.order=AtomNetSessionR30.permutationR24(s.trainCount,new StatsR27.SplitMix(selectedSeed));
                if(!orderHash.equals(orderHash(s.order)))throw new IllegalStateException("R24_RANK_SHUFFLE");
                shuffleSeed=selectedSeed;
                s.lastLr=selectedLr;t.onlineLr=selectedLr*.1;
                t.checkpoint=t.net.encode();
                s.transition("EVAL_DEVELOPMENT_VALIDATION");
            }else{s.order=null;s.transition("TRAIN");}
        }else{
            boolean online="EVAL_ONLINE_DEVELOPMENT_VALIDATION".equals(phase);
            if(online){
                reason=verdict(accepted,r,true);
            }else{
                sameScope(winner,r);
                if(!"EVAL_DEVELOPMENT_VALIDATION".equals(phase)||!bestHash.equals(measuredHash)
                        ||!r.stream.equals(winner.stream)||rng!=selectedRng)
                    throw new IllegalStateException("R24_RANK_WINNER_READBACK");
                reason="REOPEN_SELECTED_EPOCH";
            }
            if(reason.startsWith("ROLLBACK_")){
                requireAccepted(t);
                t.net=AtomNetR27.decode(t.checkpoint);t.rng.state=acceptedRng;
                t.onlineLr=Math.max(Double.MIN_NORMAL,t.onlineLr*.5);rollbacks++;
                // Replay is an event log, not an Adam slot: retain the ordered
                // ring and learning cursor, including the rejected block. Never
                // enqueue those observations a second time as primary examples.
            }else{
                t.net.bindHitReadoutR341(r.gain);
                if(t.net.referenceHitReadoutR341()!=r.fallback())
                    throw new IllegalStateException("R24_RANK_READOUT");
                t.lastCheckLogloss=r.cross.mean;
                t.lastCheckSe=r.cross.n>1?r.cross.se():Double.NaN;
                accepted=r;acceptedRng=t.rng.state;acceptedAdam=t.net.updatesR24();
                acceptedSteps=t.onlineSteps;acceptedIssue=online?s.completeIssue:s.observedThrough;
                t.checkpoint=t.net.encode();acceptedHash=StatsR27.sha256(t.checkpoint);
            }
            t.sinceCheck=0;s.transition(online?"ONLINE":"FILL");
        }
        append(s,phase,reason,r,measuredHash,priorHash,adam,rng,beforeLr);
        page=new RankEvaluationR24();
    }
    private void append(AtomNetSessionR30 s,String phase,String decision,RankEvaluationR24 r,
            String measured,String prior,long adam,long rng,double rate){
        Map<String,Object> m=r.summary();
        m.put("namespace",s.datasetHash);m.put("protocol",PROTOCOL);m.put("phase",phase);
        m.put("role",SplitR27.SELECT);m.put("receipt",s.trainer.nextEpochReceipt-1);
        m.put("manifest",s.featureManifest);m.put("inputPlan",s.planHash);
        m.put("executedEpochs",s.epoch);m.put("executedBatches",s.step);
        m.put("candidateHash",measured);m.put("candidateAdam",adam);m.put("candidateRng",Long.toString(rng));
        m.put("priorCheckpoint",prior);m.put("rateBefore",rate);
        if(CONTROL_PHASE.equals(phase))m.put("fixedCuts",controls.summary(s.trainer.net,r));
        m.put("decision",decision);m.putAll(state(s));
        m.put("continuationHash",StatsR27.sha256(s.trainer.net.encode()));
        m.put("continuationRng",Long.toString(s.trainer.rng.state));
        m.put("eligibleForFormalUse",false);
        lastSequence=s.trainer.nextEpochReceipt-1;last=JsonR27.write(m);receipt=last;
        if(last.length()>MAX_RECEIPT)throw new IllegalStateException("R24_RANK_RECEIPT_LIMIT");
    }
    private Map<String,Object> state(AtomNetSessionR30 s){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("selectedEpoch",selected);m.put("selectedHash",bestHash);m.put("selectedShuffle",orderHash);
        m.put("selectedRate",selectedLr);m.put("selectedRng",Long.toString(selectedRng));
        m.put("continuingAdam",s.trainer.net.updatesR24());m.put("rateAfter",s.trainer.onlineLr);
        m.put("rollbackCheckpoint",acceptedHash);m.put("acceptedThrough",acceptedIssue);
        m.put("acceptedAdam",acceptedAdam);m.put("acceptedOnlineSteps",acceptedSteps);
        m.put("consumedThrough",s.completeIssue);m.put("consumedOnlineSteps",s.trainer.onlineSteps);
        m.put("retainedReplayRows",s.trainer.buffer.size());m.put("rollbacks",rollbacks);
        return m;
    }
    Map<String,Object> report(AtomNetSessionR30 s){
        Map<String,Object> m=state(s);
        m.put("validationInProgress",page.rows);m.put("purpose","TEN_CLASS_RANKING");
        m.put("admission","RESEARCH_ONLY");
        m.put("controlPositions",controls.rows);
        if(controls.rows==s.selectCount)m.put("fixedControlsDigest",controls.digest);
        if(winner!=null)m.put("selectedDevelopment",winner.summary());
        if(accepted!=null)m.put("onlineReferenceOnSelect",accepted.summary());
        if(!last.isEmpty())m.put("lastReceiptHash",StatsR27.sha256(last));
        return m;
    }
    void write(DataOutputStream d)throws IOException{
        d.writeUTF(PROTOCOL);
        d.writeInt(selected);d.writeInt(lastSequence);
        for(long x:new long[]{shuffleSeed,selectedSeed,selectedRng,acceptedRng,acceptedAdam,acceptedSteps,rollbacks})
            d.writeLong(x);
        d.writeDouble(selectedLr);
        for(String key:new String[]{orderHash,bestHash,acceptedHash,acceptedIssue,last})d.writeUTF(key);
        page.write(d);controls.write(d);
        d.writeBoolean(winner!=null);if(winner!=null)winner.write(d);
        d.writeBoolean(accepted!=null);if(accepted!=null)accepted.write(d);
    }
    static RankSelectionR24 read(DataInputStream d,int count,String phase,int offset)throws IOException{
        if(!PROTOCOL.equals(d.readUTF()))throw new IOException("R24_RANK_PURPOSE");
        RankSelectionR24 r=new RankSelectionR24();
        r.selected=d.readInt();r.lastSequence=d.readInt();
        r.shuffleSeed=d.readLong();r.selectedSeed=d.readLong();r.selectedRng=d.readLong();
        r.acceptedRng=d.readLong();r.acceptedAdam=d.readLong();r.acceptedSteps=d.readLong();r.rollbacks=d.readLong();
        r.selectedLr=d.readDouble();
        r.orderHash=d.readUTF();r.bestHash=d.readUTF();r.acceptedHash=d.readUTF();
        r.acceptedIssue=d.readUTF();r.last=d.readUTF();
        r.page=RankEvaluationR24.read(d,count);
        r.controls=RankControlsR24.read(d,CONTROL_PHASE.equals(phase)?offset:
                "ONLINE".equals(phase)||"FILL".equals(phase)||"EVAL_ONLINE_DEVELOPMENT_VALIDATION".equals(phase)?count:0);
        if(d.readBoolean())r.winner=RankEvaluationR24.read(d,count);
        if(d.readBoolean())r.accepted=RankEvaluationR24.read(d,count);
        return r;
    }
    private void requireAccepted(AtomNetTrainerR27 t){
        if(t.checkpoint==null||!acceptedHash.equals(StatsR27.sha256(t.checkpoint))
                ||!PROTOCOL.equals(protocol(t.checkpoint))||adam(t.checkpoint)!=acceptedAdam
                ||t.lastCheckLogloss!=accepted.cross.mean
                ||(accepted.cross.n>1?t.lastCheckSe!=accepted.cross.se():!Double.isNaN(t.lastCheckSe)))
            throw new IllegalStateException("R24_RANK_REFERENCE");
    }
    private static String protocol(byte[] bytes){
        int v=ByteBuffer.wrap(bytes).getInt();
        return v==0x27A70003||v==0x27A70004?PROTOCOL:"";
    }
    private static long adam(byte[] bytes){return ByteBuffer.wrap(bytes).getLong(8);}
    void validate(AtomNetSessionR30 s){
        AtomNetTrainerR27 t=s.trainer;
        boolean pre="TRAIN".equals(s.phase)||"EVAL_TRAIN".equals(s.phase)||"EVAL_SELECT".equals(s.phase);
        boolean selecting="EVAL_SELECT".equals(s.phase)||s.phase.endsWith("DEVELOPMENT_VALIDATION");
        boolean replay=!pre&&!"EVAL_DEVELOPMENT_VALIDATION".equals(s.phase);
        long perEpoch=(s.trainCount+63L)/64;
        if(!PROTOCOL.equals(t.net.protocolR24())||s.legacyValidationOriginUnknown||s.needsValidationRoleMigration
                ||selected<0||selected>s.epoch||s.bad!=s.epoch-selected
                ||(selected==0)!=(winner==null)||(selected==0)!=(s.epoch==0)
                ||(selected==0)!=last.isEmpty()||last.length()>MAX_RECEIPT
                ||(last.isEmpty()?lastSequence!=-1:lastSequence!=t.nextEpochReceipt-("EVAL_SELECT".equals(s.phase)?2:1))
                ||(accepted!=null)!=replay||page.rows!=(selecting?s.offset:0)
                ||!Double.isFinite(selectedLr)||rollbacks<0||acceptedSteps<0||acceptedSteps>t.onlineSteps
                ||acceptedSteps%10!=0||!pre&&selected==0||!replay&&t.onlineSteps!=0
                ||t.sinceCheck<0||t.sinceCheck>10L*AtomNetTrainerR27.CHECK_EVERY)
            throw new IllegalStateException("R24_RANK_STATE");
        long active="TRAIN".equals(s.phase)?s.offset:pre?s.trainCount:0;
        if(s.step!=s.epoch*perEpoch+(active+63)/64||s.pretrainSamples!=(long)s.epoch*s.trainCount+active
                ||t.net.updatesR24()!=(pre?s.step:replay?acceptedAdam+t.sinceCheck:selected*perEpoch))
            throw new IllegalStateException("R24_RANK_ADAM_CURSOR");
        if(winner!=null){
            winner.requireComplete(s.selectCount);
            if(s.best!=winner.cross.mean||selectedLr<=0||!PROTOCOL.equals(protocol(s.bestNet))
                    ||adam(s.bestNet)!=selected*perEpoch||!bestHash.equals(StatsR27.sha256(s.bestNet))
                    ||!HashingSU1.sha(orderHash).equals(orderHash)
                    ||!pre&&(s.order==null||!orderHash.equals(orderHash(s.order))||selectedLr!=s.lastLr))
                throw new IllegalStateException("R24_RANK_EPOCH");
        }
        if(accepted!=null){
            sameScope(winner,accepted);
            requireAccepted(t);
            if(acceptedIssue.length()!=12||acceptedIssue.compareTo(s.observedThrough)<0
                    ||!s.completeIssue.isEmpty()&&acceptedIssue.compareTo(s.completeIssue)>0
                    ||acceptedAdam<selected*perEpoch||acceptedAdam>selected*perEpoch+acceptedSteps
                    ||t.onlineLr<=0||!Double.isFinite(t.onlineLr))
                throw new IllegalStateException("R24_RANK_ROLLBACK_CURSOR");
        }
    }
}
