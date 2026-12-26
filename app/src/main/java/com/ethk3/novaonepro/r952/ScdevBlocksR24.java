package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.r952.TrainingScanR24.Request;
import com.ethk3.novaonepro.r952.TrainingScanR24.Progress;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.nio.charset.StandardCharsets;

/**
 * Decoder for page-local access to a previously scanned SCDEV1 input. The
 * origin is an immutable content generation (the full file digest), never
 * size/mtime. The publisher lock protects lifetime, not arbitrary writes,
 * so LockedFile still rehashes the original on every open. Block checks
 * run before a cache lookup. A legacy scan has no authority to mint blocks.
 */
final class ScdevBlocksR24 {
    private ScdevBlocksR24(){}
    static final String TABLE="r24_scdev_block",CODEC="SCDEV1_UTF8_BE_1";
    private static final AtomicLong decoded=new AtomicLong(),reused=new AtomicLong(),verified=new AtomicLong(),
            legacy=new AtomicLong(),legacyRows=new AtomicLong(),bytesVerified=new AtomicLong();
    static Map<String,Object> statistics(){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("scope","PROCESS_ONLY");m.put("decodedRows",decoded.get());m.put("reusedRows",reused.get());
        m.put("verifiedBlocks",verified.get());m.put("blockBytesChecked",bytesVerified.get());
        m.put("fullParserFallbacks",legacy.get());m.put("rowsInFullParserFallbacks",legacyRows.get());return m;
    }
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(task TEXT NOT NULL,lo INTEGER NOT NULL,hi INTEGER NOT NULL,"
            +"byte_begin INTEGER NOT NULL,byte_end INTEGER NOT NULL,first_issue TEXT NOT NULL,first_time INTEGER NOT NULL,"
            +"last_issue TEXT NOT NULL,last_time INTEGER NOT NULL,raw_hash TEXT NOT NULL,origin TEXT NOT NULL,"
            +"header TEXT NOT NULL,input_size INTEGER NOT NULL,codec TEXT NOT NULL,proof TEXT NOT NULL,"
            +"CHECK(lo>=0 AND hi>lo AND hi-lo<=128 AND hi<=5000 AND byte_begin>0 AND byte_end>byte_begin AND byte_end<input_size),"
            +"PRIMARY KEY(task,lo),UNIQUE(task,hi))");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_scdev_constant BEFORE UPDATE ON "+TABLE+
                " BEGIN SELECT RAISE(ABORT,'R24_SCDEV_CONSTANT'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_scdev_keep BEFORE DELETE ON "+TABLE+
                " BEGIN SELECT RAISE(ABORT,'R24_SCDEV_KEEP'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_scdev_unique BEFORE INSERT ON "+TABLE+
                " WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE task=NEW.task AND (lo=NEW.lo OR hi=NEW.hi))"
                +" BEGIN SELECT RAISE(ABORT,'R24_SCDEV_COLLISION'); END");
    }
    static int headerEnd(Request q){return 16+q.header.canonical.getBytes(StandardCharsets.UTF_8).length;}
    static final class Block {
        final int lo,hi,length;
        final long begin,end,firstTime,lastTime;
        final String first,last,sha,proof;
        Block(Request q,int lo,int hi,long begin,long end,String first,long firstTime,String last,long lastTime,String sha){
            this.lo=lo;this.hi=hi;this.begin=begin;this.end=end;this.first=first;this.last=last;
            this.firstTime=firstTime;this.lastTime=lastTime;this.sha=sha;
            check(lo>=0&&hi>lo&&hi-lo<=TrainingScanR24.PAGE&&hi<=DevelopmentInputCP9.MAX_ROWS
                    &&begin>0&&end>begin&&end<=q.bytes-32&&end-begin>=52L*(hi-lo)&&end-begin<=83L*(hi-lo)
                    &&firstTime>0&&lastTime>=firstTime&&TargetIssueResolver.isValid(first)&&TargetIssueResolver.isValid(last)
                    &&sha!=null&&sha.length()==64);
            length=(int)(end-begin);
            proof=V51ChecksumEngine.sha256(CODEC+"|"+q.task+'|'+q.protocol+'|'+q.input+'|'+q.header.hash+'|'+q.bytes+
                    '|'+lo+'|'+hi+'|'+begin+'|'+end+'|'+first+'|'+firstTime+'|'+last+'|'+lastTime+'|'+sha);
        }
        void save(SQLiteDatabase db,Request q,Progress old,Progress p){
            check(db.inTransaction()&&old.rows==lo&&p.rows==hi&&last.equals(p.prior)&&lastTime==p.time
                    &&begin==(lo==0?headerEnd(q):old.offset)&&end==(p.complete()?q.bytes-32:p.offset));
            db.execSQL("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                    q.task,lo,hi,begin,end,first,firstTime,last,lastTime,sha,q.input,q.header.hash,q.bytes,CODEC,proof});
        }
    }
    private static void check(boolean condition){if(!condition)throw new IllegalArgumentException("R24_SCDEV_BLOCK_CONFLICT");}

    private static final String SELECT="SELECT lo,hi,byte_begin,byte_end,first_issue,first_time,last_issue,last_time,"
            +"raw_hash,origin,header,input_size,codec,proof FROM "+TABLE+" WHERE task=? ";
    private static Block original(Cursor c,Request q){
        Block b=new Block(q,c.getInt(0),c.getInt(1),c.getLong(2),c.getLong(3),c.getString(4),
                c.getLong(5),c.getString(6),c.getLong(7),c.getString(8));
        check(q.input.equals(c.getString(9))&&q.header.hash.equals(c.getString(10))&&q.bytes==c.getLong(11)
                &&CODEC.equals(c.getString(12))&&b.proof.equals(c.getString(13)));
        return b;
    }

    /** The scan cursor is mutable. Its own checksum cannot attest to the
     * preceding immutable page. Reopen that page by index before seeking.
     * A pre-block database retains its original full CAS and parser checks. */
    static void resume(SQLiteDatabase db,Request q,Progress p){
        check(p.rows>0&&TargetIssueResolver.isValid(q.validLast)
                &&TargetIssueResolver.sequenceOrdinalSU1(q.validLast)
                -TargetIssueResolver.sequenceOrdinalSU1(p.prior)==p.count-p.rows);
        try(Cursor c=db.rawQuery(SELECT+"ORDER BY hi DESC LIMIT 2",new String[]{q.task})){
            if(!c.moveToFirst())return;
            Block last=original(c,q);
            check(last.hi==p.rows&&last.last.equals(p.prior)&&last.lastTime==p.time
                    &&last.end==(p.complete()?q.bytes-32:p.offset));
            if(last.lo==0)check(last.begin==headerEnd(q));
            if(c.moveToNext()){
                Block previous=original(c,q);
                check(previous.hi==last.lo&&previous.end==last.begin&&previous.lastTime<last.firstTime
                        &&TargetIssueResolver.exact(previous.last,last.first).valid);
            }
        }
    }
    static List<Block> load(SQLiteDatabase db,Request q,Progress p){
        check(p.complete());
        List<Block> pages=new ArrayList<>();
        // Very small interrupted reads may generate many fragments. Bound
        // the object list; the original parser remains a valid fallback.
        try(Cursor c=db.rawQuery(SELECT+"ORDER BY lo LIMIT 129",
                new String[]{q.task})){
            while(c.moveToNext()){
                if(pages.size()==128)return null;
                Block b=original(c,q);
                pages.add(b);
            }
        }
        return contiguous(q,p,pages)?pages:null;
    }
    static boolean contiguous(Request q,Progress p,List<Block> pages){
        int at=0;long offset=headerEnd(q),time=0;String prior="";
        for(Block b:pages){
            if(b.lo>at)return false;
            check(b.lo==at&&b.begin==offset&&b.hi<=p.count&&time<b.firstTime
                    &&(at==0||TargetIssueResolver.exact(prior,b.first).valid));
            at=b.hi;offset=b.end;prior=b.last;time=b.lastTime;
        }
        if(at!=p.count)return false;
        check(p.complete()&&prior.equals(p.prior)&&time==p.time&&offset==q.bytes-32);
        return true;
    }
    static DevelopmentInputCP9.Input open(SQLiteDatabase db,TrainingCasCP12.LockedFile raw,Request q,Progress p,
                                           MemoryBudgetCP4 budget)throws IOException{
        raw.requireOpen();
        check(raw.hash.equals(q.input)&&raw.bytes==q.bytes&&p.complete());
        // Keep the original peak reservation even on low-RAM devices. Book
        // and temporary buffers fit inside the original 2 MiB parser budget.
        MemoryBudgetCP4.Lease held=budget.acquire(DevelopmentInputCP9.RETAINED_BUDGET);
        boolean handedOff=false;
        try{
            List<Block> blocks=load(db,q,p);
            if(blocks!=null){
                DevelopmentInputCP9.Input in=DevelopmentInputCP9.paged(q.header,q.input,q.bytes,p.count,held,
                        new Source(raw,blocks,budget,p.count));
                handedOff=true;
                return in;
            }
            legacy.incrementAndGet();legacyRows.addAndGet(p.count);
        }finally{if(!handedOff)held.close();}
        return DevelopmentInputCP9.fromVerifiedR24(raw,q.header,budget);
    }
    static DevelopmentInputCP9.Input partial(TrainingCasCP12.LockedFile raw,Request q,Progress p,List<Block> blocks,
                                            MemoryBudgetCP4 budget){
        raw.requireOpen();
        check(raw.hash.equals(q.input)&&raw.bytes==q.bytes&&p.complete()&&contiguous(q,p,blocks));
        MemoryBudgetCP4.Lease reservation=budget.acquire(DevelopmentInputCP9.RETAINED_BUDGET);
        try{
            return DevelopmentInputCP9.paged(q.header,q.input,q.bytes,p.count,reservation,
                    new Source(raw,blocks,budget,p.count));
        }catch(RuntimeException|Error failure){reservation.close();throw failure;}
    }
    static final class Decoded {
        final String[] issues;
        final long[] times;
        final byte[] digits;
        Decoded(byte[] bytes,Block b,String prior,long previous)throws IOException{
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes));
            int n=b.hi-b.lo;issues=new String[n];times=new long[n];digits=new byte[n*10];
            for(int j=0;j<n;j++){
                DevelopmentInputCP9.FrameR24 f=DevelopmentInputCP9.readFrameR24(in,prior,previous);
                issues[j]=prior=f.issue;times[j]=previous=f.time;
                System.arraycopy(f.numbers,0,digits,j*10,10);
            }
            check(in.read()==-1&&b.first.equals(issues[0])&&b.firstTime==times[0]&&b.last.equals(prior)&&b.lastTime==previous);
        }
    }
    static final class Source {
        final TrainingCasCP12.LockedFile file;
        final List<Block> pages;final MemoryBudgetCP4 budget;final int[] slots;
        private Source(TrainingCasCP12.LockedFile raw,List<Block> blocks,MemoryBudgetCP4 memory,int count){
            file=raw;budget=memory;pages=new ArrayList<>(blocks);
            slots=new int[count];
            for(int i=0;i<pages.size();i++){
                Block b=pages.get(i);Arrays.fill(slots,b.lo,b.hi,i);
            }
        }
        void require(int index,String[] issues,long[] times,byte[] digits){
            file.requireOpen();
            if(issues[index]!=null)return;
            ResearchWorkBudgetR927.checkpoint();
            int k=slots[index];Block b=pages.get(k);
            long time=k==0?0:pages.get(k-1).lastTime;
            String prior=k==0?"":pages.get(k-1).last;
            byte[] data=new byte[b.length];
            try(RandomAccessFile raw=new RandomAccessFile(file.file,"r")){
                check(raw.length()==file.bytes);
                raw.seek(b.begin);raw.readFully(data);
                check(TrainingCasCP12.hex(TrainingCasCP12.sha().digest(data)).equals(b.sha));
                verified.incrementAndGet();bytesVerified.addAndGet(data.length);
                String key="SCDEV_BLOCK_R24|"+file.hash+'|'+b.begin+'|'+b.end+'|'+prior+'|'+time+'|'+b.sha;
                Decoded page=budget.lookupR24(key,Decoded.class);
                if(page==null){
                    page=new Decoded(data,b,prior,time);
                    decoded.addAndGet(page.issues.length);
                    budget.rememberR24(key,page,2048L+192L*page.issues.length);
                }else reused.addAndGet(page.issues.length);
                check(page.issues.length==b.hi-b.lo&&b.first.equals(page.issues[0])&&b.firstTime==page.times[0]
                        &&b.last.equals(page.issues[page.issues.length-1])&&b.lastTime==page.times[page.issues.length-1]);
                System.arraycopy(page.times,0,times,b.lo,page.times.length);
                System.arraycopy(page.digits,0,digits,b.lo*10,page.digits.length);
                System.arraycopy(page.issues,0,issues,b.lo,page.issues.length);
            }catch(EOFException truncated){throw new IllegalArgumentException("R24_SCDEV_TRUNCATED",truncated);}
            catch(IOException fault){throw new DevelopmentProductionCP12.Wait("WAIT_INPUT_IO",fault);}
        }
    }
}
