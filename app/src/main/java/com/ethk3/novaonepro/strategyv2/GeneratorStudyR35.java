package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** Prospective comparison of two research generators. Same parent, seed
 * and work ceiling. The first actual lottery slot is chosen in advance,
 * even if it is empty or rejected. A delayed evaluation can use only an
 * unopened, complete future development calendar. It cannot certify a
 * policy, advance a formal experiment or consult the confirmation labels. */
final class GeneratorStudyR35 {
    static final String KEY="generatorStudyR35",PRIOR="generatorPendingR35";
    static final String ABI="FIRST_MUTATION_PAIR_64X4_1";
    static final int BLOCK=64,BLOCKS=4,N=BLOCK*BLOCKS;
    private static final String BUDGET="R35_MUTATION_COMPARISON";
    private GeneratorStudyR35(){}
    private static void check(boolean ok){if(!ok)throw new IllegalStateException("R35_GENERATOR_STUDY");}
    private static int integer(Object x){return Math.toIntExact(((Number)x).longValue());}
    private static long value(Map<?,?> m,String k){return ((Number)m.get(k)).longValue();}
    private static String hash(Object o){return StatsR27.sha256(ABI+JsonR27.write(o));}
    private static void poll(){CooperativeContinuationR26.poll();}
    private static List<Object> freeze(Object row){return Arrays.asList(row,hash(row));}
    @SuppressWarnings("unchecked")
    static Map<String,Object> reopen(Object raw){
        var page=(List<?>)raw;
        check(page.size()==2&&hash(page.get(0)).equals(page.get(1)));
        return (Map<String,Object>)page.get(0);
    }
    /** Bind the original draw values and visibility times. The dataset hash
     * itself is expected to change when new records arrive. */
    private static String prefix(ReplayDatasetR27 d,int end){
        String head="R35_VISIBLE_DEVELOPMENT";
        for(int i=0;i<end;i+=128){
            poll();
            var rows=new ArrayList<Object>();
            for(int j=i;j<Math.min(i+128,end);j++)
                rows.add(Arrays.asList(d.issues[j],d.ordinals[j],d.draws[j],d.openTimeR31[j],d.knownAtR31[j],
                        d.readerAbiR31[j],d.knowledgeScopeR31[j],d.provenanceRecordedR31[j]));
            head=StatsR27.sha256(head+JsonR27.write(rows));
        }
        return head;
    }
    /** A single trial owns its next 256 fresh ordinals until they mature.
     * A change of source, a gap, exhaustion or a lost comparison closes
     * that reservation permanently. There is no sliding retry window. */
    static Object carry(Map<String,Object> stats){
        Object page=stats.get(KEY);
        if(page==null)return null;
        var report=reopen(page);
        var next=new LinkedHashMap<String,Object>();
        for(String name:Arrays.asList("reservedThrough","pending","head","strikes","restore","count"))
            if(report.containsKey(name))next.put(name,report.get(name));
        return freeze(next);
    }

    private static Map<String,Object> program(EvalContextR27 ctx,PolicySpecR27 child,String op){
        var row=new LinkedHashMap<String,Object>();
        row.put("op",op);
        if(child==null){
            row.put("status","EMPTY");return row;
        }
        row.put("program",child.fullJson());row.put("policy",child.policyHash());
        row.put("structure",FormulaIdentityR341.structure(child));
        row.put("operator",child.meta==null?null:child.meta.operator);
        row.put("position",child.position);
        row.put("cost",CreationBudgetR31.costUnits(child,ctx.split.selectTo));
        return row;
    }
    private static PolicySpecR27 decode(Map<?,?> arm){
        var s=PolicySpecR27.parse((String)arm.get("program"));
        check(s.policyHash().equals(arm.get("policy"))&&s.position==integer(arm.get("position"))
                &&FormulaIdentityR341.structure(s).equals(arm.get("structure")));
        return s;
    }
    private static void fit(EvalContextR27 ctx,Map<String,Object> arm,int depth){
        var s=decode(arm);
        var gate=new BirthGateR27(ctx.cache,ctx.split.trainTo);
        gate.setMaxDepth(depth);
        var admission=gate.checkCandidate(s);
        if(!admission.ok){
            arm.put("status",admission.code());arm.put("reason",admission.detail);
            return;
        }
        double tau=ctx.temperature(s);
        var trained=ctx.selectTrace(s,tau);
        check(trained.to==ctx.split.selectTo&&trained.temperature==tau);
        int actions=0,samples=0;
        for(int i=ctx.split.selectFrom;i<trained.to;i++){
            if(!trained.skipped[i])samples++;
            if(trained.act[i])actions++;
        }
        arm.put("tau",Double.toHexString(tau));arm.put("terms",samples);
        arm.put("actions",actions);arm.put("probe",hash(admission.signature));
        arm.put("status",samples<200?"LIMITED_DEVELOPMENT":"FIT");
    }

