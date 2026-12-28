package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.research.slowstage.StageClock.Lane;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Serial shadow owner. HTTP and settlement callers only wake the queue.
 * No main-database transaction, analysis lease or official action is taken. */
final class ShadowPipelineR35 {
    private static final String GAME=ShadowFrameR35.GAME;
    private final Supplier<SQLiteDatabase> source;
    private final LongSupplier wall,mono,skew;
    private VisibleHistoryR35.Prefix prefix;
    private String session,receiptAfter="";
    private long seedAt,checkedDisputes;
    private ShadowFrameR35 pending;
    private final TrialPipelineR35 trials;
    private final TrialLearningR35 feedback;
    private com.ethk3.novaonepro.research.slowstage.TrialStoreR35.Seal trial;
    private static void rejected(Map<String,Object> report,RuntimeException e){
        String reason=e.getMessage();
        report.put("trialError",reason!=null&&reason.startsWith("R35_")?reason:e.getClass().getSimpleName());
    }

    ShadowPipelineR35(Supplier<SQLiteDatabase> source,LongSupplier wall,LongSupplier mono,LongSupplier skew){
        this.source=source;this.wall=wall;this.mono=mono;this.skew=skew;trials=new TrialPipelineR35(wall,mono,skew);
        feedback=new TrialLearningR35(trials);
    }
    private static void need(boolean ok,String code){if(!ok)throw new IllegalStateException("R35_SHADOW_"+code);}
    static boolean unopened(SQLiteDatabase db,String target){
        try(Cursor c=db.rawQuery("SELECT issue FROM main.draws ORDER BY issue DESC LIMIT 1",null)){
            return c.moveToFirst()&&TargetIssueResolver.previous(target).equals(c.getString(0));
        }
    }
    private boolean freeze(StageClock ledger,SQLiteDatabase db,String issue,Lane lane,Map<String,Object> report){
        long now=wall.getAsLong();
        if(pending!=null&&(!issue.equals(pending.target)||pending.lane!=lane))pending=null;
        long fence=StageClock.cutoff(issue,lane);
        if(now>fence)return false;
        if(!unopened(db,issue)){
            report.put("shadowWait","BASE_NOT_CURRENT");pending=null;return false;
        }
        boolean resumed=pending!=null;
        if(pending==null){
            if(now>=fence)return false;
            var head=VisibleHistoryR35.capture(db,issue,1,fence,wall,mono);
            if(head.depth!=1){
                report.put("shadowWait",head.reason);report.put("gap",head.gap);return false;
            }
            LiveWindowR35 w=LiveWindowR35.verified(head.history().get(0),issue);
            need(w!=null,"CALENDAR");
            long cutoff=lane==Lane.EARLY?w.cutoff:fence;
            long deadline=lane==Lane.EARLY?w.deadline:StageClock.deadline(issue,lane);
            if(head.latest>=cutoff)return false;
            var state=new ShadowFrameR35.State(ledger,GAME,issue,seedAt);
            if(state.published>=cutoff){report.put("shadowWait","PUBLICATION_LATE");return false;}
            var selected=VisibleHistoryR35.extend(db,issue,cutoff,prefix,wall,mono);
            if(selected==null)return false;
            report.put("shadowDepth",selected.depth);report.put("gap",selected.gap);
            // Widths stay numeric in the matrix. JSON object names must be strings
            // before this nested snapshot reaches the heartbeat and report codecs.
            Map<String,Integer> windows=new java.util.LinkedHashMap<>();
            for(Map.Entry<Integer,Integer> window:selected.supports().entrySet())
                windows.put(Integer.toString(window.getKey()),window.getValue());
            report.put("supports",java.util.Collections.unmodifiableMap(windows));
            report.put("alarmAvailable",selected.alarmAvailable());
            if(!R36AnalysisHistoryPolicyR364.shadow(selected.depth)){
                report.put("shadowWait","DEPTH_"+selected.reason);return false;
            }
            pending=ShadowFrameR35.create(ledger,GAME,session,lane,selected,state,deadline);
            trial=null;
        }
        // The trial's independent model and queue snapshot must be
        // observed strictly before the first unobservable millisecond.
        if(wall.getAsLong()<pending.source.cutoff){
            try{trial=trials.capture(ledger,db,pending);}
            catch(RuntimeException e){trial=null;rejected(report,e);}
        }
        long at=wall.getAsLong();
        if(at<=Math.max(pending.source.latest,pending.published)){report.put("shadowWait","SAME_TICK");return false;}
        var frame=pending;pending=null;
        need(LiveWindowR35.stable(skew.getAsLong())
                &&LiveWindowR35.stable((at-frame.source.readAt)-(mono.getAsLong()-frame.source.readMono)),"CLOCK");
        if(resumed)frame.source.compare(db);
        need(unopened(db,issue)&&frame.version.equals(ledger.version(GAME)),"REVISED");
        var ack=frame.freeze(ledger,wall.getAsLong(),trial);trial=null;
        report.put("frameAck",ack.state);report.put("frameAt",ack.returned);
        if(!ack.durable()){ledger.note(GAME,issue,"FRAME_ACK_"+lane,ack.state);return false;}
        var read=ledger.frame(GAME,issue,lane);
        need(read!=null&&frame.id.equals(read.id)&&read.depth==frame.source.depth,"RECEIPT");
        report.put("frameId",frame.id);report.put("version",read.version);
        report.put("latest",read.latest);report.put("feedback",read.feedback);report.put("published",read.published);
        report.put("shadowDepth",read.depth);report.put("lane",lane.name());
        return true;
    }

