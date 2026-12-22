package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.object;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.hash;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;

/**
 * A sealed question about two different scoring mechanisms that made
 * different selections on the same target. Exploration and comparison
 * are charged to development. No result can become a confirmation row.
 */
final class ActionStudyR24 {
    static final String KEY="setFitR24_",PAIR="setResultR24_",NEXT="setSearchR24",PREVIOUS="priorSetSearchR24";
    static final List<String> ROLES=Collections.unmodifiableList(Arrays.asList(COVER,EXCHANGE,INNOVATION,PARTITION,RESPONSE,ASSIGN,RELATION,PAIRED));
    static final Cut[] CONTROLS={Cut.NO_LEFT,Cut.NO_RIGHT,Cut.NO_ORBIT,Cut.LINEAR,Cut.QUADRATIC,
            Cut.CLASS_ONLY,Cut.OTHER_LOSS,Cut.LONG_ONLY,Cut.SHORT_ONLY};
    // The previous transport is a distinct formula. It is not a new
    // ablation of the cover, exchange, partition or original transport.
    static final class Control {
        final Cut mode;
        final boolean original;
        final boolean assignment;
        Control(Cut m,boolean original){this(m,original,false);}
        private final String label;
        Control(Cut m,boolean original,boolean assignment){this(m,original,assignment,null);}
        Control(Cut m,boolean original,boolean assignment,String label){this.label=label;this.mode=m;this.original=original;this.assignment=assignment;}
        String name(){return label!=null?label:assignment?"POOLED_ASSIGNMENT":original?"TWO_ERRORS":mode.name();}
        PolicyAstR27.Node model(PolicyAstR27.Node input){
            if(assignment){
                check(RELATION.equals(input.op)&&mode==Cut.FULL);
                return PolicyAstR27.op(ASSIGN,input.kids);
            }
            if(!original)return input;
            check(RESPONSE.equals(input.op)&&mode==Cut.FULL);
            return PolicyAstR27.op(INNOVATION,input.kids);
        }
    }
    private static final Control[] BASE=new Control[CONTROLS.length],EXTENDED=new Control[CONTROLS.length+1];
    private static final Control[] PAIRED_ARMS=new Control[CONTROLS.length];
    private static final Control[] KERNEL_ARMS=new Control[CONTROLS.length+1];
    static {
        for(int i=0;i<CONTROLS.length;i++)BASE[i]=KERNEL_ARMS[i]=EXTENDED[i]=new Control(CONTROLS[i],false);
        for(int i=0;i<CONTROLS.length;i++){
            Cut m=CONTROLS[i];
            String arm=m==Cut.LINEAR?"LINEAR_ONLY":m==Cut.QUADRATIC?"UNRESTRICTED_ONLY":m==Cut.CLASS_ONLY?"FIXED_POOL":null;
            PAIRED_ARMS[i]=arm==null?BASE[i]:new Control(m,false,false,arm);
        }
        KERNEL_ARMS[CONTROLS.length]=new Control(Cut.FULL,false,true);
        EXTENDED[CONTROLS.length]=new Control(Cut.FULL,true);
    }
    static Control[] controls(String role){return PAIRED.equals(role)?PAIRED_ARMS:RELATION.equals(role)?KERNEL_ARMS:RESPONSE.equals(role)?EXTENDED:BASE;}
    private static final int MEMORY=32;
    static String operator(String kind){check(kind(kind));return "R24_"+kind.toUpperCase(Locale.ROOT);}
    static boolean tracks(PolicySpecR27 p){
        return p!=null&&p.meta!=null&&(operator(COVER).equals(p.meta.operator)||operator(EXCHANGE).equals(p.meta.operator)||operator(INNOVATION).equals(p.meta.operator)||operator(RESPONSE).equals(p.meta.operator)||operator(ASSIGN).equals(p.meta.operator)||operator(PAIRED).equals(p.meta.operator)||operator(RELATION).equals(p.meta.operator)||operator(PARTITION).equals(p.meta.operator));
    }
    static boolean validSource(PolicySpecR27 p){
        return p!=null&&p.meta!=null&&p.ast.modelPositions==0&&p.position!=0&&!present(p.ast)&&!BranchUpdateR24.present(p.ast)
                &&!SetIntersectionPolicyR30.exact(p)&&BirthGateR27.candidateContract(p).ok
                &&new FormulaMechanismR24(p).substantive&&RouteGuardR24.reject(p.ast)==null;
    }
    private static String family(PolicySpecR27 a,PolicySpecR27 b){
        var pair=Arrays.asList(new FormulaMechanismR24(a).idea,new FormulaMechanismR24(b).idea);
        Collections.sort(pair);return hash(pair);
    }
    private static List<?> memory(Map<?,?> data){
        var recent=(List<?>)data.get("recent");check(recent!=null&&recent.size()<=MEMORY);
        for(Object item:recent){
            var row=(List<?>)item;
            check(row.size()==4&&row.get(0) instanceof String&&row.get(1) instanceof String
                    &&ROLES.contains(row.get(2))&&ActionBasisR24.supported(Math.toIntExact(Math.abs(number(row.get(3))))));
        }
        return recent;
    }
    private static final class Source {
        final PolicySpecR27 policy;final String id,tree;final int index;final Trace trace;
        Source(PolicySpecR27 s,String h,int i,Trace t){policy=s;id=h;tree=s.ast.toString();index=i;trace=t;}
    }
    private static Map<String,Object> bind(Source s,List<?> outcomes){
        var item=new LinkedHashMap<String,Object>();
        item.put("index",s.index);item.put("outcome",outcomes.get(s.index));
        item.put("id",s.id);item.put("formula",s.policy.fullJson());return item;
    }
    private static ArrayList<Object> update(Map<String,Object> stats){
        var history=new ArrayList<Object>();
        if(stats.get(PREVIOUS)==null)return history;
        var last=object(stats.get(PREVIOUS));history.addAll(memory(last));
        for(String role:ROLES){
            if(stats.get(KEY+role)==null)continue;
            var plan=object(stats.get(KEY+role));
            if(!plan.containsKey("path"))continue;
            int path=Math.toIntExact(number(plan.get("path")));
            boolean gain=stats.get(PAIR+role)!=null&&Boolean.TRUE.equals(object(stats.get(PAIR+role)).get("passed"));
            var source=select(last,role);check(source!=null);
            history.add(Arrays.asList(source.get("family"),source.get("programs"),role,gain?path:-path));
            if(history.size()>MEMORY)history.remove(0);
        }
        return history;
    }
    // Each question has its own selector and its own replayable design.
    // A packed generation can still reopen an earlier two-parent ticket.
    static final String DESIGNS="roleDesignsR24";
    private static final class Option {
        final Source a,b;
        final String family,pair,tie;
        final PairDesignR24 design;
        final double score;
        Option(Source a,Source b,PairDesignR24 d,String family,String pair,String tie,double score){
            this.a=a;this.b=b;design=d;this.family=family;this.pair=pair;this.tie=tie;this.score=score;
        }
        Map<String,Object> attach(String role,List<?> outcomes){
            var choice=new LinkedHashMap<String,Object>();
            choice.put("left",bind(a,outcomes));choice.put("right",bind(b,outcomes));
            choice.put("overlap",design.available());choice.put("disagreements",design.changed());
            choice.put("family",family);choice.put("programs",pair);
            choice.put(PairDesignR24.KEY,design.describe(role));
            return choice;
        }
    }
    static Map<?,?> select(Map<?,?> ticket,String role){
        if(COVER.equals(role)||!ticket.containsKey(DESIGNS))return ticket;
        var choices=object(ticket.get(DESIGNS));
        return choices.get(role)==null?null:object(choices.get(role));
    }
    private static void offer(Map<String,Option> options,Source a,Source b,List<?> history,
                              String family,String pair,String key,PairDesignR24 d){
        for(String role:ROLES){
            double score=d.score(role);
            if(!(score>0))continue;
            int used=0;
            for(int j=0;j<history.size();j++){
                var past=(List<?>)history.get(j);
                if(!role.equals(past.get(2)))continue;
                if(family.equals(past.get(0)))used++;
                if(pair.equals(past.get(1)))used+=2;
            }
            score/=1+used;
            Option prior=options.get(role);
            if(prior==null||score>prior.score||score==prior.score&&key.compareTo(prior.tie)<0)
                options.put(role,new Option(a,b,d,family,pair,key,score));
        }
    }
    // Only earlier issued ranking masks and their clocks enter the
    // contrasts. A lucky streak cannot determine which question to ask.
    static void nominate(Map<String,Object> stats,SuccessiveHalvingR27.Result r,EvalContextR27 c,int gen,int depth,
                         CreationBudgetR31 paid){
        if(c.labels!=c.data.draws||c.split.trainSize()<800||c.split.selectSize()<200||stats.get(BirthCohortR24.KEY)==null)return;
        var cohort=object(stats.get(BirthCohortR24.KEY));
        var ids=(List<?>)stats.get("birthPolicyHashes");var outcomes=(List<?>)cohort.get("outcomes");
        var history=update(stats);var pool=new TreeMap<String,Source>();
        for(var group:Arrays.asList(r.survivors,r.retired))for(var item:group){
            if(item.trace==null||!validSource(item.spec))continue;
            String id=item.spec.policyHash();int i=ids.indexOf(id);
            if(i<0||ids.lastIndexOf(id)!=i||outcomes.get(i)==null)continue;
            pool.put(id,new Source(item.spec,id,i,item.trace));
        }
        long pairs=0;
        for(var a:pool.values())for(var b:pool.values())if(a.tree.compareTo(b.tree)<0&&a.policy.position==b.policy.position)pairs++;
        if(pairs==0||!paid.reserveComparisonR24("I13",pairs*(1024L+48L*c.split.selectSize())))return;
        var options=new LinkedHashMap<String,Option>();
        for(var a:pool.values())for(var b:pool.values()){
            if(a.tree.compareTo(b.tree)>=0||a.policy.position!=b.policy.position||!diverse(a.policy.ast,b.policy.ast))continue;
            var probe=compose(COVER,a.policy.ast,b.policy.ast,
                    OrbitFitR24.key(OrbitSpectrumR24.pair(1,2),PermutationWordR24.append(1,3)));
            if(!BirthGateR27.fitsR24(probe,depth))continue;
            CooperativeContinuationR26.poll();
            PairDesignR24 design=PairDesignR24.read(c,a.trace,b.trace);
            if(design.changed()==0)continue;
            String family=family(a.policy,b.policy),pair=hash(Arrays.asList(a.id,b.id));
            offer(options,a,b,history,family,pair,hash(Arrays.asList(gen,pair)),design);
        }
        if(!options.containsKey(COVER))return;
        var note=new LinkedHashMap<String,Object>();
        note.put("abi",ABI);note.put("dataset",c.data.datasetHash);note.put("split",c.split.describe());
        note.put("generation",gen);note.put("formal",false);note.put("build",cohort.get("build"));
        note.put("cohort",cohort.get("digest"));note.put("pairs",pairs);
        note.putAll(options.get(COVER).attach(COVER,outcomes));
        var choices=new LinkedHashMap<String,Object>();
        for(var entry:options.entrySet())if(!COVER.equals(entry.getKey()))
            choices.put(entry.getKey(),entry.getValue().attach(entry.getKey(),outcomes));
        note.put(DESIGNS,choices);
        note.put("recent",history);note.put("seal",hash(note));stats.put(NEXT,note);
    }
    static int mask(Trace t,int i){
        int m=0;for(int j=0;j<3;j++)m|=1<<t.k3[i*3+j];return m;
    }
    private static PolicySpecR27 read(Map<?,?> entry){
        var p=PolicySpecR27.parse((String)entry.get("formula"));
        check(validSource(p)&&p.policyHash().equals(entry.get("id"))&&p.fullJson().equals(entry.get("formula")));
        return p;
    }
    static PolicySpecR27[] decode(Map<?,?> note,EvalContextR27 c,int gen){
        return decode(note,c,gen,COVER);
    }
    static PolicySpecR27[] decode(Map<?,?> note,EvalContextR27 c,int gen,String role){
        var body=new LinkedHashMap<Object,Object>(note);var seal=body.remove("seal");
        check(hash(body).equals(seal)&&ABI.equals(note.get("abi"))&&Boolean.FALSE.equals(note.get("formal"))
                &&gen-1==number(note.get("generation"))&&c.data.datasetHash.equals(note.get("dataset"))
                &&c.split.describe().equals(note.get("split"))&&ROLES.contains(role));
        memory(note);
        if(note.containsKey(DESIGNS)){
            var keys=object(note.get(DESIGNS)).keySet();
            check(!keys.contains(COVER)&&ROLES.containsAll(keys));
        }else check(!note.containsKey(PairDesignR24.KEY));
        var choice=select(note,role);
        if(choice==null)return null;
        return parents(choice,role,c.split.selectSize(),note.containsKey(DESIGNS));
    }
    static PolicySpecR27[] parents(Map<?,?> choice,String role,int limit,boolean verify){
        check(number(choice.get("disagreements"))>0&&number(choice.get("disagreements"))<=number(choice.get("overlap"))
                &&number(choice.get("overlap"))<=limit);
        if(verify)PairDesignR24.validate(choice,role,limit);
        var a=read(object(choice.get("left")));var b=read(object(choice.get("right")));
        check(a.position==b.position&&a.ast.toString().compareTo(b.ast.toString())<0&&diverse(a.ast,b.ast)
                &&family(a,b).equals(choice.get("family"))&&hash(Arrays.asList(a.policyHash(),b.policyHash())).equals(choice.get("programs")));
        return new PolicySpecR27[]{a,b};
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(NEXT)==null)return null;
        var note=object(stats.get(NEXT));
        if(!c.data.datasetHash.equals(note.get("dataset"))||!c.split.describe().equals(note.get("split"))||
                !build.equals(note.get("build")))return null;
        decode(note,c,gen);
        var cohort=object(stats.get(BirthCohortR24.KEY));var ids=(List<?>)stats.get("birthPolicyHashes");
        check(build.equals(cohort.get("build"))&&note.get("cohort").equals(cohort.get("digest"))
                &&note.get("cohort").equals(BirthCohortR24.digest(ids,cohort)));
        for(String role:ROLES){
            if(!COVER.equals(role)&&(!note.containsKey(DESIGNS)||decode(note,c,gen,role)==null))continue;
            var route=select(note,role);
            for(String key:Arrays.asList("left","right")){
                var item=object(route.get(key));int i=Math.toIntExact(number(item.get("index")));
                check(i>=0&&i<ids.size()&&ids.get(i).equals(item.get("id"))&&ids.lastIndexOf(item.get("id"))==i
                        &&item.get("outcome").equals(((List<?>)cohort.get("outcomes")).get(i)));
            }
        }
        return note;
    }
    static long cost(EvalContextR27 c,PolicySpecR27[] p){return cost(c,p,COVER);}
    static RuleStudyR24.Passes responsePasses(EvalContextR27 c,PolicySpecR27[] p){
        var bill=new RuleStudyR24.Passes();
        int t=c.split.trainTo,s=c.split.selectTo;
        int[] v=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,t);
        long donors=CreationBudgetR31.costUnits(p[0],1)+CreationBudgetR31.costUnits(p[1],1)+2048;
        long step=units(RESPONSE)+1536L;
        if(v!=null)bill.add(3,(ActionBasisR24.WORK+(long)ActionBasisR24.LAG_WORK)*
                ActionBasisR24.quote(c.data,v[0],v[1])+donors*v[1]);
        bill.add(5,step*t);bill.add(2,(step-InnovationTransportR24.TREE_WORK-ResponseFieldR24.WORK)*t);
        bill.add(4,donors*t);bill.add(1,step*s);bill.add(3,donors*s);bill.add(1,8192L*s);
        for(var cut:controls(RESPONSE)){
            long price=step;
            if(!InnovationTransportR24.usesTree(cut.mode))price-=InnovationTransportR24.TREE_WORK;
            if(cut.mode==Cut.CLASS_ONLY||cut.original)price-=ResponseFieldR24.WORK;
            bill.add(2,price*s);
        }
        bill.add(2,ChronologyControlR24.units(c.split.selectSize()));
        return bill;
    }
    // Price every independent assignment pass before beginning the job.
    // The full bill is paid atomically even when its sum exceeds one pass.
    static RuleStudyR24.Passes assignmentPasses(EvalContextR27 c,PolicySpecR27[] p){
        return metricPasses(c,p,ASSIGN);
    }
    static RuleStudyR24.Passes metricPasses(EvalContextR27 c,PolicySpecR27[] p,String role){
        check(PAIRED.equals(role)||ASSIGN.equals(role)||RELATION.equals(role));
        var bill=new RuleStudyR24.Passes();
        int train=c.split.trainTo,select=c.split.selectTo;
        int[] cuts=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,train);
        long parents=CreationBudgetR31.costUnits(p[0],1)+CreationBudgetR31.costUnits(p[1],1)+2048;
        if(cuts!=null)bill.add(3,(ActionBasisR24.WORK+(long)ActionBasisR24.LAG_WORK)*
                ActionBasisR24.quote(c.data,cuts[0],cuts[1])+parents*cuts[1]);
        long per=units(role)+1536L;
        bill.add(7,per*train);bill.add(4,parents*train);
        bill.add(1+2*CONTROLS.length,per*select);
        if(RELATION.equals(role))bill.add(2,(units(ASSIGN)+1536L)*select);
        bill.add(3,parents*select);
        bill.add(1,8192L*select);bill.add(2,ChronologyControlR24.units(c.split.selectSize()));
        return bill;
    }
    static long cost(EvalContextR27 c,PolicySpecR27[] p,String role){
        if(PAIRED.equals(role)||ASSIGN.equals(role)||RELATION.equals(role))return metricPasses(c,p,role).total;
        if(RESPONSE.equals(role))return responsePasses(c,p).total;
        // Two parent score streams are shared across counterfactuals only
        // within one pass. Reserve initial search, cold admission, cold
        // positive verdict, two full panels, and a fresh production trace.
        long replay=units(role)+1536;
        long parents=CreationBudgetR31.costUnits(p[0],1)+CreationBudgetR31.costUnits(p[1],1)+2048;
        int[] cuts=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
        long quote=ActionBasisR24.WORK;
        if(INNOVATION.equals(role)||PARTITION.equals(role))quote+=ActionBasisR24.LAG_WORK;
        long search=cuts==null?0:quote*ActionBasisR24.quote(c.data,cuts[0],cuts[1])+parents*cuts[1];
        long fitting=7*replay,panels=(2*CONTROLS.length+1)*replay;
        if(INNOVATION.equals(role)){
            // Two class-only TRAIN passes and both replays of controls
            // which structurally exclude the tree allocate no block job,
            // schedule, tree traversal or intervention. All other passes
            // reserve worst-case work even for cold or disabled windows.
            fitting-=2L*InnovationTransportR24.TREE_WORK;
            for(Cut cut:CONTROLS)if(!InnovationTransportR24.usesTree(cut))
                panels-=2L*InnovationTransportR24.TREE_WORK;
        }
        return 3*search+(fitting+4*parents)*c.split.trainTo
                +(panels+3*parents+8192)*c.split.selectTo
                +2L*ChronologyControlR24.units(c.split.selectSize());
    }
    static MemoryBudgetR31.Lease lease(EvalContextR27 c,int n){return lease(c,n,null);}
    static MemoryBudgetR31.Lease lease(EvalContextR27 c,int n,String role){
        var r=c.cache.memoryBudgetR31().tryAcquire("action-set",MemoryBudgetR31.Kind.RESEARCH,
                (PAIRED.equals(role)?PairedTransportR24.bytes(n):RELATION.equals(role)?RelationalKernelR24.BYTES:ASSIGN.equals(role)?AssignmentR24.BYTES:InnovationTransportR24.BYTES+(RESPONSE.equals(role)?ResponseFieldR24.extra(n):0L))+(512L<<10)+1344L*n,()->Thread.currentThread().isInterrupted());
        if(!r.acquired())throw new MemoryBudgetR31.CapacityWait(r.reason);
        return r.lease;
    }
    static Trace trial(EvalContextR27 c,PolicySpecR27 s,int end,PolicyAstR27.ScoreInputR31 a,
                               PolicyAstR27.ScoreInputR31 b,Cut mode,Audit audit,double[] out,byte[] third){
        return trial(c,s,end,a,b,new Control(mode,false),audit,out,third);
    }
    static Trace trial(EvalContextR27 c,PolicySpecR27 s,int end,PolicyAstR27.ScoreInputR31 a,
                       PolicyAstR27.ScoreInputR31 b,Control arm,Audit audit,double[] out,byte[] third){
        check(end<=c.split.selectTo&&end>=c.split.trainTo&&c.labels==c.data.draws);
        fill(arm.model(s.ast),c.data,s.position,a,b,c.labels,end,out,arm.mode,audit);
        try(var in=PolicyAstR27.ScopedScoresR31.legacy(out)){
            if(third!=null)return ReplayEvaluatorR27.rankedControlR24(s,in,c.data,c.labels,1,c.split.trainFrom,end,third);
            return ReplayEvaluatorR27.runScopedR31(s,in,c.data,c.labels,1,c.split.trainFrom,end);
        }
    }
    static PolicySpecR27 child(PolicySpecR27[] p,int gen,String role,int path){
        var model=compose(role,p[0].ast,p[1].ast,path);
        return new PolicySpecR27(model,p[0].position,PolicySpecR27.Rule.SCORE_QUANTILE,0,OpportunityClockR24.RATE,
                1,false,0,0,IdeaFamilyR27.meta("I13",operator(role),gen,((long)gen<<32)|path,
                COVER.equals(role)?"以整列环向交互估计全部三号组合的覆盖误差":
                PAIRED.equals(role)?"保留完整传递的出手时机，以同一期线性对照和残差协方差推导换位，按延迟揭晓的得失决定是否采用":
                RELATION.equals(role)?"在每个时间窗的前后两段核对双父排序、位置路径与联合效应，用一致方向学习条件概率":
                ASSIGN.equals(role)?"从完整排列学习位置迁移和双父排序指派，按已结单期损失切换路径与窗口":
                PARTITION.equals(role)?"根据十位置路径和已揭晓的误差，在共同与分歧号码内递归学习条件赔率":
                RESPONSE.equals(role)?"在七种长度的十位置误差矩阵上学习跨期回归和变化方向，比较长期记忆与近期更新":
                INNOVATION.equals(role)?"从十位置误差和可见历史学习条件树，独立检验换号和增减出号":
                "根据跨期有向环与两条排序的分歧学习入选边界换位",
                p[0].policyHash(),p[1].policyHash()));
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,String role,CreationBudgetR31 paid,
                                 Map<String,Object> stats){
        return build(c,gen,depth,role,paid,stats,false);
    }
    private static PolicySpecR27 build(EvalContextR27 c,int gen,int depth,String role,CreationBudgetR31 paid,
                                       Map<String,Object> stats,boolean cold){
        if(gen<1||depth<2||stats.get(PREVIOUS)==null||c.labels!=c.data.draws||c.split.trainSize()<800||
                c.split.selectSize()<200)return null;
        check(ROLES.contains(role));
        var note=object(stats.get(PREVIOUS));var p=decode(note,c,gen,role);
        if(p==null)return null;
        var choice=select(note,role);
        var plan=new LinkedHashMap<String,Object>();stats.put(KEY+role,plan);
        plan.put("abi",ABI);plan.put("role",role);plan.put("generation",gen);plan.put("source",note.get("seal"));
        plan.put("dataset",c.data.datasetHash);plan.put("scope","EXPOSED_ACTION_COMPARISON");plan.put("formal",false);plan.put("target",p[0].position);
        plan.put("left",p[0].policyHash());plan.put("right",p[1].policyHash());
        var bill=RESPONSE.equals(role)?responsePasses(c,p):(PAIRED.equals(role)||ASSIGN.equals(role)||RELATION.equals(role))?metricPasses(c,p,role):null;
        long units=bill!=null?bill.total:cost(c,p,role);plan.put("units",units);
        if(bill!=null){plan.put("operations",bill.operations);plan.put("peakUnits",bill.peak);}
        if(bill!=null?!bill.book(paid,cold,0):cold?paid.spentThisGeneration()<units:!paid.reserveComparisonR24("I13",units)){
            plan.put("state","BUDGET_WAIT");return null;
        }
        try(var ticket=lease(c,c.split.trainTo,role)){
            int[] v=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
            if(v==null){plan.put("state","NO_VISIBLE_PREFIX");return null;}
            var excluded=new TreeSet<Integer>();int removed=0,kept=0;
            for(Object entry:memory(note)){
                var row=(List<?>)entry;
                if(!row.get(0).equals(choice.get("family"))||!role.equals(row.get(2)))continue;
                int key=Math.toIntExact(number(row.get(3)));
                if(key<0){excluded.add(-key);removed=-key;}else kept=key;
            }
            if(excluded.contains(kept))kept=0;
            plan.put("cuts",v);plan.put("kept",kept);plan.put("removed",removed);
            var pathFit=new LinkedHashMap<String,Object>();plan.put("basis",pathFit);
            int path=ActionBasisR24.select(c,p,role,gen,v[1],removed,kept,excluded,pathFit);
            if(path==0){plan.put("state",pathFit.get("state"));return null;}
            var s=child(p,gen,role,path);plan.put("path",path);
            var contract=BirthGateR27.candidateContract(s);
            String cause=!BirthGateR27.fitsR24(s.ast,depth)?"GRAPH_SIZE":!contract.ok?
                    String.join(",",PolicyContractR30.violations(s)):RouteGuardR24.reject(s.ast);
            if(cause!=null){plan.put("state","CONTRACT");plan.put("failure",cause);return null;}
            try(var a=c.borrowScoresR24(p[0],v[4]);var b=c.borrowScoresR24(p[1],v[4])){
                double[] raw=new double[10*v[4]];
                Audit audit=new Audit();
                Trace full=trial(c,s,v[4],a,b,Cut.FULL,audit,raw,null);
                Trace basic=trial(c,s,v[4],a,b,PAIRED.equals(role)?Cut.QUADRATIC:Cut.CLASS_ONLY,null,raw,null);
                var readout=evidence(audit);plan.put("forward",readout);
                if(PAIRED.equals(role)){
                    check(audit.paired!=null);
                    readout.put("pairedTransport",audit.paired.summary());
                }
                if(RELATION.equals(role)){
                    check(audit.kernel!=null);
                    readout.put("relationKernel",audit.kernel.summary());
                }
                if(ASSIGN.equals(role)){
                    check(audit.assignment!=null);
                    readout.put("assignment",audit.assignment.summary());
                }
                if(PARTITION.equals(role)){
                    readout.put("partition",ContrastPartitionR24.ABI);
                    readout.put("partitionGrowth",audit.partGrown);
                    readout.put("partitionPruned",audit.partPruned);
                    readout.put("partitionJoint",audit.partJoint);
                    readout.put("partitionNested",audit.partNested);
                    readout.put("partitionRestarts",audit.partRebuild);
                    readout.put("partitionStale",audit.partStale);
                    readout.put("partitionPaired",audit.partPaired);
                    readout.put("partitionTied",audit.partTied);
                    readout.put("partitionResolved",audit.partResolved);
                    readout.put("partitionGroups",audit.partWinners);
                    readout.put("partitionOverlap",audit.partOverlap);
                    readout.put("partitionCommonHits",audit.partCommonHits);
                }
                if(transported(role)){
                    readout.put("transition",InnovationTransportR24.ABI);
                    if(RESPONSE.equals(role)){
                        check(audit.response!=null);readout.put("scaleRegression",audit.response.values());
                    }
                    readout.put("restarts",audit.renewals);readout.put("priorEpoch",audit.stale);
                    readout.put("oriented",audit.oriented);
                    readout.put("reversals",audit.reversals);readout.put("linked",audit.linked);
                    readout.put("positions",audit.positions);
                    readout.put("comparedLink",audit.comparedLink);readout.put("changedLink",audit.changedLink);
                    readout.put("savedLink",audit.savedLink);readout.put("lostLink",audit.lostLink);
                    readout.put("treeLearned",audit.treeLearned);readout.put("treeBulk",audit.treeBulk);
                    readout.put("treeGrown",audit.treeGrown);readout.put("treePruned",audit.treePruned);
                    readout.put("treeDepth",audit.treeDepth);readout.put("treePredicted",audit.treePredicted);
                    readout.put("treeCompared",audit.treeCompared);readout.put("treeChanged",audit.treeChanged);
                    readout.put("treeSaved",audit.treeSaved);readout.put("treeLost",audit.treeLost);
                    readout.put("treeOffers",audit.treeOffers);readout.put("treeRanked",audit.treeRanked);
                    readout.put("treeAdded",audit.treeAdded);readout.put("treeDropped",audit.treeDropped);
                    readout.put("treeReversed",audit.treeReversed);readout.put("treeAddsSettled",audit.treeAddsSettled);
                    readout.put("treeAddsHit",audit.treeAddsHit);readout.put("treeDropsSettled",audit.treeDropsSettled);
                    readout.put("treeDropsHit",audit.treeDropsHit);
                }
                boolean good=true;
                var probes=new ArrayList<Object>();
                for(int k=1;k<4;k++){
                    var fold=ArrivalFitnessR24.range(c,basic,full,v[k],v[k+1],v[k+1]);
                    probes.add(fold.summary());good&=fold.stronger();
                }
                plan.put("held",probes);plan.put("trainGain",good);
                plan.put("child",s.policyHash());plan.put("state","PROPOSED");
                return s;
            }
        }
    }
    static Map<String,Object> evidence(Audit a){
        var m=new LinkedHashMap<String,Object>();
        m.put("emitted",a.issued);m.put("trained",a.learned);m.put("late",a.late);m.put("expired",a.expired);
        m.put("resets",a.resets);m.put("unavailable",a.missing);m.put("changed",a.changed);m.put("same",a.stable);
        m.put("wins",a.wins);m.put("losses",a.losses);m.put("rescued",a.added);m.put("discarded",a.lost);
        m.put("localLead",a.shortLead);m.put("loss",a.logLoss);m.put("objective",a.actionLoss);
        m.put("actionLogGain",a.excess);return m;
    }
    static PolicySpecR27[] admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,
                                    int gen,int depth,CreationBudgetR31 paid){
        if(!tracks(s)||!kind(s.ast.op)||stats.get(PREVIOUS)==null||stats.get(KEY+s.ast.op)==null)return null;
        var plan=object(stats.get(KEY+s.ast.op));
        if(!"PROPOSED".equals(plan.get("state"))||!s.policyHash().equals(plan.get("child")))return null;
        var fresh=new LinkedHashMap<String,Object>();fresh.put(PREVIOUS,stats.get(PREVIOUS));
        var p=build(c,gen,depth,s.ast.op,paid,fresh,true);
        if(p==null||!p.fullJson().equals(s.fullJson())||!hash(plan).equals(hash(fresh.get(KEY+s.ast.op))))return null;
        return decode(object(stats.get(PREVIOUS)),c,gen,s.ast.op);
    }
    // Compare the triples on the child's exact action calendar as well
    // as each policy's own actions. Count only genuine one-seat changes
    // as swaps. A better calendar cannot masquerade as a better ranker.
    static Map<String,Object> exchanges(EvalContextR27 c,Trace trial,Trace alt,byte[] ranks){
        check(ranks.length==c.split.selectTo);
        int opened=0,openedHits=0,held=0,heldHits=0;
        var matched=new CalendarSplitR24();
        int mid=c.split.selectFrom+(c.split.selectSize()+1)/2;
        int considered=0,wins=0,lost=0,changed=0,one=0,rescued=0,dropped=0,third=0,thirdWon=0,thirdLost=0;
        for(int i=c.split.selectFrom;i<c.split.selectTo;i++){
            if(trial.skipped[i]||alt.skipped[i])continue;
            check(ranks[i]>=0&&ranks[i]<10&&(mask(alt,i)&(1<<ranks[i]))!=0);
            (i<mid?matched.early:matched.late).add(trial.act[i],alt.act[i],trial.hit[i],alt.hit[i]);
            if(trial.act[i]&&!alt.act[i]){opened++;openedHits+=alt.hit[i];}
            if(!trial.act[i]&&alt.act[i]){held++;heldHits+=alt.hit[i];}
            if(!trial.act[i])continue;
            int a=mask(trial,i),b=mask(alt,i);
            check(Integer.bitCount(a)==3&&Integer.bitCount(b)==3&&trial.position==alt.position);
            considered++;if(a==b)continue;
            int y=1<<(c.labels[i][trial.position-1]-1);
            boolean plus=((a&~b)&y)!=0,minus=((b&~a)&y)!=0;
            changed++;if(plus)wins++;if(minus)lost++;
            if(Integer.bitCount(a^b)==2){
                one++;if(plus)rescued++;if(minus)dropped++;
                if((a&(1<<ranks[i]))==0){
                    third++;if(plus)thirdWon++;if(minus)thirdLost++;
                }
            }
        }
        var m=new LinkedHashMap<String,Object>();
        m.put("compared",considered);m.put("changed",changed);m.put("won",wins);m.put("lost",lost);
        m.put("one",one);m.put("added",rescued);m.put("removed",dropped);
        m.put("opened",opened);m.put("openedHits",openedHits);m.put("held",held);m.put("heldHits",heldHits);
        m.put("timeGain",openedHits-heldHits-StatsR27.BASE*(opened-held));
        m.put("rankGain",wins-lost);
        m.put(CalendarSplitR24.KEY,matched.record());
        m.put("third",third);m.put("thirdWon",thirdWon);m.put("thirdLost",thirdLost);
        return m;
    }
    private static boolean contrast(EvalContextR27 c,Trace trial,PolicyContrastR24 full,Trace ref,
                                    String name,String id,List<Object> arms,byte[] ranks){
        var quality=new PolicyContrastR24(ref,c);
        var pair=new PolicyContrastR24.Pair(trial,ref,c);
        var seat=exchanges(c,trial,ref,ranks);
        CalendarSplitR24.read(seat.get(CalendarSplitR24.KEY)).verify(seat,pair.summary());
        check(Math.abs(JsonR27.num(seat.get("timeGain"))+JsonR27.num(seat.get("rankGain"))-pair.gain)<1.e-8);
        boolean gain=PermutationSearchR24.advantage(full,quality,pair)&&full.longestLoss<=quality.longestLoss
                &&full.hits*(long)quality.actions>quality.hits*(long)full.actions
                &&full.brier*quality.available<quality.brier*full.available
                &&number(seat.get("won"))>number(seat.get("lost"));
        var m=new LinkedHashMap<String,Object>();
        m.put("arm",name);m.put("id",id);m.put("tau",ref.temperature);
        m.put("paired",pair.summary());m.put("control",quality.summary());m.put("exchanges",seat);
        m.put("gain",gain);arms.add(m);return gain;
    }
    private static Map<String,Object> compare(Map<String,Object> stats,EvalContextR27 c,String role,
                                              PolicySpecR27 s,Trace t){
        var plan=object(stats.get(KEY+role));var out=new LinkedHashMap<String,Object>();
        out.put("plan",hash(plan));out.put("formal",false);out.put("scope","EXPOSED_ACTION_COMPARISON");
        if(t==null){out.put("passed",false);out.put("state","NOT_EXECUTED");return out;}
        check(tracks(s)&&role.equals(s.ast.op)&&s.policyHash().equals(plan.get("child"))&&t.temperature==1);
        int gen=Math.toIntExact(number(plan.get("generation")));
        var p=decode(object(stats.get(PREVIOUS)),c,gen,role);
        var result=FormulaExecutionR24.measure(c,s,gen,t);
        check(result!=null&&result.policy.equals(s.policyHash()));
        out.put("execution",result.proof);
        out.put("executable",s.fullJson());
        out.put("primary",p[0].fullJson());out.put("secondary",p[1].fullJson());
        return panel(c,p,s,t,gen,out,Boolean.TRUE.equals(plan.get("trainGain")));
    }
    static Map<String,Object> panel(EvalContextR27 c,PolicySpecR27[] p,PolicySpecR27 s,Trace t,
                                    int gen,Map<String,Object> out,boolean trainGain){
        check(s.position==p[0].position&&s.position==p[1].position&&s.ast.kids[0].equals(p[0].ast)
                &&s.ast.kids[1].equals(p[1].ast)&&ActionSetR24.kind(s.ast.op)&&t.temperature==1);
        var full=new PolicyContrastR24(t,c);out.put("full",full.summary());
        boolean good=trainGain&&full.actions>0
                &&100L*full.hits>=35L*full.actions&&100L*full.actions>=15L*full.opportunities
                &&full.longestLoss<=CertificateGateR27.MAX_LOSS_STREAK;
        var arms=new ArrayList<Object>();int end=c.split.selectTo;
        try(var ticket=lease(c,end,s.ast.op);var a=c.borrowScoresR24(p[0],end);var b=c.borrowScoresR24(p[1],end)){
            double[] raw=new double[10*end];byte[] ranks=new byte[end];
            for(int j=0;j<2;j++){
                var scores=j==0?a:b;
                double tau=ReplayEvaluatorR27.fitTemperatureScopedR31(p[j],scores,c.labels,c.split.trainFrom,c.split.trainTo,c.data);
                var ref=ReplayEvaluatorR27.rankedControlR24(p[j],scores,c.data,c.labels,tau,c.split.trainFrom,end,ranks);
                good&=contrast(c,t,full,ref,j==0?"LEFT":"RIGHT",p[j].policyHash(),arms,ranks);
            }
            for(var cut:controls(s.ast.op)){
                CooperativeContinuationR26.poll();
                var ref=trial(c,s,end,a,b,cut,null,raw,ranks);
                good&=contrast(c,t,full,ref,cut.name(),null,arms,ranks);
            }
        }
        out.put("controls",arms);out.put("attribution",CalendarSplitR24.KEY);
        var calendar=ChronologyControlR24.run(c,t,(gen+1L)*(1+arms.size()+ActionBasisR24.QUESTIONS));
        out.put("calendar",calendar.audit);good&=calendar.passed();
        out.put("state",good?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");out.put("passed",good);
        return out;
    }
    static void measure(Map<String,Object> stats,List<Pending> pending,EvalContextR27 c){
        for(String role:ROLES){
            if(stats.get(KEY+role)==null||!"PROPOSED".equals(object(stats.get(KEY+role)).get("state")))continue;
            Pending found=null;
            for(var item:pending)if("BORN".equals(item.state)&&tracks(item.spec)&&role.equals(item.spec.ast.op)){
                check(found==null&&item.trace!=null);found=item;
            }
            stats.put(PAIR+role,compare(stats,c,role,found==null?null:found.spec,found==null?null:found.trace));
        }
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid){
        String role=p.spec.ast.op;var plan=object(stats.get(KEY+role));var result=object(stats.get(PAIR+role));
        check(tracks(p.spec)&&hash(plan).equals(result.get("plan"))&&gen==number(plan.get("generation"))
                &&p.spec.policyHash().equals(plan.get("child"))&&Boolean.FALSE.equals(result.get("formal")));
        if(!Boolean.TRUE.equals(result.get("passed")))return operator(role)+":NO_RELIABLE_GAIN";
        check(admitted(stats,p.spec,c,gen,depth,paid)!=null);
        var fresh=FormulaExecutionR24.evaluate(c,p.spec);
        var actual=FormulaExecutionR24.measure(c,p.spec,gen,fresh.trace);
        check(p.tau==fresh.tau&&actual!=null);
        if(p.trace!=null){
            var original=FormulaExecutionR24.measure(c,p.spec,gen,p.trace);
            check(original!=null&&actual.proof.equals(original.proof));
        }
        check(hash(result).equals(hash(compare(stats,c,role,p.spec,fresh.trace))));
        return null;
    }
}
