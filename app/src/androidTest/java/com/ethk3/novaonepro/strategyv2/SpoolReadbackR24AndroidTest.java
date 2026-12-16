package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.content.ContextWrapper;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.ReportJobJournalCP12;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.Files;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Closed file fixture. No app DB, business receipt, or live spool is used. */
@RunWith(AndroidJUnit4.class)
public final class SpoolReadbackR24AndroidTest {
    private static final String SESSION="00112233-4455-6677-8899-aabbccddeeff";
    private static final String OTHER="10112233-4455-6677-8899-aabbccddeeff";
    private static Map<String,Object> original(int i){
        String id=StatsR27.sha256("spool test "+i),detail="验证读回 "+i;
        long stamp=1800000000000L+i;
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("id",id);row.put("wall",stamp);row.put("elapsed",2L);
        row.put("task","test");row.put("owner","test");row.put("operation","write");row.put("fence",12L);
        row.put("outcome","COMMITTED");row.put("boot","local");row.put("details",detail);
        row.put("payload",HashingSU1.fields(id,detail,"COMMITTED","local",Long.toString(stamp),"2"));
        return row;
    }
    private static String envelope(Map<String,Object> row,String session){
        String body=JsonR27.write(row);
        var record=new LinkedHashMap<String,Object>();
        record.put("session",session);record.put("body",body);
        record.put("sha256",HashingSU1.fields(session,body));
        return JsonR27.write(record);
    }
    // Keep retirement private. Invoke the same methods as the owner.
    private static Method function(String name,Class<?>... types)throws Exception{
        Class<?> spool=Class.forName(WriterHoldFaultsR31.class.getName()+"$DurableSpool");
        Method m=spool.getDeclaredMethod(name,types);
        m.setAccessible(true);return m;
    }
    private interface Check{void run()throws Exception;}
    private static void rejected(Check op)throws Exception{
        try{op.run();fail("changed event was accepted");}
        catch(InvocationTargetException bad){assertTrue(bad.getCause() instanceof IOException);}
    }
    @Test public void wholePageIsReadUnderLockBeforeFirstRetirement()throws Exception{
        Context base=ApplicationProvider.getApplicationContext();
        File temp=Files.createTempDirectory(base.getCacheDir().toPath(),"isolated-spool-").toFile();
        Context app=new ContextWrapper(base){
            @Override public File getNoBackupFilesDir(){return temp;}
        };
        File dir=new File(temp,"r344-writer-fault-spool");
        assertTrue(dir.mkdir());
        var select=function("page",Context.class,List.class,int.class);
        var verify=function("verified",Context.class,List.class);
        var retire=function("retire",Context.class,List.class,Map.class);
        List<File> files=new ArrayList<>();
        List<Object> batch=new ArrayList<>();
        for(int i=0;i<4;i++){
            var row=original(i);
            File f=new File(dir,WriterHoldFaultsR31.eventFileNameR24((long)row.get("wall"),(String)row.get("id")));
            ReportJobJournalCP12.writeAtomic(f,envelope(row,SESSION));files.add(f);
        }
        select.invoke(null,app,batch,4);
        assertEquals(4,batch.size());
        Object checked=verify.invoke(null,app,batch);
        File last=files.get(3);
        byte[] wire=Files.readAllBytes(last.toPath());
        for(int n=0;n<4;n++){
            byte[] bad=Arrays.copyOf(wire,new int[]{0,wire.length-1,wire.length,wire.length+1}[n]);
            if(n==2)bad[bad.length/2]^=1;
            Files.write(last.toPath(),bad);
            rejected(()->verify.invoke(null,app,batch));
            rejected(()->retire.invoke(null,app,batch,checked));
            for(File f:files)assertTrue(f.exists());
        }
        var decoder=Class.forName(WriterHoldFaultsR31.class.getName()+"$Event")
                .getDeclaredConstructor(Map.class,String.class);
        decoder.setAccessible(true);
        List<Object> retry=Collections.singletonList(decoder.newInstance(original(3),SESSION));
        for(String field:List.of("task","owner","operation","fence","session")){
            var different=original(3);
            if(field.equals("fence"))different.put(field,13L);
            else if(!field.equals("session"))different.put(field,"other");
            ReportJobJournalCP12.writeAtomic(last,envelope(different,field.equals("session")?OTHER:SESSION));
            rejected(()->verify.invoke(null,app,retry));
            rejected(()->retire.invoke(null,app,batch,checked));
            for(File f:files)assertTrue(f.exists());
        }
        Files.write(last.toPath(),wire);
        assertEquals(1,((Map<?,?>)verify.invoke(null,app,retry)).size());
        assertEquals(4,((Map<?,?>)verify.invoke(null,app,batch)).size());
        retire.invoke(null,app,batch,checked);
        for(File f:files)assertFalse(f.exists());
    }
}
