package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.r952.ResultOriginR24;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;

public final class Publication35Test {
    static void schema(SQLiteDatabase db) {
        db.execSQL(RetentionDefinitionsR34.DEFINITIONS.get("r26_evolution")[0]);
        db.execSQL("CREATE TABLE r24_retention_read_epoch(source TEXT PRIMARY KEY NOT NULL,token TEXT)");
        db.execSQL("INSERT INTO r24_retention_read_epoch VALUES('r26_evolution','token')");
    }
    static String trigger(int index){
        return "CREATE TRIGGER r24_source_r26_evolution_"+index+" AFTER "+new String[]{"","INSERT","UPDATE","DELETE"}[index]
            +" ON r26_evolution BEGIN UPDATE r24_retention_read_epoch SET token=NULL WHERE source='r26_evolution' AND token IS NOT NULL; END";
    }
    static void guards(SQLiteDatabase db){for(int i=1;i<=3;i++)db.execSQL(trigger(i));}
    static EvolutionPublicationSqlR31.Plan plan(SQLiteDatabase db){
        var batch=new ResearchWriteQueueR27.Batch();
        batch.add(StoreR27.R26_EVOLUTION_INSERT,"a","cmp","child","parent","op","cat","spec",1);
        batch.add(StoreR27.R26_EVOLUTION_ACCEPTED,"a");
        return new EvolutionPublicationSqlR31.Plan(db,batch.ops);
    }
    @Test public void exactWitnessIsCompatibleWithBothStatements(){
        try(var db=SQLiteDatabase.create(null)){
            schema(db);guards(db);
            var compiled=plan(db);
            assertEquals(2,compiled.shapes.size());
            compiled.requireCurrentTriggers(db);
        }
    }
    @Test public void partialSchemaIsNotInstalled(){
        try(var db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r24_typed_scan(scope TEXT PRIMARY KEY)");
            boolean installed=TypedFrontierR24.installed(db);
            System.out.println("SYNTHETIC scan-only installed="+installed);
            assertFalse(installed);
        }
    }
    @Test public void driftBetweenPrepareAndWriteDeniesPublication(){
        for(String damage:new String[]{"delete","change","epoch","temp","extra","recursive","access","table"})
        try(var db=SQLiteDatabase.create(null)){
            schema(db);guards(db);
            var prepared=plan(db);
            assertEquals(1,prepared.invalidationsR35.size());
            assertEquals(2,prepared.triggerChecksR35);
            switch(damage){
                case "delete":db.execSQL("DROP TRIGGER r24_source_r26_evolution_3");break;
                case "change":
                    db.execSQL("DROP TRIGGER r24_source_r26_evolution_1");
                    db.execSQL(trigger(1).replace("token=NULL","token='rewritten'"));break;
                case "epoch":db.execSQL("CREATE TRIGGER bonus AFTER UPDATE ON r24_retention_read_epoch BEGIN SELECT 1; END");break;
                case "temp":db.execSQL("CREATE TEMP TRIGGER bonus AFTER INSERT ON r26_evolution BEGIN SELECT 1; END");break;
                case "extra":db.execSQL("CREATE TRIGGER bonus INSERT ON r26_evolution BEGIN SELECT 1; END");break;
                case "recursive":db.execSQL("PRAGMA recursive_triggers=ON");break;
                case "access":db.execSQL("CREATE TRIGGER watcher AFTER DELETE ON r26_evolution BEGIN SELECT token FROM r24_retention_read_epoch; END");break;
                case "table":db.execSQL("ALTER TABLE r26_evolution ADD COLUMN unverified TEXT");break;
            }
            assertThrows(damage,IllegalStateException.class,()->prepared.requireCurrentTriggers(db));
            assertThrows(damage,IllegalStateException.class,()->plan(db));
            assertEquals("token",Bridge35Test.read(db,"SELECT token FROM r24_retention_read_epoch"));
        }
    }
    @Test public void guardCoverageForDependentTables(){
        for(String source:new String[]{"r30r1_analysis_run","r30r1_research_measure"})
        try(var db=SQLiteDatabase.create(null)){
            db.execSQL(RetentionDefinitionsR34.DEFINITIONS.get(source)[0]);
            db.execSQL(SourceWitnessR24.definitionR35(source,0));
            for(int i=1;i<=3;i++)db.execSQL(SourceWitnessR24.definitionR35(source,i));
            java.util.List<String> keys=new java.util.ArrayList<>();
            try(var c=db.rawQuery("PRAGMA table_info("+source+")",null)){
                while(c.moveToNext())if(c.getInt(5)>0)keys.add(c.getString(1));
            }
            String sql="INSERT OR IGNORE INTO "+source+"("+String.join(",",keys)+") VALUES("
                    +String.join(",",java.util.Collections.nCopies(keys.size(),"?"))+")";
            var batch=new ResearchWriteQueueR27.Batch();
            batch.add(sql,java.util.Collections.nCopies(keys.size(),"k").toArray());
            var checked=new EvolutionPublicationSqlR31.Plan(db,batch.ops);
            assertEquals(java.util.Collections.singleton(source),checked.invalidationsR35.keySet());
            checked.requireCurrentTriggers(db);
        }
    }
    static void execute(SQLiteDatabase db,ResearchWriteQueueR27.Batch batch,boolean commit) throws Exception{
        db.beginTransaction();
        try{
            if(batch.before!=null)assertTrue(batch.before.call(db)>=0);
            for(var op:batch.ops)db.execSQL(op.sql,op.args);
            if(batch.after!=null)assertTrue(batch.after.call(db)>=0);
            if(commit)db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static void provision(SQLiteDatabase db){
        schema(db);guards(db);
        for(String ddl:EvolutionPublicationStoreR31.DDL)db.execSQL(ddl);
        db.execSQL("CREATE TABLE r27_evolution_cursor(loop TEXT PRIMARY KEY,generation INTEGER NOT NULL,step INTEGER NOT NULL,dataset_hash TEXT NOT NULL,rng_state INTEGER NOT NULL,snapshot TEXT NOT NULL,updated_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE r26_task(task_id TEXT PRIMARY KEY,owner TEXT,fence INTEGER,status TEXT)");
        db.execSQL("INSERT INTO r26_task VALUES('r27-evolution','writer',9,'RUNNING')");
        db.execSQL("CREATE TABLE r26_session(session_id TEXT PRIMARY KEY,user_enabled INTEGER,state TEXT)");
        db.execSQL("INSERT INTO r26_session VALUES('writer',1,'RUNNING')");
        db.execSQL("CREATE TABLE r31_task_lease(task_id TEXT PRIMARY KEY,owner_epoch TEXT,fence INTEGER,boot_id TEXT,deadline_elapsed_ms INTEGER)");
        db.execSQL("INSERT INTO r31_task_lease VALUES('r27-evolution','writer',9,?,?)",
                new Object[]{IssueTimelineWriterR30.bootId(),android.os.SystemClock.elapsedRealtime()+300000});
    }
    @Test public void stagedPublicationReopensWithExactCursorAndInvalidatesOnce() throws Exception{
        java.io.File file=java.io.File.createTempFile("r35-publication",".db");
        var claim=new RuntimeCoordinatorR26.Claim("r27-evolution","writer",9,0);
        RuntimeCoordinatorR26.bindBackgroundClaim(claim);
        try{
            try(var writer=SQLiteDatabase.openOrCreateDatabase(file,null);var plain=SQLiteDatabase.create(null)){
                provision(writer);schema(plain);guards(plain);
                for(int step=0;step<3;step++){
                    String old="armed"+step;
                    for(var db:new SQLiteDatabase[]{plain,writer})
                        db.execSQL("UPDATE r24_retention_read_epoch SET token=?",new Object[]{old});
                    var batch=new ResearchWriteQueueR27.Batch();
                    if(step<=1)batch.add(StoreR27.R26_EVOLUTION_INSERT,"a","cmp","child","parent","op","cat","spec",1);
                    if(step==2)batch.add(StoreR27.R26_EVOLUTION_ACCEPTED,"a");
                    execute(plain,batch,true);
                    String snapshot="snapshot-"+step;
                    batch.add("INSERT OR REPLACE INTO r27_evolution_cursor(loop,generation,step,dataset_hash,rng_state,snapshot,updated_at) VALUES(?,?,?,?,?,?,?)",
                              "test",1,step,"dataset",step+5,snapshot,100L+step);
                    try(var read=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY);
                        var prepared=EvolutionPublicationStoreR31.prepare(read,"test",claim,"source",
                                   EvolutionPublicationStoreR31.CursorState.capture(read,"test"),batch,0)){
                        assertEquals(1,prepared.envelope.get("retentionRowWriteUpperBound"));
                        for(var page:prepared.stagingBatches())execute(writer,page,true);
                        prepared.verifyPrepared(read);
                        var publish=prepared.publicationBatch();
                        execute(writer,publish,false);
                        assertEquals(old,Bridge35Test.read(read,"SELECT token FROM r24_retention_read_epoch"));
                        assertEquals(step-1,EvolutionPublicationStoreR31.CursorState.capture(read,"test").step);
                        execute(writer,publish,true);
                        String token=Bridge35Test.read(read,"SELECT token FROM r24_retention_read_epoch");
                        assertEquals(Bridge35Test.read(plain,"SELECT token FROM r24_retention_read_epoch"),token);
                        assertEquals(step==1?old:null,token);
                        assertEquals(Bridge35Test.read(plain,"SELECT policy_hash||research_accepted FROM r26_evolution"),
                                Bridge35Test.read(read,"SELECT policy_hash||research_accepted FROM r26_evolution"));
                        var cursor=EvolutionPublicationStoreR31.CursorState.capture(read,"test");
                        assertEquals(step,cursor.step);
                        assertEquals(snapshot,EvolutionPublicationStoreR31.resolveSnapshot(read,cursor.snapshot));
                        assertEquals(""+(step+1),Bridge35Test.read(read,"SELECT count(*) FROM r31_evolution_publication WHERE state='COMPLETE'"));
                        assertThrows(RuntimeException.class,()->execute(writer,publish,true));
                    }
                }
            }
            try(var read=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals("child1",Bridge35Test.read(read,"SELECT policy_hash||research_accepted FROM r26_evolution"));
                var cursor=EvolutionPublicationStoreR31.CursorState.capture(read,"test");
                assertEquals("snapshot-2",EvolutionPublicationStoreR31.resolveSnapshot(read,cursor.snapshot));
                System.out.println("SYNTHETIC original/staged canonical rows matched, cursor="+cursor.snapshot+" COMMIT=3 rollback=3");
            }
        }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();assertTrue(SQLiteDatabase.deleteDatabase(file));}
    }
    @Test public void scratchCleanupRequiresReadableSealedSnapshotAndKeepsCursor()throws Exception{
        var claim=new RuntimeCoordinatorR26.Claim("r27-evolution","writer",9,0);
        RuntimeCoordinatorR26.bindBackgroundClaim(claim);
        try{
            for(boolean damaged:new boolean[]{true,false})try(var db=SQLiteDatabase.create(null)){
                provision(db);
                var logical=new ResearchWriteQueueR27.Batch();
                logical.add(StoreR27.R26_EVOLUTION_INSERT,"a","cmp","child","parent","op","cat","spec",1);
                logical.add("INSERT OR REPLACE INTO r27_evolution_cursor(loop,generation,step,dataset_hash,rng_state,snapshot,updated_at) VALUES(?,?,?,?,?,?,?)",
                        "test",1,0,"ds",150,"protected-original",1L);
                try(var p=EvolutionPublicationStoreR31.prepare(db,"test",claim,"source",
                        EvolutionPublicationStoreR31.CursorState.capture(db,"test"),logical,0)){
                    for(var page:p.stagingBatches())execute(db,page,true);
                    p.verifyPrepared(db);execute(db,p.publicationBatch(),true);
                }
                if(damaged){
                    String sql=Bridge35Test.read(db,"SELECT sql FROM sqlite_master WHERE name='r31_evolution_value_immutable'");
                    db.execSQL("DROP TRIGGER r31_evolution_value_immutable");
                    db.execSQL("UPDATE r31_evolution_value SET payload=X'1122' WHERE op_seq=-1");db.execSQL(sql);
                    assertThrows(IllegalStateException.class,()->EvolutionPublicationStoreR31.cleanupSlice(db,"test",claim));
                    assertEquals("2",Bridge35Test.read(db,"SELECT count(*) FROM r31_evolution_op"));
                }else{
                    var page=EvolutionPublicationStoreR31.cleanupSlice(db,"test",claim);
                    assertNotNull(page);
                    execute(db,page,false);
                    assertEquals("2",Bridge35Test.read(db,"SELECT count(*) FROM r31_evolution_op"));
                    execute(db,page,true);
                    assertNull(EvolutionPublicationStoreR31.cleanupSlice(db,"test",claim));
                    assertEquals("0",Bridge35Test.read(db,"SELECT count(*) FROM r31_evolution_op"));
                    assertEquals("protected-original",EvolutionPublicationStoreR31.resolveSnapshot(db,
                            EvolutionPublicationStoreR31.CursorState.capture(db,"test").snapshot));
                }
            }
        }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
    }
}
