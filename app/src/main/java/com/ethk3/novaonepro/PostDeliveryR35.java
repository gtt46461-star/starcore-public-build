package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.RollingLearnerR343;
import com.ethk3.novaonepro.r952.PostQueueR24;

/**
 * Scheduling is distinct from receiver proof. Progress in this table never
 * implies a gradient, a deployment, a certificate, or a new independent draw.
 */
public final class PostDeliveryR35 {
    private PostDeliveryR35(){}
    public static final String CURSOR="r35_post_cursor", RECEIPT="r35_post_delivery", TRACE="r35_post_attempt";
    private static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("POST_DELIVERY",new String[]{
        "CREATE TABLE "+CURSOR+"(id INTEGER PRIMARY KEY CHECK(id=1),lane INTEGER NOT NULL,old_mask INTEGER NOT NULL,"
                +"turn INTEGER NOT NULL,owed INTEGER NOT NULL,reason TEXT NOT NULL)",
        "CREATE TABLE "+RECEIPT+"(source TEXT NOT NULL,target TEXT NOT NULL,terminal TEXT NOT NULL,input TEXT NOT NULL,"
                +"completed INTEGER NOT NULL,protocol TEXT NOT NULL,kind TEXT NOT NULL,proof TEXT NOT NULL,"
                +"generation INTEGER NOT NULL,ack_at INTEGER NOT NULL,PRIMARY KEY(source,target,terminal)) WITHOUT ROWID",
        "CREATE INDEX r35_post_target ON "+RECEIPT+"(target,terminal)",
        "CREATE TABLE "+TRACE+"(source TEXT NOT NULL,target TEXT NOT NULL,candidate TEXT NOT NULL,terminal TEXT NOT NULL,"
                +"phase TEXT NOT NULL,generation INTEGER NOT NULL,reason TEXT NOT NULL,hits INTEGER NOT NULL,at INTEGER NOT NULL,"
                +"PRIMARY KEY(source,target,candidate,terminal,phase)) WITHOUT ROWID"},
            AdditiveDomainR35.appendOnly(RECEIPT,"source=NEW.source AND target=NEW.target AND terminal=NEW.terminal"));
    public static void ensure(SQLiteDatabase db){DOMAIN.ensure(db);}
    private static boolean table(SQLiteDatabase db,String table){
        try(Cursor c=db.rawQuery("SELECT 1 FROM main.sqlite_master WHERE type='table' AND name=?",new String[]{table})){
            return c.moveToFirst();
        }
    }
    /** Some older owner fixtures exercise only the original DDL. A partially
     * installed application must never use that compatibility path. */
    public static boolean active(SQLiteDatabase db){
        if(table(db,CURSOR))return true;
        if(table(db,RECEIPT)||table(db,TRACE)||table(db,SettlementReconcileR35.REVIEW))
            throw new IllegalStateException("R35_POST_SCHEMA_MISSING");
        return false;
    }
    private static void need(boolean ok,String code){
        if(!ok)throw new IllegalStateException("R35_POST_"+code);
    }
    public static final class Turn{
        public final int lane,oldMask;
        public final long turn;
        public final boolean owed,paying;
        private Turn(int lane,int mask,long turn,boolean owed,String reason){
            need(lane>=0&&lane<8&&mask>=0&&mask<256&&turn>=0,"CURSOR");
            this.lane=lane;oldMask=mask;this.turn=turn;this.owed=owed;paying="OWED_LOOKUP".equals(reason);
        }
        public boolean oldest(int index){return (oldMask&(1<<index))!=0;}
    }
    public static Turn read(SQLiteDatabase db){
        if(!active(db))return null;
        try(Cursor c=db.rawQuery("SELECT lane,old_mask,turn,owed,reason FROM "+CURSOR+" WHERE id=1",null)){
            return c.moveToFirst()?new Turn(c.getInt(0),c.getInt(1),c.getLong(2),c.getInt(3)==1,c.getString(4)):new Turn(6,255,0,false,"");
        }
    }
    private static void initial(SQLiteDatabase db){
        DOMAIN.require(db);
        db.execSQL("INSERT OR IGNORE INTO "+CURSOR+" VALUES(1,6,255,0,0,'')");
    }
    public static void reserve(SQLiteDatabase db,boolean owed,String reason){
        if(!active(db))return;
        initial(db);
        db.execSQL("UPDATE "+CURSOR+" SET owed=?,reason=? WHERE id=1",new Object[]{owed?1:0,reason});
    }
    public static void advance(SQLiteDatabase db,Turn observed,int lane){
        if(observed==null)return;
        initial(db);
        db.execSQL("UPDATE "+CURSOR+" SET lane=?,old_mask=?,turn=turn+1,owed=0,reason='CLAIM' WHERE id=1 AND turn=?",
                new Object[]{(lane+1)%8,observed.oldMask^(1<<lane),observed.turn});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){need(c.moveToFirst()&&c.getInt(0)==1,"CLAIM_CAS");}
    }
    public static void note(SQLiteDatabase db,String source,String target,String candidate,String terminal,
                            String phase,long generation,String reason){
        if(!active(db))return;
        DOMAIN.require(db);
        Object[] key={source,target,candidate,terminal,phase,generation,reason,0,System.currentTimeMillis()};
        db.execSQL("INSERT OR IGNORE INTO "+TRACE+" VALUES(?,?,?,?,?,?,?,?,?)",key);
        db.execSQL("UPDATE "+TRACE+" SET generation=?,reason=?,hits=hits+1,at=? WHERE source=? AND target=?"
                +" AND candidate=? AND terminal=? AND phase=? AND generation<=?",
                new Object[]{generation,reason,key[8],source,target,candidate,terminal,phase,generation});
    }

    private static final String PROTOCOL="R35_OWNER_LABEL_1";
    private static final String MATCH="source=? AND target=? AND terminal=?";
    private static final class Body {
        final String input,kind,proof;
        final long completed;
        Body(SQLiteDatabase db,String source,String target,String terminal){
            try(Cursor c=db.rawQuery("SELECT draw_hash,completed_at FROM "+TASK+" WHERE target_issue=? AND draw_issue=? "
                    +"AND status='COMPLETED' AND settlement_hash=?",new String[]{target,target,terminal})){
                need(c.moveToFirst()&&c.getLong(1)>0,"AUTHORITY");
                input=c.getString(0);completed=c.getLong(1);
            }
            Models.Draw draw=null;
            if(table(db,DbHelper.TABLE_R811_DRAW_CANONICAL)){
                var truth=SettlementTruthR35.read(db,target);
                need(DrawHashR36.matchesPersisted(input,1,truth.draw)&&truth.first<=completed,"REVISION");
                draw=truth.draw;
            }
            StringBuilder b=new StringBuilder(PROTOCOL).append('|').append(source).append('|').append(target)
                    .append('|').append(terminal).append('|').append(input).append('|').append(completed);
            if("ROLLING".equals(source)){
                String event=V51ChecksumEngine.sha256("R343_SETTLED_LEARNING_SOURCE|"+target+'|'+input+'|'+terminal+'|'+completed);
                try(Cursor c=db.rawQuery("SELECT draw_hash,settlement_hash,completed_at,receipt_hash FROM "+RollingLearnerR343.EVENT
                        +" WHERE target_issue=?",new String[]{target})){
                    need(c.moveToFirst()&&input.equals(c.getString(0))&&terminal.equals(c.getString(1))&&completed==c.getLong(2)
                            &&event.equals(c.getString(3))&&!c.moveToNext(),"ROLLING_EVENT");
                }
                b.append('|').append(event);
                kind="ROLLING_SOURCE_ONLY";
            }else{
                need("BRIDGE".equals(source),"RECEIVER");
                String seq=Long.toString(TargetIssueResolver.sequenceOrdinalSU1(target));
                int labels=0;
                boolean live=table(db,"su1_live_shadow"),su2=table(db,"su2_live_decision");
                need(live||su2,"BRIDGE_UNAVAILABLE");
                if(live)labels+=decisions(db,b,"su1_live_shadow","strategy_id","captured_at",seq,completed,draw);
                if(su2)labels+=decisions(db,b,"su2_live_decision","genome_key","frozen_at",seq,completed,draw);
                if(table(db,"su1_prediction")){
                    try(Cursor c=db.rawQuery("SELECT p.prediction_id,p.captured_at,p.position,p.prediction_mask,"
                            +"s.legacy_settlement_hash,s.label_hash,s.actual,s.hit,s.committed_at FROM su1_prediction p"
                            +" LEFT JOIN su1_settlement s ON p.prediction_id=s.prediction_id AND s.target_issue=p.target_issue"
                            +" WHERE p.target_issue=? ORDER BY p.prediction_id",new String[]{target})){
                        while(c.moveToNext()){
                            need(c.getLong(1)>0&&c.getLong(1)<completed&&terminal.equals(c.getString(4))
                                    &&Batch2ContractCoreR926.isSha256(c.getString(5))&&c.getLong(8)==completed
                                    &&c.getInt(6)>=1&&c.getInt(6)<=10&&!c.isNull(7)
                                    &&c.getInt(7)==((c.getInt(3)>>(c.getInt(6)-1))&1),"BRIDGE_EVIDENCE");
                            if(draw!=null)need(c.getLong(1)<draw.openTime&&c.getInt(2)>=1&&c.getInt(2)<=10
                                    &&draw.getNumberAtPosition(c.getInt(2))==c.getInt(6),"EVIDENCE_ACTUAL");
                            append(b,"P",c);labels++;
                        }
                    }
                }
                kind=labels==0?"NO_BRANCH_PREDICTION":"FROZEN_LABELS";
            }
            proof=V51ChecksumEngine.sha256(b.toString());
        }
        private static void append(StringBuilder b,String role,Cursor c){
            b.append('|').append(role);
            for(int i=0;i<c.getColumnCount();i++){
                String field=c.getString(i);need(field!=null,"UNSETTLED");
                b.append('|').append(field.length()).append(':').append(field);
            }
        }
        private static int decisions(SQLiteDatabase db,StringBuilder b,String table,String id,String captured,String seq,long completed,Models.Draw draw){
            int n=0;
            try(Cursor c=db.rawQuery("SELECT "+id+",position,number_mask,"+captured+",target_open_time,hit,settled_at FROM "
                    +table+" WHERE sequence_ordinal=? ORDER BY "+id,new String[]{seq})){
                while(c.moveToNext()){
                    need(c.getInt(1)>=1&&c.getInt(1)<=10&&AppConfig.countK3MaskNumbers(c.getInt(2))==3
                            &&c.getLong(3)>0&&c.getLong(3)<c.getLong(4)&&c.getLong(4)<=completed
                            &&!c.isNull(5)&&(c.getInt(5)==0||c.getInt(5)==1)&&c.getLong(6)==completed,"BRIDGE_LABEL");
                    if(draw!=null){
                        int actual=draw.getNumberAtPosition(c.getInt(1));
                        need(c.getLong(3)<draw.openTime&&c.getInt(5)==((c.getInt(2)>>(actual-1))&1),"BRIDGE_ACTUAL");
                    }
                    append(b,table,c);n++;
                }
            }
            return n;
        }
    }
    /** Call after the original receiver mutated its own rows, before ACK. */
    public static void seal(SQLiteDatabase db,String source,String target,String terminal,long generation){
        DOMAIN.require(db);
        Body body=new Body(db,source,target,terminal);
        try(Cursor c=db.rawQuery("SELECT input_hash FROM "+PostQueueR24.TABLE+" WHERE "+MATCH+" AND candidate=''",
                new String[]{source,target,terminal})){
            need(c.moveToFirst()&&body.input.equals(c.getString(0)),"OBLIGATION");
        }
        try(Cursor c=db.rawQuery("SELECT proof FROM "+RECEIPT+" WHERE "+MATCH,new String[]{source,target,terminal})){
            if(c.moveToFirst()){
                need(body.proof.equals(c.getString(0)),"REPLAY_DRIFT");
                return;
            }
        }
        db.execSQL("INSERT INTO "+RECEIPT+" VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{source,target,terminal,body.input,
                body.completed,PROTOCOL,body.kind,body.proof,generation,System.currentTimeMillis()});
    }
    public static boolean delivered(SQLiteDatabase db,String source,String target,String terminal){
        try(Cursor c=db.rawQuery("SELECT d.proof,d.input,d.completed,d.kind FROM "+RECEIPT+" d JOIN "+PostQueueR24.TABLE
                +" q USING(source,target,terminal) WHERE d.source=? AND d.target=? AND d.terminal=? AND q.candidate=''"
                +" AND d.protocol=? AND q.input_hash=d.input AND q.state='DONE' AND q.reason='OWNER_COMMIT'",
                new String[]{source,target,terminal,PROTOCOL})){
            if(!c.moveToFirst())return false;
            Body body=new Body(db,source,target,terminal);
            return body.proof.equals(c.getString(0))&&body.input.equals(c.getString(1))
                    &&body.completed==c.getLong(2)&&body.kind.equals(c.getString(3));
        }
    }
}
