package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/** The original ten-way distribution. No padding, truncation, normalization
 * or re-serialization is permitted at an evidence boundary. */
final class ProbabilityOriginalR24 {
    private ProbabilityOriginalR24(){}
    static final int COUNT=10,BYTES=80;
    static final String SIZE="R24_PROBABILITY_BYTES",MASS="R24_PROBABILITY_MASS",
            VALUE="R24_PROBABILITY_VALUE",TYPE="R24_PROBABILITY_TYPE",HASH="R24_PROBABILITY_HASH";
    static byte[] raw(Cursor c,int column){
        if(c.getType(column)!=Cursor.FIELD_TYPE_BLOB)throw new IllegalArgumentException(TYPE);
        byte[] bytes=c.getBlob(column);
        if(bytes==null||bytes.length!=BYTES)throw new IllegalArgumentException(SIZE);
        return bytes;
    }
    static double[] read(Cursor c,int column,String expected){
        return decode(raw(c,column),expected,PitGuardR30.PROB_SUM_TOLERANCE);
    }
    static double[] decode(byte[] bytes,String expected,double tolerance){
        if(bytes==null||bytes.length!=BYTES)throw new IllegalArgumentException(SIZE);
        if(expected!=null&&!expected.equals(StatsR27.sha256(bytes)))throw new IllegalArgumentException(HASH);
        ByteBuffer b=ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN);
        double[] v=new double[COUNT];
        double sum=0;
        for(int i=0;i<COUNT;i++){
            double p=b.getDouble();
            if(!Double.isFinite(p)||p<0||p>1)throw new IllegalArgumentException(VALUE);
            sum+=p;v[i]=p;
        }
        if(!Double.isFinite(tolerance)||tolerance<0||tolerance>PitGuardR30.PROB_SUM_TOLERANCE||
                Math.abs(1-sum)>tolerance)throw new IllegalArgumentException(MASS);
        return v;
    }
    static boolean valid(byte[] bytes,double tolerance){
        try{decode(bytes,null,tolerance);return true;}catch(IllegalArgumentException invalid){return false;}
    }
    static byte[] encode(double[] v){
        if(v==null||v.length!=COUNT)throw new IllegalArgumentException(SIZE);
        byte[] bytes=StoreR27.pack(v);
        decode(bytes,null,PitGuardR30.PROB_SUM_TOLERANCE);
        return bytes;
    }
    // Only a separately proven no-action row may use this non-distribution.
    static boolean abstention(byte[] bytes){
        return bytes!=null&&bytes.length==BYTES&&Arrays.equals(bytes,new byte[BYTES]);
    }
}
