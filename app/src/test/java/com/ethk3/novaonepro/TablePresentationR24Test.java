package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class TablePresentationR24Test {
    private static Map<String,Object> value(List<?> rows){
        Map<String,Object> page=new LinkedHashMap<>();
        page.put("id","T01");page.put("offset",11L);page.put("shown",rows.size());
        page.put("rows",rows);page.put("filters",Map.of("role","SYNTHETIC"));
        page.put("status",rows.isEmpty()?"EMPTY_NO_ROWS":"READ_OK");
        page.put("receiptSha256",StatsR27.sha256(JsonR27.write(page)));
        return page;
    }
    @Test public void displayAndCanonicalReceiptShareTheSameBoundedPage(){
        String raw="a".repeat(119)+"🚀"+"b".repeat(125000);
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("summary_json",raw);row.put("role","SYNTHETIC");row.put("score",0);
        row.put("elapsed",null);row.put("state","");row.put("nested",List.of("X"));
        Map<String,Object> page=value(List.of(row));
        String expected=JsonR27.write(page);
        TablePresentationR24 proof=new TablePresentationR24(Collections.unmodifiableMap(page),"本页 1 行");
        String text=String.join("",proof.detail);
        assertTrue(text.contains("第 12 行"));assertTrue(text.contains("节选"));
        assertTrue(text.contains("score  0"));assertTrue(text.contains("elapsed  未记录"));
        assertTrue(text.contains("空字符串"));assertFalse(text.contains("🚀"));
        assertTrue(text.contains(proof.receipt.substring(0,12)));
        assertTrue(text.length()<1000);
        row.put("summary_json","subsequent read");
        assertEquals(expected,String.join("",proof.original));
        assertThrows(IllegalArgumentException.class,()->new TablePresentationR24(page,""));
    }
    @Test public void brokenEnvelopeCannotExposeAnotherPagesRows(){
        Map<String,Object> page=value(Collections.emptyList());
        TablePresentationR24 empty=new TablePresentationR24(page,"无记录");
        assertEquals(JsonR27.write(page),String.join("",empty.original));
        page.put("offset",10L);
        assertThrows(IllegalArgumentException.class,()->new TablePresentationR24(page,""));
        page.remove("receiptSha256");
        assertThrows(IllegalArgumentException.class,()->new TablePresentationR24(page,""));
        page.put("shown",1L);page.put("receiptSha256",StatsR27.sha256(JsonR27.write(page)));
        assertThrows(IllegalArgumentException.class,()->new TablePresentationR24(page,""));
        assertThrows(IllegalArgumentException.class,()->new TablePresentationR24(
                value(Collections.nCopies(21,Map.of("status","row"))),""));
    }
    @Test public void rawUiReadbackPreservesNumericTypesAndRecomputesReceipt(){
        Map<String,Object> page=value(List.of(Map.of("net",-2.0,"draw",577311309L,
                "counter",9007199254740993L,"rate",0.34375,"interval",List.of(1.0,1L,0L))));
        String raw=String.join("",new TablePresentationR24(page,"本页").original);
        Map<?,?> decoded=(Map<?,?>)JsonR27.parse(raw);
        assertEquals(raw,JsonR27.write(decoded));
        Object receipt=decoded.remove("receiptSha256");
        assertEquals(receipt,StatsR27.sha256(JsonR27.write(decoded)));
    }
    @Test public void splitsSupplementaryCharactersWithoutLoss(){
        for(int n:new int[]{2046,2047,2048,4095,6143}){
            String text="文".repeat(n)+"🚀"+"文".repeat(2048);
            List<String> sections=TablePresentationR24.sections(text);
            for(String section:sections){
                assertTrue(section.length()<=2048);
                assertFalse(Character.isHighSurrogate(section.charAt(section.length()-1)));
                assertFalse(Character.isLowSurrogate(section.charAt(0)));
            }
            assertEquals(text,String.join("",sections));
        }
    }
}
