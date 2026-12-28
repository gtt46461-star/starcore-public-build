package android.database;

import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteDoneException;

/** Offline JDBC only. Execute the same scalar SQL on the caller's transaction. */
public final class DatabaseUtils {
    private DatabaseUtils(){}
    public static long longForQuery(SQLiteDatabase db,String sql,String[] args){
        try(Cursor c=db.rawQuery(sql,args)){
            if(!c.moveToFirst())throw new SQLiteDoneException();
            return c.getLong(0);
        }
    }
    public static String stringForQuery(SQLiteDatabase db,String sql,String[] args){
        try(Cursor c=db.rawQuery(sql,args)){
            if(!c.moveToFirst())throw new SQLiteDoneException();
            return c.getString(0);
        }
    }
}
