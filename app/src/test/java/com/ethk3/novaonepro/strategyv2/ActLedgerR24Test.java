package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.BuildConfig;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

/** The controlled 256-period counterexample in Rev12/G01, never qualification evidence. */
public class ActLedgerR24Test {
    static PolicySpecR27 owner(){
        PolicyAstR27.Node root=PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",1,64));
        return new PolicySpecR27(root,1,PolicySpecR27.Rule.MARGIN,.24,1,1,false,0,0,
                IdeaFamilyR27.meta("I13","CONTROL",0,2,"TEST"));
    }
    private static ReplayEvaluatorR27.Trace trace(EvalContextR27 c,int actions){
        assertEquals(256,c.split.selectSize());
        ReplayEvaluatorR27.Trace t=new ReplayEvaluatorR27.Trace(c.data.size(),c.split.trainFrom,c.split.selectTo,1,1,true);
        for(int i=0;i<256;i++){
            int row=i+c.split.selectFrom;
            int y=c.data.draws[row][0]-1;
            int[] chosen={i<124?y:(y+3)%10,(y+1)%10,(y+2)%10};
            Arrays.sort(chosen);
            double p=i<actions?.55:.53;
            double[] v=new double[10];Arrays.fill(v,(1-p)/7);
            for(int j=0;j<3;j++){v[chosen[j]]=p/3;t.k3[row*3+j]=chosen[j];}
            t.probabilityRows[row]=v;t.skipped[row]=false;
            t.hit[row]=(byte)(i<124?1:0);t.pHit[row]=p;t.act[row]=p-.30>=.24;
        }
        return t;
    }
    static Map<String,Object> chart(Map<String,Object> m){
        Map<String,Object> f=new LinkedHashMap<>(m);ActLedgerR24.attach(f,m);return f;
    }
    static Map<String,Object> matrix(Map<String,Object> m){
        Map<String,Object> f=new LinkedHashMap<>();
        f.put("policyHash",m.get("parentHash"));f.put("details",Collections.singletonMap(ActLedgerR24.KEY,m));return f;
    }
    static double mass(double beta){
        double[] v=new double[10],z={1,1,1,0,0,0,0,0,0,0};
        ReplayEvaluatorR27.softmax(z,beta,null,v);
        return v[0]+v[1]+v[2];
    }
    @Test public void theTwoDenominatorsReallyDoReverseTheSign(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(853,129,null);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            PolicySpecR27 p=owner();
            Map<String,Object> m=ActLedgerR24.create(p,c,trace(c,200),8);
            Map<String,Object> f=chart(m),a=matrix(m),b=matrix(m);
            ActLedgerR24.requireChart(f,c,8,BuildConfig.SOURCE_COMMIT_R26);
            assertEquals(200,m.get("eligiblePredeclaredActs"));assertEquals(56,m.get("declaredPassCount"));
            assertEquals(-.07,ResearchObservatoryR30R1.calibrationR19(f).weighted.doubleValue()/200,1e-12);
            assertEquals(.06125,(200*.55+56*.53-124)/256,1e-12);
            Map<String,Object> foreign=new LinkedHashMap<>(a);foreign.put("policyHash",StatsR27.sha256("other"));
            ActLedgerR24.Decision chartOnly=ActLedgerR24.choose(p,f,null,null);
            ActLedgerR24.Decision both=ActLedgerR24.choose(p,f,a,b);
            ActLedgerR24.Decision fallback=ActLedgerR24.choose(p,f,foreign,b);
            for(ActLedgerR24.Decision proposal:Arrays.asList(chartOnly,both,fallback)){
                assertNotNull(proposal);assertEquals(2./3,proposal.factor,0);
                assertEquals(1.5,proposal.next,0);assertTrue(mass(proposal.next)>mass(proposal.fitted));
                assertEquals(m.get("actEventHash"),proposal.eventHash);
            }
            assertArrayEquals(new String[]{"R13"},chartOnly.sources);
            assertArrayEquals(new String[]{"MATRIX:FEEDBACK","MATRIX:STUDENT_ERROR"},both.sources);
            assertArrayEquals(chartOnly.sources,fallback.sources);
            assertNull(ActLedgerR24.choose(p,f,a,matrix(ActLedgerR24.create(p,c,trace(c,199),8))));
        }
    }
    @Test public void abstentionMinimumAndCalendarAreHardRequirements(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(853,131,null);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            PolicySpecR27 p=owner();
            for(int count:new int[]{0,199}){
                Map<String,Object> m=ActLedgerR24.create(p,c,trace(c,count),9);
                assertNull(ActLedgerR24.choose(p,chart(m),matrix(m),matrix(m)));
            }
            ReplayEvaluatorR27.Trace skipped=trace(c,200);
            skipped.skipped[c.split.selectFrom]=true;skipped.act[c.split.selectFrom]=false;
            Map<String,Object> m=ActLedgerR24.create(p,c,skipped,9);
            assertEquals(1,m.get("missingCount"));assertEquals(199,m.get("eligiblePredeclaredActs"));
            assertNull(ActLedgerR24.choose(p,chart(m),matrix(m),matrix(m)));
            for(String key:new String[]{"role","position","parentHash","orderedSlots","futureLabelsUsed","throughOrdinal","sourceRevision","modelTraceHash"}){
                Map<String,Object> bad=new LinkedHashMap<>(m);
                bad.put(key,key.equals("role")?"FORMAL":key.equals("orderedSlots")?"":2L);
                try{ActLedgerR24.require(bad,d.datasetHash,p.policyHash(),9,BuildConfig.SOURCE_COMMIT_R26,c);fail(key);}
                catch(IllegalArgumentException expected){}
            }
            Map<String,Object> forged=chart(m);
            forged.put("points",Collections.emptyList());
            try{ActLedgerR24.requireChart(forged,c,9,BuildConfig.SOURCE_COMMIT_R26);fail("point projection");}
            catch(IllegalArgumentException expected){}
        }
    }
}
