package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import static com.ethk3.novaonepro.r952.RollingLearnerR343.*;

/** Cyclic seek over the original R36 ledger. A hole has its own retry schedule,
 * independent from a learner's strictly ordered consumption cursor. */
final class RollingScanR24 {
    static final String SCAN="r24_rolling_scan",GAP="r24_rolling_gap";
    private static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    private static final int N=32;
    private RollingScanR24(){}
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+SCAN+"(id INTEGER PRIMARY KEY CHECK(id=1),"
                +"first_observed TEXT NOT NULL,high TEXT NOT NULL,through_issue TEXT NOT NULL,"
                +"round INTEGER NOT NULL,pages INTEGER NOT NULL,last_scan INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+GAP+"(target TEXT PRIMARY KEY,draw_hash TEXT,"
                +"settlement TEXT,completed_at INTEGER,seen_at INTEGER NOT NULL,attempts INTEGER NOT NULL DEFAULT 0,"
                +"state TEXT NOT NULL,reason TEXT,actual TEXT,retry_at INTEGER NOT NULL,checked_at INTEGER,receipt TEXT)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_rolling_unresolved ON "+GAP+"(retry_at,target) WHERE state='WAIT'");
    }
    private static void discover(SQLiteDatabase db,long now){
        String after="",high="";
        try(Cursor c=db.rawQuery("SELECT through_issue,high FROM "+SCAN+" WHERE id=1",null)){
            if(c.moveToFirst()){after=c.getString(0);high=c.getString(1);}
        }
        if(after.isEmpty()){
            String low;
            try(Cursor c=db.rawQuery("SELECT target_issue FROM "+TASK+" ORDER BY target_issue LIMIT 1",null)){
                if(!c.moveToFirst())return;low=c.getString(0);
            }
            try(Cursor c=db.rawQuery("SELECT target_issue FROM "+TASK+" ORDER BY target_issue DESC LIMIT 1",null)){
                if(!c.moveToFirst())return;high=c.getString(0);
            }
            db.execSQL("INSERT OR IGNORE INTO "+SCAN+" VALUES(1,?,?,'',0,0,?)",new Object[]{low,high,now});
        }
        String page="SELECT target_issue,draw_issue,draw_hash,settlement_hash,completed_at,status FROM "+TASK
                +" WHERE target_issue>? AND target_issue<=? ORDER BY target_issue LIMIT "+N;
        db.execSQL("INSERT OR IGNORE INTO "+GAP+"(target,draw_hash,settlement,completed_at,seen_at,state,retry_at)"
                +" SELECT t.target_issue,t.draw_hash,t.settlement_hash,t.completed_at,?,'WAIT',0 FROM ("+page+") t"
                +" WHERE t.status='COMPLETED' AND NOT EXISTS(SELECT 1 FROM "+EVENT+" e WHERE e.target_issue=t.target_issue)",
                new Object[]{now,after,high});
        String last="";
        try(Cursor c=db.rawQuery("SELECT max(target_issue) FROM ("+page+")",new String[]{after,high})){
            if(c.moveToFirst()&&!c.isNull(0))last=c.getString(0);
        }
        boolean wrap=last.isEmpty()||last.equals(high);
        db.execSQL("UPDATE "+SCAN+" SET through_issue=?,high=?,round=round+?,pages=pages+1,last_scan=? WHERE id=1",
            new Object[]{wrap?"":last,high,wrap?1:0,now});
    }
    static boolean advance(SQLiteDatabase db,long now){
        if(!db.inTransaction())throw new IllegalStateException("R24_ROLLING_SCAN_WRITER");
        discover(db,now);
        String target,drawHash,settlement,reason="",actual="",receipt="";
        long completed;
        try(Cursor c=db.rawQuery("SELECT g.target,g.draw_hash,g.settlement,g.completed_at,t.target_issue "
                +"FROM "+GAP+" g LEFT JOIN "+TASK+" t ON t.target_issue=g.target AND t.draw_issue=g.target"
                +" AND t.status='COMPLETED' AND t.draw_hash=g.draw_hash AND t.settlement_hash=g.settlement"
                +" AND t.completed_at=g.completed_at WHERE g.state='WAIT' AND g.retry_at<=?"
                +" ORDER BY g.retry_at,g.target LIMIT 1",new String[]{Long.toString(now)})){
            if(!c.moveToFirst())return false;
            target=c.getString(0);drawHash=c.getString(1);settlement=c.getString(2);completed=c.getLong(3);
            if(c.isNull(4)||completed<=0||settlement==null||!settlement.matches("[0-9a-f]{64}")
                    ||!TargetIssueResolver.isValid(target))reason="CORRECTED_OR_MISSING_AUTHORITY";
        }
        boolean created=false;
        if(reason.isEmpty()){
            try(Cursor c=db.rawQuery("SELECT receipt_hash FROM "+EVENT+" WHERE target_issue=?",new String[]{target})){
                if(c.moveToFirst())receipt=c.getString(0);
            }
            String expected=V51ChecksumEngine.sha256("R343_SETTLED_LEARNING_SOURCE|"+target+'|'+drawHash+'|'
                    +settlement+'|'+completed);
            if(!receipt.isEmpty()){
                if(!expected.equals(receipt))reason="RACE_RECEIPT_CONFLICT";
            }else{
                Models.Draw original=DrawDependencyInputCP12.verifiedDrawR24(db,target);
                if(original==null)reason="WAIT_ORIGINAL";
                else if(!drawHash.equals(actual=DrawHashR36.sha256V2(original)))reason="ORIGINAL_HASH_DRIFT";
                else{
                    settled(db,original,settlement,completed);
                    receipt=expected;created=true;
                }
            }
        }
        db.execSQL("UPDATE "+GAP+" SET state=?,attempts=attempts+1,reason=?,actual=?,checked_at=?,retry_at=?,"
                +"receipt=? WHERE target=? AND state='WAIT'",new Object[]{reason.isEmpty()?"ACK":"WAIT",
                reason,actual,now,now+1000,receipt,target});
        return created;
    }
}
