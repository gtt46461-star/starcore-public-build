package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.row;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.LagLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;
import static com.ethk3.novaonepro.strategyv2.LagPolicyR24.*;

/** One complete induction step per generation, paid before discovery.
 * Tail and SELECT are downstream tests. Neither supplies instructions
 * to this generation. Reopen includes discovery, ablations, calendar
 * and the actual execution before population admission. */
final class LagStudyR24 {
    static final String OP="R24_LAG_";
    static final List<Cut> ARMS=Collections.unmodifiableList(Arrays.asList(
            Cut.SINGLE,Cut.PAIR_ONLY,Cut.OPPOSITE,Cut.RECENT,Cut.REMOTE,Cut.NO_FACTOR,
            Cut.NO_PAIR_LOSS,Cut.NO_SET,Cut.NO_LOCAL,Cut.NO_SHARED,Cut.NO_SWITCH,Cut.NO_RESET,
            Cut.IMMEDIATE,Cut.ON_TIME,Cut.FROZEN));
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
        require(stop>0&&stop<fit&&fit<end&&end<=10000);
        var charges=new ArrayList<Long>();
        long own=WORK;
        for(int pass=0;pass<3;pass++){
            // Includes failed directions, every TRAIN issue and the
            // two checks that re-open the exact word and its clocks.
            charges.add(196608L*stop);
            charges.add(CircuitSelectorR24.WORK*fit);
            SelectorTransferR24.charge(plan,charges,stop);
            charges.add(16384L*(stop+3*fit));
            charges.add(own*stop);charges.add(own*fit); // predicate, training folds
            charges.add(own*fit);charges.add(own*fit); // frozen tail, paired baseline
        }
        charges.add(own*end);charges.add(16384L*end);
        for(int pass=0;pass<2;pass++){
            // Full evaluation, a temperature-matched reference predicate
            // and the previous law on both the original and new positions.
            for(int a=0;a<7+ARMS.size();a++)charges.add(own*end);
            charges.add(ChronologyControlR24.units(end-fit));
            for(int j=0;j<7+ARMS.size();j++)charges.add(16384L*end);
            charges.add(16384L*end);
        }
        long cost=0,max=0;
        for(long units:charges){require(units>0);cost=Math.addExact(cost,units);max=Math.max(max,units);}
        plan.put("operations",charges);plan.put("cost",cost);
        if(!paid.quoteR24(cost,max,cold))return false;
        if(cold)return true;
        for(long n:charges)require(paid.reserveComparisonR24("I05",n));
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
    private static Trace cut(EvalContextR27 c,PolicySpecR27 s,int to,Cut mode,Audit a,LagDesignR24 shared){
        require(c.data.draws==c.labels&&to>=c.split.trainTo&&to<=c.split.selectTo&&valid(s.ast)
                &&s.temperature==1&&!s.fitTemperature);
        try(var state=lease(c,BYTES+80L*to)){
            var raw=new double[K*to];
            LagPolicyR24.fill(s.ast,c.data,s.position,c.labels,to,raw,mode,a,shared);
            try(var in=PolicyAstR27.ScopedScoresR31.legacy(raw)){
                return ReplayEvaluatorR27.runScopedR31(s,in,c.data,c.labels,1,c.split.trainFrom,to);
            }
        }
    }
    static Map<String,Object> tail(EvalContextR27 c,PolicySpecR27 s,int from,int to){
        var full=cut(c,s,to,Cut.FULL,null);
        var ref=cut(c,s,to,Cut.SINGLE,null);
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
        require(!stats.containsKey(PLAN));
        return build(c,gen,depth,paid,stats,build,false);
    }
    private static PolicySpecR27 make(String op,LagSearchR24.Candidate result,int gen,String origin){
        long seed=Long.parseLong(origin.substring(0,15),16);
        var syntax=ast(op,result.program);
        return new PolicySpecR27(syntax,result.position,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,
                1,false,0,0,IdeaFamilyR27.meta("I05",OP+op,gen,seed,
                        LagWordR24.describe(syntax)+"，按披露间隔学习配对残差和位置交换，逐期核对三选集合与单位置对照"));
    }
    private static PolicySpecR27 build(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
                                        Map<String,Object> stats,String build,boolean cold){
        if(gen<0||c.labels!=c.data.draws||c.split.trainSize()<800||c.split.selectSize()<200
                ||c.split.selectTo>10000)return null;
        int start=c.split.trainFrom,fit=c.split.trainTo,end=c.split.selectTo;
        require(fit==c.split.selectFrom);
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
        try(var ignored=lease(c,LagSearchR24.BYTES)){
            var basis=new LagPairsR24(c.data,start,stop);
            var bank=new LagSearchR24(basis,op,d.phase,d.seen);
            bank.search(d.stem,d.partner==null?0:word(d.partner.ast));
            var proof=bank.report();plan.put("bank",proof);
            if(bank.choice==null){plan.put("state","NO_TRANSFER");return null;}
            // Retain the preselected experiment for feedback even on
            // a failed check. Failure cannot grant population admission.
            raw=make(op,bank.choice,gen,digest(proof));
        }
        PolicySpecR27 s=CircuitSelectorR24.fit(c,raw,stop,d.parent,plan);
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
        r.put("calendar",Arrays.asList(a.rows,a.noAnchor,a.noSupport,a.tickets,a.cold,a.issued));
        r.put("receipts",Arrays.asList(a.closed,a.open,a.expired,a.voided,a.trained,a.skipped,a.late));
        r.put("signals",Arrays.asList(a.distinct,a.interactions,a.informative,a.returned,a.maxLag));
        r.put("horizon",Arrays.asList(a.queries.clone(),a.settlements.clone(),a.choices.clone()));
        r.put("transitions",Arrays.asList(a.local,a.stale,a.retired,a.cleared,a.moved,a.selected));
        r.put("samples",Arrays.asList(a.donors,a.samples[0],a.samples[1],a.samples[2]));
        r.put("fullRank",Arrays.asList(a.full[0],a.full[1],a.full[2]));
        r.put("pairedLog",a.localGain);
        return r;
    }
    private static void same(Trace a,Trace b,int from,int end){
        require(a.position==b.position&&a.to==end&&b.to==end&&a.temperature==b.temperature);
        for(int t=from;t<end;t++){
            require(a.skipped[t]==b.skipped[t]);
            if(a.skipped[t])continue;
            for(int j=0;j<3;j++)require(a.k3[3*t+j]==b.k3[3*t+j]);
            require(a.hit[t]==b.hit[t]&&a.act[t]==b.act[t]&&a.pActual[t]==b.pActual[t]
                    &&a.pHit[t]==b.pHit[t]&&a.u[t]==b.u[t]);
        }
    }
    static PolicySpecR27 aligned(PolicySpecR27 spec,long program){
        return spec.withAst(ast(spec.ast.op,program),spec.meta);
    }
    static boolean required(Cut c){return c==Cut.SINGLE||c==Cut.OPPOSITE;}
    private static Map<String,Object> compare(EvalContextR27 c,PolicySpecR27 s,Map<?,?> plan,String build,
                                               Trace actual,Map<String,Object> stats){
        int gen=s.meta.generation,end=c.split.selectTo,start=c.split.selectFrom;
        require(tracks(s)&&s.fullJson().equals(plan.get("formula"))&&s.policyHash().equals(plan.get("child")));
        var d=new Direction(origin(stats,c,gen,build),s.ast.op,gen);
        var review=header(c,build,gen);
        review.put("plan",digest(plan));review.put("executed",actual!=null);review.put("scope","EXPOSED_SELECT");
        try(var ignored=lease(c,(1024L<<10)+900L*c.data.size());
            var shared=LagDesignR24.open(c.cache.memoryBudgetR31(),s.ast,c.data,s.position,end)){
            var audit=new Audit();
            Trace original=cut(c,s,end,Cut.FULL,audit,shared);
            if(actual!=null)same(actual,original,start,end);
            SelectorTransferR24.capture(stats,review,c,s,actual,original);
            var study=new CircuitControlsR24(c,original,actual!=null&&Boolean.TRUE.equals(row(plan.get("bank")).get("confirmed"))
                    &&Boolean.TRUE.equals(row(plan.get("tail")).get("passed")));
            review.put("result",study.full.summary());review.put("process",facts(audit));
            var effects=new LinkedHashMap<String,Object>();
            for(Cut mode:ARMS){
                CooperativeContinuationR26.poll();
                var alt=cut(c,s,end,mode,null,LagDesignR24.compatible(mode)?shared:null);
                var fee=study.add(mode.name(),alt,required(mode));
                if(mode==Cut.SINGLE)effects.put("joint",fee.contributes());
                if(mode==Cut.FROZEN)require(fee.outcomes.ref==0&&fee.outcomes.available==0);
            }
            long w=word(s.ast),shorter=trim(w);
            for(int i=0;i<=1;i++){
                long rival=i==0?LagSearchR24.inverse(w):shorter;
                boolean alternative=rival!=0&&rival!=w,better=false;
                if(alternative){
                    var alt=cut(c,aligned(s,rival),end,Cut.FULL,null);
                    study.add(i==0?"INVERSE":"SIMPLER",alt,false);
                    better=new CircuitControlsR24.Paid(c.data,alt,original,start,end).contributes();
                }
                effects.put(i==0?"reverse":"simplify",better);
            }
            review.put("effects",effects);
            if(s.program!=null){
                var fixed=cut(c,CircuitSelectorR24.mass(s),end,Cut.FULL,null);
                var timing=study.add("REFERENCE_CLOCK",fixed,false);
                study.passed&=timing.retimed>0&&timing.triples==0&&timing.outcomes.net()>0;
            }
            if(d.parent!=null){
                var previous=cut(c,d.parent,end,Cut.FULL,null);
                var matched=aligned(s,word(d.parent.ast));
                review.put("previousPolicy",d.parent.policyHash());review.put("previousPosition",d.parent.position);
                review.put("previousResult",new PolicyContrastR24(previous,c).summary());
                review.put("pairedPolicy",matched.policyHash());
                study.add("PARENT_AT_SAME_TARGET",cut(c,matched,end,Cut.FULL,null),true);
            }
            if(d.partner!=null){
                var alt=aligned(s,word(d.partner.ast));
                review.put("otherPolicy",d.partner.policyHash());review.put("otherMatched",alt.policyHash());
                if(!alt.policyHash().equals(s.policyHash()))study.add("DONOR_AT_SAME_TARGET",cut(c,alt,end,Cut.FULL,null),true);
            }
            // Include failed and duplicate hypotheses in the exploration
            // budget. No credit is granted for trying extra roles.
            long rules=((Number)row(plan.get("predicate")).get("comparisons")).longValue();
            long attempts=Math.multiplyExact(((long)LagSearchR24.CAP*K+rules)*(7+ARMS.size()),gen+1L);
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
            require(found==null);found=p;
        }
        require(found!=null);
        boolean active="BORN".equals(found.state);
        if(active)require(found.trace!=null);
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
        require(admitted(stats,p.spec,c,gen,depth,paid,build));
        var verdict=row(stats.get(REVIEW));
        require(research(verdict)&&Boolean.TRUE.equals(verdict.get("executed")));
        var fresh=FormulaExecutionR24.evaluate(c,p.spec);
        require(fresh.tau==p.tau&&fresh.tau==1.);
        if(p.trace!=null)same(p.trace,fresh.trace,c.split.selectFrom,c.split.selectTo);
        var cold=compare(c,p.spec,row(stats.get(PLAN)),build,fresh.trace,stats);
        cold.put("admission",p.state);cold.put("reason",p.reason);
        require(digest(cold).equals(digest(verdict)));
        return Boolean.TRUE.equals(verdict.get("passed"))?null:OP+p.spec.ast.op+":NO_RELIABLE_GAIN";
    }
    private LagStudyR24(){}
}
