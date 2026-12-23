package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RemapPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;

public final class RemapReadoutR24Test {
    private static void exact(double[] a,double[] b,int length){
        assertNotSame(a,b);
        for(int i=0;i<length;i++)if(Double.doubleToRawLongBits(a[i])!=Double.doubleToRawLongBits(b[i]))
            fail("row "+i/K+" member "+i%K+" expected "+a[i]+" observed "+b[i]);
    }
    private static void compare(String law,ReplayDatasetR27 d,int target,boolean delayed) {
        var n=leaf(law,1,66);
        var a=new Audit();
        var scores=together(n,d,target,d.size(),a);
        assertEquals(11,scores.size());
        assertTrue(a.issued>0&&a.settled>0&&a.calibrationSteps>0);
        if(delayed)assertTrue(a.resets>0&&a.delayed>0&&a.expired>0);
        for(Cut mode:Cut.values()){
            if(mode!=Cut.FULL&&!READOUTS.contains(mode)){assertFalse(scores.containsKey(mode));continue;}
            var old=new double[d.size()*K];
            var single=new Audit();
            fill(n,d,target,d.draws,d.size(),old,mode,single);
            exact(old,scores.get(mode),old.length);
            assertArrayEquals(single.paid,a.paid);assertArrayEquals(single.active,a.active);
            if(mode==Cut.FULL){
                assertEquals(single.targetGain,a.targetGain,0.);
                assertEquals(single.massCredit,a.massCredit,0.);
                assertEquals(single.calibrationResets,a.calibrationResets);
                assertArrayEquals(single.chosen,a.chosen);
                assertArrayEquals(single.offers,a.offers);
            }
        }
    }
    @Test public void sameAllPositionInputAndBranchClockForElevenReadouts(){
        compare(INNER,ReceiptMatrixR24Test.mixed(650,402,-1,316),2,true);
        compare(OUTER,RemapPolicyR24Test.generate(true,760,420,5271,0,true),9,false);
    }
    @Test public void delayedOrChangedFutureCannotModifyEarlierReadouts(){
        int n=650,until=336;
        var clean=ReceiptMatrixR24Test.mixed(n,402,-1,316);
        var edit=ReceiptMatrixR24Test.mixed(n,402,until,316);
        var p=leaf(OUTER,1,66);
        var a=together(p,clean,1,n,null);var b=together(p,edit,1,n,null);
        for(var mode:a.keySet())exact(a.get(mode),b.get(mode),K*(until+1));
        for(var mode:List.of(Cut.ON_TIME,Cut.ONLY_TARGET,Cut.NO_REVOKE,Cut.NO_SHORT,Cut.NO_WORD_A,
                Cut.NO_WORD_B,Cut.FROZEN,Cut.OTHER,Cut.NO_COUPLING))assertFalse(a.containsKey(mode));
        assertThrows(IllegalArgumentException.class,()->together(p,clean,1,n+1,null));
        assertThrows(UnsupportedOperationException.class,()->READOUTS.add(Cut.ONLY_TARGET));
    }
}
