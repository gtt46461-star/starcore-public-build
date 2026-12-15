package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.*;
import java.util.*;

/**
 * Exact SU2 projection into the existing R974 certified lane (P30). Mirrors
 * MainlineAdapterSU1.prepare: the chosen league member's frozen ACT decision is the
 * rank-one action; the other 1,199 K3 actions are ranked by the same pooled table
 * that produced the decision; the shown probability is the certificate's calibrated
 * value. ABSTAIN or a missing table returns null: the mainline simply does not act.
 */
public final class MainlineAdapterSU2 {
    private MainlineAdapterSU2() {}
    public static final String CONTRACT = HashingSU1.text("SU2_MAINLINE_R24_ORIGINAL_1|LEAGUE_CHOICE|FROZEN_ACT_ONLY|SELECTIVE_CERT|PLATT_CAL|ONE_REAL_PER_PERIOD");

    public static final class Prepared {
        public final CertificateSU2.Authority authority; public final V51Models.PositionAction[] actions; public final V51Models.PositionAction rankOne; public final String recipe,calibrationHash; public final double selectedHitP;
        Prepared(CertificateSU2.Authority a, V51Models.PositionAction[] x, V51Models.PositionAction r, String recipe, double p,String calibration) { calibrationHash=calibration; authority = a; actions = x; rankOne = r; this.recipe = recipe; selectedHitP = p; }
    }

    public static Prepared prepare(DbStore store, V51Models.PredictionContext context, V51Models.PositionAction[] actions) {
        K3ActionSpaceEngine.validateOrThrow(actions);
        long seq = TargetIssueResolver.sequenceOrdinalSU1(context.targetIssue);
        String member = ModelStoreSU2.currentChoice(store.readable(), seq);
        boolean incumbent = member.startsWith("XI_INCUMBENT:");
        if (!member.startsWith("SU2:") && !incumbent) return null;
        String genome = member.substring(member.indexOf(':') + 1);
        CertificateSU2.Authority a = CertificateSU2.read(store.readable(), genome, System.currentTimeMillis());
        if (a == null || a.windowEnd>seq) return null;
        Su2OriginalR24.Fact fact=Su2OriginalR24.read(store.readable(),genome,seq);
        if(fact==null||!fact.live(System.currentTimeMillis(),EventFrameBuilderSU1.generation(store.readable()))
                ||incumbent!=Su2OriginalR24.INCUMBENT.equals(fact.prediction.lane))return null;
        double selected=fact.display(a);
        if(!Double.isFinite(selected))return null;
        String calibration=fact.calibration(a);
        int position=fact.prediction.action.position,mask=fact.prediction.action.mask;
        float[][] P=fact.table;
        int[] k = new int[3]; int j = 0; for (int n = 0; n < 10; n++) if ((mask & (1 << n)) != 0) k[j++] = n + 1;
        int headOrdinal = K3ActionSpaceEngine.globalOrdinal(position, k[0], k[1], k[2]);
        double[] mass = new double[1200]; int headIndex = -1;
        for (int i = 0; i < 1200; i++) {
            V51Models.PositionAction x = actions[i];
            if (K3ActionSpaceEngine.globalOrdinal(x.position, x.n1, x.n2, x.n3) == headOrdinal) headIndex = i;
            float[] p = P[x.position - 1];
            mass[i] = Math.rint(((double) p[x.n1 - 1] + p[x.n2 - 1] + p[x.n3 - 1]) * 1e9) / 1e9;
        }
        if (headIndex < 0) throw new IllegalStateException("SU2_HEAD_NOT_IN_ACTION_SPACE");
        final int hi = headIndex; Integer[] order = new Integer[1200]; for (int i = 0; i < 1200; i++) order[i] = i;
        Arrays.sort(order, (x, y) -> { if (x == hi) return y == hi ? 0 : -1; if (y == hi) return 1; int d = Double.compare(mass[y], mass[x]);
            return d != 0 ? d : Integer.compare(K3ActionSpaceEngine.globalOrdinal(actions[x].position, actions[x].n1, actions[x].n2, actions[x].n3), K3ActionSpaceEngine.globalOrdinal(actions[y].position, actions[y].n1, actions[y].n2, actions[y].n3)); });
        Map<String,Object> proof=new LinkedHashMap<>();
        proof.put("contract",CONTRACT);proof.put("certificate",a.certificate);proof.put("genome",genome);
        proof.put("program",a.program);proof.put("target",context.targetIssue);
        proof.put("position",position);proof.put("mask",mask);proof.put("original",fact.commitment);
        proof.put("calibration",calibration);
        String recipe=JsonR27.write(proof);
        String digest = HashingSU1.text(recipe);
        V51Models.PositionAction[] out = new V51Models.PositionAction[1200];
        for (int rank = 0; rank < 1200; rank++) {
            int i = order[rank]; V51Models.PositionAction x = actions[i];
            out[i] = new V51Models.PositionAction(x.position, x.n1, x.n2, x.n3, x.n4, mass[i], mass[i], rank == 1199 ? 0 : Math.max(0, mass[i] - mass[order[rank + 1]]), x.thirdMargin, x.entropy, x.stability, x.metaFeatures, x.fingerprint, rank + 1,
                V51ChecksumEngine.sha256("CERTIFIED_EXACT_K3_R974|" + x.checksum + '|' + digest + '|' + i + '|' + rank + '|' + mass[i]));
        }
        K3ActionSpaceEngine.validateOrThrow(out);
        return new Prepared(a, out, out[headIndex], recipe, selected,calibration);
    }
}
