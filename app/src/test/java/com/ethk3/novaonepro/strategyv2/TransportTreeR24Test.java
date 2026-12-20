package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24Test.run;

/** No draw from these constructions is a source of real performance claims. */
public final class TransportTreeR24Test {
    private static ReplayDatasetR27 timeline(int[][] raw,int cut,int gap,boolean late){
        int n=raw.length;
        var d=CausalRowsR24Test.dataset(n,gap,-1,n);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<n;i++){
            long at=i<cut?d.causal.before(cut):d.causal.before(i+1);
            if(late){
                if(i==63)at=-1;
                if(i%107==45)at+=60000L*71;
                if(i%13==2)at+=60000L*3;
            }
            rows.add(new ReplayDatasetR27.Row(d.issues[i],d.ordinals[i],raw[i],
                    d.openTimeR31[i],at,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }

    @Test public void heapMatchesExhaustiveWindowReaderAndNoLateRowBlocksAnother(){
        int n=1411;
        var raw=ReplayDatasetR27.synthetic(n,875,null).draws;
        var d=timeline(raw,220,693,true);
        assertThrows(IllegalArgumentException.class,()->new ObservedBlocksR24(23,n));
        assertThrows(IllegalArgumentException.class,()->new ObservedBlocksR24(481,n));
        for(int depth:new int[]{24,60,480}){
            var filter=new ObservedBlocksR24(depth,n);
            var clock=new OrbitSpectrumR24.Clock(d);
            long[] cutoff=new long[n];int deliveries=0;
            var done=new HashSet<Integer>();
            for(int t=0;t<n;t++){
                if(clock.advance(t))filter.reset();
                boolean now=t-clock.first>=depth;
                if(now)for(int i=t-depth;i<t;i++)if(!clock.visible(i))now=false;
                assertEquals(now,filter.advance(clock));
                if(t-clock.first>depth){
                    long due=0;
                    for(int j=t-depth-1;j<t;j++)
                        due=Math.max(due,d.recordedDrawKnownByR341(j,Long.MAX_VALUE)?d.knownAtR31[j]:Long.MAX_VALUE);
                    cutoff[t-1]=due;
                }
                var expected=new ArrayList<Integer>();
                for(int j=clock.first+depth;j<t;j++)
                    if(!done.contains(j)&&cutoff[j]<=clock.before)expected.add(j);
                expected.sort(Comparator.<Integer>comparingLong(j->cutoff[j]).thenComparingInt(j->j));
                for(int j:expected){
                    int observed=filter.take(clock);
                    assertEquals(j,observed);
                    assertTrue(done.add(observed));
                    deliveries++;
                }
                assertEquals(-1,filter.take(clock));
            }
            assertTrue(deliveries>150);
            assertFalse(done.contains(63));
            assertFalse(done.contains(694));
            assertTrue(done.contains(1311));
        }
    }

    @Test public void exclusionEqualsIndependentCollisionEnumeration(){
        double[] q=new double[100],direct=new double[10],z=new double[10];
        int[] index={1,4,8,5,7,2,9,3,6,0};
        for(int i=0;i<K;i++){
            double s=0.;
            for(int j=0;j<K;j++)s+=q[i*K+j]=1+(i*19+j*3)%7;
            for(int j=0;j<K;j++)q[i*K+j]/=s;
        }
        TransportTreeR24.exclude(q,6,index,z);
        for(int d=0;d<K;d++){
            double p=q[60+index[d]];
            for(int j=0;j<K;j++)if(j!=6){
                double other=0.;
                for(int k=0;k<K;k++)if(k!=index[d])other+=q[j*K+k];
                p*=other;
            }
            direct[d]=StrictMath.log(p);
        }
        assertArrayEquals(direct,z,1e-12);
    }

    // The target digit is uniform up to renaming. A relation in the
    // product of the two preceding assignment matrices identifies which
    // input slot to use. The generating relation changes half way through.
    private static int[][] planted(int n,int flip){
        int[][] rows=ReplayDatasetR27.synthetic(n,606428,null).draws;
        Random rng=new Random(4797);
        for(int j=3;j<n;j++){
            int[] first=new int[K],second=new int[K],word=new int[K];
            for(int i=0;i<K;i++)for(int q=0;q<K;q++){
                if(rows[j-1][i]==rows[j-2][q])first[i]=q;
                if(rows[j-1][i]==rows[j-3][q])second[i]=q;
            }
            for(int i=0;i<K;i++)word[i]=second[first[i]];
            int context=first[word[0]];
            int y=rows[j-1][word[(context+(j<flip?2:7)+rng.nextInt(2))%K]];
            int i=0;
            while(rows[j][i]!=y)i++;
            rows[j][i]=rows[j][0];rows[j][0]=y;
        }
        return rows;
    }
    private static int[] study(ReplayDatasetR27 d,int first,int flip,double[] full){
        int[] hits=new int[4];
        int n=d.size();
        for(int i=first+1;i<n;i++){
            int triple=top(Arrays.copyOfRange(full,i*K,i*K+K));
            if(triple==0)continue;
            int k=i<first+201?0:i<flip?1:i<flip+251?2:3;
            if((triple&(1<<(d.draws[i][0]-1)))!=0)hits[k]++;
        }
        return hits;
    }
    @Test public void massDeliveryLearnsFromPriorStructureAndAdaptsAfterTheRuleChanges(){
        int n=2850,first=920,flip=1470;
        var d=timeline(planted(n,flip),first,-1,false);
        double[] a=new double[n*K],b=a.clone();
        Random rng=new Random(9277);
        for(int j=0;j<a.length;j++){a[j]=rng.nextGaussian();b[j]=rng.nextGaussian();}
        var learned=new Audit();
        var full=run(INNOVATION,d,a,b,d.draws,n,Cut.FULL,learned);
        var ablated=new Audit();
        double[] other=new double[K*n];
        Arrays.fill(other,Double.NaN);
        try(var aa=PolicyAstR27.ScopedScoresR31.legacy(a);var bb=PolicyAstR27.ScopedScoresR31.legacy(b)){
            InnovationTransportR24.run(ActionSetR24Test.model(INNOVATION),d,1,aa,bb,d.draws,n,
                    other,Cut.FULL,ablated,false);
        }
        var start=new Audit();
        var prefix=run(INNOVATION,d,a,b,d.draws,first+1,Cut.FULL,start);
        for(int j=0;j<first*K;j++)assertTrue(Double.isNaN(prefix[j]));
        assertArrayEquals(Arrays.copyOf(full,(first+1)*K),Arrays.copyOf(prefix,(first+1)*K),0.);
        assertEquals(first-24,start.treeLearned);
        assertEquals(first-24-8,start.treeBulk);
        assertEquals(0,start.learned);
        assertEquals(0,start.issued);
        assertEquals(0,ablated.treeLearned);
        assertEquals(n-1-24,learned.treeLearned);
        assertTrue(learned.treeGrown>100&&learned.treeDepth>=2&&learned.treePredicted>1500);
        assertTrue(learned.treePruned>0&&learned.treeCompared>0&&learned.treeChanged>0);
        var x=study(d,first,flip,full);var y=study(d,first,flip,other);
        String msg="SYNTHETIC_ONLY bulk-tree="+Arrays.toString(x)+" removed="+Arrays.toString(y)
                +" rows="+learned.treeLearned+" delayed="+learned.treeBulk+" depth="+learned.treeDepth
                +" grown="+learned.treeGrown+" recycled="+learned.treePruned
                +" saved="+learned.treeSaved+" lost="+learned.treeLost;
        System.out.println(msg);
        assertTrue(msg,x[0]>y[0]&&x[1]>y[1]&&x[3]>y[3]);
        assertTrue(msg,learned.treeSaved>learned.treeLost);
    }

    @Test public void bulkMustBeVisibleEvenIfTheTargetsHadAlreadyOpened(){
        int n=834,cut=435;
        int[][] labels=planted(n,720);
        var d=timeline(labels,cut,693,true);
        var a=new SwitchTreeR24Test.Fixture(n,119);
        for(int until:new int[]{cut-1,cut,cut+1,cut+3,cut+4,cut+9,n}){
            var known=labels.clone();
            for(int t=0;t<n;t++)if(!d.recordedDrawKnownByR341(t,d.causal.before(until-1)))known[t]=null;
            var z=new Audit();
            var plain=run(INNOVATION,d,a.a,a.b,labels,until,Cut.FULL,null);
            var guarded=run(INNOVATION,d,a.a,a.b,known,until,Cut.FULL,z);
            assertArrayEquals(plain,guarded,0.);
            // Every 24-row interval contains at least one 3-period
            // delay. Its exact first admissible decision is cut+3.
            if(until-1<cut+3)assertEquals(0,z.treeLearned);
            else assertTrue(z.treeLearned>0);
        }
    }
}
