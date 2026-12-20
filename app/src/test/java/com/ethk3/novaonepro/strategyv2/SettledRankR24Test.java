package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.StablePoolR24.*;
import static com.ethk3.novaonepro.strategyv2.StablePoolR24Test.*;
import static com.ethk3.novaonepro.strategyv2.SettledRankR24.*;

@SuppressWarnings("unchecked")
public final class SettledRankR24Test {
    static String spike(){return times(144,"HL")+times(24,"HLL")+times(40,"HLHLHLHLL");}
    static Entry pulse(){return entry("burst",spike(),139,661,1400,.01,4);}
    @Test public void rollingNetIncludesEveryAlignmentAndHolds(){
        StringBuilder buf=new StringBuilder();
        var rng=new Random(830619);
        for(int i=0;i<720;i++)buf.append("HLL___".charAt(rng.nextInt(6)));
        String line=buf.toString();
        for(int n:new int[]{240,264,480,720}){
            for(int w:new int[]{72,240}){
                Period p=new Period(line,n,w);
                int coverage=0,least=w;double[] net=new double[n-w+1];
                for(int j=0;j<net.length;j++){
                    Span actual=new Span(line.substring(720-n+j,720-n+j+w),w);
                    least=Math.min(least,actual.actions);
                    coverage+=actual.actions/(double)w>=.15?1:0;
                    net[j]=actual.net/w;
                }
                Arrays.sort(net);
                assertEquals(least,p.minActs);assertEquals(coverage,p.covered);
                assertEquals(net[0],p.minimum,1.e-12);
                assertEquals(net.length,p.windows);
                int worst=(int)Math.ceil(net.length*.25);
                assertEquals(Arrays.stream(net,0,worst).average().getAsDouble(),p.downside,1.e-12);
            }
        }
        String held=times(40,"HL")+times(72,"_")+times(44,"HL");
        Period p=new Period(held,240,72);
        assertEquals(0,p.minActs);assertEquals(-3./72,p.minimum,0); // Last loss followed by 71 holds.
        assertThrows(IllegalStateException.class,()->new Period(held,240,241));
        assertThrows(IllegalStateException.class,()->new Period(held.replace('_','?'),240,72));
    }
    @Test public void pooledContestPrefersPersistentGainOverBetterTotalOrEvidence(){
        var b=base();var x=stronger();var z=pulse();
        assertTrue(z.e.hits>x.e.hits);
        assertTrue(z.window[3].hits>x.window[3].hits);
        assertTrue(z.window[3].net>x.window[3].net);
        assertTrue(z.e.logE>x.e.logE);
        assertEquals("STABLE_GAIN",new Comparison(z,b,2).reason);
        assertEquals("STABLE_GAIN",new Comparison(x,b,2).reason);
        assertEquals(z.e.policyHash,CertificateGateR27.choose(Arrays.asList(x.e,z.e)));
        var p=new StablePoolR24(x.through,b.e.policyHash);
        for(var n:Arrays.asList(b,x,z))p.remember(n);
        Decision d=p.decide(Arrays.asList(z.e,x.e,b.e));
        assertEquals(x.e.policyHash,d.choice);
        assertEquals(JsonR27.write(d.record),JsonR27.write(p.decide(Arrays.asList(b.e,x.e,z.e)).record));
        var receipt=(Map<String,Object>)d.record.get("downsideRank");
        assertEquals(720,receipt.get("commonPeriods"));assertEquals(2,receipt.get("supported"));
        assertEquals(z.e.policyHash,((Map<?,?>)receipt.get("runnerUp")).get("experiment"));
        var raw=new LinkedHashMap<String,Object>();
        raw.put("qualified",3L);raw.put("choice",d.choice);raw.put(KEY,d.record);
        var view=new LinkedHashMap<String,Object>();
        StabilityPanelR24.capture(view,JsonR27.write(raw));
        String note=StabilityPanelR24.explain(view);
        assertTrue(note,note.contains("弱段平均每期")&&note.contains("同段比较 720 期")&&note.contains("最少出号"));
        ((Map<String,Object>)receipt.get("winner")).put("matched",719);
        view.clear();StabilityPanelR24.capture(view,JsonR27.write(raw));assertTrue(view.isEmpty());
    }
    @Test public void upperTieIsResolvedByFrozenEvidenceAndThenCanonicalIdentity(){
        var b=base();var x=stronger();var y=entry("same",x.tape,60,613,1400,.01,4);
        var z=entry("same2",x.tape,82,613,1400,.01,4);
        var p=new StablePoolR24(x.through,b.e.policyHash);
        for(var n:Arrays.asList(b,x,y,z))p.remember(n);
        String first=x.e.policyHash.compareTo(y.e.policyHash)<0?x.e.policyHash:y.e.policyHash;
        assertEquals(first,p.decide(Arrays.asList(y.e,b.e,x.e)).choice);
        assertEquals(z.e.policyHash,p.decide(Arrays.asList(y.e,b.e,x.e,z.e)).choice);
        assertEquals(x.e.policyHash,p.decide(Arrays.asList(x.e,b.e)).choice);
        assertEquals(b.e.policyHash,p.decide(Collections.singletonList(b.e)).choice);
    }
    @Test public void shorterRegistrationsExcludeEarlierBurstsFromEveryCompetitor(){
        var b=base();var x=stronger();var z=pulse();
        var e=entry("short",x.tape,59,613,1400,.01,4);
        e.e.hits=112;e.e.acts=252;
        var s=new Entry(e.e,22070,252,e.tape.substring(468),e.brier,4,11,e.digest,e.prefix,e.policy);
        var p=new StablePoolR24(b.through,b.e.policyHash);
        for(var a:Arrays.asList(b,x,s,z))p.remember(a);
        Decision d=p.decide(Arrays.asList(s.e,x.e,z.e,b.e));
        var info=(Map<String,Object>)d.record.get("downsideRank");
        assertEquals(240,info.get("commonPeriods"));
        assertEquals(240,((Map<?,?>)info.get("winner")).get("matched"));
        assertEquals(240,((Map<?,?>)info.get("runnerUp")).get("matched"));
        assertEquals(z.e.policyHash,d.choice);
        assertEquals(x.e.policyHash,p.decide(Arrays.asList(x.e,z.e,b.e)).choice);
    }
}
