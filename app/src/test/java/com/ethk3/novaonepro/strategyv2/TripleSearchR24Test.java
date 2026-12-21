package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;

public final class TripleSearchR24Test {
    @Test public void completeMixedContrastIsBlindToLowerTermsAndUnequalCellCounts(){
        var table=new TripleContrastR24();
        for(int b=0;b<4;b++)for(int c=0;c<8;c++){
            int mult=1+b+7*c,n=24*mult;
            int k=mult*(9+2*(c&1)+(c&2)+(c&4)+3*((c&3)==3?1:0));
            table.support[b][c]=n;table.counts[b][c][0]=k;table.counts[b][c][1]=n-k;
        }
        var f=new TripleContrastR24.Fit();
        assertFalse(f.solve(table,0,false));assertArrayEquals(new double[K],f.delta[0],1.e-12);
        for(int b=0;b<4;b++)for(int c=0;c<8;c++){
            int n=table.support[b][c];int k=(Integer.bitCount(c)&1)==0?n/6:5*n/6;
            table.counts[b][c][0]=k;table.counts[b][c][1]=n-k;
        }
        f=new TripleContrastR24.Fit();
        assertTrue(f.solve(table,0,false));assertTrue(f.consistent());
        assertEquals(-1./3.,f.delta[0][0],1.e-12);
        table.support[3][6]=0;f=new TripleContrastR24.Fit();
        assertTrue(f.solve(table,0,false));assertFalse(f.consistent());
        table.support[1][2]=1;
        assertFalse(new TripleContrastR24.Fit().solve(table,0,false));
    }
    static TripleSearchR24 search(ReplayDatasetR27 d,int end,String law,Set<Long> blocked,long parent){
        var x=new TripleSearchR24(new TriplePanelR24(d,0,end),law,0,blocked);
        x.search(parent,0);return x;
    }
    @Test public void inductionFindsAHiddenOutputWithoutUsingTheConfirmationOrTail(){
        int stop=2200;
        var d=changes(3000,0,3000,-1,60);var first=search(d,stop,SLOT,Collections.emptySet(),0);
        var c=first.choice;
        assertNotNull(c);assertEquals(10,c.position);assertTrue(c.fit.consistent());
        assertEquals(c.n[3],c.available[2]);assertTrue(c.n[3]>600);
        assertTrue(first.induction.changed+" / "+first.induction.distinct+" / "+first.induction.contractions,
                first.induction.changed>0&&first.induction.distinct>5&&first.induction.contractions>0);
        var x=first.report();assertEquals(Boolean.TRUE,x.get("confirmed"));
        var other=changes(3000,0,first.panel.cuts[2],-1,60);
        var inverse=search(other,stop,SLOT,Collections.emptySet(),0);
        assertNotNull(inverse.choice);
        assertEquals(c.position,inverse.choice.position);assertEquals(c.program,inverse.choice.program);
        assertEquals(c.merit,inverse.choice.merit,0.);
        assertFalse(inverse.choice.fit.consistent());
        assertEquals(digest(first.induction.record()),digest(inverse.induction.record()));
        var future=search(changes(3000,0,stop,-1,60),stop,SLOT,Collections.emptySet(),0);
        assertEquals(digest(x),digest(future.report()));
        var edited=search(d,stop,SLOT,Collections.singleton(c.program),c.program);
        assertTrue(edited.seen>0);
        if(edited.choice!=null)assertNotEquals(topology(c.program),topology(edited.choice.program));
        System.out.println("PROBE SYNTHETIC_FORMATION "+c.position+" "+c.operation+" "+
                first.induction.distinct+" "+first.induction.changed+" "+Arrays.toString(c.fit.gain));
    }
    @Test public void unavailableAtIssueTransitionsCannotQualifyAsAnInteraction(){
        int n=3000,stop=2200;
        var original=changes(n,0,n,-1,11);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<n;i++){
            long at=original.openTimeR31[i];
            rows.add(new ReplayDatasetR27.Row(original.issues[i],original.ordinals[i],original.draws[i].clone(),at,
                    at+2*60000L+500,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        var a=search(ReplayDatasetR27.of(rows),stop,SLOT,Collections.emptySet(),0);
        assertNotNull(a.choice);
        assertTrue(a.choice.n[2]>600);assertEquals(0,a.choice.n[3]);
        assertArrayEquals(new int[3],a.choice.available);
        assertFalse(a.choice.fit.consistent());
    }
    @Test public void stageOneRebuildsFromDataAndLagRescalingCannotCreateASecondFamily(){
        long r=code(),q=compose(atom(0,index(0,1,2),0,5),atom(0,index(3,4,5),0,5),atom(0,index(6,7,8),0,5));
        assertNotEquals(r,q);assertEquals(topology(r),topology(q));
        var x=search(changes(1700,0,1700,-1,10),1230,TURN,Collections.singleton(q),0);
        var y=search(changes(1700,0,1700,-1,87),1230,TURN,Collections.singleton(q),0);
        assertTrue(x.seen>0&&y.seen>0);
        assertNotEquals(digest(x.induction.steps),digest(y.induction.steps));
        assertNotEquals(digest(Arrays.asList(x.induction.flow)),digest(Arrays.asList(y.induction.flow)));
        assertTrue(x.induction.balanced>120);
    }
    /** The hidden third source overlaps the second one. The observation
     * chart for this test is independent of every search initialization.
     * The initial dictionary contains elementary probes, never the answer. */
    static ReplayDatasetR27 overlap(int n,int seed){
        var meta=CausalRowsR24Test.dataset(n,-1,-1,n);
        var rng=new Random(seed);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        int[][] data=new int[n][K];
        int[][] sites={{0,1,2},{3,4,5},{5,7,9}};
        for(int i=0;i<n;i++){
            int[] row=data[i];
            for(int j=0;j<K;j++)row[j]=j+1;
            for(int j=K-1;j>0;j--)LagPolicyR24Test.swap(row,j,rng.nextInt(j+1));
            if(i>=2){
                int z=0;
                for(int[] s:sites)for(int b=0;b<3;b++)for(int a=b+1;a<3;a++){
                    int x=find(data[i-2],data[i-1][s[a]]),y=find(data[i-2],data[i-1][s[b]]);
                    if(x<y)z^=1;
                }
                int ref=data[i-1][z*6+rng.nextInt(3)];
                LagPolicyR24Test.swap(row,6,find(row,ref));
            }
            long at=meta.openTimeR31[i];
            rows.add(new ReplayDatasetR27.Row(meta.issues[i],meta.ordinals[i],row.clone(),at,
                    at+500L,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    @Test public void interactingOverlappingSourcesRequireAConstructiveEdit(){
        long hidden=compose(atom(0,index(0,1,2),0,1),atom(0,index(3,4,5),0,1),atom(0,index(5,7,9),0,1));
        var a=search(overlap(4800,61),3900,SLOT,Collections.emptySet(),0);
        for(Object row:a.induction.steps){
            var steps=(List<?>)((List<?>)row).get(1);
            assertNotEquals(Long.toString(hidden),steps.get(0));
        }
        assertNotNull(a.choice);
        var c=a.choice;
        System.out.println("PROBE SYNTHETIC_OVERLAP "+c.operation+" "+c.position+" "+
                topology(c.program)+" "+Arrays.toString(c.fit.gain));
        assertEquals(hidden,c.program);
        assertTrue(c.operation.endsWith("_CONTRACTION"));
        assertEquals(7,c.position);assertTrue(c.fit.consistent());
    }
}
