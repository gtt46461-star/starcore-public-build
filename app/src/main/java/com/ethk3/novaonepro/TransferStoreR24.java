package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import static com.ethk3.novaonepro.PermutationTransferR24.*;

/** Outbox on the downstream BRIDGE acknowledgement. This is never called by
 * the settlement writer. No mutable cursor relies on an implicit SQLite rowid. */
final class TransferStoreR24 {
    static final String IN="r24_transfer_queue",STEP="r24_transfer_step",TIP="r24_transfer_head",
            READ="r24_transfer_forecast",USE="r24_transfer_use";
    static final String IN_FIELDS="seq,target,terminal,result_seal,posted_at";
    static final String STEP_FIELDS="seq,target,revision,terminal,result_seal,route,position,inputs,label,learning_base,"+
            "next_model,updated_at,reason,seal";
    static final String TIP_FIELDS="id,revision,step,model,parameters,through_ordinal";
    static final String READ_FIELDS="seq,base_issue,used_for,used_at,deadline,inputs,model,probabilities,preference,seal";
    static final String USE_FIELDS="seq,model,baseline,mechanism,variant,program,outcome,at,forecast_seal";
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+IN+"(seq INTEGER PRIMARY KEY,target TEXT NOT NULL UNIQUE,"+
                "terminal TEXT NOT NULL,result_seal TEXT NOT NULL,posted_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+STEP+"(seq INTEGER PRIMARY KEY,target TEXT NOT NULL UNIQUE,"+
                "revision INTEGER NOT NULL,terminal TEXT NOT NULL,result_seal TEXT NOT NULL,route TEXT NOT NULL,"+
                "position INTEGER NOT NULL,inputs TEXT NOT NULL,label INTEGER NOT NULL,learning_base TEXT NOT NULL,"+
                "next_model TEXT NOT NULL,updated_at INTEGER NOT NULL,reason TEXT NOT NULL,seal TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TIP+"(id INTEGER PRIMARY KEY CHECK(id=1),revision INTEGER NOT NULL,"+
                "step INTEGER NOT NULL,model TEXT NOT NULL,parameters BLOB,through_ordinal INTEGER NOT NULL)");
        db.execSQL("INSERT OR IGNORE INTO "+TIP+" VALUES(1,0,0,'',NULL,0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+READ+"(seq INTEGER PRIMARY KEY,base_issue TEXT NOT NULL,"+
                "used_for TEXT NOT NULL,used_at INTEGER NOT NULL,deadline INTEGER NOT NULL,inputs TEXT NOT NULL,"+
                "model TEXT NOT NULL,probabilities BLOB NOT NULL CHECK(length(probabilities)=80),"+
                "preference TEXT NOT NULL,seal TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+USE+"(seq INTEGER PRIMARY KEY,model TEXT NOT NULL,"+
                "baseline TEXT NOT NULL,mechanism TEXT NOT NULL,variant INTEGER NOT NULL,program TEXT NOT NULL,"+
                "outcome TEXT NOT NULL,at INTEGER NOT NULL,forecast_seal TEXT NOT NULL)");
        for(String table:new String[]{IN,STEP,READ,USE}){
            for(String op:new String[]{"UPDATE","DELETE","INSERT"}){
                String condition="";
                if("INSERT".equals(op)){
                    String other=table.equals(IN)||table.equals(STEP)?" OR target=NEW.target":"";
                    condition=" WHEN EXISTS(SELECT 1 FROM "+table+" WHERE seq=NEW.seq"+other+")";
                }
                db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_"+op+" BEFORE "+op+" ON "+table+
                        condition+" BEGIN SELECT RAISE(ABORT,'IMMUTABLE_TRANSFER'); END");
            }
        }

    }
    // The critical draws schema is sealed. Use the existing R31 source
    // journal, including corrections to first_seen_at. Never add a trigger
    // to a different migration owner's tables.
    static long fence(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT COALESCE(MAX(event_seq),0) FROM r31_source_event",null)){
            require(c.moveToFirst(),"JOURNAL");return c.getLong(0);
        }
    }
    static boolean revised(SQLiteDatabase db,long from,long ordinal,long now){
        if(from>now||now-from>4096)return true;
        if(now==from)return false;
        // Do not lose all prior gradients on a routine tail eviction. A
        // re-insertion at an old issue (including a replacement) does reset.
        try(Cursor c=db.rawQuery("SELECT 1 FROM r31_source_event WHERE event_seq>? AND event_seq<=? "+
                "AND source_name='draws' AND (operation='UPDATE' OR (operation='INSERT' AND new_ordinal<=?)) LIMIT 1",
                new String[]{""+from,""+now,""+ordinal})){
            return c.moveToFirst();
        }
    }

