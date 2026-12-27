package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.ModelSurfaceProviderR30.*;

/** One model and one immutable history for the whole target. All ten
 * natural distributions are required, including non-selected positions. */
final class AtomBoardR35 {
    private final FrozenModelRef model;
    private final FrozenNetwork decoder;
    private final long target;
    private final String history;
    private final Surface[] positions=new Surface[10];
    private final byte[] storage;
    private int next;
    private static final String ARTIFACT="SELECT feature_abi,weights,trained_through_ordinal,available_at "
            +"FROM r30_model_artifact WHERE model_hash=?";

    AtomBoardR35(SQLiteDatabase db,FrozenModelRef model,long target,String history){
        this.model=model;this.target=target;this.history=history;
        if(model==null||target<=model.trainedThroughOrdinal||history==null||history.isEmpty())
            throw new Blocked("TEN_POSITION_VERSION");
        // Resolve the original outside the writer. A stale RAM reference
        // must not repopulate an absent or damaged immutable artifact.
        storage=stored(db,model);
        if(storage==null||!Arrays.equals(CheckpointArtifactsR26.readOnlyOriginalR24(db,storage),model.weights()))
            throw new Blocked("TEN_POSITION_ARTIFACT");
        decoder=new FrozenNetwork(model);
    }
    private static byte[] stored(SQLiteDatabase db,FrozenModelRef model){
        try(Cursor c=db.rawQuery(ARTIFACT,new String[]{model.modelHash})){
            if(!c.moveToFirst()||!AtomNetSessionR30.ABI.equals(c.getString(0))||c.isNull(1)
                    ||c.getLong(2)!=model.trainedThroughOrdinal||c.getLong(3)!=model.availableAt)return null;
            byte[] original=c.getBlob(1);
            return c.moveToNext()?null:original;
        }
    }
    Prediction predict(Pit pit){
        if(pit==null||next>=10||pit.position!=next+1||pit.targetOrdinal!=target||!history.equals(pit.historyHash)
                ||pit.featureThroughOrdinal!=target-1)throw new Blocked("TEN_POSITION_ORDER");
        if(next>0&&(positions[0].featureAvailableAt!=pit.featureAvailableAt
                ||positions[0].deadlineAt!=pit.deadlineAt))throw new Blocked("TEN_POSITION_CLOCK");
        Prediction prediction=decoder.predict(pit);
        positions[next++]=prediction.surface;
        return prediction;
    }
    void guard(ResearchWriteQueueR27.Batch b){
        if(next!=10)throw new Blocked("TEN_POSITION_INCOMPLETE");
        b.guardAfter(this::check);
    }
    int check(SQLiteDatabase db){
        return next==10?check(db,model,target,history,positions,storage):-1;
    }
    // Both the published AtomNet and the policy consumer use the same
    // post-write check. Never substitute a reference with identical shape.
    static int check(SQLiteDatabase db,FrozenModelRef model,long target,String history,Surface[] positions,byte[] storage){
        if(positions.length!=10||!Arrays.equals(storage,stored(db,model)))return -1;
        String sql="SELECT position,probabilities,probability_hash,trained_through_ordinal,model_available_at,"
                +"feature_through_ordinal,feature_available_at,prepared_at,frozen_at,deadline_at "
                +"FROM r30_model_surface WHERE target_ordinal=? AND model_hash=? AND history_hash=? ORDER BY position";
        try(Cursor c=db.rawQuery(sql,new String[]{Long.toString(target),model.modelHash,history})){
            for(Surface expected:positions){
                if(!c.moveToNext()||c.getInt(0)!=expected.position
                        ||!Arrays.equals(c.getBlob(1),StoreR27.pack(expected.probabilities()))
                        ||!expected.probabilityHash.equals(c.getString(2))||c.getLong(3)!=expected.trainedThroughOrdinal
                        ||c.getLong(4)!=expected.modelAvailableAt||c.getLong(5)!=expected.featureThroughOrdinal
                        ||c.getLong(6)!=expected.featureAvailableAt||c.getLong(9)!=expected.deadlineAt)return -1;
                // Another lawful consumer may already have frozen the
                // identical surface. Preserve its earlier real receipt.
                long prepared=c.getLong(7),frozen=c.getLong(8);
                if(prepared<Math.max(expected.modelAvailableAt,expected.featureAvailableAt)
                        ||prepared>frozen||frozen>expected.frozenAt)return -1;
            }
            return c.moveToNext()?-1:0;
        }
    }
}
