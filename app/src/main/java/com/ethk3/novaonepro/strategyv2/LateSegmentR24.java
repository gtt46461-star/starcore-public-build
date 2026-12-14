package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;

/** The first unresolved opportunity stops the whole paid sequence. Only an
 * affirmative missed-deadline record or a verifiably late return can close it.
 * A missing acknowledgement, broken clock or pending draw remains a debt. */
final class LateSegmentR24 {
    static final String TABLE="r29_terminal_gap_r24",SEALED="SEALED_PERMANENT_FREEZE";
    private static final String WAIT="r29_gap_review_r24";
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(id TEXT PRIMARY KEY,base TEXT NOT NULL,"+
                "global_index INTEGER NOT NULL,role TEXT NOT NULL,first_ordinal INTEGER NOT NULL,through_ordinal INTEGER NOT NULL,"+
                "periods INTEGER NOT NULL,acts INTEGER NOT NULL,hits INTEGER NOT NULL,prefix_hash TEXT NOT NULL,"+
                "ordinal INTEGER NOT NULL,issue TEXT NOT NULL,cause TEXT NOT NULL,freeze_hash TEXT NOT NULL,"+
                "original_hash TEXT NOT NULL,cursor_hash TEXT NOT NULL,sealed_at INTEGER NOT NULL,proof TEXT NOT NULL)");
        ResearchDutyR24.protect(db,TABLE);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+WAIT+"(id TEXT PRIMARY KEY,ordinal INTEGER NOT NULL,"+
                "reason TEXT NOT NULL,checked_at INTEGER NOT NULL,retry_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r29_base_history_r24 ON r27_live_shadow(base_policy,global_index)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r29_paid_index_r24 ON r27_eprocess(global_index)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r29_shadow_index_r24 ON r27_live_shadow(global_index)");
    }
    static boolean closed(String status){
        return SEALED.equals(status)||QualificationGapRepairR30R1.SEALED.equals(status)||PairedClosureR24.END.equals(status);
    }
    private static final String DUE=" FROM r29_qual_cursor c JOIN r27_live_shadow s ON s.policy_hash=c.experiment_id "+
            "WHERE c.blocked_reason IN ('FROZEN_LATE','PREDRAW_INPUT_UNVERIFIED') AND s.status IN "+LiveShadowsR27.LIVE_STATES;
    private static final class Review {
        final String id;
        final long ordinal,at;
        ClosedSegmentR24 segment;
        String base,role,issue,cause,freeze,original,cursor,proof;
        String debt="UNPROVEN_PREFIX";
        Review(String id,long ordinal,long at){this.id=id;this.ordinal=ordinal;this.at=at;}
        Review inspect(SQLiteDatabase db){
            segment=ClosedSegmentR24.read(db,id);
            if(segment==null||segment.first+segment.n!=ordinal||segment.registered>=at)return this;
            String head=RuntimeR27.latestIssue(db);
            if(!TargetIssueResolver.isValid(head)||TargetIssueResolver.sequenceOrdinalSU1(head)<ordinal){
                debt="WAIT_HEAD";return this;
            }
            int position;
            try(Cursor c=db.rawQuery("SELECT c.consumed_total,c.blocked_reason,c.updated_at,c.cas_retries,"+
                    "s.status,s.spec_json,s.temperature,s.semantic_abi,s.base_policy,s.updated_at,s.reason,"+
                    "s.through_ordinal,s.bias,s.global_index"+DUE+" AND c.experiment_id=? AND c.blocked_ordinal=?",
                    new String[]{id,String.valueOf(ordinal)})){
                if(!c.moveToFirst()||c.getLong(0)!=segment.n||c.getLong(13)!=segment.globalIndex
                        ||c.getLong(2)>at||c.getLong(9)>at)return this;
                debt="OWNER_CHANGED";role=c.getString(4);base=c.getString(8);
                PolicySpecR27 spec;
                try{spec=PolicySpecR27.parse(c.getString(5));}catch(RuntimeException invalid){return this;}
                if(!spec.policyHash().equals(base)||!spec.fullJson().equals(c.getString(5))
                        ||!Double.isFinite(c.getDouble(6))||c.getDouble(6)<=0||c.getString(7).isEmpty())return this;
                position=spec.position;
                cursor=FreezeReturnR24.hash("R24_GAP_CURSOR_1",id,ordinal,c.getLong(0),c.getString(1),c.getLong(2),
                        c.getLong(3),role,c.getString(5),c.getDouble(6),c.getString(7),base,c.getLong(9),
                        c.getString(10),c.getLong(11),StatsR27.sha256(c.getBlob(12)),segment.digest);
            }
            debt="GLOBAL_OR_RECEIPT_CONFLICT";
            String index=String.valueOf(segment.globalIndex);
            try(Cursor c=db.rawQuery("SELECT 1 FROM r29_qual_receipt WHERE experiment_id=? AND target_ordinal>=?"+
                    " UNION ALL SELECT 1 FROM r27_live_shadow WHERE global_index=? AND policy_hash<>?"+
                    " UNION ALL SELECT 1 FROM r27_eprocess WHERE global_index=? AND policy_hash<>? LIMIT 1",
                    new String[]{id,String.valueOf(ordinal),index,id,index,id})){
                if(c.moveToFirst())return this;
            }
            debt="MISSING_OR_DISPUTED_FREEZE";
            var fact=FreezeReturnR24.one(db,id,ordinal);
            if(fact==null||!fact.calendar||fact.first!=segment.first||fact.registered!=segment.registered)return this;
            var f=fact.f;issue=f.issue;freeze=fact.freezeHash;
            if(!f.wellTyped||!LiveInputR24.exact(issue,ordinal)||f.pos!=position||f.freeze<=segment.registered
                    ||f.freeze>at||f.deadline<=segment.registered)return this;
            cause=permanent(db,fact,at);
            if(cause==null)return this;
            original=FreezeReturnR24.hash("R24_GAP_ORIGINAL_1",freeze,fact.proof,fact.verdict==null?null:fact.verdict.seal,
                    f.hit,f.settled);
            proof=seal(segment,base,role,ordinal,issue,cause,freeze,original,cursor,at);
            debt=null;return this;
        }
    }
    private static String permanent(SQLiteDatabase db,FreezeReturnR24.Fact fact,long at){
        var f=fact.f;
        var v=fact.verdict;
        if(f.hit!=-1&&f.hit!=-2||f.settled!=0)return null;
        if(v!=null){
            if(!v.issue.equals(f.issue)||v.settled<f.freeze||v.settled>at||!v.digest(fact).equals(v.seal)
                    ||v.hit!=-1||v.actual!=-1||!v.stamp.equals(fact.proof==null?"":fact.proof))return null;
            var d=new LiveInputR24(db).page(db,Collections.singletonList(f.issue)).get(f.issue);
            if(d==null||!new FreezeReturnR24.Verdict(fact,d,v.settled).seal.equals(v.seal))return null;
        }
        if("DEADLINE_MISSED".equals(fact.status)){
            return at>=f.deadline&&fact.proof==null&&f.act==0&&f.a==0&&f.b==0&&f.c==0&&Arrays.equals(f.raw,new byte[80])
                    &&f.freeze>=f.deadline-LiveShadowsR27.FREEZE_MARGIN_MS?"EXPLICIT_DEADLINE_MISSED":null;
        }
        String status=fact.predraw();
        if("SCHEDULED_MARGIN_MISSED".equals(status)&&fact.end.wall<=at&&at>=f.deadline)return status;
        if(status!=null||v==null)return null;
        return "ACTUAL_MARGIN_MISSED".equals(v.reason)||"FIRST_SEEN_BEFORE_RETURN".equals(v.reason)?v.reason:null;
    }
    private static String seal(ClosedSegmentR24 segment,String base,String role,long ordinal,String issue,
                               String cause,String freeze,String original,String cursor,long at){
        return FreezeReturnR24.hash("R24_TERMINAL_GAP_1",segment.experiment,base,segment.globalIndex,role,segment.first,
                segment.through,segment.n,segment.acts,segment.hits,segment.digest,ordinal,issue,cause,freeze,original,cursor,at);
    }
    static String verified(SQLiteDatabase db,ClosedSegmentR24 segment,String base,long at){
        String sql="SELECT t.role,t.ordinal,t.issue,t.cause,t.freeze_hash,t.original_hash,t.cursor_hash,t.proof FROM "+
                TABLE+" t JOIN r29_qual_cursor c ON c.experiment_id=t.id AND c.blocked_ordinal=t.ordinal "+
                "AND c.consumed_total=t.periods AND c.updated_at=t.sealed_at AND c.blocked_reason=? "+
                "JOIN r27_live_shadow s ON s.policy_hash=t.id AND s.global_index=t.global_index AND s.base_policy=t.base "+
                "AND s.status=c.blocked_reason AND s.updated_at=t.sealed_at AND s.reason=t.cause "+
                "WHERE t.id=? AND t.base=? AND t.sealed_at=? AND t.prefix_hash=? AND t.first_ordinal=? "+
                "AND t.through_ordinal=? AND t.periods=? AND t.acts=? AND t.hits=?";
        try(Cursor c=db.rawQuery(sql,new String[]{SEALED,segment.experiment,base,String.valueOf(at),segment.digest,
                String.valueOf(segment.first),String.valueOf(segment.through),String.valueOf(segment.n),
                String.valueOf(segment.acts),String.valueOf(segment.hits)})){
            if(!c.moveToFirst()||segment.first+segment.n!=c.getLong(1)||!LiveInputR24.exact(c.getString(2),c.getLong(1)))return null;
            String proof=seal(segment,base,c.getString(0),c.getLong(1),c.getString(2),c.getString(3),c.getString(4),
                    c.getString(5),c.getString(6),at);
            return proof.equals(c.getString(7))?proof:null;
        }
    }
    private static long mark(SQLiteDatabase db){
        // Qualification receipts and return proofs are append-only. A concurrent
        // append requires fresh preparation, never a full table scan in a writer.
        try(Cursor c=db.rawQuery("SELECT coalesce(max(rowid),0) FROM r29_qual_receipt",null)){
            if(!c.moveToFirst())throw new IllegalStateException("R24_GAP_PREFIX_READ");
            return c.getLong(0);
        }
    }
    static long step(SQLiteDatabase ro,QualificationInboxR29.Commit sink)throws Exception{
        long at=System.currentTimeMillis();
        Review r;
        try(Cursor c=ro.rawQuery("SELECT c.experiment_id,c.blocked_ordinal"+DUE+
                " AND NOT EXISTS(SELECT 1 FROM "+WAIT+" w WHERE w.id=c.experiment_id AND w.ordinal=c.blocked_ordinal"+
                " AND w.retry_at>? AND w.checked_at<=?) ORDER BY c.updated_at,c.experiment_id LIMIT 1",
                new String[]{String.valueOf(at),String.valueOf(at)})){
            if(!c.moveToFirst())return 0;
            r=new Review(c.getString(0),c.getLong(1),at);
        }
        long before=mark(ro);
        r.inspect(ro);
        var b=new ResearchWriteQueueR27.Batch();
        boolean closing=r.proof!=null&&!QualificationInboxR29.needsRebuild(ro,r.id);
        if(!closing){
            b.add("INSERT OR REPLACE INTO "+WAIT+" SELECT c.experiment_id,c.blocked_ordinal,?,?,?"+DUE+
                    " AND c.experiment_id=? AND c.blocked_ordinal=?",r.debt==null?"REBUILD_DUE":r.debt,at,at+60000,r.id,r.ordinal);
        }else{
            ClosedSegmentR24 s=r.segment;
            b.guardBefore(db->mark(db)==before&&r.proof.equals(new Review(r.id,r.ordinal,at).inspect(db).proof)?0:-1);
            b.add("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",r.id,r.base,s.globalIndex,r.role,
                    s.first,s.through,s.n,s.acts,s.hits,s.digest,r.ordinal,r.issue,r.cause,r.freeze,r.original,r.cursor,at,r.proof);
            b.add("UPDATE r29_qual_cursor SET blocked_reason=?,updated_at=? WHERE experiment_id=?",SEALED,at,r.id);
            b.add("UPDATE r27_live_shadow SET status=?,reason=?,updated_at=? WHERE policy_hash=?",SEALED,r.cause,at,r.id);
            b.add("UPDATE r27_certificate SET status='REVOKED_PERMANENT_FREEZE' WHERE policy_hash=? AND status='ACTIVE'",r.id);
            b.add("DELETE FROM "+WAIT+" WHERE id=?",r.id);
            b.guardAfter(db->s.current(db)&&r.proof.equals(verified(db,s,r.base,at))?0:-1);
        }
        try{return sink.commit("R30_QUAL_ORIGINAL_GAP",b)&&closing?1:0;}
        catch(IllegalStateException race){if(!QualificationInboxR29.precondition(race))throw race;return 0;}
    }
    private LateSegmentR24(){}
}
