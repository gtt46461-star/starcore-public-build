package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.nio.*;
import java.nio.charset.*;

/** A key lookup never puts a pair of long documents into a CursorWindow.
 * Both originals must still name the same observation on every page. */
final class ResearchBytesR24 {
    private static final int PAGE=65536,MAX=4194304;
    private static final String PAGE_SQL=
        "SELECT substr(CAST(m.payload_json AS BLOB),?,?),substr(CAST(r.summary_json AS BLOB),?,?) "+
        "FROM r30r1_research_measure m JOIN r30r1_analysis_run r ON r.run_id=m.run_id "+
        "WHERE m.rowid=? AND m.run_id=? AND m.measure_key=? AND r.contract_hash=? AND r.status='COMMITTED' "+
        "AND length(CAST(m.payload_json AS BLOB))=CAST(? AS INTEGER) AND length(CAST(r.summary_json AS BLOB))=CAST(? AS INTEGER)";
    // Do not hold a database read transaction or a reusable body cache.
    // Re-open precisely the committed run, not a substitute if withdrawn.
    private static final String LENGTHS=
        "SELECT length(CAST(m.payload_json AS BLOB)),length(CAST(r.summary_json AS BLOB)) "+
        "FROM r30r1_research_measure m CROSS JOIN r30r1_analysis_run r ON r.run_id=m.run_id "+
        "WHERE m.rowid=? AND m.run_id=? AND m.measure_key=? AND r.contract_hash=? AND r.recorded_at=? "+
        "AND r.status='COMMITTED' AND ("+ResearchInputPinR30R1.validRunSql("r")+")";
    static String original(SQLiteDatabase db,Cursor row){
        long id=row.getLong(13);
        String run=row.getString(2),view=row.getString(0),digest=row.getString(4);
        long measured,reported;
        try(Cursor c=db.rawQuery(LENGTHS,new String[]{Long.toString(id),run,view,digest,Long.toString(row.getLong(5))})){
            if(!c.moveToFirst())throw new IllegalArgumentException("ORIGINAL_MEASURE_PAGE_CHANGED");
            measured=c.getLong(0);reported=c.getLong(1);
        }
        return read(db,id,run,view,digest,measured,reported,null);
    }
    static String read(SQLiteDatabase db,long id,String run,String view,String digest,long measured,long reported,CancellationSignal cancel){
        if(measured<1||measured>MAX||reported<1||reported>MAX)throw new IllegalArgumentException("ORIGINAL_MEASURE_OVERSIZE_OR_NULL");
        if(measured!=reported)throw new IllegalArgumentException("ORIGINAL_MEASURE_LENGTH");
        if(cancel!=null&&cancel.isCanceled())throw new java.util.concurrent.CancellationException("RESEARCH_PAGE_CANCELLED");
        byte[] bytes=new byte[(int)measured];
        for(int at=0;at<bytes.length;at+=PAGE){
            if(cancel!=null&&cancel.isCanceled())throw new java.util.concurrent.CancellationException("RESEARCH_PAGE_CANCELLED");
            if(!db.inTransaction())CooperativeContinuationR26.poll();
            int size=Math.min(PAGE,bytes.length-at);
            String start=Integer.toString(at+1),n=Integer.toString(size);
            String[] params={start,n,start,n,Long.toString(id),run,view,digest,Long.toString(measured),Long.toString(reported)};
            try(Cursor page=db.rawQuery(PAGE_SQL,params,cancel)){
                if(!page.moveToFirst())throw new IllegalArgumentException("ORIGINAL_MEASURE_PAGE_CHANGED");
                byte[] part=page.getBlob(0);
                if(part==null||part.length!=size||!java.util.Arrays.equals(part,page.getBlob(1)))
                    throw new IllegalArgumentException("ORIGINAL_MEASURE_PAGE_MISMATCH");
                System.arraycopy(part,0,bytes,at,size);
            }
        }
        try{return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();}
        catch(CharacterCodingException bad){throw new IllegalArgumentException("ORIGINAL_MEASURE_UTF8",bad);}
    }
}
