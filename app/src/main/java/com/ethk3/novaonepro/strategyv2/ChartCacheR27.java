package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** R27-049 chart pre-aggregation (docs/10 10.1). The research pool writes one JSON payload per panel into
 * r27_chart_cache; the UI only reads these rows (ChartsRepositoryR27), so the chart page never runs heavy queries.
 * Every panel states its source table, sample size/range and how (not) to read it. Empty data is INSUFFICIENT,
 * never a zero line. REPLAY, HOLDOUT and FUTURE are always separate series. */
public final class ChartCacheR27 {
    private ChartCacheR27() {}
    /** R31-B05-C08 / B09-C03: what each r27_chart_cache panel really is. Only DISPLAY may be cleared by the cache GC;
     * BUSINESS_STATE (mainline choice, asset and report state), CHECKPOINT (research/matrix/qualification progress)
     * and TIMELINE keep their own owners. An unknown panel is BUSINESS_STATE: never inferred deletable from the table name. */
    public enum CacheClassR31 { DISPLAY, BUSINESS_STATE, CHECKPOINT, TIMELINE }
    public static CacheClassR31 classR31(String panel) {
        if (panel == null) return CacheClassR31.BUSINESS_STATE;
        for (String p : PANELS) if (p.equals(panel)) return CacheClassR31.DISPLAY;
        switch (panel) {
            case "r30-charts": return CacheClassR31.DISPLAY;
            case "research-study-r1": case "matrix-r30-r1": case "research-observatory-r1": case "r30-qualification-gap": case "r30-qualification-gap-retry": case "r30-retention-control": case "atomnet": case "calibration-r30": return CacheClassR31.CHECKPOINT;
            default: return panel.startsWith("timeline") || panel.startsWith("r30-timeline") ? CacheClassR31.TIMELINE : CacheClassR31.BUSINESS_STATE;
        }
    }
    public static java.util.List<String> displayPanelsR31() { java.util.List<String> out = new java.util.ArrayList<>(); for (String p : PANELS) if (classR31(p) == CacheClassR31.DISPLAY) out.add(p); return java.util.Collections.unmodifiableList(out); }
    public static final String[] PANELS = {"p01_three_scores", "p02_generation_holdout", "p03_evolution_events", "p04_seven_counters", "p05_lineage", "p06_idea_survival",
            "p07_funnel", "p08_bss", "p09_rolling200", "p10_train_holdout_loss", "p11_eprocess", "p12_mainline_weight", "p13_runtime_health", "p14_atom_scores"};

