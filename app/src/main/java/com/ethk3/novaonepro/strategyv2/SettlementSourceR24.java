package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.*;

/**
 * Same-fold timing and content witness. Older blocks are never retrospectively
 * stamped, and a gap is not equivalent to an unresolved settlement. The
 * original evidence owner still decides when a block may be folded.
 */
final class SettlementSourceR24 {
    static final String TABLE="r24_settlement_source";
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(policy TEXT,idx INTEGER,born INTEGER NOT NULL,"
                +"benchmark TEXT NOT NULL,last_ordinal INTEGER NOT NULL,last_settlement INTEGER NOT NULL,"
                +"invalid INTEGER NOT NULL,unknown INTEGER NOT NULL,chain TEXT NOT NULL,state TEXT NOT NULL,"
                +"sealed INTEGER NOT NULL,PRIMARY KEY(policy,idx)) WITHOUT ROWID");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_sealed_source BEFORE UPDATE ON "+TABLE+
                " WHEN OLD.sealed=1 BEGIN SELECT RAISE(ABORT,'R24_SEALED_SOURCE'); END");
    }
    long latest;
    int invalid;
    void observe(int state,long frozen,long deadline,long settled,long now){
        if(state<2)return;
        if(frozen<=0||frozen>=deadline||settled<deadline||settled>now)invalid++;
        latest=Math.max(latest,settled);
    }
    void append(SQLiteDatabase db,String policy,long index,long born,String benchmark,long oldThrough,long through,
                String oldChain,String chain,String state,boolean sealed){
        if(!QualificationCaseR24.installed(db))return;
        boolean resume=oldThrough+1!=born+index*EvidenceAccumulatorR26.BLOCK;
        long unknown=resume?1:0;
        try(Cursor c=db.rawQuery("SELECT born,benchmark,last_ordinal,last_settlement,invalid,unknown,chain,sealed FROM "
                +TABLE+" WHERE policy=? AND idx=?",new String[]{policy,Long.toString(index)})){
            if(c.moveToFirst()){
                require(resume&&c.getLong(0)==born&&c.getString(1).equals(benchmark)&&c.getLong(2)==oldThrough
                        &&oldChain.equals(c.getString(6))&&c.getInt(7)==0,"FOLD_CONFLICT");
                latest=Math.max(latest,c.getLong(3));invalid+=c.getInt(4);unknown=c.getInt(5);
                db.execSQL("DELETE FROM "+TABLE+" WHERE policy=? AND idx=? AND sealed=0",new Object[]{policy,index});
            }
        }
        db.execSQL("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{policy,index,born,benchmark,through,latest,invalid,unknown,chain,state,sealed?1:0});
        // Same retention horizon as the evidence blocks. The case keeps the
        // sealed digest of its full window even after the raw blocks expire.
        if(sealed)db.execSQL("DELETE FROM "+TABLE+" WHERE policy=? AND idx<?",new Object[]{policy,index-120});
    }
    static final class Window {
        long latest;
        int invalid,unknown;
        final String proof;
        Window(SQLiteDatabase db,String policy,String benchmark,long birth,QualificationWindowR26.Window w,
               EvidenceAccumulatorR26.Window original){
            List<Object> witness=new ArrayList<>();
            long from=(w.from-birth)/720;
            int count=original.blockProofs.size();
            if(count!=96||original.blockHashes.size()!=96)throw new IllegalStateException("R24_FOLD_SHAPE");
            int seen=0;
            try(Cursor c=db.rawQuery("SELECT idx,born,benchmark,last_ordinal,last_settlement,invalid,unknown,chain,state"
                    +" FROM "+TABLE+" WHERE policy=? AND idx>=? AND idx<? AND sealed=1 ORDER BY idx",
                    new String[]{policy,Long.toString(from),Long.toString(from+count)})){
                while(c.moveToNext()){
                    int j=Math.toIntExact(c.getLong(0)-from);seen++;
                    boolean valid=birth==c.getLong(1)&&benchmark.equals(c.getString(2))
                            &&c.getLong(3)==w.from+(j+1L)*720-1&&hex(c.getString(7))
                            &&original.blockProofs.get(j).equals(c.getString(8))
                            &&HashingSU1.fields("R26_BLOCK_COMMIT_V1",c.getString(8),c.getString(7))
                                .equals(original.blockHashes.get(j));
                    if(!valid)invalid++;
                    invalid+=c.getInt(5);unknown+=c.getInt(6);
                    latest=Math.max(latest,c.getLong(4));
                    witness.add(Arrays.asList(j,c.getLong(4),c.getInt(5),c.getInt(6),c.getString(7),c.getString(8),valid));
                }
            }
            unknown+=count-seen;
            proof=hash(original.digest,original.blockProofs,witness);
        }
    }
}
