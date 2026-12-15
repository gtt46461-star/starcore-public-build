package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbHelper;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.EvidenceLoopSU1.Cohort;

/** AD01. The cursor is a fair starting key, never a permission or evidence
 * of completion. A later pass also tests obligations before the key. */
final class Su1EvidenceQueueR24 {
    static final int PAGE=16;
    enum Phase { CAPTURE, SETTLE, RECOVER }
    static final String SELECT="SELECT c.cohort_id,c.strategy_id,c.parent_strategy_id,c.evidence_role,"+
            "c.registered_sequence,c.planned_opportunities,c.created_at,c.first_issue ";
    static final String ROSTER=" FROM su1_eval_cohort c JOIN su1_cohort_runtime r ON r.cohort_id=c.cohort_id "+
            "LEFT JOIN su1_opportunity o ON o.cohort_id=c.cohort_id AND o.target_issue=";
    static final String MISSING="(o.opportunity_id IS NULL OR NOT EXISTS(SELECT 1 FROM su1_opportunity_outcome m "+
            "WHERE m.opportunity_id=o.opportunity_id) OR EXISTS(SELECT 1 FROM su1_prediction p "+
            "WHERE p.opportunity_id=o.opportunity_id AND NOT EXISTS(SELECT 1 FROM su1_settlement s "+
            "WHERE s.prediction_id=p.prediction_id)))";
    static final String CAPTURE="r.state='OPEN' AND NOT EXISTS(SELECT 1 FROM su1_opportunity_outcome a "+
            "WHERE a.opportunity_id=o.opportunity_id) AND (o.opportunity_id IS NULL OR NOT EXISTS(SELECT 1 FROM su1_prediction p "+
            "WHERE p.opportunity_id=o.opportunity_id AND p.strategy_id=c.strategy_id) OR "+
            "(c.parent_strategy_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM su1_prediction p "+
            "WHERE p.opportunity_id=o.opportunity_id AND p.strategy_id=c.parent_strategy_id)))";
    static final String DUE="(r.state='OPEN' OR o.opportunity_id IS NOT NULL) AND "+MISSING;
    static final String NEXT="SELECT l.target_issue,l.settlement_hash,l.completed_at FROM "+
            DbHelper.TABLE_R36_SETTLEMENT_TASK+" l WHERE l.status='COMPLETED' AND l.target_issue>=? "+
            "AND l.target_issue>=CAST((SELECT min(first_issue) FROM su1_eval_cohort) AS TEXT) "+
            "AND l.target_issue<=(SELECT max(last_issue) FROM su1_cohort_runtime) AND EXISTS("+
            "SELECT 1"+ROSTER+"CAST(l.target_issue AS INTEGER) WHERE c.first_issue<=CAST(l.target_issue AS INTEGER) "+
            "AND r.last_issue>=l.target_issue AND "+DUE+") ORDER BY l.target_issue LIMIT 1";
    static final class Key {
        final String issue,id;
        final long created;
        Key(String issue,long created,String id){this.issue=issue;this.created=created;this.id=id;}
        static String prefix(Phase phase){return "R24_EVIDENCE/"+phase+"/";}
        static Key read(SQLiteDatabase db,Phase phase){
            String prefix=prefix(phase);
            try(var c=db.rawQuery("SELECT checkpoint_key,cursor_issue FROM su1_runtime_checkpoint "+
                    "WHERE checkpoint_key>=? AND checkpoint_key<? LIMIT 2",new String[]{prefix,prefix+"~"})){
                if(!c.moveToFirst())return null;
                String[] pair=c.getString(0).substring(prefix.length()).split("/",-1);
                String issue=c.getString(1);
                if(pair.length!=2||!pair[0].matches("[0-9]{1,17}")||!pair[1].matches("[0-9a-f]{64}")||
                        !TargetIssueResolver.isValid(issue)||c.moveToNext())
                    throw new IllegalStateException("SU1_CURSOR_CONFLICT");
                return new Key(issue,Long.parseLong(pair[0]),pair[1]);
            }
        }
        boolean same(Key other){
            return other!=null&&created==other.created&&issue.equals(other.issue)&&id.equals(other.id);
        }
    }
    static final class Page {
        final Phase phase;final String issue;
        final Key before;
        final List<Cohort> rows;
        Page(SQLiteDatabase db,Phase phase,String issue){
            if(!TargetIssueResolver.isValid(issue))throw new IllegalArgumentException("SU1_PAGE_ISSUE");
            this.phase=phase;this.issue=issue;
            before=Key.read(db,phase);
            Key start=before!=null&&issue.equals(before.issue)?before:null;
            List<Cohort> found=query(db,phase,issue,start);
            rows=start!=null&&found.isEmpty()?query(db,phase,issue,null):found;
        }
        boolean unchanged(SQLiteDatabase db){
            Key now=Key.read(db,phase);return before==null?now==null:before.same(now);
        }
        void advance(SQLiteDatabase db,Cohort tail,boolean partial){
            if(!db.inTransaction()||!rows.contains(tail)||!unchanged(db))
                throw new IllegalStateException("SU1_EVIDENCE_CURSOR_CAS");
            String prefix=Key.prefix(phase);
            db.execSQL("DELETE FROM su1_runtime_checkpoint WHERE checkpoint_key>=? AND checkpoint_key<?",
                    new Object[]{prefix,prefix+"~"});
            db.execSQL("INSERT INTO su1_runtime_checkpoint(checkpoint_key,cursor_issue,updated_at,deferred_count,last_error) "+
                    "VALUES(?,?,?,?,?)",new Object[]{prefix+tail.created+"/"+tail.id,Long.parseLong(issue),
                    System.currentTimeMillis(),partial?1:0,partial?"R24_YIELD_PARTIAL":""});
        }
    }
    static List<Cohort> query(SQLiteDatabase db,Phase phase,String issue,Key key){
        var out=new ArrayList<Cohort>();
        String sql=SELECT+ROSTER+"? WHERE c.first_issue<=? AND r.last_issue>=? AND "+
                (phase==Phase.CAPTURE?CAPTURE:DUE)+(key==null?"":" AND (c.created_at>? OR (c.created_at=? AND c.cohort_id>?))")+
                " ORDER BY c.created_at,c.cohort_id LIMIT "+PAGE;
        String[] args=key==null?new String[]{issue,issue,issue}:new String[]{issue,issue,issue,
                Long.toString(key.created),Long.toString(key.created),key.id};
        try(var c=db.rawQuery(sql,args)){while(c.moveToNext())out.add(new Cohort(c));}
        return out;
    }
    static String[] next(SQLiteDatabase db){
        Key prior=Key.read(db,Phase.RECOVER);
        String start=prior==null?"":prior.issue;
        // Prefer a ready missing label even if its opportunity outcome
        // already exists. Do not repeatedly scan years of completed draws.
        try(var c=db.rawQuery("SELECT l.target_issue,l.settlement_hash,l.completed_at FROM su1_pending_settlement p "+
                "JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" l ON l.target_issue=CAST(p.target_issue AS TEXT) "+
                "JOIN su1_prediction a ON a.prediction_id=p.prediction_id "+
                "WHERE l.status='COMPLETED' AND NOT EXISTS(SELECT 1 FROM su1_settlement s "+
                "WHERE s.prediction_id=p.prediction_id) ORDER BY p.target_issue LIMIT 1",null)){
            if(c.moveToFirst())return new String[]{c.getString(0),c.getString(1),c.getString(2)};
        }
        for(int loop=0;loop<(prior==null?1:2);loop++){
            try(var c=db.rawQuery(NEXT,new String[]{loop==0?start:""})){
                if(c.moveToFirst())return new String[]{c.getString(0),c.getString(1),c.getString(2)};
            }
        }
        return null;
    }
    private Su1EvidenceQueueR24(){}
}
