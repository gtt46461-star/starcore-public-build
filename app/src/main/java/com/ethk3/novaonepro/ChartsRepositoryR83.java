package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;

/**
 * Read-only decision charts for the 走势图表 page. Every panel is computed from committed rows
 * of one read-only connection; each panel fails or stays empty on its own, never as zero.
 * K3 on one position covers 3 of 10 numbers, so a random pick hits 30%; the hit-rate charts
 * are judged against that baseline.
 */
final class ChartsRepositoryR83 {
    static final String PAGE = "charts";
    static final double BASELINE = 0.30;
    static final double BREAK_EVEN = AppConfig.MISS_LOSS / (AppConfig.WIN_NET_PROFIT + AppConfig.MISS_LOSS);
    private static final String SHADOW = DbHelper.TABLE_R35_SHADOW_OBSERVATION;
    private static final String EXPLORATION = ExplorationLaneR83.TABLE;
    private ChartsRepositoryR83() {}

    /** R31-B09-C01/C02: shared inputs of one page read; a failed draw read fails only the panels that use draws. */
    static final class ReadContext {
        final List<String> drawIssues = new ArrayList<>();
        List<int[]> draws;
        RuntimeException drawFailure, positionFailure;
        int position;
        boolean positionRead;

        // Page reads are serial. Retire this context on every refresh or source switch.
        ReadContext() {}
        // Existing source-audit callers explicitly request the shared draw sample.
        ReadContext(SQLiteDatabase db, CancellationSignal cancel) { readDraws(db, cancel); }

        private void readDraws(SQLiteDatabase db, CancellationSignal cancel) {
            if (draws != null || drawFailure != null) return;
            List<String> complete = new ArrayList<>();
            try {
                List<int[]> rows = draws(db, cancel, complete);
                if (cancel != null) cancel.throwIfCanceled();
                draws = rows;
                drawIssues.addAll(complete);
            } catch (android.os.OperationCanceledException timeout) {
                drawFailure = timeout;
                throw timeout;
            } catch (RuntimeException failed) {
                drawFailure = failed;
            }
        }

        private Panel require(String id, SQLiteDatabase db, CancellationSignal cancel) {
            if (cancel != null) cancel.throwIfCanceled();
            if (!ChartRegistryR31.R83_DRAW_INPUT.contains(id)) return null;
            readDraws(db, cancel);
            if (drawFailure != null) return blocked(id, "draws", drawFailure);
            if ("r83_omission_heat".equals(id)) return null;
            if (!positionRead) {
                positionRead = true;
                try {
                    position = latestPosition(db, cancel);
                } catch (android.os.OperationCanceledException timeout) {
                    positionFailure = timeout;
                    throw timeout;
                } catch (RuntimeException failed) {
                    positionFailure = failed;
                }
            }
            if (positionFailure != null) return blocked(id, SHADOW, positionFailure);
            if (position < 1 || position > 10)
                return new Panel(PAGE, id, "STATUS", SHADOW, "", "暂无有效预测位置，待位置记录到达后刷新。遗漏热图仍可独立读取。",
                        "WAITING_POSITION", null, null);
            return null;
        }

        private Panel blocked(String id, String source, RuntimeException reason) {
            boolean timeout = reason instanceof android.os.OperationCanceledException;
            return new Panel(PAGE, id, "STATUS", source, "", source + " 共享输入" +
                    (timeout ? "读取超时" : "读取失败") + "，刷新后重新读取。" + reason.getClass().getSimpleName(),
                    timeout ? "READ_TIMEOUT" : "READ_ERROR", null, null);
        }
    }
    /** The 12 mounted R83 panels by stable id; retired builders (lineage, evolution events, mainline weight) never run. */
    static List<Panel> load(SQLiteDatabase db, CancellationSignal cancel) {
        List<Panel> out = new ArrayList<>(); ReadContext ctx = new ReadContext();
        for (String id : ChartRegistryR31.R83_VISIBLE) out.add(loadPanel(id, db, cancel, ctx));
        return out;
    }
    static Panel loadPanel(String id, SQLiteDatabase db, CancellationSignal cancel, ReadContext ctx) {
        Panel blocked = ctx.require(id, db, cancel);
        if (blocked != null) return blocked;
        int position = ctx.position;
        switch (id) {
            case "r83_algorithm_all": return safe("逐期观察榜 · 影子已结", () -> r27AlgorithmBoard(db, cancel));
            case "r83_algorithm_rank": return archivedPanel(db,cancel,"旧R908冻结观察事后榜",() -> algorithmBoard(db,cancel),
                    DbHelper.TABLE_R908_ALGORITHM_PREDRAW,DbHelper.TABLE_R908_ALGORITHM_GENOME);
            case "r83_best_curve": return archivedPanel(db,cancel,"事后最佳累计命中率",() -> bestAlgorithmCurve(db,cancel),
                    DbHelper.TABLE_R908_ALGORITHM_PREDRAW,DbHelper.TABLE_R908_ALGORITHM_GENOME);
            case "r83_action_candles": return archivedPanel(db, cancel, "探索影子模拟资金K线",
                    () -> actionCandles(db, cancel), EXPLORATION, SHADOW);
            case "r83_all_hit": return archivedPanel(db, cancel, "全部影子预测命中率走势",
                    () -> hitTrend(db, cancel, false), SHADOW);
            case "r83_act_hit": return archivedPanel(db, cancel, "探索影子命中率走势",
                    () -> hitTrend(db, cancel, true), EXPLORATION, SHADOW);
            case "r83_number_candles": return safe("第" + position + "位置号码K线", () -> numberCandles(ctx.draws, ctx.drawIssues, position));
            case "r83_number_line": return safe("第" + position + "位置号码轨迹", () -> numberLine(ctx.draws, ctx.drawIssues, position));
            case "r83_omission_heat": return safe("号码遗漏热力图", () -> omissionHeat(ctx.draws, ctx.drawIssues));
            case "r83_hot_cold": return safe("第" + position + "位置冷热号", () -> hotCold(ctx.draws, ctx.drawIssues, position));
            case "r83_calibration": return safe("预测概率校准", () -> calibration(db, cancel));
            case "r83_brier20": return archivedPanel(db,cancel,"短期波动（滚动20期Brier）",() -> networkBrier(db,cancel),
                    AtomicToolWorldR943.CONTEXT,DrawDependencyInputCP12.SOURCE);
            default: throw new IllegalArgumentException("R31_R83_PANEL_NOT_MOUNTED:" + id);
        }
    }

