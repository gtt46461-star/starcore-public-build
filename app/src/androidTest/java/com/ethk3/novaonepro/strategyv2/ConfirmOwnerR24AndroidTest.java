package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ConfirmOwnerR24AndroidTest {
    private static final String DATA=StatsR27.sha256("confirmed"),TASK=StatsR27.sha256("trial");

    private static void create(SQLiteDatabase db){
        for(String sql:FrozenConfirmationStoreR30.DDL)db.execSQL(sql);
        db.execSQL("CREATE TABLE r27_live_shadow(status TEXT,policy_hash TEXT)");
        db.execSQL("CREATE TABLE r31_evolution_op(publication_id,kind,op_seq,a0,a1,a2,a3,a4,a5,a6)");
        ControlRegistryR24.ensure(db);
    }
    private static ResearchWriteQueueR27.Batch seal(int generation){
        return new ResearchWriteQueueR27.Batch()
                .add(FrozenConfirmationStoreR30.NEW_DATASET_R24,DATA,new byte[]{1,2},DATA,generation)
                .add(FrozenConfirmationStoreR30.NEW_TASK_R24,TASK,"winner",DATA,2,generation,"packet"+generation,generation);
    }
    private static void publish(SQLiteDatabase db,int generation){
        ResearchWriteQueueR27.Batch b=seal(generation);
        EvolutionPublicationSqlR31.Plan p=new EvolutionPublicationSqlR31.Plan(db,b.ops);
        for(int i=0;i<b.ops.size();i++){
            Object[] args=new Object[10];
            args[0]="owner"+generation;args[1]=p.kinds.get(i);args[2]=i;
            Object[] v=b.ops.get(i).args;
            System.arraycopy(v,0,args,3,v.length);
            db.execSQL("INSERT INTO r31_evolution_op VALUES(?,?,?,?,?,?,?,?,?,?)",args);
        }
        p.requireCurrentTriggers(db);
        for(int kind:p.ordered)db.execSQL(p.shapes.get(kind).compile("owner"+generation,kind));
    }
    private static void run(SQLiteDatabase db,ResearchWriteQueueR27.Batch batch)throws Exception{
        if(batch.before!=null)assertEquals(0,(int)batch.before.call(db));
        for(ResearchWriteQueueR27.Op op:batch.ops)db.execSQL(op.sql,op.args);
    }
    private static void unsupported(Runnable action){
        try{action.run();fail("unrecognized trigger or owner");}
        catch(IllegalStateException expected){assertTrue(expected.toString(),expected.getMessage().contains("R31_EVOLUTION_OWNER_PLAN_REQUIRED"));}
    }
    @Test public void firstSealWinsWithoutDisputingItsControl()throws Exception{
        for(boolean compiled:new boolean[]{true,false})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);
            if(compiled)publish(db,1);else run(db,seal(1));
            db.execSQL("INSERT INTO "+ControlRegistryR24.ORIGIN+" VALUES(?,?,?,?,?,?,?,?)",
                    new Object[]{TASK,DATA,"alt",2,"p","r","proof",1});
            publish(db,2);
            run(db,seal(3));
            assertEquals(0,ControlRegistryR24.revision(db));
            try(Cursor c=db.rawQuery("SELECT d.recorded_at,f.packet_json,f.created_at,d.payload FROM r30_confirm_dataset d "+
                    "JOIN r30_frozen_confirm f ON d.dataset_hash=f.dataset_hash",null)){
                assertTrue(c.moveToFirst());assertEquals(1,c.getLong(0));assertEquals("packet1",c.getString(1));
                assertEquals(1,c.getLong(2));assertArrayEquals(new byte[]{1,2},c.getBlob(3));assertFalse(c.moveToNext());
            }
            db.execSQL("UPDATE r30_frozen_confirm SET packet_json='changed'");
            assertEquals(1,ControlRegistryR24.revision(db));
            try(Cursor c=db.rawQuery("SELECT id FROM "+ControlRegistryR24.BAD,null)){
                assertTrue(c.moveToFirst());assertEquals(TASK,c.getString(0));
            }
        }
    }
    @Test public void triggerBodyAndSingleKeyAreBothRequired(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);
            ResearchWriteQueueR27.Batch ordinary=new ResearchWriteQueueR27.Batch()
                    .add(FrozenConfirmationStoreR30.DATASET_R24,DATA,new byte[]{1},DATA,2);
            unsupported(()->new EvolutionPublicationSqlR31.Plan(db,ordinary.ops));
            ResearchWriteQueueR27.Batch two=seal(2);
            two.ops.addAll(seal(3).ops);
            unsupported(()->new EvolutionPublicationSqlR31.Plan(db,two.ops));
            EvolutionPublicationSqlR31.Plan p=new EvolutionPublicationSqlR31.Plan(db,seal(2).ops);
            db.execSQL("CREATE TRIGGER unknown_write BEFORE INSERT ON r30_confirm_dataset "+
                    "BEGIN SELECT RAISE(IGNORE); END");
            unsupported(()->p.requireCurrentTriggers(db));
            db.execSQL("DROP TRIGGER unknown_write");
            String name="r29_watch_r30_confirm_dataset_INSERT";
            db.execSQL("DROP TRIGGER "+name);
            unsupported(()->p.requireCurrentTriggers(db));
            db.execSQL("CREATE TRIGGER "+name+" BEFORE INSERT ON r30_confirm_dataset BEGIN UPDATE "+
                    "r29_origin_fence_r24 SET revision=0; END");
            unsupported(()->new EvolutionPublicationSqlR31.Plan(db,seal(2).ops));
            unsupported(()->p.requireCurrentTriggers(db));
        }
    }
    @Test public void componentCursorUsesExactPredecessor()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
            db.execSQL("CREATE TABLE r30r1_analysis_run(run_id TEXT PRIMARY KEY,status TEXT,summary_json TEXT)");
            StudyInputR24 first=new StudyInputR24(DATA,7,0,"[]");
            ResearchWriteQueueR27.Batch a=new ResearchWriteQueueR27.Batch();
            first.stage(a,null,1);
            run(db,a);
            StudyInputR24 second=new StudyInputR24(DATA,7,0,"[2]");
            ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
            second.stage(b,"[]",2);
            run(db,b);
            assertEquals("[2]",second.current(db));
            try{run(db,a);fail("stale plan overwrote a parent");}catch(ResearchStoreR30R1.StaleResearch expected){}
            String panel=ResearchStudyTaskR30R1.PANEL;
            db.execSQL("INSERT INTO r27_chart_cache VALUES(?,?,?,?)",new Object[]{panel,TASK,"cached",3});
            String prior=StudyInputR24.saved(db,TASK);
            assertEquals("cached",prior);
            ResearchWriteQueueR27.Batch pending=new ResearchWriteQueueR27.Batch();
            second.guard(pending,TASK,prior);
            run(db,pending);
            db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?)",new Object[]{TASK,"REPLAY_STUDY_PREPARED","advanced"});
            try{run(db,pending);fail("stale checkpoint");}catch(ResearchStoreR30R1.StaleResearch expected){}
            assertEquals("advanced",StudyInputR24.saved(db,TASK));
            assertEquals("[2]",second.current(db));
        }
    }
}
