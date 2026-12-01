package com.ethk3.novaonepro;

import static org.junit.Assert.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.Test;

/** Exercise the same canonical archive request and receipt types consumed by the writer. */
public final class R344B02StorageContractTest {
    private static final String HASH = "a".repeat(64);

    @Test public void immutableArchiveBindsEveryRowVersionAndFileLength() {
        String table = DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB;
        RetentionArchiveProtocolCP12.Page page = new RetentionArchiveProtocolCP12.Page(
                table,"202612010001",99,HASH,HASH,RetentionTableRegistryCP12.hashForTable(table),
                List.of(new RetentionArchiveProtocolCP12.RowVersion(5011,2)));
        RetentionArchiveProtocolCP12.Page copy = RetentionArchiveProtocolCP12.Page.parse(page.requestJson);
        assertEquals(page.requestId,copy.requestId);
        byte[] key = "immutable row".getBytes(StandardCharsets.UTF_8);
        RetentionArchiveProtocolCP12.Member member = new RetentionArchiveProtocolCP12.Member(5011,2,key,HASH);
        RetentionArchiveProtocolCP12.Receipt original = new RetentionArchiveProtocolCP12.Receipt(
                copy,HASH,1024,HASH,HASH,101,List.of(member));
        RetentionArchiveProtocolCP12.Receipt changedLength = new RetentionArchiveProtocolCP12.Receipt(
                copy,HASH,1025,HASH,HASH,101,List.of(member));
        assertNotEquals(original.manifestHash,changedLength.manifestHash);
        try {
            new RetentionArchiveProtocolCP12.Receipt(copy,HASH,1024,HASH,HASH,101,
                    List.of(new RetentionArchiveProtocolCP12.Member(5011,3,key,HASH)));
            fail("A receipt from another row generation cannot identify this page");
        } catch (IllegalArgumentException rejected) {
            assertTrue(rejected.getMessage().contains("RETENTION"));
        }
    }

    @Test public void everyStaticCombinationHasExactlyOneReference() {
        int next=0;
        for(int position=1;position<=10;position++)for(int a=1;a<=8;a++)
            for(int b=a+1;b<=9;b++)for(int c=b+1;c<=10;c++)
                assertEquals(next++,DeferredEvidenceWriterR36.combinationOrdinal(position,a,b,c));
        assertEquals(1200,next);
        assertEquals(-1,DeferredEvidenceWriterR36.combinationOrdinal(0,1,2,3));
        assertEquals(-1,DeferredEvidenceWriterR36.combinationOrdinal(5,1,1,4));
        assertEquals(-1,DeferredEvidenceWriterR36.combinationOrdinal(10,1,2,11));
    }

    @Test public void replayWitnessSurvivesReopenAndLegacyPageKeepsItsIdentity() {
        String table=V51Repository.ACTION_SPACE;
        String policy=RetentionTableRegistryCP12.hashForTable(table);
        RetentionArchiveProtocolCP12.Page legacy=new RetentionArchiveProtocolCP12.Page(table,"202612010001",25,HASH,HASH,policy,
                List.of(new RetentionArchiveProtocolCP12.RowVersion(2,5)));
        RetentionArchiveProtocolCP12.Page verified=new RetentionArchiveProtocolCP12.Page(table,"202612010001",25,HASH,HASH,policy,
                List.of(new RetentionArchiveProtocolCP12.RowVersion(2,5,HASH)));
        assertNotEquals(legacy.requestId,verified.requestId);
        assertNull(RetentionArchiveProtocolCP12.Page.parse(legacy.requestJson).rows.get(0).replaySha256);
        assertEquals(HASH,RetentionArchiveProtocolCP12.Page.parse(verified.requestJson).rows.get(0).replaySha256);
        assertThrows(IllegalArgumentException.class,()->RetentionArchiveProtocolCP12.Page.parse(
                verified.requestJson.replace(HASH,"not-a-hash")));
    }

    @Test public void deferredOwnershipAddsResearchAndExportPinsToTheOriginalTail() {
        RetentionTableRegistryCP12.Rule rule=RetentionTableRegistryCP12.require(DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB);
        assertArrayEquals(new String[]{"202612010001"},rule.args("202612010001",99));
        for(String reference:new String[]{"v57_research_input_pin_r967","r952_candidate_predraw",
                "FULL_1200_ACTION_EVIDENCE","next_action_ordinal=1200","research_slow_state_r932","FROM draws"})
            assertTrue(reference,rule.eligibleSql.contains(reference));
        assertNotEquals(RetentionTableRegistryCP12.hashForTable("v51_number_event"),
                RetentionTableRegistryCP12.hashForTable(rule.table));
    }
}
