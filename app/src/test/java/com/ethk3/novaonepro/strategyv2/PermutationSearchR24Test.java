package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PermutationSearchR24.*;

/** These are artificial falsification controls only. None are stored in a qualification ledger. */
@SuppressWarnings("unchecked")
public class PermutationSearchR24Test {
    @Test public void fourDistinctHypothesesTimesSixFunctionsAreCanonicalAcrossAllPairs(){
        Set<String> identities=new HashSet<>(),forms=new HashSet<>();
        for(int a=0;a<COUNT;a++)for(int f=0;f<TRANSFORMS.length;f++){
            String shape=null;
            for(int n=0;n<90;n++){
                int target=1+n%10,ref=reference(target,n);
                PolicySpecR27 p=policy(a,target,ref,f,n,1);
                assertNotEquals(target,ref);
                assertEquals(Collections.emptyList(),PolicyContractR30.violations(p));
                assertEquals(p.policyHash(),PolicySpecR27.parse(p.fullJson()).policyHash());
                assertEquals(p.policyHash(),policy(a,target,ref,f,n+100,9).policyHash());
                assertTrue(identities.add(p.policyHash()));
                String form=FormulaIdentityR341.structure(p);
                if(shape==null){assertTrue(form,forms.add(form));shape=form;}
                assertEquals(shape,form);
            }
        }
        assertEquals(2160,identities.size());
        assertEquals(24,forms.size());
    }

    private static Map<String,Object> asMap(Object x){return (Map<String,Object>)x;}
    private static Map<String,Object> first(Map<String,Object> x,String key){
        return asMap(((List<?>)x.get(key)).get(0));
    }
    private static PermutationSearchR24 reboot(PermutationSearchR24 p){
        String v=JsonR27.write(p.snapshot());
        PermutationSearchR24 copy=restore(JsonR27.parse(v));
        assertEquals(v,JsonR27.write(copy.snapshot()));return copy;
    }
    @Test public void realBirthGateReplayAndRankingCommitOneReceiptAcrossRestarts(){
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
        cfg.births=76;cfg.nullControl=false;
        R27BirthGateTest.Recorder sink=new R27BirthGateTest.Recorder();
        try(FeatureCacheR27 f=new FeatureCacheR27(BranchTrialR24Test.data(true))){
            EvolutionLoopR27 driver=new EvolutionLoopR27(cfg,f,sink,()->1L);
            try{
                driver.generation=1;
                driver.step();driver.step();
                assertEquals(3,driver.step);
                String root=(String)first(asMap(asMap(JsonR27.parse(driver.snapshot())).get(KEY)),"pending").get("plan");
                for(int phase=3;phase<=5;phase++){
                    String json=driver.snapshot();
                    driver.close();
                    driver=EvolutionLoopR27.restore(json,cfg,f,sink,()->1L);
                    driver.step();
                    assertEquals(phase+1,driver.step);
                }
                Map<String,Object> finalState=asMap(JsonR27.parse(driver.snapshot()));
                Map<String,Object> trial=first(asMap(asMap(finalState.get("genStats")).get(KEY)),"trials");
                assertEquals(root,trial.get("plan"));
                assertEquals(trial.toString(),"BORN",asMap(trial.get("observed")).get("state"));
                assertTrue(asMap(trial.get("observed")).containsKey("vsFrequency"));
                assertEquals("DEVELOPMENT_ONLY",trial.get("scope"));
                assertEquals(first(asMap(finalState.get(KEY)),"arms").get("prior"),trial.get("feedback"));
                assertTrue(((List<?>)asMap(finalState.get(KEY)).get("pending")).isEmpty());
                System.out.println("R24_SEARCH_ACTUAL_PIPELINE "+JsonR27.write(trial));
            }finally{driver.close();}
        }
    }

