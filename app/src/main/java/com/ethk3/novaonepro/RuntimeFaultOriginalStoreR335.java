package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Looper;
import android.system.Os;
import android.system.OsConstants;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

/** One byte-verified writer original or closed producer revision per maintenance slice. */
public final class RuntimeFaultOriginalStoreR335 implements RuntimeFaultArchiveB01.Worker {
    public static final String DOMAIN="RESEARCH_R335_FAULT_ORIGINAL",DIRECTORY="r335-fault-originals";
    public static final String OVERFLOW_OPERATION = "R335_FAULT_ARCHIVE_OVERFLOW";
    public static final String[] OBJECTS={"r335_fault_original","r335_fault_original_order","r335_fault_original_no_update","r335_fault_original_no_delete","r335_fault_archive_work"};
    public static final String[] DDL={
        "CREATE TABLE IF NOT EXISTS r335_fault_original(event_id TEXT PRIMARY KEY,original_hash TEXT NOT NULL UNIQUE,original_bytes INTEGER NOT NULL CHECK(original_bytes>0 AND original_bytes<=65536),codec TEXT NOT NULL,relative_path TEXT NOT NULL,owner_epoch TEXT NOT NULL,task_id TEXT NOT NULL,category TEXT NOT NULL,last_wall_ms INTEGER NOT NULL,receipt_key TEXT NOT NULL UNIQUE,release_hash TEXT NOT NULL,archived_at INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS r335_fault_original_order ON r335_fault_original(last_wall_ms,event_id)",
        "CREATE TRIGGER IF NOT EXISTS r335_fault_original_no_update BEFORE UPDATE ON r335_fault_original BEGIN SELECT RAISE(ABORT,'R335_FAULT_ORIGINAL_IMMUTABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS r335_fault_original_no_delete BEFORE DELETE ON r335_fault_original BEGIN SELECT RAISE(ABORT,'R335_FAULT_ORIGINAL_PRESERVED'); END",
        "CREATE TABLE IF NOT EXISTS r335_fault_archive_work(singleton INTEGER PRIMARY KEY CHECK(singleton=1),revision INTEGER NOT NULL,after_event TEXT NOT NULL,selected_event TEXT NOT NULL,selected_hash TEXT NOT NULL,stage TEXT NOT NULL,owner_epoch TEXT NOT NULL,fence INTEGER NOT NULL,updated_at INTEGER NOT NULL)"
    };
    private static final String LOCATOR_COLUMNS="event_id,original_hash,original_bytes,codec,relative_path,owner_epoch,task_id,category,last_wall_ms,receipt_key,release_hash,archived_at";
    private static final String WORK_COLUMNS="singleton,revision,after_event,selected_event,selected_hash,stage,owner_epoch,fence,updated_at";
    private static final String SELECT_ORIGINAL=originalSelect();
    private static final long ROWS_TARGET=1024,BYTES_TARGET=2L*1024*1024;
    private static final String AUDIT_KEY="r342_fault_original_audit";
    private static volatile String lastDetail="STARTUP_SCAN";

