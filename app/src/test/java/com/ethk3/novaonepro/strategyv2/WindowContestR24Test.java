package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.K;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.WindowContestR24.*;
import static com.ethk3.novaonepro.strategyv2.PathMarketR24.H;
import static com.ethk3.novaonepro.strategyv2.PathMarketR24.Cut;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24.*;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24Test.*;

public final class WindowContestR24Test {
    // Same unordered sets and same base; only the directional response
    // between the two disjoint parts changes. No digit trend is an input.
    static PathTransferR24.Forecast sample(boolean direction){
        var raw=new PathTransferR24.Forecast();raw.selected=0;
        for(int h=0;h<2;h++){
            for(int j=0;j<K;j++)raw.combined[h*K+j]=-.03;
            raw.combined[h*K]=raw.combined[h*K+1]=raw.combined[h*K+(2+h)]=.07;
            raw.values[3*h*K+K+2]=direction?.04:-.04;
            raw.values[3*h*K+K+3]=-raw.values[3*h*K+K+2];
        }
        raw.aggregate[0]=.16;raw.aggregate[1]=.12;
        for(int j=4;j<K;j++)raw.aggregate[j]=-.28/6.;
        return raw;
    }
    static double[] ready(){
        var v=new double[H];Arrays.fill(v,Double.NaN);v[0]=v[1]=.2;return v;
    }
    static final class Rig {
        final Log log=new Log();
        final WindowContestR24 trainer;
        int row=100;
        Rig(boolean context){trainer=new WindowContestR24(10000,log,context);}
        double[] predict(boolean condition,int answer){
            var issued=new Forecast();var matrix=sample(condition);
            trainer.post(issued,matrix,ready(),row);
            var original=matrix.aggregate.clone();
            trainer.remember(row,issued,answer,matrix.aggregate);
            assertArrayEquals(original,matrix.aggregate,0.);
            for(int i=0;i<H;i++){
                trainer.change(row,i,1);
                if(row>=MARKS[i])trainer.change(row-MARKS[i],i,-1);
            }
            row++;return original;
        }
    }
    @Test public void selectiveSetMassIsConservedAndSharedResultsDoNotTeachPreference(){
        var r=new Rig(true);
        for(int i=0;i<100;i++){
            assertArrayEquals(sample(true).aggregate,r.predict(true,i%2==0?0:7),0.);
        }
        assertEquals(0,r.log.exclusive);assertEquals(0,r.log.ready);
        assertEquals(0,r.trainer.support(0,0,1));
        r.predict(true,2);
        var next=r.predict(true,3);
        assertTrue(next[2]>next[3]);assertEquals(next[2],-next[3],1.e-14);
        assertEquals(2,r.log.exclusive);assertEquals(1,r.log.ready);
        for(int j=0;j<K;j++)if(j!=2&&j!=3)assertEquals(sample(true).aggregate[j],next[j],0.);
        assertEquals(0,top(new double[K],0));
    }
    @Test public void pooledEqualityHidesOpposingConditionalDependence(){
        var a=new Rig(true);var b=new Rig(false);
        int conditional=0,pooled=0;
        for(int i=0;i<640;i++){
            boolean c=i%2==0;int result=c?2:3;
            double[] x=a.predict(c,result),z=b.predict(c,result);
            if(i>=240){
                if((top(x,0)&(1<<result))!=0)conditional++;
                if((top(z,0)&(1<<result))!=0)pooled++;
            }
        }
        assertEquals(400,conditional);assertTrue(pooled<=200);
        assertTrue(a.log.local>0);assertTrue(a.log.relative>b.log.relative);
        assertEquals(100,a.trainer.support(0,0,1));
        assertEquals(50,a.trainer.support(0,1,1));
        assertEquals(50,a.trainer.support(0,2,1));
        assertEquals(10,a.trainer.support(0,0,0));
        assertEquals(360,a.trainer.support(0,0,2));
        assertEquals(640,a.trainer.support(0,0,3));
        System.out.println("PROBE controlled exclusive mask targets "+conditional+" "+pooled+" /400 artificial only");
    }
    @Test public void respondsToReversalAndPreservesOneDenominator(){
        var r=new Rig(true);
        for(int t=0;t<360;t++)r.predict(true,2);
        assertTrue(r.predict(true,3)[2]>0.);
        for(int t=0;t<100;t++)r.predict(true,3);
        assertTrue(r.predict(true,3)[3]>0.);
        assertEquals(462,r.log.feedback);assertEquals(462,r.log.exclusive);
        assertEquals(0,r.log.several);
        assertEquals(0,r.log.neutral+r.log.ready-r.log.issued);
        var f=new Forecast();var raw=sample(true);
        System.arraycopy(raw.combined,0,raw.combined,K*2,K);
        var v=ready();v[2]=1.;
        r.trainer.post(f,raw,v,600);
        r.trainer.remember(600,f,3,raw.aggregate);
        assertEquals(463,r.log.feedback);assertEquals(463,r.log.exclusive);
        assertEquals(1,r.log.several);
    }
    @Test public void outOfOrderCreditUsesPostedConditionalEventAndItsOriginalAge(){
        var a=new WindowContestR24(1024,new Log());var x=new Forecast();var y=new Forecast();
        var u=sample(true);var v=sample(false);
        a.post(x,u,ready(),102);a.post(y,v,ready(),103);
        a.remember(103,y,3,v.aggregate);a.change(103,0,1);a.change(103,1,1);
        assertEquals(0,a.support(0,2,1));assertEquals(1,a.support(0,1,1));
        a.remember(102,x,2,u.aggregate);a.change(102,1,1);
        assertEquals(0,a.support(0,2,0));assertEquals(1,a.support(0,2,1));
        assertEquals(1,a.support(0,0,0));assertEquals(2,a.support(0,0,1));
        assertArrayEquals(new double[]{0.,0.},new double[]{u.aggregate[2],v.aggregate[3]},0.);
        assertThrows(IllegalArgumentException.class,()->a.post(x,u,ready(),104));
    }
    @Test public void eachNewRootReproducesItsOldControlAndWithholdsTheCurrentLabel(){
        var d=PathTransferR24Test.lateral(1850);int cut=961;
        var modified=d.draws.clone();
        for(int i=cut;i<d.size();i++)modified[i]=d.draws[4];
        var other=d.withDraws(modified);
        for(int i=0;i<CONTEST.length;i++){
            var law=CONTEST[i];var log=new PathMarketR24.Log();
            var x=run(d,d.draws,law,Cut.FULL,log);
            var old=run(d,d.draws,ROUTED[i],Cut.FULL,null);
            var a=run(d,d.draws,law,Cut.TRANSFER,null);
            assertArrayEquals(old,a,0.);
            var ranked=run(d,d.draws,law,Cut.RANK_ONLY,null);
            assertFalse(Arrays.equals(run(d,d.draws,law,Cut.DIRECT,null),old));
            assertFalse(Arrays.equals(ranked,old));
            assertTrue(log.adoption.proposed>0);
            assertEquals(log.adoption.applied,Arrays.stream(log.adoption.ages).sum());
            if(log.adoption.applied==0)assertArrayEquals(old,x,0.);
            else assertFalse(Arrays.equals(x,old));
            for(int t=0;t<d.size();t++){
                var ref=Arrays.copyOfRange(old,t*K,(t+1)*K);Arrays.sort(ref);
                for(double[] candidate:new double[][]{ranked,x}){
                    var values=Arrays.copyOfRange(candidate,t*K,(t+1)*K);Arrays.sort(values);
                    assertArrayEquals(ref,values,0.);
                }
            }
            var y=run(other,modified,law,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(x,(cut+1)*K),Arrays.copyOf(y,(cut+1)*K),0.);
            assertFalse(Arrays.equals(x,y));
            assertTrue(log.contest.ready>100&&log.contest.exclusive>0);
            assertEquals(log.spatial.issued,log.contest.issued);
            assertEquals(log.spatial.settled,log.contest.feedback);
            assertEquals(log.contest.ready,Arrays.stream(log.contest.age).sum());
            assertEquals(2*log.contest.ready,Arrays.stream(log.contest.involved).sum());
            var p=policy(law,1,2);var prior=policy(ROUTED[i],1,2);
            assertTrue(BirthGateR27.candidateContract(p).ok);
            assertNotEquals(p.policyHash(),prior.policyHash());
            var proof=new FormulaMechanismR24(p);var ref=new FormulaMechanismR24(prior);
            assertEquals(proof.idea,ref.idea);assertNotEquals(proof.strategy,ref.strategy);
            assertTrue(CreationBudgetR31.costUnits(p,1)>CreationBudgetR31.costUnits(prior,1));
            for(int t=0;t<d.size();t++)if(!Double.isNaN(x[t*K])){
                double sum=0.;
                for(int j=0;j<K;j++){double v=x[t*K+j];assertTrue(v>0.&&v<1.);sum+=v;}
                assertEquals(1.,sum,1.e-10);
            }
        }
    }
}
