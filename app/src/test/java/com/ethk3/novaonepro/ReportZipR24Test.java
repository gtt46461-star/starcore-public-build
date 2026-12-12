package com.ethk3.novaonepro;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReportZipR24Test {
    @Test public void repeatAndRejectBadFiles() throws Exception {
        Path dir=Files.createTempDirectory("reports");
        File manifest=Files.write(dir.resolve("manifest"),new byte[]{42}).toFile();
        for(int i=0;i<3;i++){
            File f=dir.resolve("job"+i+".zip").toFile();
            try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f))){
                for(String k:new String[]{"payload","ARCHIVE_MANIFEST.jsonl"}){
                    z.putNextEntry(new ZipEntry(k));z.write(42);z.closeEntry();
                }
            }
            Thread cleanup=new Thread(()->dir.resolve("expired.tmp").toFile().delete());
            if(i==1)cleanup.start();
            ReportZipR24.verify(f,manifest,()->true);
            cleanup.join();
            assertThrows(InterruptedIOException.class,()->ReportZipR24.verify(f,manifest,()->false));
            assertThrows(IOException.class,()->ReportZipR24.verify(f,f,()->true));
        }
        File broken=Files.write(dir.resolve("broken.zip"),new byte[]{1,2}).toFile();
        assertThrows(IOException.class,()->ReportZipR24.verify(broken,manifest,()->true));
        ReportZipR24.verify(dir.resolve("job0.zip").toFile(),manifest,()->true);
    }
}