    static void enqueue(SQLiteDatabase db,String target,String terminal){
        if(!DeploymentR24.table(db,IN))return;
        long at=System.currentTimeMillis();
        db.execSQL("INSERT INTO "+IN+"(target,terminal,result_seal,posted_at) "+
                "SELECT r.target_issue,t.settlement_hash,r.seal,? FROM "+ExposureResultR24.TABLE+" r JOIN "+
                DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=r.target_issue "+
                "JOIN r24_post_retry p ON p.source='BRIDGE' AND p.target=t.target_issue AND p.candidate='' "+
                "AND p.terminal=t.settlement_hash AND p.input_hash=t.draw_hash AND p.state='DONE' AND p.reason='OWNER_COMMIT' "+
                "WHERE r.target_issue=? AND t.status='COMPLETED' AND t.settlement_hash=? AND r.draw_hash=t.draw_hash "+
                "AND NOT EXISTS(SELECT 1 FROM "+IN+" WHERE target=r.target_issue)",new Object[]{at,target,terminal});
    }
    static String identity(PermutationTransferR24 model){
        return HashingSU1.fields(PROTOCOL,HashingSU1.bytes(model.bytes()));
    }
    static String hash(String domain,Object... values){
        String[] fields=new String[values.length+1];
        fields[0]=PROTOCOL+"|"+domain;
        for(int i=0;i<values.length;i++)
            fields[i+1]=values[i] instanceof byte[]?HashingSU1.bytes((byte[])values[i]):String.valueOf(values[i]);
        return HashingSU1.fields(fields);
    }
    static final class Head {
        final long step,revision,watermark,through;
        final String key,stored;
        final byte[] raw;
        final PermutationTransferR24 weights;
        Head(SQLiteDatabase db){
            watermark=fence(db);
            try(Cursor c=db.rawQuery("SELECT revision,step,model,parameters,through_ordinal,(SELECT IFNULL(max(seq),0) FROM "+
                    STEP+") FROM "+TIP+" WHERE id=1",null)){
                require(c.moveToFirst(),"MISSING_HEAD");
                revision=c.getLong(0);step=c.getLong(1);
                require(step>=0&&step==c.getLong(5)&&revision>=0&&revision<=watermark,"ROLLBACK");
                boolean reset=revised(db,revision,c.getLong(4),watermark);
                through=reset?0:c.getLong(4);
                raw=c.isNull(3)?null:c.getBlob(3);
                stored=c.getString(2);
                PermutationTransferR24 previous=raw==null?fresh():restore(raw);
                weights=reset?fresh():previous;
                key=identity(weights);
                require(raw==null?stored.isEmpty():identity(previous).equals(stored),"STATE_HASH");
                if(step>0)try(Cursor row=db.rawQuery("SELECT "+STEP_FIELDS+" FROM "+STEP+" WHERE seq=?",
                        new String[]{""+step})){
                    require(row.moveToFirst()&&revision==row.getLong(2)&&identity(previous).equals(row.getString(10))&&
                            stepSeal(row).equals(row.getString(13)),"HEAD_LINK");
                }else require(raw==null,"ORPHAN_HEAD");
            }
        }
    }

    /** Re-open all ten numeric inputs. No row on the far side of the
     * applicable commit can contribute to a training vector. */
    static final class Window {
        final int[][] rows=new int[WINDOW][10];
        final String source;
        final long open;
        Window(SQLiteDatabase db,String issue,long known){
            long end=TargetIssueResolver.sequenceOrdinalSU1(issue);
            String first=TargetIssueResolver.fromSequenceOrdinalSU1(end-WINDOW+1);
            StringJoinerR24 signature=new StringJoinerR24();
            int i=0;long latest=0;
            try(Cursor c=db.rawQuery("SELECT issue,open_time,first_seen_at,draw_hash_v2,dirty,"+
                    "n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 FROM "+DrawDependencyInputCP12.SOURCE+
                    " WHERE issue BETWEEN ? AND ? ORDER BY issue DESC LIMIT "+(WINDOW+1),new String[]{first,issue})){
                while(c.moveToNext()){
                    require(i<WINDOW&&c.getType(0)==Cursor.FIELD_TYPE_STRING&&
                            TargetIssueResolver.sequenceOrdinalSU1(c.getString(0))==end-i,"HISTORY_ORDER");
                    Models.Draw d=new Models.Draw();d.issue=c.getString(0);d.openTime=c.getLong(1);
                    long seen=c.getLong(2);
                    require(c.getType(1)==1&&c.getType(2)==1&&c.getType(4)==1&&c.getInt(4)==0&&
                            d.openTime>0&&d.openTime<=known&&seen>0&&seen<=known,"FUTURE_INPUT");
                    if(i==0)latest=d.openTime;
                    for(int j=0;j<10;j++){
                        require(c.getType(5+j)==1&&c.getLong(5+j)>0&&c.getLong(5+j)<=10,"DIGIT");
                        d.numbers[j]=rows[i][j]=c.getInt(5+j);
                    }
                    require(DrawHashR36.sha256V2(d).equals(c.getString(3)),"HISTORY_HASH");
                    signature.add(c.getString(3),d.openTime,seen);
                    i++;
                }
            }
            require(i==WINDOW,"HISTORY_GAP");
            open=latest;source=signature.digest();
        }
        double[][] features(ExposureResultR24 r,double p){
            return PermutationTransferR24.features(rows,r.position,new int[]{r.a,r.b,r.c},p,
                    RealConsentR24.route(r.candidate).ordinal());
        }
        String inputs(double[][] x){return hash("INPUTS",source,encode(x));}
    }
    private static final class StringJoinerR24 {
        final StringBuilder body=new StringBuilder(PROTOCOL);
        void add(String h,long at,long seen){body.append('|').append(h).append('|').append(at).append('|').append(seen);}
        String digest(){return HashingSU1.text(body.toString());}
    }

