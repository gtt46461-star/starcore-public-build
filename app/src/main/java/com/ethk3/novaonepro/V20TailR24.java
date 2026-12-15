package com.ethk3.novaonepro;

/**
 * One ordered source for new CREATE statements and the original additive V20 units.
 * Existing files still visit each column through the legacy writer and its schema
 * journal. Never change a declared type or default on a historical table.
 */
final class V20TailR24 {
    private V20TailR24() {}

    interface Column {
        void add(String name, String type);
    }

    static String[] tables() {
        return new String[] {
            DbStore.V20_TABLE_PRE_DRAW_FEATURE,
            DbStore.V20_TABLE_PRE_DRAW_NUMBER_SAMPLE,
            DbStore.V20_TABLE_FULL_CANDIDATE_SCAN,
            DbStore.V20_TABLE_CANDIDATE_AUDIT,
            DbStore.V20_TABLE_CAUSAL_FACTOR_MATRIX,
            DbStore.V20_TABLE_POSITION_CAUSE_MATRIX,
            DbStore.V20_TABLE_TEACHER_NUMBER_MATRIX,
            DbStore.V20_TABLE_COUNTERFACTUAL_RANK,
            DbStore.V20_TABLE_THIRD_GUARD_MATRIX,
            DbStore.V20_TABLE_RULE_HEALTH_MATRIX,
            DbStore.V20_TABLE_SHADOW_HEALTH_GATE,
            DbStore.V20_TABLE_FALSE_STRONG_FREEZE,
            DbStore.V20_TABLE_SEED_CAUSE_MATRIX,
            DbStore.V20_TABLE_DYNAMIC_CAUSE_CHAIN,
            DbStore.V20_TABLE_DECISION_AUDIT,
            DbStore.V20_TABLE_REAL_TRADE_LEDGER,
        };
    }

