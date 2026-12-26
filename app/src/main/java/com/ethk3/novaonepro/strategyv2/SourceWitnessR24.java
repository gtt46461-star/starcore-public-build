package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.SchemaDomainCoordinatorR926;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A data_version change covers the WHOLE database. A large nonempty original
 * can otherwise lose every read-side validation to an unrelated heartbeat.
 * Only a contended declared source acquires these guards. The existing
 * owner still hashes ALL original values outside the writer. A source write
 * invalidates this attempt inside that very transaction, on any connection.
 * Neither a row count nor a prior digest is accepted as proof.
 */
public final class SourceWitnessR24 {
    private static final String FEEDBACK="r26_feedback";
    static final String OP="R34_RETENTION_SOURCE_WITNESS";
    static final String TABLE="r24_retention_read_epoch";
    private static final String CREATE="CREATE TABLE "+TABLE+
            "(source TEXT PRIMARY KEY NOT NULL,token TEXT)";
    private static final String[] EVENTS={"INSERT","UPDATE","DELETE"};
    private final String source,token;
    private SourceWitnessR24(String source){this(source,UUID.randomUUID().toString());}
    private SourceWitnessR24(String source,String token){
        if(!SchemaUnitPlanR34.PROTECTED_TABLES_095.contains(source)
                ||!source.matches("[a-zA-Z_][a-zA-Z0-9_]*"))throw new IllegalArgumentException("R24_WITNESS_SOURCE");
        this.source=source;
        this.token=token;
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
        verifyEpoch(db);
    }
    private static void verifyEpoch(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM main.sqlite_master WHERE tbl_name=? COLLATE NOCASE "+
                "AND (type='trigger' OR type='index' AND sql IS NOT NULL) LIMIT 1",new String[]{TABLE})){
            if(c.moveToFirst())throw new IllegalStateException("R24_WITNESS_ATTACHMENT");
        }
    }
    /** Publication may commute a NULL invalidation only for the reviewed
     * table, full guard triplet and a side-effect-free epoch table. In
     * particular an unfinished guard migration is never a usable prefix. */
    static String definitionR35(String source,int index){
        if(index<0||index>EVENTS.length)throw new IllegalArgumentException("R35_WITNESS_INDEX");
        return new SourceWitnessR24(source,null).sql(index);
    }
    static String checkPublicationR35(SQLiteDatabase db,String source,java.util.Collection<String> triggers){
        boolean referenced=false;
        for(String ddl:triggers){
            String text=ddl.toLowerCase(java.util.Locale.ROOT);
            if(text.contains(TABLE)||text.contains("r24_source_"))referenced=true;
        }
        if(!referenced)return null;
        if(!SchemaUnitPlanR34.PROTECTED_TABLES_095.contains(source))
            throw new IllegalStateException("R35_WITNESS_UNPROTECTED:"+source);
        SourceWitnessR24 guard=new SourceWitnessR24(source,null);
        guard.verified(db);
        String actual;
        try(Cursor c=db.rawQuery("SELECT sql FROM main.sqlite_master WHERE type='table' AND name=?",new String[]{source})){
            if(!c.moveToFirst()||(actual=c.getString(0))==null||c.moveToNext())
                throw new IllegalStateException("R35_WITNESS_NO_TABLE:"+source);
        }
        boolean reviewed=false;
        for(String prior:RetentionDefinitionsR34.DEFINITIONS.get(source)){
            if(actual.equals(prior.replaceFirst("^CREATE TABLE IF NOT EXISTS ","CREATE TABLE ")))reviewed=true;
        }
        if(!reviewed)throw new IllegalStateException("R35_WITNESS_UNREVIEWED:"+source);
        StringBuilder binding=new StringBuilder(actual).append('|').append(CREATE);
        for(int i=1;i<=EVENTS.length;i++){
            if(!triggers.contains(guard.sql(i)))throw new IllegalStateException("R35_WITNESS_NOT_COMPLETE:"+source);
            binding.append('|').append(guard.sql(i));
        }
        for(String ddl:triggers){
            String text=ddl.toLowerCase(java.util.Locale.ROOT);
            if((text.contains(TABLE)||text.contains("r24_source_"))&&!guard.sql(1).equals(ddl)
                    &&!guard.sql(2).equals(ddl)&&!guard.sql(3).equals(ddl))
                throw new IllegalStateException("R35_WITNESS_EXTRA_ACCESS:"+source);
        }
        return StatsR27.sha256(binding.toString());
    }

    /** Also used by startup. 411-413 committed these statements in order,
     * one per writer grant, before assigning the first per-source token.
     * Never infer the SQL or the set of removable names from a name pattern. */
    public static Set<String> feedbackPrefix(SQLiteDatabase db){
        SourceWitnessR24 guard=new SourceWitnessR24(FEEDBACK);
        Set<String> exact=new LinkedHashSet<>();
        if(!guard.present(db,0))return exact;
        verifyEpoch(db);
        for(int i=1;i<=EVENTS.length;i++){
            if(!guard.present(db,i))continue;
            if(i!=exact.size()+1)throw new IllegalStateException("R24_WITNESS_GAP");
            exact.add(guard.name(i));
        }
        return exact;
    }
    public static String feedbackDdl(int index){
        if(index<1||index>EVENTS.length)throw new IllegalArgumentException("R24_WITNESS_INDEX");
        return new SourceWitnessR24(FEEDBACK).sql(index);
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
            boolean critical=which!=0&&FEEDBACK.equals(source);
            DatabaseCoordinator.WriteContext work=unit(true);
            if(critical)work=work.withWorkload(2,2048L,3,1,true);
            writer.write(work,db->{
                if(!db.inTransaction())throw new IllegalStateException("R24_WITNESS_OWNER");
                if(!guard.present(db,which)){
                    if(critical)SchemaDomainCoordinatorR926.migrateFeedbackWitnessR24(db,which);
                    else db.execSQL(guard.sql(which));
                }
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
