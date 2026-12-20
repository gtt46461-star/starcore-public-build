package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.InnovationTransportR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24Test.run;

/** Algebra, causality and planted dynamics. No row enters any ledger. */
public final class InnovationTransportR24Test {
    @Test public void completePermutationResidualHasBothMarginsAndNoNameEffect(){
        Random r=new Random(1871);
        double[] x=r.doubles(R,-1.,1.).toArray(),p=ActionSetR24Test.prob(r.doubles(K,-1.,1.).toArray());
        double[] u=new double[R],v=new double[R],copy=new double[R],q=new double[K];
        int[] y={2,4,1,10,6,3,5,8,9,7},z=new int[K];
        for(int j=0;j<K;j++){
            z[j]=11-y[j];q[K-1-j]=p[j];
            System.arraycopy(x,j*D,copy,(K-1-j)*D,D);
        }
        for(int k=0;k<K;k++){
            innovation(x,p,y,k,u,new double[D],new double[D]);
            innovation(copy,q,z,k,v,new double[D],new double[D]);
            assertArrayEquals(u,v,1e-14);
            for(int a=0;a<D;a++){
                double sum=0.;
                for(int i=0;i<K;i++){
                    double expected=0.;
                    for(int d=0;d<K;d++)expected+=((y[i]-1==d?1.:0.)-(i==k?p[d]:(1-p[d])/9))*x[d*D+a];
                    assertEquals(expected,u[i*D+a],1e-14);
                    sum+=u[i*D+a];
                }
                assertEquals(0.,sum,1e-14);
            }
        }
        y[2]=y[4];
        assertThrows(IllegalArgumentException.class,()->innovation(x,p,y,1,u,new double[D],new double[D]));
    }
    @Test public void orientationReversesWithTimeAndThirdOrderFlowIsDirectContraction(){
        Random r=new Random(991);
        var a=r.doubles(R,-1.,1.).toArray();var b=r.doubles(R,-1.,1.).toArray();
        double[] f=new double[STATE],g=f.clone(),raw=new double[R];
        coordinates(a,b,2,3,Cut.FULL,f);
        coordinates(b,a,2,3,Cut.FULL,g);
        double power=0.;
        for(int k=LINE;k<AREA;k++){assertEquals(f[k],-g[k],0.);power+=f[k]*f[k];}
        assertTrue(power>.1);
        for(int i=0;i<K;i++)for(int j=0;j<K;j++)for(int l=0;l<D;l++){
            for(int k=0;k<D;k++)raw[i*D+l]+=(a[i*D+k]*b[j*D+k]-b[i*D+k]*a[j*D+k])*a[j*D+l];
        }
        double norm=StrictMath.sqrt(6.*(1+Arrays.stream(raw).map(t->t*t).sum())/K);
        for(int j=0;j<R;j++)assertEquals(raw[j]/norm,f[AREA+j],1e-13);
        coordinates(a,a,1,1,Cut.FULL,g);
        for(int k=LINE;k<STATE;k++)assertEquals(0.,g[k],0.);
        coordinates(a,b,1,1,Cut.LINEAR,g);
        for(int k=LINE;k<STATE;k++)assertEquals(0.,g[k],0.);
        coordinates(a,b,1,1,Cut.CLASS_ONLY,g);
        assertEquals(1.,Arrays.stream(g).sum(),0.);
    }
    @Test public void temporalOrderComesFromTicketsInsteadOfCallbackOrder(){
        var model=new InnovationTransportR24(Cut.FULL,null);
        Random rng=new Random(300);
        var last=rng.doubles(R).toArray();var prev=rng.doubles(R).toArray();
        model.remember(5,last);model.remember(2,new double[R]);model.remember(4,prev);
        model.remember(1,new double[R]);
        double[] expected=new double[STATE],observed=new double[STATE];
        coordinates(last,prev,3,1,Cut.FULL,expected);model.context(8,observed);
        assertArrayEquals(expected,observed,0.);
        assertThrows(IllegalStateException.class,()->model.context(5,observed));
        assertThrows(IllegalArgumentException.class,()->model.remember(4,prev));
        model.reset();model.context(8,observed);
        assertEquals(1.,Arrays.stream(observed).sum(),0.);
    }
    @Test public void preconditionedStepRecoversActualLogLikelihoodGradient(){
        var r=new Random(496);var bank=new Bank();
        double[] x=r.doubles(R,-1.,1.).toArray(),w=r.doubles(D,-1.,1.).toArray();
        double[] scores=new double[K],step=new double[D],mu=new double[D];
        for(int i=0;i<K;i++)for(int a=0;a<D;a++)scores[i]+=x[i*D+a]*w[a];
        double[] p=ActionSetR24Test.prob(scores);
        for(int i=0;i<K;i++)for(int a=0;a<D;a++)mu[a]+=x[i*D+a]*p[i];
        for(int y=0;y<K;y++)for(boolean brier:new boolean[]{false,true}){
            bank.gradient(x,p,y,brier,step);
            for(int a=0;a<D;a++){
                double reconstructed=step[a];
                for(int i=0;i<K;i++)for(int j=0;j<D;j++)
                    reconstructed+=p[i]*(x[i*D+a]-mu[a])*(x[i*D+j]-mu[j])*step[j];
                double eps=1e-5;
                double numeric=(quality(x,scores,a,eps,y,brier)-quality(x,scores,a,-eps,y,brier))/(2*eps);
                assertEquals(numeric,reconstructed,1e-9);
            }
        }
    }
    private static double quality(double[] x,double[] z,int a,double e,int y,boolean brier){
        double[] p=z.clone();for(int i=0;i<K;i++)p[i]+=e*x[i*D+a];
        p=ActionSetR24Test.prob(p);
        if(!brier)return StrictMath.log(p[y]);
        double loss=0.;
        for(int i=0;i<K;i++)loss+=Math.pow(p[i]-(i==y?1.:0.),2);
        return -.5*loss;
    }
    @Test public void newlyRebuiltBankRejectsReceiptsFromEndedEpoch(){
        Audit audit=new Audit();
        var learner=new InnovationTransportR24(Cut.FULL,audit);
        int[] y={1,2,3,4,5,6,7,8,9,10};
        for(int i=0;i<3;i++){
            Receipt f=new Receipt();
            f.index=i;f.epoch=0;f.state[0]=1.;
            Arrays.fill(f.fast,.11);f.fast[0]=.01;Arrays.fill(f.slow,.1);
            learner.receive(f,y,0,i+2);
        }
        assertEquals(1,audit.renewals);
        assertEquals(2,audit.stale);
        assertEquals(3,audit.learned);
        assertEquals(3,audit.late);
    }
    @Test public void noUnopenedLabelsSurviveTheIssueBoundaryAndReplayRebuildsExactState(){
        int n=962;var d=ReceiptMatrixR24Test.mixed(n,451,-1,209);
        var f=new SwitchTreeR24Test.Fixture(n,493);
        Arrays.fill(f.b,1710,1800,Double.NaN);
        var audit=new Audit();
        var original=run(OP,d,f.a,f.b,d.draws,n,Cut.FULL,audit);
        assertTrue(audit.changed>0&&audit.issued>300&&audit.late>0&&audit.expired>0&&audit.oriented>200);
        assertTrue(audit.learned+audit.missing+audit.expired<=n);
        assertTrue(audit.resets>0&&audit.wins+audit.losses<=audit.learned);
        for(int end:new int[]{133,316,455,719,n}){
            var partial=d.draws.clone();
            for(int j=0;j<n;j++)if(j>=end-1||!d.recordedDrawKnownByR341(j,d.causal.before(end-1)))
                partial[j]=null;
            var shortRun=run(OP,d,f.a,f.b,partial,end,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(original,end*K),Arrays.copyOf(shortRun,end*K),0.);
            for(int j=end*K;j<n*K;j++)assertTrue(Double.isNaN(shortRun[j]));
        }
        var frozen=new Audit();
        var unavailable=run(OP,d,f.a,f.b,new int[n][],n,Cut.FROZEN,frozen);
        assertEquals(0,frozen.learned);assertEquals(0,frozen.issued);
        for(double x:unavailable)assertTrue(Double.isNaN(x));
        assertArrayEquals(original,run(OP,d,f.a,f.b,d.draws,n,Cut.FULL,null),0.);
    }
    @Test public void everyAblationRunsWithTheActualAstAndNamedDigitsDoNotChangeIt(){
        var d=ReplayDatasetR27.synthetic(404,297,null);
        try(var cache=new FeatureCacheR27(d)){
            var node=ActionSetR24Test.model(OP);
            double[] a=PolicyAstR27.eval(node.kids[0],cache,1),b=PolicyAstR27.eval(node.kids[1],cache,1);
            double[] full=PolicyAstR27.eval(node,cache,1);
            assertArrayEquals(full,run(OP,d,a,b,d.draws,d.size(),Cut.FULL,null),0.);
            for(Cut cut:ActionStudyR24.CONTROLS){
                var audit=new Audit();
                var other=run(OP,d,a,b,d.draws,d.size(),cut,audit);
                assertTrue(cut.toString(),audit.issued>100);
                assertFalse(cut.toString(),Arrays.equals(full,other));
            }
            var rows=new ArrayList<ReplayDatasetR27.Row>();
            double[] l=new double[a.length],r=new double[b.length];
            for(int i=0;i<d.size();i++){
                int[] draw=new int[K];
                for(int j=0;j<K;j++){
                    draw[j]=K+1-d.draws[i][j];
                    l[i*K+j]=a[i*K+K-1-j];r[i*K+j]=b[i*K+K-1-j];
                }
                rows.add(new ReplayDatasetR27.Row(d.issues[i],d.ordinals[i],draw));
            }
            var e=ReplayDatasetR27.of(rows);
            double[] renamed=run(OP,e,l,r,e.draws,e.size(),Cut.FULL,null);
            for(int i=0;i<d.size();i++)for(int j=0;j<K;j++)
                assertEquals("index "+i,full[i*K+j],renamed[i*K+K-1-j],1e-10);
        }
    }
    // Test-only alternating process. Which end of today's first
    // ranking contains the winner is determined by the observed rank
    // of slot 7 yesterday. Neither current rank stream alone tells the
    // direction. At the midpoint the relation reverses without a gap.
    @Test public void predictionUsesTheOtherNinePositionsAndRelearnsAReversal(){
        int n=3200;
        Random r=new Random(6601);
        var source=ReplayDatasetR27.synthetic(n,4047,null);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        double[] a=new double[n*K],b=new double[n*K];
        var names=new ArrayList<Integer>();
        for(int j=1;j<=K;j++)names.add(j);
        boolean high=false;
        for(int t=0;t<n;t++){
            Collections.shuffle(names,r);
            int[] draw=source.draws[t].clone();
            for(int j=0;j<K;j++){
                a[t*K+names.get(j)-1]=5-j;
                b[t*K+j]=r.nextGaussian();
            }
            int winner=names.get(((high^(t>=n/2))?0:7)+r.nextInt(3)),k=0;
            while(draw[k]!=winner)k++;
            draw[k]=draw[0];draw[0]=winner;
            high=names.indexOf(draw[6])<5;
            rows.add(new ReplayDatasetR27.Row(source.issues[t],source.ordinals[t],draw));
        }
        var d=ReplayDatasetR27.of(rows);
        Audit audit=new Audit();
        var full=run(OP,d,a,b,d.draws,n,Cut.FULL,audit);
        var none=run(OP,d,a,b,d.draws,n,Cut.CLASS_ONLY,null);
        var slow=run(OP,d,a,b,d.draws,n,Cut.LONG_ONLY,null);
        int[][] totals=new int[3][3];
        for(int j=0;j<3;j++){
            var scores=j==0?full:j==1?none:slow;
            for(int i=n/4;i<n;i++){
                int triple=top(Arrays.copyOfRange(scores,i*K,i*K+K));
                assertEquals(3,Integer.bitCount(triple));
                if((triple&(1<<(d.draws[i][0]-1)))!=0)totals[i/(n/4)-1][j]++;
            }
        }
        String msg="SYNTHETIC_ONLY transition-control "+Arrays.deepToString(totals)+
                " rebuilt="+audit.renewals+" recent="+audit.shortLead+" reversals="+audit.reversals+
                " used="+audit.linked+" flipped="+audit.changedLink+" saved="+audit.savedLink+" lost="+audit.lostLink;
        System.out.println(msg);
        assertTrue(msg,totals[0][0]>totals[0][1]&&totals[2][0]>totals[2][1]);
        assertTrue(msg,audit.renewals>0&&audit.shortLead>0);
        assertTrue(msg,totals[1][0]>totals[1][2]);
        assertTrue(msg,audit.reversals>0&&audit.changedLink>0&&audit.savedLink>audit.lostLink);
        assertTrue(msg,(audit.positions&(1<<6))!=0);
    }
}
