package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import com.ethk3.novaonepro.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;
import static org.junit.Assert.*;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class CalibrationVersionR24AndroidTest {
    private static int usable(SQLiteDatabase db){
        List<CalibrationRowsR27.Row> rows=new ArrayList<>();
        LiveShadowsR27.futureCalibrationR24(db,ID,1,rows);
        int count=0;
        for(var row:rows)if(row.evaluationPresent&&row.hit>=0)count++;
        return count;
    }
    @Test public void settlementAheadOfConsumedPrefixNeverEntersCalibration()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,true);
            for(int i=0;i<2;i++){
                long end=AT+60000L*i;
                recorded(db,i,issue(i),end-9900,end,"proof-boot",end-9800,"proof-boot",200);
                draw(db,i);
            }
            for(var batch:settle(db))apply(db,batch,true);
            assertEquals(2,value(db,"SELECT count(*) FROM r29_freeze_verdict_r24 WHERE reason='VALID'"));
            assertEquals(0,usable(db));
            assertEquals(1,consume(db).consumed);
            assertEquals(1,usable(db));
            QualificationInboxR29.consume(db,(op,b)->{apply(db,b,true);return true;},"('ACTIVE')",ORD+1);
            assertEquals(2,usable(db));
        }
    }

    /** A synthetic, fully labelled contract fixture. The clock and periodic
     * hits are deliberate test inputs, excluded from any real performance. */
    static final class Original implements AutoCloseable {
        final ReplayDatasetR27 data;
        final FeatureCacheR27 cache;
        final EvalContextR27 ctx;
        final LiveShadowsR27.Shadow shadow;
        final String policy;
        static final String ABI=StatsR27.sha256("controlled DC01 owner");
        static final long FIRST=TargetIssueResolver.sequenceOrdinalSU1("202611210001"),OPEN=1_795_300_000_000L;

        static Models.Draw sample(int offset,int[] numbers){
            Models.Draw d=new Models.Draw();
            d.issue=TargetIssueResolver.fromSequenceOrdinalSU1(FIRST+offset);
            d.openTime=OPEN+60000L*offset;d.fetchTime=d.openTime+10;
            for(int i=0;i<10;i++)d.numbers[i]=numbers[i];
            return d;
        }
        static void schema(SQLiteDatabase db){
            setup(db,false);
            tx(db,()->{
                for(String s:SchemaR27.DDL)db.execSQL(s);
                for(String s:RuntimeSchemaR26.DDL)if(s.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(s);
                for(String s:ResearchSchemaR30R1.DDL)db.execSQL(s);
                for(String s:FrozenConfirmationStoreR30.DDL)db.execSQL(s);
                db.execSQL(HistoryImportR27.DDL);
                SchemaR27.ensureLiveSourceRevision(db);
                ResearchSourceJournalR31.ensureSchemaR31(db);
                ConfirmationQueueR24.ensure(db);
                CalibrationVersionR24.ensure(db);
            });
        }
        static ReplayDatasetR27 pin(SQLiteDatabase db,int length,long seed)throws Exception{
            List<ReplayDatasetR27.Row> rows=new ArrayList<>();
            var rng=new StatsR27.SplitMix(seed);
            tx(db,()->{
                for(int i=-length;i<0;i++){
                    Models.Draw d=sample(i,ReplayDatasetR27.randomPermutation(rng));
                    RollingFixtureR24.save(db,d);
                    rows.add(new ReplayDatasetR27.Row(d.issue,FIRST+i,d.numbers,d.openTime,d.fetchTime,
                            ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
                }
            });
            ReplayDatasetR27 data=ReplayDatasetR27.of(rows);
            long revision=SchemaR27.liveSourceRevision(db),at=OPEN-59000;
            var publish=new ResearchWriteQueueR27.Batch();
            ResearchInputPinR30R1.append(publish,data,revision,at);
            ReplayKnowledgeStoreR31.appendR31(publish,data,revision,"NEW_INPUT_PINNED",at);
            publish.add("INSERT INTO r27_replay_dataset VALUES(?,?,?,?,?,?,?,?)",data.datasetHash,data.issues[0],
                    data.issues[length-1],length,data.segments(),SplitR27.of(data,null).describe(),at,1);
            AtomLedgerR24AndroidTest.apply(db,publish);
            assertEquals(revision,ResearchInputPinR30R1.admittedRevisionR341(db,data.datasetHash));
            return data;
        }
        final double rawMass;
        Original(SQLiteDatabase db,int n)throws Exception{this(db,n,.735);}
        Original(SQLiteDatabase db,int n,double rawMass)throws Exception{
            this.rawMass=rawMass;
            schema(db);
            data=pin(db,600,99);cache=new FeatureCacheR27(data);ctx=new EvalContextR27(cache,SplitR27.of(data,null),null);
            var task=RegistrationQueueR24AndroidTest.pending(db,false,32,2,"calibration-test");
            policy=task.champion.policyHash;
            tx(db,()->{
                long at=OPEN-51000;
                StoreR27.insertShadow(db,task.champion.spec(),1,"INDEPENDENT_CONFIRMATION:"+task.key,
                        ABI,policy,policy,()->at);
                assertNotNull(RegistrationProofR24.verify(db,task,ABI,policy,RuntimeR27.latestIssue(db),OPEN-60000,at,true));
                db.execSQL("UPDATE r30_frozen_confirm SET registered_at=?,registration_state='REGISTERED',"+
                        "registration_experiment_id=? WHERE task_key=?",new Object[]{at,policy,task.key});
                assertNotNull(RegistrationProofR24.reopen(db,task,ABI));
            });
            shadow=LiveShadowsR27.shadows(db,"('ACTIVE','ACTIVE_REPAIR1')").get(0);
            assertEquals(FIRST,QualificationInboxR29.calendarStart(db,policy));
            extend(db,0,n);
        }
        void extend(SQLiteDatabase db,int begin,int to)throws Exception{
            extend(db,begin,to,3,0);
        }
        void extend(SQLiteDatabase db,int begin,int to,int hitTenths,long shift)throws Exception{
            for(int i=begin;i<to;i++){
                long ordinal=FIRST+i,deadline=OPEN+shift+60000L*i,at=deadline-9000;
                String issue=TargetIssueResolver.fromSequenceOrdinalSU1(ordinal);
                var start=new ResearchWriteQueueR27.Batch();
                var stamp=new FreezeReturnR24.Attempt(start,List.of(new FreezeReturnR24.Key(policy,ordinal)),
                        new FreezeReturnR24.Edge("proof",at-50,50));
                double[] raw=new double[10];
                Arrays.fill(raw,(1-rawMass)/7);
                Arrays.fill(raw,0,3,rawMass/3);
                start.add("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,'FROZEN',?,?,-1,0)",
                        policy,ordinal,issue,1,StoreR27.pack(raw),1,2,3,1,at,deadline);
                apply(db,start,true);
                for(var batch:stamp.returned(new FreezeReturnR24.Edge("proof",at+50,150)))apply(db,batch,true);
                int[] target={1,2,3,4,5,6,7,8,9,10};
                if(i*7%10>=hitTenths){target[0]=5;target[4]=1;}
                var drawn=sample(i,target);
                drawn.openTime+=shift;drawn.fetchTime+=shift;
                RollingFixtureR24.save(db,drawn);
            }
            long count=0;
            for(;;){
                long[] n={0};
                var writes=LiveShadowsR27.settleOutcomeChunksR31(db,FIRST+to-1,n,12);
                if(writes.isEmpty())break;
                for(var batch:writes)apply(db,batch,true);
                count+=n[0];
                assertTrue(count<=to-begin&&n[0]>0);
            }
            assertEquals(to-begin,count);
            for(int paid=begin;paid<to;){
                var pass=QualificationInboxR29.consume(db,(op,b)->{apply(db,b,true);return true;},
                        "('ACTIVE','ACTIVE_REPAIR1')",FIRST+to-1);
                assertTrue(pass.blocked.toString(),pass.consumed>0);
                paid+=pass.consumed;
            }
            assertEquals(to,ClosedSegmentR24.read(db,policy).n);
        }
        CalibrationVersionR24.Fit fit(SQLiteDatabase db){return new CalibrationVersionR24.Fit(db,shadow,ctx);}
        ResearchWriteQueueR27.Batch plan(SQLiteDatabase db,String expected){
            var b=new ResearchWriteQueueR27.Batch();
            assertEquals(expected,CalibrationVersionR24.append(db,b,shadow,ctx));
            return b;
        }
        @Override public void close(){ctx.close();cache.close();}
    }

    @Test public void repeatedCheckAcrossRestartDoesNotInvalidateOrExtendAnIssuedBinding()throws Exception{
        java.io.File f=java.io.File.createTempFile("calibration-",".db");
        try{
            Map<String,Object> issued;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null);Original world=new Original(db,140)){
                var fit=world.fit(db);
                assertEquals(140,fit.result.validationRows);
                assertEquals(120,fit.result.fitRows);
                assertEquals("REPLAY",fit.result.fitSource);
                System.out.println("R24_DC01 fixture labels=synthetic p="+fit.result.evaluations.get(0).probability+
                        " last="+fit.result.evaluations.get(139).probability+" positives="+fit.result.evaluations.stream().mapToInt(e->e.hit).sum()+
                        " a="+fit.result.a+" b="+fit.result.b+" gap="+fit.result.ece+" fit="+fit.result.fitRows+" n="+fit.result.validationRows);
                assertTrue("ece "+fit.result.ece,fit.result.ece<=CertificateGateR27.MAX_ECE);
                apply(db,world.plan(db,"PUBLISHED"),true);
                issued=MainlineFreezeProofR31.calibrationBinding(db,world.policy);
                assertEquals(issued.toString(),"BOUND",issued.get("state"));
                var cut=new QualityFoldR24(Original.FIRST);cut.lastOrdinal=Original.FIRST+139;cut.acts=140;
                assertEquals("ACT_COUNT",QualificationCalibrationR24.validate(issued,cut));
                var copy=MetricEvaluatorR29.map(JsonR27.parse(JsonR27.write(issued)));
                assertTrue(MainlineFreezeProofR31.calibrationStillCommitted(db,copy));
                MetricEvaluatorR29.map(copy.get(QualificationCalibrationR24.KEY)).put("n",200L);
                assertFalse(MainlineFreezeProofR31.calibrationStillCommitted(db,copy));
                // A dashboard entry cannot grant or withdraw validation authority.
                db.execSQL("DELETE FROM r27_chart_cache WHERE panel_id='calibration-r30'");
                assertTrue(MainlineFreezeProofR31.calibrationStillCommitted(db,issued));
                assertEquals(1,value(db,"SELECT count(*) FROM "+QualificationCalibrationR24.TABLE));
                boolean denied=false;
                try{db.execSQL("UPDATE "+QualificationCalibrationR24.TABLE+" SET metrics='{}'");}
                catch(android.database.sqlite.SQLiteException sealed){denied=true;}
                assertTrue(denied);
                assertEquals(1,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
                apply(db,world.plan(db,"IDENTICAL_CHECK"),true);
                assertTrue(MainlineFreezeProofR31.calibrationStillCommitted(db,issued));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertTrue(MainlineFreezeProofR31.calibrationStillCommitted(db,issued));
                assertEquals(issued.get("updatedAt"),value(db,"SELECT updated_at FROM r27_calibration"));
                assertEquals(1,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
                assertEquals(2,value(db,"SELECT checks FROM r27_calibration_check_r24"));
            }
        }finally{f.delete();}
    }

    @Test public void fittedButPoorlyCalibratedVersionIsNotAuthority()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original world=new Original(db,140,.3)){
            var bad=world.fit(db);
            assertTrue(bad.result.ece>CertificateGateR27.MAX_ECE);
            apply(db,world.plan(db,"PUBLISHED"),true);
            assertEquals("WAIT_CALIBRATION_BINDING",MainlineFreezeProofR31.calibrationBinding(db,world.policy).get("state"));
        }
    }

    @Test public void racingWorkersOneHeadAndOnlyChecksAdvance()throws Exception{
        java.io.File f=java.io.File.createTempFile("calibration-race-",".db");
        var service=java.util.concurrent.Executors.newFixedThreadPool(2);
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null);Original world=new Original(db,4)){
            java.util.concurrent.Callable<ResearchWriteQueueR27.Batch> worker=()->{
                try(SQLiteDatabase input=SQLiteDatabase.openOrCreateDatabase(f,null);
                    FeatureCacheR27 cache=new FeatureCacheR27(world.data);
                    EvalContextR27 ctx=new EvalContextR27(cache,world.ctx.split,null)){
                    var b=new ResearchWriteQueueR27.Batch();
                    assertEquals("PUBLISHED",CalibrationVersionR24.append(input,b,world.shadow,ctx));
                    return b;
                }
            };
            var writers=service.invokeAll(Arrays.asList(worker,worker));
            var a=writers.get(0).get();var b=writers.get(1).get();
            apply(db,a,true);
            String previous=new CalibrationVersionR24.Head(db,world.policy).token;
            var stale=assertThrows(CalibrationVersionR24.Gap.class,()->apply(db,b,true));
            assertEquals("CALIBRATION_RETRY_HEAD",stale.getMessage());
            apply(db,world.plan(db,"IDENTICAL_CHECK"),true);
            assertEquals(1,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
            assertEquals(2,value(db,"SELECT checks FROM r27_calibration_check_r24"));
            assertEquals(previous,new CalibrationVersionR24.Head(db,world.policy).token);
        }finally{service.shutdownNow();f.delete();}
    }
    @Test public void resultDriftSameInputsBlocksPermanentlyAndCannotReplaceProjection()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original world=new Original(db,140)){
            apply(db,world.plan(db,"PUBLISHED"),true);
            var prior=MainlineFreezeProofR31.calibrationBinding(db,world.policy);
            assertEquals("BOUND",prior.get("state"));
            var original=new CalibrationVersionR24.Head(db,world.policy);
            var fit=world.fit(db);fit.result.a+=0.001;
            var b=new ResearchWriteQueueR27.Batch();
            assertEquals("CALIBRATION_OUTPUT_CONFLICT",CalibrationVersionR24.prepare(b,fit,System.nanoTime()));
            apply(db,b,true);
            assertFalse(MainlineFreezeProofR31.calibrationStillCommitted(db,prior));
            apply(db,world.plan(db,"CALIBRATION_OUTPUT_CONFLICT"),true);
            var now=new CalibrationVersionR24.Head(db,world.policy);
            assertEquals(original.output,now.output);
            assertEquals(original.published,now.published);
            assertTrue(now.blocked);
            assertEquals(1,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
            assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM r27_calibration_version_r24"));
        }
    }
    @Test public void changedLabelsNewVersionSameFitAndNoBackdating()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original world=new Original(db,140)){
            apply(db,world.plan(db,"PUBLISHED"),true);
            var v1=world.fit(db);var issued=MainlineFreezeProofR31.calibrationBinding(db,world.policy);
            var old=world.plan(db,"IDENTICAL_CHECK");
            world.extend(db,140,141);
            var stale=assertThrows(CalibrationVersionR24.Gap.class,()->apply(db,old,true));
            assertEquals("CALIBRATION_SOURCE_CHANGED",stale.getMessage());
            assertFalse(MainlineFreezeProofR31.calibrationStillCommitted(db,issued));
            var v2=world.fit(db);
            assertEquals(v1.result.a,v2.result.a,0);assertEquals(v1.result.b,v2.result.b,0);
            assertNotEquals(v1.input,v2.input);
            apply(db,world.plan(db,"PUBLISHED"),false);
            assertEquals(1,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
            apply(db,world.plan(db,"PUBLISHED"),true);
            assertEquals(2,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
            assertFalse(MainlineFreezeProofR31.calibrationStillCommitted(db,issued));
            assertEquals(141,value(db,"SELECT validation_rows FROM r27_calibration"));
            assertEquals(0,value(db,"SELECT count(*) FROM r27_certificate"));
        }
    }
    @Test public void changedActualCannotReissueFromOldReceipt()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original world=new Original(db,5)){
            apply(db,world.plan(db,"PUBLISHED"),true);
            var b=world.plan(db,"IDENTICAL_CHECK");
            db.execSQL("UPDATE draws SET n1=n2,n2=n1 WHERE issue=?",
                    new Object[]{TargetIssueResolver.fromSequenceOrdinalSU1(Original.FIRST+2)});
            assertThrows(CalibrationVersionR24.Gap.class,()->apply(db,b,true));
            apply(db,world.plan(db,"WAIT_CALIBRATION_FREEZE_OR_RECEIPT"),true);
            assertEquals(1,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
        }
    }

    @Test public void legacyProjectionWaitsForItsOriginalAndSurvivesMigration()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original world=new Original(db,3)){
            db.execSQL("INSERT INTO r27_calibration VALUES(?,'PLATT','REPLAY',120,321,0,0,2,0,0.01,'{}','FITTED',"+
                    "'ROLLING_PLATT_PRIOR_ORDINAL_EMBARGO1_VALIDATED_FUTURE',2500)",new Object[]{world.policy});
            tx(db,()->CalibrationVersionR24.ensure(db));
            assertEquals("WAIT_CALIBRATION_VERSION",MainlineFreezeProofR31.calibrationBinding(db,world.policy).get("state"));
            db.execSQL("UPDATE r30_frozen_confirm SET verified=0");
            apply(db,world.plan(db,"CALIBRATION_REGISTRATION_CONFLICT"),true);
            assertEquals(2500,value(db,"SELECT updated_at FROM r27_calibration"));
            assertEquals(0,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
            db.execSQL("UPDATE r30_frozen_confirm SET verified=1");
            apply(db,world.plan(db,"PUBLISHED"),true);
            assertEquals(2500,value(db,"SELECT original_time FROM r27_calibration_legacy_r24"));
            assertEquals(1,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
            assertEquals(3,value(db,"SELECT validation_rows FROM r27_calibration"));
        }
    }
    @Test public void prefixDriftOrProjectionTamperRollsBackEvenWhenNumbersAreIdentical()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original world=new Original(db,3)){
            var pending=world.plan(db,"PUBLISHED");
            db.execSQL("UPDATE r27_eprocess SET n=n+1");
            var error=assertThrows(CalibrationVersionR24.Gap.class,()->apply(db,pending,true));
            assertEquals("CALIBRATION_PREFIX_CHANGED",error.getMessage());
            assertEquals(0,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
            db.execSQL("UPDATE r27_eprocess SET n=n-1");
            apply(db,world.plan(db,"PUBLISHED"),true);
            long original=value(db,"SELECT published_at FROM r27_calibration_version_r24");
            db.execSQL("UPDATE r27_calibration SET updated_at=updated_at+1");
            apply(db,world.plan(db,"CALIBRATION_PROJECTION_OR_ORIGINAL_CONFLICT"),true);
            assertEquals(original,value(db,"SELECT published_at FROM r27_calibration_version_r24"));
        }
    }

    @Test public void commitGuardIncludesOriginalIngestMetadataAndPaidFreeze()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original world=new Original(db,4)){
            var pending=world.plan(db,"PUBLISHED");
            long source=SchemaR27.liveSourceRevision(db);
            db.execSQL("UPDATE draws SET source_line='changed' WHERE issue=?",
                    new Object[]{TargetIssueResolver.fromSequenceOrdinalSU1(Original.FIRST+1)});
            assertEquals(source,SchemaR27.liveSourceRevision(db));
            var error=assertThrows(CalibrationVersionR24.Gap.class,()->apply(db,pending,true));
            assertEquals("CALIBRATION_SOURCE_CHANGED",error.getMessage());
            apply(db,world.plan(db,"WAIT_CALIBRATION_FREEZE_OR_RECEIPT"),true);
            assertEquals(0,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
            long before=CalibrationVersionR24.epoch(db);
            db.execSQL("UPDATE r27_live_frozen SET settled_at=settled_at+1 WHERE target_ordinal="+Original.FIRST);
            assertTrue(CalibrationVersionR24.epoch(db)>before);
        }
    }

    @Test public void actualModelChangeIsANewInputEvenForBitIdenticalPlattCoefficients()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);Original world=new Original(db,4)){
            var old=world.fit(db);var pending=world.plan(db,"PUBLISHED");
            double[] mutated=new double[10];mutated[1]=.001;
            db.execSQL("UPDATE r27_live_shadow SET bias=?",new Object[]{StoreR27.pack(mutated)});
            var stale=assertThrows(CalibrationVersionR24.Gap.class,()->apply(db,pending,true));
            assertEquals("CALIBRATION_EXPERIMENT_CHANGED",stale.getMessage());
            var now=world.fit(db);
            assertEquals(Double.doubleToLongBits(old.result.a),Double.doubleToLongBits(now.result.a));
            assertEquals(Double.doubleToLongBits(old.result.b),Double.doubleToLongBits(now.result.b));
            assertNotEquals(old.source.model,now.source.model);assertNotEquals(old.input,now.input);
            int[][] swapped=world.data.draws.clone();
            int index=world.ctx.split.selectTo-8;
            swapped[index]=swapped[index].clone();int temp=swapped[index][0];
            swapped[index][0]=swapped[index][1];swapped[index][1]=temp;
            try(EvalContextR27 invalid=new EvalContextR27(world.cache,world.ctx.split,swapped)){
                var b=new ResearchWriteQueueR27.Batch();
                assertEquals("CALIBRATION_REPLAY_IDENTITY",CalibrationVersionR24.append(db,b,world.shadow,invalid));
                apply(db,b,true);
                assertEquals(0,value(db,"SELECT count(*) FROM r27_calibration_version_r24"));
            }
        }
    }
}
