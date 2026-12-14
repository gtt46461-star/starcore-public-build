package com.ethk3.novaonepro.strategyv2;
import static org.junit.Assert.assertEquals;
import org.junit.Test;
import java.nio.charset.StandardCharsets;
import java.util.Random;

public class EvolutionEnvelopeR24Test {
    static void same(String s){
        assertEquals(s.getBytes(StandardCharsets.UTF_8).length,EvolutionPublicationStoreR31.utf8Bytes(s));
    }
    @Test public void utf8AdmissionExactlyMatchesThePublishedRepresentation(){
        for(String s:new String[]{"","Formula","🚦","进化","\uD800","\uDFFF","\uDFFF\uD800","\uD800\uD800\uDC00"}){
            same(s);
            for(int n=2046;n<=2049;n++)same("a".repeat(n)+s+"\uDFFF".repeat(n));
        }
        Random random=new Random(294);
        for(int k=0;k<80;k++){
            StringBuilder b=new StringBuilder();
            for(int i=0;i<9000;i++)b.append((char)random.nextInt(65536));
            same(b.toString());
        }
        same("大".repeat(700000));same("🧮".repeat(320000));
    }
}
