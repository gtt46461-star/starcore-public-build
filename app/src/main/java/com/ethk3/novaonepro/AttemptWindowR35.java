package com.ethk3.novaonepro;

import android.database.Cursor;
import android.os.SystemClock;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** RSEC-018 on an immutable CP4 snapshot only. Select by event sequence, even
 * across completely unrelated pages. Never seek using a matching request. */
final class AttemptWindowR35 {
    static final int EVENTS_PER_PAGE=8192, REQUESTS_PER_PAGE=24, LIMIT=120;
    private static final String VERSION="REQUEST_R35_SEQ_1";
    private static final String EVENTS=RuntimeEventLedgerR926.TABLE_EVENT;
    private static final String GAME=ReleaseManifestR926.GAME_CODE;
    private static final int RELEASE=BuildConfig.VERSION_CODE;
    static final String BOUNDS="SELECT min(seq),count(*) FROM (SELECT seq FROM "+EVENTS+
            " NOT INDEXED WHERE seq<=? ORDER BY seq DESC LIMIT "+EVENTS_PER_PAGE+")";
    // At most 119 IDs can be duplicates from newer pages when we enter this
    // query. Thus the first 120 distinct IDs in this page always suffice.
    static final String MATCHES="SELECT attempt_id,max(seq) AS last_seq FROM "+EVENTS+
            " NOT INDEXED WHERE seq>=? AND seq<=? AND game_code=? AND created_at>=?"+
            " AND event_type='REQUESTED' AND attempt_id<>'' GROUP BY attempt_id ORDER BY last_seq DESC LIMIT 120";
    private final ReportReadContextCP4 ctx;
    private final File file;
    private final long since, upper;
    private final String scope;
    private final ArrayList<String> ids=new ArrayList<>();
    private final ArrayList<Long> latest=new ArrayList<>();
    private final HashSet<String> unique=new HashSet<>();
    private boolean collected;
    private long lastSeq,scanned,pages,rows,failed,spent;
    private int joined;

    private AttemptWindowR35(ReportReadContextCP4 ctx,long since)throws IOException,JSONException {
        this.ctx=ctx;this.since=since;
        file=ReportArchiveVerifierCP12.inside(ctx.jobDirectory(),"audit-018-window.json");
        upper=ctx.scalarLong("SELECT coalesce(max(seq),0) FROM "+EVENTS,null);
        scope=ctx.checkSliceIdentity()+"|RSEC-018|"+VERSION+"|"+GAME+"|"+since+"|"+RELEASE+"|"+upper;
        if(file.exists()||new File(file+".bak").exists())restore();
    }

    private void restore()throws IOException,JSONException {
        JSONObject receipt=new JSONObject(ReportJobJournalCP12.readAtomic(file,ReportJobJournalCP12.MAX_JSON));
        String body=receipt.getString("body");
        if(!scope.equals(receipt.getString("scope"))||
                !V51ChecksumEngine.sha256(scope+"|"+body).equals(receipt.getString("sha256")))
            throw new IOException("REQUEST_WINDOW_CHECKSUM_OR_SCOPE");
        JSONObject saved=new JSONObject(body);
        if(!VERSION.equals(saved.getString("query"))||!ctx.snapshotSha256().equals(saved.getString("snapshot"))||
                !GAME.equals(saved.getString("game"))||saved.getLong("since")!=since||
                saved.getInt("release")!=RELEASE||saved.getLong("upper")!=upper)
            throw new IOException("REQUEST_WINDOW_SCOPE");
        pages=saved.getLong("pages");scanned=saved.getLong("scanned");lastSeq=saved.getLong("lastSeq");
        collected=saved.getBoolean("collected");joined=saved.getInt("joined");
        rows=saved.getLong("rows");failed=saved.getLong("unmeasured");spent=saved.getLong("queryMs");
        JSONArray requests=saved.getJSONArray("requests");
        int count=requests.length();
        if(saved.getInt("distinct")!=count||count>LIMIT||pages<1||lastSeq>upper||scanned<count||joined<0||joined>count||
                rows<joined||failed<0||failed>rows||spent<0||joined==0&&rows!=0||
                !collected&&(count==LIMIT||joined!=0||lastSeq==Long.MIN_VALUE||scanned%EVENTS_PER_PAGE!=0))
            throw new IOException("REQUEST_WINDOW_RANGE");
        long scanPages=Math.max(1,scanned/EVENTS_PER_PAGE+(scanned%EVENTS_PER_PAGE==0?0:1));
        long detailPages=(joined+REQUESTS_PER_PAGE-1)/REQUESTS_PER_PAGE;
        if((pages!=scanPages+detailPages && !(collected&&count<LIMIT&&scanned>0&&scanned%EVENTS_PER_PAGE==0&&
                pages==scanPages+detailPages+1))||joined<count&&joined%REQUESTS_PER_PAGE!=0)
            throw new IOException("REQUEST_WINDOW_PROGRESS");
        for(int i=0;i<count;i++){
            JSONObject item=requests.getJSONObject(i);
            long seq=item.getLong("seq");
            String id=item.getString("id");
            if(id.isEmpty()||!unique.add(id)||seq<lastSeq||seq>upper||i>0&&seq>=latest.get(i-1))
                throw new IOException("REQUEST_WINDOW_ORDER");
            latest.add(seq);ids.add(id);
        }
    }

