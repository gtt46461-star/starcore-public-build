package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.ArrayList;
import java.util.List;

/** Optional work under the existing predraw owner. No learner, proposal or certificate is required. */
public final class RegimeSourceR24 {
    private RegimeSourceR24(){}
    public static String capture(DbStore store,String target,long end,long closes){
        if(!available(end,closes))return "WAIT_OWNER_OR_DEADLINE";
        int present=0;
        try(Cursor c=store.readable().rawQuery("SELECT position FROM research_matrix_regime5_cp12 "
                +"WHERE target_issue=? AND policy_hash=? AND captured_at>0 AND captured_at<?",
                new String[]{target,AtomRegimePolicyCP12.POLICY_HASH,Long.toString(closes)})){
            while(c.moveToNext())present|=1<<(c.getInt(0)-1);
        }
        if(present==1023)return "ALREADY_FROZEN_10";
        PITSnapshotContractR952 pit=PITSnapshotContractR952.capture(store,target,100);
        if(pit.history.size()<100)return "WAIT_100_CONTIGUOUS";
        long observed=System.currentTimeMillis();
        if(observed>=closes)return "DEADLINE_NO_BACKFILL";
        for(Models.Draw d:pit.history)if(d.openTime<=0||d.openTime>observed||d.fetchTime>observed)
            return "WAIT_SOURCE_VISIBILITY";
        List<AtomRegimePolicyCP12.Receipt> batch=new ArrayList<>();
        for(int p=1;p<=10;p++){
            if((present&(1<<(p-1)))!=0)continue;
            if(!available(end,closes))break;
            batch.add(AtomRegimePolicyCP12.prepare(pit,p,observed));
        }
        if(batch.isEmpty()||!canFinish(end,closes))return "WAIT_OWNER_OR_DEADLINE";
        int committed=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_MATRIX_REGIME5",db->{
            if(!canFinish(end,closes))return 0;
            verifySources(db,pit,observed);
            for(AtomRegimePolicyCP12.Receipt receipt:batch)AtomRegimePolicyCP12.commit(db,receipt);
            if(!canFinish(end,closes))throw new IllegalStateException("REGIME5_DEADLINE_NO_BACKFILL");
            return batch.size();
        });
        return "FROZEN_"+(Integer.bitCount(present)+committed)+"_OF_10";
    }
    private static boolean canFinish(long end,long closes){
        return TimeSourceR811.monoNowMs()<end&&System.currentTimeMillis()<closes
                &&ResearchWorkBudgetR927.remainingMs()>0&&!RealtimePressureGateR811.hasActiveCriticalWork()
                &&!SettlementExecutionGateR819.isActive()&&!Thread.currentThread().isInterrupted();
    }
    private static boolean available(long end,long closes){
        return canFinish(end-35,closes-35)&&ResearchWorkBudgetR927.remainingMs()>35;
    }
    /** Compare the bounded original rows inside the writer. All vector computation was done before it. */
    static void verifySources(SQLiteDatabase db,PITSnapshotContractR952 pit,long at){
        if(!db.inTransaction()||pit.history.size()!=100)throw new IllegalArgumentException("REGIME5_WRITER_SCOPE");
        try(Cursor c=db.rawQuery("SELECT issue,open_time,fetch_time,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 FROM "
                +DbHelper.TABLE_DRAWS+" WHERE dirty=0 AND issue<? ORDER BY issue DESC LIMIT 100",
                new String[]{pit.targetIssue})){
            for(Models.Draw d:pit.history){
                if(!c.moveToNext()||!d.issue.equals(c.getString(0))||d.openTime!=c.getLong(1)
                        ||d.fetchTime!=c.getLong(2)||d.fetchTime>at||d.openTime<=0||d.openTime>at)
                    throw new IllegalStateException("REGIME5_HISTORY_CHANGED");
                for(int pos=1;pos<=10;pos++)if(c.getInt(pos+2)!=d.getNumberAtPosition(pos))
                    throw new IllegalStateException("REGIME5_DIGIT_CHANGED");
            }
        }
    }
}
