package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.LineageReviewR24.*;

/** Read the last reserved calendar, including a pending or failed one.
 * The presentation layer never substitutes a previous winner, spends a
 * second statistical look or promotes this single comparison to authority. */
final class LineageReportR35 {
    static final String PANEL="pairedLineageR35";
    static final String NONE="INSUFFICIENT_PAIRED_IMPROVEMENT_VALIDATION";
    private LineageReportR35(){}
    private static Map<String,Object> state(String status,String reason){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("scope","LAST_RESERVED_WINDOW_ONLY");
        out.put("state",status);out.put("reason",reason);
        out.put("canIssueCertificate",false);
        out.put("qualityAuthority",QualityPortfolioR24.KEY);
        return out;
    }
    static Map<String,Object> capture(SQLiteDatabase db,Object wall,boolean fixed,CancellationSignal cancel){
        if(cancel!=null)cancel.throwIfCanceled();
        if(!fixed||!(wall instanceof Number)||((Number)wall).longValue()<=0)return state(NONE,"FIXED_READ_CLOCK_REQUIRED");
        try{
            var result=last(db,((Number)wall).longValue(),cancel);
            if(cancel!=null)cancel.throwIfCanceled();
            return result;
        }catch(android.os.OperationCanceledException|java.util.concurrent.CancellationException e){throw e;}
        catch(RuntimeException e){
            if(cancel!=null)cancel.throwIfCanceled();
            Error fatal=FailureDispositionR31.processFatalCause(e);
            if(fatal!=null)throw fatal;
            return state(NONE,"SOURCE_UNAVAILABLE_"+e.getClass().getSimpleName());
        }
    }
    private static Map<String,Object> last(SQLiteDatabase db,long now,CancellationSignal cancel){
        if(!exists(db))return state(NONE,"NO_LINEAGE_SCHEMA");
        String task,decision,stop;
        long from,at;
        try(Cursor c=db.rawQuery("SELECT w.id,w.task,x.decision,x.decided_at,s.reason FROM "+SLOT+
                " w LEFT JOIN "+CLOSED+" x ON x.id=w.task LEFT JOIN "+STOP+
                " s ON s.id=w.task ORDER BY w.id DESC LIMIT 1",null,cancel)){
            if(!c.moveToFirst())return state(NONE,"NO_RESERVED_WINDOW");
            from=c.getLong(0);task=c.getString(1);decision=c.getString(2);
            at=c.getLong(3);stop=c.getString(4);
        }
        if(stop!=null)return state("INCOMPLETE","STOPPED_"+stop);
        Window w=open(db,from);
        if(w==null||!task.equals(w.e.task))return state("SOURCE_CHANGED","REGISTRATION_OR_PROGRAM");
        if(w.at>now||at>now)return state(NONE,"AFTER_REPORT_CLOCK");
        if(decision==null){
            var waiting=state("PENDING_FIXED_WINDOW","WAIT_ORIGINALS");
            waiting.put("task",task);waiting.put("from",w.from);waiting.put("through",w.to);
            waiting.put("pages",new Work(db,w).part);waiting.put("requiredPages",PAGES);
            return waiting;
        }
        if(!w.riskR35)return state(NONE,"NO_PREREGISTERED_CALIBRATION");
        if(!PASS.equals(decision)&&!"NO_UPGRADE".equals(decision)&&!"INCOMPLETE".equals(decision))
            return state("SOURCE_CHANGED","DECISION_FORMAT");
        var job=new Work(db,w);
        String proof=checked(db,job,decision,now);
        if(proof==null)return state("SOURCE_CHANGED","UNUSABLE_REGISTRATION_PAGES_OR_ORIGINALS");
        String details=text(db,"SELECT details FROM "+CLOSED+" WHERE id=? AND proof=?",task,proof);
        var doc=(Map<?,?>)JsonR27.parseCursorR24(details);
        if(!decision.equals(doc.get("decision"))||!w.seal.equals(doc.get("window"))
                ||!Boolean.FALSE.equals(doc.get("canIssueCertificate"))
                ||!w.e.programs.roles.equals(doc.get("roles"))
                ||!doc.containsKey(LineageRiskR35.KEY))return state("SOURCE_CHANGED","DECISION_BINDING");
        var out=state(decision,"SINGLE_ADJUDICATION");
        out.put("task",task);out.put("proof",proof);out.put("decidedAt",at);
        out.put("from",w.from);out.put("through",w.to);out.put("ticket",w.e.ticket);
        out.put("details",doc);
        return out;
    }
}
