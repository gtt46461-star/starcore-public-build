package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.*;

/**
 * Prespecified development comparisons. Stage four freezes the losses
 * before elimination. Stage five joins actual outcomes to those trials.
 * No comparison here creates a formal score or a confirmation exposure.
 */
final class DevelopmentPairsR35 {
    static final String KEY="developmentPairsR35", COST="SELECT_NODE_ROWS", COMPLETE="ALL_PARENTS_COMPLETE";
    static final String WINDOW="H_SELECT|64|4|200|BRIER_HALF|ALL_PARENTS|V1";
    static final String SEALED="R35_DEVELOPMENT_COHORT_1";
    private DevelopmentPairsR35(){}
    private static void require(boolean ok){
        if(!ok)throw new IllegalStateException("R35_DEVELOPMENT_PAIR_PROOF");
    }
    private static void poll(){CooperativeContinuationR26.poll();}
    static String operator(String original,int parents){
        if(parents<2)return original;
        return (original.startsWith("F_")?"FUSION/":"CROSS/")+original;
    }
    static String parentKey(Collection<String> ids){
        return StatsR27.sha256(JsonR27.write(new ArrayList<>(new TreeSet<>(ids))));
    }

    /** Only SELECT losses and precommitted physical actions. A parent can
     * be retained in compact form without keeping its training features. */
    static final class Readout {
        final int start,position;
        final double[] loss;
        final short[] acts;
        final String program,source,dataset;
        Readout(PolicySpecR27 spec,ReplayEvaluatorR27.Trace t,EvalContextR27 ctx){
            start=ctx.split.selectFrom;position=spec.position;
            program=spec.policyHash();dataset=ctx.data.datasetHash;source=ctx.cache.sourceForCreditR35(ctx.split.selectTo);
            require(t.position==position&&t.from==ctx.split.trainFrom&&t.to==ctx.split.selectTo
                    &&t.auditFrom==start&&t.selectLossR35!=null&&t.selectLossR35.length==t.to-start);
            loss=t.selectLossR35.clone();acts=new short[loss.length];
            for(int i=0;i<loss.length;i++){
                if((i&255)==0)poll();
                int row=start+i;
                if(t.skipped[row]){loss[i]=Double.NaN;acts[i]=-1;continue;}
                require(loss[i]>=0&&loss[i]<=1);
                if(t.act[row]){
                    int mask=MemberChoicesR24.choice(t,row);
                    require(t.hit[row]==0||t.hit[row]==1);
                    acts[i]=(short)((t.at(row)<<11)|(t.hit[row]<<10)|mask);
                }
            }
        }
    }
    static Readout capture(Member m,EvalContextR27 c){
        if(c.labels!=c.data.draws||m.trace==null||m.trace.selectLossR35==null)return null;
        return new Readout(m.spec,m.trace,c);
    }
    private static final class Pair {
        final ResearchGainR30R1 gain;
        final String id;
        int both,rescued,lost,changed,switched,baselineOnly,childOnly,shared,missed;
        Pair(String id,EvalContextR27 c,Readout prior,ReplayEvaluatorR27.Trace t){
            this.id=id;
            int from=c.split.selectFrom,end=c.split.selectTo;
            gain=new ResearchGainR30R1(c.data.ordinals[from],c.data.ordinals[end-1],64,4,200);
            require(prior.start==from&&prior.loss.length==end-from&&prior.program.equals(id)
                    &&prior.dataset.equals(c.data.datasetHash)&&prior.source.equals(c.cache.sourceForCreditR35(end))&&prior.position==t.position);
            for(int i=0;i<prior.loss.length;i++){
                if((i&127)==0)poll();
                int r=from+i;
                double a=prior.loss[i],b=t.lossR35(r);
                if(!Double.isFinite(a)||!Double.isFinite(b))continue;
                gain.add(c.data.ordinals[r],a,b);
                int code=prior.acts[i];
                shared++;
                if(code<=0){if(t.act[r])childOnly++;continue;}
                if(!t.act[r]){baselineOnly++;continue;}
                both++;
                int hit=(code>>10)&1;
                if(hit<t.hit[r])rescued++;
                if(hit>t.hit[r])lost++;
                if(hit==0&&t.hit[r]==0)missed++;
                boolean shift=code>>11!=t.at(r);
                if(shift)switched++;
                if(shift||(code&1023)!=MemberChoicesR24.choice(t,r))changed++;
            }
        }
        Map<String,Object> report(){
            var out=new LinkedHashMap<String,Object>();
            var e=gain.estimate();
            out.put("parent",id);out.put("n",e.evaluatedIssues);
            out.put("mean",e.meanBlockGain);out.put("lower",e.lower95);out.put("upper",e.upper95);
            out.put("contract",e.analysisContractHash);
            out.put("missing",e.missingIssues);out.put("tail",e.excludedTailIssues);
            out.put("shared",shared);out.put("bothActed",both);out.put("bothMissed",missed);
            out.put("lost",lost);out.put("rescued",rescued);out.put("changed",changed);
            out.put("positionChanges",switched);out.put("priorOnly",baselineOnly);out.put("childOnly",childOnly);
            List<Object> bands=new ArrayList<>();
            for(var b:gain.blocks())bands.add(Arrays.asList(b.get("presentIssues"),b.get("meanGain")));
            out.put("blocks",bands);
            return out;
        }
    }
    /** The ordered cohort is fixed before the first screen. A parent with
     * no verifiable current readout is explicitly incomplete, never a zero. */
    private static final class Pool {
        final EvalContextR27 c;
        final CreationBudgetR31 cost;
        final Map<String,Readout> available=new HashMap<>();
        final Map<String,PolicySpecR27> reserve=new HashMap<>();
        final Map<String,Long> prices=new TreeMap<>();
        final Set<String> deferred=new HashSet<>();
        Pool(EvalContextR27 c,CreationBudgetR31 cost,List<Member> members,EliteArchiveR27 archive){
            this.c=c;this.cost=cost;
            for(Member m:members){
                Readout r=m.readoutR35!=null?m.readoutR35:capture(m,c);
                if(r!=null)available.put(m.hash(),r);
            }
            for(var a:archive.members())reserve.put(a.policyHash(),a);
        }
        Readout obtain(String key){
            if(available.containsKey(key))return available.get(key);
            var s=reserve.get(key);
            if(s==null||deferred.contains(key))return null;
            long price=CreationBudgetR31.costUnits(s,c.split.selectSize());
            if(!cost.reserveComparisonR24("R35_ARCHIVE_CONTROL",price)){
                deferred.add(key);return null;
            }
            // Never use the old archive's utility or a cached validation
            // score from a previous partition. Each distinct control once.
            var trace=c.selectTrace(s,c.temperature(s));
            var r=new Readout(s,trace,c);
            available.put(key,r);prices.put(key,price);
            return r;
        }
    }
    private static Map<String,Object> address(Pending p,int slot){
        var row=new LinkedHashMap<String,Object>();
        row.put("slot",slot);row.put("gate",p.state);row.put("reason",p.reason);
        var s=p.spec;
        if(s!=null&&s.meta!=null){
            row.put("family",s.meta.idea);row.put("operator",s.meta.operator);
            row.put("parents",new ArrayList<>(s.meta.parents));
        }
        if(s!=null&&("BORN".equals(p.state)||p.state.startsWith("DEFERRED_CREATION_BUDGET"))){
            row.put("child",s.policyHash());row.put("position",s.position);
            row.put("program",StatsR27.sha256(s.fullJson()));
        }
        return row;
    }
    private static String measure(Pool pool,Pending draft,Map<String,Object> row){
        if(!"BORN".equals(draft.state))return draft.state.startsWith("DEFERRED")?"DEFERRED":"NOT_BORN";
        var c=pool.c;var s=draft.spec;var t=draft.trace;
        if(t==null)return "NO_REPLAY";
        long units=CreationBudgetR31.costUnits(s,c.split.selectSize());
        row.put("units",units);
        if(t.selectLossR35==null||c.labels!=c.data.draws)return "UNPAIRED_REPLAY";
        require(t.from==c.split.trainFrom&&t.auditFrom==c.split.selectFrom&&t.to==c.split.selectTo
                &&t.temperature==draft.tau&&s.position==t.position&&t.to<=c.split.holdoutFrom);
        int opportunities=0,acts=0,hits=0,infinite=0;
        double sum=0,logLoss=0;
        for(int i=t.auditFrom;i<t.to;i++){
            if(t.skipped[i])continue;
            double v=t.lossR35(i);require(v>=0&&v<=1);
            sum+=v;opportunities++;
            if(t.act[i]){acts++;hits+=t.hit[i];}
            if(t.pActual[i]==0)infinite++;
            else logLoss-=StrictMath.log(t.pActual[i]);
        }
        row.put("coverage",CoverageStudyR35.measure(s,t,c.data,t.auditFrom,t.to));
        row.put("opportunities",opportunities);row.put("actions",acts);row.put("hits",hits);
        row.put("marginVsUniform",opportunities==0?null:.45-sum/opportunities);
        row.put("zeroProbability",infinite);
        row.put("logLoss",infinite>0||opportunities==0?null:logLoss/opportunities);
        if(s.meta==null||s.meta.parents.isEmpty())return "NO_PARENT";
        if(s.meta.operator==null||s.meta.operator.isEmpty())return "NO_OPERATOR";
        var ordered=new TreeSet<>(s.meta.parents);
        if(ordered.size()!=s.meta.parents.size()||ordered.contains(s.policyHash()))return "DUPLICATE_OR_SELF_PARENT";
        row.put("arm",operator(s.meta.operator,ordered.size()));
        row.put("parentSet",parentKey(ordered));
        List<Object> pairs=new ArrayList<>();row.put("pairs",pairs);
        boolean supported=true;String reason=null;
        Map<String,Object> weakest=null;
        for(String id:ordered){
            poll();
            Readout r=pool.obtain(id);
            if(r==null){reason=pool.deferred.contains(id)?"CONTROL_BUDGET":"MISSING_PARENT";continue;}
            if(r.position!=s.position){reason="DIFFERENT_TARGET";continue;}
            var pair=new Pair(id,c,r,t);
            var report=pair.report();pairs.add(report);
            var gain=pair.gain.estimate();
            if(!gain.supported()||gain.incompleteFullBlocks!=0||gain.missingIssues!=0){
                supported=false;continue;
            }
            if(weakest==null||gain.lower95<((Number)weakest.get("lower")).doubleValue())weakest=report;
        }
        if(reason!=null)return reason;
        if(!supported||weakest==null)return "INCOMPLETE_CALENDAR";
        row.put("weakest",weakest.get("parent"));row.put("mean",weakest.get("mean"));
        row.put("lower",weakest.get("lower"));
        return COMPLETE;
    }

