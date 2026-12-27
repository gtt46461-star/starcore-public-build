package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class BoardOperator35Test {
    private static void equal(double[] a,double[] b){
        assertEquals(a.length,b.length);
        for(int k=0;k<a.length;k++)assertEquals(Double.doubleToRawLongBits(a[k]),Double.doubleToRawLongBits(b[k]));
    }
    private static void permute(int[] x,Random r){
        for(int i=0;i<x.length;i++){
            int j=r.nextInt(i+1);
            x[i]=x[j];x[j]=i;
        }
    }
    @Test public void rankTiesAndDirectedRankChangesKeepAllSevenCoordinates(){
        var q=new BoardFieldR24.Ticket();
        var a=new BoardOrderR24.Receipt();
        var b=new BoardOrderR24.Receipt();
        var r=new Random(351390);
        for(int t=0;t<128;t++){
            q.issued=t;
            for(int j=0;j<400;j++)q.predictions[j]=switch(t%4){
                case 0 -> r.nextDouble();
                case 1 -> .1+r.nextInt(20)*1.e-13;
                case 2 -> j%10*.01;
                default -> .1;
            };
            BoardOrderR24.encodeJava(q,a);BoardOrderR24.encode(q,b);
            assertArrayEquals(a.keys,b.keys);
            assertEquals(t,b.issued);
        }
    }
    @Test public void sameTwoSidedStateAndPaidAdjointsAtEveryScale(){
        Random r=new Random(352004);
        double[] l=new double[400],right=new double[400],x=new double[400],d=new double[100];
        double[] a=new double[100],b=new double[100],c=new double[100],e=new double[100];
        for(int n=0;n<80;n++){
            for(double[] data:new double[][]{l,right,x,d})
                for(int i=0;i<data.length;i++)data[i]=i%13==0?-0.:r.nextGaussian();
            double[] z=new double[400];Arrays.fill(z,1001.);
            double[] want=z.clone();
            for(int offset=0;offset<400;offset+=100){
                BoardInnovationR24.productJava(l,right,x,offset,want);
                BoardInnovationR24.product(l,right,x,offset,z);
                equal(want,z);
                BoardInnovationR24.backwardJava(x,offset,d,a,b);
                BoardInnovationR24.backward(x,offset,d,c,e);
                equal(a,c);equal(b,e);
            }
        }
    }
    @Test public void failedOffsetsAndOverlappingNativeDestinationsCannotPublish(){
        if(!BoardMathR35.AVAILABLE)return;
        double[] data=new double[400],out=new double[100];
        short[] keys=new short[700];
        Arrays.fill(out,83.);Arrays.fill(keys,(short)19);
        assertThrows(IllegalArgumentException.class,()->BoardMathR35.order(new double[399],keys));
        for(short v:keys)assertEquals(19,v);
        assertThrows(IllegalArgumentException.class,()->BoardMathR35.derivative(data,301,data,out,data));
        assertThrows(IllegalArgumentException.class,()->BoardMathR35.derivative(data,300,data,out,out));
        assertThrows(IllegalArgumentException.class,()->BoardMathR35.innovation(data,data,data,-1,out));
        assertThrows(IllegalArgumentException.class,()->BoardMathR35.innovation(data,data,data,100,data));
        for(double v:out)assertEquals(83.,v,0.);
        for(double v:data)assertEquals(0.,v,0.);
    }
    @Test public void orbitAndLocalContrastsRetainTheOriginalCoordinateSystem(){
        Random r=new Random(351465);
        var q=new BoardFieldR24.Ticket();
        for(String law:new String[]{BoardAdaptiveR24.ORBIT,BoardAdaptiveR24.LOCAL}){
            var model=new BoardAdaptiveR24(law);
            for(int t=0;t<64;t++){
                permute(q.row,r);permute(q.column,r);permute(q.context,r);
                for(int i=0;i<400;i++)q.predictions[i]=r.nextDouble();
                double[] got=new double[400],expected=new double[400];
                model.inputs(q,got);
                int[] rows=new int[10],cols=new int[10],inverse=new int[10];
                for(int j=0;j<10;j++){rows[q.row[j]]=j;cols[q.column[j]]=j;inverse[q.context[j]]=j;}
                for(int i=0;i<10;i++)for(int j=0;j<10;j++){
                    int edge=10*i+j;
                    expected[edge]=BoardAdaptiveR24.centered(q,3,i,j);
                    for(int h=0;h<3;h++){
                        int a=q.row[i],b=q.column[j];
                        if(law.equals(BoardAdaptiveR24.ORBIT)){
                            if(h==0){a=q.context[a];b=q.context[b];}
                            if(h==1){a=inverse[a];b=inverse[b];}
                            if(h==2){a=q.context[q.context[a]];b=inverse[inverse[b]];}
                        }
                        expected[(h+1)*100+edge]=BoardAdaptiveR24.centered(q,h,rows[a],cols[b])
                                -BoardAdaptiveR24.centered(q,h+1,rows[a],cols[b]);
                    }
                }
                equal(expected,got);
            }
        }
    }
}
