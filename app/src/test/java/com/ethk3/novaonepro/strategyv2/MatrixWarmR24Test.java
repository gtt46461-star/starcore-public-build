package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24Test.series;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.changes;

/** The actual scorer, real rolling length and gate inputs. Artificial
 * response laws here test invariants, never independent performance. */
public final class MatrixWarmR24Test {
    static PolicySpecR27 transport(String op){
        return new PolicySpecR27(ActionSetR24Test.model(op),1,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,
                IdeaFamilyR27.meta("I13",ActionStudyR24.operator(op),1,1,"controlled"));
    }
    @Test public void positionResidualsKeepDelayedTicketsAfterEvictionAndReportTheSameWindow(){
        int n=RuntimeR27.DATASET_ROWS;
        var data=changes(n+1,0,n/2,-1,6789);
        for(int late:new int[]{n-3,-1})for(String op:List.of(ActionSetR24.INNOVATION,ActionSetR24.RESPONSE)){
            var d=subset(data,0,n,late,-1);var e=subset(data,1,n+1,late,-1);
            var p=transport(op);
            try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
                owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
                assertEquals(565,owner.stage(565,()->false));
                assertEquals(n-1-565,owner.stage(Long.MAX_VALUE,()->false));
                owner.bind(e,after,"abi|1");
                var cold=new ForecastWindowR24.Capture();var warm=new ForecastWindowR24.Capture();
                long start=System.nanoTime();
                var a=ReplayEvaluatorR27.predictNext(p,after,1.,null,cold);
                long second=System.nanoTime();
                var b=ReplayEvaluatorR27.predictNext(p,after,1.,owner,warm);
                long finish=System.nanoTime();
                assertEquals(14,a.length);assertEquals(14,b.length);
                for(int i=0;i<a.length;i++)assertEquals("field "+i,Double.doubleToLongBits(a[i]),Double.doubleToLongBits(b[i]));
                assertEquals(n-1,stat(owner,"consumedRows"));
                // With the delayed disclosure the third-place tie is real.
                // Neither route can assign the tied seat or publish a window.
                if(late>=0){
                    for(double v:a)assertTrue(Double.isNaN(v));
                    assertNull(cold.frame);assertNull(warm.frame);continue;
                }
                assertTrue(Double.isFinite(a[0]));
                if(ActionSetR24.RESPONSE.equals(op)){
                    assertNotNull(cold.frame);assertNotNull(warm.frame);
                    assertEquals(JsonR27.write(cold.frame.facts()),JsonR27.write(warm.frame.facts()));
                }else{assertNull(cold.frame);assertNull(warm.frame);}
                System.out.println("WARM HOST_SYNTHETIC "+op+" rows="+n+" coldNanos="+(second-start)
                        +" warmNanos="+(finish-second)+" carried="+stat(owner,"lastReused"));
            }
        }
    }
    @Test public void eitherChangedParentInvalidatesTheEntireResponseState(){
        var e=changes(613,0,311,-1,901);var d=subset(e,0,612,-1,-1);var p=transport(ActionSetR24.RESPONSE);
        for(int i=0;i<2;i++){
            var leaf=p.ast.kids[i];
            try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
                owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
                assertEquals(555,owner.stage(555,()->false));
                var original=after.leaf(leaf.op,p.position,leaf.ints[0],leaf.ints.length>1?leaf.ints[1]:0).clone();
                original[4009]=29.;
                after.override(leaf.op,(f,tp,a,b)->original.clone());
                owner.bind(e,after,"abi|1");
                equal(p,after,owner);
                assertEquals(1,stat(owner,"invalidated"));
                assertEquals(0,stat(owner,"resumed"));assertEquals(0,stat(owner,"consumedRows"));
            }
        }
    }
    @Test public void abortedParentNeverPublishesAPartialFitButACompletedPrefixCanResume(){
        var e=changes(1029,0,512,-1,697);var d=subset(e,0,1028,-1,-1);
        var p=transport(ActionSetR24.RESPONSE);
        try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
            owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
            int[] calls={0};
            assertEquals(0,owner.stage(922,()->++calls[0]>3));
            assertEquals(1,stat(owner,"deferred"));
            CooperativeContinuationR26.poll();
            assertEquals(913,owner.stage(913,()->false));
            owner.bind(e,after,"abi|1");
            equal(p,after,owner);
            assertEquals(1,stat(owner,"resumed"));assertEquals(913,stat(owner,"lastReused"));
            equal(p,after,owner);assertEquals(0,stat(owner,"lastReused"));
        }
    }
    static PolicySpecR27 destination(){
        var p=RetiredQuestionR24Test.base(1.);
        return p.withAst(PolicyAstR27.op(RankDestinationR24.OP,p.ast),p.meta);
    }
    @Test public void correctedOrDelayedDisagreementNeverReusesTheWrongWindow(){
        int n=RuntimeR27.DATASET_ROWS;
        var rows=StateMatchR24Test.data(n+1,0,false,-1,-1).withDraws(PathTransferR24Test.lateral(n+1).draws);
        int pending=n-3;
        var d=subset(rows,0,n,pending,-1);
        for(int correction:new int[]{-1,743}){
            var next=subset(rows,1,n+1,pending,correction);
            var p=OrthogonalPathR24Test.policy(OrthogonalPathR24.VOTE_ORBIT,1,2);
            try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(next))){
                owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
                assertEquals(389,owner.stage(389,()->false));
                assertEquals(n-1-389,owner.stage(Long.MAX_VALUE,()->false));
                owner.bind(next,after,"abi|1");
                equal(p,after,owner);
                assertEquals(correction<0?n-1:0,stat(owner,"consumedRows"));
                assertEquals(correction<0?0:1,stat(owner,"invalidated"));
                assertEquals(0,stat(owner,"deferred"));
            }
        }
    }
    @Test public void conditionalMatricesResumeOnEveryPendingLabelAndRejectStaleDraws(){
        int n=RuntimeR27.DATASET_ROWS;
        var all=StateMatchR24Test.data(n+1,0,false,-1,-1).withDraws(PathTransferR24Test.lateral(n+1).draws);
        var d=subset(all,0,n,n-4,-1);var e=subset(all,1,n+1,n-4,-1);
        var revised=subset(all,1,n+1,n-4,702);
        var p=OrthogonalPathR24Test.policy(OrthogonalPathR24.ROW_ORDER,1,2);
        for(int mode=0;mode<3;mode++){
            var next=mode==2?revised:e;
            try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(next))){
                owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
                assertEquals(0,owner.stage(800,()->true));
                assertEquals(807,owner.stage(807,()->false));
                if(mode!=1)assertEquals(n-1-807,owner.stage(Long.MAX_VALUE,()->false));
                owner.bind(next,after,"abi|1");
                equal(p,after,owner);
                assertEquals(mode==2?0:mode==1?807:n-1,stat(owner,"consumedRows"));
                assertEquals(mode==2?1:0,stat(owner,"invalidated"));
                assertEquals(mode==2?0:1,stat(owner,"resumed"));
                assertEquals(0,stat(owner,"deferred"));
            }
        }
    }
    @Test public void conditionalMatrixWarmStateIsNotSharedWithItsControlOrOtherPrograms(){
        int n=1180;
        var all=StateMatchR24Test.data(n+1,0,false,-1,-1).withDraws(PathTransferR24Test.lateral(n+1).draws);
        var d=subset(all,0,n,-1,-1);
        var p=OrthogonalPathR24Test.policy(OrthogonalPathR24.ROW_REWIRE,1,2);
        var control=OrthogonalPathR24Test.policy(OrthogonalPathR24.REWIRE,1,2);
        var other=OrthogonalPathR24Test.policy(OrthogonalPathR24.ROW_REWIRE,2,3);
        try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(all))){
            owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
            assertEquals(n,owner.stage(Long.MAX_VALUE,()->false));
            owner.bind(all,after,"abi|1");
            ReplayEvaluatorR27.predictNext(control,after,1.,owner);
            ReplayEvaluatorR27.predictNext(other,after,1.,owner);
            assertEquals(0,stat(owner,"resumed"));
            try(var direct=PolicyAstR27.evalRealtimeScopedR31(p.ast,after,p.position);var staged=owner.input(p,after)){
                for(int i=0;i<(n+2)*10;i++)
                    assertEquals(Double.doubleToLongBits(direct.at(i)),Double.doubleToLongBits(staged.at(i)));
            }
            assertEquals(n,stat(owner,"consumedRows"));
            assertEquals(1,stat(owner,"resumed"));
        }
    }
    @Test public void jointAssignmentEvictsOneRowAndResumesDelayedTrainingExactly(){
        int n=RuntimeR27.DATASET_ROWS;
        var all=changes(n+1,0,2980,-1,4759);
        var d=subset(all,0,n,n-3,-1);var e=subset(all,1,n+1,n-3,-1);
        var p=destination();
        try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
            owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
            assertEquals(819,owner.stage(819,()->false));
            assertEquals(n-1-819,owner.stage(Long.MAX_VALUE,()->false));
            owner.bind(e,after,"abi|1");
            // Compare the full clock inputs, including the embargoed row,
            // since the last score alone cannot prove an equal calendar.
            try(var direct=PolicyAstR27.evalRealtimeScopedR31(p.ast,after,p.position);
                var staged=owner.input(p,after)){
                for(int i=0;i<(n+1)*10;i++)
                    assertEquals("row "+i/10,Double.doubleToLongBits(direct.at(i)),Double.doubleToLongBits(staged.at(i)));
            }
            assertEquals(n-1,stat(owner,"consumedRows"));
            assertEquals(1,stat(owner,"resumed"));
            // With this embargo the conditional-transition parent restarted
            // and has no evidence for this key yet. Do not invent a top 3.
            var fresh=ReplayEvaluatorR27.predictNext(p,after,1.,owner);
            for(double x:fresh)assertTrue(Double.isNaN(x));
            assertEquals(0,stat(owner,"lastReused"));
        }
    }
    @Test public void assignmentRejectsModifiedParentEvenIfRawWindowAndScopeStillMatch(){
        var e=changes(1101,0,450,-1,931);var d=subset(e,0,1100,-1,-1);
        var p=destination();
        try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
            owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
            assertEquals(974,owner.stage(974,()->false));
            var original=after.leaf("crosscond",p.position,2,0).clone();
            original[5630]=29.;
            after.override("crosscond",(f,tp,a,b)->original.clone());
            owner.bind(e,after,"abi|1");
            equal(p,after,owner);
            assertEquals(1,stat(owner,"invalidated"));
            assertEquals(0,stat(owner,"resumed"));
            assertEquals(0,stat(owner,"consumedRows"));
        }
    }
    @Test public void assignmentReturnsIdenticalFourteenLiveFieldsAfterAFullShift(){
        int n=RuntimeR27.DATASET_ROWS;
        var all=changes(n+1,0,2980,-1,4759);
        var d=subset(all,0,n,-1,-1);var e=all.tail(n);
        var p=destination();
        try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
            owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
            assertEquals(n-1,owner.stage(Long.MAX_VALUE,()->false));
            owner.bind(e,after,"abi|1");
            equal(p,after,owner);
            assertEquals(1,stat(owner,"resumed"));
            assertEquals(n-1,stat(owner,"lastReused"));
        }
    }
    @Test public void assigningStopsDuringParentAndCanRestartWithPartialHistory(){
        var e=changes(1831,0,1250,-1,935);var d=subset(e,0,1830,-1,-1);
        var p=destination();
        try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
            owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
            int[] calls={0};
            assertEquals(0,owner.stage(1000,()->++calls[0]>3));
            assertEquals(1,stat(owner,"deferred"));
            CooperativeContinuationR26.poll();
            assertEquals(1200,owner.stage(1200,()->false));
            owner.bind(e,after,"abi|1");
            equal(p,after,owner);
            assertEquals(1,stat(owner,"resumed"));
            assertEquals(1200,stat(owner,"lastReused"));
        }
    }
    static PolicySpecR27 formula(String op,int pos){
        var m=IdeaFamilyR27.meta("I05","R24_MATRIX_TEST",0,32,"双窗口先行运算");
        var s=new PolicySpecR27(series(op,10,100),pos,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,m);
        var logic=new RuleProgramR24(new int[]{RuleProgramR24.compare(RuleProgramR24.TEST,0,8,0),-1,-2});
        return DEEP.equals(op)?s.withProgram(logic,.39,m):s;
    }
    static ReplayDatasetR27 slot(ReplayDatasetR27 d){
        return d.append(new ReplayDatasetR27.Row("PLACEHOLDER",d.ordinals[d.size()-1]+1,
                new int[]{1,2,3,4,5,6,7,8,9,10}));
    }
    static ReplayDatasetR27 subset(ReplayDatasetR27 d,int start,int end,int late,int change){
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=start;i<end;i++){
            int[] draw=d.draws[i].clone();
            if(i==change){int v=draw[3];draw[3]=draw[7];draw[7]=v;}
            long known=i==late?d.openTimeR31[d.size()-2]+900L:d.knownAtR31[i];
            rows.add(new ReplayDatasetR27.Row(d.issues[i],d.ordinals[i],draw,d.openTimeR31[i],known,
                    d.readerAbiR31[i],d.knowledgeScopeR31[i]));
        }
        return ReplayDatasetR27.of(rows);
    }
    static long stat(MatrixWarmR24 cache,String key){
        return ((Number)cache.snapshot().get(key)).longValue();
    }
    static void equal(PolicySpecR27 p,FeatureCacheR27 f,MatrixWarmR24 cache){
        long start=System.nanoTime();
        var direct=ReplayEvaluatorR27.predictNext(p,f,1.);
        long next=System.nanoTime();
        var staged=ReplayEvaluatorR27.predictNext(p,f,1.,cache);
        long done=System.nanoTime();
        assertTrue(Double.isFinite(direct[0]));
        assertEquals(14,direct.length);
        for(int i=0;i<14;i++)assertEquals("field "+i,Double.doubleToLongBits(direct[i]),Double.doubleToLongBits(staged[i]));
        System.out.println("WARM HOST_SYNTHETIC "+p.ast.op+" rows="+(f.data.size()-1)
                +" coldNanos="+(next-start)+" warmNanos="+(done-next)+" carried="+stat(cache,"lastReused"));
    }
    @Test public void fullHotTableEvictsExactlyTheOutgoingObservationBeforeTraining(){
        int n=RuntimeR27.DATASET_ROWS;
        var data=changes(n+1,0,2800,-1,8985);
        var d=subset(data,0,n,-1,-1);var e=data.tail(n);
        try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
            owner.bind(d,before,"abi|1");
            for(String law:LAWS)ReplayEvaluatorR27.predictNext(formula(law,10),before,1.,owner);
            assertEquals(0,owner.stage(800,()->true));
            assertEquals(759,owner.stage(759,()->false));
            assertEquals(LAWS.size()*(n-1)-759,owner.stage(Long.MAX_VALUE,()->false));
            assertEquals(0,owner.stage(Long.MAX_VALUE,()->false));
            owner.bind(e,after,"abi|1");
            for(String law:LAWS)equal(formula(law,10),after,owner);
            assertEquals(LAWS.size(),stat(owner,"resumed"));
            assertEquals(LAWS.size()*(n-1),stat(owner,"consumedRows"));
            // Single-use. A repeated call is a full ordinary evaluation.
            equal(formula(DEEP,10),after,owner);
            assertEquals(LAWS.size()+1,stat(owner,"cold"));
            assertEquals(0,stat(owner,"lastReused"));
            assertEquals(0,stat(owner,"invalidated"));
        }
    }
    @Test public void midnightAndUnreadLabelSurviveAResumeAcrossBothKindsOfCut(){
        int n=1450;
        var full=changes(n+1,0,930,300,883);
        assertEquals("202001021440",full.issues[n-1]);
        assertEquals("202001030001",full.issues[n]);
        for(int rows:new int[]{1103,n}){
            var d=subset(full,0,n,n-7,-1);var e=subset(full,0,n+1,n-7,-1);
            var p=formula(DEEP,10);
            try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
                owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
                assertEquals(rows,owner.stage(rows,()->false));
                owner.bind(e,after,"abi|1");
                equal(p,after,owner);
                assertEquals(rows,stat(owner,"consumedRows"));
                assertEquals(1,stat(owner,"resumed"));
            }
        }
    }
    @Test public void correctedNumberDisclosureOrScopeDiscardsTheOldOptimizer(){
        var full=changes(401,0,401,-1,331);
        var p=formula(MEMORY,10);
        for(int variant=0;variant<3;variant++){
            var d=subset(full,0,400,-1,-1);
            var e=subset(full,0,401,variant==1?300:-1,variant==0?227:-1);
            try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
                owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
                assertEquals(400,owner.stage(1000,()->false));
                owner.bind(e,after,variant==2?"abi|2":"abi|1");
                assertEquals(1,stat(owner,"invalidated"));
                equal(p,after,owner);assertEquals(0,stat(owner,"resumed"));assertEquals(2,stat(owner,"cold"));
            }
        }
    }
    @Test public void noScopeLeakageNoOtherPositionAndNoExposureOfUnseenRows(){
        var e=changes(440,0,400,-1,9193);var d=subset(e,0,439,-1,-1);
        var p=formula(DEEP,10);
        try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
            owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
            Integer previous=ReplayEvaluatorR27.enterEvolutionR30(111);
            try{
                assertThrows(IllegalStateException.class,()->owner.stage(123,()->false));
                assertThrows(IllegalStateException.class,()->ReplayEvaluatorR27.predictNext(p,before,1.,owner));
            }finally{ReplayEvaluatorR27.leaveEvolutionR30(previous);}
            int[] calls={0};
            int partial=owner.stage(450,()->++calls[0]>6);
            assertTrue(partial>0&&partial<439);
            owner.bind(e,after,"abi|1");
            equal(formula(DEEP,8),after,owner);
            assertEquals(0,stat(owner,"resumed"));
            equal(p,after,owner);assertEquals(partial,stat(owner,"consumedRows"));
            owner.close();owner.close();
            assertEquals(0,owner.stage(1000,()->false));
        }
    }

    @Test public void oversizedFirstRequestDoesNotStrandSmallerBoardOrItsDelayedReceipt(){
        int n=480;
        var full=changes(n+1,0,241,-1,191);
        var d=subset(full,0,n,200,-1);
        var e=subset(full,0,n+1,200,-1);
        var light=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,1);
        var b=BoardFieldR24Test.contract(BoardProgramR24.RELATION,2,4);
        var heavy=BoardProgramR24.policy(BoardBlendR24.contest(light.ast,b.ast),
                IdeaFamilyR27.meta("I11","PAIR",2,1,"large",light.policyHash(),b.policyHash()));
        var budget=MatrixCommonR24Test.budget(28);
        var shared=new SharedFeatureStoreR31(budget,262144L);
        long common=(2L<<20)+512L*n+80L*(n+2)+(512L<<10);
        var cost=new BoardFieldR24.WindowCost(d,n);
        assertTrue(common+cost.bytes(heavy.ast)>budget.heapLimitR24()/8);
        assertTrue(common+cost.bytes(light.ast)<budget.heapLimitR24()/8);
        assertEquals(BoardFieldR24.bytes(light.ast,d,n),cost.bytes(light.ast));
        assertEquals(BoardFieldR24.bytes(heavy.ast,d,n),cost.bytes(heavy.ast));
        try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d),4,budget,shared);
                var after=new FeatureCacheR27(slot(e),4,budget,shared)){
            owner.bind(d,before,"abi|9");
            ReplayEvaluatorR27.predictNext(heavy,before,1.,owner);
            ReplayEvaluatorR27.predictNext(light,before,1.,owner);
            assertEquals(134,owner.stage(134,()->false));
            assertEquals(n-134,owner.stage(Long.MAX_VALUE,()->false));
            assertEquals(2,stat(owner,"deferred"));
            owner.bind(e,after,"abi|9");
            var cold=new BoardFieldR24.Frame[1];var warm=new BoardFieldR24.Frame[1];
            var a=ReplayEvaluatorR27.predictNext(light,after,1.,null,null,cold);
            var v=ReplayEvaluatorR27.predictNext(light,after,1.,owner,null,warm);
            assertArrayEquals(a,v,0.);assertNotNull(cold[0]);assertNotNull(warm[0]);
            assertArrayEquals(cold[0].values,warm[0].values,0.);
            assertArrayEquals(cold[0].mixture,warm[0].mixture,0.);
            assertArrayEquals(cold[0].merit,warm[0].merit,0.);
            assertArrayEquals(cold[0].masks,warm[0].masks);
            assertEquals(n,stat(owner,"consumedRows"));assertEquals(1,stat(owner,"resumed"));
            var fallback=ReplayEvaluatorR27.predictNext(heavy,after,1.,owner);
            assertArrayEquals(ReplayEvaluatorR27.predictNext(heavy,after,1.),fallback,0.);
            assertEquals(1,stat(owner,"resumed"));
        }
        assertEquals(0,budget.explicitOwnerLeaseCountR31());
    }
}
