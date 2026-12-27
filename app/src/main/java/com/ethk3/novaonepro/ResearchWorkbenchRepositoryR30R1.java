package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import java.util.*;
import com.ethk3.novaonepro.strategyv2.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;

/** One small read pins the six frame identities; immutable bodies are verified independently. */
final class ResearchWorkbenchRepositoryR30R1 {
    private ResearchWorkbenchRepositoryR30R1(){}

    static List<Panel> load(SQLiteDatabase db, int group, CancellationSignal cancel) {
        Page page = new Page(db, group);
        List<Panel> panels = new ArrayList<>();
        for (ResearchGraphSpecsR30R1.Spec spec : page.specs) panels.add(page.read(spec, cancel));
        return panels;
    }

    static final class Page {
        private final SQLiteDatabase db;
        final List<ResearchGraphSpecsR30R1.Spec> specs;
        private Map<String,String> frameIds;
        private String waiting;
        private final ResearchHeadR24.Reader heads;

        Page(SQLiteDatabase db, int group) {
            this.db = db;
            heads = new ResearchHeadR24.Reader(db);
            specs = ResearchGraphSpecsR30R1.group(group);
        }

        private Map<String,String> pin(CancellationSignal cancel) {
            String[] args = new String[specs.size() + 1];
            for (int i = 0; i < specs.size(); i++) args[i] = specs.get(i).id;
            args[specs.size()] = BuildConfig.SOURCE_COMMIT_R26;
            String values = String.join(",", Collections.nCopies(specs.size(), "(?)"));
            String sql = "WITH wanted(view_id) AS (VALUES " + values + ") SELECT w.view_id,("
                    + "SELECT c.frame_id FROM r30r1_chart_cache c JOIN r30r1_analysis_run r ON r.run_id=c.run_id "
                    + "WHERE c.view_id=w.view_id AND r.status='COMMITTED' ORDER BY (r.source_commit=?) DESC,"
                    + "c.updated_at DESC,c.frame_id LIMIT 1) FROM wanted w";
            Map<String,String> selected = new HashMap<>();
            try (Cursor c = db.rawQuery(sql, args, cancel)) {
                while (c.moveToNext()) selected.put(c.getString(0), c.getString(1));
            }
            return selected;
        }

        Panel read(ResearchGraphSpecsR30R1.Spec spec, CancellationSignal cancel) {
            return read(spec,cancel,null);
        }

        Panel read(ResearchGraphSpecsR30R1.Spec spec, CancellationSignal cancel,Map<String,Object> actual) {
            if(actual!=null)actual.clear();
            try {
                if(VisualProofR24.direct(spec.id)){
                    if(cancel!=null)cancel.throwIfCanceled();
                    Map<String,Object> source=VisualProofR24.firstPage(db,spec.id);
                    if(cancel!=null)cancel.throwIfCanceled();
                    Panel panel=originalPanel(spec,source);
                    if(actual!=null){
                        actual.put("view",spec.id);actual.put("source_commit",BuildConfig.SOURCE_COMMIT_R26);
                        actual.put("sourceState",source.get("status"));
                        for(String key:Arrays.asList("originalPageSha256","page","pageRows","totalRows","pageCount"))
                            actual.put(key,source.get(key));
                    }
                    return panel;
                }
                if (frameIds == null) frameIds = pin(cancel);
                String frame = frameIds.get(spec.id);
                Map<String,Object> head=heads.read(spec,cancel);
                if("R06".equals(spec.id)){
                    String dataset=VisualProofR24.student(db,cancel);
                    String match=VisualProofR24.componentFrame(db,dataset,cancel);
                    if(match!=null)frame=match;
                    else if(dataset!=null)return missing(spec,"WAITING_ANALYSIS","等待当前数据集的配对组件记录 · "+dataset);
                }
                if(Boolean.TRUE.equals(head.get("verified"))){
                    if(head.get("source_run")==null)
                        return missing(spec,"WAITING_ANALYSIS",sourceNote(head));
                    try(Cursor q=db.rawQuery("SELECT frame_id FROM r30r1_chart_cache WHERE view_id=? AND run_id=? "
                            +"ORDER BY updated_at DESC,frame_id LIMIT 1",new String[]{spec.id,(String)head.get("source_run")},cancel)){
                        if(!q.moveToFirst())return missing(spec,"WAITING_ANALYSIS",sourceNote(head)+"\n展示投影待恢复");
                        frame=q.getString(0);
                    }
                }
                if (frame == null) {
                    if (waiting == null) waiting = producerStatus(db, cancel);
                    return missing(spec, "WAITING_ANALYSIS", waiting);
                }
                return readOriginal(db,spec,frame,cancel,head,actual);
            } catch (OperationCanceledException | java.util.concurrent.CancellationException stopped) {
                throw stopped;
            } catch (RuntimeException failure) {
                return missing(spec, "READ_ERROR", failure.getClass().getSimpleName() + ":" + failure.getMessage());
            }
        }
    }

