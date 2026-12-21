package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PositionFlowR24.*;

public final class FlowTreeR24Test {
    static double[] equal(){
        double[] p=new double[K];Arrays.fill(p,.1);return p;
    }
    static double[] data(){
        double[] x=new double[K*W];
        for(int i=0;i<K;i++){
            x[i]=i<5?-1.:1.;
            x[K+i]=(i<2||i>=5)?-1.:1.;
        }
        return x;
    }
    static void sum(double[] p){
        double total=0.;
        for(double a:p){assertTrue(a>0.&&a<1.);total+=a;}
        assertEquals(1.,total,3.e-12);
    }
    @Test public void growthIsProspectiveAndLossOfSupportRevokesDescendants(){
        double[] base=equal(),x=data(),p=new double[K],v=new double[K];
        var model=new FlowTreeR24(false,true);
        var flat=new FlowTreeR24(true,true);
        var f=new FlowTreeR24.Frame();var a=new FlowTreeR24.Frame();
        assertEquals(31,model.group(x,0,1023));
        assertEquals(0,model.group(x,0,31));
        assertEquals(3,model.group(x,K,31));
        int first=-1;
        for(int t=0;t<172;t++){
            model.predict(f,base,x,3,p);flat.predict(a,base,x,3,v);
            sum(p);sum(v);
            if(t==0)assertArrayEquals(base,p,0.);
            if(first<0){assertEquals(1,f.visited);assertArrayEquals(v,p,0.);}
            int y=(t&3)==3?2:t%2;
            model.learn(f,y);flat.learn(a,y);
            if(first<0&&model.selected()==0)first=t;
        }
        assertTrue(first>0&&first<30);assertEquals(0,model.selected());
        assertTrue(model.children>100&&model.deepest>1&&flat.children==0);
        assertTrue(p[0]>v[0]&&p[3]<v[3]);assertEquals(v[8],p[8],0.);
        var delayed=new FlowTreeR24.Frame();
        model.predict(delayed,base,x,3,p);
        for(int i=0;i<12&&model.removed==0;i++){
            model.predict(f,base,x,3,p);model.learn(f,8);
        }
        assertTrue(model.removed>0);
        int old=model.trained;
        model.learn(delayed,0);
        assertEquals(old,model.trained);assertTrue(model.revoked>=2);
        model.predict(f,base,x,3,p);assertArrayEquals(base,p,0.);
        assertEquals(1,f.visited);
        assertThrows(IllegalArgumentException.class,()->model.learn(f,-1));
    }
    @Test public void conditionedOddsAreNotCountsAndNeverBreakATie(){
        var model=new FlowTreeR24(false,true);var f=new FlowTreeR24.Frame();
        double[] base=equal(),x=data(),p=new double[K];
        for(int i=0;i<K;i++)base[i]=i<5?.16:.04;
        for(int t=0;t<1000;t++){
            model.predict(f,base,x,1,p);
            assertEquals(p[0],p[4],0.);assertEquals(p[5],p[9],0.);sum(p);
            model.learn(f,t%5==0?8:2);
        }
        assertEquals(-1,model.selected());
        model.predict(f,base,x,0,p);assertArrayEquals(base,p,0.);assertEquals(0,f.visited);
        assertEquals(0,model.openings);
    }
    @Test public void shuffledSchedulesRemainNormalizedUnderRecursionAndReentry(){
        var r=new Random(4911);
        var model=new FlowTreeR24(false,true);var f=new FlowTreeR24.Frame[19];
        for(int i=0;i<f.length;i++)f[i]=new FlowTreeR24.Frame();
        double[] base=equal(),x=data(),p=new double[K];int[] winner=new int[f.length];
        for(int t=0;t<3307;t++){
            int slot=t%f.length;
            if(t>100&&t%937==0)model.clear();
            if(t>=f.length)model.learn(f[slot],winner[slot]);
            int lead=(t/209)%W;
            for(int j=0;j<x.length;j++)x[j]=r.nextInt(4);
            int group=model.group(x,K*lead,1023);
            model.predict(f[slot],base,x,65535,p);sum(p);
            winner[slot]=group==0?r.nextInt(K):Integer.numberOfTrailingZeros(group);
        }
        assertTrue(model.openings>3&&model.revoked>0&&model.removed>0);
        assertEquals(3307-f.length,model.labels);
    }
}
