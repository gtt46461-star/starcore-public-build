package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.row;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.CircuitLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.CircuitPolicyR24.*;

/** One complete induction step per generation, paid before discovery.
 * Tail and SELECT are downstream tests. Neither supplies instructions
 * to this generation. Reopen includes discovery, ablations, calendar
 * and the actual execution before population admission. */
final class CircuitStudyR24 {
    static final String OP="R24_CIRCUIT_";
    static final List<Cut> ARMS=Collections.unmodifiableList(Arrays.asList(
            Cut.BASE_ONLY,Cut.NO_LEFT,Cut.NO_RIGHT,Cut.NO_MATRIX,Cut.NO_NEURAL,Cut.FROZEN,
            Cut.NO_DETAIL,Cut.NO_PATH,Cut.NO_AGE,Cut.NO_PROJECTION,Cut.NO_ASSIGNMENT,
            Cut.SWAP_LOSS,Cut.ROTATION_LOSS,Cut.ON_TIME,Cut.IMMEDIATE,Cut.LIFETIME,
            Cut.AGGRESSIVE,Cut.NO_TARGET,Cut.NO_TRANSFER,Cut.NO_EXCHANGE,Cut.POOLED,Cut.NO_SCALES,
            Cut.UNGUARDED,Cut.NO_OFFSET,Cut.TANGENT,Cut.INNOVATION,Cut.NO_CALIBRATION,Cut.RAW_INNOVATION,
            Cut.ALWAYS_CALIBRATE,Cut.NEVER_CALIBRATE,Cut.NO_CONTEXT,Cut.ADDITIVE));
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
    static boolean validCost(CreationBudgetR31 paid,int stop,int fit,int end,Map<String,Object> plan,boolean cold){
        need(stop>0&&stop<fit&&fit<end&&end<=10000);
        var charges=new ArrayList<Long>();
        long own=WORK;
        for(int pass=0;pass<3;pass++){
            // Seed contraction and two full extension banks, including
            // unsuccessful directions. Each is a separate traversal.
            charges.add(16384L*stop);
            for(int base=0;base<2;base++)charges.add(393216L*stop);
            // One independently disclosed check per algebraic operation.
            for(int op=0;op<4;op++)charges.add(65536L*stop);
            charges.add(CircuitSelectorR24.WORK*fit);
            charges.add(16384L*(stop+3*fit));
            charges.add(own*stop);charges.add(own*fit); // predicate, training folds
            charges.add(own*fit);charges.add(own*fit); // frozen tail, paired baseline
        }
        charges.add(own*end);charges.add(16384L*end);
        for(int pass=0;pass<2;pass++){
            // Full evaluation, a temperature-matched reference predicate
            // and the previous law on both the original and new positions.
            for(int a=0;a<4+ARMS.size();a++)charges.add(own*end);
            charges.add(ChronologyControlR24.units(end-fit));
            for(int j=0;j<4+ARMS.size();j++)charges.add(16384L*end);
            charges.add(16384L*end);
        }
        long cost=0,max=0;
        for(long units:charges){need(units>0);cost=Math.addExact(cost,units);max=Math.max(max,units);}
        plan.put("operations",charges);plan.put("cost",cost);
        if(max>paid.sliceCostUnits||cost>paid.generationCostUnits)return false;
        if(cold)return paid.spentThisGeneration()>=cost;
        if(cost>paid.generationCostUnits-paid.spentThisGeneration())return false;
        for(long n:charges)need(paid.reserveComparisonR24("I05",n));
        return true;
    }
    private static MemoryBudgetR31.Lease lease(EvalContextR27 c,long bytes){
        var req=c.cache.memoryBudgetR31().tryAcquire(PLAN,MemoryBudgetR31.Kind.RESEARCH,
                bytes,()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        return req.lease;
    }
    static Trace cut(EvalContextR27 c,PolicySpecR27 s,int to,Cut mode,Audit a){
        need(c.data.draws==c.labels&&to>=c.split.trainTo&&to<=c.split.selectTo&&valid(s.ast)
                &&s.temperature==1&&!s.fitTemperature);
        try(var state=lease(c,BYTES+80L*to)){
            var raw=new double[K*to];
            CircuitPolicyR24.fill(s.ast,c.data,s.position,c.labels,to,raw,mode,a);
            try(var in=PolicyAstR27.ScopedScoresR31.legacy(raw)){
                return ReplayEvaluatorR27.runScopedR31(s,in,c.data,c.labels,1,c.split.trainFrom,to);
            }
        }
    }
    static Map<String,Object> tail(EvalContextR27 c,PolicySpecR27 s,int from,int to){
        var full=cut(c,s,to,Cut.FULL,null);
        var ref=cut(c,s,to,Cut.BASE_ONLY,null);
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
    private static PolicySpecR27 make(String op,CircuitResolverR24.Result result,int gen,String origin){
        long seed=Long.parseLong(origin.substring(0,15),16);
        var syntax=ast(op,result.fit.program);
        return new PolicySpecR27(syntax,result.fit.target,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,
                1,false,0,0,IdeaFamilyR27.meta("I05",OP+op,gen,seed,
                        RelationCircuitR24.describe(syntax)+"，按完整排列学习，分开核算组合对换号和出手机会的影响"));
    }
    private static PolicySpecR27 build(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
                                        Map<String,Object> stats,String build,boolean cold){
        if(gen<0||c.labels!=c.data.draws||c.split.trainSize()<800||c.split.selectSize()<200
                ||c.split.selectTo>10000)return null;
        int start=c.split.trainFrom,fit=c.split.trainTo,end=c.split.selectTo;
        need(fit==c.split.selectFrom);
        int stop=fit-Math.min(512,c.split.trainSize()/4);
        String op=law(gen);
        var d=new Direction(origin(stats,c,gen,build),op,gen);
        var plan=header(c,build,gen);stats.put(PLAN,plan);
        plan.put("law",op);plan.put("scope","TRAIN_INDUCTION");plan.put("origin",d.source);
        plan.put("direction",d.receipt());
        if(!validCost(paid,stop,fit,end,plan,cold)){
            plan.put("state","BUDGET_WAIT");return null;
        }
        PolicySpecR27 raw;
        try(var ignored=lease(c,CircuitDiscoveryR24.BYTES)){
            var bank=new CircuitDiscoveryR24(c.data,start,stop,d.phase);
            bank.search(d.stem,d.seen);
            var screening=bank.proof();plan.put("bank",screening);
            var selector=new CircuitResolverR24(bank,op);
            var r=selector.run();var selection=selector.receipt();
            plan.put("selection",selection);
            if(r==null){plan.put("state","NO_SUPPORTED_PRODUCT");return null;}
            raw=make(op,r,gen,digest(Arrays.asList(screening,selection)));
        }
        PolicySpecR27 s;
        try(var ignored=lease(c,(1024L<<10)+1600L*c.data.size()+RuleTensorR24.BYTES)){
            s=CircuitSelectorR24.fit(c,raw,stop,d.parent,plan);
        }
        if(!BirthGateR27.fitsR24(s.ast,depth)||!BirthGateR27.candidateContract(s).ok
                ||!new FormulaMechanismR24(s).substantive||RouteGuardR24.reject(s.ast)!=null){
            plan.put("state","CONTRACT");return null;
        }
        plan.put("child",s.policyHash());plan.put("formula",s.fullJson());
        try(var state=lease(c,(1024L<<10)+460L*c.data.size())){
            plan.put("tail",tail(c,s,stop,fit));
        }
        plan.put("state","PROPOSED");return s;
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
        var r=new LinkedHashMap<String,Object>();
        r.put("calendar",Arrays.asList(a.input,a.missing,a.absent,a.held,a.issued,a.delayed));
        r.put("selection",a.select);
        r.put("arrivals",Arrays.asList(a.settled,a.late,a.expired,a.dropped,a.open,a.reanchored));
        r.put("training",Arrays.asList(a.used,a.cold,a.learned,a.stale,a.alt,a.ordinalSteps,a.comparisons));
        r.put("trials",Arrays.asList(a.starts,a.reversed,a.adopted,a.pruned,a.paired,a.gained,a.lost,
                a.stable,a.rejected,a.assignment,a.target,a.contest));
        var v=a.election;
        r.put("timing",a.timing.facts());
        r.put("context",Arrays.asList(v.context[0].facts(),v.context[1].facts()));
        r.put("routing",Arrays.asList(v.chosen,v.scored,v.wins,v.losses,v.entries,v.exits,v.replacements,v.vetoed));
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
    private static Map<String,Object> compare(EvalContextR27 c,PolicySpecR27 s,Map<?,?> plan,String build,
                                               Trace actual,Map<String,Object> stats){
        int gen=s.meta.generation,end=c.split.selectTo,start=c.split.selectFrom;
        need(tracks(s)&&s.fullJson().equals(plan.get("formula"))&&s.policyHash().equals(plan.get("child")));
        var d=new Direction(origin(stats,c,gen,build),s.ast.op,gen);
        var review=header(c,build,gen);
        review.put("plan",digest(plan));review.put("executed",actual!=null);review.put("scope","EXPOSED_SELECT");
        try(var ignored=lease(c,(1024L<<10)+900L*c.data.size())){
            var audit=new Audit();audit.from=start;
            Trace original=cut(c,s,end,Cut.FULL,audit);
            if(actual!=null)same(actual,original,start,end);
            var study=new CircuitControlsR24(c,original,actual!=null&&Boolean.TRUE.equals(row(plan.get("tail")).get("passed")));
            review.put("result",study.full.summary());review.put("process",facts(audit));
            Trace left=null,right=null;
            CircuitControlsR24.Paid joint=null;
            for(Cut mode:ARMS){
                CooperativeContinuationR26.poll();
                if(mode==Cut.SWAP_LOSS&&SWAP.equals(s.ast.op)||mode==Cut.ROTATION_LOSS&&CYCLE.equals(s.ast.op))continue;
                var alternative=cut(c,s,end,mode,null);
                boolean required=mode==Cut.BASE_ONLY||mode==Cut.NO_LEFT||mode==Cut.NO_RIGHT
                        ||mode==Cut.NO_MATRIX||mode==Cut.SWAP_LOSS||mode==Cut.ROTATION_LOSS;
                var paid=study.add(mode.name(),alternative,required);
                if(mode==Cut.BASE_ONLY)joint=paid;
                if(mode==Cut.NO_LEFT)right=alternative;
                if(mode==Cut.NO_RIGHT)left=alternative;
                if(mode==Cut.FROZEN)need(paid.outcomes.ref==0&&paid.outcomes.available==0);
            }
            need(left!=null&&right!=null&&joint!=null);
            review.put("effects",CircuitControlsR24.effects(c,left,right,joint));
            if(s.program!=null){
                var fixed=cut(c,CircuitSelectorR24.mass(s),end,Cut.FULL,null);
                var timing=study.add("REFERENCE_CLOCK",fixed,false);
                study.passed&=timing.retimed>0&&timing.triples==0&&timing.outcomes.net()>0;
            }
            if(d.parent!=null){
                var previous=cut(c,d.parent,end,Cut.FULL,null);
                var matched=CircuitControlsR24.matched(d.parent,s);
                review.put("previousPolicy",d.parent.policyHash());review.put("previousPosition",d.parent.position);
                review.put("previousResult",new PolicyContrastR24(previous,c).summary());
                review.put("pairedPolicy",matched.policyHash());
                study.add("PARENT_AT_SAME_TARGET",cut(c,matched,end,Cut.FULL,null),true);
            }
            // Include failed and duplicate hypotheses in the exploration
            // budget. No credit is granted for trying extra roles.
            long rules=((Number)row(plan.get("predicate")).get("comparisons")).longValue();
            long attempts=Math.multiplyExact((2048L+rules)*(4+ARMS.size()),gen+1L);
            var calendar=ChronologyControlR24.run(c,original,attempts);
            review.put("calendar",calendar.audit);review.put("compared",study.distinct);
            review.put("improved",study.improved);review.put("controls",study.controls);
            boolean pass=study.passed&&calendar.passed();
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
            review=compare(c,found.spec,plan,build,active?found.trace:null,stats);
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
        var cold=compare(c,p.spec,row(stats.get(PLAN)),build,fresh.trace,stats);
        cold.put("admission",p.state);cold.put("reason",p.reason);
        need(digest(cold).equals(digest(verdict)));
        return Boolean.TRUE.equals(verdict.get("passed"))?null:OP+p.spec.ast.op+":NO_RELIABLE_GAIN";
    }
    private CircuitStudyR24(){}
}
