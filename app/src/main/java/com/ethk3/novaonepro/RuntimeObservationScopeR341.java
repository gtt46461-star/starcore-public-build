package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Identifies the exact observation owner and, when available, the immutable SQL image. */
public final class RuntimeObservationScopeR341 {
    static final String DATABASE = "r341_observation_database";
    static final String EVENT_SCOPE = "r341_runtime_event_scope";
    static final String UNRESOLVED = "UNRESOLVED";
    static final String LEGACY_UNSCOPED = "LEGACY_UNSCOPED";
    private static final Map<SQLiteDatabase, String> KNOWN_DATABASES = new WeakHashMap<>();

    public enum Kind { PROCESS_SAMPLE, SQL_SNAPSHOT }

    public interface Clock {
        long wall();
        long monotonic();
    }

    public static final Clock SYSTEM = new Clock() {
        @Override public long wall() { return TimeSourceR811.wallNowMs(); }
        @Override public long monotonic() { return TimeSourceR811.monoNowMs(); }
    };

    public final String releaseId;
    public final String sourceCommit;
    public final String processEpoch;
    public final String bootId;
    public final String databaseIdentity;
    public final Kind scopeKind;
    public final long sampleWallAt;
    public final long sampleMonoAt;
    public final String sqlWatermark;

    RuntimeObservationScopeR341(String releaseId, String sourceCommit, String processEpoch,
            String bootId, String databaseIdentity, long wall, long monotonic, String sqlWatermark) {
        this.releaseId = releaseId;
        this.sourceCommit = sourceCommit;
        this.processEpoch = processEpoch;
        this.bootId = bootId;
        this.databaseIdentity = databaseIdentity;
        this.sampleWallAt = wall;
        this.sampleMonoAt = monotonic;
        this.sqlWatermark = sqlWatermark;
        this.scopeKind = sqlWatermark == null ? Kind.PROCESS_SAMPLE : Kind.SQL_SNAPSHOT;
    }

    public static RuntimeObservationScopeR341 capture(Context context, String databaseIdentity,
            String sqlWatermark, Clock clock) {
        return capture(databaseIdentity, sqlWatermark, clock);
    }

    static RuntimeObservationScopeR341 capture(String databaseIdentity, String sqlWatermark, Clock clock) {
        if (sqlWatermark != null && !sqlWatermark.matches("[a-f0-9]{64}")) {
            throw new IllegalArgumentException("R341_SNAPSHOT_HASH_REQUIRED");
        }
        return new RuntimeObservationScopeR341(ReleaseManifestR926.MANIFEST_SHA256,
                SourceManifestR815.observationSourceCommit(), ProcessBootIdentityR906.id(),
                IssueTimelineWriterR30.bootId(), knownOrUnresolved(databaseIdentity),
                clock.wall(), clock.monotonic(), sqlWatermark);
    }

    static String knownOrUnresolved(String value) {
        return value == null || value.isEmpty() ? UNRESOLVED : value;
    }

    public boolean identified() {
        return sourceCommit != null && sourceCommit.matches("[a-f0-9]{40}")
                && releaseId != null && releaseId.matches("[a-f0-9]{64}")
                && !unknown(databaseIdentity) && !unknown(bootId) && !unknown(processEpoch)
                && sampleWallAt > 0 && sampleMonoAt >= 0;
    }

    private static boolean unknown(String value) {
        return value == null || value.isEmpty() || UNRESOLVED.equals(value) || LEGACY_UNSCOPED.equals(value);
    }

