package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.Locale;

/** Read-only per-issue joins use canonical ledgers, preserving the unique prediction/settlement owners. */
public final class RuntimeObservabilityR925 {
    public static final String PROCESS_ID =
            "process-" + System.currentTimeMillis() + "-" + Long.toHexString(System.nanoTime());
    private static boolean epochRecorded;
    private static final java.util.LinkedHashMap<String, Long> requestOrigins =
            new java.util.LinkedHashMap<String, Long>();

    public static void registerRequest(AnalysisSingleFlightR36.Request request, long mono) {
        synchronized (requestOrigins) {
        requestOrigins.put(request.attemptId(), Long.valueOf(mono));
        while (requestOrigins.size() > 256) requestOrigins.remove(requestOrigins.keySet().iterator().next());
        }
    }

    public static long requestOrigin(AnalysisSingleFlightR36.Request request) {
        synchronized (requestOrigins) {
        Long origin = requestOrigins.get(request.attemptId());
        return origin == null ? -1L : origin.longValue();
        }
    }

    private RuntimeObservabilityR925() {}

    public static synchronized void ensureEpoch(final DbStore store) {
        if (epochRecorded) return;
        boolean recorded =
                store.coordinatorR36()
                        .runWrite(
                                "R925_EPOCH",
                                new DatabaseCoordinator.WriteRunnable() {
                                    public void run(SQLiteDatabase db) {
                                        long now = System.currentTimeMillis();
                                        String start =
                                                scalar(
                                                        db,
                                                        "SELECT COALESCE(MAX(issue),'') FROM draws WHERE dirty=0",
                                                        null);
                                        db.execSQL(
                                                "INSERT OR IGNORE INTO v57_runtime_epoch_r925 VALUES (?,?,?,?,?)",
                                                new Object[] {
                                                    PROCESS_ID,
                                                    "PROCESS",
                                                    now,
                                                    start,
                                                    BuildConfig.VERSION_CODE
                                                });
                                        db.execSQL(
                                                "INSERT OR IGNORE INTO v57_runtime_epoch_r925 VALUES (?,?,?,?,?)",
                                                new Object[] {
                                                    "release-" + BuildConfig.VERSION_CODE,
                                                    "RELEASE",
                                                    now,
                                                    start,
                                                    BuildConfig.VERSION_CODE
                                                });
                                        db.execSQL(
                                                "INSERT OR IGNORE INTO v57_runtime_epoch_r925 VALUES (?,?,?,?,?)",
                                                new Object[] {
                                                    "cadence-Binance-60000-release-"
                                                            + BuildConfig.VERSION_CODE,
                                                    "CADENCE_60000_MS",
                                                    now,
                                                    start,
                                                    BuildConfig.VERSION_CODE
                                                });
                                    }
                                });
        epochRecorded = recorded;
    }

