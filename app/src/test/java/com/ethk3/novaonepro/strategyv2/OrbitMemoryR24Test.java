package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.*;
import static com.ethk3.novaonepro.strategyv2.OrbitMemoryR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.K;

public class OrbitMemoryR24Test {
    static Node branch(String mechanism){return leaf(mechanism,pair(1,2),25);}
    static int[] perm(Random seed){
        int[] p=DrawAlgebraR24.identity();
        for(int i=K-1;i>0;i--){
            int j=seed.nextInt(i+1);int v=p[i];p[i]=p[j];p[j]=v;
        }
        return p;
    }
    static Receipt open(int t,Random rng,boolean transport){
        Receipt r=new Receipt();
        System.arraycopy(perm(rng),0,r.context,0,K);r.row=t;r.framed=transport;
        if(transport)invert(r.context,r.toReal);
        else for(int j=0;j<K;j++)r.toReal[j]=j;
        return r;
    }
    static void validAssignment(double[] v){
        for(int i=0;i<K;i++){
            double row=0,col=0;
            for(int j=0;j<K;j++){
                assertTrue(v[i*K+j]>0);
                row+=v[i*K+j];col+=v[j*K+i];
            }
            assertEquals(1,row,1.e-12);assertEquals(1,col,1.e-12);
        }
    }
    @Test public void gradientsAreOfTheIssuedAssignmentAndCannotChangeOnReopen(){
        for(boolean twist:new boolean[]{false,true}){
            var rng=new Random(939);
            var law=new Law();
            for(int i=0;i<1800;i++){
                var x=open(i,rng,twist);law.bank.add(x,perm(rng),null);
                assertEquals(i+1,law.bank.mass());
            }
            for(int i=0;i<DIM;i++)law.theta[i]=.05*(i-4);
            var x=open(1800,rng,twist);law.predict(x,Cut.FULL,null);
            assertTrue(x.issued);
            validAssignment(x.p);
            var gradient=x.gradient.clone();double h=1.e-5;
            for(int i=0;i<DIM;i++){
                double old=law.theta[i];
                law.theta[i]=old+h;law.predict(x,Cut.FULL,null);
                double[] right=x.p.clone();
                law.theta[i]=old-h;law.predict(x,Cut.FULL,null);
                law.theta[i]=old;
                for(int j=0;j<K*K;j++)assertEquals((StrictMath.log(right[j])-StrictMath.log(x.p[j]))/(2*h),
                        gradient[j*DIM+i],1.e-7);
            }
            law.predict(x,Cut.FULL,null);
            int[] y=perm(rng);
            for(int i=1;i<72;i++)law.bank.add(open(1800+i,rng,twist),perm(rng),null);
            var before=law.theta.clone();
            law.learn(x,y,2,1872,Cut.FULL,null);
            for(int k=0;k<DIM;k++){
                double step=0;
                for(int j=0;j<K;j++)step+=gradient[(j*K+y[j])*DIM+k];
                step*=128./(K*(127+72));
                assertEquals(StrictMath.exp(-1872./512)*before[k]+.35*step/StrictMath.sqrt(1+step*step),
                        law.theta[k],1.e-12);
            }
            assertArrayEquals(gradient,x.gradient,0);
        }
    }

