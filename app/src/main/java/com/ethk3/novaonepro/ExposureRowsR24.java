package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import java.util.*;
import static com.ethk3.novaonepro.DeploymentR24.require;

/** One sparse original-ledger join per interval. Absent rows do not shorten
 * the resolver's calendar. A conflict cannot erase a recorded exposure. */
final class ExposureRowsR24 {
    static final int PAGE=80;
    final SQLiteDatabase db;
    final DeploymentR24.Schedule schedule;
    final CancellationSignal cancel;
    final long lo,hi;
    final String from,to;
    final TreeMap<Long,Period> rows=new TreeMap<>();
    static final class Period {
        final String issue;
        final long ordinal;
        int trades,rawTickets,foreign,choices,frozen,observedBet,ownerBet,authorized,exact,f05,original,seal;
        boolean shadow,chosen,qualified,draw,submitted;
        int shadowHit=-1,hit=-1;
        String candidate="",certificate="",scope="",reason="",problem="",proof="",result="",feedback="",next="",rejection="";
        String ref="",natural="";
        long generation;
        double pnl;
        Period(String issue,long ordinal){this.issue=issue;this.ordinal=ordinal;}
        boolean exposed(){return rawTickets>0||observedBet>0||ownerBet>0||authorized>0;}
        boolean isolated(){return !problem.isEmpty();}
        void conflict(String why){if(problem.isEmpty())problem=why;}
        void bind(String receipt){ref=ref.isEmpty()?receipt:HashingSU1.fields(ref,receipt);}
    }

