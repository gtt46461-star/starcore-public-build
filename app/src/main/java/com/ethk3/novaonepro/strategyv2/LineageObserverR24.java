package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;

/** Lowest-priority, observer-only subscription to the existing live path.
 * No slot, no freeze. No backfill. An arm never enters a qualification pool. */
final class LineageObserverR24 {
    static final String ACTIVE="OBSERVE_LINEAGE_R24",PAST="OBSERVE_LINEAGE_R24_ENDED",STATES="('"+ACTIVE+"')";
    static int reserve(SQLiteDatabase db){
        if(!exists(db))return 0;
        String head=RuntimeR27.latestIssue(db);
        if(!TargetIssueResolver.isValid(head))return 0;
        long ord=TargetIssueResolver.sequenceOrdinalSU1(head);
        long held=number(db,"SELECT count(*) FROM r27_live_shadow WHERE status=?",ACTIVE);
        long wanted=number(db,"SELECT r.arms FROM "+SLOT+" w JOIN "+REQUEST+" r ON w.task=r.id "+
                "WHERE w.id>=? AND w.last_ordinal>? AND r.source=? AND r.semantic=? "+
                "AND NOT EXISTS(SELECT 1 FROM "+STOP+" s WHERE s.id=w.task) ORDER BY w.id LIMIT 1",
                ""+block(ord+1),""+ord,com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26,FrozenConfirmationR30.currentSemantics());
        return (int)Math.max(0,Math.min(RuntimeR27.OBSERVE_CAP,Math.max(held,wanted)));
    }
    private static int capacity(SQLiteDatabase db){
        int pairs=ImprovementStoreR31.reservedObserverSlots(db);
        long old=number(db,"SELECT count(*) FROM r27_live_shadow WHERE status=?",ImprovementStoreR31.PAIR_STATUS);
        long here=number(db,"SELECT count(*) FROM r27_live_shadow WHERE status=?",ACTIVE);
        int occupied=ImprovementStoreR31.occupiedObserverSlots(db,"!","!!");
        if(here<0||old<0||occupied<here+old)return 0;
        return RuntimeR27.OBSERVE_CAP-occupied+(int)here-Math.max(0,pairs-(int)old);
    }
    static boolean roster(SQLiteDatabase db,Window w){
        Set<String> absent=new HashSet<>(Arrays.asList(w.ids()));
        try(Cursor c=db.rawQuery("SELECT policy_hash,base_policy,spec_json,temperature,semantic_abi,reason,global_index,promoted_at "+
                "FROM r27_live_shadow WHERE status=? LIMIT 25",new String[]{ACTIVE})){
            while(c.moveToNext()){
                String id=c.getString(0);
                if(!absent.remove(id)||!w.e.sem.equals(c.getString(4))||!w.seal.equals(c.getString(5))
                        ||c.getLong(6)!=0||c.getLong(7)<w.at)return false;
                var p=w.e.programs.unique.get(hash("R24_ARM_PROGRAM_1",c.getString(1),c.getDouble(3)));
                if(p==null||!id.equals(key(w.e.task,p.key))||!p.spec.fullJson().equals(c.getString(2)))return false;
            }
        }
        return absent.isEmpty();
    }
    private static Window wanted(SQLiteDatabase db,long head){
        long slot=number(db,"SELECT id FROM "+SLOT+" w WHERE w.id>=? AND w.last_ordinal>? "+
                "AND NOT EXISTS(SELECT 1 FROM "+STOP+" s WHERE s.id=w.task) ORDER BY w.id LIMIT 1",
                ""+block(head+1),""+head);
        return slot<0?null:open(db,slot);
    }
    static ResearchWriteQueueR27.Batch route(SQLiteDatabase db,long now){
        if(!exists(db))return null;
        String latest=RuntimeR27.latestIssue(db);
        if(!TargetIssueResolver.isValid(latest))return null;
        long head=TargetIssueResolver.sequenceOrdinalSU1(latest);
        long held=number(db,"SELECT count(*) FROM r27_live_shadow WHERE status=?",ACTIVE);
        var window=wanted(db,head);
        if(window!=null&&held!=0&&roster(db,window))return null;
        var b=new ResearchWriteQueueR27.Batch();
        if(held>0){
            // Never convert an incomplete subscription to a fresh subscription
            // for the same block. A damaged set must remain diagnosable.
            if(window!=null&&number(db,"SELECT 1 FROM r27_live_shadow WHERE status=? AND reason=? LIMIT 1",ACTIVE,window.seal)>0)return null;
            b.guardBefore(write->{
                if(!latest.equals(RuntimeR27.latestIssue(write)))return -1;
                var nowWanted=wanted(write,head);
                return nowWanted!=null&&roster(write,nowWanted)?-1:0;
            });
            b.add("UPDATE r27_live_shadow SET status=?,updated_at=? WHERE status=?",PAST,now,ACTIVE);
            return b;
        }
        if(window==null||now<=window.at||head>=window.from||window.e.arms>capacity(db)||!window.e.versions(db))return null;
        b.guardBefore(write->{
            if(!latest.equals(RuntimeR27.latestIssue(write))||!window.installed(write)||!window.e.versions(write)
                    ||number(write,"SELECT 1 FROM r27_live_shadow WHERE status=? LIMIT 1",ACTIVE)>0
                    ||window.e.arms>capacity(write))return -1;
            for(String id:window.ids())if(RegistrationProofR24.occupied(write,id))return -1;
            return 0;
        });
        for(var p:window.e.programs.unique.values()){
            b.add("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,"+
                    "updated_at,through_ordinal,base_policy,semantic_abi) VALUES(?,?,?,?,0,?,?,?,?,?,?,?)",
                    key(window.e.task,p.key),p.spec.fullJson(),p.tau,StoreR27.pack(new double[10]),ACTIVE,window.seal,
                    now,now,-1,p.spec.policyHash(),window.e.sem);
        }
        b.guardAfter(write->roster(write,window)&&window.installed(write)&&capacity(write)>=window.e.arms?0:-1);
        return b;
    }
    static Window snapshot(SQLiteDatabase db,List<LiveShadowsR27.Shadow> rows,long target){
        var w=open(db,block(target));
        if(w==null||rows.size()!=w.e.arms||target<w.from||target>w.to||!roster(db,w)||!w.e.versions(db))return null;
        var ids=new HashSet<>(Arrays.asList(w.ids()));
        for(var s:rows){
            if(!ids.remove(s.id)||!ACTIVE.equals(s.status)||!w.e.sem.equals(s.semanticAbi))return null;
            String k=hash("R24_ARM_PROGRAM_1",s.spec.policyHash(),s.tau);
            var p=w.e.programs.unique.get(k);
            if(!s.id.equals(key(w.e.task,k))||p==null||!p.spec.fullJson().equals(s.spec.fullJson()))return null;
        }
        return ids.isEmpty()?w:null;
    }
    static String costId(String id,long ord){return id+"/"+ord;}
    static String costSeal(Window w,String id,long ord,long cpu,String frozen){
        return hash(w.seal,id,ord,cpu,frozen);
    }
    /** Called after prediction, before enqueueing the freeze. Costs can be
     * published only with this transaction's newly inserted raw originals. */
    static void guard(Window w,List<LiveShadowsR27.Shadow> rows,long target,Map<String,Long> times,
                      ResearchWriteQueueR27.Batch batch){
        var costs=new LinkedHashMap<>(times);
        batch.guardBefore(db->{
            if(!w.installed(db)||!roster(db,w)||target<w.from||target>w.to||costs.size()!=w.e.arms)return -1;
            for(String id:w.ids()){
                if(costs.getOrDefault(id,-1L)<=0||
                        number(db,"SELECT 1 FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=?",id,""+target)>0||
                        number(db,"SELECT 1 FROM "+COST+" WHERE id=?",costId(id,target))>0)return -1;
            }
            return 0;
        });
        batch.guardAfter(db->{
            for(var s:rows){
                var f=FreezeReturnR24.one(db,s.id,target);
                if(f==null||f.calendar||!"OBSERVER".equals(f.origin)||f.registered<w.at||f.f.freeze<=f.registered
                        ||f.f.settled!=0||f.f.hit!=-1||!f.f.wellTyped||!f.validProbability()||
                        !LiveInputR24.exact(f.f.issue,target)||!BoardOriginalR24.matches(db,s.spec,s.id,target,f.f.pos)||
                        !SupportRowsR24.legalHold(s.spec,f)||!f.f.frozen&&!f.hold())return -1;
                long cpu=costs.get(s.id);
                db.execSQL("INSERT INTO "+COST+" VALUES(?,?,?,?,?,?,?)",new Object[]{costId(s.id,target),w.e.task,
                        s.id,target,cpu,f.freezeHash,costSeal(w,s.id,target,cpu,f.freezeHash)});
            }
            return 0;
        });
    }
    // The live and evolution workers are both allowed to wake this queue.
    // A slice owns at most one transaction and never waits for its peer.
    static final java.util.concurrent.atomic.AtomicBoolean serving=new java.util.concurrent.atomic.AtomicBoolean();
    static boolean advance(SQLiteDatabase db,ImprovementStoreR31.Writer write){
        if(!serving.compareAndSet(false,true))return false;
        try{return service(db,write);}
        catch(IllegalStateException stale){
            for(Throwable cause=stale;cause!=null&&cause.getCause()!=cause;cause=cause.getCause()){
                if(String.valueOf(cause.getMessage()).startsWith("R27_WRITE_PRECONDITION:LINEAGE_"))return false;
            }
            throw stale;
        }finally{serving.set(false);}
    }
    static boolean service(SQLiteDatabase db,ImprovementStoreR31.Writer write){
        if(!exists(db))return false;
        long now=System.currentTimeMillis();
        var b=schedule(db,now);
        if(b!=null){write.commit("LINEAGE_CALENDAR",b);return true;}
        b=route(db,now);
        if(b!=null){write.commit("LINEAGE_OBSERVER_SUBSCRIPTION",b);return true;}
        b=LineageReviewR24.step(db,now);
        if(b!=null){write.commit("LINEAGE_FIXED_REVIEW",b);return true;}
        return false;
    }
    private LineageObserverR24(){}
}
