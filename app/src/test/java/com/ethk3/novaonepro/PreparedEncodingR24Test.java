package com.ethk3.novaonepro;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public final class PreparedEncodingR24Test {
    private V51RuntimeResult fixture(int n) {
        var actions=new V51Models.PositionAction[n];
        for(int i=0;i<n;i++){
            int pos=1+i%10;
            var meta=new double[]{i,1.0/(1+i),-0.0,Double.longBitsToDouble(0x7ff8000000000031L),Double.NEGATIVE_INFINITY};
            actions[i]=new V51Models.PositionAction(pos,1,5,6,0,.5,.4,.1,.03,.06,.65,
                    meta,"同一指纹",i+1,"a-"+i);
        }
        if(n>1)actions[n-1]=actions[0];
        return new V51RuntimeResult(true,null,null,null,null,null,actions,null,null,null,"轨迹",13,"OK");
    }
    @Test public void sameBytesAsOriginalCodecAndSameObjectSharing() throws Exception {
        var r=fixture(1200);
        byte[] first=PreparedCanonicalCodecR335.encode(r);
        var digest=MessageDigest.getInstance("SHA-256").digest(first);
        StringBuilder b=new StringBuilder();
        for(byte x:digest)b.append(Integer.toHexString((x&255)|256).substring(1));
        // Measured with the unmodified 197b479e4 closed reflection writer.
        assertEquals("da7a84ec8a7c976b2a1685afe52bc87ebc26fe20b233628ea5b3a2ee2b365302",b.toString());
        var again=PreparedCanonicalCodecR335.decode(first);
        assertSame(again.actions[0],again.actions[1199]);
        assertSame(again.actions[0].fingerprint,again.actions[12].fingerprint);
        assertEquals(0x7ff8000000000031L,Double.doubleToRawLongBits(again.actions[1].metaFeatures[3]));
        assertArrayEquals(first,PreparedCanonicalCodecR335.encode(again));
    }
    @Test public void invalidBytesSurrogatesAndInterruptStillFailClosed() throws Exception {
        var r=fixture(3);
        byte[] bytes=PreparedCanonicalCodecR335.encode(r);
        assertThrows(IOException.class,()->PreparedCanonicalCodecR335.decode(Arrays.copyOf(bytes,bytes.length-1)));
        bytes[0]^=1;
        assertThrows(IOException.class,()->PreparedCanonicalCodecR335.decode(bytes));
        var invalid=new V51RuntimeResult(true,null,null,null,null,null,r.actions,null,null,null,"\udc00",13,"ok");
        assertThrows(IOException.class,()->PreparedCanonicalCodecR335.encode(invalid));
        var interrupted=fixture(1200);
        try{
            Thread.currentThread().interrupt();
            assertThrows(java.io.InterruptedIOException.class,()->PreparedCanonicalCodecR335.encode(interrupted));
        }finally{Thread.interrupted();}
    }
}
