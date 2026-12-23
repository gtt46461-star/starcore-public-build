package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.LiveShadowsR27.*;

/**
 * Only independent observers may commit in pages. Register every member
 * first so interruption or a slow model cannot shrink the denominator.
 * Pages never contain controls, formal candidates or comparison arms.
 */
final class ObserverPagesR24 {
    static final String RESERVE="OBSERVE_ROSTER_R24";
    final List<Shadow> order;
    final int width;
    final long target;
    FeatureCacheR27 frame;
    long revision=-1,schema=-1;
    ObserverPagesR24(List<Shadow> rows,long target){
        this.target=target;
        if(rows.isEmpty())throw new IllegalArgumentException("EMPTY_OBSERVER_PAGE");
        var copy=new ArrayList<>(rows);
        var seen=new HashSet<String>();
        for(var s:copy){
            if(!"OBSERVER".equals(OpportunityR24.role(s.status))||s.id==null||!seen.add(s.id))
                throw new IllegalArgumentException("OBSERVE_PAGE_ROLE");
        }
        // Rotation uses only the target and stable ids. An unlucky tail
        // cannot lock one family out on every slow period.
        copy.sort(Comparator.comparing(a->a.id));
        Collections.rotate(copy,-(int)Math.floorMod(target,(long)copy.size()));
        order=Collections.unmodifiableList(copy);
        width=(int)StrictMath.ceil(StrictMath.sqrt(rows.size()));
    }
    List<Shadow> page(int at,long now,long deadline){
        int end=now>=deadline-FREEZE_MARGIN_MS?order.size():Math.min(order.size(),at+width);
        return order.subList(at,end);
    }
    ResearchWriteQueueR27.Batch roster(String latest,long deadline,long at){
        var b=new ResearchWriteQueueR27.Batch();
        b.guardBefore(db->sameDrawHead(db,latest,deadline)&&samePending(db)&&System.currentTimeMillis()<deadline-FREEZE_MARGIN_MS?0:-1);
        OpportunityR24.register(b,order,target,TargetIssueResolver.fromSequenceOrdinalSU1(target),at);
        b.guardAfter(db->sameDrawHead(db,latest,deadline)&&System.currentTimeMillis()<deadline-FREEZE_MARGIN_MS?0:-1);
        return b;
    }
    static boolean rolledBackRoster(IllegalStateException failure){
        if(!(failure instanceof DatabaseCoordinator.WriteRejectedR31))return false;
        var rejected=(DatabaseCoordinator.WriteRejectedR31)failure;
        Throwable cause=rejected.getCause();
        return ("R27_"+RESERVE).equals(rejected.operation)&&
                rejected.commitOutcome==DatabaseCoordinator.CommitOutcome.ROLLED_BACK&&
                cause!=null&&cause.getClass()==IllegalStateException.class&&cause.getCause()==null&&
                ("R27_WRITE_PRECONDITION:"+RESERVE).equals(cause.getMessage());
    }
    /** Check every pending member in one writer snapshot. No partial schedule
     * on an activation, retirement, promotion or overlapping freeze. */
    boolean samePending(SQLiteDatabase db){
        var expected=new HashMap<String,String>();
        for(var s:order)expected.put(s.id,s.status);
        try(var c=db.rawQuery("SELECT l.policy_hash,l.status FROM r27_live_shadow l WHERE l.status IN "+OBSERVE_STATES+
                " AND NOT EXISTS(SELECT 1 FROM r27_live_frozen f WHERE f.target_ordinal=? AND f.policy_hash=l.policy_hash)",
                new String[]{Long.toString(target)})){
            while(c.moveToNext())if(!c.getString(1).equals(expected.remove(c.getString(0))))return false;
        }
        return expected.isEmpty();
    }
    // A retired observer keeps its original schedule. It cannot acquire
    // a new forecast under the former role after the snapshot changed.
    static void requireCurrent(SQLiteDatabase db,List<Shadow> group,long target){
        for(Shadow s:group)try(var c=db.rawQuery("SELECT 1 FROM r29_opportunity_member_r24 m "+
                "JOIN r27_live_shadow l ON l.policy_hash=m.policy_hash AND l.status=m.registered_status "+
                "WHERE m.target_ordinal=? AND m.policy_hash=? AND m.role='OBSERVER' AND m.registered_status=?",
                new String[]{Long.toString(target),s.id,s.status})){
            if(!c.moveToFirst())throw new IllegalStateException("R30_FREEZE_SOURCE_CHANGED:OBSERVER_ROSTER");
        }
    }
    boolean sameFrame(FeatureCacheR27 current,long rev,long version){
        return frame!=null&&frame==current&&rev==revision&&version==schema;
    }
}