    /** R31-B09-C04: one evidence accounting for boards, calibration and money charts. */
    static final class EvidenceAccountingR31 {
        private EvidenceAccountingR31() {}
        /** Bonferroni m: every candidate evaluated, never the displayed subset. */
        static int multipleTestingCount(int fullCandidateCount, int displayed) { if (fullCandidateCount < displayed) throw new IllegalStateException("R31_FULL_CANDIDATES_BELOW_DISPLAYED"); return Math.max(1, fullCandidateCount); }
        /** Distinct calendar issues: the same result seen under another role (shadow/real/research) is one sample. */
        static int distinctIssues(java.util.List<String[]> roleIssueRows) { java.util.Set<String> issues = new java.util.HashSet<>(); for (String[] r : roleIssueRows) issues.add(r[1]); return issues.size(); }
        /** Mixed ABIs never collapse into one average. */
        static Double averageWithinOneAbi(java.util.List<Object[]> abiValueRows) {
            java.util.Set<Object> abis = new java.util.HashSet<>(); double sum = 0; for (Object[] r : abiValueRows) { abis.add(r[0]); sum += ((Number) r[1]).doubleValue(); }
            return abis.size() == 1 && !abiValueRows.isEmpty() ? sum / abiValueRows.size() : null;
        }
        /** No valid asset: show 0 valid assets and the full research output; no REAL action is synthesised. */
        static java.util.Map<String, Object> validAssetSummary(int validAssets, int realDecisions, int researchOutputs) {
            java.util.Map<String, Object> m = new java.util.LinkedHashMap<>(); m.put("validAssets", (long) validAssets); m.put("realDecisions", (long) realDecisions); m.put("researchOutputs", (long) researchOutputs);
            m.put("realActionsShown", (long) realDecisions); m.put("status", validAssets == 0 ? "NO_VALID_ASSET_RESEARCH_SHOWN_IN_FULL" : "VALID_ASSETS_PRESENT"); return m;
        }
    }

    interface Builder { Panel build(); }

    private static Panel archivedPanel(SQLiteDatabase db, CancellationSignal cancel, String title,
                                       Builder reader, String... sources) {
        return safe(title, String.join(" + ", sources), () -> {
            List<String> missing = new ArrayList<>();
            for (String table : sources) {
                try (Cursor c = db.rawQuery("SELECT 1 FROM sqlite_master WHERE type IN ('table','view') AND name=?",
                        new String[]{table},cancel)) {
                    if (!c.moveToFirst()) missing.add(table);
                }
            }
            if (missing.isEmpty()) return reader.build();
            String absent = missing.toString();
            return new Panel(PAGE,title,"STATUS",absent,"","缺少原始数据表 " + absent,"SOURCE_NOT_PRESENT",null,null);
        });
    }

    private static Panel safe(String title, Builder builder) {
        return safe(title, "", builder);
    }

    private static Panel safe(String title, String source, Builder builder) {
        try {
            return builder.build();
        } catch (android.os.OperationCanceledException canceled) {
            throw canceled;
        } catch (RuntimeException failure) {
            return new Panel(PAGE, title, "STATUS", source, "", "读取失败：" + failure.getClass().getSimpleName() + "；不按0处理。",
                    "READ_ERROR", null, null);
        }
    }

    private static int latestPosition(SQLiteDatabase db, CancellationSignal cancel) {
        try (Cursor c = db.rawQuery("SELECT position FROM " + DbHelper.TABLE_R35_SHADOW_OBSERVATION
                + " WHERE position BETWEEN 1 AND 10 ORDER BY target_issue DESC LIMIT 1", null, cancel)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /** Oldest-first clean draws (at most 600) as positions 1..10. */
    private static List<int[]> draws(SQLiteDatabase db, CancellationSignal cancel, List<String> issues) {
        List<int[]> rows = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT issue,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 600",
                null, cancel)) {
            while (c.moveToNext()) {
                int[] n = new int[10];
                int mask = 0;
                for (int i = 0; i < 10; i++) {
                    n[i] = c.getInt(i + 1);
                    if (c.getType(i + 1) != Cursor.FIELD_TYPE_INTEGER || n[i] < 1 || n[i] > 10
                            || n[i] != c.getLong(i + 1) || (mask & (1 << n[i])) != 0)
                        throw new IllegalStateException("R24_DRAW_PERMUTATION");
                    mask |= 1 << n[i];
                }
                rows.add(0, n);
                issues.add(0, c.getString(0));
            }
        }
        return rows;
    }

    static final class ShadowSettlements {
        final List<String> issues = new ArrayList<>();
        final List<Integer> hits = new ArrayList<>();
        int rejectedPairs;
        String coverage = "";

        String status(List<Point> points, String empty) {
            if (rejectedPairs != 0) return "PARTIAL_SHADOW_PAIRING";
            return points.isEmpty() ? empty : "READY";
        }

