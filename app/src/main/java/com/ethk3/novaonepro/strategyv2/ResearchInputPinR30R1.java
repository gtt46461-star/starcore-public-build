package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Immutable, original-input recovery. Formal rows are retained with their original split, never optimized. */
public final class ResearchInputPinR30R1 {
    private ResearchInputPinR30R1() {}
    public static final String STATUS="INPUT_DATASET_PINNED", VERSION="R30_REPAIR_INPUT_PIN1";
    public static final String VERSION_R31="R31_INPUT_KNOWLEDGE_PIN2";
    public static String id(String dataset,long revision){return StatsR27.sha256(VERSION+'|'+ResearchContractR30R1.sha(dataset)+'|'+revision);}
    public static final class Pin {
        public final ReplayDatasetR27 data;
        public final long revision, recordedAt;
        final String contract;
        Pin(ReplayDatasetR27 data,long revision,long recordedAt,String contract) {
            this.data=data;this.revision=revision;this.recordedAt=recordedAt;this.contract=contract;
        }
    }
    public static String ordinal(String row){String s=row+".issue";return "(CAST(julianday(substr("+s+",1,4)||'-'||substr("+s+",5,2)||'-'||substr("+s+",7,2))-julianday('2020-01-01') AS INTEGER)*1440+CAST(substr("+s+",9,4) AS INTEGER))";}
    static String[] triggerSql(){return ResearchSourceJournalR31.sourceTriggerSqlR31();}
    /** Compatibility migration entry; the existing Domain owns Critical trigger cutover/restamping. */
    public static void ensure(SQLiteDatabase db){com.ethk3.novaonepro.SchemaDomainCoordinatorR926.migrateR31SourceJournal(db);}
    public static boolean triggersValid(SQLiteDatabase db){return ResearchSourceJournalR31.readySchemaR31(db);}
    public static void requireReady(SQLiteDatabase db){if(!triggersValid(db))throw new com.ethk3.novaonepro.DatabaseCoordinator.SchemaPendingR31("RESEARCH_INPUT_PIN","R31_SOURCE_JOURNAL");}
    private static String predicateR24(String alias){ResearchSourceJournalR31.alias(alias);return "NOT EXISTS(SELECT 1 FROM r30r1_research_measure invalid WHERE invalid.run_id="+alias+".run_id AND invalid.kind='INPUT_INVALIDATION') AND NOT ("+ResearchSourceJournalR31.affectedSql(alias)+")";}
    /** Only SQL text is shared. Never reuse an earlier pin, invalidation result,
     * trigger, revision or deletion proof across reads or transactions. */
    private static final class SqlR24 {
        static final String PIN=predicateR24("p"),RUN=predicateR24("r");
        static final String OWNER="SELECT p.run_id,p.contract_hash,NOT ("+PIN+"),"
                +ResearchSourceJournalR31.deleteTouchesSql("p")+",p.source_revision FROM r30r1_analysis_run p"
                +" WHERE p.dataset_hash=? AND p.status='INPUT_DATASET_PINNED' ORDER BY p.source_revision DESC,p.run_id DESC LIMIT 1";
    }
    public static String validRunSql(String alias){
        if("p".equals(alias))return SqlR24.PIN;
        if("r".equals(alias))return SqlR24.RUN;
        return predicateR24(alias);
    }
    public static boolean runValid(SQLiteDatabase db,String run){requireReady(db);try(Cursor q=db.rawQuery("SELECT r.status,r.contract_hash,"+ResearchSourceJournalR31.deleteTouchesSql("r")+" FROM r30r1_analysis_run r WHERE r.run_id=? AND ("+validRunSql("r")+") LIMIT 1",new String[]{run})){if(!q.moveToFirst())return false;return !STATUS.equals(q.getString(0))||q.getInt(2)==0||originalRecoveryValid(db,run,q.getString(1));}}
    public static void requireRun(SQLiteDatabase db,String run){if(!runValid(db,run))throw new ResearchStoreR30R1.StaleResearch();}
    public enum LoadState { READY, BAD_IDENTITY, PIN_NOT_FOUND, SOURCE_INVALIDATED, ORIGINAL_PROOF_UNAVAILABLE, REVISION_CHANGED, PIN_BYTES_INVALID, PIN_QUERY_FAILED, PIN_SCHEMA_PENDING }