    public static void ensureSchema(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException("R335_FAULT_MIGRATION_OWNER_REQUIRED");
        for(String sql:DDL)db.execSQL(sql);
        db.execSQL("INSERT OR IGNORE INTO r335_fault_archive_work VALUES(1,0,'','','','IDLE','',0,0)");
        requireReady(db);
    }
    public static boolean ready(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE name IN ('r335_fault_original','r335_fault_original_order','r335_fault_original_no_update','r335_fault_original_no_delete','r335_fault_archive_work')",null)){
            return c.moveToFirst()&&c.getLong(0)==OBJECTS.length;
        }
    }
    private static void requireReady(SQLiteDatabase db){
        DatabaseCoordinator.requireSchemaObjectsR31(db,DOMAIN,new String[][]{
            {"r31_runtime_fault",FaultOriginalCodecR335.COLUMNS},{"r335_fault_original",LOCATOR_COLUMNS},
            {"r335_fault_archive_work",WORK_COLUMNS},{"r31_commit_receipt","commit_key,payload_hash,operation,task_id,owner_epoch,fence,input_snapshot,chunk_seq,operator_version,committed_at"}},new String[0][]);
    }
    private static String originalSelect(){
        StringJoiner out=new StringJoiner(",","SELECT "," FROM r31_runtime_fault WHERE event_id=?");
        for(String name:FaultOriginalCodecR335.NAMES){out.add("typeof("+name+")");out.add("CASE WHEN typeof("+name+")='text' THEN CAST("+name+" AS BLOB) ELSE "+name+" END");}
        return out.toString();
    }
    public static byte[] hot(SQLiteDatabase db,String event)throws IOException {
        try(Cursor c=db.rawQuery(SELECT_ORIGINAL,new String[]{event})){
            if(!c.moveToFirst())return null;
            FaultOriginalCodecR335.Cell[] cells=new FaultOriginalCodecR335.Cell[FaultOriginalCodecR335.NAMES.length];
            for(int i=0;i<cells.length;i++){
                String type=c.getString(i*2);int column=i*2+1;char tag;byte[] raw;
                switch(type){
                    case "null":tag='N';raw=new byte[0];break;
                    case "integer":tag='I';raw=ByteBuffer.allocate(8).putLong(c.getLong(column)).array();break;
                    case "real":tag='F';raw=ByteBuffer.allocate(8).putLong(Double.doubleToRawLongBits(c.getDouble(column))).array();break;
                    case "text":tag='T';raw=c.getBlob(column);break;
                    case "blob":tag='B';raw=c.getBlob(column);break;
                    default:throw new IOException("R335_FAULT_UNKNOWN_SQL_TYPE");
                }
                cells[i]=new FaultOriginalCodecR335.Cell(tag,raw);
            }
            return FaultOriginalCodecR335.encode(cells);
        }
    }
    private static long scalar(SQLiteDatabase db,String sql,String...args){try(Cursor c=db.rawQuery(sql,args)){if(!c.moveToFirst())throw new IllegalStateException("R335_FAULT_QUERY_EMPTY");return c.getLong(0);}}
    private static boolean independent(byte[] body)throws IOException {
        Map<String,Object> v=FaultOriginalCodecR335.values(body);Object event=v.get("event_id");
        return event instanceof String&&((String)event).matches("[0-9a-f]{64}")
            &&"WRITER_HOLD".equals(v.get("category"))&&"WRITER_UNLOCKED".equals(v.get("phase"))
            &&event.equals(v.get("root_fingerprint"))&&Long.valueOf(1).equals(v.get("occurrences"))
            &&Objects.equals(v.get("first_wall_ms"),v.get("last_wall_ms"))
            &&Objects.equals(v.get("first_elapsed_ms"),v.get("last_elapsed_ms"))
            &&Objects.equals(v.get("cause_chain_json"),v.get("last_cause_chain_json"))
            &&"NOT_CAPTURED_NO_BUSINESS_THROWABLE".equals(v.get("stack"))
            &&Objects.equals(v.get("stack"),v.get("last_stack"))
            &&Objects.equals(v.get("stack_hash"),v.get("last_stack_hash"));
    }
    /** Follow only the exact immutable archive receipts of this producer's original event key. */
    public static String taskFaultRevision(SQLiteDatabase db,String task,String owner,String fingerprint,long minute){
        String event=StatsR27.sha256(task+"|"+owner+"|"+fingerprint+"|"+minute);
        if(!hasTable(db,"r335_fault_original"))return event;
        for(int revision=0;revision<64;revision++){
            try(Cursor c=db.rawQuery("SELECT original_hash,original_bytes,receipt_key FROM r335_fault_original WHERE event_id=?",new String[]{event})){
                if(!c.moveToFirst())return event;
                String hash=c.getString(0);
                try{requireLocatorReceipt(db,event,hash,c.getLong(1),c.getString(2));}
                catch(IOException invalid){throw new IllegalStateException("R344_MUTABLE_REVISION_RECEIPT",invalid);}
                event=StatsR27.sha256("R344_TASK_FAULT_NEXT|"+event+"|"+hash);
            }
        }
        throw new IllegalStateException("R344_MUTABLE_REVISION_CHAIN_BOUND");
    }

    private static boolean canSeal(SQLiteDatabase db,byte[] body,long now)throws IOException {
        if(independent(body))return true;
        Map<String,Object> row=FaultOriginalCodecR335.values(body);
        Object fingerprint=row.get("root_fingerprint"),minute=row.get("minute_bucket");
        if(!(fingerprint instanceof String)||!((String)fingerprint).matches("[a-f0-9]{64}")||!(minute instanceof Long))return false;
        long bucket=(Long)minute;
        if(bucket<0||bucket>=Math.floorDiv(now,60000L)
                ||!(row.get("occurrences") instanceof Long)||(Long)row.get("occurrences")<1
                ||!(row.get("first_wall_ms") instanceof Long)||!(row.get("last_wall_ms") instanceof Long)
                ||Math.floorDiv((Long)row.get("first_wall_ms"),60000L)!=bucket
                ||Math.floorDiv((Long)row.get("last_wall_ms"),60000L)!=bucket)return false;
        if(!(row.get("stack") instanceof String)||!(row.get("last_stack") instanceof String)
                ||!StatsR27.sha256((String)row.get("stack")).equals(row.get("stack_hash"))
                ||!StatsR27.sha256((String)row.get("last_stack")).equals(row.get("last_stack_hash")))return false;
        return row.get("event_id").equals(taskFaultRevision(db,(String)row.get("task_id"),
                (String)row.get("owner_epoch"),(String)fingerprint,bucket));
    }
    private static final class Work {
        long revision,fence;String after,event,hash,stage,owner;
    }
    private static Work work(SQLiteDatabase db){try(Cursor c=db.rawQuery("SELECT revision,after_event,selected_event,selected_hash,stage,owner_epoch,fence FROM r335_fault_archive_work WHERE singleton=1",null)){
        if(!c.moveToFirst())throw new IllegalStateException("R335_FAULT_WORK_MISSING");Work w=new Work();w.revision=c.getLong(0);w.after=c.getString(1);w.event=c.getString(2);w.hash=c.getString(3);w.stage=c.getString(4);w.owner=c.getString(5);w.fence=c.getLong(6);return w;
    }}
    private static DatabaseCoordinator.WriteContext context(String op){return DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.RESEARCH_CONTROL,op)
        .withWorkload(1,65536,5,0,true).withDeadlineMonoMs(TimeSourceR811.monoNowMs()+20L);}
    private static boolean cancelled(long deadline){return Thread.currentThread().isInterrupted()||android.os.SystemClock.elapsedRealtime()>=deadline||RealtimePressureGateR811.hasActiveCriticalWork();}
    private static RuntimeFaultArchiveB01.Page retain(RuntimeFaultArchiveB01.State state,String detail){lastDetail=detail;return RuntimeFaultArchiveB01.Page.retain(state);}

    /** Store a pending independent writer observation when the protected hot table
     * has no room. Its producer retains the durable outbox until the batch reads back. */
    public static void sealWriterOverflow(DbStore store, Object[] row) throws IOException {
        Context app = store.contextForR26();
        SQLiteDatabase db = store.readable();
        if (!mainProcess(app) || db.inTransaction() || row.length != FaultOriginalCodecR335.NAMES.length)
            throw new IOException("R335_FAULT_OVERFLOW_OWNER");
        requireReady(db);
        FaultOriginalCodecR335.Cell[] cells = new FaultOriginalCodecR335.Cell[row.length];
        for (int i = 0; i < row.length; i++) {
            Object value = row[i];
            if (value == null) cells[i] = new FaultOriginalCodecR335.Cell('N', new byte[0]);
            else if (value instanceof Long || value instanceof Integer) cells[i] = new FaultOriginalCodecR335.Cell('I',
                    ByteBuffer.allocate(Long.SIZE / Byte.SIZE).putLong(((Number) value).longValue()).array());
            else if (value instanceof String) cells[i] = new FaultOriginalCodecR335.Cell('T',
                    ((String) value).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            else throw new IOException("R335_FAULT_OVERFLOW_CELL");
        }
        byte[] body = FaultOriginalCodecR335.encode(cells);
        if (!independent(body)) throw new IOException("R335_FAULT_OVERFLOW_NOT_INDEPENDENT");
        Map<String, Object> values = FaultOriginalCodecR335.values(body);
        String event = (String) values.get("event_id"), owner = (String) values.get("owner_epoch");
        String hash = FaultOriginalCodecR335.sha256(body);
        String key = "R335_FAULT_ORIGINAL:" + event + ":" + hash;
        File files = app.getFilesDir().getCanonicalFile();
        try (ReportInputsLeaseCP12 lease = ReportInputsLeaseCP12.tryAcquireExclusive(files)) {
            if (lease == null) throw new IOException("R335_FAULT_OVERFLOW_WAIT_REPORT_INPUT");
            long fence = Math.max(1L, (Long) values.get("first_elapsed_ms"));
            publish(files, body, hash, fence);
            if (!Arrays.equals(body, readFile(files, hash, body.length)))
                throw new IOException("R335_FAULT_OVERFLOW_READBACK");
            DatabaseCoordinator.CommitIdentityR31 receipt = new DatabaseCoordinator.CommitIdentityR31(
                    key, hash, "R335_FAULT_OVERFLOW", owner, fence, hash, 0, FaultOriginalCodecR335.CODEC);
            store.coordinatorR36().runIdempotentAtomicWriteR31(context(OVERFLOW_OPERATION), receipt, tx -> {
                if (hot(tx, event) != null) throw new IllegalStateException("R335_FAULT_OVERFLOW_HAS_HOT_ROW");
                tx.execSQL("INSERT INTO r335_fault_original(" + LOCATOR_COLUMNS + ") VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                        new Object[]{event, hash, body.length, FaultOriginalCodecR335.CODEC,
                                DIRECTORY + "/" + hash + ".row", owner, values.get("task_id"),
                                values.get("category"), values.get("last_wall_ms"), key,
                                ReleaseManifestR926.MANIFEST_SHA256, System.currentTimeMillis()});
                return 1;
            }, 1);
            requireLocatorReceipt(db, event, hash, body.length, key);
        }
    }

    @Override public RuntimeFaultArchiveB01.Page runOne(DbStore store,long deadline){
        if(Looper.myLooper()==Looper.getMainLooper())throw new IllegalStateException("R335_FAULT_ARCHIVE_MAIN_THREAD");
        if(cancelled(deadline))return retain(RuntimeFaultArchiveB01.State.YIELDED,"CANCELLED_OR_CRITICAL_PRESSURE");
        Context app=store.contextForR26();
        if(!mainProcess(app))return retain(RuntimeFaultArchiveB01.State.WAIT_READER,"MAIN_PROCESS_OWNER_REQUIRED");
        MemoryBudgetR31.Admission memory=MemoryBudgetR31.processBudget().tryAcquire("r335-fault-original",MemoryBudgetR31.Kind.CHECKPOINT,512L*1024,()->Thread.currentThread().isInterrupted());
        if(!memory.acquired())return retain(RuntimeFaultArchiveB01.State.BLOCKED_BUDGET,"MEMORY:"+memory.reason);
        try(MemoryBudgetR31.Lease heldMemory=memory.lease){
            SQLiteDatabase db=store.readable();if(db.inTransaction())throw new IllegalStateException("R335_FAULT_ARCHIVE_EXTERNAL_TRANSACTION");
            if(!ready(db))return retain(RuntimeFaultArchiveB01.State.WAIT_READER,"SCHEMA_PENDING:"+DOMAIN);
            requireReady(db);
            File files=app.getFilesDir().getCanonicalFile();
            // The snapshot/report owner holds the shared side from backup through attachment closure.
            try(ReportInputsLeaseCP12 publication=ReportInputsLeaseCP12.tryAcquireExclusive(files)){
                if(publication==null)return retain(RuntimeFaultArchiveB01.State.WAIT_READER,"REPORT_INPUT_PIN");
                Work prior=work(db);String selected=null;
                if("PREPARING".equals(prior.stage))selected=prior.event;
                if(selected==null){
                    long count=scalar(db,"SELECT count(*) FROM r31_runtime_fault"),bytes=scalar(db,"SELECT coalesce(sum(byte_count),0) FROM r31_runtime_fault");
                    if(count<=ROWS_TARGET&&bytes<=BYTES_TARGET)return retain(RuntimeFaultArchiveB01.State.NO_ELIGIBLE_VERIFIED,"HOT_CAPACITY_WITHIN_TARGET");
                    try(Cursor c=db.rawQuery("SELECT event_id FROM r31_runtime_fault WHERE (category='WRITER_HOLD' AND phase='WRITER_UNLOCKED') OR (length(root_fingerprint)=64 AND length(event_id)=64 AND minute_bucket<CAST(? AS INTEGER)) ORDER BY CASE WHEN event_id>? THEN 0 ELSE 1 END,event_id LIMIT 1",new String[]{Long.toString(Math.floorDiv(System.currentTimeMillis(),60000L)),prior.after})){if(c.moveToFirst())selected=c.getString(0);}
                    if(selected==null)return retain(RuntimeFaultArchiveB01.State.BLOCKED_PROTECTED,"ONLY_MUTABLE_OR_UNKNOWN_FAULT_PRODUCERS_REMAIN");
                }
                final String event=selected;byte[] body=hot(db,event);
                if(body==null)return retain(RuntimeFaultArchiveB01.State.WAIT_VERIFIED,"SELECTED_HOT_ORIGINAL_MISSING:"+event);
                if(!canSeal(db,body,System.currentTimeMillis())||WriterHoldFaultsR31.retainsHotOriginalR33(event)){
                    advanceSkipped(store,prior,event,"PROTECTED");return retain(RuntimeFaultArchiveB01.State.BLOCKED_PROTECTED,"PRODUCER_PENDING_OR_MUTABLE:"+event);
                }
                final String hash=FaultOriginalCodecR335.sha256(body);final Map<String,Object> values=FaultOriginalCodecR335.values(body);
                if(cancelled(deadline))return retain(RuntimeFaultArchiveB01.State.YIELDED,"BEFORE_CLAIM");
                final Work expected=prior;
                Work claim=store.coordinatorR36().runAtomicWriteOrThrowF01(context("R335_FAULT_ARCHIVE_CLAIM"),tx->{
                    Work current=work(tx);if(current.revision!=expected.revision)throw new IllegalStateException("R335_FAULT_ARCHIVE_CAS");
                    Work next=new Work();next.revision=Math.addExact(current.revision,1);next.fence=Math.addExact(current.fence,1);next.after=current.after;next.event=event;next.hash=hash;next.stage="PREPARING";next.owner=WriterHoldLedgerR30.PROCESS_SESSION;
                    tx.execSQL("UPDATE r335_fault_archive_work SET revision=?,selected_event=?,selected_hash=?,stage='PREPARING',owner_epoch=?,fence=?,updated_at=? WHERE singleton=1",new Object[]{next.revision,event,hash,next.owner,next.fence,System.currentTimeMillis()});return next;
                });
                if(cancelled(deadline))return retain(RuntimeFaultArchiveB01.State.YIELDED,"BEFORE_CAS_PUBLICATION");
                publish(files,body,hash,claim.fence);byte[] verified=readFile(files,hash,body.length);
                if(!Arrays.equals(body,verified))throw new IOException("R335_FAULT_CAS_ORIGINAL_CHANGED");
                if(cancelled(deadline))return retain(RuntimeFaultArchiveB01.State.YIELDED,"BEFORE_LOCATOR_COMMIT");
                String key="R335_FAULT_ORIGINAL:"+event+":"+hash;
                DatabaseCoordinator.CommitIdentityR31 identity=new DatabaseCoordinator.CommitIdentityR31(key,hash,"R335_FAULT_ARCHIVE_COMMIT",claim.owner,claim.fence,hash,0,FaultOriginalCodecR335.CODEC);
                store.coordinatorR36().runIdempotentAtomicWriteR31(context("R335_FAULT_ARCHIVE_COMMIT"),identity,tx->{
                    Work current=work(tx);
                    if(current.revision!=claim.revision||current.fence!=claim.fence||!current.owner.equals(claim.owner)||!current.hash.equals(hash)||!current.event.equals(event)||!"PREPARING".equals(current.stage))throw new IllegalStateException("R335_FAULT_ARCHIVE_FENCE");
                    if(cancelled(deadline)||WriterHoldFaultsR31.retainsHotOriginalR33(event))throw new IllegalStateException("DEPENDENCY(R335_FAULT_ORIGINAL_PINNED)");
                    byte[] actual=hot(tx,event);if(actual==null||!Arrays.equals(body,actual)||!canSeal(tx,actual,System.currentTimeMillis()))throw new IllegalStateException("R335_FAULT_ARCHIVE_STALE_ORIGINAL");
                    tx.execSQL("INSERT INTO r335_fault_original("+LOCATOR_COLUMNS+") VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{event,hash,body.length,FaultOriginalCodecR335.CODEC,DIRECTORY+"/"+hash+".row",values.get("owner_epoch"),values.get("task_id"),values.get("category"),values.get("last_wall_ms"),key,ReleaseManifestR926.MANIFEST_SHA256,System.currentTimeMillis()});
                    tx.execSQL("DELETE FROM r31_runtime_fault WHERE event_id=?",new Object[]{event});
                    if(scalar(tx,"SELECT changes()")!=1)throw new IllegalStateException("R335_FAULT_ARCHIVE_DELETE_COUNT");
                    tx.execSQL("UPDATE r335_fault_archive_work SET revision=revision+1,after_event=?,selected_event='',selected_hash='',stage='COMPLETED',updated_at=? WHERE singleton=1",new Object[]{event,System.currentTimeMillis()});
                    return 1;
                },1);
                // Independent connection, then independently re-read exact file bytes, before reporting release.
                try(SQLiteDatabase readback=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS)){
                    if(hot(readback,event)!=null)throw new IOException("R335_FAULT_READBACK_HOT_REMAINS");
                    requireLocatorReceipt(readback,event,hash,body.length,key);
                    if(!Arrays.equals(body,readFile(files,hash,body.length)))throw new IOException("R335_FAULT_READBACK_BODY_CHANGED");
                }
                lastDetail="VERIFIED_ORIGINAL_RETIRED:"+event+":"+hash;return RuntimeFaultArchiveB01.Page.committed(1);
            }
        }catch(StorageBudgetR31.Rejected capacity){return retain(RuntimeFaultArchiveB01.State.BLOCKED_BUDGET,capacity.getMessage());}
        catch(IOException unavailable){return retain(RuntimeFaultArchiveB01.State.WAIT_VERIFIED,unavailable.getMessage());}
        catch(RuntimeException failure){Error fatal=FailureDispositionR31.processFatalCause(failure);if(fatal!=null)throw fatal;lastDetail=failure.getClass().getSimpleName()+":"+RuntimeFaultEvidenceR31.clean(failure.getMessage(),256);throw failure;}
    }
    private static void advanceSkipped(DbStore store,Work old,String event,String state){
        store.coordinatorR36().runAtomicWriteOrThrowF01(context("R335_FAULT_ARCHIVE_SKIP"),db->{Work current=work(db);if(current.revision!=old.revision)throw new IllegalStateException("R335_FAULT_SKIP_CAS");
            db.execSQL("UPDATE r335_fault_archive_work SET revision=revision+1,after_event=?,selected_event='',selected_hash='',stage=?,updated_at=? WHERE singleton=1",new Object[]{event,state,System.currentTimeMillis()});return 0;});
    }
    private static void publish(File files,byte[] body,String hash,long fence)throws IOException {
        File root=new File(files,DIRECTORY);
        File target=path(files,hash),partial=StorageBudgetR31.inside(root.getCanonicalFile(),hash+".new");
        if(target.exists())return;
        StorageBudgetR31 storage=StorageBudgetR31.forFiles(files);
        long growth=2L*body.length+65536L;
        // The rename can move allocated blocks between the two names. Both names
        // retain their own bounded lease until the final allocation is measured.
        String objectScope="files/"+DIRECTORY+"/"+hash;
        try(StorageBudgetR31.Reservation destination=storage.reserve("R335_FAULT_ORIGINAL",fence,
                    StorageBudgetR31.Category.DIAGNOSTICS,objectScope+".row",growth,growth,false);
                StorageBudgetR31.Reservation staging=storage.reserve("R335_FAULT_ORIGINAL_STAGING",fence,
                    StorageBudgetR31.Category.DIAGNOSTICS,objectScope+".new",growth,growth,false)){
            if(!root.isDirectory()){
                if(!root.mkdir())throw new IOException("R335_FAULT_DIRECTORY");
                syncDirectory(files);
            }
            try(FileOutputStream output=new FileOutputStream(partial);OutputStream protectedOutput=staging.wrap(partial,output)){
                protectedOutput.write(body);protectedOutput.flush();output.getFD().sync();
            }
            if(!Arrays.equals(body,StorageBudgetR31.readBounded(partial,FaultOriginalCodecR335.MAX_BYTES)))throw new IOException("R335_FAULT_PARTIAL_CHANGED");
            if(!partial.renameTo(target))throw new IOException("R335_FAULT_ATOMIC_PUBLICATION");
            syncDirectory(root);
            destination.reconcile();
        }
    }
    static void syncDirectory(File root)throws IOException {
        FileDescriptor fd=null;try{fd=Os.open(root.getPath(),OsConstants.O_RDONLY,0);Os.fsync(fd);}catch(Exception e){throw new IOException("R335_FAULT_DIRECTORY_FSYNC",e);}finally{if(fd!=null)try{Os.close(fd);}catch(Exception e){throw new IOException("R335_FAULT_DIRECTORY_CLOSE",e);}}
    }
    public static File path(File files,String hash)throws IOException {if(hash==null||!hash.matches("[0-9a-f]{64}"))throw new IOException("R335_FAULT_HASH");return StorageBudgetR31.inside(files.getCanonicalFile(),DIRECTORY+"/"+hash+".row");}
    public static byte[] readFile(File files,String hash,long expectedBytes)throws IOException {
        File file=path(files,hash);if(!file.isFile()||file.length()!=expectedBytes||expectedBytes<1||expectedBytes>FaultOriginalCodecR335.MAX_BYTES)throw new IOException("R335_FAULT_ORIGINAL_MISSING_OR_BYTES");
        byte[] body=StorageBudgetR31.readBounded(file,FaultOriginalCodecR335.MAX_BYTES);if(!hash.equals(FaultOriginalCodecR335.sha256(body)))throw new IOException("R335_FAULT_ORIGINAL_HASH");FaultOriginalCodecR335.decode(body);return body;
    }
    private static void requireLocatorReceipt(SQLiteDatabase db,String event,String hash,long bytes,String key)throws IOException {
        try(Cursor c=db.rawQuery("SELECT o.original_hash,o.original_bytes,o.codec,o.relative_path,r.payload_hash,r.operator_version FROM r335_fault_original o JOIN r31_commit_receipt r ON r.commit_key=o.receipt_key WHERE o.event_id=? AND o.receipt_key=?",new String[]{event,key})){
            if(!c.moveToFirst()||!hash.equals(c.getString(0))||bytes!=c.getLong(1)||!FaultOriginalCodecR335.CODEC.equals(c.getString(2))||!(DIRECTORY+"/"+hash+".row").equals(c.getString(3))||!hash.equals(c.getString(4))||!FaultOriginalCodecR335.CODEC.equals(c.getString(5)))throw new IOException("R335_FAULT_LOCATOR_RECEIPT_INTEGRITY");
        }
    }
    /** An absent cold body is an integrity error, never an absent historical fault. No cold original expires. */
    public static Map<String,Object> readHotCold(SQLiteDatabase db,File files,String event)throws IOException {
        byte[] hot=hot(db,event);
        if(!ready(db))return hot==null?null:FaultOriginalCodecR335.values(hot);
        return readWithColdLocator(db,files,event,hot);
    }
    private static Map<String,Object> readWithColdLocator(SQLiteDatabase db,File files,String event,byte[] hot)throws IOException {
        try(Cursor c=db.rawQuery("SELECT original_hash,original_bytes,receipt_key FROM r335_fault_original WHERE event_id=?",new String[]{event})){
            if(!c.moveToFirst())return hot==null?null:FaultOriginalCodecR335.values(hot);String hash=c.getString(0);long bytes=c.getLong(1);String key=c.getString(2);
            requireLocatorReceipt(db,event,hash,bytes,key);byte[] cold=readFile(files,hash,bytes);
            if(hot!=null&&!Arrays.equals(hot,cold))throw new IOException("R335_FAULT_HOT_COLD_IDENTITY_CONFLICT");
            Map<String,Object> out=FaultOriginalCodecR335.values(cold);
            if(!event.equals(out.get("event_id")))throw new IOException("R335_FAULT_ORIGINAL_EVENT_ID");return out;
        }
    }
    private static boolean hasTable(SQLiteDatabase db,String table){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{table})){
            return c.moveToFirst();
        }
    }

    /** The archive owner separately verifies old retained bodies in resumable keyset slices. */
    static void auditSlice(DbStore store, long deadline) {
        if (cancelled(deadline) || !mainProcess(store.contextForR26())) return;
        SQLiteDatabase db = store.readable();
        if (!ready(db) || db.inTransaction()) return;
        long indexed = scalar(db, "SELECT count(*) FROM r335_fault_original");
        Map<String, Object> state = new LinkedHashMap<>(auditObservation(db));
        String status = (String) state.get("status");
        long now = System.currentTimeMillis();
        if ("COMPLETE".equals(status) && auditNumber(state, "indexedAtStart") == indexed
                && now >= auditNumber(state, "finishedAt")
                && now - auditNumber(state, "finishedAt") < 24L * 60 * 60 * 1000) return;
        if (!"IN_PROGRESS".equals(status)) {
            state.clear();
            state.put("schema", "R342_FAULT_ORIGINAL_AUDIT_1");
            state.put("status", "IN_PROGRESS");
            state.put("databaseIdentity", RuntimeObservationScopeR341.databaseIdentity(db));
            state.put("cycleId", UUID.randomUUID().toString());
            state.put("sampleStartedAt", now);
            state.put("indexedAtStart", indexed);
            state.put("afterEventId", "");
            state.put("verified", 0L);
            state.put("unavailable", 0L);
        }
        if (auditNumber(state, "indexedAtStart") != indexed) state.put("indexChanged", true);
        List<String[]> page = new ArrayList<>();
        try (Cursor rows = db.rawQuery("SELECT event_id,original_hash,original_bytes FROM r335_fault_original "
                + "WHERE event_id>? ORDER BY event_id LIMIT 4", new String[]{(String) state.get("afterEventId")})) {
            while (rows.moveToNext()) page.add(new String[]{rows.getString(0), rows.getString(1), rows.getString(2)});
        }
        long verified = auditNumber(state, "verified"), unavailable = auditNumber(state, "unavailable");
        long scannedBytes = 0;
        for (String[] identity : page) {
            if (cancelled(deadline)) break;
            long bytes = Long.parseLong(identity[2]);
            if (scannedBytes > 0 && bytes > 65536L - scannedBytes) break;
            try {
                if (readHotCold(db, store.contextForR26().getFilesDir(), identity[0]) == null) {
                    throw new IOException("R342_FAULT_AUDIT_ORIGINAL_UNAVAILABLE");
                }
                verified++;
                state.put("lastVerifiedSha256", identity[1]);
            } catch (IOException badOriginal) {
                unavailable++;
                state.put("lastUnavailableEventId", identity[0]);
                state.put("lastUnavailableReason", RuntimeFaultEvidenceR31.clean(badOriginal.getMessage(), 160));
            }
            scannedBytes += bytes;
            state.put("afterEventId", identity[0]);
        }
        state.put("verified", verified);
        state.put("unavailable", unavailable);
        state.put("pending", Math.max(0L, indexed - verified - unavailable));
        state.put("sampleUpdatedAt", System.currentTimeMillis());
        if (page.isEmpty()) {
            state.put("status", verified + unavailable == indexed && !Boolean.TRUE.equals(state.get("indexChanged"))
                    ? "COMPLETE" : "INDEX_CHANGED_REQUIRES_NEW_CYCLE");
            state.put("finishedAt", System.currentTimeMillis());
        }
        // Fault locators are immutable. A newly archived event starts the next pass
        // instead of being marked verified merely because it has an index row.
        if (scalar(db, "SELECT count(*) FROM r335_fault_original") != indexed || cancelled(deadline)) return;
        store.trySetTelemetryStatesR77(Collections.singletonMap(AUDIT_KEY, JsonR27.write(state)));
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> auditObservation(SQLiteDatabase db) {
        if (!hasTable(db, DbHelper.TABLE_APP_STATE)) return Collections.singletonMap("status", "MISSING_SCHEMA");
        try (Cursor row = db.rawQuery("SELECT state_value FROM " + DbHelper.TABLE_APP_STATE
                + " WHERE state_key=? AND length(CAST(state_value AS BLOB))<=4096", new String[]{AUDIT_KEY})) {
            if (!row.moveToFirst()) return Collections.singletonMap("status", "PENDING_NO_DURABLE_CURSOR");
            Map<String, Object> state = (Map<String, Object>) JsonR27.parse(row.getString(0));
            String database = RuntimeObservationScopeR341.databaseIdentity(db);
            if (!"R342_FAULT_ORIGINAL_AUDIT_1".equals(state.get("schema"))
                    || RuntimeObservationScopeR341.UNRESOLVED.equals(database)
                    || !database.equals(state.get("databaseIdentity"))) {
                return Collections.singletonMap("status", "UNKNOWN_FOREIGN_DATABASE");
            }
            return state;
        } catch (android.os.OperationCanceledException cancelled) {
            throw cancelled;
        } catch (RuntimeException malformed) {
            return Collections.singletonMap("status", "UNKNOWN_AUDIT_CURSOR_UNAVAILABLE");
        }
    }

    private static long auditNumber(Map<String, Object> state, String key) {
        Object value = state.get(key);
        return value instanceof Number ? ((Number) value).longValue() : 0;
    }

    /** A bounded display sample from one read-only report snapshot. The exported index remains the denominator. */
    public static Map<String,Object> reportSample(SQLiteDatabase db,File files)throws IOException {
        if(!db.isReadOnly()||!ReportInputsLeaseCP12.currentThreadHoldsInput(files))throw new IOException("R335_FAULT_REPORT_SNAPSHOT_AND_PIN_REQUIRED");
        boolean hotSource=hasTable(db,"r31_runtime_fault");
        boolean coldLocator=hasTable(db,"r335_fault_original"),commitSource=hasTable(db,"r31_commit_receipt");
        boolean coldSource=coldLocator&&commitSource;
        List<String> missing=new ArrayList<>();
        if(!hotSource)missing.add("r31_runtime_fault");
        if(!coldLocator)missing.add("r335_fault_original");
        if(!commitSource)missing.add("r31_commit_receipt");
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("scope","EXACT_READ_ONLY_REPORT_SNAPSHOT; MAX_20_ROWS_16_KIB");
        out.put("hotSchemaReady",hotSource);out.put("coldSchemaReady",coldSource);out.put("missingSourceTables",missing);
        out.put("rows",null);out.put("totalOriginals",null);out.put("observedOriginals",null);
        if(!hotSource&&!coldSource){
            out.put("sourceObservationR341",ReportSourceStateR341.observation("R335_RUNTIME_FAULT_ORIGINALS",
                    "IMMUTABLE_REPORT_COPY","WAITING_SOURCE","MISSING_SCHEMA:"+String.join(",",missing),null,null));
            return out;
        }
        StringJoiner sources=new StringJoiner(" UNION ");
        if(hotSource)sources.add("SELECT event_id,last_wall_ms FROM r31_runtime_fault");
        if(coldSource)sources.add("SELECT event_id,last_wall_ms FROM r335_fault_original");
        String union=sources.toString();
        List<Object> rows=new ArrayList<>();int bytes=0,omitted=0,unavailable=0;
        try {
            long total=scalar(db,"SELECT count(*) FROM (SELECT event_id FROM ("+union+") GROUP BY event_id)");
            try(Cursor c=db.rawQuery("SELECT event_id,max(last_wall_ms) FROM ("+union+") GROUP BY event_id ORDER BY max(last_wall_ms) DESC,event_id LIMIT 20",null)){
                while(c.moveToNext()){
                    String event=c.getString(0);Map<String,Object> row;
                    try{
                        byte[] current=hotSource?hot(db,event):null;
                        row=coldSource?readWithColdLocator(db,files,event,current):current==null?null:FaultOriginalCodecR335.values(current);
                        if(row==null)throw new IOException("R335_FAULT_REPORT_ORIGINAL_DISAPPEARED");
                    }catch(IOException unreadable){
                        row=new LinkedHashMap<>();row.put("event_id",event);
                        row.put("readState","ORIGINAL_UNAVAILABLE_PRESERVED_LOCATOR");
                        row.put("error",unreadable.getMessage());unavailable++;
                    }
                    int length=JsonR27.write(row).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                    if(length>16384-bytes){omitted++;continue;}bytes+=length;rows.add(row);
                }
            }
            Long knownTotal=missing.isEmpty()?total:null;
            String state=!missing.isEmpty()?"PARTIAL":unavailable>0?"READ_ERROR":total==0?"OBSERVED_EMPTY":"READ_OK";
            String reason=!missing.isEmpty()?"MISSING_SCHEMA:"+String.join(",",missing):unavailable>0?"ORIGINAL_UNAVAILABLE_PRESERVED_LOCATOR":"";
            out.put("rows",rows);out.put("totalOriginals",knownTotal);out.put("observedOriginals",total);
            out.put("shown",rows.size());out.put("omitted",knownTotal==null?null:Math.max(0,total-rows.size()));
            out.put("omittedFromAvailableSources",Math.max(0,total-rows.size()));
            out.put("byteOmittedAmongFirst20",omitted);out.put("unavailableAmongFirst20",unavailable);
            out.put("sourceObservationR341",ReportSourceStateR341.observation("R335_RUNTIME_FAULT_ORIGINALS",
                    "IMMUTABLE_REPORT_COPY",state,reason,rows.size(),knownTotal));
        }catch(android.database.sqlite.SQLiteException failure){
            out.put("sourceObservationR341",ReportSourceStateR341.observation("R335_RUNTIME_FAULT_ORIGINALS",
                    "IMMUTABLE_REPORT_COPY","READ_ERROR",RuntimeFaultEvidenceR31.clean(failure.getMessage(),240),null,null));
        }
        return out;
    }
    public static Map<String,Object> report(SQLiteDatabase db){
        Map<String,Object> out=new LinkedHashMap<>();out.put("schemaReady",ready(db));out.put("scope","VERIFIED_WRITER_ORIGINALS_AND_SEALED_TASK_REVISIONS; OPEN_AND_UNKNOWN_PRODUCERS_RETAINED_HOT");
        out.put("physicalBytesReleased",null);out.put("releaseMeaning","HOT_QUOTA_ROWS_ONLY; NO_SQLITE_FILE_SHRINK_CLAIM");out.put("originalExpiry","NONE; ALL_LOCATORS_AND_CAS_PROTECTED");
        if(ready(db)){out.put("coldOriginals",scalar(db,"SELECT count(*) FROM r335_fault_original"));out.put("coldOriginalBytes",scalar(db,"SELECT coalesce(sum(original_bytes),0) FROM r335_fault_original"));Work w=work(db);out.put("workRevision",w.revision);out.put("afterEvent",w.after);out.put("selectedEvent",w.event);out.put("selectedHash",w.hash);out.put("stage",w.stage);out.put("workerFence",w.fence);out.put("owner",w.owner);}
        return out;
    }
    public static String processDetail(){return lastDetail;}
    static boolean matchesProcessR35(String expected,String actual){return expected!=null && !expected.isEmpty() && expected.equals(actual);}
    public static boolean mainProcess(Context context){
        android.content.pm.ApplicationInfo info=context==null?null:context.getApplicationInfo();
        if(info==null || info.processName==null || info.processName.isEmpty())return false;
        String expected=info.processName;
        if(android.os.Build.VERSION.SDK_INT>=28)return matchesProcessR35(expected,android.app.Application.getProcessName());
        try(InputStream in=new FileInputStream("/proc/self/cmdline")){ByteArrayOutputStream out=new ByteArrayOutputStream();for(int i=0;i<256;i++){int b=in.read();if(b<=0)break;out.write(b);}return matchesProcessR35(expected,out.toString("UTF-8"));}catch(IOException unavailable){return false;}
    }
}
