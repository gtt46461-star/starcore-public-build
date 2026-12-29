package com.ethk3.novaonepro;

import android.content.ContentValues;
import com.ethk3.novaonepro.strategyv2.SourceWitnessR24;
import com.ethk3.novaonepro.r952.FeatureProofR24;
import com.ethk3.novaonepro.r952.WindowClockR24;
import com.ethk3.novaonepro.r952.TaskBirthR24;
import android.database.Cursor;
import com.ethk3.novaonepro.strategyv2.IssueTimelineR30;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * R926 domain-scoped schema registry and same-user_version migration journal.
 *
 * <p>It is deliberately independent from model/research quality.  A domain stamp authenticates only
 * the DDL objects owned by that domain, so Research/Legacy additions cannot invalidate the Critical
 * startup contract.  Every migration step is individually journaled and idempotent.</p>
 */
public final class SchemaDomainCoordinatorR926 {
    public static final String DOMAIN_CRITICAL = "CRITICAL";
    public static final String DOMAIN_RESEARCH = "RESEARCH";
    public static final String DOMAIN_LEGACY = "LEGACY";
    public static final String TABLE_DOMAIN = "v57_schema_domain_r926";
    public static final String TABLE_JOURNAL = "v57_schema_migration_journal_r926";

    public interface Step { void run(SQLiteDatabase db) throws Exception; }

    public static final class Contract {
        public final String domain;
        public final int revision;
        public final String[] objects;
        public final String contractHash;
        private Contract(Contract declaration) {
            domain=declaration.domain;
            revision=declaration.revision;
            objects=declaration.objects.clone();
            contractHash=declaration.contractHash;
        }
        Contract(String d, int r, String[] names) {
            domain = safe(d);
            revision = r;
            objects = names == null ? new String[0] : names.clone();
            Arrays.sort(objects);
            StringBuilder b = new StringBuilder(domain).append('|').append(revision);
            for (String name : objects) b.append('|').append(safe(name));
            contractHash = V51ChecksumEngine.sha256(b.toString());
        }
    }

    private SchemaDomainCoordinatorR926() {}

    // Not part of the global critical stamp. A previously verified DB36 can
    // legitimately lack the entire frontier. Protect the six objects together.
    private static final class BridgeR35 {
        static final String STEP="R35_TYPED_AND_ORIGIN_V1";
        static final String[] TYPED=com.ethk3.novaonepro.strategyv2.TypedFrontierR24.definitionsR35();
        static final String[] ORIGIN=com.ethk3.novaonepro.r952.ResultOriginR24.definitionsR35();
        static final ExactSchemaR35 FRONTIER=new ExactSchemaR35(TYPED);
        static final ExactSchemaR35 RESULTS=new ExactSchemaR35(ORIGIN);
        static final ExactSchemaR35 DDL=new ExactSchemaR35(TYPED,ORIGIN);
        static final Contract CONTRACT=new Contract("RESEARCH_R35_TYPED_ORIGIN",1,DDL.names());
    }

    public static Contract typedContractR35(){return BridgeR35.CONTRACT;}

    private static boolean bridgeJournalR35(SQLiteDatabase db){
        Contract c=BridgeR35.CONTRACT;
        try(Cursor rows=db.rawQuery("SELECT status,cursor,after_hash FROM "+TABLE_JOURNAL
                +" WHERE domain=? AND revision=? AND step_id=?",
                new String[]{c.domain,String.valueOf(c.revision),BridgeR35.STEP})){
            return rows.moveToFirst()&&"COMPLETED".equals(rows.getString(0))&&"DONE".equals(rows.getString(1))
                    &&fingerprint(db,c).equals(rows.getString(2))&&!rows.moveToNext();
        }
    }

    public static void verifyTypedBridgeR35(SQLiteDatabase db){
        BridgeR35.DDL.verify(db);
        if(!"MATCH".equals(matchReason(db,BridgeR35.CONTRACT))||!bridgeJournalR35(db))
            throw new IllegalStateException("R35_TYPED_SEAL_MISMATCH");
    }

    public static void ensureTypedBridgeR35(SQLiteDatabase db){
        boolean own=!db.inTransaction();
        if(own)db.beginTransaction();
        try{
            ensureInfrastructure(db);
            Contract c=BridgeR35.CONTRACT;
            String reason=matchReason(db,c);
            if("STAMP_MISSING".equals(reason)){
                try(Cursor rows=db.rawQuery("SELECT 1 FROM "+TABLE_JOURNAL+" WHERE domain=? LIMIT 1",
                        new String[]{c.domain})){
                    if(rows.moveToFirst())throw new IllegalStateException("R35_TYPED_PARTIAL_JOURNAL");
                }
                runStep(db,c,BridgeR35.STEP,BridgeR35.DDL::installMissing);
                verifyAndStamp(db,c);
            }else if(!"MATCH".equals(reason))throw new IllegalStateException("R35_TYPED_"+reason);
            verifyTypedBridgeR35(db);
            if(own)db.setTransactionSuccessful();
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R35_TYPED_MIGRATION",failure);}
        finally{if(own)db.endTransaction();}
        if(own)verifyTypedBridgeR35(db);
    }

    private static boolean readyR35(SQLiteDatabase db,ExactSchemaR35 fixture){
        // Standalone bootstrap/old unit owners have no domain registry. Live
        // installations require both the journal and the exact catalog.
        if(!schemaObjectExists(db,TABLE_DOMAIN))return fixture.complete(db);
        try{verifyTypedBridgeR35(db);return true;}
        catch(IllegalStateException unavailable){return false;}
    }
    public static boolean hasDomainRegistryR35(SQLiteDatabase db){return schemaObjectExists(db,TABLE_DOMAIN);}
    public static boolean typedReadyR35(SQLiteDatabase db){return readyR35(db,BridgeR35.FRONTIER);}
    public static boolean originReadyR35(SQLiteDatabase db){return readyR35(db,BridgeR35.RESULTS);}

    /** Independent observation domain. Verify each committed definition before resuming migration. */
    public static void prepareResearchFunnelR344(SQLiteDatabase read, DatabaseCoordinator coordinator,
            java.util.function.BooleanSupplier cancelled) {
        String[] names = {"r344_research_task_window","r344_research_object","r344_research_object_owner"};
        String[] statements = com.ethk3.novaonepro.strategyv2.ResearchStoreR30R1.funnelDefinitionsR344();
        try (var turn=coordinator.new ObservationTurnR35()) {
            for (int i=0;i<names.length;i++) {
                final String name=names[i], statement=statements[i];
                if (cancelled.getAsBoolean()) throw new IllegalStateException("R34_STARTUP_CANCELLED");
                if (funnelObjectCurrentR344(read,name,statement)) continue;
                turn.write(db->{
                    if (cancelled.getAsBoolean()) throw new IllegalStateException("R34_STARTUP_CANCELLED");
                    if (!funnelObjectCurrentR344(db,name,statement)) db.execSQL(statement);
                    if (!funnelObjectCurrentR344(db,name,statement)) throw new IllegalStateException("R344_SCHEMA_RECEIPT_MISSING:"+name);
                    return 0;
                });
                if (!funnelObjectCurrentR344(read,name,statement)) throw new IllegalStateException("R344_SCHEMA_RECEIPT_MISSING:"+name);
            }
        }
    }

    private static boolean funnelObjectCurrentR344(SQLiteDatabase db,String name,String expected) {
        try (Cursor c=db.rawQuery("SELECT sql FROM main.sqlite_master WHERE name=?",new String[]{name})) {
            if (!c.moveToFirst()) return false;
            if (!expected.equals(c.getString(0))) throw new IllegalStateException("R344_SCHEMA_DEFINITION_CONFLICT:"+name);
            return true;
        }
    }

    /** R31 observation schema has its own journal; it cannot invalidate Critical startup. */
    public static Contract r31ObservationContract() {
        return new Contract("RESEARCH_R31_OBSERVATION",
                com.ethk3.novaonepro.strategyv2.SchemaR27.R31_OBSERVATION_REVISION,
                new String[] {"r31_runtime_fault", "r31_runtime_fault_order", "r31_telemetry_counter",
                        "r31_task_observation", "r31_task_control", "r31_migration"});
    }

    /** Called once by the existing R26_RUNTIME_SCHEMA writer, never by a business receipt. */
    public static void migrateR31Observations(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        Contract contract = r31ObservationContract();
        prepareRepairIfDrift(db, contract);
        try {
            runStep(db, contract, "R31_OBSERVATION_V" + contract.revision,
                    com.ethk3.novaonepro.strategyv2.SchemaR27::ensureR31Observations);
            verifyAndStamp(db, contract);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("R31_OBSERVATION_MIGRATION_FAILED", failure);
        }
    }

    public static Contract r31WriteContract() {
        return new Contract("RESEARCH_R31_WRITE",
                com.ethk3.novaonepro.strategyv2.SchemaR27.R31_WRITE_REVISION,
                new String[] {"r31_commit_receipt", "r31_commit_receipt_task", "r31_task_lease",
                        "r31_recovery_clock", "r30_cache_rebuild"});
    }

    /** Lease columns and durable commit receipts change together under the existing schema owner. */
    public static void migrateR31WriteProtocol(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        Contract contract = r31WriteContract();
        prepareRepairIfDrift(db, contract);
        try {
            runStep(db, contract, "R31_WRITE_TASK_PROTOCOL_V1",
                    com.ethk3.novaonepro.strategyv2.SchemaR27::ensureR31WriteProtocol);
            verifyAndStamp(db, contract);
            migrateR335FaultOriginal(db);
            migrateR335CheckpointRecovery(db);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("R31_WRITE_PROTOCOL_MIGRATION_FAILED", failure);
        }
    }

    /** Additive separate domain, always revisited even when the old write protocol is already stamped. */
    public static void migrateR335FaultOriginal(SQLiteDatabase db) throws Exception {
        if(!db.inTransaction())throw new IllegalStateException("R335_FAULT_SCHEMA_OWNER_REQUIRED");
        Contract contract=new Contract(RuntimeFaultOriginalStoreR335.DOMAIN,1,RuntimeFaultOriginalStoreR335.OBJECTS);
        prepareRepairIfDrift(db,contract);
        runStep(db,contract,"R335_FAULT_ORIGINAL_V1",RuntimeFaultOriginalStoreR335::ensureSchema);
        verifyAndStamp(db,contract);
    }

    public static void migrateR335CheckpointRecovery(SQLiteDatabase db) throws Exception {
        if(!db.inTransaction())throw new IllegalStateException("R335_CHECKPOINT_SCHEMA_OWNER_REQUIRED");
        Contract contract=new Contract(com.ethk3.novaonepro.strategyv2.CheckpointRecoveryR335.DOMAIN,2,com.ethk3.novaonepro.strategyv2.CheckpointRecoveryR335.OBJECTS);
        prepareRepairIfDrift(db,contract);
        runStep(db,contract,"R341_CHECKPOINT_RECOVERY_OBSERVATION_V2",com.ethk3.novaonepro.strategyv2.CheckpointRecoveryR335::ensureSchema);
        verifyAndStamp(db,contract);
    }

    /** Complete atom/molecule sets are published independently of the legacy table layout. */
    public static Contract r31AtomPublicationContract() {
        return new Contract("RESEARCH_R31_ATOM_PUBLICATION", 1, new String[] {
                "r31_atom_result_run", "r31_atom_result_chunk", "r31_atom_result_active",
                "r31_atom_score_stage", "r31_atom_contribution_stage", "r31_molecule_stage",
                "r31_atom_run_publication", "r31_atom_score_identity", "r31_atom_contribution_identity",
                "r31_molecule_identity", "r31_atom_score_visible", "r31_molecule_visible",
                "r31_atom_contribution_visible", "r31_atom_score_stage_insert_guard",
                "r31_atom_score_stage_no_update", "r31_atom_score_stage_protect_active",
                "r31_atom_contribution_stage_insert_guard", "r31_atom_contribution_stage_no_update",
                "r31_atom_contribution_stage_protect_active", "r31_molecule_stage_insert_guard",
                "r31_molecule_stage_no_update", "r31_molecule_stage_protect_active",
                "r31_atom_result_chunk_insert_guard", "r31_atom_result_chunk_no_update",
                "r31_atom_result_chunk_protect_active", "r31_atom_run_identity",
                "r31_atom_run_protect_active", "r31_atom_active_insert_guard", "r31_atom_active_update_guard"
        });
    }

    /** The existing startup migration writer is the sole schema owner. */
    public static void migrateR31AtomPublication(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        Contract contract = r31AtomPublicationContract();
        prepareRepairIfDrift(db, contract);
        try {
            runStep(db, contract, "R31_ATOM_PUBLICATION_V1",
                    com.ethk3.novaonepro.strategyv2.AtomPublicationStoreR31::ensureSchemaR31);
            com.ethk3.novaonepro.strategyv2.AtomPublicationStoreR31.requireReadyR31(db);
            verifyAndStamp(db, contract);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("R31_ATOM_PUBLICATION_MIGRATION_FAILED", failure);
        }
    }

    /** R31-B10-C01: typed mainline choice authority (one writer: the certificate transaction). */
    public static Contract r31MainlineChoiceContract() {
        return new Contract(com.ethk3.novaonepro.strategyv2.MainlineChoiceStoreR31.DOMAIN, 1, com.ethk3.novaonepro.strategyv2.MainlineChoiceStoreR31.OBJECTS);
    }

    private static final String[] R31_MAINLINE_LOOKUP_INDEXES={
        "CREATE INDEX IF NOT EXISTS idx_r31_mainline_choice_current ON r31_mainline_choice(selection_fence DESC,created_at DESC) WHERE status IN ('ACTIVE','FALLBACK')",
        "CREATE INDEX IF NOT EXISTS idx_r31_mainline_choice_fence ON r31_mainline_choice(selection_fence)"
    };
    public static boolean isR31MainlineChoiceLookupIndex(String sql){for(String known:R31_MAINLINE_LOOKUP_INDEXES)if(known.equals(sql))return true;return false;}
    private static String mainlineLookupNameR31(String sql){return sql.substring("CREATE INDEX IF NOT EXISTS ".length()).split(" ",2)[0];}
    private static String mainlineLookupFingerprintR31(Contract contract,java.util.List<String> base,int mask){
        java.util.ArrayList<String> rows=new java.util.ArrayList<>(base);
        for(int i=0;i<R31_MAINLINE_LOOKUP_INDEXES.length;i++)if((mask&(1<<i))!=0){String ddl=R31_MAINLINE_LOOKUP_INDEXES[i];rows.add("index|"+mainlineLookupNameR31(ddl)+"|r31_mainline_choice|"+ddl.replaceFirst(" IF NOT EXISTS "," "));}
        java.util.Collections.sort(rows);StringBuilder b=new StringBuilder(contract.domain).append('|').append(contract.revision).append('|').append(contract.contractHash);for(String row:rows)b.append('\n').append(row.length()).append(':').append(row);return V51ChecksumEngine.sha256(b.toString());
    }
    /** Two exact lifecycle-owned query indexes are the only permitted delta.
     * Authenticate the previous domain stamp against the same complete catalogue
     * with one of the four declared index-presence states. This also repairs a
     * missing known index after a committed unit, without accepting any unknown
     * attachment, table/trigger drift, literal change or an untrusted stamp. */
    public static void installR31MainlineChoiceLookupIndex(SQLiteDatabase db,String sql){
        if(!db.inTransaction())throw new IllegalStateException("R31_MAINLINE_LOOKUP_MIGRATION_WRITER_REQUIRED");
        if(!isR31MainlineChoiceLookupIndex(sql))throw new IllegalArgumentException("R31_MAINLINE_LOOKUP_UNDECLARED");
        Contract contract=r31MainlineChoiceContract();String sealed=null;
        try(Cursor c=db.rawQuery("SELECT fingerprint FROM "+TABLE_DOMAIN+" WHERE domain=? AND revision=? AND contract_hash=? AND state='READY'",new String[]{contract.domain,Integer.toString(contract.revision),contract.contractHash})){if(c.moveToFirst())sealed=c.getString(0);}
        if(sealed==null)throw new DatabaseCoordinator.SchemaPendingR31("R31_MAINLINE_LOOKUP","AUTHENTICATED_PRIOR_DOMAIN_REQUIRED");
        java.util.Set<String> wanted=new java.util.HashSet<>(java.util.Arrays.asList(contract.objects));java.util.Map<String,String> known=new java.util.HashMap<>();for(String ddl:R31_MAINLINE_LOOKUP_INDEXES)known.put(mainlineLookupNameR31(ddl),ddl.replaceFirst(" IF NOT EXISTS "," "));
        java.util.ArrayList<String> core=new java.util.ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT type,name,tbl_name,COALESCE(sql,'') FROM sqlite_master WHERE name NOT LIKE 'sqlite_%' ORDER BY type,name",null)){
            while(c.moveToNext()){String kind=safe(c.getString(0)),name=safe(c.getString(1)),table=safe(c.getString(2)),actual=safe(c.getString(3));if(!wanted.contains(name)&&!wanted.contains(table))continue;
                if(known.containsKey(name)){if(!"index".equals(kind)||!"r31_mainline_choice".equals(table)||!known.get(name).equals(actual))throw new DatabaseCoordinator.SchemaPendingR31("R31_MAINLINE_LOOKUP","UNKNOWN_INDEX_DEFINITION:"+name);continue;}
                core.add(kind+'|'+name+'|'+table+'|'+actual);
            }
        }
        boolean authenticated=false;for(int mask=0;mask<4;mask++)if(sealed.equals(mainlineLookupFingerprintR31(contract,core,mask)))authenticated=true;
        if(!authenticated)throw new DatabaseCoordinator.SchemaPendingR31("R31_MAINLINE_LOOKUP","UNRELATED_SCHEMA_DRIFT");
        String before=fingerprint(db,contract);db.execSQL(sql);String installed=null;try(Cursor c=db.rawQuery("SELECT sql FROM sqlite_master WHERE type='index' AND name=?",new String[]{mainlineLookupNameR31(sql)})){if(c.moveToFirst())installed=c.getString(0);}
        if(!sql.replaceFirst(" IF NOT EXISTS "," ").equals(installed))throw new IllegalStateException("R31_MAINLINE_LOOKUP_NOT_EXACT");
        // Every remaining schema object must still be identical after this DDL.
        java.util.Set<String> delta=known.keySet();String coreAfter=fingerprint(db,contract,false,null,delta);
        if(!mainlineLookupFingerprintR31(contract,core,0).equals(coreAfter))throw new IllegalStateException("R31_MAINLINE_LOOKUP_CHANGED_UNRELATED_SCHEMA");
        String after=fingerprint(db,contract);long now=System.currentTimeMillis();
        db.execSQL("INSERT OR REPLACE INTO "+TABLE_JOURNAL+"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code) VALUES(?,?,?,'COMPLETED',1,?,?,?,?,?,'')",new Object[]{contract.domain,contract.revision,"R31_EXACT_LOOKUP_INDEX:"+mainlineLookupNameR31(sql),"EXACT_DECLARED_INDEX_DELTA",before,after,now,now});
        verifyAndStamp(db,contract);
    }

    private static final String R31_MAINLINE_PUBLICATION_LOOKUP="CREATE INDEX IF NOT EXISTS idx_r31_mainline_model_publication ON r31_atomnet_publication(model_hash,weights_hash,published_at DESC,publication_id) WHERE status='PUBLISHED'";
    private static java.util.Map<String,String> publicationAttachmentsR31(SQLiteDatabase db,String table){
        java.util.Map<String,String> known=new java.util.TreeMap<>();
        if("r31_atomnet_publication".equals(table))known.put("idx_r31_mainline_model_publication",R31_MAINLINE_PUBLICATION_LOOKUP);
        for(String ddl:com.ethk3.novaonepro.strategyv2.CheckpointGcStoreR31.referenceGuards(db))if(ddl.contains(" ON \""+table+"\" ")){
            LifecycleSchemaR31.Definition d=new LifecycleSchemaR31.Definition(ddl);known.put(d.name,ddl);
        }return known;
    }
    private static String publicationAttachmentTableR31(SQLiteDatabase db,String sql){
        if(R31_MAINLINE_PUBLICATION_LOOKUP.equals(sql))return "r31_atomnet_publication";
        for(String table:new String[]{"r31_atomnet_publication","r324_atomnet_sample_archive","r31_model_publication_item"})if(sql!=null&&sql.startsWith("CREATE TRIGGER IF NOT EXISTS \"r31_gc_ref_"+table+"_")&&publicationAttachmentsR31(db,table).containsValue(sql))return table;return null;
    }
    public static boolean isR31PublicationAttachment(SQLiteDatabase db,String sql){return publicationAttachmentTableR31(db,sql)!=null;}
    /** Exact GC reference guards and the one query index may attach to these
     * two existing publication domains. Preserve a durable authenticated core
     * in the existing migration journal, rather than enumerating 2^32 states or
     * accepting arbitrary current attachments. A missing declared attachment
     * can be repaired only while the prior stamp and this core proof agree. */
    public static void installR31PublicationAttachment(SQLiteDatabase db,String sql){
        if(!db.inTransaction())throw new IllegalStateException("R31_PUBLICATION_ATTACHMENT_MIGRATION_WRITER_REQUIRED");
        String table=publicationAttachmentTableR31(db,sql);if(table==null)throw new IllegalArgumentException("R31_PUBLICATION_ATTACHMENT_UNDECLARED");
        Contract contract=("r31_atomnet_publication".equals(table)||"r324_atomnet_sample_archive".equals(table))?r31AtomNetPublicationContract():r31ModelPublicationContract();
        java.util.Map<String,String> known=new java.util.TreeMap<>(publicationAttachmentsR31(db,table));
        if("r31_atomnet_publication".equals(table)||"r324_atomnet_sample_archive".equals(table)) {
            // Both tables belong to the same authenticated publication domain.
            // Its core must exclude the complete declared attachment set, so
            // either table's missing guard/index can be repaired after the
            // other table's exact attachments have already been installed.
            known.putAll(publicationAttachmentsR31(db,"r31_atomnet_publication"));
            known.putAll(publicationAttachmentsR31(db,"r324_atomnet_sample_archive"));
        }
        String manifest=V51ChecksumEngine.sha256(known.toString()),step="R31_EXACT_LIFECYCLE_CORE:"+manifest;
        String sealed=null;try(Cursor c=db.rawQuery("SELECT fingerprint FROM "+TABLE_DOMAIN+" WHERE domain=? AND revision=? AND contract_hash=? AND state='READY'",new String[]{contract.domain,Integer.toString(contract.revision),contract.contractHash})){if(c.moveToFirst())sealed=c.getString(0);}
        if(sealed==null)throw new DatabaseCoordinator.SchemaPendingR31("R31_PUBLICATION_ATTACHMENT","AUTHENTICATED_PRIOR_DOMAIN_REQUIRED:"+contract.domain);
        // Definitions are checked even when the completed proof already exists.
        for(java.util.Map.Entry<String,String> definition:known.entrySet())try(Cursor c=db.rawQuery("SELECT sql FROM sqlite_master WHERE name=?",new String[]{definition.getKey()})){
            if(c.moveToFirst()&&!LifecycleSchemaR31.canonical(definition.getValue()).equals(LifecycleSchemaR31.canonical(c.getString(0))))throw new DatabaseCoordinator.SchemaPendingR31("R31_PUBLICATION_ATTACHMENT","UNKNOWN_DEFINITION:"+definition.getKey());
        }
        String before=fingerprint(db,contract),core=fingerprint(db,contract,false,null,known.keySet());boolean trusted=sealed.equals(before)||sealed.equals(core);
        if(!trusted)try(Cursor c=db.rawQuery("SELECT 1 FROM "+TABLE_JOURNAL+" WHERE domain=? AND revision=? AND step_id=? AND status='COMPLETED' AND before_hash=? AND after_hash=? AND cursor=?",new String[]{contract.domain,Integer.toString(contract.revision),step,core,sealed,"EXACT_ATTACHMENT_MANIFEST:"+manifest})){trusted=c.moveToFirst();}
        if(!trusted)throw new DatabaseCoordinator.SchemaPendingR31("R31_PUBLICATION_ATTACHMENT","UNRELATED_SCHEMA_DRIFT:"+contract.domain);
        db.execSQL(sql);LifecycleSchemaR31.Definition target=new LifecycleSchemaR31.Definition(sql);if(!target.present(db))throw new IllegalStateException("R31_PUBLICATION_ATTACHMENT_NOT_EXACT");
        if(!core.equals(fingerprint(db,contract,false,null,known.keySet())))throw new IllegalStateException("R31_PUBLICATION_ATTACHMENT_CHANGED_UNRELATED_SCHEMA");
        String after=fingerprint(db,contract);long now=System.currentTimeMillis();
        db.execSQL("INSERT OR REPLACE INTO "+TABLE_JOURNAL+"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code) VALUES(?,?,?,'COMPLETED',1,?,?,?,?,?,'')",new Object[]{contract.domain,contract.revision,step,"EXACT_ATTACHMENT_MANIFEST:"+manifest,core,after,now,now});
        verifyAndStamp(db,contract);
    }

