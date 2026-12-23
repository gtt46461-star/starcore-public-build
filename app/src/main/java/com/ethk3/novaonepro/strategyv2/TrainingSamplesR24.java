package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

/**
 * The first training pass uses shuffled samples from all ten positions,
 * followed by complete evaluations and replay seeding. Keep only the
 * CURRENT dataset on the indexed, immutable hot path while those readers
 * still need it. All other archive runs, due retries and pressure relief
 * continue on the ordinary durable archive task.
 */
final class TrainingSamplesR24 {
    private TrainingSamplesR24(){}
    static final String INDEX="r24_atomnet_samples_by_row";
    static final String DDL="CREATE INDEX IF NOT EXISTS "+INDEX+
            " ON r31_atomnet_sample_stage(sample_index,publication_id)";
    // Drive the join from the 1..64 requested row numbers. Driving it from
    // every historical checkpoint would also visit all optimizer-only rows.
    static final String PICK=" UNION ALL SELECT s.sample_index,s.issue,s.position,s.features,s.hit,s.number_class,s.payload_hash"
            +" FROM r31_atomnet_sample_stage s CROSS JOIN r31_atomnet_publication p"
            +" WHERE p.publication_id=s.publication_id AND p.dataset_hash=? AND p.status='PUBLISHED' AND s.sample_index IN (";

    /**
     * The PREPARED insert precedes the checkpoint CAS, and the exact
     * manifest is re-read after the status update but before commit.
     * Losing any comparison rolls back the entire publication and ledger.
     */
    static void join(ResearchWriteQueueR27.Batch control,ResearchWriteQueueR27.Batch staged,
                     String id,String hash,com.ethk3.novaonepro.DatabaseCoordinator.WriteCallable<Integer> check){
        if(staged.ops.size()!=1||staged.before==null||staged.after!=null||check==null)
            throw new IllegalArgumentException("R24_ATOM_INLINE_MANIFEST");
        control.ops.add(0,staged.ops.get(0));
        control.guardBefore(staged.before);
        control.guardAfter(check);
        control.guardAfter(db->{
            if(!hash.equals(AtomNetPublicationR31.currentStateHash(db)))return -1;
            try(Cursor c=db.rawQuery("SELECT p.publication_id FROM r31_atomnet_publication p"
                    +" JOIN r33_atomnet_progress_head h ON h.owner=p.owner AND h.publication_id=p.publication_id"
                    +" AND h.dataset_hash=p.dataset_hash AND h.state_hash=p.state_hash"
                    +" WHERE p.publication_id=? AND p.state_hash=? AND p.status='PUBLISHED'"
                    +" AND p.model_hash IS NULL AND p.weights_hash IS NULL AND p.model_available_at IS NULL"
                    +" AND p.sample_count=0 AND p.published_at IS NOT NULL",new String[]{id,hash})){
                return c.moveToFirst()?0:-1;
            }
        });
    }
    static boolean preparing(String phase){
        return "MATERIALIZE".equals(phase)||"TRAIN".equals(phase)||"FILL".equals(phase)
                ||"EVAL_TRAIN".equals(phase)||"EVAL_SELECT".equals(phase)
                ||"EVAL_DEVELOPMENT_VALIDATION".equals(phase);
    }
    // Retention is a scheduling preference only. Leave enough *real* space
    // for a complete next sample page plus a retry of that page. Neither the
    // normal capacity fence nor an individual prepared reservation is relaxed.
    static boolean room(AtomNetPublicationR31.ReservationR32 use){
        return use.rows<=4093&&use.within(2L*AtomNetPublicationR31.MAX_SAMPLES,2L*AtomNetSampleArchiveR324.MAX_BYTES);
    }
    static String working(SQLiteDatabase db){
        String sql="SELECT h.dataset_hash,h.state_hash,h.effective_phase,h.materialization_required_samples,"
                +"h.materialized_samples,p.materialized_samples FROM r33_atomnet_progress_head h"
                +" JOIN r29_model_checkpoint c ON c.owner=h.owner AND c.state_hash=h.state_hash"
                +" JOIN r31_atomnet_publication p ON p.publication_id=h.publication_id AND p.owner=h.owner"
                +" AND p.state_hash=h.state_hash AND p.dataset_hash=h.dataset_hash"
                +" WHERE h.owner=? AND h.model_hash IS NULL AND p.status='PUBLISHED' AND p.model_hash IS NULL"
                +" AND h.complete_issue='' AND h.partial_issue='' AND h.online_position_updates=0";
        String dataset,parent;
        try(Cursor c=db.rawQuery(sql,new String[]{AtomNetSessionR30.OWNER})){
            if(!c.moveToFirst()||!preparing(c.getString(2)))return "";
            long needed=c.getLong(3),ready=c.getLong(4);
            if(needed<=0||needed>100000||needed%10!=0||ready<0||ready>needed||ready%10!=0||ready!=c.getLong(5))return "";
            dataset=c.getString(0);parent=c.getString(1);
            if(dataset==null||!dataset.matches("[0-9a-f]{64}")||parent==null||!parent.matches("[0-9a-f]{64}"))return "";
        }
        return room(AtomNetPublicationR31.reservationR32(db,dataset,parent))?dataset:"";
    }
}
