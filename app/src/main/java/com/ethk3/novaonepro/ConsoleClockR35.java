package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;

import java.util.Locale;

/** Reads one target on the existing UI reader, never on the service or drawing thread.
 * The display is a consumer only. No clock here can release a prediction. */
final class ConsoleClockR35 {
    static final String WAIT="NO_SEAL",PENDING="PENDING",UNREADABLE="UNREADABLE";
    final String target,state,canonical,detail,attempt;
    final long planned,confirmed,compute;
    private static final String SQL=
        "SELECT b.base,b.planned,b.actual,b.received,b.validated,b.read_at,b.frozen_at,b.frozen_mono,"
        +"b.cutoff,b.deadline,b.request_at,b.depth,b.request_hash,b.generation,b.boot,"
        +"i.canonical,i.body_at,i.body_mono,i.stop_mono,i.boot,"
        +"a.canonical,a.status,a.end_wall,a.end_mono,a.returned,a.returned_mono,a.read_at,a.read_mono,a.boot,"
        +"e.payload_text,e.payload_hash, r.generation=b.generation AND r.request_hash=b.request_hash "
        +"AND r.base_issue=b.base AND r.status='CANONICAL_COMMITTED' AND r.canonical_hash=i.canonical "
        +"AND r.history_hash=b.history_hash AND o.game_code=? AND o.base_issue=b.base AND o.pre_draw_frozen=1 "
        +"AND o.record_hash=i.canonical AND o.history_hash=b.history_hash AND o.request_at=b.request_at "
        +"AND o.decision_action=i.decision AND o.authorization_hash=i.authorization AND o.bundle_hash=i.bundle "
        +"AND o.snapshot_hash=i.snapshot AND x.status='COMMITTED' AND x.transaction_hash=i.tx_hash "
        +"AND x.operation='R36_CANONICAL' AND x.game_code=o.game_code AND x.target_issue=i.target "
        +"FROM main."+AnalysisSealR35.TABLE+" b "
        +"LEFT JOIN main."+CanonicalAckR35.INTENT+" i ON i.target=b.target "
        +"LEFT JOIN main."+CanonicalAckR35.ACK+" a ON a.target=b.target "
        +"LEFT JOIN main."+DbHelper.TABLE_R36_ANALYSIS_REQUEST+" r ON r.target_issue=b.target "
        +"LEFT JOIN main."+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" o ON o.target_issue=b.target "
        +"LEFT JOIN main."+DbHelper.TABLE_B03_TRANSACTION_AUDIT+" x ON x.idempotency_key=i.tx_key "
        +"LEFT JOIN main."+RuntimeEventLedgerR926.TABLE_EVENT+" e ON e.game_code=? AND e.target_issue=b.target "
        +"AND e.event_type='CANONICAL' AND e.stage='CANONICAL_COMMITTED' AND e.source='V51Repository' "
        +"AND e.attempt_id=substr(b.request_hash,1,24)||'-'||b.generation AND e.epoch_id=CAST(b.generation AS TEXT) "
        +"WHERE b.target=? LIMIT 2";

    private ConsoleClockR35(String target,String state,String canonical,String attempt,long planned,
                            long compute,long confirmed,String detail){
        this.target=target;this.state=state;this.canonical=canonical;this.planned=planned;
        this.compute=compute;this.confirmed=confirmed;this.detail=detail;this.attempt=attempt;
    }
    private static String time(long ms){
        if(ms<=0)return "未记录";
        long t=ms%86400000L;
        return String.format(Locale.ROOT,"%02d:%02d:%02d.%03d",t/3600000,t/60000%60,t/1000%60,t%1000);
    }
    private static String schedule(long plan){
        return "UTC  上期计划 "+time(plan)+"  本期 "+time(plan+60000L);
    }
    static ConsoleClockR35 missing(String target,String reason){
        if(!TargetIssueResolver.isValid(target))return null;
        long plan=StageClock.due(target)-60000L;
        return new ConsoleClockR35(target,reason,"","",plan,0,0,schedule(plan)
                +"\n输入须早于 "+time(plan+4000)+"  确认最迟 "+time(plan+5000)
                +"\n"+(WAIT.equals(reason)?"未查到本期正式冻结原件":"无法确认本期原件，不使用其他期的时间"));
    }
    static ConsoleClockR35 read(SQLiteDatabase db,String target){
        if(!TargetIssueResolver.isValid(target))return null;
        String game=ReleaseManifestR926.GAME_CODE;
        try(Cursor c=db.rawQuery(SQL,new String[]{game,game,target})){
            if(!c.moveToFirst())return missing(target,WAIT);
            ConsoleClockR35 one=decode(c,target);
            return c.moveToNext()?missing(target,CanonicalAckR35.INVALID):one;
        }catch(RuntimeException error){
            Error fatal=com.ethk3.novaonepro.strategyv2.FailureDispositionR31.processFatalCause(error);
            if(fatal!=null)throw fatal;
            return missing(target,UNREADABLE);
        }
    }

