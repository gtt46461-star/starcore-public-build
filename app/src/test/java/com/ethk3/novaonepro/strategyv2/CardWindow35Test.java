package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CardWindowR35.*;
import static com.ethk3.novaonepro.strategyv2.CardField35Test.*;

public final class CardWindow35Test {
    static ReplayDatasetR27 data(boolean planted){
        var d=FoldClock35Test.dataset(5000,ReplayDatasetR27.READER_ABI_R35);
        if(planted){
            var stream=new StatsR27.SplitMix(704351);
            for(int t=2;t<d.size();t++){
                if(stream.chance(.74))put(d.draws[t],0,d.draws[t-1][1]);
                else if(stream.chance(.51))put(d.draws[t],4,d.draws[t-2][3]);
            }
        }
        return d.withDraws(d.draws);
    }
    static ReplayDatasetR27 transport(){
        var raw=data(false);
        for(int t=1;t<raw.size();t++)put(raw.draws[t],0,raw.draws[t-1][1]);
        return raw.withDraws(raw.draws);
    }
    @Test public void noLateBackfillAndNoPeekingBeyondTrain(){
        var d=data(true);
        var split=SplitR27.of(d,null);
        var w=first(d,split);
        assertNotNull(w);assertEquals(524,w.base);
        var s=w.next(w.base);
        assertTrue(s.legal());
        assertEquals(s.stop,w.next(s.stop).start);
        assertNull(w.next(w.end-WIDTH+1));
        assertNull(first(ReplayDatasetR27.synthetic(5000,92,null),split));
        for(int i=s.stop;i<d.size();i++)Arrays.fill(d.draws[i],0);
        assertEquals(w.probe,first(d,split).probe);assertEquals(s.prefix,w.next(w.base).prefix);
        d.knownAtR31[s.fit]=d.openTimeR31[s.fit]+4000;
        assertFalse(s.legal());invalid(s::train);
        var h=new CardFactoryR35.History(w.base);
        var e=new CardFactoryR35(w,h,"test",4);e.run();
        assertNull(e.firstUse);assertEquals("QUARANTINE_GAP_OR_LATE",e.outcome);
        assertTrue(e.trials.isEmpty());
        Integer old=ReplayEvaluatorR27.enterEvolutionR30(w.end-1);
        try{assertNull(first(d,split));}finally{ReplayEvaluatorR27.leaveEvolutionR30(old);}
    }
    @Test public void laterCalibrationLossVetoesEarlierHits(){
        var d=data(true);
        var w=first(d,SplitR27.of(d,null));
        var history=new CardFactoryR35.History(w.base);
        var factory=new CardFactoryR35(w,history,"controlled",CardFactoryR35.MAX);
        factory.run();
        var a=factory.active.stream().filter(t->t.model.law==CardFieldR35.Law.H02).findFirst().get();
        assertTrue(a.tested.worst(a.naive)>0);
        assertTrue(a.tested.squared[2]>a.naive.squared[2]);
        assertFalse(a.tested.dominates(a.naive));
        assertEquals("REVERT_FIXED_NO_EVIDENCE",factory.outcome);
        assertEquals(factory.prior.key,factory.next.key);
    }
    @Test public void sameSeedWholeGeneratorHasColdControlEvenOnSuccess(){
        var d=transport();
        var w=first(d,SplitR27.of(d,null));
        var history=new CardFactoryR35.History(w.base);
        var e=new CardFactoryR35(w,history,"controlled",CardFactoryR35.MAX);
        e.run();
        assertEquals(e.active.get(0).execution,e.firstUse);
        assertEquals(0,e.changed);
        assertArrayEquals(e.adaptiveNet,e.fixedNet);
        var laws=new TreeSet<String>();
        int count=0,baseline=0;
        for(int i=0;i<e.slots;i++){
            var a=e.active.get(i);var b=e.fixed.get(i);
            assertEquals(a.model.state(),b.model.state());
            assertArrayEquals(a.actions.proposal,b.actions.proposal);
            assertArrayEquals(a.tested.moves,b.tested.moves);
            assertNotEquals(a.execution,b.execution);
            assertEquals("SAME_GRAPH",b.reason);
            if(a.eligible()){laws.add(a.model.law.name());count++;}
            baseline+=a.tested.dominates(a.naive)?1:0;
            if(a.model.law==CardFieldR35.Law.H02)
                System.out.println("SYNTHETIC_TRANSPORT "+a.model.node+" hits="+Arrays.toString(a.tested.hits)+" vs="+Arrays.toString(a.naive.hits)+" squared="+Arrays.toString(a.tested.squared)+" control="+Arrays.toString(a.naive.squared)+" maxMiss="+a.tested.maxMiss+" versus="+a.naive.maxMiss+" reason="+a.reason);
        }
        System.out.println("SYNTHETIC_LAWS active="+count+" distinct="+laws+" aheadNaive="+baseline
                +" allocation="+e.outcome+" net="+Arrays.toString(e.adaptiveNet)+" earned="+Arrays.toString(e.bonus));
        assertTrue(laws.size()>=20&&count>=20);
        assertNotEquals(e.prior.key,e.next.key);
    }
}
