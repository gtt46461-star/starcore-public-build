package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.nio.ByteBuffer;
import java.util.*;
import static com.ethk3.novaonepro.TransferStoreR24.*;

/** Read exactly this terminal's learning step and the first stored forward
 * pass of those weights. A residual, proposal or later model cannot fill it. */
final class TransferReceiptR24 {
    final Map<String,Object> values=new LinkedHashMap<>();
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("TRANSFER_READBACK_CONFLICT");}
    Map<String,Object> finish(String state){
        values.put("state",state);return Collections.unmodifiableMap(values);
    }
    static Map<String,Object> read(SQLiteDatabase db,FrozenTradeR24 t,String result,long now,CancellationSignal stop){
        try{return new TransferReceiptR24().inspect(db,t,result,now,stop);}
        catch(IllegalArgumentException conflict){return new TransferReceiptR24().finish("UNVERIFIED_TRANSFER_OR_INPUT");}
    }
    private Map<String,Object> inspect(SQLiteDatabase db,FrozenTradeR24 t,String result,long now,CancellationSignal stop){
        if(!DeploymentR24.table(db,IN))return finish("NO_TRANSFER_BOOK");
        Job job;
        try(Cursor c=db.rawQuery("SELECT "+IN_FIELDS+" FROM "+IN+" WHERE target=?",new String[]{t.target},stop)){
            if(!c.moveToFirst())return finish("NO_TARGET_FEEDBACK");
            job=new Job(c);
            require(job.seq>0&&job.target.equals(t.target)&&result.equals(job.seal)&&job.posted<=now&&!c.moveToNext());
        }
        String[] id={Long.toString(job.seq)};
        values.put("terminal",job.terminal);values.put("postedAt",job.posted);
        String model;long updated;Fact fact;
        try(Cursor c=db.rawQuery("SELECT "+STEP_FIELDS+" FROM "+STEP+" WHERE seq=?",id,stop)){
            if(!c.moveToFirst())return finish("QUEUED");
            updated=c.getLong(11);
            require(stepSeal(c).equals(c.getString(13))&&job.target.equals(c.getString(1))&&job.terminal.equals(c.getString(3))&&
                    result.equals(c.getString(4))&&updated>=job.posted&&updated<=now);
            if(!c.getString(12).isEmpty()){
                values.put("rejected",c.getString(12));return finish("UPDATE_REJECTED");
            }
            fact=new Fact(db,job);
            fact.fence(db,job);
            require(fact.original.proof.equals(t.proof)&&t.route.name().equals(c.getString(5))&&t.position==c.getInt(6)
                    &&fact.result.actual==c.getInt(8));
            Window w=new Window(db,t.base,t.committed);
            require(w.open+60000==t.deadline&&w.inputs(w.features(fact.result,t.probability)).equals(c.getString(7)));
            String before=c.getString(9);
            model=c.getString(10);
            require(ExposureFeedbackR24.hash(before)&&ExposureFeedbackR24.hash(model)&&!before.equals(model));
            values.put("learningBase",before);values.put("nextModel",model);values.put("updatedAt",updated);
            values.put("step",c.getString(13));require(!c.moveToNext());
        }
        try(Cursor c=db.rawQuery("SELECT "+READ_FIELDS+" FROM "+READ+" WHERE seq=?",id,stop)){
            if(!c.moveToFirst())return finish("UPDATED_NO_FORWARD_PASS");
            String base=c.getString(1),target=c.getString(2),input=c.getString(5),hint=c.getString(8);
            long used=c.getLong(3),deadline=c.getLong(4);
            require(model.equals(c.getString(6))&&used>=updated&&used<=now&&used>=deadline-60000&&used<=deadline-5000&&
                    TargetIssueResolver.exact(base,target).valid&&TargetIssueResolver.sequenceOrdinalSU1(base)>=t.seq);
            byte[] b=c.getBlob(7);
            require(b!=null&&b.length==80&&hash("USE",job.seq,base,target,used,deadline,input,model,b,hint).equals(c.getString(9)));
            var buf=ByteBuffer.wrap(b);double sum=0;
            while(buf.hasRemaining()){
                double p=buf.getDouble();require(p>=0&&p<=1);sum+=p;
            }
            require(Math.abs(sum-1)<1.e-8);
            var history=new Window(db,base,used);
            require(deadline==history.open+60000&&history.inputs(history.features(fact.result,t.probability)).equals(input));
            values.put("usedFor",target);values.put("usedAt",used);values.put("search",hint);
            values.put("forecast",c.getString(9));require(!c.moveToNext());
        }
        return finish("UPDATED_AND_USED");
    }
}
