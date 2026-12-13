package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import java.util.concurrent.CancellationException;

/** Recompute the visible projection from the immutable measurement, independently of the cache. */
public final class VisualProofR24 {
    private VisualProofR24(){}
    private static void require(boolean valid,String reason){
        if(!valid)throw new IllegalStateException("RESEARCH_PROJECTION_"+reason);
    }
    static String scope(String role){
        return "SELECT".equals(role)?"ORIGINAL_SELECT_RESEARCH_WINDOW":
                "TRAIN".equals(role)?"ORIGINAL_FIXED_TRAIN_PROBE_WINDOW":
                        "INPUT_CONTEXT_ONLY_FORMAL_RECORDS_HAVE_THEIR_OWN_ORIGINAL_BOUNDARIES_NO_FORMAL_SCORE_DENOMINATOR_INFERRED";
    }
    public static ResearchOriginalR335 verify(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec,
            String frameId,String payload,String hash,String run,String producer,String dataset,
            String role,String input,CancellationSignal cancel){
        if(cancel!=null)cancel.throwIfCanceled();
        require(payload!=null&&payload.length()<=ResearchFrameBoundR30R1.MAX_BYTES&&
                payload.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=ResearchFrameBoundR30R1.MAX_BYTES,"SIZE");
        require(StatsR27.sha256(payload).equals(hash)&&hash.equals(frameId),"FRAME_ID");
        ResearchOriginalR335 original=ResearchOriginalR335.readForDisplay(db,run,producer,cancel);
        boolean component="R06".equals(spec.id);
        String key=component?(String)original.fields.get("componentPath"):spec.id;
        String kind=component?"ATOM_PAIRED_GAIN":spec.measure;
        String block=component?"REGISTERED_CALENDAR_BLOCKS":"PREDECLARED_RESEARCH_OR_READONLY_FORMAL_SCOPE";
        String sql="SELECT r.policy_hash,r.from_ordinal,r.through_ordinal,r.source_revision,r.recorded_at,"+
                "m.evaluated_calendar_issues,m.mean_gain,m.lower95,m.upper95"+
                " FROM r30r1_analysis_run r JOIN r30r1_research_measure m ON m.run_id=r.run_id "+
                "AND m.payload_json=r.summary_json AND m.parent_hash=r.policy_hash "+
                "AND m.from_ordinal=r.from_ordinal AND m.to_ordinal=r.through_ordinal "+
                "WHERE r.run_id=? AND r.status='COMMITTED' AND r.source_commit=? AND r.dataset_hash=? "+
                "AND r.role=? AND r.contract_hash=? AND m.measure_key=? AND m.kind=? AND m.block_id=?";
        ResearchContractR30R1 contract=PairedReplayRunnerR30R1.contractParse(PruneLinkR24.map(original.fields.get("sourceContract")));
        require(dataset.equals(contract.datasetHash)&&producer.equals(contract.sourceCommit)&&role.equals(contract.role.name()),"OWNER");
        Map<String,Object> expected,machine=null;
        try(Cursor c=db.rawQuery(sql,new String[]{run,producer,dataset,role,input,key,kind,block},cancel)){
            require(c.moveToFirst(),"MISSING_MEASURE");
            require(contract.policyHash.equals(c.getString(0))&&contract.fromOrdinal==c.getLong(1)&&
                    contract.throughOrdinal==c.getLong(2)&&contract.sourceRevision==c.getLong(3),"CONTRACT");
            if(component){
                expected=component(c,run,input,contract,original.fields,cancel);
            }else{
                require(spec.id.equals(original.fields.get("viewId"))&&input.equals(original.frameHash)
                        &&input.equals(original.fields.get("inputHash")),"MACHINE_INPUT");
                Map<String,Object> frame=new LinkedHashMap<>(original.displayR24);
                require(spec.id.equals(frame.get("viewId"))&&role.equals(frame.get("role"))
                        &&dataset.equals(frame.get("datasetHash")),"WINDOW");
                if(BuildConfig.SOURCE_COMMIT_R26.equals(producer)){
                    require(run.equals(StatsR27.sha256(ResearchObservatoryR30R1.VERSION+"|R335|"+spec.id+'|'+
                            contract.sourceRevision+'|'+input+'|'+producer)),"RUN_ID");
                    require(c.getLong(5)==ResearchDenominatorR24.required(frame),"DENOMINATOR");
                }
                frame.put("windowScope",scope(role));frame.put("runId",run);frame.put("originalMachineFrameSha256",input);
                frame.put("machineMeasure",spec.measure);frame.put("computationNs",original.fields.get("computationNs"));
                machine=frame;
                expected=ResearchFrameBoundR30R1.project(frame);
            }
            require(!c.moveToNext(),"DUPLICATE_MEASURE");
        }
        if(cancel!=null)cancel.throwIfCanceled();
        String actual=JsonR27.write(expected);
        if(!actual.equals(payload)){
            require(!BuildConfig.SOURCE_COMMIT_R26.equals(producer)&&!component,"RECOMPUTED_VALUE");
            // An archived projection may have fewer display metadata fields. Only accept
            // the old representation when its complete visible point set still agrees.
            Map<?,?> previous=PruneLinkR24.map(JsonR27.parse(payload));
            if(!JsonR27.write(previous.get("points")).equals(JsonR27.write(expected.get("points")))){
                original.expandedArchive=expected;
                expected=ResearchFrameBoundR30R1.project(machine,true);
            }
            for(String name:new String[]{"points","edges","matrixRows","matrixColumns","series",
                    "viewId","datasetHash","role","runId","fromOrdinal","throughOrdinal","reason","status"}){
                require(JsonR27.write(expected.get(name)).equals(JsonR27.write(previous.get(name))),"LEGACY_"+name);
            }
            for(Object name:previous.keySet())if(expected.containsKey(name))
                require(JsonR27.write(expected.get(name)).equals(JsonR27.write(previous.get(name))),"LEGACY_FIELD");
        }
        return original;
    }

