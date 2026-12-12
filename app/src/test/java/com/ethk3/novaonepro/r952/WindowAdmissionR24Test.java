package com.ethk3.novaonepro.r952;

import org.junit.Test;
import java.util.Random;
import static org.junit.Assert.*;

public final class WindowAdmissionR24Test {
    @Test public void correctionSplitsAndMergesTheExactLongestRun(){
        WindowIndexR24.Streak runs=new WindowIndexR24.Streak();
        boolean[] valid=new boolean[5000];Random changes=new Random(827619394);
        for(int j=0;j<18000;j++){
            int next=j<5000?j:changes.nextInt(5000);
            runs.change(1439+next,valid[next],!valid[next]);valid[next]=!valid[next];
            int current=0,max=0;
            for(boolean present:valid){current=present?current+1:0;max=Math.max(current,max);}
            assertEquals(max,runs.best());
        }
    }
    @Test public void strictWarmupAndEmbargoNeedSettlementButNoWitness(){
        for(boolean bound:new boolean[]{false,true})for(boolean consumes:new boolean[]{false,true}){
            WindowAdmissionR24.Part phase=new WindowAdmissionR24.Part();
            phase.add(1440,3,bound,bound&&consumes,false);
            phase.add(1441,7,bound,bound&&consumes,false);
            assertEquals(2,phase.n);assertEquals(2,phase.confirmed);
            assertEquals(bound?2:0,phase.needSettlement);
            assertEquals(bound&&consumes?2:0,phase.needWitness);
            assertEquals(bound?(consumes?0:1):2,phase.available);
            assertEquals(bound?"202001011440":"",phase.firstGap);
            assertEquals(bound?"WAIT_AUTHORITATIVE_SETTLEMENT":"",phase.missing);
        }
    }
}
