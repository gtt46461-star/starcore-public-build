package com.ethk3.novaonepro.r952;
import android.app.Application;
import android.system.Os;
import android.system.ErrnoException;
import android.system.OsConstants;
import java.nio.channels.FileChannel;
import org.robolectric.shadow.api.Shadow;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Local control only. Elapsed time is measured on Linux and is never an Android timing observation. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE, shadows={ShadowReopenR24Host.HostBlocks.class,ShadowReopenR24Host.RealDirectorySync.class,ShadowReopenR24Host.RealHostElapsed.class}, packageName="com.starcore.research.r13.inspection")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class ShadowReopenR24Host {
    @Implements(className="com.ethk3.novaonepro.StorageCensusSU2$Allocated",isInAndroidSdk=false)
    public static final class HostBlocks {
        @Implementation public static long bytes(File file){
            try {
                Process p=new ProcessBuilder("/usr/bin/stat","-L","--printf=%b","--",file.getAbsolutePath()).start();
                String n=new String(p.getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.US_ASCII);
                if(p.waitFor()!=0)return -1;
                return Math.multiplyExact(Long.parseLong(n),512L);
            }catch(Exception e){return -1;}
        }
    }
    // Real monotonic elapsed time for queue retry windows. Never shorten or
    // enlarge production deadlines. Do not attribute host timing to a device.
    @Implements(SystemClock.class)
    public static final class RealHostElapsed extends org.robolectric.shadows.ShadowPausedSystemClock {
        private static final long BASE=System.nanoTime();
        @Implementation public static long elapsedRealtime(){return elapsedRealtimeNanos()/1_000_000L;}
        @Implementation public static long elapsedRealtimeNanos(){return System.nanoTime()-BASE+100_000_000L;}
        @Implementation public static void sleep(long millis){
            long now=System.nanoTime(),end=now+millis*1_000_000L;
            boolean interrupted=false;
            while((now=System.nanoTime())<end)try{Thread.sleep((end-now+999999L)/1000000L);}
                catch(InterruptedException e){interrupted=true;}
            if(interrupted)Thread.currentThread().interrupt();
        }
    }
    @Implements(Os.class)
    public static final class RealDirectorySync {
        static final Map<FileDescriptor,FileChannel> dirs=new java.util.concurrent.ConcurrentHashMap<>();
        @Implementation public static FileDescriptor open(String path,int flags,int mode)throws ErrnoException{
            if(flags!=OsConstants.O_RDONLY||!new File(path).isDirectory())
                return Shadow.directlyOn(Os.class,"open",from(String.class,path),from(int.class,flags),from(int.class,mode));
            try{
                FileChannel c=FileChannel.open(Path.of(path),StandardOpenOption.READ);
                FileDescriptor fd=new FileDescriptor();
                dirs.put(fd,c);return fd;
            }catch(IOException e){throw new ErrnoException("open",OsConstants.EIO,e);}
        }
        @Implementation public static void fsync(FileDescriptor fd)throws ErrnoException{
            FileChannel c=dirs.get(fd);
            if(c==null){ Shadow.directlyOn(Os.class,"fsync",from(FileDescriptor.class,fd));return; }
            try{ c.force(true);System.out.println("R24_HOST_DIRECTORY_SYNC"); }
            catch(IOException e){throw new ErrnoException("fsync",OsConstants.EIO,e);}
        }
        @Implementation public static void close(FileDescriptor fd)throws ErrnoException{
            FileChannel c=dirs.remove(fd);
            if(c==null){Shadow.directlyOn(Os.class,"close",from(FileDescriptor.class,fd));return;}
            try{ c.close(); }
            catch(IOException e){throw new ErrnoException("close",OsConstants.EIO,e);}
        }
    }
    String one(SQLiteDatabase db,String sql){
        try(Cursor row=db.rawQuery(sql,null)){
            assertTrue(sql,row.moveToFirst());return row.getString(0);
        }
    }
    static void setup(Context app)throws Exception {
        Path root=Path.of(app.getApplicationInfo().dataDir),source=Path.of(System.getProperty("sample"));
        assertFalse(root.startsWith(source));
        boolean fresh=Boolean.getBoolean("r24.minimum")||Boolean.getBoolean("r24.foundry")||System.getProperty("r24.pin")!=null;
        if(!fresh)try (java.util.stream.Stream<Path> files=Files.walk(source)) {
        for(Path f:files.filter(path->Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)).toList()){
            Path dest=root.resolve(source.relativize(f));
            Files.createDirectories(dest.getParent());
            Files.copy(f,dest);
        }
        }
        Object assets=app.getAssets();
        int token=(int)assets.getClass().getMethod("addAssetPath",String.class).invoke(assets,System.getProperty("inspection"));
        assertTrue(token>0);
        try(InputStream in=app.getAssets().open("cp4_atom_registry.jsonl")){assertEquals('{',in.read());}
        assertEquals(!fresh,app.getDatabasePath(AppConfig.DB_NAME).isFile());
        ReleaseIdentityR815.assertBuildConfig();
        assertFalse(V51CandidateRealGateR915.releaseBoundary());
        System.out.println("HOST_SHADOW_R24_ROBOLECTRIC_REAL_ELAPSED no_real=true "+app.getPackageName());
    }
    @Test public void reopenAndUseOriginalOwners()throws Exception {
        Application app=RuntimeEnvironment.getApplication();
        setup(app);
        RequestSourceR24AndroidTest q=new RequestSourceR24AndroidTest(); q.olderIndexedRequestsRespectAuthorityAndLeaseBoundaries(); q.rollbackLeavesOriginalPendingRequest(); System.out.println("HOST_SQLITE_REQUESTS_ROLLBACK_AND_11_BOUNDARIES");
        new PostRecoveryR24AndroidTest().wrongIndexOwnerOrOrderFailsClosed();
        new PostRecoveryR24AndroidTest().cursorUsesTheExactLearningOwnerAndWatermark();System.out.println("HOST_R24_EXACT_OWNER");
        java.util.concurrent.ExecutorService exec=java.util.concurrent.Executors.newSingleThreadExecutor();
        try { exec.submit(()->{exercise(app);return true;}).get(390,java.util.concurrent.TimeUnit.SECONDS); }
        finally { exec.shutdownNow(); }
    }
    private void exercise(Application app)throws Exception{
        String used;
        DbStore store=R343TrainingNativeTest.open(app);
        try{
            SQLiteDatabase db=store.readable();
            System.out.println("SQLITE "+one(db,"SELECT sqlite_version()"));
            HistoryContinuationR24AndroidTest.verify(db,1050,1050);
            assertEquals("1",one(db,"SELECT count(*) FROM r24_fit_use"));
            String learner=one(db,"SELECT candidate FROM r24_fit_evidence WHERE kind='SOFTMAX_LINEAR' AND role='DEVELOPMENT'");
            assertEquals("0",one(db,"SELECT count(*) FROM real_trade_ledger"));
            long start=System.nanoTime();
            R343TrainingNativeTest.verifyRollingAfterOwnedSettlement(store,learner,new Field173NativeEvidence.Checks());
            used=ShadowCycleAndroidTest.consumeRollingR24(store,learner);
            System.out.println("HOST_SHADOW_R24_TIME_ONLY "+(System.nanoTime()-start)/1000000);
        }finally{store.close();}
        store=R343TrainingNativeTest.open(app);
        try{
            SQLiteDatabase db=store.readable();
            assertEquals("ok",one(db,"pragma quick_check"));
            String model=one(db,"SELECT model FROM r24_fit_evidence WHERE role='ROLLING_REFIT'");
            String target=TargetIssueResolver.next(store.getLatestDrawIssue()).targetIssue;
            assertEquals(used,ShadowCycleAndroidTest.verifyRollingProofR24(store,target,model));
            System.out.println("HOST_FIRST_USE "+used+" model="+model);
            assertEquals("1052",one(db,"select count(*) from draws"));
            for(String table:new String[]{"v57_shadow_observation_r35","v57_oos_label_r35","research_rolling_event_r343"}){
                System.out.println("HOST_R24_COUNT "+table+" "+one(db,"SELECT count(*) FROM "+table));
                assertEquals("v57_shadow_observation_r35".equals(table)?"2":"1",one(db,"SELECT count(*) FROM "+table));
            }
            assertEquals("0",one(db,"SELECT count(*) FROM real_trade_ledger"));
        }finally{store.close();}
    }
}