    private static boolean pay(CreationBudgetR31 budget,long parent,long cap){
        if(!budget.quoteR24(Math.addExact(parent,Math.multiplyExact(2,cap)),Math.max(parent,cap),false))return false;
        check(budget.reserveComparisonR24(BUDGET,parent));
        for(int i=0;i<2;i++)check(budget.reserveComparisonR24(BUDGET,cap));
        return true;
    }

    /** Keep the true first call. It is never exchanged for a mutation that
     * happened to survive. The paired generator uses its own random stream
     * and cannot modify the continuing search or its research cursor. */
    @SuppressWarnings("unchecked")
    static String enroll(Map<String,Object> out,EvalContextR27 ctx,CreationBudgetR31 budget,int g,
                         String source,IdeaFamilyR27.Context idea,OperatorBudgetR24 draws){
        if(draws.trials.isEmpty())return "NO_DRAW";
        if(((Number)draws.record.get("explorationMass")).doubleValue()==0)return "RESTRICTED_FIRST_ALLOCATION";
        if(Boolean.TRUE.equals(draws.record.get("unassistedFixedDistribution"))
                &&!Boolean.TRUE.equals(draws.record.get("responseApplied")))return "FIXED_UNCHANGED";
        if(ctx.split.trainSize()<BirthGateR27.PROBE)return "TRAIN_PREFIX_INCOMPLETE";
        var first=draws.trials.get(0);
        PolicySpecR27 ancestor=draws.firstParentR35;
        if(ancestor==null||BoardProgramR24.root(ancestor))return "PARENT_UNAVAILABLE";
        long seed=value(first,"rngBefore");
        var attempt=new LinkedHashMap<String,Object>();
        attempt.put("source",source);attempt.put("dataset",ctx.data.datasetHash);attempt.put("generation",g);
        attempt.put("selection",ctx.split.describe());attempt.put("rng",seed);
        attempt.put("trial",first);attempt.put("weights",draws.probabilities.clone());
        attempt.put("fixed",MutationOpsR27.defaultWeights());attempt.put("budgetVersion",draws.record.get("pickHash"));
        attempt.put("parent",program(ctx,ancestor,"PARENT"));
        out.put("attempt",attempt);
        var paired=new IdeaFamilyR27.Context();
        paired.maxDepth=idea.maxDepth;paired.generation=g;
        paired.leafWeight=new TreeMap<>(idea.leafWeight);paired.derivedLeaves=new ArrayList<>(idea.derivedLeaves);
        paired.evaluation=ctx;
        // Measured pruning may itself run a variable number of paid
        // ablations. Never replay those outside its original study budget.
        if("M_PRUNE".equals(first.get("picked"))||"M_PRUNE".equals(first.get("fixedPick")))
            return "SEPARATE_PRUNE_BUDGET";
        var fixedSeed=new StatsR27.SplitMix(seed);
        var trialSeed=new StatsR27.SplitMix(seed);
        String left=MutationOpsR27.pick(MutationOpsR27.defaultWeights(),fixedSeed);
        String right=MutationOpsR27.pick(draws.probabilities,trialSeed);
        check(left.equals(first.get("fixedPick"))&&right.equals(first.get("picked"))&&fixedSeed.state==trialSeed.state);
        if(left.equals(right))return "SAME_DRAW";
        PolicySpecR27 fixed=MutationOpsR27.mutate(ancestor,left,fixedSeed,paired,null);
        PolicySpecR27 proposed=MutationOpsR27.mutate(ancestor,right,trialSeed,paired,null);
        var baseline=program(ctx,fixed,left);
        var candidate=program(ctx,proposed,right);
        attempt.put("baseline",baseline);attempt.put("adaptive",candidate);
        if(!Objects.equals(first.get("proposal"),candidate.get("policy")))return "ACTUAL_PRODUCER_CHANGED";
        if(fixed==null||proposed==null)return "INCOMPLETE_PAIR";
        if(!right.equals(candidate.get("operator"))||!left.equals(baseline.get("operator")))return "FALLBACK_PRODUCER";
        if(fixed.position!=proposed.position||fixed.position!=ancestor.position)return "DIFFERENT_TARGET";
        if(baseline.get("structure").equals(candidate.get("structure")))return "SAME_STRUCTURE";
        var parent=(Map<String,Object>)attempt.get("parent");
        long cap=Math.max(value(baseline,"cost"),value(candidate,"cost"));
        attempt.put("chargePerArm",cap);
        if(!pay(budget,value(parent,"cost"),cap))return "OVER_BUDGET";
        for(var arm:Arrays.asList(parent,baseline,candidate)){
            poll();fit(ctx,arm,paired.maxDepth);
        }
        for(var arm:Arrays.asList(parent,baseline,candidate))
            if(!"FIT".equals(arm.get("status")))return "NOT_TRAINED";
        if(candidate.get("probe").equals(baseline.get("probe"))||
                candidate.get("probe").equals(parent.get("probe")))return "NO_BEHAVIOR_CHANGE";
        var d=ctx.data;
        long last=d.ordinals[d.size()-1],start=last+1;
        if(out.containsKey("reservedThrough"))start=Math.max(start,value(out,"reservedThrough")+1);
        attempt.put("from",start);attempt.put("through",Math.addExact(start,N-1));
        attempt.put("visible",ctx.split.selectTo);attempt.put("throughAtBirth",last);
        attempt.put("prefix",prefix(d,ctx.split.selectTo));
        attempt.put("models",ctx.cache.sourceForCreditR35(ctx.split.selectTo));
        attempt.put("schema",ABI);attempt.put("runtime",FrozenConfirmationR30.currentSemantics());
        out.put("reservedThrough",value(attempt,"through"));
        out.put("pending",freeze(attempt));out.remove("attempt");
        return "FROZEN";
    }