    static Panel readFrame(SQLiteDatabase db, ResearchGraphSpecsR30R1.Spec spec,
            String frameId, CancellationSignal cancel, Map<String,Object> head) {
        return readOriginal(db,spec,frameId,cancel,head,null);
    }
    static Panel readOriginal(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec,String frameId,
            CancellationSignal cancel,Map<String,Object> head,Map<String,Object> evidence){
        String sql = "SELECT c.view_id,CASE WHEN length(CAST(c.payload_json AS BLOB))<=262144 THEN c.payload_json END,c.payload_hash,r.dataset_hash,r.role,r.through_ordinal,"
                + "c.run_id,r.contract_hash,r.source_commit FROM r30r1_chart_cache c "
                + "JOIN r30r1_analysis_run r ON r.run_id=c.run_id WHERE c.view_id=? AND c.frame_id=? AND r.status='COMMITTED'";
        try (Cursor c = db.rawQuery(sql, new String[]{spec.id, frameId}, cancel)) {
            if (!c.moveToFirst()) return missing(spec, "READ_ERROR", "PINNED_FRAME_UNAVAILABLE");
            if (cancel != null) cancel.throwIfCanceled();
            String payload = c.getString(1);
            if (payload == null || payload.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 262144)
                throw new IllegalStateException("FRAME_BYTE_BUDGET");
            if (!ResearchContractR30R1.hash(payload).equals(c.getString(2)))
                throw new IllegalStateException("FRAME_HASH_MISMATCH");
            @SuppressWarnings("unchecked")
            Map<String,Object> frame = (Map<String,Object>) JsonR27.parse(payload);
            String producer = c.getString(8);
            ResearchOriginalR335 original=VisualProofR24.verify(db,spec,frameId,payload,c.getString(2),c.getString(6),
                    producer,c.getString(3),c.getString(4),c.getString(7),cancel);
            frame=original.display(frame);
            if(evidence!=null){
                evidence.put("run",c.getString(6));evidence.put("frame",frameId);
                evidence.put("original",original.originalHash);
                evidence.put("eligible",original.eligibleForResearchR24());
                evidence.put("projection",frame.get("status"));
                evidence.put("view",c.getString(0));evidence.put("source_commit",producer);
                evidence.put("frame_id",frameId);evidence.put("payload_hash",c.getString(2));
                evidence.put("dataset_hash",c.getString(3));evidence.put("role",c.getString(4));
                evidence.put("throughOrdinal",c.getLong(5));evidence.put("run_id",c.getString(6));
                evidence.put("inputHash",c.getString(7));evidence.put("originalSha256",original.originalHash);
            }
            Map<?,?> source = original.fields;
            if ("R06".equals(spec.id)) {
                for (String key : Arrays.asList("sourceContract", "mean", "lower95", "upper95", "componentPath",
                        "counterfactualHash", "status", "evaluatedIssues")) {
                    if (!JsonR27.write(source.get(key)).equals(JsonR27.write(frame.get(key))))
                        throw new IllegalStateException("R06_ORIGINAL_PROJECTION_CHANGED:" + key);
                }
                if(BuildConfig.SOURCE_COMMIT_R26.equals(producer)){
                    frame.put("armR24",com.ethk3.novaonepro.strategyv2.PruneLinkR24.details(
                            db,c.getString(6),c.getString(7),c.getString(3),frame));
                }
            } else if (!c.getString(7).equals(original.frameHash) || !spec.id.equals(source.get("viewId"))
                    || !matchesOriginalFrame(c.getString(7), frame)) {
                throw new IllegalStateException("RESEARCH_CACHE_NOT_BOUND_TO_ORIGINAL");
            }
            if(BuildConfig.SOURCE_COMMIT_R26.equals(producer)){
                if("R05".equals(spec.id))com.ethk3.novaonepro.strategyv2.FailureReceiptR24.graph(db,c.getString(6),c.getString(7),frame);
                if("R07".equals(spec.id))frame.put("trainingNoteR24",
                        com.ethk3.novaonepro.strategyv2.StudyOutcomeR24.describe(db,c.getString(6),"R07",null));
                if("R08".equals(spec.id))frame.put("trainingNoteR24",
                        com.ethk3.novaonepro.strategyv2.MechanismReplayR24.describe(db,c.getString(6)));
                if("R17".equals(spec.id))com.ethk3.novaonepro.strategyv2.StudyOutcomeR24.memoryGraph(
                        db,c.getString(6),c.getString(7),frame);
                if("R13".equals(spec.id))frame.put("trainingNoteR24",com.ethk3.novaonepro.strategyv2.StudyOutcomeR24.describe(
                        db,c.getString(6),"R13",null));
            }
            Panel panel = panel(spec, frame, c.getString(3), c.getString(4), c.getLong(5), c.getString(6));
            boolean current=Boolean.TRUE.equals(head.get("verified"));
            boolean archive=Boolean.TRUE.equals(head.get("archive"));
            if(current&&(!c.getString(6).equals(head.get("source_run"))||!c.getString(7).equals(head.get("input_hash"))))
                throw new IllegalStateException("RESEARCH_HEAD_REPLACED");
            if (!BuildConfig.SOURCE_COMMIT_R26.equals(producer)) {
                Panel previous = new Panel(panel.page, panel.title, panel.kind, panel.source, panel.window,
                        "历史帧 " + producer + (archive?" · 手动查阅":"。本版本暂无已提交帧。") + "\n" + panel.note, "HISTORICAL_ABI",
                        panel.points, panel.edges, panel.refs, panel.series);
                panel = new Panel(previous, panel.matrixRows, panel.matrixColumns);
            }
            if(BuildConfig.SOURCE_COMMIT_R26.equals(producer)&&!"R06".equals(spec.id)){
                String note=(current?sourceNote(head):archive?"手动查阅保存的历史帧。":"当前在等待。以下为历史帧，当前原因待观察。")
                        +"\n数据集 "+c.getString(3)+" · "+c.getString(4)+" · 截至 "+c.getLong(5)
                        +"\n原始记录 "+c.getString(6)+"\n展示帧 "+frameId+" · ORIGINAL_RECOMPUTED_R24";
                Panel labeled=new Panel(panel.page,panel.title,panel.kind,panel.source,panel.window,
                        note+"\n"+panel.note,current?panel.status:"HISTORICAL_WINDOW",panel.points,panel.edges,panel.refs,panel.series);
                panel=new Panel(labeled,panel.matrixRows,panel.matrixColumns);
                if("R04".equals(spec.id)&&original.intersectionHashR24()!=null){
                    panel=new Panel(panel,panel.matrixRows,panel.matrixColumns,null,
                            new com.ethk3.novaonepro.strategyv2.IntersectionRowsR24(frame,original.intersectionHashR24(),c.getString(6)));
                }
                if("R03".equals(spec.id)){
                    String digest=original.lagHashR24();
                    if(digest==null||!digest.equals(frame.get(LagResearchR24.DIGEST)))
                        throw new IllegalStateException("R03_SOURCE_WINDOW_MISMATCH");
                    LagResearchR24.Window lag=new LagResearchR24.Window((String)frame.get(LagResearchR24.DATA),digest);
                    if(!lag.dataset.equals(frame.get("datasetHash")))throw new IllegalStateException("R03_SOURCE_DATASET_MISMATCH");
                    panel=new Panel(panel,panel.matrixRows,panel.matrixColumns,lag);
                }
            }
            return panel;
        }
    }

