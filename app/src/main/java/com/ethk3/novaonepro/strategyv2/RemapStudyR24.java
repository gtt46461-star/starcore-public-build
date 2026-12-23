package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.RemapPolicyR24.*;

/** One complete induction step per generation, paid before discovery.
 * Tail and SELECT are downstream tests. Neither supplies instructions
 * to this generation. Reopen includes discovery, ablations, calendar
 * and the actual execution before population admission. */
final class RemapStudyR24 {
    static final String OP="R24_REMAP_";
    static final List<Cut> ARMS=Collections.unmodifiableList(Arrays.asList(
            Cut.IDENTITY,Cut.OTHER,Cut.NO_LEFT,Cut.NO_RIGHT,Cut.NO_WORD_A,Cut.NO_WORD_B,Cut.ONLY_ORIGIN,
            Cut.FROZEN,Cut.LIFETIME,Cut.NO_BALANCE,Cut.NO_DETAIL,Cut.GLOBAL,Cut.NO_PAIR,
            Cut.NO_CAL_RANK,Cut.NO_RANK,Cut.NO_SHAPE,Cut.NO_REVOKE,Cut.NO_TARGET,Cut.ONLY_TARGET,
            Cut.STICKY,Cut.NO_LONG,Cut.NO_SHORT,Cut.NO_COUPLING,Cut.UNCENTERED,Cut.ON_TIME));
    static boolean tracks(PolicySpecR27 s){
        return s!=null&&s.meta!=null&&s.meta.operator!=null&&s.meta.operator.startsWith(OP);
    }
    static boolean inherited(PolicySpecR27 s,Map<String,PolicySpecR27> parents){
        if(tracks(s))return false;
        if(!present(s.ast))return true;
        if(s.meta==null||s.meta.parents.isEmpty())return false;
        var known=new HashSet<PolicyAstR27.Node>();
        for(String h:s.meta.parents){
            var p=parents.get(h);
            if(p==null||s.position!=p.position||!p.policyHash().equals(h))continue;
            for(var n:PolicyAstR27.nodes(p.ast))if(kind(n.op))known.add(n);
        }
        for(var n:PolicyAstR27.nodes(s.ast))if(kind(n.op)&&!known.contains(n))return false;
        return true;
    }
    static boolean validCost(CreationBudgetR31 paid,int size,int stop,int fit,int end,String op,
                             Map<String,Object> data,boolean cold){
        // Upper bound a complete dictionary pass including two signs
        // per atom and the one-off assignment solves. Split the work
        // into actual independent operations; never truncate a clock.
        var costs=new ArrayList<Long>();
        long own=work(op)+8192L;
        long search=2L*MASK*(4096L*size+524288L);
        for(int k=0;k<3;k++){
            costs.add(search);costs.add(8192L*stop);
            costs.add(own*fit);costs.add(own*fit);
        }
        costs.add(own*end); // independent cold execution before halving
        for(int k=0;k<2;k++){
            costs.add(own*end);
            for(Cut arm:ARMS)costs.add((arm==Cut.OTHER?work(OUTER.equals(op)?INNER:OUTER)+8192:own)*end);
            costs.add(ChronologyControlR24.units(end-fit));costs.add(8192L*end);
        }
        long sum=0,max=0;
        for(long t:costs){need(t>0);sum=Math.addExact(sum,t);max=Math.max(max,t);}
        data.put("operations",costs);data.put("cost",sum);
        if(!paid.quoteR24(sum,max,cold))return false;
        if(cold)return true;
        for(long n:costs)need(paid.reserveComparisonR24("I05",n));
        return true;
    }
    private static MemoryBudgetR31.Lease lease(EvalContextR27 c,long bytes){
        var req=c.cache.memoryBudgetR31().tryAcquire(PLAN,MemoryBudgetR31.Kind.RESEARCH,
                bytes,()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        return req.lease;
    }
    static Trace cut(EvalContextR27 c,PolicySpecR27 s,int to,Cut mode,Audit a){
        return cut(c,s,to,mode,a,null);
    }
    // One common feature ring plus ten independent receipt rings and
    // score buffers. If the larger request fails we use the original
    // serial implementation, keeping every control and its full budget.
    private static MemoryBudgetR31.Lease parallelReadouts(EvalContextR27 c,int to){
        long bytes=BYTES+80L*to+READOUTS.size()*((640L<<10)+80L*to);
        var req=c.cache.memoryBudgetR31().tryAcquire(PLAN,MemoryBudgetR31.Kind.RESEARCH,
                bytes,()->Thread.currentThread().isInterrupted());
        if(req.acquired())return req.lease;
        if(req.reason==MemoryBudgetR31.WaitReason.CANCELLED)
            throw new MemoryBudgetR31.CapacityWait(req.reason);
        return null;
    }
    private static Trace cut(EvalContextR27 c,PolicySpecR27 s,int to,Cut mode,Audit a,EnumMap<Cut,double[]> scores){
        need(c.data.draws==c.labels&&to>=c.split.trainTo&&to<=c.split.selectTo&&valid(s.ast)
                &&s.temperature==1&&!s.fitTemperature);
        try(var state=scores==null?lease(c,BYTES+80L*to):null){
            double[] raw=null;
            if(scores!=null){
                if(mode==Cut.FULL){
                    need(scores.isEmpty());
                    scores.putAll(RemapPolicyR24.together(s.ast,c.data,s.position,to,a));
                }
                raw=scores.remove(mode);
                need((raw!=null)==(mode==Cut.FULL||READOUTS.contains(mode)));
            }
            if(raw==null){
                raw=new double[K*to];
                RemapPolicyR24.fill(s.ast,c.data,s.position,c.labels,to,raw,mode,a);
            }
            try(var in=PolicyAstR27.ScopedScoresR31.legacy(raw)){
                return ReplayEvaluatorR27.runScopedR31(s,in,c.data,c.labels,1,c.split.trainFrom,to);
            }
        }
    }
    static Map<String,Object> tail(EvalContextR27 c,PolicySpecR27 s,int from,int to){
        var full=cut(c,s,to,Cut.FULL,null);
        var ref=cut(c,s,to,Cut.IDENTITY,null);
        var x=new RankRepairR24.Counts();
        double proper=0.,brier=0.;
        int disclosed=0;
        for(int t=from;t<to;t++){
            if(!RankRepairR24.known(c.data,t,to)){x.scheduled++;continue;}
            disclosed++;x.see(full,ref,t);
            if(full.skipped[t]||ref.skipped[t])continue;
            proper+=StrictMath.log(full.pActual[t])-StrictMath.log(ref.pActual[t]);
            double u=ref.hit[t]-ref.pHit[t],v=full.hit[t]-full.pHit[t];
            brier+=u*u-v*v;
        }
        var m=x.record();
        m.put("known",disclosed);m.put("from",from);m.put("to",to);
        m.put("properGain",proper);m.put("brierGain",brier);
        m.put("passed",x.eligible()&&proper>0&&brier>0&&x.longest<=CertificateGateR27.MAX_LOSS_STREAK);
        return m;
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
                                 Map<String,Object> stats,String build){
        need(!stats.containsKey(PLAN));
        return build(c,gen,depth,paid,stats,build,false);
    }
    private static PolicySpecR27 make(MotionInductionR24.Result r,int gen,String origin){
        long seed=Long.parseLong(origin.substring(0,15),16);
        String action=r.program.outer()?"联合配准两端位置映射":"求解两段运动之间的隐藏置换";
        return new PolicySpecR27(r.program.ast(),r.target,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,
                1,false,0,0,IdeaFamilyR27.meta("I05",OP+r.program.law,gen,seed,
                        action+"，在完整开奖的路径上逐期学习，按换入和换出的实际命中单独验证"));
    }
    private static PolicySpecR27 build(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
                                        Map<String,Object> stats,String build,boolean cold){
        if(gen<0||c.labels!=c.data.draws||c.split.trainSize()<800||c.split.selectTo>RemapTensorR24.LIMIT)
            return null;
        int start=c.split.trainFrom,fit=c.split.trainTo,end=c.split.selectTo;
        need(fit==c.split.selectFrom);
        int stop=fit-Math.min(512,c.split.trainSize()/4);
        String op=law(gen);
        var memory=origin(stats,c,gen,build);
        var d=new Direction(memory,op,gen);
        var plan=header(c,build,gen);
        stats.put(PLAN,plan);
        plan.put("law",op);plan.put("scope","TRAIN_INDUCTION");
        plan.put("origin",d.source);plan.put("front",d.front);plan.put("phase",d.phase);
        plan.put("extension",d.parent==null?null:d.parent.wire());
        if(!validCost(paid,stop-start,stop,fit,end,op,plan,cold)){
            plan.put("state","BUDGET_WAIT");return null;
        }
        PolicySpecR27 s;
        try(var ignored=lease(c,MotionInductionR24.BYTES)){
            var tape=new MotionInductionR24.Tape(c.data,start,stop,c.labels);
            var query=new MotionInductionR24(tape,op);
            query.expand(d.parent,d.front,d.phase);
            var receipt=query.receipt();
            plan.put("search",receipt);
            if(query.best==null){plan.put("state","NO_SUPPORTED_WORD");return null;}
            s=make(query.best,gen,digest(receipt));
        }
        if(!BirthGateR27.fitsR24(s.ast,depth)||!BirthGateR27.candidateContract(s).ok
                ||!new FormulaMechanismR24(s).substantive||RouteGuardR24.reject(s.ast)!=null){
            plan.put("state","CONTRACT");return null;
        }
        plan.put("child",s.policyHash());plan.put("formula",s.fullJson());
        try(var state=lease(c,(1024L<<10)+460L*c.data.size())){
            plan.put("tail",tail(c,s,stop,fit));
        }
        plan.put("state","PROPOSED");
        return s;
    }
    static boolean admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,int gen,int depth,
                            CreationBudgetR31 paid,String build){
        if(!tracks(s)||!s.meta.parents.isEmpty()||!valid(s.ast)||!s.meta.operator.equals(OP+law(gen))
                ||stats.get(PLAN)==null||!s.ast.op.equals(law(gen)))return false;
        var plan=row(stats.get(PLAN));
        if(!"PROPOSED".equals(plan.get("state"))||!s.policyHash().equals(plan.get("child"))
                ||!s.fullJson().equals(plan.get("formula")))return false;
        var cold=new LinkedHashMap<String,Object>();cold.put(PREVIOUS,stats.get(PREVIOUS));
        var fresh=build(c,gen,depth,paid,cold,build,true);
        return fresh!=null&&fresh.fullJson().equals(s.fullJson())&&digest(plan).equals(digest(cold.get(PLAN)));
    }
    static Map<String,Object> facts(Audit a){
        a.verify();
        var r=new LinkedHashMap<String,Object>();
        r.put("calendar",Arrays.asList(a.inputs,a.unavailable,a.ready,a.issued,a.flat,a.ties));
        r.put("selection",a.onSelect);
        r.put("unavailable",Arrays.asList(a.noAnchor,a.insufficient,a.unreleased));
        r.put("payments",Arrays.asList(a.settled,a.delayed,a.expired,a.dropped,a.outstanding,a.resets));
        r.put("fits",Arrays.asList(a.fitSteps,a.rebuilds,a.edits,a.openings,a.expiredEpochs,a.retired));
        r.put("active",a.active);r.put("chosen",a.chosen);r.put("paid",a.paid);r.put("exposure",a.exposure);
        r.put("branches",Arrays.asList(a.changes,a.eligible,a.relayed,a.distributions,a.scored,a.paired,
                a.altered,a.wins,a.losses,a.targetGain,a.allGain));
        r.put("corrections",Arrays.asList(a.detailSteps,a.calibrationSteps,a.calibrationResets,a.discarded,
                a.applied,a.conserved,a.unproven,a.totalCorrection,a.targetCorrection));
        r.put("offers",Arrays.asList(a.offers[0],a.offers[1]));
        r.put("seats",Arrays.asList(a.pairSteps,a.expiredPairs,a.stale,a.reshaped,a.rankChanges,
                a.rankWins,a.rankLosses,a.massCredit));
        return r;
    }
    private static void same(Trace a,Trace b,int from,int end){
        need(a.position==b.position&&a.to==end&&b.to==end&&a.temperature==b.temperature);
        for(int t=from;t<end;t++){
            need(a.skipped[t]==b.skipped[t]);
            if(a.skipped[t])continue;
            for(int j=0;j<3;j++)need(a.k3[3*t+j]==b.k3[3*t+j]);
            need(a.hit[t]==b.hit[t]&&a.act[t]==b.act[t]&&a.pActual[t]==b.pActual[t]
                    &&a.pHit[t]==b.pHit[t]&&a.u[t]==b.u[t]);
        }
    }
    // Trace.signature is an ACTION signature; two held rows both
    // encode -1. Here the question is whether either forecast changed
    // its sorted top three, independent of the decision to act.
    static boolean reordered(Trace a,Trace b,int t){
        need(a.position==b.position&&!a.skipped[t]&&!b.skipped[t]);
        int k=t*3;
        return a.k3[k]!=b.k3[k]||a.k3[k+1]!=b.k3[k+1]||a.k3[k+2]!=b.k3[k+2];
    }
    private static Map<String,Object> compare(EvalContextR27 c,PolicySpecR27 s,Map<?,?> plan,String build,Trace actual){
        int gen=s.meta.generation,end=c.split.selectTo,start=c.split.selectFrom;
        need(tracks(s)&&s.fullJson().equals(plan.get("formula"))&&s.policyHash().equals(plan.get("child")));
        var review=header(c,build,gen);
        review.put("plan",digest(plan));review.put("executed",actual!=null);
        review.put("scope","EXPOSED_SELECT");
        try(var ignored=lease(c,(1024L<<10)+680L*c.data.size());
            var shared=parallelReadouts(c,end)){
            var scores=shared==null?null:new EnumMap<Cut,double[]>(Cut.class);
            var audit=new Audit();audit.reportFrom=start;
            Trace original=cut(c,s,end,Cut.FULL,audit,scores);
            if(actual!=null)same(actual,original,start,end);
            var full=new PolicyContrastR24(original,c);
            review.put("result",full.summary());review.put("process",facts(audit));
            var controls=new ArrayList<Object>();
            int changed=0,improved=0;
            Trace withoutA=null;
            boolean pass=actual!=null&&Boolean.TRUE.equals(row(plan.get("tail")).get("passed"))
                    &&full.actions>0&&full.hits*100L>=35L*full.actions
                    &&full.longestLoss<=CertificateGateR27.MAX_LOSS_STREAK;
            for(Cut mode:ARMS){
                CooperativeContinuationR26.poll();
                var alternative=cut(c,s,end,mode,null,scores);
                if(mode==Cut.NO_WORD_A)withoutA=alternative;
                if(mode==Cut.NO_WORD_B){
                    need(withoutA!=null);
                    int paired=0;double side=0.;
                    for(int t=start;t<end;t++){
                        if(alternative.skipped[t]||withoutA.skipped[t])continue;
                        paired++;
                        side+=StrictMath.log(withoutA.pActual[t])-StrictMath.log(alternative.pActual[t]);
                    }
                    review.put("pairedSides",paired);review.put("omitFirstLogGain",side);
                    withoutA=null;
                }
                var arm=new PolicyContrastR24(alternative,c);
                var pair=new PolicyContrastR24.Pair(original,alternative,c);
                var x=new RankRepairR24.Counts();
                int reorders=0,clocks=0;
                for(int t=start;t<end;t++){
                    x.see(original,alternative,t);
                    if(original.skipped[t]||alternative.skipped[t])continue;
                    if(reordered(original,alternative,t))reorders++;
                    if(original.act[t]!=alternative.act[t])clocks++;
                }
                boolean different=pair.distinct>0;
                boolean primary=mode==Cut.IDENTITY||mode==Cut.NO_LEFT||mode==Cut.NO_RIGHT
                        ||mode==Cut.NO_WORD_A||mode==Cut.NO_WORD_B
                        ||mode==Cut.OTHER||mode==Cut.ONLY_ORIGIN;
                boolean better=different&&full.available==arm.available&&full.brier<arm.brier
                        &&full.longestLoss<=arm.longestLoss&&(long)full.hits*arm.actions>(long)arm.hits*full.actions
                        &&PermutationSearchR24.advantage(full,arm,pair);
                // When only timing differs the common actions necessarily
                // have identical hits. Test the incremental actions, both
                // proper losses and drawdowns. Never award rank evidence.
                boolean timing=!primary&&reorders==0&&clocks>0&&pair.valid>=200&&pair.common>=30
                        &&full.available==arm.available&&pair.valid==full.available&&pair.gain>0.&&x.net()>0&&full.net>0.
                        &&full.brier<arm.brier&&full.logLoss<arm.logLoss&&full.longestLoss<=arm.longestLoss
                        &&(long)full.hits*arm.actions>(long)arm.hits*full.actions
                        &&(full.opportunities<PolicyContrastR24.WINDOW||full.blocks>0&&full.blocks==arm.blocks
                        &&full.worst>=arm.worst&&full.worst>=StatsR27.BASE);
                if(mode==Cut.FROZEN)need(arm.available==0&&arm.actions==0);
                if(different)changed++;
                if(better||timing)improved++;
                if(primary||different)pass&=better||timing;
                var item=new LinkedHashMap<String,Object>();
                item.put("cut",mode.name());item.put("result",arm.summary());item.put("pair",pair.summary());
                item.put("differences",x.record());item.put("reorders",reorders);item.put("retimed",clocks);
                item.put("rankGain",better);item.put("timeGain",timing);controls.add(item);
            }
            need(scores==null||scores.isEmpty());
            long attempts=2L*MASK*(1+ARMS.size())*(gen+1L);
            var calendar=ChronologyControlR24.run(c,original,attempts);
            review.put("calendar",calendar.audit);review.put("compared",changed);
            review.put("improved",improved);review.put("controls",controls);
            pass&=calendar.passed();
            review.put("passed",pass);
            review.put("state",actual==null?"STUDY_ONLY":pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
        }
        return review;
    }
    static void measure(Map<String,Object> stats,List<Pending> proposals,EvalContextR27 c,String build){
        if(stats.get(PLAN)==null)return;
        var plan=row(stats.get(PLAN));
        if(!"PROPOSED".equals(plan.get("state")))return;
        Pending found=null;
        for(Pending p:proposals)if(tracks(p.spec)&&p.spec.policyHash().equals(plan.get("child"))
                &&p.spec.fullJson().equals(plan.get("formula"))){
            need(found==null);found=p;
        }
        need(found!=null);
        boolean active="BORN".equals(found.state);
        if(active)need(found.trace!=null);
        Map<String,Object> review;
        if(active||"DUPLICATE_BEHAVIOR".equals(found.state)||"NO_OP".equals(found.state))
            review=compare(c,found.spec,plan,build,active?found.trace:null);
        else{
            review=header(c,build,found.spec.meta.generation);
            review.put("plan",digest(plan));review.put("executed",false);
            review.put("passed",false);review.put("state","NOT_EXECUTED");
        }
        review.put("admission",found.state);review.put("reason",found.reason);
        stats.put(REVIEW,review);
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,int depth,
                          CreationBudgetR31 paid,String build){
        need(admitted(stats,p.spec,c,gen,depth,paid,build));
        var verdict=row(stats.get(REVIEW));
        need(research(verdict)&&Boolean.TRUE.equals(verdict.get("executed")));
        var fresh=FormulaExecutionR24.evaluate(c,p.spec);
        need(fresh.tau==p.tau&&fresh.tau==1.);
        if(p.trace!=null)same(p.trace,fresh.trace,c.split.selectFrom,c.split.selectTo);
        var cold=compare(c,p.spec,row(stats.get(PLAN)),build,fresh.trace);
        cold.put("admission",p.state);cold.put("reason",p.reason);
        need(digest(cold).equals(digest(verdict)));
        return Boolean.TRUE.equals(verdict.get("passed"))?null:OP+p.spec.ast.op+":NO_RELIABLE_GAIN";
    }
    private RemapStudyR24(){}
}
