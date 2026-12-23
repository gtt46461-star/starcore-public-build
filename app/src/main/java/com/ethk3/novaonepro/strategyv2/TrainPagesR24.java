package com.ethk3.novaonepro.strategyv2;

import java.util.function.*;
import static com.ethk3.novaonepro.strategyv2.ResearchPoolR27.Outcome;

/**
 * Reuse the unspent part of a worker grant during historical learning.
 * No cursor, sample, RNG, optimizer state or commit is shared between
 * two pages. Each step still reopens its predecessor and publishes its
 * own fenced, independently restartable receipt. A checkpoint may end
 * exactly where a preemption or a phase transition intervenes.
 */
final class TrainPagesR24 {
    private TrainPagesR24(){}
    interface Page {Outcome run()throws Exception;}
    static Outcome run(RuntimeR27 rt,ResearchPoolR27.Worker w)throws Exception{
        var first=rt.atomSessionR30;
        // Keep restoration, corrections, validation, live prediction and
        // the ten reveal updates on their existing single-step pathway.
        if(first==null||!first.denseR24()||first.needsValidationRoleMigration||
                !"TRAIN".equals(first.phase)||first.cachePeriod!=first.cacheEndR24()||
                !CooperativeContinuationR26.installed())return AtomNetRuntimeR30.step(rt,w);
        int epoch=first.epoch;
        long completed=first.pretrainSamples;
        String dataset=first.datasetHash;
        return train(()->AtomNetRuntimeR30.step(rt,w),()->{
            var head=rt.atomSessionR30;
            return head!=null&&dataset.equals(head.datasetHash)&&head.epoch==epoch&&
                    !head.needsValidationRoleMigration&&"TRAIN".equals(head.phase)&&
                    head.cachePeriod==head.cacheEndR24()&&head.pretrainSamples>completed&&
                    !w.cancelled()&&!w.pool().narrow(System.currentTimeMillis());
        },CooperativeContinuationR26::remainingGrantR24,System::nanoTime);
    }
    static Outcome train(Page page,BooleanSupplier eligible,LongSupplier grant,LongSupplier clock)throws Exception{
        long until=grant.getAsLong(),total=0,peak=0,previous=-1;
        while(true){
            long from=clock.getAsLong();
            Outcome last=page.run();
            if(last.units<=0||last.reason!=null){
                // Preserve a first-page wait. Later idle probes have not
                // committed another unit; report the last actual frontier.
                return total==0?last:Outcome.progress(total,previous);
            }
            if(previous>=0&&last.cursor<=previous)throw new IllegalStateException("R24_TRAIN_CURSOR_REUSE");
            previous=last.cursor;
            total=Math.addExact(total,last.units);
            long now=clock.getAsLong(),cost=now-from;
            peak=Math.max(peak,cost);
            if(until==0||cost<=0||last.units!=AtomNetTrainerR27.BATCH||until-now<=peak||
                    !eligible.getAsBoolean()||until!=grant.getAsLong()||until-clock.getAsLong()<=peak)
                return Outcome.progress(total,last.cursor);
            CooperativeContinuationR26.poll();
            // A suspend/resume inside poll closes the old grant. Leave the
            // replacement to the scheduler, even under a larger new budget.
            if(grant.getAsLong()!=until)return Outcome.progress(total,last.cursor);
        }
    }
}
