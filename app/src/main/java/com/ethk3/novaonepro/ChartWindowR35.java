package com.ethk3.novaonepro;

import android.database.Cursor;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

/** Streaming identity of the ordered rows actually consumed by a legacy
 * chart. A source query can be much larger than the plotted series. */
final class ChartWindowR35 {
    private final MessageDigest digest;
    private final String unit;
    private final byte[] scratch=new byte[8];
    private String first,last,seal;
    private long count,rejected;
    ChartWindowR35(String unit){
        this.unit=unit;
        try{digest=MessageDigest.getInstance("SHA-256");}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        bytes(unit.getBytes(StandardCharsets.UTF_8));
    }
    private void number(long v){
        for(int i=7;i>=0;i--){scratch[i]=(byte)v;v>>>=8;}
        digest.update(scratch);
    }
    private void bytes(byte[] value){
        number(value.length);
        digest.update(value);
    }
    void row(Cursor c,int from,int to,boolean valid){
        if(seal!=null)throw new IllegalStateException("R35_WINDOW_SEALED");
        count++;
        if(!valid)rejected++;
        String a=c.getString(from),b=c.getString(to);
        if(a!=null&&(first==null||a.compareTo(first)<0))first=a;
        if(b!=null&&(last==null||b.compareTo(last)>0))last=b;
        digest.update((byte)(valid?1:0));
        int fields=c.getColumnCount();
        number(fields);
        for(int i=0;i<fields;i++){
            int type=c.getType(i);
            digest.update((byte)type);
            switch(type){
                case Cursor.FIELD_TYPE_NULL:break;
                case Cursor.FIELD_TYPE_INTEGER:number(c.getLong(i));break;
                case Cursor.FIELD_TYPE_FLOAT:number(Double.doubleToLongBits(c.getDouble(i)));break;
                case Cursor.FIELD_TYPE_BLOB:bytes(c.getBlob(i));break;
                case Cursor.FIELD_TYPE_STRING:bytes(c.getString(i).getBytes(StandardCharsets.UTF_8));break;
                default:throw new IllegalArgumentException("R35_WINDOW_TYPE");
            }
        }
    }
    String sha(){
        if(seal==null)seal=ReportArchiveCP4.hex(digest.digest());
        return seal;
    }
    void publish(Map<String,Object> output){
        output.put("settledWindowR35",sha());
        output.put("windowUnitR35",unit);
        output.put("windowRowsR35",count);
        output.put("rejectedIssuesR35",rejected);
        output.put("firstSourceIssueR35",first);
        output.put("lastSourceIssueR35",last);
    }
}