    public static void timing(
            SQLiteDatabase db,
            String issue,
            long requested,
            long entered,
            long durable,
            long compute,
            long commit, String attemptId, long requestedMono, long enteredMono, long durableMono) {
        boolean firstSample = requestedMono >= 0L && "0".equals(scalar(db,
                "SELECT EXISTS(SELECT 1 FROM v57_prediction_timing_r925 WHERE process_id=?)",
                new String[] {PROCESS_ID}));
        db.execSQL(
                "INSERT OR IGNORE INTO v57_prediction_timing_r925(target_issue,process_id,release_code,request_at,runtime_at,durable_at,queue_ms,compute_ms,commit_ms,total_ms,sample_class,attempt_id) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[] {
                    issue,
                    PROCESS_ID,
                    BuildConfig.VERSION_CODE,
                    requested,
                    entered,
                    durable,
                    requestedMono < 0L ? -1L : Math.max(0L, enteredMono - requestedMono),
                    Math.max(0L, compute),
                    Math.max(0L, commit),
                    requestedMono < 0L ? -1L : Math.max(0L, durableMono - requestedMono),
                    requestedMono < 0L ? "REHYDRATED_UNMEASURED" : firstSample ? "COLD_MONOTONIC" : "WARM_MONOTONIC",
                    attemptId
                });
    }

    public static String epochs(DbStore s) {
        SQLiteDatabase db = s.readable();
        StringBuilder b = new StringBuilder("RELEASE_PROCESS_COVERAGE\n");
        for (String id :
                new String[] {
                    "release-" + BuildConfig.VERSION_CODE,
                    PROCESS_ID,
                    "cadence-Binance-60000-release-" + BuildConfig.VERSION_CODE
                }) {
            Cursor c =
                    db.rawQuery(
                            "SELECT start_issue,started_at FROM v57_runtime_epoch_r925 WHERE epoch_id=?",
                            new String[] {id});
            try {
                if (!c.moveToFirst()) {
                    b.append(id).append(" N/A\n");
                    continue;
                }
                String start = c.getString(0);
                long at = c.getLong(1);
                String filter = " WHERE dirty=0 AND issue>? AND open_time>=?";
                String[] args = {start, String.valueOf(at)};
                String total = scalar(db, "SELECT COUNT(*) FROM draws" + filter, args);
                String pred =
                        scalar(
                                db,
                                "SELECT COUNT(*) FROM (SELECT issue FROM draws"
                                        + filter
                                        + ") d JOIN "
                                        + DbHelper.TABLE_R35_SHADOW_OBSERVATION
                                        + " o ON o.target_issue=d.issue AND o.pre_draw_frozen=1",
                                args);
                b.append(id)
                        .append(" | 起始=")
                        .append(start)
                        .append(" | 预测/开奖=")
                        .append(pred)
                        .append('/')
                        .append(total)
                        .append(" | 覆盖=")
                        .append(pct(Long.parseLong(pred), Long.parseLong(total)))
                        .append('\n');
            } finally {
                c.close();
            }
        }
        return b.append("仅统计纪元开始后实际开奖；旧缺口另列；不足120期为观察中。\n").toString();
    }

    public static String pipeline(DbStore s, int limit, boolean csv) {
        if (s == null) return "R926_EVENT_PROJECTION_STORE_NULL\n";
        SQLiteDatabase db = s.readable();
        int capped = Math.max(1, Math.min(500, limit));
        return csv
                ? RuntimeEventLedgerR926.exportCsv(db, capped)
                : RuntimeEventLedgerR926.exportText(db, capped);
    }

    public static String fetches(DbStore s, int limit) {
        return FetchLedgerR925.report(s, limit)
                + "\n开奖与脏数据冲突账本\n"
                + query(
                        s,
                        "SELECT issue,fetch_time,open_time,source_line,dirty,dirty_reason FROM draws ORDER BY fetch_time DESC LIMIT "
                                + Math.min(500, Math.max(1, limit)),
                        false);
    }

    public static String shadow(DbStore s) {
        SQLiteDatabase db = s.readable();
        StringBuilder b = new StringBuilder("独立影子观察 · 严格赛前冻结\n");
        for (int size : new int[] {0, 30, 60, 120}) {
            String recent =
                    size == 0
                            ? ""
                            : " AND o.target_issue IN (SELECT issue FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT "
                                    + size
                                    + ")";
            Cursor c =
                    db.rawQuery(
                            "SELECT COUNT(*),COALESCE(SUM(CASE WHEN l.hit_label IN(0,1) THEN 1 ELSE 0 END),0),COALESCE(SUM(CASE WHEN l.hit_label=1 THEN 1 ELSE 0 END),0) FROM "
                                    + DbHelper.TABLE_R35_SHADOW_OBSERVATION
                                    + " o LEFT JOIN "
                                    + DbHelper.TABLE_R35_OOS_LABEL
                                    + " l ON l.target_issue=o.target_issue AND "+SettlementDisputeR35.ELIGIBLE_L+" WHERE o.pre_draw_frozen=1"
                                    + recent,
                            null);
            try {
                c.moveToFirst();
                int total = c.getInt(0), n = c.getInt(1), hit = c.getInt(2);
                AlgorithmEvidencePolicyR912.Decision w =
                        AlgorithmEvidencePolicyR912.evaluate(n, hit, 0, 0);
                b.append(size == 0 ? "全部" : "最近" + size + "期开奖")
                        .append("：总数 ")
                        .append(total)
                        .append("｜已结算 ")
                        .append(n)
                        .append("｜待结算 ")
                        .append(total - n)
                        .append("｜中/未中 ")
                        .append(hit)
                        .append('/')
                        .append(n - hit)
                        .append("｜命中 ")
                        .append(pct(hit, n))
                        .append("｜Wilson ")
                        .append(
                                n == 0
                                        ? "N/A"
                                        : pct(w.wilsonLower, 1)
                                                + "～"
                                                + pct(w.wilsonUpper, 1))
                        .append('\n');
            } finally {
                c.close();
            }
        }
        return b.toString();
    }

    /**
     * B05 acceptance evidence. The report never fabricates PASS: fewer than 120 warm samples remain
     * OBSERVING. Cold and warm are separated, and every metric exposes P50/P95/P99/max plus the
     * number of samples above its contract budget.
     */
    public static String performance(DbStore s) {
        if (s == null) return "PERFORMANCE_STORE_NULL\n";
        StringBuilder b = new StringBuilder("PERFORMANCE_B05_COLD_VS_WARM\n");
        b.append("budgets: requestToDurable=")
                .append(Batch2ContractCoreR926.REQUEST_TO_DURABLE_BUDGET_MS)
                .append("ms compute=")
                .append(Batch2ContractCoreR926.COMPUTE_BUDGET_MS)
                .append("ms commitSlice=")
                .append(Batch2ContractCoreR926.DB_SLICE_TARGET_MS)
                .append("ms coldTarget=")
                .append(Batch2ContractCoreR926.COLD_START_TARGET_MS)
                .append("ms\n");
        for (String type : new String[] {"COLD_MONOTONIC", "WARM_MONOTONIC"}) {
            ArrayList<Long> queue = new ArrayList<Long>();
            ArrayList<Long> compute = new ArrayList<Long>();
            ArrayList<Long> commit = new ArrayList<Long>();
            ArrayList<Long> total = new ArrayList<Long>();
            RuntimeAttemptObservabilityR926.WarmWindow selected =
                    "WARM_MONOTONIC".equals(type) ? RuntimeAttemptObservabilityR926.warmWindowR35(s.readable()) : null;
            int observed;
            if(selected!=null){
                queue=selected.queue;compute=selected.compute;commit=selected.commit;total=selected.total;
                observed=total.size();
            }else{
                observed=recentDurationsR35(s.readable(),null,type,
                        java.util.Arrays.asList(queue,compute,commit,total));
            }
            b.append(type).append(" N=").append(observed).append('\n');
            if(observed>0&&(queue.isEmpty()||compute.isEmpty()||commit.isEmpty()||total.isEmpty()))
                b.append("MISSING_OR_INVALID_DURATION_IN_RAW_WINDOW\n");
            appendLatency(b, "queue", queue, Long.MAX_VALUE, false);
            appendLatency(
                    b,
                    "compute",
                    compute,
                    Batch2ContractCoreR926.COMPUTE_BUDGET_MS,
                    true);
            appendLatency(
                    b,
                    "commit",
                    commit,
                    Batch2ContractCoreR926.DB_SLICE_TARGET_MS,
                    true);
            long totalBudget =
                    "COLD_MONOTONIC".equals(type)
                            ? Batch2ContractCoreR926.COLD_START_TARGET_MS
                            : Batch2ContractCoreR926.REQUEST_TO_DURABLE_BUDGET_MS;
            appendLatency(b, "requestToDurable", total, totalBudget, true);
            if ("WARM_MONOTONIC".equals(type)) {
                Batch2ContractCoreR926.LatencyStats stats =
                        Batch2ContractCoreR926.latencyStats(
                                total, Batch2ContractCoreR926.REQUEST_TO_DURABLE_BUDGET_MS);
                b.append("B05_WARM_ACCEPTANCE=")
                        .append(
                                selected==null || stats.n!=AttemptWindowR35.LIMIT
                                        ? "INCOMPLETE_OR_FAILED_ATTEMPT_WINDOW"
                                        : stats.p95
                                                        <= Batch2ContractCoreR926
                                                                .REQUEST_TO_DURABLE_BUDGET_MS
                                                && Batch2ContractCoreR926.latencyStats(compute, Batch2ContractCoreR926.COMPUTE_BUDGET_MS).p95 <= Batch2ContractCoreR926.COMPUTE_BUDGET_MS
                                                ? "PASS_P95_WITHIN_BUDGET"
                                                : "FAIL_P95_OVER_BUDGET")
                        .append('\n');
            }
        }
        b.append(RuntimeAttemptObservabilityR926.report(s));
        b.append("RAW_LAST_120\n").append(performanceRaw(s, 120));
        b.append(RuntimeResourceAuditR927.report(s));
        return b.toString();
    }

    /** Keep the original descriptive tail, including its full row count.
     * Invalid durations leave the affected distribution unavailable. A missing
     * measurement is neither a zero latency nor permission to drop a sample. */
    private static int recentDurationsR35(SQLiteDatabase db,ReportReadContextCP4 snapshot,String type,
            java.util.List<ArrayList<Long>> columns){
        String sql="SELECT queue_ms,compute_ms,commit_ms,total_ms FROM v57_prediction_timing_r925"
                +" WHERE release_code=? AND sample_class=? ORDER BY durable_at DESC LIMIT 120";
        String[] args={Integer.toString(BuildConfig.VERSION_CODE),type};
        int count=0;
        try(Cursor c=snapshot==null?db.rawQuery(sql,args):snapshot.select(sql,args)){
            while(c.moveToNext()){
                for(int i=0;i<columns.size();i++){
                    ArrayList<Long> column=columns.get(i);
                    if(column.size()==count && c.getType(i)==Cursor.FIELD_TYPE_INTEGER && c.getLong(i)>=0L)
                        column.add(c.getLong(i));
                }
                count++;
            }
        }
        for(ArrayList<Long> column:columns)if(column.size()!=count)column.clear();
        return count;
    }

    public static String performanceRaw(DbStore s, int limit) {
        if (s == null) return "STORE_NULL\n";
        int capped = Math.max(1, Math.min(120, limit));
        return query(
                s,
                "SELECT target_issue AS issue,process_id,release_code,request_at,runtime_at,durable_at,queue_ms,compute_ms,commit_ms,total_ms,sample_class FROM v57_prediction_timing_r925 WHERE release_code="
                        + BuildConfig.VERSION_CODE
                        + " ORDER BY durable_at DESC LIMIT "
                        + capped,
                false);
    }

    private static void appendLatency(
            StringBuilder b, String name, ArrayList<Long> samples, long budget, boolean hasBudget) {
        Batch2ContractCoreR926.LatencyStats x =
                Batch2ContractCoreR926.latencyStats(samples, budget);
        b.append(name)
                .append(" P50=")
                .append(x.n == 0 ? "N/A" : x.p50 + "ms")
                .append(" P95=")
                .append(x.n == 0 ? "N/A" : x.p95 + "ms")
                .append(" P99=")
                .append(x.n == 0 ? "N/A" : x.p99 + "ms")
                .append(" max=")
                .append(x.n == 0 ? "N/A" : x.max + "ms")
                .append(" budget=")
                .append(hasBudget ? budget + "ms" : "N/A")
                .append(" overBudget=")
                .append(hasBudget && x.n>0 ? String.valueOf(x.overBudget) : "N/A")
                .append('\n');
    }

    public static String query(DbStore s, String sql, boolean csv) {
        StringBuilder b = new StringBuilder();
        Cursor c = s.readable().rawQuery(sql, null);
        try {
            for (int i = 0; i < c.getColumnCount(); i++) {
                if (i > 0) b.append(csv ? ',' : '|');
                b.append(escape(c.getColumnName(i), csv));
            }
            b.append('\n');
            while (c.moveToNext()) {
                for (int i = 0; i < c.getColumnCount(); i++) {
                    if (i > 0) b.append(csv ? ',' : '|');
                    b.append(escape(c.isNull(i) ? "N/A" : c.getString(i), csv));
                }
                b.append('\n');
            }
        } finally {
            c.close();
        }
        return b.toString();
    }

    private static String escape(String v, boolean csv) {
        return csv
                ? '"' + v.replace("\"", "\"\"") + '"'
                : v.replace('\n', ' ').replace('|', '/');
    }

    private static String scalar(SQLiteDatabase db, String sql, String[] args) {
        Cursor c = db.rawQuery(sql, args);
        try {
            return c.moveToFirst() ? c.getString(0) : "0";
        } finally {
            c.close();
        }
    }

    private static String pct(double n, double d) {
        return d <= 0 ? "N/A" : String.format(Locale.US, "%.2f%%", 100 * n / d);
    }

