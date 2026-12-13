package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

/** One immutable SELECT receipt per evaluated network, published with the original CAS.
 * The numerical source is the session, never a chart cache or a summary from another run. */
final class RankLedgerR24 {
    private RankLedgerR24(){}
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS r24_rank_validation("
                +"namespace TEXT NOT NULL,sequence INTEGER NOT NULL CHECK(sequence>=0),"
                +"protocol TEXT NOT NULL,role TEXT NOT NULL,checkpoint TEXT NOT NULL UNIQUE,"
                +"body TEXT NOT NULL,sha TEXT NOT NULL,committed_at INTEGER NOT NULL,"
                +"PRIMARY KEY(namespace,sequence))");
        for(String cmd:new String[]{"UPDATE","DELETE"})
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_rank_validation_no_"+cmd+" BEFORE "+cmd
                +" ON r24_rank_validation BEGIN SELECT RAISE(ABORT,'R24_RANK_IMMUTABLE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_rank_validation_no_replace BEFORE INSERT ON r24_rank_validation "
                +"WHEN EXISTS(SELECT 1 FROM r24_rank_validation WHERE "
                +"(namespace=NEW.namespace AND sequence=NEW.sequence) OR checkpoint=NEW.checkpoint) "
                +"BEGIN SELECT RAISE(ABORT,'R24_RANK_DUPLICATE'); END");
    }
    static void append(ResearchWriteQueueR27.Batch batch,AtomNetSessionR30 s,String checkpoint,long now){
        RankSelectionR24 r=s.ranking;
        if(r==null||r.receipt==null)return;
        if(r.lastSequence!=s.trainer.nextEpochReceipt-1||!r.last.equals(r.receipt))
            throw new IllegalStateException("R24_RANK_RECEIPT_GENERATION");
        final String ns=s.datasetHash,body=r.receipt,hash=StatsR27.sha256(body);
        final int sequence=r.lastSequence;
        batch.add("INSERT INTO r24_rank_validation VALUES(?,?,?,?,?,?,?,?)",ns,sequence,s.protocolR24(),
                SplitR27.SELECT,HashingSU1.sha(checkpoint),body,hash,now);
        batch.guardAfter(db->verify(db,ns,sequence,checkpoint,body)?0:-1);
    }
    static void restore(SQLiteDatabase db,AtomNetSessionR30 s){
        RankSelectionR24 r=s.ranking;
        if(r!=null&&r.lastSequence>=0&&!verify(db,s.datasetHash,r.lastSequence,null,r.last))
            throw new IllegalStateException("R24_RANK_RECEIPT_MISMATCH");
    }
    static boolean verify(SQLiteDatabase db,String ns,int sequence,String checkpoint,String body){
        try(Cursor c=db.rawQuery("SELECT protocol,role,checkpoint,body,sha,committed_at FROM r24_rank_validation "
                +"WHERE namespace=? AND sequence=?",new String[]{ns,Integer.toString(sequence)})){
            if(!c.moveToFirst()||!RankSelectionR24.PROTOCOL.equals(c.getString(0))||!SplitR27.SELECT.equals(c.getString(1))
                    ||c.getString(2)==null||!c.getString(2).matches("[0-9a-f]{64}")
                    ||checkpoint!=null&&!checkpoint.equals(c.getString(2))
                    ||!body.equals(c.getString(3))||!StatsR27.sha256(body).equals(c.getString(4))||c.getLong(5)<=0)return false;
            return !c.moveToNext();
        }
    }
}
