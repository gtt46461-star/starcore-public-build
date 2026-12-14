package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

/** Durable H_CONFIRM reservations on the existing research writer. */
public final class ConfirmReadStoreR30 {
    private ConfirmReadStoreR30() {}

    static final String BLOCK_INDEX="CREATE INDEX IF NOT EXISTS r30_confirm_block_r24 ON r30_confirm_read(block_id,control,policy_hash)";
    static final String LIMIT_REACHED="R30_CONFIRM_BUDGET_EXHAUSTED";

    // The permanent control exemption belongs only to the two identities
    // constructed by FrozenConfirmationR30.Policy, never to a caller-supplied bit.
    static boolean controlKey(String id){
        if(id==null||id.length()>160)return false;
        String[] p=id.split(":",-1);
        if(p.length!=4||!("CONTROL_I00".equals(p[0])||"CONTROL_NULL".equals(p[0]))
                ||p[1].length()!=64)return false;
        for(int i=0;i<64;i++){
            char c=p[1].charAt(i);
            if(!(c>='0'&&c<='9'||c>='a'&&c<='f'))return false;
        }
        try{
            long seed=Long.parseLong(p[2]);double tau=Double.parseDouble(p[3]);
            return ("CONTROL_NULL".equals(p[0])||seed==0L)&&Long.toString(seed).equals(p[2])
                    &&tau>0&&Double.isFinite(tau)&&Double.toHexString(tau).equals(p[3]);
        }catch(NumberFormatException bad){return false;}
    }

    /** No stale in-memory counter authorizes a new look. Hold only distinct
     * paid identities, rejecting the first excess identity before returning.
     * The old table did not carry the dataset or the control role. */
    static void requireCapacity(SQLiteDatabase db,HoldoutLedgerR27.ConfirmRead read){
        if(!db.inTransaction())throw new IllegalStateException("R24_CONFIRM_WRITER_REQUIRED");
        if(read.control!=controlKey(read.policyHash)||(!read.control&&read.policyHash.startsWith("CONTROL_")))
            throw new IllegalStateException("R30_CONFIRM_EXPERIMENT_IDENTITY");
        String block=Long.toString(read.block);
        java.util.Set<String> paid=new java.util.HashSet<>();
        try(Cursor c=db.rawQuery("SELECT policy_hash,0 FROM r27_holdout_exposure WHERE block_id=?"
                +" UNION ALL SELECT DISTINCT policy_hash,control FROM r30_confirm_read WHERE block_id=?",
                new String[]{block,block})){
            while(c.moveToNext()){
                String policy=c.getString(0);
                if(c.getLong(1)==1L&&controlKey(policy))continue;
                paid.add(policy);
                if(paid.size()>HoldoutLedgerR27.MAX_DISTINCT_LOOKS)throw new IllegalStateException(LIMIT_REACHED);
            }
        }
        if(!read.control&&!paid.contains(read.policyHash)&&paid.size()>=HoldoutLedgerR27.MAX_DISTINCT_LOOKS)
            throw new IllegalStateException(LIMIT_REACHED);
    }

    /** Reattach all committed reservations after a process restart, including pre-R30 exposures of unknown dataset. */
    public static void restore(SQLiteDatabase db, HoldoutLedgerR27 ledger) {
        restorePages(db,ledger,true);
        restorePages(db,ledger,false);
    }
    // Match the old scan including imported nonpositive rowids. Capture
    // a ceiling inside each first query. A concurrent ticket beyond that
    // ceiling is still rechecked by the original writer before admission.
    private static void restorePages(SQLiteDatabase db,HoldoutLedgerR27 ledger,boolean reservations){
        String table=reservations?"r30_confirm_read":"r27_holdout_exposure";
        String columns=reservations?"policy_hash,dataset_hash,block_id,range_from,range_to,read_at,control":"policy_hash,block_id";
        boolean first=true;
        long last=0,ceiling=0;
        for(;;){
            CooperativeContinuationR26.phase(reservations?"R24_CONFIRM_READ_RESTORE":"R24_EXPOSURE_RESTORE");
            CooperativeContinuationR26.poll();
            String sql="SELECT rowid,"+(first?"(SELECT max(rowid) FROM "+table+")":"0")+","+columns+" FROM "+table+
                    (first?"":" WHERE rowid>? AND rowid<=?")+" ORDER BY rowid LIMIT 64";
            String[] args=first?null:new String[]{""+last,""+ceiling};
            int n=0;
            try(Cursor c=db.rawQuery(sql,args)){
                while(c.moveToNext()){
                    if((n++&7)==0)CooperativeContinuationR26.poll();
                    if(first){ceiling=c.getLong(1);first=false;}
                    else if(c.getLong(0)<=last)throw new IllegalStateException("R24_READ_LEDGER_ORDER");
                    last=c.getLong(0);
                    if(reservations)ledger.restoreConfirm(c.getString(2),c.getString(3),c.getLong(4),c.getInt(5),c.getInt(6),
                            c.getLong(7),c.getLong(8)==1&&controlKey(c.getString(2)));
                    else ledger.restoreLegacyExposure(c.getString(2),c.getLong(3));
                }
            }
            if(first||last>=ceiling)return;
            if(n!=64)throw new IllegalStateException("R24_READ_LEDGER_CHANGED");
        }
    }

