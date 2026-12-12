package com.ethk3.novaonepro;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.LegacyHandoffR24.*;
import org.junit.Test;
public final class LegacyHandoffR24Test {
    @Test public void minimumAndNoDifferencesAndNoHangingOwnersAreJointConditions(){
        for(boolean match:new boolean[]{true,false})for(boolean busy:new boolean[]{true,false}){
            assertThrows(RuntimeException.class,()->ready(1439,match,busy));
            if(match&&!busy)ready(1440,true,false);
            else assertThrows(RuntimeException.class,()->ready(1440,match,busy));
        }
    }
}
