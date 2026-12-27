package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;

/** Read-only, bounded original-receipt validation. Never writes receipts or authorizes REAL.
 * BORN receipts and non-BORN actions retain separate denominators. A retained receipt is
 * evidence of its original transaction, not proof of a current object state or quality. */
final class ReportResearchConsumptionR343 {
    private ReportResearchConsumptionR343() {}
    static final int MAX_ROWS=512, MAX_CELL_CHARS=262144, MAX_TOTAL_CHARS=2*1024*1024;
    static Map<String,Object> map(){return new LinkedHashMap<>();}
    @SuppressWarnings("unchecked") static Map<String,Object> object(Object value){
        if(!(value instanceof Map))throw new IllegalArgumentException("RECEIPT_OBJECT");
        return (Map<String,Object>)value;
    }
    static String str(Map<?,?> m,String key){Object v=m.get(key);if(!(v instanceof String)||((String)v).isEmpty())throw new IllegalArgumentException("RECEIPT_STRING:"+key);return (String)v;}
    static long num(Map<?,?> m,String key){
        Object v=m.get(key);if(v instanceof Byte||v instanceof Short||v instanceof Integer||v instanceof Long)return ((Number)v).longValue();
        if(v instanceof Float||v instanceof Double){double d=((Number)v).doubleValue();
            if(Double.isFinite(d)&&d>=-0x1.0p63&&d<0x1.0p63&&d==Math.rint(d))return (long)d;}
        throw new IllegalArgumentException("RECEIPT_EXACT_INTEGER:"+key);
    }
    static void require(boolean ok,String code){if(!ok)throw new IllegalArgumentException(code);}
    static String reason(RuntimeException error){String text=error.getClass().getSimpleName()+":"+error.getMessage();return text.length()<=512?text:text.substring(0,512);}
    static Map<String,Object> json(Map<?,?> row,String key){return object(JsonR27.parse(str(row,key)));}
    static void equal(Object a,Object b,String code){require(Objects.equals(a,b),code);}
    static String bounded(String expression,String alias){return "CASE WHEN length("+expression+")<="+MAX_CELL_CHARS+" THEN "+expression+" ELSE NULL END AS "+alias;}
    static String viewKeys(){
        // The nested projection bounds the value before CursorWindow sees it, even with malformed source rows.
        return "(SELECT group_concat(bounded_key,'|') FROM (SELECT DISTINCT CASE WHEN length(v.measure_key)<=96 THEN v.measure_key ELSE '#OVERSIZE_VIEW_KEY#' END AS bounded_key"
            +" FROM r30r1_research_measure v WHERE v.run_id=r.run_id AND (v.measure_key GLOB 'R[0-9][0-9]' OR v.measure_key LIKE 'MATRIX:%')"
            +" ORDER BY bounded_key LIMIT 65)) AS original_views";
    }
    static boolean viewKeysPartial(Map<?,?> row){Object raw=row.get("original_views");if(!(raw instanceof String))return false;
        String keys=(String)raw;return keys.contains("#OVERSIZE_VIEW_KEY#")||keys.split("\\|",-1).length>64;}

    static String oversize(String... columns){List<String> parts=new ArrayList<>();for(String c:columns)parts.add("coalesce(length("+c+"),0)>"+MAX_CELL_CHARS);return "("+String.join(" OR ",parts)+") AS oversized";}

