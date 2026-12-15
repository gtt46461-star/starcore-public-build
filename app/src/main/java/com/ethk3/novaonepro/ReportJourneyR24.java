package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import java.util.*;

/** Read back the current opportunity, latest request and latest exact result
 * independently. A successful old payment must never hide today's missing request.
 * This projection can neither authorize nor enqueue work. */
public final class ReportJourneyR24 {
    public static final String KEY="sourceJourneyR24";
    static final String REQUEST=DbHelper.TABLE_R36_ANALYSIS_REQUEST;
    static final String ORIGIN=ExactOriginR24.TABLE,RESULT=ExposureResultR24.TABLE;
    static final String CURRENT="currentOpportunity",LAST="latestRequest",PAID="latestResult";
    private ReportJourneyR24(){}
    private static void check(boolean value,String error){
        if(!value)throw new IllegalArgumentException(error);
    }
    private static Map<String,Object> status(String stage){
        var row=new LinkedHashMap<String,Object>();
        row.put("stage",stage);return row;
    }
    private static String newest(SQLiteDatabase db,String table,String field,String where,CancellationSignal cancel){
        if(!DeploymentR24.table(db,table))return null;
        // Only fixed table and key names from this class reach this query.
        try(Cursor c=db.rawQuery("SELECT "+field+" FROM "+table+where+" ORDER BY "+field+" DESC LIMIT 1",null,cancel)){
            if(!c.moveToFirst())return null;
            String id=c.getString(0);
            check(TargetIssueResolver.isValid(id),"INVALID_HEAD");
            return id;
        }
    }
    private static boolean present(SQLiteDatabase db,String table,String target,CancellationSignal cancel){
        if(!DeploymentR24.table(db,table))return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+table+" WHERE target_issue=? LIMIT 1",new String[]{target},cancel)){
            return c.moveToFirst();
        }
    }
    private static Map<String,Object> inspect(SQLiteDatabase db,String target,long now,CancellationSignal stop){
        var row=status("MISSING_REQUEST");
        row.put("target",target);
        if(!DeploymentR24.table(db,REQUEST))return row;
        String base,hash;
        long generation,at,deadline;
        String[] id={target};
        try(Cursor c=db.rawQuery("SELECT base_issue,generation,request_hash,request_at,deadline_at "+
                "FROM "+REQUEST+" WHERE target_issue=?",id,stop)){
            if(!c.moveToFirst())return row;
            base=c.getString(0);generation=c.getLong(1);hash=c.getString(2);
            at=c.getLong(3);deadline=c.getLong(4);
            check(TargetIssueResolver.exact(base,target).valid&&at>0&&at<=now&&!c.moveToNext(),"REQUEST_IDENTITY");
        }
        row.put("base",base);row.put("requestAt",at);row.put("generation",generation);
        row.put("requestToken",HashingSU1.fields(target,base,hash,Long.toString(generation)));
        row.put("deadline",deadline);
        row.put("stage","MISSING_OPENING");
        if(!DeploymentR24.table(db,SelectionReceiptR24.TABLE))return row;
        boolean service;
        try(Cursor c=db.rawQuery("SELECT base_issue,generation,request_hash,request_at,deadline_at,dispatch FROM "+
                SelectionReceiptR24.TABLE+" WHERE target_issue=?",id,stop)){
            if(!c.moveToFirst())return row;
            service=!"NO_SERVICE_CUT".equals(c.getString(5));
            check((!service||base.equals(c.getString(0))&&generation==c.getLong(1)&&hash!=null&&hash.equals(c.getString(2))
                    &&at==c.getLong(3)&&deadline==c.getLong(4))&&!c.moveToNext(),"REQUEST_CHANGED");
        }
        var a=ArbitrationR24.forReport(db,target,now,stop);
        check("VERIFIED".equals(a.original)&&a.captured==at&&a.at<=now,"OPENING_UNVERIFIED");
        row.put("serviceBound",service);
        row.put("opening",a.opening);row.put("roster",a.roster);
        row.put("frozenAt",a.at);row.put("consent",a.consent);
        row.put("ledger",a.ledger);row.put("dispatch",a.dispatch);
        if(!a.winner.isEmpty()){
            row.put("route",RealConsentR24.route(a.winner).name());
            row.put("certificate",a.certificate);
            row.put("candidateSha256",HashingSU1.text(a.winner));
        }
        if(a.trade<0){
            check(!present(db,RESULT,target,stop)&&!present(db,ORIGIN,target,stop),"DETACHED_OWNER");
            row.put("stage","NO_CANONICAL_FREEZE".equals(a.ledger)?"MISSING_CANONICAL":"NO_FORMAL_ACTION");
            return row;
        }
        row.put("authorityGeneration",a.generation);
        row.put("version",a.version);row.put("proof",a.proof);
        if("BET_AWAITING_SETTLEMENT".equals(a.ledger)){
            row.put("stage","PENDING_SETTLEMENT");
            return row;
        }
        check("SETTLED_EXACT".equals(a.ledger)&&a.hit>=0&&a.net!=null,"UNVERIFIED_LEDGER");
        try(Cursor c=db.rawQuery("SELECT "+ExposureResultR24.COLUMNS+" FROM "+RESULT+" WHERE target_issue=?",id,stop)){
            check(c.moveToFirst(),"MISSING_EXACT_RESULT");
            var result=new ExposureResultR24(c);
            check(result.valid()&&result.proof.equals(a.proof)&&result.id==a.trade&&result.version.equals(a.version)
                    &&result.generation==a.generation&&result.hit==a.hit&&Double.compare(result.pnl,a.net)==0
                    &&result.committed>=a.at&&result.settled<=now&&!c.moveToNext(),"DETACHED_RESULT");
            row.put("committedAt",result.committed);row.put("settledAt",result.settled);
            row.put("result",result.seal);row.put("hit",a.hit);row.put("net",a.net);
        }
        var learning=new LinkedHashMap<>(a.learning);
        // Hash the search hint, never export a candidate's raw search payload.
        if(learning.get("search") instanceof String)
            learning.put("searchSha256",HashingSU1.text((String)learning.remove("search")));
        row.put("learning",learning);
        row.put("stage","UPDATED_AND_USED".equals(learning.get("state"))?
                "SETTLED_UPDATED_AND_USED":"SETTLED_FEEDBACK_INCOMPLETE");
        return row;
    }
    private static Map<String,Object> role(SQLiteDatabase db,String role,long now,CancellationSignal stop,
                                           Map<String,Map<String,Object>> sampled){
        String target=null;
        try{
            if(stop!=null)stop.throwIfCanceled();
            if(CURRENT.equals(role)){
                if(!DeploymentR24.table(db,"draws"))return status("NO_CLEAN_BASE");
                String head=newest(db,"draws","issue"," WHERE dirty=0",stop);
                if(head==null)return status("NO_CLEAN_BASE");
                var clock=DeploymentR24.clock(db,now);
                check(head.equals(clock.issue),"CHANGED_BASE");
                target=TargetIssueResolver.fromSequenceOrdinalSU1(clock.due+1);
                if(clock.due!=clock.ordinal){
                    var gap=status("STALE_BASE");
                    gap.put("base",head);gap.put("target",target);
                    gap.put("missing",clock.due-clock.ordinal);
                    return gap;
                }
            }else{
                target=newest(db,PAID.equals(role)?RESULT:REQUEST,"target_issue","",stop);
                if(target==null)return status(PAID.equals(role)?"NO_EXACT_RESULT":"NO_REQUEST");
            }
            if(!sampled.containsKey(target))sampled.put(target,inspect(db,target,now,stop));
            return sampled.get(target);
        }catch(android.os.OperationCanceledException|ReportReadContextCP4.ReportReadFailureCP4|
                ResearchWorkBudgetR927.Yield abort){throw abort;}
        catch(RuntimeException invalid){
            var failed=status("UNVERIFIED_SOURCE");
            if(target!=null)failed.put("target",target);
            String message=invalid.getMessage();
            failed.put("reason",message!=null&&message.matches("[A-Z][A-Z0-9_]{1,75}")?
                    message:"READ_OR_IDENTITY_FAILED");
            return failed;
        }
    }

    public static Map<String,Object> capture(SQLiteDatabase db,Map<String,Object> watermark,
            boolean fixed,CancellationSignal stop){
        var out=status("UNPINNED");
        out.put("format","R24_SOURCE_JOURNEY_1");
        out.put("canGrant",false);out.put("canClaimFuture",false);
        if(stop!=null)stop.throwIfCanceled();
        if(!fixed||(!db.isReadOnly()&&!db.inTransaction()))return out;
        Object wall=watermark.get("factsReadAt"),job=watermark.get("reportJobId");
        Object manifest=watermark.get("sourceManifest");
        Object snapshot=manifest instanceof Map?((Map<?,?>)manifest).get("snapshotSha256"):null;
        if(!(wall instanceof Number)||((Number)wall).longValue()<=0||!(job instanceof String)||
                !((String)job).matches("[0-9a-f]{64}")||!(snapshot instanceof String)||
                !((String)snapshot).matches("[0-9a-f]{64}"))return out;
        long at=((Number)wall).longValue();
        out.put("stage","SNAPSHOT_READ");
        out.put("jobId",job);out.put("snapshotSha256",snapshot);out.put("factsReadAt",at);
        out.put("sourceCommit",watermark.get("sourceCommit"));
        Map<String,Map<String,Object>> sampled=new HashMap<>();
        for(String role:new String[]{CURRENT,LAST,PAID})out.put(role,role(db,role,at,stop,sampled));
        return out;
    }
}
