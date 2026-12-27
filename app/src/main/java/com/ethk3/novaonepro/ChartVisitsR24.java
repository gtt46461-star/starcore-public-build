package com.ethk3.novaonepro;

import android.content.Context;
import android.os.SystemClock;
import com.ethk3.novaonepro.r952.ResearchChartViewR82;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;

/** Separate diagnostic stream. Only hashes, counts and timestamps, never display text or predictions. */
final class ChartVisitsR24 {
    private static final String SCHEMA="CHART_VIEWPORT_R24_1";
    private static final int LIMIT=128,MAX_BYTES=128*1024;
    private static final AtomicLong NEXT=new AtomicLong();
    private static final ScheduledExecutorService IO=Executors.newSingleThreadScheduledExecutor(r->{
        Thread t=new Thread(r,"chart-observation-r24");t.setDaemon(true);return t;
    });
    private static final Map<String,Map<String,Object>> PENDING=new LinkedHashMap<>();
    private static boolean scheduled;
    private ChartVisitsR24(){}

    private static void add(StringBuilder result,Object value) {
        String text=String.valueOf(value);
        result.append(text.length()).append('/').append(text);
    }
    // Called only in the read worker. Never infer identity from the chart heading alone.
    static String digest(Panel p){
        StringBuilder s=new StringBuilder();
        for(String text:new String[]{p.title,p.window,p.kind,p.status,p.note,p.source})add(s,text);
        for(List<?> names:Arrays.asList(p.matrixRows,p.matrixColumns,p.series,p.refs)){
            add(s,names.size());for(Object value:names)add(s,value);
        }
        add(s,p.points.size());
        for(Point x:p.points){
            add(s,x.label);add(s,x.details);add(s,x.n);add(s,x.value);add(s,x.lower);add(s,x.upper);
            add(s,x.open);add(s,x.expected);add(s,x.supported);add(s,Arrays.toString(x.stack));
        }
        add(s,p.edges.size());
        for(Edge e:p.edges){add(s,e.from);add(s,e.to);add(s,e.label);}
        return StatsR27.sha256(s.toString());
    }

    // The same pixels can be produced by another run or a revised draw. Only
    // bind fields copied from the read that produced this panel, never a reread.
    static String original(String id,Map<?,?> read){
        String[] fields;
        if(read.get("drawWindowSha256R35") instanceof String){
            fields=new String[]{"drawWindowSha256R35","drawWindowRowsR35","positionSource","positionIssueR35","positionR35"};
        }else if(read.get("payloadSha256") instanceof String){
            fields=new String[]{"sourceCommit","sourceIssue","objectId","payloadSha256","pageSetSha256","pageIndex","pageSha256"};
        }else if(id.equals(read.get("view"))&&read.get("originalPageSha256") instanceof String){
            fields=new String[]{"source_commit","originalPageSha256","sourceState","page","pageRows","totalRows","pageCount"};
        }else if(id.equals(read.get("view"))&&read.get("originalSha256") instanceof String){
            fields=new String[]{"source_commit","run_id","frame_id","payload_hash","dataset_hash","role","inputHash","originalSha256"};
        }else if(read.get("settledWindowR35") instanceof String){
            fields=new String[]{"settledWindowR35","windowRowsR35","rejectedIssuesR35"};
        }else return null;
        List<Object> values=new ArrayList<>();values.add(id);
        for(String field:fields)values.add(read.get(field));
        return StatsR27.sha256(JsonR27.write(values));
    }

