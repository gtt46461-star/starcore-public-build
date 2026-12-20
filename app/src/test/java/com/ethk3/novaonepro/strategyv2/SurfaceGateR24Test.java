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

public final class SurfaceGateR24Test {
    @Test public void fullHistoryPaysForEveryArmAndRechecksWithoutRaisingTheSlice(){
        var d=ReplayDatasetR27.synthetic(10000,45,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var initial=TensorStudyR24Test.donors(c);
            var pair=decode(select(read(initial,NEXT),c,1,TENSOR));
            var p=pair.child(TENSOR,1);
            long[] price=costs(c,p,pair);
            assertEquals(10,price.length);
            assertEquals(17,controls(TENSOR).size());
            long largest=Arrays.stream(price).max().getAsLong(),total=Arrays.stream(price).sum();
            assertTrue(price[2]+price[3]+price[4]>(1L<<32));
            assertTrue(largest<(1L<<32));
            var stopped=new CreationBudgetR31(7,total,largest-1);
            var paid=budget();var note=new LinkedHashMap<String,Object>();
            assertFalse(reserve(stopped,price,note,false));assertEquals(0,stopped.spentThisGeneration());
            assertTrue(reserve(paid,price,note,false));assertEquals(total,paid.spentThisGeneration());
            for(long n:costs(7000,10000,p,pair))assertTrue(n>0&&n<=paid.sliceCostUnits);
            var live=new LinkedHashMap<String,Object>();
            live.put(PREVIOUS,carry(initial,c,1,BUILD));
            var ledger=budget();
            var issued=propose(c,1,6,TENSOR,ledger,live);
            assertNotNull(issued);assertEquals(total,ledger.spentThisGeneration());
            assertNotNull(admitted(reopened(live),issued,c,1,6,ledger));
            var child=JointStudyR24Test.record(c,issued);
            measure(live,Collections.singletonList(child),c);
            var receipt=read(live,PAIR+TENSOR);
            assertEquals(20,((List<?>)receipt.get("controls")).size());
            assertNotNull(inspect(reopened(live),child,c,1,6,ledger));
            assertEquals(total,ledger.spentThisGeneration());
            var shifted=reopened(live);var q=read(shifted,KEY+TENSOR);
            var charges=new ArrayList<Object>((List<?>)q.get("steps"));
            Collections.swap(charges,2,3);
            q.put("steps",charges);
            read(shifted,PAIR+TENSOR).put("plan",ResearchSignalR24.hash(q));
            ResearchSheetR24.seal(shifted);
            assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(shifted,1,d.datasetHash));
            assertThrows(IllegalStateException.class,()->inspect(shifted,child,c,1,6,ledger));
        }
    }
    @Test public void waitingAndEquivalenceDoNotEnterTrainingOrQualifyByOmission(){
        var d=ReplayDatasetR27.synthetic(3200,411,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var initial=SurfaceStudyR24Test.nominated(c,1,leaf("fdecay",4,128));
            var live=new LinkedHashMap<String,Object>();live.put(PREVIOUS,carry(initial,c,1,BUILD));
            var paid=budget();var child=new EvolutionLoopR27.Pending();
            child.spec=propose(c,1,6,JOINT,paid,live);assertNotNull(child.spec);
            assertThrows(IllegalStateException.class,()->measure(live,Collections.emptyList(),c));
            assertThrows(IllegalStateException.class,()->measure(live,Arrays.asList(child,child),c));
            assertThrows(IllegalStateException.class,()->measure(live,Collections.singletonList(child),c));
            String[][] failures={{"DUPLICATE_BEHAVIOR","JACCARD>=0.95:"+child.spec.policyHash(),"SAME_ACTION"},
                    {"DUPLICATE_BEHAVIOR","POLICY_HASH_ALREADY_RECORDED","SAME_HASH"},
                    {"NO_OP","SIGNATURE_EQUALS_PARENT","SAME_PARENT"},
                    {"REJECTED","TYPE:contract","INVALID"},
                    {"DEFERRED_CREATION_BUDGET","R31_CREATION_BUDGET:units=32:spent=200/200","WAIT"}};
            for(String[] f:failures){
                child.state=f[0];child.reason=f[1];
                var copy=reopened(live);measure(copy,Collections.singletonList(child),c);
                var receipt=read(copy,PAIR+JOINT);
                assertEquals("NOT_EXECUTED",receipt.get("state"));
                assertEquals(false,receipt.get("passed"));assertEquals(f[2],receipt.get("stop"));
                assertFalse(receipt.containsKey("full"));assertFalse(receipt.containsKey("controls"));
                var q=ActionStudyR24Test.pair(c,leaf("meangap",5,128),1);var follow=question(c,q);
                follow.putAll(reopened(copy));nominate(follow,q,c,1,6,paid);
                assertTrue(recent(read(follow,NEXT)).isEmpty());
                ResearchSheetR24.seal(copy);
                assertTrue(ResearchSheetR24.read(copy,1,d.datasetHash).contains(Stop.valueOf(f[2]).text));
                receipt.put("stop","RETIRED");
                ResearchSheetR24.seal(copy);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(copy,1,d.datasetHash));
            }
        }
    }
    @Test public void descendantsCanOnlyUseIntactDeployedOperandsAtTheSamePosition(){
        var parent=RankSurfaceR24Test.spec(TensorStudyR24Test.model());
        String id=parent.policyHash();
        var map=Collections.singletonMap(id,parent);
        var m=IdeaFamilyR27.meta("I13","M_WRAPPER",2,77,"nested",id);
        var child=parent.withAst(op("neg",parent.ast),m);
        assertFalse(inherited(parent,map));assertFalse(inherited(child,Collections.emptyMap()));
        assertTrue(inherited(child,map));
        assertFalse(inherited(child.withSelector(2,parent.rule,0,.3,m),map));
        var changed=op(TENSOR,parent.ast.kids[0],parent.ast.kids[1],leaf("gap",2));
        assertFalse(inherited(child.withAst(op("neg",changed),m),map));
        assertFalse(inherited(child,Collections.singletonMap(id,parent.withAst(changed,m))));
    }
}