    static final class Job {
        final long seq,posted;
        final String target,terminal,seal;
        Job(Cursor c){
            seq=c.getLong(0);target=c.getString(1);terminal=c.getString(2);seal=c.getString(3);posted=c.getLong(4);
        }
        static Job read(SQLiteDatabase db,long after){
            try(Cursor c=db.rawQuery("SELECT "+IN_FIELDS+" FROM "+IN+" WHERE seq>? ORDER BY seq LIMIT 1",
                    new String[]{String.valueOf(after)})){
                return c.moveToFirst()?new Job(c):null;
            }
        }
    }

    static final class Fact {
        final ExposureResultR24 result;
        final FrozenTradeR24 original;
        Fact(SQLiteDatabase db,Job job){
            try(Cursor c=db.rawQuery("SELECT "+ExposureResultR24.COLUMNS+" FROM "+ExposureResultR24.TABLE+
                    " WHERE target_issue=?",new String[]{job.target})){
                require(c.moveToFirst(),"NO_RESULT");
                result=new ExposureResultR24(c);
                require(result.valid()&&result.seal.equals(job.seal)&&result.settled<=job.posted&&
                        job.posted<=System.currentTimeMillis()&&!c.moveToNext(),"RESULT");
            }
            var v=TradeHistoryR24.read(db,job.target);
            require(v.exact(),"TRADE_"+v.state);
            original=v.origin;
            require(result.id==original.trade&&result.committed==original.committed&&
                    result.model.equals(original.model)&&result.certificate.equals(original.certificate)&&
                    result.version.equals(original.version)&&result.proof.equals(original.proof)&&
                    result.candidate.equals(original.candidate)&&result.generation==original.generation&&
                    result.authorization.equals(HashingSU1.text(original.authorization))&&result.grant.equals(original.grant)&&
                    original.n1==result.a&&original.n2==result.b&&original.n3==result.c&&original.position==result.position,
                    "OWNER");
            com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.verifyTransferR24(db,original,result.draw,
                    result.actual,result.hit,job.terminal,job.posted);
        }
        void fence(SQLiteDatabase db,Job j){
            try(Cursor c=db.rawQuery("SELECT 1 FROM "+IN+" q JOIN "+ExposureResultR24.TABLE+" r ON r.target_issue=q.target "+
                    "JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=q.target "+
                    "JOIN "+ExactOriginR24.TABLE+" b ON b.target_issue=q.target AND b.seal=r.origin_seal "+
                    "WHERE q.seq=? AND q.target=? AND q.result_seal=? AND q.terminal=? AND q.posted_at=? "+
                    "AND t.status='COMPLETED' AND t.settlement_hash=q.terminal AND t.draw_hash=r.draw_hash "+
                    "AND r.seal=q.result_seal",new String[]{""+j.seq,j.target,j.seal,j.terminal,""+j.posted})){
                require(c.moveToFirst()&&!c.moveToNext(),"TERMINAL_CAS");
            }
        }
    }

    static String stepSeal(Cursor row){
        return hash("STEP",row.getLong(0),row.getString(1),row.getLong(2),row.getString(3),row.getString(4),
                row.getString(5),row.getInt(6),row.getString(7),row.getInt(8),row.getString(9),
                row.getString(10),row.getLong(11),row.getString(12));
    }
    static boolean current(SQLiteDatabase db,Head h){
        try(Cursor c=db.rawQuery("SELECT model,parameters FROM "+TIP+" WHERE id=1 AND step=? AND revision=?",
                new String[]{""+h.step,""+h.revision})){return c.moveToFirst()&&fence(db)==h.watermark&&
                        h.stored.equals(c.getString(0))&&java.util.Arrays.equals(h.raw,c.isNull(1)?null:c.getBlob(1));}
    }
    static void requireChange(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT changes()",null)){require(c.moveToFirst()&&c.getLong(0)==1,"WRITE");}
    }
    private TransferStoreR24(){}
}
