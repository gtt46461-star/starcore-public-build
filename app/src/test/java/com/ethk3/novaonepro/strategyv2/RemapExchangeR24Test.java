package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.RemapPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.RemapExchangeR24.*;

public final class RemapExchangeR24Test {
    private static int direct(double[] edges){
        double best=Double.NEGATIVE_INFINITY,next=best;
        int got=0;
        for(int m=0;m<1024;m++)if(Integer.bitCount(m)==3){
            double score=0.;
            for(int i=0;i<K;i++)if(bit(m,i)!=0)
                for(int j=0;j<K;j++)if(bit(m,j)==0)
                    score-=Math.log1p(Math.exp(-edges[i*K+j]));
            if(score>best){next=best;best=score;got=m;}
            else next=Math.max(next,score);
        }
        return best-next>1.e-10?got:0;
    }
    @Test public void edgeFactorizationIncludesCyclesAndRejectsBoundaryTies(){
        Random r=new Random(1853);
        var model=new RemapRankR24(0);
        double[] logits=new double[CELLS];
        assertEquals(0,model.choose(logits));
        for(int t=0;t<160;t++){
            for(int i=0;i<K;i++)for(int j=0;j<i;j++){
                double x=r.nextDouble()*8.-4.;
                logits[i*K+j]=x;logits[j*K+i]=-x;
            }
            assertEquals(direct(logits),model.choose(logits));
        }
        for(int i=0;i<K;i++)for(int j=0;j<K;j++)
            logits[i*K+j]=(i<2?4.:0.)-(j<2?4.:0.);
        assertEquals(0,model.choose(logits));
    }
    private static Frame paths(){
        Frame x=new Frame();
        identity(x.prior);
        for(int k=0;k<K;k++){
            x.a[k]=(k+1)%K;
            x.b[k]=(K-k)%K;
        }
        x.complete();return x;
    }
    static final int D=RemapRankR24.D,F=RemapRankR24.F;
    // Assemble the complete loss in an independent design matrix.
    // The second ticket in each pair is settled first.
    @Test public void conditionalOddsFitUsesFrozenOpponentsAndOneUnitPerDraw(){
        var m=new RemapRankR24(2);
        Random rng=new Random(286);
        double[][] a=new double[D][D];
        for(int k=0;k<D;k++)a[k][k]=1.;
        double[] b=new double[D];
        for(int t=0;t<45;t++){
            var delayed=new RemapRankR24.Receipt();
            var earlier=new RemapRankR24.Receipt();
            for(var q:new RemapRankR24.Receipt[]{delayed,earlier}){
                var raw=RemapBalanceR24Test.design(rng);
                double[] alt=Arrays.copyOfRange(raw,CELLS,2*CELLS);
                assertEquals(m.propose(q,511,raw,alt,paths()),direct(q.edges));
                for(int i=0;i<K;i++)for(int j=0;j<K;j++)
                    assertEquals(q.edges[i*K+j],-q.edges[j*K+i],0.);
            }
            for(var q:new RemapRankR24.Receipt[]{earlier,delayed}){
                int v=rng.nextInt(K);
                for(int w=0;w<K;w++)if(v!=w){
                    double[] x=new double[D],f=q.field;
                    for(int k=0;k<F;k++)x[k]=f[v*F+k]-f[w*F+k];
                    int h=F;
                    for(int[] ij:new int[][]{{0,2},{1,6},{3,7},{10,11}}){
                        int i=ij[0],j=ij[1];
                        x[h++]=f[v*F+i]*f[w*F+j]-f[w*F+i]*f[v*F+j];
                    }
                    double s=q.edges[v*K+w];
                    double z=s+4./(1.+Math.exp(s));
                    for(int k=0;k<D;k++){
                        b[k]+=z*x[k]/36.;
                        for(int i=0;i<D;i++)a[k][i]+=x[k]*x[i]/36.;
                    }
                }
                m.learn(q,v);
                var u=m.coefficients();
                for(int k=0;k<D;k++){
                    double y=0.;
                    for(int i=0;i<D;i++)y+=a[k][i]*u[i];
                    assertEquals(b[k],y,1.e-10);
                }
            }
        }
        assertEquals(90,m.learned);
        var late=new RemapRankR24.Receipt();
        m.propose(late,7,RemapBalanceR24Test.design(rng),RemapBalanceR24Test.design(rng),paths());
        m.clear();m.learn(late,2);
        assertEquals(1,m.discarded);
        assertArrayEquals(new double[D],m.coefficients(),0.);
    }
    @Test public void realizedSwapCreditDoesNotLeakAcrossBranchesOrGenerations(){
        var a=new Account();var b=new Account();
        for(int i=0;i<80;i++){
            Offer q=new Offer();a.quote(q,14);
            a.settle(q,7,i%2==0?1:9,true);
        }
        assertEquals(0,a.w+a.l);
        Offer q=new Offer();a.quote(q,14);
        assertEquals(0.,a.accepted(q,7),0.);
        for(int i=0;i<10;i++){
            a.quote(q,14);a.settle(q,7,3,true);
        }
        a.quote(q,14);assertTrue(a.accepted(q,7)>0.);
        Offer other=new Offer();b.quote(other,14);
        assertEquals(0.,b.accepted(other,7),0.);
        assertTrue(a.settle(q,7,0,true));
        assertFalse(a.settle(q,7,3,true));
        assertEquals(1,a.late);
        assertEquals(0,a.w+a.l);
        assertEquals(0.,a.accepted(q,7),0.);
    }
    @Test public void gainInOneAccountCannotBuyTheOtherAndPaidLocalIsProtected(){
        Frame frame=paths();
        double[] x=new double[K],base=new double[K],f=new double[MAX*CELLS];
        var alt=new RemapBalanceR24.Receipt();
        for(int k=0;k<K;k++){
            base[k]=(10.-k)/55.;f[k]=base[k];alt.issued[k]=base[(k+9)%10];
        }
        var route=new RemapExchangeR24(0,Cut.NO_PAIR);
        var q=new Receipt();
        for(int t=0;t<12;t++){
            int action=route.issue(q,frame,1,f,alt,false,0,x);
            if(t==0)assertEquals(-1,action);
            if(t>=5){
                assertEquals(CAL,action);
                assertEquals(base[0]+base[1]+base[2],x[1]+x[2]+x[3],1.e-15);
                assertTrue(x[3]>x[0]);
            }
            route.settle(q,f,3);
        }
        assertTrue(route.accounts[CAL].changes>0);
        assertEquals(0,route.reshaped);
        assertEquals(-1,route.issue(q,frame,3,f,alt,true,1,x));
        route.settle(q,f,3);
        assertEquals(12,route.shapeTrials);
        assertEquals(CAL,route.issue(q,frame,1,f,alt,true,0,x));
        route.clear();route.settle(q,f,3);
        assertEquals(1,route.stale);
        assertEquals(-1,route.issue(q,frame,1,f,alt,true,0,x));
        assertEquals(0,route.accounts[CAL].w);
        double[] squared=base.clone();
        double norm=0.;
        for(int k=0;k<K;k++)norm+=base[k]*base[k];
        for(int k=0;k<K;k++)alt.issued[k]=squared[k]=base[k]*base[k]/norm;
        for(int t=0;t<25;t++){
            int action=route.issue(q,frame,1,f,alt,true,0,x);
            if(t>0){
                assertEquals(N,action);
                assertArrayEquals(squared,x,0.);
            }
            route.settle(q,f,0);
        }
        assertEquals(0,route.accounts[CAL].w);
        assertTrue(route.reshaped>0);
        Arrays.fill(f,0,K,.1);
        assertEquals(-1,route.issue(q,frame,1,f,alt,true,0,x));
        assertFalse(q.measured);
    }
    @Test public void pairOffersCanEarnReplacementsWithoutAnyCalibrationVotes(){
        var route=new RemapExchangeR24(0,Cut.NO_CAL_RANK);
        var field=new double[MAX*CELLS];
        var alt=new RemapBalanceR24.Receipt();
        var receipt=new Receipt();
        Frame frame=paths();
        var x=new double[K];
        int changes=0;Random random=new Random(117);
        var order=new int[K];
        // A different permutation each issue. The hidden answer obeys
        // the strongest short fit, opposite to the lifetime ordering.
        for(int t=0;t<300;t++){
            RemapTensorR24Test.shuffle(random,order);
            for(int j=0;j<K;j++)for(int k=0;k<K;k++){
                int c=order[(j+k)%K];
                field[j*K+c]=(10.-k)/55.;
                field[CELLS+j*K+c]=(1.+k)/55.;
                alt.issued[j*K+c]=field[j*K+c];
            }
            int paid=route.issue(receipt,frame,3,field,alt,false,0,x);
            if(paid>=0){
                changes++;assertEquals(PAIR,paid);
                assertTrue(x[order[9]]>x[order[0]]);
            }
            route.settle(receipt,field,order[9]);
        }
        assertTrue(changes>255);
        assertEquals(0,route.accounts[CAL].trials);
        assertEquals(300,route.learner.learned);
        assertEquals(0,route.reshaped);
    }
}
