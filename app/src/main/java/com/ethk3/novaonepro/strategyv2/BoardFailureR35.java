package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/**
 * TRAIN-only diagnosis for the otherwise unhandled case of a stable action
 * distribution that keeps making the same errors. Each round sees at most
 * three consecutive 32-period blocks. Only the first can select a parent
 * or a complement. The other two can only veto. The SELECT portfolio and
 * observer feedback are separate experiments with separate exposure clocks.
 */
final class BoardFailureR35 {
    static final String KEY="boardFailureR35",CLOCK="boardFailureClockR35";
    private static final int WIDTH=32,ROWS=3*WIDTH,MIN=16;
    private static final String ABI="R35_TRAIN_FAILURE_1";
    private final BoardGrowthR24 growth;
    private final Map<String,Object> result=new LinkedHashMap<>();
    private final Set<String> mechanisms=new HashSet<>();
    private final long prior;
    private long through;
    private int repairSlot=-1,joinSlot=-1;
    private PolicySpecR27 parent,other;
    private boolean consumed;
    private static String hash(Object o){return StatsR27.sha256(ABI+JsonR27.write(o));}
    private static void check(boolean ok){if(!ok)throw new IllegalStateException("R35_FAILURE_QUESTION");}
    static Object carry(Map<String,Object> stats){
        Object last=stats.get(CLOCK);
        if(last==null)return null;
        var row=(List<?>)last;
        check(row.size()==3&&hash(row.subList(0,2)).equals(row.get(2))&&((Number)row.get(0)).longValue()>0);
        return last;
    }
    private static boolean usable(PolicySpecR27 p){
        return p!=null&&root(p)&&contract(p)&&p.program==null&&!BoardMatchedR24.root(p.ast)
                &&!BoardBlendR24.blend(p.ast)&&!PolicyContractR30.controlOnly(p);
    }
    private static final class Run {
        final PolicySpecR27 p;
        final byte[] outcome=new byte[ROWS];
        final int[] acts=new int[3],miss=new int[3],sites=new int[10];
        final int[][] transfer=new int[3][4]; // rescued, lost, common miss, common hit
        final String receipt;
        Run(EvolutionLoopR27.Member m,BoardGrowthR24 g,int start){
            p=m.spec;
            if(m.kept!=null)m.kept.verify(m,g.c);
            else check(m.trace!=null&&m.trace.position==0&&m.trace.from==g.c.split.trainFrom
                    &&m.trace.to==g.c.split.selectTo&&m.trace.temperature==m.tau);
            int[] choices=new int[ROWS];
            for(int i=0;i<ROWS;i++){
                if((i&31)==0)CooperativeContinuationR26.poll();
                int part=i/WIDTH,t=start+i,limit=start+(part+1)*WIDTH;
                if(!g.allowed(t,limit))continue;
                int mask=m.kept!=null?m.kept.decision(t):MemberChoicesR24.choice(m.trace,t);
                if(mask<=0)continue;
                int pos=m.kept!=null?m.kept.at(t):m.trace.at(t);
                check(pos>=1&&pos<=10&&Integer.bitCount(mask)==3);
                int actual=g.c.data.draws[t][pos-1];
                boolean wrong=(mask&(1<<(actual-1)))==0;
                outcome[i]=(byte)(wrong?-1:1);
                acts[part]++;if(wrong){miss[part]++;sites[pos-1]++;}
                choices[i]=(pos<<16)|(mask<<4)|actual;
            }
            receipt=hash(Arrays.asList(m.hash(),choices));
        }
        int deficit(int i){return acts[i]<MIN?0:10*miss[i]-7*acts[i];}
        void compare(Run base){
            for(int i=0;i<ROWS;i++){
                int a=base.outcome[i],b=outcome[i];
                if(a==0||b==0)continue;
                transfer[i/WIDTH][a<0?(b>0?0:2):(b<0?1:3)]++;
            }
        }
        int net(int part){
            int[] r=transfer[part];
            return r[0]+r[1]+r[2]+r[3]<MIN?0:r[0]-r[1];
        }
        Object evidence(){return Arrays.asList(p.policyHash(),acts,miss,sites,receipt);}
    }
    BoardFailureR35(BoardGrowthR24 g,List<EvolutionLoopR27.Member> members,BoardParentsR24 original,
                    Map<String,Integer> allocations,String source){
        growth=g;
        var old=(List<?>)carry(g.stats);
        through=prior=old==null?-1:((Number)old.get(0)).longValue();
        result.put("source",source);result.put("dataset",g.c.data.datasetHash);result.put("generation",g.generation);
        result.put("scope","TRAIN");result.put("formal",false);result.put("previous",prior);
        result.put("through",prior);
        var choices=new TreeMap<String,EvolutionLoopR27.Member>();
        for(var m:members)if(BoardParentsR24.eligible(m,g.generation)&&usable(m.spec)){
            choices.put(m.hash(),m);mechanisms.add(BoardPreferenceR24.base(m.spec.ast));
        }
        result.put("candidates",new ArrayList<>(choices.keySet()));
        result.put("distinct",mechanisms.size());
        if(choices.isEmpty()){state("NO_REPAIRABLE_PARENT");return;}
        var c=g.c;
        if(c.labels!=c.data.draws||c.data.legacyIdentityR31||
                ReplayEvaluatorR27.allowedRowsR24(c.split.trainTo)!=c.split.trainTo){
            state("UNVERIFIED_TRAIN");return;
        }
        // Keep the measured drift study's first slot and any extra slots
        // commissioned for other research. Use only ordinary I10 / I11.
        repairSlot=slot(original,allocations,"I10");
        joinSlot=slot(original,allocations,"I11");
        if(repairSlot<0&&joinSlot<0){state("NO_ORDINARY_SLOT");return;}
        int first=c.split.trainFrom+24,end=c.split.trainTo;
        int at=Arrays.binarySearch(c.data.ordinals,prior);
        first=Math.max(first,at<0?-at-1:at+1);
        if(first>end-ROWS||c.split.trainSize()<300){state("WAIT_COMPLETE_BLOCKS");return;}
        long units=ROWS*(128L*choices.size()+1);
        if(!g.budget.quoteR24(units,units,false)||!g.budget.reserveComparisonR24("I10",units)){
            state("WAIT_DIAGNOSIS_BUDGET");return;
        }
        int last=first+ROWS-1;
        for(int t=first+1;t<=last;t++)if(!c.data.consecutive(t,1)){
            // An unresolved hole is a boundary. Neither fabricate losses
            // in the gap nor join the two sides as one validation block.
            result.put("gap",c.data.ordinals[t]);
            first=t;
            last=first+ROWS-1;
            if(last>=end){state("WAIT_CONTIGUOUS_BLOCKS");return;}
        }
        through=c.data.ordinals[last];
        result.put("units",units);result.put("first",c.data.ordinals[first]);result.put("last",through);
        result.put("earliestNext",Math.addExact(c.data.ordinals[end-1],1L));
        result.put("cuts",Arrays.asList(first,first+WIDTH,first+2*WIDTH,first+ROWS));
        var pool=new ArrayList<Run>();
        var evidence=new ArrayList<Object>();
        Run worst=null;
        for(var m:choices.values()){
            var r=new Run(m,g,first);pool.add(r);evidence.add(r.evidence());
            if(r.deficit(0)>0&&(worst==null||r.deficit(0)>worst.deficit(0)))worst=r;
        }
        result.put("observed",evidence);
        if(worst==null){closed("NO_REPEATED_FAILURE");return;}
        result.put("parent",worst.p.policyHash());result.put("parentProgram",worst.p.fullJson());
        if(worst.deficit(1)<=0||worst.deficit(2)<=0){closed("LATER_BLOCK_VETO");return;}
        parent=worst.p;
        Run best=null;
        for(var r:pool){
            if(r==worst||underlying(parent.ast).equals(underlying(r.p.ast))||
                    BoardPreferenceR24.base(parent.ast).equals(BoardPreferenceR24.base(r.p.ast)))continue;
            r.compare(worst);
            if(r.net(0)>0&&(best==null||r.net(0)>best.net(0)))best=r;
        }
        if(best==null)result.put("complement",mechanisms.size()<2?"NO_INDEPENDENT_STRUCTURE":"NO_MATCHED_RESCUE");
        else{
            result.put("alternative",best.p.policyHash());result.put("alternativeProgram",best.p.fullJson());
            result.put("rescueLostCommonMissCommonHit",Arrays.asList(best.transfer));
            if(best.net(1)<=0||best.net(2)<=0)result.put("complement","LATER_BLOCK_VETO");
            else{other=best.p;result.put("complement","NOMINATED");}
        }
        if(repairSlot<0&&(other==null||joinSlot<0)){closed("NO_APPLICABLE_SLOT");return;}
        state("NOMINATED");
    }
    private static int slot(BoardParentsR24 baseline,Map<String,Integer> grants,String id){
        int used=baseline.supports(id)?1:0;
        return grants.getOrDefault(id,0)>used?used:-1;
    }
    private void state(String status){result.put("status",status);}
    private void closed(String status){consumed=true;state(status);}
    boolean selected(String id,int index){
        return parent!=null&&index>=0&&("I10".equals(id)&&index==repairSlot
                ||"I11".equals(id)&&other!=null&&index==joinSlot);
    }
    PolicySpecR27 propose(StatsR27.SplitMix rng,String id,int index){
        check(selected(id,index)&&!result.containsKey(id));
        var budget=growth.budget;
        long cost=budget.spentThisGeneration(),blocked=budget.blockedComparisonsR24();
        var proposal=new LinkedHashMap<String,Object>();
        proposal.put("seed",rng.state);proposal.put("slot",index);
        boolean two="I11".equals(id);
        PolicySpecR27 child=two?growth.join(Arrays.asList(parent,other),rng):growth.repair(rng,parent,true);
        proposal.put("cost",budget.spentThisGeneration()-cost);
        if(child!=null){
            check(child.meta!=null&&child.meta.generation==growth.generation&&child.meta.parents.contains(parent.policyHash())
                    &&(!two||child.meta.parents.contains(other.policyHash()))&&root(child)&&contract(child));
            proposal.put("child",child.policyHash());proposal.put("operator",child.meta.operator);
            proposal.put("state","PROPOSED");consumed=true;
        }else if(budget.blockedComparisonsR24()>blocked||budget.spentThisGeneration()==cost){
            proposal.put("state",budget.blockedComparisonsR24()>blocked?"WAIT_BUDGET":"NOT_EXECUTED");
        }else{proposal.put("state","NO_DISTINCT_CHILD");consumed=true;}
        result.put(id,proposal);state(consumed?"ATTEMPTED":"WAIT_EXECUTION");
        return child;
    }
    /** Independent, parentless studies still face the original birth,
     * replay and selection gates. They cannot fill the current parent pool. */
    PolicySpecR27 supplement(StatsR27.SplitMix rng,List<PolicySpecR27> drafts){
        var available=new HashSet<>(mechanisms);
        for(var p:drafts)if(usable(p))available.add(BoardPreferenceR24.base(p.ast));
        if(available.size()>=2)return null;
        String law=available.contains(BoardAdaptiveR24.LOCAL)?BoardAdaptiveR24.ORBIT:BoardAdaptiveR24.LOCAL;
        var added=growth.create(rng,null,null,law);
        result.put("seedLaw",law);
        if(added!=null){
            check(added.meta.parents.isEmpty()&&added.meta.generation==growth.generation);
            result.put("seed",added.policyHash());
        }
        return added;
    }
    static void verify(Map<String,Object> stats,List<EvolutionLoopR27.Pending> pending,EvalContextR27 c,int generation){
        if(!stats.containsKey(KEY))return;
        var signed=(List<?>)stats.get(KEY);
        var row=(Map<?,?>)signed.get(0);
        check(signed.size()==2&&hash(row).equals(signed.get(1))&&"TRAIN".equals(row.get("scope"))
                &&Boolean.FALSE.equals(row.get("formal"))&&c.data.datasetHash.equals(row.get("dataset"))
                &&((Number)row.get("generation")).intValue()==generation);
        var clock=(List<?>)carry(stats);
        long through=((Number)row.get("through")).longValue();
        check((clock==null?-1L:((Number)clock.get(0)).longValue())==through);
        if(through>((Number)row.get("previous")).longValue()){
            check(clock!=null&&clock.get(1).equals(signed.get(1))&&through==((Number)row.get("last")).longValue());
        }
        for(String id:new String[]{"I10","I11"})if(row.containsKey(id)){
            var attempt=(Map<?,?>)row.get(id);
            if(!attempt.containsKey("child"))continue;
            boolean bound=false;
            for(var p:pending){
                var spec=p.spec;
                if(spec==null||spec.meta==null||!root(spec)||!spec.meta.parents.contains(row.get("parent"))
                        ||!attempt.get("child").equals(spec.policyHash()))continue;
                if("I11".equals(id))check(spec.meta.parents.contains(row.get("alternative")));
                check(generation==spec.meta.generation&&attempt.get("operator").equals(spec.meta.operator));
                bound=true;break;
            }
            check(bound);
        }
    }
    void publish(){
        if(consumed)result.put("through",through);
        String proof=hash(result);
        if(consumed){
            var cursor=Arrays.asList(through,proof);
            growth.stats.put(CLOCK,Arrays.asList(through,proof,hash(cursor)));
        }
        growth.stats.put(KEY,Arrays.asList(result,proof));
    }
}
