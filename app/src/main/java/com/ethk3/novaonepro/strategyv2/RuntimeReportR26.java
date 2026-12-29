package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.ReportJsonWriterR31;
import java.io.IOException;
import java.io.Writer;
import java.util.function.Consumer;
import com.ethk3.novaonepro.ReleaseManifestR926;
import org.json.*;
import java.util.*;

/** Forty R26 result envelopes and the later chapters from the same frozen report DB. */
public final class RuntimeReportR26 {
    private RuntimeReportR26() {}
    private static final String[][] SECTIONS={
        {"IDENTITY","版本与原件"},
        {"REQUIREMENTS","历史要求保全"},
        {"DATA","开奖与缺口"},
        {"OPPORTUNITY","全期机会与覆盖"},
        {"FETCH","抓取时序"},
        {"SETTLEMENT","正式结算"},
        {"FREEZE","赛前冻结与延后证据"},
        {"AUTHORITY","主链资格与REAL"},
        {"ATOMS","原子世界"},
        {"FAMILIES","24家族"},
        {"EXPERTS","16专家"},
        {"TRAINING","持续训练与恢复"},
        {"EVOLUTION","代际与谱系"},
        {"FAILURES","原九类失败树"},
        {"ABLATION","消融与冲突"},
        {"EVIDENCE","历史与自然证据"},
        {"CALIBRATION","概率与校准"},
        {"RANKING","Rank1/2/3"},
        {"ACTION_SURFACE","100面与1200动作"},
        {"OWNER","Owner红线"},
        {"PERFORMANCE","资源与时延"},
        {"BACKGROUND","后台与活性"},
        {"RETENTION","淘汰与磁盘"},
        {"RECOVERY","异常与恢复"},
        {"UI","界面与排行"},
        {"SOURCE","源码审计覆盖"},
        {"DEVICE","真机矩阵"},
        {"CONCLUSION","目标差距和修复"},
        {"POLICY_IDENTITY","政策更新身份"},
        {"AVAILABILITY","数据可见时间"},
        {"EXPERIMENT_LEDGER","研究实验总账"},
        {"TEST_BUDGET","检验预算"},
        {"PUBLICATION_RECOVERY","发布恢复"},
        {"BUILD_IDENTITY","构建物身份"},
        {"SUPPLY_CHAIN","供应链清单"},
        {"SLO_BUDGET","SLO误差预算"},
        {"MERGE","双方案覆盖与冲突"},
        {"CONTINUOUS_RUNTIME","持续运行与调度"},
        {"FAIR_CAPABILITY_SERVICE","全家族专家防饥饿"},
        {"LOSSLESS_IDENTITY","无损身份与缺陷回归"}
    };
    private static final String[][] R27_SECTIONS={
        {"R27_01_WIN_RATE_TRUTH","胜率真相与差距"},
        {"R27_02_EVOLUTION_TRUTH","进化真实性"},
        {"R27_03_CONTINUOUS_RUNTIME","持续运行与饥饿"},
        {"R27_04_UPGRADE_CONTINUITY","升级连续性"}
    };

    private static JSONObject bindSnapshot(JSONObject chapter,JSONObject source)throws JSONException {
        chapter.put("sourceSnapshotId",source.opt("snapshotSha256")==null?JSONObject.NULL:source.get("snapshotSha256"));
        chapter.put("sourceCommit",source.opt("sourceCommit")==null?JSONObject.NULL:source.get("sourceCommit"));
        chapter.put("apkHash",source.opt("apkSha256")==null?JSONObject.NULL:source.get("apkSha256"));
        return chapter;
    }

    private static JSONArray subsequentChapters(SQLiteDatabase db,JSONObject source,JSONObject report,List<Map<String,Object>> captured)throws JSONException {
        JSONArray chapters=new JSONArray();
        String state="INSUFFICIENT",reason="R27 schema not initialised in this capture";
        if(SchemaR27.ready(db)){
            try{
                for(Map<String,Object> chapter:captured==null?ReportDataR27.chapters(db):captured){
                    chapters.put(bindSnapshot(new JSONObject(JsonR27.write(chapter)),source));
                }
                return chapters;
            }catch(Exception error){
                report.put("r27ChaptersError",error.toString());
                state="ERROR";
                reason="R27 capture failed; see r27ChaptersError";
                chapters=new JSONArray();
            }
        }
        for(String[] spec:R27_SECTIONS){
            chapters.put(bindSnapshot(new JSONObject().put("sectionId",spec[0]).put("title",spec[1])
                    .put("status",state).put("reason",reason),source));
        }
        return chapters;
    }
    private static final int REPORT_ROWS = 64;

    private static final class RowWindow {
        final JSONArray rows;
        final boolean hasMore;
        RowWindow(JSONArray rows, boolean hasMore) {
            this.rows = rows;
            this.hasMore = hasMore;
        }
    }

