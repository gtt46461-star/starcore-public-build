package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.WinEnvelopeR24.*;

public final class WinEnvelopeR24Test {
    @Test public void chartAndSelectionExplainIdenticalThresholdsWithoutRounding(){
        var thin=new WinEnvelopeR24();interval(thin,249,165);
        assertTrue(thin.progress(249,165).contains("还需 1 次"));
        for(int[] pair:new int[][]{{44,47},{43,45},{44,48},{43,44},{50,50},{63,64}}){
            int sum=pair[0]+pair[1];
            var tape=new WinEnvelopeR24();for(int n:pair)interval(tape,125,n);
            String detail=tape.progress(250,sum);
            assertTrue(detail.contains("相邻两段各 125 次"));
            assertEquals(tape.review(250,sum).passed(),detail.contains("各段达到"));
            if(sum<88)assertTrue(detail.contains("总体不足"));
            else if(pair[0]<44)assertTrue(detail.contains("有一段不足"));
            else if(pair[1]-pair[0]>3)assertTrue(detail.contains("达到或超过"));
        }
    }
    static void interval(WinEnvelopeR24 tape,int length,int count){
        for(int i=0;i<length;i++)tape.add((i+1)*count/length>i*count/length);
    }
    static WinEnvelopeR24.Evidence compare(int a,int b){
        var w=new WinEnvelopeR24();
        interval(w,125,a);interval(w,125,b);
        return w.review(250,a+b);
    }
    @Test public void integerBandEdgesAndV1FloorAreDistinct(){
        assertEquals("PASS",QualityDecisionR24.point(250,85));
        assertEquals("OVERALL_BELOW_35",compare(42,43).reason);
        assertEquals("WINDOW_BELOW_35",compare(43,47).reason);
        assertEquals("SPREAD_AT_LEAST_3",compare(45,49).reason);
        assertTrue(compare(44,47).passed());
        assertEquals(35,compare(44,47).facts.get("sustainedTier"));
        assertEquals(40,compare(50,51).facts.get("sustainedTier"));
        assertEquals(50,compare(63,63).facts.get("sustainedTier"));
        assertEquals(0,spread(360,390,1000));
        assertEquals(3,spread(360,389,1000));
        assertEquals(2,spread(360,370,1000));
        assertEquals(1,spread(360,369,1000));
        assertEquals(35,tier(350,1000));assertEquals(0,tier(349,1000));
        assertEquals(50,tier(Long.MAX_VALUE,Long.MAX_VALUE));
    }
    @Test public void longWindowVetoSurvivesCompactionAndRestoration(){
        var tape=new WinEnvelopeR24();
        interval(tape,125,80);interval(tape,1000,500);interval(tape,1000,400);
        var a=tape.review(2125,980);
        assertEquals("SPREAD_AT_LEAST_3",a.reason);
        assertEquals(4,((List<?>)a.facts.get("pairs")).size());
        assertEquals(2000,tape.tape().length());
        var b=new WinEnvelopeR24();b.restore(tape.tape(),2125,980);
        assertEquals(tape.description(),b.description());
        assertEquals(JsonR27.write(a.facts),JsonR27.write(b.review(2125,980).facts));
        assertThrows(IllegalArgumentException.class,()->b.restore(tape.tape(),2125,400));
        assertThrows(IllegalArgumentException.class,()->b.restore("_",1,0));
        assertThrows(IllegalArgumentException.class,()->b.restore("HL",3,1));
    }
    @Test public void missingActsNeverCountAsLossesOrCompleteAWindow(){
        var w=new WinEnvelopeR24();interval(w,249,180);
        assertFalse(w.review(249,180).passed());
        assertTrue(w.description().contains("至少需 250"));
        assertEquals("NEED_250_VERIFIED_ACTS",w.review(249,180).reason);
    }
}
