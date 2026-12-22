package com.ethk3.novaonepro.strategyv2;

import java.io.IOException;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PathInductionR24.*;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/**
 * One experiment per eligible mechanism in each turn. No claim of
 * evidence across generations: these records are for exposed selection.
 * The standard four-way split, birth checks and formal authority apply.
 */
final class PathStudyR24 {
    static final String PLAN="pathOriginsR24",RESULT="pathOutcomesR24",PREVIOUS="pathFeedbackR24";
    static final String VERSION="ORTHOGONAL_ARCHIVE_1";
    static final PathMarketR24.Cut[] ARMS={PathMarketR24.Cut.SHORT,PathMarketR24.Cut.LONG,
            PathMarketR24.Cut.NO_COMPETITION,PathMarketR24.Cut.ON_TIME};
    static final PathMarketR24.Cut[] TRANSFER_ARMS={PathMarketR24.Cut.SHORT,PathMarketR24.Cut.LONG,
            PathMarketR24.Cut.NO_COMPETITION,PathMarketR24.Cut.ON_TIME,PathMarketR24.Cut.SCALAR};
    static final PathMarketR24.Cut[] CONTEST_ARMS={PathMarketR24.Cut.SHORT,PathMarketR24.Cut.LONG,
            PathMarketR24.Cut.NO_COMPETITION,PathMarketR24.Cut.ON_TIME,PathMarketR24.Cut.SCALAR,
            PathMarketR24.Cut.TRANSFER,PathMarketR24.Cut.UNCONDITIONAL,
            PathMarketR24.Cut.DIRECT,PathMarketR24.Cut.RANK_ONLY};
    static boolean keep(String key){return PLAN.equals(key)||RESULT.equals(key);}
    static boolean tracks(PolicySpecR27 s){return s!=null&&s.meta!=null&&OP.equals(s.meta.operator);}
    static void need(boolean ok){if(!ok)throw new IllegalStateException("R24_PATH_ORIGINAL");}
    static String digest(Object x){return StatsR27.sha256(JsonR27.write(x));}
    @SuppressWarnings("unchecked") static Map<String,Object> row(Object x){
        need(x instanceof Map);return (Map<String,Object>)x;
    }
    static int number(Object x){
        need(x instanceof Number);int n=((Number)x).intValue();
        need(n>=0&&n==((Number)x).doubleValue());return n;
    }
    static MemoryBudgetR31.Lease lease(EvalContextR27 c,long bytes){
        var a=c.cache.memoryBudgetR31().tryAcquire(PLAN,MemoryBudgetR31.Kind.RESEARCH,
                bytes,()->Thread.currentThread().isInterrupted());
        if(!a.acquired())throw new MemoryBudgetR31.CapacityWait(a.reason);
        return a.lease;
    }
    static boolean inherited(PolicySpecR27 s,Map<String,PolicySpecR27> parents){
        if(tracks(s))return false;
        if(!uses(s.ast))return true;
        if(s.meta==null||s.meta.parents.isEmpty())return false;
        var known=new HashSet<PolicyAstR27.Node>();
        for(String h:s.meta.parents){
            var p=parents.get(h);
            if(p==null||s.position!=p.position||!p.policyHash().equals(h))continue;
            for(var n:PolicyAstR27.nodes(p.ast))if(accepts(n.op))known.add(n);
        }
        for(var n:PolicyAstR27.nodes(s.ast))if(accepts(n.op)&&!known.contains(n))return false;
        return true;
    }
    static Map<String,Object> header(EvalContextR27 c,int gen,String build){
        var m=new LinkedHashMap<String,Object>();
        m.put("version",VERSION);m.put("generation",gen);m.put("dataset",c.data.datasetHash);
        m.put("train",Arrays.asList(c.split.trainFrom,c.split.trainTo));
        m.put("select",Arrays.asList(c.split.selectFrom,c.split.selectTo));
        m.put("build",build);m.put("independent",false);m.put("formal",false);
        return m;
    }
    static Map<String,Object> verify(Map<String,Object> m,int gen,String hash){
        need(VERSION.equals(m.get("version"))&&number(m.get("generation"))==gen&&hash.equals(m.get("dataset"))
                &&Boolean.FALSE.equals(m.get("independent"))&&Boolean.FALSE.equals(m.get("formal")));
        var copy=new LinkedHashMap<>(m);
        Object key=copy.remove("seal");need(digest(copy).equals(key));return m;
    }
    static void seal(Map<String,Object> m){need(!m.containsKey("seal"));m.put("seal",digest(m));}
    static Parent parent(Object old,String law,int gen,EvalContextR27 c,String build){
        if(old==null)return null;
        var m=verify(row(old),gen-1,c.data.datasetHash);
        need(Objects.equals(build,m.get("build")));
        Object value=row(m.get("children")).get(law);
        if(value==null)return null;
        var x=row(value);
        if(!"EXPOSED_SELECT".equals(x.get("state")))return null;
        var s=PolicySpecR27.parse((String)x.get("formula"));
        need(tracks(s)&&legal(s.ast)&&law.equals(s.ast.op)&&s.policyHash().equals(x.get("policy"))&&
                s.meta.generation==gen-1);
        boolean kept=Boolean.TRUE.equals(x.get("extend"));
        String direction="NONE";
        if(!kept&&routed(s.ast.op)){
            String control=contested(law)?"TRANSFER":"SCALAR";
            var pair=PathPairR24.read(row(x.get("pairedTenths")).get(control));
            direction=pair.diagnosis();
            if(contested(law)&&pair.a.changed+pair.b.changed==0)
                direction=PathPairR24.read(row(x.get("pairedTenths")).get("SCALAR")).diagnosis();
        }
        return new Parent(s.ast.ints[0],s.ast.ints[1],s.policyHash(),kept,direction);
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(!stats.containsKey(RESULT)||gen<=0)return null;
        var m=row(stats.get(RESULT));
        if(!Objects.equals(m.get("build"),build)||!c.data.datasetHash.equals(m.get("dataset")))return null;
        var source=verify(row(stats.get(PLAN)),gen-1,c.data.datasetHash);
        need(Objects.equals(source.get("seal"),m.get("plan")));
        return verify(m,gen-1,c.data.datasetHash);
    }
    static boolean cost(CreationBudgetR31 paid,int end,int count,boolean cold){
        final long induction=(PathArchiveR24.MAX+(long)end)*20480L;
        final long per=(PathMarketR24.ROUTED_WORK+WindowContestR24.WORK+WindowAdmissionR24.WORK+ChoiceGeometryR24.MAX_WORK+4096L)*end;
        final long clock=PathRevisionR24.clockWork(end);
        // Include cold admission and the independent control replay in
        // the reservation. Primary exposure is paid by the normal owner.
        long total=count*(2*induction+2*(CONTEST_ARMS.length+2)*per+4*clock);
        if(!paid.quoteR24(total,Math.max(clock,Math.max(induction,per)),cold))return false;
        if(!cold)for(int i=0;i<2*count;i++){
            need(paid.reserveComparisonR24(OP,induction));
            for(int a=0;a<CONTEST_ARMS.length+2;a++)need(paid.reserveComparisonR24(OP,per));
            need(paid.reserveComparisonR24(OP,clock));need(paid.reserveComparisonR24(OP,clock));
        }
        return true;
    }
    static List<PolicySpecR27> propose(EvalContextR27 c,int gen,int rest,CreationBudgetR31 paid,
                    Map<String,Object> stats,String build,PathArchiveR24.Source source,boolean cold){
        List<PolicySpecR27> proposals=new ArrayList<>();
        if(source==null||rest<8||c.labels!=c.data.draws||c.data.legacyIdentityR31||
                c.split.trainSize()<800||c.split.trainTo!=c.split.selectFrom||
                c.split.selectTo>RemapTensorR24.LIMIT||c.data.rejectedRows!=0)return proposals;
        int capacity=Math.min(TYPES.length,rest-7);
        long cutoff=c.data.causal.before(c.split.trainTo);
        if(cutoff<=0||!cost(paid,c.split.selectTo,capacity,cold))return proposals;
        var plan=header(c,gen,build);
        plan.put("room",capacity);
        Map<String,Object> children=new LinkedHashMap<>();
        // Each archive retains 48 bytes per row plus array headers.
        // There is one streaming cursor or decoder, never a whole CSV,
        // list of rows or digest string proportional to file size.
        long arrays=48L*(PathArchiveR24.MAX+c.split.trainSize());
        try(var memory=lease(c,arrays+(2L<<20))){
            var train=PathArchiveR24.train(c.data,c.split.trainFrom,c.split.trainTo,cutoff);
            if(train==null||train.n<360)return proposals;
            // Historical membership is fixed BEFORE the first usable
            // training draw, not the end of the replay data set.
            long first=Math.min(c.data.ordinals[c.split.trainFrom],train.ordinal[0]);
            long asOf=train.opened[0]-5000;
            PathArchiveR24 older=null;
            String absence="NO_DISJOINT_HISTORY";
            try{older=source.load(first,asOf);}
            catch(IOException unreadable){absence="HISTORY_NOT_VERIFIED";}
            if(older!=null&&!older.before(first,asOf)){absence="OVERLAP_OR_TOO_LATE";older=null;}
            plan.put("through",train.ordinal[train.n-1]);plan.put("at",cutoff);plan.put("current",train.n);
            plan.put("earliest",first);plan.put("originalCut",asOf);
            plan.put("original",older==null?absence:older.provenance);
            plan.put("clock",older==null?null:Arrays.asList(older.identity,older.n,older.gaps,older.late,
                    older.ordinal[0],older.ordinal[older.n-1],older.n-older.lower(8000)));
            Object prior=stats.get(PREVIOUS);
            plan.put("feedback",prior==null?null:digest(prior));
            for(int k=0;k<capacity;k++){
                int i=(Math.floorMod(gen,TYPES.length)+k)%TYPES.length;
                String law=CONTEST[i];
                var parent=parent(prior,law,gen,c,build);
                var sibling=parent(prior,CONTEST[(i+1)%CONTEST.length],gen,c,build);
                var chosen=induce(law,i,gen,older,train,cutoff,parent,sibling);
                if(chosen==null)continue;
                var s=chosen.emit(gen);
                var record=new LinkedHashMap<String,Object>();
                String diagnosis=parent==null?"NONE":parent.diagnosis;
                record.put(PathRevisionR24.KEY,diagnosis);
                record.put("origin",chosen.origin);
                record.put("bands",chosen.check.rows());record.put("early",chosen.check.before);
                record.put("late",chosen.check.after);
                if(chosen.challenge!=null){
                    record.put("challenge",chosen.challenge.toString());
                    record.put("reference",chosen.archive.rows());record.put("recent",chosen.adapt.rows());
                    record.put("transferred",chosen.ast.equals(chosen.challenge));
                }
                need(children.put(law,record)==null);
                proposals.add(s);
            }
        }
        // A path draft holds its words and training coordinates only.
        // Close both raw archives before leasing a conditional scorer.
        for(int i=0;i<proposals.size();i++){
            var s=proposals.get(i);
            var record=row(children.get(s.ast.op));
            if("TIMING".equals(record.get(PathRevisionR24.KEY)))s=PathRevisionR24.clock(c,s,record);
            need(BirthGateR27.candidateContract(s).ok);
            record.put("policy",s.policyHash());record.put("formula",s.fullJson());
            proposals.set(i,s);
        }
        plan.put("children",children);seal(plan);stats.put(PLAN,plan);
        return proposals;
    }
    static Set<String> reopen(EvalContextR27 c,int gen,CreationBudgetR31 paid,
                     Map<String,Object> stats,String build,PathArchiveR24.Source source){
        var ready=new HashSet<String>();
        if(!stats.containsKey(PLAN)||source==null)return ready;
        var plan=verify(row(stats.get(PLAN)),gen,c.data.datasetHash);
        int capacity=number(plan.get("room"));need(capacity>0&&capacity<=TYPES.length);
        var cold=new LinkedHashMap<String,Object>();
        cold.put(PREVIOUS,stats.get(PREVIOUS));
        var proposals=propose(c,gen,capacity+7,paid,cold,build,source,true);
        if(!digest(plan).equals(digest(cold.get(PLAN))))return ready;
        for(var p:proposals)need(ready.add(p.fullJson()));
        return ready;
    }
    static Trace control(EvalContextR27 c,PolicySpecR27 s,PathMarketR24.Cut mode,PathMarketR24.Log log){
        int end=c.split.selectTo;
        need(c.data.draws==c.labels&&legal(s.ast)&&s.temperature==1.&&!s.fitTemperature);
        try(var state=lease(c,PathMarketR24.storage(s.ast)+80L*end)){
            double[] raw=new double[10*end];
            PathMarketR24.fill(s.ast,c.data,s.position,c.labels,end,raw,mode,log);
            try(var in=PolicyAstR27.ScopedScoresR31.legacy(raw)){
                return ReplayEvaluatorR27.runScopedR31(s,in,c.data,c.labels,1,c.split.trainFrom,end);
            }
        }
    }
    private static Map<String,Object> compare(EvalContextR27 c,PolicySpecR27 s,Trace recorded){
        var m=new LinkedHashMap<String,Object>();
        m.put("policy",s.policyHash());m.put("formula",s.fullJson());m.put("state","EXPOSED_SELECT");
        int from=c.split.selectFrom,to=c.split.selectTo;
        try(var amount=lease(c,1024*1024+680L*c.data.size())){
            var log=new PathMarketR24.Log();
            var ref=control(c,s,PathMarketR24.Cut.FULL,log);
            if(recorded!=null)for(int t=from;t<to;t++){
                if((t&63)==0)CooperativeContinuationR26.poll();
                need(recorded.skipped[t]==ref.skipped[t]);
                if(!ref.skipped[t])need(!RemapStudyR24.reordered(recorded,ref,t)&&
                        recorded.act[t]==ref.act[t]&&recorded.hit[t]==ref.hit[t]&&recorded.u[t]==ref.u[t]&&
                        recorded.pActual[t]==ref.pActual[t]&&recorded.pHit[t]==ref.pHit[t]);
            }
            int deferred=PathPairR24.mask(c.data,from,to,ref);
            var full=new PolicyContrastR24(ref,c);
            m.put("waitingAtClose",deferred);
            m.put("historicalTenths",PathPairR24.net(full.actions,full.hits));
            var envelope=new WinEnvelopeR24();
            for(int t=from;t<to;t++)if(!ref.skipped[t]&&ref.act[t])envelope.add(ref.hit[t]==1);
            var stability=envelope.review(full.actions,full.hits);
            m.put("summary",full.summary());m.put("training",log.row());m.put("band",stability.facts);
            boolean edge=full.actions>0&&full.net>0&&PathPairR24.net(full.actions,full.hits)>0&&full.available>0&&
                    full.logLoss<full.available*StrictMath.log(10.)&&100L*full.actions>=15L*full.opportunities;
            var controls=new LinkedHashMap<String,Object>();
            var payoffs=new LinkedHashMap<String,Object>();
            boolean competitive=PathRevisionR24.confirm(c,s,ref,m);
            boolean matrix=routed(s.ast.op);
            if(matrix)m.put("channels",log.spatial.record());
            boolean conditional=contested(s.ast.op);
            if(conditional){
                m.put("windowResponse",log.contest.record());
                m.put("windowAdmission",log.adoption.record());
            }
            for(var arm:conditional?CONTEST_ARMS:matrix?TRANSFER_ARMS:ARMS){
                ReplayEvaluatorR27.Trace other=control(c,s,arm,null);
                PathPairR24.mask(c.data,from,to,other);
                var detail=new PolicyContrastR24(other,c);
                var pair=new PolicyContrastR24.Pair(ref,other,c);
                controls.put(arm.name(),Arrays.asList(detail.summary(),pair.summary()));
                var diff=new PathPairR24(ref,other,from,to);
                boolean parent=arm==PathMarketR24.Cut.SCALAR;
                payoffs.put(arm.name(),diff.record());
                // Full rank/timing and split economics must also beat the
                // exact transported parent. No certificate follows from a
                // favourable overall rate or a different set of action days.
                if(!diff.passes(pair,parent||arm==PathMarketR24.Cut.TRANSFER))competitive=false;
                if(arm==PathMarketR24.Cut.TRANSFER){
                    m.put("windowChanges",diff.picks());
                    if(s.rule==PolicySpecR27.Rule.SCORE_QUANTILE)
                        for(int i=from;i<to;i++)need(ref.skipped[i]==other.skipped[i]&&
                                ref.act[i]==other.act[i]&&Double.compare(ref.pHit[i],other.pHit[i])==0);
                    if(log.contest.ready==0||log.adoption.applied==0||
                            full.available!=detail.available||full.logLoss>=detail.logLoss)competitive=false;
                }
                if(parent)m.put("changedPicks",diff.picks());
                if(pair.valid>=240&&pair.distinct>0&&pair.gain<0)competitive=false;
            }
            m.put("controls",controls);m.put("pairedTenths",payoffs);
            // A weak formula can inform a different induction problem,
            // but cannot supply a winning parent or advance to promotion.
            boolean extend=edge&&competitive&&stability.passed();
            m.put("extend",extend);
            m.put("why",!stability.passed()?stability.reason:!edge?"INSUFFICIENT_PROPER_SCORE_OR_COVERAGE":
                    !competitive?"WEAKER_THAN_CONTROL":"EXPOSED_ONLY_CONTINUE");
        }
        return m;
    }
    static void measure(Map<String,Object> stats,List<Pending> pending,EvalContextR27 c,int gen,String build){
        if(!stats.containsKey(PLAN))return;
        var plan=verify(row(stats.get(PLAN)),gen,c.data.datasetHash);
        var report=header(c,gen,build);
        report.put("plan",plan.get("seal"));
        Map<String,Object> findings=new LinkedHashMap<>();
        for(var entry:row(plan.get("children")).entrySet()){
            var claim=row(entry.getValue());
            String law=entry.getKey();Pending child=null;
            for(Pending p:pending)if(tracks(p.spec)&&p.spec.policyHash().equals(claim.get("policy"))&&
                    p.spec.fullJson().equals(claim.get("formula"))){
                need(child==null);child=p;
            }
            need(child!=null&&law.equals(child.spec.ast.op));
            Map<String,Object> x=new LinkedHashMap<>();
            if("BORN".equals(child.state)){
                need(child.trace!=null);
                x=compare(c,child.spec,child.trace);
            }else{
                x.put("policy",child.spec.policyHash());x.put("state","NOT_REPLAYED");
                x.put("stage",child.state);x.put("reason",child.reason);
            }
            findings.put(law,x);
        }
        report.put("children",findings);seal(report);
        stats.put(RESULT,report);
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,String build){
        var plan=verify(row(stats.get(PLAN)),gen,c.data.datasetHash);
        var report=verify(row(stats.get(RESULT)),gen,c.data.datasetHash);
        var result=row(row(report.get("children")).get(p.spec.ast.op));
        var claim=row(row(plan.get("children")).get(p.spec.ast.op));
        need(Objects.equals(plan.get("build"),build)&&Objects.equals(report.get("build"),build)&&
                plan.get("seal").equals(report.get("plan"))&&p.spec.fullJson().equals(claim.get("formula"))&&
                digest(result).equals(digest(compare(c,p.spec,p.trace))));
        return Boolean.TRUE.equals(result.get("extend"))?null:"R24_PATH_"+result.get("why");
    }
    private PathStudyR24(){}
}
