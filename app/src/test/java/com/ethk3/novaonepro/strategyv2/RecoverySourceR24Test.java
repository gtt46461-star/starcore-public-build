package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class RecoverySourceR24Test {
    @Rule public final TemporaryFolder temporary=new TemporaryFolder();
    @Test public void corruptHotThenValidColdThenExactIntake()throws Exception{
        File root=temporary.newFolder("cas");byte[] body=new byte[8193];new Random(471).nextBytes(body);
        String hash=RecoverySourceR24.hex(MessageDigest.getInstance("SHA-256").digest(body));
        File hot=ColdCheckpointR324.hotFile(root,hash);File intake=temporary.newFile("intake");
        Files.write(hot.toPath(),body);Files.write(intake.toPath(),body);
        assertEquals("HOT",RecoverySourceR24.find(root,intake,hash,()->true).tier);
        ColdCheckpointR324.archive(root,hash,dir->{});
        Files.write(hot.toPath(),new byte[]{1});
        RecoverySourceR24 valid=RecoverySourceR24.find(root,intake,hash,()->true);
        assertEquals("COLD",valid.tier);assertArrayEquals(body,valid.read(root,intake,()->true));
        assertEquals(Collections.singletonList(hot),valid.blocked);
        Files.write(ColdCheckpointR324.coldFile(root,hash).toPath(),new byte[]{2});
        RecoverySourceR24 backup=RecoverySourceR24.find(root,intake,hash,()->true);
        assertEquals("INTAKE",backup.tier);assertEquals(2,backup.blocked.size());
        assertArrayEquals(body,backup.read(root,intake,()->true));
        Files.write(intake.toPath(),new byte[]{3});
        try{backup.read(root,intake,()->true);fail("changed intake");}catch(IOException expected){}
        try{RecoverySourceR24.find(root,intake,hash,()->true);fail("invalid hash");}
        catch(IOException expected){assertTrue(expected.getMessage().contains("EXACT_OLD_HASH_MISMATCH"));}
        assertEquals(1,hot.length());
        try{RecoverySourceR24.find(root,intake,hash,()->false);fail("yield not respected");}
        catch(InterruptedIOException expected){}
    }
    @Test public void missingIdentityAndPathAreNotRecovered()throws Exception{
        File root=temporary.newFolder("empty");
        try{RecoverySourceR24.find(root,null,"0".repeat(64),()->true);fail("absent");}
        catch(FileNotFoundException expected){}
        try{RecoverySourceR24.find(root,null,"../hash",()->true);fail("path escape");}
        catch(IOException expected){}
    }
}
