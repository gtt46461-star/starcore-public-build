package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/** A separate, paid opportunity to change an action rule. Prediction,
 * K3 and lineage stay bound to the source. A rule is never counted as
 * a new forecast family, nor does it inherit a parent's qualification. */
final class RuleStudyR24 {
    static final String OP="M_CONDITIONAL_RULE_R24",KEY="conditionalInductionR24",PAIR="conditionalControlR24",
            PREVIOUS="priorRuleSearchR24",NEXT="ruleSearchR24",ABI="R24_LOGIC_2";
    private static final int RECENT=32;
    private RuleStudyR24(){}
    static boolean tracks(PolicySpecR27 p){return p!=null&&p.meta!=null&&OP.equals(p.meta.operator);}
    private static boolean allowed(PolicySpecR27 p){
        return p!=null&&p.meta!=null&&p.ast.modelPositions==0&&p.position!=0&&!SetIntersectionPolicyR30.exact(p)
                &&BirthGateR27.candidateContract(p).ok&&new FormulaMechanismR24(p).substantive
                &&RouteGuardR24.reject(p.ast)==null;
    }
    private static String axis(PolicySpecR27 p){
        var f=new FormulaMechanismR24(p);
        return hash(Arrays.asList(f.idea,p.rule.name()));
    }
    static long cost(EvalContextR27 c,PolicySpecR27 p){
        int t=c.split.trainTo,s=c.split.selectTo;
        // Three independent formation prefixes and three complete TRAIN
        // streams, including cold admission and a positive reread. Each
        // held pair uses a single scoped stream. The two SELECT control
        // panels each use one more. Charge two temperatures separately
        // and two complete child evaluations including their own fits.
        long scoring=CreationBudgetR31.costUnits(p,10*t+4*s);
        // Even when all selectors share the same logits their histories,
        // chronology, predicates, counterfactual masks and outcomes do not.
        long decisions=2048L*(9L*t+14L*s);
        long geometry=ChoiceGeometryR24.MAX_WORK*(3L*t+5L*s);
        return scoring+decisions+geometry+3L*(RuleInductionR24.WORK+4096+InvariantRuleR24.WORK)*t+
                2L*ChronologyControlR24.units(c.split.selectSize());
    }
    // Quote consecutive real passes as separate operations. An entire
    // experiment may be larger than a slice. A single stream may not.
    // Book nothing until both the largest operation and the aggregate
    // fit. A cold proof must reopen the recorded work without recharging.
    static final class Passes {
        final List<Long> operations=new ArrayList<>();
        long total,peak;
        void add(int count,long units){
            check(count>0&&units>0);
            for(int i=0;i<count;i++){
                total=Math.addExact(total,units);
                peak=Math.max(peak,units);operations.add(units);
            }
        }
        boolean book(CreationBudgetR31 paid,boolean replay,long already){
            if(!paid.quoteR24(total,peak,replay))return false;
            if(replay)return Math.addExact(already,total)<=paid.spentThisGeneration();
            for(long step:operations)check(paid.reserveComparisonR24("I13",step));
            return true;
        }
    }
    static Passes operations(EvalContextR27 c,PolicySpecR27 p,boolean repair){
        var q=new Passes();
        int t=c.split.trainTo,s=c.split.selectTo;
        q.add(10,CreationBudgetR31.costUnits(p,t));q.add(4,CreationBudgetR31.costUnits(p,s));
        q.add(9,2048L*t);q.add(14,2048L*s);
        q.add(3,(long)ChoiceGeometryR24.MAX_WORK*t);q.add(5,(long)ChoiceGeometryR24.MAX_WORK*s);
        q.add(3,(RuleInductionR24.WORK+4096L)*t);
        q.add(3,InvariantRuleR24.WORK*t);
        q.add(2,ChronologyControlR24.units(c.split.selectSize()));
        check(q.total==cost(c,p));
        if(repair){
            q.add(3,CreationBudgetR31.costUnits(p,t));q.add(3,CreationBudgetR31.costUnits(p,s));
            var cuts=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,t);
            if(cuts!=null){
                q.add(3,(RuleTensorR24.WORK+MaskRepairR24.WORK)*cuts[1]);
                long calendar=2L*ReplayEvaluatorR27.QUANTILE_WINDOW+128;
                q.add(3,calendar*t);q.add(3,calendar*s);
            }
        }
        return q;
    }
    private static List<?> recent(Map<?,?> data){
        var entries=(List<?>)data.get("recent");check(entries!=null&&entries.size()<=RECENT);
        for(Object item:entries){
            var e=(List<?>)item;
            check(e.size()==3&&e.get(0) instanceof String&&e.get(1) instanceof String&&number(e.get(2))>=0);
        }
        return entries;
    }
    private static int excluded(List<?> history,String group){
        for(int i=history.size()-1;i>=0;i--){
            var row=(List<?>)history.get(i);
            if(row.get(0).equals(group))return Math.toIntExact(number(row.get(2)));
        }
        return 0;
    }
    // Recency only allocates a research question. No model is preferred
    // because its later hit rate happened to be high. Outcomes are bound
    // to the previous cohort, including a rejected or retired parent.
    static void nominate(Map<String,Object> stats,SuccessiveHalvingR27.Result r,EvalContextR27 c,int gen){
        if(c.labels!=c.data.draws||c.split.trainSize()<800||stats.get(BirthCohortR24.KEY)==null)return;
        var cohort=object(stats.get(BirthCohortR24.KEY));
        var ids=(List<?>)stats.get("birthPolicyHashes");
        var outcomes=(List<?>)cohort.get("outcomes");
        var history=new ArrayList<Object>();
        if(stats.get(PREVIOUS)!=null)history.addAll(recent(object(stats.get(PREVIOUS))));
        if(stats.get(KEY)!=null&&stats.get(PREVIOUS)!=null){
            var plan=object(stats.get(KEY));var prior=object(stats.get(PREVIOUS));
            if(plan.containsKey("available")){
                int skip=0;
                if(plan.containsKey("code")&&(stats.get(PAIR)==null||
                        !Boolean.TRUE.equals(object(stats.get(PAIR)).get("passed"))))
                    skip=Math.toIntExact(number(((List<?>)plan.get("code")).get(0)));
                history.add(Arrays.asList(prior.get("axis"),prior.get("strategy"),skip));
                if(history.size()>RECENT)history.remove(0);
            }
        }
        PolicySpecR27 selection=null;
        int best=Integer.MAX_VALUE,slot=-1;
        String tie=null;
        ActionDriftR24 chosenDrift=null;
        for(var group:Arrays.asList(r.survivors,r.retired))for(var item:group){
            CooperativeContinuationR26.poll();
            var p=item.spec;
            if(item.trace==null||!allowed(p))continue;
            String id=p.policyHash();
            int i=ids.indexOf(id);
            if(i<0||ids.lastIndexOf(id)!=i||outcomes.get(i)==null)continue;
            String family=axis(p),mechanism=new FormulaMechanismR24(p).strategy;
            int score=0;
            for(int j=0;j<history.size();j++){
                var row=(List<?>)history.get(j);
                if(row.get(0).equals(family))score+=2*(j+1);
                if(row.get(1).equals(mechanism))score+=j+1;
            }
            String order=hash(Arrays.asList(gen,id));
            var drift=ActionDriftR24.observe(c,item.trace);
            if(drift!=null&&!drift.selection)drift=null;
            // Keep the rotation across unrelated families. Within an
            // equally fresh group prefer the question with observed
            // selection slippage. A hash can only break a remaining tie.
            if(selection==null||score<best||score==best&&(
                    drift!=null&&chosenDrift==null||
                    (drift==null)==(chosenDrift==null)&&order.compareTo(tie)<0)){
                selection=p;slot=i;best=score;tie=order;chosenDrift=drift;
            }
        }
        var failure=ActionRepairR24.choose(stats,ids,outcomes,selection!=null,gen);
        if(failure!=null){
            selection=PolicySpecR27.parse((String)failure.get("formula"));slot=ids.indexOf(selection.policyHash());
            ActionRepairR24.sources(failure,selection);
            check(slot>=0&&allowed(selection)&&BirthCohortR24.STOP.equals(outcomes.get(slot)));
        }
        if(selection==null)return;
        var m=new LinkedHashMap<String,Object>();
        m.put("abi",ABI);m.put("dataset",c.data.datasetHash);m.put("split",c.split.describe());
        m.put("generation",gen);m.put("formal",false);m.put("build",cohort.get("build"));
        m.put("index",slot);m.put("outcome",outcomes.get(slot));m.put("cohort",cohort.get("digest"));
        m.put("hash",selection.policyHash());m.put("original",selection.fullJson());
        var mechanism=new FormulaMechanismR24(selection);
        m.put("axis",axis(selection));m.put("strategy",mechanism.strategy);m.put("taxonomy",mechanism.taxonomy);
        m.put("recent",history);m.put("exclude",excluded(history,axis(selection)));
        if(failure!=null)m.put(ActionRepairR24.FAILURE,failure);
        else if(chosenDrift!=null)m.put(ActionDriftR24.KEY,chosenDrift.values());
        m.put("seal",hash(m));stats.put(NEXT,m);
    }
    private static PolicySpecR27 decode(Map<?,?> ticket,EvalContextR27 c,int gen){
        var body=new LinkedHashMap<Object,Object>(ticket);
        var seal=body.remove("seal");
        check(hash(body).equals(seal)&&ABI.equals(ticket.get("abi"))&&Boolean.FALSE.equals(ticket.get("formal"))
                &&gen-1==number(ticket.get("generation"))&&c.data.datasetHash.equals(ticket.get("dataset"))
                &&c.split.describe().equals(ticket.get("split")));
        PolicySpecR27 p=PolicySpecR27.parse((String)ticket.get("original"));
        check(allowed(p)&&p.policyHash().equals(ticket.get("hash"))&&p.fullJson().equals(ticket.get("original"))
                &&axis(p).equals(ticket.get("axis"))&&FormulaMechanismR24.replay(p,
                        ticket.containsKey("taxonomy")?ticket.get("taxonomy"):FormulaMechanismR24.KEY).strategy.equals(ticket.get("strategy"))
                &&excluded(recent(ticket),axis(p))==number(ticket.get("exclude")));
        if(ticket.containsKey(ActionDriftR24.KEY)){
            check(!ticket.containsKey(ActionRepairR24.FAILURE)&&ActionDriftR24.read(ticket.get(ActionDriftR24.KEY)).selection);
        }
        if(ticket.containsKey(ActionRepairR24.FAILURE)){
            var failure=object(ticket.get(ActionRepairR24.FAILURE));
            ActionRepairR24.sources(failure,p);
            check(number(failure.get("generation"))==gen-1&&BirthCohortR24.STOP.equals(ticket.get("outcome")));
        }
        return p;
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(NEXT)==null)return null;
        var note=object(stats.get(NEXT));
        if(!c.data.datasetHash.equals(note.get("dataset"))||!c.split.describe().equals(note.get("split"))||
                !build.equals(note.get("build")))return null;
        var s=decode(note,c,gen);var cohort=object(stats.get(BirthCohortR24.KEY));
        var ids=(List<?>)stats.get("birthPolicyHashes");
        int i=Math.toIntExact(number(note.get("index")));
        check(i>=0&&i<ids.size()&&ids.get(i).equals(s.policyHash())&&build.equals(cohort.get("build"))
                &&note.get("cohort").equals(cohort.get("digest"))&&note.get("cohort").equals(BirthCohortR24.digest(ids,cohort)));
        ActionRepairR24.checkOrigin(stats,note,s,((List<?>)cohort.get("outcomes")).get(i));
        return note;
    }
    private static PolicySpecR27 child(PolicySpecR27 p,int gen,RuleProgramR24 logic,double rate){
        var m=new PolicySpecR27.Meta("I13",OP,Collections.singletonList(p.policyHash()),gen,gen,
                "保留原始十分类预测，用训练段的误差关系推导出手条件");
        return p.withProgram(logic,rate,m);
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,CreationBudgetR31 paid,Map<String,Object> stats){
        return build(c,gen,paid,stats,false);
    }
    private static PolicySpecR27 build(EvalContextR27 c,int gen,CreationBudgetR31 paid,Map<String,Object> stats,boolean replay){
        if(stats.get(PREVIOUS)==null||c.labels!=c.data.draws||c.split.trainSize()<800||c.split.selectSize()<200)
            return null;
        var ticket=object(stats.get(PREVIOUS));
        var parent=decode(ticket,c,gen);
        var plan=new LinkedHashMap<String,Object>();stats.put(KEY,plan);
        plan.put("abi",ABI);plan.put("dataset",c.data.datasetHash);plan.put("split",c.split.describe());
        plan.put("generation",gen);plan.put("ticket",ticket.get("seal"));plan.put("formal",false);
        plan.put("scope","EXPOSED_RULE_COMPARISON");plan.put("parent",parent.policyHash());
        if(ticket.containsKey(ActionRepairR24.FAILURE)){
            var f=object(ticket.get(ActionRepairR24.FAILURE));
            plan.put("timingRepair",f.get("seal"));plan.put("effects",f.get("effects"));
            int requested=CalendarSplitR24.request(f);
            if(requested!=0){
                if(ActionSetR24.PAIRED.equals(f.get("role")))plan.put("role",ActionSetR24.PAIRED);
                if(ActionSetR24.RELATION.equals(f.get("role")))plan.put("role",ActionSetR24.RELATION);
                plan.put(CalendarSplitR24.CAUSE,requested);
                plan.put(CalendarSplitR24.REVIEW,f.get(CalendarSplitR24.REVIEW));
            }
        }
        plan.put("family",ticket.get("strategy"));plan.put("previousRule",parent.rule.name());
        var scheduled=operations(c,parent,ticket.containsKey(ActionRepairR24.FAILURE));
        if(ticket.containsKey(ActionDriftR24.KEY)){
            scheduled.add(3,CreationBudgetR31.costUnits(parent,c.split.trainTo));
            scheduled.add(3,CreationBudgetR31.costUnits(parent,c.split.selectTo));
        }
        long units=scheduled.total;
        plan.put("units",units);plan.put("operations",scheduled.operations);plan.put("peakUnits",scheduled.peak);
        if(!scheduled.book(paid,replay,0)){
            plan.put("state","BUDGET_WAIT");return null;
        }
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                (768L<<10)+InvariantRuleR24.BYTES+1920L*c.data.size()+SetMotionR24.bytes(c.data.size())+(ticket.containsKey(ActionRepairR24.FAILURE)?RuleTensorR24.BYTES+MaskRepairR24.BYTES:0),
                ()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease){
            if(ticket.containsKey(ActionRepairR24.FAILURE)){
                var observed=FormulaExecutionR24.evaluate(c,parent);
                var proof=FormulaExecutionR24.measure(c,parent,gen-1,observed.trace);
                check(proof!=null&&proof.proof.equals(object(ticket.get(ActionRepairR24.FAILURE)).get("execution")));
                plan.put("verifiedExecution",proof.proof);
            }
            if(ticket.containsKey(ActionDriftR24.KEY)){
                var observed=FormulaExecutionR24.evaluate(c,parent);
                ActionDriftR24.verify(ticket.get(ActionDriftR24.KEY),c,observed.trace);
                var evidence=FormulaExecutionR24.measure(c,parent,gen-1,observed.trace);
                check(evidence!=null);
                plan.put("verifiedExecution",evidence.proof);
                plan.put(ActionDriftR24.KEY,ticket.get(ActionDriftR24.KEY));
            }
            int[] v=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
            if(v==null){plan.put("state","NO_VISIBLE_PREFIX");return null;}
            plan.put("cuts",Arrays.asList(v[0],v[1],v[2],v[3],v[4]));
            // Use the registered scale, not a fit that already read the
            // remaining TRAIN responses. Ordinary fitted deployment is
            // compared separately at exactly the parent's temperature.
            double tau=parent.temperature;
            var first=ReplayEvaluatorR27.ruleTrainR24(parent,c,tau,v[1]);
            var examples=RuleInductionR24.examples(c.data,first,v[0],v[1]);
            int avoid=Math.toIntExact(number(ticket.get("exclude")));
            boolean repair=ticket.containsKey(ActionRepairR24.FAILURE);
            var free=repair?new LinkedHashMap<String,Object>():plan;
            var logic=RuleInductionR24.learn(examples,avoid,free);
            // If marginal proposals cannot support a tree, ask a
            // different question about conditional, repeatable effects.
            // No retry on later TRAIN controls or on SELECT. Never apply
            // this alternate to an anchored mask-repair experiment.
            if(!repair&&logic==null)logic=InvariantRuleR24.learn(examples,avoid,plan);
            if(repair){
                check(parent.rule==PolicySpecR27.Rule.SCORE_QUANTILE
                        &&parent.rate==OpportunityClockR24.RATE);
                if(logic==null)logic=RuleTensorR24.learn(examples,avoid,free);
                // This is still a charged control if the two forecasts
                // prescribe exactly the same set on the formation rows.
                plan.put("unrestricted",free);
                plan.put("available",examples.size());
                plan.put("comparisons",number(free.get("comparisons")));
                var correction=MaskRepairR24.learn(examples,avoid,plan);
                // A directional question cannot silently revert to an
                // unrestricted selector if its local effect had no support.
                if(correction!=null||plan.containsKey(CalendarSplitR24.CAUSE))logic=correction;
                if(logic!=null){plan.put("code",logic.code());plan.put("depth",logic.depth());}
            }
            if(logic==null){plan.put("state","NO_SUPPORTED_CONDITION");return null;}
            // Charge the additional arm exactly when a local repair
            // and a free tree both exist. A failed reservation blocks
            // the proposal. No counterfactual can be skipped to admit it.
            if(logic.anchored()&&free.containsKey("code")){
                var extra=new Passes();
                extra.add(3,CreationBudgetR31.costUnits(parent,c.split.selectTo));
                extra.add(3,(ChoiceGeometryR24.MAX_WORK+2048L)*c.split.selectTo);
                plan.put("freeControlUnits",extra.total);plan.put("freeControlOperations",extra.operations);
                if(!extra.book(paid,replay,units)){
                    plan.put("state","BUDGET_WAIT");return null;
                }
            }
            if(parent.program!=null&&parent.program.toString().equals(logic.toString())){
                plan.put("state","UNCHANGED_RULE");return null;
            }
            if(logic.usesTriples()){
                var reduced=new LinkedHashMap<String,Object>();
                var alternate=RuleInductionR24.learn(examples,avoid,reduced,false);
                plan.put("withoutGeometry",reduced);
                plan.put("comparisons",Math.toIntExact(number(plan.get("comparisons"))+number(reduced.get("comparisons"))));
                check(alternate==null||!alternate.usesTriples());
            }
            int selected=0;for(var x:examples)if(logic.choose(x.inputs,x.act))selected++;
            check(selected>0&&selected<examples.size());
            // Fixed before touching the three held intervals. Used only
            // for count planning by the unchanged qualification path.
            var trial=child(parent,gen,logic,selected/(double)examples.size());
            if(!BirthGateR27.candidateContract(trial).ok){plan.put("state","CONTRACT");return null;}
            check(!FormulaIdentityR341.graphChangeR24(parent,trial)&&trial.ast.equals(parent.ast));
            plan.put("child",trial.policyHash());plan.put("trainingRate",trial.rate);
            Trace a,b;
            check(v[4]==c.split.trainTo);
            try(var stream=new ReplayEvaluatorR27.RulePassR24(c,parent,tau,true)){
                a=stream.apply(parent);b=stream.apply(trial);
                check(stream.uses()==2);
                plan.put("trainSelectors",stream.uses());
            }
            List<Object> folds=new ArrayList<>();boolean ready=true;
            var changes=new ArrayList<Object>();
            if(repair)plan.put("maskChanges",changes);
            for(int j=1;j<4;j++){
                var proof=new RuleInductionR24.Fold(c.data,a,b,v[j],v[j+1]);
                folds.add(proof.report());ready&=proof.stronger();
                if(repair){
                    var delta=MaskRepairR24.changes(c.data,a,b,v[j],v[j+1]);
                    changes.add(delta);ready&=Boolean.TRUE.equals(delta.get(4));
                }
            }
            plan.put("held",folds);plan.put("trainGain",ready);plan.put("state","PROPOSED");
            return trial;
        }
    }
    static PolicySpecR27 admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,int gen,
                                  CreationBudgetR31 paid){
        if(!tracks(s)||!RuleProgramR24.uses(s)||stats.get(PREVIOUS)==null||stats.get(KEY)==null)return null;
        var plan=object(stats.get(KEY));
        if(!"PROPOSED".equals(plan.get("state"))||!s.policyHash().equals(plan.get("child")))return null;
        var fresh=new LinkedHashMap<String,Object>();fresh.put(PREVIOUS,stats.get(PREVIOUS));
        var reread=build(c,gen,paid,fresh,true);
        if(reread==null||!reread.fullJson().equals(s.fullJson())||!hash(plan).equals(hash(fresh.get(KEY))))return null;
        return decode(object(stats.get(PREVIOUS)),c,gen);
    }
    // Same forecast on the same opportunities. Common actions have
    // exactly zero difference by construction. Evaluate the signed
    // change in utility on the symmetric difference of the two masks.
    private static boolean compareMask(ReplayEvaluatorR27.RulePassR24 stream,
                                       PolicySpecR27 base,Trace trial,PolicyContrastR24 full,
                                       EvalContextR27 c,String name,List<Object> arms){
        return compareMask(stream,base,trial,full,c,name,arms,null);
    }
    private static boolean compareMask(ReplayEvaluatorR27.RulePassR24 stream,
                                       PolicySpecR27 base,Trace trial,PolicyContrastR24 full,
                                       EvalContextR27 c,String name,List<Object> arms,Map<String,Object> repair){
        var p=stream.apply(base);
        var control=new PolicyContrastR24(p,c);
        var pair=new PolicyContrastR24.Pair(trial,p,c);
        var fold=new RuleInductionR24.Fold(c.data,p,trial,c.split.selectFrom,c.split.selectTo);
        check(full.available==control.available&&full.logLoss==control.logLoss&&full.brier==control.brier);
        int added=0,extra=0,avoided=0,dropped=0;
        for(int t=c.split.selectFrom;t<c.split.selectTo;t++){
            if(p.skipped[t]||trial.skipped[t])continue;
            if(trial.act[t]&&!p.act[t]){added++;extra+=trial.hit[t];}
            if(!trial.act[t]&&p.act[t]){avoided++;dropped+=p.hit[t];}
        }
        check(added+avoided==pair.distinct&&pair.delta==0);
        boolean good=fold.stronger()&&pair.valid>=200&&pair.distinct>=30&&pair.gain>0&&full.net>control.net
                &&100L*full.actions>=15L*full.opportunities&&full.hits*(long)control.actions>=control.hits*(long)full.actions
                &&(full.opportunities<PolicyContrastR24.WINDOW||full.blocks>0&&full.blocks==control.blocks
                    &&full.worst>=StatsR27.BASE&&full.worst>=control.worst);
        if(repair!=null){
            var changes=MaskRepairR24.changes(c.data,p,trial,c.split.selectFrom,c.split.selectTo);
            repair.put("maskChanges",changes);
            good&=Boolean.TRUE.equals(changes.get(4));
        }
        var a=new LinkedHashMap<String,Object>();
        a.put("control",name);a.put("id",base.policyHash());a.put("added",added);a.put("addedWins",extra);
        a.put("avoided",avoided);a.put("avoidedWins",dropped);a.put("samePredictions",true);
        a.put("paired",pair.summary());a.put("old",control.summary());a.put("changed",fold.report());
        a.put("gain",good);arms.add(a);return good;
    }
    private static Map<String,Object> compare(Map<String,Object> stats,EvalContextR27 c,PolicySpecR27 child,Trace trace,
                                              CreationBudgetR31 paid,boolean reopen){
        var result=new LinkedHashMap<String,Object>();var plan=object(stats.get(KEY));
        result.put("plan",hash(plan));result.put("formal",false);result.put("scope","EXPOSED_RULE_COMPARISON");
        if(trace==null){result.put("passed",false);result.put("state","NOT_EXECUTED");return result;}
        int gen=Math.toIntExact(number(plan.get("generation")));
        var parent=decode(object(stats.get(PREVIOUS)),c,gen);
        check(tracks(child)&&child.policyHash().equals(plan.get("child"))&&trace.temperature==c.temperature(parent));
        var quality=new PolicyContrastR24(trace,c);result.put("full",quality.summary());
        boolean good=Boolean.TRUE.equals(plan.get("trainGain"))&&quality.actions>0&&
                100L*quality.hits>=35L*quality.actions&&quality.longestLoss<=CertificateGateR27.MAX_LOSS_STREAK;
        List<Object> arms=new ArrayList<>();
        boolean repair=plan.containsKey(MaskRepairR24.KEY);
        try(var stream=new ReplayEvaluatorR27.RulePassR24(c,parent,trace.temperature,false)){
            good&=compareMask(stream,parent,trace,quality,c,"PARENT",arms,repair?result:null);
            if(repair){
                var unrestricted=object(plan.get("unrestricted"));
                if(child.program.anchored()&&unrestricted.containsKey("code")){
                    var alternative=RuleProgramR24.parse(unrestricted.get("code"));
                    var free=parent.withProgram(alternative,child.rate,parent.meta);
                    good&=compareMask(stream,free,trace,quality,c,"FREE_RULE",arms);
                }
            }
            var mass=parent.withSelector(parent.position,PolicySpecR27.Rule.SCORE_QUANTILE,0,
                    OpportunityClockR24.RATE,parent.meta);
            if(!parent.policyHash().equals(mass.policyHash()))good&=compareMask(stream,mass,trace,quality,c,"ROLLING_MASS",arms);
            if(child.program.usesTriples()){
                var reduced=object(plan.get("withoutGeometry"));
                if(reduced.get("code")!=null){
                    var alternate=RuleProgramR24.parse(reduced.get("code"));
                    check(!alternate.usesTriples());
                    var simple=parent.withProgram(alternate,child.rate,parent.meta);
                    if(!simple.policyHash().equals(parent.policyHash()))
                        good&=compareMask(stream,simple,trace,quality,c,"WITHOUT_GEOMETRY",arms);
                }
            }
            if(child.program.depth()>1){
                // Both orientations. Never choose the easier counterfactual.
                int root=child.program.code().get(0);
                for(int sign=0;sign<2;sign++){
                    var one=new RuleProgramR24(root,-1-sign,-2+sign);
                    var stump=parent.withProgram(one,child.rate,parent.meta);
                    good&=compareMask(stream,stump,trace,quality,c,"ROOT_ONLY_"+sign,arms);
                }
            }
            check(stream.uses()==arms.size());
            result.put("selectionSelectors",stream.uses());
        }
        result.put("arms",arms);
        var chrono=ChronologyControlR24.run(c,trace,
                (1L+number(plan.get("comparisons"))+arms.size())*(gen+1L));
        good&=chrono.passed();result.put("calendar",chrono.audit);
        var ticket=object(stats.get(PREVIOUS));
        check(ticket.containsKey(ActionRepairR24.FAILURE)==plan.containsKey("timingRepair"));
        if(good&&ticket.containsKey(ActionRepairR24.FAILURE)){
            long prior=number(plan.get("units"));
            if(plan.containsKey("freeControlUnits"))prior=Math.addExact(prior,number(plan.get("freeControlUnits")));
            var panel=ActionRepairR24.panelForRule(c,ticket,child,trace,paid,reopen,prior);
            result.put(ActionRepairR24.PANEL,panel);
            good=Boolean.TRUE.equals(panel.get("passed"));
        }
        result.put("state",good?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");result.put("passed",good);
        return result;
    }
    static void measure(Map<String,Object> stats,List<Pending> trials,EvalContextR27 c){
        measure(stats,trials,c,null);
    }
    static void measure(Map<String,Object> stats,List<Pending> trials,EvalContextR27 c,CreationBudgetR31 paid){
        if(stats.get(KEY)==null||!"PROPOSED".equals(object(stats.get(KEY)).get("state")))return;
        Pending winner=null;
        for(var p:trials)if("BORN".equals(p.state)&&tracks(p.spec)){check(winner==null&&p.trace!=null);winner=p;}
        stats.put(PAIR,compare(stats,c,winner==null?null:winner.spec,winner==null?null:winner.trace,paid,false));
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,CreationBudgetR31 paid){
        var plan=object(stats.get(KEY));var result=object(stats.get(PAIR));
        check(hash(plan).equals(result.get("plan"))&&tracks(p.spec)&&gen==number(plan.get("generation"))
                &&p.spec.policyHash().equals(plan.get("child"))&&Boolean.FALSE.equals(result.get("formal")));
        if(!Boolean.TRUE.equals(result.get("passed")))return OP+":NO_RELIABLE_GAIN";
        check(admitted(stats,p.spec,c,gen,paid)!=null);
        var fresh=FormulaExecutionR24.evaluate(c,p.spec);
        var actual=FormulaExecutionR24.measure(c,p.spec,gen,fresh.trace);
        check(p.tau==fresh.tau&&actual!=null);
        if(p.trace!=null){
            var before=FormulaExecutionR24.measure(c,p.spec,gen,p.trace);
            check(before!=null&&before.proof.equals(actual.proof));
        }
        check(hash(result).equals(hash(compare(stats,c,p.spec,fresh.trace,paid,true))));
        return null;
    }
}
