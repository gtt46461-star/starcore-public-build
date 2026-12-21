package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionInductionR24.Program;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;

/**
 * A frontier contains executable syntax, an ablation direction and
 * development provenance. It contains no fitted model, ranking credit,
 * learning rate, eligibility or confirmation evidence. Each generation
 * relearns the entire law before a new execution can be recorded.
 */
final class MotionLineageR24 {
    static final String NEXT="motionNextR24",PREVIOUS="motionOriginR24",
            PLAN="motionPlanR24",REVIEW="motionReviewR24",SLOTS="motionSlotsR24";
    static void need(boolean ok){
        if(!ok)throw new IllegalStateException("R24_REMAP_LINEAGE");
    }
    static String digest(Object o){return StatsR27.sha256(JsonR27.write(o));}
    static Map<?,?> row(Object o){need(o instanceof Map);return (Map<?,?>)o;}
    static int number(Object o){
        need(o instanceof Number&&((Number)o).doubleValue()==((Number)o).intValue());
        return ((Number)o).intValue();
    }
    static String law(int generation){return (generation&1)==1?INNER:OUTER;}
    static boolean research(Map<?,?> m){
        return ABI.equals(m.get("version"))&&Boolean.FALSE.equals(m.get("formal"))
                &&Boolean.FALSE.equals(m.get("independent"));
    }
    static Map<String,Object> header(EvalContextR27 c,String build,int gen){
        var m=new LinkedHashMap<String,Object>();
        m.put("version",ABI);m.put("dataset",c.data.datasetHash);m.put("build",build);
        m.put("split",c.split.describe());m.put("generation",gen);
        m.put("formal",false);m.put("independent",false);
        return m;
    }
    static Map<?,?> origin(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(PREVIOUS)==null)return Collections.emptyMap();
        var m=row(stats.get(PREVIOUS));
        var unsealed=new LinkedHashMap<>(m);
        Object pin=unsealed.remove("digest");
        need(research(m)&&digest(unsealed).equals(pin)&&gen-1==number(m.get("generation"))
                &&build.equals(m.get("build"))&&c.data.datasetHash.equals(m.get("dataset"))
                &&c.split.describe().equals(m.get("split")));
        return m;
    }
    static Program read(Map<?,?> item,String op){
        var s=PolicySpecR27.parse((String)item.get("formula"));
        need(s.fullJson().equals(item.get("formula"))&&s.policyHash().equals(item.get("policy"))
                &&s.meta.generation==number(item.get("born"))&&s.meta.parents.isEmpty()
                &&RemapStudyR24.tracks(s)&&s.meta.operator.equals(RemapStudyR24.OP+op)
                &&s.ast.op.equals(op)&&valid(s.ast)&&item.get("front") instanceof Boolean);
        return new Program(op,s.ast.ints[0],s.ast.ints[1]);
    }
    static final class Direction {
        final Program parent;
        final boolean front;
        final int phase;
        final Object source;
        Direction(Map<?,?> memory,String op,int gen){
            source=memory.get("digest");
            var previous=memory.get(op)==null?null:row(memory.get(op));
            Program program=previous==null?null:read(previous,op);
            if(previous!=null)need(number(previous.get("born"))<gen);
            int phase0=previous==null?gen/2%8:number(previous.get("phase"));
            if(program!=null&&program.degree()==2*LETTERS){
                phase0=(phase0+1)%8;program=null;
            }
            phase=phase0;parent=program;
            need(phase>=0&&phase<8);
            boolean side=previous!=null&&Boolean.TRUE.equals(previous.get("front"));
            if(program!=null&&!program.outer()&&length(side?program.a:program.b)==LETTERS)side=!side;
            front=side;
        }
    }
    static boolean side(Map<?,?> review,int gen){
        // Prefer extending the less useful side. The masked competitors
        // were issued on exactly this program's exposed calendar.
        // Compare proper losses only when both were actually available.
        if(review.get("pairedSides")!=null&&number(review.get("pairedSides"))>0){
            double gain=((Number)review.get("omitFirstLogGain")).doubleValue();
            need(Double.isFinite(gain));
            if(Math.abs(gain)>1.e-12)return gain>0.;
        }
        return (gen&2)==0;
    }
    private static Object buildNext(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(PLAN)==null&&stats.get(PREVIOUS)==null)return null;
        var memory=origin(stats,c,gen,build);
        if(stats.get(BirthCohortR24.KEY)==null)return null;
        var cohort=row(stats.get(BirthCohortR24.KEY));
        var ids=(List<?>)stats.get("birthPolicyHashes");
        var states=(List<?>)cohort.get("outcomes");
        need(build.equals(stats.get("birthBuildR24"))&&build.equals(cohort.get("build"))
                &&gen==number(cohort.get("generation"))&&c.data.datasetHash.equals(cohort.get("dataset"))
                &&SplitR27.SELECT.equals(cohort.get("role"))
                &&c.split.selectTo-c.split.selectFrom==number(cohort.get("rows"))
                &&ids.size()==states.size()&&BirthCohortR24.digest(ids,cohort).equals(cohort.get("digest")));
        var next=header(c,build,gen);
        next.put("cohort",cohort.get("digest"));next.put("origin",memory.get("digest"));
        for(String op:new String[]{INNER,OUTER})if(memory.containsKey(op)){
            read(row(memory.get(op)),op);next.put(op,memory.get(op));
        }
        if(stats.get(REVIEW)!=null){
            String op=law(gen);
            var verdict=row(stats.get(REVIEW));var plan=row(stats.get(PLAN));
            need(research(plan)&&research(verdict)&&gen==number(plan.get("generation"))
                    &&op.equals(plan.get("law"))&&digest(plan).equals(verdict.get("plan"))
                    &&build.equals(plan.get("build"))&&c.data.datasetHash.equals(plan.get("dataset"))
                    &&c.split.describe().equals(plan.get("split"))
                    &&Objects.equals(memory.get("digest"),plan.get("origin")));
            next.put("examined",digest(verdict));
            if(Boolean.TRUE.equals(verdict.get("executed"))){
                int index=ids.indexOf(plan.get("child"));
                need(index>=0&&ids.lastIndexOf(plan.get("child"))==index&&states.get(index)!=null
                        &&"BORN".equals(verdict.get("admission")));
                var item=new LinkedHashMap<String,Object>();
                item.put("policy",plan.get("child"));item.put("formula",plan.get("formula"));
                item.put("phase",plan.get("phase"));item.put("front",side(verdict,gen));
                item.put("status",states.get(index));item.put("born",gen);
                item.put("cohort",cohort.get("digest"));item.put("review",digest(verdict));
                var p=read(item,op);
                need(p.wire().equals(row(plan.get("search")).get("form")));
                next.put(op,item);
            }
        }
        if(!next.containsKey(INNER)&&!next.containsKey(OUTER))return null;
        next.put("digest",digest(next));
        return next;
    }
    static void nominate(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        Object policy=buildNext(stats,c,gen,build);
        if(policy!=null)stats.put(NEXT,policy);
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(NEXT)==null)return null;
        var cursor=row(stats.get(NEXT));
        if(!c.data.datasetHash.equals(cursor.get("dataset"))||!build.equals(cursor.get("build"))
                ||!c.split.describe().equals(cursor.get("split")))return null;
        Object expected=buildNext(stats,c,gen-1,build);
        need(expected!=null&&digest(expected).equals(digest(cursor)));
        return expected;
    }
    private MotionLineageR24(){}
}
