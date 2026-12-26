package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Minimal immutable input for unfinished consumers after a draw leaves hot history.
 * Schema is installed by the existing Critical migration owner. This is not a second
 * history, fetch, settlement or training owner. Normal history reads remain at 5000.
 */
public final class DrawDependencyInputCP12 {
    public static final String TABLE = "draw_dependency_input_cp12";
    public static final String SOURCE = "draw_dependency_source_cp12";
    private static final String COLUMNS = "_id,issue,open_time,fetch_time,source_line,"
            + "n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty,dirty_reason,"
            + "first_seen_at,draw_hash_version,draw_hash_v2";
    private DrawDependencyInputCP12() {}

    /** Called only by DbHelper.ensureR815CriticalSchema, never during ingress. */
    static void schemaWithinMigration(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE + "("
                + "_id INTEGER NOT NULL,issue TEXT PRIMARY KEY,open_time INTEGER NOT NULL,"
                + "fetch_time INTEGER NOT NULL,source_line TEXT,"
                + "n1 INTEGER NOT NULL,n2 INTEGER NOT NULL,n3 INTEGER NOT NULL,n4 INTEGER NOT NULL,"
                + "n5 INTEGER NOT NULL,n6 INTEGER NOT NULL,n7 INTEGER NOT NULL,n8 INTEGER NOT NULL,"
                + "n9 INTEGER NOT NULL,n10 INTEGER NOT NULL,dirty INTEGER NOT NULL CHECK(dirty=0),"
                + "dirty_reason TEXT,first_seen_at INTEGER NOT NULL,draw_hash_version INTEGER NOT NULL,"
                + "draw_hash_v2 TEXT NOT NULL,input_hash TEXT NOT NULL,retained_at INTEGER NOT NULL)");
        db.execSQL("CREATE VIEW IF NOT EXISTS " + SOURCE + " AS SELECT " + COLUMNS
                + ",raw_json FROM draws UNION ALL SELECT " + COLUMNS + ",'' AS raw_json FROM "
                + TABLE + " e WHERE NOT EXISTS(SELECT 1 FROM draws d WHERE d.issue=e.issue)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS cp12_draw_dependency_immutable BEFORE UPDATE ON "
                + TABLE + " BEGIN SELECT RAISE(ABORT,'CP12_DRAW_DEPENDENCY_IMMUTABLE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS cp12_draw_dependency_delete_guard BEFORE DELETE ON "
                + TABLE + " WHEN NOT EXISTS(SELECT 1 FROM app_state WHERE state_key='cp12_draw_dependency_release_issue'"
                + " AND state_value=OLD.issue) BEGIN SELECT RAISE(ABORT,'CP12_DRAW_DEPENDENCY_IN_USE'); END");
    }

    /** Preserve exactly the evicted input before deletion, in the SAME writer transaction.
     * Do not copy provider raw_json. All first-observation and label boundaries are retained.
     */
    static String preserveIfReferencedWithinWrite(SQLiteDatabase db, long rowid, String issue) {
        requireWriter(db);
        Reference reference = referenceSql(db, "?");
        String[] issues = new String[reference.count];
        java.util.Arrays.fill(issues, issue);
        try (Cursor referenced = db.rawQuery("SELECT 1 WHERE " + reference.sql, issues)) {
            if (!referenced.moveToFirst()) return null;
        }
        String inputHash;
        try (Cursor row = db.rawQuery("SELECT " + COLUMNS + " FROM draws WHERE rowid=? AND issue=? AND dirty=0",
                new String[]{Long.toString(rowid), issue})) {
            if (!row.moveToFirst()) throw new IllegalStateException("CP12_DRAW_DEPENDENCY_SOURCE_MISSING");
            inputHash = inputHash(row);
        }
        db.execSQL("INSERT OR IGNORE INTO " + TABLE + "(" + COLUMNS + ",input_hash,retained_at) SELECT "
                + COLUMNS + ",?,? FROM draws WHERE rowid=? AND issue=? AND dirty=0",
                new Object[]{inputHash, System.currentTimeMillis(), rowid, issue});
        try (Cursor copied = db.rawQuery("SELECT " + COLUMNS + ",input_hash FROM " + TABLE + " WHERE issue=?",
                new String[]{issue})) {
            if (!copied.moveToFirst() || !inputHash.equals(copied.getString(20))
                    || !inputHash.equals(inputHash(copied)))
                throw new IllegalStateException("CP12_DRAW_DEPENDENCY_COPY_DRIFT");
        }
        return inputHash;
    }

    static void verifyEvictedWithinWrite(SQLiteDatabase db,String issue,String hash) {
        if(hash==null)return;
        requireWriter(db);
        // Re-read through the very same source used by post-settlement consumers.
        try(Cursor c=db.rawQuery("SELECT "+COLUMNS+" FROM "+SOURCE+" WHERE issue=?",new String[]{issue})){
            if(!c.moveToFirst()||!hash.equals(inputHash(c))||c.moveToNext())
                throw new IllegalStateException("CP12_EVICTED_DEPENDENCY_INVISIBLE");
        }
    }

    /** Release a bounded number only after ALL actual consumers have released the input.
     * Labels, predictions, tasks, receipts and results are never changed by this operation.
     */
    static int releaseConsumedWithinWrite(SQLiteDatabase db, int limit) {
        requireWriter(db);
        // A critical-only upgrade may rotate the hot tail before the optional
        // delivery owner has installed its queue. An absent queue has no ACKs
        // to retire. Never swallow a malformed queue or skip the reference proof.
        try(Cursor schema=db.rawQuery("SELECT type FROM sqlite_master WHERE name='r24_post_retry' COLLATE NOCASE",null)){
            if(schema.moveToFirst()){
                if(!"table".equals(schema.getString(0)))throw new IllegalStateException("R35_DRAW_RETRY_SCHEMA");
                try(Cursor oldest=db.rawQuery("SELECT issue FROM draws ORDER BY issue ASC LIMIT 1",null)){
                    if(oldest.moveToFirst())com.ethk3.novaonepro.r952.PostQueueR24.trim(db,oldest.getString(0));
                }
            }
        }
        Reference reference = referenceSql(db, "e.issue");
        List<String> releasable = new ArrayList<>();
        // LIMIT after the dependency predicate walks the entire pinned prefix
        // on every rotation. Limit inspected inputs instead. This cursor affects
        // scheduling only. Every deletion still needs the full negative proof.
        String after = "";
        try (Cursor c = db.rawQuery("SELECT state_value FROM app_state WHERE state_key='r24_dependency_sweep'", null)) {
            if (c.moveToFirst() && !c.isNull(0) && TargetIssueResolver.isValid(c.getString(0)))
                after = c.getString(0);
        }
        int remaining = Math.max(1, Math.min(32, limit));
        String last = "";
        for (int pass = 0; pass < 2 && remaining > 0; pass++) {
            if (pass == 1 && after.isEmpty()) break;
            // Disjoint ranges in the same writer, including a wrap after a
            // retired cursor row. Never touch the same retained input twice.
            String bound = pass == 0 ? ">" : "<=";
            String sql = "SELECT e.issue, NOT (" + reference.sql + ") FROM " + TABLE
                    + " e WHERE e.issue " + bound + " ? ORDER BY e.issue LIMIT " + remaining;
            try (Cursor rows = db.rawQuery(sql, new String[]{after})) {
                while (rows.moveToNext()) {
                    last = rows.getString(0);
                    remaining--;
                    if (!rows.isNull(1) && rows.getInt(1) == 1) releasable.add(last);
                }
            }
        }
        if (!after.equals(last)) {
            db.execSQL("INSERT OR REPLACE INTO app_state(state_key,state_value,updated_at)"
                    + " VALUES('r24_dependency_sweep',?,?)", new Object[]{last, System.currentTimeMillis()});
        }
        int removed = 0;
        for (String issue : releasable) {
            db.execSQL("INSERT OR REPLACE INTO app_state(state_key,state_value,updated_at)"
                    + " VALUES('cp12_draw_dependency_release_issue',?,?)", new Object[]{issue, System.currentTimeMillis()});
            try { removed += db.delete(TABLE, "issue=?", new String[]{issue}); }
            finally { db.execSQL("DELETE FROM app_state WHERE state_key='cp12_draw_dependency_release_issue'"); }
        }
        return removed;
    }

    private static final class Reference {
        final String sql; final int count;
        Reference(List<String> clauses) {
            StringBuilder joined = new StringBuilder();
            for (String clause : clauses) {
                if (joined.length() > 0) joined.append(" OR ");
                joined.append(clause);
            }
            sql = joined.toString(); count = clauses.size();
        }
    }
    /** Critical ingress must also work before the additive Research schema is ready.
     * Missing optional tables have no inputs to preserve. An incomplete pin pair is
     * rejected, rather than losing a real reference. No hot-path DDL is performed.
     */
    private static Reference referenceSql(SQLiteDatabase db,String issue) {
        Set<String> installed = new HashSet<>();
        try (Cursor schema = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name IN("
                + "'r27_live_frozen','r27_live_shadow','r31_lineage_cost_r24','r31_lineage_claim_r24','r29_control_scope_r24','r29_qual_receipt','r29_qual_conflict','r29_qual_calendar','r27_eprocess',"
                + "'r31_improvement_registration','r31_improvement_claim','r31_improvement_pending_r24','r29_qual_cursor','r29_pending_draw',"
                + "'r24_matrix_pair_stage','research_matrix_input_cp12','research_matrix_spec_cp12','r24_rolling_duty','r24_rolling_gap','research_rolling_event_r343','r24_rolling_index',"
                + "'research_training_protocol_v2','research_development_receipt_v2','r952_candidate','research_rolling_head_r343',"
                + "'r24_post_retry','v57_research_input_pin_r967','v57_research_task_r967','r952_candidate_predraw',"
                + "'r958_frozen_predraw','r952_research_outbox','atomic_tool_context_r943','r26_feedback','r31_feedback_event','r31_feedback_receipt',"
                + "'v57_algorithm_predraw_r908','v57_research_predraw_r817','research_new_asset_freeze_v41',"
                + "'r24_feedback_input','research_projection_ack_v2','research_feedback_rejection_cp12',"
                + "'research_fixed_pair_r932','research_candidate_cal_observation_r932','research_candidate_cal_study_r932',"
                + "'research_challenge_prediction_r932','research_legacy_asset_head_audit_r80','research_bound_source_r80','research_bound_cohort_r80','research_bound_input_r80','r80_probe_forecast','r80_probe_label','su1_live_target','su1_pending_settlement','su1_opportunity','su1_opportunity_outcome','research_rolling_version_r343','research_rolling_offer_r343','research_rolling_frozen_publication_r343','research_rolling_publication_reject_r343')",null)) {
            while(schema.moveToNext())installed.add(schema.getString(0));
        }
        List<String> clauses = new ArrayList<>();
        // R343: retain only exact original range dependencies outside the unchanged
        // 5000-row hot window. Never synthesize draws or broaden normal history reads.
        if(installed.contains("research_rolling_version_r343")){
            String unfinished="v.state IN('FEATURES','TRAINING')";
            if(installed.contains("research_rolling_offer_r343")){
                String unresolved="EXISTS(SELECT 1 FROM research_rolling_offer_r343 o WHERE o.version_id=v.version_id)";
                if(installed.contains("research_rolling_frozen_publication_r343"))unresolved+=" AND NOT EXISTS(SELECT 1 FROM research_rolling_frozen_publication_r343 p WHERE p.version_id=v.version_id)";
                if(installed.contains("research_rolling_publication_reject_r343"))unresolved+=" AND NOT EXISTS(SELECT 1 FROM research_rolling_publication_reject_r343 r WHERE r.version_id=v.version_id)";
                unfinished+=" OR (v.state='COMPLETE' AND "+unresolved+")";
            }
            // Exactly one issue placeholder per clause, matching Reference.count.
            clauses.add("EXISTS(SELECT 1 FROM research_rolling_version_r343 v WHERE "+issue+" BETWEEN v.input_first_issue AND v.cutoff_issue AND ("+unfinished+"))");
        }

        // Before a version exists there is no input_first_issue to pin. Keep
        // the bounded SCDEV1 source envelope of pending or unscanned duties.
        // One retained row is shared by all consumers until the last release.
        if(installed.contains("r24_rolling_duty")){
            String projected="(SELECT "+issue+" AS ref) x";
            String ceiling="strftime('%Y%m%d',substr(x.ref,1,4)||'-'||substr(x.ref,5,2)||'-'||substr(x.ref,7,2),"
                    +"'+'||CAST((CAST(substr(x.ref,9) AS INTEGER)+4998)/1440 AS INTEGER)||' days')"
                    +"||printf('%04d',1+(CAST(substr(x.ref,9) AS INTEGER)+4998)%1440)";
            clauses.add("EXISTS(SELECT 1 FROM "+projected+" JOIN r24_rolling_duty q"
                    +" ON q.target BETWEEN x.ref AND "+ceiling+" WHERE q.state IN('QUEUED','WAIT'))");
            if(installed.contains("research_rolling_event_r343")){
                clauses.add("EXISTS(SELECT 1 FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t WHERE t.target_issue="+issue
                        +" AND t.status='COMPLETED' AND NOT EXISTS(SELECT 1 FROM research_rolling_event_r343 l"
                        +" WHERE l.target_issue=t.target_issue))");
                if(installed.containsAll(java.util.Arrays.asList("research_training_protocol_v2","research_development_receipt_v2",
                        "r952_candidate","research_rolling_head_r343","r24_rolling_index")))
                    clauses.add("EXISTS(SELECT 1 FROM "+projected+" JOIN research_rolling_event_r343 l"
                            +" ON l.target_issue BETWEEN x.ref AND "+ceiling
                            +" WHERE EXISTS(SELECT 1 FROM research_training_protocol_v2 p"
                            +" JOIN research_development_receipt_v2 u ON u.protocol_hash=p.protocol_hash"
                            +" JOIN r952_candidate r ON r.candidate_id=p.candidate_id"
                            +" LEFT JOIN research_rolling_head_r343 h ON h.candidate_id=p.candidate_id"
                            +" WHERE r.state NOT IN('QUARANTINED','QUALITY_PRUNED','RESOURCE_RETIRED')"
                            +" AND l.target_issue>coalesce(nullif(h.through_issue,''),p.validation_last)"
                            +" AND NOT EXISTS(SELECT 1 FROM r24_rolling_duty q WHERE q.candidate=p.candidate_id"
                            +" AND q.protocol=p.protocol_hash AND q.target=l.target_issue)))");
            }
        }
        if(installed.contains("r24_feedback_input"))
            clauses.add("EXISTS(SELECT 1 FROM r24_feedback_input o WHERE o.target_issue="+issue
                    +" AND o.state IN('CHECKING','WAIT'))");
        if(installed.containsAll(java.util.Arrays.asList("research_fixed_pair_r932","research_projection_ack_v2",
                "research_feedback_rejection_cp12")))
            clauses.add("EXISTS(SELECT 1 FROM research_fixed_pair_r932 p WHERE p.target_issue="+issue
                    +" AND p.candidate_hit IN(0,1) AND p.settled_at>0 AND NOT EXISTS(SELECT 1 FROM research_projection_ack_v2 a"
                    +" WHERE a.source_hash=p.candidate_hash AND a.consumer='RESEARCH_FEEDBACK_CP12')"
                    +" AND NOT EXISTS(SELECT 1 FROM research_feedback_rejection_cp12 r WHERE r.window_id=p.window_id"
                    +" AND r.target_issue=p.target_issue))");
        // Pending paired matrix inputs use this same authenticated tail. Acknowledging a matrix
        // releases its pin in the projection transaction, independent of the forecast feedback owner.
        if(installed.contains("r24_matrix_pair_stage"))
            clauses.add("EXISTS(SELECT 1 FROM r24_matrix_pair_stage WHERE issue="+issue+")");
        if(installed.contains("research_matrix_input_cp12")&&installed.contains("research_matrix_spec_cp12"))
            clauses.add("EXISTS(SELECT 1 FROM research_matrix_input_cp12 i JOIN research_matrix_spec_cp12 s"
                    +" ON s.matrix_id=i.matrix_id WHERE i.state='READY' AND i.source_issue="+issue
                    +" AND s.matrix_type IN ('CoOccurrenceMatrix','CandidateSimilarityMatrix','CandidateDiversityMatrix',"
                    +"'ParentChildMatrix','TeacherMatrix'))");
        // Native delivery still needs the original draw after the hot 5000-row window rotates.
        // These are original-owner pins, not another history or training stream.
        if(installed.contains("r26_feedback"))clauses.add("EXISTS(SELECT 1 FROM "+SOURCE+" d WHERE d.issue="+issue
                +" AND d.dirty=0 AND NOT EXISTS(SELECT 1 FROM r26_feedback f WHERE f.source_hash=d.draw_hash_v2))");
        if(installed.contains("r26_feedback")&&installed.contains("r31_feedback_event"))clauses.add("EXISTS(SELECT 1 FROM r26_feedback f JOIN "+SOURCE+" d ON d.draw_hash_v2=f.source_hash WHERE d.issue="+issue+" AND NOT EXISTS(SELECT 1 FROM r31_feedback_event e WHERE e.kind='DRAW_LABEL_REVEALED' AND e.legacy_event_id=f.event_id))");
        if(installed.contains("r31_feedback_event")!=installed.contains("r31_feedback_receipt"))
            throw new IllegalStateException("R335_DRAW_DEPENDENCY_PARTIAL_FEEDBACK_SCHEMA");
        if(installed.contains("r31_feedback_event")){
            clauses.add("EXISTS(SELECT 1 FROM r31_feedback_event e WHERE e.issue="+issue
                +" AND e.kind='FROZEN_RESULT' AND NOT EXISTS(SELECT 1 FROM r31_feedback_receipt r WHERE r.event_id=e.event_id AND r.consumer_version='"+FrozenFeedbackProofR335.RESIDUAL_CONSUMER+"'))");
            clauses.add("EXISTS(SELECT 1 FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" s JOIN "+DbHelper.TABLE_R35_OOS_LABEL+" o"
                +" ON o.target_issue=s.target_issue AND o.game_code=s.game_code AND o.base_issue=s.base_issue"
                +" WHERE s.target_issue="+issue+" AND s.settled=1 AND s.pre_draw_frozen=1 AND o.strict_oos=1 AND o.pre_draw_frozen=1"
                +" AND s.commit_at>0 AND s.deadline_at>0 AND s.commit_at<s.deadline_at"
                +" AND NOT EXISTS(SELECT 1 FROM r31_feedback_event e WHERE e.kind='FROZEN_RESULT' AND e.issue=s.target_issue AND e.canonical_hash=s.record_hash))");
        }
        if(installed.contains("su1_live_target"))clauses.add("EXISTS(SELECT 1 FROM su1_live_target s WHERE s.target_issue="+issue+" AND s.completed_at IS NULL)");
        if(installed.contains("su1_pending_settlement"))clauses.add("EXISTS(SELECT 1 FROM su1_pending_settlement s WHERE CAST(s.target_issue AS TEXT)="+issue+")");
        if(installed.contains("su1_opportunity")&&installed.contains("su1_opportunity_outcome"))clauses.add("EXISTS(SELECT 1 FROM su1_opportunity s WHERE CAST(s.target_issue AS TEXT)="+issue+" AND NOT EXISTS(SELECT 1 FROM su1_opportunity_outcome o WHERE o.opportunity_id=s.opportunity_id))");
        if(installed.contains("v57_research_input_pin_r967")!=installed.contains("v57_research_task_r967"))
            throw new IllegalStateException("CP12_DRAW_DEPENDENCY_PARTIAL_PIN_SCHEMA");
        if(installed.contains("v57_research_input_pin_r967"))clauses.add("EXISTS(SELECT 1 FROM v57_research_input_pin_r967 p"
                + " JOIN v57_research_task_r967 t ON t.task_id=p.task_id WHERE p.source_table='draws' AND p.source_issue=" + issue
                + " AND t.status NOT IN('COMPLETED','EXPIRED','FAILED_TERMINAL'))");
        if(installed.contains("r24_post_retry"))clauses.add("EXISTS(SELECT 1 FROM r24_post_retry q WHERE q.target="+issue+" AND q.state IN('REGISTERED','RETRY','RUNNING'))");
        if(installed.contains("r952_candidate_predraw"))clauses.add("EXISTS(SELECT 1 FROM r952_candidate_predraw p WHERE p.target_issue=" + issue + " AND p.settled=0)");
        if(installed.contains("r958_frozen_predraw"))clauses.add("EXISTS(SELECT 1 FROM r958_frozen_predraw p WHERE p.target_issue=" + issue + " AND p.settled=0)");
        if(installed.contains("r952_research_outbox"))clauses.add("EXISTS(SELECT 1 FROM r952_research_outbox o WHERE o.target_issue=" + issue
                + " AND o.state NOT IN('COMPLETED','DEPENDENCY_RETIRED'))");
        // Unsettled bound sources need original draw input. Settled sources contain
        // their own immutable authoritative label snapshot. Optional research
        // tables may be absent during critical-only draw ingress/startup.
        if(installed.contains("research_legacy_asset_head_audit_r80")&&installed.contains("research_new_asset_freeze_v41"))clauses.add("EXISTS(SELECT 1 FROM research_new_asset_freeze_v41 p JOIN research_legacy_asset_head_audit_r80 a ON a.asset_id=p.asset_id WHERE p.target_issue="+issue+" AND p.hit_label IN(0,1) AND a.status IN('COPYING','RUNNING','STALE'))");
        if(installed.contains("research_bound_source_r80"))clauses.add("EXISTS(SELECT 1 FROM research_bound_source_r80 p WHERE p.target_issue=" + issue + " AND p.settled=0 AND p.proof_error='')");
        if(installed.contains("research_bound_cohort_r80")&&installed.contains("research_bound_input_r80"))clauses.add("EXISTS(SELECT 1 FROM research_bound_input_r80 i JOIN research_bound_cohort_r80 c ON c.cohort_hash=i.cohort_hash WHERE i.target_issue="+issue+" AND c.state IN('READY','PROPOSED') AND i.target_issue<=c.selection_issue AND i.target_issue IN(SELECT f.target_issue FROM research_bound_input_r80 f WHERE f.cohort_hash=c.cohort_hash AND f.target_issue<=c.selection_issue ORDER BY f.target_issue DESC LIMIT 921))");
        if(installed.contains("r80_probe_forecast")){
            // A partial optional schema must preserve input rather than fail ingress.
            String unresolved=installed.contains("r80_probe_label")
                    ? " AND NOT EXISTS(SELECT 1 FROM r80_probe_label l WHERE l.forecast_hash=p.forecast_hash)" : "";
            clauses.add("EXISTS(SELECT 1 FROM r80_probe_forecast p WHERE p.target_issue=" + issue + unresolved + ")");
        }
        String[][] pendingLabels = {
            {"atomic_tool_context_r943", "hit=-1"},
            {"v57_algorithm_predraw_r908", "hit_label=-1"},
            {"v57_research_predraw_r817", "hit_label=-1"},
            {"research_new_asset_freeze_v41", "hit_label=-1"},
            {"research_fixed_pair_r932", "(candidate_hit<0 OR champion_hit<0)"},
            {"research_candidate_cal_observation_r932", "hit=-1"},
            {"research_challenge_prediction_r932", "hit=-1"}
        };
        for (String[] pending : pendingLabels) if (installed.contains(pending[0]))
            clauses.add("EXISTS(SELECT 1 FROM " + pending[0] + " p WHERE p.target_issue="
                    + issue + " AND " + pending[1] + ")");
        // A settled CAL label still needs its original observation clock until the
        // fixed fit has authenticated all 241 inputs. Do not release that input
        // merely because settlement was faster than the research fitting worker.
        if(installed.contains(CandidateCalibrationR932.OBS)&&installed.contains(CandidateCalibrationR932.STUDY))
            clauses.add("EXISTS(SELECT 1 FROM "+CandidateCalibrationR932.OBS+" p JOIN "+CandidateCalibrationR932.STUDY
                    +" s ON s.study_hash=p.study_hash WHERE p.target_issue="+issue
                    +" AND p.hit IN(0,1) AND s.state IN('COLLECTING','READY'))");
        clauses.add("EXISTS(SELECT 1 FROM " + DbHelper.TABLE_R36_SETTLEMENT_TASK + " t WHERE t.target_issue=" + issue
                + " AND t.status NOT IN('COMPLETED','FAILED_TERMINAL','NO_PREDRAW_CANONICAL_TERMINAL','INVALID_DRAW_TERMINAL'))");
        clauses.add("EXISTS(SELECT 1 FROM " + DbHelper.TABLE_R35_SHADOW_OBSERVATION + " s WHERE s.target_issue=" + issue
                + " AND s.pre_draw_frozen=1 AND s.settled=0)");
        clauses.add("EXISTS(SELECT 1 FROM " + DbHelper.TABLE_TRADES + " t WHERE t.target_issue=" + issue + " AND t.settled=0)");
        clauses.add("EXISTS(SELECT 1 FROM " + DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB + " j WHERE j.target_issue=" + issue
                + " AND j.status NOT IN('COMPLETED','FAILED_TERMINAL'))");
        // One indexed seek by target. An installation can receive a draw before
        // the optional laboratory, or even its qualification tables, exist.
        if(installed.contains("r27_live_frozen")){
            StringBuilder held=new StringBuilder("EXISTS(SELECT 1 FROM r27_live_frozen fr WHERE fr.target_issue=")
                    .append(issue).append(" AND (fr.hit IN(-2,-1)");
            if(installed.contains("r29_qual_calendar")||installed.contains("r27_eprocess")){
                held.append(" OR (");
                if(installed.contains("r29_qual_calendar"))
                    held.append("EXISTS(SELECT 1 FROM r29_qual_calendar qc WHERE qc.experiment_id=fr.policy_hash AND qc.first_ordinal<=fr.target_ordinal)");
                else held.append("EXISTS(SELECT 1 FROM r27_eprocess qs WHERE qs.policy_hash=fr.policy_hash)");
                if(installed.contains("r29_qual_receipt"))
                    held.append(" AND NOT EXISTS(SELECT 1 FROM r29_qual_receipt qr WHERE qr.experiment_id=fr.policy_hash AND qr.target_ordinal=fr.target_ordinal AND qr.target_issue=fr.target_issue)");
                held.append(")");
            }
            if(installed.contains("r31_lineage_cost_r24")&&installed.contains("r31_lineage_claim_r24"))
                held.append(" OR EXISTS(SELECT 1 FROM r31_lineage_cost_r24 lc WHERE lc.id=fr.policy_hash||'/'||fr.target_ordinal")
                        .append(" AND NOT EXISTS(SELECT 1 FROM r31_lineage_claim_r24 ld WHERE ld.id=lc.task))");
            // A consumed pair remains recheckable while its experiment is
            // live. This is a dependency pin only, never a second training feed.
            if(installed.contains("r29_control_scope_r24")&&installed.contains("r27_live_shadow"))
                held.append(" OR EXISTS(SELECT 1 FROM r29_control_scope_r24 p JOIN r27_live_shadow s ON s.policy_hash=p.id")
                        .append(" WHERE p.id=fr.policy_hash AND p.first_ordinal<=fr.target_ordinal")
                        .append(" AND s.status IN('ACTIVE','ACTIVE_REPAIR1'))");
            if(installed.contains("r29_qual_conflict"))
                held.append(" OR EXISTS(SELECT 1 FROM r29_qual_conflict x WHERE x.experiment_id=fr.policy_hash AND x.target_ordinal=fr.target_ordinal AND x.resolved_at=0)");
            if(installed.contains("r31_improvement_registration")){
                held.append(" OR EXISTS(SELECT 1 FROM r31_improvement_registration ir WHERE ir.segment_key='R31_NATURAL_CALENDAR_BLOCK:'||CAST(fr.target_ordinal/720 AS INTEGER)")
                        .append(" AND (ir.parent_runtime_id=fr.policy_hash OR ir.child_runtime_id=fr.policy_hash)");
                if(installed.contains("r31_improvement_claim")){
                    held.append(" AND (NOT EXISTS(SELECT 1 FROM r31_improvement_claim ic WHERE ic.segment_key=ir.segment_key)");
                    if(installed.contains("r31_improvement_pending_r24"))
                        held.append(" OR EXISTS(SELECT 1 FROM r31_improvement_pending_r24 ip WHERE ip.segment_key=ir.segment_key)");
                    held.append(")");
                }
                held.append(")");
            }
            clauses.add(held.append("))").toString());
        }
        if(installed.contains("r29_pending_draw"))
            clauses.add("EXISTS(SELECT 1 FROM r29_pending_draw pd WHERE pd.target_issue="+issue+" AND pd.resolved_at=0)");
        // An archived freeze can be absent from the live table during recovery.
        if(installed.contains("r29_qual_cursor"))
            clauses.add("EXISTS(SELECT 1 FROM r29_qual_cursor qc WHERE qc.blocked_ordinal=(SELECT "
                    +com.ethk3.novaonepro.strategyv2.ResearchInputPinR30R1.ordinal("key24")
                    +" FROM (SELECT "+issue+" AS issue) key24) AND qc.blocked_reason IN('MISSING_OPPORTUNITY','ACT_PENDING_DRAW','ACT_PENDING_SETTLE','CONFLICT'))");
        return new Reference(clauses);
    }

    /** One page of settlement inputs. The view deliberately hides a retained
     * duplicate while the hot row exists. Compare both originals independently
     * here so an imported hot row cannot silently shadow conflicting evidence. */
    public static final class OriginalR24 {
        public final String issue, hash;
        public final long opened, seen, fetched;
        private final int[] values;
        private final long sourceRow;
        private final String sourceLine;
        private OriginalR24(Models.Draw d, long seen, String hash) {
            issue=d.issue; opened=d.openTime; fetched=d.fetchTime; this.seen=seen;
            this.hash=hash; values=d.numbers.clone();sourceRow=d.id;sourceLine=d.sourceLine;
        }
        Models.Draw draw(){
            Models.Draw value=new Models.Draw();
            value.issue=issue;value.openTime=opened;value.fetchTime=fetched;
            value.id=sourceRow;value.numbers=values.clone();value.sourceLine=sourceLine;
            return value;
        }
        public int at(int position){return position<1||position>10?-1:values[position-1];}
    }
    public static java.util.Map<String,OriginalR24> originalsR24(SQLiteDatabase db,
            java.util.Collection<String> requested) {
        java.util.Map<String,OriginalR24> result=new java.util.LinkedHashMap<>();
        List<String> unique=new ArrayList<>(new java.util.LinkedHashSet<>(requested));
        for(int start=0;start<unique.size();start+=240){
            List<String> part=unique.subList(start,Math.min(start+240,unique.size()));
            String filter=" WHERE issue IN ("+String.join(",",java.util.Collections.nCopies(part.size(),"?"))+")";
            List<String> args=new ArrayList<>(part);args.addAll(part);
            Set<String> invalid=new HashSet<>();
            try(Cursor c=db.rawQuery("SELECT "+COLUMNS+",NULL,0 FROM "+SOURCE+filter
                    +" UNION ALL SELECT "+COLUMNS+",input_hash,1 FROM "+TABLE+filter,args.toArray(new String[0]))){
                while(c.moveToNext()){
                    String issue=c.getString(1);
                    boolean exact=true;
                    for(int i=0;i<=18;i++)if(i!=1&&i!=4&&i!=16&&c.getType(i)!=Cursor.FIELD_TYPE_INTEGER)exact=false;
                    Models.Draw d=new Models.Draw();d.issue=issue;d.id=c.getLong(0);d.openTime=c.getLong(2);
                    d.fetchTime=c.getLong(3);d.sourceLine=c.getString(4);
                    for(int i=0;i<10;i++){
                        long n=c.getLong(5+i);
                        if(n<1||n>10)exact=false;
                        d.numbers[i]=(int)n;
                    }
                    long seen=c.getLong(17);String hash=inputHash(c);
                    OriginalR24 prior=result.get(issue);
                    if(!exact||!TargetIssueResolver.isValid(issue)||!d.isValid()||c.getLong(15)!=0
                            ||seen<=0||d.fetchTime<=0||d.openTime<=0
                            ||c.getLong(18)!=DrawHashR36.CURRENT_VERSION||!DrawHashR36.sha256V2(d).equals(c.getString(19))
                            ||c.getInt(21)!=0&&!hash.equals(c.getString(20))
                            ||prior!=null&&!prior.hash.equals(hash)){
                        invalid.add(issue);
                    }else if(c.getInt(21)==0)result.put(issue,new OriginalR24(d,seen,hash));
                }
            }
            for(String issue:invalid)result.remove(issue);
        }
        return java.util.Collections.unmodifiableMap(result);
    }

    private static String inputHash(Cursor row) {
        Object[] values=new Object[20];
        for(int i=0;i<values.length;i++)values[i]=row.isNull(i)?null:row.getString(i);
        return inputHash(values);
    }
    private static String inputHash(Object[] values){
        StringBuilder framed = new StringBuilder("CP12_DRAW_DEPENDENCY_INPUT_V1");
        for (Object cell:values) {
            String value=cell==null?null:cell.toString();
            framed.append('|');
            if (value == null) framed.append("-1:");
            else framed.append(value.length()).append(':').append(value);
        }
        return V51ChecksumEngine.sha256(framed.toString());
    }

    // Keep a cold original exclusively as a dependency of a pending consumer.
    // This owner cannot reinsert a draw into live history or mint a transport.
    static String restoreColdR35(SQLiteDatabase db,SettlementArchiveR35.Row row,long now)throws java.io.IOException{
        requireWriter(db);
        if(!SettlementArchiveR35.D.equals(row.table))throw new java.io.IOException("R35_RETENTION_DRAW_TABLE");
        Object[] values=row.values();
        Models.Draw d=new Models.Draw();
        d.issue=row.target;d.openTime=row.integer("open_time");d.fetchTime=row.integer("fetch_time");
        String hash=row.text("draw_hash_v2");
        for(int k=0;k<10;k++){
            long n=row.integer("n"+(k+1));
            if(n<1||n>10)throw new java.io.IOException("R35_RETENTION_DRAW_DOMAIN");
            d.numbers[k]=(int)n;
        }
        long seen=row.integer("first_seen_at");
        if(!d.isValid()||!hash.equals(DrawHashR36.sha256V2(d))||row.integer("draw_hash_version")!=2
                ||row.integer("dirty")!=0||row.integer("_id")!=row.index.rowId||row.index.rowId<=0
                ||!FrozenFeedbackProofR335.observedLabelTime(d.openTime,seen,now)
                ||d.fetchTime<seen||d.fetchTime>now||values[4]!=null&&!(values[4] instanceof String)
                ||values[16]!=null&&!(values[16] instanceof String))
            throw new java.io.IOException("R35_RETENTION_DRAW_INVALID");
        try(Cursor c=db.rawQuery("SELECT draw_hash FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK
                +" WHERE target_issue=? UNION ALL SELECT canonical_draw_hash FROM "+DbHelper.TABLE_R811_DRAW_CANONICAL
                +" WHERE target_issue=?",new String[]{row.target,row.target})){
            while(c.moveToNext())if(!DrawHashR36.matchesPersisted(c.getString(0),1,d))
                throw new java.io.IOException("R35_RETENTION_DRAW_REVISED");
        }
        String fingerprint=inputHash(values);
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+SOURCE+" WHERE issue=?",new String[]{row.target})){
            if(!c.moveToFirst()){
                Object[] args=java.util.Arrays.copyOf(values,22);
                args[20]=fingerprint;args[21]=now;
                db.execSQL("INSERT INTO "+TABLE+"("+COLUMNS+",input_hash,retained_at) VALUES("
                        +String.join(",",java.util.Collections.nCopies(args.length,"?"))+")",args);
            }
        }
        OriginalR24 check=originalsR24(db,java.util.Collections.singleton(row.target)).get(row.target);
        if(check==null||!fingerprint.equals(check.hash))throw new IllegalStateException("R35_ARCHIVE_OVERLAP");
        return fingerprint;
    }
    /** Narrow indexed read for calibration's prospective-time revalidation.
     * The immutable input hash includes source timestamps as well as the outcome;
     * a positive open_time alone cannot authenticate an evicted draw.
     */
    /** Read one authenticated observation through the original retention owner. */
    public static Models.Draw verifiedDrawR24(SQLiteDatabase db,String issue){
        return verifiedDrawR24(db,issue,false);
    }
    /** Same authenticated original owner as settlement feedback, including legacy hashes. */
    public static Models.Draw formalDrawR24(SQLiteDatabase db,String issue){
        return verifiedDrawR24(db,issue,true);
    }
    static Models.Draw feedbackDrawR24(SQLiteDatabase db,String issue){
        return verifiedDrawR24(db,issue,true);
    }
    private static Models.Draw verifiedDrawR24(SQLiteDatabase db,String issue,boolean formal){
        try(Cursor c=db.rawQuery("SELECT "+COLUMNS+" FROM "+SOURCE+" WHERE issue=?",new String[]{issue})){
            if(!c.moveToFirst())return null;
            if(c.getInt(15)!=0||c.getLong(2)<=0L){
                if(formal)throw new IllegalStateException("RESEARCH_DRAW_PROOF");
                return null;
            }
            Models.Draw draw=new Models.Draw();draw.issue=c.getString(1);draw.openTime=c.getLong(2);
            draw.id=c.getLong(0);draw.fetchTime=c.getLong(3);draw.sourceLine=c.getString(4);
            for(int i=0;i<10;i++)draw.numbers[i]=c.getInt(5+i);
            if(!draw.isValid()||!TargetIssueResolver.isValid(draw.issue)||!issue.equals(draw.issue)
                    ||!(c.getInt(18)==DrawHashR36.CURRENT_VERSION&&DrawHashR36.sha256V2(draw).equals(c.getString(19))
                       ||formal&&c.getInt(18)==1&&(c.isNull(19)||c.getString(19).isEmpty()
                       ||DrawHashR36.matchesPersisted(c.getString(19),1,draw)))){
                if(formal)throw new IllegalStateException("RESEARCH_DRAW_PROOF");
                return null;
            }
            String input=inputHash(c);
            if(c.moveToNext())return null;
            try(Cursor row=db.rawQuery("SELECT input_hash FROM "+TABLE+" a WHERE a.issue=?"
                    +" AND NOT EXISTS(SELECT 1 FROM draws h WHERE h.issue=a.issue)",new String[]{issue})){
                if(row.moveToFirst()&&!input.equals(row.getString(0))){
                    if(formal)throw new IllegalStateException("RESEARCH_DRAW_PROOF");
                    return null;
                }
            }
            return draw;
        }
    }
    public static void verifyRangeR24(SQLiteDatabase db,String first,String last){
        try(Cursor c=db.rawQuery("SELECT "+COLUMNS+",input_hash FROM "+TABLE+" a WHERE issue>=? AND issue<=?"
                +" AND NOT EXISTS(SELECT 1 FROM draws h WHERE h.issue=a.issue) ORDER BY issue LIMIT 5001",
                new String[]{first,last})){
            for(int i=0;c.moveToNext();i++)
                if(i>=5000||!inputHash(c).equals(c.getString(20)))throw new IllegalStateException("RETAINED_DRAW_HASH_DRIFT");
        }
    }
    static long verifiedOpenTimeR77(SQLiteDatabase db,String issue) {
        try(Cursor row=db.rawQuery("SELECT "+COLUMNS+",input_hash FROM "+TABLE+" WHERE issue=?",new String[]{issue})){
            if(!row.moveToFirst())return 0L;
            Models.Draw draw=new Models.Draw();draw.issue=row.getString(1);draw.openTime=row.getLong(2);
            for(int i=0;i<10;i++)draw.numbers[i]=row.getInt(5+i);
            int version=row.getInt(18);String hash=row.getString(19),input=row.getString(20);
            if(!issue.equals(draw.issue)||!TargetIssueResolver.isValid(draw.issue)||!draw.isValid()
                    ||row.getInt(15)!=0||draw.openTime<=0L||input==null||!input.matches("[0-9a-f]{64}")
                    ||!input.equals(inputHash(row))||(version!=1&&version!=DrawHashR36.CURRENT_VERSION)
                    ||((version>=DrawHashR36.CURRENT_VERSION||(hash!=null&&!hash.isEmpty()))
                        &&!DrawHashR36.sha256V2(draw).equals(hash)))
                throw new IllegalStateException("R77_CAL_RETAINED_INPUT_INVALID");
            return draw.openTime;
        }
    }
    private static void requireWriter(SQLiteDatabase db) {
        if (db == null || !db.inTransaction()) throw new IllegalStateException("CP12_DRAW_DEPENDENCY_WRITER");
    }
}
