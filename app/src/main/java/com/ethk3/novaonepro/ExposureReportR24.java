package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.util.*;
import static com.ethk3.novaonepro.DeploymentR24.*;

/** One read model for the home ledger, per-formula statistics and the two report
 * readers. A confirmed account may include an open target. Q02 ends at the last
 * due target even when no draw was fetched. */
public final class ExposureReportR24 {
    public static final String VERSION="R24_EXACT_LEDGER_2",KEY="deploymentExposureR24";
    static final String ACTIVE="MEASURED", CONFLICT="DATA_CONFLICT", EMPTY="NO_DUE_TARGETS", FAILURE="READ_FAILED";
    static final int HOT=5000;
    final ExposureTotalsR24 account=new ExposureTotalsR24(),due=new ExposureTotalsR24();
    private final ExposureRiskR35 risk=new ExposureRiskR35();
    final ArrayList<Map<String,Object>> segments=new ArrayList<>();
    final Map<String,Object> formal=new LinkedHashMap<>();
    private final LinkedHashMap<String,String> verified=new LinkedHashMap<>();
    boolean bound(String target,String identity){
        return identity!=null&&identity.equals(verified.get(target));
    }
    final TreeMap<String,Long> assigned=new TreeMap<>();
    final TreeMap<String,Long> selected=new TreeMap<>();
    long through,now,first,periods,paused,allDue;
    String state,reason="",origin="",readerDigest="",source="",firstRecent="",cold="";
    String from="",to="";
    private ExposureReportR24(long at){now=at;}
    static boolean exists(SQLiteDatabase db,String sql,String...args){
        try(Cursor c=db.rawQuery(sql,args)){return c.moveToFirst();}
    }
    static String recent(SQLiteDatabase db,CancellationSignal cancel){
        try(Cursor c=db.rawQuery("SELECT min(issue) FROM (SELECT issue FROM draws WHERE dirty=0 AND issue<>'' "+
                "ORDER BY issue DESC LIMIT "+AppConfig.FREQ_WINDOW_SHORT+")",null,cancel)){
            return c.moveToFirst()&&!c.isNull(0)?c.getString(0):"";
        }
    }
    static boolean priorBet(SQLiteDatabase db,String limit){
        return exists(db,"SELECT 1 FROM "+AuditRetentionR24.R974+" WHERE target_issue<? LIMIT 1",limit)
                ||exists(db,"SELECT 1 FROM "+ExposureResultR24.TABLE+" WHERE target_issue<? LIMIT 1",limit)
                ||exists(db,"SELECT 1 FROM trades WHERE target_issue<? AND (is_realtime_real=1 OR "+
                        "(source_type='REALTIME' AND (action IN('BET','TRADE') OR stat_scope IN('REAL_TRADE','REAL')))) LIMIT 1",limit)
                ||exists(db,"SELECT 1 FROM "+V51Repository.SELECTED+
                        " WHERE game_code=? AND target_issue<? AND decision_action='BET' LIMIT 1",GAME,limit);
    }
    static DeploymentR24.Schedule schedule(SQLiteDatabase db,long at,CancellationSignal cancel){
        Clock source=null;
        try{source=clock(db,at);}
        catch(IllegalArgumentException unavailable){
            if(!"SOURCE_CLOCK_MISSING".equals(unavailable.getMessage()))throw unavailable;
        }
        return DeploymentR24.read(db,source,at,cancel);
    }
    /** Optional A29 consumer sees both sealed segments and the hot tail
     * only after the original per-period, user-scope and payment checks. */
    private java.util.function.Consumer<ExposureRowsR24.Period> originalActions;
    static ExposureReportR24 read(SQLiteDatabase db,long at,CancellationSignal cancel){
        return read(db,at,cancel,null);
    }
    static ExposureReportR24 read(SQLiteDatabase db,long at,CancellationSignal cancel,
            java.util.function.Consumer<ExposureRowsR24.Period> originals){
        if(cancel!=null)cancel.throwIfCanceled();
        long revision=FormalCalendarR24.scalar(db,"PRAGMA data_version");
        var report=new ExposureReportR24(at);
        report.originalActions=originals;
        if(!AuditRetentionR24.installed(db))return report.missing(UNKNOWN,"BOOKS_NOT_INSTALLED");
        var schedule=schedule(db,at,cancel);
        if(schedule.first==0){
            boolean previous=priorBet(db,"~");
            if(!previous&&schedule.events.isEmpty()&&exists(db,"SELECT 1 FROM app_state WHERE state_key=? AND state_value='1'",RealConsentR24.SWITCH))
                previous=true;
            return report.missing(previous?UNKNOWN:NONE,previous?"LEGACY_START_MISSING":"NO_EXPLICIT_ACTIVATION");
        }
        report.firstRecent=recent(db,cancel);
        report.setup(schedule);
        if(priorBet(db,report.from))return report.missing(UNKNOWN,"FORMAL_BEFORE_FIRST_SCOPE");
        long hi=schedule.through+1;
        require(!exists(db,"SELECT 1 FROM "+AuditRetentionR24.R974+" WHERE target_issue>? LIMIT 1",
                TargetIssueResolver.fromSequenceOrdinalSU1(hi)),"BEYOND_SOURCE_CLOCK");
        long lo=schedule.first;
        if(hi-lo>=HOT||exists(db,"SELECT 1 FROM "+ExposureSegmentsR24.TABLE+" LIMIT 1")||
                exists(db,"SELECT 1 FROM app_state WHERE state_key=?",ExposureSegmentsR24.HEAD)){
            lo=ExposureSegmentsR24.restore(db,schedule,report,hi,cancel);
            require(hi-lo<HOT,"SEALED_INTERVAL_UNAVAILABLE");
        }
        if(lo<=hi){
            var reader=new ExposureRowsR24(db,schedule,lo,hi,cancel);
            for(var row:reader.collect())report.accept(row,schedule);
        }
        if(revision!=FormalCalendarR24.scalar(db,"PRAGMA data_version"))throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        report.finish(schedule);return report;
    }

