package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.CircuitPolicyR24Test.*;

public final class CircuitDiscoveryR24Test {
    // Independent dense reference, including the row and column
    // means of the entrywise product.
    static double[][] multiply(double[][] a,double[][] b,boolean transpose){
        double[][] c=new double[K][K];
        for(int i=0;i<K;i++)for(int j=0;j<K;j++)for(int k=0;k<K;k++)c[i][j]+=(transpose?a[k][i]:a[i][k])*b[k][j];
        return c;
    }
    static double[][] center(double[][] a){
        var p=new double[K][K];for(int i=0;i<K;i++){
            Arrays.fill(p[i],-1./K);p[i][i]+=1.;
        }
        return multiply(multiply(p,a,false),p,false);
    }
    @Test public void backwardContractionsEqualDenseResidualsForAllFourProducts(){
        var d=planted(245,174,9127,245,135,9,0);
        var clock=new Clock(d);var frame=new RelationFrameR24();
        var adj=new RelationAdjointR24();int[] answer=new int[K];
        int tested=0,late=0;
        for(int t=0;t<d.size();t++){
            clock.advance(t);
            if(!frame.load(clock,sample(),false))continue;
            frame.answer(d.draws[t],answer);adj.observe(frame.root,answer);
            for(int q:new int[]{2,4+REVERSE,5+STRIDE,7+STRIDE+REVERSE}){
                if(!adj.read(clock,q,frame.toSlot))continue;
                int first=clock.anchor,step=lag(q)*((q&STRIDE)==0?1:t-first);
                assertTrue(clock.time.visible(first-step));assertTrue(clock.time.visible(first-2*step));
                double[][] a=new double[K][K],b=new double[K][K];
                for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                    int at=(q&REVERSE)==0?i:j,slot=(q&REVERSE)==0?j:i;
                    int digit=d.draws[first][slot];
                    a[i][j]=frame.root[K*i+j];
                    b[i][j]=(d.draws[first-step][at]==digit?1.:0.)-(d.draws[first-2*step][at]==digit?1.:0.);
                }
                double[][] p=multiply(a,b,false),r=multiply(b,a,false),u=new double[K][K];
                for(int i=0;i<K;i++)for(int j=0;j<K;j++){r[i][j]=p[i][j]-r[i][j];u[i][j]=a[i][j]*b[i][j];}
                var all=new double[][][]{p,r,center(u),multiply(b,p,true)};
                adj.contract(frame.root);tested++;if(t-first>1)late++;
                for(int k=0;k<4;k++){
                    double sum=0.;
                    for(int i=0;i<K;i++){
                        double v=all[k][i][answer[i]];
                        assertEquals(v,adj.scores[k][i],1.e-12);sum+=v;
                    }
                    assertEquals(sum,adj.total[k],1.e-11);
                }
            }
        }
        assertTrue(tested>300&&late>0);
    }
    static CircuitDiscoveryR24 find(ReplayDatasetR27 d,int end,long seed){
        var x=new CircuitDiscoveryR24(d,0,end,0);x.search(seed);
        assertTrue(x.fitRows>0&&x.transferRows>0&&x.trials>=x.eligible);
        assertNotNull(x.best);return x;
    }
    @Test public void induceAPathFromOnlyTheDisclosedPrefixThenExtendThatExpression(){
        int n=1380,stop=814;
        var d=planted(n,n,646,n,-1,-1,0);
        var a=find(d,stop,0);var b=find(planted(n,n,646,stop,-1,-1,0),stop,0);
        assertEquals(JsonR27.write(a.proof()),JsonR27.write(b.proof()));
        System.out.println("PROBE_DISCOVERY SYNTHETIC "+JsonR27.write(a.proof()));
        assertEquals(2,count(a.best.program));
        assertEquals(sample(),a.best.program);
        assertTrue(a.best.discovery>3&&a.best.transfer>3);
        var next=find(d,stop,a.best.program);
        assertEquals(3,count(next.best.program));
        assertEquals(a.best.program,next.best.program&((1L<<20)-1));
        assertNotEquals(a.proof().get("proof"),next.proof().get("proof"));
        var noProgram=new CircuitDiscoveryR24(d,0,32,0);
        noProgram.search(0);assertNull(noProgram.best);
        assertFalse(noProgram.proof().containsKey("slot"));
    }
    @Test public void proportionalInputsAreRejectedEvenWithApparentPositiveTransfer(){
        var f=new RelationAdjointR24.Fit(sample());
        for(var m:Arrays.asList(f.first,f.check)){
            m.rows=100;m.ll=50;m.lr=100;m.rr=200;
            m.z=10;m.zz=30;
        }
        assertFalse(f.solve(200));
        f.first.lr=0;f.first.z=0.;f.first.zz=0.;
        assertFalse(f.solve(200));
    }
}