        String scope() {
            return coverage + "最近" + hits.size() + "次已结算影子；重复或不匹配的期数 " + rejectedPairs;
        }
    }

    // The denominator is the latest available draw calendar, including issues with no action.
    // It is separate from the rolling window of matched actions.
    private static String explorationCoverage(SQLiteDatabase db, CancellationSignal cancel) {
        try (Cursor has=db.rawQuery("SELECT 1 FROM sqlite_master WHERE name='draws' AND type IN ('table','view')",null,cancel)) {
            if (!has.moveToFirst()) return "无开奖日历，覆盖未知。";
        }
        String sql = "WITH cal AS (SELECT DISTINCT issue FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 600) "
                + "SELECT count(*),sum(matched) FROM (SELECT c.issue,CASE WHEN count(*)=1 AND "
                + "o.pre_draw_frozen=1 AND o.settled=1 AND o.hit_label IN (0,1) AND e.action='EXPLORE' "
                + "AND e.position=o.position AND e.n1=o.n1 AND e.n2=o.n2 AND e.n3=o.n3 "
                + "AND o.actual_number BETWEEN 1 AND 10 AND o.hit_label=(o.actual_number IN(o.n1,o.n2,o.n3)) "
                + "THEN 1 ELSE 0 END AS matched FROM cal c LEFT JOIN "+SHADOW+" o ON c.issue=o.target_issue "
                + "LEFT JOIN "+EXPLORATION+" e ON c.issue=e.target_issue GROUP BY c.issue)";
        try (Cursor row=db.rawQuery(sql,null,cancel)) {
            if (!row.moveToFirst()||row.getInt(0)==0) return "开奖日历为空，覆盖未知。";
            return "最近有效开奖日历的已结探索覆盖 "+row.getInt(1)+"/"+row.getInt(0)+"（"
                    +pct(row.getDouble(1)/row.getInt(0))+"）。";
        }
    }

    static ShadowSettlements shadowSettlements(SQLiteDatabase db, CancellationSignal cancel,
            boolean explorationOnly, int limit) {
        String join = explorationOnly ? " JOIN " + EXPLORATION + " e ON e.target_issue=o.target_issue" : "";
        String paired = explorationOnly
                ? "sum(CASE WHEN e.position=o.position AND e.n1=o.n1 AND e.n2=o.n2 AND e.n3=o.n3 THEN 1 ELSE 0 END)"
                : "count(*)";
        String action = explorationOnly ? " AND e.action='EXPLORE'" : "";
        String sql = "SELECT o.target_issue,min(o.hit_label),count(*)," + paired
                + ",o.actual_number,o.position,o.n1,o.n2,o.n3 FROM " + SHADOW + " o" + join
                + " WHERE o.pre_draw_frozen=1 AND o.settled=1" + action
                + " GROUP BY o.target_issue ORDER BY o.target_issue DESC LIMIT ?";
        ShadowSettlements result = new ShadowSettlements();
        try (Cursor cursor = db.rawQuery(sql, new String[]{Integer.toString(limit)}, cancel)) {
            while (cursor.moveToNext()) {
                int label=cursor.getInt(1),actual=cursor.getInt(4),pos=cursor.getInt(5);
                int a=cursor.getInt(6),b=cursor.getInt(7),d=cursor.getInt(8);
                if (cursor.getInt(2) != 1 || cursor.getInt(3) != 1 || pos<1 || pos>10
                        || !DecisionGateEngine.b12K3(a,b,d) || actual<1 || actual>10
                        || cursor.getType(1)!=Cursor.FIELD_TYPE_INTEGER || cursor.getLong(1)!=label
                        || label!=(actual==a||actual==b||actual==d?1:0)) {
                    result.rejectedPairs++;
                    continue;
                }
                result.issues.add(cursor.getString(0));
                result.hits.add(cursor.getInt(1));
            }
        }
        if (explorationOnly) result.coverage=explorationCoverage(db,cancel);
        Collections.reverse(result.issues);
        Collections.reverse(result.hits);
        return result;
    }

    private static Panel actionCandles(SQLiteDatabase db, CancellationSignal cancel) {
        ShadowSettlements data = shadowSettlements(db, cancel, true, 600);
        List<Point> points = new ArrayList<>();
        int per = Math.max(5, (data.hits.size() + MAX_POINTS - 1) / MAX_POINTS);
        double equity = 0;
        for (int i = 0; i < data.hits.size(); i += per) {
            double open = equity, high = equity, low = equity;
            int end = Math.min(data.hits.size(), i + per), wins = 0;
            for (int j = i; j < end; j++) {
                boolean hit = data.hits.get(j) == 1;
                equity += hit ? AppConfig.WIN_NET_PROFIT : -AppConfig.MISS_LOSS;
                high = Math.max(high, equity);
                low = Math.min(low, equity);
                if (hit) wins++;
            }
            points.add(new Point(data.issues.get(end - 1), equity, low, high, end - i,
                    data.issues.get(i) + "—" + data.issues.get(end - 1) + "：" + (end - i) + "次出手，中" + wins + "，本根盈亏 "
                            + fmt(equity - open) + "，累计 " + fmt(equity), open));
        }
        return new Panel(PAGE, "探索影子模拟资金K线（每" + per + "次出手一根）", "CANDLE",
                EXPLORATION + " + " + SHADOW, data.scope(),
                "探索影子按固定单注模拟。命中+" + AppConfig.WIN_NET_PROFIT + " / 未中-" + AppConfig.MISS_LOSS
                        + "，累计 " + fmt(equity) + "。", data.status(points, "EMPTY_NEEDS_SETTLED_ACTIONS"), points, null);
    }

