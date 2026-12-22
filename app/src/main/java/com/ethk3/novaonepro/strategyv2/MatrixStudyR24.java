package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.row;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.number;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/** One formation, comparison and read-back per proposed executable.
 * No alternative clock or model is a second site for taking an action. */
final class MatrixStudyR24 {
    static final String OP="R24_MATRIX_";
    static boolean tracks(PolicySpecR27 p){
        return p!=null&&p.meta!=null&&p.meta.operator!=null&&p.meta.operator.startsWith(OP);
    }
    static boolean inherited(PolicySpecR27 s,Map<String,PolicySpecR27> known){
        if(tracks(s))return false;
        if(!present(s.ast))return true;
        if(s.meta==null||s.meta.parents.isEmpty())return false;
        var possible=new HashSet<PolicyAstR27.Node>();
        for(String h:s.meta.parents){
            var p=known.get(h);
            if(p==null||s.position!=p.position||!p.policyHash().equals(h))continue;
            for(var n:PolicyAstR27.nodes(p.ast))if(head(n.op))possible.add(n);
        }
        for(var n:PolicyAstR27.nodes(s.ast))if(head(n.op)&&!possible.contains(n))return false;
        return true;
    }
    static int index(PolicySpecR27 p){
        if(!tracks(p))return -1;
        try{return Integer.parseInt(p.meta.operator.substring(OP.length()));}
        catch(NumberFormatException invalid){return -1;}
    }
    private static MemoryBudgetR31.Lease lease(EvalContextR27 c,long bytes){
        var req=c.cache.memoryBudgetR31().tryAcquire(PLAN,MemoryBudgetR31.Kind.RESEARCH,
                bytes,()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        return req.lease;
    }
    // Account for the identical, chronological work pages executed by fill().
    // The entire quote is still required up front, including all controls.
    private static void matrixPass(List<Long> units,int count,long work){
        for(int j=0;j<count;j=through(j,count))
            units.add((through(j,count)-j)*work);
    }
    static boolean reserve(CreationBudgetR31 paid,int stop,int fit,int end,int depth,
                           Map<String,Object> r,boolean cold){
        int terms=Math.min(BirthGateR27.MAX_NODES,1<<(depth-1));
        int attempts=MatrixGrowthR24.steps(stop,depth);
        long work=147456L+65536L+49152L+MatrixProductsR24.WORK+FragmentFitR24.WORK+WindowTimingR24.WORK+DirectionalTimingR24.WORK+2048L*BirthGateR27.MAX_NODES+8192L;
        var units=new ArrayList<Long>();
        for(int pass=0;pass<3;pass++){
            units.add(stop*196608L); // interval accounting and marginal fits
            for(int t=0;t<attempts;t++)units.add(stop*(8192L+2048L*terms));
            matrixPass(units,stop,work);units.add(CircuitSelectorR24.WORK*fit);
            SelectorTransferR24.charge(r,units,stop);
            units.add((long)fit*MatrixAttributionR24.WORK);
            for(int k=0;k<4;k++)matrixPass(units,fit,work); // predicate, chronological tail and two operands
        }
        for(int pass=0;pass<2;pass++){
            for(int j=0;j<terms+34;j++)matrixPass(units,end,work);
            units.add(ChronologyControlR24.units(end-fit));
        }
        matrixPass(units,end,work);
        long total=0,high=0;
        for(long cost:units){require(cost>0);total=Math.addExact(total,cost);high=Math.max(high,cost);}
        r.put("cost",total);r.put("slices",units.size());r.put("peak",high);r.put("workDigest",digest(units));
        if(!paid.quoteR24(total,high,cold))return false;
        if(cold)return true;
        for(long cost:units)require(paid.reserveComparisonR24("I05",cost));
        return true;
    }
    static Trace cut(EvalContextR27 c,PolicySpecR27 p,int end,Cut mode,int drop,Audit a){
        return cut(c,p,end,mode,drop,a,null);
    }
    private static Trace cut(EvalContextR27 c,PolicySpecR27 p,int end,Cut mode,int drop,Audit a,MatrixCommonR24 common){
        require(c.data.draws==c.labels&&end>=c.split.trainTo&&end<=c.split.selectTo&&valid(p.ast)
                &&p.temperature==1.&&!p.fitTemperature);
        try(var resource=lease(c,BYTES+80L*end)){
            double[] scores=new double[K*end];
            fill(p.ast,c.data,p.position,c.labels,end,scores,mode,drop,a,common);
            try(var reader=PolicyAstR27.ScopedScoresR31.legacy(scores)){
                return ReplayEvaluatorR27.runScopedR31(p,reader,c.data,c.labels,1.,c.split.trainFrom,end);
            }
        }
    }
    private static Map<String,Object> tail(EvalContextR27 c,PolicySpecR27 p,int start,int end){
        var audit=new Audit();
        audit.windows.products.study=new MatrixAttributionR24(start,end);
        var tr=cut(c,p,end,Cut.FULL,-1,audit);
        var expr=new MatrixExpressionR24(p.ast.kids[0]);
        var r=new LinkedHashMap<String,Object>();
        boolean ok=true;
        for(int j:new int[]{expr.left[expr.root],expr.right[expr.root]}){
            var arm=cut(c,p,end,Cut.FULL,j,null);
            var paid=new CircuitControlsR24.Paid(c.data,tr,arm,start,end);
            r.put("without_"+j,paid.receipt());
            ok&=paid.contributes()&&paid.outcomes.eligible();
        }
        r.put("from",start);r.put("to",end);r.put("passed",ok);
        r.put("lesson",MatrixContextR24.lesson(audit.windows.recall));
        r.put("interaction",audit.windows.products.study.record());return r;
    }
    private static PolicySpecR27 make(int i,int gen,MatrixGrowthR24 bank,String hash){
        var m=bank.best;
        var parentIds=new ArrayList<String>();
        for(var parent:bank.parents)parentIds.add(parent.policyHash());
        var meta=new PolicySpecR27.Meta("I05",OP+i,parentIds,gen,Long.parseLong(hash.substring(0,15),16),
                MatrixProgramR24.explain(m.program)+"，按训练段拆解各子式和组合的独立贡献，逐期结算误差后更新长期与局部模型");
        return new PolicySpecR27(m.program,m.target+1,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1.,false,0.,0.,meta);
    }
    private static PolicySpecR27 build(EvalContextR27 c,int g,int depth,CreationBudgetR31 budget,
                                       Map<String,Object> stats,String build,int i,Map<String,Object> r,boolean cold){
        require(c.labels==c.data.draws&&depth>=3&&depth<=BirthGateR27.MAX_DEPTH);
        int fit=c.split.trainTo,stop=fit-Math.min(512,c.split.trainSize()/4),end=c.split.selectTo;
        require(fit==c.split.selectFrom&&end<=10000&&stop>c.split.trainFrom+100);
        var dir=new Direction(origin(stats,c,build,g),i,g);
        r.putAll(header(c,build,g));r.put("index",i);r.put("origin",dir.record());
        r.put("scope","TRAIN");r.put("stop",stop);r.put("law",dir.law);
        if(!reserve(budget,stop,fit,end,depth,r,cold)){
            r.put("state","BUDGET_WAIT");return null;
        }
        PolicySpecR27 raw;
        try(var resource=lease(c,(2L<<20)+120L*stop)){
            var panel=new MatrixPanelR24(c.data,c.split.trainFrom,stop);
            var bank=new MatrixGrowthR24(panel,dir.law,depth,dir.phase,dir.exclude);
            bank.grow(dir.parent,dir.donor,dir.weak,dir.signal,dir.interaction);
            var record=bank.record();r.put("bank",record);
            if(bank.best==null){r.put("state","NO_TRANSFER");return null;}
            raw=make(i,g,bank,digest(record));
        }
        PolicySpecR27 p=CircuitSelectorR24.fit(c,raw,stop,dir.parent,r);
        if(!BirthGateR27.fitsR24(p.ast,depth)||!BirthGateR27.candidateContract(p).ok
                ||!new FormulaMechanismR24(p).substantive||RouteGuardR24.reject(p.ast)!=null){
            r.put("state","CONTRACT");return null;
        }
        r.put("child",p.policyHash());r.put("formula",p.fullJson());
        try(var resource=lease(c,(1L<<20)+460L*c.data.size())){r.put("tail",tail(c,p,stop,fit));}
        r.put("state","PROPOSED");return p;
    }
    static List<PolicySpecR27> propose(EvalContextR27 c,int g,int depth,int free,
              CreationBudgetR31 budget,Map<String,Object> stats,String build){
        var results=new ArrayList<PolicySpecR27>();
        if(g<0||free<1||c.labels!=c.data.draws||c.split.trainSize()<800||c.split.selectSize()<200
                ||c.split.selectTo>10000||depth<3)return results;
        require(!stats.containsKey(PLAN));
        int requests=(int)StrictMath.ceil(StrictMath.sqrt(free)*StrictMath.sqrt(c.split.trainSize()/4000.));
        requests=Math.min(free,requests);
        var list=new ArrayList<Object>();stats.put(PLAN,list);
        for(int i=0;i<requests;i++){
            CooperativeContinuationR26.poll();
            var r=new LinkedHashMap<String,Object>();list.add(r);
            var p=build(c,g,depth,budget,stats,build,i,r,false);
            if(p!=null){budget.protectCandidateR24(p);results.add(p);}
            if("BUDGET_WAIT".equals(r.get("state")))break;
        }
        stats.put(SLOTS,Arrays.asList(free,requests,list.size(),results.size()));
        return results;
    }
    static Map<String,PolicySpecR27> admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,
                                               int g,int depth,CreationBudgetR31 budget,String build){
        int i=index(s);
        if(i<0||i>=plans(stats).size()||!valid(s.ast)||s.meta.generation!=g)return null;
        var p=plan(stats,i);
        if(!"PROPOSED".equals(p.get("state"))||!s.policyHash().equals(p.get("child"))
                ||!s.fullJson().equals(p.get("formula")))return null;
        var dir=new Direction(origin(stats,c,build,g),i,g);
        var cold=new LinkedHashMap<String,Object>();
        var fresh=build(c,g,depth,budget,stats,build,i,cold,true);
        if(fresh==null||!fresh.fullJson().equals(s.fullJson())||!digest(cold).equals(digest(p)))return null;
        Map<String,PolicySpecR27> parent=new LinkedHashMap<>();
        for(var v:dir.bind(s))parent.put(v.policyHash(),v);
        return parent;
    }
    static Map<String,Object> facts(Audit a){
        var m=new LinkedHashMap<String,Object>();
        m.put("calendar",Arrays.asList(a.rows,a.missing,a.tickets,a.ambiguous,a.issued));
        m.put("receipts",Arrays.asList(a.closed,a.open,a.expired,a.voided,a.trained,a.late));
        m.put("history",Arrays.asList(a.backfill,a.batches,a.maxBatch,a.segments));
        m.put("afterCut",Arrays.asList(a.afterCut,a.trainOnly));
        m.put("horizons",Arrays.asList(a.bands.clone(),a.settled.clone()));
        m.put("changes",Arrays.asList(a.timely,a.shifts,a.shocks,a.starts,a.retired,a.trainedLocal,a.stale));
        m.put("routing",Arrays.asList(a.paired,a.won,a.changes,a.recovered,a.penalty));
        m.put("predictions",Arrays.asList(a.ranked,a.hits,a.losses,a.longest));
        m.put("windows",a.windows.record());
        m.put("calibration",Arrays.asList(a.rawMass,a.adaptedMass,a.rawSquared,a.squared));
        return m;
    }
    static void same(Trace a,Trace b,int start,int end){
        require(a.position==b.position&&a.to==end&&b.to==end&&a.temperature==b.temperature);
        for(int t=start;t<end;t++){
            require(a.skipped[t]==b.skipped[t]);
            if(a.skipped[t])continue;
            for(int j=0;j<3;j++)require(a.k3[3*t+j]==b.k3[3*t+j]);
            require(a.hit[t]==b.hit[t]&&a.act[t]==b.act[t]&&a.pActual[t]==b.pActual[t]
                    &&a.pHit[t]==b.pHit[t]&&a.u[t]==b.u[t]);
        }
    }
    static Map<String,Object> compare(EvalContextR27 c,PolicySpecR27 p,String build,
                                      Trace actual,Map<String,Object> stats){
        int i=index(p),g=p.meta.generation,start=c.split.selectFrom,end=c.split.selectTo;
        var r=plan(stats,i);
        require(p.fullJson().equals(r.get("formula"))&&p.policyHash().equals(r.get("child")));
        var d=new Direction(origin(stats,c,build,g),i,g);
        var review=header(c,build,g);
        review.put("plan",digest(r));review.put("executed",actual!=null);review.put("scope","EXPOSED_SELECT");
        try(var resource=lease(c,(1L<<20)+900L*c.data.size());
            var common=MatrixCommonR24.open(c.cache.memoryBudgetR31(),p.ast,c.data,p.position,end)){
            var audit=new Audit();
            var main=cut(c,p,end,Cut.FULL,-1,audit,common);
            if(actual!=null)same(actual,main,start,end);
            SelectorTransferR24.capture(stats,review,c,p,actual,main);
            var test=new CircuitControlsR24(c,main,actual!=null&&Boolean.TRUE.equals(row(r.get("bank")).get("confirmed"))
                    &&Boolean.TRUE.equals(row(r.get("tail")).get("passed")));
            review.put("result",test.full.summary());review.put("process",facts(audit));
            boolean joint=true;
            int lost=0,weak=-1;
            var expr=new MatrixExpressionR24(p.ast.kids[0]);
            for(int j=0;j<expr.root;j++){
                CooperativeContinuationR26.poll();
                var reduced=cut(c,p,end,Cut.FULL,j,null);
                var paid=test.add("REMOVE_"+j,reduced,true);
                if(j==expr.left[expr.root]||j==expr.right[expr.root])joint&=paid.contributes();
                var reverse=new CircuitControlsR24.Paid(c.data,reduced,main,start,end);
                if(reverse.contributes()&&reverse.outcomes.net()>lost){
                    lost=reverse.outcomes.net();
                    int branch=j;
                    while(expr.left[branch]>=0)branch=expr.left[branch];
                    weak=branch;
                }
            }
            review.put("transfer",joint);review.put("weak",weak);review.put("lossCost",lost);
            for(Cut cut:Cut.values())if(cut!=Cut.FULL){
                CooperativeContinuationR26.poll();
                var alt=cut(c,p,end,cut,-1,null,MatrixCommonR24.eligible(cut)?common:null);
                var paid=test.add(cut.name(),alt,false);
                if(cut==Cut.FROZEN)require(paid.outcomes.ref==0&&paid.outcomes.available==0);
            }
            if(p.program!=null){
                var fixed=cut(c,CircuitSelectorR24.mass(p),end,Cut.FULL,-1,null);
                var timing=test.add("REFERENCE_CLOCK",fixed,false);
                test.passed&=timing.retimed>0&&timing.triples==0&&timing.outcomes.net()>0;
            }
            var parents=new ArrayList<Object>();
            for(var prior:d.bind(p)){
                var before=cut(c,prior,end,Cut.FULL,-1,null);
                var matched=p.withAst(prior.ast,prior.meta);
                var alt=cut(c,matched,end,Cut.FULL,-1,null);
                test.add("SOURCE_"+parents.size(),alt,true);
                parents.add(Arrays.asList(prior.policyHash(),prior.position,new PolicyContrastR24(before,c).summary(),
                        matched.policyHash()));
            }
            review.put("parents",parents);
            long rules=((Number)row(r.get("predicate")).get("comparisons")).longValue();
            int tries=number(row(r.get("bank")).get("limit"));
            long count=Math.multiplyExact((tries*K+rules)*(expr.root+Cut.values().length+6L),g+1L);
            count=Math.multiplyExact(count,plans(stats).size());
            var calendar=ChronologyControlR24.run(c,main,count);
            review.put("calendar",calendar.audit);review.put("compared",test.distinct);review.put("improved",test.improved);
            review.put("controls",test.controls);
            boolean passed=test.passed&&calendar.passed()&&joint&&audit.trained>0;
            review.put("passed",passed);
            review.put("state",actual==null?"STUDY_ONLY":passed?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
        }
        return review;
    }
    static void measure(Map<String,Object> stats,List<Pending> proposals,EvalContextR27 c,String build){
        if(!stats.containsKey(PLAN))return;
        var reviews=new LinkedHashMap<String,Object>();
        for(int i=0;i<plans(stats).size();i++){
            var receipt=plan(stats,i);
            if(!"PROPOSED".equals(receipt.get("state")))continue;
            Pending found=null;
            for(var p:proposals)if(index(p.spec)==i&&p.spec.policyHash().equals(receipt.get("child"))
                    &&p.spec.fullJson().equals(receipt.get("formula"))){
                require(found==null);found=p;
            }
            require(found!=null);
            boolean paid="BORN".equals(found.state);
            if(paid)require(found.trace!=null);
            Map<String,Object> result;
            if(paid||"DUPLICATE_BEHAVIOR".equals(found.state)||"NO_OP".equals(found.state)){
                result=compare(c,found.spec,build,paid?found.trace:null,stats);
            }else{
                result=header(c,build,found.spec.meta.generation);
                result.put("plan",digest(receipt));result.put("executed",false);
                result.put("passed",false);result.put("state","NOT_EXECUTED");
            }
            result.put("admission",found.state);result.put("reason",found.reason);
            reviews.put(Integer.toString(i),result);
        }
        stats.put(REVIEW,reviews);
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int g,int depth,
                          CreationBudgetR31 paid,String build){
        require(admitted(stats,p.spec,c,g,depth,paid,build)!=null);
        int i=index(p.spec);var saved=row(row(stats.get(REVIEW)).get(Integer.toString(i)));
        require(research(saved)&&Boolean.TRUE.equals(saved.get("executed")));
        var again=FormulaExecutionR24.evaluate(c,p.spec);
        require(again.tau==p.tau&&again.tau==1.);
        if(p.trace!=null)same(again.trace,p.trace,c.split.selectFrom,c.split.selectTo);
        var result=compare(c,p.spec,build,again.trace,stats);
        result.put("admission",p.state);result.put("reason",p.reason);
        require(digest(result).equals(digest(saved)));
        return Boolean.TRUE.equals(saved.get("passed"))?null:OP+i+":NO_RELIABLE_GAIN";
    }
    private MatrixStudyR24(){}
}