    private static RowWindow rows(SQLiteDatabase db, String sql, CancellationSignal cancellation) throws JSONException {
        // Android's first CursorWindow fill counts the entire statement result.
        // Bound that native result to the displayed rows plus one lookahead row.
        JSONArray out = new JSONArray();
        try (Cursor c = db.rawQuery("SELECT * FROM (" + sql + ") LIMIT " + (REPORT_ROWS + 1), null, cancellation)) {
            while (c.moveToNext()) {
                if (out.length() == REPORT_ROWS) return new RowWindow(out, true);
            if(Thread.currentThread().isInterrupted())throw new IllegalStateException("REPORT_CANCELLED");
            JSONObject row=new JSONObject();for(int i=0;i<c.getColumnCount();i++){Object v=c.isNull(i)?JSONObject.NULL:c.getType(i)==Cursor.FIELD_TYPE_INTEGER?c.getLong(i):c.getType(i)==Cursor.FIELD_TYPE_FLOAT?c.getDouble(i):c.getString(i);row.put(c.getColumnName(i),v);}out.put(row);
            }
        }
        return new RowWindow(out, false);
    }
    private static String query(String id){switch(id){
        case "CONTINUOUS_RUNTIME":case "BACKGROUND":return "SELECT task_id,lane,cursor,status,blocked_reason,last_progress,steps,last_cpu_ms FROM r26_task ORDER BY task_id";
        case "TRAINING":case "PUBLICATION_RECOVERY":return "SELECT campaign_id,policy_hash,cursor,dev_n,dev_k,val_n,val_k,status FROM r26_candidate ORDER BY campaign_id,policy_hash";
        case "FAMILIES":return "SELECT * FROM r26_capability WHERE kind='FAMILY' ORDER BY mechanism";
        case "EXPERTS":return "SELECT cap.mechanism AS expert_id,cap.state AS capability_state,cap.last_progress,e.experiment_id,a.audit_id,e.campaign_id,coalesce(e.cursor,0) AS cursor,CASE WHEN e.experiment_id IS NOT NULL THEN e.status WHEN a.audit_id IS NOT NULL THEN 'AUDIT' ELSE 'UNSERVED' END AS status,e.proposal_json,e.result_json,a.receipt_json FROM r26_capability cap LEFT JOIN r26_expert_experiment e ON e.rowid=(SELECT x.rowid FROM r26_expert_experiment x WHERE x.expert_id=cap.mechanism ORDER BY x.created_at DESC,x.experiment_id DESC LIMIT 1) LEFT JOIN r26_expert_audit a ON a.rowid=(SELECT x.rowid FROM r26_expert_audit x WHERE x.expert_id=cap.mechanism ORDER BY x.recorded_at DESC,x.audit_id DESC LIMIT 1) WHERE cap.kind='EXPERT' ORDER BY cap.mechanism";
        case "FAIR_CAPABILITY_SERVICE":return "SELECT * FROM r26_capability ORDER BY mechanism";
        case "EVOLUTION":return "SELECT count(*) attempts,count(DISTINCT policy_hash) uniquePolicies,sum(category='STRUCTURAL_CANDIDATE') structuralCandidates,sum(behavior_novel) behaviorNovel,sum(research_accepted) researchAccepted,sum(prospective_qualified) prospectiveQualified,sum(verified_improvement) verifiedImprovements FROM r26_evolution";
        case "EXPERIMENT_LEDGER":return "SELECT campaign_id,snapshot_hash,source_through,status,created_at FROM r26_foundry ORDER BY created_at";
        case "TEST_BUDGET":return "SELECT genome_key,cohort,evidence_digest,look,family_alpha FROM r26_look ORDER BY genome_key,look";
        case "EVIDENCE":return "SELECT q.*,a.through_ordinal AS aggregate_through FROM r26_cohort q LEFT JOIN r26_evidence_cursor a ON a.policy_hash=q.genome_key ORDER BY q.genome_key";
        case "CALIBRATION":case "AUTHORITY":return "SELECT * FROM r26_qualification_result ORDER BY checked_at DESC";
        case "RETENTION":return "SELECT * FROM r26_storage_measurement ORDER BY kind";
        case "FREEZE":return "SELECT policy_hash,count(*) frozen,min(target_ordinal) first_target,max(target_ordinal) last_target,sum(input_through>=target_ordinal OR frozen_at>=deadline_at) invalid FROM r26_frozen GROUP BY policy_hash";
        case "RECOVERY":return "SELECT policy_hash,source_hash,parent_hash,trained_through,created_at FROM r26_checkpoint_artifact ORDER BY created_at DESC";
        case "SETTLEMENT":return "SELECT count(*) event_count,min(issue_ordinal) first_ordinal,max(issue_ordinal) last_ordinal FROM r26_feedback";
        case "PERFORMANCE":case "SLO_BUDGET":return "SELECT task_id,count(*) slices,sum(cpu_ms) cpu_ms,max(cpu_ms) max_cpu_ms,sum(blocked_reason LIKE 'CAPACITY_FAIL%') capacity_fail FROM r26_progress GROUP BY task_id";
        case "POLICY_IDENTITY":return "SELECT policy_hash,canonical_text,parent,operation FROM r26_candidate ORDER BY policy_hash";
        case "LOSSLESS_IDENTITY":return "SELECT policy_hash,canonical_policy,numerical_abi,created_at FROM r26_policy_identity ORDER BY policy_hash";
        default:return null;
    }}
    public static String json(SQLiteDatabase db){return json(db,new JSONObject());}
    private static JSONObject facts(SQLiteDatabase db, CancellationSignal cancellation)throws JSONException {
        JSONObject facts=new JSONObject();if(!RuntimeSchemaR26.ready(db))return facts;
        try(Cursor present=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='r26_capability_source'",null,cancellation)){if(present.moveToFirst())try(Cursor binding=db.rawQuery("SELECT numerical_abi FROM r26_capability_source WHERE singleton=1",null,cancellation)){if(binding.moveToFirst())facts.put("capabilityNumericalAbi",binding.getString(0));}}
        facts.put("serviceTotals",ServiceTotalsR26.snapshot(db));
        try(Cursor installed=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='r26_training_step'",null,cancellation)){if(installed.moveToFirst()){
            boolean statistics=StatisticalTrainingStepStoreR26.installed(db);
            facts.put("trainingStepDiagnostics",rows(db,statistics?StatisticalTrainingStepStoreR26.reportRows():"SELECT policy_hash,campaign_id,sample_ordinal,member_key,source_hash,source_kind,kernel_update,loss_before,loss_after,gradient_norm,parameter_delta_norm,input_hash,objective,before_state_hash,after_state_hash,gap_reset,optimizer,scope,batch_checkpoint,receipt_hash FROM r26_training_step ORDER BY rowid DESC LIMIT 64", cancellation).rows);
            JSONObject summary=new JSONObject().put("scope","Measured gradient or sufficient-statistic kernels only; other kernels are not inferred. Combined last8192 update details; folded counts are events, not qualification. Statistical updates have no fabricated gradient.");
            String measured="SELECT policy_hash,campaign_id,sample_ordinal FROM r26_training_step"+(statistics?" UNION ALL SELECT policy_hash,campaign_id,sample_ordinal FROM "+StatisticalTrainingStepStoreR26.TABLE:"");
            try(Cursor c=db.rawQuery("SELECT count(*) FROM ("+measured+")",null,cancellation)){if(c.moveToFirst())summary.put("retainedKernelUpdates",c.getLong(0));}
            try(Cursor c=db.rawQuery("SELECT count(*) FROM (SELECT policy_hash,campaign_id,sample_ordinal FROM ("+measured+") GROUP BY policy_hash,campaign_id,sample_ordinal)",null,cancellation)){if(c.moveToFirst())summary.put("retainedPolicySamples",c.getLong(0));}
            try(Cursor c=db.rawQuery("SELECT coalesce(sum(folded),0) FROM r26_retention_total WHERE kind IN ('training_step_details','statistic_training_step_details')",null,cancellation)){summary.put("omittedOldUpdateDetails",c.moveToFirst()?c.getLong(0):0);}facts.put("trainingStepSummary",summary);
        }}
        facts.put("sessions",rows(db,"SELECT * FROM r26_session ORDER BY heartbeat DESC,session_id LIMIT 32", cancellation).rows);
        facts.put("tasks",rows(db,"SELECT task_id,lane,cursor,status,last_progress,last_cpu_ms,last_served,next_at,blocked_reason FROM r26_task ORDER BY task_id", cancellation).rows);
        // FAIR_CAPABILITY_SERVICE uses the task CPU rows above. The normal
        // export renders liveness from chapter 4 of its R30 capture. Only
        // renderLegacy needs to compute that chapter independently.
        List<Long> cpu=new ArrayList<>();long total=0,first=Long.MAX_VALUE,last=0;
        try(Cursor c=db.rawQuery("SELECT cpu_ms,recorded_at FROM r26_progress ORDER BY receipt_id DESC LIMIT 4096",null,cancellation)){while(c.moveToNext()){long ms=c.getLong(0);if(ms<0)throw new IllegalStateException("REPORT_NEGATIVE_CPU_RECEIPT");cpu.add(ms);total=Math.addExact(total,ms);first=Math.min(first,c.getLong(1));last=Math.max(last,c.getLong(1));}}
        Collections.sort(cpu);JSONObject performance=new JSONObject().put("metric","RESEARCH_SLICE_CPU_MS").put("n",cpu.size()).put("cpuTotalMs",total).put("window",new JSONObject().put("selection","LAST_4096_PERSISTED_RESEARCH_SLICE_RECEIPTS").put("firstRecordedAt",cpu.isEmpty()?JSONObject.NULL:first).put("lastRecordedAt",cpu.isEmpty()?JSONObject.NULL:last)).put("scope","Retained research task CPU including owned numerical workers; receipts may span sessions/source versions and do not record per-slice device/ABI; not P0 elapsed, writer wait, resume latency or a device SLO acceptance");
        if(!cpu.isEmpty())performance.put("P50",cpu.get((int)Math.ceil(cpu.size()*.50)-1)).put("P95",cpu.get((int)Math.ceil(cpu.size()*.95)-1)).put("P99",cpu.get((int)Math.ceil(cpu.size()*.99)-1)).put("max",cpu.get(cpu.size()-1));facts.put("performance",performance);
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='draws'",null,cancellation)){if(c.moveToFirst())try(Cursor d=db.rawQuery("SELECT issue FROM draws ORDER BY issue DESC LIMIT 1",null,cancellation)){if(d.moveToFirst())facts.put("asOfIssue",d.getString(0));}}
        JSONArray never=new JSONArray();try(Cursor c=db.rawQuery("SELECT mechanism,state,reason FROM r26_capability WHERE last_progress=0 ORDER BY mechanism",null,cancellation)){while(c.moveToNext())never.put(new JSONObject().put("mechanism",c.getString(0)).put("state",c.getString(1)).put("reason",c.getString(2)));}facts.put("neverProgressed",never);return facts;
    }
    public static String json(SQLiteDatabase db,JSONObject source){
        return json(db,source,null);
    }
    public static String json(SQLiteDatabase db, JSONObject source, List<Map<String,Object>> capturedR27) {
        try {
            return document(db, source, capturedR27, null, step -> {}).toString(2);
        } catch (JSONException failure) {
            throw new IllegalStateException("R26_REPORT_ENVELOPE", failure);
        }
    }

