package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.FetchBackoffR30;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

/** The endpoint adapter simulates a provider. Cancelled raw calls never open a socket. */
public final class RecoveryProbe35Test {
    private static ApiClient noWire(){
        var c=new ApiClient();
        c.setRequestCancellationR31(()->true);
        return c;
    }
    private static ApiTransportGovernanceEngine.HttpResponse body(){
        return new ApiTransportGovernanceEngine.HttpResponse(true,200,"{\"info\":\"success\",\"data\":[{}]}","",1L);
    }
    private static void cancel(ApiClient c,FetchBackoffR30 owner){
        long n=ApiClient.connectionAttemptsR24();
        assertTrue(owner.inFlight());
        assertFalse(c.requestGet("http://127.0.0.1/cancel-before-open").ok);
        assertEquals(n,ApiClient.connectionAttemptsR24());
        assertFalse("cancellation released the slot",owner.inFlight());
    }
    @Test public void delayedPrimaryCannotSendBackupOverNewLivePoll(){
        var c=noWire();
        var owner=new FetchBackoffR30();
        var engine=new ApiTransportGovernanceEngine();
        var calls=new AtomicInteger();
        try(var page=c.tryRecoveryR35(owner,()->true)){
            assertNotNull(page);
            var got=engine.execute(BinanceGameContract.RequestSpec.latest(100),url->{
                assertEquals(1,calls.incrementAndGet());
                cancel(c,owner);
                return body();
            },(source,payload,now)->{
                assertTrue(owner.tryBegin());
                return ApiTransportGovernanceEngine.PayloadDecision.reject("AWAITING_NEXT_ISSUE","");
            },page);
            assertFalse(got.success);
            assertEquals(1,got.attempts);
            assertEquals("RECOVERY_OWNER_UNAVAILABLE",got.publicError);
            assertEquals(ApiTransportGovernanceEngine.Outcome.BUDGET_DENIED,got.outcome);
            assertEquals(1,engine.snapshot().eventCount);
            assertEquals(0,engine.snapshot().primary.failures);
            assertEquals(0,engine.snapshot().backup.failures);
        }
        assertTrue(owner.inFlight());
        assertNull(c.tryRecoveryR35(owner,()->true));
        owner.end(true);
        assertEquals(0,owner.consecutiveFailures());
    }
    @Test public void twoProviderAttemptsAreSeparatelyExclusive(){
        var owner=new FetchBackoffR30();
        var c=noWire();
        var engine=new ApiTransportGovernanceEngine();
        assertTrue(owner.tryBegin());owner.end(false);
        AtomicInteger calls=new AtomicInteger();
        try(var page=c.tryRecoveryR35(owner,()->true)){
            assertNotNull(page);
            assertNull(c.tryRecoveryR35(owner,()->true));
            var got=engine.execute(BinanceGameContract.RequestSpec.latest(100),url->{
                calls.incrementAndGet();
                assertFalse(owner.tryBegin());
                cancel(c,owner);
                return body();
            },(source,payload,now)->{
                assertFalse(owner.inFlight());
                return calls.get()==1?ApiTransportGovernanceEngine.PayloadDecision.reject("OPEN_TIME_STALE",""):
                        ApiTransportGovernanceEngine.PayloadDecision.accept();
            },page);
            assertTrue(got.success);
            assertTrue(got.fromBackup);
            assertEquals(2,got.attempts);
            assertEquals(2,calls.get());
            assertEquals(2,engine.snapshot().eventCount);
        }
        assertFalse(owner.inFlight());
        assertEquals("recovery success cannot erase a failed poll",1,owner.consecutiveFailures());
    }
    @Test public void revokedRecoveryCannotLeaveOrStealAnAttempt(){
        var guard=new FetchBackoffR30();
        var c=noWire();
        var current=new AtomicBoolean();
        assertNull(c.tryRecoveryR35(guard,current::get));
        current.set(true);
        var page=c.tryRecoveryR35(guard,current::get);
        try(page){
            assertNotNull(page);
            assertTrue(page.getAsBoolean());
            current.set(false);
            assertFalse(page.getAsBoolean());
            assertTrue(guard.tryBegin());
            long n=ApiClient.connectionAttemptsR24();
            var r=c.requestGet("http://127.0.0.1/revoked");
            assertFalse(r.ok);
            assertEquals("RECOVERY_OWNER_UNAVAILABLE",r.errorMessage);
            assertEquals(n,ApiClient.connectionAttemptsR24());
        }
        assertTrue(guard.inFlight());
        guard.end(false);
        current.set(true);
        try(var next=c.tryRecoveryR35(guard,current::get)){
            assertTrue(next.getAsBoolean());
            assertFalse(page.getAsBoolean());
            assertThrows(IllegalStateException.class,page::close);
            assertFalse(guard.tryBegin());
        }
        assertFalse(guard.inFlight());
        assertEquals(1,guard.consecutiveFailures());
    }
    @Test public void competingPollBeforeDispatchKeepsTheRateAllowance(){
        var engine=new ApiTransportGovernanceEngine(1,1,40,20);
        var owner=new FetchBackoffR30();
        var c=noWire();
        var spec=BinanceGameContract.RequestSpec.latest(100);
        try(var page=c.tryRecoveryR35(owner,()->true)){
            assertNotNull(page);
            assertTrue(owner.tryBegin());
            var got=engine.execute(spec,url->{throw new AssertionError("unadmitted GET");},null,page);
            assertEquals(0,got.attempts);
            assertEquals("RECOVERY_OWNER_UNAVAILABLE",got.publicError);
        }
        assertTrue(owner.inFlight());
        assertEquals(0,engine.snapshot().eventCount);
        assertEquals("a recovery denied before either GET cannot exhaust the poll budget",
                1d,engine.snapshot().latestTokens,0d);
        try{
            var live=engine.execute(spec,url->body());
            assertTrue(live.success);
            assertEquals(1,live.attempts);
            assertEquals(ApiTransportGovernanceEngine.Outcome.BUDGET_DENIED,engine.execute(spec,url->body()).outcome);
        }finally{owner.end(true);}
    }
    @Test public void stoppingBetweenProviderSelectionAndGetIsNotAProviderFault(){
        var engine=new ApiTransportGovernanceEngine(1,1,40,20);
        var owner=new FetchBackoffR30();
        var c=noWire();
        var live=new AtomicBoolean(true);
        long before=ApiClient.connectionAttemptsR24();
        try(var page=c.tryRecoveryR35(owner,live::get)){
            assertNotNull(page);
            var got=engine.execute(BinanceGameContract.RequestSpec.latest(100),url->{
                live.set(false);
                var raw=c.requestGet("http://127.0.0.1/stopped");
                assertEquals("RECOVERY_OWNER_UNAVAILABLE",raw.errorMessage);
                return new ApiTransportGovernanceEngine.HttpResponse(raw.ok,raw.httpCode,raw.body,raw.errorMessage,1);
            },null,page);
            assertFalse(got.success);assertEquals(0,got.attempts);
        }
        assertEquals(before,ApiClient.connectionAttemptsR24());
        assertEquals(0,engine.snapshot().primary.failures);
        assertEquals(0,engine.snapshot().backup.failures);
        assertEquals(1d,engine.snapshot().latestTokens,0d);
        assertFalse(owner.inFlight());
    }
}
