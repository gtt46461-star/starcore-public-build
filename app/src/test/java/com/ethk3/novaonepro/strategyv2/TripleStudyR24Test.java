package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TripleLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.record;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.budget;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.BUILD;
import static com.ethk3.novaonepro.strategyv2.TripleStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;

@SuppressWarnings("unchecked")
public final class TripleStudyR24Test {
    static ReplayDatasetR27 data(){return TripleSearchR24Test.overlap(1470,6702);}
    static void bind(Map<String,Object> stats,EvalContextR27 c,EvolutionLoopR27.Pending p,int g){
        stats.put("birthPolicyHashes",Collections.singletonList(p.spec.policyHash()));
        stats.put("birthBuildR24",BUILD);stats.put("datasetHash",c.data.datasetHash);
        BirthCohortR24.record(stats,BUILD,g,c.split.selectSize(),Collections.singletonList(p),new SuccessiveHalvingR27.Result());
        nominate(stats,c,g,BUILD);
    }
    @Test public void directionalSearchResultAndEffectsBelongToTheSameObservedCohort(){
        var d=data();
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var small=new CreationBudgetR31(0,120,100);
            var rejected=new LinkedHashMap<String,Object>();
            assertNull(propose(c,0,6,small,rejected,BUILD));
            assertEquals("BUDGET_WAIT",read(rejected,PLAN).get("state"));assertEquals(0,small.spentThisGeneration());
            Map<String,Object> last=null;
            Map<String,Set<Long>> history=new HashMap<>();
            Map<String,String> actions=new HashMap<>();
            Map<String,String> parents=new HashMap<>();
            for(int g=0;g<4;g++){
                var b=budget();var stats=new LinkedHashMap<String,Object>();
                if(last!=null){
                    assertNull(carry(last,c,g,"NOT_THIS_BUILD"));
                    stats.put(PREVIOUS,carry(last,c,g,BUILD));assertNotNull(stats.get(PREVIOUS));
                }
                var s=propose(c,g,6,b,stats,BUILD);var plan=read(stats,PLAN);
                String role=law(g);assertNotNull(String.valueOf(plan.get("state")),s);
                assertEquals(role,s.ast.op);assertEquals("PROPOSED",plan.get("state"));
                assertTrue(history.computeIfAbsent(role,key->new HashSet<>()).add(rule(s.ast)));
                assertTrue(valid(rule(s.ast)));
                var how=read(plan,"direction");
                assertEquals(actions.getOrDefault(role,RESTART),how.get("edit"));
                assertEquals(parents.get(role),how.get("parent"));
                long spent=b.spentThisGeneration();
                assertEquals(spent,((Number)plan.get("cost")).longValue());
                assertTrue(admitted(reopened(stats),s,c,g,6,b,BUILD));assertEquals(spent,b.spentThisGeneration());
                if(g==0){
                    assertFalse(admitted(stats,s,c,g,6,small,BUILD));
                    var tampered=reopened(stats);read(read(tampered,PLAN),"bank").put("paths",0);
                    assertFalse(admitted(tampered,s,c,g,6,b,BUILD));
                    var fake=s.withSelector(s.position,s.rule,0,.4,s.meta);
                    assertFalse(admitted(stats,fake,c,g,6,b,BUILD));
                    assertFalse(inherited(fake,Collections.emptyMap()));
                    var descendant=new PolicySpecR27(ast(TURN,rule(s.ast)),s.position,PolicySpecR27.Rule.SCORE_QUANTILE,0,.3,1.,false,0.,0.,
                            IdeaFamilyR27.meta("I05","MUTATION",1,7,"hand edited",s.policyHash()));
                    assertFalse(inherited(descendant,Collections.singletonMap(s.policyHash(),s)));
                }
                var p=record(c,s);
                measure(stats,Collections.singletonList(p),c,BUILD);
                var report=read(stats,REVIEW);
                assertEquals(true,report.get("executed"));assertEquals(false,report.get("formal"));
                assertEquals(g<2?null:parents.get(role),report.get("previousPolicy"));
                long w=rule(s.ast);
                int controls=ARMS.size()
                        +(g<2?0:1)+(s.program==null?0:1)
                        +(report.containsKey("otherMatched")&&!s.policyHash().equals(report.get("otherMatched"))?1:0);
                var display=new StringBuilder();
                TripleReceiptR24.append(display,reopened(stats),g,c.data.datasetHash);
                assertTrue(display.toString(),display.toString().contains("历史补训"));
                var modified=reopened(stats);
                read(read(modified,REVIEW),"process").put("history",Arrays.asList(0,1,2,3));
                int which=g;
                assertThrows(RuntimeException.class,()->TripleReceiptR24.append(new StringBuilder(),modified,which,c.data.datasetHash));
                System.out.println("PROBE SYNTHETIC_TRIPLE_LOOP "+g+" "+s.position+" "+s.ast+" "+read(report,"result").get("hits")+
                        "/"+read(report,"result").get("actions")+" "+report.get("state")+" "+read(plan,"bank").get("confirmed"));
                assertEquals(controls,((List<?>)report.get("controls")).size());
                if(g==0){
                    assertEquals(report.get("passed"),inspect(reopened(stats),p,c,g,6,b,BUILD)==null);
                    var fake=reopened(stats);
                    read(read(fake,REVIEW),"process").put("receipts",Collections.emptyList());
                    assertThrows(IllegalArgumentException.class,()->inspect(fake,p,c,0,6,b,BUILD));
                }
                bind(stats,c,p,g);
                var item=read(read(stats,NEXT),role);
                assertEquals(BirthCohortR24.STOP,item.get("status"));
                assertEquals(s.fullJson(),item.get("formula"));
                actions.put(role,(String)item.get("next"));parents.put(role,s.policyHash());
                var tampered=reopened(stats);
                var cursor=read(tampered,NEXT);
                read(cursor,role).put("phase",909);
                cursor.remove("digest");cursor.put("digest",digest(cursor));
                int next=g+1;
                assertThrows(IllegalArgumentException.class,()->carry(tampered,c,next,BUILD));
                var forged=reopened(stats);read(forged,BirthCohortR24.KEY).put("outcomes",List.of("SURVIVED"));
                assertThrows(IllegalArgumentException.class,()->carry(forged,c,next,BUILD));
                last=reopened(stats);
            }
        }
    }
    @Test public void changingPositionAndChangingPredicateAreNotAMatrixEffect(){
        var meta=IdeaFamilyR27.meta("I05","UNIT",1,3,"matched target");
        var p=new PolicySpecR27(ast(SLOT,code()),3,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,meta);
        var s=new PolicySpecR27(ast(SLOT,rewire(code(),0)),7,p.rule,0,.30,1,false,0,0,meta);
        var logic=new RuleProgramR24(new int[]{RuleProgramR24.compare(RuleProgramR24.TEST,0,8,0),-1,-2});
        var next=s.withProgram(logic,.39,meta);
        var matched=aligned(next,rule(p.ast));
        assertEquals(matched.ast,p.ast);assertEquals(matched.program.toString(),logic.toString());
        assertEquals(7,matched.position);assertEquals(next.rate,matched.rate,0.);
        assertEquals(3,p.position);assertNull(p.program);
        assertEquals(EXTEND,edit(code(),Map.of("rewire",3,"joint",true)));
        assertEquals(RESTART,edit(code(),Map.of("rewire",3,"joint",false)));
        for(int i=0;i<3;i++){
            assertNotEquals(topology(code()),topology(rewire(code(),i)));
            assertEquals("REWIRE_"+i,edit(code(),Map.of("rewire",i,"joint",true)));
        }
    }
    @Test public void realBirthAndSelectionLoopFeedsTheNextGenerationAfterProcessDeath(){
        var cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;
        cfg.crossoverShare=cfg.mutationShare=cfg.fusionShare=0;
        var sink=new R27BirthGateTest.Recorder();
        var d=data();
        try(var cache=new FeatureCacheR27(d)){
            EvolutionLoopR27 l=new EvolutionLoopR27(cfg,cache,sink,()->6L);
            l.sourceCommit=BUILD;
            try{
                String nextHash=null;
                int active=0,matrixExecuted=0;
                String matrixOrigin=null;
                for(int gen=0;gen<2;gen++){
                    for(int step=1;step<=9;step++){
                        if(step==1||step==3||step==5){
                            String cursor=l.snapshot();l.close();
                            l=EvolutionLoopR27.restore(cursor,cfg,cache,sink,()->6L);
                        }
                        l.step();
                    }
                    var record=ResidualFeedbackR24Test.stats(l);
                    var plan=read(record,PLAN);assertNotNull(plan);
                    assertEquals("PROPOSED",plan.get("state"));
                    assertEquals(law(gen),plan.get("law"));
                    assertEquals(nextHash,plan.get("origin"));
                    var verdict=read(record,REVIEW);assertNotNull(verdict);
                    if(Boolean.TRUE.equals(verdict.get("executed"))){
                        active++;
                        assertEquals("BORN",verdict.get("admission"));
                        assertTrue(((List<?>)record.get("birthPolicyHashes")).contains(plan.get("child")));
                    }
                    if(record.containsKey(NEXT))nextHash=(String)read(record,NEXT).get("digest");
                    if(gen==0)assertNotNull(nextHash);
                    var plans=MatrixLineageR24.plans(record);assertFalse(plans.isEmpty());
                    if(gen>0)assertEquals(matrixOrigin,read(record,MatrixLineageR24.PREVIOUS).get("digest"));
                    var receipt=new StringBuilder();
                    MatrixReceiptR24.append(receipt,reopened(record),gen,d.datasetHash);
                    assertTrue(receipt.toString().contains("多窗口矩阵"));
                    var results=read(record,MatrixLineageR24.REVIEW);assertNotNull(results);
                    for(int i=0;i<plans.size();i++){
                        var p=MatrixLineageR24.plan(record,i);
                        if(!"PROPOSED".equals(p.get("state")))continue;
                        var m=read(results,Integer.toString(i));
                        if(Boolean.TRUE.equals(m.get("executed"))){
                            matrixExecuted++;assertEquals("BORN",m.get("admission"));
                            assertTrue(((List<?>)record.get("birthPolicyHashes")).contains(p.get("child")));
                        }
                    }
                    matrixOrigin=(String)read(record,MatrixLineageR24.NEXT).get("digest");
                    assertNotNull(matrixOrigin);
                }
                assertEquals(2,active);assertTrue(matrixExecuted>0);
            }finally{l.close();}
        }
    }
}
