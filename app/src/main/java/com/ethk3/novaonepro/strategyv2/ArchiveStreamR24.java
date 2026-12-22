package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.io.IOException;
import java.io.InputStream;

/**
 * Bounded retry for a large research record when a SQLite descriptor is unavailable.
 * Use BLOB offsets, not text offsets: a UTF-8 character may cross a page. All bytes
 * still go through the ordinary digest and semantic checks. A changing owner aborts
 * the read, even if two revisions have the same primary key and byte length.
 */
final class ArchiveStreamR24 extends InputStream {
    static final int PAGE = 65536;
    private static final String WHERE = " FROM r30r1_analysis_run WHERE run_id=?"
            + " AND source_commit=? AND status='COMMITTED'";
    private final SQLiteDatabase db;
    private final CancellationSignal signal;
    private final String run, source, owner;
    private final long rowId, length;
    private long consumed;
    private byte[] bytes;
    private int index;
    private boolean exhausted, closed;

    ArchiveStreamR24(SQLiteDatabase db, String run, String source,
                     CancellationSignal signal) throws IOException {
        this.db = db; this.run = run; this.source = source; this.signal = signal;
        if (signal != null) signal.throwIfCanceled();
        owner = OriginalResearchR24.version(db);
        try (Cursor c = db.rawQuery("SELECT rowid,length(CAST(summary_json AS BLOB))" + WHERE,
                new String[]{run, source}, signal)) {
            if (!c.moveToFirst() || c.isNull(0) || c.isNull(1) || c.getLong(1) <= 0)
                throw new IOException("MISSING_ORIGINAL_RESEARCH_SUMMARY");
            rowId = c.getLong(0);
            length = c.getLong(1);
            if (c.moveToNext()) throw new IOException("NON_UNIQUE_RESEARCH_RECORD");
        }
    }

    private boolean ready() throws IOException {
        if (closed) throw new IOException("RESEARCH_STREAM_CLOSED");
        if (signal != null) signal.throwIfCanceled();
        if (exhausted) return false;
        if (bytes != null && index < bytes.length) return true;
        if (!owner.equals(OriginalResearchR24.version(db)))
            throw new IOException("RESEARCH_RECORD_CHANGED");
        if (consumed == length) {
            exhausted = true;
            return false;
        }
        int count = (int) Math.min(length - consumed, PAGE);
        try (Cursor c = db.rawQuery("SELECT substr(CAST(summary_json AS BLOB),?,?)" + WHERE
                + " AND rowid=? AND length(CAST(summary_json AS BLOB))=CAST(? AS INTEGER)",
                new String[]{Long.toString(consumed + 1), Integer.toString(count), run, source,
                        Long.toString(rowId), Long.toString(length)}, signal)) {
            if (!c.moveToFirst() || c.isNull(0)) throw new IOException("RESEARCH_RECORD_CHANGED");
            bytes = c.getBlob(0);
            if (bytes.length != count || c.moveToNext()) throw new IOException("RESEARCH_RECORD_TRUNCATED");
            index = 0;
            return true;
        }
    }

    @Override public int read() throws IOException {
        if (!ready()) return -1;
        consumed++;
        return bytes[index++] & 0xff;
    }

    @Override public int read(byte[] out, int offset, int len) throws IOException {
        if (offset < 0 || len < 0 || offset > out.length - len) throw new IndexOutOfBoundsException();
        if (len == 0) return 0;
        if (!ready()) return -1;
        int n = Math.min(len, bytes.length - index);
        System.arraycopy(bytes, index, out, offset, n);
        consumed += n;
        index += n;
        return n;
    }

    @Override public void close() {
        closed = true;
        bytes = null;
    }
}