    static final class Scores{
        final ReplayEvaluatorR27.Trace trace;
        final int[] per=new int[BLOCKS];
        int actions,hits,longest,seen;
        double loss,brier,logLoss,calibration;
        final List<Object> tape=new ArrayList<>();
        Scores(ReplayEvaluatorR27.Trace t,int from){
            trace=t;int streak=0;
            double[] error=new double[10];
            for(int k=0;k<N;k++){
                if(k%BLOCK==0)poll();
                int r=from+k;
                double value=t.lossR35(r);
                if(!Double.isFinite(value)){tape.add(null);continue;}
                seen++;loss+=value;
                if(t.pActual[r]>0)logLoss-=Math.log(t.pActual[r]);else logLoss=Double.POSITIVE_INFINITY;
                if(t.act[r]){
                    per[k/BLOCK]++;actions++;
                    hits+=t.hit[r];
                    streak=t.hit[r]==0?streak+1:0;
                    longest=Math.max(streak,longest);
                    double delta=t.pHit[r]-t.hit[r];
                    brier+=delta*delta;
                    error[Math.min(9,(int)(t.pHit[r]*10))]+=delta;
                }
                tape.add(Arrays.asList(Double.toHexString(value),t.signature(r),
                        t.act[r]?Double.toHexString(t.pHit[r]):null,t.act[r]?(int)t.hit[r]:null));
            }
            for(double e:error)calibration+=Math.abs(e);
        }
        Map<String,Object> record(){
            var m=new LinkedHashMap<String,Object>();
            m.put("seen",seen);m.put("actions",actions);m.put("hits",hits);m.put("longest",longest);
            m.put("actionsPerBlock",per.clone());m.put("brier",seen==0?null:loss/seen);
            m.put("zeroProbability",!Double.isFinite(logLoss));
            m.put("logLoss",seen>0&&Double.isFinite(logLoss)?logLoss/seen:null);
            m.put("actionBrier",actions==0?null:brier/actions);
            m.put("ece",actions==0?null:calibration/actions);
            m.put("tape",hash(tape));return m;
        }
    }
    private static Scores scores(EvalContextR27 ctx,Map<?,?> info,int from){
        var s=decode(info);
        double tau=Double.valueOf((String)info.get("tau"));
        check(tau>0&&Double.isFinite(tau)&&"FIT".equals(info.get("status")));
        var t=ctx.selectTrace(s,tau);
        check(t.to==ctx.split.selectTo&&t.auditFrom==ctx.split.selectFrom&&t.auditFrom<=from&&from+N<=t.to);
        return new Scores(t,from);
    }
    private static boolean better(Map<String,Object> out,String key,Scores prior,Scores candidate,long first,int from){
        var pairs=new ResearchGainR30R1(first,first+N-1,BLOCK,BLOCKS,N);
        int both=0,commonFailures=0,rescues=0,lost=0,different=0;
        for(int i=0;i<N;i++){
            int r=from+i;
            var a=prior.trace;var b=candidate.trace;
            double x=a.lossR35(r),y=b.lossR35(r);
            if(!Double.isFinite(x)||!Double.isFinite(y))continue;
            pairs.add(first+i,x,y);
            if(a.signature(r)!=b.signature(r))different++;
            if(a.act[r]&&b.act[r]){
                both++;
                if(a.hit[r]==0&&b.hit[r]==0)commonFailures++;
                if(a.hit[r]<b.hit[r])rescues++;
                if(a.hit[r]>b.hit[r])lost++;
            }
        }
        var m=new LinkedHashMap<String,Object>();
        var e=pairs.estimate();var blocks=pairs.blocks();
        m.put("contract",e.analysisContractHash);m.put("gain",e.meanBlockGain);m.put("lower",e.lower95);
        m.put("upper",e.upper95);m.put("issues",e.evaluatedIssues);m.put("blocks",blocks);
        m.put("both",both);m.put("missed",commonFailures);m.put("rescued",rescues);
        m.put("lost",lost);m.put("different",different);out.put(key,m);
        if(!e.supported()||e.lower95<=0||e.evaluatedIssues!=N||different==0)return false;
        for(var block:blocks)if(((Number)block.get("meanGain")).doubleValue()<=0)return false;
        return true;
    }

