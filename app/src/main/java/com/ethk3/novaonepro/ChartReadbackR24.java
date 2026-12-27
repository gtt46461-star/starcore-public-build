package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;

/** Export and the UI use the same readers. No populated frame or visibility is inferred from catalog rows. */
public final class ChartReadbackR24 {
    public static final String SCHEMA="CHART_READBACK_R24_1";
    private ChartReadbackR24() {}
    private static void poll(CancellationSignal stop){if(stop!=null)stop.throwIfCanceled();}
    private static Map<?,?> map(Object value){return value instanceof Map?(Map<?,?>)value:Collections.emptyMap();}
    private static List<?> list(Object value){return value instanceof List?(List<?>)value:Collections.emptyList();}

    public static Map<String,Object> capture(SQLiteDatabase db,CancellationSignal stop,boolean pinned,
            Object authorities,Object visible) {
        Map<String,Object> out=new LinkedHashMap<>();
        if(!pinned){out.put("unavailable","UNPINNED_LIVE_READER");return out;}
        Map<?,?> heads=map(map(authorities).get("value"));
        ChartsRepositoryR27.Page old=new ChartsRepositoryR27.Page(db);
        for(String id:ChartsRepositoryR27.panelIdsR31()){
            poll(stop);
            Map<String,Object> row=new LinkedHashMap<>();out.put(id,row);
            row.put("readStartedAtR35",System.currentTimeMillis());
            try{
                Panel p=old.read(id,stop);
                row.putAll(old.observation);
                String group=String.valueOf(row.get("group"));
                boolean realtime="LEGACY_R83".equals(group);
                boolean exact=realtime||BuildConfig.SOURCE_COMMIT_R26.equals(row.get("sourceCommit"))
                        &&(id.equals(row.get("objectId"))||!"LEGACY_CACHED".equals(group)&&
                        "r30-charts/snapshot".equals(row.get("objectId")));
                record(row,id,p,exact,visible);
            }catch(OperationCanceledException|CancellationException canceled){throw canceled;}
            catch(RuntimeException invalid){rejected(row,id,invalid);}
            finally{row.put("readFinishedAtR35",System.currentTimeMillis());}
        }
        for(int g=0;g<3;g++){
            ResearchWorkbenchRepositoryR30R1.Page page=new ResearchWorkbenchRepositoryR30R1.Page(db,g);
            for(ResearchGraphSpecsR30R1.Spec spec:page.specs){
                poll(stop);
                String id=spec.id;
                Map<String,Object> row=new LinkedHashMap<>();out.put(id,row);
                row.put("readStartedAtR35",System.currentTimeMillis());
                try{
                    Map<String,Object> actual=new LinkedHashMap<>();
                    Panel p=page.read(spec,stop,actual);
                    Map<?,?> evidence=map(map(heads.get(id)).get("displayR24"));
                    String mismatch=mismatch(id,evidence,actual);
                    if(mismatch==null)row.put("readBindingR35",actual);
                    record(row,id,p,mismatch==null,visible);
                    boolean exact=Boolean.TRUE.equals(row.get("verifiedSource"));
                    if(mismatch!=null)row.put("sourceMismatchR35",mismatch);
                    if(!exact)row.remove("readBindingR35");
                    if(VisualProofR24.direct(id)){
                        row.put("researchEligibility","NOT_APPLICABLE_READ_ONLY");
                        row.put("directOriginal",exact);
                    }else{
                        row.put("validatedRun",exact?actual.get("run_id"):null);
                        row.put("selectedFrame",exact?actual.get("frame_id"):null);
                        row.put("retained",census(db,spec,stop));
                    }
                }catch(OperationCanceledException|CancellationException canceled){throw canceled;}
                catch(RuntimeException invalid){rejected(row,id,invalid);}
                finally{row.put("readFinishedAtR35",System.currentTimeMillis());}
            }
        }
        poll(stop);return out;
    }

