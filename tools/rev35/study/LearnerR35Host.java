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
    private static void data(DbStore store,String which){
        SQLiteDatabase db=store.readable();
        assertEquals(0,count(db,"draws"));
        for(int i=0;i<3600&&!AtomCatalogImportCP12.completeCP12(db);i++){
            serviceWriter(store);
            AtomCatalogImportCP12.drainOneCP12(store,System.nanoTime()+850000000L);
        }
        assertTrue(AtomCatalogImportCP12.completeCP12(db));
        if(!"crowded".equals(which))materialize(store,db);
        List<Models.Draw> history=new ArrayList<>();
        long ordinal="handoff".equals(which)?CalendarUseR35Host.nowOrdinal()-1671:
                TargetIssueResolver.sequenceOrdinalSU1("202610040001");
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
        assertEquals(1672,"handoff".equals(which)?CalendarUseR35Host.save(store,history):R344B05CheckpointNativeTest.saveHistory(store,history));
        for(int i=0;i<8;i++){
            R344B05CheckpointNativeTest.drainWriter(store);
            SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store,500);
        }
        assertEquals(0,count(db,DbHelper.TABLE_R36_SETTLEMENT_TASK+" WHERE status<>'NO_PREDRAW_CANONICAL_TERMINAL'"));
        System.out.println("R35_OWNER rows="+count(db,"draws")+" atoms="+count(db,"research_atom_spec_v2"));
    }
    private static void materialize(DbStore store,SQLiteDatabase db){
        // Materialize the immutable catalog before the first draw. Otherwise
        // unrelated historical registrations can occupy all sixteen owner slots.
        for(int i=0;i<400&&!haveSeed(db);i++){
            serviceWriter(store);
            ModernSeedFactoryCP12.maintain(store,System.nanoTime()+850000000L);
        }
        assertTrue(haveSeed(db));
    }
    private static void pauseFirstPages(DbStore store)throws Exception{
        SQLiteDatabase db=store.readable();
        List<String> ids=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT candidate_id FROM "+ModernFamilyFactoryCP12.CREATION
                +" WHERE state='REGISTERED' AND family IN('LINEAR','NEURAL') ORDER BY family",null)){
            while(c.moveToNext())ids.add(c.getString(0));
        }
        assertEquals(2,ids.size());
        for(String id:ids){
            serviceWriter(store);
            var owner=store.coordinatorForResearchR952();
            var l=owner.runAtomicWriteOrThrowF01("CP12_CLAIM_TRAIN_CANDIDATE",
                    w->ResearchTaskQueueR967.claimFor(w,"TRAIN_CANDIDATE",id,System.currentTimeMillis()));
            assertNotNull(l);
            var p=DevelopmentProductionCP12.readProtocol(db,l);
            var program=ReplayAtomR24.checkedProgram(db,p.ast,RuntimeMemoryGuardR811.algorithmAtomMatrixBudget());
            var q=p.declared.request(l.id,p.bytes,program.manifest.requiredHistory,p.trainN);
            var start=TrainingScanR24.load(db,q);
            assertEquals(0,start.rows);
            var next=TrainingCasCP12.scanR24(store.researchInputRootCP11(),q,start,System.nanoTime()+2000000000L);
            assertEquals(128,next.rows);assertEquals(1672,next.count);
            owner.runAtomicWriteOrThrowF01("R24_TRAIN_SCAN",w->{
                TrainingScanR24.commit(w,q,start,next,l);return true;
            });
            // Stop after the actual first transaction. No synthetic cursor is written.
            assertTrue(owner.runAtomicWriteOrThrowF01("CP12_TRAIN_WAIT",w->
                    ResearchTaskQueueR967.yield(w,l,l.cursor,"TRAIN_VERIFY_INPUT_PAGE",0)));
            System.out.println("R35_PAUSE learner="+id+" task="+q.task+" offset="+next.offset
                    +" rows="+next.rows+"/"+next.count+" input="+q.input+" prefix="+next.hash);
        }
    }
    private static void capacity(DbStore store)throws Exception{
        SQLiteDatabase db=store.readable();
        materialize(store,db);
        for(int i=0;i<250&&ResearchDirectorR952.trainingQueueHasCapacityR65(db);i++){
            serviceWriter(store);
            ModernFamilyFactoryCP12.maintain(store,System.nanoTime()+850000000L);
        }
        assertFalse(ResearchDirectorR952.trainingQueueHasCapacityR65(db));
        assertEquals(16,count(db,TASK+" WHERE kind='TRAIN_CANDIDATE' AND status='PENDING'"));
        Set<String> seen=new HashSet<>();
        for(int i=0;i<2200;i++){
            drainOne(store);
            try(Cursor c=db.rawQuery("SELECT DISTINCT task_id FROM "+TrainingPagesR24.PAGE
                    +" WHERE state='ACK_ONLY'",null)){while(c.moveToNext())seen.add(c.getString(0));}
            if(i%20==0)System.out.println("R35_BACKLOG turn="+i+" served="+seen.size()+" frozen="+count(db,TrainingEvidenceR24.USE));
            if(count(db,TASK+" WHERE kind IN('TRAIN_CANDIDATE','FREEZE_CANDIDATE') AND status='COMPLETED'")==32)break;
            assertEquals(0,count(db,TASK+" WHERE status='FAILED_TERMINAL'"));
            Thread.sleep(260);
        }
        assertEquals(16,seen.size());assertEquals(16,count(db,TrainingEvidenceR24.USE));
        assertTrue(ResearchDirectorR952.trainingQueueHasCapacityR65(db));
        assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
        System.out.println("R35_CAPACITY reopened=YES completed=16 authorized=0");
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
    static void run(Application app,String which)throws Exception{
        DbStore store=R343TrainingNativeTest.open(app);
        Path database=Path.of(store.readable().getPath());
        try{
            data(store,which);
            if("crowded".equals(which)){capacity(store);return;}
            register(store);pauseFirstPages(store);
            String initial=scan(store.readable());
            store.close();store=R343TrainingNativeTest.open(app);
            assertEquals(initial,scan(store.readable()));
            assertEquals(2,count(store.readable(),TrainingScanR24.TABLE+" WHERE consumed=128 AND row_count=1672"));
            System.out.println("R35_REOPEN FIRST "+initial);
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
            if("handoff".equals(which)){
                store.close();store=R343TrainingNativeTest.open(app);
                String predecessor=null;
                for(int cycle=1;cycle<=2;cycle++){
                    String used=CalendarUseR35Host.run(store,predecessor);
                    store.close();store=R343TrainingNativeTest.open(app);
                    boolean restarted=false;
                    for(int i=0;i<420;i++){
                        serviceWriter(store);
                        var scope=ResearchWorkBudgetR927.enter(850);
                        try{ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,System.nanoTime()+850000000L);}
                        catch(ResearchWorkBudgetR927.Yield|RuntimeResourceAuditR927.BudgetExceeded wait){}
                        catch(DatabaseCoordinator.WriteRejectedR31 e){if(!ModernSeedFactoryCP12.retryableTurnR24(e))throw e;}
                        finally{ResearchWorkBudgetR927.leave(scope);}
                        db=store.readable();
                        long updates=count(db,"r24_dev_receipt WHERE target='"+used+"' AND updates=1");
                        long frozen=count(db,"r24_dev_readback WHERE target='"+used+"'");
                        if(i%12==0||frozen==2)System.out.println("R35_FOLLOW "+i+" updates="+updates+" verified="+frozen+" "+read(db,
                                "SELECT group_concat(state||'/'||next_issue||'/'||train_n) FROM r24_dev_head"));
                        if(updates>0&&!restarted){
                            store.close();store=R343TrainingNativeTest.open(app);restarted=true;
                            System.out.println("R35_FOLLOW reopen after "+updates);
                        }
                        if(frozen==2)break;
                    }
                    store.close();store=R343TrainingNativeTest.open(app);
                    db=store.readable();
                    assertTrue(restarted);
                    assertEquals(2,count(db,"r24_dev_receipt r JOIN r24_dev_readback f ON f.source_receipt=r.receipt"
                            +" JOIN r24_dev_predraw p ON p.version=r.prior AND p.stream=r.stream AND p.target=r.target"
                            +" JOIN r24_dev_version v ON v.version=f.version AND v.prior=r.prior AND v.steps=r.after_steps"
                            +" JOIN r24_dev_head h ON h.stream=p.stream AND h.version=v.version AND h.train_n="+cycle
                            +" WHERE r.target='"+used+"' AND f.scope='DEVELOPMENT_ONLY' AND f.model_hash=r.after_hash"
                            +" AND p.frame_hash=r.frame AND r.before_hash!=r.after_hash AND r.updates=1 AND r.after_steps=r.before_steps+1"
                            +" AND r.kind='PREQUENTIAL_UPDATE' AND r.gradient_loss IS NOT NULL AND r.predraw_loss IS NOT NULL"));
                    assertEquals(0,count(db,"r24_dev_receipt WHERE kind='HISTORY_NO_PREDRAW' AND (updates!=0 OR before_hash!=after_hash)"));
                    assertEquals(cycle*2,count(db,"r24_dev_receipt WHERE updates=1"));
                    assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
                    System.out.println("R35_VERIFIED "+used+" prequential=2 updatePerStream=1 real=0");
                    String resolved="r958_frozen_predraw p JOIN v57_settlement_task_r36 t ON t.target_issue=p.target_issue"
                            +" AND p.settlement_hash=t.settlement_hash WHERE t.status='COMPLETED' AND p.target_issue='"+used+"'"
                            +" AND p.settled=1 AND p.proof_error='' AND length(p.label_hash)=64";
                    for(int tick=0;tick<64&&count(db,resolved)<2;tick++){
                        serviceWriter(store);
                        var scope=ResearchWorkBudgetR927.enter(850);
                        try{ResearchDirectorR952.pulse(store,850);}
                        catch(ResearchWorkBudgetR927.Yield|RuntimeResourceAuditR927.BudgetExceeded wait){}
                        finally{ResearchWorkBudgetR927.leave(scope);}
                    }
                    assertEquals(resolved,2,count(db,resolved));
                    System.out.println("R35_CHAIN "+used+" trainedAfter="+predecessor+" r958Settled=2");
                    predecessor=used;
                }
            }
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
