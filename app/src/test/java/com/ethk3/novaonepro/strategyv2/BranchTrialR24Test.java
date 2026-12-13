package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static org.junit.Assert.*;

/** Both signal and IID controls are synthetic and isolated from store/future roles. */
public class BranchTrialR24Test {
    static PolicySpecR27 signalParent(int index) { return signalParent(index,1); }
    static PolicySpecR27 signalParent(int index, double tau) {
        Node n = op("zscore",leaf("cross",index + 1,1));
        return new PolicySpecR27(n,1,PolicySpecR27.Rule.ALWAYS,0,1,tau,false,
                index == 1 ? .10 : .12, .08,
                new PolicySpecR27.Meta("I0"+index,"SEED",Collections.emptyList(),0,index,"isolated fixture"));
    }
    static ReplayDatasetR27 data(boolean signal) {
        ReplayDatasetR27 d = ReplayDatasetR27.synthetic(3000,182214L,null);
        if (!signal) return d;
        int[][] draws = new int[d.size()][];
        StatsR27.SplitMix r = new StatsR27.SplitMix(54L);
        for (int t = 0; t < d.size(); t++) {
            int[] row = draws[t] = d.draws[t].clone();
            if (t == 0 || !r.chance(.76)) continue;
            int target = draws[t-1][1+r.nextInt(2)];
            int k = 0;
            while (row[k] != target) k++;
            row[k] = row[0];
            row[0] = target;
        }
        return d.withDraws(draws);
    }
    @Test public void bothSignalsAndEveryAblationAreMeasuredOnTheSameCalendar() {
        for (int id : new int[]{0,1,2}) {
            boolean planted = id != 0;
            double tau = id == 2 ? .6 : 1;
            ReplayDatasetR27 source = data(planted);
            try (FeatureCacheR27 f = new FeatureCacheR27(source);
                 EvalContextR27 ctx = new EvalContextR27(f,SplitR27.of(source,null),null)) {
                PolicySpecR27 x = signalParent(1,tau), y = signalParent(2,tau);
                PolicySpecR27 a = x.policyHash().compareTo(y.policyHash()) < 0 ? x : y;
                PolicySpecR27 b = a == x ? y : x;
                PolicySpecR27 full = FusionOpsR27.pairedR24(a,b,tau,tau,"max",9,1);
                assertNotNull(full);
                BranchTrialR24.Trial trial = BranchTrialR24.compare(full,a,b,ctx);
                System.out.println("R24_SYNTHETIC planted="+planted+" "+JsonR27.write(trial.receipt));
                assertEquals(10,trial.comparisons.size());
                if(id==2)GenerationProbeR24.arms(trial,a,b);
                assertEquals(trial.state,id==2,trial.admitted());
                if (id==0) assertEquals("NO_GAIN_OVER_UNIFORM",trial.state);
                if (id==1) assertEquals("NO_GAIN_OVER_FIXED_ENSEMBLE",trial.state);
                assertEquals(false,trial.receipt.get("qualification"));
                for (Object item : trial.comparisons.values()) {
                    Map<?,?> arm = (Map<?,?>)item;
                    int n = ctx.split.selectTo - ctx.split.selectFrom;
                    assertEquals(n,arm.get("paired"));
                    assertEquals(0L,arm.get("missing"));
                    int cases = 0;
                    for (String key : Arrays.asList("bothHit","onlyChildHit","onlyControlHit","bothMiss",
                            "onlyChildActs","onlyControlActs","bothSkip")) cases += (int)arm.get(key);
                    assertEquals(n,cases);
                    assertTrue((int)arm.get("numericChanges")>0);
                    assertTrue((int)arm.get("selectionChanges")>0);
                }
            }
        }
    }
}
