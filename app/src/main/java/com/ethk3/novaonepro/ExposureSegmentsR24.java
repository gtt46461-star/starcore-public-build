package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.util.*;
import static com.ethk3.novaonepro.DeploymentR24.*;

/** Contiguous, bounded, immutable prefixes. Produced before CP12 can release
 * source rows. Missing calendar slots are represented by the interval itself. */
final class ExposureSegmentsR24 {
    static final String TABLE="research_exposure_segment_r24",FIRST="R24.REAL.SCHEDULE.FIRST",HEAD="R24.REAL.SCHEDULE.SEALED",FORMAT="R24_CALENDAR_PAGE_1";
    static final String COLUMNS="first_issue,last_issue,prior_seal,calendar_hash,source_hash,body_hash,raw_bytes,details,seal";
    static final String EMPTY=HashingSU1.text(FORMAT);
    static final int PAGE=64,LEAD=3200;
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(first_issue TEXT NOT NULL PRIMARY KEY,last_issue TEXT NOT NULL UNIQUE,"+
                "prior_seal TEXT NOT NULL,calendar_hash TEXT NOT NULL,source_hash TEXT NOT NULL,body_hash TEXT NOT NULL,"+
                "raw_bytes INTEGER NOT NULL,details BLOB NOT NULL,seal TEXT NOT NULL UNIQUE,"+
                "CHECK(first_issue<=last_issue AND length(first_issue)=12 AND length(last_issue)=12 AND length(seal)=64"+
                " AND raw_bytes BETWEEN 1 AND 524288 AND length(details) BETWEEN 1 AND 524288))");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_calendar_no_rebind BEFORE INSERT ON "+TABLE+
                " WHEN NEW.first_issue<=COALESCE((SELECT max(last_issue) FROM "+TABLE+"),'')"+
                " BEGIN SELECT RAISE(ABORT,'R24_SEGMENT_COLLISION'); END");
        for(String op:new String[]{"UPDATE","DELETE"})db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_calendar_no_"+
                op.toLowerCase(Locale.ROOT)+" BEFORE "+op+" ON "+TABLE+
                " BEGIN SELECT RAISE(ABORT,'R24_SEGMENT_IMMUTABLE'); END");
    }
    static String calendar(Schedule s,long first,long last){
        StringBuilder b=new StringBuilder(FORMAT).append('|').append(GAME);
        for(long n=first;n<=last;n++){
            var a=s.active(n);
            b.append('|').append(n).append(':').append(a==null?"OFF":a.id);
        }
        return HashingSU1.text(b.toString());
    }
    static String seal(String a,String b,String prior,String plan,String original,String digest){
        return HashingSU1.fields(FORMAT,a,b,prior,plan,original,digest);
    }
    static final class Page {
        final String start,end,prior,plan,identity,seal;
        final OriginBodyR24 body;
        Page(String first,String last,String prior,String calendar,String identity,Map<String,Object> facts){
            start=first;end=last;this.prior=prior;plan=calendar;this.identity=identity;
            body=new OriginBodyR24(facts);
            seal=seal(start,end,prior,plan,identity,body.digest);
        }
    }
    // Bounded CAS, no decompression, ranking, fitting or chart reads in the writer.
    static String fence(SQLiteDatabase db,String from,String to){
        StringBuilder b=new StringBuilder(FORMAT);
        for(String projection:new String[]{
                "issue,open_time,dirty,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 FROM draws WHERE issue",
                "target_issue,roster_hash,candidate_id,certificate_hash,frozen_at FROM "+UnifiedResearchChoiceR932.TABLE+" WHERE target_issue",
                "target_issue,record_hash,pre_draw_frozen,decision_action,settled,hit_label,settlement_hash FROM "+
                        DbHelper.TABLE_R35_SHADOW_OBSERVATION+" WHERE target_issue",
                "target_issue,decision_action,record_hash FROM "+V51Repository.SELECTED+" WHERE target_issue",
                "target_issue,record_hash FROM "+V51Repository.AUTH+" WHERE target_issue",
                "target_issue,_id,action,stat_scope,settled,actual_number,hit,pnl,settled_at FROM trades WHERE target_issue",
                "target_issue,seal FROM "+ExactOriginR24.TABLE+" WHERE target_issue",
                "target_issue,seal FROM "+ExposureResultR24.TABLE+" WHERE target_issue",
                "target_issue,trade_id,proof_hash FROM "+AuditRetentionR24.R974+" WHERE target_issue",
                "target_issue,trade_id,proof_hash FROM "+AuditRetentionR24.F05+" WHERE target_issue"}){
            b.append('|');
            try(Cursor c=db.rawQuery("SELECT "+projection+" BETWEEN ? AND ? ORDER BY 1 LIMIT "+(PAGE+1),new String[]{from,to})){
                int count=0;
                while(c.moveToNext()){
                    if(++count>PAGE)throw new IllegalStateException("AMBIGUOUS_CALENDAR_DATA");
                    b.append(JsonR27.write(OriginBodyR24.row(c)));
                }
            }
        }
        return HashingSU1.text(b.toString());
    }

    static String[] tail(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT last_issue,seal FROM "+TABLE+" ORDER BY first_issue DESC LIMIT 1",null)){
            return c.moveToFirst()?new String[]{c.getString(0),c.getString(1)}:new String[]{"",EMPTY};
        }
    }
    static Page prepare(SQLiteDatabase db,Schedule s,long until){
        if(s.first==0)return null;
        String[] tail=tail(db);
        long first=tail[0].isEmpty()?s.first:TargetIssueResolver.sequenceOrdinalSU1(tail[0])+1;
        if(until<first)return null;
        try(Cursor marker=db.rawQuery("SELECT state_value FROM app_state WHERE state_key=?",new String[]{HEAD})){
            if(marker.moveToFirst()){
                if(!(tail[0]+"|"+tail[1]).equals(marker.getString(0)))return null;
            }else if(!EMPTY.equals(tail[1]))return null;
        }
        long last=Math.min(Math.min(until,s.through),first+PAGE-1);
        String a=TargetIssueResolver.fromSequenceOrdinalSU1(first),b=TargetIssueResolver.fromSequenceOrdinalSU1(last);
        try(Cursor c=db.rawQuery("SELECT target_issue FROM "+ExactOriginR24.TABLE+
                " WHERE target_issue BETWEEN ? AND ? ORDER BY target_issue LIMIT 1 OFFSET 2",new String[]{a,b})){
            if(c.moveToFirst()){
                last=TargetIssueResolver.sequenceOrdinalSU1(c.getString(0))-1;
                b=TargetIssueResolver.fromSequenceOrdinalSU1(last);
            }
        }
        String before=fence(db,a,b);
        var page=new ExposureRowsR24(db,s,first,last,null);
        List<Object> rows=new ArrayList<>();
        int submitted=0,hits=0,shadows=0;
        for(var r:page.collect()){
            if(r.isolated()||r.exposed()&&!r.submitted||r.submitted&&r.hit<0||r.shadow&&r.shadowHit<0)return null;
            if(r.submitted){submitted++;hits+=r.hit;}
            if(r.shadow)shadows++;
            rows.add(ExposureRowsR24.fields(r));
        }
        Map<String,Object> facts=new TreeMap<>();
        facts.put("rows",rows);facts.put("periods",last-first+1);facts.put("submitted",submitted);
        facts.put("hits",hits);facts.put("shadows",shadows);
        return new Page(a,b,tail[1],calendar(s,first,last),before,facts);
    }
    static boolean publish(SQLiteDatabase db,Page page){
        if(!db.inTransaction())throw new IllegalStateException("SEGMENT_WRITER");
        String[] prior=tail(db);
        if(!prior[1].equals(page.prior)||!prior[0].isEmpty()&&!TargetIssueResolver.exact(prior[0],page.start).valid)return false;
        if(!page.identity.equals(fence(db,page.start,page.end)))return false;
        db.execSQL("INSERT INTO "+TABLE+"("+COLUMNS+") VALUES(?,?,?,?,?,?,?,?,?)",
                new Object[]{page.start,page.end,page.prior,page.plan,page.identity,page.body.digest,page.body.length,page.body.bytes,page.seal});
        db.execSQL("INSERT OR REPLACE INTO app_state(state_key,state_value,updated_at) VALUES(?,?,?)",
                new Object[]{HEAD,page.end+"|"+page.seal,System.currentTimeMillis()});
        return true;
    }
    static boolean advance(DbStore store){
        SQLiteDatabase db=store.readable();
        if(!ExposureReportR24.exists(db,"SELECT 1 FROM app_state WHERE state_key=?",FIRST))return false;
        Schedule s;
        try{s=ExposureReportR24.schedule(db,System.currentTimeMillis(),null);}
        catch(IllegalArgumentException invalid){return false;}
        if(s.first==0||s.through-s.first<LEAD)return false;
        Page p=prepare(db,s,s.through-LEAD);
        if(p==null||ResearchWorkBudgetR927.remainingMs()<15)return false;
        return Boolean.TRUE.equals(store.coordinatorR36().runAtomicWrite("RETENTION_CP12_SEAL_EXPOSURE_R24",tx->publish(tx,p),Boolean.FALSE));
    }
    static long restore(SQLiteDatabase db,Schedule s,ExposureReportR24 report,long hi,CancellationSignal cancel){
        long next=s.first;
        String prior=EMPTY;
        try(Cursor c=db.rawQuery("SELECT "+COLUMNS+" FROM "+TABLE+" ORDER BY first_issue",null,cancel)){
            while(c.moveToNext()){
                if(cancel!=null)cancel.throwIfCanceled();
                long first=TargetIssueResolver.sequenceOrdinalSU1(c.getString(0)),last=TargetIssueResolver.sequenceOrdinalSU1(c.getString(1));
                require(first==next&&last>=first&&last<hi&&last-first<PAGE,"SEGMENT_GAP");
                require(prior.equals(c.getString(2))&&calendar(s,first,last).equals(c.getString(3)),"SEGMENT_CALENDAR");
                String expected=seal(c.getString(0),c.getString(1),prior,c.getString(3),c.getString(4),c.getString(5));
                require(expected.equals(c.getString(8)),"SEGMENT_SEAL");
                var body=OriginBodyR24.read(c.getString(5),OriginBodyR24.CODEC,c.getInt(6),c.getBlob(7));
                long previous=first-1;int submitted=0,hits=0,shadows=0;
                for(Object item:(List<?>)body.get("rows")){
                    var r=ExposureRowsR24.reopen((List<?>)item);
                    require(r.ordinal>previous&&r.ordinal<=last,"SEGMENT_DUPLICATE");
                    if(r.submitted){submitted++;hits+=r.hit;}
                    if(r.shadow)shadows++;
                    report.accept(r,s);previous=r.ordinal;
                }
                require(OriginBodyR24.number(body,"periods")==last-first+1&&OriginBodyR24.number(body,"submitted")==submitted&&
                        OriginBodyR24.number(body,"hits")==hits&&OriginBodyR24.number(body,"shadows")==shadows,"SEGMENT_TOTALS");
                next=last+1;prior=expected;
            }
        }
        try(Cursor c=db.rawQuery("SELECT state_value FROM app_state WHERE state_key=?",new String[]{HEAD},cancel)){
            require(c.moveToFirst()&&next>s.first&&(TargetIssueResolver.fromSequenceOrdinalSU1(next-1)+"|"+prior)
                    .equals(c.getString(0)),"SEGMENT_TAIL_MISSING");
        }
        report.cold=prior;
        return next;
    }
    private ExposureSegmentsR24(){}
}
