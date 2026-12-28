package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.*;
import static com.ethk3.novaonepro.strategyv2.CardFieldR35.*;
import static com.ethk3.novaonepro.strategyv2.CardTreeR35.*;
import static com.ethk3.novaonepro.strategyv2.CardEvidenceR35.*;
import static com.ethk3.novaonepro.strategyv2.CardWindowR35.*;

/** Two generator arms draw from the same grammar, parent pool, seed and
 * number of cold fits. Allocation can change a quarter of the law draws.
 * No output from a card is a live forecast or a qualifying observation. */
final class CardFactoryR35 {
    static final String ABI="CARD_ALLOCATION_FROZEN_PAIR_1";
    static final int MAX=104;
    static final class Plan {
        final int[] weight;
        final int strikes;
        final String key;
        Plan(){this(neutral(),0);}
        static int[] neutral(){
            int[] w=new int[LAWS.length];Arrays.fill(w,1);return w;
        }
        Plan(int[] weight,int strikes){
            require(weight.length==LAWS.length&&strikes>=0&&strikes<=2);
            for(int w:weight)require(w>=1&&w<=4);
            this.weight=weight.clone();this.strikes=strikes;
            key=hash(ABI,this.weight);
        }
        int draw(int slot,long random,int slots){
            int base=Math.floorMod((int)(random>>>32)+slot,LAWS.length);
            if(slot>=slots/4)return base;
            int total=0;
            for(int x:weight)total+=x;
            // A common stratified lottery. All laws retain a positive prior.
            double u=(base+.5)/LAWS.length*total;
            for(int i=0;i<weight.length;i++)if((u-=weight[i])<0)return i;
            throw new AssertionError();
        }
    }
    /** Owner-scoped history reconstructed from committed rows. A historical
     * negative experiment is retained even when no child is admissible. */
    static final class History {
        final Archive archive=new Archive();
        final List<CardTreeR35> donors=new ArrayList<>();
        final Map<String,CardTreeR35> parents=new LinkedHashMap<>();
        Plan plan=new Plan();
        int round;
        int next;
        String parentDigest="",route;
        History(int start){next=start;}
    }
    final CardWindowR35 window;
    final CardWindowR35.Segment period;
    final History history;
    final Plan prior;
    final int slots,round;
    final String source,episode;
    final long seed;
    final List<Trial> active=new ArrayList<>(),fixed=new ArrayList<>(),trials=new ArrayList<>();
    final int[] bonus=new int[LAWS.length],selected=new int[LAWS.length],standard=new int[LAWS.length];
    final int[] adaptiveNet=new int[BLOCKS],fixedNet=new int[BLOCKS];
    final List<String> nextParents=new ArrayList<>();
    CardFieldR35 field;
    Plan next;
    String outcome,firstUse;
    int changed;
    CardFactoryR35(CardWindowR35 window,History history,String source,int slots){
        require(slots>=4&&slots<=MAX&&slots%4==0&&source!=null&&!source.isEmpty());
        this.window=window;this.history=history;this.source=source;this.slots=slots;
        period=window.next(history.next);
        require(period!=null);
        prior=history.plan;round=history.round+1;
        // Bind dispatch to the inputs and previous receipt. Only earlier
        // calendar information is allowed to determine the proposal seed.
        episode=episode(source,window.probe,round,slots,period.first,prior.key,history.parentDigest);
        seed=seed(window.probe,period.first,round);
    }
    static String episode(String source,String probe,int round,int slots,long first,String prior,String digest){
        return hash(ABI,source,probe,round,slots,first,prior,digest);
    }
    static long seed(String probe,long first,int round){
        return Long.parseLong(hash("DRAW",probe,first,round).substring(0,15),16);
    }
    static String trial(String episode,boolean baseline,Plan plan,int slot){
        return hash("ATTEMPT",episode,baseline?"FIXED":"FEEDBACK",plan.key,slot);
    }
    private final CardFieldR35 zero=new CardFieldR35();
    private final Plan baselinePlan=new Plan();
    private CardTreeR35 program(int slot,boolean baseline){
        var plan=baseline?baselinePlan:prior;
        int ix=plan.draw(slot,seed,slots);
        (baseline?standard:selected)[ix]++;
        int type=(slot/LAWS.length+round-1)%NODES.length;
        List<CardTreeR35> parents=history.donors;
        int n=slot%4==3?0:Math.min(1+(slot%2),parents.size());
        CardTreeR35[] edges=new CardTreeR35[n];
        for(int i=0;i<n;i++)edges[i]=parents.get((slot+round+i)%parents.size());
        String trial=trial(episode,baseline,plan,slot);
        return new CardTreeR35(trial,field,LAWS[ix],NODES[type],edges);
    }
    private Trial propose(int slot,boolean baseline){
        return new Trial(program(slot,baseline),zero);
    }
    private void quarantine(){
        next=new Plan();outcome="QUARANTINE_GAP_OR_LATE";
    }
    void run(){
        require(next==null&&trials.isEmpty());
        if(!period.legal()){quarantine();return;}
        field=period.train();
        for(int i=0;i<slots;i++){
            active.add(propose(i,false));fixed.add(propose(i,true));
        }
        // The two arms never train through an alias, including when
        // their frozen bases or their entire expressions agree.
        trials.addAll(active);trials.addAll(fixed);
        for(int t=period.head;t<period.score;t++){
            poll();
            var input=new Input(period.at(t));
            for(int j=0;j<trials.size();j++){
                if((j&15)==0)poll();
                var task=trials.get(j);
                task.train(input,window.d.draws[t],j<slots?prior.key:baselinePlan.key);
                if(firstUse==null)firstUse=task.execution;
            }
        }
        for(Trial task:trials)task.seal();
        for(int i=0;i<N;i++){
            poll();
            var input=new Input(window.probe(i));
            for(int j=0;j<trials.size();j++){
                if((j&15)==0)poll();
                trials.get(j).probe(input,i);
            }
        }
        for(var x:trials)x.reason=history.archive.decide(x.model,x.actions,x.untrained,x.dropped,x.before);
        // The selector and all removal branches are now immutable.
        for(int t=period.score;t<period.stop;t++){
            poll();
            var input=new Input(period.at(t));
            for(int j=0;j<trials.size();j++){
                if((j&15)==0)poll();
                trials.get(j).evaluate(input,t-period.score,window.d.draws[t]);
            }
        }
        var results=new ArrayList<Result>(trials.size());
        for(Trial t:trials)results.add(new Result(t.model,t.tested,t.naive,t.eligible(),t.remove.length));
        compare(results);
    }
    private static void poll(){CooperativeContinuationR26.poll();}
    private static final class Result {
        final CardTreeR35 model;
        final Tape tested,naive;
        final boolean eligible;
        Result(CardTreeR35 model,Tape tested,Tape naive,boolean eligible,int removals){
            require(removals==model.edges.length);
            this.model=model;this.tested=tested;this.naive=naive;this.eligible=eligible;
        }
    }