    private static Map<String,Object> component(Cursor cursor,String run,String analysis,ResearchContractR30R1 contract,
            Map<String,Object> details,CancellationSignal signal){
        String path=(String)details.get("componentPath");
        require(path!=null&&run.equals(PruneLinkR24.id(contract,analysis,path)),"COMPONENT_ID");
        Map<String,Object> result=new LinkedHashMap<>(details);
        if(details.containsKey("checkpoint")){
            // A paired runner replaces the original summary with raw arm observations.
            // Rebuild even the excluded tails and the block counts from those rows.
            require(run.equals(details.get("runId"))&&PruneLinkR24.PROTOCOL.equals(details.get("protocol")),"RUN_PROTOCOL");
            Map<String,Object> state=PruneLinkR24.decode(PruneLinkR24.text(details,"checkpoint"));
            Object digest=state.remove("stateHash");
            require(PairedReplayRunnerR30R1.VERSION.equals(state.get("version"))&&
                    StatsR27.sha256(JsonR27.write(state)).equals(digest)&&
                    (state.get("protocol")==null||PruneLinkR24.PROTOCOL.equals(state.get("protocol"))),"CHECKPOINT");
            PruneLinkR24.exact(state.get("contract"),details.get("sourceContract"),"CHECKPOINT_CONTRACT");
            String without=PolicySpecR27.parse(PruneLinkR24.text(state,"without")).policyHash();
            require(path.equals(state.get("path"))&&contract.policyHash.equals(PolicySpecR27.parse(
                    PruneLinkR24.text(state,"parent")).policyHash())&&without.equals(details.get("counterfactualHash")),"ARMS");
            long block=PruneLinkR24.value(state,"blockPeriods");
            require(block>0&&block<=10000&&contract.throughOrdinal-contract.fromOrdinal<=1000000,"CALENDAR_BOUND");
            ResearchGainR30R1.Loss loss="selector".equals(path)?ResearchGainR30R1.Loss.OPPORTUNITY_K3_UTILITY_LOSS:
                    ResearchGainR30R1.Loss.MULTICLASS_BRIER_HALF;
            ResearchGainR30R1 gain=new ResearchGainR30R1(contract.fromOrdinal,contract.throughOrdinal,(int)block,4,200,loss);
            long previous=-1;
            List<?> rows=(List<?>)state.get("observations");
            require(rows.size()<=10000,"ROWS");
            for(Object row:rows){
                if(signal!=null)signal.throwIfCanceled();
                List<?> x=(List<?>)row;
                long ordinal=((Number)x.get(0)).longValue();
                require(x.size()==3&&previous<ordinal&&ordinal==JsonR27.num(x.get(0)),"CALENDAR_ORDER");
                gain.add(ordinal,JsonR27.num(x.get(1)),JsonR27.num(x.get(2)));
                previous=ordinal;
            }
            ResearchGainR30R1.Estimate e=gain.estimate();
            require(analysis.equals(e.analysisContractHash)&&Boolean.valueOf(e.supported()).equals(details.get("supported")),"ESTIMATE");
            PruneLinkR24.exact(gain.blocks(),details.get("blocks"),"BLOCKS");
            result=ResearchStoreR30R1.componentSummaryR24(contract,e,path,without);
            for(String key:result.keySet())if(details.containsKey(key))
                PruneLinkR24.exact(result.get(key),details.get(key),"OBSERVATION_"+key);
        }
        require(((Number)result.get("evaluatedIssues")).longValue()==cursor.getLong(5),"COMPONENT_SUPPORT");
        int at=6;
        for(String name:new String[]{"mean","lower95","upper95"}){
            Object v=result.get(name);
            require(v==null?cursor.isNull(at):!cursor.isNull(at)&&v instanceof Number&&
                    ((Number)v).doubleValue()==cursor.getDouble(at),"COMPONENT_"+name);
            at++;
        }
        String action,reason;
        if(result.get("lower95")==null||result.get("upper95")==null
                ||((Number)result.get("missingIssues")).longValue()>0
                ||((Number)result.get("incompleteFullBlocks")).longValue()>0){
            action="NONE";reason="INSUFFICIENT_OR_INCOMPLETE_PAIRED_RESEARCH";
        }else if(((Number)result.get("upper95")).doubleValue()<0){
            action="PRUNE_COMPONENT";reason="COMPONENT_HARMFUL_IN_REGISTERED_RESEARCH_BLOCKS";
        }else if(((Number)result.get("lower95")).doubleValue()>0){
            action="KEEP_FOR_CONFIRMATION";reason="RESEARCH_GAIN_ONLY_REQUIRES_NEW_INDEPENDENT_CONFIRMATION";
        }else{
            action="NONE";reason="PAIRED_RESEARCH_INTERVAL_CONTAINS_ZERO";
        }
        String proposal=StatsR27.sha256(contract.key("PAIRED_COMPONENT_ADVICE_V1|"+analysis)+'|'+path+'|'+action);
        result.put("viewId","R06");result.put("runId",run);result.put("role",contract.role.name());
        result.put("parentHash",contract.policyHash);result.put("componentPath",path);result.put("proposalId",proposal);
        result.put("advice",action);result.put("reason",reason);result.put("researchOnly",true);
        return result;
    }

