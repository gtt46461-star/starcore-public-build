package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;
import static com.ethk3.novaonepro.ResearchExpertBankR35.*;

public final class ExpertBank35Test {
    static final int[] NEXT={9,0,1,2,3,4,5,6,7,8};
    static byte[] encode(ResearchExpertBankR35 bank)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        bank.write(new DataOutputStream(bytes));return bytes.toByteArray();
    }
    @Test public void originalLossAndFtrlUpdateRemainPortable()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            seed(db,241);
            ResearchExpertBankR35 seed=new ResearchExpertBankR35(),learned=seed;
            byte[] original=encode(seed);
            for(int n:new int[]{12,23,24,47,48,240,241}){
                long start=System.nanoTime();Input input=new Input(capture(db,n));
                Forecast first=seed.predict(input),before=learned.predict(input);
                assertEquals(first.digest,seed.predict(input).digest);
                for(int j=0;j<N;j++)ResearchSurfaceR35.rank(first.combine(j,0));
                assertEquals(0,first.weight(ONLINE,0),0);assertEquals(0,first.weight(7,0),0);
                if(learned.count>=3){
                    assertTrue(before.weight(ONLINE,0)>0);
                    assertNotEquals(.1,before.probability(ONLINE,0),1e-9);
                    assertFalse(Arrays.equals(first.combine(RELATION,1),before.combine(RELATION,1)));
                }
                double p=before.probability(10,9),loss=0;
                for(int i=0;i<10;i++)loss+=Math.pow(before.probability(10,i)-(i==9?1:0),2);
                double expected=.97*learned.skill(10,0)+.12*(Math.log(10*p)+.5*(.9-loss));
                learned=learned.applyReceipt(before,NEXT);
                assertEquals(expected,learned.skill(10,0),1e-12);
                assertArrayEquals(original,encode(seed));
                var restored=ResearchExpertBankR35.read(new DataInputStream(new ByteArrayInputStream(encode(learned))));
                assertArrayEquals(encode(learned),encode(restored));
                assertEquals(learned.predict(input).digest,restored.predict(input).digest);
                assertArrayEquals(encode(restored.applyReceipt(before,NEXT)),encode(learned.applyReceipt(before,NEXT)));
                assertThrows(IllegalArgumentException.class,()->seed.applyReceipt(first,new int[10]));
                System.out.println("SYNTHETIC_EXPERT depth="+n+" nextSkill="+expected+" elapsedNs="+(System.nanoTime()-start));
            }
            byte[] bad=encode(learned);bad[7]=0;
            assertThrows(IllegalArgumentException.class,()->ResearchExpertBankR35.read(
                    new DataInputStream(new ByteArrayInputStream(bad))));
            assertThrows(IllegalArgumentException.class,()->new Input(capture(db,24),VisibleMatrixSnapshot.build(capture(db,23))));
        }
    }
    @Test public void naturalTopIsAnOrderedSingleSiteK3(){
        Set<Integer> used=new HashSet<>();
        for(int i=0;i<1200;i++){
            int m=ResearchSurfaceR35.mask(i);assertTrue(used.add(m));
            assertEquals(3,Integer.bitCount(m&1023));assertEquals(i/120,m>>>10);
            int wins=0;
            for(int j=0;j<10;j++){
                int[] y=new int[10];for(int k=0;k<10;k++)y[k]=(j+k)%10;
                if(ResearchSurfaceR35.hit(i,y))wins++;
            }
            assertEquals(3,wins);
        }
    }
}
