package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.BuildConfig;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static com.ethk3.novaonepro.strategyv2.FactoryCapabilityExperimentR31.Independent;
import static com.ethk3.novaonepro.strategyv2.QualityExperimentR341.*;

/** Offline Q08 driver. Original generation, scoring and ledger code in each worker.
 * Only the coordinator is allowed to commit trials, always in registration order. */
public final class MeasuredFactory35 {
    private static final int[] TIERS={0,34,37,40};
    private static final int[] ORDER={0,34,37,40,0,0,0,0,0};

    static final class Book implements AutoCloseable {
        final int tier;
        final Path home;
        final String source;
        final FactoryCapabilityExperimentR31 journal;
        private final FileChannel channel;
        private final FileLock lock;

        Book(String source,int tier,Path root)throws Exception {
            this.tier=tier;this.source=source;this.home=root.resolve(String.valueOf(tier));
            Files.createDirectories(home);
            channel=FileChannel.open(home.resolve("factory.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
            try {
                lock=channel.tryLock();
                if(lock==null)throw new IllegalStateException("FACTORY_OUTPUT_BUSY");
                // Registration, durable recovery and checks of every original use
                // the existing serial entry before any search work can start.
                run(source,home,0,tier);
                Path file=home.resolve("checkpoint.json");
                journal=Files.exists(file)?FactoryCapabilityExperimentR31.restore(read(file)):
                        new FactoryCapabilityExperimentR31(source,tier);
                journal.nextSlot();
            } catch(Exception|Error e){channel.close();throw e;}
        }

        void append(Job job,Independent unit)throws Exception{
            if(job.book!=this||job.ordinal!=journal.nextSlot())throw new IllegalStateException("FACTORY_SLOT_ORDER");
            journal.acceptNext(unit);
            write(home.resolve("checkpoint.json"),journal.snapshot());
            var trial=journal.pendingArtifact();
            preserveTrial(home.resolve("trials"),trial);
            publishSummary(home,journal);
            // The worker file is a transient recovery copy only. Read the
            // authoritative saved bytes before reclaiming that scratch space.
            String name=trial.get("arm")+"-"+trial.get("seed")+".json";
            if(!read(home.resolve("trials").resolve(name)).equals(JsonR27.write(trial)))
                throw new IllegalStateException("FACTORY_RAW_READBACK");
            System.out.println("Q08_COMMITTED tier="+tier+" ordinal="+job.ordinal+" "+name+
                    " status="+trial.get("status")+" reason="+trial.get("reason")+" hash="+trial.get("inputSha256"));
            Files.deleteIfExists(job.scratch);
        }

        @Override public void close()throws Exception {
            try{journal.close();}finally{try{lock.close();}finally{channel.close();}}
        }
    }

    static final class Job implements Callable<Independent> {
        final Book book;final int ordinal;final Path scratch;final int maxSteps;
        Job(Book b,int n,int maxSteps){
            book=b;ordinal=n;this.maxSteps=maxSteps;
            scratch=b.home.resolve("worker-"+n+".cursor");
        }
        @Override public Independent call()throws Exception{
            var x=new Independent(book.source,book.tier,ordinal);
            try{
                if(Files.exists(scratch))x.resume(read(scratch));
                for(int step=0;!x.finished()&&step<maxSteps;step++){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                    x.advance();
                    write(scratch,x.checkpoint());
                    System.out.println("Q08_DURABLE_STEP tier="+book.tier+" ordinal="+ordinal+
                            " invocationStep="+(step+1)+" complete="+x.finished());
                }
                return x;
            }catch(Exception|Error failure){x.close();throw failure;}
        }
    }

    static boolean measure(String source,Path root,int workers,int maxSteps)throws Exception{
        if(!source.matches("[a-f0-9]{40}")||!source.equals(BuildConfig.SOURCE_COMMIT_R26))
            throw new IllegalArgumentException("FACTORY_BUILD_MISMATCH");
        if(workers<1||workers>4||maxSteps<1)throw new IllegalArgumentException("FACTORY_WORKERS_OR_STEPS");
        Map<Integer,Book> books=new LinkedHashMap<>();
        ExecutorService pool=Executors.newFixedThreadPool(workers);
        try{
            for(int tier:TIERS)books.put(tier,new Book(source,tier,root));
            var pending=new ArrayDeque<Job>();
            Map<Integer,Integer> next=new HashMap<>();
            for(int replication=0;replication<20;replication++){
                for(int tier:ORDER){
                    Book book=books.get(tier);int index=next.merge(tier,1,Integer::sum)-1;
                    if(index>=book.journal.nextSlot())pending.add(new Job(book,index,maxSteps));
                }
            }
            Map<Job,Future<Independent>> active=new LinkedHashMap<>();
            while(!pending.isEmpty()||!active.isEmpty()){
                while(!pending.isEmpty()&&active.size()<workers){
                    Job job=pending.remove();active.put(job,pool.submit(job));
                }
                var current=active.entrySet().iterator().next();
                try(Independent original=current.getValue().get()){
                    if(!original.finished()){
                        // Bounded diagnostics can end between steps. Preserve all
                        // workers' checkpoints, issue no partial quality decision.
                        for(var f:active.values())if(f!=current.getValue())f.get().close();
                        return false;
                    }
                    current.getKey().book.append(current.getKey(),original);
                }
                active.remove(current.getKey());
            }
            boolean qualified=true;
            for(Book b:books.values()){
                if(!b.journal.complete())throw new IllegalStateException("FACTORY_MISSING_ORIGINAL");
                qualified&=run(source,b.home,0,b.tier);
            }
            return qualified;
        }finally{
            pool.shutdownNow();
            if(!pool.awaitTermination(30,TimeUnit.MINUTES))throw new IllegalStateException("FACTORY_DRAIN_TIMEOUT");
            for(var book:books.values())book.close();
        }
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=4)throw new IllegalArgumentException("source output workers step-limit");
        if(!measure(args[0],Path.of(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3])))System.exit(2);
    }
}