    private static long integer(Cursor c,int col){
        if(c.getType(col)!=Cursor.FIELD_TYPE_INTEGER)throw new IllegalArgumentException("R35_CLOCK_TYPE");
        return c.getLong(col);
    }
    private static long resultTime(Cursor c,String target,String canonical,long frozen,long mono){
        String proof=c.getString(29);
        if(proof==null||!proof.startsWith("canonical_hash="+canonical+"|")
                ||!V51ChecksumEngine.sha256(proof).equals(c.getString(30)))return 0;
        String prefix="|stage_trace=target="+target+"|";
        String field="|r35_compute_return=";
        int start=proof.indexOf(field);
        if(proof.indexOf(prefix)<0||start<=proof.indexOf(prefix)||start!=proof.lastIndexOf(field))return 0;
        int end=proof.indexOf('|',start+field.length());
        if(end<0||proof.indexOf("|R36_COMPUTE=",end)<0)return 0;
        String[] pair=proof.substring(start+field.length(),end).split(",",-1);
        if(pair.length!=2)return 0;
        try{
            long wall=Long.parseLong(pair[0]),tick=Long.parseLong(pair[1]);
            if(wall<frozen||wall>integer(c,16)||tick<mono||tick>integer(c,17)
                    ||!LiveWindowR35.stable((wall-frozen)-(tick-mono)))return 0;
            return wall;
        }catch(NumberFormatException malformed){return 0;}
    }

    private static ConsoleClockR35 decode(Cursor c,String target){
        long plan=integer(c,1),actual=integer(c,2),seen=integer(c,3),validated=integer(c,4),read=integer(c,5);
        long frozen=integer(c,6),mono=integer(c,7),cut=integer(c,8),due=integer(c,9),request=integer(c,10);
        long depth=integer(c,11),generation=integer(c,13);
        String base=c.getString(0),hash=c.getString(12),boot=c.getString(14);
        if(!TargetIssueResolver.previous(target).equals(base)||plan!=StageClock.due(target)-60000L
                ||LiveWindowR35.deadline(base,actual,target)!=due||due<=0||cut!=due-1000
                ||seen<Math.max(plan,actual)||validated<seen||read<validated||read>=frozen
                ||request<seen||request>frozen||frozen>cut||mono<=0||depth<24||depth>240||generation<=0
                ||hash==null||!hash.matches("[0-9a-f]{64}")||boot==null||boot.isEmpty())
            return missing(target,CanonicalAckR35.INVALID);
        String attempt=hash.substring(0,24)+"-"+generation;
        String detail=schedule(plan)+"\n上期实开 "+time(actual)+"  来源首见 "+time(seen)
                +"\n本机校验 "+time(validated)+"  落库读回 "+time(read)
                +"\n冻结 "+time(frozen)+"  连续 "+depth+" 期"
                +"\n输入截止 "+time(cut)+"  确认截止 "+time(due);
        if(c.isNull(15)&&c.isNull(20))
            return new ConsoleClockR35(target,PENDING,"",attempt,plan,0,0,detail+"\n尚未读到正式提交");
        String canonical=c.getString(15);
        if(canonical==null||!canonical.matches("[0-9a-f]{64}")||!boot.equals(c.getString(19))||c.getInt(31)!=1)
            return missing(target,CanonicalAckR35.INVALID);
        long compute=resultTime(c,target,canonical,frozen,mono);
        detail+="\n推理返回 "+time(compute);
        if(c.isNull(20))return new ConsoleClockR35(target,CanonicalAckR35.UNKNOWN,canonical,attempt,
                plan,compute,0,detail+"  确认待核");
        if(!canonical.equals(c.getString(20)))return missing(target,CanonicalAckR35.INVALID);
        long end=integer(c,22),returned=integer(c,24),at=integer(c,26),tick=integer(c,27);
        long drift=(at-frozen)-(tick-mono);
        String status=c.getString(21);
        boolean sameBoot=boot.equals(c.getString(28));
        if(CanonicalAckR35.DURABLE.equals(status)||CanonicalAckR35.LATE.equals(status)){
            String observed=new CanonicalAckR35.Observed(end,integer(c,23),returned,integer(c,25),at,tick,drift,
                    c.getString(28)).classify(request,integer(c,16),integer(c,17),due,integer(c,18),boot);
            if(!status.equals(observed)||frozen>integer(c,16)||mono>integer(c,17))
                return missing(target,CanonicalAckR35.INVALID);
        }
        detail+="  提交返回 "+time(end)+"\n写入方返回 "+time(returned)+"  持久读回 "+time(at)
                +"\nACK "+status+"  双钟差 "+(sameBoot?drift+" ms":"跨启动，不比较");
        return new ConsoleClockR35(target,status,canonical,attempt,plan,compute,at,detail);
    }

    boolean sameReceipt(ConsoleClockR35 other){
        return other!=null&&target.equals(other.target)&&state.equals(other.state)
                &&canonical.equals(other.canonical)&&attempt.equals(other.attempt)&&confirmed==other.confirmed;
    }
    String label(){
        switch(state){
            case WAIT:return "无正式冻结原件";
            case PENDING:return "已冻结，待提交";
            case CanonicalAckR35.UNKNOWN:return "待确认";
            case CanonicalAckR35.LOST:return "未观测到提交返回";
            case CanonicalAckR35.INVALID:return "原件不一致";
            case CanonicalAckR35.SKEW:return "时钟不可核";
            case CanonicalAckR35.LATE:return "迟到 "+(confirmed-planned)+" ms";
            case CanonicalAckR35.DURABLE:return "已确认 +"+(confirmed-planned)+" ms";
            default:return "读取不可用";
        }
    }
    String text(boolean expanded,long drawnAt){
        String line="早线 "+target+"  "+label()+(expanded?"  收起 ▲":"  详情 ▼");
        return expanded?line+"\n"+detail+"\n本页首次绘制 "+time(drawnAt):line;
    }
}
