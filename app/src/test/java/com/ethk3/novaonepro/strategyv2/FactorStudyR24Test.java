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

public final class FactorStudyR24Test {
    static Node model(String name){
        if(FactorLawR24.tensor(name))return op(name,leaf("crosscond",3),leaf("fdecay",2,128),leaf("meangap",8,32));
        return RankSurfaceR24Test.model(name);
    }
    static double[] replay(Node n,ReplayDatasetR27 d,int end,Cut cut,Audit audit){
        double[] actual=new double[end*10];
        RankSurfaceR24.run(n,d,1,d.draws,end,actual,new double[actual.length],new double[actual.length],cut,audit);
        return actual;
    }
    @Test public void compactFactorStreamsMatchFullCaptureAndKeepIndependentControls(){
        int n=961;
        var d=RankSurfaceR24Test.data(n,-1,471,7,-1,false);
        for(String kind:FactorLawR24.PROGRAMS){
            var m=model(kind);
            var a=new Audit();a.tape=new RankTapeR24(n);
            var b=new Audit();b.tape=new RankTapeR24(n,true);
            assertArrayEquals(replay(m,d,n,Cut.FULL,a),replay(m,d,n,Cut.FULL,b),0.);
            int shared=0,independent=0;
            for(Cut cut:RankTapeR24.MODES){
                if(FactorLawR24.shared(cut,true)){
                    assertArrayEquals(a.tape.stream(cut),b.tape.stream(cut),0.);
                    assertArrayEquals(replay(m,d,n,cut,null),b.tape.stream(cut),0.);shared++;
                }else{
                    assertTrue(controls(kind).contains(cut));
                    assertThrows(IllegalStateException.class,()->b.tape.stream(cut));
                    assertEquals(n*10,replay(m,d,n,cut,null).length);independent++;
                }
            }
            assertEquals(4,shared);assertEquals(2,independent);
        }
        for(int end:new int[]{1,961,5000,10000}){
            assertEquals(peak(end,true,false)+4L*80*end,comparisonPeak(end,true,true));
            assertEquals(peak(end,false,true),comparisonPeak(end,false,true));
            assertEquals(peak(end,true,false),comparisonPeak(end,true,false));
            assertEquals(RankChoiceR24.BYTES+2L*80*end,peak(end,true,true)-comparisonPeak(end,true,true));
        }
    }
    @Test public void failureRedirectsTheNextSharedNominationOnly(){
        var failed=Collections.singletonList(Arrays.asList(FactorLawR24.TRIPLE,"a","x",false));
        assertEquals(1,price(failed,JOINT,"a","x"));
        assertEquals(1,price(failed,TENSOR,"b","y"));
        assertEquals(2,price(failed,TENSOR,"a","y"));
        assertTrue(price(failed,TENSOR,"a","x")>price(failed,TENSOR,"a","y"));
        assertEquals(price(failed,FactorLawR24.TRIPLE,"a","x"),price(failed,TENSOR,"a","x"));
    }
    @Test public void isolatingTheTreeRestoresPredecessorAndFreezingRemovesEveryPrediction(){
        int n=961;var d=RankSurfaceR24Test.data(n,-1,471,7,-1,false);
        for(String kind:FactorLawR24.PROGRAMS){
            var model=model(kind);var prior=model(FactorLawR24.source(kind));
            assertNotEquals(RankSurfaceR24Test.spec(prior).policyHash(),RankSurfaceR24Test.spec(model).policyHash());
            var old=replay(prior,d,n,Cut.FULL,null);
            var restored=replay(model,d,n,Cut.NO_RULES,null);
            assertArrayEquals(old,restored,0.);
            assertThrows(IllegalArgumentException.class,()->replay(prior,d,n,Cut.NO_RULES,null));
            var a=new Audit();a.tape=new RankTapeR24(n);
            var y=replay(model,d,n,Cut.FULL,a);
            assertNotNull(a.tree);assertTrue(a.tree.observations>600);assertTrue(a.tree.comparisons>0);
            assertArrayEquals(y,replay(model,d,n,Cut.FULL,null),0.);
            int same=0;for(Cut cut:controls(kind))if(FactorLawR24.shared(cut,true)){
                assertArrayEquals(replay(model,d,n,cut,null),a.tape.stream(cut),0.);same++;
            }
            assertEquals(4,same);
            for(double x:replay(model,d,n,Cut.FROZEN,null))assertTrue(Double.isNaN(x));
        }
    }
    @Test public void nothingMovesUntilTheDelayedOutcomeArrivesAndLivePlaceholderIsBlind(){
        int n=881,slow=431,delay=17,before=slow+delay+1;
        var d=RankSurfaceR24Test.data(n,-1,slow,delay,-1,false);
        var alt=RankSurfaceR24Test.data(n,-1,slow,delay,slow,false);
        var future=RankSurfaceR24Test.data(n,-1,slow,delay,n-1,true);
        try(var cache=new FeatureCacheR27(d);var live=new FeatureCacheR27(future)){
            int available=0;
            for(String kind:FactorLawR24.PROGRAMS){
                var node=model(kind);var p=RankSurfaceR24Test.spec(node);var a=new Audit();var b=new Audit();
                var full=replay(node,d,n,Cut.FULL,null);
                var prefix=replay(node,d,before,Cut.FULL,a);
                assertArrayEquals(prefix,Arrays.copyOf(full,before*10),0.);
                assertArrayEquals(prefix,replay(node,alt,before,Cut.FULL,b),0.);
                assertEquals(a.tree.record(),b.tree.record());
                assertFalse(Arrays.equals(full,replay(node,alt,n,Cut.FULL,null)));
                var ref=ReplayEvaluatorR27.run(p,cache,d.draws,1,0,n);
                if(!ref.skipped[n-1]){
                    var copy=PolicySpecR27.parse(p.fullJson());
                    var now=ReplayEvaluatorR27.predictNext(copy,live,1);
                    assertArrayEquals(ref.lastProbs,Arrays.copyOf(now,10),0.);
                    for(int k=0;k<3;k++)assertEquals(ref.k3[3*(n-1)+k],now[k+10],0.);
                    assertEquals(ref.act[n-1]?1:0,now[13],0.);
                    available++;
                }
            }
            assertTrue(available>0);
        }
    }
    @Test public void everyReferenceIncludingPredecessorIsPaidForEvenOnTenThousandRows(){
        var d=ReplayDatasetR27.synthetic(3500,45,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var past=TensorStudyR24Test.donors(c);
            for(String kind:FactorLawR24.PROGRAMS){
                var inputs=decode(select(read(past,NEXT),c,1,kind));
                var s=inputs.child(kind,1);
                assertTrue(tracks(s));assertTrue(BirthGateR27.candidateContract(s).ok);
                assertTrue(FactorLawR24.bytes(kind)<4*1024*1024);
                assertEquals(FactorRulesR24.WORK,CreationBudgetR31.costUnits(s,1)
                        -CreationBudgetR31.costUnits(inputs.child(FactorLawR24.source(kind),1),1));
                long[] fees=costs(7000,10000,s,inputs);
                assertEquals(14,fees.length);
                long total=0,max=0;
                for(long x:fees){
                    assertTrue(kind+" "+x,x>0&&x<=budget().sliceCostUnits);
                    total+=x;max=Math.max(max,x);
                }
                var paid=budget();
                assertTrue(reserve(paid,fees,new LinkedHashMap<>(),false));
                assertEquals(total,paid.spentThisGeneration());
                var crossed=new CreationBudgetR31(2,total,max-1);
                assertFalse(reserve(crossed,fees,new LinkedHashMap<>(),false));
                assertEquals(0,crossed.spentThisGeneration());
                assertEquals(FactorLawR24.tensor(kind)?21:19,controls(kind).size());
                int group=0;for(Cut cut:controls(kind)){
                    assertTrue(group(cut,true)>=group);
                    group=group(cut,true);
                }
                assertEquals(3,group);
            }
        }
    }
    @Test public void issuerReaderAndIndependentAdmissionMustAgreeOnEveryFoldAndEveryArm(){
        int gen=1;
        var d=ReplayDatasetR27.synthetic(3400,45,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var first=TensorStudyR24Test.donors(c);
            var paper=new LinkedHashMap<String,Object>();
            paper.put(PREVIOUS,carry(first,c,gen,BUILD));
            var paid=budget();var issued=new ArrayList<EvolutionLoopR27.Pending>();
            for(String kind:FactorLawR24.PROGRAMS){
                var p=propose(c,gen,6,kind,paid,paper);
                assertNotNull(kind,p);
                assertEquals(p.meta.parents.size(),admitted(reopened(paper),p,c,gen,6,paid).length);
                var train=(List<?>)read(paper,KEY+kind).get("train");
                assertEquals(p.meta.parents.size()+2,train.size());
                assertEquals("NO_RULES",((Map<?,?>)train.get(1)).get("reference"));
                issued.add(JointStudyR24Test.record(c,p));
            }
            measure(paper,issued,c);
            ResearchSheetR24.seal(paper);
            String text=ResearchSheetR24.read(reopened(paper),gen,d.datasetHash);
            assertTrue(text.contains("递归分支")&&text.contains("去条件树"));
            for(var child:issued){
                String kind=child.spec.ast.op;var rec=read(paper,PAIR+kind);
                var tests=(List<?>)rec.get("controls");
                assertEquals(child.spec.meta.parents.size()+controls(kind).size(),tests.size());
                assertEquals(Boolean.FALSE,rec.get("formal"));
                assertEquals(Boolean.FALSE,rec.get("passed"));
                assertNotNull(inspect(reopened(paper),child,c,gen,6,paid));
                var clone=reopened(paper);
                var evidence=read(read(read(clone,PAIR+kind),"learning"),"factors");
                evidence.put("program","(9/9+(4/1+..)(2/2-..))");
                ResearchSheetR24.seal(clone);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(clone,gen,d.datasetHash));
                var fake=reopened(paper);
                read(read(read(fake,KEY+kind),"learning"),"factors").remove("search");
                assertNull(admitted(fake,child.spec,c,gen,6,paid));
                var gone=reopened(paper);
                read(read(gone,PAIR+kind),"learning").remove("factors");ResearchSheetR24.seal(gone);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(gone,gen,d.datasetHash));
            }
        }
    }
}
