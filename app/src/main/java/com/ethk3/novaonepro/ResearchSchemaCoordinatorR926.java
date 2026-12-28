package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;

/**
 * R926 bounded Research schema scheduler.  Live pressure may defer a step briefly, but cannot starve
 * Research forever: after MAX_DEFER_MS the next call performs exactly one small idempotent step.
 */
public final class ResearchSchemaCoordinatorR926 {
    private static final long MAX_DEFER_MS = 15000L;
    private static final Object LOCK = new Object();
    private static volatile long firstRequestedAt;
    private static volatile String state = "NOT_STARTED";
    private static volatile String cursor = "";
    private static volatile String error = "";
    // The hint is valid only on the same database while its schema and external-commit versions agree.
    // It cannot publish domain readiness; the original full verifier still owns that transition.
    private static java.lang.ref.WeakReference<SQLiteDatabase> strategyDatabase = new java.lang.ref.WeakReference<>(null);
    private static long strategyVersion = -1;
    private static Throwable failureCause; // guarded by LOCK, copied into the invocation result

    private ResearchSchemaCoordinatorR926() {}

    /** Startup prerequisite for the existing bundle pointer-CAS; never marks the whole Research domain ready.
     * DbStore invokes this after Critical is available, before any request can enter the bundle loader. */
    public static void ensureRuntimeBundlePrerequisitesR31(final DatabaseCoordinator owner) {
        if(owner==null)throw new IllegalArgumentException("R31_PLATFORM_SCHEMA_OWNER_REQUIRED");
        SQLiteDatabase readable=owner.readable();
        if(ResearchPlatformStoreR929.schemaReadyReadOnlyR31(readable))return;
        // Resolve the cold runtime class outside the migration's writer budget.
        // The coordinator still checks the fence again under the lock.
        com.ethk3.novaonepro.strategyv2.RuntimeCoordinatorR26.checkThreadFence(readable);
        for(int attempt=0;attempt<2;attempt++){
            try{
                owner.runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                        DatabaseCoordinator.WriteClass.MIGRATION,"R929_PLATFORM_SCHEMA"),db->{
                    SchemaDomainCoordinatorR926.migrateR31PlatformPrerequisites(db);
                    ResearchPlatformStoreR929.requireSchemaReadOnlyR31(db);
                    return Boolean.TRUE;
                });
                break;
            }catch(DatabaseCoordinator.WriteRejectedR31 failure){
                if(attempt!=0||!retryColdAdmissionR24(failure)||Thread.currentThread().isInterrupted()
                        ||readable.inTransaction())throw failure;
                if(ResearchPlatformStoreR929.schemaReadyReadOnlyR31(readable))break;
            }
        }
        ResearchPlatformStoreR929.requireSchemaReadOnlyR31(readable);
    }

    static boolean retryColdAdmissionR24(DatabaseCoordinator.WriteRejectedR31 failure){
        return "R929_PLATFORM_SCHEMA".equals(failure.operation)&&"BEFORE_SQL".equals(failure.phase)
                &&"TEMP_TIMEOUT".equals(failure.category)
                &&failure.commitOutcome==DatabaseCoordinator.CommitOutcome.ROLLED_BACK;
    }

    /** Result belongs to this invocation, even if another writer finishes before it returns. */
    public static final class StepResult {
        public final boolean ready, enteredWriter;
        public final String status, detail;
        public final Throwable cause;
        StepResult(boolean ready, boolean enteredWriter, String status, String detail, Throwable cause) {
            this.ready=ready; this.enteredWriter=enteredWriter; this.status=status;
            this.detail=detail; this.cause=cause;
        }
    }

    public static boolean ensureOneStep(final DatabaseCoordinator owner) {
        return ensureOneStepResult(owner).ready;
    }

    /** SU1's self-contained storage must not wait behind the entire legacy research overlay.
     * The same existing writer commits one statement; this does not stamp the legacy domain READY. */
    public static StepResult ensureStrategyStorageOneStep(final DatabaseCoordinator owner) {
        if(owner==null)return new StepResult(false,false,"WRITER_FAILED","OWNER_REQUIRED",null);
        try{return owner.runAtomicWriteOrThrowF01("R26_STRATEGY_STORAGE_UNIT",db->{
            int before=0;try(android.database.Cursor c=db.rawQuery("PRAGMA schema_version",null)){if(c.moveToFirst())before=c.getInt(0);}
            int unitsBefore=strategyUnits(db);boolean ready=com.ethk3.novaonepro.strategyv2.StrategySchemaSU1.advance(db);
            int after=0;try(android.database.Cursor c=db.rawQuery("PRAGMA schema_version",null)){if(c.moveToFirst())after=c.getInt(0);}
            int unitsAfter=strategyUnits(db);boolean changed=before!=after||unitsBefore!=unitsAfter;
            return new StepResult(ready,true,ready?"STRATEGY_STORAGE_READY":changed?"STRATEGY_UNIT_COMMITTED":"STRATEGY_NO_UNIT_PROGRESS",unitsBefore+"->"+unitsAfter,null);
        });}catch(Exception failure){return new StepResult(false,false,"STRATEGY_STORAGE_FAILED",DatabaseCoordinator.describeCauseChain(failure,1800),failure);}
    }
    private static int strategyUnits(SQLiteDatabase db){
        try(android.database.Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='su1_migration_unit_v2'",null)){if(!c.moveToFirst())return 0;}
        try(android.database.Cursor c=db.rawQuery("SELECT count(*) FROM su1_migration_unit_v2",null)){return c.moveToFirst()?c.getInt(0):0;}
    }

    public static StepResult ensureOneStepResult(final DatabaseCoordinator owner) {
        if (owner == null) return new StepResult(false,false,"WRITER_FAILED","OWNER_REQUIRED",null);
        final boolean[] entered = {false};
        try {
            DbStore.drainBeforeSchemaStepR24(owner);
            return owner.runWriteOrThrowF01("R958_RESEARCH_SCHEMA_STEP",new DatabaseCoordinator.WriteCallable<StepResult>() {
                public StepResult call(SQLiteDatabase db) {
                    entered[0]=true;
                    synchronized (LOCK) {
                        boolean ready;
                        failureCause=null;
                        try { ready=advance(db); }
                        catch (ResearchWorkBudgetR927.Yield yielded) { throw yielded; }
                        catch (RuntimeResourceAuditR927.BudgetExceeded yielded) { throw yielded; }
                        catch (Exception failure) {
                            state="FAILED"; failureCause=failure; error=DatabaseCoordinator.describeCauseChain(failure,1800);
                            owner.publishResearchSchemaResultR80(false, error);
                            return new StepResult(false,true,state,error,failure);
                        }
                        // Publish while still owning the existing writer, never after its release.
                        // A delayed acquisition failure cannot demote another call's verified READY.
                        owner.publishResearchSchemaResultR80(ready, error);
                        return new StepResult(ready,true,state,error,failureCause);
                    }
                }
            });
        } catch (ResearchWorkBudgetR927.Yield yielded) { throw yielded; }
        catch (RuntimeResourceAuditR927.BudgetExceeded yielded) { throw yielded; }
        catch (Exception failure) {
            if (failure instanceof IllegalStateException
                    && "CP3_DB_WRITE_ON_MAIN_THREAD".equals(failure.getMessage()))
                throw (IllegalStateException)failure;
            String detail=DatabaseCoordinator.describeCauseChain(failure,1800);
            boolean busy=detail.contains("CP3_DB_BUSY_DEADLINE") || detail.contains("InterruptedException");
            // Do not publish outside the writer. Entry and the F01 cause belong to this call,
            // including the uncommon case of a failure after its callback began.
            return new StepResult(false,entered[0],busy?"WRITER_BUSY":"WRITER_FAILED",detail,failure);
        }
    }

    private static boolean advance(SQLiteDatabase db) {
        synchronized (LOCK) {
            if (strategyDatabase.get() == db && com.ethk3.novaonepro.strategyv2.StrategySchemaSU1.STEP.equals(cursor)
                    && !RealtimePressureGateR811.isUnderPressure() && strategyVersion == databaseVersion(db)) {
                if (!advanceDomainStrategy(db)) return false;
            }
            SchemaDomainCoordinatorR926.Contract contract = SchemaDomainCoordinatorR926.researchContract();
            String seal=SchemaDomainCoordinatorR926.matchReason(db,contract);
            boolean priorDomainReady=seal.startsWith("MATCH")||("FINGERPRINT_MISMATCH".equals(seal)
                    && SchemaDomainCoordinatorR926.recoverResearchSealR24(db,contract));
            if (priorDomainReady && extensionReady(db) && "VERIFY".equals(nextAdditiveStep(db))) {
                state = "READY"; cursor = "COMPLETE"; error = ""; failureCause=null; return true;
            }
            long now = System.currentTimeMillis();
            if (firstRequestedAt <= 0L) firstRequestedAt = now;
            boolean pressure = RealtimePressureGateR811.isUnderPressure();
            if (pressure && now - firstRequestedAt < MAX_DEFER_MS) {
                state = "WAITING_FOR_BOUNDED_SLOT"; error=""; failureCause=null;
                cursor = nextStep(db, contract);
                if (!priorDomainReady) SchemaDomainCoordinatorR926.markState(db, contract, state, cursor, "LIVE_PRESSURE");
                return false;
            }
            try {
                state = "INITIALIZING"; error = ""; failureCause=null;
                if (priorDomainReady) {
                    // A valid core seal can precede the complete R952 extension.
                    // Keep the original sole migration owner and its durable child
                    // receipts; commit one original unit and its refreshed core seal
                    // together. Publish readiness only after the committed extension
                    // predicate succeeds on the next callback.
                    if (!extensionReady(db)) {
                        cursor = "R952_EXTENSION";
                        if (advanceExtensionOneStep(db, contract, true))
                            SchemaDomainCoordinatorR926.runStep(db, contract, "R952_EXTENSION", x -> {});
                        return false;
                    }
                    // Preserve the prior READY baseline and its completed journals. Exactly one
                    // additive helper commits per writer callback; its DDL, journal and updated
                    // baseline fingerprint commit together, so restart never replays old units.
                    cursor = nextAdditiveStep(db);
                    if (com.ethk3.novaonepro.strategyv2.StrategySchemaSU1.STEP.equals(cursor)
                            && !advanceDomainStrategy(db)) return false;
                    if(waitForBlobScanR35(cursor))return false;
                    installAdditiveStep(db, contract, cursor, true);
                    String remaining=nextAdditiveStep(db);
                    if (!"VERIFY".equals(remaining)) {
                        state="INITIALIZING"; cursor=remaining; error=""; return false;
                    }
                    state="READY";cursor="COMPLETE";error="";return true;
                }
                SchemaDomainCoordinatorR926.prepareRepairIfDrift(db, contract);
                String step = nextStep(db, contract);
                cursor = step;
                boolean registryStep = "R906_RESEARCH_R64_VERIFIED".equals(step);
                boolean extensionStep = "R952_EXTENSION".equals(step);
                if ((!registryStep && !extensionStep) || !SchemaDomainCoordinatorR926.hasResearchProgressStamp(db, contract, step)) {
                    SchemaDomainCoordinatorR926.markState(db, contract, state, cursor, "");
                    // Commit the starting catalogue separately. Child DDL and its journal own the next writer turn.
                    if (registryStep || extensionStep) return false;
                }
                if ("VERIFY".equals(step)) {
                    // Final verification has its own writer callback. Do not append the
                    // complete integrity/readiness scan to the last DDL installation unit.
                    R811SchemaIntegrityVerifier.Report report = R811SchemaIntegrityVerifier.verifyResearch(db);
                    if (!report.passed) throw new IllegalStateException("R926_RESEARCH_INTEGRITY:" + report.detail);
                    SchemaDomainCoordinatorR926.verifyAndStamp(db, contract);
                    state = "READY"; cursor = "COMPLETE"; error = ""; failureCause=null; return true;
                } else if ("R811_RESEARCH".equals(step)) {
                    SchemaDomainCoordinatorR926.runStep(db, contract, step,
                            new SchemaDomainCoordinatorR926.Step() { public void run(SQLiteDatabase x) { DbHelper.ensureR811ResearchSchema(x); }});
                } else if ("R815_RESEARCH".equals(step)) {
                    SchemaDomainCoordinatorR926.runStep(db, contract, step,
                            new SchemaDomainCoordinatorR926.Step() { public void run(SQLiteDatabase x) { DbHelper.ensureR815ResearchSchema(x); }});
                } else if (registryStep) {
                    int preparedAttempt = SchemaDomainCoordinatorR926.preparedResearchAttempt(db, contract, step);
                    if (preparedAttempt == 0) {
                        if (DbHelper.prepareExistingGenomeColumn(db) && DbHelper.prepareResearchObjectsR906(db)
                                && AssetGenesisEngineR915.prepareRegistrySlice(db))
                            SchemaDomainCoordinatorR926.prepareResearchStep(db, contract, step);
                        // Capture the actual catalog after the durable unit. Paying for this scan
                        // before each unit can consume the whole slice without installing one row.
                        SchemaDomainCoordinatorR926.markState(db, contract, state, cursor, "");
                        return false;
                    }
                    SchemaDomainCoordinatorR926.finishStartedStep(db, contract, step,
                            x -> DbHelper.ensureR906ResearchSchema(x, true), preparedAttempt);
                } else if ("R925_RESEARCH".equals(step)) {
                    SchemaDomainCoordinatorR926.runStep(db, contract, step,
                            new SchemaDomainCoordinatorR926.Step() { public void run(SQLiteDatabase x) { SchemaRevisionR925.ensureResearchTables(x); }});
                } else if ("R932_UNIFIED".equals(step)) {
                    SchemaDomainCoordinatorR926.runStep(db, contract, step,
                            new SchemaDomainCoordinatorR926.Step() { public void run(SQLiteDatabase x) { ensureUnifiedResearchSchema(x); }});
                } else if ("R952_EXTENSION".equals(step)) {
                    // Each child DDL unit commits independently. A completed child survives a
                    // later preemption; one callback never holds the writer for the entire overlay.
                    if (!advanceExtensionOneStep(db, contract, false))
                        return false;
                    SchemaDomainCoordinatorR926.runStep(db, contract, step, x -> {});
                } else if (isAdditiveStep(step)) {
                    if (com.ethk3.novaonepro.strategyv2.StrategySchemaSU1.STEP.equals(step)
                            && !advanceDomainStrategy(db)) return false;
                    if(waitForBlobScanR35(step))return false;
                    installAdditiveStep(db, contract, step, false);
                }
                String remaining = nextStep(db, contract);
                if ("VERIFY".equals(remaining)) {
                    state = "INITIALIZING"; cursor = "VERIFY"; return false;
                }
                state = "INITIALIZING"; cursor = remaining; return false;
            } catch (ResearchWorkBudgetR927.Yield yielded) {
                throw yielded;
            } catch (RuntimeResourceAuditR927.BudgetExceeded yielded) {
                throw yielded;
            } catch (Exception failure) {
                state = "FAILED";
                failureCause=failure;
                error = DatabaseCoordinator.describeCauseChain(failure, 1800);
                if (!priorDomainReady) SchemaDomainCoordinatorR926.markState(db, contract, state, cursor, error);
                return false;
            }
        }
    }

    private static long databaseVersion(SQLiteDatabase db) {
        try (android.database.Cursor schema = db.rawQuery("PRAGMA schema_version", null);
             android.database.Cursor data = db.rawQuery("PRAGMA data_version", null)) {
            if (!schema.moveToFirst() || !data.moveToFirst()) return -1;
            return (schema.getLong(0) << 32) | (data.getLong(0) & 0xffffffffL);
        }
    }

    private static boolean advanceDomainStrategy(SQLiteDatabase db) {
        strategyDatabase.clear();
        boolean ready = com.ethk3.novaonepro.strategyv2.StrategySchemaSU1.advance(db);
        if (!ready) {
            strategyVersion = databaseVersion(db);
            if (strategyVersion != -1) strategyDatabase = new java.lang.ref.WeakReference<>(db);
        }
        return ready;
    }

    private static boolean advanceExtensionOneStep(SQLiteDatabase db,
            SchemaDomainCoordinatorR926.Contract contract,boolean preserveCoreReady) {
        boolean complete=false;
        db.beginTransaction();
        try {
            String[] definitions=com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.criticalSourceAttachmentsR3251();
            String[] replacements=com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.criticalReplacementDefinitionsR3251();
            if(SchemaDomainCoordinatorR926.prepareExtensionInspection(db,definitions,replacements)) {
                complete=com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.advanceR64(db,
                        unit -> SchemaDomainCoordinatorR926.installInspectedAttachments(db,definitions,unit));
                if(preserveCoreReady)SchemaDomainCoordinatorR926.verifyAndStamp(db,contract);
            }
            db.setTransactionSuccessful();
        } catch (SchemaDomainCoordinatorR926.ChangedExtensionPreimage changed) {
            // No success mark: roll back the child DDL, its journal and all seals together.
            return false;
        } finally { db.endTransaction(); }
        return complete;
    }

    /** Read durable completion outside a transaction; the R952 transaction cache is
     * intentionally unavailable here and cannot serve as a startup predicate. */
    private static boolean extensionReady(SQLiteDatabase db) {
        return SchemaDomainCoordinatorR926.stepComplete(db,
                SchemaDomainCoordinatorR926.researchContract(), "R952_EXTENSION")
                && SchemaDomainCoordinatorR926.stepComplete(db,SchemaDomainCoordinatorR926.researchContract(),
                        FeedbackCursorR24.INDEX_STEP)
                && FeedbackCursorR24.exactIndexes(db)
                && SchemaDomainCoordinatorR926.stepComplete(db,SchemaDomainCoordinatorR926.researchContract(),
                        com.ethk3.novaonepro.r952.FeatureProofR24.LIFETIME_STEP)
                && com.ethk3.novaonepro.r952.FeatureProofR24.exactLifetime(db)
                && SchemaDomainCoordinatorR926.stepComplete(db,SchemaDomainCoordinatorR926.researchContract(),
                        com.ethk3.novaonepro.r952.WindowClockR24.STEP)
                && com.ethk3.novaonepro.r952.WindowClockR24.exact(db)
                && SchemaDomainCoordinatorR926.stepComplete(db,SchemaDomainCoordinatorR926.researchContract(),
                        com.ethk3.novaonepro.r952.TaskBirthR24.STEP)
                && com.ethk3.novaonepro.r952.TaskBirthR24.exact(db)
                && com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.readyOrderR79(db)
                && ChampionProbabilityEvidenceR82.installed(db)
                && com.ethk3.novaonepro.r952.TrainingRecoveryR343.installed(db)
                && com.ethk3.novaonepro.r952.RollingLearnerR343.installed(db)
                && com.ethk3.novaonepro.r952.RollingFrozenPublisherR343.installed(db);
    }

    public static boolean ensureToReady(DatabaseCoordinator owner, int maxSteps) {
        int limit = Math.max(1, Math.min(8, maxSteps));
        for (int i = 0; i < limit; i++) {
            StepResult result=ensureOneStepResult(owner);
            if (result.ready) return true;
            if ("WAITING_FOR_BOUNDED_SLOT".equals(result.status) || !result.enteredWriter) break;
        }
        return false;
    }

    public static String summary() { return state + "|cursor=" + cursor + "|error=" + error; }

    private static String nextStep(SQLiteDatabase db, SchemaDomainCoordinatorR926.Contract c) {
        String[] ordered={"R811_RESEARCH","R815_RESEARCH","R906_RESEARCH_R64_VERIFIED",
                "R925_RESEARCH","R932_UNIFIED","R952_EXTENSION"};
        SchemaDomainCoordinatorR926.ensureInfrastructure(db);
        java.util.Set<String> completed=new java.util.HashSet<>();
        try(android.database.Cursor rows=db.rawQuery("SELECT step_id FROM "+SchemaDomainCoordinatorR926.TABLE_JOURNAL
                +" WHERE domain=? AND revision=? AND status='COMPLETED' AND step_id IN (?,?,?,?,?,?)",
                new String[]{c.domain,String.valueOf(c.revision),ordered[0],ordered[1],ordered[2],ordered[3],ordered[4],ordered[5]})){
            while(rows.moveToNext())completed.add(rows.getString(0));
        }
        for(String id:ordered)if(!completed.contains(id))return id;
        return nextAdditiveStep(db);
    }

    // Keep both original capacity queries index-only. Payloads remain in
    // su1_blob, and every decision still sums the current rows in SQLite.
    private static final String BLOB_USAGE_STEP="R35_SU1_BLOB_USAGE_V1";
    private static final String BLOB_USAGE_DDL="CREATE INDEX IF NOT EXISTS r35_su1_blob_usage ON su1_blob(storage_state,byte_count)";
    private static boolean blobUsageReadyR35(SQLiteDatabase db) {
        try(android.database.Cursor c=db.rawQuery("SELECT 1 FROM main.sqlite_master WHERE name='r35_su1_blob_usage'",null)){
            if(!c.moveToFirst())return false;
        }
        SchemaDomainCoordinatorR926.requireExactR31Definitions(db,BLOB_USAGE_STEP,new String[]{BLOB_USAGE_DDL});
        return SchemaDomainCoordinatorR926.stepComplete(db,SchemaDomainCoordinatorR926.researchContract(),BLOB_USAGE_STEP);
    }

    private static boolean waitForBlobScanR35(String step){
        if(!BLOB_USAGE_STEP.equals(step)||!AutoFetchService.hasLiveCalendarR35()
                ||AutoFetchService.historyDelayR35(TimeSourceR811.wallNowMs())==0L)return false;
        state="WAITING_FOR_BOUNDED_SLOT";cursor=step;error="";failureCause=null;
        return true;
    }

    private static boolean isAdditiveStep(String step) {
        return "R79_MATRIX_READY_ORDER_V1".equals(step) || "R79_LEGACY_ORIGINAL_PROOF_V1".equals(step)
                || "R80_BOUND_ATOM_ORIGINAL_INPUT_V1".equals(step) || "R80_MULTI_HORIZON_PROBE_V1".equals(step)
                || com.ethk3.novaonepro.r952.LongScaleSummaryR80.SCHEMA_STEP.equals(step)
                || com.ethk3.novaonepro.r952.LongCandidateLifecycleR81.SCHEMA_STEP.equals(step)
                || com.ethk3.novaonepro.strategyv2.StrategySchemaSU1.STEP.equals(step) || BLOB_USAGE_STEP.equals(step);
    }

    private static void installAdditiveStep(SQLiteDatabase db, SchemaDomainCoordinatorR926.Contract contract,
                                            String step, boolean preserveReady) throws Exception {
        ResearchWorkBudgetR927.checkpoint();
        // Android nested transaction failure also marks an enclosing writer rollback-only.
        // A caller cannot accidentally commit partial additive DDL after a false result.
        db.beginTransaction();
        // SQLITE_FULL or RAISE(ROLLBACK) can end the native transaction
        // before Android releases its session. Pop the session exactly once.
        // A second rollback error must remain suppressed on the first cause;
        // a commit failure with no earlier error must still propagate.
        try (AutoCloseable end = db::endTransaction) {
            // Only the selected additive receipt may be re-armed; previous revisions stay intact.
            db.execSQL("UPDATE " + SchemaDomainCoordinatorR926.TABLE_JOURNAL
                    + " SET status='REPAIR_REQUIRED',error_code='ADDITIVE_OBJECT_NOT_READY'"
                    + " WHERE domain=? AND revision=? AND step_id=? AND status='COMPLETED'",
                    new Object[]{contract.domain, contract.revision, step});
            if ("R79_MATRIX_READY_ORDER_V1".equals(step)) {
                com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.ensureReadyOrderR79(db);
            } else {
                SchemaDomainCoordinatorR926.runStep(db, contract, step, x -> {
                    if ("R79_LEGACY_ORIGINAL_PROOF_V1".equals(step)) {
                        LegacySettlementProofR79.schema(x);
                        if (!LegacySettlementProofR79.ready(x)) throw new IllegalStateException("LEGACY_SCHEMA_NOT_READY");
                    } else if ("R80_BOUND_ATOM_ORIGINAL_INPUT_V1".equals(step)) {
                        com.ethk3.novaonepro.r952.BoundAtomLifecycleR80.schemaR80(x);
                        if (!com.ethk3.novaonepro.r952.BoundAtomLifecycleR80.readyR80(x)) throw new IllegalStateException("BOUND_SCHEMA_NOT_READY");
                    } else if ("R80_MULTI_HORIZON_PROBE_V1".equals(step)) {
                        MultiHorizonProbeR80.schemaR80(x);
                        if (!MultiHorizonProbeR80.readyR80(x)) throw new IllegalStateException("PROBE_SCHEMA_NOT_READY");
                    } else if (com.ethk3.novaonepro.r952.LongScaleSummaryR80.SCHEMA_STEP.equals(step)) {
                        // The original long-summary owner adds two R81 source guards
                        // to Critical draws. Keep their DDL and the refreshed seal
                        // in this same original additive-owner transaction.
                        SchemaDomainCoordinatorR926.migrateR3251ResearchAttachments(x,
                                com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.criticalSourceAttachmentsR3251(),
                                com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.criticalReplacementDefinitionsR3251(),
                                com.ethk3.novaonepro.r952.LongScaleSummaryR80::schema);
                        if (!com.ethk3.novaonepro.r952.LongScaleSummaryR80.ready(x)) throw new IllegalStateException("LONG_SCHEMA_NOT_READY");
                    } else if (com.ethk3.novaonepro.r952.LongCandidateLifecycleR81.SCHEMA_STEP.equals(step)) {
                        com.ethk3.novaonepro.r952.LongCandidateLifecycleR81.schema(x);
                        if (!com.ethk3.novaonepro.r952.LongCandidateLifecycleR81.ready(x)) throw new IllegalStateException("LONG_REGISTRATION_SCHEMA_NOT_READY");
                    } else if (com.ethk3.novaonepro.strategyv2.StrategySchemaSU1.STEP.equals(step)) {
                        if (!com.ethk3.novaonepro.strategyv2.StrategySchemaSU1.ready(x)) throw new IllegalStateException("SU1_SCHEMA_NOT_READY");
                    } else if(BLOB_USAGE_STEP.equals(step)){
                        x.execSQL(BLOB_USAGE_DDL);
                        SchemaDomainCoordinatorR926.requireExactR31Definitions(x,step,new String[]{BLOB_USAGE_DDL});
                    } else throw new IllegalStateException("UNKNOWN_ADDITIVE_STEP:" + step);
                });
            }
            if (preserveReady) SchemaDomainCoordinatorR926.verifyAndStamp(db, contract);
            db.setTransactionSuccessful();
        }
    }

    // A domain repair can re-arm a receipt without removing its DDL. The
    // object predicate alone must not publish READY in that case. Resolve
    // current receipts in dependency order, one original installer at a time.
    private static final String[] ADDITIVE = {
        "R79_LEGACY_ORIGINAL_PROOF_V1", "R80_BOUND_ATOM_ORIGINAL_INPUT_V1",
        "R80_MULTI_HORIZON_PROBE_V1", com.ethk3.novaonepro.r952.LongScaleSummaryR80.SCHEMA_STEP,
        com.ethk3.novaonepro.r952.LongCandidateLifecycleR81.SCHEMA_STEP,
        com.ethk3.novaonepro.strategyv2.StrategySchemaSU1.STEP, BLOB_USAGE_STEP
    };

    private static java.util.Set<String> unfinishedAdditions(SQLiteDatabase db) {
        SchemaDomainCoordinatorR926.Contract c=SchemaDomainCoordinatorR926.researchContract();
        String[] args=new String[ADDITIVE.length+2];
        args[0]=c.domain;args[1]=String.valueOf(c.revision);
        System.arraycopy(ADDITIVE,0,args,2,ADDITIVE.length);
        java.util.Set<String> pending=new java.util.HashSet<>();
        try(android.database.Cursor rows=db.rawQuery("SELECT step_id FROM "+SchemaDomainCoordinatorR926.TABLE_JOURNAL
                +" WHERE domain=? AND revision=? AND step_id IN ("+String.join(",",java.util.Collections.nCopies(ADDITIVE.length,"?"))+") AND status<>'COMPLETED'",args)){
            while(rows.moveToNext())pending.add(rows.getString(0));
        }
        return pending;
    }

    private static String nextAdditiveStep(SQLiteDatabase db) {
        if (!com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952.readyOrderR79(db)) return "R79_MATRIX_READY_ORDER_V1";
        java.util.Set<String> pending=unfinishedAdditions(db);
        // An older installation can have every R79 object but the pre-fence
        // Critical seal. Route it through the exact preimage migration before
        // SU1 attempts its own authenticated draw-clock delta.
        if (pending.contains(ADDITIVE[0]) || !LegacySettlementProofR79.ready(db)
                || !SchemaDomainCoordinatorR926.matches(db,SchemaDomainCoordinatorR926.criticalContract())) return ADDITIVE[0];
        if (pending.contains(ADDITIVE[1]) || !com.ethk3.novaonepro.r952.BoundAtomLifecycleR80.readyR80(db)) return ADDITIVE[1];
        if (pending.contains(ADDITIVE[2]) || !MultiHorizonProbeR80.readyR80(db)) return ADDITIVE[2];
        if (pending.contains(ADDITIVE[3]) || !com.ethk3.novaonepro.r952.LongScaleSummaryR80.ready(db)) return ADDITIVE[3];
        if (pending.contains(ADDITIVE[4]) || !com.ethk3.novaonepro.r952.LongCandidateLifecycleR81.ready(db)) return ADDITIVE[4];
        if (pending.contains(ADDITIVE[5]) || !com.ethk3.novaonepro.strategyv2.StrategySchemaSU1.ready(db)) return ADDITIVE[5];
        if(pending.contains(BLOB_USAGE_STEP)||!blobUsageReadyR35(db))return BLOB_USAGE_STEP;
        return "VERIFY";
    }

    private static void ensureUnifiedResearchSchema(SQLiteDatabase db) {
        TransactionSchemaCacheR941.Scope scope = TransactionSchemaCacheR941.enter(db);
        try {
            ResearchPlatformStoreR929.createSchema(db);
            ResearchLifecycleR932.schema(db);
            FixedResearchWindowR932.schema(db);
            AtomCaptureR932.schema(db);
            AtomicToolWorldR943.schema(db);
            StagedResearchRosterR943.schema(db);
            AlgorithmProofRecoveryR948.schema(db);
            // Legacy proof schema has its own additive slice after all base tables exist.
            // These are read before any lazy per-candidate schema call. Omitting them caused
            // R957 to stamp READY while capture/recovery failed on research_schedule_plan_r932.
            GlobalResearchScheduleR932.schema(db);
            ResearchCaptureLedgerR932.schema(db);
            CandidateExecutionAuditR932.schema(db);
            FixedWindowCertificatePublisherR932.schema(db);
            AtomAdmissionAuditR932.schema(db);
            ModuleAblationR932.schema(db);
            DirectedResearchCreationR932.schema(db);
            MolecularToolWorldR947.schema(db);
            CausalResearchFeedbackR947.schema(db);
            DbHelper.installRetentionTriggersR943(db);
        } finally { TransactionSchemaCacheR941.leave(scope); }
    }
}
