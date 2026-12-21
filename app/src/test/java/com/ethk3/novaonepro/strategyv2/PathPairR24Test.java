package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PathPairR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

public final class PathPairR24Test {
    static Trace rows(int n){
        var v=new Trace(n,0,n,4,1);
        for(int j=0;j<n;j++){
            v.act[j]=true;v.skipped[j]=false;
            v.k3[3*j]=1;v.k3[3*j+1]=2;v.k3[3*j+2]=3;
        }
        return v;
    }
    @Test public void sharedCalendarAndChangedScheduleHaveSeparatePayoffs(){
        var x=rows(300);var y=rows(300);
        for(int i=0;i<300;i++){
            switch(i%6){
                case 0:x.k3[3*i+2]=5;x.hit[i]=1;break;
                case 1:y.k3[3*i+2]=7;y.hit[i]=1;break;
                case 2:x.act[i]=false;break;
                case 3:y.act[i]=false;break;
                case 4:x.act[i]=false;x.hit[i]=y.hit[i]=1;break;
                case 5:x.skipped[i]=true;break;
            }
        }
        var p=new PathPairR24(x,y,0,300);
        assertEquals(250,p.a.valid+p.b.valid);
        assertEquals(Arrays.asList(100,100,50,50),p.picks());
        assertEquals("TIMING",p.diagnosis());
        assertEquals(-3450,p.gain());assertEquals(net(150,50)-net(200,100),p.gain());
        var s=p.record();var clone=PathPairR24.read(JsonR27.parse(JsonR27.write(s)));
        assertEquals(s,clone.record());
        s.set(2,12345);
        assertThrows(IllegalStateException.class,()->PathPairR24.read(s));
    }
    @Test public void rankingCollapseAndReversalAreDifferentQuestions(){
        var x=rows(300);var y=rows(300);
        for(int i=0;i<300;i++)if(i%10==0){
            x.k3[3*i+2]=8;y.hit[i]=1;
        }
        assertEquals("RANK",new PathPairR24(x,y,0,300).diagnosis());
        for(int i=0;i<150;i+=10){x.hit[i]=1;y.hit[i]=0;}
        var z=new PathPairR24(x,y,0,300);
        assertEquals("REVERSAL",z.diagnosis());assertEquals(0,z.gain());
        assertEquals(0,z.a.timing());assertEquals(-z.b.rank(),z.a.rank());
        assertEquals("INSUFFICIENT",new PathPairR24(x,y,250,300).diagnosis());
        assertThrows(IllegalStateException.class,()->new PathPairR24(x,rows(301),0,300));
    }
    @Test public void delayedResultsCannotEarnFeedbackAtTheCloseOfAWindow(){
        var d=StateMatchR24Test.data(500,0,false,50,-1);
        var v=rows(480);
        v.hit[449]=1;
        assertFalse(d.recordedDrawKnownByR341(449,d.causal.before(480)));
        assertEquals(1,mask(d,240,480,v));
        assertTrue(v.skipped[449]);assertFalse(v.skipped[450]);
        assertFalse(v.skipped[448]);assertEquals(-1,v.signature(449));
        assertEquals(1,mask(d,240,480,v));
        var complete=rows(500);
        // The delayed label arrives 1.201 s after the last observed
        // draw. It is now known for a later research cut, never backdated.
        assertTrue(d.recordedDrawKnownByR341(449,d.causal.before(500)));
        assertEquals(0,mask(d,240,500,complete));
        assertFalse(complete.skipped[449]);assertTrue(v.skipped[449]);
        assertThrows(IllegalStateException.class,()->mask(d,240,500,v));
    }
}