    private void finish(StageClock ledger,SQLiteDatabase db,String issue,Lane lane,Map<String,Object> report){
        long started=mono.getAsLong(),initial=wall.getAsLong();
        var frozen=ledger.readAck(GAME,issue,"FRAME_"+lane);
        if(!frozen.durable()){
            report.put("shadowWait","FRAME_"+frozen.state);return;
        }
        ShadowFrameR35 original=ShadowFrameR35.read(ledger,GAME,issue,lane);
        if(initial>original.deadline||initial<frozen.returned){
            report.put("shadowWait","FRAME_EXPIRED");return;
        }
        // Recovery deliberately reconstructs the frame, including its original
        // publication. Never select a newer model after a crash or a slow write.
        var forecast=ResearchSurfaceR35.decide(ledger,original);
        original.source.compare(db);
        need(unopened(db,issue),"OPENED");
        long at=wall.getAsLong();
        need(at>=initial&&LiveWindowR35.stable(skew.getAsLong())
                &&LiveWindowR35.stable(at-initial-(mono.getAsLong()-started)),"CLOCK");
        if(at>original.deadline){report.put("shadowWait","COMPUTE_LATE");return;}
        var ack=ledger.finish(GAME,issue,lane,at,forecast.action,forecast.proof(),original.deadline);
        report.put("actionAck",ack.state);report.put("actionAt",ack.returned);
        report.put("inferAndConfirmMs",mono.getAsLong()-started);
        if(!ack.durable()){ledger.note(GAME,issue,"END_ACK_"+lane,ack.state);return;}
        ResearchSurfaceR35.verify(ledger,original,forecast);
        report.put(lane==Lane.EARLY?"early":"background",forecast.action);
        report.put("shadowDecision",forecast.reason);report.put("shadowProof",forecast.digest);
    }

    private void receive(StageClock ledger,SQLiteDatabase db,String current,boolean urgent,Map<String,Object> report){
        String issue=TargetIssueResolver.previous(current),before=TargetIssueResolver.previous(issue);
        boolean delivered=false;
        for(String exact:ledger.unreceived(GAME,before,issue,1)){
            delivered=SettlementReceiptR35.deliver(db,ledger,exact,wall,report);
            if(delivered||urgent)return;
        }
        if(urgent)return;
        var overdue=ledger.unreceived(GAME,receiptAfter,before,4);
        if(overdue.isEmpty()){receiptAfter="";return;}
        for(String older:overdue){
            receiptAfter=older;
            if(SettlementReceiptR35.deliver(db,ledger,older,wall,report))break;
        }
    }

    void turn(StageClock ledger,StageClock.Turn step,String currentSession,Map<String,Object> report){
        SQLiteDatabase db=source.get();
        need(db!=null&&db.isOpen()&&!db.inTransaction()
                &&ledger.owner().equals(RuntimeObservationScopeR341.databaseIdentity(db)),"DATABASE");
        if(!currentSession.equals(session)){
            prefix=null;pending=null;receiptAfter="";checkedDisputes=0;
            seedAt=ledger.seed(GAME,ShadowFrameR35.ABI,ShadowFrameR35.seed());
            session=currentSession;
            try{trials.start(ledger,session);}catch(RuntimeException e){rejected(report,e);}
        }
        long checked=SettlementDisputeR35.checkShadow(db,ledger,GAME,checkedDisputes);
        checkedDisputes=Math.abs(checked);
        if(checked<0){report.put("shadowWait","RECHECKING_SETTLEMENTS");return;}
        String issue=step.target;
        long now=wall.getAsLong(),until=StageClock.due(issue)-now;
        if(until<=0L)return;
        boolean early=now<=StageClock.deadline(issue,Lane.EARLY);
        receive(ledger,db,issue,early,report);
        Lane lane=early?Lane.EARLY:Lane.BACKGROUND;
        String status=early?step.early:step.background;
        boolean eligible=!step.identity.isEmpty()&&(early||"MISSED".equals(step.early));
        if(eligible&&"WAIT".equals(status)&&freeze(ledger,db,issue,lane,report)){
            status="FROZEN";
            report.put(early?"early":"background",status);
        }
        if(eligible&&"FROZEN".equals(status))finish(ledger,db,issue,lane,report);
        if(eligible){
            try{trials.act(ledger,db,issue,lane,report);}catch(RuntimeException e){rejected(report,e);}
        }
        if(!early&&"MISSED".equals(step.early)&&"MISSED".equals(step.background)){
            ledger.note(GAME,issue,"UNAVAILABLE","BOTH_MISSED");
        }
        // Only in the shadow owner's idle interval. Early reconstruction and
        // official writes never wait for an evaluation or a checkpoint.
        if(!early&&until>8000L){
            ShadowLearningR35.update(db,ledger,wall,report);
            try{feedback.update(ledger,db,wall,report);}catch(RuntimeException e){rejected(report,e);}
        }
        // Build the next immutable prefix only when the current decision window
        // has passed. Reuse does not imply it remains valid next minute.
        if(until>=15000L&&until<=40000L&&unopened(db,issue)
                &&(prefix==null||!prefix.source.target.equals(issue))){
            var p=VisibleHistoryR35.prepare(db,issue,wall,mono);
            ShadowFrameR35.prepare(ledger,p.source);
            prefix=p;
            report.put("preparedThrough",TargetIssueResolver.previous(issue));
            report.put("preparedDepth",p.source.depth);
        }
    }
}
