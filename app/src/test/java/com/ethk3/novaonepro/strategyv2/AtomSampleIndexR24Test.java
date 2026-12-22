package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import com.ethk3.novaonepro.strategyv2.AtomNetSampleArchiveR324.Row;
import com.ethk3.novaonepro.strategyv2.AtomNetSampleArchiveR324.Segment;
import java.io.IOException;
import java.util.*;
import org.junit.Test;

public class AtomSampleIndexR24Test {
    static MemoryBudgetR31 memory(long used){
        return new MemoryBudgetR31(()->{
            long now=System.nanoTime();
            return new MemoryBudgetR31.Measurement(19,"offset-test",256L<<20,used,-1,-1,-1,null,now,now);
        },new MemoryBudgetR31.Config());
    }
    static Segment segment(int first,int count,int size){
        String ds=StatsR27.sha256("ds"),op=AtomNetSampleArchiveR324.SUPPORTED_OPERATORS[1];
        List<Row> rows=new ArrayList<>();
        StringBuilder hashes=new StringBuilder(op);
        for(int i=first;i<first+count;i++){
            byte[] features=new byte[size+8*(i%5)];
            new Random(i).nextBytes(features);
            int position=i%10+1,hit=i%2,number=(i*3)%10;
            String issue="期-"+(i/10);
            String hash=AtomNetPublicationR31.sampleHash(new Object[]{ds,i,issue,position,features,hit,number});
            rows.add(new Row(i,issue,position,features,hit,number,hash));
            hashes.append('|').append(hash);
        }
        return new Segment(StatsR27.sha256("pub"+first),ds,op,StatsR27.sha256(hashes.toString()),
                StatsR27.sha256("state"),first,rows);
    }
    static List<Row> read(Segment s,byte[] bytes,String hash,Set<Integer> ids,AtomSampleIndexR24 table)throws IOException{
        return AtomNetSampleArchiveR324.requested(bytes,hash,s.publication,s.dataset,s.operator,s.digest,s.state,
                s.first,s.rows.size(),ids,table);
    }
    static void equal(List<Row> expected,List<Row> actual){
        assertEquals(expected.size(),actual.size());
        for(int i=0;i<expected.size();i++){
            Row a=expected.get(i),b=actual.get(i);
            assertEquals(a.index,b.index);assertEquals(a.position,b.position);assertEquals(a.issue,b.issue);
            assertEquals(a.number,b.number);assertEquals(a.hit,b.hit);assertEquals(a.hash,b.hash);
            assertArrayEquals(a.features,b.features);
        }
    }
    @Test public void firstLastMixedEveryRowAndDefensiveCopies()throws Exception{
        AtomSampleIndexR24 table=new AtomSampleIndexR24(memory(9L<<20));
        for(int count:new int[]{1,77,120}){
            Segment s=segment(120*count,count,112);
            byte[] b=AtomNetSampleArchiveR324.encode(s);String hash=StatsR27.sha256(b);
            Set<Integer> ids=new LinkedHashSet<>(Arrays.asList(s.first+count-1,s.first,s.first+count/2,-3));
            assertNull(table.find(hash,count));
            equal(read(s,b,hash,ids,null),read(s,b,hash,ids,table));
            int[] copy=table.find(hash,count);assertNotNull(copy);copy[0]=0;
            List<Row> selected=read(s,b,hash,ids,table);
            equal(read(s,b,hash,ids,null),selected);
            selected.get(0).features[0]^=1;
            for(Row r:s.rows)ids.add(r.index);
            equal(s.rows,read(s,b,hash,ids,table));
            table.clear();assertNull(table.find(hash,count));
            equal(s.rows,read(s,b,hash,ids,table));
        }
    }
    @Test public void rejectCorruptionOutsideSelectionAndManifestReplacement()throws Exception{
        AtomSampleIndexR24 table=new AtomSampleIndexR24(memory(10L<<20));
        Segment s=segment(90,120,192);
        byte[] b=AtomNetSampleArchiveR324.encode(s);String hash=StatsR27.sha256(b);
        Set<Integer> ids=Collections.singleton(s.first);
        read(s,b,hash,ids,table);
        assertNotNull(table.find(hash,120));
        byte[] bad=b.clone();bad[bad.length-100]^=1;
        for(String key:new String[]{hash,StatsR27.sha256(bad)})try{
            read(s,bad,key,ids,table);fail("unrequested corrupt row");
        }catch(IOException expected){assertTrue(expected.getMessage().startsWith("R324_SAMPLE_ARCHIVE_"));}
        assertNull(table.find(StatsR27.sha256(bad),120));
        String other=StatsR27.sha256("replacement");
        for(int i=0;i<7;i++)try{
            AtomNetSampleArchiveR324.requested(b,hash,i==0?other:s.publication,i==1?other:s.dataset,
                    i==2?AtomNetSampleArchiveR324.SUPPORTED_OPERATORS[0]:s.operator,i==3?other:s.digest,
                    i==4?other:s.state,i==5?91:90,i==6?119:120,ids,table);
            fail("manifest "+i);
        }catch(IOException expected){assertEquals("R324_SAMPLE_ARCHIVE_PUBLICATION_BINDING",expected.getMessage());}
        equal(Collections.singletonList(s.rows.get(0)),read(s,b,hash,ids,table));
    }
    @Test public void pressureKeepsFullValidationAndSameSetEvictionCannotAlias()throws Exception{
        AtomSampleIndexR24 table=new AtomSampleIndexR24(memory(250L<<20));
        Segment s=segment(0,9,48);byte[] b=AtomNetSampleArchiveR324.encode(s);
        String hash=StatsR27.sha256(b);Set<Integer> ids=Collections.singleton(4);
        equal(read(s,b,hash,ids,null),read(s,b,hash,ids,table));
        assertNull(table.find(hash,9));
        table=new AtomSampleIndexR24(memory(10L<<20));
        for(int n=0;n<5;n++){
            int[] offsets=new int[120];offsets[0]=400+n;
            String key=hash.substring(0,63)+n;assertNull(table.find(key,1));
            table.remember(key,offsets);assertEquals(400+n,table.find(key,1)[0]);
        }
        assertNull(table.find(hash.substring(0,63)+"0",1));
        for(int n=1;n<5;n++)assertEquals(400+n,table.find(hash.substring(0,63)+n,1)[0]);
    }
}
