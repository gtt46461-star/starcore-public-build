package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.util.*;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Generates only private synthetic snapshots. Uses the actual CP4 immutable reader. */
@RunWith(AndroidJUnit4.class)
public final class AttemptWindow35Test {
    static final String EVENT="v57_runtime_event_r926",GAME=ReleaseManifestR926.GAME_CODE;
    static final String CARD="v57_prediction_timing_r925",RESOURCE="v57_attempt_resource_r927";
    static final int RELEASE=BuildConfig.VERSION_CODE;
    static final String CURSOR="audit-018-window.json";

    static SQLiteDatabase make(File dir,int n,int noise,boolean failures){
        assertTrue(dir.mkdir());
        File path=new File(dir,"snapshot.db");
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)){
            db.execSQL("CREATE TABLE v57_runtime_epoch_r925(epoch_id TEXT,started_at INTEGER)");
            db.execSQL("INSERT INTO v57_runtime_epoch_r925 VALUES(?,100)",new Object[]{"release-"+RELEASE});
            db.execSQL("CREATE TABLE "+EVENT+"(seq INTEGER PRIMARY KEY,game_code TEXT,target_issue TEXT,attempt_id TEXT,event_type TEXT,created_at INTEGER)");
            db.execSQL("CREATE TABLE "+RESOURCE+"(attempt_id TEXT,started_at INTEGER,status TEXT)");
            db.execSQL("CREATE TABLE "+CARD+"(attempt_id TEXT,release_code INTEGER,sample_class TEXT)");
            db.beginTransaction();
            try{
                for(int i=1;i<=n;i++){
                    String id="id-"+i;
                    db.execSQL("INSERT INTO "+EVENT+" VALUES(?,?,'i',?,'REQUESTED',100)",new Object[]{2*i,GAME,id});
                    db.execSQL("INSERT INTO "+EVENT+" VALUES(?,?,'i',?,'CANONICAL',101)",new Object[]{2*i+1,GAME,id});
                    db.execSQL("INSERT INTO "+RESOURCE+" VALUES(?,200,'CANONICAL_COMMITTED')",new Object[]{id});
                    db.execSQL("INSERT INTO "+CARD+" VALUES(?,?,'WARM_MONOTONIC')",new Object[]{id,RELEASE});
                    db.execSQL("INSERT INTO "+CARD+" VALUES(?,?,'COLD')",new Object[]{id,RELEASE-1});
                }
                if(noise>0){
                    db.execSQL("WITH RECURSIVE x(i) AS (VALUES(1) UNION ALL SELECT i+1 FROM x WHERE i<?) INSERT INTO "+EVENT+
                            " SELECT 999+i,?,'i','other','STARTED',100 FROM x",new Object[]{noise,GAME});
                    db.execSQL("INSERT INTO "+EVENT+" VALUES(?,?,'i','','REQUESTED',100)",new Object[]{1000+noise,GAME});
                    db.execSQL("INSERT INTO "+EVENT+" VALUES(?,?,'i','old','REQUESTED',99)",new Object[]{1001+noise,GAME});
                    db.execSQL("INSERT INTO "+EVENT+" VALUES(?,'wrong','i','another','REQUESTED',100)",new Object[]{1002+noise});
                    for(int i=1;i<=Math.min(n,24);i++)
                        db.execSQL("INSERT INTO "+EVENT+" VALUES(?,?,'i',?,'REQUESTED',101)",new Object[]{1002+noise+i,GAME,"id-"+i});
                }
                if(failures){
                    db.execSQL("INSERT INTO "+EVENT+" VALUES(NULL,?,'i','id-1','REJECTED',55)",new Object[]{GAME});
                    db.execSQL("INSERT INTO "+RESOURCE+" VALUES('id-2',300,'TIMEOUT')");
                    db.execSQL("INSERT INTO "+CARD+" VALUES('id-3',?,'COLD')",new Object[]{RELEASE});
                    db.execSQL("DELETE FROM "+RESOURCE+" WHERE attempt_id='id-4'");
                    db.execSQL("DELETE FROM "+CARD+" WHERE attempt_id='id-5'");
                    db.execSQL("DELETE FROM "+EVENT+" WHERE attempt_id='id-6' AND event_type='CANONICAL'");
                }
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            db.execSQL("CREATE INDEX idx_r926_event_issue ON "+EVENT+"(game_code,target_issue,seq)");
            db.execSQL("CREATE INDEX idx_r926_event_attempt ON "+EVENT+"(attempt_id,seq)");
            db.execSQL("CREATE INDEX resource_attempt ON "+RESOURCE+"(attempt_id,started_at)");
            db.execSQL("ANALYZE");
        }
        return SQLiteDatabase.openDatabase(path.toString(),null,SQLiteDatabase.OPEN_READONLY);
    }

    static File job(){
        try{return new File(System.getProperty("java.io.tmpdir"),"r35-report-"+UUID.randomUUID()).getCanonicalFile();}
        catch(IOException ex){throw new AssertionError(ex);}
    }
    static ReportReadContextCP4 open(SQLiteDatabase db,String hash,CancellationSignal c){
        return new ReportReadContextCP4(db,"sparse",hash,12345L,new ReportReadContextCP4.RuntimeObservationCP4("{}"),
                new ReportReadContextCP4.SourceManifestCP4("{}"),c,4L<<20);
    }
    static String process(ReportReadContextCP4 ctx)throws Exception{
        String[] result={null};
        ctx.runCheck("RSEC-018",unused->{
            result[0]=RuntimeAttemptObservabilityR926.acceptanceWindowSnapshotCP4(ctx,ctx);
            return new ReportCatalogCP4.CheckResult("NOT_PROVEN","synthetic",result[0]);
        },null,ReportCheckSliceR344.CHECK_MS);
        return result[0];
    }

    @Test public void sparseReadsResumeAfterTwoCancelledEmptyPages()throws Exception{
        File dir=job(),file=new File(dir,CURSOR);
        try(SQLiteDatabase db=make(dir,121,50000,true)){
            String hash=ReportArchiveCP4.hash(new File(db.getPath()));
            long end=Long.MAX_VALUE;
            for(int n=0;n<3;n++){
                CancellationSignal signal=new CancellationSignal();
                try(ReportReadContextCP4 ctx=open(db,hash,signal)){
                    ctx.setCheckProgress(step->{if(step.startsWith("RSEC-018_WINDOW_SCAN_"))signal.cancel();});
                    try{String result=process(ctx);fail("uninterrupted, no page boundary "+result);}
                    catch(RuntimeException expected){assertTrue(expected.toString(),signal.isCanceled());}
                }
                JSONObject saved=new JSONObject(new JSONObject(ReportJobJournalCP12.readAtomic(file,65536)).getString("body"));
                assertEquals(n+1,saved.getInt("pages"));
                assertEquals(24,saved.getJSONArray("requests").length());
                assertTrue(saved.getLong("lastSeq")<end);
                end=saved.getLong("lastSeq");
            }
            try(ReportReadContextCP4 ctx=open(db,hash,new CancellationSignal())){
                assertEquals("REQUESTED=121|FAILED_OR_UNMEASURED=6",process(ctx));
            }
            assertEquals(hash,ReportArchiveCP4.hash(new File(db.getPath())));
        }
    }
    static JSONObject saved(File file)throws Exception{
        JSONObject receipt=new JSONObject(ReportJobJournalCP12.readAtomic(file,65536));
        assertEquals(receipt.getString("sha256"),V51ChecksumEngine.sha256(receipt.getString("scope")+"|"+receipt.getString("body")));
        return new JSONObject(receipt.getString("body"));
    }

    @Test public void tornOrForeignCursorFailsBeforeReturningACachedResult()throws Exception{
        File dir=job(),file=new File(dir,CURSOR);
        try(SQLiteDatabase db=make(dir,120,0,false)){
            String hash=ReportArchiveCP4.hash(new File(db.getPath()));
            try(ReportReadContextCP4 ctx=open(db,hash,new CancellationSignal())){
                assertEquals("COMPLETE_120",process(ctx));
            }
            String good=ReportJobJournalCP12.readAtomic(file,65536);
            for(int i=0;i<4;i++){
                JSONObject record=new JSONObject(good);
                if(i==1)record.put("body","{}");
                if(i==2||i==3){
                    JSONObject body=new JSONObject(record.getString("body"));
                    if(i==2)body.put("joined",119);
                    if(i==3)body.put("release",RELEASE-1);
                    record.put("body",body.toString()).put("sha256",V51ChecksumEngine.sha256(record.getString("scope")+"|"+body));
                }
                ReportJobJournalCP12.writeAtomic(file,record.toString());
                try(ReportReadContextCP4 ctx=open(db,i==0?"b".repeat(64):hash,new CancellationSignal())){
                    try{process(ctx);fail("accepted invalid cursor");}
                    catch(ReportReadContextCP4.ReportReadFailureCP4 problem){assertEquals("REPORT_REQUEST_WINDOW_INVALID",problem.code);}
                }
            }
            ReportJobJournalCP12.writeAtomic(file,good);
            try(ReportReadContextCP4 ctx=open(db,hash,new CancellationSignal())){
                ctx.setCheckProgress(s->fail("recalculated "+s));assertEquals("COMPLETE_120",process(ctx));
            }
        }
    }

    @Test public void everyInterruptedJoinRestartsAfterItsOwnRows()throws Exception{
        File dir=job(),file=new File(dir,CURSOR);
        try(SQLiteDatabase db=make(dir,120,4096,true)){
            String hash=ReportArchiveCP4.hash(new File(db.getPath()));
            for(int i=1;i<=5;i++){
                CancellationSignal signal=new CancellationSignal();
                try(ReportReadContextCP4 ctx=open(db,hash,signal)){
                    ctx.setCheckProgress(step->{if(step.startsWith("RSEC-018_WINDOW_JOIN_"))signal.cancel();});
                    try{process(ctx);fail("missing join checkpoint");}
                    catch(RuntimeException expected){assertTrue(expected.toString(),signal.isCanceled());}
                }
                JSONObject state=saved(file);
                assertEquals(24*i,state.getInt("joined"));
                assertEquals(24*i+1,state.getInt("rows"));
                assertEquals(6,state.getInt("unmeasured"));
            }
            try(ReportReadContextCP4 ctx=open(db,hash,new CancellationSignal())){
                assertEquals("REQUESTED=121|FAILED_OR_UNMEASURED=6",process(ctx));
            }
        }
    }

    @Test public void retryAllowanceDependsOnDurableForwardProgressAcrossRestart()throws Exception{
        File dir=job();
        try(SQLiteDatabase db=make(dir,120,40000,false)){
            String hash=ReportArchiveCP4.hash(new File(db.getPath()));
            for(int i=0;i<3;i++){
                try(ReportReadContextCP4 ctx=open(db,hash,new CancellationSignal());
                    ReportCheckSliceR344 slice=new ReportCheckSliceR344(ctx)){
                    assertNull(slice.next("RSEC-018"));
                    ctx.currentAuditSection=2;
                    if(i>0)assertFalse(slice.retryAfterTimeout("RSEC-018"));
                    long before=i;
                    ctx.setCheckProgress(step->{
                        if(step.startsWith("RSEC-018_WINDOW_SCAN_"))throw new IllegalStateException("PAUSE_AFTER_SCAN");
                    });
                    try{process(ctx);fail("missing pause");}
                    catch(IllegalStateException expected){assertEquals("PAUSE_AFTER_SCAN",expected.getMessage());}
                    assertEquals(before+1,ctx.auditWindowPages);
                    assertEquals(ctx.auditWindowPages,saved(new File(dir,CURSOR)).getLong("pages"));
                    assertTrue(slice.retryAfterTimeout("RSEC-018"));
                    assertFalse(slice.retryAfterTimeout("RSEC-018"));
                }
            }
            try(ReportReadContextCP4 ctx=open(db,hash,new CancellationSignal())){
                assertEquals("COMPLETE_120",process(ctx));
            }
        }
    }

    @Test public void emptyAndMissingDependencyAreDifferent()throws Exception{
        File dir=job();
        try(SQLiteDatabase db=make(dir,0,0,false);
            ReportReadContextCP4 ctx=open(db,ReportArchiveCP4.hash(new File(db.getPath())),new CancellationSignal())){
            assertEquals("REQUESTED=0|FAILED_OR_UNMEASURED=0",process(ctx));
        }
        File other=job(),path=new File(other,"snapshot.db");
        try(SQLiteDatabase ignored=make(other,0,0,false)){}
        try(SQLiteDatabase writer=SQLiteDatabase.openOrCreateDatabase(path,null)){
            writer.execSQL("DROP TABLE "+RESOURCE);
        }
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path.toString(),null,SQLiteDatabase.OPEN_READONLY);
            ReportReadContextCP4 ctx=open(db,ReportArchiveCP4.hash(path),new CancellationSignal())){
            try{process(ctx);fail("missing resource masked as zero");}
            catch(RuntimeException e){assertTrue(String.valueOf(e),String.valueOf(e).contains(RESOURCE));}
            assertNull(ctx.acceptanceWindowInput);
            assertFalse(new File(other,CURSOR).exists());
        }
    }

    private static void read(Cursor c,Map<String,List<String>> result)throws Exception{
        try(Cursor cursor=c){
            while(cursor.moveToNext()){
                JSONArray row=new JSONArray();
                for(int j=0;j<6;j++)row.put(cursor.isNull(j)?JSONObject.NULL:cursor.getString(j));
                result.computeIfAbsent(cursor.getString(0),id->new ArrayList<>()).add(row.toString());
            }
        }
    }
    static void compare(File dir,SQLiteDatabase db,String expected)throws Exception{
        String hash=ReportArchiveCP4.hash(new File(db.getPath()));
        Map<String,List<String>> legacy=new LinkedHashMap<>(),actual=new LinkedHashMap<>();
        long begin=System.nanoTime();
        read(db.rawQuery(RuntimeAttemptObservabilityR926.ACCEPTANCE_WINDOW,
                new String[]{GAME,"100",Integer.toString(RELEASE)}),legacy);
        long oldTime=System.nanoTime()-begin;
        begin=System.nanoTime();
        try(ReportReadContextCP4 ctx=open(db,hash,new CancellationSignal())){
            assertEquals(expected,process(ctx));
        }
        long elapsed=System.nanoTime()-begin;
        JSONObject state=saved(new File(dir,CURSOR));
        JSONArray ids=state.getJSONArray("requests");
        for(int i=0;i<ids.length();i+=AttemptWindowR35.REQUESTS_PER_PAGE){
            int n=Math.min(AttemptWindowR35.REQUESTS_PER_PAGE,ids.length()-i);
            String[] args=new String[n+1];
            for(int k=0;k<n;k++)args[k]=ids.getJSONObject(i+k).getString("id");
            args[n]=Integer.toString(RELEASE);
            read(db.rawQuery(AttemptWindowR35.detailSql(n),args),actual);
        }
        assertEquals(new ArrayList<>(legacy.keySet()),new ArrayList<>(actual.keySet()));
        for(String key:actual.keySet()){
            Collections.sort(actual.get(key));Collections.sort(legacy.get(key));
        }
        assertEquals(legacy,actual);
        System.out.println("R35_WINDOW_EQUIVALENT snapshot="+hash+" scanned="+state.getLong("scanned")+" pages="+
                state.getLong("pages")+" old_us="+(oldTime/1000)+" resumed_us="+(elapsed/1000)+" "+expected);
        assertEquals(hash,ReportArchiveCP4.hash(new File(db.getPath())));
    }

    @Test public void rowForRowAt4096AndRequestedBoundaries()throws Exception{
        for(int n:new int[]{0,119,120,121}){
            File dir=job();
            try(SQLiteDatabase db=make(dir,n,8200,false)){
                compare(dir,db,n>=120?"COMPLETE_120":"REQUESTED="+n+"|FAILED_OR_UNMEASURED=0");
            }
        }
        File dir=job();
        try(SQLiteDatabase db=make(dir,121,4096,true)){
            compare(dir,db,"REQUESTED=121|FAILED_OR_UNMEASURED=6");
        }
    }

    @Test public void duplicateGoodTimingCannotReplaceAMissingRequestedId()throws Exception{
        File dir=job(),path=new File(dir,"snapshot.db");
        try(SQLiteDatabase ignored=make(dir,119,0,false)){}
        try(SQLiteDatabase writer=SQLiteDatabase.openOrCreateDatabase(path,null)){
            writer.execSQL("INSERT INTO "+CARD+" VALUES('id-3',?,'WARM_MONOTONIC')",new Object[]{RELEASE});
        }
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path.toString(),null,SQLiteDatabase.OPEN_READONLY)){
            String expected="REQUESTED=120|FAILED_OR_UNMEASURED=0|DISTINCT_REQUESTS=119";
            compare(dir,db,expected);
            assertEquals(expected,RuntimeAttemptObservabilityR926.acceptanceRows(db.rawQuery(
                    RuntimeAttemptObservabilityR926.ACCEPTANCE_WINDOW,new String[]{GAME,"100",Integer.toString(RELEASE)})));
        }
    }

    @Test public void admissionFailureKeepsTheLastDurablePageAndResumesFromIt()throws Exception{
        File dir=job(),file=new File(dir,CURSOR);
        try(SQLiteDatabase db=make(dir,120,40000,true)){
            String hash=ReportArchiveCP4.hash(new File(db.getPath()));
            final StorageBudgetR31.Rejected full=new StorageBudgetR31.Rejected("INSUFFICIENT_FREE_SPACE");
            ReportNativeCP4.Control limited=new ReportNativeCP4.Control(){
                int grants;
                public boolean shouldContinue(){return true;}
                public boolean hasDiskAdmissionR31(){return true;}
                public void beforeOutputBytesR31(File destination,long bytes)throws IOException{
                    if(destination.getName().equals(CURSOR)&&++grants==2)throw full;
                }
            };
            try(ReportIoR31.Scope permit=ReportIoR31.bind(dir,limited);
                ReportReadContextCP4 ctx=open(db,hash,new CancellationSignal())){
                try{process(ctx);fail("storage rejection discarded");}
                catch(RuntimeException error){
                    try{
                        ReportCheckSliceR344.requireOutput(new IllegalStateException("nested report failure",error));
                        fail("output failure treated as a source error");
                    }catch(StorageBudgetR31.Rejected actual){assertSame(full,actual);}
                }
            }
            assertEquals(1,saved(file).getLong("pages"));
            assertEquals(8192,saved(file).getLong("scanned"));
            List<String> resumed=new ArrayList<>();
            try(ReportReadContextCP4 ctx=open(db,hash,new CancellationSignal())){
                ctx.setCheckProgress(resumed::add);
                assertEquals("REQUESTED=121|FAILED_OR_UNMEASURED=6",process(ctx));
            }
            assertEquals("RSEC-018_WINDOW_SCAN_2",resumed.get(0));
            try(Cursor absent=db.rawQuery("SELECT * FROM missing_snapshot_source",null)){
                absent.moveToFirst();fail("missing source was accepted");
            }catch(android.database.sqlite.SQLiteException unavailable){
                ReportCheckSliceR344.requireOutput(unavailable);
            }
            assertEquals(hash,ReportArchiveCP4.hash(new File(db.getPath())));
        }
    }
}
