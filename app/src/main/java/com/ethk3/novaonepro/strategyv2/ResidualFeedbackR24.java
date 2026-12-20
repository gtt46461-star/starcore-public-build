package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResidualGrowthR24.KEY;
import static com.ethk3.novaonepro.strategyv2.ResidualGrowthR24.OP;

/**
 * Exploration affects the next set of candidate graphs only. It cannot
 * move a threshold, award confirmation, or replace the serving model.
 * Everything carried across steps is in the normal generation snapshot.
 */
final class ResidualFeedbackR24 {
    static final String PREVIOUS="residualFrontierR24",PAIR="residualComparisonR24",NEXT="residualOutcomeR24";
    static final String DESIGN="R24_RESIDUAL_ROTATION_1";
    private ResidualFeedbackR24(){}
    private static String hash(Object o){return StatsR27.sha256(JsonR27.write(o));}
    private static void require(boolean valid){
        if(!valid)throw new IllegalStateException("R24_RESIDUAL_RECEIPT_MISMATCH");
    }
    private static Map<?,?> evidence(Object item){
        require(item instanceof Map);
        return (Map<?,?>)item;
    }

    static Object carry(Map<String,Object> stats,EvalContextR27 c,int generation){
        Object record=stats.containsKey(NEXT)?stats.get(NEXT):stats.get(PREVIOUS);
        if(record==null)return null;
        Map<?,?> step=evidence(record);
        if(!c.data.datasetHash.equals(step.get("dataset"))||!c.split.describe().equals(step.get("split")))return null;
        avoid(record,c,generation);
        return record;
    }
    static int avoid(Object record,EvalContextR27 c,int gen){
        if(record==null)return 0;
        Map<?,?> row=evidence(record);
        Map<Object,Object> body=new LinkedHashMap<>(row);
        Object check=body.remove("digest");
        require(DESIGN.equals(row.get("version"))&&hash(body).equals(check)
                &&c.data.datasetHash.equals(row.get("dataset"))&&c.split.describe().equals(row.get("split"))
                &&row.get("generation") instanceof Number&&row.get("avoid") instanceof Number);
        long g=((Number)row.get("generation")).longValue(),mask=((Number)row.get("avoid")).longValue();
        require(g>=0&&g<gen&&mask>=0&&mask<15);
        return (int)mask;
    }

    // The complete SELECT traces have already been produced by the same
    // replay owner. Compare them before retirement releases their buffers.
    static void measure(Map<String,Object> stats,List<EvolutionLoopR27.Pending> proposals,EvalContextR27 c){
        Object proposal=stats.get(KEY);
        if(proposal==null)return;
        Map<?,?> m=evidence(proposal);
        if(!"PROPOSED".equals(m.get("state")))return;
        require(c.data.datasetHash.equals(m.get("dataset")));
        EvolutionLoopR27.Pending parent=null,child=null;
        for(EvolutionLoopR27.Pending p:proposals){
            if(p.spec==null||p.spec.meta==null)continue;
            if(OP.equals(p.spec.meta.operator)&&m.get("child").equals(p.spec.policyHash()))child=p;
            if("R24_STREAM".equals(p.spec.meta.operator)&&m.get("parent").equals(p.spec.policyHash()))parent=p;
        }
        Map<String,Object> r=new LinkedHashMap<>();
        r.put("scope","PAIRED_DEVELOPMENT_ONLY");r.put("formal",false);r.put("plan",hash(m));
        r.put("parentState",parent==null?"ABSENT":parent.state);
        r.put("childState",child==null?"ABSENT":child.state);
        r.put("reason",child==null?"MISSING":child.reason);
        r.put("from",c.split.selectFrom);r.put("to",c.split.selectTo);
        boolean positive=false;
        if(child!=null&&parent!=null&&"BORN".equals(child.state)&&"BORN".equals(parent.state)){
            require(child.trace!=null&&parent.trace!=null&&child.spec.meta.parents.equals(
                    Collections.singletonList(parent.spec.policyHash())));
            PolicyContrastR24 a=new PolicyContrastR24(child.trace,c),b=new PolicyContrastR24(parent.trace,c);
            PolicyContrastR24.Pair pair=new PolicyContrastR24.Pair(child.trace,parent.trace,c);
            r.put("derived",a.summary());r.put("reference",b.summary());r.put("matched",pair.summary());
            positive=PermutationSearchR24.advantage(a,b,pair);
        }
        r.put("pairedImprovement",positive);
        stats.put(PAIR,r);
    }
    static void finish(Map<String,Object> stats,List<EvolutionLoopR27.Member> survivors,EvalContextR27 c,int gen){
        if(!stats.containsKey(PAIR))return;
        Map<?,?> m=evidence(stats.get(KEY)),r=evidence(stats.get(PAIR));
        require(hash(m).equals(r.get("plan"))&&m.get("winner") instanceof Number
                &&m.get("generation") instanceof Number&&((Number)m.get("generation")).longValue()==gen
                &&c.data.datasetHash.equals(m.get("dataset")));
        boolean active=false;
        for(EvolutionLoopR27.Member x:survivors)if(x.hash().equals(m.get("child"))&&x.spec.meta!=null
                &&OP.equals(x.spec.meta.operator)&&x.spec.meta.generation==gen){active=true;break;}
        int index=((Number)m.get("winner")).intValue(),bit=1<<(index%4);
        int last=avoid(stats.get(PREVIOUS),c,gen);
        require(index>=0&&index<1200&&(bit&last)==0);
        boolean better=active&&Boolean.TRUE.equals(r.get("pairedImprovement"))
                &&m.get("unitTemperatureLogGain") instanceof Number
                &&((Number)m.get("unitTemperatureLogGain")).doubleValue()>0;
        // A failed formula changes the grammar explored next time. Rotate
        // after all four shapes have had their turn. Never blacklist all.
        int blocked=better?0:(last|bit);
        if(blocked==15)blocked=bit;
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("version",DESIGN);row.put("generation",gen);row.put("dataset",c.data.datasetHash);
        row.put("split",c.split.describe());row.put("comparison",hash(r));
        row.put("priorChild",m.get("child"));row.put("active",active);row.put("formal",false);
        row.put("outcome",better?"REOPEN_ALL_AFTER_PAIRED_GAIN":"ROTATE_UNPROVEN_RELATION");
        row.put("avoid",blocked);row.put("digest",hash(row));
        stats.put(NEXT,row);
    }
}
