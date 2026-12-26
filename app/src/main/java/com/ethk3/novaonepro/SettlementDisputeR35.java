package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;

/** A provider contradiction is not a replacement draw. Retain the original
 * revision and subtract its influence exactly once. Only the settlement
 * authority, never the new provider payload, may supply a replacement. */
final class SettlementDisputeR35 {
    static final String TABLE="r35_settlement_dispute",CODE="DRAW_CONFLICT_HARD_BLOCK";
    // SQL read contracts for the three existing OOS aliases. Frozen rows
    // remain visible to raw audit queries and are excluded from effective N.
    static final String ELIGIBLE="strict_oos=1 AND error_code<>'"+CODE+"'";
    static final String ELIGIBLE_O="o.strict_oos=1 AND o.error_code<>'"+CODE+"'";
    static final String ELIGIBLE_L="l.strict_oos=1 AND l.error_code<>'"+CODE+"'";
    static final String FTRL="ResearchAdaptiveLearnerStoreR811";
    static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK,OOS=DbHelper.TABLE_R35_OOS_LABEL;
    static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("DISPUTES",new String[]{
        "CREATE TABLE "+TABLE+"(seq INTEGER PRIMARY KEY,target TEXT NOT NULL,revision TEXT NOT NULL,"
        +"draw_hash TEXT NOT NULL,completed INTEGER NOT NULL,old_status TEXT NOT NULL,"
        +"label_hash TEXT NOT NULL,position INTEGER NOT NULL,mask INTEGER NOT NULL,actual INTEGER NOT NULL,"
        +"hit INTEGER NOT NULL,strict_delta INTEGER NOT NULL,hit_delta INTEGER NOT NULL,"
        +"learned TEXT NOT NULL,conflict TEXT NOT NULL,observed INTEGER NOT NULL,proof TEXT NOT NULL UNIQUE,"
        +"UNIQUE(target,revision),CHECK(strict_delta IN(-1,0) AND hit_delta IN(-1,0) AND hit_delta>=strict_delta),"
        +"CHECK(hit BETWEEN -1 AND 1 AND length(proof)=64))",
        "CREATE INDEX r35_dispute_learner ON "+TABLE+"(target,seq) WHERE learned<>''"},
        AdditiveDomainR35.appendOnly(TABLE,"target=NEW.target AND revision=NEW.revision"));

    static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM main.sqlite_master WHERE type='table' AND name=?",new String[]{TABLE})){
            return c.moveToFirst();
        }
    }
    static String learner(SQLiteDatabase db,String issue){
        try(Cursor c=db.rawQuery("SELECT event_id FROM "+RuntimeEventLedgerR926.TABLE_EVENT
                +" WHERE game_code=? AND target_issue=? AND event_type='LEARNED' AND stage='LEARNED_EXACTLY_ONCE'"
                +" AND source=? ORDER BY event_id LIMIT 1",new String[]{ReleaseManifestR926.GAME_CODE,issue,FTRL})){
            return c.moveToFirst()?c.getString(0):"";
        }
    }
    static boolean withdraw(SQLiteDatabase db,String issue,String conflict,long now){
        if(!db.inTransaction())throw new IllegalStateException("R35_DISPUTE_REQUIRES_WRITER");
        String learned=learner(db,issue);
        // Critical-owner startup installs the additive domain. Legacy imports
        // still have to mark the draw dirty when running on the old catalog.
        if(!installed(db))return !learned.isEmpty();
        try(Cursor c=db.rawQuery("SELECT t.settlement_hash,t.draw_hash,t.completed_at,t.status,"
                +"coalesce(o.record_hash,''),o.position,o.n1,o.n2,o.n3,o.actual_number,o.hit_label,o.strict_oos"
                +" FROM "+TASK+" t LEFT JOIN "+OOS+" o ON t.target_issue=o.target_issue WHERE t.target_issue=?"
                +" AND t.status IN('COMPLETED','NO_PREDRAW_CANONICAL_TERMINAL')",new String[]{issue})){
            if(!c.moveToFirst())return !learned.isEmpty();
            String revision=c.getString(0),hash=c.getString(1),status=c.getString(3),label=c.getString(4);
            long completed=c.getLong(2);
            int position=c.getInt(5),mask=label.isEmpty()?0:AppConfig.buildK3Mask(c.getInt(6),c.getInt(7),c.getInt(8));
            int actual=c.getInt(9),hit=label.isEmpty()?-1:c.getInt(10);
            int strict=c.getInt(11)==1?-1:0,success=hit==1?strict:0;
            if(revision==null||hash==null)return !learned.isEmpty();
            String proof=V51ChecksumEngine.sha256("R35_WITHDRAW_V1|"+issue+"|"+revision+"|"+hash+"|"+completed+"|"
                    +status+"|"+label+"|"+position+"|"+mask+"|"+actual+"|"+hit+"|"+strict+"|"+success+"|"+learned+"|"+conflict);
            try(Cursor old=db.rawQuery("SELECT proof FROM "+TABLE+" WHERE target=? AND revision=?",new String[]{issue,revision})){
                if(old.moveToFirst())return !learned.isEmpty();
            }
            db.execSQL("INSERT INTO "+TABLE+" VALUES(NULL,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{issue,revision,hash,completed,status,label,position,mask,actual,hit,strict,success,
                            learned,conflict,now,proof});
            try(Cursor saved=db.rawQuery("SELECT proof FROM "+TABLE+" WHERE target=? AND revision=?",new String[]{issue,revision})){
                if(!saved.moveToFirst()||!proof.equals(saved.getString(0)))throw new IllegalStateException("R35_DISPUTE_LOST");
            }
        }
        return !learned.isEmpty();
    }
    static boolean invalidates(SQLiteDatabase db,String trainedThrough){
        if(trainedThrough==null||trainedThrough.isEmpty()||!installed(db))return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+TABLE+" WHERE learned<>'' AND target<=? LIMIT 1",
                new String[]{trainedThrough})){return c.moveToFirst();}
    }
    static long checkShadow(SQLiteDatabase db,StageClock ledger,String game,long after){
        if(!installed(db))return after;
        try(Cursor c=db.rawQuery("SELECT seq,target,revision,conflict FROM "+TABLE+" WHERE seq>? ORDER BY seq LIMIT 16",
                new String[]{Long.toString(after)})){
            while(c.moveToNext()){
                String target=c.getString(1);
                if(ledger.recorded(game,target)!=null){
                    ledger.isolate(game,target,"SETTLEMENT_WITHDRAWN",c.getString(2),c.getString(3),CODE);
                    throw new IllegalStateException("R35_WITHDRAWN_SHADOW_SOURCE");
                }
                after=c.getLong(0);
            }
        }
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+TABLE+" WHERE seq>? LIMIT 1",new String[]{Long.toString(after)})){
            return c.moveToFirst()?-after:after;
        }
    }
}
