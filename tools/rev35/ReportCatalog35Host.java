package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** Execute the complete registered catalog on an external immutable test copy.
 * Missing observations are left missing. A partial input is never a release test. */
public final class ReportCatalog35Host {
    @Test public void fullRegisteredCatalogAndIndependentReopen()throws Exception{
        File dir=new File(Objects.requireNonNull(System.getenv("REV35_REPORT_DIR"))).getCanonicalFile();
        File path=new File(dir,"snapshot.db");
        String hash=ReportArchiveCP4.hash(path);
        String manifest=Files.readString(new File(dir,ReportCoverageR24.SOURCE).toPath());
        assertEquals(hash,new JSONObject(manifest).getString("snapshotSha256"));
        String observations=Files.readString(new File(dir,"observations.json").toPath());
        File stamp=new File(dir,"host-snapshot-time");
        long at=stamp.isFile()?Long.parseLong(Files.readString(stamp.toPath())):new JSONObject(manifest).getLong("capturedAt");
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path.toString(),null,SQLiteDatabase.OPEN_READONLY);
            ReportReadContextCP4 ctx=new ReportReadContextCP4(db,hash,hash,at,
                    new ReportReadContextCP4.RuntimeObservationCP4(observations),new ReportReadContextCP4.SourceManifestCP4(manifest),
                    new CancellationSignal(),8L<<20)){
            ctx.setCheckProgress(s->System.out.println("R35_CATALOG_STEP "+s));
            long start=System.nanoTime();
            var result=ReportCatalogCP4.write(ctx,dir,(phase,completed)->{
                if(phase.startsWith("CHECK:"))System.out.println("R35_CATALOG "+phase+" "+completed);
            });
            ctx.finishArtifacts();
            assertEquals(96,result.checks);
            Set<String> keys=new LinkedHashSet<>(),executed=new LinkedHashSet<>();
            int readErrors=0;
            for(File page:result.indexFiles){
                assertTrue(page.isFile()&&page.length()<=ReportCatalogCP4.PAGE_UTF8_BYTES);
                try(BufferedReader reader=Files.newBufferedReader(page.toPath(),StandardCharsets.UTF_8)){
                    for(String line;(line=reader.readLine())!=null;){
                        JSONObject row=new JSONObject(line);
                        String kind=row.getString("kind");
                        if(kind.equals("check_contract"))assertTrue(keys.add(row.getString("id")));
                        if(!kind.equals("check_result"))continue;
                        String id=row.getString("id");
                        assertTrue(executed.add(id));
                        if(row.getString("execution_state").equals("READ_ERROR")){
                            readErrors++;
                            System.out.println("R35_CATALOG_ERROR "+id+" "+row.optString("reason"));
                        }
                    }
                }
            }
            assertEquals(96,keys.size());assertEquals(keys,executed);
            System.out.println("R35_CATALOG_REOPEN "+hash+" checks="+keys.size()+" readErrors="+readErrors+
                    " queryErrors="+result.queryErrors+" sourceFailures="+ctx.sourceFailuresR341().size()+
                    " files="+result.indexFiles.size()+" ms="+(System.nanoTime()-start)/1000000L);
            if(!ctx.sourceFailuresR341().isEmpty())System.out.println("R35_SOURCE_FAILURES "+ctx.sourceFailuresR341());
            File summary=ReportCatalogCP4.writeReadableSummary(dir,result,()->true);
            assertTrue(summary.isFile()&&summary.length()>0);
            assertEquals(hash,ReportArchiveCP4.hash(path));
            if("1".equals(System.getenv("REV35_EXPECT_HEALTHY"))){
                assertEquals(0,readErrors);
                assertEquals(0,result.queryErrors);
                assertTrue(ctx.sourceFailuresR341().isEmpty());
            }
        }
    }
}
