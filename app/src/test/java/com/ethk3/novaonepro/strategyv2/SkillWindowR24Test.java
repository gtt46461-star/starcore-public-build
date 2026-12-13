package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SkillWindowR24Test {
    @Test public void fullRangeAndTailAlwaysRepresented(){
        for(int n:new int[]{0,1,199,200,201,319,320,398,399,419,500,501,20000,Integer.MAX_VALUE}){
            int count=Math.max(0,n-199);
            int[] keep=SkillWindowR24.visibleIndices(count);
            assertEquals(Math.min(count,120),keep.length);
            if(count==0)continue;
            assertEquals(0,keep[0]);assertEquals(count-1,keep[keep.length-1]);
            for(int i=1;i<keep.length;i++)assertTrue(keep[i]>keep[i-1]);
        }
        try{SkillWindowR24.visibleIndices(-1);fail("negative count");}
        catch(IllegalArgumentException expected){}
    }
    @Test public void displayedNoiseLimitsAreBitIdenticalToTheFullStream(){
        double[] p=new double[419];int[] y=new int[p.length];
        Arrays.fill(p,.30);
        for(int i=0;i<p.length;i++)y[i]=i%5==0?1:0;
        p[418]=1;
        List<double[]> full=BrierSkillR27.rolling(p,y,1,27);
        List<double[]> visible=SkillWindowR24.visibleRolling(p,y);
        assertEquals(120,visible.size());
        for(double[] v:visible)assertArrayEquals(full.get((int)v[0]-199),v,0);
        assertArrayEquals(full.get(219),visible.get(119),0);
        assertTrue(SkillWindowR24.visibleRolling(new double[199],new int[199]).isEmpty());
    }
}
