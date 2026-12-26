package com.ethk3.novaonepro;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;

public final class TensorScore35Test {
    @Test public void agreeBitwiseWithAllOriginalOrderedLagScores(){
        var engine=new V51TransitionTensorEngine();var r=new Random(6277);
        long scalar=0,tensor=0;int cases=0;
        for(int n:new int[]{12,23,24,25,48,64,240,500,719,720,721,723,732,733,1200,5000}){
            var data=rows(BASE,n);V51Models.DrawFrame[] h=new V51Models.DrawFrame[n];
            for(int t=0;t<n;t++){
                Models.Draw d=data.get(t);
                if(n!=25)for(int k=9;k>0;k--){int a=r.nextInt(k+1),v=d.numbers[k];d.numbers[k]=d.numbers[a];d.numbers[a]=v;}
                h[t]=new V51Models.DrawFrame(d.issue,d.numbers,d.openTime);
            }
            long start=System.nanoTime();double[][] out=engine.scoreSurface(h);
            tensor+=System.nanoTime()-start;
            var expert=new V51RelationGraphNumberExpert().evaluate(null,null,h);
            start=System.nanoTime();
            for(int d=0;d<10;d++)for(int k=0;k<10;k++){
                double expected=engine.score(h,k+1,d);assertEquals(expected,out[d][k],0);
                assertEquals(Double.doubleToLongBits(expected),Double.doubleToLongBits(expert.rawScore[d][k]));cases++;
            }
            scalar+=System.nanoTime()-start;
        }
        System.out.println("SYNTHETIC_RELATION_TENSOR scores="+cases+" scalarAndCheckNs="+scalar+" tensorNs="+tensor);
    }
}
