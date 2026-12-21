package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.FlowPolicyR24.*;

/**
 * Reconstruct an actual retired formula. Each new structure is paid
 * separately and receives its own causal ranking and timing contrasts.
 * Unrestricted proposals are research controls. They can never replace
 * a duplicate at birth, earn confirmation samples or authorize a bet.
 */
final class FlowStudyR24 {
    static final String OP="R24_FLOW_",KEY="flowFitR24_",PAIR="flowReviewR24_",
            PREVIOUS=EpisodeStudyR24.PREVIOUS,SLOTS="flowSlotsR24";
    static final List<String> LAWS=Collections.unmodifiableList(Arrays.asList(TREE,PROJECTION));
    static final List<Cut> ARMS=Collections.unmodifiableList(Arrays.asList(Cut.SOURCE,Cut.TRIAL_ORDER,Cut.TRIAL_TIME,Cut.NO_LEDGER,
            Cut.FROZEN,Cut.NO_SOURCE,Cut.SOURCE_ONLY,Cut.NO_DIRECTED,Cut.NO_PATH,Cut.NO_CONTEXT,Cut.NO_PRODUCT,
            Cut.LOCAL,Cut.EXPANDING,Cut.NO_TRUST,Cut.NO_PROOF,Cut.ORDER,Cut.TIME,Cut.NO_CONDITION));
    static void check(boolean b){if(!b)throw new IllegalStateException("R24_FLOW_BINDING");}
    static Map<?,?> row(Object o){check(o instanceof Map);return (Map<?,?>)o;}
    static String hash(Object o){return StatsR27.sha256(JsonR27.write(o));}
    static boolean tracks(PolicySpecR27 s){
        return s!=null&&s.meta!=null&&s.meta.operator!=null&&s.meta.operator.startsWith(OP);
    }
    static boolean inherited(PolicySpecR27 s,Map<String,PolicySpecR27> parents){
        if(tracks(s))return false;
        if(!present(s.ast))return true;
        if(s.meta==null||s.meta.parents.isEmpty())return false;
        var known=new HashSet<PolicyAstR27.Node>();
        for(String key:s.meta.parents){
            var p=parents.get(key);
            if(p==null||p.position!=s.position||!key.equals(p.policyHash()))continue;
            for(var n:PolicyAstR27.nodes(p.ast))if(kind(n.op))known.add(n);
        }
        for(var n:PolicyAstR27.nodes(s.ast))if(kind(n.op)&&!known.contains(n))return false;
        return true;
    }
    // Initial proposal and two reopens, two audits including all
    // controls. Bound each complete causal pass, never a partial row.
    static long[] costs(int fit,int end,PolicySpecR27 p){
        check(fit>0&&fit<end&&end<=10000);
        long parent=CreationBudgetR31.costUnits(p,1)+8192;
        long per=parent+WORK;
        long[] steps=new long[1+3*6+2*(ARMS.size()+5)];
        int i=0;
        steps[i++]=per*fit;
        for(int k=0;k<3;k++){
            steps[i++]=parent*end;
            steps[i++]=parent*fit;
            for(int j=0;j<4;j++)steps[i++]=per*fit;
        }
        for(int k=0;k<2;k++){
            steps[i++]=parent*end;
            steps[i++]=per*end;
            steps[i++]=per*end;
            for(Cut arm:ARMS)steps[i++]=per*end;
            steps[i++]=ChronologyControlR24.units(end-fit);
            steps[i++]=8192L*end;
        }
        check(i==steps.length);
        return steps;
    }
    private static boolean reserve(CreationBudgetR31 paid,PolicySpecR27 p,long[] quote,
                                   Map<String,Object> plan,boolean cold){
        long max=0,sum=0;
        var parts=new ArrayList<Long>();
        for(long n:quote){check(n>0);sum=Math.addExact(sum,n);max=Math.max(max,n);parts.add(n);}
        plan.put("steps",parts);plan.put("cost",sum);
        if(max>paid.sliceCostUnits||sum>paid.generationCostUnits)return false;
        if(cold)return paid.spentThisGeneration()>=sum;
        if(sum>paid.generationCostUnits-paid.spentThisGeneration())return false;
        for(long n:quote)check(paid.reserveComparisonR24(p.meta.idea,n));
        return true;
    }
    static MemoryBudgetR31.Lease lease(EvalContextR27 c){
        var req=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                (1024L<<10)+680L*c.split.selectTo,()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        return req.lease;
    }
    static Trace cut(EvalContextR27 c,PolicySpecR27 s,PolicySpecR27 parent,int to,Cut mode,
                     FlowPolicyR24.Audit audit){
        check(to>=c.split.trainTo&&to<=c.split.selectTo&&c.labels==c.data.draws&&s.position==parent.position
                &&kind(s.ast.op)&&s.ast.kids[0].equals(parent.ast));
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                FlowPolicyR24.BYTES+80L*to,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease;var scores=c.borrowScoresR24(parent,to)){
            double[] raw=new double[to*10];
            FlowPolicyR24.fill(s.ast,c.data,s.position,scores,c.labels,to,raw,mode,audit);
            try(var in=PolicyAstR27.ScopedScoresR31.legacy(raw)){
                return ReplayEvaluatorR27.runScopedR31(s,in,c.data,c.labels,1,c.split.trainFrom,to);
            }
        }
    }
    static PolicySpecR27 make(PolicySpecR27 p,int gen,String law,double tau){
        return new PolicySpecR27(wrap(p,tau,law),p.position,p.rule,p.program,p.threshold,p.rate,1,false,0,0,
                IdeaFamilyR27.meta(p.meta.idea,OP+law,gen,p.meta.seed,TREE.equals(law)?
                        "从位置迁移和协方差拆出条件子树，分别结算每个分支的改号及出手时机":
                        "按位置流形态和两期路径联合求解预测残差，分开验证换号、改时及交互影响",p.policyHash()));
    }
    static Map<String,Object> tail(EvalContextR27 c,PolicySpecR27 parent,String law,int gen,int from,double scale){
        int to=c.split.trainTo;
        var s=make(parent,gen,law,scale);
        Trace base=cut(c,s,parent,to,Cut.SOURCE,null);
        var data=new LinkedHashMap<String,Object>();
        data.put("fitUntil",from);data.put("to",to);data.put("scale",scale);
        boolean passed=false;
        for(Cut k:new Cut[]{Cut.FULL,Cut.TRIAL_ORDER,Cut.TRIAL_TIME}){
            Trace result=cut(c,s,parent,to,k,null);
            var x=new RankRepairR24.Counts();
            double proper=0.,brier=0.;
            for(int t=from;t<to;t++){
                if(!RankRepairR24.known(c.data,t,to)){x.scheduled++;continue;}
                check(base.skipped[t]==result.skipped[t]);
                x.see(result,base,t);
                if(base.skipped[t])continue;
                proper+=StrictMath.log(result.pActual[t])-StrictMath.log(base.pActual[t]);
                double u=base.hit[t]-base.pHit[t],v=result.hit[t]-result.pHit[t];
                brier+=u*u-v*v;
            }
            var item=x.record();item.put("properGain",proper);item.put("brierGain",brier);
            boolean better=x.available>=64&&x.own>=15&&x.ref>=15&&x.both>=6&&x.raised>=x.dropped
                    &&x.net()>0&&100L*x.hits>=35L*x.own&&(long)x.hits*x.ref>(long)x.base*x.own
                    &&x.longest<=x.oldLongest&&proper>0&&brier>0;
            item.put("pass",better);data.put(k.name(),item);
            if(k==Cut.FULL)passed=better;
        }
        data.put("passed",passed);
        return data;
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,String law,CreationBudgetR31 paid,
                                Map<String,Object> stats){
        check(kind(law)&&!stats.containsKey(KEY+law));
        return build(c,gen,depth,law,paid,stats,false);
    }
    private static PolicySpecR27 build(EvalContextR27 c,int gen,int depth,String law,CreationBudgetR31 paid,
                                       Map<String,Object> stats,boolean cold){
        if(gen<1||c.labels!=c.data.draws||stats.get(PREVIOUS)==null||c.split.trainSize()<800)return null;
        var q=row(stats.get(PREVIOUS));
        var p=EpisodeStudyR24.original(q,c,gen);
        var plan=new LinkedHashMap<String,Object>();stats.put(KEY+law,plan);
        plan.put("version",ABI);plan.put("scope","EXPOSED_RETIREMENT");plan.put("law",law);
        plan.put("dataset",c.data.datasetHash);plan.put("split",c.split.describe());
        plan.put("generation",gen);plan.put("question",q.get("digest"));plan.put("parent",p.policyHash());
        plan.put("formal",false);plan.put("independent",false);
        if(!ScoreCalendarR24.uses(p)||present(p.ast)||c.split.selectTo>10000){
            plan.put("state","UNSUPPORTED_SOURCE");return null;
        }
        check(c.split.trainTo==c.split.selectFrom);
        double tau=((Number)q.get("scale")).doubleValue();
        PolicySpecR27 s;
        try{s=make(p,gen,law,tau);}
        catch(IllegalArgumentException rejected){plan.put("state","SOURCE_CONTRACT");return null;}
        if(!BirthGateR27.fitsR24(s.ast,depth)||!BirthGateR27.candidateContract(s).ok
                ||RouteGuardR24.reject(s.ast)!=null||!FormulaIdentityR341.graphChangeR24(p,s)
                ||!new FormulaMechanismR24(s).substantive){
            plan.put("state","CONTRACT");return null;
        }
        if(!reserve(paid,p,costs(c.split.trainTo,c.split.selectTo,p),plan,cold)){
            plan.put("state","BUDGET_WAIT");return null;
        }
        try(var state=lease(c)){
            EpisodeStudyR24.reopen(c,p,q);
            int from=c.split.trainTo-Math.min(512,c.split.trainSize()/4);
            double scale;
            try(var raw=c.borrowScoresR24(p,from)){
                scale=RankRepairR24.scale(p,c,raw,from,new double[10*from]);
            }
            if(!(scale>=.05&&scale<=20.)){plan.put("state","INNER_READOUT_RANGE");return null;}
            plan.put("child",s.policyHash());plan.put("scale",tau);
            plan.put("tail",tail(c,p,law,gen,from,scale));
            plan.put("state","PROPOSED");return s;
        }
    }
    static PolicySpecR27 admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,int gen,int depth,
                                   CreationBudgetR31 paid){
        if(!tracks(s)||s.meta.parents.size()!=1||!kind(s.ast.op)||!s.meta.operator.equals(OP+s.ast.op)
                ||stats.get(KEY+s.ast.op)==null||stats.get(PREVIOUS)==null)return null;
        var plan=row(stats.get(KEY+s.ast.op));
        if(!"PROPOSED".equals(plan.get("state"))||!s.policyHash().equals(plan.get("child")))return null;
        var cold=new LinkedHashMap<String,Object>();cold.put(PREVIOUS,stats.get(PREVIOUS));
        var child=build(c,gen,depth,s.ast.op,paid,cold,true);
        if(child==null||!child.fullJson().equals(s.fullJson())||!hash(plan).equals(hash(cold.get(KEY+s.ast.op))))return null;
        var parent=EpisodeStudyR24.original(row(stats.get(PREVIOUS)),c,gen);
        return SurfaceStudyR24.inherited(s,Collections.singletonMap(parent.policyHash(),parent))?parent:null;
    }
    // A retired formula is no longer registered in the live gate.
    // Compare on that gate's exact TRAIN rows using the saved readout,
    // including its true fitted temperature and online bias updates.
    static String duplicate(BirthGateR27 gate,EvalContextR27 c,PolicySpecR27 s,PolicySpecR27 p,int[] issued){
        check(p!=null&&s.meta.parents.equals(Collections.singletonList(p.policyHash()))&&kind(s.ast.op));
        try(var state=lease(c)){
            Trace original=cut(c,s,p,c.split.trainTo,Cut.SOURCE,null);
            int[] reference=gate.signature(original);
            if(Arrays.equals(issued,reference))return "SIGNATURE_EQUALS_PARENT";
            if(BirthGateR27.jaccard(issued,reference)>=BirthGateR27.DUPLICATE_JACCARD)
                return "JACCARD>=0.95:"+p.policyHash();
            return null;
        }
    }
    static Map<String,Object> facts(Audit a){
        var m=new LinkedHashMap<String,Object>();
        m.put("eligible",a.available);m.put("issued",a.issued);m.put("settled",a.learned);
        m.put("restarts",a.restarts);m.put("late",a.late);m.put("expired",a.expired);
        m.put("abandoned",a.abandoned);m.put("pending",a.pending);
        m.put("geometry",Arrays.asList(a.moves,a.lag1,a.lag2));
        m.put("active",a.active);m.put("fitted",a.nodes);m.put("depth",a.depth);m.put("opened",a.starts);
        m.put("pruned",a.drops);m.put("switches",a.shifts);m.put("adjusted",a.adjusted);m.put("staleModel",a.revoked);
        m.put("contrasts",a.samples);m.put("deltaTenths",a.net);m.put("choice",a.interventions);
        m.put("activated",a.activated);m.put("held",a.held);m.put("changedRank",a.changes);
        m.put("retired",a.retired);m.put("lateEpoch",a.stale);
        m.put("proposed",Arrays.asList(a.proposedWon,a.proposedLost));
        m.put("exchanges",Arrays.asList(a.saved,a.lost));m.put("logGain",a.score);
        return m;
    }
    // The executable hash intentionally excludes lineage. A retired
    // parent is outside the live registry, so bind the complete parent,
    // split, seed, generation, temperature and operator again here.
    // This check also applies to study-only and rejected proposals.
    static PolicySpecR27 bound(Map<String,Object> stats,EvalContextR27 c,PolicySpecR27 s){
        check(tracks(s)&&kind(s.ast.op));
        var plan=row(stats.get(KEY+s.ast.op));
        var q=row(stats.get(PREVIOUS));
        int gen=s.meta.generation;
        var p=EpisodeStudyR24.original(q,c,gen);
        double tau=((Number)q.get("scale")).doubleValue();
        check(ABI.equals(plan.get("version"))&&s.ast.op.equals(plan.get("law"))
                &&"EXPOSED_RETIREMENT".equals(plan.get("scope"))&&"PROPOSED".equals(plan.get("state"))
                &&Boolean.FALSE.equals(plan.get("formal"))&&Boolean.FALSE.equals(plan.get("independent"))
                &&q.get("digest").equals(plan.get("question"))&&p.policyHash().equals(plan.get("parent"))
                &&plan.get("generation") instanceof Number&&((Number)plan.get("generation")).doubleValue()==gen
                &&plan.get("scale") instanceof Number&&((Number)plan.get("scale")).doubleValue()==tau
                &&s.policyHash().equals(plan.get("child"))
                &&make(p,gen,s.ast.op,tau).fullJson().equals(s.fullJson()));
        return p;
    }
    static Map<String,Object> compare(Map<String,Object> stats,EvalContextR27 c,PolicySpecR27 s,Trace observed){
        int gen=s.meta.generation,from=c.split.selectFrom,end=c.split.selectTo;
        var plan=row(stats.get(KEY+s.ast.op));
        check(tracks(s)&&s.policyHash().equals(plan.get("child")));
        var verdict=new LinkedHashMap<String,Object>();
        verdict.put("plan",hash(plan));verdict.put("scope","EXPOSED_RETIREMENT");
        verdict.put("formal",false);verdict.put("independent",false);
        var q=row(stats.get(PREVIOUS));
        var p=bound(stats,c,s);
        try(var state=lease(c)){
            var parent=EpisodeStudyR24.reopen(c,p,q);
            var a=new Audit();
            var execution=cut(c,s,p,end,Cut.FULL,a);
            if(observed!=null)same(observed,execution,from,end,true,true);
            var full=new PolicyContrastR24(execution,c);
            verdict.put("result",full.summary());verdict.put("process",facts(a));
            boolean pass=Boolean.TRUE.equals(row(plan.get("tail")).get("passed"))
                    &&full.actions>0&&100L*full.hits>=35L*full.actions
                    &&full.longestLoss<=CertificateGateR27.MAX_LOSS_STREAK;
            int tried=0;
            var items=new ArrayList<Object>();
            for(Cut mode:ARMS){
                CooperativeContinuationR26.poll();
                var ref=cut(c,s,p,end,mode,null);
                if(mode==Cut.SOURCE||mode==Cut.ORDER||mode==Cut.TIME||mode==Cut.TRIAL_TIME||mode==Cut.TRIAL_ORDER)
                    same(parent,ref,from,end,mode==Cut.SOURCE||mode==Cut.TIME||mode==Cut.TRIAL_TIME,
                            mode==Cut.SOURCE||mode==Cut.ORDER||mode==Cut.TRIAL_ORDER);
                var arm=new PolicyContrastR24(ref,c);
                var pair=new PolicyContrastR24.Pair(execution,ref,c);
                var delta=new RankRepairR24.Counts();
                for(int i=from;i<end;i++)delta.see(ref,parent,i);
                boolean changed=pair.distinct>0;
                boolean improved=changed&&full.available==arm.available&&full.brier<arm.brier
                        &&full.longestLoss<=arm.longestLoss&&(long)full.hits*arm.actions>(long)arm.hits*full.actions
                        &&PermutationSearchR24.advantage(full,arm,pair);
                // A redundant ablation cannot validate an improvement.
                // Never treat equality to the source as added value.
                if(changed)tried++;
                if(changed||mode==Cut.SOURCE||mode==Cut.SOURCE_ONLY||mode==Cut.NO_SOURCE)pass&=improved;
                var item=new LinkedHashMap<String,Object>();
                item.put("cut",mode.name());item.put("result",arm.summary());item.put("pair",pair.summary());
                item.put("toParent",delta.record());item.put("improved",improved);items.add(item);
            }
            var calendar=ChronologyControlR24.run(c,execution,(1L+gen)*LAWS.size()*(1L+ARMS.size()));
            verdict.put("calendar",calendar.audit);verdict.put("compared",tried);
            verdict.put("controls",items);pass&=calendar.passed()&&observed!=null;
            verdict.put("executed",observed!=null);verdict.put("passed",pass);
            verdict.put("state",observed==null?"STUDY_ONLY":pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
            return verdict;
        }
    }
    private static void same(Trace a,Trace b,int from,int end,boolean order,boolean time){
        check(a.position==b.position&&a.to==end&&b.to==end);
        for(int i=from;i<end;i++){
            check(a.skipped[i]==b.skipped[i]);
            if(a.skipped[i])continue;
            if(order){
                for(int j=0;j<3;j++)check(a.k3[3*i+j]==b.k3[3*i+j]);
                check(a.hit[i]==b.hit[i]);
            }
            if(time)check(a.act[i]==b.act[i]&&a.pHit[i]==b.pHit[i]);
            if(order&&time)check(a.pActual[i]==b.pActual[i]&&a.u[i]==b.u[i]);
        }
    }
    static void measure(Map<String,Object> stats,List<Pending> proposals,EvalContextR27 c){
        for(String law:LAWS){
            if(stats.get(KEY+law)==null)continue;
            var plan=row(stats.get(KEY+law));
            if(!"PROPOSED".equals(plan.get("state")))continue;
            Pending found=null;
            for(Pending p:proposals)if(tracks(p.spec)&&law.equals(p.spec.ast.op)
                    &&p.spec.policyHash().equals(plan.get("child"))&&p.spec.meta.operator.equals(OP+law)){
                check(found==null);found=p;
            }
            check(found!=null);
            boolean admitted="BORN".equals(found.state);
            if(admitted)check(found.trace!=null);
            // The controls were reserved separately before admission.
            // A duplicate is measured here on the comparison budget
            // only. It cannot receive an execution receipt or promotion.
            if(!admitted&&!"DUPLICATE_BEHAVIOR".equals(found.state)&&!"NO_OP".equals(found.state)){
                bound(stats,c,found.spec);
                var item=new LinkedHashMap<String,Object>();
                item.put("plan",hash(plan));item.put("formal",false);item.put("independent",false);
                item.put("state","NOT_EXECUTED");item.put("executed",false);item.put("passed",false);
                item.put("admission",found.state);item.put("reason",found.reason);
                stats.put(PAIR+law,item);continue;
            }
            var verdict=compare(stats,c,found.spec,admitted?found.trace:null);
            verdict.put("admission",found.state);verdict.put("reason",found.reason);
            stats.put(PAIR+law,verdict);
        }
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,int depth,
                          CreationBudgetR31 paid){
        var s=p.spec;
        check(admitted(stats,s,c,gen,depth,paid)!=null);
        var verdict=row(stats.get(PAIR+s.ast.op));
        check(hash(stats.get(KEY+s.ast.op)).equals(verdict.get("plan"))&&Boolean.TRUE.equals(verdict.get("executed"))
                &&Boolean.FALSE.equals(verdict.get("formal"))&&Boolean.FALSE.equals(verdict.get("independent")));
        var fresh=FormulaExecutionR24.evaluate(c,s);check(fresh.tau==p.tau);
        if(p.trace!=null)same(p.trace,fresh.trace,c.split.selectFrom,c.split.selectTo,true,true);
        var cold=compare(stats,c,s,fresh.trace);
        cold.put("admission",p.state);cold.put("reason",p.reason);
        check(hash(cold).equals(hash(verdict)));
        return Boolean.TRUE.equals(verdict.get("passed"))?null:OP+s.ast.op+":NO_RELIABLE_GAIN";
    }
    private FlowStudyR24(){}
}
