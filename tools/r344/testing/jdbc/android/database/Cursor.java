package android.database;

import java.io.Closeable;

/** Only the interfaces exercised by the host SQLite checks. */
public interface Cursor extends Closeable {
    boolean moveToNext();
    boolean moveToFirst();
    int getCount();
    String getString(int i);
    int getInt(int i);
    long getLong(int i);
    double getDouble(int i);
    byte[] getBlob(int i);
    int getColumnCount();
    int getColumnIndex(String name);
    int getColumnIndexOrThrow(String name);
    String getColumnName(int i);
    boolean isNull(int i);
    int getType(int i);
    void close();
}
