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
    static void schema(SQLiteDatabase db){
        tx(db,()->{
            db.execSQL("CREATE TABLE research_fixed_pair_r932(target_issue TEXT,position INTEGER,window_id TEXT)");
            db.execSQL("CREATE TABLE research_fixed_window_r932(structural_hash TEXT,window_id TEXT)");
            db.execSQL("CREATE TABLE research_row_revision_v2(generation INTEGER PRIMARY KEY AUTOINCREMENT,"
                    +"source_table TEXT,source_rowid INTEGER,UNIQUE(source_table,source_rowid))");
            CanonicalSchemaCP12.installMatrix(db);
            db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,fetch_time INTEGER,"
                    +"n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty INTEGER)");
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            db.execSQL("CREATE TABLE research_matrix_checkpoint_v2(matrix_id TEXT PRIMARY KEY,matrix_type TEXT,"
                    +"partition_key TEXT,window_size INTEGER,feature_manifest_hash TEXT,schema_hash TEXT,version INTEGER,"
                    +"through_issue TEXT,last_receipt TEXT,payload_codec TEXT,payload BLOB,payload_hash TEXT,"
                    +"sample_count INTEGER,updated_at INTEGER)");
            db.execSQL("CREATE TABLE research_projection_ack_v2(consumer TEXT,source_hash TEXT,result_hash TEXT,"
                    +"through_issue TEXT,created_at INTEGER,PRIMARY KEY(consumer,source_hash))");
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
}
