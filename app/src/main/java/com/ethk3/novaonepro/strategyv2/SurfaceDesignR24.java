package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.hash;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.object;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.*;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.*;

/**
 * Select coordinates for the NEXT generation. Donors are the actual
 * survivors and retirements of a single published birth ledger. Take a
 * conditional source and an observation process for the same target.
 * Coefficients, outcome records, and qualifications are never inherited.
 * Compare the residual design matrices in disjoint prefix intervals
 * without consulting the future response to those matrices.
 */
final class SurfaceDesignR24 {
    static final String NEXT="surfaceDonorsR24",PREVIOUS="priorSurfaceDonorsR24";
    static final List<String> ROLES=Collections.unmodifiableList(Arrays.asList(JOINT,AREA));
    static final List<String> LAWS=Collections.unmodifiableList(Arrays.asList(JOINT,AREA,TENSOR));
    static final int HISTORY=32;
    private static final int DESIGN_WORK=16384,TRIPLE_WORK=14336;
    private static final class Atom {
        final PolicySpecR27 donor;
        final Node node;
        final int index;
        final String id;
        Atom(PolicySpecR27 donor,Node node,int index,String id){
            this.donor=donor;this.node=node;this.index=index;this.id=id;
        }
        Map<String,Object> describe(List<?> outcomes){
            var item=new LinkedHashMap<String,Object>();
            item.put("id",id);item.put("index",index);item.put("outcome",outcomes.get(index));
            item.put("donor",donor.fullJson());item.put("atom",node.toString());return item;
        }
    }
    static boolean donor(PolicySpecR27 p){
        return p!=null&&p.meta!=null&&p.ast.modelPositions==0&&p.position!=0&&p.rule!=PolicySpecR27.Rule.RANDOM
                &&!BranchUpdateR24.present(p.ast)&&!SetIntersectionPolicyR30.exact(p)
                &&BirthGateR27.candidateContract(p).ok&&RouteGuardR24.reject(p.ast)==null;
    }
    static String address(int position,Node a,Node b){
        return hash(Arrays.asList(position,a.toString(),b.toString()));
    }
    // The novelty key deliberately drops source numbers, widths, lags
    // and fitted parameters. A numerical edit cannot earn a new family.
    static String shape(Node a,Node b){
        return FormulaMechanismR24.describe(a,false)+"/"+FormulaMechanismR24.describe(b,false);
    }
    static String operator(String role){
        check(kind(role));
        if(HankelScreenR24.POINT.equals(role))return "R24_MOMENT_SQUARE";
        if(HankelScreenR24.PATH.equals(role))return "R24_MOMENT_AREA";
        if(AllocationPolicyR24.PAIR.equals(role))return "R24_SWAP_FIELD";
        if(AllocationPolicyR24.CYCLE.equals(role))return "R24_CYCLE_FIELD";
        if(FactorLawR24.program(role))return FactorLawR24.operator(role);
        return TENSOR.equals(role)?"R24_TRANSFER_TENSOR":JOINT.equals(role)?"R24_CROSS_SURFACE":"R24_ORIENTED_PATH";
    }
    static final class Design {
        final Atom source,observation,interval;
        final String family,key;
        Design(Atom a,Atom b){this(a,b,null);}
        Design(Atom a,Atom b,Atom c){
            source=a;observation=b;interval=c;
            check(a.donor.position==b.donor.position);
            if(c==null){
                key=address(a.donor.position,a.node,b.node);
                family=shape(a.node,b.node);
            }else{
                check(c.donor.position==a.donor.position&&!age(b.node)&&age(c.node));
                key=hash(Arrays.asList(a.donor.position,a.node.toString(),b.node.toString(),c.node.toString()));
                family=shape(a.node,b.node)+"/"+FormulaMechanismR24.describe(c.node,false);
            }
        }
        AllocationInputR24 allPositions(EvalContextR27 c,int end){
            check(interval==null);
            return new AllocationInputR24(source.node,observation.node,c.data,source.donor.position,c.labels,end,false);
        }
        PolicySpecR27[] parents(){
            var ids=new LinkedHashMap<String,PolicySpecR27>();
            ids.put(source.id,source.donor);ids.put(observation.id,observation.donor);
            if(interval!=null)ids.put(interval.id,interval.donor);
            return ids.values().toArray(new PolicySpecR27[0]);
        }
        PolicySpecR27 child(String role,int gen){
            check((interval!=null)==FactorLawR24.tensor(role));
            var parents=parents();String[] ids=new String[parents.length];
            for(int i=0;i<parents.length;i++)ids[i]=parents[i].policyHash();
            var tree=interval==null?PolicyAstR27.op(role,source.node,observation.node):
                    PolicyAstR27.op(role,source.node,observation.node,interval.node);
            return new PolicySpecR27(tree,source.donor.position,PolicySpecR27.Rule.SCORE_QUANTILE,0,
                    OpportunityClockR24.RATE,1,false,0,0,IdeaFamilyR27.meta("I13",operator(role),gen,
                    Long.parseLong(key.substring(0,15),16),
                    HankelScreenR24.POINT.equals(role)?"从多尺度排列响应中分解对称交互，逐期复核非线性增益":
                    HankelScreenR24.PATH.equals(role)?"从顺逆方向相反的相邻期响应中分解有向面积，逐期复核非线性增益":
                    AllocationPolicyR24.PAIR.equals(role)?"用两位互换的条件得分学习矩阵乘积的结构与作用":
                    AllocationPolicyR24.CYCLE.equals(role)?"用三位有向轮换学习跨行跨列组合路径和区间":
                    FactorLawR24.program(role)?"分离输入效应，按已到结果学习、分裂和撤销条件分支":
                    TENSOR.equals(role)?"从三路观测中分离条件转移、强度、间隔及高阶剩余作用":
                    JOINT.equals(role)?"从条件转移与观测名次的正交交互、跨期响应分别学习分段预测":
                    "分离三期轨迹方向和单因子效应，随已揭晓的跨期反馈学习",ids));
        }
        Map<String,Object> note(List<?> outcomes,Information info){
            var m=new LinkedHashMap<String,Object>();
            m.put("key",key);m.put("shape",family);
            m.put("path",source.describe(outcomes));m.put("context",observation.describe(outcomes));
            if(interval!=null)m.put("interval",interval.describe(outcomes));
            m.put("matrix",info.record());return m;
        }
    }
    private static Atom decode(Map<?,?> m,boolean path){
        var p=PolicySpecR27.parse((String)m.get("donor"));
        check(donor(p)&&p.policyHash().equals(m.get("id"))&&p.fullJson().equals(m.get("donor")));
        int i=Math.toIntExact(number(m.get("index")));check(i>=0&&m.get("outcome") instanceof String);
        for(Node n:PolicyAstR27.nodes(p.ast))if(n.toString().equals(m.get("atom"))){
            check(path?source(n):context(n));
            return new Atom(p,n,i,p.policyHash());
        }
        throw new IllegalStateException("R24_SURFACE_MISSING_ATOM");
    }
    static Design decode(Map<?,?> note){
        var a=decode(object(note.get("path")),true);var b=decode(object(note.get("context")),false);
        Atom c=note.containsKey("interval")?decode(object(note.get("interval")),false):null;
        var atoms=c==null?new Atom[]{a,b}:new Atom[]{a,b,c};
        for(Atom i:atoms)for(Atom j:atoms){
            check(i.id.equals(j.id)==(i.index==j.index));
            if(i.id.equals(j.id))check(i.donor.fullJson().equals(j.donor.fullJson()));
        }
        var d=new Design(a,b,c);check(d.key.equals(note.get("key"))&&d.family.equals(note.get("shape")));
        return d;
    }
    static final class Information {
        // Two independent 4x4 Fisher matrices of the residual interaction.
        // This is an input design calculation. Never enter a winning mark.
        final double[][] gram=new double[2][MAIN*MAIN];
        final int[] seen=new int[2],span=new int[2];
        final double[] volume=new double[2];
        void add(int k,double[][] features){
            seen[k]++;
            for(int i=0;i<MAIN;i++)for(int j=0;j<=i;j++)
                gram[k][i*MAIN+j]+=dot(features[i+MAIN],features[j+MAIN])/K;
        }
        void close(){
            for(int k=0;k<2;k++){
                var m=new RankHistoryR24.Moment();
                System.arraycopy(gram[k],0,m.gram,0,m.gram.length);
                m.seen=seen[k];
                var e=new RankHistoryR24.Estimate();e.fit(m,0);
                volume[k]=-2*e.description;
            }
        }
        double value(){
            if(seen[0]<MAIN||seen[1]<MAIN)return 0.;
            return Math.min(volume[0]*seen[0]/span[0],volume[1]*seen[1]/span[1]);
        }
        Map<String,Object> record(){
            var m=new LinkedHashMap<String,Object>();
            m.put("span",Arrays.asList(span[0],span[1]));m.put("rows",Arrays.asList(seen[0],seen[1]));
            m.put("volume",Arrays.asList(volume[0],volume[1]));m.put("value",value());
            var moments=new ArrayList<Double>();
            for(int r=0;r<2;r++)for(int i=0;i<MAIN;i++)for(int j=0;j<=i;j++)moments.add(gram[r][i*MAIN+j]);
            m.put("lower",moments);return m;
        }
    }
    static void verify(Map<?,?> m,int from,int end){
        var info=new Information();
        var lower=(List<?>)m.get("lower");var rows=(List<?>)m.get("rows");
        check(end>from&&rows.size()==2&&lower.size()==MAIN*(MAIN+1));
        int ix=0;
        for(int r=0;r<2;r++){
            info.seen[r]=Math.toIntExact(number(rows.get(r)));
            info.span[r]=(end-from+r)/2;
            check(info.seen[r]>=MAIN&&info.seen[r]<=info.span[r]);
            for(int i=0;i<MAIN;i++)for(int j=0;j<=i;j++){
                double v=((Number)lower.get(ix++)).doubleValue();
                check(Math.abs(v)<=info.seen[r]&&(i!=j||v>=0));
                info.gram[r][i*MAIN+j]=v;
            }
        }
        info.close();check(info.value()>0&&hash(info.record()).equals(hash(m)));
    }
    static Information probe(EvalContextR27 c,Design d,int from,int end,String role,
                             double[] a,double[] b,double[] third){
        check(from==c.split.trainFrom&&from<end&&end<=c.split.trainTo&&c.labels==c.data.draws);
        var info=new Information();
        var field=new RankFieldR24();double[][] x=new double[DIM][K];
        for(int t=from;t<end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(c.data.causal.reset(t))field.reset();
            int k=t<from+(end-from)/2?0:1;info.span[k]++;
            boolean ready=FactorLawR24.tensor(role)?field.tensor(a,b,third,t*K,Cut.FULL,x):
                    field.read(t,a,b,t*K,AREA.equals(FactorLawR24.source(role)),x);
            if(ready)info.add(k,x);
        }
        info.close();return info;
    }
    static double[] third(EvalContextR27 c,Design d,int end){
        if(d.interval==null)return null;
        var z=new double[end*K];var age=PolicyAstR27.op(ArrivalPathR24.WINDOW,d.interval.node);
        ArrivalPathR24.fill(age,c.data,d.source.donor.position,c.labels,end,z,ArrivalPathR24.Cut.FULL,null);
        return z;
    }
    static void fields(EvalContextR27 c,Design d,int end,double[] a,double[] b){
        var path=PolicyAstR27.op(ArrivalPathR24.PATH,d.source.node);
        var window=PolicyAstR27.op(ArrivalPathR24.WINDOW,d.observation.node);
        ArrivalPathR24.fill(path,c.data,d.source.donor.position,c.labels,end,a,ArrivalPathR24.Cut.FULL,null);
        ArrivalPathR24.fill(window,c.data,d.observation.donor.position,c.labels,end,b,ArrivalPathR24.Cut.FULL,null);
    }
    static List<?> recent(Map<?,?> ticket){
        var memory=(List<?>)ticket.get("recent");check(memory!=null&&memory.size()<=HISTORY);
        for(Object item:memory){
            var line=(List<?>)item;
            check(line.size()==4&&FactorLawR24.ALL.contains(line.get(0))&&line.get(1) instanceof String
                    &&line.get(2) instanceof String&&((String)line.get(2)).matches("[a-f0-9]{64}")
                    &&line.get(3) instanceof Boolean);
        }
        return memory;
    }
    private static List<Object> update(Map<String,Object> stats){
        var past=new ArrayList<Object>();
        if(stats.get(PREVIOUS)==null)return past;
        var ticket=object(stats.get(PREVIOUS));past.addAll(recent(ticket));
        for(String k:FactorLawR24.ALL){
            if(stats.get(SurfaceStudyR24.KEY+k)==null)continue;
            var plan=object(stats.get(SurfaceStudyR24.KEY+k));
            if(!plan.containsKey("child"))continue;
            var donor=object(AllocationPilotR24.catalog(ticket,k).get(FactorLawR24.source(k)));
            var report=object(stats.get(SurfaceStudyR24.PAIR+k));
            check(donor.get("key").equals(plan.get("key"))&&hash(plan).equals(report.get("plan")));
            if("NOT_EXECUTED".equals(report.get("state"))){
                // Waiting is not a loss. A duplicate is an attempted
                // identity, not a measured failure of the family.
                SurfaceStudyR24.verifyStop(plan,report);continue;
            }
            boolean better=Boolean.TRUE.equals(report.get("passed"));
            check((better?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN").equals(report.get("state")));
            past.add(Arrays.asList(k,donor.get("shape"),donor.get("key"),better));
            if(past.size()>HISTORY)past.remove(0);
        }
        return past;
    }
    // A failed design increases the price of asking the same question
    // about the same structure. A win never supplies a response, a
    // fitted coefficient, or a transferable success count.
    static int price(List<?> memory,String role,String family,String key){
        int cost=1;
        for(Object it:memory){
            var entry=(List<?>)it;
            // The two learners share the next donor nomination. A
            // measured failure of either should direct both to try
            // a different input, without pooling any outcome counts.
            if(role!=null&&!FactorLawR24.source((String)entry.get(0)).equals(FactorLawR24.source(role)))continue;
            if(family.equals(entry.get(1))&&!Boolean.TRUE.equals(entry.get(3)))cost++;
            if(key.equals(entry.get(2)))cost+=1+HISTORY;
        }
        return cost;
    }
    private static Map<String,Design> options(Map<String,Object> stats,SuccessiveHalvingR27.Result r){
        var ids=(List<?>)stats.get("birthPolicyHashes");
        var outcomes=(List<?>)object(stats.get(BirthCohortR24.KEY)).get("outcomes");
        var left=new TreeMap<String,Atom>();var right=new TreeMap<String,Atom>();
        for(var group:Arrays.asList(r.survivors,r.retired))for(var item:group){
            if(item.trace==null||!donor(item.spec))continue;
            CooperativeContinuationR26.poll();
            String id=item.spec.policyHash();int index=ids.indexOf(id);
            if(index<0||index!=ids.lastIndexOf(id)||outcomes.get(index)==null)continue;
            for(Node x:PolicyAstR27.nodes(item.spec.ast)){
                if(!source(x)&&!context(x))continue;
                var catalog=source(x)?left:right;
                String name=item.spec.position+"/"+x;
                Atom previous=catalog.get(name);
                if(previous==null||id.compareTo(previous.id)<0)catalog.put(name,new Atom(item.spec,x,index,id));
            }
        }
        var all=new TreeMap<String,Design>();
        for(Atom a:left.values())for(Atom b:right.values()){
            if(a.donor.position!=b.donor.position)continue;
            CooperativeContinuationR26.poll();
            var pair=new Design(a,b);all.put(pair.key,pair);
        }
        return all;
    }
    // Pair a conditional channel with a different, genuine interval
    // measurement from the same target. A rotating deterministic tie
    // break bounds materialization. Every eligible interval is counted;
    // only evaluated combinations are credited as pilots.
    private static List<Atom> intervals(Map<String,Design> all,int position){
        var choices=new TreeMap<String,Atom>();
        for(var d:all.values()){
            var v=d.observation;
            if(v.donor.position==position&&age(v.node))choices.put(v.node.toString(),v);
        }
        return new ArrayList<>(choices.values());
    }
    private static Design addInterval(Design d,List<Atom> options,int gen,List<?> memory){
        if(age(d.observation.node)||options.isEmpty())return null;
        int start=(int)((Long.parseLong(d.key.substring(0,10),16)+gen)%options.size());
        Design best=null;int low=Integer.MAX_VALUE;
        for(int i=0;i<options.size();i++){
            Design q=new Design(d.source,d.observation,options.get((start+i)%options.size()));
            int used=price(memory,TENSOR,q.family,q.key);
            if(used<low){low=used;best=q;}
        }
        return best;
    }
    private static void consider(String role,Design d,List<?> memory,Information info,List<?> outcomes,
                                 Map<String,Double> values,Map<String,Map<String,Object>> winners){
        if(TENSOR.equals(role)){
            // The third-order component has to exist on both sides.
            for(int k=0;k<2;k++)if(info.gram[k][MAIN*MAIN-1]<=1.e-12)return;
        }
        double value=info.value()/price(memory,role,d.family,d.key);
        if(value>values.getOrDefault(role,0.)){
            values.put(role,value);winners.put(role,d.note(outcomes,info));
        }
    }
    static void nominate(Map<String,Object> stats,SuccessiveHalvingR27.Result r,EvalContextR27 c,int gen,int depth,
                         CreationBudgetR31 paid){
        if(c.labels!=c.data.draws||c.split.trainSize()<800||c.split.selectSize()<200||stats.get(BirthCohortR24.KEY)==null)return;
        int[] cuts=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
        if(cuts==null)return;
        var cohort=object(stats.get(BirthCohortR24.KEY));var outcomes=(List<?>)cohort.get("outcomes");
        var memory=update(stats);
        var all=options(stats,r);
        if(all.isEmpty()&&memory.isEmpty())return;
        // Diversify the bounded work list by structural type and position.
        // Within each stratum use an outcome-independent rotating order.
        // The number of possible recipes and the number of generations
        // are not fixed by the per-slice pilot budget.
        var strata=new TreeMap<String,Integer>();
        var pilots=new ArrayList<Design>();var priority=new TreeMap<String,String>();
        for(var d:all.values()){
            priority.put(d.key,hash(Arrays.asList(gen,d.key)));
            pilots.add(d);
        }
        pilots.sort(Comparator.comparingInt((Design d)->price(memory,null,d.family,d.key))
                .thenComparing(d->priority.get(d.key)));
        var turn=new TreeMap<String,Integer>();
        for(var d:pilots){
            String key=d.family+"/"+d.source.donor.position;
            turn.put(d.key,strata.merge(key,1,Integer::sum));
        }
        pilots.sort(Comparator.comparingInt(d->turn.get(d.key)));
        long each=(long)DESIGN_WORK*cuts[1];
        int n=(int)Math.min(pilots.size(),Math.min(paid.sliceCostUnits/each,
                1+2L*(32-Integer.numberOfLeadingZeros(pilots.size()))));
        var values=new TreeMap<String,Double>();
        var winners=new LinkedHashMap<String,Map<String,Object>>();
        var ages=new TreeMap<Integer,List<Atom>>();
        for(int i=1;i<=10;i++)ages.put(i,intervals(all,i));
        long capable=0;
        for(var pair:all.values())if(!age(pair.observation.node))capable+=ages.get(pair.source.donor.position).size();
        long additional=TRIPLE_WORK*(long)cuts[1];
        var triples=new ArrayList<Design>();
        long charge=n*each;int tested=0;
        for(int i=0;i<n;i++){
            var pair=pilots.get(i);
            var expanded=charge+additional>paid.sliceCostUnits?null:
                    addInterval(pair,ages.get(pair.source.donor.position),gen,memory);
            if(expanded!=null){tested++;charge+=additional;}
            triples.add(expanded);
        }
        if(n>0&&!paid.reserveComparisonR24("I13",charge))return;
        long cost=(long)AllocationPilotR24.WORK*cuts[1];
        int probes=(int)Math.min(n,Math.min(paid.sliceCostUnits/cost,
                (paid.generationCostUnits-paid.spentThisGeneration())/cost));
        if(probes>0&&!paid.reserveComparisonR24("I13",cost*probes))probes=0;
        var alternatives=new LinkedHashMap<String,Map<String,Object>>();
        long screenWork=(long)HankelScreenR24.WORK*cuts[1];
        int examined=(int)Math.min(n,Math.min(paid.sliceCostUnits/screenWork,
                (paid.generationCostUnits-paid.spentThisGeneration())/screenWork));
        if(examined>0&&!paid.reserveComparisonR24("I13",screenWork*examined))examined=0;
        var learned=new LinkedHashMap<String,Map<String,Object>>();
        if(n>0)try(var lease=SurfaceStudyR24.lease(c,cuts[1],probes>0||examined>0)){
            double[] a=new double[K*cuts[1]],b=new double[K*cuts[1]];
            for(int i=0;i<n;i++){
                CooperativeContinuationR26.poll();
                var design=pilots.get(i);
                fields(c,design,cuts[1],a,b);
                for(String role:ROLES){
                    if(!BirthGateR27.fitsR24(design.child(role,gen+1).ast,depth))continue;
                    var info=probe(c,design,cuts[0],cuts[1],role,a,b,null);
                    consider(role,design,memory,info,outcomes,values,winners);
                    if(JOINT.equals(role)&&i<probes&&info.value()>0){
                        var scores=AllocationPilotR24.screen(c,design,cuts[0],cuts[1]);
                        for(String law:AllocationPolicyR24.LAWS)
                            AllocationPilotR24.consider(scores[AllocationPilotR24.index(law)],law,design,info,
                                    memory,outcomes,values,alternatives);
                    }
                    if(JOINT.equals(role)&&i<examined&&info.value()>0){
                        var scores=HankelScreenR24.screen(c,design,cuts[0],cuts[1]);
                        for(String law:HankelScreenR24.LAWS)
                            HankelScreenR24.consider(scores[HankelScreenR24.index(law)],law,design,info,
                                    memory,outcomes,values,learned);
                    }
                }
                Design expanded=triples.get(i);
                if(expanded!=null&&BirthGateR27.fitsR24(expanded.child(TENSOR,gen+1).ast,depth)){
                    var z=third(c,expanded,cuts[1]);
                    var info=probe(c,expanded,cuts[0],cuts[1],TENSOR,a,b,z);
                    consider(TENSOR,expanded,memory,info,outcomes,values,winners);
                }
            }
        }
        var note=new LinkedHashMap<String,Object>();
        note.put("abi",ABI);note.put("dataset",c.data.datasetHash);note.put("split",c.split.describe());
        note.put("generation",gen);note.put("formal",false);note.put("build",cohort.get("build"));
        note.put("cohort",cohort.get("digest"));note.put("pairs",all.size());
        note.put("from",cuts[0]);note.put("end",cuts[1]);note.put("pilots",n);note.put("work",charge);
        note.put("triples",capable);note.put("measuredTriples",tested);
        note.put(AllocationPilotR24.ROUTES,alternatives);
        note.put(AllocationPilotR24.PROBES,probes);
        note.put(AllocationPilotR24.BUDGET,cost*probes);
        note.put(HankelScreenR24.ROUTES,learned);
        note.put(HankelScreenR24.PROBES,examined);
        note.put(HankelScreenR24.WORK_KEY,screenWork*examined);
        note.put("designs",winners);note.put("recent",memory);
        note.put("seal",hash(note));stats.put(NEXT,note);
    }
    static void validate(Map<?,?> ticket){
        var copy=new LinkedHashMap<Object,Object>(ticket);var seal=copy.remove("seal");
        check(hash(copy).equals(seal)&&ABI.equals(ticket.get("abi"))&&Boolean.FALSE.equals(ticket.get("formal")));
        int from=Math.toIntExact(number(ticket.get("from"))),end=Math.toIntExact(number(ticket.get("end")));
        long pairs=number(ticket.get("pairs")),n=number(ticket.get("pilots"));
        long extra=number(ticket.get("measuredTriples"));check(extra>=0&&extra<=n&&extra<=number(ticket.get("triples")));
        check(from>=0&&from<end&&end<=10000&&pairs>=n&&n>=0&&n<=Integer.MAX_VALUE
                &&number(ticket.get("work"))==(n*DESIGN_WORK+extra*TRIPLE_WORK)*end);
        recent(ticket);
        AllocationPilotR24.validate(ticket,from,end,n);
        HankelScreenR24.validate(ticket,from,end,n);
        var routes=object(ticket.get("designs"));
        check(LAWS.containsAll(routes.keySet())&&(n>0||routes.isEmpty()));
        for(Object role:routes.keySet()){
            Object choice=routes.get(role);
            check(TENSOR.equals(role)==object(choice).containsKey("interval"));
            var m=object(choice);decode(m);verify(object(m.get("matrix")),from,end);
        }
    }
    static Map<?,?> select(Map<?,?> ticket,EvalContextR27 c,int gen,String role){
        validate(ticket);
        int[] cuts=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
        role=FactorLawR24.source(role);
        check((LAWS.contains(role)||AllocationPolicyR24.kind(role)||HankelScreenR24.kind(role))&&gen-1==number(ticket.get("generation"))
                &&c.data.datasetHash.equals(ticket.get("dataset"))&&c.split.describe().equals(ticket.get("split"))
                &&cuts!=null&&cuts[0]==number(ticket.get("from"))&&cuts[1]==number(ticket.get("end")));
        var choices=AllocationPilotR24.catalog(ticket,role);
        return choices.containsKey(role)?object(choices.get(role)):null;
    }
    static void bind(Map<?,?> ticket,Map<?,?> cohort,List<?> ids){
        check(ticket.get("build").equals(cohort.get("build"))&&ticket.get("cohort").equals(cohort.get("digest"))
                &&ticket.get("cohort").equals(BirthCohortR24.digest(ids,cohort)));
        for(Object choice:AllocationPilotR24.all(ticket))for(String key:Arrays.asList("path","context","interval")){
            if(!object(choice).containsKey(key)){check("interval".equals(key));continue;}
            var m=object(object(choice).get(key));int i=Math.toIntExact(number(m.get("index")));
            check(i>=0&&i<ids.size()&&ids.get(i).equals(m.get("id"))&&ids.lastIndexOf(m.get("id"))==i
                    &&m.get("outcome").equals(((List<?>)cohort.get("outcomes")).get(i)));
        }
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(NEXT)==null)return null;
        var ticket=object(stats.get(NEXT));
        if(!c.data.datasetHash.equals(ticket.get("dataset"))||!c.split.describe().equals(ticket.get("split"))
                ||!build.equals(ticket.get("build")))return null;
        select(ticket,c,gen,JOINT);
        bind(ticket,object(stats.get(BirthCohortR24.KEY)),(List<?>)stats.get("birthPolicyHashes"));
        return ticket;
    }
    private SurfaceDesignR24(){}
}