    void setup(Schedule s){
        through=s.through;first=s.first;periods=s.periods;paused=s.paused;allDue=s.allDue();
        from=TargetIssueResolver.fromSequenceOrdinalSU1(first);to=TargetIssueResolver.fromSequenceOrdinalSU1(through);
        origin=s.digest;
        for(Change event:s.events){
            if(source.isEmpty()&&event.mask!=0)source=event.build;
            if(event.mask==0)continue;
            long n=s.applicable(event);
            assigned.merge(event.candidate,n,Long::sum);
        }
    }
    void accept(ExposureRowsR24.Period row,Schedule s){
        var event=s.active(row.ordinal);
        boolean inside=event!=null;
        account.add(row,inside,!firstRecent.isEmpty()&&row.issue.compareTo(firstRecent)>=0);
        if(inside&&ExposureTotalsR24.verified(row)){
            if(originalActions!=null)originalActions.accept(row);
            verified.put(row.issue,row.proof);
            if(verified.size()>HOT)verified.remove(verified.keySet().iterator().next());
        }
        if(row.ordinal>through)return;
        due.add(row,inside,false);
        if(inside&&ExposureTotalsR24.verified(row))risk.accept(row);
        if(inside&&row.chosen){
            for(int i=(int)event.generation-1;i>=0;i--){
                Change x=s.events.get(i);
                if(x.mask==0)break;
                if(RealConsentR24.route(row.candidate)!=null&&RealConsentR24.route(row.candidate).name().equals(x.route)){
                    if(x.candidate.equals(row.candidate))selected.merge(x.id,1L,Long::sum);
                    break;
                }
            }
        }
    }
    void finish(Schedule s){
        account.check();due.check();
        require(allDue==periods+paused&&due.choices<=periods&&due.frozen<=periods&&due.opened<=periods&&
                due.qualified<=periods&&due.submitted<=periods,"CALENDAR_BOUNDS");
        for(int i=0;i<s.events.size();i++){
            var event=s.events.get(i);
            var x=event.summary();
            long close=i+1<s.events.size()?s.events.get(i+1).first:through+1;
            long n=event.first==0?0:Math.max(0,Math.min(through+1,close)-event.first);
            x.put("dueInSegment",n);
            x.put("endsBefore",i+1<s.events.size()&&close>0?TargetIssueResolver.fromSequenceOrdinalSU1(close):null);
            if(event.mask!=0){
                long applicable=s.applicable(event),picked=selected.getOrDefault(event.id,0L);
                require(picked<=applicable,"ASSIGNMENT_DRIFT");
                x.put("predeclaredPeriods",applicable);x.put("selectedPeriods",picked);
                x.put("selectionRate",ExposureTotalsR24.rate(picked,applicable));
            }
            segments.add(x);
        }
        state=account.quarantined!=0?CONFLICT:periods==0?EMPTY:ACTIVE;
        if(CONFLICT.equals(state))reason="FORMAL_LEDGER_CONFLICT";
        if(EMPTY.equals(state))reason="NO_COMPLETED_DEPLOYMENT_PERIOD";
        project();
    }

