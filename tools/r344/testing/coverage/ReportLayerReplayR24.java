package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

/** Re-open a real report without changing the rights or version of its author. */
public final class ReportLayerReplayR24 {
    @SuppressWarnings("unchecked")
    static Map<String,Object> load(ZipFile z,String member)throws Exception{
        var entry=z.getEntry(member);
        if(entry==null||entry.getSize()<1||entry.getSize()>128L*1024*1024)throw new IOException(member);
        try(var in=z.getInputStream(entry)){
            return (Map<String,Object>)JsonR27.parse(new String(in.readAllBytes(),StandardCharsets.UTF_8));
        }
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] paths)throws Exception{
        if(paths.length==0)throw new IllegalArgumentException("archives");
        for(String path:paths)try(var zip=new ZipFile(path)){
            Map<String,Object> doc=load(zip,"R30_REPORT.json"),r=load(zip,ReportSemanticVerifierR31.RECEIPT);
            var rows=(Map<String,Object>)r.get("checks");
            var result=ReportLayersR24.read(doc,rows);
            if(r.containsKey(ReportLayersR24.KEY))ReportLayersR24.same(result,r.get(ReportLayersR24.KEY),"LAYER_REPLAY");
            System.out.println(JsonR27.write(result));
        }
    }
}
