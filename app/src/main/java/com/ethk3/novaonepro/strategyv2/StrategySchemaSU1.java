package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

/** Incremental journaled migration, called only inside ResearchSchemaCoordinator's writer. */
public final class StrategySchemaSU1 {
    public static final String JOURNAL="su1_migration_unit_v2";
    public static final String STEP="SU1_STORAGE_FOUNDRY_RUNTIME_V1";
    private static final java.util.Map<SQLiteDatabase,Integer> VERIFIED=java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final String[] JOURNAL_GUARDS={
        "CREATE TRIGGER IF NOT EXISTS su1_migration_v2_no_update BEFORE UPDATE ON su1_migration_unit_v2 BEGIN SELECT RAISE(ABORT,'SU1_MIGRATION_JOURNAL_IMMUTABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS su1_migration_v2_no_delete BEFORE DELETE ON su1_migration_unit_v2 BEGIN SELECT RAISE(ABORT,'SU1_MIGRATION_JOURNAL_IMMUTABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS su1_migration_v2_no_replace BEFORE INSERT ON su1_migration_unit_v2 WHEN EXISTS(SELECT 1 FROM su1_migration_unit_v2 WHERE unit=NEW.unit) BEGIN SELECT RAISE(ABORT,'SU1_MIGRATION_JOURNAL_IMMUTABLE'); END"
    };
    private StrategySchemaSU1() {}
    private static final String JOURNAL_SQL="CREATE TABLE IF NOT EXISTS su1_migration_unit_v2(unit INTEGER PRIMARY KEY,sql_hash TEXT NOT NULL,installed_at INTEGER NOT NULL)";
    private static final String[] CONTROL_NAMES={
            JOURNAL,"su1_migration_v2_no_update","su1_migration_v2_no_delete","su1_migration_v2_no_replace"};
    private static final String PROGRAM="su1_runtime_program", COHORT="su1_cohort_runtime",
            IMMUTABLE="su1_cohort_runtime_immutable";
    private static final String[] INSPECT={CONTROL_NAMES[0],CONTROL_NAMES[1],CONTROL_NAMES[2],CONTROL_NAMES[3],
            PROGRAM,COHORT,IMMUTABLE};
    // SQLite removes the existence clause and final statement delimiter from
    // sqlite_master. Do not erase whitespace inside the trigger's string literals.
    private static String stored(String sql){
        String text=sql.replaceFirst(" IF NOT EXISTS "," ");
        return text.endsWith(";")?text.substring(0,text.length()-1):text;
    }
    private static String expectedTable(String name){
        String prefix="CREATE TABLE IF NOT EXISTS "+name+" ";
        for(String sql:SqlStatementsSU1.SQL)if(sql.startsWith(prefix))return stored(sql);
        throw new IllegalStateException("SU1_UNKNOWN_PREVIEW_TABLE");
    }
    private static final String PROGRAM_SQL=expectedTable(PROGRAM),COHORT_SQL=expectedTable(COHORT);
    private static final String[] CONTROLS={JOURNAL_SQL,JOURNAL_GUARDS[0],JOURNAL_GUARDS[1],JOURNAL_GUARDS[2]};
    private static final String[] EXPECTED={stored(CONTROLS[0]),stored(CONTROLS[1]),stored(CONTROLS[2]),stored(CONTROLS[3])};

