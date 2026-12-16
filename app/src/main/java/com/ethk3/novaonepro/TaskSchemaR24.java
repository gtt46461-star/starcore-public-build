package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import java.util.regex.*;
import com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952;

/** Android treats CREATE IF NOT EXISTS as schema work even when the object
 * exists. Under the queue's existing write transaction, inspect all task
 * objects in one snapshot before asking SQLite to compile any DDL. */
final class TaskSchemaR24 {
    private static final Pattern HEAD=Pattern.compile(
            "^(CREATE (?:TABLE|(?:UNIQUE )?INDEX|TRIGGER) )IF NOT EXISTS ([A-Za-z_][A-Za-z_0-9]*)(?= |\\()");
    private final Map<String,String> originals;
    private final Map<String,String> stored;
    private final Map<String,String> migrationGuards;

    static TaskSchemaR24 of(String clock,List<String> recovery,String... queue){
        List<String> ordered=new ArrayList<>();
        ordered.add(clock);
        Collections.addAll(ordered,queue);
        ordered.addAll(recovery);
        return new TaskSchemaR24(ordered);
    }

    private TaskSchemaR24(List<String> ordered){
        Map<String,String> source=new LinkedHashMap<>(),expected=new LinkedHashMap<>();
        for(String sql:ordered){
            Matcher m=HEAD.matcher(sql);
            if(!m.find()||source.put(m.group(2),sql)!=null)
                throw new IllegalStateException("R24_TASK_DDL_DECLARATION");
            // sqlite_master omits IF NOT EXISTS. Keep every byte after the
            // object name, including literals, constraints and trigger bodies.
            expected.put(m.group(2),m.group(1)+sql.substring(m.start(2)));
        }
        originals=Collections.unmodifiableMap(source);
        stored=Collections.unmodifiableMap(expected);
        Map<String,String> migrated=new LinkedHashMap<>();
        migrated.put("r967_task_active_delete",ResearchMigrationRegistryR952.permittedTaskDeleteR24());
        migrated.put("r967_input_pin_active_delete",ResearchMigrationRegistryR952.permittedPinDeleteR24());
        if(!stored.keySet().containsAll(migrated.keySet()))throw new IllegalStateException("R24_TASK_MISSING_BASE");
        migrationGuards=Collections.unmodifiableMap(migrated);
    }

    // CP4 permits pruning only against a verified archive or an exact input
    // binding. Only the migration owner can install those variants. Never
    // infer a permit from a table name or relax the original on missing DDL.
    private Map<String,String> resolved(SchemaObjectSnapshotR26 objects){
        Map<String,String> result=null;
        for(Map.Entry<String,String> entry:migrationGuards.entrySet()){
            if(!entry.getValue().equals(objects.firstSql(entry.getKey())))continue;
            if(result==null)result=new LinkedHashMap<>(stored);
            result.put(entry.getKey(),entry.getValue());
        }
        return result==null?stored:result;
    }

    int ensure(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException("R24_TASK_DDL_REQUIRES_TRANSACTION");
        SchemaObjectSnapshotR26 existing=SchemaObjectSnapshotR26.read(db,stored.keySet());
        Map<String,String> exact=resolved(existing);
        if(existing.matches(exact))return 0;
        List<String> pending=new ArrayList<>();
        for(Map.Entry<String,String> entry:exact.entrySet()){
            String name=entry.getKey();
            if(!existing.contains(name))pending.add(originals.get(name));
            else if(!existing.matches(Collections.singletonMap(name,entry.getValue())))
                throw new IllegalStateException("R24_TASK_DDL_CONFLICT:"+name);
        }
        for(String sql:pending)db.execSQL(sql);
        if(!SchemaObjectSnapshotR26.read(db,stored.keySet()).matches(exact))
            throw new IllegalStateException("R24_TASK_DDL_READBACK");
        return pending.size();
    }
}
