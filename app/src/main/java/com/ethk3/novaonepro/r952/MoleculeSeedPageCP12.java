package com.ethk3.novaonepro.r952;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Deterministic bounded asset pages. Director IMPORT is the only dispatcher; no model or REAL authority. */
public final class MoleculeSeedPageCP12 {
    public static final int ROWS=4200, BYTES=3265020, PAGE_ROWS=25, PAGE_BYTES=65536, LINE_BYTES=8192;
    public static final String SHA="b4ab9a61e2a36a4a426d0588ffb52350a25c09165273f802b9aa4c63e3c726ad";
    public interface NanoClock { long now(); }
    public static final class Cursor {
        public final int row; public final long offset,generation; public final String prefix;
        private final byte[] state;
        public Cursor(int row,long offset,long generation,String prefix,byte[] state) {
            need(row>=0&&row<=ROWS&&offset>=0&&offset<=BYTES&&generation>=0,"SEED_CURSOR_RANGE");
            ResumableSha256CP12 sha=ResumableSha256CP12.restore(state,offset);
            need(sha.digestHex().equals(prefix),"SEED_CURSOR_SHA");
            this.row=row;this.offset=offset;this.generation=generation;this.prefix=prefix;this.state=state.clone();
        }
        public static Cursor zero(){ResumableSha256CP12 s=new ResumableSha256CP12();return new Cursor(0,0,0,s.digestHex(),s.checkpoint());}
        public byte[] shaState(){return state.clone();}
        public boolean fullyVerified(){return row==ROWS&&offset==BYTES&&prefix.equals(SHA);}
    }
    public static final class Page {
        public final Cursor before,after;public final List<String> rawRows;public final int bytesRead;
        final boolean authenticated;
        private Page(Cursor before,Cursor after,List<String> rows,int bytesRead,boolean bound){this.authenticated=bound;this.before=before;this.after=after;this.rawRows=Collections.unmodifiableList(new ArrayList<>(rows));this.bytesRead=bytesRead;}
    }
    /** Caller must open precisely at before.offset. At most 64KiB is read; resume never skips prefix.
     * An unread or uncommitted tail is read again from after.offset, never hashed twice.
     * Time budget checked per bounded line, so completed earlier lines can commit on yield. */
    public static Page prepare(InputStream input,Cursor before,int stopRow,long deadlineNanos,NanoClock clock)throws IOException {
        return read(input,before,stopRow,deadlineNanos,clock,
                com.ethk3.novaonepro.ResearchWorkBudgetR927.pageLimitR35(PAGE_ROWS));
    }
    // Finish verifying at most one bounded block, even when the compiler
    // can accept only one of its rows. Never publish an unauthenticated tail.
    static Page authenticated(InputStream input,Cursor before,int stop,long deadlineNanos,NanoClock clock)throws IOException{
        if(before.row>=stop)return null;
        int boundary=(before.row/PAGE_ROWS+1)*PAGE_ROWS;
        Page page=read(input,before,boundary,deadlineNanos,clock,PAGE_ROWS);
        if(page==null||page.after.row!=boundary)return null;
        need(SeedBlocksR35.at(boundary).equals(page.after.prefix),"R35_SEED_BLOCK_DRIFT");
        page=new Page(page.before,page.after,page.rawRows,page.bytesRead,true);
        int accepted=Math.min(stop-before.row,com.ethk3.novaonepro.ResearchWorkBudgetR927.pageLimitR35(PAGE_ROWS));
        return accepted>=page.rawRows.size()?page:completedPrefix(page,accepted);
    }
    private static Page read(InputStream input,Cursor before,int stopRow,long deadlineNanos,NanoClock clock,int limit)throws IOException{
        need(input!=null&&before!=null&&clock!=null&&stopRow>=before.row&&stopRow<=ROWS,"SEED_PAGE_INPUT");
        if(before.row==stopRow||clock.now()>=deadlineNanos)return null;
        byte[] buffer=new byte[(int)Math.min(PAGE_BYTES,BYTES-before.offset)];
        ResumableSha256CP12 sha=ResumableSha256CP12.restore(before.state,before.offset);
        List<String> rows=new ArrayList<>();int consumed=0,read=0;
        while(rows.size()<limit&&before.row+rows.size()<stopRow){
            if(clock.now()>=deadlineNanos||PAGE_BYTES-consumed<LINE_BYTES+1)break;
            int at=consumed;
            for(;;){
                if(at==read){
                    if(read==buffer.length)throw new EOFException("SEED_ASSET_TRUNCATED");
                    int n=input.read(buffer,read,Math.min(8192,buffer.length-read));
                    if(n<0)throw new EOFException("SEED_ASSET_TRUNCATED");
                    if(n==0)throw new IOException("SEED_READ_NO_PROGRESS");
                    read+=n;
                }
                if(buffer[at]=='\n')break;
                need(buffer[at]!='\r',"SEED_NONCANONICAL_NEWLINE");
                need(at-consumed<LINE_BYTES,"SEED_LINE_BOUND");at++;
            }
            need(at!=consumed,"SEED_EMPTY_LINE");
            String line=new String(buffer,consumed,at-consumed,StandardCharsets.UTF_8);
            byte[] bytes=line.getBytes(StandardCharsets.UTF_8);
            need(bytes.length==at-consumed,"SEED_UTF8");
            for(int i=0;i<bytes.length;i++)need(bytes[i]==buffer[consumed+i],"SEED_UTF8");
            rows.add(line);
            // Hash only accepted bytes. A deadline may fall between any two lines.
            sha.update(buffer,consumed,at-consumed+1);
            consumed=at+1;
        }
        if(rows.isEmpty())return null;
        Cursor after=new Cursor(before.row+rows.size(),before.offset+consumed,before.generation+1,sha.digestHex(),sha.checkpoint());
        if(after.row==ROWS)need(after.fullyVerified(),"SEED_FULL_ASSET_IDENTITY");
        else need(after.offset<BYTES,"SEED_PREMATURE_EOF");
        return new Page(before,after,rows,read,false);
    }
    /** Only completed, strictly compiled rows may advance the materialization cursor. */
    public static Page completedPrefix(Page raw,int count) {
        need(raw!=null&&count>0&&count<=raw.rawRows.size(),"SEED_COMPLETED_PREFIX");
        ResumableSha256CP12 digest=ResumableSha256CP12.restore(raw.before.state,raw.before.offset);
        long offset=raw.before.offset;List<String> rows=new ArrayList<>();
        for(int i=0;i<count;i++){String line=raw.rawRows.get(i);byte[] bytes=(line+"\n").getBytes(StandardCharsets.UTF_8);digest.update(bytes,0,bytes.length);offset+=bytes.length;rows.add(line);}
        Cursor after=new Cursor(raw.before.row+count,offset,raw.before.generation+1,digest.digestHex(),digest.checkpoint());
        if(after.row==ROWS)need(after.fullyVerified(),"SEED_FULL_ASSET_IDENTITY");
        return new Page(raw.before,after,rows,raw.bytesRead,raw.authenticated);
    }
    private static void need(boolean ok,String code){if(!ok)throw new IllegalStateException(code);}
}