    public static void writeSnapshot(SQLiteDatabase db, JSONObject source, List<Map<String,Object>> capturedR27,
            CancellationSignal cancellation, Consumer<String> progress, Writer out) throws IOException {
        if (!db.isReadOnly()) throw new IllegalArgumentException("R26_REPORT_SNAPSHOT_READONLY");
        try {
            JSONObject report = document(db, source, capturedR27, cancellation, progress);
            cancellation.throwIfCanceled();
            progress.accept("写入 R26 策略报告");
            ReportJsonWriterR31.write(report, out);
        } catch (JSONException failure) {
            throw new IOException("R26_REPORT_ENVELOPE", failure);
        }
    }

    private static JSONObject document(SQLiteDatabase db, JSONObject source, List<Map<String,Object>> capturedR27,
            CancellationSignal cancellation, Consumer<String> progress) throws JSONException {
        JSONObject root=new JSONObject();root.put("schema","R26_REPORT_2");root.put("metricRegistrySha256",ReportMetricContractR26.REGISTRY_SHA256);root.put("snapshotHash",source.opt("snapshotSha256"));root.put("sourceCommit",source.opt("sourceCommit"));root.put("apkHash",source.opt("apkSha256"));root.put("overallAcceptance","INCOMPLETE");root.put("naturalQuality","INSUFFICIENT");root.put("physicalDevice","NOT_RUN");JSONArray sections=new JSONArray();
        progress.accept("读取 R26 运行与训练收据");
        JSONObject facts = new JSONObject();
        try {
            facts = facts(db, cancellation);
        } catch (Exception error) {
            if (cancellation != null) cancellation.throwIfCanceled();
            root.put("captureFactsError", error.toString());
        }
        boolean runtimeReady=RuntimeSchemaR26.ready(db), r27Ready=SchemaR27.ready(db);
        if (runtimeReady) {
            progress.accept("核对 R26 策略与资格证据");
            try {
                root.put("strategyAssessment", StrategyAssessmentR26.snapshot(db, cancellation));
            } catch (Exception error) {
                if (cancellation != null) cancellation.throwIfCanceled();
                root.put("strategyAssessmentError", error.toString());
            }
        }
        if(facts.has("serviceTotals"))root.put("committedResearchService",facts.get("serviceTotals"));
        progress.accept("绑定 R27 历史附章");
        JSONArray r27Chapters=subsequentChapters(db,source,root,capturedR27);
        if (cancellation != null) cancellation.throwIfCanceled();
        JSONObject r27Truth=r27Chapters.optJSONObject(0);
        if(r27Truth!=null&&!r27Truth.has("conclusionTemplate"))r27Truth=null;
        root.put("r27Schema",ReportR27.SCHEMA);
        Map<String, RowWindow> sectionRows = new HashMap<>();
        Map<String, Long> sectionCounts = new HashMap<>();
        for(String[] spec:SECTIONS){
            if (cancellation != null) cancellation.throwIfCanceled();
            progress.accept("R26 / " + spec[1]);
            long chapterStart=System.nanoTime();JSONObject s=bindSnapshot(new JSONObject(),source);s.put("sectionId",spec[0]);s.put("title",spec[1]);s.put("schemaVersion","R26_REPORT_2");s.put("evidenceLevel","ANDROID_DATABASE_SNAPSHOT");s.put("asOfIssue",facts.opt("asOfIssue")==null?JSONObject.NULL:facts.get("asOfIssue"));s.put("policyHash",JSONObject.NULL);s.put("metricDefinition","Persisted receipts; history selection and natural qualification remain separate");s.put("repairCardIds",new JSONArray());s.put("evidenceRefs",new JSONArray().put("catalog/").put("UPGRADE_DIAGNOSIS.json"));s.put("truncated",false);s.put("errorChain",new JSONArray());
            String sql=query(spec[0]);boolean r27Source=sql==null&&ReportDataR27.query(spec[0])!=null&&r27Ready;if(r27Source)sql=ReportDataR27.query(spec[0]);
            JSONArray data=new JSONArray();long expectedRows=0;String status="NOT_RUN",reason="Full chapter acceptance evidence has not been collected; existing report catalog is retained";
            if(spec[0].equals("DEVICE"))reason=ReportDataR27.DEVICE_REASON;
            if("RANKING".equals(spec[0])&&r27Source&&runtimeReady){
                Map<String,Object> read=ReportDataR27.ranking(db,cancellation);
                JSONObject rank=new JSONObject(JsonR27.write(read));
                s.put("rankReadback",rank);
                s.put("cacheInventory",new JSONObject(JsonR27.write(ChartCacheCensusR24.scan(db,cancellation))));
                JSONObject snapshot=rank.optJSONObject("snapshot");
                if(snapshot==null){status="ERROR";reason="已结排名本轮读取失败，上一版日期仅供核对。";}
                else{
                    data=snapshot.getJSONArray("rows");expectedRows=data.length();
                    status=snapshot.optLong("eligible")==0?"INSUFFICIENT":"PARTIAL";
                    reason=rank.optBoolean("cacheMatchesSnapshot")?"已与同快照的原冻结和原结算逐项核对。":
                            "只列本次原件复算结果，缓存未通过同快照核对。";
                }
            }else if(sql!=null&&runtimeReady)try{
                RowWindow window = sectionRows.get(sql);
                if (window == null) {
                    window = rows(db, sql, cancellation);
                    sectionRows.put(sql, window);
                }
                data = window.rows;
                expectedRows = data.length();
                if (window.hasMore) {
                    Long count = sectionCounts.get(sql);
                    if (count == null) {
                        try (Cursor c = db.rawQuery("SELECT count(*) FROM (" + sql + ")", null, cancellation)) {
                            if (!c.moveToFirst()) throw new IllegalStateException("REPORT_SECTION_COUNT_MISSING");
                            count = c.getLong(0);
                        }
                        sectionCounts.put(sql, count);
                    }
                    expectedRows = count;
                }
                status="PARTIAL";reason="Actual persisted records exported; mechanism, latency and natural-quality criteria require separate validation";
                if(r27Source&&"REQUIREMENTS".equals(spec[0])){
                    String unavailable=appendRequirements(db,source,data,facts,cancellation);
                    if(unavailable==null){
                        expectedRows++;
                        reason="已核对历史要求和文件卡片的登记状态，实际功能与回归测试仍需逐项验收";
                    }else{
                        status="INSUFFICIENT";
                        reason=unavailable;
                    }
                }
            } catch (Exception error) {
                if (cancellation != null) cancellation.throwIfCanceled();
                status="ERROR";reason=error.toString();JSONArray chain=new JSONArray();
                for(Throwable x=error;x!=null;x=x.getCause())chain.put(x.getClass().getName()+":"+x.getMessage());s.put("errorChain",chain);
            }
            if(r27Source&&status.equals("PARTIAL")&&data.length()==0){status="INSUFFICIENT";reason="R27 data source is empty for this capture: "+sql;}
            if(spec[0].equals("CONCLUSION")&&r27Truth!=null){status="PARTIAL";reason="R27-01 data-selected conclusion template plus separate engineering/quality/mainline flags; never PASS";data.put(new JSONObject().put("conclusionTemplate",r27Truth.opt("conclusionTemplate")).put("conclusion",r27Truth.opt("conclusion")).put("engineeringPass",false).put("qualityPass",false).put("mainlinePass",false).put("reading","engineering/quality/mainline/device are signed separately (docs/12 12.4)"));}
            s.put("status",status);s.put("reason",reason);s.put("denominator",data.length());s.put("expectedRows",spec[0].equals("FAMILIES")?24:spec[0].equals("EXPERTS")?16:spec[0].equals("FAIR_CAPABILITY_SERVICE")?40:expectedRows);s.put("availableRows",expectedRows);s.put("exportedRows",data.length());s.put("omittedRows",Math.max(0,expectedRows-data.length()));boolean inventory=spec[0].equals("FAMILIES")||spec[0].equals("EXPERTS")||spec[0].equals("FAIR_CAPABILITY_SERVICE");s.put("missingInventoryRows",inventory?Math.max(0,s.getLong("expectedRows")-expectedRows):0);s.put("unexpectedInventoryRows",inventory?Math.max(0,expectedRows-s.getLong("expectedRows")):0);s.put("truncated",s.getLong("omittedRows")>0);s.put("metrics",data);s.put("requiredMetrics",new JSONArray(ReportMetricContractR26.metrics(spec[0])));if(spec[0].equals("FAMILIES")||spec[0].equals("EXPERTS")||spec[0].equals("FAIR_CAPABILITY_SERVICE")){s.put("capabilityNumericalAbi",facts.opt("capabilityNumericalAbi")==null?JSONObject.NULL:facts.get("capabilityNumericalAbi"));s.put("capabilityMatchesCaptureRule",!facts.has("capabilityNumericalAbi")||source.isNull("generatedRuleSha256")?JSONObject.NULL:facts.getString("capabilityNumericalAbi").equals(source.optString("generatedRuleSha256")));}s.put("metricResults",metricResults(spec[0],data,source,facts));if(spec[0].equals("EXPERTS"))s.put("rowGranularity","ONE_REGISTERED_EXPERT_WITH_LATEST_EXPERIMENT_AND_AUDIT; full history remains in SQLite snapshot");if((spec[0].equals("PERFORMANCE")||spec[0].equals("SLO_BUDGET"))&&facts.has("performance")){s.put("measurementPopulation","RESEARCH_SLICE_CPU_MS");s.put("metricDefinition",facts.getJSONObject("performance").getString("scope"));}s.put("elapsedMs",(System.nanoTime()-chapterStart)/1000000);sections.put(s);if(spec[0].equals("IDENTITY"))for(int r=0;r<r27Chapters.length();r++)sections.put(r27Chapters.get(r));
        }root.put("sections",sections);root.put("expectedSections",40+r27Chapters.length());root.put("exportedSections",sections.length());root.put("independentOpportunitiesAreNotActionCount",true);return root;
    }
    // Only the jointly committed health sample can describe the ledger of this
    // installed package. Never obtain missing data from the current wall clock,
    // the running process or a different report after the database was frozen.
    @SuppressWarnings("unchecked")
    private static Map<String,Object> canonicalRecord(String text) {
        Object value=JsonR27.parse(text);
        if(!(value instanceof Map)||!JsonR27.write(value).equals(text))
            throw new IllegalArgumentException("R29_NON_CANONICAL");
        return (Map<String,Object>)value;
    }

