package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import java.util.*;

/** A29. The selector commits only a digest of its existing ordered work.
 * The first opening receipt binds this digest, all reasons and the winner.
 * Inspection neither tries a skipped model nor grants a permission. */
public final class ArbitrationR24 {
    static final String TABLE="research_choice_pool_r24",FIELDS="target_issue,seed,events,event_hash";
    static final String LATER="NOT_PREFLIGHTED_AFTER_HIGHER_PRIORITY_SELECTION";
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(target_issue TEXT PRIMARY KEY,seed TEXT NOT NULL,"+
                "events INTEGER NOT NULL,event_hash TEXT NOT NULL,CHECK(length(seed)=64 AND events>=0 AND length(event_hash)=64))");
        for(String verb:new String[]{"INSERT","UPDATE","DELETE"}){
            String duplicate=verb.equals("INSERT")?" WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE target_issue=NEW.target_issue)":"";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_pool_lock_"+verb.toLowerCase(Locale.ROOT)+" BEFORE "+verb+
                    " ON "+TABLE+duplicate+" BEGIN SELECT RAISE(ABORT,'R24_POOL_ORIGINAL_IMMUTABLE'); END");
        }
    }
    static final class Plan {
        final String seed,digest,roster;
        final int count;
        Plan(String seed,List<String[]> events){
            this.seed=seed;count=events.size();
            if(!Batch2ContractCoreR926.isSha256(seed))throw new IllegalArgumentException("R24_POOL_SOURCE");
            var byKey=new TreeMap<String,String>();
            for(String[] e:events){
                if(e.length!=3||e[0].isEmpty()||e[2].isEmpty()||
                        byKey.put(HashingSU1.fields(e[0],e[1]),HashingSU1.fields(e[0],e[1],e[2]))!=null)
                    throw new IllegalArgumentException("R24_POOL_REPEATED_EVENT");
            }
            digest=HashingSU1.text(String.join("",byKey.values()));
            roster=HashingSU1.fields(TABLE,seed,Integer.toString(count),digest);
        }
        void insert(SQLiteDatabase db,String target){
            if(!db.inTransaction())throw new IllegalStateException("R24_POOL_OUTSIDE_CHOICE");
            db.execSQL("INSERT INTO "+TABLE+"("+FIELDS+") VALUES(?,?,?,?)",new Object[]{target,seed,count,digest});
        }
    }
    public static final class Event {
        public final String candidate,certificate,disposition,reason;
        Event(String candidate,String certificate,String disposition,String reason){
            this.candidate=candidate;this.certificate=certificate;this.disposition=disposition;this.reason=reason;
        }
        public List<String> fields(){return Arrays.asList(candidate,certificate,disposition,reason);}
    }
    public final String target;
    public String winner="",certificate="",bundle="",roster="",gate="",dispatch="",opening="",
            consent="NO_SELECTION",ledger="NO_FORMAL_ACTION",feedback="",original="",proof="";
    public long generation=-1,trade=-1,captured,at;
    public int hit=-1;
    public Double net;
    public String successor="",version="";
    public Map<String,Object> learning=Collections.emptyMap();
    private final List<Event> list=new ArrayList<>();
    public final List<Event> events=Collections.unmodifiableList(list);
    ArbitrationR24(String target){this.target=target;}
    private static void check(boolean yes,String reason){if(!yes)throw new IllegalArgumentException("R24_POOL_"+reason);}
    private void choose(SQLiteDatabase db,CancellationSignal stop){
        String sql="SELECT a."+SelectionReceiptR24.COLUMNS.replace(",",",a.")+
                ",u.consumer,m.seed,m.events,m.event_hash FROM "+SelectionReceiptR24.TABLE+" a JOIN "+
                UnifiedResearchChoiceR932.TABLE+" u ON a.target_issue=u.target_issue AND u.bundle_hash=a.bundle_hash"+
                " AND u.candidate_id=a.candidate_id AND u.certificate_hash=a.certificate_hash"+
                " AND u.roster_hash=a.roster_hash AND u.frozen_at=a.frozen_at LEFT JOIN "+TABLE+
                " m ON m.target_issue=a.target_issue WHERE a.target_issue=?";
        String seed,digest;int count;
        try(Cursor c=db.rawQuery(sql,new String[]{target},stop)){
            check(c.moveToFirst()&&SelectionReceiptR24.sealedRow(c),"OPENING_UNAVAILABLE");
            winner=c.getString(2);certificate=c.getString(3);bundle=c.getString(1);
            roster=c.getString(4);at=c.getLong(5);dispatch=c.getString(17);gate=c.getString(18);
            captured=c.getLong(22);opening=c.getString(24);
            check(captured>0&&captured<=c.getLong(23)&&c.getLong(23)<=at,"ORDER");
            check(winner.isEmpty()?c.getString(25).isEmpty()&&certificate.isEmpty():
                    RealConsentR24.INVENTED.equals(c.getString(25))&&RealConsentR24.route(winner)!=null&&
                            Batch2ContractCoreR926.isSha256(certificate),"WINNER_SCOPE");
            seed=c.getString(26);count=c.getInt(27);digest=c.getString(28);
            check(!c.moveToNext(),"REPEATED_CHOICE");
        }
        if(!winner.isEmpty())list.add(new Event(winner,certificate,"SELECTED","ORIGINAL_PRIORITY"));
        if(seed==null){original="LEGACY_NO_SEALED_REASONS";return;}
        List<String[]> events=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT candidate_id,certificate_hash,reason,recorded_at FROM r974_prediction_rejection"+
                " WHERE target_issue=? ORDER BY recorded_at,candidate_id,certificate_hash",new String[]{target},stop)){
            while(c.moveToNext()){
                check(c.getLong(3)>=captured&&c.getLong(3)<=at,"EVENT_TIME");
                String[] fields={c.getString(0),c.getString(1),c.getString(2)};
                check(!winner.equals(fields[0])||!certificate.equals(fields[1]),"WINNER_REJECTED");
                events.add(fields);
                String state=fields[0].startsWith("ROUTE_ONLY_")?"ROUTE":
                        "NO_CANDIDATE".equals(fields[0])?"EMPTY":LATER.equals(fields[2])?"NOT_PREFLIGHTED":"REJECTED";
                list.add(new Event(fields[0],fields[1],state,fields[2]));
            }
        }
        Plan plan=new Plan(seed,events);
        check(plan.count==count&&plan.digest.equals(digest)&&plan.roster.equals(roster),"REASONS_CHANGED");
        original="VERIFIED";
    }
    private void authority(SQLiteDatabase db,CancellationSignal stop){
        if(winner.isEmpty())return;
        var route=RealConsentR24.route(winner);
        try(Cursor c=db.rawQuery("SELECT "+RealConsentR24.COLUMNS+" FROM "+RealConsentR24.TABLE+
                " WHERE target_issue=?",new String[]{target},stop)){
            check(c.moveToFirst()&&bundle.equals(c.getString(1))&&route.name().equals(c.getString(2))&&winner.equals(c.getString(3))
                    &&certificate.equals(c.getString(4))&&roster.equals(c.getString(5))&&at==c.getLong(6),"CONSENT_SELECTION");
            generation=c.getLong(8);consent=c.getString(9);
            check(RealConsentR24.digest(target,bundle,route.name(),winner,certificate,roster,at,c.getString(7),generation,consent)
                    .equals(c.getString(10))&&!c.moveToNext(),"CONSENT_CHANGED");
        }
        String reason=RealConsentR24.original(db,target,bundle,winner,certificate,captured,false);
        check((RealConsentR24.ALLOW.equals(consent)?"":consent).equals(reason),"CONSENT_ORIGINAL");
    }
    private void payment(SQLiteDatabase db,long now,CancellationSignal stop){
        var verdict=TradeHistoryR24.read(db,target);
        if(verdict.state==TradeHistoryR24.State.ABSENT||verdict.state==TradeHistoryR24.State.OTHER){
            try(Cursor c=db.rawQuery("SELECT decision_action,reject_code,pre_draw_frozen,settled,hit_label FROM "+
                    DbHelper.TABLE_R35_SHADOW_OBSERVATION+" WHERE target_issue=?",new String[]{target},stop)){
                if(!c.moveToFirst()){ledger="NO_CANONICAL_FREEZE";return;}
                check(c.getInt(2)==1&&!"BET".equals(c.getString(0)),"CANONICAL_WITHOUT_TRADE");
                ledger=c.getString(0)+"|"+c.getString(1);
                check(!c.moveToNext(),"DUPLICATE_CANONICAL");
            }
            return;
        }
        check(verdict.exact(),"TRADE_ORIGINAL");
        FrozenTradeR24 t=verdict.origin;
        check(t.generation==generation&&winner.equals(t.candidate)&&certificate.equals(t.certificate)
                &&bundle.equals(t.bundle)&&RealConsentR24.ALLOW.equals(consent),"FOREIGN_TRADE");
        long ordinal=TargetIssueResolver.sequenceOrdinalSU1(target);
        var schedule=ExposureReportR24.schedule(db,now,stop);
        var reader=new ExposureRowsR24(db,schedule,ordinal,ordinal,stop);
        Collection<ExposureRowsR24.Period> rows=reader.collect();
        check(rows.size()==1&&schedule.active(ordinal)!=null,"OUTSIDE_DEPLOYMENT");
        var r=rows.iterator().next();
        check(ExposureTotalsR24.verified(r)&&r.proof.equals(t.proof),"UNVERIFIED_TERMINAL");
        trade=t.trade;proof=t.proof;version=t.version;hit=r.hit;feedback=r.feedback;
        if(hit<0)ledger="BET_AWAITING_SETTLEMENT";
        else{
            ledger="SETTLED_EXACT";net=r.pnl;successor=r.next;
            learning=TransferReceiptR24.read(db,t,r.result,now,stop);
        }
    }
    /** Other issuance versions are hints, not an invented preflight. */
    private void unused(SQLiteDatabase db,CancellationSignal stop){
        var seen=new HashSet<String>();
        for(Event e:list)seen.add(HashingSU1.fields(e.candidate,e.certificate));
        try(Cursor c=db.rawQuery("SELECT "+CertificateOriginR24.COLUMNS+" FROM "+CertificateOriginR24.TABLE+
                " WHERE issued_at<? AND (expires_at=0 OR expires_at>?) ORDER BY protocol,candidate_id,issued_at DESC",
                new String[]{""+captured,""+captured},stop)){
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                String candidate=c.getString(5),cert=c.getString(2);
                if(!seen.add(HashingSU1.fields(candidate,cert)))continue;
                CertificateOriginR24.decode(c);
                String why="NO_POOL_ENTRY_PROOF";
                var source=RealConsentR24.route(candidate);
                for(Event e:list)if(e.disposition.equals("ROUTE")&&
                        e.candidate.equals("ROUTE_ONLY_"+(source==RealConsentR24.Route.R31_R27?"R27":source.name()))){
                    why=e.reason;break;
                }
                list.add(new Event(candidate,cert,"ISSUED_ONLY",why));
            }
        }
    }
    public static ArbitrationR24 read(SQLiteDatabase db,String target,long now,CancellationSignal stop){
        return read(db,target,now,stop,true);
    }
    // The export only needs the selected proof and its actual rejections.
    // Keep the optional historical certificate inventory on the interactive page.
    static ArbitrationR24 forReport(SQLiteDatabase db,String target,long now,CancellationSignal stop){
        return read(db,target,now,stop,false);
    }
    private static ArbitrationR24 read(SQLiteDatabase db,String target,long now,CancellationSignal stop,boolean hints){
        check(TargetIssueResolver.isValid(target),"TARGET");
        long revision=FormalCalendarR24.scalar(db,"PRAGMA data_version");
        var original=new ArbitrationR24(target);
        original.choose(db,stop);original.authority(db,stop);original.payment(db,now,stop);
        if(hints)original.unused(db,stop);
        if(revision!=FormalCalendarR24.scalar(db,"PRAGMA data_version"))throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        return original;
    }
    public Map<String,Object> details(){
        var out=new LinkedHashMap<String,Object>();
        out.put("target",target);out.put("receipt",opening);out.put("roster",roster);out.put("pool",original);
        out.put("winner",winner);out.put("certificate",certificate);out.put("dispatch",dispatch);out.put("R27",gate);
        out.put("consent",consent);out.put("generation",generation<0?null:generation);
        out.put("trade",trade<0?null:trade);out.put("ledger",ledger);out.put("proof",proof);
        out.put("formalHit",hit<0?null:hit);out.put("net",net);out.put("feedback",feedback);
        out.put("issuedVersion",version);out.put("successor",successor);out.put("learning",learning);
        out.put("canGrant",false);out.put("columns",Arrays.asList("candidate","certificate","disposition","reason"));
        var records=new ArrayList<List<String>>();
        for(Event e:list)records.add(e.fields());
        out.put("events",records);
        return out;
    }
}
