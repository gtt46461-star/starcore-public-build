package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.*;
import java.io.File;
import android.app.Application;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import java.nio.file.Files;
import java.util.concurrent.Executors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Robolectric;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Real Android SQL owners running on a private Robolectric image. This only
 * exercises observation, the 414 upgrade and the catalog, never APK acceptance. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,shadows={ShadowReopenR24Host.HostBlocks.class,ShadowReopenR24Host.RealDirectorySync.class,
        ScopedReport35Host.ProcessNamespace.class,ShadowReopenR24Host.RealHostElapsed.class,AuthorityR24Host.CpuClock.class,AuthorityR24Host.HostJce.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class ScopedReport35Host {
    /** Robolectric only. Android normally assigns two separate process names.
     * The host test does not certify IPC or any device service behavior. */
    @Implements(Application.class)
    public static class ProcessNamespace extends org.robolectric.shadows.ShadowApplication {
        static volatile String current;
        @Implementation protected static String getProcessName(){return current;}
    }
    // The production source lease is restricted to the application's
    // <package>/databases directory. Robolectric's default includes a numeric
    // suffix. Give only this disposable cloned database the Android layout.
    static final class Isolated extends Application {
        final File root;
        final ApplicationInfo info;
        Isolated(Context parent)throws Exception{
            attachBaseContext(parent);
            root=new File(Files.createTempDirectory(parent.getCacheDir().toPath(),"fixture35-").toFile(),getPackageName());
            assertTrue(root.mkdirs());
            info=new ApplicationInfo(parent.getApplicationInfo());
            info.dataDir=root.getPath();
            info.sourceDir=new File(System.getProperty("inspection")).getCanonicalPath();
        }
        private File dir(String name){
            File f=new File(root,name);
            if(!f.isDirectory()&&!f.mkdirs()&&!f.isDirectory())throw new IllegalStateException(name);
            return f;
        }
        @Override public ApplicationInfo getApplicationInfo(){return info;}
        @Override public Context getApplicationContext(){return this;}
        @Override public File getFilesDir(){return dir("files");}
        @Override public File getCacheDir(){return dir("cache");}
        @Override public File getNoBackupFilesDir(){return dir("no_backup");}
        @Override public File getDatabasePath(String name){return new File(dir("databases"),name);}
        @Override public SQLiteDatabase openOrCreateDatabase(String name,int mode,SQLiteDatabase.CursorFactory factory){
            return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name),factory);
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String name,int mode,SQLiteDatabase.CursorFactory factory,DatabaseErrorHandler handler){
            return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name).getPath(),factory,handler);
        }
    }
    @Test public void reopen414AndObserve()throws Exception{
        var original=RuntimeEnvironment.getApplication();
        ProcessNamespace.current=original.getPackageName();
        boolean complete=Boolean.getBoolean("r35.service");
        var service=complete?Robolectric.buildService(ReportExportServiceCP4.class).create():null;
        var worker=Executors.newSingleThreadExecutor();
        try{
            worker.submit(()->{
                AuthorityR24Host.prepare(original);
                var app=new Isolated(original);
                File input=new File(System.getProperty("r35.input"));
                File target=app.getDatabasePath(AppConfig.DB_NAME);
                assertFalse(target.exists());
                target.getParentFile().mkdirs();
                Files.copy(input.toPath(),target.toPath());
                DbStore store=R343TrainingNativeTest.open(app);
                try{
                    if(complete){
                        ReflectionHelpers.setField(android.content.ContextWrapper.class,service.get(),"mBase",app);
                        ObservedCatalog35Host.service(app,service.get(),()->ProcessNamespace.current=app.getPackageName()+":diagnostics");
                    }else ObservedCatalog35Host.execute(app,store);
                }finally{store.close();}
                return true;
            }).get();
        }finally{
            if(service!=null)service.destroy();
            worker.shutdownNow();
        }
    }
}
