package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import com.ethk3.novaonepro.AtomReplayR27;
import org.junit.Test;

/** H01 / R27-014: point-in-time leakage test. For every leaf kind (including every family leaf) and for all 240
 * registered atoms, replacing draw t and everything after it by random permutations must not change any value at
 * rows ≤ t. */
public class R27LeakageTest {
    static ReplayDatasetR27 perturbFrom(ReplayDatasetR27 d, int t, long seed) {
        StatsR27.SplitMix r = new StatsR27.SplitMix(seed); int[][] x = new int[d.size()][];
        for (int i = 0; i < d.size(); i++) x[i] = i < t ? d.draws[i] : ReplayDatasetR27.randomPermutation(r);
        return d.withDraws(x);
    }

    @Test public void everyLeafKindIsPointInTime() throws Exception {
        ReplayDatasetR27 d = R27TestSupport.csv(900);
        java.util.List<PolicyAstR27.Node> leaves = new java.util.ArrayList<>();
        for (String k : PolicyAstR27.LEAVES.keySet()) {
            if (k.equals("family")) { for (int f : PolicyAstR27.FAMILY_LEAVES) leaves.add(PolicyAstR27.leaf("family", f)); continue; }
            leaves.add(OperatorGoldenR27.sample(k));
        }
        int checks=0,boards=0;
        for (PolicyAstR27.Node leaf : leaves) for (int tp : new int[] {1, 7}) {
            boolean board=BoardProgramR24.kind(leaf.op);
            try(var f=new FeatureCacheR27(d,8)){
                if(board){
                    // Preserve both original perturbation streams. A board
                    // rejects a scalar target and predicts all ten together.
                    var failure=assertThrows(IllegalArgumentException.class,()->PolicyAstR27.eval(leaf,f,tp));
                    assertEquals("R24_BOARD_INPUT",failure.getMessage());
                    boards++;
                }
                int target=board?BoardProgramR24.DOMAIN:tp;
                try(var base=PolicyAstR27.evalScopedR31(leaf,f,target)){
                    for(int t:new int[]{300,650,899}){
                        var changed=perturbFrom(d,t,t*31L+tp);
                        try(var next=new FeatureCacheR27(changed,8);
                            var v=PolicyAstR27.evalScopedR31(leaf,next,target)){
                            String label=leaf+"@tp"+tp+" perturbed from "+t;
                            if(board){
                                assertNotNull(base.board);assertNotNull(v.board);
                                for(int i=0;i<=t;i++){
                                    assertEquals(label,base.board.at(i),v.board.at(i));
                                    for(int k=0;k<10;k++){
                                        assertEquals(label,base.board.rows.members(i,k),v.board.rows.members(i,k));
                                        assertEquals(label,base.board.rows.coordinates(i,k),v.board.rows.coordinates(i,k));
                                    }
                                }
                            }
                            for(int i=0;i<=t*10+9;i++)
                                assertEquals(label+" row "+i/10,Double.doubleToLongBits(base.at(i)),Double.doubleToLongBits(v.at(i)));
                            checks++;
                        }
                    }
                }
            }
        }
        assertTrue(boards>0);
        assertEquals(6*leaves.size(),checks);
        R27TestSupport.log("H01_LEAVES_PASS leaves=" + leaves.size() + " checks=" + checks);
    }

    @Test public void all240AtomsArePointInTime() throws Exception {
        ReplayDatasetR27 d = R27TestSupport.csv(700);
        int atoms = 0;
        for (int t : new int[] {120, 480, 699}) {
            AtomReplayR27.Frame base = AtomReplayR27.build(d, t, t + 1), pert = AtomReplayR27.build(perturbFrom(d, t, 99 + t), t, t + 1);
            for(int p=0;p<10;p++){
                assertNotNull("atoms materialized at row "+t,base.values[p]);
                assertEquals(240,base.values[p].length);
                for(int a=0;a<240;a++){
                    String label="atom "+a+" row "+t+" position "+(p+1);
                    assertEquals(label,Double.doubleToLongBits(base.values[p][a]),Double.doubleToLongBits(pert.values[p][a]));
                    assertEquals(label,base.present[p][a],pert.present[p][a]);
                }
            }
            atoms = 240;
        }
        R27TestSupport.log("H01_ATOMS_PASS atoms=" + atoms + " rows=3");
    }
}
