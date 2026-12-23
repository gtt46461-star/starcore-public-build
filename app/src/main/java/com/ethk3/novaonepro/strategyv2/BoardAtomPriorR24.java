package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * A published atom prior chooses a question to put to a full-field fitter.
 * A second-order transition proposes ordered composition. A cross-position
 * conditional proposes a contraction over three scales. Neither prior
 * modifies the fitted field, the choice of a site, or any acceptance test.
 */
final class BoardAtomPriorR24 {
    static final String KEY="jointAtomPriorR24";
    static final String ABI="R24_TWO_FIELD_QUESTIONS_1";
    private static final String[] KINDS={"trans2","crosscond"};
    static String law(int selected){
        if(selected==0)return BoardProcessR24.PRODUCT;
        if(selected==1)return BoardAdaptiveR24.GRAPH;
        throw new IllegalArgumentException("R24_ATOM_FIELD");
    }
    static long seed(long original,int gen,int index){
        // The stream for proposal allocation is private. It must not move
        // the generation RNG or the seed reserved for a shuffled control.
        return original^0x18b1312973b03629L^(((long)gen)<<32)^index;
    }
    final List<Object> record;
    final String op;
    BoardAtomPriorR24(long original,IdeaFamilyR27.Context c){
        var s=c.sampling;var source=s.source;
        check(c.board!=null&&c.generation==c.board.generation&&"I09".equals(s.family)&&s.ordinal>=0&&
                source.dataset.equals(c.board.c.data.datasetHash)&&source.weights.equals(c.leafWeight));
        long key=seed(original,c.generation,s.ordinal);
        // Replay the very same draw for the equal-prior comparison.
        String kind=IdeaFamilyR27.Grow.pick(KINDS,c,new StatsR27.SplitMix(key));
        double u=new StatsR27.SplitMix(key).nextDouble();
        int equal=AtomSamplingR24.select(KINDS,Collections.emptyMap(),u);
        int chosen=AtomSamplingR24.select(KINDS,c.leafWeight,u);
        check(KINDS[chosen].equals(kind));
        op=law(chosen);
        record=Arrays.asList(ABI,source.run,source.dataset,source.revision,source.states,
                c.generation,s.ordinal,Long.toString(original),
                Double.toHexString(c.leafWeight.getOrDefault(KINDS[0],1d)),
                Double.toHexString(c.leafWeight.getOrDefault(KINDS[1],1d)),law(equal),op);
    }
    static PolicySpecR27 propose(StatsR27.SplitMix rng,IdeaFamilyR27.Context c){
        String fallback=(c.generation&1)==0?BoardProcessR24.PRODUCT:BoardAdaptiveR24.GRAPH;
        if(c.sampling==null||!"I09".equals(c.sampling.family))return c.board.create(rng,null,null,fallback);
        var q=new BoardAtomPriorR24(rng.state,c);
        int before=c.board.trials.size();
        PolicySpecR27 child=c.board.create(rng,null,null,q.op);
        if(c.board.trials.size()==before){
            check(child==null);
            return null;
        }
        check(c.board.trials.size()==before+1);
        var trial=c.board.trials.get(before);
        check("I09".equals(trial.get("family"))&&q.op.equals(trial.get("domain")));
        trial.put(KEY,q.record);
        return child;
    }

    static String checked(List<?> v,String dataset,int gen){
        check(v.size()==12&&ABI.equals(v.get(0))&&v.get(1) instanceof String&&!((String)v.get(1)).isEmpty()
                &&dataset.equals(v.get(2))&&v.get(3) instanceof Number&&((Number)v.get(3)).longValue()>=0
                &&v.get(4) instanceof String&&((String)v.get(4)).matches("[0-9a-f]{64}")
                &&BoardTurnR24.val(v,5,Integer.MAX_VALUE)==gen);
        int ix=BoardTurnR24.val(v,6,Integer.MAX_VALUE);
        long original=Long.parseLong((String)v.get(7));
        Map<String,Double> w=new HashMap<>();
        for(int i=0;i<2;i++){
            String encoded=(String)v.get(8+i);
            double value=Double.parseDouble(encoded);
            check(value>=.25&&value<=2.&&Double.toHexString(value).equals(encoded));
            w.put(KINDS[i],value);
        }
        double u=new StatsR27.SplitMix(seed(original,gen,ix)).nextDouble();
        String normal=law(AtomSamplingR24.select(KINDS,Collections.emptyMap(),u));
        String chosen=law(AtomSamplingR24.select(KINDS,w,u));
        check(normal.equals(v.get(10))&&chosen.equals(v.get(11)));
        return chosen;
    }
    static void publish(Map<String,Object> note,Object studies){
        if(!(studies instanceof List))return;
        var items=new ArrayList<Object>();
        int gen=count(note,"generation",Integer.MAX_VALUE);String source=(String)note.get("dataset");
        for(Object o:(List<?>)studies){
            if(!(o instanceof Map)||!((Map<?,?>)o).containsKey(KEY))continue;
            var t=row(o);
            var v=list(t.get(KEY),12);
            check("I09".equals(t.get("family"))&&"H_TRAIN".equals(t.get("scope"))&&
                    count(t,"generation",Integer.MAX_VALUE)==gen&&count(t,"positions",1023)==1023&&
                    checked(v,source,gen).equals(t.get("domain")));
            items.add(v);
        }
        if(!items.isEmpty())note.put(KEY,items);
    }
    static void append(StringBuilder out,Map<String,Object> note,String source,int gen){
        if(!note.containsKey(KEY))return;
        check(note.get(KEY) instanceof List);
        int composition=0,graph=0,changed=0;
        var ids=new HashSet<Integer>();
        for(Object obj:(List<?>)note.get(KEY)){
            var v=list(obj,12);
            String selected=checked(v,source,gen);
            check(ids.add(BoardTurnR24.val(v,6,Integer.MAX_VALUE)));
            if(BoardProcessR24.PRODUCT.equals(selected))composition++;else graph++;
            if(!selected.equals(v.get(10)))changed++;
        }
        check(!ids.isEmpty());
        out.append("\n原子评分引导的十位训练 · 路径合成 ").append(composition)
                .append(" 次 · 跨尺度交替路径 ").append(graph)
                .append(" 次\n对比等权取样，改变研究方向 ").append(changed)
                .append(" 次。只统计已分配训练的提案，资格另验。");
    }
}
