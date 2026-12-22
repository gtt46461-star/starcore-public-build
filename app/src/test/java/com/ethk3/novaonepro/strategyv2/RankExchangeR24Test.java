package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;

public final class RankExchangeR24Test {
    @Test public void weakSupportKeepsClockAndOldGainsEventuallyExpire(){
        int size=PairedTransportR24.SIZE,h=PairedTransportR24.H;
        var history=new RankExchangeR24(size);
        double[] focus=new double[h];focus[1]=1.;
        int[] positive=new int[h],negative=new int[h];
        boolean entered=false,reversed=false;
        int type=RankExchangeR24.lane(7,11,11,7);
        for(int t=0;t<size*2+21;t++){
            for(int k=0;k<h;k++){
                int age=PairedTransportR24.span(k),drop=t-age-1;
                if(drop>=0)history.expire(k,drop%size);
            }
            if(t>0){
                int index=t-1;
                boolean gain=index%200<100;
                history.settle(index%size,1,type,7,11,gain?3:2);
            }
            for(int k=0;k<h;k++){
                assertEquals(0,history.benefit[k][1]);
                assertEquals(0,history.cost[k][2]);
                positive[k]=history.benefit[k][type];negative[k]=history.cost[k][type];
                assertEquals(Math.min(t,PairedTransportR24.span(k)),positive[k]+negative[k]);
            }
            boolean act=RankExchangeR24.admit(focus,positive,negative);
            if(t<4)assertFalse(act);
            if(t%200==100){assertTrue(act);entered=true;}
            if(t>0&&t%200==0){assertFalse(act);reversed=true;}
        }
        assertTrue(entered&&reversed);
        history.clear();
        for(var v:history.benefit)assertArrayEquals(new int[3],v);
        for(var v:history.cost)assertArrayEquals(new int[3],v);
        history.settle(4,11,2,7,11,3);
        assertEquals(0,history.benefit[0][2]);assertEquals(1,history.benefit[1][2]);
        history.settle(5,1,2,7,11,0);
        assertEquals(1,history.benefit[1][2]); // Both choices hit, no advantage.
    }
    @Test public void minimalRankEditsPreserveEveryMassAndRejectUnidentifiedAssignments(){
        double[] full={.25,.16,.13,.11,.10,.08,.07,.05,.03,.02};
        double[] q=full.clone(),out=new double[K];int masks=0;
        for(int mask=0;mask<1024;mask++){
            if(Integer.bitCount(mask)!=3||mask==7)continue;
            assertTrue(RankExchangeR24.exchange(full,0,q,out,7,mask));masks++;
            assertEquals(mask,top(out));
            for(int j=0;j<K;j++)if((((mask^7)>>>j)&1)==0)assertEquals(full[j],out[j],0.);
            int[] order=new int[K];ReplayEvaluatorR27.top3(out,order);
            assertEquals(full[0]+full[1]+full[2],out[order[0]]+out[order[1]]+out[order[2]],0.);
            Arrays.sort(out);
            for(int j=0;j<K;j++)assertEquals(full[K-1-j],out[j],0.);
        }
        assertEquals(119,masks);
        q[3]=q[4];
        assertFalse(RankExchangeR24.exchange(full,0,q,out,7,25));assertArrayEquals(full,out,0.);
        assertEquals(-1,RankExchangeR24.lane(7,7,7,11));
        assertEquals(1,RankExchangeR24.lane(7,11,13,13));
        assertEquals(2,RankExchangeR24.lane(7,11,13,14));
    }
    @Test public void projectionFindsAnInteractionNotDetectableByEitherSignAlone(){
        var stats=new ContrastBasisR24();
        var q=new ContrastBasisR24.Design();
        Arrays.fill(q.p,.1);
        // Crossed signs cancel exactly. Their product does not.
        for(int k=0;k<8;k++){
            int a=(k&1)==0?1:-1,b=(k&2)==0?1:-1;
            int off=k*ContrastBasisR24.N;
            q.x[off+1]=a;q.x[off+6]=b;q.x[off+7]=a*b;
        }
        double[] record=new double[ContrastBasisR24.CELLS],p=new double[K];
        var fit=new ContrastBasisR24.Projection();
        fit.fit(stats);fit.predict(q,p,0);assertArrayEquals(q.p,p,0.);
        for(int tick=0;tick<2048;tick++){
            int y=(tick&1)*3+((tick>>1)&1)*4;
            q.record(record,0,y);stats.move(record,0,1);
        }
        fit.fit(stats);fit.predict(q,p,0);
        assertEquals(1<<7,fit.mask);assertEquals(7,fit.first);
        assertEquals(1.,Arrays.stream(p).sum(),1.e-12);
        assertTrue(p[0]>p[1]&&p[3]>p[2]);
        assertTrue(p[0]>.1&&p[1]<.1);
        for(int tick=0;tick<2048;tick++){
            int y=(tick&1)*3+((tick>>1)&1)*4;
            q.record(record,0,y);stats.move(record,0,-1);
        }
        fit.fit(stats);fit.predict(q,p,0);assertEquals(0,fit.mask);assertArrayEquals(q.p,p,0.);
    }
}
