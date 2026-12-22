package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.SurfaceDesignR24.*;
import static com.ethk3.novaonepro.strategyv2.SurfaceStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.hash;

public class SurfaceStudyR24Test {
    static Map<String,Object> nominated(EvalContextR27 c,int pos,Node other){
        var r=ActionStudyR24Test.pair(c,other,pos);
        var old=r.survivors.remove(0);
        old.retiredRound="R1";old.retiredReason="BELOW_HALF_BY_PAIRED_U";r.retired.add(old);
        var record=question(c,r);
        SurfaceDesignR24.nominate(record,r,c,0,6,budget());
        return reopened(record);
    }
    static void reseal(Map<String,Object> m){m.remove("seal");m.put("seal",hash(m));}
    @Test public void realBirthOrderDonorCoherenceAndAllMomentCoordinatesAreBound(){
        var data=ReplayDatasetR27.synthetic(2600,27,null);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            assertNull(nominated(c,2,leaf("fdecay",4,128)).get(NEXT));
            assertNull(nominated(c,1,leaf("oddeven",2,8)).get(NEXT));
            var initial=nominated(c,1,leaf("fdecay",4,128));
            var ticket=read(initial,NEXT);
            assertEquals(1L,ticket.get("pilots"));assertEquals(2,read(ticket,"designs").size());
            assertNotNull(carry(initial,c,1,BUILD));assertNull(carry(initial,c,1,"different"));
            assertThrows(IllegalStateException.class,()->carry(initial,c,2,BUILD));
            var damaged=reopened(initial);
            read(read(read(read(damaged,NEXT),"designs"),RankSurfaceR24.AREA),"path").put("index",1L);
            reseal(read(damaged,NEXT));
            assertThrows(IllegalStateException.class,()->carry(damaged,c,1,BUILD));
            var altered=reopened(initial);
            read(read(read(read(altered,NEXT),"designs"),RankSurfaceR24.JOINT),"matrix").put("value",.5);
            reseal(read(altered,NEXT));
            assertThrows(IllegalStateException.class,()->carry(altered,c,1,BUILD));
            var moved=reopened(initial);var d=read(read(read(moved,NEXT),"designs"),RankSurfaceR24.AREA);
            read(d,"context").put("atom",leaf("fdecay",4,64).toString());
            reseal(read(moved,NEXT));
            assertThrows(IllegalStateException.class,()->carry(moved,c,1,BUILD));
        }
    }
    @Test public void oneDonorCanSupplyBothAtomsButDoesNotGetTwoVotes(){
        var data=ReplayDatasetR27.synthetic(2600,49,null);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var r=ActionStudyR24Test.pair(c,op("add",leaf("trans1"),leaf("freq",3,128)),1);
            r.survivors.remove(0);
            var s=question(c,r);SurfaceDesignR24.nominate(s,r,c,0,6,budget());
            var ticket=read(reopened(s),NEXT);
            for(String k:ROLES){
                var design=decode(select(ticket,c,1,k));
                assertEquals(1,design.parents().length);assertEquals(1,design.child(k,1).meta.parents.size());
            }
        }
    }
    @Test public void bothLawsMustPayBeforeTrainingAndRetainEachNamedIntervention(){
        var data=ReplayDatasetR27.synthetic(3200,411,null);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var initial=nominated(c,1,leaf("fdecay",4,128));
            var s=new LinkedHashMap<String,Object>();s.put(PREVIOUS,carry(initial,c,1,BUILD));
            var paid=budget();var issued=new ArrayList<EvolutionLoopR27.Pending>();var parents=new HashSet<String>();
            for(String k:ROLES){
                var design=decode(select(read(s,PREVIOUS),c,1,k));var child=design.child(k,1);
                var costs=costs(c,child,design);long total=0,big=0;
                for(long n:costs){total+=n;big=Math.max(n,big);}
                for(var blocked:Arrays.asList(new CreationBudgetR31(1,total,big-1),new CreationBudgetR31(1,total-1,big))){
                    assertNull(propose(c,1,6,k,blocked,s));
                    assertEquals("BUDGET_WAIT",read(s,KEY+k).get("state"));assertEquals(0,blocked.spentThisGeneration());
                }
                long before=paid.spentThisGeneration();
                var p=propose(c,1,6,k,paid,s);assertNotNull(p);assertEquals(total,paid.spentThisGeneration()-before);
                assertEquals(child.fullJson(),p.fullJson());assertEquals(2,p.meta.parents.size());
                assertEquals(2,admitted(reopened(s),child,c,1,6,paid).length);
                assertNull(admitted(s,p,c,1,6,budget()));
                var bad=reopened(s);read(bad,KEY+k).put("trainGain","yes");
                assertNull(admitted(bad,p,c,1,6,paid));
                parents.addAll(p.meta.parents);issued.add(JointStudyR24Test.record(c,p));
            }
            assertEquals(2,parents.size());measure(s,issued,c);
            var view=reopened(s);ResearchSheetR24.seal(view);
            String body=ResearchSheetR24.read(reopened(view),1,data.datasetHash);
            assertTrue(body.contains("交互曲面")&&body.contains("有向面积")&&body.contains("训练留段未通过"));
            var broken=reopened(view);
            read(read(broken,PAIR+RankSurfaceR24.JOINT),"learning").put("edges",Arrays.asList(1,8));
            ResearchSheetR24.seal(broken);
            assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(broken,1,data.datasetHash));
            var flipped=reopened(view);
            read(flipped,PAIR+RankSurfaceR24.AREA).put("passed",true);
            assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(flipped,1,data.datasetHash));
            for(var p:issued){
                String k=p.spec.ast.op;var comparison=read(s,PAIR+k);
                assertEquals("NO_RELIABLE_GAIN",comparison.get("state"));
                assertEquals(Boolean.FALSE,comparison.get("formal"));assertEquals(Boolean.FALSE,comparison.get("passed"));
                var arms=(List<?>)comparison.get("controls");
                assertEquals(2+CONTROLS.size(),arms.size());
                for(int i=0;i<arms.size();i++){
                    var arm=(Map<?,?>)arms.get(i);
                    if(i<2)assertTrue(parents.contains(arm.get("arm")));
                    else assertEquals(CONTROLS.get(i-2).name(),arm.get("arm"));
                }
                assertEquals("FROZEN_EMPTY",((Map<?,?>)arms.get(arms.size()-1)).get("state"));
                assertNotNull(inspect(reopened(s),p,c,1,6,paid));
                var fake=reopened(s);read(fake,PAIR+k).put("passed",true);
                assertThrows(IllegalStateException.class,()->inspect(fake,p,c,1,6,paid));
                var receipt=read(comparison,"learning");
                assertTrue(((Number)((List<?>)receipt.get("settled")).get(0)).intValue()>100);
                var result=p.trace;
                result.pHit[c.split.selectTo-1]+=.01;
                assertThrows(IllegalStateException.class,()->compare(s,c,k,p.spec,result));
                result.pHit[c.split.selectTo-1]-=.01;
            }
            var q=ActionStudyR24Test.pair(c,leaf("meangap",5,128),1);var follow=question(c,q);
            follow.putAll(reopened(s));nominate(follow,q,c,1,6,paid);
            var recent=recent(read(follow,NEXT));assertEquals(2,recent.size());
            for(Object o:recent){
                var line=(List<?>)o;String role=(String)line.get(0);
                assertEquals(false,line.get(3));
                assertTrue(price(recent,role,(String)line.get(1),(String)line.get(2))>
                        price(recent,role,(String)line.get(1),"untried"));
            }
        }
    }
    @Test public void counterfactualTapeIsPaidOnlyWhereItIsAllocated(){
        for(int n:new int[]{1,2950,4179,10000}){
            for(boolean program:new boolean[]{false,true}){
                long charged=RankChoiceR24.BYTES+RankTapeR24.MODES.size()*80L*n;
                assertEquals(charged,peak(n,program,true)-peak(n,program,false));
                assertTrue(peak(n,program,false)>1480L*n);
            }
        }
        assertEquals(10414576L,peak(2950,true,true));
        assertEquals(8834736L,peak(2950,true,false));
        assertThrows(IllegalStateException.class,()->peak(10001,true,true));
    }
    @Test public void scoringUsesFreshStateDespiteSharedArithmeticalStorage(){
        var data=ReplayDatasetR27.synthetic(3200,411,null);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var prior=carry(nominated(c,1,leaf("fdecay",4,128)),c,1,BUILD);
            var law=RankSurfaceR24.JOINT;
            var p=decode(select(ResearchSignalR24.object(prior),c,1,law)).child(law,1);
            int n=c.split.selectTo;var w=new Scratch(n);
            var first=w.score(c,p,n,RankSurfaceR24.Cut.FULL,null,null);
            for(var cut:List.of(RankSurfaceR24.Cut.FROZEN,RankSurfaceR24.Cut.LAG_ONLY,RankSurfaceR24.Cut.FULL)){
                var actual=w.score(c,p,n,cut,null,null);
                var clean=arm(c,p,n,cut,null,null);
                assertArrayEquals(clean.k3,actual.k3);assertArrayEquals(clean.pHit,actual.pHit,0.);
                assertArrayEquals(clean.pActual,actual.pActual,0.);
                assertArrayEquals(clean.act,actual.act);assertArrayEquals(clean.skipped,actual.skipped);
            }
            assertArrayEquals(arm(c,p,n,RankSurfaceR24.Cut.FULL,null,null).k3,first.k3);
            assertThrows(IllegalStateException.class,()->w.score(c,p,n-1,RankSurfaceR24.Cut.FULL,null,null));
        }
    }
}