public static String fetchesSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, com.ethk3.novaonepro.ReportReadContextCP4 s, int limit) {
        return FetchLedgerR925.reportSnapshotCP4(report, s, limit)
                + "\n开奖与脏数据冲突账本\n"
                + querySnapshotCP4(report, 
                        s,
                        "SELECT issue,fetch_time,open_time,source_line,dirty,dirty_reason FROM draws ORDER BY fetch_time DESC LIMIT "
                                + Math.min(500, Math.max(1, limit)),
                        false);
    }

public static String querySnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, com.ethk3.novaonepro.ReportReadContextCP4 s, String sql, boolean csv) {
        com.ethk3.novaonepro.ReportTextCP12 b = new com.ethk3.novaonepro.ReportTextCP12(report);
        Cursor c = report.select(sql, null);
        try {
            for (int i = 0; i < c.getColumnCount(); i++) {
                if (i > 0) b.append(csv ? ',' : '|');
                b.append(escapeSnapshotCP4(report, c.getColumnName(i), csv));
            }
            b.append('\n');
            while (c.moveToNext()) {
                for (int i = 0; i < c.getColumnCount(); i++) {
                    if (i > 0) b.append(csv ? ',' : '|');
                    b.append(escapeSnapshotCP4(report, c.isNull(i) ? "N/A" : c.getString(i), csv));
                }
                b.append('\n');
            }
        } finally {
            c.close();
        }
        return b.toString();
    }

