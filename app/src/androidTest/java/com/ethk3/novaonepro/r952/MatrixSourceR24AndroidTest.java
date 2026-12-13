package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.MatrixPrefixR24AndroidTest.pit;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.*;

/** Producer -> inbox -> projection -> receipt -> cold consumer. Never a prediction action. */
@RunWith(AndroidJUnit4.class)
public final class MatrixSourceR24AndroidTest {
    static void schema(SQLiteDatabase db){schema(db,false);}
    static void schema(SQLiteDatabase db,boolean originals){
        tx(db,()->{
            db.execSQL("CREATE TABLE research_fixed_pair_r932(window_id TEXT,target_issue TEXT,candidate_hash TEXT,"
                    +"position INTEGER,n1,n2,n3,selected_hit_p REAL,calibration_hash TEXT,frozen_at INTEGER,candidate_hit INTEGER,"
                    +"settled_at INTEGER,champion_hit INTEGER,PRIMARY KEY(window_id,target_issue))");
            db.execSQL("CREATE TABLE research_fixed_window_r932(window_id TEXT PRIMARY KEY,candidate_key TEXT,structural_hash TEXT,"
                    +"first_issue TEXT,last_issue TEXT,registered_at INTEGER,state TEXT,formal_plan_revision TEXT)");
            db.execSQL("CREATE TABLE research_row_revision_v2(generation INTEGER PRIMARY KEY AUTOINCREMENT,"
                    +"source_table TEXT,source_rowid INTEGER,UNIQUE(source_table,source_rowid))");
            CanonicalSchemaCP12.installMatrix(db);
            if(originals)RollingFixtureR24.source(db);
            else db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,fetch_time INTEGER,"
                    +"n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty INTEGER)");
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            db.execSQL("CREATE TABLE research_matrix_checkpoint_v2(matrix_id TEXT PRIMARY KEY,matrix_type TEXT,"
                    +"partition_key TEXT,window_size INTEGER,feature_manifest_hash TEXT,schema_hash TEXT,version INTEGER,"
                    +"through_issue TEXT,last_receipt TEXT,payload_codec TEXT,payload BLOB,payload_hash TEXT,"
                    +"sample_count INTEGER,updated_at INTEGER)");
            db.execSQL("CREATE TABLE research_projection_ack_v2(consumer TEXT,source_hash TEXT,result_hash TEXT,"
                    +"through_issue TEXT,created_at INTEGER,PRIMARY KEY(consumer,source_hash))");
            MatrixPairQueueR24.install(db);
        });
    }
    static void draw(SQLiteDatabase db,Models.Draw row){
        Object[] a=new Object[13];a[0]=row.issue;a[1]=row.openTime;a[2]=row.fetchTime;
        for(int i=0;i<10;i++)a[i+3]=row.numbers[i];
        db.execSQL("INSERT INTO draws VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,0)",a);
    }
    static CheckpointCP4 project(SQLiteDatabase db){
        PreparedProjectionCP12 p=prepareProjectionCP11(db,System.nanoTime()+30_000_000_000L);
        assertNotNull(p);
        tx(db,()->assertTrue(commitProjectionCP12(db,p,1234)));
        tx(db,()->assertTrue(commitProjectionCP12(db,p,1235)));
        return p.next;
    }
    static CheckpointCP4 enqueue(SQLiteDatabase db,MatrixSourceRouterCP12.PreparedInput source){
        assertNotNull(source);
        tx(db,()->MatrixSourceRouterCP12.commitPrepared(db,source,123));
        return project(db);
    }
    @Test public void drawOwnersMatchOriginalLagAndDriftKeepsItsBaseline()throws Exception{
        File f=file();
        List<Models.Draw> rows=FactorStudyR24AndroidTest.rows(-1);
        try{
            try(SQLiteDatabase db=open(f)){
                schema(db);tx(db,()->{for(int i=0;i<11;i++)draw(db,rows.get(i));});
                for(Type type:new Type[]{Type.FrequencyMatrix,Type.OmissionMatrix,Type.TransitionMatrix,Type.DriftMatrix}){
                    int offset=type==Type.TransitionMatrix?2:0;
                    String part="position:3"+(offset==0?"":"|sourcePosition:2|lag:2");
                    Spec s=new Spec(type,part,4,hash("test history"));
                    CheckpointCP4 cp=null;
                    for(int i=offset;i<11;i++){
                        MatrixSourceRouterCP12.PreparedInput r=MatrixSourceRouterCP12.prepareHistoryInputCP12(db,s);
                        assertNotNull(r);
                        assertEquals(rows.get(i).issue,r.issue);
                        assertEquals(rows.get(i-offset).getNumberAtPosition(offset>0?2:3)-1,r.sample.a);
                        assertEquals(rows.get(i).getNumberAtPosition(3)-1,r.sample.b);
                        cp=enqueue(db,r);
                    }
                    assertNull(MatrixSourceRouterCP12.prepareHistoryInputCP12(db,s));
                    assertSame(cp,MatrixReceiptReplayR24.verified(db,s,cp.throughIssue,cp));
                    CheckpointCP4 read=MatrixReceiptReplayR24.verified(db,s,cp.throughIssue,null);
                    assertEquals(type==Type.DriftMatrix?8:4,read.sampleCount);
                    if(type==Type.DriftMatrix){
                        Map<String,double[]> metrics=metrics(decode(s,read.payload()));
                        assertArrayEquals(new double[]{4},metrics.get("referenceN"),0);
                        assertArrayEquals(new double[]{4},metrics.get("recentN"),0);
                    }
                }
                Spec gap=MatrixRegistrationR75.spec(Type.TransitionMatrix,"position:2|lag:2");
                tx(db,()->db.execSQL("UPDATE draws SET dirty=1 WHERE issue=?",new Object[]{rows.get(1).issue}));
                assertNull(MatrixSourceRouterCP12.prepareHistoryInputCP12(db,gap));
                tx(db,()->db.execSQL("UPDATE draws SET dirty=0 WHERE issue=?",new Object[]{rows.get(1).issue}));
                assertEquals(rows.get(2).issue,MatrixSourceRouterCP12.prepareHistoryInputCP12(db,gap).issue);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    private static MatrixSourceRouterCP12.PreparedInput nextSource(SQLiteDatabase db){
        String cursor=value(db,"SELECT COALESCE((SELECT state_value FROM app_state WHERE state_key='"
                +MatrixSourceScanR24.CURSOR+"'),'')");
        long deadline=System.nanoTime()+30_000_000_000L;
        return MatrixSourceScanR24.scan(db,cursor,deadline,Collections.emptySet(),
                (k,v)->tx(db,()->db.execSQL("INSERT OR REPLACE INTO app_state VALUES(?,?,1)",new Object[]{k,v})),
                s->MatrixSourceRouterCP12.readOneR24(null,db,s,deadline));
    }
    @Test public void brokenFirstSourceIsIsolatedAndWakesOnRepair()throws Exception{
        File f=file();
        Spec next=latency("WALL");
        Spec candidate=null;
        for(int i=0;i<5000;i++){
            candidate=new Spec(Type.FrequencyMatrix,"position:4",300,hash("source "+i));
            if(candidate.matrixId.compareTo(next.matrixId)<0)break;
        }
        Spec first=candidate;
        assertTrue(first.matrixId.compareTo(next.matrixId)<0);
        Models.Draw row=FactorStudyR24AndroidTest.rows(-1).get(0);
        String wait="SELECT COUNT(*) FROM app_state WHERE state_value='MATRIX_HISTORY_TRUTH_INVALID'";
        try{
            try(SQLiteDatabase db=open(f)){
                schema(db);
                tx(db,()->{
                    draw(db,row);
                    registerSpecCP12(db,first);registerSpecCP12(db,next);
                    db.execSQL("UPDATE draws SET n4=100");
                    db.execSQL("CREATE TABLE "+RuntimeResourceAuditR927.TABLE+"(execution_id TEXT PRIMARY KEY,"
                            +"target_issue TEXT,stage_samples TEXT,budget_hash TEXT,finished_at INTEGER,release_code INTEGER)");
                    audit(db,"good",4,"CP12EX1|FIT|2510900|391500|125|SYNC;");
                });
                assertEquals(next.matrixId,enqueue(db,nextSource(db)).matrixId);
                assertEquals("1",value(db,wait));
            }
            try(SQLiteDatabase db=open(f)){
                assertNull(nextSource(db));
                tx(db,()->db.execSQL("UPDATE draws SET n4=?",new Object[]{row.getNumberAtPosition(4)}));
                assertEquals(first.matrixId,enqueue(db,nextSource(db)).matrixId);
                assertEquals("0",value(db,wait));
                assertEquals("2",value(db,"SELECT count(*) FROM research_projection_ack_v2"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    static void failure(SQLiteDatabase db,String issue,int severity,Long lag){
        tx(db,()->MatrixSourceRouterCP12.enqueueFailureCP12(db,issue,"MODEL_DRIFT","MODEL",
                hash("CP12_REGIME_UNAVAILABLE_V1"),"UNKNOWN",severity,hash("measured fault"),
                MatrixSourceRouterCP12.issueOrdinal(issue),lag));
    }
    @Test public void recoveryLinksTheOriginalAndCannotRewriteItsLag()throws Exception{
        File f=file();
        String issue=FactorStudyR24AndroidTest.rows(-1).get(0).issue;
        Spec spec=new Spec(Type.FailureMatrix,"MODEL_DRIFT|domain:MODEL|regimePolicy:"+hash("CP12_REGIME_UNAVAILABLE_V1")
                +"|regime:UNKNOWN",5000,hash("CP12_FAILURE_MATRIX_V1"));
        try{
            try(SQLiteDatabase db=open(f)){
                schema(db);
                assertThrows(IllegalStateException.class,()->failure(db,issue,2,500L));
                failure(db,issue,2,null);
                failure(db,issue,2,null);
                CheckpointCP4 first=project(db);
                assertFalse(metrics(decode(spec,first.payload())).containsKey("recoveryLagMean"));
                assertThrows(IllegalStateException.class,()->failure(db,issue,1,null));
                assertThrows(IllegalArgumentException.class,()->failure(db,issue,2,-7L));
                failure(db,issue,2,500L);
                failure(db,issue,2,500L);
                assertThrows(IllegalStateException.class,()->failure(db,issue,2,501L));
                CheckpointCP4 next=project(db);
                assertEquals("2",value(db,"SELECT COUNT(*) FROM research_matrix_input_cp12"));
                assertEquals("2",value(db,"SELECT COUNT(*) FROM research_projection_ack_v2"));
                assertSame(next,MatrixReceiptReplayR24.verified(db,spec,issue,next));
            }
            try(SQLiteDatabase db=open(f)){
                CheckpointCP4 replay=MatrixReceiptReplayR24.verified(db,spec,issue,null);
                Map<String,double[]> m=metrics(decode(spec,replay.payload()));
                assertArrayEquals(new double[]{1},m.get("failureCount"),0);
                assertArrayEquals(new double[]{0,0,1,0},m.get("severityCounts"),0);
                assertArrayEquals(new double[]{500},m.get("recoveryLagMean"),0);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void fiveHonestPartitionsAdvanceOnceAndBlankEvidenceCannotBackfill()throws Exception{
        File f=file();
        List<Models.Draw> rows=FactorStudyR24AndroidTest.rows(-1);
        try{
            try(SQLiteDatabase db=open(f)){
                schema(db);tx(db,()->{for(int i=0;i<100;i++)draw(db,rows.get(i));});
                PITSnapshotContractR952 before=pit(rows,100);
                long now=rows.get(100).openTime-10;
                AtomRegimePolicyCP12.Receipt observed=AtomRegimePolicyCP12.prepare(before,3,now);
                assertEquals(1,observed.regime);
                tx(db,()->{
                    RegimeSourceR24.verifySources(db,before,now);
                    AtomRegimePolicyCP12.commit(db,observed);AtomRegimePolicyCP12.commit(db,observed);
                    draw(db,rows.get(100));draw(db,rows.get(101));
                });
                assertThrows(IllegalStateException.class,()->tx(db,()->AtomRegimePolicyCP12.commit(db,
                        AtomRegimePolicyCP12.prepare(pit(rows,101),3,rows.get(101).openTime-10))));
                assertEquals("1",value(db,"SELECT count(*) FROM research_matrix_regime5_cp12"));
            }
            try(SQLiteDatabase db=open(f)){
                for(int r=0;r<5;r++){
                    Spec s=MatrixRegistrationR75.spec(Type.ConditionalTransitionMatrix,
                            "position:3|lag:1|regime:"+r+"|regimePolicy:"+AtomRegimePolicyCP12.POLICY_HASH);
                    CheckpointCP4 cp=enqueue(db,MatrixSourceRouterCP12.prepareHistoryInputCP12(db,s));
                    assertEquals(issue(100),cp.throughIssue);assertEquals(r==1?1:0,cp.sampleCount);
                    assertEquals(MatrixSourceRouterCP12.issueOrdinal(issue(100)),decode(s,cp.payload()).throughOrdinal());
                    assertNull(MatrixSourceRouterCP12.prepareHistoryInputCP12(db,s));
                }
                assertEquals("5",value(db,"SELECT count(*) FROM research_projection_ack_v2"));
                assertEquals("1",value(db,"SELECT sum(sample_count) FROM research_matrix_checkpoint_v2"));
                db.execSQL("UPDATE draws SET n3=9 WHERE issue=?",new Object[]{issue(20)});
                assertThrows(IllegalStateException.class,()->AtomRegimePolicyCP12.readConfirmedR24(db,rows.get(100),3));
                assertThrows(IllegalStateException.class,()->tx(db,()->RegimeSourceR24.verifySources(db,pit(rows,100),rows.get(100).openTime-10)));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void originalFreezeRequiresSourceAndAckEvenWithAValidCheckpoint()throws Exception{
        File f=file();
        String freeze=sha("freeze");
        Map<String,String> components=new TreeMap<>();
        for(String key:new String[]{"ast","model","features","development","protocol"})components.put(key,sha(key));
        Spec spec=new Spec(Type.FreezeMatrix,freeze,1,hash("CP12_FREEZE_PROOF_V1"));
        try{
            try(SQLiteDatabase db=open(f)){
                schema(db);
                tx(db,()->MatrixSourceRouterCP12.enqueueFreezeCP12(db,freeze,issue(20),sha("development"),components,456));
                assertThrows(IllegalStateException.class,()->MatrixReceiptReplayR24.verified(db,spec,issue(20),null));
                CheckpointCP4 cp=project(db);
                assertEquals(1,cp.sampleCount);
                assertTrue(decode(spec,cp.payload()).frozenComponents().equals(components));
            }
            try(SQLiteDatabase db=open(f)){
                CheckpointCP4 cp=readAtCP4(db,spec.matrixId,spec.manifest,issue(21));
                assertSame(cp,MatrixReceiptReplayR24.verified(db,spec,issue(20),cp));
                assertEquals(cp.payloadHash,MatrixReceiptReplayR24.verified(db,spec,issue(20),null).payloadHash);
                assertNull(MatrixReceiptReplayR24.verified(db,spec,issue(19),null));
                assertThrows(IllegalArgumentException.class,()->MatrixReceiptReplayR24.verified(db,spec,issue(21),cp));
                db.execSQL("DELETE FROM research_projection_ack_v2");
                assertThrows(IllegalStateException.class,()->MatrixReceiptReplayR24.verified(db,spec,issue(20),cp));
                db.execSQL("DELETE FROM research_matrix_input_cp12");
                assertThrows(IllegalStateException.class,()->MatrixReceiptReplayR24.verified(db,spec,issue(20),cp));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    static void audit(SQLiteDatabase db,String tag,int i,String spans){
        db.execSQL("INSERT INTO "+RuntimeResourceAuditR927.TABLE+" VALUES(?,?,?,?,?,?)",
                new Object[]{tag,issue(i),spans,sha("budget"),1234,577311294});
    }
    static Spec latency(String unit){
        return MatrixRegistrationR75.spec(Type.LatencyMatrix,"stage:FIT|unit:"+unit+"_MICROS|device:ANDROID|release:577311294");
    }
    @Test public void olderExecutionUsesItsOwnReceiptAndDoesNotUnexpireATerminalEvent()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            schema(db);
            db.execSQL("CREATE TABLE "+RuntimeResourceAuditR927.TABLE+"(execution_id TEXT PRIMARY KEY,target_issue TEXT,"
                    +"stage_samples TEXT,budget_hash TEXT,finished_at INTEGER,release_code INTEGER)");
            // Only the production cutoff query uses these issue keys, never any matrix values.
            db.execSQL("WITH RECURSIVE t(i) AS(VALUES(0) UNION ALL SELECT i+1 FROM t WHERE i<4999) "
                    +"INSERT INTO draws(issue,dirty) SELECT printf('202608%02d%04d',23+i/1440,1+i%1440),0 FROM t");
            Spec wall=latency("WALL"),cpu=latency("CPU");
            String first="CP12EX1|FIT|2510900|391500|125|SYNC;";
            audit(db,"old",4,first);audit(db,"late",1,"CP12EX1|FIT|7000|-1|0|QUEUE;");
            MatrixSourceRouterCP12.PreparedInput w=MatrixSourceRouterCP12.prepareLatencyCP12(db,wall);
            assertNotNull(w);
            tx(db,()->{
                MatrixSourceRouterCP12.commitPrepared(db,w,20);
                assertEquals(0,expireInputsCP12(db,21,16));
            });
            CheckpointCP4 one=project(db);
            assertEquals(2510,metrics(decode(wall,one.payload())).get("p50Micros")[0],0);
            CheckpointCP4 two=enqueue(db,MatrixSourceRouterCP12.prepareLatencyCP12(db,wall));
            assertEquals(issue(4),two.throughIssue);assertEquals(2,two.sampleCount);
            assertEquals(7,metrics(decode(wall,two.payload())).get("p50Micros")[0],0);
            CheckpointCP4 clock=enqueue(db,MatrixSourceRouterCP12.prepareLatencyCP12(db,cpu));
            assertEquals(391,metrics(decode(cpu,clock.payload())).get("p50Micros")[0],0);
            assertNull(MatrixSourceRouterCP12.prepareLatencyCP12(db,cpu));
            assertSame(two,MatrixReceiptReplayR24.verified(db,wall,issue(4),two));
            db.execSQL("UPDATE "+RuntimeResourceAuditR927.TABLE+" SET stage_samples=replace(stage_samples,'2510900','1122')");
            assertThrows(IllegalStateException.class,()->MatrixReceiptReplayR24.verified(db,wall,issue(4),two));
            audit(db,"tampered",5,first);
            MatrixSourceRouterCP12.PreparedInput later=MatrixSourceRouterCP12.prepareLatencyCP12(db,wall);
            assertNotNull(later);
            tx(db,()->MatrixSourceRouterCP12.commitPrepared(db,later,22));
            db.execSQL("DELETE FROM "+RuntimeResourceAuditR927.TABLE+" WHERE execution_id='tampered'");
            ProjectionFailureCP12 failed=assertThrows(ProjectionFailureCP12.class,
                    ()->prepareProjectionCP11(db,System.nanoTime()+30_000_000_000L));
            tx(db,()->{
                assertTrue(quarantineProjectionCP12(db,failed,23));
                assertEquals(1,expireInputsCP12(db,24,16));
            });
            assertEquals("1",value(db,"SELECT count(*) FROM research_matrix_terminal_cp12"));
            assertEquals("1",value(db,"SELECT count(*) FROM research_matrix_input_cp12 WHERE state='EXPIRED_ARCHIVE_REQUIRED'"));
            assertNull(prepareProjectionCP11(db,System.nanoTime()+30_000_000_000L));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
