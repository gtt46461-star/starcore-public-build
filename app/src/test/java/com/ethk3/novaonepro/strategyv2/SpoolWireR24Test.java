package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public class SpoolWireR24Test {
    @Test public void readbackMustMatchExactlyEvenWithShortReads() throws Exception {
        byte[] expected = "已提交|任务保持原哈希".getBytes(StandardCharsets.UTF_8);
        WriterHoldFaultsR31.verifyWrittenR24(new ByteArrayInputStream(expected) {
            @Override public int read(byte[] data, int start, int max) {
                return super.read(data, start, Math.min(3,max));
            }
        },expected);
        for (int size : new int[]{0, expected.length-1,expected.length,expected.length+1,8193}) {
            byte[] bad = java.util.Arrays.copyOf(expected,size);
            if (size == expected.length) bad[3] ^= 1;
            try {
                WriterHoldFaultsR31.verifyWrittenR24(new ByteArrayInputStream(bad),size > 8192 ? bad : expected);
                fail("accepted bad envelope " + size);
            } catch (IOException rejected) {
                assertTrue(rejected.getMessage().startsWith("WRITER_SPOOL_"));
            }
        }
    }
}