    private static Panel hitTrend(SQLiteDatabase db, CancellationSignal cancel, boolean actionsOnly) {
        ShadowSettlements data = shadowSettlements(db, cancel, actionsOnly, 139);
        List<String> issues = data.issues;
        List<Integer> hits = data.hits;
        int window = 20, total = 0;
        for (int h : hits) total += h;
        List<Point> points = new ArrayList<>();
        for (int i = window - 1; i < hits.size(); i++) {
            int k = 0;
            for (int j = i - window + 1; j <= i; j++) k += hits.get(j);
            double[] w = wilson(k, window);
            points.add(new Point(issues.get(i), k / (double) window, w[0], w[1], window,
                    "截至" + issues.get(i) + "近" + window + "次命中" + k + "；随机基线30%"));
        }
        String overall = hits.isEmpty() ? "无" : String.format(Locale.ROOT, "%.1f%%（%d/%d）", 100.0 * total / hits.size(), total, hits.size());
        return new Panel(PAGE, (actionsOnly ? "探索影子命中率走势" : "全部影子预测命中率走势") + "（滚动20次，基线30%）", "LINE",
                actionsOnly ? EXPLORATION + " + " + SHADOW : SHADOW, data.scope(),
                "竖线为95%命中率置信区间。该区间使用图表窗口中的影子样本。整体命中 " + overall + "。",
                data.status(points, "EMPTY_NEEDS_20_SETTLED"), points, null);
    }

    private static boolean adjacent(List<String> issues, int index) {
        if (index == 0) return false;
        return TargetIssueResolver.exact(issues.get(index - 1), issues.get(index)).valid;
    }

    private static String drawWindow(List<String> issues, int start, boolean hasPosition) {
        int gaps = 0, unknown = 0;
        for (int i = start; i < issues.size(); i++) {
            if (i > start && !adjacent(issues, i)) gaps++;
            if (!TargetIssueResolver.isValid(issues.get(i))) unknown++;
        }
        return "有效观测 " + (issues.size() - start) + " 条，断点 " + gaps + "，期号无法核实 " + unknown
                + (hasPosition ? "。位置来自最近有效影子记录" : "");
    }

    private static Panel numberCandles(List<int[]> draws, List<String> issues, int position) {
        List<Point> points = new ArrayList<>();
        int per = Math.max(5, (draws.size() + MAX_POINTS - 1) / MAX_POINTS);
        for (int i = 0; i < draws.size();) {
            int end = i + 1, high = 0, low = 11;
            while (end < draws.size() && end < i + per && adjacent(issues, end)) end++;
            double sum = 0;
            for (int j = i; j < end; j++) {
                int v = draws.get(j)[position - 1];
                high = Math.max(high, v);
                low = Math.min(low, v);
                sum += v;
            }
            int open = draws.get(i)[position - 1], close = draws.get(end - 1)[position - 1];
            points.add(new Point(issues.get(end - 1), close, low, high, end - i, issues.get(i) + "—" + issues.get(end - 1) + "：开" + open
                    + " 收" + close + " 高" + high + " 低" + low + " 均" + fmt(sum / (end - i)), open));
            i = end;
        }
        return new Panel(PAGE, "第" + position + "位置号码K线（每根至多" + per + "期）", "CANDLE", "draws",
                drawWindow(issues, 0, true) + "。断点分段，取最后 " + Math.min(points.size(), MAX_POINTS) + " 根 / 共 " + points.size() + " 根",
                "号码 1–10 的开、收、高、低仅描述已开奖数据。",
                points.isEmpty() ? "EMPTY" : "READY", points.subList(Math.max(0, points.size() - MAX_POINTS), points.size()), null);
    }

    private static Panel numberLine(List<int[]> draws, List<String> issues, int position) {
        List<Point> points = new ArrayList<>();
        int start = Math.max(0, draws.size() - MAX_POINTS);
        for (int i = start; i < draws.size(); i++) {
            int v = draws.get(i)[position - 1];
            boolean gap = i > start && !adjacent(issues, i);
            points.add(new Point(issues.get(i), v, Double.NaN, Double.NaN, 1, issues.get(i) + "期第" + position
                    + "位置开出" + v + (gap ? "，与上一条不连续" : ""), Double.NaN, Double.NaN, null, null, gap));
        }
        return new Panel(PAGE, "第" + position + "位置号码轨迹（最近120期）", "LINE", "draws", drawWindow(issues, start, true),
                "仅连接可核实的连续期，同一浏览位置不随历史预测切换。", points.isEmpty() ? "EMPTY" : "READY", points, null);
    }

    private static Panel omissionHeat(List<int[]> draws, List<String> issues) {
        int start = Math.max(0, draws.size() - 1);
        while (start > 0 && adjacent(issues, start)) start--;
        int continuous = draws.size() - start;
        List<Point> points = new ArrayList<>();
        if (!draws.isEmpty()) {
            for (int position = 1; position <= 10; position++) {
                for (int number = 1; number <= 10; number++) {
                    int miss = -1;
                    for (int i = draws.size() - 1; i >= start; i--) {
                        if (draws.get(i)[position - 1] == number) {
                            miss = draws.size() - 1 - i;
                            break;
                        }
                    }
                    points.add(new Point("位置" + position + "·号码" + number, miss < 0 ? Double.NaN : miss, Double.NaN, Double.NaN, continuous,
                            "第" + position + "位置号码" + number + (miss < 0 ? "末段未出现，至少遗漏 " + continuous
                                    + " 次。此前" + (start > 0 ? "有断档" : "超出窗口") + "，确切期数未知" : "已遗漏" + miss + "期")));
                }
            }
        }
        return new Panel(PAGE, "号码遗漏热力图（行=位置1–10，列=号码1–10）", "HEATMAP", "draws", drawWindow(issues, 0, false) + "。末段 " + continuous + " 条",
                "仅从最新观测回溯至首个断点。无确切值的格子可点看遗漏下界。",
                points.isEmpty() ? "EMPTY" : "READY", points, null);
    }