    @Test public void pairedResearchGrantExpiresOnRetirementMissingControlsOrInsufficientFunds(){
        for(int mode=0;mode<4;mode++){
            ReplayDatasetR27 data=BranchTrialR24Test.data(true);
            try(FeatureCacheR27 f=new FeatureCacheR27(data);
                EvalContextR27 c=new EvalContextR27(f,SplitR27.of(data,null),null)){
                PermutationSearchR24 schedule=new PermutationSearchR24();
                assertTrue(schedule.reserve(c,1,2,Collections.emptySet()).isEmpty());
                PolicySpecR27 p=schedule.reserve(c,1,8,Collections.emptySet()).get(0);
                EvolutionLoopR27.Pending trial=new EvolutionLoopR27.Pending();
                trial.spec=p;trial.state=mode==3?"REJECTED":"BORN";
                if("BORN".equals(trial.state))trial.trace=c.selectTrace(p,c.temperature(p));
                schedule=reboot(schedule);
                long cap=mode==2?50:1L<<30;
                CreationBudgetR31 budget=new CreationBudgetR31(11,cap,cap);
                List<EvolutionLoopR27.Pending> born=Collections.singletonList(trial);
                schedule.measure(c,1,born,budget,null);
                schedule=reboot(schedule);
                long paid=budget.spentThisGeneration();
                schedule.measure(c,1,born,budget,null);
                assertEquals(paid,budget.spentThisGeneration());
                assertEquals(mode<2,paid>0);
                EvolutionLoopR27.Member member=new EvolutionLoopR27.Member();member.spec=p;
                Map<String,Object> record=first(schedule.finish(born,mode==1?Collections.emptyList():Collections.singletonList(member)),"trials");
                assertEquals(record.toString(),mode==0,record.get("bonusEligible"));
                assertEquals(mode==0?TRANSFORMS[0]:TRANSFORMS[1],record.get("next"));
                assertNull(schedule.finish(born,Collections.emptyList()));
                schedule=reboot(schedule);
                List<PolicySpecR27> next=schedule.reserve(c,2,8,Collections.singleton(p.policyHash()));
                assertEquals(mode==0?2:1,next.size());
                assertEquals(ISLANDS[1],next.get(0).meta.idea);
                if(mode==0){
                    Map<String,Object> second=asMap(((List<?>)schedule.snapshot().get("pending")).get(1));
                    assertEquals(record.get("feedback"),second.get("predecessor"));
                }
                Map<String,Object> corrupt=schedule.snapshot();
                first(corrupt,"pending").put("anchor",9);
                assertThrows(IllegalStateException.class,()->restore(corrupt));
            }
        }
    }
    @Test public void splitAndIdentityFencesRefuseMismatchedAndShuffledEvidence(){
        ReplayDatasetR27 d=BranchTrialR24Test.data(false);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null);
            EvalContextR27 alt=new EvalContextR27(cache,c.split,d.draws.clone())){
            PermutationSearchR24 search=new PermutationSearchR24();
            assertTrue(search.reserve(alt,0,12,Collections.emptySet()).isEmpty());
            PolicySpecR27 known=policy(0,1,2,0,0,0);
            PolicySpecR27 next=search.reserve(c,0,12,Collections.singleton(known.policyHash())).get(0);
            assertNotEquals(known.policyHash(),next.policyHash());
            ReplayEvaluatorR27.Trace a=c.selectTrace(known,c.temperature(known)),b=c.selectTrace(next,c.temperature(next));
            assertThrows(IllegalArgumentException.class,()->new PolicyContrastR24(a,alt));
            assertThrows(IllegalArgumentException.class,()->new PolicyContrastR24.Pair(a,b,c));
            assertThrows(IllegalArgumentException.class,()->new PolicyContrastR24(
                    ReplayEvaluatorR27.run(known,cache,d.draws,1,c.split.trainFrom,c.split.trainTo),c));
            search.discardUnfinished();assertFalse(search.active());
            assertTrue(search.reserve(c,1,10,Collections.emptySet()).size()==1);
        }
    }
}
