package com.ethk3.novaonepro;

import android.content.Context;
import android.content.ContextWrapper;
import android.system.Os;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.IOException;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Isolated inspection runner only. Never open an installed user's credential file. */
public final class CredentialPath35Test {
    private static Context app() {
        var instrument=InstrumentationRegistry.getInstrumentation();
        assumeTrue(instrument instanceof R30FaultAndroidRunner);
        assumeTrue("com.starcore.research.r13.inspection".equals(BuildConfig.APPLICATION_ID));
        assumeTrue(!"true".equals(InstrumentationRegistry.getArguments().getString("r31qRealService")));
        return instrument.getTargetContext();
    }

    private static Context fixture(Context context,File dir) {
        return new ContextWrapper(context) {
            @Override public Context getApplicationContext(){return this;}
            @Override public File getNoBackupFilesDir(){return dir;}
        };
    }
    @Test public void deviceOwnerUsesAndroidKeyStoreReopensAndRejectsInvalidReplacement()throws Exception {
        Context context=app();
        File dir=new File(context.getNoBackupFilesDir(),"r35-independent-owner/no_backup");
        assertTrue(dir.isDirectory()||dir.mkdirs()||dir.isDirectory());
        Context target=fixture(context,dir);
        var owner=new PrivateApiCredentialCP12(new PrivateApiCredentialCP12.DeviceStorage(target));
        String phase=InstrumentationRegistry.getArguments().getString("r35OwnerPhase","roundtrip");
        assertTrue("roundtrip".equals(phase)||"reopen".equals(phase));
        String input="LocalFixture35TestOnly";
        if("roundtrip".equals(phase))owner.configure(input.toCharArray());
        else owner.load();
        assertEquals("READY",owner.state());
        assertTrue(input.equals(owner.get()));
        String original=new PrivateApiCredentialCP12.DeviceStorage(target).read();
        assertTrue(original.startsWith("SC_API_CREDENTIAL_RSA_V1|"));
        assertFalse(original.contains(input));
        assertThrows(IOException.class,()->owner.configure("!".toCharArray()));
        var second=new PrivateApiCredentialCP12(new PrivateApiCredentialCP12.DeviceStorage(
                fixture(context,dir.getCanonicalFile())));
        second.load();
        assertEquals("READY",second.state());
        assertTrue(input.equals(second.get()));
        assertTrue(original.equals(new PrivateApiCredentialCP12.DeviceStorage(target).read()));
    }

    @Test public void redirectedAtomicMemberNeverReadsOrWritesAnotherOwner()throws Exception {
        Context context=app();
        File dir=new File(context.getNoBackupFilesDir(),UUID.randomUUID()+"/no_backup");
        assertTrue(dir.mkdirs());
        File other=new File(dir.getParentFile(),"other");
        assertTrue(other.createNewFile());
        File link=new File(dir,"starcore-api-credential-cp12.sealed.bak");
        Os.symlink(other.getAbsolutePath(),link.getAbsolutePath());
        var device=new PrivateApiCredentialCP12.DeviceStorage(fixture(context,dir));
        assertThrows(IOException.class,device::read);
        assertThrows(IOException.class,()->device.write("never"));
        assertEquals(0L,other.length());
        assertEquals(other.getCanonicalFile(),link.getCanonicalFile());
    }
}
