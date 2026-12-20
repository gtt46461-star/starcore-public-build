package com.ethk3.novaonepro.strategyv2;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.Assert.*;

/** Reconstruct the exact 296 sources before running the original H15 chain.
 * The current owner, each replaced slice, the restored owner and this inventory
 * have separate byte pins. The preexisting owner tests keep all of their hashes. */
@SuppressWarnings("unchecked")
public final class ReviewedMainlineR24Test {
    private static final String PIN="f20f48313995556fb55566346b4f3814915919f8edbb45f3c0bf9d0ac9b4dd8b";
    private static final String ROOT="app/src/main/java/com/ethk3/novaonepro/";
    private static Map<String,Object> read() throws Exception {
        byte[] b=Files.readAllBytes(R27TestSupport.root().toPath().resolve("verification/r344/repaired-owners-review.json"));
        assertEquals("H15 R34.4 review changed",PIN,StatsR27.sha256(b));
        Map<String,Object> data=(Map<String,Object>)JsonR27.parse(new String(b,UTF_8));
        assertEquals("H15_R344_REVIEW_1",data.get("schema"));
        assertEquals("3d1743718be7905fd700856f6a336e26afe9f7c9",data.get("base"));
        return data;
    }

    static String previous(String id,String body) throws Exception {
        return new String(restore(id,body.getBytes(UTF_8)),UTF_8);
    }

    static byte[] restore(String id,byte[] source) throws Exception {
        Map<String,Object> owners=(Map<String,Object>)read().get("owners");
        Map<String,Object> entry=(Map<String,Object>)owners.get(id);
        assertNotNull(entry);
        assertEquals(ROOT+id+".java",entry.get("path"));
        assertEquals("Unreviewed owner bytes "+id,entry.get("afterSha256"),StatsR27.sha256(source));
        ByteArrayOutputStream result=new ByteArrayOutputStream();
        int offset=0;
        List<Map<String,Object>> changes=(List<Map<String,Object>>)entry.get("hunks");
        assertFalse(changes.isEmpty());
        for(Map<String,Object> row:changes) {
            int begin=((Number)row.get("start")).intValue();
            int length=((Number)row.get("length")).intValue();
            assertTrue(begin>=offset&&length>0&&begin<=source.length-length);
            assertEquals(row.get("afterSha256"),StatsR27.sha256(Arrays.copyOfRange(source,begin,begin+length)));
            byte[] prior=((String)row.get("before")).getBytes(UTF_8);
            assertEquals(row.get("beforeSha256"),StatsR27.sha256(prior));
            result.write(source,offset,begin-offset);
            result.write(prior);
            offset=begin+length;
        }
        result.write(source,offset,source.length-offset);
        byte[] restored=result.toByteArray();
        assertEquals("Owner must match the 296 baseline "+id,entry.get("beforeSha256"),StatsR27.sha256(restored));
        return restored;
    }

    @Test public void neitherOutsideBytesNorChangedProofDependenciesAreExempt() throws Exception {
        Map<String,Object> data=read();
        Path root=R27TestSupport.root().toPath();
        Map<String,String> deps=(Map<String,String>)data.get("dependencies");
        assertEquals(14,deps.size());
        for(Map.Entry<String,String> x:deps.entrySet()){
            byte[] bytes=Files.readAllBytes(root.resolve(x.getKey()));
            assertEquals(x.getKey(),x.getValue(),StatsR27.sha256(bytes));
            bytes[bytes.length/2]^=1;
            assertNotEquals(x.getValue(),StatsR27.sha256(bytes));
        }
        Map<String,Object> owners=(Map<String,Object>)data.get("owners");
        assertEquals(5,owners.size());
        int total=0;
        for(String id:owners.keySet()){
            byte[] bytes=Files.readAllBytes(root.resolve(ROOT+id+".java"));
            assertFalse(Arrays.equals(bytes,restore(id,bytes)));
            Map<String,Object> entry=(Map<String,Object>)owners.get(id);
            for(Map<String,Object> change:(List<Map<String,Object>>)entry.get("hunks")){
                int at=((Number)change.get("start")).intValue()+((Number)change.get("length")).intValue()/2;
                bytes[at]^=1;
                assertThrows(AssertionError.class,()->restore(id,bytes));
                bytes[at]^=1;
                total++;
            }
            assertThrows(AssertionError.class,()->restore(id,Arrays.copyOf(bytes,bytes.length+1)));
        }
        assertEquals(52,total);
    }
}
