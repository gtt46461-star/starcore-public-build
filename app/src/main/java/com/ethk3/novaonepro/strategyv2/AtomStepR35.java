package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Arrays;

/** The Adam transition, its numerical inputs and the exact parent and
 * successor must describe one and the same optimization. An ignored insert
 * is only idempotent after validating the original. */
final class AtomStepR35 {
    private final String run,dataset,publication,previous,next,role,key,input,proof,hash;
    private final long through;
    private final AtomNetR27.OptimizerStep change;
    AtomStepR35(String run,String dataset,String publication,String previous,String next,
                String role,String key,String input,long through,AtomNetR27.OptimizerStep step,String proof){
        this.run=run;this.dataset=dataset;this.publication=publication;this.previous=previous;
        this.next=next;this.role=role;this.key=key;this.input=input;this.through=through;
        change=step;this.proof=proof;hash=StatsR27.sha256(proof);
    }
    int check(SQLiteDatabase db){
        String sql="SELECT g.previous_state_hash,g.state_hash,g.dataset_hash,g.role,g.source_key,g.input_hash,"
            +"g.adam_step,g.sample_count,g.gradient_norm,g.parameter_change,g.batch_loss,g.recorded_at,"
            +"a.contract_hash,a.summary_json,m.payload_json FROM r34_atomnet_optimizer_step g "
            +"JOIN r30r1_analysis_run a ON a.run_id=? AND a.policy_hash=g.publication_id AND a.dataset_hash=g.dataset_hash "
            +"AND a.status='COMMITTED_PARAMETER_TRANSITION' AND a.role=? AND a.from_ordinal=? AND a.through_ordinal=a.from_ordinal "
            +"AND a.recorded_at=g.recorded_at JOIN r30r1_research_measure m ON m.run_id=a.run_id AND m.measure_key=a.policy_hash "
            +"AND m.kind='NEURAL_PARAMETER_TRANSITION' AND m.parent_hash=g.state_hash AND m.block_id='ACTUAL_ADAM_PARAMETER_BYTES' "
            +"AND m.from_ordinal=a.from_ordinal AND m.to_ordinal=a.through_ordinal AND m.evaluated_calendar_issues=0 "
            +"AND m.mean_gain IS NULL AND m.lower95 IS NULL AND m.upper95 IS NULL WHERE g.publication_id=?";
        String journalRole=SplitR27.TRAIN.equals(role)?"TRAIN":role;
        try(Cursor c=db.rawQuery(sql,new String[]{run,journalRole,Long.toString(through),publication})){
            if(!c.moveToFirst()||!previous.equals(c.getString(0))||!next.equals(c.getString(1))
                    ||!dataset.equals(c.getString(2))||!role.equals(c.getString(3))||!key.equals(c.getString(4))
                    ||!input.equals(c.getString(5))||c.getLong(6)!=change.adamStep||c.getLong(7)!=change.batchSize
                    ||c.getDouble(8)!=change.gradientNorm||c.getDouble(9)!=change.parameterChange
                    ||c.getDouble(10)!=change.batchLoss||c.getLong(11)<=0
                    ||!hash.equals(c.getString(12))||!proof.equals(c.getString(13))||!proof.equals(c.getString(14)))return -1;
            return c.moveToNext()?-1:0;
        }
    }
    // Compare the in-memory source with the actual durable parent before
    // consuming a gradient. Preserve genuine codec migrations when the two
    // canonical decoded sessions match exactly.
    static boolean sameParent(SQLiteDatabase db,String expected,byte[] original){
        if(expected.isEmpty())return false;
        if(StatsR27.sha256(original).equals(expected))return true;
        AtomNetSessionR30 disk=AtomNetStoreR30.restore(db);
        return disk!=null&&Arrays.equals(original,disk.encode())&&expected.equals(AtomNetPublicationR31.currentStateHash(db));
    }
    static void verifyCommitted(SQLiteDatabase db,AtomNetPublicationR31.Prepared prepared,
                                AtomNetSessionR30 expected,AtomStepR35 transition){
        if(db.inTransaction())throw new IllegalStateException("R35_ATOM_INDEPENDENT_READ");
        if(transition!=null&&transition.check(db)<0)throw new IllegalStateException("R35_ATOM_TRANSITION_READBACK");
        String current=AtomNetPublicationR31.currentStateHash(db);
        if(!prepared.stateHash.equals(current))throw new IllegalStateException("R35_ATOM_CHECKPOINT_HEAD");
        try(Cursor c=db.rawQuery("SELECT state_hash,previous_state_hash,dataset_hash,model_hash,weights_hash,"
                +"through_ordinal,materialized_samples FROM r31_atomnet_publication "
                +"WHERE publication_id=? AND owner=? AND status='PUBLISHED' AND published_at IS NOT NULL",
                new String[]{prepared.id,AtomNetSessionR30.OWNER})){
            if(!c.moveToFirst()||!current.equals(c.getString(0))||!prepared.previousStateHash.equals(c.getString(1))
                    ||!expected.datasetHash.equals(c.getString(2))||expected.trainedThroughOrdinal()!=c.getLong(5)
                    ||expected.materializedSamples!=c.getLong(6)||expected.consumableR31()!=(prepared.model!=null)
                    ||(prepared.model==null?(!c.isNull(3)||!c.isNull(4)):
                        !prepared.model.modelHash.equals(c.getString(3))||!prepared.model.weightsHash.equals(c.getString(4)))
                    ||c.moveToNext())throw new IllegalStateException("R35_ATOM_PUBLICATION_READBACK");
        }
        if(transition!=null||prepared.model!=null){
            AtomNetSessionR30 restored=AtomNetStoreR30.restore(db);
            if(restored==null||!current.equals(StatsR27.sha256(restored.encode()))
                    ||restored.trainer.net.updatesR24()!=expected.trainer.net.updatesR24()
                    ||!current.equals(AtomNetPublicationR31.currentStateHash(db)))
                throw new IllegalStateException("R35_ATOM_OPTIMIZER_READBACK");
        }
    }
}
