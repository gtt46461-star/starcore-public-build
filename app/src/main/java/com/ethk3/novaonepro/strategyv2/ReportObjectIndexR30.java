package com.ethk3.novaonepro.strategyv2;
import com.ethk3.novaonepro.ChartRegistryR31;
import java.util.*;
/** Complete metadata indexes. Static bindings, runtime production, consumption and effect are independent. */
public final class ReportObjectIndexR30 {
    private ReportObjectIndexR30(){}
    static Map<String,Object> map(Object x){return MetricEvaluatorR29.map(x);}
    static List<?> list(Object x){return x instanceof List?(List<?>)x:Collections.emptyList();}
    static Number number(Object x){return MetricEvaluatorR29.number(x);}
    static Map<String,Object> state(String id,String kind,Map<String,Object> definition,Object implemented,Object callable,Object input,Object produced){
        Map<String,Object> r=new LinkedHashMap<>(definition);r.put("objectId",id);r.put("objectKind",kind);
        r.put("implemented",implemented);r.put("callable",callable);r.put("inputAvailable",input);r.put("produced",produced);r.put("consumed",null);r.put("effective",null);
        r.put("qualityReason","消费与效果需独立、同目标反事实原件；静态绑定和页面可打开不能证明有效");
        r.put("artifactReference","snapshot.db / catalog/<sourceTable> or explicit analysis artifact hash");
        r.put("nextAction","按代码绑定和返修卡恢复缺失输入；记录真实分析产物、消费回执、配对反证后分别验证六状态");return r;
    }
    static Map<String,Object> category(int expected,List<Object> rows){Map<String,Object> r=new LinkedHashMap<>();r.put("expected",expected);r.put("total",rows.size());r.put("shown",rows.size());r.put("omitted",Math.max(0,expected-rows.size()));r.put("coverageScope","COMPLETE_METADATA_INDEX_NOT_FULL_PAYLOAD_OR_PRODUCT_PASS_RATE");r.put("objects",rows);return r;}
    private static void chartObservation(Map<String,Object> row,Map<String,Object> data,Map<String,Object> watermark){
        String id=String.valueOf(row.get("objectId"));
        Map<String,Object> observation=map(map(data.get("chartReadbackR24")).get(id));
        row.put("historicalProducedByIndex",row.get("produced"));
        row.put("produced",null);row.put("shown",null);
        if(!com.ethk3.novaonepro.ChartReadbackR24.SCHEMA.equals(observation.get("schema"))||
                !id.equals(observation.get("id"))||
                !com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26.equals(observation.get("observedBy"))||
                !Objects.equals(watermark.get("sourceCommit"),observation.get("observedBy")))return;
        row.put("chartObservationR24",observation);
        if("RESEARCH_CHART".equals(row.get("objectKind")))FrameConsumptionR35.project(row,data,observation);
        row.put("shown",observation.get("shown"));
        row.put("retainedFrameCensusR24",observation.get("retained"));
        if(!Boolean.TRUE.equals(observation.get("verifiedSource")))return;
        row.put("produced",observation.get("produced"));
        if(Boolean.TRUE.equals(row.get("produced"))){
            row.put("inputAvailable",true);row.put("notProducedReason",null);
        }
    }
    public static Map<String,Object> build(Map<String,Object> facts,Map<String,Object> watermark,Map<String,Object> data){
        Map<String,Object> out=new LinkedHashMap<>();out.put("schemaVersion",SCHEMA);out.put("sourceSnapshot",watermark.get("factsReadAt"));out.put("sourceCommit",watermark.get("sourceCommit"));
        Map<String,Map<String,Object>> caches=new LinkedHashMap<>();for(Object x:list(data.get("chartObjectIndex"))){Map<String,Object> r=map(x);caches.put(String.valueOf(r.get("panel_id")),r);}
        List<Object> old=new ArrayList<>();for(Object x:list(JsonR27.parse(OLD_CHARTS))){Map<String,Object> d=map(x);String id=String.valueOf(d.get("id"));Map<String,Object> stored=caches.get(id);boolean direct=id.equals("status")||Arrays.asList(ReportChartsR30.IDS).contains(id);
            Map<String,Object> r=state(id,"LEGACY_CHART",d,true,null,direct?Boolean.TRUE:null,stored==null?null:Boolean.TRUE);
            ChartRegistryR31.Entry chart=ChartRegistryR31.find(id);
            r.put("role",chart.role);r.put("sourceScope",chart.scope);r.put("sourceOwner",chart.sourceOwner);
            r.put("runtimeReference",stored);r.put("lifecycleVerification","NOT_RUN_CURRENT_REPAIR_ANDROID");chartObservation(r,data,watermark);old.add(r);}
        out.put("legacyCharts",category(29,old));
        Map<String,Map<String,Object>> frames=new LinkedHashMap<>();for(Object x:list(data.get("repairFrameIndex"))){Map<String,Object> row=map(x);frames.put(String.valueOf(row.get("view_id")),row);}
        List<Object> research=new ArrayList<>();for(Object x:list(JsonR27.parse(RESEARCH_CHARTS))){Map<String,Object> d=map(x);String id=String.valueOf(d.get("id"));Map<String,Object> frame=frames.get(id);boolean bound=MatrixRegistryR30.declared("com.ethk3.novaonepro.strategyv2.ResearchGraphSpecsR30R1","group");
            Number produced=number(facts.get("researchProduced:"+id));Map<String,Object> consumption=ReportResearchConsumptionR343.view(data,id);Map<String,Object> r=state(id,"RESEARCH_CHART",d,bound,bound,null,produced==null?null:produced.longValue()>0);r.put("currentSourceProducedFrames",produced);r.put("consumed",ReportResearchConsumptionR343.consumed(consumption));r.put("actualSourceConsumptionReceipts",consumption.get("bornExact"));r.put("actualSourceNonBornActionReceipts",consumption.get("nonBornExact"));r.put("currentSourceNonBornActionRows",facts.get("researchConsumed:"+id));r.put("consumptionEvidenceR343",consumption);r.put("consumptionScope","Validated retained BORN and non-BORN receipts kept separate; bounded incomplete counts remain unknown; no effectiveness or REAL authority");r.put("runtimeReference",frame);r.put("notProducedReason",frame==null?"等待本图算法的真实有界分析产物；登记合同或空面板不算完成":null);chartObservation(r,data,watermark);research.add(r);}
        out.put("researchCharts",category(18,research));
        Map<String,Map<String,Object>> stats=new LinkedHashMap<>();for(Object x:list(data.get("matrixObjectIndex"))){Map<String,Object> row=map(x);stats.put("R930:"+row.get("kind"),row);}
        List<Object> matrices=new ArrayList<>();for(MatrixRegistryR30.Definition d:MatrixRegistryR30.all()){
            Map<String,Object> runtime=stats.get(d.id);Number n=d.id.equals(MatrixRegistryR30.SU2_ID)?number(facts.get("su2MatrixRows")):runtime==null?null:number(runtime.get("retainedCount"));
            boolean callable=MatrixRegistryR30.declared(d.producerClass,d.producerMethod)&&MatrixRegistryR30.declared(d.consumerClass,d.consumerMethods.get(0));
            Map<String,Object> r=state(d.id,"MATRIX",d.json(),callable,callable,n==null?null:n.longValue()>0,n==null?null:n.longValue()>0);r.put("retainedCount",n);r.put("runtimeReference",runtime);r.put("notProducedReason",n==null?"SOURCE_UNAVAILABLE_OR_KIND_NOT_ENUMERATED":n.longValue()==0?"NO_RETAINED_ORIGINAL_MATRIX":null);matrices.add(r);}
        out.put("matrices",category(20,matrices));
        List<Object> capabilities=new ArrayList<>();for(Object x:list(data.get("capabilities"))){Map<String,Object> d=map(x);Map<String,Object> r=state(String.valueOf(d.get("id")),"CAPABILITY",d,d.get("implemented"),d.get("executable"),null,null);r.put("notProducedReason",d.get("executionBlockedReason")==null?"RUNTIME_INPUT_ARTIFACT_AND_CONSUMPTION_RECEIPT_REQUIRED":d.get("executionBlockedReason"));capabilities.add(r);}
        out.put("capabilities",category(82,capabilities));
        Map<String,Object> samples=new LinkedHashMap<>();for(Object x:list(data.get("rowsetIndexes"))){Map<String,Object> row=map(x);samples.put(String.valueOf(row.get("key")),row);}out.put("boundedPayloads",samples);
        out.put("detectionExecutionRate",null);out.put("productPassRate",null);out.put("rateReason","96项检测执行率与产品通过率分开；未载入逐项检测原件不从索引覆盖率推导");return out;
    }
    /** Project only evidence captured for this object. A retained reference is distinct from verified bytes. */
    static Map<String,Object> capabilityStagesR344(String id, Map<String,Object> row) {
        Map<String,Object> runtime = map(row.get("runtimeEvidenceR33"));
        Map<String,Object> counters = map(runtime.get("counters"));
        Map<String,Object> stages = new LinkedHashMap<>();
        stages.put("defined", true);
        stages.put("callable", row.get("callable"));
        stages.put("inputReady", row.get("inputAvailable"));
        stages.put("trained", null);
        stages.put("artifact", runtime.get("artifactBytesVerified"));
        stages.put("consumed", row.get("consumed"));
        stages.put("effectiveness", runtime.get("numericalEffectValidated"));
        stages.put("trainingEvidence", counters);
        stages.put("attribution", runtime.get("attribution"));
        stages.put("counterReceiptSha256", runtime.get("counterReceiptSha256"));
        stages.put("trainingScope","Only an attributable training owner observation can establish training. Composite membership and a callable adapter do not establish training.");
        // Some family receipts refer to a composite. Keep the reference and its scope without
        // treating it as independent training, a verified model file, or independent performance.
        if ("F23".equals(id)) {
            Map<String,Object> teacher = FamilyRegistryR26.originalTeacherEvidenceR344(FamilyRegistryR26.legacyBinding());
            stages.put("teacherBindingInReportProcess", teacher);
            stages.put("runtimeRegistrationState",row.get("runtimeRegistrationState"));
            stages.put("runtimeRegistrationLastProgress",row.get("runtimeRegistrationLastProgress"));
            Map<String,Object> sealed=map(row.get("teacherProofR24"));
            stages.put("teacherProofR24",sealed);
            stages.put("originalRuntimeBinding",sealed.get("bound"));
            stages.put("trained",sealed.get("distilled"));
            stages.put("consumed",sealed.get("restoredInference"));
            stages.put("trainingScope","Actual F23 projection, SGD, checkpoint and next historical inference. No independent performance attribution.");
        } else if ("ATOMNET".equals(id)) {
            Number samples = number(counters.get("trainingSamplesProcessed"));
            if (samples != null) stages.put("trained", samples.longValue() > 0);
            stages.put("trainingScope","AtomNet persisted numerical training-sample count in the captured model source.");
        }
        stages.put("evidenceR24",CapabilityReportR24.describe(id,row,runtime,counters));
        return stages;
    }

