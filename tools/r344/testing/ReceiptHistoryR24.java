package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoundHistoryR24.*;
import static com.ethk3.novaonepro.strategyv2.ReceiptMatrixR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/** All position/source pairs, with no outcome selection. One vote per issue
 * per executable. The rows of this stress test are intentionally dependent
 * and must never be concatenated into a single purported account. */
public final class ReceiptHistoryR24 {
    private static final class Block {
        int valid,hits,streak,worst,plus,minus,joint,diff;
        double brier,loss;
        void see(Trace t,Trace b,int i){
            if(t.skipped[i])return;
            if(!t.act[i])throw new IllegalStateException("R24_MATRIX_ALWAYS");
            int hit=t.hit[i];hits+=hit;valid++;
            if(hit>0)streak=0;else worst=Math.max(worst,++streak);
            loss-=StrictMath.log(Math.max(1.e-12,t.pActual[i]));
            brier+=(t.pHit[i]-hit)*(t.pHit[i]-hit);
            if(b==null||b.skipped[i])return;
            joint++;if(b.signature(i)!=t.signature(i))diff++;
            if(hit>b.hit[i])plus++;
            if(hit<b.hit[i])minus++;
        }
        Map<String,Object> describe(){
            var m=new LinkedHashMap<String,Object>();
            m.put("valid",valid);m.put("hits",hits);m.put("longest",worst);m.put("logLoss",loss);
            m.put("joint",joint);m.put("changed",diff);m.put("gained",plus);m.put("lost",minus);m.put("brier",brier);
            return m;
        }
    }
    static void report(Frame f,String kind,int src,int tp,String mode,Trace trace,Trace reference,Audit a){
        var row=new LinkedHashMap<String,Object>();
        row.put("frame",f.index);row.put("model",kind);row.put("src",src);row.put("target",tp);
        row.put("mode",mode);row.put("scale",trace.temperature);row.put("issues",f.s.selectSize());
        Block all=new Block(),near=new Block(),late=new Block(),back=new Block();
        for(int t=f.s.selectFrom;t<f.s.selectTo;t++){
            all.see(trace,reference,t);
            if(!f.d.causal.consecutive(t,1))late.see(trace,reference,t);
            else if(f.d.causal.consecutive(t,12))near.see(trace,reference,t);
            else back.see(trace,reference,t);
        }
        row.put("all",all.describe());row.put("continuous12",near.describe());
        row.put("previousLateOrGap",late.describe());row.put("recentReset",back.describe());
        if(a!=null){
            row.put("released",a.released);row.put("late",a.late);
            row.put("trained",a.learned);row.put("backfilled",a.backfilled);row.put("credited",a.settled);
        }
        System.out.println(JsonR27.write(row));
    }
    static void pair(EvalContextR27 c,Frame f,int pos,int src){
        PolicySpecR27 p=new PolicySpecR27(leaf("crosscond",src),pos,PolicySpecR27.Rule.ALWAYS,0,0,
                1,true,0,0,IdeaFamilyR27.meta("I03","STRESS",0,27,"Exposed calendar ablation"));
        Trace prior=c.selectTrace(p,c.temperature(p));
        report(f,"crosscond",src,pos,"REFERENCE",prior,null,null);
        for(String kind:new String[]{TRANSITION,ORBIT}){
            var q=p.withAst(leaf(kind,src),p.meta);
            Trace full=c.selectTrace(q,c.temperature(q));
            for(Cut choice:new Cut[]{Cut.FULL,Cut.FIRST_LAG,Cut.ON_TIME_ONLY,Cut.ONE_SCALE}){
                Audit a=new Audit();
                double[] scores=new double[f.d.size()*10];
                fill(f.d,kind,pos,src,c.labels,f.s.selectTo,scores,choice,a);
                try(var values=ScopedScoresR31.legacy(scores)){
                    var arm=ReplayEvaluatorR27.runScopedR31(q,values,c.data,c.labels,full.temperature,f.s.trainFrom,f.s.selectTo);
                    if(choice==Cut.FULL)for(int i=f.s.selectFrom;i<f.s.selectTo;i++)
                        if(arm.skipped[i]!=full.skipped[i]||!arm.skipped[i]&&(arm.signature(i)!=full.signature(i)
                                ||arm.pActual[i]!=full.pActual[i]))throw new IllegalArgumentException("R24_MATRIX_NOT_PRODUCTION");
                    report(f,kind,src,pos,choice.name(),arm,choice==Cut.FULL?prior:full,a);
                }
            }
        }
    }
    public static void main(String[] args)throws Exception{
        for(Frame f:frames()){
            f.audit();
            if(f.index!=3&&f.index!=1&&f.index!=0)continue;
            try(var cache=new FeatureCacheR27(f.d);var c=new EvalContextR27(cache,f.s,null)){
                for(int pos=1;pos<=10;pos++)for(int src=1;src<=10;src++)pair(c,f,pos,src);
            }
        }
    }
}
