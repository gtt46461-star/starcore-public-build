package com.ethk3.novaonepro;

import com.ethk3.novaonepro.research.slowstage.StageClock.Lane;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static org.junit.Assert.*;
import org.junit.Test;

public final class ShadowDecision35Test {
    @Test public void frozenInputsProduceExactlyOneResearchDecisionBeforeExpiry()throws Exception{
        for(int n:new int[]{12,13,23,24,48,240})try(var f=new Fixture(n)){
            f.insert();f.run(2100);var report=f.run(2300);
            f.run(5001);f.run(7000);f.stop();
            String actual=f.sql("SELECT state FROM s35_end WHERE lane='EARLY'");
            System.out.println("SYNTHETIC n="+n+" before="+report.get("early")+" after="+actual);
            assertTrue(report+" after="+actual,"SHADOW".equals(actual)||"PASS".equals(actual));
            assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_selected WHERE lane='EARLY' AND real_allowed=0"));
            assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_end WHERE lane='BACKGROUND' AND state<>'MISSED'"));
            assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_action"));
            assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_ack WHERE event='END_EARLY' AND status='DURABLE'"));
        }
    }

    private static ShadowFrameR35 freeze(Fixture f){
        f.insert();f.clock.set(P+2000);
        var v=VisibleHistoryR35.capture(f.main,TARGET,24,P+4000,f.clock::get,()->502000L);
        var l=f.connection;
        long seed=l.seed(GAME,ShadowFrameR35.ABI,ShadowFrameR35.seed());
        var state=new ShadowFrameR35.State(l,GAME,TARGET,seed);
        var frame=ShadowFrameR35.create(l,GAME,"old",Lane.EARLY,v,state,P+5000);
        f.clock.set(P+2001);assertTrue(frame.freeze(l,f.clock.get()).durable());
        return frame;
    }
    @Test public void recoverFrozenOrRefuseChangedDataWithoutASecondAction()throws Exception{
        for(int mode=0;mode<3;mode++)try(var f=new Fixture(24)){
            var frame=freeze(f);
            if(mode==1)AnalysisAttempts35Test.tx(f.main,()->f.main.execSQL("UPDATE draws SET dirty=1 WHERE _id=13"));
            if(mode==2)AnalysisAttempts35Test.tx(f.main,()->f.main.execSQL("INSERT INTO draws(_id,issue) VALUES(25,?)",new Object[]{TARGET}));
            var result=f.run(4750);
            if(mode==0){
                assertEquals(result.toString(),"DURABLE",result.get("actionAck"));
                f.stop();
                try(var reopened=f.open()){
                    var original=ShadowFrameR35.read(reopened,GAME,TARGET,Lane.EARLY);
                    assertEquals(frame.id,original.id);
                    var decision=ResearchSurfaceR35.replay(reopened,original);
                    assertEquals(result.get("early"),decision.action);
                    assertTrue(reopened.finish(GAME,TARGET,Lane.EARLY,P+4750,decision.action,decision.proof()).durable());
                    String reverse="PASS".equals(decision.action)?"1-1-2-3":"PASS";
                    assertThrows(IllegalStateException.class,()->reopened.finish(GAME,TARGET,Lane.EARLY,P+4750,reverse,decision.proof()));
                    assertTrue(reopened.quarantined(GAME));
                    assertEquals(decision.digest,ResearchSurfaceR35.replay(reopened,original).digest);
                    assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_end"));
                }
            }else{
                assertNotNull(result.toString(),result.get("error"));
                assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_action"));
                assertEquals("MISSED",f.run(5001).get("early"));
            }
        }
    }
    @Test public void uniformPassLexicalTiesAndAllTwelveHundredScores()throws Exception{
        try(var f=new Fixture(24)){
            var frame=freeze(f);
            double[] p=new double[100];java.util.Arrays.fill(p,0.1d);
            var uniform=ResearchSurfaceR35.order(frame,p,"synthetic",new byte[0]);
            assertEquals("PASS",uniform.action);assertEquals("NO_EDGE_OVER_UNIFORM",uniform.reason);
            int n=0;
            for(int a=1;a<=10;a++)for(int b=1;b<=8;b++)for(int c=b+1;c<=9;c++)for(int d=c+1;d<=10;d++){
                assertEquals(n,uniform.order[n]);
                assertEquals(a+"-"+b+"-"+c+"-"+d,ResearchSurfaceR35.ticket(n++));
            }
            assertEquals(1200,n);
            p[0]=0.0d;p[7]=0.2d;p[90]=0.0d;p[97]=0.2d;
            var ordered=ResearchSurfaceR35.order(frame,p,"synthetic",new byte[0]);
            assertEquals("1-2-3-8",ordered.action);
            double last=1;boolean[] used=new boolean[1200];
            for(int i:ordered.order){
                assertFalse(used[i]);used[i]=true;
                String[] a=ResearchSurfaceR35.ticket(i).split("-");
                double mass=0;for(int j=1;j<=3;j++)mass+=p[(Integer.parseInt(a[0])-1)*10+Integer.parseInt(a[j])-1];
                assertTrue(mass<=last+1.e-12);last=mass;
            }
            for(double x:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-1,0.1}){
                p[0]=x;
                assertThrows(IllegalStateException.class,()->ResearchSurfaceR35.rank(p));
            }
            byte[] invalid=ShadowFrameR35.seed();java.nio.ByteBuffer.wrap(invalid).putDouble(8,Double.NaN);
            assertThrows(IllegalStateException.class,()->ResearchSurfaceR35.concentrations(invalid));
        }
    }
}
