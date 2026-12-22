package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.hash;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.object;
import static com.ethk3.novaonepro.strategyv2.ActionStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/**
 * Early retirements do not reach the halving population. Preserve the
 * actual negative comparison before releasing its trace. The next rule
 * slot may study the time component of a loss, never grant a new name,
 * a family, or credit to the ranking program that failed.
 */
final class ActionRepairR24 {
    static final String FAILURE="actionTimingFailureR24",PANEL="retestedActionR24";
    private static final String ABI="R24_EXPOSED_ACTION_TIME_1";
    private ActionRepairR24(){}
    static Map<?,?> choose(Map<String,Object> stats,List<?> ids,List<?> outcomes,boolean ordinary,int gen){
        if(ordinary&&stats.get(RuleStudyR24.PREVIOUS)!=null&&
                object(stats.get(RuleStudyR24.PREVIOUS)).containsKey(FAILURE))return null;
        // Rotate questions, never sort by hit rate. Vetoed predictions
        // can train a new hypothesis only on the same exposed development set.
        for(int j=0;j<ROLES.size();j++){
            String role=ROLES.get(Math.floorMod(gen+j,ROLES.size()));
            if(stats.get(PAIR+role)==null)continue;
            var verdict=object(stats.get(PAIR+role));var plan=object(stats.get(KEY+role));
            if(!"NO_RELIABLE_GAIN".equals(verdict.get("state")))continue;
            if(!verdict.containsKey("execution"))continue; // pre-upgrade observation
            String child=(String)plan.get("child");int n=ids.indexOf(child);
            if(n<0||n!=ids.lastIndexOf(child)||!BirthCohortR24.STOP.equals(outcomes.get(n)))continue;
            var credit=event(verdict,plan);
            if(credit!=null)return credit;
        }
        return null;
    }
    private static Map<String,Object> event(Map<?,?> verdict,Map<?,?> plan){
        check(validSourcePlan(plan)&&"NO_RELIABLE_GAIN".equals(verdict.get("state"))&&Boolean.FALSE.equals(verdict.get("passed"))
                &&Boolean.FALSE.equals(verdict.get("formal"))&&hash(plan).equals(verdict.get("plan")));
        var arms=(List<?>)verdict.get("controls");check(arms.size()==controls((String)plan.get("role")).length+2);
        var effects=new ArrayList<Object>();boolean loss=false;
        for(int i=0;i<2;i++){
            var item=object(arms.get(i));var counts=object(item.get("exchanges"));
            var pair=object(item.get("paired"));
            check((i==0?"LEFT":"RIGHT").equals(item.get("arm"))&&plan.get(i==0?"left":"right").equals(item.get("id")));
            long rank=number(counts.get("won"))-number(counts.get("lost"));
            long change=number(counts.get("opened"))-number(counts.get("held"));
            double time=number(counts.get("openedHits"))-number(counts.get("heldHits"))-StatsR27.BASE*change;
            check(rank==number(counts.get("rankGain"))&&Math.abs(time-JsonR27.num(counts.get("timeGain")))<1.e-9);
            int common=Math.toIntExact(number(pair.get("valid")));
            check(common==0?rank==0&&time==0:Math.abs(time+rank-common*JsonR27.num(pair.get("meanUtilityDifference")))<1.e-8);
            effects.add(Arrays.asList(rank,time));
            if(rank>0&&time<0)loss=true;
        }
        var e=new LinkedHashMap<String,Object>();
        if(verdict.containsKey("attribution")){
            check(CalendarSplitR24.KEY.equals(verdict.get("attribution")));
            String role=(String)plan.get("role");
            var rows=CalendarSplitR24.nominate(arms,role);
            int direction=CalendarSplitR24.direction(rows,role);
            if(direction==0)return null;
            e.put(CalendarSplitR24.REVIEW,rows);e.put(CalendarSplitR24.CAUSE,direction);
        }else{
            // Never reinterpret an old generation as a two-schedule result.
            // A mixed or partially upgraded panel must not take this branch.
            for(Object arm:arms){
                var a=object(arm);
                check(!a.containsKey("exchanges")||!object(a.get("exchanges")).containsKey(CalendarSplitR24.KEY));
            }
            if(!loss)return null;
        }
        e.put("abi",ABI);e.put("generation",plan.get("generation"));e.put("role",plan.get("role"));
        e.put("formula",verdict.get("executable"));e.put("hash",plan.get("child"));
        e.put("primary",verdict.get("primary"));e.put("secondary",verdict.get("secondary"));
        e.put("plan",hash(plan));e.put("verdict",hash(verdict));e.put("effects",effects);
        e.put("execution",verdict.get("execution"));e.put("formal",false);e.put("seal",hash(e));
        return e;
    }
    private static boolean validSourcePlan(Map<?,?> plan){
        return "PROPOSED".equals(plan.get("state"))&&ActionSetR24.ABI.equals(plan.get("abi"))&&
                Boolean.FALSE.equals(plan.get("formal"))&&ROLES.contains(plan.get("role"));
    }
    static PolicySpecR27[] sources(Map<?,?> e,PolicySpecR27 p){
        var body=new LinkedHashMap<Object,Object>(e);Object seal=body.remove("seal");
        check(hash(body).equals(seal)&&ABI.equals(e.get("abi"))&&Boolean.FALSE.equals(e.get("formal"))
                &&p.policyHash().equals(e.get("hash"))&&p.fullJson().equals(e.get("formula"))&&tracks(p)
                &&number(e.get("generation"))==p.meta.generation&&p.ast.op.equals(e.get("role"))
                &&e.get("execution") instanceof String&&((String)e.get("execution")).matches("[0-9a-f]{64}"));
        CalendarSplitR24.request(e);
        var a=PolicySpecR27.parse((String)e.get("primary"));var b=PolicySpecR27.parse((String)e.get("secondary"));
        var parents=new PolicySpecR27[]{a,b};
        check(validSource(a)&&validSource(b)&&a.position==b.position&&ActionBasisR24.supported(ActionSetR24.path(p.ast))
                &&child(parents,p.meta.generation,p.ast.op,ActionSetR24.path(p.ast)).fullJson().equals(p.fullJson()));
        return parents;
    }
    static void checkOrigin(Map<String,Object> stats,Map<?,?> ticket,PolicySpecR27 p,Object outcome){
        if(!ticket.containsKey(FAILURE)){
            check(outcome!=null&&outcome.equals(ticket.get("outcome")));return;
        }
        var event=object(ticket.get(FAILURE));sources(event,p);
        var expected=event(object(stats.get(PAIR+p.ast.op)),object(stats.get(KEY+p.ast.op)));
        check(BirthCohortR24.STOP.equals(outcome)&&outcome.equals(ticket.get("outcome"))&&expected!=null&&hash(expected).equals(hash(event)));
    }
    // The two parents are evaluated once in each stage. The controls
    // reuse them and invoke independent selector passes. The full
    // cold-read price is included before training. Large comparisons
    // are not a single indivisible model operation.
    static RuleStudyR24.Passes panelPasses(EvalContextR27 c,PolicySpecR27 p,PolicySpecR27[] parents){
        check(ActionSetR24.kind(p.ast.op)&&RuleProgramR24.uses(p)
                &&p.ast.kids[0].equals(parents[0].ast)&&p.ast.kids[1].equals(parents[1].ast));
        long raw=CreationBudgetR31.costUnits(parents[0],1)+CreationBudgetR31.costUnits(parents[1],1)+2048;
        long per=1L+ActionSetR24.units(p.ast.op)+1536+1024+p.program.setCost();
        if(p.program.anchored())per+=2L*ReplayEvaluatorR27.QUANTILE_WINDOW;
        var q=new RuleStudyR24.Passes();
        int t=c.split.trainTo,s=c.split.selectTo;
        boolean innovation=ActionSetR24.transported(p.ast.op);
        boolean response=ActionSetR24.RESPONSE.equals(p.ast.op);
        for(int pass=0;pass<2;pass++){
            q.add(1,raw*t);
            q.add(1,per*t);
            q.add(1,(per-(innovation?InnovationTransportR24.TREE_WORK:0)-(response?ResponseFieldR24.WORK:0))*t);
            q.add(1,(raw+8192)*s);
            for(var cut:controls(p.ast.op)){
                boolean skipTree=innovation&&!InnovationTransportR24.usesTree(cut.mode);
                boolean skipResponse=response&&(cut.mode==ActionSetR24.Cut.CLASS_ONLY||cut.original);
                long removed=cut.assignment?RelationalKernelR24.WORK-AssignmentR24.WORK:0;
                q.add(1,(per-(skipTree?InnovationTransportR24.TREE_WORK:0)-(skipResponse?ResponseFieldR24.WORK:0)-removed)*s);
            }
            q.add(1,ChronologyControlR24.units(c.split.selectSize()));
        }
        if(innovation)check(!InnovationTransportR24.usesTree(ActionSetR24.Cut.CLASS_ONLY)
                &&InnovationTransportR24.usesTree(ActionSetR24.Cut.FULL));
        return q;
    }
    static long panelCost(EvalContextR27 c,PolicySpecR27 p,PolicySpecR27[] parents){
        return panelPasses(c,p,parents).total;
    }
    static void verifyCost(Map<String,Object> panel){
        long units=number(panel.get("units"));check(units>0);
        // Receipts predating operation accounting have only a total.
        if(!panel.containsKey("operations")&&!panel.containsKey("peakUnits"))return;
        int count=5+controls((String)panel.get("role")).length;
        var entries=InductionReadbackR24.list(panel.get("operations"),2*count);
        long total=0,peak=0;
        for(int i=0;i<count;i++){
            long x=number(entries.get(i));
            check(x>0&&x==number(entries.get(i+count)));
            total=Math.addExact(total,Math.multiplyExact(2,x));peak=Math.max(peak,x);
        }
        check(total==units&&peak==number(panel.get("peakUnits")));
    }
    // A successful rule is still provisional. It must independently pass
    // the original ranking gates using the new rule, on all eleven controls.
    static Map<String,Object> panelForRule(EvalContextR27 c,Map<?,?> ticket,PolicySpecR27 proposed,Trace trace,
                                           CreationBudgetR31 paid,boolean reopen){
        return panelForRule(c,ticket,proposed,trace,paid,reopen,0);
    }
    static Map<String,Object> panelForRule(EvalContextR27 c,Map<?,?> ticket,PolicySpecR27 proposed,Trace trace,
                                           CreationBudgetR31 paid,boolean reopen,long previous){
        var initial=PolicySpecR27.parse((String)ticket.get("original"));
        var parents=sources(object(ticket.get(FAILURE)),initial);
        check(proposed.ast.equals(initial.ast)&&RuleStudyR24.tracks(proposed)&&RuleProgramR24.uses(proposed)
                &&proposed.meta.parents.equals(Collections.singletonList(initial.policyHash())));
        var out=new LinkedHashMap<String,Object>();
        out.put("scope","REPEAT_ACTION_CONTROLS");out.put("formal",false);out.put("policy",proposed.policyHash());
        out.put("source",ticket.get("seal"));out.put("passed",false);
        if(ActionSetR24.RESPONSE.equals(proposed.ast.op)||ActionSetR24.PAIRED.equals(proposed.ast.op)||ActionSetR24.RELATION.equals(proposed.ast.op))out.put("role",proposed.ast.op);
        var work=panelPasses(c,proposed,parents);
        out.put("units",work.total);out.put("peakUnits",work.peak);out.put("operations",work.operations);
        if(paid==null||!work.book(paid,reopen,previous)){
            out.put("state","BUDGET_WAIT");return out;
        }
        int[] v=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
        check(v!=null);boolean better=true;
        var held=new ArrayList<Object>();
        try(var ticketLease=lease(c,v[4],proposed.ast.op);var a=c.borrowScoresR24(parents[0],v[4]);
            var b=c.borrowScoresR24(parents[1],v[4])){
            var raw=new double[10*v[4]];
            var full=trial(c,proposed,v[4],a,b,ActionSetR24.Cut.FULL,null,raw,null);
            var base=trial(c,proposed,v[4],a,b,ActionSetR24.PAIRED.equals(proposed.ast.op)?
                    ActionSetR24.Cut.QUADRATIC:ActionSetR24.Cut.CLASS_ONLY,null,raw,null);
            for(int k=1;k<4;k++){
                var fold=ArrivalFitnessR24.range(c,base,full,v[k],v[k+1],v[k+1]);
                held.add(fold.summary());better&=fold.stronger();
            }
        }
        out.put("held",held);out.put("trainGain",better);
        return panel(c,parents,proposed,trace,proposed.meta.generation,out,better);
    }
}
