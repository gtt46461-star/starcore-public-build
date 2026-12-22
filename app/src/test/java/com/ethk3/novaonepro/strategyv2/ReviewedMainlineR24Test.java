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

    // Keep the prior 14 dependency pins. Only the reviewed final-commit
    // diagnostic hunk may be unwound. Changes elsewhere still fail H15.
    private static byte[] ownerReceipt320(byte[] bytes){
        assertEquals("e83a6622b37309c1e745bf078083914dca799556d339dacc09664f71c6165c7b",StatsR27.sha256(bytes));
        int at=7158,end=at+1749;
        assertEquals("bc4dc85b51d90bb6cfcbe35d18b9ab02e863cbaf7d065083377f62d515fc3e61",StatsR27.sha256(Arrays.copyOfRange(bytes,at,end)));
        String before="    static void finish(SQLiteDatabase db,V51RuntimeResult result,long trade,String canonical,ExactOriginR24.Prepared inputs){\n        if(!applies(result))return;\n        if(!db.inTransaction()||trade<=0||!result.contract.certifiedPrediction.matches(result.selected)||\n                !V51CandidateRealGateR915.verifyAuthorizedEnvelopeR24(result.contract,result.authorized))\n            throw new IllegalStateException(\"SU1_CANONICAL_PROOF_REQUIRED\");\n        V51OwnerReceiptR24 original=read(db,result,trade,canonical);\n        if(original.proof.candidate.startsWith(CertificateSU1.PREFIX)){\n            MainlineAdapterSU1.bind(db,original);\n            if(!MainlineAdapterSU1.bound(db,original))throw new IllegalStateException(\"SU1_BINDING_READBACK\");\n        }\n        ExactOriginR24.bind(db,inputs,original,canonical,original.committed);\n        if(original.proof.expired())throw new IllegalStateException(\"R24_ORIGIN_LATE\");\n    }\n\n";
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(bytes,0,at);
        byte[] old=before.getBytes(UTF_8);
        out.write(old,0,old.length);
        out.write(bytes,end,bytes.length-end);
        return out.toByteArray();
    }

    // The board proof only replaces the old fixed-site predicate. Verify the
    // entire new file first, then reconstruct it and verify the original H15 pin.
    private static byte[] boardReceipt368(byte[] source){
        assertEquals("0dc00c40a5ec204c0be4789e8d4008500aac2622d8d77587c20bc1b6f3d70346",StatsR27.sha256(source));
        String now=new String(source,UTF_8);
        String added="!BoardOriginalR24.bindChoice(db,c.spec,policy,target,position,c.choice.sourceRevision,schema,p)";
        assertTrue(now.contains(added));
        assertEquals(now.indexOf(added),now.lastIndexOf(added));
        return now.replace(added,"position!=c.spec.position").getBytes(UTF_8);
    }
    @Test public void fullBoardOriginalAndArchivedSelectionRemainPinned() throws Exception {
        Path root=R27TestSupport.root().toPath().resolve(ROOT+"strategyv2");
        String[][] deps={
                {"BoardOriginalR24","dc1d0203830b0a5764b69f86e5dffe05735febdd463df93a85906c450e539aa8"},
                {"BoardProgramR24","d8df075edfce4fc90ccb16fcb3dc78c7ed9495505256ceeecf3f6f187c6694d9"},
                {"BoardFieldR24","0d7e96e58dfef7391d716c6768e064e8374febed56bb2412c038e7c6097808bd"},
                {"BoardAlignmentR24","42bee83984ea73ada254f390e67f44879390df914cced2e1ba65831a2918c553"},
                {"RegisteredOriginR24","5eff5c73d0e0a49bd2c80e8126d8220da8b45d9fdd6839af297603e673976ccf"}
        };
        for(String[] x:deps){
            byte[] source=Files.readAllBytes(root.resolve(x[0]+".java"));
            assertEquals(x[0],x[1],StatsR27.sha256(source));
            source[source.length/2]^=1;
            assertNotEquals(x[1],StatsR27.sha256(source));
        }
    }

    @Test public void neitherOutsideBytesNorChangedProofDependenciesAreExempt() throws Exception {
        Map<String,Object> data=read();
        Path root=R27TestSupport.root().toPath();
        Map<String,String> deps=(Map<String,String>)data.get("dependencies");
        assertEquals(14,deps.size());
        for(Map.Entry<String,String> x:deps.entrySet()){
            byte[] bytes=Files.readAllBytes(root.resolve(x.getKey()));
            if(x.getKey().equals(ROOT+"strategyv2/MainlineFreezeProofR31.java")){
                byte[] changed=bytes.clone();changed[changed.length/2]^=1;
                assertThrows(AssertionError.class,()->boardReceipt368(changed));
                bytes=boardReceipt368(bytes);
            }
            if(x.getKey().equals(ROOT+"V51OwnerReceiptR24.java")){
                byte[] changed=bytes.clone();changed[changed.length/2]^=1;
                assertThrows(AssertionError.class,()->ownerReceipt320(changed));
                bytes=ownerReceipt320(bytes);
            }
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
