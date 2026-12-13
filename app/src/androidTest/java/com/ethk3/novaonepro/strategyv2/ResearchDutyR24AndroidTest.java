package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyIdentityR26.sha256;

/** The initial failure receipt is controlled. Both bound arms run fresh real
 * learners and all their SELECT decisions on the same labelled input. */
@RunWith(AndroidJUnit4.class)
public final class ResearchDutyR24AndroidTest {
    static final String ABI="inspection_r24_dev";
    static final int N=500;
    static void tx(SQLiteDatabase db,Runnable f){
        db.beginTransaction();
        try{f.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static void reject(String why,Runnable work){
        try{work.run();fail(why);}
        catch(RuntimeException error){assertTrue(error.toString(),error.toString().contains(why));}
    }
    static File file()throws IOException{
        Context ctx=ApplicationProvider.getApplicationContext();
        return File.createTempFile("r24-study-",".db",ctx.getCacheDir());
    }
    static String value(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(sql,c.moveToFirst());return c.getString(0);}
    }
    static void schema(SQLiteDatabase db){
        for(String sql:RuntimeSchemaR26.DDL)for(String t:Arrays.asList("foundry","candidate","checkpoint_receipt","evolution"))
            if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_"+t+"("))db.execSQL(sql);
        db.execSQL("ALTER TABLE r26_candidate ADD COLUMN service_cpu_ms INTEGER NOT NULL DEFAULT 0");
        install(db);install(db);
        tx(db,()->HypothesisStoreR31.installWithinMigrationR31(db));
    }
    static FoundryCampaignR26.Snapshot input(long base){
        FoundryCampaignR26.Snapshot s=new FoundryCampaignR26.Snapshot();
        s.ordinal=new long[N];s.issues=new long[N];s.available=new long[N];s.opened=new long[N];
        s.draws=new int[N][10];Random r=new Random(674309+base);
        for(int i=0;i<N;i++){
            s.ordinal[i]=base+i;s.issues[i]=base+i+1000;
            s.opened[i]=5000+100*(base+i);s.available[i]=s.opened[i]+1;
            for(int p=0;p<10;p++){
                int j=r.nextInt(p+1);
                s.draws[i][p]=s.draws[i][j];s.draws[i][j]=p+1;
            }
        }
        s.through=s.ordinal[N-1];
        return s;
    }
    static String frozen(FoundryCampaignR26.Snapshot s)throws IOException{
        return sha256(Base64.getEncoder().encodeToString(s.encode()));
    }
    static class Source {
        final FoundryCampaignR26.Snapshot s=input(100);
        final String snapshot,campaign,checkpoint,policy,state;
        final ModelGenomeSU2 g;
        Source(SQLiteDatabase db)throws IOException{
            snapshot=frozen(s);
            campaign=HashingSU1.fields("R26_CAMPAIGN_V2",snapshot,ABI);
            g=FamilyRegistryR26.genome("F01").bindBirth(snapshot,s.through);
            policy=g.key();state=sha256("controlled owner state");
            checkpoint=sha256("STARCORE_CHECKPOINT_R26_V1|"+policy+"|"+campaign+"||"+N+"|"+state);
            db.execSQL("INSERT INTO r26_foundry VALUES(?,?,?,?,'RUNNING',65000,?,100)",
                    new Object[]{campaign,snapshot,s.through,s.encode(),ABI});
            db.execSQL("INSERT INTO r26_candidate(campaign_id,policy_hash,canonical_text,cursor,state_hash,"
                    +"checkpoint_hash,val_n,val_k,status,operation) VALUES(?,?,?,?,?,?,22,6,'DONE','REGISTERED_SEED')",
                    new Object[]{campaign,policy,g.text(),N,state,checkpoint});
            db.execSQL("INSERT INTO r26_checkpoint_receipt VALUES(?,?,?,'',?,?,'EXPOSED_HISTORY',66000)",
                    new Object[]{checkpoint,policy,campaign,N,state});
        }
        void send(SQLiteDatabase db){capture(db,g,campaign,snapshot,s.through,ABI,N,22,checkpoint);}
    }

    @Test public void duplicateExportRestartActualTrainingAndOutcome()throws Exception{
        File f=file();String id;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                schema(db);
                Source src=new Source(db);
                tx(db,()->{src.send(db);src.send(db);});
                id=value(db,"SELECT id FROM "+SOURCE);
                assertEquals("1",value(db,"SELECT count(*) FROM "+WORK));
                long updated=Long.parseLong(value(db,"SELECT total_changes()"));
                Map<String,Object> r=report(db);
                assertEquals(r,report(db));assertEquals(updated,Long.parseLong(value(db,"SELECT total_changes()")));
                Map<String,Object> item=new LinkedHashMap<>();item.put("group","capabilities");item.put("id","F01");
                for(String export:new String[]{"first","second"}){
                    Map<String,Object> index=ReportRepairCaseIndexR335.capture(Collections.singletonList(item),"revision",
                            export,1,new DiagnosticRouteR24(r));
                    Map<?,?> seen=(Map<?,?>)((List<?>)index.get("cases")).get(0);
                    assertEquals(Boolean.FALSE,seen.get("caseCanEnqueue"));
                    assertEquals(com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26,seen.get("executionCommit"));
                    assertEquals(id,((Map<?,?>)((List<?>)seen.get("developmentReceipts")).get(0)).get("taskId"));
                }
                assertEquals(updated,Long.parseLong(value(db,"SELECT total_changes()")));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                install(db);
                assertEquals(id,value(db,"SELECT id FROM "+WORK));
                FoundryCampaignR26.Snapshot s=input(700);
                String snapshot=frozen(s),campaign=HashingSU1.fields("R26_CAMPAIGN_V2",snapshot,ABI);
                Study study=select(db,snapshot,s,ABI,Collections.emptyList());
                assertNotNull(study);
                assertEquals(id,study.source.id);
                assertEquals("PARAMETER_VARIANT",study.proposals.get(1).category);
                List<Long> ordinals=new ArrayList<>();
                for(int i=N*3/5;i<N;i++)ordinals.add(s.ordinal[i]);
                Object[] root={campaign,snapshot,s.through,"","RUNNING",130000L,ABI,s.ordinal[0],s.encode().length,N,
                        sha256(JsonR27.write(ordinals)),s.ordinal[300],s.opened[300]};
                verifyCutoff(root,FoundryCampaignR26.Snapshot.decode(s.encode()));
                try(ModelPublicationR31.Plan p=new ModelPublicationR31.Plan("FOUNDRY_BIRTH:"+campaign,
                        "FOUNDRY_BIRTH",snapshot,1,-1,130000L)){
                    study.attach(p);
                    Object[] row=p.item("RESEARCH_DUTY",id).values;
                    reject("ATTEMPT",()->tx(db,()->publish(db,p,root,row)));
                    reject("PUBLICATION_CHANGED",()->tx(db,()->publish(db,p,root,new Object[]{id,row[1],"{}"})));
                    for(StructuralProposalR26.Proposal arm:study.proposals){
                        db.execSQL("INSERT INTO r26_candidate(campaign_id,policy_hash,canonical_text,parent,operation)"
                                +" VALUES(?,?,?,?,?)",new Object[]{campaign,arm.genome.key(),arm.genome.text(),arm.parent,arm.operation});
                        db.execSQL("INSERT INTO r26_evolution(attempt_id,campaign_id,policy_hash,parent,operation,"
                                +"category,structure_hash) VALUES(?,?,?,?,?,?,?)",new Object[]{arm.genome.key(),campaign,
                                arm.genome.key(),arm.parent,arm.operation,arm.category,StructuralProposalR26.structure(arm.genome)});
                    }
                    tx(db,()->publish(db,p,root,row));
                    reject("STALE_RECEIPT",()->tx(db,()->publish(db,p,root,row)));
                }
                assertEquals("1",value(db,"SELECT count(*) FROM r31_hypothesis_binding"));
                assertEquals("BOUND",value(db,"SELECT status FROM "+WORK));
                assertNull(select(db,snapshot,s,ABI,Collections.emptyList()));
                for(StructuralProposalR26.Proposal arm:study.proposals)runArm(db,campaign,snapshot,s,arm.genome);
                assertEquals("400",value(db,"SELECT count(*) FROM r31_hypothesis_select"));
                String result=HypothesisStoreR31.prepareOutcomesR31(db,campaign);
                tx(db,()->HypothesisStoreR31.publishOutcomesWithinR31(db,campaign,result,130100L));
                assertEquals("PAIRED_SELECT_COMPLETE:200:SELECT",value(db,
                        "SELECT state||':'||paired_rows||':'||role FROM r31_hypothesis_outcome"));
                List<?> recent=(List<?>)report(db).get("recent");
                assertTrue(Arrays.asList("SELECT_SUPPORTS_NEW_CONFIRMATION_ONLY","DEVELOPMENT_PREDICTION_REFUTED")
                        .contains(((Map<?,?>)recent.get(0)).get("outcome")));
                assertEquals("0",value(db,"SELECT sum(prospective_qualified+verified_improvement) FROM r26_evolution"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    static void runArm(SQLiteDatabase db,String campaign,String snapshot,FoundryCampaignR26.Snapshot s,
                       ModelGenomeSU2 g)throws IOException{
        ModelLiveSU2.Hub hub=new ModelLiveSU2.Hub();
        ModelLiveSU2 live=new ModelLiveSU2(g,hub,ModelLiveLoopSU2.START_META,ModelLiveLoopSU2.WINDOW,
                ModelLiveLoopSU2.REFIT,false);
        List<HypothesisStoreR31.Sample> block=new ArrayList<>();
        assertTrue(HypothesisStoreR31.tracksPolicyR31(db,campaign,g.key()));
        long started=android.os.SystemClock.currentThreadTimeMillis();
        for(int i=0;i<s.draws.length;i++){
            ModelLiveSU2.Decision d=live.decide();
            boolean hit=live.settle(s.draws[i]);hub.update(s.draws[i]);
            if(i>=N*3/5)block.add(new HypothesisStoreR31.Sample(i,s.ordinal[i],d,hit));
            if(block.size()==16||i==N-1){
                tx(db,()->HypothesisStoreR31.recordSelectWithinR31(db,campaign,g.key(),snapshot,block));
                block.clear();
            }
        }
        long elapsed=android.os.SystemClock.currentThreadTimeMillis()-started;
        byte[] bytes=FoundryCampaignR26.encode(hub,live);
        String state=sha256(Base64.getEncoder().encodeToString(bytes));
        String checkpoint=sha256("STARCORE_CHECKPOINT_R26_V1|"+g.key()+"|"+campaign+"||"+N+"|"+state);
        db.execSQL("UPDATE r26_candidate SET state=?,state_hash=?,checkpoint_hash=?,status='DONE',cursor=?,"
                +"service_cpu_ms=? WHERE policy_hash=?",new Object[]{bytes,state,checkpoint,N,Math.max(1,elapsed),g.key()});
    }

    @Test public void missingSourceOverlapLateStaleVersionSubstitutionAndConflict()throws Exception {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            Source src=new Source(db);
            db.execSQL("UPDATE r26_checkpoint_receipt SET scope='FUTURE'");
            reject("SOURCE_RECEIPT",()->tx(db,()->src.send(db)));
            db.execSQL("UPDATE r26_checkpoint_receipt SET scope='EXPOSED_HISTORY'");
            tx(db,()->src.send(db));
            assertNull(select(db,src.snapshot,input(100),ABI,Collections.emptyList()));
            assertNull(select(db,src.snapshot,input(310),ABI,Collections.emptyList()));
            assertNull(select(db,src.snapshot,input(7000),ABI,Collections.emptyList()));
            assertNull(select(db,src.snapshot,input(700),"different",Collections.emptyList()));
            reject("IMMUTABLE",()->db.execSQL("UPDATE "+SOURCE+" SET version='wrong'"));
            db.execSQL("UPDATE r26_candidate SET val_k=4");
            tx(db,()->{src.send(db);src.send(db);});
            assertEquals("CONFLICT",value(db,"SELECT status FROM "+WORK));
            assertEquals("6",value(db,"SELECT hits FROM "+SOURCE));
            assertEquals("1",value(db,"SELECT count(*) FROM "+CONFLICT));
            assertNull(select(db,src.snapshot,input(700),ABI,Collections.emptyList()));
            assertEquals("0",value(db,"SELECT count(*) FROM r31_hypothesis_registry"));
        }
    }
}