public static String escapeSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, String v, boolean csv) {
        return csv
                ? '"' + v.replace("\"", "\"\"") + '"'
                : v.replace('\n', ' ').replace('|', '/');
    }

public static String shadowSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, com.ethk3.novaonepro.ReportReadContextCP4 s) {
        SQLiteDatabase db = s.readable();
        com.ethk3.novaonepro.ReportTextCP12 b = new com.ethk3.novaonepro.ReportTextCP12(report, "独立影子观察 · 严格赛前冻结\n");
        for (int size : new int[] {0, 30, 60, 120}) {
            String recent =
                    size == 0
                            ? ""
                            : " AND o.target_issue IN (SELECT issue FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT "
                                    + size
                                    + ")";
            Cursor c =
                    report.select(
                            "SELECT COUNT(*),COALESCE(SUM(CASE WHEN l.hit_label IN(0,1) THEN 1 ELSE 0 END),0),COALESCE(SUM(CASE WHEN l.hit_label=1 THEN 1 ELSE 0 END),0) FROM "
                                    + DbHelper.TABLE_R35_SHADOW_OBSERVATION
                                    + " o LEFT JOIN "
                                    + DbHelper.TABLE_R35_OOS_LABEL
                                    + " l ON l.target_issue=o.target_issue AND "+SettlementDisputeR35.ELIGIBLE_L+" WHERE o.pre_draw_frozen=1"
                                    + recent,
                            null);
            try {
                c.moveToFirst();
                int total = c.getInt(0), n = c.getInt(1), hit = c.getInt(2);
                AlgorithmEvidencePolicyR912.Decision w =
                        AlgorithmEvidencePolicyR912.evaluate(n, hit, 0, 0);
                b.append(size == 0 ? "全部" : "最近" + size + "期开奖")
                        .append("：总数 ")
                        .append(total)
                        .append("｜已结算 ")
                        .append(n)
                        .append("｜待结算 ")
                        .append(total - n)
                        .append("｜中/未中 ")
                        .append(hit)
                        .append('/')
                        .append(n - hit)
                        .append("｜命中 ")
                        .append(pctSnapshotCP4(report, hit, n))
                        .append("｜Wilson ")
                        .append(
                                n == 0
                                        ? "N/A"
                                        : pctSnapshotCP4(report, w.wilsonLower, 1)
                                                + "～"
                                                + pctSnapshotCP4(report, w.wilsonUpper, 1))
                        .append('\n');
            } finally {
                c.close();
            }
        }
        return b.toString();
    }

