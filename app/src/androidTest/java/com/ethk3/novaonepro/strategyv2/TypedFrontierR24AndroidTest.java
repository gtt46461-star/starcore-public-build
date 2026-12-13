package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.strategyv2.TypedFrontierR24.*;
import static org.junit.Assert.*;

/** Disposable data. Drives the real pin guards, transfer compiler, generation and
 * admission batches. Explicitly injected gate outcomes are never field receipts. */
@RunWith(AndroidJUnit4.class)
public final class TypedFrontierR24AndroidTest {
    private static final String CATALOG=AtomPublicationStoreR31.RULES_R342;
    private static final String USES=AtomPublicationStoreR31.RULE_USES_R342;
    static String h(String seed){return StatsR27.sha256(seed);}
    static String scalar(SQLiteDatabase db,String sql,String... args){
        try(Cursor c=db.rawQuery(sql,args)){assertTrue(sql,c.moveToFirst());return c.getString(0);}
    }
    static PolicySpecR27 policy(String ast){
        return new PolicySpecR27(PolicyAstR27.parse(ast),1,PolicySpecR27.Rule.QUANTILE,0,.15,1,true,.01,.01,
                new PolicySpecR27.Meta("I09","TEST",Collections.emptyList(),1,42,"test"));
    }
    static void pin(SQLiteDatabase db,String dataset,long from,long through){
        db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?,'SYNTHETIC',?,1,?,?,?,'INPUT_DATASET_PINNED','{}',?)",
                new Object[]{h("pin:"+dataset),dataset,h("fixture"),COMMIT,from,through,h("{}"),System.currentTimeMillis()});
        assertEquals(1,ResearchInputPinR30R1.admittedRevisionR341(db,dataset));
    }
    static TypedGenerationRuleR342 insert(SQLiteDatabase db,int i,long at,boolean pinned){
        TypedGenerationRuleR342 r=TypedGenerationRuleR342.induct(
                policy("(sub (zscore (freq 1 8)) (sub (zscore (trans1)) (zscore (gap 1))))"),h("a"),
                policy("(sub (zscore (freqnb 1 32)) (sub (zscore (trans2)) (zscore (gaprank 1))))"),h("b"),
                h("fixture donor "+i),1,1,100,FrozenConfirmationR30.currentSemantics());
        if(pinned)pin(db,r.dataset,1,100);
        db.execSQL("INSERT INTO "+CATALOG+" VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{
                r.ruleId,r.shapeHash,r.dataset,r.revision,r.abi,r.from,r.through,r.encodeCanonical(),at});
        return r;
    }
    static final class Store implements AutoCloseable {
        SQLiteDatabase db;
        final File file;
        final EvalContextR27 e;
        final String target;
        final long from,through;
        Store()throws Exception{
            android.content.Context app=ApplicationProvider.getApplicationContext();
            file=File.createTempFile("r24-transfer-",".db",app.getCacheDir());
            ReplayDatasetR27 d=ReplayDatasetR27.synthetic(1800,341,null);
            e=new EvalContextR27(new FeatureCacheR27(d),SplitR27.of(d,null),null);
            target=d.datasetHash;from=d.ordinals[e.split.trainFrom];through=d.ordinals[e.split.selectTo-1];
            reopen();
            db.beginTransaction();
            try{
                db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,first_seen_at INTEGER,dirty INTEGER,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
                db.execSQL("CREATE TABLE r27_history_import(issue TEXT,ordinal INTEGER,numbers TEXT,status TEXT,db_numbers TEXT)");
                for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_policy("))db.execSQL(sql);
                for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_lineage(")
                        ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_expert_proposal("))db.execSQL(sql);
                for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
                db.execSQL(BehaviorSignatureR30.DDL);
                for(String sql:ResearchSchemaR30R1.DDL)db.execSQL(sql);
                for(String sql:SchemaR27.sourceRevisionDefinitionsR31())db.execSQL(sql);
                db.execSQL("INSERT INTO r30_live_source_revision VALUES(1,1)");
                ResearchSourceJournalR31.ensureSchemaR31(db);
                for(String ddl:AtomPublicationStoreR31.ruleDdlR342())db.execSQL(ddl);
                for(String sql:EvolutionPublicationStoreR31.DDL)db.execSQL(sql);
                TypedFrontierR24.install(db);
                pin(db,target,from,through);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
        void reopen(){if(db!=null)db.close();db=SQLiteDatabase.openOrCreateDatabase(file,null);}
        public void close(){db.close();SQLiteDatabase.deleteDatabase(file);}
        void apply(ResearchWriteQueueR27.Batch b)throws Exception{
            EvolutionPublicationSqlR31.Plan plan=new EvolutionPublicationSqlR31.Plan(db,b.ops);
            String publication=h("SQL fixture "+UUID.randomUUID());
            String marks=String.join(",",Collections.nCopies(30,"?"));
            db.beginTransaction();
            try{
                for(int i=0;i<b.ops.size();i++){
                    ResearchWriteQueueR27.Op op=b.ops.get(i);
                    Object[] row=new Object[30];
                    int kind=plan.kinds.get(i);
                    row[0]=publication;row[1]=i;row[2]=kind;row[3]=0;row[4]=0;
                    System.arraycopy(op.args,0,row,5,op.args.length);
                    System.arraycopy(plan.shapes.get(kind).lookup(op),0,row,25,4);
                    row[29]=h(op.sql);
                    db.execSQL("INSERT INTO r31_evolution_op VALUES("+marks+")",row);
                }
                plan.requireCurrentTriggers(db);
                if(b.before!=null)assertTrue(b.before.call(db)>=0);
                for(int kind:plan.ordered)db.execSQL(plan.shapes.get(kind).compile(publication,kind));
                if(b.after!=null)assertTrue(b.after.call(db)>=0);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
    }
    static final class Attempt {
        final ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        final List<EvolutionLoopR27.Pending> list=new ArrayList<>();
        final Map<String,String> checked;
        final String ticket;
        final int generation;
        final Store s;
        Attempt(Store s,int generation,int capacity){
            this.s=s;this.generation=generation;
            ResearchContextR30R1 r=ResearchContextR30R1.read(s.db,s.e);
            assertTrue(r.durableScanR24());
            List<PolicySpecR27> all=r.proposeRuleR342(s.e,generation,capacity);
            checked=r.typedAttemptsR17();
            r.appendBudgetReceipt(b,generation,s.from,s.through);
            for(PolicySpecR27 child:r.freshTransfersR24(all)){
                EvolutionLoopR27.Pending p=new EvolutionLoopR27.Pending();
                p.spec=child;p.researchProposal=r.stageBoundR31(b,child,s.e,10,System.currentTimeMillis());
                assertNotNull(p.researchProposal);list.add(p);
            }
            ticket=r.stageTransfersR24(b,generation,list);
        }
        TypedDeliveryR24 read(){return new TypedDeliveryR24(s.db,ticket,s.target,generation,list);}
        ResearchWriteQueueR27.Batch outcome(boolean birth,boolean receipt){
            TypedDeliveryR24 gate=read();
            ResearchWriteQueueR27.Batch w=new ResearchWriteQueueR27.Batch();
            long now=System.currentTimeMillis();
            for(EvolutionLoopR27.Pending p:list){
                if(birth&&!"RESEARCH_STALE".equals(p.state)){
                    p.state="BORN";p.sig=new int[]{1,3,5};
                    if(receipt){
                        w.add("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",p.spec.policyHash(),p.spec.fullJson(),
                                "I09",generation,"SYNTHETIC",s.target,"BORN","fixture",now,now);
                        ResearchStoreR30R1.consume(w,p.researchProposal,p.spec.policyHash(),generation,
                                "ORIGINAL_BIRTH_GATE_R30_REPAIR1",now);
                    }
                }else{
                    if(!"RESEARCH_STALE".equals(p.state))p.state="REJECTED";
                    w.add("UPDATE r30r1_proposal SET state=?,reason=? WHERE proposal_id=? AND state='READY'",
                            "RESEARCH_STALE".equals(p.state)?"STALE":"REJECTED","controlled refusal",p.researchProposal);
                }
            }
            gate.publish(w,now);
            return w;
        }
    }
    @Test public void lateArrivalBacklogDuplicateChildAndRealReceipt()throws Exception{
        try(Store s=new Store()){
            Set<String> old=new TreeSet<>();
            for(int i=0;i<8;i++)old.add(insert(s.db,i,100,true).ruleId);
            Attempt paused=new Attempt(s,1,1);
            assertTrue(paused.b.ops.isEmpty());assertEquals("",paused.ticket);
            assertEquals("0",AtomLedgerR24AndroidTest.count(s.db,SCAN));
            Attempt a=new Attempt(s,1,2),late=new Attempt(s,1,2);
            assertEquals(2,a.list.size());assertEquals(a.ticket,late.ticket);
            assertEquals(old.iterator().next(),a.checked.keySet().iterator().next());
            s.apply(a.b);
            try{s.apply(late.b);fail();}catch(IllegalStateException expected){assertTrue(expected.getMessage().contains("CAS"));}
            s.reopen();
            assertFalse(ResearchContextR30R1.read(s.db,s.e).durableScanR24());
            assertEquals("",scalar(s.db,"SELECT checkpoint FROM "+SCAN));
            try{new TypedDeliveryR24(s.db,a.ticket,s.target,1,a.list.subList(0,1));fail();}
            catch(IllegalStateException expected){assertTrue(expected.getMessage().contains("PENDING_ABSENT"));}
            try{s.apply(a.outcome(true,false));fail();}
            catch(IllegalStateException expected){assertTrue(expected.getMessage(),expected.getMessage().contains("BIRTH_WITHOUT_USE"));}
            assertEquals("2",scalar(s.db,"SELECT count(*) FROM "+CHILD+" WHERE state='WAIT_GATE'"));
            assertEquals("0",AtomLedgerR24AndroidTest.count(s.db,USES));
            ResearchWriteQueueR27.Batch applied=a.outcome(true,true);
            s.apply(applied);
            s.reopen();
            assertEquals("2",AtomLedgerR24AndroidTest.count(s.db,USES));
            TypedDeliveryR24.verifyResults(s.db,a.ticket,2);
            assertEquals("",scalar(s.db,"SELECT ticket FROM "+SCAN));
            assertFalse(scalar(s.db,"SELECT checkpoint FROM "+SCAN).isEmpty());
            try{a.read();fail();}catch(IllegalStateException expected){assertTrue(expected.getMessage().contains("GATE_TICKET"));}
            Set<String> seen=new HashSet<>(a.checked.keySet());
            String backdated=insert(s.db,8,-50,true).ruleId;
            String recent=insert(s.db,9,150,true).ruleId;
            for(int g=2;g<42;g++){
                Attempt next=new Attempt(s,g,2);
                assertEquals(1,next.checked.size());seen.addAll(next.checked.keySet());
                if(g==2)assertTrue(next.checked.containsKey(recent));
                if(g==3)assertTrue(old.contains(next.checked.keySet().iterator().next()));
                if(g==4)assertTrue(next.checked.containsKey(backdated));
                s.apply(next.b);
                if(!next.list.isEmpty()){
                    assertFalse(next.ticket.isEmpty());s.apply(next.outcome(false,false));
                }else assertTrue(next.ticket.isEmpty());
                if(g%7==0)s.reopen();
                if(g==10){assertTrue(seen.containsAll(old));assertEquals(10,seen.size());}
            }
            assertEquals("6",AtomLedgerR24AndroidTest.count(s.db,CHILD));
            assertEquals("6",scalar(s.db,"SELECT count(DISTINCT mask) FROM "+CHILD));
            assertEquals("2",AtomLedgerR24AndroidTest.count(s.db,USES));
            assertEquals("4",scalar(s.db,"SELECT count(*) FROM "+CHILD+" WHERE state='REJECTED'"));
            assertEquals("82",AtomLedgerR24AndroidTest.count(s.db,"r344_typed_raw_child"));
            assertEquals("10",AtomLedgerR24AndroidTest.count(s.db,STATUS));
            assertEquals("54",scalar(s.db,"SELECT count(*) FROM "+DUP+" WHERE reason='ANOTHER_RULE_SAME_CHILD'"));
            assertEquals("76",scalar(s.db,"SELECT sum(seen) FROM "+DUP));
            assertEquals("6",AtomLedgerR24AndroidTest.count(s.db,"r30r1_proposal"));
        }
    }
    @Test public void malformedCooldownStaleDonorAndScopeReset()throws Exception{
        try(Store s=new Store()){
            for(int i=0;i<4;i++){
                String id=i<3?h("malformed"+i):"|"+h("last").substring(1);
                s.db.execSQL("INSERT INTO "+CATALOG+" VALUES(?,?,?,?,?,?,?,?,?)",
                        new Object[]{id,h("shape"),h("source"),1,FrozenConfirmationR30.currentSemantics(),1,5,"{",900});
            }
            TypedGenerationRuleR342 donor=insert(s.db,7,21,false);
            Attempt bad=new Attempt(s,1,2);
            assertEquals(4,bad.checked.size());assertTrue(bad.list.isEmpty());
            s.apply(bad.b);s.reopen();
            Attempt absent=new Attempt(s,2,2);
            assertEquals("RULE_SOURCE_PIN_STALE",absent.checked.get(donor.ruleId));s.apply(absent.b);
            assertEquals("5",AtomLedgerR24AndroidTest.count(s.db,RETRY));
            assertFalse(ResearchContextR30R1.read(s.db,s.e).durableScanR24());
            pin(s.db,donor.dataset,1,100);
            assertFalse(ResearchContextR30R1.read(s.db,s.e).durableScanR24());
            s.db.execSQL("UPDATE "+RETRY+" SET retry_at=1 WHERE rule=?",new Object[]{donor.ruleId});
            Attempt valid=new Attempt(s,3,2);
            assertEquals(2,valid.list.size());s.apply(valid.b);
            s.db.execSQL("INSERT INTO r30r1_research_measure VALUES(?,?,?,?,?,?,?,0,NULL,NULL,NULL,'{}')",
                    new Object[]{h("pin:"+donor.dataset),"INVALID","INPUT_INVALIDATION",donor.ruleId,"TEST",1,100});
            s.reopen();
            s.apply(valid.outcome(true,true));
            assertEquals("2",scalar(s.db,"SELECT count(*) FROM "+CHILD+" WHERE state='RESEARCH_STALE'"));
            assertEquals("0",AtomLedgerR24AndroidTest.count(s.db,USES));
            assertEquals("SOURCE_CHANGED_AT_GATE",scalar(s.db,"SELECT reason FROM "+RETRY+" WHERE rule=?",donor.ruleId));
            String old=scalar(s.db,"SELECT checkpoint FROM "+SCAN);
            try{new Position().restore(scope(donor.abi,s.target,2,s.from,s.through),old);fail();}
            catch(IllegalStateException expected){assertTrue(expected.getMessage().contains("PROGRESS"));}
        }
    }

    @Test public void originalBirthGateRestoresAndPreservesOlderRejection()throws Exception{
        try(Store s=new Store()){
            TypedGenerationRuleR342 r=insert(s.db,93,300,true);
            EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
            cfg.births=2;cfg.minPerFamily=0;cfg.expertShare=0;cfg.i00PerGeneration=0;
            StoreR27.EvolutionSink stage=new StoreR27.EvolutionSink("MAIN","SYNTHETIC");
            String saved,ticket;
            try(FeatureCacheR27 cache=new FeatureCacheR27(s.e.data);
                EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,stage,System::currentTimeMillis)){
                loop.sourceCommit=COMMIT;
                loop.step();
                assertEquals(2,loop.step);
                loop.researchContext=ResearchContextR30R1.read(s.db,loop.context());
                loop.step();
                loop.stageResearchHypotheses(stage.batch,System.currentTimeMillis());
                saved=loop.snapshot();ticket=loop.typedTicketR24;
                assertFalse(ticket.isEmpty());s.apply(stage.batch);
            }
            s.reopen();
            String previous=h("old short input");
            StoreR27.EvolutionSink gate=new StoreR27.EvolutionSink("MAIN","SYNTHETIC");
            try(FeatureCacheR27 cache=new FeatureCacheR27(s.e.data);
                EvolutionLoopR27 loop=EvolutionLoopR27.restore(saved,cfg,cache,gate,System::currentTimeMillis)){
                assertEquals(3,loop.step);assertEquals(ticket,loop.typedTicketR24);
                List<PolicySpecR27> variants=r.instantiate(s.target,s.from,s.through,loop.generation);
                assertEquals(2,variants.size());
                for(PolicySpecR27 spec:variants){
                    s.db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,'REJECTED',?,1,1)",
                            new Object[]{spec.policyHash(),spec.fullJson(),"I09",0,"earlier",previous,
                                    "BIRTH_REJECTED(OUTPUT):AVAILABLE_ROWS=1"});
                }
                loop.revalidateResearchAdmissions(s.db);
                loop.step();
                loop.commitResearchAdmissions(gate.batch,System.currentTimeMillis());
                assertEquals(4,loop.step);assertEquals("",loop.typedTicketR24);
                int n=gate.batch.ops.size();
                ResearchWriteQueueR27.Batch first=gate.preparedRowsR24(s.db);
                assertEquals(n,gate.batch.ops.size());
                assertFalse(first.ops.stream().anyMatch(op->op.sql.contains("FROM r27_policy WHERE policy_hash=?")));
                // Stale after staging, before the owner acquires SQLite. Every
                // dependent use, lineage edge and checkpoint must roll back.
                s.db.execSQL("UPDATE r27_policy SET state_reason='BIRTH_REJECTED(OUTPUT):AVAILABLE_ROWS=9'");
                try{s.apply(first);fail();}catch(ResearchStoreR30R1.StaleResearch expected){}
                assertEquals("0",AtomLedgerR24AndroidTest.count(s.db,USES));
                assertEquals("0",AtomLedgerR24AndroidTest.count(s.db,"r27_lineage"));
                assertEquals(ticket,scalar(s.db,"SELECT ticket FROM "+SCAN));
                s.db.execSQL("UPDATE r27_policy SET state_reason='BIRTH_REJECTED(OUTPUT):AVAILABLE_ROWS=1'");
                s.apply(gate.preparedRowsR24(s.db));
                assertEquals(n,gate.batch.ops.size());
            }
            s.reopen();
            TypedDeliveryR24.verifyResults(s.db,ticket,2);
            String born=scalar(s.db,"SELECT count(*) FROM "+CHILD+" WHERE state='BORN'");
            System.out.println("TypedFrontierR24 gate="+scalar(s.db,"SELECT reason FROM "+STATUS)
                    +" lineage="+AtomLedgerR24AndroidTest.count(s.db,"r27_lineage")+" born="+born);
            assertEquals("2",born);
            assertEquals(born,AtomLedgerR24AndroidTest.count(s.db,USES));
            assertEquals(born,scalar(s.db,"SELECT count(*) FROM r27_policy WHERE state='BORN' AND dataset_hash=?",s.target));
            assertEquals(born,scalar(s.db,"SELECT count(*) FROM r26_evolution WHERE category='ORIGINAL_INPUT_REJECTION'"
                    +" AND operation='BIRTH_REJECTED(OUTPUT):AVAILABLE_ROWS=1' AND attempt_id LIKE ?", "%:"+previous));
            assertEquals("4",AtomLedgerR24AndroidTest.count(s.db,"r27_lineage"));
            assertEquals("2",AtomLedgerR24AndroidTest.count(s.db,"r30r1_consume"));
            assertEquals("2",scalar(s.db,"SELECT count(*) FROM "+CHILD+" WHERE length(behavior)=64"));
        }
    }

    @Test public void previousSelectorIsNotConsumedTwiceAndTargetInvalidationDoesNotBlameDonor()throws Exception{
        try(Store s=new Store()){
            TypedGenerationRuleR342 donor=insert(s.db,829,1,true);
            String run=transfer(donor.ruleId,s.target,1,s.from,s.through);
            String child=donor.instantiate(s.target,s.from,s.through,0).get(0).policyHash();
            String previous=HashingSU1.fields("R342_RULE_PROPOSAL",run,child);
            s.db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?,'SELECT',?,1,?,?,?,'COMMITTED','{}',1)",
                    new Object[]{run,s.target,donor.parents().get(0),COMMIT,s.from,s.through,h("{}")});
            s.db.execSQL("INSERT INTO r30r1_proposal VALUES(?,?,?,'TYPED_GENERATION_RULE','{}',?,'REJECTED','legacy',1)",
                    new Object[]{previous,run,donor.parents().get(0),h("{}")});
            Attempt a=new Attempt(s,1,2);
            assertEquals(1,a.list.size());s.apply(a.b);s.reopen();
            assertEquals("PRIOR_PROPOSAL_OR_USE",scalar(s.db,"SELECT reason FROM "+DUP+" WHERE child=?",child));
            assertEquals("AWAITING_ORIGINAL_GATE",report(s.db).get("state"));
            ResearchWriteQueueR27.Batch abort=new ResearchWriteQueueR27.Batch();
            a.read().invalidateTarget(abort,System.currentTimeMillis());
            s.apply(abort);s.reopen();
            assertEquals("REJECTED",scalar(s.db,"SELECT state FROM r30r1_proposal WHERE proposal_id=?",previous));
            assertEquals("STALE",scalar(s.db,"SELECT state FROM r30r1_proposal WHERE proposal_id=?",a.list.get(0).researchProposal));
            assertEquals("TARGET_PIN_INVALIDATED",scalar(s.db,"SELECT reason FROM "+CHILD));
            assertEquals("0",scalar(s.db,"SELECT retry_at FROM "+RETRY+" WHERE rule=?",donor.ruleId));
            assertEquals("CHECKPOINTED",report(s.db).get("state"));
            assertEquals(1,((List<?>)report(s.db).get("recentRepeats")).size());
            assertEquals(1,((List<?>)report(s.db).get("recentGateLinks")).size());
        }
    }
}
