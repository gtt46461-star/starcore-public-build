package com.ethk3.novaonepro;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class AtomicTarget35Test {
    @Rule public final TemporaryFolder root=new TemporaryFolder();
    private static File resolve(Path path,Path userZero,Path data)throws IOException{
        return ReportJobJournalCP12.atomicTarget(path.toFile(),userZero.toFile(),data.toFile());
    }
    @Test public void allowTheOsRouteOnlyWhenTheEntirePackageSuffixIsPreserved()throws Exception {
        Path data=root.newFolder("data").toPath().toRealPath();
        Path alias=Files.createSymbolicLink(data.resolveSibling("0"),data);
        Path container=Files.createDirectory(data.resolve(BuildConfig.APPLICATION_ID));
        Path owned=alias.resolve(BuildConfig.APPLICATION_ID);
        String suffix="no_backup/r344-writer-fault-spool/first.json";
        assertEquals(container.resolve(suffix).toFile(),resolve(owned.resolve(suffix),alias,data));
        assertEquals(container.resolve(suffix).toFile(),resolve(container.resolve(suffix),alias,data));
        assertFalse(Files.exists(container.resolve("no_backup")));
        assertThrows(IOException.class,()->resolve(alias.resolve(BuildConfig.APPLICATION_ID+"x").resolve(suffix),alias,data));
        assertThrows(IOException.class,()->resolve(owned.resolve("../other/body.json"),alias,data));
        Path other=root.newFolder("other").toPath();
        assertThrows(IOException.class,()->resolve(owned.resolve(suffix),alias,other));
        Path unrelated=Files.createSymbolicLink(data.resolveSibling("unrelated"),data);
        assertThrows(IOException.class,()->resolve(unrelated.resolve(BuildConfig.APPLICATION_ID).resolve(suffix),alias,data));
    }

    @Test public void rejectNestedLinkBeforeCreatingAnyDirectory()throws Exception {
        Path data=root.newFolder("data").toPath().toRealPath();
        Path alias=Files.createSymbolicLink(data.resolveSibling("0"),data);
        Path container=Files.createDirectory(data.resolve(BuildConfig.APPLICATION_ID));
        Path outside=root.newFolder("other").toPath();
        Files.createSymbolicLink(container.resolve("files"),outside);
        Path bad=alias.resolve(BuildConfig.APPLICATION_ID).resolve("files/sub/job.json");
        assertThrows(IOException.class,()->resolve(bad,alias,data));
        File linked=container.resolve("files/sub/job.json").toFile();
        IOException failure=assertThrows(IOException.class,()->ReportJobJournalCP12.writeAtomic(linked,"blocked"));
        assertEquals("REPORT_JSON_PATH",failure.getMessage());
        assertEquals(0,outside.toFile().list().length);
        Path link=Files.createSymbolicLink(container.resolve("sealed"),Files.createFile(outside.resolve("original")));
        assertThrows(IOException.class,()->resolve(alias.resolve(BuildConfig.APPLICATION_ID).resolve(link.getFileName()),alias,data));
    }
}
