package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.AtomReplayR27;
import com.ethk3.novaonepro.DrawHashR36;
import com.ethk3.novaonepro.Models;
import com.ethk3.novaonepro.TargetIssueResolver;

/**
 * Avoid reassembling the input history twice per position when a
 * forecast already exists. Never cache decisions across database reads.
 * All ten rows must still be generated together on the first pass.
 */
final class AtomTrafficR24 {
    private AtomTrafficR24(){}
    static final class Slot {
        final String issue,target;
        final long ordinal,deadline;
        private Slot(String head,long open,long next){
            issue=head;
            ordinal=next;
            deadline=open+60000L;
            target=TargetIssueResolver.fromSequenceOrdinalSU1(next);
        }
        boolean sameSource(ReplayDatasetR27 history){
            int j=history.size()-1;
            return history.size()>=AtomReplayR27.MIN_ROWS&&history.rejectedRows==0
                &&issue.equals(history.issues[j])&&history.ordinals[j]==ordinal-1
                &&history.openTimeR31[j]==deadline-60000L;
        }
    }
    static Slot due(String head,long open,long trainedThrough,long now){
        if(open<=0||open>Long.MAX_VALUE-60000L||now<open||
                now>=open+60000L-LiveShadowsR27.FREEZE_MARGIN_MS||
                !TargetIssueResolver.isValid(head)||head.compareTo("202001010001")<0||
                head.compareTo("210012311440")>=0)return null;
        long next=TargetIssueResolver.sequenceOrdinalSU1(head)+1;
        return trainedThrough>=next?null:new Slot(head,open,next);
    }
    static Slot pending(SQLiteDatabase db,long trainedThrough,long now){
        String head;long open;
        try(Cursor c=db.rawQuery("SELECT issue,open_time FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1",null)){
            if(!c.moveToFirst()||c.isNull(0)||c.isNull(1))return null;
            head=c.getString(0);open=c.getLong(1);
        }
        Slot slot=due(head,open,trainedThrough,now);
        if(slot==null)return null;
        // A partial/corrupt original must never be patched with a second
        // model or newer knowledge. Its readback remains a separate check.
        try(Cursor c=db.rawQuery("SELECT 1 FROM r30_atomnet_forecast WHERE target_issue=? LIMIT 1",
                new String[]{slot.target})){
            return c.moveToFirst()?null:slot;
        }
    }
    /**
     * Training input is supplied by the verified, immutable TEN-position
     * receipt. Only the label is needed here. A missing receipt still needs
     * full causal reconstruction, which receives no pre-draw credit.
     */
    static ReplayDatasetR27 labelRows(SQLiteDatabase db,OnlineResearchWindowR30R1.Label label,
            AtomPredrawR24.Inputs input){
        if(!label.authoritative())return null;
        int limit=input==null?AtomReplayR27.HISTORY+1:1;
        ReplayDatasetR27 rows=StoreR27.loadDatasetThrough(db,limit,label.issue);
        int j=rows.size()-1;
        if(j<0||!label.issue.equals(rows.issues[j])||label.seen!=rows.knownAtR31[j]
                ||label.open!=rows.openTimeR31[j])return null;
        return matches(label,rows.draws[j])?rows:null;
    }
    static boolean matches(OnlineResearchWindowR30R1.Label label,int[] numbers){
        var draw=new Models.Draw();
        draw.issue=label.issue;draw.openTime=label.open;draw.numbers=numbers;
        return draw.isValid()&&DrawHashR36.sha256V2(draw).equals(label.drawHash);
    }
}
