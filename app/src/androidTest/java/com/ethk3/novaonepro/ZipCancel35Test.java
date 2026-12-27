package com.ethk3.novaonepro;

import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.*;
import org.json.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class ZipCancel35Test {
    @Rule public final TemporaryFolder temp=new TemporaryFolder();
    private File job,zip,index;
    private String initial;
    private void prepare(int chunks)throws Exception{
        job=temp.newFolder(VersionDelivery35Test.JOB).getCanonicalFile();
        File delivery=new File(job,"delivery");assertTrue(delivery.mkdir());
        zip=new File(delivery,"STARCORE_FULL_REPORT.zip");index=new File(delivery,"index.json");
        try(var out=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(zip)))){
            out.setLevel(Deflater.NO_COMPRESSION);out.putNextEntry(new ZipEntry("original"));
            byte[] b=new byte[32768];for(int i=0;i<chunks;i++){b[0]=(byte)i;out.write(b);}
            out.closeEntry();
        }
        var item=new JSONObject().put("path","delivery/"+zip.getName())
                .put("sha256",ReportArchiveCP4.hash(zip)).put("bytes",zip.length());
        initial=new JSONObject().put("format","SCREPORT_SINGLE_ZIP_R992").put("files",new JSONArray().put(item))
                .put("totalVolumeBytes",zip.length()).toString();
        ReportJobJournalCP12.writeAtomic(index,initial);
    }
    private void original()throws Exception{
        assertEquals(initial,ReportJobJournalCP12.readAtomic(index,65536));
        assertTrue(zip.isFile());assertEquals(new JSONObject(initial).getJSONArray("files").getJSONObject(0)
                .getString("sha256"),ReportArchiveCP4.hash(zip));
    }
    @Test public void cancelOnSingleZipWithoutSemanticsDoesNotRewriteAnyPointer()throws Exception{
        prepare(1);
        assertThrows(InterruptedIOException.class,()->ReportPublicationCP12.boundZipR30(job,()->false));
        original();
        assertTrue(ReportPublicationCP12.boundZipR30(job,()->true)>zip.length());
        assertEquals(1,new JSONObject(ReportJobJournalCP12.readAtomic(index,65536)).getInt("expectedVolumes"));
    }
    @Test public void threadInterruptionAlsoKeepsTheWholeOriginal()throws Exception{
        prepare(2);
        try{
            Thread.currentThread().interrupt();
            assertThrows(InterruptedIOException.class,()->ReportPublicationCP12.boundZipR30(job,()->true));
            assertTrue(Thread.currentThread().isInterrupted());
        }finally{Thread.interrupted();}
        original();
    }
    @Test public void cancellationWhileVerifyingTheLastWrittenBlockCannotPublishAPart()throws Exception{
        prepare(641);
        var stopped=new AtomicBoolean();
        var monitor=new ReportNativeCP4.Control(){
            long hashed;
            @Override public boolean shouldContinue(){return !stopped.get();}
            @Override public void onHashedBytes(long n){
                hashed+=n;if(hashed>=ReportPublicationCP12.ZIP_LIMIT_R30)stopped.set(true);
            }
        };
        assertThrows(InterruptedIOException.class,()->ReportPublicationCP12.boundZipR30(job,monitor));
        assertTrue(stopped.get());
        assertFalse(new File(zip.getPath()+".part01").exists());
        original();
    }
    @Test public void alreadyPublishedIndexIsImmutableEvenOnRetry()throws Exception{
        prepare(1);
        File published=new File(job,"published.json");
        ReportJobJournalCP12.writeAtomic(published,"{}");
        IOException immutable=assertThrows(IOException.class,()->ReportPublicationCP12.boundZipR30(job,()->true));
        assertEquals("REPORT_PUBLISHED_IMMUTABLE",immutable.getMessage());
        assertEquals("{}",ReportJobJournalCP12.readAtomic(published,4096));
        original();
    }
    @Test public void admittedStreamMayStillRunOutOfSpace()throws Exception{
        prepare(641);
        var full=new ReportNativeCP4.Control(){
            @Override public boolean shouldContinue(){return true;}
            @Override public boolean hasDiskAdmissionR31(){return true;}
            @Override public OutputStream protectOutput(File file,OutputStream sink){
                return new FilterOutputStream(sink){
                    int written;
                    @Override public void write(byte[] b,int off,int length)throws IOException{
                        if(written>=65536)throw new IOException("ENOSPC_SIMULATED");
                        out.write(b,off,length);written+=length;
                    }
                };
            }
        };
        IOException failure=assertThrows(IOException.class,()->ReportPublicationCP12.boundZipR30(job,full));
        assertEquals("ENOSPC_SIMULATED",failure.getMessage());
        assertFalse(new File(zip.getPath()+".part01").exists());
        assertEquals(65536,new File(zip.getPath()+".part01.partial").length());
        original();
        ReportPublicationCP12.boundZipR30(job,()->true);
        var parts=new JSONObject(ReportJobJournalCP12.readAtomic(index,65536));
        assertEquals(2,parts.getInt("exportedVolumes"));
        assertTrue(ReportPublicationCP12.verifyPartsR30(job,parts,()->true));
    }
}
