package android.database;

import java.io.Closeable;

/** Only the interfaces exercised by the host SQLite checks. */
public interface Cursor extends Closeable {
    int FIELD_TYPE_NULL=0, FIELD_TYPE_INTEGER=1, FIELD_TYPE_FLOAT=2, FIELD_TYPE_STRING=3, FIELD_TYPE_BLOB=4;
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
    default String[] getColumnNames() {
        String[] names = new String[getColumnCount()];
        for (int i=0; i<names.length; i++) names[i]=getColumnName(i);
        return names;
    }
    default float getFloat(int i) { return (float)getDouble(i); }
    default short getShort(int i) { return (short)getInt(i); }
    boolean isNull(int i);
    int getType(int i);
    void close();
}