    private static String appendRequirements(SQLiteDatabase db,JSONObject source,
            JSONArray data,JSONObject facts,CancellationSignal signal)throws JSONException {
        String sql="SELECT key,CASE WHEN typeof(payload_json)='text' AND "
                +"length(CAST(payload_json AS BLOB)) BETWEEN 1 AND 32768 THEN payload_json END,"
                +"updated_at FROM r27_chart_cache WHERE panel_id='r29' "
                +"AND key IN ('baseline-identity','legacy-preservation') ORDER BY key LIMIT 3";
        try(Cursor cursor=db.rawQuery(sql,null,signal)){
            if(!cursor.moveToFirst())return "未采集本次安装的保全记录";
            if(!"baseline-identity".equals(cursor.getString(0))||cursor.isNull(1)
                    ||cursor.getType(2)!=Cursor.FIELD_TYPE_INTEGER||cursor.getLong(2)<=0)
                return "缺少有效安装记录";
            long at=cursor.getLong(2);
            Map<String,Object> installed=canonicalRecord(cursor.getString(1));
            if(!cursor.moveToNext()||!"legacy-preservation".equals(cursor.getString(0))
                    ||cursor.isNull(1)||cursor.getType(2)!=Cursor.FIELD_TYPE_INTEGER||cursor.getLong(2)!=at)
                return "保全清单与安装记录未在同次采集中提交";
            String original=cursor.getString(1);
            if(cursor.moveToNext())return "保全原件不唯一";
            if(signal!=null)signal.throwIfCanceled();
            Map<String,Object> ledger=canonicalRecord(original);
            // The schema has twenty validated fields. Do not export arbitrary
            // additional payload from a damaged or unknown cache version.
            if(!LegacyContinuityR27.preservedCache(ledger)||ledger.size()!=20)
                return "保全原件的摘要、状态或关联未通过核对";
            JSONObject proof=source.optJSONObject("verifiedInstallationR341");
            if(proof==null||!BaselineIdentityR29.hex64(source.opt("snapshotSha256")))
                return "缺少快照或安装回执";
            Map<String,Object> manifest=new HashMap<>(),owner=new HashMap<>();
            for(String k:new String[]{"apkSha256","signingCertificateSha256","sourceCommit"})
                manifest.put(k,source.opt(k));
            for(String k:new String[]{"sourceCommit","installedVersionCode","releaseManifestSha256",
                    "state","apkSha256","certificateSha256"})owner.put(k,proof.opt(k));
            if(!"PARTIAL".equals(BaselineIdentityR29.compareCapture(manifest,owner,installed)))
                return "保全记录与快照中的安装身份未能互证";
            JSONObject joined=new JSONObject().put("panel_id","r29").put("key","legacy-preservation")
                    .put("updated_at",at).put("payload_json",original);
            JSONObject registry=RequirementRegistryR35.reopen(source);
            if(registry!=null)facts.put(RequirementRegistryR35.KEY,registry);
            facts.put("preservationR35",new JSONObject(original));
            data.put(joined);
            return null;
        }catch(IllegalArgumentException malformed){
            if(signal!=null)signal.throwIfCanceled();
            return "保全原件格式无效";
        }
    }

