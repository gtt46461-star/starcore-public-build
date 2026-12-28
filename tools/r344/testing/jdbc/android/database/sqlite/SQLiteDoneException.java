package android.database.sqlite;

/** Mirrors an empty result from a platform simpleQueryForLong/String call. */
public final class SQLiteDoneException extends SQLiteException {
    public SQLiteDoneException(){super(new java.sql.SQLException("No row returned by scalar query"));}
}
