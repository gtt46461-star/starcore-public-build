package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import java.util.function.BiConsumer;
import static com.ethk3.novaonepro.strategyv2.Su1OriginalR24.*;

/** The choice writer consumes this evidence exactly once. Research capture
 * does not grant, revoke, or select a real-money permission. */
public final class Su1PreflightR24 {
    private Su1PreflightR24(){}
    static final String MODE="SELECT updated_at FROM su1_runtime_control WHERE singleton=1 "+
            "AND mode='MAINLINE_ADAPTER' AND contract_hash=?";
    static long mode(SQLiteDatabase db){
        try(Cursor c=db.rawQuery(MODE,new String[]{MainlineAdapterSU1.CONTRACT})){
            return c.moveToFirst()?c.getLong(0):-1;
        }
    }
    static final class Scope {
        final CertificateSU1.Authority a;
        final MainlineHeadSU1.Head head;
        final long enabled,generation,deadline;
        final String target,identity;
        Scope(SQLiteDatabase db,CertificateSU1.Authority authority,EventFrameSU1 frame){
            this(db,authority,frame.sourceGeneration,frame.targetOpenTime,""+frame.targetIssue);
        }
        Scope(SQLiteDatabase db,CertificateSU1.Authority authority,long generation,long deadline,String target){
            a=authority;head=MainlineHeadSU1.read(db);enabled=mode(db);
            this.generation=generation;this.deadline=deadline;this.target=target;
            identity=HashingSU1.fields("SU1_PREFLIGHT_SCOPE_R24",MainlineAdapterSU1.CONTRACT,
                    a.strategy,a.certificate,a.program,a.artifact,a.selector,a.calibration,a.family,a.evidence,a.source,a.quality,
                    ""+a.issued,""+a.expires,""+enabled,""+head.generation,head.hash,target,""+deadline,""+generation);
            check(db,System.currentTimeMillis());
        }
        void check(SQLiteDatabase db,long now){
            if(enabled<0||enabled!=mode(db)||!head.hash.equals(MainlineHeadSU1.read(db).hash)||
                    !a.certificate.equals(head.certificate)||!a.strategy.equals(head.strategy)||
                    generation!=EventFrameBuilderSU1.generation(db)||now<a.issued||now>=a.expires||now>=deadline||
                    !target.equals(ModelBundleRuntimeR932.currentTarget())||a.issued>=ModelBundleRuntimeR932.capturedAt()||
                    StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_certificate_revocation WHERE certificate_id=?",a.certificate)||
                    StrategyRepositorySU1.exists(db,"SELECT 1 FROM "+DbHelper.TABLE_DRAWS+" WHERE issue=?",target))
                throw new IllegalStateException("SU1_PREFLIGHT_SCOPE_CHANGED");
        }
    }

    public static final class Receipt {
        public final CertificateSU1.Authority authority;
        public final String seal;
        final Scope scope;
        final Su1OriginalR24 key;
        final Replay replay;
        Receipt(Scope s,Su1OriginalR24 k,Replay match){
            scope=s;authority=s.a;key=k;replay=match;
            require(match.exact(authority)&&k.target.equals(s.target)&&s.deadline==match.deadline&&
                    s.generation==match.generation&&authority.family.equals(k.family),"EXACT");
            seal=HashingSU1.fields("SU1_PREFLIGHT_R24",s.identity,k.cohort.id,k.prediction,match.seal);
        }
        void check(SQLiteDatabase db,long now){
            scope.check(db,now);
            require(key.sameQueue(db)&&replay.seal.equals(key.readSeal(db,now)),"CHANGED");
        }
        public void freeze(SQLiteDatabase db,String target,String bundle,String candidate,String certificate,
                           String roster,long at){
            if(!db.inTransaction()||!target.equals(key.target)||!authority.candidate().equals(candidate)||
                    !authority.certificate.equals(certificate)||!ModelBundleRuntimeR932.current().hash.equals(bundle))
                throw new IllegalStateException("SU1_PREFLIGHT_CHOICE_OWNER");
            check(db,System.currentTimeMillis());
            db.execSQL("INSERT INTO su1_preflight_r24 VALUES(?,?,?,?,?,?,?)",new Object[]{
                    Long.parseLong(target),key.prediction,authority.certificate,bundle,roster,seal,at});
        }
    }

    static BudgetTokenSU1 budget(){return new BudgetTokenSU1(250,1000000,SettlementExecutionGateR819::isActive);}

