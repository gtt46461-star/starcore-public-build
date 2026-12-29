package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** The same result object is exported to JSON/HTML. Missing evidence never becomes a number or PASS. */
public final class MetricEvaluatorR29 {
    private MetricEvaluatorR29() {}
    public static final class Probe {
        public final String status, reason, population;
        public final Number numerator, denominator, value;
        public final long samples;
        public final List<String> evidence;
        public Probe(String status, String reason, String population, Number numerator, Number denominator, Number value, long samples, List<String> evidence) {
            if (samples < 0) throw new IllegalArgumentException("R29_NEGATIVE_SAMPLE_COUNT");
            if ("PASS".equals(status) && (value == null || samples == 0 || evidence == null || evidence.isEmpty())) throw new IllegalArgumentException("R29_PASS_WITHOUT_EVIDENCE");
            this.status=status; this.reason=reason; this.population=population; this.numerator=numerator; this.denominator=denominator; this.value=value; this.samples=samples; this.evidence=evidence;
        }
    }
    @SuppressWarnings("unchecked")
    public static List<Map<String,Object>> evaluate(Map<String,Probe> probes, Map<String,Object> snapshot) {
        List<Map<String,Object>> out=new ArrayList<>();
        for(Object obj:(List<Object>)JsonR27.parse(MetricDefinitionsR29.JSON)) {
            Map<String,Object> def=(Map<String,Object>)obj; String id=(String)def.get("id"); Probe p=probes.get(id);
            Map<String,Object> r=new LinkedHashMap<>(def);
            r.put("metricId", id); r.put("definitionVersion", "R29.1"); r.put("sourceSnapshot", snapshot);
            // R30-B00-05: a missing source (no probe) or a probe without samples/value is INSUFFICIENT with a null value;
            // it never becomes 0 or PASS. FAIL is negative evidence and stays FAIL.
            boolean insufficient = p == null || ((p.samples == 0 || p.value == null) && !"FAIL".equals(p.status));
            r.put("status",p==null&&id.equals("Q02") ? "NOT_DEPLOYED" : insufficient ? "INSUFFICIENT" : p.status);
            if (p != null && insufficient && !p.status.equals("INSUFFICIENT")) r.put("probeStatus", p.status);
            r.put("population",p==null?null:p.population); r.put("numerator",p==null?null:p.numerator); r.put("denominator",p==null?null:p.denominator);
            r.put("value",p==null||insufficient?null:p.value); r.put("sampleCount",p==null?null:p.samples);
            r.put("missingReason",p==null?"No source-bound execution receipt for "+def.get("source"):p.reason);
            r.put("evidenceRefs",p==null||p.evidence==null?new ArrayList<>():p.evidence);
            r.put("timeRange",snapshot.get("timeRange")); r.put("uncertainty",null);
            r.put("nextTrigger",p==null?"Collect the specified runtime/device/quality source; do not infer completion from compilation":"Re-evaluate on the next committed snapshot");
            List<String> repair=new ArrayList<>();
            for(int i=1;i<=52;i++) if (cardMetrics(i).contains("|"+id+"|")) repair.add(String.format(java.util.Locale.ROOT,"R29-%03d",i));
            r.put("repairCardIds",repair); out.add(r);
        }
        return out;
    }
    private static String cardMetrics(int card) { return MetricCardMapR29.VALUES[card-1]; }