    public static final class LoadResult {
        public final LoadState state;
        public final Pin pin;
        private LoadResult(LoadState state,Pin pin) { this.state=state;this.pin=pin; }
    }

    private static LoadState pinSourceState(SQLiteDatabase db,String hash,boolean strict) {
        if(CooperativeContinuationR26.installed()&&!db.inTransaction())CooperativeContinuationR26.poll();
        requireReady(db);
        return readOwnerR24(db,hash,strict,null);
    }
    // Revision, invalidation and physical deletion all refer to the same pin.
    // Reopening a second SELECT after correction can otherwise validate a
    // newer pin and return the revision of an older one.
    private static LoadState readOwnerR24(SQLiteDatabase db,String hash,boolean strict,long[] revision) {
        if(CooperativeContinuationR26.installed()&&!db.inTransaction())CooperativeContinuationR26.poll();
        String sql=SqlR24.OWNER;
        final String run,contract;
        final boolean deleted;
        try(Cursor c=db.rawQuery(sql,new String[]{hash})) {
            if(!c.moveToFirst())return LoadState.PIN_NOT_FOUND;
            if(c.getInt(2)!=0)return LoadState.SOURCE_INVALIDATED;
            run=c.getString(0);
            contract=c.getString(1);
            deleted=c.getInt(3)!=0;
            if(revision!=null)revision[0]=c.getLong(4);
        }
        // A physical history deletion can be repaired only with the exact immutable origin.
        return deleted && !(strict?verifyOriginalRecovery(db,run,contract):originalRecoveryValid(db,run,contract))
                ?LoadState.ORIGINAL_PROOF_UNAVAILABLE:LoadState.READY;
    }
    public static boolean invalid(SQLiteDatabase db,String hash) {
        LoadState state=pinSourceState(db,hash,false);
        return state==LoadState.SOURCE_INVALIDATED || state==LoadState.ORIGINAL_PROOF_UNAVAILABLE;
    }
    static boolean verifyOriginalRecovery(SQLiteDatabase db,String run,String contract) {
        if(PinSnapshotProofR31.known(db,run,contract))return true;
        if(db.inTransaction())throw ColdPinR24.pending(db,run,contract);
        long schema=SchemaR27.liveSourceSchemaVersion(db);
        if(schema<0)return false;
        String hash,bytes;long revision,at;
        try(Cursor q=db.rawQuery("SELECT dataset_hash,source_revision,"
                +"CASE WHEN length(summary_json)<=1048576 THEN summary_json END,contract_hash,recorded_at "
                +"FROM r30r1_analysis_run WHERE run_id=? AND status=?",new String[]{run,STATUS})) {
            if(!q.moveToFirst()||contract==null||!contract.equals(q.getString(3)))return false;
            hash=q.getString(0);revision=q.getLong(1);bytes=q.getString(2);at=q.getLong(4);
        }
        if(!id(hash,revision).equals(run))return false;
        decode(hash,revision,bytes,contract,at);
        if(schema!=SchemaR27.liveSourceSchemaVersion(db))return false;
        PinSnapshotProofR31.verified(db,run,contract,schema);
        return true;
    }
    private static boolean originalRecoveryValid(SQLiteDatabase db,String run,String contract) {
        try{return verifyOriginalRecovery(db,run,contract);}
        catch(RuntimeException broken) {
            if(broken instanceof BudgetTokenSU1.Yield||broken instanceof java.util.concurrent.CancellationException
                    ||broken instanceof android.os.OperationCanceledException
                    ||broken instanceof com.ethk3.novaonepro.DatabaseCoordinator.SchemaPendingR31
                    ||Thread.currentThread().isInterrupted())throw broken;
            Error fatal=FailureDispositionR31.processFatalCause(broken);
            if(fatal!=null)throw fatal;
            return false;
        }
    }
    static LoadState currentSourceState(SQLiteDatabase db,String hash) {
        return hash==null || !hash.matches("[a-f0-9]{64}") ? LoadState.BAD_IDENTITY : pinSourceState(db,hash,true);
    }