    // A verified head cannot attest to another run selected by a separate read.
    // Page sizes and row counts can cross a JSON boundary as Long or Integer.
    private static String mismatch(String id,Map<?,?> proof,Map<?,?> page){
        if(!Boolean.TRUE.equals(proof.get("verified")))return "UNVERIFIED_ORIGINAL";
        if(!id.equals(page.get("view"))||!id.equals(proof.get("view")))return "VIEW_MISMATCH";
        if(!BuildConfig.SOURCE_COMMIT_R26.equals(page.get("source_commit"))
                ||!BuildConfig.SOURCE_COMMIT_R26.equals(proof.get("source_commit")))return "VERSION_MISMATCH";
        String[] fields=VisualProofR24.direct(id)?
                new String[]{"originalPageSha256","sourceState","page","pageRows","totalRows","pageCount"}:
                new String[]{"frame_id","payload_hash","run_id","dataset_hash","role","inputHash","originalSha256"};
        for(String field:fields){
            Object a=proof.get(field),b=page.get(field);
            if(a==null||b==null||(!a.equals(b)&&!(a instanceof Number&&b instanceof Number
                    &&a.toString().equals(b.toString()))))return "READBACK_MISMATCH_"+field;
        }
        return null;
    }

    private static void rejected(Map<String,Object> row,String id,RuntimeException invalid){
        row.put("schema",SCHEMA);row.put("id",id);row.put("observedBy",BuildConfig.SOURCE_COMMIT_R26);
        row.put("status","READ_ERROR");row.put("produced",null);row.put("shown",null);
        row.put("verifiedSource",false);row.remove("readBindingR35");row.remove("lastMatchingVisit");
        row.remove("originalSha256R35");row.remove("shownScope");row.remove("firstDrawingError");
        row.put("reason",invalid.getClass().getSimpleName());
    }

    static void record(Map<String,Object> row,String id,Panel p,boolean exact,Object visible) {
        boolean historical=p.status.startsWith("HISTORICAL")||"STALE".equals(p.reasonCode);
        boolean failed=(p.status.startsWith("READ_")&&!"READ_OK".equals(p.status))||p.status.contains("ERROR")||p.status.contains("MISSING")
                ||p.status.equals("SOURCE_LOCKED")||p.status.equals("SOURCE_UNAVAILABLE")
                ||p.status.equals("SOURCE_NOT_PRESENT")||p.status.equals("PERMISSION_DENIED");
        row.put("schema",SCHEMA);row.put("id",id);row.put("observedBy",BuildConfig.SOURCE_COMMIT_R26);
        row.put("historical",historical);row.put("status",p.status);
        row.put("reason",p.reasonCode);row.put("kind",p.kind);
        row.put("pointsRead",p.points.size());row.put("finiteSamples",p.finitePointCount);
        row.put("drawableNodes",p.drawableNodes);row.put("drawableEdges",p.drawableEdges);
        row.put("canDraw",p.canDraw());
        row.put("verifiedSource",exact&&!failed&&!historical);
        row.put("produced",!exact||historical||failed||"status".equals(id)?null:
                Boolean.valueOf(p.canDraw()&&(p.finitePointCount>0||p.drawableNodes>0)));
        String signature=ChartVisitsR24.digest(p);
        row.put("displaySha256",signature);
        row.put("shown",null);
        row.remove("originalSha256R35");row.remove("shownScope");row.remove("lastMatchingVisit");
        row.remove("firstDrawingError");
        if(!Boolean.TRUE.equals(row.get("verifiedSource")))return;
        String original=ChartVisitsR24.original(id,row.containsKey("readBindingR35")?map(row.get("readBindingR35")):row);
        if(original!=null)row.put("originalSha256R35",original);
        if(!"CHECKSUM_VERIFIED".equals(map(visible).get("status")))return;
        for(Object item:list(map(visible).get("rows"))){
            Map<?,?> event=map(item);
            if(!positive(event.get("observedAt"))||!id.equals(event.get("view"))
                    ||!Objects.equals(original,event.get("originalSha256R35"))
                    ||!signature.equals(event.get("displaySha256"))
                    ||!BuildConfig.SOURCE_COMMIT_R26.equals(event.get("sourceCommit"))
                    ||!positive(event.get("versionCode"))||
                    ((Number)event.get("versionCode")).longValue()!=BuildConfig.VERSION_CODE)continue;
            if(!"".equals(event.get("failure"))){
                if(!row.containsKey("firstDrawingError"))row.put("firstDrawingError",event);
            }else if(p.canDraw()&&positive(event.get("drawnMarks"))&&positive(event.get("visibleMarks"))
                    &&((Number)event.get("drawnMarks")).longValue()<=Integer.MAX_VALUE
                    &&((Number)event.get("visibleMarks")).longValue()<=((Number)event.get("drawnMarks")).longValue()){
                row.put("shown",true);
                row.put("lastMatchingVisit",event);
                row.put("shownScope",original==null?"SAME_BUILD_AND_DISPLAY_PREVIOUSLY_VISIBLE_OUTSIDE_SQL_WATERMARK":
                        "SAME_BUILD_DISPLAY_AND_SOURCE_PREVIOUSLY_VISIBLE_OUTSIDE_SQL_WATERMARK");
            }
        }
    }
    private static boolean positive(Object v){return (v instanceof Integer||v instanceof Long)&&((Number)v).longValue()>0;}

