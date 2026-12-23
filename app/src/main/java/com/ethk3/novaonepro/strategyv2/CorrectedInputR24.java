package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.strategyv2.EvolutionPublicationStoreR31.CursorState;

/**
 * Recovery ONLY. The former batch has an immutable original but a later
 * correction revoked it. Reopen it in a private cache only to validate the
 * old cursor and retire its work. Never install it as a published input,
 * score pending candidates, refresh observers or infer past outcomes.
 */
final class CorrectedInputR24 {
    final EvolutionLoopR27 boundary;
    final TypedDeliveryR24 transfers;
    private final String dataset,contract,original;
    private final long first,last,revision,at;
    private CorrectedInputR24(EvolutionLoopR27 restored,TypedDeliveryR24 transfers,
            ResearchInputPinR30R1.Pin pin,String bytes){
        this.boundary=restored;
        this.transfers=transfers;
        this.dataset=pin.data.datasetHash;
        this.contract=pin.contract;
        this.original=bytes;
        this.first=pin.data.ordinals[0];
        this.last=pin.data.ordinals[pin.data.size()-1];
        this.revision=pin.revision;
        this.at=pin.recordedAt;
    }
    static boolean eligible(CursorState cursor,ResearchInputPinR30R1.LoadState state){
        return state==ResearchInputPinR30R1.LoadState.SOURCE_INVALIDATED
                &&cursor!=null&&cursor.exists&&RuntimeR27.LOOP.equals(cursor.loop)
                &&cursor.dataset.matches("[a-f0-9]{64}")&&cursor.generation>=0&&cursor.generation<Integer.MAX_VALUE
                &&cursor.step>=2&&cursor.step<=9;
    }
    static CorrectedInputR24 retire(SQLiteDatabase db,CursorState cursor,FeatureCacheR27 replacement){
        if(replacement==null||replacement.readbackR24()==null||cursor.dataset.equals(replacement.data.datasetHash)
                ||!eligible(cursor,ResearchInputPinR30R1.currentSourceState(db,cursor.dataset))
                ||!cursor.currentR24(db)||ResearchInputPinR30R1.currentSourceState(db,replacement.data.datasetHash)
                !=ResearchInputPinR30R1.LoadState.READY)throw new ResearchStoreR30R1.StaleResearch();
        ResearchInputPinR30R1.Pin pin=ResearchInputPinR30R1.load(db,cursor.dataset);
        if(pin==null)throw new ResearchStoreR30R1.StaleResearch();
        String original=EvolutionPublicationStoreR31.resolveSnapshot(db,cursor.snapshot);
        try(FeatureCacheR27 archived=new FeatureCacheR27(pin.data,8)){
            EvolutionLoopR27 restored=EvolutionLoopR27.restore(original,new EvolutionLoopR27.Config(),
                    archived,null,System::currentTimeMillis);
            boolean keep=false;
            try{
                if(restored.generation!=cursor.generation||restored.step!=cursor.step||restored.rng.state!=cursor.rng)
                    throw new IllegalStateException("R24_REVOKED_CURSOR_MISMATCH");
                TypedDeliveryR24 transfers=restored.closingInvalidTransfersR24(db);
                CorrectedInputR24 result=new CorrectedInputR24(restored,transfers,pin,original);
                result.requireRetired(db);
                restored.restartInvalidDevelopmentInput();
                restored.rebind(replacement);
                keep=true;
                return result;
            }finally{if(!keep)restored.close();}
        }
    }
    // Fence a racing correction/repin against the very same immutable run.
    void requireRetired(SQLiteDatabase db){
        ResearchInputPinR30R1.requireReady(db);
        try(Cursor row=db.rawQuery("SELECT run_id,source_revision,contract_hash,recorded_at,("+
                ResearchInputPinR30R1.validRunSql("p")+") FROM r30r1_analysis_run p WHERE dataset_hash=? AND status=? "+
                "ORDER BY source_revision DESC,run_id DESC LIMIT 1",new String[]{dataset,ResearchInputPinR30R1.STATUS})){
            if(!row.moveToFirst()||!ResearchInputPinR30R1.id(dataset,revision).equals(row.getString(0))
                    ||row.getLong(1)!=revision||!contract.equals(row.getString(2))||row.getLong(3)!=at
                    ||row.isNull(4)||row.getInt(4)!=0)throw new ResearchStoreR30R1.StaleResearch();
        }
    }
    void archive(ResearchWriteQueueR27.Batch b){
        b.guardBefore(db->{requireRetired(db);return 0;});
        // Compute once outside the writer. A retired inline cursor can span many pages.
        String id=StatsR27.sha256("INVALID_INPUT_CURSOR|"+original),digest=StatsR27.sha256(original);
        b.add("INSERT OR IGNORE INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                id,dataset,StatsR27.sha256("RECOVERY_CURSOR"),"SELECT",BuildConfig.SOURCE_COMMIT_R26,0,first,last,
                digest,"INVALID_INPUT_CURSOR_PRESERVED",original,System.currentTimeMillis());
        b.guardAfter(db->{
            try(Cursor row=db.rawQuery("SELECT 1 FROM r30r1_analysis_run WHERE run_id=? AND dataset_hash=? "+
                    "AND status='INVALID_INPUT_CURSOR_PRESERVED' AND contract_hash=?",new String[]{id,dataset,digest})){
                if(!row.moveToFirst())throw new IllegalStateException("R24_REVOKED_INPUT_NOT_PRESERVED");
            }
            return 0;
        });
    }
}
