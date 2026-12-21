package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.need;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/** A score graph and its action predicate are two independent inventions.
 * Induce the predicate on the same formation prefix. It can replace the
 * reference timing only after three untouched TRAIN intervals. Keep its
 * code, creation work and failures even when it is not deployed. */
final class CircuitSelectorR24 {
    static final long WORK=RuleInductionR24.WORK+RuleTensorR24.WORK+4L*(ChoiceGeometryR24.MAX_WORK+2048L);
    static PolicySpecR27 mass(PolicySpecR27 p){
        return p.withSelector(p.position,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,p.meta);
    }
    static PolicySpecR27 fit(EvalContextR27 c,PolicySpecR27 raw,int stop,PolicySpecR27 prior,Map<String,Object> plan){
        need(c.data.draws==c.labels&&stop>c.split.trainFrom&&stop<c.split.trainTo
                &&raw.position>=1&&raw.rule==PolicySpecR27.Rule.SCORE_QUANTILE&&raw.temperature==1.);
        var r=new LinkedHashMap<String,Object>();plan.put("predicate",r);
        Trace prefix=ReplayEvaluatorR27.ruleTrainR24(raw,c,1.,stop);
        var observations=RuleInductionR24.examples(c.data,prefix,c.split.trainFrom,stop);
        int avoid=prior==null||prior.program==null?0:prior.program.code().get(0);
        r.put("until",stop);r.put("exclude",avoid);
        var logic=RuleInductionR24.learn(observations,avoid,r);
        if(logic==null)logic=RuleTensorR24.learn(observations,avoid,r);
        if(logic==null){r.put("state","NO_SUPPORTED_CONDITION");return raw;}
        int n=0;
        for(var ex:observations)if(logic.choose(ex.inputs,ex.act))n++;
        r.put("requested",n);
        if(n==0||n==observations.size()){r.put("state","NO_SPLIT");return raw;}
        var proposed=raw.withProgram(logic,n/(double)observations.size(),raw.meta);
        if(!BirthGateR27.candidateContract(proposed).ok){r.put("state","CONTRACT");return raw;}
        r.put("candidate",proposed.fullJson());
        r.put("policy",proposed.policyHash());
        var folds=new ArrayList<Object>();r.put("intervals",folds);
        boolean ok;
        try(var stream=new ReplayEvaluatorR27.RulePassR24(c,raw,1.,true)){
            var base=stream.apply(raw);var child=stream.apply(proposed);
            ok=validate(c.data,base,child,stop,c.split.trainTo,folds);
            need(stream.uses()==2);
        }
        r.put("state",ok?"ADOPT":"KEEP_REFERENCE");
        return ok?proposed:raw;
    }
    static boolean validate(ReplayDatasetR27 data,Trace base,Trace child,int stop,int end,List<Object> folds){
        need(stop>=base.from&&stop<end&&end==base.to&&child.to==end&&base.position==child.position);
        boolean ok=true;int run=0,max=0,prior=0,oldMax=0;
        for(int j=0;j<3;j++){
            int from=stop+j*(end-stop)/3,to=stop+(j+1)*(end-stop)/3;
            var fold=new RuleInductionR24.Fold(data,base,child,from,to);
            for(int t=from;t<to;t++){
                if(!RankRepairR24.known(data,t,to)||base.skipped[t])continue;
                if(base.act[t]){prior=base.hit[t]==1?0:prior+1;oldMax=Math.max(oldMax,prior);}
                if(child.act[t]){run=child.hit[t]==1?0:run+1;max=Math.max(max,run);}
            }
            // Denominator is the complete scheduled span. Missing data
            // is not free coverage and a later result cannot repair a fold.
            boolean pass=fold.stronger()&&100L*fold.actions>=15L*(to-from)
                    &&max<=CertificateGateR27.MAX_LOSS_STREAK&&max<=oldMax;
            folds.add(Arrays.asList(from,to,fold.report(),oldMax,max,pass));ok&=pass;
        }
        return ok;
    }
    private CircuitSelectorR24(){}
}
