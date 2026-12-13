package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbHelper;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.nio.ByteBuffer;
import java.util.Arrays;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixHistoricalDrawCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.CheckpointCP4;

/** Keyset pages off the writer. A correction between pages may waste optional work
 * but cannot qualify a partial or mixed prefix. The online PIT independently packs
 * all required original records and selects by a digest of every byte. */
final class MatrixOfflineR24 {
    private MatrixOfflineR24(){}
    static final int ROW=34, PAGE=256;
    private static final class Packed implements Prefix {
        final byte[] records;
        private final ByteBuffer bytes;
        final String target;
        Packed(String target,byte[] bytes){
            this.target=target;records=bytes;this.bytes=ByteBuffer.wrap(bytes).asReadOnlyBuffer();
        }
        public String target(){return target;}
        public int size(){return records.length/ROW;}
        private int ix(int i){
            if(i<0||i>=size())throw new IllegalArgumentException("DRAW_MATRIX_TARGET_LABEL_FORBIDDEN");
            return (size()-1-i)*ROW;
        }
        public String issue(int i){return Long.toString(bytes.getLong(ix(i)));}
        public long time(int i){return bytes.getLong(ix(i)+8);}
        public int digit(int i,int p){return records[ix(i)+24+p-1]-1;}
    }
    private static final class Work {
        final String matrix;
        final Packed input;
        final MatrixStepsR24.Page page;
        Work(Spec s,Packed input,MatrixStepsR24.Page page){
            this.matrix=s.matrixId;this.input=input;this.page=page;
        }
        long retained(){return 16384L+input.records.length;}
    }
    private static Packed read(SQLiteDatabase db,Packed prior,int required,int count,long end){
        int have=prior.size(),take=Math.min(required-have,count);
        String before=have==0?prior.target:prior.issue(0);
        ByteBuffer buf=ByteBuffer.wrap(Arrays.copyOf(prior.records,(have+take)*ROW));
        buf.position(have*ROW);
        try(Cursor c=db.rawQuery("SELECT issue,open_time,fetch_time,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 "
                +"FROM "+DbHelper.TABLE_DRAWS+" WHERE dirty=0 AND issue<? ORDER BY issue DESC LIMIT ?",
                new String[]{before,Integer.toString(take)})){
            for(int i=0;i<take;i++){
                if((i&15)==0){
                    if(i>0&&System.nanoTime()+6_000_000L>=end)break;
                    MatrixWarmR24.check(end);
                }
                if(!c.moveToNext())throw new IllegalStateException("WAIT_MATRIX_HISTORY");
                String issue=c.getString(0);
                if(!TargetIssueResolver.exact(issue,before).valid)throw new IllegalStateException("DRAW_MATRIX_PIT_SEQUENCE");
                long opened=c.getLong(1),fetched=c.getLong(2);
                if(opened<=0||fetched<0)throw new IllegalStateException("MATRIX_PREFIX_CLOCK");
                buf.putLong(Long.parseLong(issue)).putLong(opened).putLong(fetched);
                int mask=0;
                for(int j=3;j<13;j++){
                    int x=c.getInt(j);
                    if(x<1||x>10||(mask&(1<<x))!=0)throw new IllegalStateException("MATRIX_HISTORY_TRUTH_INVALID");
                    mask|=1<<x;buf.put((byte)x);
                }
                before=issue;
            }
        }
        return new Packed(prior.target,buf.position()==buf.capacity()?buf.array():Arrays.copyOf(buf.array(),buf.position()));
    }
    static String step(SQLiteDatabase db,Spec s,String target,long end,int chunk,MemoryBudgetCP4 memory){
        if(db.inTransaction())throw new IllegalStateException("MATRIX_PREFIX_IN_WRITER");
        if(!drawable(s.type)||chunk<1||chunk>PAGE||!TargetIssueResolver.isValid(target))
            throw new IllegalArgumentException("MATRIX_PREFIX_INPUT");
        MatrixWarmR24.check(end);
        String owner="R24_PREFIX_PROGRESS/"+hash(db.getPath());
        Work work=memory.lookupR24(owner,Work.class);
        int required=new Partition(s.type,s.partition).required(s.type,s.window);
        if(work==null||!work.matrix.equals(s.matrixId)||!work.input.target.equals(target)){
            work=new Work(s,new Packed(target,new byte[0]),null);
        }
        try{
            if(work.input.size()<required){
                Packed input=read(db,work.input,required,chunk,end);
                work=new Work(s,input,null);
                if(!memory.replaceMatrixWorkR24(owner,work,work.retained()))return "MATRIX_PREFIX_MEMORY";
                return "READ|"+input.size()+"|"+required;
            }
            Packed input=work.input;
            String key=MatrixWarmR24.key(s,target,required,bytesHash(input.records));
            CheckpointCP4 cp=MatrixWarmR24.reuse(memory,key,s,input.issue(required-1));
            if(cp==null){
                if(work.page==null||work.page.rows<required){
                    MatrixStepsR24.Page page=MatrixStepsR24.advance(s,input,work.page,chunk,end,true);
                    work=new Work(s,input,page);
                    if(!memory.replaceMatrixWorkR24(owner,work,work.retained()))return "MATRIX_PREFIX_MEMORY";
                    return "PROJECT|"+page.rows+"|"+required;
                }
                cp=MatrixStepsR24.finish(s,input,work.page,end);
                if(!MatrixWarmR24.remember(memory,key,cp,end))return "MATRIX_PREFIX_MEMORY";
            }
            memory.replaceMatrixWorkR24(owner,null,0);
            return "PREPARED|"+cp.lastReceipt+'|'+cp.payloadHash;
        }catch(MatrixWarmR24.Expired partial){
            throw partial;
        }catch(IllegalArgumentException|IllegalStateException bad){
            memory.replaceMatrixWorkR24(owner,null,0);throw bad;
        }
    }
}