    private JSONObject summary()throws JSONException {
        return new JSONObject().put("query",VERSION).put("snapshot",ctx.snapshotSha256())
                .put("game",GAME).put("since",since).put("release",RELEASE).put("upper",upper)
                .put("pages",pages).put("scanned",scanned).put("lastSeq",lastSeq)
                .put("collected",collected).put("distinct",ids.size()).put("joined",joined)
                .put("rows",rows).put("unmeasured",failed).put("queryMs",spent);
    }

    private void save(String phase,long started)throws JSONException,IOException {
        ctx.checkpoint();
        pages++;
        spent+=SystemClock.elapsedRealtime()-started;
        JSONArray list=new JSONArray();
        for(int i=0;i<ids.size();i++)list.put(new JSONObject().put("id",ids.get(i)).put("seq",latest.get(i)));
        String body=summary().put("requests",list).toString();
        String receipt=new JSONObject().put("scope",scope).put("body",body)
                .put("sha256",V51ChecksumEngine.sha256(scope+"|"+body)).toString();
        ctx.checkpoint();
        try{
            ReportJobJournalCP12.writeAtomic(file,receipt);
            if(!receipt.equals(ReportJobJournalCP12.readAtomic(file,ReportJobJournalCP12.MAX_JSON)))
                throw new IOException("REQUEST_WINDOW_READBACK");
        }catch(IOException failed){
            throw new ReportCheckSliceR344.OutputFailure(failed);
        }
        ctx.auditWindowPages=pages;
        ctx.checkStep("RSEC-018_WINDOW_"+phase+"_"+pages);
        ctx.checkpoint();
    }

    private void scan()throws IOException,JSONException {
        long started=SystemClock.elapsedRealtime();
        long bound=pages==0?upper:lastSeq-1;
        int n;
        try(Cursor c=ctx.select(BOUNDS,new String[]{Long.toString(bound)})){
            if(!c.moveToFirst())throw new IOException("REQUEST_WINDOW_BOUNDARY");
            n=c.getInt(1);
            if(n>0)lastSeq=c.getLong(0);
            if(n<0||n>EVENTS_PER_PAGE||n>0&&(c.isNull(0)||lastSeq>bound)||c.moveToNext())
                throw new IOException("REQUEST_WINDOW_BOUNDARY");
        }
        if(n>0){
            String[] args={Long.toString(lastSeq),Long.toString(bound),GAME,Long.toString(since)};
            try(Cursor c=ctx.select(MATCHES,args)){
                while(ids.size()<LIMIT&&c.moveToNext()){
                    ctx.checkpoint();
                    String id=c.getString(0);
                    if(unique.add(id)){ids.add(id);latest.add(c.getLong(1));}
                }
            }
        }
        scanned+=n;
        collected=n<EVENTS_PER_PAGE||lastSeq==Long.MIN_VALUE||ids.size()==LIMIT;
        // Even a truly empty input must surface absent tables or columns.
        if(collected&&ids.isEmpty())try(Cursor empty=ctx.select(detailSql(0),new String[]{Integer.toString(RELEASE)})){
            if(empty.moveToFirst())throw new IOException("REQUEST_WINDOW_UNEXPECTED_DETAIL");
        }
        save("SCAN",started);
    }

    // Keep the exact two independent resource flags and every matching timing
    // row. Multiple timing rows for one request must not collapse to one vote.
    static String detailSql(int count) {
        if(count<0||count>REQUESTS_PER_PAGE)throw new IllegalArgumentException("REQUEST_WINDOW_DETAIL_SIZE");
        StringBuilder values=new StringBuilder(count==0?"SELECT NULL,0 WHERE 0":"VALUES ");
        for(int i=0;i<count;i++)values.append(i==0?"(?,":",(?,").append(i).append(')');
        return "WITH requests(attempt_id,k) AS ("+values+"),"+
                " resources AS (SELECT q.attempt_id,max(q.status<>'CANONICAL_COMMITTED') noncanonical,"+
                " max(q.status='CANONICAL_COMMITTED') canonical FROM v57_attempt_resource_r927 q"+
                " WHERE q.attempt_id IN (SELECT attempt_id FROM requests) GROUP BY q.attempt_id)"+
                " SELECT r.attempt_id,t.sample_class,"+
                "EXISTS(SELECT 1 FROM "+EVENTS+" x WHERE x.attempt_id=r.attempt_id AND x.event_type='REJECTED'),"+
                "EXISTS(SELECT 1 FROM "+EVENTS+" x WHERE x.attempt_id=r.attempt_id AND x.event_type='CANONICAL'),"+
                "COALESCE(q.noncanonical,0),COALESCE(q.canonical,0) FROM requests r"+
                " LEFT JOIN resources q ON q.attempt_id=r.attempt_id"+
                " LEFT JOIN v57_prediction_timing_r925 t ON t.attempt_id=r.attempt_id AND t.release_code=?"+
                " ORDER BY r.k";
    }

