package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * The generation clock may inspect TRAIN only. Discover signed paths by
 * measuring agreement of successive whole permutations. A separate interval
 * supplies transfer matrices; the trailing intervals score unseen edges
 * using their logarithmic loss across the entire field. Even a preferred
 * candidate has to pass the ordinary selection and confirmation process.
 */
final class BoardGrowthR24 {
    static final String KEY="boardGrowthR24",CHANGE="R24_BOARD_REWIRE",JOIN="R24_BOARD_POOL";
    final EvalContextR27 c;
    final CreationBudgetR31 budget;
    final Map<String,Object> stats;
    final int generation;
    private BoardTrialHistoryR35 actionHistory;
    boolean freshAction(PolicySpecR27 p){
        if(stats.containsKey(BoardTimingR24.KEY))return false;
        if(actionHistory==null)actionHistory=BoardTrialHistoryR35.open(stats);
        return actionHistory.available(this,p);
    }
    BoardFeedReaderR24 field;
    final List<Map<String,Object>> trials=new ArrayList<>();
    final Set<String> used=new HashSet<>(),laws=new HashSet<>();
    final IdentityHashMap<Node,Map<String,Object>> issued=new IdentityHashMap<>();
    BoardGrowthR24(EvalContextR27 context,CreationBudgetR31 paid,int gen,Map<String,Object> results){
        c=context;budget=paid;generation=gen;stats=results;
    }
    boolean allowed(int i,int limit){
        var d=c.data;
        return i>=c.split.trainFrom&&i<limit&&i>0&&d.causal.depth(i)>0&&d.causal.label(i)
                &&!d.causal.placeholder(i)&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(i,d.causal.before(limit)));
    }
    static final class Dependency {
        final int lag;
        final int[] inverse=new int[K];
        int n,forward,backward;
        Dependency(int r){lag=r;}
        void enroll(int[] current,int[] earlier,int[] next){
            for(int j=0;j<K;j++)inverse[current[j]-1]=j;
            for(int i=0;i<K;i++){
                if(next[i]==earlier[i])backward++;
                if(earlier[inverse[next[i]-1]]==current[i])forward++;
            }
            n++;
        }
        int signed(){return forward>backward?lag:-lag;}
        // Under an unrelated permutation the expected number of fixed
        // points is one per issue, not one independent event per edge.
        double score(){return n<16?Double.NEGATIVE_INFINITY:(Math.max(forward,backward)-n)/StrictMath.sqrt(n);}
    }
    // One instance belongs to one generation, its label permutation and
    // a pinned input. Share only the *ordering* of fully computed training
    // relationships. No model, fitted readout or pending outcome is shared.
    private final Map<Long,List<Integer>> edgeOrders=new HashMap<>();
    private Cuts cuts;
    private final OrderedMovementR24.Study ordered=new OrderedMovementR24.Study();
    private static final class Cuts {
        final int fit,freeze,late;
        final List<Object> audit;
        Cuts(BoardCalendarR24 calendar){
            fit=calendar.cut(1,4);freeze=calendar.cut(2,3);late=calendar.cut(5,6);
            audit=Collections.unmodifiableList(calendar.audit());
        }
    }
    List<Integer> relationships(int start,int limit){
        if(start<c.split.trainFrom||start>=limit||limit>c.split.trainTo||
                ReplayEvaluatorR27.allowedRowsR24(limit)!=limit)
            throw new IllegalArgumentException("R24_RELATION_SCOPE");
        CooperativeContinuationR26.poll();
        long key=((long)start<<32)|(limit&0xffffffffL);
        var prior=edgeOrders.get(key);
        if(prior!=null)return prior;
        Dependency[] lags=new Dependency[MAX_LAG];
        for(int i=0;i<lags.length;i++)lags[i]=new Dependency(i+1);
        for(int t=start;t<limit;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            if(!allowed(t,limit))continue;
            int support=Math.min(t-start,visible(c.data,t,MAX_LAG+1));
            for(Dependency d:lags){
                if(d.lag>=support)break;
                d.enroll(c.data.draws[t-1],c.data.draws[t-1-d.lag],c.labels[t]);
            }
        }
        var available=new ArrayList<Dependency>();
        for(Dependency edge:lags)if(edge.n>=16)available.add(edge);
        available.sort(Comparator.comparingDouble(Dependency::score).reversed().thenComparingInt(z->z.lag));
        var order=new ArrayList<Integer>(available.size());
        for(Dependency edge:available)order.add(edge.signed());
        var result=Collections.unmodifiableList(order);
        edgeOrders.put(key,result);
        return result;
    }
    static final class Proposal {
        final Node n;
        final Map<String,Object> training=new LinkedHashMap<>();
        final double[] gain=new double[2];
        final int[] count=new int[2];
        BoardRaceR24.Lane lane,fixed;
        int train;
        Proposal(Node law){n=law;}
        double score(){
            if(train<48||count[0]<16||count[1]<16)return Double.NEGATIVE_INFINITY;
            return Math.min(gain[0]/count[0],gain[1]/count[1]);
        }
    }
    static int grow(int w,int edge){
        int q=extend(w,edge);
        if(q<0)q=extend(w,-edge);
        return q<0?extend(w>=BoardJourneyR24.TAG?BoardJourneyR24.TAG:0,edge):q;
    }
    private void submit(List<Proposal> list,boolean incumbent,String law,int a,int b,PolicySpecR27 parent,PolicySpecR27 other){
        if(a<0||b<0)return;
        Node n=leaf(law,BoardJourneyR24.TAG|a,incumbent?BoardJourneyR24.raw(b):BoardJourneyR24.TAG|b);
        if(!valid(n)||used.contains(n.toString())||parent!=null&&n.equals(underlying(parent.ast))
                ||other!=null&&n.equals(underlying(other.ast)))return;
        if(other!=null&&BoardBlendR24.reductions(n,parent.ast,other.ast)==null)return;
        for(var q:list)if(n.equals(q.n))return;
        list.add(new Proposal(n));
    }
    PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other){
        if(parent!=null&&BoardBlendR24.blend(parent.ast))return other==null?combine(rng,parent,null):null;
        if(other!=null&&BoardBlendR24.blend(other.ast))return null;
        String provider=parent==null?null:BoardPreferenceR24.base(parent.ast);
        String law=structured(provider)?provider:null;
        if(other!=null&&law==null&&structured(BoardPreferenceR24.base(other.ast)))law=BoardPreferenceR24.base(other.ast);
        var candidate=create(rng,parent,other,law);
        return candidate!=null||other==null?candidate:combine(rng,parent,other);
    }
    PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law){
        return create(rng,parent,other,law,0,null);
    }
    PolicySpecR27 cohort(StatsR27.SplitMix rng,int cue){
        if(Math.abs((long)cue)>MAX_LAG)throw new IllegalArgumentException("COHORT_ARGUMENT");
        return create(rng,null,null,BoardCohortR24.OP,cue,null);
    }
    PolicySpecR27 coupled(StatsR27.SplitMix rng,String law,FieldAxesR24.Selection pair){
        if(!BoardAdaptiveR24.LOCAL.equals(law)&&!BoardAdaptiveR24.ORBIT.equals(law))
            throw new IllegalArgumentException("FIELD_AXES_LAW");
        return create(rng,null,null,law,0,pair);
    }
    private PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law,int cohortCue,FieldAxesR24.Selection pair){
        return create(rng,parent,other,law,cohortCue,pair,false);
    }
    // Use the same funded training, selection and replay as ordinary offspring.
    // A blend contains two programs. Its leading integers are encoding tags,
    // not historical coordinates. Take one complete axis from each arm.
    PolicySpecR27 expert(StatsR27.SplitMix rng,PolicySpecR27 parent,String law){
        if(!root(parent)||!contract(parent)||PolicyContractR30.controlOnly(parent)||!structured(law))return null;
        return create(rng,parent,null,law,0,null,true);
    }
    private PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law,int cohortCue,FieldAxesR24.Selection pair,boolean expert){
        if(!expert&&parent!=null&&BoardBlendR24.blend(parent.ast)||other!=null&&BoardBlendR24.blend(other.ast))return null;
        if(law!=null&&!structured(law))throw new IllegalArgumentException("R24_BOARD_PROVIDER");
        String family=family(law);
        int start=c.split.trainFrom,end=c.split.trainTo,n=end-start;
        if(n<300||ReplayEvaluatorR27.allowedRowsR24(end)!=end||
                parent!=null&&(!root(parent)||parent.meta==null||parent.meta.generation>=generation)
                ||other!=null&&(parent==null||!root(other)||other.meta==null||other.meta.generation>=generation||
                        parent.policyHash().equals(other.policyHash())))return null;
        int slot=0;
        for(var prior:trials)if(family.equals(prior.get("family")))slot++;
        // Rank the original axes with the original learner. Letting the
        // challenger select the coordinate pair before the duel could
        // change the eventual policy even after a failed challenge.
        boolean incumbent=slot==0&&parent==null&&other==null&&!expert;
        long work=(incumbent?BoardJourneyR24.COST:BoardScalePathR24.COST)+(BoardSpectrumR24.kind(law)?BoardSpectrumR24.COST:BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.work(law):BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardFieldR24.WORK);
        boolean spectrum=BoardSpectrumR24.kind(law),discoverSpectrum=parent==null&&spectrum;
        boolean conditionalAxes=parent==null&&BoardMotionTreeR24.kind(law);
        boolean pairedAxes=conditionalAxes&&BoardInteractionR24.OP.equals(law);
        long units=(2L*(law==null?5L:3L)*work+(conditionalAxes?BoardMotionAxesR24.WORK:0L)+(pairedAxes?BoardPairAxesR24.WORK:0L)
                +(discoverSpectrum?BoardSpectrumAxesR24.WORK:0L))*n;
        if(!budget.quoteR24(units,units,false))return null;
        // Run the arms sequentially. Reserve one full delayed stream
        // plus both receipts per candidate per scheduled draw.
        int predictionPeak=new BoardQueueR24(c.data,end,BoardMotionTreeR24.kind(law)).peak(1);
        long streamBytes=(conditionalAxes?BoardMotionAxesR24.HEAP:0L)+(pairedAxes?BoardPairAxesR24.HEAP:0L)+BoardJourneyR24.bytes(predictionPeak)+BoardScalePathR24.extra(predictionPeak)+
                (BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.reserve(end,predictionPeak,BoardInteractionR24.OP.equals(law)):0L)+
                (spectrum?BoardSpectrumR24.reserve(predictionPeak):0L)+(discoverSpectrum?BoardSpectrumAxesR24.HEAP:0L)+
                (BoardEpochR24.kind(law)?BoardEpochR24.reserve(c.data,end):0L)+
                (512L<<10)+40L*n+(BoardGeometryR24.supports(law)?BoardGeometryR24.HEAP:0)+BoardFieldR24.storage(end,predictionPeak,BoardMotifR24.OP.equals(law),
                    BoardCohortR24.OP.equals(law),BoardInnovationR24.OP.equals(law));
        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                streamBytes,()->Thread.currentThread().isInterrupted());
        if(!claim.acquired())throw new MemoryBudgetR31.CapacityWait(claim.reason);
        try(var lease=claim.lease){
            if(!budget.reserveComparisonR24(family,units))return null;
            if(cuts==null)cuts=new Cuts(new BoardCalendarR24(c,start,end,MAX_LAG+1,24));
            int fit=cuts.fit,freeze=cuts.freeze,late=cuts.late;
            var trial=new LinkedHashMap<String,Object>();
            trials.add(trial);stats.put(KEY,trials);
            trial.put("scope","H_TRAIN");trial.put("formal",false);trial.put("independent",false);
            trial.put("family",family);trial.put("generation",generation);trial.put("units",units);
            trial.put("positions",1023);trial.put("cuts",Arrays.asList(start,fit,freeze,late,end));
            trial.put("availability",cuts.audit);
            trial.put("domain",law==null?"GENERAL":law);
            trial.put("state","RESERVED");
            trial.put("trajectoryStart",incumbent?"CONTIGUOUS":"ORDINAL");
            var links=relationships(start,fit);
            if(links.size()<2){trial.put("state","NO_LINK_SUPPORT");return null;}
            int first=Math.floorMod(generation+slot,links.size());
            int a=links.get(first),b=links.get((first+1)%links.size());
            if(conditionalAxes){
                var measured=new BoardMotionAxesR24(this,start,fit,a,b,pairedAxes);
                trial.put(BoardMotionAxesR24.KEY,measured.evidence());
                a=measured.row;b=measured.column;
            }
            if(discoverSpectrum){
                var measured=new BoardSpectrumAxesR24(this,law,start,fit,a,b);
                trial.put(BoardSpectrumAxesR24.KEY,measured.report());
                a=measured.row;b=measured.column;
            }
            if(cohortCue!=0){
                if(b==cohortCue)b=a;
                a=cohortCue;trial.put("subsetLag",cohortCue);
            }
            if(pair!=null){
                a=pair.row;b=pair.column;
                trial.put("pairedPaths",Arrays.asList(a,b));
            }
            // A feedback question may enter one already paid comparison.
            // Its original votes end before the fitting interval. It must
            // still outperform both alternative paths on separate segments.
            boolean fromField=false;
            if(pair==null&&field!=null&&generation>0&&parent==null&&BoardAdaptiveR24.LOCAL.equals(law)&&
                    !stats.containsKey(BoardFeedbackR24.KEY)&&c.labels==c.data.draws&&
                    !c.data.legacyIdentityR31&&budget.quoteR24(BoardFeedbackR24.WORK,BoardFeedbackR24.WORK,false)&&
                    field.ready()&&budget.reserveComparisonR24(family,BoardFeedbackR24.WORK)){
                trial.put("observationUnits",BoardFeedbackR24.WORK);
                int cue=field.collect(c,generation,fit,stats);
                if(cue!=0){
                    // Keep the unconditional field and a separately
                    // discovered path as controls for this proposal.
                    if(cue==b)b=a;
                    a=cue;fromField=true;trial.put("observationPath",cue);
                }
            }
            int u=extend(0,a);
            int x=parent==null?0:BoardJourneyR24.raw(parent.ast.ints[0]),y=parent==null?0:BoardJourneyR24.raw(parent.ast.ints[1]);
            if(expert&&BoardBlendR24.blend(parent.ast)){
                x=BoardJourneyR24.raw(BoardBlendR24.arm(parent.ast,0).ints[0]);
                y=BoardJourneyR24.raw(BoardBlendR24.arm(parent.ast,1).ints[1]);
            }
            List<Proposal> list=new ArrayList<>();
            if(law!=null){
                int v=other==null?y:BoardJourneyR24.raw(other.ast.ints[1]);
                int w=other==null?x:BoardJourneyR24.raw(other.ast.ints[0]);
                if(conditionalAxes||discoverSpectrum){
                    // A common transform of both axes is not a new question.
                    // Compare the two learned, one-sided transforms against
                    // a two-sided transport on the same three funded seats.
                    submit(list,incumbent,law,grow(0,a),grow(0,b==a?-b:b),null,null);
                }else if(parent==null&&(pair!=null||BoardGeometryR24.supports(law)||BoardSequenceR24.supports(law)||BoardAdaptiveR24.ORBIT.equals(law)||BoardProcessR24.supports(law)||BoardAssignmentR24.kind(law))){
                    // Include a composed path induced from two distinct
                    // lags in addition to the one-sided transfer candidates.
                    submit(list,incumbent,law,grow(0,a),grow(0,b),null,null);
                }else if(parent==null)submit(list,incumbent,law,0,0,null,null);
                if(parent==null&&BoardMotifR24.OP.equals(law)){
                    // A single path would collapse the partition. Compare
                    // both directed compositions with the two original arms.
                    submit(list,incumbent,law,grow(u,b),grow(0,b),null,null);
                    submit(list,incumbent,law,grow(0,a),grow(grow(0,b),a),null,null);
                }else{
                    // The third lane is already priced above. For a motif
                    // from a parent using two identity axes, neither single
                    // extension forms a legal motif. Offer a paired extension.
                    if(expert)submit(list,incumbent,law,grow(x,a),grow(y,b),parent,null);
                    submit(list,incumbent,law,grow(x,a),v,parent,other);
                    submit(list,incumbent,law,w,grow(y,b),parent,other);
                }
            }else if(other==null){
                if(parent==null){
                    submit(list,incumbent,TRANSPORT,0,0,null,null);
                    submit(list,incumbent,TRANSPORT,0,u,null,null);
                }
                submit(list,incumbent,RELATION,grow(x,a),y,parent,null);
                submit(list,incumbent,TRANSPORT,x,grow(grow(y,b),a),parent,null);
                submit(list,incumbent,POOL,grow(x,a),grow(y,b),parent,null);
            }else{
                int j=BoardJourneyR24.raw(other.ast.ints[0]),k=BoardJourneyR24.raw(other.ast.ints[1]);
                submit(list,incumbent,POOL,x,k,parent,other);
                submit(list,incumbent,POOL,grow(x,a),k,parent,other);
                submit(list,incumbent,RELATION,j,y,parent,other);
                submit(list,incumbent,RELATION,grow(j,b),y,parent,other);
                submit(list,incumbent,TRANSPORT,x,grow(k,b),parent,other);
            }
            if(list.isEmpty()){trial.put("state","NO_DISTINCT_PROPOSAL");return null;}
            BoardTransferR24.Plan transfer=null;Proposal extra=null;
            if(parent==null&&BoardInnovationR24.OP.equals(law)&&pair==null&&cohortCue==0){
                transfer=BoardTransferR24.nominate(this,links,a,b,start,fit,trial);
                if(transfer!=null&&"PROPOSED".equals(transfer.state)){
                    int prior=list.size();
                    submit(list,incumbent,law,grow(0,transfer.lag),grow(0,b),null,null);
                    if(list.size()==prior)transfer.state="DUPLICATE";
                    else{
                        long comparison=2L*work*n;
                        if(!budget.quoteR24(comparison,comparison,false)||!budget.reserveComparisonR24(family,comparison)){
                            list.remove(prior);transfer.state="WAIT_BUDGET";
                        }else{
                            trial.put("relationReplayUnits",comparison);
                            extra=list.get(prior);
                            transfer.program=extra.n.toString();
                        }
                    }
                }
            }
            int depth=1;
            for(var q:list)depth=Math.max(depth,need(q.n));
            OrderedMovementR24.Plan composition=null;
            String outcome="",attempt="";
            if(parent==null&&extra==null&&pair==null&&cohortCue==0&&OrderedMovementR24.accepts(law)){
                composition=ordered.obtain(this,family,start,fit,depth,trial);
                if(composition!=null){
                    if(composition.proposed==0)outcome=OrderedMovementR24.NO_PATH;
                    else if(!composition.held())outcome=OrderedMovementR24.VETO;
                    else if(depth(composition.proposed)>depth)outcome=OrderedMovementR24.DEPTH;
                    else{
                        int prior=list.size();
                        submit(list,incumbent,law,composition.proposed,0,null,null);
                        if(list.size()==prior)outcome=OrderedMovementR24.DUPLICATE;
                        else{
                            long value=2L*work*n;
                            if(!budget.quoteR24(value,value,false)||!budget.reserveComparisonR24(family,value)){
                                list.remove(prior);outcome=OrderedMovementR24.BUDGET;
                            }else{
                                extra=list.get(prior);attempt=extra.n.toString();
                                trial.put("wordReplayUnits",value);
                            }
                        }
                    }
                }
            }
            // Let geometry-specific evidence challenge the ordinary
            // arms on their original clock. Adding a path can never
            // shorten the history available to the reference.
            BoardAxisStudyR24.Plan axis=null;
            if(parent==null&&extra==null&&pair==null&&cohortCue==0&&BoardGeometryR24.supports(law)){
                axis=BoardAxisStudyR24.discover(this,law,start,fit,depth,a,b,trial);
                if(axis!=null&&axis.ready()){
                    int prior=list.size();
                    submit(list,incumbent,law,axis.row,axis.column,null,null);
                    if(list.size()==prior)axis.end(BoardAxisStudyR24.DUP);
                    else{
                        long value=2L*work*n;
                        if(!budget.quoteR24(value,value,false)||!budget.reserveComparisonR24(family,value)){
                            list.remove(prior);axis.end(BoardAxisStudyR24.WAIT);
                        }else{
                            trial.put("axisReplayUnits",value);
                            extra=list.get(prior);axis.attempt=extra.n.toString();
                        }
                    }
                }
            }
            BoardRaceR24.train(this,list,fit,freeze,late,end,depth,streamBytes);
            trial.put("paths",Arrays.asList(a,b));
            var report=new ArrayList<Object>();trial.put("laws",report);
            Proposal best=null;
            for(var q:list){
                double value=q.score();
                report.add(Arrays.asList(q.n.toString(),q.train,q.count[0],q.count[1],q.gain[0],q.gain[1]));
                // Only the ordinary candidates choose the reference. A
                // discovery must win a separate paired action comparison.
                if(q==extra||!Double.isFinite(value))continue;
                boolean fresh=!laws.contains(q.n.op),oldFresh=best!=null&&!laws.contains(best.n.op);
                if(best==null||fresh&&!oldFresh||fresh==oldFresh&&value>best.score())best=q;
            }
            // One genuine paid, same-axis reference for the first native
            // proposal. Further seats and structural descendants may
            // explore the calendar model independently. No inherited hits.
            if(incumbent&&best!=null){
                Proposal before=best;
                best=BoardScaleTrialR24.challenge(this,trial,family,before,start,fit,freeze,late,end,depth,work);
                if(best!=before){
                    int index=list.indexOf(before);
                    list.set(index,best);
                    report.set(index,Arrays.asList(best.n.toString(),best.train,best.count[0],
                            best.count[1],best.gain[0],best.gain[1]));
                }
            }
            // Keep the ordinary same-date baseline. A new ordered word must
            // additionally beat it on held-out full-field loss in both bands.
            if(composition!=null&&extra!=null&&!OrderedMovementR24.improves(extra,best))
                list.remove(extra);
            if(axis!=null&&extra!=null&&!OrderedMovementR24.improves(extra,best)){
                list.remove(extra);axis.end(BoardAxisStudyR24.LOSS);
            }
            best=BoardRaceR24.select(list,best,laws,trial);
            if(axis!=null){
                if(axis.ready())axis.end(best==extra?BoardAxisStudyR24.APPLIED:BoardAxisStudyR24.HOLD);
                trial.put(BoardAxisStudyR24.KEY,BoardAxisReceiptR24.encode(axis,law));
            }
            if(best==null){trial.put("state","NOT_ENOUGH_CONNECTED_EDGES");return null;}
            if(spectrum&&!BoardSpectrumTrialR24.compare(this,trial,family,best,start,fit,freeze,late,end,depth))return null;
            if(BoardMotionTreeR24.kind(law)&&!BoardTreeNoteR24.applied(best.training)){
                // A question which never changed a pre-draw distribution
                // remains a training study. It earns no new policy identity.
                trial.putAll(best.training);trial.put("state","NO_CONDITIONAL_EFFECT");
                return null;
            }
            if(composition!=null){
                if(extra!=null)outcome=best==extra?OrderedMovementR24.APPLIED:OrderedMovementR24.HELD;
                trial.put(OrderedMovementR24.KEY,OrderedMovementR24.encode(composition,law,outcome,attempt));
            }
            if(transfer!=null){
                if(extra!=null)transfer.state=best==extra?"ACCEPT":"HOLD";
                trial.put(BoardTransferR24.KEY,transfer.freeze());
            }
            String[] sources=parent==null?new String[0]:other==null?new String[]{parent.policyHash()}:
                                    new String[]{parent.policyHash(),other.policyHash()};
            String kind=parent==null?"GENERATE":other==null?CHANGE:JOIN;
            // Pay for one new TRAIN-only contrast path separately. A denied
            // grant keeps the original, already measured assignment law.
            long readoutCost=BoardScalePathR24.cost(best.n)*n+(BoardSpectrumR24.kind(best.n.op)?BoardSpectrumR24.COST:BoardMotionTreeR24.kind(best.n.op)?BoardMotionTreeR24.work(best.n.op):BoardChoiceR24.OP.equals(best.n.op)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(best.n.op)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(best.n.op)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(best.n.op)||BoardAssignmentR24.kind(best.n.op)||BoardProcessR24.supports(best.n.op)?32768L:structured(best.n.op)?24576L:7168L)*n;
            if(fromField)trial.put("observationPathWon",BoardJourneyR24.raw(best.n.ints[0])==grow(0,a));
            Node program=best.n;
            if(budget.quoteR24(readoutCost,readoutCost,false)&&budget.reserveComparisonR24(family,readoutCost)){
                trial.put("readoutUnits",readoutCost);
                var candidate=PreferenceDiscoveryR24.attach(c,best.n,start,fit,freeze,end,trial);
                program=BoardActionPairR24.challenge(this,best.n,candidate,null,family,freeze,late,trial);
            }else trial.put("preferenceR24","WAIT_BUDGET");
            if(used.contains(program.toString())||parent!=null&&program.equals(parent.ast)||
                    other!=null&&program.equals(other.ast)){
                trial.put("state","EXISTING_ASSIGNMENT");return null;
            }
            String why=explain(program)+" · 10 个位置同步学习，逐期选位 · 建模 "+best.train+" 期 · 后两段 "+
                    best.count[0]+" / "+best.count[1]+" 期";
            var proposed=policy(program,IdeaFamilyR27.meta(family,kind,generation,rng.state,why,sources));
            trial.put("state","PROPOSED");trial.put("parents",Arrays.asList(sources));
            trial.put("program",program.toString());
            trial.putAll(best.training);
            issued.put(program,trial);used.add(best.n.toString());used.add(program.toString());laws.add(best.n.op);
            return proposed;
        }
    }
    static final String COMBINE="R24_CONDITIONAL_FIELD_PAIR";
    PolicySpecR27 combine(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other){
        if(!root(parent)||parent.meta==null||parent.meta.generation>=generation||!contract(parent)||
                BoardBlendR24.fixed(parent.ast))return null;
        boolean mutation=other==null;
        if(mutation&&!BoardBlendR24.blend(parent.ast)||!mutation&&(!root(other)||!contract(other)
                ||other.meta==null||other.meta.generation>=generation||BoardBlendR24.blend(other.ast)
                ||BoardBlendR24.blend(parent.ast)||underlying(parent.ast).equals(underlying(other.ast))))return null;
        int start=c.split.trainFrom,end=c.split.trainTo,n=end-start;
        if(n<300||ReplayEvaluatorR27.allowedRowsR24(end)!=end)return null;
        Node origin=mutation?parent.ast:BoardBlendR24.contest(parent.ast,other.ast);
        if(!mutation&&used.contains(origin.toString()))return null;
        // One forecast for each parent and one for the conditional mix,
        // including the immutable equal-weight rival in the same pass.
        long cost=(3L*(BoardEpochR24.units(origin)+BoardScalePathR24.cost(origin))+(BoardSignalR24.member(origin)?2L*BoardSignalR24.WORK:0)+
                (BoardMatchedR24.member(origin)?32768L:0)+PermutationCreditR24.arms(origin)*PermutationCreditR24.WORK)*n;
        if(!budget.quoteR24(cost,cost,false))return null;
        var grant=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                BoardFieldR24.bytes(origin,c.data,end)+(512L<<10),()->Thread.currentThread().isInterrupted());
        if(!grant.acquired())throw new MemoryBudgetR31.CapacityWait(grant.reason);
        try(var lease=grant.lease){
            if(!budget.reserveComparisonR24("I11",cost))return null;
            var support=new BoardCalendarR24(c,start,end,mutation?MAX_LAG+1:need(origin),48);
            int fit=support.cut(1,3),cut=support.cut(2,3);
            var trial=new LinkedHashMap<String,Object>();trials.add(trial);stats.put(KEY,trials);
            String[] sources=mutation?new String[]{parent.policyHash()}:new String[]{parent.policyHash(),other.policyHash()};
            trial.put("availability",support.audit());
            trial.put("domain",BoardBlendR24.OP);trial.put("scope","H_TRAIN");
            trial.put("family","I11");trial.put("generation",generation);trial.put("units",cost);
            trial.put("formal",false);trial.put("independent",false);trial.put("positions",1023);
            trial.put("parents",Arrays.asList(sources));trial.put("cuts",Arrays.asList(start,fit,cut,end));
            trial.put("state","RESERVED");
            Node program=origin;
            if(mutation){
                // Keep one complete forecaster. Modify the other in its
                // original vocabulary, following an observed TRAIN edge.
                var links=relationships(start,fit);
                if(links.isEmpty()){trial.put("state","NO_LINK_SUPPORT");return null;}
                program=null;
                int index=Math.floorMod(generation+trials.size(),2);
                Node old=BoardBlendR24.arm(origin,index),keep=BoardBlendR24.arm(origin,1-index);
                int seed=rng.nextInt(links.size());
                for(int j=0;j<links.size()&&program==null;j++){
                    int edge=links.get((j+seed)%links.size());
                    int[] v=old.ints.clone();int axis=j%2;v[axis]=grow(v[axis],edge);
                    Node update=leaf(old.op,v);
                    if(!valid(update)||underlying(update).equals(underlying(keep))||update.equals(old))continue;
                    Node revised=BoardBlendR24.contested(origin)?BoardBlendR24.contest(keep,update):BoardBlendR24.join(keep,update,true);
                    if(!used.contains(revised.toString()))program=revised;
                }
                if(program==null){trial.put("state","NO_DISTINCT_PROPOSAL");return null;}
                trial.put("retained",keep.toString());trial.put("edited",old.toString());
            }
            var stream=new BoardFieldR24.Stream(program,c.data,c.cache);
            int[] count=new int[2];
            double[] losses=new double[8];
            int[] picked=new int[8],differences=new int[2],gains=new int[2];
            for(int t=0;t<end;t++){
                if((t&3)==0)CooperativeContinuationR26.poll();
                var ticket=stream.advance(c.labels,t,t+1<end);
                if(ticket==null||t<fit||!allowed(t,t<cut?cut:end))continue;
                int part=t<cut?0:1;
                for(int i=0;i<K*K;i++){
                    double y=c.labels[t][i/K]-1==i%K?1.:0.;
                    double a=stream.fusion.a.p[i]-y,b=stream.fusion.b.p[i]-y;
                    double rival=(a+b)*.5,blend=stream.p[i]-y;
                    losses[4*part]+=a*a/(2*K);losses[4*part+1]+=b*b/(2*K);
                    losses[4*part+2]+=rival*rival/(2*K);losses[4*part+3]+=blend*blend/(2*K);
                }
                if(ticket.contest!=null){
                    var z=ticket.contest;
                    int ref=z.picks[3],k=z.picks[z.expert];
                    if(ref>=0&&k>=0){
                        picked[4*part+z.expert]++;
                        if(k!=ref||z.sets[z.expert*K+k]!=z.sets[3*K+ref]){
                            differences[part]++;
                            gains[part]+=z.result(z.expert,k,c.labels[t])-z.result(3,ref,c.labels[t]);
                        }
                    }
                }
                count[part]++;
            }
            if(BoardBlendR24.contested(program)){
                var choiceCounts=new ArrayList<Integer>();
                for(int x:picked)choiceCounts.add(x);
                trial.put("choiceCountsABFitEqual",choiceCounts);
                trial.put("differentForecasts",Arrays.asList(differences[0],differences[1]));
                trial.put("pairedHitDifference",Arrays.asList(gains[0],gains[1]));
            }
            trial.put("armA",BoardBlendR24.arm(program,0).toString());
            trial.put("armB",BoardBlendR24.arm(program,1).toString());
            trial.put("n",Arrays.asList(count[0],count[1]));
            var scores=new ArrayList<Double>();
            for(double x:losses)scores.add(x);
            trial.put("brierTotals_ABEqualMix",scores);
            if(count[0]<24||count[1]<24){trial.put("state","INSUFFICIENT_PAIRED_TRAIN");return null;}
            String why=explain(program)+" · 两段逐期检验 "+count[0]+" / "+count[1]+" 期，双亲与等权对照单列";
            var p=policy(program,IdeaFamilyR27.meta("I11",mutation?CHANGE:COMBINE,generation,rng.state,why,sources));
            issued.put(program,trial);used.add(program.toString());trial.put("program",program.toString());
            trial.put("state","PROPOSED");return p;
        }
    }
    final Set<String> diagnosed=new HashSet<>();
    PolicySpecR27 repair(StatsR27.SplitMix rng,PolicySpecR27 parent){
        return repair(rng,parent,false);
    }
    PolicySpecR27 repair(StatsR27.SplitMix rng,PolicySpecR27 parent,boolean diagnosedSite){
        return repair(rng,parent,diagnosedSite,false);
    }
    PolicySpecR27 repair(StatsR27.SplitMix rng,PolicySpecR27 parent,boolean diagnosedSite,boolean permutations){
        if(permutations&&(!diagnosedSite||!BoardMatchedR24.supported(parent)))
            throw new IllegalArgumentException("R24_CREDIT_DIAGNOSIS");
        if(!root(parent)||!contract(parent)||parent.meta==null||parent.meta.generation>=generation)return null;
        int start=c.split.trainFrom,end=c.split.trainTo,n=end-start;
        if(n<300||ReplayEvaluatorR27.allowedRowsR24(end)!=end)return null;
        String id=parent.policyHash();
        if(BoardBlendR24.blend(parent.ast))return combine(rng,parent,null);
        if(diagnosed.add(id)){
            String law=BoardPreferenceR24.base(parent.ast);
            long units=(BoardSpectrumR24.kind(law)?BoardSpectrumR24.COST:BoardMotionTreeR24.kind(law)?BoardMotionTreeR24.work(law):BoardChoiceR24.OP.equals(law)?BoardChoiceR24.COST:BoardEpochR24.OP.equals(law)?BoardEpochR24.COST:BoardInnovationR24.OP.equals(law)?BoardInnovationR24.COST:BoardAdaptiveR24.supports(law)||BoardAssignmentR24.kind(law)||BoardProcessR24.supports(law)?32768L:structured(law)?24576L:7168L)*n;
            units+=BoardScalePathR24.cost(parent.ast)*n;
            units+=(BoardSignalR24.member(parent.ast)?BoardSignalR24.WORK:512L)*n;
            boolean matched=BoardMatchedR24.supported(parent);
            // The matched trial plans the calendar here and charges both
            // forecast streams exactly once in BoardActionPairR24.
            if(matched)units=128L*n;
            else if(BoardMatchedR24.root(parent.ast))units+=(16384L+SiteContrastR24.arms(parent.ast)*SiteContrastR24.WORK+
                    PermutationCreditR24.arms(parent.ast)*PermutationCreditR24.WORK)*n;
            if(budget.quoteR24(units,units,false)){
                var grant=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                        (768L<<10)+BoardFieldR24.bytes(parent.ast,c.data,end),()->Thread.currentThread().isInterrupted());
                if(!grant.acquired())throw new MemoryBudgetR31.CapacityWait(grant.reason);
                try(var lease=grant.lease){
                    if(budget.reserveComparisonR24("I10",units)){
                        var trial=new LinkedHashMap<String,Object>();trials.add(trial);stats.put(KEY,trials);
                        trial.put("family","I10");trial.put("generation",generation);trial.put("units",units);
                        trial.put("scope","H_TRAIN");trial.put("formal",false);trial.put("independent",false);
                        trial.put("positions",1023);trial.put("domain",law);trial.put("parents",Collections.singletonList(id));
                        var support=new BoardCalendarR24(c,start,end,need(parent.ast),24);
                        trial.put("availability",support.audit());
                        trial.put("state","RESERVED");int fit=support.cut(1,4),split=support.cut(2,3);
                        trial.put("cuts",Arrays.asList(start,fit,split,end));
                        if(matched)trial.put("readout",BoardMatchedR24.ABI);
                        // Commit to one question before inspecting either validation block.
                        // A measured site shift or an AtomNet parent calls for removal of
                        // persistent location effects. Do not retry the other design on veto.
                        boolean centered=matched&&(diagnosedSite||BoardNeuralR24.member(parent.ast));
                        if(centered)trial.put("siteBaseline",SiteContrastR24.ABI);
                        if(permutations)trial.put(PermutationCreditR24.KEY,PermutationCreditR24.ABI);
                        var candidate=matched?BoardMatchedR24.offer(parent,centered,permutations):
                                PreferenceDiscoveryR24.derive(c,parent.ast,start,fit,split,end,trial,true);
                        var program=BoardActionPairR24.challenge(this,parent.ast,candidate,parent,"I10",
                                split,support.cut(5,6),trial);
                        if(!program.equals(parent.ast)&&used.add(program.toString())){
                            String why=explain(program)+(permutations?
                                    " · 十位训练按合法排列核对换位收益，两个分离时段均与原公式同日比较":
                                    centered?" · 用全盘更新位置偏差，仅在同日过线位置间比较，两段分别核对":
                                    " · 仅用原评分产生信号的日期学习十位差异，两段分开核对父策略和新策略");
                            var p=policy(program,IdeaFamilyR27.meta("I10","REPAIR",generation,rng.state,why,id));
                            trial.put("state","PROPOSED");trial.put("program",program.toString());
                            issued.put(program,trial);return p;
                        }
                        trial.put("state","NO_DISTINCT_REPAIR");
                    }
                }
            }
        }
        // No verified readout change. Search another set of position-to-
        // digit correspondences, retaining its own price and family.
        return create(rng,parent,null);
    }
    PolicySpecR27 induce(StatsR27.SplitMix rng,String law){
        if(!BoardSequenceR24.supports(law))throw new IllegalArgumentException("SEQUENCE_FAMILY");
        return create(rng,null,null,law);
    }
    PolicySpecR27 join(List<PolicySpecR27> archive,StatsR27.SplitMix rng){
        if(archive.size()<2)return null;
        int start=rng.nextInt(archive.size());PolicySpecR27 left=null;
        for(int i=0;i<archive.size();i++){
            PolicySpecR27 p=archive.get((start+i)%archive.size());
            if(!root(p)||p.meta==null||p.meta.generation>=generation||BoardBlendR24.blend(p.ast))continue;
            if(left==null)left=p;
            else if(!underlying(left.ast).equals(underlying(p.ast))){
                Node combined=BoardBlendR24.contest(left.ast,p.ast);
                if(!used.contains(combined.toString()))return combine(rng,left,p);
            }
        }
        return null;
    }
    void bind(List<PolicySpecR27> births){
        for(var p:births)if(p!=null&&issued.containsKey(p.ast))issued.get(p.ast).put("policy",p.policyHash());
    }
}