    /** Ordered comparison only. A heartbeat and a report may be shown together as separate observations. */
    public String validateJoin(RuntimeObservationScopeR341 later) {
        if (later == null || !identified() || !later.identified()) return "IDENTITY_UNAVAILABLE";
        if (!databaseIdentity.equals(later.databaseIdentity)) return "DATABASE_CHANGED";
        if (!releaseId.equals(later.releaseId) || !sourceCommit.equals(later.sourceCommit)) return "RELEASE_CHANGED";
        if (!bootId.equals(later.bootId)) return "BOOT_CHANGED";
        if (later.sampleMonoAt < sampleMonoAt || later.sampleWallAt < sampleWallAt) return "CLOCK_ORDER_UNVERIFIED";
        if (scopeKind != later.scopeKind) return "SNAPSHOT_AND_PROCESS_SAMPLE_DIFFER";
        if (scopeKind == Kind.SQL_SNAPSHOT) {
            return sqlWatermark.equals(later.sqlWatermark) ? "COMPATIBLE" : "SQL_WATERMARK_CHANGED";
        }
        return processEpoch.equals(later.processEpoch) ? "COMPATIBLE" : "PROCESS_CHANGED";
    }

    public Map<String, Object> exportEnvelope() {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("schema", "R341_RUNTIME_SCOPE_1");
        values.put("releaseId", releaseId);
        values.put("sourceCommit", sourceCommit);
        values.put("processEpoch", processEpoch);
        values.put("bootId", bootId);
        values.put("databaseIdentity", databaseIdentity);
        values.put("sampleWallAt", sampleWallAt);
        values.put("sampleMonoAt", sampleMonoAt);
        values.put("sqlWatermark", sqlWatermark);
        values.put("scopeKind", scopeKind.name());
        return values;
    }

    static Map<String,Object> businessReceiptsR344(SQLiteDatabase db,String mainScope,String businessScope,
                                                   boolean enabled,RuntimeObservationScopeR341 observer) {
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("status",enabled?"UNKNOWN_MAIN_OWNER_SCOPE":"STOPPED_BY_USER");
        if(!enabled)return result;
        RuntimeObservationScopeR341 start, sample;
        try{
            start=decodeProcessScopeR344(mainScope);
            sample=decodeProcessScopeR344(businessScope);
        }catch(IllegalArgumentException | ClassCastException unavailable){
            return result;
        }
        // This snapshot is captured by the process which owns the
        // business heartbeat. A PID or boot alone can span several services.
        if(!sample.identified() || !start.identified() || observer==null || unknown(observer.bootId)
                ||!sample.processEpoch.equals(observer.processEpoch)
                ||!sample.databaseIdentity.equals(start.databaseIdentity)
                ||(!unknown(observer.databaseIdentity)&&!sample.databaseIdentity.equals(observer.databaseIdentity))
                ||start.sampleWallAt>sample.sampleWallAt||sample.sampleWallAt>observer.sampleWallAt
                || !sample.databaseIdentity.equals(databaseIdentity(db))
                || !sample.bootId.equals(observer.bootId) || !sample.sourceCommit.equals(observer.sourceCommit)
                || !sample.releaseId.equals(observer.releaseId) || !sample.processEpoch.equals(start.processEpoch)
                || !sample.bootId.equals(start.bootId) || !sample.releaseId.equals(start.releaseId)
                || !sample.sourceCommit.equals(start.sourceCommit) || start.sampleMonoAt<0
                || start.sampleMonoAt>sample.sampleMonoAt || sample.sampleMonoAt>observer.sampleMonoAt)return result;
        result.put("mainOwner",sample.exportEnvelope());
        result.put("fromElapsedMs",start.sampleMonoAt);
        result.put("toElapsedMs",observer.sampleMonoAt);
        String[] scope={sample.databaseIdentity,sample.releaseId,sample.sourceCommit,sample.processEpoch,
                sample.bootId,Long.toString(start.sampleMonoAt),Long.toString(observer.sampleMonoAt),
                ReleaseManifestR926.GAME_CODE};
        String sql="SELECT e.target_issue,e.event_type,e.stage,e.event_id,e.payload_hash,s.sample_mono_at"
                +" FROM "+EVENT_SCOPE+" s JOIN "+RuntimeEventLedgerR926.TABLE_EVENT+" e ON e.event_id=s.event_id"
                +" WHERE s.database_identity=? AND s.release_id=? AND s.source_commit=? AND s.process_epoch=?"
                +" AND s.boot_id=? AND s.sample_mono_at>=? AND s.sample_mono_at<=? AND e.game_code=?"
                +" AND ((e.event_type='FETCH_CANONICAL_BINDING_R82' AND e.stage='DRAW_COMMIT_LINKED')"
                +" OR (e.event_type='CANONICAL' AND e.stage='CANONICAL_COMMITTED')"
                +" OR e.event_type='SETTLED') ORDER BY s.sample_mono_at DESC,e.seq DESC LIMIT 121";
        java.util.List<Map<String,Object>> receipts=new java.util.ArrayList<>();
        boolean truncated=false;
        int inspected=0,unreadable=0;
        try(Cursor rows=db.rawQuery(sql,scope)){
            while(rows.moveToNext()){
                if(inspected++==120){truncated=true;break;}
                String issue=rows.getString(0), id=rows.getString(3), hash=rows.getString(4);
                if(!TargetIssueResolver.isValid(issue) || !Batch2ContractCoreR926.isSha256(id)
                        || !Batch2ContractCoreR926.isSha256(hash)){unreadable++;continue;}
                Map<String,Object> row=new LinkedHashMap<>();
                row.put("issue",issue);row.put("event",rows.getString(1));row.put("stage",rows.getString(2));
                row.put("eventId",id);row.put("payloadSha256",hash);row.put("elapsedMs",rows.getLong(5));
                receipts.add(row);
            }
        }catch(SQLiteException unavailable){
            result.put("status","UNKNOWN_RECEIPT_READ:"+unavailable.getClass().getSimpleName());
            return result;
        }
        result.put("status",receipts.isEmpty()?"NO_SCOPED_BUSINESS_RECEIPTS":"SCOPED_BUSINESS_RECEIPTS_OBSERVED");
        result.put("receipts",receipts);
        result.put("truncated",truncated);
        result.put("unreadableReceipts",unreadable);
        result.put("activityVisibility","NOT_OBSERVED_BY_DATABASE_READER");
        return result;
    }

