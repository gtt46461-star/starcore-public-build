package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock.Lane;
import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.FrozenRouteLedger.*;

public final class FrozenRoutes35Test {
    static int[] y={8,9,0,1,2,3,4,5,6,7};
    @Test public void researchAdmissionAblationAndSingleReceipt()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            seed(db,64);
            Input shortEarly=new Input(capture(db,23),Lane.EARLY);
            Input full=new Input(capture(db,48),Lane.EARLY);
            Input background=new Input(capture(db,48),Lane.BACKGROUND);
            assertFalse(shortEarly.early);assertTrue(full.early);assertFalse(background.early);
            assertFalse(shortEarly.risk.available);assertTrue(full.risk.available);
            assertFalse(StructuralAlarmR35.from(VisibleMatrixSnapshot.build(capture(db,47))).available);
            Set<String> states=new HashSet<>(),decisions=new HashSet<>();
            for(Arm arm:Arm.values()){
                var model=new FrozenRouteLedger(arm);byte[] previous=model.encode();
                var genes=arm==Arm.evolve?new GenePoolR35().nominate(0,P,Collections.emptyList()):null;
                assertTrue(states.add(com.ethk3.novaonepro.strategyv2.StatsR27.sha256(previous)));
                for(Input input:new Input[]{shortEarly,full,background}){
                    var d=model.step(input,P-540000,genes);
                    if(input.early){
                        assertTrue(decisions.add(d.id));
                        assertEquals(d.natural,d.selected);
                        assertEquals(arm.standard?54900/60000d:3900/60000d,d.gap,0);
                        assertEquals("FOLLOW",d.why);
                    }else{
                        assertEquals("BACKGROUND",d.why);assertEquals("PASS",d.ticket());
                    }
                    assertEquals(d.delta,(d.q-d.both-1.05*(d.p-d.both))/(1+.05*d.p),1e-14);
                    assertArrayEquals(d.proof(),read(previous,arm).step(input,P-540000,genes).proof());
                    var next=model.applyReceipt(d,y);
                    assertArrayEquals(previous,model.encode());
                    assertEquals((arm!=Arm.frozen&&(input.early||arm.slow))?1:0,next.slow.count);
                    assertEquals((arm!=Arm.frozen&&(input.early||arm.expert))?1:0,next.bank.count);
                    assertEquals((arm!=Arm.frozen&&input.early)?1:0,next.dynamics.labels);
                    assertArrayEquals(next.encode(),read(next.encode(),arm).encode());
                    assertThrows(IllegalArgumentException.class,()->model.applyReceipt(d,new int[10]));
                    if(arm!=Arm.frozen&&input.early)
                        assertThrows(IllegalArgumentException.class,()->next.step(input,P-540000,genes));
                }
                if(arm!=Arm.frozen)
                    assertThrows(IllegalArgumentException.class,()->read(previous,Arm.frozen));
                assertThrows(IllegalArgumentException.class,()->model.step(full,full.due,genes));
            }
        }
    }
    @Test public void alarmRequiresDisagreementAndRealCalendarTime(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            tx(db,()->{
                for(Models.Draw row:rows(BASE,48)){
                    if(row.id<=40)for(int i=0;i<10;i++)row.numbers[i]=i+1;
                    add(db,row,true);
                }
            });
            var m=new Input(capture(db,48),Lane.EARLY);
            assertTrue(m.risk.alarm);assertEquals(1,m.risk.value(0,3),1e-12);
            assertEquals(0,m.risk.value(5,3),1e-12);
            var a=new FrozenRouteLedger(Arm.all).step(m,0,null);
            assertEquals(a.on!=a.off,a.pulse);
            if(a.pulse)assertEquals(a.natural,a.selected);
            else assertNotEquals("PULSE",a.why);
            System.out.println("SYNTHETIC_SHIFT risk="+m.risk.risk+" on="+a.on+" off="+a.off+" route="+a.why);
        }
        assertEquals("PULSE",choice(true,true,0,-.2,-.1));
        assertEquals("FOLLOW",choice(true,false,600000,-.2,-.1));
        assertEquals("SKIP",choice(true,false,600001,EPS,.5));
        assertEquals("SKIP",choice(true,false,600001,.5,EPS));
        assertEquals("SLOW",choice(true,false,600001,Math.nextUp(EPS),Math.nextUp(EPS)));
        assertEquals("BACKGROUND",choice(false,true,0,1,1));
        assertThrows(IllegalArgumentException.class,()->advantage(.3,.4,.45,1));
        assertEquals(0,advantage(.3,.3,.3,1.3),0);
    }
    @Test public void delayedEvidenceUsesEventAgeEvenOnTwoMisses()throws Exception{
        long t=1234000;
        double[] x=new double[16],z=new double[16];
        for(int i=0;i<16;i++){x[i]=(i-8)/9d;z[i]=(6-i)/10d;}
        var a=new RouteDynamicsR35();
        assertEquals(-1,a.alternative(8,207,t));
        var forward=a.applyReceipt(t,x,false,true,y).applyReceipt(t+3600000,z,false,false,y);
        var late=a.applyReceipt(t+3600000,z,false,false,y).applyReceipt(t,x,false,true,y);
        double[] score=late.contributions(z,t+7200000);
        assertArrayEquals(forward.contributions(z,t+7200000),score,1e-14);
        for(int h=0;h<3;h++)for(int i=0;i<16;i++){
            double w=Math.pow(2,-60d/new int[]{60,360,1440}[h]);
            double expected=z[i]*w*w*x[i]/(16+w*w*x[i]*x[i]+w*z[i]*z[i]);
            assertEquals(expected,score[16*h+i],1e-14);
        }
        int outside=late.alternative(8,207,t+7200000);
        assertTrue(outside/120>=2);assertTrue(ResearchSurfaceR35.hit(outside,y));
        assertEquals(1,late.bothMisses);assertEquals(2,late.labels);
        assertThrows(IllegalArgumentException.class,()->late.contributions(x,t+3600000));
    }
    @Test public void fixedGeneBoundariesNoFutureOrDuplicateRows(){
        long cutoff=12000000;
        var pool=new GenePoolR35().nominate(0,1000,Collections.emptyList());
        List<GenePoolR35.Observation> events=new ArrayList<>();
        double[] probe=new double[48];Arrays.fill(probe,8,16,.5);
        for(int j=0;j<96;j++)events.add(new GenePoolR35.Observation(sha("gene"+j),2000+j*60000L,62000+j*60000L,1,probe));
        var under=pool.nominate(192,cutoff,events.subList(0,95));
        var full=pool.nominate(192,cutoff,events);
        assertEquals(0,under.parent());assertNotEquals(0,full.parent());
        assertEquals(.35,full.value(probe),1e-12);assertEquals(0,pool.value(probe),0);
        assertEquals(pool.value(probe),full.precedingValue(probe),0);
        assertEquals(pool.value(probe),under.precedingValue(probe),0);
        assertThrows(IllegalArgumentException.class,()->new GenePoolR35().precedingValue(probe));
        assertEquals(96,full.support);assertEquals(2,full.generations());
        assertArrayEquals(full.encode(),GenePoolR35.read(full.encode()).encode());
        assertThrows(IllegalArgumentException.class,()->pool.nominate(191,cutoff,events));
        assertThrows(IllegalArgumentException.class,()->pool.nominate(192,events.get(95).seen,events));
        events.add(events.get(0));
        assertThrows(IllegalArgumentException.class,()->pool.nominate(192,cutoff,events));
    }
}
