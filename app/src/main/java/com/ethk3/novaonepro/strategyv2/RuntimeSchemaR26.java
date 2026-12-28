package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;

/** Additive metadata migration through the existing database writer. */
public final class RuntimeSchemaR26 {
    private RuntimeSchemaR26() {}
    public static final int R31_FEEDBACK_REVISION=1;
    public static final String R31_MODEL_CONSUMER_PROTOCOL="R26_CHECKPOINT_RECEIPT_V1";
    public static final String[] R31_FEEDBACK_DDL={
        "CREATE TABLE IF NOT EXISTS r31_feedback_event(event_id TEXT PRIMARY KEY,kind TEXT NOT NULL CHECK(kind IN ('DRAW_LABEL_REVEALED','FROZEN_RESULT')),issue TEXT NOT NULL,issue_ordinal INTEGER NOT NULL,source_hash TEXT NOT NULL,canonical_hash TEXT NOT NULL,legacy_event_id TEXT NOT NULL,payload TEXT NOT NULL,payload_hash TEXT NOT NULL,producer TEXT NOT NULL,created_at INTEGER NOT NULL,UNIQUE(kind,issue,source_hash,canonical_hash))",
        "CREATE INDEX IF NOT EXISTS r31_feedback_event_order ON r31_feedback_event(kind,issue_ordinal,event_id)",
        "CREATE TABLE IF NOT EXISTS r31_feedback_receipt(consumer_version TEXT NOT NULL,event_id TEXT NOT NULL,source_hash TEXT NOT NULL,checkpoint_hash TEXT NOT NULL,artifact_hash TEXT NOT NULL,policy_hash TEXT NOT NULL,scope TEXT NOT NULL,committed_at INTEGER NOT NULL,PRIMARY KEY(consumer_version,event_id))",
        "CREATE INDEX IF NOT EXISTS r31_feedback_receipt_event ON r31_feedback_receipt(event_id,consumer_version)",
        "CREATE INDEX IF NOT EXISTS r31_feedback_source ON r26_feedback(source_hash)",
        "CREATE TABLE IF NOT EXISTS r31_frozen_feedback_effect(consumer_version TEXT PRIMARY KEY,events INTEGER NOT NULL,calibrated_events INTEGER NOT NULL,brier_sum REAL NOT NULL,residual_sum REAL NOT NULL,last_ordinal INTEGER NOT NULL,state_hash TEXT NOT NULL,updated_at INTEGER NOT NULL)",
        "CREATE TRIGGER IF NOT EXISTS r31_feedback_event_immutable BEFORE UPDATE ON r31_feedback_event BEGIN SELECT RAISE(ABORT,'R31_FEEDBACK_EVENT_IMMUTABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS r31_feedback_event_no_replace BEFORE INSERT ON r31_feedback_event WHEN EXISTS(SELECT 1 FROM r31_feedback_event WHERE event_id=NEW.event_id OR (kind=NEW.kind AND issue=NEW.issue AND source_hash=NEW.source_hash AND canonical_hash=NEW.canonical_hash)) BEGIN SELECT RAISE(ABORT,'R31_FEEDBACK_EVENT_IMMUTABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS r31_feedback_event_no_delete BEFORE DELETE ON r31_feedback_event BEGIN SELECT RAISE(ABORT,'R31_FEEDBACK_EVENT_DELETE_REQUIRES_VERSIONED_RETENTION_PROTOCOL'); END",
        "CREATE TRIGGER IF NOT EXISTS r31_feedback_model_receipt AFTER INSERT ON r26_consumption BEGIN INSERT OR IGNORE INTO r31_feedback_receipt(consumer_version,event_id,source_hash,checkpoint_hash,artifact_hash,policy_hash,scope,committed_at) SELECT NEW.policy_hash||'|R26_CHECKPOINT_RECEIPT_V1',e.event_id,e.source_hash,NEW.checkpoint_hash,a.artifact_hash,NEW.policy_hash,NEW.scope,a.created_at FROM r31_feedback_event e JOIN r26_feedback f ON f.event_id=NEW.event_id AND f.source_hash=e.source_hash JOIN r26_checkpoint_artifact a ON a.checkpoint_hash=NEW.checkpoint_hash AND a.trained_through>=e.issue_ordinal WHERE e.kind='DRAW_LABEL_REVEALED' AND e.legacy_event_id=NEW.event_id; END"
    };
    /** Called only from the versioned SchemaDomain journal after the R26 base tables exist. */
    public static void ensureR31Feedback(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException("R31_FEEDBACK_MIGRATION_OWNER_REQUIRED");
        for(String sql:R31_FEEDBACK_DDL)db.execSQL(sql);
        try(Cursor columns=db.rawQuery("SELECT consumer_version,event_id,source_hash,checkpoint_hash,artifact_hash,policy_hash,scope,committed_at FROM r31_feedback_receipt LIMIT 0",null)){
            if(columns.getColumnCount()!=8)throw new IllegalStateException("R31_FEEDBACK_SCHEMA_CONFLICT");
        }
    }
    public static final String FEEDBACK = "CREATE TABLE IF NOT EXISTS r26_feedback(event_id TEXT PRIMARY KEY,issue_ordinal INTEGER NOT NULL UNIQUE CHECK(issue_ordinal>=0),source_hash TEXT NOT NULL,payload TEXT NOT NULL,ready_at INTEGER NOT NULL)";
    public static final String FEEDBACK_ORDER_R31="CREATE INDEX IF NOT EXISTS r26_feedback_order ON r26_feedback(issue_ordinal)";
    public static String[] criticalBaseDefinitionsR31(){return new String[]{FEEDBACK,FEEDBACK_ORDER_R31};}
    public static final String[] DDL = {
        CertificateOriginR24.DDL,CertificateOriginR24.LOCK,CertificateOriginR24.UNIQUE,
        FEEDBACK,
        "CREATE TABLE IF NOT EXISTS r26_training_step(policy_hash TEXT NOT NULL,campaign_id TEXT NOT NULL,sample_ordinal INTEGER NOT NULL,sample_issue TEXT NOT NULL,member_key TEXT NOT NULL,source_hash TEXT NOT NULL,source_kind TEXT NOT NULL,kernel_update INTEGER NOT NULL CHECK(kernel_update>0),loss_before REAL NOT NULL,loss_after REAL NOT NULL,gradient_norm REAL NOT NULL CHECK(gradient_norm>=0),parameter_delta_norm REAL NOT NULL CHECK(parameter_delta_norm>=0),input_hash TEXT NOT NULL,objective TEXT NOT NULL,before_state_hash TEXT NOT NULL,after_state_hash TEXT NOT NULL,gap_reset INTEGER NOT NULL CHECK(gap_reset IN (0,1)),optimizer TEXT NOT NULL,scope TEXT NOT NULL,batch_checkpoint TEXT NOT NULL,receipt_hash TEXT NOT NULL CHECK(length(receipt_hash)=64),recorded_at INTEGER NOT NULL,PRIMARY KEY(policy_hash,campaign_id,sample_ordinal,member_key))",
        "CREATE TRIGGER IF NOT EXISTS r26_training_step_no_update BEFORE UPDATE ON r26_training_step BEGIN SELECT RAISE(ABORT,'R26_TRAINING_STEP_IMMUTABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS r26_training_step_no_replace BEFORE INSERT ON r26_training_step WHEN EXISTS(SELECT 1 FROM r26_training_step WHERE policy_hash=NEW.policy_hash AND campaign_id=NEW.campaign_id AND sample_ordinal=NEW.sample_ordinal AND member_key=NEW.member_key) BEGIN SELECT RAISE(ABORT,'R26_TRAINING_STEP_IMMUTABLE'); END",
        "CREATE TABLE IF NOT EXISTS r26_statistic_training_step(policy_hash TEXT NOT NULL,campaign_id TEXT NOT NULL,sample_ordinal INTEGER NOT NULL,sample_issue TEXT NOT NULL,member_key TEXT NOT NULL,source_hash TEXT NOT NULL,source_kind TEXT NOT NULL,kernel_update INTEGER NOT NULL CHECK(kernel_update>0),loss_before REAL NOT NULL,loss_after REAL NOT NULL,statistic_delta_norm REAL NOT NULL CHECK(statistic_delta_norm>=0),parameter_delta_norm REAL NOT NULL CHECK(parameter_delta_norm>=0),input_hash TEXT NOT NULL,objective TEXT NOT NULL,statistic_name TEXT NOT NULL,before_state_hash TEXT NOT NULL,after_state_hash TEXT NOT NULL,gap_reset INTEGER NOT NULL CHECK(gap_reset IN (0,1)),optimizer TEXT NOT NULL,scope TEXT NOT NULL,batch_checkpoint TEXT NOT NULL,receipt_hash TEXT NOT NULL CHECK(length(receipt_hash)=64),recorded_at INTEGER NOT NULL,PRIMARY KEY(policy_hash,campaign_id,sample_ordinal,member_key))",
        "CREATE TRIGGER IF NOT EXISTS r26_statistic_training_step_no_update BEFORE UPDATE ON r26_statistic_training_step BEGIN SELECT RAISE(ABORT,'R26_STATISTICAL_TRAINING_STEP_IMMUTABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS r26_statistic_training_step_no_replace BEFORE INSERT ON r26_statistic_training_step WHEN EXISTS(SELECT 1 FROM r26_statistic_training_step WHERE policy_hash=NEW.policy_hash AND campaign_id=NEW.campaign_id AND sample_ordinal=NEW.sample_ordinal AND member_key=NEW.member_key) BEGIN SELECT RAISE(ABORT,'R26_STATISTICAL_TRAINING_STEP_IMMUTABLE'); END",
        "CREATE TABLE IF NOT EXISTS r26_warm_initialization(policy_hash TEXT PRIMARY KEY,parent_policy TEXT NOT NULL,parent_checkpoint TEXT NOT NULL,parent_state_hash TEXT NOT NULL,parent_trained_through INTEGER NOT NULL,parent_exposed_through INTEGER NOT NULL,initializer_hash TEXT NOT NULL,state BLOB NOT NULL CHECK(length(state)<=4194304),child_campaign TEXT NOT NULL,seed_checkpoint TEXT NOT NULL,numerical_abi TEXT NOT NULL,created_at INTEGER NOT NULL)",
        "CREATE TRIGGER IF NOT EXISTS r26_warm_initialization_no_update BEFORE UPDATE ON r26_warm_initialization BEGIN SELECT RAISE(ABORT,'R26_WARM_INITIALIZER_IMMUTABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS r26_warm_initialization_no_replace BEFORE INSERT ON r26_warm_initialization WHEN EXISTS(SELECT 1 FROM r26_warm_initialization WHERE policy_hash=NEW.policy_hash) BEGIN SELECT RAISE(ABORT,'R26_WARM_INITIALIZER_IMMUTABLE'); END",
        "CREATE TABLE IF NOT EXISTS r26_service_total(session_id TEXT PRIMARY KEY,source_commit TEXT NOT NULL,numerical_abi TEXT NOT NULL,api_level INTEGER NOT NULL,device_model TEXT NOT NULL,slices INTEGER NOT NULL DEFAULT 0 CHECK(slices>=0),cpu_ms INTEGER NOT NULL DEFAULT 0 CHECK(cpu_ms>=0),wall_ms INTEGER NOT NULL DEFAULT 0 CHECK(wall_ms>=0),capacity_failures INTEGER NOT NULL DEFAULT 0 CHECK(capacity_failures>=0))",
        "CREATE TABLE IF NOT EXISTS r26_shadow_admission(policy_hash TEXT PRIMARY KEY,family_id TEXT NOT NULL,role TEXT NOT NULL CHECK(role IN ('BASE','CHALLENGER')),birth_sequence INTEGER NOT NULL,expires_sequence INTEGER NOT NULL,parent_hash TEXT NOT NULL,CHECK((role='BASE' AND expires_sequence=0) OR (role='CHALLENGER' AND expires_sequence>birth_sequence)))",
        "CREATE TRIGGER IF NOT EXISTS r26_shadow_admission_immutable BEFORE UPDATE ON r26_shadow_admission BEGIN SELECT RAISE(ABORT,'R26_SHADOW_ADMISSION_IMMUTABLE'); END",
        "CREATE TABLE IF NOT EXISTS r26_incumbent_frozen(target_ordinal INTEGER PRIMARY KEY,input_through INTEGER NOT NULL,source_hash TEXT NOT NULL,source_generation INTEGER NOT NULL,numerical_abi TEXT NOT NULL,frozen_at INTEGER NOT NULL,deadline_at INTEGER NOT NULL,preference_table BLOB NOT NULL CHECK(length(preference_table)=400),payload_hash TEXT NOT NULL,CHECK(input_through=target_ordinal-1 AND frozen_at<deadline_at))",
        "CREATE TRIGGER IF NOT EXISTS r26_incumbent_frozen_no_replace BEFORE INSERT ON r26_incumbent_frozen WHEN EXISTS(SELECT 1 FROM r26_incumbent_frozen WHERE target_ordinal=NEW.target_ordinal) BEGIN SELECT RAISE(ABORT,'R26_INCUMBENT_FROZEN_IMMUTABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS r26_incumbent_frozen_immutable BEFORE UPDATE ON r26_incumbent_frozen BEGIN SELECT RAISE(ABORT,'R26_INCUMBENT_FROZEN_IMMUTABLE'); END",
        "CREATE TABLE IF NOT EXISTS r26_prepared_forecast(policy_hash TEXT PRIMARY KEY,checkpoint_hash TEXT NOT NULL,state_hash TEXT NOT NULL,input_through INTEGER NOT NULL,target_ordinal INTEGER NOT NULL,payload BLOB NOT NULL CHECK(length(payload)=437),payload_hash TEXT NOT NULL,prepared_at INTEGER NOT NULL,CHECK(target_ordinal=input_through+1))",
        "CREATE TABLE IF NOT EXISTS r26_policy_identity(policy_hash TEXT PRIMARY KEY,canonical_policy TEXT NOT NULL CHECK(length(canonical_policy)<=65536),genotype_text TEXT NOT NULL,numerical_abi TEXT NOT NULL,created_at INTEGER NOT NULL)",
        "CREATE TRIGGER IF NOT EXISTS r26_policy_identity_immutable BEFORE UPDATE ON r26_policy_identity BEGIN SELECT RAISE(ABORT,'R26_POLICY_IDENTITY_IMMUTABLE'); END",
        "CREATE TABLE IF NOT EXISTS r26_capability_source(singleton INTEGER PRIMARY KEY CHECK(singleton=1),numerical_abi TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_legacy_proposal(attempt_id TEXT PRIMARY KEY,campaign_id TEXT NOT NULL,generation INTEGER NOT NULL,policy_hash TEXT NOT NULL,canonical_text TEXT NOT NULL,parent_hash TEXT NOT NULL,parent_canonical TEXT NOT NULL,operation TEXT NOT NULL,category TEXT NOT NULL,created_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_prepared_policy(policy_hash TEXT PRIMARY KEY,campaign_id TEXT NOT NULL,snapshot_hash TEXT NOT NULL,family_id TEXT NOT NULL,canonical_text TEXT NOT NULL,state BLOB NOT NULL,state_hash TEXT NOT NULL,checkpoint_hash TEXT NOT NULL,genesis_ordinal INTEGER NOT NULL,through_ordinal INTEGER NOT NULL,numerical_abi TEXT NOT NULL,status TEXT NOT NULL,prepared_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_evidence_cursor(policy_hash TEXT PRIMARY KEY,protocol TEXT NOT NULL,through_ordinal INTEGER NOT NULL,partial BLOB NOT NULL,source_chain TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_qualification_result(policy_hash TEXT PRIMARY KEY,window_start INTEGER NOT NULL,window_end INTEGER NOT NULL,look INTEGER NOT NULL,evidence_digest TEXT NOT NULL,acts INTEGER NOT NULL,hits INTEGER NOT NULL,rate REAL NOT NULL,lower_bound REAL NOT NULL,coverage REAL NOT NULL,worst_block REAL NOT NULL,paired_lower REAL,fit_acts INTEGER NOT NULL,validation_acts INTEGER NOT NULL,ece REAL,reason TEXT NOT NULL,checked_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_evidence_block(policy_hash TEXT NOT NULL,block_index INTEGER NOT NULL,from_ordinal INTEGER NOT NULL,to_ordinal INTEGER NOT NULL,statistics BLOB NOT NULL CHECK(length(statistics)=2084),block_hash TEXT NOT NULL,PRIMARY KEY(policy_hash,block_index))",
        "CREATE TRIGGER IF NOT EXISTS r26_evidence_block_immutable BEFORE UPDATE ON r26_evidence_block BEGIN SELECT RAISE(ABORT,'R26_EVIDENCE_BLOCK_IMMUTABLE'); END",
        "CREATE TABLE IF NOT EXISTS r26_work_total(task_id TEXT PRIMARY KEY,completed INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_legacy_campaign(campaign_id TEXT PRIMARY KEY,snapshot_hash TEXT NOT NULL,snapshot BLOB NOT NULL CHECK(length(snapshot)<=524288),source_through INTEGER NOT NULL,source_first INTEGER NOT NULL,numerical_abi TEXT NOT NULL,generation INTEGER NOT NULL DEFAULT 0,phase TEXT NOT NULL DEFAULT 'REGISTERED',committed_samples INTEGER NOT NULL DEFAULT 0,status TEXT NOT NULL DEFAULT 'RUNNING',updated_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_member_replay(campaign_id TEXT NOT NULL,cache_key TEXT NOT NULL,member_text TEXT NOT NULL,calibrated INTEGER NOT NULL,total_samples INTEGER NOT NULL,cursor INTEGER NOT NULL DEFAULT 0,state BLOB,state_hash TEXT NOT NULL DEFAULT '',checkpoint_hash TEXT NOT NULL DEFAULT '',status TEXT NOT NULL DEFAULT 'RUNNING',numerical_abi TEXT NOT NULL,PRIMARY KEY(campaign_id,cache_key))",
        "CREATE TABLE IF NOT EXISTS r26_replay_output_chunk(campaign_id TEXT NOT NULL,cache_key TEXT NOT NULL,chunk_index INTEGER NOT NULL,from_sample INTEGER NOT NULL,to_sample INTEGER NOT NULL,artifact_ref BLOB NOT NULL,PRIMARY KEY(campaign_id,cache_key,chunk_index))",
        "CREATE TABLE IF NOT EXISTS r26_checkpoint_artifact(checkpoint_hash TEXT PRIMARY KEY,artifact_hash TEXT NOT NULL,policy_hash TEXT NOT NULL,source_hash TEXT NOT NULL,parent_hash TEXT NOT NULL,trained_through INTEGER NOT NULL,created_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_storage_measurement(kind TEXT PRIMARY KEY,bytes INTEGER NOT NULL,cap_bytes INTEGER NOT NULL,last_removed_bytes INTEGER NOT NULL,measured_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_legacy_runtime(singleton INTEGER PRIMARY KEY CHECK(singleton=1),roster_hash TEXT NOT NULL,snapshot_hash TEXT NOT NULL,snapshot BLOB NOT NULL CHECK(length(snapshot)<=524288),source_through INTEGER NOT NULL,genesis_ordinal INTEGER NOT NULL,through_ordinal INTEGER NOT NULL,cursor INTEGER NOT NULL,state BLOB NOT NULL,state_hash TEXT NOT NULL,checkpoint_hash TEXT NOT NULL,parent_hash TEXT NOT NULL,numerical_abi TEXT NOT NULL,status TEXT NOT NULL,updated_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_expert_experiment(experiment_id TEXT PRIMARY KEY,expert_id TEXT NOT NULL,campaign_id TEXT NOT NULL,cursor INTEGER NOT NULL DEFAULT 0,state BLOB NOT NULL CHECK(length(state)<=8388608),state_hash TEXT NOT NULL,checkpoint_hash TEXT NOT NULL,parent_hash TEXT NOT NULL DEFAULT '',work_nanos INTEGER NOT NULL DEFAULT 0,numerical_abi TEXT NOT NULL,proposal_json TEXT NOT NULL,result_json TEXT NOT NULL DEFAULT '{}',status TEXT NOT NULL DEFAULT 'RUNNING',created_at INTEGER NOT NULL,UNIQUE(expert_id,campaign_id))",
        "CREATE TABLE IF NOT EXISTS r26_expert_audit(audit_id TEXT PRIMARY KEY,expert_id TEXT NOT NULL,sequence_ordinal INTEGER NOT NULL,receipt_json TEXT NOT NULL,recorded_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_retention_total(kind TEXT PRIMARY KEY,folded INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_session(session_id TEXT PRIMARY KEY,user_enabled INTEGER NOT NULL,boot_id TEXT NOT NULL,state TEXT NOT NULL,heartbeat INTEGER NOT NULL,actual_progress INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_task(task_id TEXT PRIMARY KEY,lane TEXT NOT NULL,mechanism TEXT NOT NULL,snapshot_hash TEXT NOT NULL DEFAULT '',cursor INTEGER NOT NULL DEFAULT 0,fence INTEGER NOT NULL DEFAULT 0,lease_until INTEGER NOT NULL DEFAULT 0,owner TEXT,status TEXT NOT NULL DEFAULT 'READY',blocked_reason TEXT,next_at INTEGER NOT NULL DEFAULT 0,last_progress INTEGER NOT NULL DEFAULT 0,steps INTEGER NOT NULL DEFAULT 0,last_cpu_ms INTEGER NOT NULL DEFAULT 0)",
        "CREATE TABLE IF NOT EXISTS r26_progress(receipt_id INTEGER PRIMARY KEY,task_id TEXT NOT NULL,fence INTEGER NOT NULL,cursor_before INTEGER NOT NULL,cursor_after INTEGER NOT NULL,cpu_ms INTEGER NOT NULL,blocked_reason TEXT,recorded_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_foundry(campaign_id TEXT PRIMARY KEY,snapshot_hash TEXT NOT NULL,source_through INTEGER NOT NULL,snapshot BLOB NOT NULL CHECK(length(snapshot)<=524288),status TEXT NOT NULL,created_at INTEGER NOT NULL,numerical_abi TEXT NOT NULL DEFAULT '',source_first INTEGER NOT NULL DEFAULT 0)",
        "CREATE TABLE IF NOT EXISTS r26_candidate(campaign_id TEXT NOT NULL,policy_hash TEXT NOT NULL,canonical_text TEXT NOT NULL,cursor INTEGER NOT NULL DEFAULT 0,state BLOB,state_hash TEXT NOT NULL DEFAULT '',checkpoint_hash TEXT NOT NULL DEFAULT '',dev_n INTEGER NOT NULL DEFAULT 0,dev_k INTEGER NOT NULL DEFAULT 0,val_n INTEGER NOT NULL DEFAULT 0,val_k INTEGER NOT NULL DEFAULT 0,loss_sum REAL NOT NULL DEFAULT 0,status TEXT NOT NULL DEFAULT 'READY',parent TEXT,operation TEXT NOT NULL,PRIMARY KEY(campaign_id,policy_hash))",
        "CREATE TABLE IF NOT EXISTS r26_look(genome_key TEXT NOT NULL,cohort TEXT NOT NULL,evidence_digest TEXT NOT NULL,look INTEGER NOT NULL,family_alpha REAL NOT NULL,PRIMARY KEY(genome_key,cohort,evidence_digest))",
        "CREATE TABLE IF NOT EXISTS r26_cohort(genome_key TEXT PRIMARY KEY,from_sequence INTEGER NOT NULL,to_sequence INTEGER NOT NULL,incumbent TEXT NOT NULL,protocol TEXT NOT NULL,state TEXT NOT NULL DEFAULT 'ACCUMULATING',family_alpha REAL NOT NULL DEFAULT 0,checked_sequence INTEGER NOT NULL DEFAULT -1)",
        "CREATE TRIGGER IF NOT EXISTS r26_cohort_birth_immutable BEFORE UPDATE OF genome_key,from_sequence,to_sequence,incumbent,protocol,family_alpha ON r26_cohort BEGIN SELECT RAISE(ABORT,'R26_COHORT_BIRTH_IMMUTABLE'); END",
        "CREATE TABLE IF NOT EXISTS r26_certificate_protocol(certificate_id TEXT PRIMARY KEY,protocol TEXT NOT NULL,paired_lower REAL,evidence_digest TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_capability(mechanism TEXT PRIMARY KEY,kind TEXT NOT NULL,implementation TEXT NOT NULL,state TEXT NOT NULL,reason TEXT NOT NULL,last_progress INTEGER NOT NULL DEFAULT 0)",
        "CREATE TABLE IF NOT EXISTS r26_checkpoint_receipt(checkpoint_hash TEXT PRIMARY KEY,policy_hash TEXT NOT NULL,snapshot_hash TEXT NOT NULL,parent_hash TEXT NOT NULL,through_sample INTEGER NOT NULL,state_hash TEXT NOT NULL,scope TEXT NOT NULL,created_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_consumption(event_id TEXT NOT NULL,policy_hash TEXT NOT NULL,checkpoint_hash TEXT NOT NULL,scope TEXT NOT NULL,PRIMARY KEY(event_id,policy_hash))",
        "CREATE TABLE IF NOT EXISTS r26_failure_research_cursor(parent_policy TEXT PRIMARY KEY,evidence_digest TEXT NOT NULL,window_end INTEGER NOT NULL,campaign_id TEXT NOT NULL,proposal_json TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r26_evolution(attempt_id TEXT PRIMARY KEY,campaign_id TEXT NOT NULL,policy_hash TEXT NOT NULL,parent TEXT,operation TEXT NOT NULL,category TEXT NOT NULL,structure_hash TEXT NOT NULL,research_accepted INTEGER NOT NULL DEFAULT 0,behavior_novel INTEGER NOT NULL DEFAULT 0,prospective_qualified INTEGER NOT NULL DEFAULT 0,verified_improvement INTEGER NOT NULL DEFAULT 0)",
        "CREATE TABLE IF NOT EXISTS r26_live_model(policy_hash TEXT PRIMARY KEY,canonical_text TEXT NOT NULL,state BLOB NOT NULL CHECK(length(state)<=4194304),state_hash TEXT NOT NULL,checkpoint_hash TEXT NOT NULL,parent_hash TEXT NOT NULL,through_ordinal INTEGER NOT NULL,genesis_ordinal INTEGER NOT NULL,born_ordinal INTEGER NOT NULL,status TEXT NOT NULL DEFAULT 'ACTIVE',updated_at INTEGER NOT NULL,family_id TEXT NOT NULL DEFAULT '')",
        "CREATE TABLE IF NOT EXISTS r26_frozen(policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,input_through INTEGER NOT NULL,checkpoint_hash TEXT NOT NULL,state_hash TEXT NOT NULL,source_hash TEXT NOT NULL,source_generation INTEGER NOT NULL,frozen_at INTEGER NOT NULL,deadline_at INTEGER NOT NULL,probability_table BLOB NOT NULL CHECK(length(probability_table)=400),PRIMARY KEY(policy_hash,target_ordinal),CHECK(input_through<target_ordinal AND frozen_at<deadline_at))",
        "CREATE TABLE IF NOT EXISTS r26_live_failure(policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,reason TEXT NOT NULL,recorded_at INTEGER NOT NULL,PRIMARY KEY(policy_hash,target_ordinal))",
        "CREATE TABLE IF NOT EXISTS r26_gap_receipt(policy_hash TEXT NOT NULL,after_ordinal INTEGER NOT NULL,before_ordinal INTEGER NOT NULL,missing_count INTEGER NOT NULL,reason TEXT NOT NULL,recorded_at INTEGER NOT NULL,PRIMARY KEY(policy_hash,after_ordinal,before_ordinal))",
        "CREATE TABLE IF NOT EXISTS r26_certificate_revocation(certificate_id TEXT PRIMARY KEY,reason TEXT NOT NULL,revoked_at INTEGER NOT NULL)",
        "CREATE TRIGGER IF NOT EXISTS r26_frozen_immutable BEFORE UPDATE ON r26_frozen BEGIN SELECT RAISE(ABORT,'R26_FROZEN_IMMUTABLE'); END",
        "CREATE INDEX IF NOT EXISTS r26_live_order ON r26_live_model(status,updated_at)",
        "CREATE INDEX IF NOT EXISTS r26_frozen_order ON r26_frozen(target_ordinal)",
        "CREATE INDEX IF NOT EXISTS r26_task_dispatch ON r26_task(status,lane,next_at,lease_until)",
        FEEDBACK_ORDER_R31
    };
    public static boolean ready(SQLiteDatabase db){try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN ('r26_capability','r26_live_model','r26_certificate_revocation','r26_legacy_runtime','r26_checkpoint_artifact','r26_member_replay','r26_legacy_campaign','r26_work_total','r26_prepared_policy','r26_evidence_cursor','r26_evidence_block','r26_qualification_result','r26_prepared_forecast','r26_shadow_admission')",null)){return c.moveToFirst()&&c.getInt(0)==14;}}
    public static void ensure(SQLiteDatabase db){
        SchemaDomainCoordinatorR926.migrateR31RuntimeBase(db,RuntimeSchemaR26::ensureBaseR31);
        SchemaDomainCoordinatorR926.migrateR31Feedback(db);
        Su2OriginalR24.ensure(db);
        CohortFinalR24.install(db);
    }
    private static void ensureBaseR31(SQLiteDatabase db){if(!db.inTransaction())throw new IllegalStateException("R26_WRITER_REQUIRED");for(String sql:DDL)db.execSQL(sql);
        column(db,"r26_task","last_served","INTEGER NOT NULL DEFAULT 0");
        column(db,"r26_cohort","family_alpha","REAL NOT NULL DEFAULT 0");column(db,"r26_cohort","checked_sequence","INTEGER NOT NULL DEFAULT -1");
        column(db,"r26_foundry","numerical_abi","TEXT NOT NULL DEFAULT ''");column(db,"r26_foundry","source_first","INTEGER NOT NULL DEFAULT 0");
        column(db,"r26_live_model","family_id","TEXT NOT NULL DEFAULT ''");
        column(db,"r26_candidate","service_cpu_ms","INTEGER NOT NULL DEFAULT 0");column(db,"r26_candidate","last_served","INTEGER NOT NULL DEFAULT 0");
        column(db,"r26_candidate","state_hash","TEXT NOT NULL DEFAULT ''");column(db,"r26_candidate","checkpoint_hash","TEXT NOT NULL DEFAULT ''");
        // Old engineering checkpoints remain preserved. Their missing hash is explicitly blocked.
    }
    public static boolean bindCapabilitySource(SQLiteDatabase db,String abi){
        if(!db.inTransaction()||abi==null||!abi.matches("[0-9a-f]{64}"))throw new IllegalStateException("R26_CAPABILITY_SOURCE_OWNER");
        try(Cursor c=db.rawQuery("SELECT numerical_abi FROM r26_capability_source WHERE singleton=1",null)){if(c.moveToFirst()&&abi.equals(c.getString(0)))return false;}
        // Historical progress remains in receipts/checkpoints. A different numerical program
        // must earn its current capability service record; learner weights are not modified.
        java.util.List<String> incompatible=new java.util.ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT policy_hash,canonical_text FROM r26_live_model WHERE status='ACTIVE'",null)){while(c.moveToNext())if(!CurrentPolicyR26.matches(c.getString(1),c.getString(0)))incompatible.add(c.getString(0));}
        boolean league=table(db,"su2_league"),genomes=table(db,"su2_model_genome"),certificates=table(db,"su2_certificate");long now=System.currentTimeMillis();
        for(String policy:incompatible){
            // An obsolete executable identity cannot occupy a current shadow slot indefinitely.
            // This is an ABI boundary, never a quality comparison or an alpha refund.
            db.execSQL("UPDATE r26_live_model SET status='BLOCKED_NUMERICAL_ABI_PRESERVED' WHERE policy_hash=? AND status='ACTIVE'",new Object[]{policy});
            db.execSQL("UPDATE r26_cohort SET state='NUMERICAL_ABI_ARCHIVED_NO_EVIDENCE_TRANSFER' WHERE genome_key=?",new Object[]{policy});
            if(league)db.execSQL("UPDATE su2_league SET state='RETIRED' WHERE genome_key=?",new Object[]{policy});
            if(genomes)db.execSQL("UPDATE su2_model_genome SET state='RETIRED' WHERE genome_key=?",new Object[]{policy});
            if(certificates)db.execSQL("INSERT OR IGNORE INTO r26_certificate_revocation SELECT certificate_id,'NUMERICAL_ABI_CHANGED_WEIGHTS_PRESERVED',? FROM su2_certificate WHERE genome_key=?",new Object[]{now,policy});
        }
        db.execSQL("UPDATE r26_capability SET last_progress=0");db.execSQL("INSERT OR REPLACE INTO r26_capability_source VALUES(1,?)",new Object[]{abi});return true;
    }
    private static boolean table(SQLiteDatabase db,String name){try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{name})){return c.moveToFirst();}}
    private static void column(SQLiteDatabase db,String table,String name,String type){try(Cursor c=db.rawQuery("PRAGMA table_info("+table+")",null)){while(c.moveToNext())if(name.equals(c.getString(1)))return;}db.execSQL("ALTER TABLE "+table+" ADD COLUMN "+name+" "+type);}

    /** Reuse the producer's exact identity for same-snapshot handoff readback. */
    public static String feedbackIdR35(String issue) {
        return PolicyIdentityR26.sha256("R26_SETTLED|" + issue);
    }
    public static String feedbackPayloadR35(Models.Draw draw) {
        StringBuilder payload=new StringBuilder(draw.issue);
        for(int p=1;p<=10;p++)payload.append(',').append(draw.getNumberAtPosition(p));
        return payload.toString();
    }

    /** Confirmed draw outbox producer. It has no dependency on a prediction or settlement terminal. */
    public static void feedbackWithinTransaction(SQLiteDatabase db,Models.Draw draw){
        if(!db.inTransaction()||draw==null||!draw.isValid())throw new IllegalArgumentException("R26_FEEDBACK_OWNER");
        long ordinal=TargetIssueResolver.sequenceOrdinalSU1(draw.issue);String source=DrawHashR36.sha256V2(draw);
        String payload=feedbackPayloadR35(draw);
        String event=feedbackIdR35(draw.issue);
        String query="SELECT COALESCE((SELECT CASE WHEN source_hash=? COLLATE BINARY AND payload=? COLLATE BINARY"
                +" AND issue_ordinal=CAST(? AS INTEGER) THEN 1 ELSE -1 END FROM r26_feedback WHERE event_id=?),0)";
        String[] proof={source,payload,Long.toString(ordinal),event};
        long existing=android.database.DatabaseUtils.longForQuery(db,query,proof);
        if(existing<0)throw new IllegalStateException("R26_FEEDBACK_CONFLICT");
        if(existing==1)return;
        db.execSQL("INSERT INTO r26_feedback VALUES(?,?,?,?,?)",new Object[]{event,ordinal,source,payload,System.currentTimeMillis()});
        if(android.database.DatabaseUtils.longForQuery(db,query,proof)!=1)
            throw new IllegalStateException("R26_FEEDBACK_NOT_DURABLE");
    }

    /** Bounded repair/typed delivery on the existing fenced research owner. Bridge work is not model training. */
    public static long reconcileFeedbackR31(DbStore store,RuntimeCoordinatorR26.Claim claim,BudgetTokenSU1 budget){
        budget.checkpointOrYield();
        final java.util.List<Models.Draw> missing=new java.util.ArrayList<>();
        String afterDraw=store.getState("r335_native_draw_after","");if(!afterDraw.matches("[0-9]{12}"))afterDraw="";
        final String[] scannedDraw={afterDraw};
        try(Cursor rows=store.readable().rawQuery("SELECT d.issue FROM "+DrawDependencyInputCP12.SOURCE+" d JOIN "+DbHelper.TABLE_R811_DRAW_CANONICAL+" c ON c.target_issue=d.issue AND c.status='CONFIRMED_CANONICAL_DRAW' LEFT JOIN r26_feedback f ON f.source_hash=d.draw_hash_v2 WHERE d.dirty=0 AND f.event_id IS NULL ORDER BY CASE WHEN d.issue>? THEN 0 ELSE 1 END,d.issue LIMIT 8",new String[]{afterDraw})){
            while(rows.moveToNext()){scannedDraw[0]=rows.getString(0);Models.Draw draw=store.getDrawByIssue(scannedDraw[0]);if(draw!=null&&draw.isValid())missing.add(draw);}
        }
        budget.checkpointOrYield();
        return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.RESEARCH_DATA,"R31_FEEDBACK_RECONCILE"),db->{
                    RuntimeCoordinatorR26.requireFence(db,claim);long work=0;
                    for(Models.Draw draw:missing){if(!confirmedDrawR31(db,draw))continue;feedbackWithinTransaction(db,draw);work++;}
                    stateR335(db,"r335_native_draw_after",scannedDraw[0]);
                    work+=typedDrawEventsR31(db,8);work+=typedFrozenEventsR31(db,8);work+=bridgeModelReceiptsR31(db,16);work+=consumeFrozenEffectsR31(db,8);
                    return work;
                });
    }
    private static long typedDrawEventsR31(SQLiteDatabase db,int limit){
        final String cursorKey="r335_native_draw_event_after";String after="";
        try(Cursor c=db.rawQuery("SELECT state_value FROM "+DbHelper.TABLE_APP_STATE+" WHERE state_key=?",new String[]{cursorKey})){if(c.moveToFirst()&&c.getString(0)!=null&&c.getString(0).matches("[0-9a-f]{64}"))after=c.getString(0);}
        java.util.List<String[]> prepared=new java.util.ArrayList<>();String last=after;long applied=0;
        try(Cursor rows=db.rawQuery("SELECT f.event_id,f.issue_ordinal,f.source_hash,f.payload,f.ready_at FROM r26_feedback f WHERE NOT EXISTS(SELECT 1 FROM r31_feedback_event e WHERE e.kind='DRAW_LABEL_REVEALED' AND e.legacy_event_id=f.event_id) ORDER BY CASE WHEN f.event_id>? THEN 0 ELSE 1 END,f.event_id LIMIT ?",new String[]{after,String.valueOf(Math.max(1,Math.min(8,limit)))})){
            while(rows.moveToNext())prepared.add(new String[]{rows.getString(0),rows.getString(1),rows.getString(2),rows.getString(3),rows.getString(4)});
        }
        for(String[] row:prepared){last=row[0];
            Models.Draw draw=new Models.Draw();long ordinal,at;
            try{
                if(row[3]==null||row[3].length()>128)throw new IllegalArgumentException("DRAW_PAYLOAD_BOUND");
                String[] values=row[3].split(",",-1);if(values.length!=11)throw new IllegalArgumentException("DRAW_PAYLOAD_SHAPE");draw.issue=values[0];
                for(int i=0;i<10;i++)draw.numbers[i]=Integer.parseInt(values[i+1]);
                ordinal=Long.parseLong(row[1]);at=Long.parseLong(row[4]);
                if(!draw.isValid()||!TargetIssueResolver.isValid(draw.issue)||ordinal!=TargetIssueResolver.sequenceOrdinalSU1(draw.issue)
                    ||!PolicyIdentityR26.sha256("R26_SETTLED|"+draw.issue).equals(row[0])||!DrawHashR36.sha256V2(draw).equals(row[2]))throw new IllegalArgumentException("DRAW_SOURCE_IDENTITY");
                try(Cursor original=db.rawQuery("SELECT open_time,draw_hash_v2 FROM "+DrawDependencyInputCP12.SOURCE+" WHERE issue=? AND dirty=0",new String[]{draw.issue})){
                    if(original.moveToFirst()){if(!row[2].equals(original.getString(1)))throw new IllegalArgumentException("DRAW_ORIGINAL_CHANGED");draw.openTime=original.getLong(0);}
                }
                if(!confirmedDrawR31(db,draw))throw new IllegalArgumentException("DRAW_NOT_CONFIRMED");
            }catch(IllegalArgumentException invalid){stateR335(db,"r335_native_draw_last_rejection",last+"|"+invalid.getMessage());continue;}
            appendEventR31(db,"DRAW_LABEL_REVEALED",draw.issue,ordinal,row[2],"",row[0],row[3],"CONFIRMED_DRAW_R26_COMPAT_OUTBOX",at);applied++;
        }
        stateR335(db,cursorKey,last);return applied;
    }
    /** The active native producer uses the same exact PIT proof as the receiver; no parallel r33 outbox. */
    private static final String FROZEN_SELECT_R335=
        "SELECT o.target_issue,s.game_code,s.base_issue,s.history_max_issue,s.record_hash,s.snapshot_hash,s.action_space_hash,s.history_hash,"
        +"s.commit_at,s.deadline_at,d.open_time,d.first_seen_at,s.position,s.n1,s.n2,s.n3,o.actual_number,o.hit_label,"
        +"o.record_hash,o.provenance_hash,o.selected_hit_p,o.settled_at,d.draw_hash_v2,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,t.completed_at"
        +" FROM "+DbHelper.TABLE_R35_OOS_LABEL+" o JOIN "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" s ON s.target_issue=o.target_issue"
        +" AND s.game_code=o.game_code AND s.base_issue=o.base_issue JOIN "+DrawDependencyInputCP12.SOURCE+" d ON d.issue=o.target_issue"
        +" JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=o.target_issue AND t.draw_issue=o.target_issue AND t.status='COMPLETED' AND t.draw_hash=d.draw_hash_v2"
        +" WHERE o.strict_oos=1 AND o.pre_draw_frozen=1 AND s.pre_draw_frozen=1 AND s.settled=1 AND d.dirty=0"
        +" AND s.settlement_hash=o.record_hash AND s.position=o.position AND s.n1=o.n1 AND s.n2=o.n2 AND s.n3=o.n3"
        +" AND s.actual_number=o.actual_number AND s.hit_label=o.hit_label AND o.prediction_created_at=s.commit_at"
        +" AND o.draw_open_time=d.open_time AND s.base_issue=s.history_max_issue AND s.base_issue<s.target_issue"
        +" AND s.commit_at>0 AND s.deadline_at>0 AND s.commit_at<s.deadline_at AND s.commit_at<d.open_time AND s.commit_at<d.first_seen_at";
    private static final class FrozenR335 {
        final String issue,canonical,source,label;final Double probability;final int hit;final long settled;
        FrozenR335(Cursor c){
            if (c.getType(10) != Cursor.FIELD_TYPE_INTEGER || c.getType(11) != Cursor.FIELD_TYPE_INTEGER
                    || c.getType(21) != Cursor.FIELD_TYPE_INTEGER || c.getType(33) != Cursor.FIELD_TYPE_INTEGER
                    || !FrozenFeedbackProofR335.observedLabelTime(c.getLong(10), c.getLong(11), c.getLong(21))
                    || c.getLong(33) < c.getLong(21))
                throw new IllegalArgumentException("R335_FROZEN_FEEDBACK_SETTLEMENT_TIME");
            if (!TargetIssueResolver.exact(c.getString(2), c.getString(0)).valid)
                throw new IllegalArgumentException("R335_FROZEN_FEEDBACK_BASE_ISSUE");
            int[] picks={c.getInt(13),c.getInt(14),c.getInt(15)},draw=new int[10];for(int i=0;i<10;i++)draw[i]=c.getInt(23+i);
            FrozenFeedbackProofR335.verify(c.getString(0),c.getString(2),c.getString(3),c.getLong(8),c.getLong(9),c.getLong(10),c.getLong(11),
                c.getInt(12),picks,draw,c.getInt(16),c.getInt(17),c.getString(4),c.getString(5),c.getString(6),c.getString(7),c.getString(22),c.getString(19),c.getString(18));
            if(!ReleaseManifestR926.GAME_CODE.equals(c.getString(1)))throw new IllegalArgumentException("R335_FEEDBACK_GAME");
            issue=c.getString(0);canonical=c.getString(4);source=c.getString(22);label=c.getString(18);hit=c.getInt(17);settled=c.getLong(21);
            probability=c.isNull(20)||c.getDouble(20)==-1.0?null:c.getDouble(20);
            if(probability!=null&&(!Double.isFinite(probability)||probability<0||probability>1))throw new IllegalArgumentException("R335_FEEDBACK_PROBABILITY");
        }
    }
    /** Reopen the exact terminal through the same strict OOS source used by
     * the R335 bridge. The counterfactual learner never creates its own label. */
    public static void verifyTransferR24(SQLiteDatabase db,FrozenTradeR24 original,String draw,
            int actual,int hit,String terminal,long posted){
        String sql=FROZEN_SELECT_R335+" AND o.target_issue=? AND t.settlement_hash=? AND s.decision_action='BET' "+
                "AND EXISTS(SELECT 1 FROM research_exact_probability_f05 f WHERE f.target_issue=o.target_issue "+
                "AND f.committed_at=s.commit_at AND f.trade_id=? AND f.proof_hash=?) LIMIT 2";
        try(Cursor c=db.rawQuery(sql,new String[]{original.target,terminal,""+original.trade,original.proof})){
            if(!c.moveToFirst())throw new IllegalArgumentException("R24_TRANSFER_NO_OOS");
            var value=new FrozenR335(c);
            String real=HashingSU1.text("R36_REAL|"+original.trade+'|'+draw+'|'+actual+'|'+hit);
            String complete=HashingSU1.text("R36_SETTLEMENT|"+draw+'|'+value.label+'|'+real+"|COMPLETED");
            if(!draw.equals(value.source)||!original.record.equals(value.canonical)||!original.history.equals(c.getString(7)))
                throw new IllegalArgumentException("R24_TRANSFER_FREEZE");
            if(c.getLong(8)>original.committed||c.getLong(8)<original.authorized)
                throw new IllegalArgumentException("R24_TRANSFER_COMMIT");
            if(c.getLong(9)!=original.deadline||c.getLong(10)!=original.deadline||c.getLong(33)>posted)
                throw new IllegalArgumentException("R24_TRANSFER_OPEN_CLOCK");
            if(c.getInt(12)!=original.position||c.getInt(13)!=original.n1||c.getInt(14)!=original.n2||c.getInt(15)!=original.n3)
                throw new IllegalArgumentException("R24_TRANSFER_K3");
            if(c.getInt(16)!=actual||value.hit!=hit||!complete.equals(terminal)||c.moveToNext())
                throw new IllegalArgumentException("R24_TRANSFER_SETTLEMENT_CONFLICT");
        }
    }
    private static String cursorR335(SQLiteDatabase db,String key){
        try(Cursor c=db.rawQuery("SELECT state_value FROM "+DbHelper.TABLE_APP_STATE+" WHERE state_key=?",new String[]{key})){
            if(c.moveToFirst()){String x=c.getString(0);return x!=null&&x.matches("[0-9]{12}")?x:"";}return "";
        }
    }
    private static void stateR335(SQLiteDatabase db,String key,String value){
        db.execSQL("INSERT OR REPLACE INTO "+DbHelper.TABLE_APP_STATE+"(state_key,state_value,updated_at) VALUES(?,?,?)",new Object[]{key,value,System.currentTimeMillis()});
    }
    private static long typedFrozenEventsR31(SQLiteDatabase db,int limit){
        final String key="r335_native_frozen_producer_after";String after=cursorR335(db,key),last=after;
        java.util.List<FrozenR335> prepared=new java.util.ArrayList<>();int rejected=0;
        try(Cursor rows=db.rawQuery(FROZEN_SELECT_R335
                +" AND NOT EXISTS(SELECT 1 FROM r31_feedback_event e WHERE e.kind='FROZEN_RESULT' AND e.issue=o.target_issue AND e.canonical_hash=s.record_hash)"
                +" ORDER BY CASE WHEN o.target_issue>? THEN 0 ELSE 1 END,o.target_issue LIMIT ?",new String[]{after,String.valueOf(Math.max(1,Math.min(8,limit)))})){
            while(rows.moveToNext()){
                last=rows.getString(0);try{prepared.add(new FrozenR335(rows));}
                catch(IllegalArgumentException invalid){rejected++;stateR335(db,"r335_native_frozen_last_rejection",last+"|"+invalid.getMessage());}
            }
        }
        for(FrozenR335 row:prepared){java.util.Map<String,Object> payload=new java.util.LinkedHashMap<>();
            payload.put("labelHash",row.label);payload.put("probability",row.probability);payload.put("hit",row.hit);
            payload.put("role","MAINLINE_FROZEN_OBSERVATION");payload.put("evidenceUse","RESIDUAL_DIAGNOSTICS_NOT_QUALIFICATION");
            appendEventR31(db,"FROZEN_RESULT",row.issue,TargetIssueResolver.sequenceOrdinalSU1(row.issue),row.source,row.canonical,"",JsonR27.write(payload),"STRICT_OOS_ORIGINAL_CANONICAL_R335",row.settled);}
        stateR335(db,key,last);stateR335(db,"r335_native_frozen_rejected_last_page",String.valueOf(rejected));return prepared.size();
    }
    private static void appendEventR31(SQLiteDatabase db,String kind,String issue,long ordinal,String source,String canonical,String legacy,String payload,String producer,long at){
        String event=PolicyIdentityR26.sha256("R31_FEEDBACK|"+kind+'|'+issue+'|'+source+'|'+canonical),hash=PolicyIdentityR26.sha256(payload);
        try(Cursor existing=db.rawQuery("SELECT source_hash,canonical_hash,payload_hash FROM r31_feedback_event WHERE event_id=?",new String[]{event})){
            if(existing.moveToFirst()){if(!source.equals(existing.getString(0))||!canonical.equals(existing.getString(1))||!hash.equals(existing.getString(2)))throw new IllegalStateException("R31_FEEDBACK_INTEGRITY_CONFLICT");return;}
        }
        db.execSQL("INSERT INTO r31_feedback_event VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{event,kind,issue,ordinal,source,canonical,legacy,payload,hash,producer,at});
    }
    private static long bridgeModelReceiptsR31(SQLiteDatabase db,int limit){
        // These are pre-existing real model/checkpoint receipts, not newly claimed training work.
        db.execSQL("INSERT OR IGNORE INTO r31_feedback_receipt(consumer_version,event_id,source_hash,checkpoint_hash,artifact_hash,policy_hash,scope,committed_at) SELECT c.policy_hash||'|R26_CHECKPOINT_RECEIPT_V1',e.event_id,e.source_hash,c.checkpoint_hash,a.artifact_hash,c.policy_hash,c.scope,a.created_at FROM r26_consumption c JOIN r31_feedback_event e ON e.legacy_event_id=c.event_id AND e.kind='DRAW_LABEL_REVEALED' JOIN r26_feedback f ON f.event_id=c.event_id AND f.source_hash=e.source_hash JOIN r26_checkpoint_artifact a ON a.checkpoint_hash=c.checkpoint_hash AND a.trained_through>=e.issue_ordinal WHERE NOT EXISTS(SELECT 1 FROM r31_feedback_receipt r WHERE r.consumer_version=c.policy_hash||'|R26_CHECKPOINT_RECEIPT_V1' AND r.event_id=e.event_id) ORDER BY e.issue_ordinal,c.policy_hash LIMIT ?",new Object[]{limit});
        return changedR31(db);
    }
    private static long consumeFrozenEffectsR31(SQLiteDatabase db,int limit){
        // New consumer identity leaves any legacy aggregate intact instead of laundering it into current evidence.
        final String consumer=FrozenFeedbackProofR335.RESIDUAL_CONSUMER,cursorKey="r335_native_frozen_consumer_v3_after";
        String after=cursorR335(db,cursorKey),last=after,afterEvent="",lastEvent="";
        try(Cursor cursor=db.rawQuery("SELECT state_value FROM "+DbHelper.TABLE_APP_STATE+" WHERE state_key=?",new String[]{cursorKey+"_event"})){if(cursor.moveToFirst()&&cursor.getString(0)!=null&&cursor.getString(0).matches("[0-9a-f]{64}"))afterEvent=cursor.getString(0);}
        lastEvent=afterEvent;java.util.List<String[]> events=new java.util.ArrayList<>();
        try(Cursor rows=db.rawQuery("SELECT e.event_id,e.issue_ordinal,e.source_hash,e.payload,e.issue,e.canonical_hash,e.payload_hash FROM r31_feedback_event e"
                +" WHERE e.kind='FROZEN_RESULT' AND NOT EXISTS(SELECT 1 FROM r31_feedback_receipt r WHERE r.consumer_version=? AND r.event_id=e.event_id)"
                +" ORDER BY CASE WHEN e.issue>? OR(e.issue=? AND e.event_id>?) THEN 0 ELSE 1 END,e.issue,e.event_id LIMIT ?",new String[]{consumer,after,after,afterEvent,String.valueOf(Math.max(1,Math.min(8,limit)))})){
            while(rows.moveToNext())events.add(new String[]{rows.getString(0),rows.getString(1),rows.getString(2),rows.getString(3),rows.getString(4),rows.getString(5),rows.getString(6)});
        }
        long count=0,calibrated=0,applied=0;double brier=0,residual=0;
        try(Cursor prior=db.rawQuery("SELECT events,calibrated_events,brier_sum,residual_sum FROM r31_frozen_feedback_effect WHERE consumer_version=?",new String[]{consumer})){
            if(prior.moveToFirst()){count=prior.getLong(0);calibrated=prior.getLong(1);brier=prior.getDouble(2);residual=prior.getDouble(3);}}
        for(String[] row:events){last=row[4];lastEvent=row[0];FrozenR335 source;
            try(Cursor c=db.rawQuery(FROZEN_SELECT_R335+" AND o.target_issue=? AND s.record_hash=? LIMIT 2",new String[]{row[4],row[5]})){
                if(!c.moveToFirst()){stateR335(db,"r335_native_frozen_last_rejection",last+"|SOURCE_UNAVAILABLE_OR_PIT_REJECTED");continue;}
                try{source=new FrozenR335(c);}catch(IllegalArgumentException invalid){stateR335(db,"r335_native_frozen_last_rejection",last+"|"+invalid.getMessage());continue;}
                if(c.moveToNext()){stateR335(db,"r335_native_frozen_last_rejection",last+"|AMBIGUOUS_ORIGINAL_SOURCE");continue;}
            }
            Object decoded;try{decoded=JsonR27.parse(row[3]);}catch(RuntimeException malformed){Error fatal=FailureDispositionR31.processFatalCause(malformed);if(fatal!=null)throw fatal;stateR335(db,"r335_native_frozen_last_rejection",last+"|PAYLOAD_FORMAT");continue;}
            if(!(decoded instanceof java.util.Map)){stateR335(db,"r335_native_frozen_last_rejection",last+"|PAYLOAD_TYPE");continue;}
            java.util.Map<?,?> payload=(java.util.Map<?,?>)decoded;Object p=payload.get("probability"),hit=payload.get("hit");
            boolean probabilityMatches=source.probability==null?p==null:p instanceof Number&&Double.doubleToLongBits(source.probability)==Double.doubleToLongBits(((Number)p).doubleValue());
            long eventOrdinal;try{eventOrdinal=Long.parseLong(row[1]);}catch(NumberFormatException invalid){stateR335(db,"r335_native_frozen_last_rejection",last+"|ORDINAL_FORMAT");continue;}
            String event=PolicyIdentityR26.sha256("R31_FEEDBACK|FROZEN_RESULT|"+source.issue+'|'+source.source+'|'+source.canonical);
            if(!event.equals(row[0])||!source.source.equals(row[2])||!PolicyIdentityR26.sha256(row[3]).equals(row[6])
                    ||!source.label.equals(payload.get("labelHash"))||!(hit instanceof Number)||((Number)hit).doubleValue()!=source.hit||!probabilityMatches
                    ||eventOrdinal!=TargetIssueResolver.sequenceOrdinalSU1(source.issue)){
                stateR335(db,"r335_native_frozen_last_rejection",last+"|EVENT_PAYLOAD_SOURCE_MISMATCH");continue;}
            count++;applied++;if(source.probability!=null){double delta=source.hit-source.probability;calibrated++;brier+=delta*delta;residual+=delta;}
            String state=PolicyIdentityR26.sha256(consumer+'|'+count+'|'+calibrated+'|'+Double.toHexString(brier)+'|'+Double.toHexString(residual)+'|'+row[0]);long now=System.currentTimeMillis();
            db.execSQL("INSERT OR REPLACE INTO r31_frozen_feedback_effect VALUES(?,?,?,?,?,?,?,?)",new Object[]{consumer,count,calibrated,brier,residual,eventOrdinal,state,now});
            db.execSQL("INSERT INTO r31_feedback_receipt VALUES(?,?,?,?,?,?,?,?)",new Object[]{consumer,row[0],row[2],"",state,"","NUMERIC_RESEARCH_RESIDUAL_NOT_MODEL_TRAINING_OR_QUALIFICATION",now});
        }
        stateR335(db,cursorKey,last);stateR335(db,cursorKey+"_event",lastEvent);return applied;
    }
    private static long changedR31(SQLiteDatabase db){try(Cursor row=db.rawQuery("SELECT changes()",null)){return row.moveToFirst()?row.getLong(0):0;}}
    private static boolean confirmedDrawR31(SQLiteDatabase db,Models.Draw draw){
        try(Cursor row=db.rawQuery("SELECT status,canonical_draw_hash FROM "+DbHelper.TABLE_R811_DRAW_CANONICAL+" WHERE target_issue=?",new String[]{draw.issue})){
            return row.moveToFirst()&&"CONFIRMED_CANONICAL_DRAW".equals(row.getString(0))&&(DrawHashR36.sha256V2(draw).equals(row.getString(1))||DrawHashR36.sha256(draw).equals(row.getString(1)));
        }
    }

    /** Same original producer rows and pre-draw proof as the residual consumer,
     * without the producer's queue writes or a re-evaluation of current eligibility. */
    public static String residualReceiptR24(SQLiteDatabase db,String target,String draw,String canonical,int hit){
        FrozenR335 source;
        try(Cursor c=db.rawQuery(FROZEN_SELECT_R335+" AND o.target_issue=? LIMIT 2",new String[]{target})){
            if(!c.moveToFirst())return "MISSING_OOS_FEEDBACK_SOURCE";
            source=new FrozenR335(c);
            if(c.moveToNext()||!source.canonical.equals(canonical)||!source.source.equals(draw)||source.hit!=hit)
                return "FEEDBACK_SOURCE_CONFLICT";
        }
        String id=PolicyIdentityR26.sha256("R31_FEEDBACK|FROZEN_RESULT|"+target+'|'+draw+'|'+canonical);
        java.util.Map<String,Object> form=new java.util.LinkedHashMap<>();
        form.put("labelHash",source.label);form.put("probability",source.probability);form.put("hit",source.hit);
        form.put("role","MAINLINE_FROZEN_OBSERVATION");form.put("evidenceUse","RESIDUAL_DIAGNOSTICS_NOT_QUALIFICATION");
        String raw=JsonR27.write(form);
        try(Cursor c=db.rawQuery("SELECT e.event_id,e.source_hash,e.canonical_hash,e.issue_ordinal,e.payload,e.payload_hash,"+
                "r.artifact_hash,r.committed_at,r.scope,e.created_at FROM r31_feedback_event e LEFT JOIN r31_feedback_receipt r"+
                " ON r.event_id=e.event_id AND r.source_hash=e.source_hash AND r.consumer_version=?"+
                " WHERE e.kind='FROZEN_RESULT' AND e.issue=? AND e.canonical_hash=? LIMIT 2",
                new String[]{FrozenFeedbackProofR335.RESIDUAL_CONSUMER,target,canonical})){
            if(!c.moveToFirst())return "MISSING_FEEDBACK_EVENT";
            if(!id.equals(c.getString(0))||!draw.equals(c.getString(1))||!canonical.equals(c.getString(2))||
                    c.getLong(3)!=TargetIssueResolver.sequenceOrdinalSU1(target)||!raw.equals(c.getString(4))||
                    !PolicyIdentityR26.sha256(raw).equals(c.getString(5)))return "FEEDBACK_EVENT_CONFLICT";
            if(c.isNull(6))return "AWAITING_RESIDUAL_CONSUMER";
            String artifact=c.getString(6);
            if(!artifact.matches("[a-f0-9]{64}")||c.getLong(7)<c.getLong(9)||c.getLong(9)<source.settled||
                    !"NUMERIC_RESEARCH_RESIDUAL_NOT_MODEL_TRAINING_OR_QUALIFICATION".equals(c.getString(8))||c.moveToNext())
                return "FEEDBACK_RECEIPT_CONFLICT";
            return artifact;
        }
    }
}
