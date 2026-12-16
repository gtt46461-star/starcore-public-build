package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteDatabaseCorruptException;
import android.database.sqlite.SQLiteException;
import android.util.Log;

/**
 * Keep the reusable WAL below the 1 MiB threshold observed on the API 34
 * service path. This is an advisory target, never an upper bound on a live
 * transaction. A busy reader may prevent recycling. Do not force a checkpoint
 * here, change synchronization, or remove a live WAL.
 */
final class WalRetentionR24 {
    static final long REUSE_BYTES = 512L * 1024L;
    static final int LIMIT = 1, CHECKPOINT = 2;
    private static final String JOURNAL = "journal_size_limit";
    private static final String PAGES = "wal_autocheckpoint";

    private WalRetentionR24() {}

    static long retained(long current) {
        // -1 is unlimited. Zero means truncate on reset and is already stricter.
        return current < 0 ? REUSE_BYTES : Math.min(REUSE_BYTES, current);
    }

    static long interval(long pageSize, long current) {
        if (pageSize < 512L || pageSize > 65536L || (pageSize & (pageSize - 1L)) != 0)
            throw new IllegalArgumentException("R24_SQLITE_PAGE_SIZE");
        // A WAL begins with 32 bytes. Each page adds a 24 byte frame header.
        long frames = (REUSE_BYTES - 32L) / (pageSize + 24L);
        return current <= 0L ? frames : Math.min(frames, current);
    }

    private static long scalar(SQLiteDatabase db, String body) {
        try (Cursor cursor = db.rawQuery("PRAGMA " + body, null)) {
            if (!cursor.moveToFirst() || cursor.isNull(0))
                throw new SQLiteException("R24_WAL_PRAGMA_MISSING");
            return cursor.getLong(0);
        }
    }

    private static void install(SQLiteDatabase db, String name, long value, boolean pool) {
        String setting = name + "=" + value;
        if (pool && android.os.Build.VERSION.SDK_INT >= 33) {
            // Replayed by Android even when a later pool connection replaces this one.
            db.execPerConnectionSQL("PRAGMA " + setting, null);
        } else if (scalar(db, setting) != value) {
            throw new SQLiteException("R24_WAL_PRAGMA_RESULT");
        }
        if (scalar(db, name) != value) throw new SQLiteException("R24_WAL_PRAGMA_READBACK");
    }

    /** Older devices call this from the existing pinned R77 writer transaction. */
    static int configure(SQLiteDatabase db, boolean pool) {
        if (db.isReadOnly() || !db.isWriteAheadLoggingEnabled()) return 0;
        if (!pool && !db.inTransaction()) throw new IllegalStateException("R24_WAL_WRITER_NOT_PINNED");
        int installed = 0;
        try {
            install(db, JOURNAL, retained(scalar(db, JOURNAL)), pool);
            installed |= LIMIT;
        } catch (SQLiteDatabaseCorruptException corruption) {
            throw corruption;
        } catch (SQLiteException unsupported) {
            Log.w("R24_WAL", "journal_size_limit unavailable");
        }
        try {
            install(db, PAGES, interval(db.getPageSize(), scalar(db, PAGES)), pool);
            installed |= CHECKPOINT;
        } catch (SQLiteDatabaseCorruptException corruption) {
            throw corruption;
        } catch (SQLiteException unsupported) {
            Log.w("R24_WAL", "wal_autocheckpoint unavailable");
        }
        return installed;
    }
}