    private static String calibrationTextR24(Object n){
        return n instanceof Number?String.format(java.util.Locale.ROOT,"%.5f",((Number)n).doubleValue()):"不可算";
    }
    static Panel originalPanel(ResearchGraphSpecsR30R1.Spec s,Map<String,Object> frame){
        String role="R16".equals(s.id)?"任务与实测资源":"R09".equals(s.id)?"专家处方核对":"R11".equals(s.id)?"历史确认":"R14".equals(s.id)?"模型观察":"授权交易核对";
        String table="R16".equals(s.id)?"r24_resource_grant / r24_resource_execution / r24_resource_birth":"R09".equals(s.id)?"r27_expert_proposal / r24_expert_gate / r27_lineage":"R11".equals(s.id)?"r30_frozen_confirm / r30_confirm_trace":
                "R14".equals(s.id)?"r34_atomnet_optimizer_step / r30_model_call":"r30r1_proposal / r974_exact_real_receipt";
        Panel base=panel(s,frame,"逐行见原始记录",role,-1,String.valueOf(frame.get("snapshot")));
        String label="R16".equals(s.id)?"分配窗":"R09".equals(s.id)?"原始处方":"R11".equals(s.id)?"确认任务":"R14".equals(s.id)?"调用机会":"提案路径";
        if(frame.get("recomputed")!=null)label="历史配对";
        if(frame.get("publishedSteps")!=null&&!frame.containsKey("callAttempts"))label="训练步";
        String window=label+" "+frame.get("totalRows")+" 条 · 第 "+frame.get("page")+" / "+frame.get("pageCount")+" 页";
        if(frame.containsKey("callAttempts"))window+=" · 本页回读 "+frame.get("pageReadBack")+" / "+frame.get("pageRows");
        if(frame.containsKey("distinctReceiptTrades"))window+=" · 交易原件 "+
                (frame.get("distinctReceiptTrades")==null?"缺源":frame.get("distinctReceiptTrades"));
        return new Panel(base.page,base.title,base.kind,table,window,
                "原表只读 · "+role+"。页内容摘要 "+frame.get("originalPageSha256")+"。\n"+base.note,
                base.status,base.points,base.edges,base.refs,base.series);
    }

