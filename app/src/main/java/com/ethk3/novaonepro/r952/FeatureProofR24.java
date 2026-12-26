package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static com.ethk3.novaonepro.r952.DevelopmentProductionCP12.*;

/**
 * Immutable page boundaries for the existing CP12 row chain. The proof
 * never substitutes for the feature payload. Only a live checked owner may
 * extend a prefix. Process loss or a structural change loses the shortcut.
 */
public final class FeatureProofR24 {
    private FeatureProofR24(){}
    public static final String LIFETIME_STEP="R24_CP12_TASK_LIFETIME_V1";
    static final String TABLE="r24_feature_page_proof";
    private static final String ROWS="research_training_feature_row_cp11",Q=ResearchTaskQueueR967.TABLE;
    private static final String CURSOR="research_training_feature_cursor_cp12";
    private static final String COLS="lo,hi,prefix_before,prefix_after,prior,digest,generation,last_row,protocol,input_hash";
    private static final String[] GUARDS={
        "CREATE TRIGGER r24_feature_const BEFORE UPDATE ON "+TABLE+" BEGIN SELECT RAISE(ABORT,'R24_PAGE_CONSTANT'); END",
        "CREATE TRIGGER r24_feature_keep BEFORE DELETE ON "+TABLE+" BEGIN SELECT RAISE(ABORT,'R24_KEEP_PROOF'); END",
        "CREATE TRIGGER r24_feature_unique BEFORE INSERT ON "+TABLE+" WHEN EXISTS(SELECT 1 FROM "+TABLE+
            " WHERE task=NEW.task AND (lo=NEW.lo OR hi=NEW.hi)) BEGIN SELECT RAISE(ABORT,'R24_PROOF_EXISTS'); END",
        // Active rows are already protected by R967. SQLite REPLACE can skip
        // delete triggers. A task with a proof must never be reincarnated.
        "CREATE TRIGGER r24_feature_lifetime BEFORE INSERT ON "+Q+" WHEN EXISTS(SELECT 1 FROM "+
            TABLE+" WHERE task=NEW.task_id) OR EXISTS(SELECT 1 FROM "+Q+" t JOIN "+TABLE+" p ON p.task=t.task_id"
            +" WHERE t.kind=NEW.kind AND t.candidate_id=NEW.candidate_id AND t.target_issue=NEW.target_issue AND t.stream_seq=NEW.stream_seq) BEGIN SELECT RAISE(ABORT,'R24_PROVED_TASK_REPLACE'); END"
    };
    private static final String[] ORIGINAL={
        "CREATE TRIGGER r967_task_terminal BEFORE UPDATE ON "+Q+" WHEN OLD.status IN ('COMPLETED','EXPIRED','FAILED_TERMINAL') BEGIN SELECT RAISE(ABORT,'R967_TASK_TERMINAL_IMMUTABLE'); END",
        "CREATE TRIGGER r967_task_active_delete BEFORE DELETE ON "+Q+" WHEN OLD.status NOT IN ('COMPLETED','EXPIRED','FAILED_TERMINAL') BEGIN SELECT RAISE(ABORT,'R967_PENDING_TASK_PROTECTED'); END",
        "CREATE TRIGGER r967_task_identity BEFORE UPDATE OF task_id,kind,candidate_id,target_issue,stream_seq,input_hash,authority_ref,created_at ON "+Q+" BEGIN SELECT RAISE(ABORT,'R967_TASK_IDENTITY_IMMUTABLE'); END"
    };
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(task TEXT NOT NULL,lo INTEGER NOT NULL,hi INTEGER NOT NULL,"
            +"prefix_before TEXT NOT NULL,prefix_after TEXT NOT NULL,prior TEXT NOT NULL,digest TEXT NOT NULL,"
            +"generation INTEGER NOT NULL,last_row TEXT NOT NULL,protocol TEXT NOT NULL,input_hash TEXT NOT NULL,"
            +"PRIMARY KEY(task,hi),UNIQUE(task,lo),CHECK(lo>=0 AND hi>lo AND hi-lo<=64 AND hi<=1320 AND generation>0),"
            +"CHECK(length(prefix_before)=64 AND length(prefix_after)=64 AND length(prior)=64 AND length(digest)=64"
            +" AND length(last_row)=64 AND length(protocol)=64 AND length(input_hash)=64))");
        for(int i=0;i<3;i++)installGuard(db,GUARDS[i]);
    }
    // This guard changes the sealed R967 queue, so it belongs only to
    // the journalled research extension, never critical startup.
    public static void queue(SQLiteDatabase db){
        if(!db.inTransaction()||!exists(db,Q))throw new IllegalStateException("R24_LIFETIME_OWNER");
        install(db);
        installGuard(db,GUARDS[3]);
        if(!exactLifetime(db))throw new IllegalStateException("R24_LIFETIME_DEFINITION");
    }
    public static boolean exactLifetime(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT sql FROM sqlite_master WHERE type='trigger' AND name='r24_feature_lifetime'"
                +" AND tbl_name=? AND EXISTS(SELECT 1 FROM sqlite_master WHERE type='table' AND name=?)",new String[]{Q,TABLE})){
            return c.moveToFirst()&&GUARDS[3].equals(c.getString(0))&&!c.moveToNext();
        }
    }
    private static void installGuard(SQLiteDatabase db,String definition){
        db.execSQL(definition.replace("CREATE TRIGGER ","CREATE TRIGGER IF NOT EXISTS "));
    }
    static boolean exists(SQLiteDatabase db,String name){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{name})){
            return c.moveToFirst();
        }
    }
    private static final long UNSAFE=-2,BASE=-1;
    // BASE is the original queue without permits. The production CP4
    // replacement must have the independent birth guards and token.
    static long guardEpoch(SQLiteDatabase db,String task){
        int seen=0,birth=0;
        boolean permits=false;
        // sqlite_master has no public trigger-name index. Read the ten
        // exact guards in one snapshot, once per check (including the writer).
        try(Cursor c=db.rawQuery("SELECT name,sql FROM sqlite_master WHERE type IN ('trigger','table') AND name IN("
                +"'r24_train_birth','r24_train_birth_add','r24_train_birth_end',"
                +"'cp12_feature_no_update','cp12_feature_no_replace','cp12_feature_active_delete',"
                +"'r24_feature_const','r24_feature_keep','r24_feature_unique','r24_feature_lifetime',"
                +"'r967_task_terminal','r967_task_active_delete','r967_task_identity')",null)){
            while(c.moveToNext()){
                String sql=c.getString(1);
                if(TaskBirthR24.ADD.equals(sql)||TaskBirthR24.END.equals(sql)||TaskBirthR24.SCHEMA.equals(sql)){
                    birth++;continue;
                }
                if(TaskBirthR24.PERMIT.equals(sql)){permits=true;seen++;continue;}
                String contract=EXPECTED_R80.get(c.getString(0));
                if(contract!=null){
                    if(!contract.equals(sql))return UNSAFE;
                    seen++;continue;
                }
                boolean found=false;
                for(String g:GUARDS)if(g.equals(sql)){found=true;break;}
                if(!found)for(String g:ORIGINAL)if(g.equals(sql)){found=true;break;}
                if(!found)return UNSAFE;
                seen++;
            }
        }
        if(seen!=10)return UNSAFE;
        if(birth==3)return TaskBirthR24.epoch(db,task);
        return !permits&&birth==0?BASE:UNSAFE;
    }
    private static final AtomicLong revisited=new AtomicLong(),finalRows=new AtomicLong(),newRows=new AtomicLong(),
        fromSource=new AtomicLong(),fast=new AtomicLong(),fallback=new AtomicLong(),restarts=new AtomicLong();
    static Map<String,Object> statistics(){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("scope","PROCESS_ONLY");m.put("oldPrefixRows",revisited.get());m.put("numericalReviewRows",finalRows.get());
        m.put("newPageRows",newRows.get());m.put("completeReads",fromSource.get());m.put("hotReads",fast.get());
        m.put("unguardedReads",fallback.get());m.put("reviewSlices",restarts.get());return m;
    }
    private static void check(boolean ok){if(!ok)throw new IllegalStateException("TRAIN_FEATURE_PROOF_CONFLICT");}
    private static String hash(String s){return V51ChecksumEngine.sha256(s);}
    static String start(Lease l){return hash("CP12_FEATURE_PREFIX|"+l.id+'|'+l.sequence+'|'+l.inputHash);}
    static String anchor(Lease l,int index,String chain){
        // A pre-upgrade prefix can only acquire an anchor after a complete
        // read. Never issue retrospective per-page records for legacy data.
        return hash("CP12_ANCHOR_R24|"+l.id+'|'+l.sequence+'|'+l.inputHash+'|'+index+'|'+chain);
    }
    static String digest(Lease l,int lo,int hi,String before,String after,String prior,long fence,String last){
        return digest(l.id,l.sequence,l.inputHash,lo,hi,before,after,prior,fence,last);
    }
    private static String digest(String task,String protocol,String input,int lo,int hi,String before,
                                 String after,String prior,long fence,String last){
        return hash("CP12_PAGE_R24|"+task+'|'+protocol+'|'+input+'|'+lo+'|'+hi+'|'+before+'|'+after
                +'|'+prior+'|'+fence+'|'+last);
    }
    // Recheck just the declared page and its preceding link. The independent
    // full prefix review remains mandatory when a learner reopens the dataset.
    static boolean committed(SQLiteDatabase db,TrainingPagesR24.Page p){
        String task=p.task,seq=p.protocol,input=p.id.inputSnapshot;
        long fence=p.id.fence;
        int lo,hi,train;
        String before,after,last;
        try(Cursor c=db.rawQuery("SELECT "+COLS+" FROM "+TABLE+" WHERE task=? ORDER BY hi DESC LIMIT 2",new String[]{task})){
            if(!c.moveToFirst())return false;
            lo=c.getInt(0);hi=c.getInt(1);before=c.getString(2);after=c.getString(3);
            String previous=c.getString(4);
            last=c.getString(7);
            if(lo<0||lo>=hi||hi-lo>64||hi>1320||hi!=p.id.chunkSeq||c.getLong(6)!=fence
                    ||!seq.equals(c.getString(8))||!input.equals(c.getString(9))||!p.output.equals(after)
                    ||!p.after.equals("FEATURES|"+hi+'|'+after)
                    ||!digest(task,seq,input,lo,hi,before,after,previous,fence,last).equals(c.getString(5)))return false;
            String identity=task+'|'+seq+'|'+input;
            if(lo==0&&(!p.before.isEmpty()||!hash("CP12_FEATURE_PREFIX|"+identity).equals(before)))return false;
            if(lo>0&&!p.before.equals("FEATURES|"+lo+'|'+before))return false;
            if(c.moveToNext()){
                if(c.getInt(1)!=lo||!before.equals(c.getString(3))||!previous.equals(c.getString(5))
                        ||c.getLong(6)>=fence||!seq.equals(c.getString(8))||!input.equals(c.getString(9))
                        ||!digest(task,seq,input,c.getInt(0),lo,c.getString(2),before,c.getString(4),c.getLong(6),
                                c.getString(7)).equals(previous))return false;
            }else if(!hash("CP12_ANCHOR_R24|"+identity+'|'+lo+'|'+before).equals(previous))return false;
        }
        String gate="SELECT q.train_n FROM research_training_protocol_v2 q JOIN "+CURSOR+" f "
                +"ON q.protocol_hash=f.protocol_hash AND q.input_hash=f.input_hash "
                +"WHERE f.task_id=? AND f.protocol_hash=? AND f.input_hash=? AND f.next_index=? AND f.prefix_hash=?";
        try(Cursor c=db.rawQuery(gate,new String[]{task,seq,input,""+hi,after})){
            if(!c.moveToFirst())return false;
            train=c.getInt(0);
            if(train<300||train>1200||hi>train+120||c.moveToNext())return false;
        }
        String chain=before;
        int at=lo,total=0;
        String sql="SELECT row_index,target_issue,role,actual_number,feature_payload,feature_hash,"
                +"source_receipt_hash,raw_row_hash FROM "+ROWS+" WHERE task_id=? AND row_index>=? AND row_index<?"
                +" AND protocol_hash=? AND input_hash=? AND length(target_issue)=12 AND typeof(feature_payload)='blob'"
                +" AND length(feature_payload) BETWEEN 18 AND 8192 ORDER BY row_index";
        try(Cursor c=db.rawQuery(sql,new String[]{task,""+lo,""+hi,seq,input})){
            while(c.moveToNext()){
                if(c.getInt(0)!=at||!(at<train?"TRAIN":"VALIDATION").equals(c.getString(2)))return false;
                byte[] bytes=c.getBlob(4);
                total+=bytes.length;
                if(total>128*1024)return false;
                String row=featureHashCP12(task,seq,input,at,c.getString(2),c.getString(1),c.getInt(3),
                        c.getString(6),c.getString(7),bytes);
                if(!row.equals(c.getString(5))||(at+1==hi&&!row.equals(last)))return false;
                at++;
                chain=hash(chain+'|'+row);
            }
        }
        return at==hi&&after.equals(chain);
    }
    static final class Proof {
        final int lo,hi;final long generation;
        final String before,after,previous,sum,last;
        Proof(Cursor c,Lease l){
            lo=c.getInt(0);hi=c.getInt(1);before=c.getString(2);after=c.getString(3);previous=c.getString(4);
            sum=c.getString(5);generation=c.getLong(6);last=c.getString(7);
            check(lo>=0&&hi>lo&&hi-lo<=64&&hi<=1320&&generation>0&&generation<l.generation
                &&l.sequence.equals(c.getString(8))&&l.inputHash.equals(c.getString(9))
                &&digest(l,lo,hi,before,after,previous,generation,last).equals(sum));
        }
    }
    private static Proof tip(SQLiteDatabase db,Lease l){
        try(Cursor c=db.rawQuery("SELECT "+COLS+" FROM "+TABLE+" WHERE task=? ORDER BY hi DESC LIMIT 1",new String[]{l.id})){
            return c.moveToFirst()?new Proof(c,l):null;
        }
    }
    static long schemaVersion(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("PRAGMA schema_version",null)){check(c.moveToFirst());return c.getLong(0);}
    }
    static boolean live(SQLiteDatabase db,Lease l){
        try(Cursor c=db.rawQuery("SELECT generation,stream_seq,input_hash,authority_ref,cursor,status,lease_owner,lease_until"
                +" FROM "+Q+" WHERE task_id=? AND kind='TRAIN_CANDIDATE'",new String[]{l.id})){
            return c.moveToFirst()&&l.generation==c.getLong(0)&&l.sequence.equals(c.getString(1))&&l.inputHash.equals(c.getString(2))
                    &&l.authorityRef.equals(c.getString(3))&&l.cursor.equals(c.getString(4))&&"RUNNING".equals(c.getString(5))
                    &&l.owner.equals(c.getString(6))&&l.leaseUntil==c.getLong(7)&&TimeSourceR811.monoNowMs()<l.monotonicUntil;
        }
    }
    /** One volatile, memory-charged recheck. No database call while holding
     * the budget monitor. There is exactly one active lease for this task. */
    static final class Review {
        final WeakReference<SQLiteDatabase> store;
        final String task,input,protocol;
        final long schema;long epoch=UNSAFE;
        int checked,target;
        String chain,prior,targetHash,targetProof;
        long priorGeneration,seen;
        boolean numerical,catchingUp;
        Review(SQLiteDatabase db,Lease l,long version){
            store=new WeakReference<>(db);task=l.id;input=l.inputHash;protocol=l.sequence;schema=version;
            chain=start(l);targetHash=chain;
        }
        // A superseded reader cannot mutate another lease's active check.
        Review(Review r){
            store=r.store;task=r.task;input=r.input;protocol=r.protocol;schema=r.schema;epoch=r.epoch;
            chain=r.chain;prior=r.prior;checked=r.checked;priorGeneration=r.priorGeneration;
            target=r.target;targetHash=r.targetHash;targetProof=r.targetProof;
            seen=r.seen;numerical=r.numerical;catchingUp=r.catchingUp;
        }
        boolean same(SQLiteDatabase db,Lease l,long version){
            return store.get()==db&&schema==version&&task.equals(l.id)&&input.equals(l.inputHash)
                &&protocol.equals(l.sequence)&&seen<=l.generation;
        }
        boolean matches(FeaturePrefix current,Proof tip){
            return target==current.next&&targetHash.equals(current.hash)
                    &&Objects.equals(targetProof,tip==null?null:tip.sum);
        }
        boolean extendsByOne(Proof tip){
            return tip!=null&&checked==target&&target==tip.lo&&targetHash.equals(tip.before)
                    &&(prior==null||prior.equals(tip.previous))&&priorGeneration<tip.generation;
        }
    }
    static final class Memo {
        volatile Review review;
        synchronized void publish(Review candidate){
            if(review==null||review.epoch!=candidate.epoch||review.seen<=candidate.seen)review=new Review(candidate);
        }
        synchronized void invalidate(Lease l){
            if(review==null||review.seen<=l.generation)review=null;
        }
    }
    private static Memo memo(SQLiteDatabase db,Lease l){
        MemoryBudgetCP4 b=RuntimeMemoryGuardR811.algorithmModelBudget();
        String key="FEATURE_REVIEW_R24|"+System.identityHashCode(db)+'|'+l.id;
        Memo v=b.lookupR24(key,Memo.class);
        if(v==null){v=new Memo();b.rememberR24(key,v,4608);}
        return v;
    }
    private static void advance(SQLiteDatabase db,Lease l,Protocol p,Review r,boolean hasTable,boolean hot,long end){
        // At most 64 proofs and 64 rows per review step. Validate consecutive
        // bytes as well as the original CP12 fold, even when a row_hash is intact.
        int at=r.checked,endIndex=Math.min(at+64,r.target);
        List<Proof> proofs=new ArrayList<>();
        if(hasTable)try(Cursor c=db.rawQuery("SELECT "+COLS+" FROM "+TABLE+" WHERE task=? AND hi>? AND lo<? ORDER BY hi LIMIT 64",
                new String[]{l.id,""+at,""+endIndex})){
            while(c.moveToNext())proofs.add(new Proof(c,l));
        }
        if(!proofs.isEmpty()){
            Proof last=proofs.get(proofs.size()-1);
            // Never leave a partially checked page in the process memo.
            if(last.hi>endIndex)endIndex=last.lo;
        }
        check(endIndex>at);
        String chain=r.chain,prior=r.prior;
        int page=0;
        long generation=r.priorGeneration;
        try(Cursor c=db.rawQuery("SELECT row_index,target_issue,role,actual_number,feature_payload,feature_hash,"
                +"source_receipt_hash,raw_row_hash,protocol_hash,input_hash,length(feature_payload) FROM "+ROWS+
                " WHERE task_id=? AND row_index>=? AND row_index<? ORDER BY row_index",new String[]{l.id,""+at,""+endIndex})){
            while(c.moveToNext()){
                Proof proof=page<proofs.size()?proofs.get(page):null;
                if(proof!=null&&proof.lo==at){
                    check(chain.equals(proof.before)&&proof.generation>generation&&
                            proof.previous.equals(prior==null?anchor(l,at,chain):prior));
                }else if(proof==null||at<proof.lo)check(prior==null);
                else check(at<proof.hi);
                check(at<endIndex&&c.getInt(0)==at&&l.sequence.equals(c.getString(8))&&l.inputHash.equals(c.getString(9))
                        &&(at<p.trainN?"TRAIN":"VALIDATION").equals(c.getString(2))
                        &&c.getLong(10)>=18&&c.getLong(10)<=8192);
                byte[] bytes=c.getBlob(4);String row=c.getString(5);
                check(featureHashCP12(l.id,l.sequence,l.inputHash,at,c.getString(2),c.getString(1),c.getInt(3),
                        c.getString(6),c.getString(7),bytes).equals(row));
                chain=hash(chain+'|'+row);at++;
                if(proof!=null&&at==proof.hi){
                    check(chain.equals(proof.after)&&row.equals(proof.last));
                    prior=proof.sum;generation=proof.generation;page++;
                }
                boolean boundary=proof==null||at<=proof.lo||at==proof.hi;
                if((at&7)==0){
                    // The original chain through this entire row (or proof) is
                    // already checked. Retain only complete boundaries on yield.
                    if(boundary)progress(r,hot,at,chain,prior,generation);
                    ResearchWorkBudgetR927.checkpoint();
                }
                if(System.nanoTime()>=end&&at<endIndex&&boundary){
                    endIndex=at;break;
                }
            }
        }
        check(at==endIndex);
        progress(r,hot,at,chain,prior,generation);
    }
    private static void progress(Review r,boolean hot,int at,String chain,String prior,long generation){
        if(at==r.checked)return;
        check(at>r.checked&&at<=r.target);
        if(r.numerical)finalRows.addAndGet(at-r.checked);
        else if(hot)newRows.addAndGet(at-r.checked);
        else revisited.addAndGet(at-r.checked);
        r.checked=at;r.chain=chain;r.prior=prior;r.priorGeneration=generation;
    }
    private static void requireLease(SQLiteDatabase db,Lease l){
        if(!live(db,l))throw new DevelopmentProductionCP12.Wait("TASK_LEASE_EXPIRED");
    }
    private static void assertTail(SQLiteDatabase db,Lease l,FeaturePrefix head,Proof tip){
        if(tip==null)return;
        check(tip.hi==head.next&&tip.after.equals(head.hash));
        try(Cursor c=db.rawQuery("SELECT feature_hash FROM "+ROWS+" WHERE task_id=? AND row_index=?",
                new String[]{l.id,""+(head.next-1)})){
            check(c.moveToFirst()&&tip.last.equals(c.getString(0)));
        }
    }
    static FeaturePrefix read(SQLiteDatabase db,Lease l,Protocol p,long deadline){
        requireLease(db,l);
        long version=schemaVersion(db);
        long epoch=guardEpoch(db,l.id);
        boolean protectedRows=epoch!=UNSAFE;
        boolean hasTable=protectedRows||exists(db,TABLE);
        FeaturePrefix head=protectedRows?readTailR24(db,l,p):readPrefix(db,l,p,p.trainN+120);
        boolean numerical=head.next==p.trainN+120;
        if(!numerical)check(head.next==0&&l.cursor.isEmpty()||l.cursor.equals("FEATURES|"+head.next+'|'+head.hash));
        Proof tip=hasTable?tip(db,l):null;
        assertTail(db,l,head,tip);
        Memo m=memo(db,l);
        Review r=m.review;
        boolean hot=protectedRows&&r!=null&&r.epoch==epoch&&r.same(db,l,version)&&r.numerical==numerical
                &&(r.matches(head,tip)||r.extendsByOne(tip));
        if(!hot){
            if(!protectedRows)fallback.incrementAndGet();
            r=new Review(db,l,version);r.epoch=epoch;r.numerical=numerical;r.catchingUp=true;
            if(!protectedRows)m.invalidate(l);
        }else r=new Review(r);
        r.seen=l.generation;r.target=head.next;r.targetHash=head.hash;r.targetProof=tip==null?null:tip.sum;
        long end=deadline-75_000_000L;
        try(MemoryBudgetCP4.Lease scratch=RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(128L<<10)){
            while(r.checked<head.next){
                ResearchWorkBudgetR927.checkpoint();
                if(System.nanoTime()>=end){
                    if(protectedRows&&version==schemaVersion(db)&&live(db,l))m.publish(r);
                    restarts.incrementAndGet();throw new DevelopmentProductionCP12.Wait("TRAIN_PREFIX_REVIEW_PAGE");
                }
                advance(db,l,p,r,hasTable,hot&&!r.catchingUp,end);
            }
            check(r.checked==head.next&&r.chain.equals(head.hash)&&Objects.equals(r.prior,r.targetProof));
            if(schemaVersion(db)!=version||(epoch>=0&&epoch!=TaskBirthR24.epoch(db,l.id))){
                m.invalidate(l);throw new DevelopmentProductionCP12.Wait("TRAIN_PREFIX_SCHEMA_CHANGED");
            }
            requireLease(db,l);
            if(r.catchingUp)fromSource.incrementAndGet();else fast.incrementAndGet();
            r.catchingUp=false;
            if(protectedRows)m.publish(r);
            return new FeaturePrefix(head.next,head.hash,protectedRows?db:null,version,r.prior,epoch);
        }catch(ResearchWorkBudgetR927.Yield|RuntimeResourceAuditR927.BudgetExceeded interrupted){
            // No SQLite work after preemption. The next reader must recheck
            // the current lease, all ten guards, schema, cursor and proof tip.
            if(protectedRows&&r.checked>0)m.publish(r);
            restarts.incrementAndGet();
            throw interrupted;
        }catch(DevelopmentProductionCP12.Wait deferred){throw deferred;}
        catch(RuntimeException conflict){m.invalidate(l);throw conflict;}
    }
    static String predecessor(SQLiteDatabase db,Lease l,Protocol p,FeaturePrefix before,List<FeatureRow> rows,String after){
        check(db.inTransaction()&&!rows.isEmpty()&&rows.size()<=64&&before.next+rows.size()<=p.trainN+120);
        if(!exists(db,TABLE))throw new DevelopmentProductionCP12.Wait("TRAIN_PREFIX_MIGRATION_REQUIRED");
        if(before.version>=0&&before.version!=schemaVersion(db))
            throw new DevelopmentProductionCP12.Wait("TRAIN_PREFIX_SCHEMA_CHANGED");
        boolean fast=before.applies(db);
        if(fast&&before.epoch!=guardEpoch(db,l.id))
            throw new DevelopmentProductionCP12.Wait("TRAIN_PREFIX_SCHEMA_CHANGED");
        FeaturePrefix current=fast?readTailR24(db,l,p):readPrefix(db,l,p,p.trainN+120);
        check(current.next==before.next&&current.hash.equals(before.hash));
        Proof tip=tip(db,l);assertTail(db,l,current,tip);
        if(fast)check(Objects.equals(before.previous,tip==null?null:tip.sum));
        if(!fast&&before.next>0){
            // No trust in a previously decoded payload on the slow path.
            Review r=new Review(db,l,schemaVersion(db));r.target=current.next;
            while(r.checked<r.target)advance(db,l,p,r,true,false,Long.MAX_VALUE);
            check(r.chain.equals(current.hash)&&Objects.equals(r.prior,tip==null?null:tip.sum));
        }
        String chain=before.hash;
        int index=before.next,bytes=0;
        for(FeatureRow row:rows){
            bytes+=row.payload.length;
            check(row.index==index&&row.role.equals(index<p.trainN?"TRAIN":"VALIDATION")
                    &&bytes<=128*1024
                    &&featureHashCP12(l.id,l.sequence,l.inputHash,index,row.role,row.issue,row.actual,
                            row.sourceHash,row.rawHash,row.payload).equals(row.hash));
            chain=hash(chain+'|'+row.hash);index++;
        }
        check(chain.equals(after));
        return tip==null?anchor(l,before.next,before.hash):tip.sum;
    }
    static void append(SQLiteDatabase db,Lease l,FeaturePrefix before,int next,String after,String previous,String last){
        check(db.inTransaction());
        String sum=digest(l,before.next,next,before.hash,after,previous,l.generation,last);
        db.execSQL("INSERT INTO "+TABLE+"(task,"+COLS+") VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{l.id,before.next,next,before.hash,after,previous,sum,l.generation,last,l.sequence,l.inputHash});
        try(Cursor c=db.rawQuery("SELECT p.digest,r.feature_hash,f.prefix_hash FROM "+TABLE+" p JOIN "+ROWS+
                " r ON r.task_id=p.task AND r.row_index=p.hi-1 JOIN "+CURSOR+" f ON f.task_id=p.task AND f.next_index=p.hi"
                +" WHERE p.task=? AND p.hi=?",new String[]{l.id,""+next})){
            check(c.moveToFirst()&&sum.equals(c.getString(0))&&last.equals(c.getString(1))&&after.equals(c.getString(2)));
        }
    }

    static final class Pace {
        // EWMA only sizes a page. A low cost can never enlarge the hard
        // memory, lease, foreground or monotonic boundaries.
        private long rowNs,commitNs;
        synchronized void row(long ns){if(ns>0)rowNs=smooth(rowNs,ns);}
        synchronized void writer(long ns){if(ns>0)commitNs=smooth(commitNs,ns);}
        private static long smooth(long prior,long n){
            n=Math.min(2_000_000_000L,n);
            return prior==0?n:(3*prior+n)/4;
        }
        synchronized long reserve(){
            return Math.max(75_000_000L,Math.min(260_000_000L,commitNs+commitNs/4));
        }
        synchronized int desired(long remaining,int left){
            if(remaining<=reserve()||left<=0)return 0;
            long available=remaining-reserve();
            int max=Math.min(64,left);
            if(rowNs<1)return max;
            // Re-sample one row when the historical estimate exceeds the
            // available window. The prepared page still cannot publish late.
            return (int)Math.min(max,Math.max(1,available/Math.max(1,rowNs)));
        }
    }
    static Pace pace(Lease l){
        MemoryBudgetCP4 b=RuntimeMemoryGuardR811.algorithmModelBudget();
        String key="CP12_PACE_R24|"+l.id+'|'+l.sequence;
        Pace pace=b.lookupR24(key,Pace.class);
        if(pace==null){pace=new Pace();b.rememberR24(key,pace,832);}
        return pace;
    }
}
