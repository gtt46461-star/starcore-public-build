package com.ethk3.novaonepro;

import java.io.IOException;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public final class PreparedPage35Test {
    private static V51RuntimeResult fixture(String status,String checksum){
        return new V51RuntimeResult(true,null,null,null,null,null,null,null,null,null,status,33,checksum);
    }
    private static void check(String status,String checksum)throws Exception{
        var data=PreparedCanonicalCodecR335.encode(fixture(status,checksum));
        var read=PreparedCanonicalCodecR335.decode(data);
        assertEquals(status,read.status);
        assertEquals(checksum,read.checksum);
        assertEquals(status==checksum,read.status==read.checksum);
        assertArrayEquals(data,PreparedCanonicalCodecR335.encode(read));
    }
    @Test public void pageCrossingAndAsciiScratchDoNotMergeDistinctReferences()throws Exception{
        for(int n:new int[]{1,1023,1024,1025,16383,16384,16385,32767,32768,32769,240017}){
            String s="a".repeat(n);
            check(s,new String(s));
            check(s,s);
            check(s+"数据➡𐊧",s+"\u0000");
        }
    }
    @Test public void wholeImageIsBoundedEvenWhenIndividualStringsAreLegal()throws Exception{
        String s="x".repeat(PreparedCanonicalCodecR335.MAX_BYTES/2);
        IOException failure=assertThrows(IOException.class,()->PreparedCanonicalCodecR335.encode(fixture(s,new String(s))));
        assertEquals("R335_CODEC_BYTE_BOUND",failure.getMessage());
        byte[] valid=PreparedCanonicalCodecR335.encode(fixture("a".repeat(2*32768),"b"));
        for(int length:new int[]{32767,32768,32769,65536,valid.length-1})
            assertThrows(IOException.class,()->PreparedCanonicalCodecR335.decode(Arrays.copyOf(valid,length)));
        check("retry","ok");
    }
}
