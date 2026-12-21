package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionRepairR24.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.BUILD;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.budget;

/** A synthetic, explicitly losing time comparison paired with a real fit
 * of the fixture's program. No synthetic decision reaches production storage. */
public class ActionRepairR24Test {
    static final String ROLE=ActionSetR24.COVER;
    static Map<String,Object> rejection(EvalContextR27 c,boolean timed){
        var pool=ActionStudyR24Test.pair(c,PolicyAstR27.leaf("knn",2,5),1);
        var parents=new PolicySpecR27[]{pool.survivors.get(0).spec,pool.survivors.get(1).spec};
        var p=child(parents,1,ROLE,ActionSetR24Test.PATH);
        var pending=record(c,p);var rec=FormulaExecutionR24.measure(c,p,1,pending.trace);
        var stats=new LinkedHashMap<String,Object>();
        stats.put("birthBuildR24",BUILD);stats.put("birthPolicyHashes",Collections.singletonList(p.policyHash()));
        stats.put("datasetHash",c.data.datasetHash);
        var halving=new SuccessiveHalvingR27.Result();
        BirthCohortR24.record(stats,BUILD,1,c.split.selectSize(),Collections.singletonList(pending),halving);
        var plan=new LinkedHashMap<String,Object>();stats.put(KEY+ROLE,plan);
        plan.put("abi",ActionSetR24.ABI);plan.put("state","PROPOSED");plan.put("formal",false);plan.put("generation",1);
        plan.put("child",p.policyHash());plan.put("role",ROLE);plan.put("left",p.meta.parents.get(0));plan.put("right",p.meta.parents.get(1));
        var v=new LinkedHashMap<String,Object>();stats.put(PAIR+ROLE,v);v.put("state","NO_RELIABLE_GAIN");
        v.put("passed",false);v.put("formal",false);v.put("plan",ResearchSignalR24.hash(plan));
        v.put("execution",rec.proof);v.put("executable",p.fullJson());
        v.put("primary",parents[0].fullJson());v.put("secondary",parents[1].fullJson());
        var controls=new ArrayList<Object>();v.put("controls",controls);
        for(int j=0;j<2;j++){
            var arm=new LinkedHashMap<String,Object>();controls.add(arm);
            arm.put("arm",j==0?"LEFT":"RIGHT");arm.put("id",p.meta.parents.get(j));
            int rank=timed?2:-2;
            var x=new LinkedHashMap<String,Object>();
            x.put("won",rank>0?4:2);x.put("lost",rank>0?2:4);x.put("rankGain",rank);x.put("timeGain",-1.4);
            x.put("opened",3);x.put("held",5);x.put("openedHits",1);x.put("heldHits",3);arm.put("exchanges",x);
            var y=new LinkedHashMap<String,Object>();y.put("valid",100);
            y.put("meanUtilityDifference",(rank-1.4)/100);arm.put("paired",y);
        }
        for(var cut:CONTROLS)controls.add(Collections.singletonMap("arm",cut.name()));
        RuleStudyR24.nominate(stats,halving,c,1);return stats;
    }
    @Test public void onlyExecutedNegativeTimingEvidenceCanRequestRuleInduction(){
        var data=OrbitMemoryR24Test.planted(5000);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            assertNull(rejection(c,false).get(RuleStudyR24.NEXT));
            var stats=rejection(c,true);
            var ticket=read(stats,RuleStudyR24.NEXT);assertNotNull(ticket);
            assertEquals(BirthCohortR24.STOP,ticket.get("outcome"));assertNotNull(ticket.get(FAILURE));
            assertNull(RuleStudyR24.carry(stats,c,2,"different"));
            var bad=reopened(stats);read(bad,PAIR+ROLE).put("passed",true);
            assertThrows(IllegalStateException.class,()->RuleStudyR24.carry(bad,c,2,BUILD));
            var next=new LinkedHashMap<String,Object>();next.put(RuleStudyR24.PREVIOUS,RuleStudyR24.carry(reopened(stats),c,2,BUILD));
            var paid=budget();
            var proposal=RuleStudyR24.propose(c,2,paid,next);var plan=read(next,RuleStudyR24.KEY);
            assertEquals(plan.get("state").toString(),read(stats,PAIR+ROLE).get("execution"),plan.get("verifiedExecution"));
            if(proposal!=null){
                assertEquals(PolicySpecR27.Rule.CONDITIONAL,proposal.rule);
                assertEquals(ticket.get("original"),RuleStudyR24.admitted(reopened(next),proposal,c,2,paid).fullJson());
                assertFalse(MutationOpsR27.structural(proposal.meta.operator));
            }
            var forged=reopened(next);var prior=read(forged,RuleStudyR24.PREVIOUS);
            var event=read(prior,FAILURE);event.remove("seal");event.put("execution",StatsR27.sha256("other"));
            event.put("seal",ResearchSignalR24.hash(event));prior.remove("seal");prior.put("seal",ResearchSignalR24.hash(prior));
            assertThrows(IllegalStateException.class,()->RuleStudyR24.propose(c,2,budget(),forged));
        }
    }
    @Test public void repairedSelectorDoesNotInheritComparisonsOrBecomeANewFamily(){
        var data=OrbitMemoryR24Test.planted(5000);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var ticket=read(rejection(c,true),RuleStudyR24.NEXT);
            var p=PolicySpecR27.parse((String)ticket.get("original"));
            var meta=IdeaFamilyR27.meta("I13",RuleStudyR24.OP,2,2,"fixture",p.policyHash());
            var rule=new RuleProgramR24(RuleProgramR24.compare(RuleProgramR24.TEST,5,15,0),-2,-1);
            var candidate=p.withProgram(rule,.3,meta);var tr=record(c,candidate);
            assertFalse(FormulaIdentityR341.graphChangeR24(p,candidate));
            assertEquals(new FormulaMechanismR24(p).idea,new FormulaMechanismR24(candidate).idea);
            var tiny=new CreationBudgetR31(2,500,500);
            var deferred=panelForRule(c,ticket,candidate,tr.trace,tiny,false);
            assertEquals("BUDGET_WAIT",deferred.get("state"));assertEquals(false,deferred.get("passed"));
            var paid=budget();var actual=panelForRule(c,ticket,candidate,tr.trace,paid,false);
            assertEquals(11,((List<?>)actual.get("controls")).size());assertEquals(false,actual.get("passed"));
            assertEquals(3,((List<?>)actual.get("held")).size());assertEquals(false,actual.get("formal"));
            long before=paid.spentThisGeneration();
            var replay=panelForRule(c,ticket,candidate,tr.trace,paid,true);
            assertEquals(before,paid.spentThisGeneration());assertEquals(JsonR27.write(actual),JsonR27.write(replay));
            var insufficient=panelForRule(c,ticket,candidate,tr.trace,paid,true,1);
            assertEquals("BUDGET_WAIT",insufficient.get("state"));
            assertEquals(before,paid.spentThisGeneration());
            assertEquals(28,((List<?>)actual.get("operations")).size());
            verifyCost(reopened(actual));
            var wrong=reopened(actual);
            wrong.put("peakUnits",before);
            assertThrows(IllegalStateException.class,()->verifyCost(wrong));
            var splice=reopened(actual);
            Collections.swap((List<?>)splice.get("operations"),0,1);
            assertThrows(IllegalStateException.class,()->verifyCost(splice));
            var old=reopened(actual);old.remove("operations");old.remove("peakUnits");verifyCost(old);
        }
    }
}
