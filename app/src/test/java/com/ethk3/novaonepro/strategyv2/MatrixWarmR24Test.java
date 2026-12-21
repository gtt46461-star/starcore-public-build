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
}
