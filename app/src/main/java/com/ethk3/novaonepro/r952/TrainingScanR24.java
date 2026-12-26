package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.io.*;
import java.util.Map;

/** SCDEV1 verification. Persist only parser position, chronology and SHA state.
 * An interrupted prefix is never admissible as a completed source. */
public final class TrainingScanR24 {
    private TrainingScanR24(){}
    static final int PAGE=128;
    static final String TABLE="r24_training_input_scan";
    public static void install(SQLiteDatabase db){
        ScdevBlocksR24.install(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(task_id TEXT PRIMARY KEY,protocol TEXT NOT NULL,"
                +"input_hash TEXT NOT NULL,header_hash TEXT NOT NULL,row_count INTEGER NOT NULL,consumed INTEGER NOT NULL,"
                +"byte_offset INTEGER NOT NULL,prior_issue TEXT NOT NULL,prior_open INTEGER NOT NULL,"
                +"state BLOB NOT NULL CHECK(length(state)=111),state_hash TEXT NOT NULL,updated_at INTEGER NOT NULL)");
    }
    static final class Request {
        final String task,input,protocol;
        final long bytes;final int required,trainN;
        final DevelopmentInputCP9.Header header;
        final String first,last,validFirst,validLast;
        Request(String task,String input,String protocol,long bytes,int required,int trainN,Map<String,Object> p){
            need(input.matches("[a-f0-9]{64}")&&input.equals(p.get("inputHash"))
                    &&protocol.equals(V51ChecksumEngine.sha256(StrictCanonicalJson.writeContext(p)))
                    &&bytes>=48&&bytes<=DevelopmentInputCP9.MAX_BYTES,"INPUT_IDENTITY");
            this.task=task;this.input=input;this.protocol=protocol;this.bytes=bytes;this.required=required;this.trainN=trainN;
            header=new DevelopmentInputCP9.Header(DevelopmentProductionCP12.str(p,"header"));
            first=DevelopmentProductionCP12.str(p,"trainFirst");last=DevelopmentProductionCP12.str(p,"trainLast");
            validFirst=DevelopmentProductionCP12.str(p,"validationFirst");validLast=DevelopmentProductionCP12.str(p,"validationLast");
        }
        void requireBoundary(DevelopmentInputCP9.Split s,int row,String issue){
            if(row==s.trainFirst)need(issue.equals(first),"TRAIN_START");
            if(row==s.trainEnd-1)need(issue.equals(last),"TRAIN_END");
            if(row==s.validationFirst)need(issue.equals(validFirst),"VALIDATION_START");
            if(row==s.validationEnd-1)need(issue.equals(validLast),"VALIDATION_END");
        }
    }
    static final class Progress {
        final int count,rows;final long offset,time;final String prior,hash;private final byte[] state;
        final ScdevBlocksR24.Block block;
        Progress(Request q,int count,int rows,long offset,String prior,long time,byte[] checkpoint){
            this(q,count,rows,offset,prior,time,checkpoint,null);
        }
        Progress(Request q,int count,int rows,long offset,String prior,long time,byte[] checkpoint,ScdevBlocksR24.Block block){
            this.block=block;
            this.count=count;this.rows=rows;this.offset=offset;this.prior=prior;this.time=time;
            need(count>=0&&count<=DevelopmentInputCP9.MAX_ROWS&&rows>=0&&rows<=count
                    &&offset>=0&&offset<=q.bytes&&(rows==0?count==0&&offset==0&&time==0&&prior.isEmpty()
                    :time>0&&TargetIssueResolver.isValid(prior)&&(rows==count)==(offset==q.bytes)),"POSITION");
            state=checkpoint.clone();
            ResumableSha256CP12 sha=ResumableSha256CP12.restore(state,offset);
            if(complete())need(q.input.equals(sha.digestHex()),"FINAL_DIGEST");
            hash=V51ChecksumEngine.sha256("R24_SCDEV_SCAN_1|"+q.task+'|'+q.protocol+'|'+q.input+'|'+q.header.hash
                    +'|'+q.bytes+'|'+q.required+'|'+q.trainN+'|'+count+'|'+rows+'|'+offset+'|'+prior+'|'+time+'|'
                    +TrainingCasCP12.hex(state));
        }
        boolean complete(){return rows>0&&rows==count;}
        byte[] checkpoint(){return state.clone();}
        static Progress start(Request q){return new Progress(q,0,0,0,"",0,new ResumableSha256CP12().checkpoint());}
    }
    private static final class Hashed extends InputStream {
        final InputStream raw;final ResumableSha256CP12 sha;java.security.MessageDigest chunk;
        final long limit;final byte[] one=new byte[1];
        Hashed(InputStream raw,Progress p,long max){
            this.raw=new BufferedInputStream(raw,16384);sha=ResumableSha256CP12.restore(p.state,p.offset);limit=max;
        }
        public int read()throws IOException{int n=read(one,0,1);return n<0?-1:one[0]&255;}
        public int read(byte[] b,int off,int len)throws IOException{
            need(len>=0&&len<=limit-sha.byteCount(),"SIZE");
            int n=raw.read(b,off,len);if(n>0){sha.update(b,off,n);if(chunk!=null)chunk.update(b,off,n);}return n;
        }
    }
    static Progress read(InputStream source,Request q,Progress old,long deadline)throws IOException{
        need(!old.complete(),"ALREADY_VERIFIED");
        Hashed bytes=new Hashed(source,old,q.bytes);DataInputStream in=new DataInputStream(bytes);
        int count=old.rows==0?DevelopmentInputCP9.readHeaderR24(in,q.bytes,q.header):old.count;
        DevelopmentInputCP9.Split split=DevelopmentInputCP9.splitR24(count,q.required);
        need(split.trainN==q.trainN,"SPLIT");
        long offset=bytes.sha.byteCount();
        bytes.chunk=TrainingCasCP12.sha();
        int i=old.rows;String prior=old.prior,first=null;long time=old.time,firstTime=0;
        int limit=ResearchWorkBudgetR927.pageLimitR35(PAGE);
        while(i<count&&i-old.rows<limit&&System.nanoTime()<deadline){
            if(((i-old.rows)&15)==0)ResearchWorkBudgetR927.checkpointRealtime();
            DevelopmentInputCP9.FrameR24 r=DevelopmentInputCP9.readFrameR24(in,prior,time);
            if(i==old.rows){first=r.issue;firstTime=r.time;}
            q.requireBoundary(split,i,r.issue);prior=r.issue;time=r.time;i++;
        }
        if(i==old.rows)return old;
        ScdevBlocksR24.Block block=new ScdevBlocksR24.Block(q,old.rows,i,offset,bytes.sha.byteCount(),
                first,firstTime,prior,time,TrainingCasCP12.hex(bytes.chunk.digest()));
        bytes.chunk=null;
        if(i==count){
            String digest=bytes.sha.digestHex();byte[] tail=new byte[32];in.readFully(tail);
            need(digest.equals(TrainingCasCP12.hex(tail)),"BODY_HASH");
            need(bytes.raw.read()==-1&&bytes.sha.byteCount()==q.bytes,"TRAILING");
        }
        return new Progress(q,count,i,bytes.sha.byteCount(),prior,time,bytes.sha.checkpoint(),block);
    }
    static Progress load(SQLiteDatabase db,Request q){
        try(Cursor c=db.rawQuery("SELECT protocol,input_hash,header_hash,row_count,consumed,byte_offset,prior_issue,"
                +"prior_open,state,state_hash FROM "+TABLE+" WHERE task_id=?",new String[]{q.task})){
            if(!c.moveToFirst())return Progress.start(q);
            need(q.protocol.equals(c.getString(0))&&q.input.equals(c.getString(1))&&q.header.hash.equals(c.getString(2)),"CHANGED");
            Progress p=new Progress(q,c.getInt(3),c.getInt(4),c.getLong(5),c.getString(6),c.getLong(7),c.getBlob(8));
            need(p.hash.equals(c.getString(9))&&!c.moveToNext(),"CURSOR_HASH");
            ScdevBlocksR24.resume(db,q,p);
            return p;
        }
    }
    static void commit(SQLiteDatabase db,Request q,Progress old,Progress p,Lease lease){
        need(db.inTransaction()&&q.task.length()==64,"TRANSACTION");
        if(lease!=null){
            need(ResearchTaskQueueR967.owns(db,lease)&&q.task.equals(lease.id)&&q.input.equals(lease.inputHash)
                    &&q.protocol.equals(lease.sequence),"LEASE");
        }else try(Cursor c=db.rawQuery("SELECT 1 FROM "+ResearchTaskQueueR967.TABLE+" t WHERE task_id=?"
                +" AND kind='TRAIN_CANDIDATE' AND status='FAILED_TERMINAL' AND stream_seq=? AND input_hash=?"
                +" AND NOT EXISTS(SELECT 1 FROM "+TrainingRecoveryR343.TABLE+" r WHERE r.failed_task_id=t.task_id)",
                new String[]{q.task,q.protocol,q.input})){
            need(c.moveToFirst(),"RECOVERY_MOVED");
        }
        need(p.rows>old.rows&&p.rows-old.rows<=PAGE&&old.hash.equals(load(db,q).hash),"CAS");
        if(old.rows==0)db.execSQL("INSERT INTO "+TABLE+"(task_id,protocol,input_hash,header_hash,row_count,consumed,"
                +"byte_offset,prior_issue,prior_open,state,state_hash,updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{q.task,q.protocol,q.input,q.header.hash,p.count,p.rows,p.offset,p.prior,p.time,p.checkpoint(),
                        p.hash,System.currentTimeMillis()});
        else db.execSQL("UPDATE "+TABLE+" SET consumed=?,byte_offset=?,prior_issue=?,prior_open=?,state=?,"
                +"state_hash=?,updated_at=? WHERE task_id=? AND state_hash=?",new Object[]{p.rows,p.offset,p.prior,p.time,
                        p.checkpoint(),p.hash,System.currentTimeMillis(),q.task,old.hash});
        need(DevelopmentProductionCP12.changed(db)==1&&p.block!=null,"CURSOR_WRITE");
        p.block.save(db,q,old,p);
        need(p.hash.equals(load(db,q).hash),"CURSOR_READBACK");
    }
    static Progress advance(DbStore store,Request q,Lease lease,long deadline)throws IOException{
        Progress old=load(store.readable(),q);
        if(old.complete())return old;
        long stop=deadline-50_000_000L;
        if(System.nanoTime()>=stop)return old;
        long entered=System.nanoTime();
        // A short scan no longer necessarily costs a full queue rotation.
        // Keep the first page's budget, then spend at most a quarter of
        // the remaining slot (capped at 80ms) on extra complete pages.
        long burst=entered+Math.min(80_000_000L,Math.max(0L,stop-entered)/4);
        try(MemoryBudgetCP4.Lease reservation=RuntimeMemoryGuardR811.algorithmModelBudget().acquire(1L<<20)){
            Progress cursor=old;
            for(int n=0;n<4&&!cursor.complete();n++){
                ResearchWorkBudgetR927.checkpoint();
                if(n>0&&(System.nanoTime()>=burst||ResearchWorkBudgetR927.remainingMs()<=75
                        ||ResearchWorkBudgetR927.pageLimitR35(PAGE)<PAGE))break;
                Progress before=cursor;
                Progress next=TrainingCasCP12.scanR24(store.researchInputRootCP11(),q,before,n==0?stop:burst);
                if(next==before)break;
                ResearchWorkBudgetR927.checkpointRealtime();
                cursor=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_TRAIN_SCAN",db->{
                    commit(db,q,before,next,lease);return next;
                });
                if(next.rows-before.rows<PAGE)break;
            }
            return cursor;
        }
    }
    private static void need(boolean ok,String reason){if(!ok)throw new IllegalArgumentException("R24_SCDEV_"+reason);}
}
