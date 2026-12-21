package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.HankelProgramR24.Cut;
import static com.ethk3.novaonepro.strategyv2.HankelProgramR24Test.*;
import static com.ethk3.novaonepro.strategyv2.HankelTraceR24.TERMS;

/** Synthetic response experiment only. First induce a form, then use
 * permutations outside either contrast during the initial examination.
 * Only later outcomes support (or fail to support) that learned form. */
public final class HankelExtensionR24Test {
    private static void neutral(int[] label,int[] s){
        for(int i=0;i<N;i++)label[i]=1+s[i<6?(i+2)%6:6+(i-6+2)%4];
    }
    static int direction(double v){return v>=0.?1:-1;}
    enum Response {INDEPENDENT_CHANNEL,LOCKED_PAIR,OFF_CONTRAST}
    static HankelProgramR24 exam(Response phase,int gap,int late){
        boolean activate=phase==Response.INDEPENDENT_CHANNEL;
        int n=244;
        var d=RankSurfaceR24Test.data(n,gap,late,86,-1,false);
        var clock=new OrbitSpectrumR24.Clock(d);
        var p=new HankelProgramR24(false,1,n,Cut.FULL);
        var q=new HankelProgramR24(false,1,n,Cut.NO_EXTENSION);
        var r=new Random(19663);
        int[][] labels=new int[n][N];var past=new int[n];
        double[] history=new double[TERMS];
        HankelProgramR24.Layer first=null;
        int moved=0,edits=0,gains=0,losses=0;
        for(int t=0;t<n;t++){
            boolean reset=clock.advance(t);
            p.receive(clock,labels,reset);q.receive(clock,labels,reset);
            var a=new double[CELLS];var b=a.clone();
            var symbols=input(r,a,b);
            var x=new double[N];var y=x.clone();
            p.issue(t,a,b,x,0);q.issue(t,a,b,y,0);
            if(p.continued==0){
                assertArrayEquals(p.rows+"/"+q.rows,x,y,0.);
                assertEquals(p.rows,q.rows);assertEquals(p.attempts,q.attempts);
            }else if(!Arrays.equals(x,y))moved++;
            if(first==null&&p.trial!=null)first=p.trial;
            if(t<=TERMS){
                past[t]=sign(r);
                result(labels[t],symbols,t<2?sign(r):past[t-1]*past[t-2],past[t]);
            }else if(phase!=Response.OFF_CONTRAST&&t>2*TERMS&&first!=null){
                p.tape.read(history);
                double z=first.mode.value(history,history);
                result(labels[t],symbols,direction(z*first.mode.first),activate?sign(r):direction(z*first.mode.second));
            }else neutral(labels[t],symbols);
            if(p.continued>0&&Double.isFinite(x[0])&&Double.isFinite(y[0])){
                if(AllocationExchangeR24.mask(x,new int[N])!=AllocationExchangeR24.mask(y,new int[N]))edits++;
                int u=hit(x,labels[t][0]),v=hit(y,labels[t][0]);
                if(u>v)gains++;if(v>u)losses++;
            }
            if(!activate&&p.depth>0)assertNotSame(first,p.stack[0]);
            p.verify();q.verify();
        }
        System.out.println("CONTROLLED_EXTENSION "+phase+" changed="+edits+" gain="+gains+" loss="+losses+" gap="+gap+" late="+late
                +" selected="+p.continued+" moved="+moved+" extra="+p.additional+" stored="+p.parked
                +" void="+p.invalidated+" expired="+p.exhausted+" rejected="+p.adverse+" active="+p.depth);
        assertNotNull(first);assertTrue(p.parked>0&&p.additional>0);
        assertEquals(0,q.parked);assertEquals(0,q.additional);assertEquals(0,q.continued);
        if(activate&&gap<0){
            assertEquals(1,p.continued);assertSame(first,p.stack[0]);assertTrue(moved>0&&edits>0);
            assertEquals(0,q.paid);
        }else assertEquals(0,p.continued);
        return p;
    }
    @Test public void earnedExtensionNeverBorrowsTrainingCredit(){
        var yes=exam(Response.INDEPENDENT_CHANNEL,-1,-1);
        var no=exam(Response.OFF_CONTRAST,-1,-1);
        var redundant=exam(Response.LOCKED_PAIR,-1,-1);
        // A repeated off-contrast permutation is itself learnable. The
        // unsuccessful branch must expire, not veto a different birth.
        assertEquals(1,no.exhausted);assertEquals(0,no.continued);assertTrue(no.paid>0);
        assertEquals(1,redundant.exhausted);assertEquals(0,redundant.paid);assertTrue(yes.terms>0);
    }
    @Test public void lateReceiptsAndSegmentBreakNeverReviveAnOldBranch(){
        var gap=exam(Response.OFF_CONTRAST,162,145);
        assertTrue(gap.invalidated>0&&gap.cleared>0);assertEquals(0,gap.paid);
        var late=exam(Response.INDEPENDENT_CHANNEL,-1,145);
        assertTrue(late.delayed>0&&late.stale>0);
    }
}