    static String review(Map<String,Object> record,Map<String,Object> trial,EvalContextR27 ctx,
                         String source,int g,CreationBudgetR31 budget,HoldoutLedgerR27 ledger){
        long first=value(trial,"from"),last=value(trial,"through");
        check(last-first+1==N&&first>value(trial,"throughAtBirth")&&g>value(trial,"generation"));
        if(!ABI.equals(trial.get("schema"))||!source.equals(trial.get("source"))||
                !FrozenConfirmationR30.currentSemantics().equals(trial.get("runtime")))return "SOURCE_CHANGED";
        var d=ctx.data;var split=ctx.split;
        int observed=integer(trial.get("visible"));
        if(ctx.labels!=d.draws||observed>split.selectTo)return "SOURCE_ROLLED_BACK";
        if(d.ordinals[split.selectTo-1]<last)return "WAIT_FUTURE";
        int from=SplitR27.firstAtLeast(d.ordinals,first);
        if(from<split.selectFrom||from+N>split.selectTo||d.ordinals[from]!=first||d.ordinals[from+N-1]!=last)
            return "INCOMPLETE_OR_OUTSIDE_SELECT";
        for(int r=from;r<from+N;r++){
            long block=SplitR27.blockOf(d.ordinals[r]);
            if(!SplitR27.SELECT.equals(split.role(r))||!d.causal.label(r))return "INVALID_DEVELOPMENT_ROW";
            if(ledger.exposures(block)>0||ledger.controlExposures(block)>0)return "PRIOR_CONFIRMATION";
        }
        if(!prefix(d,observed).equals(trial.get("prefix"))
                ||!ctx.cache.sourceForCreditR35(observed).equals(trial.get("models")))return "PREFIX_CHANGED";
        var a=(Map<?,?>)trial.get("baseline");var b=(Map<?,?>)trial.get("adaptive");var p=(Map<?,?>)trial.get("parent");
        long ac=CreationBudgetR31.costUnits(decode(a),split.selectTo);
        long bc=CreationBudgetR31.costUnits(decode(b),split.selectTo);
        long pc=CreationBudgetR31.costUnits(decode(p),split.selectTo);
        if(!pay(budget,pc,Math.max(ac,bc)))return "REPLAY_OVER_BUDGET";
        record.put("cost",Arrays.asList(pc,ac,bc));record.put("chargePerArm",Math.max(ac,bc));
        var control=scores(ctx,a,from);var candidate=scores(ctx,b,from);var parent=scores(ctx,p,from);
        record.put("fixedScore",control.record());record.put("adaptiveScore",candidate.record());
        record.put("parentScore",parent.record());record.put("from",first);record.put("through",last);
        boolean vsControl=better(record,"versusFixed",control,candidate,first,from);
        boolean vsParent=better(record,"versusParent",parent,candidate,first,from);
        if(control.seen!=N||candidate.seen!=N||parent.seen!=N)return "INCOMPLETE_TRACE";
        if(!vsControl||!vsParent)return "NO_STABLE_GAIN";
        if(candidate.actions<control.actions||100*candidate.actions<30*N||100*candidate.actions>60*N)
            return "COVERAGE_REGRESSION";
        if(candidate.longest>control.longest||control.actions==0||
                candidate.calibration/candidate.actions>control.calibration/control.actions||
                candidate.brier/candidate.actions>control.brier/control.actions||
                !Double.isFinite(candidate.logLoss)||candidate.logLoss>control.logLoss)return "RISK_REGRESSION";
        if(bc>ac)return "COST_REGRESSION";
        return "DEVELOPMENT_SUPPORTED";
    }