    private static Panel hotCold(List<int[]> draws, List<String> issues, int position) {
        List<Point> points = new ArrayList<>();
        int start = Math.max(0, draws.size() - 100), n = draws.size() - start;
        if (n > 0) {
            int[] counts = new int[11];
            for (int i = start; i < draws.size(); i++) counts[draws.get(i)[position - 1]]++;
            for (int number = 1; number <= 10; number++) {
                double[] interval = wilson(counts[number], n);
                points.add(new Point("号码" + number, counts[number] - n / 10.0, n*(interval[0]-.10), n*(interval[1]-.10), n,
                        "出现 " + counts[number] + " / " + n + "，期望 " + fmt(n / 10.0) + " 次，基率 10%，观测 "
                                + pct(counts[number] / (double)n) + "，Wilson 95% 区间 "
                                + pct(interval[0]) + "–" + pct(interval[1])));
            }
        }
        return new Panel(PAGE, "第" + position + "位置冷热号（近100期，相对期望次数）", "BAR", "draws", drawWindow(issues, start, true),
                "柱高是出现次数减去随机期望。区间见明细，仅供描述，不能作为出手信号。", points.isEmpty() ? "EMPTY" : "READY", points, null);
    }

    private static Panel calibration(SQLiteDatabase db, CancellationSignal cancel) {
        return ShadowCalibrationR24.panel(db,cancel);
    }

