package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/**
 * Relational features of permutations, equivariant under any relabelling of the ten symbols.
 * At target t, D_i maps a slot of draw t-i to its slot in t-i-1. Letters 2i-1 and
 * 2i apply D_i and its inverse. A word packs three bits per letter, first letter low.
 * PATH names the endpoint. CYCLE is the uniform measure on the orbit under the
 * entire learned permutation. Neither uses a label or reads a slot of draw t.
 */
final class PermutationWordR24 {
    static final String PATH = "slot_word", CYCLE = "slot_cycle";
    static final int ALPHABET = 6, LIMIT = 5, HISTORY = 4;
    private PermutationWordR24() {}

    static boolean supports(String op) { return PATH.equals(op) || CYCLE.equals(op); }
    static int inverse(int letter) { return ((letter - 1) ^ 1) + 1; }
    static int length(int code) { return (34 - Integer.numberOfLeadingZeros(code)) / 3; }
    static int append(int code, int letter) { return code | (letter << (3 * length(code))); }

    static int reverse(int code) {
        int result = 0;
        for (; code != 0; code >>>= 3) result = (result << 3) | inverse(code & 7);
        return result;
    }
    static boolean valid(String op, int anchor, int code) {
        if (!supports(op) || !PolicyAstR27.pos(anchor) || code <= 0
                || length(code) < 2 || length(code) > LIMIT) return false;
        int prev = 0;
        boolean lag = true;
        for (int c = code; c != 0; c >>>= 3) {
            int letter = c & 7;
            if (letter < 1 || letter > ALPHABET || inverse(letter) == prev) return false;
            if (letter != length(c) * 2) lag = false;
            prev = letter;
        }
        // Applying inverse D_k, ..., inverse D_1 to the anchor just retrieves a lag.
        // W and inverse(W) have exactly the same orbit partition.
        return PATH.equals(op) ? !lag : code <= reverse(code);
    }

    // Lag IDs are parameters. Reusing a map, inverting it and composing
    // a different map change the wiring. Retain equality and orientation
    // while removing the particular lag assignment. An orbit has no
    // preferred forward direction, even after the lags are renamed.
    private static String lettering(int code) {
        int[] labels = new int[HISTORY];
        StringBuilder result = new StringBuilder();
        int used = 0;
        for (; code != 0; code >>>= 3) {
            int letter = code & 7, lag = (letter + 1) / 2;
            if (labels[lag] == 0) labels[lag] = ++used;
            result.append((char) (((letter & 1) == 1 ? 'A' : 'a') + labels[lag] - 1));
        }
        return result.toString();
    }

    static String shape(String op, int code) {
        if (!valid(op, 1, code)) throw new IllegalArgumentException("R24_WORD_SHAPE");
        String forward = lettering(code);
        if (PATH.equals(op)) return forward;
        String backward = lettering(reverse(code));
        return forward.compareTo(backward) <= 0 ? forward : backward;
    }

    static String explain(String kind, int anchor, int word) {
        if (!valid(kind, anchor, word)) throw new IllegalArgumentException("R24_SLOT_WORD");
        StringBuilder b = new StringBuilder(PATH.equals(kind) ? "排列路径终点" : "排列循环分布");
        b.append("（第").append(anchor).append("位");
        for (int c = word; c != 0; c >>>= 3) {
            int letter = c & 7;
            b.append(" → 前").append((letter + 1) / 2).append((letter & 1) == 1 ? "期回溯" : "期逆映射");
        }
        return b.append("）").toString();
    }

    static final class Frame {
        private final byte[] transitions = new byte[ALPHABET * 10];
        void load(int[][] draws, int t) {
            for (int i = 1; i <= HISTORY; i++)
                if (!ReplayDatasetR27.legal(draws[t-i])) throw new IllegalArgumentException("R24_WORD_HISTORY");
            for (int lag = 1; lag < HISTORY; lag++) {
                int[] recent = draws[t - lag], older = draws[t - lag - 1];
                int start = 20 * (lag - 1);
                for (int slot = 0; slot < 10; slot++) {
                    int pos = 0;
                    while (older[pos] != recent[slot]) pos++;
                    transitions[start + slot] = (byte) pos;
                    transitions[start + 10 + pos] = (byte) slot;
                }
            }
        }

        int walk(int slot, int word) {
            for (int c = word; c != 0; c >>>= 3) slot = transitions[10 * ((c & 7) - 1) + slot];
            return slot;
        }
        int orbit(int anchor, int word) {
            int slot = anchor, mask = 0;
            do {
                mask |= 1 << slot;
                slot = walk(slot, word);
            } while (slot != anchor);
            return mask;
        }
    }

    static void fill(ReplayDatasetR27 data, String kind, int anchor, int word, int to, double[] out) {
        if (!valid(kind, anchor, word) || to < 0 || to > data.size() || out.length != data.size() * 10)
            throw new IllegalArgumentException("R24_SLOT_WORD_DOMAIN");
        Frame frame = new Frame();
        boolean path = PATH.equals(kind);
        Arrays.fill(out, Double.NaN);
        for (int i = HISTORY; i < to; i++) {
            if ((i & 31) == 0) CooperativeContinuationR26.poll();
            if (!data.causal.consecutive(i, HISTORY)) continue;
            frame.load(data.draws, i);
            int slots = path ? 1 << frame.walk(anchor - 1, word) : frame.orbit(anchor - 1, word);
            double probability = 1.0 / Integer.bitCount(slots);
            for (int p = 0; p < 10; p++) {
                int digit = data.draws[i - 1][p] - 1;
                out[i * 10 + digit] = ((slots >>> p) & 1) == 1 ? probability : 0;
            }
        }
    }
}
