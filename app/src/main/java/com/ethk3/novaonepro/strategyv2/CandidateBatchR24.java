package com.ethk3.novaonepro.strategyv2;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** An immutable projection of the persisted pending list. No spec or outcome
 * leaves the evolution owner. Counts refer to slots, not unique discoveries. */
public final class CandidateBatchR24 {
    private final String dataset;
    private final long generation,step,updated;
    public final int slots,candidates,joint,born,bornJoint,families,empty;
    public final String distribution;
    CandidateBatchR24(String key,long gen,long phase,long clock,List<EvolutionLoopR27.Pending> pending){
        this(count(pending),key,gen,phase,clock);
    }
    private static Count count(List<EvolutionLoopR27.Pending> pending){
        Count count=new Count();
        for(var p:pending)count.add(p.spec,p.state);
        return count;
    }
    // Both the live owner and the detached, read-only presentation use
    // identical slot, family and birth definitions.
    static final class Count {
        final Map<String,Integer> sources=new TreeMap<>();
        int slots,candidates,joint,passed,passedJoint;
        void add(PolicySpecR27 spec,String state){
            slots++;
            if(spec==null)return;
            candidates++;
            boolean board=BoardProgramR24.root(spec);
            if(board)joint++;
            if("BORN".equals(state)){passed++;if(board)passedJoint++;}
            String idea=EvolutionLoopR27.familyR31(spec);
            if(idea.matches("I[0-9]{2}"))sources.put(idea,sources.getOrDefault(idea,0)+1);
        }
    }
    CandidateBatchR24(Count count,String key,long gen,long phase,long clock){
        dataset=key;generation=gen;step=phase;updated=clock;
        slots=count.slots;candidates=count.candidates;joint=count.joint;
        born=phase==4?count.passed:0;bornJoint=phase==4?count.passedJoint:0;
        empty=slots-candidates;families=count.sources.size();
        Map<String,Integer> sources=count.sources;
        StringBuilder text=new StringBuilder();
        for(var e:sources.entrySet()){
            if(text.length()>0)text.append("  ");
            text.append(e.getKey()).append(" × ").append(e.getValue());
        }
        distribution=text.toString();
    }
    boolean matches(String key,long gen,long phase,long clock){
        return key!=null&&key.equals(dataset)&&generation==gen&&phase==step&&updated==clock&&clock>0;
    }
    public String summary(){
        String text="本批候选草稿 "+candidates+" 条 · 十位联选 "+joint+" 条";
        if(step==4)text+="\n通过出生校验 "+born+" 条 · 十位联选 "+bornJoint+" 条";
        if(families>0)text+="\n涉及 "+families+" 个思路来源";
        if(empty>0)text+=(families>0?" · ":"\n")+"未生成 "+empty+" 项";
        return text;
    }
}
