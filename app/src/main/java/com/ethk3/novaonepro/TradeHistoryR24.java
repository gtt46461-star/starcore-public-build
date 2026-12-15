package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import static com.ethk3.novaonepro.FrozenTradeR24.*;

/** One target, one original. Check the entire target before applying any role
 * predicate. Historical verification never consults current bet eligibility. */
final class TradeHistoryR24 {
    enum State { ABSENT, OTHER, LEGACY, UNKNOWN, INVALID, EXACT }
    static final class Verdict {
        final State state;
        final String reason,later;
        final FrozenTradeR24 origin;
        Verdict(State s,String reason){this(s,reason,"",null);}
        Verdict(State s,String reason,String later,FrozenTradeR24 origin){
            this.state=s;this.reason=reason;this.later=later;this.origin=origin;
        }
        boolean exact(){return state==State.EXACT&&origin!=null;}
    }
    static final class Source {
        final SQLiteDatabase db;
        final ReportReadContextCP4 snapshot;
        final long now;
        Source(SQLiteDatabase db){this.db=db;now=System.currentTimeMillis();snapshot=null;}
        Source(ReportReadContextCP4 report){snapshot=report;db=report.snapshotReadOnly();now=report.nowMs();}
        Cursor query(String sql,String...args){
            return snapshot==null?db.rawQuery(sql,args):snapshot.select(sql,args);
        }
        boolean table(String name){
            try(Cursor c=query("SELECT 1 FROM main.sqlite_master WHERE type='table' AND name=?",name)){
                return c.moveToFirst();
            }
        }
        long time(String sql,String id){
            try(Cursor c=query(sql,id)){return c.moveToFirst()?c.getLong(0):0L;}
        }
        boolean present(String sql,String...args){try(Cursor c=query(sql,args)){return c.moveToFirst();}}
    }
    static final String TARGET="SELECT _id,action,stat_scope,contract_status,is_realtime_real FROM "+
            DbHelper.TABLE_TRADES+" WHERE target_issue=? LIMIT 2";
    static final String ORIGINAL_OWNER="SELECT t._id,t.k3_mask,t.base_issue,t.candidate_hash,t.authorized_at,t.calibrated_p,"+
            "t.lane_candidate,t.v46_lane,t.pre_draw_reason_fingerprint,t.v46_final_contract_hash,t.contract_decision_id,"+
            "t.final_p,t.source_type,t.is_realtime_real,t.contract_valid,t.authorization_valid,t.authorized_mode,t.contract_status,"+
            "t.action,t.stat_scope,t.authorization_id,t.position,t.n1,t.n2,t.n3,t.authorization_probability,t.created_at,"+
            "t.snapshot_max_issue,t.trained_until_issue,t.raw_p FROM "+DbHelper.TABLE_TRADES+" t WHERE t.target_issue=? LIMIT 2";
    static boolean owner(Cursor c,long id,String base,String compiled,String definition,String decision,String raw,int pos,
                         int a,int b,int d,double probability,double originalP,long selectedAt){
        if(!c.moveToFirst()||c.getLong(0)!=id||id<=0||c.getInt(1)!=AppConfig.buildK3Mask(a,b,d)||
                !base.equals(c.getString(2))||!compiled.equals(c.getString(3))||
                V51AuthorizationCore.authorizationTime(raw)!=c.getLong(4)||Double.compare(c.getDouble(5),probability)!=0||
                !"CONTROLLED_PROBE".equals(c.getString(6))||!"CONTROLLED_PROBE".equals(c.getString(7))||
                !definition.equals(c.getString(8))||!definition.equals(c.getString(9))||!decision.equals(c.getString(10))||
                Double.compare(c.getDouble(11),probability)!=0||!"REALTIME".equals(c.getString(12))||c.getInt(13)!=1||
                c.getInt(14)!=1||c.getInt(15)!=1||!"BET".equals(c.getString(16))||
                !ControlledRealContractAuditR922.FORMAL_EXACT_STATUS.equals(c.getString(17))||
                !"BET".equals(c.getString(18))||!"REAL_TRADE".equals(c.getString(19))||!raw.equals(c.getString(20))||
                pos!=c.getInt(21)||a!=c.getInt(22)||b!=c.getInt(23)||d!=c.getInt(24)||
                Double.compare(c.getDouble(25),probability)!=0||selectedAt!=c.getLong(26)||
                !base.equals(c.getString(27))||!base.equals(c.getString(28))||
                (c.getType(29)!=Cursor.FIELD_TYPE_FLOAT&&c.getType(29)!=Cursor.FIELD_TYPE_INTEGER)||
                !Double.isFinite(originalP)||originalP<0||originalP>1||c.getDouble(29)!=originalP)return false;
        return !c.moveToNext();
    }
    static boolean any(SQLiteDatabase db,String target){
        try(Cursor c=db.rawQuery("SELECT _id FROM "+DbHelper.TABLE_TRADES+" WHERE target_issue=? LIMIT 1",new String[]{target})){
            return c.moveToFirst();
        }
    }
    private static Verdict invalid(String reason){return new Verdict(State.INVALID,reason);}
    private static Verdict unknown(String reason){return new Verdict(State.UNKNOWN,reason);}
    static Verdict read(SQLiteDatabase db,String target){return read(new Source(db),target);}
    static Verdict read(Source s,String target){
        if(!TargetIssueResolver.isValid(target))return invalid("TARGET_INVALID");
        try{
            long id;
            String action,scope,status;
            boolean real;
            try(Cursor c=s.query(TARGET,target)){
                if(!c.moveToFirst())return new Verdict(State.ABSENT,"NO_TRADE");
                id=c.getLong(0);action=c.getString(1);scope=c.getString(2);status=c.getString(3);real=c.getInt(4)==1;
                if(c.moveToNext())return invalid("MULTIPLE_TARGET_ROWS");
            }
            boolean bet="BET".equals(AppConfig.normalizeDecision(action)),formal="REAL_TRADE".equals(AppConfig.normalizeStatScope(scope));
            if(bet!=formal||real&&!bet)return invalid("CONTRADICTORY_TRADE_ROLE");
            if(!bet){
                if(ControlledRealContractAuditR922.FORMAL_EXACT_STATUS.equals(status))return invalid("EXACT_ROLE_MISSING");
                return new Verdict(State.OTHER,"OTHER_SCOPE");
            }
            boolean modern=ControlledRealContractAuditR922.FORMAL_EXACT_STATUS.equals(status);
            if(!modern){
                if(s.table(ExactOriginR24.TABLE)&&s.present("SELECT 1 FROM "+ExactOriginR24.TABLE+" WHERE target_issue=?",target))
                    return invalid("ORIGINAL_CONTRACT_CHANGED");
                return new Verdict(State.LEGACY,"HISTORICAL_CONTRACT_ONLY");
            }
            if(!"BET".equals(action)||!"REAL_TRADE".equals(scope)||!real)return invalid("MODERN_ROLE_ALIAS");
            if(!s.table(ExactOriginR24.TABLE)||!s.table(CertificateOriginR24.TABLE))return unknown("NO_VERSION_BOOK");
            if(!s.table("r974_exact_real_receipt")||!s.table("research_exact_probability_f05"))return unknown("MISSING_EXACT_BOOK");
            // Historical authority starts from the joined owner, not an isolated hash.
            try(Cursor joined=s.query(V51OwnerReceiptR24.READ,V51Repository.GAME_CODE,target)){
                if(!joined.moveToFirst()||id!=joined.getLong(0))return invalid("EXACT_OWNER_JOIN");
                if(RealConsentR24.route(joined.getString(1))==null)return unknown("UNKNOWN_PROTOCOL");
                try(Cursor x=s.query("SELECT "+ExactOriginR24.COLUMNS+" FROM "+ExactOriginR24.TABLE+" WHERE target_issue=?",target)){
                    if(!x.moveToFirst())return unknown("MISSING_TRANSACTION_ORIGINAL");
                    if(x.getLong(1)!=id)return invalid("TRADE_ID");
                    Map<String,Object> body=OriginBodyR24.read(x.getString(9),x.getString(10),x.getInt(11),x.getBlob(12));
                    Map<String,Object> asset;
                    try(Cursor v=s.query("SELECT "+CertificateOriginR24.COLUMNS+" FROM "+CertificateOriginR24.TABLE+
                            " WHERE version_id=?",x.getString(2))){
                        if(!v.moveToFirst())return unknown("MISSING_ISSUER_ORIGINAL");
                        asset=CertificateOriginR24.decode(v);check(!v.moveToNext(),"DUPLICATE_ISSUER");
                    }
                    FrozenTradeR24 t=new FrozenTradeR24(body,asset,id,x.getString(6),x.getLong(8));
                    t.checkScope();
                    verify(s,t,joined,x,target);
                    String later=later(s,t);
                    if(later.startsWith("REVOCATION_UNKNOWN"))return unknown("MISSING_REVOCATION_BOOK");
                    return new Verdict(State.EXACT,"AT_TRADE_VALID",later,t);
                }
            }
        }catch(ReportReadContextCP4.ReportReadFailureCP4 deadline){throw deadline;}
        catch(ResearchWorkBudgetR927.Yield pause){throw pause;}
        catch(android.database.sqlite.SQLiteException failure){
            String reason=String.valueOf(failure.getMessage());
            if(reason.contains("no such table")||reason.contains("no such column"))return unknown("MISSING_HISTORICAL_SCHEMA");
            throw failure;
        }catch(IllegalArgumentException|IllegalStateException|ArithmeticException|ClassCastException|IndexOutOfBoundsException|NullPointerException invalid){
            String key=invalid.getMessage();
            return invalid(key!=null&&key.matches("[A-Z0-9_]{1,90}")?key:"MALFORMED_ORIGINAL");
        }
    }

