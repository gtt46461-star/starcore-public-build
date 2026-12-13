package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ChronologyControlR24.*;

public class ChronologyControlR24Test {
    /** Adversarial outcomes are manufactured to falsify the diagnostic
     * itself, never supplied to an optimizer, account or held-out lane. */
    static ReplayEvaluatorR27.Trace adversary(EvalContextR27 c,int mode){
        int a=c.split.selectFrom,b=c.split.selectTo;
        ReplayEvaluatorR27.Trace t=new ReplayEvaluatorR27.Trace(c.data.size(),a,b,1,1);
        for(int i=a;i<b;i++){
            boolean fail=mode==1&&i>=(a+b)/2 || mode==2&&i<(a+b)/2;
            int y=c.labels[i][0]-1;
            t.skipped[i]=false;t.act[i]=true;
            t.pActual[i]=fail?.013:mode==3?.1002:.185;t.hit[i]=(byte)(fail?0:1);
            for(int k=0;k<3;k++)t.k3[3*i+k]=(y+(fail?1:0)+k)%10;
        }
        return t;
    }
    @Test public void lateCollapseCannotHideBehindAHighPooledRate(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(3000,944245L,null);
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            ReplayEvaluatorR27.Trace good=adversary(c,0),bad=adversary(c,1);
            assertTrue(run(c,good,3).passed());
            assertTrue(new PolicyContrastR24(bad,c).net>0);
            assertEquals("RECENT_REVERSAL",run(c,bad,3).cause);
            assertEquals("EARLY_REVERSAL",run(c,adversary(c,2),3).cause);
            assertTrue(run(c,adversary(c,3),1).passed());
            assertEquals("INSUFFICIENT_SEARCH_GAIN",run(c,adversary(c,3),10).cause);
            Arrays.fill(bad.act,false);
            assertEquals("INSUFFICIENT_FOLD_SUPPORT",run(c,bad,3).cause);
            good.hit[good.from+1]=0;
            assertThrows(IllegalStateException.class,()->run(c,good,1));
            ReplayEvaluatorR27.Trace leak=new ReplayEvaluatorR27.Trace(c.data.size(),good.from,good.to+1,1,1);
            assertThrows(IllegalArgumentException.class,()->run(c,leak,2));
        }
    }
    @Test public void shiftedAlignmentRetiresEvenPerfectHitsOnAConstantAnswer(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(3000,944245L,null);
        int[][] same=d.draws.clone();
        Arrays.fill(same,d.draws[0]);d=d.withDraws(same);
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            Verdict v=run(c,adversary(c,0),3);
            assertEquals("TEMPORAL_ALIGNMENT_UNRESOLVED",v.cause);
            assertEquals(v.audit.get("usable"),v.audit.get("notBeaten"));
        }
    }
}
