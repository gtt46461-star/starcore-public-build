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
        boolean positionRead, manual;
        String positionIssue, drawDigest;
        ChartWindowR35 source;
        ChartWindowR35 source(String unit){
            return source=new ChartWindowR35(unit);
        }
        void bindWindow(String id,Map<String,Object> read){
            if(source!=null)source.publish(read);
            if(!ChartRegistryR31.R83_DRAW_INPUT.contains(id)||draws==null||drawFailure!=null)return;
            if(drawDigest==null){
                // Include the complete permutation and its issue in source order, even
                // for a chart projecting just one position. No second query on export.
                StringBuilder original=new StringBuilder();
                for(int i=0;i<draws.size();i++){
                    String issue=drawIssues.get(i);
                    original.append(issue==null?-1:issue.length()).append(':').append(issue)
                            .append(java.util.Arrays.toString(draws.get(i))).append('\n');
                }
                drawDigest=com.ethk3.novaonepro.strategyv2.StatsR27.sha256(original.toString());
            }
            read.put("drawWindowSha256R35",drawDigest);read.put("drawWindowRowsR35",draws.size());
            if(!drawIssues.isEmpty()){
                read.put("firstDrawIssueR35",drawIssues.get(0));
                read.put("latestDrawIssueR35",drawIssues.get(drawIssues.size()-1));
            }
            if(!"r83_omission_heat".equals(id)&&positionFailure==null&&position>=1&&position<=10){
                read.put("positionR35",position);
                if(!manual)read.put("positionIssueR35",positionIssue);
            }
        }
        String origin(){
            return manual?"。手选浏览位置，未改变影子记录":"。位置来自最近有效影子记录（"+positionIssue+"）";
        }

        // Page reads are serial. Retire this context on every refresh or source switch.
        ReadContext() {}
        // A selection is scoped to this one visible read. It neither writes a
        // shadow prediction nor fills in an absent automatic position.
        ReadContext(int browse){
            if(browse<0||browse>10)throw new IllegalArgumentException("CHART_POSITION_OUT_OF_RANGE");
            if(browse!=0){manual=true;positionRead=true;position=browse;}
        }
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
                    position = latestPosition(db, cancel, this);
                } catch (android.os.OperationCanceledException timeout) {
                    positionFailure = timeout;
                    throw timeout;
                } catch (RuntimeException failed) {
                    positionFailure = failed;
                }
            }
            if (positionFailure != null) return blocked(id, SHADOW, positionFailure);
            if (position < 1 || position > 10)
                return new Panel(PAGE, id, "STATUS", SHADOW, "", "暂无有效预测位置。可手选浏览位置查看开奖，或等位置记录到达后刷新。遗漏热图仍可独立读取。",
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
        ctx.source=null;
        Panel blocked = ctx.require(id, db, cancel);
        if (blocked != null) return blocked;
        int position = ctx.position;
        switch (id) {
            case "r83_algorithm_all": return safe("逐期观察榜 · 影子已结", () -> r27AlgorithmBoard(db,cancel,ctx.source("POLICY_TOTALS")));
            case "r83_algorithm_rank": return archivedPanel(db,cancel,"旧R908冻结观察事后榜",() -> algorithmBoard(db,cancel,ctx.source("GENOME_ISSUE")),
                    DbHelper.TABLE_R908_ALGORITHM_PREDRAW,DbHelper.TABLE_R908_ALGORITHM_GENOME);
            case "r83_best_curve": return archivedPanel(db,cancel,"事后最佳累计命中率",() -> bestAlgorithmCurve(db,cancel,ctx.source("GENOME_ISSUE")),
                    DbHelper.TABLE_R908_ALGORITHM_PREDRAW,DbHelper.TABLE_R908_ALGORITHM_GENOME);
            case "r83_action_candles": return archivedPanel(db, cancel, "探索影子模拟资金K线",
                    () -> actionCandles(db,cancel,ctx.source("EXPLORATION_ISSUE")), EXPLORATION, SHADOW);
            case "r83_all_hit": return archivedPanel(db, cancel, "全部影子预测命中率走势",
                    () -> hitTrend(db,cancel,false,ctx.source("SHADOW_ISSUE")), SHADOW);
            case "r83_act_hit": return archivedPanel(db, cancel, "探索影子命中率走势",
                    () -> hitTrend(db,cancel,true,ctx.source("EXPLORATION_ISSUE")), EXPLORATION, SHADOW);
            case "r83_number_candles": return safe("第" + position + "位置号码K线", () -> numberCandles(ctx.draws, ctx.drawIssues, position,ctx.origin()));
            case "r83_number_line": return safe("第" + position + "位置号码轨迹", () -> numberLine(ctx.draws, ctx.drawIssues, position,ctx.origin()));
            case "r83_omission_heat": return safe("号码遗漏热力图", () -> omissionHeat(ctx.draws, ctx.drawIssues));
            case "r83_hot_cold": return safe("第" + position + "位置冷热号", () -> hotCold(ctx.draws, ctx.drawIssues, position,ctx.origin()));
            case "r83_calibration": return safe("预测概率校准", () -> calibration(db,cancel,ctx.source("CALIBRATION_ISSUE")));
            case "r83_brier20": return archivedPanel(db,cancel,"短期波动（滚动20期Brier）",() -> networkBrier(db,cancel,ctx.source("FROZEN_MODEL_ISSUE")),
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

    private static int latestPosition(SQLiteDatabase db, CancellationSignal cancel, ReadContext read) {
        try (Cursor c = db.rawQuery("SELECT position,target_issue FROM " + DbHelper.TABLE_R35_SHADOW_OBSERVATION
                + " WHERE typeof(position)='integer' AND position BETWEEN 1 AND 10"
                + " ORDER BY target_issue DESC LIMIT 2", null, cancel)) {
            if(!c.moveToFirst())return 0;
            int value=c.getInt(0);
            String issue=c.getString(1);
            if(issue==null||issue.isEmpty())throw new IllegalStateException("R35_SHADOW_POSITION_ISSUE");
            if(c.moveToNext()&&issue.equals(c.getString(1)))throw new IllegalStateException("R35_SHADOW_POSITION_AMBIGUOUS");
            read.positionIssue=issue;
            return value;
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

    // One SQLite predicate for both denominators. Cursor.getInt would silently
    // truncate 2.5, 4294967298 and text to apparently valid K3 values.
    private static String validPair(boolean explore){
        String predicate="typeof(o.position)='integer' AND o.position BETWEEN 1 AND 10"
                +" AND typeof(o.n1)='integer' AND o.n1 BETWEEN 1 AND 10"
                +" AND typeof(o.n2)='integer' AND o.n2 BETWEEN 1 AND 10"
                +" AND typeof(o.n3)='integer' AND o.n3 BETWEEN 1 AND 10"
                +" AND o.n1<>o.n2 AND o.n1<>o.n3 AND o.n2<>o.n3"
                +" AND typeof(o.actual_number)='integer' AND o.actual_number BETWEEN 1 AND 10"
                +" AND typeof(o.hit_label)='integer' AND o.hit_label=(o.actual_number IN(o.n1,o.n2,o.n3))";
        return !explore?predicate:predicate
                +" AND typeof(e.position)='integer' AND typeof(e.n1)='integer'"
                +" AND typeof(e.n2)='integer' AND typeof(e.n3)='integer'"
                +" AND e.position=o.position AND e.n1=o.n1 AND e.n2=o.n2 AND e.n3=o.n3";
    }

    // The denominator is the latest available draw calendar, including issues with no action.
    // It is separate from the rolling window of matched actions.
    private static String explorationCoverage(SQLiteDatabase db, CancellationSignal cancel) {
        try (Cursor has=db.rawQuery("SELECT 1 FROM sqlite_master WHERE name='draws' AND type IN ('table','view')",null,cancel)) {
            if (!has.moveToFirst()) return "无开奖日历，覆盖未知。";
        }
        String sql = "WITH cal AS (SELECT DISTINCT issue FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 600) "
                + "SELECT count(*),sum(matched) FROM (SELECT c.issue,CASE WHEN count(*)=1 AND "
                +validPair(true)+" THEN 1 ELSE 0 END AS matched FROM cal c LEFT JOIN "+SHADOW
                +" o ON c.issue=o.target_issue AND o.pre_draw_frozen=1 AND o.settled=1"
                +" LEFT JOIN "+EXPLORATION+" e ON c.issue=e.target_issue AND e.action='EXPLORE' GROUP BY c.issue)";
        try (Cursor row=db.rawQuery(sql,null,cancel)) {
            if (!row.moveToFirst()||row.getInt(0)==0) return "开奖日历为空，覆盖未知。";
            return "最近有效开奖日历的已结探索覆盖 "+row.getInt(1)+"/"+row.getInt(0)+"（"
                    +pct(row.getDouble(1)/row.getInt(0))+"）。";
        }
    }

    static ShadowSettlements shadowSettlements(SQLiteDatabase db, CancellationSignal cancel,
            boolean explorationOnly, int limit) {
        return shadowSettlements(db,cancel,explorationOnly,limit,null);
    }
    private static ShadowSettlements shadowSettlements(SQLiteDatabase db,CancellationSignal cancel,
            boolean explorationOnly,int limit,ChartWindowR35 window){
        String join = explorationOnly ? " JOIN " + EXPLORATION + " e ON e.target_issue=o.target_issue" : "";
        String action=explorationOnly?" AND e.action='EXPLORE'":"";
        String sql="SELECT o.target_issue,min(o.hit_label),count(*),sum(CASE WHEN "+validPair(explorationOnly)
                +" THEN 1 ELSE 0 END),min(o.position),min(o.n1),min(o.n2),min(o.n3),min(o.actual_number)"
                +" FROM "+SHADOW+" o"+join
                +" WHERE o.pre_draw_frozen=1 AND o.settled=1"+action
                +" GROUP BY o.target_issue ORDER BY o.target_issue DESC LIMIT ?";
        ShadowSettlements result = new ShadowSettlements();
        try (Cursor cursor = db.rawQuery(sql, new String[]{Integer.toString(limit)}, cancel)) {
            while (cursor.moveToNext()) {
                boolean valid=cursor.getLong(2)==1&&cursor.getLong(3)==1;
                if(window!=null)window.row(cursor,0,0,valid);
                if(!valid){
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

    private static Panel actionCandles(SQLiteDatabase db, CancellationSignal cancel,ChartWindowR35 window) {
        ShadowSettlements data = shadowSettlements(db,cancel,true,600,window);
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

    private static Panel hitTrend(SQLiteDatabase db, CancellationSignal cancel, boolean actionsOnly,ChartWindowR35 original) {
        ShadowSettlements data = shadowSettlements(db,cancel,actionsOnly,139,original);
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

    private static String drawWindow(List<String> issues, int start, String origin) {
        int gaps = 0, unknown = 0;
        for (int i = start; i < issues.size(); i++) {
            if (i > start && !adjacent(issues, i)) gaps++;
            if (!TargetIssueResolver.isValid(issues.get(i))) unknown++;
        }
        return "有效观测 " + (issues.size() - start) + " 条，断点 " + gaps + "，期号无法核实 " + unknown
                + origin;
    }

    private static Panel numberCandles(List<int[]> draws, List<String> issues, int position,String origin) {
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
                drawWindow(issues, 0, origin) + "。断点分段，取最后 " + Math.min(points.size(), MAX_POINTS) + " 根 / 共 " + points.size() + " 根",
                "号码 1–10 的开、收、高、低仅描述已开奖数据。",
                points.isEmpty() ? "EMPTY" : "READY", points.subList(Math.max(0, points.size() - MAX_POINTS), points.size()), null);
    }

    private static Panel numberLine(List<int[]> draws, List<String> issues, int position,String origin) {
        List<Point> points = new ArrayList<>();
        int start = Math.max(0, draws.size() - MAX_POINTS);
        for (int i = start; i < draws.size(); i++) {
            int v = draws.get(i)[position - 1];
            boolean gap = i > start && !adjacent(issues, i);
            points.add(new Point(issues.get(i), v, Double.NaN, Double.NaN, 1, issues.get(i) + "期第" + position
                    + "位置开出" + v + (gap ? "，与上一条不连续" : ""), Double.NaN, Double.NaN, null, null, gap));
        }
        return new Panel(PAGE, "第" + position + "位置号码轨迹（最近120期）", "LINE", "draws", drawWindow(issues, start, origin),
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
        return new Panel(PAGE, "号码遗漏热力图（行=位置1–10，列=号码1–10）", "HEATMAP", "draws", drawWindow(issues, 0, "") + "。末段 " + continuous + " 条",
                "仅从最新观测回溯至首个断点。无确切值的格子可点看遗漏下界。",
                points.isEmpty() ? "EMPTY" : "READY", points, null);
    }

    private static Panel hotCold(List<int[]> draws, List<String> issues, int position,String origin) {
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
        return new Panel(PAGE, "第" + position + "位置冷热号（近100期，相对期望次数）", "BAR", "draws", drawWindow(issues, start, origin),
                "柱高是出现次数减去随机期望。区间见明细，仅供描述，不能作为出手信号。", points.isEmpty() ? "EMPTY" : "READY", points, null);
    }

    private static Panel calibration(SQLiteDatabase db, CancellationSignal cancel,ChartWindowR35 window) {
        return ShadowCalibrationR24.panel(db,cancel,window);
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

    private static Panel networkBrier(SQLiteDatabase db, CancellationSignal cancel,ChartWindowR35 window) {
        return AtomicBrierR24.load(db,cancel,window);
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
    /** Count issues once per immutable policy. A duplicate is a conflict, even with the same label.
     * Pick the 60 most observed policies before sorting their bars within each role. */
    static final String BOARD_R24 =
            "WITH issues AS (SELECT f.policy_hash,f.target_issue,min(f.hit) hit,min(f.act) act FROM r27_live_frozen f"+
            " WHERE f.status='FROZEN' AND f.hit<>-1 GROUP BY f.policy_hash,f.target_issue"+
            " HAVING count(*)=1 AND min(f.hit) IN (0,1) AND min(f.act) IN (0,1)),"+
            " totals AS (SELECT i.policy_hash,count(*) n,sum(i.hit) wins,sum(i.act) actions,sum(i.hit*i.act) actwins,"+
            " min(i.target_issue) first_issue,max(i.target_issue) last_issue FROM issues i"+
            " JOIN r27_live_shadow s ON s.policy_hash=i.policy_hash GROUP BY i.policy_hash)"+
            " SELECT s.policy_hash,s.base_policy,s.spec_json,s.status,t.n,t.wins,t.actions,t.actwins,"+
            " t.first_issue,t.last_issue,(SELECT count(*) FROM totals) FROM totals t"+
            " JOIN r27_live_shadow s ON s.policy_hash=t.policy_hash ORDER BY t.n DESC,t.policy_hash LIMIT 60";

    static int boardRoleR24(String status){
        if(status.startsWith("ACTIVE"))return 0;
        if(status.startsWith("OBSERVE"))return 1;
        if(status.startsWith("CONTROL"))return 2;
        return 3;
    }
    static final String[] BOARD_ROLES_R24={"冻结影子","观察","对照","旧角色"};
    private static Panel r27AlgorithmBoard(SQLiteDatabase db, CancellationSignal cancel,ChartWindowR35 window) {
        List<Point> points = new ArrayList<>();
        List<List<Point>> byRole=new ArrayList<>();
        for(int i=0;i<BOARD_ROLES_R24.length;i++)byRole.add(new ArrayList<>());
        List<Object[]> rows = new ArrayList<>();
        int fullCandidates=0;
        try(Cursor c=db.rawQuery(BOARD_R24,null,cancel)){
            while(c.moveToNext()){
                window.row(c,8,9,true);
                fullCandidates=c.getInt(10);
                rows.add(new Object[] {c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getInt(4),
                        c.getInt(5),c.getInt(6),c.getInt(7),c.getString(8),c.getString(9)});
            }
        }
        int m = EvidenceAccountingR31.multipleTestingCount(fullCandidates, rows.size());
        double zBonf = normalQuantile(1 - 0.05 / m);
        boolean scores;
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN ('r27_policy','r27_replay_score')",null,cancel)){
            scores=c.moveToFirst()&&c.getInt(0)==2;
        }
        int scheduled = com.ethk3.novaonepro.strategyv2.LiveShadowsR27.scheduledPolicyCount(db, cancel);
        for (Object[] r : rows) {
            String id = (String) r[0], base = r[1] == null || ((String) r[1]).isEmpty() ? id : (String) r[1], status = (String) r[3];
            int n = (Integer) r[4], k = (Integer) r[5], acts = (Integer) r[6], actHits = (Integer) r[7];
            int role=boardRoleR24(status);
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
            String label = BOARD_ROLES_R24[role]+" · "+familyZh(family) + "·" + base.substring(0, Math.min(6, base.length()));
            String verdict = lowerBonf > BREAK_EVEN ? "影子区间下沿高于保本线，仍需独立验证" : "未由此区间证明超过保本线";
            long net=actHits*FormulaWindowR24.WIN+(acts-actHits)*FormulaWindowR24.MISS;
            byRole.get(role).add(new Point(label, k / (double) n, w[0], w[1], n, label + "｜" + statusZh(status)+"\n策略 "+id+"\n母策略 "+base + "\n" + describe
                    + "\n逐期影子（" + r[8] + "—" + r[9] + "）：每期都预测，共" + n + "期，命中" + k + "期 = " + pct(k / (double) n) + "，95%区间 " + pct(w[0]) + "–" + pct(w[1])
                    + "\n其中按自身规则出手 " + acts + " 期" + (acts == 0 ? "" : "，命中 " + actHits + "（" + pct(actHits / (double) acts) + "），单注模拟净额 "+String.format(Locale.ROOT,"%+.2f",net/100.0))
                    + "\n历史回放训练：" + (replay.length() == 0 ? "尚未记录" : replay.toString()) + "（用于训练/挑选，不作证明）"
                    + "\n全池校正分母 " + m + "，下沿 " + pct(lowerBonf) + "；需高于保本 " + pct(BREAK_EVEN) + "。结论：" + verdict));
        }
        StringBuilder groupCounts=new StringBuilder();
        for(int role=0;role<byRole.size();role++){
            List<Point> group=byRole.get(role);
            group.sort((a,b)->Double.compare(b.value,a.value));
            points.addAll(group);
            if(role!=3||!group.isEmpty())groupCounts.append(" · ").append(BOARD_ROLES_R24[role]).append(" ").append(group.size());
        }
        String status = points.isEmpty() ? emptyAlgorithmBoardStatus(db, cancel, scheduled) : "READY";
        return new Panel(PAGE, "逐期观察榜 · 影子已结（每期冻结·开奖结算）", "BAR", "r27_live_frozen", "已结全池 "+fullCandidates+" 项，展示 "+rows.size()+groupCounts+"，当前每期跟踪"+scheduled+"个",
                "按有效已结期数取前 60 项，再在每一栏按命中率排序。柱高包含未出手的有效预测，竖线为 95% 区间。"
                        + "校正分母 "+fullCandidates+" 项，点选可看模拟净额。正式出手另栏核对。"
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
    private static Panel algorithmBoard(SQLiteDatabase db,CancellationSignal cancel,ChartWindowR35 window) {
        return new LegacyGenomeWindowR24(db,cancel,window).rank();
    }
    private static Panel bestAlgorithmCurve(SQLiteDatabase db,CancellationSignal cancel,ChartWindowR35 window) {
        return new LegacyGenomeWindowR24(db,cancel,window).curve(db,cancel);
    }

    static String shortName(String name) {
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
