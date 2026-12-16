package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.concurrent.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class WalRetentionR24AndroidTest {
    private static final int OPEN = SQLiteDatabase.OPEN_READWRITE
            | SQLiteDatabase.CREATE_IF_NECESSARY | SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING;

    private static long read(SQLiteDatabase db, String query) {
        try (Cursor c = db.rawQuery(query, null)) {
            assertTrue(query, c.moveToFirst());
            return c.getLong(0);
        }
    }

    private static void check(SQLiteDatabase db, long bytes, long pages) {
        assertEquals(bytes, read(db,"PRAGMA journal_size_limit"));
        assertEquals(pages, read(db,"PRAGMA wal_autocheckpoint"));
        assertEquals(AppConfig.DB_BUSY_TIMEOUT_MS, read(db,"PRAGMA busy_timeout"));
    }

    private static File scratch() throws Exception {
        Context app = ApplicationProvider.getApplicationContext();
        return File.createTempFile("r24-checked-wal-", ".db", app.getCacheDir());
    }

    @Test public void excessiveSettingsAreBoundedAndRollbacksSurviveReopen() throws Exception {
        File file = scratch();
        try {
            for (int round=0; round<2; round++) {
                try (SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getPath(), null, OPEN)) {
                    assertTrue(db.isWriteAheadLoggingEnabled());
                    if (Build.VERSION.SDK_INT>=33) {
                        db.execPerConnectionSQL("PRAGMA journal_size_limit=8388608", null);
                        db.execPerConnectionSQL("PRAGMA wal_autocheckpoint=1000", null);
                    }
                    long bytes=WalRetentionR24.retained(read(db,"PRAGMA journal_size_limit"));
                    long frames=WalRetentionR24.interval(db.getPageSize(),read(db,"PRAGMA wal_autocheckpoint"));
                    DbHelper.configurePoolOptionsR24(db);
                    DbHelper.configureBusyTimeoutR77(db);
                    assertFalse(db.inTransaction());
                    if (round==0) db.execSQL("CREATE TABLE sample(k INTEGER PRIMARY KEY,b BLOB NOT NULL)");
                    db.beginTransactionNonExclusive();
                    try {
                        check(db,bytes,frames);
                        // The fixture installed a deliberately excessive limit before
                        // production configuration. With the writer pinned this SELECT
                        // must get the corrected limit from a different connection.
                        if (Build.VERSION.SDK_INT>=33) {
                            ExecutorService second=Executors.newSingleThreadExecutor();
                            try {
                                Future<Long> cap=second.submit(() -> read(db,"SELECT * FROM pragma_journal_size_limit"));
                                assertEquals(Long.valueOf(bytes),cap.get(10,TimeUnit.SECONDS));
                            } finally {
                                second.shutdownNow();
                            }
                        }
                        if (round==0) {
                            db.execSQL("INSERT INTO sample VALUES(1,zeroblob(1200000))");
                            db.setTransactionSuccessful();
                        } else {
                            assertEquals(1200000L,read(db,"SELECT length(b) FROM sample WHERE k=1"));
                        }
                    } finally {
                        db.endTransaction();
                    }
                    db.beginTransactionNonExclusive();
                    try {
                        db.execSQL("INSERT INTO sample VALUES(2,zeroblob(100))");
                        assertEquals(2L,read(db,"SELECT count(*) FROM sample"));
                    } finally {
                        db.endTransaction();
                    }
                    assertEquals(1L,read(db,"SELECT count(*) FROM sample"));
                    assertTrue(db.isWriteAheadLoggingEnabled());
                }
            }
        } finally {
            SQLiteDatabase.deleteDatabase(file);
        }
    }

    @Test public void pinnedWriterProtectsStricterSettingsAndNewReadersSeeOnlyCommits() throws Exception {
        File file = scratch();
        ExecutorService worker=Executors.newSingleThreadExecutor();
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getPath(), null, OPEN)) {
            db.execSQL("CREATE TABLE stable(k INTEGER PRIMARY KEY)");
            db.execSQL("INSERT INTO stable VALUES (1)");
            if(Build.VERSION.SDK_INT>=33) {
                db.execPerConnectionSQL("PRAGMA journal_size_limit=65536",null);
                db.execPerConnectionSQL("PRAGMA wal_autocheckpoint=7",null);
            }
            DbHelper.configurePoolOptionsR24(db);
            DbHelper.configureBusyTimeoutR77(db);
            try {
                WalRetentionR24.configure(db,false);
                fail("primary is not pinned");
            } catch (IllegalStateException expected) {
                assertEquals("R24_WAL_WRITER_NOT_PINNED",expected.getMessage());
            }
            db.beginTransactionNonExclusive();
            try {
                assertEquals(65536L,read(db,"PRAGMA journal_size_limit=65536"));
                assertEquals(7L,read(db,"PRAGMA wal_autocheckpoint=7"));
                assertEquals(3,WalRetentionR24.configure(db,false));
                check(db,65536,7);
                db.execSQL("INSERT INTO stable VALUES (2)");
                Future<Long> future=worker.submit(() -> {
                    long seen=read(db,"SELECT count(*) FROM stable");
                    // A bare PRAGMA asks Android for the pinned writer on API 34.
                    // Table-valued PRAGMAs are SELECTs and stay on a reader.
                    if(Build.VERSION.SDK_INT>=33) {
                        assertEquals(65536L,read(db,"SELECT * FROM pragma_journal_size_limit"));
                        assertEquals(AppConfig.DB_BUSY_TIMEOUT_MS,read(db,"SELECT * FROM pragma_busy_timeout"));
                    }
                    if(Build.VERSION.SDK_INT>=35) {
                        db.beginTransactionReadOnly();
                        try { check(db,65536,7); }
                        finally { db.endTransaction(); }
                    }
                    return seen;
                });
                assertEquals(Long.valueOf(1L),future.get(10,TimeUnit.SECONDS));
            } finally {
                db.endTransaction();
            }
            assertEquals(1L,read(db,"SELECT count(*) FROM stable"));
        } finally {
            worker.shutdownNow();
            SQLiteDatabase.deleteDatabase(file);
        }
    }
}
