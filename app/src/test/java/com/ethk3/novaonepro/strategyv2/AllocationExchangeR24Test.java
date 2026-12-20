package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationExchangeR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationPolicyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.AllocationWordR24.Ticket;

public final class AllocationExchangeR24Test {
    private static AllocationWordR24.Ticket issued(AllocationWordR24 grammar,int at){
        var ticket=new AllocationWordR24.Ticket();
        ticket.time=at;ticket.depth=2;ticket.valid=1;ticket.epoch=grammar.epoch;
        ticket.offer[0][0]=10./3.;
        grammar.register(ticket);return ticket;
    }
    @Test public void delayedDirectionIsScoredAsIssuedAndNeverTwice(){
        int[] labels={1,2,3,4,5,6,7,8,9,10};
        var grammar=new AllocationWordR24(false);
        var first=issued(grammar,0);var next=issued(grammar,1);
        assertThrows(IllegalStateException.class,()->grammar.register(first));
        assertEquals(0.,first.prediction[0],0.);
        assertFalse(grammar.learn(next,labels,2,0.));
        var third=issued(grammar,2);
        assertEquals(.5,third.prediction[0],1.e-12);
        assertFalse(grammar.learn(first,labels,3,0.));
        assertEquals(0.,grammar.earned(0),0.);
        assertThrows(IllegalStateException.class,()->grammar.learn(first,labels,4,0.));
        assertThrows(IllegalStateException.class,()->grammar.register(first));
        assertFalse(grammar.learn(third,labels,5,0.));
        assertEquals(.75,grammar.earned(0),1.e-12);
        first.time=128;
        assertThrows(IllegalStateException.class,()->grammar.learn(first,labels,129,0.));
        grammar.register(first);assertEquals(.75,first.prediction[0],1.e-12);
        grammar.reset();
        assertThrows(IllegalStateException.class,()->grammar.learn(first,labels,130,0.));
        assertEquals(0.,grammar.earned(0),0.);
    }
    @Test public void eliminatingTheTargetRowGivesExactlyTheMatchingMarginals(){
        var r=new Random(2391);var m=new AllocationMassR24();
        double[] x=new double[CELLS],all=x.clone(),one=new double[N];
        for(int trial=0;trial<64;trial++){
            for(int j=0;j<CELLS;j++)x[j]=(trial==0?0.:r.nextDouble()-.5)*9.;
            for(boolean separate:new boolean[]{false,true}){
                m.infer(x,all,separate);
                for(int row=0;row<N;row++){
                    m.single(x,one,row,separate);
                    assertEquals(1.,Arrays.stream(one).sum(),1.e-12);
                    for(int k=0;k<N;k++)assertEquals(all[row*N+k],one[k],1.e-12);
                }
            }
        }
        assertThrows(IllegalArgumentException.class,()->m.single(x,one,N,false));
        assertThrows(IllegalArgumentException.class,()->m.single(x,all,0,false));
        for(int i=0;i<CELLS;i++)x[i]+=1000.*(i/N-5);
        m.infer(x,all,false);m.single(x,one,1,false);
        assertArrayEquals(Arrays.copyOfRange(all,N,2*N),one,1.e-12);
        for(boolean separate:new boolean[]{false,true})for(int cell:new int[]{0,92}){
            double original=x[cell];
            for(double bad:new double[]{Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY,original+50.}){
                x[cell]=bad;
                assertThrows(IllegalArgumentException.class,()->m.single(x,one,0,separate));
            }
            x[cell]=original;
        }
    }
    @Test public void everyPairUsesTheFullCovarianceAndThePreviouslyIssuedComparison(){
        var f=new Fit(false);var r=new Random(5512);
        double[][] gram=new double[WIDTH][WIDTH];double[] rhs=new double[WIDTH];
        for(int i=0;i<WIDTH;i++)gram[i][i]=1.;
        double gain=0.;
        for(int t=0;t<180;t++){
            double[] x=new double[RAW];x[0]=1.;
            for(int j=1;j<RAW;j++)x[j]=r.nextDouble()*2-1.;
            int y=r.nextBoolean()?1:-1;
            // The delayed prediction is deliberately different from
            // the current posterior. Only this value may be credited.
            double issued=r.nextDouble()*2-1.;
            gain+=issued*(2*y-issued);
            f.learn(x,0,issued,y);
            for(int i=0;i<WIDTH;i++){
                rhs[i]+=y*f.phi[i];
                for(int j=0;j<WIDTH;j++)gram[i][j]+=f.phi[i]*f.phi[j];
            }
        }
        assertEquals(180,f.observations);assertEquals(gain,f.utility,1.e-12);
        for(int i=0;i<WIDTH;i++){
            double p=0.;
            for(int k=0;k<WIDTH;k++)p+=gram[i][k]*f.beta[k];
            assertEquals(rhs[i],p,1.e-9);
            for(int j=0;j<WIDTH;j++){
                double value=0.;
                for(int k=0;k<WIDTH;k++)value+=gram[i][k]*f.inverse[k*WIDTH+j];
                assertEquals(i==j?1.:0.,value,1.e-10);
            }
        }
    }
    // A balanced sign interaction, no marginal response in either
    // input. Outcomes are generated AFTER the current observations.
    @Test public void reversingOneDirectionChangesTheLearnedExchangeWithoutLinearSignal(){
        var joint=new Fit(false);var main=new Fit(true);
        int exact=0,linear=0,taken=0;
        for(int t=0;t<400;t++){
            double[] x={1,0,0,(t&1)==0?1:-1,0,0,(t&2)==0?1:-1};
            joint.read(x,0);main.read(x,0);
            boolean use=joint.approve(),simple=main.approve();
            int y=x[3]*x[6]>0?1:-1;
            if(t>=200){
                if((use?1:-1)==y)exact++;if((simple?1:-1)==y)linear++;if(use)taken++;
            }
            joint.learn(x,0,joint.issued(),y);main.learn(x,0,main.issued(),y);
        }
        assertEquals(200,exact);assertEquals(100,taken);assertEquals(100,linear);
    }
    private static final double[] POST={.21,.18,.16,.12,.10,.07,.06,.05,.03,.02};
    private static final double[] BASE={.12,.18,.10,.21,.16,.07,.06,.05,.03,.02};
    static Ticket fixture(int t){
        var v=new Ticket();v.time=t;v.depth=3;v.beta[2]=.5;
        for(int j=0;j<N;j++){
            v.law[j]=POST[j];
            for(int i=1;i<N;i++)v.law[i*N+j]=(1.-POST[j])/(N-1.);
        }
        return v;
    }
    @Test public void neitherAnUnchangedSetNorATiedCutCanEarnAnObservation(){
        var m=new AllocationExchangeR24(false,false);m.reset();
        var t=fixture(0);m.choose(t.choice,t,0,POST);
        assertEquals(0,t.choice.width);assertEquals(1,m.comparable);
        assertEquals(0.,m.release(t.choice,t,0,1,1,true),0.);
        t=fixture(1);double[] tied=BASE.clone();tied[0]=tied[4]=.14;
        m.choose(t.choice,t,0,tied);
        assertEquals(0,t.choice.width);assertEquals(1,m.ties);
        assertArrayEquals(POST,t.choice.output,0.);
        assertEquals(0.,m.release(t.choice,t,0,0,2,true),0.);
        assertEquals(0,m.learned+m.settled+m.exclusive+m.seats);
    }
    @Test public void aCommonHitCannotBuyAnExchangeAndAResetCanSettleButCannotTrain(){
        var m=new AllocationExchangeR24(false,false);m.reset();
        for(int j=0;j<20;j++){
            var t=fixture(j);
            m.choose(t.choice,t,0,BASE);assertEquals(2,t.choice.width);
            assertEquals(t.choice.reduced,t.choice.selected);
            assertEquals(0.,m.release(t.choice,t,0,1,j+1,true),0.);
        }
        assertEquals(40,m.seats);assertEquals(0,m.taken+m.exclusive+m.learned);
        var late=fixture(20);m.choose(late.choice,late,0,BASE);
        m.reset();assertTrue(m.release(late.choice,late,0,0,60,true)<0);
        assertEquals(1,m.exclusive);assertEquals(1,m.obsolete);
        assertEquals(0,m.learned);assertEquals(1,m.reversedLosses);
        assertThrows(IllegalStateException.class,()->m.release(late.choice,late,0,0,61,true));
        int approvals=0;
        for(int i=61;i<100;i++){
            var t=fixture(i);
            m.choose(t.choice,t,0,BASE);
            assertThrows(IllegalStateException.class,()->m.release(t.choice,t,0,0,t.time,true));
            if(t.choice.selected==t.choice.source)approvals++;
            m.release(t.choice,t,0,0,i+1,true);
        }
        assertTrue(approvals>20&&m.taken>0&&m.addedWins>0);
        assertEquals(39,m.learned);assertEquals(40,m.exclusive);
        assertEquals(60,m.settled);assertEquals(120,m.seats);
    }
    @Test public void theRealClockAndPredictedScoreMassStayFixedThroughEveryExchange(){
        for(String kind:LAWS){
          int moved=0,pairs=0;
          for(var data:new ReplayDatasetR27[]{RankSurfaceR24Test.data(891,-1,377,15,-1,false),
                  RankSurfaceR24Test.data(677,481,110,148,-1,false)}){
            int n=data.size();
            var node=model(kind);var s=RankSurfaceR24Test.spec(node);var full=new Audit();
            var candidate=replay(node,data,n,Variant.NO_EDIT,null);
            try(var a=PolicyAstR27.ScopedScoresR31.legacy(candidate)){
                var first=ReplayEvaluatorR27.runScopedR31(s,a,data,data.draws,1.,0,n);
                for(Variant arm:new Variant[]{Variant.FULL,Variant.BASE_EDIT,Variant.LINEAR_EDIT}){
                    double[] raw=replay(node,data,n,arm,arm==Variant.FULL?full:null);
                    try(var b=PolicyAstR27.ScopedScoresR31.legacy(raw)){
                        var next=ReplayEvaluatorR27.runScopedR31(s,b,data,data.draws,1.,0,n);
                        assertArrayEquals(first.skipped,next.skipped);
                        assertArrayEquals(first.act,next.act);
                        assertArrayEquals(first.pHit,next.pHit,0.);
                        for(int i=0;i<n;i++){
                            if(first.skipped[i])continue;
                            var l=Arrays.copyOfRange(raw,N*i,N*(i+1));
                            var r=Arrays.copyOfRange(candidate,N*i,N*(i+1));
                            if(arm==Variant.FULL&&!Arrays.equals(l,r))moved++;
                            Arrays.sort(l);Arrays.sort(r);assertArrayEquals(r,l,0.);
                        }
                    }
                }
            }
            pairs+=full.pairedChoices;
            assertEquals(full.used,(int)full.exchanges.get(0)+(int)full.exchanges.get(12));
            assertEquals((double)full.exchangeGain,(Double)full.exchanges.get(13),0.);
          }
          assertTrue(kind,pairs>0&&moved>0);
        }
    }
}
