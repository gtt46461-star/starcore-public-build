package com.ethk3.novaonepro.r952;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.util.Arrays;
import static com.ethk3.novaonepro.r952.OnlineStateR24.*;
import static com.ethk3.novaonepro.r952.OnlineStreamR24.*;

/** Publisher-side independent reconstruction. No R958 enrollment, evaluation N,
 * lifecycle, scheduling or execution authority is inherited by a development version. */
final class OnlinePublicationR24 {
    private OnlinePublicationR24(){}
    static final class Frozen {
        final Snapshot payload;
        final String receipt,readback;
        Frozen(Lease task,Snapshot state,String receipt){
            payload=state;this.receipt=receipt;
            readback=hash("PUBLISHER_READBACK",task.candidate,task.sequence,task.issue,task.authorityRef,
                    receipt,state.modelHash,state.optimizerHash,state.selected.steps);
        }
    }
    private static Cursor rows(SQLiteDatabase db,Lease task){
        return db.rawQuery("SELECT v.prior,v.model,v.optimizer,v.steps,v.model_hash,v.optimizer_hash,"
                +"r.actual,r.before_hash,r.after_hash,r.after_steps,r.frame,r.source,r.before_steps,"
                +"i.features,i.input_hash,i.record_hash,i.version,i.probabilities,i.mask"
                +" FROM "+VERSION+" v JOIN "+RECEIPT+" r ON r.stream=v.stream AND r.version=v.version"
                +" AND r.receipt=v.receipt AND r.target=v.target AND r.prior=v.prior"
                +" JOIN "+BASE+" b ON b.stream=v.stream JOIN "+HEAD+" h ON h.stream=b.stream"
                +" JOIN "+INPUT+" i ON i.stream=v.stream AND i.target=v.target AND i.frame_hash=r.frame"
                +" WHERE v.version=? AND v.stream=? AND v.receipt=? AND v.target=? AND b.candidate=?"
                +" AND h.state='ACTIVE' AND r.updates=1 AND r.kind='PREQUENTIAL_UPDATE'",
                new String[]{task.authorityRef,task.sequence,task.inputHash,task.issue,task.candidate});
    }
    static Frozen prepare(SQLiteDatabase db,Lease task){
        require(FREEZE.equals(task.kind)&&!db.inTransaction(),"PUBLISHER_PHASE");
        try(Cursor c=rows(db,task)){
            require(c.moveToFirst(),"PUBLISHER_INPUT");
            String stream=task.sequence,issue=task.issue;
            Snapshot output=read(db,stream,task.authorityRef);
            Snapshot previous=read(db,stream,c.getString(0));
            Snapshot forecast=c.getString(16).equals(previous.version)?previous:read(db,stream,c.getString(16));
            previous.sameInput(output.m);forecast.sameInput(output.m);
            Frame frame=new Frame(forecast,stream,issue,c.getString(13),c.getString(14),c.getString(15));
            require(frame.hash.equals(c.getString(10))&&frame.probabilities.equals(c.getString(17))
                    &&frame.mask==c.getInt(18)&&previous.modelHash.equals(c.getString(7))
                    &&previous.selected.steps==c.getLong(12),"PUBLISHER_PREDICTION");
            Result next=new Result(previous,stream,issue,frame,c.getString(11),c.getInt(6));
            require(next.version.equals(output.version)&&next.receipt.equals(task.inputHash)
                    &&next.model.equals(c.getString(8))&&next.steps==c.getLong(9)
                    &&next.payload.equals(output.payload)&&Arrays.equals(next.state,output.state),"PUBLISHER_REPLAY");
            return new Frozen(task,output,next.receipt);
        }
    }
    static String consume(SQLiteDatabase db,Lease task,Frozen p){
        require(db.inTransaction()&&FREEZE.equals(task.kind)&&ResearchTaskQueueR967.owns(db,task),"PUBLISHER_LEASE");
        Snapshot s=p.payload;
        try(Cursor c=rows(db,task)){
            require(c.moveToFirst()&&task.authorityRef.equals(s.version)&&task.inputHash.equals(p.receipt)
                    &&s.payload.equals(c.getString(1))&&Arrays.equals(s.state,c.getBlob(2))
                    &&s.selected.steps==c.getLong(3)&&s.modelHash.equals(c.getString(4))
                    &&s.optimizerHash.equals(c.getString(5)),"PUBLISHER_CAS");
        }
        db.execSQL("INSERT INTO "+FROZEN+" VALUES(?,?,?,?,?,?,?,?,'DEVELOPMENT_ONLY')",new Object[]{
                s.version,task.sequence,task.issue,s.modelHash,s.optimizerHash,p.receipt,p.readback,System.currentTimeMillis()});
        ResearchTaskQueueR967.complete(db,task,p.readback);
        return p.readback;
    }
}
