package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.K;
import static com.ethk3.novaonepro.strategyv2.OrbitMemoryR24.*;
import static com.ethk3.novaonepro.strategyv2.OrbitMemoryR24Test.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeMemoryR24.CELLS;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.*;

/** Recovery, symmetry, adversarial ordering and exact comparisons only. */
public class CycleLawR24Test {
    private static Receipt ticket(int[] word,int t){
        Receipt r=new Receipt();r.row=t;
        System.arraycopy(word,0,r.context,0,K);
        return r;
    }
    static double[] current(Receipt r){
        return Arrays.copyOfRange(r.exact.vectors,2*CELLS,2*CELLS+WIDTH);
    }
    private static int[] circle(int... sizes){
        int[] c=new int[K];int index=0;
        for(int m:sizes){
            for(int i=0;i<m;i++)c[index+i]=index+(i+1)%m;
            index+=m;
        }
        assertEquals(K,index);return c;
    }
    private static int[] conjugate(int[] labels,int[] map){
        int[] result=new int[K];
        for(int i=0;i<K;i++)result[labels[i]]=labels[map[i]];
        return result;
    }
    private static void partitions(CycleLawR24 m,int[] lengths,int n,int left){
        if(left==0){
            var c=circle(Arrays.copyOf(lengths,n));var s=m.identify(c);
            assertEquals(100,Arrays.stream(s.area).sum());
            assertTrue(s.area.length<=CycleLawR24.CLASSES);
            return;
        }
        for(int k=n==0?1:lengths[n-1];k<=left;k++){
            lengths[n]=k;
            partitions(m,lengths,n+1,left-k);
        }
    }
    @Test public void everyPartitionIsDistinctAndRepeatedLengthsAgreeWithGroupEnumeration(){
        var log=new CycleLawR24.Log();var m=new CycleLawR24(true,log);
        partitions(m,new int[K],0,K);
        assertEquals(42,m.classes());assertEquals(42,log.patterns);
        int[] c=circle(3,3,4),y=perm(new Random(433));
        int[][] expected=new int[K][K];int n=0;
        // Centralizer (Z3 wr S2) x Z4 permutes the two three-cycles,
        // their origins, and the origin of the disjoint four-cycle.
        for(int swap=0;swap<=1;swap++)for(int i=0;i<3;i++)for(int j=0;j<3;j++)for(int k=0;k<4;k++){
            int[] q=new int[K];
            for(int a=0;a<3;a++){
                q[a]=3*swap+(a+i)%3;
                q[3+a]=3*(1-swap)+(a+j)%3;
            }
            for(int a=0;a<4;a++)q[6+a]=6+(a+k)%4;
            assertArrayEquals(c,conjugate(q,c));
            int[] obs=conjugate(q,y);
            for(int a=0;a<K;a++)expected[a][obs[a]]++;
            n++;
        }
        assertEquals(72,n);
        var x=ticket(c,0);m.predict(x,2);m.learn(x,y);
        x=ticket(c,1);m.predict(x,2);double[] v=current(x);
        validAssignment(v);
        for(int r=0;r<K;r++)for(int k=0;k<K;k++)assertEquals((1.+(double)expected[r][k]/n)/11,v[r*K+k],1e-13);
        var invalid=c.clone();invalid[0]=invalid[2];
        assertThrows(IllegalArgumentException.class,()->m.identify(invalid));
        assertEquals(42,m.classes());
    }
    @Test public void localTransitionAdaptsAfterAnUnalignedChangeWithoutAnyNewNumberIdentities(){
        int[] word=circle(3,7);var log=new CycleLawR24.Log();
        var model=new CycleLawR24(true,log);var fixed=new CycleLawR24(false,null);
        var rng=new Random(51761);
        double local=0,base=0;
        // Exactly three coordinates change. The seven-cycle continues
        // in the original direction. Relabellings change on every draw.
        final int pivot=347;
        for(int t=0;t<800;t++){
            int[] q=perm(rng);int[] y=word.clone();
            if(t>=pivot)for(int k=0;k<3;k++)y[k]=word[word[k]];
            int[] truth=conjugate(q,y);
            var x=ticket(conjugate(q,word),t);var b=ticket(x.context,t);
            model.predict(x,q[0]);fixed.predict(b,q[0]);
            var a=current(x);validAssignment(a);
            if(t>=pivot&&t<pivot+72){
                int j=q[0]*K+truth[q[0]];
                local-=StrictMath.log(a[j]);base-=StrictMath.log(current(b)[j]);
            }
            x.exact.available=t>0;
            model.learn(x,truth);fixed.learn(b,truth);
            assertArrayEquals(a,current(x),0);
        }
        assertEquals(799,log.scored);
        assertTrue("local "+local+" static "+base,local+.5*72<base);
        assertTrue(log.supported>0&&log.last>pivot);
        assertTrue(log.mixLoss<log.staticLoss);
        assertEquals(1,log.patterns);assertEquals(799,log.matched);
        assertTrue(log.effective<log.history);
    }

