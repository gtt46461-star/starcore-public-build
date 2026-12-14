package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ControlRegistryR24.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;

/**
 * A true permanent hole in a preregistered control ends that particular
 * comparison. Keep even the candidate observations *after* the hole.
 * A new holdout and a new paid index are necessary for the next comparison.
 * A temporarily missing draw, unavailable clock, competing control, changed
 * policy or invalid origin is not a proof of a terminal observation.
 */
final class PairedClosureR24 {
    static final String TABLE="r29_pair_closure_r24",END="SEALED_COMPARISON_GAP";
    private static final String TERMINAL="('"+LateSegmentR24.SEALED+"','"+QualificationGapRepairR30R1.SEALED+"')";
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(id TEXT PRIMARY KEY,base TEXT NOT NULL,"+
                "role TEXT NOT NULL,control TEXT NOT NULL,ordinal INTEGER NOT NULL,control_proof TEXT NOT NULL,"+
                "binding TEXT NOT NULL,prefix TEXT NOT NULL,prior_cursor TEXT NOT NULL,closed_at INTEGER NOT NULL,proof TEXT NOT NULL)");
        ResearchDutyR24.protect(db,TABLE);
        db.execSQL("CREATE INDEX IF NOT EXISTS r29_control_siblings_r24 ON "+ARM+"(origin,role)");
    }
    private static String terminal(SQLiteDatabase db,String id,long ordinal,long at){
        var source=SuccessorR24.byId(db,id);
        if(source==null||source.at>at||source.index<=0)return null;
        var s=ClosedSegmentR24.read(db,id);
        if(s==null||s.globalIndex!=source.index||s.registered>=source.at||s.first+s.n!=ordinal)return null;
        String marker=LateSegmentR24.SEALED.equals(source.status)?
                LateSegmentR24.verified(db,s,source.base,source.at):
                QualificationGapRepairR30R1.SEALED.equals(source.status)?source.legacy(db,s):null;
        if(marker==null)return null;
        try(Cursor c=db.rawQuery("SELECT a.role,a.origin,a.proof FROM "+ARM+" a JOIN r27_eprocess e ON e.policy_hash=a.id"+
                " AND e.global_index=a.global_index AND e.state='CONTROL_NOT_ELIGIBLE' WHERE a.id=? AND a.policy=?"+
                " AND a.first_ordinal=? AND a.registered_at=? AND a.abi=? AND NOT EXISTS(SELECT 1 FROM "+BAD+
                " b WHERE b.id=a.origin)",new String[]{id,source.base,""+s.first,""+s.registered,source.abi})){
            if(!c.moveToFirst()||!id.equals(owner(c.getString(0),c.getString(1))))return null;
            return hash(marker,c.getString(2),ordinal,s.digest,source.at,source.status);
        }
    }
    private static String binding(SQLiteDatabase db,String id,String role,String control){
        boolean peer=role.equals(ControlOriginR24.BASE)||role.equals(ControlOriginR24.SHUFFLED);
        String sql=peer?
                "SELECT a.proof FROM "+ARM+" a JOIN "+ARM+" b ON a.origin=b.origin AND a.id<>b.id AND a.role<>b.role "+
                        "WHERE a.id=? AND b.id=? AND a.role=?":
                "SELECT a.proof FROM "+SCOPE+" a WHERE a.id=? AND ? IN(a.random_id,a.shuffle_id) "+
                        "AND NOT EXISTS(SELECT 1 FROM "+BAD+" b WHERE b.id=a.task)";
        return QualificationGapRepairR30R1.text(db,sql,peer?new String[]{id,control,role}:new String[]{id,control});
    }
    private static String marker(String id,String base,String role,String other,long gap,String cause,String binding,
                                 String prefix,String cursor,long at){
        return hash("R24_PAIR_CLOSURE_1",id,base,role,other,gap,cause,binding,prefix,cursor,at);
    }
    static String verified(SQLiteDatabase db,ClosedSegmentR24 s,String base,long at){
        try(Cursor c=db.rawQuery("SELECT x.role,x.control,x.ordinal,x.control_proof,x.binding,x.prior_cursor,x.proof FROM "+
                TABLE+" x JOIN r27_live_shadow l ON l.policy_hash=x.id AND l.status=? AND l.reason=x.control_proof "+
                "AND l.updated_at=x.closed_at AND l.base_policy=x.base JOIN r29_qual_cursor q ON q.experiment_id=x.id "+
                "AND q.blocked_reason=l.status AND q.blocked_ordinal=x.ordinal AND q.updated_at=l.updated_at "+
                "WHERE x.id=? AND x.base=? AND x.closed_at=? AND x.prefix=? AND q.consumed_total=?",
                new String[]{END,s.experiment,base,""+at,s.digest,""+s.n})){
            if(!c.moveToFirst())return null;
            String role=c.getString(0),control=c.getString(1),cause=c.getString(3),frozen=c.getString(4);
            long gap=c.getLong(2);
            if(!cause.equals(terminal(db,control,gap,at))||!frozen.equals(binding(db,s.experiment,role,control)))return null;
            String seal=marker(s.experiment,base,role,control,gap,cause,frozen,s.digest,c.getString(5),at);
            return seal.equals(c.getString(6))?seal:null;
        }
    }
    private static final class Closure {
        final String id,other;
        final long at,gap;
        String role,base,prior,cause,link,proof;
        ClosedSegmentR24 prefix;
        Closure(String id,String other,long gap,long at){this.id=id;this.other=other;this.gap=gap;this.at=at;}
        String inspect(SQLiteDatabase db){
            prefix=ClosedSegmentR24.read(db,id);
            if(prefix==null||prefix.registered>=at||!live(db,id)||QualificationInboxR29.needsRebuild(db,id))return null;
            cause=terminal(db,other,gap,at);
            if(cause==null)return null;
            try(Cursor c=db.rawQuery("SELECT s.status,s.base_policy,s.spec_json,s.semantic_abi,s.temperature,s.reason,s.updated_at,"+
                    "q.blocked_reason,q.blocked_ordinal,q.consumed_total,q.updated_at,q.cas_retries FROM r27_live_shadow s "+
                    "JOIN r29_qual_cursor q ON q.experiment_id=s.policy_hash WHERE s.policy_hash=? AND s.status IN "+
                    LiveShadowsR27.LIVE_STATES,new String[]{id})){
                if(!c.moveToFirst()||c.getLong(6)>at||c.getLong(10)>at||c.getLong(9)!=prefix.n)return null;
                role=c.getString(0);base=c.getString(1);
                link=binding(db,id,role,other);
                if(link==null)return null;
                prior=JsonR27.write(Arrays.asList(c.getString(7),c.getLong(8),c.getLong(9),c.getLong(10),c.getLong(11),
                        hash(c.getString(2),c.getString(3),c.getDouble(4),c.getString(5),c.getLong(6))));
            }
            return proof=marker(id,base,role,other,gap,cause,link,prefix.digest,prior,at);
        }
        ResearchWriteQueueR27.Batch save(){
            var b=new ResearchWriteQueueR27.Batch();
            b.guardBefore(db->proof.equals(new Closure(id,other,gap,at).inspect(db))?0:-1);
            b.add("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",id,base,role,other,gap,cause,link,prefix.digest,prior,at,proof);
            b.add("UPDATE r27_live_shadow SET status=?,reason=?,updated_at=? WHERE policy_hash=?",END,cause,at,id);
            b.add("UPDATE r29_qual_cursor SET blocked_reason=?,blocked_ordinal=?,updated_at=? WHERE experiment_id=?",END,gap,at,id);
            b.add("UPDATE r27_certificate SET status='REVOKED_COMPARISON_GAP' WHERE policy_hash=? AND status='ACTIVE'",id);
            b.guardAfter(db->prefix.current(db)&&proof.equals(verified(db,prefix,base,at))?0:-1);
            return b;
        }
    }
    /** Start from the bounded live pool. Never scan the history of ended controls. */
    static long step(SQLiteDatabase ro,QualificationInboxR29.Commit sink)throws Exception{
        if(!SchemaR27.tableExists(ro,TABLE))return 0;
        String join=" JOIN r27_live_shadow z ON z.policy_hash=b.id AND z.status IN "+TERMINAL+
                " JOIN r29_qual_cursor q ON q.experiment_id=b.id AND q.blocked_reason=z.status";
        String from="SELECT s.policy_hash,b.id,q.blocked_ordinal FROM r27_live_shadow s INDEXED BY r29_role_r24 ";
        String sql=from+"JOIN "+ARM+" a ON a.id=s.policy_hash JOIN "+ARM+" b ON b.origin=a.origin AND a.role<>b.role"+
                join+" WHERE s.status IN('CONTROL_I00','CONTROL_NULL') UNION ALL "+
                from+"JOIN "+SCOPE+" a ON a.id=s.policy_hash JOIN "+ARM+" b ON b.id IN(a.random_id,a.shuffle_id)"+
                join+" WHERE s.status IN('ACTIVE','ACTIVE_REPAIR1') LIMIT 68";
        long at=System.currentTimeMillis();
        Closure next=null;
        try(Cursor c=ro.rawQuery(sql,null)){
            while(c.moveToNext()){
                CooperativeContinuationR26.poll();
                Closure x=new Closure(c.getString(0),c.getString(1),c.getLong(2),at);
                if(x.inspect(ro)!=null){next=x;break;}
            }
        }
        if(next==null)return 0;
        try{return sink.commit("R29_CLOSE_PAIRED_GAP",next.save())?1:0;}
        catch(IllegalStateException race){if(!QualificationInboxR29.precondition(race))throw race;return 0;}
    }
    private PairedClosureR24(){}
}
