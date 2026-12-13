package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.StrictCanonicalJson;
import com.ethk3.novaonepro.r952.CandidateAstR952.Family;
import java.util.*;
import static com.ethk3.novaonepro.FindingWorkR24.h;
import static com.ethk3.novaonepro.FindingWorkR24.read;

/**
 * L05. The writer of a fixed pair seals knowledge at settlement. An event
 * must fit BOTH that publication order and the original issue calendar.
 * Existing actions without an event are never assigned invented event times.
 */
public final class FamilyHistoryR24 {
    private FamilyHistoryR24(){}
    static final String STEP="R24_FAMILY_HISTORY_1",MEMBER="r24_family_member_event",
            OUTCOME="r24_family_terminal",CUT="r24_family_cut",CHOICE="r24_family_choice";
    private static final String LIFE="research_cp4_window_binding",REV="research_row_revision_v2";
    private static final String OBS="research_formal_observation_cp12";
    private static final String LATEST="(SELECT issue FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1)";
    private static boolean table(SQLiteDatabase db,String name){
        return "1".equals(read(db,"SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",name));
    }
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+MEMBER+"(seq INTEGER PRIMARY KEY AUTOINCREMENT,member TEXT NOT NULL,"
                +"structure TEXT NOT NULL,born TEXT NOT NULL,available TEXT NOT NULL,before_state TEXT NOT NULL,"
                +"after_state TEXT NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_family_member ON "+MEMBER+"(member,seq)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+OUTCOME+"(seq INTEGER PRIMARY KEY AUTOINCREMENT,action TEXT NOT NULL UNIQUE,"
                +"family TEXT NOT NULL,source_issue TEXT NOT NULL,available TEXT NOT NULL,terminal TEXT NOT NULL,"
                +"protocol TEXT NOT NULL,origin TEXT NOT NULL,receipt TEXT NOT NULL UNIQUE,at_ms INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_family_terminal ON "+OUTCOME+"(family,source_issue,seq)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CUT+"(source TEXT PRIMARY KEY,window_id TEXT NOT NULL,life TEXT NOT NULL,"
                +"issue TEXT NOT NULL,lower_issue TEXT NOT NULL,at_ms INTEGER NOT NULL,member_seq INTEGER NOT NULL,"
                +"terminal_seq INTEGER NOT NULL,obs_seq INTEGER NOT NULL,cut_hash TEXT NOT NULL UNIQUE)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CHOICE+"(action TEXT PRIMARY KEY,source TEXT NOT NULL,protocol TEXT NOT NULL,"
                +"cut_hash TEXT NOT NULL,choice_hash TEXT NOT NULL,choice_json TEXT NOT NULL)");
        for(String name:Arrays.asList(MEMBER,OUTCOME,CUT,CHOICE))for(String op:Arrays.asList("UPDATE","DELETE"))
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+name+"_fixed_"+op+" BEFORE "+op+" ON "+name+
                    " BEGIN SELECT RAISE(ABORT,'R24_FAMILY_HISTORY_FIXED'); END");
        if(table(db,"r952_candidate"))attach(db);
    }
    /** On a clean installation R952 creates the candidate owner after the critical schema. */
    public static void attach(SQLiteDatabase db){
        if(!table(db,MEMBER)||!table(db,DbHelper.TABLE_DRAWS))return;
        String row="INSERT INTO "+MEMBER+"(member,structure,born,available,before_state,after_state)"
                +" VALUES(NEW.candidate_id,NEW.structural_hash,NEW.created_issue,max(NEW.created_issue,"
                +"ifnull("+LATEST+",NEW.created_issue)),";
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_member_arrival AFTER INSERT ON r952_candidate BEGIN "
                +row+"'',NEW.state); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_member_change AFTER UPDATE OF state ON r952_candidate"
                +" WHEN OLD.state<>NEW.state BEGIN "+row+"OLD.state,NEW.state); END");
        // A candidate identity is a fixed program. A change must be a new
        // candidate. Existing state transitions and future_n updates remain legal.
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_member_identity BEFORE UPDATE OF candidate_id,ast,structural_hash,"
                +"created_issue,created_at ON r952_candidate WHEN OLD.candidate_id<>NEW.candidate_id OR OLD.ast<>NEW.ast"
                +" OR OLD.structural_hash<>NEW.structural_hash OR OLD.created_issue<>NEW.created_issue OR OLD.created_at<>NEW.created_at"
                +" BEGIN SELECT RAISE(ABORT,'R24_MEMBER_IDENTITY'); END");
    }
    private static boolean ready(SQLiteDatabase db){
        return "2".equals(read(db,"SELECT count(*) FROM sqlite_master WHERE type='trigger' AND name IN "
                +"('r24_member_arrival','r24_member_change')"));
    }
    private static long seq(SQLiteDatabase db,String table){
        return Long.parseLong(read(db,"SELECT ifnull((SELECT seq FROM sqlite_sequence WHERE name=?),0)",table));
    }
    private static String seal(String source,String window,String life,String issue,String lower,long at,long members,
                               long actions,long observations){
        return h("R24_FAMILY_CUT_1|"+source+'|'+window+'|'+life+'|'+issue+'|'+lower+'|'+at+'|'+members+'|'+actions+'|'+observations);
    }
    static void capture(SQLiteDatabase db,String source,String window,String issue,long settled){
        if(!db.inTransaction())throw new IllegalStateException("R24_FAMILY_CUT_TX");
        // R932 also settles windows which never belonged to a CP4 lifetime.
        if(!ready(db)||!table(db,LIFE)||!table(db,REV)||!table(db,OBS))return;
        String life=read(db,"SELECT lifetime_id FROM "+LIFE+" WHERE window_id=?",window);
        if(life==null)return;
        long members=seq(db,MEMBER),actions=seq(db,OUTCOME),observations=seq(db,REV);
        String lower=read(db,"SELECT min(target_issue) FROM (SELECT o.target_issue FROM "+OBS+" o"
                +PeerSearchR24.version("o")+" WHERE o.lifetime_id=? AND o.target_issue<=? AND ro.generation<=?"
                +" ORDER BY o.target_issue DESC LIMIT 300)",life,issue,""+observations);
        if(lower==null)lower=issue;
        String cut=seal(source,window,life,issue,lower,settled,members,actions,observations);
        db.execSQL("INSERT OR IGNORE INTO "+CUT+" VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{
                source,window,life,issue,lower,settled,members,actions,observations,cut});
        if(!cut.equals(read(db,"SELECT cut_hash FROM "+CUT+" WHERE source=?",source)))
            throw new IllegalStateException("R24_FAMILY_CUT_CONFLICT");
    }
    static long peerCut(SQLiteDatabase db,ResearchFeedbackCP12.Source s,long fallback){
        if(!table(db,CUT))return fallback;
        String seq=read(db,"SELECT obs_seq FROM "+CUT+" WHERE source=? AND issue=? AND life=? AND window_id=?",
                s.hash,s.issue,s.life,s.window);
        return seq==null?fallback:Long.parseLong(seq);
    }
    // In canonical AST3 the top-level family precedes featureManifest and nodes.
    // ExpertRef contains only digests and position. A nested atom family must
    // never place the same graph into multiple populations.
    static Family family(String ast){
        if(ast==null||!ast.startsWith("AST3:{"))return null;
        String token="\"family\":\"";
        int i=ast.indexOf(token),end=ast.indexOf("\"featureManifest\":");
        if(i<0||i>end)return null;
        i+=token.length();int j=ast.indexOf('"',i);
        if(j<=i||j-i>32)return null;
        try{return Family.valueOf(ast.substring(i,j));}catch(IllegalArgumentException malformed){return null;}
    }
    /** Called in the existing action or result transaction, never by export.
     * 120, unresolved, integrity failures and missing comparisons are not votes. */
    public static void terminal(SQLiteDatabase db,String action,String last){
        if(!db.inTransaction())throw new IllegalStateException("R24_FAMILY_OUTCOME_TX");
        if(!ready(db))return;
        String sql="SELECT a.state,a.protocol_hash,a.evidence_hash,b.source_issue,c.ast,c.structural_hash,"
                +"l.lifetime_id,a.last_error,a.operator,f.candidate_version FROM research_action_v2 a"
                +" JOIN research_finding_v2 f ON f.finding_id=a.finding_id"
                +" JOIN research_action_input_boundary_cp12 b ON b.action_id=a.action_id AND b.evidence_hash=a.evidence_hash"
                +" JOIN research_cp4_frozen_lifetime l ON l.lifetime_id=f.candidate_version"
                +" JOIN "+ResearchEvaluationRunR967.ALL+" p ON l.candidate_key='algorithm:'||p.candidate_id"
                +" JOIN r952_candidate c ON c.candidate_id=p.learner_id"
                +" WHERE a.action_id=? AND a.action_type<>'HOLD' AND a.operator<>'CREATE'";
        try(Cursor c=db.rawQuery(sql,new String[]{action})){
            if(!c.moveToFirst())return;
            Family f=family(c.getString(4));if(f==null)return;
            String from=c.getString(3),status=c.getString(0),verdict=c.getString(7),proof=c.getString(2);
            if("EVALUATED".equals(status)){
                if(!"REJECTED".equals(verdict)||!TargetIssueResolver.isValid(last))return;
                proof=read(db,"SELECT evidence_hash FROM research_result_v2 WHERE action_id=? AND endpoint_n=360"
                        +" AND verdict='REJECTED' AND paired_n>=300 AND future_n>=342",action);
                if(proof==null)return;
                status="REJECTED_360";
            }else if("NO_OP".equals(status))last=from;
            else return;
            if(!TargetIssueResolver.isValid(from)||last.compareTo(from)<0)return;
            String upper=read(db,"SELECT "+LATEST);
            if(upper!=null&&upper.compareTo(last)>0)last=upper;
            String protocol=c.getString(1),origin=h(c.getString(5)+'|'+c.getString(6)+'|'+proof+'|'+c.getString(8)+'|'+verdict);
            String receipt=h("R24_FAMILY_OUTCOME|"+action+'|'+f+'|'+from+'|'+last+'|'+status+'|'+protocol+'|'+origin);
            db.execSQL("INSERT OR IGNORE INTO "+OUTCOME+"(action,family,source_issue,available,terminal,protocol,origin,receipt,at_ms)"
                    +" VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{action,f.name(),from,last,status,protocol,origin,receipt,System.currentTimeMillis()});
            if(!receipt.equals(read(db,"SELECT receipt FROM "+OUTCOME+" WHERE action=?",action)))
                throw new IllegalStateException("R24_FAMILY_TERMINAL_CONFLICT");
        }
    }
    static final class Decision {
        final Map<String,Object> record=new TreeMap<>();
        String proposed="";
    }
    static Decision choose(SQLiteDatabase db,ResearchFeedbackCP12.Source s,long deadline){
        Decision decision=new Decision();
        Map<String,Object> out=decision.record;
        out.put("source",s.hash);out.put("through",s.issue);out.put("life",s.life);
        out.put("status","UNRECONSTRUCTABLE_NO_SETTLEMENT_CUT");
        if(!ready(db)||s.ast==null||s.ast.formatVersion!=3)return decision;
        String lower,cut;long members,actions,observations,at;
        try(Cursor c=db.rawQuery("SELECT lower_issue,member_seq,terminal_seq,obs_seq,at_ms,cut_hash FROM "+CUT+
                " WHERE source=? AND window_id=? AND life=? AND issue=?",new String[]{s.hash,s.window,s.life,s.issue})){
            if(!c.moveToFirst())return decision;
            lower=c.getString(0);members=c.getLong(1);actions=c.getLong(2);
            observations=c.getLong(3);at=c.getLong(4);cut=c.getString(5);
        }
        if(!cut.equals(seal(s.hash,s.window,s.life,s.issue,lower,at,members,actions,observations)))
            throw new IllegalStateException("R24_FAMILY_CUT_DIGEST");
        out.put("cut",cut);out.put("member_seq",members);out.put("outcome_seq",actions);out.put("observation_seq",observations);
        out.put("lower",lower);out.put("parent_family",s.ast.family.name());out.put("position",s.position);
        out.put("legacy","NO_EVENT_NO_VOTE");out.put("quorum",3);
        List<String> failures=new ArrayList<>(),proofs=new ArrayList<>();
        // Three most recent admissible identities suffice for the threshold.
        // Do not serialize an arbitrary number of old actions in a CP12 proposal.
        try(Cursor c=db.rawQuery("SELECT action,receipt FROM "+OUTCOME+" WHERE family=? AND source_issue BETWEEN ? AND ?"
                +" AND available<=? AND seq<=? AND at_ms<=? AND terminal IN ('NO_OP','REJECTED_360')"
                +" ORDER BY source_issue DESC,seq DESC LIMIT 3",new String[]{s.ast.family.name(),lower,s.issue,s.issue,
                ""+actions,""+at})){
            while(c.moveToNext()){failures.add(c.getString(0));proofs.add(c.getString(1));}
        }
        out.put("votes",failures);out.put("vote_receipts",proofs);
        if(failures.size()<3){out.put("status","BELOW_THREE");return decision;}
        Map<String,Integer> sizes=new TreeMap<>();
        for(Family f:Family.values())sizes.put(f.name(),0);
        String root=h("R24_MEMBER_V1|"+cut);
        // The first transition beyond either watermark retains the old state.
        // An insertion has an empty previous state. Legacy rows are admitted
        // only to new cuts, with the state actually observed at the cut.
        String sql="SELECT c.candidate_id,c.structural_hash,substr(c.ast,1,4096),"
                +"coalesce((SELECT e.before_state FROM "+MEMBER+" e WHERE e.member=c.candidate_id"
                +" AND (e.seq>? OR e.available>?) ORDER BY e.seq LIMIT 1),c.state) prior"
                +" FROM r952_candidate c WHERE c.created_issue<=? AND c.created_at<=? AND c.ast LIKE 'AST3:%'"
                +" ORDER BY c.candidate_id";
        int scanned=0,unclassified=0;
        try(Cursor c=db.rawQuery(sql,new String[]{""+members,s.issue,s.issue,""+at})){
            while(c.moveToNext()){
                if((scanned++%32)==0)ResearchFeedbackCP12.check(deadline);
                String state=c.getString(3);
                if(state==null||state.isEmpty())continue;
                Family f=family(c.getString(2));
                if(f==null){unclassified++;continue;}
                root=h(root+'|'+c.getString(0)+'|'+c.getString(1)+'|'+f+'|'+state);
                if(!Arrays.asList("QUARANTINED","QUALITY_PRUNED","RESOURCE_RETIRED","RETIRED","REVOKED",
                        "INVALIDATED","ARCHIVED","PAUSED").contains(state))
                    sizes.put(f.name(),sizes.get(f.name())+1);
            }
        }
        out.put("member_root",root);out.put("members_by_family",sizes);out.put("unclassified",unclassified);
        if(unclassified>0){out.put("status","UNRECONSTRUCTABLE_MEMBER");return decision;}
        Family selected=null;
        for(Family f:Family.values())if(f!=s.ast.family&&(selected==null||sizes.get(f.name())<sizes.get(selected.name())))selected=f;
        if(selected==null)throw new IllegalStateException("R24_NO_ALTERNATIVE_FAMILY");
        decision.proposed=selected.name();out.put("selected",selected.name());out.put("status","QUORUM");
        return decision;
    }
    static void bind(SQLiteDatabase db,ResearchFeedbackCP12.Source s,ResearchFeedbackCP12.Finding f,
                     Map<String,Object> p){
        Object raw=p.get("family_selection_r24");
        if(raw==null){
            if("THREE_UNCONFIRMED_ACTIONS_LAST_300".equals(p.get("reason")))
                throw new IllegalStateException("R24_FAMILY_ORIGINAL_REQUIRED");
            return;
        }
        String json=StrictCanonicalJson.writeContext(raw);
        if(!json.equals(StrictCanonicalJson.writeContext(StrictCanonicalJson.readContextObject(f.json).get("family_selection_r24"))))
            throw new IllegalStateException("R24_FAMILY_FINDING_CHANGED");
        Map<String,Object> choice=StrictCanonicalJson.readContextObject(json);
        if(!s.hash.equals(choice.get("source"))||!s.issue.equals(choice.get("through"))||!s.life.equals(choice.get("life")))
            throw new IllegalStateException("R24_FAMILY_SOURCE");
        String cut=(String)choice.get("cut");
        if(cut==null){
            if("NEW_FAMILY".equals(f.type))throw new IllegalStateException("R24_FAMILY_CUT_MISSING");
            return;
        }
        if(!cut.equals(read(db,"SELECT cut_hash FROM "+CUT+" WHERE source=? AND life=? AND issue=?",s.hash,s.life,s.issue)))
            throw new IllegalStateException("R24_FAMILY_STALE");
        db.execSQL("INSERT INTO "+CHOICE+" VALUES(?,?,?,?,?,?)",new Object[]{f.actionId,s.hash,f.protocol,cut,h(json),json});
        requireAction(db,f.actionId,f.proposal);
    }
    public static void requireAction(SQLiteDatabase db,String action,String proposal){
        Map<String,Object> p=StrictCanonicalJson.readContextObject(proposal);
        Object raw=p.get("family_selection_r24");
        if(raw==null){
            if("THREE_UNCONFIRMED_ACTIONS_LAST_300".equals(p.get("reason")))
                throw new IllegalStateException("R24_FAMILY_CUT_NOT_RECORDED");
            return;
        }
        String json=StrictCanonicalJson.writeContext(raw);
        Map<String,Object> m=StrictCanonicalJson.readContextObject(json);
        boolean selected="NEW_FAMILY".equals(p.get("action_type"));
        if(!selected&&m.get("cut")==null)return;
        if(!json.equals(read(db,"SELECT r.choice_json FROM "+CHOICE+" r JOIN "+CUT+" c ON c.source=r.source"
                +" AND r.cut_hash=c.cut_hash WHERE r.action=? AND r.protocol=? AND r.choice_hash=?"
                +" AND r.cut_hash=? AND c.issue=? AND c.life=?",action,h(proposal),h(json),
                String.valueOf(m.get("cut")),String.valueOf(p.get("source_issue")),String.valueOf(p.get("parent_lifetime")))))
            throw new IllegalStateException("R24_FAMILY_CHOICE_CHANGED");
        if(selected){
            if(!"QUORUM".equals(m.get("status"))||!Objects.equals(m.get("selected"),p.get("new_family"))
                    ||Objects.equals(m.get("selected"),m.get("parent_family")))throw new IllegalStateException("R24_FAMILY_SELECTION");
            List<?> votes=(List<?>)m.get("votes"),proofs=(List<?>)m.get("vote_receipts");
            if(votes.size()!=3||proofs.size()!=3||new HashSet<>(votes).size()!=3)throw new IllegalStateException("R24_FAMILY_QUORUM");
            for(int i=0;i<3;i++){
                String expected=read(db,"SELECT o.receipt FROM "+OUTCOME+" o JOIN "+CUT+" c ON c.cut_hash=?"
                        +" AND o.source_issue BETWEEN c.lower_issue AND c.issue AND o.seq<=c.terminal_seq"
                        +" AND o.available<=c.issue AND o.at_ms<=c.at_ms WHERE o.action=? AND o.family=?"
                        +" AND o.terminal IN ('NO_OP','REJECTED_360')",String.valueOf(m.get("cut")),
                        String.valueOf(votes.get(i)),String.valueOf(m.get("parent_family")));
                if(expected==null||!expected.equals(proofs.get(i)))throw new IllegalStateException("R24_FAMILY_OUTCOME_CHANGED");
            }
        }
    }
}
