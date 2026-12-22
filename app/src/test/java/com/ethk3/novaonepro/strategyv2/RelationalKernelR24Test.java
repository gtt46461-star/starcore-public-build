package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24Test.*;
import static com.ethk3.novaonepro.strategyv2.MatrixWarmR24Test.*;

/** Algebraic and synthetic tests only. No endpoints or real-history credit. */
public class RelationalKernelR24Test {
    static final int P=RelationalKernelR24.FEATURES;
    static int triple(double[] x,int t){
        return Double.isFinite(x[K*t])?top(Arrays.copyOfRange(x,K*t,K*t+K)):0;
    }
    // Quadratic oracle: explicitly compare the query with each stored issue,
    // including zeros in both halves, using no production sufficient statistics.
    @Test public void signedSumsAgreeWithExplicitGramKernelAndReplicatedDirectionsOnly(){
        var rng=new Random(2209);
        int[] y=new int[200];
        byte[][] z=new byte[200][P];
        var v=new RelationalKernelR24.Interval();
        for(int t=0;t<200;t++){
            y[t]=rng.nextInt(K);
            for(int j=0;j<P;j++)z[t][j]=(byte)(rng.nextInt(3)-1);
            var half=t<100?v.older:v.recent;half.put(z[t],0,y[t],1);
        }
        double[][] cov=new double[2][K];double[] w=new double[P];
        double sum=0.;
        for(int j=0;j<P;j++){
            for(int h=0;h<2;h++){
                Arrays.fill(cov[h],0.);
                int n=0;
                for(int i=h*100;i<(h+1)*100;i++)n+=z[i][j];
                for(int i=h*100;i<(h+1)*100;i++)cov[h][y[i]]+=100*z[i][j]-n;
            }
            double prod=0.;for(int k=0;k<K;k++)prod+=cov[0][k]*cov[1][k];
            if(prod>0)sum+=w[j]=prod*prod;
        }
        assertTrue(sum>0.);
        for(int q=0;q<30;q++){
            double[] raw=new double[K];Arrays.fill(raw,.5);
            double total=.5*K;
            for(int t=0;t<200;t++){
                double inner=0.;
                for(int j=0;j<P;j++)inner+=z[t][j]*z[q][j]*w[j];
                double k=1.+inner/sum;assertTrue(k>=0&&k<=2.);
                raw[y[t]]+=k;total+=k;
            }
            for(int j=0;j<K;j++)raw[j]/=total;
            double[] out=new double[K];v.predict(z[q],out,0,false);
            assertArrayEquals(raw,out,2.e-14);
        }
        v.clear();
        for(int t=0;t<40;t++){
            byte[] x=new byte[P];x[19]=(byte)(t%2==0?1:-1);
            v.older.put(x,0,t%2,1);v.recent.put(x,0,1-t%2,1);
        }
        byte[] query=new byte[P];query[19]=1;double[] p=new double[K];
        v.predict(query,p,0,false);
        assertEquals(0,v.terms);assertEquals(p[0],p[1],0.);
    }

    @Test public void delayedRowsBelongToTheirOriginEvenAfterBothRingsWrap(){
        var r=new Random(14104);
        int n=8360;var m=new RelationalKernelR24(Cut.FULL,null);
        byte[][] x=new byte[n][P];int[] revealed=new int[n];
        for(int t=0;t<n;t++){
            m.advance(t);
            revealed[t]=t+1+r.nextInt(WAIT);
            for(int j=0;j<P;j++)x[t][j]=(byte)(r.nextInt(3)-1);
            for(int i=Math.max(0,t-WAIT);i<t;i++)if(revealed[i]==t)m.store(i,t,x[i],i%K);
            if(t%597!=0&&t!=n-1)continue;
            for(int h=0;h<m.window.length;h++){
                int w=RelationalKernelR24.width(h);
                var interval=m.window[h];
                for(int s=0;s<2;s++){
                    int from=t-w+s*w/2;
                    var half=s==0?interval.older:interval.recent;
                    int[] counts=new int[K],signed=new int[P*K];
                    for(int i=Math.max(0,from);i<from+w/2;i++)if(revealed[i]<=t){
                        counts[i%K]++;
                        for(int j=0;j<P;j++)signed[j*K+i%K]+=x[i][j];
                    }
                    assertArrayEquals(counts,half.outcomes);
                    assertArrayEquals(signed,half.signed);
                }
            }
        }
        m.advance(n);m.store(n-1,n,x[n-1],0);
        assertThrows(IllegalStateException.class,()->m.store(n-1,n,x[n-1],0));
    }

