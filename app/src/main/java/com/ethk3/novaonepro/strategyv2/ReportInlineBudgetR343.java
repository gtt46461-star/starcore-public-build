package com.ethk3.novaonepro.strategyv2;

import java.util.LinkedHashMap;
import java.util.Map;

/** A fixed total with protected diagnostic indexes. Bulk evidence cannot starve graph identities. */
final class ReportInlineBudgetR343 {
    static final int TOTAL_BYTES = 768 * 1024;
    private final Map<String, Integer> reserved = new LinkedHashMap<>();
    private int remaining;

    ReportInlineBudgetR343() {
        reserved.put("chartObjectIndex", 16 * 1024);
        reserved.put("repairFrameIndex", 32 * 1024);
        reserved.put("researchCurrentHeadsR342", 32 * 1024);
        reserved.put("researchCurrentActionsR342", 32 * 1024);
        remaining = TOTAL_BYTES;
        for (int bytes : reserved.values()) remaining -= bytes;
    }

    /** Allocate only from the ordinary remainder. The four graph indexes, long task lists,
     * current runtime cache and evolution evidence keep their original dedicated sizes. */
    boolean shareable(String key,int bytes){
        return !reserved.containsKey(key)&&bytes<64*1024;
    }

    int share(String key,int requested,long outstanding){
        if(outstanding<requested||requested<0)throw new IllegalArgumentException("REPORT_ROWSET_REMAINDER");
        int fair=outstanding<=remaining?requested:(int)((long)remaining*requested/outstanding);
        return take(key,fair);
    }

    int take(String key, int requestedBytes) {
        if (key == null || requestedBytes < 0) throw new IllegalArgumentException("REPORT_INLINE_BUDGET");
        Integer protectedBytes = reserved.remove(key);
        if (protectedBytes != null) return protectedBytes;
        int allocated = Math.min(remaining, requestedBytes);
        remaining -= allocated;
        return allocated;
    }
}
