package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ReportSnapshotRecoveryR344Test {
    @Test public void listsDistinctFailedSnapshotsWithoutRetiringAnyOriginal() throws Exception {
        File root = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),
                "report-custody-" + UUID.randomUUID());
        File jobs = new File(root, "jobs"), requests = new File(root, "requests");
        assertTrue(jobs.mkdirs());
        assertTrue(requests.mkdir());
        String release = "a".repeat(64);
        String[] snapshots = new String[5];
        for (int i=0;i<snapshots.length;i++) {
            String id = Integer.toString(i).repeat(64);
            File directory = new File(jobs,id);
            assertTrue(directory.mkdir());
            File snapshot = new File(directory,"snapshot.db");
            try (java.io.FileOutputStream bytes = new java.io.FileOutputStream(snapshot)) { bytes.write(i); }
            String sha = ReportArchiveCP4.hash(snapshot);
            snapshots[i] = sha;
            ReportJobJournalCP12.Job job = new ReportJobJournalCP12.Job(id,id,release,"FULL_REPORT",100L);
            job.stage="FAILED";
            job.snapshotSha=sha;
            job.snapshotBytes=snapshot.length();
            job.lastReason="TIMEOUT";
            ReportJobJournalCP12.writeAtomic(new File(directory,"job.json"),i==4?"broken":job.json().toString());
            ReportJobJournalCP12.writeAtomic(new File(requests,id+".json"),new JSONObject().put("requestId",id)
                    .put("mode","FULL_REPORT").put("releaseHash",release).put("includeRawEvidence",i==1).toString());
        }
        try (ReportPublicationCP12.Lease lease = ReportPublicationCP12.shared(new File(jobs,"1".repeat(64)))) {
            ReportPublicationCP12.pruneTerminal(root,"");
            JSONObject inventory = ReportPublicationCP12.snapshotCustodyR344(root,()->true);
            assertTrue(inventory.getBoolean("enumerationComplete"));
            R344B02StorageNativeTest.emit("CUSTODY",inventory);
            JSONArray rows=inventory.getJSONArray("jobs");
            assertEquals(snapshots.length,rows.length());
            for (int i=0;i<rows.length();i++) {
                JSONObject row=rows.getJSONObject(i);
                String id=row.getString("jobId");
                int index=Character.digit(id.charAt(0),10);
                assertEquals(snapshots[index],ReportArchiveCP4.hash(new File(jobs,id+"/snapshot.db")));
                if(index==4){
                    assertEquals("KEEP_WORKSPACE_WITH_UNCERTAIN_METADATA",row.getString("protection"));
                    continue;
                }
                assertEquals(snapshots[index],row.getString("snapshotSha256Declared"));
                assertEquals(index==1?"FULL_RAW":"DIAGNOSTIC",row.getString("profile"));
                assertEquals(index==1,row.getBoolean("readerLeaseInThisProcess"));
                assertFalse(row.getBoolean("publishedRecordPresent"));
                assertEquals("KEEP_ORIGINAL_UNTIL_SAME_SNAPSHOT_RECOVERY_OR_VERIFIED_REPLACEMENT",row.getString("protection"));
            }
        }
        File cancelled=new File(jobs,"3".repeat(64));
        File metadata=new File(cancelled,"job.json");
        ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(metadata,65536));
        state.stage="CANCELLED";
        ReportJobJournalCP12.writeAtomic(metadata,state.json().toString());
        ReportPublicationCP12.pruneTerminal(root,"");
        assertEquals(snapshots[3],ReportArchiveCP4.hash(new File(cancelled,"snapshot.db")));
    }

    @Test public void durableSnapshotStaysUsableBeforeAttachmentClosure() throws Exception {
        File directory = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),
                "report-recovery-" + UUID.randomUUID());
        assertTrue(directory.mkdir());
        File image = new File(directory, "snapshot.db");
        try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(image,null)) {
            db.disableWriteAheadLogging();
            try (android.database.Cursor mode=db.rawQuery("PRAGMA journal_mode=DELETE",null)) {
                assertTrue(mode.moveToFirst());
                assertEquals("delete",mode.getString(0));
            }
            db.execSQL("CREATE TABLE original(value INTEGER NOT NULL)");
            db.execSQL("INSERT INTO original VALUES(211)");
        }
        ReportJobJournalCP12.Job job = new ReportJobJournalCP12.Job(
                "1".repeat(64),"1".repeat(64),"2".repeat(64),"FULL_REPORT",123L);
        assertFalse(ReportExportServiceCP4.verifySnapshotBytesR344(job, image, () -> true));
        job.snapshotSha = ReportArchiveCP4.hash(image);
        job.snapshotBytes = image.length();

        assertFalse(ReportAttachmentClosureCP12.isComplete(directory, job.snapshotSha, () -> true));
        assertTrue(ReportExportServiceCP4.verifySnapshotBytesR344(job, image, () -> true));
        assertFalse(ReportExportServiceCP4.reusableQuickCheckR344(job,image));
        try (SQLiteDatabase reopened = SQLiteDatabase.openDatabase(image.getPath(),null,SQLiteDatabase.OPEN_READONLY);
             android.database.Cursor row = reopened.rawQuery("SELECT value FROM original",null)) {
            assertTrue(row.moveToFirst());
            assertEquals(211,row.getLong(0));
            assertFalse(row.moveToNext());
            try (android.database.Cursor check = reopened.rawQuery("PRAGMA quick_check",null)) {
                assertTrue(check.moveToFirst());
                assertEquals("ok",check.getString(0));
                assertFalse(check.moveToNext());
                job.snapshotQuickCheckSha=job.snapshotSha;
            }
        }
        ReportJobJournalCP12.Job reopenedJob=ReportJobJournalCP12.Job.parse(job.json().toString());
        assertEquals(job.snapshotSha,reopenedJob.snapshotQuickCheckSha);
        assertTrue("The job must reuse the readback of its standalone native-style image",
                ReportExportServiceCP4.reusableQuickCheckR344(reopenedJob,image));
        org.json.JSONObject stale = job.json().put("snapshotQuickCheckSha", "3".repeat(64));
        assertFalse(ReportExportServiceCP4.reusableQuickCheckR344(
                ReportJobJournalCP12.Job.parse(stale.toString()), image));
        File sidecar=new File(image.getPath()+"-wal");
        try (java.io.FileOutputStream value=new java.io.FileOutputStream(sidecar)) { value.write(1); }
        assertFalse(ReportExportServiceCP4.reusableQuickCheckR344(job,image));
        assertTrue(sidecar.delete());

        try (RandomAccessFile bytes = new RandomAccessFile(image,"rw")) {
            int first = bytes.readUnsignedByte();
            bytes.seek(0);
            bytes.write(first ^ 1);
            bytes.getFD().sync();
        }
        String altered = ReportArchiveCP4.hash(image);
        assertNotEquals(job.snapshotSha, altered);
        try {
            ReportExportServiceCP4.verifySnapshotBytesR344(job, image, () -> true);
            fail("A replaced durable snapshot was accepted");
        } catch (IOException changed) {
            assertEquals("REPORT_DURABLE_SNAPSHOT_BYTES_CHANGED",changed.getMessage());
        }
        R344B02StorageNativeTest.emit("SNAPSHOT",new JSONObject().put("original",job.snapshotSha)
                .put("altered",altered).put("bytes",image.length()).put("reopenedQuickCheck",reopenedJob.snapshotQuickCheckSha));
        assertEquals(altered, ReportArchiveCP4.hash(image));
        assertEquals(job.snapshotBytes, image.length());
    }
}
