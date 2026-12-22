package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.OrderFieldR24.need;
import static com.ethk3.novaonepro.strategyv2.RankTransportR24.*;
import static com.ethk3.novaonepro.strategyv2.SuccessiveHalvingR27.Candidate;

/**
 * Re-pair executed policies at their actual target. The union of the
 * retired and retained cohort is sorted by identity before acquisition;
 * SELECT order and SELECT payoffs cannot rank the pairs. The population
 * itself has been exposed and must never be called a holdout.
 */
final class OrderDiscoveryR24 {
    static final String ABI="R24_ORDER_ROLES_2",NEXT="orderQuestionR24",PREVIOUS="orderPriorR24",
            SEARCH="orderAcquisitionR24",SLOTS="orderSlotsR24",PLAN="orderFitR24",REVIEW="orderReviewR24";
    static String hash(Object x){return StatsR27.sha256(JsonR27.write(x));}
    static Map<?,?> row(Object x){need(x instanceof Map);return (Map<?,?>)x;}
    static int count(Object x){
        need(x instanceof Number);var n=(Number)x;
        need(n.intValue()>=0&&n.doubleValue()==n.intValue());return n.intValue();
    }
    static int cutoff(EvalContextR27 c){
        return c.split.trainTo-Math.min(512,c.split.trainSize()/4);
    }
    static boolean source(PolicySpecR27 p,int depth){
        if(!clock(p)||p.position==0||p.meta==null||p.ast.modelPositions!=0||p.ast.depth()>=depth
                ||present(p.ast)||p.ast.constants()>BirthGateR27.MAX_CONSTANTS-7
                ||!BirthGateR27.candidateContract(p).ok||!new FormulaMechanismR24(p).substantive)
            return false;
        if(BranchUpdateR24.validate(BranchUpdateR24.branch(p,p.temperature,true))!=null)return false;
        for(var x:PolicyAstR27.nodes(p.ast))if("family".equals(x.op))return false;
        return true;
    }
    static final class Operand {
        final int index;
        final PolicySpecR27 p;
        final String status,strategy,structure;
        final double tau;
        final short[] evidence;
        Operand(PolicySpecR27 source,int ix,String outcome,EvalContextR27 c){
            p=source;index=ix;status=outcome;
            strategy=new FormulaMechanismR24(p).strategy;
            structure=FormulaIdentityR341.structure(p);
            int from=c.split.trainFrom,until=cutoff(c);
            try(var raw=c.borrowScoresR24(p,until)){
                tau=RankRepairR24.scale(p,c,raw,until,new double[10*until]);
                var tr=ReplayEvaluatorR27.runScopedR31(p,raw,c.data,c.labels,tau,from,until);
                evidence=OrderWitnessR24.tape(c,tr,from,until);
            }
        }
        Map<String,Object> record(){
            var m=new LinkedHashMap<String,Object>();
            m.put("index",index);m.put("status",status);
            m.put("program",p.fullJson());m.put("key",p.policyHash());m.put("structure",structure);
            m.put("strategy",strategy);m.put("scale",tau);
            var b=new StringBuilder();
            for(short v:evidence)b.append((int)v).append('/');
            m.put("tape",StatsR27.sha256(b.toString()));
            return m;
        }
    }
    static boolean pair(Operand a,Operand b,int depth){
        if(a==b||a.index==b.index||a.p.position!=b.p.position||a.strategy.equals(b.strategy)
                ||a.structure.equals(b.structure)||a.p.ast.equals(b.p.ast)
                ||a.tau<.05||a.tau>20.||b.tau<.05||b.tau>20.)return false;
        // The same two operands are also replayed in reverse.
        var tree=graph(TENSOR,a.p,a.tau,b.p,b.tau);
        return BirthGateR27.fitsR24(tree,depth)&&RouteGuardR24.reject(tree)==null;
    }
    static MemoryBudgetR31.Lease lease(EvalContextR27 c,long n){
        var r=c.cache.memoryBudgetR31().tryAcquire(ABI,MemoryBudgetR31.Kind.RESEARCH,
                n,()->Thread.currentThread().isInterrupted());
        if(!r.acquired())throw new MemoryBudgetR31.CapacityWait(r.reason);
        return r.lease;
    }
    static void nominate(Map<String,Object> stats,SuccessiveHalvingR27.Result r,EvalContextR27 c,
                         int gen,int depth,CreationBudgetR31 budget,String build){
        if(c.labels!=c.data.draws||c.split.trainSize()<800||c.split.selectTo>10000||
                stats.get(BirthCohortR24.KEY)==null||c.split.trainTo!=c.split.selectFrom)return;
        var cohort=row(stats.get(BirthCohortR24.KEY));
        List<?> ids=(List<?>)stats.get("birthPolicyHashes"),out=(List<?>)cohort.get("outcomes");
        need(build.equals(cohort.get("build"))&&ids.size()==out.size()
                &&BirthCohortR24.digest(ids,cohort).equals(cohort.get("digest")));
        var union=new ArrayList<Candidate>(r.retired);union.addAll(r.survivors);
        union.sort(Comparator.comparing(k->k.spec.policyHash()));
        var usable=new ArrayList<Candidate>();
        int[] widths=new int[11];
        for(var k:union){
            CooperativeContinuationR26.poll();
            if(!source(k.spec,depth))continue;
            widths[k.spec.position]++;usable.add(k);
        }
        var report=new LinkedHashMap<String,Object>();
        stats.put(SEARCH,report);
        report.put("version",ABI);report.put("generation",gen);report.put("source",cohort.get("digest"));
        report.put("depth",depth);report.put("dataset",c.data.datasetHash);
        report.put("union",union.size());report.put("eligible",usable.size());report.put("until",cutoff(c));
        report.put("formal",false);report.put("independent",false);
        report.put("scope","EXPOSED_COHORT_TRAIN_PREFIX");
        int stop=cutoff(c);long sum=0,limit=0;
        var prices=new ArrayList<Long>();
        for(var z:usable){
            var p=z.spec;
            long jobs=widths[p.position]-1;
            long each=jobs==0?0:(4096L+96L*jobs+CreationBudgetR31.costUnits(p,1))*stop;
            prices.add(each);sum=Math.addExact(sum,each);limit=Math.max(limit,each);
        }
        report.put("quote",sum);
        if(sum==0){report.put("state","NO_PARTNERS");return;}
        if(limit>budget.sliceCostUnits||sum>budget.generationCostUnits-budget.spentThisGeneration()){
            report.put("state","BUDGET_WAIT");return;
        }
        for(int j=0;j<prices.size();j++)if(prices.get(j)>0)
            need(budget.reserveComparisonR24(usable.get(j).spec.meta.idea,prices.get(j)));
        report.put("paid",sum);
        try(var lease=lease(c,(512L<<10)+576L*stop+(2L*stop+1024L)*usable.size())){
            List<Operand> pool=new ArrayList<>();
            for(int j=0;j<prices.size();j++)if(prices.get(j)>0){
                var k=usable.get(j);int i=ids.indexOf(k.spec.policyHash());
                need(i>=0&&ids.lastIndexOf(k.spec.policyHash())==i);
                var reason=k.retiredRound==null?BirthCohortR24.KEEP:k.retiredRound+"/"+k.retiredReason;
                need(reason.equals(out.get(i)));
                pool.add(new Operand(k.spec,i,reason,c));
            }
            int tried=0,supported=0,saturated=0;
            var previous=new LinkedHashSet<String>();
            if(stats.get(PREVIOUS)!=null)previous.addAll(trail(row(stats.get(PREVIOUS))));
            Operand first=null,second=null;
            OrderWitnessR24 best=null;
            String identity=null;
            int avoided=0;
            for(var a:pool)for(var b:pool){
                if(!pair(a,b,depth))continue;
                CooperativeContinuationR26.poll();
                tried++;
                String key=hash(Arrays.asList(a.p.position,a.strategy,b.strategy));
                if(previous.contains(key)){avoided++;continue;}
                var evidence=new OrderWitnessR24(a.evidence,b.evidence);
                if(!evidence.supported)continue;
                if(!evidence.usable){saturated++;continue;}
                supported++;
                if(evidence.preferred(best)){
                    first=a;second=b;best=evidence;identity=key;
                }
            }
            report.put("examined",tried);report.put("supported",supported);report.put("excluded",avoided);
            report.put("rejectedClock",saturated);
            if(best==null){report.put("state","NO_SUPPORTED_PAIR");return;}
            report.put("state","QUESTION");report.put("identity",identity);
            var q=new LinkedHashMap<String,Object>();
            q.put("version",ABI);q.put("dataset",c.data.datasetHash);q.put("split",c.split.describe());
            q.put("cohort",cohort.get("digest"));q.put("generation",gen);q.put("build",build);
            q.put("search",hash(report));q.put("examined",tried);q.put("supported",supported);
            q.put("from",c.split.trainFrom);q.put("until",stop);
            q.put("clock",first.record());q.put("rank",second.record());q.put("evidence",best.summary());
            previous.add(identity);
            while(previous.size()>24)previous.remove(previous.iterator().next());
            q.put("identity",identity);q.put("trail",new ArrayList<>(previous));
            q.put("independent",false);q.put("formal",false);q.put("digest",hash(q));
            stats.put(NEXT,q);
        }
    }
    static List<String> trail(Map<?,?> q){
        need(q.get("trail") instanceof List);
        var out=new ArrayList<String>();
        for(Object value:(List<?>)q.get("trail")){
            need(value instanceof String&&((String)value).matches("[0-9a-f]{64}")&&!out.contains(value));
            out.add((String)value);
        }
        need(!out.isEmpty()&&out.size()<=24&&out.get(out.size()-1).equals(q.get("identity")));
        return out;
    }
    static PolicySpecR27 read(Map<?,?> v){
        var p=PolicySpecR27.parse((String)v.get("program"));
        need(source(p,BirthGateR27.MAX_DEPTH)&&p.fullJson().equals(v.get("program"))
                &&p.policyHash().equals(v.get("key"))
                &&FormulaIdentityR341.structure(p).equals(v.get("structure"))
                &&new FormulaMechanismR24(p).strategy.equals(v.get("strategy")));
        return p;
    }
    static PolicySpecR27[] parents(Map<?,?> q,EvalContextR27 c,int gen,String build){
        var copy=new LinkedHashMap<>(q);
        Object pin=copy.remove("digest");
        need(hash(copy).equals(pin)&&ABI.equals(q.get("version"))&&build.equals(q.get("build"))
                &&c.data.datasetHash.equals(q.get("dataset"))&&c.split.describe().equals(q.get("split"))
                &&count(q.get("generation"))==gen-1&&count(q.get("from"))==c.split.trainFrom
                &&count(q.get("until"))==cutoff(c)&&count(q.get("examined"))>=count(q.get("supported"))
                &&count(q.get("supported"))>0&&Boolean.FALSE.equals(q.get("formal"))
                &&Boolean.FALSE.equals(q.get("independent"))&&!trail(q).isEmpty());
        var a=row(q.get("clock"));var b=row(q.get("rank"));
        var left=read(a);var right=read(b);
        need(left.position==right.position&&count(a.get("index"))!=count(b.get("index"))
                &&!left.policyHash().equals(right.policyHash())&&
                hash(Arrays.asList(left.position,a.get("strategy"),b.get("strategy"))).equals(q.get("identity")));
        return new PolicySpecR27[]{left,right};
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(NEXT)==null)return null;
        var q=row(stats.get(NEXT));
        if(!c.data.datasetHash.equals(q.get("dataset"))||!build.equals(q.get("build"))
                ||!c.split.describe().equals(q.get("split")))return null;
        var parents=parents(q,c,gen,build);
        var report=row(stats.get(SEARCH));
        need(hash(report).equals(q.get("search"))&&"QUESTION".equals(report.get("state"))
                &&count(q.get("examined"))==count(report.get("examined"))
                &&count(q.get("supported"))==count(report.get("supported"))
                &&q.get("identity").equals(report.get("identity"))&&q.get("cohort").equals(report.get("source"))
                &&count(report.get("generation"))==gen-1);
        var cohort=row(stats.get(BirthCohortR24.KEY));
        List<?> ids=(List<?>)stats.get("birthPolicyHashes"),out=(List<?>)cohort.get("outcomes");
        need(ids.size()==out.size()&&q.get("cohort").equals(BirthCohortR24.digest(ids,cohort))
                &&q.get("cohort").equals(cohort.get("digest"))&&build.equals(cohort.get("build"))
                &&SplitR27.SELECT.equals(cohort.get("role"))&&c.data.datasetHash.equals(cohort.get("dataset"))
                &&count(cohort.get("generation"))==gen-1&&count(cohort.get("rows"))==c.split.selectSize());
        for(int j=0;j<2;j++){
            var v=row(q.get(j==0?"clock":"rank"));int i=count(v.get("index"));
            need(i<ids.size()&&parents[j].policyHash().equals(ids.get(i))
                    &&v.get("status").equals(out.get(i))
                    &&!BirthCohortR24.STOP.equals(out.get(i))&&!BirthCohortR24.DEFER.equals(out.get(i)));
        }
        return q;
    }
    static Operand[] replay(Map<?,?> q,EvalContextR27 c,PolicySpecR27[] p){
        Operand[] data=new Operand[2];
        for(int j=0;j<2;j++){
            var v=row(q.get(j==0?"clock":"rank"));
            data[j]=new Operand(p[j],count(v.get("index")),(String)v.get("status"),c);
            need(hash(data[j].record()).equals(hash(v)));
        }
        need(pair(data[0],data[1],BirthGateR27.MAX_DEPTH));
        var test=new OrderWitnessR24(data[0].evidence,data[1].evidence);
        need(test.usable&&hash(test.summary()).equals(hash(q.get("evidence"))));
        return data;
    }
}
