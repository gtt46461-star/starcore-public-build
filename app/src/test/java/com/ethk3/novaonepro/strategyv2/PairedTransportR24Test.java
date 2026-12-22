package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24Test.*;
import static com.ethk3.novaonepro.strategyv2.MatrixWarmR24Test.*;

/** Algebraic and synthetic tests only. No endpoints or real-history credit. */
public class PairedTransportR24Test {
    static int triple(double[] x,int t){
        return Double.isFinite(x[K*t])?top(Arrays.copyOfRange(x,K*t,K*t+K)):0;
    }

    // Independent O(n^2) oracle. Count exact event-time support by reading
    // the two raw programs, without the rolling fitter, queue or fitted weights.
    static boolean supported(ReplayDatasetR27 d,int t,double[] a,double[] b){
        if(!Double.isFinite(a[t*K])||!Double.isFinite(b[t*K]))return false;
        int from=t;
        while(from>0&&d.ordinals[from]-d.ordinals[from-1]==1)from--;
        for(int w:new int[]{10,100,360,1000,4000,8000}){
            if(w>t-from)break;
            int n=0;
            for(int s=t-w;s<t;s++){
                if(!Double.isFinite(a[s*K])||!Double.isFinite(b[s*K]))continue;
                if(!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(s,d.causal.before(Math.min(t,s+128))))continue;
                n++;
            }
            if(n>=10&&n*2>=w)return true;
        }
        return false;
    }
    @Test public void restrictedAndFullTrackTheirOwnSeriesBeforeAnySelection(){
        paired(false);paired(true);
    }
    private static void paired(boolean late){
        int n=1540;
        var d=late?ReceiptMatrixR24Test.mixed(n,433,-1,217):ReplayDatasetR27.synthetic(n,217,null);
        var f=new SwitchTreeR24Test.Fixture(n,193);
        Arrays.fill(f.b,1910,2000,Double.NaN);
        var full=run(INNOVATION,d,f.a,f.b,d.draws,n,Cut.FULL,null);
        var linear=run(INNOVATION,d,f.a,f.b,d.draws,n,Cut.LINEAR,null);
        assertFalse(Arrays.equals(full,linear));
        assertArrayEquals(full,run(PAIRED,d,f.a,f.b,d.draws,n,Cut.QUADRATIC,null),0.);
        assertArrayEquals(linear,run(PAIRED,d,f.a,f.b,d.draws,n,Cut.LINEAR,null),0.);
        var pool=run(PAIRED,d,f.a,f.b,d.draws,n,Cut.CLASS_ONLY,null);
        var log=new Audit();var adaptive=run(PAIRED,d,f.a,f.b,d.draws,n,Cut.FULL,log);
        int count=0;
        for(int t=0;t<n;t++){
            boolean eligible=supported(d,t,full,linear);
            if(eligible){
                double[] expected=new double[K];
                for(int j=0;j<K;j++)expected[j]=.5*(full[t*K+j]+linear[t*K+j]);
                eligible=top(expected)!=0;
            }
            assertEquals("row "+t,eligible,Double.isFinite(pool[t*K]));
            if(Double.isFinite(pool[t*K])){
                count++;
                for(int j=t*K;j<(t+1)*K;j++)assertEquals(.5*(full[j]+linear[j]),pool[j],1.e-10);
            }
            assertEquals(Double.isFinite(full[t*K]),Double.isFinite(adaptive[t*K]));
            if(Double.isFinite(adaptive[t*K])){
                double[] raw=Arrays.copyOfRange(full,t*K,t*K+K);
                double[] projected=Arrays.copyOfRange(adaptive,t*K,t*K+K);
                Arrays.sort(raw);Arrays.sort(projected);assertArrayEquals(raw,projected,0.);
                assertEquals(1.,Arrays.stream(adaptive,t*K,(t+1)*K).sum(),1.e-12);
            }
        }
        System.out.println("PROBE MATCHED synthetic="+n+" full="+Arrays.stream(full).filter(Double::isFinite).count()/10+
                " linear="+Arrays.stream(linear).filter(Double::isFinite).count()/10+" pool="+count+
                " issued="+log.issued+" settled="+log.learned+" late="+log.late+" gaps="+log.resets+
                " active="+log.paired.active+" diff="+log.paired.changed+" forms="+log.paired.distinct);
        if(!late)assertTrue(count>300);
        else assertTrue(count>0&&log.expired>0&&log.late>0);
        assertEquals(log.paired.compared,log.wins+log.losses);
        assertEquals(log.issued,log.paired.baseOnly+Arrays.stream(log.paired.window).sum());
        if(!late)assertTrue(log.paired.active>0&&log.paired.proposals>0&&log.paired.distinct>1);
        var early=run(PAIRED,d,f.a,f.b,d.draws,n,Cut.LONG_ONLY,null);
        for(int i=0;i<((late?433:0)+1000)*K;i++)assertEquals(full[i],early[i],0.);
        if(!late)for(Cut cut:ActionStudyR24.CONTROLS){
            var other=new Audit();
            var alt=run(PAIRED,d,f.a,f.b,d.draws,n,cut,other);
            if(cut==Cut.QUADRATIC)assertArrayEquals(full,alt,0.);
            else if(cut==Cut.OTHER_LOSS||cut==Cut.LONG_ONLY||cut==Cut.SHORT_ONLY){
                // A changed learning trajectory need not override the incumbent.
                assertFalse(cut.name(),Arrays.equals(log.paired.window,other.paired.window));
                assertEquals(log.issued,other.issued);
            }else assertFalse(cut.name(),Arrays.equals(adaptive,alt));
        }
    }
    @Test public void unavailableLabelsGapsAndLateReceiptsCannotEnterEarlierDecision(){
        int n=949;var d=ReceiptMatrixR24Test.mixed(n,451,-1,209);
        var f=new SwitchTreeR24Test.Fixture(n,493);
        Arrays.fill(f.b,1710,1800,Double.NaN);
        var audit=new Audit();var full=run(PAIRED,d,f.a,f.b,d.draws,n,Cut.FULL,audit);
        assertTrue(audit.late>0&&audit.expired>0&&audit.resets>0);
        for(int end:new int[]{121,248,451,650,n}){
            var labels=d.draws.clone();
            for(int i=0;i<n;i++)if(i>=end-1||!d.recordedDrawKnownByR341(i,d.causal.before(end-1)))labels[i]=null;
            var early=run(PAIRED,d,f.a,f.b,labels,end,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(full,K*end),Arrays.copyOf(early,K*end),0.);
            for(int i=end*K;i<n*K;i++)assertTrue(Double.isNaN(early[i]));
        }
        var frozen=new Audit();
        var empty=run(PAIRED,d,f.a,f.b,new int[n][],n,Cut.FROZEN,frozen);
        assertEquals(0,frozen.learned);assertEquals(0,frozen.issued);
        for(double value:empty)assertTrue(Double.isNaN(value));
        // Only corrupt a label actually forecast and revealed on the next tick.
        int example=-1;
        for(int t=1;t<450;t++)if(triple(full,t)!=0&&d.recordedDrawKnownByR341(t,d.causal.before(t+1))){
            example=t;break;
        }
        assertTrue(example>0);
        var invalid=d.draws.clone();invalid[example]=new int[10];
        assertThrows(IllegalStateException.class,()->run(PAIRED,d,f.a,f.b,invalid,n,Cut.FULL,null));
    }
    @Test public void bothParentStreamsResumeWithTheSamePredrawWindowsAcrossEviction(){
        int n=RuntimeR27.DATASET_ROWS;
        var p=MatrixWarmR24Test.transport(PAIRED);
        for(int variant=0;variant<3;variant++){
            // Two deterministic displacements leave eight indistinguishable
            // candidates for seat three. Neither path can break that tie.
            boolean tied=variant==0;
            var rows=tied?StateMatchR24Test.data(n+1,12,false,-1,-1)
                    :TriplePolicyR24Test.changes(n+1,0,n/2,-1,6789);
            int drop=variant==2?n-10:-1;
            var d=subset(rows,0,n,drop,-1);var e=subset(rows,1,n+1,drop,-1);
            try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
                owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
                assertEquals(n-1,owner.stage(Long.MAX_VALUE,()->false));
                owner.bind(e,after,"abi|1");
                var cold=new ForecastWindowR24.Capture();var warm=new ForecastWindowR24.Capture();
                var a=ReplayEvaluatorR27.predictNext(p,after,1.,null,cold);
                var b=ReplayEvaluatorR27.predictNext(p,after,1.,owner,warm);
                assertArrayEquals(a,b,0.);
                assertEquals(n-1,stat(owner,"consumedRows"));
                if(tied){
                    assertFalse(Double.isFinite(a[0]));assertNull(warm.frame);assertNull(cold.frame);continue;
                }
                if(!Double.isFinite(a[0])&&drop>=0){assertNull(warm.frame);assertNull(cold.frame);continue;}
                assertTrue(Double.isFinite(a[0]));
                assertNotNull(cold.frame);assertNotNull(warm.frame);
                assertEquals(JsonR27.write(cold.frame.facts()),JsonR27.write(warm.frame.facts()));
                var doc=warm.frame.facts();long target=warm.frame.target;
                String note=ForecastWindowR24.describe(JsonR27.parse(JsonR27.write(doc)),target,"TEST");
                assertTrue(note.contains("双轨排序")&&note.contains("1000 期"));
                var original=doc.get(5);
                doc.set(5,Arrays.asList(1000,7,1.,1,1));
                assertThrows(RuntimeException.class,()->ForecastWindowR24.describe(doc,target,"TEST"));
                doc.set(5,original);
                assertEquals(note,ForecastWindowR24.describe(doc,target,"TEST"));
            }
        }
    }
}
