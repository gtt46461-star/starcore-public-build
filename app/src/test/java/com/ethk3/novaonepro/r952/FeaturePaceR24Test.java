package com.ethk3.novaonepro.r952;
import org.junit.Test;
import static org.junit.Assert.*;

public class FeaturePaceR24Test {
    @Test public void neverOverspendOrMoveTheQuota(){
        FeatureProofR24.Pace p=new FeatureProofR24.Pace();
        assertEquals(0,p.desired(-1,99));assertEquals(0,p.desired(75_000_000L,99));
        assertEquals(64,p.desired(80_000_000L,100));assertEquals(3,p.desired(80_000_000L,3));
        p.row(10_000_000L);assertEquals(2,p.desired(95_000_000L,99));
        p.row(30_000_000L);assertEquals(1,p.desired(95_000_000L,99));
        p.writer(180_000_000L);assertEquals(0,p.desired(200_000_000L,100));
        p.writer(Long.MAX_VALUE);assertEquals(260_000_000L,p.reserve());
        assertEquals(64,p.desired(Long.MAX_VALUE,100));
        assertEquals(0,p.desired(400_000_000L,0));
    }
}
