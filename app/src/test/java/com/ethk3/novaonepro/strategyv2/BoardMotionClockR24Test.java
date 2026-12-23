package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class BoardMotionClockR24Test {
    @Test public void aLateOldResultStaysOnItsOwnPredictionWhileTheNewCoordinateFrameWarms(){
        var d=BoardQueueR24Test.rows(655,true,i->i==178?180500:710);
        var p=BoardMotionTreeR24Test.tree();
        var s=new BoardFieldR24.Stream(p.ast,d);
        var bounds=new BoardQueueR24(d,d.size(),true);
        int max=bounds.peak(BoardProgramR24.need(p.ast));
        var initial=s.motion;
        BoardFieldR24.Ticket old=null;
        int n=-1;boolean preserved=false,cleared=false;
        var tape=new BoardFieldR24.Tape(d.size());double[] output=new double[10*d.size()];
        for(int t=0;t<d.size();t++){
            s.emit(tape,d.draws,t,output,true,true);
            assertTrue(s.wait.size()<=max);
            if(t==178){
                n=initial.settled;old=s.wait.peek();assertTrue(n>100);
                assertNotNull(old);assertEquals(178,old.issued);assertEquals(178,old.tree.issued);
                assertEquals(0,old.tree.skipped);
            }
            if(t==179||t==180){
                assertSame(initial,s.motion);assertSame(old,s.wait.peek());
                assertEquals(n,initial.settled);assertEquals(n,initial.carried);
                assertEquals(1,initial.skipped);assertEquals(1,initial.interruptions);
                assertEquals(0,s.receipts);assertEquals(0,initial.lateAcross);
                assertEquals(-1,s.chosen);
            }
            if(t==181){
                assertSame(initial,s.motion);
                assertTrue(s.wait.isEmpty());
                assertEquals(-1,old.tree.issued);
                assertEquals(n+1,initial.settled);assertEquals(n+1,initial.carried);
                assertEquals(1,initial.lateAcross);
                assertEquals(0,s.receipts);
            }
            if(t>=179&&t<206)assertEquals(-1,s.chosen);
            if(t>=206&&t<261&&tape.last!=null&&tape.last.index==t){
                assertSame(initial,s.motion);
                assertNotNull(tape.last.tree);
                assertEquals(initial.settled,tape.last.tree.settled);
                assertEquals(n+1+s.receipts,tape.last.settled);
                assertNotNull(BoardTreeProofR24.decode(tape.last.tree.bytes(),tape.last));
                preserved=true;
            }
            if(t==261){
                // The recorded clock rewinds. No prior path or pending
                // comparison may enter this new visibility domain.
                assertNotSame(initial,s.motion);assertEquals(0,s.motion.settled);
                assertEquals(0,s.motion.carried);assertEquals(0,s.motion.interruptions);
                assertEquals(-1,s.chosen);cleared=true;
            }
        }
        assertTrue(preserved&&cleared);
    }
    @Test public void aMissingRunAgesTheOldPredictionByOrdinalAndSilenceCannotHideDrawdown(){
        var a=new BoardMotionTreeR24.Memory();
        var before=new BoardMotionTreeR24.Stamp();before.issued=10;before.skipped=3;
        int[] y={0,1,2,3,4,5,6,7,8,9};
        a.learn(y,before,14,0);a.drawdown=2.;
        var delayed=new BoardMotionTreeR24.Stamp();delayed.issued=12;delayed.skipped=3;
        a.learn(y,delayed,36,0);
        double r=BoardMotionTreeR24.RETAIN[0];
        assertEquals(StrictMath.pow(r,22)+StrictMath.pow(r,20),a.sum,1.e-12);
        assertEquals(2.,a.drawdown,0.);
        assertEquals(a.sum,a.count[99],0.);
    }
    @Test public void missingOriginsAndUntrustedClocksStillReset(){
        var d=BoardQueueR24Test.rows(668,true,i->710);
        assertFalse(BoardMotionTreeR24.bridge(d,179,0,d.causal.before(179)));
        assertFalse(BoardMotionTreeR24.bridge(d,179,d.causal.before(179),d.causal.before(179)));
        assertFalse(BoardMotionTreeR24.bridge(d,180,d.causal.before(179),d.causal.before(180)));
        assertTrue(BoardMotionTreeR24.bridge(d,179,d.causal.before(178),d.causal.before(179)));
        var legacy=ReplayDatasetR27.synthetic(510,54,null);
        assertFalse(BoardMotionTreeR24.bridge(legacy,12,1000,50000));
    }
}
