package com.ethk3.novaonepro.strategyv2;
import com.ethk3.novaonepro.ResearchSemanticsGeneratedR967;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DbStore;
import java.io.*;
import java.util.*;

/** P01 protocol only: bounded invisible sample staging, then one fenced learner/publication CAS. */
public final class AtomNetPublicationR31 {
    private AtomNetPublicationR31() {}
    public static final String VERSION="R32_ATOMNET_COMPLETE_PUBLICATION_2";
    public static final int REVISION=8,MAX_SAMPLES=120,MAX_STAGE_ROWS=32;
    public static final long MAX_STAGE_BINDS=65536,MAX_RESERVED_SAMPLE_BYTES=128L<<20;
    private static final String[] BASE_DDL={
        "CREATE TABLE IF NOT EXISTS r33_atomnet_progress_head(owner TEXT PRIMARY KEY,publication_id TEXT NOT NULL,dataset_hash TEXT NOT NULL,state_hash TEXT NOT NULL,numerical_abi TEXT NOT NULL,effective_phase TEXT NOT NULL,materialized_samples INTEGER NOT NULL,materialization_required_samples INTEGER NOT NULL,pretrain_samples INTEGER NOT NULL,online_position_updates INTEGER NOT NULL,epoch INTEGER NOT NULL,phase_offset INTEGER NOT NULL,complete_issue TEXT NOT NULL,partial_issue TEXT NOT NULL,next_position INTEGER NOT NULL,model_hash TEXT,published_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r31_atomnet_publication(publication_id TEXT PRIMARY KEY,operator_version TEXT NOT NULL,owner TEXT NOT NULL,dataset_hash TEXT NOT NULL,previous_state_hash TEXT NOT NULL,state_hash TEXT NOT NULL,state_ref BLOB NOT NULL,model_hash TEXT,weights_hash TEXT,weights_ref BLOB,model_available_at INTEGER,through_ordinal INTEGER NOT NULL,materialized_samples INTEGER NOT NULL,first_sample INTEGER NOT NULL,sample_count INTEGER NOT NULL,sample_bytes INTEGER NOT NULL,sample_digest TEXT NOT NULL,dataset_ref BLOB,dataset_payload_hash TEXT,status TEXT NOT NULL CHECK(status IN ('PREPARED','PUBLISHED')),created_at INTEGER NOT NULL,published_at INTEGER)",
        "CREATE TABLE IF NOT EXISTS r31_atomnet_sample_stage(publication_id TEXT NOT NULL,sample_index INTEGER NOT NULL,issue TEXT NOT NULL,position INTEGER NOT NULL,features BLOB NOT NULL,hit INTEGER NOT NULL,number_class INTEGER NOT NULL,payload_hash TEXT NOT NULL,PRIMARY KEY(publication_id,sample_index))",
        TrainingSamplesR24.DDL,
        "CREATE INDEX IF NOT EXISTS r31_atomnet_publication_samples ON r31_atomnet_publication(dataset_hash,status,first_sample)",
        "CREATE INDEX IF NOT EXISTS r32_atomnet_active_material ON r31_atomnet_publication(owner,dataset_hash,sample_count,sample_bytes) WHERE status='PUBLISHED' AND sample_count>0",
        "CREATE INDEX IF NOT EXISTS r32_atomnet_pending_parent ON r31_atomnet_publication(owner,dataset_hash,previous_state_hash,sample_count,sample_bytes) WHERE status='PREPARED'",
        "CREATE INDEX IF NOT EXISTS r32_atomnet_complete_recovery ON r31_atomnet_publication(owner,dataset_hash,through_ordinal DESC,published_at DESC,publication_id DESC) WHERE status='PUBLISHED' AND model_hash IS NOT NULL",
        "CREATE TRIGGER IF NOT EXISTS r31_atomnet_stage_no_update BEFORE UPDATE ON r31_atomnet_sample_stage BEGIN SELECT RAISE(ABORT,'R31_ATOM_SAMPLE_IMMUTABLE'); END",
        "CREATE TABLE IF NOT EXISTS r34_atomnet_optimizer_step(publication_id TEXT PRIMARY KEY,previous_state_hash TEXT NOT NULL,state_hash TEXT NOT NULL,dataset_hash TEXT NOT NULL,role TEXT NOT NULL CHECK(role IN ('H_TRAIN','ONLINE_RESEARCH')),source_key TEXT NOT NULL,input_hash TEXT NOT NULL,adam_step INTEGER NOT NULL CHECK(adam_step>0),sample_count INTEGER NOT NULL CHECK(sample_count>0),gradient_norm REAL NOT NULL CHECK(gradient_norm>=0),parameter_change REAL NOT NULL CHECK(parameter_change>=0),batch_loss REAL NOT NULL,recorded_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r34_atomnet_unavailable_label(dataset_hash TEXT NOT NULL,issue TEXT NOT NULL,role_window TEXT NOT NULL,source_revision INTEGER NOT NULL,first_seen_at INTEGER NOT NULL,reason TEXT NOT NULL,recorded_at INTEGER NOT NULL,PRIMARY KEY(dataset_hash,issue))",
        FutureModelRegistrationR34.DEFINITION,
        FutureModelRegistrationR34.GUARD,
        AtomNetSampleArchiveR324.SAMPLE_DELETE_GUARD
    };
    public static final String[] DDL;
    static {List<String> all=new ArrayList<>(Arrays.asList(BASE_DDL));Collections.addAll(all,AtomNetSampleArchiveR324.DDL);DDL=all.toArray(new String[0]);}
    private static final String[][] TABLES={
        {FutureModelRegistrationR34.TABLE,FutureModelRegistrationR34.COLUMNS},
        {"r34_atomnet_optimizer_step","publication_id,previous_state_hash,state_hash,dataset_hash,role,source_key,input_hash,adam_step,sample_count,gradient_norm,parameter_change,batch_loss,recorded_at"},
        {"r34_atomnet_unavailable_label","dataset_hash,issue,role_window,source_revision,first_seen_at,reason,recorded_at"},
        {"r33_atomnet_progress_head","owner,publication_id,dataset_hash,state_hash,numerical_abi,effective_phase,materialized_samples,materialization_required_samples,pretrain_samples,online_position_updates,epoch,phase_offset,complete_issue,partial_issue,next_position,model_hash,published_at"},
        {"r31_atomnet_publication","publication_id,operator_version,owner,dataset_hash,previous_state_hash,state_hash,state_ref,model_hash,weights_hash,weights_ref,model_available_at,through_ordinal,materialized_samples,first_sample,sample_count,sample_bytes,sample_digest,dataset_ref,dataset_payload_hash,status,created_at,published_at"},
        {"r31_atomnet_sample_stage","publication_id,sample_index,issue,position,features,hit,number_class,payload_hash"}
    };
    /** Startup/migration journal entry only; production preparation calls requireReady, never this method. */
    public static void ensureSchemaR31(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException("R31_ATOMNET_MIGRATION_TRANSACTION_REQUIRED");
        String old="CREATE TRIGGER r31_atomnet_stage_published_no_delete BEFORE DELETE ON r31_atomnet_sample_stage BEGIN SELECT RAISE(ABORT,'R31_ATOM_PUBLISHED_SAMPLE_PROTECTED'); END";
        String next=AtomNetSampleArchiveR324.SAMPLE_DELETE_GUARD.replace(" IF NOT EXISTS "," ");boolean replace=false;
        try(Cursor c=db.rawQuery("SELECT sql FROM sqlite_master WHERE type='trigger' AND name='r31_atomnet_stage_published_no_delete'",null)){if(c.moveToFirst()){String actual=c.getString(0).replace(" IF NOT EXISTS "," ").trim();if(actual.equals(old))replace=true;else if(!actual.equals(next))throw new IllegalStateException("R324_SAMPLE_DELETE_GUARD_UNKNOWN_DRIFT");}}
        if(replace)db.execSQL("DROP TRIGGER r31_atomnet_stage_published_no_delete");
        for(String ddl:DDL)db.execSQL(ddl);requireReady(db);
    }
    public static String[][] schemaObjectsR31(){List<String[]> objects=new ArrayList<>(Arrays.asList(new String[][]{{"table",FutureModelRegistrationR34.TABLE},{"trigger",FutureModelRegistrationR34.TRIGGER},{"table","r34_atomnet_optimizer_step"},{"table","r34_atomnet_unavailable_label"},{"table","r33_atomnet_progress_head"},{"table","r31_atomnet_publication"},{"table","r31_atomnet_sample_stage"},{"index",TrainingSamplesR24.INDEX},{"index","r31_atomnet_publication_samples"},{"index","r32_atomnet_active_material"},{"index","r32_atomnet_pending_parent"},{"index","r32_atomnet_complete_recovery"},{"trigger","r31_atomnet_stage_no_update"},{"trigger","r31_atomnet_stage_published_no_delete"}}));Collections.addAll(objects,AtomNetSampleArchiveR324.schemaObjects());return objects.toArray(new String[0][]);}
    public static void requireReady(SQLiteDatabase db){DatabaseCoordinator.requireSchemaObjectsR31(db,"R31_ATOMNET_PUBLICATION",TABLES,new String[][]{{"trigger",FutureModelRegistrationR34.TRIGGER},{"index",TrainingSamplesR24.INDEX},{"index","r31_atomnet_publication_samples"},{"index","r32_atomnet_active_material"},{"index","r32_atomnet_pending_parent"},{"index","r32_atomnet_complete_recovery"},{"trigger","r31_atomnet_stage_no_update"},{"trigger","r31_atomnet_stage_published_no_delete"}});AtomNetSampleArchiveR324.requireReady(db);}
    static void requireConsumerSchemaR342(SQLiteDatabase db) {
        requireReady(db);
        com.ethk3.novaonepro.SchemaDomainCoordinatorR926.requireExactR31Definitions(db, "R342_ATOMNET_PUBLICATION", DDL);
    }
    /** This is a storage observation, not permission to drop protected originals.
     * Capacity is a resource bound; it must not be reported as an algorithm quota
     * or as proof that archive/readback/reclamation is implemented. */
    public static Map<String,Object> storageHealthR32(SQLiteDatabase db){
        requireReady(db);Map<String,Object> out=new LinkedHashMap<>();
        try(Cursor c=db.rawQuery("SELECT count(*),coalesce(sum(sample_count),0),coalesce(sum(sample_bytes),0),coalesce(sum(CASE WHEN status='PREPARED' THEN 1 ELSE 0 END),0),coalesce(sum(CASE WHEN status='PUBLISHED' THEN 1 ELSE 0 END),0),coalesce(sum(CASE WHEN status='PUBLISHED' AND model_hash IS NOT NULL THEN 1 ELSE 0 END),0) FROM r31_atomnet_publication",null)){
            if(!c.moveToFirst())throw new IllegalStateException("R32_ATOM_STORAGE_CENSUS_MISSING");
            long publications=c.getLong(0),samples=c.getLong(1),bytes=c.getLong(2);
            out.put("publicationRows",publications);out.put("reservedSampleRows",samples);out.put("reservedSampleBytes",bytes);
            out.put("preparedPublicationRows",c.getLong(3));out.put("publishedPublicationRows",c.getLong(4));out.put("publishedModelRows",c.getLong(5));
            out.put("publicationRowLimit",4096L);out.put("reservedSampleRowLimit",100000L);out.put("reservedSampleByteLimit",MAX_RESERVED_SAMPLE_BYTES);
            out.put("historicalRowsAreAdmissionQuota",false);
        }
        String activeDataset=null,activeParent="";
        try(Cursor c=db.rawQuery("SELECT dataset_hash,state_hash FROM r29_model_checkpoint WHERE owner=? LIMIT 1",new String[]{AtomNetSessionR30.OWNER})){if(c.moveToFirst()){activeDataset=c.getString(0);activeParent=c.getString(1);}}
        if(activeDataset==null){out.put("newPublicationAdmission","NO_ACTIVE_LEARNER_YET;CHECK_BEFORE_FIRST_RESERVATION");}
        else{ReservationR32 active=reservationR32(db,activeDataset,activeParent);out.put("activeDatasetHash",activeDataset);out.put("activeParentStateHash",activeParent);out.put("activeReservationPublicationRows",active.rows);out.put("activeReservationSampleRows",active.samples);out.put("activeReservationSampleBytes",active.bytes);out.put("activePublicationRowsRemaining",Math.max(0,4096-active.rows));out.put("activeSampleRowsRemaining",Math.max(0,100000-active.samples));out.put("activeSampleBytesRemaining",Math.max(0,MAX_RESERVED_SAMPLE_BYTES-active.bytes));out.put("newPublicationAdmission",active.within(0,0)?"WITHIN_ACTIVE_RESERVATION_LIMITS_ARTIFACT_CAPACITY_SEPARATE":"RESOURCE_WAIT_ACTIVE_RESERVATION_CAPACITY");}
        out.put("admissionScope","CURRENT_OWNER_DATASET_MATERIALIZED_SEGMENTS_PLUS_CURRENT_PARENT_PREPARED_RESERVATIONS;HISTORICAL_NO_SAMPLE_PUBLICATIONS_ARE_NOT_ACTIVE_SLOTS");
        out.put("historicalEvidenceDisposition","PUBLICATION_IDENTITIES_RETAINED;VERIFIED_SAMPLE_ARCHIVES_READABLE;HOT_CAS_DUPLICATES_MAY_MOVE_TO_LOSSLESS_COLD_TIER");
        out.put("artifactRootByteLimit",256L<<20);out.put("artifactRootFileLimit",8192L);
        out.put("artifactRootUsage","NOT_MEASURED_BY_THIS_SQL_QUERY");
        out.put("inferencePublicationPolicy","COMPLETE_ISSUES_ONLY_FROM_V2;LEGACY_V1_PARTIAL_ROWS_REMAIN_ORIGINALS");
        out.put("coldArchiveReclamationImplemented",true);
        out.put("archiveMaintenance",AtomNetSampleArchiveR324.maintenanceHealth(db));
        try(Cursor c=db.rawQuery("SELECT count(*),coalesce(sum(row_count),0) FROM r324_atomnet_sample_archive",null)){if(c.moveToFirst()){out.put("coldSampleArchiveSegments",c.getLong(0));out.put("coldSampleArchiveRows",c.getLong(1));}}
        out.put("remainingValidation","DEVICE_BACKGROUND_AND_CRASH_RECOVERY;NATURAL_LONG_RUNNING_CAPACITY;NO_FUTURE_QUALITY_INFERENCE");
        out.put("physicalReleaseAccounting","SQLITE_ROW_RETIREMENT_ONLY_REUSES_PAGES;COLD_PHYSICAL_BYTES_AND_CLAIMED_GC_UNLINKS_ACCOUNTED_SEPARATELY");
        out.put("sourceFiles",Arrays.asList("AtomNetPublicationR31.java","AtomNetStoreR30.java","CheckpointArtifactsR26.java","CheckpointReferencesR26.java","CheckpointGcStoreR31.java","MainlineModelBindingR31.java","ReportAttachmentClosureCP12.java"));
        out.put("status","MEASURED_CAPACITY_AND_ARCHIVE_ACTIVITY_NOT_LONG_TERM_PASS");return out;
    }
    static final class ReservationR32 {
        final long rows,samples,bytes;
        ReservationR32(long rows,long samples,long bytes){if(rows<0||samples<0||bytes<0)throw new IllegalStateException("R32_ATOM_RESERVATION_NEGATIVE");this.rows=rows;this.samples=samples;this.bytes=bytes;}
        boolean within(long addSamples,long addBytes){return addSamples>=0&&addBytes>=0&&rows<4096&&samples<=100000-addSamples&&bytes<=MAX_RESERVED_SAMPLE_BYTES-addBytes;}
    }
    /** Published optimizer-only checkpoints are historical evidence, not active
     * staging slots. The current materialized dataset and only PREPARED work
     * fenced to the current parent retain their declared resource reservations.
     * This does not release or delete one byte of historical evidence. */
    static ReservationR32 reservationR32(SQLiteDatabase db,String dataset,String parent){
        try(Cursor c=db.rawQuery("SELECT count(*),coalesce(sum(sample_count),0),coalesce(sum(sample_bytes),0) FROM (SELECT sample_count,sample_bytes FROM r31_atomnet_publication WHERE owner=? AND dataset_hash=? AND status='PUBLISHED' AND sample_count>0 AND NOT EXISTS(SELECT 1 FROM r324_atomnet_sample_archive a WHERE a.publication_id=r31_atomnet_publication.publication_id) UNION ALL SELECT sample_count,sample_bytes FROM r31_atomnet_publication WHERE owner=? AND dataset_hash=? AND previous_state_hash=? AND status='PREPARED')",
                new String[]{AtomNetSessionR30.OWNER,dataset,AtomNetSessionR30.OWNER,dataset,parent})){
            if(!c.moveToFirst())throw new IllegalStateException("R32_ATOM_RESERVATION_UNAVAILABLE");return new ReservationR32(c.getLong(0),c.getLong(1),c.getLong(2));
        }
    }
    static void requireReservationCapacityR32(SQLiteDatabase db,String dataset,String parent,long addSamples,long addBytes){
        ReservationR32 active=reservationR32(db,dataset,parent);
        if(!active.within(addSamples,addBytes))throw new Dependency("ACTIVE_RESERVATION_CAPACITY_ROWS="+active.rows+"_SAMPLES="+active.samples+"_BYTES="+active.bytes+"_ORIGINALS_RETAINED");
    }
    public static final class Dependency extends IllegalStateException implements FailureDispositionR31.ClassifiedFailure {
        Dependency(String message){super("R31_ATOMNET_"+message);}public String failureCategory(){return "DEPENDENCY";}public String operation(){return "ATOMNET_PUBLICATION";}public String phase(){return "PREPARE_OR_PUBLISH";}public String commitOutcomeName(){return "NOT_SUBMITTED";}
    }
    /** Admission happens before copy/encoding/sample construction; it is not a measured heap-free claim. */
    public static MemoryBudgetR31.Lease workReservationR31(AtomNetSessionR30 state){
        long stateBound=state.serializedBoundR31(),sampleBound=MAX_SAMPLES*(512L+8L*state.input);
        long bytes=2L*1024*1024+6*stateBound+3*sampleBound+72L*state.trainer.net.parameterCount()+64L*(state.input+512)*8;
        if(stateBound>64L<<20)throw new Dependency("CHECKPOINT_SERIALIZED_CAPACITY");
        MemoryBudgetR31.Admission a=MemoryBudgetR31.processBudget().tryAcquire("atomnet-prepare-and-encode",MemoryBudgetR31.Kind.MODEL,bytes,()->Thread.currentThread().isInterrupted());if(!a.acquired())throw new MemoryBudgetR31.CapacityWait(a.reason);return a.lease;
    }
    static String currentStateHash(SQLiteDatabase db){try(Cursor c=db.rawQuery("SELECT state_hash FROM r29_model_checkpoint WHERE owner=? LIMIT 1",new String[]{AtomNetSessionR30.OWNER})){return c.moveToFirst()?c.getString(0):"";}}
    private static long parentMaterializedR31(SQLiteDatabase ro,String hash,String dataset){
        if(hash.isEmpty())return 0;
        try(Cursor parent=ro.rawQuery("SELECT materialized_samples,dataset_hash FROM r31_atomnet_publication WHERE owner=? AND state_hash=? AND status='PUBLISHED' LIMIT 1",new String[]{AtomNetSessionR30.OWNER,hash})){if(parent.moveToFirst()){if(!dataset.equals(parent.getString(1))||parent.getLong(0)<0)throw new IllegalStateException("R31_ATOM_PARENT_BINDING");return parent.getLong(0);}}
        // Inline pre-R31 checkpoints have no publication manifest. Decode only here, outside the writer.
        try(Cursor parent=ro.rawQuery("SELECT artifact FROM r29_model_checkpoint WHERE state_hash=? AND owner IN (?,?) LIMIT 1",new String[]{hash,AtomNetSessionR30.OWNER,AtomNetSessionR30.LEGACY_OWNER})){if(parent.moveToFirst()){AtomNetSessionR30 original=AtomNetSessionR30.decode(ro,parent.getBlob(0),hash);if(!dataset.equals(original.datasetHash))throw new IllegalStateException("R31_ATOM_PARENT_BINDING");return original.materializedSamples;}}
        throw new Dependency("PARENT_CHECKPOINT_SOURCE_NOT_AVAILABLE_RESTORE_REQUIRED");
    }
    static String sampleHash(Object[] args){try{ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);out.writeUTF((String)args[0]);out.writeInt(((Number)args[1]).intValue());out.writeUTF((String)args[2]);out.writeInt(((Number)args[3]).intValue());byte[] features=(byte[])args[4];out.writeInt(features.length);out.write(features);out.writeInt(((Number)args[5]).intValue());out.writeInt(((Number)args[6]).intValue());out.close();return StatsR27.sha256(bytes.toByteArray());}catch(IOException impossible){throw new IllegalStateException(impossible);}}
    private static final class SampleRow {
        final int index,position,hit,number;final String issue,hash;final byte[] features;
        SampleRow(ResearchWriteQueueR27.Op op,AtomNetSessionR30 state){Object[] a=op.args;if(a==null||a.length!=7||!state.datasetHash.equals(a[0]))throw new IllegalArgumentException("R31_ATOM_SAMPLE_BINDING");index=((Number)a[1]).intValue();issue=(String)a[2];position=((Number)a[3]).intValue();features=(byte[])a[4];hit=((Number)a[5]).intValue();number=((Number)a[6]).intValue();if(features.length!=state.input*8||index<0||position!=Math.floorMod(index,10)+1||hit<0||hit>1||number<0||number>9)throw new IllegalArgumentException("R31_ATOM_SAMPLE_IDENTITY");hash=sampleHash(a);}
        long bytes(){return features.length+3L*issue.length()+128;}
    }
    public static final class Prepared implements AutoCloseable {
        public final String id,stateHash,previousStateHash,datasetHash;public final ModelSurfaceProviderR30.FrozenModelRef model;
        private final CheckpointArtifactsR26.Prepared stateFile,modelFile,datasetFile;
        private final byte[] stateRef,modelRef,datasetRef;private final String datasetPayloadHash,sampleDigest;private final long now,sampleBytes,through,materialized;
        private final int first;private final List<SampleRow> samples;private boolean closed;
        private Prepared(DbStore store,SQLiteDatabase ro,ResearchWriteQueueR27.Batch control,AtomNetSessionR30 state,long now,String expectedState)throws IOException{
            if(ro.inTransaction()&&!ro.isReadOnly())throw new IllegalStateException("R31_ATOM_PREPARE_OUTSIDE_WRITER_REQUIRED");
            requireReady(ro);
            if(expectedState==null||!expectedState.isEmpty()&&!expectedState.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("R31_ATOM_EXPECTED_PARENT");
            if(!currentStateHash(ro).equals(expectedState))throw new Dependency("PARENT_CHANGED_BEFORE_PREPARATION");
            state.validateCheckpointR335();
            datasetHash=state.datasetHash;previousStateHash=expectedState;through=state.trainedThroughOrdinal();materialized=state.materializedSamples;
            List<SampleRow> extracted=new ArrayList<>();ResearchWriteQueueR27.Op dataset=null;
            for(Iterator<ResearchWriteQueueR27.Op> i=control.ops.iterator();i.hasNext();){ResearchWriteQueueR27.Op op=i.next();if(op.sql.equals("INSERT OR IGNORE INTO r30_atomnet_sample VALUES(?,?,?,?,?,?,?)")){extracted.add(new SampleRow(op,state));i.remove();}else if(op.sql.equals("INSERT OR IGNORE INTO r30_atomnet_dataset VALUES(?,?,?,?)")){if(dataset!=null)throw new IllegalArgumentException("R31_ATOM_DUPLICATE_DATASET");dataset=op;i.remove();}}
            if(state.materializedSamples<0||state.materializedSamples>(long)state.trainCount+state.selectCount+state.holdoutCount)throw new IllegalArgumentException("R31_ATOM_MATERIALIZED_BOUND");
            if(extracted.size()>MAX_SAMPLES)throw new IllegalArgumentException("R31_ATOM_SAMPLE_SLICE_BOUND");extracted.sort(Comparator.comparingInt(s->s.index));first=extracted.isEmpty()?(int)state.materializedSamples:extracted.get(0).index;StringBuilder digests=new StringBuilder(VERSION);long total=0;
            for(int i=0;i<extracted.size();i++){SampleRow row=extracted.get(i);if(row.index!=first+i)throw new IllegalArgumentException("R31_ATOM_SAMPLE_CONTIGUITY");digests.append('|').append(row.hash);total+=row.bytes();}
            if(state.denseR24()){
                if(extracted.size()%10!=0||first%10!=0||expectedState.isEmpty()!=(dataset!=null))
                    throw new IllegalArgumentException("R24_ATOM_WHOLE_PERIOD");
                int receipts=0,plans=0;
                for(ResearchWriteQueueR27.Op op:control.ops){
                    if(AtomInputStoreR24.BEGIN.equals(op.sql)) {
                        plans++;
                        if(!state.datasetHash.equals(op.args[0])||!state.originalDataset.equals(op.args[1])||
                                !state.planHash.equals(op.args[2]))throw new IllegalStateException("R24_ATOM_WRONG_PLAN");
                    }
                    if(!AtomInputStoreR24.INSERT.equals(op.sql))continue;
                    int base=receipts++*10;
                    if(!state.datasetHash.equals(op.args[0])||!Integer.valueOf((first+base)/10).equals(op.args[1])
                            ||base>=extracted.size())throw new IllegalStateException("R24_ATOM_RECEIPT_ORDER");
                    StringBuilder ten=new StringBuilder(640);
                    for(int j=0;j<10;j++){
                        SampleRow part=extracted.get(base+j);
                        if(!part.issue.equals(op.args[3])||part.position!=j+1)throw new IllegalStateException("R24_ATOM_TORN_ISSUE");
                        ten.append(part.hash);
                    }
                    if(!ten.toString().equals(op.args[9]))throw new IllegalStateException("R24_ATOM_TORN_SAMPLES");
                }
                if(plans!=(dataset==null?0:1)||receipts*10!=extracted.size())throw new IllegalStateException("R24_ATOM_RECEIPT_COUNT");
            }
            long parentMaterialized=parentMaterializedR31(ro,previousStateHash,datasetHash);if(parentMaterialized+extracted.size()!=state.materializedSamples||!extracted.isEmpty()&&first!=parentMaterialized)throw new IllegalStateException("R31_ATOM_MATERIALIZED_CURSOR_DELTA");samples=Collections.unmodifiableList(extracted);sampleBytes=total;sampleDigest=StatsR27.sha256(digests.toString());
            byte[] encoded=state.encode();if(encoded.length>state.serializedBoundR31())throw new IllegalStateException("R31_ATOM_SOURCE_BOUND_DRIFT");stateHash=StatsR27.sha256(encoded);id=HashingSU1.fields(VERSION,AtomNetSessionR30.OWNER,datasetHash,previousStateHash,stateHash,sampleDigest);long publicationAt=now;try(Cursor prior=ro.rawQuery("SELECT created_at FROM r31_atomnet_publication WHERE publication_id=?",new String[]{id})){if(prior.moveToFirst())publicationAt=prior.getLong(0);}this.now=publicationAt;if(this.now<=0)throw new IllegalStateException("R31_ATOM_MANIFEST_CREATED_AT");
            CheckpointArtifactsR26 files=CheckpointArtifactsR26.forStore(store);CheckpointArtifactsR26.Prepared s=null,m=null,d=null;ModelSurfaceProviderR30.FrozenModelRef frozen=null;boolean complete=false;
            try{s=files.prepareLearnerStateR24(encoded);if(state.consumableR31()){byte[] weights=state.trainer.net.encode();m=files.prepareLease(weights);frozen=ModelSurfaceProviderR30.FrozenModelRef.publishedR31(weights,through,this.now,m.reference());}if(dataset!=null){byte[] bytes=(byte[])dataset.args[1];if(!datasetHash.equals(dataset.args[0])||!StatsR27.sha256(bytes).equals(dataset.args[2]))throw new IllegalArgumentException("R31_ATOM_DATASET_BINDING");d=files.prepareLease(bytes);}stateFile=s;modelFile=m;datasetFile=d;stateRef=s.reference();modelRef=m==null?null:m.reference();datasetRef=d==null?null:d.reference();datasetPayloadHash=dataset==null?null:(String)dataset.args[2];model=frozen;complete=true;}
            finally{if(!complete){if(s!=null)s.close();if(m!=null)m.close();if(d!=null)d.close();}}
        }
        public int sampleCount(){return samples.size();}
        public List<ResearchWriteQueueR27.Batch> stagingBatches(){
            if(closed)throw new IllegalStateException("R31_ATOM_PREPARED_CLOSED");List<ResearchWriteQueueR27.Batch> result=new ArrayList<>();ResearchWriteQueueR27.Batch manifest=new ResearchWriteQueueR27.Batch();
            manifest.guardBefore(db->{requireReady(db);try(Cursor old=db.rawQuery("SELECT state_hash,sample_digest,sample_count FROM r31_atomnet_publication WHERE publication_id=?",new String[]{id})){if(old.moveToFirst()){if(!stateHash.equals(old.getString(0))||!sampleDigest.equals(old.getString(1))||samples.size()!=old.getInt(2))throw new IllegalStateException("R31_ATOM_MANIFEST_CONFLICT");return 0;}}
                // The checkpoint CAS below rejects a stale parent. Old completed runs
                // and obsolete prepared generations remain preserved, but cannot consume
                // every future learner's finite active reservation slots forever.
                requireReservationCapacityR32(db,datasetHash,previousStateHash,samples.size(),sampleBytes);return 0;});
            manifest.add("INSERT OR IGNORE INTO r31_atomnet_publication VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,'PREPARED',?,NULL)",id,VERSION,AtomNetSessionR30.OWNER,datasetHash,previousStateHash,stateHash,stateRef,model==null?null:model.modelHash,model==null?null:model.weightsHash,modelRef,model==null?null:model.availableAt,through,materialized,first,samples.size(),sampleBytes,sampleDigest,datasetRef,datasetPayloadHash,now);result.add(manifest);
            ResearchWriteQueueR27.Batch current=null;long bytes=0;int count=0;
            for(SampleRow row:samples){long next=row.bytes()+id.length()+row.hash.length();if(next>MAX_STAGE_BINDS)throw new IllegalArgumentException("R31_ATOM_SINGLE_SAMPLE_BIND_BOUND");if(current==null||count>=MAX_STAGE_ROWS||bytes+next>MAX_STAGE_BINDS){current=new ResearchWriteQueueR27.Batch();result.add(current);bytes=0;count=0;}current.add("INSERT OR IGNORE INTO r31_atomnet_sample_stage VALUES(?,?,?,?,?,?,?,?)",id,row.index,row.issue,row.position,row.features,row.hit,row.number,row.hash);bytes+=next;count++;}
            return Collections.unmodifiableList(result);
        }
        /** Full staging verification/codec read is deliberately outside the writer. Final CAS only rechecks bounded identities/counts. */
        public void verifyPrepared(SQLiteDatabase ro){requireReady(ro);if(!stateHash.equals(StatsR27.sha256(CheckpointArtifactsR26.resolveSerializedR31(ro,stateRef))))throw new IllegalStateException("R31_ATOM_STAGED_STATE_CHECKSUM");if(model!=null&&!model.weightsHash.equals(StatsR27.sha256(CheckpointArtifactsR26.resolveSerializedR31(ro,modelRef))))throw new IllegalStateException("R31_ATOM_STAGED_MODEL_CHECKSUM");if(datasetRef!=null&&!datasetPayloadHash.equals(StatsR27.sha256(CheckpointArtifactsR26.resolveSerializedR31(ro,datasetRef))))throw new IllegalStateException("R31_ATOM_STAGED_DATASET_CHECKSUM");StringBuilder hashes=new StringBuilder(VERSION);int count=0;try(Cursor c=ro.rawQuery("SELECT sample_index,issue,position,features,hit,number_class,payload_hash FROM r31_atomnet_sample_stage WHERE publication_id=? ORDER BY sample_index",new String[]{id})){while(c.moveToNext()){String actual=sampleHash(new Object[]{datasetHash,c.getInt(0),c.getString(1),c.getInt(2),c.getBlob(3),c.getInt(4),c.getInt(5)});if(count>=samples.size()||c.getInt(0)!=first+count||!samples.get(count).hash.equals(actual)||!actual.equals(c.getString(6)))throw new IllegalStateException("R31_ATOM_SAMPLE_STAGING_MISMATCH");hashes.append('|').append(actual);count++;}}if(count!=samples.size()||!sampleDigest.equals(StatsR27.sha256(hashes.toString())))throw new Dependency("SAMPLE_STAGING_INCOMPLETE");}
        // A pre-training step publishes one new optimizer checkpoint. It
        // has no sample rows, model, online label, or input dataset to
        // stage. Its manifest and parent comparison can therefore share
        // one writer transaction. All files are still durable and read
        // back outside the writer; no gradient or epoch is coalesced.
        boolean trainingOnly(AtomNetSessionR30 state){
            return state.denseR24()&&state.cachePeriod==state.cacheEndR24()&&state.completeIssue.isEmpty()
                    &&state.partialIssue.isEmpty()&&state.trainer.onlineSteps==0&&TrainingSamplesR24.preparing(state.phase)
                    &&!previousStateHash.isEmpty()&&samples.isEmpty()&&model==null&&datasetRef==null;
        }
        private int checkManifest(SQLiteDatabase db){
            try(Cursor manifest=db.rawQuery("SELECT state_hash,sample_digest,sample_count,state_ref,model_hash,weights_ref,model_available_at,through_ordinal,materialized_samples,previous_state_hash,dataset_hash,dataset_ref,dataset_payload_hash,owner,operator_version,first_sample,sample_bytes,created_at FROM r31_atomnet_publication WHERE publication_id=?",new String[]{id})){if(!manifest.moveToFirst()||!stateHash.equals(manifest.getString(0))||!sampleDigest.equals(manifest.getString(1))||samples.size()!=manifest.getInt(2)||!Arrays.equals(stateRef,manifest.getBlob(3))||!Objects.equals(model==null?null:model.modelHash,manifest.getString(4))||!Arrays.equals(modelRef,manifest.getBlob(5))||model!=null&&model.availableAt!=manifest.getLong(6)||through!=manifest.getLong(7)||materialized!=manifest.getLong(8)||!previousStateHash.equals(manifest.getString(9))||!datasetHash.equals(manifest.getString(10))||!Arrays.equals(datasetRef,manifest.getBlob(11))||!Objects.equals(datasetPayloadHash,manifest.getString(12))
                    ||!AtomNetSessionR30.OWNER.equals(manifest.getString(13))||!VERSION.equals(manifest.getString(14))
                    ||first!=manifest.getLong(15)||sampleBytes!=manifest.getLong(16)||now!=manifest.getLong(17))return -1;}
            try(Cursor count=db.rawQuery("SELECT count(*) FROM r31_atomnet_sample_stage WHERE publication_id=?",new String[]{id})){
                if(!count.moveToFirst()||count.getInt(0)!=samples.size())return -1;
            }
            return 0;
        }
        public ResearchWriteQueueR27.Batch publicationBatch(ResearchWriteQueueR27.Batch control,AtomNetSessionR30 state){
            return publicationBatch(control,state,false);
        }
        ResearchWriteQueueR27.Batch publicationBatch(ResearchWriteQueueR27.Batch control,AtomNetSessionR30 state,boolean inline){
            if(closed)throw new IllegalStateException("R31_ATOM_PREPARED_CLOSED");
            if(inline){
                if(!trainingOnly(state))throw new IllegalArgumentException("R24_ATOM_INLINE_SCOPE");
                var staged=stagingBatches();
                if(staged.size()!=1)throw new IllegalStateException("R24_ATOM_INLINE_STAGE");
                TrainingSamplesR24.join(control,staged.get(0),id,stateHash,this::checkManifest);
            }
            control.guardBefore(db->{
                requireReady(db);
                String current=currentStateHash(db);
                if(!previousStateHash.equals(current)&&!stateHash.equals(current))return -1;
                return inline?0:checkManifest(db);
            });
            if(state.denseR24())AtomInputStoreR24.guard(control,state);
            AtomNetStoreR30.checkpointReferenceR31(control,state,stateHash,stateRef,now);
            // Same fenced CAS and SQLite commit as the checkpoint; rollback cannot advance this head.
            String effectivePhase=state.cachePeriod<state.cacheEndR24()?"MATERIALIZE":state.phase;
            control.add("INSERT OR REPLACE INTO r33_atomnet_progress_head VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,CAST((julianday('now')-2440587.5)*86400000 AS INTEGER))",
                    AtomNetSessionR30.OWNER,id,datasetHash,stateHash,ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256,effectivePhase,
                    state.materializedSamples,(long)state.trainCount+state.selectCount,state.pretrainSamples,state.trainer.onlineSteps,
                    state.epoch,state.offset,state.completeIssue,state.partialIssue,state.nextPosition,model==null?null:model.modelHash);
            if(datasetRef!=null)control.add("INSERT OR IGNORE INTO r30_atomnet_dataset VALUES(?,?,?,?)",datasetHash,datasetRef,datasetPayloadHash,now);
            if(model!=null)control.add("INSERT OR IGNORE INTO r30_model_artifact VALUES(?,?,?,?,?)",model.modelHash,AtomNetSessionR30.ABI,modelRef,through,now);
            control.add("UPDATE r31_atomnet_publication SET status='PUBLISHED',published_at=coalesce(published_at,CAST((julianday('now')-2440587.5)*86400000 AS INTEGER)) WHERE publication_id=?",id);return control;
        }
        @Override public void close(){if(closed)return;closed=true;stateFile.close();if(modelFile!=null)modelFile.close();if(datasetFile!=null)datasetFile.close();}
    }
    public static Prepared prepare(DbStore store,SQLiteDatabase ro,ResearchWriteQueueR27.Batch batch,AtomNetSessionR30 state,long now,String expectedStateHash)throws IOException{return new Prepared(store,ro,batch,state,now,expectedStateHash);}
}
