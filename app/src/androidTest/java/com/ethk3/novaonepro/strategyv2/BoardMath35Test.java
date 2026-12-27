package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

/** Executes the installed computation, including a forced cancellation at
 * every partial matching boundary. The reference is the original recurrence. */
public final class BoardMath35Test {
    private final BoardOrderR24.Partition model=new BoardOrderR24.Partition();
    private final double[] prefix=new double[1024],adjoint=new double[1024];
    private final double[] actual=new double[100],expected=new double[100];
    private static void bits(double a,double b){
        assertEquals(Double.doubleToRawLongBits(a),Double.doubleToRawLongBits(b));
    }
    private void compare(double[] x){
        double ref=BoardOrderR24.Partition.javaSolve(x,expected,prefix,adjoint);
        double[] untouched=x.clone();
        bits(ref,model.solve(x,actual));
        assertArrayEquals(untouched,x,0.);
        for(int i=0;i<10;i++){
            double row=0.,col=0.;
            for(int j=0;j<10;j++){
                bits(expected[10*i+j],actual[10*i+j]);
                row+=actual[10*i+j];col+=actual[10*j+i];
            }
            assertEquals(1.,row,1.e-12);
            assertEquals(1.,col,1.e-12);
        }
    }
    @Test public void allEdgesPreserveTheExactJointDistribution(){
        Random r=new Random(351051);
        double[] x=new double[100];
        Arrays.fill(x,1.);
        compare(x);
        bits(3628800.,model.solve(x,actual));
        for(int i=0;i<100;i++)x[i]=i%11==0?1.:0.;
        compare(x);
        for(int k=0;k<128;k++){
            for(int i=0;i<100;i++)x[i]=StrictMath.exp(8*r.nextDouble()-4);
            compare(x);
        }
        System.out.println("R35_MATCHING native="+BoardMathR35.AVAILABLE+" boards=130 cells=13000");
    }
    @Test public void eachInterruptedPassIsPrivateAndCanRetry(){
        double[] x=new double[100];Arrays.fill(x,1.);
        for(int limit=2;limit<=9;limit++){
            final int n=limit;
            AtomicInteger polls=new AtomicInteger();
            Arrays.fill(actual,-1.);
            assertThrows(CooperativeContinuationR26.EndSpareR24.class,()->
                    CooperativeContinuationR26.inSpareTimeR24(()->polls.incrementAndGet()==n,()->model.solve(x,actual)));
            assertEquals(n,polls.get());
            for(double cell:actual)bits(-1.,cell);
            compare(x);
        }
    }
    private static void equal(double[] x,double[] y){
        assertEquals(x.length,y.length);
        for(int k=0;k<x.length;k++)bits(x[k],y[k]);
    }
    @Test public void samePosteriorAcrossScaleChangesAndDelayedFeedback(){
        Random r=new Random(35252);
        int[] y={4,6,9,7,5,8,1,10,3,2};
        for(boolean path:new boolean[]{false,true})for(int h=0;h<4;h++){
            int d=path?6:4;
            var a=new BoardJourneyR24.Projection(BoardJourneyR24.WIDTH[h],path);
            var b=new BoardJourneyR24.Projection(BoardJourneyR24.WIDTH[h],path);
            var record=new BoardJourneyR24.Stamp(path);
            double[] issued=new double[400];
            for(int t:new int[]{1,2,4,4,18,21,108,1125,8765}){
                record.issued=Math.max(0,t-1-r.nextInt(60));
                for(int k=0;k<record.basis.length;k++)record.basis[k]=k%19==0?-0.:(r.nextDouble()-.5)*1.e3;
                for(int k=0;k<400;k++){
                    record.nativeP[k]=r.nextDouble();issued[k]=r.nextDouble();
                    if(path)record.proposal[k]=r.nextDouble()-.5;
                }
                double[] reference=record.basis.clone();
                BoardJourneyR24.Projection.normalizeJava(reference,h*d*100,d);
                BoardJourneyR24.Projection.normalize(record.basis,h*d*100,d);
                equal(reference,record.basis);
                b.age(t);
                double w=StrictMath.pow(b.retain,t-1-record.issued);
                b.updateJava(record,h,y,issued,w);
                b.weight+=w;b.updates++;
                a.learn(record,h,y,issued,t);
                equal(reference,record.basis);
                equal(b.normal,a.normal);equal(b.rhs,a.rhs);
                bits(b.improvement,a.improvement);bits(b.magnitude,a.magnitude);bits(b.weight,a.weight);
                if(path){
                    bits(b.credit.product,a.credit.product);bits(b.credit.energy,a.credit.energy);
                    bits(b.credit.variability,a.credit.variability);bits(b.credit.fraction(),a.credit.fraction());
                    assertEquals(b.credit.proposed,a.credit.proposed);assertEquals(b.credit.applied,a.credit.applied);
                }
                a.fit();b.fit();equal(b.beta,a.beta);
            }
        }
    }
    @Test public void shapeRefusalPrecedesAnyOutput(){
        double[] gram=new double[36],rhs=new double[6],v=new double[5];
        Arrays.fill(gram,7.);
        double[] original=gram.clone();
        assertThrows(IllegalArgumentException.class,()->BoardJourneyR24.Projection.normalize(gram,-1,4));
        assertThrows(IllegalArgumentException.class,()->BoardJourneyR24.Projection.normalize(gram,0,3));
        assertThrows(IllegalArgumentException.class,()->BoardJourneyR24.Projection.normalize(gram,0,6));
        equal(original,gram);
        if(!BoardMathR35.AVAILABLE)return;
        assertThrows(IllegalArgumentException.class,()->BoardMathR35.normalize(gram,-1,4));
        assertThrows(IllegalArgumentException.class,()->BoardMathR35.normalize(gram,0,3));
        assertThrows(IllegalArgumentException.class,()->BoardMathR35.update(6,4,1.,new double[2400],new int[10],
                new double[400],new double[400],new double[400],gram,rhs,v));
        assertThrows(IllegalArgumentException.class,()->BoardMathR35.update(6,3,1.,new double[2400],new int[10],
                new double[400],new double[400],null,gram,rhs,v));
        assertThrows(IllegalArgumentException.class,()->BoardMathR35.update(6,3,1.,new double[2399],new int[10],
                new double[400],new double[400],new double[400],gram,rhs,v));
        equal(original,gram);equal(new double[6],rhs);equal(new double[5],v);
    }
    @Test public void invalidBoardsDoNotPublishAUniformForecast(){
        for(double wrong:new double[]{0.,Double.NaN,Double.POSITIVE_INFINITY}){
            double[] x=new double[100];Arrays.fill(x,wrong);
            Arrays.fill(actual,-1.);
            assertThrows(IllegalStateException.class,()->model.solve(x,actual));
            for(double cell:actual)bits(-1.,cell);
        }
        assertThrows(IllegalArgumentException.class,()->model.solve(expected,expected));
        assertThrows(IllegalArgumentException.class,()->model.solve(expected,new double[99]));
        if(BoardMathR35.AVAILABLE){
            assertThrows(IllegalArgumentException.class,()->BoardMathR35.partition(new double[99],actual));
            assertThrows(IllegalArgumentException.class,()->BoardMathR35.partition(expected,null));
        }
    }
}
