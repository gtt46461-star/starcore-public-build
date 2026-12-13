package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class SpoolPageR24Test {
    @Test public void interleavingDoesNotScanOtherSessionsOrDropAnOriginal(){
        List<File> all=new ArrayList<>();
        for(String name:Arrays.asList("0A","1A","2B","3A","4B","5B","6B","7B","8B"))all.add(new File(name));
        Collections.reverse(all);
        List<String> committed=new ArrayList<>();
        for(int expected:new int[]{2,1,1,4,1}){
            List<File> page=new ArrayList<>(),touched=new ArrayList<>();
            String failure=WriterHoldFaultsR31.selectSessionPageR24(all.toArray(new File[0]),page,4,
                    file->{touched.add(file);return file;},file->file.getName().substring(1));
            assertTrue(failure.isEmpty());
            assertEquals(expected,page.size());
            assertEquals(Math.min(all.size(),Math.min(expected+1,4)),touched.size());
            for(File file:page)committed.add(file.getName());
            assertTrue(all.removeAll(page));
        }
        assertTrue(all.isEmpty());
        assertEquals(Arrays.asList("0A","1A","2B","3A","4B","5B","6B","7B","8B"),committed);
    }

    @Test public void corruptOriginalReportedAndFollowingPageStillAvailable(){
        File[] rows={new File("2B"),new File("1A"),new File("0X")};
        List<String> page=new ArrayList<>();
        assertEquals("0X:bad envelope",WriterHoldFaultsR31.selectSessionPageR24(rows,page,4,file->{
            if(file.getName().equals("0X"))throw new IOException("bad envelope");
            return file.getName();
        },value->value.substring(1)));
        assertEquals(Collections.singletonList("1A"),page);
        assertThrows(IllegalArgumentException.class,()->WriterHoldFaultsR31.selectSessionPageR24(rows,page,4,File::getName,x->x));
        assertThrows(IllegalArgumentException.class,()->WriterHoldFaultsR31.selectSessionPageR24(rows,new ArrayList<>(),5,File::getName,x->x));
    }
}