    static String bindProcessStartR35(String encoded,RuntimeObservationScopeR341 sample){
        if(sample==null||!sample.identified()||sample.sqlWatermark!=null)return null;
        try{
            RuntimeObservationScopeR341 start=decodeProcessScopeR344(encoded);
            if(!UNRESOLVED.equals(start.databaseIdentity)||!sample.processEpoch.equals(start.processEpoch)
                    ||!sample.releaseId.equals(start.releaseId)||!sample.sourceCommit.equals(start.sourceCommit)
                    ||!sample.bootId.equals(start.bootId)||start.sampleWallAt<=0||start.sampleWallAt>sample.sampleWallAt
                    ||start.sampleMonoAt<0||start.sampleMonoAt>sample.sampleMonoAt)return null;
            Map<String,Object> bound=start.exportEnvelope();
            bound.put("databaseIdentity",sample.databaseIdentity);
            return com.ethk3.novaonepro.strategyv2.JsonR27.write(bound);
        }catch(IllegalArgumentException|ClassCastException invalid){return null;}
    }

    private static RuntimeObservationScopeR341 decodeProcessScopeR344(String encoded) {
        Object parsed=com.ethk3.novaonepro.strategyv2.JsonR27.parse(encoded);
        if(!(parsed instanceof Map))throw new IllegalArgumentException("R344_BACKGROUND_PROCESS_SCOPE");
        Map<?,?> row=(Map<?,?>)parsed;
        if(!"R341_RUNTIME_SCOPE_1".equals(row.get("schema")) || !"PROCESS_SAMPLE".equals(row.get("scopeKind"))
                || !(row.get("sampleWallAt") instanceof Long) || !(row.get("sampleMonoAt") instanceof Long))
            throw new IllegalArgumentException("R344_BACKGROUND_PROCESS_SCOPE");
        return new RuntimeObservationScopeR341((String)row.get("releaseId"), (String)row.get("sourceCommit"),
                (String)row.get("processEpoch"),(String)row.get("bootId"),(String)row.get("databaseIdentity"),
                (Long)row.get("sampleWallAt"),(Long)row.get("sampleMonoAt"),null);
    }