    private static final String BORN_BASE="SELECT m.run_id AS run,"+bounded("m.payload_json","payload")
        +",r.source_commit AS source,r.dataset_hash AS dataset,r.source_revision AS revision,r.role AS role,"
        +bounded("r.summary_json","original")+",c.proposal_id AS proposal,c.child_policy_hash AS child,c.source_generation AS generation,"
        +"c.consumer_version AS consumer,c.receipt_hash AS receipt,c.consumed_at AS consumed_at,p.state AS proposal_state,"
        +bounded("p.payload_json","proposal_payload")+",p.payload_hash AS proposal_hash,"
        +bounded("s.spec_json","policy_spec")+",s.dataset_hash AS policy_dataset,s.birth_generation AS policy_generation,"
        +"(SELECT x.payload_json FROM r30r1_research_measure x WHERE x.run_id=r.run_id AND x.measure_key='R06' AND x.kind='COMPONENT_VIEW_LINK'"
        +" AND x.block_id='RETRAIN_REMOVED' AND x.parent_hash=r.policy_hash AND x.from_ordinal=r.from_ordinal AND x.to_ordinal=r.through_ordinal"
        +" AND x.evaluated_calendar_issues=0 AND x.mean_gain IS NULL AND x.lower95 IS NULL AND x.upper95 IS NULL AND length(x.payload_json)<4096) AS arm_address,"
        +"z.measure_key AS arm_path,z.evaluated_calendar_issues AS arm_n,z.mean_gain AS arm_mean,z.lower95 AS arm_lo,z.upper95 AS arm_hi,"
        +"r.contract_hash AS arm_contract,"+bounded("pr.spec_json","arm_parent")+","
        +viewKeys()+","+oversize("m.payload_json","r.summary_json","p.payload_json","s.spec_json")
        +" FROM r30r1_research_measure m JOIN r30r1_analysis_run r ON r.run_id=m.run_id"
        +" LEFT JOIN r30r1_consume c ON m.measure_key='CONSUMED_BY:'||c.proposal_id AND m.parent_hash=c.child_policy_hash"
        +" LEFT JOIN r30r1_proposal p ON p.proposal_id=c.proposal_id"
        +" LEFT JOIN r27_policy s ON s.policy_hash=c.child_policy_hash"
        +" LEFT JOIN r30r1_research_measure z ON z.run_id=r.run_id AND z.parent_hash=r.policy_hash"
        +" AND z.kind='ATOM_PAIRED_GAIN' AND z.block_id='REGISTERED_CALENDAR_BLOCKS' AND length(z.measure_key)<256"
        +" AND z.from_ordinal=r.from_ordinal AND z.to_ordinal=r.through_ordinal AND z.payload_json=r.summary_json"
        +" AND z.measure_key=(SELECT CASE WHEN count(*)=1 THEN min(y.measure_key) END FROM r30r1_research_measure y WHERE y.run_id=r.run_id AND y.kind='ATOM_PAIRED_GAIN')"
        +" LEFT JOIN r27_policy pr ON pr.policy_hash=z.parent_hash AND pr.dataset_hash=r.dataset_hash"
        +" WHERE m.kind='RESEARCH_SOURCE_CONSUMPTION' AND r.source_commit=? AND r.status='COMMITTED'";
    static final String BORN_SQL=BORN_BASE+" ORDER BY r.recorded_at DESC,m.run_id,m.measure_key LIMIT "+(MAX_ROWS+1);
    static final String ACTION_SQL="SELECT a.consume_key AS action_key,a.source_run AS run,a.view_id AS view,a.action_kind AS kind,"
        +"a.role AS role,a.dataset_hash AS dataset,a.source_revision AS revision,a.source_commit AS source,a.source_abi AS abi,"
        +"a.input_hash AS input,a.product_hash AS product,a.before_hash AS before_hash,a.after_hash AS after_hash,"
        +"a.object_key AS object_key,a.action_budget AS budget,a.action_ordinal AS decision_ordinal,a.latest_label_ordinal AS latest_label,"
        +bounded("a.applied_json","applied")+",a.applied_at AS applied_at,"+bounded("r.summary_json","original")+","+viewKeys()+","
        +oversize("a.applied_json","r.summary_json")
        +" FROM r33_research_applied a JOIN r30r1_analysis_run r ON r.run_id=a.source_run AND r.source_commit=a.source_commit"
        +" AND r.dataset_hash=a.dataset_hash AND r.source_revision=a.source_revision AND r.role=a.role"
        +" WHERE a.source_commit=? AND r.status='COMMITTED' ORDER BY a.applied_at DESC,a.consume_key LIMIT "+(MAX_ROWS+1);