    static void visit(Column sink) {
        // Existing historical tables need not have the generic CREATE shape.
        // Repair the original index prerequisites before the index-only unit.
        sink.add("target_issue", "TEXT");
        sink.add("state_key", "TEXT");
        sink.add("position", "INTEGER DEFAULT 0");
        sink.add("number", "INTEGER DEFAULT 0");
        sink.add("rule_key", "TEXT");
        sink.add("source_key", "TEXT");
        sink.add("false_strong_key", "TEXT");
        sink.add("updated_at", "INTEGER DEFAULT 0");
        sink.add("source_issue", "TEXT");
        sink.add("decision_id", "INTEGER DEFAULT 0");
        sink.add("trade_id", "INTEGER DEFAULT 0");

        sink.add("n1", "INTEGER DEFAULT 0");
        sink.add("n2", "INTEGER DEFAULT 0");
        sink.add("n3", "INTEGER DEFAULT 0");
        sink.add("k3_mask", "INTEGER DEFAULT 0");
        sink.add("actual_number", "INTEGER DEFAULT 0");

        sink.add("rank_no", "INTEGER DEFAULT 0");
        sink.add("rank_group", "TEXT");
        sink.add("grade", "TEXT");
        sink.add("action", "TEXT");
        sink.add("result", "TEXT");
        sink.add("settled", "INTEGER DEFAULT 0");
        sink.add("hit", "INTEGER DEFAULT 0");

        sink.add("final_p", "REAL DEFAULT 0");
        sink.add("dynamic_gate", "REAL DEFAULT 0");
        sink.add("edge", "REAL DEFAULT 0");
        sink.add("confidence", "REAL DEFAULT 0");
        sink.add("cause_score", "REAL DEFAULT 0");
        sink.add("final_cause_score", "REAL DEFAULT 0");
        sink.add("risk_score", "REAL DEFAULT 0");
        sink.add("health_score", "REAL DEFAULT 0");
        sink.add("support_score", "REAL DEFAULT 0");
        sink.add("prob_adjust", "REAL DEFAULT 0");
        sink.add("gate_adjust", "REAL DEFAULT 0");
        sink.add("risk_penalty", "REAL DEFAULT 0");

        sink.add("trend_state", "TEXT");
        sink.add("shape_state", "TEXT");
        sink.add("entropy_state", "TEXT");
        sink.add("drift_state", "TEXT");
        sink.add("cycle_state", "TEXT");
        sink.add("flow_state", "TEXT");
        sink.add("life_state", "TEXT");
        sink.add("hot_cold_state", "TEXT");
        sink.add("rank_truth_mode", "TEXT");
        sink.add("role_type", "TEXT");

        sink.add("history_count", "INTEGER DEFAULT 0");
        sink.add("window_12", "REAL DEFAULT 0");
        sink.add("window_24", "REAL DEFAULT 0");
        sink.add("window_48", "REAL DEFAULT 0");
        sink.add("window_96", "REAL DEFAULT 0");
        sink.add("window_180", "REAL DEFAULT 0");
        sink.add("window_360", "REAL DEFAULT 0");
        sink.add("window_720", "REAL DEFAULT 0");
        sink.add("state_key_12", "TEXT");
        sink.add("state_key_24", "TEXT");
        sink.add("state_key_48", "TEXT");
        sink.add("state_key_96", "TEXT");
        sink.add("state_key_360", "TEXT");
        sink.add("window_state_key", "TEXT");
        sink.add("hot_cold_slope", "REAL DEFAULT 0");
        sink.add("hot_cold_bucket", "TEXT");
        sink.add("omission_bucket", "TEXT");
        sink.add("density_bucket", "TEXT");
        sink.add("repeat_bucket", "TEXT");
        sink.add("odd_even_bias", "TEXT");
        sink.add("high_low_bias", "TEXT");
        sink.add("neighbor_tail_state", "TEXT");
        sink.add("position_crowd_state", "TEXT");
        sink.add("cross_position_sync", "TEXT");
        sink.add("cross_position_squeeze", "TEXT");
        sink.add("recent_lose_streak", "INTEGER DEFAULT 0");
        sink.add("timing_shift", "TEXT");
        sink.add("feature_distance", "REAL DEFAULT 1");
        sink.add("similar_window_sample", "INTEGER DEFAULT 0");
        sink.add("similar_window_hit", "INTEGER DEFAULT 0");
        sink.add("similar_window_hit_rate", "REAL DEFAULT 0");
        sink.add("similar_window_recent_rate", "REAL DEFAULT 0");
        sink.add("sample_trust", "REAL DEFAULT 0");
        sink.add("recent_effectiveness", "REAL DEFAULT 0");
        sink.add("evidence_contribution", "REAL DEFAULT 0");
        sink.add("counter_contribution", "REAL DEFAULT 0");
        sink.add("evidence_support_text", "TEXT");
        sink.add("counter_evidence_text", "TEXT");
        sink.add("action_advice", "TEXT");
        sink.add("replay_key", "TEXT");
        sink.add("calculation_version", "TEXT");
        sink.add("no_future_leak_flag", "INTEGER DEFAULT 1");
        sink.add("board_risk", "REAL DEFAULT 0");
        sink.add("missing_gap", "INTEGER DEFAULT 0");
        sink.add("recent_count", "INTEGER DEFAULT 0");

        sink.add("sample_count", "INTEGER DEFAULT 0");
        sink.add("hit_count", "INTEGER DEFAULT 0");
        sink.add("miss_count", "INTEGER DEFAULT 0");
        sink.add("positive_count", "INTEGER DEFAULT 0");
        sink.add("negative_count", "INTEGER DEFAULT 0");
        sink.add("with_sample", "INTEGER DEFAULT 0");
        sink.add("with_hit", "INTEGER DEFAULT 0");
        sink.add("without_sample", "INTEGER DEFAULT 0");
        sink.add("without_hit", "INTEGER DEFAULT 0");
        sink.add("recent_sample", "INTEGER DEFAULT 0");
        sink.add("recent_hit", "INTEGER DEFAULT 0");
        sink.add("recent_miss", "INTEGER DEFAULT 0");
        sink.add("shadow_sample", "INTEGER DEFAULT 0");
        sink.add("shadow_hit", "INTEGER DEFAULT 0");
        sink.add("real_sample", "INTEGER DEFAULT 0");
        sink.add("actual_hit_count", "INTEGER DEFAULT 0");

        sink.add("hit_rate", "REAL DEFAULT 0");
        sink.add("recent_hit_rate", "REAL DEFAULT 0");
        sink.add("shadow_hit_rate", "REAL DEFAULT 0");
        sink.add("contrast_hit_rate", "REAL DEFAULT 0");
        sink.add("causal_edge", "REAL DEFAULT 0");
        sink.add("lcb", "REAL DEFAULT 0");
        sink.add("decay_risk", "REAL DEFAULT 0");

        sink.add("position_edge", "REAL DEFAULT 0");
        sink.add("number_teacher_edge", "REAL DEFAULT 0");
        sink.add("teacher_edge", "REAL DEFAULT 0");
        sink.add("rank_counter_edge", "REAL DEFAULT 0");
        sink.add("third_guard_net", "REAL DEFAULT 0");
        sink.add("source_health_edge", "REAL DEFAULT 0");
        sink.add("state_health_edge", "REAL DEFAULT 0");
        sink.add("cycle_health_edge", "REAL DEFAULT 0");
        sink.add("seed_similarity", "REAL DEFAULT 0");
        sink.add("false_seed_similarity", "REAL DEFAULT 0");
        sink.add("shadow_health", "REAL DEFAULT 0");
        sink.add("false_strong_risk", "REAL DEFAULT 0");
        sink.add("same_class_lose_risk", "REAL DEFAULT 0");
        sink.add("guard_drag_risk", "REAL DEFAULT 0");
        sink.add("position_wrong_risk", "REAL DEFAULT 0");

        sink.add("save_count", "INTEGER DEFAULT 0");
        sink.add("drag_count", "INTEGER DEFAULT 0");
        sink.add("save_rate", "REAL DEFAULT 0");
        sink.add("drag_rate", "REAL DEFAULT 0");
        sink.add("net_edge", "REAL DEFAULT 0");
        sink.add("overtake_rate", "REAL DEFAULT 0");
        sink.add("false_strong_rate", "REAL DEFAULT 0");

        sink.add("max_lose", "INTEGER DEFAULT 0");
        sink.add("win_streak", "INTEGER DEFAULT 0");
        sink.add("lose_streak", "INTEGER DEFAULT 0");
        sink.add("shadow_lose_streak", "INTEGER DEFAULT 0");
        sink.add("active_flag", "INTEGER DEFAULT 1");
        sink.add("frozen", "INTEGER DEFAULT 0");
        sink.add("freeze_level", "INTEGER DEFAULT 0");
        sink.add("freeze_until_issue", "TEXT");
        sink.add("pass_flag", "INTEGER DEFAULT 0");
        sink.add("promote_pass", "INTEGER DEFAULT 0");

        sink.add("factor_key", "TEXT");
        sink.add("factor_name", "TEXT");
        sink.add("seed_key", "TEXT");
        sink.add("shadow_key", "TEXT");
        sink.add("source_votes", "INTEGER DEFAULT 0");
        sink.add("independent_evidence_count", "INTEGER DEFAULT 0");

        sink.add("feature_json", "TEXT");
        sink.add("tags_text", "TEXT");
        sink.add("risk_text", "TEXT");
        sink.add("fail_reason", "TEXT");
    }