    static void freeze(Map<String,Object> stats,EvalContextR27 c,int generation,CreationBudgetR31 budget,
                       List<Member> members,EliteArchiveR27 archive,List<Pending> drafts){
        if(c.labels!=c.data.draws||c.split.selectSize()<=0)return;
        var routes=GeneratorRoutesR35.open(stats,c.data.datasetHash,generation,drafts);
        var pool=new Pool(c,budget,members,archive);
        var body=new LinkedHashMap<String,Object>();
        if(routes.root!=null)body.put("routes",routes.root);
        body.put("partition",budget.credit.partition());body.put("generation",generation);
        body.put("dataset",c.data.datasetHash);body.put("scope",SplitR27.SELECT);
        body.put("through",c.data.ordinals[c.split.selectTo-1]);body.put("from",c.data.ordinals[c.split.selectFrom]);
        body.put("cost",COST);body.put("budget",budget.generationCostUnits);
        body.put("controlUnits",pool.prices);body.put("inclusionProbability",1.);
        body.put("future",false);body.put("protocol",WINDOW);
        List<Object> results=new ArrayList<>();
        for(Pending p:drafts){
            poll();
            Map<String,Object> row=address(p,results.size());
            routes.bind(row,results.size());
            row.put("result",measure(pool,p,row));results.add(row);
        }
        body.put("trials",results);
        stats.put(KEY,Arrays.asList(body,seal(body)));
    }
    private static String seal(Object data){return StatsR27.sha256(SEALED+JsonR27.write(data));}

