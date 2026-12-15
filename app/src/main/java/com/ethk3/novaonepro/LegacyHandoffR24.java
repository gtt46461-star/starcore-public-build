package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.system.Os;
import android.system.StructStat;
import java.util.*;
import static com.ethk3.novaonepro.ResearchLearningContinuityR912.*;

/** A menu command, not a scheduler or a grant of trading authority.
 * Inspect the original shadow, mirror, outbox and owner receipts on a separate
 * connection. Only the final current-epoch comparison enters the short writer.
 * Never suspend a leased owner. Shared work remains on lanes 0, 2, 3 and 13. */
public final class LegacyHandoffR24 {
    private LegacyHandoffR24(){}
    static final int MIN=1440;
    static final String JOURNAL="r24_legacy_handoff";
    private static final String Q=ResearchTaskQueueR967.TABLE;
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+JOURNAL+"(generation INTEGER PRIMARY KEY AUTOINCREMENT,"
            +"before_token TEXT NOT NULL UNIQUE,after_token TEXT NOT NULL UNIQUE,old_enabled INTEGER NOT NULL,"
            +"new_enabled INTEGER NOT NULL,first_issue TEXT,last_issue TEXT,matched INTEGER NOT NULL,"
            +"witness_hash TEXT,changed_at INTEGER NOT NULL,CHECK(old_enabled<>new_enabled),"
            +"CHECK(new_enabled=1 OR (matched>=1440 AND length(witness_hash)=64)))");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_handoff_immutable BEFORE UPDATE ON "+JOURNAL+
                " BEGIN SELECT RAISE(ABORT,'R24_HANDOFF_IMMUTABLE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_handoff_keep BEFORE DELETE ON "+JOURNAL+
                " BEGIN SELECT RAISE(ABORT,'R24_HANDOFF_KEEP'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_handoff_unique BEFORE INSERT ON "+JOURNAL+
                " WHEN EXISTS(SELECT 1 FROM "+JOURNAL+" WHERE generation=NEW.generation OR before_token=NEW.before_token"
                +" OR after_token=NEW.after_token) BEGIN SELECT RAISE(ABORT,'R24_HANDOFF_EXISTS'); END");
    }
    static final String PERIOD_COLUMNS="d.issue,d.open_time,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,"
            +"t.status,t.draw_hash,t.settlement_hash,c.draw_hash,c.settlement_hash,c.previous_task_status,c.predraw_record_hash,"
            +"c.oos_record_hash,c.eligibility,c.core_status,c.actual_number,c.hit_label,c.completed_at,c.record_hash ";
    private static final String DRAWS="SELECT "+PERIOD_COLUMNS
            +"FROM "+DbHelper.TABLE_DRAWS+" d LEFT JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=d.issue "
            +"LEFT JOIN "+DbHelper.TABLE_R906_ISSUE_CLOSURE+" c ON c.target_issue=d.issue "
            +"WHERE d.dirty=0 ORDER BY d.issue DESC LIMIT 1440";
    static final class Period {
        final Models.Draw d=new Models.Draw();
        final String hash,outcome;
        int owners,shadows,feedback;
        Period(Cursor c){
            d.issue=c.getString(0);d.openTime=c.getLong(1);for(int i=0;i<10;i++)d.numbers[i]=c.getInt(i+2);
            if(!TargetIssueResolver.isValid(d.issue)||!d.isValid()||d.openTime<=0||c.isNull(25))throw new Hold("缺少可核对的结算镜像");
            IssueClosureContractR906.Receipt r=new IssueClosureContractR906.Receipt(d.issue,c.getString(15),c.getString(18),
                    c.getString(19),c.getString(16),IssueClosureContractR906.Eligibility.valueOf(c.getString(20)),
                    IssueClosureContractR906.CoreStatus.valueOf(c.getString(21)),c.getInt(22),c.getInt(23),c.getLong(24));
            boolean eligible=r.countsAsSettledPrediction();
            String status=eligible?"COMPLETED":SettlementTaskStoreR36.NO_PREDRAW_CANONICAL_TERMINAL;
            if(!status.equals(c.getString(12))||!status.equals(c.getString(17))||!r.recordHash.equals(c.getString(25))
                    ||!r.drawHash.equals(DrawHashR36.sha256V2(d))||!r.drawHash.equals(c.getString(13))
                    ||!r.settlementHash.equals(c.getString(14))||!Batch2ContractCoreR926.isSha256(r.settlementHash)
                    ||(!eligible&&r.eligibility!=IssueClosureContractR906.Eligibility.EXCLUDED_NO_PREDRAW))
                throw new Hold("结算与权威开奖不一致");
            hash=r.recordHash;outcome=r.settlementHash;
            expected=eligible?r.oosHash:null;
        }
        final String expected;
        void acceptShadow(Cursor c){
            long frozen=c.getLong(6);
            if(c.getLong(1)!=TargetIssueResolver.sequenceOrdinalSU1(d.issue)||c.getInt(2)<1||c.getInt(2)>10
                    ||!DecisionGateEngine.b12K3(c.getInt(3),c.getInt(4),c.getInt(5))||frozen<=0||frozen>=d.openTime
                    ||frozen>=c.getLong(7)||c.getLong(8)<d.openTime)throw new Hold("并行观察的首冻或时间证据不完整");
            int actual=d.numbers[c.getInt(2)-1];
            int hit=actual==c.getInt(3)||actual==c.getInt(4)||actual==c.getInt(5)?1:0;
            if(c.isNull(9)||c.getInt(9)!=hit)throw new Hold("并行观察命中标签存在差异");
            shadows++;
        }
        void acceptFeedback(Cursor c){
            String type=c.getString(1),subject=c.getString(2),payload=c.getString(3);
            boolean compact="RESEARCH_COMPACT_LABEL".equals(type);
            if(expected==null||!("DONE".equals(c.getString(4)))||!(compact?expected:outcome).equals(payload)
                    ||!SettlementOutboxR906.eventId(type,d.issue,subject,payload).equals(c.getString(5)))
                throw new Hold("既有反馈尚未处理完或来源不一致");
            feedback|=compact?1:2;
        }
    }
    static final class Hold extends RuntimeException {Hold(String reason){super(reason);}}
    static void ready(int n,boolean match,boolean inFlight){
        if(n<MIN)throw new Hold("并行观察只核到 "+n+" / 1440 期");
        if(!match)throw new Hold("两路回执仍有缺失或差异");
        if(inFlight)throw new Hold("旧任务尚未交接完毕");
    }
    static final class Witness{
        final String first,last,hash;
        Witness(String from,String to,String digest){first=from;last=to;hash=digest;}
    }
    static Witness inspect(SQLiteDatabase db,long since){
        Map<String,Period> periods=new LinkedHashMap<>();
        String first=null,last=null;
        try(Cursor c=db.rawQuery(DRAWS,null)){
            while(c.moveToNext()){
                Period p=new Period(c);
                if(first!=null&&!TargetIssueResolver.exact(p.d.issue,first).valid)throw new Hold("观察期号有缺口");
                first=p.d.issue;if(last==null)last=first;
                if(periods.put(first,p)!=null)throw new Hold("同一期存在不同结算");
            }
        }
        ready(periods.size(),true,false);
        String[] range={first,last};
        Chain proof=new Chain();
        try(Cursor c=db.rawQuery("SELECT target_issue,candidate_id,generation,result_hash,task_id,input_hash,stream_seq"
                +" FROM "+Q+" WHERE kind='MAINTENANCE' AND status='COMPLETED' AND candidate_id IN ('lane:2','lane:3')"
                +" AND target_issue BETWEEN ? AND ? AND created_at>=? ORDER BY target_issue,candidate_id,task_id",
                new String[]{first,last,""+since})){
            while(c.moveToNext()){
                Period p=periods.get(c.getString(0));if(p==null)continue;
                String key=c.getString(1),task=c.getString(4),seq=c.getString(6);
                String input=V51ChecksumEngine.sha256("R967_MAINTENANCE_REVIEW_ONLY|"+key+'|'+p.d.issue+'|'+seq);
                if(c.getLong(2)<1||!Batch2ContractCoreR926.isSha256(c.getString(3))||!input.equals(c.getString(5))
                        ||!ResearchTaskQueueR967.naturalKey(ResearchTaskQueueR967.MAINTENANCE,key,p.d.issue,seq).equals(task))
                    throw new Hold("旧调度回执无法核实");
                p.owners|="lane:2".equals(key)?1:2;
                proof.add(task);proof.add(c.getString(3));
            }
        }
        long firstOrdinal=TargetIssueResolver.sequenceOrdinalSU1(first),lastOrdinal=TargetIssueResolver.sequenceOrdinalSU1(last);
        try(Cursor c=db.rawQuery("SELECT target_issue,target_ordinal,position,n1,n2,n3,frozen_at,deadline_at,settled_at,hit,policy_hash"
                +" FROM r27_live_frozen WHERE target_ordinal BETWEEN ? AND ? AND status='FROZEN'"
                +" ORDER BY target_ordinal,policy_hash",new String[]{""+firstOrdinal,""+lastOrdinal})){
            while(c.moveToNext()){
                Period p=periods.get(c.getString(0));
                if(p==null)throw new Hold("并行期号没有对应的开奖");
                p.acceptShadow(c);
                for(int i=0;i<=10;i++)proof.add(c.getString(i));
            }
        }
        try(Cursor c=db.rawQuery("SELECT target_issue,event_type,subject_id,payload_hash,status,event_id FROM "
                +DbHelper.TABLE_R906_SETTLEMENT_OUTBOX+" WHERE target_issue BETWEEN ? AND ? AND "
                +"((event_type='RESEARCH_COMPACT_LABEL' AND subject_id='PRODUCTION') OR "
                +"(event_type='DEFERRED_ACTION_EVIDENCE' AND subject_id='1200_ACTION_SPACE')) ORDER BY target_issue,event_id",range)){
            while(c.moveToNext()){
                Period p=periods.get(c.getString(0));if(p==null)throw new Hold("反馈缺失开奖");
                p.acceptFeedback(c);proof.add(c.getString(5));
            }
        }
        for(Period p:periods.values()){
            ready(MIN,p.owners==3&&p.shadows>0&&(p.expected==null||p.feedback==3),false);
            proof.add(p.hash);
        }
        return new Witness(first,last,proof.digest());
    }
    private static final class Chain {
        final java.security.MessageDigest state;
        Chain(){
            try{state=java.security.MessageDigest.getInstance("SHA-256");}
            catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
            add("R24_PARALLEL_CHECK");
        }
        void add(String raw){
            if(raw==null)throw new Hold("交接原件缺字段");
            byte[] data=raw.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            state.update(java.nio.ByteBuffer.allocate(4).putInt(data.length).array());state.update(data);
        }
        String digest(){
            StringBuilder hex=new StringBuilder();
            for(byte b:state.digest())hex.append(Character.forDigit((b&255)>>>4,16)).append(Character.forDigit(b&15,16));
            return hex.toString();
        }
    }
    static long version(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("PRAGMA data_version",null)){
            if(!c.moveToFirst()||c.getLong(0)<=0)throw new Hold("无法确认并行观察的数据库代次");
            return c.getLong(0);
        }
    }
    static long epoch(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT updated_at FROM "+DbHelper.TABLE_APP_STATE+" WHERE state_key=?",
                new String[]{R27_LEGACY_SWITCH})){return c.moveToFirst()?c.getLong(0):0;}
    }
    static boolean busy(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT candidate_id,status FROM "+Q+
                " WHERE kind='MAINTENANCE' AND status NOT IN ('COMPLETED','EXPIRED','FAILED_TERMINAL')",null)){
            while(c.moveToNext()){
                String s=c.getString(0);
                if(!s.startsWith("lane:")||!allowed(false,Integer.parseInt(s.substring(5)))
                        ||"RUNNING".equals(c.getString(1)))return true;
            }
        }
        return false;
    }
    static String commit(SQLiteDatabase db,SQLiteDatabase reader,long version,String token,Witness evidence){
        if(!db.inTransaction()||!switchToken(db).equals(token))throw new Hold("开关已经改变，请重新打开菜单");
        boolean disable=token.startsWith("1|");
        if(disable){
            if(evidence==null||reader==null||!reader.isReadOnly()||!reader.getPath().equals(db.getPath())
                    ||version(reader)!=version)throw new Hold("核对中原始数据有更新，请重试");
            ready(MIN,true,busy(db));
        }else if(!token.startsWith("0|"))throw new Hold("开关值无法核实");
        long previous=epoch(db);
        if(previous==Long.MAX_VALUE)throw new Hold("开关代次已用尽");
        long now=Math.max(System.currentTimeMillis(),previous+1);
        String state=disable?"0":"1";
        db.execSQL("INSERT OR REPLACE INTO "+DbHelper.TABLE_APP_STATE+"(state_key,state_value,updated_at) VALUES(?,?,?)",
                new Object[]{R27_LEGACY_SWITCH,state,now});
        String after=switchToken(db);
        if(!after.startsWith(state+"|"+now+"|"))throw new Hold("开关回读不一致");
        db.execSQL("INSERT INTO "+JOURNAL+"(before_token,after_token,old_enabled,new_enabled,first_issue,last_issue,matched,"
                +"witness_hash,changed_at) VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{token,after,disable?1:0,disable?0:1,
                disable?evidence.first:null,disable?evidence.last:null,disable?MIN:0,disable?evidence.hash:null,now});
        return after;
    }
    private static boolean same(StructStat a,StructStat b){return a.st_dev==b.st_dev&&a.st_ino==b.st_ino;}
    public static String request(DbStore store,String token){
        try{
            SQLiteDatabase main=store.readable();
            if(!switchToken(main).equals(token))throw new Hold("开关已经改变，请重新打开菜单");
            if(token.startsWith("0|")){
                String after=store.coordinatorR36().runAtomicWriteOrThrowF01("R24_TRAIN_LEGACY_HANDOFF",
                        db->commit(db,null,-1,token,null));
                return switchToken(store.readable()).equals(after)?"已重新开启旧研究，保留原进度。":"开关已再次变更，请刷新。";
            }
            if(!token.startsWith("1|"))throw new Hold("旧研究开关值异常");
            String name=main.getPath();
            StructStat before=Os.stat(name);
            // A fresh, single-connection, read-only pool is kept until CAS.
            // PRAGMA data_version is comparable only within this pool.
            try(SQLiteDatabase reader=SQLiteDatabase.openDatabase(name,null,SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS)){
                long v=version(reader);
                Witness evidence=inspect(reader,epoch(reader));
                if(!switchToken(reader).equals(token)||v!=version(reader))throw new Hold("核对期间数据已变更，请重新核对");
                String after=store.coordinatorR36().runAtomicWriteOrThrowF01("R24_TRAIN_LEGACY_HANDOFF",db->{
                    try{if(!same(before,Os.stat(db.getPath())))throw new Hold("核对期间数据库已更换");}
                    catch(android.system.ErrnoException e){throw new Hold("无法检查数据库身份");}
                    return commit(db,reader,v,token,evidence);
                });
                return switchToken(store.readable()).equals(after)?"已核对 1440 期并关闭旧研究，保留结算、反馈和训练。":"开关已再次变更，请刷新。";
            }
        }catch(Hold h){return h.getMessage()+"。未执行本次切换。";}
        catch(Exception e){return "交接证据不足或写入未确认，请重新打开菜单核对当前状态。";}
    }
}