    /** Only DbHelper's verified empty-file declaration pass may append to its plan. */
    static void pristine(ColdColumnsR24 plan) {
        if (!plan.collecting) throw new IllegalStateException("R24_V20_OUTSIDE_DECLARATION");
        for (String table : tables()) append(plan, table);
    }

    private static void append(ColdColumnsR24 plan, String table) {
        visit((name,type) -> plan.add(table, name, name + " " + type));
    }

    // A table absent even after the historical base pass uses this distinct layout.
    // Existing tables are never recreated. The original column owner rechecks both.
    private static String genericBody() {
        ColdColumnsR24 plan = new ColdColumnsR24();
        append(plan, "v20_tail");
        plan.collecting = false;
        return plan.expand("v20_tail",
                "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "record_key TEXT UNIQUE,"
                + "base_issue TEXT,"
                + "target_issue TEXT,"
                + "created_at INTEGER DEFAULT 0,"
                + "updated_at INTEGER DEFAULT 0,"
                + "position INTEGER DEFAULT 0,"
                + "number INTEGER DEFAULT 0,"
                + "state_key TEXT,"
                + "source_key TEXT,"
                + "rule_key TEXT,"
                + "same_class_key TEXT,"
                + "false_strong_key TEXT,"
                + "status TEXT,"
                + "summary_text TEXT,"
                + "reason_text TEXT,"
                + "ext_json TEXT");
    }

    static final String GENERIC_BODY = genericBody();
}