    ExposureReportR24 missing(String state,String why){
        this.state=state;reason=why;
        project();return this;
    }
    void project(){
        boolean measured=ACTIVE.equals(state);
        formal.putAll(due.account());
        formal.put("population",POPULATION);formal.put("version",VERSION);formal.put("game",GAME);
        formal.put("state",state);formal.put("missingReason",reason);formal.put("canGrant",false);
        formal.put("first",from);formal.put("through",to);formal.put("sourceAtStart",source);formal.put("origin",origin);
        formal.put("periods",periods);formal.put("allDue",allDue);formal.put("paused",paused);
        formal.put("calendarActiveShare",ExposureTotalsR24.rate(periods,allDue));
        formal.put("missedDraws",periods-due.opened);formal.put("missingFreezes",periods-due.frozen);
        formal.put("missingChoices",periods-due.choices);formal.put("notNominated",due.choices-due.qualified);
        formal.put("nominatedWithoutAction",due.qualified-due.submitted);formal.put("uniqueFrozen",due.submitted);
        formal.put("coverage",measured?ExposureTotalsR24.rate(due.submitted,periods):null);
        formal.put("naturalCalendarCoverage",measured?ExposureTotalsR24.rate(due.submitted,allDue):null);
        formal.put("observationFloor",.15);formal.put("target",.30);
        formal.put("observationFloorMet",measured?due.submitted*20>=periods*3:null);
        formal.put("targetMet",measured?due.submitted*10>=periods*3:null);
        boolean natural=measured&&periods==due.natural&&periods>0;
        formal.put("naturalVerified",natural);
        formal.put("unprovenSourcePeriods",periods-due.natural);
        formal.put("qualityDecision",!natural||periods<250?"INSUFFICIENT":due.submitted*20>=periods*3?"PASS":"FAIL");
        if(measured)formal.put(ExposureRiskR35.KEY,risk.report(due.digest,allDue,periods));
        formal.put("segments",segments);formal.put("sealedPrefix",cold);
        formal.put("accountThroughOpenTarget",account.account());
        formal.put("evidenceSha256",HashingSU1.text(JsonR27.write(formal)));
        readerDigest=(String)formal.get("evidenceSha256");
    }

    public static Map<String,Object> capture(SQLiteDatabase db,Object clock,CancellationSignal cancel){
        if(!(clock instanceof Number))return new ExposureReportR24(0).missing(UNKNOWN,"CLOCK_MISSING").formal;
        long at=((Number)clock).longValue();
        return view(db,at,cancel).formal;
    }
    static ExposureReportR24 view(SQLiteDatabase db,long at,CancellationSignal cancel){
        try{return read(db,at,cancel);}
        catch(android.os.OperationCanceledException cancelled){throw cancelled;}
        catch(ReportReadContextCP4.ReportReadFailureCP4 deadline){throw deadline;}
        catch(ResearchWorkBudgetR927.Yield pause){throw pause;}
        catch(IllegalArgumentException|ClassCastException|IndexOutOfBoundsException|ArithmeticException|NullPointerException invalid){
            String message=invalid.getMessage();
            return new ExposureReportR24(at).missing(UNKNOWN,message!=null&&message.matches("[A-Z_0-9]{1,90}")?message:"MALFORMED_SOURCE");
        }
        catch(IllegalStateException|android.database.sqlite.SQLiteException error){
            return new ExposureReportR24(at).missing(FAILURE,"ACCOUNT_SOURCE_CHANGED".equals(error.getMessage())?
                    "ACCOUNT_SOURCE_CHANGED":"QUERY_FAILED_"+error.getClass().getSimpleName());
        }
    }