    /** A measured regression can reduce the next research proposal mass,
     * never disable an operator or change a formal gate. Two later rounds
     * restore exploration without erasing the failed experiment. */
    static boolean restoreFixed(Object prior,String source,int generation){
        if(prior==null)return false;
        var restore=(List<?>)reopen(prior).get("restore");
        return restore!=null&&integer(restore.get(0))==generation&&source.equals(restore.get(1));
    }

    static Map<String,Double> response(Object prior,String source,int g){
        if(prior==null)return Collections.emptyMap();
        var state=reopen(prior);
        if(!state.containsKey("strikes"))return Collections.emptyMap();
        var result=new TreeMap<String,Double>();
        for(var row:((Map<?,?>)state.get("strikes")).entrySet()){
            var trial=(List<?>)row.getValue();
            int age=g-integer(trial.get(1));
            if(source.equals(trial.get(2))&&integer(trial.get(0))>=2&&age>=2&&age<=3)
                result.put((String)row.getKey(),.5);
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static void settle(Map<String,Object> out,Map<String,Object> report,Map<String,Object> trial,
                               String reason,String source,int g){
        report.put("status",reason);report.put("trial",out.remove("pending"));
        boolean measured=Arrays.asList("NO_STABLE_GAIN","COVERAGE_REGRESSION","RISK_REGRESSION",
                "COST_REGRESSION","DEVELOPMENT_SUPPORTED").contains(reason);
        boolean positive="DEVELOPMENT_SUPPORTED".equals(reason);
        report.put("decision",positive?"KEEP_CHALLENGER_FOR_REPLICATION":"RESTORE_FIXED");
        report.put("defaultChanged",false);
        if(!positive)out.put("restore",Arrays.asList(g+1,source,hash(trial)));
        if(measured){
            String op=(String)((Map<?,?>)trial.get("adaptive")).get("op");
            var failures=new TreeMap<String,Object>();
            if(out.containsKey("strikes"))failures.putAll((Map<String,Object>)out.get("strikes"));
            var old=(List<?>)failures.get(op);
            int n=old==null||!source.equals(old.get(2))?0:integer(old.get(0));
            failures.put(op,Arrays.asList(positive?0:Math.min(2,n+1),g,source,hash(trial)));
            out.put("strikes",failures);
        }
        out.put("closed",report);
        out.put("count",1L+((Number)out.getOrDefault("count",0L)).longValue());
        out.put("head",hash(Arrays.asList(out.get("head"),report)));
    }

    static void advance(Map<String,Object> stats,EvalContextR27 c,CreationBudgetR31 budget,
                        int g,String source,IdeaFamilyR27.Context idea,OperatorBudgetR24 draws,
                        HoldoutLedgerR27 ledger,List<PolicySpecR27> seats){
        if(c.labels!=c.data.draws||c.split.selectSize()<=0)return;
        Object prior=stats.get(PRIOR);
        var out=new LinkedHashMap<String,Object>();
        if(prior!=null)out.putAll(reopen(prior));
        out.remove("restore");
        out.put("generation",g);out.put("source",source);
        out.put("role",SplitR27.SELECT);out.put("canAuthorize",false);
        try(var room=budget.protectReplayR24(c.split.selectSize(),seats)){
            if(out.containsKey("pending")){
                var trial=reopen(out.get("pending"));
                var report=new LinkedHashMap<String,Object>();
                String result=review(report,trial,c,source,g,budget,ledger);
                if(!"WAIT_FUTURE".equals(result))settle(out,report,trial,result,source,g);
            }
            String state=out.containsKey("pending")?"WAIT_FUTURE":enroll(out,c,budget,g,source,idea,draws);
            out.put("status",state);
            if(Arrays.asList("OVER_BUDGET","NOT_TRAINED","PARENT_UNAVAILABLE","ACTUAL_PRODUCER_CHANGED",
                    "FALLBACK_PRODUCER","INCOMPLETE_PAIR","NO_BEHAVIOR_CHANGE").contains(state))
                out.put("restore",Arrays.asList(g+1,source,hash(out.get("attempt"))));
            if("NO_DRAW".equals(state)&&!Boolean.TRUE.equals(draws.record.get("unassistedFixedDistribution")))
                out.put("restore",Arrays.asList(g+1,source,draws.record.get("pickHash")));
        }
        stats.put(KEY,freeze(out));stats.remove(PRIOR);
    }
}
