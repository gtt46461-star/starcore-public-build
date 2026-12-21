package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CircuitResponseR24.*;
import static com.ethk3.novaonepro.strategyv2.CircuitElectionR24Test.ticket;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;

public final class CircuitResponseR24Test {
    static Note score(CircuitResponseR24 r,int a,int b,boolean additive){
        var n=new Note();n.epoch=r.epoch;n.paired=true;
        outer(n,new double[]{1.,a,0.,0.,0.},new double[]{1.,b,0.,0.,0.},additive);
        r.issue(n);return n;
    }
    @Test public void aCrossTermWithZeroMarginalEffectMustStillEarnItsOwnLaterEvidence(){
        var r=new CircuitResponseR24();var raw=new CircuitResponseR24();
        var left=ticket(0);var right=ticket(3);var random=new Random(7812);
        int positive=0,negative=0,paid=0,flat=0;
        for(int turn=0;turn<144;turn++){
            var q=Arrays.asList(0,1,2,3);Collections.shuffle(q,random);
            for(int j:q){
                int a=(j&1)==0?1:-1,b=(j&2)==0?1:-1;
                int y=a==b?3:0;
                Note probe=score(r,a,b,false),linear=score(raw,a,b,true);
                boolean choose=r.grade(probe,false)>0.;
                if(turn<2)assertFalse(choose);
                if(turn>=20){
                    if(probe.selected){if(a==b)positive++;else negative++;}
                    if(raw.grade(linear,false)>0.)flat++;
                    if(choose)paid++;
                }
                assertTrue(r.accept(probe,left,right,y,false,choose));
                assertTrue(raw.accept(linear,left,right,y,false,false));
            }
        }
        assertTrue(positive>200&&negative==0&&paid>200);assertEquals(0,flat);
        assertEquals(r.won,r.opened);assertTrue(r.won>paid);r.facts();
        var held=score(r,1,1,false);int epoch=r.epoch;
        for(int i=0;i<50&&r.epoch==epoch;i++)r.accept(score(r,-1,-1,false),left,right,0,false,false);
        assertTrue(r.epoch>epoch);assertEquals(0.,r.grade(held,false),0.);
        assertFalse(r.accept(held,left,right,3,false,false));
    }
    @Test public void fullPrecisionInvertsTheBatchOfIssuedConditionalCurvatures(){
        var r=new CircuitResponseR24();
        var rng=new Random(3124);
        var p=new double[DIM][DIM];
        for(int j=0;j<DIM;j++)p[j][j]=1.;
        var queue=new ArrayList<Note>();
        for(int i=0;i<75;i++){
            var n=new Note();
            for(int j=0;j<DIM;j++)n.x[j]=rng.nextGaussian();
            r.fit.issue(n);queue.add(n);
            if(i%5!=4)continue;
            Collections.shuffle(queue,rng);
            for(var h:queue){
                r.fit.accept(h,rng.nextBoolean()?1:0);
                for(int s=0;s<DIM;s++)for(int t=0;t<DIM;t++)
                    p[s][t]+=h.probability*(1.-h.probability)*h.x[s]*h.x[t];
            }
            queue.clear();
        }
        for(int s=0;s<DIM;s++)for(int t=0;t<DIM;t++){
            double v=0.;
            for(int j=0;j<DIM;j++)v+=p[s][j]*r.fit.inverse[j][t];
            assertEquals(s==t?1.:0.,v,1.e-12);
        }
    }
    @Test public void theActualClosedWalkChangesWhenAContestedSlotMoves(){
        var d=CircuitPolicyR24Test.planted(196,196,1124,196,-1,7,0);
        var r=new CircuitResponseR24();
        var clock=new Clock(d);var frame=new RelationFrameR24();
        var x=new double[CELLS*RelationFrameR24.WIDTH];
        var a=ticket(0);var b=ticket(3);var c=ticket(6);
        int changed=0;
        for(int i=0;i<d.size();i++){
            clock.advance(i);
            if(!frame.load(clock,CircuitPolicyR24Test.sample(),false))continue;
            var p=new Note();var q=new Note();var same=new Note();frame.features(x);
            r.encode(p,x,a,b,2,false);r.encode(q,x,a,c,2,false);
            r.encode(same,x,a,a,2,false);assertFalse(same.paired);
            assertTrue(p.paired&&q.paired);
            if(!Arrays.equals(p.x,q.x))changed++;
            assertFalse(r.accept(p,a,b,8,false,false));
        }
        assertTrue(changed>100);assertEquals(0,r.decisive);assertEquals(0,r.opened);
    }
}
