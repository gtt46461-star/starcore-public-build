package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public class QualityFoldR24Test {
    @Test public void processLimitDoesNotRunDiagnosticsAndOwnerTopIsStable(){
        AtomicInteger probes=new AtomicInteger();
        long max=64L<<20;
        var budget=new MemoryBudgetR31(()->{
            probes.incrementAndGet();
            return new MemoryBudgetR31.Measurement(7,"heap",max,120000,-1,-1,-1,null,System.nanoTime(),0);
        },new MemoryBudgetR31.Config());
        var owned=new ArrayList<MemoryBudgetR31.Lease>();
        var bytes=new ArrayList<Long>();
        for(int i=0;i<99;i++){
            long size=2000+(i*61)%99;
            var admission=budget.tryAcquire("owner-"+i,MemoryBudgetR31.Kind.FEATURE_CACHE,size,()->false);
            assertTrue(admission.acquired());owned.add(admission.lease);bytes.add(size);
        }
        int before=probes.get();
        for(int i=0;i<10000;i++)assertEquals(max,budget.heapLimitR24());
        assertEquals(before,probes.get());
        var report=budget.snapshot();
        assertEquals(max,report.get("maxHeapBytes"));
        assertEquals(true,report.get("ownersTruncated"));
        var top=(List<?>)report.get("largestOwners");
        assertEquals(32,top.size());
        bytes.sort(Comparator.reverseOrder());
        for(int i=0;i<32;i++)assertEquals(bytes.get(i),((Map<?,?>)top.get(i)).get("declaredBytes"));
        for(int i=98;i>=32;i--)owned.get(i).close();
        assertEquals(false,budget.snapshot().get("ownersTruncated"));
        assertEquals(32,budget.explicitOwnerLeaseCountR31());
        for(var lease:owned)lease.close();
        assertEquals(0,budget.explicitOwnerLeaseCountR31());
    }
    @Test public void iidAuditTailMatchesUnboundedReferenceForShortLongAndRareRuns(){
        int[] ns={0,3,250,5000,8192,8193,10689,32000};
        for(int n:ns)for(int r:new int[]{0,1,6,7,13,23,45})for(double q:new double[]{0,.29,.51,.625,.7,.845,1}){
            assertEquals(n+"/"+r+"/"+q,GateV2R29.streakTail(n,r,q),StreakTailR24.compute(n,r,q),1e-11);
        }
        assertEquals(Math.pow(.99,9999),StreakTailR24.compute(9999,9999,.99),1e-43);
        assertEquals(1,StreakTailR24.compute(1000000000L,7,.3),0);
        assertTrue(StreakTailR24.compute(20000,10000,.9999)>0);
    }
    @Test public void pagedCalendarIsIdenticalToUnabridgedEvaluationAfterEveryRestart(){
        long first=1777;
        QualityFoldR24 fold=new QualityFoldR24(first);
        var state=new SequentialQualificationR27.State("one",7,.25);
        Random random=new Random(20261214L);
        var acts=new ArrayList<Integer>();var forecast=new ArrayList<Double>();var periods=new ArrayList<Long>();
        for(int i=0;i<3301;i++){
            long ordinal=first+i;
            boolean active=i>100&&random.nextInt(3)>0;
            double p=active?(i%12==0?1:random.nextDouble()):0;
            int y=active&&random.nextDouble()<p?1:0;
            state.observe(ordinal,active,y==1);
            fold.accept(ordinal,active,y,p,state);
            if(active){acts.add(y);forecast.add(p);periods.add(ordinal);}
            if(i%64==63||i==3300){
                String snapshot=JsonR27.write(fold.snapshot());
                assertTrue(snapshot.length()<4096);
                fold=new QualityFoldR24(first);fold.restore((List<?>)JsonR27.parse(snapshot));
                assertEquals(snapshot,JsonR27.write(fold.snapshot()));
                assertTrue(fold.exact(state));
                var full=new GateV2R29.Evidence();var page=new GateV2R29.Evidence();
                for(var e:new GateV2R29.Evidence[]{full,page}){
                    e.policyHash=state.policyHash;e.registrationOrigin="REGISTERED_BEFORE_FUTURE";
                    e.latestOrdinal=e.qualificationPrefix=ordinal;e.registeredOrdinal=first;e.opportunities=e.frozen=i+1L;
                    e.sequentialState=state.state;e.actDecisions=e.settledActs=e.rawSettledActs=state.acts;
                    e.hits=e.rawHits=state.hits;
                }
                full.actOrdinal=periods.stream().mapToLong(x->x).toArray();
                full.p=forecast.stream().mapToDouble(x->x).toArray();
                full.y=acts.stream().mapToInt(x->x).toArray();
                page.fold=fold;
                var a=GateV2R29.evaluate(full);var b=GateV2R29.evaluate(page);
                assertEquals(a.failing,b.failing);assertEquals(a.wouldIssue,b.wouldIssue);
                for(String section:new String[]{"frequency","timeBlocks","calibration","statistics"})
                    assertEquals(section,JsonR27.write(a.sections.get(section)),JsonR27.write(b.sections.get(section)));
                var risk=(Map<?,?>)a.sections.get("risk");var folded=(Map<?,?>)b.sections.get("risk");
                assertEquals(risk.get("maxLosingStreak"),folded.get("maxLosingStreak"));
                if(!acts.isEmpty())assertEquals((double)risk.get("tailProbabilityAtObservedHr"),
                        (double)folded.get("tailProbabilityAtObservedHr"),1e-12);
                var original=CertificateGateR27.evaluate(new CertificateGateR27.Evidence());
                assertEquals(JsonR27.write(AssetQualityVerdictR341.evaluate(original,full,state,false,false)),
                        JsonR27.write(AssetQualityVerdictR341.evaluate(original,page,state,false,false)));
            }
        }
        state.acts--;
        assertFalse(fold.exact(state));
    }
}