    // The component analysis has no generic scheduling head. When a student cursor
    // exists, only the matching dataset can occupy its current slot.
    public static String student(SQLiteDatabase db,CancellationSignal signal){
        try(Cursor q=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='r27_evolution_cursor'",null,signal)){
            if(!q.moveToFirst())return null;
        }
        try(Cursor q=db.rawQuery("SELECT dataset_hash FROM r27_evolution_cursor WHERE loop=?",new String[]{RuntimeR27.LOOP},signal)){
            return q.moveToFirst()?q.getString(0):null;
        }
    }

    public static String componentFrame(SQLiteDatabase db,String student,CancellationSignal signal){
        String sql="SELECT c.frame_id FROM r30r1_chart_cache c JOIN r30r1_analysis_run r ON r.run_id=c.run_id "+
                "WHERE c.view_id='R06' AND r.status='COMMITTED' AND r.role='SELECT' AND r.source_commit=? "+
                (student==null?"":"AND r.dataset_hash=? ")+
                "ORDER BY r.source_revision DESC,r.through_ordinal DESC,r.recorded_at DESC,r.run_id,c.frame_id LIMIT 1";
        String current=BuildConfig.SOURCE_COMMIT_R26;
        try(Cursor c=db.rawQuery(sql,student==null?new String[]{current}:new String[]{current,student},signal)){
            return c.moveToFirst()?c.getString(0):null;
        }
    }

