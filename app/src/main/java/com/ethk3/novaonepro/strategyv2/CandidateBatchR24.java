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
        dataset=key;generation=gen;step=phase;updated=clock;
        slots=pending.size();
        int n=0,b=0,kept=0,all=0;
        Map<String,Integer> sources=new TreeMap<>();
        for(var p:pending){
            if(p.spec==null)continue;
            n++;
            boolean board=BoardProgramR24.root(p.spec);
            if(board)b++;
            if(phase==4&&"BORN".equals(p.state)){kept++;if(board)all++;}
            String idea=EvolutionLoopR27.familyR31(p.spec);
            if(idea.matches("I[0-9]{2}"))sources.put(idea,sources.getOrDefault(idea,0)+1);
        }
        candidates=n;joint=b;born=kept;bornJoint=all;empty=slots-n;families=sources.size();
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
