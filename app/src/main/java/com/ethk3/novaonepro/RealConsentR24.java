package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;

/**
 * User consent and a usable certificate are separate requirements. The
 * original switch remains necessary. Legacy ON has no new scope. Each
 * change starts a new generation, including OFF followed by ON.
 */
public final class RealConsentR24 {
    private RealConsentR24(){}
    public enum Route {
        R958(1), SU1(2), R31_R27(4), SU2(8);
        final int bit;
        Route(int bit){this.bit=bit;}
    }
    static final String HEAD="R24.REAL.CONSENT.1", EVENT=HEAD+".EVENT.";
    static final String TABLE="research_consent_selection_r24";
    static final String COLUMNS="target_issue,bundle_hash,lane,candidate_id,certificate_hash,roster_hash,frozen_at,"+
            "grant_id,generation,decision,receipt";
    static final String SWITCH=RealAuthoritySU2.USER_SWITCH;
    static final String OFF="USER_DISABLED", NO_SCOPE="USER_SCOPE_MISSING", CHANGED="USER_GENERATION_CHANGED",
            PENDING="USER_REVOKE_PENDING", ALLOW="EXPLICIT_SOURCE_CONSENT";
    static final String USER_OPERATION="R24_USER_REAL_CONSENT";
    static final String INVENTED="INVENTED_ALGORITHM";
    static final String ZERO="";

    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(target_issue TEXT PRIMARY KEY,bundle_hash TEXT NOT NULL,"+
                "lane TEXT NOT NULL,candidate_id TEXT NOT NULL,certificate_hash TEXT NOT NULL,roster_hash TEXT NOT NULL,"+
                "frozen_at INTEGER NOT NULL,grant_id TEXT NOT NULL,generation INTEGER NOT NULL,decision TEXT NOT NULL,receipt TEXT NOT NULL)");
        for(String op:new String[]{"UPDATE","DELETE","INSERT"}){
            String collision="INSERT".equals(op)?" WHEN EXISTS(SELECT 1 FROM "+TABLE+
                    " WHERE target_issue=NEW.target_issue)":"";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_selection_no_"+op.toLowerCase(Locale.ROOT)+
                    " BEFORE "+op+" ON "+TABLE+collision+" BEGIN SELECT RAISE(ABORT,'R24_CONSENT_SELECTION_IMMUTABLE'); END");
        }
    }

    public static Route route(String candidate){
        if(candidate==null)return null;
        if(MainlineFreezeProofR31.candidate(candidate))return Route.R31_R27;
        if(candidate.startsWith(CertificateSU1.PREFIX)&&candidate.length()>CertificateSU1.PREFIX.length())return Route.SU1;
        if(candidate.startsWith(CertificateSU2.PREFIX)&&candidate.length()>CertificateSU2.PREFIX.length())return Route.SU2;
        if(candidate.startsWith(FrozenCandidateAdapterR958.PREFIX)&&candidate.length()>FrozenCandidateAdapterR958.PREFIX.length())return Route.R958;
        return null;
    }

    static final class State {
        final String id,reason;
        final int mask;
        final long generation,changed;
        State(String id,int mask,long generation,long changed,String reason){
            this.id=id;this.mask=mask;this.generation=generation;this.changed=changed;this.reason=reason;
        }
        State(String reason){this(ZERO,0,0,0,reason);}
        boolean enabled(Route route){return route!=null&&reason.isEmpty()&&(mask&route.bit)!=0;}
        String problem(Route route){
            if(RevocationR24.pending())return PENDING;
            return !reason.isEmpty()?reason:enabled(route)?ZERO:NO_SCOPE;
        }
    }
    static String seal(String value){return HashingSU1.fields(HEAD,value);}
    static State parse(String id,String raw){
        if(id==null||raw==null||raw.length()>580||!seal(raw).equals(id))return new State(NO_SCOPE);
        String[] parts=raw.split("[|]",-1);
        try{
            if(parts.length!=8||!"1".equals(parts[0])||!parts[4].matches("[0-9a-f-]{36}")||
                    !parts[5].isEmpty()&&!parts[5].matches("[0-9a-f]{64}"))return new State(NO_SCOPE);
            long generation=Long.parseLong(parts[1]),at=Long.parseLong(parts[2]);
            int mask=Integer.parseInt(parts[3]);
            if(mask<0||mask>15||generation<1||at<1)return new State(NO_SCOPE);
            if(mask==0){
                if(!"OFF".equals(parts[6])||!parts[7].isEmpty())return new State(NO_SCOPE);
            }else if((Route.valueOf(parts[6]).bit&mask)==0||!parts[7].matches("[0-9a-f]{64}"))return new State(NO_SCOPE);
            return new State(id,mask,generation,at,mask==0?OFF:ZERO);
        }catch(IllegalArgumentException invalid){return new State(NO_SCOPE);}
    }
    static State read(SQLiteDatabase db){
        if(db==null)return new State(OFF);
        try(Cursor c=db.rawQuery("SELECT h.state_value,h.updated_at,g.state_value,g.updated_at,s.state_value,s.updated_at"+
                " FROM app_state h LEFT JOIN app_state g ON g.state_key=?||h.state_value"+
                " LEFT JOIN app_state s ON s.state_key=? WHERE h.state_key=?",new String[]{EVENT,SWITCH,HEAD})){
            if(!c.moveToFirst())return new State(OFF);
            State result=parse(c.getString(0),c.getString(2));
            if(result.generation==0)return result;
            if(result.changed!=c.getLong(1)||result.changed!=c.getLong(3)||result.changed!=c.getLong(5)||
                    !(result.mask==0?"0":"1").equals(c.getString(4)))return new State(CHANGED);
            return result;
        }
    }

    /** Invoked by the confirmation button after the original certificate
     * owner has been read again. No caller can enable by writing SWITCH. */
    static State change(SQLiteDatabase db,ConsentDirectoryR24.Entry reviewed,String expected,long now){
        if(!db.inTransaction()||now<=0)throw new IllegalStateException("R24_CONSENT_WRITER");
        State old=read(db);
        if(reviewed!=null&&(!reviewed.valid()||!old.id.equals(expected)||RevocationR24.pending()))
            throw new IllegalStateException(CHANGED);
        int mask=reviewed==null?0:old.mask|reviewed.route.bit;
        long generation=Math.addExact(old.generation,1L);
        String raw="1|"+generation+"|"+now+"|"+mask+"|"+UUID.randomUUID()+"|"+old.id+"|"+
                (reviewed==null?"OFF|":reviewed.route.name()+"|"+reviewed.seal);
        String id=seal(raw);
        String add=" INTO app_state(state_key,state_value,updated_at) VALUES(?,?,?)";
        db.execSQL("INSERT"+add,new Object[]{EVENT+id,raw,now});
        db.execSQL("INSERT OR REPLACE"+add,new Object[]{SWITCH,mask==0?"0":"1",now});
        db.execSQL("INSERT OR REPLACE"+add,new Object[]{HEAD,id,now});
        State after=read(db);
        if(!id.equals(after.id)||mask!=after.mask||generation!=after.generation)
            throw new IllegalStateException("R24_CONSENT_NOT_COMMITTED");
        DeploymentR24.append(db,old,after,reviewed);
        return after;
    }

    public static boolean enabled(SQLiteDatabase db,Route route){
        try{return read(db).problem(route).isEmpty();}catch(RuntimeException unavailable){return false;}
    }
    public static String description(SQLiteDatabase db){
        if(RevocationR24.pending())return "关闭申请已生效，本进程已拦截新动作，等待数据库确认";
        State s=read(db);
        if(s.mask==0)return "授权关闭，影子训练与历史结算保留";
        List<String> names=new ArrayList<>();
        for(Route r:Route.values())if(s.enabled(r))names.add(r.name());
        return "已同意来源  "+String.join("、",names)+"  ·  第 "+s.generation+" 代\n本期仍须满足证书、冻结、时限与风险条件";
    }

    static State capture(SQLiteDatabase db){
        if(RevocationR24.pending())return new State(PENDING);
        try{return read(db);}catch(RuntimeException unavailable){return new State("USER_STATE_UNAVAILABLE");}
    }
    static String digest(String target,String bundle,String route,String candidate,String certificate,String roster,
                         long at,String id,long generation,String decision){
        return HashingSU1.fields(TABLE,target,bundle,route,candidate,certificate,roster,Long.toString(at),id,
                Long.toString(generation),decision);
    }
    static void freeze(SQLiteDatabase db,State before,String target,String bundle,String consumer,String candidate,
                       String certificate,String roster,long captured,long frozenAt){
        Route lane=route(candidate);
        if(!INVENTED.equals(consumer)||lane==null)return;
        if(!db.inTransaction())throw new IllegalStateException("R24_CONSENT_OUTSIDE_CHOICE");
        State current=capture(db);
        String reason=before.problem(lane);
        if(reason.isEmpty()&&(!current.problem(lane).isEmpty()||!before.id.equals(current.id)||
                before.generation!=current.generation||before.changed>=captured||captured>frozenAt))reason=CHANGED;
        String result=reason.isEmpty()?ALLOW:reason;
        db.execSQL("INSERT INTO "+TABLE+"("+COLUMNS+") VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{target,bundle,lane.name(),candidate,certificate,roster,frozenAt,before.id,before.generation,
                    result,digest(target,bundle,lane.name(),candidate,certificate,roster,frozenAt,before.id,before.generation,result)});
    }

    /** Re-read the immutable original beside the original choice. Historical
     * inspection uses its own event. It never authorizes another action. */
    static String original(SQLiteDatabase db,String target,String bundle,String candidate,String certificate,
                           long captured,boolean checkCurrent){
        Route route=route(candidate);
        if(route==null||db==null)return NO_SCOPE;
        if(checkCurrent&&RevocationR24.pending())return PENDING;
        try(Cursor c=db.rawQuery("SELECT a.roster_hash,a.frozen_at,a.grant_id,a.generation,a.decision,a.receipt,"+
                "s.state_value,s.updated_at FROM "+TABLE+" a JOIN "+UnifiedResearchChoiceR932.TABLE+" u"+
                " ON u.target_issue=a.target_issue AND u.bundle_hash=a.bundle_hash AND u.consumer='INVENTED_ALGORITHM'"+
                " AND u.candidate_id=a.candidate_id AND u.certificate_hash=a.certificate_hash"+
                " AND u.roster_hash=a.roster_hash AND u.frozen_at=a.frozen_at"+
                " LEFT JOIN app_state s ON s.state_key=?||a.grant_id WHERE a.target_issue=? AND a.bundle_hash=?"+
                " AND a.candidate_id=? AND a.certificate_hash=? AND a.lane=?",
                new String[]{EVENT,target,bundle,candidate,certificate,route.name()})){
            if(!c.moveToFirst())return "USER_SELECTION_MISSING";
            long at=c.getLong(1),generation=c.getLong(3);
            String id=c.getString(2),decision=c.getString(4);
            if(!digest(target,bundle,route.name(),candidate,certificate,c.getString(0),at,id,generation,decision)
                    .equals(c.getString(5)))return "USER_SELECTION_CHANGED";
            if(!ALLOW.equals(decision))return decision==null||decision.isEmpty()?NO_SCOPE:decision;
            var old=parse(id,c.getString(6));
            if(old.generation!=generation||!old.enabled(route)||old.changed!=c.getLong(7)||
                    old.changed>=captured||captured>at)return CHANGED;
            if(route==Route.R31_R27&&!SelectionReceiptR24.original(db,target,bundle,candidate,certificate,
                    c.getString(0),at,captured,checkCurrent))return "R27_ORIGINAL_HANDOFF_MISSING";
            if(checkCurrent){
                State live=read(db);
                String fail=live.problem(route);
                if(!fail.isEmpty())return fail;
                if(live.generation!=generation||!live.id.equals(id))return CHANGED;
            }
            return ZERO;
        }catch(RuntimeException unavailable){return "USER_SELECTION_UNAVAILABLE";}
    }

    static String problem(SQLiteDatabase db,CertifiedPredictionR974.Proof p){
        if(p==null)return NO_SCOPE;
        return original(db,p.target,p.bundle,p.candidate,p.certificate,p.capturedAt,true);
    }
    static void require(SQLiteDatabase db,CertifiedPredictionR974.Proof p){
        String reason=problem(db,p);
        if(!reason.isEmpty())throw new IllegalStateException("R974_EXACT_COMMIT_"+reason);
    }
}
