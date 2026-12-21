package com.ethk3.novaonepro.strategyv2;

/** An ordinary refresh and a change in partition role are distinct
 * opportunities. The role boundary is public before any draw occurs.
 * Only the ordinal clock may expedite dataset creation: no inspection
 * of OPEN / H_CONFIRM content, scores or pending actions. New data
 * still has to be paged, pinned, reopened, and accepted at step one.
 */
final class RefreshClockR24 {
    private RefreshClockR24(){}
    static long pending(long committed,long latest){
        if(latest<=committed)return 0L;
        long toGrid=SplitR27.BLOCK-Math.floorMod(committed,(long)SplitR27.BLOCK);
        long distance=Math.min((long)RuntimeR27.REFRESH_NEW_ROWS,toGrid);
        if(committed>Long.MAX_VALUE-distance)return 0L;
        long due=committed+distance;
        if(latest<due)return 0L;
        if(due<=0&&latest>=Long.MAX_VALUE+due)return Long.MAX_VALUE;
        return latest-due+1L;
    }
}
