package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PortfolioActionsR24.*;
import static com.ethk3.novaonepro.strategyv2.MetricEvaluatorR29.map;

public class PortfolioActionsR24Test {
    static int[] strategy(int n){
        var out=new int[n];
        for(int i=0;i<n;i++)out[i]=encode(10,10,7,4,i%2);
        return out;
    }
    @Test public void nameOrderAndTemperatureCannotMakeThreeAssetsFromOneAction(){
        var a=strategy(720);var b=a.clone();var c=a.clone();
        for(int i=0;i<b.length;i++)b[i]=encode(10,7,4,10,i%2);
        var inputs=new LinkedHashMap<String,int[]>();
        inputs.put("B",b);inputs.put("C",c);inputs.put("A",a);inputs.put("EMPTY",new int[720]);
        var result=compare(8890,inputs);
        assertEquals(4,result.get("verifiedCertificates"));
        assertEquals(1,result.get("distinctNonemptyBehaviors"));
        assertEquals(Arrays.asList("A","B","C"),map(result.get("identityGroups")).values().iterator().next());
        assertEquals(6,((List<?>)result.get("pairs")).size());
        assertEquals(0L,result.get("twoWayCoveragePairs"));assertEquals(0L,result.get("twoWayDiscordancePairs"));
        c[0]=encode(9,7,4,10,0);
        var changed=compare(8890,inputs);
        assertEquals(2,changed.get("distinctNonemptyBehaviors"));
        assertNotEquals(result.get("proof"),changed.get("proof"));
        assertEquals(changed,compare(8890,new TreeMap<>(inputs)));
        QualityDecisionR24Test.quality("Q07|negative","DEDUPLICATED",map(result.get("identityGroups")).size()==1?"DEDUPLICATED":"DUPLICATES");
    }
    @Test public void disagreementsAndIncrementalCoverageAreSeparateAndOnlyDescriptive(){
        var inputs=new TreeMap<String,int[]>();
        inputs.put("A",new int[]{encode(1,7,8,9,1),0,encode(8,10,3,4,0),encode(8,10,4,3,1),encode(1,7,8,9,0)});
        inputs.put("B",new int[]{0,encode(2,2,3,4,1),encode(3,1,2,9,1),encode(5,3,4,5,0),encode(1,9,8,7,0)});
        var x=compare(760,inputs);
        assertEquals(Arrays.asList("A","B",1L,1L,3L,1L,2L,1L,1L,1L),((List<?>)x.get("pairs")).get(0));
        assertEquals(1L,x.get("twoWayCoveragePairs"));assertEquals(1L,x.get("twoWayDiscordancePairs"));
        assertEquals(2,x.get("distinctNonemptyBehaviors"));
        assertEquals(756L,x.get("from"));
        assertEquals("DESCRIPTIVE_ONLY_NO_CAUSAL_GAIN_OR_AUTHORITY",x.get("use"));
        QualityDecisionR24Test.quality("Q07|positive","TWO_DISTINCT",
                Integer.valueOf(2).equals(x.get("distinctNonemptyBehaviors"))?"TWO_DISTINCT":"INVALID");
    }
    @Test public void overlapCannotChangeOneObservedResultOrSilentlyLoseAnOrdinal(){
        var a=strategy(720);var b=a.clone();b[3]^=WIN;
        for(int[] other:new int[][]{b,new int[719],new int[721],new int[0]}){
            var inputs=new TreeMap<String,int[]>();inputs.put("A",a);inputs.put("B",other);
            try{compare(900,inputs);fail();}catch(IllegalArgumentException ok){assertTrue(ok.getMessage().startsWith("R24_PORTFOLIO"));}
        }
        for(int[] invalid:new int[][]{{0,1,2,3,1},{1,10,10,1,1},{11,1,2,3,1},{1,1,2,3,-1},{1,0,1,2,0}}){
            try{encode(invalid[0],invalid[1],invalid[2],invalid[3],invalid[4]);fail();}
            catch(IllegalArgumentException expected){assertEquals("R24_PORTFOLIO_ACTION",expected.getMessage());}
        }
        assertEquals(0,compare(900,Collections.emptyMap()).get("distinctNonemptyBehaviors"));
    }
    /** Controlled sealed projection only. No producer signature or database is synthesized. */
    static Map<String,Object> controlled(){
        var result=new LinkedHashMap<String,Object>();
        long end=com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1("202611270882");
        var checks=new TreeMap<String,Object>();
        for(String key:QualityPortfolioR24.CHECKS){
            var check=new TreeMap<String,Object>();check.put("state","PASS");check.put("reason","CONTROLLED_PROJECTION");
            checks.put(key,check);
        }
        String id=StatsR27.sha256("controlled");
        var decision=new TreeMap<String,Object>();
        decision.put("checks",checks);decision.put("version",QualityDecisionR24.VERSION);
        decision.put("passed",true);decision.put("experiment",id);decision.put("through",end);
        decision.put("decisionHash",FreezeReturnR24.hash(decision));
        var row=new TreeMap<String,Object>();
        row.put("quality",decision);row.put("certificate","ACTIVE");row.put("issued",99L);row.put("expires",200L);
        row.put("certificateDigest",StatsR27.sha256("controlled projection only"));
        row.put("gate",CertificateGateR27.GATE_VERSION);row.put("reason","VERIFIED");
        result.put("format",QualityPortfolioR24.FORMAT);result.put("state","MEASURED");result.put("canGrant",false);
        result.put("asOf",100L);result.put("issue","202611270882");result.put("through",end);result.put("currentTarget",true);
        result.put("registered",1);result.put("storedActive",1L);result.put("outsideActiveRoster",0L);
        result.put("verifiedCertificates",1);result.put("distinctBehaviors",1);
        result.put("comparison",compare(end,Collections.singletonMap(id,strategy(720))));
        result.put("observations",Collections.singletonMap(id,row));result.put("qualityDecision","PASS");
        result.put("proof",FreezeReturnR24.hash(result));return result;
    }
    static Map<String,Object> measured(Map<String,Object> r){
        var in=new ReportR27.R30Input(Collections.emptyMap(),Collections.emptyMap(),
                Collections.singletonMap(QualityPortfolioR24.KEY,r),Collections.emptyList());
        for(var row:in.metricResults)if("Q07".equals(row.get("metricId")))return row;
        throw new AssertionError("Q07");
    }
    @Test public void reportBindingRejectsSubstitutedScopeStatusCountAndExpiry(){
        var ok=controlled();assertTrue(QualityPortfolioR24.consistent(ok));
        var x=measured(map(JsonR27.parse(JsonR27.write(ok))));
        assertEquals("PASS",x.get("qualityDecision"));assertEquals("OBSERVED",x.get("status"));
        assertEquals(false,x.get("canGrant"));assertEquals(1L,x.get("value"));
        for(String name:Arrays.asList("issue","verifiedCertificates","currentTarget","storedActive","distinctBehaviors","expires","certificate")){
            var invalid=controlled();
            if("expires".equals(name)||"certificate".equals(name)){
                var row=map(map(invalid.get("observations")).values().iterator().next());
                row.put(name,"expires".equals(name)?100L:"REVOKED");
            }else invalid.put(name,0L);
            invalid.remove("proof");invalid.put("proof",FreezeReturnR24.hash(invalid));
            assertFalse(name,QualityPortfolioR24.consistent(invalid));
            assertEquals(name,"DATA_CONFLICT",measured(invalid).get("status"));
        }
    }
}