public static String pctSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, double n, double d) {
        return d <= 0 ? "N/A" : String.format(Locale.US, "%.2f%%", 100 * n / d);
    }

public static String pipelineSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, com.ethk3.novaonepro.ReportReadContextCP4 s, int limit, boolean csv) {
        if (s == null) return "R926_EVENT_PROJECTION_STORE_NULL\n";
        SQLiteDatabase db = s.readable();
        int capped = Math.max(1, Math.min(500, limit));
        return csv
                ? RuntimeEventLedgerR926.exportCsvSnapshotCP4(report, db, capped)
                : RuntimeEventLedgerR926.exportTextSnapshotCP4(report, db, capped);
    }

public static String performanceSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, com.ethk3.novaonepro.ReportReadContextCP4 s) {
        if (s == null) return "PERFORMANCE_STORE_NULL\n";
        com.ethk3.novaonepro.ReportTextCP12 b = new com.ethk3.novaonepro.ReportTextCP12(report, "PERFORMANCE_B05_COLD_VS_WARM\n");
        b.append("budgets: requestToDurable=")
                .append(Batch2ContractCoreR926.REQUEST_TO_DURABLE_BUDGET_MS)
                .append("ms compute=")
                .append(Batch2ContractCoreR926.COMPUTE_BUDGET_MS)
                .append("ms commitSlice=")
                .append(Batch2ContractCoreR926.DB_SLICE_TARGET_MS)
                .append("ms coldTarget=")
                .append(Batch2ContractCoreR926.COLD_START_TARGET_MS)
                .append("ms\n");
        for (String type : new String[] {"COLD_MONOTONIC", "WARM_MONOTONIC"}) {
            ArrayList<Long> queue = new ArrayList<Long>();
            ArrayList<Long> compute = new ArrayList<Long>();
            ArrayList<Long> commit = new ArrayList<Long>();
            ArrayList<Long> total = new ArrayList<Long>();
            RuntimeAttemptObservabilityR926.WarmWindow selected =
                    "WARM_MONOTONIC".equals(type) ? RuntimeAttemptObservabilityR926.warmSnapshotR35(report) : null;
            int observed;
            if(selected!=null){
                queue=selected.queue;compute=selected.compute;commit=selected.commit;total=selected.total;
                observed=total.size();
            }else{
                observed=recentDurationsR35(report.readable(),report,type,
                        java.util.Arrays.asList(queue,compute,commit,total));
            }
            b.append(type).append(" N=").append(observed).append('\n');
            if(observed>0&&(queue.isEmpty()||compute.isEmpty()||commit.isEmpty()||total.isEmpty()))
                b.append("MISSING_OR_INVALID_DURATION_IN_RAW_WINDOW\n");
            appendLatencySnapshotCP4(report, b, "queue", queue, Long.MAX_VALUE, false);
            appendLatencySnapshotCP4(report, 
                    b,
                    "compute",
                    compute,
                    Batch2ContractCoreR926.COMPUTE_BUDGET_MS,
                    true);
            appendLatencySnapshotCP4(report, 
                    b,
                    "commit",
                    commit,
                    Batch2ContractCoreR926.DB_SLICE_TARGET_MS,
                    true);
            long totalBudget =
                    "COLD_MONOTONIC".equals(type)
                            ? Batch2ContractCoreR926.COLD_START_TARGET_MS
                            : Batch2ContractCoreR926.REQUEST_TO_DURABLE_BUDGET_MS;
            appendLatencySnapshotCP4(report, b, "requestToDurable", total, totalBudget, true);
            if ("WARM_MONOTONIC".equals(type)) {
                Batch2ContractCoreR926.LatencyStats stats =
                        Batch2ContractCoreR926.latencyStats(
                                total, Batch2ContractCoreR926.REQUEST_TO_DURABLE_BUDGET_MS);
                b.append("B05_WARM_ACCEPTANCE=")
                        .append(
                                selected==null || stats.n!=AttemptWindowR35.LIMIT
                                        ? "INCOMPLETE_OR_FAILED_ATTEMPT_WINDOW"
                                        : stats.p95
                                                        <= Batch2ContractCoreR926
                                                                .REQUEST_TO_DURABLE_BUDGET_MS
                                                && Batch2ContractCoreR926.latencyStats(compute, Batch2ContractCoreR926.COMPUTE_BUDGET_MS).p95 <= Batch2ContractCoreR926.COMPUTE_BUDGET_MS
                                                ? "PASS_P95_WITHIN_BUDGET"
                                                : "FAIL_P95_OVER_BUDGET")
                        .append('\n');
            }
        }
        b.append(RuntimeAttemptObservabilityR926.reportSnapshotCP4(report, s));
        b.append("RAW_LAST_120\n").append(performanceRawSnapshotCP4(report, s, 120));
        b.append(RuntimeResourceAuditR927.reportSnapshotCP4(report, s));
        return b.toString();
    }

