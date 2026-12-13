package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Disposable model with synthetic calendar rows. No REAL or future qualification. */
@RunWith(AndroidJUnit4.class)
public class MatrixFreezeR24AndroidTest {
    static final long BASE=3092178L;
    static final String MODEL=StatsR27.sha256("controlled calendar");
    static final ModelLiveSU2.Decision act=new ModelLiveSU2.Decision(0,1,7,true,.22,.3);
    static void tx(SQLiteDatabase db,Runnable work){
        db.beginTransaction();
        try{work.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static long scalar(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    static CommitteeSU2 committee(){
        ModelGenomeSU2 model=new ModelGenomeSU2(Collections.singletonList(ModelEvolutionSU2.defaultAtomNet()),
                "STATIC",false,"MASS",.15,.2,true);
        return new CommitteeSU2(Collections.singletonList(model),.15);
    }
    static int[][] history(int count){
        int[][] rows=new int[count][10];Random r=new Random(4182);
        for(int[] row:rows)for(int i=0;i<10;i++){int at=r.nextInt(i+1);row[i]=row[at];row[at]=i+1;}
        return rows;
    }
    static MatrixSnapshotSU2.Data data(CommitteeSU2 model,int extra){
        ModelReplaySU2.Library lib=new ModelReplaySU2.Library(history(256+extra),16L<<20,MODEL,BASE+extra,null);
        return MatrixSnapshotSU2.capture(model,lib,BASE+extra);
    }
    static EventFrameSU1 frame(int extra,int gap){
        int[][] rows=history(256+extra);
        int offset=rows.length-20;
        long[] issues=new long[20],available=new long[20];
        for(int i=0;i<20;i++){
            long seq=BASE-19+extra+i+(i>=gap?1:0);
            issues[i]=Long.parseLong(TargetIssueResolver.fromSequenceOrdinalSU1(seq));available[i]=seq>BASE?1500:500;
        }
        return new EventFrameSU1(Long.parseLong(TargetIssueResolver.fromSequenceOrdinalSU1(BASE+extra+3)),
                2000,1900,"fixture",issues,available,Arrays.copyOfRange(rows,offset,rows.length));
    }
    static void initialize(SQLiteDatabase db){
        tx(db,()->{
            for(String sql:StrategySchemaSU2.DDL)db.execSQL(sql);
            MatrixStoreSU2.ensureMetadata(db);
            MatrixStoreSU2.ensureMetadata(db);
        });
        assertTrue(MatrixFreezeR24.ready(db));
    }
    private static MatrixFreezeR24.Page read(SQLiteDatabase db,String key,int through,EventFrameSU1 f)throws Exception{
        return MatrixFreezeR24.prepare(db,MatrixFreezeR24.load(db,key,BASE+through),f,f.history());
    }
    @Test public void delayedPublicationDoesNotStealAnActionAndWritesRollbackAsOne()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();CommitteeSU2 model=committee();String key=model.key();
        MatrixSnapshotSU2.Data a=data(model,0),b=data(model,1);
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                initialize(db);
                tx(db,()->MatrixStoreSU2.save(db,key,BASE,a,900));
                tx(db,()->ModelStoreSU2.insertDecision(db,key,BASE+1,act,950,1200));
                tx(db,()->MatrixFreezeR24.available(db,key,BASE,1000));
                tx(db,()->ModelStoreSU2.insertDecision(db,key,BASE+1,act,950,1200));
                assertEquals(0,scalar(db,"SELECT count(*) FROM "+MatrixFreezeR24.FREEZE));
                tx(db,()->ModelStoreSU2.insertDecision(db,key,BASE+2,act,1300,1450));
                assertEquals(BASE,scalar(db,"SELECT checkpoint_sequence FROM "+MatrixFreezeR24.FREEZE));
                // A later publication can carry an earlier clock after a wall-clock step.
                tx(db,()->MatrixStoreSU2.save(db,key,BASE+1,b,1201));
                tx(db,()->MatrixFreezeR24.available(db,key,BASE+1,1250));
                tx(db,()->ModelStoreSU2.insertDecision(db,key,BASE+2,act,1300,1450));
                assertEquals(BASE,scalar(db,"SELECT checkpoint_sequence FROM "+MatrixFreezeR24.FREEZE));
                MatrixFreezeR24.Page until=read(db,key,0,frame(2,20));
                assertEquals(BASE+1,until.end);
                tx(db,()->until.write(db,1700));
                assertEquals("SU2_MATRIX_WAITING_SETTLEMENT",read(db,key,0,frame(2,20)).status);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals("SU2_MATRIX_WAITING_CONTIGUOUS_HISTORY",read(db,key,0,frame(2,19)).status);
                EventFrameSU1 known=frame(2,20);
                int[] original=known.history()[19];
                tx(db,()->assertEquals(0,ModelStoreSU2.settle(db,BASE+2,original,1449)));
                tx(db,()->assertEquals(1,ModelStoreSU2.settle(db,BASE+2,original,1600)));
                tx(db,()->assertEquals(0,ModelStoreSU2.settle(db,BASE+2,original,1601)));
                MatrixFreezeR24.Page actual=read(db,key,0,known);
                assertEquals(1,actual.used);assertEquals("FACTOR_SUPPORT_CHANGED",actual.actions.get(0).effect);
                assertEquals(0,read(db,key,1,known).actions.size());
                assertThrows(IllegalStateException.class,()->tx(db,()->{actual.write(db,1700);throw new IllegalStateException("fixture");}));
                assertEquals(0,scalar(db,"SELECT count(*) FROM "+MatrixFreezeR24.FREEZE+" WHERE proof_hash IS NOT NULL"));
                tx(db,()->actual.write(db,1700));
                assertThrows(IllegalArgumentException.class,()->tx(db,()->actual.write(db,1800)));
                assertEquals("SU2_MATRIX_UP_TO_DATE",read(db,key,0,known).status);
                assertEquals(1,scalar(db,"SELECT sum(consumed_actions) FROM su2_matrix_snapshot"));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                Map<String,Object> actual=MatrixFreezeR24.inventory(db);
                assertEquals(2,actual.get("currentValidProductsR24"));
                assertEquals(1,actual.get("currentConsumedActionsR24"));
                assertEquals(1,actual.get("changedSupportLowerBoundR24"));
                assertEquals(true,actual.get("matrixScopeCompleteR24"));
                db.execSQL("UPDATE su2_matrix_snapshot SET stats_json='{}' WHERE checkpoint_sequence="+BASE);
                assertThrows(IllegalArgumentException.class,()->MatrixFreezeR24.load(db,key,BASE));
                assertNull(MatrixFreezeR24.inventory(db).get("currentConsumedActionsR24"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void oneDamagedDocumentDoesNotSuppressIndependentOriginals()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();CommitteeSU2 model=committee();String key=model.key();
        MatrixSnapshotSU2.Data a=data(model,0),b=data(model,1);
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            initialize(db);
            tx(db,()->{
                MatrixStoreSU2.save(db,key,BASE,a,900);MatrixFreezeR24.available(db,key,BASE,1000);
                MatrixStoreSU2.save(db,key,BASE+1,b,1100);MatrixFreezeR24.available(db,key,BASE+1,1200);
                db.execSQL("UPDATE su2_matrix_snapshot SET snapshot_json='{' WHERE checkpoint_sequence="+(BASE+1));
            });
            org.json.JSONArray rows=new org.json.JSONObject(MatrixStoreSU2.report(db)).getJSONArray("snapshots");
            assertEquals(2,rows.length());
            assertEquals("INVALID_ORIGINAL",rows.getJSONObject(0).getString("status"));
            assertTrue(rows.getJSONObject(1).has("checkedAssociationR24"));
            assertTrue(MatrixStoreSU2.render(db).contains("校验未通过"));
            assertEquals(1,MatrixFreezeR24.inventory(db).get("verifiedOriginalCountR24"));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void numericallyInertCoefficientsAreReadButEarnNoChangedSupport()throws Exception{
        ModelGenomeSU2.Member original=ModelEvolutionSU2.defaultAtomNet();
        Map<String,String> parameters=new TreeMap<>(original.params);
        parameters.put("lr","1e-25");
        ModelGenomeSU2.Member stationary=new ModelGenomeSU2.Member(original.kind,parameters,1);
        ModelGenomeSU2 member=new ModelGenomeSU2(Collections.singletonList(stationary),"STATIC",false,"MASS",.15,.2,true);
        CommitteeSU2 model=new CommitteeSU2(Collections.singletonList(member),.15);
        String key=model.key();
        File file=ResearchDutyR24AndroidTest.file();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            initialize(db);
            MatrixSnapshotSU2.Data a=data(model,0);
            tx(db,()->MatrixStoreSU2.save(db,key,BASE,a,900));
            tx(db,()->MatrixFreezeR24.available(db,key,BASE,1000));
            tx(db,()->ModelStoreSU2.insertDecision(db,key,BASE+1,act,1050,1200));
            EventFrameSU1 known=frame(1,20);
            tx(db,()->assertEquals(1,ModelStoreSU2.settle(db,BASE+1,known.history()[19],1600)));
            MatrixFreezeR24.Page page=read(db,key,0,known);
            assertEquals(1,page.used);
            assertEquals("NO_K3_SUPPORT_CONTRAST",page.actions.get(0).effect);
            assertEquals("{}",page.stats);
            tx(db,()->page.write(db,1900));
            Map<?,?> counts=MatrixFreezeR24.inventory(db);
            assertEquals(1,counts.get("currentConsumedActionsR24"));assertEquals(0,counts.get("changedSupportLowerBoundR24"));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void cannotGrantLateUnboundDecisionsOrRetrospectiveGrades()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();CommitteeSU2 model=committee();String key=model.key();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            initialize(db);
            MatrixSnapshotSU2.Data a=data(model,0);
            tx(db,()->MatrixStoreSU2.save(db,key,BASE,a,900));
            assertNull(MatrixFreezeR24.load(db,key,BASE));
            tx(db,()->MatrixFreezeR24.available(db,key,BASE,1000));
            tx(db,()->ModelStoreSU2.insertDecision(db,key,BASE+1,act,950,1200));
            tx(db,()->ModelStoreSU2.insertDecision(db,key,BASE+2,new ModelLiveSU2.Decision(0,1,7,false,.22,.3),1150,1450));
            tx(db,()->ModelStoreSU2.insertDecision(db,MODEL,BASE+2,act,1150,1450));
            assertEquals(0,scalar(db,"SELECT count(*) FROM "+MatrixFreezeR24.FREEZE));
            MatrixFreezeR24.Page page=read(db,key,0,frame(2,20));
            assertEquals(0,page.used);tx(db,()->page.write(db,1900));
            assertEquals(0,MatrixFreezeR24.inventory(db).get("currentConsumedActionsR24"));
            db.execSQL("UPDATE su2_matrix_snapshot SET factors_blob=zeroblob(16)");
            assertEquals(false,MatrixFreezeR24.inventory(db).get("matrixScopeCompleteR24"));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
