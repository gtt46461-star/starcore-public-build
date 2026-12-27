package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.ResearchTableAdaptersR30R1;
import com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26;
import com.ethk3.novaonepro.strategyv2.SchemaR27;

/** Business-process admission for a report that precedes the first research
 * session. Never start a session, seed a model or stamp a retention audit. */
final class ReportRuntimeSourcesR35 {
    private ReportRuntimeSourcesR35(){}
    private static final String[] CHARTS={
            "SELECT panel_id,key,payload_json,updated_at FROM r27_chart_cache",
            "SELECT view_id,frame_id,run_id,payload_json,payload_hash,updated_at FROM r30r1_chart_cache",
            "SELECT generation,dataset_hash,births,rejected FROM r27_generation",
            "SELECT role,run_id,dataset_hash,source_commit FROM r30r1_analysis_run"
    };
    private static void compile(SQLiteDatabase db,String query){
        // Issue the real SELECT so missing projections also fail on a cold,
        // empty database. No model, evidence payload or result row is loaded.
        try(Cursor rows=db.rawQuery(query+" LIMIT 0",null)){
            if(rows.moveToFirst()||rows.getColumnCount()==0)
                throw new IllegalStateException("R35_REPORT_SOURCE_PROJECTION");
        }
    }

    static boolean readable(SQLiteDatabase db){
        if(!RuntimeSchemaR26.ready(db))return false;
        try(Cursor c=db.rawQuery("SELECT count(*) FROM main.sqlite_master WHERE type='table' AND name IN ("+
                "'r27_migration','r27_chart_cache','r27_generation','r30r1_analysis_run','r30r1_chart_cache',"+
                "'r27_live_frozen','r30_behavior_dup','r30_decision_explain','r30_frozen_confirm','r30_model_surface',"+
                "'r27_expert_proposal','r30r1_consume','r30r1_proposal','r30r1_research_measure','r30r1_task_progress',"+
                "'r26_task')",null)){
            if(!c.moveToFirst()||c.getInt(0)!=16)return false;
        }
        try(Cursor c=db.rawQuery("SELECT revision FROM r27_migration WHERE revision=?",
                new String[]{String.valueOf(SchemaR27.REVISION)})){
            if(!c.moveToFirst()||c.moveToNext())return false;
        }
        // Earlier R27 stores can have the base seal but predate the two
        // additive registration columns. Only the original migration may
        // add them. Other malformed projections must still fail closed.
        boolean registration=false,experiment=false;
        try(Cursor c=db.rawQuery("PRAGMA main.table_info(r30_frozen_confirm)",null)){
            while(c.moveToNext()){
                registration|="registration_state".equals(c.getString(1));
                experiment|="registration_experiment_id".equals(c.getString(1));
            }
        }
        if(!registration||!experiment)return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM main.sqlite_master WHERE type='view' "+
                "AND name='r31_atom_score_visible'",null)){
            if(!c.moveToFirst())return false;
        }
        for(String sql:CHARTS)compile(db,sql);
        for(int i=1;i<=16;i++)compile(db,ResearchTableAdaptersR30R1.query(i<10?"T0"+i:"T"+i));
        return true;
    }

    static void install(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException("R35_REPORT_RUNTIME_WRITER");
        if(readable(db))return;
        RuntimeSchemaR26.ensure(db);
        SchemaR27.ensure(db);
        if(!readable(db))throw new IllegalStateException("R35_REPORT_RUNTIME_INCOMPLETE");
    }

    private static boolean defer(){
        return Thread.currentThread().isInterrupted()||DatabaseCoordinator.startupOwnerBusyR24()
                ||CountdownClock.nearLiveOpeningR24();
    }

    static boolean prepare(DatabaseCoordinator owner){
        if(defer())return false;
        try(var turn=owner.startupRetentionTurnR343()){
            if(!turn.acquire()||defer())return false;
            SQLiteDatabase read=owner.readable();
            if(readable(read))return true;
            SchemaDomainCoordinatorR926.prepareResearchFunnelR344(read,owner,ReportRuntimeSourcesR35::defer);
            if(defer())return false;
            owner.runRuntimeBaseMigrationR344(db->{install(db);return 0;});
            return readable(read);
        }catch(DatabaseCoordinator.WriteRejectedR31 denied){
            if(denied.commitOutcome==DatabaseCoordinator.CommitOutcome.ROLLED_BACK
                    &&("TEMP_TIMEOUT".equals(denied.category)||"LOCK_BUSY".equals(denied.category))
                    &&("WAIT".equals(denied.phase)||"BEFORE_SQL".equals(denied.phase)
                       ||"BEGIN".equals(denied.phase)||"ADMISSION".equals(denied.phase)))return false;
            throw denied;
        }
    }
}