    // Rebuild every dispatched identity and its first gradient in a cold
    // scratch head. This never updates an archived parent, reselects a
    // window or charges a historical comparison as a new observation.
    void recover(CardFieldR35 frozen,List<CardPacketR35.Recorded> records){
        require(next==null&&field==null&&trials.isEmpty());
        if(frozen==null){require(records.isEmpty());quarantine();return;}
        require(records.size()==slots*2);
        field=frozen;
        var input=new Input(period.at(period.head));
        int[] label=window.d.draws[period.head];
        var results=new ArrayList<Result>(records.size());
        for(int j=0;j<records.size();j++){
            if((j&7)==0)poll();
            var r=records.get(j);
            boolean baseline=j>=slots;
            var model=program(j%slots,baseline);
            require(model.trial.equals(r.model.trial)&&model.law==r.model.law&&model.node==r.model.node
                    &&Arrays.equals(model.edges,r.model.edges)&&model.phenotype.equals(r.model.phenotype));
            String before=new CardTreeR35(model.trial,zero,model.law,model.node,model.parents).state();
            require(before.equals(r.before));
            Vote first=model.update(input,label);
            String dispatch=baseline?baselinePlan.key:prior.key;
            require(Trial.firstStep(model,input,dispatch,before,first).equals(r.execution));
            if(j==0)firstUse=r.execution;
            results.add(new Result(r.model,r.score,r.naive,"DISTINCT_TRAIN_EFFECT".equals(r.reason),r.drops.length));
        }
        compare(results);
    }

