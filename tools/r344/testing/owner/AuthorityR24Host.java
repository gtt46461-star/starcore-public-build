package com.ethk3.novaonepro.r952;

import android.app.Application;
import android.os.Debug;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.crypto.Cipher;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowStatFs;
import static org.junit.Assert.*;

/** Runs one closed engineering fixture per process, with the repository JVM identity.
 * It never issues an Android acceptance event. No transport or service is started. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,shadows={ShadowReopenR24Host.HostBlocks.class,ShadowReopenR24Host.RealDirectorySync.class,
        ShadowReopenR24Host.RealHostElapsed.class,AuthorityR24Host.CpuClock.class,AuthorityR24Host.HostJce.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class AuthorityR24Host {
    @Implements(Debug.class)
    public static final class CpuClock {
        @Implementation public static long threadCpuTimeNanos(){
            return java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
        }
    }

    // Linux does not provide AndroidKeyStore. Only the local fixture uses a fresh, ephemeral RSA key.
    @Implements(className="com.ethk3.novaonepro.PrivateApiCredentialCP12$DeviceStorage",isInAndroidSdk=false)
    public static final class HostJce {
        private java.security.KeyPair pair;
        @Implementation public byte[] encrypt(byte[] plain)throws Exception{
            if(pair==null){
                var g=java.security.KeyPairGenerator.getInstance("RSA");
                g.initialize(2048);pair=g.generateKeyPair();
            }
            var c=Cipher.getInstance("RSA/ECB/PKCS1Padding");
            c.init(Cipher.ENCRYPT_MODE,pair.getPublic());return c.doFinal(plain);
        }
        @Implementation public byte[] decrypt(byte[] sealed)throws Exception{
            var c=Cipher.getInstance("RSA/ECB/PKCS1Padding");
            c.init(Cipher.DECRYPT_MODE,pair.getPrivate());return c.doFinal(sealed);
        }
    }
    static void prepare(Application app)throws Exception{
        String id=app.getPackageName();
        var pkg=app.getPackageManager().getPackageInfo(id,0);
        assertEquals(ReleaseManifestR926.APPLICATION_ID,id);
        assertEquals(ReleaseManifestR926.VERSION_NAME,pkg.versionName);
        assertEquals(ReleaseManifestR926.VERSION_CODE,pkg.versionCode);
        assertTrue(V51CandidateRealGateR915.releaseBoundary());
        ReleaseIdentityR815.assertBuildConfig();
        assertFalse(app.getDatabasePath(AppConfig.DB_NAME).isFile());
        Object assets=app.getAssets();
        assertTrue((int)assets.getClass().getMethod("addAssetPath",String.class)
                .invoke(assets,System.getProperty("inspection"))>0);
        File root=app.getDataDir().getCanonicalFile();
        var fs=Files.getFileStore(root.toPath());
        int unit=ShadowStatFs.BLOCK_SIZE;
        ShadowStatFs.registerStats(root,Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getTotalSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUnallocatedSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUsableSpace()/unit)));
        var stored=new CountDownLatch(1);
        var saved=new AtomicBoolean();
        KeyProvider.configureAsync(app,"R344SyntheticProviderFixture281406".toCharArray(),
                (ok,why)->{saved.set(ok);stored.countDown();});
        assertTrue(stored.await(25,TimeUnit.SECONDS)&&saved.get());
        assertTrue(KeyProvider.policyReady());
        assertTrue(BuildIdentity.isBetCompatible(BuildIdentity.verify(app)));
        System.out.println("R24_HOST_CONTROL_ONLY "+BuildConfig.SOURCE_COMMIT_R26+
                " "+pkg.versionName+" no_device_no_release_no_natural_quality");
    }
    @Test public void isolatedOwner()throws Exception{
        var app=RuntimeEnvironment.getApplication();
        var worker=Executors.newSingleThreadExecutor();
        try{worker.submit(()->{
            prepare(app);
            var gates=new OriginalGateR24AndroidTest();
            switch(System.getProperty("r24.control")){
                case "gate": gates.onlyControlledOriginalMayAct();break;
                case "rollback": gates.failedOwnerRetainsTheOriginalButNeverATrade();break;
                case "trade": gates.legacyTradeBlocksEvenWithoutACanonicalReceipt();break;
                case "canonical": gates.canonicalReceiptBlocksEvenWithoutALegacyTradeRow();break;
                case "after": gates.afterDrawBlocksTheExactPreDrawDecision();break;
                case "paired":
                    try(var isolated=new PairedAuthorityR24AndroidTest(true,1,true)){
                        isolated.exerciseOwner();
                    }
                    break;
                case "comparison":
                case "unsupported":
                    boolean support="unsupported".equals(System.getProperty("r24.control"));
                    try(var isolated=new PairedAuthorityR24AndroidTest(false,support?9:1,support)){
                        isolated.world.prefix(1439);
                    }
                    break;
                case "sealed":
                    try(var isolated=new SealedOwnerR24AndroidTest(true)){
                        isolated.paired();
                        isolated.exerciseOwner();
                    }
                    break;
                case "league": gates.liveIntervalReachesFeedbackOwnerSU2();break;
                case "settle": gates.selectedSU2ReplaysAndSettlesOnce();break;
                case "revoke": new R30DecisionChainAndroidTest().correctionRevokesAndNextAuthorityReadRejectsWithinFiveSeconds();break;
                case "positive": new R30DecisionChainAndroidTest().originalOwnerPositiveAndIndependentNegativeAuthorities();break;
                case "modern": R343TrainingNativeTest.pairedOwnersR24(app,new Field173NativeEvidence.Checks(),true);break;
                default: throw new IllegalArgumentException("Unknown host control");
            }
            return true;
        }).get();}finally{worker.shutdownNow();}
    }
}
