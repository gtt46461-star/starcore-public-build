package com.ethk3.novaonepro;

import org.junit.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.Assert.*;

public final class ReportLineReader35Test {
    private static final int MAX=131072;
    private static byte[] row(int size) {
        byte[] b=new byte[size];
        Arrays.fill(b,(byte)'x');
        b[size-1]='\n';
        return b;
    }

    @Test public void consecutiveRowsSurviveReuseAndSplitMultibyteText() throws Exception {
        var source=new ByteArrayOutputStream();
        List<byte[]> expected=new ArrayList<>();
        byte[] text="中文\r\n".getBytes(StandardCharsets.UTF_8);
        for(int size:new int[]{1,8190,8192,8193,16387,MAX-1,MAX,1}){
            expected.add(row(size));expected.add(text);
        }
        for(byte[] b:expected)source.write(b);
        for(int chunk:new int[]{1,31,1025,8192}){
            var stream=new ByteArrayInputStream(source.toByteArray()){
                boolean empty=true;
                @Override public int read(byte[] b,int off,int len){
                    if(empty){empty=false;return 0;}
                    return super.read(b,off,Math.min(chunk,len));
                }
            };
            try(var reader=new ReportArchiveVerifierCP12.LineReader(stream,MAX)){
                List<byte[]> actual=new ArrayList<>();
                for(byte[] b;(b=reader.next())!=null;)actual.add(b);
                assertNull(reader.next());
                assertEquals(expected.size(),actual.size());
                for(int i=0;i<actual.size();i++)assertArrayEquals(expected.get(i),actual.get(i));
            }
        }
    }

    @Test public void returnedBytesAreOwnedAndBoundsIncludeFinalNewline() throws Exception {
        for(int limit:new int[]{1,2,512,8191,8192,8193,MAX}){
            var stream=new ByteArrayOutputStream();
            stream.write(row(limit));stream.write(row(limit));stream.write(row(limit+1));
            try(var reader=new ReportArchiveVerifierCP12.LineReader(new ByteArrayInputStream(stream.toByteArray()),limit)){
                byte[] first=reader.next();
                assertArrayEquals(row(limit),first);
                first[0]=0;
                assertArrayEquals(row(limit),reader.next());
                assertEquals("REPORT_JSONL_LINE_LIMIT",assertThrows(IOException.class,reader::next).getMessage());
            }
            byte[] last=row(limit);
            last[limit-1]='?';
            try(var reader=new ReportArchiveVerifierCP12.LineReader(new ByteArrayInputStream(last),limit)){
                assertEquals("REPORT_JSONL_UNTERMINATED",assertThrows(IOException.class,reader::next).getMessage());
                assertNull(reader.next());
            }
        }
    }

    @Test public void neverTreatIoFailureAsEndOfPage()throws Exception{
        var interrupted=new InputStream(){
            boolean open=true,first=true;
            @Override public int read(){throw new AssertionError("unbuffered read");}
            @Override public int read(byte[] b,int off,int n)throws IOException{
                if(!first)throw new IOException("broken input");
                first=false;b[off]='x';return 1;
            }
            @Override public void close(){open=false;}
        };
        try(var reader=new ReportArchiveVerifierCP12.LineReader(interrupted,MAX)){
            assertEquals("broken input",assertThrows(IOException.class,reader::next).getMessage());
        }
        assertFalse(interrupted.open);
        assertThrows(IllegalArgumentException.class,()->new ReportArchiveVerifierCP12.LineReader(interrupted,MAX+1));
        assertThrows(IllegalArgumentException.class,()->new ReportArchiveVerifierCP12.LineReader(interrupted,0));
    }
}