    private static void verify(Source s,FrozenTradeR24 t,Cursor c,Cursor x,String target){
        String raw=HashingSU1.text(t.authorization);
        String seal=ExactOriginR24.seal(t.target,t.trade,t.version,t.grant,t.generation,t.proof,t.record,raw,t.committed,x.getString(9));
        check(target.equals(t.target)&&t.version.equals(x.getString(2))&&t.grant.equals(x.getString(3))
                &&t.generation==x.getLong(4)&&t.proof.equals(x.getString(5))&&raw.equals(x.getString(7))
                &&seal.equals(x.getString(13))&&!x.moveToNext(),"TRANSACTION_BINDING");
        String decision=text(t.fields,"decision"),contract=text(t.fields,"contract"),compiled=text(t.fields,"compiled");
        if(t.fields.containsKey("canonicalAuth")){
            check(V51OwnerReceiptR24.CODEC.equals(t.fields.get("canonicalAuth")),"CANONICAL_AUTH_ENCODING");
            try(Cursor o=s.query("SELECT action_space_hash,snapshot_hash FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+
                    " WHERE target_issue=? AND record_hash=?",target,t.record)){
                check(o.moveToFirst()&&t.record.equals(CanonicalObservationWriterR36.digestR24(target,t.base,t.history,
                        o.getString(0),o.getString(1),t.action,t.authorization,true))&&!o.moveToNext(),"CANONICAL_AUTH_HASH");
            }
        }
        long submitted=c.getLong(21);
        check(t.candidate.equals(c.getString(1))&&t.model.equals(c.getString(2))&&t.certificate.equals(c.getString(3))
                &&t.proof.equals(c.getString(4))&&V51ChecksumEngine.sha256(t.recipe).equals(c.getString(5))
                &&t.action.equals(c.getString(6))&&t.authorization.equals(c.getString(7))&&t.committed==c.getLong(8)
                &&t.position==c.getInt(9)&&t.n1==c.getInt(10)&&t.n2==c.getInt(11)&&t.n3==c.getInt(12)
                &&Double.compare(t.probability,c.getDouble(13))==0&&decision.equals(c.getString(14))&&contract.equals(c.getString(15))
                &&text(t.fields,"artifact").equals(c.getString(16))&&t.calibration.equals(c.getString(17))&&t.selector.equals(c.getString(18))
                &&t.scope.equals(c.getString(19))&&t.captured==c.getLong(20)&&t.authorized<=submitted&&submitted<=t.committed
                &&t.record.equals(c.getString(22))&&t.history.equals(c.getString(23))&&t.base.equals(c.getString(24))
                &&!c.moveToNext(),"EXACT_RECEIPT_FIELDS");
        try(Cursor trade=s.query(ORIGINAL_OWNER,target)){
            check(owner(trade,t.trade,t.base,compiled,contract,decision,t.authorization,t.position,t.n1,t.n2,t.n3,t.probability,value(t.fields,"raw"),submitted),
                    "ORIGINAL_TRADE_FIELDS");
        }
        try(Cursor event=s.query(ExactOriginR24.CONSENT,RealConsentR24.EVENT,target)){
            check(event.moveToFirst()&&t.consent.equals(OriginBodyR24.row(event))&&!event.moveToNext(),"USER_EVENT_REBOUND");
        }
        check(RealConsentR24.original(s.db,target,t.bundle,t.candidate,t.certificate,t.captured,false).isEmpty(),"ORIGINAL_PERMISSION");
        switch(t.route){
            case SU2:LeagueOriginR24.verify(t);break;
            case SU1:
                StrategyOriginR24.verify(t);
                try(Cursor b=s.query("SELECT b.strategy_id,b.certificate_id,b.prediction_id,b.adapter_contract_hash,"+
                        "b.original_owner_receipt_hash,x.trade_id,x.encoding,x.proof_hash,x.receipt_digest,k.seal "+
                        "FROM su1_mainline_binding b JOIN su1_owner_encoding_r24 x ON x.target_issue=b.target_issue "+
                        "JOIN su1_preflight_r24 k ON k.target_issue=x.target_issue AND k.prediction_id=b.prediction_id AND k.certificate_id=b.certificate_id "+
                        "WHERE b.target_issue=?",target)){
                    Map<String,Object> pre=child(t.facts,"preflight");
                    check(b.moveToFirst()&&t.candidate.equals(CertificateSU1.PREFIX+b.getString(0))&&t.certificate.equals(b.getString(1))
                            &&text(pre,"prediction_id").equals(b.getString(2))&&MainlineAdapterSU1.CONTRACT.equals(b.getString(3))
                            &&raw.equals(b.getString(4))&&t.trade==b.getLong(5)&&V51OwnerReceiptR24.CODEC.equals(b.getString(6))
                            &&t.proof.equals(b.getString(7))&&raw.equals(b.getString(8))&&text(pre,"seal").equals(b.getString(9))
                            &&!b.moveToNext(),"SU1_OWNER_BINDING");
                }
                break;
            case R31_R27:
                RegisteredOriginR24.verify(t);
                try(Cursor first=s.query("SELECT * FROM "+SelectionReceiptR24.TABLE+" WHERE target_issue=?",target)){
                    check(first.moveToFirst()&&child(t.facts,"opening").equals(OriginBodyR24.row(first))&&!first.moveToNext(),
                            "R27_ORIGINAL_HANDOFF");
                }
                break;
            case R958:ModernOriginR24.verify(t);break;
            default:throw new IllegalArgumentException("UNKNOWN_PROTOCOL");
        }
    }
    /** Later events annotate an original. An event already in force before its
     * commit is a different finding. No eligibility code is called here. */
    static String later(Source s,FrozenTradeR24 t){
        List<String> changes=new ArrayList<>();
        String table,key,id=t.certificate;
        switch(t.route){
            case SU1:table="su1_certificate_revocation";key="certificate_id";break;
            case SU2:table="r26_certificate_revocation";key="certificate_id";break;
            case R31_R27:table="r31_mainline_revocation";key="choice_id";id=text(child(t.facts,"choice"),"choice_id");break;
            case R958:table=ResearchPlatformStoreR929.TABLE_REVOCATION;key="certificate_hash";break;
            default:return "UNKNOWN_PROTOCOL";
        }
        if(s.table(table)){
            long at=s.time("SELECT min(CASE WHEN typeof(revoked_at)='integer' AND revoked_at>0 THEN revoked_at ELSE -1 END) FROM "+table+" WHERE "+key+"=?",id);
            check(at>=0,"INVALID_REVOCATION_TIME");
            if(at>0){
                check(at>t.committed,"REVOKED_BEFORE_COMMIT");
                if(at<=s.now)changes.add("REVOKED_LATER");
            }
        }else changes.add("REVOCATION_UNKNOWN");
        if(t.expires>0&&t.expires<=s.now)changes.add("EXPIRED_LATER");
        if(s.present("SELECT 1 FROM "+CertificateOriginR24.TABLE+" WHERE protocol=? AND candidate_id=? AND issued_at>? AND issued_at<=? LIMIT 1",
                t.route.name(),t.candidate,Long.toString(t.issued),Long.toString(s.now)))changes.add("REISSUED_LATER");
        if(s.present("SELECT 1 FROM app_state WHERE state_key=? AND state_value<>? AND updated_at>?",
                RealConsentR24.HEAD,t.grant,Long.toString(t.committed)))changes.add("CONSENT_CHANGED_LATER");
        return String.join("|",changes);
    }
    private TradeHistoryR24(){}
}
