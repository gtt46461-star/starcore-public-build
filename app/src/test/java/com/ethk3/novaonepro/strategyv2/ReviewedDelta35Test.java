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

/** Check Rev35 bytes first, then run all earlier owners on the exact 414 byte stream.
 * This conversion exists only in the H15 tests. It cannot authorize a model or a build. */
@SuppressWarnings("unchecked")
public final class ReviewedDelta35Test {
    private static final String PIN="fbf99bfb47322e86a0284f214565f858129b5235fc804442f4e55f1da7779d43";
    private static final String ROOT="app/src/main/java/com/ethk3/novaonepro/";
    private static final String INDEX="verification/rev35/owners-from-414.json";
    private static Map<String,Object> review;
    private static Path path(String rel) { return R27TestSupport.root().toPath().resolve(rel); }

    private static Map<String,Object> parse(byte[] b) {
        assertEquals("H15 Rev35 review changed",PIN,StatsR27.sha256(b));
        Map<String,Object> value=(Map<String,Object>) JsonR27.parse(new String(b,UTF_8));
        assertEquals("REV35_REVIEW_FROM_414_1",value.get("schema"));
        assertEquals("e60d20a39ad3fcd6173761779d892e885d47242a",value.get("base"));
        return value;
    }

    private static synchronized Map<String,Object> read() throws Exception {
        if(review==null)review=parse(Files.readAllBytes(path(INDEX)));
        return review;
    }

    static byte[] from414(String id,byte[] source) throws Exception {
        Map<String,Object> units=(Map<String,Object>)read().get("units");
        Map<String,Object> row=(Map<String,Object>)units.get(id);
        // Unchanged owners fall straight through to their original hash checks.
        if(row==null)return source;
        assertEquals(ROOT+id+".java",row.get("path"));
        assertEquals("Unreviewed Rev35 change in "+id,row.get("afterSha256"),StatsR27.sha256(source));
        List<Map<String,Object>> spans=(List<Map<String,Object>>)row.get("hunks");
        assertFalse(spans.isEmpty());
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        int offset=0;
        for(Map<String,Object> span:spans){
            int start=((Number)span.get("start")).intValue();
            int n=((Number)span.get("length")).intValue();
            assertTrue(id,start>=offset&&n>0&&start<=source.length-n);
            assertEquals(span.get("afterSha256"),StatsR27.sha256(Arrays.copyOfRange(source,start,start+n)));
            byte[] previous=((String)span.get("before")).getBytes(UTF_8);
            assertEquals(span.get("beforeSha256"),StatsR27.sha256(previous));
            out.write(source,offset,start-offset);
            out.write(previous);
            offset=start+n;
        }
        out.write(source,offset,source.length-offset);
        byte[] old=out.toByteArray();
        assertEquals("Wrong 414 bytes "+id,row.get("beforeSha256"),StatsR27.sha256(old));
        return old;
    }

    @Test public void allHunksAndBothSidesOfEachOwnerArePinned() throws Exception {
        byte[] b=Files.readAllBytes(path(INDEX));
        parse(b);
        b[b.length/2]^=1;
        assertThrows(AssertionError.class,()->parse(b));
        Map<String,Object> units=(Map<String,Object>)read().get("units");
        assertEquals(54,units.size());
        assertTrue(units.keySet().containsAll(List.of("strategyv2/SchemaR27","V51RuntimeOrchestrator",
                "UnifiedResearchChoiceR932","strategyv2/StrategySchemaSU1","V51ActionRankerEngine",
                "strategyv2/LiveShadowsR27","strategyv2/ModelSurfaceStoreR30",
                "DbStore","DecisionGateEngine","strategyv2/RetentionMigrationR34",
                "strategyv2/BoardPublicationR24","strategyv2/NeuralReadR24","strategyv2/MainlineFreezeProofR31")));
        int count=0;
        for(String id:units.keySet()) {
            byte[] current=Files.readAllBytes(path(ROOT+id+".java"));
            byte[] before=from414(id,current);
            assertFalse(Arrays.equals(current,before));
            assertThrows(AssertionError.class,()->from414(id,before));
            assertThrows(AssertionError.class,()->from414(id,Arrays.copyOf(current,current.length+1)));
            var row=(Map<String,Object>)units.get(id);
            for(var span:(List<Map<String,Object>>)row.get("hunks")){
                int at=((Number)span.get("start")).intValue()+((Number)span.get("length")).intValue()/2;
                current[at]^=1;
                assertThrows(AssertionError.class,()->from414(id,current));
                current[at]^=1;
                count++;
            }
        }
        assertEquals(383,count);
    }

    private static void rejectChangedGuard(String id,String guard,String weakened) throws Exception {
        String source=Files.readString(path(ROOT+id+".java"),UTF_8);
        int index=source.indexOf(guard);
        assertTrue(id,index>=0);
        assertEquals(id,index,source.lastIndexOf(guard));
        byte[] mutated=source.replace(guard,weakened).getBytes(UTF_8);
        assertThrows(AssertionError.class,()->from414(id,mutated));
    }

    @Test public void rejectLostDrainPriorityAndReversedIdentityVeto() throws Exception {
        rejectChangedGuard("DbStore","if (DatabaseCoordinator.requestFaultDrainR35()) return false;",
                "if (DatabaseCoordinator.requestFaultDrainR35()) return true;");
        rejectChangedGuard("DecisionGateEngine","observedIdentity!=null&&!BuildIdentity.isRuntimeCompatible(observedIdentity)",
                "observedIdentity!=null&&BuildIdentity.isRuntimeCompatible(observedIdentity)");
    }

    @Test public void rejectReusedActionAndMissingCatalogChecks() throws Exception {
        rejectChangedGuard("strategyv2/BoardActionStudyR24","BoardTrialHistoryR35.spent(g,trial,first,end);",
                "return next;");
        rejectChangedGuard("strategyv2/BoardParentsR24","if(available&&rate>pressure){",
                "if(rate>pressure){");
        rejectChangedGuard("strategyv2/EvolutionLoopR27",
                "BoardTrialHistoryR35.carry(l.genStats,l.ctx,l.step==1?l.generation-1:l.generation);",
                "l.genStats.remove(BoardTrialHistoryR35.KEY);");
        rejectChangedGuard("strategyv2/RetentionMigrationR34",
                "if(c.isNull(2)||c.getInt(2)!=parts.size()||c.isNull(3))return separatePlanR35(db);",
                "if(c.isNull(2))return separatePlanR35(db);");
    }

    @Test public void noLegacyFallbackForNewTimeAndCommitGuards() throws Exception {
        Map<String,Object> extra=(Map<String,Object>)read().get("additions");
        assertEquals(java.util.Set.of("CanonicalAckR35","LiveWindowR35","strategyv2/BoardTrialHistoryR35"),extra.keySet());
        for(String key:extra.keySet()) {
            byte[] current=Files.readAllBytes(path(ROOT+key+".java"));
            assertEquals(key,extra.get(key),StatsR27.sha256(current));
            current[current.length/2]^=1;
            assertNotEquals(key,extra.get(key),StatsR27.sha256(current));
        }
    }
}