    public static LoadResult loadCurrentResult(SQLiteDatabase db,String hash) {
        return checkedResultR24(db,hash,false);
    }
    // A diagnostic status must not turn corruption of a committed source
    // into an idle dataset task. Keep absence, revision and schema waits
    // distinguishable, and let the original integrity failure reach the owner.
    static LoadResult forDatasetOwnerR24(SQLiteDatabase db,String hash){
        return checkedResultR24(db,hash,true);
    }
    private static LoadResult checkedResultR24(SQLiteDatabase db,String hash,boolean owner){
        try { return exactResultR24(db,hash); }
        catch(com.ethk3.novaonepro.DatabaseCoordinator.SchemaPendingR31 e){
            return new LoadResult(LoadState.PIN_SCHEMA_PENDING,null);
        } catch(android.database.sqlite.SQLiteException e){
            if(Thread.currentThread().isInterrupted())throw e;
            return new LoadResult(LoadState.PIN_QUERY_FAILED,null);
        } catch(IllegalArgumentException|IllegalStateException e){
            if(owner||Thread.currentThread().isInterrupted())throw e;
            String why=String.valueOf(e.getMessage());
            if(why.startsWith("PIN_")||why.startsWith("R31_REPLAY_")||why.startsWith("R27_JSON"))
                return new LoadResult(LoadState.PIN_BYTES_INVALID,null);
            throw e;
        }
    }
    private static LoadResult exactResultR24(SQLiteDatabase db,String hash){
        if(hash==null||!hash.matches("[a-f0-9]{64}"))return new LoadResult(LoadState.BAD_IDENTITY,null);
        requireReady(db);
        // Read the source verdict and the original in one SQLite snapshot.
        // A cold recovery from a deleted hot table must prove the original
        // once here, then recheck the live source before every publication.
        String sql="SELECT p.run_id,p.contract_hash,NOT ("+validRunSql("p")+"),"
                +ResearchSourceJournalR31.deleteTouchesSql("p")
                +",p.source_revision,p.recorded_at,CASE WHEN length(p.summary_json)<=1048576 THEN p.summary_json END"
                +" FROM r30r1_analysis_run p WHERE p.dataset_hash=? AND p.status=?"
                +" ORDER BY p.source_revision DESC LIMIT 1";
        String run,contract,original;
        long revisionNumber,recordedAt;
        try(Cursor c=db.rawQuery(sql,new String[]{hash,STATUS})){
            if(!c.moveToFirst())return new LoadResult(LoadState.PIN_NOT_FOUND,null);
            if(c.getInt(2)!=0)return new LoadResult(LoadState.SOURCE_INVALIDATED,null);
            run=c.getString(0);contract=c.getString(1);
            if(c.getInt(3)!=0&&db.inTransaction()&&!PinSnapshotProofR31.known(db,run,contract))
                return new LoadResult(LoadState.PIN_SCHEMA_PENDING,null);
            revisionNumber=c.getLong(4);recordedAt=c.getLong(5);original=c.getString(6);
        }
        Pin pin=decode(hash,revisionNumber,original,contract,recordedAt);
        PinSnapshotProofR31.verified(db,run,contract);
        try { requirePinned(db,pin); }
        catch(ResearchStoreR30R1.StaleResearch revision) { return new LoadResult(LoadState.REVISION_CHANGED,null); }
        return new LoadResult(LoadState.READY,pin);
    }

