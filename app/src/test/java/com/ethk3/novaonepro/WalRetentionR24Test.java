package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;

public final class WalRetentionR24Test {
    @Test public void everyPageSizeFitsOneBudgetIncludingFrameHeaders() {
        for(long size=512;size<=65536;size*=2){
            long n=WalRetentionR24.interval(size,0);
            assertTrue(n>=1);
            assertTrue(32+n*(size+24)<=524288L);
            assertTrue(32+(n+1)*(size+24)>524288L);
            assertEquals(n,WalRetentionR24.interval(size,Long.MAX_VALUE));
            assertEquals(3L,WalRetentionR24.interval(size,3L));
        }
        assertEquals(127L,WalRetentionR24.interval(4096,1000));
        assertEquals(100L,WalRetentionR24.interval(4096,100));
    }

    @Test public void stricterTruncationPoliciesAreNeverWidened() {
        assertEquals(524288L,WalRetentionR24.retained(8388608));
        assertEquals(524288L,WalRetentionR24.retained(-1));
        assertEquals(0,WalRetentionR24.retained(0));
        assertEquals(65432,WalRetentionR24.retained(65432));
        assertEquals(524288L,WalRetentionR24.retained(Long.MAX_VALUE));
    }

    @Test public void invalidPageSizesNeverBecomeIntervals() {
        for(long x:new long[]{0,-1,511,513,4097,65535,65537,Long.MAX_VALUE}){
            try {
                WalRetentionR24.interval(x,1000L);
                fail("invalid page size "+x);
            } catch(IllegalArgumentException expected) {
                assertEquals("R24_SQLITE_PAGE_SIZE",expected.getMessage());
            }
        }
    }
}
