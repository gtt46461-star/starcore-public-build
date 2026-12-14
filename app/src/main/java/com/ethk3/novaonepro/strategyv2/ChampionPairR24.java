package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

/** Observer only. A prior champion is not necessarily a genetic parent.
 * Retrieval never writes to the scoring, certification or REAL paths. */
public final class ChampionPairR24 {
    private ChampionPairR24(){}
    public static final String STEP="R24_CHAMPION_COMPARISON_AUDIT_1";
    static final String TABLE="r24_champion_comparison_attempt";
    static final String SCOPE="PREVIOUS_VS_CURRENT_CHAMPION_ONLY";
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(seq INTEGER PRIMARY KEY AUTOINCREMENT,packet TEXT NOT NULL,"
                +"stage TEXT NOT NULL,segment TEXT NOT NULL,identity_hash TEXT NOT NULL,observed_hash TEXT NOT NULL,"
                +"result TEXT NOT NULL,retry_on TEXT NOT NULL,at_ms INTEGER NOT NULL,source_commit TEXT NOT NULL,"
                +"UNIQUE(packet,stage,segment,result,identity_hash,observed_hash))");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_champion_audit_immutable BEFORE UPDATE ON "+TABLE+
                " BEGIN SELECT RAISE(ABORT,'R24_CHAMPION_AUDIT_IMMUTABLE'); END");
    }
    static boolean table(SQLiteDatabase db,String name){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{name})){
            return c.moveToFirst();
        }
    }
    static void note(SQLiteDatabase db,String packet,String stage,String segment,String hash,String seen,String result,
                     String retry,long at){
        if(!db.inTransaction())throw new IllegalStateException("R24_COMPARISON_WRITER");
        if(!table(db,TABLE))return;
        db.execSQL("INSERT OR IGNORE INTO "+TABLE+"(packet,stage,segment,identity_hash,observed_hash,result,retry_on,at_ms,"
                +"source_commit) VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{packet,stage,segment,hash,seen,result,retry,at,
                com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26});
        // This bounded diagnostic tail is separate from permanent registrations,
        // costs, source events and immutable claims.
        db.execSQL("DELETE FROM "+TABLE+" WHERE seq IN (SELECT seq FROM "+TABLE+
                " ORDER BY seq DESC LIMIT 8 OFFSET 512)");
    }
    static void refused(SQLiteDatabase db,String packet,String result,long at){
        note(db,packet,"REGISTER","","","",result,"NEXT_FROZEN_CONFIRMATION",at);
    }
    static boolean registration(SQLiteDatabase db,String packet,String segment,String payload,String hash,long at){
        boolean inserted;
        try(Cursor changed=db.rawQuery("SELECT changes()",null)){
            inserted=changed.moveToFirst()&&changed.getLong(0)==1;
        }
        String seen="",verdict="REGISTRATION_NOT_WRITTEN";
        try(Cursor c=db.rawQuery("SELECT packet_key,registration_json,registration_hash,registered_at"
                +" FROM r31_improvement_registration WHERE segment_key=?",new String[]{segment})){
            if(c.moveToFirst()){
                seen=c.getString(2);
                if(!sha256(c.getString(1)).equals(seen))verdict="STORED_HASH_CONFLICT";
                else if(!packet.equals(c.getString(0)))verdict="SEGMENT_OCCUPIED";
                else if(!payload.equals(c.getString(1))||!hash.equals(seen)||at!=c.getLong(3))
                    verdict="PACKET_ALREADY_REGISTERED";
                else verdict=inserted?"REGISTERED":"EXACT_RETRY";
            }
        }
        note(db,packet,"REGISTER",segment,hash,seen,verdict,
                "REGISTERED".equals(verdict)?"OBSERVER_SLOT":"NEXT_FROZEN_CONFIRMATION",at);
        return "REGISTERED".equals(verdict);
    }
    static String observationTime(long opening,long known,long first,long second,long asOf){
        if(opening<=0||known<=0)return "DRAW_TIME_OR_ORIGINAL_UNKNOWN";
        if(known<opening)return "RESULT_KNOWN_BEFORE_OPEN";
        if(known>asOf)return "OUTCOME_CLOCK_AFTER_OBSERVATION";
        if(first<=0||second<=0)return "ORIGINAL_NOT_SETTLED";
        if(first<known||second<known)return "SETTLED_BEFORE_KNOWN";
        if(first>asOf||second>asOf)return "SETTLEMENT_AFTER_OBSERVATION";
        return null;
    }
    static long fence(SQLiteDatabase db){
        if(!ResearchSourceJournalR31.readySchemaR31(db))return -1;
        try(Cursor c=db.rawQuery("SELECT coalesce(max(event_seq),0) FROM r31_source_event",null)){
            return c.moveToFirst()?c.getLong(0):-1L;
        }
    }
    static long correction(SQLiteDatabase db,long after,long from,long to){
        if(after<0||from<0||to<from||to-from>=ImprovementStoreR31.WINDOW||fence(db)<after)return -1;
        // Use the original append-only journal. Later draws outside this
        // calendar cannot invalidate the claim. An old value moving out of
        // the calendar must invalidate it even if the new ordinal is outside.
        // Probe the existing per-operation range indexes. Avoid walking
        // every intervening draw for each claim displayed on the research page.
        String[] args={""+after,""+from,""+to,""+after,""+from,""+to,""+after,""+from,""+to};
        String ops="operation IN ('INSERT','DELETE','UPDATE','IMPORT_INSERT','IMPORT_REPLACE')";
        try(Cursor c=db.rawQuery("SELECT min(seq) FROM (SELECT min(event_seq) seq FROM r31_source_event"
                +" WHERE "+ops+" AND event_seq>? AND old_ordinal BETWEEN ? AND ?"
                +" UNION ALL SELECT min(event_seq) FROM r31_source_event WHERE "+ops
                +" AND event_seq>? AND new_ordinal BETWEEN ? AND ?"
                +" UNION ALL SELECT min(e.event_seq) FROM r31_source_event e WHERE e.event_seq>?"
                +" AND e.operation IN ('IMPORT_INSERT','IMPORT_REPLACE') AND EXISTS(SELECT 1 FROM r31_source_member m"
                +" WHERE m.member_set=e.member_set AND m.operation IN ('INSERT','REPLACE') AND m.ordinal BETWEEN ? AND ?))",args)){
            return c.moveToFirst()&&!c.isNull(0)?c.getLong(0):0L;
        }
    }
    static void project(SQLiteDatabase db,Map<String,Object> out,Map<String,Object> claim){
        out.put("comparisonScope",SCOPE);
        out.put("genealogicalImprovementVerified",false);out.put("eligibleForQ06",false);
        Object start=claim.get("windowFrom"),stop=claim.get("windowTo"),seq=claim.get("sourceFenceR24");
        long changed=-1;
        if(start instanceof Number&&stop instanceof Number&&seq instanceof Number&&SCOPE.equals(claim.get("comparisonScope"))){
            changed=correction(db,((Number)seq).longValue(),((Number)start).longValue(),((Number)stop).longValue());
        }
        if(changed==0){
            Object hash=claim.get("registrationHash");
            boolean bound=false;
            if(hash instanceof String&&table(db,"r31_improvement_registration")){
                try(Cursor c=db.rawQuery("SELECT registration_json FROM r31_improvement_registration WHERE registration_hash=? AND window_from=? AND window_to=?",
                        new String[]{(String)hash,start.toString(),stop.toString()})){
                    bound=c.moveToFirst()&&ImprovementStoreR31.registrationIsBound(db,c.getString(0),(String)hash);
                }
            }
            if(!bound){
                out.put("recordedStatus",out.get("status"));out.put("status","UNVERIFIED_PAIRED_INPUT");
            }
        }
        if(changed!=0){
            out.put("recordedStatus",out.get("status"));
            out.put("status",changed<0?"UNVERIFIED_SOURCE_HISTORY":"INVALIDATED_SOURCE_EVENT");
            if(changed>0)out.put("invalidatingEventSeq",changed);
        }
        out.put("sourceCheck",changed<0?"UNKNOWN":changed==0?"NO_LATER_JOURNALED_CHANGE":"CHANGED");
    }
    static void report(SQLiteDatabase db,Map<String,Object> out){
        if(!table(db,TABLE))return;
        List<Map<String,Object>> rows=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT packet,stage,segment,identity_hash,observed_hash,result,retry_on,at_ms,source_commit"
                +" FROM "+TABLE+" ORDER BY seq DESC LIMIT 24",null)){
            while(c.moveToNext()){
                Map<String,Object> row=new LinkedHashMap<>();
                for(int j=0;j<c.getColumnCount();j++){
                    if(j==7)row.put(c.getColumnName(j),c.getLong(j));
                    else row.put(c.getColumnName(j),c.getString(j));
                }
                rows.add(row);
            }
        }
        out.put("recentChampionObservations",rows);
    }
}
