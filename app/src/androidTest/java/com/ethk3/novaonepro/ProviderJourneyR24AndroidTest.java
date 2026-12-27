package com.ethk3.novaonepro;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.zip.ZipFile;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** Cross-process diagnostic export on a disposable, offline inspection emulator.
 * Never accepts an alternate package, a synthetic ready file or a replacement
 * request. No device or natural performance assertions are made. */
public final class ProviderJourneyR24AndroidTest {
    private static final String TAG="R24AndroidArchive";
    static String digest(InputStream input,long expected)throws Exception{
        assertNotNull(input);
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        byte[] block=new byte[65536];long count=0;
        try(InputStream stream=input){
            for(int n;(n=stream.read(block))>=0;){
                hash.update(block,0,n);count+=n;
            }
        }
        assertTrue(count>0);assertEquals(expected,count);
        return ReportArchiveCP4.hex(hash.digest());
    }

    private static Uri uri(Context app,String id,String name){
        return new Uri.Builder().scheme("content").authority(app.getPackageName()+".diagnostic.reports")
                .appendPath("r981").appendPath(id).appendPath(name).build();
    }

    // Read the exact granted bytes without deriving the result from the
    // exporter's in-memory index or its verification flag.
    static String consume(Context app,String id,File job,JSONObject index)throws Exception{
        assertEquals(id,index.getString("jobId"));
        File catalog=new File(job,"delivery/index.json");
        assertEquals(digest(new FileInputStream(catalog),catalog.length()),
                digest(app.getContentResolver().openInputStream(uri(app,id,"index.json")),catalog.length()));
        boolean split=ReportPublicationCP12.ZIP_PART_FORMAT_R30.equals(index.getString("format"));
        if(!split)assertEquals("SCREPORT_SINGLE_ZIP_R992",index.getString("format"));
        var files=index.getJSONArray("files");
        int n=files.length();
        long bytes=index.getLong("totalVolumeBytes");
        assertTrue(bytes>0);
        if(split){
            assertEquals(bytes,index.getLong("zipBytes"));
            assertTrue(n>=2&&n<=128);
            assertEquals(n,index.getInt("expectedVolumes"));
            assertEquals(n,index.getInt("exportedVolumes"));
            assertEquals(0,index.getInt("omittedVolumes"));
        }else assertEquals(1,n);
        String expected=split?index.getString("zipSha256"):files.getJSONObject(0).getString("sha256");
        File cache=app.getCacheDir();
        assertTrue(bytes<cache.getUsableSpace()/2);
        File assembled=File.createTempFile("inspection-readback-",".zip",cache);
        long offset=0;
        try{
            try(var out=new java.io.BufferedOutputStream(new java.io.FileOutputStream(assembled))){
                byte[] block=new byte[65536];
                for(int i=0;i<n;i++){
                    JSONObject row=files.getJSONObject(i);
                    String name="STARCORE_FULL_REPORT.zip"+(split?String.format(java.util.Locale.ROOT,".part%02d",i+1):"");
                    assertEquals(name,row.getString("name"));
                    assertEquals("delivery/"+name,row.getString("path"));
                    assertEquals(split?"ZIP_PART":"SINGLE_ZIP",row.getString("kind"));
                    if(split){
                        assertEquals(i+1,row.getInt("partNumber"));
                        assertEquals(offset,row.getLong("offset"));
                    }
                    long length=row.getLong("bytes");
                    assertTrue(length>0&&length<=bytes-offset);
                    String partHash=row.getString("sha256");
                    File original=ReportArchiveVerifierCP12.inside(job,row.getString("path"));
                    assertEquals(partHash,digest(new FileInputStream(original),length));
                    MessageDigest hash=MessageDigest.getInstance("SHA-256");
                    long count=0;
                    try(InputStream in=app.getContentResolver().openInputStream(uri(app,id,name))){
                        assertNotNull(in);
                        for(int k;(k=in.read(block))>=0;){
                            assertTrue(k>0&&count<=length-k);
                            hash.update(block,0,k);out.write(block,0,k);count+=k;
                        }
                    }
                    assertEquals(length,count);
                    assertEquals(partHash,ReportArchiveCP4.hex(hash.digest()));
                    offset+=count;
                }
            }
            assertEquals(bytes,offset);
            String actual=digest(new FileInputStream(assembled),bytes);
            assertEquals(expected,actual);
            try(ZipFile delivery=new ZipFile(assembled)){
                assertNotNull(delivery.getEntry("source-input-r24.json"));
                assertNotNull(delivery.getEntry("R30_REPORT.json"));
            }
            Log.i(TAG,"volumes="+n+" format="+index.getString("format"));
            return "verified job="+id+" bytes="+bytes+" sha256="+actual;
        }finally{assertTrue("remove only the isolated readback",assembled.delete());}
    }

