package com.ethk3.novaonepro.strategyv2;

import java.security.MessageDigest;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class BufferedTableR24Test {
    private void number(MessageDigest hash,long value){
        for(int k=56;k>=0;k-=8)hash.update((byte)(value>>>k));
    }
    @Test public void typeAndLengthDelimitedRowsRetainTheirOriginalAddress()throws Exception{
        Random rng=new Random(185714L);
        for(int size:new int[]{0,1,7,19,8191,8192,8193,65536}){
            TableWindowR24.Digest buffer=new TableWindowR24.Digest();
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            int budget=0;
            for(int row=0;row<257;row++){
                int type=rng.nextInt(5);
                long value=rng.nextLong();
                buffer.type(type);hash.update((byte)type);
                buffer.number(value);number(hash,value);
                byte[] bytes=new byte[row%21==0?size:rng.nextInt(43)];
                rng.nextBytes(bytes);
                buffer.data(bytes);number(hash,bytes.length);hash.update(bytes);
                budget+=bytes.length+16;
            }
            assertEquals(budget,buffer.bytes);
            assertEquals(StatsR27.sha256(hash.digest()),buffer.finish());
        }
    }
}
