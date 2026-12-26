package com.ethk3.novaonepro;

import java.io.*;
import org.junit.Test;
import android.database.sqlite.SQLiteDatabase;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;

public final class SlowFilter35Test {
    private static final class Exhaust {
        int permutations;
        long sum;
        long[] joint=new long[100],single=new long[10];
        void append(int at,int left,long score,int a,int b){
            if(at==10){permutations++;sum+=score;single[a]+=score;joint[10*a+b]+=score;return;}
            for(int mask=left;mask!=0;mask&=mask-1){
                int k=Integer.numberOfTrailingZeros(mask);
                append(at+1,left^(1<<k),score*(at==k?3:1),at==2?k:a,at==6?k:b);
            }
        }
    }
    @Test public void exhaustTheTenFactorialOutcomesWithoutAssumingSiteIndependence()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            seed(db,24);
            var m=VisibleMatrixSnapshot.build(capture(db,24));
            var x=new SlowFilter.Inputs(m);
            Exhaust e=new Exhaust();e.append(0,1023,1,0,0);
            assertEquals(3628800,e.permutations);
            for(int k=0;k<10;k++){
                assertEquals(e.single[k]/(double)e.sum,x.single(1,2,k),0);
                for(int j=0;j<10;j++){
                    assertEquals(e.joint[k*10+j]/(double)e.sum,x.pair(1,2,k,6,j),0);
                    assertEquals(k==j?x.single(1,2,k):0,x.pair(1,2,k,2,j),0);
                    assertEquals(k==j?0:1./90,x.pair(0,2,k,6,j),0);
                }
            }
            System.out.println("SYNTHETIC_PERMUTATIONS n="+e.permutations+" Z="+e.sum);
        }
    }
    @Test public void posteriorIsConditionedOnAllPositionsAndSurvivesAByteReplay()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            seed(db,48);
            var m=VisibleMatrixSnapshot.build(capture(db,48));var x=new SlowFilter.Inputs(m);
            int[] truth={0,1,2,3,4,5,6,7,8,9};
            SlowFilter init=new SlowFilter(),after=init.applyReceipt(x,truth);
            assertEquals(0,init.count);assertEquals(1,after.count);
            assertTrue(after.weight(1)>.4);assertTrue(after.weight(1)>after.weight(0));
            assertTrue(after.weight(0)>after.weight(2));assertEquals(after.weight(1),after.weight(11),0);
            assertEquals(Math.pow(3,10),after.weight(1)/after.weight(2),1e-9);
            double[] z=after.predict(x),old=init.predict(x);
            assertTrue(z[0]>old[0]);assertTrue(z[99]>old[99]);
            for(int p=0;p<10;p++){
                double row=0,col=0;
                for(int k=0;k<10;k++){row+=z[10*p+k];col+=z[10*k+p];}
                assertEquals(1,row,1e-12);assertEquals(1,col,1e-12);
            }
            int a=2*1024+7,b=6*1024+7,c=2*1024+56;
            assertEquals(z[20]+z[21]+z[22],after.both(x,a,a),1e-12);
            assertEquals(0,after.both(x,a,c),0);assertEquals(after.both(x,a,b),after.both(x,b,a),1e-12);
            assertThrows(IllegalArgumentException.class,()->after.applyReceipt(x,new int[10]));
            assertThrows(IllegalArgumentException.class,()->after.both(x,-1,c));
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(DataOutputStream out=new DataOutputStream(bytes)){x.write(out);after.write(out);}
            try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))){
                var frozen=new SlowFilter.Inputs(in);var copy=SlowFilter.read(in);
                assertEquals(-1,in.read());assertEquals(after.count,copy.count);
                assertArrayEquals(z,copy.predict(frozen),0);
                assertEquals(after.both(x,a,b),copy.both(frozen,a,b),0);
                int[] changed={0,1,2,3,4,5,6,7,9,8};
                assertNotEquals(after.applyReceipt(x,truth).weight(1),copy.applyReceipt(frozen,changed).weight(1),1e-15);
            }
        }
    }
}
