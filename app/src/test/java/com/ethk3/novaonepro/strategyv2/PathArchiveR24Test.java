package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.util.zip.GZIPInputStream;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PathArchiveR24.*;
import com.ethk3.novaonepro.TargetIssueResolver;

public final class PathArchiveR24Test {
    static PathArchiveR24 original()throws Exception{
        try(InputStream in=new GZIPInputStream(Files.newInputStream(Path.of("src/main/assets/history_seed.csv.gz")))){
            return seed(in);
        }
    }
    @Test public void bundledArchiveIsSeparateAndSignedByItsContent()throws Exception{
        var a=original();
        assertEquals(10000,a.n);assertEquals(BUILT,a.provenance);assertEquals(SEED,a.identity);
        assertEquals(TargetIssueResolver.sequenceOrdinalSU1("202603010251"),a.ordinal[0]);
        assertEquals(TargetIssueResolver.sequenceOrdinalSU1("202603110295"),a.ordinal[a.n-1]);
        assertTrue(a.gaps>0);assertTrue(a.late>0);
        assertFalse(a.before(a.ordinal[a.n-1],Long.MAX_VALUE));
        assertFalse(a.before(a.ordinal[a.n-1]+1,a.known[a.n-1]));
        assertTrue(a.before(a.ordinal[a.n-1]+1,Long.MAX_VALUE));
        int[] out=new int[10];int visible=0;
        for(int i=0;i<a.n;i++){
            if(a.first[i]==i)assertFalse(a.path(i,1,out));
            if(a.path(i,1,out)){
                assertTrue(a.known[i-1]<=a.opened[i]-5000);
                assertTrue(a.known[i-2]<=a.opened[i]-5000);
                assertEquals(a.ordinal[i],a.ordinal[i-2]+2);visible++;
                for(int k=0;k<10;k++)assertEquals(k,a.reverse[10*(i-1)+out[k]]);
            }
        }
        System.out.println("PROBE TRACES rows="+a.n+" breaks="+a.gaps+" late="+a.late+
                " paths="+visible+" usableAge8000="+(a.n-a.lower(8000)));
        assertTrue(visible>9000);
        assertTrue(a.lower(8000)>2000);
        assertThrows(IOException.class,()->seed(new ByteArrayInputStream(new byte[SEED_BYTES])));
        assertThrows(IOException.class,()->seed(new ByteArrayInputStream(new byte[50])));
    }
    @Test public void chunkedReadsAndLastByteDamageDoNotChangeTheIdentityRules()throws Exception{
        byte[] all;
        try(var stream=new GZIPInputStream(Files.newInputStream(Path.of("src/main/assets/history_seed.csv.gz")))){
            all=stream.readAllBytes();
        }
        assertEquals(SEED_BYTES,all.length);
        var page=new ByteArrayInputStream(all){
            @Override public int read(byte[] b,int start,int length){
                return super.read(b,start,Math.min(length,113));
            }
        };
        assertEquals(SEED,seed(page).identity);
        all[0]^=1;
        assertThrows(IOException.class,()->seed(new ByteArrayInputStream(all)));
        all[0]^=1;
        assertThrows(IOException.class,()->seed(new ByteArrayInputStream(all,0,all.length-1)));
        assertThrows(IOException.class,()->seed(new ByteArrayInputStream(Arrays.copyOf(all,all.length+1))));
    }
    @Test public void publicationMustPrecedeTrainingAndCannotCrossTheHeadOrFabricateDates(){
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int k=30000;k>29000;k--){
            int[] x=new int[10];for(int j=0;j<10;j++)x[j]=1+(j+k)%10;
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(k),k,x,-1,890,
                    ReplayDatasetR27.READER_ABI_R31,"IMPORT_APP_PUBLISHED"));
        }
        assertNull(published(rows,30000,891));assertNull(published(rows,30001,890));
        var a=published(rows,30001,891);
        assertNotNull(a);assertEquals(PUBLISHED,a.provenance);
        StringBuilder expected=new StringBuilder("R24_EARLY_CSV");
        for(int i=rows.size()-1;i>=0;i--){
            var row=rows.get(i);
            expected.append('|').append(row.ordinal).append('/').append(row.knownAt).append('/').append(Arrays.toString(row.numbers));
        }
        assertEquals(StatsR27.sha256(expected.toString()),a.identity);
        int[] consumed={0};
        assertNull(published(1000,()->++consumed[0]<=999?rows.get(1000-consumed[0]):null,30001,891));
        assertEquals(1000,consumed[0]);
        assertEquals(-1,a.opened[999]);assertEquals(890,a.known[999]);
        assertFalse(a.witness(999,889));assertTrue(a.witness(999,891));
        Collections.swap(rows,1,2);assertNull(published(rows,30001,891));Collections.swap(rows,1,2);
        var r=rows.get(0);
        rows.set(0,new ReplayDatasetR27.Row(r.issue,r.ordinal,r.numbers,-1,r.knownAt,
                r.readerAbi,"IMPORT_LEGACY_TIME_UNKNOWN"));
        assertNull(published(rows,30001,891));
    }
    @Test public void skippedLateRowsNeverCompressTheAgeOrReconnectAPastBreak(){
        var d=StateMatchR24Test.data(1600,0,false,789,-1);
        var a=train(d,0,1300,d.causal.before(1300));
        assertNotNull(a);assertEquals(1299,a.n);assertEquals(1,a.gaps);
        assertEquals(d.ordinals[1299],a.ordinal[a.n-1]);
        assertFalse(a.path(811,1,new int[10]));
        assertTrue(a.path(812,1,new int[10]));
        assertNull(train(d,0,99,Long.MAX_VALUE));
        assertNull(train(d,0,1300,-1));
    }
}
