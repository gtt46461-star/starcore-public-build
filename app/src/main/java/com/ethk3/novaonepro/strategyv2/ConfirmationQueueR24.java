package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

/** The confirmation result is permanent. Scheduling state belongs to the original row. */
final class ConfirmationQueueR24 {
    private ConfirmationQueueR24() {}
    static final int PAGE=4;
    static final long RETRY_MS=60_000L;
    static final String TABLE="r30_frozen_confirm";
    static final String[][] WAIT_COLUMNS={
            {"dependency_kind","TEXT NOT NULL DEFAULT ''"},
            {"dependency_version","TEXT NOT NULL DEFAULT ''"},
            {"registration_after","INTEGER NOT NULL DEFAULT 0"},
            {"first_wait_at","INTEGER NOT NULL DEFAULT 0"},
            {"waiting_packet_hash","TEXT NOT NULL DEFAULT ''"}
    };
    static final String PENDING="state='DONE' AND verified=1 AND registered_at=0 AND registration_state='PENDING'";
    private static final String INDEX="CREATE INDEX IF NOT EXISTS r24_confirm_eligible ON "+TABLE
            +"(created_at,task_key,registration_after,dependency_kind,dependency_version) WHERE "+PENDING;

    static void ensure(SQLiteDatabase db) {
        if(!db.inTransaction())throw new IllegalStateException("R24_REGISTRATION_SCHEMA_WRITER");
        for(String[] column:WAIT_COLUMNS) SchemaR27.column(db,TABLE,column[0],column[1]);
        db.execSQL(INDEX);
        RegistrationProofR24.ensure(db);
        LateSegmentR24.ensure(db);
        SuccessorR24.ensure(db);
        ControlRegistryR24.ensure(db);
        LineageLedgerR24.ensure(db);
        com.ethk3.novaonepro.PromotionBookR35.ensure(db);
    }

    static String dependency(ModelSurfaceProviderR30.FrozenModelRef model) {
        return model==null?"":HashingSU1.fields("R24_FUTURE_PUBLICATION",model.modelHash,model.weightsHash,
                Long.toString(model.trainedThroughOrdinal),Long.toString(model.availableAt),AtomNetSessionR30.ABI);
    }

    static FrozenConfirmationR30.Task next(SQLiteDatabase ro,long now,String available) {
        // Filter before LIMIT. A released dependency wakes immediately, without
        // revisiting confirmation labels or restarting a completed comparison.
        try(Cursor c=ro.rawQuery("SELECT "+FrozenConfirmationStoreR30.PACKET_COLUMNS+",waiting_packet_hash FROM "
                +TABLE+" WHERE "+PENDING+" AND (registration_after<=CAST(? AS INTEGER) OR"
                +" (dependency_kind='AWAIT_MODEL' AND ?<>'' AND dependency_version=''))"
                +" ORDER BY created_at,task_key LIMIT 1",new String[]{Long.toString(now),available})){
            if(!c.moveToFirst())return null;
            FrozenConfirmationR30.Task task=FrozenConfirmationStoreR30.exactPacket(c);
            if(!task.json().equals(c.getString(5))||(!c.getString(6).isEmpty()
                    &&!StatsR27.sha256(c.getString(5)).equals(c.getString(6))))
                throw new FrozenConfirmationStoreR30.InvalidPacket(task.key,c.getString(5),"R24_PENDING_PACKET_CHANGED");
            return task;
        }
    }

    static ResearchWriteQueueR27.Batch block(String key,String packet,String state){
        return new ResearchWriteQueueR27.Batch().add("UPDATE "+TABLE+" SET registration_state=?"
                +" WHERE task_key=? AND packet_json=? AND "+PENDING,state,key,packet);
    }

    static ResearchWriteQueueR27.Batch waitControl(FrozenConfirmationR30.Task task,long at){
        return new ResearchWriteQueueR27.Batch().add("UPDATE "+TABLE+
                " SET dependency_kind='AWAIT_CONTROL_ORIGINALS',registration_after=?,"+
                "first_wait_at=CASE WHEN first_wait_at=0 THEN ? ELSE first_wait_at END,waiting_packet_hash=? "+
                "WHERE task_key=? AND packet_json=? AND "+PENDING,at+RETRY_MS,at,StatsR27.sha256(task.json()),task.key,task.json());
    }

    static ResearchWriteQueueR27.Batch defer(FrozenConfirmationR30.Task task,String dependency,long now) {
        String packet=task.json(),hash=StatsR27.sha256(packet);
        return new ResearchWriteQueueR27.Batch().add("UPDATE "+TABLE
                +" SET dependency_kind=CASE WHEN dependency_version='' AND ?='' THEN 'AWAIT_MODEL' ELSE 'BOUND_MODEL' END,"
                +"dependency_version=CASE WHEN dependency_version='' THEN ? ELSE dependency_version END,"
                +"registration_after=?,first_wait_at=CASE WHEN first_wait_at=0 THEN ? ELSE first_wait_at END,"
                +"waiting_packet_hash=? WHERE task_key=? AND packet_json=? AND policy_hash=? AND dataset_hash=? AND "
                +PENDING+" AND (waiting_packet_hash='' OR waiting_packet_hash=?)",
                dependency,dependency,now+RETRY_MS,now,hash,task.key,packet,task.champion.policyHash,task.datasetHash,hash);
    }
}
