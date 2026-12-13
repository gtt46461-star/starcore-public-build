package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;

public final class MechanismR24Test {
    static PolicySpecR27 policy(Node n,boolean active){
        return new PolicySpecR27(n,1,active?PolicySpecR27.Rule.ALWAYS:PolicySpecR27.Rule.QUANTILE,0,.55,
                1,false,0,0,IdeaFamilyR27.meta("I09","HOST_CONTROL",1,5,"controlled"));
    }
    static ReplayDatasetR27 data(int gap){
        ReplayDatasetR27 original=ReplayDatasetR27.synthetic(4000,807,new int[0]);
        long start=TargetIssueResolver.sequenceOrdinalSU1("202611020001");
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int i=0;i<original.size();i++){
            long t=start+i+(i>=2500?gap:0);
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(t),t,original.draws[i]));
        }
        return ReplayDatasetR27.of(rows);
    }
    @Test public void independentCountersPartitionTheCalendarIncludingHoles(){
        for(int gap:new int[]{0,3}){
            ReplayDatasetR27 d=data(gap);
            PolicySpecR27 a=policy(leaf("trans1"),false),b=policy(leaf("knn",3,20),false);
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                ReplayEvaluatorR27.Trace x=FusionStudyR30R1.trace(a,c),y=FusionStudyR30R1.trace(b,c);
                Map<String,Object> row=FusionStudyR30R1.pair(a,b,c).json();
                int[] tally=new int[4];
                for(int i=c.split.selectFrom;i<c.split.selectTo;i++)
                    if(!x.skipped[i]&&!y.skipped[i])tally[(x.act[i]?0:2)+(y.act[i]?0:1)]++;
                int total=0,k=0;
                for(String name:Arrays.asList("bothAct","leftOnlyAct","rightOnlyAct","bothPass")){
                    assertTrue(name,tally[k]>0);assertEquals(name,tally[k],row.get(name));total+=tally[k++];
                }
                int observed=c.split.selectTo-c.split.selectFrom,unavailable=observed-total;
                assertEquals(observed,row.get("resultRows"));
                assertEquals((long)gap,row.get("absentResultIssues"));
                assertEquals(unavailable,row.get("unavailableForecastRows"));
                assertEquals(gap==0?0:4,unavailable);
                assertEquals((long)gap+unavailable,row.get("missingCalendarIssues"));
                assertEquals(total+(long)gap+unavailable,row.get("expectedCalendarIssues"));
                System.out.println("R12 ACTIONS "+Arrays.toString(tally)+" resultGaps="+gap+" unavailable="+unavailable);
                if(gap>0){
                    assertFalse((Boolean)row.get("complementaryResearchOnly"));
                    assertNull(FusionStudyR30R1.comparison(Arrays.asList(a,b),policy(op("add",a.ast,b.ast),true),c));
                }
            }
        }
    }
    static String allocate(Map<String,Map<String,Object>> frames,List<PolicySpecR27> pair){
        Map<String,String> runs=new TreeMap<>(),seals=new TreeMap<>();
        for(String view:frames.keySet()){
            String sum=StatsR27.sha256(JsonR27.write(frames.get(view)));
            String id=StatsR27.sha256(view+sum);runs.put(view,id);seals.put(id,sum);
        }
        MechanismStudyR24 study=MechanismStudyR24.join(frames,runs,seals,pair);
        IdeaFamilyR27.Context context=new IdeaFamilyR27.Context();context.maxDepth=6;context.generation=3;
        study.prepare(context,771);assertEquals(2,study.children.size());
        CreationBudgetR31 budget=new CreationBudgetR31(9,6000,200);
        Map<String,Integer> neutral=budget.allocate(3,Arrays.asList("I03","I09","I10"),null,
                Collections.singletonMap("I03",4),6,1,0,false);
        Map<String,Integer> applied=budget.reserveMechanisms(neutral,6,1,0,study.children.size());
        assertEquals(Integer.valueOf(3),applied.get("I09"));assertEquals(Integer.valueOf(2),applied.get("I03"));
        assertEquals(Integer.valueOf(1),applied.get("I10"));
        Map<String,Object> stats=new TreeMap<>();study.commission(neutral,applied,stats);
        return JsonR27.write(stats);
    }
    @Test public void frozenPriorEvidenceAndProbeAreInvariantToLaterLabelsAndFutureOpportunities(){
        List<PolicySpecR27> pair=Arrays.asList(policy(leaf("trans1"),true),policy(leaf("knn",3,20),true));
        Map<String,Map<String,Object>> frames=new TreeMap<>();
        ReplayDatasetR27 d=data(0);String before;
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            for(String v:Arrays.asList("R12","R08")){
                Map<String,Object> f=compute(v,c,pair,1);classifyFrameR335(f);frames.put(v,f);
            }
            before=allocate(frames,pair);
            for(int i=c.split.trainTo;i<d.size();i++){int old=d.draws[i][0];d.draws[i][0]=d.draws[i][5];d.draws[i][5]=old;}
        }
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            Map<String,Object> probe=compute("R08",c,pair,1);classifyFrameR335(probe);
            assertEquals(JsonR27.write(frames.put("R08",probe)),JsonR27.write(probe));
            assertEquals(before,allocate(frames,pair));
            Map<String,Object> changed=compute("R12",c,pair,1);classifyFrameR335(changed);
            assertNotEquals(JsonR27.write(frames.get("R12")),JsonR27.write(changed));
        }
    }
}