    private static Panel mainlineWeight(SQLiteDatabase db, CancellationSignal cancel) {
        List<Point> points = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT target_issue,candidate_name,candidate_id,applied,influence_weight,status FROM "
                + ResearchMainlineContributionAuditR922.TABLE + " ORDER BY target_issue DESC LIMIT 120", null, cancel)) {
            while (c.moveToNext()) {
                String name = c.getString(1) == null || c.getString(1).isEmpty() ? c.getString(2) : c.getString(1);
                double w = c.getInt(3) == 1 ? 100.0 * c.getDouble(4) : 0.0;
                points.add(0, new Point(c.getString(0), w, Double.NaN, Double.NaN, 1,
                        c.getString(0) + "期：" + (c.getInt(3) == 1 ? "参与算法 " + name + "，权重" + fmt(w) + "%" : "创造算法未参与（" + c.getString(5) + "）")));
            }
        }
        return new Panel(PAGE, "主链算法参与权重（%）", "LINE", ResearchMainlineContributionAuditR922.TABLE, "最近" + points.size() + "期",
                "研究出的新算法每期在主链出号里占多大权重。长期为0说明新算法还没通过证据门，出号仍是基础模型。", points.isEmpty() ? "EMPTY" : "READY", points, null);
    }

    private static Panel evolutionEvents(SQLiteDatabase db, CancellationSignal cancel) {
        LinkedHashMap<String, int[]> perIssue = new LinkedHashMap<>();
        try (Cursor c = db.rawQuery("SELECT event_issue,operation,COUNT(*) FROM research_evolution_event_v41 WHERE event_issue IN "
                + "(SELECT DISTINCT event_issue FROM research_evolution_event_v41 ORDER BY event_issue DESC LIMIT 120) GROUP BY event_issue,operation ORDER BY event_issue",
                null, cancel)) {
            while (c.moveToNext()) {
                int[] v = perIssue.get(c.getString(0));
                if (v == null) perIssue.put(c.getString(0), v = new int[1]);
                v[0] += c.getInt(2);
            }
        }
        List<Point> points = new ArrayList<>();
        for (Map.Entry<String, int[]> e : perIssue.entrySet())
            points.add(new Point(e.getKey(), e.getValue()[0], Double.NaN, Double.NaN, e.getValue()[0], e.getKey() + "期：迭代/变异/融合事件" + e.getValue()[0] + "个"));
        return new Panel(PAGE, "算法迭代进化事件（每期）", "BAR", "research_evolution_event_v41", "最近" + points.size() + "个有事件的期",
                "看迭代是否在持续跟随开奖进行。事件多不等于变强；变强要看上面的命中率曲线和下面的训练误差。", points.isEmpty() ? "EMPTY" : "READY", points, null);
    }

    private static Panel networkBrier(SQLiteDatabase db, CancellationSignal cancel) {
        return AtomicBrierR24.load(db,cancel);
    }

    private static Panel lineage(SQLiteDatabase db, CancellationSignal cancel) {
        LinkedHashSet<String> nodes = new LinkedHashSet<>();
        List<Edge> edges = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT child_id,parent_id,parent_role FROM r974_model_lineage ORDER BY created_issue DESC LIMIT 60", null, cancel)) {
            while (c.moveToNext() && nodes.size() < MAX_POINTS - 2) {
                nodes.add(c.getString(1));
                nodes.add(c.getString(0));
                edges.add(new Edge(c.getString(1), c.getString(0), c.getString(2)));
            }
        }
        List<Point> points = new ArrayList<>();
        for (String node : nodes) points.add(new Point(node, Double.NaN, Double.NaN, Double.NaN, -1, "算法 " + node));
        return new Panel(PAGE, "算法父子谱系（最近60条）", "GRAPH", "r974_model_lineage", "最近" + edges.size() + "条",
                "箭头从父代指向子代，点节点看是谁。子代要在同一批开奖上全面不差于父代才可替换父代。", points.isEmpty() ? "EMPTY" : "READY", points, edges);
    }

    /**
     * R27.4: every R27 strategy that is frozen each period (observers = current best evolved candidates, shadows that
     * passed the holdout gate, and the two negative controls), with its real per-period record and the history replay it
     * was trained/selected on. With M strategies watched at once the best one is lucky by chance, so the bar for
     * "real edge" uses a Bonferroni-corrected lower bound.
     */
    private static Panel r27AlgorithmBoard(SQLiteDatabase db, CancellationSignal cancel) {
        List<Point> points = new ArrayList<>();
        List<Object[]> rows = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT s.policy_hash,s.base_policy,s.spec_json,s.status,COUNT(f.target_ordinal),"
                + "SUM(CASE WHEN f.hit=1 THEN 1 ELSE 0 END),SUM(CASE WHEN f.act=1 THEN 1 ELSE 0 END),SUM(CASE WHEN f.act=1 AND f.hit=1 THEN 1 ELSE 0 END),"
                + "MIN(f.target_issue),MAX(f.target_issue) FROM r27_live_shadow s JOIN r27_live_frozen f ON f.policy_hash=s.policy_hash"
                + " AND f.status='FROZEN' AND f.hit>=0 GROUP BY s.policy_hash ORDER BY COUNT(f.target_ordinal) DESC LIMIT 60", null, cancel)) {
            while (c.moveToNext())
                rows.add(new Object[] {c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getInt(4), c.getInt(5), c.getInt(6), c.getInt(7), c.getString(8), c.getString(9)});
        }
        // R31-B09-C04: the multiple-comparison budget is the full candidate set, not the LIMIT shown on screen.
        int fullCandidates = rows.size();
        try (Cursor c = db.rawQuery("SELECT COUNT(DISTINCT s.policy_hash) FROM r27_live_shadow s JOIN r27_live_frozen f ON f.policy_hash=s.policy_hash AND f.status='FROZEN' AND f.hit>=0", null, cancel)) {
            if (c.moveToFirst()) fullCandidates = c.getInt(0);
        }
        int m = EvidenceAccountingR31.multipleTestingCount(fullCandidates, rows.size());
        double zBonf = normalQuantile(1 - 0.05 / m);
        boolean scores;
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN ('r27_policy','r27_replay_score')",null,cancel)){
            scores=c.moveToFirst()&&c.getInt(0)==2;
        }
        int observers = 0;
        int scheduled = com.ethk3.novaonepro.strategyv2.LiveShadowsR27.scheduledPolicyCount(db, cancel);
        for (Object[] r : rows) {
            String id = (String) r[0], base = r[1] == null || ((String) r[1]).isEmpty() ? id : (String) r[1], status = (String) r[3];
            int n = (Integer) r[4], k = (Integer) r[5], acts = (Integer) r[6], actHits = (Integer) r[7];
            if (status.startsWith("OBSERVE")) observers++;
            double[] w = wilson(k, n);
            double lowerBonf = wilsonLower(k, n, zBonf);
            String family = "", describe;
            try {
                com.ethk3.novaonepro.strategyv2.FormulaDescriptionR24 formula=
                        com.ethk3.novaonepro.strategyv2.FormulaDescriptionR24.read(base,(String)r[2]);
                family=formula.origin;
                describe="位置 "+formula.position+" · "+formula.recipe+"\n"+formula.expression;
            } catch (RuntimeException malformed) {
                describe="无法校验原公式，仅列冻结记录";
            }
            StringBuilder replay = new StringBuilder();
            // Keep scores inside the original policy's dataset. Historical
            // labels must never be pooled across imports or selection roles.
            if(scores&&base.matches("[0-9a-f]{64}"))
                try (Cursor c = db.rawQuery("SELECT r.split,r.n_sched,r.n_act,r.hits,r.dataset_hash FROM r27_replay_score r "
                        +"JOIN r27_policy p ON p.policy_hash=r.policy_hash AND p.dataset_hash=r.dataset_hash "
                        +"WHERE p.policy_hash=? AND r.n_sched>=r.n_act AND r.hits BETWEEN 0 AND r.n_act ORDER BY r.split",
                        new String[] {base}, cancel)) {
                    while(c.moveToNext()){
                        int na=c.getInt(2);
                        replay.append(replay.length()==0?"":" · ").append(splitZh(c.getString(0))).append(" ")
                                .append(c.getInt(1)).append("期，出手").append(na)
                                .append(na==0?"":"，命中"+pct(c.getInt(3)/(double)na));
                    }
                }
            String label = familyZh(family) + "·" + base.substring(0, Math.min(6, base.length()));
            String verdict = lowerBonf > BREAK_EVEN ? "影子区间下沿高于保本线，仍需独立验证" : "未由此区间证明超过保本线";
            long net=actHits*FormulaWindowR24.WIN+(acts-actHits)*FormulaWindowR24.MISS;
            points.add(new Point(label, k / (double) n, w[0], w[1], n, label + "｜" + statusZh(status) + "\n" + describe
                    + "\n逐期影子（" + r[8] + "—" + r[9] + "）：每期都预测，共" + n + "期，命中" + k + "期 = " + pct(k / (double) n) + "，95%区间 " + pct(w[0]) + "–" + pct(w[1])
                    + "\n其中按自身规则出手 " + acts + " 期" + (acts == 0 ? "" : "，命中 " + actHits + "（" + pct(actHits / (double) acts) + "），单注模拟净额 "+String.format(Locale.ROOT,"%+.2f",net/100.0))
                    + "\n历史回放训练：" + (replay.length() == 0 ? "尚未记录" : replay.toString()) + "（用于训练/挑选，不作证明）"
                    + "\n同时观察" + m + "个算法，校正后下沿 " + pct(lowerBonf) + "；需高于保本 " + pct(BREAK_EVEN) + "。结论：" + verdict));
        }
        points.sort((a, b) -> Double.compare(b.value, a.value));
        String status = points.isEmpty() ? emptyAlgorithmBoardStatus(db, cancel, scheduled) : "READY";
        return new Panel(PAGE, "逐期观察榜 · 影子已结（每期冻结·开奖结算）", "BAR", "r27_live_frozen", rows.size() + "个算法有结算（其中观察" + observers + "个），当前每期跟踪" + scheduled + "个",
                "按冻结记录中已结期数取前 60 项，按影子命中率展示。柱高包含未出手的有效预测，竖线为 95% 区间。"
                        + "逐期观察共 "+m+" 项，点选可看各自出手与模拟净额。正式出手另见公式统计。"
                        + "保本线 "+pct(BREAK_EVEN)+"。历史训练和影子表现均不能授予正式资格。",
                status, points, null);
    }

    private static String emptyAlgorithmBoardStatus(SQLiteDatabase db, CancellationSignal cancel, int scheduled) {
        if (scheduled > 0) return "EMPTY_WAITING_FIRST_SETTLEMENT";
        try (Cursor source = db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='r27_generation'", null, cancel)) {
            if (!source.moveToFirst()) return "EMPTY_NO_SCHEDULED_STRATEGY";
        }
        try (Cursor generation = db.rawQuery("SELECT 1 FROM r27_generation LIMIT 1", null, cancel)) {
            return generation.moveToFirst() ? "EMPTY_WAITING_OBSERVER_REGISTRATION" : "EMPTY_WAITING_FIRST_GENERATION";
        }
    }

    private static String familyZh(String id) {
        if (id != null) for (com.ethk3.novaonepro.strategyv2.IdeaFamilyR27 f : com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.FAMILIES)
            if (f.id().equals(id)) return f.nameZh();
        return id == null || id.isEmpty() ? "算法" : id;
    }

    private static String statusZh(String status) {
        switch (status) {
            case "OBSERVE":
            case com.ethk3.novaonepro.strategyv2.RuntimeR27.OBSERVE: return "逐期观察中";
            case "OBSERVE_RETIRED":
            case com.ethk3.novaonepro.strategyv2.RuntimeR27.OBSERVE_RETIRED: return "已退出前" + com.ethk3.novaonepro.strategyv2.RuntimeR27.OBSERVE_CAP + "（记录保留）";
            case "ACTIVE":
            case "ACTIVE_REPAIR1": return "留出检验通过·实时影子";
            case "CONTROL_I00": return "随机基线对照";
            case "CONTROL_NULL": return "打乱标签对照";
            default: return status;
        }
    }

    private static String splitZh(String split) {
        return "H_TRAIN".equals(split) ? "训练段" : "H_SELECT".equals(split) ? "挑选段" : "H_HOLDOUT".equals(split) ? "留出段" : split;
    }

    private static double wilsonLower(int k, int n, double z) {
        if (n <= 0) return Double.NaN;
        double p = k / (double) n, d = 1 + z * z / n, c = p + z * z / (2 * n), m = z * Math.sqrt(p * (1 - p) / n + z * z / (4.0 * n * n));
        return (c - m) / d;
    }

    /** Acklam's inverse normal CDF (|error| < 1.2e-9), for the Bonferroni-corrected bound. */
    private static double normalQuantile(double p) {
        if (p <= 0) return Double.NEGATIVE_INFINITY;
        if (p >= 1) return Double.POSITIVE_INFINITY;
        double[] a = {-3.969683028665376e+01, 2.209460984245205e+02, -2.759285104469687e+02, 1.383577518672690e+02, -3.066479806614716e+01, 2.506628277459239e+00};
        double[] b = {-5.447609879822406e+01, 1.615858368580409e+02, -1.556989798598866e+02, 6.680131188771972e+01, -1.328068155288572e+01};
        double[] c = {-7.784894002430293e-03, -3.223964580411365e-01, -2.400758277161838e+00, -2.549732539343734e+00, 4.374664141464968e+00, 2.938163982698783e+00};
        double[] d = {7.784695709041462e-03, 3.224671290700398e-01, 2.445134137142996e+00, 3.754408661907416e+00};
        double q, r;
        if (p < 0.02425) { q = Math.sqrt(-2 * Math.log(p)); return (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1); }
        if (p > 1 - 0.02425) { q = Math.sqrt(-2 * Math.log(1 - p)); return -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1); }
        q = p - 0.5; r = q * q;
        return (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q / (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1);
    }

    /** Live record of every active invented algorithm from its own frozen pre-draw rows. */
    private static Panel algorithmBoard(SQLiteDatabase db, CancellationSignal cancel) {
        List<Point> points = new ArrayList<>();
        int algorithms = 0;
        try (Cursor c = db.rawQuery("SELECT g.genome_id,g.display_name_zh,g.status,COUNT(p.target_issue),SUM(CASE WHEN p.hit_label=1 THEN 1 ELSE 0 END),g.dev_n,g.dev_hit_rate FROM "
                + DbHelper.TABLE_R908_ALGORITHM_GENOME + " g JOIN " + DbHelper.TABLE_R908_ALGORITHM_PREDRAW
                + " p ON p.genome_id=g.genome_id AND p.hit_label>=0 GROUP BY g.genome_id ORDER BY COUNT(p.target_issue) DESC LIMIT 60", null, cancel)) {
            while (c.moveToNext()) {
                algorithms++;
                int n = c.getInt(3), k = c.getInt(4);
                double[] w = wilson(k, n);
                double needed = BREAK_EVEN + 1.96 * Math.sqrt(BASELINE * (1 - BASELINE) / n);
                String name = c.getString(1) == null || c.getString(1).isEmpty() ? c.getString(0) : c.getString(1);
                String verdict = w[0] > BREAK_EVEN ? "描述区间下沿高于保本；未经多重选择校正" : "描述区间未高于保本";
                points.add(new Point(shortName(name), k / (double) n, w[0], w[1], n, name + "｜" + c.getString(2) + "\n原主链冻结观察 " + k + "/" + n + " = "
                        + pct(k / (double) n) + "，95%区间 " + pct(w[0]) + "–" + pct(w[1]) + "\n在" + n + "期样本下需≥" + pct(needed) + "为旧描述性正态参照；不授资格，结论："
                        + verdict + (c.getInt(5) > 0 ? "\n挑选时的历史开发回放：" + c.getInt(5) + "期 " + pct(c.getDouble(6)) + "（用于挑选，不作证明；与实盘差距即过拟合程度）" : "\n挑选时的历史开发回放：该旧算法未登记回放期数（R908旧记录缺字段，不是0命中）")
                        + "\n120期需≥" + pct(BREAK_EVEN + 1.96 * Math.sqrt(0.21 / 120)) + "，300期需≥" + pct(BREAK_EVEN + 1.96 * Math.sqrt(0.21 / 300))));
            }
        }
        points.sort((a, b) -> Double.compare(b.value, a.value));
        return new Panel(PAGE, "旧R908冻结观察事后榜（非REAL资金榜）", "BAR", DbHelper.TABLE_R908_ALGORITHM_PREDRAW, algorithms + "个算法",
                "旧链R908：只有被主链当期选中并冻结的算法才有记录，所以期数少；全部算法的逐期成绩看上一张图。每根柱是一个算法的真实命中率，竖线是95%区间。同时观察" + algorithms
                        + "个算法时存在选择偏差，逐项95%区间不是同时区间。按原status逐项显示；不与新R30角色合并，不作证书或真实盈利证明。", points.isEmpty() ? "EMPTY" : "READY", points, null);
    }

    private static Panel bestAlgorithmCurve(SQLiteDatabase db, CancellationSignal cancel) {
        String best = null, name = "";
        try (Cursor c = db.rawQuery("SELECT p.genome_id,COALESCE(g.display_name_zh,p.genome_id),COUNT(*),SUM(CASE WHEN p.hit_label=1 THEN 1 ELSE 0 END) FROM "
                + DbHelper.TABLE_R908_ALGORITHM_PREDRAW + " p LEFT JOIN " + DbHelper.TABLE_R908_ALGORITHM_GENOME
                + " g ON g.genome_id=p.genome_id WHERE p.hit_label>=0 GROUP BY p.genome_id HAVING COUNT(*)>=20 ORDER BY 1.0*SUM(CASE WHEN p.hit_label=1 THEN 1 ELSE 0 END)/COUNT(*) DESC LIMIT 1",
                null, cancel)) {
            if (c.moveToFirst()) {
                best = c.getString(0);
                name = c.getString(1);
            }
        }
        List<Point> points = new ArrayList<>();
        if (best != null) {
            List<String> issues = new ArrayList<>();
            List<Integer> hits = new ArrayList<>();
            try (Cursor c = db.rawQuery("SELECT target_issue,hit_label FROM " + DbHelper.TABLE_R908_ALGORITHM_PREDRAW
                    + " WHERE genome_id=? AND hit_label>=0 ORDER BY target_issue", new String[] {best}, cancel)) {
                while (c.moveToNext()) {
                    issues.add(c.getString(0));
                    hits.add(c.getInt(1) == 1 ? 1 : 0);
                }
            }
            int step = Math.max(1, (hits.size() + MAX_POINTS - 1) / MAX_POINTS), k = 0;
            for (int i = 0; i < hits.size(); i++) {
                k += hits.get(i);
                if ((i + 1) % step != 0 && i != hits.size() - 1) continue;
                double[] w = wilson(k, i + 1);
                points.add(new Point(issues.get(i), k / (double) (i + 1), w[0], w[1], i + 1,
                        "截至" + issues.get(i) + "累计" + k + "/" + (i + 1) + "=" + pct(k / (double) (i + 1)) + "，区间下沿" + pct(w[0])));
            }
        }
        return new Panel(PAGE, "事后最佳累计命中率：" + shortName(name), "LINE", DbHelper.TABLE_R908_ALGORITHM_PREDRAW, points.isEmpty() ? "" : "共" + points.get(points.size() - 1).n + "期",
                "按同一批已结算结果事后挑最高者，存在选择偏差；不是事前冠军曲线，不证明自然优势或REAL盈利。保留原曲线供诊断；有效性仍需冻结新身份后的独立确认。",
                points.isEmpty() ? "EMPTY_NEEDS_20_SETTLED" : "READY", points, null);
    }

    private static String shortName(String name) {
        if (name == null) return "";
        int dot = name.indexOf('·');
        String head = dot > 0 ? name.substring(0, dot) : name;
        return head.length() > 12 ? head.substring(0, 12) : head;
    }

    private static String pct(double v) {
        return String.format(Locale.ROOT, "%.1f%%", 100.0 * v);
    }

    static double[] wilson(int k, int n) {
        if (n <= 0) return new double[] {Double.NaN, Double.NaN};
        double z = 1.96, p = k / (double) n, d = 1 + z * z / n, c = p + z * z / (2 * n), m = z * Math.sqrt(p * (1 - p) / n + z * z / (4.0 * n * n));
        return new double[] {(c - m) / d, (c + m) / d};
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }
}
