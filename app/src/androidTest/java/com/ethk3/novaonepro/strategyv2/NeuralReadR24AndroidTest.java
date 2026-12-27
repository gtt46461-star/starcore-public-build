package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** A trained network is actually run for each input. Target, freeze, and outcomes are controlled. */
@RunWith(AndroidJUnit4.class)
public final class NeuralReadR24AndroidTest {
    private static final String ACTIVE=sha("active dataset"),OLD=sha("retired dataset"),OWNER=AtomNetSessionR30.OWNER;
    private static final String ADD="INSERT OR IGNORE INTO r31_atomnet_publication VALUES(?,?,?,?,?,?,?,"
            +"NULL,NULL,NULL,NULL,100,10,0,?,?,?,NULL,NULL,?,10,?)";
    private static Object[] manifest(String id,String dataset,String head,int count){
        return new Object[]{id,AtomNetPublicationR31.VERSION,OWNER,dataset,PRIOR,head,
                new byte[]{5,2},count,count*1400,KEY,count>0?"PUBLISHED":"PREPARED",count>0?20:null};
    }
    private static final String MOVE="INSERT OR REPLACE INTO r33_atomnet_progress_head VALUES(?,?,?,?,?,"
            +"'TRAIN',10,10,10,0,0,10,'','',1,NULL,20)";
    static void learnerDb(SQLiteDatabase db){
        db.execSQL("CREATE TABLE r29_model_checkpoint(owner TEXT PRIMARY KEY,state_hash TEXT NOT NULL)");
        // Start on the older schema without the lookup index.
        for(String ddl:AtomNetPublicationR31.DDL)if(!ddl.equals(TrainingSamplesR24.DDL))db.execSQL(ddl);
        db.execSQL("INSERT INTO r29_model_checkpoint VALUES(?,?)",new Object[]{OWNER,PRIOR});
        String seed=sha("first block");
        db.execSQL(ADD,manifest(seed,ACTIVE,sha("first state"),10));
        for(int i=0;i<10;i++)db.execSQL("INSERT INTO r31_atomnet_sample_stage VALUES(?,?,?,?,?,?,?,?)",
                new Object[]{seed,i,"202612230001",i+1,new byte[]{1,2},i%2,i,KEY});
        db.beginTransaction();
        try{AtomNetPublicationR31.ensureSchemaR31(db);db.setTransactionSuccessful();}
        finally{db.endTransaction();}
    }
    static boolean advance(SQLiteDatabase db,String id,String next,boolean reject)throws Exception{
        var stage=new ResearchWriteQueueR27.Batch();
        stage.guardBefore(tx->PRIOR.equals(AtomNetPublicationR31.currentStateHash(tx))?0:-1);
        stage.add(ADD,manifest(id,ACTIVE,next,0));
        var control=new ResearchWriteQueueR27.Batch();
        control.add("UPDATE r29_model_checkpoint SET state_hash=? WHERE owner=?",next,OWNER);
        control.add(MOVE,OWNER,id,ACTIVE,next,"fixture");
        control.add("UPDATE r31_atomnet_publication SET status='PUBLISHED',published_at=20 WHERE publication_id=?",id);
        TrainingSamplesR24.join(control,stage,id,next,tx->reject?-1:0);
        db.beginTransaction();
        try{
            if(control.before.call(db)<0)return false;
            run(db,control);
            if(control.after.call(db)<0)return false;
            db.setTransactionSuccessful();return true;
        }finally{db.endTransaction();}
    }
    private static int count(SQLiteDatabase db,String table){
        try(var c=db.rawQuery("SELECT count(*) FROM "+table,null)){assertTrue(c.moveToFirst());return c.getInt(0);}
    }
    @Test public void emptyManifestAndOptimizerHeadCommitTogetherOrNeither()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            learnerDb(db);
            String next=sha("training checkpoint");
            assertFalse(advance(db,PUB,next,true));
            assertEquals(PRIOR,AtomNetPublicationR31.currentStateHash(db));assertEquals(0,count(db,"r33_atomnet_progress_head"));
            assertEquals(1,count(db,"r31_atomnet_publication"));
            assertTrue(advance(db,PUB,next,false));
            assertEquals(next,AtomNetPublicationR31.currentStateHash(db));assertEquals(1,count(db,"r33_atomnet_progress_head"));
            assertEquals(2,count(db,"r31_atomnet_publication"));
            assertFalse(advance(db,sha("racing id"),sha("stale checkpoint"),false));
            assertEquals(next,AtomNetPublicationR31.currentStateHash(db));assertEquals(2,count(db,"r31_atomnet_publication"));
        }
    }
    @Test public void migratedDatasetReadsEveryPositionByIndexAndDefersOnlyActiveArchive()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            learnerDb(db);
            assertTrue(advance(db,PUB,sha("trained"),false));
            assertEquals(ACTIVE,TrainingSamplesR24.working(db));
            String sql=TrainingSamplesR24.PICK.substring(" UNION ALL ".length())+"0,5,9) ORDER BY 1";
            try(var c=db.rawQuery(sql,new String[]{ACTIVE})){
                for(int j:new int[]{0,5,9}){
                    assertTrue(c.moveToNext());assertEquals(j,c.getInt(0));assertEquals(j+1,c.getInt(2));assertEquals(KEY,c.getString(6));
                }
                assertFalse(c.moveToNext());
            }
            try(var c=db.rawQuery("EXPLAIN QUERY PLAN "+sql,new String[]{ACTIVE})){
                boolean indexed=false;
                while(c.moveToNext())indexed|=c.getString(3).contains(TrainingSamplesR24.INDEX);
                assertTrue(indexed);
            }
            assertTrue(attempt(db).isEmpty());
            String old=sha("retired run");
            db.execSQL(ADD,manifest(old,OLD,sha("old head"),1));
            db.execSQL("INSERT INTO r31_atomnet_sample_stage VALUES(?,0,'202612230001',1,?,0,1,?)",new Object[]{old,new byte[]{2},KEY});
            assertEquals(old,attempt(db));
            db.execSQL("UPDATE r33_atomnet_progress_head SET complete_issue='202612230001',effective_phase='ONLINE'");
            assertEquals("",TrainingSamplesR24.working(db));
            assertEquals(10+1,count(db,"r31_atomnet_sample_stage"));
        }
    }
    private static String attempt(SQLiteDatabase db)throws Exception{
        String[] seen={""};
        try{AtomNetSampleArchiveR324.maintenance(db,()->{throw new AssertionError("no file access");},
                (op,b,key)->{
                    assertEquals("ATOMNET_R325_ARCHIVE_ATTEMPT",op);
                    seen[0]=key.substring(0,64);
                    throw new java.io.InterruptedIOException("stop at claim");
                },100);}
        catch(java.io.InterruptedIOException end){assertEquals("stop at claim",end.getMessage());}
        return seen[0];
    }
    static String sha(String x){return StatsR27.sha256(x);}
    static final String PUB=sha("fixture publication"),PRIOR=sha("fixture parent"),KEY=sha("fixture input");
    static void run(SQLiteDatabase db,ResearchWriteQueueR27.Batch b){
        for(ResearchWriteQueueR27.Op op:b.ops)db.execSQL(op.sql,op.args);
    }
    public static void setUp(SQLiteDatabase db){setUp(db,false);}
    private static void setUp(SQLiteDatabase db,boolean pair){
        for(String sql:ModelSurfaceStoreR30.DDL)db.execSQL(sql);
        for(String sql:AtomNetPublicationR31.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r31_atomnet_publication(")
                ||sql.startsWith("CREATE TABLE IF NOT EXISTS r34_atomnet_optimizer_step("))db.execSQL(sql);
        RankedResultR24AndroidTest.fixture(db);
        for(String sql:ResearchSchemaR30R1.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r30r1_analysis_run(")
                ||sql.startsWith("CREATE TABLE IF NOT EXISTS r30r1_research_measure("))db.execSQL(sql);

        var sequence=ReplayDatasetR27.synthetic(512,3001,new int[0]);
        var observed=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<511;i++)observed.add(new ReplayDatasetR27.Row(RankedResultR24AndroidTest.issue(i),
                RankedResultR24AndroidTest.ordinal(i),sequence.draws[i]));
        String issue=RankedResultR24AndroidTest.issue(511);
        ReplayDatasetR27 d=ReplayDatasetR27.of(observed).append(new ReplayDatasetR27.Row(
                "PLACEHOLDER",RankedResultR24AndroidTest.ordinal(511),new int[]{1,2,3,4,5,6,7,8,9,10}));
        int row=d.size()-1;long through=d.ordinals[row-1],target=d.ordinals[row];
        AtomNetSessionR30 state=new AtomNetSessionR30(d.datasetHash,String.valueOf(d.issues[row-1]),through,12,300,100,32);
        AtomNetR27 network=state.trainer.net;
        double[][] x=new double[10][];
        int[] hits=new int[10],numbers=new int[10];
        for(int i=0;i<10;i++){
            x[i]=AtomNetR27.positionedInput(new double[]{.4*i,.13},i+1);
            hits[i]=i%3==0?1:0;numbers[i]=i;
        }
        network.trainBatch(x,hits,numbers,.001,new StatsR27.SplitMix(42));
        AtomNetR27.OptimizerStep step=network.lastStep();
        assertNotNull(step);assertNotEquals(step.parametersBefore,step.parametersAfter);
        byte[] weights=network.encode();
        ModelSurfaceProviderR30.FrozenModelRef model=new ModelSurfaceProviderR30.FrozenModelRef(weights,through,900);
        String stateHash=sha("controlled state");
        db.execSQL("INSERT INTO r31_atomnet_publication VALUES(?,?,?,?,?,?,?, ?,?,?,900,?,0,0,0,0,?,NULL,NULL,'PUBLISHED',900,1000)",
                new Object[]{PUB,AtomNetPublicationR31.VERSION,AtomNetSessionR30.OWNER,d.datasetHash,PRIOR,stateHash,
                        new byte[]{1},model.modelHash,model.weightsHash,weights,through,KEY});
        db.execSQL("INSERT INTO r34_atomnet_optimizer_step VALUES(?,?,?,?,?,?,?,?,?,?,?,?,950)",
                new Object[]{PUB,PRIOR,stateHash,d.datasetHash,SplitR27.TRAIN,KEY,step.inputHash,step.adamStep,
                        step.batchSize,step.gradientNorm,step.parameterChange,step.batchLoss});
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        ResearchProvenanceGraphR30R1.optimizerParametersR342(b,state,step,PUB,PRIOR,stateHash,SplitR27.TRAIN,KEY,step.inputHash,950);
        ModelSurfaceStoreR30.Prepared prepared=new ModelSurfaceStoreR30.Prepared();
        String history=ModelSurfaceProviderR30.historyHash(d,row);
        long deadline=System.currentTimeMillis()+60000;
        for(int p=1;p<=10;p++){
            ModelSurfaceProviderR30.Pit pit=new ModelSurfaceProviderR30.Pit(target,through,p,history,x[p-1],1100,1200,1250,deadline);
            ModelSurfaceProviderR30.Surface s=ModelSurfaceProviderR30.predict(pit,model);
            prepared.rows.put(ModelSurfaceProviderR30.key(row,p),s);
        }
        prepared.models.put(model.modelHash,model);
        FeatureCacheR27 cache=new FeatureCacheR27(d);prepared.bind(cache);
        PolicySpecR27 seed=NullPipelineSimulationR30.neutralSeed();
        var scoresForOne=PolicyAstR27.leaf("model_surface",1);
        var input=pair?PolicyAstR27.op("add",scoresForOne,PolicyAstR27.leaf("model_surface",9)):scoresForOne;
        PolicySpecR27 spec=seed.withAst(PolicyAstR27.op("zscore",input),seed.meta);
        var owner=new LiveShadowsR27.Shadow();
        owner.id=spec.policyHash();owner.spec=spec;owner.tau=1;
        db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at,base_policy)"+
                " VALUES(?,?,1.0,?,0,'OBSERVE','fixture',1,1,?)",new Object[]{owner.id,spec.fullJson(),new byte[80],owner.id});
        double[] scores=ReplayEvaluatorR27.predictNext(spec,cache,owner.tau);
        assertTrue(Double.isFinite(scores[0]));
        LiveShadowsR27.addOriginalR24(b,owner,target,issue,deadline,true,Arrays.copyOf(scores,10),
                (int)scores[10]+1,(int)scores[11]+1,(int)scores[12]+1,(int)scores[13],"FROZEN",null);
        ModelSurfaceStoreR30.calls(b,spec.policyHash(),spec,target,cache,prepared,true,null);
        int n=b.ops.size();
        ModelSurfaceStoreR30.calls(b,spec.policyHash(),spec,target,cache,prepared,true,null);
        assertEquals("second policy call cannot duplicate the ten surfaces",n+(pair?2:1),b.ops.size());
        try{
            RankedResultR24AndroidTest.commit(db,b,true);
            // Only the real settlement reader sees the held-out row.
            Thread.sleep(2);
            long opened=System.currentTimeMillis();
            int[] draw=sequence.draws[511];
            db.execSQL("INSERT INTO draws VALUES(?,0,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                    issue,draw[0],draw[1],draw[2],draw[3],draw[4],draw[5],draw[6],draw[7],draw[8],draw[9],opened,opened});
            long[] settled={0};
            for(var chunk:LiveShadowsR27.settleOutcomeChunksR31(db,target,settled,1))
                RankedResultR24AndroidTest.commit(db,chunk,true);
            assertEquals(1L,settled[0]);
            assertEquals(1,RankedResultR24AndroidTest.count(db,"SELECT count(*) FROM r27_chart_cache"));
        }catch(Exception failure){throw new AssertionError(failure);}
        finally{cache.close();}
    }
    static Map<String,Object> firstPage(SQLiteDatabase db,String filter){
        return new OriginalResearchR24.Reader(db,"R14",filter,8).read(0);
    }
    static Map<?,?> source(SQLiteDatabase db){return ExactGraphR24AndroidTest.first(firstPage(db,""));}
    @Test public void trainingWeightsAllPositionsAndOnlyTheActualLiveCallAreLinked(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setUp(db);
            long start=ExactGraphR24AndroidTest.count(db);db.execSQL("PRAGMA query_only=ON");
            Map<String,Object> f=firstPage(db,"");assertEquals(1L,f.get("totalRows"));assertEquals(1L,f.get("callAttempts"));
            Map<?,?> r=ExactGraphR24AndroidTest.first(f);
            assertEquals(r.toString(),true,r.get("fullChain"));
            assertEquals(10,r.get("positionCount"));assertEquals(1,r.get("requiredCount"));
            assertEquals(10,((Map<?,?>)r.get("surfaceHashes")).size());assertEquals(1L,r.get("adamStep"));
            assertEquals(RankedResultR24AndroidTest.count(db,"SELECT (d.n1 IN(f.n1,f.n2,f.n3)) FROM draws d JOIN "+
                    "r27_live_frozen f ON f.target_issue=d.issue"),((Number)r.get("shadowHit")).longValue());assertNull(f.get("formalSettlement"));
            assertEquals(5,((List<?>)f.get("edges")).size());
            assertEquals(1L,firstPage(db,"step/"+PUB).get("totalRows"));
            assertEquals("EMPTY",firstPage(db,"foreign").get("status"));
            assertEquals(start,ExactGraphR24AndroidTest.count(db));
        }
    }
    @Test public void totalsReopenAllCallsBeyondTheGraphWithRetryIsolationAndCancellation(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setUp(db);
            String before=ResearchObservatoryR30R1.sourceWatermarkR335(db,"R14");
            for(int i=0;i<17;i++)for(int k=0;k<2;k++){
                db.execSQL("INSERT INTO r30_model_call VALUES(?,?,NULL,?,1,'BLOCKED','NO_FROZEN_MODEL',NULL,1,?,NULL)",
                        new Object[]{"trial"+i+"-"+k,sha("policy"+i),21000000L+i,k+1});
            }
            assertNotEquals(before,ResearchObservatoryR30R1.sourceWatermarkR335(db,"R14"));
            db.execSQL("PRAGMA query_only=ON");
            OriginalResearchR24.Reader reader=new OriginalResearchR24.Reader(db,"R14","",8);
            assertEquals(18L,reader.read(0).get("totalRows"));
            assertEquals(2,reader.read(2).get("pageRows"));
            assertThrows(java.util.concurrent.CancellationException.class,()->reader.checkCalls(()->false));
            Map<String,Object> census=reader.checkCalls(()->true);
            assertEquals(35L,census.get("attempts"));assertEquals(18L,census.get("totalRows"));
            assertEquals(1L,census.get("reopened"));assertEquals(1L,census.get("fullChain"));
            assertEquals("NO_MATCHED_CALL",census.get("firstMissing"));
            db.execSQL("PRAGMA query_only=OFF");db.execSQL("DELETE FROM r30_model_surface WHERE position=9");
            assertThrows(OriginalResearchR24.Changed.class,()->reader.checkCalls(()->true));
        }
    }
    @Test public void twoIndependentCallsAndTheOriginalDrawMustSurviveReopening()throws Exception{
        var file=ResearchDutyR24AndroidTest.file();
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){setUp(db,true);}
            String receipt;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var row=source(db);
                assertEquals(true,row.get("fullChain"));
                assertEquals(2,row.get("requiredCount"));
                receipt=(String)row.get("shadowReceipt");assertTrue(receipt.matches("[a-f0-9]{64}"));
                assertEquals(2L,new OriginalResearchR24.Reader(db,"R14","",8).checkCalls(()->true).get("fullChain"));
                db.execSQL("DELETE FROM draws");
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                // Retention can remove the hot draw. Its sealed result must agree.
                assertEquals(receipt,source(db).get("shadowReceipt"));
                db.execSQL("DELETE FROM r30_model_call WHERE position=9");
                db.execSQL("UPDATE r30_model_call SET required_count=1");
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var row=source(db);
                assertEquals(false,row.get("fullChain"));
                assertEquals("MODEL_CALL_SET_MISMATCH",row.get("firstMissing"));
                assertNull(row.get("shadowHit"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void aReportedSecondCallCannotDisappearFromAFullChain(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setUp(db);
            assertEquals(true,source(db).get("fullChain"));
            db.execSQL("UPDATE r30_model_call SET required_count=2");
            assertEquals("missing second call",false,source(db).get("fullChain"));
            assertEquals(0L,new OriginalResearchR24.Reader(db,"R14","",8).checkCalls(()->true).get("fullChain"));
        }
    }
    @Test public void invalidFrozenProbabilitiesCannotSupplyShadowEvidence(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setUp(db);
            assertThrows(android.database.sqlite.SQLiteException.class,()->
                    db.execSQL("UPDATE r27_live_frozen SET probabilities=zeroblob(80)"));
            // Simulate a damaged detached copy. The main trigger remains active.
            db.execSQL("CREATE TEMP TABLE r27_live_frozen AS SELECT * FROM main.r27_live_frozen");
            db.execSQL("UPDATE temp.r27_live_frozen SET probabilities=zeroblob(80)");
            assertEquals("invalid probability mass",false,source(db).get("fullChain"));
            assertNull(source(db).get("shadowHit"));
        }
    }
    @Test public void missingOrCrossBoundPositionPublisherWeightAndClockAreNeverFull(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setUp(db);
            db.execSQL("CREATE TEMP TABLE r27_live_frozen AS SELECT * FROM main.r27_live_frozen");
            String surface="UPDATE r30_model_surface SET ";
            for(String sql:Arrays.asList("DELETE FROM r30_model_surface WHERE position=10",
                    surface+"history_hash='other' WHERE position=2",surface+"probabilities=zeroblob(80) WHERE position=4",
                    surface+"probability_hash='different' WHERE position=1",surface+"trained_through_ordinal=target_ordinal",
                    "UPDATE r30_model_artifact SET feature_abi='other'","UPDATE r30_model_artifact SET weights=zeroblob(40)",
                    "UPDATE r31_atomnet_publication SET weights_hash='stale'","UPDATE r31_atomnet_publication SET state_hash='different'",
                    "UPDATE r34_atomnet_optimizer_step SET parameter_change=parameter_change+1",
                    "DELETE FROM r30r1_research_measure","UPDATE r27_live_frozen SET frozen_at=frozen_at-1",
                    "UPDATE r30_model_call SET position=2","UPDATE r27_live_frozen SET n1=n2",
                    "UPDATE r27_live_frozen SET hit=1-hit","UPDATE r27_live_frozen SET position=11",
                    "UPDATE r27_live_frozen SET target_issue='202610020001'",
                    "UPDATE r27_live_frozen SET settled_at=frozen_at",
                    "UPDATE r30_model_call SET frozen_at=frozen_at+0.5",
                    "UPDATE r30_model_surface SET deadline_at=deadline_at+1 WHERE position=4",
                    "UPDATE r27_live_shadow SET spec_json='{}'",
                    "UPDATE draws SET dirty=1")){
                db.beginTransaction();
                try{
                    db.execSQL(sql);
                    Map<?,?> r=source(db);assertEquals(sql,false,r.get("fullChain"));assertNotNull(sql,r.get("firstMissing"));
                }finally{db.endTransaction();}
            }
            assertEquals(true,source(db).get("fullChain"));
        }
    }
}
