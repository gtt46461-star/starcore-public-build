package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CircuitTimingR24.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeNetworkR24.Receipt;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;

public final class CircuitTimingR24Test {
    static Receipt receipt(boolean signal){
        var r=new Receipt();r.mask=7;
        double before=signal?.40:.48,after=signal?.75:.32;
        for(int i=0;i<K;i++){
            r.original[i]=i<3?before/3.:(1.-before)/7.;
            r.p[i]=i<3?after/3.:(1.-after)/7.;
        }
        return r;
    }
    static void improve(CircuitTimingR24 price,boolean favorable){
        var order=new int[K];int issued=0;
        for(int j=0;j<640;j++){
            // A deliberately late outcome. The first 50 issues are
            // blocked by the production score-only calendar itself.
            var a=new Note();boolean signal=j%4==2;
            var r=receipt(signal);
            if(!signal&&j%4!=0){
                Arrays.fill(r.original,.69/7.);Arrays.fill(r.original,0,3,.31/3.);
            }
            boolean use=price.choose(200+j,r,a,order);
            if(j<50)assertFalse(a.actual||a.raw||a.corrected||use);
            if(use)issued++;
            price.settle(a,r,signal==favorable?1:9);
        }
        if(favorable)assertTrue(issued>100);else assertEquals(0,issued);
    }
    @Test public void bothCalendarsHaveToPayAndRetiredReceiptsCannotFundTheNextClock(){
        var t=new CircuitTimingR24();
        improve(t,false);
        assertEquals(0,t.adoptions);assertTrue(t.proposals>0);
        t.clear();improve(t,true);
        assertTrue(t.won+t.avoided>0&&t.lost+t.wrong==0);
        var stale=new Note();var r=receipt(true);
        t.choose(842,r,stale,new int[K]);t.restart();
        int n=t.learned;
        t.settle(stale,r,1);assertEquals(n,t.learned);assertFalse(t.eligible());t.facts();
    }
    @Test public void actualQuantileMatchesTheExactEmittedDistributionAcrossDelaysAndAGap(){
        int n=1100;
        var d=CircuitPolicyR24Test.planted(n,698,646,n,814,17,0);
        for(String op:List.of(CYCLE,SWAP)){
            var s=new PolicySpecR27(ast(op,CircuitPolicyR24Test.sample()),2,PolicySpecR27.Rule.SCORE_QUANTILE,
                    0,.30,1,false,0,0,IdeaFamilyR27.meta("I05","TIMING",0,0,"paired"));
            var audit=new CircuitPolicyR24.Audit();
            var reader=new CircuitPolicyR24(s.ast,2,CircuitPolicyR24.Cut.FULL,audit);
            var clock=new Clock(d);var result=new double[n*K];Arrays.fill(result,Double.NaN);
            var cursor=new ReplayEvaluatorR27.SelectorStateR31(s);
            for(int i=0;i<n;i++){
                reader.step(clock,clock.advance(i),d.draws,result);
                cursor.beginRow(d,i);
                var note=reader.tickets[i%CircuitPolicyR24.WAIT].timing;
                if(Double.isNaN(result[i*K]))continue;
                var p=Arrays.copyOfRange(result,i*K,i*K+K);
                assertTrue(note.valid);
                assertEquals(cursor.step(d.ordinals[i],mass(p,new int[K]),p),note.actual);
            }
            audit.finish(reader.count,reader.trial);
            assertEquals(audit.issued,audit.timing.comparison);
            assertTrue(audit.delayed>0&&audit.timing.targeted>0);
            audit.timing.facts();
        }
    }
}