    /** The existing startup migration writer is the sole schema owner. */
    public static void migrateR31MainlineChoice(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        Contract contract = r31MainlineChoiceContract();
        prepareRepairIfDrift(db, contract);
        try {
            runStep(db, contract, "R31_MAINLINE_CHOICE_V1", com.ethk3.novaonepro.strategyv2.MainlineChoiceStoreR31::ensureSchemaR31);
            verifyAndStamp(db, contract);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("R31_MAINLINE_CHOICE_MIGRATION_FAILED", failure);
        }
    }

    public static Contract r31HistoryImportContract() {
        return new Contract("RESEARCH_R31_HISTORY_IMPORT", 1, new String[] {
                "r31_history_import_run", "r31_history_import_row", "r31_history_import_order",
                "r31_history_import_issue", "r31_history_import_publication",
                "r31_history_import_run_immutable", "r31_history_import_run_keep",
                "r31_history_import_row_no_insert", "r31_history_import_row_no_update",
                "r31_history_import_row_keep"
        });
    }

    /** Completed imports become visible atomically; startup alone installs their schema. */
    public static void migrateR31HistoryImport(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        Contract contract = r31HistoryImportContract();
        prepareRepairIfDrift(db, contract);
        try {
            runStep(db, contract, "R31_HISTORY_IMPORT_V1",
                    com.ethk3.novaonepro.strategyv2.HistoryImportR27::ensureR31PublicationSchema);
            if (!com.ethk3.novaonepro.strategyv2.HistoryImportR27.publicationSchemaReadyReadOnlyR31(db))
                throw new DatabaseCoordinator.SchemaPendingR31("R31_HISTORY_IMPORT_MIGRATION", "EXACT_PUBLICATION_SCHEMA_NOT_READY");
            verifyAndStamp(db, contract);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("R31_HISTORY_IMPORT_MIGRATION_FAILED", failure);
        }
    }

    public static Contract r31QualificationReceiptContract() {
        String[][] objects = com.ethk3.novaonepro.strategyv2.QualificationInboxR29.legacyReceiptGuardObjectsR31();
        String[] names = new String[objects.length];
        for (int i = 0; i < objects.length; i++) {
            if (objects[i].length != 2 || !"trigger".equals(objects[i][0]))
                throw new IllegalStateException("R31_QUALIFICATION_RECEIPT_SCHEMA_CONTRACT");
            names[i] = objects[i][1];
        }
        return new Contract("RESEARCH_R31_QUALIFICATION_RECEIPT", 2, names);
    }

    /** Immutable exposure receipts are installed together with their compatible consumer. */
    public static void migrateR31QualificationReceipts(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        Contract contract = r31QualificationReceiptContract();
        prepareRepairIfDrift(db, contract);
        try {
            runStep(db, contract, "R31_QUALIFICATION_RECEIPT_V2", tx -> {
                com.ethk3.novaonepro.strategyv2.QualificationInboxR29.ensureLegacyReceiptGuardsR31(tx);
                com.ethk3.novaonepro.strategyv2.QualificationInboxR29.requireLegacyReceiptGuardsR31(tx);
            });
            com.ethk3.novaonepro.strategyv2.QualificationInboxR29.requireLegacyReceiptGuardsR31(db);
            verifyAndStamp(db, contract);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("R31_QUALIFICATION_RECEIPT_MIGRATION_FAILED", failure);
        }
    }

    public static Contract r31SourceJournalContract() {
        return new Contract("RESEARCH_R31_SOURCE_JOURNAL", com.ethk3.novaonepro.strategyv2.ResearchSourceJournalR31.REVISION,
                com.ethk3.novaonepro.strategyv2.ResearchSourceJournalR31.schemaObjectsR31());
    }

