package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import com.ethk3.novaonepro.AnalysisSingleFlightR36.Request;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import com.ethk3.novaonepro.strategyv2.LiveOpeningR24;
import com.ethk3.novaonepro.strategyv2.LiveShadowsR27;
import com.ethk3.novaonepro.strategyv2.RuntimeCoordinatorR26;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

/** Owned by one AutoFetchService. A lost timer is recovered by submitting the
 * original durable request again. No callback can grant a claim or alter a draw. */
final class SelectionDispatchR24 {
    interface Submit { void run(Request request, Cut cut); }
    static SelectionWindowR24.Key key(Request r){
        return new SelectionWindowR24.Key(AppConfig.LOTTERY_CODE,r.baseIssue,r.targetIssue,r.generation,r.requestHash);
    }
    static final class Cut {
        final SelectionWindowR24.Key key;
        final String boot,reason,consent;
        final long wall,mono,limit,started,reserve,liveFence,requestAt,deadline;
        Cut(Request r,String boot,String reason,String consent,long wall,long mono,long limit,long started,
                long reserve,long liveFence){
            key=key(r); requestAt=r.requestAt; deadline=r.deadlineAt; this.boot=boot;this.reason=reason;this.consent=consent;this.wall=wall;this.mono=mono;
            this.limit=limit;this.started=started;this.reserve=reserve;this.liveFence=liveFence;
        }
        static Cut immediate(Request r,String reason){
            long wall=System.currentTimeMillis(),mono=TimeSourceR811.monoNowMs();
            return new Cut(r,IssueTimelineWriterR30.bootId(),reason,"",wall,mono,
                    Math.min(mono,r.earlyMonoR35()-1000),mono,0,0);
        }
        boolean matches(Request r){return r!=null&&key.equals(key(r));}
    }
    private final SelectionWindowR24.Budget observed=new SelectionWindowR24.Budget();
    private final AtomicReference<SelectionWindowR24.Anchor> anchor=new AtomicReference<>();
    private final AtomicReference<Pending> pending=new AtomicReference<>();
    private final ThreadLocal<Cut> admitted=new ThreadLocal<>();
    void draw(Models.Draw draw,long wall,long mono){
        if(draw==null||wall<=0||mono<=0||draw.openTime<=0)return;
        SelectionWindowR24.Anchor next=new SelectionWindowR24.Anchor(draw.issue,IssueTimelineWriterR30.bootId(),
                draw.openTime,wall,mono);
        anchor.updateAndGet(old->old==null||TargetIssueResolver.compare(next.base,old.base)>0?next:old);
    }
    void enter(Cut cut){
        admitted.set(cut);
        SelectionReceiptR24.enter(cut);
    }
    void exit(){
        admitted.remove();
        SelectionReceiptR24.exit();
    }
    void measured(Request r,long wall,long mono,boolean readBack){
        Cut cut=admitted.get();
        if(cut==null||!cut.matches(r))return;
        observed.observe(TargetIssueResolver.sequenceOrdinalSU1(r.targetIssue),mono-cut.started,
                readBack&&cut.boot.equals(IssueTimelineWriterR30.bootId())
                &&r.eligibleR35(wall,mono,0));
    }
    void reset(){
        anchor.set(null);observed.observe(0,0,false);
        Pending old=pending.getAndSet(null);
        if(old!=null)old.cancel();
    }

    static boolean current(DbStore store,Request r,long wall,long mono){
        if(r==null||!r.valid()||!r.eligibleR35(wall,mono,1)
                ||!TargetIssueResolver.exact(r.baseIssue,r.targetIssue).valid)return false;
        SQLiteDatabase db=store.readable();
        if(db.inTransaction()||!AnalysisRequestStoreR36.availableBeforeClaimR24(db,r,wall))return false;
        Models.Draw head=store.getLatestDraw();
        return head!=null&&r.baseIssue.equals(head.issue)
                &&TargetIssueResolver.predrawDeadlineWallR20261008(head)==r.deadlineAt;
    }
    private static boolean blocked(){
        return SettlementExecutionGateR819.isActive()||RealtimePressureGateR811.hasActiveCriticalWork()
                ||AnalysisSingleFlightR36.shared().currentLease()!=null;
    }