    public static boolean direct(String id){
        return "R11".equals(id)||"R14".equals(id)||"R18".equals(id);
    }
    public static Map<String,Object> firstPage(SQLiteDatabase db,String id){
        if(!direct(id))throw new IllegalArgumentException("REQUIRES_DIRECT_RESEARCH_SOURCE");
        return new OriginalResearchR24.Reader(db,id,"","R11".equals(id)?8:3).read(0);
    }

    public static Map<String,Object> audit(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec,Map<String,Object> head){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("projectionVersion","ORIGINAL_RECOMPUTED_R24");
        out.put("verified",false);
        out.put("view",spec.id);
        try{
            if(direct(spec.id)){
                Map<String,Object> page=firstPage(db,spec.id);
                out.put("source_commit",BuildConfig.SOURCE_COMMIT_R26);
                out.put("authority","DIRECT_ORIGINAL_READER");
                for(String k:Arrays.asList("originalPageSha256","scope","role","page","pageCount","pageRows",
                        "totalRows","reason","callAttempts","pageReadBack","distinctReceiptTrades","denominator",
                        "settlementAttributionScope","naturalQuality","formalReadOnly"))
                    if(page.containsKey(k))out.put(k,page.get(k));
                out.put("sourceState",page.get("status"));
                boolean available="READY".equals(page.get("status"))||"EMPTY".equals(page.get("status"));
                out.put("verified",available);
                out.put("status",available?"DIRECT_ORIGINAL_PAGE_READ":"DIRECT_ORIGINAL_INCOMPLETE");
                return out;
            }
            boolean component="R06".equals(spec.id);
            if(!component&&(!Boolean.TRUE.equals(head.get("verified"))||head.get("source_run")==null)){
                out.put("status","NO_CURRENT_COMMITTED_RUN");return out;
            }
            String key=component?componentFrame(db,student(db,null),null):(String)head.get("source_run");
            if(key==null){out.put("status","NO_MATCHING_COMPONENT");return out;}
            String sql="SELECT c.frame_id,c.payload_hash,r.run_id,r.source_commit,r.dataset_hash,r.role,r.contract_hash,"+
                    "CASE WHEN length(CAST(c.payload_json AS BLOB))<=262144 THEN c.payload_json END,c.updated_at "+
                    "FROM r30r1_chart_cache c JOIN r30r1_analysis_run r ON c.run_id=r.run_id "+
                    "WHERE r.status='COMMITTED' AND c.view_id=? AND "+(component?"c.frame_id":"r.run_id")+
                    "=? ORDER BY c.updated_at DESC,c.frame_id LIMIT 1";
            try(Cursor c=db.rawQuery(sql,new String[]{spec.id,key})){
                if(!c.moveToFirst()){out.put("status","CURRENT_FRAME_MISSING");return out;}
                String[] names={"frame_id","payload_hash","run_id","source_commit","dataset_hash","role","inputHash"};
                for(int i=0;i<names.length;i++)out.put(names[i],c.getString(i));
                out.put("updated_at",c.getLong(8));
                require(BuildConfig.SOURCE_COMMIT_R26.equals(c.getString(3)),"SOURCE_REPLACED");
                if(!component)require(c.getString(6).equals(head.get("input_hash"))
                        &&c.getString(4).equals(head.get("dataset_hash"))&&c.getString(5).equals(head.get("role")),"HEAD_REPLACED");
                ResearchOriginalR335 original=verify(db,spec,c.getString(0),c.getString(7),c.getString(1),c.getString(2),
                        c.getString(3),c.getString(4),c.getString(5),c.getString(6),null);
                if(component)PruneLinkR24.details(db,c.getString(2),c.getString(6),c.getString(4),PruneLinkR24.decode(c.getString(7)));
                out.put("originalSha256",original.originalHash);
                out.put("status","DISPLAY_RECOMPUTED_FROM_ORIGINAL");out.put("verified",true);
            }
        }catch(OperationCanceledException|CancellationException cancelled){throw cancelled;}
        catch(RuntimeException invalid){
            out.put("status","DISPLAY_REJECTED");
            out.put("reason",ReportResearchConsumptionR343.reason(invalid));
        }
        return out;
    }
}