    /** One detached fact object per current metric; historical evaluate() is deliberately unchanged. */
    public static List<Map<String,Object>> evaluateR30(ReportR27.R30Input in) {
        List<Map<String,Object>> out=new ArrayList<>();
        for(Map<String,Object> definition:MetricDefinitionsR29.currentR30()) {
            String id=(String)definition.get("id");Map<String,Object> r=new LinkedHashMap<>(definition);
            r.put("status",in.errors.isEmpty()?"INSUFFICIENT":"UNKNOWN_CAPTURE_FAILED");r.put("value",null);
            r.put("numerator",null);r.put("denominator",null);r.put("sampleCount",null);
            r.put("population","SOURCE_NOT_YET_MEASURED");r.put("role","ENGINEERING".equals(definition.get("kind"))?"ENGINEERING":"FUTURE");
            r.put("sourceSnapshot",in.watermark);r.put("timeRange",in.watermark.get("factsReadAt"));
            r.put("uncertainty",null);r.put("gateAuthority",CertificateGateR27.GATE_VERSION);
            r.put("missingReason","缺少同版本、同角色的测量原件："+definition.get("measurementSource"));
            r.put("nextTrigger","采集 "+definition.get("measurementSource")+"；按 "+definition.get("repairCardIds")+" 验证，禁止用编译通过代替");
            r.put("evidenceRefs",java.util.Collections.singletonList(definition.get("measurementSource")));
            if(in.errors.isEmpty())currentMeasurement(in,id,r);
            out.add(ReportR27.freezeMap(r));
        }
        return java.util.Collections.unmodifiableList(out);
    }
    /** Production adapter retains the original measured values, denominators and
     * uncertainty, and evaluates the versioned R31 contract from this same snapshot. */
    public static List<Map<String,Object>> evaluateCurrentR31(ReportR27.R30Input in) {
        Map<String,Map<String,Object>> definitions=new LinkedHashMap<>();
        for(Map<String,Object> d:MetricDefinitionsR29.r31Definitions())definitions.put(String.valueOf(d.get("id")),d);
        List<Map<String,Object>> out=new ArrayList<>();
        for(Map<String,Object> prior:evaluateR30(in)) {
            Map<String,Object> row=new LinkedHashMap<>(prior);String id=String.valueOf(row.get("metricId"));
            Map<String,Object> definition=definitions.get(id);if(definition==null)throw new IllegalStateException("R31_METRIC_DEFINITION_MISSING:"+id);
            Number sample=number(row.get("sampleCount")),value=number(row.get("value"));
            String status=String.valueOf(row.get("status"));
            MeasurementR31 receipt=null;
            if(sample!=null && value!=null && in.errors.isEmpty()) {
                String hash=StatsR27.sha256(JsonR27.write(in.watermark)+"|"+JsonR27.write(prior));
                // A generic FUTURE label is not a registered natural-quality receipt.
                String role="ENGINEERING".equals(definition.get("kind"))?"ENGINEERING_RUNTIME":String.valueOf(row.get("role"));
                receipt=new MeasurementR31(hash,role,sample.longValue(),value.doubleValue(),!status.equals("FAIL")&&!status.startsWith("DATA_CONFLICT"));
            }
            Map<String,Object> evaluated=evaluateR31(definition,receipt);
            if("PASS".equals(evaluated.get("status"))&&!"PASS".equals(status))evaluated.put("status","MEASURED_REQUIRES_VALIDATION");
            row.put("definitionVersion",MetricDefinitionsR29.R31_VERSION);row.put("r31Definition",definition);row.put("r31Evaluation",evaluated);
            Map<String,Object> scope=new LinkedHashMap<>();
            Map<String,Object> manifest=map(in.watermark.get("sourceManifest"));
            Map<String,Object> installation=map(manifest.get("verifiedInstallationR341"));
            scope.putAll(map(manifest.get("r341SqlObservationScope")));
            scope.put("installation",installation);scope.put("snapshotHash",manifest.get("snapshotSha256"));
            scope.put("runtimeObservedAt",manifest.get("runtimeObservedAt"));scope.put("processEpoch",manifest.get("runtimeProcessEpochR341"));scope.put("snapshotAt",in.watermark.get("capturedAt"));
            scope.put("role",row.get("role"));scope.put("population",row.get("population"));scope.put("latestIssue",in.watermark.get("latestIssue"));
            scope.put("windowDefinition",row.get("population"));
            scope.put("sampleCount",row.get("sampleCount"));
            scope.put("denominator",row.get("denominator"));
            scope.put("requiredEvidence",definition.get("requiredEvidence"));
            scope.put("scopeId",installation.isEmpty()?null:StatsR27.sha256(JsonR27.write(scope)));
            row.put("observationScopeR341",scope);
            row.put("sourceReceiptSha256",receipt==null?null:receipt.receiptHash);
            row.put("sourceReceiptKind",receipt==null?"ORIGINAL_EVIDENCE_UNAVAILABLE":"SNAPSHOT_PROJECTION_ONLY");
            out.add(ReportR27.freezeMap(row));
        }
        if(out.size()!=44)throw new IllegalStateException("R31_METRIC_COUNT:"+out.size());
        return java.util.Collections.unmodifiableList(out);
    }
    static void crossSourceMeasurementR31(ReportR27.R30Input in,Map<String,Object> result) {
        List<SourceValueR31> sources=new ArrayList<>();List<Object> invalid=new ArrayList<>();
        for(Object raw:rows(in,"crossSourceObservations")) {
            Map<String,Object> row=map(raw);if(row.get("value")==null)continue;
            boolean complete=true;for(String field:new String[]{"source","owner","role","scope","watermark"}){Object text=row.get(field);complete&=text instanceof String&&!((String)text).trim().isEmpty()&&!"null".equals(text);}
            Number at=number(row.get("capturedAt"));complete&=at!=null&&at.longValue()>0;
            if(!complete){Map<String,Object> warning=new LinkedHashMap<>();warning.put("source",row.get("source"));warning.put("state","UNKNOWN_INVALID_SOURCE_IDENTITY_OR_CAPTURE_TIME");invalid.add(warning);continue;}
            sources.add(new SourceValueR31(String.valueOf(row.get("source")),String.valueOf(row.get("owner")),String.valueOf(row.get("role")),String.valueOf(row.get("scope")),at==null?0:at.longValue(),String.valueOf(row.get("watermark")),String.valueOf(row.get("value"))));
        }
        Map<String,Object> comparison=crossSourceR31(sources);String status=String.valueOf(comparison.get("status"));
        int conflicts=((List<?>)comparison.get("conflicts")).size();
        long comparable=0;Map<String,java.util.Set<String>> groups=new LinkedHashMap<>();
        for(SourceValueR31 v:sources)groups.computeIfAbsent(v.role+"|"+v.scope+"@"+v.watermark,k->new java.util.HashSet<>()).add(v.source);
        for(java.util.Set<String> group:groups.values())if(group.size()>1)comparable++;
        observed(result,comparable==0?null:conflicts,comparable==0?null:conflicts,comparable,comparable,
                "SAME_ROLE_SCOPE_WATERMARK_INDEPENDENT_SOURCES",conflicts>0?"DATA_CONFLICT":comparable==0?"UNKNOWN_SOURCE_MISSING":"RECORDED_UNVALIDATED",
                comparable==0?"没有同角色、同水位的独立源对照；不能用同一对象重复渲染填0":"已比较实际持久缓存与权威事实；不同scope/水位另列，不推断结算停止");
        comparison.put("invalidSources",invalid);result.put("observations",comparison);result.put("crossSourceState",status);
    }
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object x){return x instanceof Map?(Map<String,Object>)x:java.util.Collections.emptyMap();}
    static Number number(Object x){return x instanceof Number&&Double.isFinite(((Number)x).doubleValue())?(Number)x:null;}
    static long count(Object x){Number n=number(x);return n==null?-1:n.longValue();}
    static List<?> rows(ReportR27.R30Input in,String key){Object x=in.data.get(key);return x instanceof List?(List<?>)x:java.util.Collections.emptyList();}
    static void formalFrequencyR24(Map<String,Object> formal,Map<String,Object> r){
        r.put("role","FORMAL_DEPLOYMENT_ONLY");
        r.put("qualityDecision","INSUFFICIENT");
        if(com.ethk3.novaonepro.ExposureReportR24.VERSION.equals(formal.get("version"))){
            r.put("evidenceSha256",formal.get("evidenceSha256"));
            r.put("originalsSha256",formal.get("originalsSha256"));
            r.put("snapshotVersion",formal.get("version"));
            if(!com.ethk3.novaonepro.ExposureReportR24.consistent(formal)){
                String state=String.valueOf(formal.get("state"));
                r.put("status","NOT_DEPLOYED".equals(state)?state:"DATA_CONFLICT".equals(state)||
                        "MEASURED".equals(state)?"DATA_CONFLICT":"INSUFFICIENT");
                r.put("missingReason","正式部署期历未通过核验 "+state+" "+formal.get("missingReason"));
                return;
            }
            long n=((Number)formal.get("periods")).longValue();
            boolean natural=Boolean.TRUE.equals(formal.get("naturalVerified"));
            // R35 keeps the original active-only receipt, but a pause, outage or
            // unobserved target must never increase deployment-wide frequency.
            if(formal.containsKey("formalRiskR35")){
                var risk=map(formal.get("formalRiskR35"));
                long all=((Number)formal.get("allDue")).longValue();
                boolean floor=Boolean.TRUE.equals(risk.get("calendarFloorMet"));
                boolean supported=natural&&n>=250;
                if(natural)r.put("role","NATURAL_FUTURE");
                observed(r,risk.get("calendarCoverage"),formal.get("uniqueFrozen"),all,all,
                        "R35_ALL_DUE_SINCE_FIRST_DEPLOYMENT",!supported?"DESCRIPTIVE_ONLY":floor?"OBSERVED":"FAIL",
                        "首次部署后所有到期目标均计入分母，含停用和缺失。另列启用段覆盖率。最低观察线 15%，目标 30%。");
                r.put("qualityDecision",!supported?"INSUFFICIENT":floor?"PASS":"FAIL");
                r.put("targetMet",risk.get("calendarTargetMet"));r.put("observationFloorMet",floor);
                r.put("paused",formal.get("paused"));r.put("activePeriods",n);
                r.put("activeCoverage",formal.get("coverage"));r.put("activeDecision",formal.get("qualityDecision"));
                for(String key:new String[]{"pending","hitRateWorst","hitRateBest","longestSettledMisses",
                        "longestIfPendingHit","longestIfPendingMiss","descriptiveTiersPercent"})
                    r.put(key,risk.get(key));
                return;
            }
            boolean floor=Boolean.TRUE.equals(formal.get("observationFloorMet"));
            if(natural)r.put("role","NATURAL_FUTURE");
            observed(r,formal.get("coverage"),formal.get("uniqueFrozen"),n,n,String.valueOf(formal.get("population")),
                    !natural||n<250?"DESCRIPTIVE_ONLY":floor?"OBSERVED":"FAIL",
                    "分母为正式部署段全部到期目标，停用区间另列。待结不计入命中率，最低观察线 15%，目标 30%。");
            r.put("qualityDecision",natural?formal.get("qualityDecision"):"INSUFFICIENT");
            r.put("targetMet",formal.get("targetMet"));
            return;
        }
        if(!com.ethk3.novaonepro.FormalCalendarR24.consistent(formal)){
            boolean none="NOT_DEPLOYED".equals(formal.get("state"));
            r.put("status",none?"NOT_DEPLOYED":"MEASURED".equals(formal.get("state"))?"DATA_CONFLICT":"INSUFFICIENT");
            r.put("missingReason",none?"尚无正式部署起点，覆盖率无样本":"正式窗口原件不足或冲突，不能缩短分母："+formal.get("state"));
            return;
        }
        boolean floor=Boolean.TRUE.equals(formal.get("observationFloorMet"));
        observed(r,formal.get("coverage"),formal.get("uniqueFrozen"),formal.get("periods"),
                ((Number)formal.get("periods")).longValue(),String.valueOf(formal.get("population")),
                floor?"OBSERVED":"FAIL","正式冻结按应到期去重，最低观察线 15%，目标 30%。不得按频率强制出手");
        r.put("qualityDecision",formal.get("qualityDecision"));
        r.put("targetMet",formal.get("targetMet"));
    }
    static void observed(Map<String,Object> r,Object value,Object numerator,Object denominator,long samples,String population,String status,String reason){
        r.put("value",value);r.put("numerator",numerator);r.put("denominator",denominator);r.put("sampleCount",samples<0?null:samples);r.put("population",population);r.put("status",status);r.put("missingReason",reason);
    }
    static void source(ReportR27.R30Input in,Map<String,Object> r,String... keys){Map<String,Object> sources=new LinkedHashMap<>();for(String key:keys){Object value=in.data.containsKey(key)?in.data.get(key):in.facts.get(key);sources.put(key,"objectIndex".equals(key)&&value instanceof Map?ReportEvidenceProjectionR33.reference("/objectIndex",value):value);}r.put("observations",sources);}
    static String zeroState(Number value){return value==null?"INSUFFICIENT":value.doubleValue()>0?"FAIL":"RECORDED_UNVALIDATED";}
    static void currentMeasurement(ReportR27.R30Input in,String id,Map<String,Object> r){
        switch(id){
            case "M01": case "M02": {
                Object cached=in.data.get("baselineIdentity");
                Map<String,Object> baseline=cached==null?null:map(cached);
                if("M01".equals(id)&&in.watermark.containsKey("sourceManifest")){
                    Map<String,Object> manifest=map(in.watermark.get("sourceManifest"));
                    Map<String,Object> identity=map(manifest.get("verifiedInstallationR341"));
                    String status=BaselineIdentityR29.compareCapture(manifest,identity,baseline);
                    boolean bound="PARTIAL".equals(status);
                    observed(r,null,null,null,bound?1:0,"INSTALLED_PACKAGE",status,
                            bound?"已核对本次导出的安装包、源码及证书，发布回执仍需单独验证。":
                            "FAIL".equals(status)?"安装记录、导出原件或构建身份冲突，保留原件供逐项核对。":
                                    "本次导出缺少完整的安装实测，旧缓存不能代替。");
                    source(in,r,"baselineIdentity","legacyPreservation");
                    break;
                }
                Map<String,Object> ledger=map(in.data.get("legacyPreservation"));
                if("M02".equals(id)&&in.watermark.containsKey("sourceManifest")){
                    Map<String,Object> manifest=map(in.watermark.get("sourceManifest"));
                    String binding=LegacyContinuityR27.InstalledPair.compareReport(in.data.get("runtimeCaches"),
                            baseline,ledger,manifest,map(manifest.get("verifiedInstallationR341")));
                    if(!"PARTIAL".equals(binding)){
                        observed(r,null,null,null,0,"LEGACY_REQUIREMENTS_1832_AND_FILE_CARDS_299",binding,
                                "FAIL".equals(binding)?"旧要求清单与同次采集的安装记录或导出身份不符。":
                                        "缺少同次采集的安装记录、保全原件或快照证明，无法计算本次覆盖率。");
                        source(in,r,"baselineIdentity","legacyPreservation");
                        break;
                    }
                }
                Map<String,Probe> p=ReportR29.snapshotProbes(baseline,ledger.isEmpty()?null:ledger);
                Probe x=p.get(id);if(x!=null)observed(r,x.value,x.numerator,x.denominator,x.samples,x.population,x.status,x.reason);
                source(in,r,"baselineIdentity","legacyPreservation");break;
            }
            case "M03":case "M04":case "M05":timeline(in,id,r);break;
            case "M06": {
                Number n=number(in.facts.get("duplicateRealIssues"));observed(r,n,n,in.facts.get("realRows"),count(in.facts.get("realRows")),"ORIGINAL_REAL_LEDGER_ONLY",zeroState(n),n==null?"原REAL账不可读；不能用影子行替代":"仅原REAL逐期唯一性；正式结算唯一键仍需原结算账联合回执");break;
            }
            case "M07":writer(in,r);break;
            case "M10":source(in,r,"outbox","qualificationReceipts","qualificationConflicts");break;
            case "M11":case "M12": {
                Map<String,Object> live=map(in.data.get("taskLiveness")),summary=map(live.get("summary"));source(in,r,"taskLiveness","tasks");
                Number n=number(summary.get(id.equals("M12")?"m12":"oldestBacklogIssues"));
                if(n!=null)observed(r,n,null,summary.get("tasks"),count(summary.get("tasks")),"READY_CALENDAR_ISSUE_TASKS",n.doubleValue()>(id.equals("M12")?0:5)?"FAIL":"RECORDED_UNVALIDATED","有类型的任务窗口；等待新数据、依赖、工作项单位分列，未运行场景另验");break;
            }
            case "M15":source(in,r,"draws","storage","retentionRun","retentionArchives");break;
            case "M17":source(in,r,"objectIndex");break;
            case "M18":source(in,r,"pit","pitViolations");r.put("missingReason","PIT拒绝记录不等于泄漏；需当前/未来标签扰动原件，注入与产品来源分列");break;
            case "M19":source(in,r,"confirmation","confirmationReservations");break;
            case "M20":source(in,r,"checkpoints","abi","neuralTraining");break;
            case "M21":source(in,r,"birthRejects","policyObjects");break;
            case "M22": {
                Number n=number(in.facts.get("behaviorDuplicates"));if(n!=null)observed(r,n,n,n,n.longValue(),"PERSISTED_BEHAVIOR_DUPLICATE_LEDGER","RECORDED_UNVALIDATED","原账全量计数；结构/参数去重及生成链一致性需分别复算");break;
            }
            case "M23": {
                List<?> all=rows(in,"capabilities");long executable=0;for(Object x:all)if(Boolean.TRUE.equals(map(x).get("executable")))executable++;
                if(!all.isEmpty())observed(r,executable,executable,all.size(),all.size(),"STATIC_DECLARED_HANDLERS_NOT_RUNTIME_EFFECT",executable==all.size()?"RECORDED_UNVALIDATED":"BLOCKED","可调用绑定与输入可用、真实产出、被消费、有效性分别记录，禁止由此推出质量");source(in,r,"capabilities");break;
            }
            case "M24":{source(in,r,"modelCalls","checkpoints","modelSurfaceRows","modelConsumption");Map<String,Object> census=map(in.data.get("modelConsumption"));Number ratio=number(census.get("matchingRatio"));r.put("observations",census);if("FAIL".equals(census.get("status")))observed(r,ratio,census.get("applicableMatchedCalls"),census.get("expectedCallsFromActualAstPositions"),count(census.get("expectedCallsFromActualAstPositions")),"RETAINED_FROZEN_MODEL_POSITIONS_FROM_ACTUAL_AST","FAIL","原策略需要的位置与同一次冻结的model/source/probability回执不匹配");else if(ratio!=null)observed(r,ratio,census.get("applicableMatchedCalls"),census.get("expectedCallsFromActualAstPositions"),count(census.get("expectedCallsFromActualAstPositions")),"RETAINED_FROZEN_MODEL_POSITIONS_FROM_ACTUAL_AST","RECORDED_UNVALIDATED","同一只读事务内的完整结构匹配；原件重算、设备效果与自然质量另验");else if("BLOCKED".equals(census.get("status"))){r.put("status","BLOCKED");r.put("missingReason","没有适用冻结消费，保留缺面/来源阻断；0/0不显示100%");}break;}
            case "M25":source(in,r,"objectIndex","matrices","nativeMatrixRows","su2MatrixRows");break;
            case "M26":source(in,r,"calibration");break;
            case "M27": {
                Number n=number(in.facts.get("openQualificationConflicts"));source(in,r,"qualificationConflicts","qualification");
                if(n!=null)observed(r,n,n,in.facts.get("qualificationReceipts"),count(in.facts.get("qualificationReceipts")),"CURRENT_QUALIFICATION_CONFLICT_LEDGER",zeroState(n),"未解决冲突数；全局序号、预算不重置与连续游标需联合原件");break;
            }
            case "M28":case "M30":
                source(in,r,"decisions","unsafeDecisionMismatches","strictDecisionMismatches","decisionProtocolsR24",
                        "decisionReadFailedR24","decisionWriteUnconfirmedR24");
                r.put("retainedProtocolAndDirection",DecisionGapR24.unpack(in.facts.get("decisionProtocolsR24")));
                r.put("originalMorePermissive",in.facts.get("unsafeDecisionMismatches"));
                r.put("originalStricter",in.facts.get("strictDecisionMismatches"));
                r.put("explanationReadErrors",in.facts.get("decisionReadFailedR24"));
                r.put("unconfirmedExplanationWrites",in.facts.get("decisionWriteUnconfirmedR24"));
                r.put("counterScope","协议与方向为保留的解释原件，方向总数含既有归档。错误计数从本版安装起，仅计已保存的故障记录");
                if(count(in.facts.get("unsafeDecisionMismatches"))>0)observed(r,in.facts.get("unsafeDecisionMismatches"),null,null,count(in.facts.get("decisionRecords")),"ORIGINAL_REAL_AUTHORITY_COMPARISON","FAIL","原授权比逐项解释更宽；保持唯一原授权，必须逐期修复和复测");break;
            case "M29":source(in,r,"confirmation");break;
            case "M31": {
                Map<String,Object> d=DiagnosisRulesR30.evaluate(in.facts,in.data,in.watermark,in.errors);source(in,r,"upgradeSnapshots","upgradeState");
                Number a=number(d.get("actionableRules")),n=number(d.get("expectedRules"));if(a!=null&&n!=null&&n.longValue()>0)observed(r,a.doubleValue()/n.doubleValue(),a,n,n.longValue(),"DIAGNOSTIC_RULE_ACTION_COVERAGE","RECORDED_UNVALIDATED","行动字段覆盖，不能代替诊断结论正确性及修复验收");break;
            }
            case "M32":crossSourceMeasurementR31(in,r);break;
            case "M35":source(in,r,"revocations","revocationEvents");break;
            case "Q08":Q08ReportProjectionR325.apply(in,r);break;
            case "M36":source(in,r,"syntheticControl","factoryCapabilityExperiment");r.put("role","SYNTHETIC");r.put("missingReason","原合成对照与完整创造工厂实验的多轮功效区间分别验收；缺失或未完成不算通过，合成不计入自然质量");break;
            case "Q01": {
                Number hits=number(in.facts.get("futureHits")),acts=number(in.facts.get("futureActs"));source(in,r,"qualification");
                if(hits!=null&&acts!=null&&acts.longValue()>0)observed(r,hits.doubleValue()/acts.doubleValue(),hits,acts,acts.longValue(),"ACTIVE_EXPERIMENT_FUTURE_ACT_ROWS_NOT_INDEPENDENT_ISSUES","DESCRIPTIVE_ONLY","多策略重叠期不能合并为独立样本或证明自然质量；按每个预登记策略原件验证Q01");break;
            }
            case "Q02": {
                var formal=map(in.data.get(com.ethk3.novaonepro.FormalCalendarR24.KEY));
                if(formal.isEmpty()){
                    source(in,r,"realRows","activeCertificates");
                    if(count(in.facts.get("realRows"))==0&&count(in.facts.get("activeCertificates"))==0){
                        r.put("status","NOT_DEPLOYED");r.put("missingReason","没有正式部署及可复核日历，未来影子频率另列");
                    }
                }else{
                    source(in,r,com.ethk3.novaonepro.FormalCalendarR24.KEY);
                    formalFrequencyR24(formal,r);
                }
                break;
            }
            case "Q03":source(in,r,"qualification","certificates");break;
            case "Q04":source(in,r,"qualification");r.put("missingReason","需事前固定块规则及逐策略同角色日历块；不从本次展示子集事后挑好窗口");break;
            case "Q05":source(in,r,"calibration");break;
            case "Q06":source(in,r,"evolution","confirmation","ablation");break;
            case "Q07": {
                Number n=number(in.facts.get("activeCertificates"));if(n!=null)observed(r,n,n,in.facts.get("qualifiedExperiments"),count(in.facts.get("qualifiedExperiments")),"CURRENT_R27_GATE_V1_ACTIVE_CERTIFICATES","RECORDED_UNVALIDATED",n.longValue()==0?"当前有效证书为0；不隐去负结果、不补配额，Q01/03/04/05逐资产独立验收":"当前原门禁证书计数；Q01/03/04/05逐资产质量还需独立原件");source(in,r,"certificates");break;
            }
            default:break; // Device, migration and export receipts are unavailable in the database read view.
        }
        if(in.data.containsKey(QualityPortfolioR24.KEY)&&("Q07".equals(id)||java.util.Arrays.asList(QualityPortfolioR24.CHECKS).contains(id)))
            QualityPortfolioR24.project(in,id,r);
    }
    private static Map<String,Object> writerWindowR344(ReportR27.R30Input in) {
        Map<String,Object> result=new LinkedHashMap<>();
        Map<String,Object> anchor=map(in.data.get("writerScopeR344"));
        result.put("scope","CAPTURED_CRITICAL_WINDOWS_WITH_MATCHING_MAIN_WRITER_PIN");
        if (!"OBSERVED_AS_OF_SNAPSHOT_INTERVAL".equals(anchor.get("observationState"))
                || count(anchor.get("snapshotPinEarliestMonoMs"))<=0) {
            result.put("status","UNKNOWN_SNAPSHOT_CLOCK_ANCHOR");
            return result;
        }
        long[] hold=new long[WriterHoldLedgerR30.BOUNDS.length],wait=new long[hold.length];
        long samples=0,uncounted=0;
        for (Object raw:rows(in,"writerWindows")) {
            Map<String,Object> row=map(raw);
            if (count(row.get("critical"))!=1) continue;
            try {
                Map<String,Object> hist=map(JsonR27.parse((String)row.get("histogram_json")));
                Map<String,Object> scope=map(hist.get("scopeR344"));
                boolean matches=true;
                for(String field:WriterHoldLedgerR30.SCOPE_FIELDS)
                    matches &= scope.get(field) instanceof String && scope.get(field).equals(anchor.get(field));
                long start=count(hist.get("firstObservationMono")),end=count(hist.get("lastObservationMono"));
                long n=count(row.get("count"));
                if (!matches || n<=0 || start<=0 || end<start || end>count(anchor.get("snapshotPinEarliestMonoMs"))
                        || !(row.get("process_session") instanceof String)
                        || !row.get("process_session").equals(hist.get("processSession"))) { uncounted++; continue; }
                List<?> bounds=(List<?>)hist.get("upperInclusiveMs");
                List<?> h=(List<?>)hist.get("holdCounts"),w=(List<?>)hist.get("waitCounts");
                if (h.size()!=hold.length || w.size()!=wait.length || bounds.size()!=hold.length) {uncounted++;continue;}
                long sh=0,sw=0;
                for(int i=0;i<hold.length;i++) {
                    if (i==hold.length-1 ? bounds.get(i)!=null : count(bounds.get(i))!=WriterHoldLedgerR30.BOUNDS[i])
                        throw new IllegalArgumentException("WRITER_BOUNDS");
                    long x=count(h.get(i)),y=count(w.get(i));
                    if(x<0||y<0)throw new IllegalArgumentException("WRITER_BUCKET");
                    sh=Math.addExact(sh,x);sw=Math.addExact(sw,y);
                }
                if(sh!=n||sw!=n){uncounted++;continue;}
                long next=Math.addExact(samples,n);
                for(int i=0;i<hold.length;i++){ hold[i]+=count(h.get(i)); wait[i]+=count(w.get(i)); }
                samples=next;
            } catch(RuntimeException invalid){uncounted++;}
        }
        result.put("excludedOrUnverifiedWindows",uncounted);
        result.put("holdObservations",samples);
        result.put("waitObservations",samples);
        result.put("status",samples>0?"MEASURED_MATCHING_CLOSED_WINDOWS":"UNKNOWN_NO_MATCHING_OBSERVATIONS");
        if(samples>0){
            result.put("holdP95IntervalMs",bucketP95(hold,samples));
            result.put("waitP95IntervalMs",bucketP95(wait,samples));
        }
        return result;
    }

    private static Map<String,Object> bucketP95(long[] counts,long total) {
        long target=total-total/20,seen=0;
        for(int i=0;i<counts.length;i++) {
            seen+=counts[i];
            if(seen>=target){
                Map<String,Object> interval=new LinkedHashMap<>();
                interval.put("lowerExclusive",i==0?-1L:WriterHoldLedgerR30.BOUNDS[i-1]);
                interval.put("upperInclusive",i==counts.length-1?null:WriterHoldLedgerR30.BOUNDS[i]);
                return interval;
            }
        }
        throw new IllegalStateException("WRITER_HISTOGRAM_SUM");
    }

    static void writer(ReportR27.R30Input in,Map<String,Object> r){
        double max=Double.NEGATIVE_INFINITY;long n=0,failures=0;boolean knownFailures=true,openUpper=false;List<Object> windows=new ArrayList<>();
        for(Object x:rows(in,"writerWindows")){Map<String,Object> row=map(x);if(count(row.get("critical"))!=1)continue;windows.add(row);Number wait=number(row.get("wait_p95"));if(wait!=null){if(wait.longValue()==Long.MAX_VALUE)openUpper=true;else max=Math.max(max,wait.doubleValue());}Object raw=row.get("histogram_json");if(raw instanceof String)try{Map<String,Object> hist=map(JsonR27.parse((String)raw));Object buckets=hist.get("waitCounts");if(buckets instanceof List){long total=0,before=0;List<?> b=(List<?>)buckets;for(int i=0;i<b.size();i++){long v=count(b.get(i));if(v>=0){total+=v;if(i<b.size()-1)before+=v;}}if(total>0&&Math.ceil(total*0.95)>before)openUpper=true;}}catch(RuntimeException unreadable){r.put("histogramReadStatus","UNKNOWN_MALFORMED_STORED_HISTOGRAM");}long c=count(row.get("count"));if(c>=0)n+=c;long f=count(row.get("failures"));if(f<0)knownFailures=false;else failures+=f;}
        r.put("matchingWriterWindowR344",writerWindowR344(in));
        r.put("observations",windows);r.put("windowDefinition","保留的关键写窗口，含历史进程。当前快照的持锁和排队分布见 matchingWriterWindowR344");
        r.put("retainedWindowCountR344",windows.size());
        if(Double.isFinite(max)&&n>0)observed(r,max,knownFailures?failures:null,n,n,"CRITICAL_WRITER_WAIT_MS",max>200||knownFailures&&failures>0?"FAIL":"RECORDED_UNVALIDATED",knownFailures?"窗口最大wait_p95及真实失败数；完整24h/SLO覆盖另验":"旧窗口缺failures，不能把缺失写成0，不能宣称24h失败0");
        if(openUpper){observed(r,null,knownFailures?failures:null,n,n,"CRITICAL_WRITER_WAIT_MS","FAIL","P95落在>30000ms开口桶；保持真实失败，以区间表达，不显示Long.MAX_VALUE为实测耗时");r.put("lowerExclusiveMs",30000L);r.put("upperInclusiveMs",null);}
    }
    static void timeline(ReportR27.R30Input in,String id,Map<String,Object> r){
        if (id.equals("M05")) {
            predictionOpportunityTiming(in, r);
            return;
        }
        List<IssueTimelineR30.Row> live=new ArrayList<>();long untyped=0;
        java.util.Set<String> instances=new java.util.HashSet<>();long duplicates=0,eventConflicts=0;
        for(Object x:rows(in,"timeline")){Map<String,Object> row=map(x);if(!"LIVE".equals(row.get("event_role"))){untyped++;continue;}
            if(row.get("event_kind")!=null&&!java.util.Objects.equals(row.get("event_kind"),id.equals("M04")?"DRAW":"PREDICTION"))continue;
            if("EVENT_IDENTITY_CONFLICT".equals(row.get("outcome"))){eventConflicts++;continue;}
            if(row.get("event_id") instanceof String&&!instances.add((String)row.get("event_id"))){duplicates++;continue;}
            IssueTimelineR30.Row value=new IssueTimelineR30.Row(String.valueOf(row.get("issue")));
            for(IssueTimelineR30.Stage stage:IssueTimelineR30.Stage.values()){String k=stage.name().toLowerCase(java.util.Locale.ROOT);Number wall=number(row.get("wall_"+k)),mono=number(row.get("mono_"+k));Object boot=row.get("boot_"+k);value.set(stage,wall==null?null:wall.longValue(),mono==null?null:mono.longValue(),boot instanceof String?(String)boot:null);}live.add(value);
        }
        Map<String,Object> summary=IssueTimelineR30.summarize(live);r.put("observations",summary);r.put("legacyOrNonLiveRowsExcluded",untyped);r.put("duplicateEventInstancesExcluded",duplicates);r.put("windowDefinition","captured LIVE event instances started within the declared window; same-boot monotonic duration ends after actual COMMIT return; missing durable observations and full calendar denominator separate");
        Map<String,Object> a=map(summary.get(id.equals("M03")?"request_to_frozen":"observe_to_settled"));Number v=number(a.get("p95"));if(v!=null){Number other=id.equals("M03")?number(map(summary.get("settled_to_frozen")).get("p95")):v;double max=other==null?v.doubleValue():Math.max(v.doubleValue(),other.doubleValue());observed(r,max,null,a.get("n"),count(a.get("n")),"SAME_BOOT_LIVE_EVENT_INSTANCES",max>(id.equals("M03")?5000:1000)?"FAIL":"RECORDED_UNVALIDATED","原分段P95；缺阶段与跨重启数量分别保留，不以墙钟替代单调钟");}
        r.put("eventIdentityConflicts",eventConflicts);if(eventConflicts>0&&!"FAIL".equals(r.get("status"))){r.put("status","DATA_CONFLICT");r.put("missingReason","事件身份冲突已隔离；不借其他实例填补阶段，保持真实冲突等待核对");}
    }

    static void predictionOpportunityTiming(ReportR27.R30Input in, Map<String,Object> result) {
        Map<String,Map<String,Object>> events = new TreeMap<>();
        Map<String,Set<List<Object>>> versions = new java.util.HashMap<>();
        Map<String,List<Map<String,Object>>> targets = new TreeMap<>();
        Set<String> conflictedEvents = new TreeSet<>();
        Set<String> conflictedTargets = new TreeSet<>();
        int duplicates = 0, excluded = 0, missingIdentity = 0;
        for (Object raw : rows(in, "timeline")) {
            Map<String,Object> row = map(raw);
            String source = optionalText(row.get("sourceTable"));
            if (!"LIVE".equals(row.get("event_role")) || !"PREDICTION".equals(row.get("event_kind"))
                    || source != null && !IssueTimelineR30.EVENT_TABLE.equals(source)) {
                excluded++;
                continue;
            }
            String id = optionalText(row.get("event_id"));
            String issue = optionalText(row.get("issue"));
            if (id == null || issue == null || row.get("cacheKey") != null && !id.equals(row.get("cacheKey"))) {
                missingIdentity++;
                continue;
            }
            // This map has already been scoped to the persisted LIVE prediction source.
            Map<String,Object> prior = events.putIfAbsent(id, row);
            Set<List<Object>> originalForms = versions.computeIfAbsent(id, ignored -> new java.util.HashSet<>());
            if (!originalForms.add(predictionEvidence(row))) duplicates++;
            if (prior != null && originalForms.size() > 1) {
                conflictedEvents.add(id);
                conflictedTargets.add((String) prior.get("issue"));
                conflictedTargets.add(issue);
            }
            if ("EVENT_IDENTITY_CONFLICT".equals(row.get("outcome"))) {
                conflictedEvents.add(id);
                conflictedTargets.add(issue);
            }
        }
        for (Map.Entry<String,Map<String,Object>> event : events.entrySet()) {
            Map<String,Object> row = event.getValue();
            if (!conflictedEvents.contains(event.getKey())) {
                targets.computeIfAbsent((String) row.get("issue"), ignored -> new ArrayList<>()).add(row);
            }
        }
        for (String issue : conflictedTargets) targets.computeIfAbsent(issue, ignored -> new ArrayList<>());

        Long asOf = timelineTime(in.watermark.get("factsReadAt"));
        int closed = 0, onTime = 0, late = 0, missingDurable = 0, pending = 0, noDeadline = 0;
        int deadlineConflicts = 0, identityConflicts = 0, invalidFuture = 0, futureTargets = 0, unknownSnapshotTime = 0;
        List<Map<String,Object>> opportunities = new ArrayList<>();
        for (Map.Entry<String,List<Map<String,Object>>> target : targets.entrySet()) {
            List<Map<String,Object>> attempts = target.getValue();
            Set<Long> deadlines = new TreeSet<>();
            Set<String> baseIssues = new TreeSet<>();
            Set<String> baseHashes = new TreeSet<>();
            Long earliest = null;
            String selectedEvent = null;
            int unknownAttempts = 0, futureAttempts = 0, noDeadlineAttempts = 0;
            for (Map<String,Object> attempt : attempts) {
                Long deadline = timelineTime(attempt.get("wall_next_deadline"));
                if (deadline == null) { noDeadlineAttempts++; continue; }
                deadlines.add(deadline);
                String base = optionalText(attempt.get("source_issue"));
                String hash = optionalText(attempt.get("source_draw_hash"));
                if (base != null) baseIssues.add(base);
                if (hash != null) baseHashes.add(hash);
                Long frozen = "SUCCESS_OBSERVED_AFTER_COMMIT_UPPER_BOUND".equals(attempt.get("durableObservationState"))
                        ? timelineTime(attempt.get("wall_next_frozen")) : null;
                if (frozen == null) unknownAttempts++;
                else if (asOf != null && frozen > asOf) futureAttempts++;
                else if (earliest == null || frozen < earliest) {
                    earliest = frozen;
                    selectedEvent = (String) attempt.get("event_id");
                }
            }
            Long deadline = deadlines.size() == 1 ? deadlines.iterator().next() : null;
            boolean identityConflict = conflictedTargets.contains(target.getKey()) || baseIssues.size() > 1 || baseHashes.size() > 1;
            if (identityConflict) identityConflicts++;
            if (deadlines.size() > 1) deadlineConflicts++;
            if (futureAttempts > 0) futureTargets++;
            String status;
            if (identityConflict) status = "CONFLICTING_EVENT_IDENTITY";
            else if (deadlines.size() > 1) status = "CONFLICTING_DECLARED_DEADLINES";
            else if (deadline == null) { status = "MISSING_DECLARED_DEADLINE"; noDeadline++; }
            else if (asOf == null) { status = "UNKNOWN_SNAPSHOT_TIME"; unknownSnapshotTime++; }
            else if (deadline > asOf) { status = "NOT_YET_DUE"; pending++; }
            else {
                closed++;
                if (earliest != null && deadline - earliest >= 5000L) { status = "ON_TIME"; onTime++; }
                else if (futureAttempts > 0) { status = "DURABLE_OBSERVATION_AFTER_SNAPSHOT"; invalidFuture++; }
                else if (unknownAttempts > 0) { status = "UNKNOWN_DURABLE_OBSERVATION"; missingDurable++; }
                else { status = "LATE_OR_BELOW_MARGIN"; late++; }
            }
            Map<String,Object> opportunity = new LinkedHashMap<>();
            opportunity.put("targetIssue", target.getKey());
            opportunity.put("attempts", attempts.size());
            opportunity.put("attemptsWithoutDeadline", noDeadlineAttempts);
            opportunity.put("futureObservationAttempts", futureAttempts);
            opportunity.put("declaredDeadlines", new ArrayList<>(deadlines));
            opportunity.put("deadline", deadline);
            boolean usable = deadline != null && !identityConflict && asOf != null && deadline <= asOf;
            opportunity.put("evidenceEventId", usable ? selectedEvent : null);
            opportunity.put("durableFrozenAt", usable ? earliest : null);
            opportunity.put("status", status);
            opportunities.add(opportunity);
        }
        Double lower = closed == 0 ? null : onTime / (double) closed;
        Double upper = closed == 0 ? null : (onTime + missingDurable + invalidFuture) / (double) closed;
        boolean resolved = missingDurable == 0 && invalidFuture == 0;
        Map<String,Object> detail = new LinkedHashMap<>();
        detail.put("periodsWithDeadline", closed);
        detail.put("frozenAtLeast5sBefore", onTime);
        detail.put("lateTargets", late);
        detail.put("coverage", resolved ? lower : null);
        detail.put("opportunities", opportunities);
        result.put("observations", java.util.Collections.singletonMap("M05", detail));
        result.put("predictionAttempts", events.size());
        result.put("independentTargetIssues", targets.size());
        result.put("conflictingDeadlineTargets", deadlineConflicts);
        result.put("conflictingIdentityTargets", identityConflicts);
        result.put("eventIdentityConflicts", conflictedEvents.size());
        result.put("duplicateEventInstancesExcluded", duplicates);
        result.put("legacyOrNonLiveRowsExcluded", excluded);
        result.put("missingEventIdentityRowsExcluded", missingIdentity);
        result.put("pendingTargetsExcluded", pending);
        result.put("missingDeadlineTargets", noDeadline);
        result.put("unknownSnapshotTimeTargets", unknownSnapshotTime);
        result.put("missingDurableObservationTargets", missingDurable);
        result.put("futureDurableObservationTargets", futureTargets);
        result.put("unresolvedFutureObservationTargets", invalidFuture);
        result.put("coverageLowerBound", lower);
        result.put("coverageUpperBound", upper);
        result.put("observedClosedDeadlineDenominator", closed);
        result.put("verifiedFullCalendarDenominator", null);
        result.put("fullCalendarDenominatorStatus", "UNKNOWN_NO_INDEPENDENT_CALENDAR_ORIGINAL");
        for (Object index : rows(in, "rowsetIndexes")) {
            Map<String,Object> source = map(index);
            if ("timelineEventRows".equals(source.get("key")) && IssueTimelineR30.EVENT_TABLE.equals(source.get("sourceTable"))) {
                result.put("timelineRowsInSourceWindow", source.get("total"));
                result.put("timelineRowsCaptured", source.get("shown"));
                result.put("timelineRowsOmitted", source.get("omitted"));
                boolean complete = Boolean.TRUE.equals(source.get("displayIsFullDenominator"));
                result.put("timelineSourceCoverage", complete ? "CAPTURED_SOURCE_WINDOW" : "BOUNDED_CAPTURE_INCOMPLETE_OR_UNKNOWN");
                break;
            }
        }
        result.put("windowDefinition", "24 小时快照中已登记截止且已到期的 LIVE 预测目标，去重后逐期计数。完整外部日历另验。");
        String population = "LIVE_WITH_DECLARED_DEADLINE";
        if (deadlineConflicts > 0 || identityConflicts > 0) {
            observed(result, null, closed > 0 ? onTime : null, closed > 0 ? closed : null, closed, population,
                    "DATA_CONFLICT", "冲突的事件身份或截止未用于计量。");
        } else if (!resolved) {
            observed(result, null, onTime, closed, closed, population,
                    invalidFuture > 0 ? "UNKNOWN_DURABLE_OBSERVATION_AFTER_SNAPSHOT" : "UNKNOWN_DURABLE_OBSERVATION_MISSING",
                    "目标缺有效的提交后观测，保留已证实的准时、迟到及覆盖区间。");
        } else if (lower != null) {
            observed(result, lower, onTime, closed, closed, population, lower < 0.995 ? "FAIL" : "RECORDED_UNVALIDATED",
                    "已登记截止的观测目标期；完整外部日历和受支持设备另验。");
        }
    }

    private static List<Object> predictionEvidence(Map<String,Object> row) {
        List<Object> values = new ArrayList<>();
        for (String key : new String[]{"issue", "source_trace", "source_issue", "source_draw_hash", "wall_next_deadline",
                "wall_next_frozen", "mono_next_frozen", "boot_next_frozen", "durableObservationState", "outcome"}) {
            values.add(row.get(key));
        }
        return values;
    }

    private static String optionalText(Object value) {
        return value instanceof String && !((String) value).isEmpty() ? (String) value : null;
    }

    private static Long timelineTime(Object value) {
        Number time = number(value);
        return time != null && time.longValue() > 0 && time.doubleValue() == time.longValue() ? time.longValue() : null;
    }
    // ---------------------------------------------------------------- R31-B11-C01
    /** One measurement receipt (hashed); a missing source has no receipt at all. */
    public static final class MeasurementR31 {
        public final String receiptHash, role; public final long samples; public final Double value; public final boolean met;
        public MeasurementR31(String receiptHash, String role, long samples, Double value, boolean met) { this.receiptHash = receiptHash; this.role = role; this.samples = samples; this.value = value; this.met = met; }
    }
    /** Evaluates one R31 definition: missing source = UNKNOWN (no value), zero/too few samples = INSUFFICIENT, failure = FAIL,
     * success = PASS. Quality metrics only consume natural future-role receipts; value and coverage are separate fields. */
    public static Map<String,Object> evaluateR31(Map<String,Object> def, MeasurementR31 m) {
        Map<String,Object> r = new LinkedHashMap<>(); String id = String.valueOf(def.get("id")); long min = ((Number) def.get("minimumSample")).longValue();
        r.put("id", id); r.put("version", def.get("version")); r.put("denominator", def.get("denominator")); r.put("minimumSample", min);
        r.put("role",m==null?null:m.role);r.put("diagnosticRoleRevision",def.get("diagnosticRoleRevision"));
        String status; Object value = null; Object coverage = null;
        if (m == null || m.receiptHash == null || !m.receiptHash.matches("[0-9a-f]{64}")) status = "UNKNOWN_SOURCE_MISSING";
        else if("Q08".equals(id)&&!"SYNTHETIC".equals(m.role)) status="NOT_PROVEN_NOT_SYNTHETIC_ROLE";
        else if (!"Q08".equals(id)&&"QUALITY".equals(def.get("kind")) && !"NATURAL_FUTURE".equals(m.role)) status = "NOT_PROVEN_NOT_NATURAL_ROLE";
        else if (m.samples <= 0) { status = "INSUFFICIENT_ZERO_SAMPLES"; coverage = 0.0; }
        else if(m.value==null||!Double.isFinite(m.value))status="INVALID_NONFINITE_OR_MISSING_VALUE";
        else { coverage = Math.min(1.0, m.samples / (double) min); value = m.value; status = m.samples < min ? "INSUFFICIENT_BELOW_MINIMUM_SAMPLE" : m.met ? "PASS" : "FAIL"; }
        r.put("status", status); r.put("value", value); r.put("coverage", coverage); r.put("samples", m == null ? null : (Object) m.samples); r.put("receiptHash", m == null ? null : m.receiptHash);
        return r;
    }
    /** The same row, rendered for the HTML report; the JSON and HTML carry identical id/value/status/denominator. */
    public static String htmlRowR31(Map<String,Object> row) {
        StringBuilder b = new StringBuilder("<tr");
        for (String k : new String[]{"id", "status", "value", "denominator"}) b.append(" data-").append(k).append("=\"").append(escapeR31(String.valueOf(row.get(k)))).append('"');
        return b.append("><td>").append(escapeR31(String.valueOf(row.get("id")))).append("</td><td>").append(escapeR31(String.valueOf(row.get("status")))).append("</td><td>").append(escapeR31(String.valueOf(row.get("value")))).append("</td></tr>").toString();
    }
    static String escapeR31(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }
    /** M32: one cross-source observation of the same business fact. */
    public static final class SourceValueR31 {
        public final String source, owner, role, scope, watermark; public final long capturedAt; public final String value;
        public SourceValueR31(String source, String owner, String role, String scope, long capturedAt, String watermark, String value) { this.source = source; this.owner = owner; this.role = role; this.scope = scope; this.capturedAt = capturedAt; this.watermark = watermark; this.value = value; }
    }
    /** Values are compared only within the same scope and watermark; different watermarks or scopes are a reported
     * STALE_OR_SCOPE_CONFLICT with every source listed, never a numeric contradiction and never a claim that settlement stopped. */
    public static Map<String,Object> crossSourceR31(List<SourceValueR31> values) {
        Map<String,Object> r = new LinkedHashMap<>(); List<Object> conflicts = new ArrayList<>(), scopes = new ArrayList<>(); Map<String, SourceValueR31> byKey = new LinkedHashMap<>();
        for (SourceValueR31 v : values) {
            for (String f : new String[]{v.source, v.owner, v.role, v.scope, v.watermark}) if (f == null || f.isEmpty()) throw new IllegalArgumentException("R31_M32_SOURCE_FIELDS_REQUIRED:" + v.source);
            String key = v.role + "|" + v.scope + "@" + v.watermark; SourceValueR31 first = byKey.putIfAbsent(key, v);
            if (first != null && !first.value.equals(v.value)) conflicts.add(first.source + "=" + first.value + " vs " + v.source + "=" + v.value + " @" + key);
        }
        java.util.Set<String> watermarks = new java.util.TreeSet<>(); for (SourceValueR31 v : values) { watermarks.add(v.role + "|" + v.scope + "@" + v.watermark); Map<String,Object> x = new LinkedHashMap<>(); x.put("source", v.source); x.put("owner", v.owner); x.put("role", v.role); x.put("scope", v.scope); x.put("capturedAt", v.capturedAt); x.put("watermark", v.watermark); x.put("value", v.value); scopes.add(x); }
        r.put("status", values.size()<2 ? "UNKNOWN_INSUFFICIENT_SOURCES" : !conflicts.isEmpty() ? "VALUE_CONFLICT_SAME_SCOPE_AND_WATERMARK" : watermarks.size() > 1 ? "STALE_OR_SCOPE_CONFLICT" : "CONSISTENT");
        r.put("conflicts", conflicts); r.put("sources", scopes); r.put("settlementStoppedInferred", false); return r;
    }
}
