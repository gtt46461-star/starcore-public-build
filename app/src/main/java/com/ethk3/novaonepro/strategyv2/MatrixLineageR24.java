package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.row;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.number;

/** A generation can send a syntax tree, the position of a weak operand
 * and a previous candidate identity to a later generation. It cannot
 * pass a fitted weight, score, action, qualification or control result
 * off as the new child's. An empty or failed induction rotates its
 * search direction, it does not erase the last useful donor. */
final class MatrixLineageR24 {
    static final String PREVIOUS="matrixOriginR24",NEXT="matrixNextR24",SLOTS="matrixSlotsR24",
            PLAN="matrixPlansR24",REVIEW="matrixReviewsR24",OLD_ABI="R24_MATRIX_PROGRAM_1",
            CONTEXT_ABI="R24_MATRIX_PROGRAM_2",PRODUCT_ABI="R24_MATRIX_PROGRAM_3",EXCHANGE_ABI="R24_MATRIX_PROGRAM_4",
            FRAGMENT_ABI="R24_MATRIX_PROGRAM_5",TIMING_ABI="R24_MATRIX_PROGRAM_6",ABI="R24_MATRIX_PROGRAM_7";
    static Map<String,Object> header(EvalContextR27 c,String build,int gen){
        var m=MotionLineageR24.header(c,build,gen);m.put("version",ABI);return m;
    }
    static boolean research(Map<?,?> m){
        return ABI.equals(m.get("version"))&&Boolean.FALSE.equals(m.get("formal"))
                &&Boolean.FALSE.equals(m.get("independent"));
    }
    static void check(Map<?,?> m,EvalContextR27 c,String build,int g){
        require(research(m)&&number(m.get("generation"))==g&&build.equals(m.get("build"))
                &&c.data.datasetHash.equals(m.get("dataset"))&&c.split.describe().equals(m.get("split")));
    }
    static Map<?,?> origin(Map<String,Object> stats,EvalContextR27 c,String build,int gen){
        if(stats.get(PREVIOUS)==null)return Collections.emptyMap();
        var m=row(stats.get(PREVIOUS));check(m,c,build,gen-1);
        var open=new LinkedHashMap<>(m);Object old=open.remove("digest");
        require(gen>0&&digest(open).equals(old));
        return m;
    }
    static PolicySpecR27 read(Map<?,?> m,int gen){
        if(m==null||m.get("formula")==null)return null;
        var spec=PolicySpecR27.parse((String)m.get("formula"));
        require(MatrixStudyR24.tracks(spec)&&spec.fullJson().equals(m.get("formula"))
                &&spec.policyHash().equals(m.get("policy"))&&valid(spec.ast)
                &&spec.meta.generation==number(m.get("born"))&&spec.meta.generation<gen
                &&spec.ast.op.equals(m.get("law"))&&spec.temperature==1.&&!spec.fitTemperature
                &&spec.lr==0.&&spec.forget==0.&&BirthGateR27.candidateContract(spec).ok);
        return spec;
    }
    static String identity(int index,int gen){
        require(index>=0&&gen>=0);
        return LAWS.get((int)((index+(long)gen)%LAWS.size()))+"_"+(index/LAWS.size());
    }
    // If the queue grants a single opening every third generation,
    // cycling by generation alone would never reach the other two laws.
    // For each batch of three, order by completed searches, breaking
    // ties by the historical phase. A wait never increments the count.
    static String scheduled(Map<?,?> records,int index,int gen){
        require(index>=0&&gen>=0);
        int base=index-index%LAWS.size();
        var candidates=new ArrayList<String>();
        var counts=new HashMap<String,Integer>();
        for(int k=0;k<LAWS.size();k++){
            String id=identity(Math.addExact(base,k),gen);
            int round=records.containsKey(id)?number(row(records.get(id)).get("round")):0;
            require(round>=0&&round<=gen);
            candidates.add(id);counts.put(id,round);
        }
        candidates.sort(Comparator.comparingInt(counts::get));
        return candidates.get(index%LAWS.size());
    }
    static final class Direction {
        final String lane,law;
        final int weak,phase,round,signal,interaction;
        final PolicySpecR27 parent,donor;
        final Object source,question;
        final Set<String> exclude=new TreeSet<>();
        Direction(Map<?,?> memory,int index,int gen){
            var records=entries(memory);
            lane=scheduled(records,index,gen);source=memory.get("digest");
            law=lane.substring(0,lane.lastIndexOf('_'));
            var own=records.containsKey(lane)?row(records.get(lane)):null;
            round=own==null?0:number(own.get("round"));
            phase=Math.addExact(round,Math.multiplyExact(17,index/LAWS.size()));
            parent=read(own,gen);
            question=SelectorTransferR24.question(own,parent);
            weak=parent==null?-1:number(own.get("weak"));
            signal=parent==null?-1:number(own.get("contextField"));
            require(signal>=-1&&signal<MatrixContextR24.FIELDS);
            interaction=parent==null?-1:number(own.get("interaction"));
            require(interaction>=-1&&interaction<MatrixAttributionR24.COUNT);
            if(parent!=null)require(parent.ast.op.equals(law)&&weak>=-1&&weak<parent.ast.size()-2);
            var others=new ArrayList<PolicySpecR27>();
            for(var e:records.entrySet()){
                var entry=row(e.getValue());var s=read(entry,gen);
                if(entry.get("attempted")!=null)exclude.add((String)entry.get("attempted"));
                if(s==null)continue;
                exclude.add(s.ast.toString());
                if(!s.ast.op.equals(law)&&Boolean.TRUE.equals(entry.get("transfer")))others.add(s);
            }
            others.sort(Comparator.comparing(PolicySpecR27::policyHash));
            donor=others.isEmpty()?null:others.get(phase%others.size());
        }
        Map<String,Object> record(){
            var m=new LinkedHashMap<String,Object>();
            m.put("lane",lane);m.put("law",law);m.put("weak",weak);m.put("round",round);
            m.put("parent",parent==null?null:parent.policyHash());
            if(question!=null)m.put(SelectorTransferR24.KEY,question);
            m.put("donor",donor==null?null:donor.policyHash());
            m.put("contextField",signal);m.put("interaction",interaction);
            m.put("excluded",digest(new ArrayList<>(exclude)));m.put("origin",source);
            return m;
        }
        List<PolicySpecR27> bind(PolicySpecR27 s){
            var list=new ArrayList<PolicySpecR27>();
            for(var h:s.meta.parents){
                var p=parent!=null&&h.equals(parent.policyHash())?parent:donor;
                require(p!=null&&h.equals(p.policyHash())&&!list.contains(p));
                list.add(p);
            }
            return list;
        }
    }
    private static Map<?,?> entries(Map<?,?> memory){
        return memory.isEmpty()?Collections.emptyMap():row(memory.get("directions"));
    }
    static List<?> plans(Map<String,Object> stats){
        return stats.containsKey(PLAN)?(List<?>)stats.get(PLAN):Collections.emptyList();
    }
    static Map<?,?> plan(Map<String,Object> stats,int index){
        var list=plans(stats);require(index>=0&&index<list.size());
        var m=row(list.get(index));require(number(m.get("index"))==index);
        return m;
    }
    static Map<?,?> verifiedCohort(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        var cohort=row(stats.get(BirthCohortR24.KEY));
        var ids=(List<?>)stats.get("birthPolicyHashes");
        var states=(List<?>)cohort.get("outcomes");
        require(build.equals(stats.get("birthBuildR24"))&&build.equals(cohort.get("build"))
                &&gen==number(cohort.get("generation"))&&c.data.datasetHash.equals(cohort.get("dataset"))
                &&SplitR27.SELECT.equals(cohort.get("role"))&&c.split.selectSize()==number(cohort.get("rows"))
                &&ids.size()==states.size()&&BirthCohortR24.digest(ids,cohort).equals(cohort.get("digest")));
        return cohort;
    }
    private static Object buildNext(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        if(!stats.containsKey(PREVIOUS)&&!stats.containsKey(PLAN))return null;
        if(stats.get(BirthCohortR24.KEY)==null)return null;
        var cohort=verifiedCohort(stats,c,gen,build);
        var ids=(List<?>)stats.get("birthPolicyHashes");
        var outcomes=(List<?>)cohort.get("outcomes");
        var memory=origin(stats,c,build,gen);
        var lanes=new TreeMap<String,Object>();
        for(var e:entries(memory).entrySet()){
            var m=row(e.getValue());read(m,gen);lanes.put((String)e.getKey(),m);
        }
        var next=header(c,build,gen);
        next.put("cohort",cohort.get("digest"));next.put("origin",memory.get("digest"));
        int seen=0;
        for(int i=0;i<plans(stats).size();i++){
            var p=plan(stats,i);
            check(p,c,build,gen);
            var dir=new Direction(memory,i,gen);
            require(digest(dir.record()).equals(digest(p.get("origin"))));
            if("BUDGET_WAIT".equals(p.get("state")))continue;
            var item=new LinkedHashMap<String,Object>();
            if(lanes.containsKey(dir.lane)){
                for(var e:row(lanes.get(dir.lane)).entrySet())item.put((String)e.getKey(),e.getValue());
            }
            item.put("law",dir.law);item.put("round",Math.incrementExact(dir.round));
            item.put("search",digest(p));item.put("latest",p.get("state"));
            var bank=row(p.get("bank"));
            if(bank.get("selected")!=null)item.put("attempted",row(bank.get("selected")).get("program"));
            if("PROPOSED".equals(p.get("state"))){
                seen++;
                var result=row(row(stats.get(REVIEW)).get(Integer.toString(i)));check(result,c,build,gen);
                require(digest(p).equals(result.get("plan")));
                item.put("latest",result.get("state"));
                if(Boolean.TRUE.equals(result.get("executed"))){
                    int id=ids.indexOf(p.get("child"));
                    require(id!=-1&&ids.lastIndexOf(p.get("child"))==id&&outcomes.get(id)!=null
                            &&"BORN".equals(result.get("admission")));
                    item.put("policy",p.get("child"));item.put("formula",p.get("formula"));item.put("born",gen);
                    item.put("status",outcomes.get(id));item.put("cohort",cohort.get("digest"));
                    SelectorTransferR24.bind(stats,item,result);
                    item.put("evidence",digest(result));item.put("weak",result.get("weak"));
                    var tail=row(p.get("tail"));require(number(tail.get("to"))==c.split.trainTo);
                    item.put("contextField",MatrixContextR24.read(tail.get("lesson"),c.split.trainTo));
                    int split=c.split.trainTo-Math.min(512,c.split.trainSize()/4);
                    require(number(tail.get("from"))==split&&number(p.get("stop"))==split);
                    item.put("interaction",MatrixAttributionR24.read(tail.get("interaction"),split,c.split.trainTo));
                    item.put("transfer",Boolean.TRUE.equals(result.get("transfer"))&&Boolean.TRUE.equals(bank.get("confirmed")));
                    var s=read(item,gen+1);require(s!=null&&s.ast.toString().equals(item.get("attempted")));
                    dir.bind(s);
                }
            }
            lanes.put(dir.lane,item);
        }
        require(seen==(stats.get(REVIEW)==null?0:row(stats.get(REVIEW)).size()));
        if(lanes.isEmpty())return null;
        next.put("directions",lanes);next.put("digest",digest(next));return next;
    }
    static void nominate(Map<String,Object> stats,EvalContextR27 c,int gen,String build){
        Object n=buildNext(stats,c,gen,build);if(n!=null)stats.put(NEXT,n);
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
    private MatrixLineageR24(){}
}
