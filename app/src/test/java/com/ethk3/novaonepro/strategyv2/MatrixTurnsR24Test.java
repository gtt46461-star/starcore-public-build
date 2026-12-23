package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixWarmR24Test.*;
import static com.ethk3.novaonepro.strategyv2.BoardSpectrumR24Test.spec;
import static com.ethk3.novaonepro.strategyv2.BoardSpectrumR24.*;

public final class MatrixTurnsR24Test {
    @Test public void priorityIsBoundToTheRequestAndFamilySpawnsDoNotBuyTurns(){
        var work=new LinkedHashMap<String,MatrixWarmR24.Request>();
        for(int i=0;i<18;i++)work.put("A"+i,new MatrixWarmR24.Request(spec(CYCLE)));
        work.put("B",new MatrixWarmR24.Request(spec(ORDER)));
        var turns=new MatrixTurnsR24(work,4);
        String a=turns.next();
        assertTrue(a.startsWith("A"));
        assertThrows(IllegalStateException.class,turns::next);
        turns.close(100,true);
        assertEquals("B",turns.next());turns.close(30,true);
        // Cumulative family time remains charged if the caller yields.
        turns=new MatrixTurnsR24(work,4);
        assertEquals("B",turns.next());turns.close(80,true);
        String b=turns.next();assertTrue(b.startsWith("A"));assertNotEquals(a,b);
        turns.close(100,true);
        work.get(a).cost.first=true;
        turns=new MatrixTurnsR24(work,4);
        assertEquals(a,turns.next());turns.close(100,false);assertEquals("B",turns.next());
        var reached=new HashSet<String>();
        for(int i=0;i<36;i++){
            var clean=new TreeMap<String,MatrixWarmR24.Request>();
            work.forEach((name,r)->clean.put(name,new MatrixWarmR24.Request(spec(name.equals("B")?ORDER:CYCLE))));
            reached.add(new MatrixTurnsR24(clean,3330+i).next());
        }
        assertEquals(work.keySet(),reached);
    }

    @Test public void twoDifferentPosteriorLawsUseTheSameShiftAndMeetEveryFrozenBit(){
        int n=870;
        var history=TriplePolicyR24Test.changes(n+1,0,500,-1,8953);
        var d=subset(history,0,n,260,-1);
        var e=subset(history,0,n+1,260,-1);
        var formulas=List.of(spec(CYCLE),spec(ORDER));
        try(var owner=new MatrixWarmR24();var prior=new FeatureCacheR27(slot(d));var active=new FeatureCacheR27(slot(e))){
            owner.bind(d,prior,"abi|3");
            for(var formula:formulas)ReplayEvaluatorR27.predictNext(formula,prior,1.,owner);
            int quantum=MatrixTurnsR24.PAGE;
            assertEquals(2*quantum,owner.stage(2*quantum,()->false));
            owner.bind(e,active,"abi|3");
            for(var formula:formulas){
                var hot=new BoardFieldR24.Frame[1];var cold=new BoardFieldR24.Frame[1];
                double[] a=ReplayEvaluatorR27.predictNext(formula,active,1.,owner,null,hot);
                assertEquals(quantum,stat(owner,"lastReused"));
                double[] b=ReplayEvaluatorR27.predictNext(formula,active,1.,null,null,cold);
                assertArrayEquals(a,b,0.);assertNotNull(hot[0]);assertNotNull(cold[0]);
                assertArrayEquals(BoardOriginalR24.pack(cold[0]),BoardOriginalR24.pack(hot[0]));
                int t=active.data.size()-1;
                var all=ReplayEvaluatorR27.run(formula,active,active.data.draws,1.,0,t+1);
                assertFalse(all.skipped[t]);assertEquals(all.at(t),(int)a[14]);
                assertEquals(all.act[t],a[13]==1);
                assertArrayEquals(all.lastProbs,Arrays.copyOf(a,10),0.);
                for(int j=0;j<3;j++)assertEquals(all.k3[t*3+j],(int)a[10+j]);
            }
            assertEquals(2,stat(owner,"resumed"));
        }
    }
    @Test public void noVotesAreNeededBeforeTheTargetButEveryScoreAndClockIsRetained(){
        var p=spec(CYCLE);
        var a=new ReplayEvaluatorR27.SelectorStateR31(p);
        var b=new ReplayEvaluatorR27.SelectorStateR31(p);
        var rng=new Random(83);
        for(int i=0;i<5800;i++){
            double mass=i%11==0?1.+1.e-13:i%5==0?.37:rng.nextDouble();
            long at=17700L+i+i/13;
            a.scorePrefix(at,mass);b.step(at,mass);
            if(i%19==0){
                assertEquals(a.step(at+1,.37),b.step(at+1,.37));
                assertArrayEquals(a.ring,b.ring,0.);
                assertEquals(a.head,b.head);assertEquals(a.filled,b.filled);
                ++i;
            }
        }
        for(var invalid:new double[]{Double.NaN,1.1,-.01,Double.POSITIVE_INFINITY}){
            assertThrows(IllegalArgumentException.class,()->a.scorePrefix(30000,invalid));
            assertThrows(IllegalArgumentException.class,()->b.step(30000,invalid));
        }
        assertThrows(IllegalArgumentException.class,()->a.scorePrefix(200,.31));
        assertThrows(IllegalArgumentException.class,()->b.step(200,.31));
        var blocked=new ReplayEvaluatorR27.SelectorStateR31(BoardMatchedR24Test.matched(
                BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE|BoardRoutingR24.MARK)));
        assertThrows(IllegalArgumentException.class,()->blocked.scorePrefix(200,.31));
    }
}