    // This snapshot belongs only to the writer's current step. Nothing about
    // a rolled-back installation is cached for the following invocation.
    static final class Inventory {
        private final java.util.Map<String,String> sql=new java.util.HashMap<>();
        private Inventory(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT name,type,sql FROM main.sqlite_master WHERE name IN (?,?,?,?,?,?,?)",INSPECT)){
                while(c.moveToNext()){
                    String name=c.getString(0);
                    String type=JOURNAL.equals(name)||PROGRAM.equals(name)||COHORT.equals(name)?"table":"trigger";
                    if(!type.equals(c.getString(1))||c.isNull(2)||sql.put(name,c.getString(2))!=null)
                        throw new IllegalStateException("SU1_JOURNAL_OBJECT_MISMATCH");
                }
            }
            for(int i=0;i<CONTROL_NAMES.length;i++){
                String actual=sql.get(CONTROL_NAMES[i]);
                if(actual!=null&&!EXPECTED[i].equals(actual))
                    throw new IllegalStateException("SU1_JOURNAL_DEFINITION_MISMATCH");
            }
        }
        static Inventory read(SQLiteDatabase db){return new Inventory(db);}
        int ensure(SQLiteDatabase db){
            int installed=0;
            for(int i=0;i<CONTROL_NAMES.length;i++)if(!sql.containsKey(CONTROL_NAMES[i])){
                db.execSQL(CONTROLS[i]);
                installed++;
            }
            if(installed>0){
                Inventory reopened=read(db);
                for(String name:CONTROL_NAMES)if(!reopened.sql.containsKey(name))
                    throw new IllegalStateException("SU1_JOURNAL_INSTALL_INCOMPLETE");
            }
            return installed;
        }
    }

    public static boolean advance(SQLiteDatabase db){
        Inventory inventory=Inventory.read(db);
        inventory.ensure(db);
        if(upgradePreview(db,inventory))return false;
        int installed;
        try(Cursor c=db.rawQuery("SELECT count(*) FROM su1_migration_unit_v2",null)){c.moveToFirst();installed=c.getInt(0);}
        if(installed>SqlStatementsSU1.SQL.length)throw new IllegalStateException("SU1_MIGRATION_AHEAD");
        // Exactly one complete DDL/DML statement plus its receipt per bounded owner invocation.
        if(installed<SqlStatementsSU1.SQL.length){
            db.beginTransaction();
            try{
                String sql=SqlStatementsSU1.SQL[installed];
                // R31: draw clock triggers attach to the Critical draws table; install them as authenticated deltas.
                if(com.ethk3.novaonepro.SchemaDomainCoordinatorR926.isR31Su1DrawClockTrigger(sql))
                    com.ethk3.novaonepro.SchemaDomainCoordinatorR926.installR31Su1DrawClockTrigger(db,sql);
                else db.execSQL(sql);
                db.execSQL("INSERT INTO su1_migration_unit_v2 VALUES(?,?,?)",new Object[]{installed,HashingSU1.text(sql),System.currentTimeMillis()});
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
        // Only the last receipt can make this prefix complete. Full journal,
        // guards, hashes and object definitions are mandatory before READY.
        return installed+1>=SqlStatementsSU1.SQL.length && ready(db);
    }
    public static boolean ready(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT sql FROM main.sqlite_master WHERE type='table' AND name='su1_migration_unit_v2'",null)){if(!c.moveToFirst()||!EXPECTED[0].equals(c.getString(0)))return false;}
        // An incomplete journal can never be READY. Do not rehash its growing prefix on
        // every service quantum; verify every immutable unit and object once it is complete.
        try(Cursor c=db.rawQuery("SELECT count(*) FROM su1_migration_unit_v2",null)){if(!c.moveToFirst()||c.getInt(0)!=SqlStatementsSU1.SQL.length)return false;}
        int version;try(Cursor c=db.rawQuery("PRAGMA schema_version",null)){if(!c.moveToFirst())return false;version=c.getInt(0);}
        if(!java.util.Arrays.equals(Definitions.UNITS,SqlStatementsSU1.SQL))return false;
        Integer known=VERIFIED.get(db);if(known!=null&&known==version)return true;
        try(Cursor c=db.rawQuery("SELECT unit,sql_hash FROM su1_migration_unit_v2 ORDER BY unit",null)){
            int n=0;while(c.moveToNext()){if(n>=SqlStatementsSU1.SQL.length||c.getInt(0)!=n||!Definitions.HASHES[n].equals(c.getString(1)))return false;n++;}
            if(n!=SqlStatementsSU1.SQL.length)return false;
        }catch(android.database.sqlite.SQLiteException absent){return false;}
        if(!objectsMatchR24(db))return false;
        try(Cursor c=db.rawQuery("PRAGMA schema_version",null)){
            if(!c.moveToFirst()||c.getInt(0)!=version)return false;
        }
        // A rolled-back migration can give its schema_version to unrelated DDL.
        // A check inside the writer transaction must not publish a readiness cache.
        if(!db.inTransaction())VERIFIED.put(db,version);
        return true;
    }

    private static final java.util.regex.Pattern CREATE_R24=java.util.regex.Pattern.compile(
            "^CREATE (?:UNIQUE )?(?:TABLE|INDEX|TRIGGER) IF NOT EXISTS ([a-z0-9_]+)");

    /** Cache only the immutable package side. A schema-version miss still reads
     * every journal row and every object, including all three journal guards. */
    private static final class Definitions {
        static final String[] UNITS=SqlStatementsSU1.SQL.clone();
        static final String[] HASHES=new String[UNITS.length];
        static final java.util.Map<String,String> OBJECTS;
        static final String[] NAMES;
        static final String QUERY;
        static {
            for(int i=0;i<UNITS.length;i++)HASHES[i]=HashingSU1.text(UNITS[i]);
            java.util.Map<String,String> required=new java.util.LinkedHashMap<>();
            for(String[] group:new String[][]{JOURNAL_GUARDS,UNITS}){
                for(String sql:group){
                    java.util.regex.Matcher name=CREATE_R24.matcher(sql);
                    if(name.find()){
                        if(required.put(name.group(1),stored(sql))!=null)
                            throw new IllegalStateException("SU1_DUPLICATE_SCHEMA_OBJECT");
                    }else if(sql.startsWith("CREATE "))throw new IllegalStateException("SU1_UNNAMED_OBJECT");
                }
            }
            if(required.isEmpty()||required.size()>999)throw new IllegalStateException("SU1_SCHEMA_SIZE");
            OBJECTS=java.util.Collections.unmodifiableMap(required);
            NAMES=required.keySet().toArray(new String[0]);
            QUERY="SELECT name,sql FROM main.sqlite_master WHERE name IN ("+
                    String.join(",",java.util.Collections.nCopies(NAMES.length,"?"))+")";
        }
    }
    // Older ALTER TABLE migrations and imports can vary the layout. Preserve
    // whitespace in quoted values, SQL token boundaries and literal contents.
    private static final java.util.regex.Pattern TOKEN=java.util.regex.Pattern.compile(
            "'(?:''|[^'])*'|\"(?:\"\"|[^\"])*\"|[A-Za-z0-9_]+|\\S");
    private static boolean sameDefinition(String name,String expected,String actual){
        if(expected.equals(actual))return true;
        if(name.startsWith("su1_migration_v2_"))return false;
        if(PROGRAM.equals(name)){
            String compatible="DEFAULT '0000000000000000000000000000000000000000000000000000000000000000'";
            expected=expected.replace(compatible,"");
            actual=actual.replace(compatible,"");
        }
        java.util.regex.Matcher left=TOKEN.matcher(expected),right=TOKEN.matcher(actual);
        while(left.find())if(!right.find()||!left.group().equals(right.group()))return false;
        return !right.find();
    }
    private static boolean objectsMatchR24(SQLiteDatabase db){
        java.util.Set<String> pending=new java.util.HashSet<>(Definitions.OBJECTS.keySet());
        try(Cursor c=db.rawQuery(Definitions.QUERY,Definitions.NAMES)){
            while(c.moveToNext()){
                String name=c.getString(0);
                if(!pending.remove(name)||c.isNull(1)
                        ||!sameDefinition(name,Definitions.OBJECTS.get(name),c.getString(1)))return false;
            }
        }
        return pending.isEmpty();
    }
    private static boolean column(SQLiteDatabase db,String table,String name){try(Cursor c=db.rawQuery("PRAGMA table_info("+table+")",null)){while(c.moveToNext())if(name.equals(c.getString(1)))return true;return false;}}
    private static boolean upgradePreview(SQLiteDatabase db, Inventory inventory){
        // Preserve the immutable V1 journal and all its evidence. Each ALTER is one atomic
        // statement. The separate V2 journal validates the complete final schema afterwards.
        String program=inventory.sql.get(PROGRAM),cohort=inventory.sql.get(COHORT);
        if(program!=null&&!PROGRAM_SQL.equals(program)&&!column(db,PROGRAM,"kernel_hash")){
            db.execSQL("ALTER TABLE su1_runtime_program ADD COLUMN kernel_hash TEXT NOT NULL DEFAULT '0000000000000000000000000000000000000000000000000000000000000000' CHECK(length(kernel_hash)=64)");return true;
        }
        if(cohort!=null){
            if(!COHORT_SQL.equals(cohort)&&!column(db,COHORT,"state")){db.execSQL("ALTER TABLE su1_cohort_runtime ADD COLUMN state TEXT NOT NULL DEFAULT 'OPEN' CHECK(state IN ('OPEN','STOPPED','CLOSED'))");return true;}
            if(!COHORT_SQL.equals(cohort)&&!column(db,COHORT,"stop_reason")){db.execSQL("ALTER TABLE su1_cohort_runtime ADD COLUMN stop_reason TEXT NOT NULL DEFAULT ''");return true;}
            String old=inventory.sql.get(IMMUTABLE);
            if(old!=null&&"73a1240a54fc0d794b2aaeb2893b79509ee8c07c965bb0672a4746b2de509799".equals(HashingSU1.text(normal(old)))){
                db.execSQL("DROP TRIGGER su1_cohort_runtime_immutable");return true;
            }
        }return false;
    }
    private static final java.util.regex.Pattern SPACE_R24=java.util.regex.Pattern.compile("\\s+");
    private static final java.util.regex.Pattern END_R24=java.util.regex.Pattern.compile(";+$");
    private static String normal(String sql){
        String text=sql.replace("DEFAULT '0000000000000000000000000000000000000000000000000000000000000000'","")
                .replace("IF NOT EXISTS ","");
        return END_R24.matcher(SPACE_R24.matcher(text).replaceAll("")).replaceAll("");
    }
}
