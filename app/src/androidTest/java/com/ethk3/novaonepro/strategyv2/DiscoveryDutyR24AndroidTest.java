package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.DiscoveryDutyR24.*;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Isolated scheduling fixtures. Freeze and arrival are separated
 * explicitly. Only the ordinary R27 observer settlement is exercised. */
@RunWith(AndroidJUnit4.class)
@SuppressWarnings("unchecked")
public class DiscoveryDutyR24AndroidTest {
    private static void setup(SQLiteDatabase db){
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String sql:QualificationInboxR29.DDL)db.execSQL(sql);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER,n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,"
                +"n5 INTEGER,n6 INTEGER,n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER)");
        install(db);install(db);
    }
    private static PolicySpecR27 policy(int source){
        return calibrated(executable(op("max",op("zscore",leaf("gap",1)),
                op("zscore",leaf("renewal_odds",source))),1,0,0,"Observer exercise"),1,.08);
    }
    private static ReplayDatasetR27 data(){
        long now=System.currentTimeMillis();
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        StatsR27.SplitMix r=new StatsR27.SplitMix(598082L);
        int boundary=SplitR27.of(ObserverResidualR24AndroidTest.stream(),null).trainTo-128;
        for(int i=0;i<1200;i++){
            long open=now+(i-boundary+20)*60000L;
            rows.add(new ReplayDatasetR27.Row(String.format(Locale.ROOT,"20200101%04d",i+1),i+1,
                    ReplayDatasetR27.randomPermutation(r),open,open+1,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    private static PolicySpecR27 enroll(SQLiteDatabase db,int branch)throws Exception{
        // Independent planted controls. Obtain both receipts through the
        // same generation, comparison and halving path as RuntimeR27.
        ReplayDatasetR27 d=InductionLedgerR24AndroidTest.planted(branch);
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
        cfg.births=8;cfg.minPerFamily=0;cfg.expertShare=0;cfg.nullControl=false;
        StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink(
                InductionLedgerR24AndroidTest.OWNER,d.issues[d.size()-1]);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);
            EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,sink,()->777L)){
            for(int stage=1;stage<=5;stage++){
                assertEquals(stage,loop.step);
                loop.step();
            }
            Map<String,Object> snapshot=InductionLedgerR24AndroidTest.asMap(JsonR27.parse(loop.snapshot()));
            Map<String,Object> stats=InductionLedgerR24AndroidTest.asMap(snapshot.get("genStats"));
            Map<String,Object> record=InductionLedgerR24AndroidTest.asMap(stats.get(InductionLedgerR24.KEY));
            assertEquals("RESEARCH_SURVIVOR",record.get("result"));
            assertEquals(1,((Number)record.get("axis")).intValue());
            assertEquals(0,((Number)record.get("cursor")).longValue());
            assertEquals("CLEARED",InductionLedgerR24AndroidTest.asMap(record.get("paired"))
                    .get(DescriptorChallengeR24.POPULATION));
            ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
            loop.registerResearchSurvivorsR24(b);
            assertEquals(1,b.ops.size());
            apply(db,b);
            for(EvolutionLoopR27.Member m:loop.population)if(m.hash().equals(record.get("candidate"))){
                assertEquals(record.get("feedback"),value(db,"SELECT origin FROM "+TABLE+" WHERE policy='"+m.hash()+"'"));
                return m.spec;
            }
            throw new AssertionError("missing admitted program");
        }
    }
    @Test public void summaryOnlyCannotEnrollEvenWithFeedbackSeal()throws Exception{
        PolicySpecR27 p=policy(3);
        for(String version:new String[]{null,"","R24_SYMBOLIC_INDUCTION_9","R24_SYMBOLIC_INDUCTION_101",VERSION}){
            Map<String,Object> pair=new LinkedHashMap<>();pair.put("retained",true);pair.put("decision","DEVELOPMENT_GAIN");
            Map<String,Object> record=new LinkedHashMap<>();record.put("axis",1);record.put("axisOffset",0);
            record.put("candidate",p.policyHash());record.put("role","EXPOSED_DEVELOPMENT");
            record.put("result","RESEARCH_SURVIVOR");record.put("cursor",0);
            record.put("paired",pair);record.put("retained",true);
            if(version!=null){
                Map<String,Object> fit=new LinkedHashMap<>();
                if(!version.isEmpty())fit.put("version",version);
                record.put("fit",fit);record.put("excludeNext",0);pair.put("state","BORN");
            }
            record.put("feedback",StatsR27.sha256(JsonR27.write(record)));
            ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
            assertThrows(IllegalStateException.class,()->register(b,record));
            assertTrue(b.isEmpty());
        }
    }
    private static void seed(SQLiteDatabase db,ReplayDatasetR27 d,String observer,int t){
        // Deliberate miss, to make the expected direction unambiguous.
        int y=d.draws[t][0];int[] k={y%10,(y+1)%10,(y+2)%10};Arrays.sort(k);
        double[] p=new double[10];Arrays.fill(p,.1/7);for(int j:k)p[j]=.3;
        db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,1,'FROZEN',?,?,-1,0)",
                new Object[]{observer,d.ordinals[t],d.issues[t],1,StoreR27.pack(p),k[0]+1,k[1]+1,k[2]+1,
                        d.openTimeR31[t]-6000,d.openTimeR31[t]});
    }
    private static void reveal(SQLiteDatabase db,ReplayDatasetR27 d,int t){
        Object[] row=new Object[11];row[0]=d.issues[t];
        for(int j=0;j<10;j++)row[j+1]=d.draws[t][j];
        db.execSQL("INSERT INTO draws VALUES(?,0,?,?,?,?,?,?,?,?,?,?)",row);
    }
    private static InductionLedgerR24 priorSearches(EvalContextR27 c,int turns){
        InductionLedgerR24 owner=new InductionLedgerR24();
        for(int i=0;i<turns;i++){
            CreationBudgetR31 b=new CreationBudgetR31(27,1L<<40,1L<<32);
            PolicySpecR27 candidate=owner.reserve(c,i,8,6,b);
            List<EvolutionLoopR27.Pending> list=new ArrayList<>();
            if(candidate!=null){
                EvolutionLoopR27.Pending entry=new EvolutionLoopR27.Pending();
                entry.spec=candidate;
                BirthGateR27.Verdict vote=new BirthGateR27(c.cache,c.split.trainTo).checkCandidate(candidate);
                entry.state=vote.ok?"BORN":"REJECTED";entry.reason=vote.detail;
                if(vote.ok)entry.trace=c.selectTrace(candidate,c.temperature(candidate));
                list.add(entry);
            }
            owner.measure(c,i,list,b,null);
            Map<String,Object> record=owner.finish(list,Collections.emptyList());
            assertEquals(i,((Number)record.get("cursor")).intValue());
        }
        return InductionLedgerR24.restore(JsonR27.parse(JsonR27.write(owner.snapshot())));
    }
    @Test public void settlementSurvivesInterveningDiscoveryAndAStalePublicationCannotConsumeIt()throws Exception{
        File f=ResearchDutyR24AndroidTest.file();
        ReplayDatasetR27 d=data();PolicySpecR27 p,alternate;
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            int[] sample=sample(c);
            int last=sample[sample.length*2/3-1]-50;
            assertTrue(d.knownAtR31[last]<System.currentTimeMillis());
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                setup(db);
                PolicySpecR27 first=enroll(db,2),second=enroll(db,1);
                int order=first.policyHash().compareTo(second.policyHash());
                assertNotEquals(0,order);
                p=order<0?first:second;alternate=order<0?second:first;
                String id=RuntimeR27.observerId(p.policyHash());
                assertEquals("2",value(db,"SELECT count(*) FROM "+TABLE));
                db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,"
                                +"promoted_at,updated_at,base_policy) VALUES(?,?,?,?,0,?,'LEFT_EXPLORATION_G5',1,1,?)",
                        new Object[]{id,p.fullJson(),p.temperature,StoreR27.pack(new double[10]),RuntimeR27.OBSERVE_RETIRED,p.policyHash()});
                for(int t=last-41;t<=last;t++)seed(db,d,id,t);
                assertTrue(LiveShadowsR27.settleOutcomeChunksR31(db,d.ordinals[last],new long[1],12).isEmpty());
                for(int t=last-41;t<=last;t++)reveal(db,d,t);
                long[] done={0};
                List<ResearchWriteQueueR27.Batch> chunks=LiveShadowsR27.settleOutcomeChunksR31(db,d.ordinals[last],done,12);
                assertEquals(4,chunks.size());assertEquals(42,done[0]);
                for(ResearchWriteQueueR27.Batch b:chunks)apply(db,b);
                assertEquals("42",value(db,"SELECT count(*) FROM r27_live_frozen WHERE hit=0 AND settled_at>0"));
                assertTrue(LiveShadowsR27.settleOutcomeChunksR31(db,d.ordinals[last],new long[1],12).isEmpty());
                assertEquals("0",value(db,"SELECT count(*) FROM r29_qual_receipt"));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                DiscoveryDutyR24 prior=oldest(db,1,0);
                assertEquals(p.policyHash(),prior.base);
                assertNull(prior.read(db,c,0));
                db.execSQL("UPDATE r27_live_shadow SET temperature=?",new Object[]{p.temperature+.1});
                assertEquals("NO_RESEARCH_ONLY_OWNER",prior.read(db,c,20).audit.get("state"));
                db.execSQL("UPDATE r27_live_shadow SET temperature=?",new Object[]{p.temperature});
                ObserverResidualR24 result=prior.read(db,c,20);
                assertEquals(result.audit.toString(),"INVESTIGATE_MISSES",result.audit.get("state"));
                InductionLedgerR24 nextSearch=priorSearches(c,20);
                nextSearch.readObserver(db,c);
                nextSearch.reserve(c,20,8,6,new CreationBudgetR31(27,1L<<40,1L<<32));
                Map<String,Object> plan=(Map<String,Object>)nextSearch.snapshot().get("trial");
                assertEquals((long)20,((Number)plan.get("cursor")).longValue());
                assertEquals(result.input(),plan.get("readback"));
                assertTrue(plan.containsKey("lagChanged")&&plan.containsKey("priorChanged"));
                assertTrue((Boolean)plan.get("lagChanged")||(Boolean)plan.get("priorChanged"));
                Map<String,Object> fit=(Map<String,Object>)plan.get("fit");
                assertEquals(plan.get("preferredLag"),fit.get("primaryLag"));
                ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
                nextSearch.bind(b);
                for(ResearchWriteQueueR27.Op op:b.ops)
                    new EvolutionPublicationSqlR31.Shape(db,op.sql,Collections.singletonList(op));
                db.execSQL("UPDATE r27_live_frozen SET hit=1 WHERE target_ordinal=?",new Object[]{d.ordinals[last]});
                assertThrows(ResearchStoreR30R1.StaleResearch.class,()->apply(db,b));
                assertEquals("0",value(db,"SELECT count(*) FROM "+EFFECT));
                db.execSQL("UPDATE r27_live_frozen SET hit=0");
                apply(db,b);
                assertThrows(ResearchStoreR30R1.StaleResearch.class,()->apply(db,b));
                DiscoveryDutyR24 next=oldest(db,1,0);
                assertEquals(alternate.policyHash(),next.base);
                ObserverResidualR24 wait=next.read(db,c,30);
                assertEquals("NO_EXPLORATION_SEAT",wait.audit.get("roster"));
                assertEquals(plan.get("plan"),value(db,"SELECT next_plan FROM "+EFFECT));
                assertEquals((Boolean)plan.get("lagChanged")?"1":"0",value(db,"SELECT changed_lag FROM "+EFFECT));
                assertEquals((Boolean)plan.get("priorChanged")?"1":"0",value(db,"SELECT changed_prior FROM "+EFFECT));
                System.out.println("R24_FEEDBACK_PURPOSE_TEST_ONLY alignedRows=42 stage=TRAIN previous="+
                        fit.get("unassistedLag")+" actual="+fit.get("primaryLag")+" revisedPrior="+plan.get("priorChanged")
                        +" status="+fit.get("result"));
                ResearchWriteQueueR27.Batch turn=new ResearchWriteQueueR27.Batch();
                Map<String,Object> empty=new LinkedHashMap<>();
                empty.put("axis",1);empty.put("axisOffset",0);empty.put("cursor",30);
                empty.put("plan",StatsR27.sha256(JsonR27.write(empty)));
                next.consume(turn,wait,empty);apply(db,turn);
                assertEquals("ALREADY_READ",oldest(db,1,0).read(db,c,40).audit.get("state"));
                assertEquals("1",value(db,"SELECT count(*) FROM "+EFFECT));
                assertEquals("0",value(db,"SELECT count(*) FROM r27_eprocess"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