    // Older board studies saved row offsets, not issue numbers. Once the
    // snapshot has rolled the saved SELECT start is an upper bound on the
    // last possible TRAIN issue. Never look at a comparison result here.
    static long previousTrainUpperBound(Map<String,Object> stats,String dataset,int gen){
        if(!stats.containsKey(KEY))return Long.MAX_VALUE;
        require(stats.get(KEY) instanceof List);
        var entry=(List<?>)stats.get(KEY);
        require(entry.size()==2&&entry.get(0) instanceof Map&&seal(entry.get(0)).equals(entry.get(1)));
        var b=(Map<?,?>)entry.get(0);
        require(WINDOW.equals(b.get("protocol"))&&dataset.equals(b.get("dataset"))
                &&SplitR27.SELECT.equals(b.get("scope"))&&Boolean.FALSE.equals(b.get("future"))
                &&ResearchSignalR24.number(b.get("generation"))==gen);
        long first=ResearchSignalR24.number(b.get("from"));
        require(first>Long.MIN_VALUE+1&&first<=ResearchSignalR24.number(b.get("through")));
        return first-1;
    }

    @SuppressWarnings("unchecked")
    static List<Map<String,Object>> open(Map<String,Object> stats,EvalContextR27 c,int gen,
                                         CreationBudgetR31 budget,List<Pending> drafts){
        if(!stats.containsKey(KEY))return Collections.emptyList(); // restored pre-upgrade step
        var entry=(List<?>)stats.get(KEY);
        require(entry.size()==2&&seal(entry.get(0)).equals(entry.get(1)));
        var body=(Map<?,?>)entry.get(0);
        require(budget.credit.partition().equals(body.get("partition"))&&WINDOW.equals(body.get("protocol"))
                &&c.labels==c.data.draws&&c.data.datasetHash.equals(body.get("dataset"))
                &&SplitR27.SELECT.equals(body.get("scope"))&&Boolean.FALSE.equals(body.get("future"))
                &&((Number)body.get("generation")).intValue()==gen
                &&((Number)body.get("budget")).longValue()==budget.generationCostUnits
                &&((Number)body.get("from")).longValue()==c.data.ordinals[c.split.selectFrom]
                &&((Number)body.get("through")).longValue()==c.data.ordinals[c.split.selectTo-1]);
        var rows=(List<Map<String,Object>>)body.get("trials");
        var routes=GeneratorRoutesR35.open(stats,c.data.datasetHash,gen,drafts);
        require(Objects.equals(routes.root,body.get("routes"))&&rows.size()==drafts.size());
        for(int i=0;i<rows.size();i++){
            poll();
            var row=rows.get(i);
            var original=address(drafts.get(i),i);
            routes.bind(original,i);
            require(original.containsKey("attempt")==row.containsKey("attempt"));
            // The selection screen can update a retirement reason. It
            // cannot change the birth, program, or parents already sealed.
            original.remove("reason");
            for(var e:original.entrySet())
                require(JsonR27.write(e.getValue()).equals(JsonR27.write(row.get(e.getKey()))));
            if(COMPLETE.equals(row.get("result"))){
                var s=drafts.get(i).spec;
                require("BORN".equals(drafts.get(i).state)
                    &&((Number)row.get("units")).longValue()==CreationBudgetR31.costUnits(s,c.split.selectSize())
                    &&operator(s.meta.operator,s.meta.parents.size()).equals(row.get("arm"))
                    &&parentKey(s.meta.parents).equals(row.get("parentSet")));
                verify(row,c.data.ordinals[c.split.selectFrom],c.data.ordinals[c.split.selectTo-1]);
            }
        }
        return rows;
    }
    static void verify(Map<?,?> row,long first,long last){
        var parents=new TreeSet<String>();
        for(Object id:(List<?>)row.get("parents"))require(id instanceof String&&parents.add((String)id));
        Map<?,?> weakest=null;
        for(Object o:(List<?>)row.get("pairs")){
            var q=(Map<?,?>)o;
            require(!parents.isEmpty()&&parents.pollFirst().equals(q.get("parent")));
            long next=first;var means=new ArrayList<Double>();
            for(Object raw:(List<?>)q.get("blocks")){
                var b=(List<?>)raw;
                int expected=(int)Math.min(64,last-next+1);
                require(expected>0&&b.size()==2&&((Number)b.get(0)).intValue()==expected);
                double mean=((Number)b.get(1)).doubleValue();
                require(mean>=-1&&mean<=1);
                if(expected==64)means.add(mean);
                next+=expected;
            }
            int n=means.size();
            require(next==last+1&&n>=4&&((Number)q.get("n")).longValue()==n*64L
                    &&((Number)q.get("missing")).intValue()==0&&((Number)q.get("shared")).longValue()==last-first+1);
            double mean=0,ss=0;
            for(double v:means)mean+=v;
            mean/=n;
            for(double v:means)ss+=(v-mean)*(v-mean);
            double bound=ResearchGainR30R1.critical95(n-1)*Math.sqrt(ss/(n-1)/n);
            require(mean==((Number)q.get("mean")).doubleValue()
                    &&mean-bound==((Number)q.get("lower")).doubleValue()
                    &&mean+bound==((Number)q.get("upper")).doubleValue());
            if(weakest==null||mean-bound<((Number)weakest.get("lower")).doubleValue())weakest=q;
        }
        require(weakest!=null&&parents.isEmpty()&&weakest.get("parent").equals(row.get("weakest"))
                &&weakest.get("lower").equals(row.get("lower"))&&weakest.get("mean").equals(row.get("mean")));
    }

