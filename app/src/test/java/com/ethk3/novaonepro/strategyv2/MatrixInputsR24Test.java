package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.changes;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;

public final class MatrixInputsR24Test {
    static ReplayDatasetR27 staggered(int n,int wait){
        var raw=changes(n,0,n,-1,354);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int t=0;t<n;t++){
            // Earlier rows continue arriving before any more recent
            // labels. The last group is then disclosed out of order.
            int late=t<n*3/4?wait:0;
            rows.add(new ReplayDatasetR27.Row(raw.issues[t],raw.ordinals[t],raw.draws[t].clone(),
                    raw.openTimeR31[t],raw.knownAtR31[t]+60000L*late,raw.readerAbiR31[t],raw.knowledgeScopeR31[t]));
        }
        return ReplayDatasetR27.of(rows);
    }
    @Test public void delayedAnchorsAndCommonInputsReopenAtTheirOriginalPositions(){
        var d=changes(1925,0,1225,-1,413);
        var path=new LagWordR24(LagWordR24.edge(0,1)).new Coordinates(d,d.size(),true);
        for(int i=0;i<d.size();i++)path.release(i);
        var expr=new MatrixExpressionR24(MatrixProgramR24Test.series(ASSIGN,10,40).kids[0]);
        for(int omit:new int[]{-1,0,1}){
            var stored=new MatrixInputsR24(W,expr.span);
            double[][] exact=new double[W][];
            for(int i=0;i<W;i++){
                int anchor=i/2+40;
                assertTrue(expr.read(path,anchor,omit));
                exact[i]=expr.values[expr.root].clone();
                stored.seal(i,anchor,exact[i]);
            }
            assertEquals(stored.owner[0],stored.owner[1]);
            assertTrue(stored.owner[W-1]<=-2);
            stored.seals[W-1][0]^=1;
            assertThrows(IllegalArgumentException.class,()->stored.offset(W-1,W+800,path,expr,omit));
            stored.seals[W-1][0]^=1;
            for(int i=0;i<W;i++){
                int k=(i*517)%W;
                int at=stored.offset(k,k+800,path,expr,omit);
                assertArrayEquals(exact[k],Arrays.copyOfRange(stored.data,at,at+N),0.);
                stored.release(k);
                assertThrows(IllegalArgumentException.class,()->stored.offset(k,k+800,path,expr,omit));
            }
            assertTrue(stored.reopened>900);
            assertEquals(stored.free.length,stored.count);
            stored.seal(0,40,exact[0]);
            var bad=exact[0].clone();bad[0]+=1.;
            assertThrows(IllegalArgumentException.class,()->stored.seal(1,40,bad));
            stored.clear();assertEquals(stored.free.length,stored.count);
        }
    }
    @Test public void stagedCausalReplayHandlesHundredsOfPendingRowsWithoutFreezingTheClock(){
        var d=staggered(1749,173);
        var rule=MatrixProgramR24Test.series(MEMORY,10,40);
        var run=new MatrixPolicyR24(rule,d,10,d.draws,d.size(),Cut.FULL,-1,new Audit());
        var out=new double[d.size()*K];Arrays.fill(out,Double.NaN);
        for(int t=0;t<d.size();t++)run.step(t,out);
        run.finish();
        assertTrue(run.inputs.reopened>500);assertTrue(run.a.trained>1000);
        assertTrue(run.a.late>500);assertEquals(0,run.a.expired+run.a.voided);
        var truncated=MatrixPolicyR24Test.run(MEMORY,d,899,Cut.FULL,new Audit());
        assertArrayEquals(truncated,Arrays.copyOf(out,899*K),0.);
        assertEquals(0,run.clock.path.permutation.length);
        System.out.println("PROBE SEALED SYNTHETIC tickets="+run.a.tickets+" reopens="+run.inputs.reopened
                +" updates="+run.a.trained+" delayed="+run.a.late+" bytes="+(8*run.inputs.data.length));
    }
    @Test public void compactLedgerMatchesDenseAtEveryPowerOfTwoAndAfterRewind(){
        var sparse=new RankDuelR24(10000,true);var dense=new RankDuelR24(10000);
        Random rng=new Random(521987);
        for(int trial:new int[]{10000,69,66,517,10000}){
            sparse.clear();dense.clear();
            for(int t=0;t<trial;t++){
                int v=rng.nextInt(11)>2?1:0;
                assertEquals(dense.pay(1,2,v,true),sparse.pay(1,2,v,true),0.);
                assertEquals(dense.score(false),sparse.score(false),0.);
                assertEquals(dense.last,sparse.last);
            }
        }
    }
    @Test public void promotionPreservesTheExactSequentialScoreAcrossByteAndShort(){
        var a=new MatrixContextR24.Probes();
        var flags=new byte[MatrixContextR24.FIELDS];
        int[][] counts=new int[2][K];int[] seen=new int[2];
        double expected=0.;
        for(int i=0;i<10000;i++){
            int side=i%3==2?1:0;flags[0]=side==0?(byte)-1:(byte)1;
            int y=i%5==0?1:2;
            double local=(.5+counts[side][y])/(.5*K+seen[side]);
            double overall=(.5+counts[0][y]+counts[1][y])/(.5*K+i);
            expected+=StrictMath.log(local/overall);
            a.update(flags,y,0);
            assertEquals(expected,a.credit[0],1.e-9);
            counts[side][y]++;seen[side]++;
        }
    }
}
