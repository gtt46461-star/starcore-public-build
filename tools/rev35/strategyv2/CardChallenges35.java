package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CardFieldR35.*;
import static org.junit.Assert.*;

final class CardChallenges35 {
    static int[] quantize(double[] p){
        int[] v=new int[10];double[] residue=new double[10];int left=1000000;
        for(int i=0;i<10;i++){
            assertTrue(Double.isFinite(p[i])&&p[i]>=0&&p[i]<=1);
            double scaled=p[i]*1000000;
            v[i]=(int)StrictMath.floor(scaled);
            left-=v[i];residue[i]=scaled-v[i];
        }
        assertTrue(left>=0&&left<=10);
        while(left-->0){
            int best=0;for(int j=1;j<10;j++)if(residue[j]>residue[best])best=j;
            v[best]++;residue[best]=-1;
        }
        return v;
    }
    static Map<String,List<Object>> run(Set<String> requested)throws Exception{
        var result=new TreeMap<String,List<Object>>();
        for(int k=0;k<4;k++){
            var d=CardInputs35.load("challenge-"+k+".bin");
            var m=new CardFieldR35();
            var same=CardRowsR35.visible(d,152,0,d.size());
            var before=m.predict(same);
            for(int i=24;i<152;i++)m.train(CardRowsR35.visible(d,i,0,d.size()),d.draws[i]);
            var after=m.predict(same);
            for(Law l:LAWS)if(requested.contains(l.kernel)){
                result.computeIfAbsent(l.kernel,x->new ArrayList<>()).add(Arrays.asList(
                        quantize(before.get(l)),quantize(after.get(l))));
            }
        }
        assertEquals(requested,result.keySet());
        return result;
    }
}
