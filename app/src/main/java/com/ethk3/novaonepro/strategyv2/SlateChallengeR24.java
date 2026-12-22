package com.ethk3.novaonepro.strategyv2;

import java.util.*;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.*;

/**
 * Pre-declared development veto. A and B nominate one disagreement
 * learner. C may only refuse it. Replay the native score selector and
 * its actual skipped rows, without exposing SELECT or a ledger.
 * A gain on rows which would not have been selected is insufficient.
 */
final class SlateChallengeR24 {
    private SlateChallengeR24(){}
    static final int K=10;
    static PolicySpecR27 policy(Node root,int target,PolicySpecR27.Meta meta){
        boolean credit=SlateCreditR24.OP.equals(root.op)||RankPartitionR24.OP.equals(root.op);
        return new PolicySpecR27(root,target,PolicySpecR27.Rule.SCORE_QUANTILE,0.,.30,1.,
                !credit,credit?0.:.01,credit?0.:.01,meta);
    }
    static final class Pair {
        int shared,wins,losses,early,late,opportunities,reference,correct,prior;
        double gain,energy;
        void add(Trace next,Trace old,int t,boolean second){
            if(!old.skipped[t]&&old.act[t]){reference++;prior+=old.hit[t];}
            if(!next.skipped[t]&&next.act[t]){opportunities++;correct+=next.hit[t];}
            if(next.skipped[t]||old.skipped[t])return;
            double g=StrictMath.log(Math.max(1.e-12,next.pActual[t]))-
                    StrictMath.log(Math.max(1.e-12,old.pActual[t]));
            int delta=next.hit[t]-old.hit[t];
            gain+=g;energy+=g*g;shared++;
            if(delta==1)wins++;
            else if(delta==-1)losses++;
            if(second)late+=delta;else early+=delta;
        }
        // Require support, no chronological reversal, smaller proper
        // loss and improved realized surplus against both alternatives.
        // This is an induction rule, never a qualification test.
        boolean accepts(){
            return shared>=48&&opportunities>=12&&reference>=12&&wins>losses&&early>=0&&late>=0
                    &&gain>StrictMath.sqrt(energy)
                    &&(long)correct*reference>(long)prior*opportunities
                    &&10*correct-3*opportunities>Math.max(0,10*prior-3*reference);
        }
        Map<String,Object> audit(){
            var r=new LinkedHashMap<String,Object>();
            r.put("shared",shared);r.put("wonLost",Arrays.asList(wins,losses));
            r.put("earlyLate",Arrays.asList(early,late));r.put("gain",gain);r.put("energy",energy);
            r.put("challenger",Arrays.asList(correct,opportunities));
            r.put("reference",Arrays.asList(prior,reference));r.put("kept",accepts());
            return r;
        }
    }
    // The same coefficients and normalization used by the linear AST.
    // Calibration cannot see labels still outstanding at the B/C cut.
    static Trace base(EvalContextR27 c,PolicySpecR27 spec,double[][] x,double[] beta,
                      int[] answers,int freeze,int end,double[] buf){
        int start=c.split.trainFrom;
        Arrays.fill(buf,Double.NaN);
        try(var in=ScopedScoresR31.legacy(buf)){
            for(int t=start;t<freeze;t++)if(answers[t]>=0)project(buf,x,beta,t);
            double tau=fitTemperatureScopedR31(spec,in,c.labels,start,freeze,c.data);
            for(int t=0;t<end;t++){
                if((t&63)==0)CooperativeContinuationR26.poll();
                project(buf,x,beta,t);
            }
            return runScopedR31(spec,in,c.data,c.labels,tau,freeze,end);
        }
    }
    private static void project(double[] buf,double[][] x,double[] beta,int t){
        for(int j=K*t;j<K*(t+1);j++)buf[j]=(x[0][j]*beta[0]+x[1][j]*beta[1])+x[2][j]*beta[2];
    }
    static boolean accept(EvalContextR27 c,int target,Node slate,Node linear,
                          double[][] x,double[] beta,int[] answers,int freeze,int end,
                          Map<String,Object> trial){
        if(end!=c.split.trainTo||freeze<=c.split.trainFrom||freeze>=end||
                end!=allowedRowsR24(end)||SlateCreditR24.first(slate)!=c.data.ordinals[freeze])
            throw new IllegalArgumentException("R24_SLATE_CHALLENGE_SCOPE");
        var req=c.cache.memoryBudgetR31().tryAcquire("R24_SLATE_CHALLENGE",
                MemoryBudgetR31.Kind.RESEARCH,256L*c.data.size()+(64L<<10),
                ()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        try(var lease=req.lease){
            var meta=IdeaFamilyR27.meta("I00","CONTROL",0,0,"H_TRAIN_ONLY");
            double[] buf=new double[c.data.size()*K];
            Trace next;
            try(var a=ScopedScoresR31.legacy(x[0]);var b=ScopedScoresR31.legacy(x[1]);
                var d=ScopedScoresR31.legacy(x[2]);var out=ScopedScoresR31.legacy(buf)){
                SlateCreditR24.evaluate(slate,c.cache,target,new ScopedScoresR31[]{a,b,d},
                        c.labels,end,buf,false,SlateCreditR24.Cut.FULL,null);
                next=runScopedR31(policy(slate,target,meta),out,c.data,c.labels,1.,freeze,end);
            }
            var against=new ArrayList<Object>();
            trial.put("trainingVeto",against);
            boolean passed=true;
            for(boolean equal:new boolean[]{false,true}){
                Node root=equal?op("add",op("add",slate.kids[0],slate.kids[1]),slate.kids[2]):linear;
                Trace old=base(c,policy(root,target,meta),x,equal?new double[]{1.,1.,1.}:beta,
                        answers,freeze,end,buf);
                Pair cmp=new Pair();
                for(int t=freeze;t<end;t++){
                    if((t&63)==0)CooperativeContinuationR26.poll();
                    if(answers[t]>=0)cmp.add(next,old,t,t>=freeze+(end-freeze)/2);
                }
                var entry=cmp.audit();
                entry.put("mode",equal?"EQUAL":"LINEAR");entry.put("tau",old.temperature);
                against.add(entry);passed&=cmp.accepts();
            }
            return passed;
        }
    }
}
