package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ModelSurfaceProviderR30.*;

/** Controlled version-selection and failure fixtures, no real orders. */
public class BoardArchiveR24AndroidTest {
    static FrozenModelRef ref(ReplayDatasetR27 d,int row,int seed){
        return new FrozenModelRef(new AtomNetR27(12,seed).encode(),d.ordinals[row-1],900);
    }
    static void issue(SQLiteDatabase db,ReplayDatasetR27 d,int row,FrozenModelRef m,
                      int start,int end,int base){
        String h=historyHash(d,row);
        var b=new ResearchWriteQueueR27.Batch();
        for(int p=start;p<=end;p++){
            var x=AtomNetR27.positionedInput(new double[]{.2,.7},p);
            var s=predict(new Pit(d.ordinals[row],d.ordinals[row-1],p,h,x,
                    1100,base+p,base+p,200000),m);
            ModelSurfaceStoreR30.surface(b,s,p==start?m:null);
        }
        NeuralReadR24AndroidTest.run(db,b);
    }
    @Test public void chooseEarliestCompleteBoardWithoutChangingOldSingleEdgesOrPinnedModels(){
        var d=ReplayDatasetR27.synthetic(502,91234,null);
        int row=d.size()-2;
        try(var db=SQLiteDatabase.create(null);var f=new FeatureCacheR27(d)){
            for(String sql:ModelSurfaceStoreR30.DDL)db.execSQL(sql);
            var a=ref(d,row,7);var b=ref(d,row,17);var c=ref(d,row,27);
            // The version seen earliest finishes last. Insert out of time order.
            issue(db,d,row,a,6,10,1700);issue(db,d,row,b,1,10,1300);
            issue(db,d,row,c,1,10,1600);issue(db,d,row,a,1,5,1200);
            var old=ModelSurfaceStoreR30.archived(db,d);old.bind(f);
            assertEquals(a.modelHash,f.modelSurface(row,1).modelHash);
            assertEquals(b.modelHash,f.modelSurface(row,10).modelHash);
            assertTrue(BoardNeuralR24.read(f,row,null));
            for(int i=1;i<=10;i++)assertEquals(b.modelHash,f.boardSurfaceR24(row,i).modelHash);
            long future=System.currentTimeMillis()+120000;
            ModelSurfaceStoreR30.prepareLive(old,f,future,c,false);
            assertTrue(BoardNeuralR24.read(f,row,null));
            assertEquals(b.modelHash,f.boardSurfaceR24(row,1).modelHash);
            for(var model:new FrozenModelRef[]{a,b,c}){
                ModelSurfaceStoreR30.prepareLive(old,f,future,model,true);
                assertTrue(BoardNeuralR24.read(f,row,null));
                for(int i=1;i<=10;i++)assertEquals(model.modelHash,f.boardSurfaceR24(row,i).modelHash);
            }
            db.execSQL("UPDATE r30_model_surface SET probability_hash='bad' WHERE model_hash=? AND position=6",new Object[]{b.modelHash});
            ModelSurfaceStoreR30.bindHistorical(db,f);
            assertTrue(BoardNeuralR24.read(f,row,null));
            assertEquals(c.modelHash,f.boardSurfaceR24(row,3).modelHash);
        }
    }
    @Test public void disjointHalvesOrBrokenClocksCannotSynthesizeOneBoard(){
        var d=ReplayDatasetR27.synthetic(58,77,null);
        int row=d.size()-1;
        try(var db=SQLiteDatabase.create(null);var f=new FeatureCacheR27(d)){
            for(String sql:ModelSurfaceStoreR30.DDL)db.execSQL(sql);
            var a=ref(d,row,11);var b=ref(d,row,23);
            issue(db,d,row,a,1,5,1200);issue(db,d,row,b,6,10,1300);
            ModelSurfaceStoreR30.bindHistorical(db,f);
            for(int i=1;i<=10;i++)assertNotNull(f.modelSurface(row,i));
            assertFalse(BoardNeuralR24.read(f,row,null));
            issue(db,d,row,a,6,10,1400);
            db.execSQL("UPDATE r30_model_surface SET feature_available_at=1101 WHERE model_hash=? AND position=10",new Object[]{a.modelHash});
            ModelSurfaceStoreR30.bindHistorical(db,f);
            assertFalse(BoardNeuralR24.read(f,row,null));
            db.execSQL("UPDATE r30_model_surface SET feature_available_at=1100 WHERE position=10");
            db.execSQL("UPDATE r30_model_surface SET probabilities=x'00' WHERE model_hash=? AND position=1",new Object[]{a.modelHash});
            ModelSurfaceStoreR30.bindHistorical(db,f);
            assertNull(f.modelSurface(row,1));
            assertFalse(BoardNeuralR24.read(f,row,null));
        }
    }
}