    /** A quota can prevent a new capture. It cannot invalidate a verifiable previous write. */
    // A deployment must still own the same live request at the end of each
    // material SU1 write. A stale owner aborts its own work in this transaction.
    // A read-only replay and the independent research owner have no lease to renew.
    static <T> DatabaseCoordinator.WriteCallable<T> guardedR35(BiConsumer<SQLiteDatabase,String> fence,
            String stage,DatabaseCoordinator.WriteCallable<T> work){
        if(fence==null)return work;
        return db->{
            if(!db.inTransaction())throw new IllegalStateException("SU1_PREFLIGHT_WRITER_REQUIRED");
            T result=work.call(db);
            fence.accept(db,stage);
            return result;
        };
    }

    static Su1OriginalR24 getOrRegister(DbStore store,Scope s,BiConsumer<SQLiteDatabase,String> fence){
        SQLiteDatabase read=store.readable();
        Su1OriginalR24 key=locate(read,s.a.strategy,s.target,s.a.family);
        if(key!=null)return key;
        require(ArchiveStoreSU1.canCreate(read),"ARCHIVE_CAPACITY");
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SU1_EXACT_RESEARCH_FREEZE_REGISTER",
                guardedR35(fence,"SU1_REGISTERED",db->{
            s.check(db,System.currentTimeMillis());
            if(locate(db,s.a.strategy,s.target,s.a.family)==null)
                PromotionPipelineSU1.register(db,s.a.strategy,null,s.a.family,s.target,
                        LiveShadowLoopSU1.sequence(s.target)-1,1,"PARENT_CHILD","RESEARCH_FUTURE");
            return 0;
        }));
        key=locate(read,s.a.strategy,s.target,s.a.family);
        require(key!=null,"REGISTER");
        return key;
    }

    static Receipt prepare(DbStore store,Scope s,EventFrameSU1 current,boolean allowCapture,
                           BiConsumer<SQLiteDatabase,String> fence){
        SQLiteDatabase read=store.readable();
        if(read.inTransaction())throw new IllegalStateException("SU1_PREFLIGHT_REQUIRES_NO_WRITER");
        Su1OriginalR24 key=allowCapture?getOrRegister(store,s,fence):locate(read,s.a.strategy,s.target,s.a.family);
        require(key!=null,"UNREGISTERED");
        EventFrameSU1 original=key.originalFrame(read,current);
        if(original==null){
            require(allowCapture,"FROZEN_MISSING");
            require(ArchiveStoreSU1.canCreate(read),"ARCHIVE_CAPACITY");
            // Registration may have advanced the wall clock. The registered owner
            // must already exist at the snapshot cutoff, including after a race.
            EventFrameSU1 capture=EventFrameBuilderSU1.capture(store,s.target);
            s.check(read,System.currentTimeMillis());
            require(capture.sourceVersionHash.equals(current.sourceVersionHash)&&s.deadline==capture.targetOpenTime,
                    "SOURCE");
            SnapshotPayloadSU1 payload=SnapshotPayloadSU1.prepare(capture);
            EvidenceLoopSU1.Prediction prediction=key.score(read,capture,budget());
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SU1_CONFIRM_FREEZE",
                    guardedR35(fence,"SU1_ORIGINAL_FROZEN",db->{
                s.check(db,System.currentTimeMillis());
                require(key.sameQueue(db)&&EvidenceLoopSU1.eligible(db,key.cohort,capture),"STALE_QUEUE");
                if(!StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_prediction WHERE prediction_id=?",key.prediction)){
                    StrategyRepositorySU1.snapshot(db,capture,payload);
                    require(EvidenceLoopSU1.save(db,key.cohort,capture,Collections.singletonMap(s.a.strategy,prediction))==1,
                            "CAPTURE");
                }
                return 0;
            }));
            // The research scheduler can win the race. Always retrieve the committed
            // bytes and replay the actual winner, including the zero-row retry.
            current=EventFrameBuilderSU1.capture(store,s.target);
            original=key.originalFrame(read,current);
            require(original!=null,"CAPTURE");
        }
        EvidenceLoopSU1.Prediction p=key.score(read,original,budget());
        Replay match=key.replay(read,original,p,SnapshotPayloadSU1.prepare(original),s.a,System.currentTimeMillis());
        Receipt receipt=new Receipt(s,key,match);
        receipt.check(read,System.currentTimeMillis());
        return receipt;
    }

    /** Choosing a lower lane is only permitted on a known technical
     * unavailability before the first choice and with the scope unchanged. */
    public static Receipt first(DbStore store,String target,List<String[]> reasons){
        return first(store,target,reasons,null);
    }
    public static Receipt first(DbStore store,String target,List<String[]> reasons,
                                BiConsumer<SQLiteDatabase,String> fence){
        SQLiteDatabase db=store.readable();
        if(!StrategySchemaSU1.ready(db)||mode(db)<0)return null;
        if(db.inTransaction())throw new IllegalStateException("SU1_READ_BEFORE_CHOICE");
        MainlineHeadSU1.maintain(store);
        MainlineHeadSU1.Head head=MainlineHeadSU1.read(db);
        if(head.strategy==null||head.certificate==null)return null;
        CertificateSU1.Authority a=CertificateSU1.read(db,head.certificate,System.currentTimeMillis(),true);
        if(a==null||!head.strategy.equals(a.strategy)||a.issued>=ModelBundleRuntimeR932.capturedAt()){
            reasons.add(new String[]{CertificateSU1.PREFIX+head.strategy,head.certificate,"SU1_EXACT_CERTIFICATE_REQUIRED"});
            return null;
        }
        EventFrameSU1 frame=EventFrameBuilderSU1.capture(store,target);
        Scope scope=new Scope(db,a,frame);
        try{return prepare(store,scope,frame,true,fence);}
        catch(RuntimeException problem){
            String reason=String.valueOf(problem.getMessage());
            boolean missing=problem instanceof Unavailable||
                    (problem instanceof BudgetTokenSU1.Yield&&"SU1_BUDGET_EXHAUSTED".equals(reason))||
                    (problem instanceof IllegalStateException&&("SU1_BLOB_REQUIRED".equals(reason)||
                            "SU1_BLOB_HASH".equals(reason)||reason.startsWith("SU1_ARCHIVE_")));
            if(!missing||Thread.currentThread().isInterrupted()||SettlementExecutionGateR819.isActive())throw problem;
            scope.check(db,System.currentTimeMillis());
            reasons.add(new String[]{a.candidate(),a.certificate,"SU1_PREFLIGHT_TECHNICAL_"+reason});
            return null;
        }
    }

    static boolean selected(SQLiteDatabase db,String target,String candidate,String certificate,String prediction,String seal){
        try(Cursor c=db.rawQuery("SELECT s.bundle_hash FROM su1_preflight_r24 s JOIN "+UnifiedResearchChoiceR932.TABLE+
                " x ON x.target_issue=? AND x.candidate_id=? AND x.certificate_hash=s.certificate_id "+
                "AND x.consumer='INVENTED_ALGORITHM' AND x.roster_hash=s.roster_hash "+
                "AND x.bundle_hash=s.bundle_hash AND x.frozen_at=s.frozen_at "+
                "WHERE s.target_issue=? AND s.certificate_id=? AND s.prediction_id=? AND s.seal=?",
                new String[]{target,candidate,target,certificate,prediction,seal})){
            return c.moveToFirst()&&ModelBundleRuntimeR932.current().hash.equals(c.getString(0));
        }
    }
    static Receipt frozen(DbStore store,CertificateSU1.Authority a,EventFrameSU1 frame){
        SQLiteDatabase db=store.readable();
        Scope scope=new Scope(db,a,frame);
        Receipt r=prepare(store,scope,frame,false,null);
        require(selected(db,scope.target,a.candidate(),a.certificate,r.key.prediction,r.seal),"BINDING");
        return r;
    }

    static boolean verify(SQLiteDatabase db,CertifiedPredictionR974.Proof proof,Map<String,Object> recipe){
        try{
            long now=System.currentTimeMillis();
            CertificateSU1.Authority a=CertificateSU1.read(db,proof.certificate,now,true);
            if(a==null||!a.program.equals(proof.structure)||!a.program.equals(recipe.get("program"))||
                    !a.artifact.equals(proof.modelHash)||!a.selector.equals(proof.selectionHash)||
                    !a.calibration.equals(proof.calibrationHash)||!a.evidence.equals(proof.evidence)||
                    !a.candidate().equals(proof.candidate)||!proof.bundle.equals(ModelBundleRuntimeR932.current().hash)||
                    !(recipe.get("deadline") instanceof Number)||!(recipe.get("generation") instanceof Number)||
                    proof.deadlineAt!=((Number)recipe.get("deadline")).longValue())return false;
            Scope s=new Scope(db,a,((Number)recipe.get("generation")).longValue(),proof.deadlineAt,proof.target);
            Su1OriginalR24 k=locate(db,a.strategy,s.target,a.family);
            if(k==null||!k.prediction.equals(recipe.get("prediction"))||!k.cohort.id.equals(recipe.get("cohort")))return false;
            String seal=HashingSU1.fields("SU1_PREFLIGHT_R24",s.identity,k.cohort.id,k.prediction,k.readSeal(db,now));
            return seal.equals(recipe.get("preflight"))&&selected(db,s.target,a.candidate(),a.certificate,k.prediction,seal);
        }catch(Unavailable|ClassCastException invalid){return false;}
    }
}