    public static final String FRAME_SCHEMA_R31="R31_CHART_FRAME_V1";
    public static void sealR31(Map<String,Object> panel,String issue,long now) {
        panel.put("frameSchema",FRAME_SCHEMA_R31);panel.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);panel.put("buildVersionCode",(long)BuildConfig.VERSION_CODE);panel.put("sourceIssue",issue);panel.put("capturedAt",now);
        panel.remove("payloadSha256");panel.put("payloadSha256",StatsR27.sha256(JsonR27.write(panel)));
    }
    public static String validateR31(Map<String,Object> panel,String latestIssue,long updatedAt,long now) {
        return validateFrame(panel, latestIssue, updatedAt, now, false);
    }

    public static String validateForDisplayR31(Map<String,Object> panel,String latestIssue,long updatedAt,long now) {
        return validateFrame(panel, latestIssue, updatedAt, now, true);
    }

    private static String validateFrame(Map<String,Object> panel,String latestIssue,long updatedAt,long now,
                                        boolean displayHistory) {
        Object version = panel.get("buildVersionCode");
        if (!FRAME_SCHEMA_R31.equals(panel.get("frameSchema")) || !(version instanceof Long))
            return "STALE_FRAME_ABI";
        long build = (Long) version;
        if (build <= 0 || build > BuildConfig.VERSION_CODE
                || (!displayHistory && build != BuildConfig.VERSION_CODE)) return "STALE_FRAME_ABI";
        Map<String,Object> original = new LinkedHashMap<>(panel);
        Object hash = original.remove("payloadSha256");
        if (!(hash instanceof String) || !hash.equals(StatsR27.sha256(JsonR27.write(original))))
            return "READ_ERROR_FRAME_HASH";
        if (updatedAt > now + 5000L || updatedAt<=0) return "UNKNOWN_CLOCK_EPOCH";
        if (panel.containsKey("objectId") && (!(panel.get("capturedAt") instanceof Number)||
                ((Number)panel.get("capturedAt")).longValue()!=updatedAt))return "READ_ERROR_FRAME_TIME";
        if (panel.containsKey("sourceCommit")&&!BuildConfig.SOURCE_COMMIT_R26.equals(panel.get("sourceCommit")))
            return "HISTORICAL_BUILD_FRAME";
        if (build < BuildConfig.VERSION_CODE) return "HISTORICAL_BUILD_FRAME";
        if (now - updatedAt > 90000L || latestIssue == null || !latestIssue.equals(panel.get("sourceIssue")))
            return "STALE_SOURCE_WATERMARK";
        return null;
    }
    static Map<String, Object> panel(String title, String kind, String source, String window, String note, List<Object> points) {
        Map<String, Object> m = new LinkedHashMap<>(); m.put("title", title); m.put("kind", kind); m.put("source", source); m.put("window", window); m.put("note", note);
        m.put("status", points.isEmpty() ? "INSUFFICIENT" : "READY"); m.put("points", points); return m;
    }
    static Map<String, Object> pt(String label, Object value, Object lower, Object upper, long n, String details) {
        Map<String, Object> m = new LinkedHashMap<>(); m.put("label", label); m.put("value", value); m.put("lower", lower); m.put("upper", upper); m.put("n", n); m.put("details", details); return m;
    }
    static Object f(double d) { return Double.isFinite(d) ? (Object) d : null; }
    static String pct(double d) { return Double.isFinite(d) ? String.format(java.util.Locale.ROOT, "%.1f%%", 100 * d) : "—"; }

    // The research pool builds outside the writer. Compare both the calendar
    // and the predecessor of this indivisible batch in the real writer transaction.
    // r27_chart_cache has a composite key; replacing its snapshot issues a new rowid.
    private static final class SourceChanged extends IllegalStateException
            implements FailureDispositionR31.ClassifiedFailure {
        private final boolean publishing;
        SourceChanged(boolean publishing) {
            super(publishing ? "R27_WRITE_PRECONDITION:CHART_CACHE" : "R35_CHART_SOURCE_CHANGED_DURING_CAPTURE");
            this.publishing=publishing;
        }
        public String operation(){return "R27_CHART_CACHE";}
        public String phase(){return publishing ? "BEFORE" : "CAPTURE";}
        public String failureCategory(){return "DEPENDENCY";}
        // Only the coordinator ending the transaction can attest to a rollback.
        public String commitOutcomeName(){return publishing ? "UNKNOWN" : "NOT_SUBMITTED";}
    }

    static final class Window {
        final String issue;
        final long previous,updated;
        Window(SQLiteDatabase db){
            String sql="SELECT (SELECT max(issue) FROM draws WHERE dirty=0),r.rowid,r.updated_at"
                    +" FROM (SELECT 1) anchor LEFT JOIN r27_chart_cache r"
                    +" ON r.panel_id='r30-charts' AND r.key='snapshot'";
            try(Cursor row=db.rawQuery(sql,null)){
                if(!row.moveToFirst())throw new IllegalStateException("R35_CHART_CALENDAR_MISSING");
                issue=row.getString(0);previous=row.getLong(1);updated=row.getLong(2);
                if(row.moveToNext())throw new IllegalStateException("R35_CHART_MULTIPLE_SNAPSHOTS");
            }
        }
        void requireSnapshot(SQLiteDatabase db,Map<String,?> watermark){
            if(!watermark.containsKey("latestIssue"))
                throw new IllegalStateException("R35_CHART_WATERMARK_UNAVAILABLE");
            if(!matches(new Window(db)))throw new SourceChanged(false);
            if(!java.util.Objects.equals(issue,watermark.get("latestIssue")))
                throw new IllegalStateException("R35_CHART_WATERMARK_MISMATCH");
        }
        boolean matches(Window actual){
            return java.util.Objects.equals(issue,actual.issue)
                    &&previous==actual.previous&&updated==actual.updated;
        }
    }
    public static ResearchWriteQueueR27.Batch build(SQLiteDatabase db, RuntimeR27 rt) {
        ResearchWriteQueueR27.Batch b = new ResearchWriteQueueR27.Batch(); long now = System.currentTimeMillis();
        Window original=new Window(db);
        // A concurrent refresh or a newer draw invalidates the prepared input.
        // The owner must rebuild it on the next turn. Never retry this batch,
        // mark a success or charge an implementation fault for that race.
        b.guardBefore(writer->{
            if(!original.matches(new Window(writer)))throw new SourceChanged(true);
            return 0;
        });
        List<Map<String, Object>> panels = new ArrayList<>();
        RankingLedgerR24 ranks=new RankingLedgerR24(db,now,null,true);
        panels.add(safe("三类成绩并列（每个实时影子策略）", () -> threeScores(db,ranks)));
        panels.add(safe("同代历史留出 · 主进化、打乱标签与随机基线", () -> generationHoldout(db)));
        panels.add(safe("算法迭代进化事件（每代）", () -> evolutionEvents(db)));
        panels.add(safe("进化七计数累计", () -> sevenCounters(db)));
        panels.add(safe("算法父子谱系（最近60条）", () -> lineage(db,ranks)));
        panels.add(safe("思路族存活率", () -> ideaSurvival(db)));
        panels.add(safe("淘汰漏斗", () -> funnel(db)));
        panels.add(safe("深度学习图A：累计BSS与95%置信带", () -> bss(db)));
        panels.add(safe("深度学习图B：滚动200期Brier与噪声带", () -> rolling(db)));
        panels.add(safe("深度学习图C：训练损失与留出损失", () -> trainHoldout(db)));
        panels.add(safe("序贯检验进度（log e / 阈值）", () -> eprocess(db)));
        panels.add(safe("主链算法参与权重", () -> mainline(db)));
        panels.add(safe("研究运行健康", () -> health(db, rt)));
        panels.add(safe("原子回放评分分布", () -> atoms(db)));
        ranks.publish(b);
        try { b.add("INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES('report','action_surface',?,?)", JsonR27.write(actionSurface(db)), now); } catch (RuntimeException e) { }
        String sourceIssue=original.issue==null?"UNKNOWN":original.issue;
        for(int i=0;i<panels.size();i++){
            try{
                ChartPagesR24.add(b,PANELS[i],panels.get(i),sourceIssue,now);
            }catch(IllegalArgumentException malformed){
                Map<String,Object> failed=panel(String.valueOf(panels.get(i).get("title")),"STATUS",
                        PANELS[i],"","展示分页无法核实 "+malformed.getMessage(),new ArrayList<>());
                failed.put("status","READ_ERROR");
                ChartPagesR24.add(b,PANELS[i],failed,sourceIssue,now);
            }
        }
        ReportR27.R30Input snapshot=ReportSnapshotR30.captureChartsR31(db);
        original.requireSnapshot(db,snapshot.watermark);
        Map<String,Object> packet=ReportChartsR30.displayPacketR31(snapshot);packet.put("objectId","r30-charts/snapshot");sealR31(packet,sourceIssue,now);
        b.add("INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES('r30-charts','snapshot',?,?)",JsonR27.write(packet),now);
        Map<String,Object> chartFacts=new LinkedHashMap<>();chartFacts.put("commonMetrics",snapshot.facts);chartFacts.put("snapshotWatermark",snapshot.watermark);
        b.add("INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES('r30-charts','facts-r31',?,?)",JsonR27.write(chartFacts),now);
        return b;
    }
    interface Builder { Map<String, Object> build(); }
    static Map<String, Object> safe(String title, Builder bld) {
        try { Map<String, Object> m = bld.build(); m.put("title", title); return m; }
        catch (android.os.OperationCanceledException cancelled) { throw cancelled; } catch (RuntimeException e) { List<Object> none = new ArrayList<>(); Map<String, Object> m = panel(title, "STATUS", "", "", "读取失败：" + e.getClass().getSimpleName() + "；不按0处理。", none); m.put("status",ChartFactsR24.failure(e)); return m; }
    }

    static Map<String, Object> threeScores(SQLiteDatabase db) {
        return threeScores(db,new RankingLedgerR24(db,System.currentTimeMillis(),null,false));
    }
    static Map<String, Object> threeScores(SQLiteDatabase db,RankingLedgerR24 ranks) {
        List<Object> pts = new ArrayList<>(); int k = 0; double nMean = 0;
        try (Cursor c = db.rawQuery("SELECT s.policy_hash,s.spec_json,s.status,s.base_policy FROM r27_live_shadow s WHERE s.status IN ('ACTIVE','ACTIVE_REPAIR1','CONTROL_I00','CONTROL_NULL') ORDER BY s.global_index,s.policy_hash", null)) {
            while (c.moveToNext()) {
                String id=c.getString(0),base=c.getString(3);
                if(id==null||id.isEmpty())throw new IllegalStateException("MISSING_SHADOW_ID");
                if(base==null||base.isEmpty())base=id;
                ScoreCohortR24 history=new ScoreCohortR24(db,base);
                RankingLedgerR24.Stats live=ranks.policy(id);
                long fn=live.acted.n,fh=live.acted.hits;
                double fut=fn==0?Double.NaN:fh/(double)fn;
                double[] w=StatsR27.wilson(fh,fn,StatsR27.Z95);
                if(fn>0){nMean+=fn;k++;}
                String explanation=history.details()+ScoreCohortR24.detail(live);
                if(fn>0)explanation+="\nWilson "+pct(w[0])+" 至 "+pct(w[1]);
                if(fn<120)explanation+="\n逐期样本不足";
                try{
                    PolicySpecR27 spec=PolicySpecR27.parse(c.getString(1));
                    if(!base.equals(spec.policyHash()))throw new IllegalArgumentException("POLICY_VERSION");
                    explanation+="\n"+spec.describeZh();
                }catch(RuntimeException missing){
                    ChartFactsR24.failure(missing);
                    explanation="原策略定义未核实，隐藏历史对比。"+ScoreCohortR24.detail(live);
                    history.select.n=history.holdout.n=-1;
                }
                Map<String,Object> p=pt(c.getString(2).startsWith("CONTROL")?c.getString(2):
                        "S"+id.substring(0,Math.min(6,id.length())),f(fut),fn==0?null:w[0],fn==0?null:w[1],fn,explanation);
                p.put("policy",id);p.put("dataset",history.dataset);p.put("open",f(history.select.value()));
                p.put("expected",f(history.holdout.value()));pts.add(p);
            }
        }
        double luck = k == 0 ? Double.NaN : StatsR27.luckCeiling((int) Math.max(1, nMean / k), k, 27, 400);
        Map<String, Object> m = panel("", "TRIPLE", "r27_replay_score, r27_live_frozen, 已结排名凭据", pts.size() + "个影子/对照", "三根柱：REPLAY(H_SELECT) / HOLDOUT / FUTURE，竖线=FUTURE Wilson区间。灰线30%=随机基线，虚线=运气上限" + pct(luck) + "。历史筛选和留出按同一数据版本。逐期列仅统计近 2000 条合格冻结中的影子动作，资格独立审核。", pts);
        List<Object> refs = new ArrayList<>(); refs.add(0.30); if (Double.isFinite(luck)) refs.add(luck); m.put("refs", refs); return m;
    }

    static Map<String, Object> generationHoldout(SQLiteDatabase db) {
        return GenerationWindowR24.scores(db);
    }

    static Map<String,Object> evolutionEvents(SQLiteDatabase db){
        return GenerationWindowR24.events(db);
    }

    static Map<String, Object> sevenCounters(SQLiteDatabase db) {
        return ChartFactsR24.counters(db);
    }

    static Map<String, Object> lineage(SQLiteDatabase db) {
        return lineage(db,new RankingLedgerR24(db,System.currentTimeMillis(),null,false));
    }
    static Map<String, Object> lineage(SQLiteDatabase db,RankingLedgerR24 ranks) {
        List<Object> pts = new ArrayList<>(), edges = new ArrayList<>(); java.util.LinkedHashSet<String> nodes = new java.util.LinkedHashSet<>();
        try (Cursor c = db.rawQuery("SELECT child_hash,parent_hash,role,operator,generation FROM r27_lineage ORDER BY created_at DESC,child_hash,parent_hash,role,operator,generation LIMIT 60", null)) {
            while (c.moveToNext()) {
                String a = c.getString(1), ch = c.getString(0); nodes.add(a); nodes.add(ch);
                Map<String, Object> e = new LinkedHashMap<>(); e.put("from",a);e.put("to",ch);
                e.put("label", (c.getString(2).equals("CHAMPION_VERIFIED") ? "VERIFIED " : "") + c.getString(2) + "/" + c.getString(3) + "/G" + c.getLong(4)); edges.add(e);
            }
        }
        for (String n : nodes) {
            String desc = n;
            try (Cursor c = db.rawQuery("SELECT spec_json,state,state_reason FROM r27_policy WHERE policy_hash=?", new String[] {n})) { if (c.moveToFirst()) { try { desc = PolicySpecR27.parse(c.getString(0)).describeZh(); } catch (RuntimeException ignored) { } desc += "\n状态：" + c.getString(1) + "（" + c.getString(2) + "）"; } }
            ScoreCohortR24 history=new ScoreCohortR24(db,n);
            pts.add(pt(n,null,null,null,-1,desc+"\n"+history.details()+ScoreCohortR24.descendants(db,n,ranks)));
        }
        Map<String, Object> m = panel("", "GRAPH", "r27_lineage, r27_policy, r27_replay_score", "最近" + edges.size() + "条", "箭头父→子。实线=留出验证过的冠军接替(VERIFIED)，虚线=未验证。点节点看中文描述、算子与 REPLAY/HOLDOUT/FUTURE 三列成绩。", pts);
        m.put("edges", edges); return m;
    }

    static Map<String, Object> ideaSurvival(SQLiteDatabase db) {
        List<Object> pts = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT idea_family,count(*),sum(CASE WHEN state IN ('ACTIVE','LIVE') THEN 1 ELSE 0 END),sum(CASE WHEN state='REJECTED' THEN 1 ELSE 0 END) FROM r27_policy GROUP BY idea_family ORDER BY idea_family", null)) {
            while (c.moveToNext()) { long n = c.getLong(1), a = c.getLong(2); pts.add(pt(c.getString(0), n == 0 ? null : (Object) (a / (double) n), null, null, n, c.getString(0) + "：登记" + n + "，存活" + a + "，当前拒绝" + c.getLong(3))); }
        }
        return panel("", "BAR", "r27_policy", pts.size() + "个思路族", "按生成器分组的当前库存，分子为 ACTIVE 与 LIVE，分母为全部登记。出生同期群、回放成本与独立确认另查。一次零存活不能推断长期表现。", pts);
    }

    static Map<String,Object> funnel(SQLiteDatabase db) {
        return ChartFactsR24.funnel(db);
    }

    static Map<String,Object> bss(SQLiteDatabase db) {
        return SkillWindowR24.cumulative(new SkillWindowR24.Rows(db,"FUTURE"));
    }
    static Map<String,Object> rolling(SQLiteDatabase db) {
        SkillWindowR24.Rows future=new SkillWindowR24.Rows(db,"FUTURE");
        return SkillWindowR24.rolling(future,future.hit.length>=BrierSkillR27.WINDOW?null:
                new SkillWindowR24.Rows(db,"REPLAY"));
    }
    static Map<String,Object> trainHoldout(SQLiteDatabase db){return TrainingWindowR24.latest(db);}
    static Map<String,Object> eprocess(SQLiteDatabase db){return QualificationWindowR24.overview(db);}
    static Map<String,Object> mainline(SQLiteDatabase db) {
        return ChartFactsR24.decision(db);
    }
    static Map<String,Object> health(SQLiteDatabase db,RuntimeR27 rt) {
        return ChartFactsR24.health(db,System.currentTimeMillis());
    }
    static Map<String, Object> atoms(SQLiteDatabase db) {
        List<Object> pts = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT state,count(*),min(n_select),max(n_select) FROM r31_atom_score_visible GROUP BY state ORDER BY state", null)) {
            while (c.moveToNext()) pts.add(pt(c.getString(0), (double) c.getLong(1), null, null, c.getLong(1), c.getString(0) + "：" + c.getLong(1) + "项；回放样本 " + c.getLong(2) + "—" + c.getLong(3)));
        }
        return panel("","BAR","r31_atom_score_visible","已发布与保留的历史评分",
                "新评分用开发全段和后段的增益下界共同判断。USEFUL 只影响生成先验，缺失超过 10% 的原子不参与加权。另查采样原件和 R06 组件研究。",pts);
    }

    static long count(SQLiteDatabase db,String sql) {
        ChartFactsR24.Fact fact=ChartFactsR24.scalar(db,"RETAINED_COUNT",sql);
        if(fact.value==null)throw new IllegalStateException(fact.status);
        return fact.value;
    }
    static List<Object> list(Object... xs) { List<Object> l = new ArrayList<>(); for (Object x : xs) l.add(x); return l; }

    /** R27-053 RANKING: FUTURE hit rate of the Rank1/2/3 numbers of each shadow's frozen surface. */
    static Map<String, Object> ranking(SQLiteDatabase db) {
        return new RankingLedgerR24(db,System.currentTimeMillis(),null,false).capture();
    }

    /** R27-053 ACTION_SURFACE: 100-surface / 1200-action consistency of the latest frozen rows + freeze completeness. */
    static Map<String, Object> actionSurface(SQLiteDatabase db) {
        Map<String, Object> out = new LinkedHashMap<>(); double worst = 0; long checked = 0, invalid=0;
        try (Cursor c = db.rawQuery("SELECT position,CASE WHEN typeof(probabilities)='blob' AND length(probabilities)=80 THEN probabilities END FROM r27_live_frozen WHERE status='FROZEN' ORDER BY target_ordinal DESC LIMIT 500", null)) {
            while (c.moveToNext()) {
                double[] p;
                try{p=ProbabilityOriginalR24.read(c,1,null);}catch(IllegalArgumentException corrupt){invalid++;continue;}
                if(c.getInt(0)<1||c.getInt(0)>10){invalid++;continue;}
                double[][] sf = MatrixConsistencyR27.surface(c.getInt(0),p); worst = Math.max(worst, MatrixConsistencyR27.error(sf, MatrixConsistencyR27.actions(sf))); checked++; }
        }
        long sched = count(db, "SELECT coalesce(sum(scheduled),0) FROM r27_opportunity o WHERE "+OpportunityR24.KNOWN), frozen = count(db, "SELECT coalesce(sum(frozen),0) FROM r27_opportunity o WHERE "+OpportunityR24.KNOWN);
        out.put("invalidProbabilityOriginals",invalid);out.put("checkedSurfaces", checked); out.put("maxAbsError", checked == 0 ? null : (Object) worst); out.put("tolerance", MatrixConsistencyR27.TOLERANCE);
        out.put("withinTolerance", invalid>0?Boolean.FALSE:checked == 0 ? null : (Object) (worst < MatrixConsistencyR27.TOLERANCE)); out.put("freezeCompleteness", sched == 0 ? null : (Object) (frozen / (double) sched));
        return out;
    }
}
