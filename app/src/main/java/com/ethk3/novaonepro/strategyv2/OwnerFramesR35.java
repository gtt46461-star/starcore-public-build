package com.ethk3.novaonepro.strategyv2;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * ART can abort the entire process on a peer-suspension timeout. Every frame
 * here originates on its own thread. Neither a frozen reader nor a busy UI
 * must cooperate for the reporter to return. Samples are historical context,
 * independent from heartbeat, business evidence and selection.
 */
public final class OwnerFramesR35 {
    private OwnerFramesR35() {}

    private static final int SLOTS=256;
    private static final AtomicReferenceArray<Sample> recent=new AtomicReferenceArray<>(SLOTS);
    private static final ThreadLocal<Reader> observing=new ThreadLocal<>();
    private static volatile long requestNanos;
    private static int slot(Thread owner){return (int)(owner.getId()&(SLOTS-1));}

    public static final class Sample {
        private final WeakReference<Thread> owner;
        private final String nameAtSample;
        private final StackTraceElement[] stack;
        public final long atNanos;

        private Sample(Thread thread,long now){
            owner=new WeakReference<>(thread);
            nameAtSample=thread.getName();
            atNanos=now;
            StackTraceElement[] frames=new Throwable().getStackTrace();
            stack=frames.length<=40?frames:Arrays.copyOf(frames,40);
        }

        public StackTraceElement[] frames(int limit){
            return Arrays.copyOf(stack,Math.min(limit,stack.length));
        }

        private void append(StringBuilder out,int limit){
            out.append("OWNER_SAMPLE|nanoTime=").append(atNanos)
                    .append("|ageNs=").append(Math.max(0L,System.nanoTime()-atNanos))
                    .append("|historical=1\n");
            for(int i=0;i<stack.length&&i<limit;i++)out.append("  at ").append(stack[i]).append('\n');
        }
    }

    /** A slot collision loses a sample, never attributes it to a reused thread id. */
    public static Sample current(){
        Thread owner=Thread.currentThread();
        Sample sample=new Sample(owner,System.nanoTime());
        recent.set(slot(owner),sample);
        return sample;
    }

    static Sample last(Thread thread){
        Sample h=recent.get(slot(thread));
        return h!=null&&h.owner.get()==thread?h:null;
    }

    public static void request(){requestNanos=System.nanoTime();}

    /** Called at a normal loop boundary. No queued work, wait or per-tick allocation. */
    public static void offer(){
        long requested=requestNanos;
        if(requested==0L||System.nanoTime()-requested>60_000_000_000L)return;
        Sample h=last(Thread.currentThread());
        if(h==null||h.atNanos-requested<0)current();
    }

    /** Keep the sample with the invocation, not just its pooled executor thread. */
    public static final class Reader {
        private volatile Sample sample;

        public <V> V call(Callable<V> work)throws Exception{
            Reader parent=observing.get();
            observing.set(this);
            try{
                sample=current();
                return work.call();
            }finally{
                if(parent==null)observing.remove();else observing.set(parent);
            }
        }

        public void append(StringBuilder out,int limit){
            Sample own=sample;
            if(own==null){
                out.append("READER_NOT_SAMPLED\n");return;
            }
            // A pool worker may already be idle, renamed, or processing another request.
            out.append("READER_AT_SAMPLE|").append(own.nameAtSample).append('\n');
            own.append(out,limit);
        }
    }

    public static void readerBoundary(){
        Reader r=observing.get();
        if(r!=null)r.sample=current();
    }

    /** Enumerate metadata only. A report that did not observe a thread has no
     * stack for it. A stale sample is accompanied by its actual monotonic age. */
    public static String threads(boolean businessOnly,int maxFrames,int maxChars){
        Thread self=Thread.currentThread();
        ThreadGroup root=self.getThreadGroup();
        while(root.getParent()!=null)root=root.getParent();
        Thread[] threads=new Thread[1024];
        int n=root.enumerate(threads,true);
        Arrays.sort(threads,0,n,Comparator.comparing(Thread::getName));
        StringBuilder out=new StringBuilder();
        for(int i=0;i<n;i++){
            Thread thread=threads[i];
            String name=thread.getName();
            if(businessOnly && !(name.startsWith("eth_k3_")||name.startsWith("starcore")
                    ||name.startsWith("r927")||name.startsWith("api-")))continue;
            out.append("THREAD|").append(name).append('|').append(thread.getState())
                    .append("|prio=").append(thread.getPriority()).append('\n');
            Sample sample=thread==self?current():last(thread);
            if(sample==null)out.append("NO_OWNER_SAMPLE\n");
            else sample.append(out,maxFrames);
            if(out.length()>maxChars){
                out.setLength(maxChars);
                out.append("\nTRUNCATED\n");break;
            }
        }
        if(n==threads.length)out.append("THREAD_LIST_LIMIT\n");
        return out.toString();
    }
}
