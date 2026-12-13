package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class ExplorationShareR24Test {
    static final String O="r27-observatory-r1",A="r27-atoms",B="r27-atomnet",E="r27-evolution",L="r27-live";
    static final List<String> ready=Arrays.asList(O,A,B,E);
    static final Map<String,Double> none=Collections.emptyMap();
    private static final ResearchPoolR27.Outcome work=ResearchPoolR27.Outcome.progress(1,1);
    static long n(ExplorationShareR24 s,String key){return (Long)s.snapshot("now").get(key);}
    @Test public void oneInFourWithUnderservedRotationAndAStableBaseline(){
        ExplorationShareR24 s=new ExplorationShareR24();
        for(int i=0;i<24;i++){
            ExplorationShareR24.Turn t=s.choose(ready,false,false,none);
            assertEquals(i%4==0?ready.get(1+i/4%3):O,t.task);
            s.finish(t,true,work,i+1);
        }
        assertEquals(6,n(s,"reserved"));assertEquals(6,n(s,"delivered"));
        assertEquals(0,n(s,"owed"));assertEquals(6,n(s,"explorationService"));
        assertEquals(24,n(s,"eligibleService"));assertEquals(0,n(s,"efficiencyReorders"));
        assertEquals(6,n(s,"completedBlocks"));
    }
    @Test public void urgentAndPressurePreserveDebtAcrossClaimLossParkAndInterruptedWork(){
        ExplorationShareR24 s=new ExplorationShareR24();
        assertNull(s.choose(Collections.emptyList(),true,true,none));
        ExplorationShareR24.Turn urgent=s.choose(Arrays.asList(O,L,E),true,false,none);
        assertEquals(L,urgent.task);s.finish(urgent,true,work,5);
        ExplorationShareR24.Turn hot=s.choose(ready,false,true,none);
        assertEquals(O,hot.task);s.finish(hot,true,work,5);
        assertEquals(1,n(s,"owed"));
        ExplorationShareR24.Turn waiting=s.choose(ready,false,false,none);
        ExplorationShareR24.Turn parallel=s.choose(ready,false,false,none);
        assertEquals(O,parallel.task);
        s.finish(waiting,true,ResearchPoolR27.Outcome.idle("DEPENDENCY(NO_PIN)",1,-1),100);
        s.finish(parallel,true,work,100);
        s.finish(s.choose(ready,false,false,none),false,work,100);
        s.finish(s.choose(ready,false,false,none),true,work,0);
        assertEquals(2,n(s,"owed"));assertEquals(3,n(s,"interrupted"));
        ExplorationShareR24.Turn a=s.choose(ready,false,false,none),b=s.choose(ready,false,false,none);
        assertNotEquals(a.task,b.task);assertEquals(2,n(s,"inFlight"));
        s.finish(b,true,ResearchPoolR27.Outcome.idle("COOPERATIVE_PREPARED_STEP",0,-1),10);
        s.finish(a,true,work,100);
        assertEquals(0,n(s,"owed"));assertEquals(1,n(s,"limited"));assertEquals(1,n(s,"preempted"));
        assertThrows(IllegalStateException.class,()->s.finish(b,true,work,100));
        assertEquals(2,n(s,"delivered"));assertEquals(8,n(s,"eligible"));
        s.finish(s.choose(Arrays.asList(O,L),false,false,none),true,work,1);
        assertEquals(8,n(s,"eligible"));
    }
    @Test public void onlyCompletePeersCanDisplaceAHeadAndSkipBoundIsPreserved(){
        ExplorationShareR24 s=new ExplorationShareR24();
        s.finish(s.choose(ready,false,false,none),true,work,1);
        assertEquals(O,s.choose(ready,false,false,Collections.singletonMap(B,8d)).task);
        Map<String,Double> comparable=new HashMap<>();
        comparable.put(O,2d);comparable.put(E,5d);
        for(int i=0;i<6;i++){
            ExplorationShareR24.Turn t=s.choose(ready,false,false,comparable);
            if(i==4)assertEquals(O,t.task);
            s.finish(t,true,work,1);
        }
        assertEquals(4,n(s,"efficiencyReorders"));
        assertEquals("r27-health",s.choose(Arrays.asList("r27-health",E),false,false,comparable).task);
    }
}
