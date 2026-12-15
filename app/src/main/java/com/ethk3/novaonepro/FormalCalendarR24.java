package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.*;

/** Q02 starts at deployment, never the first win, first action, first
 * available observation, or most recent certificate. No execution authority. */
public final class FormalCalendarR24 {
    public static final String KEY="formalCalendarR24";
    static final String POPULATION="R932_FIRST_DEPLOYMENT_THROUGH_ALL_DUE_ORDINALS";
    static final String START="R24.FORMAL.CALENDAR.ORIGIN.1";
    static final String SOURCE=UnifiedResearchChoiceR932.TABLE;
    static final String OWNER="INVENTED_ALGORITHM";
    static final int PAGE=80, HOT=5000;
    private FormalCalendarR24(){}

    /** In the original, predraw R932 writer after the verified choice insert. */
    static void deploy(SQLiteDatabase db,String target,String bundle,String consumer,String candidate,
                       String certificate,String roster,long at){
        if(!OWNER.equals(consumer)||candidate==null||candidate.isEmpty()||certificate==null||certificate.isEmpty())return;
        if(!db.inTransaction())throw new IllegalStateException("Q02_OWNER_TRANSACTION");
        if(!TargetIssueResolver.isValid(target)||at<=0)throw new IllegalArgumentException("Q02_ORIGIN");
        String ref=identity(target,bundle,consumer,candidate,certificate,roster,at);
        db.execSQL("INSERT OR IGNORE INTO app_state(state_key,state_value,updated_at) VALUES(?,?,?)",
                new Object[]{START,JsonR27.write(Arrays.asList(target,ref,BuildConfig.SOURCE_COMMIT_R26)),at});
    }
    static String identity(String target,String bundle,String consumer,String candidate,String certificate,String roster,long at){
        return StatsR27.sha256(JsonR27.write(Arrays.asList(START,target,bundle,consumer,candidate,certificate,roster,at)));
    }
    public static Map<String,Object> capture(SQLiteDatabase db,Object wall,CancellationSignal cancel){
        try{
            if(!(wall instanceof Number))return missing("CLOCK_MISSING");
            long at=((Number)wall).longValue();
            try(Cursor c=db.rawQuery("SELECT issue,open_time FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1",null,cancel)){
                if(!c.moveToFirst())return missing("DRAW_CLOCK_MISSING");
                long open=c.getLong(1);
                if(open<=0||open>at)return missing("DRAW_CLOCK_CONFLICT");
                long end=TargetIssueResolver.sequenceOrdinalSU1(c.getString(0))+(at-open)/60000;
                return read(db,end,cancel);
            }
        }catch(android.os.OperationCanceledException stopped){throw stopped;}
        catch(RuntimeException problem){
            if(cancel!=null)cancel.throwIfCanceled();
            return missing("ORIGINALS_UNAVAILABLE_"+problem.getClass().getSimpleName());
        }
    }
    static Map<String,Object> missing(String why){
        Map<String,Object> r=new LinkedHashMap<>();
        r.put("state",why);r.put("coverage",null);r.put("settledHitRate",null);r.put("netPnl",null);
        r.put("qualityDecision","NOT_DEPLOYED".equals(why)?"NOT_DEPLOYED":"INSUFFICIENT");
        r.put("canGrant",false);return r;
    }
    static long scalar(SQLiteDatabase db,String sql,String... args){
        try(Cursor c=db.rawQuery(sql,args)){return c.moveToFirst()?c.getLong(0):-1;}
    }
    static Map<String,Object> read(SQLiteDatabase db,long through,CancellationSignal cancel){
        String target,anchor,source;long deployed;
        try(Cursor c=db.rawQuery("SELECT state_value,updated_at FROM app_state WHERE state_key=?",new String[]{START},cancel)){
            if(!c.moveToFirst()){
                boolean older=scalar(db,"SELECT 1 FROM "+SOURCE+" WHERE consumer=? AND candidate_id<>'' LIMIT 1",OWNER)==1;
                older|=scalar(db,"SELECT 1 FROM r974_exact_real_receipt LIMIT 1")==1;
                return missing(older?"DEPLOYMENT_ORIGINAL_REQUIRED":"NOT_DEPLOYED");
            }
            List<?> body=(List<?>)JsonR27.parse(c.getString(0));
            target=(String)body.get(0);anchor=(String)body.get(1);source=(String)body.get(2);deployed=c.getLong(1);
        }
        if(source==null||!source.matches("[0-9a-f]{40}")||anchor==null||!anchor.matches("[0-9a-f]{64}"))
            return missing("DEPLOYMENT_BINDING_CHANGED");
        if(scalar(db,"SELECT 1 FROM r974_exact_real_receipt WHERE target_issue<? LIMIT 1",target)==1)
            return missing("EARLIER_DEPLOYMENT_REQUIRES_ORIGINAL");
        long first=TargetIssueResolver.sequenceOrdinalSU1(target),n=through-first+1;
        if(n<=0)return missing("NO_PERIOD_DUE");
        if(n>HOT){
            var r=missing("ARCHIVE_PREFIX_REQUIRED");r.put("first",target);r.put("periods",n);
            r.put("through",TargetIssueResolver.fromSequenceOrdinalSU1(through));return r;
        }
        if(scalar(db,"SELECT 1 FROM "+SOURCE+" WHERE target_issue<? AND consumer=? AND candidate_id<>'' LIMIT 1",target,OWNER)==1)
            return missing("EARLIER_DEPLOYMENT_REQUIRES_ORIGINAL");
        String last=TargetIssueResolver.fromSequenceOrdinalSU1(through);
        long revision=scalar(db,"PRAGMA data_version");
        long originalCount=scalar(db,"SELECT count(*) FROM r974_exact_real_receipt WHERE target_issue BETWEEN ? AND ?",target,last);
        Totals totals=new Totals();
        String chain=anchor;
        for(long cursor=first;cursor<=through;cursor+=PAGE){
            if(cancel!=null)cancel.throwIfCanceled();
            String lo=TargetIssueResolver.fromSequenceOrdinalSU1(cursor);
            String hi=TargetIssueResolver.fromSequenceOrdinalSU1(Math.min(cursor+PAGE-1,through));
            Set<String> trades=new LinkedHashSet<>();
            Map<String,String[]> matches=new HashMap<>();
            List<Object> facts=new ArrayList<>();
            try(Cursor c=db.rawQuery("SELECT c.target_issue,c.bundle_hash,c.consumer,c.candidate_id,c.certificate_hash,c.roster_hash,c.frozen_at,"+
                    "e.trade_id,d.open_time,d.first_seen_at FROM "+SOURCE+" c LEFT JOIN r974_exact_real_receipt e ON e.target_issue=c.target_issue "+
                    "LEFT JOIN draws d ON d.issue=c.target_issue AND d.dirty=0 WHERE c.target_issue BETWEEN ? AND ? ORDER BY c.target_issue LIMIT 81",
                    new String[]{lo,hi},cancel)){
                String previous=null;
                while(c.moveToNext()){
                    String issue=c.getString(0);
                    if(issue.equals(previous)||!TargetIssueResolver.isValid(issue))return missing("DUPLICATE_OR_BAD_ISSUE");
                    previous=issue;
                    String owner=c.getString(2),id=c.getString(3),cert=c.getString(4);
                    long at=c.getLong(6);
                    String seal=identity(issue,c.getString(1),owner,id,cert,c.getString(5),at);
                    if(target.equals(issue)){
                        if(!anchor.equals(seal)||deployed!=at)return missing("DEPLOYMENT_BINDING_CHANGED");
                        totals.startFound=true;
                    }
                    totals.choices++;
                    if(!OWNER.equals(owner)||id==null||id.isEmpty()||cert==null||cert.isEmpty()){
                        if(!c.isNull(7))return missing("ACTION_WITHOUT_ELIGIBLE_CHOICE");
                        continue;
                    }
                    if(at<1||c.getLong(8)>0&&at>=c.getLong(8)||c.getLong(9)>0&&at>=c.getLong(9))return missing("CHOICE_CLOCK_CONFLICT");
                    totals.nominated++;
                    facts.add(seal);
                    if(!c.isNull(7)){
                        trades.add(issue);
                        matches.put(issue,new String[]{id,cert,Long.toString(c.getLong(7)),Long.toString(at)});
                    }
                }
            }
            if(cursor==first&&!totals.startFound)return missing("DEPLOYMENT_ORIGINAL_REQUIRED");
            var originals=FormulaAccountsR24.originalResults(db,trades);
            if(!originals.keySet().equals(trades))return missing("ACTION_PROOF_OR_SETTLEMENT_CONFLICT");
            for(String issue:trades){
                var r=originals.get(issue);String[] expected=matches.get(issue);
                if(!expected[0].equals(r.get("policy"))||!expected[1].equals(r.get("certificateHash"))
                        ||!expected[2].equals(String.valueOf(r.get("tradeId")))
                        ||!(r.get("frozenCommitWallMs") instanceof Number)
                        ||Long.parseLong(expected[3])>((Number)r.get("frozenCommitWallMs")).longValue()
                        ||"UNVERIFIED_ORDER".equals(r.get("predrawClock")))return missing("REAL_CHOICE_BINDING_CHANGED");
                if(!totals.accept(r))return missing("TRADE_REUSED_OR_OUTCOME_CONFLICT");
                facts.add(r);
            }
            chain=StatsR27.sha256(JsonR27.write(Arrays.asList(chain,lo,hi,facts)));
        }
        if(originalCount!=totals.actions||revision!=scalar(db,"PRAGMA data_version"))return missing("ORPHAN_TRADE_OR_MOVED_READ");
        var out=totals.finish(n);
        out.put("first",target);out.put("through",last);out.put("sourceAtStart",source);out.put("origin",anchor);
        out.put("originalsSha256",chain);out.put("population",POPULATION);
        out.put("evidenceSha256",StatsR27.sha256(JsonR27.write(out)));
        return out;
    }
    static final class Totals {
        boolean startFound;
        long choices,nominated,actions,settled,hits;
        double net;
        final Set<Long> ids=new HashSet<>();
        boolean accept(Map<String,Object> row){
            if(!(row.get("tradeId") instanceof Long)||((Long)row.get("tradeId"))<=0||!ids.add((Long)row.get("tradeId")))return false;
            if("SETTLED_EXACT".equals(row.get("state"))){
                if(!(row.get("hit") instanceof Number)||!(row.get("pnl") instanceof Number))return false;
                double win=((Number)row.get("hit")).doubleValue(),pnl=((Number)row.get("pnl")).doubleValue();
                if((win!=0&&win!=1)||!Double.isFinite(pnl)||Math.abs((win==1?AppConfig.WIN_NET_PROFIT:-AppConfig.MISS_LOSS)-pnl)>1e-7)
                    return false;
                hits+=(long)win;settled++;net+=pnl;
            }else if(!"BET_AWAITING_SETTLEMENT".equals(row.get("state")))return false;
            actions++;return true;
        }
        Map<String,Object> finish(long n){
            if(n<1||n>HOT||choices>n||nominated>choices||actions>nominated||settled>actions||hits>settled||hits<0
                    ||!Double.isFinite(net)||actions!=ids.size())return missing("INVALID_DENOMINATOR");
            var r=missing("MEASURED");
            r.put("periods",n);r.put("choicePeriods",choices);r.put("missingChoices",n-choices);
            r.put("qualifiedNominations",nominated);r.put("notNominated",choices-nominated);
            r.put("nominatedWithoutAction",nominated-actions);r.put("uniqueFrozen",actions);
            r.put("pending",actions-settled);r.put("settled",settled);r.put("hits",hits);
            r.put("settledHitRate",settled==0?null:hits/(double)settled);
            r.put("netPnl",settled==0?null:net);
            r.put("coverage",actions/(double)n);
            r.put("coverageOnNominations",nominated==0?null:actions/(double)nominated);
            r.put("observationFloor",.15);r.put("target",.30);
            r.put("observationFloorMet",actions*20>=n*3);r.put("targetMet",actions*10>=n*3);
            r.put("qualityDecision",actions*20>=n*3?"PASS":"FAIL");
            return r;
        }
    }
    public static boolean consistent(Map<String,Object> record){
        if(record==null||!"MEASURED".equals(record.get("state"))||!Boolean.FALSE.equals(record.get("canGrant")))return false;
        var clean=new LinkedHashMap<>(record);
        Object digest=clean.remove("evidenceSha256");
        try{
            if(!StatsR27.sha256(JsonR27.write(clean)).equals(digest))return false;
            long first=TargetIssueResolver.sequenceOrdinalSU1((String)record.get("first"));
            long last=TargetIssueResolver.sequenceOrdinalSU1((String)record.get("through"));
            long n=(Long)record.get("periods"),a=(Long)record.get("uniqueFrozen"),closed=(Long)record.get("settled");
            long h=(Long)record.get("hits"),nom=(Long)record.get("qualifiedNominations"),choices=(Long)record.get("choicePeriods");
            return POPULATION.equals(record.get("population"))
                    &&((String)record.get("origin")).matches("[0-9a-f]{64}")
                    &&((String)record.get("originalsSha256")).matches("[0-9a-f]{64}")
                    &&((String)record.get("sourceAtStart")).matches("[0-9a-f]{40}")
                    &&n>0&&n<=HOT&&last-first+1==n&&a>=closed&&closed>=h&&h>=0&&choices>=nom&&nom>=a&&n>=choices
                    &&(Long)record.get("pending")==a-closed&&(Long)record.get("missingChoices")==n-choices
                    &&(Long)record.get("notNominated")==choices-nom
                    &&(Long)record.get("nominatedWithoutAction")==nom-a
                    &&Double.valueOf(.15).equals(record.get("observationFloor"))&&Double.valueOf(.30).equals(record.get("target"))
                    &&(nom==0?record.get("coverageOnNominations")==null:
                    ((Number)record.get("coverageOnNominations")).doubleValue()==a/(double)nom)
                    &&((Number)record.get("coverage")).doubleValue()==a/(double)n
                    &&Boolean.valueOf(a*20>=n*3).equals(record.get("observationFloorMet"))
                    &&Boolean.valueOf(a*10>=n*3).equals(record.get("targetMet"))
                    &&(a*20>=n*3?"PASS":"FAIL").equals(record.get("qualityDecision"))
                    &&(closed==0?record.get("settledHitRate")==null&&record.get("netPnl")==null:
                    ((Number)record.get("settledHitRate")).doubleValue()==h/(double)closed
                    &&Math.abs(((Number)record.get("netPnl")).doubleValue()-(h*AppConfig.WIN_NET_PROFIT-(closed-h)*AppConfig.MISS_LOSS))<1e-6);
        }catch(RuntimeException invalid){return false;}
    }
}
