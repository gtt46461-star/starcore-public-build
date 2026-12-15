package com.ethk3.novaonepro;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class FullSurfaceR24Test {
    @Test public void normalizedHistoryAndRawPositionCallsMatchWithoutCachingCallerEdits()
            throws ReflectiveOperationException {
        PatternStateEngine engine = new PatternStateEngine();
        List<PatternStateEngine.DrawRecord> rows = new ArrayList<>();
        Random random = new Random(78347L);
        for (int i = 0; i < 240; ++i) {
            List<Integer> a = new ArrayList<>();
            for (int n = 1; n <= 10; ++n) a.add(n);
            Collections.shuffle(a, random);
            rows.add(new PatternStateEngine.DrawRecord("" + (200000 + i), a.toString(), i));
        }
        for (int length : new int[] {1, 16, 33, 65, 160, 240}) {
            List<PatternStateEngine.DrawRecord> prefix = rows.subList(0, length);
            var all = engine.analyze(prefix, "");
            assertEquals(length, all.drawCount);
            for (int p = 1; p <= 10; ++p) {
                var direct = engine.analyzePosition(prefix, p);
                for (Field f : PatternStateEngine.PositionPattern.class.getFields()) {
                    if (!Modifier.isStatic(f.getModifiers()))
                        assertEquals(length + "/" + p + "/" + f.getName(),
                                f.get(direct), f.get(all.positionPatterns[p - 1]));
                }
            }
        }
        String fp = engine.analyze(rows, "").b06Evidence.fingerprint;
        var last = rows.get(239);
        String original = last.openCode;
        last.openCode = "0 2 3 4 5 6 7 8 9 10";
        assertEquals(239, engine.analyze(rows, "").drawCount);
        last.openCode = null;
        assertEquals(239, engine.analyze(rows, "").drawCount);
        last.openCode = original;
        int[] outside = engine.parseOpenCode(original);
        outside[0] = -1;
        Collections.reverse(rows);
        rows.add(null);
        rows.add(new PatternStateEngine.DrawRecord("", original, 1000L));
        assertEquals(fp, engine.analyze(rows, "").b06Evidence.fingerprint);
    }

    private static V51Models.PositionAction row(int p, int a, int b, int c, int n4, int i) {
        return new V51Models.PositionAction(p, a, b, c, n4, (i % 17) / 17.0, -i * 1.0e-9,
                0, 0, 0, 0, new double[0], "fp/" + i, i + 1, "proof/" + i);
    }

    @Test public void allOrdinalsAndFullPayloadMatchIndependentSerializerInAnyOrder() {
        var entries = new ArrayList<V51Models.PositionAction>();
        for (int p = 1; p <= 10; ++p)
            for (int a = 1; a <= 8; ++a)
                for (int b = a + 1; b <= 9; ++b)
                    for (int c = b + 1; c <= 10; ++c) {
                        int n = 1;
                        while (n == a || n == b || n == c) ++n;
                        assertEquals(entries.size(), K3ActionSpaceEngine.globalOrdinal(p, a, b, c));
                        entries.add(row(p, a, b, c, n, entries.size()));
                    }
        Collections.shuffle(entries, new Random(85112));
        var all = entries.toArray(new V51Models.PositionAction[0]);
        StringBuilder payload = new StringBuilder();
        for (var a : all) {
            String expected = (a.rank - 1) + ":" + a.position + "|" + a.n1 + "|" + a.n2 + "|"
                    + a.n3 + "|" + a.n4 + "|" + a.rawActionP + "|" + a.rankScore + "|" + a.rank
                    + "|" + a.fingerprint + "|" + a.checksum + ";";
            assertEquals(expected, K3ActionSpaceEngine.canonicalPayloadRow(a.position, a.n1, a.n2, a.n3,
                    a.n4, a.rawActionP, a.rankScore, a.rank, a.fingerprint, a.checksum));
            payload.append(expected);
        }
        var checked = K3ActionSpaceEngine.validateDetailed(all);
        assertTrue(checked.valid);
        assertEquals(1200, checked.uniqueRows);
        assertEquals(V51ChecksumEngine.sha256("B10_ACTION_PAYLOAD|" + payload), checked.payloadHash);
        assertEquals(K3ActionSpaceEngine.actionSpaceHashFromPayloadBody(payload.toString(), 1200),
                K3ActionSpaceEngine.actionSpaceHash(all));
        all[0] = all[1199];
        var rejected = K3ActionSpaceEngine.validateDetailed(all);
        assertFalse(rejected.valid);
        assertEquals(1199, rejected.uniqueRows);
        assertEquals("DUPLICATE", rejected.findings[0].code);
        assertThrows(IllegalStateException.class, () -> K3ActionSpaceEngine.validateOrThrow(all));
    }

    @Test public void rankerChecksUnorderedDuplicatesStrictK3AndNonFiniteInputs() {
        var identity = K3ActionSpaceEngine.enumerateIdentityUniverse();
        var strict = new V51Models.PositionAction[1200];
        double[][] meta = new double[1200][96];
        for (int i = 0; i < strict.length; ++i) {
            var a = identity[i];
            strict[i] = row(a.position, a.n1, a.n2, a.n3, 0, i);
        }
        var ranker = new V51ActionRankerEngine();
        var valid = ranker.rankDetailed(strict, meta);
        assertEquals(1200, valid.ranked.length);
        assertEquals(1, valid.rankOne.rank);
        var last = strict[1199];
        strict[1199] = row(1, 3, 1, 2, 0, 1199);
        Runnable attempt = () -> ranker.rankDetailed(strict, meta);
        assertEquals("F03_RANK_DUPLICATE_ACTION",
                assertThrows(IllegalArgumentException.class, attempt::run).getMessage());
        strict[1199] = row(10, 8, 9, 10, 7, 1199);
        assertEquals("F03_RANK_ACTION_IDENTITY",
                assertThrows(IllegalArgumentException.class, attempt::run).getMessage());
        strict[1199] = last;
        meta[1199][95] = Double.NaN;
        assertEquals("R932_RANK_NONFINITE_INPUT",
                assertThrows(IllegalArgumentException.class, attempt::run).getMessage());
    }
}
