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

    @Test public void receiveOwnRawZip()throws Exception{
        var args=InstrumentationRegistry.getArguments();
        assertEquals("true",args.getString("r31qRealService"));
        assertTrue(args.getString("r30Sandbox","").matches("A30-exp-[a-f0-9]{20}"));
        assertTrue(Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish"));
        var inst=InstrumentationRegistry.getInstrumentation();
        Context app=inst.getTargetContext().getApplicationContext();
        assertEquals("com.starcore.research.r13.inspection",app.getPackageName());
        assertEquals(1,Settings.Global.getInt(app.getContentResolver(),Settings.Global.AIRPLANE_MODE_ON,0));
        assertEquals(577311306L,app.getPackageManager().getPackageInfo(app.getPackageName(),0).getLongVersionCode());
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
            var files=ReportPublicationCP12.delivery(job).getJSONArray("files");
            assertEquals(1,files.length());
            JSONObject member=files.getJSONObject(0);
            assertEquals("delivery/STARCORE_FULL_REPORT.zip",member.getString("path"));
            ReportPublicationCP12.grant(job,System.currentTimeMillis());
            Uri uri=new Uri.Builder().scheme("content").authority(app.getPackageName()+".diagnostic.reports")
                    .appendPath("r981").appendPath(id).appendPath(member.getString("name")).build();
            long bytes=member.getLong("bytes");
            String actual=digest(app.getContentResolver().openInputStream(uri),bytes);
            assertEquals(member.getString("sha256"),actual);
            File zip=new File(job,member.getString("path"));
            assertEquals(actual,digest(new FileInputStream(zip),bytes));
            try(ZipFile delivery=new ZipFile(zip)){
                assertNotNull(delivery.getEntry("source-input-r24.json"));
                assertNotNull(delivery.getEntry("R30_REPORT.json"));
            }
            String trace="verified job="+id+" bytes="+bytes+" sha256="+actual;
            Log.i(TAG,trace);
            System.out.println("R24_PROVIDER "+trace+" scope=ISOLATED");
        }finally{db.close();}
    }
}