    /** The bounded app recorder receives both handled and uncaught exceptions. Its rows cannot supply a fatal rate. */
    Map<String,Object> appFailureWindowR344(Map<String,?> prefs,int pid) {
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("scope",exportEnvelope());
        result.put("observerPid",pid);
        result.put("windowStartElapsedMs",Math.max(0L,sampleMonoAt-600000L));
        result.put("windowEndElapsedMs",sampleMonoAt);
        result.put("fatalCrashCount",null);
        result.put("coverage24h","NOT_OBSERVED");
        result.put("coverage72h","NOT_OBSERVED");
        Object index=prefs.get("r342_timestamped_events");
        if(!(index instanceof String) || unknown(bootId) || unknown(processEpoch)
                || sourceCommit==null || !sourceCommit.matches("[a-f0-9]{40}")
                || releaseId==null || !releaseId.matches("[a-f0-9]{64}") || sampleMonoAt<0 || pid<=0){
            result.put("status","UNKNOWN_INDEX_OR_PROCESS_SCOPE");
            return result;
        }
        java.util.List<?> rows;
        try{
            Object parsed=com.ethk3.novaonepro.strategyv2.JsonR27.parse((String)index);
            if(!(parsed instanceof java.util.List) || ((java.util.List<?>)parsed).size()>64)
                throw new IllegalArgumentException("APP_EVENT_INDEX");
            rows=(java.util.List<?>)parsed;
        }catch(RuntimeException invalid){
            result.put("status","UNKNOWN_DAMAGED_INDEX");
            return result;
        }
        java.util.List<Object> locators=new java.util.ArrayList<>();
        int foreign=0,outside=0,unresolved=0;
        for(Object record:rows){
            if(!(record instanceof Map)){unresolved++;continue;}
            Map<?,?> row=(Map<?,?>)record;
            if(!(row.get("release") instanceof String) || !(row.get("sourceCommit") instanceof String)
                    || !(row.get("processEpoch") instanceof String) || !(row.get("bootId") instanceof String)
                    || !(row.get("pid") instanceof Number)){unresolved++;continue;}
            if(!releaseId.equals(row.get("release")) || !sourceCommit.equals(row.get("sourceCommit"))
                    || !bootId.equals(row.get("bootId")) || !processEpoch.equals(row.get("processEpoch"))
                    || ((Number)row.get("pid")).longValue()!=pid){foreign++;continue;}
            if(!(row.get("elapsedMs") instanceof Number) || !(row.get("wallMs") instanceof Number)
                    || !(row.get("stage") instanceof String) || !(row.get("kind") instanceof String)
                    || !(row.get("stackPrefixSha256") instanceof String)
                    || !((String)row.get("stackPrefixSha256")).matches("[0-9a-f]{64}")){unresolved++;continue;}
            long at=((Number)row.get("elapsedMs")).longValue();
            if(at<0 || at>sampleMonoAt){unresolved++;continue;}
            if(sampleMonoAt-at>600000L){outside++;continue;}
            Map<String,Object> locator=new LinkedHashMap<>();
            for(String key:new String[]{"elapsedMs","wallMs","stage","kind","stackPrefixSha256"})locator.put(key,row.get(key));
            locators.add(locator);
        }
        result.put("status","BOUNDED_RECORDED_APP_EVENTS");
        result.put("indexSha256",V51ChecksumEngine.sha256((String)index));
        result.put("matchingAppEvents",locators.size());result.put("originalLocators",locators);
        result.put("foreignScopeEntries",foreign);result.put("outsideWindowEntries",outside);
        result.put("unresolvedEntries",unresolved);result.put("retainedIndexEntries",rows.size());
        result.put("lastUnindexedOomAt",prefs.get("r342_oom_unindexed_wall"));
        result.put("lastIndexWriteFailureAt",prefs.get("r342_index_append_failed_at"));
        return result;
    }

