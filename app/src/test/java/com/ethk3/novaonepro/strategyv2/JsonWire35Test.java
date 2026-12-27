package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public final class JsonWire35Test {
    private static String decimal(double x){
        return x==Math.rint(x)&&Math.abs(x)<1e15?(long)x+".0":Double.toString(x);
    }
    private static String quote(String input){
        StringBuilder b=new StringBuilder("\"");
        for(char c:input.toCharArray()){
            if(c=='"'||c=='\\')b.append('\\').append(c);
            else if(c=='\n')b.append("\\n");
            else if(c=='\r')b.append("\\r");
            else if(c=='\t')b.append("\\t");
            else if(c<32)b.append(String.format(Locale.ROOT,"\\u%04x",(int)c));
            else b.append(c);
        }
        return b.append('"').toString();
    }
    @Test public void canonicalBytesMatchTheOriginalForPrimitiveAndParsedNumbers(){
        double[] x=new double[4096];
        double[] limits={-0.,0.,1.,-1.,1.e15,1.e15-1.,-1.e15,Double.MAX_VALUE,
                Double.MIN_VALUE,Double.MIN_NORMAL,Math.nextDown(1.),Math.PI};
        Random r=new Random(351981);
        StringJoiner list=new StringJoiner(",","[","]");
        for(int j=0;j<x.length;j++){
            double a;
            do{a=Double.longBitsToDouble(r.nextLong());}while(!Double.isFinite(a));
            x[j]=j<limits.length?limits[j]:a;
            list.add(decimal(x[j]));
        }
        int[] y={Integer.MIN_VALUE,0,Integer.MAX_VALUE};
        Map<String,Object> map=new TreeMap<>(Comparator.reverseOrder());
        map.put("sites",x);map.put("counts",y);map.put("empty",new int[0]);map.put("n",Long.MAX_VALUE);
        String expected="{\"counts\":[-2147483648,0,2147483647],\"empty\":[],\"n\":9223372036854775807,\"sites\":"+list+"}";
        assertEquals(expected,JsonR27.write(map));
        assertEquals(expected,JsonR27.writeCursorR24(map));
        assertEquals(expected,JsonR27.write(JsonR27.parse(expected)));
        assertEquals(expected,JsonR27.writeCursorR24(JsonR27.parseCursorR24(expected)));
    }
    @Test public void everyUtf16CodeUnitAndNestedEscapedRunRoundTrip(){
        StringBuilder text=new StringBuilder();
        for(int i=0;i<65536;i++)text.append((char)i);
        for(String value:new String[]{"","simple","\\","开\n奖\\\r\t\"","𐊧",text.toString()}){
            String expected=quote(value);
            assertEquals(expected,JsonR27.write(value));
            assertEquals(expected,JsonR27.writeCursorR24(value));
            assertEquals(value,JsonR27.parse(expected));
            assertEquals(value,JsonR27.parseCursorR24(expected));
            assertEquals(value,JsonR27.parse((String)JsonR27.parse(JsonR27.write(expected))));
        }
    }
    @Test public void truncatedDuplicateAndNonFiniteInputsStillFail(){
        for(String text:new String[]{"\"","\"abc","\"a\\","\"\\u0","{\"x\":0,\"\\u0078\":1}","[1]{}"}){
            assertThrows(IllegalArgumentException.class,()->JsonR27.parse(text));
            assertThrows(IllegalArgumentException.class,()->JsonR27.parseCursorR24(text));
        }
        for(double n:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY}){
            assertThrows(IllegalArgumentException.class,()->JsonR27.write(new double[]{.1,n}));
            assertThrows(IllegalArgumentException.class,()->JsonR27.writeCursorR24(new double[]{.1,n}));
        }
    }
    @Test public void longPrivateCursorRemainsInterruptibleAndRetryHasIdenticalBytes(){
        String text=("带换行的历史\n\"".repeat(4200));
        String raw=JsonR27.write(text);
        for(Runnable op:new Runnable[]{()->JsonR27.writeCursorR24(text),()->JsonR27.parseCursorR24(raw)}){
            AtomicInteger polls=new AtomicInteger();
            assertThrows(CooperativeContinuationR26.EndSpareR24.class,()->
                    CooperativeContinuationR26.inSpareTimeR24(()->polls.incrementAndGet()==4,()->{op.run();return true;}));
            assertEquals(4,polls.get());
            assertEquals(raw,JsonR27.writeCursorR24(text));
            assertEquals(text,JsonR27.parseCursorR24(raw));
        }
    }
}
