package com.ethk3.novaonepro.r952;

import android.app.Application;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.nio.file.*;
import java.util.*;
import static com.ethk3.novaonepro.r952.SearchR24Host.*;
import static org.junit.Assert.*;

/** Real production owner on a fresh SDK-34 native SQLite database. All draws
 * are generated for this test. No queue, grant, timing or score is overridden. */
final class LearnerR35Host {
    private static final String TASK=ResearchTaskQueueR967.TABLE;
    private static final String CP="research_task_checkpoint_v2";
    private static void data(DbStore store){
        SQLiteDatabase db=store.readable();
        assertEquals(0,count(db,"draws"));
        for(int i=0;i<3600&&!AtomCatalogImportCP12.completeCP12(db);i++){
            serviceWriter(store);
            AtomCatalogImportCP12.drainOneCP12(store,System.nanoTime()+850000000L);
        }
        assertTrue(AtomCatalogImportCP12.completeCP12(db));
        // Materialize the immutable catalog before the first draw. Otherwise
        // unrelated historical registrations can occupy all sixteen owner slots.
        for(int i=0;i<400&&!haveSeed(db);i++){
            serviceWriter(store);
            ModernSeedFactoryCP12.maintain(store,System.nanoTime()+850000000L);
        }
        assertTrue(haveSeed(db));
        List<Models.Draw> history=new ArrayList<>();
        long ordinal=TargetIssueResolver.sequenceOrdinalSU1("202610040001");
        Random rnd=new Random(35061);
        for(int i=0;i<1672;i++){
            Models.Draw d=R343TrainingNativeTest.draw(TargetIssueResolver.fromSequenceOrdinalSU1(ordinal+i),i);
            d.openTime=StageClock.due(d.issue);
            d.fetchTime=d.openTime+100L;
            for(int j=9;j>0;j--){
                int k=rnd.nextInt(j+1),a=d.numbers[j];
                d.numbers[j]=d.numbers[k];d.numbers[k]=a;
            }
            history.add(d);
        }
        assertEquals(1672,R344B05CheckpointNativeTest.saveHistory(store,history));
        for(int i=0;i<8;i++){
            R344B05CheckpointNativeTest.drainWriter(store);
            SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store,500);
        }
        assertEquals(0,count(db,DbHelper.TABLE_R36_SETTLEMENT_TASK+" WHERE status<>'NO_PREDRAW_CANONICAL_TERMINAL'"));
        System.out.println("R35_OWNER rows="+count(db,"draws")+" atoms="+count(db,"research_atom_spec_v2"));
    }
    private static void register(DbStore store)throws Exception{
        SQLiteDatabase db=store.readable();
        // Same family selection as the original R343 isolated owner test. All
        // lens, history, tape, resource and commit checks remain in maintain().
        for(var family:new CandidateAstR952.Family[]{CandidateAstR952.Family.LINEAR,CandidateAstR952.Family.NEURAL}){
            boolean registered=false;
            for(int i=0;i<24&&!registered;i++){
                R344B05CheckpointNativeTest.drainWriter(store);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R344_TEST_LINEAR_SLOT",w->{
                    w.execSQL("UPDATE "+ModernFamilyFactoryCP12.WHEEL+" SET next_family=? WHERE singleton=1",
                            new Object[]{family.ordinal()});return true;
                });
                String result=ModernFamilyFactoryCP12.maintain(store,System.nanoTime()+12000000000L);
                System.out.println("R35_REGISTER "+family+" "+result);
                registered=count(db,ModernFamilyFactoryCP12.CREATION+" WHERE state='REGISTERED' AND family='"+family+"'")>0;
                if(!registered&&result.startsWith("HELD:"))Thread.sleep(5100);
            }
            assertTrue(family.name(),registered);
        }
        assertEquals(0,count(db,ResearchEvaluationRunR967.EVAL));
    }
    private static boolean haveSeed(SQLiteDatabase db){
        return ModernSeedFactoryCP12.verifiedMaterializedCountR343(db)>0
                &&count(db,"research_molecule_seed_v2 WHERE state='VALIDATED' AND position=1")>0;
    }
    private static String status(SQLiteDatabase db){
        return read(db,"SELECT group_concat(kind||'|'||status||'|'||generation||'|'||substr(cursor,1,24)||'|'||last_error)"
                +" FROM "+TASK+" WHERE kind IN('TRAIN_CANDIDATE','FREEZE_CANDIDATE') AND candidate_id LIKE 'CP12-FAMILY-%'");
    }
    private static String scan(SQLiteDatabase db){
        return read(db,"SELECT group_concat(consumed||'/'||row_count||'@'||byte_offset) FROM "+TrainingScanR24.TABLE);
    }
    private static boolean done(SQLiteDatabase db){
        return count(db,TrainingEvidenceR24.FIT+" WHERE kind IN ('SOFTMAX_LINEAR','MLP_D32_16_10')")>=2
                &&count(db,TrainingEvidenceR24.USE)>=2&&count(db,TrainingPagesR24.PAGE+" WHERE "+TrainingPagesR24.OPEN)==0;
    }
    static void run(Application app)throws Exception{
        DbStore store=R343TrainingNativeTest.open(app);
        Path database=Path.of(store.readable().getPath());
        try{
            data(store);register(store);
            store.close();store=R343TrainingNativeTest.open(app);
            Set<String> seen=new LinkedHashSet<>();
            String last="";
            for(int i=0;i<1800&&!done(store.readable());i++){
                serviceWriter(store);
                ResearchWorkBudgetR927.Scope scope=ResearchWorkBudgetR927.enter(850);
                try{ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,System.nanoTime()+850000000L);}
                catch(ResearchWorkBudgetR927.Yield interruption){}
                catch(DatabaseCoordinator.WriteRejectedR31 e){if(!ModernSeedFactoryCP12.retryableTurnR24(e))throw e;}
                finally{ResearchWorkBudgetR927.leave(scope);}
                SQLiteDatabase db=store.readable();
                String current=status(db);
                if(!Objects.equals(current,last)||i%32==0)System.out.println("R35_TURN "+i+" "+scan(db)+" "+current);
                assertNotNull(current);assertFalse(current,current.contains("FAILED_TERMINAL")||current.contains("QUARANTINE"));
                last=current;
                for(String boundary:new String[]{TrainingScanR24.TABLE+" WHERE consumed<row_count",
                        "research_training_feature_row_cp11",CP,TrainingEvidenceR24.FIT,TrainingEvidenceR24.USE}){
                    if(seen.contains(boundary)||count(db,boundary)==0)continue;
                    seen.add(boundary);
                    String old=scan(db);store.close();store=R343TrainingNativeTest.open(app);
                    db=store.readable();
                    assertEquals(old,scan(db));assertEquals(last,status(db));
                    System.out.println("R35_REOPEN "+boundary+" scan="+old+" task="+last);
                }
                Thread.sleep(260);
            }
            SQLiteDatabase db=store.readable();
            System.out.println("R35_FINAL "+status(db)+" reopens="+seen);
            assertTrue(done(db));
            try(Cursor c=db.rawQuery("SELECT f.kind,f.train_n,f.validation_n,f.optimizer_steps,f.selected_steps,"
                    +"f.weights_changed,f.hits,a.model_payload,f.model,u.frozen,u.applied_issue,"
                    +"v.optimizer,v.steps FROM "+TrainingEvidenceR24.FIT+" f JOIN r952_artifact a ON a.artifact_hash=f.artifact"
                    +" JOIN "+TrainingEvidenceR24.USE+" u ON u.artifact=f.artifact AND u.model=f.model"
                    +" JOIN "+OnlineStreamR24.BASE+" b ON b.artifact=f.artifact JOIN "+OnlineStreamR24.VERSION
                    +" v ON v.version=b.stream WHERE f.kind IN ('SOFTMAX_LINEAR','MLP_D32_16_10')",null)){
                Set<String> kinds=new HashSet<>();
                while(c.moveToNext()){
                    var m=CandidateCompilerR952.Model.parse(c.getString(7));
                    assertEquals(c.getString(8),m.hash());
                    var restored=OptimizerR24.restore(c.getBlob(11),m.hash(),m.parameters().length);
                    assertEquals(restored.steps,c.getLong(4));assertEquals(c.getLong(4),c.getLong(12));
                    assertTrue(c.getLong(3)>=restored.steps&&restored.steps>0);
                    assertEquals(120,c.getInt(2));assertEquals(1,c.getInt(5));
                    assertTrue(c.isNull(10));kinds.add(c.getString(0));
                    System.out.println("R35_LEARNED "+c.getString(0)+" train="+c.getInt(1)+" valid="+c.getInt(2)
                            +" steps="+c.getLong(3)+" selected="+restored.steps+" hits="+c.getInt(6)
                            +" model="+m.hash()+" published="+c.getString(9)+" used=false");
                }
                assertEquals(2,kinds.size());
            }
            assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
        }finally{
            store.close();
            Path out=Path.of(System.getenv("R35_HOST_OUTPUT"));
            for(String suffix:new String[]{"","-wal","-shm"}){
                Path file=Path.of(database+suffix);
                if(Files.exists(file))Files.copy(file,out.resolve("owner.db"+suffix));
            }
        }
    }
}
