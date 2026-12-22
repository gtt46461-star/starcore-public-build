package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.CooperativeContinuationR26;
import com.ethk3.novaonepro.strategyv2.ReplayDatasetR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public final class AtomReplayPrefixR24Test {
    @Test public void aChunkCanBePreemptedAndNoPartialRowIsPublished()throws Exception{
        var d=ReplayDatasetR27.synthetic(540,72138,null);
        AtomicInteger checks=new AtomicInteger();
        try(var task=new CooperativeContinuationR26<>("r24-preempt-replay",()->AtomReplayR27.buildLegacy(d,455,512),
                ()->checks.incrementAndGet()%9==0,null,System::nanoTime)){
            int pauses=0;
            for(;;){
                var slice=task.slice(200);
                assertNull(slice.error);
                if(slice.done){
                    assertTrue(pauses>0);
                    assertEquals(57,slice.result.rows());
                    var reference=AtomReplayR27.buildLegacy(d,455,512);
                    for(int i=0;i<57;i++){
                        assertArrayEquals(reference.values[i],slice.result.values[i],0.);
                        assertArrayEquals(reference.present[i],slice.result.present[i]);
                    }
                    break;
                }
                assertNull(slice.result);assertTrue(++pauses<300);
            }
        }
    }
    @Test public void freshIndependentPriorAndShiftedWindowMatchEverySlot(){
        var d=ReplayDatasetR27.synthetic(930,871,null);
        for(int end:new int[]{26,151,484,927}){
            var batch=AtomReplayR27.build(d,end-5,end);
            for(int t=end-5;t<end;t++){
                int start=Math.max(0,t-480);
                var h=new ArrayList<Models.Draw>();
                for(int j=start;j<t;j++)h.add(AtomReplayR27.draw(d,j));
                var profile=HistoricalStrategyInventionR908.Profile.from(h);
                String hash=StatsR27.sha256(d.issues[start]+"|"+d.issues[t-1]+"|"+(t-start));
                for(int p=1;p<=10;p++){
                    int i=(t-end+5)*10+p-1;
                    assertEquals(p,batch.position[i]);assertEquals(t,batch.periodRow[i]);
                    if(t<24){assertNull(batch.values[i]);assertNull(batch.present[i]);continue;}
                    int[] k=AtomReplayR27.top3(d,start,t,p);
                    var act=new V51Models.PositionAction(p,k[0],k[1],k[2],0,.3,0,0,0,0,0,new double[0],
                            "R27_REPLAY_ROTATING_TOP3_120",1,"");
                    var expected=GenesisAtomicWorldR920.materializeObserved(profile,act,h.size(),hash,0L);
                    assertTrue(Arrays.equals(expected.values,batch.values[i]));
                    assertArrayEquals(expected.present,batch.present[i]);
                    assertArrayEquals(k,batch.k3[i]);
                    assertEquals(d.draws[t][p-1],batch.actual[i]);
                    for(int j=180;j<200;j++)assertFalse(batch.present[i][j]);
                }
            }
        }
    }
    @Test public void futureDrawCanChangeLabelButNotInputs(){
        var d=ReplayDatasetR27.synthetic(706,602,null);
        var baseline=AtomReplayR27.build(d,698,701);
        for(int i=700;i<d.size();i++){
            int tmp=d.draws[i][0];d.draws[i][0]=d.draws[i][1];d.draws[i][1]=tmp;
        }
        var altered=AtomReplayR27.build(d,700,701);
        assertNotEquals(baseline.actual[20],altered.actual[0]);
        for(int i=0;i<10;i++){
            assertArrayEquals(baseline.values[i+20],altered.values[i],0.);
            assertArrayEquals(baseline.present[i+20],altered.present[i]);
            assertArrayEquals(baseline.k3[i+20],altered.k3[i]);
        }
    }
}
