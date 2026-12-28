package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** Reopen a frozen private Android report on JDBC. Never open a live database. */
public final class TaskReport35Host {
    @SuppressWarnings("unchecked")
    @Test public void fullLivenessIsRenderedInR30AndR26RetainsItsMetrics() throws Exception {
        File d=new File(Objects.requireNonNull(System.getenv("REV35_REPORT_DIR"))).getCanonicalFile();
        File file=new File(d,"snapshot.db");
        String sourceText=Files.readString(new File(d,"source-manifest.json").toPath());
        JSONObject source=new JSONObject(sourceText);
        String jobId=new JSONObject(Files.readString(new File(d,"job.json").toPath())).getString("jobId");
        assertEquals(source.getString("snapshotSha256"),ReportArchiveCP4.hash(file));
        Map<String,Object> bind=(Map<String,Object>)JsonR27.parse(sourceText);
        bind.put("reportJobId",jobId);
        try(var db=SQLiteDatabase.openDatabase(file.toString(),null,SQLiteDatabase.OPEN_READONLY)){
            var signal=new CancellationSignal();
            long start=System.nanoTime();
            var input=ReportSnapshotR30.capture(db,bind,signal);
            System.out.println("CAPTURE ms="+(System.nanoTime()-start)/1000000+" issues="+input.errors.size());
            var sink=new StringWriter();
            RuntimeReportR26.writeSnapshot(db,source,Collections.emptyList(),signal,s->{},sink);
            System.out.println("BOTH ms="+(System.nanoTime()-start)/1000000);
            var doc=new JSONObject(sink.toString());
            assertFalse(doc.optString("captureFactsError"),doc.has("captureFactsError"));
            File output=new File(d,"r26.json");
            Files.writeString(output.toPath(),sink.toString());
            assertNotNull(input.errors.toString(),input.data.get("taskLiveness"));
            var chapter=ReportR27.chaptersR30(input).get(3);
            var tasks=((Map<String,Object>)chapter.get("data")).get("taskLiveness");
            assertEquals(input.data.get("taskLiveness"),tasks);
            assertTrue(tasks instanceof Map);
            assertTrue(((Map<?,?>)tasks).containsKey("summary"));
            var sections=doc.getJSONArray("sections");
            var found=new HashSet<String>();
            for(int row=0;row<sections.length();row++){
                String id=sections.getJSONObject(row).optString("sectionId");
                if(!id.isEmpty())found.add(id);
            }
            assertTrue(found.contains("FAIR_CAPABILITY_SERVICE"));
            assertTrue(found.contains("CONTINUOUS_RUNTIME"));
            var cancelled=new CancellationSignal();
            cancelled.cancel();
            assertThrows(android.os.OperationCanceledException.class,()->
                    RuntimeReportR26.writeSnapshot(db,source,Collections.emptyList(),cancelled,s->{},new StringWriter()));
            System.out.println("BODIES tasks="+V51ChecksumEngine.sha256(JsonR27.write(input.data.get("taskLiveness")))+" output="+ReportArchiveCP4.hash(output));
        }
        assertEquals(source.getString("snapshotSha256"),ReportArchiveCP4.hash(file));
    }
}
