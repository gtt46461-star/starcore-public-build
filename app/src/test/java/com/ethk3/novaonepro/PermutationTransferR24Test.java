package com.ethk3.novaonepro;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Random;
import org.junit.Test;
import static com.ethk3.novaonepro.PermutationTransferR24.*;
import static org.junit.Assert.*;

public final class PermutationTransferR24Test {
    static int[][] history(int seed){
        var r=new Random(seed);int[][] h=new int[WINDOW][10];
        for(int[] row:h)for(int j=0;j<10;j++){
            int k=r.nextInt(j+1);row[j]=row[k];row[k]=j+1;
        }
        return h;
    }
    static double[][] input(int seed){return features(history(seed),4,new int[]{1,8,5},.42,2);}
    @Test public void gradientChangesTwoLayersAndReadoutAndCanResumeExactly(){
        var before=fresh();var x=input(14);
        int label=3;
        var after=before.fit(x,label);
        assertTrue(after.probabilities(x)[2]>before.probabilities(x)[2]);
        double sum=Arrays.stream(after.probabilities(x)).sum();assertEquals(1,sum,1e-12);
        var a=ByteBuffer.wrap(before.bytes());var b=ByteBuffer.wrap(after.bytes());
        assertEquals(0,a.getLong());assertEquals(1,b.getLong());
        for(int end:new int[]{M,O,N}){
            int diff=0;while(a.position()<8+8*end)if(a.getDouble()!=b.getDouble())diff++;
            assertTrue(diff>0);
        }
        var next=input(50);
        assertArrayEquals(after.fit(next,10).bytes(),restore(after.bytes()).fit(next,10).bytes());
        assertFalse(Arrays.equals(after.bytes(),before.fit(x,5).bytes()));
        assertFalse(Arrays.equals(before.probabilities(next),after.probabilities(next)));
    }
    @Test public void renamingAllSymbolsPermutesPredictionsAndKeepsTheSearchDecision(){
        int[][] h=history(13);var x=input(13);var model=fresh().fit(x,1);
        for(int[] row:h)for(int i=0;i<10;i++)row[i]=11-row[i];
        var v=features(h,4,new int[]{3,6,10},.42,2);
        for(int i=0;i<10;i++)assertEquals(model.probabilities(x)[i],model.probabilities(v)[9-i],1e-12);
        assertEquals(model.preferred(x),model.preferred(v));
    }
    @Test public void needsTemporalOrderAndCannotLearnOnAMissingPermutationOrAnUnknownLabel(){
        var h=history(6);var x=input(6);var m=fresh();
        int[] t=h[0];h[0]=h[13];h[13]=t;
        var changed=features(h,4,new int[]{1,8,5},.42,2);
        assertFalse(Arrays.equals(encode(x),encode(changed)));
        assertFalse(Arrays.equals(m.probabilities(x),m.probabilities(changed)));
        h[16][0]=h[16][1];
        assertThrows(IllegalArgumentException.class,()->features(h,4,new int[]{1,8,5},.42,2));
        assertThrows(IllegalArgumentException.class,()->m.fit(x,0));
        assertThrows(IllegalArgumentException.class,()->m.fit(x,11));
        assertThrows(IllegalArgumentException.class,()->restore(new byte[BYTES-1]));
        var raw=m.fit(x,3).bytes();
        ByteBuffer.wrap(raw).putDouble(8,Double.NaN);
        assertThrows(IllegalArgumentException.class,()->restore(raw));
    }
}
