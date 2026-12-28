package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.research.slowstage.TrialStoreR35;
import java.util.*;
import java.util.function.LongSupplier;
import static com.ethk3.novaonepro.TrialStateR35.*;
import static com.ethk3.novaonepro.ShadowFrameR35.GAME;

/** Replay the original predictions, then update the current parent. No
 * forecast gets re-scored using weights obtained from its own outcome. */
final class TrialLearningR35 {
    private final TrialPipelineR35 owner;
    TrialLearningR35(){this(null);}
    TrialLearningR35(TrialPipelineR35 owner){this.owner=owner;}
    private Decisions replay(StageClock ledger,StageClock.Sample s){
        return owner==null?TrialPipelineR35.replay(ledger,s):owner.replayLive(ledger,s);
    }
    private Rebuild recovery;
    private final class Rebuild {
        final String prior,target;
        final List<String> ordered;
        TrialStateR35.Models state;
        int index;
        Rebuild(TrialStoreR35 store,String parent,String issue,TrialStateR35.Models before){
            prior=parent;target=issue;
            need(before.through>StageClock.due(issue),"LATE_ORDER");
            ordered=store.learnedThrough(StageClock.targetAt(before.through-1));
            need(ordered.size()==before.count&&!ordered.contains(target),"LATE_COVERAGE");
            int insertion=-Collections.binarySearch(ordered,target)-1;
            ordered.add(insertion,target);
            // Only reuse an exact prefix. A previous late insertion may
            // invalidate a checkpoint even when the issue text matches.
            state=new TrialStateR35.Models();
            if(insertion>0){
                String k=ordered.get(insertion-1);
                var prefix=TrialStateR35.Models.from(store.model(store.versionFor(k)));
                if(prefix.through==StageClock.due(k)&&prefix.count==insertion){
                    state=prefix;index=insertion;
                }
            }
        }
        boolean advance(StageClock ledger,SQLiteDatabase db,LongSupplier wall){
            String issue=ordered.get(index);
            var s=ledger.recorded(GAME,issue);
            need(s!=null,"LATE_SOURCE");
            ShadowLearningR35.check(db,ledger,s,wall.getAsLong());
            state=state.update(replay(ledger,s),truth(s));index++;
            return index==ordered.size();
        }
    }
    boolean update(StageClock ledger,SQLiteDatabase db,LongSupplier wall,Map<String,Object> out){
        if(ledger.quarantined(GAME))return false;
        var store=ledger.trials();long began=wall.getAsLong();
        String i=store.next(began);if(i==null){recovery=null;return false;}
        String prior=store.parentOf(i);
        boolean interrupted=prior!=null;
        if(!interrupted)prior=store.head();
        var s=ledger.recorded(GAME,i);need(s!=null,"NO_SAMPLE");
        ShadowLearningR35.check(db,ledger,s,began);
        var checkpoint=store.model(prior);
        // A clock correction can move us behind the last acknowledgement
        // while two older receipts are still waiting. Leave the second one
        // pending until the original parent can legally be read.
        if(checkpoint!=null&&checkpoint.published>=began)return false;
        var parent=TrialStateR35.Models.from(checkpoint);
        TrialStateR35.Models after=null;
        if(parent.through>StageClock.due(s.issue)){
            if(recovery==null||!recovery.prior.equals(prior)||!recovery.target.equals(i))
                recovery=new Rebuild(store,prior,i,parent);
            if(recovery.index<recovery.ordered.size()&&!recovery.advance(ledger,db,wall)){
                out.put("trialReplay",recovery.index);out.put("trialReplayOf",recovery.ordered.size());return true;
            }
            after=recovery.state;
        }
        var past=replay(ledger,s);
        int[] observed=truth(s);
        if(after==null)after=parent.update(past,observed);
        need(after.count==parent.count+1&&after.through>=parent.through,"COUNT");
        long ack=ledger.readAck(GAME,i,"RECEIPT").returned;
        var outcome=past.assessment(s,ack,store.action(i),store.projection(i),observed);
        String next=version(prior,outcome,after);
        byte[] encoded=pack(after.encode());
        var observation=past.observation(observed,ack);
        var arms=new TrialArmsR35(i,parent,after,past,observed);
        long at=wall.getAsLong();
        if(at<began||at+5000L>=StageClock.due(StageClock.targetAt(began)))return false;
        ShadowLearningR35.check(db,ledger,s,at);
        long publishAt=wall.getAsLong();
        if(publishAt<at||publishAt+5000L>=StageClock.due(StageClock.targetAt(began)))return false;
        var confirmation=store.publish(s,publishAt,prior,next,after.through,after.continuous(),
                outcome,encoded,observation,arms);
        need(confirmation.durable()&&interrupted!=confirmation.inserted,"CONFIRM");
        var saved=store.model(next);
        need(saved.issue.equals(i)&&saved.prior.equals(prior)&&saved.assessment.equals(outcome)
            &&saved.revision.equals(s.revision)&&saved.published==confirmation.returned&&store.head().equals(next)
            &&Arrays.equals(after.encode(),TrialStateR35.Models.from(saved).encode()),"CHECKPOINT_READBACK");
        recovery=null;
        out.put("trialLearned",s.issue);out.put("trialParent",prior);out.put("trialVersion",next);
        out.put("trialLearnMs",confirmation.returned-began);out.put("trialLearnReopened",interrupted);
        return true;
    }
}