    private void join()throws IOException,JSONException {
        long started=SystemClock.elapsedRealtime();
        int n=Math.min(REQUESTS_PER_PAGE,ids.size()-joined);
        String[] args=new String[n+1];
        for(int i=0;i<n;i++)args[i]=ids.get(joined+i);
        args[n]=Integer.toString(RELEASE);
        int pos=-1;
        try(Cursor c=ctx.select(detailSql(n),args)){
            while(c.moveToNext()){
                ctx.checkpoint();
                String id=c.getString(0);
                if(pos<0||!args[pos].equals(id)){
                    if(++pos>=n||!args[pos].equals(id))throw new IOException("REQUEST_WINDOW_DETAIL_ORDER");
                }
                rows++;
                if(!"WARM_MONOTONIC".equals(c.getString(1))||c.getInt(2)>0||c.getInt(3)==0||
                        c.getInt(4)>0||c.getInt(5)==0)failed++;
            }
        }
        if(pos!=n-1)throw new IOException("REQUEST_WINDOW_MISSING_DETAIL");
        joined+=n;
        save("JOIN",started);
    }

    static String verdict(long rows,long failed,int distinct){
        // Preserve every timing row and all original failure counts. A duplicate
        // good timing cannot stand in for a missing requested attempt.
        if(rows==LIMIT&&failed==0&&distinct==LIMIT)return "COMPLETE_120";
        String result="REQUESTED="+rows+"|FAILED_OR_UNMEASURED="+failed;
        return rows==LIMIT&&failed==0?result+"|DISTINCT_REQUESTS="+distinct:result;
    }

    private static AttemptWindowR35 collect(ReportReadContextCP4 ctx,long since){
        try{
            AttemptWindowR35 reader=new AttemptWindowR35(ctx,since);
            while(!reader.collected)reader.scan();
            while(reader.joined<reader.ids.size())reader.join();
            ctx.checkpoint();
            ctx.acceptanceWindowInput=reader.summary();
            return reader;
        }catch(IOException|JSONException problem){
            throw new ReportReadContextCP4.ReportReadFailureCP4("REPORT_REQUEST_WINDOW_INVALID",problem);
        }
    }

    static String read(ReportReadContextCP4 ctx,long since){
        AttemptWindowR35 reader=collect(ctx,since);
        return verdict(reader.rows,reader.failed,reader.ids.size());
    }

    static RuntimeAttemptObservabilityR926.WarmWindow timing(ReportReadContextCP4 ctx,long since){
        AttemptWindowR35 r=collect(ctx,since);
        if(!"COMPLETE_120".equals(verdict(r.rows,r.failed,r.ids.size())))return null;
        // Re-bind each saved request to its original event in the immutable
        // snapshot. This is a bounded lookup by seq even after an interrupted
        // scan with millions of unrelated later events.
        StringBuilder selection=new StringBuilder("WITH selected(id,at_seq) AS (VALUES ");
        String[] bind=new String[2*LIMIT+3];
        for(int i=0;i<LIMIT;i++){
            if(i>0)selection.append(',');
            // rawQuery binds strings. With ANALYZE statistics SQLite 3.39
            // can compare a VALUES entry as text against the integer rowid
            // before seeking it. Restore the saved 64-bit sequence's type
            // on the parameter, leaving the indexed event column untouched.
            selection.append("(?,CAST(? AS INTEGER))");
            bind[i*2]=r.ids.get(i);
            bind[i*2+1]=Long.toString(r.latest.get(i));
        }
        bind[2*LIMIT]=GAME;
        bind[2*LIMIT+1]=Long.toString(since);
        bind[2*LIMIT+2]=Integer.toString(RELEASE);
        String requests="(SELECT e.attempt_id,e.seq AS last_seq FROM selected s CROSS JOIN "+EVENTS+" e"
                +" WHERE e.seq=s.at_seq AND e.attempt_id=s.id AND e.game_code=?"
                +" AND e.created_at>=? AND e.event_type='REQUESTED')";
        String sql=selection.append(") ").append(RuntimeAttemptObservabilityR926.requestDetailsR35(requests,true)).toString();
        return RuntimeAttemptObservabilityR926.WarmWindow.read(ctx.select(sql,bind),ctx);
    }
}