    /** Production facts, original source references and six independent lifecycle layers. */
    public static Map<String,Object> buildProductionR31(Map<String,Object> facts,Map<String,Object> watermark,Map<String,Object> data) {
        Map<String,Object> out=build(facts,watermark,data);List<Object> entries=new ArrayList<>();
        Map<String,Map<?,?>> runtime=CapabilityRuntimeEvidenceR33.index(data.get("capabilityRuntimeEvidenceR33"));
        Map<String,Map<String,Object>> canonicalMatrices=new LinkedHashMap<>();for(Object original:list(map(out.get("matrices")).get("objects"))){Map<String,Object> matrix=map(original);canonicalMatrices.put(String.valueOf(matrix.get("id")),matrix);}
        Map<String,Map<String,Object>> matrixAliases = new LinkedHashMap<>();
        out.put("runtimeEvidenceR33",data.get("capabilityRuntimeEvidenceR33"));
        for(String category:new String[]{"legacyCharts","researchCharts","matrices","capabilities"}) {
            for(Object raw:list(map(out.get(category)).get("objects"))) {
                Map<String,Object> row=map(raw);String id=String.valueOf(row.get("objectId")),kind=String.valueOf(row.get("objectKind"));
                if(kind.equals("MATRIX")||kind.equals("RESEARCH_CHART"))attachResearchEvidenceR342(row,id,kind,watermark,data);
                if(kind.equals("CAPABILITY")&&runtime.containsKey(id))row.put("runtimeEvidenceR33",runtime.get(id));
                if(kind.equals("CAPABILITY")&&id.equals("ATOMNET")){Map<String,Object> modelCounters=new LinkedHashMap<>();for(String key:new String[]{"atomnetPublishedModels","atomnetConsumedPublishedModels","atomnetConsumedModels"})modelCounters.put(key,facts.get(key));Map<String,Object> neural=map(map(data.get("neuralTraining")).get("payload"));for(String key:new String[]{"materializedSamples","trainingSamplesProcessed","onlineSamples","publicationReady","consumable"})modelCounters.put(key,neural.get(key));Map<String,Object> modelEvidence=new LinkedHashMap<>();modelEvidence.put("id",id);modelEvidence.put("counters",modelCounters);modelEvidence.put("sourceStatus","NAMED_ATOMNET_SOURCES; MISSING_VALUES_REMAIN_NULL");modelEvidence.put("counterScope","PUBLICATION_AND_FORECAST_HASH_JOIN; TRAINING_FIELDS_ARE_PERSISTED_CACHE_OBSERVATIONS_NOT_WEIGHT_RECOMPUTATION");row.put("runtimeEvidenceR33",modelEvidence);Number p=number(facts.get("atomnetPublishedModels")),c=number(facts.get("atomnetConsumedPublishedModels"));row.put("produced",p==null?null:p.longValue()>0);row.put("consumed",c==null?null:c.longValue()>0);}
                if(kind.equals("CAPABILITY")&&id.startsWith("MATRIX:")){Map<String,Object> original=canonicalMatrices.get(id.substring(7));if(original!=null){Map<String,Object> alias=new LinkedHashMap<>();alias.put("id",id);alias.put("canonicalObjectReference","R30_REPORT.json#/objectIndex/matrices/objects[objectId="+id.substring(7)+"]");matrixAliases.put(id.substring(7),alias);alias.put("counterScope","ALIAS_OF_CANONICAL_MATRIX_NOT_AN_ADDITIONAL_PRODUCER");alias.put("retainedCount",original.get("retainedCount"));row.put("runtimeEvidenceR33",alias);for(String key:new String[]{"inputAvailable","produced","consumed"})row.put(key,original.get(key));}}
                Number current=number(row.get("currentSourceProducedFrames"));Map<String,Object> reference=map(row.get("runtimeReference"));
                Boolean committed=current==null?null:current.longValue()>0;
                Boolean hasValues=null;
                if("LEGACY_CHART".equals(kind)||"RESEARCH_CHART".equals(kind)){
                    // The current-source join can establish absence even
                    // when the payload is unavailable. A positive census
                    // alone can never establish a valid frame or execution.
                    committed="RESEARCH_CHART".equals(kind)&&current!=null
                            &&current.doubleValue()==0.0?Boolean.FALSE:null;
                    if(row.get("produced") instanceof Boolean){
                        committed=Boolean.TRUE;
                        hasValues=(Boolean)row.get("produced");
                    }
                }
                // A retained hash has no current-source execution identity. Preserve it as inventory,
                // never let an old matrix/frame override an observed current-source zero.
                row.put("retainedOriginalHashPresent",reference.get("latestOriginalHash") instanceof String
                        && String.valueOf(reference.get("latestOriginalHash")).matches("[0-9a-f]{64}"));
                Boolean implemented=row.get("implemented") instanceof Boolean?(Boolean)row.get("implemented"):null;
                Boolean consumed=row.get("consumed") instanceof Boolean?(Boolean)row.get("consumed"):null;
                if("RESEARCH_CHART".equals(kind)&&row.containsKey("chartObservationR24")
                        &&!"DISPLAYED_RUN_ONLY".equals(row.get("consumptionScope")))consumed=null;
                String card=kind.equals("MATRIX")?"R31-B08-C01":kind.equals("RESEARCH_CHART")?"R31-B08-C04":kind.equals("CAPABILITY")?"R31-B07-C01":"R31-B09-C01";
                // A stored frame or object count does not establish finite values or an advantage.
                boolean consumerApplicable=!"LEGACY_CHART".equals(kind)
                        && !("RESEARCH_CHART".equals(kind)
                            && ResearchResultContractR31.consumptionKindOf(id)==ResearchResultContractR31.ConsumptionKind.FORMAL_READ_ONLY);
                Map<String,Object> layers=layersR31(new ObjectFactsR31(id,kind,card,implemented,null,committed,hasValues,consumed,null,consumerApplicable));
                layers.put("sourceSnapshot",ReportEvidenceProjectionR33.snapshot(watermark));layers.put("originalReference",reference);layers.put("inputAvailable",row.get("inputAvailable"));layers.put("deployment",row.get("callable"));
                if ("CAPABILITY".equals(kind)) {
                    Map<String,Object> stages = capabilityStagesR344(id,row);
                    row.put("capabilityStagesR344",stages);
                    layers.put("capabilityStagesR344",stages);
                }
                row.put("lifecycleR31",layers);entries.add(layers);
            }
        }
        List<Object> tableRows=new ArrayList<>();for(Object raw:list(data.get("researchTablesR31"))) {
            Map<String,Object> row=map(raw);Map<String,Object> entry=new LinkedHashMap<>(row);entry.put("objectKind","LOGICAL_TABLE");entry.put("defined",true);entry.put("consumer","ResearchTablesActivityR31 / ReportR29.document");tableRows.add(entry);
        }
        out.put("logicalTables",category(16,tableRows));out.put("lifecycleEntriesR31",entries);out.put("schemaVersion","R31_PRODUCTION_OBJECT_INDEX_1");out.put("diagnosisScope",DIAGNOSIS_SCOPE_R31);
        DiagnosisTraceReaderR33.attach(out,data.get("capturedFaultSourcesR335"));
        // Persisted owner traces are part of the exported matrix value.
        for (Map.Entry<String,Map<String,Object>> entry : matrixAliases.entrySet()) {
            String matrixId = entry.getKey();
            entry.getValue().put("canonicalReference",ReportEvidenceProjectionR33.reference(
                    "/objectIndex/matrices/objects[objectId="+matrixId+"]",canonicalMatrices.get(matrixId)));
        }
        out.put("capabilityNeedDiagnosticsR335",CapabilityNeedDiagnosticsR335.capture(out));return out;
    }

