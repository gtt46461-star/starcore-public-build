package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class IntersectionRowsR24Test {
    @Test public void allAlignedPositionsAndOrdinalsReopenAfterProjectionNoPadding(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(10000,5729,new int[]{7150});
        SplitR27 s=SplitR27.of(d,null);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(cache,s,null)){
            Map<String,Object> f=ResearchObservatoryR30R1.compute("R04",c,Collections.emptyList(),1);
            ResearchDenominatorR24.bind(f,c);
            String hash=(String)f.get(IntersectionRowsR24.DIGEST);
            String page=JsonR27.write(ResearchFrameBoundR30R1.project(f));
            Map<?,?> reopened=(Map<?,?>)JsonR27.parse(page);
            IntersectionRowsR24 r=new IntersectionRowsR24(reopened,hash,"test");
            assertEquals(s.selectSize(),r.size);assertTrue(page.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=262144);
            r.validate(f,c);
            int nonempty=0;
            for(int p=1;p<=10;p++){
                int a=0,b=0,acts=0,wins=0,available=0,union=0,seen=0;
                for(int i=0;i<r.size;i++){
                    if(i%8==0)seen+=r.page(p,i).size();
                    int t=s.selectFrom+i;
                    assertEquals(d.ordinals[t],r.ordinal(i));
                    Map<?,?> support=SetIntersectionPolicyR30.support(c.cache,t,p,32,128);
                    int x=((Number)support.get("sourceAMask")).intValue(),y=((Number)support.get("sourceBMask")).intValue();
                    if(x==0||y==0||!d.causal.consecutive(t,128))continue;
                    available++;int z=1<<(d.draws[t][p-1]-1);
                    if((x&z)!=0)a++;if((y&z)!=0)b++;if(((x|y)&z)!=0)union++;
                    if(x==y){acts++;if((x&z)!=0)wins++;}
                }
                Map<String,Object> m=r.summary(p);
                assertEquals(r.size,seen);assertEquals((long)available,m.get("n"));
                assertEquals(a,m.get("singleSetHits"));assertEquals(b,m.get("singleBHits"));
                assertEquals(union,m.get("unionHits"));assertEquals(acts,m.get("jointDenominator"));
                assertEquals(Arrays.asList(wins,wins,wins),m.get("jointHitsABC"));
                if(acts>0)nonempty++;
            }
            assertTrue(nonempty>0);
            assertEquals(3L,r.summary(1).get("absentOrdinals"));
            assertTrue(((Number)f.get(ResearchDenominatorR24.COUNT)).longValue()<s.selectSize());
            try{new IntersectionRowsR24(reopened,StatsR27.sha256("different"),"bad");fail();}
            catch(IllegalArgumentException expected){assertEquals("R04_DIGEST",expected.getMessage());}
            System.out.println("R04 CONTROLLED ONLY positions=10 rows="+r.size+" cacheBytes="+page.length()+" "+JsonR27.write(r.summary(1)));
        }
    }
}
