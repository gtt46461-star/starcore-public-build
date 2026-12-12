package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.AtomReliabilityR24.*;
import static org.junit.Assert.*;
import java.util.Arrays;
import org.junit.Test;

public final class AtomPredrawR24Test {
    @Test public void threeDifferentLabelsNeverCollapseIntoTheReferenceHead(){
        int freq=mask(new int[]{8,9,10});
        double[] classes={.24,.17,.13,.10,.09,.08,.07,.06,.04,.02};
        Position p=new Position(.30,classes,freq);
        classes[0]=1;assertEquals(.24,p.classes()[0],0);
        assertEquals(.30,p.frequencyHit,0);assertEquals(.54,p.rankedMass,1e-12);
        assertEquals(1,hit(p.frequencyK3,9));assertEquals(0,hit(p.rankedK3,9));
        assertEquals(0,hit(p.frequencyK3,0));assertEquals(1,hit(p.rankedK3,0));
        assertEquals(-Math.log(.02),p.classLoss(9),0);
        assertNotEquals(p.classBrier(9),p.classBrier(0),0);
        assertThrows(IllegalArgumentException.class,()->mask(new int[]{4,4,8}));
        assertThrows(IllegalArgumentException.class,()->new Position(.3,classes,freq));
        assertThrows(IllegalArgumentException.class,()->new Position(Double.NaN,p.classes(),freq));
        assertThrows(IllegalArgumentException.class,()->choose(new Position[10]));
        assertNull(calibrated(29,29));assertEquals(.30,calibrated(30,9),0);
        assertThrows(IllegalArgumentException.class,()->calibrated(10,11));assertEquals(9,bin(1));
    }
    @Test public void firstFreezeUsesTheExactPreviouslyVisibleInputsAfterLaterDelivery(){
        ReplayDatasetR27 d=CausalRowsR24Test.dataset(128,-1,57,128);
        AtomInputPlanR23 plan=AtomInputPlanR23.prepare(d,d.knownAtR31[127]);
        AtomPredrawR24.Inputs inputs=AtomPredrawR24.Inputs.from(plan.frame(0).frame);
        AtomNetR27 net=new AtomNetR27(182,27);
        for(int k=0;k<10;k++){
            AtomNetR27.Out pred=net.forward(inputs.values[k],null);
            inputs.predictions[k]=new Position(pred.pHit,pred.pClass,inputs.frequency[k]);
        }
        inputs.live=true;inputs.chosen=choose(inputs.predictions);
        byte[] original=inputs.encode();
        AtomPredrawR24.Inputs recovered=AtomPredrawR24.Inputs.decode(original);
        assertArrayEquals(original,recovered.encode());
        for(int k=0;k<10;k++){
            assertArrayEquals(inputs.values[k],recovered.values[k],0);
            assertArrayEquals(inputs.predictions[k].classes(),recovered.predictions[k].classes(),0);
            assertEquals(inputs.frequency[k],recovered.frequency[k]);
        }
        byte[] corrupt=original.clone();corrupt[corrupt.length/2]^=1;
        assertThrows(IllegalArgumentException.class,()->AtomPredrawR24.Inputs.decode(corrupt));
        inputs.chosen=(inputs.chosen+1)%10;
        assertThrows(IllegalArgumentException.class,()->AtomPredrawR24.Inputs.decode(inputs.encode()));
        inputs.chosen=-1;inputs.live=false;
        assertFalse(AtomPredrawR24.Inputs.decode(inputs.encode()).live);
        inputs.values[0]=inputs.values[3].clone();
        assertThrows(IllegalArgumentException.class,()->AtomPredrawR24.Inputs.decode(inputs.encode()));
    }
    @Test public void inputHashIncludesRevisionActualTimeAndWholeTenPositionPayload(){
        Object[] fields=new Object[20];
        Arrays.fill(fields,"x");fields[19]=new byte[]{1,2,3};
        String original=AtomPredrawR24.receipt(fields);
        for(int i=0;i<19;i++){
            fields[i]="y";assertNotEquals(original,AtomPredrawR24.receipt(fields));fields[i]="x";
        }
        fields[19]=new byte[]{1,4,3};assertNotEquals(original,AtomPredrawR24.receipt(fields));
    }
}
