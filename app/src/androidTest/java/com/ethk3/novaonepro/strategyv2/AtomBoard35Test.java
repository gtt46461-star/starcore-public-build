package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ModelSurfaceProviderR30.*;

public final class AtomBoard35Test {
    static final String HISTORY=StatsR27.sha256("frozen before the target"),TARGET="202612250528";
    static final long ORDINAL=com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1(TARGET);
    static FrozenModelRef model(){return new FrozenModelRef(new AtomNetR27(12,35).encode(),ORDINAL-2,1100);}
    static void schema(SQLiteDatabase db,FrozenModelRef model){
        for(String ddl:ModelSurfaceStoreR30.DDL)db.execSQL(ddl);
        for(String ddl:AtomNetStoreR30.DDL)db.execSQL(ddl);
        db.execSQL("INSERT INTO r30_model_artifact VALUES(?,?,?,?,?)",new Object[]{model.modelHash,AtomNetSessionR30.ABI,
            model.storedWeightsR31(),model.trainedThroughOrdinal,model.availableAt});
    }
    static Pit input(int k){
        return new Pit(ORDINAL,ORDINAL-1,k,HISTORY,AtomNetR27.positionedInput(new double[]{.2,.3*k},k),
                1250,1400+k,1500+k,120000);
    }
    static boolean turn(SQLiteDatabase db,FrozenModelRef model)throws Exception{
        var b=new ResearchWriteQueueR27.Batch();
        var board=new AtomBoardR35(db,model,ORDINAL,HISTORY);
        for(int k=1;k<=10;k++){
            var prediction=board.predict(input(k));
            Surface s=prediction.surface;
            double[] x=AtomNetR27.positionedInput(new double[]{.2,.3*k},k);
            var independentlyDecoded=AtomNetR27.decode(model.weights()).forward(x,null);
            assertArrayEquals(independentlyDecoded.pClass,s.probabilities(),0.);
            assertEquals(independentlyDecoded.pHit,prediction.hit,0.);
            assertEquals(predict(input(k),model).probabilityHash,s.probabilityHash);
            ModelSurfaceStoreR30.surface(b,s,k==1?model:null);
        }
        board.guard(b);
        return AtomStep35Test.transaction(db,b);
    }
    @Test public void missingOneSurfaceMustNotCommitTheOtherNine()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var m=model();schema(db,m);
            db.execSQL("CREATE TRIGGER lost BEFORE INSERT ON r30_model_surface WHEN NEW.position=7 BEGIN SELECT RAISE(IGNORE); END");
            assertFalse("partial surface accepted",turn(db,m));
            assertEquals("0",AtomLedgerR24AndroidTest.count(db,"r30_model_surface"));
        }
    }
    @Test public void conflictingFirstOriginalCannotBeCountedAsSuccessfulPublication()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var m=model();schema(db,m);assertTrue(turn(db,m));
            db.execSQL("UPDATE r30_model_surface SET probabilities=zeroblob(80) WHERE position=3");
            assertFalse("the conflicting BLOB was accepted",turn(db,m));
        }
    }
    @Test public void ninthPositionCannotPublishAndInputsMustUseTheSameClockHistoryAndTarget(){
        try(var db=SQLiteDatabase.create(null)){
            var m=model();schema(db,m);
            var board=new AtomBoardR35(db,m,ORDINAL,HISTORY);
            for(int k=1;k<=9;k++)board.predict(input(k));
            assertThrows(Blocked.class,()->board.guard(new ResearchWriteQueueR27.Batch()));
            assertThrows(Blocked.class,()->board.predict(input(9)));
            double[] x=AtomNetR27.positionedInput(new double[]{.2,3},10);
            for(Pit bad:new Pit[]{new Pit(ORDINAL+1,ORDINAL,10,HISTORY,x,1250,1410,1510,120000),
                new Pit(ORDINAL,ORDINAL-1,10,HISTORY,x,1251,1410,1510,120000),
                new Pit(ORDINAL,ORDINAL-1,10,HISTORY+"1",x,1250,1410,1510,120000)})
                assertThrows(Blocked.class,()->board.predict(bad));
            board.predict(input(10));board.guard(new ResearchWriteQueueR27.Batch());
            assertThrows(Blocked.class,()->board.predict(input(10)));
        }
    }
    @Test public void noRepairFromStaleInMemoryWeightsOrPreviousClock()throws Exception{
        for(String edit:new String[]{"feature_abi='altered'","weights=zeroblob(10)","available_at=1111",
                "trained_through_ordinal=trained_through_ordinal+1","model_hash='removed'"})
            try(var db=SQLiteDatabase.create(null)){
                var m=model();schema(db,m);
                var board=new AtomBoardR35(db,m,ORDINAL,HISTORY);
                for(int i=1;i<=10;i++)board.predict(input(i));
                assertTrue(turn(db,m));assertEquals(0,board.check(db));
                db.execSQL("UPDATE r30_model_artifact SET "+edit);
                assertEquals(-1,board.check(db));
                assertThrows(Blocked.class,()->turn(db,m));
            }
    }
    @Test public void intactCountsCannotHideCorruptHitHeadsAndModelVersions()throws Exception{
        for(String edit:new String[]{"p_class_json='[]'","p_hit=.125","model_hash='wrong'",
                "frozen_at=frozen_at+1","trained_through_ordinal=trained_through_ordinal-1"})
            try(var db=SQLiteDatabase.create(null)){
                var m=model();schema(db,m);
                String[] rows=new String[10];double[] hits=new double[10];
                var board=new AtomBoardR35(db,m,ORDINAL,HISTORY);
                for(int k=0;k<10;k++){
                    var p=board.predict(input(k+1));
                    var row=new ArrayList<Double>();
                    for(double v:p.surface.probabilities())row.add(v);
                    hits[k]=p.hit;rows[k]=JsonR27.write(row);
                    db.execSQL("INSERT INTO r30_atomnet_forecast VALUES(?,?,?,?,?,?,?,?)",
                         new Object[]{TARGET,k+1,m.modelHash,ORDINAL-2,rows[k],hits[k],1600L,120000L});
                }
                assertTrue(AtomPredrawR24.sameForecast(db,TARGET,m.modelHash,ORDINAL-2,1600,120000,rows,hits));
                db.execSQL("UPDATE r30_atomnet_forecast SET "+edit+" WHERE position=9");
                assertEquals("10",AtomLedgerR24AndroidTest.count(db,"r30_atomnet_forecast"));
                assertFalse(edit,AtomPredrawR24.sameForecast(db,TARGET,m.modelHash,ORDINAL-2,1600,120000,rows,hits));
            }
    }
}
