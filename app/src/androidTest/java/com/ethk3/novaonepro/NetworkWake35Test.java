package com.ethk3.novaonepro;

import com.ethk3.novaonepro.AutoFetchService.PollCadenceR31;
import java.util.ArrayList;
import org.junit.Test;
import static org.junit.Assert.*;

/** One serial poll queue, including early validated-network callbacks. */
public final class NetworkWake35Test {
    static final String OFFLINE="NETWORK_UNAVAILABLE_BACKOFF", RATE="HTTP_FAILURE_OR_429_BACKOFF";
    static final class Poll implements ServiceLoopTicketR341.Queue{
        final PollCadenceR31 clock=new PollCadenceR31();
        long mono=1000;
        final ServiceLoopTicketR341 ticket=new ServiceLoopTicketR341(()->mono);
        final ArrayList<Runnable> queue=new ArrayList<>();
        long due;
        int polls;
        boolean reject;
        Poll(){
            clock.beginSession(mono);
            clock.wake(mono);
            ticket.reset(7);
        }
        public boolean post(Runnable r,long delay){
            if(reject)return false;
            queue.add(r);due=mono+delay;return true;
        }
        public void remove(Runnable r){queue.remove(r);}
        void request(long delay,boolean advance){
            ticket.request(7,this,this,delay,advance,()->{
                long blocked=clock.remainingBackoff(mono);
                if(blocked>0){request(blocked,false);return;}
                clock.wake(mono);polls++;
            });
        }
        void arm(long delay,String reason){request(clock.nextDelay(mono,delay,reason,1),true);}
        void validated(){
            long delay=clock.validatedNetworkR35(mono);
            if(delay>=0)request(delay,true);
        }
        void fire(){assertEquals(1,queue.size());queue.remove(0).run();}
    }
    @Test public void validationCanRescueTheOpeningWithoutReplayingMissedSlots(){
        var p=new Poll();
        p.arm(15000,OFFLINE);
        assertEquals(16000,p.due);
        Runnable old=p.queue.get(0);
        p.mono=3200;
        p.validated();p.fire();
        assertEquals(1,p.polls);
        old.run();assertEquals(1,p.polls);
        assertEquals(1L,p.clock.snapshot().get("missed_tick"));
        assertEquals(800,p.clock.nextDelay(p.mono,1000,"SCHEDULER_DELAY",1));
    }
    @Test public void reconnectCannotShortenOrExtendHttpOr429Backoff(){
        var p=new Poll();
        p.arm(12000,RATE);
        assertEquals(13000,p.due);
        p.mono=2100;
        p.validated();
        assertEquals(13000,p.due);
        assertEquals(10900,p.clock.remainingBackoff(p.mono));
        assertEquals(15000,p.clock.nextDelay(p.mono,15000,OFFLINE,1));
        p.mono=3000;
        p.validated();
        assertEquals(10000,p.clock.remainingBackoff(p.mono));
        assertEquals(13000,p.due);
        p.mono=12999;
        p.request(0,true);
        p.fire();
        assertEquals(0,p.polls);
        assertEquals(13000,p.due);
        p.mono=13000;
        p.fire();
        assertEquals(1,p.polls);
        assertTrue(p.queue.isEmpty());
    }
    @Test public void shortOfflineProbeCannotReplaceALongerHttpPenalty(){
        PollCadenceR31 c=new PollCadenceR31();
        c.beginSession(1000);
        c.wake(1000);
        assertEquals(12000,c.nextDelay(1300,12000,RATE,1));
        assertEquals(11800,c.nextDelay(1500,1000,OFFLINE,1));
        assertEquals(11700,c.validatedNetworkR35(1600));
        assertEquals(-1,c.validatedNetworkR35(1700));
        assertEquals(1,c.remainingBackoff(13299));
        assertEquals(0,c.remainingBackoff(13300));
    }
    @Test public void repeatedCapabilitiesDoNotDuplicateHealthyOrRecoveredPolls(){
        var p=new Poll();
        p.arm(1000,"SCHEDULER_DELAY");
        p.mono=1400;
        p.validated();
        assertEquals(2000,p.due);
        p.mono=2000;p.fire();
        p.arm(8000,OFFLINE);
        p.mono=2012;
        for(int i=0;i<250;i++)p.validated();
        assertEquals(2012,p.due);
        p.fire();
        assertEquals(2,p.polls);
        assertTrue(p.queue.isEmpty());
        assertEquals(988,p.clock.nextDelay(p.mono,1000,"SCHEDULER_DELAY",1));
    }
    @Test public void rejectedReplacementKeepsTimedFallbackAndStaleTicketsCannotPoll(){
        var p=new Poll();
        p.arm(8000,OFFLINE);
        p.mono=2000;
        p.reject=true;
        p.validated();
        assertEquals(9000,p.due);
        p.mono=9000;
        p.fire();
        assertEquals(1,p.polls);
        p.reject=false;
        p.arm(4000,OFFLINE);
        Runnable stale=p.queue.get(0);
        p.ticket.reset(8);
        p.clock.endSession(p.mono);
        p.mono+=100;
        p.clock.beginSession(p.mono);
        stale.run();
        p.validated();
        assertEquals(0,p.clock.remainingBackoff(p.mono));
        assertEquals(1,p.polls);
        assertTrue(p.queue.isEmpty());
    }
    @Test public void absenceOfValidationRetainsTheTimerAndTheLossDenominator(){
        var p=new Poll();
        p.arm(15000,OFFLINE);
        p.mono=2000;
        p.request(0,true);
        p.fire();
        assertEquals(0,p.polls);
        assertEquals(16000,p.due);
        p.mono=16000;p.fire();
        assertEquals(1,p.polls);
        assertEquals(14L,p.clock.snapshot().get("missed_tick"));
        assertEquals(16L,p.clock.snapshot().get("targetSlots"));
    }
    @Test public void waitingForKeyOrAnotherOwnerNeverChangesAnHttpDeadline(){
        for(String reason:new String[]{"KEY_NOT_READY","HTTP_OWNER_BUSY"}){
            var c=new PollCadenceR31();
            c.beginSession(1000L);c.wake(1000L);
            assertEquals(15000L,c.nextDelay(1000L,15000L,RATE,1L));
            c.finishRoundR342("",reason,-1,-1,-1,-1,-1);
            assertEquals(reason,c.overrunReasonR342());
            assertEquals(14900L,c.nextDelay(1100L,1000L,reason,1L));
            assertEquals(100L,c.remainingBackoff(15900L));
            c.wake(16000L);
            assertEquals(1000L,c.nextDelay(16000L,1000L,reason,1L));
            assertEquals(0L,c.remainingBackoff(16001L));
            c.finishRoundR342("","HTTP_OR_PAYLOAD_FAILURE",1200,-1,-1,-1,-1);
            assertFalse(PollCadenceR31.localAdmissionR35(c.overrunReasonR342()));
        }
    }
}