    // Count frames and distinct runs separately. Retained projections belong to their own window.
    static Map<String,Object> census(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec,CancellationSignal stop){
        Map<String,Object> o=new LinkedHashMap<>();
        int frames=0,checked=0,verified=0,drawable=0,eligible=0,rejected=0,unknown=0;
        Set<String> runs=new HashSet<>(),qualified=new HashSet<>();
        String source=" FROM r30r1_chart_cache c JOIN r30r1_analysis_run r ON r.run_id=c.run_id "+
                "WHERE c.view_id=? AND r.source_commit=? AND r.status='COMMITTED'";
        String[] args={spec.id,BuildConfig.SOURCE_COMMIT_R26};
        try(Cursor totals=db.rawQuery("SELECT count(*),count(DISTINCT r.run_id)"+source,args,stop)){
            if(!totals.moveToFirst())throw new IllegalStateException("NO_CENSUS");
            frames=totals.getInt(0);
            o.put("committedRows",frames);o.put("distinctRuns",totals.getLong(1));
        }catch(OperationCanceledException canceled){throw canceled;}
        catch(RuntimeException absent){o.put("scope","UNAVAILABLE");return o;}
        try(Cursor rows=db.rawQuery("SELECT c.frame_id,r.run_id"+source+
                " ORDER BY c.updated_at DESC,c.frame_id LIMIT 32",args,stop)){
            while(rows.moveToNext()){
                poll(stop);checked++;
                try{
                    Map<String,Object> evidence=new LinkedHashMap<>();
                    Panel panel=ResearchWorkbenchRepositoryR30R1.readOriginal(db,spec,rows.getString(0),stop,
                            Collections.singletonMap("archive",true),evidence);
                    String run=rows.getString(1);
                    if(run==null||!run.equals(evidence.get("run")))throw new IllegalStateException("RUN_REPLACED");
                    runs.add(run);verified++;
                    if(panel.canDraw())drawable++;
                    if(Boolean.TRUE.equals(evidence.get("eligible"))){eligible++;qualified.add(run);}
                    else if(evidence.get("eligible")==null)unknown++;
                }catch(OperationCanceledException|CancellationException canceled){throw canceled;}
                catch(RuntimeException bad){
                    rejected++;
                    if(!o.containsKey("firstRejected"))o.put("firstRejected",bad.getClass().getSimpleName());
                }
            }
        }
        o.put("scope",checked<frames?"CHECKED_PREFIX_ONLY":"ALL_RETAINED_CURRENT_COMMIT");
        o.put("checked",checked);o.put("notChecked",frames-checked);
        o.put("verifiedRuns",runs.size());o.put("verifiedFrames",verified);
        o.put("drawableFrames",drawable);o.put("researchEligibleFrames",eligible);
        o.put("researchEligibilityUnknown",unknown);o.put("researchEligibleRuns",qualified.size());o.put("rejected",rejected);
        return o;
    }
}
