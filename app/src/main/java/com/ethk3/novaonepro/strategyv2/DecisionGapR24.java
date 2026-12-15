package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/** No retry in the decision critical path. Read and unconfirmed-write faults
 * are carried into the next successful diagnostic transaction on this DB.
 * An unflushed gap is process-local and is labelled as such. */
public final class DecisionGapR24 {
    public static final String READ="COLLECTION_ERROR",WRITE="NOT_CONFIRMED_WRITTEN";
    static final String TABLE="r30_explain_gap_r24";
    static final String DDL="CREATE TABLE IF NOT EXISTS "+TABLE+"(category TEXT PRIMARY KEY,"+
            "events INTEGER NOT NULL,last_id TEXT NOT NULL,issue TEXT NOT NULL,entry TEXT NOT NULL,"+
            "reason TEXT NOT NULL,at INTEGER NOT NULL,last_n INTEGER NOT NULL)";
    private static final Map<SQLiteDatabase,Window> WINDOWS=new WeakHashMap<>();
    static final class Window {
        final String session=UUID.randomUUID().toString();
        final Map<String,Long> confirmed=new LinkedHashMap<>();
        final Map<String,Long> totals=new LinkedHashMap<>();
        final Map<String,Gap> unflushed=new LinkedHashMap<>();
    }
    public static final class Gap {
        final long n,at;
        final String id,issue,entry,category,reason;
        Gap(String id,long n,String issue,String entry,String category,String reason){
            this.id=id;this.n=n;this.issue=issue==null?"":issue;this.entry=entry;this.category=category;
            this.reason=reason;at=System.currentTimeMillis();
        }
    }
    public static synchronized void missed(SQLiteDatabase db,String issue,String entry,String category,Throwable failure){
        if(db==null||(!READ.equals(category)&&!WRITE.equals(category)))return;
        Window w=WINDOWS.get(db);
        if(w==null){w=new Window();WINDOWS.put(db,w);}
        long through=w.totals.getOrDefault(category,0L)+1;
        w.totals.put(category,through);
        w.unflushed.put(category,new Gap(w.session,through,issue,entry,category,
                failure.getClass().getSimpleName()));
    }
    public static synchronized List<Gap> pending(SQLiteDatabase db){
        Window w=WINDOWS.get(db);
        if(w==null||w.unflushed.isEmpty())return Collections.emptyList();
        return new ArrayList<>(w.unflushed.values());
    }
    /** Caller already owns the only writer. A per-process high-water mark
     * handles overlapping collectors and an acknowledgement lost after commit. */
    public static void flush(SQLiteDatabase db,List<Gap> pending){
        if(pending.isEmpty())return;
        if(!db.inTransaction())throw new IllegalStateException("R24_EXPLAIN_GAP_OWNER");
        for(Gap g:pending){
            db.execSQL("INSERT OR IGNORE INTO "+TABLE+" VALUES(?,0,'','','','',0,0)",new Object[]{g.category});
            db.execSQL("UPDATE "+TABLE+" SET events=events+?-CASE WHEN last_id=? THEN last_n ELSE 0 END,"+
                    "last_id=?,issue=?,entry=?,reason=?,at=?,last_n=? WHERE category=? AND (last_id<>? OR last_n<?)",
                    new Object[]{g.n,g.id,g.id,g.issue,g.entry,g.reason,g.at,g.n,g.category,g.id,g.n});
        }
    }
    public static synchronized void acknowledged(SQLiteDatabase db,List<Gap> attempted){
        Window w=WINDOWS.get(db);
        if(w==null)return;
        for(Gap g:attempted){
            Gap last=w.unflushed.get(g.category);
            if(last==null)continue;
            if(!last.id.equals(g.id))continue;
            w.confirmed.put(g.category,Math.max(w.confirmed.getOrDefault(g.category,0L),g.n));
            if(last==g)w.unflushed.remove(g.category);
        }
    }
    static String totalSql(String key){
        if(!READ.equals(key)&&!WRITE.equals(key))throw new IllegalArgumentException();
        return "(SELECT coalesce(sum(events),0) FROM "+TABLE+" WHERE category='"+key+"')";
    }
    /** Bounded output: the old rows remain unclassified and are never
     * dropped from the original hot+archived mismatch totals. */
    static String byRoute(){
        StringBuilder route=new StringBuilder("CASE ");
        for(String r:new String[]{"R958","SU1","SU2","R31_R27","NO_TYPED_PROOF"})
            route.append("WHEN instr(source_json,'\"protocolR24\":\"").append(r).append("\"')>0 THEN '").append(r).append("' ");
        route.append("ELSE 'LEGACY_OR_UNKNOWN' END");
        return "(SELECT group_concat(protocol||'|'||direction||'|'||n,';') FROM (SELECT "+route+
            " AS protocol,CASE WHEN original_allow=explain_allow THEN 'AGREE' WHEN original_allow=1 "+
            "THEN 'ORIGINAL_MORE_PERMISSIVE' ELSE 'ORIGINAL_STRICTER' END AS direction,count(*) AS n "+
            "FROM r30_decision_explain GROUP BY 1,2 ORDER BY 1,2))";
    }
    static Map<String,Object> unpack(Object encoded){
        Map<String,Object> out=new LinkedHashMap<>();
        if(!(encoded instanceof String)||encoded.equals(""))return out;
        for(String row:((String)encoded).split(";")){
            String[] values=row.split("\\|",-1);
            if(values.length!=3||!values[2].matches("[0-9]{1,18}"))continue;
            out.put(values[0]+"."+values[1],Long.parseLong(values[2]));
        }
        return out;
    }
    static Map<String,Object> report(SQLiteDatabase db){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("scope","RETAINED_EXPLANATIONS_ONLY");
        try(Cursor c=db.rawQuery("SELECT "+byRoute(),null)){if(c.moveToFirst())out.put("protocolDirection",unpack(c.getString(0)));}
        if(DecisionExplanationStoreR30.table(db,TABLE)){
            try(Cursor c=db.rawQuery("SELECT category,events,issue,entry,reason,at FROM "+TABLE+" ORDER BY category",null)){
                while(c.moveToNext())out.put(c.getString(0),Arrays.asList(c.getLong(1),c.getString(2),c.getString(3),c.getString(4),c.getLong(5)));
            }
            out.put("counterStatus","SINCE_R24_DIAGNOSTIC_INSTALL");
        }else out.put("counterStatus","UNAVAILABLE_LEGACY");
        Map<String,Object> local=new LinkedHashMap<>();
        synchronized(DecisionGapR24.class){
            Window w=WINDOWS.get(db);
            if(w!=null)for(Gap g:w.unflushed.values())local.put(g.category,g.n-w.confirmed.getOrDefault(g.category,0L));
        }
        out.put("processOnlyAwaitingWrite",local);
        return out;
    }
    private DecisionGapR24(){}
}
