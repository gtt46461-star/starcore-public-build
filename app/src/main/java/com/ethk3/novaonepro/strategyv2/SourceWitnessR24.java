package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.DatabaseCoordinator;
import java.util.UUID;

/**
 * A data_version change covers the WHOLE database. A large nonempty original
 * can otherwise lose every read-side validation to an unrelated heartbeat.
 * Only a contended declared source acquires these guards. The existing
 * owner still hashes ALL original values outside the writer. A source write
 * invalidates this attempt inside that very transaction, on any connection.
 * Neither a row count nor a prior digest is accepted as proof.
 */
final class SourceWitnessR24 {
    static final String OP="R34_RETENTION_SOURCE_WITNESS";
    static final String TABLE="r24_retention_read_epoch";
    private static final String CREATE="CREATE TABLE "+TABLE+
            "(source TEXT PRIMARY KEY NOT NULL,token TEXT)";
    private static final String[] EVENTS={"INSERT","UPDATE","DELETE"};
    private final String source,token;
    private SourceWitnessR24(String source){
        if(!SchemaUnitPlanR34.PROTECTED_TABLES_095.contains(source)
                ||!source.matches("[a-zA-Z_][a-zA-Z0-9_]*"))throw new IllegalArgumentException("R24_WITNESS_SOURCE");
        this.source=source;
        token=UUID.randomUUID().toString();
    }
    private String name(int i){return i==0?TABLE:"r24_source_"+source+"_"+i;}
    private String sql(int i){
        if(i==0)return CREATE;
        return "CREATE TRIGGER "+name(i)+" AFTER "+EVENTS[i-1]+" ON "+source+
                " BEGIN UPDATE "+TABLE+" SET token=NULL WHERE source='"+source+"' AND token IS NOT NULL; END";
    }
    private boolean present(SQLiteDatabase db,int i){
        try(Cursor c=db.rawQuery("SELECT type,tbl_name,sql FROM main.sqlite_master WHERE name=? COLLATE NOCASE",
                new String[]{name(i)})){
            if(!c.moveToFirst())return false;
            if(!(i==0?"table":"trigger").equals(c.getString(0))
                    ||!(i==0?TABLE:source).equals(c.getString(1))||!sql(i).equals(c.getString(2))||c.moveToNext())
                throw new IllegalStateException("R24_WITNESS_DEFINITION_CONFLICT");
            return true;
        }
    }
    private void verified(SQLiteDatabase db){
        for(int i=0;i<=EVENTS.length;i++)
            if(!present(db,i))throw new IllegalStateException("R24_WITNESS_MISSING");
        try(Cursor c=db.rawQuery("SELECT 1 FROM main.sqlite_master WHERE tbl_name=? COLLATE NOCASE "+
                "AND (type='trigger' OR type='index' AND sql IS NOT NULL) LIMIT 1",new String[]{TABLE})){
            if(c.moveToFirst())throw new IllegalStateException("R24_WITNESS_ATTACHMENT");
        }
    }
    private static DatabaseCoordinator.WriteContext unit(boolean ddl){
        return DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,OP)
                .withWorkload(ddl?0:1,1024L,ddl?1:2,ddl?1:0,true)
                .withDeadlineMonoMs(SystemClock.elapsedRealtime()+250);
    }
    static SourceWitnessR24 arm(String source,SQLiteDatabase read,RetentionMigrationR34.Writer writer){
        SourceWitnessR24 guard=new SourceWitnessR24(source);
        for(int i=0;i<=EVENTS.length;i++){
            if(guard.present(read,i))continue;
            final int which=i;
            writer.write(unit(true),db->{
                if(!db.inTransaction())throw new IllegalStateException("R24_WITNESS_OWNER");
                if(!guard.present(db,which))db.execSQL(guard.sql(which));
                if(!guard.present(db,which))throw new IllegalStateException("R24_WITNESS_DDL");
            });
        }
        writer.write(unit(false),db->{
            if(!db.inTransaction())throw new IllegalStateException("R24_WITNESS_OWNER");
            guard.verified(db);
            db.execSQL("INSERT OR IGNORE INTO main."+TABLE+"(source,token) VALUES(?,NULL)",new Object[]{source});
            db.execSQL("UPDATE main."+TABLE+" SET token=? WHERE source=?",new Object[]{guard.token,source});
            if(!guard.matches(db))throw new IllegalStateException("R24_WITNESS_ARM");
        });
        return guard;
    }
    private boolean matches(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT token FROM main."+TABLE+" WHERE source=?",new String[]{source})){
            return c.moveToFirst()&&token.equals(c.getString(0))&&!c.moveToNext();
        }
    }
    /** Recheck the exact definitions and the freshly armed tag after acquiring the writer. */
    boolean unchanged(SQLiteDatabase writer){
        if(!writer.inTransaction())throw new IllegalStateException("R24_WITNESS_WRITER");
        verified(writer);
        return matches(writer);
    }
}
