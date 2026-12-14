package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ChampionPairR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.Collections;
import org.junit.Test;

/** Controlled confirmation packets exercise the real queue, writer, publication and paid calendar.
 * These tests do not assert natural quality of either program. */
public final class RegistrationQueueR24AndroidTest {
    private static final String TABLE="r30_frozen_confirm";
    private static final String ABI=sha256("fixture ABI");
    private static final String ISSUE="202612131025";

    private static void create(SQLiteDatabase db) {
        for(String ddl:FrozenConfirmationStoreR30.DDL)db.execSQL(ddl);
        for(String ddl:SchemaR27.DDL)if(ddl.startsWith("CREATE TABLE IF NOT EXISTS r27_policy(")
                ||ddl.startsWith("CREATE TABLE IF NOT EXISTS r27_eprocess(")
                ||ddl.startsWith("CREATE TABLE IF NOT EXISTS r27_live_shadow("))db.execSQL(ddl);
        for(String ddl:QualificationInboxR29.DDL)if(ddl.contains("CREATE TABLE IF NOT EXISTS r29_qual_calendar("))db.execSQL(ddl);
        for(String ddl:AtomNetPublicationR31.DDL)if(ddl.contains("CREATE TABLE IF NOT EXISTS r31_atomnet_publication("))db.execSQL(ddl);
        db.execSQL(FutureModelRegistrationR34.DEFINITION);
        db.execSQL(FutureModelRegistrationR34.GUARD);
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,dirty INTEGER)");
        db.execSQL("INSERT INTO draws VALUES(?,?,0)",new Object[]{ISSUE,System.currentTimeMillis()-100});
    }

    private static FrozenConfirmationR30.Task pending(SQLiteDatabase db,boolean model,int window,int order) {
        return pending(db,model,window,order,"queue input");
    }
    static FrozenConfirmationR30.Task pending(SQLiteDatabase db,boolean model,int window,int order,String data) {
        return packetAt(db,model,window,order,data,BASE+order,4);
    }
    static FrozenConfirmationR30.Task packetAt(SQLiteDatabase db,boolean model,int window,int order,String data,
                                               long frozenAt,long holdout){
        PolicyAstR27.Node term=model?PolicyAstR27.leaf("model_surface",1):PolicyAstR27.leaf("freq",1,window);
        PolicySpecR27 spec=new PolicySpecR27(PolicyAstR27.op("zscore",term),1,PolicySpecR27.Rule.ALWAYS,
                0,1,1,false,0,0,new PolicySpecR27.Meta("I01","GENERATE",Collections.emptyList(),0,17,"queue"));
        FrozenConfirmationR30.Task t=FrozenConfirmationR30.Task.parse(JsonR27.write(map(
                "dataset",sha256(data),"sourceCommit",BuildConfig.SOURCE_COMMIT_R26,
                "generation",order,"block",holdout,"from",0,"to",720,"frozenAt",frozenAt,
                "champion",map("spec",spec.fullJson(),"tau",1.0,"kind","MAIN","seed",0L),
                "selectionProcessR31",map("owner","fixture"),"researchSemanticHash",FrozenConfirmationR30.currentSemantics())));
        assertEquals(model,t.champion.spec().ast.modelPositions!=0);
        db.execSQL("INSERT INTO "+TABLE+"(task_key,policy_hash,dataset_hash,block_id,generation,packet_json,state,"
                        +"result_json,verified,created_at,completed_at) VALUES(?,?,?,?,?,?,'DONE',?,1,?,?)",
                new Object[]{t.key,spec.policyHash(),t.datasetHash,t.block,t.generation,t.json(),
                        JsonR27.write(map("status","COMPLETED","verified",true,"taskKey",t.key,
                                "datasetHash",t.datasetHash,"frozenAt",frozenAt,"holdoutBlock",holdout,
                                "confirmationOutsideEvolution",true)),frozenAt,frozenAt+1});
        return t;
    }

    static ModelSurfaceProviderR30.FrozenModelRef publish(SQLiteDatabase db,int seed) throws Exception {
        AtomNetR27 net=new AtomNetR27(12,seed);
        byte[] weights=net.encode();
        ModelSurfaceProviderR30.FrozenModelRef ref=new ModelSurfaceProviderR30.FrozenModelRef(weights,100,900);
        db.execSQL("INSERT INTO r31_atomnet_publication VALUES(?,?,?,?,?,?,?,?,?,?,900,100,0,0,0,0,?,NULL,NULL,'PUBLISHED',900,1000)",
                new Object[]{sha256("publication"+seed),AtomNetPublicationR31.VERSION,AtomNetSessionR30.OWNER,
                        sha256("training"),sha256("previous"),sha256("state"),new byte[]{1},ref.modelHash,
                        ref.weightsHash,weights,sha256("samples")});
        return ref;
    }

    private static void migrate(SQLiteDatabase db) {
        tx(db,()->ConfirmationQueueR24.ensure(db));
        String actual=scalar(db,"SELECT sql FROM sqlite_master WHERE name='"+TABLE+"'");
        assertEquals(64,RetentionDefinitionsR34.approved(TABLE,actual).length());
        assertThrows(IllegalStateException.class,()->RetentionDefinitionsR34.approved(TABLE,actual+" stale"));
    }

    private static void run(SQLiteDatabase db,int cap,ModelSurfaceProviderR30.FrozenModelRef ref)throws Exception {
        RuntimeR27.serveRegistrationR24(db,cap,ref,unused->ABI,(op,b)->execute(db,op,b));
    }

    @Test public void missingModelYieldsWithoutPayingAnExperimentTwice() throws Exception {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);
            FrozenConfirmationR30.Task first=pending(db,true,0,1),second=pending(db,false,32,2);
            migrate(db);migrate(db);
            run(db,2,null);
            String waited=" WHERE task_key='"+first.key+"'";
            assertEquals("AWAIT_MODEL",scalar(db,"SELECT dependency_kind FROM "+TABLE+waited));
            assertEquals(second.champion.policyHash,scalar(db,"SELECT policy_hash FROM r27_live_shadow"));
            assertEquals("1",scalar(db,"SELECT global_index FROM r27_eprocess"));
            String time=scalar(db,"SELECT first_wait_at FROM "+TABLE+waited);
            assertTrue(Long.parseLong(time)>0);
            String after=scalar(db,"SELECT registration_after FROM "+TABLE+waited);
            assertNull(ConfirmationQueueR24.next(db,Long.parseLong(after)-1,""));
            assertEquals(first.key,ConfirmationQueueR24.next(db,Long.parseLong(after),"").key);
            ModelSurfaceProviderR30.FrozenModelRef ref=publish(db,41);
            run(db,1,ref);
            assertEquals(0,count(db,FutureModelRegistrationR34.TABLE));
            assertEquals(1,count(db,"r29_qual_calendar"));
            run(db,2,ref);run(db,2,ref);
            execute(db,"CONFIRMED_FUTURE_REGISTRATION",FrozenConfirmationStoreR30.register(first,ABI,2,ref));
            assertEquals(time,scalar(db,"SELECT first_wait_at FROM "+TABLE+waited));
            assertEquals(2,count(db,TABLE+" WHERE registered_at>0 AND registration_state='REGISTERED'"));
            assertEquals(2,count(db,"r29_qual_calendar"));
            assertEquals(2,count(db,"r27_live_shadow"));
            assertEquals(2,count(db,"r27_eprocess WHERE acts=0 AND hits=0 AND n=0"));
            assertEquals("2",scalar(db,"SELECT max(global_index) FROM r27_eprocess"));
            assertEquals(ref.modelHash,scalar(db,"SELECT model_hash FROM "+FutureModelRegistrationR34.TABLE));
        }
    }

    @Test public void changedWeightsAndReplacedOriginalNeverBind() throws Exception {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);migrate(db);
            FrozenConfirmationR30.Task first=pending(db,true,0,1);
            ModelSurfaceProviderR30.FrozenModelRef pinned=publish(db,11),other=publish(db,12);
            execute(db,"CONFIRM_DEPENDENCY_WAIT",ConfirmationQueueR24.defer(first,ConfirmationQueueR24.dependency(pinned),1));
            run(db,2,other);
            assertEquals(0,count(db,"r27_eprocess"));
            assertEquals(0,count(db,"r29_qual_calendar"));
            assertEquals(ConfirmationQueueR24.dependency(pinned),scalar(db,"SELECT dependency_version FROM "+TABLE));
            db.execSQL("UPDATE "+TABLE+" SET registration_after=0,packet_json='{}'");
            pending(db,false,64,2);
            run(db,2,pinned);
            assertEquals(1,count(db,TABLE+" WHERE registration_state='BLOCKED_PACKET_CHANGED'"));
            assertEquals(1,count(db,"r27_eprocess"));
            assertEquals(0,count(db,FutureModelRegistrationR34.TABLE));
        }
    }
    @Test public void retiredExperimentCannotBePurchasedAgainAndNextHeadIsServed()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);migrate(db);
            var first=pending(db,false,32,1,"dataset-a");run(db,3,null);
            db.execSQL("UPDATE r27_live_shadow SET status='RETIRED_TO_ARCHIVE',reason='rule retirement'");
            db.execSQL("UPDATE r27_eprocess SET state='NOT_BETTER'");
            var duplicate=pending(db,false,32,2,"dataset-b");
            var next=pending(db,false,64,3,"dataset-c");
            assertEquals(first.champion.policyHash,duplicate.champion.policyHash);
            assertNotEquals(first.key,duplicate.key);
            run(db,3,null);
            assertEquals("BLOCKED_RETIRED_EXPERIMENT",scalar(db,"SELECT registration_state FROM "+TABLE+" WHERE task_key='"+duplicate.key+"'"));
            assertEquals(1,count(db,TABLE+" WHERE task_key='"+next.key+"' AND registered_at>0"));
            assertEquals(2,count(db,"r27_eprocess"));
            assertEquals(1,count(db,"r27_live_shadow WHERE status IN ('ACTIVE','ACTIVE_REPAIR1')"));
            assertEquals(next.champion.policyHash,LiveShadowsR27.shadows(db,LiveShadowsR27.LIVE_STATES).get(0).id);
            execute(db,"CONFIRMED_FUTURE_REGISTRATION",FrozenConfirmationStoreR30.register(first,ABI,3));
            assertEquals(2,count(db,"r27_eprocess"));
            assertEquals(1,count(db,"r27_live_shadow WHERE status='RETIRED_TO_ARCHIVE'"));
        }
    }
    @Test public void laterPacketCannotInheritActiveEvidenceAndSealedSegmentRequiresNewIdentity()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);migrate(db);
            var old=pending(db,false,32,1,"one");run(db,4,null);
            String key=old.champion.policyHash;
            String original=RegistrationProofR24.reopen(db,old,ABI);
            assertNotNull(original);
            var later=pending(db,false,32,2,"two");run(db,4,null);
            assertEquals("COVERED_BY_ACTIVE_EXPERIMENT",scalar(db,"SELECT registration_state FROM "+TABLE+" WHERE task_key='"+later.key+"'"));
            assertEquals(1,count(db,"r27_eprocess"));
            assertNull(RegistrationProofR24.reopen(db,later,ABI));
            for(String sql:SchemaR27.DDL)db.execSQL(sql);
            long sealed=System.currentTimeMillis()+1;
            db.execSQL("UPDATE r27_live_shadow SET status=?,updated_at=?",new Object[]{QualificationGapRepairR30R1.SEALED,sealed});
            var stale=pending(db,false,32,3,"three");run(db,4,null);
            assertEquals("BLOCKED_BEFORE_SEALED_SEGMENT",scalar(db,"SELECT registration_state FROM "+TABLE+" WHERE task_key='"+stale.key+"'"));
            // A status string alone no longer proves exhaustion of the R30 archive.
            Thread.sleep(6);
            var fake=packetAt(db,false,32,4,"only-status",sealed+1,5);run(db,4,null);
            assertEquals("BLOCKED_SEAL_OR_HOLDOUT_UNPROVEN",scalar(db,"SELECT registration_state FROM "+TABLE+" WHERE task_key='"+fake.key+"'"));
            assertEquals(1,count(db,"r27_eprocess"));
            long missing=QualificationInboxR29.calendarStart(db,key);
            db.execSQL("INSERT INTO r29_qual_cursor VALUES(?,?,?,0,0,?)",new Object[]{key,missing,QualificationGapRepairR30R1.SEALED,sealed});
            db.execSQL("INSERT INTO r27_chart_cache VALUES(?,?,?,?)",new Object[]{QualificationGapRepairR30R1.PANEL,
                    key+"|"+missing,JsonR27.write(map("version","R30_REPAIR_GAP_1","experiment",key,"missingOrdinal",missing,
                    "originalGlobalIndex",1,"originalPrefixLast",-1,"originalPrefixPeriods",0,"dispositionAt",sealed,
                    "archiveCursor",0,"archiveUpper",0,"archiveSchemaHash",sha256("archive columns"),
                    "originalConflict",false,"status","SEALED_NO_AVAILABLE_IMMUTABLE_ORIGINAL")),sealed});
            db.execSQL("UPDATE draws SET issue=?",new Object[]{com.ethk3.novaonepro.TargetIssueResolver.fromSequenceOrdinalSU1(missing)});
            var current=packetAt(db,false,32,5,"four",sealed+1,5);run(db,4,null);
            assertEquals(2,count(db,"r27_eprocess"));
            String id=scalar(db,"SELECT registration_experiment_id FROM "+TABLE+" WHERE task_key='"+current.key+"'");
            assertNotEquals(key,id);
            assertEquals(StatsR27.sha256("R30_REPAIR_NEW_FUTURE_SEGMENT|"+key+"|"+current.key),id);
            assertNotNull(RegistrationProofR24.reopen(db,current,ABI));
            assertEquals(original,RegistrationProofR24.reopen(db,old,ABI));
            assertEquals(2,count(db,"r29_qual_calendar"));
        }
    }
    @Test public void restartAndChangedCalendarIndexTemperatureOrAbiCannotProduceAnotherReceipt()throws Exception{
        java.io.File file=java.io.File.createTempFile("reg-original-","test.db");
        try{
            FrozenConfirmationR30.Task task;String digest;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                create(db);migrate(db);task=pending(db,false,32,1);run(db,2,null);
                digest=RegistrationProofR24.reopen(db,task,ABI);assertNotNull(digest);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals(digest,RegistrationProofR24.reopen(db,task,ABI));
                assertNull(RegistrationProofR24.reopen(db,task,"changed"));
                for(String sql:new String[]{"UPDATE r29_qual_calendar SET first_ordinal=first_ordinal+1",
                        "UPDATE r27_eprocess SET global_index=global_index+4",
                        "UPDATE r27_live_shadow SET semantic_abi='changed'",
                        "UPDATE r27_live_shadow SET temperature=temperature+0.001",
                        "UPDATE r30_frozen_confirm SET result_json='{}'",
                        "UPDATE r30_frozen_confirm SET registration_experiment_id='other'"}){
                    db.beginTransaction();
                    try{
                        db.execSQL(sql);
                        assertNull(sql,RegistrationProofR24.reopen(db,task,ABI));
                        assertEquals(Integer.valueOf(-1),FrozenConfirmationStoreR30.register(task,ABI,2).before.call(db));
                    }finally{db.endTransaction();}
                }
                execute(db,"CONFIRMED_FUTURE_REGISTRATION",FrozenConfirmationStoreR30.register(task,ABI,2));
                assertEquals(1,count(db,RegistrationProofR24.TABLE));
                assertEquals(digest,RegistrationProofR24.reopen(db,task,ABI));
            }
        }finally{file.delete();}
    }
    @Test public void replacementOfOriginalModelPublicationIsNotAReplay()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            create(db);migrate(db);var model=publish(db,18);
            var task=pending(db,true,0,1);run(db,1,model);assertNotNull(RegistrationProofR24.reopen(db,task,ABI));
            var other=publish(db,22);
            db.execSQL("UPDATE r31_atomnet_publication SET model_hash=?,weights_hash=? WHERE model_hash=?",
                    new Object[]{other.modelHash,other.weightsHash,model.modelHash});
            assertNull(RegistrationProofR24.reopen(db,task,ABI));
            assertEquals(Integer.valueOf(-1),FrozenConfirmationStoreR30.register(task,ABI,1,other).before.call(db));
            assertEquals(1,count(db,"r27_eprocess"));assertEquals(1,count(db,RegistrationProofR24.TABLE));
        }
    }
}
