package com.ethk3.novaonepro;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/** A mailbox for replaceable post-commit projections. The HTTP proof, draw
 * transaction and settlement obligations are never stored in this mailbox. */
final class FetchHandoffR35 {
    enum Kind { CADENCE, NEW_HEAD, SAME_HEAD, PROVIDER, FAILURE, INGEST, COMMITTED, RECONCILE, NOTIFICATION, BACKGROUND_CAPABILITY }
    interface Queue { boolean post(Runnable work); }
    private final EnumMap<Kind,Ticket> queued=new EnumMap<>(Kind.class);
    private final LongSupplier monotonic;
    private long generation,merged,rejected,completed,invalidated,maxDelay,maxRun;
    private final class Ticket implements Runnable {
        final Kind kind;
        final long generation,at;
        Runnable work;
        Ticket(Kind kind,Runnable work){
            this.kind=kind;this.work=work;generation=FetchHandoffR35.this.generation;
            at=monotonic.getAsLong();
        }
        @Override public void run(){
            Runnable selected;
            synchronized(FetchHandoffR35.this){
                if(queued.get(kind)!=this||generation!=FetchHandoffR35.this.generation)return;
                queued.remove(kind);
                selected=work;work=null;
            }
            long begin=monotonic.getAsLong();
            try{selected.run();}
            finally{
                long end=monotonic.getAsLong();
                synchronized(FetchHandoffR35.this){
                    if(generation==FetchHandoffR35.this.generation){
                        completed++;maxDelay=Math.max(maxDelay,begin-at);maxRun=Math.max(maxRun,end-begin);
                    }
                }
            }
        }
    }
    FetchHandoffR35(LongSupplier clock){monotonic=clock;}
    synchronized void reset(long fence){
        generation=fence;
        for(Ticket t:queued.values())t.work=null;
        invalidated+=queued.size();queued.clear();
    }
    synchronized boolean offer(long fence,Kind kind,Queue queue,Runnable work){
        if(generation!=fence||queue==null||work==null){rejected++;return false;}
        Ticket pending=queued.get(kind);
        if(pending!=null){pending.work=work;merged++;return true;}
        Ticket ticket=new Ticket(kind,work);
        queued.put(kind,ticket);
        if(queue.post(ticket))return true;
        if(queued.get(kind)==ticket)queued.remove(kind);
        rejected++;return false;
    }
    synchronized Map<String,Object> snapshot(){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("generation",generation);out.put("pending",queued.size());out.put("merged",merged);
        out.put("invalidated",invalidated);out.put("rejected",rejected);out.put("completed",completed);
        out.put("maximumQueueMs",maxDelay);out.put("maximumRunMs",maxRun);
        return out;
    }
}
