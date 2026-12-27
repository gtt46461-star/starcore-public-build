package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.*;
import org.json.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static com.ethk3.novaonepro.VersionWindow35Test.*;
import static org.junit.Assert.*;

/** Recount the actual detail bytes, then exercise the bounded delivery path and
 * render both UI filters from the independently reopened published projection. */
public final class VersionDelivery35Test {
    @Rule public final TemporaryFolder home=new TemporaryFolder();
    static final String JOB=V51ChecksumEngine.sha256("sample35");
    static JSONObject envelope(File job)throws Exception{
        File file=new File(job,"snapshot.db");
        try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){populated(db);}
        String hash=ReportArchiveCP4.hash(file);
        JSONObject full;
        try(var db=SQLiteDatabase.openDatabase(file.toString(),null,SQLiteDatabase.OPEN_READONLY)){
            full=VersionWindowR35.capture(db,scope(db,hash),()->true);
        }
        var envelope=envelope(job,hash,full);
        assertEquals(1,envelope.getJSONObject(VersionWindowR35.KEY).getJSONObject("summary")
                .getJSONObject("rev35").getInt("durable"));
        return envelope;
    }
    static JSONObject envelope(File job,String hash,JSONObject full)throws Exception{
        String digest=V51ChecksumEngine.sha256(full.toString());
        File member=new File(job,ReportAttachmentClosureCP12.fixedPath(digest));
        assertTrue(member.getParentFile().mkdirs());
        try(var out=new FileOutputStream(member)){out.write(full.toString().getBytes(StandardCharsets.UTF_8));}
        var ref=new JSONObject().put("sha256",digest).put("bytes",member.length()).put("member",VersionWindowR35.MEMBER)
                .put("summary",full.getJSONObject("summary"));
        var totals=VersionWindowR35.reopen(job,ref,hash,THIS,()->true);
        assertEquals(hash,totals.getString("snapshot"));
        var execution=new JSONObject().put("EXECUTED",95).put("READ_ERROR",1);
        var assessment=new JSONObject().put("registeredCheckDenominator",96).put("execution",execution);
        var coverage=new JSONObject().put("jobId",JOB).put("snapshotSha256",hash)
                .put("registered",96).put("executed",95).put("readErrors",1).put("cancelled",0);
        return new JSONObject().put("jobId",JOB).put("snapshotSha256",hash).put("sourceCommit",THIS)
                .put("reportSha256",V51ChecksumEngine.sha256("body")).put("omittedPayloads","raw SQLite")
                .put("checkAssessmentR342",assessment).put("coverageR24",coverage)
                .put("sourceHealthR341",new JSONObject().put("unavailable",2).put("empty",8))
                .put(VersionWindowR35.KEY,ref);
    }
    static JSONObject deliveryIdentity(JSONObject receipt)throws Exception{
        return new JSONObject().put("jobId",JOB).put("exportR24",new JSONObject()
                .put("snapshotSha256",receipt.getString("snapshotSha256")).put("sourceCommit",THIS).put("release",RELEASE));
    }
    @Test public void rejectSameJobWithMixedExporterSources()throws Exception{
        var receipt=envelope(home.newFolder(JOB).getCanonicalFile());
        for(String key:new String[]{"snapshotSha256","sourceCommit","release"}){
            var index=deliveryIdentity(receipt);
            VersionReportR35.publish(index,receipt,JOB,()->true);
            index.getJSONObject("exportR24").put(key,"unrelated");
            assertThrows(IOException.class,()->VersionReportR35.render(index,true));
            index.remove(VersionReportR35.KEY);
            assertThrows(IOException.class,()->VersionReportR35.publish(index,receipt,JOB,()->true));
            assertFalse(index.has(VersionReportR35.KEY));
        }
    }
    @Test public void changedCountsCorruptBytesAndOldDelivery()throws Exception{
        File job=home.newFolder(JOB).getCanonicalFile();
        var receipt=envelope(job);
        var index=new JSONObject().put("jobId",JOB);
        assertTrue(VersionReportR35.render(index,false).contains("没有经过核验"));
        assertThrows(InterruptedIOException.class,()->VersionReportR35.publish(index,receipt,JOB,()->false));
        receipt.getJSONObject("coverageR24").put("executed",96);
        assertThrows(IOException.class,()->VersionReportR35.publish(index,receipt,JOB,()->true));
        assertFalse(index.has(VersionReportR35.KEY));
        JSONObject ref=receipt.getJSONObject(VersionWindowR35.KEY);
        File body=new File(job,ReportAttachmentClosureCP12.fixedPath(ref.getString("sha256")));
        try(RandomAccessFile f=new RandomAccessFile(body,"rw")){
            f.seek(f.length()/2);int b=f.read();f.seek(f.length()/2);f.write(b^1);
        }
        assertThrows(IOException.class,()->VersionWindowR35.reopen(job,ref,receipt.getString("snapshotSha256"),THIS,()->true));
    }
    @Test public void interruptedVolumesReopenAndRecoverWholeOriginalZip()throws Exception{
        File job=home.newFolder(JOB).getCanonicalFile();
        JSONObject semantic=envelope(job);
        ReportJobJournalCP12.writeAtomic(new File(job,ReportSemanticVerifierR31.RECEIPT),semantic.toString());
        File delivery=new File(job,"delivery");assertTrue(delivery.mkdir());
        File zip=new File(delivery,"STARCORE_FULL_REPORT.zip");
        try(var stream=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(zip)))){
            stream.setLevel(Deflater.NO_COMPRESSION);
            stream.putNextEntry(new ZipEntry("diagnostic-payload"));
            byte[] buffer=new byte[32768];
            for(int i=0;i<641;i++)stream.write(buffer);
            stream.closeEntry();
        }
        String hash=ReportArchiveCP4.hash(zip);long bytes=zip.length();
        assertTrue(bytes>ReportPublicationCP12.ZIP_LIMIT_R30);
        File path=new File(delivery,"index.json");
        JSONObject file=new JSONObject().put("path","delivery/"+zip.getName()).put("bytes",bytes).put("sha256",hash);
        JSONObject initial=deliveryIdentity(semantic).put("format","SCREPORT_SINGLE_ZIP_R992")
                .put("files",new JSONArray().put(file)).put("totalVolumeBytes",bytes);
        ReportJobJournalCP12.writeAtomic(path,initial.toString());
        for(int attempt:new int[]{64,130}){
            var calls=new AtomicInteger();
            long started=System.nanoTime();
            assertThrows(InterruptedIOException.class,()->ReportPublicationCP12.boundZipR30(job,()->calls.incrementAndGet()<attempt));
            long elapsed=(System.nanoTime()-started)/1000000;
            System.out.println("R35_CANCEL_PART checks="+calls+" elapsedMs="+elapsed);
            assertTrue(elapsed<2000);
            assertEquals(hash,ReportArchiveCP4.hash(zip));
            assertEquals(initial.toString(),ReportJobJournalCP12.readAtomic(path,65536));
        }
        ReportPublicationCP12.boundZipR30(job,()->true);
        var index=new JSONObject(ReportJobJournalCP12.readAtomic(path,65536));
        assertEquals(2,index.getInt("expectedVolumes"));
        assertTrue(ReportPublicationCP12.verifyPartsR30(job,index,()->true));
        String current=VersionReportR35.render(index,true),old=VersionReportR35.render(index,false);
        assertTrue(current,current.contains("5 秒内持久确认  1 / 3"));
        assertTrue(current,current.contains("95 / 96 项，读取失败 1"));
        assertTrue(current,current.contains("2 / 2，缺卷 0"));
        assertTrue(current,current.contains("raw SQLite"));
        assertTrue(old,old.contains("原版本未记录")&&old.contains("OLD_REJECT")&&!old.contains("LIMIT"));
        File joined=new File(job,"joined.zip");
        ReportPublicationCP12.saveJoinedZipR34(job,index,new ReportSafCopyCP12.Destination(){
            public OutputStream openOutputTruncating()throws IOException{return new FileOutputStream(joined);}
            public InputStream openInput()throws IOException{return new FileInputStream(joined);}
        },()->true);
        assertEquals(bytes,joined.length());assertEquals(hash,ReportArchiveCP4.hash(joined));
        try(var z=new ZipFile(joined)){assertEquals(641L*32768,z.getEntry("diagnostic-payload").getSize());}
        System.out.println("R35_RECOMBINED bytes="+bytes+" sha256="+hash);
        var last=new File(job,index.getJSONArray("files").getJSONObject(1).getString("path"));
        try(RandomAccessFile f=new RandomAccessFile(last,"rw")){f.setLength(f.length()-1);}
        assertThrows(IOException.class,()->ReportPublicationCP12.verifyPartsR30(job,index,()->true));
    }
}
