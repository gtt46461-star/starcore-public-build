package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import com.ethk3.novaonepro.*;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.OwnerRecoveryR24AndroidTest.number;

/** Disposable database only. Drive the actual claim, writer, receipt, owner restart and report. */
public final class LegacyExport35Test {
    private static final String ID="r27-legacy-export";
    private static final String CACHE="SELECT payload_json FROM r27_chart_cache WHERE panel_id='legacy' AND key='export'";
    private static final String COMMITS="SELECT count(*) FROM r31_commit_receipt WHERE task_id='r27-legacy-export'";
    private static final String PROGRESS="SELECT count(*) FROM r30r1_task_progress WHERE task_id='r27-legacy-export'";
    private static final String GENOMES=DbHelper.TABLE_R908_ALGORITHM_GENOME;
    private static final String DENY="legacy_abort_r35";
    private static final DatabaseCoordinator.WriteContext SCHEMA=DatabaseCoordinator.WriteContext.of(
            DatabaseCoordinator.WriteClass.MIGRATION,"R35_SYNTHETIC_LEGACY_EXPORT");
    private static String value(SQLiteDatabase db,String sql){
        try(var c=db.rawQuery(sql,null)){assertTrue(sql,c.moveToFirst());return c.getString(0);}
    }
    private static void write(DbStore store,String sql,Object... args){
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(SCHEMA,db->{db.execSQL(sql,args);return 0;});
    }
    private static ResearchPoolR27.Outcome turn(DbStore store)throws Exception{
        String owner="legacy35-"+UUID.randomUUID();
        R344B05CheckpointNativeTest.drainWriter(store);
        var claim=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                RuntimeCoordinatorR26.controlContextR31("R344_B05_CASE_CLAIM"),db->{
                    RuntimeCoordinatorR26.registerSessionR34(db,owner);
                    return RuntimeCoordinatorR26.claimWithinR31(db,ID,owner,"R27",null);
                });
        assertNotNull(claim);
        try(var runtime=new RuntimeR27(store,owner)){
            RuntimeCoordinatorR26.bindBackgroundClaim(claim);
            try{return runtime.new LegacyExportTask().step(runtime.pool().new Worker(store.readable(),"R35-legacy"));}
            finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
        }
    }
    private static void refused(DbStore store,String part)throws Exception{
        try{turn(store);fail("accepted "+part);}
        catch(RuntimeException rejected){
            StringBuilder cause=new StringBuilder();
            for(Throwable t=rejected;t!=null;t=t.getCause())cause.append(t).append(" / ");
            assertTrue(cause.toString(),cause.toString().contains(part));
            System.out.println("R35_LEGACY_REJECTED "+part);
        }
    }
    private static void genome(DbStore store,AlgorithmGenomeR908 g){
        write(store,"INSERT INTO "+GENOMES+"(genome_id,display_name_zh,genome_spec,structural_hash,generation,state_blob,status,created_at,updated_at)"
                +" VALUES(?,?,?,?,0,'{}','RESEARCH',1,1)",g.genomeId,"synthetic",g.canonical(),g.structuralHash);
    }
    @Test public void committedPagesAreReadBackAndNeverCountedAgain()throws Exception{
        var app=new R26RuntimeDeviceTest.Sandbox(ApplicationProvider.getApplicationContext());
        DbStore store=new DbStore(app);
        try{
            Field173NativeEvidence.prepareResearchSchema(store);
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(SCHEMA,db->{
                RuntimeSchemaR26.ensure(db);SchemaR27.ensure(db);
                db.execSQL("CREATE TABLE IF NOT EXISTS r974_model_lineage(child_id TEXT NOT NULL,parent_id TEXT NOT NULL,"
                        +"parent_role TEXT NOT NULL,parent_ast TEXT NOT NULL,evidence_hash TEXT NOT NULL,created_issue TEXT NOT NULL,PRIMARY KEY(child_id,parent_id))");
                return 0;
            });
            var db=store.readable();
            assertEquals(0,number(db,COMMITS));assertEquals(0,number(db,PROGRESS));
            assertEquals(0,turn(store).units);
            String initial=value(db,CACHE);
            assertEquals(2,number(db,"SELECT count(*) FROM r27_legacy_export WHERE status='READONLY_REFERENCE'"));
            assertEquals(1,number(db,COMMITS));assertEquals(0,number(db,PROGRESS));
            assertEquals(0,turn(store).units);assertEquals(initial,value(db,CACHE));assertEquals(1,number(db,COMMITS));
            var g=AlgorithmGenomeR908.seed(193552L,0,"");
            genome(store,g);
            write(store,"CREATE TRIGGER "+DENY+" BEFORE INSERT ON r27_chart_cache WHEN NEW.panel_id='legacy' "
                    +"BEGIN SELECT RAISE(ABORT,'R35_INTERRUPTED_EXPORT'); END");
            refused(store,"R35_INTERRUPTED_EXPORT");
            assertEquals(initial,value(db,CACHE));assertEquals(1,number(db,COMMITS));assertEquals(0,number(db,PROGRESS));
            assertEquals(2,number(db,"SELECT count(*) FROM r27_legacy_export"));
            write(store,"DROP TRIGGER "+DENY);
            assertEquals(1,turn(store).units);
            assertEquals(1,number(db,PROGRESS+" AND work_cursor=1 AND work_unit='POLICY'"));
            assertEquals(2,number(db,COMMITS));
            assertEquals(0,turn(store).units);
            assertEquals(1,number(db,"SELECT count(*) FROM r27_legacy_export WHERE source_table='"+GENOMES+"' "
                    +"AND status='LEGACY_NOT_REPRODUCIBLE' AND policy_hash IS NULL AND reproduced=0 AND compared=0"));
            assertEquals(g.canonical(),value(db,"SELECT genome_spec FROM "+GENOMES));
            try(var read=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                String rows=JsonR27.write(ReportSnapshotR30.capture(read,null,null,t->null).data.get("legacy"));
                assertTrue(rows,rows.contains(g.genomeId)&&rows.contains("LEGACY_NOT_REPRODUCIBLE")&&rows.contains("READONLY_REFERENCE"));
            }
            final int links=25;
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(SCHEMA,tx->{
                for(int i=0;i<links;i++)tx.execSQL("INSERT INTO r974_model_lineage VALUES(?,'parent','R974','f',?,'202610220001')",
                        new Object[]{"child-"+i,HashingSU1.text("synthetic-"+i)});
                return 0;
            });
            assertEquals(24,turn(store).units);assertEquals(1,turn(store).units);
            assertEquals(0,turn(store).units);
            assertEquals(4,number(db,COMMITS));assertEquals(links,number(db,"SELECT count(*) FROM r27_lineage WHERE origin='R974'"));
            assertEquals(links,number(db,"SELECT count(*) FROM r974_model_lineage"));
            assertEquals(1,number(db,PROGRESS+" AND work_cursor=1"));
            assertEquals(0,number(db,"SELECT count(*) FROM "+DbHelper.TABLE_REAL_TRADE_LEDGER));
            assertEquals(0,number(db,"SELECT count(*) FROM r27_certificate"));
            assertEquals(0,number(db,"SELECT count(*) FROM pragma_foreign_key_check"));
            // More than one page. Advancing an evidence cursor cannot consume an unseen row.
            for(int i=0;i<25;i++)genome(store,AlgorithmGenomeR908.seed(810001L+i,0,""));
            assertEquals(24,turn(store).units);
            assertEquals(1,number(db,PROGRESS+" AND work_cursor=25 AND known_latest=26 AND pending=1"));
            assertEquals(1,turn(store).units);
            assertEquals(0,turn(store).units);
            assertEquals(1,number(db,PROGRESS+" AND work_cursor=26 AND known_latest=26 AND pending=0"));
            assertEquals(26,number(db,"SELECT count(*) FROM r27_legacy_export WHERE source_table='"+GENOMES+"' AND reproduced=0 AND compared=0"));
            assertEquals(6,number(db,COMMITS));
            String last=" FROM r31_commit_receipt WHERE task_id='r27-legacy-export' ORDER BY rowid DESC LIMIT 1";
            String key=value(db,"SELECT commit_key"+last),payload=value(db,"SELECT payload_hash"+last);
            write(store,"UPDATE r31_commit_receipt SET payload_hash=? WHERE commit_key=?",HashingSU1.text("fixture fault"),key);
            refused(store,"R31_INTEGRITY_LEGACY_EXPORT_RECEIPT_PAYLOAD");
            assertEquals(6,number(db,COMMITS));assertEquals(HashingSU1.text("fixture fault"),value(db,"SELECT payload_hash"+last));
            write(store,"UPDATE r31_commit_receipt SET payload_hash=? WHERE commit_key=?",payload,key);
            assertEquals(0,turn(store).units);
            write(store,"UPDATE r27_legacy_export SET compared='broken' WHERE source_id='R943_ATOMIC_NETWORK'");
            refused(store,"R31_INTEGRITY_LEGACY_EXPORT_REFERENCE_TYPES");
            write(store,"UPDATE r27_legacy_export SET compared=1 WHERE source_id='R943_ATOMIC_NETWORK'");
            refused(store,"R31_INTEGRITY_LEGACY_EXPORT_REFERENCE");
            assertEquals(6,number(db,COMMITS));assertEquals(1,number(db,"SELECT compared FROM r27_legacy_export WHERE source_id='R943_ATOMIC_NETWORK'"));
            assertEquals(0,number(db,"SELECT count(*) FROM "+DbHelper.TABLE_REAL_TRADE_LEDGER));
            assertEquals(0,number(db,"SELECT count(*) FROM r27_certificate"));
            System.out.println("R35_LEGACY_ROUNDTRIP references=2 classified=26 links=25 commits=6 certificates=0 trades=0");
        }finally{store.close();R26RuntimeDeviceTest.remove(app.root);}
    }
}
