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

public final class HankelStudyR24Test {
    static Map<String,Object> selected(EvalContextR27 c){
        return TensorStudyR24Test.donors(c);
    }
    @Test public void lateOrNextLabelsCannotLeakIntoNomination(){
        var a=RankSurfaceR24Test.data(3300,-1,70,19,-1,false);
        try(var cache=new FeatureCacheR27(a);var c=new EvalContextR27(cache,SplitR27.of(a,null),null)){
            var event=selected(c);var note=read(event,NEXT);
            assertTrue(((Number)note.get(HankelScreenR24.PROBES)).intValue()>0);
            assertEquals(Boolean.FALSE,note.get("formal"));
            var donor=decode(select(note,c,1,JOINT));
            int end=((Number)note.get("end")).intValue();
            var changed=RankSurfaceR24Test.data(3300,-1,70,19,end,false);
            try(var other=new FeatureCacheR27(changed);var x=new EvalContextR27(other,SplitR27.of(changed,null),null)){
                var s=HankelScreenR24.screen(c,donor,0,end);
                var t=HankelScreenR24.screen(x,donor,0,end);
                for(int j=0;j<2;j++){
                    assertNotNull(s[j].direction);
                    assertEquals(s[j].direction.key(),t[j].direction.key());
                    assertEquals(s[j].gain(),t[j].gain(),0.);
                    assertEquals(s[j].held,t[j].held);
                    assertTrue(s[j].held>0);
                }
            }
            assertThrows(IllegalStateException.class,()->HankelScreenR24.screen(c,donor,0,c.split.trainTo+1));
        }
    }
    @Test public void unsupportedProbeDoesNotCreateAnExecutableModel(){
        var d=ReplayDatasetR27.synthetic(3500,45,null);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var record=selected(c);var ticket=read(record,NEXT);
            assertTrue(((Number)ticket.get(HankelScreenR24.PROBES)).intValue()>0);
            assertTrue(HankelScreenR24.designs(ticket).isEmpty());
            var stats=new LinkedHashMap<String,Object>();stats.put(PREVIOUS,carry(record,c,1,BUILD));
            var budget=budget();
            for(var k:HankelScreenR24.LAWS)assertNull(propose(c,1,6,k,budget,stats));
            assertEquals(0,budget.spentThisGeneration());
        }
    }
    // Synthetic alternating full permutations with phase memory. The
    // first-order transition alone is ambiguous at the repeated offsets.
    static ReplayDatasetR27 cycle(int n){
        int[] offsets={0,1,4,1,0,4,8,0,2,8,4,2,0,8,2,4,0,1,2,8,1,2,4};
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int t=0;t<n;t++){
            int[] label=new int[10];
            int offset=offsets[t%offsets.length];
            for(int k=0;k<10;k++)label[k]=1+(offset+k)%10;
            rows.add(new ReplayDatasetR27.Row("S"+(10000000000L+t),1000000L+t,label));
        }
        return ReplayDatasetR27.of(rows);
    }
    @Test public void stagedTransferRevocationAndColdRebuildUseTheOriginalBudget(){
        var d=cycle(3500);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var first=selected(c);var next=read(first,NEXT);
            var pilots=HankelScreenR24.designs(next);
            System.out.println("R24_TEMPORAL_NOMINATIONS "+pilots.keySet());
            var s=new LinkedHashMap<String,Object>();s.put(PREVIOUS,carry(first,c,1,BUILD));
            var paid=budget();
            var issued=new ArrayList<EvolutionLoopR27.Pending>();
            for(String role:HankelScreenR24.LAWS){
                var choice=select(next,c,1,role);
                if(choice==null){
                    assertNull(propose(c,1,6,role,paid,s));continue;
                }
                var design=decode(choice);var p=design.child(role,1);
                long[] prices=costs(c,p,design);
                assertEquals(91,prices.length);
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
                read(read(invalid,KEY+role),HankelScreenR24.PAPER).put("schedule",Arrays.asList(-1));
                assertNull(admitted(invalid,p,c,1,6,paid));
                var broken=reopened(first);
                var nominated=read(read(read(broken,NEXT),HankelScreenR24.ROUTES),role);
                read(nominated,HankelScreenR24.PAPER).put("transfer",-1.);
                SurfaceStudyR24Test.reseal(read(broken,NEXT));
                assertThrows(IllegalStateException.class,()->carry(broken,c,1,BUILD));
                issued.add(JointStudyR24Test.record(c,p));
            }
            assertFalse(issued.isEmpty());
            measure(s,issued,c);
            ResearchSheetR24.seal(s);
            String report=ResearchSheetR24.read(reopened(s),1,d.datasetHash);
            assertTrue(report.contains("按原期号还原整期关系")&&report.contains("原排列条件模型")&&report.contains("去高阶交互")&&report.contains("前三名边界")&&report.contains("目标位条件分解")&&report.contains("续评实际反馈"));
            for(var child:issued){
                String role=child.spec.ast.op;
                var m=read(s,PAIR+role);
                assertEquals(Boolean.FALSE,m.get("formal"));
                assertEquals(Boolean.FALSE,m.get("passed"));
                assertNotNull(inspect(reopened(s),child,c,1,6,paid));
                var controls=(List<?>)m.get("controls");
                assertEquals(29+child.spec.meta.parents.size(),controls.size());
                for(int j=0;j<29;j++)assertEquals(HankelReviewR24.CONTROLS.get(j).name(),
                        ((Map<?,?>)controls.get(child.spec.meta.parents.size()+j)).get("arm"));
                var fake=reopened(s);
                read(read(read(fake,PAIR+role),"learning"),"temporal").put("structure",Arrays.asList("forged"));
                ResearchSheetR24.seal(fake);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(fake,1,d.datasetHash));
                var falseGain=reopened(s);
                var receipt=read(read(read(falseGain,PAIR+role),"learning"),"temporal");
                var changed=new ArrayList<Object>((List<?>)receipt.get("boundary"));changed.set(9,10001);
                receipt.put("boundary",changed);
                ResearchSheetR24.seal(falseGain);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(falseGain,1,d.datasetHash));
                var transferred=reopened(s);
                var sheet=read(read(read(transferred,PAIR+role),"learning"),"temporal");
                var checks=new ArrayList<Object>((List<?>)sheet.get("extension"));checks.set(9,2);sheet.put("extension",checks);
                ResearchSheetR24.seal(transferred);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(transferred,1,d.datasetHash));
                var forced=reopened(s);read(forced,PAIR+role).put("passed",true);
                assertThrows(IllegalStateException.class,()->inspect(forced,child,c,1,6,paid));
            }
        }
    }
}
