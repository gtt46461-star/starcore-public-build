package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class PairedSignal35Test {
    private static double[] next(PolicySpecR27 spec,int run,boolean lastChanged) {
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int i=0;i<=320;i++){
            int[] d={1,2,3,4,5,6,7,8,9,10};
            if(i==320?lastChanged:((i/run)&1)==1){ d[0]=2; d[1]=1; }
            rows.add(new ReplayDatasetR27.Row("S"+(1000000+i),1000000+i,d));
        }
        try(var cache=new FeatureCacheR27(ReplayDatasetR27.of(rows),64)){
            return ReplayEvaluatorR27.predictNext(spec,cache,1.);
        }
    }

    @Test public void sameCountsAndLastNumberButDifferentSuccessor() {
        var law=ControlSupportR24AndroidTest.transitionArm();
        var policy=PolicySpecR27.parse((String)law.get("spec"));
        double[] alternating=next(policy,1,false);
        double[] block=next(policy,4,false);
        assertTrue(alternating[0]>alternating[1]);
        assertTrue(block[1]>block[0]);
        assertArrayEquals(alternating,next(policy,1,true),0.);
        assertArrayEquals(block,next(policy,4,true),0.);
        assertEquals(1.,block[13],0.);
    }

    @Test public void originalDescriptiveArmStillDoesNotQualify() {
        var desc=PolicySpecR27.parse((String)ChampionPairR24AndroidTest.arm(32).get("spec"));
        var law=PolicySpecR27.parse((String)ControlSupportR24AndroidTest.transitionArm().get("spec"));
        assertFalse(FormulaMechanismR24.applicationInput(desc));
        assertFalse(FormulaMechanismR24.structural(desc));
        assertNotEquals(desc.policyHash(),law.policyHash());
        assertArrayEquals(next(desc,1,false),next(desc,4,false),0.);
    }
}
