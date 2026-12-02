package com.ethk3.novaonepro;

import com.ethk3.novaonepro.r952.HistoryContinuityR341;
import com.ethk3.novaonepro.r952.LongScaleCountsR80;
import com.ethk3.novaonepro.strategyv2.CheckpointArtifactsR26;
import com.ethk3.novaonepro.strategyv2.ChunkedCheckpointR26;
import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.Test;

import static org.junit.Assert.*;

public final class R344B05CheckpointContractTest {
    @Test public void contiguousSuffixChangesOnlyWhenTheOriginalMissingIssueArrives() {
        Models.Draw first = draw("202611250001", 1000);
        Models.Draw late = draw("202611250002", 9000);
        Models.Draw last = draw("202611250003", 3000);
        HistoryContinuityR341.Inspection gap = HistoryContinuityR341.inspect(List.of(first, last));
        assertEquals(1, gap.contiguousSuffixStart);
        assertEquals("202611250002", gap.gaps.get(0).expected);
        HistoryContinuityR341.Inspection repaired = HistoryContinuityR341.inspect(List.of(first, late, last));
        assertEquals(0, repaired.contiguousSuffixStart);
        assertTrue(repaired.gaps.isEmpty());
        assertNotEquals(gap.sourceHash, repaired.sourceHash);
        assertThrows(IllegalArgumentException.class, () -> HistoryContinuityR341.inspect(List.of(first, last, late)));
    }

    @Test public void compactStateRestartRejectsGapsAndCorruptionWithIdenticalFinalState() {
        LongScaleCountsR80 continuous = new LongScaleCountsR80();
        int[] values = {0,1,2,3,4,5,6,7,8,9};
        continuous.append(100, values);
        byte[] before = continuous.checkpoint();
        assertThrows(IllegalArgumentException.class, () -> continuous.append(102, values));
        assertArrayEquals(before, continuous.checkpoint());
        LongScaleCountsR80 recovered = LongScaleCountsR80.restore(before, LongScaleCountsR80.checkpointHash(before));
        continuous.append(101, values);
        recovered.append(101, values);
        assertArrayEquals(continuous.checkpoint(), recovered.checkpoint());
        assertEquals(2, recovered.support(1440));
        assertFalse(recovered.ready(1440));
        assertFalse(recovered.ready(10080));
        assertFalse(recovered.ready(43200));
        before[32] ^= 1;
        assertThrows(IllegalArgumentException.class,
                () -> LongScaleCountsR80.restore(before, LongScaleCountsR80.checkpointHash(new LongScaleCountsR80().checkpoint())));
    }

    @Test public void chunkReadRequiresActualOriginalBytesEachTime() throws Exception {
        Map<String,byte[]> stored = new HashMap<>();
        ChunkedCheckpointR26.Store cas = new ChunkedCheckpointR26.Store() {
            @Override public String put(byte[] value) {
                String hash = CheckpointArtifactsR26.sha(value);
                stored.put(hash, value);
                return hash;
            }

            @Override public InputStream open(String hash) throws IOException {
                byte[] body = stored.get(hash);
                if (body == null) throw new FileNotFoundException(hash);
                if (!hash.equals(CheckpointArtifactsR26.sha(body))) throw new IOException("WRONG_ORIGINAL");
                return new ByteArrayInputStream(body);
            }
        };
        byte[] original = new byte[350_000];
        new Random(344025).nextBytes(original);
        byte[] root = ChunkedCheckpointR26.write(out -> out.write(original), cas);
        try (InputStream input = ChunkedCheckpointR26.open(root, cas)) {
            assertArrayEquals(original, input.readAllBytes());
        }
        String child = ChunkedCheckpointR26.children(root).iterator().next();
        byte[] retained = stored.remove(child);
        assertThrows(FileNotFoundException.class, () -> consume(root, cas));
        byte[] substitute = retained.clone();
        substitute[0] ^= 1;
        stored.put(child, substitute);
        assertEquals("WRONG_ORIGINAL", assertThrows(IOException.class, () -> consume(root, cas)).getMessage());
        stored.put(child, retained);
        assertArrayEquals(original, consume(root, cas));
    }

    private static byte[] consume(byte[] root, ChunkedCheckpointR26.Store cas) throws IOException {
        try (InputStream input = ChunkedCheckpointR26.open(root, cas)) {
            return input.readAllBytes();
        }
    }

    private static Models.Draw draw(String issue, long at) {
        Models.Draw row = new Models.Draw();
        row.issue = issue;
        row.openTime = 10;
        row.fetchTime = at;
        for (int i = 0; i < 10; i++) row.numbers[i] = i + 1;
        return row;
    }
}
