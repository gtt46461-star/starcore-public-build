package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.BuildConfig;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.single;

@RunWith(AndroidJUnit4.class)
public class PruneLinkR24AndroidTest {
    static final String OWNER="CONTROLLED_R06_SELECT";
    static PolicySpecR27 parent(){
        Node n=op("mix",.1,op("zscore",leaf("cross",2,1)),op("zscore",leaf("freq",7,32)));
        return new PolicySpecR27(n,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                IdeaFamilyR27.meta("I09","TEST",1,1,"controlled harm"));
    }
    private static void write(SQLiteDatabase db,ResearchWriteQueueR27.Batch batch,boolean commit)throws Exception{
        db.beginTransaction();
        try{
            ResearchWriteQueueR27.execute(db,batch,"R24_COMPONENT_ARM");
            if(commit)db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    private static String count(SQLiteDatabase db,String table){
        return AtomLedgerR24AndroidTest.count(db,table);
    }
    static long total(SQLiteDatabase db){
        Map<?,?> report=ReportResearchConsumptionR343.read(db,true);
        if(!"READ_OK".equals(report.get("status")))throw new AssertionError(report.toString());
        return ((Number)((Map<?,?>)report.get("exactValidatedReceiptsByView")).get("R06")).longValue();
    }
    private static String details(SQLiteDatabase db,String run){
        try(Cursor q=db.rawQuery("SELECT r.contract_hash,r.dataset_hash,c.payload_json FROM r30r1_analysis_run r "+
                "JOIN r30r1_chart_cache c ON r.run_id=c.run_id WHERE c.view_id='R06' AND r.run_id=?",new String[]{run})){
            assertTrue(q.moveToFirst());
            return PruneLinkR24.details(db,run,q.getString(0),q.getString(1),PruneLinkR24.decode(q.getString(2)));
        }
    }
    @Test public void originalHarmfulArmRestartsGateAndReopensOneConsumption()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 d;PolicySpecR27 p=parent();String proposal,child,run;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                d=PinColdR24AndroidTest.create(db,3200,false,true);
                FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
                for(String sql:SchemaR27.DDL)db.execSQL(sql);
                for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
                db.execSQL(BehaviorSignatureR30.DDL);FormulaCatalogR24.install(db);DiscoveryDutyR24.install(db);
                db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,1,"",d.datasetHash,"ACTIVE","CONTROL",1,1});
                try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                    long rev=ResearchInputPinR30R1.revision(db,d.datasetHash);
                    ResearchContractR30R1 contract=new ResearchContractR30R1(d.datasetHash,p.policyHash(),
                            FrozenConfirmationR30.currentSemantics(),BuildConfig.SOURCE_COMMIT_R26,StatsR27.sha256(OWNER),
                            ResearchContractR30R1.Role.SELECT,d.ordinals[ctx.split.selectFrom],d.ordinals[ctx.split.selectTo-1],2,rev);
                    for(PairedReplayRunnerR30R1.Protocol kind:PairedReplayRunnerR30R1.Protocol.values()){
                        PairedReplayRunnerR30R1 r=new PairedReplayRunnerR30R1(contract,p,"root/1",ctx,1,2,64,kind);
                        while(!r.complete())r.advance(ctx,79);
                        if(kind==PairedReplayRunnerR30R1.Protocol.MASK_FROZEN){
                            try{ResearchStoreR30R1.paired(r,42);fail();}catch(IllegalArgumentException e){assertTrue(e.getMessage().contains("MASK"));}
                            continue;
                        }
                        assertTrue(r.gain().estimate().upper95<0);
                        ResearchWriteQueueR27.Batch batch=ResearchStoreR30R1.paired(r,System.currentTimeMillis());
                        apply(db,batch);apply(db,batch);
                    }
                }
                assertEquals("1",count(db,"r30r1_research_measure WHERE kind='ATOM_PAIRED_GAIN'"));
                assertEquals("1",count(db,"r30r1_research_measure WHERE kind='COMPONENT_VIEW_LINK' AND evaluated_calendar_issues=0"));
                assertEquals("0",count(db,"r30r1_consume"));assertEquals(0,total(db));
            }
            EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
            cfg.births=4;cfg.minPerFamily=0;cfg.i00PerGeneration=0;cfg.expertShare=cfg.fusionShare=cfg.crossoverShare=0;
            String snapshot;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);
                FeatureCacheR27 cache=new FeatureCacheR27(d);
                EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,new StoreR27.EvolutionSink(OWNER,""),()->0L)){
                loop.generation=7;loop.stepDataset();
                String damaged=StatsR27.sha256("CORRUPT_BEFORE_FIRST");
                db.execSQL("INSERT INTO r30r1_proposal SELECT ?,run_id,parent_hash,kind,'{}',payload_hash,state,reason,0 FROM r30r1_proposal LIMIT 1",
                        new Object[]{damaged});
                ResearchWriteQueueR27.Batch quarantine=new ResearchWriteQueueR27.Batch();
                loop.directedResearch=ResearchStoreR30R1.ready(db,loop.context(),7,1,quarantine);
                assertEquals("READY",single(db,"SELECT state FROM r30r1_proposal WHERE proposal_id=?",damaged));
                apply(db,quarantine);
                assertEquals("REJECTED",single(db,"SELECT state FROM r30r1_proposal WHERE proposal_id=?",damaged));
                assertEquals(0,total(db));
                assertEquals(1,loop.directedResearch.size());
                ResearchStoreR30R1.Ready ready=loop.directedResearch.get(0);
                proposal=ready.proposal;child=ready.child.policyHash();
                run=single(db,"SELECT run_id FROM r30r1_proposal WHERE proposal_id=?",proposal);
                assertTrue(details(db,run).contains("尚无已验证"));
                assertNotNull(run);assertEquals(p.ast.kids[0],ready.child.ast);
                loop.stepBirth();loop.step=3;snapshot=loop.snapshot();
                assertTrue(snapshot.contains(PruneLinkR24.KEY));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null);FeatureCacheR27 cache=new FeatureCacheR27(d)){
                StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink(OWNER,"");
                try(EvolutionLoopR27 loop=EvolutionLoopR27.restore(snapshot,cfg,cache,sink,()->0L)){
                    loop.revalidateResearchAdmissions(db);loop.stepGate();loop.commitResearchAdmissions(sink.batch,System.currentTimeMillis());
                    write(db,sink.batch,false);
                    assertEquals("0",count(db,"r30r1_consume"));
                    assertNull(single(db,"SELECT state FROM r27_policy WHERE policy_hash=?",child));
                    write(db,sink.batch,true);
                    assertEquals("BORN",single(db,"SELECT state FROM r27_policy WHERE policy_hash=?",child));
                    assertEquals("CONSUMED",single(db,"SELECT state FROM r30r1_proposal WHERE proposal_id=?",proposal));
                    try{write(db,sink.batch,true);fail();}catch(RuntimeException expected){}
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals("1",count(db,"r30r1_consume"));assertEquals(1,total(db));
                String note=details(db,run);
                assertTrue(note,note.contains("已核对出生记录")&&note.contains("暂无")&&note.contains(child)&&note.contains("root/1"));
                db.execSQL("INSERT INTO r27_replay_score VALUES(?,?,'H_TRAIN',320,120,75,null,null,null,null,3,0.17,0.01,0,42)",
                        new Object[]{child,d.datasetHash});
                assertTrue(details(db,run).contains("命中 75 / 120"));
                String original=AtomWindowR24.page(db,true,false,run,0,null,null).body;
                assertTrue(original,original.contains("配对期数")&&original.contains("命中 75 / 120")&&original.contains(child));
                for(String attack:Arrays.asList(
                    "UPDATE r27_policy SET spec_json='{}' WHERE policy_hash='"+p.policyHash()+"'",
                    "UPDATE r30r1_research_measure SET lower95=lower95-0.01 WHERE kind='ATOM_PAIRED_GAIN'",
                    "UPDATE r30r1_research_measure SET evaluated_calendar_issues=evaluated_calendar_issues+1 WHERE kind='ATOM_PAIRED_GAIN'",
                    "UPDATE r30r1_research_measure SET measure_key='wrong' WHERE kind='COMPONENT_VIEW_LINK'",
                    "UPDATE r30r1_research_measure SET block_id='MASK_FROZEN' WHERE kind='COMPONENT_VIEW_LINK'",
                    "UPDATE r30r1_research_measure SET measure_key='root/0' WHERE kind='ATOM_PAIRED_GAIN'",
                    "UPDATE r30r1_research_measure SET upper95=0 WHERE kind='ATOM_PAIRED_GAIN'",
                    "UPDATE r30r1_research_measure SET parent_hash='wrong' WHERE kind='ATOM_PAIRED_GAIN'",
                    "UPDATE r30r1_research_measure SET payload_json=payload_json||' ' WHERE kind='ATOM_PAIRED_GAIN'",
                    "UPDATE r30r1_analysis_run SET summary_json=summary_json||' ' WHERE run_id='"+run+"'")){
                    db.beginTransaction();
                    try{
                        db.execSQL(attack);
                        assertEquals(attack,"INVALID_OR_UNVALIDATED_RECEIPTS_PRESENT",ReportResearchConsumptionR343.read(db,true).get("status"));
                    }finally{db.endTransaction();}
                }
                assertEquals(1,total(db));
                System.out.println("R06 CONTROLLED SELECT PRUNE parent="+p.policyHash()+" run="+run+" child="+child+" proposal="+proposal);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