    /** Only the declared draw-trigger delta may change Critical's authenticated startup layout. */
    public static void migrateR31SourceJournal(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        ensureInfrastructure(db);
        Contract source = r31SourceJournalContract(), critical = criticalContract();
        String priorReason = matchReason(db, critical);
        boolean trustedCritical = priorReason.startsWith("MATCH");
        Set<String> delta = sourceDrawTriggerDeltaR31();
        String beforeCore = fingerprint(db, critical, true, delta);
        String beforeCritical = fingerprint(db, critical);
        prepareRepairIfDrift(db, source);
        try {
            runStep(db, source, "R31_SOURCE_JOURNAL_V1", tx -> {
                String upgrade = com.ethk3.novaonepro.strategyv2.ResearchSourceJournalR31.inspectUpgradeR31(tx);
                if (!("OLD_EXACT".equals(upgrade) || "R31_EXACT".equals(upgrade) || "R31_V1_EXACT".equals(upgrade) || "EMPTY".equals(upgrade)))
                    throw new IllegalStateException("R31_SOURCE_TRIGGER_UPGRADE_CONFLICT");
                com.ethk3.novaonepro.strategyv2.ResearchSourceJournalR31.ensureSchemaR31(tx);
                if (!"R31_EXACT".equals(com.ethk3.novaonepro.strategyv2.ResearchSourceJournalR31.inspectUpgradeR31(tx))
                        || !com.ethk3.novaonepro.strategyv2.ResearchInputPinR30R1.triggersValid(tx))
                    throw new IllegalStateException("R31_SOURCE_TRIGGER_UPGRADE_NOT_VERIFIED");
                if (!beforeCore.equals(fingerprint(tx, critical, true, delta)))
                    throw new IllegalStateException("R31_SOURCE_UPGRADE_CHANGED_UNRELATED_CRITICAL_SCHEMA");
                if (trustedCritical) {
                    // The source schema and the new authenticated Critical stamp roll back together.
                    String afterCritical = fingerprint(tx, critical);
                    long now = System.currentTimeMillis();
                    tx.execSQL("INSERT OR IGNORE INTO " + TABLE_JOURNAL
                                    + "(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                                    + " VALUES(?,?,?,'COMPLETED',1,'EXACT_DRAW_TRIGGER_DELTA',?,?,?,?, '')",
                            new Object[] {critical.domain, critical.revision, "R31_SOURCE_DRAW_CUTOVER_V1",
                                    beforeCritical, afterCritical, now, now});
                    tx.execSQL("INSERT OR IGNORE INTO " + TABLE_JOURNAL
                                    +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code) VALUES(?,?,?,'COMPLETED',1,'EXACT_FIRST_SEEN_UPDATE_DELTA',?,?,?,?, '')",
                            new Object[]{critical.domain,critical.revision,"R31_SOURCE_KNOWN_AT_CUTOVER_V2",beforeCritical,afterCritical,now,now});
                    verifyAndStamp(tx, critical);
                } else if (!"STAMP_MISSING".equals(priorReason) && !matches(tx, critical)) {
                    throw new IllegalStateException("R31_SOURCE_UPGRADE_UNTRUSTED_CRITICAL_STAMP:" + priorReason);
                }
            });
            verifyAndStamp(db, source);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("R31_SOURCE_JOURNAL_MIGRATION_FAILED", failure);
        }
    }

    private static Set<String> sourceDrawTriggerDeltaR31() {
        Set<String> names = new HashSet<>();
        for (String[] definitions : new String[][] {
                com.ethk3.novaonepro.strategyv2.ResearchSourceJournalR31.legacyDrawTriggerSqlR31(),
                com.ethk3.novaonepro.strategyv2.ResearchSourceJournalR31.sourceDrawTriggerSqlR31()}) {
            for (String sql : definitions) {
                java.util.regex.Matcher match = java.util.regex.Pattern.compile(
                        "(?is)^CREATE TRIGGER IF NOT EXISTS ([A-Za-z0-9_]+) AFTER (?:INSERT|UPDATE(?: OF first_seen_at)?|DELETE) ON draws(?:\\s|$)").matcher(sql);
                if (!match.find()) throw new IllegalStateException("R31_SOURCE_DRAW_TRIGGER_DELTA_CONTRACT");
                names.add(match.group(1));
            }
        }
        if (names.isEmpty() || names.size() > 6) throw new IllegalStateException("R31_SOURCE_DRAW_TRIGGER_DELTA_BOUND");
        return names;
    }

    public static Contract r31EvolutionPublicationContract() {
        String[][] objects = com.ethk3.novaonepro.strategyv2.EvolutionPublicationStoreR31.schemaObjectsR31();
        String[] names = new String[objects.length];
        for (int i = 0; i < objects.length; i++) {
            if (objects[i].length != 2 || !("table".equals(objects[i][0])
                    || "index".equals(objects[i][0]) || "trigger".equals(objects[i][0])))
                throw new IllegalStateException("R31_EVOLUTION_PUBLICATION_SCHEMA_CONTRACT");
            names[i] = objects[i][1];
        }
        return new Contract("RESEARCH_R31_EVOLUTION_PUBLICATION", 1, names);
    }

    public static void migrateR31EvolutionPublication(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        Contract contract = r31EvolutionPublicationContract();
        prepareRepairIfDrift(db, contract);
        try {
            runStep(db, contract, "R31_EVOLUTION_PUBLICATION_V1",
                    com.ethk3.novaonepro.strategyv2.EvolutionPublicationStoreR31::ensureSchemaR31);
            com.ethk3.novaonepro.strategyv2.EvolutionPublicationStoreR31.requireSchemaR31(db);
            verifyAndStamp(db, contract);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("R31_EVOLUTION_PUBLICATION_MIGRATION_FAILED", failure);
        }
    }

    public static Contract r31AtomNetPublicationContract() {
        String[][] objects=com.ethk3.novaonepro.strategyv2.AtomNetPublicationR31.schemaObjectsR31();
        String[] names=new String[objects.length];
        for(int i=0;i<objects.length;i++){
            if(objects[i].length!=2||!("table".equals(objects[i][0])||"index".equals(objects[i][0])||"trigger".equals(objects[i][0])))throw new IllegalStateException("R31_ATOMNET_PUBLICATION_SCHEMA_CONTRACT");
            names[i]=objects[i][1];
        }
        return new Contract("RESEARCH_R31_ATOMNET_PUBLICATION",com.ethk3.novaonepro.strategyv2.AtomNetPublicationR31.REVISION,names);
    }
    /** Startup migration only; business preparation never creates or repairs schema. */
    public static void migrateR31AtomNetPublication(SQLiteDatabase db) {
        if(!db.inTransaction())throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        Contract contract=r31AtomNetPublicationContract();prepareRepairIfDrift(db,contract);
        try {
            runStep(db,contract,"R31_ATOMNET_PUBLICATION_V1",com.ethk3.novaonepro.strategyv2.AtomNetPublicationR31::ensureSchemaR31);
            com.ethk3.novaonepro.strategyv2.AtomNetPublicationR31.requireReady(db);
            requireExactR31Definitions(db,"R31_ATOMNET_PUBLICATION_MIGRATION",com.ethk3.novaonepro.strategyv2.AtomNetPublicationR31.DDL);
            verifyAndStamp(db,contract);
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R31_ATOMNET_PUBLICATION_MIGRATION_FAILED",failure);}
    }

    public static Contract r31ModelPublicationContract() {
        String[][] objects=com.ethk3.novaonepro.strategyv2.ModelPublicationR31.schemaObjectsR31();
        String[] names=new String[objects.length];
        for(int i=0;i<objects.length;i++){
            if(objects[i].length!=2||!("table".equals(objects[i][0])||"index".equals(objects[i][0])||"trigger".equals(objects[i][0])))throw new IllegalStateException("R31_MODEL_PUBLICATION_SCHEMA_CONTRACT");
            names[i]=objects[i][1];
        }
        return new Contract("RESEARCH_R31_MODEL_PUBLICATION",com.ethk3.novaonepro.strategyv2.ModelPublicationR31.REVISION,names);
    }
    /** Startup migration only; business preparation never creates or repairs schema. */
    public static void migrateR31ModelPublication(SQLiteDatabase db) {
        if(!db.inTransaction())throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        Contract contract=r31ModelPublicationContract();prepareRepairIfDrift(db,contract);
        try {
            runStep(db,contract,"R31_MODEL_PUBLICATION_V1",com.ethk3.novaonepro.strategyv2.ModelPublicationR31::ensureSchemaR31);
            com.ethk3.novaonepro.strategyv2.ModelPublicationR31.requireSchemaR31(db);
            verifyAndStamp(db,contract);
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R31_MODEL_PUBLICATION_MIGRATION_FAILED",failure);}
    }

    public static Contract r31WarmPublicationContract() {
        return new Contract("RESEARCH_R31_WARM_PUBLICATION",
                com.ethk3.novaonepro.strategyv2.WarmPublicationR31.REVISION,
                new String[]{"r31_warm_candidate_state_owner"});
    }

    /** Startup owner only, after the retention owner has installed its protected archives. */
    public static void migrateR31WarmPublication(SQLiteDatabase db) {
        if(!db.inTransaction())throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        Contract contract=r31WarmPublicationContract();prepareRepairIfDrift(db,contract);
        try {
            runStep(db,contract,"R31_WARM_PUBLICATION_V1",com.ethk3.novaonepro.strategyv2.WarmPublicationR31::ensureSchemaR31);
            com.ethk3.novaonepro.strategyv2.WarmPublicationR31.requireSchemaR31(db);
            verifyAndStamp(db,contract);
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R31_WARM_PUBLICATION_MIGRATION_FAILED",failure);}
    }

    public static Contract r31PlatformPrerequisitesContract() {
        return new Contract("RESEARCH_R31_PLATFORM_PREREQUISITES", 1,
                ResearchPlatformStoreR929.schemaObjectsR31());
    }

    /** Minimal startup prerequisites; this does not declare the entire Research schema ready. */
    public static void migrateR31PlatformPrerequisites(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        Contract contract = r31PlatformPrerequisitesContract();
        prepareRepairIfDrift(db, contract);
        try {
            runStep(db, contract, "R31_PLATFORM_PREREQUISITES_V1", tx -> {
                ResearchPlatformStoreR929.createSchema(tx);
                ResearchPlatformStoreR929.requireSchemaReadOnlyR31(tx);
            });
            ResearchPlatformStoreR929.requireSchemaReadOnlyR31(db);
            verifyAndStamp(db, contract);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("R31_PLATFORM_PREREQUISITES_MIGRATION_FAILED", failure);
        }
    }

    public static Contract r31FeedbackContract() {
        return new Contract("RESEARCH_R31_FEEDBACK",
                com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.R31_FEEDBACK_REVISION,
                new String[] {"r31_feedback_event", "r31_feedback_event_order", "r31_feedback_receipt",
                        "r31_feedback_receipt_event", "r31_frozen_feedback_effect", "r31_feedback_event_immutable",
                        "r31_feedback_model_receipt", "r31_feedback_source",
                        "r31_feedback_event_no_replace", "r31_feedback_event_no_delete"});
    }

    /** Authenticate the original global source-revision guards before the separate pin-journal cutover. */
    public static void migrateR31LiveSourceRevision(SQLiteDatabase db,Step install){
        if(!db.inTransaction())throw new IllegalStateException("R31_LIVE_SOURCE_REVISION_MIGRATION_OWNER_REQUIRED");
        ensureInfrastructure(db);String[] definitions=com.ethk3.novaonepro.strategyv2.SchemaR27.sourceRevisionDefinitionsR31();
        requireExistingR31Definitions(db,"R31_LIVE_SOURCE_REVISION",definitions);
        Contract critical=criticalContract();String reason=matchReason(db,critical);boolean trusted=reason.startsWith("MATCH");
        if(!trusted&&!"STAMP_MISSING".equals(reason))throw new DatabaseCoordinator.SchemaPendingR31("R31_LIVE_SOURCE_REVISION","UNTRUSTED_CRITICAL:"+reason);
        Set<String> delta=new HashSet<>(Arrays.asList("r30_live_revision_draws_insert","r30_live_revision_draws_update","r30_live_revision_draws_delete"));
        String before=fingerprint(db,critical),other=fingerprint(db,critical,false,null,delta);
        try{
            install.run(db);requireExactR31Definitions(db,"R31_LIVE_SOURCE_REVISION",definitions);
            if(!other.equals(fingerprint(db,critical,false,null,delta)))throw new IllegalStateException("R31_LIVE_SOURCE_REVISION_CHANGED_UNRELATED_CRITICAL_SCHEMA");
            String after=fingerprint(db,critical);
            if(trusted&&!before.equals(after)){
                long now=System.currentTimeMillis();
                db.execSQL("INSERT OR IGNORE INTO "+TABLE_JOURNAL
                                +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                                +" VALUES(?,?,?,'COMPLETED',1,'EXACT_GLOBAL_REVISION_DRAW_GUARD_DELTA',?,?,?,?, '')",
                        new Object[]{critical.domain,critical.revision,"R31_GLOBAL_SOURCE_REVISION_CUTOVER_V1",before,after,now,now});
                verifyAndStamp(db,critical);
            }
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R31_LIVE_SOURCE_REVISION_MIGRATION_FAILED",failure);}
    }

    /** The original runtime owner adds its feedback table/index before the R31 feedback owner runs. */
    public static void migrateR31RuntimeBase(SQLiteDatabase db,Step install){
        if(!db.inTransaction())throw new IllegalStateException("R31_RUNTIME_BASE_MIGRATION_OWNER_REQUIRED");
        ensureInfrastructure(db);
        String[] definitions=com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.criticalBaseDefinitionsR31();
        requireExistingR31Definitions(db,"R31_RUNTIME_BASE",definitions);
        Contract critical=criticalContract();String reason=matchReason(db,critical);boolean trusted=reason.startsWith("MATCH");
        if(!trusted&&!"STAMP_MISSING".equals(reason))throw new DatabaseCoordinator.SchemaPendingR31("R31_RUNTIME_BASE","UNTRUSTED_CRITICAL:"+reason);
        Set<String> delta=new HashSet<>(Arrays.asList("r26_feedback","r26_feedback_order"));
        String before=fingerprint(db,critical),other=fingerprint(db,critical,false,null,delta);
        try{
            install.run(db);requireExactR31Definitions(db,"R31_RUNTIME_BASE",definitions);
            if(!other.equals(fingerprint(db,critical,false,null,delta)))throw new IllegalStateException("R31_RUNTIME_BASE_CHANGED_UNRELATED_CRITICAL_SCHEMA");
            String after=fingerprint(db,critical);
            if(trusted&&!before.equals(after)){
                long now=System.currentTimeMillis();
                db.execSQL("INSERT OR IGNORE INTO "+TABLE_JOURNAL
                                +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                                +" VALUES(?,?,?,'COMPLETED',1,'EXACT_LEGACY_FEEDBACK_BASE_DELTA',?,?,?,?, '')",
                        new Object[]{critical.domain,critical.revision,"R31_RUNTIME_FEEDBACK_BASE_CUTOVER_V1",before,after,now,now});
                verifyAndStamp(db,critical);
            }
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R31_RUNTIME_BASE_MIGRATION_FAILED",failure);}
    }

    /** Research event/consumer extensions are migrated after the legacy feedback and checkpoint schema. */
    public static void migrateR31Feedback(SQLiteDatabase db) {
        if (!db.inTransaction()) throw new IllegalStateException("R31_MIGRATION_OWNER_REQUIRED");
        ensureInfrastructure(db);
        Contract contract=r31FeedbackContract(), critical=criticalContract();
        boolean trustedCritical=matchReason(db,critical).startsWith("MATCH");
        String beforeCritical=fingerprint(db,critical);
        Set<String> delta=Collections.singleton("r31_feedback_source");
        String beforeCore=fingerprint(db,critical,false,null,delta);
        prepareRepairIfDrift(db,contract);
        try {
            runStep(db,contract,"R31_FEEDBACK_V1",
                    com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26::ensureR31Feedback);
            requireExactR31Definitions(db,"R31_FEEDBACK_MIGRATION",
                    com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.R31_FEEDBACK_DDL);
            if(!beforeCore.equals(fingerprint(db,critical,false,null,delta)))
                throw new IllegalStateException("R31_FEEDBACK_CHANGED_UNRELATED_CRITICAL_SCHEMA");
            String afterCritical=fingerprint(db,critical);
            if(trustedCritical&&!beforeCritical.equals(afterCritical)) {
                long now=System.currentTimeMillis();
                db.execSQL("INSERT OR IGNORE INTO "+TABLE_JOURNAL
                                +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                                +" VALUES(?,?,?,'COMPLETED',1,'EXACT_INDEX_DELTA:r31_feedback_source',?,?,?,?, '')",
                        new Object[]{critical.domain,critical.revision,"R31_FEEDBACK_INDEX_CUTOVER_V1",
                                beforeCritical,afterCritical,now,now});
                // The authenticated addition and Critical stamp commit or roll back together.
                verifyAndStamp(db,critical);
            }
            verifyAndStamp(db,contract);
        } catch(RuntimeException failure) {throw failure;}
        catch(Exception failure) {throw new IllegalStateException("R31_FEEDBACK_MIGRATION_FAILED",failure);}
    }

    /** Read-only cold-start barrier: generic Core repair must not authenticate unknown Research attachments. */
    public static void requireExistingResearchCriticalGuardsR31(SQLiteDatabase db){
        requireExistingR31Definitions(db,"R31_COLD_RUNTIME_BASE",com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.criticalBaseDefinitionsR31());
        requireExistingR31Definitions(db,"R31_COLD_LEGACY_ASSET_AUDIT",LegacySettlementProofR79.criticalAuditFencesR31());
        requireExistingR31Definitions(db,"R31_COLD_LIVE_SOURCE_REVISION",com.ethk3.novaonepro.strategyv2.SchemaR27.sourceRevisionDefinitionsR31());
        com.ethk3.novaonepro.strategyv2.ResearchRetentionStoreR30.requireGuardDefinitionsR31(db,
                com.ethk3.novaonepro.strategyv2.ResearchRetentionStoreR30.criticalProtectionTriggersR31(db),false);
        if(schemaObjectExists(db,"r31_feedback_source")){
            for(String expected:com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.R31_FEEDBACK_DDL)
                if(expected.startsWith("CREATE INDEX IF NOT EXISTS r31_feedback_source "))requireExactR31Definitions(db,"R31_COLD_FEEDBACK_INDEX",new String[]{expected});
        }
        com.ethk3.novaonepro.strategyv2.CertificateRevocationR30.requireSourceTriggerDefinitionsR31(db,
                com.ethk3.novaonepro.strategyv2.CertificateRevocationR30.criticalSourceTriggersR31(db),false);
        String sourceShape=com.ethk3.novaonepro.strategyv2.ResearchSourceJournalR31.inspectUpgradeR31(db);
        if(!("EMPTY".equals(sourceShape)||"OLD_EXACT".equals(sourceShape)||"R31_V1_EXACT".equals(sourceShape)||"R31_EXACT".equals(sourceShape)))
            throw new DatabaseCoordinator.SchemaPendingR31("R31_COLD_SOURCE_GUARDS","UNKNOWN_DRAW_OR_HISTORY_TRIGGER_DEFINITION");
    }

    /** R79's six exact source fences and the Critical seal share the existing
     * Research owner transaction. An older R31 installation may have committed
     * these fences without its seal: only its exact authenticated preimage is
     * accepted. Any unrelated drift or changed fence definition remains closed. */
    static void migrateR31LegacyAssetAudit(SQLiteDatabase db,Step install) {
        if(!db.inTransaction())throw new IllegalStateException("R31_LEGACY_ASSET_AUDIT_OWNER_REQUIRED");
        ensureInfrastructure(db);
        String[] definitions=LegacySettlementProofR79.criticalAuditFencesR31();
        requireExistingR31Definitions(db,"R31_LEGACY_ASSET_AUDIT",definitions);
        Set<String> delta=new HashSet<>();
        for(String sql:definitions){
            java.util.regex.Matcher name=java.util.regex.Pattern.compile("^CREATE TRIGGER IF NOT EXISTS ([A-Za-z0-9_]+) ").matcher(sql);
            if(!name.find())throw new IllegalStateException("R31_LEGACY_ASSET_AUDIT_DECLARATION");
            delta.add(name.group(1));
        }
        Contract critical=criticalContract();String reason=matchReason(db,critical);
        boolean trusted=reason.startsWith("MATCH"),recoveredExactPreimage=false;
        String before=fingerprint(db,critical),other=fingerprint(db,critical,false,null,delta);
        if(!trusted&&!"STAMP_MISSING".equals(reason)){
            String sealed=null;
            try(Cursor row=db.rawQuery("SELECT fingerprint FROM "+TABLE_DOMAIN+" WHERE domain=? AND revision=? AND contract_hash=? AND state='READY'",
                    new String[]{critical.domain,Integer.toString(critical.revision),critical.contractHash})){if(row.moveToFirst())sealed=row.getString(0);}
            recoveredExactPreimage="FINGERPRINT_MISMATCH".equals(reason)&&other.equals(sealed);
            if(!recoveredExactPreimage)throw new DatabaseCoordinator.SchemaPendingR31("R31_LEGACY_ASSET_AUDIT","UNTRUSTED_CRITICAL:"+reason);
            before=sealed;
        }
        try{
            install.run(db);requireExactR31Definitions(db,"R31_LEGACY_ASSET_AUDIT",definitions);
            if(!other.equals(fingerprint(db,critical,false,null,delta)))throw new IllegalStateException("R31_LEGACY_ASSET_AUDIT_CHANGED_UNRELATED_CRITICAL_SCHEMA");
            String after=fingerprint(db,critical);
            if(recoveredExactPreimage||trusted&&!before.equals(after)){
                long now=System.currentTimeMillis();
                db.execSQL("INSERT OR IGNORE INTO "+TABLE_JOURNAL
                                +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                                +" VALUES(?,?,?,'COMPLETED',1,?,?,?,?,?, '')",
                        new Object[]{critical.domain,critical.revision,"R31_LEGACY_ASSET_AUDIT_CUTOVER_V1",
                                recoveredExactPreimage?"EXACT_PRE_R79_FENCE_PREIMAGE_RECOVERED":"EXACT_R79_SOURCE_FENCE_DELTA",before,after,now,now});
                verifyAndStamp(db,critical);
            }
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R31_LEGACY_ASSET_AUDIT_MIGRATION_FAILED",failure);}
    }

    private static final java.util.regex.Pattern SU1_DRAW_CLOCK_R31=java.util.regex.Pattern.compile(
            "^CREATE TRIGGER IF NOT EXISTS (su1_draw_(?:insert|update|delete)_clock) AFTER (?:INSERT|UPDATE|DELETE) ON draws\\b");
    /** Authenticate original extension attachments and exact CP4 guard replacements.
     * Called inside its existing migration transaction; no unknown drift is restamped. */
    public static void migrateR3251ResearchAttachments(SQLiteDatabase db,String[] definitions,
            String[] replacements,Step install) {
        if(!db.inTransaction())throw new IllegalStateException("R3251_RESEARCH_ATTACHMENT_OWNER_REQUIRED");
        ensureInfrastructure(db);
        Contract critical=criticalContract();
        AttachmentPreimage before=readAttachmentPreimage(db,critical,definitions,replacements);
        installWithAttachmentPreimage(db,critical,definitions,before,install);
    }

    // Compile the registered declarations once. This holds no database state:
    // both sides of every installation still read the live SQLite catalogue.
    private static final class AttachmentRules {
        final String[] objects,definitions,replacements;
        final Set<String> roots;
        final java.util.Map<String,String> expected=new java.util.LinkedHashMap<>(),
                stored=new java.util.HashMap<>(),guards=new java.util.HashMap<>();
        final List<String[]> batches=new ArrayList<>();
        final List<String> queries=new ArrayList<>();

        AttachmentRules(Contract critical,String[] ddl,String[] updates){
            objects=critical.objects.clone();
            definitions=ddl.clone();
            replacements=updates.clone();
            roots=new HashSet<>(Arrays.asList(objects));
            java.util.regex.Pattern declaration=java.util.regex.Pattern.compile(
                    "^CREATE TRIGGER IF NOT EXISTS (cp8_[A-Za-z0-9_]+)\\s+(?:BEFORE|AFTER)\\s+(?:INSERT|UPDATE|DELETE)\\s+ON\\s+\"?([A-Za-z0-9_]+)\"?(?:\\s|$)");
            for(String sql:definitions){
                java.util.regex.Matcher named=declaration.matcher(sql);
                if(!named.find()||!roots.contains(named.group(2))||expected.containsKey(named.group(1)))
                    throw new IllegalArgumentException("R3251_RESEARCH_ATTACHMENT_DECLARATION");
                String name=named.group(1),canonical=canonicalR31Definition(sql);
                expected.put(name,canonical);
                // SQLite normally omits IF NOT EXISTS and the final terminator.
                // Only use the byte-equal shortcut for a form the original verifier accepts.
                String normal="CREATE TRIGGER "+sql.substring(named.start(1));
                if(normal.endsWith(";"))normal=normal.substring(0,normal.length()-1);
                if(canonical.equals(canonicalR31Definition(normal)))stored.put(name,normal);
            }
            java.util.regex.Pattern replacementDeclaration=java.util.regex.Pattern.compile(
                    "^CREATE TRIGGER(?: IF NOT EXISTS)? ([A-Za-z0-9_]+)\\s+(?:BEFORE|AFTER)\\s+(?:INSERT|UPDATE|DELETE)\\s+ON\\s+\"?([A-Za-z0-9_]+)\"?(?:\\s|$)");
            for(String sql:replacements){
                java.util.regex.Matcher named=replacementDeclaration.matcher(sql);
                if(!named.find()||!roots.contains(named.group(2))
                        ||guards.put(named.group(1),canonicalR31Definition(sql))!=null)
                    throw new IllegalArgumentException("R3251_RESEARCH_REPLACEMENT_DECLARATION");
            }
            String[] names=expected.keySet().toArray(new String[0]);
            for(int first=0;first<names.length;first+=400){
                String[] part=Arrays.copyOfRange(names,first,Math.min(first+400,names.length));
                String marks=join(Collections.nCopies(part.length,"?"));
                queries.add("SELECT name,type,sql FROM sqlite_master WHERE name COLLATE BINARY IN ("+marks+")");
                batches.add(part);
            }
        }

        boolean matches(Contract critical,String[] ddl,String[] updates){
            return Arrays.equals(objects,critical.objects)&&Arrays.equals(definitions,ddl)
                    &&Arrays.equals(replacements,updates);
        }

        boolean accepts(String name,String actual){
            String canonical=expected.get(name);
            return canonical!=null&&((actual!=null&&actual.equals(stored.get(name)))
                    ||canonical.equals(canonicalR31Definition(actual)));
        }
    }
    private static final class OriginalAttachments {
        static final AttachmentRules RULES=new AttachmentRules(criticalContract(),
                com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.criticalSourceAttachmentsR3251(),
                com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.criticalReplacementDefinitionsR3251());
    }
    private static final class AttachmentPreimage {
        final AttachmentRules rules;
        final java.util.Map<String,String[]> objects;
        final String before;
        final boolean trusted,recovered;
        AttachmentPreimage(AttachmentRules rules,java.util.Map<String,String[]> objects,
                String before,boolean trusted,boolean recovered) {
            this.rules=rules;this.objects=objects;
            this.before=before;this.trusted=trusted;this.recovered=recovered;
        }
    }

    private static AttachmentPreimage readAttachmentPreimage(SQLiteDatabase db,Contract critical,
            String[] definitions,String[] replacements) {
        AttachmentRules rules=OriginalAttachments.RULES;
        if(!rules.matches(critical,definitions,replacements))
            rules=new AttachmentRules(critical,definitions,replacements);
        requireR3251ResearchAttachmentDefinitions(db,rules);
        AttachmentCatalog beforeCatalog=readAttachmentCatalogR24(db,critical);
        String before=beforeCatalog.fingerprint;
        String reason=matchReason(db,critical,before);
        boolean trusted=reason.startsWith("MATCH"),recovered=false;
        if(!trusted&&!"STAMP_MISSING".equals(reason)){
            String core=fingerprint(db,critical,false,null,rules.expected.keySet());
            String sealed=null;
            try(Cursor row=db.rawQuery("SELECT fingerprint FROM "+TABLE_DOMAIN
                    +" WHERE domain=? AND revision=? AND contract_hash=? AND state='READY'",
                    new String[]{critical.domain,Integer.toString(critical.revision),critical.contractHash})){
                if(row.moveToFirst())sealed=row.getString(0);
            }
            recovered="FINGERPRINT_MISMATCH".equals(reason)&&core.equals(sealed);
            if(!recovered)throw new DatabaseCoordinator.SchemaPendingR31(
                    "R3251_RESEARCH_ATTACHMENT","UNTRUSTED_CRITICAL:"+reason);
            before=sealed;
        }
        return new AttachmentPreimage(rules,beforeCatalog.objects,before,trusted,recovered);
    }

    private static void installWithAttachmentPreimage(SQLiteDatabase db,Contract critical,String[] definitions,
            AttachmentPreimage prepared,Step install) {
        try{
            install.run(db);
            if(!Arrays.equals(prepared.rules.definitions,definitions))throw new ChangedExtensionPreimage();
            requireR3251ResearchAttachmentDefinitions(db,prepared.rules);
            // The sole original extension owner also installs declared guards
            // outside CP8. Existing objects stay exact, except for the original
            // CP4 guard replacements whose complete definitions are declared.
            AttachmentCatalog installed=readAttachmentCatalogR24(db,critical);
            requireAdditiveCriticalAttachmentsR3251(prepared.objects,
                    installed.objects,prepared.rules.roots,prepared.rules.guards);
            String after=installed.fingerprint;
            if(prepared.recovered||prepared.trusted&&!prepared.before.equals(after)){
                long now=System.currentTimeMillis();
                db.execSQL("INSERT OR IGNORE INTO "+TABLE_JOURNAL
                                +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                                +" VALUES(?,?,?,'COMPLETED',1,'EXACT_ORIGINAL_CP8_ATTACHMENT_DELTA',?,?,?,?, '')",
                        new Object[]{critical.domain,critical.revision,"R3251_RESEARCH_ATTACHMENT_CUTOVER_V1:"+after,
                                prepared.before,after,now,now});
                verifyAndStamp(db,critical);
            }
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R3251_RESEARCH_ATTACHMENT_MIGRATION_FAILED",failure);}
    }

    // A completed inspection may serve the next callback only if the catalogue, critical seal
    // and its journal still have exactly the inspected content in the new write transaction.
    // A lost process merely repeats the inspection. No durable receipt is written by preparation.
    private static final class ExtensionInspection {
        final String path;
        final byte[] identity;
        final String[] definitions,replacements;
        final AttachmentPreimage preimage;
        ExtensionInspection(SQLiteDatabase db,byte[] identity,String[] definitions,String[] replacements,
                AttachmentPreimage preimage) {
            path=db.getPath();this.identity=identity;this.definitions=definitions.clone();
            this.replacements=replacements.clone();this.preimage=preimage;
        }
    }
    private static volatile ExtensionInspection extensionInspection;

    /** A different owner committed a schema change between the two inspection slices. */
    public static final class ChangedExtensionPreimage extends RuntimeException {
        ChangedExtensionPreimage(){super("R3251_EXTENSION_PREIMAGE_CHANGED");}
    }

    static boolean prepareExtensionInspection(SQLiteDatabase db,String[] definitions,String[] replacements) {
        if(!db.inTransaction())throw new IllegalStateException("R3251_RESEARCH_ATTACHMENT_OWNER_REQUIRED");
        Contract critical=criticalContract();
        ExtensionInspection prior=extensionInspection;
        if(prior==null || !db.getPath().equals(prior.path)
                || !Arrays.equals(definitions,prior.definitions) || !Arrays.equals(replacements,prior.replacements)) {
            byte[] identity=extensionInspectionIdentity(db,critical);
            AttachmentPreimage inspected=readAttachmentPreimage(db,critical,definitions,replacements);
            extensionInspection=new ExtensionInspection(db,identity,definitions,replacements,inspected);
            return false;
        }
        return true;
    }

    static void installInspectedAttachments(SQLiteDatabase db,String[] definitions,Step install) {
        if(!db.inTransaction())throw new IllegalStateException("R3251_RESEARCH_ATTACHMENT_OWNER_REQUIRED");
        Contract critical=criticalContract();
        ExtensionInspection prior=extensionInspection;
        if(prior==null || !db.getPath().equals(prior.path) || !Arrays.equals(definitions,prior.definitions))
            throw new ChangedExtensionPreimage();
        // The registry owns admission. Keep verification inside its installer.
        // Compare the live preimage under this writer, after admission and before
        // invoking any child DDL. Both operations use the same SQLite transaction.
        // A stale image cannot enter the child or publish its journal entry.
        if(!Arrays.equals(prior.identity,extensionInspectionIdentity(db,critical))){
            extensionInspection=null;
            throw new ChangedExtensionPreimage();
        }
        installWithAttachmentPreimage(db,critical,definitions,prior.preimage,install);
        extensionInspection=null;
    }

    private static byte[] extensionInspectionIdentity(SQLiteDatabase db,Contract critical) {
        String domain="main."+TABLE_DOMAIN,journalTable="main."+TABLE_JOURNAL;
        final java.security.MessageDigest digest;
        try { digest=java.security.MessageDigest.getInstance("SHA-256"); }
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        // Stream the same byte sequence in rowid order without sorting a second copy.
        // Length-prefix each actual value in BYTES and retain
        // its storage class, so NULL, empty strings, unusual identifiers and BLOBs are distinct.
        String[] columns={"type","name","tbl_name","sql"};
        StringBuilder record=new StringBuilder();
        for(String column:columns) {
            if(record.length()>0)record.append("||");
            record.append("typeof(").append(column).append(")||ifnull(length(CAST(").append(column)
                    .append(" AS BLOB)),0)||':'||ifnull(").append(column).append(",'')");
        }
        String query="SELECT CAST("+record+" AS BLOB) FROM main.sqlite_master ORDER BY rowid";
        try(Cursor rows=db.rawQuery(query,null)){
            byte[] buffer=new byte[65536];
            int used=0;
            while(rows.moveToNext()){
                byte[] bytes=rows.getBlob(0);
                if(bytes.length>buffer.length-used) {
                    digest.update(buffer,0,used);used=0;
                }
                if(bytes.length>buffer.length)digest.update(bytes);
                else{
                    System.arraycopy(bytes,0,buffer,used,bytes.length);
                    used+=bytes.length;
                }
            }
            digest.update(buffer,0,used);
        }
        digest.update((byte)0xff);
        // Only these Critical domain and journal fields participate in the legacy preimage test.
        try(Cursor stamp=db.rawQuery("SELECT revision,contract_hash,fingerprint,state FROM "+domain+" WHERE domain=?",
                new String[]{critical.domain})){
            while(stamp.moveToNext())updateInspectionFields(digest,stamp);
        }
        digest.update((byte)0xfe);
        try(Cursor journal=db.rawQuery("SELECT step_id,status FROM "+journalTable
                +" WHERE domain=? AND revision=? ORDER BY step_id",new String[]{critical.domain,String.valueOf(critical.revision)})){
            while(journal.moveToNext())updateInspectionFields(digest,journal);
        }
        return digest.digest();
    }

    private static void updateInspectionFields(java.security.MessageDigest digest,Cursor row) {
        for(int i=0;i<row.getColumnCount();i++){
            digest.update((byte)row.getType(i));
            if(row.isNull(i))continue;
            byte[] value=row.getString(i).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            int n=value.length;
            digest.update((byte)(n>>>24));digest.update((byte)(n>>>16));
            digest.update((byte)(n>>>8));digest.update((byte)n);digest.update(value);
        }
    }

    private static void requireR3251ResearchAttachmentDefinitions(SQLiteDatabase db,AttachmentRules rules){
        // Pending units may legitimately not have installed their triggers yet.
        for(int i=0;i<rules.batches.size();i++){
            try(Cursor rows=db.rawQuery(rules.queries.get(i),rules.batches.get(i).clone())){
                while(rows.moveToNext()){
                    String name=rows.getString(0);
                    if(!"trigger".equals(rows.getString(1))||!rules.accepts(name,rows.getString(2)))
                        throw new DatabaseCoordinator.SchemaPendingR31("R3251_RESEARCH_ATTACHMENT","UNKNOWN_TRIGGER_DEFINITION:"+name);
                }
            }
        }
    }

    /** Read exactly the matching root and attachment rows, keeping unusual identifiers for the Java check. */
    private static Cursor contractCatalogRows(SQLiteDatabase db,Set<String> wanted,boolean includeSqlite){
        return contractCatalogRows(db,wanted,includeSqlite,null);
    }
    private static Cursor contractCatalogRows(SQLiteDatabase db,Set<String> wanted,boolean includeSqlite,
                                              Contract[] stamps){
        // The attachment guard includes auto-indexes. The seal uses its historical
        // SQLite NOT LIKE predicate on the raw name, including the '_' wildcard,
        // the connection's LIKE semantics and NULL treatment before Java trim().
        String seal = "name NOT LIKE 'sqlite_%'";
        String sql = "SELECT type,name,tbl_name,COALESCE(sql,'')"
                + (includeSqlite ? ",(" + seal + ")" : stamps==null ? "" : ",0")
                + " FROM sqlite_master WHERE " + (includeSqlite ? "1=1" : seal);
        String[] args = null;
        boolean filter = !wanted.isEmpty() && wanted.size() <= 499;
        for (String name : wanted) {
            if (name == null || name.length() == 0) { filter = false; break; }
            for (int i = 0; i < name.length(); i++) {
                char ch = name.charAt(i);
                if (!((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                        || (ch >= '0' && ch <= '9') || ch == '_')) { filter = false; break; }
            }
        }
        if (filter) {
            // Reduce cursor transfer only: SQLite still scans its catalog. Java's filter below
            // remains authoritative. Match String.trim() for ASCII controls; retain suspicious
            // identifiers so NUL, NULL or non-TEXT catalog values cannot hide a matching row.
            StringBuilder marks = new StringBuilder();
            ArrayList<String> values = new ArrayList<String>(wanted);
            for (int i = 0; i < values.size(); i++) {
                if (i > 0) marks.append(',');
                marks.append('?');
            }
            // unicode(X) already reads the first code point. Avoid materializing
            // two prefixes on every unrelated row of every domain inspection.
            // Ordinary identifiers take the direct membership path. Edge controls, NUL,
            // NULL and non-TEXT values are retained for the authoritative Java trim/filter.
            // This is a lossless prefilter; it never caches a catalogue or a READY decision.
            sql += " AND (name COLLATE BINARY IN (" + marks + ")"
                    + " OR tbl_name COLLATE BINARY IN (" + marks + ")"
                    + " OR unicode(name) BETWEEN 1 AND 32"
                    + " OR unicode(substr(name,-1,1)) BETWEEN 1 AND 32"
                    + " OR unicode(tbl_name) BETWEEN 1 AND 32"
                    + " OR unicode(substr(tbl_name,-1,1)) BETWEEN 1 AND 32"
                    + " OR instr(name,char(0))>0 OR instr(tbl_name,char(0))>0"
                    + " OR typeof(name)<>'text' OR typeof(tbl_name)<>'text')";
            values.addAll(new ArrayList<String>(values));
            args = values.toArray(new String[values.size()]);
        }
        if(stamps==null)return db.rawQuery(sql + " ORDER BY type,name", args);
        if(includeSqlite||stamps.length!=2)throw new IllegalArgumentException("R24_DOMAIN_PAIR");
        List<String> bindings=new ArrayList<>();
        if(args!=null)Collections.addAll(bindings,args);
        for(int i=0;i<stamps.length;i++){
            sql+=" UNION ALL SELECT revision,contract_hash,fingerprint,state,"+(i+1)
                    +" FROM "+TABLE_DOMAIN+" WHERE domain=?";
            bindings.add(stamps[i].domain);
        }
        // The seal orders the complete multiset in digestRows. UNION ALL
        // preserves identical values after SQLite extraction and Java trim.
        return db.rawQuery(sql,bindings.toArray(new String[0]));
    }

    private static final class AttachmentCatalog {
        final java.util.Map<String,String[]> objects;
        final String fingerprint;
        AttachmentCatalog(java.util.Map<String,String[]> objects,String fingerprint) {
            this.objects=objects;
            this.fingerprint=fingerprint;
        }
    }

    /** One fresh cursor for both projections of this exact pre- or post-DDL image.
     * The seal is a multiset, never a digest of the keyed map. Keep duplicates
     * whose distinct raw identifiers normalize to the same key. No reuse across DDL. */
    private static AttachmentCatalog readAttachmentCatalogR24(SQLiteDatabase db,Contract contract){
        Set<String> roots=new HashSet<>(Arrays.asList(contract.objects));
        java.util.Map<String,String[]> objects=new java.util.LinkedHashMap<>();
        ArrayList<SealRow> rows=new ArrayList<>();
        try(Cursor row=contractCatalogRows(db,roots,true)){
            while(row.moveToNext()){
                String type=safe(row.getString(0)),name=safe(row.getString(1)),table=safe(row.getString(2));
                if(!roots.contains(name)&&!roots.contains(table))continue;
                String sql=safe(row.getString(3));
                objects.put(type+'|'+name,new String[]{type,name,table,sql});
                if(row.getInt(4)!=0)rows.add(new SealRow(type,name,table,sql));
            }
        }
        return new AttachmentCatalog(objects,sealCatalog(contract,rows));
    }

    private static void requireAdditiveCriticalAttachmentsR3251(java.util.Map<String,String[]> before,
            java.util.Map<String,String[]> after,Set<String> roots,java.util.Map<String,String> exactReplacements){
        for(java.util.Map.Entry<String,String[]> row:before.entrySet()){
            String[] prior=row.getValue(),current=after.get(row.getKey());
            if(Arrays.equals(prior,current))continue;
            boolean exactOriginalReplacement=current!=null&&"trigger".equals(prior[0])
                    &&"trigger".equals(current[0])&&prior[1].equals(current[1])&&prior[2].equals(current[2])
                    &&canonicalR31Definition(current[3]).equals(exactReplacements.get(current[1]));
            if(!exactOriginalReplacement)
                throw new IllegalStateException("R3251_RESEARCH_ATTACHMENT_CHANGED_EXISTING_CRITICAL_OBJECT");
        }
        for(java.util.Map.Entry<String,String[]> row:after.entrySet()){
            if(before.containsKey(row.getKey()))continue;
            String[] value=row.getValue();
            if(!("trigger".equals(value[0])||"index".equals(value[0]))||!roots.contains(value[2]))
                throw new IllegalStateException("R3251_RESEARCH_ATTACHMENT_NON_ADDITIVE_CRITICAL_DELTA");
        }
    }

    // Cache only the pure text transformation, never SQLite state or an
    // admission decision. Every read still checks the current catalog SQL.
    private static final java.util.regex.Pattern TRAILING_R24=java.util.regex.Pattern.compile(";\\s*$");
    private static final java.util.regex.Pattern SPACE_R24=java.util.regex.Pattern.compile("\\s+");
    private static final java.util.LinkedHashMap<String,String> NORMAL_R24=new java.util.LinkedHashMap<>(48,0.75f,true);
    private static int normalCharsR24;
    static String normalizedTriggerR31(String sql){
        if(sql==null)return "";
        synchronized(NORMAL_R24){
            String prior=NORMAL_R24.get(sql);
            if(prior!=null)return prior;
        }
        String raw=sql.replace(" IF NOT EXISTS "," ").trim();
        String clean=SPACE_R24.matcher(TRAILING_R24.matcher(raw).replaceAll("")).replaceAll(" ");
        int cost=sql.length()+clean.length();
        if(cost>0&&cost<=32768)synchronized(NORMAL_R24){
            if(NORMAL_R24.put(sql,clean)==null)normalCharsR24+=cost;
            while(normalCharsR24>131072||NORMAL_R24.size()>128){
                String first=NORMAL_R24.keySet().iterator().next();
                normalCharsR24-=first.length()+NORMAL_R24.remove(first).length();
            }
        }
        return clean;
    }
    /** True only for SU1's three declared draw clock triggers (Critical-table attachments). */
    public static boolean isR31Su1DrawClockTrigger(String sql){return sql!=null&&SU1_DRAW_CLOCK_R31.matcher(sql).find();}
    /** SU1 owns three exact clock triggers on the Critical draws table. Install each as an authenticated
     *  Critical delta in the SU1 owner transaction: untrusted Critical and unknown definitions are refused,
     *  every other Critical object must be unchanged, and the journal/stamp advance in the same transaction. */
    public static void installR31Su1DrawClockTrigger(SQLiteDatabase db,String sql){
        if(!db.inTransaction())throw new IllegalStateException("R31_SU1_DRAW_CLOCK_OWNER_REQUIRED");
        java.util.regex.Matcher declared=SU1_DRAW_CLOCK_R31.matcher(sql==null?"":sql);
        if(!declared.find())throw new IllegalArgumentException("R31_SU1_DRAW_CLOCK_UNDECLARED");
        String name=declared.group(1);
        ensureInfrastructure(db);
        Contract critical=criticalContract();String priorReason=matchReason(db,critical);boolean trustedCritical=priorReason.startsWith("MATCH");
        if(!trustedCritical&&!"STAMP_MISSING".equals(priorReason))throw new DatabaseCoordinator.SchemaPendingR31("R31_SU1_DRAW_CLOCK","UNTRUSTED_CRITICAL:"+priorReason);
        String existing=null;try(Cursor c=db.rawQuery("SELECT sql FROM sqlite_master WHERE type='trigger' AND name=?",new String[]{name})){if(c.moveToFirst())existing=c.getString(0);}
        if(existing!=null&&!canonicalR31Definition(existing).equals(canonicalR31Definition(sql)))
            throw new DatabaseCoordinator.SchemaPendingR31("R31_SU1_DRAW_CLOCK","UNKNOWN_TRIGGER_DEFINITION:"+name);
        Set<String> delta=Collections.singleton(name);
        String beforeCritical=fingerprint(db,critical),beforeCore=fingerprint(db,critical,false,null,delta);
        db.execSQL(sql);
        String installed=null;try(Cursor c=db.rawQuery("SELECT sql FROM sqlite_master WHERE type='trigger' AND name=?",new String[]{name})){if(c.moveToFirst())installed=c.getString(0);}
        if(!canonicalR31Definition(sql).equals(canonicalR31Definition(installed)))throw new IllegalStateException("R31_SU1_DRAW_CLOCK_NOT_EXACT:"+name);
        if(!beforeCore.equals(fingerprint(db,critical,false,null,delta)))throw new IllegalStateException("R31_SU1_DRAW_CLOCK_CHANGED_UNRELATED_CRITICAL_SCHEMA");
        String afterCritical=fingerprint(db,critical);
        if(trustedCritical&&!beforeCritical.equals(afterCritical)){
            long now=System.currentTimeMillis();
            db.execSQL("INSERT OR IGNORE INTO "+TABLE_JOURNAL
                            +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                            +" VALUES(?,?,?,'COMPLETED',1,?,?,?,?,?, '')",
                    new Object[]{critical.domain,critical.revision,"R31_SU1_DRAW_CLOCK_CUTOVER_V1:"+name,"EXACT_DRAW_CLOCK_TRIGGER_DELTA:"+name,beforeCritical,afterCritical,now,now});
            verifyAndStamp(db,critical);
        }
    }

    /** SU2 becomes available in a later schema task: install only its exact source-revocation additions. */
    public static void migrateR31CertificateRevocationProtection(SQLiteDatabase db,Step install){
        if(!db.inTransaction())throw new IllegalStateException("R31_REVOCATION_MIGRATION_OWNER_REQUIRED");
        ensureInfrastructure(db);
        String[][] guards=com.ethk3.novaonepro.strategyv2.CertificateRevocationR30.criticalSourceTriggersR31(db);
        com.ethk3.novaonepro.strategyv2.CertificateRevocationR30.requireSourceTriggerDefinitionsR31(db,guards,false);
        Contract critical=criticalContract();String priorReason=matchReason(db,critical);boolean trustedCritical=priorReason.startsWith("MATCH");
        if(!trustedCritical&&!"STAMP_MISSING".equals(priorReason))throw new DatabaseCoordinator.SchemaPendingR31("R31_CERTIFICATE_REVOCATION","UNTRUSTED_CRITICAL:"+priorReason);
        Set<String> delta=new HashSet<>();for(String[] guard:guards)delta.add(guard[0]);
        String beforeCritical=fingerprint(db,critical),beforeCore=fingerprint(db,critical,false,null,delta);
        try{
            install.run(db);
            com.ethk3.novaonepro.strategyv2.CertificateRevocationR30.requireSourceTriggerDefinitionsR31(db,guards,true);
            if(!beforeCore.equals(fingerprint(db,critical,false,null,delta)))throw new IllegalStateException("R31_REVOCATION_CHANGED_UNRELATED_CRITICAL_SCHEMA");
            String afterCritical=fingerprint(db,critical);
            if(trustedCritical&&!beforeCritical.equals(afterCritical)){
                long now=System.currentTimeMillis();
                db.execSQL("INSERT OR IGNORE INTO "+TABLE_JOURNAL
                                +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                                +" VALUES(?,?,?,'COMPLETED',1,'EXACT_DRAW_REVOCATION_GUARD_DELTA',?,?,?,?, '')",
                        new Object[]{critical.domain,critical.revision,"R31_REVOCATION_GUARD_CUTOVER_V1",beforeCritical,afterCritical,now,now});
                verifyAndStamp(db,critical);
            }
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R31_REVOCATION_PROTECTION_MIGRATION_FAILED",failure);}
    }

    /** Authenticate only the retention owner's exact feedback guard delta, in its existing migration transaction. */
    public static void migrateR31RetentionProtection(SQLiteDatabase db,Step install){
        if(!db.inTransaction())throw new IllegalStateException("R31_RETENTION_MIGRATION_OWNER_REQUIRED");
        ensureInfrastructure(db);
        String[][] guards=com.ethk3.novaonepro.strategyv2.ResearchRetentionStoreR30.criticalProtectionTriggersR31(db);
        com.ethk3.novaonepro.strategyv2.ResearchRetentionStoreR30.requireGuardDefinitionsR31(db,guards,false);
        Contract critical=criticalContract();String priorReason=matchReason(db,critical);
        boolean trustedCritical=priorReason.startsWith("MATCH");
        if(!trustedCritical&&!"STAMP_MISSING".equals(priorReason))throw new DatabaseCoordinator.SchemaPendingR31("R31_RETENTION","UNTRUSTED_CRITICAL:"+priorReason);
        Set<String> delta=new HashSet<>();for(String[] guard:guards)delta.add(guard[0]);
        String beforeCritical=fingerprint(db,critical),beforeCore=fingerprint(db,critical,false,null,delta);
        try {
            install.run(db);
            com.ethk3.novaonepro.strategyv2.ResearchRetentionStoreR30.requireGuardDefinitionsR31(db,guards,true);
            if(!beforeCore.equals(fingerprint(db,critical,false,null,delta)))throw new IllegalStateException("R31_RETENTION_CHANGED_UNRELATED_CRITICAL_SCHEMA");
            String afterCritical=fingerprint(db,critical);
            if(trustedCritical&&!beforeCritical.equals(afterCritical)){
                long now=System.currentTimeMillis();
                db.execSQL("INSERT OR IGNORE INTO "+TABLE_JOURNAL
                                +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                                +" VALUES(?,?,?,'COMPLETED',1,'EXACT_FEEDBACK_ARCHIVE_GUARD_DELTA',?,?,?,?, '')",
                        new Object[]{critical.domain,critical.revision,"R31_RETENTION_GUARD_CUTOVER_V1",beforeCritical,afterCritical,now,now});
                verifyAndStamp(db,critical);
            }
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R31_RETENTION_PROTECTION_MIGRATION_FAILED",failure);}
    }

    private static void requireExistingR31Definitions(SQLiteDatabase db,String operation,String[] definitions){
        java.util.regex.Pattern declaration=java.util.regex.Pattern.compile("^CREATE (?:UNIQUE )?(?:TABLE|INDEX|TRIGGER|VIEW) IF NOT EXISTS ([A-Za-z0-9_]+)(?:\\s|\\()");
        for(String expected:definitions){java.util.regex.Matcher named=declaration.matcher(expected);if(!named.find())throw new IllegalStateException("R31_SCHEMA_DECLARATION_CONTRACT:"+operation);if(schemaObjectExists(db,named.group(1)))requireExactR31Definitions(db,operation,new String[]{expected});}
    }

    public static void requireExactR31Definitions(SQLiteDatabase db,String operation,String[] definitions) {
        java.util.regex.Pattern declaration=java.util.regex.Pattern.compile(
                "^CREATE (?:UNIQUE )?(TABLE|INDEX|TRIGGER|VIEW) IF NOT EXISTS ([A-Za-z0-9_]+)(?:\\s|\\()");
        for(String expected:definitions) {
            java.util.regex.Matcher named=declaration.matcher(expected);
            if(!named.find())throw new IllegalStateException("R31_SCHEMA_DECLARATION_CONTRACT:"+operation);
            try(Cursor actual=db.rawQuery("SELECT type,sql FROM sqlite_master WHERE name=?",new String[]{named.group(2)})) {
                if(!actual.moveToFirst()||!named.group(1).toLowerCase(java.util.Locale.ROOT).equals(actual.getString(0))
                        ||!canonicalR31Definition(expected).equals(canonicalR31Definition(actual.getString(1))))
                    throw new DatabaseCoordinator.SchemaPendingR31(operation,"EXACT_SCHEMA_DEFINITION_MISMATCH:"+named.group(2));
            }
        }
    }

    // The historical spelling remains valid for unquoted statements.
    // Never apply whitespace folding or remove IF NOT EXISTS inside data.
    private static final java.util.regex.Pattern OPTIONAL_DDL_R35=java.util.regex.Pattern.compile(
            "^(CREATE (?:TABLE|TRIGGER|VIEW|(?:UNIQUE )?INDEX)) IF NOT EXISTS ");
    private static String canonicalR31Definition(String sql) {
        if(sql==null)return "";
        if(sql.indexOf('\'')<0&&sql.indexOf('"')<0&&sql.indexOf('`')<0&&sql.indexOf('[')<0
                &&!sql.contains("--")&&!sql.contains("/*")&&sql.indexOf(" IF NOT EXISTS ")==sql.lastIndexOf(" IF NOT EXISTS ")
                &&(!sql.contains(" IF NOT EXISTS ")||OPTIONAL_DDL_R35.matcher(sql.trim()).find()))
            return normalizedTriggerR31(sql);
        String raw=sql.trim();
        if(raw.endsWith(";"))raw=raw.substring(0,raw.length()-1);
        StringBuilder out=new StringBuilder(raw.length());
        boolean space=false;
        for(int i=0;i<raw.length();){
            char c=raw.charAt(i++);
            if(c==' '||c=='\r'||c=='\n'||c=='\t'||c=='\f'||c==11){space=true;continue;}
            if(space&&out.length()!=0)out.append(' ');
            space=false;
            if(c=='-'&&i<raw.length()&&raw.charAt(i)=='-'||c=='/'&&i<raw.length()&&raw.charAt(i)=='*'){
                // The end of a line comment is significant. Conservatively
                // compare the remainder as stored, including its newlines.
                out.append(raw,i-1,raw.length());
                break;
            }
            out.append(c);
            if(c!='\''&&c!='"'&&c!='`'&&c!='[')continue;
            char end=c=='['?']':c;
            while(i<raw.length()){
                char q=raw.charAt(i++);
                out.append(q);
                if(q!=end)continue;
                if(c=='['||i==raw.length()||raw.charAt(i)!=end)break;
                out.append(end);i++;
            }
        }
        return OPTIONAL_DDL_R35.matcher(out).replaceFirst("$1 ");
    }

    /**
     * The HTTP owner appends observations before the first research slice.
     * Install only its two original tables during cold startup. Never scan
     * a populated legacy cache to build an index in the startup writer.
     * The complete R27 migration retains ownership of all deferred indexes.
     */
    static void ensureRealtimeTimelineR35(SQLiteDatabase db) {
        String[] tables = {SchemaR27.CHART_CACHE_DDL, IssueTimelineR30.DDL};
        String[] indexes = {IssueTimelineR30.EVENT_INDEX, IssueTimelineR30.INDEX};
        String[] names = {IssueTimelineR30.EVENT_TABLE, "r30_issue_timeline"};
        String op = "R35_REALTIME_TIMELINE";
        boolean own = !db.inTransaction();
        if (own) db.beginTransaction();
        try {
            requireExistingR31Definitions(db,op,indexes);
            for (int i=0; i<tables.length; i++) {
                if (schemaObjectExists(db,names[i])) continue;
                db.execSQL(tables[i]);
                db.execSQL(indexes[i]);
                requireExactR31Definitions(db,op,new String[]{indexes[i]});
            }
            requireExactR31Definitions(db,op,tables);
            if (own) db.setTransactionSuccessful();
        } finally {
            if (own) db.endTransaction();
        }
    }

    /**
     * The report reader can run before the research worker has completed the
     * full SU2 rollout. Install just its original, empty diagnostic stores in
     * one startup transaction. A partial or previously archived installation
     * is not a new store. Never manufacture a replacement for a lost ledger.
     * The SU2 owner still owns retention triggers, publication and readiness.
     */
    static void ensureDiagnosticStorageR35(SQLiteDatabase db) {
        String op="R35_DIAGNOSTIC_STORAGE";
        String[] names={"su2_diag_state","su2_diag_snapshot","su2_diag_shadow"};
        String[] ddl=new String[names.length];
        for (String statement : com.ethk3.novaonepro.strategyv2.StrategySchemaSU2.DDL) {
            for(int n=0;n<names.length;n++){
                if(statement.startsWith("CREATE TABLE IF NOT EXISTS "+names[n]+"(")){
                    if(ddl[n]!=null)throw new IllegalStateException("R35_DIAGNOSTIC_DUPLICATE_DEFINITION");
                    ddl[n]=statement;
                }
            }
        }
        for(String statement:ddl)if(statement==null)throw new IllegalStateException("R35_DIAGNOSTIC_MISSING_DEFINITION");
        boolean own=!db.inTransaction();
        if(own)db.beginTransaction();
        try{
            int existing=0;
            for(String name:names)if(schemaObjectExists(db,name))existing++;
            if(existing!=0){
                requireExactR31Definitions(db,op,ddl);
            }else{
                try(Cursor history=db.rawQuery("SELECT 1 FROM main.sqlite_master WHERE name COLLATE NOCASE IN "
                        +"('su2_model_genome','su2_live_state','r30_keep_su2_diag_snapshot') "
                        +"UNION ALL SELECT 1 FROM "+TABLE_JOURNAL+" WHERE domain=? LIMIT 1",new String[]{op})){
                    if(history.moveToFirst())throw new DatabaseCoordinator.SchemaPendingR31(op,"PREVIOUS_OWNER_WITHOUT_DIAGNOSIS");
                }
                Contract initial=new Contract(op,1,names);
                runStep(db,initial,"ORIGINAL_SU2_DIAGNOSIS_V1",write->{
                    for(String statement:ddl)write.execSQL(statement);
                    requireExactR31Definitions(write,op,ddl);
                });
                if(!stepComplete(db,initial,"ORIGINAL_SU2_DIAGNOSIS_V1"))
                    throw new IllegalStateException("R35_DIAGNOSTIC_STORAGE_NOT_COMMITTED");
            }
            if(own)db.setTransactionSuccessful();
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R35_DIAGNOSTIC_MIGRATION",failure);}
        finally{if(own)db.endTransaction();}
    }

    public static Contract r31TransportTimingContract() {
        return new Contract("REALTIME_R31_TIMING", FetchLedgerR925.R31_TIMING_REVISION,
                new String[] {"r31_fetch_timing", "r31_fetch_timing_issue", "r341_fetch_timing_finished",
                        "r341_fetch_trace_revision", "r341_fetch_trace_revision_retire", "r341_fetch_trace_guard", "r341_fetch_trace_locator"});
    }

    /** Startup-only additive domain, under the existing sole writer guard. */
    public static void migrateR31TransportTiming(SQLiteDatabase db) {
        boolean own = !db.inTransaction();
        try {
            if (own) db.beginTransaction();
            Contract contract = r31TransportTimingContract();
            prepareRepairIfDrift(db, contract);
            runStep(db, contract, "R341_TRANSPORT_TIMING_ARCHIVE_V2", FetchLedgerR925::ensureR31Timing);
            verifyAndStamp(db, contract);
            if (own) db.setTransactionSuccessful();
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("R31_TRANSPORT_TIMING_MIGRATION_FAILED", failure);
        } finally {
            if (own && db.inTransaction()) db.endTransaction();
        }
    }

    private static Contract observationScopeContract() {
        return new Contract("R341_OBSERVATION_SCOPE", 3,
                new String[]{RuntimeObservationScopeR341.DATABASE, RuntimeObservationScopeR341.EVENT_SCOPE,
                        "r341_observation_release",com.ethk3.novaonepro.strategyv2.RepairEffectLedgerR341.INSTALL,
                        com.ethk3.novaonepro.strategyv2.RepairEffectLedgerR341.EFFECT,
                        com.ethk3.novaonepro.strategyv2.RepairEffectLedgerR341.OBSERVATION,
                        com.ethk3.novaonepro.strategyv2.RepairEffectLedgerR341.OBSERVATION_INDEX});
    }

    static void migrateR341ObservationScope(SQLiteDatabase db) throws Exception {
        Contract contract = observationScopeContract();
        db.beginTransaction();
        try {
            prepareRepairIfDrift(db, contract);
            runStep(db, contract, "R342_OBSERVATION_SCOPE_APPEND_EFFECT_V3", tx->{
                RuntimeObservationScopeR341.installWithinTransaction(tx);
                com.ethk3.novaonepro.strategyv2.RepairEffectLedgerR341.installWithin(tx);
            });
            verifyAndStamp(db, contract);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static Contract analysisInputContract() {
        return new Contract("R341_ANALYSIS_INPUT", 1,
                new String[]{AnalysisInputEnvelopeR341.TABLE, "r341_analysis_input_no_update"});
    }

    static void migrateR341AnalysisInput(SQLiteDatabase db) throws Exception {
        Contract contract = analysisInputContract();
        if (matches(db, contract)) return;
        db.beginTransaction();
        try {
            prepareRepairIfDrift(db, contract);
            runStep(db, contract, "R341_ANALYSIS_INPUT_V1", AnalysisInputEnvelopeR341::ensureSchema);
            verifyAndStamp(db, contract);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    /** One original Legacy DDL statement, its exact before/after proof and the
     * Critical stamp share a commit. Never authenticate an already drifted
     * layout: only the production owner's declared object may change. */
    static void migrateLegacyDdlR31(SQLiteDatabase db,String sql,String object,String table,Step install) {
        Contract critical=criticalContract();
        Set<String> roots=new HashSet<>(Arrays.asList(critical.objects));
        boolean affected=roots.contains(object)||roots.contains(table),own=!db.inTransaction();
        try {
            if(own)db.beginTransaction();
            if(!affected){install.run(db);if(own)db.setTransactionSuccessful();return;}
            ensureInfrastructure(db);
            String reason=matchReason(db,critical);boolean trusted=reason.startsWith("MATCH");
            if(!trusted&&!"STAMP_MISSING".equals(reason))throw new DatabaseCoordinator.SchemaPendingR31("R31_LEGACY_CRITICAL_DDL","UNTRUSTED_CRITICAL:"+reason);
            Set<String> delta=Collections.singleton(object);
            String before=fingerprint(db,critical),core=fingerprint(db,critical,false,null,delta);
            install.run(db);
            if(!core.equals(fingerprint(db,critical,false,null,delta)))throw new IllegalStateException("R31_LEGACY_DDL_CHANGED_UNDECLARED_CRITICAL_OBJECT");
            String after=fingerprint(db,critical);
            if(trusted&&!before.equals(after)) {
                long now=System.currentTimeMillis();String statement=V51ChecksumEngine.sha256(sql);
                db.execSQL("INSERT OR IGNORE INTO "+TABLE_JOURNAL
                                +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                                +" VALUES(?,?,?,'COMPLETED',1,?,?,?,?,?, '')",
                        new Object[]{critical.domain,critical.revision,"R31_LEGACY_CRITICAL_DDL:"+statement,"EXACT_OWNER_DDL:"+statement,before,after,now,now});
                verifyAndStamp(db,critical);
            }
            if(own)db.setTransactionSuccessful();
        }catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new IllegalStateException("R31_LEGACY_CRITICAL_DDL_FAILED",failure);}
        finally{if(own&&db.inTransaction())db.endTransaction();}
    }

    static final String LEGACY_PREDRAW_CRITICAL_STEP_R341 = "R341_LEGACY_PREDRAW_CRITICAL_V1";

    // Only the packaged declaration can be reused. Every caller owns its
    // array, and every fingerprint still reads the current database.
    private static final class CriticalDeclaration {
        private static final Contract SPEC=buildCriticalDeclaration();
    }
    public static Contract criticalContract() {
        return new Contract(CriticalDeclaration.SPEC);
    }
    private static Contract buildCriticalDeclaration() {
        List<String> objects = new ArrayList<>(Arrays.asList(previousCriticalContractR341().objects));
        objects.add(LegacyPredrawContextBridgeR915.TABLE);
        objects.add(LegacyPredrawContextBridgeR915.POST_TABLE);
        objects.add(LegacyPredrawContextBridgeR915.POST_STATUS_INDEX);
        return new Contract(DOMAIN_CRITICAL, ReleaseManifestR926.CRITICAL_DOMAIN_REVISION,
                objects.toArray(new String[0]));
    }

    /** Read existing READY seals before changing an attachment. Incomplete domain migrations keep their own cursor. */
    static List<Contract> authenticatedMeterDomains(SQLiteDatabase db,String table) {
        List<Contract> authenticated=new ArrayList<>();
        if (!schemaObjectExists(db,TABLE_DOMAIN)) return authenticated;
        Contract[] domains={criticalContract(),researchContract(),legacyContract(),r31ObservationContract(),
                r31WriteContract(),r31SourceJournalContract(),r31TransportTimingContract(),r31FeedbackContract(),
                observationScopeContract(),analysisInputContract(),
                new Contract(RuntimeFaultOriginalStoreR335.DOMAIN,1,RuntimeFaultOriginalStoreR335.OBJECTS)};
        for (Contract domain:domains) {
            if (Arrays.binarySearch(domain.objects,table)<0) continue;
            String reason=matchReason(db,domain);
            if ("MATCH".equals(reason) || "FINGERPRINT_MISMATCH".equals(reason) && recoverMeterSeal(db,domain))
                authenticated.add(domain);
            else if (DOMAIN_CRITICAL.equals(domain.domain) && !"STAMP_MISSING".equals(reason))
                throw new IllegalStateException("R344_GROWTH_UNVERIFIED_CRITICAL:"+reason);
        }
        return authenticated;
    }

    // Never promote arbitrary DDL to a READY seal. A synchronous R952
    // owner can acknowledge one exact journalled transition at a time.
    static boolean recoverResearchSealR24(SQLiteDatabase db,Contract c){
        return recoverFeedbackSealR24(db,c)||recoverLifetimeSealR24(db,c)||recoverWindowSealR24(db,c)||recoverBirthSealR24(db,c);
    }
    static boolean recoverFeedbackSealR24(SQLiteDatabase db,Contract c){
        return recoverAdditiveSealR24(db,c,FeedbackCursorR24.INDEX_STEP);
    }
    static boolean recoverLifetimeSealR24(SQLiteDatabase db,Contract c){
        return recoverAdditiveSealR24(db,c,FeatureProofR24.LIFETIME_STEP);
    }
    static boolean recoverWindowSealR24(SQLiteDatabase db,Contract c){
        return recoverAdditiveSealR24(db,c,WindowClockR24.STEP);
    }
    static boolean recoverBirthSealR24(SQLiteDatabase db,Contract c){
        return recoverAdditiveSealR24(db,c,TaskBirthR24.STEP);
    }
    private static boolean recoverAdditiveSealR24(SQLiteDatabase db,Contract c,String step){
        boolean lifetime=FeatureProofR24.LIFETIME_STEP.equals(step),window=WindowClockR24.STEP.equals(step);
        boolean birth=TaskBirthR24.STEP.equals(step);
        if(!birth&&!window&&!lifetime&&!FeedbackCursorR24.INDEX_STEP.equals(step))return false;
        if(!DOMAIN_RESEARCH.equals(c.domain))return false;
        boolean own=!db.inTransaction();
        if(own)db.beginTransaction();
        try{
            String old,after;
            try(Cursor row=db.rawQuery("SELECT d.fingerprint,j.after_hash FROM "+TABLE_DOMAIN+" d JOIN "
                    +TABLE_JOURNAL+" j ON j.domain=d.domain AND j.revision=d.revision AND j.before_hash=d.fingerprint"
                    +" WHERE d.domain=? AND d.revision=? AND d.contract_hash=? AND d.state='READY' AND j.step_id=?"
                    +" AND j.status='COMPLETED' AND j.cursor='DONE' AND j.error_code='' AND j.completed_at>0"
                    +" AND j.before_hash<>j.after_hash AND length(j.before_hash)=64 AND length(j.after_hash)=64",
                    new String[]{c.domain,String.valueOf(c.revision),c.contractHash,step})){
                if(!row.moveToFirst())return false;
                old=row.getString(0);after=row.getString(1);
            }
            Set<String> delta=birth?TaskBirthR24.objects():window?WindowClockR24.objects():lifetime?Collections.singleton("r24_feature_lifetime"):
                    new HashSet<>(Arrays.asList("r24_pair_seek","r24_life_seek"));
            if(!(birth?TaskBirthR24.exact(db):window?WindowClockR24.exact(db):lifetime?FeatureProofR24.exactLifetime(db):FeedbackCursorR24.exactIndexes(db))||!allObjectsPresent(db,c)
                    ||!old.equals(fingerprint(db,c,false,null,delta))||!after.equals(fingerprint(db,c)))return false;
            verifyAndStamp(db,c);
            if(own)db.setTransactionSuccessful();
            return true;
        }finally{if(own)db.endTransaction();}
    }

    // These eight guards live on the original hot and retained draw tables.
    // Their installer owns only this exact change to the Critical domain.
    private static final String EVIDENCE_STEP_R24="R24_PAIRED_CALIBRATION_ORIGINALS_V1";
    private static Set<String> evidenceNamesR24(String[] definitions) {
        Set<String> names=new HashSet<>();
        for(String ddl:definitions) {
            String p="CREATE TRIGGER IF NOT EXISTS ";
            if(!ddl.startsWith(p)||!names.add(ddl.substring(p.length(),ddl.indexOf(' ',p.length()))))
                throw new IllegalStateException("R24_CRITICAL_EVIDENCE_DECLARATION");
        }
        if(names.size()!=8)throw new IllegalStateException("R24_CRITICAL_EVIDENCE_COUNT");
        return names;
    }
    private static boolean exactEvidenceR24(SQLiteDatabase db,String[] definitions,boolean missingAllowed) {
        for(String ddl:definitions){
            String name=ddl.split(" ",7)[5];
            try(Cursor c=db.rawQuery("SELECT type,sql FROM sqlite_master WHERE name=? COLLATE NOCASE",new String[]{name})){
                if(!c.moveToFirst()){if(missingAllowed)continue;return false;}
                if(!"trigger".equals(c.getString(0))||!ddl.replace(" IF NOT EXISTS "," ").equals(c.getString(1))
                        ||c.moveToNext())return false;
            }
        }
        return true;
    }
    private static void sealEvidenceR24(SQLiteDatabase db,Contract contract,String prior,String current){
        if(current.equals(prior))return;
        long now=System.currentTimeMillis();
        db.execSQL("INSERT INTO "+TABLE_JOURNAL
                +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                +" VALUES(?,?,?,'COMPLETED',1,'EXACT_EIGHT_DRAW_GUARDS',?,?,?,?,'')",
                new Object[]{contract.domain,contract.revision,EVIDENCE_STEP_R24,prior,current,now,now});
        verifyAndStamp(db,contract);
        if(!"MATCH".equals(matchReason(db,contract)))
            throw new IllegalStateException("R24_CRITICAL_EVIDENCE_READBACK");
    }
    public static void migrateEvidenceInputsR24(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException("R24_EVIDENCE_ORIGINAL_WRITER_REQUIRED");
        String[] definitions=com.ethk3.novaonepro.strategyv2.SchemaR27.criticalEvidenceInputsR24();
        Set<String> delta=evidenceNamesR24(definitions);
        Contract contract=criticalContract();
        String reason=schemaObjectExists(db,TABLE_DOMAIN)?matchReason(db,contract):"STAMP_MISSING";
        boolean trusted=reason.startsWith("MATCH");
        if(!trusted&&!"STAMP_MISSING".equals(reason))
            throw new DatabaseCoordinator.SchemaPendingR31(EVIDENCE_STEP_R24,"UNTRUSTED_CRITICAL:"+reason);
        if(exactEvidenceR24(db,definitions,false))return;
        if(!exactEvidenceR24(db,definitions,true))
            throw new DatabaseCoordinator.SchemaPendingR31(EVIDENCE_STEP_R24,"WRONG_EVIDENCE_GUARD");
        String before=trusted?fingerprint(db,contract):"";
        String other=trusted?fingerprint(db,contract,false,null,delta):"";
        for(String ddl:definitions)db.execSQL(ddl);
        if(!exactEvidenceR24(db,definitions,false))
            throw new IllegalStateException("R24_EVIDENCE_GUARD_READBACK");
        if(!trusted)return; // Initial installation is sealed by its own schema owner.
        if(!other.equals(fingerprint(db,contract,false,null,delta)))
            throw new IllegalStateException("R24_UNRELATED_CRITICAL_CHANGE");
        sealEvidenceR24(db,contract,before,fingerprint(db,contract));
    }

    /** An interim build installed the entire group without advancing its stamp.
     * Accept only an exact previous catalog plus all eight known definitions. */
    private static boolean recoverEvidenceInputsR24(SQLiteDatabase db,Contract contract){
        boolean own=!db.inTransaction();
        if(own)db.beginTransaction();
        try{
            String[] definitions=com.ethk3.novaonepro.strategyv2.SchemaR27.criticalEvidenceInputsR24();
            if(!exactEvidenceR24(db,definitions,false)||!completeCriticalJournal(db,contract)
                    ||stepComplete(db,contract,EVIDENCE_STEP_R24))return false;
            if(!schemaObjectExists(db,"r27_calibration_epoch_r24")
                    ||!schemaObjectExists(db,"r29_pair_revision_r24")
                    ||!schemaObjectExists(db,"r29_freeze_verdict_r24"))return false;
            String prior=fingerprint(db,contract,false,null,evidenceNamesR24(definitions));
            if(!"MATCH".equals(matchReason(db,contract,prior)))return false;
            sealEvidenceR24(db,contract,prior,fingerprint(db,contract));
            if(own)db.setTransactionSuccessful();
            return true;
        }finally{if(own)db.endTransaction();}
    }

    static final String FEEDBACK_WITNESS_STEP="R24_FEEDBACK_READ_WITNESS_V1_";

    /** A contended historical read also changes Critical's catalog. Only
     * the witness writer may add the next canonical trigger. DDL, receipt
     * and compare-and-set of the prior READY stamp share that transaction. */
    public static void migrateFeedbackWitnessR24(SQLiteDatabase db,int index){
        if(!db.inTransaction())throw new IllegalStateException("R24_WITNESS_WRITER_REQUIRED");
        String ddl=SourceWitnessR24.feedbackDdl(index);
        Contract contract=criticalContract();
        Set<String> installed=SourceWitnessR24.feedbackPrefix(db);
        if(installed.size()!=index-1)throw new IllegalStateException("R24_WITNESS_OUT_OF_ORDER");
        String before=fingerprint(db,contract,false);
        if(!"MATCH".equals(matchReason(db,contract,before))||!completeCriticalJournal(db,contract))
            throw new IllegalStateException("R24_WITNESS_UNVERIFIED_CRITICAL");
        db.execSQL(ddl);
        Set<String> delta=SourceWitnessR24.feedbackPrefix(db);
        if(delta.size()!=index||!delta.containsAll(installed))
            throw new IllegalStateException("R24_WITNESS_CATALOG");
        delta.removeAll(installed);
        if(delta.size()!=1||!before.equals(fingerprint(db,contract,false,null,delta)))
            throw new IllegalStateException("R24_WITNESS_OTHER_CHANGE");
        sealFeedbackWitnessR24(db,contract,before,"INSTALL_"+index,index);
    }

    private static void sealFeedbackWitnessR24(SQLiteDatabase db,Contract contract,String before,String action,int count){
        verifyObjects(db,contract);
        String after=fingerprint(db,contract,false);
        if(before.equals(after))throw new IllegalStateException("R24_WITNESS_NO_DELTA");
        String step=FEEDBACK_WITNESS_STEP+action;
        long now=System.currentTimeMillis();
        db.execSQL("INSERT INTO "+TABLE_JOURNAL
                +"(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                +" VALUES(?,?,?,'COMPLETED',1,?,?,?,?,?,'')",
                new Object[]{contract.domain,contract.revision,step,"EXACT_PREFIX_"+count,before,after,now,now});
        db.execSQL("UPDATE "+TABLE_DOMAIN+" SET fingerprint=?,updated_at=? WHERE domain=? AND revision=?"
                +" AND contract_hash=? AND state='READY' AND fingerprint=?",
                new Object[]{after,now,contract.domain,contract.revision,contract.contractHash,before});
        if(!stepComplete(db,contract,step)||!"MATCH".equals(matchReason(db,contract,fingerprint(db,contract,false))))
            throw new IllegalStateException("R24_WITNESS_SEAL_READBACK");
    }

    /** 411-413 could stop after any of the three ordered additions. The
     * previously sealed, entire Critical catalog must be reproducible by
     * subtracting exactly those definitions. No replay after a seal. */
    private static boolean recoverFeedbackWitnessR24(SQLiteDatabase db,Contract contract){
        boolean own=!db.inTransaction();
        if(own)db.beginTransaction();
        try{
            Set<String> prefix;
            try{prefix=SourceWitnessR24.feedbackPrefix(db);}
            catch(IllegalStateException invalid){return false;}
            if(prefix.isEmpty()||!completeCriticalJournal(db,contract)
                    ||!stepComplete(db,contract,LEGACY_PREDRAW_CRITICAL_STEP_R341))return false;
            try(Cursor c=db.rawQuery("SELECT 1 FROM "+TABLE_JOURNAL+" WHERE domain=? AND revision=? AND step_id GLOB ? LIMIT 1",
                    new String[]{contract.domain,String.valueOf(contract.revision),FEEDBACK_WITNESS_STEP+"*"})){
                if(c.moveToFirst())return false;
            }
            String before=fingerprint(db,contract,false,null,prefix);
            if(!"MATCH".equals(matchReason(db,contract,before)))return false;
            sealFeedbackWitnessR24(db,contract,before,"RECOVER",prefix.size());
            if(own)db.setTransactionSuccessful();
            return true;
        }finally{if(own)db.endTransaction();}
    }

    private static boolean recoverMeterSeal(SQLiteDatabase db,Contract contract) {
        if (!RetentionRevisionSchemaCP12.GROWTH_SCHEMA.equals(
                RetentionRevisionSchemaCP12.definition(db,RetentionRevisionSchemaCP12.GROWTH))) return false;
        boolean own=!db.inTransaction();
        if (own) db.beginTransaction();
        try {
            String stored;
            try (Cursor row=db.rawQuery("SELECT fingerprint FROM "+TABLE_DOMAIN
                    +" WHERE domain=? AND contract_hash=? AND revision=? AND state='READY'",
                    new String[]{contract.domain,contract.contractHash,String.valueOf(contract.revision)})) {
                if (!row.moveToFirst()) return false;
                stored=row.getString(0);
            }
            if (!meterPreimageMatches(db,contract,stored)) return false;
            verifyAndStamp(db,contract);
            if (own) db.setTransactionSuccessful();
            return true;
        } finally { if (own) db.endTransaction(); }
    }

    private static boolean meterPreimageMatches(SQLiteDatabase db,Contract contract,String stored) {
        Set<String> wanted=new HashSet<>(Arrays.asList(contract.objects));
        java.util.LinkedHashMap<String,String> inserts=new java.util.LinkedHashMap<>();
        List<String> rows=new ArrayList<>();
        // The owner inserts counter rows once, with both triggers, even when later upgrading its INSERT body.
        try (Cursor receipts=db.rawQuery("SELECT source_table,started_at,inserted_rows,deleted_rows FROM "
                +RetentionRevisionSchemaCP12.GROWTH+" ORDER BY rowid",null)) {
            while (receipts.moveToNext()) {
                String table=receipts.getString(0);
                if (!wanted.contains(table)) continue;
                if (!RetentionTableRegistryCP12.GROWTH_TABLES.contains(table) || receipts.getLong(1)<=0
                        || receipts.getLong(2)<0 || receipts.getLong(3)<0) return false;
                inserts.put(table,null);
            }
        }
        if (inserts.isEmpty()) return false;
        Set<String> deletes=new HashSet<>();
        try (Cursor c=contractCatalogRows(db,wanted,false)) {
            while (c.moveToNext()) {
                String type=safe(c.getString(0)), name=safe(c.getString(1)), table=safe(c.getString(2));
                if (!wanted.contains(name) && !wanted.contains(table)) continue;
                String sql=c.getString(3);
                if (inserts.containsKey(table) && name.equals("r344_meter_INSERT_"+table)) {
                    if (!"trigger".equals(type) || !(RetentionRevisionSchemaCP12.meterSql(table,true,true).equals(sql)
                            || RetentionRevisionSchemaCP12.meterSql(table,true,false).equals(sql))) return false;
                    inserts.put(table,sql);
                } else if (inserts.containsKey(table) && name.equals("r344_meter_DELETE_"+table)) {
                    if (!"trigger".equals(type) || !RetentionRevisionSchemaCP12.meterSql(table,false,false).equals(sql)) return false;
                    deletes.add(table);
                } else rows.add(type+'|'+name+'|'+table+'|'+safe(sql));
            }
        }
        if (inserts.containsValue(null) || !deletes.equals(inserts.keySet())) return false;
        if (digestRows(contract,rows).equals(stored)) return true;
        List<String> legacy=new ArrayList<>(rows);
        for (java.util.Map.Entry<String,String> entry:inserts.entrySet()) {
            String table=entry.getKey();
            String prefix="trigger|r344_meter_INSERT_"+table+'|'+table+'|';
            String deletion="trigger|r344_meter_DELETE_"+table+'|'+table+'|'+RetentionRevisionSchemaCP12.meterSql(table,false,false);
            rows.add(deletion); rows.add(prefix+entry.getValue());
            legacy.add(deletion); legacy.add(prefix+RetentionRevisionSchemaCP12.meterSql(table,true,false));
            if (digestRows(contract,rows).equals(stored) || digestRows(contract,legacy).equals(stored)) return true;
        }
        // The older counter-only INSERT was subsequently upgraded by nextGrowthMeter in table-name order.
        for (String table:new java.util.TreeSet<>(inserts.keySet())) {
            String prefix="trigger|r344_meter_INSERT_"+table+'|'+table+'|';
            legacy.remove(prefix+RetentionRevisionSchemaCP12.meterSql(table,true,false));
            legacy.add(prefix+inserts.get(table));
            if (digestRows(contract,legacy).equals(stored)) return true;
        }
        return false;
    }

    /** Recognizes the immediately preceding complete stamp. The stamp and new step commit together. */
    static void migrateLegacyPredrawCriticalFromVerifiedStampR341(SQLiteDatabase db) throws Exception {
        Contract current = criticalContract();
        String currentReason = matchReason(db, current);
        if (currentReason.startsWith("MATCH") || "FINGERPRINT_MISMATCH".equals(currentReason) && (recoverFeedbackWitnessR24(db,current)
                ||recoverEvidenceInputsR24(db,current)||recoverMeterSeal(db,current))) return;
        Contract previous = previousCriticalContractR341();
        String previousReason = matchReason(db, previous);
        if ("FINGERPRINT_MISMATCH".equals(previousReason) && recoverMeterSeal(db,previous)) previousReason="MATCH";
        if (!previousReason.startsWith("MATCH")) {
            if ("FINGERPRINT_MISMATCH".equals(previousReason) || "FINGERPRINT_MISMATCH".equals(currentReason)
                    || ("CONTRACT_MISMATCH".equals(previousReason) && "CONTRACT_MISMATCH".equals(currentReason))) {
                throw new IllegalStateException("R341_INTEGRITY_UNRECOGNIZED_CRITICAL_STAMP:"
                        + previousReason + "|" + currentReason);
            }
            return;
        }
        db.beginTransaction();
        try {
            final String before = fingerprint(db, previous);
            runStep(db, current, LEGACY_PREDRAW_CRITICAL_STEP_R341, DbHelper::ensureLegacyPredrawCriticalSchemaR341);
            LegacyPredrawContextBridgeR915.requireReady(db);
            if (!before.equals(fingerprint(db, previous)))
                throw new IllegalStateException("R341_INTEGRITY_CRITICAL_PREVIOUS_OBJECT_CHANGED");
            verifyAndStamp(db, current);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    static Contract previousCriticalContractR341() {
        return new Contract(
                DOMAIN_CRITICAL,
                ReleaseManifestR926.CRITICAL_DOMAIN_REVISION,
                new String[] {
                    "r26_feedback",
                    DbHelper.TABLE_DRAWS,
                    DrawDependencyInputCP12.TABLE,
                    DrawDependencyInputCP12.SOURCE,
                    "cp12_draw_dependency_immutable",
                    "cp12_draw_dependency_delete_guard",
                    DbHelper.TABLE_DECISIONS,
                    DbHelper.TABLE_TRADES,
                    DbHelper.TABLE_SHADOW,
                    DbHelper.TABLE_APP_STATE,
                    DbHelper.TABLE_R35_SHADOW_OBSERVATION,
                    "cp12_canonical_reason_immutable",
                    DbHelper.TABLE_R35_OOS_LABEL,
                    DbHelper.TABLE_R35_RUNTIME_HEALTH,
                    DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB,
                    DbHelper.TABLE_R36_ANALYSIS_REQUEST,
                    DbHelper.TABLE_R36_SETTLEMENT_TASK,
                    DbHelper.TABLE_R815_CRITICAL_ERROR,
                    DbHelper.TABLE_R815_LONG_TEXT,
                    DbHelper.TABLE_R815_RECOVERY_GENERATION,
                    DbHelper.TABLE_R815_SHADOW_SIDECAR,
                    DbHelper.TABLE_R906_ISSUE_CLOSURE,
                    DbHelper.TABLE_R906_SETTLEMENT_OUTBOX,
                    DbHelper.TABLE_R906_SELECTED_EVIDENCE,
                    DbHelper.TABLE_R906_RUNTIME_TRUTH,
                    V51Repository.ISSUE,
                    V51Repository.ACTION_SPACE,
                    V51Repository.CHAMPION,
                    V51Repository.FUNNEL,
                    V51Repository.SELECTED,
                    V51Repository.AUTH,
                    RuntimeEventLedgerR926.TABLE_EVENT,
                    RuntimeEventLedgerR926.TABLE_PROJECTION,
                    RuntimeEventLedgerR926.TABLE_OUTBOX,
                    SchemaRevisionR925.TABLE_FETCH_LEDGER,
                    SchemaRevisionR925.TABLE_PREDICTION_TIMING,
                    RuntimeResourceAuditR927.TABLE,
                    SchemaRevisionR925.TABLE_RUNTIME_EPOCH
                });
    }

    // Only the packaged declaration can be reused. Every caller owns its
    // array, and every fingerprint still reads the current database.
    private static final class ResearchDeclaration {
        private static final Contract SPEC=buildResearchDeclaration();
    }
    public static Contract researchContract() {
        return new Contract(ResearchDeclaration.SPEC);
    }
    private static Contract buildResearchDeclaration() {
        return new Contract(
                DOMAIN_RESEARCH,
                ReleaseManifestR926.RESEARCH_DOMAIN_REVISION,
                new String[] {
                    DbHelper.TABLE_R815_RESEARCH_CANDIDATE,
                    DbHelper.TABLE_R815_RESEARCH_EVAL,
                    DbHelper.TABLE_R815_RESEARCH_ARTIFACT,
                    DbHelper.TABLE_R815_RESEARCH_QUEUE,
                    DbHelper.TABLE_R906_RESEARCH_ASSET,
                    DbHelper.TABLE_R906_RESEARCH_EVAL_COVERAGE,
                    DbHelper.TABLE_R906_RESEARCH_COMPACT_LABEL,
                    DbHelper.TABLE_R906_RESEARCH_LEARNER_UPDATE,
                    DbHelper.TABLE_R906_RESEARCH_ARTIFACT_JOB,
                    DbHelper.TABLE_R906_RESEARCH_CERTIFICATE,
                    DbHelper.TABLE_R908_ALGORITHM_GENOME,
                    DbHelper.TABLE_R908_ALGORITHM_PREDRAW,
                    SchemaRevisionR925.TABLE_LIFECYCLE_AUDIT,
                    SchemaRevisionR925.TABLE_CAPTURE_OPPORTUNITY,
                    SchemaRevisionR925.TABLE_PROMOTION_WINDOW,
                    SchemaRevisionR925.TABLE_PROMOTION_HISTORY,
                    SchemaRevisionR925.TABLE_HYPOTHESIS,
                    SchemaRevisionR925.TABLE_CANDIDATE_COVERAGE,
                    SchemaRevisionR925.TABLE_ATOM_QUALITY,
                    SchemaRevisionR925.TABLE_ATOM_EDGE,
                    ResearchPlatformStoreR929.TABLE_TRIAL,
                    ResearchPlatformStoreR929.TABLE_CERTIFICATE,
                    ResearchPlatformStoreR929.TABLE_BUNDLE,
                    ResearchPlatformStoreR929.TABLE_CONTRIBUTION,
                    ResearchPlatformStoreR929.TABLE_EVENT,
                    ResearchPlatformStoreR929.TABLE_CERT_GATE,
                    ResearchPlatformStoreR929.TABLE_CERT_HISTORY,
                    ResearchPlatformStoreR929.TABLE_REVOCATION,
                    UnifiedResearchChoiceR932.TABLE,
                    "idx_r929_trial_family", "idx_r929_bundle_one_active",
                    "idx_r929_cert_lookup", "idx_r929_contribution_issue",
                    DirectedResearchCreationR932.GROUP, DirectedResearchCreationR932.ATTEMPT, DirectedResearchCreationR932.CURSOR,
                    ResearchLifecycleR932.TABLE,
                    ResearchLifecycleR932.EVENT,
                    ResearchLifecycleR932.ELITE,
                    ResearchLifecycleR932.CHILD,
                    CandidateCalibrationR932.OBS,
                    CandidateCalibrationR932.MODEL,
                    CandidateCalibrationR932.STUDY,
                    FixedResearchWindowR932.WINDOW,
                    FixedResearchWindowR932.CHAMPION,
                    FixedResearchWindowR932.PAIR,
                    FixedResearchWindowR932.CONTRACT,
                    AtomCaptureR932.TABLE,
                    AtomCaptureR932.QUALITY,
                    ObservationGenerationR932.META,
                    ObservationGenerationR932.RESTART,
                    ResearchMultiplicityR932.FAMILY,
                    ResearchMultiplicityR932.HYPOTHESIS,
                    ResearchMultiplicityR932.ALIAS,
                    ResearchMultiplicityR932.LOOK,
                    ResearchMultiplicityR932.RESEARCH, ResearchMultiplicityR932.IDENTITY,
                    ResearchTaskQueueR967.TABLE, ResearchTaskQueueR967.PIN, ResearchTaskQueueR967.LANE,
                    ResearchGatePlanR967.POLICY, ResearchGatePlanR967.PLAN, ResearchGatePlanR967.REQUIRED,
                    ResearchEvaluationRunR967.RUN, ResearchEvaluationRunR967.INPUT, ResearchEvaluationRunR967.EVAL, ResearchEvaluationRunR967.ALL,
                    "r969_run_no_replace", "r969_input_no_replace", "r969_eval_no_replace",
                    "r967_numeric_training_run_no_update", "r967_numeric_training_run_no_delete", "r967_numeric_training_input_no_update", "r967_numeric_training_input_no_delete", "r967_frozen_evaluation_v2_no_update", "r967_frozen_evaluation_v2_no_delete",
                    HistoricalGenomeImportR967.SOURCE, HistoricalGenomeImportR967.ARCHIVE, HistoricalGenomeImportR967.USE,
                    "research_historical_source_r967_no_update", "research_historical_source_r967_no_delete", "research_historical_source_r967_no_replace",
                    "research_historical_genome_archive_r967_no_update", "research_historical_genome_archive_r967_no_delete", "research_historical_genome_archive_r967_no_replace",
                    "research_historical_genome_use_r967_no_update", "research_historical_genome_use_r967_no_delete", "research_historical_genome_use_r967_no_replace",
                    PairedResearchChallengeR932.TABLE,
                    PairedResearchChallengeR932.PREDICTION,
                    FixedWindowStatisticsR932.TABLE,
                    AtomicToolWorldR943.CONTEXT, AtomicToolWorldR943.QUALITY, AtomicToolWorldR943.MODEL, StagedResearchRosterR943.TABLE, StagedResearchRosterR943.MANIFEST,
                    AlgorithmProofRecoveryR948.HEAD, AlgorithmProofRecoveryR948.AUDIT, AlgorithmProofRecoveryR948.QUARANTINE,
                    GlobalResearchScheduleR932.PLAN, GlobalResearchScheduleR932.TASK,
                    GlobalResearchScheduleR932.IDENTITY, GlobalResearchScheduleR932.PROXY,
                    ResearchCaptureLedgerR932.TABLE, ResearchCaptureLedgerR932.EVENT,
                    CandidateExecutionAuditR932.TABLE, FixedWindowCertificatePublisherR932.TABLE,
                    ResearchCohortR932.IDENTITY, ResearchCohortR932.COMPARISON, ResearchCohortR932.CHAMPION,
                    AtomAdmissionAuditR932.AUDIT, AtomAdmissionAuditR932.RECOVERY, AtomAdmissionAuditR932.ARCHIVE,
                    ModuleAblationR932.TABLE, ModuleCalibrationR932.OBS, ModuleCalibrationR932.MODEL,
                    MolecularToolWorldR947.TABLE, CausalResearchFeedbackR947.TABLE,
                    "r952_runtime_event", "r952_research_outbox", "r952_learning_cursor",
                    "r952_candidate_funnel", "r952_module_registry", "r952_recovery_journal",
                    "r952_candidate", "r952_candidate_predraw", "r952_intent", "r952_artifact",
                    "r952_world_atom", "r952_world_molecule", "r952_causal_edge", "r952_matrix_snapshot",
                    "r952_knowledge", "r952_pareto", "r958_frozen_candidate", "r958_frozen_predraw",
                    "idx_r958_world_semantic", "r952_world_atom_immutable_update", "r952_world_atom_immutable_delete",
                    "r952_world_molecule_immutable_update", "r952_world_molecule_immutable_delete"
                    , "r952_matrix_feedback", "r952_matrix_snapshot_immutable_update", "r952_matrix_feedback_immutable_update"
                    , "r952_knowledge_immutable_update", "r952_knowledge_admission_delete", "r959_schedule_mode_immutable"
                    , "research_plan_migration_v2", "research_task_checkpoint_v2", "research_capture_reservation_v2", "idx_cp2_capture_due", "research_capture_gap_v2", "research_atom_spec_v2", "research_atom_binding_v2", "research_matrix_checkpoint_v2", "research_projection_ack_v2", "research_finding_v2", "idx_cp2_finding_queue", "research_action_v2", "research_result_v2", "research_certificate_policy_v2", "research_evidence_archive_v2", "idx_cp2_archive_prune", "research_finding_evidence_v2", "research_molecule_seed_v2", "idx_cp4_molecule_seed_state", "research_evidence_archive_member_v2", "idx_cp4_archive_member_lookup", "research_retention_permit_v2", "research_evidence_locator_v2", "research_cp4_frozen_lifetime", "research_cp4_window_binding", "cp4_lifetime_no_replace", "cp4_binding_no_replace", "research_cp4_frozen_lifetime_immutable_UPDATE", "research_cp4_frozen_lifetime_immutable_DELETE", "research_cp4_window_binding_immutable_UPDATE", "research_cp4_window_binding_immutable_DELETE", "research_cp4_candidate_resource", "idx_cp4_resource_target", "research_cp4_candidate_resource_immutable_UPDATE", "research_cp4_candidate_resource_immutable_DELETE", "cp4_candidate_resource_conflict"
                    , "diagnosis_fix_plan","cp12_revision_diagnosis_fix_plan_insert","cp12_revision_diagnosis_fix_plan_update","cp12_revision_diagnosis_fix_plan_delete","cp12_archive_guard_diagnosis_fix_plan","cp12_domain_null_diagnosis_fix_plan","cp12_domain_cap_diagnosis_fix_plan","dynamic_freeze_matrix","cp12_revision_dynamic_freeze_matrix_insert","cp12_revision_dynamic_freeze_matrix_update","cp12_revision_dynamic_freeze_matrix_delete","cp12_archive_guard_dynamic_freeze_matrix","cp12_domain_null_dynamic_freeze_matrix","cp12_domain_cap_dynamic_freeze_matrix","module_effect_cache","cp12_revision_module_effect_cache_insert","cp12_revision_module_effect_cache_update","cp12_revision_module_effect_cache_delete","cp12_archive_guard_module_effect_cache","cp12_domain_null_module_effect_cache","cp12_domain_cap_module_effect_cache","shadow_promotion_cache","cp12_revision_shadow_promotion_cache_insert","cp12_revision_shadow_promotion_cache_update","cp12_revision_shadow_promotion_cache_delete","cp12_archive_guard_shadow_promotion_cache","cp12_domain_null_shadow_promotion_cache","cp12_domain_cap_shadow_promotion_cache","adaptive_judge_log","cp12_revision_adaptive_judge_log_insert","cp12_revision_adaptive_judge_log_update","cp12_revision_adaptive_judge_log_delete","cp12_archive_guard_adaptive_judge_log","diagnosis_case_log","cp12_revision_diagnosis_case_log_insert","cp12_revision_diagnosis_case_log_update","cp12_revision_diagnosis_case_log_delete","cp12_archive_guard_diagnosis_case_log"
                    // F05 additive objects change contractHash: an old READY stamp cannot skip migration.
                    , "research_exact_probability_f05", "f05_exact_probability_no_update", "f05_exact_probability_no_replace"
                    , "f05_cal_model_no_update", "f05_cal_model_no_replace", "f05_cal_frozen_obs_no_update", "f05_cal_frozen_obs_no_replace"
                    , "f05_cal_model_archive_delete", "f05_cal_frozen_obs_archive_delete"
                    // Additive seek contract changes contractHash and rearms an old READY domain.
                    , "research_molecule_import_checkpoint_cp12", "cp12_molecule_checkpoint_identity", "cp12_molecule_checkpoint_no_delete", "cp12_molecule_checkpoint_no_replace"
                    // CP12 required owner storage; retain all existing CP4 required objects.
                    , "r967_frozen_evaluation_v2", "research_action_input_boundary_cp12", "research_action_proposal_cp12", "research_action_result_binding_cp12", "research_artifact_identity_v2", "research_atom_catalog_import_cp12", "research_calibration_quality_cp12", "research_development_receipt_v2", "research_durable_model_identity_cp12", "research_durable_model_ref_cp12", "research_family_creation_cp12", "research_family_cursor_cp12", "research_family_wheel_cp12", "research_feedback_rejection_cp12", "research_formal_observation_cp12", "research_matrix_input_cp12", "research_matrix_regime5_cp12", "research_matrix_spec_cp12", "research_matrix_terminal_cp12", "research_molecule_import_cp12", "research_molecule_use_cp12", "research_row_revision_v2", "research_task_input_binding_v2", "research_task_retention_expiry_cp12", "research_training_attachment_cp12", "research_training_feature_cursor_cp12", "research_training_feature_row_cp11", "research_training_input_v2", "research_training_protocol_attachment_cp12", "research_training_protocol_v2", "research_training_registration_row_cp12", "research_working_storage_cp12", "research_working_storage_ref_cp12", "cp12_candidate_semantic_identity", "cp12_candidate_semantic_immutable", "cp12_canonical_reason_immutable", "research_atom_admission_cp12", "research_action_teacher_binding_cp12", "research_child_teacher_lineage_cp12", "research_action_teacher_witness_cp12"
                });
    }

    public static Contract legacyContract() {
        List<String> objects=new ArrayList<>(Arrays.asList(new String[] {
                    DbHelper.TABLE_REALTIME_VALIDATE,
                    DbHelper.TABLE_TEACHER_SNAPSHOT,
                    DbHelper.TABLE_LEARNING_CASE_LOG,
                    DbHelper.TABLE_RUNTIME_PROFILE_CACHE,
                    DbHelper.TABLE_STATE_NUMBER_PROFILE,
                    DbHelper.TABLE_AUTO_LEARN_CURSOR,
                    DbHelper.TABLE_TEACHER_MATRIX_SAMPLE,
                    DbHelper.TABLE_TEACHER_MATRIX_PROFILE,
                    DbHelper.TABLE_TEACHER_MATRIX_COMBO_PROFILE,
                    DbHelper.TABLE_TEACHER_MATRIX_REPORT
                }));
        Collections.addAll(objects,LegacySchemaCoordinatorR926.requiredMainChainObjectsR31());
        return new Contract(DOMAIN_LEGACY,ReleaseManifestR926.LEGACY_DOMAIN_REVISION,
                new java.util.LinkedHashSet<>(objects).toArray(new String[0]));
    }

    public static void ensureInfrastructure(SQLiteDatabase db) {
        if (db == null) throw new IllegalArgumentException("R926_SCHEMA_DB_NULL");
        // Read paths call this repeatedly while the legacy catalogue is growing.
        // CREATE IF NOT EXISTS still makes Android compile a schema statement each time.
        // A fresh, typed census is equivalent to those no-op creates when all three
        // objects already exist; missing objects still execute the original DDL below.
        // No schema_version, domain fingerprint or READY result is cached.
        int present=0;
        try(Cursor c=db.rawQuery("SELECT name,type FROM sqlite_master WHERE name IN (?,?,?)",
                new String[]{TABLE_DOMAIN,TABLE_JOURNAL,"idx_r926_migration_status"})){
            while(c.moveToNext()){
                String name=c.getString(0),type=c.getString(1);
                if(TABLE_DOMAIN.equals(name)&&"table".equals(type))present|=1;
                if(TABLE_JOURNAL.equals(name)&&"table".equals(type))present|=2;
                if("idx_r926_migration_status".equals(name)&&"index".equals(type))present|=4;
            }
        }
        if(present==7)return;
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_DOMAIN
                + "(domain TEXT PRIMARY KEY,revision INTEGER NOT NULL,contract_hash TEXT NOT NULL,"
                + "fingerprint TEXT NOT NULL,state TEXT NOT NULL,cursor TEXT NOT NULL DEFAULT '',"
                + "started_at INTEGER NOT NULL DEFAULT 0,updated_at INTEGER NOT NULL,last_error TEXT NOT NULL DEFAULT '')");
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_JOURNAL
                + "(domain TEXT NOT NULL,revision INTEGER NOT NULL,step_id TEXT NOT NULL,status TEXT NOT NULL,"
                + "attempt INTEGER NOT NULL DEFAULT 0,cursor TEXT NOT NULL DEFAULT '',before_hash TEXT NOT NULL DEFAULT '',"
                + "after_hash TEXT NOT NULL DEFAULT '',started_at INTEGER NOT NULL DEFAULT 0,completed_at INTEGER NOT NULL DEFAULT 0,"
                + "error_code TEXT NOT NULL DEFAULT '',PRIMARY KEY(domain,revision,step_id))");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r926_migration_status ON " + TABLE_JOURNAL
                + "(domain,revision,status,started_at)");
    }

    /** One SQLite statement, two separately authenticated roots. Nothing from
     * this read is retained across attempts, writers, approvals or revocations.
     * Each named trigger also belongs to every matched tbl_name. */
    public static boolean mainlineContractsReadyR24(SQLiteDatabase db){
        if(db==null)return false;
        Contract choice=r31MainlineChoiceContract(), receipt=r31QualificationReceiptContract();
        Set<String> left=new HashSet<>(Arrays.asList(choice.objects));
        Set<String> right=new HashSet<>(Arrays.asList(receipt.objects));
        Set<String> all=new HashSet<>(left);
        all.addAll(right);
        List<String> first=new ArrayList<>(),second=new ArrayList<>();
        String choiceSeal=null,receiptSeal=null;
        try(Cursor c=contractCatalogRows(db,all,false,new Contract[]{choice,receipt})){
            while(c.moveToNext()){
                int kind=c.getInt(4);
                if(kind!=0){
                    Contract one=kind==1?choice:receipt;
                    if((kind!=1&&kind!=2)||c.getInt(0)!=one.revision
                            ||!one.contractHash.equals(c.getString(1))||!"READY".equals(c.getString(3))
                            ||c.isNull(2))return false;
                    if(kind==1){
                        if(choiceSeal!=null)return false;
                        choiceSeal=c.getString(2);
                    }else{
                        if(receiptSeal!=null)return false;
                        receiptSeal=c.getString(2);
                    }
                    continue;
                }
                String name=safe(c.getString(1)),table=safe(c.getString(2));
                boolean a=left.contains(name)||left.contains(table);
                boolean b=right.contains(name)||right.contains(table);
                if(!a&&!b)continue;
                String row=safe(c.getString(0))+'|'+name+'|'+table+'|'+safe(c.getString(3));
                if(a)first.add(row);
                if(b)second.add(row);
            }
            // A cursor spanning multiple windows can execute the query again.
            // Outside a transaction, use the original fresh independent checks
            // in this unusual case instead of mixing window snapshots.
            if(c instanceof android.database.AbstractWindowedCursor&&!db.inTransaction()){
                android.database.CursorWindow window=((android.database.AbstractWindowedCursor)c).getWindow();
                if(window==null||window.getStartPosition()!=0||window.getNumRows()!=c.getCount())
                    return matches(db,choice)&&matches(db,receipt);
            }
            return choiceSeal!=null&&receiptSeal!=null&&digestRows(choice,first).equals(choiceSeal)
                    &&digestRows(receipt,second).equals(receiptSeal);
        }catch(RuntimeException unreadable){
            return false;
        }
    }

    public static boolean matches(SQLiteDatabase db, Contract contract) {
        return matchReason(db, contract).startsWith("MATCH");
    }

    /** Records which existing stamp check failed; never treats missing evidence as ready. */
    public static String matchReason(SQLiteDatabase db, Contract contract) {
        return matchReason(db,contract,null);
    }

    /** A caller in the same write transaction can reuse the exact catalogue it just authenticated. */
    private static String matchReason(SQLiteDatabase db, Contract contract, String currentFingerprint) {
        if (db == null || contract == null) return "ARGUMENT_MISSING";
        Cursor c = null;
        try {
            c = db.rawQuery("SELECT revision,contract_hash,fingerprint,state FROM " + TABLE_DOMAIN
                    + " WHERE domain=?", new String[] {contract.domain});
            if (!c.moveToFirst()) return "STAMP_MISSING";
            if (c.getInt(0) != contract.revision) return "REVISION_MISMATCH";
            if (!contract.contractHash.equals(c.getString(1))) return "CONTRACT_MISMATCH";
            if (!"READY".equals(c.getString(3))) return "STATE_NOT_READY";
            String stored = c.getString(2);
            String actual=currentFingerprint==null?fingerprint(db,contract):currentFingerprint;
            if (actual.equals(stored)) return "MATCH";
            if (DOMAIN_CRITICAL.equals(contract.domain)
                    && completeCriticalJournal(db, contract)
                    && (com.ethk3.novaonepro.strategyv2.ResearchInputPinR30R1.triggersValid(db)
                        || "OLD_EXACT".equals(com.ethk3.novaonepro.strategyv2.ResearchSourceJournalR31.inspectUpgradeR31(db)))
                    && fingerprintWithoutResearchPinDrawTriggers(db, contract).equals(stored))
                return "MATCH_R30_PIN_DRAW_ADDITION";
            return "FINGERPRINT_MISMATCH";
        } catch (RuntimeException unavailable) { return "STAMP_UNREADABLE"; }
        finally { if (c != null) c.close(); }
    }

    private static boolean completeCriticalJournal(SQLiteDatabase db, Contract contract) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*), SUM(CASE WHEN status<>'COMPLETED' THEN 1 ELSE 0 END) FROM "
                + TABLE_JOURNAL + " WHERE domain=? AND revision=?",
                new String[]{contract.domain, String.valueOf(contract.revision)})) {
            if (!c.moveToFirst() || c.getLong(0) == 0 || c.getLong(1) != 0) return false;
        }
        for (String step : new String[]{"F02_SETTLEMENT_RECOVERY_AUDIT_V1", "CP12_CRITICAL_CANONICAL_REASON_V1",
                "R815_CRITICAL_SCHEMA", "R906_CRITICAL_SCHEMA", "R925_CRITICAL_SCHEMA", "R926_EVENT_LEDGER_SCHEMA",
                "R35_SCHEMA", "R36_SCHEMA", "R811_CRITICAL_SCHEMA", "V51_RUNTIME_SCHEMA", "B03_RUNTIME_SCHEMA",
                "R26_FEEDBACK_SCHEMA"}) if (!stepComplete(db, contract, step)) return false;
        return true;
    }

    public static void verifyAndStamp(SQLiteDatabase db, Contract contract) {
        ensureInfrastructure(db);
        verifyObjects(db, contract);
        String fingerprint = fingerprint(db, contract);
        long now = System.currentTimeMillis();
        db.execSQL("INSERT OR REPLACE INTO " + TABLE_DOMAIN
                        + "(domain,revision,contract_hash,fingerprint,state,cursor,started_at,updated_at,last_error)"
                        + " VALUES(?,?,?,?,?,?,?,?,?)",
                new Object[] {contract.domain, Integer.valueOf(contract.revision), contract.contractHash,
                        fingerprint, "READY", "COMPLETE", Long.valueOf(now), Long.valueOf(now), ""});
    }

    static boolean hasResearchProgressStamp(SQLiteDatabase db, Contract contract, String cursor) {
        try (Cursor c = db.rawQuery("SELECT 1 FROM " + TABLE_DOMAIN
                + " WHERE domain=? AND revision=? AND contract_hash=? AND state='INITIALIZING' AND cursor=?",
                new String[]{contract.domain, String.valueOf(contract.revision), contract.contractHash, cursor})) {
            return c.moveToFirst();
        }
    }

    public static void markState(SQLiteDatabase db, Contract contract, String state, String cursor, String error) {
        ensureInfrastructure(db);
        long now = System.currentTimeMillis();
        db.execSQL("INSERT OR REPLACE INTO " + TABLE_DOMAIN
                        + "(domain,revision,contract_hash,fingerprint,state,cursor,started_at,updated_at,last_error)"
                        + " VALUES(?,?,?,?,?,?,?,?,?)",
                new Object[] {contract.domain, Integer.valueOf(contract.revision), contract.contractHash,
                        safeFingerprint(db, contract), safe(state), safe(cursor), Long.valueOf(now), Long.valueOf(now), bounded(error, 900)});
    }

    /**
     * Detects same-revision contract drift (missing/corrupted schema objects, stale fingerprint,
     * or a contract-hash change that was deployed without bumping user_version) and re-arms
     * previously completed idempotent steps.  This is intentionally domain-scoped: repairing a
     * Critical object never causes Research/Legacy DDL to run on the startup path.
     *
     * <p>Returns {@code true} only when a repair was armed.  New installs and normal revision
     * upgrades are left alone because their journal rows are already absent/incomplete.</p>
     */
    public static boolean prepareRepairIfDrift(SQLiteDatabase db, Contract contract) {
        if (db == null || contract == null) return false;
        ensureInfrastructure(db);
        Cursor c = null;
        try {
            c = db.rawQuery("SELECT revision,contract_hash,fingerprint,state FROM " + TABLE_DOMAIN
                    + " WHERE domain=?", new String[] {contract.domain});
            if (!c.moveToFirst()) return false;
            int storedRevision = c.getInt(0);
            String storedContractHash = safe(c.getString(1));
            String storedFingerprint = safe(c.getString(2));
            String storedState = safe(c.getString(3));
            if (storedRevision != contract.revision) return false;
            // Only stable READY or terminal FAILED boundaries can arm repair below.
            // Intermediate migration states cannot qualify, even when their partial DDL drifts.
            if (!"READY".equals(storedState) && !"FAILED".equals(storedState)) return false;

            String currentFingerprint = safeFingerprint(db, contract);
            boolean contractChanged = !contract.contractHash.equals(storedContractHash);
            boolean fingerprintChanged = !currentFingerprint.equals(storedFingerprint);
            boolean objectsMissing = !allObjectsPresent(db, contract);
            if (fingerprintChanged && !contractChanged && !objectsMissing && "READY".equals(storedState)
                    && (recoverResearchSealR24(db,contract)||recoverMeterSeal(db,contract))) return false;
            boolean invalid = contractChanged || fingerprintChanged || objectsMissing;
            boolean readyButInvalid = "READY".equals(storedState) && invalid;
            // Missing objects and fingerprint changes are normal while a bounded migration is
            // between steps. Re-arming COMPLETED rows here made a fresh database repeat its first
            // step forever. A FAILED verification with every journaled step complete is the other
            // stable boundary where replay is required; a FAILED individual step resumes itself.
            int journalRows = scalarInt(db, "SELECT COUNT(*) FROM " + TABLE_JOURNAL
                            + " WHERE domain=? AND revision=?",
                    new String[] {contract.domain, String.valueOf(contract.revision)}, 0);
            int incompleteRows = scalarInt(db, "SELECT COUNT(*) FROM " + TABLE_JOURNAL
                            + " WHERE domain=? AND revision=? AND status<>'COMPLETED'",
                    new String[] {contract.domain, String.valueOf(contract.revision)}, 0);
            boolean failedVerification = "FAILED".equals(storedState)
                    && journalRows > 0 && incompleteRows == 0 && invalid;
            boolean requiresRepair = readyButInvalid || failedVerification;
            if (!requiresRepair) return false;

            long now = System.currentTimeMillis();
            boolean ownTx = !db.inTransaction();
            if (ownTx) db.beginTransaction();
            try {
                db.execSQL("UPDATE " + TABLE_JOURNAL
                                + " SET status='REPAIR_REQUIRED',cursor='REPAIR',completed_at=0,error_code=?"
                                + " WHERE domain=? AND revision=? AND status='COMPLETED'",
                        new Object[] {"R926_CONTRACT_DRIFT", contract.domain, Integer.valueOf(contract.revision)});
                db.execSQL("INSERT OR REPLACE INTO " + TABLE_DOMAIN
                                + "(domain,revision,contract_hash,fingerprint,state,cursor,started_at,updated_at,last_error)"
                                + " VALUES(?,?,?,?,?,?,?,?,?)",
                        new Object[] {contract.domain, Integer.valueOf(contract.revision), contract.contractHash,
                                currentFingerprint, "REPAIR_REQUIRED", "REPLAY_IDEMPOTENT_STEPS",
                                Long.valueOf(now), Long.valueOf(now),
                                bounded("R926_CONTRACT_DRIFT|contractChanged=" + contractChanged
                                        + "|fingerprintChanged=" + fingerprintChanged
                                        + "|objectsMissing=" + objectsMissing, 900)});
                if (ownTx) db.setTransactionSuccessful();
            } finally {
                if (ownTx && db.inTransaction()) db.endTransaction();
            }
            return true;
        } finally { if (c != null) c.close(); }
    }

    public static boolean stepComplete(SQLiteDatabase db, Contract contract, String stepId) {
        ensureInfrastructure(db);
        Cursor c = null;
        try {
            c = db.rawQuery("SELECT status FROM " + TABLE_JOURNAL
                            + " WHERE domain=? AND revision=? AND step_id=?",
                    new String[] {contract.domain, String.valueOf(contract.revision), safe(stepId)});
            return c.moveToFirst() && "COMPLETED".equals(c.getString(0));
        } finally { if (c != null) c.close(); }
    }

    /**
     * R31Q: runs an idempotent ensure-style step WITHOUT one wrapping transaction. Every DDL statement
     * commits on its own, so a process killed part-way (vivo cleaner, overlay install) keeps the work it
     * finished instead of rolling hours of ALTER/INDEX work back and restarting from zero next launch.
     * Only for steps whose body is safe to re-run (CREATE IF NOT EXISTS / add-column-if-missing).
     */
    public static void runStepAutocommitR31(SQLiteDatabase db, Contract contract, String stepId, Step step) throws Exception {
        AUTOCOMMIT_STEP_R31Q.set(Boolean.TRUE);
        try { runStep(db, contract, stepId, step); }
        finally { AUTOCOMMIT_STEP_R31Q.remove(); }
    }
    private static final ThreadLocal<Boolean> AUTOCOMMIT_STEP_R31Q = new ThreadLocal<>();

    /** Targeted re-arm: unrelated completed units and every business row survive. */
    static void invalidateStepR31(SQLiteDatabase db,Contract contract,String step,String reason) {
        db.execSQL("UPDATE "+TABLE_JOURNAL+" SET status='REPAIR_REQUIRED',cursor='POSTCONDITION_DRIFT',completed_at=0,error_code=? WHERE domain=? AND revision=? AND step_id=?",
                new Object[]{bounded(reason,1800),contract.domain,contract.revision,step});
    }

    public static void runStep(SQLiteDatabase db, Contract contract, String stepId, Step step) throws Exception {
        if (stepComplete(db, contract, stepId)) return;
        recordStepStart(db, contract, stepId, false);
        finishStartedStep(db, contract, stepId, step, 0);
    }

    private static final String PREPARED_R906 = "R335_R906_INPUT_RECORDED";

    // R906 records its actual starting catalog in a separate callback. Publication still checks
    // both complete staged manifests under the writer and commits the target plus the final
    // catalog seal in the original transaction. A killed process can reopen the prepared step.
    static int preparedResearchAttempt(SQLiteDatabase db, Contract contract, String stepId) {
        try (Cursor c = db.rawQuery("SELECT attempt FROM " + TABLE_JOURNAL
                + " WHERE domain=? AND revision=? AND step_id=? AND status='RUNNING' AND cursor=?"
                + " AND length(before_hash)=64 AND before_hash NOT GLOB '*[^0-9a-f]*'",
                new String[]{contract.domain, String.valueOf(contract.revision), stepId, PREPARED_R906})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    static void prepareResearchStep(SQLiteDatabase db, Contract contract, String stepId) {
        db.beginTransaction();
        try {
            if (!stepComplete(db, contract, stepId) && preparedResearchAttempt(db, contract, stepId) == 0)
                recordStepStart(db, contract, stepId, true);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    private static void recordStepStart(SQLiteDatabase db, Contract contract, String stepId, boolean prepared) {
        ensureInfrastructure(db);
        final long now = System.currentTimeMillis();
        int attempt = scalarInt(db, "SELECT COALESCE(MAX(attempt),0)+1 FROM " + TABLE_JOURNAL
                        + " WHERE domain=? AND revision=? AND step_id=?",
                new String[] {contract.domain, String.valueOf(contract.revision), safe(stepId)}, 1);
        String before = prepared ? fingerprint(db, contract) : safeFingerprint(db, contract);
        db.execSQL("INSERT OR REPLACE INTO " + TABLE_JOURNAL
                        + "(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                        + " VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                new Object[] {contract.domain, Integer.valueOf(contract.revision), safe(stepId), "RUNNING",
                        Integer.valueOf(attempt), prepared ? PREPARED_R906 : "START", before, "", Long.valueOf(now), Long.valueOf(0L), ""});
    }

    static void finishStartedStep(SQLiteDatabase db, Contract contract, String stepId, Step step,
                                  int preparedAttempt) throws Exception {
        boolean ownTx = !db.inTransaction() && AUTOCOMMIT_STEP_R31Q.get() == null;
        try {
            if (ownTx) db.beginTransaction();
            // An earlier process may already have finished or retired this exact attempt.
            if (preparedAttempt != 0 && preparedResearchAttempt(db, contract, stepId) != preparedAttempt) return;
            cutPointR31(contract.domain, stepId, "STEP_STARTED");
            step.run(db);
            cutPointR31(contract.domain, stepId, "STEP_BODY_DONE");
            String after = preparedAttempt != 0 ? fingerprint(db, contract) : safeFingerprint(db, contract);
            db.execSQL("UPDATE " + TABLE_JOURNAL
                            + " SET status='COMPLETED',cursor='DONE',after_hash=?,completed_at=?,error_code=''"
                            + " WHERE domain=? AND revision=? AND step_id=?",
                    new Object[] {after, Long.valueOf(System.currentTimeMillis()), contract.domain,
                            Integer.valueOf(contract.revision), safe(stepId)});
            if(FeedbackCursorR24.INDEX_STEP.equals(stepId))recoverFeedbackSealR24(db,contract);
            if(FeatureProofR24.LIFETIME_STEP.equals(stepId))recoverLifetimeSealR24(db,contract);
            if(WindowClockR24.STEP.equals(stepId))recoverWindowSealR24(db,contract);
            if(TaskBirthR24.STEP.equals(stepId))recoverBirthSealR24(db,contract);
            if (ownTx) db.setTransactionSuccessful();
        } catch (Throwable failure) {
            if (ownTx && db.inTransaction()) {
                try { db.endTransaction(); } catch (Throwable ignored) {}
                ownTx = false;
            }
            db.execSQL("UPDATE " + TABLE_JOURNAL
                            + " SET status=?,cursor='RETRY',completed_at=?,error_code=?"
                            + " WHERE domain=? AND revision=? AND step_id=? AND (?=0 OR (attempt=? AND status='RUNNING' AND cursor=?))",
                    new Object[] {failure instanceof LegacyDdlR31.Pending ? "PENDING" : "FAILED", Long.valueOf(System.currentTimeMillis()), error(failure), contract.domain,
                            Integer.valueOf(contract.revision), safe(stepId), preparedAttempt, preparedAttempt, PREPARED_R906});
            if (failure instanceof Exception) throw (Exception) failure;
            throw new IllegalStateException("R926_MIGRATION_STEP_FAILED:" + stepId, failure);
        } finally {
            if (ownTx && db.inTransaction()) db.endTransaction();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // R31-B12-C01: overlay-install upgrade journal.
    //
    // PREPARE -> VERIFY_SOURCE -> TRANSFORM -> VERIFY_TARGET -> PUBLISH -> CLEANUP. Every phase is one
    // short durable commit of its work plus its journal row and completion hash, preceded by a durable
    // STARTED row, so a process killed at any point re-enters at the first phase that has not committed:
    // a COMPLETED phase is never run again (its attempt never grows) and a STARTED one is re-executed
    // from its committed predecessor. Rows live in the existing R926 domain/journal tables (domain
    // R31_UPGRADE:<id>), so the journal adds no schema object of its own.
    //
    // Protected roots (draws, models, certificates, frozen predictions) are hashed over the columns
    // they had before the upgrade, inside the TRANSFORM write transaction, before and after the
    // transform body: a transform that changes one original value is rolled back before it commits.
    // Added columns keep old-value semantics (NULL/unknown or their declared default); the journal
    // never back-fills a historical value. The journal never deletes, renames or rebuilds a source
    // table and never changes PRAGMA user_version, so an older reader keeps reading the original
    // objects; CLEANUP runs only after PUBLISH and only the spec's declared, non-destructive step.
    // Low disk blocks before TRANSFORM (no new additions) and deletes nothing.
    // ---------------------------------------------------------------------------------------------
    public enum UpgradePhaseR31 { PREPARE, VERIFY_SOURCE, TRANSFORM, VERIFY_TARGET, PUBLISH, CLEANUP }
    public static final String UPGRADE_PREFIX_R31 = "R31_UPGRADE:";
    public static final String[] PROTECTED_ROOTS_R31 = {"draws", "r27_policy", "r27_live_shadow", "r27_live_frozen",
            "r27_atomnet_state", "r27_certificate"};
    public static final long UPGRADE_MIN_FREE_BYTES_R31 = 64L * 1024L * 1024L;

    /** One durable write transaction (production: the sole MIGRATION writer). */
    public interface WriterR31 { void write(String label, Step body) throws Exception; }
    /** Test seam: called at every durable boundary; production installs none. */
    public interface CutPointR31 { void reached(String domain, String step, String point); }
    private static volatile CutPointR31 cutPointsR31;
    public static void installCutPointsR31(CutPointR31 hook) { cutPointsR31 = hook; }
    static void cutPointR31(String domain, String step, String point) {
        CutPointR31 hook = cutPointsR31; if (hook != null) hook.reached(domain, safe(step), point);
    }
    /** Free bytes next to the database file; the default reads the filesystem. */
    public interface DiskProbeR31 { long usableBytes(SQLiteDatabase db); }
    public static final DiskProbeR31 FILESYSTEM_DISK_R31 = db -> {
        String path = db.getPath();
        if (path == null || path.length() == 0 || path.startsWith(":memory:")) return Long.MAX_VALUE;
        java.io.File dir = new java.io.File(path).getAbsoluteFile().getParentFile();
        // Same API as StorageHealthR811 (minSdk 21). HOST runs pass their own probe (no android.os.StatFs there).
        return dir == null ? Long.MAX_VALUE : new android.os.StatFs(dir.getPath()).getAvailableBytes();
    };

    public static final class UpgradeSpecR31 {
        public final String id, contractHash; public final int revision; public final String[] roots;
        public final long requiredFreeBytes; public final Step transform, cleanup; public final DiskProbeR31 disk;
        public UpgradeSpecR31(String id, int revision, String contractHash, String[] roots, long requiredFreeBytes,
                              DiskProbeR31 disk, Step transform, Step cleanup) {
            if (safe(id).isEmpty() || transform == null) throw new IllegalArgumentException("R31_UPGRADE_SPEC_INCOMPLETE");
            this.id = safe(id); this.revision = revision; this.contractHash = safe(contractHash);
            this.roots = roots == null ? new String[0] : roots.clone(); this.requiredFreeBytes = Math.max(0, requiredFreeBytes);
            this.disk = disk == null ? FILESYSTEM_DISK_R31 : disk; this.transform = transform; this.cleanup = cleanup;
        }
        /** The journal key changes whenever the upgrade contract changes, so a new contract is a new upgrade. */
        public String domain() { return UPGRADE_PREFIX_R31 + id + ":" + V51ChecksumEngine.sha256(id + '|' + revision + '|' + contractHash + '|' + join(Arrays.asList(roots))).substring(0, 16); }
    }

    public static final class UpgradeOutcomeR31 {
        public final String state, domain; public final java.util.Map<String, String> phaseHashes; public final java.util.Map<String, Integer> attempts;
        public final String forwardCompatibility;
        UpgradeOutcomeR31(String state, String domain, java.util.Map<String, String> hashes, java.util.Map<String, Integer> attempts, String forward) {
            this.state = state; this.domain = domain; this.phaseHashes = Collections.unmodifiableMap(hashes); this.attempts = Collections.unmodifiableMap(attempts); this.forwardCompatibility = forward;
        }
    }

    /** Phase status/attempt/hash as committed; absent phases are not in the maps. */
    public static UpgradeOutcomeR31 upgradeStateR31(SQLiteDatabase db, UpgradeSpecR31 spec) {
        java.util.Map<String, String> hashes = new java.util.LinkedHashMap<>(); java.util.Map<String, Integer> attempts = new java.util.LinkedHashMap<>();
        String domain = spec.domain(), state = "NOT_STARTED";
        if (!schemaObjectExists(db, TABLE_JOURNAL)) return new UpgradeOutcomeR31(state, domain, hashes, attempts, forwardCompatibilityR31(false));
        boolean cleaned = false;
        try (Cursor c = db.rawQuery("SELECT step_id,status,attempt,after_hash FROM " + TABLE_JOURNAL + " WHERE domain=? AND revision=?",
                new String[] {domain, String.valueOf(spec.revision)})) {
            while (c.moveToNext()) {
                String phase = c.getString(0); attempts.put(phase, c.getInt(2));
                if ("COMPLETED".equals(c.getString(1))) { hashes.put(phase, c.getString(3)); if (UpgradePhaseR31.CLEANUP.name().equals(phase)) cleaned = true; }
            }
        }
        try (Cursor c = db.rawQuery("SELECT state FROM " + TABLE_DOMAIN + " WHERE domain=?", new String[] {domain})) { if (c.moveToFirst()) state = c.getString(0); }
        return new UpgradeOutcomeR31(state, domain, hashes, attempts, forwardCompatibilityR31(cleaned));
    }
    /** What an older APK can rely on. Measured on a device only; the host never claims an old-APK read. */
    private static String forwardCompatibilityR31(boolean cleaned) {
        return (cleaned ? "PUBLISHED" : "IN_PROGRESS") + "|ADDITIVE_ONLY|SOURCE_OBJECTS_RETAINED|USER_VERSION_UNCHANGED|OLD_APK_READ=NOT_RUN_HOST|RECOVERY=ROLL_FORWARD";
    }

    /**
     * Runs or resumes the upgrade. Call from a background thread with no open transaction; each phase
     * takes the writer for one short commit. Returns COMPLETE (also on a re-entry after completion) or
     * BLOCKED_LOW_DISK; throws when a phase fails, with the failure journaled and nothing published.
     */
    public static UpgradeOutcomeR31 runUpgradeR31(SQLiteDatabase reader, WriterR31 writer, UpgradeSpecR31 spec) throws Exception {
        if (android.os.Looper.myLooper() != null && android.os.Looper.myLooper() == android.os.Looper.getMainLooper())
            throw new IllegalStateException("R31_UPGRADE_ON_MAIN_THREAD");
        if (reader != null && reader.inTransaction()) throw new IllegalStateException("R31_UPGRADE_INSIDE_TRANSACTION");
        final String domain = spec.domain();
        final java.util.Map<String, String> done = new java.util.LinkedHashMap<>();
        writer.write("R31_UPGRADE_INFRA", db -> { ensureInfrastructure(db); done.putAll(completedPhasesR31(db, domain, spec.revision)); });
        if (done.containsKey(UpgradePhaseR31.CLEANUP.name())) {
            // The schema owner is still re-entered on every start (its steps are idempotent and their own
            // journal skips completed DDL); only the upgrade's verification phases are not repeated.
            writer.write(spec.id, spec.transform); // same operation label as before the journal
            return new UpgradeOutcomeR31("COMPLETE", domain, done, Collections.<String, Integer>emptyMap(), forwardCompatibilityR31(true));
        }
        final String[] sourceColumns = new String[1];
        for (final UpgradePhaseR31 phase : UpgradePhaseR31.values()) {
            if (done.containsKey(phase.name())) { if (phase == UpgradePhaseR31.VERIFY_SOURCE) sourceColumns[0] = cursorR31(writer, domain, spec.revision, phase); continue; }
            writer.write("R31_UPGRADE_" + phase + "_START", db -> {
                // Plain INSERT OR IGNORE + UPDATE: minSdk 21 SQLite has no UPSERT.
                Long now = Long.valueOf(System.currentTimeMillis());
                db.execSQL("INSERT OR IGNORE INTO " + TABLE_JOURNAL + "(domain,revision,step_id,status,attempt,cursor,before_hash,after_hash,started_at,completed_at,error_code)"
                        + " VALUES(?,?,?,'NEW',0,'START','','',?,0,'')", new Object[] {domain, Integer.valueOf(spec.revision), phase.name(), now});
                db.execSQL("UPDATE " + TABLE_JOURNAL + " SET status='STARTED',attempt=attempt+1,cursor='START',started_at=?,error_code='' WHERE domain=? AND revision=? AND step_id=? AND status<>'COMPLETED'",
                        new Object[] {now, domain, Integer.valueOf(spec.revision), phase.name()});
                if (phase == UpgradePhaseR31.PREPARE) markUpgradeR31(db, spec, "MIGRATING", "PREPARE", "");
            });
            cutPointR31(domain, phase.name(), "PHASE_STARTED_COMMITTED");
            final String[] result = new String[2];
            try {
                writer.write(phase == UpgradePhaseR31.TRANSFORM ? spec.id : "R31_UPGRADE_" + phase, db -> {
                    cutPointR31(domain, phase.name(), "PHASE_TX_OPEN");
                    String before = previousPhaseHashR31(db, domain, spec.revision, phase);
                    switch (phase) {
                        case PREPARE: {
                            long free = spec.disk.usableBytes(db);
                            if (free < spec.requiredFreeBytes) { result[0] = "BLOCKED_LOW_DISK"; markUpgradeR31(db, spec, "BLOCKED_LOW_DISK", "PREPARE", "free=" + free + "<" + spec.requiredFreeBytes); break; }
                            result[1] = "free=" + free;
                            result[0] = V51ChecksumEngine.sha256("PREPARE|" + scalarInt(db, "PRAGMA user_version", null, -1) + '|' + spec.contractHash + '|' + domain);
                            break;
                        }
                        case VERIFY_SOURCE: {
                            String columns = rootColumnsR31(db, spec.roots); result[1] = columns;
                            result[0] = rootsHashR31(tableHashesR31(db, columns)); break;
                        }
                        case TRANSFORM: {
                            String columns = sourceColumns[0];
                            java.util.Map<String, String> sourceTables = tableHashesR31(db, columns);
                            String source = rootsHashR31(sourceTables);
                            String recorded = phaseHashR31(db, domain, spec.revision, UpgradePhaseR31.VERIFY_SOURCE);
                            if (!source.equals(recorded)) result[1] = "SOURCE_CHANGED_BETWEEN_PHASES_REBASED";
                            spec.transform.run(db);
                            cutPointR31(domain, phase.name(), "TRANSFORM_BODY_DONE");
                            java.util.Map<String, String> afterTables = tableHashesR31(db, columns);
                            String after = rootsHashR31(afterTables);
                            if (!after.equals(source)) throw new IllegalStateException("R31_UPGRADE_ROOT_CHANGED:" + changedRootsR31(sourceTables, afterTables));
                            result[0] = after; break;
                        }
                        case VERIFY_TARGET: {
                            String target = rootsHashR31(tableHashesR31(db, sourceColumns[0]));
                            String transformed = phaseHashR31(db, domain, spec.revision, UpgradePhaseR31.TRANSFORM);
                            result[1] = target.equals(transformed) ? "ROOTS_EQUAL_TRANSFORM" : "ROOTS_ADVANCED_BY_LIVE_WRITERS_AFTER_TRANSFORM";
                            result[0] = V51ChecksumEngine.sha256("VERIFY_TARGET|" + transformed + '|' + objectCensusR31(db, spec.roots));
                            break;
                        }
                        case PUBLISH: {
                            markUpgradeR31(db, spec, "PUBLISHED", "PUBLISH", "");
                            result[0] = V51ChecksumEngine.sha256("PUBLISH|" + before); break;
                        }
                        case CLEANUP: {
                            if (spec.cleanup != null) spec.cleanup.run(db);
                            markUpgradeR31(db, spec, "READY", "COMPLETE", "");
                            result[0] = V51ChecksumEngine.sha256("CLEANUP|" + before); break;
                        }
                    }
                    if (!"BLOCKED_LOW_DISK".equals(result[0])) {
                        db.execSQL("UPDATE " + TABLE_JOURNAL + " SET status='COMPLETED',cursor=?,before_hash=?,after_hash=?,completed_at=?,error_code=''"
                                        + " WHERE domain=? AND revision=? AND step_id=?",
                                new Object[] {safe(result[1]), before, result[0], Long.valueOf(System.currentTimeMillis()), domain, Integer.valueOf(spec.revision), phase.name()});
                    }
                    cutPointR31(domain, phase.name(), "PHASE_BEFORE_COMMIT");
                });
            } catch (Exception failure) {
                writer.write("R31_UPGRADE_" + phase + "_FAILED", db -> {
                    db.execSQL("UPDATE " + TABLE_JOURNAL + " SET status='FAILED',cursor='RETRY',completed_at=?,error_code=? WHERE domain=? AND revision=? AND step_id=?",
                            new Object[] {Long.valueOf(System.currentTimeMillis()), error(failure), domain, Integer.valueOf(spec.revision), phase.name()});
                    markUpgradeR31(db, spec, "FAILED", phase.name(), error(failure));
                });
                throw failure;
            }
            if ("BLOCKED_LOW_DISK".equals(result[0])) {
                java.util.Map<String, String> partial = new java.util.LinkedHashMap<>(done);
                return new UpgradeOutcomeR31("BLOCKED_LOW_DISK", domain, partial, attemptsR31(writer, domain, spec.revision), forwardCompatibilityR31(false));
            }
            cutPointR31(domain, phase.name(), "PHASE_COMMITTED");
            done.put(phase.name(), result[0]);
            if (phase == UpgradePhaseR31.VERIFY_SOURCE) sourceColumns[0] = result[1];
        }
        return new UpgradeOutcomeR31("COMPLETE", domain, done, attemptsR31(writer, domain, spec.revision), forwardCompatibilityR31(true));
    }

    private static void markUpgradeR31(SQLiteDatabase db, UpgradeSpecR31 spec, String state, String cursor, String error) {
        Long now = Long.valueOf(System.currentTimeMillis());
        db.execSQL("INSERT OR IGNORE INTO " + TABLE_DOMAIN + "(domain,revision,contract_hash,fingerprint,state,cursor,started_at,updated_at,last_error) VALUES(?,?,?,?,?,?,?,?,?)",
                new Object[] {spec.domain(), Integer.valueOf(spec.revision), V51ChecksumEngine.sha256(spec.contractHash + '|' + spec.id), spec.id, safe(state), safe(cursor), now, now, bounded(error, 900)});
        db.execSQL("UPDATE " + TABLE_DOMAIN + " SET state=?,cursor=?,updated_at=?,last_error=? WHERE domain=?",
                new Object[] {safe(state), safe(cursor), now, bounded(error, 900), spec.domain()});
    }
    private static java.util.Map<String, String> completedPhasesR31(SQLiteDatabase db, String domain, int revision) {
        java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
        try (Cursor c = db.rawQuery("SELECT step_id,after_hash FROM " + TABLE_JOURNAL + " WHERE domain=? AND revision=? AND status='COMPLETED'",
                new String[] {domain, String.valueOf(revision)})) { while (c.moveToNext()) out.put(c.getString(0), c.getString(1)); }
        java.util.Map<String, String> ordered = new java.util.LinkedHashMap<>();
        for (UpgradePhaseR31 p : UpgradePhaseR31.values()) { if (!out.containsKey(p.name())) break; ordered.put(p.name(), out.get(p.name())); }
        return ordered;
    }
    private static String previousPhaseHashR31(SQLiteDatabase db, String domain, int revision, UpgradePhaseR31 phase) {
        if (phase.ordinal() == 0) return "";
        return phaseHashR31(db, domain, revision, UpgradePhaseR31.values()[phase.ordinal() - 1]);
    }
    private static String phaseHashR31(SQLiteDatabase db, String domain, int revision, UpgradePhaseR31 phase) {
        try (Cursor c = db.rawQuery("SELECT after_hash FROM " + TABLE_JOURNAL + " WHERE domain=? AND revision=? AND step_id=? AND status='COMPLETED'",
                new String[] {domain, String.valueOf(revision), phase.name()})) { return c.moveToFirst() ? safe(c.getString(0)) : ""; }
    }
    private static String cursorR31(WriterR31 writer, final String domain, final int revision, final UpgradePhaseR31 phase) throws Exception {
        final String[] out = {""};
        writer.write("R31_UPGRADE_READ_CURSOR", db -> { try (Cursor c = db.rawQuery("SELECT cursor FROM " + TABLE_JOURNAL + " WHERE domain=? AND revision=? AND step_id=?",
                new String[] {domain, String.valueOf(revision), phase.name()})) { if (c.moveToFirst()) out[0] = safe(c.getString(0)); } });
        return out[0];
    }
    private static java.util.Map<String, Integer> attemptsR31(WriterR31 writer, final String domain, final int revision) throws Exception {
        final java.util.Map<String, Integer> out = new java.util.LinkedHashMap<>();
        writer.write("R31_UPGRADE_READ_ATTEMPTS", db -> { try (Cursor c = db.rawQuery("SELECT step_id,attempt FROM " + TABLE_JOURNAL + " WHERE domain=? AND revision=?",
                new String[] {domain, String.valueOf(revision)})) { while (c.moveToNext()) out.put(c.getString(0), c.getInt(1)); } });
        return out;
    }
    /** "table:col1,col2;table2:..." for the roots that exist now (absent roots hash as absent). */
    static String rootColumnsR31(SQLiteDatabase db, String[] roots) {
        StringBuilder b = new StringBuilder();
        for (String table : roots) {
            if (!isPlainIdentifierR31(table) || !schemaObjectExists(db, table)) continue;
            List<String> columns = new ArrayList<>();
            try (Cursor c = db.rawQuery("PRAGMA table_info(" + table + ")", null)) { while (c.moveToNext()) columns.add(c.getString(1)); }
            if (b.length() > 0) b.append(';');
            b.append(table).append(':').append(join(columns));
        }
        return b.toString();
    }
    private static boolean isPlainIdentifierR31(String name) {
        if (name == null || name.isEmpty()) return false;
        for (int i = 0; i < name.length(); i++) { char ch = name.charAt(i); if (!(ch == '_' || ch >= 'a' && ch <= 'z' || ch >= 'A' && ch <= 'Z' || ch >= '0' && ch <= '9')) return false; }
        return true;
    }
    public static String retentionOriginalRootR34(SQLiteDatabase db,String source) {
        return retentionOriginalR35(db,source).root;
    }

    /** The digest and the first-row observation must come from the same cursor.
     * A second query after hashing could already see a different original. */
    public static final class RetentionOriginalR35 {
        public final String root;
        public final boolean present,hasRows;
        private RetentionOriginalR35(String root,boolean present,boolean hasRows){
            this.root=root;this.present=present;this.hasRows=hasRows;
        }
    }

    /** Called outside the writer for one declared protection unit. */
    public static RetentionOriginalR35 retentionOriginalR35(SQLiteDatabase db,String source) {
        if(!com.ethk3.novaonepro.strategyv2.ResearchRetentionR30.PROTECTED_TABLES.contains(source))
            throw new IllegalArgumentException("R34_UNDECLARED_PROTECTED_SOURCE");
        if(!schemaObjectExists(db,source))return new RetentionOriginalR35(V51ChecksumEngine.sha256("R34_ABSENT:"+source),false,false);
        java.util.TreeMap<Integer,String> keyColumns=new java.util.TreeMap<>();
        List<String> columns=new ArrayList<>();
        try(Cursor c=db.rawQuery("PRAGMA main.table_info("+source+")",null)){
            while(c.moveToNext()){
                String name=c.getString(1);
                if(!name.matches("[a-zA-Z_][a-zA-Z_0-9]*"))throw new IllegalStateException("R34_INVALID_ROOT_COLUMN");
                columns.add(name);
                int ordinal=c.getInt(5);
                if(ordinal>0)keyColumns.put(ordinal,name);
            }
        }
        boolean withoutRowId;
        try(Cursor c=db.rawQuery("SELECT sql FROM main.sqlite_master WHERE name=? AND type='table'",new String[]{source})){
            if(!c.moveToFirst())throw new IllegalStateException("R34_ROOT_SOURCE_CHANGED");
            withoutRowId=c.getString(0).toUpperCase(java.util.Locale.ROOT).contains("WITHOUT ROWID");
        }
        String order="rowid";
        if(withoutRowId){
            if(keyColumns.isEmpty())throw new IllegalStateException("R34_ROOT_PRIMARY_KEY_REQUIRED");
            order=String.join(",",keyColumns.values());
        }else columns.add(0,"rowid");
        try{
            java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
            digest.update(("R34_PROTECTED_ROWS_V1|"+source+"|"+String.join(",",columns)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            java.nio.ByteBuffer length=java.nio.ByteBuffer.allocate(Long.SIZE / Byte.SIZE);
            boolean hasRows=false;
            try(Cursor c=db.rawQuery("SELECT "+String.join(",",columns)+" FROM main."+source+" ORDER BY "+order,null)){
                while(c.moveToNext()){
                    hasRows=true;
                    for(int i=0;i<columns.size();i++){
                        int type=c.getType(i);
                        digest.update((byte)type);
                        length.clear();
                        switch(type){
                            case Cursor.FIELD_TYPE_INTEGER:
                                digest.update(length.putLong(c.getLong(i)).array());
                                break;
                            case Cursor.FIELD_TYPE_FLOAT:
                                digest.update(length.putLong(Double.doubleToRawLongBits(c.getDouble(i))).array());
                                break;
                            case Cursor.FIELD_TYPE_STRING:
                            case Cursor.FIELD_TYPE_BLOB:
                                byte[] value=type==Cursor.FIELD_TYPE_BLOB?c.getBlob(i):c.getString(i).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                                digest.update(length.putLong(value.length).array());
                                digest.update(value);
                                break;
                            default:
                                if(type!=Cursor.FIELD_TYPE_NULL)throw new IllegalStateException("R34_UNKNOWN_ROOT_STORAGE_TYPE");
                        }
                    }
                }
            }
            StringBuilder hex=new StringBuilder(64);
            for(byte value:digest.digest())hex.append(Character.forDigit((value>>>4)&15,16)).append(Character.forDigit(value&15,16));
            return new RetentionOriginalR35(hex.toString(),true,hasRows);
        }catch(java.security.NoSuchAlgorithmException unavailable){throw new IllegalStateException(unavailable);}
    }
    /** Hash of every original row value of every root, read in bounded rowid pages. */
    static java.util.Map<String, String> tableHashesR31(SQLiteDatabase db, String columns) {
        java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
        for (String entry : safe(columns).isEmpty() ? new String[0] : columns.split(";")) out.put(entry.substring(0, entry.indexOf(':')), tableHashR31(db, entry));
        return out;
    }
    static String rootsHashR31(java.util.Map<String, String> tables) {
        StringBuilder all = new StringBuilder("R31_ROOTS_V1");
        for (java.util.Map.Entry<String, String> e : tables.entrySet()) all.append('|').append(e.getKey()).append('=').append(e.getValue());
        return V51ChecksumEngine.sha256(all.toString());
    }
    private static String tableHashR31(SQLiteDatabase db, String entry) {
        String table = entry.substring(0, entry.indexOf(':'));
        String[] names = entry.substring(entry.indexOf(':') + 1).split(",");
        for (String n : names) if (!isPlainIdentifierR31(n)) throw new IllegalStateException("R31_UPGRADE_ROOT_COLUMN_NAME:" + table);
        java.security.MessageDigest digest;
        try { digest = java.security.MessageDigest.getInstance("SHA-256"); } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
        if (!schemaObjectExists(db, table)) return "ABSENT";
        StringBuilder select = new StringBuilder("SELECT rowid");
        for (String n : names) select.append(',').append(n);
        select.append(" FROM ").append(table).append(" WHERE rowid>? ORDER BY rowid LIMIT 256");
        long last = Long.MIN_VALUE, rows = 0;
        while (true) {
            int page = 0;
            try (Cursor c = db.rawQuery(select.toString(), new String[] {String.valueOf(last)})) {
                while (c.moveToNext()) {
                    page++; rows++; last = c.getLong(0);
                    StringBuilder row = new StringBuilder().append(last);
                    for (int i = 1; i <= names.length; i++) {
                        int type = c.getType(i); row.append('|').append(type).append(':');
                        if (type == Cursor.FIELD_TYPE_BLOB) { digest.update(row.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)); row.setLength(0); byte[] blob = c.getBlob(i); digest.update(blob); row.append('#').append(blob.length); }
                        else if (type == Cursor.FIELD_TYPE_INTEGER) row.append(c.getLong(i));
                        else if (type == Cursor.FIELD_TYPE_FLOAT) row.append(Double.doubleToLongBits(c.getDouble(i)));
                        else if (type != Cursor.FIELD_TYPE_NULL) { String v = c.getString(i); row.append(v.length()).append('~').append(v); }
                    }
                    digest.update(row.append('\n').toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
            }
            if (page < 256) break;
        }
        byte[] out = digest.digest(); StringBuilder hex = new StringBuilder(rows + "/");
        for (byte x : out) hex.append(String.format(java.util.Locale.ROOT, "%02x", x & 0xff));
        return hex.toString();
    }
    private static String changedRootsR31(java.util.Map<String, String> before, java.util.Map<String, String> after) {
        List<String> changed = new ArrayList<>();
        for (java.util.Map.Entry<String, String> e : before.entrySet()) if (!e.getValue().equals(after.get(e.getKey()))) changed.add(e.getKey());
        return join(changed);
    }
    private static String objectCensusR31(SQLiteDatabase db, String[] roots) {
        StringBuilder b = new StringBuilder();
        for (String table : roots) b.append(table).append('=').append(schemaObjectExists(db, table) ? 1 : 0).append(';');
        return b.toString();
    }

    public static String fingerprint(SQLiteDatabase db, Contract contract) {
        if(db==null||contract==null)return "";
        return LegacyDdlR31.scopedFingerprint(db,contract.contractHash,()->fingerprint(db, contract, false));
    }

    private static String fingerprintWithoutResearchPinDrawTriggers(SQLiteDatabase db, Contract contract) {
        return fingerprint(db, contract, true);
    }

    private static String fingerprint(SQLiteDatabase db, Contract contract, boolean excludeResearchPinDrawTriggers) {
        return fingerprint(db, contract, excludeResearchPinDrawTriggers, null);
    }

    private static String fingerprint(SQLiteDatabase db, Contract contract, boolean excludeResearchPinDrawTriggers,
                                      Set<String> declaredDrawTriggerDelta) {
        return fingerprint(db,contract,excludeResearchPinDrawTriggers,declaredDrawTriggerDelta,null);
    }

    private static String fingerprint(SQLiteDatabase db, Contract contract, boolean excludeResearchPinDrawTriggers,
                                      Set<String> declaredDrawTriggerDelta,Set<String> declaredOwnerObjects) {
        if (db == null || contract == null) return "";
        Set<String> wanted = new HashSet<String>(Arrays.asList(contract.objects));
        ArrayList<SealRow> rows = new ArrayList<>();
        Cursor c=contractCatalogRows(db,wanted,false);
        try {
            while (c.moveToNext()) {
                String name = safe(c.getString(1));
                String table = safe(c.getString(2));
                if (!wanted.contains(name) && !wanted.contains(table)) continue;
                if (declaredOwnerObjects != null && declaredOwnerObjects.contains(name)) continue;
                if (excludeResearchPinDrawTriggers && "trigger".equals(safe(c.getString(0)))
                        && "draws".equals(table)
                        && (declaredDrawTriggerDelta != null ? declaredDrawTriggerDelta.contains(name)
                            : "r30r1_pin_draws_insert".equals(name) || "r30r1_pin_draws_update".equals(name))) continue;
                rows.add(new SealRow(safe(c.getString(0)),name,table,safe(c.getString(3))));
            }
        } finally { c.close(); }
        return sealCatalog(contract,rows);
    }

    /** The original order is String.compareTo on type|name|table|sql.
     * Keep SQL by reference. A quoted identifier may itself contain pipes,
     * so a proper prefix must be compared together with the suffix. */
    private static final class SealRow implements Comparable<SealRow> {
        final String prefix,sql;
        SealRow(String type,String name,String table,String sql){
            prefix=type+'|'+name+'|'+table+'|';
            this.sql=sql;
        }
        @Override public int compareTo(SealRow other){
            int order=prefix.compareTo(other.prefix);
            if(order==0)return sql.compareTo(other.sql);
            if(prefix.length()!=other.prefix.length() &&
                    (order<0?other.prefix.startsWith(prefix):prefix.startsWith(other.prefix)))
                return (prefix+sql).compareTo(other.prefix+other.sql);
            return order;
        }
    }

    private static String sealCatalog(Contract contract,List<SealRow> rows) {
        Collections.sort(rows);
        final java.security.MessageDigest digest;
        try { digest=java.security.MessageDigest.getInstance("SHA-256"); }
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        java.nio.charset.Charset utf8=java.nio.charset.StandardCharsets.UTF_8;
        // Keep the original UTF-16 lengths and UTF-8 bytes. Flush only
        // between records or after '|', never inside a surrogate pair.
        final int limit=8192;
        StringBuilder page=new StringBuilder(limit);
        page.append(contract.domain).append('|').append(contract.revision).append('|').append(contract.contractHash);
        for(SealRow row:rows){
            int size=row.prefix.length()+row.sql.length();
            if(page.length()+size+12>limit){
                digest.update(page.toString().getBytes(utf8));
                page.setLength(0);
            }
            page.append('\n').append(size).append(':').append(row.prefix);
            if(row.sql.length()>limit-page.length()){
                digest.update(page.toString().getBytes(utf8));
                page.setLength(0);
                digest.update(row.sql.getBytes(utf8));
            }else page.append(row.sql);
        }
        digest.update(page.toString().getBytes(utf8));
        return ReportArchiveCP4.hex(digest.digest());
    }

    private static String digestRows(Contract contract,List<String> rows) {
        Collections.sort(rows);
        StringBuilder b = new StringBuilder(contract.domain).append('|').append(contract.revision)
                .append('|').append(contract.contractHash);
        for (String row : rows) b.append('\n').append(row.length()).append(':').append(row);
        return V51ChecksumEngine.sha256(b.toString());
    }

    public static void verifyObjects(SQLiteDatabase db, Contract contract) {
        ArrayList<String> missing = new ArrayList<String>();
        Set<String> present = existingSchemaObjects(db, contract);
        for (String name : contract.objects)
            if (present == null ? !schemaObjectExists(db, name) : !present.contains(name)) missing.add(name);
        if (!missing.isEmpty()) throw new IllegalStateException("R926_" + contract.domain + "_OBJECTS_MISSING:" + join(missing));
    }

    private static boolean allObjectsPresent(SQLiteDatabase db, Contract contract) {
        if (db == null || contract == null) return false;
        Set<String> present = existingSchemaObjects(db, contract);
        for (String name : contract.objects)
            if (present == null ? !schemaObjectExists(db, name) : !present.contains(name)) return false;
        return true;
    }

    /** Fresh bounded membership query, never a cache. Keep the original per-name path for
     * unusual identifiers and oversized contracts so their SQLite equality semantics stay intact. */
    private static Set<String> existingSchemaObjects(SQLiteDatabase db, Contract contract) {
        if (contract.objects.length == 0) return Collections.emptySet();
        if (contract.objects.length > 499) return null;
        StringBuilder marks = new StringBuilder();
        for (String name : contract.objects) {
            if (name == null || name.length() == 0) return null;
            for (int i = 0; i < name.length(); i++) {
                char ch = name.charAt(i);
                if (!((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                        || (ch >= '0' && ch <= '9') || ch == '_')) return null;
            }
            if (marks.length() > 0) marks.append(',');
            marks.append('?');
        }
        Set<String> present = new HashSet<String>();
        try (Cursor c = db.rawQuery("SELECT name FROM sqlite_master WHERE name COLLATE BINARY IN ("
                + marks + ")", contract.objects)) {
            while (c.moveToNext()) present.add(c.getString(0));
        }
        return present;
    }

    private static boolean schemaObjectExists(SQLiteDatabase db, String name) {
        Cursor c = null;
        try {
            c = db.rawQuery("SELECT 1 FROM sqlite_master WHERE name=? LIMIT 1", new String[] {name});
            return c.moveToFirst();
        } finally { if (c != null) c.close(); }
    }

    private static int scalarInt(SQLiteDatabase db, String sql, String[] args, int fallback) {
        Cursor c = null;
        try { c = db.rawQuery(sql, args); return c.moveToFirst() ? c.getInt(0) : fallback; }
        catch (Throwable ignored) { return fallback; }
        finally { if (c != null) c.close(); }
    }
    private static String safeFingerprint(SQLiteDatabase db, Contract c) {
        try { return fingerprint(db, c); } catch (Throwable ignored) { return ""; }
    }
    private static String error(Throwable t) {
        if (t == null) return "UNKNOWN";
        StringBuilder chain = new StringBuilder();
        for (int depth = 0; t != null && depth < 5; depth++, t = t.getCause()) {
            if (depth != 0) chain.append(" <- ");
            chain.append(t.getClass().getSimpleName()).append(':').append(bounded(t.getMessage(), 135));
        }
        return bounded(chain.toString(), 900);
    }
    private static String join(List<String> xs) {
        StringBuilder b = new StringBuilder(); for (String x : xs) { if (b.length() > 0) b.append(','); b.append(x); } return b.toString();
    }
    private static String bounded(String s, int max) { String x=safe(s); return x.length()<=max?x:x.substring(0,max); }
    private static String safe(String s) { return s == null ? "" : s.trim(); }

public static boolean matchesSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, SQLiteDatabase db, Contract contract) {
        if (db == null || contract == null) return false;
        Cursor c = null;
        try {
            c = report.select("SELECT revision,contract_hash,fingerprint,state FROM " + TABLE_DOMAIN
                    + " WHERE domain=?", new String[] {contract.domain});
            if (!c.moveToFirst()) return false;
            if (c.getInt(0) != contract.revision) return false;
            if (!contract.contractHash.equals(c.getString(1))) return false;
            if (!"READY".equals(c.getString(3))) return false;
            return fingerprintSnapshotCP4(report, db, contract).equals(c.getString(2));
        } catch (RuntimeException unavailable) {throw new com.ethk3.novaonepro.ReportReadContextCP4.ReportReadFailureCP4("REPORT_QUERY_OR_FORMAT_FAILED",unavailable);}
        finally { if (c != null) c.close(); }
    }

public static String fingerprintSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, SQLiteDatabase db, Contract contract) {
        if (db == null || contract == null) return "";
        Set<String> wanted = new HashSet<String>(Arrays.asList(contract.objects));
        ArrayList<String> rows = new ArrayList<String>();
        long lastRow = 0;
        boolean first = true;
        // CursorWindow refills can restart a SELECT. Limit each batch on the
        // immutable schema's rowid so a refill never repeats the entire scan.
        while (true) {
            report.checkpoint();
            String predicate = first ? "" : " AND rowid>?";
            String[] args = first ? null : new String[] {Long.toString(lastRow)};
            int count = 0;
            try (Cursor c = report.select("SELECT rowid,type,name,tbl_name,COALESCE(sql,'') FROM sqlite_master"
                    + " WHERE name NOT LIKE 'sqlite_%'" + predicate + " ORDER BY rowid LIMIT 64", args)) {
                while (c.moveToNext()) {
                    count++;
                    lastRow = c.getLong(0);
                    String name = safeSnapshotCP4(report, c.getString(2));
                    String table = safeSnapshotCP4(report, c.getString(3));
                    if (wanted.contains(name) || wanted.contains(table)) {
                        rows.add(safeSnapshotCP4(report, c.getString(1)) + '|' + name + '|' + table + '|' + safeSnapshotCP4(report, c.getString(4)));
                    }
                }
            }
            if (count < 64) break;
            first = false;
        }
        Collections.sort(rows);
        try {
            java.security.MessageDigest sha = java.security.MessageDigest.getInstance("SHA-256");
            java.nio.charset.Charset utf8 = java.nio.charset.StandardCharsets.UTF_8;
            sha.update((contract.domain + '|' + contract.revision + '|' + contract.contractHash).getBytes(utf8));
            for (String row : rows) {
                report.checkpoint();
                sha.update(("\n" + row.length() + ":").getBytes(utf8));
                sha.update(row.getBytes(utf8));
            }
            return ReportArchiveCP4.hex(sha.digest());
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

public static String safeSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, String s) { return s == null ? "" : s.trim(); }
}
