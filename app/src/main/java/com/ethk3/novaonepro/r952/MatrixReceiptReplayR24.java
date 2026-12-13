package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.CheckpointCP4;

/** Read-only. Stored evidence requires its input and projection receipt even on a direct cache hit. */
final class MatrixReceiptReplayR24 {
    private MatrixReceiptReplayR24(){}
    static CheckpointCP4 verified(SQLiteDatabase db, Spec spec, String through, CheckpointCP4 cached) {
        if(!TargetIssueResolver.isValid(through))throw new IllegalArgumentException("MATRIX_RECEIPT_THROUGH");
        if(cached!=null&&(!spec.matrixId.equals(cached.matrixId)||!cached.schemaHash.equals(SCHEMA_HASH)
                || !through.equals(cached.throughIssue)))throw new IllegalArgumentException("MATRIX_RECEIPT_SCOPE");
        boolean events=spec.type==Type.LatencyMatrix||spec.type==Type.FailureMatrix;
        // A recovery can reference a retained failure. Never silently drop an unmatched recovery.
        int bound=(spec.type==Type.FailureMatrix||spec.type==Type.DriftMatrix)?spec.window*2:spec.window;
        long first=events?0:Math.max(0,MatrixSourceRouterCP12.issueOrdinal(through)-bound+1);
        String sql="SELECT * FROM (SELECT i.source_issue,i.source_ordinal,i.source_receipt_hash,i.input_payload,"
                +"i.input_hash,i.proof_hash,i.state,a.result_hash,a.through_issue FROM research_matrix_input_cp12 i "
                +"LEFT JOIN research_projection_ack_v2 a ON a.consumer=? AND a.source_hash=i.source_receipt_hash "
                +"WHERE i.matrix_id=? AND i.source_issue<=? AND i.source_ordinal>=? "
                +"ORDER BY i.source_ordinal DESC,i.source_receipt_hash DESC LIMIT ?) "
                +"ORDER BY source_ordinal,source_receipt_hash";
        String[] args={"MATRIX_CP4/"+spec.matrixId,spec.matrixId,through,Long.toString(first),Integer.toString(bound)};
        State replay=empty(spec);
        String last="",receipt="",result="";
        try(Cursor c=db.rawQuery(sql,args)){
            while(c.moveToNext()){
                String issue=c.getString(0),proof=c.getString(5),watermark=c.getString(8);
                long ordinal=c.getLong(1);
                receipt=c.getString(2);result=c.getString(7);
                byte[] payload=c.getBlob(3);
                if(!"DONE".equals(c.getString(6))||!digest(result)||!digest(receipt)||!digest(proof)
                        ||!TargetIssueResolver.isValid(issue)||!TargetIssueResolver.isValid(watermark)
                        ||watermark.compareTo(issue)<0||watermark.compareTo(through)>0
                        ||!events&&(ordinal!=MatrixSourceRouterCP12.issueOrdinal(issue)||!issue.equals(watermark)))
                    throw new IllegalStateException("WAIT_MATRIX_ORIGINAL_RECEIPT");
                String input=hash("CP12_MATRIX_INPUT|"+spec.matrixId+'|'+issue+'|'+ordinal+'|'+receipt+'|'+proof+'|'+bytesHash(payload));
                if(!input.equals(c.getString(4)))throw new IllegalStateException("MATRIX_REPLAY_INPUT_CORRUPT");
                if(spec.type==Type.LatencyMatrix)MatrixLatencyR24.check(db,spec,issue,ordinal,receipt,proof,payload);
                Sample sample=sampleFromBytes(payload);
                Map<String,String> components=componentsFromBytes(payload);
                if(!Arrays.equals(payload,sampleBytes(sample,components))||spec.type!=Type.FreezeMatrix&&!components.isEmpty())
                    throw new IllegalStateException("MATRIX_REPLAY_INPUT_ENCODING");
                apply(replay,ordinal,sample,components);
                last=watermark;
            }
        }
        if(!through.equals(last)){
            if(cached==null)return null;
            throw new IllegalStateException("WAIT_MATRIX_ORIGINAL_RECEIPT");
        }
        if(cached==null)return new CheckpointCP4(spec.type.name(),spec.partition,spec.window,spec.manifest,
                SCHEMA_HASH,0,through,receipt,replay.samples(),encode(replay));
        // Rolling floating accumulators can differ in the last bit after eviction. Check the canonical
        // samples and bindings exactly. decode independently verifies sufficient statistics and bounds.
        State stored=decode(spec,cached.payload());
        if(!receipt.equals(cached.lastReceipt)||!result.equals(cached.payloadHash)
                ||cached.sampleCount!=replay.samples()||stored.samples()!=replay.samples()
                ||stored.throughOrdinal()!=replay.throughOrdinal()||!stored.frozenComponents().equals(replay.frozenComponents()))
            throw new IllegalStateException("MATRIX_ORIGINAL_RECEIPT_DRIFT");
        List<Sample> a=stored.samplesCopy(),b=replay.samplesCopy();
        for(int i=0;i<a.size();i++)if(!Arrays.equals(sampleBytes(a.get(i),null),sampleBytes(b.get(i),null)))
            throw new IllegalStateException("MATRIX_ORIGINAL_SAMPLE_DRIFT");
        return cached;
    }
    private static boolean digest(String text){
        if(text==null||text.length()!=64)return false;
        for(int i=0;i<64;i++){char c=text.charAt(i);if(!((c>='0'&&c<='9')||(c>='a'&&c<='f')))return false;}
        return true;
    }
}
