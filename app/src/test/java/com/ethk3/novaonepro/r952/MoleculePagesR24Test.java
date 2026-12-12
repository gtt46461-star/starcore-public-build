package com.ethk3.novaonepro.r952;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.r952.MoleculeSeedPageCP12.*;
import static org.junit.Assert.*;

public class MoleculePagesR24Test {
    @Test public void realAssetWithShortReadsAndPartialTypedPage()throws Exception{
        Path p=Paths.get("src/main/assets/research/cp4_molecule_seeds.jsonl");
        byte[] b=Files.readAllBytes(Files.exists(p)?p:Paths.get("app").resolve(p));
        assertEquals(BYTES,b.length);assertEquals(SHA,OptimizerR24.hash(b));
        Cursor pos=Cursor.zero();int pages=0;
        while(pos.row<ROWS){
            final Cursor before=pos;
            InputStream in=new ByteArrayInputStream(b,(int)pos.offset,b.length-(int)pos.offset){
                @Override public synchronized int read(byte[] b,int off,int len){return super.read(b,off,Math.min(len,47));}
            };
            Page page=prepare(in,before,ROWS,Long.MAX_VALUE,System::nanoTime);
            assertTrue(page.bytesRead<=PAGE_BYTES);assertTrue(page.rawRows.size()<=25);
            if(pages++==21)page=completedPrefix(page,2);
            pos=page.after;assertTrue(pos.row>before.row);assertTrue(pos.offset>before.offset);
            pos=new Cursor(pos.row,pos.offset,pos.generation,pos.prefix,pos.shaState());
        }
        assertTrue(pos.fullyVerified());assertEquals(169,pages);assertEquals(BYTES,pos.offset);
    }
    @Test public void deadlineAndBrokenInput()throws Exception{
        byte[] raw="one\ntwo\nthree\n".getBytes("UTF-8");long[] now={0L};
        assertNull(prepare(new ByteArrayInputStream(raw),Cursor.zero(),3,1,()->1));
        Page one=prepare(new ByteArrayInputStream(raw),Cursor.zero(),3,2,()->now[0]++);
        assertEquals(1,one.after.row);assertEquals(4,one.after.offset);
        assertEquals(OptimizerR24.hash(Arrays.copyOf(raw,4)),one.after.prefix);
        assertThrows(EOFException.class,()->prepare(new ByteArrayInputStream(new byte[]{1}),Cursor.zero(),1,1,()->0));
        for(byte[] bad:new byte[][]{{13,10},{10},{(byte)255,10}}){
            assertThrows(IllegalStateException.class,()->prepare(new ByteArrayInputStream(bad),Cursor.zero(),1,1,()->0));
        }
    }
}