public static String performanceRawSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, com.ethk3.novaonepro.ReportReadContextCP4 s, int limit) {
        if (s == null) return "STORE_NULL\n";
        int capped = Math.max(1, Math.min(120, limit));
        return querySnapshotCP4(report, 
                s,
                "SELECT target_issue AS issue,process_id,release_code,request_at,runtime_at,durable_at,queue_ms,compute_ms,commit_ms,total_ms,sample_class FROM v57_prediction_timing_r925 WHERE release_code="
                        + BuildConfig.VERSION_CODE
                        + " ORDER BY durable_at DESC LIMIT "
                        + capped,
                false);
    }

public static void appendLatencySnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, 
            com.ethk3.novaonepro.ReportTextCP12 b, String name, ArrayList<Long> samples, long budget, boolean hasBudget) {
        Batch2ContractCoreR926.LatencyStats x =
                Batch2ContractCoreR926.latencyStats(samples, budget);
        b.append(name)
                .append(" P50=")
                .append(x.n == 0 ? "N/A" : x.p50 + "ms")
                .append(" P95=")
                .append(x.n == 0 ? "N/A" : x.p95 + "ms")
                .append(" P99=")
                .append(x.n == 0 ? "N/A" : x.p99 + "ms")
                .append(" max=")
                .append(x.n == 0 ? "N/A" : x.max + "ms")
                .append(" budget=")
                .append(hasBudget ? budget + "ms" : "N/A")
                .append(" overBudget=")
                .append(hasBudget && x.n>0 ? String.valueOf(x.overBudget) : "N/A")
                .append('\n');
    }

