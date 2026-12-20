package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RegimeSwitchR24.*;

/**
 * Predeclared screen per position. No access to confirmation or open rows.
 * Report all selected anchors, unavailable histories and baseline comparisons.
 * Each archive can overlap other archives; votes are not independent.
 */
public final class TransportHistoryR24 {
    static void require(boolean ok){
        if(!ok)throw new IllegalStateException("R24_TRANSPORT_HISTORY_INTEGRITY");
    }
    public static void main(String[] args)throws Exception{
        InductionHistoryR24.receive(TransportHistoryR24::study);
    }
    static PolicySpecR27 spec(int target,int source){
        return new PolicySpecR27(PolicyAstR27.leaf(OP,source),target,PolicySpecR27.Rule.QUANTILE,
                0,.30,3,true,0,0,IdeaFamilyR27.meta("I05","CONTROL",0,1,"跨尺度排列迁移单项研究对照"));
    }
    static double loss(ReplayDatasetR27 d,int pos,double[] x,int start,int end){
        double total=0;
        for(int t=start;t<end;t++){
            if(!d.causal.label(t))continue;
            double p=x[10*t+d.draws[t][pos-1]-1];
            if(Double.isNaN(p))continue;
            require(p>0&&p<=1);
            total-=StrictMath.log(p);
        }
        return total;
    }
    static int usable(ReplayDatasetR27 d,double[] x,int start,int end){
        int n=0;for(int i=start;i<end;i++)if(d.causal.label(i)&&Double.isFinite(x[i*10]))n++;
        return n;
    }
    static Map<String,Object> study(ReplayDatasetR27 d){
        SplitR27 split=SplitR27.of(d,null);
        var results=new LinkedHashMap<String,Object>();
        results.put("version",ABI);results.put("dataset",d.datasetHash);results.put("split",split.describe());
        results.put("trainEnd",split.trainTo);results.put("selectFrom",split.selectFrom);
        results.put("selectEnd",split.selectTo);results.put("formal",false);results.put("independent",false);
        var rows=new ArrayList<Map<String,Object>>();results.put("positions",rows);
        double[] x=new double[10*d.size()];
        try(FeatureCacheR27 f=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(f,split,null)){
            for(int target=1;target<=10;target++){
                var study=new LinkedHashMap<String,Object>();
                rows.add(study);study.put("target",target);
                var fit=new ArrayList<Double>();study.put("fitLoss",fit);
                int anchor=0;
                double best=Double.POSITIVE_INFINITY;
                for(int source=1;source<=10;source++){
                    RegimeSwitchR24.fill(d,target,source,Cut.FULL,x,d.draws,split.trainTo,null);
                    double score=loss(d,target,x,split.trainFrom,split.trainTo);
                    fit.add(score);
                    if(score<best){best=score;anchor=source;}
                }
                int training=usable(d,x,split.trainFrom,split.trainTo);
                study.put("training",training);
                if(training<192){study.put("result","INSUFFICIENT_TRAIN");continue;}
                study.put("anchor",anchor);
                var candidate=spec(target,anchor);
                Audit audit=new Audit();
                var comparisons=new LinkedHashMap<String,Double>();
                for(Cut cut:Cut.values()){
                    RegimeSwitchR24.fill(d,target,anchor,cut,x,d.draws,split.selectTo,cut==Cut.FULL?audit:null);
                    comparisons.put(cut.name(),loss(d,target,x,split.selectFrom,split.selectTo));
                    if(cut==Cut.FULL){
                        require(Math.abs(loss(d,target,x,split.trainFrom,split.trainTo)-best)<1.e-10);
                        int n=usable(d,x,split.selectFrom,split.selectTo);
                        study.put("validBeforeCalibration",n);
                        try(var scores=PolicyAstR27.evalLabeledR24(candidate.ast,f,target,d.draws,split.selectTo)){
                            for(int t=0;t<x.length;t++)
                                require(Double.doubleToLongBits(x[t])==Double.doubleToLongBits(scores.at(t)));
                        }
                        int mid=split.selectFrom+(split.selectTo-split.selectFrom)/2;
                        try(var partial=PolicyAstR27.evalLabeledR24(candidate.ast,f,target,d.draws,mid)){
                            for(int i=0;i<mid*10;i++)
                                require(Double.doubleToLongBits(x[i])==Double.doubleToLongBits(partial.at(i)));
                        }
                        study.put("prefixCells",(d.size()+mid)*10);
                    }
                }
                require(audit.frozen==audit.pending+audit.expired+audit.settled);
                study.put("scheduled",split.selectTo);study.put("held",audit.skipped);
                study.put("frozen",audit.frozen);study.put("updated",audit.settled);study.put("delayed",audit.delayed);
                study.put("expired",audit.expired);study.put("pending",audit.pending);
                study.put("beforeCalibration",comparisons);
                var a=new ResidualHistoryR24.Run(c,candidate,0);
                var freq=new ResidualHistoryR24.Run(c,PermutationSearchR24.frequency(target),0);
                var strict=new ResidualHistoryR24.Run(c,PermutationSearchR24.strict(target),0);
                study.put("candidate",a.receipt);study.put("frequency",freq.receipt);study.put("strict",strict.receipt);
                boolean pass=a.beats(c,freq,"againstFrequency",study)&a.beats(c,strict,"againstStrict",study);
                study.put("result",pass?"EXPOSED_PAIRED_GAIN":"NO_PAIRED_GAIN");
            }
        }
        return results;
    }
}
