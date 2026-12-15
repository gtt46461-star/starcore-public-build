package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;

/** Fixed, pre-existing action order. Missing predictions, deleted originals,
 * unsettled labels and representation errors are never replaced by a later win. */
final class Su1CalibrationWindowR24 {
    static final int N=241;
    static final String TURN="r24.su1.calibration.turn";
    private static final String DRAWS=DrawDependencyInputCP12.TABLE;
    private static final String SQL=select();
    // A successful screen does not finish its 120/1/120 calibration. Keep
    // just the necessary days while a pending screen or calibration owns them.
    static final String PIN="EXISTS(SELECT 1 FROM su1_sealed_plan p "+
            "JOIN su1_strategy_version v ON v.strategy_id=p.strategy_id "+
            "LEFT JOIN su1_sealed_result s ON s.plan_campaign=p.campaign_id "+
            "WHERE p.strategy_id=a.strategy_id AND NOT EXISTS("+
            "SELECT 1 FROM su1_sealed_cancelled z WHERE z.campaign_id=p.campaign_id) AND ("+
            "(s.plan_campaign IS NULL AND EXISTS(SELECT 1 FROM su1_live_shadow l "+
            "WHERE l.strategy_id=a.strategy_id AND l.day_key=a.day_key "+
            "AND l.sequence_ordinal BETWEEN p.first_sequence AND p.last_sequence)) OR ("+
            "v.calibration_state='MISSING' AND (s.plan_campaign IS NULL OR s.eligibility='PASS_SCREEN') "+
            "AND NOT EXISTS(SELECT 1 FROM su1_calibration_attempt c WHERE c.source_strategy=v.strategy_id) "+
            "AND EXISTS(SELECT 1 FROM su1_live_shadow l WHERE l.strategy_id=a.strategy_id AND l.day_key=a.day_key "+
            "AND l.sequence_ordinal IN (SELECT h.sequence_ordinal FROM su1_live_attempt h "+
            "WHERE h.strategy_id=a.strategy_id AND h.outcome='FROZEN' ORDER BY h.sequence_ordinal LIMIT 241)))))";
    static boolean pinned(SQLiteDatabase db,String id,int day){
        return StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_live_day_archive a "+
                "WHERE a.strategy_id=? AND a.day_key=? AND "+PIN,id,Integer.toString(day));
    }
    private static String select(){
        var sql=new StringBuilder("SELECT l.sequence_ordinal,l.position,l.number_mask,l.captured_at,l.target_open_time,"+
                "l.hit,l.settled_at,a.detail,a.created_at,a.outcome,t.target_issue,t.target_open_time,"+
                "t.legacy_settlement_hash,t.completed_at,r.settlement_hash,r.completed_at,r.draw_hash,r.status,"+
                "COALESCE(d.open_time,x.open_time),COALESCE(d.first_seen_at,x.first_seen_at),"+
                "COALESCE(d.dirty,x.dirty),COALESCE(d.draw_hash_v2,x.draw_hash_v2)");
        for(int i=1;i<=10;i++)sql.append(",COALESCE(d.n").append(i).append(",x.n").append(i).append(')');
        return sql.append(" FROM su1_live_attempt a "+
                "LEFT JOIN su1_live_shadow l ON l.strategy_id=a.strategy_id AND l.sequence_ordinal=a.sequence_ordinal "+
                "LEFT JOIN su1_live_target t ON t.sequence_ordinal=a.sequence_ordinal "+
                "LEFT JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" r ON r.target_issue=t.target_issue "+
                "LEFT JOIN draws d ON d.issue=t.target_issue "+
                "LEFT JOIN "+DRAWS+" x ON x.issue=t.target_issue AND d.issue IS NULL "+
                "WHERE a.strategy_id=? AND a.outcome='FROZEN' ORDER BY a.sequence_ordinal LIMIT 241").toString();
    }

    final long first,last,fence;
    final String source;
    final CalibrationSU1 cal;
    private final String original;
    private final int throughDay;
    private Su1CalibrationWindowR24(long first,long last,long fence,String hash,double[] raw,int[] label,
                                     String original,int day){
        this.original=original;throughDay=day;
        this.first=first;this.last=last;this.fence=fence;source=hash;
        cal=CalibrationSU1.fit(raw,label,120,121,source);
    }
    private static void need(boolean b,String reason){if(!b)throw new IllegalArgumentException("SU1_CAL_"+reason);}
    private static long integer(Cursor c,int index){
        need(c.getType(index)==Cursor.FIELD_TYPE_INTEGER,"LEDGER_TYPE");
        return c.getLong(index);
    }
    static long sourceHead(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT COALESCE(MAX(event_seq),0) FROM r31_source_event",null)){
            if(!c.moveToFirst())throw new IllegalStateException("SU1_SOURCE_JOURNAL");
            return c.getLong(0);
        }
    }
    private static void fields(StringBuilder out,Cursor c){
        for(int i=0;i<32;i++){
            int type=c.getType(i);
            String text=c.getString(i);
            out.append((char)('0'+type)).append(text==null?-1:text.length()).append(':').append(text);
        }
    }
    private static boolean compacted(SQLiteDatabase db,String id,int day){
        return StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_live_day_archive "+
                "WHERE strategy_id=? AND compacted_at IS NOT NULL AND day_key<=?",id,Integer.toString(day));
    }
    // Recheck the bounded source rows under the original writer. Never refit here.
    boolean unchanged(SQLiteDatabase db,String id){
        if(!db.inTransaction()||sourceHead(db)!=fence||compacted(db,id,throughDay))return false;
        StringBuilder out=new StringBuilder(original.length());
        try(Cursor c=db.rawQuery(SQL,new String[]{id})){
            while(c.moveToNext())fields(out,c);
        }
        return original.contentEquals(out);
    }
    static Su1CalibrationWindowR24 read(SQLiteDatabase db,String id,long now){
        need(!db.inTransaction(),"WRITER");
        long head=sourceHead(db),first=0,last=0,previous=0;
        StringBuilder transcript=new StringBuilder("SU1_LIVE_ORIGINAL_120_1_120_R24|").append(id);
        int throughDay=0;
        StringBuilder original=new StringBuilder();
        double[] scores=new double[N];int[] labels=new int[N];int n=0;
        try(Cursor c=db.rawQuery(SQL,new String[]{id})){
            while(c.moveToNext()){
                long seq=integer(c,0),stamp=integer(c,3),open=integer(c,4);
                int p=Math.toIntExact(integer(c,1)),mask=Math.toIntExact(integer(c,2));
                need(seq>last&&stamp>0&&stamp<open&&open==integer(c,11)&&stamp==integer(c,8),"CAPTURE");
                if(c.isNull(5)||c.isNull(6))return null;
                int y=Math.toIntExact(integer(c,5));
                scores[n]=Su1LiveScoreR24.read(c.getString(7),p,mask);
                Models.Draw draw=new Models.Draw();draw.issue=c.getString(10);
                long paid=integer(c,6),seen=integer(c,19);
                draw.openTime=integer(c,18);
                need(draw.openTime==open&&seen>stamp&&paid>=open&&paid>=seen&&paid<=now&&integer(c,20)==0,"LABEL_TIME");
                need(TargetIssueResolver.isValid(draw.issue)&&TargetIssueResolver.sequenceOrdinalSU1(draw.issue)==seq,"ISSUE");
                need("COMPLETED".equals(c.getString(17))&&paid==integer(c,13)&&paid==integer(c,15)&&
                        c.getString(12)!=null&&c.getString(12).matches("[0-9a-f]{64}")&&
                        c.getString(12).equals(c.getString(14)),"TERMINAL");
                int used=0;
                for(int i=0;i<10;i++){
                    int d=Math.toIntExact(integer(c,22+i));
                    need(d>0&&d<=10&&(used&1<<d)==0,"PERMUTATION");
                    used|=1<<d;draw.numbers[i]=d;
                }
                String source=DrawHashR36.sha256V2(draw);
                need(source.equals(c.getString(16))&&source.equals(c.getString(21)),"LABEL_SOURCE");
                need(((mask>>(draw.numbers[p-1]-1))&1)==y,"LABEL_ACTION");
                if(n==0)first=seq;
                if(n<120)previous=Math.max(previous,paid);
                if(n>120)need(previous<stamp,"SPLIT_LEAK");
                last=seq;throughDay=Integer.parseInt(draw.issue.substring(0,8));
                fields(original,c);
                transcript.append('|').append(seq).append(':').append(p).append(':').append(mask)
                        .append(':').append(c.getString(7)).append(':').append(y).append(':').append(stamp)
                        .append(':').append(open).append(':').append(seen).append(':').append(paid)
                        .append(':').append(source).append(':').append(c.getString(14));
                labels[n++]=y;
            }
        }
        if(n!=N)return null;
        need(!compacted(db,id,throughDay),"COMPACTED_PREFIX");
        return new Su1CalibrationWindowR24(first,last,head,HashingSU1.text(transcript.toString()),
                scores,labels,original.toString(),throughDay);
    }
}
