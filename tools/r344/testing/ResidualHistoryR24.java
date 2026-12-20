package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Receives the same seven verified recorded inputs as InductionHistoryR24.
 * All six predeclared transforms per target are attempted once. Report
 * every trial including abstentions. No registry, persistence, confirmation,
 * test-fund ledger or live path. SELECT is exposed development evidence.
 */
public final class ResidualHistoryR24 {
    private static void require(boolean value){
        if(!value)throw new IllegalStateException("R24_RESIDUAL_HISTORY_REPLAY");
    }
    public static void main(String[] args)throws Exception{
        InductionHistoryR24.receive(ResidualHistoryR24::study);
    }
    static final class Run {
        final PolicyContrastR24 summary;
        final ReplayEvaluatorR27.Trace trace;
        final Map<String,Object> receipt;
        Run(EvalContextR27 ctx,PolicySpecR27 p,int gen) {
            var readback=PolicySpecR27.parse(p.fullJson());
            require(readback.fullJson().equals(p.fullJson()));
            trace=FormulaExecutionR24.evaluate(ctx,readback).trace;
            summary=new PolicyContrastR24(trace,ctx);
            var proof=FormulaExecutionR24.measure(ctx,p,gen,trace);
            require(proof!=null&&proof.policy.equals(p.policyHash())&&proof.dataset.equals(ctx.data.datasetHash)
                    &&proof.scored==summary.available&&proof.acts==summary.actions&&proof.hits==summary.hits);
            receipt=summary.summary();
            receipt.put("policy",p.policyHash());
            receipt.put("proof",proof.proof);
            receipt.put("trace",proof.trace);
            receipt.put("net",summary.net);
        }
        boolean beats(EvalContextR27 c,Run other,String axis,Map<String,Object> result){
            PolicyContrastR24.Pair pair=new PolicyContrastR24.Pair(trace,other.trace,c);
            boolean gain=PermutationSearchR24.advantage(summary,other.summary,pair);
            Map<String,Object> row=pair.summary();
            row.put("against",other.receipt.get("policy"));
            row.put("hitDelta",pair.delta);row.put("utilityDelta",pair.gain);
            row.put("advantage",gain);
            result.put(axis,row);
            return gain;
        }
    }
    static Map<String,Object> study(ReplayDatasetR27 data){
        var rows=new ArrayList<Map<String,Object>>();
        var record=new LinkedHashMap<String,Object>();
        SplitR27 split=SplitR27.of(data,null);
        record.put("status","EXPOSED_DEVELOPMENT_DIAGNOSTIC_ONLY");record.put("formal",false);
        record.put("dataset",data.datasetHash);record.put("split",split.describe());
        record.put("version",RecursiveResidualR24.VERSION);record.put("trials",rows);
        record.put("trainEnd",split.trainTo);record.put("selectFrom",split.selectFrom);
        record.put("selectEnd",split.selectTo);
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);
            EvalContextR27 ctx=new EvalContextR27(cache,split,null)){
            for(int target=1;target<=10;target++){
                var freq=new Run(ctx,PermutationSearchR24.frequency(target),0);
                var strict=new Run(ctx,PermutationSearchR24.strict(target),0);
                for(int form=0;form<6;form++){
                    int serial=form*10+target-1;
                    int arm=(form+target-1)%4;
                    int source=PermutationSearchR24.reference(target,serial);
                    var entry=new LinkedHashMap<String,Object>();
                    rows.add(entry);
                    entry.put("target",target);entry.put("form",form);
                    entry.put("arm",arm);entry.put("source",source);
                    var parent=PermutationSearchR24.policy(arm,target,source,form,serial,0);
                    CreationBudgetR31 paid=new CreationBudgetR31(27,1L<<40,1L<<32);
                    var child=ResidualGrowthR24.propose(ctx,parent,0,6,paid,entry);
                    entry.put("cost",paid.spentThisGeneration());
                    if(child==null){entry.put("result","NO_PROPOSAL");continue;}
                    var audit=new LinkedHashMap<String,Object>();
                    var repeat=ResidualGrowthR24.propose(ctx,parent,0,6,new CreationBudgetR31(27,1L<<40,1L<<32),audit);
                    require(child.fullJson().equals(repeat.fullJson()));
                    require(JsonR27.write(entry.get(ResidualGrowthR24.KEY)).equals(
                            JsonR27.write(audit.get(ResidualGrowthR24.KEY))));
                    require(BirthGateR27.candidateContract(child).ok);
                    var candidate=new Run(ctx,child,0);
                    var reference=new Run(ctx,parent,0);
                    entry.put("candidate",candidate.receipt);entry.put("parent",reference.receipt);
                    entry.put("frequency",freq.receipt);entry.put("intersection",strict.receipt);
                    boolean paired=candidate.beats(ctx,reference,"pairParent",entry);
                    boolean frequency=candidate.beats(ctx,freq,"pairFrequency",entry);
                    boolean old=candidate.beats(ctx,strict,"pairIntersection",entry);
                    entry.put("result",paired&&frequency&&old?"DEVELOPMENT_GAIN_ONLY":"DID_NOT_BEAT_ALL");
                    // Check each score on the original SELECT calendar in both implementations.
                    try(ScopedScoresR31 live=evalRealtimeScopedR31(child.ast,cache,target);
                        ScopedScoresR31 replay=evalLabeledR24(child.ast,cache,target,data.draws,split.selectTo)){
                        for(int j=10*split.selectFrom;j<10*split.selectTo;j++)
                            require(Double.compare(live.at(j),replay.at(j))==0);
                    }
                    entry.put("liveComparisons",10*split.selectSize());
                }
            }
        }
        return record;
    }
}
