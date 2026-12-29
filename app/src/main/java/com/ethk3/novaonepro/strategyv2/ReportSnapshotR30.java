package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Captures every report value in one SELECT read view; chapter formatting never returns to the database.
 * API 35 also exposes an explicit read-only DEFERRED transaction. Older Android uses the SELECT's implicit
 * deferred read transaction. Export's source is already the native BEGIN-pinned, verified read-only copy.
 * No EXCLUSIVE/IMMEDIATE transaction or private platform API is used. */
public final class ReportSnapshotR30 {
    private ReportSnapshotR30() {}
    static final String READ_CLOCK="CAST((julianday('now')-2440587.5)*86400000 AS INTEGER)";
    static final String[] TABLES={CapabilityMeterR24.TABLE,DecisionGapR24.TABLE,ControlRegistryR24.ORIGIN,ControlRegistryR24.ARM,ControlRegistryR24.SCOPE,
            ControlRegistryR24.BAD,PairedFenceR24.TIP,PairedFenceR24.PAGE,PairedFenceR24.DEBT,PairedClosureR24.TABLE,
            "r24_atom_input","r27_atomnet_epoch",TeacherLedgerR24.SOURCE,TeacherLedgerR24.BIND,TeacherLedgerR24.UPDATE,
            TeacherLedgerR24.USE,"r26_checkpoint_receipt","r24_post_retry","research_action_v2","r33_research_input_head","r33_research_applied","r335_s5_refit_original","r335_checkpoint_recovery","r335_checkpoint_recovery_cursor","r335_fault_original","r335_fault_archive_work","r26_candidate","r26_consumption","r26_expert_audit","r26_expert_experiment","r31_startup_checkpoint_source","r31_startup_checkpoint_receipt","r31_gap_reference_batch","r31_gap_reference_item","r31_gap_reference_permit","r31_gap_reference_original","r31_mainline_freeze","r31_keep_row_retirement","r31_gc_checkpoint_scratch","r31_keep_cutover","r31_keep_retire_permit","r31_keep_mismatch_original","r31_keep_mismatch_permit","r31_gc_publication","r31_keep_checkpoint","r31_keep_original","r31_gc_artifact","r31_gc_edge","r31_gc_pin","r31_gc_receipt","r31_gc_status","r31_hypothesis_registry","r31_hypothesis_binding","r31_hypothesis_select","r31_hypothesis_outcome","r31_hypothesis_quota","r31_atomnet_publication","r30_atomnet_forecast","r31_history_import_run","r31_history_import_row","r31_atom_score_visible","r31_molecule_visible","r31_atom_contribution_visible","r31_atom_result_run","r31_atom_result_chunk","r31_atom_result_active","r31_feedback_event","r31_feedback_receipt","r31_frozen_feedback_effect","r31_fetch_timing","r31_commit_receipt","r31_task_lease","r31_recovery_clock","r31_runtime_fault","r31_task_control","r31_task_observation","r31_telemetry_counter","r29_gate_v2","r29_qual_calendar","r30r1_task_progress","r30r1_analysis_run","r30r1_research_measure","r30r1_proposal","r30r1_consume","r30r1_chart_cache","trades","r952_research_outbox","r30_research_chart_frame","draws","r27_history_import","r26_task","r26_progress","r26_work_total","r26_capability","r26_capability_source","r26_live_model","r26_evolution","r26_cohort","r26_certificate_revocation","r27_policy","r27_lineage","r30_behavior_dup","r27_generation","r27_evolution_cursor","r27_replay_dataset","r27_replay_score","r27_live_shadow","r27_live_frozen","r27_eprocess","r27_certificate","r27_calibration","r27_atom_score","r27_molecule","r27_expert_proposal","r27_ablation","r27_chart_cache","r27_legacy_export","r27_opportunity","r27_semantic_fingerprint","r27_abi_continuity","r29_qual_receipt","r29_qual_conflict","r29_qual_cursor","r29_qual_rebuild","r29_pending_draw","r29_model_checkpoint","r30_frozen_confirm","r30_confirm_read","r30_writer_hold","r30_issue_timeline","r30_pit_violation","r30_atom_contribution","r30_model_artifact","r30_model_surface","r30_model_call","r30_decision_explain","r30_decision_mismatch","r30_certificate_revocation_event","r30_revoked_policy","r30_revoked_certificate","r30_live_source_revision","research_matrix_snapshot_r930","su2_matrix_snapshot","su2_live_decision","su2_certificate","su2_mainline_choice","su2_storage_budget","su2_track_block","su2_diag_snapshot","su2_diag_state","su1_model_ablation","r30_retention_archive_index","r30_retention_run","r30_retention_file_action"};
    static final class Table {
        final String name;final LinkedHashMap<String,String> columns=new LinkedHashMap<>();final List<String> pk=new ArrayList<>();boolean withoutRowid,view;
        Table(String name){this.name=name;}
    }
    static final class Cell {String key,sql;boolean numeric;String table;int inlineEncodedByteBudget=-1;List<String> fields;Cell(String key,String sql,boolean numeric){this.key=key;this.sql=sql;this.numeric=numeric;}}
    static final class Query {
        final ReportInlineBudgetR343 inlineBudget=new ReportInlineBudgetR343();boolean historyPublicationReadyR31;
        final Map<String,Table> tables;final List<Cell> cells=new ArrayList<>();final List<String> errors;
        Query(Map<String,Table> tables,List<String> errors){this.tables=tables;this.errors=errors;}
        boolean has(String table,String... columns){Table t=tables.get(table);if(t==null)return false;for(String c:columns)if(!t.columns.containsKey(c))return false;return true;}
        void add(String key,String sql,boolean numeric){cells.add(new Cell(key,sql,numeric));}
        java.util.function.Function<String,Long> immutableCounts;
        String countSql(String table){
            Long exact=immutableCounts==null?null:immutableCounts.apply(table);
            return exact==null?"(SELECT count(*) FROM "+id(table)+")":Long.toString(exact);
        }
        void count(String key,String table){add(key,has(table)?countSql(table):"NULL",true);}
        // Queue only the ordinary production rowsets. Allocate before generating the single
        // SELECT, so an empty high-volume table cannot consume all later diagnostic space.
        private static final class PendingRows {
            final String key;
            final int bytes;
            final java.util.function.IntConsumer encode;
            PendingRows(String key,int bytes,java.util.function.IntConsumer encode){
                this.key=key;this.bytes=bytes;this.encode=encode;
            }
        }
        private List<PendingRows> pending;
        void beginRowsets(){pending=new ArrayList<>();}
        void finishRowsets(){
            long outstanding=0;
            for(PendingRows r:pending)outstanding+=r.bytes;
            for(PendingRows r:pending){
                r.encode.accept(inlineBudget.share(r.key,r.bytes,outstanding));
                outstanding-=r.bytes;
            }
            pending=null;
        }
        void rows(String key,String table,String[] wanted,String order,int limit,String where,int maxCell){
            Table t=tables.get(table);if(t==null){add("data:"+key,"NULL",false);return;}
            add("total:"+key,where==null?countSql(table):"(SELECT count(*) FROM "+id(table)+" WHERE "+where+")",true);
            List<String> fields=new ArrayList<>();for(String field:wanted)if(t.columns.containsKey(field)&&!t.columns.get(field).equalsIgnoreCase("BLOB"))fields.add(field);
            for(String pk:t.pk)if(!fields.contains(pk)&&!t.columns.get(pk).equalsIgnoreCase("BLOB"))fields.add(pk);
            for(String field:t.columns.keySet())if((field.endsWith("_hash")||field.endsWith("_sha256"))&&!fields.contains(field)&&!t.columns.get(field).equalsIgnoreCase("BLOB"))fields.add(field);
            if(fields.isEmpty()){add("data:"+key,"NULL",false);return;}
            String relation="evolution".equals(key)?GenerationEvidenceR24.relation(this,fields):id(table);
            StringJoiner encoded=new StringJoiner("||';'||");for(String field:fields){String c=id(field);encoded.add("CASE WHEN "+c+" IS NULL THEN 'N:' WHEN length(CAST("+c+" AS BLOB))>"+maxCell+" THEN 'X:'||length(CAST("+c+" AS BLOB)) WHEN typeof("+c+")='real' THEN 'R:'||hex(printf('%!.17g',"+c+")) ELSE upper(substr(typeof("+c+"),1,1))||':'||hex(CAST("+c+" AS BLOB)) END");}
            int wantedBudget=key.equals("evolution")&&fields.contains("frozen_key")?128*1024:key.equals("tasks")||key.equals("typedTaskProgress")?128*1024:key.equals("runtimeCaches")?64*1024:key.equals("repairFrameIndex")?32*1024:key.startsWith("research")?8*1024:16*1024;
            Cell cell=new Cell("data:"+key,null,false);
            cell.fields=fields;cell.table=table;
            cells.add(cell);
            java.util.function.IntConsumer encode=budget->{
                // The SQL uses ASCII tags, separators and hex. Account for CUT_V1 plus newline.
                int contentBudget=Math.max(0,budget-8);
                String packed="group_concat(encoded,char(10))";
                cell.sql=budget<8?"''":"(SELECT CASE WHEN sum(length(encoded))+count(*)-1>"+budget
                        +" THEN 'CUT_V1:'||char(10)||substr("+packed+",1,"+contentBudget+") ELSE "+packed
                        +" END FROM (SELECT "+encoded+" AS encoded FROM "+relation+(where==null?"":" WHERE "+where)
                        +(order==null?"":" ORDER BY "+order)+" LIMIT "+limit+"))";
                cell.inlineEncodedByteBudget=budget;
            };
            if(pending!=null&&inlineBudget.shareable(key,wantedBudget))
                pending.add(new PendingRows(key,wantedBudget,encode));
            else encode.accept(inlineBudget.take(key,wantedBudget));
        }
        String sql(){StringJoiner out=new StringJoiner(",","SELECT ","");for(int i=0;i<cells.size();i++)out.add(cells.get(i).sql+" AS v"+i);return out.toString();}
    }
    public static ReportR27.R30Input capture(SQLiteDatabase db){return capture(db,null);}
    public static ReportR27.R30Input capture(SQLiteDatabase db,Map<String,Object> source){return capture(db,source,null);}
    public static ReportR27.R30Input capture(SQLiteDatabase db,Map<String,Object> source,android.os.CancellationSignal cancellation){
        return capture(db,source,cancellation,null);
    }
    /** Unfiltered counts taken from this report's immutable catalog. Filtered counts execute their original predicates. */
    public static ReportR27.R30Input capture(SQLiteDatabase db,Map<String,Object> source,android.os.CancellationSignal cancellation,
            java.util.function.Function<String,Long> immutableCounts){
        if(immutableCounts!=null&&!db.isReadOnly())throw new IllegalArgumentException("REPORT_COUNTS_REQUIRE_IMMUTABLE_COPY");
        Map<String,Object> facts=new LinkedHashMap<>(),watermark=new LinkedHashMap<>(),data=new LinkedHashMap<>();List<String> errors=new ArrayList<>();boolean own=false;
        try {
            if(db.inTransaction())throw new IllegalStateException("REPORT_READ_CALLED_IN_EXISTING_TRANSACTION");
            if(Build.VERSION.SDK_INT>=35){db.beginTransactionReadOnly();own=true;}
            watermark.put("readMode",own?"PUBLIC_READ_ONLY_DEFERRED":"IMPLICIT_DEFERRED_SINGLE_SELECT");watermark.put("readOnlyConnection",db.isReadOnly());
            long schema=schema(db),at=System.currentTimeMillis();Map<String,Table> tables=metadata(db);Query q=new Query(tables,errors);
            q.immutableCounts=immutableCounts;
            q.historyPublicationReadyR31=q.has("r27_history_import","issue","ordinal","numbers","status","db_numbers")&&q.has("r31_history_import_run","job_id","status","publish_seq")&&q.has("r31_history_import_row","job_id","issue","ordinal","numbers","status","db_numbers","duplicate_conflicts")&&HistoryImportR27.publicationSchemaReadyReadOnlyR31(db);
            q.add("schemaVersion","(SELECT schema_version FROM pragma_schema_version)",true);
            q.add("factsReadAt",READ_CLOCK,true);
            q.add("latestIssue",q.has("draws","issue","dirty")?"(SELECT max(issue) FROM draws WHERE dirty=0)":"NULL",false);
            for(String name:TABLES){Table t=tables.get(name);q.count("count:"+name,name);String alias=null;if(t!=null&&!t.withoutRowid&&!t.view)for(String candidate:new String[]{"_rowid_","rowid","oid"})if(!t.columns.containsKey(candidate)){alias=candidate;break;}
                q.add("rowid:"+name,alias==null?"NULL":"(SELECT max("+id(alias)+") FROM "+id(name)+")",true);
                if(t!=null&&t.withoutRowid)for(String key:t.pk)q.add("pk:"+name+":"+key,"(SELECT max("+id(key)+") FROM "+id(name)+")",false);
            }
            metrics(q,at,db);rowsets(q);
            q.add("actionAxesR24", q.has("research_action_v2","action_type","operator","protocol_hash")
                ? "(SELECT group_concat(pair,';') FROM (SELECT hex(action_type)||':'||hex(operator)||':'||count(*)||':'||count(distinct protocol_hash) pair FROM research_action_v2 GROUP BY action_type,operator ORDER BY action_type,operator LIMIT 128))":"NULL",false);
            q.add("actionAxisGroupsR24", q.has("research_action_v2","action_type","operator")
                ? "(SELECT count(*) FROM (SELECT 1 FROM research_action_v2 GROUP BY action_type,operator))":"NULL",true);
            CapabilityRuntimeEvidenceR33.register(q);
            CapabilityHistoryR24.register(q);
            Map<String,Object> values=new LinkedHashMap<>();try(Cursor c=cancellation==null?db.rawQuery(q.sql(),null):db.rawQuery(q.sql(),null,cancellation)){
                if(!c.moveToFirst())throw new IllegalStateException("REPORT_SNAPSHOT_ROW_MISSING");
                for(int i=0;i<q.cells.size();i++){Cell cell=q.cells.get(i);Object value=c.isNull(i)?null:cell.numeric?number(c,i):c.getString(i);values.put(cell.key,value);if(cell.fields!=null)data.put(cell.key.substring(5),decode((String)value,cell.table,cell.fields));}
                if(c.moveToNext())throw new IllegalStateException("REPORT_SNAPSHOT_EXPECTED_SINGLE_ROW");
            }
            if(!(values.get("schemaVersion") instanceof Number)||((Number)values.get("schemaVersion")).longValue()!=schema)throw new IllegalStateException("REPORT_SCHEMA_CHANGED_DURING_CAPTURE");
            for(Cell cell:q.cells)if((!cell.key.contains(":")&&!cell.key.equals("modelConsumptionCensus"))||cell.key.startsWith("researchProduced:")||cell.key.startsWith("researchConsumed:"))facts.put(cell.key,values.get(cell.key));
            GenerationEvidenceR24.scope(facts,values.get("data:evolution"));
            StabilityPanelR24.capture(data,values.get(StabilityPanelR24.CELL));
            Object encodedCensus=values.get("modelConsumptionCensus");facts.put("modelConsumptionCensusSha256",encodedCensus instanceof String&&!"OVERSIZE".equals(encodedCensus)?HashingSU1.text((String)encodedCensus):null);long inlineBytes=0;for(Cell cell:q.cells)if(cell.fields!=null&&values.get(cell.key) instanceof String)inlineBytes+=((String)values.get(cell.key)).getBytes(StandardCharsets.UTF_8).length;watermark.put("inlineRowsetEncodedBytes",inlineBytes);watermark.put("modelCensusEncodedBytes",encodedCensus instanceof String?((String)encodedCensus).getBytes(StandardCharsets.UTF_8).length:null);

            matrixObjectsR24(data,values);
            List<Object> rowsetIndexes=new ArrayList<>();for(Cell cell:q.cells)if(cell.fields!=null){String key=cell.key.substring(5);Map<String,Object> index=new LinkedHashMap<>();Object total=values.get("total:"+key);int shown=data.get(key) instanceof List?((List<?>)data.get(key)).size():0;index.put("key",key);index.put("sourceTable",cell.table);index.put("total",total);index.put("shown",shown);index.put("omitted",total instanceof Number?Math.max(0,((Number)total).longValue()-shown):null);index.put("fullOriginal","snapshot.db / catalog/"+cell.table);Object encoded=values.get(cell.key);boolean byteLimited=(encoded instanceof String&&((String)encoded).startsWith("CUT_V1:\n"))||(cell.inlineEncodedByteBudget>=0&&cell.inlineEncodedByteBudget<8&&total instanceof Number&&((Number)total).longValue()>0);index.put("inlineByteBudgetExceeded",byteLimited);index.put("omissionReason",byteLimited?"DISPLAY_BYTE_BUDGET_COMPLETE_ROWS_ONLY_FULL_ORIGINAL_RETAINED":null);index.put("inlineCellsMayBeReferenceOnly",true);index.put("displayIsFullDenominator",!byteLimited&&total instanceof Number&&((Number)total).longValue()==shown);rowsetIndexes.add(index);}data.put("rowsetIndexes",rowsetIndexes);
            Map<String,Object> marks=new LinkedHashMap<>();for(String name:TABLES){Table t=tables.get(name);Map<String,Object> mark=new LinkedHashMap<>();mark.put("available",t!=null);mark.put("rows",values.get("count:"+name));mark.put("maxRowid",values.get("rowid:"+name));mark.put("withoutRowid",t==null?null:t.withoutRowid);mark.put("objectType",t==null?null:t.view?"view":"table");if(t!=null&&t.view)mark.put("rowidReason","VIEW_HAS_NO_STABLE_ROWID");
                if(t!=null&&t.withoutRowid){Map<String,Object> keys=new LinkedHashMap<>();for(String key:t.pk)keys.put(key,values.get("pk:"+name+":"+key));mark.put("maxPrimaryKeyByColumn",keys);mark.put("rowidReason","WITHOUT_ROWID_NOT_APPLICABLE");}marks.put(name,mark);}
            watermark.put("schemaVersion",schema);watermark.put("captureStartedAt",at);watermark.put("factsReadAt",values.get("factsReadAt"));watermark.put("captureFinishedAt",System.currentTimeMillis());watermark.put("latestIssue",values.get("latestIssue"));watermark.put("tables",marks);watermark.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);watermark.put("reportHostModel",Build.MODEL);
            if(source!=null){Map<String,Object> original=new LinkedHashMap<>(source);data.put("previousSuccessfulReport",original.remove("previousSuccessfulReport"));watermark.put("reportJobId",original.remove("reportJobId"));watermark.put("sourceManifest",original);}
            List<CapabilityRegistryR30.Definition> definitions = CapabilityRegistryR30.all();
            facts.put("registeredCapabilities", (long) definitions.size());
            List<Object> capabilities = new ArrayList<>();
            CapabilityHistoryR24 historyR24=new CapabilityHistoryR24(values.get(CapabilityHistoryR24.KEY));
            for (CapabilityRegistryR30.Definition definition : definitions) {
                Map<String,Object> row = new LinkedHashMap<>(definition.json());
                row.put("effective", null);
                row.put("availabilityScope", "CURRENT_REPORT_PROCESS_CODE_BINDINGS; NOT_PERSISTED_RUNTIME_OWNER_BINDINGS");
                row.put("evidenceState", "SEPARATE_PERSISTED_SOURCE_REQUIRED");
                if ("F23".equals(definition.id)) {
                    row.put("teacherProofR24",TeacherReportR24.describe(values));
                    row.put("runtimeRegistrationState", values.get("teacherRegistryState"));
                    row.put("runtimeRegistrationImplementation", values.get("teacherRegistryImplementation"));
                    row.put("runtimeRegistrationAbi", values.get("teacherRegistryAbi"));
                    row.put("runtimeRegistrationLastProgress", values.get("teacherRegistryLastProgress"));
                    row.put("runtimeRegistrationScope", "SAME_SQL_SNAPSHOT_R26_CAPABILITY_F23");
                }
                row.put("measuredR24",historyR24.describe(definition.id));
                capabilities.add(row);
            }
            data.put("capabilities", capabilities);
            data.put("actionAxesEncodingR24","hex(action_type):hex(operator):rows:distinct_protocols; max 128 groups, no CREATE filter");
            data.put("capabilityRuntimeEvidenceR33",CapabilityRuntimeEvidenceR33.captured(values,watermark));
            data.put("capturedFaultSourcesR335",DiagnosisTraceReaderR33.captureSingleSelect(watermark,data,cancellation));
            Object hotCold=source==null?null:source.get("runtimeFaultHotColdR335");
            if(hotCold instanceof Map){
                data.put("runtimeFaultOriginalCoverageR335",hotCold);
                Object originals=((Map<?,?>)hotCold).get("rows");
                if(originals instanceof List)data.put("r31RuntimeFaults",originals);
            }
            else {Map<String,Object> gap=new LinkedHashMap<>();gap.put("scope","HOT_SAMPLE_ONLY; COLD_ORIGINAL_SAMPLE_NOT_SUPPLIED");gap.put("coldOriginalIndex","r335FaultOriginals");data.put("runtimeFaultOriginalCoverageR335",gap);}
            cachedViews(data);
            collectCrossSourceR31(facts,watermark,data);
            timelineViewsR30(data);
            writerOutcomeViewsR31(data);
            confirmationViewsR30(data);data.put("qualificationGapProcessObservation",QualificationGapRepairR30R1.failureObservation());
            Map<String,Object> authority=new LinkedHashMap<>(CertificateGateR27.contract());authority.put("reportOnlyGate",GateV2R29.POLICY);authority.put("reportOnlyGateEnabled",GateV2R29.ENABLED);authority.put("realOwner","DecisionGateEngine");authority.put("settlementOwner","SettlementEngine");data.put("gateAuthority",authority);
            data.put("modelConsumption",ModelConsumptionCensusR30R1.parse(values.get("modelConsumptionCensus") instanceof String?(String)values.get("modelConsumptionCensus"):null));
            long taskCalendar=-1;try{if(values.get("latestIssue") instanceof String)taskCalendar=TargetIssueResolver.sequenceOrdinalSU1((String)values.get("latestIssue"));}catch(RuntimeException invalid){}
            data.put("researchTableContracts",ResearchTableAdaptersR30R1.contracts());
            // The export connection is the immutable backup. Live callers receive
            // separate per-view read receipts rather than pretending a shared SQL waterline.
            List<Object> tablePages=new ArrayList<>();
            for(String id:ResearchTableAdaptersR30R1.ids())tablePages.add(ResearchTableAdaptersR30R1.readPageR31(db,id,java.util.Collections.emptyMap(),0,8,cancellation));
            data.put("researchTablesR31",tablePages);
            // Lifecycle owners expose only read-side status here. These separate
            // reads are labeled explicitly on pre-35 live connections; an export
            // uses its immutable backup and API35 owns a read-only transaction.
            final boolean lifecyclePinnedRead=own;
            Map<String,Object> lifecycle=new LinkedHashMap<>();
            lifecycle.put("keepMigrationR31",lifecycleReadR31(()->KeepMigrationStoreR31.report(db),lifecyclePinnedRead));
            lifecycle.put("faultOriginalsR335",lifecycleReadR31(()->com.ethk3.novaonepro.RuntimeFaultOriginalStoreR335.report(db),lifecyclePinnedRead));
            lifecycle.put("s5RefitOriginalsR335",lifecycleReadR31(()->DiagnosisRefitReportR335.capture(db),lifecyclePinnedRead));
            lifecycle.put("checkpointRecoveryR335",lifecycleReadR31(()->CheckpointRecoveryR335.report(db),lifecyclePinnedRead));
            lifecycle.put("checkpointGcR31",lifecycleReadR31(()->CheckpointGcStoreR31.report(db),lifecyclePinnedRead));
            lifecycle.put("atomNetPublicationCapacityR33",lifecycleReadR31(()->AtomNetPublicationR31.storageHealthR32(db),lifecyclePinnedRead));
            lifecycle.put("hypothesisCreditR31",lifecycleReadR31(()->HypothesisStoreR31.report(db),lifecyclePinnedRead));
            lifecycle.put("evidenceContractR31",lifecycleReadR31(()->EvidenceContractStoreR31.report(db),lifecyclePinnedRead));
            lifecycle.put("researchConsumptionR31",lifecycleReadR31(()->ResearchConsumptionStoreR31.report(db),lifecyclePinnedRead));
            lifecycle.put("researchConsumptionScope","SELECT_DEVELOPMENT_SOURCE_ABLATION_ONLY; NOT_NATURAL_OR_REAL_QUALITY");
            lifecycle.put("storageCheckpointR31",lifecycleReadR31(()->com.ethk3.novaonepro.StorageReclaimR943.checkpointReportR31(db),lifecyclePinnedRead));
            lifecycle.put("atomHeadReliabilityR24",lifecycleReadR31(()->AtomCalibrationR24.report(db),lifecyclePinnedRead));
            lifecycle.put("qualificationOriginalsR24",lifecycleReadR31(()->QualificationCaseR24.report(db),lifecyclePinnedRead));
            lifecycle.put("developmentDutiesR24",lifecycleReadR31(()->ResearchDutyR24.report(db),lifecyclePinnedRead));
            lifecycle.put("matrixChainR24",lifecycleReadR31(()->com.ethk3.novaonepro.r952.MatrixChainR24.report(db),lifecyclePinnedRead));
            lifecycle.put("trainingWorkR24",lifecycleReadR31(()->com.ethk3.novaonepro.r952.TrainingEvidenceR24.report(db),lifecyclePinnedRead));
            lifecycle.put("legacyLearnerLineageR24",lifecycleReadR31(()->com.ethk3.novaonepro.r952.ArtifactLineageR24.read(db),lifecyclePinnedRead));
            lifecycle.put("replayKnowledgeR31",lifecycleReadR31(()->ReplayKnowledgeStoreR31.report(db),lifecyclePinnedRead));
            lifecycle.put("startupCheckpointR31",lifecycleReadR31(()->StartupCheckpointIdentityR31.report(db),lifecyclePinnedRead));
            data.put(CardReportR35.KEY,CardReportR35.capture(db,own||db.isReadOnly()&&immutableCounts!=null,cancellation));
            data.put(LineageReportR35.PANEL,LineageReportR35.capture(db,facts.get("factsReadAt"),
                    own||db.isReadOnly()&&immutableCounts!=null,cancellation));
            data.put(QualityPortfolioR24.KEY,QualityPortfolioR24.capture(db,facts.get("factsReadAt"),
                    own||db.isReadOnly()&&immutableCounts!=null,cancellation));
            lifecycle.put("shadowOrderingR24",lifecycleReadR31(
                    ()->com.ethk3.novaonepro.ShadowEvidenceR24.read(db,cancellation).details(),lifecyclePinnedRead));
            data.put(com.ethk3.novaonepro.AssetProgressR24.KEY,
                    com.ethk3.novaonepro.AssetAuditR24.capture(db,facts.get("factsReadAt"),
                            own||db.isReadOnly()&&immutableCounts!=null,cancellation));
            data.put(com.ethk3.novaonepro.FormalCalendarR24.KEY,
                    com.ethk3.novaonepro.ExposureReportR24.capture(db,facts.get("factsReadAt"),cancellation));
            data.put(com.ethk3.novaonepro.ReportJourneyR24.KEY,
                    com.ethk3.novaonepro.ReportJourneyR24.capture(db,watermark,
                            own||db.isReadOnly()&&immutableCounts!=null,cancellation));
            data.put("researchHeadAuthorityR24",lifecycleReadR31(()->ResearchHeadR24.capture(db),lifecyclePinnedRead));
            data.put("chartReadbackR24",com.ethk3.novaonepro.ChartReadbackR24.capture(db,cancellation,
                    own||immutableCounts!=null,data.get("researchHeadAuthorityR24"),
                    source==null?null:source.get("chartVisitsR24")));
            boolean frozenCopy=immutableCounts!=null&&db.isReadOnly();
            lifecycle.put("researchConsumptionR343",captureUseR35(db,data,own,frozenCopy));
            data.put("lifecycleEvidenceR31",lifecycle);
            data.put("fieldFollowupR34",FieldFollowupR34.capture(db,cancellation,source));
            Q08EvidenceReaderR325.capture(db,data,lifecyclePinnedRead,cancellation);

            // Explicitly outside the SQL watermark: process counters are diagnostic observations.
            data.put("r31ProcessTelemetry",ResearchPoolR27.telemetrySnapshotR31());
            if (source != null && source.get("mainWriterFaultsR342") instanceof Map)
                data.put("writerScopeR344",source.get("mainWriterFaultsR342"));
            data.put("r31WriterProtocolObservation",com.ethk3.novaonepro.DatabaseCoordinator.writeProtocolSnapshotR31(
                    source == null ? null : source.get("mainWriterFaultsR342")));
            MemoryBudgetR31.processBudget().sample();
            data.put("r31MemoryBudgetObservation",MemoryBudgetR31.processBudget().snapshot());
            data.put("r31ResearchHealthObservation",RuntimeCoordinatorR26.activeHealthObservationR31());
            data.put("r31TransportTimingObservation",com.ethk3.novaonepro.FetchLedgerR925.transportTimingSnapshotR31());
            data.put("r31ProcessObservationScope","PER_PID_OUTSIDE_DATABASE_WATERMARK; diagnostics PID may have no main runtime owner");
            data.put("taskLiveness",TaskProgressR30R1.summarize(data.get("tasks"),data.get("typedTaskProgress"),taskCalendar));
            data.put("runtimeDiagnosticLinks",RuntimeDiagnosticLinksR31.summarize(data.get("tasks"),data.get("r31RuntimeFaults")));
            data.put("objectIndex",ReportObjectIndexR30.buildProductionR31(facts,watermark,data));
            Map<String,Object> refs=new LinkedHashMap<>();refs.put("tables",marks);refs.put("inlineRowsAreBounded",true);refs.put("inlineRowsetEncodedByteBudget",768*1024);refs.put("fullModelCensusEncodedByteBudget",1048576);refs.put("truncationRule","Only complete display rows; complete SQL totals and original snapshot remain authoritative");refs.put("fullEvidence","verified snapshot.db and legacy R26/R27 report attachments");data.put("snapshotSources",refs);
            String digest=StatsR27.sha256(JsonR27.write(facts)+"|"+JsonR27.write(watermark));watermark.put("factsSha256",digest);watermark.put("digestScope","DETACHED_REPORT_FACTS_AND_WATERMARK_NOT_FULL_DATABASE_HASH");
            if(own)db.setTransactionSuccessful();
        }catch(android.os.OperationCanceledException cancelled){throw cancelled;}
        catch(RuntimeException unavailable){
            errors.add(unavailable.getClass().getSimpleName()+":"+unavailable.getMessage());watermark.put("status","UNKNOWN_CAPTURE_FAILED");facts.clear();data.clear();
            // Missing source facts must not erase the registry or prevent a complete
            // diagnostic report. These entries explicitly contain no execution evidence.
            watermark.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
            if(source!=null){Map<String,Object> original=new LinkedHashMap<>(source);data.put("previousSuccessfulReport",original.remove("previousSuccessfulReport"));watermark.put("reportJobId",original.remove("reportJobId"));watermark.put("sourceManifest",original);}
            List<Object> capabilities=new ArrayList<>();for(CapabilityRegistryR30.Definition definition:CapabilityRegistryR30.all()){
                Map<String,Object> row=new LinkedHashMap<>(definition.json());row.put("effective",null);row.put("evidenceState","UNKNOWN_CAPTURE_FAILED");capabilities.add(row);
            }data.put("capabilities",capabilities);
            List<Object> pages=new ArrayList<>();for(String id:ResearchTableAdaptersR30R1.ids()){
                Map<String,Object> row=new LinkedHashMap<>();row.put("id",id);row.put("status","NOT_RUN_CAPTURE_FAILED");row.put("rows",java.util.Collections.emptyList());row.put("reason",errors.get(errors.size()-1));pages.add(row);
            }data.put("researchTablesR31",pages);data.put("researchTableContracts",ResearchTableAdaptersR30R1.contracts());
            data.put("objectIndex",ReportObjectIndexR30.buildProductionR31(facts,watermark,data));
        }
        finally{if(own)db.endTransaction();}
        return new ReportR27.R30Input(facts,watermark,data,errors);
    }
    static Map<String,Object> captureUseR35(SQLiteDatabase db,Map<String,Object> data,boolean own,boolean frozenCopy){
        if(own&&!db.inTransaction())throw new IllegalArgumentException("REPORT_R35_FRAME_USE_REQUIRES_TRANSACTION");
        if(frozenCopy&&!db.isReadOnly())throw new IllegalArgumentException("REPORT_R35_FRAME_USE_REQUIRES_COPY");
        data.remove(FrameConsumptionR35.KEY);
        FrameConsumptionR35 selected=own||frozenCopy?
                new FrameConsumptionR35(ReportObjectIndexR30.map(data.get("chartReadbackR24"))):null;
        Map<String,Object> receipt=lifecycleReadR31(()->{
            var verified=ReportResearchConsumptionR343.capture(db,selected);
            if(selected!=null)data.put(FrameConsumptionR35.KEY,selected.finish(verified));
            return verified;
        },own);
        if(frozenCopy&&!own)receipt.put("sourceScope","IMMUTABLE_EXPORT_SNAPSHOT");
        if(!receipt.containsKey("originalProjectionSha256"))data.remove(FrameConsumptionR35.KEY);
        return receipt;
    }

    static Map<String,Object> lifecycleReadR31(java.util.function.Supplier<Map<String,Object>> reader,boolean pinned){
        Map<String,Object> receipt=new LinkedHashMap<>();receipt.put("readOnly",true);
        receipt.put("sourceScope",pinned?"PINNED_READ_ONLY_TRANSACTION":"SEPARATE_LIFECYCLE_READS_AFTER_FACT_WATERMARK");
        receipt.put("readStartedAt",System.currentTimeMillis());
        try{
            Map<String,Object> value=reader.get();String encoded=JsonR27.write(value);int bytes=encoded.getBytes(StandardCharsets.UTF_8).length;
            receipt.put("originalProjectionSha256",StatsR27.sha256(encoded));receipt.put("originalProjectionBytes",bytes);
            if(bytes<=65536){receipt.put("status","READ_OK_NOT_A_HEALTH_VERDICT");receipt.put("value",value);}
            else{receipt.put("status","REFERENCE_ONLY_DISPLAY_BYTE_BOUND");receipt.put("value",null);}
        }catch(android.os.OperationCanceledException|java.util.concurrent.CancellationException cancelled){throw cancelled;}
        catch(RuntimeException unavailable){
            Error fatal=FailureDispositionR31.processFatalCause(unavailable);if(fatal!=null)throw fatal;
            receipt.put("status","UNKNOWN_LIFECYCLE_READ_FAILURE");receipt.put("value",null);receipt.put("exceptionClass",unavailable.getClass().getName());
        }
        receipt.put("fullOriginal","verified snapshot.db / lifecycle owner tables and r31-risk-contract cache panels");
        receipt.put("readFinishedAt",System.currentTimeMillis());return receipt;
    }
    /** Counts are recorded by the transaction owner; attempt failures are never used as rollback facts. */
    @SuppressWarnings("unchecked") static void writerOutcomeViewsR31(Map<String,Object> data){
        Object windows=data.get("writerWindows");if(!(windows instanceof List))return;
        for(Object item:(List<?>)windows){
            if(!(item instanceof Map))continue;Map<String,Object> row=(Map<String,Object>)item;
            row.put("rolledBack",null);row.put("rolledBackKnown",null);row.put("commitOutcomeUnknown",null);
            row.put("rollbackEvidenceState","UNKNOWN_LEGACY_OR_MISSING_OUTCOME_SOURCE");
            Object encoded=row.get("histogram_json");if(!(encoded instanceof String))continue;
            try{
                Object decoded=JsonR27.parse((String)encoded);if(!(decoded instanceof Map))continue;
                Object nested=((Map<?,?>)decoded).get("commitOutcomes");if(!(nested instanceof Map))continue;
                Map<?,?> counts=(Map<?,?>)nested;if(!"R31_WRITER_COMMIT_OUTCOME_V1".equals(counts.get("version")))continue;
                Long committed=writerOutcomeCountR31(counts.get("committedKnown")),rolled=writerOutcomeCountR31(counts.get("rolledBackKnown")),unknown=writerOutcomeCountR31(counts.get("outcomeUnknown")),total=writerOutcomeCountR31(row.get("count"));
                if(committed==null||rolled==null||unknown==null||total==null||Math.addExact(Math.addExact(committed,rolled),unknown)!=total){row.put("rollbackEvidenceState","UNKNOWN_INVALID_OUTCOME_COUNTS");continue;}
                row.put("rolledBackKnown",rolled);row.put("commitOutcomeUnknown",unknown);row.put("rolledBack",unknown==0?rolled:null);
                row.put("rollbackEvidenceState",unknown==0?"COMPLETE_OBSERVED_TRANSACTION_OUTCOMES":"PARTIAL_OBSERVED_TRANSACTION_OUTCOMES");
            }catch(RuntimeException invalid){row.put("rollbackEvidenceState","UNKNOWN_INVALID_OUTCOME_SOURCE");}
        }
    }
    private static Long writerOutcomeCountR31(Object value){if(!(value instanceof Long||value instanceof Integer||value instanceof Short||value instanceof Byte))return null;long count=((Number)value).longValue();return count<0?null:count;}
    static Number number(Cursor c,int i){String text=c.getString(i);try{return Long.valueOf(text);}catch(NumberFormatException real){try{double parsed=Double.parseDouble(text);return Double.isFinite(parsed)?c.getDouble(i):null;}catch(NumberFormatException invalid){return null;}}}
    static long schema(SQLiteDatabase db){try(Cursor c=db.rawQuery("PRAGMA schema_version",null)){if(!c.moveToFirst())throw new IllegalStateException("REPORT_SCHEMA_VERSION_MISSING");return c.getLong(0);}}
    static Map<String,Table> metadata(SQLiteDatabase db){Map<String,Table> out=new LinkedHashMap<>();Set<String> wanted=new HashSet<>(Arrays.asList(TABLES));
        try(Cursor c=db.rawQuery("SELECT name,sql,type FROM sqlite_master WHERE type IN ('table','view') ORDER BY name",null)){while(c.moveToNext()){String name=c.getString(0);if(!wanted.contains(name))continue;Table t=new Table(name);t.view="view".equals(c.getString(2));t.withoutRowid=c.getString(1)!=null&&c.getString(1).toUpperCase(Locale.ROOT).contains("WITHOUT ROWID");out.put(name,t);}}
        for(Table t:out.values())try(Cursor c=db.rawQuery("PRAGMA table_info("+id(t.name)+")",null)){while(c.moveToNext()){t.columns.put(c.getString(1),c.getString(2)==null?"":c.getString(2));if(c.getInt(5)>0)t.pk.add(c.getString(1));}}
        return out;
    }
    /** Published import totals share the exact same SELECT as every other report fact. */
    static void historyImportMetricsR31(Query q){
        boolean legacy=q.has("r27_history_import","issue","ordinal","numbers","status","db_numbers");
        boolean tables=q.has("r31_history_import_run","job_id","status","publish_seq")&&q.has("r31_history_import_row","job_id","issue","ordinal","numbers","status","db_numbers","duplicate_conflicts");
        boolean ready=legacy&&tables&&q.historyPublicationReadyR31;
        String unavailable=!q.has("r27_history_import")?"SOURCE_MISSING_LEGACY":!legacy?"UNKNOWN_LEGACY_COLUMNS":!q.has("r31_history_import_run")&&!q.has("r31_history_import_row")?"PUBLICATION_NOT_MIGRATED":!tables?"UNKNOWN_PUBLICATION_COLUMNS_OR_TABLES":"UNKNOWN_PUBLICATION_SCHEMA_CONTRACT";
        q.add("importedRows",ready?HistoryImportR27.publishedCountSqlR31():"NULL",true);
        q.add("historyImportLegacyRows",legacy?"(SELECT count(*) FROM r27_history_import)":"NULL",true);
        q.add("historyImportCompleteJobs",ready?"(SELECT count(*) FROM r31_history_import_run WHERE status='COMPLETE')":"NULL",true);
        q.add("historyImportStagingJobs",ready?"(SELECT count(*) FROM r31_history_import_run WHERE status='STAGING')":"NULL",true);
        q.add("historyImportUnpublishedRows",ready?"(SELECT count(*) FROM r31_history_import_row r JOIN r31_history_import_run j ON j.job_id=r.job_id WHERE j.status='STAGING')":"NULL",true);
        String staging="EXISTS(SELECT 1 FROM r31_history_import_run WHERE status='STAGING')";
        String published="EXISTS(SELECT 1 FROM r27_history_import) OR EXISTS(SELECT 1 FROM r31_history_import_row r JOIN r31_history_import_run j ON j.job_id=r.job_id WHERE j.status='COMPLETE' AND r.duplicate_conflicts=0)";
        q.add("historyImportPublicationState",ready?"CASE WHEN ("+published+") THEN CASE WHEN "+staging+" THEN 'READY_PUBLISHED_WITH_STAGING_EXCLUDED' ELSE 'READY_PUBLISHED' END ELSE CASE WHEN "+staging+" THEN 'READY_ONLY_STAGING_NO_PUBLISHED_ROWS' ELSE 'READY_NO_PUBLISHED_ROWS' END END":"'"+unavailable+"'",false);
    }
    static void qualificationMetricsR31(Query q) {
        boolean active=q.has("r27_live_shadow","policy_hash","status")&&q.has("r27_eprocess","policy_hash","global_index","state","n","acts","hits");
        String join=" FROM r27_eprocess e JOIN r27_live_shadow s ON s.policy_hash=e.policy_hash WHERE s.status IN ('ACTIVE','ACTIVE_REPAIR1') AND e.global_index>0";
        q.add(StabilityPanelR24.CELL,q.has("r27_chart_cache","panel_id","key","payload_json")?
                "(SELECT CASE WHEN length(CAST(payload_json AS BLOB))<=24576 THEN payload_json END FROM r27_chart_cache WHERE panel_id='mainline' AND key='choice' LIMIT 1)":"NULL",false);
        q.add("qualifiedExperiments",active?"(SELECT count(*)"+join+" AND e.state='"+SequentialQualificationR27.QUALIFIED+"')":"NULL",true);
        q.add("maxFuturePeriods",active?"(SELECT coalesce(max(e.n),0)"+join+")":"NULL",true);
        q.add("bestFutureHr",active?"(SELECT max(CASE WHEN e.acts>0 THEN 1.0*e.hits/e.acts END)"+join+")":"NULL",true);
        // Scope and pages describe engineering support only. They are not
        // qualified experiments, active rights, future scores or trades.
        boolean paired=active&&q.has(ControlRegistryR24.SCOPE,"id","proof");
        String pairedJoin=" FROM r27_live_shadow s JOIN "+ControlRegistryR24.SCOPE+" p ON p.id=s.policy_hash ";
        String underReview=" WHERE s.status IN ('ACTIVE','ACTIVE_REPAIR1')";
        q.add("activeComparisonBindingsR24",paired?"(SELECT count(*)"+pairedJoin+underReview+")":"NULL",true);
        q.add("recordedComparisonDebtsR24",paired&&q.has(PairedFenceR24.DEBT,"id","reason")?
                "(SELECT count(*)"+pairedJoin+" JOIN "+PairedFenceR24.DEBT+" d ON d.id=p.id"+underReview+")":"NULL",true);
        q.add("closedComparisonSegmentsR24",q.has(PairedClosureR24.TABLE,"id","proof")?
                "(SELECT count(*) FROM "+PairedClosureR24.TABLE+")":"NULL",true);
        boolean receipts=active&&q.has("r29_qual_receipt","experiment_id","target_issue","act","hit");
        String rjoin=" FROM r29_qual_receipt r JOIN r27_live_shadow s ON s.policy_hash=r.experiment_id JOIN r27_eprocess e ON e.policy_hash=s.policy_hash WHERE s.status IN ('ACTIVE','ACTIVE_REPAIR1') AND e.global_index>0";
        for(String[] value:new String[][]{{"futurePeriods","count(*)"},{"futureActs","coalesce(sum(r.act),0)"},{"futureHits","coalesce(sum(CASE WHEN r.act=1 AND r.hit=1 THEN 1 ELSE 0 END),0)"},{"independentFutureIssues","count(DISTINCT r.target_issue)"}})q.add(value[0],receipts?"(SELECT "+value[1]+rjoin+")":"NULL",true);
        q.add("receiptStateMismatches",receipts?"(SELECT count(*)"+join+" AND e.n<>(SELECT count(*) FROM r29_qual_receipt r WHERE r.experiment_id=e.policy_hash))":"NULL",true);
        q.add("activeCertificates",active&&q.has("r27_certificate","policy_hash","status","gate_version","issued_at","expires_at")?"(SELECT count(*) FROM r27_certificate k JOIN r27_live_shadow s ON s.policy_hash=k.policy_hash JOIN r27_eprocess e ON e.policy_hash=k.policy_hash WHERE s.status IN ('ACTIVE','ACTIVE_REPAIR1') AND e.state='"+SequentialQualificationR27.QUALIFIED+"' AND k.status='ACTIVE' AND k.gate_version='"+CertificateGateR27.GATE_VERSION+"' AND k.issued_at<="+READ_CLOCK+" AND k.expires_at>"+READ_CLOCK+")":"NULL",true);
        q.add("evolutionAttempts",q.has("r26_evolution")?"(SELECT count(*) FROM r26_evolution)":"NULL",true);
    }
    /** A chart refresh reads only its own facts and bounded series, never the full
     * report, table payloads, storage census, model inventory or process observers. */
    public static ReportR27.R30Input captureChartsR31(SQLiteDatabase db) {
        Map<String,Object> facts=new LinkedHashMap<>(),watermark=new LinkedHashMap<>(),data=new LinkedHashMap<>();List<String> errors=new ArrayList<>();
        try {
            Map<String,Table> tables=metadata(db);Query query=new Query(tables,errors);
            query.add("factsReadAt",READ_CLOCK,true);query.add("latestIssue",query.has("draws","issue","dirty")?"(SELECT max(issue) FROM draws WHERE dirty=0)":"NULL",false);
            qualificationMetricsR31(query);query.count("policyObjects","r27_policy");query.count("generations","r27_generation");
            GenerationEvidenceR24.project(query);
            try(Cursor cursor=db.rawQuery(query.sql(),null)) {
                if(!cursor.moveToFirst())throw new IllegalStateException("CHART_FACT_ROW_MISSING");
                for(int i=0;i<query.cells.size();i++){Cell cell=query.cells.get(i);Object value=cursor.isNull(i)?null:cell.numeric?number(cursor,i):cursor.getString(i);if(StabilityPanelR24.CELL.equals(cell.key)){StabilityPanelR24.capture(data,value);continue;}
                    if("data:evolution".equals(cell.key))GenerationEvidenceR24.scope(facts,value);
                    if(cell.fields!=null)data.put(cell.key.substring(5),decode((String)value,cell.table,cell.fields));else facts.put(cell.key,value);}
            }
            List<Object> capabilities=new ArrayList<>();for(CapabilityRegistryR30.Definition definition:CapabilityRegistryR30.all())capabilities.add(definition.json());data.put("capabilities",capabilities);facts.put("registeredCapabilities",(long)capabilities.size());
            watermark.put("factsReadAt",facts.get("factsReadAt"));watermark.put("latestIssue",facts.get("latestIssue"));watermark.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);watermark.put("scope","BOUNDED_CHART_FACTS_NOT_COMPLETE_REPORT");watermark.put("factsSha256",StatsR27.sha256(JsonR27.write(facts)));
        }catch(android.os.OperationCanceledException cancelled){throw cancelled;}catch(RuntimeException error){errors.add(error.getClass().getSimpleName()+":"+error.getMessage());}
        return new ReportR27.R30Input(facts,watermark,data,errors);
    }
    static void atomCountersR24(Query q){
        q.count("atomInputsR24","r24_atom_input");q.count("atomEpochsR24","r27_atomnet_epoch");
        // R31-B06-C03: published and actually consumed AtomNet models are counted separately; NULL when unavailable.
        boolean atomPub=q.has("r31_atomnet_publication","status","model_hash"),atomUse=q.has("r30_atomnet_forecast","model_hash");
        q.add("atomnetPublishedModels",atomPub?"(SELECT count(DISTINCT model_hash) FROM r31_atomnet_publication WHERE status='PUBLISHED' AND model_hash IS NOT NULL)":"NULL",true);
        q.add("atomnetConsumedModels",atomUse?"(SELECT count(DISTINCT model_hash) FROM r30_atomnet_forecast)":"NULL",true);
        q.add("atomnetConsumedPublishedModels",atomPub&&atomUse?"(SELECT count(DISTINCT f.model_hash) FROM r30_atomnet_forecast f WHERE EXISTS(SELECT 1 FROM r31_atomnet_publication p WHERE p.status='PUBLISHED' AND p.model_hash=f.model_hash))":"NULL",true);
    }
    static void matrixCountersR24(Query q){
        for(MatrixRegistryR30.Definition def:MatrixRegistryR30.all())if(def.namespace.equals("R930")){
            String kind=q.has(def.table,"matrix_kind")?"matrix_kind":q.has(def.table,"kind")?"kind":null;
            String where=kind==null?null:id(kind)+"='"+def.kind+"'",order=q.has(def.table,"frozen_at")?" ORDER BY frozen_at DESC":"";
            CapabilityStagesR24.capture(q,def);
            q.add("matrixCount:"+def.id,where==null?"NULL":"(SELECT count(*) FROM "+id(def.table)+" WHERE "+where+")",true);
            q.add("matrixHash:"+def.id,where==null||!q.has(def.table,"matrix_hash")?"NULL":"(SELECT matrix_hash FROM "+id(def.table)+" WHERE "+where+order+" LIMIT 1)",false);
            q.add("matrixIssue:"+def.id,where==null||!q.has(def.table,"target_issue")?"NULL":"(SELECT target_issue FROM "+id(def.table)+" WHERE "+where+order+" LIMIT 1)",false);
        }
    }
    static void matrixObjectsR24(Map<String,Object> data,Map<String,Object> values){
            List<Object> matrixIndexes=new ArrayList<>();for(MatrixRegistryR30.Definition def:MatrixRegistryR30.all())if(def.namespace.equals("R930")){Map<String,Object> index=new LinkedHashMap<>();index.put("kind",def.kind);index.put("inputRefsR24",values.get("matrixInputs:"+def.id));index.put("typedRunsR24",values.get("matrixTyped:"+def.id));index.put("retainedCount",values.get("matrixCount:"+def.id));index.put("sourceTable",def.table);index.put("latestOriginalHash",values.get("matrixHash:"+def.id));index.put("latestIssue",values.get("matrixIssue:"+def.id));matrixIndexes.add(index);}data.put("matrixObjectIndex",matrixIndexes);
    }
    static void metrics(Query q,long at,SQLiteDatabase db){
        boolean census=q.has("r30_model_call","status","policy_hash","target_ordinal","position","required_count","model_hash","probability_hash","frozen_at","reason")&&q.has("r27_live_shadow","policy_hash","spec_json")&&q.has("r27_live_frozen","policy_hash","target_ordinal","status","frozen_at")&&q.has("r30_model_artifact","model_hash","feature_abi")&&q.has("r30_model_surface","target_ordinal","position","model_hash","probability_hash");
        q.add("modelConsumptionCensus",census?ModelConsumptionCensusR30R1.packedSql():"NULL",false);
        String[][] counts={{"draws","draws"},{"runtimeTasks","r26_task"},{"taskProgressRows","r26_progress"},{"policyObjects","r27_policy"},{"generations","r27_generation"},{"confirmationPackets","r30_frozen_confirm"},{"confirmationReservations","r30_confirm_read"},{"behaviorDuplicates","r30_behavior_dup"},{"writerWindows","r30_writer_hold"},{"legacyTimelineEvents","r30_issue_timeline"},{"pitViolations","r30_pit_violation"},{"qualificationReceipts","r29_qual_receipt"},{"allCheckpointRows","r29_model_checkpoint"},{"modelSurfaceRows","r30_model_surface"},{"modelCalls","r30_model_call"},{"calibratedPolicies","r27_calibration"},{"atoms","r31_atom_score_visible"},{"molecules","r31_molecule_visible"},{"nativeMatrixRows","research_matrix_snapshot_r930"},{"su2MatrixRows","su2_matrix_snapshot"},{"decisionRecords","r30_decision_explain"},{"decisionMismatches","r30_decision_mismatch"},{"revocationEvents","r30_certificate_revocation_event"},{"revokedPolicies","r30_revoked_policy"},{"abiFingerprints","r27_semantic_fingerprint"},{"abiChecks","r27_abi_continuity"},{"legacyExports","r27_legacy_export"},{"ablationRows","r27_ablation"},{"storageCategories","su2_storage_budget"},{"retainedCertificateArchives","r30_revoked_certificate"},{"retainedModelObjects","r26_live_model"},{"upgradeSnapshots","su2_diag_snapshot"},{"upgradeStateRows","su2_diag_state"},{"modelAblationTasks","su1_model_ablation"},{"retentionRuns","r30_retention_run"},{"retentionArchives","r30_retention_archive_index"},{"retentionFileActions","r30_retention_file_action"}};
        for(String[] count:counts){
            if(count[0].equals("decisionMismatches"))q.add(count[0],q.has("r30_decision_mismatch","issue","decision_key","direction")?"("+KeepMismatchReferenceR31.countSql(db,null)+")":"NULL",true);
            else q.count(count[0],count[1]);
        }
        atomCountersR24(q);
        historyImportMetricsR31(q);
        q.add("timelineEvents",q.has("r27_chart_cache","panel_id","key")?"(SELECT count(*) FROM r27_chart_cache WHERE panel_id IN ('"+IssueTimelineR30.EVENT_RAW_PANEL+"','"+IssueTimelineR30.EVENT_DRAW_PANEL+"','"+IssueTimelineR30.EVENT_PRED_PANEL+"'))":"NULL",true);
        qualificationMetricsR31(q);
        q.add("confirmedPackets",q.has("r30_frozen_confirm","state","verified")?"(SELECT count(*) FROM r30_frozen_confirm WHERE state='DONE' AND verified=1)":"NULL",true);
        q.add("modelCheckpoints",q.has("r29_model_checkpoint","owner")?"(SELECT count(*) FROM r29_model_checkpoint WHERE owner IN ('ATOMNET_TEN_R24_PIT1','ATOMNET_TEN_R30','ATOMNET_TEN_R30_REPAIR1','ATOMNET_FTRL'))":"NULL",true);
        q.add("birthRejections",q.has("r27_generation","rejected")?"(SELECT coalesce(sum(rejected),0) FROM r27_generation)":"NULL",true);
        // WriterHoldLedgerR30 applies the hard limit only to background writes.
        // A new/empty database, critical-only data or an invalid sample cannot
        // establish a zero. Keep the original rowset visible for investigation.
        q.add("writerHardViolations",q.has("r30_writer_hold","critical","count","over_hard")
                ?"(SELECT CASE WHEN min(CASE WHEN typeof(critical)='integer' AND critical IN(0,1)"
                +" AND typeof(count)='integer' AND count>0 AND typeof(over_hard)='integer'"
                +" AND over_hard BETWEEN 0 AND count AND (critical=0 OR over_hard=0)"
                +" THEN 1 ELSE 0 END)=1 THEN sum(CASE WHEN critical=0 THEN over_hard END) END FROM r30_writer_hold)"
                :"NULL",true);
        q.add("openQualificationConflicts",q.has("r29_qual_conflict","resolved_at")?"(SELECT count(*) FROM r29_qual_conflict WHERE resolved_at=0)":"NULL",true);
        q.add("strictDecisionMismatches",q.has("r30_decision_mismatch","issue","decision_key","direction")
                ?"("+KeepMismatchReferenceR31.countSql(db,"ORIGINAL_STRICTER")+")":"NULL",true);
        q.add("decisionProtocolsR24",q.has("r30_decision_explain","source_json","original_allow","explain_allow")
                ?DecisionGapR24.byRoute():"NULL",false);
        boolean diagnostic=q.has(DecisionGapR24.TABLE,"category","events");
        q.add("decisionReadFailedR24",diagnostic?DecisionGapR24.totalSql(DecisionGapR24.READ):"NULL",true);
        q.add("decisionWriteUnconfirmedR24",diagnostic?DecisionGapR24.totalSql(DecisionGapR24.WRITE):"NULL",true);
        q.add("unsafeDecisionMismatches",q.has("r30_decision_mismatch","issue","decision_key","direction")?"("+KeepMismatchReferenceR31.countSql(db,"ORIGINAL_MORE_PERMISSIVE")+")":"NULL",true);
        q.add("realRows",q.has("trades","is_realtime_real")?"(SELECT count(*) FROM trades WHERE is_realtime_real=1)":"NULL",true);
        q.add("duplicateRealIssues",q.has("trades","is_realtime_real","target_issue")?"(SELECT count(*) FROM (SELECT target_issue FROM trades WHERE is_realtime_real=1 GROUP BY target_issue HAVING count(*)>1))":"NULL",true);
        matrixCountersR24(q);
    }
    static void rowsets(Query q){
        q.beginRowsets();
        TeacherReportR24.register(q);
        String teacher = " FROM r26_capability WHERE mechanism='F23' AND kind='FAMILY')";
        q.add("teacherRegistryState", q.has("r26_capability", "mechanism", "kind", "state")
                ? "(SELECT state" + teacher : "NULL", false);
        q.add("teacherRegistryImplementation", q.has("r26_capability", "mechanism", "kind", "implementation")
                ? "(SELECT implementation" + teacher : "NULL", false);
        q.add("teacherRegistryLastProgress", q.has("r26_capability", "mechanism", "kind", "last_progress")
                ? "(SELECT NULLIF(last_progress,0)" + teacher : "NULL", true);
        q.add("teacherRegistryAbi", q.has("r26_capability_source", "singleton", "numerical_abi")
                ? "(SELECT numerical_abi FROM r26_capability_source WHERE singleton=1)" : "NULL", false);
        q.rows("r335S5RefitOriginals","r335_s5_refit_original",new String[]{"case_id","singleton","original_hash","checkpoint_hash","raw_bytes","compressed_hash","created_at"},"case_id",2,null,512);
        q.rows("r31FeedbackEvents","r31_feedback_event",new String[]{"event_id","kind","issue","issue_ordinal","source_hash","canonical_hash","legacy_event_id","payload_hash","producer","created_at"},"created_at DESC,event_id",32,null,512);
        q.rows("r31FeedbackReceipts","r31_feedback_receipt",new String[]{"consumer_version","event_id","source_hash","checkpoint_hash","artifact_hash","policy_hash","scope","committed_at"},"committed_at DESC,event_id",32,null,512);
        q.rows("r31FrozenFeedbackEffects","r31_frozen_feedback_effect",new String[]{"consumer_version","events","calibrated_events","brier_sum","residual_sum","last_ordinal","state_hash","updated_at"},"consumer_version",32,null,512);
        q.rows("r31FetchTiming","r31_fetch_timing",new String[]{"request_id","boot_id","payload_hash","request_wall_ms","request_mono_ms","headers_wall_ms","headers_mono_ms","first_byte_wall_ms","first_byte_mono_ms","body_complete_wall_ms","body_complete_mono_ms","parse_wall_ms","parse_mono_ms","validated_wall_ms","validated_mono_ms","finished_wall_ms","finished_mono_ms","issue","accepted","body_truncated","observation_contract"},"request_mono_ms DESC,request_id",24,null,512);

        q.rows("r31CommitReceipts","r31_commit_receipt",new String[]{"commit_key","payload_hash","operation","task_id","owner_epoch","fence","input_snapshot","chunk_seq","operator_version","committed_at"},"committed_at DESC,commit_key",32,null,512);
        q.rows("r31TaskLeases","r31_task_lease",new String[]{"task_id","owner_epoch","fence","boot_id","deadline_elapsed_ms","next_elapsed_ms"},"task_id",64,null,256);
        q.rows("r31TaskControls","r31_task_control",new String[]{"task_id","level","fingerprint","half_open_owner","generation","quarantine_boot_id","quarantine_deadline_elapsed_ms","fault_rounds","half_open_fence","last_success_artifact_hash"},"task_id",64,null,256);

        q.rows("r335CheckpointRecovery","r335_checkpoint_recovery",new String[]{"expected_hash","owner_identity","status","attempts","child_cursor","source_evidence","last_error","updated_seq","updated_at"},"updated_seq DESC,expected_hash",32,null,1024);
        q.rows("r335FaultOriginals","r335_fault_original",new String[]{"event_id","original_hash","original_bytes","codec","relative_path","owner_epoch","task_id","category","last_wall_ms","receipt_key","release_hash","archived_at"},"last_wall_ms DESC,event_id",20,null,512);
        q.rows("r335FaultArchiveWork","r335_fault_archive_work",new String[]{"revision","after_event","selected_event","selected_hash","stage","owner_epoch","fence","updated_at"},"singleton",1,null,512);
        q.rows("r31RuntimeFaults","r31_runtime_fault",new String[]{"event_id","task_id","owner_epoch","fence","operation","phase","category","root_fingerprint","cause_chain_json","stack_hash","commit_outcome","boot_id","first_wall_ms","last_wall_ms","first_elapsed_ms","last_elapsed_ms","occurrences","byte_count"},"last_wall_ms DESC,task_id",20,null,16384);
        q.rows("r31TaskObservations","r31_task_observation",new String[]{"task_id","owner_epoch","fence","attempts","work_cpu_ms","observed_work_units","task_receipts_committed","task_receipts_failed","last_attempt_elapsed_ms","boot_id","last_artifact_hash","progress_evidence_status"},"task_id",64,null,256);
        q.rows("r31TelemetryCounters","r31_telemetry_counter",new String[]{"owner_epoch","name","value","updated_at"},"updated_at DESC,owner_epoch,name",64,null,256);

        q.rows("qualification","r27_eprocess",new String[]{"policy_hash","global_index","n","acts","hits","last_ordinal","state"},null,32,null,256);
        q.rows("certificates","r27_certificate",new String[]{"policy_hash","status","gate_version","evidence_digest","gates_json","issued_at","expires_at"},null,32,null,65536);
        q.rows("gateComparisons","r29_gate_v2",new String[]{"policy_hash","policy_version","would_issue","failing","sections_json","evaluated_through","evaluated_at"},null,32,null,65536);
        GenerationEvidenceR24.project(q);
        q.rows("confirmation","r30_frozen_confirm",new String[]{"task_key","policy_hash","state","verified","registration_state","registered_at","registration_experiment_id","result_json"},null,20,null,65536);
        q.rows("writerWindows","r30_writer_hold",new String[]{"window_start","window_end","operation","critical","count","failures","hold_p95","hold_max","wait_p95","wait_max","over_budget","over_hard","histogram_json","process_session"},q.has("r30_writer_hold","window_start")?"window_start DESC":null,2000,q.has("r30_writer_hold","window_start")?"window_start>="+READ_CLOCK+"-86400000":null,4096);
        q.rows("timeline","r30_issue_timeline",new String[]{"issue","event_id","event_role","boot_id","wall_source_published","wall_first_observed","wall_validated","wall_draw_committed","wall_settled","wall_next_requested","wall_next_prepared","wall_next_frozen","wall_next_deadline","mono_first_observed","mono_validated","mono_draw_committed","mono_settled","mono_next_requested","mono_next_prepared","mono_next_frozen","boot_first_observed","boot_validated","boot_draw_committed","boot_settled","boot_next_requested","boot_next_prepared","boot_next_frozen","outcome","updated_at"},q.has("r30_issue_timeline","updated_at")?"updated_at DESC":null,2000,q.has("r30_issue_timeline","updated_at")?"updated_at>="+READ_CLOCK+"-86400000":null,256);
        q.rows("timelineEventRows",IssueTimelineR30.EVENT_TABLE,new String[]{"panel_id","key","payload_json","updated_at"},"updated_at DESC,key",5000,"panel_id IN ('"+IssueTimelineR30.EVENT_DRAW_PANEL+"','"+IssueTimelineR30.EVENT_PRED_PANEL+"') AND updated_at>="+READ_CLOCK+"-86400000",16384);
        q.rows("matrixProduction","r27_chart_cache",new String[]{"key","payload_json","updated_at"},"key",20,"panel_id='matrix-r30-r1'",16384);
        q.rows("researchRuns","r30r1_analysis_run",new String[]{"run_id","dataset_hash","policy_hash","role","source_commit","source_revision","from_ordinal","through_ordinal","contract_hash","status","summary_json","recorded_at"},"recorded_at DESC,run_id",64,null,65536);
        q.rows("researchMeasures","r30r1_research_measure",new String[]{"run_id","measure_key","kind","parent_hash","from_ordinal","to_ordinal","evaluated_calendar_issues","mean_gain","lower95","upper95","payload_json"},"run_id,measure_key",128,null,65536);
        q.rows("researchProposals","r30r1_proposal",new String[]{"proposal_id","run_id","parent_hash","kind","payload_json","payload_hash","state","reason","created_at"},"created_at DESC,proposal_id",64,null,65536);
        q.rows("researchConsumption","r30r1_consume",new String[]{"proposal_id","child_policy_hash","source_generation","consumer_version","receipt_hash","consumed_at"},"consumed_at DESC,proposal_id",128,null,4096);
        q.rows("researchFrames","r30r1_chart_cache",new String[]{"view_id","frame_id","run_id","payload_json","payload_hash","updated_at"},"updated_at DESC,view_id",64,null,65536);
        q.rows("typedTaskProgress","r30r1_task_progress",new String[]{"task_id","owner_version","work_unit","work_cursor","known_latest","pending","oldest_pending_ordinal","last_commit_clock_ordinal","completed_input_ordinal","fence","session_id","artifact_identity","updated_at"},"task_id",100,null,1024);
        q.rows("tasks","r26_task",new String[]{"task_id","lane","status","owner","fence","blocked_reason","wait_kind","wait_detail","pending","last_committed_seq","cursor","steps","last_cpu_ms"},null,100,null,512);
        q.rows("qualificationGaps","r29_qual_cursor",new String[]{"experiment_id","blocked_ordinal","blocked_reason","consumed_total","updated_at"},"experiment_id",100,null,512);
        q.rows("qualificationGapDisposition","r27_chart_cache",new String[]{"panel_id","key","payload_json","updated_at"},"key",100,"panel_id='r30-qualification-gap'",16384);
        q.rows("permanentFreezeGaps",LateSegmentR24.TABLE,new String[]{"id","base","global_index","role",
                "first_ordinal","through_ordinal","periods","acts","hits","prefix_hash","ordinal","issue","cause",
                "freeze_hash","original_hash","cursor_hash","sealed_at","proof"},"id",32,null,128);
        q.rows("freezeReviewDebt","r29_gap_review_r24",new String[]{"id","ordinal","reason","checked_at","retry_at"},"id",32,null,128);
        q.rows("registeredSuccessors",SuccessorR24.TABLE,new String[]{"id","parent","base","parent_index","parent_status",
                "seal_hash","sealed_at","task_key","global_index","first_ordinal","registered_at","link_hash"},"id",32,null,128);
        q.rows("qualificationConflicts","r29_qual_conflict",new String[]{"experiment_id","target_ordinal","kind","detail","detected_at","resolved_at"},null,20,null,512);
        q.rows("pit","r30_pit_violation",new String[]{"policy_hash","target_ordinal","code","source","recorded_at"},null,20,null,256);
        q.rows("checkpoints","r29_model_checkpoint",new String[]{"owner","feature_abi","dataset_hash","trained_through","state_hash","updated_at"},null,16,null,256);
        q.rows("calibration","r27_calibration",new String[]{"policy_hash","method","fit_rows","validation_rows","excluded_late","excluded_gap","ece","state","updated_at"},null,32,null,256);
        q.rows("modelCalls","r30_model_call",new String[]{"policy_hash","model_hash","target_ordinal","position","status","reason"},null,20,null,256);
        q.rows("runtimeCaches","r27_chart_cache",new String[]{"panel_id","key","payload_json","updated_at"},q.has("r27_chart_cache","updated_at","panel_id","key")?
                "CASE WHEN panel_id='r29' AND key IN ('baseline-identity','legacy-preservation') THEN 0 ELSE 1 END,updated_at DESC,panel_id,key":null,
                64,q.has("r27_chart_cache","panel_id","key")?"(panel_id IN ('health','atomnet','calibration-r30','r30','mainline','r30-charts') OR (panel_id IN ('asset','r29') AND key IN ('build-identity','baseline-identity','legacy-preservation')) )":null,16384);
        q.rows("chartObjectIndex","r27_chart_cache",new String[]{"panel_id","key","updated_at"},"panel_id,key",512,q.has("r27_chart_cache","key")?"key='panel'":null,256);
        q.rows("repairFrameIndex","r30r1_chart_cache",new String[]{"view_id","frame_id","run_id","payload_hash","updated_at"},"view_id",18,"frame_id=(SELECT f.frame_id FROM r30r1_chart_cache f WHERE f.view_id=r30r1_chart_cache.view_id ORDER BY f.updated_at DESC,f.frame_id LIMIT 1)",256);
        for (ResearchGraphSpecsR30R1.Spec graph : ResearchGraphSpecsR30R1.ALL) {
            boolean joinedRuns=q.has("r30r1_analysis_run","run_id","source_commit","dataset_hash","source_revision","role","status");
            boolean committedFrames=joinedRuns&&q.has("r30r1_chart_cache","view_id","frame_id","run_id","payload_hash");
            boolean applied=joinedRuns&&q.has("r33_research_applied","source_run","view_id","source_commit",
                    "dataset_hash","source_revision","role","product_hash","before_hash","after_hash");
            String current=" AND r.status='COMMITTED' AND r.source_commit='"+BuildConfig.SOURCE_COMMIT_R26+"'";
            String view="'"+graph.id+"'";
            // R06 is written by ResearchStudyTask, and formal views use FORMAL_READ_ONLY heads.
            // Count committed frame rows; the head state and finite-value validation remain independent.
            q.add("researchProduced:"+graph.id,committedFrames
                    ?"(SELECT count(*) FROM r30r1_chart_cache f JOIN r30r1_analysis_run r "
                        +"ON r.run_id=f.run_id WHERE f.view_id="+view+" AND length(f.payload_hash)=64"+current+")":"NULL",true);
            q.add("researchConsumed:"+graph.id,applied
                    ?"(SELECT count(*) FROM r33_research_applied a JOIN r30r1_analysis_run r ON r.run_id=a.source_run "
                        +"AND r.source_commit=a.source_commit AND r.dataset_hash=a.dataset_hash "
                        +"AND r.source_revision=a.source_revision AND r.role=a.role WHERE a.view_id="+view
                        +" AND length(a.product_hash)=64 AND length(a.before_hash)=64 AND length(a.after_hash)=64"
                        +current+")":"NULL",true);
        }
        q.rows("researchCurrentHeadsR342","r33_research_input_head",
                new String[]{"view_id","state","reason","source_run","input_hash","output_hash","observed_at"},
                "view_id",38,"view_id GLOB 'R[0-9][0-9]' OR view_id LIKE 'MATRIX:%'",1024);
        q.rows("researchCurrentActionsR342","r33_research_applied",
                new String[]{"view_id","source_run","dataset_hash","source_revision","source_abi",
                    "source_commit","product_hash","before_hash","after_hash","action_kind","consume_key"},
                "applied_at DESC,consume_key",38,"source_commit='"+BuildConfig.SOURCE_COMMIT_R26+"'",1024);
        q.rows("researchFrameIndex","r30_research_chart_frame",new String[]{"graph_id","frame_hash","input_hash","role","updated_at"},null,512,null,256);
        q.rows("outbox","r952_research_outbox",
                new String[]{"target_issue","candidate_id","state","attempt_count","lease_until","last_error","updated_at","issue","status","attempts"},
                q.has("r952_research_outbox","updated_at")?"updated_at DESC":null,64,null,256);
        q.rows("postRecoveryR24","r24_post_retry",
                new String[]{"source","target","candidate","terminal","state","generation","attempts",
                    "lease_until","wake_after","reason","input_hash","updated_at"},
                "updated_at DESC,target DESC,source,candidate",48,null,256);
        q.rows("atoms","r31_atom_contribution_visible",new String[]{"atom_id","dataset_hash","from_row","to_row","n_periods","paired_comparisons","mean_gain","lcb95","source","recorded_at"},null,20,null,256);
        q.rows("molecules","r31_molecule_visible",new String[]{"molecule_hash","generation","state","select_gain","reason"},null,20,null,256);
        q.rows("matrices","research_matrix_snapshot_r930",new String[]{"matrix_kind","kind","target_issue","frozen_at","matrix_hash"},null,20,null,256);
        q.rows("decisions","r30_decision_explain",new String[]{"issue","decision_key","entry_point","original_allow","explain_allow","original_reason","certificate_active","first_blocker","items_json","source_json","recorded_at"},q.has("r30_decision_explain","recorded_at")?"recorded_at DESC":null,20,null,65536);
        q.rows("revocations","r30_certificate_revocation_event",new String[]{"protocol","issue","cause","scope","affected","detected_at"},null,20,null,256);
        q.rows("abi","r27_abi_continuity",new String[]{"policy_hash","old_build","new_build","result","first_diff_issue","checked_at"},null,20,null,256);
        q.rows("legacy","r27_legacy_export",new String[]{"source_id","source_table","status","reason","policy_hash","exported_at"},null,20,null,256);
        q.rows("ablation","r27_ablation",new String[]{"generation","champion_hash","node_index","removed_child","branch","delta_u","delta_logloss"},null,30,null,256);
        q.rows("birthRejects","r27_generation",new String[]{"generation","rejected","detail_json"},q.has("r27_generation","generation")?"generation DESC":null,12,null,4096);
        q.rows("upgradeSnapshots","su2_diag_snapshot",new String[]{"report_sequence","snapshot","created_at"},q.has("su2_diag_snapshot","report_sequence")?"report_sequence DESC":null,1,null,16384);
        q.rows("upgradeState","su2_diag_state",new String[]{"diagnosed_sequence","updated_at"},null,1,null,256);
        q.rows("modelAblation","su1_model_ablation",new String[]{"source_campaign","dataset_blob","kernel_hash","generation","phase","checkpoint_hash","frozen_hash","report_hash","updated_at"},q.has("su1_model_ablation","updated_at")?"updated_at DESC":null,16,null,256);
        q.rows("retentionRun","r30_retention_run",new String[]{"run_id","measured_at","budget_bytes","report_json"},q.has("r30_retention_run","measured_at")?"measured_at DESC,run_id DESC":null,1,null,16384);
        q.rows("retentionArchives","r30_retention_archive_index",new String[]{"source_table","archive_table","schema_hash","retained_rows","updated_at"},"source_table",64,null,256);
        q.rows("retentionFiles","r30_retention_file_action",new String[]{"relative_path","kind","bytes","copy_reference","state","recorded_at","finished_at"},"recorded_at DESC",20,null,512);
        q.rows("storage","su2_storage_budget",new String[]{"category","cap_bytes","measured_bytes","measured_at","action"},null,20,null,256);
        q.finishRowsets();
    }
    static List<Object> decode(String encoded,String table,List<String> fields){List<Object> out=new ArrayList<>();if(encoded==null||encoded.isEmpty())return out;if(encoded.startsWith("CUT_V1:\n")){encoded=encoded.substring(8);int boundary=encoded.lastIndexOf('\n');if(boundary<0)return out;encoded=encoded.substring(0,boundary);if(encoded.isEmpty())return out;}
        for(String line:encoded.split("\n",-1)){String[] cells=line.split(";",-1);if(cells.length!=fields.size())throw new IllegalStateException("REPORT_ROW_WIDTH:"+table);Map<String,Object> row=new LinkedHashMap<>();row.put("sourceTable",table);
            for(int i=0;i<cells.length;i++){String cell=cells[i];char kind=cell.charAt(0);String value=cell.substring(2);Object parsed;
                if(kind=='N')parsed=null;else if(kind=='X'){Map<String,Object> clipped=new LinkedHashMap<>();clipped.put("status","TRUNCATED_REFERENCE_ONLY");clipped.put("bytes",Long.parseLong(value));clipped.put("source",table+"."+fields.get(i));parsed=clipped;}
                else{String text=new String(hex(value),StandardCharsets.UTF_8);if(kind=='I')parsed=Long.valueOf(text);else if(kind=='R'){try{double number=Double.parseDouble(text);parsed=Double.isFinite(number)?number:null;}catch(NumberFormatException invalid){Map<String,Object> bad=new LinkedHashMap<>();bad.put("status","INVALID_STORED_NUMERIC");bad.put("source",table+"."+fields.get(i));bad.put("storedText",text);parsed=bad;}}else parsed=text;}
                // A corrupt binary payload can contain exactly the bytes of
                // a valid JSON document. It is not a text cache measurement.
                if(kind=='B'&&"r27_chart_cache".equals(table)&&"payload_json".equals(fields.get(i))
                        &&"r29".equals(row.get("panel_id"))&&("baseline-identity".equals(row.get("key"))
                        ||"legacy-preservation".equals(row.get("key")))){
                    Map<String,Object> invalid=new LinkedHashMap<>();
                    invalid.put("status","INVALID_STORED_BLOB");
                    invalid.put("bytes",value.length()/2);
                    parsed=invalid;
                }
                row.put(fields.get(i),parsed);
                if(parsed instanceof String&&(fields.get(i).endsWith("_json")||fields.get(i).equals("snapshot")))row.put(fields.get(i)+"_inline_sha256",HashingSU1.text((String)parsed));
                if(kind=='X'){@SuppressWarnings("unchecked") Map<String,Object> ref=(Map<String,Object>)parsed;ref.put("sha256",null);ref.put("hashReason","CONTENT_NOT_READ_IN_BOUNDED_DISPLAY; use persisted *_hash or exact snapshot identity and primary key");ref.put("payloadIncludedByThisRow",false);}
            }out.add(row);
        }return out;
    }
    static byte[] hex(String text){if(text.length()%2!=0)throw new IllegalStateException("REPORT_HEX_WIDTH");byte[] bytes=new byte[text.length()/2];for(int i=0;i<bytes.length;i++){int a=Character.digit(text.charAt(i*2),16),b=Character.digit(text.charAt(i*2+1),16);if(a<0||b<0)throw new IllegalStateException("REPORT_HEX_VALUE");bytes[i]=(byte)((a<<4)|b);}return bytes;}
    @SuppressWarnings("unchecked") static Object taskLiveness(Object raw,String latest,Object total){Map<String,Object> out=new LinkedHashMap<>();if(!(raw instanceof List)){out.put("status","UNKNOWN_SOURCE_MISSING");return out;}List<TaskLivenessR30.State> states=new ArrayList<>();List<Object> rows=new ArrayList<>();long ordinal=-1;try{if(latest!=null)ordinal=TargetIssueResolver.sequenceOrdinalSU1(latest);}catch(RuntimeException invalid){ordinal=-1;}
        for(Object item:(List<?>)raw){Map<String,Object> row=(Map<String,Object>)item;long pending=longValue(row.get("pending")),commit=longValue(row.get("last_committed_seq")),since=commit<0||ordinal<0?-1:Math.max(0,ordinal-commit);String reason=String.valueOf(row.get("blocked_reason")),wait=String.valueOf(row.get("wait_kind"))+" "+row.get("wait_detail");if(row.get("blocked_reason") instanceof Map||row.get("wait_detail") instanceof Map||row.get("wait_kind") instanceof Map)pending=-1;TaskLivenessR30.State state=TaskLivenessR30.classify(String.valueOf(row.get("status")),pending,since,reason.startsWith("DEPENDENCY")||reason.startsWith("WAITING_"),reason.contains("WAITING_NEW_DRAW")||wait.contains("WAITING_NEW_DRAW"),"RUNNING".equals(row.get("status")));states.add(state);Map<String,Object> value=new LinkedHashMap<>();value.put("taskId",row.get("task_id"));value.put("state",state.name());value.put("pending",pending<0?null:pending);value.put("periodsSinceCommit",since<0?null:since);rows.add(value);}
        out.put("tasks",rows);Map<String,Object> summary=new LinkedHashMap<>(TaskLivenessR30.summarize(states.toArray(new TaskLivenessR30.State[0])));long omitted=total instanceof Number?Math.max(0,((Number)total).longValue()-rows.size()):-1;out.put("omittedTasks",omitted<0?null:omitted);if(omitted!=0)summary.put("m12",null);out.put("summary",summary);out.put("scope","BOUNDED_DISPLAY; omitted task rows remain in the snapshot, never a measured healthy state");return out;
    }
    static void collectCrossSourceR31(Map<String,Object> facts,Map<String,Object> mark,Map<String,Object> data) {
        List<Object> rows=new ArrayList<>();Object source=data.get("runtimeCaches");
        if(source instanceof List)for(Object raw:(List<?>)source) {
            Map<String,Object> cache=MetricEvaluatorR29.map(raw);
            if(!"r30-charts".equals(cache.get("panel_id"))||!"facts-r31".equals(cache.get("key")))continue;
            try {
                Map<String,Object> packet=MetricEvaluatorR29.map(JsonR27.parse(String.valueOf(cache.get("payload_json"))));
                Map<String,Object> saved=MetricEvaluatorR29.map(packet.get("commonMetrics"));
                Map<String,Object> water=MetricEvaluatorR29.map(packet.get("snapshotWatermark"));
                for(String key:saved.keySet()) {
                    for(int side=0;side<2;side++) {
                        Object value=side==0?facts.get(key):saved.get(key);if(value==null)continue;
                        Map<String,Object> row=new LinkedHashMap<>();row.put("source",side==0?"SQL_FACTS":"PERSISTED_CHART_FACTS");row.put("owner",side==0?"ReportSnapshotR30":"ChartCacheR27");
                        row.put("role","ENGINEERING_RUNTIME");row.put("scope","COMMON_METRIC:"+key);row.put("capturedAt",side==0?mark.get("factsReadAt"):cache.get("updated_at"));
                        row.put("watermark",String.valueOf(side==0?mark.get("latestIssue"):water.get("latestIssue"))+"|capture="+String.valueOf(side==0?mark.get("factsReadAt"):water.get("factsReadAt")));row.put("value",value);rows.add(row);
                    }
                }
            }catch(RuntimeException malformed){Map<String,Object> warning=new LinkedHashMap<>();warning.put("state","UNKNOWN_CACHED_FACTS_INVALID");warning.put("error",malformed.getClass().getSimpleName());data.put("crossSourceWarning",warning);}
        }
        data.put("crossSourceObservations",rows);
    }
    @SuppressWarnings("unchecked") static void cachedViews(Map<String,Object> data){
        Object rows=data.get("runtimeCaches");if(!(rows instanceof List))return;
        for(Object item:(List<?>)rows){Map<String,Object> row=(Map<String,Object>)item;String panel=String.valueOf(row.get("panel_id")),key=String.valueOf(row.get("key"));Object payload=row.get("payload_json");
            if(payload instanceof String)try{payload=JsonR27.parse((String)payload);}catch(RuntimeException malformed){Map<String,Object> error=new LinkedHashMap<>();error.put("status","UNREADABLE_CACHED_REPORT");error.put("source",panel+"/"+key);payload=error;}
            Map<String,Object> view=new LinkedHashMap<>();view.put("payload",payload);view.put("updatedAt",row.get("updated_at"));view.put("source",panel+"/"+key);view.put("scope","PERSISTED_REPORT_CACHE; NOT_MODEL_ARTIFACT_OR_NATURAL_QUALITY_VALIDATION");
            if(panel.equals("r30")&&key.equals("q08"))data.put("syntheticControl",view);
            if(panel.equals("r30")&&key.equals("q08-factory-r31"))data.put("factoryCapabilityExperiment",view);
            if(panel.equals("atomnet")&&key.equals("ten-position-r30"))data.put("neuralTraining",view);
            if(panel.equals("r29")&&key.equals("baseline-identity"))data.put("baselineIdentity",payload);
            if(panel.equals("r29")&&key.equals("legacy-preservation"))data.put("legacyPreservation",payload);
        }
    }
    static long longValue(Object value){return value instanceof Number?((Number)value).longValue():-1;}
    static void timelineViewsR30(Map<String,Object> data){
        Object raw=data.get("timelineEventRows");if(!(raw instanceof List))return;data.put("legacyTimeline",data.get("timeline"));
        List<Object> current=new ArrayList<>();Map<String,List<Map<String,Object>>> parents=new LinkedHashMap<>();
        String firstBase=null;
        for(Object x:(List<?>)raw){Map<String,Object> stored=MetricEvaluatorR29.map(x);Map<String,Object> row;
            if(stored.containsKey("payload_json")){try{if(!(stored.get("payload_json") instanceof String))throw new IllegalStateException("R30_TIMELINE_BOUNDED_PAYLOAD_UNAVAILABLE");row=new LinkedHashMap<>(MetricEvaluatorR29.map(JsonR27.parse((String)stored.get("payload_json"))));row.put("sourceTable",stored.get("sourceTable"));row.put("cachePanel",stored.get("panel_id"));row.put("cacheKey",stored.get("key"));}catch(RuntimeException invalid){row=new LinkedHashMap<>();row.put("event_role","UNKNOWN");row.put("event_kind","UNKNOWN");row.put("outcome","UNKNOWN_TIMELINE_PAYLOAD");row.put("failureType",invalid.getClass().getSimpleName());current.add(row);continue;}}
            else row=new LinkedHashMap<>(stored);String kind=String.valueOf(row.get("event_kind"));String stage=kind.equals("DRAW")?"settled":"next_frozen";
            row.put("precommit_wall_"+stage,row.get("wall_"+stage));row.put("precommit_mono_"+stage,row.get("mono_"+stage));
            boolean known=numberValueR30(row.get("durable_mono"))!=null&&row.get("durable_boot") instanceof String&&"CALLER_OBSERVED_SUCCESS_AFTER_SQLITE_COMMIT".equals(row.get("timing_boundary"))&&stage.toUpperCase(Locale.ROOT).equals(row.get("durable_stage"));
            row.put("wall_"+stage,known?row.get("durable_wall"):null);row.put("mono_"+stage,known?row.get("durable_mono"):null);row.put("boot_"+stage,known?row.get("durable_boot"):null);row.put("durableObservationState",known?"SUCCESS_OBSERVED_AFTER_COMMIT_UPPER_BOUND":"UNKNOWN_NO_PERSISTED_POSTCOMMIT_OBSERVATION");current.add(row);
            if(kind.equals("DRAW")) {
                if(!"CALLER_OBSERVED_SUCCESS_AFTER_SQLITE_COMMIT".equals(row.get("draw_timing_boundary"))) {
                    row.remove("draw_durable_mono");row.remove("draw_durable_boot");row.remove("draw_durable_wall");
                }
                String issue=String.valueOf(row.get("issue"));
                if("LIVE".equals(row.get("event_role"))&&Boolean.TRUE.equals(row.get("canonical_draw_head"))
                        &&!"EVENT_IDENTITY_CONFLICT".equals(row.get("outcome"))
                        && com.ethk3.novaonepro.TargetIssueResolver.isValid(issue)
                        && (firstBase==null||issue.compareTo(firstBase)<0)) firstBase=issue;
            }
            if(kind.equals("DRAW")&&"LIVE".equals(row.get("event_role"))&&!"EVENT_IDENTITY_CONFLICT".equals(row.get("outcome"))&&row.get("wall_draw_committed")!=null&&row.get("mono_settled")!=null)parents.computeIfAbsent(row.get("issue")+"|"+row.get("draw_hash"),key->new ArrayList<>()).add(row);
        }
        for(Object x:current){Map<String,Object> row=MetricEvaluatorR29.map(x);if(!"PREDICTION".equals(row.get("event_kind")))continue;List<Map<String,Object>> candidates=parents.get(row.get("source_issue")+"|"+row.get("source_draw_hash"));
            if(candidates!=null&&!candidates.isEmpty()){candidates.sort((a,b)->Long.compare(longValue(a.get("wall_draw_committed")),longValue(b.get("wall_draw_committed"))));Map<String,Object> parent=candidates.get(0);for(String clock:new String[]{"wall","mono","boot"})row.put(clock+"_settled",parent.get(clock+"_settled"));row.put("sourceSettlementEventId",parent.get("event_id"));row.put("sourceSettlementInstances",candidates.size());}
            else {row.put("wall_settled",null);row.put("mono_settled",null);row.put("boot_settled",null);row.put("sourceSettlementState","UNKNOWN_EXACT_BASE_DRAW_AND_COMMIT_OBSERVATION_REQUIRED");}
        }
        data.put("timeline",current);data.put("timelineSemantics","DRAW=request+exact drawHash; PREDICTION=attempt, base issue+drawHash. Durations end at persisted caller observation after successful COMMIT, an upper bound. Missing postcommit receipts remain UNKNOWN after process death. Original per-issue rows retained under legacyTimeline.");
        Object lastOpened=data.get("latestIssue");
        Map<String,Object> timing=IssueTimelineR30.closedOpportunityTiming(firstBase,
                lastOpened instanceof String?(String)lastOpened:null,current);
        timing.put("scope","CALENDAR_BETWEEN_FIRST_CAPTURED_LIVE_BASE_AND_SNAPSHOT_DRAW_HEAD");
        timing.put("externalPreregisteredWindow",false);
        data.put("closedOpportunityTimingR341",timing);
    }
    static void confirmationViewsR30(Map<String,Object> data){Object source=data.get("confirmation");if(!(source instanceof List))return;List<Object> views=new ArrayList<>();for(Object value:(List<?>)source){Map<String,Object> row=new LinkedHashMap<>(MetricEvaluatorR29.map(value));Map<String,Object> result=new LinkedHashMap<>();try{if(row.get("result_json") instanceof String)result=MetricEvaluatorR29.map(JsonR27.parse((String)row.get("result_json")));}catch(RuntimeException malformed){row.put("resultReadFailure",malformed.getClass().getSimpleName());}row.put("confirmationState",ConfirmationViewR30R1.state(String.valueOf(row.get("state")),String.valueOf(result.get("status")),longValue(row.get("verified"))==1,longValue(row.get("registered_at"))));row.put("originalResult",result);row.put("role","CONFIRM_READ_ONLY_NOT_OPTIMIZER_REWARD");views.add(row);}data.put("confirmationViews",views);}
    static Number numberValueR30(Object value){return MetricEvaluatorR29.number(value);}
    static String id(String name){return "\""+name.replace("\"","\"\"")+"\"";}
    // ---------------------------------------------------------------- R31-B11-C03
    /** Bounded diagnostic package: every rowset states total/shown/omitted/byteBudget/denominatorScope; a large original is an
     * attachment identified by hash and size, included only within the budget; an omitted one leaves its metric UNKNOWN. */
    public static final class AttachmentsR31 {
        public static final class Item { public final String name, sha256, needsForRecompute; public final long bytes; public Item(String name, long bytes, String sha256, String needsForRecompute) { this.name = name; this.bytes = bytes; this.sha256 = sha256; this.needsForRecompute = needsForRecompute; } }
        public static java.util.Map<String, Object> rowset(String id, long total, long shown, long byteBudget, String denominatorScope) {
            if (shown > total || shown < 0) throw new IllegalArgumentException("R31_ROWSET_COUNTS");
            java.util.Map<String, Object> m = new java.util.LinkedHashMap<>(); m.put("id", id); m.put("total", total); m.put("shown", shown); m.put("omitted", total - shown); m.put("byteBudget", byteBudget);
            m.put("denominatorScope", denominatorScope); m.put("shownIsDenominator", false); return m;
        }
        /** Which attachments fit the budget; omitted ones are listed with the metric they would have supported (UNKNOWN). */
        public static java.util.Map<String, Object> plan(java.util.List<Item> items, long budgetBytes) {
            java.util.List<Object> included = new java.util.ArrayList<>(), omitted = new java.util.ArrayList<>(); java.util.Map<String, Object> unknown = new java.util.LinkedHashMap<>(); long used = 0;
            for (Item x : items) {
                java.util.Map<String, Object> e = new java.util.LinkedHashMap<>(); e.put("name", x.name); e.put("bytes", x.bytes); e.put("sha256", x.sha256); e.put("retainedLocation", "app_data/report_attachments/" + x.name);
                if (used + x.bytes <= budgetBytes) { used += x.bytes; e.put("included", true); e.put("exportable", true); included.add(e); }
                else { e.put("included", false); e.put("exportable", false); e.put("reason", "BYTE_BUDGET"); omitted.add(e); if (x.needsForRecompute != null) unknown.put(x.needsForRecompute, "UNKNOWN_ATTACHMENT_NOT_INCLUDED"); }
            }
            java.util.Map<String, Object> m = new java.util.LinkedHashMap<>(); m.put("budgetBytes", budgetBytes); m.put("usedBytes", used); m.put("included", included); m.put("omitted", omitted); m.put("metricsUnknownBecauseOmitted", unknown);
            m.put("referenceOnlyIsCompleteRawPackage", false); return m;
        }
        /** An included attachment is recomputable only when the file exists with the declared size and hash. */
        public static String verify(java.io.File dir, Item x) throws java.io.IOException {
            java.io.File f = new java.io.File(dir, x.name);
            if (!f.getCanonicalPath().startsWith(dir.getCanonicalPath() + java.io.File.separator)) return "REJECTED_PATH";
            if (!f.isFile()) return "MISSING_NOT_RECOMPUTABLE";
            if (f.length() != x.bytes) return "SIZE_MISMATCH_NOT_RECOMPUTABLE";
            return streamSha256(f).equals(x.sha256) ? "VERIFIED" : "HASH_MISMATCH_NOT_RECOMPUTABLE";
        }
        /** Streamed SHA-256 (API 21: no java.nio.file). */
        static String streamSha256(java.io.File f) throws java.io.IOException {
            java.security.MessageDigest md; try { md = java.security.MessageDigest.getInstance("SHA-256"); } catch (java.security.NoSuchAlgorithmException e) { throw new java.io.IOException(e); }
            try (java.io.InputStream in = new java.io.FileInputStream(f)) { byte[] b = new byte[64 << 10]; for (int n; (n = in.read(b)) != -1; ) md.update(b, 0, n); }
            StringBuilder h = new StringBuilder(); for (byte v : md.digest()) h.append(String.format(java.util.Locale.ROOT, "%02x", v & 255)); return h.toString();
        }
        public interface Cancel { boolean cancelled(); }
        /** Streams one attachment into the export directory through a temp file; cancel/kill leaves no permanent partial copy
         * and never touches the live database or the original (the source is only read). */
        public static String export(java.io.File source, java.io.File dir, Item x, Cancel cancel) throws java.io.IOException {
            java.io.File tmp = new java.io.File(dir, x.name + ".part"), out = new java.io.File(dir, x.name); dir.mkdirs();
            java.security.MessageDigest md; try { md = java.security.MessageDigest.getInstance("SHA-256"); } catch (java.security.NoSuchAlgorithmException e) { throw new java.io.IOException(e); }
            try (java.io.InputStream in = new java.io.FileInputStream(source); java.io.OutputStream o = new java.io.FileOutputStream(tmp)) {
                byte[] b = new byte[64 << 10]; for (int n; (n = in.read(b)) != -1; ) { if (cancel != null && cancel.cancelled()) { o.close(); tmp.delete(); return "CANCELLED_NO_PARTIAL_EXPORT"; } md.update(b, 0, n); o.write(b, 0, n); }
            } catch (java.io.IOException failed) { tmp.delete(); throw failed; }
            StringBuilder h = new StringBuilder(); for (byte v : md.digest()) h.append(String.format(java.util.Locale.ROOT, "%02x", v & 255));
            if (!h.toString().equals(x.sha256)) { tmp.delete(); return "SOURCE_CHANGED_OR_CORRUPT_NOT_EXPORTED"; }
            if (!tmp.renameTo(out)) { tmp.delete(); throw new java.io.IOException("R31_EXPORT_RENAME"); }
            return "EXPORTED";
        }
        /** Clears leftovers of a killed export (only *.part files of the export directory). */
        public static int recover(java.io.File dir) { int n = 0; java.io.File[] f = dir.listFiles((d, name) -> name.endsWith(".part")); if (f != null) for (java.io.File x : f) if (x.delete()) n++; return n; }
    }
}
