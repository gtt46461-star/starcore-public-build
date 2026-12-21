package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.row;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.number;

/** Paired counterfactual feedback directs the next syntax edit. Retain
 * a separate frontier for each chart of the movement tensor. Persist neither
 * model weights nor qualifications in either developmental frontier. */
final class TripleLineageR24 {
    static final String NEXT="tripleNextR24",PREVIOUS="tripleOriginR24",
            PLAN="triplePlanR24",REVIEW="tripleReviewR24",SLOTS="tripleSlotsR24";
    static final String EXTEND="EXTEND",RESTART="RESTART";
    static final int RETAIN=4*N;
    static String law(int gen){return (gen&1)==0?SLOT:TURN;}
    static boolean research(Map<?,?> m){
        return ABI.equals(m.get("version"))&&Boolean.FALSE.equals(m.get("formal"))
                &&Boolean.FALSE.equals(m.get("independent"));
    }
    static Map<String,Object> header(EvalContextR27 c,String build,int gen){
        var m=MotionLineageR24.header(c,build,gen);m.put("version",ABI);return m;
    }
    static void check(Map<?,?> m,EvalContextR27 c,String build,int gen){
        require(research(m)&&gen==number(m.get("generation"))&&build.equals(m.get("build"))
                &&c.data.datasetHash.equals(m.get("dataset"))&&c.split.describe().equals(m.get("split")));
    }
    static Map<?,?> origin(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(PREVIOUS)==null)return Collections.emptyMap();
        var m=row(stats.get(PREVIOUS));
        var unsealed=new LinkedHashMap<>(m);
        Object pin=unsealed.remove("digest");
        check(m,c,build,gen-1);require(gen>0&&digest(unsealed).equals(pin));
        return m;
    }
    static PolicySpecR27 read(Map<?,?> item,String op,int gen){
        var s=PolicySpecR27.parse((String)item.get("formula"));
        require(s.fullJson().equals(item.get("formula"))&&s.policyHash().equals(item.get("policy"))
                &&s.meta.generation==number(item.get("born"))&&s.meta.generation<gen
                &&s.meta.parents.isEmpty()&&TripleStudyR24.tracks(s)&&s.meta.operator.equals(TripleStudyR24.OP+op)
                &&s.ast.op.equals(op)&&valid(s.ast)&&law(s.meta.generation).equals(op)
                &&s.temperature==1&&!s.fitTemperature&&s.lr==0&&s.forget==0
                &&(s.rule==PolicySpecR27.Rule.SCORE_QUANTILE||s.rule==PolicySpecR27.Rule.CONDITIONAL));
        return s;
    }
    static long rewire(long w,int j){
        require(valid(w)&&j>=0&&j<N);
        int old=part(w,j);
        for(int k=1;k<4;k++){
            int next=atom((type(old)+k)%4,slot(old),first(old),second(old));
            long id=compose(next,part(w,(j+1)%3),part(w,(j+2)%3));
            if(valid(id)&&!topology(id).equals(topology(w)))return id;
        }
        throw new IllegalStateException("TRIPLE_MUTATION");
    }
    static final class Direction {
        final PolicySpecR27 parent,partner;
        final String mode;
        final int phase;
        final long stem;
        final Object source,question;
        final LinkedHashSet<Long> seen=new LinkedHashSet<>();
        Direction(Map<?,?> memory,String op,int gen){
            source=memory.get("digest");
            String alt=SLOT.equals(op)?TURN:SLOT;
            var other=memory.get(alt)==null?null:row(memory.get(alt));
            partner=other!=null&&Boolean.TRUE.equals(other.get("transfer"))?read(other,alt,gen):null;
            var entry=memory.get(op)==null?null:row(memory.get(op));
            int age=0;
            if(entry==null){
                parent=null;mode=RESTART;stem=0;
            }else{
                for(Object value:(List<?>)entry.get("seen")){
                    long id=Long.parseLong((String)value);require(valid(id)&&seen.add(id));
                }
                require(seen.size()<=RETAIN);
                age=number(entry.get("phase"));require(age>=0);
                parent=entry.get("formula")==null?null:read(entry,op,gen);
                mode=(String)entry.get("next");
                long v=parent==null?0:rule(parent.ast);
                if(parent!=null)require(seen.contains(v));
                if(EXTEND.equals(mode)){require(parent!=null);stem=v;}
                else if(mode!=null&&mode.matches("REWIRE_[012]")){
                    require(parent!=null);stem=rewire(v,mode.charAt(7)-'0');
                }else{require(RESTART.equals(mode));stem=0;}
            }
            phase=age;
            question=SelectorTransferR24.question(entry,parent);
        }
        Map<String,Object> receipt(){
            var item=new LinkedHashMap<String,Object>();
            item.put("edit",mode);item.put("iteration",phase);
            item.put("parent",parent==null?null:parent.policyHash());
            if(question!=null)item.put(SelectorTransferR24.KEY,question);
            item.put("other",partner==null?null:partner.policyHash());
            item.put("stem",stem==0?null:Long.toString(stem));item.put("seen",digest(asText(seen)));
            return item;
        }
    }
    static List<String> asText(Set<Long> words){
        var out=new ArrayList<String>();
        for(long w:words)out.add(Long.toString(w));
        return out;
    }
    static String edit(long w,Map<?,?> effect){
        require(valid(w));
        // Losing to the same-issue ablation is evidence against that
        // operand. Its vertex set is held fixed while its relation changes.
        int weak=number(effect.get("rewire"));
        require(weak>=0&&weak<=N);
        if(weak<N)return "REWIRE_"+weak;
        return Boolean.TRUE.equals(effect.get("joint"))?EXTEND:RESTART;
    }
    private static Object buildNext(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(PLAN)==null&&stats.get(PREVIOUS)==null)return null;
        var memory=origin(stats,c,gen,build);
        if(stats.get(BirthCohortR24.KEY)==null)return null;
        var cohort=row(stats.get(BirthCohortR24.KEY));
        var ids=(List<?>)stats.get("birthPolicyHashes");
        var states=(List<?>)cohort.get("outcomes");
        require(build.equals(stats.get("birthBuildR24"))&&build.equals(cohort.get("build"))
                &&gen==number(cohort.get("generation"))&&c.data.datasetHash.equals(cohort.get("dataset"))
                &&SplitR27.SELECT.equals(cohort.get("role"))
                &&c.split.selectSize()==number(cohort.get("rows"))&&ids.size()==states.size()
                &&BirthCohortR24.digest(ids,cohort).equals(cohort.get("digest")));
        var next=header(c,build,gen);
        next.put("cohort",cohort.get("digest"));next.put("origin",memory.get("digest"));
        for(String role:new String[]{SLOT,TURN})if(memory.containsKey(role)){
            new Direction(memory,role,gen);next.put(role,memory.get(role));
        }
        if(stats.containsKey(PLAN)){
            var plan=row(stats.get(PLAN));String op=law(gen);
            var d=new Direction(memory,op,gen);
            check(plan,c,build,gen);
            require(op.equals(plan.get("law"))&&Objects.equals(d.source,plan.get("origin"))
                    &&digest(d.receipt()).equals(digest(plan.get("direction"))));
            if(!"BUDGET_WAIT".equals(plan.get("state"))){
                var item=new LinkedHashMap<String,Object>();
                item.put("phase",Math.incrementExact(d.phase));item.put("next",RESTART);
                item.put("cohort",cohort.get("digest"));item.put("search",digest(plan));
                if("PROPOSED".equals(plan.get("state"))){
                    var verdict=row(stats.get(REVIEW));
                    check(verdict,c,build,gen);
                    require(digest(plan).equals(verdict.get("plan")));
                    item.put("review",digest(verdict));
                    var candidate=PolicySpecR27.parse((String)plan.get("formula"));
                    long w=rule(candidate.ast);
                    require(candidate.policyHash().equals(plan.get("child"))&&candidate.ast.op.equals(op)
                            &&Long.toString(w).equals(row(row(plan.get("bank")).get("champion")).get("program"))
                            &&d.seen.add(w));
                    if(Boolean.TRUE.equals(verdict.get("executed"))){
                        int index=ids.indexOf(plan.get("child"));
                        require(index>=0&&ids.lastIndexOf(plan.get("child"))==index&&states.get(index)!=null
                                &&"BORN".equals(verdict.get("admission")));
                        item.put("policy",plan.get("child"));item.put("formula",plan.get("formula"));
                        item.put("status",states.get(index));item.put("born",gen);
                        SelectorTransferR24.bind(stats,item,verdict);
                        var feedback=row(verdict.get("effects"));
                        item.put("transfer",Boolean.TRUE.equals(feedback.get("joint"))
                                &&Boolean.TRUE.equals(row(plan.get("bank")).get("confirmed")));
                        item.put("next",edit(w,feedback));
                        read(item,op,gen+1);
                    }
                }else require(!stats.containsKey(REVIEW));
                if(d.seen.size()>RETAIN)d.seen.remove(d.seen.iterator().next());
                item.put("seen",asText(d.seen));next.put(op,item);
            }
        }
        if(!next.containsKey(SLOT)&&!next.containsKey(TURN))return null;
        next.put("digest",digest(next));return next;
    }
    static void nominate(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        Object cursor=buildNext(stats,c,gen,build);if(cursor!=null)stats.put(NEXT,cursor);
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(stats.get(NEXT)==null)return null;
        var cursor=row(stats.get(NEXT));
        if(!c.data.datasetHash.equals(cursor.get("dataset"))||!build.equals(cursor.get("build"))
                ||!c.split.describe().equals(cursor.get("split")))return null;
        Object expected=buildNext(stats,c,gen-1,build);
        require(expected!=null&&digest(expected).equals(digest(cursor)));
        return expected;
    }
    private TripleLineageR24(){}
}
