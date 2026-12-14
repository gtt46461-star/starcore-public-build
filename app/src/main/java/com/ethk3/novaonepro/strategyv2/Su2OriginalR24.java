package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.*;
import java.util.*;

/** The decision, checkpoint and surface are one immutable predraw assertion.
 * SU2 uses a binned probability for calibration, but the commitment covers
 * the exact original double. Settlement remains owned by ModelStoreSU2. */
final class Su2OriginalR24 {
    static final String RECEIPT="r26_su2_original_r24", CONFLICT="r26_su2_conflict_r24";
    static final String LIVE="LIVE", INCUMBENT="INCUMBENT", LEGACY="LEGACY";
    static final String[] DDL={
        "CREATE TABLE IF NOT EXISTS "+RECEIPT+"(policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,"+
                "lane TEXT NOT NULL CHECK(lane IN('LIVE','INCUMBENT','LEGACY')),decision_t INTEGER NOT NULL,"+
                "commitment TEXT NOT NULL,legacy_checkpoint TEXT,legacy_state TEXT,legacy_source TEXT,"+
                "legacy_generation INTEGER,legacy_preferences BLOB,PRIMARY KEY(policy_hash,target_ordinal)) WITHOUT ROWID",
        "CREATE TABLE IF NOT EXISTS "+CONFLICT+"(policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,"+
                "first_attempt TEXT NOT NULL,reason TEXT NOT NULL,recorded_at INTEGER NOT NULL,"+
                "PRIMARY KEY(policy_hash,target_ordinal)) WITHOUT ROWID",
        "CREATE INDEX IF NOT EXISTS r24_su2_retire ON "+RECEIPT+"(target_ordinal,policy_hash)",
        "CREATE INDEX IF NOT EXISTS r24_su2_conflict_retire ON "+CONFLICT+"(target_ordinal,policy_hash)",
        "CREATE TRIGGER IF NOT EXISTS r24_su2_seal_no_update BEFORE UPDATE ON "+RECEIPT+
                " BEGIN SELECT RAISE(ABORT,'R24_SU2_ORIGINAL_FROZEN'); END",
        "CREATE TRIGGER IF NOT EXISTS r24_su2_seal_no_replace BEFORE INSERT ON "+RECEIPT+
                " WHEN EXISTS(SELECT 1 FROM "+RECEIPT+" WHERE policy_hash=NEW.policy_hash AND target_ordinal=NEW.target_ordinal)"+
                " BEGIN SELECT RAISE(ABORT,'R24_SU2_ORIGINAL_FROZEN'); END"
    };
    static void ensure(SQLiteDatabase db){
        ModelStoreSU2.writer(db);
        for(String ddl:DDL)db.execSQL(ddl);
    }
    static boolean probability(double x){return Double.isFinite(x)&&x>=0&&x<=1;}
    static boolean mask(int n){return n>=7&&n<=896&&Integer.bitCount(n)==3;}
    private static String key(double x){return Double.isNaN(x)?"ABSENT":Double.toHexString(x==0?0.0:x);}
    private static double score(double x){return Double.isNaN(x)?-1.0:x;}
    private static boolean hash(String s){return s!=null&&s.length()==64;}
    static final class Prediction {
        final String lane,policy,checkpoint,state,source,tableHash;
        final long target,through,generation,deadline;
        final ModelLiveSU2.Decision action;
        final byte[] table;
        Prediction(String lane,String policy,long target,long through,String checkpoint,String state,String source,
                long generation,long deadline,ModelLiveSU2.Decision action,byte[] table){
            this.lane=lane;this.policy=policy;this.target=target;this.through=through;this.checkpoint=checkpoint;
            this.state=state;this.source=source;this.generation=generation;this.deadline=deadline;this.action=action;
            this.table=table==null?null:table.clone();this.tableHash=this.table==null?"":HashingSU1.bytes(this.table);
        }
        String seal(long frozen){
            return HashingSU1.fields("R24_SU2_ORIGINAL_1",lane,policy,Long.toString(target),Long.toString(through),
                    checkpoint,state,source,Long.toString(generation),Long.toString(frozen),Long.toString(deadline),
                    tableHash,Long.toString(action.t),Integer.toString(action.position),Integer.toString(action.mask),
                    action.act?"ACT":"ABSTAIN",key(score(action.gscore)),key(action.phat));
        }
        boolean complete(){
            return target>0&&through==target-1&&hash(policy)&&hash(checkpoint)&&hash(state)&&hash(source)
                    &&generation>=0&&table!=null&&table.length==400&&action.t>=0&&action.position>=1&&action.position<=10
                    &&mask(action.mask)&&Double.isFinite(score(action.gscore))
                    &&(Double.isNaN(action.phat)||probability(action.phat))
                    &&(INCUMBENT.equals(lane)?IncumbentLoopSU2.KEY.equals(policy)
                        &&ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256.equals(checkpoint)&&state.equals(LiveStateR26.hash(table))
                        :(LIVE.equals(lane)||LEGACY.equals(lane))&&!IncumbentLoopSU2.KEY.equals(policy));
        }
        float[][] table()throws IOException{
            if(!LIVE.equals(lane))return LegacyPreferenceTableR26.decode(table);
            if(table==null||table.length!=400)throw new IOException("R24_SU2_TABLE_SIZE");
            float[][] p=new float[10][10];
            try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(table))){
                for(int i=0;i<10;i++)for(int j=0;j<10;j++)p[i][j]=in.readFloat();
            }
            ForecastSnapshotR26.encodeTable(p);
            return p;
        }
        boolean sameDecision(ModelLiveSU2.Decision other){
            return other!=null&&action.t==other.t&&action.position==other.position&&action.mask==other.mask&&action.act==other.act
                    &&key(score(action.gscore)).equals(key(score(other.gscore)))&&key(action.phat).equals(key(other.phat));
        }
    }

    static final String SQL="SELECT d.genome_key,d.sequence_ordinal,d.position,d.number_mask,d.act,d.gscore,d.phat,"+
            "d.frozen_at,d.target_open_time,d.hit,d.settled_at,p.lane,p.decision_t,p.commitment,x.reason,"+
            "m.input_through,m.checkpoint_hash,m.state_hash,m.source_hash,m.source_generation,m.frozen_at,m.deadline_at,m.probability_table,"+
            "i.input_through,i.numerical_abi,i.payload_hash,i.source_hash,i.source_generation,i.frozen_at,i.deadline_at,i.preference_table,"+
            "p.legacy_checkpoint,p.legacy_state,p.legacy_source,p.legacy_generation,p.legacy_preferences"+
            " FROM su2_live_decision d LEFT JOIN "+RECEIPT+" p ON p.policy_hash=d.genome_key AND p.target_ordinal=d.sequence_ordinal"+
            " LEFT JOIN "+CONFLICT+" x ON x.policy_hash=d.genome_key AND x.target_ordinal=d.sequence_ordinal"+
            " LEFT JOIN r26_frozen m ON m.policy_hash=d.genome_key AND m.target_ordinal=d.sequence_ordinal"+
            " LEFT JOIN r26_incumbent_frozen i ON p.lane='INCUMBENT' AND i.target_ordinal=d.sequence_ordinal"+
            " WHERE d.genome_key=? AND d.sequence_ordinal";
    private static boolean number(Cursor c,int i){
        return c.getType(i)==Cursor.FIELD_TYPE_FLOAT||c.getType(i)==Cursor.FIELD_TYPE_INTEGER;
    }
    private static boolean integers(Cursor c,int... fields){
        for(int i:fields)if(c.getType(i)!=Cursor.FIELD_TYPE_INTEGER)return false;
        return true;
    }
    static final class Fact {
        final Prediction prediction;
        final String commitment,reason;
        final long frozen,settled;
        final boolean pending,hit;
        final float[][] table;
        Fact(Cursor c){
            String lane=c.getString(11);boolean legacy=LEGACY.equals(lane);
            int i=INCUMBENT.equals(lane)?23:15;
            frozen=c.getLong(7);settled=c.isNull(10)?0:c.getLong(10);
            pending=c.isNull(9);hit=c.getInt(9)==1;commitment=c.getString(13);
            var d=new ModelLiveSU2.Decision(c.getLong(12),c.getInt(2),c.getInt(3),c.getLong(4)==1,c.getDouble(5),
                    c.isNull(6)?Double.NaN:c.getDouble(6));
            long seq=c.getLong(1);
            prediction=new Prediction(lane,c.getString(0),seq,legacy?seq-1:c.getLong(i),
                    c.getString(legacy?31:i+1),c.getString(legacy?32:i+2),c.getString(legacy?33:i+3),
                    c.getLong(legacy?34:i+4),c.getLong(8),d,c.getBlob(legacy?35:i+7));
            String problem=null;float[][] original=null;
            if(!c.isNull(14))problem="ORIGINAL_CONFLICT";
            else if(commitment==null)problem="MISSING_ORIGINAL";
            else if(!integers(c,1,2,3,4,7,8,12)||c.getLong(2)!=d.position||c.getLong(3)!=d.mask
                    ||c.getLong(4)<0||c.getLong(4)>1||!number(c,5)||(!c.isNull(6)&&!number(c,6)))problem="INVALID_DECISION_TYPES";
            else if(!(legacy?integers(c,34):integers(c,i,i+4,i+5,i+6)&&c.getLong(i+5)==frozen&&c.getLong(i+6)==prediction.deadline)
                    ||!LIVE.equals(lane)&&!c.isNull(15))problem="UNPAIRED_FORECAST";
            else if(frozen<=0||frozen>=prediction.deadline||!prediction.complete()
                    ||!commitment.equals(prediction.seal(frozen)))problem="ORIGINAL_MISMATCH";
            else if(pending?!c.isNull(10):!integers(c,9,10)||c.getLong(9)<0||c.getLong(9)>1||settled<prediction.deadline)
                problem="INVALID_SETTLEMENT";
            else try{original=prediction.table();}catch(IOException invalid){problem="INVALID_TABLE";}
            reason=problem==null&&d.act&&!probability(d.phat)?"MISSING_ACT_PROBABILITY":problem;
            table=original;
        }
        int state(){
            if(pending)return 1;
            if(reason!=null)return 0;
            return prediction.action.act?3:2;
        }
        boolean live(long now,long generation){
            return reason==null&&pending&&prediction.generation==generation&&frozen<=now&&prediction.deadline>now
                    &&prediction.deadline-frozen>=LiveShadowsR27.FREEZE_MARGIN_MS;
        }
        double display(CertificateSU2.Authority a){
            var d=prediction.action;
            if(a==null||!prediction.policy.equals(a.genome)||reason!=null||!pending||!d.act||!probability(d.phat)
                    ||!Double.isFinite(a.a)||!Double.isFinite(a.b)||a.issued>frozen||a.expires<=frozen)return Double.NaN;
            double shown=new SelectiveCalibrationSU2.Platt(a.a,a.b).apply(EvidenceBlockR26.quantized(d.phat));
            return Double.isFinite(shown)&&shown>0&&shown<1?shown:Double.NaN;
        }
        boolean matches(CertificateSU2.Authority a,String proof,double shown,int position,int mask){
            return proof!=null&&proof.equals(calibration(a))&&Double.isFinite(shown)&&Double.compare(display(a),shown)==0
                    &&prediction.action.position==position&&prediction.action.mask==mask;
        }
        String calibration(CertificateSU2.Authority a){
            double shown=display(a);
            if(!Double.isFinite(shown))return null;
            return HashingSU1.fields("SU2_PLATT_R24_1",commitment,a.certificate,a.program,key(a.a),key(a.b),
                    Long.toString(a.issued),Long.toString(a.expires),key(prediction.action.phat),
                    key(EvidenceBlockR26.quantized(prediction.action.phat)),key(shown));
        }
    }
    static Fact read(SQLiteDatabase db,String policy,long seq){
        try(Cursor c=db.rawQuery(SQL+"=?",new String[]{policy,String.valueOf(seq)})){return c.moveToFirst()?new Fact(c):null;}
    }

    static int commit(SQLiteDatabase db,Prediction p,long now){
        ModelStoreSU2.writer(db);
        if(now<=0||now>=p.deadline)return 0;
        if(!p.complete())return conflict(db,p.policy,p.target,"INVALID_FORECAST","",now);
        Fact prior=read(db,p.policy,p.target);
        if(prior!=null){
            // A retry has a different wall clock. Only the first pair owns
            // its immutable freeze instant, which must match in both rows.
            if(prior.frozen<=now&&prior.table!=null&&p.seal(prior.frozen).equals(prior.commitment))return 0;
            return conflict(db,p.policy,p.target,"DECISION_OR_SURFACE_CONFLICT",p.seal(now),now);
        }
        String[] args={p.policy,String.valueOf(p.target)};
        if(ModelStoreSU2.exists(db,"SELECT 1 FROM r26_frozen WHERE policy_hash=? AND target_ordinal=?",args)
                ||ModelStoreSU2.exists(db,"SELECT 1 FROM "+RECEIPT+" WHERE policy_hash=? AND target_ordinal=?",args)
                ||ModelStoreSU2.exists(db,"SELECT 1 FROM "+CONFLICT+" WHERE policy_hash=? AND target_ordinal=?",args)
                ||INCUMBENT.equals(p.lane)&&ModelStoreSU2.exists(db,
                        "SELECT 1 FROM r26_incumbent_frozen WHERE target_ordinal=?",args[1]))
            return conflict(db,p.policy,p.target,"UNPAIRED_ORIGINAL",p.seal(now),now);
        try{p.table();}catch(IOException malformed){return conflict(db,p.policy,p.target,"INVALID_TABLE",p.seal(now),now);}
        if(LIVE.equals(p.lane))
            db.execSQL("INSERT INTO r26_frozen VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{p.policy,p.target,p.through,
                    p.checkpoint,p.state,p.source,p.generation,now,p.deadline,p.table});
        else if(INCUMBENT.equals(p.lane))
            db.execSQL("INSERT INTO r26_incumbent_frozen VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{p.target,p.through,
                    p.source,p.generation,p.checkpoint,now,p.deadline,p.table,p.state});
        if(!ModelStoreSU2.insertDecisionOnceR24(db,p.policy,p.target,p.action,now,p.deadline))
            throw new IllegalStateException("R24_SU2_DECISION_WRITE");
        boolean legacy=LEGACY.equals(p.lane);
        String seal=p.seal(now);
        db.execSQL("INSERT INTO "+RECEIPT+" VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{
                p.policy,p.target,p.lane,p.action.t,seal,legacy?p.checkpoint:null,legacy?p.state:null,
                legacy?p.source:null,legacy?p.generation:null,legacy?p.table:null});
        Fact saved=read(db,p.policy,p.target);
        if(saved==null||!saved.pending||!seal.equals(saved.commitment)||saved.table==null||saved.frozen!=now)
            throw new IllegalStateException("R24_SU2_PAIR_READBACK");
        return saved.reason==null?1:0;
    }
    private static int conflict(SQLiteDatabase db,String policy,long seq,String reason,String attempted,long now){
        db.execSQL("INSERT OR IGNORE INTO "+CONFLICT+" VALUES(?,?,?,?,?)",new Object[]{policy,seq,attempted,reason,now});
        return 0;
    }
    static boolean unchanged(Fact before,Fact after){
        if(before==null||after==null)return before==after;
        return Objects.equals(before.commitment,after.commitment)&&Objects.equals(before.reason,after.reason)
                &&before.pending==after.pending&&before.hit==after.hit&&before.settled==after.settled&&before.frozen==after.frozen;
    }
    static boolean replay(Fact original,ModelLiveSU2.Decision decision,String checkpoint,String state,long input){
        if(original==null)return false;
        Prediction p=original.prediction;
        return original.reason==null&&p.sameDecision(decision)&&p.through==input&&p.checkpoint.equals(checkpoint)
                &&p.state.equals(state);
    }
    static void retire(SQLiteDatabase db,long before){
        for(String table:new String[]{RECEIPT,CONFLICT}){
            db.execSQL("DELETE FROM "+table+" WHERE (target_ordinal,policy_hash) IN ("+
                    "SELECT p.target_ordinal,p.policy_hash FROM "+table+" p WHERE p.target_ordinal<? AND NOT EXISTS("+
                    "SELECT 1 FROM su2_live_decision d WHERE d.genome_key=p.policy_hash AND d.sequence_ordinal=p.target_ordinal)"+
                    " ORDER BY p.target_ordinal,p.policy_hash LIMIT 512)",new Object[]{before});
        }
    }
}
