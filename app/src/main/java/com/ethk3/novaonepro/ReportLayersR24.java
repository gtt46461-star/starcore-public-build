package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.*;
import java.io.IOException;
import java.util.*;

/** A30. The three populations are never interchangeable. This compact receipt
 * only indexes original rows inside this one document. It is not a new grade. */
final class ReportLayersR24 {
    static final String KEY="readbackLayersR24";
    private ReportLayersR24(){}
    static void require(boolean ok,String what)throws IOException{
        if(!ok)throw new IOException("R24_REPORT_"+what);
    }
    static Map<?,?> map(Object value)throws IOException{
        require(value instanceof Map,"OBJECT");return (Map<?,?>)value;
    }
    static List<?> list(Object value)throws IOException{
        require(value instanceof List,"LIST");return (List<?>)value;
    }
    static String text(Map<?,?> row,String key)throws IOException{
        Object v=row.get(key);
        require(v instanceof String&&!((String)v).isEmpty()&&((String)v).length()<=512,"FIELD_"+key);
        return (String)v;
    }
    static long count(Map<?,?> row,String key)throws IOException{
        Object n=row.get(key);
        require((n instanceof Integer||n instanceof Long)&&((Number)n).longValue()>=0,"COUNT_"+key);
        return ((Number)n).longValue();
    }
    static String digest(Object value){return HashingSU1.text(JsonR27.write(value));}
    static void same(Object a,Object b,String reason)throws IOException{
        require(a!=null&&b!=null&&(Objects.equals(a,b)||JsonR27.write(a).equals(JsonR27.write(b))),reason);
    }
    static Map<String,Object> checks(Map<String,Object> checks)throws IOException{
        Map<String,Object> read=new LinkedHashMap<>();
        var states=new TreeMap<String,Integer>();
        var rows=new TreeMap<String,List<Object>>();
        int completed=0;
        for(var e:checks.entrySet()){
            var row=map(e.getValue());
            String state=text(row,"execution_state");
            Object complete=row.get("completes_contract");
            require(complete instanceof Boolean&&("EXECUTED".equals(state)||
                    (("CANCELLED".equals(state)||"READ_ERROR".equals(state))&&!Boolean.TRUE.equals(complete))),"CHECK_STATE");
            states.merge(state,1,Integer::sum);
            if(Boolean.TRUE.equals(complete))completed++;
            rows.put(e.getKey(),Arrays.asList(state,complete,text(row,"domain_outcome"),text(row,"health")));
        }
        read.put("registered",rows.size());read.put("execution",states);read.put("completedContracts",completed);
        read.put("rowsSha256",digest(rows));return read;
    }

    private static final String[][] GROUPS={{"legacyCharts","LEGACY_CHART"},{"researchCharts","RESEARCH_CHART"},
            {"matrices","MATRIX"},{"logicalTables","LOGICAL_TABLE"},{"capabilities","CAPABILITY"}};

