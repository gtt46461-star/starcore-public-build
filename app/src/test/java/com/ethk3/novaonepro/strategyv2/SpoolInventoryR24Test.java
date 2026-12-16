package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class SpoolInventoryR24Test {
    @Rule public final TemporaryFolder temporary=new TemporaryFolder();
    @Test public void orderedPrefixMatchesOriginalAcrossSessionsCorruptionsAndLimits() throws IOException{
        File dir=temporary.newFolder("shared");
        Random random=new Random(7249L);
        for(int n:new int[]{0,1,2,4,5,24,80,767,2048}){
            List<String> names=new ArrayList<>();
            for(int i=0;i<n;i++){
                String name=WriterHoldFaultsR31.eventFileNameR24(1+random.nextInt(17),
                        StatsR27.sha256("session event "+i));
                names.add(name);
            }
            for(int repeat=0;repeat<16;repeat++){
                Collections.shuffle(names,random);
                File[] files=new File[n];
                for(int i=0;i<n;i++)files[i]=new File(dir,names.get(i));
                String[] original=names.toArray(new String[0]);
                int faulty=repeat==0?n:repeat%5;
                int limit=1+repeat%4;
                List<String> oldRead=new ArrayList<>(),newRead=new ArrayList<>();
                List<String> a=new ArrayList<>(),b=new ArrayList<>();
                String x=WriterHoldFaultsR31.selectSessionPageR24(files,a,limit,
                        f->read(dir,oldRead,f,faulty),s->s.substring(20,21));
                String y=WriterHoldFaultsR31.selectNamesR24(dir,original,b,limit,
                        f->read(dir,newRead,f,faulty),s->s.substring(20,21));
                assertEquals(oldRead,newRead);assertEquals(a,b);assertEquals(x,y);
                assertArrayEquals(names.toArray(),original);
                assertTrue(b.size()<=limit);
            }
        }
    }
    private static String read(File dir,List<String> observed,File file,int faulty)throws IOException{
        assertEquals(dir,file.getParentFile());
        observed.add(file.getName());
        if(observed.size()<=faulty)throw new IOException("CORRUPT");
        return file.getName();
    }
    @Test public void reopensChangingInventoryAndEnforcesTheOriginalFileLimit()throws IOException{
        File dir=temporary.newFolder("inventory");
        assertEquals(0,WriterHoldFaultsR31.eventNamesR24(dir).length);
        for(String ignored:Arrays.asList("a.evt.bak","writer.lock","a.evt.new","writer.EVT"))
            assertTrue(new File(dir,ignored).createNewFile());
        for(int i=0;i<2048;i++)assertTrue(new File(dir,i+".evt").createNewFile());
        String[] first=WriterHoldFaultsR31.eventNamesR24(dir);
        assertEquals(2048,first.length);
        assertTrue(new File(dir,"earliest.evt").createNewFile());
        assertEquals("WRITER_SPOOL_UNEXPECTED_COUNT",assertThrows(IOException.class,
                ()->WriterHoldFaultsR31.eventNamesR24(dir)).getMessage());
        assertTrue(new File(dir,"0.evt").delete());
        String[] after=WriterHoldFaultsR31.eventNamesR24(dir);
        assertEquals(2048,after.length);
        assertTrue(Arrays.asList(after).contains("earliest.evt"));
        assertFalse(Arrays.asList(first).contains("earliest.evt"));
        assertFalse(Arrays.asList(after).contains("0.evt"));
        assertThrows(IOException.class,()->WriterHoldFaultsR31.eventNamesR24(new File(dir,"not-present")));
        for(int invalid:new int[]{0,5})assertThrows(IllegalArgumentException.class,()->
                WriterHoldFaultsR31.selectNamesR24(dir,after,new ArrayList<>(),invalid,File::getName,s->s));
        assertThrows(IllegalArgumentException.class,()->WriterHoldFaultsR31.selectNamesR24(dir,after,
                new ArrayList<>(Collections.singletonList("a")),1,File::getName,s->s));
    }
}
