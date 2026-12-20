package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class RejectedInputR24Test {
    @Test public void onlyCanonicalShortInputCanBeReconsidered(){
        String h=StatsR27.sha256("dataset"),prefix="BIRTH_REJECTED(OUTPUT):AVAILABLE_ROWS=";
        for(int n=0;n<BirthGateR27.PROBE;n++)
            assertEquals(n<BirthGateR27.PROBE/2?n:-1,RejectedInputR24.count(h,prefix+n));
        for(String suffix:List.of("00","01","00.1","１","1e3","8\u0000","12\n","-0","+0"," 0","250",
                "18446744073709551617","-1","\u0000","2 ","")){
            assertEquals(-1,RejectedInputR24.count(h,prefix+suffix));
            assertFalse(RejectedInputR24.note(h,prefix+suffix,false).contains("重新审核"));
        }
        for(String source:Arrays.asList(null,"",h.substring(1),h.toUpperCase(Locale.ROOT),h.substring(1)+"g",h+"\u0000"))
            assertEquals(-1,RejectedInputR24.count(source,prefix+"32"));
        assertTrue(RejectedInputR24.note(h,prefix+"17",false).contains("仅限新数据集"));
        assertFalse(RejectedInputR24.note(h,prefix+"17",true).contains("重新审核"));
        assertTrue(RejectedInputR24.note(h,"BIRTH_REJECTED(TOO_COMPLEX):depth=9",false).contains("复杂度超限"));
    }
}