    public static Pin loadCurrent(SQLiteDatabase db,String hash) {
        LoadResult result=loadCurrentResult(db,hash);
        // Never allow a query/decode failure to take the "no existing pin" write path.
        if(result.state==LoadState.PIN_QUERY_FAILED||result.state==LoadState.PIN_BYTES_INVALID
                ||result.state==LoadState.PIN_SCHEMA_PENDING)
            throw new IllegalStateException("R24_REPLAY_"+result.state.name());
        return result.pin;
    }
    /** Recovery only accepts the original persisted pin and its original publication clock. */
    static void requirePinned(SQLiteDatabase db,Pin pin) {
        String dataset=pin.data.datasetHash;
        require(db,dataset,pin.revision);
        try(Cursor c=db.rawQuery("SELECT source_revision,recorded_at,contract_hash FROM r30r1_analysis_run"
                +" WHERE dataset_hash=? AND status=? ORDER BY source_revision DESC LIMIT 1",new String[]{dataset,STATUS})) {
            if(!c.moveToFirst()||c.getLong(0)!=pin.revision||c.getLong(1)!=pin.recordedAt||!pin.contract.equals(c.getString(2)))
                throw new ResearchStoreR30R1.StaleResearch();
        }
    }
    static long admittedRevisionR341(SQLiteDatabase db,String dataset){
        requireReady(db);
        long[] owner={-1};
        if(readOwnerR24(db,dataset,false,owner)!=LoadState.READY)throw new ResearchStoreR30R1.StaleResearch();
        return owner[0];
    }
    /** Legacy evidence without a pin retains its original conservative global-revision guard. */
    public static long revision(SQLiteDatabase db,String dataset){
        if(triggersValid(db)){
            long[] owner={-1};
            LoadState state=readOwnerR24(db,dataset,false,owner);
            if(state==LoadState.READY)return owner[0];
            if(state!=LoadState.PIN_NOT_FOUND)throw new ResearchStoreR30R1.StaleResearch();
        }else{
            try(Cursor c=db.rawQuery("SELECT 1 FROM r30r1_analysis_run WHERE dataset_hash=? AND status=? LIMIT 1",
                    new String[]{dataset,STATUS})){
                if(c.moveToFirst())throw new com.ethk3.novaonepro.DatabaseCoordinator.SchemaPendingR31("RESEARCH_INPUT_PIN","R31_SOURCE_JOURNAL");
            }
        }
        return SchemaR27.liveSourceRevision(db);
    }
    public static void require(SQLiteDatabase db,String dataset,long revision){if(!SchemaR27.liveSourceTriggersValid(db)||revision(db,dataset)!=revision)throw new ResearchStoreR30R1.StaleResearch();}
    public static void append(ResearchWriteQueueR27.Batch b,ReplayDatasetR27 d,long sourceRevision,long now){
        if(d.size()==0||d.size()>10000||sourceRevision<0)throw new IllegalArgumentException("PIN_INPUT_BOUNDARY");
        PinPublicationR31.enforceBatch(b,new Object[0]);
        try(PinPublicationR31.Scope scope=PinPublicationR31.memoryOnly(d.datasetHash,sourceRevision,d.size())){append(b,d,sourceRevision,now,scope,false);}
    }
    /** The production caller holds this scope across submit/retry, closing in its actual worker finally. */
    public static PinPublicationR31.Scope appendAdmitted(ResearchWriteQueueR27.Batch b,SQLiteDatabase ro,File filesRoot,ReplayDatasetR27 d,long sourceRevision,long now){
        return appendAdmitted(b,ro,filesRoot,d,sourceRevision,now,null);
    }
    static PinPublicationR31.Scope appendAdmitted(ResearchWriteQueueR27.Batch b,SQLiteDatabase ro,File filesRoot,ReplayDatasetR27 d,long sourceRevision,long now,ResearchSourceJournalR31.DatasetRead captured){
        if(d.size()==0||d.size()>10000||sourceRevision<0)throw new IllegalArgumentException("PIN_INPUT_BOUNDARY");
        PinPublicationR31.enforceBatch(b,new Object[0]);
        PinPublicationR31.Scope scope=PinPublicationR31.admit(ro,filesRoot,d.datasetHash,sourceRevision,d.size());
        try{append(b,d,sourceRevision,now,scope,true,captured);return scope;}catch(RuntimeException|Error failed){scope.close();throw failed;}
    }
    static void append(ResearchWriteQueueR27.Batch b,ReplayDatasetR27 d,long sourceRevision,long now,PinPublicationR31.Scope scope,boolean managed){
        append(b,d,sourceRevision,now,scope,managed,null);
    }
    private static void append(ResearchWriteQueueR27.Batch b,ReplayDatasetR27 d,long sourceRevision,long now,PinPublicationR31.Scope scope,boolean managed,ResearchSourceJournalR31.DatasetRead captured){
        try{
        PinSnapshotProofR31.prepare();
        Map<String,Object> payload=new LinkedHashMap<>();
        StringBuilder raw=d.legacyIdentityR31?new StringBuilder(d.size()*24):null;
        for(int i=0;i<d.size();i++){
            if((i&63)==0)ExecutionBudgetR26.poll();
            if(!ReplayDatasetR27.legal(d.draws[i])||!TargetIssueResolver.isValid(d.issues[i])
                    ||TargetIssueResolver.sequenceOrdinalSU1(d.issues[i])!=d.ordinals[i])
                throw new IllegalArgumentException("PIN_CANONICAL_ISSUE");
            // Only legacy originals use the text encoding. The typed bytes
            // still bind the two clocks and reader dictionaries directly.
            if(raw!=null){
                raw.append(d.issues[i]).append(':');
                for(int n:d.draws[i])raw.append((char)('a'+n-1));
                raw.append('\n');
            }
        }
        byte[] original=raw!=null?raw.toString().getBytes(StandardCharsets.UTF_8):d.originalBytesR31();
        String encoded;try{ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(GZIPOutputStream zip=new GZIPOutputStream(bytes)){zip.write(original);}encoded=Base64.getEncoder().encodeToString(bytes.toByteArray());}catch(IOException e){throw new IllegalStateException(e);}
        SplitR27 split=SplitR27.of(d,null);payload.put("schema",d.legacyIdentityR31?VERSION:VERSION_R31);if(!d.legacyIdentityR31)payload.put("provenance",d.provenanceR31());payload.put("datasetHash",d.datasetHash);payload.put("rows",d.size());payload.put("compressedOriginalRows",encoded);payload.put("rawHash",StatsR27.sha256(original));payload.put("split",split.describe());payload.put("trainTo",split.trainTo);payload.put("selectTo",split.selectTo);payload.put("holdoutTo",split.holdoutTo);payload.put("formalRowsRole","ORIGINAL_CONFIRM_AND_OPEN_RETAINED_FOR_RECOVERY_ONLY_NOT_SHARED_OPTIMIZATION");payload.put("firstIssue",d.issues[0]);payload.put("lastIssue",d.issues[d.size()-1]);
        ExecutionBudgetR26.poll();String json=JsonR27.write(payload),hash=StatsR27.sha256(json);decode(d.datasetHash,sourceRevision,json,hash,now); // Validate the frozen bytes/roles outside the writer, not mutable caller arrays.
        Object[] args={id(d.datasetHash,sourceRevision),d.datasetHash,StatsR27.sha256("ORIGINAL_DATASET_INPUT"),"SELECT",BuildConfig.SOURCE_COMMIT_R26,sourceRevision,d.ordinals[0],d.ordinals[d.size()-1],hash,STATUS,json,now,d.datasetHash};
        PinPublicationR31.enforceBatch(b,args);scope.payload(json);
        b.guardBefore(db->{if(managed)scope.requireActive();if(!triggersValid(db)||(captured==null ? SchemaR27.liveSourceRevision(db)!=sourceRevision : !captured.valid(db,d.ordinals[0],d.ordinals[d.size()-1])))throw new ResearchStoreR30R1.StaleResearch();return 0;});
        b.add("INSERT OR IGNORE INTO r30r1_analysis_run SELECT ?,?,?,?,?,?,?,?,?,?,?,? WHERE NOT EXISTS(SELECT 1 FROM r30r1_analysis_run p WHERE p.dataset_hash=? AND p.status='INPUT_DATASET_PINNED' AND ("+validRunSql("p")+"))",args);
        b.guardAfter(db->{if(captured==null ? SchemaR27.liveSourceRevision(db)!=sourceRevision : !captured.valid(db,d.ordinals[0],d.ordinals[d.size()-1]))throw new ResearchStoreR30R1.StaleResearch();try(Cursor c=db.rawQuery("SELECT contract_hash,summary_json,run_id FROM r30r1_analysis_run WHERE dataset_hash=? AND status='INPUT_DATASET_PINNED' ORDER BY source_revision DESC LIMIT 1",new String[]{d.datasetHash})){if(!c.moveToFirst()||!hash.equals(c.getString(0))||!json.equals(c.getString(1)))throw new IllegalStateException("PIN_IDENTITY_CONFLICT");PinSnapshotProofR31.verified(db,c.getString(2),hash);if(invalid(db,d.datasetHash))throw new ResearchStoreR30R1.StaleResearch();}return 0;});
        }finally{scope.preparationFinished();}
    }
    /** Original evidence recovery, including invalidated snapshots; never itself a source-admission gate. */
    public static Pin load(SQLiteDatabase db,String hash){try(Cursor c=db.rawQuery("SELECT source_revision,summary_json,contract_hash,run_id,recorded_at FROM r30r1_analysis_run WHERE dataset_hash=? AND status=? ORDER BY source_revision DESC LIMIT 1",new String[]{hash,STATUS})){if(!c.moveToFirst())return null;Pin pin=decode(hash,c.getLong(0),c.getString(1),c.getString(2),c.getLong(4));PinSnapshotProofR31.verified(db,c.getString(3),c.getString(2));return pin;}}
    @SuppressWarnings("unchecked") private static Pin decode(String hash,long revision,String json,String contract,long recordedAt){
        if(json==null||json.length()>1048576||!StatsR27.sha256(json).equals(contract))throw new IllegalStateException("PIN_PAYLOAD_HASH_OR_BOUNDS");Object parsed=JsonR27.parse(json);if(!(parsed instanceof Map))throw new IllegalStateException("PIN_PAYLOAD_TYPE");Map<String,Object> p=(Map<String,Object>)parsed;
        if(!(VERSION.equals(p.get("schema"))||VERSION_R31.equals(p.get("schema")))||!hash.equals(p.get("datasetHash"))||!"ORIGINAL_CONFIRM_AND_OPEN_RETAINED_FOR_RECOVERY_ONLY_NOT_SHARED_OPTIMIZATION".equals(p.get("formalRowsRole")))throw new IllegalStateException("PIN_ORIGINAL_ROLE_OR_SCHEMA");
        Object encodedValue=p.get("compressedOriginalRows");if(!(encodedValue instanceof String)||((String)encodedValue).length()>1048576)throw new IllegalStateException("PIN_BOUNDS");ByteArrayOutputStream raw=new ByteArrayOutputStream();try(InputStream zip=new GZIPInputStream(new ByteArrayInputStream(Base64.getDecoder().decode((String)encodedValue)))){byte[] buffer=new byte[8192];int n;while((n=zip.read(buffer))!=-1){ExecutionBudgetR26.poll();if(n>1048576-raw.size())throw new IllegalStateException("PIN_RAW_BOUNDS");raw.write(buffer,0,n);}}catch(IOException e){throw new IllegalStateException("PIN_GZIP",e);}
        byte[] original=raw.toByteArray();if(!StatsR27.sha256(original).equals(p.get("rawHash")))throw new IllegalStateException("PIN_RAW_HASH");ReplayDatasetR27 d;
        if(VERSION_R31.equals(p.get("schema"))){d=ReplayDatasetR27.originalBytesR31(original);if(!JsonR27.write(d.provenanceR31()).equals(JsonR27.write(p.get("provenance"))))throw new IllegalStateException("PIN_READER_PROVENANCE");}
        else{String text=new String(original,StandardCharsets.UTF_8);List<ReplayDatasetR27.Row> rows=new ArrayList<>();for(String line:text.split("\n")){if((rows.size()&63)==0)ExecutionBudgetR26.poll();if(rows.size()>=10000||line.length()!=23||line.charAt(12)!=':')throw new IllegalStateException("PIN_ROW");int[] values=new int[10];for(int i=0;i<10;i++)values[i]=line.charAt(13+i)-'a'+1;String issue=line.substring(0,12);rows.add(new ReplayDatasetR27.Row(issue,TargetIssueResolver.sequenceOrdinalSU1(issue),values));}d=ReplayDatasetR27.of(rows);}
        for(int row=0;row<d.size();row++){
            if((row&63)==0)ExecutionBudgetR26.poll();
            long ordinal;
            try{ordinal=TargetIssueResolver.sequenceOrdinalSU1(d.issues[row]);}
            catch(IllegalArgumentException e){throw new IllegalStateException("PIN_CANONICAL_ISSUE",e);}
            if(ordinal!=d.ordinals[row])throw new IllegalStateException("PIN_CANONICAL_ISSUE");
        }
        SplitR27 split=SplitR27.of(d,null);if(d.size()==0||d.rejectedRows!=0||!hash.equals(d.datasetHash)||!(p.get("rows") instanceof Number)||d.size()!=((Number)p.get("rows")).intValue()||!split.describe().equals(p.get("split"))||!boundary(p,"trainTo",split.trainTo)||!boundary(p,"selectTo",split.selectTo)||!boundary(p,"holdoutTo",split.holdoutTo)||!d.issues[0].equals(p.get("firstIssue"))||!d.issues[d.size()-1].equals(p.get("lastIssue")))throw new IllegalStateException("PIN_DATASET_OR_ROLE_HASH");return new Pin(d,revision,recordedAt,contract);
    }
    private static boolean boundary(Map<String,Object> p,String key,int value){return p.get(key) instanceof Number&&((Number)p.get(key)).longValue()==value;}
}
