package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.ChartReadbackR24;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ReportResearchConsumptionR343.*;

/** Join while the retained originals are actually being validated. Keep a bounded
 * example for the displayed run only. No cache lookup in a second DB generation. */
final class FrameConsumptionR35 {
    static final String KEY="frameConsumptionR35";
    private final Map<String,Match> selected=new LinkedHashMap<>();
    private static Map<?,?> fields(Object value){
        return value instanceof Map?(Map<?,?>)value:Collections.emptyMap();
    }
    private static String binding(String view,Map<?,?> page){
        if(!ChartReadbackR24.SCHEMA.equals(page.get("schema"))||!view.equals(page.get("id"))
                ||!BuildConfig.SOURCE_COMMIT_R26.equals(page.get("observedBy"))
                ||!Boolean.TRUE.equals(page.get("verifiedSource"))||!Boolean.TRUE.equals(page.get("produced"))
                ||!Boolean.FALSE.equals(page.get("historical"))||ResearchActionPolicyR33.READ_ONLY.contains(view))return null;
        Map<?,?> raw=fields(page.get("readBindingR35"));
        if(!view.equals(raw.get("view"))||!BuildConfig.SOURCE_COMMIT_R26.equals(raw.get("source_commit"))
                ||!Objects.equals(raw.get("run_id"),page.get("validatedRun"))
                ||!Objects.equals(raw.get("frame_id"),page.get("selectedFrame"))
                ||!Objects.equals(raw.get("frame_id"),raw.get("payload_hash"))
                ||!"SELECT".equals(raw.get("role")))return null;
        for(String k:new String[]{"run_id","frame_id","dataset_hash","inputHash","originalSha256"})
            if(!(raw.get(k) instanceof String)||!raw.get(k).toString().matches("[0-9a-f]{64}"))return null;
        return StatsR27.sha256(JsonR27.write(Arrays.asList(view,raw,page.get("displaySha256"))));
    }
    FrameConsumptionR35(Map<String,Object> observations){
        for(var spec:ResearchGraphSpecsR30R1.ALL){
            var page=fields(observations.get(spec.id));
            String id=binding(spec.id,page);
            if(id!=null)selected.put(spec.id,new Match(id,fields(page.get("readBindingR35"))));
        }
    }
    void record(String view,Map<String,Object> row,boolean born,Map<?,?> development){
        Match m=selected.get(view);
        if(m==null||!m.run.equals(row.get("run")))return;
        if(!m.original.get("role").equals(row.get("role"))||
                !m.original.get("source_commit").equals(row.get("source"))||
                !m.original.get("dataset_hash").equals(row.get("dataset"))||
                !m.original.get("originalSha256").equals(StatsR27.sha256(str(row,"original")))){
            m.conflict=true;return;
        }
        if(born)m.birth(row,development);
        else m.action(row);
    }
    private static final class Match {
        final Map<?,?> original;
        final String run;
        final Map<String,Object> result=map();
        int births,developed,fitted,actions,applied;
        boolean conflict;
        Match(String binding,Map<?,?> original){
            this.original=original;run=str(original,"run_id");
            result.put("run",run);result.put("binding",binding);
            result.put("independentFuture",false);
        }
        void birth(Map<?,?> row,Map<?,?> development){
            births++;
            if(development==null)return;
            var proof=fields(development.get(StudyFitR35.KEY));
            if(proof.isEmpty()||num(proof,"scored")<=0)return;
            boolean trained=StudyFitR35.actual(development);
            developed++;
            if(trained)fitted++;
            // Preserve the first verified execution, preferring a fitted child.
            if(developed>1&&(!trained||fitted>1))return;
            for(String name:new String[]{"proposal","child","receipt","generation","consumed_at"})
                result.put(name,row.get(name));
            for(String name:new String[]{"trainingId","trainThrough","selectThrough","observed","actions","hits",
                    "commonActs","priorBrier","nextBrier",StudyFitR35.KEY,DevelopmentPairsR35.KEY})
                if(development.containsKey(name))result.put(name,development.get(name));else result.remove(name);
            result.put("developmentVerified",true);
            result.put("trainedAndUsed",trained);
        }
        void action(Map<?,?> row){
            actions++;
            if(!"DUPLICATE_REJECTED".equals(row.get("kind"))&&!"MECHANISM_SKIPPED".equals(row.get("kind")))return;
            if(++applied==1)for(String k:new String[]{"action_key","kind","before_hash","after_hash","applied_at"})
                result.put(k,row.get(k));
        }
        Map<String,Object> finish(String view,Map<String,Object> evidence){
            Map<?,?> born=fields(evidence.get("born")),other=fields(evidence.get("nonBorn"));
            Object missing=born.get("developmentTrainingUnverified");
            boolean complete="READ_OK".equals(born.get("status"))&&"READ_OK".equals(other.get("status"))&&
                    missing instanceof Number&&((Number)missing).intValue()==0;
            result.put("born",births);result.put("scoredChildren",developed);
            result.put("fittedChildrenWithActions",fitted);result.put("appliedRows",actions);
            result.put("executedControls",applied);
            String state;
            Boolean used=null;
            if(conflict)state="CONFLICTING_ORIGINAL";
            else if(GrantR24.source(view)){
                var delivery=new LinkedHashMap<String,Object>();
                var window=fields(fields(evidence.get("budgetExecutionWindows")).get(view));
                joinWork(view,delivery,other,window,run);
                state=(String)delivery.get("executionStateR35");
                if("VERIFIED_WORK".equals(state)){
                    used=true;result.put("work",delivery.get("verifiedWorkR35"));
                }else if("NO_VERIFIED_WORK".equals(state))used=false;
                else state="WORK_UNOBSERVABLE";
            }else if(developed>0){
                state=fitted>0?"FIT_AND_DEVELOPMENT_ACTION":"DEVELOPMENT_SCORED";used=true;
            }else if(applied>0){state="CONTROL_EXECUTED";used=true;}
            else if(!complete)state="INCOMPLETE_RECEIPTS";
            else if(births>0||actions>0)state="NO_VERIFIED_EXECUTION";
            else{state="NO_MATCHING_RECEIPT";used=false;}
            result.put("state",state);result.put("consumed",used);result.put("effective",null);
            result.put("completeHistory",complete);
            return result;
        }
    }
    Map<String,Object> finish(Map<String,Object> evidence){
        var out=new LinkedHashMap<String,Object>();
        for(var e:selected.entrySet())out.put(e.getKey(),e.getValue().finish(e.getKey(),evidence));
        return out;
    }
    static void project(Map<String,Object> row,Map<String,Object> data,Map<String,Object> page){
        String view=(String)row.get("objectId");
        row.put("retainedConsumptionR343",row.get("consumed"));
        if(ResearchActionPolicyR33.READ_ONLY.contains(view)){
            row.put("consumptionScope","READ_ONLY");row.put("consumed",null);
            return;
        }
        if(!page.containsKey("readBindingR35"))return; // aggregate-only legacy reports
        row.put("consumed",null);row.put("consumptionScope","DISPLAYED_RUN_ONLY");
        String match=binding(view,page);
        if(match==null)return;
        var proof=fields(fields(data.get(KEY)).get(view));
        if(!match.equals(proof.get("binding"))||!page.get("validatedRun").equals(proof.get("run")))return;
        row.put(KEY,proof);row.put("consumed",proof.get("consumed"));
    }
}
