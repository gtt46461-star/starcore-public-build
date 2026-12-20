package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.FactorRulesR24.*;

public final class FactorRulesR24Test {
    private static int[] shuffle(Random random){
        int[] v={0,1,2,3,4,5,6,7,8,9};
        for(int j=9;j>0;j--){
            int k=random.nextInt(j+1);int i=v[k];v[k]=v[j];v[j]=i;
        }
        return v;
    }
    static void context(double[][] x,int[] v){
        // The first five and last five have equal prior mass. A child
        // must learn a different two-versus-three split within the five.
        // All ten identities are randomly renamed at every issue.
        for(int j=0;j<K;j++){
            x[0][v[j]]=j<5?1:-1;
            x[4][v[j]]=j<2||j>=5?1:-1;
            x[7][v[j]]=j>=8||j<5?1:-1;
        }
    }
    @Test public void recursivelyLearnsDifferentConditionalTestsThenForgetsAfterReversal(){
        var forest=new FactorRulesR24(Variant.RAW);
        var ticket=new Ticket();var x=new double[DIM][K];var p=new double[K];
        var random=new Random(724003);double[] total=new double[2];int[] issued=new int[2];
        String[] structures=new String[2];int old=0;
        for(int i=0;i<1300;i++){
            int half=i/650;var ids=shuffle(random);
            context(x,ids);
            boolean made=forest.quote(ticket,i,x,p,false);
            if(i==0)assertFalse(made);
            if(i%650>=350&&made){
                int a=half==0?0:8;
                total[half]+=p[ids[a]]+p[ids[a+1]];issued[half]++;
                // Test identities on every held decision. A different
                // mechanism for the same partition is valid only if its
                // two high-mass identities really follow the renaming.
                for(int j=0;j<K;j++)assertEquals(j==a||j==a+1,p[ids[j]]>.25);
            }
            int y=(half==0?0:8)+random.nextInt(2);
            forest.settle(ticket,i+1,ids[y]);
            if(i==649){structures[0]=forest.structure();old=forest.removed;}
        }
        structures[1]=forest.structure();
        System.out.println("R24_CONTROLLED_RULES "+Arrays.toString(total)+" "+Arrays.toString(structures));
        assertEquals(3,forest.topDepth);
        for(int k=0;k<2;k++){assertEquals(300,issued[k]);assertTrue(total[k]>280.);}
        assertEquals("(0/5+(4/2+..).)",structures[0]);
        // The second law retains the seven-element 4/7 set common
        // to both regimes. Its intersection with 7/4 leaves four.
        // Reject the first two via 0/2-, selecting only the new pair.
        assertEquals("(4/7+(7/4+(0/2-..).).)",structures[1]);
        assertNotEquals(structures[0],structures[1]);
        assertTrue(forest.removed>old&&forest.shifts>0);
        assertEquals(1300,forest.observations);assertTrue(forest.recovered>900);
        assertTrue(forest.gain>0);forest.record();
    }
    @Test public void dormantFieldsDoNotInventAnOrderOrConvertAFlatRowToAChoice(){
        var tree=new FactorRulesR24(Variant.TREE);var t=new Ticket();
        var x=new double[DIM][K];var p=new double[K];
        for(int j=0;j<160;j++){
            assertFalse(tree.quote(t,j,x,p,false));
            assertEquals(0,t.baseMask);assertEquals(0,t.newMask);
            tree.settle(t,j+1,j%10);
        }
        assertEquals(0,tree.comparisons);assertEquals(".",tree.structure());
        assertEquals(0,tree.used);assertEquals(0,tree.generated);
        assertEquals(0.,tree.gain,0.);
        for(int d=0;d<K;d++)p[d]=(d+1)/55.;
        double[] before=p.clone();
        assertTrue(tree.quote(t,160,x,p,true));assertArrayEquals(before,p,0.);
        assertThrows(IllegalStateException.class,()->tree.quote(t,161,x,p,true));
        assertThrows(IllegalStateException.class,()->tree.settle(t,160,7));
        tree.settle(t,161,7);
        assertThrows(IllegalStateException.class,()->tree.settle(t,162,7));
    }
    @Test public void oldSnapshotsDoNotMutateAndReleasesCannotCrossAMarketReset(){
        var a=new FactorRulesR24(Variant.TREE);var b=new FactorRulesR24(Variant.TREE);
        var source=new double[DIM][K];double[] left=new double[K],right=new double[K];
        var p=new Ticket();var q=new Ticket();var random=new Random(5123);
        for(int i=0;i<300;i++){
            int[] v=shuffle(random);context(source,v);
            boolean va=a.quote(p,i,source,left,false),vb=b.quote(q,i,source,right,false);
            assertEquals(va,vb);assertArrayEquals(left,right,0.);
            a.settle(p,i+1,v[1]);
            for(var row:source)Arrays.fill(row,Double.NaN);
            Arrays.fill(right,Double.NaN);
            b.settle(q,i+1,v[1]);
            assertEquals(a.structure(),b.structure());
            for(var row:source)Arrays.fill(row,0.);
        }
        assertTrue(a.open>0&&a.used>0&&a.recovered>0);
        assertEquals(a.record(),b.record());
        int[] v=shuffle(random);context(source,v);a.quote(p,300,source,left,false);
        int count=a.observations,old=a.stale;
        a.reset();a.settle(p,302,v[1]);
        assertEquals(old+1,a.stale);assertEquals(count,a.observations);
        assertEquals(".",a.structure());assertEquals(a.generated,a.removed);
        assertFalse(a.quote(q,302,source,right,false));
        assertThrows(IllegalStateException.class,()->a.settle(q,431,2));
    }
    @Test public void arbitraryBranchBasisPreservesProbabilityAndOnlyTheRealizedPathLearns(){
        var model=new FactorRulesR24(Variant.TREE);
        var random=new Random(39);double[] p=new double[K];var x=new double[DIM][K];
        Ticket[] waiting=new Ticket[21];int[] answer=new int[21];int[] at=new int[21];
        Arrays.fill(at,-1);
        for(int i=0;i<waiting.length;i++)waiting[i]=new Ticket();
        for(int t=0;t<1500;t++){
            for(int j=0;j<at.length;j++)if(at[j]==t)model.settle(waiting[j],t,answer[j]);
            int slot=t%waiting.length;int[] v=shuffle(random);
            context(x,v);for(int d=0;d<K;d++)p[v[d]]=(d+1)/55.;
            assertTrue(model.quote(waiting[slot],t,x,p,true));
            assertEquals(1.,Arrays.stream(p).sum(),1.e-10);
            for(double value:p)assertTrue(value>0&&value<1);
            answer[slot]=v[t<600?0:9];at[slot]=t+1+random.nextInt(20);
        }
        assertTrue(model.comparisons>model.observations&&model.changed>0);
        assertTrue(model.changedSettled<=model.changed&&model.observations>=1480);
        assertTrue(model.corrected>model.damaged&&model.stale>0);
        assertEquals(model.generated-model.removed,model.open);model.record();
    }
}
