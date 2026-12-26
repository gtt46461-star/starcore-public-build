package com.ethk3.novaonepro;

import android.app.Application;
import android.content.*;
import android.content.pm.ApplicationInfo;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.CanonicalReplay35Test.JOB;
import static com.ethk3.novaonepro.HistoryContract35Test.TARGET;

/** Run the two methods in separate instrumentation processes. Exercise
 * the existing materializer with a synthetic snapshot in a private cache.
 * This context cannot create an application trade, training or release claim. */
public final class DeferredFlow35AndroidTest {
    static final class Isolated extends Application {
        final File root;
        final String id;
        Isolated(Context base,String lane){
            if(!lane.matches("[a-z0-9]{1,24}"))throw new IllegalArgumentException("test lane");
            id="r35-"+lane+"-"+ReleaseManifestR926.MANIFEST_SHA256.substring(0,16);
            attachBaseContext(base);
            root=new File(base.getCacheDir(),id);
            if(!root.isDirectory()&&!root.mkdirs())throw new IllegalStateException("test sandbox");
        }
        File dir(String name){
            File p=new File(root,name);
            if(!p.isDirectory()&&!p.mkdirs())throw new IllegalStateException("test subfolder");
            return p;
        }
        @Override public Context getApplicationContext(){return this;}
        @Override public Context createDeviceProtectedStorageContext(){return this;}
        @Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(id+"-"+name,mode);}
        @Override public File getFilesDir(){return dir("files");}
        @Override public File getCacheDir(){return dir("cache");}
        @Override public File getNoBackupFilesDir(){return dir("nobackup");}
        @Override public File getDatabasePath(String name){return new File(dir("databases"),name);}
        @Override public ApplicationInfo getApplicationInfo(){
            ApplicationInfo info=new ApplicationInfo(super.getApplicationInfo());info.dataDir=root.getPath();return info;
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String name,int mode,SQLiteDatabase.CursorFactory factory){
            return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name),factory);
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String name,int mode,SQLiteDatabase.CursorFactory factory,DatabaseErrorHandler handler){
            return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name).getPath(),factory,handler);
        }
        @Override public boolean deleteDatabase(String name){throw new AssertionError("never clear the fixture");}
    }
    private static DbStore store(){return store("deferred");}
    static DbStore store(String lane){
        assertEquals("com.starcore.research.r13.inspection",BuildConfig.APPLICATION_ID);
        Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
        Isolated fixture=new Isolated(target,lane);
        File expected=fixture.getDatabasePath(AppConfig.DB_NAME);
        assertNotEquals(expected,target.getDatabasePath(AppConfig.DB_NAME));
        if(DatabaseCoordinator.peek()!=null)
            assertEquals(expected.getPath(),DatabaseCoordinator.peek().readable().getPath());
        DbStore store=new DbStore(fixture);
        assertEquals(expected.getPath(),store.readable().getPath());
        return store;
    }
    @Test public void freezeAndWriteOnePage(){
        DbStore store=store();
        var s=SurfaceReplay35Test.original(false);
        byte[] bytes=DeferredEvidenceSnapshotR36.encode(s);
        String hash=DeferredEvidenceSnapshotR36.sha256(bytes);
        store.coordinatorR36().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.MIGRATION,"R35_ISOLATED_DEFERRED_REPLAY"),db->{
            Batch34SchemaR930.ensure(db);
            CanonicalReplay35Test.enqueue(db,s.header(),bytes,hash);
            return true;
        });
        var result=DeferredEvidenceWriterR36.writeOne(store,TARGET,"first-process");
        assertTrue(result.status,result.success);
        long cursor=Long.parseLong(text(store.readable(),"SELECT core_next_ordinal FROM "+JOB));
        assertTrue(cursor>0&&cursor<=16);
        assertEquals("PENDING",text(store.readable(),"SELECT status FROM "+JOB));
        System.out.println("R35_ISOLATED_FIRST pid="+android.os.Process.myPid()+" bytes="+bytes.length+" hash="+hash+" cursor="+cursor);
        store.close();
    }
    @Test public void resumeByOriginalAfterProcessExit(){
        DbStore store=store();
        var db=store.readable();
        assertEquals("1",text(db,"SELECT COUNT(*) FROM "+JOB));
        long before=Long.parseLong(text(db,"SELECT core_next_ordinal FROM "+JOB));
        assertTrue(before>=1);
        var snapshot=DeferredEvidenceSnapshotR36.decodeCached(readBody(db),text(db,"SELECT snapshot_hash FROM "+JOB));
        long deadline=SystemClock.elapsedRealtime()+600000L;
        int steps=0;
        while(!"COMPLETED".equals(DeferredEvidenceWriterR36.statusForTarget(store,TARGET))){
            var result=DeferredEvidenceWriterR36.writeOne(store,TARGET,"reopened");
            assertTrue(result.status+" "+text(db,"SELECT last_error FROM "+JOB),result.success);
            assertTrue(SystemClock.elapsedRealtime()<deadline);
            steps++;
        }
        SurfaceReplayR35.verifyRows(db,snapshot);
        long row=Long.parseLong(text(db,"SELECT rowid FROM "+JOB));
        assertEquals(snapshot.actionSpaceHash,DeferredEvidenceWriterR36.archivedActionSpaceR344(db,row));
        assertTrue(DeferredEvidenceWriterR36.confirmedActionReceiptR344(db,row,snapshot.actionSpaceHash));
        assertEquals("0",text(db,"SELECT count(*) FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION));
        assertEquals("0",text(db,"SELECT count(*) FROM trades"));
        assertEquals("1",text(db,"SELECT COUNT(*) FROM "+RuntimeEventLedgerR926.TABLE_EVENT+
                " WHERE event_type='FULL' AND stage='FULL_EVIDENCE_COMPLETED'"));
        System.out.println("R35_ISOLATED_RESUME pid="+android.os.Process.myPid()+" cursor="+before+" slices="+steps+
                " actions="+text(db,"SELECT COUNT(*) FROM "+V51Repository.ACTION_SPACE)+" hash="+snapshot.actionSpaceHash);
        store.close();
    }
    static byte[] readBody(SQLiteDatabase db){
        try(var c=db.rawQuery("SELECT snapshot_blob FROM "+JOB,null)){
            assertTrue(c.moveToFirst());return c.getBlob(0);
        }
    }
}
