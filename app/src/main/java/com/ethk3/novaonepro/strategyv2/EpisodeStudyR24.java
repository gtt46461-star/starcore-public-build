package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.*;
import static com.ethk3.novaonepro.strategyv2.EpisodeRankR24.Cut;

/**
 * A retired formula can supply a question, never its grade. Re-open the
 * exposed cohort result and the actual pre-draw rankings before spending
 * one discretionary proposal on a duration-dependent rank transformation.
 * No change to the tournament result, the champion or the promotion budget.
 */
final class EpisodeStudyR24 {
    static final String OP="R24_RANK_RENEWAL",NEXT="rankQuestionR24",PREVIOUS="rankPriorR24",
            KEY="rankStudyR24",PAIR="rankComparisonR24";
    private static final String BELOW="/BELOW_HALF_BY_PAIRED_U";
    private static boolean below(String outcome){
        return ("R1"+BELOW).equals(outcome)||("R2"+BELOW).equals(outcome)||
                ("R1/"+StableSelectionR24.BELOW).equals(outcome)||("R2/"+StableSelectionR24.BELOW).equals(outcome);
    }
    private static boolean early(String result){
        return ("R0"+BELOW).equals(result)||("R0/"+StableSelectionR24.BELOW).equals(result);
    }
    private static final String[] CONTROL={"RETIRED_PARENT","NO_DURATION","NO_TRANSPORT","NO_TRANSFER"};
    private static String hash(Object o){return StatsR27.sha256(JsonR27.write(o));}
    private static void check(boolean ok){if(!ok)throw new IllegalStateException("R24_EPISODE_BINDING");}
    private static Map<?,?> row(Object o){check(o instanceof Map);return (Map<?,?>)o;}
    static boolean tracks(PolicySpecR27 s){return s!=null&&s.meta!=null&&OP.equals(s.meta.operator);}
    private static boolean source(PolicySpecR27 s,int depth){
        return s!=null&&s.meta!=null&&s.ast.modelPositions==0&&s.position!=0&&s.ast.depth()<depth
                &&ScoreCalendarR24.quantile(s)&&!EpisodeRankR24.present(s.ast)
                &&BirthGateR27.candidateContract(s).ok&&new FormulaMechanismR24(s).substantive;
    }
    private static boolean exposed(PolicyContrastR24 x){
        return x.available>=160&&x.actions>=32&&100L*x.hits>=34L*x.actions
                &&x.longestLoss>CertificateGateR27.MAX_LOSS_STREAK;
    }
    static void nominate(Map<String,Object> stats,SuccessiveHalvingR27.Result r,EvalContextR27 c,int gen){
        if(c.labels!=c.data.draws||c.split.trainSize()<800||stats.get(BirthCohortR24.KEY)==null)return;
        var cohort=row(stats.get(BirthCohortR24.KEY));
        List<?> ids=(List<?>)stats.get("birthPolicyHashes"),out=(List<?>)cohort.get("outcomes");
        double best=-1;
        int tested=0,selected=-1;
        SuccessiveHalvingR27.Candidate top=null;
        PolicyContrastR24 result=null;ActionDriftR24 chosen=null;
        for(var a:r.retired){
            String outcome=a.retiredRound+"/"+a.retiredReason;
            if(!(below(outcome)||early(outcome))||!source(a.spec,BirthGateR27.MAX_DEPTH))continue;
            CooperativeContinuationR26.poll();
            PolicyContrastR24 x=new PolicyContrastR24(a.trace,c);
            if(!exposed(x))continue;
            var drift=ActionDriftR24.observe(c,a.trace);
            if(drift!=null&&!drift.ordering())drift=null;
            // Allow a first-round retirement to supply a question only
            // after a complete 250-action comparison and an attribution
            // to rank. No early retirement can become a survivor here.
            if(early(outcome)&&drift==null)continue;
            int index=ids.indexOf(a.spec.policyHash());
            check(index>=0&&ids.lastIndexOf(a.spec.policyHash())==index&&(a.retiredRound+"/"+a.retiredReason).equals(out.get(index)));
            // Reserve attention for a repeatable deficiency in a supported
            // signal, without optimizing a particular issue, family or seed.
            tested++;
            double merit=StatsR27.wilson(x.hits,x.actions,StatsR27.Z95_ONE_SIDED)[0]*
                    StrictMath.log1p(x.longestLoss-CertificateGateR27.MAX_LOSS_STREAK);
            if(top==null||drift!=null&&chosen==null||(drift==null)==(chosen==null)
                    &&(merit>best||merit==best&&index<selected)){
                best=merit;top=a;result=x;selected=index;chosen=drift;
            }
        }
        if(top==null)return;
        Map<String,Object> q=new LinkedHashMap<>();
        q.put("kernel",EpisodeRankR24.ABI);q.put("dataset",c.data.datasetHash);q.put("split",c.split.describe());
        q.put("build",cohort.get("build"));q.put("cohort",cohort.get("digest"));q.put("generation",gen);
        q.put("formal",false);q.put("tested",tested);q.put("status",out.get(selected));q.put("index",selected);
        q.put("original",top.spec.fullJson());q.put("parent",top.spec.policyHash());
        if(chosen!=null)q.put(ActionDriftR24.KEY,chosen.values());
        q.put("scale",top.temperature);q.put("exposed",result.summary());
        q.put("digest",hash(q));stats.put(NEXT,q);
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(NEXT)==null)return null;
        var q=row(stats.get(NEXT));
        if(!c.data.datasetHash.equals(q.get("dataset"))||!c.split.describe().equals(q.get("split"))
                ||!build.equals(q.get("build")))return null;
        var p=original(q,c,gen);
        var cohort=row(stats.get(BirthCohortR24.KEY));
        List<?> ids=(List<?>)stats.get("birthPolicyHashes"),out=(List<?>)cohort.get("outcomes");
        int i=((Number)q.get("index")).intValue();
        check(i>=0&&i<ids.size()&&ids.size()==out.size()&&ids.get(i).equals(p.policyHash())
                &&out.get(i).equals(q.get("status"))&&build.equals(cohort.get("build"))
                &&q.get("cohort").equals(cohort.get("digest"))
                &&q.get("cohort").equals(BirthCohortR24.digest(ids,cohort)));
        return q;
    }
    static PolicySpecR27 original(Map<?,?> q,EvalContextR27 c,int gen){
        var m=new LinkedHashMap<>(q);Object expected=m.remove("digest");
        check(hash(m).equals(expected)&&EpisodeRankR24.ABI.equals(q.get("kernel"))
                &&(below((String)q.get("status"))||early((String)q.get("status"))&&q.containsKey(ActionDriftR24.KEY))
                &&(!q.containsKey(ActionDriftR24.KEY)||ActionDriftR24.read(q.get(ActionDriftR24.KEY)).ordering())
                &&Boolean.FALSE.equals(q.get("formal"))&&c.data.datasetHash.equals(q.get("dataset"))
                &&c.split.describe().equals(q.get("split"))&&((Number)q.get("generation")).doubleValue()==gen-1);
        var p=PolicySpecR27.parse((String)q.get("original"));
        check(p.fullJson().equals(q.get("original"))&&p.policyHash().equals(q.get("parent"))
                &&source(p,BirthGateR27.MAX_DEPTH));
        return p;
    }
    private static final String[] DESTINATION={"RETIRED_PARENT","RENEWAL","NO_INTERACTION","NO_BALANCE","SHORT_ONLY","NO_GATE"};
    private static final String[] EXCHANGE={"RETIRED_PARENT","RENEWAL","NO_INTERACTION","NO_BALANCE","SHORT_ONLY","NO_GATE",
            "NO_ARCHIVE","NO_CONTEXT","ORIGINAL_ASSIGNMENT"};
    private static boolean destination(PolicySpecR27 s){return ClockExchangeR24.joint(s.ast.op);}
    private static boolean exchange(PolicySpecR27 s){return ClockExchangeR24.kind(s.ast.op);}
    private static String[] controls(PolicySpecR27 s){return exchange(s)?EXCHANGE:destination(s)?DESTINATION:CONTROL;}
    private static boolean suitable(PolicySpecR27 p,boolean joint){
        return joint&&ScoreCalendarR24.uses(p)&&ClockExchangeR24.validate(ClockExchangeR24.wrap(p,1.))==null;
    }
    private static int fits(PolicySpecR27 p,boolean joint){return suitable(p,joint)?33:joint?21:15;}
    private static int streams(PolicySpecR27 p,boolean joint){return suitable(p,joint)?39:joint?30:21;}
    private static PolicySpecR27 formula(PolicySpecR27 parent,int gen,boolean joint,double scale){
        boolean locked=suitable(parent,joint);
        var ast=locked?ClockExchangeR24.wrap(parent,scale):
                PolicyAstR27.op(joint?RankDestinationR24.OP:EpisodeRankR24.GUARDED,parent.ast);
        return new PolicySpecR27(ast,parent.position,PolicySpecR27.Rule.SCORE_QUANTILE,0,
                locked?parent.rate:OpportunityClockR24.RATE,1,false,0,0,
                IdeaFamilyR27.meta(parent.meta.idea,OP,gen,parent.meta.seed,
                        locked?"保留原公式的出手条件，依据各期位置分配和成对换号的收益动态选择观察窗口":
                        joint?"用整列去向学习原排序在不同时段和位置路径下的误差":
                        "原公式连续漏选。学习各名次在不同失误时长与上期结果迁移后的转移概率",parent.policyHash()));
    }
    private static long unit(PolicySpecR27 p,boolean joint){
        return CreationBudgetR31.costUnits(p,1)+2048L+(suitable(p,joint)?ClockExchangeR24.UNITS:0)+
                (joint?RankDestinationR24.WORK:EpisodeRankR24.WORK+OpportunityClockR24.WORK);
    }
    static long cost(EvalContextR27 c,PolicySpecR27 p){return cost(c,p,false);}
    static long cost(EvalContextR27 c,PolicySpecR27 p,boolean joint){
        long rows=(long)fits(p,joint)*c.split.trainTo+(long)streams(p,joint)*c.split.selectTo;
        return rows*unit(p,joint)+2L*ChronologyControlR24.units(c.split.selectSize());
    }
    static Trace reopen(EvalContextR27 c,PolicySpecR27 p,Map<?,?> q){
        var original=FormulaExecutionR24.evaluate(c,p);
        var record=new PolicyContrastR24(original.trace,c);
        check(exposed(record)&&hash(record.summary()).equals(hash(q.get("exposed")))
                &&original.tau==((Number)q.get("scale")).doubleValue());
        if(q.containsKey(ActionDriftR24.KEY))ActionDriftR24.verify(q.get(ActionDriftR24.KEY),c,original.trace);
        return original.trace;
    }
    static Trace cut(EvalContextR27 c,PolicySpecR27 s,PolicySpecR27 parent,int start,int stop,
                     double tau,Cut mode,EpisodeRankR24.Audit audit){
        check(c.labels==c.data.draws&&start>=c.split.trainFrom&&start<stop&&stop<=c.split.selectTo
                &&EpisodeRankR24.kind(s.ast.op)&&s.ast.kids[0].toString().equals(parent.ast.toString()));
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                EpisodeRankR24.BYTES+OpportunityClockR24.BYTES+80L*stop,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease;var scores=c.borrowScoresR24(parent,stop)){
            double[] raw=new double[10*stop];
            EpisodeRankR24.fill(c.data,s.position,scores,c.labels,stop,raw,mode,audit,EpisodeRankR24.GUARDED.equals(s.ast.op),null);
            try(var input=PolicyAstR27.ScopedScoresR31.legacy(raw)){
                return ReplayEvaluatorR27.runScopedR31(s,input,c.data,c.labels,tau,start,stop);
            }
        }
    }
    static Trace alternative(EvalContextR27 c,PolicySpecR27 s,PolicySpecR27 parent,int start,int stop,
                             double tau,String mode,RankDestinationR24.Audit audit){
        if(!destination(s))return cut(c,s,parent,start,stop,tau,Cut.valueOf(mode),null);
        check(c.labels==c.data.draws&&start>=c.split.trainFrom&&start<stop&&stop<=c.split.selectTo
                &&s.ast.kids[0].equals(parent.ast)&&s.position==parent.position&&tau==1.);
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                RankDestinationR24.bytes(s.ast)+80L*stop,()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(var lease=request.lease;var scores=c.borrowScoresR24(parent,stop)){
            double[] raw=new double[10*stop];
            PolicySpecR27 readout=s;
            if("RENEWAL".equals(mode)){
                EpisodeRankR24.fill(c.data,s.position,scores,c.labels,stop,raw,Cut.FULL,null,true,null);
                if(exchange(s))readout=formula(parent,s.meta.generation,false,1.);
            }else if("ORIGINAL_ASSIGNMENT".equals(mode)){
                RankDestinationR24.fill(c.data,s.position,scores,c.labels,stop,raw,RankDestinationR24.Cut.FULL,null);
                readout=new PolicySpecR27(PolicyAstR27.op(RankDestinationR24.OP,parent.ast),parent.position,
                        PolicySpecR27.Rule.SCORE_QUANTILE,0,OpportunityClockR24.RATE,1,false,0,0,s.meta);
            }else RankDestinationR24.fill(s.ast,c.data,s.position,scores,c.labels,stop,raw,
                    RankDestinationR24.Cut.valueOf(mode),audit);
            try(var input=PolicyAstR27.ScopedScoresR31.legacy(raw)){
                return ReplayEvaluatorR27.runScopedR31(readout,input,c.data,c.labels,tau,start,stop);
            }
        }
    }
    static Map<String,Object> tail(EvalContextR27 c,PolicySpecR27 s,PolicySpecR27 p,int start,int end){
        double[] work=new double[10*start];
        Trace full=RankRepairR24.run(c,s,start,end,work);
        var result=new LinkedHashMap<String,Object>();
        result.put("from",start);result.put("to",end);result.put("temperature",full.temperature);
        var controls=new ArrayList<Object>();
        boolean clear=true;
        var reference=controls(s);
        for(int i=0;i<reference.length;i++){
            Trace ref=i==0?RankRepairR24.run(c,p,start,end,work):
                    alternative(c,s,p,start,end,full.temperature,reference[i],null);
            if(exchange(s)&&i==0)paired(full,ref,start,end);
            var counts=new RankRepairR24.Counts();
            for(int t=start;t<end;t++){
                if(!RankRepairR24.known(c.data,t,end)){counts.scheduled++;continue;}
                counts.see(full,ref,t);
            }
            boolean helped=counts.eligible()&&counts.raised>counts.dropped;
            Map<String,Object> row=counts.record();
            row.put("control",reference[i]);row.put("scale",ref.temperature);row.put("improved",helped);
            controls.add(row);clear&=helped;
        }
        result.put("controls",controls);result.put("passed",clear);return result;
    }
    static PolicySpecR27 propose(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,Map<String,Object> stats){
        return fit(c,gen,depth,paid,stats,false);
    }
    private static PolicySpecR27 fit(EvalContextR27 c,int gen,int depth,CreationBudgetR31 paid,
                                      Map<String,Object> stats,boolean repeat){
        if(gen<1||c.labels!=c.data.draws||stats.get(PREVIOUS)==null||c.split.trainSize()<800)return null;
        var q=row(stats.get(PREVIOUS));PolicySpecR27 parent=original(q,c,gen);
        var plan=new LinkedHashMap<String,Object>();stats.put(KEY,plan);
        plan.put("source",q.get("digest"));plan.put("parent",parent.policyHash());plan.put("generation",gen);
        plan.put("scope","QUESTION_FROM_EXPOSED_RETIREMENT");plan.put("formal",false);
        if(!source(parent,depth)){plan.put("state","DEPTH");return null;}
        boolean joint=q.containsKey(ActionDriftR24.KEY);
        var s=formula(parent,gen,joint,((Number)q.get("scale")).doubleValue());
        if(!BirthGateR27.fitsR24(s.ast,depth)||!BirthGateR27.candidateContract(s).ok||
                RouteGuardR24.reject(s.ast)!=null||!FormulaIdentityR341.graphChangeR24(parent,s)){
            plan.put("state","CONTRACT");return null;
        }
        if(q.containsKey(ActionDriftR24.KEY))plan.put(ActionDriftR24.KEY,q.get(ActionDriftR24.KEY));
        long charge=cost(c,parent,joint);plan.put("cost",charge);
        // All passes must fit. Price the longest replay as the maximum
        // operation, not the sum of the entire experiment as one slice.
        long per=unit(parent,joint);
        int fits=fits(parent,joint),streams=streams(parent,joint);
        long train=per*c.split.trainTo,select=per*c.split.selectTo;
        long calendar=ChronologyControlR24.units(c.split.selectSize());
        long peak=Math.max(Math.max(train,select),calendar);
        plan.put("peak",peak);
        plan.put("passes",Arrays.asList(fits,train,streams,select,2,calendar));
        if(!paid.quoteR24(charge,peak,repeat)){
            plan.put("state","BUDGET_WAIT");return null;
        }
        if(!repeat){
            for(int j=0;j<fits;j++)check(paid.reserveComparisonR24(parent.meta.idea,train));
            for(int j=0;j<streams;j++)check(paid.reserveComparisonR24(parent.meta.idea,select));
            for(int j=0;j<2;j++)check(paid.reserveComparisonR24(parent.meta.idea,calendar));
        }
        var request=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                512L*1024+256L*c.data.size(),()->Thread.currentThread().isInterrupted());
        if(!request.acquired())throw new MemoryBudgetR31.CapacityWait(request.reason);
        try(MemoryBudgetR31.Lease lease=request.lease){
            reopen(c,parent,q);
            int to=c.split.trainTo,from=to-Math.min(512,c.split.trainSize()/4);
            var pilot=s;
            if(exchange(s)){
                // The scale used in SELECT may use all of TRAIN. Its
                // earlier tail must only see the preceding prefix.
                double tau;
                try(var base=c.borrowScoresR24(parent,from)){
                    tau=RankRepairR24.scale(parent,c,base,from,new double[10*from]);
                }
                pilot=formula(parent,gen,true,tau);
                check(ClockExchangeR24.validate(pilot.ast)==null);
                plan.put("calibration",Arrays.asList(from,tau,pilot.policyHash(),to,s.ast.kids[1].param));
            }
            plan.put("child",s.policyHash());plan.put("tail",tail(c,pilot,parent,from,to));
            plan.put("state","PROPOSED");return s;
        }
    }
    static PolicySpecR27 admitted(Map<String,Object> stats,PolicySpecR27 s,EvalContextR27 c,int gen,int depth,
                                   CreationBudgetR31 paid){
        if(!tracks(s)||s.meta.parents.size()!=1||stats.get(KEY)==null||stats.get(PREVIOUS)==null)return null;
        var plan=row(stats.get(KEY));
        if(!"PROPOSED".equals(plan.get("state"))||!s.policyHash().equals(plan.get("child")))return null;
        var cold=new LinkedHashMap<String,Object>();cold.put(PREVIOUS,stats.get(PREVIOUS));
        var again=fit(c,gen,depth,paid,cold,true);
        return again!=null&&s.fullJson().equals(again.fullJson())&&hash(plan).equals(hash(cold.get(KEY)))
                ?original(row(stats.get(PREVIOUS)),c,gen):null;
    }
    static List<Integer> paired(Trace full,Trace parent,int start,int stop){
        int same=0,altered=0,saved=0,lost=0;
        for(int t=start;t<stop;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            check(full.skipped[t]==parent.skipped[t]);
            if(parent.skipped[t])continue;
            check(full.act[t]==parent.act[t]&&full.pHit[t]==parent.pHit[t]);
            boolean changed=false;
            for(int j=0;j<3;j++)changed|=full.k3[3*t+j]!=parent.k3[3*t+j];
            if(!full.act[t]){check(!changed);continue;}
            if(!changed){same++;continue;}
            altered++;
            if(full.hit[t]>parent.hit[t])saved++;
            if(full.hit[t]<parent.hit[t])lost++;
        }
        return Arrays.asList(same,altered,saved,lost);
    }
    static Map<String,Object> compare(Map<String,Object> stats,EvalContextR27 c,PolicySpecR27 s,Trace tr){
        var result=new LinkedHashMap<String,Object>();var plan=row(stats.get(KEY));
        result.put("plan",hash(plan));result.put("formal",false);result.put("scope","EXPOSED_RANK_RECOVERY");
        if(tr==null){result.put("state","NOT_EXECUTED");result.put("passed",false);return result;}
        check(tracks(s)&&s.policyHash().equals(plan.get("child")));
        Map<?,?> q=row(stats.get(PREVIOUS));
        PolicySpecR27 parent=original(q,c,s.meta.generation);
        var full=new PolicyContrastR24(tr,c);
        result.put("full",full.summary());
        check(destination(s)==q.containsKey(ActionDriftR24.KEY));
        if(destination(s)){
            var audit=new RankDestinationR24.Audit();
            var repeated=alternative(c,s,parent,c.split.trainFrom,c.split.selectTo,tr.temperature,"FULL",audit);
            for(int t=c.split.selectFrom;t<c.split.selectTo;t++){
                if((t&63)==0)CooperativeContinuationR26.poll();
                check(tr.skipped[t]==repeated.skipped[t]);
                if(tr.skipped[t])continue;
                check(tr.hit[t]==repeated.hit[t]&&tr.act[t]==repeated.act[t]&&tr.pActual[t]==repeated.pActual[t]&&
                        tr.pHit[t]==repeated.pHit[t]);
                for(int k=0;k<3;k++)check(tr.k3[3*t+k]==repeated.k3[3*t+k]);
            }
            result.put("destination",audit.receipt());
            if(exchange(s))result.put("exchange",audit.exchange.row(s.rate));
        }
        boolean pass=Boolean.TRUE.equals(row(plan.get("tail")).get("passed"))&&full.actions>0&&100L*full.hits>=35L*full.actions;
        var controls=new ArrayList<Object>();
        var reference=controls(s);
        for(int i=0;i<reference.length;i++){
            Trace ref=i==0?reopen(c,parent,q):alternative(c,s,parent,c.split.trainFrom,c.split.selectTo,
                    tr.temperature,reference[i],null);
            if(i==0&&exchange(s)){
                var swap=paired(tr,ref,c.split.selectFrom,c.split.selectTo);
                result.put("sameSchedule",swap);
                pass&=swap.get(2)>swap.get(3);
            }
            var arm=new PolicyContrastR24(ref,c);var diff=new PolicyContrastR24.Pair(tr,ref,c);
            boolean better=PermutationSearchR24.advantage(full,arm,diff)
                    &&full.hits*(long)arm.actions>arm.hits*(long)full.actions
                    &&full.longestLoss<=arm.longestLoss&&(i!=0||full.longestLoss<arm.longestLoss);
            Map<String,Object> item=new LinkedHashMap<>();item.put("arm",reference[i]);item.put("scale",ref.temperature);
            item.put("summary",arm.summary());item.put("pair",diff.summary());item.put("better",better);
            controls.add(item);pass&=better;
        }
        var chronology=ChronologyControlR24.run(c,tr,(1L+s.meta.generation)*((Number)q.get("tested")).longValue()*(destination(s)?1+reference.length:1));
        result.put("calendar",chronology.audit);pass&=chronology.passed();
        result.put("controls",controls);result.put("passed",pass);
        result.put("state",pass?"DEVELOPMENT_RECOVERY":"NO_RELIABLE_RECOVERY");
        return result;
    }
    static void measure(Map<String,Object> stats,List<Pending> all,EvalContextR27 c){
        if(stats.get(KEY)==null||!"PROPOSED".equals(row(stats.get(KEY)).get("state")))return;
        Pending found=null;
        for(Pending p:all)if("BORN".equals(p.state)&&tracks(p.spec)){
            check(found==null&&p.trace!=null&&p.spec.policyHash().equals(row(stats.get(KEY)).get("child")));
            found=p;
        }
        var result=compare(stats,c,found==null?null:found.spec,found==null?null:found.trace);
        stats.put(PAIR,result);
        if(found!=null)RankDestinationNoteR24.write(stats,c,found.spec,result);
    }
    static String inspect(Map<String,Object> stats,Pending p,EvalContextR27 c,int gen,int depth,
                          CreationBudgetR31 paid){
        var verdict=row(stats.get(PAIR));check(tracks(p.spec)&&hash(stats.get(KEY)).equals(verdict.get("plan"))
                &&p.spec.policyHash().equals(row(stats.get(KEY)).get("child"))&&Boolean.FALSE.equals(verdict.get("formal")));
        if(!Boolean.TRUE.equals(verdict.get("passed")))return OP+":NO_RELIABLE_RECOVERY";
        check(admitted(stats,p.spec,c,gen,depth,paid)!=null);
        var fresh=FormulaExecutionR24.evaluate(c,p.spec);check(fresh.tau==p.tau);
        if(p.trace!=null){
            var a=FormulaExecutionR24.measure(c,p.spec,gen,p.trace);
            var b=FormulaExecutionR24.measure(c,p.spec,gen,fresh.trace);
            check(a!=null&&b!=null&&a.proof.equals(b.proof));
        }
        check(hash(verdict).equals(hash(compare(stats,c,p.spec,fresh.trace))));
        return null;
    }
    private EpisodeStudyR24(){}
}