    static int[] score(double[] out,ReplayDatasetR27 d,int from,int to){
        int acted=0,hits=0;
        for(int t=from;t<to;t++){
            int mask=triple(out,t);
            if(mask==0)continue;
            acted++;
            if((mask&(1<<(d.draws[t][0]-1)))!=0)hits++;
        }
        return new int[]{hits,acted};
    }

    @Test public void jointOrderCanRevealAnEffectEachComponentAloneCancels(){
        // Prespecify two independent order directions before generating
        // each label. Neither direction alone identifies the response.
        int n=1250,flip=749;
        var rng=new Random(35944);
        int[] a=new int[n],b=new int[n];
        int[][] draws=new int[n][K];
        for(int i=0;i<K;i++)draws[0][i]=i+1;
        for(int t=1;t<n;t++){
            a[t]=rng.nextBoolean()?1:-1;b[t]=rng.nextBoolean()?1:-1;
            boolean same=(a[t]==b[t])^(t>=flip);
            int slot=(same?0:5)+rng.nextInt(3);
            System.arraycopy(draws[t-1],0,draws[t],0,K);
            LagPolicyR24Test.swap(draws[t],0,slot);
            for(int i=K-1;i>1;i--)LagPolicyR24Test.swap(draws[t],i,1+rng.nextInt(i));
        }
        var d=StateMatchR24Test.data(n,0,false,-1,-1).withDraws(draws);
        var root=model(RELATION);
        var clock=new OrbitSpectrumR24.Clock(d);
        var move=new OrbitSpectrumR24.Frame();int[] path=new int[K];
        double[] left=new double[K*n],right=new double[K*n];
        for(int t=0;t<n;t++){
            clock.advance(t);
            if(!move.read(clock,address(root,2),address(root,3)))continue;
            assertEquals(t-1,clock.source);
            move.apply(address(root,3),path);
            for(int j=0;j<K;j++){
                int digit=draws[clock.source][j]-1;
                left[t*K+digit]=a[t]*(j-4.5);
                right[t*K+digit]=b[t]*(path[j]-4.5);
            }
        }
        var audit=new Audit();
        var learned=run(RELATION,d,left,right,d.draws,n,Cut.FULL,audit);
        var pools=run(RELATION,d,left,right,d.draws,n,Cut.CLASS_ONLY,null);
        var reduced=run(RELATION,d,left,right,d.draws,n,Cut.QUADRATIC,null);
        assertTrue(audit.kernel.conditional>900&&audit.kernel.principal[2]>700&&audit.kernel.switches>0);
        assertTrue(audit.kernel.loss<audit.kernel.reference);
        for(int start:new int[]{300,flip+150}){
            int[] full=score(learned,d,start,start+300);
            int[] base=score(pools,d,start,start+300),noJoint=score(reduced,d,start,start+300);
            System.out.println("PROBE SYNTHETIC_RELATION_ONLY from="+start+" n=300 full="+Arrays.toString(full)
                    +" pooled="+Arrays.toString(base)+" withoutProduct="+Arrays.toString(noJoint));
            assertTrue(full[1]>280&&full[0]>=full[1]*.8);
            assertTrue(full[0]>base[0]+60&&full[0]>noJoint[0]+60);
        }
        var renamed=new int[n][K];
        double[] x=new double[K*n],z=new double[K*n];
        for(int t=0;t<n;t++)for(int j=0;j<K;j++){
            int k=(j+3)%K;
            renamed[t][j]=1+(draws[t][j]+2)%K;
            x[t*K+k]=left[t*K+j];z[t*K+k]=right[t*K+j];
        }
        var other=d.withDraws(renamed);
        var rerun=run(RELATION,other,x,z,other.draws,n,Cut.FULL,null);
        for(int t=0;t<n;t++)for(int j=0;j<K;j++)
            assertEquals(learned[t*K+j],rerun[t*K+(j+3)%K],1.e-12);
    }
    @Test public void unavailableLabelsGapsAndLateReceiptsCannotEnterEarlierDecision(){
        int n=949;var d=ReceiptMatrixR24Test.mixed(n,451,-1,209);
        var f=new SwitchTreeR24Test.Fixture(n,493);
        Arrays.fill(f.b,1710,1800,Double.NaN);
        var audit=new Audit();var full=run(RELATION,d,f.a,f.b,d.draws,n,Cut.FULL,audit);
        assertTrue(audit.late>0&&audit.expired>0&&audit.resets>0);
        for(int end:new int[]{121,248,451,650,n}){
            var labels=d.draws.clone();
            for(int i=0;i<n;i++)if(i>=end-1||!d.recordedDrawKnownByR341(i,d.causal.before(end-1)))labels[i]=null;
            var early=run(RELATION,d,f.a,f.b,labels,end,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(full,K*end),Arrays.copyOf(early,K*end),0.);
            for(int i=end*K;i<n*K;i++)assertTrue(Double.isNaN(early[i]));
        }
        var frozen=new Audit();
        var empty=run(RELATION,d,f.a,f.b,new int[n][],n,Cut.FROZEN,frozen);
        assertEquals(0,frozen.learned);assertEquals(0,frozen.issued);
        for(double value:empty)assertTrue(Double.isNaN(value));
        // Only corrupt a label actually forecast and revealed on the next tick.
        int example=-1;
        for(int t=1;t<450;t++)if(triple(full,t)!=0&&d.recordedDrawKnownByR341(t,d.causal.before(t+1))){
            example=t;break;
        }
        assertTrue(example>0);
        var invalid=d.draws.clone();invalid[example]=new int[10];
        assertThrows(IllegalStateException.class,()->run(RELATION,d,f.a,f.b,invalid,n,Cut.FULL,null));
    }
    @Test public void bothParentStreamsResumeWithTheSamePredrawWindowsAcrossEviction(){
        int n=RuntimeR27.DATASET_ROWS;
        var p=MatrixWarmR24Test.transport(RELATION);
        for(int variant=0;variant<3;variant++){
            // Two deterministic displacements leave eight indistinguishable
            // candidates for seat three. Neither path can break that tie.
            boolean tied=variant==0;
            var rows=tied?StateMatchR24Test.data(n+1,12,false,-1,-1)
                    :TriplePolicyR24Test.changes(n+1,0,n/2,-1,6789);
            int drop=variant==2?n-10:-1;
            var d=subset(rows,0,n,drop,-1);var e=subset(rows,1,n+1,drop,-1);
            try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
                owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
                assertEquals(n-1,owner.stage(Long.MAX_VALUE,()->false));
                owner.bind(e,after,"abi|1");
                var cold=new ForecastWindowR24.Capture();var warm=new ForecastWindowR24.Capture();
                var a=ReplayEvaluatorR27.predictNext(p,after,1.,null,cold);
                var b=ReplayEvaluatorR27.predictNext(p,after,1.,owner,warm);
                assertArrayEquals(a,b,0.);
                assertEquals(n-1,stat(owner,"consumedRows"));
                if(tied){
                    assertFalse(Double.isFinite(a[0]));assertNull(warm.frame);assertNull(cold.frame);continue;
                }
                if(!Double.isFinite(a[0])&&drop>=0){assertNull(warm.frame);assertNull(cold.frame);continue;}
                assertTrue(Double.isFinite(a[0]));
                assertNotNull(cold.frame);assertNotNull(warm.frame);
                assertEquals(JsonR27.write(cold.frame.facts()),JsonR27.write(warm.frame.facts()));
                var doc=warm.frame.facts();long target=warm.frame.target;
                String note=ForecastWindowR24.describe(JsonR27.parse(JsonR27.write(doc)),target,"TEST");
                assertTrue(note.contains("双段位置关系核")&&note.contains("1000期"));
                var original=doc.get(5);
                doc.set(5,Arrays.asList(1000,7,1.,1,1));
                assertThrows(RuntimeException.class,()->ForecastWindowR24.describe(doc,target,"TEST"));
                doc.set(5,original);
                assertEquals(note,ForecastWindowR24.describe(doc,target,"TEST"));
            }
        }
    }
}