    static String checkedBusinessScope(String raw) {
        Object parsed = com.ethk3.novaonepro.strategyv2.JsonR27.parse(raw);
        if (!(parsed instanceof Map)) throw new IllegalArgumentException("BUSINESS_SCOPE_INVALID");
        Map<?,?> scope = (Map<?,?>) parsed;
        if (!"R341_RUNTIME_SCOPE_1".equals(scope.get("schema")) ||
                !"PROCESS_SAMPLE".equals(scope.get("scopeKind"))) throw new IllegalArgumentException("BUSINESS_SCOPE_FORMAT");
        for (String key : new String[]{"releaseId","sourceCommit","bootId","databaseIdentity","processEpoch"}) {
            Object value = scope.get(key);
            if (!(value instanceof String) || unknown((String)value)) throw new IllegalArgumentException("BUSINESS_SCOPE_UNAVAILABLE:"+key);
        }
        if (!((String)scope.get("sourceCommit")).matches("[0-9a-f]{40}") ||
                !((String)scope.get("releaseId")).matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("BUSINESS_SCOPE_IDENTITY");
        for (String key : new String[]{"sampleWallAt","sampleMonoAt"}) {
            Object time = scope.get(key);
            if (!(time instanceof Number) || ((Number)time).longValue() < ("sampleWallAt".equals(key) ? 1 : 0))
                throw new IllegalArgumentException("BUSINESS_SCOPE_CLOCK:"+key);
        }
        return raw;
    }

    static void installWithinTransaction(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R341_SCOPE_MIGRATION_WRITER");
        db.execSQL("CREATE TABLE IF NOT EXISTS " + DATABASE
                + "(singleton INTEGER PRIMARY KEY CHECK(singleton=1), identity TEXT NOT NULL)");
        db.execSQL("INSERT OR IGNORE INTO " + DATABASE + " VALUES(1,?)",
                new Object[]{java.util.UUID.randomUUID().toString()});
        db.execSQL("CREATE TABLE IF NOT EXISTS " + EVENT_SCOPE
                + "(event_id TEXT PRIMARY KEY,release_id TEXT NOT NULL,source_commit TEXT NOT NULL,"
                + "process_epoch TEXT NOT NULL,boot_id TEXT NOT NULL,database_identity TEXT NOT NULL,"
                + "sample_mono_at INTEGER NOT NULL,sample_wall_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r341_observation_release ON " + EVENT_SCOPE
                + "(release_id,source_commit,database_identity,sample_wall_at)");
    }

    /** Live handles can be reused; a report's independently opened immutable handle reads its own identity. */
    public static String databaseIdentity(SQLiteDatabase db) {
        if (db == null) return UNRESOLVED;
        synchronized (KNOWN_DATABASES) {
            String cached = KNOWN_DATABASES.get(db);
            if (cached != null) return cached;
        }
        try (Cursor row = db.rawQuery("SELECT identity FROM " + DATABASE + " WHERE singleton=1", null)) {
            if (!row.moveToFirst()) return UNRESOLVED;
            String id = row.getString(0);
            if (id == null || !id.matches("[a-f0-9-]{36}")) return UNRESOLVED;
            synchronized (KNOWN_DATABASES) {
                KNOWN_DATABASES.put(db, id);
            }
            return id;
        } catch (SQLiteException failure) {
            if (failure.getMessage() != null && failure.getMessage().contains("no such table: " + DATABASE)) {
                return UNRESOLVED;
            }
            throw failure;
        }
    }
}
