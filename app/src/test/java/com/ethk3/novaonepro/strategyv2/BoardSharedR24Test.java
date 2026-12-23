package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.TAG;
import static com.ethk3.novaonepro.strategyv2.BoardGrowthR24.Proposal;

public class BoardSharedR24Test {
    static void exact(double[] a,double[] b) {
        assertNotSame(a,b);
        assertEquals(a.length,b.length);
        for(int i=0;i<a.length;i++)if(Double.doubleToRawLongBits(a[i])!=Double.doubleToRawLongBits(b[i]))
            fail("different "+i+" "+a[i]+" "+b[i]);
    }
    static ArrayList<Proposal> list(boolean ordinal){
        var out=new ArrayList<Proposal>();
        for(int i=1;i<=4;i++)
            out.add(new Proposal(PolicyAstR27.leaf(TRANSPORT,TAG|i,(ordinal?TAG:0)|(i+2))));
        return out;
    }
    @Test public void chronologyAndIndependentTicketsAcrossGapsAndLateLabels(){
        var d=BoardQueueR24Test.rows(1121,true,i->i==123?1270000:i%137==5?580000:700);
        for(boolean ordinal:new boolean[]{false,true}){
            var use=list(ordinal);
            var joint=new BoardJourneyR24.Shared(d,0,ordinal);
            var a=new BoardFieldR24.Stream[2];var b=a.clone();
            for(int i=0;i<2;i++){
                a[i]=new BoardFieldR24.Stream(use.get(i).n,d);
                b[i]=new BoardFieldR24.Stream(use.get(i).n,d);b[i].movement=joint;
            }
            int issued=0;
            for(int t=0;t<d.size();t++){
                joint.advance(t);
                for(int i=1;i>=0;--i){
                    var single=a[i].advance(d.draws,t,true);var many=b[i].advance(d.draws,t,true);
                    assertSame(joint.history,b[i].journey.history);
                    assertEquals(single==null,many==null);
                    assertEquals(a[i].chosen,b[i].chosen);
                    exact(a[i].alpha,b[i].alpha);
                    if(single==null)continue;
                    issued++;
                    exact(a[i].p,b[i].p);exact(a[i].rank,b[i].rank);
                    assertArrayEquals(single.masks,many.masks);
                    exact(single.travel.basis,many.travel.basis);
                    assertNotSame(joint.design,many.travel.basis);
                    for(int k=0;k<4;k++){
                        var old=a[i].journey.bank[k];var next=b[i].journey.bank[k];
                        exact(old.normal,next.normal);exact(old.rhs,next.rhs);
                        assertEquals(old.updates,next.updates);
                    }
                }
            }
            assertTrue(joint.reused>500);
            assertEquals(issued,joint.computed+joint.reused);
            assertNotSame(b[0].journey.bank[1],b[1].journey.bank[1]);
            assertThrows(IllegalStateException.class,()->joint.advance(0));
            assertThrows(IllegalStateException.class,()->joint.verify(d,d.size()-1,!ordinal));
            assertThrows(IllegalStateException.class,()->joint.verify(d,d.size()-2,ordinal));
            assertThrows(IllegalStateException.class,()->joint.verify(d.withDraws(d.draws),d.size()-1,ordinal));
        }
    }
    static void verify(BoardRaceR24.Lane before,BoardRaceR24.Lane after){
        if(before==null){assertNull(after);return;}
        assertNotNull(after);
        assertArrayEquals(before.submitted,after.submitted);
        for(int i=0;i<2;i++){
            assertEquals(before.band[i].report(),after.band[i].report());
            assertEquals(before.band[i].score,after.band[i].score,0.);
        }
    }
    @Test public void identicalProposalOrderTrainingEvidenceAndOutOfFitActions(){
        var d=BoardFieldR24Test.moving(1511,560,7,8,4);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
            int end=c.split.trainTo,start=end/4,freeze=2*end/3,cut=5*end/6;
            for(boolean ordinal:new boolean[]{false,true}){
                var before=list(ordinal);var after=list(ordinal);
                for(var q:before)BoardRaceR24.measure(g,q,start,freeze,cut,end,8);
                BoardRaceR24.train(g,after,start,freeze,cut,end,8,3L<<20);
                for(int i=0;i<after.size();i++){
                    var a=before.get(i);var b=after.get(i);
                    assertEquals(a.train,b.train);assertEquals(a.training,b.training);
                    assertArrayEquals(a.count,b.count);
                    exact(a.gain,b.gain);
                    verify(a.fixed,b.fixed);verify(a.lane,b.lane);
                }
                assertThrows(IllegalArgumentException.class,()->BoardRaceR24.train(g,after,start,freeze,cut,end,8,3L<<20));
                assertThrows(IllegalArgumentException.class,()->BoardRaceR24.train(g,list(ordinal),start,freeze,cut,end+1,8,3L<<20));
            }
        }
    }
}