    /** Owned by the UI thread. A stale Activity cannot publish through another generation. */
    static final class Page {
        private final Context app;
        private final String epoch;
        private final long start=SystemClock.elapsedRealtime();
        private long first=-1;
        private boolean active=true;
        private final Set<String> seen=new HashSet<>();
        Page(Context context,String surface){
            app=context.getApplicationContext();
            epoch=surface+"-"+System.currentTimeMillis()+"-"+NEXT.incrementAndGet();
        }
        void retire(){active=false;}
        void observe(String id,String signature,ResearchChartViewR82.Frame frame){
            observe(id,signature,null,frame);
        }
        void observe(String id,String signature,String original,ResearchChartViewR82.Frame frame){
            if(!active||signature==null||frame==null||signature.length()!=64)return;
            boolean rendered=frame.failure.isEmpty()&&frame.submitted>0&&frame.visible>0;
            if(!rendered&&frame.failure.isEmpty())return;
            String key=id+"/"+signature+"/"+original+"/"+frame.page+"/"+rendered;
            if(!seen.add(key))return;
            long elapsed=SystemClock.elapsedRealtime()-start;
            if(rendered&&first<0)first=elapsed;
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("view",id);row.put("session",epoch);row.put("displaySha256",signature);
            if(original!=null)row.put("originalSha256R35",original);
            row.put("columnPage",frame.page);row.put("visibleMarks",frame.visible);row.put("drawnMarks",frame.submitted);
            row.put("draw",frame.draw);row.put("failure",frame.failure);
            row.put("observedAt",System.currentTimeMillis());row.put("elapsedMs",elapsed);
            row.put("firstVisibleMs",first<0?null:first);row.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
            row.put("versionCode",BuildConfig.VERSION_CODE);
            enqueue(app,epoch+"/"+key,row);
        }
    }

    private static File file(Context app) {
        return new File(app.getNoBackupFilesDir(),"chart-visibility-r24.json");
    }
    private static synchronized void enqueue(Context app,String key,Map<String,Object> row){
        if(PENDING.size()>=LIMIT)PENDING.remove(PENDING.keySet().iterator().next());
        PENDING.put(key,row);
        if(scheduled)return;
        scheduled=true;
        IO.schedule(()->flush(app),350,TimeUnit.MILLISECONDS);
    }
    private static void flush(Context app) {
        List<Map<String,Object>> delta;
        synchronized(ChartVisitsR24.class){
            delta=new ArrayList<>(PENDING.values());
            PENDING.clear();scheduled=false;
        }
        try{
            Map<String,Object> journal=read(app);
            List<Object> rows=new ArrayList<>();
            if(journal.get("rows") instanceof List)rows.addAll((List<?>)journal.get("rows"));
            rows.addAll(delta);
            if(rows.size()>LIMIT)rows.subList(0,rows.size()-LIMIT).clear();
            Map<String,Object> stored=new LinkedHashMap<>();
            stored.put("schema",SCHEMA);stored.put("rows",rows);stored.put("sha256",StatsR27.sha256(JsonR27.write(rows)));
            String json=JsonR27.write(stored);
            if(json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=MAX_BYTES)
                ReportJobJournalCP12.writeAtomic(file(app),json);
        }catch(RuntimeException|IOException failure){
            android.util.Log.w("ChartVisitsR24","Diagnostic write unavailable "+failure.getClass().getSimpleName());
        }
    }
    static Map<String,Object> read(Context app) {
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("scope","PROCESS_VISIBILITY_DIAGNOSTIC_OUTSIDE_FACT_WATERMARK");
        out.put("status","NOT_OBSERVED");
        try{
            File path=file(app);
            if(!path.exists())return out;
            Map<?,?> stored=(Map<?,?>)JsonR27.parse(ReportJobJournalCP12.readAtomic(path,MAX_BYTES));
            List<?> rows=(List<?>)stored.get("rows");
            if(!SCHEMA.equals(stored.get("schema"))||rows.size()>LIMIT||
                    !StatsR27.sha256(JsonR27.write(rows)).equals(stored.get("sha256")))throw new IOException("receipt");
            out.put("status","CHECKSUM_VERIFIED");
            out.put("rows",rows);
        }catch(RuntimeException|IOException corrupt){out.put("status","UNREADABLE");}
        return out;
    }
}
