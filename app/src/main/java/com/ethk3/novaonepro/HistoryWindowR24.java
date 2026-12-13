package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;

/** One bounded keyset page. A continuation is valid only inside its original draw prefix. */
final class HistoryWindowR24 {
    private HistoryWindowR24() {}
    private static final int SIZE=AppConfig.V50.UI_PAGE_SIZE;
    private static final String SQL="SELECT d.issue,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,d.open_time,d.source_line,"
            + "COALESCE(o.position,0),COALESCE(o.n1,0),COALESCE(o.n2,0),COALESCE(o.n3,0),"
            + "COALESCE(o.selected_hit_p,-1),COALESCE(o.lane,''),COALESCE(o.decision_action,''),"
            + "COALESCE(o.settled,0),COALESCE(o.hit_label,-1),COALESCE(o.reject_code,''),COALESCE(o.contract_hash,''),"
            + "COALESCE(t.task_class,''),COALESCE(t.status,''),COALESCE(t.terminal_code,''),COALESCE(t.attempts,0),COALESCE(t.last_error,''),"
            + "COALESCE(l.strict_oos,0),COALESCE(l.error_code,'')"
            + " FROM "+DbHelper.TABLE_DRAWS+" d LEFT JOIN "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" o ON o.target_issue=d.issue"
            + " LEFT JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=d.issue"
            + " LEFT JOIN "+DbHelper.TABLE_R35_OOS_LABEL+" l ON l.target_issue=d.issue"
            + " WHERE d.dirty=0 AND d.issue<=?";
    static final class Result {
        final List<HistoryListAdapter.Row> rows=new ArrayList<>();
        String top,version,next="";
        boolean changed,newer;
        private Result stale(){rows.clear();next="";changed=true;return this;}
    }

    static Result read(SQLiteDatabase db,String top,String before,String version,CancellationSignal cancel) {
        cancel.throwIfCanceled();
        Result result=new Result();
        String latest=head(db,cancel);
        result.top=top==null?latest:top;
        result.version=stamp(db,result.top,cancel);
        if(version!=null&&!version.equals(result.version))return result.stale();
        boolean first=before==null||before.isEmpty();
        String[] args=first?new String[]{result.top}:new String[]{result.top,before};
        String query=SQL+(first?"":" AND d.issue<?")+" ORDER BY d.issue DESC LIMIT "+(SIZE+1);
        String prior=first?null:before;
        try(Cursor c=db.rawQuery(query,args,cancel)){
            while(c.moveToNext()){
                cancel.throwIfCanceled();
                String key=c.getString(0);
                if(key==null||key.isEmpty()||prior!=null&&key.compareTo(prior)>=0)
                    throw new IllegalStateException("R24_AMBIGUOUS_DRAW_KEY");
                if(result.rows.size()==SIZE){result.next=prior;break;}
                result.rows.add(HistoryActivity.toRow(c));
                prior=key;
            }
        }
        result.newer=head(db,cancel).compareTo(result.top)>0;
        if(!result.version.equals(stamp(db,result.top,cancel))||
                result.rows.isEmpty()&&(!first||!result.top.isEmpty()))return result.stale();
        return result;
    }

    static String head(SQLiteDatabase db,CancellationSignal cancel) {
        try(Cursor c=db.rawQuery("SELECT issue FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1",null,cancel)){
            return c.moveToFirst()?c.getString(0):"";
        }
    }

    private static String stamp(SQLiteDatabase db,String top,CancellationSignal cancel) {
        cancel.throwIfCanceled();
        if(SchemaR27.liveSourceTriggersValid(db)){
            // Each append above the ceiling advances BOTH terms. A replacement, delete,
            // prefix edit, or import increments only the revision or changes the difference.
            String sql="SELECT generation-(SELECT count(*) FROM draws WHERE issue>?)"+
                    " FROM r30_live_source_revision WHERE singleton=1";
            try(Cursor c=db.rawQuery(sql,new String[]{top},cancel)){
                if(c.moveToFirst()&&!c.isNull(0))return "r"+c.getLong(0);
            }
        }
        // Pre-research installations remain readable. Never create or upgrade on a UI read.
        MessageDigest digest;
        try{digest=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
        String sql="SELECT issue,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,open_time,source_line"+
                " FROM draws WHERE dirty=0 AND issue<=? ORDER BY issue DESC";
        try(Cursor c=db.rawQuery(sql,new String[]{top},cancel)){
            while(c.moveToNext()){
                cancel.throwIfCanceled();
                for(int i=0;i<13;i++){
                    String value=c.getString(i);
                    byte[] bytes=value==null?null:value.getBytes(StandardCharsets.UTF_8);
                    int n=bytes==null?-1:bytes.length;
                    for(int shift=24;shift>=0;shift-=8)digest.update((byte)(n>>>shift));
                    if(bytes!=null)digest.update(bytes);
                }
            }
        }
        return "h"+new java.math.BigInteger(1,digest.digest()).toString(16);
    }
}