    private static void attachResearchEvidenceR342(Map<String,Object> row,String id,String kind,
            Map<String,Object> watermark,Map<String,Object> data){
        String view="MATRIX".equals(kind)&&id.startsWith("R930:")?"MATRIX:"+id.substring(5):id;
        Map<String,Object> exact=new LinkedHashMap<>();
        exact.put("currentSourceCommit",watermark.get("sourceCommit"));
        Map<String,Object> receipt=map(data.get("researchHeadAuthorityR24"));
        Map<String,Object> head=map(map(receipt.get("value")).get(view));
        boolean current="READ_OK_NOT_A_HEALTH_VERDICT".equals(receipt.get("status"))
                &&Boolean.TRUE.equals(head.get("verified"))&&view.equals(head.get("view_id"))
                &&Objects.equals(watermark.get("sourceCommit"),head.get("source_commit"))
                &&Objects.equals(FrozenConfirmationR30.currentSemantics(),head.get("abi"));
        Map<String,Object> visual=map(head.get("displayR24"));
        if("RESEARCH_CHART".equals(kind)&&!visual.isEmpty()){
            row.put("displayProofR24",visual);
            row.put("retainedFrameReference",row.get("runtimeReference"));
            boolean verified=Boolean.TRUE.equals(visual.get("verified"))
                    &&Objects.equals(watermark.get("sourceCommit"),visual.get("source_commit"))
                    &&view.equals(visual.get("view"))&&(current||"R06".equals(view)||
                            VisualProofR24.direct(view)&&"DIRECT_ORIGINAL_PAGE_READ".equals(visual.get("status")));
            row.put("verifiedCurrentDisplay",verified);
            row.put("runtimeReference",verified?visual:null);
            if("DISPLAY_REJECTED".equals(visual.get("status")))row.put("displayRejection",visual.get("reason"));
        }
        exact.put("currentReasonScope",current?head.get("authority"):"CURRENT_REASON_UNKNOWN");
        if(current){
            exact.put("latestDependencyHead",head);
            if(!Boolean.TRUE.equals(row.get("produced"))&&head.get("reason") instanceof String&&!head.get("reason").equals(""))
                row.put("notProducedReason",head.get("reason"));
        }else{
            if("RESEARCH_CHART".equals(kind)&&!Boolean.TRUE.equals(row.get("produced")))
                row.put("notProducedReason","CURRENT_REASON_UNKNOWN");
            for(Object raw:list(data.get("researchCurrentHeadsR342"))){
                Map<String,Object> previous=map(raw);
                if(view.equals(previous.get("view_id"))){
                    exact.put("historicalDependencyHead",previous);
                    break;
                }
            }
        }
        for(Object raw:list(data.get("researchCurrentActionsR342"))){
            Map<String,Object> action=map(raw);
            if(!view.equals(action.get("view_id"))||!Objects.equals(watermark.get("sourceCommit"),action.get("source_commit")))continue;
            exact.put("currentActionSample",action);
            exact.put("actionScope","RECORDED_ACTION; DOWNSTREAM_EFFECT_REQUIRES_EXACT_CHILD_OR_CONSUMER_RECEIPT");
            break;
        }
        exact.put("actionSampleRule","LATEST_CURRENT_SOURCE_WINDOW; MISSING_SAMPLE_IS_NOT_ZERO");
        row.put("researchEvidenceR342",exact);
    }
    public static final String SCHEMA="R30_REPAIR_OBJECT_INDEX_1";
    /** R31-B09-C01: the chart ids this report indexes (29 legacy + 18 research); must equal ChartRegistryR31.ids(). */
    public static List<String> chartIdsR31(){List<String> out=new ArrayList<>();for(String raw:new String[]{OLD_CHARTS,RESEARCH_CHARTS})for(Object o:(List<?>)JsonR27.parse(raw))out.add(String.valueOf(((Map<?,?>)o).get("id")));return Collections.unmodifiableList(out);}
    public static boolean chartRegistryConsistentR31(){return chartIdsR31().equals(com.ethk3.novaonepro.ChartRegistryR31.ids());}
    private static final String OLD_CHARTS="[{\"id\":\"status\",\"name\":\"研究状态/同报告快照\",\"source\":\"ChartsRepositoryR27.headlineSnapshotR30；commonMetrics\",\"required_upgrade\":\"展示三条独立状态：服务、研究推进、质量；点击进入阻断链\",\"final_cards\":[\"FR-B00-01\",\"FR-B01-03\",\"FR-B01-04\",\"FR-B01-05\"]},{\"id\":\"p01_three_scores\",\"name\":\"三类成绩并列\",\"source\":\"ChartCacheR27.threeScores；replay_score/live_frozen/eprocess\",\"required_upgrade\":\"并列每策略三个角色、ACT分母、独立期与选择偏差说明\",\"final_cards\":[\"FR-B00-01\",\"FR-B01-03\",\"FR-B01-04\",\"FR-B01-05\"]},{\"id\":\"p02_generation_holdout\",\"name\":\"每代冠军留出：主/打乱/随机\",\"source\":\"ChartCacheR27.generationHoldout；r27_generation\",\"required_upgrade\":\"新确认回执联结当前代，旧循环留出降为研究历史；不复用一段证据重复画改善\",\"final_cards\":[\"FR-B05-01\",\"FR-B05-02\"]},{\"id\":\"p03_evolution_events\",\"name\":\"每代进化事件\",\"source\":\"ChartCacheR27.evolutionEvents；r27_generation\",\"required_upgrade\":\"事件联结operator、失败处方、可编译产物和后续确认结果\",\"final_cards\":[\"FR-B07-01\",\"FR-B07-02\",\"FR-B07-03\",\"FR-B07-05\",\"FR-B08-01\",\"FR-B08-02\",\"FR-B08-03\",\"FR-B08-05\"]},{\"id\":\"p04_seven_counters\",\"name\":\"进化七计数累计\",\"source\":\"ChartCacheR27.sevenCounters；generation/r26_evolution\",\"required_upgrade\":\"各计数写明统计轮和起止；增加有效资产/CPU成本，不把累计活动画成智慧\",\"final_cards\":[\"FR-B07-01\",\"FR-B07-02\",\"FR-B07-03\",\"FR-B07-05\",\"FR-B08-01\",\"FR-B08-02\",\"FR-B08-03\",\"FR-B08-05\"]},{\"id\":\"p05_lineage\",\"name\":\"父子谱系最近60条\",\"source\":\"ChartCacheR27.lineage；lineage/policy/replay\",\"required_upgrade\":\"关联父母、算子、行为差、确认段和拒绝原因；筛选旧证据不得授证\",\"final_cards\":[\"FR-B05-01\",\"FR-B05-02\"]},{\"id\":\"p06_idea_survival\",\"name\":\"思路族存活率\",\"source\":\"ChartCacheR27.ideaSurvival；r27_policy\",\"required_upgrade\":\"增加按族独立机制数、确认收益、成本；存活为0不直接宣判永远无信号\",\"final_cards\":[\"FR-B07-01\",\"FR-B07-02\",\"FR-B07-03\",\"FR-B07-05\",\"FR-B08-01\",\"FR-B08-02\",\"FR-B08-03\",\"FR-B08-05\"]},{\"id\":\"p07_funnel\",\"name\":\"淘汰漏斗\",\"source\":\"ChartCacheR27.funnel；generation/shadow/eprocess/certificate\",\"required_upgrade\":\"每层分母和拒绝首因；点击未晋升原因；不能把记录出生当有效产出\",\"final_cards\":[\"FR-B00-04\",\"FR-B05-02\",\"FR-B05-04\",\"FR-B07-05\",\"FR-B11-03\"]},{\"id\":\"p08_bss\",\"name\":\"深度学习A：累计BSS及区间\",\"source\":\"ChartCacheR27.bss；brier_pair FUTURE ATOMNET\",\"required_upgrade\":\"按ABI、model_hash、position分层；十位置按期聚类；少样本不画有效提升线\",\"final_cards\":[\"FR-B04-01\",\"FR-B04-02\"]},{\"id\":\"p09_rolling200\",\"name\":\"深度学习B：滚动200 Brier\",\"source\":\"ChartCacheR27.rolling；r27_brier_pair\",\"required_upgrade\":\"增加固定窗口、噪声带来源、样本角色；不依曲线高低临时挑窗晋升\",\"final_cards\":[\"FR-B06-06\",\"FR-B08-04\"]},{\"id\":\"p10_train_holdout_loss\",\"name\":\"深度学习C：训练/留出损失\",\"source\":\"ChartCacheR27.trainHoldout；r27_atomnet_epoch\",\"required_upgrade\":\"拆预处理/梯度/验证阶段；训练与多分类/二元目标、ABI分别标注\",\"final_cards\":[\"FR-B04-01\",\"FR-B04-02\"]},{\"id\":\"p11_eprocess\",\"name\":\"序贯进度\",\"source\":\"ChartCacheR27.eprocess；r27_eprocess\",\"required_upgrade\":\"显示连续cursor、缺口ordinal、alpha、真实阈值；不只显示进度百分比\",\"final_cards\":[\"FR-B05-03\"]},{\"id\":\"p12_mainline_weight\",\"name\":\"主链算法参与权重\",\"source\":\"ChartCacheR27.mainline；ResearchMainlineContributionAuditR922\",\"required_upgrade\":\"证书→selector→Gate→REAL→结算逐键追溯；不得强行补权重\",\"final_cards\":[\"FR-B00-04\",\"FR-B02-05\",\"FR-B05-04\",\"FR-B05-05\",\"FR-B11-03\"]},{\"id\":\"p13_runtime_health\",\"name\":\"研究运行健康\",\"source\":\"ChartCacheR27.health；CPU/task/generation/wait/opportunity\",\"required_upgrade\":\"显示pending、last_commit、期数滞后、依赖/等新期/无运行分类\",\"final_cards\":[\"FR-B03-01\",\"FR-B03-02\",\"FR-B03-03\"]},{\"id\":\"p14_atom_scores\",\"name\":\"原子回放评分分布\",\"source\":\"ChartCacheR27.atoms；r27_atom_score\",\"required_upgrade\":\"按原子机制与来源分层，接贡献表驱动生成采样；H_SELECT有效≠自然有效\",\"final_cards\":[\"FR-B06-03\",\"FR-B06-04\",\"FR-B07-01\",\"FR-B07-03\"]},{\"id\":\"p15_paired_improvement_r30\",\"name\":\"逐代配对提升/独立确认\",\"source\":\"ReportChartsR30.evolution；同报告快照\",\"required_upgrade\":\"同时显示未绘制/证据复用/登记待办；配对原件可重算才画有效提升\",\"final_cards\":[\"FR-B05-01\",\"FR-B05-02\"]},{\"id\":\"p16_capability_coverage_r30\",\"name\":\"能力覆盖与阻塞\",\"source\":\"ReportChartsR30.capabilities；82对象注册\",\"required_upgrade\":\"六层状态分别画；可执行和有效绝不合并\",\"final_cards\":[\"FR-B03-01\",\"FR-B06-01\",\"FR-B06-02\",\"FR-B06-03\",\"FR-B07-03\"]},{\"id\":\"r83_algorithm_all\",\"name\":\"全部算法逐期实盘榜\",\"source\":\"ChartsRepositoryR83.r27AlgorithmBoard\",\"required_upgrade\":\"明确改称冻结影子/REAL分栏；记录全池与展示截取分母\",\"final_cards\":[\"FR-B01-05\",\"FR-B09-01\",\"FR-B09-02\",\"FR-B09-03\",\"FR-B09-04\",\"FR-B09-05\"]},{\"id\":\"r83_algorithm_rank\",\"name\":\"算法实盘排行榜\",\"source\":\"ChartsRepositoryR83.algorithmBoard\",\"required_upgrade\":\"统一policy/learner身份、角色与窗口；样本不足不按裸命中率排第一\",\"final_cards\":[\"FR-B01-05\",\"FR-B09-01\",\"FR-B09-02\",\"FR-B09-03\",\"FR-B09-04\",\"FR-B09-05\"]},{\"id\":\"r83_best_curve\",\"name\":\"最佳算法累计命中\",\"source\":\"ChartsRepositoryR83.bestAlgorithmCurve\",\"required_upgrade\":\"保存选择规则和选中时刻，事前固定冠军曲线与事后榜分开\",\"final_cards\":[\"FR-B01-05\",\"FR-B09-01\",\"FR-B09-02\",\"FR-B09-03\",\"FR-B09-04\",\"FR-B09-05\"]},{\"id\":\"r83_action_candles\",\"name\":\"出手资金K线\",\"source\":\"ChartsRepositoryR83.actionCandles；exploration与shadow join\",\"required_upgrade\":\"标明影子模拟资金；真实资金仅从REAL唯一结算读取实际赔率/成本\",\"final_cards\":[\"FR-B01-05\",\"FR-B09-01\",\"FR-B09-02\",\"FR-B09-03\",\"FR-B09-04\",\"FR-B09-05\"]},{\"id\":\"r83_all_hit\",\"name\":\"全部预测命中率走势\",\"source\":\"ChartsRepositoryR83.hitTrend(false)\",\"required_upgrade\":\"显示冻结总量、合法样本、独立期、未结算与缺口\",\"final_cards\":[\"FR-B01-05\",\"FR-B09-01\",\"FR-B09-02\",\"FR-B09-03\",\"FR-B09-04\",\"FR-B09-05\"]},{\"id\":\"r83_act_hit\",\"name\":\"出手命中率走势\",\"source\":\"ChartsRepositoryR83.hitTrend(true)\",\"required_upgrade\":\"角色过滤器由权威事件字段决定；同期与全日历覆盖并列\",\"final_cards\":[\"FR-B01-05\",\"FR-B09-01\",\"FR-B09-02\",\"FR-B09-03\",\"FR-B09-04\",\"FR-B09-05\"]},{\"id\":\"r83_number_candles\",\"name\":\"当前所选位置号码K线\",\"source\":\"ChartsRepositoryR83.numberCandles；最多600开奖\",\"required_upgrade\":\"仅作描述；若算法使用，改为过去窗口特征并经过T01/T02验证\",\"final_cards\":[\"FR-B01-05\",\"FR-B09-01\",\"FR-B09-02\",\"FR-B09-03\",\"FR-B09-04\",\"FR-B09-05\"]},{\"id\":\"r83_number_line\",\"name\":\"当前所选位置号码轨迹\",\"source\":\"ChartsRepositoryR83.numberLine；draws\",\"required_upgrade\":\"标注位置/期范围/断点；任何结构判断必须另立事前模型\",\"final_cards\":[\"FR-B01-05\",\"FR-B09-01\",\"FR-B09-02\",\"FR-B09-03\",\"FR-B09-04\",\"FR-B09-05\"]},{\"id\":\"r83_omission_heat\",\"name\":\"号码遗漏热力图\",\"source\":\"ChartsRepositoryR83.omissionHeat；draws\",\"required_upgrade\":\"可用于研究特征，明确间隔与缺失区别；做增量贡献对照\",\"final_cards\":[\"FR-B06-03\",\"FR-B06-04\",\"FR-B07-01\",\"FR-B07-03\"]},{\"id\":\"r83_hot_cold\",\"name\":\"当前所选位置冷热号\",\"source\":\"ChartsRepositoryR83.hotCold；draws\",\"required_upgrade\":\"窗口事前冻结；平滑/基率与置信度分列；不直接按热度授证\",\"final_cards\":[\"FR-B07-01\",\"FR-B07-02\",\"FR-B07-03\",\"FR-B07-05\",\"FR-B08-01\",\"FR-B08-02\",\"FR-B08-03\",\"FR-B08-05\"]},{\"id\":\"r83_calibration\",\"name\":\"预测概率校准\",\"source\":\"ChartsRepositoryR83.calibration；旧概率来源\",\"required_upgrade\":\"按目标事件、模型ABI、role合并索引；每bin支持与时间隔离可见\",\"final_cards\":[\"FR-B06-06\",\"FR-B08-04\"]},{\"id\":\"r83_brier20\",\"name\":\"短期波动参考：滚动20期Brier\",\"source\":\"ChartsRepositoryR83.networkBrier（R27加载时改名）\",\"required_upgrade\":\"保留参考标识，不自动影响selector或模型晋升\",\"final_cards\":[\"FR-B01-05\",\"FR-B09-01\",\"FR-B09-02\",\"FR-B09-03\",\"FR-B09-04\",\"FR-B09-05\"]}]";
    private static final String RESEARCH_CHARTS="[{\"id\":\"R01\",\"title\":\"多尺度结构状态与可用窗口\",\"measure\":\"STRUCTURE_STATE\",\"consumer\":\"StructureGeneratorRegistryR30\",\"verification\":\"移除结构条件的同期对照；换窗口须新分析合同\"},{\"id\":\"R02\",\"title\":\"结构预测与下一期落地误差\",\"measure\":\"STRUCTURE_FORECAST_ERROR\",\"consumer\":\"FailureProfileR30\",\"verification\":\"没有事前预测即缺口，禁止用结算结果重造预测\"},{\"id\":\"R03\",\"title\":\"号码位置兼容与跨位结构\",\"measure\":\"POSITION_COMPATIBILITY\",\"consumer\":\"IdeaI04CrossPositionR27\",\"verification\":\"移除该输入的同目标配对损失；同期其他位置真实值不可作事前输入\"},{\"id\":\"R04\",\"title\":\"多位置围号交集与缩减证据\",\"measure\":\"SET_INTERSECTION_SUPPORT\",\"consumer\":\"SetIntersectionPolicyR30\",\"verification\":\"与单集合/随机同大小集对照；交集过小不补凑3个\"},{\"id\":\"R05\",\"title\":\"失败簇到假设到可执行子代\",\"measure\":\"FAILURE_PRESCRIPTION\",\"consumer\":\"ExpertProposalsR27\",\"verification\":\"文本、记录数、解释长度不算产出；错类型/无子代无成功边\"},{\"id\":\"R06\",\"title\":\"原子条件边际贡献\",\"measure\":\"ATOM_PAIRED_GAIN\",\"consumer\":\"MutationOpsR27\",\"verification\":\"完整测得的反事实必须与实际子代hash相同；不能比较不同K3事件的二元Brier\"},{\"id\":\"R07\",\"title\":\"分子协同与冗余贡献\",\"measure\":\"MOLECULE_SYNERGY\",\"consumer\":\"DerivedAtomR27\",\"verification\":\"同预算单体/组合对照；正式确认独立，不能用训练协同授证\"},{\"id\":\"R08\",\"title\":\"思路族行为差异与机制覆盖\",\"measure\":\"BEHAVIOR_DIVERSITY\",\"consumer\":\"BirthGateR27\",\"verification\":\"近同AST/异名同结果/新机制真差异三个反证；多样不等盈利\"},{\"id\":\"R09\",\"title\":\"专家处方落地与归因\",\"measure\":\"EXPERT_EXECUTABLE_CREDIT\",\"consumer\":\"ExpertProposalsR27\",\"verification\":\"相同失败输入/预算的盲化消融，保留负提案\"},{\"id\":\"R10\",\"title\":\"变异算子增益与计算成本\",\"measure\":\"OPERATOR_GAIN_COST\",\"consumer\":\"EvolutionLoopR27\",\"verification\":\"均匀预算或旧权重对照；多次筛选成本写进实验族账本\"},{\"id\":\"R11\",\"title\":\"父子同期配对与独立确认\",\"measure\":\"PARENT_CHILD_PAIRED\",\"consumer\":\"FrozenConfirmationR30\",\"verification\":\"DONE verified=0不能自动视为故障；仅verified=1注册未完成走恢复\"},{\"id\":\"R12\",\"title\":\"融合互补与共同失败区域\",\"measure\":\"FUSION_COMPLEMENTARITY\",\"consumer\":\"FusionOpsR27\",\"verification\":\"均匀融合/最佳单体/简单模型对照；不得继承父证书与alpha\"},{\"id\":\"R13\",\"title\":\"置信度失准与支持域风险\",\"measure\":\"CALIBRATION_SUPPORT\",\"consumer\":\"CalibrationRowsR27\",\"verification\":\"原概率/校准概率同期proper score，去掉难样本不算改善\"},{\"id\":\"R14\",\"title\":\"梯度到概率面到策略消费\",\"measure\":\"MODEL_CONSUMPTION_CHAIN\",\"consumer\":\"IdeaI08NeuralRepresentationR27\",\"verification\":\"仅有模型文件不够；拿掉模型面后输出差异与实际调用回执需一致\"},{\"id\":\"R15\",\"title\":\"漂移、遗忘与回放价值\",\"measure\":\"DRIFT_REPLAY_VALUE\",\"consumer\":\"AtomNetRuntimeR30\",\"verification\":\"无回放/固定回放对照；漂移不等真实可预测，也不自动重置资格\"},{\"id\":\"R16\",\"title\":\"研究探索预算与有效产出\",\"measure\":\"RESEARCH_BUDGET\",\"consumer\":\"ResearchPoolR27\",\"verification\":\"同预算调度对照，prepared重试不重复计产出；保留探索份额\"},{\"id\":\"R17\",\"title\":\"失败机制记忆与重复消耗\",\"measure\":\"FAILED_MECHANISM_MEMORY\",\"consumer\":\"EvolutionLoopR27\",\"verification\":\"旧冠军/保护族不被误删；同样反例使重复CPU减少\"},{\"id\":\"R18\",\"title\":\"研究处方到主链效果全链\",\"measure\":\"END_TO_END_RECEIPTS\",\"consumer\":\"DecisionGateEngine\",\"verification\":\"直接研究→REAL、借旧证书、缺结算仍说盈利均失败；无自然资产则0\"}]";
    // ---------------------------------------------------------------- R31-B11-C02
    /** Facts of one object: null means the source is unknown, distinct from an observed false/zero. */
    public static final class ObjectFactsR31 {
        public final String id,kind,card;public final Boolean implemented,running,committed,frameHasValues,consumed,advantage;public final boolean consumerApplicable;
        public ObjectFactsR31(String id,String kind,String card,Boolean implemented,Boolean running,Boolean committed,Boolean frameHasValues,Boolean consumed,Boolean advantage,boolean consumerApplicable){this.id=id;this.kind=kind;this.card=card;this.implemented=implemented;this.running=running;this.committed=committed;this.frameHasValues=frameHasValues;this.consumed=consumed;this.advantage=advantage;this.consumerApplicable=consumerApplicable;}
    }
    static String layer(Boolean v,String yes,String no){return v==null?"UNKNOWN":v?yes:no;}
    /** Six layers: DEFINED, IMPLEMENTED, RAN, PRODUCED, CONSUMED, EFFECTIVE. RUNNING without a commit is not produced,
     * a frame without values is EMPTY, consumed without an advantage is not effective; a consumer that does not apply is N/A. */
    public static Map<String,Object> layersR31(ObjectFactsR31 f){
        Map<String,Object> m=new LinkedHashMap<>();m.put("id",f.id);m.put("kind",f.kind);m.put("defined","YES");
        m.put("implemented",layer(f.implemented,"YES","NO"));
        m.put("ran",Boolean.TRUE.equals(f.committed)?"COMMITTED":Boolean.TRUE.equals(f.running)?"RUNNING_NO_COMMIT":f.running==null?"UNKNOWN":"NOT_RUN");
        m.put("produced",!Boolean.TRUE.equals(f.committed)?(f.committed==null?"UNKNOWN":"NO"):layer(f.frameHasValues,"VALUES","EMPTY"));
        m.put("consumed",!f.consumerApplicable?"NOT_APPLICABLE":layer(f.consumed,"YES","NO"));
        m.put("effective",!f.consumerApplicable?"NOT_APPLICABLE":f.consumed==null?"UNKNOWN":!f.consumed?"NOT_CONSUMED":layer(f.advantage,"YES","NO_MEASURED_ADVANTAGE"));
        boolean pass="YES".equals(m.get("implemented"))&&"COMMITTED".equals(m.get("ran"))&&"VALUES".equals(m.get("produced"))&&(!f.consumerApplicable||"YES".equals(m.get("effective")));
        m.put("status",pass?"PASS":"NOT_PASS");m.put("card",f.card);
        m.put("nextAction",pass?null:"SEE_CARD:"+f.card);return m;
    }
    /** Every chart, matrix and capability as its own entry (never only a total). Facts not supplied stay UNKNOWN. */
    public static List<Map<String,Object>> objectEntriesR31(Map<String,ObjectFactsR31> known){
        List<Map<String,Object>> out=new ArrayList<>();
        for(com.ethk3.novaonepro.ChartRegistryR31.Entry e:com.ethk3.novaonepro.ChartRegistryR31.all())out.add(layersR31(known.getOrDefault("CHART:"+e.id,new ObjectFactsR31("CHART:"+e.id,"CHART",e.group==com.ethk3.novaonepro.ChartRegistryR31.Group.RESEARCH?"R31-B08-C04":"R31-B09-C01",null,null,null,null,null,null,!"FORMAL_READ_ONLY".equals(e.consumerKind)))));
        for(MatrixRegistryR30.Definition d:MatrixRegistryR30.all())out.add(layersR31(known.getOrDefault("MATRIX:"+d.id,new ObjectFactsR31("MATRIX:"+d.id,"MATRIX","R31-B08-C01",null,null,null,null,null,null,true))));
        for(CapabilityRegistryR30.Definition d:CapabilityRegistryR30.all())out.add(layersR31(known.getOrDefault("CAPABILITY:"+d.id,new ObjectFactsR31("CAPABILITY:"+d.id,"CAPABILITY:"+d.kind,"R31-B07-C01",d.implemented,null,null,null,null,null,true))));
        return Collections.unmodifiableList(out);
    }
    /** Diagnostic rules cover known failure modes only; their coverage never claims every defect was found. */
    public static final String DIAGNOSIS_SCOPE_R31="RULE_COVERAGE_IS_NOT_DEFECT_COMPLETENESS";
}
