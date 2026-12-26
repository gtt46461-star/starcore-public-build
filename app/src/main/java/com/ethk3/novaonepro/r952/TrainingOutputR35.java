package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import com.ethk3.novaonepro.r952.TrainingPagesR24.Page;

/** Check the committed output of this page. A matching index is insufficient
 * when the checkpoint or its independently recorded numerical work has changed. */
final class TrainingOutputR35 {
    private TrainingOutputR35(){}
    private static final String READ="SELECT input_hash,model_hash,phase,cursor,payload_hash,lease_generation,"
            +"CASE WHEN typeof(partial_payload)='blob' AND length(partial_payload) BETWEEN 64 AND "
            +DevelopmentTrainerCP9.MAX_CHECKPOINT+" THEN partial_payload END FROM research_task_checkpoint_v2 WHERE task_id=?";

    static final class Partial {
        final String hash,phase;
        final long generation,row;
        final byte[] bytes;
        Partial(){hash=phase="";generation=row=0;bytes=null;}
        Partial(Cursor c){
            hash=c.getString(4);phase=c.getString(2);generation=c.getLong(5);row=c.getLong(3);
            bytes=c.isNull(6)?null:c.getBlob(6);
        }
        boolean matches(Cursor c,String input){
            return bytes!=null&&generation>0&&row>=0&&row<=1200&&input.equals(c.getString(0))
                    &&hash!=null&&hash.equals(c.getString(1))
                    &&hash.equals(TrainingCasCP12.hex(TrainingCasCP12.sha().digest(bytes)));
        }
    }
    // A pre-R24 partial may have no slice. It must pass the original full decoder
    // before training. Repeat the byte comparison inside the predecessor CAS.
    static Partial previous(SQLiteDatabase db,Lease task){
        try(Cursor c=db.rawQuery(READ,new String[]{task.id})){
            if(!c.moveToFirst())return new Partial();
            Partial v=new Partial(c);
            String[] cursor=task.cursor.split("[|]",-1);
            if(!v.matches(c,task.inputHash)||v.generation>=task.generation||cursor.length!=4
                    ||!cursor[0].equals(v.phase)||!cursor[2].equals(Long.toString(v.row))
                    ||!cursor[3].equals(v.hash)||c.moveToNext())
                throw new IllegalStateException("TRAIN_CHECKPOINT_PREDECESSOR_MISMATCH");
            return v;
        }
    }
    static boolean matches(SQLiteDatabase db,Page p){
        if(TrainingPagesR24.FEATURES.equals(p.op))return FeatureProofR24.committed(db,p);
        if(p.terminal())return p.original(db)==TrainingPagesR24.Receipt.MATCH;
        Partial v;
        try(Cursor c=db.rawQuery(READ,new String[]{p.task})){
            if(!c.moveToFirst())return false;
            v=new Partial(c);
            if(!v.matches(c,p.id.inputSnapshot)||v.generation!=p.id.fence||v.row!=p.id.chunkSeq
                    ||!p.output.equals(v.hash)||c.moveToNext())return false;
        }
        String sql="SELECT s.steps_after,s.after_cursor,q.train_n,s.prior FROM "+TrainingEvidenceR24.PAGE+" s"
                +" JOIN research_training_protocol_v2 q ON q.input_hash=s.input_hash"
                +" WHERE s.task=? AND s.generation=? AND s.input_hash=? AND s.output=? AND q.protocol_hash=?"
                +" AND s.complete=0 AND s.work_units>0 AND q.train_n BETWEEN 300 AND 1200";
        try(Cursor c=db.rawQuery(sql,new String[]{p.task,Long.toString(v.generation),p.id.inputSnapshot,v.hash,p.protocol})){
            if(!c.moveToFirst())return false;
            String prior=c.getString(3);
            return (prior.isEmpty()?p.before.isEmpty()||p.before.startsWith("FEATURES|"):p.before.endsWith("|"+prior))
                    &&DevelopmentTrainerCP9.pageHeaderR35(v.bytes,p.protocol,p.id.inputSnapshot,v.phase,v.row,
                        p.after,v.hash,c.getLong(0),c.getString(1),c.getInt(2))&&!c.moveToNext();
        }
    }
}
