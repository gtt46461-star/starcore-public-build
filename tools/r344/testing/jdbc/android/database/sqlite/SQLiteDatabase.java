package android.database.sqlite;

import android.database.Cursor;
import java.io.*;
import java.sql.*;
import java.util.*;

/** HOST ONLY. No SQLite result, trigger, transaction or permission is fabricated.
 * The host runner uses single-connection JDBC. Android owns device validation. */
public final class SQLiteDatabase implements Closeable {
    public interface CursorFactory {}
    public static final int OPEN_READWRITE=0,OPEN_READONLY=1;
    public static SQLiteDatabase openDatabase(String path,CursorFactory f,int flags,android.database.DatabaseErrorHandler handler){
        int base=flags&~(0x10000000|16);
        if(base!=0&&base!=1)throw new IllegalArgumentException("invalid flags");
        if(!new File(path).exists()&&(flags&0x10000000)==0)throw new IllegalArgumentException("missing file");
        return new SQLiteDatabase(path,base==1);
    }
    public void setForeignKeyConstraintsEnabled(boolean value){
        if(inTransaction())throw new IllegalStateException("inside transaction");
        execSQL("PRAGMA foreign_keys="+(value?"ON":"OFF"));
    }
    public void disableWriteAheadLogging(){
        if(!isReadOnly())execSQL("PRAGMA journal_mode=DELETE");
        try(Cursor c=rawQuery("PRAGMA journal_mode",null)){
            if(!c.moveToFirst()||"wal".equalsIgnoreCase(c.getString(0)))throw new IllegalStateException("journal mode");
        }
    }
    public void execPerConnectionSQL(String sql,Object[] args){execSQL(sql,args);}
    public int getVersion(){
        try(Cursor c=rawQuery("PRAGMA user_version",null)){
            if(!c.moveToFirst())throw new IllegalStateException("version");
            return c.getInt(0);
        }
    }
    public void setVersion(int version){execSQL("PRAGMA user_version="+version);}
    private final Connection db;
    private final String path;
    private boolean tx,success;
    private SQLiteDatabase(String path){this(path,false);}
    private SQLiteDatabase(String path,boolean readOnly){
        this.path=path;
        try{
            org.sqlite.SQLiteConfig config=new org.sqlite.SQLiteConfig();
            config.setReadOnly(readOnly);
            db=DriverManager.getConnection("jdbc:sqlite:"+path,config.toProperties());
            if(readOnly){
                if(!db.isReadOnly())throw new IllegalStateException("writable host connection");
                execSQL("PRAGMA query_only=ON");
            }
        }catch(SQLException e){throw failure(e);}
    }
    public static SQLiteDatabase openDatabase(String path,CursorFactory f,int flags){
        if((flags!=1&&flags!=0)||!new File(path).isFile())throw new IllegalArgumentException("host open flags or file");
        return new SQLiteDatabase(path,flags==1);
    }
    static RuntimeException failure(SQLException e){
        if((e.getErrorCode()&255)==19)return new SQLiteConstraintException(e);
        return new SQLiteException(e);
    }
    public static boolean deleteDatabase(File file){
        if(!file.getAbsoluteFile().getParentFile().equals(new File(System.getProperty("java.io.tmpdir"))))
            throw new IllegalArgumentException("only host fixture files");
        return file.delete();
    }
    public static SQLiteDatabase create(CursorFactory f){return new SQLiteDatabase(":memory:");}
    public static SQLiteDatabase openOrCreateDatabase(File path,CursorFactory f){return new SQLiteDatabase(path.getAbsolutePath());}
    public static SQLiteDatabase openOrCreateDatabase(String path,CursorFactory f){return new SQLiteDatabase(path);}
    public boolean inTransaction(){return tx;}
    public long insertOrThrow(String table,String nullable,android.content.ContentValues values){
        return insertWithOnConflict(table,nullable,values,0);
    }
    public long insertWithOnConflict(String table,String nullable,android.content.ContentValues values,int conflict){
        String action;
        switch(conflict){
            case 0:action="INSERT";break;
            case 4:action="INSERT OR IGNORE";break;
            case 5:action="INSERT OR REPLACE";break;
            default:throw new IllegalArgumentException("unsupported SQLite conflict policy");
        }
        if(nullable!=null||!table.matches("[a-zA-Z_][a-zA-Z0-9_]*")||values.valueSet().isEmpty())
            throw new IllegalArgumentException("host adapter only supports explicit column names");
        List<String> keys=new ArrayList<>();List<Object> args=new ArrayList<>();
        for(var entry:values.valueSet()){
            if(!entry.getKey().matches("[a-zA-Z_][a-zA-Z0-9_]*"))throw new IllegalArgumentException();
            keys.add(entry.getKey());args.add(entry.getValue());
        }
        execSQL(action+" INTO "+table+"("+String.join(",",keys)+") VALUES("+
                String.join(",",Collections.nCopies(keys.size(),"?"))+")",args.toArray());
        try(Cursor c=rawQuery("SELECT CASE WHEN changes()=0 THEN -1 ELSE last_insert_rowid() END",null)){
            if(!c.moveToFirst())throw new IllegalStateException("no SQLite insert result");
            return c.getLong(0);
        }
    }
    public boolean isReadOnly(){try{return db.isReadOnly();}catch(SQLException e){throw failure(e);}}
    public boolean isOpen(){try{return !db.isClosed();}catch(SQLException e){throw failure(e);}}
    public String getPath(){return path;}
    public void beginTransaction(){
        if(tx)throw new IllegalStateException("JDBC runner does not emulate nested Android transactions");
        execSQL("BEGIN IMMEDIATE");tx=true;success=false;
    }
    public void setTransactionSuccessful(){
        if(!tx||success)throw new IllegalStateException("no pending transaction");
        success=true;
    }
    public void endTransaction(){
        if(!tx)throw new IllegalStateException("no pending transaction");
        execSQL(success?"COMMIT":"ROLLBACK");tx=false;success=false;
    }
    public void close(){try{db.close();}catch(SQLException e){throw failure(e);}}
    public void execSQL(String sql){execSQL(sql,null);}
    public void execSQL(String sql,Object[] args){
        if(!isOpen())throw new IllegalStateException("SQLite handle is closed");
        try(PreparedStatement p=db.prepareStatement(sql)){
            if(args!=null)for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);
            p.execute();
        }catch(SQLException e){throw failure(e);}
    }
    public int update(String table,android.content.ContentValues values,String where,String[] args){
        if(!table.matches("[a-zA-Z_][a-zA-Z_0-9]*")||values.valueSet().isEmpty())
            throw new IllegalArgumentException("host update");
        List<String> pairs=new ArrayList<>();List<Object> params=new ArrayList<>();
        for(var e:values.valueSet()){
            if(!e.getKey().matches("[a-zA-Z_][a-zA-Z_0-9]*"))throw new IllegalArgumentException("column");
            pairs.add(e.getKey()+"=?");params.add(e.getValue());
        }
        if(args!=null)Collections.addAll(params,args);
        String sql="UPDATE "+table+" SET "+String.join(",",pairs)+(where==null||where.isEmpty()?"":" WHERE "+where);
        try(PreparedStatement p=db.prepareStatement(sql)){
            for(int i=0;i<params.size();i++)p.setObject(i+1,params.get(i));
            return p.executeUpdate();
        }catch(SQLException e){throw failure(e);}
    }
    public int delete(String table,String where,String[] args){
        if(!isOpen())throw new IllegalStateException("SQLite handle is closed");
        String sql="DELETE FROM "+table+(where==null||where.isEmpty()?"":" WHERE "+where);
        try(PreparedStatement p=db.prepareStatement(sql)){
            if(args!=null)for(int i=0;i<args.length;i++)p.setString(i+1,args[i]);
            return p.executeUpdate();
        }catch(SQLException e){throw failure(e);}
    }
    public Cursor rawQuery(String sql,String[] args,android.os.CancellationSignal signal){
        if(signal==null)return rawQuery(sql,args);
        // This host adapter materializes rows in rawQuery. Keep the SQLite
        // progress callback installed until the last row has been fetched.
        signal.throwIfCanceled();
        synchronized(db){
            try{
                org.sqlite.ProgressHandler.setHandler(db,1000,new org.sqlite.ProgressHandler(){
                    @Override protected int progress(){return signal.isCanceled()?1:0;}
                });
                try{
                    Cursor c=rawQuery(sql,args);
                    signal.throwIfCanceled();
                    return c;
                }catch(RuntimeException ex){
                    signal.throwIfCanceled();
                    throw ex;
                }finally{org.sqlite.ProgressHandler.clearHandler(db);}
            }catch(SQLException e){throw failure(e);}
        }
    }
    public Cursor rawQuery(String sql,String[] args){
        if(!isOpen())throw new IllegalStateException("SQLite handle is closed");
        try(PreparedStatement p=db.prepareStatement(sql)){
            if(args!=null)for(int i=0;i<args.length;i++)p.setString(i+1,args[i]);
            try(ResultSet rs=p.executeQuery()){return new Rows(rs);}
        }catch(SQLException e){throw failure(e);}
    }
    private static final class Rows implements Cursor {
        final String[] names;final List<Object[]> rows=new ArrayList<>();int at=-1;
        Rows(ResultSet rs)throws SQLException{
            ResultSetMetaData m=rs.getMetaData();
            names=new String[m.getColumnCount()];
            for(int i=0;i<names.length;i++)names[i]=m.getColumnLabel(i+1);
            while(rs.next()){
                Object[] values=new Object[names.length];
                for(int i=0;i<values.length;i++)values[i]=rs.getObject(i+1);
                rows.add(values);
            }
        }
        public boolean moveToNext(){return ++at<rows.size();}
        public boolean moveToFirst(){at=0;return !rows.isEmpty();}
        public int getCount(){return rows.size();}
        Object cell(int i){return rows.get(at)[i];}
        public String getString(int i){Object x=cell(i);return x==null?null:x.toString();}
        public int getInt(int i){return (int)getLong(i);}
        public long getLong(int i){Object x=cell(i);return x==null?0:x instanceof Number?((Number)x).longValue():Long.parseLong(x.toString());}
        public double getDouble(int i){Object x=cell(i);return x==null?0:Double.parseDouble(x.toString());}
        public byte[] getBlob(int i){return (byte[])cell(i);}
        public int getColumnCount(){return names.length;}
        public String getColumnName(int i){return names[i];}
        public int getColumnIndex(String name){
            for(int i=0;i<names.length;i++)if(names[i].equalsIgnoreCase(name))return i;
            return -1;
        }
        public int getColumnIndexOrThrow(String name){
            int i=getColumnIndex(name);if(i<0)throw new IllegalArgumentException(name);return i;
        }
        public boolean isNull(int i){return cell(i)==null;}
        public int getType(int i){
            Object x=cell(i);
            return x==null?FIELD_TYPE_NULL:x instanceof byte[]?FIELD_TYPE_BLOB:
                    x instanceof Double||x instanceof Float?FIELD_TYPE_FLOAT:x instanceof Number?FIELD_TYPE_INTEGER:FIELD_TYPE_STRING;
        }
        public void close(){rows.clear();}
    }
}