    ExposureRowsR24(SQLiteDatabase db,DeploymentR24.Schedule schedule,long from,long to,CancellationSignal cancel){
        this.db=db;this.schedule=schedule;this.cancel=cancel;
        lo=from;hi=to;
        this.from=TargetIssueResolver.fromSequenceOrdinalSU1(lo);
        this.to=TargetIssueResolver.fromSequenceOrdinalSU1(hi);
    }
    void checkpoint(){if(cancel!=null)cancel.throwIfCanceled();}
    Period period(Cursor c){
        String issue=c.getString(0);
        long ord=TargetIssueResolver.sequenceOrdinalSU1(issue);
        require(ord>=lo&&ord<=hi,"TARGET_RANGE");
        return rows.computeIfAbsent(ord,k->new Period(issue,k));
    }
    Cursor read(String select,String where,String column){
        return db.rawQuery("SELECT "+select+" WHERE "+column+" BETWEEN ? AND ? "+where+" ORDER BY "+column,
                new String[]{from,to},cancel);
    }
    Cursor read(String select){return read(select,"","target_issue");}
    void sources(){
        try(Cursor c=read("issue FROM draws","AND dirty=0","issue")){
            while(c.moveToNext()){Period r=period(c);if(r.draw)r.conflict("DUPLICATE_DRAW");r.draw=true;}
        }
        try(Cursor c=read("target_issue,action,stat_scope,source_type,is_realtime_real,contract_status FROM trades")){
            while(c.moveToNext()){
                Period r=period(c);r.trades++;
                boolean bet="BET".equals(AppConfig.normalizeDecision(c.getString(1)));
                boolean real="REAL_TRADE".equals(AppConfig.normalizeStatScope(c.getString(2)));
                boolean marked=c.getInt(4)==1||ControlledRealContractAuditR922.FORMAL_EXACT_STATUS.equals(c.getString(5));
                boolean live="REALTIME".equals(c.getString(3));
                if(marked||live&&(bet||real)){r.rawTickets++;if(!live||!bet||!real)r.conflict("CONTRADICTORY_TRADE_ROLE");}
                else r.foreign++;
            }
        }
        try(Cursor c=read("target_issue,decision_action,pre_draw_frozen,record_hash,settled,hit_label,reject_code,game_code "+
                "FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION)){
            while(c.moveToNext()){
                if(!DeploymentR24.GAME.equals(c.getString(7)))continue;
                Period r=period(c);String action=c.getString(1);
                if("BET".equals(action))r.observedBet++;
                if(c.getInt(2)!=1){r.foreign++;continue;}
                if(++r.frozen>1)r.conflict("DUPLICATE_FREEZE");
                String hash=c.getString(3);
                if(hash==null||!hash.matches("[a-f0-9]{64}")){r.conflict("FREEZE_RECORD_MISSING");continue;}
                r.bind(hash);
                r.rejection=c.getString(6)==null?"":c.getString(6);
                if("SHADOW".equals(action)){
                    r.shadow=true;
                    if(c.getInt(4)==1&&!c.isNull(5)&&(c.getInt(5)==0||c.getInt(5)==1))r.shadowHit=c.getInt(5);
                }
            }
        }
        try(Cursor c=read("target_issue,game_code FROM "+V51Repository.SELECTED,"AND decision_action='BET'","target_issue")){
            while(c.moveToNext())if(DeploymentR24.GAME.equals(c.getString(1)))period(c).ownerBet++;
        }
        try(Cursor c=read("target_issue,game_code FROM "+V51Repository.AUTH,"AND authorization_hash GLOB 'V51AUTH|*|BET|*'","target_issue")){
            while(c.moveToNext())if(DeploymentR24.GAME.equals(c.getString(1)))period(c).authorized++;
        }
        for(String table:new String[]{AuditRetentionR24.R974,AuditRetentionR24.F05,ExactOriginR24.TABLE,ExposureResultR24.TABLE}){
            try(Cursor c=read("target_issue FROM "+table)){
                while(c.moveToNext()){
                    Period r=period(c);
                    if(AuditRetentionR24.R974.equals(table))r.exact++;else if(AuditRetentionR24.F05.equals(table))r.f05++;
                    else if(ExactOriginR24.TABLE.equals(table))r.original++;else r.seal++;
                }
            }
        }
    }

    void nominations(){
        try(Cursor c=read("u.target_issue,u.bundle_hash,u.consumer,u.candidate_id,u.certificate_hash,u.roster_hash,u.frozen_at,"+
                "k.lane,k.grant_id,k.generation,k.decision,k.receipt FROM "+UnifiedResearchChoiceR932.TABLE+
                " u LEFT JOIN "+RealConsentR24.TABLE+" k ON k.target_issue=u.target_issue AND k.bundle_hash=u.bundle_hash"+
                " AND k.candidate_id=u.candidate_id AND k.certificate_hash=u.certificate_hash AND k.roster_hash=u.roster_hash"+
                " AND k.frozen_at=u.frozen_at","","u.target_issue")){
            while(c.moveToNext()){
                Period r=period(c);
                if(++r.choices>1)r.conflict("DUPLICATE_CHOICE");
                if(!RealConsentR24.INVENTED.equals(c.getString(2))||c.isNull(3)||c.getString(3).isEmpty()){
                    r.reason="NO_SELECTION";continue;
                }
                r.chosen=true;r.candidate=c.getString(3);r.certificate=c.getString(4);
                var lane=RealConsentR24.route(r.candidate);
                var grant=schedule.active(r.ordinal);
                if(grant==null){r.reason="NOT_DEPLOYED";continue;}
                if(lane==null||r.certificate==null||r.certificate.isEmpty()){r.reason="UNKNOWN_PROTOCOL";continue;}
                if(c.isNull(7)||c.isNull(11)){r.conflict("CHOICE_CONSENT_MISSING");continue;}
                String receipt=RealConsentR24.digest(r.issue,c.getString(1),lane.name(),r.candidate,r.certificate,
                        c.getString(5),c.getLong(6),c.getString(8),c.getLong(9),c.getString(10));
                if(!lane.name().equals(c.getString(7))||!receipt.equals(c.getString(11))){
                    r.conflict("CHOICE_CONSENT_MISMATCH");continue;
                }
                r.bind(receipt);r.generation=c.getLong(9);r.scope=c.getString(8);
                r.reason=c.getString(10);
                if(!RealConsentR24.ALLOW.equals(r.reason))continue;
                if(!grant.id.equals(r.scope)||grant.generation!=r.generation||c.getLong(6)<=grant.at||(grant.mask&lane.bit)==0){
                    r.conflict("DEPLOYMENT_GENERATION_MISMATCH");continue;
                }
                r.qualified=true;
            }
        }
    }
    void process(){
        TreeSet<String> targets=new TreeSet<>();
        for(Period r:rows.values()){
            if(!r.exposed()){
                if(r.exact+r.f05+r.original+r.seal>0)r.conflict("ORPHAN_RECEIPT");
                continue;
            }
            if(r.trades>1||r.authorized>1||r.rawTickets>1||r.observedBet>1||r.ownerBet>1||
                    r.exact>1||r.f05>1||r.original>1||r.seal>1)r.conflict("DUPLICATE_TRADE_OR_OWNER");
            else if(r.rawTickets!=1)r.conflict("ORPHAN_BET");
            else if(r.authorized!=1||r.observedBet!=1||r.ownerBet!=1||r.frozen!=1||r.shadow)r.conflict("ORPHAN_TRADE");
            else if(r.exact!=1||r.f05!=1||r.original!=1)r.conflict("MISSING_ORIGINAL");
            else if(schedule.active(r.ordinal)==null)r.conflict("TRADE_OUTSIDE_DEPLOYMENT");
            else if(!r.qualified)r.conflict("UNQUALIFIED_CHOICE");
            if(!r.isolated())targets.add(r.issue);
        }
        while(!targets.isEmpty()){
            checkpoint();
            Set<String> page=new LinkedHashSet<>();
            while(!targets.isEmpty()&&page.size()<PAGE)page.add(targets.pollFirst());
            var results=FormulaAccountsR24.originalResults(db,page);
            for(String target:page){
                checkpoint();
                Period r=rows.get(TargetIssueResolver.sequenceOrdinalSU1(target));
                validate(r,results.get(target));
            }
        }
    }

    void validate(Period r,Map<String,Object> entry){
        var v=TradeHistoryR24.read(db,r.issue);
        if(!v.exact()){r.conflict(v.reason);return;}
        FrozenTradeR24 t=v.origin;
        if(!r.candidate.equals(t.candidate)||!r.certificate.equals(t.certificate)||
                !r.scope.equals(t.grant)||r.generation!=t.generation){
            r.conflict("ORIGINAL_CHOICE_CHANGED");return;
        }
        if(t.route==RealConsentR24.Route.R958){
            try{ModernOriginR24.fullRank(t);}
            catch(IllegalArgumentException|IllegalStateException bad){r.conflict("RECIPE_RANK");return;}
        }
        if(entry==null||!t.proof.equals(entry.get("predictionProof"))||!t.candidate.equals(entry.get("policy"))||
                !t.authorization.equals(entry.get("authorizationHash"))||!t.model.equals(entry.get("modelHash"))){
            r.conflict("DRAW_OR_TERMINAL_MISMATCH");return;
        }
        r.proof=t.proof;r.bind(t.proof);
        if("BET_AWAITING_SETTLEMENT".equals(entry.get("state"))){
            if(r.seal!=0){r.conflict("PENDING_WITH_SETTLEMENT");return;}
            r.submitted=true;return;
        }
        if(!"SETTLED_EXACT".equals(entry.get("state"))||r.seal!=1){r.conflict("UNVERIFIED_SETTLEMENT");return;}
        try(Cursor c=db.rawQuery("SELECT "+ExposureResultR24.COLUMNS+" FROM "+ExposureResultR24.TABLE+" WHERE target_issue=?",
                new String[]{r.issue},cancel)){
            if(!c.moveToFirst()){r.conflict("MISSING_COMPACT_RESULT");return;}
            var k=new ExposureResultR24(c);
            if(!k.valid()||k.id!=t.trade||!k.proof.equals(t.proof)||!k.version.equals(t.version)||
                    !k.candidate.equals(t.candidate)||!k.model.equals(t.model)||!k.grant.equals(t.grant)||
                    k.generation!=t.generation||!k.authorization.equals(HashingSU1.text(t.authorization))||
                    !k.certificate.equals(t.certificate)||k.committed!=t.committed||k.position!=t.position||
                    k.a!=t.n1||k.b!=t.n2||k.c!=t.n3||k.hit!=((Number)entry.get("hit")).intValue()||
                    k.actual!=((Number)entry.get("actualNumber")).intValue()||k.settled!=((Number)entry.get("tradeSettledWallMs")).longValue()||
                    Double.compare(k.pnl,((Number)entry.get("pnl")).doubleValue())!=0||c.moveToNext()){
                r.conflict("SETTLEMENT_REBOUND");return;
            }
            r.result=k.seal;r.bind(k.seal);
            r.submitted=true;r.hit=k.hit;r.pnl=k.pnl;
            ExposureFeedbackR24.follow(db,r,t,k,(String)entry.get("settlementHash"));
        }
    }
    Collection<Period> collect(){
        checkpoint();sources();checkpoint();NaturalDeploymentR24.observe(this);checkpoint();nominations();checkpoint();process();
        return rows.values();
    }

    // Compact fields only. Full proof material stays in the CP12 archives.
    static List<Object> fields(Period r){
        return Arrays.asList(r.issue,r.trades,r.rawTickets,r.foreign,r.choices,r.frozen,r.observedBet,r.ownerBet,
                r.authorized,r.exact,r.f05,r.original,r.seal,r.shadow,r.chosen,r.qualified,r.draw,r.submitted,
                r.shadowHit,r.hit,r.candidate,r.certificate,r.scope,r.reason,r.problem,r.proof,r.result,r.feedback,
                r.next,r.rejection,r.ref,r.generation,Double.toHexString(r.pnl),r.natural);
    }
    static Period reopen(List<?> x){
        require(x.size()==34,"SEGMENT_ROW");
        String issue=(String)x.get(0);
        Period r=new Period(issue,TargetIssueResolver.sequenceOrdinalSU1(issue));
        r.trades=i(x,1);r.rawTickets=i(x,2);r.foreign=i(x,3);r.choices=i(x,4);r.frozen=i(x,5);
        r.observedBet=i(x,6);r.ownerBet=i(x,7);r.authorized=i(x,8);r.exact=i(x,9);r.f05=i(x,10);r.original=i(x,11);
        r.seal=i(x,12);r.shadow=(boolean)x.get(13);r.chosen=(boolean)x.get(14);r.qualified=(boolean)x.get(15);
        r.draw=(boolean)x.get(16);r.submitted=(boolean)x.get(17);r.shadowHit=i(x,18);r.hit=i(x,19);
        r.candidate=(String)x.get(20);r.certificate=(String)x.get(21);r.scope=(String)x.get(22);r.reason=(String)x.get(23);
        r.problem=(String)x.get(24);r.proof=(String)x.get(25);r.result=(String)x.get(26);r.feedback=(String)x.get(27);
        r.next=(String)x.get(28);r.rejection=(String)x.get(29);r.ref=(String)x.get(30);
        r.generation=((Number)x.get(31)).longValue();r.pnl=Double.parseDouble((String)x.get(32));r.natural=(String)x.get(33);
        require(r.hit<=1&&r.hit>=-1&&r.shadowHit<=1&&r.shadowHit>=-1&&Double.isFinite(r.pnl)&&
                !r.isolated()&&r.exposed()==r.submitted&&(!r.submitted||r.hit>=0&&r.seal==1),"INVALID_SEALED_ROW");
        return r;
    }
    private static int i(List<?> row,int n){return Math.toIntExact(((Number)row.get(n)).longValue());}
}
