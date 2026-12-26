package com.ethk3.novaonepro;

import android.os.Handler;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongPredicate;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Owns a single calendar appointment and ledger connection on a serial
 * Handler. Signals from fetch/settlement do no I/O and cannot start HTTP. */
final class StageSessionR35 {
    private static final String GAME=StageClock.PROTOCOL;
    private final ServiceLoopTicketR341 ticket;
    private final ServiceLoopTicketR341.Queue queue;
    private final LongPredicate active;
    private final Supplier<StageClock> open;
    private final LongSupplier wall,mono,skew;
    private final Supplier<String> process,boot;
    private volatile long generation;
    private volatile Map<String,Object> status=Collections.emptyMap();
    // The following fields are confined to the calendar owner.
    private StageClock ledger;
    private final ShadowPipelineR35 pipeline;
    private String session,processId,bootId;
    private long owner;

    StageSessionR35(Handler handler,LongPredicate active,Supplier<StageClock> open,
                    Supplier<android.database.sqlite.SQLiteDatabase> source){
        this(new ServiceLoopTicketR341.Queue(){
            public boolean post(Runnable task,long delay){return handler.postDelayed(task,delay);}
            public void remove(Runnable task){handler.removeCallbacks(task);}
        },active,open,TimeSourceR811::wallNowMs,TimeSourceR811::monoNowMs,
              ()->TimeSourceR811.detectSkew().deltaMs,ProcessBootIdentityR906::id,IssueTimelineWriterR30::bootId,source);
    }

    StageSessionR35(ServiceLoopTicketR341.Queue queue,LongPredicate active,Supplier<StageClock> open,
                    LongSupplier wall,LongSupplier mono,LongSupplier skew,Supplier<String> process,Supplier<String> boot){
        this(queue,active,open,wall,mono,skew,process,boot,null);
    }
    StageSessionR35(ServiceLoopTicketR341.Queue queue,LongPredicate active,Supplier<StageClock> open,
                    LongSupplier wall,LongSupplier mono,LongSupplier skew,Supplier<String> process,Supplier<String> boot,
                    Supplier<android.database.sqlite.SQLiteDatabase> source){
        pipeline=source==null?null:new ShadowPipelineR35(source,wall,mono,skew);
        this.queue=queue;this.active=active;this.open=open;
        this.wall=wall;this.mono=mono;this.skew=skew;this.process=process;this.boot=boot;
        // A waking draw has only four seconds to freeze. The normal one-second
        // overdue grace for HTTP must not delay this independent appointment.
        this.ticket=new ServiceLoopTicketR341(mono,0);
    }

    void reset(long next,boolean stopped){
        long old=generation;
        generation=next;
        ticket.reset(next);
        if(old==0)return;
        long at=wall.getAsLong(),elapsed=mono.getAsLong();
        if(!queue.post(()->close(old,stopped,at,elapsed),0))
            status=Collections.singletonMap("error","R35_CLOSE_POST_REJECTED");
    }

    private void close(long old,boolean stopped,long at,long elapsed){
        if(ledger==null||owner!=old)return;
        try(StageClock previous=ledger){
            previous.session(GAME,session,old,processId,bootId,ReleaseManifestR926.MANIFEST_SHA256,
                    at,elapsed,stopped?"STOPPED":"DESTROYED");
        }catch(RuntimeException error){
            status=Collections.singletonMap("error",code(error));
        }finally{ledger=null;owner=0;}
    }

    private boolean current(long gen){return generation==gen&&active.test(gen);}
    void signal(long gen){schedule(gen,0);}
    private void schedule(long gen,long delay){
        if(!current(gen))return;
        if(ticket.request(gen,queue,queue,delay,true,()->run(gen))==ServiceLoopTicketR341.Result.REJECTED)
            status=Collections.singletonMap("error","R35_CALENDAR_POST_REJECTED");
    }
    private static String code(RuntimeException error){
        Error fatal=com.ethk3.novaonepro.strategyv2.FailureDispositionR31.processFatalCause(error);
        if(fatal!=null)throw fatal;
        String message=error.getMessage();
        return message!=null&&message.matches("R35_[A-Z_]{1,72}")?message:error.getClass().getSimpleName();
    }

    private boolean acquire(long gen){
        if(ledger!=null&&owner!=gen)throw new IllegalStateException("R35_OLD_OWNER");
        if(ledger!=null)return true;
        session=UUID.randomUUID().toString();
        processId=process.get();bootId=boot.get();
        StageClock pending=open.get();
        try{
            if(!current(gen))return false;
            pending.bindOwner(()->current(gen));
            pending.session(GAME,session,gen,processId,bootId,ReleaseManifestR926.MANIFEST_SHA256,
                    wall.getAsLong(),mono.getAsLong(),"START");
            ledger=pending;owner=gen;
            return current(gen);
        }finally{if(ledger!=pending)pending.close();}
    }

    static long delay(long now,boolean recovering){
        long t=StageClock.due(StageClock.targetAt(now));
        long distance=t-now;
        if(distance>=55000L)return Math.min(250L,distance-55000L+1L);
        if(distance>=5000L)return Math.min(recovering?250L:5000L,distance-5000L+1L);
        return Math.min(recovering?250L:5000L,distance);
    }
    private void run(long gen){
        if(!current(gen))return;
        long started=mono.getAsLong(),next=1000L;
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("generation",gen);
        row.put("protocol",GAME);
        try{
            long drift=skew.getAsLong();
            row.put("wallSkewMs",drift);
            if(!LiveWindowR35.stable(drift))throw new IllegalStateException("R35_CLOCK_SKEW");
            if(!acquire(gen))return;
            long now=wall.getAsLong();
            StageClock.Turn step=ledger.advance(GAME,now,4);
            if(!current(gen))return;
            row.put("session",session);row.put("process",processId);row.put("at",now);
            row.put("target",step.target);row.put("plan",step.identity);
            row.put("early",step.early);row.put("background",step.background);
            row.put("expired",step.expired);row.put("gaps",step.gaps);row.put("coverageThrough",step.through);
            if(step.pending!=null)row.put("pending",step.pending);
            if(pipeline!=null)pipeline.turn(ledger,step,session,row);
            next=delay(wall.getAsLong(),step.expired>=4||step.gaps>=4
                    ||step.through<StageClock.due(step.target)-60000L);
            if(row.get("trialCut") instanceof Long)
                next=Math.min(next,Math.max(1L,(Long)row.get("trialCut")-wall.getAsLong()));
            if(row.containsKey("trialReplay"))next=Math.min(next,250L);
            if("SAME_TICK".equals(row.get("shadowWait")))next=1L;
        }catch(RuntimeException error){
            row.put("error",code(error));
        }finally{
            if(current(gen)){
                row.put("elapsedMs",mono.getAsLong()-started);
                status=Collections.unmodifiableMap(row);
                schedule(gen,next);
            }
        }
    }
    Map<String,Object> snapshot(){
        Map<String,Object> copy=new LinkedHashMap<>(status);
        copy.put("ticket",ticket.snapshot());
        return copy;
    }
}
