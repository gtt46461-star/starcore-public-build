package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Admission on the dataset owner's reader, after the writer has returned.
 * No chart values are ever used to train a policy. The chart cache stores only
 * the matching receipt, and is independently checked for publication. */
final class ReplayPinReadbackR24 {
    private ReplayPinReadbackR24(){}
    // A worker can be killed after durable publication but before installDatasetInput.
    // Select the original by its independent dataset header. Never take a hash
    // from a chart as an input selector, or choose between competing originals.
    static String pendingCommit(SQLiteDatabase db,String latest) {
        if(latest==null||ReplayDatasetBuildR341.read(db)!=null)return null;
        String hash;
        try(Cursor c=db.rawQuery("SELECT d.dataset_hash FROM r27_replay_dataset d "
                +"WHERE d.to_issue=? AND d.rows BETWEEN ? AND ? AND EXISTS "
                +"(SELECT 1 FROM r30r1_analysis_run p WHERE p.dataset_hash=d.dataset_hash "
                +"AND p.status='INPUT_DATASET_PINNED') LIMIT 2",
                new String[]{latest,String.valueOf(3*SplitR27.BLOCK),String.valueOf(RuntimeR27.DATASET_ROWS)})) {
            if(!c.moveToFirst())return null;
            hash=c.getString(0);
            if(c.moveToNext())return null;
        }
        Map<String,Object> projection=ReplayKnowledgeStoreR31.report(db);
        return hash!=null&&hash.equals(projection.get("datasetHash"))&&latest.equals(projection.get("lastIssue"))?hash:null;
    }

    static Map<String,Object> verify(SQLiteDatabase db,ReplayDatasetR27 data,long revision) {
        return verify(db,data,revision,true);
    }
    static Map<String,Object> verify(SQLiteDatabase db,ReplayDatasetR27 data,long revision,boolean current) {
        if(db.inTransaction())throw new IllegalStateException("R24_REPLAY_NOT_INDEPENDENT");
        return verifyLoaded(db,data,revision,current,ResearchInputPinR30R1.loadCurrentResult(db,data.datasetHash));
    }
    static Map<String,Object> verifyLoaded(SQLiteDatabase db,ReplayDatasetR27 data,long revision,boolean current,
            ResearchInputPinR30R1.LoadResult result) {
        if(db.inTransaction())throw new IllegalStateException("R24_REPLAY_NOT_INDEPENDENT");
        if(result.state!=ResearchInputPinR30R1.LoadState.READY)
            throw new IllegalStateException("R24_REPLAY_"+result.state.name());
        ResearchInputPinR30R1.Pin pin=result.pin;
        if(!data.datasetHash.equals(pin.data.datasetHash)||revision!=pin.revision||!data.provenanceHashR31.equals(pin.data.provenanceHashR31)
                ||data.rejectedRows!=0||pin.recordedAt<=0)
            throw new IllegalStateException("R24_REPLAY_WRONG_PIN");
        SplitR27 canonical=SplitR27.of(data,null);
        try(Cursor c=db.rawQuery("SELECT from_issue,to_issue,rows,segments,split FROM r27_replay_dataset WHERE dataset_hash=?",new String[]{data.datasetHash})){
            if(!c.moveToFirst())throw new IllegalStateException("R24_REPLAY_UNPUBLISHED_HEADER");
            if(!data.issues[0].equals(c.getString(0))||!data.issues[data.size()-1].equals(c.getString(1))
                    ||data.size()!=c.getInt(2)||data.segments()!=c.getInt(3)
                    ||!(canonical.describe().equals(c.getString(4))||SplitR27.of(data,Collections.singleton(canonical.holdoutBlock)).describe().equals(c.getString(4))))
                throw new IllegalStateException("R24_REPLAY_WRONG_HEADER");
        }
        Map<String,Object> projection=ReplayKnowledgeStoreR31.report(db);
        boolean matching=data.datasetHash.equals(projection.get("datasetHash"))
                &&Long.valueOf(revision).equals(projection.get("sourceRevision"));
        if(current&&!matching)
            throw new IllegalStateException("R24_REPLAY_PUBLICATION_"+projection.get("status"));
        ResearchInputPinR30R1.requirePinned(db,pin);
        long readAt=System.currentTimeMillis();
        if(readAt<pin.recordedAt)throw new IllegalStateException("R24_REPLAY_CLOCK_REGRESSED");
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("dataset",data.datasetHash);m.put("pinContract",pin.contract);m.put("revision",revision);
        m.put("originalRecordedAt",pin.recordedAt);m.put("observedCommittedAt",readAt);
        m.put("commitTimeExact",false);m.put("publishedMetadata",matching?projection.get("metadataHash"):null);
        m.put("mode",current?"PUBLISH":"REOPEN_CURSOR");
        m.put("clockPolicy",data.legacyIdentityR31?"UNKNOWN_LEGACY_CONTROL":"RECORDED_REPLAY_ONLY");
        m.put("nextConsumer","r27-evolution");m.put("forecastEvidence",false);
        return Collections.unmodifiableMap(m);
    }
}