    static Panel onlinePanel(ResearchGraphSpecsR30R1.Spec spec,Map<String,Object> result){
        Panel base=panel(spec,result,"逐期冻结","ONLINE_STRUCTURE",((Number)result.get("throughOrdinal")).longValue(),
            String.valueOf(result.get("snapshot")));
        String window="在线结构误差 · 窗口 "+result.get("window")+" · "+result.get("endpoint")+"\n"
            +"第 "+result.get("page")+" / "+result.get("pageCount")+" 页  已核 "+result.get("verified")+"  缺失或待核 "+result.get("missing");
        return new Panel(base.page,base.title,base.kind,"r24_structure_forecast",window,
                "事前冻结的结构误差，独立于历史回放和正式盈亏。",base.status,base.points,base.edges,base.refs,base.series);
    }

    private static String sourceNote(Map<String,Object> head){
        return head.get("state")+" "+head.get("reason")+"\n依据 "+head.get("authority")
                +" · "+head.get("role")+" · "+head.get("from_ordinal")+"–"+head.get("through_ordinal")
                +" · 修订 "+head.get("source_revision")+" · 更新 "+new java.util.Date(((Number)head.get("observed_at")).longValue());
    }

    private static String producerStatus(SQLiteDatabase db,CancellationSignal cancel) {
        StringBuilder reason=new StringBuilder("当前原因待观察。以下是任务状态。");
        try(Cursor tasks=db.rawQuery("SELECT task_id,status,blocked_reason,cursor,last_progress FROM r26_task "
                +"WHERE task_id IN ('r27-replay-dataset','r27-observatory-r1','r27-evolution') ORDER BY task_id",null,cancel)){
            while(tasks.moveToNext()) reason.append("\n").append(tasks.getString(0)).append(" ").append(tasks.getString(1))
                    .append(" ").append(tasks.isNull(2)?"":tasks.getString(2)).append(" 游标=").append(tasks.getLong(3))
                    .append(" 最近进展=").append(tasks.getLong(4));
        }catch(OperationCanceledException e){throw e;}catch(android.database.sqlite.SQLiteException e){reason.append(" 任务台账读取失败 ").append(e.getMessage());}
        return reason.toString();
    }
    static boolean matchesOriginalFrame(String originalHash, Map<?, ?> cache) {
        if (originalHash == null || !originalHash.matches("[0-9a-f]{64}")) return false;
        // The bounded chart includes the digest of the complete, separately stored machine frame.
        Object displayHash = cache.get("fullMachineFrameSha256");
        Object historicalHash = cache.get("originalMachineFrameSha256");
        if (cache.containsKey("fullMachineFrameSha256") && !originalHash.equals(displayHash)) return false;
        if (cache.containsKey("originalMachineFrameSha256") && !originalHash.equals(historicalHash)) return false;
        return originalHash.equals(displayHash) || originalHash.equals(historicalHash);
    }
    static Panel missing(ResearchGraphSpecsR30R1.Spec s,String status,String reason){return new Panel("research-workbench",s.id+" "+s.title,"STATUS","r30r1_chart_cache/"+s.measure,"",reason+"\n消费者："+s.consumer+"\n验收："+s.verification,status,null,null);}
    static double number(Object x){return x instanceof Number&&Double.isFinite(((Number)x).doubleValue())?((Number)x).doubleValue():Double.NaN;}
    static String siteTextR24(Object value){
        if(!(value instanceof Number))return "位置未记录";
        int p=((Number)value).intValue();
        if(((Number)value).doubleValue()!=p||p<0||p>10)return "位置待核对";
        return p==0?"十位联选":"第 "+p+" 位";
    }
    @SuppressWarnings("unchecked") static Panel panel(ResearchGraphSpecsR30R1.Spec s,Map<String,Object> f,String dataset,String role,long through,String run){
        List<Point> points=new ArrayList<>();List<Edge> edges=new ArrayList<>();
        if("R06".equals(s.id)&&f.containsKey("mean")){
            long n=f.get("evaluatedIssues") instanceof Number?((Number)f.get("evaluatedIssues")).longValue():-1;
            points.add(new Point(String.valueOf(f.get("componentPath")),number(f.get("mean")),number(f.get("lower95")),number(f.get("upper95")),n,f.containsKey("armR24")?String.valueOf(f.get("armR24")):"历史配对贡献 · "+f.get("reason")+" · 提案 "+f.get("proposalId")));
        }else{
            Object raw=f.get("points");if(!(raw instanceof List))return missing(s,"INSUFFICIENT_ANALYSIS_FRAME","缺少points；生产者须输出对象级分析结果");
            if(((List<?>)raw).size()>MAX_POINTS)throw new IllegalArgumentException("RESEARCH_FRAME_REQUIRES_PAGINATION");
            for(Object row:(List<?>)raw){Map<String,Object> p=(Map<String,Object>)row;long n=p.get("n") instanceof Number?((Number)p.get("n")).longValue():-1;
                double[] stack=null;if(p.get("stack") instanceof List){List<?> v=(List<?>)p.get("stack");if(v.size()>12)throw new IllegalArgumentException("RESEARCH_SERIES_LIMIT");stack=new double[v.size()];for(int i=0;i<stack.length;i++)stack[i]=number(v.get(i));}
                String evidence=p.get("details") instanceof String?(String)p.get("details"):"";
                if("R02".equals(s.id)&&p.get("seriesCountsR24") instanceof List){
                    List<?> counts=(List<?>)p.get("seriesCountsR24"),names=(List<?>)f.get("series");
                    long start=((Number)p.get("blockStartR24")).longValue(),end=((Number)p.get("blockEndR24")).longValue();
                    if(stack==null||stack.length!=counts.size()||stack.length!=names.size())
                        throw new IllegalArgumentException("R02_DIMENSION_CHANGED");
                    StringBuilder table=new StringBuilder("\n日历序号 ").append(start).append(" 至 ").append(end);
                    for(int k=0;k<stack.length;k++){
                        table.append('\n').append(k+1).append(" ").append(names.get(k)).append(" · ");
                        Object count=counts.get(k);
                        if(count==null)table.append("没有该窗口记录");
                        else{
                            table.append("支持 ").append(count).append("/").append(end-start+1);
                            if(!Double.isFinite(stack[k]))table.append(end-start+1<64?" · 不足 64 期的尾块":" · 缺少完整观测");
                        }
                    }
                    evidence+=table.toString();
                }
                if("R12".equals(s.id)){
                    String label=String.valueOf(p.get("label"));
                    if(p.containsKey("parentA")&&p.containsKey("parentB")){
                        if(!label.equals(p.get("parentA")+"/"+p.get("parentB")))throw new IllegalArgumentException("R12_PARENTS");
                        evidence+="\n"+siteTextR24(p.get("position"))+" · "+role+" · 数据集 "+dataset+
                                "\n父 A "+p.get("parentA")+"\n父 B "+p.get("parentB")+
                                "\n共同失误 "+p.get("bothMiss")+" · 至少一方失误 "+p.get("eitherMiss")+
                                "\n仅 A 命中 "+p.get("leftOnlyHit")+" · 仅 B 命中 "+p.get("rightOnlyHit")+
                                "\n共同出手时仅 A 救回 "+p.get("rescuedByLeft")+" · 仅 B 救回 "+p.get("rescuedByRight")+
                                "\n原件 "+run;
                    }else evidence+="\n旧记录，缺少可独立核对的双亲字段。";
                }
                Boolean support=null;
                if ("R13".equals(s.id)) {
                    support=p.get("supported") instanceof Boolean?(Boolean)p.get("supported"):null;
                    double loss=number(p.get("binaryBrier"));
                    evidence+="\n事件 "+f.getOrDefault("event","未记录")+" · "+siteTextR24(f.get("position"))
                            +" · "+role+"\n事前出手 "+n+" · 命中 "+(p.get("hitCount")==null?"未记录":p.get("hitCount"))
                            +"\n样本支持 "+(support==null?"未记录":support?"满足":"不足")+" · Brier "+(Double.isFinite(loss)?loss:"未记录");
                }
                Point item=new Point(String.valueOf(p.get("label")),number(p.get("value")),number(p.get("lower")),number(p.get("upper")),n,evidence,number(p.get("open")),number(p.get("expected")),stack,support);
                if("R09".equals(s.id)&&p.containsKey("sitePairsR24"))
                    item=new Point(item,ExpertChoicesR24.read(p));
                points.add(item);
            }
            if(f.get("edges") instanceof List){List<?> rows=(List<?>)f.get("edges");if(rows.size()>MAX_EDGES)throw new IllegalArgumentException("RESEARCH_EDGE_PAGINATION");for(Object row:rows){Map<?,?> e=(Map<?,?>)row;edges.add(new Edge(String.valueOf(e.get("from")),String.valueOf(e.get("to")),String.valueOf(e.get("label"))));}}
        }
        List<String> series=new ArrayList<>();if(f.get("series") instanceof List)for(Object x:(List<?>)f.get("series"))series.add(String.valueOf(x));
        String note="用途："+s.measure+"\n算法消费者："+s.consumer+"\n实效验收："+s.verification+"\n角色="+role+"；run="+run+"；dataset="+dataset+"。研究图不授予REAL资格。";
        boolean any=false;for(Point p:points){any|=Double.isFinite(p.value);if(p.stack!=null)for(double v:p.stack)any|=Double.isFinite(v);}if("GRAPH".equals(s.kind)&&!points.isEmpty())note+="\n图节点存在仅代表来源关系；不代表数值有效或算法改善。";
        if(f.get("modelReplayPerformance")!=null)note+="\n模型前后版本配对："+JsonR27.write(f.get("modelReplayPerformance"));String status=f.get("status") instanceof String?(String)f.get("status"):any?"MEASURED_RESEARCH_ONLY":"INSUFFICIENT";if(!any&&!Boolean.TRUE.equals(f.get("formalReadOnly"))&&!"BLOCKED_DEPENDENCY".equals(status))status="INSUFFICIENT";note+="\n当前产物："+status+(f.get("reason")==null?"":"；"+f.get("reason"))+"\n分析角色不是质量证书；负值和区间跨零如实保留。";if("R09".equals(s.id)&&f.containsKey("proposalsOnPage"))
            note+="\n原始处方共 "+f.get("recordedExpertProposals")+" 份，本页已核对 "+f.get("proposalsOnPage")+
                    " 份，同目标配对 "+points.size()+" 组。未执行和被拒处方可在原件中查看。";
        if("R13".equals(s.id)&&f.get("selectLosses") instanceof Map&&f.get("trainingCalibrationR24") instanceof Map){
            Map<?,?> stats=(Map<?,?>)f.get("selectLosses"),fit=(Map<?,?>)f.get("trainingCalibrationR24");
            note+="\n校准出手 "+f.get("eligiblePredeclaredActs")+" / "+stats.get("opportunities")+
                    " · 弃权 "+f.get("declaredPassCount")+" · 缺失 "+stats.get("missing")+
                    "\nECE "+calibrationTextR24(stats.get("ece"))+" · BSS "+calibrationTextR24(stats.get("bss"))+
                    " · 同期基准损失 "+calibrationTextR24(stats.get("matchedBaselineBrier"))+
                    "\n训练截止 "+fit.get("trainThrough")+" · 域内出手 "+fit.get("pairedActions")+
                    " · 原始损失 "+calibrationTextR24(fit.get("rawBrier"))+
                    " · 冻结校准损失 "+calibrationTextR24(fit.get("calibratedBrier"))+
                    "\n未纳入配对 "+fit.get("outside")+"。开发期验证，正式账本独立。";
        }
        if(f.get("trainingNoteR24") instanceof String)note+="\n"+f.get("trainingNoteR24");
        if("R16".equals(s.id)&&f.get("researchOpportunities") instanceof Map){
            Map<?,?> share=(Map<?,?>)f.get("researchOpportunities");
            note+="\n合格研究机会 "+share.get("eligible")+" · 探索实用 "+share.get("explorationService")+
                    " · 已兑现保留 "+share.get("delivered")+" / "+share.get("reserved")+" · 欠 "+share.get("owed")+
                    "\n实时抢占 "+share.get("preempted")+" · 资源受限 "+share.get("limited")+" · 中断 "+share.get("interrupted")+
                    "。实测 CPU 与子代开发入选分别核算。";
        }
        String kind=s.kind;if(kind.equals("HEATMAP")&&(!(f.get("matrixRows") instanceof List)||!(f.get("matrixColumns") instanceof List)))kind="BAR";
        Panel panel=new Panel("research-workbench",s.id+" "+s.title,kind,"r30r1_research_measure/"+s.measure,com.ethk3.novaonepro.strategyv2.ResearchDenominatorR24.display(f,through),note,status,points,edges,Collections.singletonList(0.0),series);if(f.get("matrixRows") instanceof List&&f.get("matrixColumns") instanceof List){List<String> rows=new ArrayList<>(),cols=new ArrayList<>();for(Object x:(List<?>)f.get("matrixRows"))rows.add(String.valueOf(x));for(Object x:(List<?>)f.get("matrixColumns"))cols.add(String.valueOf(x));return new Panel(panel,rows,cols);}return panel;
    }
}