    /** Each required metric has an explicit value or named missing-evidence state; no omitted contract fields. */
    private static JSONObject metricResults(String id,JSONArray rows,JSONObject source,JSONObject facts)throws JSONException {
        Map<String,Object> values=new HashMap<>();Map<String,String> definitions=new HashMap<>();String ref="R26_REPORT.json#"+id;
        if(id.equals("REQUIREMENTS")){
            JSONObject ledger=facts.optJSONObject("preservationR35");
            if(ledger!=null){
                values.put("1832Legacy",ledger.getLong("requirements"));
                values.put("299Cards",ledger.getLong("fileCards"));
                values.put("statusCounts",ledger.getJSONObject("byOriginalStatus"));
                definitions.put("1832Legacy","原要求条数，保留未复核、失败和待验项");
                definitions.put("299Cards","文件卡片登记数，关联对象已核对");
                definitions.put("statusCounts","原状态按要求编号汇总，未将保全记录换算为通过率");
                JSONObject registry=facts.optJSONObject(RequirementRegistryR35.KEY);
                if(registry!=null){
                    values.put("P001_P124",registry.getInt("P001_P124"));
                    values.put("newCards",registry.getJSONObject("newCards"));
                    definitions.put("P001_P124","历史编号逐项核对，保留原始证据与未验状态");
                    definitions.put("newCards","统一登记按来源分组，afterR24 排除共享旧卡。登记不证明已完成或通过");
                }
            }
        }else if(id.equals("IDENTITY")){
            for(String[] field:new String[][]{{"repoCommit","sourceCommit"},{"generatedHash","generatedRuleSha256"},{"apkHash","apkSha256"},{"snapshotHash","snapshotSha256"}})if(source.has(field[1]))values.put(field[0],source.get(field[1]));
            values.put("exportedAt",System.currentTimeMillis());definitions.put("exportedAt","Report rendering wall time, distinct from the frozen database snapshot time");
        }else if(id.equals("BUILD_IDENTITY")){
            for(String[] field:new String[][]{{"checkout","sourceCommit"},{"tree","sourceTreeSha256"},{"generated","generatedRuleSha256"},{"apk","apkSha256"},{"signature","signingCertificateSha256"}})if(source.has(field[1]))values.put(field[0],source.get(field[1]));
            values.put("applicationId",ReleaseManifestR926.APPLICATION_ID);values.put("versionCode",ReleaseManifestR926.VERSION_CODE);
        }else if(id.equals("FAMILIES")){values.put("mechanism",rows);values.put("codeHash",com.ethk3.novaonepro.ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256);definitions.put("codeHash","Closed numerical ABI of the compiled family implementation set; not a per-family decisive experiment");values.put("status",rows);}
        else if(id.equals("EXPERTS")){for(String metric:new String[]{"task","proposal","ASTdiff","falsifier","experiment","acceptedReason"}){JSONArray evidence=new JSONArray();for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);JSONObject proposal;try{proposal=new JSONObject(row.optString("proposal_json","{}"));}catch(JSONException malformed){proposal=new JSONObject().put("status","ERROR").put("reason",malformed.toString()).put("rawEvidenceRef","r26_expert_experiment.proposal_json");}Object value=metric.equals("task")?row.opt("expert_id"):metric.equals("experiment")?row.opt("experiment_id"):metric.equals("proposal")?proposal:metric.equals("ASTdiff")?proposal.opt("typedDiff"):metric.equals("falsifier")?proposal.opt("falsifier"):row.opt("result_json");if(value!=null&&value!=JSONObject.NULL)evidence.put(new JSONObject().put("expert",row.opt("expert_id")).put("value",value));}if(evidence.length()>0)values.put(metric,evidence);}}
        else if(id.equals("FREEZE")){values.put("hash",rows);definitions.put("hash","Frozen checkpoint/source records; exact 100-cell/1200-action event is R26_FROZEN_SURFACE.json");ref="R26_FROZEN_SURFACE.json";}
        else if(id.equals("EVOLUTION")&&rows.length()>0){JSONObject row=rows.getJSONObject(0);for(String[] f:new String[][]{{"attempted","attempts"},{"structural","structuralCandidates"},{"research","researchAccepted"},{"verified","verifiedImprovements"}})if(row.has(f[1]))values.put(f[0],row.get(f[1]));}
        else if(id.equals("TRAINING")&&facts.has("trainingStepDiagnostics")){
            JSONArray steps=facts.getJSONArray("trainingStepDiagnostics");if(steps.length()>0){values.put("labelsConsumed",facts.get("trainingStepSummary"));for(String metric:new String[]{"weightDelta","optimizer","checkpoint","CAS","lag"})values.put(metric,steps);}
            definitions.put("labelsConsumed","Retained policy/source sample counts only for measured kernels; folded details are update events, not distinct labels or future quality");definitions.put("weightDelta","Measured parameter L2 delta and either an objective gradient or named sufficient-statistic change on the same frozen pre-label input. Statistical rows explicitly report gradient as not applicable, never zero; each objective names its coordinates and joint/marginal loss. No monotone-descent or deployment-quality claim");definitions.put("optimizer","Executed kernel update protocol and declared counter provenance: known lifetime, legacy lower bound or updates since import; full slots/statistics reside in its complete checkpoint");definitions.put("checkpoint","Per-sample before/after state hash commitments bound to the actual committed batch manifest; superseded historical files may expire under checkpoint retention");definitions.put("CAS","These immutable rows commit in the same fenced candidate/live/expert CAS transaction as their batch manifest; no independent authority is granted");definitions.put("lag","Measured per-update gap_reset flag; no fabricated adjacent transition across unknown labels");
        }
        else if(id.equals("CALIBRATION")){JSONArray ece=new JSONArray(),matched=new JSONArray();for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);ece.put(new JSONObject().put("policyHash",row.opt("policy_hash")).put("fitActs",row.opt("fit_acts")).put("validationActs",row.opt("validation_acts")).put("value",row.opt("ece")).put("state",row.opt("reason")));matched.put(new JSONObject().put("policyHash",row.opt("policy_hash")).put("pairedLower",row.opt("paired_lower")));}if(rows.length()>0){values.put("ECE",ece);values.put("matchedBaseline",matched);}values.put("bins",EvidenceBlockR26.BINS);definitions.put("bins","Preregistered raw selected-ACT probability bins; ECE uses 10 calibrated bins on a strictly later calendar quarter");}
        else if(id.equals("AUTHORITY")){if(rows.length()>0){values.put("blockReason",rows);values.put("nextTrigger","NEXT_PREREGISTERED_CALENDAR_ENDPOINT_OR_REQUIRED_TERMINAL_LABEL");}}
        else if(id.equals("TEST_BUDGET")){if(rows.length()>0){for(String metric:new String[]{"cohort","evidenceDigest","look"})values.put(metric,rows);JSONArray reserved=new JSONArray();for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);int look=row.getInt("look");reserved.put(new JSONObject().put("genome",row.getString("genome_key")).put("cohort",row.getString("cohort")).put("look",look).put("allocatedAlpha",SelectiveEvidenceSU2.alphaForLook(row.getDouble("family_alpha"),look)));}values.put("alphaReserved",reserved);}definitions.put("alphaReserved","family_alpha is the lifetime family allocation; look allocation is family_alpha/(look*(look+1)), never the family allocation per look");}
        else if(id.equals("CONTINUOUS_RUNTIME")||id.equals("BACKGROUND")){if(rows.length()>0){values.put("blockedReason",rows);values.put("lastActualProgress",rows);}values.put("chargingTelemetryOnly",true);definitions.put("chargingTelemetryOnly","Runtime eligibility has no charging/screen/idle input; this states the configured rule, not a measured unplugged device scenario");}
        else if(id.equals("FAIR_CAPABILITY_SERVICE")){if(rows.length()>0)values.put("familyService40",rows);definitions.put("familyService40","Actual capability records. Registered/executable is distinct from trained/served; missing work stays visible");}
        else if(id.equals("RETENTION")){if(rows.length()>0){values.put("models",rows);values.put("GC",rows);}definitions.put("models","Measured checkpoint artifact bytes and the configured byte cap, from the file owner");}
        else if(id.equals("RECOVERY")){if(rows.length()>0){values.put("checkpoint",rows);}definitions.put("lease","Committed checkpoint manifests reference parent/source/trained-through; crash-injection/device evidence is separate");}
        else if(id.equals("ACTION_SURFACE")){ref="R26_FROZEN_SURFACE.json";values.put("identity",ref);definitions.put("identity","Read the event's policy/target/checkpoint/source identity and explicit availability in the referenced immutable payload");}
        else if(id.equals("POLICY_IDENTITY")||id.equals("LOSSLESS_IDENTITY")){if(id.equals("LOSSLESS_IDENTITY"))ref="R26_POLICY_IDENTITIES.jsonl";if(rows.length()>0)values.put("policyHash",rows);values.put("protocolVersion","STARCORE_POLICY_R26_V1");}
        else if(id.equals("CONCLUSION")){values.put("engineeringPass",false);values.put("qualityPass",false);values.put("mainlinePass",false);values.put("missingEvidence","See per-metric state, original 96-check catalog, device receipts and natural prospective cohort. No overall acceptance is inferred from report completeness.");}
        if(id.equals("CONTINUOUS_RUNTIME")){if(facts.has("sessions"))values.put("session",facts.get("sessions"));definitions.put("session","Last 32 persisted sessions of this exact SQLite snapshot, including stopped/blocked sessions");}
        if(id.equals("FAIR_CAPABILITY_SERVICE")){if(facts.has("neverProgressed"))values.put("enabledButNeverRun",facts.get("neverProgressed"));if(facts.has("tasks"))values.put("cpuMs",facts.get("tasks"));definitions.put("cpuMs","Latest CPU measurement per research task; a shared task is not attributed independently to every family");definitions.put("enabledButNeverRun","Registered mechanisms with no committed numerical/audit progress; blocked and unimplemented mechanisms remain visible");}
        if((id.equals("PERFORMANCE")||id.equals("SLO_BUDGET"))&&facts.has("performance")){JSONObject p=facts.getJSONObject("performance");for(String key:new String[]{"P50","P95","P99","max"})if(id.equals("PERFORMANCE")&&p.has(key)){values.put(key,p.get(key));definitions.put(key,p.getString("scope")+"; nearest-rank quantile of "+p.getInt("n")+" retained receipts");}if(id.equals("PERFORMANCE")){values.put("CPU",p);definitions.put("CPU",p.getString("scope"));}else{values.put("metric",p.get("metric"));values.put("window",p.get("window"));values.put("n",p.get("n"));if(p.has("P95"))values.put("p95",p.get("P95"));if(p.has("P99"))values.put("p99",p.get("P99"));definitions.put("p95",p.getString("scope"));definitions.put("p99",p.getString("scope"));}}
        JSONObject result=new JSONObject();for(String metric:ReportMetricContractR26.metrics(id)){
            Object value=values.get(metric);JSONObject m=new JSONObject().put("value",value==null?JSONObject.NULL:value).put("status",value==null||value==JSONObject.NULL?"INSUFFICIENT":"OBSERVED").put("definition",definitions.getOrDefault(metric,"Persisted evidence with the scope/denominator of this section; observation is not an acceptance PASS")).put("evidenceRef",ref);
            if(value==null||value==JSONObject.NULL)m.put("reason","REQUIRED_METRIC_EVIDENCE_NOT_AVAILABLE_IN_THIS_CAPTURE");result.put(metric,m);
        }return result;
    }
    /** R30-B01-05 第4章 任务活性：每个 r26_task 按 TaskLivenessR30.classify 判定；缺少事实的字段传 -1（UNKNOWN，不当作正常）。
     * pending 取任务自报的 pending 列、提交游标取 last_committed_seq 列；当前 schema 无这两列时整列为 -1。 */
    static JSONObject taskLivenessR30(SQLiteDatabase db)throws JSONException{
        ReportR27.R30Input capture=ReportSnapshotR30.capture(db);
        Object fact=capture.data.get("taskLiveness");
        if(!(fact instanceof Map))return new JSONObject().put("status","UNKNOWN_SOURCE_MISSING").put("captureErrors",new JSONArray(capture.errors));
        JSONObject out=new JSONObject(JsonR27.write(fact));JSONObject sum=out.getJSONObject("summary");
        JSONArray unknown=new JSONArray();JSONArray tasks=out.getJSONArray("tasks");for(int i=0;i<tasks.length();i++)if("UNKNOWN".equals(tasks.getJSONObject(i).getString("state")))unknown.put(tasks.getJSONObject(i).get("taskId"));
        return out.put("chapter","4 任务活性").put("status",unknown.length()>0?"INSUFFICIENT":"MEASURED").put("unknownTasks",unknown).put("m12",sum.get("m12"));
    }
    public static String render(SQLiteDatabase db){return ReportR27.summaryR30(ReportDataR27.chaptersR30(db));}
    public static String renderLegacy(SQLiteDatabase db){
        StringBuilder b=new StringBuilder("\nR26 持续研究\n");if(!RuntimeSchemaR26.ready(db))return b.append("等待运行会话初始化；工程/能力/自然质量/真机分别验收。\n").toString();
        try(Cursor c=db.rawQuery("SELECT task_id,lane,cursor,status,coalesce(blocked_reason,''),steps,last_cpu_ms FROM r26_task ORDER BY lane,task_id",null)){while(c.moveToNext())b.append(c.getString(1)).append(' ').append(c.getString(0)).append("：").append(c.getString(3)).append("；已提交游标 ").append(c.getLong(2)).append("；切片 ").append(c.getLong(5)).append("；CPU ").append(c.getLong(6)).append("ms ").append(c.getString(4)).append('\n');}
        try{JSONObject live=taskLivenessR30(db);b.append("\n第4章 任务活性（M12）\n");JSONArray t=live.optJSONArray("tasks");
            if(t!=null)for(int i=0;i<t.length();i++){JSONObject r=t.getJSONObject(i);b.append(r.getString("taskId")).append("：").append(r.getString("state")).append('\n');}
            JSONObject sum=live.optJSONObject("summary");if(sum!=null)b.append("STALLED ").append(sum.opt("stalled")).append("；UNKNOWN ").append(sum.opt("unknown")).append("；M12=").append(sum.isNull("m12")?"INSUFFICIENT（有UNKNOWN任务）":String.valueOf(sum.opt("m12"))).append('\n');
            JSONArray u=live.optJSONArray("unknownTasks");if(u!=null&&u.length()>0)b.append("UNKNOWN任务：").append(u.join("、").replace("\"","")).append('\n');
        }catch(JSONException|RuntimeException unavailable){b.append("\n第4章 任务活性：INSUFFICIENT（").append(unavailable.getClass().getSimpleName()).append("）\n");}
        b.append("\n家族与专家实际能力状态\n");try(Cursor c=db.rawQuery("SELECT mechanism,state,reason FROM r26_capability ORDER BY mechanism",null)){while(c.moveToNext())b.append(c.getString(0)).append(" · ").append(c.getString(1)).append(" · ").append(c.getString(2)).append('\n');}
        return b.append("\n没有自然前瞻资格的候选仅进入影子研究；35%/37%/40%尚无新增合格证据。\n").toString();
    }
}
