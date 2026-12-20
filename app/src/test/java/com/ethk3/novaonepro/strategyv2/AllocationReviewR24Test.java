package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.SurfaceDesignR24.*;
import static com.ethk3.novaonepro.strategyv2.SurfaceStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.*;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;

public final class AllocationReviewR24Test {
    static Map<String,Object> selected(EvalContextR27 c){
        return TensorStudyR24Test.donors(c);
    }
    @Test public void delayedRevealCanNeitherLeakIntoAPreviousSelectionNorSurviveAsAnIndependentGrade(){
        var a=RankSurfaceR24Test.data(3300,-1,70,19,-1,false);
        try(var cache=new FeatureCacheR27(a);var c=new EvalContextR27(cache,SplitR27.of(a,null),null)){
            var event=selected(c);var note=read(event,NEXT);
            assertTrue(((Number)note.get(AllocationPilotR24.PROBES)).intValue()>0);
            assertEquals(Boolean.FALSE,note.get("formal"));
            var donor=decode(select(note,c,1,JOINT));
            int end=((Number)note.get("end")).intValue();
            var changed=RankSurfaceR24Test.data(3300,-1,70,19,end,false);
            try(var other=new FeatureCacheR27(changed);var x=new EvalContextR27(other,SplitR27.of(changed,null),null)){
                var s=AllocationPilotR24.screen(c,donor,0,end);
                var t=AllocationPilotR24.screen(x,donor,0,end);
                for(int j=0;j<2;j++)assertEquals(s[j].proof(),t[j].proof());
            }
            assertThrows(IllegalStateException.class,()->AllocationPilotR24.screen(c,donor,0,c.split.trainTo+1));
        }
    }
    @Test public void chargedProposalsColdReadbackAndTamperRejectionUseTheLiveStudy(){
        var d=ReplayDatasetR27.synthetic(3500,45,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var first=selected(c);var next=read(first,NEXT);
            var pilots=AllocationPilotR24.assignments(next);
            System.out.println("R24_MATRIX_NOMINATIONS "+pilots.keySet());
            var s=new LinkedHashMap<String,Object>();s.put(PREVIOUS,carry(first,c,1,BUILD));
            var paid=budget();
            var issued=new ArrayList<EvolutionLoopR27.Pending>();
            for(String role:AllocationPolicyR24.LAWS){
                var choice=select(next,c,1,role);
                if(choice==null){
                    assertNull(propose(c,1,6,role,paid,s));continue;
                }
                var design=decode(choice);var p=design.child(role,1);
                long[] prices=costs(c,p,design);
                assertEquals(25,prices.length);
                for(long v:costs(7000,10000,p,design))assertTrue(v+"",v>0&&v<=paid.sliceCostUnits);
                long total=Arrays.stream(prices).sum(),max=Arrays.stream(prices).max().getAsLong();
                for(var blocked:Arrays.asList(new CreationBudgetR31(1,total-1,max),new CreationBudgetR31(1,total,max-1))){
                    assertNull(propose(c,1,6,role,blocked,s));
                    assertEquals(0,blocked.spentThisGeneration());
                    assertEquals("BUDGET_WAIT",read(s,KEY+role).get("state"));
                }
                long before=paid.spentThisGeneration();
                assertEquals(p.fullJson(),propose(c,1,6,role,paid,s).fullJson());
                assertEquals(total,paid.spentThisGeneration()-before);
                assertEquals(p.meta.parents.size(),admitted(reopened(s),p,c,1,6,paid).length);
                var invalid=reopened(s);
                read(read(invalid,KEY+role),AllocationPilotR24.FIELD).put("term",-1);
                assertNull(admitted(invalid,p,c,1,6,paid));
                var broken=reopened(first);
                var nominated=read(read(read(broken,NEXT),AllocationPilotR24.ROUTES),role);
                read(nominated,AllocationPilotR24.FIELD).put("transfer",-1.);
                SurfaceStudyR24Test.reseal(read(broken,NEXT));
                assertThrows(IllegalStateException.class,()->carry(broken,c,1,BUILD));
                issued.add(JointStudyR24Test.record(c,p));
            }
            assertFalse(issued.isEmpty());
            measure(s,issued,c);
            ResearchSheetR24.seal(s);
            String report=ResearchSheetR24.read(reopened(s),1,d.datasetHash);
            assertTrue(report.contains("整期反馈")&&report.contains("全排列约束")&&report.contains("整期结构触发切换")&&report.contains("仅局部互换证据")&&report.contains("配对换号")&&report.contains("保留前项排序"));
            for(var child:issued){
                String role=child.spec.ast.op;
                var m=read(s,PAIR+role);
                assertEquals(Boolean.FALSE,m.get("formal"));
                assertEquals(Boolean.FALSE,m.get("passed"));
                assertNotNull(inspect(reopened(s),child,c,1,6,paid));
                var controls=(List<?>)m.get("controls");
                assertEquals(15+child.spec.meta.parents.size(),controls.size());
                for(int j=0;j<15;j++)assertEquals(AllocationReviewR24.CONTROLS.get(j).name(),
                        ((Map<?,?>)controls.get(child.spec.meta.parents.size()+j)).get("arm"));
                var fake=reopened(s);
                read(read(read(fake,PAIR+role),"learning"),"assignment").put("word","9999");
                ResearchSheetR24.seal(fake);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(fake,1,d.datasetHash));
                var forced=reopened(s);read(forced,PAIR+role).put("passed",true);
                assertThrows(IllegalStateException.class,()->inspect(forced,child,c,1,6,paid));
            }
        }
    }
}
