package com.ethk3.novaonepro;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public final class LiveProjectionR24Test {
    private static Models.Draw draw(int n){
        Models.Draw d=new Models.Draw();d.issue=String.valueOf(202612010000L+n);
        d.openTime=100000L+60000L*n;
        for(int i=0;i<10;i++)d.numbers[i]=i+1;
        return d;
    }
    @Test public void aBlockedHandlerKeepsTheFirstPositionInQueueAndUpgradesHistory(){
        LiveProjectionR24 q=new LiveProjectionR24();
        long first=q.offer(1,draw(1),false);
        for(int i=0;i<10000;i++)assertEquals(0,q.offer(1,draw(1),i==5));
        assertEquals(Boolean.TRUE,q.begin(first));
        assertNull(q.begin(first));
        assertTrue(q.retry(first,1,draw(1),true,false));
        assertEquals(0,q.offer(1,draw(1),false));
        assertEquals(Boolean.TRUE,q.begin(first));
        assertFalse(q.retry(first,1,draw(1),false,true));
        long after=q.offer(1,draw(1),false);
        assertTrue(after>first);q.rejected(after);
        assertTrue(q.offer(1,draw(1),false)>after);
    }
    @Test public void immutableIdentitySeparatesCorrectionNextDrawAndRestart(){
        LiveProjectionR24 q=new LiveProjectionR24();
        Models.Draw a=draw(1);
        long old=q.offer(1,a,true);
        a.numbers[0]=2;a.numbers[1]=1;
        assertFalse(q.sameHead(1,a));
        assertTrue(q.sameHead(1,draw(1)));
        long correction=q.offer(1,a,true);
        long next=q.offer(1,draw(2),false);
        long restart=q.offer(2,draw(2),false);
        assertTrue(old<correction&&correction<next&&next<restart);
        assertFalse(q.retry(next,1,draw(2),true,false));
        assertNull(q.begin(old));assertNull(q.begin(correction));assertNull(q.begin(next));
        assertEquals(Boolean.FALSE,q.begin(restart));
        Models.Draw repaired=draw(2);repaired.openTime++;
        assertFalse(q.sameHead(2,repaired));
        assertTrue(q.offer(2,repaired,false)>restart);
    }
    @Test public void unknownAndCommittedResultsAreNeverReplayed(){
        int admitted=0;
        for(DatabaseCoordinator.CommitOutcome out:DatabaseCoordinator.CommitOutcome.values()){
            for(String op:new String[]{"R914_TELEMETRY_STATE_BATCH","OTHER"}){
                var cause=new DatabaseCoordinator.WriteRejectedR31("RESOURCE_QUEUE",op,"BODY",out,null);
                boolean yes=LiveProjectionR24.rolledBack(cause);
                assertEquals(op.startsWith("R914")&&out==DatabaseCoordinator.CommitOutcome.ROLLED_BACK,yes);
                if(yes)admitted++;
            }
        }
        assertEquals(1,admitted);assertFalse(LiveProjectionR24.rolledBack(new IllegalStateException()));
    }
    @Test public void aSlowSnapshotCannotOverwriteTheProjectionThatArrivedDuringPublication()throws Exception{
        LiveProjectionR24.Cadence pulse=new LiveProjectionR24.Cadence();
        AtomicInteger observed=new AtomicInteger(1);
        var values=new ArrayList<Integer>();
        CountDownLatch sampled=new CountDownLatch(1),finish=new CountDownLatch(1);
        Runnable writer=()->{
            int v=observed.get();
            sampled.countDown();
            try{assertTrue(finish.await(5,TimeUnit.SECONDS));}
            catch(InterruptedException e){throw new AssertionError(e);}
            values.add(v);
        };
        var work=new FutureTask<Void>(()->{pulse.request(writer);return null;});
        Thread background=new Thread(work);
        background.start();
        try{
            assertTrue(sampled.await(5,TimeUnit.SECONDS));
            for(int i=2;i<=128;i++){
                observed.set(i);
                pulse.request(writer);
            }
        }finally{finish.countDown();}
        work.get(5,TimeUnit.SECONDS);
        assertEquals(Arrays.asList(1,128),values);
        try{pulse.request(()->{throw new IllegalStateException("write failed");});fail();}
        catch(IllegalStateException expected){assertEquals("write failed",expected.getMessage());}
        observed.set(129);
        pulse.request(writer);
        assertEquals(Arrays.asList(1,128,129),values);
    }
}
