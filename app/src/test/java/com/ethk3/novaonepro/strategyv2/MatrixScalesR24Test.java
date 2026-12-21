package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24Test.run;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.changes;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24Test.oracle;

public final class MatrixScalesR24Test {
    @Test public void allFourScalesChangeThePredictionOnlyAfterEnoughObservations(){
        var d=changes(1340,0,651,-1,354);
        var a=new Audit();
        var full=run(DEEP,d,d.size(),Cut.FULL,a);
        var w=a.windows;
        assertEquals(d.size()-1,w.latest);assertEquals(w.latest,w.continuous);
        assertEquals(a.issued,w.issued);assertEquals(w.issued-1,w.settled);
        double total=w.baseShare;
        for(int j=0;j<MARKS.length;j++)total+=w.weight[j];
        assertEquals(1.,total,1.e-11);
        int j=0;
        for(Cut drop:new Cut[]{Cut.NO_SHORT,Cut.NO_MIDDLE,Cut.NO_LONG,Cut.NO_EXTENDED}){
            var without=new Audit();
            var altered=run(DEEP,d,d.size(),drop,without);
            int first=MARKS[j];
            assertArrayEquals(Arrays.copyOf(full,first*K),Arrays.copyOf(altered,first*K),0.);
            int diff=0;
            for(int t=first+1;t<d.size();t++)if(Math.abs(full[t*K]-altered[t*K])>1.e-10)diff++;
            System.out.println("PROBE MATRIX_WINDOW "+first+" exposures="+w.seen[j]+
                    " paid="+w.trained[j]+" changedForecasts="+diff);
            assertTrue(drop.name(),diff>200);
            assertEquals(0,without.windows.seen[j]);
            assertTrue(w.trained[j]>250);assertEquals(w.trained[j]+1,w.seen[j]);j++;
        }
        assertEquals(0,w.seen[4]);
        assertArrayEquals(Arrays.copyOf(full,728*K),run(DEEP,d,728,Cut.FULL,null),0.);
        assertTrue(w.swaps>0);assertEquals(w.hits,w.referenceHits+w.recovered-w.harmed);
        var no=new Audit();run(DEEP,d,d.size(),Cut.NO_WINDOWS,no);
        assertEquals(0,no.windows.issued);
    }
    @Test public void everyProjectedAndContractedCellMatchesIndependentWindowMath(){
        var d=changes(1176,0,640,-1,374);
        var path=new LagWordR24(LagWordR24.edge(0,1)).new Coordinates(d,d.size());
        for(int t=0;t<d.size();t++)path.release(t);
        var model=new MatrixExpressionR24(MatrixProgramR24Test.series(DEEP,10,40).kids[0]);
        double[] base=new double[K];Arrays.fill(base,.1);
        int target=7;
        for(int w:new int[]{10,100,360,1000}){
            var s=new Scale(w,target);
            for(int t:new int[]{1110,1111,1112,1156,1061}){
                assertTrue(model.read(path,t,-1));var expr=model.values[model.root];
                s.prepare(s.issue,path,t,expr,base,0);
                double n=w-1.,m=w-2.;
                double[] scale={Math.sqrt(n),Math.sqrt(n*(n*n-1.)/3.),m*Math.sqrt(m),Math.sqrt(2.*m)};
                for(int q=0;q<4;q++){
                    var matrix=oracle(d,ROLLING.get(q),t+1-w,t);
                    if(q==0)for(int a=0;a<N;a++)matrix[a]-=n/K;
                    for(int k=0;k<K;k++){
                        double plain=matrix[target*K+k]/scale[q],sum=0.;
                        for(int i=0;i<K;i++)sum+=expr[target*K+i]*matrix[i*K+k]/scale[q];
                        assertEquals(plain/(1.+Math.abs(plain)),s.issue.x[D*k+q],1.e-12);
                        assertEquals(sum/(1.+Math.abs(sum)),s.issue.x[D*k+q+4],1.e-12);
                    }
                }
            }
        }
    }
    @Test public void noVoteForImportsOrForAWindowWithAnUndisclosedInterior(){
        var d=changes(1480,1160,830,-1,283);
        var a=new Audit();run(MEMORY,d,1161,Cut.FULL,a);
        var w=a.windows;
        assertEquals(0,w.settled);assertEquals(1,w.issued);
        assertEquals(1120,a.backfill);assertEquals(SplitR27.of(d,null).trainTo-40,a.afterCut);
        assertEquals(0,a.closed+a.paired+a.trained);
        assertEquals(160,w.historical[3]);assertEquals(0,w.trained[3]);
        var delayed=LagPolicyR24Test.changed(changes(1530,0,800,-1,726),1530,773,530);
        var b=new Audit();run(DEEP,delayed,1304,Cut.FULL,b);
        assertEquals(0,b.windows.seen[3]);
        assertTrue(b.windows.seen[2]>b.windows.seen[3]);
        var c=new Audit();run(DEEP,delayed,1410,Cut.FULL,c);
        assertTrue(c.windows.seen[3]>0);assertEquals(1,c.late);
    }
}
