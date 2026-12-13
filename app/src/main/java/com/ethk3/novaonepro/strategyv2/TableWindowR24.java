package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * A browser compares the ordered, typed source twice per request. It keeps only a digest in
 * saved state and never holds a transaction across pages. data_version is connection-local.
 */
public final class TableWindowR24 {
    static final int MAX_MANIFEST_ROWS=20000,MAX_MANIFEST_BYTES=16*1024*1024;
    private TableWindowR24(){}
    static final class Digest {
        final MessageDigest hash;
        private final byte[] buffer=new byte[8192];
        private int used;
        int bytes;
        Digest(){
            try{hash=MessageDigest.getInstance("SHA-256");}
            catch(NoSuchAlgorithmException unavailable){throw new IllegalStateException(unavailable);}
        }
        private void flush(){
            if(used>0)hash.update(buffer,0,used);
            used=0;
        }
        void type(int code){
            if(used==buffer.length)flush();
            buffer[used++]=(byte)code;
        }
        void number(long v){
            if(buffer.length-used<8)flush();
            for(int k=56;k>=0;k-=8)buffer[used++]=(byte)(v>>>k);
            bytes+=8;
        }
        void data(byte[] raw){
            number(raw.length);
            if(raw.length>buffer.length-used)flush();
            if(raw.length>=buffer.length)hash.update(raw);
            else{System.arraycopy(raw,0,buffer,used,raw.length);used+=raw.length;}
            bytes+=raw.length;
        }
        void text(String s){data(s.getBytes(StandardCharsets.UTF_8));}
        void cell(Cursor c,int i){
            int type=c.getType(i);
            type(type);
            switch(type){
                case Cursor.FIELD_TYPE_NULL:break;
                case Cursor.FIELD_TYPE_INTEGER:number(c.getLong(i));break;
                case Cursor.FIELD_TYPE_FLOAT:number(Double.doubleToLongBits(c.getDouble(i)));break;
                case Cursor.FIELD_TYPE_STRING:text(c.getString(i));break;
                case Cursor.FIELD_TYPE_BLOB:data(c.getBlob(i));break;
                default:throw new IllegalStateException("UNSUPPORTED_TABLE_CELL");
            }
        }
        String finish(){flush();return StatsR27.sha256(hash.digest());}
    }
    // Start the worker and initialise the cursor codec while the controls are inflated.
    public static void prepareReader(){
        Digest digest=new Digest();
        digest.text(JsonR27.write(Collections.emptyMap()));digest.finish();
    }
    // Only a dedicated read-only handle without connection pooling has a comparable
    // data_version. The inter-page identity always remains the typed content digest.
    private static Long version(SQLiteDatabase db,CancellationSignal signal){
        try{
            if(!db.isReadOnly()||db.isWriteAheadLoggingEnabled())return null;
            try(Cursor c=db.rawQuery("PRAGMA data_version",null,signal)){
                return c.moveToFirst()&&!c.isNull(0)?c.getLong(0):null;
            }
        }catch(android.os.OperationCanceledException cancelled){throw cancelled;}
        catch(RuntimeException|LinkageError unsupported){return null;}
    }
    private static String scan(SQLiteDatabase db,String id,Map<String,String> filters,CancellationSignal signal){
        Digest digest=new Digest();
        digest.text(id);
        digest.text(JsonR27.write(new TreeMap<>(filters)));
        String source=ResearchTableAdaptersR30R1.query(id);
        if(source==null)throw new IllegalArgumentException("UNKNOWN_TABLE");
        if(large(db,source,signal))return null;
        // Include all retained rows, since totals and attribution describe the unfiltered set.
        if("T09".equals(id)){
            boolean commits=false;
            try(Cursor c=db.rawQuery("PRAGMA table_info(r30r1_analysis_run)",null,signal)){
                while(c.moveToNext())commits|="source_commit".equals(c.getString(1));
            }
            source=source.replace("SELECT r.run_id,",commits?
                    "SELECT r.run_id,r.recorded_at,r.source_commit,":"SELECT r.run_id,r.recorded_at,");
        }
        digest.text(source);
        try(Cursor c=db.rawQuery(source+" LIMIT "+(MAX_MANIFEST_ROWS+1),null,signal)){
            int count=0;
            while(c.moveToNext()){
                signal.throwIfCanceled();
                if(++count>MAX_MANIFEST_ROWS)return null;
                digest.number(c.getColumnCount());
                for(int i=0;i<c.getColumnCount();i++){
                    digest.cell(c,i);
                    if(digest.bytes>MAX_MANIFEST_BYTES)return null;
                }
            }
            digest.number(count);
        }
        return digest.finish();
    }