public static String epochsSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, com.ethk3.novaonepro.ReportReadContextCP4 s) {
        SQLiteDatabase db = s.readable();
        com.ethk3.novaonepro.ReportTextCP12 b = new com.ethk3.novaonepro.ReportTextCP12(report, "RELEASE_PROCESS_COVERAGE\n");
        for (String id :
                new String[] {
                    "release-" + BuildConfig.VERSION_CODE,
                    PROCESS_ID,
                    "cadence-Binance-60000-release-" + BuildConfig.VERSION_CODE
                }) {
            Cursor c =
                    report.select(
                            "SELECT start_issue,started_at FROM v57_runtime_epoch_r925 WHERE epoch_id=?",
                            new String[] {id});
            try {
                if (!c.moveToFirst()) {
                    b.append(id).append(" N/A\n");
                    continue;
                }
                String start = c.getString(0);
                long at = c.getLong(1);
                String filter = " WHERE dirty=0 AND issue>? AND open_time>=?";
                String[] args = {start, String.valueOf(at)};
                String total = scalarSnapshotCP4(report, db, "SELECT COUNT(*) FROM draws" + filter, args);
                String pred =
                        scalarSnapshotCP4(report, 
                                db,
                                "SELECT COUNT(*) FROM (SELECT issue FROM draws"
                                        + filter
                                        + ") d JOIN "
                                        + DbHelper.TABLE_R35_SHADOW_OBSERVATION
                                        + " o ON o.target_issue=d.issue AND o.pre_draw_frozen=1",
                                args);
                b.append(id)
                        .append(" | 起始=")
                        .append(start)
                        .append(" | 预测/开奖=")
                        .append(pred)
                        .append('/')
                        .append(total)
                        .append(" | 覆盖=")
                        .append(pctSnapshotCP4(report, Long.parseLong(pred), Long.parseLong(total)))
                        .append('\n');
            } finally {
                c.close();
            }
        }
        return b.append("仅统计纪元开始后实际开奖；旧缺口另列；不足120期为观察中。\n").toString();
    }

public static String scalarSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, SQLiteDatabase db, String sql, String[] args) {
        Cursor c = report.select(sql, args);
        try {
            return c.moveToFirst() ? c.getString(0) : "0";
        } finally {
            c.close();
        }
    }
}
