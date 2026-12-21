package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.nio.file.*;
import static com.ethk3.novaonepro.strategyv2.BoundHistoryR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/**
 * Cold execution check on disjoint, already exposed development segments.
 * Regenerate all proposals from the preceding cohort before reading their
 * recorded scores. Reconcile the gate with the separate birth event stream.
 * Export only masked agreement with truth, indexed by row, for local replay.
 * Never invokes a promotion, confirmation, live store or accounting API.
 */
public final class MotionReplayR24 {
    static final String BUILD="HOST_UNBOUND";
    final Frame f;
    final EvalContextR27 c;
    final Map<String,Map<String,Object>> executions=new HashMap<>(),births=new HashMap<>();
    int offered,runs,replays;
    MotionReplayR24(Frame f,EvalContextR27 c,List<Map<String,Object>> events,List<Map<String,Object>> records){
        this.f=f;this.c=c;
        for(var e:events)if(number(e.get("frame"))==f.index)
            need(executions.put((String)e.get("hash"),e)==null);
        for(var b:records)if(number(b.get("frame"))==f.index)
            need(births.put((String)b.get("hash"),b)==null);
        need(executions.keySet().equals(births.keySet())&&c.split.selectTo<=c.split.holdoutFrom);
    }
    static void same(Object actual,Object original){
        if(!JsonR27.write(actual).equals(JsonR27.write(original)))
            throw new IllegalStateException("R24_REOPEN_DIFF "+digest(actual)+" "+digest(original));
    }
    void verifyIssued(Pending p,int gen){
        var s=p.spec;
        var id=s.policyHash();var b=births.get(id);var e=executions.get(id);
        var fresh=FormulaExecutionR24.evaluate(c,s);p.trace=fresh.trace;
        need(fresh.tau==1&&p.tau==fresh.tau&&p.trace.temperature==fresh.tau);
        var record=FormulaExecutionR24.measure(c,s,gen,p.trace);
        need(record!=null&&record.policy.equals(id)&&b!=null&&e!=null);
        need(s.canonical().equals(e.get("formula"))&&s.meta.operator.equals(b.get("operator"))
                &&record.proof.equals(b.get("proof"))&&gen==number(b.get("generation"))
                &&record.fit==number(b.get("fit"))&&record.changed==number(b.get("updates"))
                &&record.scored==number(b.get("scored"))&&record.hits==number(b.get("hits"))
                &&record.acts==number(b.get("actions"))&&number(e.get("arm"))==gen
                &&s.position==number(e.get("position"))&&Double.valueOf((String)e.get("temperature"))==fresh.tau);
        var proof=new StringBuilder();var tape=new StringBuilder();var scores=new StringBuilder();
        for(int i=c.split.selectFrom;i<c.split.selectTo;i++){
            int mask=0;char t='x',h='x';
            if(!p.trace.skipped[i]){
                for(int j=0;j<3;j++)mask|=1<<p.trace.k3[i*3+j];
                need(Integer.bitCount(mask)==3&&mask<1024);
                h=p.trace.hit[i]==1?'1':'0';t=p.trace.act[i]?h:'-';
            }
            tape.append(t);scores.append(h);
            proof.append(f.d.ordinals[i]).append('/').append(mask).append('/').append(t).append(',');
        }
        need(StatsR27.sha256(proof.toString()).equals(e.get("proof"))&&scores.toString().equals(b.get("scoreAllR24"))
                &&tape.toString().equals(e.get("tape")));
        runs++;
    }
    // A/B are held misses/hits. 0/1 are issued misses/hits. Upper/lower
    // case in the separate mask represents a changed/unchanged triple.
    Map<String,Object> observe(Trace full,Trace t){
        var tape=new StringBuilder();var changed=new StringBuilder();
        double log=0,brier=0;int valid=0;
        for(int i=c.split.selectFrom;i<c.split.selectTo;i++){
            char v='x';
            if(!t.skipped[i]){
                int mask=0;for(int j=0;j<3;j++)mask|=1<<t.k3[i*3+j];
                int hit=mask>>(f.d.draws[i][t.position-1]-1)&1;
                need(f.d.causal.label(i)&&hit==t.hit[i]&&Integer.bitCount(mask)==3&&mask<1024);
                v=(char)((t.act[i]?'0':'A')+hit);
                log-=StrictMath.log(Math.max(1e-12,t.pActual[i]));
                double err=t.pHit[i]-hit;brier+=err*err;
                valid++;
            }
            tape.append(v);changed.append(t.skipped[i]||full.skipped[i]?'x':Arrays.equals(t.k3,i*3,i*3+3,full.k3,i*3,i*3+3)?'n':'Y');
        }
        var result=new LinkedHashMap<String,Object>();
        result.put("tape",tape.toString());result.put("rank",changed.toString());
        result.put("log",valid==0?null:log/valid);result.put("brier",valid==0?null:brier/valid);return result;
    }
    Map<String,Object> experiments(Map<String,Object> stats,Pending p,boolean remap){
        var s=p.spec;int to=c.split.selectTo;
        var verdict=row(stats.get(remap?REVIEW:FlowStudyR24.PAIR+s.ast.op));
        var result=new LinkedHashMap<String,Object>();
        result.put("review",digest(verdict));result.put("id",s.policyHash());
        if(!verdict.containsKey("controls"))return result;
        var parent=remap?null:FlowStudyR24.bound(stats,c,s);
        var full=remap?RemapStudyR24.cut(c,s,to,RemapPolicyR24.Cut.FULL,null)
                :FlowStudyR24.cut(c,s,parent,to,FlowPolicyR24.Cut.FULL,null);
        var cuts=new LinkedHashMap<String,Object>();
        cuts.put("FULL",observe(full,full));
        if(remap){
            for(var arm:RemapStudyR24.ARMS)
                cuts.put(arm.name(),observe(full,RemapStudyR24.cut(c,s,to,arm,null)));
        }else{
            for(var arm:FlowStudyR24.ARMS)
                cuts.put(arm.name(),observe(full,FlowStudyR24.cut(c,s,parent,to,arm,null)));
        }
        replays+=cuts.size();
        result.put("masks",cuts);return result;
    }
    Map<String,Object> circuit(Map<String,Object> stats,Pending p,int gen){
        var s=p.spec;int to=c.split.selectTo;
        var verdict=row(stats.get(CircuitLineageR24.REVIEW));
        var result=new LinkedHashMap<String,Object>();
        result.put("review",digest(verdict));result.put("id",s.policyHash());
        if(!verdict.containsKey("controls"))return result;
        var direction=new CircuitLineageR24.Direction(CircuitLineageR24.origin(stats,c,gen,BUILD),s.ast.op,gen);
        var original=CircuitPolicyR24.Cut.FULL;
        var full=CircuitStudyR24.cut(c,s,to,original,null);
        var cuts=new LinkedHashMap<String,Object>();
        cuts.put("FULL",observe(full,full));
        for(var mode:CircuitStudyR24.ARMS){
            if(mode==CircuitPolicyR24.Cut.SWAP_LOSS&&RelationCircuitR24.SWAP.equals(s.ast.op)
                    ||mode==CircuitPolicyR24.Cut.ROTATION_LOSS&&RelationCircuitR24.CYCLE.equals(s.ast.op))continue;
            cuts.put(mode.name(),observe(full,CircuitStudyR24.cut(c,s,to,mode,null)));
        }
        if(s.program!=null)cuts.put("REFERENCE_CLOCK",observe(full,
                CircuitStudyR24.cut(c,CircuitSelectorR24.mass(s),to,original,null)));
        if(direction.parent!=null){
            var before=direction.parent;
            var matched=CircuitControlsR24.matched(before,s);
            need(matched.position==s.position&&before.policyHash().equals(verdict.get("previousPolicy"))
                    &&matched.policyHash().equals(verdict.get("pairedPolicy")));
            var previous=CircuitStudyR24.cut(c,before,to,original,null);
            result.put("previous",observe(previous,previous));replays++;
            cuts.put("PARENT_AT_SAME_TARGET",observe(full,CircuitStudyR24.cut(c,matched,to,original,null)));
        }
        replays+=cuts.size();
        result.put("masks",cuts);return result;
    }
    void generation(Map<String,Object> m,Map<String,Object> prev,int gen){
        need(gen<20&&gen==number(m.get("generation"))&&BUILD.equals(m.get("birthBuildR24"))
                &&f.d.datasetHash.equals(m.get("datasetHash"))&&number(m.get("holdoutAccesses"))==0);
        var fresh=new LinkedHashMap<String,Object>();
        var paid=new CreationBudgetR31(27,1L<<40,1L<<32);
        var programs=new LinkedHashMap<String,PolicySpecR27>();
        if(prev!=null){
            Object a=MotionLineageR24.carry(prev,c,gen,BUILD),b=EpisodeStudyR24.carry(prev,c,gen,BUILD);
            var circuit=CircuitLineageR24.carry(prev,c,gen,BUILD);
            if(circuit!=null)fresh.put(CircuitLineageR24.PREVIOUS,circuit);
            if(a!=null)fresh.put(PREVIOUS,a);
            if(b!=null)fresh.put(FlowStudyR24.PREVIOUS,b);
        }
        same(fresh.get(PREVIOUS),m.get(PREVIOUS));
        same(fresh.get(FlowStudyR24.PREVIOUS),m.get(FlowStudyR24.PREVIOUS));
        same(fresh.get(CircuitLineageR24.PREVIOUS),m.get(CircuitLineageR24.PREVIOUS));
        int depth=BirthGateR27.MAX_DEPTH;
        int free=-1;
        if(m.containsKey("momentSlotsR24")){
            List<?> slots=(List<?>)m.get("momentSlotsR24");
            free=number(slots.get(0))-number(slots.get(1));need(free>=0);
        }
        if(fresh.containsKey(FlowStudyR24.PREVIOUS)&&free!=0){
            var slots=(List<?>)m.get(FlowStudyR24.SLOTS);
            need(number(slots.get(0))>0&&(free<0||number(slots.get(0))==free));
            free=number(slots.get(0));
            for(int k=0;k<FlowStudyR24.LAWS.size()&&free>0;k++){
                String law=FlowStudyR24.LAWS.get((gen+k)%FlowStudyR24.LAWS.size());
                var s=FlowStudyR24.propose(c,gen,depth,law,paid,fresh);
                if(s!=null){need(programs.put(s.fullJson(),s)==null);free--;}
            }
            same(Arrays.asList(free+programs.size(),programs.size()),slots);
        }else need(!m.containsKey(FlowStudyR24.SLOTS));
        if(free!=0){
            var slots=(List<?>)m.get(SLOTS);
            need(number(slots.get(0))>0&&(free<0||number(slots.get(0))==free));
            var s=RemapStudyR24.propose(c,gen,depth,paid,fresh,BUILD);
            same(Arrays.asList(number(slots.get(0)),s==null?0:1),slots);
            if(s!=null)need(programs.put(s.fullJson(),s)==null);
            free=number(slots.get(0))-(s==null?0:1);
        }else need(!m.containsKey(SLOTS));
        if(free>0){
            var s=CircuitStudyR24.propose(c,gen,depth,paid,fresh,BUILD);
            same(Arrays.asList(free,s==null?0:1),m.get(CircuitLineageR24.SLOTS));
            if(s!=null)need(programs.put(s.fullJson(),s)==null);
        }else need(!m.containsKey(CircuitLineageR24.SLOTS));
        same(fresh.get(CircuitLineageR24.PLAN),m.get(CircuitLineageR24.PLAN));
        same(fresh.get(PLAN),m.get(PLAN));
        for(String op:FlowStudyR24.LAWS)same(fresh.get(FlowStudyR24.KEY+op),m.get(FlowStudyR24.KEY+op));
        var pending=new ArrayList<Pending>();
        var ids=(List<?>)m.get("birthPolicyHashes");
        for(Object item:(List<?>)m.get("motionGateR24")){
            List<?> fields=(List<?>)item;
            var p=new Pending();
            p.spec=programs.remove(fields.get(0));
            need(fields.size()==4&&p.spec!=null&&p.spec.meta.generation==gen);
            p.state=(String)fields.get(1);p.reason=(String)fields.get(2);
            if(fields.get(3)!=null)p.tau=((Number)fields.get(3)).doubleValue();
            if("BORN".equals(p.state)){
                need(ids.contains(p.spec.policyHash()));
                verifyIssued(p,gen);
            }else need(!ids.contains(p.spec.policyHash()));
            pending.add(p);offered++;
        }
        need(programs.isEmpty());
        FlowStudyR24.measure(fresh,pending,c);
        RemapStudyR24.measure(fresh,pending,c,BUILD);
        for(String op:FlowStudyR24.LAWS)same(fresh.get(FlowStudyR24.PAIR+op),m.get(FlowStudyR24.PAIR+op));
        same(fresh.get(REVIEW),m.get(REVIEW));
        CircuitStudyR24.measure(fresh,pending,c,BUILD);
        same(fresh.get(CircuitLineageR24.REVIEW),m.get(CircuitLineageR24.REVIEW));
        for(String key:new String[]{"birthBuildR24","birthPolicyHashes",BirthCohortR24.KEY})fresh.put(key,m.get(key));
        MotionLineageR24.nominate(fresh,c,gen,BUILD);
        same(fresh.get(NEXT),m.get(NEXT));
        CircuitLineageR24.nominate(fresh,c,gen,BUILD);
        same(fresh.get(CircuitLineageR24.NEXT),m.get(CircuitLineageR24.NEXT));
        var out=new LinkedHashMap<String,Object>();var tests=new LinkedHashMap<String,Object>();
        out.put("frame",f.index);out.put("generation",gen);out.put("source",digest(m));
        out.put("rows",c.split.selectSize());out.put("origin",digest(fresh.get(PREVIOUS)));
        out.put("next",digest(fresh.get(NEXT)));
        out.put("circuitSource",digest(fresh.get(CircuitLineageR24.PREVIOUS)));
        out.put("circuitNext",digest(fresh.get(CircuitLineageR24.NEXT)));
        var known=new StringBuilder();
        for(int t=c.split.selectFrom;t<c.split.selectTo;t++)
            known.append(RankRepairR24.known(c.data,t,c.split.selectTo)?'1':'0');
        out.put("known",known.toString());
        var breaks=new StringBuilder();
        for(int t=c.split.selectFrom;t<c.split.selectTo;t++)breaks.append(f.d.causal.reset(t)?'1':'0');
        out.put("reset",breaks.toString());
        for(Pending p:pending)
            need(tests.put(p.spec.ast.op,CircuitStudyR24.tracks(p.spec)?circuit(fresh,p,gen):
                    experiments(fresh,p,RemapStudyR24.tracks(p.spec)))==null);
        out.put("experiments",tests);out.put("formal",false);out.put("independent",false);
        System.out.println(JsonR27.write(out));
    }
    @SuppressWarnings("unchecked")
    static List<Map<String,Object>> load(String path,String key,String wanted)throws Exception{
        var rows=new ArrayList<Map<String,Object>>();
        try(var in=Files.newBufferedReader(Path.of(path))){
            String line;
            while((line=in.readLine())!=null){
                var m=(Map<String,Object>)JsonR27.parse(line);
                if(wanted.equals(m.get(key)))rows.add(m);
            }
        }
        return rows;
    }
    public static void main(String[] args)throws Exception{
        var frames=frames();var steps=load(args[0],"kind","generation");
        var events=load(args[1],"part","DEVELOP");
        var records=load(args[0],"kind","birth");
        int total=0,observed=0;
        for(Frame f:frames)try(var cache=new FeatureCacheR27(f.d);var ctx=new EvalContextR27(cache,f.s,null)){
            var reader=new MotionReplayR24(f,ctx,events,records);
            int g=0;Map<String,Object> previous=null;
            for(var step:steps)if(number(step.get("frame"))==f.index){
                reader.generation(step,previous,g++);previous=step;total++;
            }
            observed+=reader.executions.size();
            if(g==0)continue;
            var m=new LinkedHashMap<String,Object>();
            m.put("frame",f.index);m.put("generations",g);m.put("planned",reader.offered);
            m.put("executed",reader.runs);m.put("cold",reader.replays);
            m.put("holdoutAccesses",0);m.put("formal",false);m.put("independent",false);
            System.err.println(JsonR27.write(m));
        }
        need(total==steps.size()&&total>0&&observed==events.size()&&observed==records.size());
    }
}