    private static boolean large(SQLiteDatabase db,String source,CancellationSignal signal){
        int order=source.lastIndexOf(" ORDER BY ");
        try(Cursor c=db.rawQuery("SELECT 1 FROM ("+source.substring(0,order)+") LIMIT 1 OFFSET "+MAX_MANIFEST_ROWS,null,signal)){
            return c.moveToFirst();
        }
    }

    // Large sources stay navigable. A page is pinned before the user requests it and
    // checked again when opened. Unseen pages are expressly outside this guarantee.
    private static String boundary(SQLiteDatabase db,String id,Map<String,String> filters,long offset,
            int size,CancellationSignal signal){
        ResearchTableAdaptersR30R1.Page p=ResearchTableAdaptersR30R1.page(id,filters,offset,size);
        Digest digest=new Digest();
        digest.text(id);digest.text(p.sql);digest.text(JsonR27.write(Arrays.asList(p.args)));
        try(Cursor c=db.rawQuery(p.sql,p.args,signal)){
            while(c.moveToNext()){
                signal.throwIfCanceled();
                digest.number(c.getColumnCount());
                for(int i=0;i<c.getColumnCount();i++)digest.cell(c,i);
            }
        }
        return digest.finish();
    }
    private static String liveVersion(String digest,Map<String,Object> result){
        return "page-"+StatsR27.sha256(digest+"|"+result.get("totalRetained")+"|"+result.get("totalMatchingRows")
                +"|"+result.get("currentSourceRows"));
    }
    public static final class Changed extends IllegalStateException {
        Changed(){super("TABLE_SOURCE_CHANGED_REFRESH_REQUIRED");}
    }
    public static Map<String,Object> read(SQLiteDatabase db,String id,Map<String,String> filters,
            long offset,int size,String expected,CancellationSignal signal){
        return read(db,id,filters,offset,size,expected,signal,null);
    }
    public static Map<String,Object> read(SQLiteDatabase db,String id,Map<String,String> filters,
            long offset,int size,String expected,CancellationSignal signal,java.util.function.Consumer<String> progress){
        if(signal==null)signal=new CancellationSignal();
        signal.throwIfCanceled();
        if(progress!=null)progress.accept("MANIFEST");
        Map<String,String> bound=filters==null?Collections.emptyMap():new TreeMap<>(filters);
        ResearchTableAdaptersR30R1.page(id,bound,offset,size);
        if(offset>0&&expected==null)throw new Changed();
        Long opening=version(db,signal);
        String first=scan(db,id,bound,signal);
        if(expected!=null&&first!=null&&!expected.equals(first))throw new Changed();
        String pageBefore=first==null?boundary(db,id,bound,offset,size,signal):null;
        if(progress!=null)progress.accept("QUERY");
        Map<String,Object> result=new LinkedHashMap<>(ResearchTableAdaptersR30R1.readPageR31(db,id,bound,offset,size,signal));
        signal.throwIfCanceled();
        if(progress!=null)progress.accept("VERIFY");
        if(first==null){
            String here=liveVersion(pageBefore,result);
            if(expected!=null&&!expected.equals(here))throw new Changed();
            if(offset>0&&"EMPTY_NO_ROWS".equals(result.get("status")))throw new Changed();
            result.put("browseVersion",here);
            if(Boolean.TRUE.equals(result.get("hasMore"))){
                long next=((Number)result.get("nextOffset")).longValue();
                result.put("nextBrowseVersion",liveVersion(boundary(db,id,bound,next,size,signal),result));
            }
            if(!pageBefore.equals(boundary(db,id,bound,offset,size,signal)))throw new Changed();
            result.put("paginationConsistency","LIVE_PAGES_BOUND_TO_PREVIOUS_PREVIEW_NO_GLOBAL_SNAPSHOT");
        }else{
            boolean sameConnection=opening!=null&&opening.equals(version(db,signal));
            if(!sameConnection&&!first.equals(scan(db,id,bound,signal)))throw new Changed();
            if(offset>0&&!Boolean.TRUE.equals(result.get("totalKnown")))throw new Changed();
            result.put("browseVersion",first);
            if(Boolean.TRUE.equals(result.get("hasMore")))result.put("nextBrowseVersion",first);
            result.put("paginationConsistency",sameConnection?
                    "ORDERED_SOURCE_AND_FILTER_SHA256_VERIFIED_SINGLE_READER_VERSION":
                    "ORDERED_SOURCE_AND_FILTER_SHA256_BEFORE_AND_AFTER");
        }
        result.remove("receiptSha256");
        result.put("receiptSha256",StatsR27.sha256(JsonR27.write(result)));
        return Collections.unmodifiableMap(result);
    }
}
