package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionEvaluationR24.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionPublicationStoreR31.CursorState;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

@RunWith(AndroidJUnit4.class)
public final class EvolutionEvaluationR24AndroidTest {
    static final String LOOP="evo-page-controlled";
    @Test public void writerMatchesEveryCursorByteAndFieldEvenWithMultibyteSnapshot()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_evolution_cursor("))db.execSQL(sql);
            CursorState missing=CursorState.capture(db,LOOP);assertTrue(missing.currentR24(db));
            StringBuilder k=new StringBuilder();for(int j=0;j<32768;j++)k.append("样本abcdefghij");
            String bytes=k+"x";
            db.execSQL("INSERT INTO r27_evolution_cursor VALUES(?,20,3,'d',?,?,581)",new Object[]{LOOP,Long.MIN_VALUE,bytes});
            CursorState c=CursorState.capture(db,LOOP);assertFalse(missing.currentR24(db));assertTrue(c.currentR24(db));
            for(String update:new String[]{"generation=21","step=8","dataset_hash='D'","rng_state=1","updated_at=580","loop='other'"}){
                db.beginTransaction();
                try{db.execSQL("UPDATE r27_evolution_cursor SET "+update);assertFalse(update,c.currentR24(db));}
                finally{db.endTransaction();}
                assertTrue(c.currentR24(db));
            }
            db.execSQL("UPDATE r27_evolution_cursor SET snapshot=?",new Object[]{k+"y"});assertFalse(c.currentR24(db));
            db.execSQL("DELETE FROM r27_evolution_cursor");assertFalse(c.currentR24(db));assertTrue(missing.currentR24(db));
            assertSame(ResearchInputPinR30R1.validRunSql("r"),ResearchInputPinR30R1.validRunSql("r"));
            try{ResearchInputPinR30R1.validRunSql("r.");fail();}catch(IllegalArgumentException expected){}
        }
    }
    static PolicySpecR27 program(int pos){
        return new PolicySpecR27(PolicyAstR27.leaf("freq",pos,32),pos,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                new PolicySpecR27.Meta("I01","GENERATE",Collections.singletonList(StatsR27.sha256("parent"+pos)),0,pos,"fixed probe"));
    }
    static ReplayDatasetR27 schema(SQLiteDatabase db)throws Exception{
        ReplayDatasetR27 d=PinColdR24AndroidTest.create(db,800,false);
        install(db);
        for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_evolution_cursor("))db.execSQL(sql);
        db.execSQL("INSERT INTO r27_evolution_cursor VALUES(?,0,3,?,123,'fixed',20)",new Object[]{LOOP,d.datasetHash});
        return d;
    }
    static EvolutionEvaluationR24 page(SQLiteDatabase db,EvalContextR27 ctx){
        return new EvolutionEvaluationR24(db,new Memory(),CursorState.capture(db,LOOP),
                ResearchInputPinR30R1.revision(db,ctx.data.datasetHash),ctx,2,Long.MAX_VALUE);
    }
    static EvolutionLoopR27 loop(FeatureCacheR27 cache){
        EvolutionLoopR27 l=new EvolutionLoopR27(new EvolutionLoopR27.Config(),cache,null,()->1);
        l.step=3;
        for(int i=1;i<=8;i++)l.addPendingForTest(program(i));
        l.addPendingForTest(program(1));
        return l;
    }
    static List<String> lineage(StoreR27.EvolutionSink sink){
        List<String> rows=new ArrayList<>();
        for(ResearchWriteQueueR27.Op op:sink.batch.ops)if(op.sql.contains("r27_lineage")){
            // Compare every edge field; insertion clocks belong to separate runs.
            assertEquals(7,op.args.length);
            assertTrue(((Number)op.args[5]).longValue()>0);
            Object[] edge=op.args.clone();
            edge[5]="created_at";
            rows.add(Arrays.toString(edge));
        }
        return rows;
    }
    @Test public void fullGateEqualsResumedPrefixAcrossRealReopens()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 d;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){d=schema(db);}
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);
                EvolutionLoopR27 baseline=loop(cache);
                EvolutionLoopR27 initial=loop(cache)){
                StoreR27.EvolutionSink complete=new StoreR27.EvolutionSink(LOOP,"history");
                baseline.setSink(complete);baseline.step();
                String saved=initial.snapshot();int pages=0;java.util.Set<String> submitted=new java.util.HashSet<>();
                for(;;){
                    try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);
                        EvolutionLoopR27 fork=initial.preparedForkR30()){
                        StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink(LOOP,"history");
                        fork.setSink(sink);
                        fork.evaluations=page(db,fork.context());
                        try{fork.step();}
                        catch(Pause yielded){
                            assertEquals(2,fork.evaluations.prepared());
                            assertTrue("Unfinished probes cannot publish lineage",lineage(sink).isEmpty());
                            assertEquals(3,fork.step);
                            assertTrue(submitted.add(fork.evaluations.identity()));
                            String key=fork.evaluations.identity();
                            apply(db,fork.evaluations.prepare());
                            assertEquals(key,fork.evaluations.identity());
                            assertEquals(saved,initial.snapshot());
                            assertEquals("3",value(db,"SELECT step FROM r27_evolution_cursor"));
                            assertTrue(++pages<5);
                            continue;
                        }
                        assertEquals(3,pages);
                        assertEquals("6",value(db,"SELECT count(*) FROM "+TABLE));
                        assertEquals(4,fork.step);
                        assertEquals(baseline.snapshot(),fork.snapshot());
                        assertFalse(lineage(sink).isEmpty());
                        assertEquals(lineage(complete),lineage(sink));
                        assertEquals("BORN",fork.pendingState(program(2).policyHash()));
                        break;
                    }
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    static EvolutionLoopR27.ReplayResultR31 actual(EvalContextR27 ctx,PolicySpecR27 p){
        double tau=ctx.temperature(p);
        return new EvolutionLoopR27.ReplayResultR31(tau,ctx.selectTrace(p,tau),10);
    }
    @Test public void multiRowPageLimitsPayloadAndRechecksObsoleteIdentitiesUnderTheWriter()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=PinColdR24AndroidTest.create(db,3200,false);install(db);
            for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_evolution_cursor("))db.execSQL(sql);
            db.execSQL("INSERT INTO r27_evolution_cursor VALUES(?,0,4,?,123,'fixed',20)",new Object[]{LOOP,d.datasetHash});
            for(int i=1;i<=7;i++)db.execSQL("INSERT INTO "+TABLE+" VALUES('prior',?,4,'obsolete','past',2,zeroblob(20000),'x',?)",
                    new Object[]{Integer.toString(i),i});
            try(FeatureCacheR27 c=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(c,SplitR27.of(d,null),null)){
                CursorState cursor=CursorState.capture(db,LOOP);
                EvolutionEvaluationR24 batch=new EvolutionEvaluationR24(db,new Memory(),cursor,
                        ResearchInputPinR30R1.revision(db,d.datasetHash),ctx,PAGE,Long.MAX_VALUE);
                try{
                    for(int i=1;i<=10;i++){PolicySpecR27 p=program(i);batch.replay(p,()->actual(ctx,p));}
                    fail();
                }catch(Pause reached){assertTrue(batch.prepared()>=2&&batch.prepared()<10);}
                ResearchWriteQueueR27.Batch page=batch.prepare();
                assertEquals(2,page.ops.size());
                db.execSQL("DELETE FROM "+TABLE+" WHERE rowid=1");
                db.execSQL("INSERT INTO "+TABLE+"(rowid,scope,program,phase,owner_cursor,dataset,revision,value,proof,completed) "+
                        "VALUES(1,'new','a',4,'replacement','other',2,X'01','x',9)");
                apply(db,page);
                assertEquals("1",value(db,"SELECT count(*) FROM "+TABLE+" WHERE scope='new'"));
                assertEquals("4",value(db,"SELECT count(*) FROM "+TABLE+" WHERE scope='prior'"));
                assertTrue(Long.parseLong(value(db,"SELECT sum(length(value)) FROM "+TABLE+" WHERE dataset!='past' AND scope!='new'"))<=WRITE_PAGE);
                try{apply(db,page);fail();}catch(RuntimeException expected){}
                assertEquals(Integer.toString(batch.prepared()),value(db,"SELECT count(*) FROM "+TABLE+" WHERE dataset!='past' AND scope!='new'"));
                assertTrue(cursor.currentR24(db));
            }
        }
    }
    @Test public void selectReplayTraceReopensExactlyAndStaleCommitRollsBack()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 data=schema(db);
            try(FeatureCacheR27 cache=new FeatureCacheR27(data);EvolutionLoopR27 l=loop(cache)){
                EvalContextR27 ctx=l.context();
                db.execSQL("UPDATE r27_evolution_cursor SET step=4");
                EvolutionEvaluationR24 first=page(db,ctx);
                EvolutionLoopR27.ReplayResultR31 expected=first.replay(program(1),()->actual(ctx,program(1)));
                first.replay(program(2),()->actual(ctx,program(2)));
                try{first.replay(program(3),()->actual(ctx,program(3)));fail();}
                catch(Pause ok){assertEquals(2,first.covered());}
                apply(db,first.prepare());
                EvolutionEvaluationR24 second=page(db,ctx);
                EvolutionLoopR27.ReplayResultR31 restored=second.replay(program(1),()->{throw new AssertionError("recomputed");});
                assertNotSame(restored,expected);
                assertArrayEquals(encodeReplay(expected),encodeReplay(restored));
                for(int i=0;i<ctx.split.selectTo;i++){
                    assertEquals(expected.trace.act[i],restored.trace.act[i]);
                    assertEquals(expected.trace.signature(i),restored.trace.signature(i));
                    assertEquals(expected.trace.u[i],restored.trace.u[i],0);
                }
                second.replay(program(3),()->actual(ctx,program(3)));
                ResearchWriteQueueR27.Batch pending=second.prepare();
                db.execSQL("UPDATE r27_evolution_cursor SET generation=generation+1");
                try{apply(db,pending);fail();}
                catch(IllegalStateException stale){assertTrue(stale.getMessage().contains("STALE_CURSOR"));}
                assertEquals("2",value(db,"SELECT count(*) FROM "+TABLE));
                assertEquals(0,page(db,ctx).covered());
                db.execSQL("UPDATE r27_evolution_cursor SET generation=generation-1");
                db.execSQL("CREATE TEMP TABLE damaged AS SELECT * FROM "+TABLE);
                db.execSQL("DELETE FROM "+TABLE);
                db.execSQL("INSERT INTO "+TABLE+" SELECT scope,program,phase,owner_cursor,dataset,revision,X'00',"
                        +"proof,completed FROM damaged");
                try{page(db,ctx).replay(program(1),()->actual(ctx,program(1)));fail();}
                catch(IllegalStateException corrupt){assertTrue(corrupt.getMessage().contains("DIGEST"));}
            }
        }
    }
    @Test public void jointScoresAndRoleVotesSurviveColdDatabaseReadback()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 data;
            int gene=BoardPreferenceR24.code(BoardPreferenceR24.index(BoardOrderR24.OP),1,3,0)|BoardRoutingR24.MARK;
            var spec=BoardProgramR24.policy(PolicyAstR27.leaf(BoardPreferenceR24.OP,1,2,gene),
                    IdeaFamilyR27.meta("I05","GENERATE",0,41,"offline joint study"));
            byte[] saved;
            long[] measurements;
            int eligible;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                data=schema(db);
                db.execSQL("UPDATE r27_evolution_cursor SET step=4");
                try(var cache=new FeatureCacheR27(data);var ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
                    var writer=page(db,ctx);
                    var original=writer.replay(spec,()->actual(ctx,spec));
                    saved=encodeReplay(original);
                    measurements=original.trace.order.values.clone();
                    eligible=original.trace.routing.eligible;
                    assertEquals(eligible,measurements[0]);assertTrue(eligible>0);
                    apply(db,writer.prepare());
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);
                var cache=new FeatureCacheR27(data);var ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
                var restored=page(db,ctx).replay(spec,()->{throw new AssertionError("unexpected rerun");});
                assertArrayEquals(saved,encodeReplay(restored));
                assertArrayEquals(measurements,restored.trace.order.values);
                assertEquals(eligible,restored.trace.routing.eligible);
                assertEquals(ctx.split.selectFrom,restored.trace.auditFrom);
                assertTrue(eligible<=ctx.split.selectSize());
                byte[] damaged=saved.clone();
                // The last twelve longs describe the accepted SELECT rows.
                java.nio.ByteBuffer.wrap(damaged).putLong(damaged.length-12*8,eligible+1L);
                try{decodeReplay(damaged,data.size(),ctx.split.trainFrom,ctx.split.selectTo,0);fail();}
                catch(IllegalStateException mismatch){assertTrue(mismatch.getMessage().contains("JOINT_REPLAY_NOTE"));}
                try{decodeReplay(saved,data.size(),ctx.split.trainFrom,ctx.split.selectTo,1);fail();}
                catch(IllegalStateException mismatch){assertTrue(mismatch.getMessage().contains("REPLAY_ABI"));}
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    static void publishPage(SQLiteDatabase db,ResearchWriteQueueR27.Batch batch){
        try{apply(db,batch);}
        catch(RuntimeException failure){throw failure;}
        catch(Exception failure){throw new AssertionError(failure);}
    }
    @Test public void streamingOneForkMatchesGateAndNeverPublishesPartialAdmissions()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=schema(db);
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);
                EvolutionLoopR27 reference=loop(cache);EvolutionLoopR27 stage=loop(cache)){
                StoreR27.EvolutionSink expected=new StoreR27.EvolutionSink(LOOP,"history");
                StoreR27.EvolutionSink actual=new StoreR27.EvolutionSink(LOOP,"history");
                reference.setSink(expected);reference.step();
                stage.setSink(actual);
                stage.evaluations=page(db,stage.context());
                Set<String> ids=new HashSet<>();
                stage.evaluations.stream((batch,id)->{
                    assertTrue(ids.add(id));
                    assertEquals("3",value(db,"SELECT step FROM r27_evolution_cursor"));
                    assertTrue(lineage(actual).isEmpty());
                    publishPage(db,batch);
                });
                stage.step();assertEquals(4,stage.step);
                assertEquals(3,ids.size());
                assertEquals("6",value(db,"SELECT count(*) FROM "+TABLE));
                assertEquals(reference.snapshot(),stage.snapshot());
                assertEquals(lineage(expected),lineage(actual));
            }
        }
    }
    @Test public void streamingSelectKeepsOnlyAcknowledgedWorkAfterCrashAndRejectsStaleOwner()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=schema(db);
            db.execSQL("UPDATE r27_evolution_cursor SET step=4");
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvolutionLoopR27 l=loop(cache)){
                EvalContextR27 ctx=l.context();
                var stream=page(db,ctx);
                int[] writes={0};
                stream.stream((batch,id)->{
                    if(++writes[0]==2)throw new IllegalStateException("STOP_BEFORE_COMMIT");
                    publishPage(db,batch);
                });
                byte[][] expected=new byte[6][];
                try{
                    for(int k=1;k<=5;k++){
                        PolicySpecR27 p=program(k);
                        expected[k]=encodeReplay(stream.replay(p,()->actual(ctx,p)));
                    }
                    fail();
                }catch(IllegalStateException stopped){assertEquals("STOP_BEFORE_COMMIT",stopped.getMessage());}
                var cold=page(db,ctx);
                assertEquals(2,cold.covered());
                cold.stream((batch,id)->publishPage(db,batch));
                for(int k=1;k<=4;k++){
                    PolicySpecR27 p=program(k);
                    int pos=k;
                    var r=cold.replay(p,()->{assertTrue(pos>2);return actual(ctx,p);});
                    assertArrayEquals(expected[k],encodeReplay(r));
                }
                db.execSQL("UPDATE r27_evolution_cursor SET updated_at=updated_at+1");
                try{cold.replay(program(5),()->actual(ctx,program(5)));fail();}
                catch(IllegalStateException changed){assertTrue(changed.getMessage().contains("STALE_CURSOR"));}
                assertEquals("2",value(db,"SELECT count(*) FROM "+TABLE));
                assertEquals(0,page(db,ctx).covered());
            }
        }
    }
    public static void trainingFixture(SQLiteDatabase db)throws Exception{
        ReplayDatasetR27 data=schema(db);
        for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_policy(")
                ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_live_shadow("))db.execSQL(sql);
        FormulaExecutionR24.install(db);
        db.execSQL("UPDATE r27_evolution_cursor SET loop=?,step=4,snapshot=?",
                new Object[]{RuntimeR27.LOOP,EvolutionPublicationStoreR31.SNAPSHOT_PREFIX+StatsR27.sha256("boundary")});
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);EvolutionLoopR27 l=loop(cache)){
            var ctx=l.context();
            var eval=new EvolutionEvaluationR24(db,new Memory(),CursorState.capture(db,RuntimeR27.LOOP),
                    ResearchInputPinR30R1.revision(db,data.datasetHash),ctx,2,Long.MAX_VALUE);
            var b=new ResearchWriteQueueR27.Batch();
            for(int i=1;i<=3;i++){
                var p=program(i);
                db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{p.policyHash(),
                        p.fullJson(),p.meta.idea,0,data.issues[0],data.datasetHash,"BORN","probe",100+i,100+i});
                if(i==3){
                    var r=FormulaExecutionR24.evaluate(ctx,p);
                    FormulaExecutionR24.measure(ctx,p,0,r.trace).append(b);
                }else eval.replay(p,()->FormulaExecutionR24.evaluate(ctx,p));
            }
            apply(db,eval.prepare());apply(db,b);
        }
    }
    // Older joint program followed by ten ordinary programs, all in the
    // same pinned selection. No final receipt or observation is produced.
    public static PolicySpecR27 boardTrainingFixture(SQLiteDatabase db)throws Exception{
        ReplayDatasetR27 data=schema(db);
        for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_policy(")
                ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_live_shadow("))db.execSQL(sql);
        FormulaExecutionR24.install(db);
        db.execSQL("UPDATE r27_evolution_cursor SET loop=?,step=4,snapshot=?",
                new Object[]{RuntimeR27.LOOP,EvolutionPublicationStoreR31.SNAPSHOT_PREFIX+StatsR27.sha256("board-boundary")});
        var board=BoardProgramR24.policy(
                PolicyAstR27.leaf(BoardPreferenceR24.OP,1,5,BoardPreferenceR24.code(2,1,5,3)),
                IdeaFamilyR27.meta("I04","GENERATE",0,42,"TEST_ONLY"));
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);EvolutionLoopR27 l=loop(cache)){
            var ctx=l.context();
            for(int i=0;i<=10;i++){
                var eval=new EvolutionEvaluationR24(db,new Memory(),CursorState.capture(db,RuntimeR27.LOOP),
                        ResearchInputPinR30R1.revision(db,data.datasetHash),ctx,2,Long.MAX_VALUE);
                var p=i==0?board:program(i);
                db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{p.policyHash(),
                        p.fullJson(),p.meta.idea,0,data.issues[0],data.datasetHash,"BORN","probe",100+i,100+i});
                eval.replay(p,()->FormulaExecutionR24.evaluate(ctx,p));
                apply(db,eval.prepare());
            }
        }
        return board;
    }
    @Test public void earlierJointStageSurvivesScalarPagePressureAndExpiresWithOwner()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var board=boardTrainingFixture(db);
            CursorState owner=CursorState.capture(db,RuntimeR27.LOOP);
            var mixed=TrainingReadR24.read(db,null,owner);
            assertEquals(8,mixed.size());
            for(var row:mixed)assertNull(row.sites);
            var joint=TrainingReadR24.read(db,null,owner,true);
            assertEquals(1,joint.size());
            var r=joint.get(0);
            assertTrue(r.first.isEmpty());assertEquals(board.policyHash(),r.policy);
            assertEquals(240,r.sites.n);assertEquals(r.actions,r.sites.acts);assertEquals(r.hits,r.sites.hits);
            assertEquals(0,r.position);assertTrue(r.sites.distinct>1);
            assertTrue(TrainingReadR24.recent(db,null,true).isEmpty());
            db.execSQL("UPDATE r27_evolution_cursor SET updated_at=updated_at+1");
            assertTrue(TrainingReadR24.read(db,null,owner,true).isEmpty());
        }
    }
    @Test public void verifiedCurrentSelectionNeverCountsHeldOutOrSupersededRows()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            trainingFixture(db);
            CursorState owner=CursorState.capture(db,RuntimeR27.LOOP);
            var rows=TrainingReadR24.read(db,null,owner);
            assertEquals(2,rows.size());
            for(var r:rows){
                assertEquals(program(r.position).policyHash(),r.policy);
                assertEquals(560,r.train);assertEquals(240,r.scored+r.skips);
                assertEquals(r.scored,r.actions);assertTrue(r.actions>=r.hits);assertTrue(r.first.isEmpty());
            }
            var closed=TrainingReadR24.recent(db,null);
            assertEquals(1,closed.size());
            assertEquals(program(3).policyHash(),closed.get(0).policy);
            assertFalse(closed.get(0).first.isEmpty());
            db.execSQL("UPDATE r27_evolution_cursor SET updated_at=updated_at+1");
            assertTrue(TrainingReadR24.read(db,null,owner).isEmpty());
            db.execSQL("UPDATE r27_evolution_cursor SET updated_at=updated_at-1");
            db.execSQL("CREATE TEMP TABLE damaged AS SELECT * FROM "+TABLE);
            db.execSQL("DELETE FROM "+TABLE);
            db.execSQL("INSERT INTO "+TABLE+" SELECT scope,program,phase,owner_cursor,dataset,revision,X'00',"+
                    "proof,completed FROM damaged");
            try{TrainingReadR24.read(db,null,owner);fail();}
            catch(IllegalStateException invalid){assertTrue(invalid.getMessage().contains("UNVERIFIED"));}
            db.execSQL("UPDATE r27_policy SET state='REJECTED'");
            assertTrue(TrainingReadR24.recent(db,null).isEmpty());
        }
    }
    @Test public void firstRosterRequiresCommittedDevelopmentAndCannotReplaceActiveObservation()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            trainingFixture(db);
            var current=CursorState.capture(db,RuntimeR27.LOOP);
            assertFalse(ObserverPublicationStoreR31.firstObservation(db,current,0,4,current.dataset,123));
            db.execSQL("UPDATE r27_evolution_cursor SET step=6");
            current=CursorState.capture(db,RuntimeR27.LOOP);
            assertFalse(ObserverPublicationStoreR31.firstObservation(db,current,0,6,current.dataset,124));
            assertFalse(ObserverPublicationStoreR31.firstObservation(db,current,1,6,current.dataset,123));
            assertFalse(ObserverPublicationStoreR31.firstObservation(db,current,0,6,"other",123));
            assertTrue(ObserverPublicationStoreR31.firstObservation(db,current,0,6,current.dataset,123));
            db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at)"+
                    " VALUES('kept','{}',1,X'00',0,'OBSERVE_REPAIR1','fixture',0,0)");
            assertFalse(ObserverPublicationStoreR31.firstObservation(db,current,0,6,current.dataset,123));
            db.execSQL("UPDATE r27_live_shadow SET status='OBSERVE'");
            assertFalse(ObserverPublicationStoreR31.firstObservation(db,current,0,6,current.dataset,123));
            assertEquals("1",value(db,"SELECT count(*) FROM r27_live_shadow"));
        }
    }
}
