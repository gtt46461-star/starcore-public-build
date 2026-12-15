package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Content-addressed immutable payloads. Neither a compressed representation nor
 * locale-dependent SQLite formatting participates in an identity. */
final class OriginBodyR24 {
    static final int MAX_RAW=4*1024*1024,MAX_STORED=1024*1024;
    static final String CODEC="CANONICAL_JSON_UTF8_GZIP_1";
    final String digest;
    final byte[] bytes;
    final int length;
    OriginBodyR24(Map<String,Object> fields){
        byte[] source=JsonR27.write(fields).getBytes(StandardCharsets.UTF_8);
        length=source.length;
        if(length==0||length>MAX_RAW)throw new IllegalArgumentException("R24_ORIGINAL_LENGTH");
        digest=HashingSU1.bytes(source);
        try(ByteArrayOutputStream out=new ByteArrayOutputStream()){
            try(GZIPOutputStream zip=new GZIPOutputStream(out)){zip.write(source);}
            bytes=out.toByteArray();
            if(bytes.length>MAX_STORED)throw new IllegalArgumentException("R24_ORIGINAL_STORAGE");
        }catch(IOException bad){throw new IllegalStateException("R24_ORIGINAL_ENCODING",bad);}
    }
    static Map<String,Object> read(String id,String codec,int n,byte[] bytes){
        if(!CODEC.equals(codec)||n<=0||n>MAX_RAW||bytes==null||bytes.length>MAX_STORED)
            throw new IllegalArgumentException("R24_ORIGINAL_HEADER");
        try(GZIPInputStream in=new GZIPInputStream(new ByteArrayInputStream(bytes))){
            byte[] raw=new byte[n];
            int off=0;
            while(off<n){
                int count=in.read(raw,off,n-off);
                if(count<=0)throw new EOFException();
                off+=count;
            }
            if(in.read()!=-1||!HashingSU1.bytes(raw).equals(id))throw new IllegalArgumentException("R24_ORIGINAL_DIGEST");
            String text=new String(raw,StandardCharsets.UTF_8);
            Map<String,Object> body=map(JsonR27.parse(text));
            if(!JsonR27.write(body).equals(text))throw new IllegalArgumentException("R24_ORIGINAL_CANONICAL");
            return body;
        }catch(IOException bad){throw new IllegalArgumentException("R24_ORIGINAL_CORRUPT",bad);}
    }
    @SuppressWarnings("unchecked")
    static Map<String,Object> map(Object value){
        if(!(value instanceof Map))throw new IllegalArgumentException("R24_ORIGINAL_MAP");
        return (Map<String,Object>)value;
    }
    static String string(Map<String,Object> row,String key){
        Object v=row.get(key);
        if(!(v instanceof String))throw new IllegalArgumentException("R24_ORIGINAL_STRING_"+key);
        return (String)v;
    }
    static long number(Map<String,Object> row,String key){
        Object v=row.get(key);
        if(!(v instanceof Long||v instanceof Integer))throw new IllegalArgumentException("R24_ORIGINAL_INTEGER_"+key);
        return ((Number)v).longValue();
    }
    static double real(Map<String,Object> row,String key){
        String value=string(row,key);
        double v=Double.parseDouble(value);
        if(!Double.isFinite(v)||!Double.toHexString(v).equals(value))throw new IllegalArgumentException("R24_ORIGINAL_REAL_"+key);
        return v;
    }
    static Map<String,Object> row(Cursor c){
        Map<String,Object> values=new TreeMap<>();
        for(int i=0;i<c.getColumnCount();i++){
            String key=c.getColumnName(i);
            if(values.containsKey(key))throw new IllegalStateException("R24_DUPLICATE_ORIGINAL_COLUMN_"+key);
            switch(c.getType(i)){
            case 0: values.put(key,null);break;
            case 1: values.put(key,c.getLong(i));break;
            case 2: values.put(key,Double.toHexString(c.getDouble(i)));break;
            case 3: values.put(key,c.getString(i));break;
            default:throw new IllegalArgumentException("R24_ORIGINAL_NEEDS_TYPED_ENCODING_"+key);
            }
        }
        return values;
    }
    static List<Map<String,Object>> rows(SQLiteDatabase db,int cap,String sql,String...args){
        List<Map<String,Object>> list=new ArrayList<>();
        try(Cursor c=db.rawQuery(sql,args)){
            while(c.moveToNext()){
                if(list.size()>=cap)throw new IllegalStateException("R24_AMBIGUOUS_ORIGINAL");
                list.add(row(c));
            }
        }
        return list;
    }
    static Map<String,Object> one(SQLiteDatabase db,String sql,String...args){
        List<Map<String,Object>> result=rows(db,1,sql,args);
        if(result.size()!=1)throw new IllegalStateException("R24_MISSING_ORIGINAL");
        return result.get(0);
    }
    private OriginBodyR24(){throw new AssertionError();}
}
