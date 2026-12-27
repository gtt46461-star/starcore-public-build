package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RegistrationAuditR35.*;

public final class RegistrationAudit35Test {
    static RegistrationAuditR35 stream(int actsPer100,int n){
        var a=new RegistrationAuditR35(StatsR27.sha256("controlled"),400,1);
        for(int i=0;i<n;i++){
            int act=(i*actsPer100%100)<actsPer100?1:0;
            a.add(i+400,act,act,1,0,1,0);
        }
        return a;
    }
    @Test public void exactTiersApplyToArithmeticAndSimultaneousBoundSeparately(){
        for(int tier:new int[]{34,35,37,40}){
            var p=(Map<?,?>)thresholds(tier,100,tier/100.).get(""+tier);
            assertEquals(true,p.get("pointMet"));assertEquals(true,p.get("lowerMet"));
            p=(Map<?,?>)thresholds(tier,100,Math.nextDown(tier/100.)).get(""+tier);
            assertEquals(true,p.get("pointMet"));assertEquals(false,p.get("lowerMet"));
            p=(Map<?,?>)thresholds(0,0,Double.NaN).get(""+tier);
            assertNull(p.get("pointMet"));assertNull(p.get("lowerMet"));
        }
        assertTrue(lower(350,1000,1)<.35);
        assertTrue(lower(4000,10000,1)>.35);
        assertTrue(lower(420,1000,1)>lower(420,1000,3000));
        assertThrows(IllegalArgumentException.class,()->lower(101,100,1));
    }
    @Test public void calendarDenominatorsIncludeAllAbstentions(){
        assertEquals(SHORT,stream(100,719).state());
        assertEquals(RATE,stream(14,720).state());
        var middle=stream(15,720);
        assertEquals(STABLE,middle.state());
        assertEquals("MINIMUM_ONLY",middle.report(true).get("coverageBand"));
        assertEquals("TARGET",stream(30,720).report(true).get("coverageBand"));
        var hold=stream(0,720);
        assertNull(hold.report(false).get("lower"));
        assertEquals(RATE,hold.state());
    }
    @Test public void noNewLookAfterRecoveryOrChangingAnOrdinal(){
        var s=stream(100,720);
        String saved=JsonR27.write(s.save());
        var e=new SequentialQualificationR27.State("controlled",1,1);
        for(long i=400;i<1120;i++)e.observe(i,true,true);
        var r=new RegistrationAuditR35(s.receipt,s.first,s.index);
        r.restore((List<?>)JsonR27.parse(saved),e);
        assertEquals(JsonR27.write(s.report(true)),JsonR27.write(r.report(true)));
        assertEquals(false,r.report(false).get("passes35Conditions"));
        assertEquals(true,r.report(true).get("passes35Conditions"));
        assertThrows(IllegalArgumentException.class,()->r.add(1121,1,1,1,1,1,1));
        assertThrows(IllegalArgumentException.class,()->r.add(1120,0,1,1,0,1,0));
        assertEquals(saved,JsonR27.write(r.save()));
        var other=new RegistrationAuditR35(StatsR27.sha256("other"),s.first,s.index);
        assertThrows(IllegalArgumentException.class,()->other.restore((List<?>)JsonR27.parse(saved),e));
    }
    @Test public void prefixNeverRestartsAfterAWinningOrLosingPeriod(){
        var s=stream(100,720);
        assertEquals(STABLE,s.state());
        for(int k=0;k<1450;k++)s.add(1120+k,1,0,1,1,1,1);
        var m=s.report(true);
        assertEquals(LOST,s.state());
        assertEquals(2170L,m.get("opportunities"));
        assertEquals(720L,m.get("hits"));
        assertEquals(false,m.get("passes35Conditions"));
        assertEquals(4,((List<?>)m.get("periods")).size());
    }
}
