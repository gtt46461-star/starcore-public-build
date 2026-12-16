package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import java.util.ArrayList;
import java.util.List;

/** The original task/outbox row remains authoritative. Foreign processes may
 * not use UUID inequality or a wall-clock jump as proof that work stopped. */
public final class LeaseClockR24 {
    private LeaseClockR24(){}
    static final String TABLE="r24_lease_clock";
    public static final String TASK="R967",OUTBOX="R952";
    static final int LIMIT=32;
    static final String DEFINITION="CREATE TABLE IF NOT EXISTS "+TABLE+"(lane TEXT NOT NULL,work TEXT NOT NULL,generation INTEGER NOT NULL,"
                +"owner TEXT NOT NULL,wall_until INTEGER NOT NULL,scope TEXT NOT NULL,mono_until INTEGER NOT NULL,"
                +"observer TEXT,observed_at INTEGER,reason TEXT,PRIMARY KEY(lane,work))";
    public static void install(SQLiteDatabase db){
        db.execSQL(DEFINITION);
    }
    public static String local(SQLiteDatabase db,String id){
        String path=db.getPath();
        return (":memory:".equals(path)?"memory:"+System.identityHashCode(db):path)+"|"+id;
    }
    public static void record(SQLiteDatabase db,String lane,String id,long generation,String owner,long wall,long mono){
        if(!db.inTransaction()||generation<=0||owner==null||owner.isEmpty()||mono<=0)
            throw new IllegalStateException("R24_LEASE_CLOCK_BINDING");
        db.execSQL("INSERT OR REPLACE INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,NULL,NULL,'CLAIM')",
                new Object[]{lane,id,generation,owner,wall,IssueTimelineWriterR30.bootId(),mono});
    }
    public static boolean matches(SQLiteDatabase db,String lane,String id,long generation,String owner,long wall,long mono){
        try(Cursor c=db.rawQuery("SELECT generation,owner,wall_until,scope,mono_until FROM "+TABLE+
                " WHERE lane=? AND work=?",new String[]{lane,id})){
            return c.moveToFirst()&&c.getLong(0)==generation&&owner.equals(c.getString(1))&&wall==c.getLong(2)
                    &&IssueTimelineWriterR30.bootId().equals(c.getString(3))&&mono==c.getLong(4);
        }
    }
    public static void release(SQLiteDatabase db,String lane,String id,long generation,String owner){
        if(!db.inTransaction())throw new IllegalStateException("R24_LEASE_RELEASE_WRITER");
        db.execSQL("DELETE FROM "+TABLE+" WHERE lane=? AND work=? AND generation=? AND owner=?",
                new Object[]{lane,id,generation,owner});
    }
    public static String decision(String originalBoot,String currentBoot,long monoUntil,String observer,long observed,
                           long now,long duration){
        if(originalBoot!=null&&monoUntil>0&&originalBoot.equals(currentBoot))
            return now>=monoUntil?"MONOTONIC_EXPIRED":"HELD";
        if(originalBoot!=null&&originalBoot.matches("KERNEL_BOOT:[a-fA-F0-9-]{36}")
                &&currentBoot.matches("KERNEL_BOOT:[a-fA-F0-9-]{36}"))
            return "CONFIRMED_REBOOT";
        // Unknown kernel identity and migrated wall-only leases: a full fresh
        // observation interval under ONE clock, even when wall time has jumped.
        if(!currentBoot.equals(observer)||observed<0||now<observed)return "OBSERVE";
        return now-observed>=duration?"OBSERVED_FULL_LEASE":"HELD";
    }
    private static final class Row{
        final String id,owner,decision;final long generation,wall;
        Row(Cursor c,String boot,long now,long duration){
            id=c.getString(0);generation=c.getLong(1);owner=c.getString(2);wall=c.getLong(3);
            decision=decision(c.getString(4),boot,c.getLong(5),c.getString(6),c.isNull(7)?-1:c.getLong(7),now,duration);
        }
    }
    private static List<Row> scan(SQLiteDatabase db,boolean outbox,String process,String kind,long now,long duration){
        String key=outbox?"delivery_hash":"task_id",gen=outbox?"attempt_count":"generation";
        String filter=outbox?"o.state='RUNNING'":"o.status='RUNNING' AND o.status NOT IN ('COMPLETED','EXPIRED','FAILED_TERMINAL')";
        String table=outbox?"r952_research_outbox":ResearchTaskQueueR967.TABLE;
        String sql="SELECT o."+key+",o."+gen+",o.lease_owner,o.lease_until,l.scope,l.mono_until,l.observer,l.observed_at FROM "
            +table+" o LEFT JOIN "+TABLE+" l ON l.lane=? AND l.work=o."+key+" AND l.generation=o."+gen
            +" AND l.owner=o.lease_owner AND l.wall_until=o.lease_until WHERE "+filter+" AND o.lease_owner<>?"
            +(kind==null?"":" AND o.kind=?")+" ORDER BY coalesce(l.mono_until,0),o."+key+" LIMIT "+LIMIT;
        String lane=outbox?OUTBOX:TASK,boot=IssueTimelineWriterR30.bootId();
        List<Row> result=new ArrayList<>();
        try(Cursor c=db.rawQuery(sql,kind==null?new String[]{lane,process}:new String[]{lane,process,kind})){
            while(c.moveToNext()){Row row=new Row(c,boot,now,duration);if(!"HELD".equals(row.decision))result.add(row);}
        }
        return result;
    }
    static boolean needsRecovery(SQLiteDatabase db,String process,String kind,long duration){
        return !scan(db,false,process,kind,TimeSourceR811.monoNowMs(),duration).isEmpty();
    }
    public static void recover(SQLiteDatabase db,boolean outbox,String process,long wallNow,long duration){
        if(!db.inTransaction())throw new IllegalStateException("R24_LEASE_RECOVERY_WRITER");
        String lane=outbox?OUTBOX:TASK;
        long now=TimeSourceR811.monoNowMs();
        for(Row row:scan(db,outbox,process,null,now,duration)){
            if("OBSERVE".equals(row.decision)){
                // Keep a previously valid owner clock intact; an observer has no
                // right to invalidate an active lease by updating its own fence.
                if(row.generation<0||row.owner==null)continue;
                db.execSQL("INSERT OR REPLACE INTO "+TABLE+" SELECT ?,?,?,?,?,'LEGACY',0,NULL,NULL,'LEGACY'"
                        +" WHERE NOT EXISTS(SELECT 1 FROM "+TABLE+" WHERE lane=? AND work=? AND generation=?"
                        +" AND owner=? AND wall_until=?)",new Object[]{lane,row.id,row.generation,row.owner,row.wall,
                                lane,row.id,row.generation,row.owner,row.wall});
                db.execSQL("UPDATE "+TABLE+" SET observer=?,observed_at=?,reason='OBSERVING' WHERE lane=? AND work=?"
                        +" AND generation=? AND owner=? AND wall_until=?",
                        new Object[]{IssueTimelineWriterR30.bootId(),now,lane,row.id,row.generation,row.owner,row.wall});
                continue;
            }
            String sql=outbox?
                "UPDATE r952_research_outbox SET state='RETRYABLE_FAILED',lease_owner='',lease_until=?,last_error=?,updated_at=?"
                    +" WHERE state='RUNNING' AND delivery_hash=? AND attempt_count=? AND lease_owner=? AND lease_until=?":
                "UPDATE "+ResearchTaskQueueR967.TABLE+" SET status='YIELDED',lease_owner='',lease_until=0,available_at=?,last_error=?,updated_at=?"
                    +" WHERE status='RUNNING' AND task_id=? AND generation=? AND lease_owner=? AND lease_until=?";
            db.execSQL(sql,new Object[]{wallNow,"R24_"+row.decision,wallNow,row.id,row.generation,row.owner,row.wall});
            try(Cursor c=db.rawQuery("SELECT changes()",null)){
                if(!c.moveToFirst()||c.getInt(0)!=1)throw new IllegalStateException("R24_RECOVERY_CAS");
            }
            db.execSQL("UPDATE "+TABLE+" SET reason=? WHERE lane=? AND work=? AND generation=? AND owner=?",
                    new Object[]{row.decision,lane,row.id,row.generation,row.owner});
        }
    }
}