    /** Return an immediate reason, or null if this durable request is already covered. */
    String offer(DbStore store,Request r,Handler handler,RuntimeCoordinatorR26 runtime,
                    BooleanSupplier active,Submit submit){
        long wall=System.currentTimeMillis(),mono=TimeSourceR811.monoNowMs();
        if(!r.eligibleR35(wall,mono,1))return null;
        Pending old=pending.get();
        if(old!=null){
            if(old.race.key.equals(key(r))&&old.handler==handler
                    &&old.runtime==runtime&&old.active.getAsBoolean()){
                if(mono>=old.race.until)old.timeout();
                return null;
            }
            if(TargetIssueResolver.compare(old.request.targetIssue,r.targetIssue)>0
                    ||(old.request.targetIssue.equals(r.targetIssue)&&old.request.generation>r.generation))return null;
            if(pending.compareAndSet(old,null))old.cancel();
        }
        if(runtime==null||!runtime.liveOwnerR24(store))return "NO_LIVE_OWNER";
        if(blocked())return "CRITICAL_OWNER_BUSY";
        SelectionWindowR24.Anchor first=anchor.get();
        if(first==null||TimeSourceR811.detectSkew().excessive)return "NO_TRUSTED_BOOT_SAMPLE";
        long target=TargetIssueResolver.sequenceOrdinalSU1(r.targetIssue);
        long reserve=observed.reserve(target);
        if(reserve==0)return "NO_MEASURED_BUDGET";
        String boot=IssueTimelineWriterR30.bootId();
        long end=Math.min(first.limit(r.baseIssue,boot,wall,mono,r.deadlineAt,r.deadlineMonoAt,
                reserve,LiveShadowsR27.FREEZE_MARGIN_MS),r.earlyMonoR35()-reserve);
        if(end<=mono)return "NO_EARLY_SLACK";
        if(end==0)return "NO_PROTECTED_SLACK";
        SQLiteDatabase db=store.readable();
        if(db.inTransaction())return "WRITER_ACTIVE";
        RealConsentR24.State consent=RealConsentR24.capture(db);
        if(!consent.problem(RealConsentR24.Route.R31_R27).isEmpty())return "NO_CURRENT_R27_GRANT";
        if(!LiveOpeningR24.possible(db,target))return "NO_DUE_REGISTRATION_OR_ALREADY_DECIDED";
        if(!current(store,r,System.currentTimeMillis(),TimeSourceR811.monoNowMs())||!active.getAsBoolean())return null;
        Pending next=new Pending(store,r,handler,runtime,active,submit,boot,consent.id,reserve,end);
        if(!pending.compareAndSet(null,next)){
            Pending other=pending.get();
            if(other!=null&&other.race.key.equals(key(r)))return null;
            return "OWNER_CHANGED";
        }
        try {
            long delay=end-TimeSourceR811.monoNowMs();
            if(delay>0&&!blocked()&&handler.postDelayed(next.timer,delay)
                    &&runtime.wakeLiveR24(store,target,end,next)){
                if(next.race.done.get())runtime.detachLiveR24(next);
                return null;
            }
        }catch(RuntimeException unavailable){
            if(!next.cancel())return null;
            throw unavailable;
        }
        return next.cancel()?"WAKE_UNAVAILABLE":null;
    }

    private final class Pending implements LiveOpeningR24.Listener {
        final DbStore store;final Request request;final Handler handler;
        final RuntimeCoordinatorR26 runtime;final BooleanSupplier active;final Submit submit;
        final String boot,consent;final long reserve;
        final SelectionWindowR24.Race race;
        final Runnable timer=this::timeout;
        Pending(DbStore store,Request request,Handler handler,RuntimeCoordinatorR26 runtime,BooleanSupplier active,
                Submit submit,String boot,String consent,long reserve,long until){
            this.store=store;this.request=request;this.handler=handler;this.runtime=runtime;this.active=active;
            this.submit=submit;this.boot=boot;this.consent=consent;this.reserve=reserve;
            race=new SelectionWindowR24.Race(key(request),until);
        }
        @Override public void returned(RuntimeCoordinatorR26.Claim claim){
            if(!race.done.get())handler.post(()->finish(claim));
        }
        boolean cancel(){
            if(!race.stop())return false;
            detach();return true;
        }
        void detach(){
            pending.compareAndSet(this,null);handler.removeCallbacks(timer);runtime.detachLiveR24(this);
        }
        void timeout(){
            long now=TimeSourceR811.monoNowMs();
            if(!race.done.get()&&now<race.until){
                if(!handler.postDelayed(timer,race.until-now))cancel();
                return;
            }
            finish(null);
        }
        void finish(RuntimeCoordinatorR26.Claim claim){
            if(race.done.get()||pending.get()!=this)return;
            long wall=System.currentTimeMillis(),mono=TimeSourceR811.monoNowMs();
            boolean ready=claim!=null&&mono<race.until;
            if(!race.win(ready,mono))return;
            try{
                if(!active.getAsBoolean()||!boot.equals(IssueTimelineWriterR30.bootId())
                        ||!current(store,request,wall,mono))return;
                boolean verified=runtime.liveOwnerR24(store)&&!TimeSourceR811.detectSkew().excessive;
                RealConsentR24.State actual=RealConsentR24.capture(store.readable());
                verified&=consent.equals(actual.id)&&actual.problem(RealConsentR24.Route.R31_R27).isEmpty();
                if(ready&&verified){
                    try{RuntimeCoordinatorR26.requireFence(store.readable(),claim);}
                    catch(IllegalStateException stale){verified=false;}
                }
                wall=System.currentTimeMillis();mono=TimeSourceR811.monoNowMs();
                if(wall>=request.deadlineAt||mono>=request.deadlineMonoAt||pending.get()!=this||!active.getAsBoolean())return;
                ready&=mono<race.until;
                // The independently recorded return, not a callback, proves
                // readiness. A stale lease cannot expand this cutoff.
                Cut cut=new Cut(request,boot,!verified?"NOTIFICATION_STALE":ready?"LIVE_RETURNED":"ORIGINAL_CUTOFF",
                        consent,wall,mono,verified?Math.min(mono,race.until):0,mono,reserve,
                        verified&&ready?claim.fence:0);
                submit.run(request,cut);
            }catch(RuntimeException unavailable){
                // Do not turn a callback failure into a second execution attempt.
                // Leave the original durable request for the existing watchdog.
                android.util.Log.w("STARCORE","R24_HANDOFF_DURABLE_RETRY "+unavailable.getClass().getSimpleName());
            }finally{detach();}
        }
    }
}
