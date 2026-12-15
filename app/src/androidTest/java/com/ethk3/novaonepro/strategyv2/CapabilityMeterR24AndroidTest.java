package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CapabilityMeterR24.*;

@RunWith(AndroidJUnit4.class)
public class CapabilityMeterR24AndroidTest {
    private SQLiteDatabase db;
    @Before public void open() { db=SQLiteDatabase.create(null); }
    @After public void close() { db.close(); }
    private CapabilityHistoryR24 snapshot() { return CapabilityHistoryR24.load(db,new CancellationSignal()); }
    private CapabilityHistoryR24.Record row(String id,Lane lane) {
        CapabilityHistoryR24 view=snapshot();assertNull(view.error);
        for (CapabilityHistoryR24.Record r:view.forId(id)) if (r.lane==lane)return r;
        throw new AssertionError(id+" absent "+lane);
    }
    private void verify(String id,Lane lane,long n,long d,long used) {
        CapabilityHistoryR24.Totals t=row(id,lane).current;
        assertNotNull(t);assertEquals(n,t.num);assertEquals(d,t.den);assertEquals(used,t.used);
        assertTrue(t.first>0);assertEquals(used>0,t.last>0);
    }
    private long number(String sql) {
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    @Test public void upgradeUsesNewBuildScopeAndRetainsCumulativeDates() {
        assertEquals("METER_NOT_INSTALLED",snapshot().error);
        install(db);install(db);
        assertEquals("NO_MEASURED_EVENT",snapshot().describe("F01").get("status"));
        db.beginTransaction();
        try {
            Batch old=new Batch();old.add("F01",Lane.F_FIT,6,7,3);old.flush(db,"older",41000);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        assertEquals("NO_EVENT_IN_CURRENT_BUILD",snapshot().describe("F01").get("status"));
        assertNull(row("F01",Lane.F_FIT).current);
        db.beginTransaction();
        try {
            Batch now=new Batch();now.add("F01",Lane.F_FIT,1,3,0);now.flush(db,BUILD,50000);
            Batch next=new Batch();next.add("F01",Lane.F_FIT,1,2,1);next.flush(db,BUILD,52000);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        verify("F01",Lane.F_FIT,2,5,1);
        CapabilityHistoryR24.Record r=row("F01",Lane.F_FIT);
        assertEquals(50000,r.current.first);assertEquals(52000,r.current.last);
        assertEquals(8,r.all.num);assertEquals(12,r.all.den);assertEquals(4,r.all.used);
        assertEquals(41000,r.all.first);assertEquals(52000,r.all.last);
        assertTrue(CapabilityHistoryActivityR24.totals(r.current).contains("2 / 5"));
        assertEquals("无样本",CapabilityHistoryActivityR24.totals(null));
        assertEquals(1,number("SELECT count(*) FROM "+TABLE));
    }
    @Test public void noAutoCommitOrGuessedHistoryOrBorrowedCapability() {
        install(db);
        try { record(db,"E01",Lane.E_AUDIT,1,1,0);fail(); }
        catch (IllegalStateException out) { assertEquals("CAPABILITY_TRANSACTION_REQUIRED",out.getMessage()); }
        db.beginTransaction();
        try { record(db,"E01",Lane.E_AUDIT,1,1,0); } finally {db.endTransaction();}
        db.beginTransaction();
        try {
            record(db,"I01",Lane.E_AUDIT,1,1,0);
            nativeMatrix(db,"UNREGISTERED",16);
            try { record(db,"I19",Lane.I_REPLAY,9,8,0);fail(); }
            catch(IllegalArgumentException ok){assertEquals("CAPABILITY_INVALID_UNIT",ok.getMessage());}
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
        assertEquals(0,number("SELECT count(*) FROM "+TABLE));
        String x="F02,F_FIT,prev,1,3,0,400,0,1,3,0,400,0";
        assertEquals("DAMAGED_COUNTERS",new CapabilityHistoryR24(x+";"+x).error);
        assertEquals("DAMAGED_COUNTERS",new CapabilityHistoryR24(x.replace("F02","F66")).error);
        assertEquals("DAMAGED_COUNTERS",new CapabilityHistoryR24(x.replace(",1,3,",",9,3,")).error);
        db.execSQL("DROP TABLE "+TABLE);
        db.execSQL("CREATE TABLE "+TABLE+"(capability TEXT)");
        try { install(db);fail(); }
        catch (IllegalStateException bad) { assertEquals("CAPABILITY_METER_LAYOUT",bad.getMessage()); }
    }
    @Test public void allRegisteredObjectsRetainSeparateUnitsInOneReportSnapshot() {
        install(db);
        List<CapabilityRegistryR30.Definition> definitions=CapabilityRegistryR30.all();
        assertEquals(82,definitions.size());
        db.beginTransaction();
        try {
            Batch batch=new Batch();
            for (CapabilityRegistryR30.Definition d:definitions) {
                int accepted=0;
                for(Lane lane:Lane.values())if(lane.accepts(d.id)) {
                    batch.add(d.id,lane,2,5,0);accepted++;
                }
                assertTrue(d.id,accepted>0);
            }
            batch.flush(db);db.setTransactionSuccessful();
        } finally {db.endTransaction();}
        assertEquals(82,number("SELECT count(distinct capability) FROM "+TABLE));
        ReportSnapshotR30.Query q=new ReportSnapshotR30.Query(ReportSnapshotR30.metadata(db),new ArrayList<>());
        CapabilityHistoryR24.register(q);
        CapabilityHistoryR24 captured;
        try(Cursor c=db.rawQuery(q.sql(),null)) { assertTrue(c.moveToFirst());captured=new CapabilityHistoryR24(c.getString(0)); }
        assertNull(captured.error);
        db.execSQL("DELETE FROM "+TABLE);
        for (CapabilityRegistryR30.Definition d:definitions) {
            Map<String,Object> raw=new HashMap<>(),owner=new HashMap<>();
            raw.put("measuredR24",captured.describe(d.id));
            Map<String,Object> evidence=CapabilityReportR24.describe(d.id,raw,owner,Collections.emptyMap());
            Map<?,?> observed=(Map<?,?>)evidence.get("currentReleaseAndLifetime");
            assertEquals(d.id,"MEASURED",observed.get("status"));
            assertTrue(new CapabilityHistoryActivityR24.Item(d,captured).detail.contains("2 / 5"));
            assertEquals("NO_MEASURED_EVENT",snapshot().describe(d.id).get("status"));
        }
    }

    private void execute(ResearchWriteQueueR27.Batch b) throws Exception {
        db.beginTransaction();
        try {
            ResearchWriteQueueR27.execute(db,b,"R24_METER_CASE");
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
    }
    @Test public void businessRowsAreFencedAndReadInTheirOwnLanes() throws Exception {
        install(db);
        for (String ddl:SchemaR27.DDL) {
            for (String name:new String[]{"r27_policy","r27_replay_score","r27_live_frozen","r27_expert_proposal"})
                if(ddl.startsWith("CREATE TABLE IF NOT EXISTS "+name+"("))db.execSQL(ddl);
        }
        db.execSQL("INSERT INTO r27_policy VALUES('p','{}','I06',1,'target','ds','BORN','',1,1)");
        StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink("case","target");
        ReplayEvaluatorR27.Trace t=new ReplayEvaluatorR27.Trace(5,0,5,1,1);
        Arrays.fill(t.skipped,false);t.skipped[2]=true;Arrays.fill(t.pActual,.1);Arrays.fill(t.pHit,.3);t.act[0]=true;t.act[3]=true;t.hit[3]=1;
        sink.score("p","ds",ReplayScoreR27.of("H_TRAIN",t,0,5));
        execute(sink.batch);
        verify("I06",Lane.I_REPLAY,2,5,0);
        String frozen="INSERT OR IGNORE INTO r27_live_frozen(policy_hash,target_ordinal,target_issue,position,probabilities,n1,n2,n3,act,status,frozen_at,deadline_at) VALUES(?,?,?,?,?,?,?,?,?,?,800,?)";
        String proposal="INSERT OR IGNORE INTO r27_expert_proposal(generation,expert,proposal_json,policy_hash,recorded_at) VALUES(?,?,?,?,?)";
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch()
                .add(frozen,"p",1,"1",1,"x",1,3,6,1,"FROZEN",900)
                .add(frozen,"p",2,"2",1,"x",1,3,6,1,"FROZEN",800)
                .add(frozen,"p",3,"3",1,"x",1,3,6,0,"SKIPPED_GAP",900)
                .add(frozen,"unknown",4,"4",1,"x",1,3,6,1,"FROZEN",900)
                .add(proposal,1,"E04","p1","q",801)
                .add(proposal,1,"E04","p2","missing",802)
                .add("INSERT OR IGNORE INTO r27_policy VALUES('q','{}','I00',1,'target','ds','BORN','',1,1)");
        execute(b);execute(b);
        verify("I06",Lane.I_SHADOW,1,3,1);
        verify("E04",Lane.E_PROPOSE,1,2,1);
        assertEquals(3,number("SELECT count(*) FROM "+TABLE));
        ResearchWriteQueueR27.Batch denied=new ResearchWriteQueueR27.Batch()
                .add(frozen,"p",5,"5",1,"x",1,3,6,1,"FROZEN",900)
                .guardAfter(database->-1);
        try {execute(denied);fail("ignored fence");} catch (RuntimeException required){assertNotNull(required);}
        assertEquals(0,number("SELECT count(*) FROM r27_live_frozen WHERE target_ordinal=5"));
        verify("I06",Lane.I_SHADOW,1,3,1);
    }
    @Test public void committeeCreditsEachFamilyOnceAndRejectsControls() {
        install(db);
        db.execSQL("CREATE TABLE r26_live_model(policy_hash TEXT PRIMARY KEY,family_id TEXT)");
        db.execSQL("INSERT INTO r26_live_model VALUES('p','F17')");
        ModelGenomeSU2.Member m=new ModelGenomeSU2.Member("MATCHING",Collections.emptyMap(),1.0);
        ModelGenomeSU2.Member ctrl=new ModelGenomeSU2.Member("R26F01",Collections.singletonMap("cross","false"),1.0);
        ModelGenomeSU2 g=new ModelGenomeSU2(Arrays.asList(m,m),"STATIC",false,"MASS",.3,.2);
        ModelGenomeSU2 control=new ModelGenomeSU2(Arrays.asList(m,ctrl),"STATIC",false,"MASS",.3,.2);
        db.beginTransaction();
        try {
            trained(db,g,5,27,13);
            trained(db,control,23,27,27);
            live(db,"p",true);live(db,"p",false);live(db,"other",true);
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
        assertEquals(2,number("SELECT count(*) FROM "+TABLE));
        verify("F17",Lane.F_FIT,5,27,13);
        verify("F17",Lane.F_LIVE,1,2,1);
        assertTrue(snapshot().forId("F01").isEmpty());
    }

    @Test public void matrixProductionAndActualBirthRemainSeparateOnReplayAndTamper() {
        install(db);
        db.execSQL("CREATE TABLE r30r1_research_measure(run_id TEXT,measure_key TEXT,kind TEXT,parent_hash TEXT,block_id TEXT,payload_json TEXT,PRIMARY KEY(run_id,measure_key))");
        Map<String,Object> typed=new LinkedHashMap<>(),link=new LinkedHashMap<>();
        typed.put("view","MATRIX:INVARIANCE");typed.put("validated",true);typed.put("state","ACTUAL_BORN_CONSUMPTION_NOT_EFFECTIVENESS");
        link.put("resultContractR31",typed);link.put("childPolicyHash","c");
        db.beginTransaction();
        try {
            nativeMatrix(db,"INVARIANCE",17);nativeMatrix(db,"INVARIANCE",0);
            teacher(db,3);graded(db,2,1);
            for (String p:new String[]{"p0","p0","p1","p2","p3"}) {
                String data="p1".equals(p)?"{}":JsonR27.write(link);
                db.execSQL("INSERT OR IGNORE INTO r30r1_research_measure VALUES('run',?,'RESEARCH_SOURCE_CONSUMPTION','c','ORIGINAL_BIRTH_GATE_RECEIPT',?)",
                        new Object[]{"CONSUMED_BY:"+p,data});
                matrixBirth(db,"run",p,"p2".equals(p)?"other":"c",link);
            }
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
        verify("MATRIX:R930:INVARIANCE",Lane.M_NATIVE,1,2,0);
        verify("MATRIX:R930:INVARIANCE",Lane.M_USAGE,2,2,2);
        verify("MATRIX:"+MatrixRegistryR30.SU2_ID,Lane.S_CHECKPOINT,3,3,0);
        verify("MATRIX:"+MatrixRegistryR30.SU2_ID,Lane.S_GRADING,2,3,2);
    }
    @Test public void atomNetworkNeedsMatchingArtifactAndStrictDeadline() throws Exception {
        install(db);
        db.execSQL("CREATE TABLE r30_model_artifact(model_hash TEXT PRIMARY KEY,feature_abi TEXT,weights BLOB,trained_through_ordinal INTEGER,available_at INTEGER)");
        db.execSQL("CREATE TABLE r30_atomnet_forecast(target_issue TEXT,position INTEGER,model_hash TEXT,trained_through_ordinal INTEGER,p_class_json TEXT,p_hit REAL,frozen_at INTEGER,deadline_at INTEGER,PRIMARY KEY(target_issue,position))");
        db.execSQL("CREATE TABLE r31_atomnet_publication(publication_id TEXT PRIMARY KEY,status TEXT,published_at INTEGER)");
        db.execSQL("INSERT INTO r31_atomnet_publication VALUES('train','PREPARED',NULL)");
        String model=StatsR27.sha256("isolated-artifact");
        db.execSQL("INSERT INTO r30_model_artifact VALUES(?,?,?,13,700)",
            new Object[]{model,AtomNetSessionR30.ABI,new byte[]{2,1}});
        String row="INSERT OR IGNORE INTO r30_atomnet_forecast VALUES(?,?,?,?,?,?,?,?)";
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch()
            .add("UPDATE r31_atomnet_publication SET status='PUBLISHED',published_at=coalesce(published_at,700) WHERE publication_id=?","train")
            .add(row,"14",1,model,13,"[]",.31,800,850)
            .add(row,"14",2,model,12,"[]",.31,801,850)
            .add(row,"14",3,model,13,"[]",.31,699,850)
            .add(row,"14",4,model,13,"[]",.31,850,850)
            .add(row,"14",5,StatsR27.sha256("unpublished"),13,"[]",.31,800,850);
        execute(b);execute(b);
        verify("ATOMNET",Lane.A_FORECAST,1,5,1);
        verify("ATOMNET",Lane.A_PUBLISH,1,1,0);
    }
}
