package com.ethk3.novaonepro.strategyv2;
import android.database.sqlite.SQLiteDatabase;
import java.sql.*;
import java.util.*;
import java.lang.reflect.Method;

public final class TypedProjection {
    static void run(ModelEvolutionSU2.State state, CommitteeSU2 committee,
                    MatrixSnapshotSU2.Data matrix, String source, long through, String path) throws Exception {
        Class.forName("org.sqlite.JDBC");
        try(Connection handle=DriverManager.getConnection("jdbc:sqlite:"+path);
            ModelPublicationR31.Plan plan=new ModelPublicationR31.Plan("host-F15","LEGACY",source,1,0,1000)) {
            handle.setAutoCommit(false);
            SQLiteDatabase db=new SQLiteDatabase(handle);
            String campaign="bounded-8";
            for(String ddl:StrategySchemaSU2.DDL) if (ddl.startsWith("CREATE TABLE")) db.execSQL(ddl);
            for(String ddl:RuntimeSchemaR26.DDL)
                if(ddl.startsWith("CREATE TABLE IF NOT EXISTS r26_work_total(")||ddl.startsWith("CREATE TABLE IF NOT EXISTS r26_policy_identity(")
                        ||ddl.startsWith("CREATE TABLE IF NOT EXISTS r26_legacy_campaign(")) db.execSQL(ddl);
            Method schema=ModelPublicationR31.class.getDeclaredMethod("ddl");schema.setAccessible(true);
            for(String ddl:(String[])schema.invoke(null))
                if (ddl.startsWith("CREATE TABLE IF NOT EXISTS r31_model_publication_item(")) db.execSQL(ddl);
            MatrixStoreSU2.ensureMetadata(db);
            db.execSQL("INSERT INTO r26_legacy_campaign(campaign_id,snapshot_hash,snapshot,source_through,source_first,numerical_abi,updated_at) VALUES(?,?,?,?,?,?,?)",
                       new Object[]{campaign,source,new byte[10],through,through-3399,"host-abi",1000});
            db.execSQL("INSERT INTO su2_campaign(campaign_id,through_sequence,dev_start,dev_end,val_start,val_end,generations,population,status,started_at) VALUES(?,?,?,?,?,?,1,?,'RUNNING',?)",
                       new Object[]{campaign,through,1500,2800,2800,3400,state.population.size(),1000});
            ModelStoreSU2.prepareCommitteeR31(plan,committee,"F15",campaign,through,state.committeeJudge);
            ModelStoreSU2.prepareEvolutionR31(plan,campaign,state,null);
            MatrixStoreSU2.prepareR31(plan,committee.key(),through,matrix);
            plan.put("LEGACY_META","1",campaign,0,1L,state.population.size(),state.effectiveGenerations,"host-abi");
            int offset=0;
            for(ModelPublicationR31.Item row:plan.items.values()){
                Object[] args=new Object[21];args[0]=plan.id;args[1]=offset++;args[2]=row.kind;args[3]=row.key;args[4]=row.hash;
                System.arraycopy(row.values,0,args,5,row.values.length);
                db.execSQL("INSERT INTO r31_model_publication_item VALUES("+String.join(",",Collections.nCopies(21,"?"))+")",args);
            }
            LegacyGenerationR26.publishPreparedR31(db,plan);
            handle.commit();
            try(Statement s=handle.createStatement();ResultSet r=s.executeQuery(
                    "SELECT g.genome_key,c.status,x.population,x.evaluated,m.consumed_actions FROM su2_model_genome g "
                    +"JOIN su2_matrix_snapshot m ON m.genome_key=g.genome_key JOIN r26_legacy_campaign c ON c.campaign_id=g.born_campaign "
                    +"JOIN su2_campaign x ON x.campaign_id=c.campaign_id")) {
                if(!r.next()||!committee.key().equals(r.getString(1))||!"DONE".equals(r.getString(2))||r.getInt(3)!=8||r.getInt(4)!=8||r.getInt(5)!=0)throw new AssertionError("F15 persisted campaign");
                System.out.println("F15 typed projection committed population="+r.getInt(3)+" evaluated="+r.getInt(4)+" status="+r.getString(2)+" items="+offset);
            }
        }
    }
}
