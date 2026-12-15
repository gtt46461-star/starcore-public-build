package com.ethk3.novaonepro;

/** One pending request per service owner. Access is serialized by the token used with Handler.
 * The issue, business timestamp and complete number vector are copied at admission. */
final class LiveProjectionR24 {
    private long latest;
    private boolean pending;
    private long generation;
    private Models.Draw draw;
    private boolean clockHistory;

    // A zero ticket means an identical queued request is still responsible for the work.
    synchronized long offer(long owner,Models.Draw head,boolean history){
        boolean same=draw!=null && owner==generation && DrawPollingReplayR67.alreadyDurable(draw,head);
        clockHistory=history || (same && clockHistory);
        if(same&&pending)return 0L;
        Models.Draw d=new Models.Draw();
        d.issue=head.issue; d.openTime=head.openTime; d.dirty=head.dirty;
        d.sourceLine=head.sourceLine; d.numbers=head.numbers.clone();
        generation=owner;
        draw=d;
        pending=true;
        return ++latest;
    }

    // null means the queued callback was superseded, duplicated or rejected by the looper.
    synchronized Boolean begin(long ticket){
        if(!pending || ticket!=latest)return null;
        pending=false;
        boolean history=clockHistory;
        clockHistory=false;
        return history;
    }

    synchronized boolean sameHead(long owner,Models.Draw expected){
        return owner==generation&&DrawPollingReplayR67.alreadyDurable(draw,expected);
    }

    static boolean rolledBack(RuntimeException failure){
        if(!(failure instanceof DatabaseCoordinator.WriteRejectedR31))return false;
        DatabaseCoordinator.WriteRejectedR31 r=(DatabaseCoordinator.WriteRejectedR31)failure;
        return "R914_TELEMETRY_STATE_BATCH".equals(r.operation)
                && r.commitOutcome==DatabaseCoordinator.CommitOutcome.ROLLED_BACK;
    }

    synchronized void rejected(long ticket){
        if(ticket==latest)pending=false;
    }

    synchronized boolean retry(long ticket,long owner,Models.Draw head,boolean history,boolean once){
        if(owner!=generation||!DrawPollingReplayR67.alreadyDurable(draw,head))return false;
        clockHistory|=history;
        if(once||ticket!=latest||pending)return false;
        pending=true;
        return true;
    }

    /** Publish snapshots in observation order. A concurrent writer marks the current
     * publisher dirty instead of waiting on serialization or pushing an older snapshot. */
    static final class Cadence {
        private boolean publishing,dirty;

        void request(Runnable sampleAndPublish){
            synchronized(this){
                dirty=true;
                if(publishing)return;
                publishing=true;
            }
            for(;;){
                synchronized(this){
                    if(!dirty){publishing=false;return;}
                    dirty=false;
                }
                try{sampleAndPublish.run();}
                catch(RuntimeException|Error failure){
                    synchronized(this){publishing=false;}
                    throw failure;
                }
            }
        }
    }
}