    private static long n(Map<String,Object> r,String key){
        Number x=(Number)r.get(key);long v=x.longValue();require(x.doubleValue()==v&&v>=0,"ACCOUNT_INTEGER");return v;
    }
    /** Cross-check SQL-derived identities as well as the digest before feeding
     * the 44-metric report. A hand-edited ratio cannot become a receipt. */
    public static boolean consistent(Map<String,Object> r){
        try{
            if(!VERSION.equals(r.get("version"))||!POPULATION.equals(r.get("population"))||!ACTIVE.equals(r.get("state"))
                    ||!GAME.equals(r.get("game"))||!Boolean.FALSE.equals(r.get("canGrant")))return false;
            var unsigned=new LinkedHashMap<>(r);
            Object expected=unsigned.remove("evidenceSha256");
            if(!HashingSU1.text(JsonR27.write(unsigned)).equals(expected))return false;
            long first=TargetIssueResolver.sequenceOrdinalSU1((String)r.get("first"));
            long last=TargetIssueResolver.sequenceOrdinalSU1((String)r.get("through"));
            long due=n(r,"periods"),all=n(r,"allDue"),tickets=n(r,"submitted"),settled=n(r,"settled"),hits=n(r,"hits");
            long choices=n(r,"choicePeriods"),qualified=n(r,"qualifiedNominations"),frozen=n(r,"frozenAll");
            long deployed=0;boolean registrations=true;
            for(Object entry:(List<?>)r.get("segments")){
                var m=(Map<?,?>)entry;
                if(((Number)m.get("scopeMask")).intValue()!=0){
                    long n=((Number)m.get("dueInSegment")).longValue();deployed+=n;
                    if(n>0&&!ExposureFeedbackR24.hash((String)m.get("registeredInstallation")))registrations=false;
                }
            }
            boolean natural=registrations&&due==n(r,"originalProviderPeriods");
            String decision=!natural||due<250?"INSUFFICIENT":tickets*20>=due*3?"PASS":"FAIL";
            return decision.equals(r.get("qualityDecision"))&&ExposureRiskR35.consistent(r,all,due)
                    &&n(r,"missedDraws")+n(r,"openedPeriods")==due
                    &&Double.valueOf(due/(double)all).equals(r.get("calendarActiveShare"))
                    &&n(r,"loseStreak")<=settled-hits&&n(r,"modelUpdates")<=settled
                    &&n(r,"residualConsumption")+n(r,"missingFeedback")==settled
                    &&n(r,"originalProviderPeriods")+n(r,"unprovenSourcePeriods")==due
                    &&Boolean.valueOf(registrations&&due==n(r,"originalProviderPeriods")).equals(r.get("naturalVerified"))
                    &&ExposureFeedbackR24.hash((String)r.get("origin"))&&ExposureFeedbackR24.hash((String)r.get("originalsSha256"))
                    &&last-first+1==all&&due>0&&deployed==due&&all==due+n(r,"paused")
                    &&tickets==n(r,"uniqueFrozen")&&tickets==n(r,"recordedExposurePeriods")&&n(r,"unverified")==0
                    &&n(r,"quarantined")==0&&n(r,"duplicates")==0&&settled+n(r,"pending")==tickets
                    &&hits+n(r,"misses")==settled&&tickets+n(r,"pureShadow")<=frozen
                    &&choices+n(r,"missingChoices")==due&&qualified+n(r,"notNominated")==choices
                    &&frozen+n(r,"missingFreezes")==due&&tickets+n(r,"nominatedWithoutAction")==qualified
                    &&Double.valueOf(.15).equals(r.get("observationFloor"))&&Double.valueOf(.30).equals(r.get("target"))
                    &&Boolean.valueOf(tickets*20>=due*3).equals(r.get("observationFloorMet"))
                    &&Boolean.valueOf(tickets*10>=due*3).equals(r.get("targetMet"))
                    &&Double.valueOf(tickets/(double)due).equals(r.get("coverage"))
                    &&Objects.equals(ExposureTotalsR24.rate(hits,settled),r.get("settledHitRate"))
                    &&Objects.equals(ExposureTotalsR24.rate(tickets,qualified),r.get("coverageOnNominations"))
                    &&Objects.equals(ExposureTotalsR24.rate(tickets,all),r.get("naturalCalendarCoverage"))
                    &&(settled==0?r.get("netPnl")==null:
                    Math.abs(((Number)r.get("netPnl")).doubleValue()-(hits*AppConfig.WIN_PNL_K3+(settled-hits)*AppConfig.MISS_PNL_K3))
                            <=1e-8*Math.max(1,settled));
        }catch(RuntimeException invalid){return false;}
    }
}
