package com.ethk3.novaonepro.strategyv2;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.DiscoveryPagesR24.*;

public class DiscoveryPagesR24Test {
    static String projectText(String s){
        var raw=s.getBytes(StandardCharsets.UTF_8);
        int[] cursor={0};
        String projected=project(raw.length,pos->{
            assertEquals(cursor[0],pos);cursor[0]+=PAGE;
            return Arrays.copyOfRange(raw,pos,Math.min(raw.length,pos+PAGE));
        });
        assertTrue(cursor[0]>=raw.length);return projected;
    }
    @Test public void extraAuditPagesNeverIncreaseTheDecodedRecordAllowance(){
        Map<String,Object> gen=new LinkedHashMap<>();
        gen.put("generation",42);gen.put("datasetHash",StatsR27.sha256("series"));
        String expected=JsonR27.write(gen);
        gen.put("unusedTest","外".repeat(700000));
        String whole=JsonR27.write(gen);
        assertTrue(whole.getBytes(StandardCharsets.UTF_8).length>2L*1024*1024);
        assertEquals(expected,projectText(whole));
        gen.put(MatrixLineageR24.PLAN,"内".repeat(DiscoverySummaryR24.BYTE_CAP/3+1));
        assertThrows(DiscoverySectionsR24.Overflow.class,()->projectText(JsonR27.write(gen)));
    }
    @Test public void exactTokensWithoutReadingTheWholeReceiptAtOnce(){
        Map<String,Object> gen=new LinkedHashMap<>();
        gen.put("generation",172);
        gen.put("datasetHash",StatsR27.sha256("development"));
        gen.put(InductionLedgerR24.KEY,Arrays.asList("原始行 \\ \"\n".repeat(3300),3.5e-87,-0.0,71L));
        gen.put(BondStudyR24.KEY+OrbitSpectrumR24.KERNEL,Arrays.asList("方程",null,false));
        String expected=JsonR27.write(gen);
        gen.put("archive","无关".repeat(40000));
        gen.put("nullSimulator",Arrays.asList(true,null,0L,1.5e27,Arrays.asList("{\\\"generation\\\":40}".repeat(16000))));
        String original=JsonR27.write(gen);
        assertTrue(original.length()>DiscoverySummaryR24.BYTE_CAP);
        assertEquals(expected,projectText(original));
        assertThrows(IllegalStateException.class,()->projectText(original+"}"));
        assertThrows(IllegalStateException.class,()->projectText(original.substring(0,original.length()-1)));
        assertThrows(IllegalStateException.class,()->projectText(original.replace("\"generation\":172","\"generation\":172,\"generation\":173")));
        assertThrows(IllegalStateException.class,()->projectText(original.replace("1.5E27","1.5E+")));
        assertThrows(IllegalStateException.class,()->projectText(original.replace("无关","\\q")));
        gen.put("symbolicInductionR24","过长".repeat(76000));
        assertThrows(IllegalStateException.class,()->projectText(JsonR27.write(gen)));
        assertThrows(IllegalStateException.class,()->project(LIMIT+1,i->{fail();return null;}));
        assertThrows(IllegalStateException.class,()->project(LIMIT,i->new byte[PAGE-1]));
    }
}
