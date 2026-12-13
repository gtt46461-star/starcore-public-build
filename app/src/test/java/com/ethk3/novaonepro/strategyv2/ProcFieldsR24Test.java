package com.ethk3.novaonepro.strategyv2;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import static java.nio.charset.StandardCharsets.US_ASCII;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ProcFieldsR24Test {
    private static long[] read(String source,boolean status,int block)throws IOException{
        long[] result={-1,-1};
        MemoryBudgetR31.RuntimeProbe.procFieldsR24(new ByteArrayInputStream(source.getBytes(US_ASCII)){
            @Override public int read(byte[] b,int off,int len){return super.read(b,off,Math.min(block,len));}
        },status,result);
        return result;
    }
    @Test public void exactPhysicalUnitsAllowZeroAndAvoidScanningSecondProcFile()throws IOException{
        for(int block:new int[]{1,2,7,40,1024}){
            String record="08aa... [rollup]\nRssFile: 884 kB\nPss_Anon: 900 kB\nPss:\t 70 kB\nRss:  991 kB\n";
            assertArrayEquals(new long[]{70*1024,991*1024},read(record,false,block));
            assertArrayEquals(new long[]{-1,0},read("VmHWM: 10 kB\nVmRSS:\t 0 kB\n",true,block));
        }
        String head="Rss: 17 kB\nPss: 90 kB\n";
        ByteArrayInputStream input=new ByteArrayInputStream((head+new String(new char[65536])).getBytes(US_ASCII));
        MemoryBudgetR31.RuntimeProbe.procFieldsR24(input,false,new long[]{-1,-1});
        assertTrue(input.available()>=65536-1024);
    }
    @Test public void untrustedOrPartialDiagnosticsNeverCountAsZero()throws IOException{
        for(String value:new String[]{""," -3 kB"," 1 MB"," 1 kBX"," 1.0 kB"," 1"," 9223372036854775808 kB",
                " "+(Long.MAX_VALUE/1024+1)+" kB"," 42kB",new String(new char[128]).replace('\0',' ')+"2 kB"}){
            assertArrayEquals(value,new long[]{-1,-1},read("Pss:"+value+"\nRss:"+value+"\n",false,11));
        }
        assertArrayEquals(new long[]{-1,-1},read("Pss: 21 kB",false,2));
        assertArrayEquals(new long[]{-1,-1},read(new String(new char[65536])+"\nPss: 1 kB\n",false,1024));
        assertArrayEquals(new long[]{Long.MAX_VALUE/1024*1024,-1},read("Pss: "+(Long.MAX_VALUE/1024)+" kB\n",false,8));
    }
}