    static double[] run(ReplayDatasetR27 d,String kind,Cut cut,Audit log){
        double[] q=new double[d.size()*K];fill(branch(kind),d,1,d.draws,d.size(),q,cut,log);
        return q;
    }
    static ReplayDatasetR27 planted(int n){return planted(n,1,2,282);}
    static ReplayDatasetR27 planted(int n,int left,int right,long seed){
        // Synthetic moving-coordinate law with intermittent disruptions.
        // The source labels must be permuted back before constructing a row.
        var d=ReplayDatasetR27.synthetic(n,311,null);
        int[][] x=new int[n][];Random rng=new Random(seed);
        int[] stable=perm(rng),inv=new int[K],a=new int[K],b=new int[K],q=new int[K],p=new int[K],y=new int[K];
        for(int t=0;t<n;t++){
            x[t]=d.draws[t].clone();
            if(t<=Math.max(Math.abs(left),Math.abs(right))||rng.nextInt(6)==0)continue;
            if(left>0)relative(x[t-1],x[t-1-left],a,inv);
            else relative(x[t-1+left],x[t-1],a,inv);
            if(right>0)relative(x[t-1],x[t-1-right],b,inv);
            else relative(x[t-1+right],x[t-1],b,inv);
            DrawAlgebraR24.compose(p,a,b);invert(p,q);
            act(y,q,stable);
            for(int j=0;j<K;j++)x[t][j]=x[t-1][y[j]];
        }
        return d.withDraws(x);
    }
    @Test public void recoverAHiddenCoordinateSystemAndLearnContextDependence(){
        var d=planted(3000);
        var log=new Audit();
        var full=run(d,TRANSPORT,Cut.FULL,log);
        var base=run(d,KERNEL,Cut.FULL,null);
        assertArrayEquals(base,run(d,TRANSPORT,Cut.NO_FRAME,null),0);
        assertEquals(d.size()-3,log.opened);assertEquals(log.opened-1,log.received);
        assertEquals(log.received-1,log.settled);
        assertTrue(log.reduced>0&&log.oldest>1024);
        double loss=BondForecastR24Test.loss(full,1200,d.size(),d.draws);
        double plain=BondForecastR24Test.loss(base,1200,d.size(),d.draws);
        assertTrue(loss+" vs "+plain,loss<1.1&&loss+.5<plain);
        assertTrue(Arrays.stream(log.changes).allMatch(z->z>0));
        var law=new Law();var reference=new Law();
        Random random=new Random(72);
        // Nonparametric recurrence, unrelated outcomes for different
        // movement matrices. No common-coordinate law across contexts.
        var inputs=new int[57][];var targets=new int[57][];
        for(int i=0;i<inputs.length;i++){inputs[i]=perm(random);targets[i]=perm(random);}
        double gain=0;
        for(int i=1;i<=2048;i++){
            int j=random.nextInt(inputs.length);
            var x=open(i,random,false);
            System.arraycopy(inputs[j],0,x.context,0,K);
            law.predict(x,Cut.FULL,null);
            double a=x.p[targets[j][0]];law.learn(x,targets[j],0,i+1,Cut.FULL,null);
            reference.predict(x,Cut.NO_KERNEL,null);
            if(i>1024)gain+=StrictMath.log(a/x.p[targets[j][0]]);
            reference.learn(x,targets[j],0,i+1,Cut.NO_KERNEL,null);
        }
        assertTrue("gain "+gain,gain>0);
    }
    @Test public void noBorrowingAcrossGapsTimestampsAxesOrInvertedSymbols(){
        var d=ReceiptMatrixR24Test.mixed(1724,950,-1,83761);
        var changed=ReceiptMatrixR24Test.mixed(1724,950,1520,83761);
        int[][] renumbered=new int[d.size()][K];
        for(int i=0;i<d.size();i++)for(int j=0;j<K;j++)renumbered[i][j]=11-d.draws[i][j];
        for(String kind:new String[]{KERNEL,TRANSPORT}){
            var a=new Audit();
            var p=run(d,kind,Cut.FULL,a);
            assertTrue(a.missing>0&&a.delayed>0&&a.resets>0&&a.issued>0&&a.lags[1]>0);
            var later=run(changed,kind,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(p,15210),Arrays.copyOf(later,15210),0);
            var r=run(d.withDraws(renumbered),kind,Cut.FULL,null);
            for(int i=0;i<d.size();i++)for(int j=0;j<K;j++)assertEquals(p[K*i+j],r[K*i+9-j],0);
            var b=new Audit();run(d,kind,Cut.NO_DELAY,b);
            assertEquals(0,b.delayed);assertEquals(0,b.lags[1]);
            double[] frozen=run(d,kind,Cut.FROZEN,null);
            for(double q:frozen)if(Double.isFinite(q))assertEquals(.1,q,0);
            try(var f=new FeatureCacheR27(d);var scores=evalLabeledR24(branch(kind),f,1,d.draws,d.size())){
                for(int i=0;i<p.length;i++)assertEquals(p[i],scores.at(i),0);
            }
        }
    }
}
