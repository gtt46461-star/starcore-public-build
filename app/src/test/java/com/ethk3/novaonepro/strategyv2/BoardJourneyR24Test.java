package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24Test.*;

/** Constructed data test visibility, joint dependence and invariants only. */
public final class BoardJourneyR24Test {
    private static final int[] I={1,2,3,4,5,6,7,8,9,10};
    static int[] swap(int[] a,int i,int j){
        int[] v=a.clone();int u=v[i];v[i]=v[j];v[j]=u;return v;
    }
    static int[] path(int[] a,int[] b){
        int[] v=new int[K];
        for(int i=0;i<K;i++){
            int k=0;
            while(a[i]!=b[k])k++;
            v[i]=k;
        }
        return v;
    }
    static void compare(History history,ReplayDatasetR27 d,int t){
        var v=d.draws;
        var query=path(v[t-2],v[t-1]);
        for(int h=0;h<H;h++){
            var w=history.windows[h];
            double[] oracle=new double[400],actual=new double[400];
            int n=0;
            for(int j=Math.max(2,t-WIDTH[h]);j<t;j++){
                boolean eligible=d.consecutive(t,t-j+2);
                for(int i=j-2;i<=j;i++)eligible&=d.legacyIdentityR31||d.recordedDrawKnownByR341(i,d.causal.before(t));
                if(!eligible)continue;
                var a=path(v[j-2],v[j-1]);var b=path(v[j-1],v[j]);n++;
                int m=-1;
                for(int r=0;r<K;r++)if(a[r]==query[r])m++;
                for(int i=0;i<K;i++)for(int k=0;k<K;k++){
                    int z=4*(k*K+v[t-1][i]-1);
                    double x=a[i]==k?.9:-.1,y=b[i]==k?.9:-.1;
                    oracle[z]+=y;
                    oracle[z+1]+=(b[a[i]]==k?1:0)-(a[b[i]]==k?1:0);
                    oracle[z+2]+=m*x-(query[i]==k?.9:-.1)/9.;
                    oracle[z+3]+=m*y;
                }
            }
            assertEquals(n,w.count);
            for(int k=0;k<400&&n!=0;k++)oracle[k]/=Math.sqrt(n);
            w.features(movement(v[t-2],v[t-1]),v[t-1],actual,0);
            assertArrayEquals(oracle,actual,1e-9);
        }
    }
    @Test public void everyCellMatchesAnIndependentThreeDrawOracleIncludingExpiryAndRestarts(){
        var d=ReplayDatasetR27.synthetic(4241,4836113,null);
        var h=new History();
        for(int t=0;t<d.size();t++){
            h.advance(d,t);
            if(Arrays.binarySearch(new int[]{2,3,12,13,102,103,1002,1003,4098,4099,4240},t)<0)continue;
            compare(h,d,t);
            var restored=new History();restored.advance(d,t);compare(restored,d,t);
        }
        assertEquals(4096,h.windows[3].count);
    }
    @Test public void neverBridgesMissingIssuesAndLateArrivalsEnterOnlyAfterPublication(){
        var d=BoardQueueR24Test.rows(1367,true,i->i==123?1270000:i%137==5?580000:700);
        var s=new BoardFieldR24.Stream(PolicyAstR27.leaf(TRANSPORT,TAG,0),d);
        for(int t=0;t<d.size();t++){
            s.advance(d.draws,t,true);
            if(t>=2&&Arrays.binarySearch(new int[]{124,128,144,145,146,179,180,181,182,270,760,1366},t)>=0)
                compare(s.journey.history,d,t);
            if(t==179||t==180||t==181)assertEquals(0,s.journey.history.windows[3].count);
        }
        assertTrue(s.journey.bank[0].updates>500);
        assertThrows(IllegalStateException.class,()->s.journey.history.advance(d,42));
    }
    @Test public void identicalSiteHistogramsStillExposeCouplingAndOrder(){
        long id=movement(I,I),a=movement(I,swap(I,0,1)),b=movement(I,swap(I,2,3));
        long both=movement(I,swap(swap(I,0,1),2,3));
        var x=new Window();var y=new Window();
        x.add(id,id,1);x.add(both,id,1);
        y.add(a,id,1);y.add(b,id,1);
        assertArrayEquals(x.flow,y.flow);assertArrayEquals(x.previous,y.previous);
        double[] f=new double[400],g=new double[400];x.features(id,I,f,0);y.features(id,I,g,0);
        assertNotEquals(f[2],g[2],1e-8);
        long c=movement(I,swap(I,1,2));x=new Window();y=new Window();
        // Identical sets of three transitions, opposite temporal orientation.
        x.add(id,a,1);x.add(a,c,1);x.add(c,id,1);
        y.add(id,c,1);y.add(c,a,1);y.add(a,id,1);
        assertArrayEquals(x.flow,y.flow);assertArrayEquals(x.previous,y.previous);
        x.features(a,I,f,0);y.features(a,I,g,0);
        boolean area=false,next=false;
        for(int i=0;i<400;i+=4){
            assertEquals(f[i],g[i],0.);assertEquals(f[i+2],g[i+2],1e-11);
            area|=Math.abs(f[i+1]-g[i+1])>1e-8;next|=Math.abs(f[i+3]-g[i+3])>1e-8;
        }
        assertTrue(area&&next);
    }
    private static BoardFieldR24.Stream stream(ReplayDatasetR27 d,int end){
        var s=new BoardFieldR24.Stream(PolicyAstR27.leaf(TRANSPORT,TAG,0),d);
        for(int t=0;t<=end;t++)s.advance(d.draws,t,true);
        return s;
    }
    @Test public void untouchedPositionDependsOnOtherPathsEvenWithSameLastHundredBoards(){
        int end=1212;
        var d=moving(1400,790,5,6,4);
        int[][] z=d.draws.clone();
        for(int t=100;t<end-100;t+=2)z[t]=swap(z[t],2,7);
        var varied=d.withDraws(z);
        for(int t=0;t<=end;t++)assertEquals(d.draws[t][0],varied.draws[t][0]);
        for(int t=end-100;t<=end;t++)assertArrayEquals(d.draws[t],varied.draws[t]);
        var a=stream(d,end);var b=stream(varied,end);
        assertTrue(a.journey.bank[2].updates>1000);
        assertArrayEquals(a.journey.history.windows[0].flow,b.journey.history.windows[0].flow);
        assertNotEquals(Arrays.toString(a.journey.history.windows[2].order),Arrays.toString(b.journey.history.windows[2].order));
        // The query and the ENTIRE first position history were held fixed.
        double change=0.;
        for(int i=0;i<10;i++)change+=Math.abs(a.p[i]-b.p[i]);
        assertTrue(change>1e-9);
        // Alter the open target and the future. The locked field is identical.
        z=d.draws.clone();
        for(int t=end;t<d.size();t++)z[t]=swap(z[t],0,9);
        var c=stream(d.withDraws(z),end);
        assertArrayEquals(a.p,c.p,0.);assertEquals(a.chosen,c.chosen);
        assertArrayEquals(a.wait.element().travel.basis,c.wait.element().travel.basis,0.);
        for(int h=0;h<H;h++){
            var p=a.journey.bank[h];assertTrue(p.updates>0);
            assertArrayEquals(p.rhs,c.journey.bank[h].rhs,0.);
            var ticket=a.wait.element();
            for(int i=0;i<K;i++){
                assertEquals(3,Integer.bitCount(ticket.masks[i]));
                double row=0.,col=0.;
                for(int j=0;j<K;j++){
                    double x=ticket.predictions[h*100+i*K+j];
                    assertTrue(Double.isFinite(x)&&x>0.);
                    row+=x;col+=ticket.predictions[h*100+j*K+i];
                }
                assertEquals(1.,row,1e-9);assertEquals(1.,col,1e-9);
            }
        }
        a.advance(d.draws,end+1,true);c.advance(c.d.draws,end+1,true);
        assertFalse(Arrays.equals(a.journey.bank[1].rhs,c.journey.bank[1].rhs));
    }
    @Test public void commonModelRelearnsThePhysicalTargetFromAllTenSites(){
        var d=moving(1451,560,7,8,4);
        var spec=contract(TRANSPORT,TAG,0);
        try(var cache=new FeatureCacheR27(d)){
            var tr=ReplayEvaluatorR27.run(spec,cache,d.draws,1,0,d.size());
            int before=0,after=0;
            for(int t=0;t<d.size();t++){
                if(tr.skipped[t])continue;
                assertTrue(tr.at(t)>=1&&tr.at(t)<=10);
                if(t>=350&&t<560&&tr.at(t)==8)before++;
                if(t>=1200&&tr.at(t)==9)after++;
            }
            assertTrue("old target "+before,before>100);assertTrue("new target "+after,after>120);
        }
    }
    @Test public void taggedModelsCanBeRebuiltWithoutBorrowingUnmodifiedIdentities(){
        var old=contract(TRANSPORT,0,0);var model=contract(TRANSPORT,TAG,0);
        assertTrue(valid(model.ast));assertEquals(3,need(model.ast));
        assertFalse(valid(PolicyAstR27.leaf(POOL,TAG,1)));
        assertFalse(valid(PolicyAstR27.leaf(TRANSPORT,0,TAG)));
        assertTrue(BoardScalePathR24.active(PolicyAstR27.leaf(TRANSPORT,TAG,TAG)));
        assertFalse(valid(PolicyAstR27.leaf(RELATION,TAG,0)));
        assertFalse(valid(PolicyAstR27.leaf(RELATION,TAG|5,32)));
        assertNotEquals(model.policyHash(),old.policyHash());
        assertEquals(model.policyHash(),PolicySpecR27.parse(model.fullJson()).policyHash());
        assertFalse(old.fullJson().contains(ABI));assertTrue(model.fullJson().contains(ABI));
        assertEquals(0,arms(old.ast));assertEquals(1,arms(model.ast));
        int r=extend(TAG,5);assertEquals(TAG|5,r);assertEquals(6,depth(r));assertEquals(1,symbols(r));
        assertEquals(-1,extend(r,-5));assertEquals(5,raw(r));
        int full=TAG;
        for(int i=1;i<=5;i++)full=extend(full,i);
        assertEquals(-1,extend(full,6));
        assertEquals(TAG|6,BoardGrowthR24.grow(full,6));
        var child=BoardBlendR24.contest(model.ast,contract(TRANSPORT,r,0).ast);
        assertTrue(valid(child));assertEquals(2,arms(child));assertEquals(6,need(child));
        assertEquals(1,arms(BoardBlendR24.contest(old.ast,model.ast)));
    }
}
