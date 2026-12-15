package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;

public class Su1LiveScoreR24Test {
    @Test public void reproduceLiveAndLegacyScore(){
        for(int p=1;p<=10;p++)for(int mask=0;mask<1024;mask++)if(Integer.bitCount(mask)==3)
            for(double score:new double[]{0,.3,Math.nextDown(.5),.8,1}){
                String detail=Su1LiveScoreR24.encode(p,mask,score);
                assertEquals("POS="+p+"|MASK="+mask+"|RAW_K3_HEX="+Double.toHexString(score),detail);
                assertEquals(score,Su1LiveScoreR24.read(detail,p,mask),0);
                assertEquals(score,Su1LiveScoreR24.read(detail.substring(detail.indexOf("RAW")),p,mask),0);
            }
    }
    @Test public void malformedOrUnboundMassFailsClosed(){
        for(String data:new String[]{null,"","RAW_K3_HEX=NaN","RAW_K3_HEX=-0x1.0p0","RAW_K3_HEX=0x1.0p1",
                "RAW_K3_HEX=Infinity","RAW_K3_HEX=0.5","RAW_K3_HEX=0x1.0p-1 ",
                "POS=1|MASK=7|RAW_K3_HEX=0x1.0p-1|RAW_K3_HEX=0x1.0p-1",
                Su1LiveScoreR24.encode(2,7,.5),Su1LiveScoreR24.encode(1,13,.5)})
            assertThrows(IllegalArgumentException.class,()->Su1LiveScoreR24.read(data,1,7));
        for(int mask:new int[]{0,1,3,15,1027,-1})
            assertThrows(IllegalArgumentException.class,()->Su1LiveScoreR24.encode(1,mask,.5));
        assertThrows(IllegalArgumentException.class,()->Su1LiveScoreR24.encode(11,7,.5));
        assertThrows(IllegalArgumentException.class,()->Su1LiveScoreR24.encode(1,7,Double.NaN));
    }
}
