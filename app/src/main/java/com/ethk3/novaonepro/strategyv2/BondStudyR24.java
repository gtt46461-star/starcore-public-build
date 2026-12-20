package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.*;
import static com.ethk3.novaonepro.strategyv2.BondNetworkR24.Cut;
import static com.ethk3.novaonepro.strategyv2.BondInductionR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.hash;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.object;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;

final class BondStudyR24 {
    static final String KEY="pairFitR24_",PAIR="pairCheckR24_",NEXT="pairMemoryR24",PREVIOUS="priorPairR24";
    static final List<String> TYPES=Collections.unmodifiableList(Arrays.asList(EVEN,ODD));
    static final List<String> FIELDS=Collections.unmodifiableList(Arrays.asList(EVEN,ODD,
            OrbitSpectrumR24.KERNEL,OrbitSpectrumR24.TRANSPORT));
    private static final OrbitMemoryR24.Cut[] CHANGES={
            OrbitMemoryR24.Cut.NO_KERNEL,OrbitMemoryR24.Cut.ORDER_TWO,OrbitMemoryR24.Cut.RECENT,
            OrbitMemoryR24.Cut.STATIC_TIME,OrbitMemoryR24.Cut.NO_DELAY,
            OrbitMemoryR24.Cut.NO_FEEDBACK,OrbitMemoryR24.Cut.TARGET_ONLY,
            OrbitMemoryR24.Cut.LEGACY_BANK,OrbitMemoryR24.Cut.NO_SEGMENT,OrbitMemoryR24.Cut.NO_AXES,
            OrbitMemoryR24.Cut.NO_ORBITS};
    private static final Cut[] CUTS={Cut.NO_PAIR,Cut.NO_CONTEXT,Cut.FIXED_EMBEDDING,Cut.NO_MATRIX_INPUT,
            Cut.SHORT_ONLY,Cut.LONG_ONLY,Cut.NO_DELAY,Cut.NO_FEEDBACK};
    static String operator(String kind){check(FIELDS.contains(kind));return "R24_PROJECTED_"+kind;}
    static boolean tracks(PolicySpecR27 p){
        if(p==null||p.meta==null)return false;
        for(String channel:FIELDS)if(operator(channel).equals(p.meta.operator))return true;
        return false;
    }
    static long cost(EvalContextR27 c){
        long work=BondForecastR24.WORK+512;
        // At most three full constructions of the plan (including cold
        // rechecks), the eight interventions plus the opposite orientation,
        // repeated if it passes, and independent validation of the original.
        long training=3L*(2*work+MAX_QUESTIONS*96+1024)*c.split.trainTo;
        long selection=2L*(CUTS.length+2)*work*c.split.selectTo;
        return training+selection+2L*ChronologyControlR24.units(c.split.selectSize());
    }
    static long cost(EvalContextR27 c,String field){
        if(kind(field))return cost(c);
        check(OrbitSpectrumR24.kind(field));
        long search=OrbitFitR24.MAX_WORDS*720L+OrbitFitR24.MAX_SCALES*96L+1408;
        if(OrbitSpectrumR24.TRANSPORT.equals(field))search+=
                2L*OrbitFitR24.MAX_SCALES*1344+12288;
        long full=OrbitMemoryR24.work(OrbitMemoryR24.Cut.FULL);
        long base=OrbitMemoryR24.work(OrbitSpectrumR24.KERNEL.equals(field)?
                OrbitMemoryR24.Cut.NO_KERNEL:OrbitMemoryR24.Cut.NO_FRAME);
        long training=3L*((full+base+2L*512+1536)*c.split.trainTo+search*OrbitFitR24.quote(c));
        // Full production and opposing orientation remain independent. Only
        // two count ablations share the new recurrence. Price every
        // cyclic projection independently, even on read-only reuse.
        // The old recurrence has its own dense gradient and exact charge.
        long passes=2*full+OrbitMemoryR24.panelWork()+512L*(CHANGES.length+2);
        for(var arm:CHANGES)if(!extended(arm.name()))passes+=OrbitMemoryR24.work(arm);
        long selection=2L*passes*c.split.selectTo;
        return training+selection+2L*ChronologyControlR24.units(c.split.selectSize());
    }
    private static long oldCost(EvalContextR27 c,String field){
        if(kind(field))return cost(c);
        check(OrbitSpectrumR24.kind(field));
        long unit=OrbitMemoryR24.BASE_WORK+512;
        long search=OrbitFitR24.MAX_WORDS*720L+OrbitFitR24.MAX_SCALES*96L+1408;
        if(OrbitSpectrumR24.TRANSPORT.equals(field))search+=
                2L*OrbitFitR24.MAX_SCALES*1344+12288;
        long training=3L*((2*unit+1536)*c.split.trainTo+search*OrbitFitR24.quote(c));
        long selection=2L*(7+2)*unit*c.split.selectTo;
        return training+selection+2L*ChronologyControlR24.units(c.split.selectSize());
    }
    static boolean validCode(String channel,int key){
        return kind(channel)?validPath(key):OrbitFitR24.validKey(channel,key);
    }
    // Logical research channels do not change when the executable
    // changes. Reconstruct an in-flight plan using the protocol under
    // which the charge, action rule and controls were first committed.
    private static String clock(EvalContextR27 c,int gen,boolean archived){
        return hash(Arrays.asList(ABI,archived?OrbitSpectrumR24.PRIOR_ABI:OrbitSpectrumR24.ABI,
                c.data.datasetHash,c.split.describe(),gen,false));
    }
    private static boolean archived(Object plan,EvalContextR27 c,int gen){
        Object stored=object(plan).get("clock");
        if(clock(c,gen,false).equals(stored))return false;
        check(clock(c,gen,true).equals(stored));
        return true;
    }
    private static int[] history(Object prior,EvalContextR27 c,int gen,boolean legacy){
        int[] recent=new int[K*FIELDS.size()];
        if(prior==null)return recent;
        var m=object(prior);
        var body=new LinkedHashMap<Object,Object>(m);
        var seal=body.remove("seal");
        check(hash(body).equals(seal)&&Boolean.FALSE.equals(m.get("formal")));
        boolean wasOld=archived(m,c,gen-1);
        check(wasOld||!legacy);
        var ids=(List<?>)m.get("recent");check(ids.size()==recent.length);
        for(int i=0;i<ids.size();i++){
            int code=recent[i]=Math.toIntExact(number(ids.get(i)));
            if(code!=0)check(validCode(FIELDS.get(i/K),Math.abs(code)));
            // A retired or rewarded path is specific to its original
            // learner. The two untouched channels retain their credits.
            if(wasOld&&!legacy&&i>=K*TYPES.size())recent[i]=0;
        }
        return recent;
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen){
        if(stats.get(NEXT)==null)return null;
        var m=object(stats.get(NEXT));
        if(!c.data.datasetHash.equals(m.get("dataset"))||!c.split.describe().equals(m.get("split")))return null;
        history(m,c,gen,archived(m,c,gen-1));
        for(String kind:FIELDS){
            check(hash(Arrays.asList(stats.get(KEY+kind),stats.get(PAIR+kind))).equals(m.get(kind)));
        }
        return m;
    }
    private static int index(String channel,int target){
        check(target>0&&target<=K&&FIELDS.contains(channel));
        return (FIELDS.indexOf(channel)*K)+target-1;
    }
    private static int axis(int gen,String channel){return 1+((gen-1+(kind(channel)?(ODD.equals(channel)?5:0):(OrbitSpectrumR24.KERNEL.equals(channel)?2:7)))%K);}
    static void finish(Map<String,Object> stats,List<EvolutionLoopR27.Member> survivors,EvalContextR27 c,int gen){
        if(FIELDS.stream().noneMatch(ch->stats.containsKey(KEY+ch)))return;
        var memory=new LinkedHashMap<String,Object>();
        boolean legacy=false;
        for(String k:FIELDS)if(stats.containsKey(KEY+k)){
            legacy=archived(stats.get(KEY+k),c,gen);break;
        }
        int[] recent=history(stats.get(PREVIOUS),c,gen,legacy);
        for(String channel:FIELDS){
            var raw=stats.get(KEY+channel);var measured=stats.get(PAIR+channel);
            memory.put(channel,hash(Arrays.asList(raw,measured)));
            if(raw==null)continue;
            var plan=object(raw);int i=index(channel,axis(gen,channel));
            check(clock(c,gen,legacy).equals(plan.get("clock"))&&number(plan.get("previous"))==recent[i]);
            if(!plan.containsKey("path"))continue;
            int path=Math.toIntExact(number(plan.get("path")));check(validCode(channel,path));
            boolean retained=false;
            if("PROPOSED".equals(plan.get("state"))){
                var verdict=object(measured);
                check(hash(plan).equals(verdict.get("plan"))&&Boolean.FALSE.equals(verdict.get("formal")));
                for(var member:survivors)if(tracks(member.spec)&&member.spec.meta.generation==gen
                        &&member.hash().equals(plan.get("child")))retained=true;
                check(!retained||Boolean.TRUE.equals(verdict.get("passed")));
            }
            recent[i]=retained?path:-path;
        }
        var saved=new ArrayList<Integer>();for(int value:recent)saved.add(value);
        memory.put("recent",saved);memory.put("formal",false);memory.put("clock",clock(c,gen,legacy));
        memory.put("dataset",c.data.datasetHash);memory.put("split",c.split.describe());memory.put("generation",gen);
        memory.put("seal",hash(memory));stats.put(NEXT,memory);
    }
    static Trace trace(EvalContextR27 c,PolicySpecR27 p,int end,Cut cut,BondForecastR24.Audit audit){
        check(c.labels==c.data.draws&&end<=c.split.selectTo&&end>c.split.trainFrom&&p.temperature==1&&!p.fitTemperature);
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                BondForecastR24.BYTES+80L*end,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease){
            double[] values=new double[10*end];
            BondForecastR24.fill(p.ast,c.data,p.position,c.labels,end,values,cut,audit);
            try(var input=PolicyAstR27.ScopedScoresR31.legacy(values)){
                return ReplayEvaluatorR27.runScopedR31(p,input,c.data,c.labels,1,c.split.trainFrom,end);
            }
        }
    }
    static Trace orbit(EvalContextR27 c,PolicySpecR27 p,int end,OrbitMemoryR24.Cut cut,OrbitMemoryR24.Audit audit){
        return orbit(c,p,end,cut,audit,null);
    }
    private static Trace orbit(EvalContextR27 c,PolicySpecR27 p,int end,OrbitMemoryR24.Cut cut,
                               OrbitMemoryR24.Audit audit,CycleLawR24.Tape shared){
        check(c.labels==c.data.draws&&end<=c.split.selectTo&&end>c.split.trainFrom&&p.temperature==1&&!p.fitTemperature);
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                OrbitMemoryR24.bytes(p.ast)+80L*end,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(var lease=request.lease){
            double[] values=new double[10*end];
            OrbitMemoryR24.fill(p.ast,c.data,p.position,c.labels,end,values,cut,audit,shared);
            try(var input=PolicyAstR27.ScopedScoresR31.legacy(values)){
                return ReplayEvaluatorR27.runScopedR31(p,input,c.data,c.labels,1,c.split.trainFrom,end);
            }
        }
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,String channel,CreationBudgetR31 paid,
                                 Map<String,Object> stats){
        return build(c,gen,depth,channel,paid,stats,false,false);
    }
    private static PolicySpecR27 build(EvalContextR27 c,int gen,int depth,String channel,CreationBudgetR31 paid,
                                       Map<String,Object> stats,boolean cold,boolean legacy){
        if(gen<1||depth<2||c.labels!=c.data.draws||c.split.trainSize()<800||c.split.selectSize()<200)return null;
        boolean orbit=OrbitSpectrumR24.kind(channel);
        int target=axis(gen,channel);
        var plan=new LinkedHashMap<String,Object>();stats.put(KEY+channel,plan);
        var prior=stats.get(PREVIOUS);int[] previous=history(prior,c,gen,legacy);
        int prev=previous[index(channel,target)];
        var failed=new TreeSet<Integer>();
        if(orbit)for(int pos=1;pos<=K;pos++){
            int key=previous[index(channel,pos)];if(key<0)failed.add(-key);
        }
        plan.put("clock",clock(c,gen,legacy));
        plan.put("abi",orbit?(legacy?OrbitSpectrumR24.PRIOR_ABI:OrbitSpectrumR24.ABI):ABI);
        plan.put("channel",channel);plan.put("target",target);
        plan.put("scope","EXPOSED_MATRIX_DISCOVERY");plan.put("formal",false);plan.put("generation",gen);
        plan.put("previous",prev);plan.put("source",prior==null?null:object(prior).get("seal"));
        long units=legacy?oldCost(c,channel):cost(c,channel);plan.put("units",units);
        if(cold?paid.spentThisGeneration()<units:!paid.reserveComparisonR24("I05",units)){
            plan.put("state","BUDGET_WAIT");return null;
        }
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY+channel,MemoryBudgetR31.Kind.RESEARCH,
                512L*1024+(orbit?1024L:512L)*c.data.size(),()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease){
            int[] v=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
            if(v==null){plan.put("state","NO_VISIBLE_PREFIX");return null;}
            plan.put("cuts",v);
            var s=orbit?OrbitFitR24.select(c,gen,channel,target,Math.max(0,-prev),Math.max(0,prev),v,plan,failed):
                    select(c,gen,channel,target,Math.max(0,-prev),Math.max(0,prev),v,plan);
            if(s==null)return null;
            if(!BirthGateR27.fitsR24(s.ast,depth)||!BirthGateR27.candidateContract(s).ok||
                    !new FormulaMechanismR24(s).substantive||RouteGuardR24.reject(s.ast)!=null){
                plan.put("state","CONTRACT");return null;
            }
            Trace full,simple;
            if(orbit){
                var audit=new OrbitMemoryR24.Audit();
                full=orbit(c,s,v[4],OrbitMemoryR24.Cut.FULL,audit);
                simple=orbit(c,s,v[4],OrbitSpectrumR24.TRANSPORT.equals(channel)?
                        OrbitMemoryR24.Cut.NO_FRAME:OrbitMemoryR24.Cut.NO_KERNEL,null);
                var original=audit.report();
                if(legacy)original.remove("moments");
                plan.put("forward",original);
            }else{
                var audit=new BondForecastR24.Audit();
                full=trace(c,s,v[4],Cut.FULL,audit);
                simple=trace(c,s,v[4],Cut.NO_PAIR,null);
                plan.put("forward",audit.report());
            }
            boolean good=true;
            var probes=new ArrayList<Object>();
            for(int k=1;k<4;k++){
                var fold=ArrivalFitnessR24.range(c,simple,full,v[k],v[k+1],v[k+1]);
                probes.add(fold.summary());good&=fold.stronger();
            }
            plan.put("held",probes);plan.put("trainGain",good);
            plan.put("child",s.policyHash());plan.put("state","PROPOSED");
            return s;
        }
    }
    static boolean admitted(Map<String,Object> stats,PolicySpecR27 p,EvalContextR27 c,int gen,
                            int depth,CreationBudgetR31 paid){
        if(!tracks(p)||!p.meta.parents.isEmpty())return false;
        String role=OrbitSpectrumR24.channel(p.ast.op);
        if(!FIELDS.contains(role)||stats.get(KEY+role)==null)return false;
        var plan=object(stats.get(KEY+role));
        if(!"PROPOSED".equals(plan.get("state"))||!p.policyHash().equals(plan.get("child")))return false;
        var copy=new LinkedHashMap<String,Object>();
        if(stats.get(PREVIOUS)!=null)copy.put(PREVIOUS,stats.get(PREVIOUS));
        var fresh=build(c,gen,depth,role,paid,copy,true,archived(plan,c,gen));
        return fresh!=null&&p.fullJson().equals(fresh.fullJson())&&hash(plan).equals(hash(copy.get(KEY+role)));
    }
    private static Map<OrbitMemoryR24.Cut,Trace> orbitControls(EvalContextR27 c,PolicySpecR27 p){
        int end=c.split.selectTo;
        check(c.labels==c.data.draws&&end>c.split.trainFrom&&p.temperature==1&&!p.fitTemperature);
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                OrbitMemoryR24.BYTES+131072L+240L*end,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        var batch=new EnumMap<OrbitMemoryR24.Cut,Trace>(OrbitMemoryR24.Cut.class);
        try(var lease=request.lease){
            var old=new double[10*end];var all=new double[10*end];var direct=new double[10*end];
            OrbitMemoryR24.panel(p.ast,c.data,p.position,c.labels,end,old,all,direct);
            for(var cut:new OrbitMemoryR24.Cut[]{OrbitMemoryR24.Cut.LEGACY_BANK,
                    OrbitMemoryR24.Cut.NO_SEGMENT,OrbitMemoryR24.Cut.NO_AXES}){
                double[] values=cut==OrbitMemoryR24.Cut.LEGACY_BANK?old:
                        cut==OrbitMemoryR24.Cut.NO_SEGMENT?all:direct;
                try(var input=PolicyAstR27.ScopedScoresR31.legacy(values)){
                    batch.put(cut,ReplayEvaluatorR27.runScopedR31(p,input,c.data,c.labels,1,c.split.trainFrom,end));
                }
            }
        }
        return batch;
    }
    static boolean extended(String name){
        return "LEGACY_BANK".equals(name)||"NO_SEGMENT".equals(name)||"NO_AXES".equals(name);
    }
    static boolean extra(String name){return extended(name)||"NO_ORBITS".equals(name);}
    // The eight original controls retain their identities and ordering.
    // Charge and adjudicate the four additional interventions on this same
    // run, and preserve their pairs independently for old readers.
    private static void controls(Map<String,Object> out,List<Object> values,boolean orbit){
        if(!orbit){out.put("controls",values);return;}
        var ordinary=new ArrayList<Object>();
        var extra=new ArrayList<Object>();
        for(Object item:values){
            String name=(String)object(item).get("arm");
            (extra(name)?extra:ordinary).add(item);
        }
        check(ordinary.size()==8&&extra.size()==4);
        out.put("controls",ordinary);
        out.put("assignmentControls",extra);
    }
    private static Map<String,Object> compare(Map<?,?> plan,PolicySpecR27 policy,Trace full,EvalContextR27 c){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("plan",hash(plan));m.put("formal",false);m.put("scope","EXPOSED_MATRIX_DISCOVERY");
        if(full==null){m.put("state","NOT_EXECUTED");m.put("passed",false);return m;}
        check(tracks(policy)&&policy.policyHash().equals(plan.get("child"))&&full.temperature==1);
        var x=new PolicyContrastR24(full,c);m.put("full",x.summary());
        boolean ok=Boolean.TRUE.equals(plan.get("trainGain"))&&x.actions>0&&100L*x.hits>=35L*x.actions
                &&x.longestLoss<=CertificateGateR27.MAX_LOSS_STREAK&&100L*x.actions>=15L*x.opportunities;
        var controls=new ArrayList<Object>();
        boolean orbit=OrbitSpectrumR24.kind(policy.ast.op);
        boolean enriched=OrbitSpectrumR24.enriched(policy.ast.op);
        int length=orbit?(enriched?CHANGES.length:7):CUTS.length;
        var assignment=enriched?orbitControls(c,policy):null;
        if(enriched){
            var request=c.cache.memoryBudgetR31().tryAcquire("R24_ORBIT_CONTROL_TAPE",
                    MemoryBudgetR31.Kind.RESEARCH,CycleLawR24.Tape.bytes(c.split.selectTo),
                    ()->Thread.currentThread().isInterrupted());
            if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
            try(var lease=request.lease){
                var shared=new CycleLawR24.Tape(policy.ast,c.data,policy.position,c.split.selectTo);
                ok&=challenge(policy,full,x,controls,c,length,orbit,enriched,assignment,shared);
            }
        }else ok&=challenge(policy,full,x,controls,c,length,orbit,false,null,null);
        controls(m,controls,enriched);
        long comparisons=((orbit?OrbitFitR24.QUESTIONS:MAX_QUESTIONS)+controls.size())*(1L+policy.meta.generation)*FIELDS.size();
        var guard=ChronologyControlR24.run(c,full,comparisons);m.put("calendar",guard.audit);
        ok&=guard.passed();
        m.put("passed",ok);m.put("state",ok?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
        return m;
    }
    private static boolean challenge(PolicySpecR27 policy,Trace full,PolicyContrastR24 x,List<Object> controls,
            EvalContextR27 c,int length,boolean orbit,boolean enriched,Map<OrbitMemoryR24.Cut,Trace> assignment,
            CycleLawR24.Tape shared){
        boolean ok=true;
        for(int i=0;i<=length;i++){
            CooperativeContinuationR26.poll();
            String name;boolean primary;Trace base;
            if(orbit){
                boolean moving=OrbitSpectrumR24.TRANSPORT.equals(OrbitSpectrumR24.channel(policy.ast.op));
                primary=moving?i==length:i==0;
                if(!moving&&i==length){
                    String other=OrbitSpectrumR24.opcode(OrbitSpectrumR24.TRANSPORT,!enriched);
                    var p=policy.withAst(PolicyAstR27.leaf(other,policy.ast.ints),policy.meta);
                    name="MOVING_FRAME";
                    base=orbit(c,p,c.split.selectTo,OrbitMemoryR24.Cut.FULL,null,shared);
                }else{
                    var change=i==length?OrbitMemoryR24.Cut.NO_FRAME:CHANGES[i];
                    name=change.name();
                    base=extended(name)?assignment.get(change):orbit(c,policy,c.split.selectTo,change,null,
                            CycleLawR24.Tape.eligible(change)?shared:null);
                    check(base!=null);
                }
            }else{
                boolean opposite=i==length;
                var cut=opposite?Cut.FULL:CUTS[i];
                primary=cut==Cut.NO_PAIR;
                name=opposite?"OPPOSITE_FIELD":cut.name();
                var ref=opposite?policy.withAst(PolicyAstR27.op(EVEN.equals(policy.ast.op)?ODD:EVEN,
                        policy.ast.kids[0]),policy.meta):policy;
                base=trace(c,ref,c.split.selectTo,cut,null);
            }
            var old=new PolicyContrastR24(base,c);
            var pair=new PolicyContrastR24.Pair(full,base,c);
            boolean better=PermutationSearchR24.advantage(x,old,pair);
            boolean worse=PermutationSearchR24.advantage(old,x,new PolicyContrastR24.Pair(base,full,c));
            var item=new LinkedHashMap<String,Object>();controls.add(item);
            item.put("arm",name);item.put("compared",old.summary());item.put("effect",pair.summary());
            item.put("gain",better);item.put("loss",worse);
            if(primary){
                var fold=ArrivalFitnessR24.range(c,base,full,c.split.selectFrom,c.split.selectTo,c.split.selectTo);
                item.put("window",fold.summary());ok&=better&&fold.stronger();
            }else ok&=!worse;
        }
        return ok;
    }
    static void measure(Map<String,Object> stats,List<Pending> batch,EvalContextR27 c){
        for(String channel:FIELDS){
            if(stats.get(KEY+channel)==null)continue;
            var plan=object(stats.get(KEY+channel));
            if(!"PROPOSED".equals(plan.get("state")))continue;
            Pending found=null;
            for(var p:batch)if("BORN".equals(p.state)&&tracks(p.spec)&&channel.equals(OrbitSpectrumR24.channel(p.spec.ast.op))){
                check(found==null&&p.trace!=null);found=p;
            }
            stats.put(PAIR+channel,compare(plan,found==null?null:found.spec,found==null?null:found.trace,c));
        }
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid){
        String channel=OrbitSpectrumR24.channel(p.spec.ast.op);
        var plan=object(stats.get(KEY+channel));var m=object(stats.get(PAIR+channel));
        check(tracks(p.spec)&&hash(plan).equals(m.get("plan"))&&p.spec.policyHash().equals(plan.get("child"))
                &&Boolean.FALSE.equals(m.get("formal"))&&Boolean.FALSE.equals(plan.get("formal"))
                &&(!OrbitSpectrumR24.kind(channel)||archived(plan,c,gen)!=OrbitSpectrumR24.enriched(p.spec.ast.op)));
        archived(plan,c,gen);
        if(!Boolean.TRUE.equals(m.get("passed")))return operator(channel)+":NO_RELIABLE_GAIN";
        check(admitted(stats,p.spec,c,gen,depth,paid));
        var fresh=FormulaExecutionR24.evaluate(c,p.spec);var original=FormulaExecutionR24.measure(c,p.spec,gen,fresh.trace);
        check(p.tau==fresh.tau&&original!=null);
        if(p.trace!=null){
            var previous=FormulaExecutionR24.measure(c,p.spec,gen,p.trace);
            check(previous!=null&&previous.proof.equals(original.proof));
        }
        check(hash(m).equals(hash(compare(plan,p.spec,fresh.trace,c))));return null;
    }
    private BondStudyR24(){}
}
