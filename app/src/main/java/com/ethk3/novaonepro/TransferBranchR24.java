package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.RuntimeCoordinatorR26;
import java.nio.ByteBuffer;
import static com.ethk3.novaonepro.TransferStoreR24.*;
import static com.ethk3.novaonepro.PermutationTransferR24.*;

/**
 * This learner gets one gradient per exact, settled and acknowledged action.
 * It may redirect a research proposal. It cannot replace a certified model,
 * issue a certificate, request a trade or count an independent observation.
 */
public final class TransferBranchR24 {
    private TransferBranchR24(){}

    public static void posted(SQLiteDatabase db,String target,String terminal){
        if(!db.inTransaction())throw new IllegalStateException("TRANSFER_OUTBOX_TX");
        enqueue(db,target,terminal);
    }

    static final class Update {
        final Head prior;
        final Job job;
        final String route,inputs,next,reason;
        final int label,position;
        final PermutationTransferR24 updated;
        final Fact fact;

        Update(SQLiteDatabase db,Head head,Job job){
            this.job=job;prior=head;
            Fact opened=null;
            PermutationTransferR24 model=head.weights;
            String failure="",in="",origin="";
            int digit=0,at=0;
            try{
                opened=new Fact(db,job);
                var t=opened.original;
                origin=t.route.name();at=t.position;
                var history=new Window(db,t.base,t.committed);
                require(history.open+60_000L==t.deadline,"BASE_CLOCK");
                var x=history.features(opened.result,t.probability);
                digit=opened.result.actual;
                in=history.inputs(x);
                model=head.weights.fit(x,digit);
            }catch(IllegalArgumentException invalid){
                failure=String.valueOf(invalid.getMessage());
                if(failure.isEmpty())failure="INVALID_SOURCE";
                if(failure.length()>144)failure=failure.substring(0,144);
            }
            reason=failure;fact=opened;inputs=in;label=digit;position=at;route=origin;
            updated=model;next=identity(model);
        }
        boolean commit(SQLiteDatabase db){
            require(db.inTransaction(),"TX");
            if(!current(db,prior))return false;
            if(reason.isEmpty())fact.fence(db,job);
            long at=System.currentTimeMillis();
            require(at>=job.posted,"CLOCK");
            String seal=hash("STEP",job.seq,job.target,prior.watermark,job.terminal,job.seal,route,
                    position,inputs,label,prior.key,next,at,reason);
            db.execSQL("INSERT INTO "+STEP+"("+STEP_FIELDS+") VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{job.seq,job.target,prior.watermark,job.terminal,job.seal,route,position,
                            inputs,label,prior.key,next,at,reason,seal});
            requireChange(db);
            db.execSQL("UPDATE "+TIP+" SET step=?,model=?,parameters=?,revision=?,through_ordinal=? WHERE id=1 AND step=? AND revision=?",
                    new Object[]{job.seq,updated.count==0?"":next,updated.count==0?null:updated.bytes(),
                            prior.watermark,reason.isEmpty()?Math.max(fact.original.seq,prior.through):prior.through,
                            prior.step,prior.revision});
            requireChange(db);
            return true;
        }
    }

    static final class Forecast {
        final String base,target,inputs,hint;
        final long deadline;
        final Head head;
        final Fact fact;
        final Job job;
        final byte[] probabilities;
        Forecast(SQLiteDatabase db,Head head,Job job,DeploymentR24.Clock clock,long now){
            this.head=head;this.job=job;
            base=clock.issue;
            target=TargetIssueResolver.next(base).targetIssue;
            deadline=Math.addExact(clock.open,60_000L);
            fact=new Fact(db,job);
            var history=new Window(db,base,now);
            require(history.open==clock.open&&clock.ordinal>=fact.original.seq,"FORECAST_TIME");
            var x=history.features(fact.result,fact.original.probability);
            inputs=history.inputs(x);
            // Re-open the committed model, never an object from the fitting pass.
            double[] y=head.weights.probabilities(x);
            var b=ByteBuffer.allocate(80);
            for(double p:y)b.putDouble(p);
            probabilities=b.array();
            hint=head.weights.preferred(x);
        }
        boolean commit(SQLiteDatabase db){
            require(db.inTransaction(),"TX");
            long at=System.currentTimeMillis();
            if(!current(db,head)||at<deadline-60_000L||at>deadline-5_000L||
                    !DeploymentR24.clock(db,at).issue.equals(base)||seen(db,head.step))return false;
            fact.fence(db,job);
            String key=hash("USE",head.step,base,target,at,deadline,inputs,head.key,probabilities,hint);
            db.execSQL("INSERT INTO "+READ+"("+READ_FIELDS+") VALUES(?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{head.step,base,target,at,deadline,inputs,head.key,probabilities,hint,key});
            requireChange(db);
            return true;
        }
    }
    static boolean seen(SQLiteDatabase db,long step){
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+READ+" WHERE seq=?",new String[]{""+step})){
            return c.moveToFirst();
        }
    }

    static Forecast pending(SQLiteDatabase db,Head head,long now){
        if(head.step==0||head.weights.count==0||seen(db,head.step))return null;
        try(Cursor c=db.rawQuery("SELECT "+IN_FIELDS+" FROM "+IN+" WHERE seq=?",
                new String[]{""+head.step})){
            require(c.moveToFirst(),"MISSING_POST");
            Job job=new Job(c);
            try(Cursor s=db.rawQuery("SELECT "+STEP_FIELDS+" FROM "+STEP+" WHERE seq=?",
                    new String[]{""+head.step})){
                require(s.moveToFirst(),"MISSING_STEP");
                if(!s.getString(12).isEmpty()||now<s.getLong(11))return null;
                String digest=hash("STEP",job.seq,job.target,head.revision,job.terminal,job.seal,s.getString(5),
                        s.getInt(6),s.getString(7),s.getInt(8),s.getString(9),head.key,s.getLong(11),"");
                require(head.key.equals(s.getString(10))&&digest.equals(s.getString(13)),"MODEL_REBIND");
            }
            var time=DeploymentR24.clock(db,now);
            if(time.due!=time.ordinal||now-time.open>55_000L)return null;
            return new Forecast(db,head,job,time,now);
        }
    }

    /** One bounded page per existing worker turn. The second transaction can
     * be retried from the on-disk head even after process death. */
    public static int advance(DbStore store,RuntimeCoordinatorR26.Claim claim){
        if(claim==null||!"feedback".equals(claim.task))throw new IllegalStateException("TRANSFER_CLAIM");
        SQLiteDatabase db=store.readable();
        if(!DeploymentR24.table(db,TIP)||!DeploymentR24.table(db,"r31_source_event"))return 0;
        require(!db.inTransaction(),"FIT_UNDER_WRITER");
        var co=store.coordinatorForResearchR952();
        int work=0;
        Head head=new Head(db);
        Job job=Job.read(db,head.step);
        if(job==null&&(head.step==0||seen(db,head.step)))return 0;
        com.ethk3.novaonepro.strategyv2.ResearchInputPinR30R1.requireReady(db);
        if(job!=null){
            // A crash can land between the checkpoint and the first read.
            // Do not overwrite an unread checkpoint with a second delivery.
            Forecast outstanding=pending(db,head,System.currentTimeMillis());
            if(outstanding!=null)return publish(store,claim,outstanding);
            Update step=new Update(db,head,job);
            boolean committed=co.runAtomicWriteOrThrowF01(
                    DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.RESEARCH_DATA,"R24_TRANSFER_FIT"),w->{
                        RuntimeCoordinatorR26.requireFence(w,claim);return step.commit(w);
                    });
            if(!committed)return 0;
            work++;
            head=new Head(db);
        }
        Forecast forecast=pending(db,head,System.currentTimeMillis());
        return work+(forecast==null?0:publish(store,claim,forecast));
    }

    private static int publish(DbStore store,RuntimeCoordinatorR26.Claim claim,Forecast forecast){
        return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.RESEARCH_DATA,"R24_TRANSFER_READ"),w->{
                    RuntimeCoordinatorR26.requireFence(w,claim);return forecast.commit(w);
                })?1:0;
    }

    public static final class Hint {
        final long seq;
        final String model,seal;
        public final String family;
        Hint(long seq,String model,String seal,String family){
            this.seq=seq;this.model=model;this.seal=seal;this.family=family;
        }
        public boolean current(SQLiteDatabase db,long now){
            Hint other=preferred(db,now);
            return other!=null&&seq==other.seq&&model.equals(other.model)&&family.equals(other.family)&&seal.equals(other.seal);
        }
        public void record(SQLiteDatabase db,String baseline,String actual,long variant,String program,String reason,long at){
            require(db.inTransaction(),"SEARCH_TX");
            db.execSQL("INSERT INTO "+USE+"("+USE_FIELDS+") VALUES(?,?,?,?,?,?,?,?,?)",
                new Object[]{seq,model,baseline,actual,variant,program,reason,at,seal});
            requireChange(db);
        }
    }
    public static Hint preferred(SQLiteDatabase db,long now){
        if(!DeploymentR24.table(db,READ)||!DeploymentR24.table(db,"r31_source_event"))return null;
        try(Cursor c=db.rawQuery("SELECT f.seq,f.base_issue,f.used_for,f.used_at,f.deadline,f.inputs,"+
                "f.model,f.probabilities,f.preference,f.seal,t.revision,t.through_ordinal,t.parameters FROM "+TIP+" t JOIN "+READ+" f ON t.step=f.seq AND t.model=f.model "+
                "JOIN "+STEP+" s ON s.seq=f.seq AND s.revision=t.revision AND s.next_model=f.model AND s.reason='' "+
                "WHERE t.id=1 AND f.used_at>=s.updated_at AND NOT EXISTS"+
                "(SELECT 1 FROM "+USE+" u WHERE u.seq=f.seq)",null)){
            if(!c.moveToFirst()||now<c.getLong(3)||now>c.getLong(4)-5000||c.getString(8).isEmpty()||
                    !DeploymentR24.clock(db,now).issue.equals(c.getString(1)))return null;
            String seal=hash("USE",c.getLong(0),c.getString(1),c.getString(2),c.getLong(3),c.getLong(4),
                    c.getString(5),c.getString(6),c.getBlob(7),c.getString(8));
            if(!seal.equals(c.getString(9))||revised(db,c.getLong(10),c.getLong(11),fence(db)))return null;
            if(c.isNull(12))return null;
            byte[] parameters=c.getBlob(12);
            if(parameters.length!=BYTES||!com.ethk3.novaonepro.strategyv2.HashingSU1.fields(PROTOCOL,
                    com.ethk3.novaonepro.strategyv2.HashingSU1.bytes(parameters)).equals(c.getString(6)))return null;
            return new Hint(c.getLong(0),c.getString(6),seal,c.getString(8));
        }
    }
}
