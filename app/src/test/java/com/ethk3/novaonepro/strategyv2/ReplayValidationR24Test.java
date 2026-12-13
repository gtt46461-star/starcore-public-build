package com.ethk3.novaonepro.strategyv2;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ReplayValidationR24Test {
    @Test public void exactAsciiGrammarAndGregorianBoundaries(){
        Pattern prior=Pattern.compile("[A-Za-z0-9_.-]{1,128}");
        for(int i=0;i<=65535;i++){
            String v="A"+(char)i+"0";
            assertEquals(prior.matcher(v).matches(),ReplayDatasetR27.readerToken(v));
        }
        assertFalse(ReplayDatasetR27.readerToken(null));
        assertFalse(ReplayDatasetR27.readerToken(""));
        assertTrue(ReplayDatasetR27.readerToken("_".repeat(128)));
        assertFalse(ReplayDatasetR27.readerToken("-".repeat(129)));
        for(LocalDate day=LocalDate.of(2020,1,1);day.getYear()<=2100;day=day.plusDays(1)){
            String stamp=day.toString().replace("-","");
            assertEquals(day.toEpochDay()*1440L+1,ReplayDatasetR27.ordinalOf(stamp+"0001"));
            assertEquals(day.toEpochDay()*1440L+1440,ReplayDatasetR27.ordinalOf(stamp+"1440"));
        }
        for(String invalid:Arrays.asList("202602290010","210002290001","202604310123","202601010000","202602011441",
                "202641110001","20260731023","20261231+002","20261231000z","20261231000２"))
            assertThrows(invalid,RuntimeException.class,()->ReplayDatasetR27.ordinalOf(invalid));
    }
    @Test public void pagesRetainTheirOriginalHashesAndEveryClock(){
        ReplayDatasetR27 data=CausalRowsR24Test.dataset(2224,-1,-1,-1);
        byte[] bytes=data.originalBytesR31();
        ReplayDatasetR27 restored=ReplayDatasetR27.originalBytesR31(bytes);
        assertEquals(data.datasetHash,restored.datasetHash);
        assertEquals(data.provenanceHashR31,restored.provenanceHashR31);
        assertArrayEquals(data.openTimeR31,restored.openTimeR31);
        assertArrayEquals(data.knownAtR31,restored.knownAtR31);
        assertArrayEquals(bytes,restored.originalBytesR31());
        byte[] invalid=bytes.clone();invalid[invalid.length-8]^=1;
        assertThrows(RuntimeException.class,()->ReplayDatasetR27.originalBytesR31(invalid));
    }
}
