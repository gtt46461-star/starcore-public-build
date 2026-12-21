package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.OrderDiscoveryR24.*;
import static com.ethk3.novaonepro.strategyv2.OrderFieldR24.need;
import static com.ethk3.novaonepro.strategyv2.RankTransportR24.*;

/** A clock and a conditional order have separate donors. The two prefix
 * operators compete before the training tail. All proposals, including
 * unsuccessful ones, pay for two cold reopens and all applicable controls.
 */
final class OrderStudyR24 {
    static final String OP="R24_ORDER_";
    static final List<String> LAWS=Collections.unmodifiableList(Arrays.asList(TENSOR,WALK));
    static final List<Cut> ARMS=Collections.unmodifiableList(Arrays.asList(
            Cut.TRANSFER,Cut.FIELD,Cut.LOCAL_ONLY,Cut.ADDITIVE,Cut.NO_SHAPE,
            Cut.OTHER_GRAPH,Cut.POOLED,Cut.LIFETIME,Cut.NO_PARENT_UPDATE,
            Cut.NO_DELAY,Cut.FROZEN,Cut.ALL_ROWS,Cut.NO_LOCAL,Cut.LOG_ONLY));
    static boolean tracks(PolicySpecR27 s){
        return s!=null&&s.meta!=null&&s.meta.operator!=null&&s.meta.operator.startsWith(OP);
    }
    static PolicySpecR27 combine(String law,int gen,PolicySpecR27 a,double ta,PolicySpecR27 b,double tb){
        var code=graph(law,a,ta,b,tb);
        return new PolicySpecR27(code,a.position,a.rule,a.program,a.threshold,a.rate,1.,false,0.,0.,
                IdeaFamilyR27.meta(a.meta.idea,OP+law,gen,a.meta.seed,
                    TENSOR.equals(law)?"以两条已执行公式的相交残差选取来源，按出手期重建排名交互":
                    "按已执行公式的双向排名构造有向循环，用迟到结算校正后续换号",
                    a.policyHash(),b.policyHash()));
    }
    static boolean budget(CreationBudgetR31 paid,PolicySpecR27[] parents,int until,int fit,int end,
                          Map<String,Object> plan,boolean cold){
        long input=16384L;
        for(var p:parents)input+=CreationBudgetR31.costUnits(p,1);
        long per=input+WORK;
        var fees=new ArrayList<Long>();
        for(int pass=0;pass<3;pass++){
            fees.add(input*until);fees.add(input*fit);
            for(int arm=0;arm<1+LAWS.size();arm++)fees.add(per*until);
            for(int arm=0;arm<3;arm++)fees.add(per*fit);
        }
        fees.add(input*fit);
        for(int pass=0;pass<2;pass++){
            // Both parents, full replay, reciprocal transfer, cold
            // executable and all separately evaluated ablations.
            for(int arm=0;arm<7+ARMS.size();arm++)fees.add(per*end);
            fees.add(ChronologyControlR24.units(end-fit));
            fees.add(16384L*end);
        }
        long sum=0,max=0;
        for(long price:fees){
            need(price>0);sum=Math.addExact(sum,price);max=Math.max(max,price);
        }
        plan.put("steps",fees);plan.put("cost",sum);
        if(sum>paid.generationCostUnits||max>paid.sliceCostUnits)return false;
        if(cold)return paid.spentThisGeneration()>=sum;
        if(sum>paid.generationCostUnits-paid.spentThisGeneration())return false;
        for(long x:fees)need(paid.reserveComparisonR24(parents[0].meta.idea,x));
        return true;
    }
    static Trace cut(EvalContextR27 c,PolicySpecR27 s,PolicySpecR27 a,PolicySpecR27 b,
                     int to,Cut mode,Audit audit){
        need(to>=cutoff(c)&&to<=c.split.selectTo&&c.labels==c.data.draws&&complete(s)
                &&a.position==s.position&&b.position==s.position&&s.ast.kids[0].equals(a.ast)
                &&s.ast.kids[1].equals(b.ast));
        try(var state=lease(c,BYTES+80L*to);var x=c.borrowScoresR24(a,to);var y=c.borrowScoresR24(b,to)){
            double[] raw=new double[to*10];
            fill(s.ast,c.data,s.position,x,y,c.labels,to,raw,mode,audit);
            try(var feed=PolicyAstR27.ScopedScoresR31.legacy(raw)){
                return ReplayEvaluatorR27.runScopedR31(s,feed,c.data,c.labels,1.,c.split.trainFrom,to);
            }
        }
    }
    static void same(Trace a,Trace b,int from,int end,boolean full){
        need(a.position==b.position&&a.to==end&&b.to==end&&a.from<=from&&b.from<=from);
        for(int j=from;j<end;j++){
            need(a.skipped[j]==b.skipped[j]);
            if(a.skipped[j])continue;
            need(a.act[j]==b.act[j]&&a.pHit[j]==b.pHit[j]);
            if(full){
                need(a.hit[j]==b.hit[j]&&a.pActual[j]==b.pActual[j]&&a.u[j]==b.u[j]);
                for(int k=0;k<3;k++)need(a.k3[j*3+k]==b.k3[j*3+k]);
            }
        }
    }
    static final class Race {
        final String law;
        final List<Object> summaries=new ArrayList<>();
        int wins,losses,worstStreak;
        double floor=1.,logGain,brierGain;
        Race(EvalContextR27 c,String name,Trace candidate,Trace base,int start,int stop){
            law=name;
            same(candidate,base,start,stop,false);
            for(int i=0;i<3;i++){
                int lo=start+(stop-start)*i/3,hi=start+(stop-start)*(i+1)/3;
                var paid=new CircuitControlsR24.Paid(c.data,candidate,base,lo,hi);
                var x=paid.outcomes;
                wins+=x.raised;losses+=x.dropped;
                double lower=x.own==0?0.:StatsR27.wilson(x.hits,x.own,StatsR27.Z95_ONE_SIDED)[0];
                floor=Math.min(floor,lower);worstStreak=Math.max(worstStreak,x.longest);
                logGain+=paid.likelihood;brierGain+=paid.proper;
                summaries.add(paid.receipt());
            }
        }
        boolean preferred(Race old){
            if(old==null)return true;
            if(floor!=old.floor)return floor>old.floor;
            if(worstStreak!=old.worstStreak)return worstStreak<old.worstStreak;
            if(wins-losses!=old.wins-old.losses)return wins-losses>old.wins-old.losses;
            if(brierGain!=old.brierGain)return brierGain>old.brierGain;
            return logGain>old.logGain;
        }
        Map<String,Object> review(){
            var m=new LinkedHashMap<String,Object>();m.put("law",law);m.put("parts",summaries);
            m.put("floor",floor);m.put("worstStreak",worstStreak);
            m.put("recovered",wins);m.put("lost",losses);
            m.put("brierGain",brierGain);m.put("logGain",logGain);return m;
        }
    }
    static PolicySpecR27 fit(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
            Map<String,Object> stats,String build,boolean cold){
        if(c.labels!=c.data.draws||gen<1||stats.get(PREVIOUS)==null
                ||c.split.trainSize()<800||c.split.selectTo>10000)return null;
        var prior=row(stats.get(PREVIOUS));var parent=parents(prior,c,gen,build);
        int start=c.split.trainFrom,stop=cutoff(c),end=c.split.trainTo;
        var plan=new LinkedHashMap<String,Object>();stats.put(PLAN,plan);
        plan.put("version",ABI);plan.put("scope","EXPOSED_COHORT_TRAIN_PREFIX");
        plan.put("dataset",c.data.datasetHash);plan.put("split",c.split.describe());
        plan.put("build",build);plan.put("generation",gen);plan.put("question",prior.get("digest"));
        plan.put("formal",false);plan.put("independent",false);
        plan.put("examined",prior.get("examined"));plan.put("depth",depth);
        if(!budget(paid,parent,stop,end,c.split.selectTo,plan,cold)){
            plan.put("state","BUDGET_WAIT");return null;
        }
        try(var state=lease(c,(1024L<<10)+960L*c.data.size())){
            var verified=replay(prior,c,parent);
            var a=parent[0];var b=parent[1];
            double ta=verified[0].tau,tb=verified[1].tau;
            if(!pair(verified[0],verified[1],depth)){plan.put("state","DEPTH");return null;}
            var source=combine(TENSOR,gen,a,ta,b,tb);
            var base=cut(c,source,a,b,stop,Cut.IDENTITY,null);
            var trials=new ArrayList<Object>();
            Race best=null;
            for(String law:LAWS){
                var test=combine(law,gen,a,ta,b,tb);
                var result=cut(c,test,a,b,stop,Cut.FULL,null);
                var rank=new Race(c,law,result,base,start,stop);
                trials.add(rank.review());
                if(rank.preferred(best))best=rank;
            }
            plan.put("prefix",trials);plan.put("law",best.law);
            // Freeze the choice and both fitted temperatures before the tail.
            var chosen=combine(best.law,gen,a,ta,b,tb);
            var held=cut(c,chosen,a,b,end,Cut.FULL,null);
            var control=cut(c,chosen,a,b,end,Cut.IDENTITY,null);
            same(held,control,stop,end,false);
            var donor=cut(c,chosen,a,b,end,Cut.TRANSFER,null);
            var x=new CircuitControlsR24.Paid(c.data,held,control,stop,end);
            var y=new CircuitControlsR24.Paid(c.data,held,donor,stop,end);
            plan.put("tailFrom",stop);plan.put("tailTo",end);
            plan.put("tail",x.receipt());plan.put("tailTransfer",y.receipt());
            plan.put("supported",x.contributes()&&x.outcomes.eligible()&&y.contributes()&&y.outcomes.eligible());
            // Refit only now on the entire permitted train interval.
            double left=c.temperature(a),right=c.temperature(b);
            if(!(left>=.05&&left<=20.&&right>=.05&&right<=20.)){
                plan.put("state","READOUT_RANGE");return null;
            }
            var s=combine(best.law,gen,a,left,b,right);
            if(!BirthGateR27.fitsR24(s.ast,depth)||!BirthGateR27.candidateContract(s).ok
                    ||RouteGuardR24.reject(s.ast)!=null||!new FormulaMechanismR24(s).substantive
                    ||!FormulaIdentityR341.graphChangeR24(a,s)||!FormulaIdentityR341.graphChangeR24(b,s)){
                plan.put("state","CONTRACT");return null;
            }
            plan.put("child",s.policyHash());plan.put("formula",s.fullJson());
            plan.put("state","PROPOSED");return s;
        }
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
                                 Map<String,Object> stats,String build){
        need(stats.get(PLAN)==null);
        return fit(c,gen,depth,paid,stats,build,false);
    }
    static PolicySpecR27[] bound(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,int gen,String build){
        need(complete(s)&&tracks(s)&&s.meta.generation==gen&&s.meta.operator.equals(OP+s.ast.op));
        var q=row(stats.get(PREVIOUS));var plan=row(stats.get(PLAN));
        var p=parents(q,c,gen,build);
        need("PROPOSED".equals(plan.get("state"))&&q.get("digest").equals(plan.get("question"))
                &&s.fullJson().equals(plan.get("formula"))&&s.policyHash().equals(plan.get("child"))
                &&s.fullJson().equals(combine(s.ast.op,gen,p[0],s.ast.kids[2].param,p[1],s.ast.kids[5].param).fullJson()));
        return p;
    }
    static Map<String,PolicySpecR27> admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,
            int gen,int depth,CreationBudgetR31 paid,String build){
        if(!tracks(s)||!complete(s)||!s.meta.operator.equals(OP+s.ast.op)
                ||stats.get(PLAN)==null||stats.get(PREVIOUS)==null)return null;
        var plan=row(stats.get(PLAN));
        if(!s.fullJson().equals(plan.get("formula"))||!"PROPOSED".equals(plan.get("state")))return null;
        var cold=new LinkedHashMap<String,Object>();cold.put(PREVIOUS,stats.get(PREVIOUS));
        var rebuilt=fit(c,gen,depth,paid,cold,build,true);
        if(rebuilt==null||!s.fullJson().equals(rebuilt.fullJson())||!hash(plan).equals(hash(cold.get(PLAN))))return null;
        var lineage=new LinkedHashMap<String,PolicySpecR27>();
        for(var p:bound(stats,s,c,gen,build))lineage.put(p.policyHash(),p);
        if(!FlowStudyR24.inherited(s,lineage)||!RemapStudyR24.inherited(s,lineage)
                ||!CircuitStudyR24.inherited(s,lineage)||!SurfaceStudyR24.inherited(s,lineage))return null;
        return lineage;
    }
    static String duplicate(BirthGateR27 gate,EvalContextR27 c,PolicySpecR27 s,Map<String,PolicySpecR27> lineage,int[] sig){
        need(lineage.size()==2&&complete(s));
        try(var lease=lease(c,(512L<<10)+384L*c.data.size())){
            int j=0;
            for(String key:s.meta.parents){
                var p=lineage.get(key);
                need(p!=null&&key.equals(p.policyHash())&&p.ast.equals(s.ast.kids[j]));
                try(var source=c.borrowScoresR24(p,c.split.trainTo)){
                    var t=ReplayEvaluatorR27.runScopedR31(p,source,c.data,c.labels,s.ast.kids[2+3*j].param,
                            c.split.trainFrom,c.split.trainTo);
                    int[] old=gate.signature(t);
                    if(Arrays.equals(sig,old))return "SIGNATURE_EQUALS_PARENT";
                    if(BirthGateR27.jaccard(sig,old)>=BirthGateR27.DUPLICATE_JACCARD)return "JACCARD>=0.95:"+key;
                }
                j++;
            }
        }
        return null;
    }
    static Map<String,Object> facts(Audit a){
        a.check();
        var m=new LinkedHashMap<String,Object>();
        m.put("span",a.opened);m.put("gap",a.missed);m.put("alone",a.alone);m.put("joint",a.paired);
        m.put("closed",a.matured);m.put("late",a.late);m.put("trained",a.trained);m.put("expired",a.expired);
        m.put("voided",a.voided);m.put("stale",a.stale);m.put("unused",a.discarded);m.put("open",a.open);
        m.put("planned",a.nominated);m.put("scheduled",a.active);m.put("fallback",a.filled);m.put("due",a.settled);
        m.put("credited",a.credited);m.put("localFits",a.localFits);m.put("treeFits",a.decided);
        m.put("reordered",a.swapped);m.put("won",a.earned);m.put("lost",a.hurt);
        m.put("restarts",a.restarts);m.put("retired",a.retired);m.put("splits",a.splits);
        m.put("depth",a.deepest);m.put("switches",a.changes);
        var counts=new ArrayList<Object>();
        for(int i=0;i<a.used.length;i++)counts.add(Arrays.asList(a.used[i],a.resolved[i],a.different[i],
                a.recovered[i],a.lost[i],a.logGain[i],a.brierGain[i]));
        m.put("experts",counts);return m;
    }
    static int net(Trace t,int j){return !t.skipped[j]&&t.act[j]?99*t.hit[j]-30:0;}
    static Map<String,Object> factorial(EvalContextR27 c,Trace aa,Trace ab,Trace ba,Trace bb){
        int from=c.split.selectFrom,to=c.split.selectTo;
        same(aa,ab,from,to,false);same(bb,ba,from,to,false);
        int a=0,b=0,u=0,v=0,together=0,onlyA=0,onlyB=0,lossA=0,lossB=0;
        for(int j=from;j<to;j++){
            if(aa.skipped[j]||bb.skipped[j]){
                if(!aa.skipped[j]){onlyA++;lossA+=net(aa,j);}
                if(!bb.skipped[j]){onlyB++;lossB+=net(bb,j);}
                continue;
            }
            together++;a+=net(aa,j);b+=net(bb,j);u+=net(ab,j);v+=net(ba,j);
        }
        var r=new LinkedHashMap<String,Object>();
        r.put("common",together);r.put("onlyClock",onlyA);r.put("onlyRank",onlyB);
        r.put("coverageDelta",lossA-lossB);
        r.put("cells",Arrays.asList(a,u,v,b));
        r.put("rankAtFixedClock",Arrays.asList(u-a,b-v));
        r.put("clockAtFixedRank",Arrays.asList(a-v,u-b));
        r.put("interaction",u-a-b+v);
        // A transfer assigns sorted bins, it cannot break exact ties.
        r.put("unit","EXPOSED_NET_TENTHS");return r;
    }
    static Map<String,Object> compare(Map<String,Object> stats,EvalContextR27 c,PolicySpecR27 s,Trace actual,String build){
        int gen=s.meta.generation,from=c.split.selectFrom,end=c.split.selectTo;
        var q=row(stats.get(PREVIOUS));var plan=row(stats.get(PLAN));
        var parent=bound(stats,s,c,gen,build);var a=parent[0];var b=parent[1];
        var review=new LinkedHashMap<String,Object>();
        review.put("plan",hash(plan));review.put("scope","EXPOSED_COHORT_SELECT");
        review.put("formal",false);review.put("independent",false);
        try(var state=lease(c,(1024L<<10)+1400L*c.data.size())){
            var x=FormulaExecutionR24.evaluate(c,a);var y=FormulaExecutionR24.evaluate(c,b);
            need(x.tau==s.ast.kids[2].param&&y.tau==s.ast.kids[5].param);
            var evidence=new Audit();
            Trace full=cut(c,s,a,b,end,Cut.FULL,evidence);
            same(full,x.trace,c.split.trainFrom,end,false);
            if(actual!=null)same(actual,full,c.split.trainFrom,end,true);
            var study=new CircuitControlsR24(c,full,actual!=null&&Boolean.TRUE.equals(plan.get("supported")));
            review.put("result",study.full.summary());review.put("process",facts(evidence));
            review.put("executed",actual!=null);
            var clock=study.add("CLOCK_PARENT",x.trace,true);
            var ranking=study.add("RANK_PARENT",y.trace,true);
            need(clock.retimed==0&&clock.gaps==0);
            var reverse=combine(s.ast.op,gen,b,y.tau,a,x.tau);
            var ba=cut(c,reverse,b,a,end,Cut.TRANSFER,null);
            study.add("RECIPROCAL",ba,false);
            for(Cut mode:ARMS){
                CooperativeContinuationR26.poll();
                var rival=cut(c,s,a,b,end,mode,null);
                if(mode!=Cut.NO_PARENT_UPDATE&&mode!=Cut.FROZEN)same(full,rival,from,end,false);
                if(mode==Cut.TRANSFER)review.put("factorial",factorial(c,x.trace,rival,ba,y.trace));
                study.add(mode.name(),rival,mode==Cut.TRANSFER||mode==Cut.ADDITIVE);
            }
            // All ordered pairs, failed hypotheses and information used
            // for choosing between the two laws enter the search charge.
            long attempts=Math.multiplyExact(1L+gen,Math.multiplyExact(
                    (long)count(q.get("examined"))*LAWS.size(),4+ARMS.size()));
            var calendar=ChronologyControlR24.run(c,full,attempts);
            review.put("attempts",attempts);review.put("calendar",calendar.audit);
            review.put("controls",study.controls);review.put("compared",study.distinct);
            review.put("improved",study.improved);
            boolean pass=study.passed&&calendar.passed()&&ranking.contributes()&&clock.contributes();
            review.put("passed",pass);
            review.put("state",actual==null?"STUDY_ONLY":pass?"DEVELOPMENT_GAIN":"NO_RELIABLE_GAIN");
        }
        return review;
    }
    static void measure(Map<String,Object> stats,List<Pending> pending,EvalContextR27 c,String build){
        if(stats.get(PLAN)==null)return;
        var plan=row(stats.get(PLAN));if(!"PROPOSED".equals(plan.get("state")))return;
        Pending found=null;
        for(Pending p:pending)if(tracks(p.spec)&&plan.get("formula").equals(p.spec.fullJson())){
            need(found==null);found=p;
        }
        need(found!=null);boolean admitted="BORN".equals(found.state);
        if(admitted)need(found.trace!=null);
        Map<String,Object> result;
        if(admitted||"DUPLICATE_BEHAVIOR".equals(found.state)||"NO_OP".equals(found.state)){
            result=compare(stats,c,found.spec,admitted?found.trace:null,build);
        }else{
            bound(stats,found.spec,c,found.spec.meta.generation,build);
            result=new LinkedHashMap<>();result.put("plan",hash(plan));
            result.put("state","NOT_EXECUTED");result.put("executed",false);result.put("passed",false);
            result.put("formal",false);result.put("independent",false);
        }
        result.put("admission",found.state);result.put("reason",found.reason);
        stats.put(REVIEW,result);
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,int depth,
                          CreationBudgetR31 paid,String build){
        need(admitted(stats,p.spec,c,gen,depth,paid,build)!=null);
        var result=row(stats.get(REVIEW));
        need(Boolean.TRUE.equals(result.get("executed"))&&Boolean.FALSE.equals(result.get("formal"))
                &&Boolean.FALSE.equals(result.get("independent")));
        var item=FormulaExecutionR24.evaluate(c,p.spec);
        need(item.tau==1.&&item.tau==p.tau);
        if(p.trace!=null)same(p.trace,item.trace,c.split.trainFrom,c.split.selectTo,true);
        var fresh=compare(stats,c,p.spec,item.trace,build);
        fresh.put("admission",p.state);fresh.put("reason",p.reason);
        need(hash(fresh).equals(hash(result)));
        return Boolean.TRUE.equals(result.get("passed"))?null:OP+p.spec.ast.op+":NO_RELIABLE_GAIN";
    }
}