    static Map<String,Object> capture(SQLiteDatabase db){
        return capture(db,null);
    }
    static Map<String,Object> capture(SQLiteDatabase db,FrameConsumptionR35 displays){
        Map<String,Object> out=map();out.put("schema","R343_CURRENT_SOURCE_ORIGINAL_CONSUMPTION_1");out.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
        out.put("scope","CURRENT_SOURCE_RETAINED_ORIGINAL_RECEIPTS; BORN_AND_NON_BORN_SEPARATE; NO_EFFECTIVENESS_OR_REAL_AUTHORITY");
        out.put("maximumRowsPerKind",MAX_ROWS);out.put("maximumCellChars",MAX_CELL_CHARS);out.put("maximumTotalCharsPerKind",MAX_TOTAL_CHARS);
        out.put("born",read(db,true,displays));out.put("nonBorn",read(db,false,displays));
        Map<String,Object> windows=map();
        for(String view:new String[]{GrantR24.CHART,GrantR24.MATRIX})
            windows.put(view,GrantWindowR24.recent(db,null,view,6));
        out.put("budgetExecutionWindows",windows);
        return out;
    }
    private static Map<String,Object> readRow(Cursor c){
        Map<String,Object> row=map();
        for(int i=0;i<c.getColumnCount();i++){
            String key=c.getColumnName(i);
            Object value=c.isNull(i)?null:c.getType(i)==Cursor.FIELD_TYPE_INTEGER?c.getLong(i):c.getString(i);
            if(!c.isNull(i)&&("arm_mean".equals(key)||"arm_lo".equals(key)||"arm_hi".equals(key)))value=c.getDouble(i);
            row.put(key,value);
        }
        return row;
    }
    static Map<String,Object> originalUse(SQLiteDatabase db,String run,String view,String child){
        boolean one=child!=null;
        try(Cursor c=db.rawQuery(BORN_BASE+" AND m.run_id=? "+(one?"AND m.parent_hash=? ":"")+"LIMIT 2",
                one?new String[]{BuildConfig.SOURCE_COMMIT_R26,run,child}:new String[]{BuildConfig.SOURCE_COMMIT_R26,run})){
            if(!c.moveToFirst())return null;
            Map<String,Object> row=readRow(c);
            require(!c.moveToNext()&&num(row,"oversized")==0&&!viewKeysPartial(row),"AMBIGUOUS_CONSUMPTION");
            equal(view,validateBorn(row),"ORIGINAL_USE");
            if("R17".equals(view))MemoryProofR24.audit(db,row);
            else if("R05".equals(view))FailureReceiptR24.audit(db,row);
            else if("R07".equals(view))MoleculeProofR24.audit(db,row);
            else if("R13".equals(view))ActChangeR24.audit(db,row,view);
            else throw new IllegalArgumentException("UNSUPPORTED_RECEIPT");
            return row;
        }
    }
    static Map<String,Object> armReceipt(SQLiteDatabase db,String run,String proposal){
        try(Cursor c=db.rawQuery(BORN_BASE+" AND m.run_id=? AND c.proposal_id=? LIMIT 2",
                new String[]{BuildConfig.SOURCE_COMMIT_R26,run,proposal})){
            require(c.moveToFirst(),"R06_RECEIPT_ABSENT");
            Map<String,Object> row=readRow(c);
            require(!c.moveToNext()&&num(row,"oversized")==0&&!viewKeysPartial(row),"R06_RECEIPT_UNAVAILABLE");
            equal("R06",validateBorn(row),"R06_RECEIPT");
            return row;
        }
    }
    static Map<String,Object> read(SQLiteDatabase db,boolean born){
        return read(db,born,null);
    }
    private static Map<String,Object> read(SQLiteDatabase db,boolean born,FrameConsumptionR35 displays){
        MatrixUseR24.Counts matrix=new MatrixUseR24.Counts();
        Map<String,Object> out=map();Map<String,Long> counts=new LinkedHashMap<>();
        for(ResearchGraphSpecsR30R1.Spec view:ResearchGraphSpecsR30R1.ALL)counts.put(view.id,0L);
        for(MatrixRegistryR30.Definition table:MatrixRegistryR30.all())
            if("R930".equals(table.namespace))counts.put("MATRIX:"+table.kind,0L);
        Map<String,Long> actions=new LinkedHashMap<>();
        StudyOutcomeR24.Summary training=new StudyOutcomeR24.Summary();
        training.byView.putAll(counts);
        int scanned=0,invalid=0,oversized=0,chars=0,otherBorn=0;boolean complete=true;Set<String> seen=new HashSet<>();List<Object> errors=new ArrayList<>();
        try(Cursor c=db.rawQuery(born?BORN_SQL:ACTION_SQL,new String[]{BuildConfig.SOURCE_COMMIT_R26})){
            while(c.moveToNext()){
                if(scanned==MAX_ROWS){complete=false;out.put("limitReason","ROW_BOUND");break;}
                scanned++;Map<String,Object> row=readRow(c);
                for(Object value:row.values())if(value instanceof String)chars+=((String)value).length();
                if(chars>MAX_TOTAL_CHARS){complete=false;out.put("limitReason","CHAR_BOUND");break;}
                if(num(row,"oversized")!=0||viewKeysPartial(row)){oversized++;complete=false;continue;}
                try{
                    // Typed generation-rule receipts have their own owner and no R01-R18 source-view contract.
                    // Retain their raw count separately; never attribute them to an arbitrary chart.
                    if(born&&json(row,"payload").containsKey("typedRule")){otherBorn++;continue;}
                    String view=born?validateBorn(row):validateAction(row);
                    if(born)ActChangeR24.audit(db,row,view);
                    if(born&&FailureReceiptR24.VIEW.equals(view))FailureReceiptR24.audit(db,row);
                    if(born&&MoleculeProofR24.VIEW.equals(view))MoleculeProofR24.audit(db,row);
                    if(born&&MemoryProofR24.VIEW.equals(view))MemoryProofR24.audit(db,row);
                    if(!born&&GrantR24.source(view))BudgetAuditR24.verifyAction(db,row);
                    if(born&&view.startsWith("MATRIX:")){
                        try{matrix.add(db,row,view);}catch(RuntimeException unknown){matrix.unresolved++;throw unknown;}
                    }
                    String key=born?str(object(json(row,"payload").get("resultContractR31")),"consumeKey"):str(row,"action_key");
                    if(seen.add(key)){
                        counts.put(view,counts.getOrDefault(view,0L)+1L);
                        Map<?,?> development=born?training.add(db,view,row):null;
                        if(!born&&GrantR24.source(view))actions.put(key,num(row,"applied_at"));
                        if(displays!=null)displays.record(view,row,born,development);
                    }
                }catch(RuntimeException rejected){invalid++;if(errors.size()<8){Map<String,Object> e=map();e.put("run",row.get("run"));e.put("reason",reason(rejected));errors.add(e);}}
            }
            out.put("status",complete?(invalid==0?"READ_OK":"INVALID_OR_UNVALIDATED_RECEIPTS_PRESENT"):"PARTIAL_VALIDATION");
        }catch(RuntimeException unavailable){complete=false;out.put("status","UNKNOWN_SOURCE_UNAVAILABLE");out.put("reason",reason(unavailable));}
        out.put("complete",complete);out.put("scannedRows",scanned);out.put("invalidOrUnvalidatedRows",invalid);out.put("oversizedRows",oversized);out.put("rejections",errors);
        if(born){matrix.finish(db,out);training.finish(db,out,complete&&invalid==0);}
        else out.put("verifiedGrantActionsR35",actions);
        out.put("validatedReceiptLowerBoundsByView",counts);out.put("exactValidatedReceiptsByView",complete?counts:null);
        out.put("unvalidatedTypedRuleRowsOutsideChartViews",otherBorn);out.put("qualityEffective",null);out.put("originalExecutionReplayed",false);return out;
    }
    static Map<String,Object> contract(Map<String,Object> row){
        equal(BuildConfig.SOURCE_COMMIT_R26,row.get("source"),"SOURCE_COMMIT");
        Map<String,Object> root=json(row,"original"),contract=object(root.get("sourceContract"));
        equal(row.get("source"),contract.get("source"),"CONTRACT_COMMIT");equal(row.get("dataset"),contract.get("dataset"),"CONTRACT_DATASET");
        require(num(row,"revision")==num(contract,"revision"),"CONTRACT_REVISION");equal(row.get("role"),contract.get("role"),"CONTRACT_ROLE");
        equal(FrozenConfirmationR30.currentSemantics(),contract.get("abi"),"CONTRACT_ABI");return contract;
    }
    static void originalView(Map<String,Object> row,String view){
        require(Arrays.asList(str(row,"original_views").split("\\|",-1)).contains(view),"ORIGINAL_VIEW_MISSING");
        require(ResearchResultContractR31.consumptionKindOf(view)!=ResearchResultContractR31.ConsumptionKind.FORMAL_READ_ONLY,"FORMAL_VIEW_READ_ONLY");
    }
    static String validateBorn(Map<String,Object> row){
        Map<String,Object> contract=contract(row),link=json(row,"payload"),typed=object(link.get("resultContractR31"));
        require(Boolean.TRUE.equals(typed.get("validated")),"BORN_TYPED_RECEIPT_UNVALIDATED");
        equal("ACTUAL_BORN_CONSUMPTION_NOT_EFFECTIVENESS",typed.get("state"),"BORN_TYPED_STATE");
        equal("ACTUAL_ORIGINAL_BORN_CHILD_SAME_TRANSACTION_NOT_QUALITY_PROOF",link.get("scope"),"BORN_SCOPE");
        String view=str(typed,"view"),proposal=str(row,"proposal"),child=str(row,"child"),consumer=str(row,"consumer");
        originalView(row,view);equal("SELECT",row.get("role"),"BORN_SELECT_ROLE");
        equal(proposal,link.get("proposalId"),"PROPOSAL_JOIN");equal(child,link.get("childPolicyHash"),"CHILD_JOIN");equal(consumer,link.get("consumer"),"CONSUMER_JOIN");
        require(num(row,"generation")==num(link,"generation"),"GENERATION_JOIN");
        String receipt=StatsR27.sha256(proposal+'|'+child+'|'+num(row,"generation")+'|'+consumer);
        equal(receipt,row.get("receipt"),"BORN_RECEIPT_HASH");equal(receipt,link.get("receiptHash"),"BORN_LINK_HASH");
        equal("CONSUMED",row.get("proposal_state"),"PROPOSAL_NOT_CONSUMED");equal(StatsR27.sha256(str(row,"proposal_payload")),row.get("proposal_hash"),"PROPOSAL_HASH");
        equal(child,json(row,"proposal_payload").get("candidateHash"),"PROPOSAL_CANDIDATE_HASH");
        PolicySpecR27 policy=PolicySpecR27.parse(str(row,"policy_spec"));equal(child,policy.policyHash(),"POLICY_HASH");
        equal(row.get("dataset"),row.get("policy_dataset"),"POLICY_DATASET");require(num(row,"generation")==num(row,"policy_generation"),"POLICY_GENERATION");
        Map<String,Object> receipts=object(typed.get("receipts"));equal(row.get("run"),receipts.get("source_run"),"SOURCE_RUN_JOIN");
        equal(StatsR27.sha256(str(row,"original")),receipts.get("product_hash"),"SOURCE_ORIGINAL_HASH");equal(contract.get("input"),receipts.get("input_hash"),"SOURCE_INPUT_HASH");
        equal(child,receipts.get("after_hash"),"AFTER_CHILD_HASH");equal(ResearchConsumptionStoreR31.VERSION+":"+consumer,receipts.get("consumer_version"),"TYPED_CONSUMER_VERSION");
        String before=str(receipts,"before_hash");equal(policy.meta!=null&&!policy.meta.parents.isEmpty()?policy.meta.parents.get(0):StatsR27.sha256("R31_ABSENT_CANDIDATE_BEFORE_BIRTH|"+child),before,"ORIGINAL_PARENT_HASH");
        equal("POSITION:"+policy.position,typed.get("target"),"TARGET_IDENTITY");equal(row.get("dataset"),typed.get("datasetHash"),"TYPED_DATASET");
        require(num(typed,"latestLabelOrdinal")==num(contract,"through"),"LABEL_ORDINAL");
        Map<String,Object> product=json(row,"proposal_payload");
        if("R06".equals(view)){
            String address=str(row,"arm_address");
            Map<String,Object> original=json(row,"original");
            equal(PolicySpecR27.parse(str(row,"arm_parent")).policyHash(),before,"ORIGINAL_ARM_PARENT");
            require(num(original,"evaluatedIssues")==num(row,"arm_n"),"ORIGINAL_ARM_SUPPORT");
            require(JsonR27.num(original.get("mean"))==JsonR27.num(row.get("arm_mean"))&&
                    JsonR27.num(original.get("lower95"))==JsonR27.num(row.get("arm_lo"))&&
                    JsonR27.num(original.get("upper95"))==JsonR27.num(row.get("arm_hi")),"ORIGINAL_ARM_INTERVAL");
            equal(product.get("componentPath"),row.get("arm_path"),"ORIGINAL_COMPONENT_MEASURE");
            equal(product.get("analysisContractHash"),row.get("arm_contract"),"ORIGINAL_ANALYSIS");
            equal(StatsR27.sha256(address),link.get("componentIndexR24"),"ORIGINAL_COMPONENT_DIGEST");
            Map<String,Object> prep=object(link.get(PruneLinkR24.KEY));
            equal(prep.get("decisionOrdinal"),typed.get("decisionOrdinal"),"ORIGINAL_DECISION");
            PruneLinkR24.verify(str(row,"run"),proposal,child,(int)num(row,"generation"),product,str(row,"original"),address,prep,policy);
        }
        if(policy.meta!=null&&policy.meta.parents.isEmpty()&&
                (product.containsKey("actionContractR31")||"R03".equals(view)||LagResearchR24.MATRIX.equals(view)))
            FirstBirthR24.verify(row,product,link,policy);
        if("R03".equals(view)||LagResearchR24.MATRIX.equals(view)){
            Object selected=LagResearchR24.verifySelected(policy,view,str(row,"run"),
                    object(product.get("actionContractR31")),str(row,"original"));
            equal(JsonR27.write(selected),JsonR27.write(typed.get("crossSelectionR24")),"LAG_SELECTED");
        }
        ResearchResultContractR31.Result result=new ResearchResultContractR31.Result(view,ResearchResultContractR31.ProductState.PRODUCED,
            str(row,"dataset"),num(row,"revision"),str(contract,"abi"),str(row,"role"),str(typed,"target"),before,num(contract,"through"),receipts);
        ResearchResultContractR31.Expect expected=new ResearchResultContractR31.Expect(str(row,"dataset"),num(row,"revision"),str(contract,"abi"),str(typed,"target"),before,num(typed,"decisionOrdinal"));
        equal(ResearchResultContractR31.validateForConsumption(result,expected,consumer,child,Collections.emptySet()),typed.get("consumeKey"),"TYPED_CONSUME_KEY");
        return view;
    }
    static String validateAction(Map<String,Object> row){
        Map<String,Object> contract=contract(row);String view=str(row,"view"),run=str(row,"run"),kind=str(row,"kind");originalView(row,view);
        require(Arrays.asList("BUDGET_APPLIED","DUPLICATE_REJECTED","REPLAY_PLAN_CREATED","MECHANISM_SKIPPED").contains(kind),"NON_BORN_ACTION_KIND");
        equal(StatsR27.sha256(str(row,"original")),row.get("product"),"ACTION_ORIGINAL_HASH");equal(StatsR27.sha256(str(row,"applied")),row.get("after_hash"),"ACTION_APPLIED_HASH");
        require(!str(row,"before_hash").equals(str(row,"after_hash"))&&num(row,"budget")>0,"ACTION_CHANGE_AND_BUDGET");
        ResearchActionPolicyR33.hash(str(row,"before_hash"));ResearchActionPolicyR33.hash(str(row,"after_hash"));
        equal(contract.get("input"),row.get("input"),"ACTION_INPUT");equal(contract.get("abi"),row.get("abi"),"ACTION_ABI");require(num(contract,"through")==num(row,"latest_label"),"ACTION_LABEL_ORDINAL");
        Map<String,Object> original=json(row,"original");equal(view.startsWith("MATRIX:")?row.get("input"):view,original.get(view.startsWith("MATRIX:")?"matrixHash":"viewId"),"ACTION_VIEW_ORIGINAL");
        equal(row.get("input"),original.get("inputHash"),"ACTION_ORIGINAL_INPUT");
        ResearchActionPolicyR33.Source source=new ResearchActionPolicyR33.Source(view,run,str(row,"dataset"),str(row,"abi"),str(row,"source"),str(row,"role"),str(row,"input"),str(row,"product"),num(row,"revision"),num(row,"latest_label"),num(contract,"available"));
        source.requireAction(str(row,"dataset"),num(row,"revision"),FrozenConfirmationR30.currentSemantics(),BuildConfig.SOURCE_COMMIT_R26,num(row,"decision_ordinal"),num(row,"applied_at"));
        equal(StatsR27.sha256("R33_ACTION1|"+run+'|'+view+'|'+kind+'|'+str(row,"object_key")+'|'+str(row,"after_hash")),row.get("action_key"),"ACTION_KEY");return view;
    }
    static Map<String,Object> view(Map<String,Object> data,String id){
        Object lifecycle=data.get("lifecycleEvidenceR31");if(!(lifecycle instanceof Map))return map();
        Object receipt=((Map<?,?>)lifecycle).get("researchConsumptionR343");if(!(receipt instanceof Map))return map();
        Object value=((Map<?,?>)receipt).get("value");if(!(value instanceof Map))return map();Map<String,Object> out=map();
        for(String kind:new String[]{"born","nonBorn"}){
            Object raw=((Map<?,?>)value).get(kind);if(!(raw instanceof Map))continue;Map<?,?> section=(Map<?,?>)raw;
            Object exact=section.get("exactValidatedReceiptsByView"),lower=section.get("validatedReceiptLowerBoundsByView");
            out.put(kind+"Exact",exact instanceof Map?((Map<?,?>)exact).get(id):null);out.put(kind+"LowerBound",lower instanceof Map?((Map<?,?>)lower).get(id):null);
            out.put(kind+"Complete",section.get("complete"));out.put(kind+"Status",section.get("status"));
        }
        Object windows=((Map<?,?>)value).get("budgetExecutionWindows");
        if(ResearchActionPolicyR33.READ_ONLY.contains(id))out.put("readOnlyR35",true);
        if(GrantR24.source(id)){
            out.put("requiresExecutionR35",true);
            Object window=windows instanceof Map?((Map<?,?>)windows).get(id):null;
            out.put("budgetExecutionWindows",window);
            var nonBorn=((Map<?,?>)value).get("nonBorn");
            if(nonBorn instanceof Map&&window instanceof Map)
                joinWork(id,out,(Map<?,?>)nonBorn,(Map<?,?>)window,null);
        }
        out.put("sourceScope",((Map<?,?>)receipt).get("sourceScope"));out.put("readStartedAt",((Map<?,?>)receipt).get("readStartedAt"));
        out.put("projectionSha256",((Map<?,?>)receipt).get("originalProjectionSha256"));return out;
    }
    static void joinWork(String id,Map<String,Object> out,Map<?,?> section,Map<?,?> source,String requiredRun){
        Object accepted=section.get("verifiedGrantActionsR35"),rows=source.get("windows");
        if(!(accepted instanceof Map)||!(rows instanceof List)||!"RECENT_ORIGINAL_WINDOWS".equals(source.get("status")))return;
        boolean complete=Boolean.FALSE.equals(source.get("hasEarlier"))&&"READ_OK".equals(section.get("status"));
        for(Object item:(List<?>)rows){
            if(!(item instanceof Map)){complete=false;continue;}
            Map<?,?> window=(Map<?,?>)item;
            if(!id.equals(window.get("sourceView"))||window.get("changed")==null){complete=false;continue;}
            if("PARTIAL_READ".equals(window.get("status")))complete=false;
            if(requiredRun!=null&&!requiredRun.equals(window.get("sourceRun")))continue;
            String action=(String)window.get("action");
            if(action==null)continue;
            Object applied=((Map<?,?>)accepted).get(action);
            if(!(applied instanceof Number)){complete=false;continue;}
            Object link=window.get("workReceiptR35");
            if(!(link instanceof Map))continue;
            Map<?,?> proof=(Map<?,?>)link;
            if(action.equals(proof.get("action"))&&id.equals(proof.get("view"))
                    &&Objects.equals(window.get("sourceRun"),proof.get("run"))
                    &&Objects.equals(window.get("budgetVersion"),proof.get("version"))
                    &&Objects.equals(window.get("task"),proof.get("task"))
                    &&Objects.equals(window.get("session"),proof.get("session"))
                    &&num(window,"requestedMs")==num(proof,"grantedMs")
                    &&num(proof,"cpuNs")>0&&num(proof,"units")>0
                    &&num(proof,"executed")>=((Number)applied).longValue()){
                out.put("verifiedWorkR35",proof);
                out.put("executionStateR35","VERIFIED_WORK");
                return;
            }
            complete=false;
        }
        out.put("executionStateR35",complete?"NO_VERIFIED_WORK":"INCOMPLETE_WINDOW");
    }
    static Boolean consumed(Map<String,Object> evidence){
        if(Boolean.TRUE.equals(evidence.get("readOnlyR35")))return null;
        if(Boolean.TRUE.equals(evidence.get("requiresExecutionR35"))){
            if("VERIFIED_WORK".equals(evidence.get("executionStateR35"))&&evidence.get("verifiedWorkR35") instanceof Map)
                return Boolean.TRUE;
            return "NO_VERIFIED_WORK".equals(evidence.get("executionStateR35"))?Boolean.FALSE:null;
        }
        for(String key:new String[]{"bornLowerBound","nonBornLowerBound"}){Object n=evidence.get(key);if(n instanceof Number&&((Number)n).longValue()>0)return Boolean.TRUE;}
        return Boolean.TRUE.equals(evidence.get("bornComplete"))&&Boolean.TRUE.equals(evidence.get("nonBornComplete"))?Boolean.FALSE:null;
    }
}