    @Test public void slowArrivalsCannotRedateACutAndUpdatesStayDoublyStochastic(){
        var observed=new CycleLawR24.Log();var m=new CycleLawR24(true,observed);
        Random rng=new Random(947);int[] word=circle(10);
        var late=ticket(word,0);m.predict(late,4);
        for(int i=1;i<10000;i++){
            var x=ticket(word,i);m.predict(x,4);x.exact.available=true;
            validAssignment(current(x));
            m.learn(x,perm(rng));
            if(i==81){
                m.learn(late,word);assertEquals(1,observed.stale);
                var s=m.identify(word);assertEquals(82,s.seen);assertEquals(81,s.usable);
            }
        }
        assertEquals(9999,observed.local);
        assertEquals(9999,observed.scored);assertEquals(10000,observed.opened);
        assertEquals(10000,m.identify(word).seen);
        assertTrue(Double.isFinite(observed.mixLoss)&&observed.contrasts>10000);
        assertTrue(observed.mixLoss/observed.scored<StrictMath.log(K)+.01);
    }
    @Test public void deferredGradientUsesOnlyTheOriginalAssignmentAndJacobian(){
        Random rng=new Random(139);
        for(boolean moving:new boolean[]{false,true})
            for(Cut cut:Arrays.asList(Cut.FULL,Cut.NO_KERNEL,Cut.ORDER_TWO,Cut.STATIC_TIME,Cut.RECENT)){
                var eager=new Law();var lazy=new Law();
                for(int i=0;i<1000;i++){
                    var x=open(i,rng,moving);var y=perm(rng);
                    eager.bank.add(x,y,null);lazy.bank.add(x,y,null);
                }
                for(int i=0;i<DIM;i++)eager.theta[i]=lazy.theta[i]=.025*(i-4);
                var a=open(1000,rng,moving);var b=open(1000,rng,moving);
                System.arraycopy(a.context,0,b.context,0,K);System.arraycopy(a.toReal,0,b.toReal,0,K);
                eager.predict(a,cut,null);
                lazy.predict(b,cut,null,4);
                assertFalse(a.deferred);assertTrue(b.deferred);
                assertArrayEquals(a.p,b.p,0);
                var saved=b.issuedMap.clone();var jac=b.gradient.clone();
                for(int i=1001;i<1111;i++){
                    var x=open(i,rng,moving);var y=perm(rng);
                    eager.bank.add(x,y,null);lazy.bank.add(x,y,null);
                }
                var actual=perm(rng);
                eager.learn(a,actual,4,1111,cut,null);lazy.learn(b,actual,4,1111,cut,null);
                assertArrayEquals(eager.theta,lazy.theta,1.e-12);
                assertArrayEquals(eager.square,lazy.square,1.e-12);
                assertArrayEquals(saved,b.issuedMap);assertArrayEquals(jac,b.gradient,0);
            }
    }

    @Test public void changingUnknownFutureAssignmentsDoesNotAlterAnyEarlierPrediction(){
        var d=ReceiptMatrixR24Test.mixed(1776,930,-1,621);
        var later=ReceiptMatrixR24Test.mixed(1776,930,1512,621);
        for(String kind:Arrays.asList(MOMENTS,MOVING)){
            var log=new Audit();
            var a=run(d,kind,Cut.FULL,log);
            var b=run(later,kind,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(a,15130),Arrays.copyOf(b,15130),0);
            assertTrue(log.exact.orbits.matched>0&&log.exact.orbits.contrasts>0);
            assertEquals(log.opened,log.exact.orbits.opened);
            assertEquals(log.received,log.exact.orbits.local+log.exact.orbits.stale);
            assertEquals(log.settled,log.exact.orbits.scored);
            var control=run(d,kind,Cut.NO_ORBITS,null);assertFalse(Arrays.equals(a,control));
        }
    }

    @Test public void heldComparisonsCanOnlyShareTheExactIssuedDensity(){
        var d=ReceiptMatrixR24Test.mixed(1431,824,-1,151);
        var e=ReceiptMatrixR24Test.mixed(1431,824,908,151);
        int n=d.size(),position=4;
        var in=branch(MOMENTS);
        var a=new double[n*K];var b=new double[n*K];
        var tape=new CycleLawR24.Tape(in,d,position,n);
        assertThrows(IllegalArgumentException.class,
                ()->fill(in,d,position,d.draws,n,a,Cut.ORDER_TWO,null,tape));
        for(var cut:Arrays.asList(Cut.NO_KERNEL,Cut.ORDER_TWO,Cut.NO_FEEDBACK,Cut.TARGET_ONLY,Cut.FULL,Cut.NO_FRAME)){
            var p=cut==Cut.NO_FRAME||cut==Cut.FULL?branch(MOVING):in;
            fill(p,d,position,d.draws,n,a,cut,null,tape);
            fill(p,d,position,d.draws,n,b,cut,null);
            assertArrayEquals(cut.toString(),b,a,0);
        }
        assertThrows(IllegalArgumentException.class,
                ()->fill(in,d,position,d.draws,n,a,Cut.NO_DELAY,null,tape));
        assertThrows(IllegalArgumentException.class,
                ()->fill(in,d,position,e.draws,n,a,Cut.ORDER_TWO,null,tape));
        assertThrows(IllegalArgumentException.class,
                ()->fill(in,e,position,e.draws,n,a,Cut.ORDER_TWO,null,tape));
        assertThrows(IllegalArgumentException.class,
                ()->fill(in,d,position-1,d.draws,n,a,Cut.ORDER_TWO,null,tape));
        assertThrows(IllegalArgumentException.class,
                ()->fill(in,d,position,d.draws,n-1,a,Cut.ORDER_TWO,null,tape));
        var wrong=PolicyAstR27.leaf(MOMENTS,pair(1,5),25);
        assertThrows(IllegalArgumentException.class,
                ()->fill(wrong,d,position,d.draws,n,a,Cut.ORDER_TWO,null,tape));
    }
}
