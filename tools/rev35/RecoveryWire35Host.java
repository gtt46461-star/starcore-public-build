package com.ethk3.novaonepro;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowStatFs;
import java.nio.file.Files;
import com.ethk3.novaonepro.strategyv2.FetchBackoffR30;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static java.nio.charset.StandardCharsets.US_ASCII;
import static org.junit.Assert.*;
import org.robolectric.annotation.*;
import com.ethk3.novaonepro.r952.ShadowReopenR24Host;
@org.junit.runner.RunWith(RobolectricTestRunner.class)
@Config(sdk=34,shadows={ShadowReopenR24Host.RealDirectorySync.class,ShadowReopenR24Host.RealHostElapsed.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class RecoveryWire35Host {
    @org.junit.Before public void setup() throws Exception {
        var app=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
        var root=app.getDataDir().getCanonicalFile();
        var fs=Files.getFileStore(root.toPath());
        int unit=ShadowStatFs.BLOCK_SIZE;
        ShadowStatFs.registerStats(root, Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getTotalSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUnallocatedSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUsableSpace()/unit)));
        System.out.println("Actual host usable bytes="+fs.getUsableSpace());
    }
    // No API credential or external host. Stop the actual GET after disconnect,
    // while its full original is still waiting to enter the receipt writer.
    @org.junit.Test public void receiptCannotOwnTheTransport() throws Exception {
        var task=new FutureTask<Void>(()->{ observeWire();return null; });
        new Thread(task,"r35-receipt-owner").start();
        task.get(90,TimeUnit.SECONDS);
    }
    private static void observeWire()throws Exception{
        var app=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
        var store=new DbStore(app);
        var client=new ApiClient(store);
        var guard=new FetchBackoffR30(()->500000);
        var waiting=FetchLedgerR925.class.getDeclaredField("PENDING_RESPONSE_R31");
        waiting.setAccessible(true);
        var round=new java.util.LinkedHashMap<String,Object>();
        var unblocked=new CountDownLatch(1);
        String id;
        try(ServerSocket fixture=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){
            assertTrue(BuildConfig.APPLICATION_ID.endsWith(".inspection"));
            store.readable();
            int port=fixture.getLocalPort(); fixture.setSoTimeout(10000);
            var request=new FutureTask<ApiClient.RawHttpResult>(()->{
                try(var probe=client.tryRecoveryR35(guard,()->true);
                    var trace=new FetchLedgerR925.RoundHttpR344(round)){
                    assertNotNull(probe);
                    return client.requestGet("http://127.0.0.1:"+port+"/synthetic/r35");
                }finally{unblocked.countDown();}
            });
            var thread=new Thread(request,"r35-local-http");
            boolean concurrent=false;
            synchronized(waiting.get(null)){
                thread.start();
                try(Socket peer=fixture.accept()){
                    peer.setSoTimeout(10000);
                    var rd=new java.io.BufferedReader(new java.io.InputStreamReader(peer.getInputStream(),US_ASCII));
                    assertEquals("GET /synthetic/r35 HTTP/1.1",rd.readLine());
                    while(!rd.readLine().isEmpty()){}
                    assertFalse("wire still active",guard.tryBegin());
                    peer.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Length: 10\r\nConnection: close\r\n\r\nreceipt-35").getBytes(US_ASCII));
                }
                long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
                boolean recording=false;
                while(System.nanoTime()<deadline && request.isDone()==false){
                    if(thread.getState()==Thread.State.BLOCKED &&
                        java.util.Arrays.stream(thread.getStackTrace()).anyMatch(x->x.getClassName().equals(FetchLedgerR925.class.getName())
                            &&x.getMethodName().equals("complete"))){recording=true;break;}
                    Thread.yield();
                }
                assertTrue("post-transport receipt not reached",recording);
                concurrent=guard.tryBegin();
                System.out.println("SYNTHETIC_LOOPBACK responseWaiting="+(unblocked.getCount()==1)+" pollBeforeReceipt="+concurrent);
            }
            var raw=request.get(20,TimeUnit.SECONDS);
            assertTrue(raw.ok);assertEquals(200,raw.httpCode);
            assertEquals("receipt-35",raw.body);
            var rows=(java.util.List<?>)round.get("httpAttempts");
            assertEquals(1,rows.size());
            var trace=(java.util.Map<?,?>)rows.get(0);
            id=(String)trace.get("requestId");
            assertEquals(RawHttpIdentityR34.payloadSha256("receipt-35"),trace.get("payloadSha256"));
            if(concurrent){
                assertTrue("stale close removed the new poll",guard.inFlight());
                guard.end(true);
            }
            assertFalse(guard.inFlight());
            assertEquals(0,guard.consecutiveFailures());
            store.close();
            store=new DbStore(app);
            try(var c=store.readable().rawQuery("SELECT payload_hash,http_code,received_mono_ms,status FROM "+
                SchemaRevisionR925.TABLE_FETCH_LEDGER+" WHERE request_id=?",new String[]{id})){
                assertTrue(c.moveToFirst());assertEquals(trace.get("payloadSha256"),c.getString(0));
                assertEquals(200,c.getInt(1));assertEquals(raw.bodyCompleteMonoMs,c.getLong(2));
                assertEquals("HTTP_OK_BODY_RECEIVED",c.getString(3));assertFalse(c.moveToNext());
            }
            assertTrue("disconnected recovery held the live slot",concurrent);
        }finally{store.close();}
    }
    @org.junit.Test public void testDelayed(){new RecoveryProbe35Test().delayedPrimaryCannotSendBackupOverNewLivePoll();}
    @org.junit.Test public void testFailover(){new RecoveryProbe35Test().twoProviderAttemptsAreSeparatelyExclusive();}
    @org.junit.Test public void testStop(){new RecoveryProbe35Test().revokedRecoveryCannotLeaveOrStealAnAttempt();}
    @org.junit.Test public void testUnsent(){new RecoveryProbe35Test().competingPollBeforeDispatchKeepsTheRateAllowance();}
    @org.junit.Test public void testRevoked(){new RecoveryProbe35Test().stoppingBetweenProviderSelectionAndGetIsNotAProviderFault();}
}
