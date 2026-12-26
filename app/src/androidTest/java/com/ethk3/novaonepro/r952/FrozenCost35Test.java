package com.ethk3.novaonepro.r952;

import org.junit.Test;
import static org.junit.Assert.*;

public final class FrozenCost35Test {
    @Test public void everyCodeUnitPreservesTheFrozenHashGrammar(){
        char[] wire=new char[64];
        java.util.Arrays.fill(wire,'0');
        assertFalse(WorldFeatureComputationR974.digestR35(null));
        assertFalse(WorldFeatureComputationR974.digestR35(new String(wire,0,63)));
        assertFalse(WorldFeatureComputationR974.digestR35(new String(wire)+"0"));
        for(int i=0;i<64;i++){
            for(char c:new char[]{0,'A','0','9','Z','a','f','g',' ',255,'\n','\uFF10','\uFFFF'}){
                wire[i]=c;String s=new String(wire);
                assertEquals(s.matches("[0-9a-f]{64}"),WorldFeatureComputationR974.digestR35(s));
            }
            wire[i]='c';
        }
        assertEquals(50000000L,CandidateSandboxR952.MAX_COST_NS);
    }
}
