package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.record;

public class ActionStudyR24Test {
    static SuccessiveHalvingR27.Result pair(EvalContextR27 c,Node other,int pos){
        var r=new SuccessiveHalvingR27.Result();
        r.survivors.add(execute(c,base(1)));
        var q=new PolicySpecR27(other,pos,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,
                IdeaFamilyR27.meta("I03","GENERATE",0,314,"test alternative"));
        r.survivors.add(execute(c,q));return r;
    }
    static Map<String,Object> initial(EvalContextR27 c,Node other,int pos){
        var r=pair(c,other,pos);var s=question(c,r);
        nominate(s,r,c,0,6,budget());return s;
    }
    @Test public void lastSortedNumberIsNotTheThirdRankAndTimingIsSeparate(){
        var data=ReplayDatasetR27.synthetic(2400,439,null);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var p=new PolicySpecR27(leaf("crosscond",3),1,PolicySpecR27.Rule.ALWAYS,0,.3,1,false,0,0,null);
            int end=c.split.selectTo;byte[] ranks=new byte[end];double[] scores=new double[10*end];
            for(int i=0;i<end;i++){scores[i*10+9]=5;scores[i*10+4]=4;scores[i*10+2]=3;}
            try(var x=ScopedScoresR31.legacy(scores)){
                var alt=ReplayEvaluatorR27.rankedControlR24(p,x,data,data.draws,1,0,end,ranks);
                int n=c.split.selectFrom;
                assertEquals(2,ranks[n]);assertEquals(9,alt.k3[n*3+2]);
                var trial=new ReplayEvaluatorR27.Trace(data.size(),0,end,1,1);
                for(int i=n;i<n+3;i++){
                    trial.skipped[i]=false;trial.act[i]=i!=n+2;
                    trial.k3[3*i]=i==n?3:2;trial.k3[3*i+1]=4;trial.k3[3*i+2]=i==n?9:7;
                }
                alt.act[n]=false;
                var m=exchanges(c,trial,alt,ranks);
                assertEquals(1,m.get("third"));assertEquals(2,m.get("one"));
                assertEquals(1,m.get("opened"));assertEquals(1,m.get("held"));
                assertEquals((double)(alt.hit[n]-alt.hit[n+2]),JsonR27.num(m.get("timeGain")),1.e-12);
                ranks[n]=0;assertThrows(IllegalStateException.class,()->exchanges(c,trial,alt,ranks));
            }
        }
    }
    @Test public void matchingClocksAndDifferentActiveQuestionsAreBothRequired(){
        var data=OrbitMemoryR24Test.planted(2400);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            assertNull(initial(c,leaf("crosscond",5),1).get(NEXT));
            assertNull(initial(c,leaf("knn",2,5),2).get(NEXT));
            assertNull(initial(c,leaf("freq",2,32),1).get(NEXT));
            var s=initial(c,leaf("knn",2,5),1);
            assertNotNull(carry(reopened(s),c,1,BUILD));assertNull(carry(s,c,1,"elsewhere"));
            assertThrows(IllegalStateException.class,()->carry(s,c,2,BUILD));
            read(s,NEXT).put("disagreements",0);
            assertThrows(IllegalStateException.class,()->carry(s,c,1,BUILD));
        }
    }
    @Test public void allQuestionsPayAndKeepEveryOpponentIncludingThePriorRegressionControl(){
        var data=OrbitMemoryR24Test.planted(5000);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var initial=initial(c,leaf("knn",2,5),1);
            var s=new LinkedHashMap<String,Object>();s.put(PREVIOUS,carry(reopened(initial),c,1,BUILD));
            var sources=decode(read(s,PREVIOUS),c,1);
            var pending=new ArrayList<EvolutionLoopR27.Pending>();
            var paid=budget();
            var ideas=new HashSet<String>();
            for(String role:ROLES){
                long price=cost(c,sources,role);
                var tiny=new CreationBudgetR31(2,price-1,price-1);
                assertNull(propose(c,1,6,role,tiny,s));
                assertEquals("BUDGET_WAIT",read(s,KEY+role).get("state"));
                assertEquals(0,tiny.spentThisGeneration());
                long before=paid.spentThisGeneration();
                var proposal=propose(c,1,6,role,paid,s);
                assertNotNull(read(s,KEY+role).get("state")+" "+price,proposal);
                assertEquals(before+price,paid.spentThisGeneration());assertTrue(tracks(proposal));
                assertEquals(role,proposal.ast.op);assertEquals(2,proposal.meta.parents.size());
                assertTrue(ideas.add(new FormulaMechanismR24(proposal).idea));
                assertNotNull(admitted(reopened(s),proposal,c,1,6,paid));assertNull(admitted(s,proposal,c,1,6,tiny));
                var tampered=reopened(s);read(tampered,KEY+role).put("path",12);
                assertNull(admitted(tampered,proposal,c,1,6,paid));
                if(ActionSetR24.INNOVATION.equals(role)){
                    var shortRule=RulePassR24Test.alternate(proposal,14);
                    var longRule=RulePassR24Test.alternate(proposal,ChoiceGeometryR24.END-1);
                    long raw=CreationBudgetR31.costUnits(sources[0],1)+CreationBudgetR31.costUnits(sources[1],1)+2048;
                    long train=raw,select=raw+8192;
                    for(var cut:ActionSetR24.Cut.values()){
                        if(cut==ActionSetR24.Cut.FROZEN)continue;
                        long steps=1L+InnovationTransportR24.BASE_WORK+1536+1024;
                        if(InnovationTransportR24.usesTree(cut))steps+=InnovationTransportR24.TREE_WORK;
                        if(cut==ActionSetR24.Cut.FULL||cut==ActionSetR24.Cut.CLASS_ONLY)train+=steps;
                        if(cut!=ActionSetR24.Cut.FULL)select+=steps;
                    }
                    long total=2*(train*c.split.trainTo+select*c.split.selectTo
                            +ChronologyControlR24.units(c.split.selectSize()));
                    assertEquals(total,ActionRepairR24.panelCost(c,shortRule,sources));
                    long repeated=2L*(2L*c.split.trainTo+9L*c.split.selectTo);
                    total+=repeated*9216L;
                    assertEquals(9216,longRule.program.setCost());
                    assertEquals(total,ActionRepairR24.panelCost(c,longRule,sources));
                    assertTrue(total+"",total<=4294967296L);
                    var motionRule=RulePassR24Test.alternate(proposal,SetMotionR24.END-1);
                    assertEquals(9216+32768,motionRule.program.setCost());
                    var q=ActionRepairR24.panelPasses(c,motionRule,sources);
                    assertEquals(total+repeated*32768L,q.total);
                    assertEquals(2*(2+2+9+1),q.operations.size());
                    assertTrue(q.peak<=(1L<<32));
                    for(int i=0;i<2;i++){
                        var denied=new CreationBudgetR31(19,q.total-i,q.peak-1+i);
                        assertFalse(q.book(denied,false,0));assertEquals(0,denied.spentThisGeneration());
                    }
                    var exact=new CreationBudgetR31(19,q.total,q.peak);
                    assertTrue(q.book(exact,false,0));assertTrue(q.book(exact,true,0));
                    assertFalse(q.book(exact,true,1));
                    assertEquals(q.total,exact.spentThisGeneration());
                    assertThrows(IllegalStateException.class,()->ActionRepairR24.panelCost(c,longRule,
                            new PolicySpecR27[]{sources[1],sources[0]}));
                }
                pending.add(record(c,proposal));
            }
            measure(s,pending,c);
            ResearchSheetR24.seal(s);
            String report=ResearchSheetR24.read(reopened(s),1,data.datasetHash);
            assertTrue(report.contains("与父式甲同日比")&&report.contains("仅换第三名")&&report.contains("11 项对照"));
            assertTrue(report.contains("十位置误差传递")&&report.contains("仅更新长期"));
            assertTrue(report.contains("共同与分歧号码的条件分解")&&report.contains("已揭晓期数"));
            assertTrue(report.contains("十位置联合指派")&&report.contains("主导映射")&&report.contains("单期损失"));
            for(String field:new String[]{"windows","coordinates","compared","changed","framed","renewals","nullLoss"}){
                var invalid=reopened(s);
                var receipt=read(read(invalid,KEY+ActionSetR24.ASSIGN),"forward");
                read(receipt,"assignment").put(field,Integer.MAX_VALUE);
                ResearchSheetR24.seal(invalid);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(invalid,1,data.datasetHash));
            }
            for(String field:new String[]{"partitionStale","partitionPaired","partitionPruned","partitionNested","partitionTied","partitionResolved"}){
                var changed=reopened(s);
                read(read(changed,KEY+ActionSetR24.PARTITION),"forward").put(field,Integer.MAX_VALUE);
                ResearchSheetR24.seal(changed);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(changed,1,data.datasetHash));
            }
            for(String field:new String[]{"partitionOverlap","partitionCommonHits","partitionGroups"}){
                var changed=reopened(s);
                read(read(changed,KEY+ActionSetR24.PARTITION),"forward").put(field,Arrays.asList(10000L,1L,0L,0L));
                ResearchSheetR24.seal(changed);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(changed,1,data.datasetHash));
            }
            var wrong=reopened(s);
            read(read(wrong,KEY+ActionSetR24.INNOVATION),"forward").put("priorEpoch",-1);
            ResearchSheetR24.seal(wrong);
            assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(wrong,1,data.datasetHash));
            for(String field:new String[]{"treeBulk","treeRanked","treeDepth","treeDropsHit"}){
                var fault=reopened(s);
                var ledger=read(read(fault,KEY+ActionSetR24.INNOVATION),"forward");
                assertTrue(ledger.containsKey(field));ledger.put(field,Integer.MAX_VALUE);
                ResearchSheetR24.seal(fault);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(fault,1,data.datasetHash));
            }
            var broken=reopened(s);
            read(broken,PAIR+ActionSetR24.COVER).put("formal",true);
            ResearchSheetR24.seal(broken);
            assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(broken,1,data.datasetHash));
            for(var p:pending){
                var m=read(s,PAIR+p.spec.ast.op);
                var arms=(List<?>)m.get("controls");
                boolean response=ActionSetR24.RESPONSE.equals(p.spec.ast.op);
                boolean kernel=ActionSetR24.RELATION.equals(p.spec.ast.op);
                assertEquals(response||kernel?12:11,arms.size());
                if(ActionSetR24.PAIRED.equals(p.spec.ast.op)){
                    assertTrue(report.contains("双轨排序贡献学习")&&report.contains("主窗口首选"));
                    assertEquals("LINEAR_ONLY",((Map<?,?>)arms.get(5)).get("arm"));
                    assertEquals("UNRESTRICTED_ONLY",((Map<?,?>)arms.get(6)).get("arm"));
                    assertEquals("FIXED_POOL",((Map<?,?>)arms.get(7)).get("arm"));
                    for(String name:new String[]{"matched","lead","windows","structures","poolLoss","logLoss","switched"}){
                        var invalid=reopened(s);
                        var forward=read(read(invalid,KEY+ActionSetR24.PAIRED),"forward");
                        read(forward,"pairedTransport").put(name,Integer.MAX_VALUE);
                        ResearchSheetR24.seal(invalid);
                        assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(invalid,1,data.datasetHash));
                    }
                }
                if(kernel){
                    assertEquals("POOLED_ASSIGNMENT",((Map<?,?>)arms.get(11)).get("arm"));
                    assertTrue(report.contains("双段位置关系核")&&report.contains("同窗合并"));
                    assertTrue(report.contains("前后段共同支持")&&report.contains("12 项对照"));
                    for(String name:new String[]{"scored","windows","axes","conditional","loss","crossMass","moved"}){
                        var invalid=reopened(s);
                        var forward=read(read(invalid,KEY+ActionSetR24.RELATION),"forward");
                        read(forward,"relationKernel").put(name,Integer.MAX_VALUE);
                        ResearchSheetR24.seal(invalid);
                        assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(invalid,1,data.datasetHash));
                    }
                }
                if(response){
                    assertEquals("TWO_ERRORS",((Map<?,?>)arms.get(11)).get("arm"));
                    assertTrue(report.contains("多期误差回归")&&report.contains("12 项对照"));
                }
                assertEquals(false,m.get("formal"));
                assertNotNull(inspect(reopened(s),p,c,1,6,paid));
                var other=reopened(s);read(other,PAIR+p.spec.ast.op).put("passed",true);
                assertThrows(IllegalStateException.class,()->inspect(other,p,c,1,6,paid));
            }
        }
    }
}
