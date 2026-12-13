package com.ethk3.novaonepro.r952;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.LegacyPrefixR24.*;

public final class LegacyPrefixR24Test {
    static final long FIRST=202612060280L,AT=1796515260000L,HEAD=AT+120*60000L;
    static final String BASE="202612060400",TARGET="202612060401";
    static Original row(int i,int shift,long extra) {
        Models.Draw d=new Models.Draw();
        d.issue=""+(FIRST+i);d.openTime=AT+i*60000L;
        for(int p=0;p<10;p++)d.numbers[p]=1+(p+shift)%10;
        return new Original(d.issue,d.openTime,d.openTime+10L,d.openTime+12,d.openTime+18+extra,
                d.numbers,DrawHashR36.sha256V2(d),StatsR27.sha256("rev:"+d.issue+":"+shift),true);
    }
    static List<Original> rows(){
        List<Original> list=new ArrayList<>();
        for(int i=0;i<=120;i++)list.add(row(i,i,0));
        return list;
    }
    static LegacyPrefixR24 read(List<Original> records,int count){
        return new LegacyPrefixR24("PK10",ROLE,BASE,TARGET,HEAD+50000L,records,count);
    }
    static void rejects(Runnable job,String reason) {
        try{job.run();fail(reason);}
        catch(Unavailable blocked){assertEquals("R24_PREFIX_"+reason,blocked.reason);}
    }
    @Test public void unchangedSinglePrefixAndNoMutation() {
        Original a=row(120,0,0),b=row(121,1,0);
        LegacyPrefixR24 single=read(Collections.singletonList(a),1);
        assertEquals(1d,single.frequency16[0][0],0);
        for(List<Original> extra:Arrays.asList(Arrays.asList(a,b),Arrays.asList(b,a,a),Arrays.asList(a,a,b),
                Arrays.asList(a,row(120,1,50000L)))) {
            LegacyPrefixR24 now=read(extra,1);
            assertEquals(single.output,now.output);
            assertEquals(single.source,now.source);
            assertEquals(1,now.rows.size());
            assertArrayEquals(single.deep[0],now.deep[0],0);
            assertEquals(1d,now.frequency16[0][0],0);
        }
        rejects(()->read(Arrays.asList(a,row(120,1,0)),1),"CONFLICT");
        rejects(()->read(Collections.singletonList(row(120,1,50000L-18)),1),"NO_VISIBLE_HEAD");
        rejects(()->read(Collections.singletonList(row(120,1,50000L)),1),"NO_VISIBLE_HEAD");
        rejects(()->read(Collections.emptyList(),1),"INPUT_RANGE");
        rejects(()->new LegacyPrefixR24("OTHER",ROLE,BASE,TARGET,HEAD+123,Arrays.asList(a),1),"ROLE");
        rejects(()->new LegacyPrefixR24("PK10","FUTURE",BASE,TARGET,HEAD+123,Arrays.asList(a),1),"ROLE");
        rejects(()->new LegacyPrefixR24("PK10",ROLE,BASE,BASE,HEAD+123,Arrays.asList(a),1),"TARGET_CLOCK");
        rejects(()->read(Collections.singletonList(new Original(a.issue,a.opened,a.fetched,a.seen,a.confirmed,
                a.digits,a.hash,null,true)),1),"SOURCE_AUTHORITY");
        rejects(()->read(Collections.singletonList(new Original(a.issue,a.opened,a.fetched,a.seen,a.confirmed,
                b.digits,a.hash,a.revision,true)),1),"SOURCE_BYTES");
        Arrays.fill(a.digits,1);
        rejects(()->read(Collections.singletonList(a),1),"PERMUTATION");
    }
    @Test public void completeOrderedEpochIsCausal() {
        List<Original> sorted=rows();
        LegacyPrefixR24 a=read(sorted,WIDTH);
        Collections.shuffle(sorted,new Random(18));
        assertEquals(a.output,read(sorted,WIDTH).output);
        List<Original> shortList=rows();
        shortList.remove(81);
        rejects(()->read(shortList,WIDTH),"SOURCE_GAP");
        List<Original> conflict=rows();
        conflict.add(row(1,3,0));
        rejects(()->read(conflict,WIDTH),"CONFLICT");
        assertEquals(121,a.rows.size());
        assertEquals(HEAD+18,a.latest);
        for(int p=0;p<10;p++)for(int n=0;n<10;n++)assertTrue(Double.isFinite(a.deep[p][n]));
    }
}
