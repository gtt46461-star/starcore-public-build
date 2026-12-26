package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;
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
        if(p.terminal())return complete(db,p);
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
    // The last page has no resumable optimizer cursor. Its executable model,
    // score, selected optimizer and training evidence must still agree. Keep
    // the full canonical model decode outside the writer in R958.
    private static boolean complete(SQLiteDatabase db,Page p){
        String sql="SELECT a.candidate_id,a.payload_hash,a.development_receipt_hash,a.validation_hash,"
                +"a.model_payload,r.receipt_json,r.validation_json,q.protocol_json,"
                +"b.stream,b.ast,b.position,b.validation_last,b.mode,b.optimizer_hash,"
                +"v.optimizer,v.steps,f.selected_steps,f.kind,f.optimizer_steps,f.hits,f.best_epoch,f.epochs,f.train_n"
                +" FROM r952_artifact a JOIN research_development_receipt_v2 r"
                +" ON r.artifact_hash=a.artifact_hash AND r.receipt_hash=a.development_receipt_hash"
                +" AND r.validation_hash=a.validation_hash JOIN research_training_protocol_v2 q"
                +" ON q.protocol_hash=r.protocol_hash AND q.candidate_id=a.candidate_id"
                +" JOIN "+TrainingEvidenceR24.FIT+" f ON f.artifact=a.artifact_hash AND f.candidate=a.candidate_id"
                +" AND f.protocol=q.protocol_hash AND f.receipt=r.receipt_hash AND f.model=a.payload_hash"
                +" AND f.role='DEVELOPMENT' AND f.kind=q.model_kind AND f.train_n=q.train_n AND f.validation_n=120"
                +" AND f.trained_until=q.validation_last JOIN "+TrainingEvidenceR24.PAGE+" s"
                +" ON s.task=? AND s.generation=? AND s.input_hash=q.input_hash AND s.complete=1"
                +" AND s.steps_after=f.optimizer_steps JOIN "+OnlineStreamR24.BASE+" b"
                +" ON b.artifact=f.artifact AND b.candidate=f.candidate AND b.protocol=f.protocol AND b.ast=q.ast_hash"
                +" AND b.validation=a.validation_hash AND b.validation_last=f.trained_until AND b.model_hash=f.model"
                +" JOIN "+OnlineStreamR24.VERSION+" v ON v.version=b.stream AND v.stream=b.stream"
                +" AND v.prior='' AND v.target=b.validation_last AND v.model_hash=b.model_hash"
                +" AND v.model=a.model_payload AND v.optimizer_hash=b.optimizer_hash AND v.receipt=b.validation"
                +" WHERE a.artifact_hash=? AND q.protocol_hash=? AND q.input_hash=? AND q.validation_n=120"
                +" AND a.training_kind='DEVELOPMENT_AST3' AND a.validation_pass=1 AND a.validation_sample_n=120"
                +" AND a.development_sample_n=f.train_n AND typeof(a.model_payload)='text'"
                +" AND length(CAST(a.model_payload AS BLOB)) BETWEEN 1 AND 262144"
                +" AND length(CAST(r.receipt_json AS BLOB)) BETWEEN 2 AND 8192"
                +" AND length(CAST(r.validation_json AS BLOB)) BETWEEN 2 AND 16384"
                +" AND length(CAST(q.protocol_json AS BLOB)) BETWEEN 2 AND 65536"
                +" AND typeof(v.optimizer)='blob' AND length(v.optimizer)<=65658";
        try(Cursor c=db.rawQuery(sql,new String[]{p.task,Long.toString(p.id.fence),p.output,p.protocol,p.id.inputSnapshot})){
            if(!c.moveToFirst())return false;
            String id=c.getString(0),model=c.getString(1),receipt=c.getString(2),validation=c.getString(3);
            if(!p.output.equals(sha256("CP8_DEV_ARTIFACT|"+id+'|'+p.protocol+'|'+model+'|'+receipt))
                    ||!model.equals(sha256(c.getString(4)))||!receipt.equals(sha256(c.getString(5)))
                    ||!validation.equals(sha256(c.getString(6)))||!p.protocol.equals(sha256(c.getString(7))))return false;
            String stream=c.getString(8),ast=c.getString(9),until=c.getString(11),mode=c.getString(12),optimizer=c.getString(13);
            int position=c.getInt(10);
            byte[] bytes=c.getBlob(14);
            if(!stream.equals(OnlineStateR24.hash("STREAM",id,p.protocol,ast,validation,position,until,model,optimizer,mode))
                    ||bytes==null||!optimizer.equals(OptimizerR24.hash(bytes)))return false;
            long steps=c.getLong(15);
            if("FIXED_OBSERVATION".equals(mode)||"WINDOW_ONLY".equals(mode)){
                if(bytes.length!=0||steps!=0||"FIXED_OBSERVATION".equals(mode)!=("FIXED_GRAPH".equals(c.getString(17))))return false;
            }else if(!mode.equals(c.getString(17))||c.isNull(16)||steps<=0||steps!=c.getLong(16)
                    ||!OptimizerR24.matchesR35(bytes,model,steps))return false;
            try{
                java.util.Map<String,Object> record=StrictCanonicalJson.readObject(c.getString(5));
                java.util.Map<String,Object> score=StrictCanonicalJson.readObject(c.getString(6));
                return p.protocol.equals(record.get("protocolHash"))&&p.id.inputSnapshot.equals(record.get("inputHash"))
                        &&validation.equals(record.get("validationHash"))&&ast.equals(record.get("astHash"))
                        &&until.equals(record.get("validationLast"))&&c.getString(17).equals(record.get("kind"))
                        &&Long.valueOf(c.getLong(18)).equals(record.get("optimizerSteps"))
                        &&Long.valueOf(c.getLong(19)).equals(score.get("hitCount"))
                        &&Long.valueOf(c.getLong(20)).equals(score.get("epochSelected"))
                        &&Long.valueOf(c.getLong(21)).equals(record.get("epochsExecuted"))
                        &&Long.valueOf(c.getLong(22)).equals(record.get("trainN"))&&!c.moveToNext();
            }catch(IllegalArgumentException malformed){return false;}
        }
    }
}
