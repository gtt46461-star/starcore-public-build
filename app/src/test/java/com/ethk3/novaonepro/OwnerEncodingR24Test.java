package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.HashingSU1;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.junit.Test;
import static org.junit.Assert.*;

public class OwnerEncodingR24Test {
    // Syntax vectors only. These are never signed, admitted or submitted as real authorizations.
    static String raw(String contract){
        return "V51AUTH|"+HashingSU1.text("decision")+"|"+HashingSU1.text(contract)+"|"+
                HashingSU1.text("compiled")+"|BET|NONE|1700000000000|"+HashingSU1.text("suffix");
    }
    @Test public void oldDigestValidatorRefusesTheCompleteEnvelope(){
        String wire=raw("contract");
        assertTrue(V51AuthorizationCore.isBetEnvelope(wire));
        try{HashingSU1.sha(wire);fail();}
        catch(IllegalArgumentException correct){assertEquals("SU1_SHA256",correct.getMessage());}
    }
    @Test public void entireUtf8ChangesWithOnlyTheInteriorField()throws Exception{
        String wire=raw("contract");String other=raw("other");
        var value=new V51OwnerReceiptR24.Raw(wire).digest();
        assertNotEquals(value.hex,new V51OwnerReceiptR24.Raw(other).digest().hex);
        byte[] bytes=MessageDigest.getInstance("SHA-256").digest(wire.getBytes(StandardCharsets.UTF_8));
        assertEquals(String.format(java.util.Locale.ROOT,"%064x",new java.math.BigInteger(1,bytes)),value.hex);
        assertEquals(value.hex,HashingSU1.sha(value.hex));
        assertNotEquals(HashingSU1.text("suffix"),value.hex);
        assertNotEquals(HashingSU1.text(value.hex),value.hex);
    }
    @Test public void digestOrWrongDecisionCannotBeReencoded(){
        String text=raw("a");
        for(String bad:new String[]{null,"",text+" ",text.replace("BET","HOLD"),
                text.replace("NONE","BLOCKED"),HashingSU1.text(text),text.substring(text.length()-64)}){
            try{new V51OwnerReceiptR24.Raw(bad);fail("accepted altered owner");}
            catch(IllegalArgumentException expected){assertEquals("SU1_EXPECTED_OWNER_ORIGINAL",expected.getMessage());}
        }
    }
}
