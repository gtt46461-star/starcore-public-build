package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.nio.file.*;
import java.util.Objects;
import org.json.JSONObject;
import static org.junit.Assert.*;

/** Host only. Use the real request publisher and its atomic readback. This JVM
 * emulates the report owner and cannot measure cross-process visibility. */
public final class ObservedCatalog35Host {
    private static JSONObject request(Context app,File dir)throws Exception{
        String id=ReportExportServiceCP4.requestExport(app,ReportExportServiceCP4.ExportMode.FULL_REPORT);
        File request=new File(ReportDirectoriesCP12.root(app.getFilesDir()),"requests/"+id+".json");
        long until=System.nanoTime()+60_000_000_000L;
        String previous="";
        do{
            if(request.isFile()){
                String body=ReportJobJournalCP12.readAtomic(request,ReportJobJournalCP12.MAX_JSON);
                JSONObject row=new JSONObject(body);
                assertEquals(id,row.getString("requestId"));
                String phase=row.getString("observationState");
                if(!phase.equals(previous)){
                    previous=phase;
                    System.out.println("R35_REQUEST "+phase);
                    Files.writeString(new File(dir,"sample-"+phase+".json").toPath(),body);
                }
                if(ReportObservationR24.COMPLETE.equals(phase)){
                    assertEquals(phase,row.getJSONObject("observation").getString("observationState"));
                    return row;
                }
            }
            Thread.sleep(50);
        }while(System.nanoTime()<until);
        throw new AssertionError("Incomplete observation "+previous+" "+ReportExportServiceCP4.lastRequestOutcomeR31Q());
    }
    public static void service(Context app,ReportExportServiceCP4 worker,Runnable diagnostic)throws Exception{
        File evidence=new File(Objects.requireNonNull(System.getenv("REV35_REPORT_DIR"))).getCanonicalFile();
        var intent=request(app,evidence);
        String id=intent.getString("requestId");
        File root=ReportDirectoriesCP12.root(app.getFilesDir());
        File dir=new File(root,"jobs/"+id);
        System.out.println("R35_HOST_SERVICE one JVM, simulated Android process identity, real service worker");
        diagnostic.run();
        try{
            var start=new android.content.Intent(app,ReportExportServiceCP4.class)
                    .setAction(ReportExportServiceCP4.ACTION_EXPORT).putExtra("id",id);
            worker.onStartCommand(start,0,1);
            var owner=ReportExportServiceCP4.class.getDeclaredField("workerFuture");
            owner.setAccessible(true);
            var future=(java.util.concurrent.Future<?>)owner.get(worker);
            assertNotNull(future);
            future.get(900,java.util.concurrent.TimeUnit.SECONDS);
            File record=new File(dir,"job.json");
            if(!record.isFile())throw new AssertionError("No durable job "+ReportExportServiceCP4.lastRequestOutcomeR31Q());
            var job=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(record,65536));
            System.out.println("R35_HOST_STAGE "+job.stage+" "+job.lastReason);
            assertEquals("READY_TO_SHARE",job.stage);
            try(var lease=ReportPublicationCP12.shared(dir)){
                var index=ReportPublicationCP12.readyDeliveryR35(dir);
                assertEquals(id,index.getString("jobId"));
                assertTrue(ReportPublicationCP12.verifyPublishedZip(dir,()->true));
                ReportSemanticVerifierR31.verifyDelivery(dir,job,()->true);
                for(boolean current:new boolean[]{true,false}){
                    String page=VersionReportR35.render(index,current);
                    assertTrue(page,page.contains("96 项"));
                    for(String title:new String[]{"旧视图 29 项","研究图 18 项","逻辑表 16 项"})
                        assertTrue(page,page.contains(title));
                    Files.writeString(evidence.toPath().resolve(current?"current.txt":"old.txt"),page);
                }
                String research=VersionReportR35.research(index);
                assertTrue(research,research.contains("影子研究独立取样"));
                Files.writeString(evidence.toPath().resolve("research.txt"),research);
                System.out.println("R35_SERVICE_READBACK snapshot="+job.snapshotSha+" bytes="+index.getLong("totalVolumeBytes"));
            }
        }finally{
            try(var walk=Files.walk(root.toPath())){
                for(Path file:(Iterable<Path>)walk::iterator){
                    Path out=evidence.toPath().resolve("service").resolve(root.toPath().relativize(file));
                    if(Files.isDirectory(file))Files.createDirectories(out);
                    else if(Files.isRegularFile(file))Files.copy(file,out);
                }
            }
        }
    }
    public static void execute(Context app,DbStore store)throws Exception{
        File evidence=new File(Objects.requireNonNull(System.getenv("REV35_REPORT_DIR"))).getCanonicalFile();
        File apk=new File(System.getProperty("inspection")).getCanonicalFile();
        assertTrue(apk.isFile());
        assertEquals(apk.getPath(),app.getApplicationInfo().sourceDir);
        JSONObject intent=request(app,evidence);
        try(var journal=ReportJobJournalCP12.tryClaim(app.getFilesDir())){
            assertNotNull(journal);
            var job=journal.recoverOrCreateR31(intent.getString("requestId"),intent.getString("releaseHash"),"FULL_REPORT");
            journal.acknowledge(job.requestId,job);
            File dir=journal.directory(job);
            try{
                File snapshot=new File(dir,"snapshot.db");
                assertFalse(snapshot.exists());
                ReportNativeCP4.Control control=()->true;
                System.out.println("R35_REPORT_SYNTHETIC_PROCESS host Linux JNI SQLite backup");
                String pkg=app.getPackageName();
                ReportNativeCP4.loadForDiagnosticProcess(pkg+":diagnostics",pkg);
                File source=app.getDatabasePath(AppConfig.DB_NAME);
                assertEquals(source.getCanonicalPath(),new File(store.readable().getPath()).getCanonicalPath());
                try(var pin=ReportInputsLeaseCP12.acquire(app.getFilesDir())){
                    long at=System.currentTimeMillis();
                    ReportNativeCP4.backup(source,snapshot,32L<<20,control);
                    String digest=ReportArchiveCP4.hash(snapshot,control);
                    System.out.println("R35_REPORT_SNAPSHOT sha="+digest+" bytes="+snapshot.length()+" at="+at);
                    try(var plan=Files.newBufferedWriter(new File(dir,"host-members.jsonl").toPath());
                            var db=SQLiteDatabase.openDatabase(snapshot.getPath(),null,
                                    SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS);
                            var checkpoint=ReportExportServiceCP4.openCheckpointSourceR31(db,app.getFilesDir());
                            var keep=ReportExportServiceCP4.openKeepSourceR31(db,app.getFilesDir())){
                        ReportAttachmentClosureCP12.capture(app,db,dir,intent,control,plan,digest,snapshot.length());
                    }
                    assertEquals(digest,ReportArchiveCP4.hash(snapshot));
                    Files.copy(new File(dir,"runtime-observation.json").toPath(),new File(dir,"observations.json").toPath());
                    Files.writeString(new File(dir,"host-snapshot-time").toPath(),Long.toString(at));
                }
            }finally{
                try(var walk=Files.walk(dir.toPath())){
                    for(Path file:(Iterable<Path>)walk::iterator){
                        Path out=evidence.toPath().resolve(dir.toPath().relativize(file));
                        if(Files.isDirectory(file))Files.createDirectories(out);
                        else Files.copy(file,out);
                    }
                }
            }
        }
        new ReportCatalog35Host().fullRegisteredCatalogAndIndependentReopen();
    }
}
