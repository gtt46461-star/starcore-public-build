package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.AtomReplayR27;
import com.ethk3.novaonepro.AtomRollingR24;
import static org.junit.Assert.*;
import org.junit.Test;

public final class AtomRollingR24Test {
    private static void same(AtomReplayR27.VisibleFrame a,AtomReplayR27.VisibleFrame b){
        if(a==null){assertNull(b);return;}
        assertNotNull(b);assertEquals(a.historyHash,b.historyHash);assertEquals(a.lastKnownAt,b.lastKnownAt);
        var x=a.frame;var y=b.frame;
        assertEquals(10,y.rows());assertEquals(x.from,y.from);assertEquals(x.to,y.to);
        assertArrayEquals(x.position,y.position);assertArrayEquals(x.periodRow,y.periodRow);
        assertArrayEquals(x.hit,y.hit);assertArrayEquals(x.actual,y.actual);
        for(int p=0;p<10;p++){
            assertArrayEquals(x.k3[p],y.k3[p]);assertArrayEquals(x.present[p],y.present[p]);
            assertArrayEquals(x.values[p],y.values[p],0.);
        }
    }
    @Test public void bothAxesIntervalsExpiryLateClocksAndRewindAgreeWithDetachedReplay(){
        var d=CausalRowsR24Test.dataset(1260,610,735,1260);
        var reader=new AtomRollingR24(d);
        for(int i=20;i<d.size();i++){
            long cutoff=d.openTimeR31[i]-5000;
            var v=reader.read(i,cutoff);
            if(i<28||i%139==0||i>=478&&i<=487||i>=608&&i<=616||i>=733&&i<=738||i>=1258)
                same(AtomReplayR27.buildAsOf(d,i,cutoff),v);
        }
        for(int i:new int[]{1214,25,510,511,512,611,697,740,1243}){
            long cutoff=d.openTimeR31[i]-5000;
            same(AtomReplayR27.buildAsOf(d,i,cutoff),reader.read(i,cutoff));
        }
    }
    @Test public void targetIsInvisibleToEveryHeadAndSubmittedSet(){
        var d=CausalRowsR24Test.dataset(680,-1,-1,680);int t=596;
        long cutoff=d.openTimeR31[t]-5000;
        var x=new AtomRollingR24(d).read(t,cutoff);
        int[] a=d.draws[t];int z=a[0];a[0]=a[9];a[9]=z;
        var y=new AtomRollingR24(d).read(t,cutoff);
        assertNotEquals(x.frame.actual[0],y.frame.actual[0]);assertEquals(x.historyHash,y.historyHash);
        for(int p=0;p<10;p++){
            assertArrayEquals(x.frame.values[p],y.frame.values[p],0.);
            assertArrayEquals(x.frame.k3[p],y.frame.k3[p]);
        }
    }
}
