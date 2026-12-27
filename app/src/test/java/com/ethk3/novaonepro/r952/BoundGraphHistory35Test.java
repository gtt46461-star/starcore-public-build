package com.ethk3.novaonepro.r952;

import java.util.ArrayList;
import org.junit.Test;
import static com.ethk3.novaonepro.r952.FrozenRunR24Test.*;
import static org.junit.Assert.*;

public final class BoundGraphHistory35Test {
    @Test public void rejectAGapOnlyBeyondTheVerifiedRunWhenTheProgramNeedsMore() {
        var source=calendar(501);
        String target=after(source.get(500).issue,1);
        source.remove(260);
        var raw=freeze(source,target);
        var expected=freeze(new ArrayList<>(source.subList(260,500)),target);
        String rawHash=raw.snapshotHash;
        assertThrows(IllegalArgumentException.class,raw::requireConsecutive);
        var graph=raw.graphHistoryR35(240);
        assertEquals(240,graph.history.size());
        assertEquals(expected.snapshotHash,graph.snapshotHash);
        assertEquals(rawHash,raw.snapshotHash);
        assertEquals("INSUFFICIENT_HISTORY",assertThrows(IllegalArgumentException.class,
                ()->raw.graphHistoryR35(241)).getMessage());
        var actual=AtomRegimePolicyCP12.prepareIfAvailableCP12(null,raw,3,source.get(499).fetchTime+1);
        var direct=AtomRegimePolicyCP12.prepare(expected,3,source.get(499).fetchTime+1);
        assertEquals(direct.historyHash,actual.historyHash);
        assertEquals(direct.scoreHash,actual.scoreHash);
        assertArrayEquals(direct.scores(),actual.scores(),0.);
        assertSame(graph,graph.graphHistoryR35(100));
    }

    @Test public void noShortenedHundredOrDisconnectedNewestDraw() {
        for(int k:new int[]{0,1,19,20,99,100}){
            var all=calendar(201);
            String target=after(all.get(200).issue,1);
            all.remove(200-k);
            var raw=freeze(all,target);
            if(k==100)assertEquals(100,raw.graphHistoryR35(100).history.size());
            else assertThrows(IllegalArgumentException.class,()->raw.graphHistoryR35(100));
            if(k<100)assertThrows(IllegalArgumentException.class,()->
                    AtomRegimePolicyCP12.prepareIfAvailableCP12(null,raw,5,all.get(199).fetchTime+1));
        }
    }

    @Test public void frozenFormalRecipesNeverTrimOrReopenCurrentRows() {
        var original=calendar(240);
        String target=after(original.get(239).issue,1);
        var sealed=PITSnapshotContractR952.liveHistoryR35(target,original,240);
        assertEquals(freeze(original,target).snapshotHash,sealed.snapshotHash);
        var backup=original.get(10).copy();
        original.get(10).numbers[2]=-4;
        assertEquals(backup.numbers[2],sealed.history.get(229).numbers[2]);
        original.set(10,backup);
        for(int n:new int[]{12,19,20,23,24,239,240}){
            var slice=original.subList(240-n,240);
            if(n<24)assertThrows(IllegalArgumentException.class,
                    ()->PITSnapshotContractR952.liveHistoryR35(target,slice,12));
            else assertEquals(n,PITSnapshotContractR952.liveHistoryR35(target,slice,24).history.size());
        }
        assertThrows(IllegalArgumentException.class,()->PITSnapshotContractR952.liveHistoryR35(target,original,241));
        original.remove(10);
        assertThrows(IllegalArgumentException.class,()->PITSnapshotContractR952.liveHistoryR35(target,original,24));
    }
}