    static Map<String,Object> group(Map<?,?> data,String kind,Map<String,Map<?,?>> tables)throws IOException{
        var all=new TreeMap<String,List<Object>>();
        var status=new TreeMap<String,Integer>();
        int consumed=0,committed=0,produced=0,shown=0;
        for(Object raw:list(data.get("objects"))){
            var row=map(raw);String id=text(row,"id");
            require(kind.equals(row.get("objectKind"))&&!all.containsKey(id),"OBJECT_LINK");
            if("LOGICAL_TABLE".equals(kind)){
                var original=tables.get(id);
                require(original!=null&&row.entrySet().containsAll(original.entrySet()),"TABLE_CHANGED");
                String state=text(row,"status");
                status.merge(state,1,Integer::sum);
                if(row.get("returnedRows") instanceof Number&&count(row,"returnedRows")>0)shown++;
                all.put(id,Arrays.asList(state,row.get("receiptSha256"),row.get("returnedRows"),
                        row.get("totalMatchingRows"),row.get("readSourceVersion")));
            }else{
                var life=map(row.get("lifecycleR31"));
                require(id.equals(row.get("objectId"))&&id.equals(life.get("id"))&&kind.equals(life.get("kind")),"OBJECT_OWNER");
                String ran=text(life,"ran"),made=text(life,"produced"),used=text(life,"consumed"),
                        effect=text(life,"effective"),state=text(life,"status");
                if("COMMITTED".equals(ran))committed++;
                if("VALUES".equals(made))produced++;
                if("YES".equals(used))consumed++;
                require(!"PASS".equals(state)||("COMMITTED".equals(ran)&&"VALUES".equals(made)
                        &&("YES".equals(effect)||"NOT_APPLICABLE".equals(effect))),"OBJECT_PASS");
                status.merge(state,1,Integer::sum);
                all.put(id,Arrays.asList(ran,made,used,effect,state));
            }
        }
        require(count(data,"total")==all.size()&&count(data,"expected")==all.size()
                &&count(data,"omitted")==0&&count(data,"shown")==all.size(),"OBJECT_RANGE");
        var r=new LinkedHashMap<String,Object>();
        r.put("registered",all.size());r.put("states",status);r.put("rowsSha256",digest(all));
        if("LOGICAL_TABLE".equals(kind))r.put("nonemptyPages",shown);
        else{r.put("committed",committed);r.put("produced",produced);r.put("consumed",consumed);}
        return r;
    }
    static Map<String,Object> metrics(Map<String,Object> document,Map<?,?> watermark)throws IOException{
        var observed=new TreeMap<String,Integer>();
        var evaluated=new TreeMap<String,Integer>();
        var qualified=new TreeMap<String,List<Object>>();
        var byId=new TreeMap<String,List<Object>>();
        var invalid=new ArrayList<String>();
        Map<?,?> layers=map(document.get("metricStatusLayersR344"));
        var shown=map(layers.get("perMetric"));
        for(Object raw:list(document.get("metricResults"))){
            var row=map(raw);
            String id=text(row,"metricId"),state=text(row,"status");
            var inner=map(row.get("r31Evaluation"));var definition=map(row.get("r31Definition"));
            String verdict=text(inner,"status");
            require(!byId.containsKey(id)&&id.equals(row.get("id"))&&id.equals(inner.get("id"))
                    &&id.equals(definition.get("id")),"METRIC_LINK");
            require(text(row,"definitionVersion").equals(inner.get("version"))
                    &&row.get("definitionVersion").equals(definition.get("version")),"METRIC_VERSION");
            same(watermark,row.get("sourceSnapshot"),"METRIC_SNAPSHOT");
            observed.merge(state,1,Integer::sum);evaluated.merge(verdict,1,Integer::sum);
            Map<?,?> visible=map(shown.get(id));
            require(state.equals(visible.get("measurementStatus"))&&verdict.equals(visible.get("r31EvaluationStatus"))
                    &&row.containsKey("denominator")&&visible.containsKey("denominator")
                    &&Objects.equals(visible.get("denominator"),row.get("denominator")),"METRIC_STATUS");
            boolean quality=id.startsWith("Q"),control="Q08".equals(id);
            Object hash=row.get("sourceReceiptSha256"),den=row.get("denominator");
            boolean proof="VERIFIED_ORIGINAL_MEASUREMENT".equals(row.get("sourceReceiptKind"))
                    &&hash instanceof String&&((String)hash).matches("[0-9a-f]{64}")
                    &&hash.equals(inner.get("receiptHash"))&&den instanceof Number&&Double.isFinite(((Number)den).doubleValue())
                    &&((Number)den).doubleValue()>0
                    &&(row.get("sampleCount") instanceof Integer||row.get("sampleCount") instanceof Long)
                    &&definition.get("minimumSample") instanceof Number
                    &&((Number)row.get("sampleCount")).longValue()>=((Number)definition.get("minimumSample")).longValue()
                    &&(!quality||(control?"SYNTHETIC":"NATURAL_FUTURE").equals(inner.get("role")));
            if(("PASS".equals(state)||"PASS".equals(verdict))&&!proof)invalid.add(id);
            List<Object> record=Arrays.asList(state,verdict,inner.get("role"),row.get("sampleCount"),hash,proof);
            byId.put(id,record);
            if(quality&&!control)qualified.put(id,record);
        }
        require(byId.size()==44&&qualified.size()==7&&shown.keySet().equals(byId.keySet())&&byId.containsKey("Q08"),"METRIC_COUNT");
        same(observed,layers.get("measurementStatusCounts"),"MEASUREMENTS");
        same(evaluated,layers.get("r31EvaluationStatusCounts"),"EVALUATIONS");
        Map<?,?> first=map(list(document.get("chapters")).get(0));
        var derived=ReportAssessmentR33.evaluate(document.get("metricResults"),first.get("sourceErrors"));
        same(derived,document.get("evidenceAssessmentR33"),"ASSESSMENT");
        same(derived.get("overallAcceptance"),document.get("overallAcceptance"),"OVERALL");
        for(String group:new String[]{"naturalQuality","physicalDevice"})
            same(map(derived.get(group)).get("status"),document.get(group),group);
        Collections.sort(invalid);
        var out=new LinkedHashMap<String,Object>();
        out.put("registered",byId.size());out.put("measurements",observed);out.put("evaluations",evaluated);
        out.put("unsupportedClaims",invalid);out.put("rowsSha256",digest(byId));
        out.put("reportedNaturalState",document.get("naturalQuality"));out.put("naturalRows",qualified);
        out.put("syntheticQ08",byId.get("Q08"));out.put("reportedDeviceState",document.get("physicalDevice"));
        return out;
    }
    /** Role-specific absence is evidence. A missing request cannot carry
     * settlement data, and stale means a measured gap from the clean head. */
    static void scope(String role,Map<?,?> row,String stage)throws IOException{
        String absent=ReportJourneyR24.CURRENT.equals(role)?"NO_CLEAN_BASE":
                ReportJourneyR24.LAST.equals(role)?"NO_REQUEST":"NO_EXACT_RESULT";
        if(absent.equals(stage)){
            require(row.size()==1,"NONEMPTY_ROLE");return;
        }
        if("UNVERIFIED_SOURCE".equals(stage)){
            require(text(row,"reason").matches("[A-Z][A-Z0-9_]{1,75}")
                    &&row.size()==(row.containsKey("target")?3:2),"UNVERIFIED_ROLE");return;
        }
        String target=text(row,"target");
        require(TargetIssueResolver.isValid(target),"JOURNEY_TARGET");
        if("STALE_BASE".equals(stage)){
            long gap=count(row,"missing");
            require(ReportJourneyR24.CURRENT.equals(role)&&gap>0&&gap<Integer.MAX_VALUE
                    &&TargetIssueResolver.distance(text(row,"base"),target)==gap+1&&row.size()==4,"STALE_BASE");
            return;
        }
        if("MISSING_REQUEST".equals(stage)){
            require(row.size()==2,"MISSING_REQUEST");return;
        }
        require(Arrays.asList("MISSING_OPENING","MISSING_CANONICAL","NO_FORMAL_ACTION","PENDING_SETTLEMENT",
                "SETTLED_FEEDBACK_INCOMPLETE","SETTLED_UPDATED_AND_USED").contains(stage),"JOURNEY_ROLE");
        require(TargetIssueResolver.exact(text(row,"base"),target).valid&&count(row,"requestAt")>0
                &&text(row,"requestToken").matches("[0-9a-f]{64}"),"REQUEST_BINDING");
        boolean paid=stage.startsWith("SETTLED_");
        for(String k:new String[]{"learning","result","settledAt","committedAt","hit","net"})
            require(paid==row.containsKey(k),"PARTIAL_RESULT");
        if(!paid)return;
        require(row.get("serviceBound") instanceof Boolean
                &&("SETTLED_UPDATED_AND_USED".equals(stage)==
                "UPDATED_AND_USED".equals(map(row.get("learning")).get("state"))),"TRANSFER_STATE");
        for(String k:new String[]{"proof","result","certificate","version"})
            require(text(row,k).matches("[0-9a-f]{64}"),"JOURNEY_SHA");
        long requested=count(row,"requestAt"),frozen=count(row,"frozenAt"),committed=count(row,"committedAt");
        require(requested<=frozen&&frozen<=committed&&committed<=count(row,"settledAt"),"SETTLEMENT_ORDER");
    }
    static Map<String,Object> journey(Map<?,?> sources,Map<?,?> watermark)throws IOException{
        var out=new LinkedHashMap<String,Object>();
        if(!sources.containsKey(ReportJourneyR24.KEY)){
            out.put("stage","NOT_CAPTURED");return out;
        }
        var journey=map(sources.get(ReportJourneyR24.KEY));
        require("R24_SOURCE_JOURNEY_1".equals(journey.get("format"))&&Boolean.FALSE.equals(journey.get("canGrant"))
                &&Boolean.FALSE.equals(journey.get("canClaimFuture")),"JOURNEY_SCOPE");
        String scope=text(journey,"stage");out.put("stage",scope);
        if("UNPINNED".equals(scope)){
            require(!journey.containsKey(ReportJourneyR24.CURRENT)&&!journey.containsKey(ReportJourneyR24.PAID)
                    &&!journey.containsKey(ReportJourneyR24.LAST),"UNPINNED_ROWS");return out;
        }
        require("SNAPSHOT_READ".equals(scope),"JOURNEY_MODE");
        same(watermark.get("reportJobId"),journey.get("jobId"),"JOURNEY_JOB");
        same(watermark.get("sourceCommit"),journey.get("sourceCommit"),"JOURNEY_COMMIT");
        same(map(watermark.get("sourceManifest")).get("snapshotSha256"),journey.get("snapshotSha256"),"JOURNEY_SNAPSHOT");
        same(watermark.get("factsReadAt"),journey.get("factsReadAt"),"JOURNEY_TIME");
        var targets=new TreeMap<String,Map<?,?>>();
        for(String role:new String[]{ReportJourneyR24.CURRENT,ReportJourneyR24.LAST,ReportJourneyR24.PAID}){
            var row=map(journey.get(role));String stage=text(row,"stage");
            scope(role,row,stage);
            if(row.containsKey("requestAt"))require(count(row,"requestAt")<=count(journey,"factsReadAt"),"FUTURE_REQUEST");
            if(row.containsKey("settledAt"))require(count(row,"settledAt")<=count(journey,"factsReadAt"),"FUTURE_RESULT");
            out.put(role,stage);
            if(row.containsKey("target")){
                String target=text(row,"target");
                require(TargetIssueResolver.isValid(target),"JOURNEY_TARGET");
                var previous=targets.put(target,row);
                if(previous!=null)same(previous,row,"JOURNEY_CONFLICT");
            }
            if("SETTLED_UPDATED_AND_USED".equals(stage)){
                var learning=map(row.get("learning"));
                String used=text(learning,"usedFor"),paid=text(row,"target");
                long request=count(row,"requestAt"),opened=count(row,"frozenAt"),
                        committed=count(row,"committedAt"),settled=count(row,"settledAt"),
                        posted=count(learning,"postedAt"),updated=count(learning,"updatedAt"),first=count(learning,"usedAt");
                require("UPDATED_AND_USED".equals(learning.get("state"))&&TargetIssueResolver.isValid(used)
                        &&used.compareTo(paid)>0&&TargetIssueResolver.exact(text(row,"base"),paid).valid
                        &&request<=opened&&opened<=committed&&committed<=settled&&settled<=posted
                        &&posted<=updated&&updated<=first&&first<=count(journey,"factsReadAt")
                        &&!text(learning,"learningBase").equals(text(learning,"nextModel"))
                        &&text(row,"proof").matches("[0-9a-f]{64}")&&text(row,"result").matches("[0-9a-f]{64}"),
                        "JOURNEY_ORDER");
            }
        }
        out.put("evidenceRef","R30_REPORT.json#/chapters/11/completeSnapshotEvidenceR31/sources/"+ReportJourneyR24.KEY);
        return out;
    }
    static Map<String,Object> read(Map<String,Object> doc,Map<String,Object> rows)throws IOException{
        var w=map(doc.get("snapshotWatermark"));
        var last=map(list(doc.get("chapters")).get(11));
        require("R30_12".equals(last.get("sectionId")),"CHAPTER_ORDER");
        var complete=map(last.get("completeSnapshotEvidenceR31"));
        var original=map(complete.get("sources"));var facts=map(complete.get("facts"));
        var index=map(doc.get("objectIndex"));
        if(!"UNKNOWN_CAPTURE_FAILED".equals(w.get("status"))){
            same(w.get("factsReadAt"),facts.get("factsReadAt"),"FACTS_MISMATCH");
            same(w.get("factsReadAt"),index.get("sourceSnapshot"),"INDEX_TIME");
            same(w.get("sourceCommit"),index.get("sourceCommit"),"INDEX_SOURCE");
        }
        var tables=new TreeMap<String,Map<?,?>>();
        for(Object t:list(doc.get("researchTables"))){
            var row=map(t);require(tables.put(text(row,"id"),row)==null,"DUPLICATE_TABLE");
        }
        var groups=new LinkedHashMap<String,Object>();
        for(String[] g:GROUPS)groups.put(g[0],group(map(index.get(g[0])),g[1],tables));
        var out=new LinkedHashMap<String,Object>();
        out.put("format","R24_REOPENED_LAYERS_1");
        out.put("jobId",text(w,"reportJobId"));
        out.put("snapshotSha256",text(map(w.get("sourceManifest")),"snapshotSha256"));
        out.put("execution",checks(rows));out.put("objects",groups);
        out.put("metrics",metrics(doc,w));out.put("journey",journey(original,w));
        out.put("canGrant",false);out.put("independentFutureAccepted",false);
        return out;
    }
}