    // Use the same paired block arithmetic on first execution and on cold
    // recovery. Stored quotas or aggregate gains alone never fund a draw.
    private void compare(List<Result> results){
        int[] denominators=new int[LAWS.length];
        for(int i=0;i<slots;i++){
            Result a=results.get(i),b=results.get(slots+i);
            if(a.model.law!=b.model.law)changed++;
            require(Arrays.equals(a.model.edges,b.model.edges)&&a.model.node==b.model.node
                    &&a.model.updates()==b.model.updates());
            for(int block=0;block<BLOCKS;block++){
                adaptiveNet[block]+=a.tested.net(block);
                fixedNet[block]+=b.tested.net(block);
            }
            int law=a.model.law.ordinal();
            denominators[law]++;
            // Only a prospective, supported advantage over a fixed naive
            // action earns exploration weight. This is not replacement.
            if(a.eligible&&a.tested.dominates(a.naive))bonus[law]++;
        }
        next=allocate(prior,bonus,denominators,adaptiveNet,fixedNet);
        outcome=reason(prior,next,adaptiveNet,fixedNet);
        // Cross-generation search is permitted even when a vote confers
        // no utility. Such an edge carries no validation, credit or right.
        var choices=new ArrayList<Result>();
        for(Result t:results.subList(0,slots))if(t.eligible&&t.model.depth<4)choices.add(t);
        choices.sort(Comparator.comparingInt((Result x)->x.tested.worst(x.naive)).reversed()
                .thenComparing(x->x.model.phenotype));
        var taken=new HashSet<Law>();
        for(Result t:choices){
            if(taken.add(t.model.law))nextParents.add(t.model.trial);
            if(nextParents.size()==8)break;
        }
    }
    private static boolean weaker(int[] adaptive,int[] fixed){
        for(int i=0;i<BLOCKS;i++)if(adaptive[i]<fixed[i])return true;
        return false;
    }
    static Plan allocate(Plan prior,int[] earned,int[] denominators,int[] adaptive,int[] fixed){
        int[] weight=Plan.neutral();
        boolean signal=false;
        for(int i=0;i<weight.length;i++){
            require(earned[i]>=0&&earned[i]<=denominators[i]);
            if(earned[i]>0){
                weight[i]+=Math.min(3,(3*earned[i]+denominators[i]-1)/denominators[i]);
                signal=true;
            }
        }
        return !signal||weaker(adaptive,fixed)
                ?new Plan(Plan.neutral(),Math.min(2,prior.strikes+1)):new Plan(weight,0);
    }
    static String reason(Plan prior,Plan next,int[] adaptive,int[] fixed){
        if(weaker(adaptive,fixed))return "REVERT_FIXED_WORST_BLOCK";
        if(next.strikes>0)return "REVERT_FIXED_NO_EVIDENCE";
        return prior.key.equals(next.key)?"KEEP_ALLOCATION":"RESERVE_EXPLORATION";
    }
    String law(){return route(outcome,bonus);}
    static String route(String outcome,int[] bonus){
        if(!"RESERVE_EXPLORATION".equals(outcome))return null;
        int best=-1;
        for(int i=0;i<bonus.length;i++)if(bonus[i]>0&&(best<0||bonus[i]>bonus[best]))best=i;
        if(best<0)return null;
        switch(LAWS[best]){
            case H02:case H26:case H27:return BoardSequenceR24.LINK;
            case H03:case H04:case H22:case H25:return BoardSequenceR24.PATH;
            case H08:case H21:return BoardProgramR24.EXCHANGE;
            case H05:case H28:return BoardSequenceR24.SWITCH;
            case H11:case H12:case H23:return BoardAdaptiveR24.GRAPH;
            default:return BoardAdaptiveR24.LOCAL;
        }
    }
}
