package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.*;
import static com.ethk3.novaonepro.strategyv2.SurfaceDesignR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.hash;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.object;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;

/**
 * A comparison on exposed development rows. The target and both
 * coordinates have already been nominated. The predictor, its two
 * coefficient regimes, lag map and calibration are fitted progressively.
 * No result in this file may grant qualification or real action.
 */
final class SurfaceStudyR24 {
    static final String KEY="surfaceFitR24_",PAIR="surfaceResultR24_",SCOPE="EXPOSED_RANK_RESEARCH";
    static final List<Cut> CONTROLS=Collections.unmodifiableList(Arrays.asList(
            Cut.NO_LEFT,Cut.NO_RIGHT,Cut.MAIN_ONLY,Cut.JOINT_ONLY,Cut.LAG_ONLY,Cut.NO_LINK,Cut.DENSE_ONLY,Cut.RAW_RESPONSE,Cut.NO_SWAP,Cut.NO_TIME,
            Cut.OTHER,Cut.UNSPLIT,Cut.ON_TIME,Cut.UNCALIBRATED,Cut.FROZEN));
    static final List<Cut> WITH_INTERVAL;
    static {
        var extra=new ArrayList<Cut>(CONTROLS);extra.add(2,Cut.NO_THIRD);extra.add(3,Cut.PAIR_ONLY);
        WITH_INTERVAL=Collections.unmodifiableList(extra);
    }
    static List<Cut> controls(String k){
        if(HankelScreenR24.kind(k))return HankelReviewR24.CONTROLS;
        if(AllocationPolicyR24.kind(k))return AllocationReviewR24.CONTROLS;
        return FactorLawR24.program(k)?FactorLawR24.tests(k):TENSOR.equals(k)?WITH_INTERVAL:CONTROLS;}
    static boolean tracks(PolicySpecR27 p){
        if(p!=null&&p.meta!=null)for(String name:FactorLawR24.ALL)
            if(operator(name).equals(p.meta.operator))return true;
        return false;
    }
    static MemoryBudgetR31.Lease lease(EvalContextR27 c,int end){return lease(c,end,false);}
    // Do not reserve six counterfactual score matrices during TRAIN.
    // Only the SELECT comparison installs RankTape, and neither assignment
    // nor Hankel comparisons use that tape. Keep the ordinary surface,
    // tensor, paths, transient traces and formula replay margin throughout.
    static long peak(int end,boolean program,boolean tape){
        check(end>0&&end<=10000);
        long common=BYTES+TENSOR_BYTES+(program?FactorRulesR24.BYTES:0L)
                +3L*ArrivalPathR24.BYTES+(512L<<10)+1480L*end;
        return tape?common+RankChoiceR24.BYTES+RankTapeR24.MODES.size()*80L*end:common;
    }
    static MemoryBudgetR31.Lease lease(EvalContextR27 c,int end,boolean program){
        return lease(c,end,program,false);
    }
    static long comparisonPeak(int end,boolean program,boolean tape){
        if(!program||!tape)return peak(end,program,tape);
        long bytes=peak(end,program,false);
        for(Cut cut:RankTapeR24.MODES)if(FactorLawR24.shared(cut,true))bytes+=80L*end;
        return bytes;
    }
    private static MemoryBudgetR31.Lease lease(EvalContextR27 c,int end,boolean program,boolean tape){
        var req=c.cache.memoryBudgetR31().tryAcquire("rank-comparison",MemoryBudgetR31.Kind.RESEARCH,
                comparisonPeak(end,program,tape),()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        return req.lease;
    }
    // A renamed or nested copy of a surface cannot first appear via
    // mutation. Existing operators may use whole, unchanged operands
    // from an identified admitted parent at its original position.
    static boolean inherited(PolicySpecR27 s,Map<String,PolicySpecR27> parents){
        if(!present(s.ast))return true;
        if(s.meta==null||s.meta.parents.isEmpty()||tracks(s))return false;
        var known=new HashSet<String>();
        for(String key:s.meta.parents){
            var p=parents.get(key);
            if(p==null||p.position!=s.position||!key.equals(p.policyHash()))continue;
            for(var node:PolicyAstR27.nodes(p.ast))if(kind(node.op))known.add(node.toString());
        }
        for(var node:PolicyAstR27.nodes(s.ast))if(kind(node.op)&&!known.contains(node.toString()))return false;
        return true;
    }
    enum Stop {
        SAME_HASH("与已记录公式相同"),SAME_PROGRAM("执行逻辑重复"),SAME_ACTION("出号行为重复"),
        SAME_PARENT("未改变父代出号"),WAIT("本代剩余预算不足"),INVALID("原出生门拒绝");
        final String text;
        Stop(String text){this.text=text;}
    }
    static Stop stopped(String state,String reason){
        check(reason!=null&&!reason.isEmpty());
        if("DEFERRED_CREATION_BUDGET".equals(state)){
            check(reason.startsWith("R31_CREATION_BUDGET:units="));return Stop.WAIT;
        }
        if("NO_OP".equals(state)){check("SIGNATURE_EQUALS_PARENT".equals(reason));return Stop.SAME_PARENT;}
        if("REJECTED".equals(state))return Stop.INVALID;
        check("DUPLICATE_BEHAVIOR".equals(state));
        if("SAME_POLICY_HASH".equals(reason)||"POLICY_HASH_ALREADY_RECORDED".equals(reason))return Stop.SAME_HASH;
        if("EXECUTABLE_EQUIVALENT_IN_GENERATION".equals(reason)||reason.startsWith("LIBRARY_EXECUTABLE_EQUIVALENT:")
                ||reason.startsWith("EXECUTABLE_EQUIVALENT:"))return Stop.SAME_PROGRAM;
        check(reason.startsWith("LIBRARY_SAME_PROBE_ACTIONS:")||reason.startsWith("JACCARD>=0.95:"));
        return Stop.SAME_ACTION;
    }
    static Map<String,Object> stopped(Map<?,?> plan,Pending p){
        var report=new LinkedHashMap<String,Object>();
        report.put("plan",hash(plan));report.put("formal",false);report.put("scope",SCOPE);
        report.put("state","NOT_EXECUTED");report.put("passed",false);
        report.put("gate",p.state);report.put("stop",stopped(p.state,p.reason).name());
        report.put("reason",p.reason);report.put("policy",p.spec.policyHash());
        return report;
    }
    static Stop verifyStop(Map<?,?> plan,Map<?,?> report){
        check(report.size()==9&&hash(plan).equals(report.get("plan"))&&Boolean.FALSE.equals(report.get("formal"))
                &&SCOPE.equals(report.get("scope"))&&"NOT_EXECUTED".equals(report.get("state"))
                &&Boolean.FALSE.equals(report.get("passed"))&&plan.get("child").equals(report.get("policy"))
                &&report.get("gate") instanceof String&&report.get("reason") instanceof String);
        Stop reason=stopped((String)report.get("gate"),(String)report.get("reason"));
        check(reason.name().equals(report.get("stop")));return reason;
    }
    // Charge one independently interruptible step for the full model
    // with its donors, one for removing fields and one for response and
    // clock interventions. A step is always an integral replay, never
    // part of one run. Reopening before promotion pays the same prices.
    static long[] costs(EvalContextR27 c,PolicySpecR27 s,Design d){
        check(c.split.trainTo==c.split.selectFrom);
        return costs(c.split.trainTo,c.split.selectTo,s,d);
    }
    static long[] costs(int fit,int end,PolicySpecR27 s,Design d){
        check(fit>0&&fit<end&&end<=10000);
        long parent=0;
        for(var p:d.parents())parent+=CreationBudgetR31.costUnits(p,1)+4096;
        long replay=CreationBudgetR31.costUnits(s,1)+3072;
        long plain=replay-RankOddsR24.WORK-RankChoiceR24.WORK;
        if(HankelScreenR24.kind(s.ast.op))return HankelReviewR24.costs(fit,end,parent,replay);
        if(AllocationPolicyR24.kind(s.ast.op))return AllocationReviewR24.costs(fit,end,parent,replay);
        if(FactorLawR24.program(s.ast.op)){
            // Train the complete policy, the unpartitioned predecessor
            // and the old marginal reference. Each counterfactual has
            // independent state unless captured before the partition.
            long predecessor=replay-FactorRulesR24.WORK;
            long study=(parent+replay+predecessor+plain-FactorRulesR24.WORK+16384)*fit;
            long main=(parent+replay+4096+RankChoiceR24.WORK)*end;
            long[] group={0,0,0,ChronologyControlR24.units(end-fit)};
            for(Cut cut:controls(s.ast.op)){
                long charge=FactorLawR24.shared(cut,true)||cut==Cut.FROZEN?3072:
                        (sparse(cut,FactorLawR24.tensor(s.ast.op))?replay:plain)
                        -(FactorLawR24.mode(s.ast.op,cut)==null?FactorRulesR24.WORK:0);
                check(charge>0);
                group[FactorLawR24.group(cut)]+=charge*end;
            }
            return new long[]{study,study,main,group[0],group[1],group[2],group[3],
                    study,main,group[0],group[1],group[2],group[3],replay*end};
        }
        long study=(parent+replay+plain+16384)*fit;
        long main=(parent+replay+4096)*end;
        long ablations=0,timing=ChronologyControlR24.units(end-fit);
        for(Cut cut:controls(s.ast.op)){
            long charge;
            if(RankTapeR24.MODES.contains(cut))charge=3072+(cut==Cut.NO_SWAP?RankChoiceR24.WORK:0);
            else charge=cut==Cut.FROZEN?3072:sparse(cut,TENSOR.equals(s.ast.op))?replay:plain;
            if(field(cut))ablations+=charge*end;
            else timing+=charge*end;
        }
        return new long[]{study,study,main,ablations,timing,study,main,ablations,timing,replay*end};
    }
    static boolean field(Cut cut){
        switch(cut){
            case NO_LEFT:case NO_RIGHT:case NO_THIRD:case PAIR_ONLY:
            case MAIN_ONLY:case JOINT_ONLY:case LAG_ONLY:case NO_LINK:return true;
            default:return false;
        }
    }
    static void verifyCost(Map<?,?> plan,PolicySpecR27 s,Design d,int fit,int end){
        long[] quote=costs(fit,end,s,d);long sum=0;
        check(plan.get("steps") instanceof List);
        var parts=(List<?>)plan.get("steps");check(parts.size()==quote.length);
        for(int i=0;i<quote.length;i++){
            check(number(parts.get(i))==quote[i]);sum=Math.addExact(sum,quote[i]);
        }
        check(number(plan.get("cost"))==sum);
    }
    static boolean reserve(CreationBudgetR31 paid,long[] quotes,Map<String,Object> plan,boolean verify){
        long sum=0,max=0;
        var parts=new ArrayList<Long>();
        for(long n:quotes){check(n>0);parts.add(n);sum=Math.addExact(sum,n);max=Math.max(max,n);}
        plan.put("steps",parts);plan.put("cost",sum);
        if(!paid.quoteR24(sum,max,verify))return false;
        if(verify)return true;
        for(long n:quotes)check(paid.reserveComparisonR24("I13",n));
        return true;
    }
    // All arms use the same dimensions and run serially under one lease.
    // A Trace owns its decisions. It never exposes these borrowed inputs.
    static final class Scratch {
        private final double[] raw,left,right;
        Scratch(int end){
            check(end>0&&end<=10000);
            raw=new double[end*10];left=new double[raw.length];right=new double[raw.length];
        }
        Trace score(EvalContextR27 c,PolicySpecR27 s,int end,Cut cut,Audit a,byte[] rank){
            check(end<=c.split.selectTo&&c.labels==c.data.draws&&end*10==raw.length);
            // Match a newly allocated array even for a path that writes
            // only a suffix or a disabled negative control.
            Arrays.fill(raw,0.);Arrays.fill(left,0.);Arrays.fill(right,0.);
            run(s.ast,c.data,s.position,c.labels,end,raw,left,right,cut,a);
            try(var in=PolicyAstR27.ScopedScoresR31.legacy(raw)){
                if(rank!=null)return ReplayEvaluatorR27.rankedControlR24(s,in,c.data,c.labels,1,c.split.trainFrom,end,rank);
                return ReplayEvaluatorR27.runScopedR31(s,in,c.data,c.labels,1,c.split.trainFrom,end);
            }
        }
    }
    static Trace arm(EvalContextR27 c,PolicySpecR27 s,int end,Cut cut,Audit a,byte[] rank){
        return new Scratch(end).score(c,s,end,cut,a,rank);
    }
    static Trace parent(EvalContextR27 c,PolicySpecR27 s,int fit,int end,byte[] rank){
        check(fit<=c.split.trainTo&&fit<=end&&end<=c.split.selectTo&&c.labels==c.data.draws);
        try(var scores=c.borrowScoresR24(s,end)){
            double tau=ReplayEvaluatorR27.fitTemperatureScopedR31(s,scores,c.labels,c.split.trainFrom,fit,c.data);
            if(rank!=null)return ReplayEvaluatorR27.rankedControlR24(s,scores,c.data,c.labels,tau,c.split.trainFrom,end,rank);
            return ReplayEvaluatorR27.runScopedR31(s,scores,c.data,c.labels,tau,c.split.trainFrom,end);
        }
    }
    static Map<String,Object> detail(Audit a){
        var d=new LinkedHashMap<String,Object>();
        if(a.temporal!=null){d.put("temporal",a.temporal.original);return d;}
        if(a.assignment!=null){d.put("assignment",a.assignment.record());return d;}
        check(a.receipts+a.expired+a.pending+a.cleared==a.contrasts&&a.predictions+a.flat==a.contrasts
                &&a.common<=a.released&&a.released<=a.predictions&&a.usedEdges<=a.edges);
        d.put("inputs",Arrays.asList(a.contrasts,a.withheld,a.predictions,a.flat,a.interactions));
        d.put("settled",Arrays.asList(a.receipts,a.released,a.late,a.pending,a.expired,a.cleared));
        d.put("clocks",Arrays.asList(a.mainChanges,a.jointChanges,a.distinctClocks,a.mainRows,a.jointRows));
        d.put("calibration",Arrays.asList(a.mainScale,a.jointScale));
        d.put("edges",Arrays.asList(a.edges,a.usedEdges));
        if(a.paths!=null)d.put("conditional",a.paths.record());
        if(a.tree!=null){
            var raw=a.tree.record();
            a.factors=FactorSheetR24.read(raw,a.contrasts,a.receipts,a.predictions,a.routing.withheld);
            d.put("factors",raw);
        }
        if(a.routing!=null)d.put("routing",a.routing.record());
        d.put("atoms",Arrays.asList(a.path.pairs,a.path.late,a.path.propagated,a.window.late,a.window.reopened));
        d.put("intervalLate",a.third.late);
        d.put("sameReceipt",Arrays.asList(a.common,a.selectedOther,a.corrected,a.damaged));
        d.put("allForecastLogGain",a.logGain);d.put("allForecastBrierGain",a.brierGain);
        return d;
    }
    static Map<String,Object> foldRecord(ArrivalFitnessR24.Fold f){
        var m=f.summary();m.put("squaredUtilityDelta",f.noise);return m;
    }
    static boolean assess(EvalContextR27 c,Trace child,Trace ref,int[] dates,String id,List<Object> out){
        var note=new LinkedHashMap<String,Object>();
        note.put("reference",id);note.put("scale",ref.temperature);
        boolean pass=true;
        var folds=new ArrayList<Object>();
        for(int k=1;k<=3;k++){
            // The last comparison deliberately uses a later, disjoint veto.
            var f=ArrivalFitnessR24.range(c,ref,child,dates[k],dates[k+1],dates[k+1]);
            folds.add(foldRecord(f));
            pass&=k==3?f.stronger():f.adequate()&&f.value()>0;
        }
        note.put("folds",folds);note.put("passed",pass);out.add(note);return pass;
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,String role,CreationBudgetR31 paid,Map<String,Object> stats){
        return build(c,gen,depth,role,paid,stats,false);
    }
    private static PolicySpecR27 build(EvalContextR27 c,int gen,int depth,String role,CreationBudgetR31 paid,
                                       Map<String,Object> stats,boolean verify){
        if(gen<=0||c.labels!=c.data.draws||stats.get(PREVIOUS)==null)return null;
        var ticket=object(stats.get(PREVIOUS));var choice=select(ticket,c,gen,role);
        if(choice==null)return null;
        var pair=decode(choice);var s=pair.child(role,gen);
        var plan=new LinkedHashMap<String,Object>();stats.put(KEY+role,plan);
        plan.put("abi",ABI);plan.put("generation",gen);plan.put("dataset",c.data.datasetHash);
        plan.put("scope",SCOPE);plan.put("formal",false);plan.put("law",role);
        plan.put("source",ticket.get("seal"));plan.put("key",pair.key);plan.put("shape",pair.family);
        plan.put("parents",s.meta.parents);plan.put("formula",s.fullJson());
        plan.put("matrix",choice.get("matrix"));plan.put("pilots",ticket.get("pilots"));
        boolean allocation=AllocationPolicyR24.kind(role);
        boolean temporal=HankelScreenR24.kind(role);
        if(temporal){
            plan.put(AllocationPilotR24.PROBES,ticket.get(AllocationPilotR24.PROBES));
            plan.put(HankelScreenR24.PROBES,ticket.get(HankelScreenR24.PROBES));
            plan.put(HankelScreenR24.PAPER,choice.get(HankelScreenR24.PAPER));
        }else if(allocation){
            plan.put(AllocationPilotR24.PROBES,ticket.get(AllocationPilotR24.PROBES));
            plan.put(AllocationPilotR24.FIELD,choice.get(AllocationPilotR24.FIELD));
        }
        if(!BirthGateR27.fitsR24(s.ast,depth)||!BirthGateR27.candidateContract(s).ok){
            plan.put("state","CONTRACT");return null;
        }
        plan.put("until",c.split.selectTo);
        if(!reserve(paid,costs(c,s,pair),plan,verify)){plan.put("state","BUDGET_WAIT");return null;}
        int[] cuts=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
        check(cuts!=null);
        plan.put("bounds",Arrays.asList(cuts[0],cuts[1],cuts[2],cuts[3],cuts[4]));
        try(var lease=lease(c,cuts[4],temporal||allocation||FactorLawR24.program(role))){
            var scratch=new Scratch(cuts[4]);
            double[] a=scratch.left,b=scratch.right;
            fields(c,pair,cuts[1],a,b);
            var design=probe(c,pair,cuts[0],cuts[1],role,a,b,third(c,pair,cuts[1]));
            check(hash(design.record()).equals(hash(choice.get("matrix"))));
            if(temporal){
                var earned=HankelScreenR24.screen(c,pair,cuts[0],cuts[1])[HankelScreenR24.index(role)].proof();
                check(hash(earned).equals(hash(choice.get(HankelScreenR24.PAPER))));
            }else if(allocation){
                var earned=AllocationPilotR24.screen(c,pair,cuts[0],cuts[1])[AllocationPilotR24.index(role)].proof();
                check(hash(earned).equals(hash(choice.get(AllocationPilotR24.FIELD))));
            }
            var report=new Audit();var child=scratch.score(c,s,cuts[4],Cut.FULL,report,null);
            if(temporal)check(report.temporal.retained(object(plan.get(HankelScreenR24.PAPER))));
            var comparators=new ArrayList<Object>();plan.put("train",comparators);
            boolean good=true;
            if(temporal){
                for(Cut cut:HankelReviewR24.TRAIN){
                    CooperativeContinuationR26.poll();
                    good&=assess(c,child,scratch.score(c,s,cuts[4],cut,null,null),cuts,cut.name(),comparators);
                }
            }else{
                Cut first=allocation?Cut.NO_WORD:Cut.LAG_ONLY;
                good=assess(c,child,scratch.score(c,s,cuts[4],first,null,null),cuts,first.name(),comparators);
                if(allocation)good&=assess(c,child,scratch.score(c,s,cuts[4],Cut.OLD_SURFACE,null,null),cuts,Cut.OLD_SURFACE.name(),comparators);
                if(FactorLawR24.program(role))
                    good&=assess(c,child,scratch.score(c,s,cuts[4],Cut.NO_RULES,null,null),cuts,Cut.NO_RULES.name(),comparators);
            }
            for(var p:pair.parents())good&=assess(c,child,parent(c,p,cuts[1],cuts[4],null),cuts,p.policyHash(),comparators);
            plan.put("learning",detail(report));plan.put("trainGain",good);
            // A failed training arm is visible for attribution. It has
            // an unconditional veto in the selection step below.
            plan.put("child",s.policyHash());plan.put("state","PROPOSED");
            return s;
        }
    }
    static PolicySpecR27[] admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,
                                    int gen,int depth,CreationBudgetR31 paid){
        if(!tracks(s)||!kind(s.ast.op)||stats.get(KEY+s.ast.op)==null||!operator(s.ast.op).equals(s.meta.operator))return null;
        String role=s.ast.op;
        var plan=object(stats.get(KEY+role));
        if(!"PROPOSED".equals(plan.get("state"))||!s.policyHash().equals(plan.get("child")))return null;
        var cold=new LinkedHashMap<String,Object>();cold.put(PREVIOUS,stats.get(PREVIOUS));
        var next=build(c,gen,depth,role,paid,cold,true);
        if(next==null||!s.fullJson().equals(next.fullJson())||!hash(plan).equals(hash(cold.get(KEY+role))))return null;
        return decode(select(object(stats.get(PREVIOUS)),c,gen,role)).parents();
    }
    static boolean same(EvalContextR27 c,Trace x,Trace y){
        if(x.position!=y.position||x.to!=y.to||x.to!=c.split.selectTo)return false;
        for(int i=c.split.selectFrom;i<x.to;i++){
            if(x.skipped[i]!=y.skipped[i])return false;
            if(x.skipped[i])continue;
            if(x.act[i]!=y.act[i]||x.hit[i]!=y.hit[i]||x.pHit[i]!=y.pHit[i]||x.pActual[i]!=y.pActual[i]
                    ||ActionStudyR24.mask(x,i)!=ActionStudyR24.mask(y,i)||x.u[i]!=y.u[i])return false;
        }
        return true;
    }
    static boolean inactive(Cut cut,Audit a){
        // Exact no-effect controls have to be accounted for. An inactive
        // clock or edge cannot be attributed a gain. A required donor,
        // a change of mechanism, or a marginal removal never has this
        // exception, even if it reproduces all three predictions.
        if(a.temporal!=null)return HankelReviewR24.inactive(cut,a.temporal);
        if(a.assignment!=null)return AllocationReviewR24.inactive(cut,a.assignment);
        return cut==Cut.ON_TIME&&a.path.late+a.window.late+a.third.late==0
                ||cut==Cut.UNSPLIT&&a.mainChanges+a.jointChanges==0&&a.paths.resets==0
                ||cut==Cut.NO_LINK&&a.usedEdges==0&&a.paths.changed==0
                ||cut==Cut.DENSE_ONLY&&a.paths.changed==0
                ||cut==Cut.NO_SWAP&&a.routing.disagreements==0
                ||cut==Cut.NO_TIME&&a.routing.softened==0
                ||a.factors!=null&&a.factors.inactive(cut);
    }
    static boolean contrast(EvalContextR27 c,Trace child,PolicyContrastR24 full,Trace ref,byte[] rank,
                            String name,Cut cut,Audit a,List<Object> arms){
        var quality=new PolicyContrastR24(ref,c);
        var pair=new PolicyContrastR24.Pair(child,ref,c);
        var difference=ActionStudyR24.exchanges(c,child,ref,rank);
        check(Math.abs(JsonR27.num(difference.get("timeGain"))+JsonR27.num(difference.get("rankGain"))-pair.gain)<1.e-8);
        var q=ArrivalFitnessR24.range(c,ref,child,c.split.selectFrom,c.split.selectTo,c.split.selectTo);
        boolean gain=PermutationSearchR24.advantage(full,quality,pair)&&q.stronger()
                &&full.longestLoss<=quality.longestLoss&&full.hits*(long)quality.actions>quality.hits*(long)full.actions
                &&full.brier*quality.available<quality.brier*full.available
                &&number(difference.get("won"))>number(difference.get("lost"));
        String state=gain?"PAIRED_GAIN":"NO_PAIRED_GAIN";
        boolean negative=cut==Cut.FROZEN;
        if(negative){check(quality.available==0&&quality.actions==0&&!gain);state="FROZEN_EMPTY";}
        boolean unused=inactive(cut,a)&&same(c,child,ref);
        if(unused){check(!gain);state="INACTIVE_IDENTICAL";}
        var m=new LinkedHashMap<String,Object>();
        m.put("arm",name);m.put("tau",ref.temperature);m.put("state",state);m.put("gain",gain);
        m.put("control",quality.summary());m.put("paired",pair.summary());m.put("quality",foldRecord(q));
        m.put("exchanges",difference);arms.add(m);return gain||negative||unused;
    }
    // Count new comparisons, including retired alternative tests.
    // Legacy receipts were issued under the three-law catalog.
    static long attempts(int gen,int arms,long pilots,FactorSheetR24 factors){
        long costs=factors==null?LAWS.size()*pilots:
                Math.addExact(FactorLawR24.CATALOG.size()*pilots,2L*factors.trials);
        return Math.multiplyExact(gen+1L,Math.addExact(arms+1L,costs));
    }
    static int group(Cut cut,boolean program){
        return program?FactorLawR24.group(cut):field(cut)?0:1;
    }
    static Map<String,Object> compare(Map<String,Object> stats,EvalContextR27 c,String role,PolicySpecR27 s,Trace t){
        var plan=object(stats.get(KEY+role));var report=new LinkedHashMap<String,Object>();
        report.put("plan",hash(plan));report.put("formal",false);report.put("scope",SCOPE);
        check(t!=null&&s!=null);
        check(tracks(s)&&role.equals(s.ast.op)&&s.fullJson().equals(plan.get("formula"))
                &&s.policyHash().equals(plan.get("child"))&&t.temperature==1&&t.position==s.position);
        int gen=s.meta.generation;
        var prior=object(stats.get(PREVIOUS));var selected=select(prior,c,gen,role);
        var pair=decode(selected);check(pair.child(role,gen).fullJson().equals(s.fullJson()));
        var full=new PolicyContrastR24(t,c);report.put("full",full.summary());
        boolean pass=Boolean.TRUE.equals(plan.get("trainGain"))&&full.actions>0
                &&100L*full.hits>=35L*full.actions&&100L*full.actions>=15L*full.opportunities
                &&full.longestLoss<=CertificateGateR27.MAX_LOSS_STREAK;
        int end=c.split.selectTo;var arms=new ArrayList<Object>();
        boolean program=FactorLawR24.program(role);
        boolean allocation=AllocationPolicyR24.kind(role);
        boolean temporal=HankelScreenR24.kind(role);
        HankelBookR24 book;
        FactorSheetR24 factors;
        AllocationPolicyR24.Audit assignment;
        try(var lease=lease(c,end,program||allocation||temporal,!allocation&&!temporal)){
            var scratch=new Scratch(end);
            Audit a=new Audit();if(!allocation&&!temporal)a.tape=new RankTapeR24(end,program);
            var duplicate=scratch.score(c,s,end,Cut.FULL,a,null);
            check(same(c,t,duplicate));report.put("learning",detail(a));
            assignment=a.assignment;check(allocation==(assignment!=null));
            book=a.temporal;check(temporal==(book!=null));
            if(temporal){
                check(book.retained(object(plan.get(HankelScreenR24.PAPER))));
                pass&=book.improved();
            }
            else if(allocation)pass&=AllocationReviewR24.improved(assignment);
            else pass&=a.interactions>0&&a.corrected>a.damaged&&a.logGain>0&&a.brierGain>=0;
            factors=a.factors;check(program==(factors!=null));
            if(program)pass&=factors.improved();
            var ranks=new byte[end];
            for(var p:pair.parents()){
                Trace base=parent(c,p,c.split.trainTo,end,ranks);
                pass&=contrast(c,t,full,base,ranks,p.policyHash(),null,a,arms);
            }
            for(int phase=0;phase<(temporal?controls(role).size():allocation?8:program?4:2);phase++){
                CooperativeContinuationR26.poll();
                for(Cut cut:controls(role)){
                    if((temporal?controls(role).indexOf(cut):allocation?AllocationReviewR24.group(cut):group(cut,program))!=phase)continue;
                    CooperativeContinuationR26.poll();
                    Trace ref;
                    if(!temporal&&!allocation&&FactorLawR24.shared(cut,program)){
                        try(var in=PolicyAstR27.ScopedScoresR31.legacy(a.tape.stream(cut))){
                            ref=ReplayEvaluatorR27.rankedControlR24(s,in,c.data,c.labels,1,c.split.trainFrom,end,ranks);
                        }
                    }else ref=scratch.score(c,s,end,cut,null,ranks);
                    pass&=contrast(c,t,full,ref,ranks,cut.name(),cut,a,arms);
                }
            }
        }
        long attempts=temporal?HankelReviewR24.attempts(gen,arms.size(),plan,book):
                allocation?AllocationReviewR24.attempts(gen,arms.size(),plan,assignment):
                attempts(gen,arms.size(),number(plan.get("pilots")),factors);
        var chronology=ChronologyControlR24.run(c,t,attempts);pass&=chronology.passed();
        report.put("controls",arms);report.put("calendar",chronology.audit);
        report.put("passed",pass);report.put("state",pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
        return report;
    }
    static void measure(Map<String,Object> stats,List<Pending> pending,EvalContextR27 c){
        for(String role:FactorLawR24.ALL){
            if(stats.get(KEY+role)==null||!"PROPOSED".equals(object(stats.get(KEY+role)).get("state")))continue;
            var plan=object(stats.get(KEY+role));
            Pending found=null;
            for(Pending p:pending)if(tracks(p.spec)&&role.equals(p.spec.ast.op)
                    &&operator(role).equals(p.spec.meta.operator)&&p.spec.fullJson().equals(plan.get("formula"))){
                check(found==null);found=p;
            }
            check(found!=null&&found.spec.policyHash().equals(plan.get("child")));
            if("BORN".equals(found.state)){
                check(found.trace!=null);stats.put(PAIR+role,compare(stats,c,role,found.spec,found.trace));
            }else stats.put(PAIR+role,stopped(plan,found));
        }
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid){
        String role=p.spec.ast.op;var plan=object(stats.get(KEY+role));var report=object(stats.get(PAIR+role));
        check(tracks(p.spec)&&operator(role).equals(p.spec.meta.operator)&&hash(plan).equals(report.get("plan"))
                &&p.spec.policyHash().equals(plan.get("child"))&&Boolean.FALSE.equals(report.get("formal"))
                &&SCOPE.equals(report.get("scope"))&&report.get("passed") instanceof Boolean);
        check(kind(role)&&role.equals(plan.get("law"))&&ABI.equals(plan.get("abi"))
                &&SCOPE.equals(plan.get("scope"))&&Boolean.FALSE.equals(plan.get("formal"))
                &&"PROPOSED".equals(plan.get("state"))&&p.spec.fullJson().equals(plan.get("formula"))
                &&gen==number(plan.get("generation"))&&gen==p.spec.meta.generation
                &&c.data.datasetHash.equals(plan.get("dataset"))&&number(plan.get("until"))==c.split.selectTo
                &&(Boolean.TRUE.equals(report.get("passed"))?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN").equals(report.get("state")));
        var prior=object(stats.get(PREVIOUS));
        var d=decode(select(prior,c,gen,role));
        check(d.child(role,gen).fullJson().equals(p.spec.fullJson())&&prior.get("seal").equals(plan.get("source")));
        verifyCost(plan,p.spec,d,c.split.trainTo,c.split.selectTo);
        if(!Boolean.TRUE.equals(report.get("passed")))return p.spec.meta.operator+":NO_RELIABLE_GAIN";
        check(Boolean.TRUE.equals(plan.get("trainGain"))&&admitted(stats,p.spec,c,gen,depth,paid)!=null);
        var fresh=FormulaExecutionR24.evaluate(c,p.spec);
        check(fresh.tau==p.tau&&(p.trace==null||same(c,p.trace,fresh.trace)));
        check(hash(report).equals(hash(compare(stats,c,role,p.spec,fresh.trace))));
        return null;
    }
    private SurfaceStudyR24(){}
}