    static int book(Map<String,Object> stats,int gen,CreationBudgetR31 budget,List<Pending> drafts,
                    List<Map<String,Object>> rows,SuccessiveHalvingR27.Result selection){
        if(rows.isEmpty())return 0;
        var verdict=new HashMap<String,String>();
        for(var c:selection.survivors)verdict.put(c.spec.policyHash(),BirthCohortR24.KEEP);
        for(var c:selection.retired)verdict.put(c.spec.policyHash(),c.retiredRound+"/"+c.retiredReason);
        // Stage all arithmetic off the published owner. On interruption the
        // caller retains the complete old book, including deduplication.
        var staged=CreationBudgetR31.restore(budget.json());
        var events=new ArrayList<Object>();int comparable=0,deferred=0,accepted=0,positiveKept=0;
        long cost=0;
        for(int i=0;i<rows.size();i++){
            poll();
            var row=rows.get(i);
            String status=(String)row.get("result"),child=(String)row.get("child");
            String decision=verdict.getOrDefault(child,
                    "BORN".equals(row.get("gate"))?BirthCohortR24.STOP:(String)row.get("gate"));
            String booked="UNPAIRED";
            if(row.get("units") instanceof Number)cost=Math.addExact(cost,((Number)row.get("units")).longValue());
            if("DEFERRED".equals(status))deferred++;
            if(COMPLETE.equals(status)){
                comparable++;
                String arm=(String)row.get("arm"),parents=(String)row.get("parentSet");
                boolean full=staged.credit.full();
                boolean applied=staged.creditOperator(arm,parents,child,WINDOW,
                        ((Number)row.get("mean")).doubleValue(),
                        ((Number)row.get("units")).doubleValue()/budget.generationCostUnits);
                if(applied){
                    accepted++;
                    if(BirthCohortR24.KEEP.equals(decision)&&((Number)row.get("lower")).doubleValue()>0
                            &&!ResearchContextR30R1.references(drafts.get(i).spec).isEmpty())positiveKept++;
                }
                booked=applied?"DEBITED":full?"CAPACITY_OR_ALREADY_PAID":"ALREADY_PAID";
            }
            events.add(Arrays.asList(i,decision,drafts.get(i).reason,booked));
        }
        Map<String,Object> report=new LinkedHashMap<>();
        report.put("generation",gen);report.put("cohort",((List<?>)stats.get(KEY)).get(1));
        report.put("trials",rows.size());report.put("comparable",comparable);report.put("deferred",deferred);
        report.put("units",cost);report.put("debited",accepted);
        report.put("before",budget.credit.proof());report.put("after",staged.credit.proof());
        report.put("outcomes",events);
        stats.put("developmentDebitsR35",Arrays.asList(report,seal(report)));
        budget.acceptR35(staged);
        return positiveKept;
    }
}
