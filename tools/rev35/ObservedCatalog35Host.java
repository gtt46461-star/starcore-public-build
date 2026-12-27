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
