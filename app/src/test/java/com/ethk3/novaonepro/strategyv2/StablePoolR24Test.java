package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.StablePoolR24.*;

public class StablePoolR24Test {
    static String h(String name){return StatsR27.sha256(name);}
    static String times(int n,String part){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<n;i++)b.append(part);
        return b.toString();
    }
    static Entry entry(String id,String tail,double log,long hits,long acts,double ece,long longest){
        var e=new CertificateGateR27.Evidence();
        e.policyHash=h(id);e.sequentialState=SequentialQualificationR27.QUALIFIED;e.abiEquivalent=true;
        e.ece=ece;e.calibrationQuality=CertificateGateR27.calibrationQuality(ece);e.worstBlock=.37;
        e.pairedLcbVsI00=.013;e.pairedLcbVsNull=.012;e.logE=log;e.acts=acts;e.hits=hits;
        e.maxLosingStreak=new Span(tail,720).worst;
        return new Entry(e,22070,1440,tail,.211+ece,longest,11,h(id+"cert"),h(id+"tip"),h(id+"exec"));
    }
    static Entry base(){return entry("base",times(60,"HHLL________"),150,288,600,.015,5);}
    static Entry stronger(){return entry("better",times(80,"HLHLHLHLL"),60,613,1400,.01,4);}
    @Test public void lowerRateButHigherNetAndNoWorseDownsideBeatsNominalWinner(){
        var b=base();var x=stronger();
        var p=new StablePoolR24(b.through,b.e.policyHash);p.remember(b);p.remember(x);
        assertTrue(x.e.hits/(double)x.e.acts<b.e.hits/(double)b.e.acts);
        assertTrue(x.window[3].net>b.window[3].net);
        var d=p.decide(Arrays.asList(x.e,b.e));
        assertEquals(b.e.policyHash,d.record.get("v1"));
        assertEquals(x.e.policyHash,d.choice);assertEquals("STABLE_GAIN",d.record.get("result"));
        assertEquals(720,((Map<?,?>)d.record.get("gain")).get("matched"));
        assertEquals(JsonR27.write(d.record),JsonR27.write(p.decide(Arrays.asList(b.e,x.e)).record));
        assertTrue(p.matches(x.e,x.digest));assertFalse(p.matches(x.e,b.digest));
        assertFalse(p.matches(stronger().e,x.digest));
        assertEquals(b.e.policyHash,p.decide(Collections.singletonList(b.e)).choice);
        assertEquals(x.e.policyHash,p.decide(Collections.singletonList(x.e)).choice);
        assertNull(p.decide(Collections.emptyList()).choice);
    }
    @Test public void strictNoDegradationAndStatisticalTieKeepAValidIncumbent(){
        var b=base();
        var noisy=entry("rare",times(60,"HHLL________"),300,325,600,.008,4);
        var loose=entry("badforecast",stronger().tape,320,613,1400,.016,4);
        var risky=entry("late",times(79,"HLHLHLHLL")+"HHHHLLLHL",450,614,1400,.01,5);
        assertEquals("NO_ROBUST_PAIRED_GAIN",new Comparison(noisy,b,3).reason);
        assertEquals("WEAKER_CALIBRATION",new Comparison(loose,b,3).reason);
        assertTrue(new Comparison(risky,b,3).reason.startsWith("HIGHER_DOWNSIDE"));
        var p=new StablePoolR24(b.through,b.e.policyHash);
        for(Entry x:Arrays.asList(b,loose,risky,noisy))p.remember(x);
        var d=p.decide(Arrays.asList(loose.e,risky.e,b.e,noisy.e));
        assertEquals(b.e.policyHash,d.choice);assertEquals("RETAINED",d.record.get("result"));
        assertNotEquals(b.e.policyHash,d.record.get("v1"));
    }
    @Test public void scheduledClockIncludesHoldsAndSkipsNeverResetALossRun(){
        assertEquals("___L__L_H___",align(22,33,30,"L__L_H"));
        assertEquals(times(720,"_"),align(1,1900,1180,"HL"));
        assertEquals("L"+times(719,"_"),align(1,1900,1181,"HL"));
        Span s=new Span(align(22,33,30,"L__L_H"),24);
        assertEquals(3,s.actions);assertEquals(2,s.worst);assertEquals(.9,s.net,1.e-7);
        assertEquals(6,s.drawdown,1.e-7);
        var b=base();var x=entry("pause",times(78,"HLHLHLHLL")+times(18,"_"),90,611,1400,.01,4);
        assertEquals("LOWER_NET_24",new Comparison(x,b,1).reason);
        assertThrows(IllegalStateException.class,()->align(22,33,35,"LLL"));
        assertThrows(IllegalStateException.class,()->align(22,33,30,"L_"));
        assertThrows(IllegalStateException.class,()->align(22,33,30,"LX"));
    }
    @Test public void prefixAndContractCannotChangeAfterRegistration(){
        Entry b=base(),x=stronger();
        StablePoolR24 pool=new StablePoolR24(b.through,h("retired"));
        pool.remember(b);
        assertThrows(IllegalStateException.class,()->pool.remember(base()));
        assertThrows(IllegalStateException.class,()->new StablePoolR24(b.through+1,null).remember(b));
        assertThrows(IllegalStateException.class,()->pool.decide(Arrays.asList(x.e,b.e)));
        assertThrows(IllegalStateException.class,()->pool.decide(Arrays.asList(b.e,b.e)));
        assertEquals("V1_REFERENCE",pool.decide(Collections.singletonList(b.e)).record.get("result"));
        b.e.gateVersion="R29_GATE_V2";
        assertThrows(IllegalStateException.class,()->pool.decide(Collections.singletonList(b.e)));
    }
    @Test public void publishedFrameCannotReportTheWrongWinnerOrTreatNoDataAsZero(){
        var p=new StablePoolR24(22070,null);var b=base();var x=stronger();
        p.remember(b);p.remember(x);
        var d=p.decide(Arrays.asList(b.e,x.e));
        Map<String,Object> input=new LinkedHashMap<>(),out=new LinkedHashMap<>();
        input.put("choice",d.choice);input.put("qualified",2L);input.put(KEY,d.record);
        String raw=JsonR27.write(input);
        StabilityPanelR24.capture(out,raw);
        assertEquals(1,out.size());
        var in=new ReportR27.R30Input(new LinkedHashMap<>(),new LinkedHashMap<>(),out,new ArrayList<>());
        String text=StabilityPanelR24.explain(ReportChartsR30.displayPacketR31(in));
        assertTrue(text.contains(x.policy.substring(0,12)));assertTrue(text.contains("720 期"));
        assertTrue(text.contains("320/720"));assertTrue(text.contains("同段收益改善"));
        assertTrue(((Map<?,?>)ReportR27.chaptersR30(in).get(7).get("data")).containsKey(KEY));
        out.clear();
        StabilityPanelR24.capture(out,raw.replace("STABLE_GAIN","RETAINED"));
        StabilityPanelR24.capture(out,"{invalid");
        input.put("choice",b.e.policyHash);
        StabilityPanelR24.capture(out,JsonR27.write(input));
        assertEquals("",StabilityPanelR24.explain(out));assertTrue(out.isEmpty());
    }
}