    @Test public void receiveOwnRawZip()throws Exception{
        var args=InstrumentationRegistry.getArguments();
        assertEquals("true",args.getString("r31qRealService"));
        assertTrue(args.getString("r30Sandbox","").matches("A30-exp-[a-f0-9]{20}"));
        assertTrue(Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish"));
        var inst=InstrumentationRegistry.getInstrumentation();
        Context app=inst.getTargetContext().getApplicationContext();
        assertEquals("com.starcore.research.r13.inspection",app.getPackageName());
        assertEquals(1,Settings.Global.getInt(app.getContentResolver(),Settings.Global.AIRPLANE_MODE_ON,0));
        assertTrue(BuildConfig.VERSION_CODE > 577311414);
        assertEquals(BuildConfig.VERSION_CODE,app.getPackageManager().getPackageInfo(app.getPackageName(),0).getLongVersionCode());
        String source=args.getString("r24Source","");
        assertTrue(source.matches("[0-9a-f]{40}"));
        File apk=new File(app.getApplicationInfo().sourceDir);
        assertEquals(args.getString("r24Apk"),digest(new FileInputStream(apk),apk.length()));
        DbStore db=new DbStore(app);
        try{
            long until=SystemClock.elapsedRealtime()+900000L;
            do{
                db.requestLegacySchemaMigrationR31();
                if(db.coordinatorR36().isLegacyRuntimeSchemaReady())break;
                Thread.sleep(800);
            }while(SystemClock.elapsedRealtime()<until);
            assertTrue("SCHEMA_OWNER_NOT_READY",db.coordinatorR36().isLegacyRuntimeSchemaReady());
            if("true".equals(args.getString("r24MatrixExercise","false"))){
                com.ethk3.novaonepro.strategyv2.ReportMatrixExerciseR24.beforeExport(app,db,until);
                Log.i(TAG,"ISOLATED_MATRICES_R24 SOURCE_ROWS=1200 PUBLISHED=2 RETRIED=2");
            }
            inst.runOnMainSync(()->app.startActivity(new Intent(app,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
            Thread.sleep(3000);
            String request=ReportExportServiceCP4.requestExport(app,ReportExportServiceCP4.ExportMode.FULL_REPORT,true);
            File ack=new File(ReportDirectoriesCP12.root(app.getFilesDir()),"requests/"+request+".ack.json");
            String stage="UNSEEN";JSONObject state=null;
            until=SystemClock.elapsedRealtime()+4500000L;
            do{
                if(ack.isFile()){
                    state=new JSONObject(ReportJobJournalCP12.readAtomic(ack,65536));
                    String now=state.getString("stage");
                    if(!now.equals(stage))Log.i(TAG,"request="+request+" stage="+now);
                    stage=now;
                    assertFalse("failure "+stage+" "+state.optString("reason"),
                            "FAILED".equals(stage)||"CANCELLED".equals(stage));
                    if("READY_TO_SHARE".equals(stage))break;
                }else assertNull(ReportRequestStatusR31.failure(request));
                Thread.sleep(3000);
            }while(SystemClock.elapsedRealtime()<until);
            assertNotNull(state);assertEquals("READY_TO_SHARE",stage);
            String id=state.getString("jobId");
            File job=ReportPublicationCP12.job(app.getFilesDir(),id);
            var done=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(job,"job.json"),65536));
            assertEquals(request,done.requestId);assertEquals(id,done.jobId);assertEquals("READY_TO_SHARE",done.stage);
            assertTrue(ReportPublicationCP12.verifyPublishedZip(job,()->true));
            ReportSemanticVerifierR31.verifyDelivery(job,done,()->true);
            JSONObject receipt=new JSONObject(ReportJobJournalCP12.readAtomic(new File(job,ReportSemanticVerifierR31.RECEIPT),65536));
            assertEquals(source,receipt.getString("sourceCommit"));
            assertEquals(id,receipt.getString("jobId"));assertEquals(96,receipt.getJSONObject("checks").length());
            assertTrue(receipt.getBoolean("rawEvidence"));
            var layer=receipt.getJSONObject(ReportLayersR24.KEY);
            assertEquals("SNAPSHOT_READ",layer.getJSONObject("journey").getString("stage"));
            assertEquals(0,layer.getJSONObject("metrics").getJSONArray("unsupportedClaims").length());
            assertFalse(layer.getBoolean("canGrant"));assertFalse(layer.getBoolean("independentFutureAccepted"));
            JSONObject index;
            int polls=0;
            for(;;){
                try{
                    index=ReportPublicationCP12.grantedDeliveryR24(job,System.currentTimeMillis());
                    break;
                }catch(Exception error){
                    if(!ReportPublicationCP12.retryDelivery(error)||SystemClock.elapsedRealtime()>=until) throw error;
                    polls=CompleteReportFileR927.nextDeliveryPoll(polls);
                    Log.i(TAG,"RETRY_DELIVERY "+polls+" "+error.getClass().getSimpleName());
                    Thread.sleep(polls<1200?750:5000);
                }
            }
            String trace=consume(app,id,job,index);
            Log.i(TAG,trace);
            System.out.println("R24_PROVIDER "+trace+" scope=ISOLATED");
        }finally{db.close();}
    }
}
