package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ReportSnapshotRecoveryR344Test {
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
        assertEquals(altered, ReportArchiveCP4.hash(image));
        assertEquals(job.snapshotBytes, image.length());
    }
}
