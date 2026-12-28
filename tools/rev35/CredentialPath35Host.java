package com.ethk3.novaonepro;

import android.content.Context;
import android.content.ContextWrapper;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Test opaque storage bytes and the Android AtomicFile owner without any provider key. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection")
public final class CredentialPath35Host {
    @Rule public final TemporaryFolder temp=new TemporaryFolder();
    private static final String FILE="starcore-api-credential-cp12.sealed";

    private static PrivateApiCredentialCP12.DeviceStorage device(Path dir) {
        Context app=new ContextWrapper(RuntimeEnvironment.getApplication()) {
            @Override public Context getApplicationContext(){return this;}
            @Override public File getNoBackupFilesDir(){return dir.toFile();}
        };
        return new PrivateApiCredentialCP12.DeviceStorage(app);
    }
    @Test public void containerAliasAndCanonicalReopenShareTheSameLockAndEnvelope()throws Exception {
        Path real=temp.newFolder("data").toPath();
        Path container=Files.createDirectory(real.resolve("pkg"));
        Path dir=Files.createDirectory(container.resolve("no_backup"));
        Path alias=Files.createSymbolicLink(temp.getRoot().toPath().resolve("user0"),real);
        Path exposed=alias.resolve("pkg/no_backup");
        var owner=device(exposed);
        assertEquals("",owner.read());
        owner.write("opaque-1");
        assertEquals("opaque-1",device(dir).read());
        device(dir).write("opaque-2");
        assertEquals("opaque-2",device(exposed).read());
        assertEquals("opaque-2",Files.readString(dir.resolve(FILE)));
        assertEquals(2,dir.toFile().list().length);
    }

    @Test public void interruptedLegacyReplacementReadsCommittedEnvelope()throws Exception {
        Path dir=temp.newFolder("no_backup").toPath();
        device(dir).write("original");
        Files.move(dir.resolve(FILE),dir.resolve(FILE+".bak"));
        assertEquals("original",device(dir).read());
        assertEquals("original",device(dir).read());
    }

    @Test public void unreadableAndIncompleteAreNeverReturnedAsReady()throws Exception{
        Path dir=temp.newFolder("no_backup").toPath();
        Files.writeString(dir.resolve(FILE+".new"),"uncommitted");
        assertEquals("",device(dir).read());
        Files.writeString(dir.resolve(FILE),"x".repeat(2049));
        assertThrows(IOException.class,()->device(dir).read());
        assertEquals(2049,Files.size(dir.resolve(FILE)));
    }

    @Test public void linksInsideContainerAreRejectedForBothReadsAndWrites()throws Exception {
        Path container=temp.newFolder("pkg").toPath();
        Path outside=temp.newFolder("unrelated").toPath();
        Path dir=Files.createSymbolicLink(container.resolve("no_backup"),outside);
        assertThrows(IOException.class,()->device(dir).read());
        assertThrows(IOException.class,()->device(dir).write("untrusted"));
        assertEquals(0,outside.toFile().list().length);
        Path target=Files.writeString(outside.resolve("other"),"unchanged");
        for(String name:new String[]{FILE,FILE+".bak",FILE+".new","starcore-api-credential-cp12.lock"}){
            for(Path to:new Path[]{target,outside.resolve("missing")}){
                Path isolated=Files.createDirectory(temp.newFolder().toPath().resolve("no_backup"));
                Path link=Files.createSymbolicLink(isolated.resolve(name),to);
                assertThrows(name,IOException.class,()->device(isolated).read());
                assertThrows(name,IOException.class,()->device(isolated).write("untrusted"));
                assertTrue(Files.isSymbolicLink(link));
                assertEquals("unchanged",Files.readString(target));
                assertFalse(Files.exists(outside.resolve("missing")));
            }
        }
    }
}
