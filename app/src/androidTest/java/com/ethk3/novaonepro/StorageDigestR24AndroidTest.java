package com.ethk3.novaonepro;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import com.ethk3.novaonepro.StorageBudgetR31.Config;

@RunWith(AndroidJUnit4.class)
public final class StorageDigestR24AndroidTest {
    private static String legacy(byte[] bytes)throws Exception{
        StringBuilder out=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))
            out.append(String.format(Locale.ROOT,"%02x",b&255));
        return out.toString();
    }
    @Test public void storageDigestsMatchEveryByteAcrossHashAndBlockBoundaries()throws Exception{
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                StorageBudgetR31.sha(new byte[0]));
        for(int n:new int[]{1,2,31,32,33,55,56,63,64,65,127,128,129,256,513,8192}){
            byte[] input=new byte[n];
            for(int i=0;i<n;i++)input[i]=(byte)(i*139+21);
            String first=legacy(input);
            assertEquals(first,StorageBudgetR31.sha(input));
            input[n-1]^=(byte)128;
            assertNotEquals(first,StorageBudgetR31.sha(input));
            assertEquals(legacy(input),StorageBudgetR31.sha(input));
        }
    }
    @Test public void freeSpaceAndCapacityChangesCannotInheritAnotherConfiguration()throws Exception{
        Set<String> keys=new HashSet<>();
        Config prod=Config.production();
        for(Config c:new Config[]{prod,new Config(prod.normalHard,prod.transientHard,prod.freeFloor,
                prod.metadataHeadroom,prod.version),new Config(111,222,33,44,"旧版"),
                new Config(111,222,33,44,"旧版",true),new Config(112,222,33,44,"旧版"),
                new Config(111,223,33,44,"旧版"),new Config(111,222,34,44,"旧版"),
                new Config(111,222,33,45,"旧版"),new Config(111,222,33,44,"新版")}){
            String ref=legacy((c.version+"|"+c.normalHard+"|"+c.transientHard+"|"+c.freeFloor+"|"
                    +c.metadataHeadroom+(c.capacityDriven?"|FREE_DISK":"")).getBytes(StandardCharsets.UTF_8));
            assertEquals(ref,c.hash());
            assertTrue(keys.add(c.hash()));
            for(int i=0;i<256;i++)assertEquals(ref,c.hash());
        }
        assertEquals(prod.hash(),Config.production().hash());
        try{new Config(111,110,0,0,"");fail("invalid hard limit accepted");}
        catch(IllegalArgumentException expected){assertEquals("STORAGE_CONFIG",expected.getMessage());}
    }
}
