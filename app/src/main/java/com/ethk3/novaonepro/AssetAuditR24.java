package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.*;
import com.ethk3.novaonepro.r952.ModelRosterR24;
import java.util.*;
import static com.ethk3.novaonepro.AssetProgressR24.Stage.*;

/** A29 read model. No fit, prediction, candidate activation or permission
 * change is reachable from this report. All stages use one database cut. */
public final class AssetAuditR24 {
    public final AssetProgressR24 inventory=new AssetProgressR24();
    public final long asOf;
    public String account="",reason="";
    public long placed,paid,hits;
    public Double net,rate;
    private final Map<String,String> certificates=new HashMap<>();
    private final Set<String> selected=new HashSet<>();
    private final DevelopmentRosterR24 programs;
    private final SQLiteDatabase db;
    private final CancellationSignal cancel;
    private AssetAuditR24(SQLiteDatabase db,long at,CancellationSignal cancel){
        asOf=at;this.db=db;this.cancel=cancel;
        programs=new DevelopmentRosterR24(inventory,db,cancel);
    }
    void issuance(){
        if(!DeploymentR24.table(db,CertificateOriginR24.TABLE)){
            inventory.missing(CertificateOriginR24.TABLE,"MISSING_ISSUANCE_LEDGER");return;
        }
        try(Cursor c=db.rawQuery("SELECT "+CertificateOriginR24.COLUMNS+" FROM "+CertificateOriginR24.TABLE+
                " ORDER BY protocol,certificate_hash,issued_at",null,cancel)){
            while(c.moveToNext()){
                if(cancel!=null)cancel.throwIfCanceled();
                String key=c.getString(0),candidate=c.getString(5),protocol=c.getString(1);
                try{CertificateOriginR24.decode(c);}
                catch(IllegalArgumentException bad){inventory.block(certified,key,"ISSUANCE_ORIGINAL_INVALID");continue;}
                long issued=c.getLong(3),expires=c.getLong(4);
                if(issued<=0||issued>asOf||!Batch2ContractCoreR926.isSha256(c.getString(2))){
                    inventory.block(certified,key,"ISSUANCE_CLOCK_OR_KEY");continue;
                }
                // A historical certificate is not current authorization.
                String period=expires>0&&expires<=asOf?"EXPIRED":"CURRENT_AUTHORITY_REQUIRES_FRESH_CHECK";
                certificates.put(key,candidate+"/"+c.getString(2));
                inventory.add(certified,key,programs.actor(candidate),candidate,
                        protocol+"|"+period+"|"+issued+"|"+expires+"|"+c.getString(2),key);
            }
        }
    }
    private String version(ExposureRowsR24.Period r){
        try(Cursor c=db.rawQuery("SELECT version_id FROM "+ExactOriginR24.TABLE+
                " WHERE target_issue=? AND proof_hash=? AND generation=?",
                new String[]{r.issue,r.proof,Long.toString(r.generation)},cancel)){
            if(c.moveToFirst()){
                String key=c.getString(0);
                if((r.candidate+"/"+r.certificate).equals(certificates.get(key))&&!c.moveToNext()){
                    selected.add(key);return key;
                }
            }
        }
        inventory.missing(r.issue,"ISSUANCE_VERSION_UNAVAILABLE");
        return "UNAVAILABLE";
    }
    void original(ExposureRowsR24.Period r){
        if(!ExposureTotalsR24.verified(r)||r.generation<=0||!ExposureFeedbackR24.hash(r.proof))
            throw new IllegalArgumentException("R24_UNVERIFIED_ACTION");
        String id=programs.actor(r.candidate),role=RealConsentR24.route(r.candidate).name()+
                "|"+r.generation+"|"+r.candidate+"|"+r.certificate+"|"+version(r);
        inventory.add(frozen,r.issue,id,r.candidate,role,r.proof);
        if(r.hit<0){
            inventory.block(settled,r.issue,"PENDING_PAYMENT");return;
        }
        inventory.add(settled,r.issue,id,r.candidate,role+"|"+r.hit+"|"+Double.toHexString(r.pnl)+"|"+r.feedback,r.result);
    }
    void deployment(){
        var report=ExposureReportR24.read(db,asOf,cancel,this::original);
        account=report.state;reason=report.reason;
        if(!ExposureReportR24.ACTIVE.equals(account)&&!ExposureReportR24.EMPTY.equals(account)){
            inventory.missing(ExposureReportR24.KEY,reason.isEmpty()?account:reason);
        }
        var a=report.account;
        if(inventory.stage(frozen).records()!=a.submitted||inventory.stage(settled).records()!=a.settled||
                !inventory.only(settled,frozen).isEmpty())throw new IllegalArgumentException("R24_EXPOSURE_POPULATION");
        placed=a.submitted;paid=a.settled;hits=a.hits;
        if(paid>0&&ExposureReportR24.ACTIVE.equals(account)){net=a.pnl;rate=hits/(double)paid;}
        for(var r:inventory.stage(certified).rows())if(!selected.contains(r.id))
            inventory.block(frozen,r.id,"NO_VERIFIED_ACTION_FOR_ISSUED_VERSION");
    }
    public Map<String,Object> details(){
        Map<String,Object> out=inventory.report();
        out.put("readAt",asOf);out.put("account",account);out.put("accountReason",reason);
        out.put("placed",placed);out.put("paid",paid);out.put("hits",hits);
        out.put("net",net);out.put("rate",rate);
        return out;
    }
    public static AssetAuditR24 read(SQLiteDatabase db,long at,CancellationSignal stop){
        long revision=FormalCalendarR24.scalar(db,"PRAGMA data_version");
        var audit=new AssetAuditR24(db,at,stop);
        audit.programs.read(at);
        ModelRosterR24.read(db,audit.inventory,stop);
        audit.issuance();audit.deployment();
        if(revision!=FormalCalendarR24.scalar(db,"PRAGMA data_version"))
            throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        return audit;
    }
    public static Map<String,Object> capture(SQLiteDatabase db,Object at,boolean fixed,CancellationSignal stop){
        var issue=new LinkedHashMap<String,Object>();
        issue.put("canGrant",false);
        if(!fixed||!(at instanceof Number)){issue.put("state","FIXED_READ_REQUIRED");return issue;}
        try{return read(db,((Number)at).longValue(),stop).details();}
        catch(android.os.OperationCanceledException|java.util.concurrent.CancellationException stopped){throw stopped;}
        catch(RuntimeException unavailable){
            if(stop!=null)stop.throwIfCanceled();
            Error fatal=FailureDispositionR31.processFatalCause(unavailable);if(fatal!=null)throw fatal;
            issue.put("state","ORIGINAL_UNAVAILABLE_"+unavailable.getClass().getSimpleName());return issue;
        }
    }
}