    /** Bind the current research worker. Reservation commits before confirm() returns and therefore before replay. */
    public static void bind(ResearchPoolR27.Worker worker, HoldoutLedgerR27 ledger) {
        ledger.setConfirmPersistence(read -> {
            try { RuntimeR27.submit(worker, "CONFIRM_READ", reservation(read)); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException("R30_CONFIRM_RESERVATION_INTERRUPTED", e); }
        });
    }

    static ResearchWriteQueueR27.Batch reservation(HoldoutLedgerR27.ConfirmRead read) {
        ResearchWriteQueueR27.Batch batch = new ResearchWriteQueueR27.Batch();
        batch.guardBefore(db -> {
            String[] exact = {read.policyHash, read.datasetHash, Long.toString(read.block)};
            try (Cursor c = db.rawQuery("SELECT 1 FROM r30_confirm_read WHERE policy_hash=? AND dataset_hash=? AND block_id=?", exact)) {
                if (c.moveToFirst()) throw reused(read);
            }
            String[] legacy = {read.policyHash, Long.toString(read.block)};
            try (Cursor c = db.rawQuery("SELECT 1 FROM r27_holdout_exposure e WHERE e.policy_hash=? AND e.block_id=?", legacy)) {
                if (c.moveToFirst()) throw reused(read);
            }
            requireCapacity(db,read);
            return 0;
        });
        batch.add("INSERT INTO r30_confirm_read(policy_hash,dataset_hash,block_id,range_from,range_to,read_at,control) VALUES(?,?,?,?,?,?,?)",
                read.policyHash, read.datasetHash, read.block, read.from, read.to, read.readAt, read.control ? 1 : 0);
        batch.guardAfter(db->{
            try(Cursor c=db.rawQuery("SELECT range_from,range_to,read_at,control FROM r30_confirm_read"
                    +" WHERE policy_hash=? AND dataset_hash=? AND block_id=?",
                    new String[]{read.policyHash,read.datasetHash,Long.toString(read.block)})){
                if(!c.moveToFirst()||c.getLong(0)!=read.from||c.getLong(1)!=read.to
                        ||c.getLong(2)!=read.readAt||c.getLong(3)!=(read.control?1:0))
                    throw new IllegalStateException("R24_CONFIRM_READBACK_CONFLICT");
            }
            return 0;
        });
        return batch;
    }

    static boolean committed(SQLiteDatabase db,FrozenConfirmationR30.Task task,
            FrozenConfirmationR30.Policy policy,long recorded){
        if(policy.control!=controlKey(policy.experimentId)||recorded<=0)return false;
        try(Cursor c=db.rawQuery("SELECT range_from,range_to,read_at,control FROM r30_confirm_read"
                +" WHERE policy_hash=? AND dataset_hash=? AND block_id=?",
                new String[]{policy.experimentId,policy.evaluationDatasetHash,Long.toString(task.block)})){
            return c.moveToFirst()&&c.getLong(0)==task.from&&c.getLong(1)==task.to
                    &&c.getLong(2)>0&&c.getLong(2)<=recorded&&c.getLong(3)==(policy.control?1:0);
        }
    }
    private static IllegalStateException reused(HoldoutLedgerR27.ConfirmRead read) {
        return new IllegalStateException(HoldoutLedgerR27.CONFIRM_REUSED + ":" + read.policyHash + "@" + read.block);
    }
}
