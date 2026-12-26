package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.List;

/** Scheduling metadata only. Existing CP12 projection, rejection and ACK tables
 * remain the authorities. A page visit grants no feedback or training credit. */
public final class FeedbackCursorR24 {
    private FeedbackCursorR24(){}
    static final String WORK="r24_feedback_input",SCAN="r24_feedback_scan";
    static final String CONSUMER="RESEARCH_FEEDBACK_CP12";
    private static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    static final int PAGE=4;
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+SCAN+"(game TEXT PRIMARY KEY,last_issue TEXT NOT NULL,"
                +"last_window TEXT NOT NULL,last_lifetime TEXT NOT NULL,wraps INTEGER NOT NULL,visited INTEGER NOT NULL,"
                +"updated_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+WORK+"(game TEXT NOT NULL,window_id TEXT NOT NULL,target_issue TEXT NOT NULL,"
                +"source_hash TEXT NOT NULL,lifetime_id TEXT NOT NULL,revision TEXT NOT NULL,first_seen INTEGER NOT NULL,"
                +"generation INTEGER NOT NULL,state TEXT NOT NULL CHECK(state IN('CHECKING','WAIT','ACK','REJECTED')),"
                +"reason TEXT NOT NULL,retry_at INTEGER NOT NULL,updated_at INTEGER NOT NULL,receipt TEXT,"
                +"PRIMARY KEY(game,window_id,target_issue,source_hash))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_feedback_pending ON "+WORK+"(target_issue,lifetime_id)"
                +" WHERE state IN('CHECKING','WAIT')");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_feedback_immutable BEFORE UPDATE ON "+WORK+
                " WHEN OLD.state IN('ACK','REJECTED') OR NEW.game<>OLD.game OR NEW.window_id<>OLD.window_id"
                +" OR NEW.target_issue<>OLD.target_issue OR NEW.source_hash<>OLD.source_hash"
                +" BEGIN SELECT RAISE(ABORT,'R24_FEEDBACK_IMMUTABLE'); END");
    }
    public static final String INDEX_STEP="R24_FEEDBACK_INDEX_V1";
    private static final String PAIR_INDEX="CREATE INDEX r24_pair_seek ON research_fixed_pair_r932(target_issue,window_id)";
    private static final String LIFE_INDEX="CREATE INDEX r24_life_seek ON research_cp4_window_binding(lifetime_id,window_id)";
    static boolean exactIndexes(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT sql FROM main.sqlite_master WHERE type='index' AND name IN"
                +" ('r24_pair_seek','r24_life_seek') ORDER BY name",null)){
            return c.moveToFirst()&&LIFE_INDEX.equals(c.getString(0))&&c.moveToNext()
                    &&PAIR_INDEX.equals(c.getString(0))&&!c.moveToNext();
        }
    }
    public static void index(SQLiteDatabase db){
        install(db);
        for(String sql:new String[]{PAIR_INDEX,LIFE_INDEX})
            db.execSQL(sql.replace("CREATE INDEX ","CREATE INDEX IF NOT EXISTS "));
        if(!exactIndexes(db))throw new IllegalStateException("R24_FEEDBACK_INDEX_DEFINITION");
    }
    static final class Ticket{
        final String window,issue,source,life,revision;
        final long generation;
        Ticket(String[] key,String revision,long generation){
            window=key[0];issue=key[1];source=key[2];life=key[3];this.revision=revision;this.generation=generation;
        }
        String[] args(){return new String[]{window,issue,source};}
    }
    private static final String OPEN=" NOT EXISTS(SELECT 1 FROM research_feedback_rejection_cp12 r"
            +" WHERE r.window_id=p.window_id AND r.target_issue=p.target_issue)"
            +" AND NOT EXISTS(SELECT 1 FROM research_projection_ack_v2 a WHERE a.consumer='"
            +CONSUMER+"' AND a.source_hash=p.candidate_hash)";
    private static final String KEY="game='PK10' AND window_id=? AND target_issue=? AND source_hash=?";
    private static final String SEEK="SELECT p.window_id,p.target_issue,p.candidate_hash,coalesce(b.lifetime_id,'')"
            +" FROM research_fixed_pair_r932 p LEFT JOIN research_cp4_window_binding b ON b.window_id=p.window_id"
            +" WHERE p.target_issue>=? AND (p.target_issue>? OR p.window_id>?) AND p.candidate_hit IN(0,1)"
            +" AND p.settled_at>0 AND "+OPEN+" ORDER BY p.target_issue,p.window_id LIMIT "+PAGE;
    private static List<String[]> page(SQLiteDatabase db,String issue,String window){
        List<String[]> rows=new ArrayList<>();
        try(Cursor c=db.rawQuery(SEEK,new String[]{issue,issue,window})){
            while(c.moveToNext())rows.add(new String[]{c.getString(0),c.getString(1),c.getString(2),c.getString(3)});
        }
        return rows;
    }
    /** A receiver may predate its scheduler or have completed in another
     * generation. Only an expired, previously claimed ticket can take this
     * route. The original sealed projection still has to pass full replay. */
    private static List<String[]> delivered(SQLiteDatabase db,long now){
        String sql="SELECT t.window_id,t.target_issue,t.source_hash,t.lifetime_id FROM "+WORK+" t"
                +" JOIN research_projection_ack_v2 a ON a.consumer=? AND a.source_hash=t.source_hash"
                +" AND a.through_issue=t.target_issue JOIN "+FindingWorkR24.ACK+" f ON f.source=t.source_hash"
                +" AND f.life=t.lifetime_id AND f.issue=t.target_issue AND f.ack_hash=a.result_hash"
                +" WHERE t.game='PK10' AND t.state IN('CHECKING','WAIT')"
                +" AND (t.retry_at<=? OR t.updated_at>?) ORDER BY t.target_issue,t.lifetime_id LIMIT 1";
        String time=String.valueOf(now);
        List<String[]> out=new ArrayList<>();
        try(Cursor c=db.rawQuery(sql,new String[]{CONSUMER,time,time})){
            if(c.moveToFirst())out.add(new String[]{c.getString(0),c.getString(1),c.getString(2),c.getString(3)});
        }
        return out;
    }
    /** Snapshot the original dependencies, including absence. A newly arrived
     * source changes this token and wakes the item before its retry time. */
    static String revision(SQLiteDatabase db,String window,String issue,String hash){
        String sql="SELECT p.candidate_hash,p.candidate_hit,p.settled_at,b.lifetime_id,b.plan_hash,l.identity_hash,"
                +"w.candidate_key,w.structural_hash,f.model_hash,pd.record_hash,pd.label_hash,pd.settlement_hash,"
                +"pd.proof_error,pd.settled,s.status,s.completed_at,s.settlement_hash,s.draw_hash,"
                +"d.draw_hash_v2,d.dirty,d.first_seen_at,pd.input_hash,pd.hit,pd.captured_at"
                +" FROM research_fixed_pair_r932 p LEFT JOIN research_cp4_window_binding b ON b.window_id=p.window_id"
                +" LEFT JOIN research_cp4_frozen_lifetime l ON l.lifetime_id=b.lifetime_id"
                +" LEFT JOIN research_fixed_window_r932 w ON w.window_id=p.window_id"
                +" LEFT JOIN "+ResearchEvaluationRunR967.ALL+" f ON f.candidate_id=substr(w.candidate_key,11)"
                +" LEFT JOIN r958_frozen_predraw pd ON pd.candidate_id=f.candidate_id AND pd.target_issue=p.target_issue"
                +" LEFT JOIN "+TASK+" s ON s.target_issue=p.target_issue"
                +" LEFT JOIN "+DrawDependencyInputCP12.SOURCE+" d ON d.issue=p.target_issue"
                +" WHERE p.window_id=? AND p.target_issue=? AND p.candidate_hash=?";
        try(Cursor c=db.rawQuery(sql,new String[]{window,issue,hash})){
            if(!c.moveToFirst())return "";
            StringBuilder b=new StringBuilder("R24_FEEDBACK_SOURCE_1");
            for(int i=0;i<c.getColumnCount();i++){
                String v=c.isNull(i)?null:c.getString(i);
                b.append('|').append(v==null?-1:v.length()).append(':');
                if(v!=null)b.append(v);
            }
            if(c.moveToNext())throw new IllegalStateException("R24_AMBIGUOUS_FEEDBACK");
            return V51ChecksumEngine.sha256(b.toString());
        }
    }
    static boolean predecessor(SQLiteDatabase db,Ticket t){
        if(t.life.isEmpty())return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM research_cp4_window_binding b JOIN research_fixed_pair_r932 p"
                +" ON p.window_id=b.window_id WHERE b.lifetime_id=? AND p.target_issue<? AND "+OPEN+" LIMIT 1",
                new String[]{t.life,t.issue})){return c.moveToFirst();}
    }
    static Ticket take(SQLiteDatabase db,long now){
        if(!db.inTransaction())throw new IllegalStateException("R24_FEEDBACK_WRITER");
        String issue="",window="",last="";
        try(Cursor c=db.rawQuery("SELECT last_issue,last_window,last_lifetime FROM "+SCAN+" WHERE game='PK10'",null)){
            if(c.moveToFirst()){issue=c.getString(0);window=c.getString(1);last=c.getString(2);}
        }
        List<String[]> rows=page(db,issue,window);
        boolean wrap=rows.isEmpty()&&!issue.isEmpty();
        if(rows.isEmpty())rows=delivered(db,now);
        if(wrap&&rows.isEmpty())rows=page(db,"","");
        if(rows.isEmpty())return null;
        db.execSQL("INSERT OR IGNORE INTO "+SCAN+" VALUES('PK10','','','',0,0,?)",new Object[]{now});
        Ticket choice=null;String[] tail=null;
        for(String[] key:rows){
            tail=key;
            String revision=revision(db,key[0],key[1],key[2]);
            if(revision.isEmpty())continue;
            long generation=1;
            try(Cursor c=db.rawQuery("SELECT generation,state,retry_at,revision,updated_at,lifetime_id FROM "+WORK+
                    " WHERE "+KEY,new String[]{key[0],key[1],key[2]})){
                if(c.moveToFirst()){
                    if("ACK".equals(c.getString(1))||"REJECTED".equals(c.getString(1)))continue;
                    if(c.getLong(2)>now&&now>=c.getLong(4)&&c.getString(3).equals(revision))continue;
                    generation=c.getLong(0)+1;
                }
            }
            Ticket t=new Ticket(key,revision,generation);
            if(choice==null)choice=t;
            if(!key[3].equals(last)){choice=t;break;}
        }
        // Lend one turn to a different lifetime on this page. Skipped rows
        // remain authoritative, and are rediscovered on the next wrap.
        db.execSQL("UPDATE "+SCAN+" SET last_issue=?,last_window=?,last_lifetime=?,wraps=wraps+?,"
                +"visited=visited+1,updated_at=? WHERE game='PK10'",
                new Object[]{choice==null?tail[1]:choice.issue,choice==null?tail[0]:choice.window,
                        choice==null?last:choice.life,wrap?1:0,now});
        if(choice==null)return null;
        Ticket t=choice;
        if(t.generation==1){
            db.execSQL("INSERT INTO "+WORK+" VALUES('PK10',?,?,?,?,?,?,1,'CHECKING','',?,?,NULL)",
                    new Object[]{t.window,t.issue,t.source,t.life,t.revision,now,now+30000,now});
        }else{
            db.execSQL("UPDATE "+WORK+" SET generation=?,state='CHECKING',reason='',retry_at=?,updated_at=?,"
                    +"lifetime_id=?,revision=? WHERE "+KEY+" AND generation=? AND state IN('WAIT','CHECKING')",
                    new Object[]{t.generation,now+30000,now,t.life,t.revision,t.window,t.issue,t.source,t.generation-1});
        }
        changed(db);
        if(predecessor(db,t)){defer(db,t,"WAIT_LIFETIME_PREDECESSOR",now);return null;}
        return t;
    }
    static boolean current(SQLiteDatabase db,Ticket t){
        if(!db.inTransaction())throw new IllegalStateException("R24_FEEDBACK_WRITER");
        try(Cursor c=db.rawQuery("SELECT generation,revision FROM "+WORK+" WHERE "+KEY+" AND state='CHECKING'",t.args())){
            if(!c.moveToFirst()||t.generation!=c.getLong(0)||!t.revision.equals(c.getString(1)))return false;
        }
        return !predecessor(db,t)&&t.revision.equals(revision(db,t.window,t.issue,t.source));
    }
    static void defer(SQLiteDatabase db,Ticket t,String why,long now){
        if(!db.inTransaction())throw new IllegalStateException("R24_FEEDBACK_WRITER");
        db.execSQL("UPDATE "+WORK+" SET state='WAIT',reason=?,updated_at=?,retry_at=? WHERE "+KEY+
                " AND generation=? AND revision=? AND state='CHECKING'",
                new Object[]{why,now,now+1000,t.window,t.issue,t.source,t.generation,t.revision});
    }
    static void finish(SQLiteDatabase db,Ticket t,ResearchFeedbackCP12.Source original,String proof,long now){
        boolean accepted=original!=null;
        if(!db.inTransaction())throw new IllegalStateException("R24_FEEDBACK_WRITER");
        String receipt=null;
        if(!current(db,t))throw new IllegalStateException("R35_FEEDBACK_TICKET_DRIFT");
        String sql=accepted?
                "SELECT a.result_hash,o.candidate_key,o.learner_id,o.position,o.actual_digit,o.prediction_mask,"
                +"o.selected_hit_p,o.hit,o.label_hash,o.settlement_hash,o.frozen_at,o.receipt_hash,f.input_hash"
                +" FROM research_projection_ack_v2 a JOIN research_formal_observation_cp12 o"
                +" ON o.source_hash=a.source_hash AND o.target_issue=a.through_issue"
                +" JOIN "+FindingWorkR24.ACK+" f ON f.source=o.source_hash AND f.issue=o.target_issue"
                +" AND f.life=o.lifetime_id AND f.ack_hash=a.result_hash WHERE a.consumer='"+CONSUMER+"'"
                +" AND o.window_id=? AND o.target_issue=? AND o.source_hash=? AND o.lifetime_id=?":
                "SELECT rejection_hash,failure_code FROM research_feedback_rejection_cp12"
                +" WHERE window_id=? AND target_issue=? AND source_hash=? AND lifetime_id=?";
        try(Cursor c=db.rawQuery(sql,new String[]{t.window,t.issue,t.source,t.life})){
            if(c.moveToFirst()){
                receipt=c.getString(0);
                boolean exact=accepted?
                        original.key.equals(c.getString(1))&&original.parent.equals(c.getString(2))
                        &&original.position==c.getInt(3)&&original.actual==c.getInt(4)&&original.mask==c.getInt(5)
                        &&Double.compare(original.p,c.getDouble(6))==0&&original.hit==c.getInt(7)
                        &&original.label.equals(c.getString(8))&&original.settlement.equals(c.getString(9))
                        &&original.frozenAt==c.getLong(10)&&original.fingerprint.equals(c.getString(11))
                        &&proof.equals(c.getString(12)):
                        proof.equals(c.getString(1))&&V51ChecksumEngine.sha256("CP12_REJECTED_FORMAL|"+t.window+'|'
                                +t.issue+'|'+t.source+'|'+t.life+'|'+proof).equals(receipt);
                if(!exact||c.moveToNext())throw new IllegalStateException("R35_FEEDBACK_READBACK_DRIFT");
            }
        }
        if(receipt==null||!receipt.matches("[0-9a-f]{64}"))throw new IllegalStateException("R24_FEEDBACK_ORIGINAL_REQUIRED");
        if(accepted&&!"ACK_AND_DISPOSITIONS_VERIFIED".equals(FindingWorkR24.verify(db,t.source,t.issue,proof,receipt)))
            throw new IllegalStateException("R35_FEEDBACK_SEAL_REQUIRED");
        db.execSQL("UPDATE "+WORK+" SET state=?,updated_at=?,retry_at=0,receipt=? WHERE "+KEY+
                " AND generation=? AND revision=? AND state='CHECKING'",
                new Object[]{accepted?"ACK":"REJECTED",now,receipt,t.window,t.issue,t.source,t.generation,t.revision});
        changed(db);
    }
    private static void changed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT changes()",null)){
            if(!c.moveToFirst()||c.getInt(0)!=1)throw new IllegalStateException("R24_FEEDBACK_CAS");
        }
    }
}
