package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.Locale;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class R344B04RealtimeNativeTest {
    private static final String TASKS = DbHelper.TABLE_R36_SETTLEMENT_TASK;
    private static final String SHADOWS = DbHelper.TABLE_R35_SHADOW_OBSERVATION;

    private static Models.Draw draw(int index, long at) {
        Models.Draw draw = new Models.Draw();
        draw.issue = String.format(Locale.ROOT, "20261201%04d", index);
        draw.openTime = at;
        draw.fetchTime = at + 1;
        draw.sourceLine = "R344_ENGINEERING_MONITORED_DRAW";
        for (int i=0; i<10; i++) draw.numbers[i]=(i+index)%10+1;
        return draw;
    }

    private static String scalar(SQLiteDatabase db, String sql, String issue) {
        try (Cursor c=db.rawQuery(sql, new String[]{issue})) {
            return c.moveToFirst() ? c.getString(0) : "";
        }
    }

    private static void freezeFixture(SQLiteDatabase db, Models.Draw draw, String previous, long at) {
        String hash = V51ChecksumEngine.sha256("engineering frozen input|" + draw.issue + "|" + at);
        db.execSQL("INSERT INTO "+SHADOWS+"(target_issue,game_code,base_issue,position,n1,n2,n3,selected_hit_p,"
                        +"lane,decision_action,reject_code,bundle_hash,contract_hash,authorization_hash,record_hash,"
                        +"created_at,commit_at,history_hash,history_max_issue,snapshot_hash,action_space_hash)"
                        +" VALUES(?,?,?,1,1,2,3,0.3,'SHADOW','NO_BET','ENGINEERING',?,?,?,?,?,?,?,?,?,?)",
                new Object[]{draw.issue,ReleaseManifestR926.GAME_CODE,previous,hash,hash,hash,hash,at,at,hash,previous,hash,hash});
    }

    private static void taskFixture(SQLiteDatabase db, Models.Draw draw, String lane) {
        db.execSQL("INSERT INTO "+TASKS+"(target_issue,draw_issue,status,created_at,updated_at,draw_hash,"
                        +"task_class,source,attempts,lease_generation) VALUES(?,?,'PENDING',1,1,?,?,'ENGINEERING',5,7)",
                new Object[]{draw.issue,draw.issue,DrawHashR36.sha256V2(draw),lane});
    }

    private static int runLane(DbStore store, String lane) {
        if (lane.equals("CURRENT")) return SettlementCoordinatorR815.drainCurrent(store,12);
        if (lane.equals("BACKLOG")) return SettlementCoordinatorR815.drainBacklog(store,12);
        return SettlementCoordinatorR815.drainReadyPredraw(store,12,2500);
    }

    @Test public void currentPreservesOriginalAndSettlesOnce() throws Exception { runDrain("CURRENT",101); }
    @Test public void backlogPreservesOriginalAndSettlesOnce() throws Exception { runDrain("BACKLOG",201); }
    @Test public void readyPreservesOriginalAndSettlesOnce() throws Exception { runDrain("READY",301); }

    private void runDrain(String lane, int first) throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = new DbStore(app);
            try {
                long frozen = System.currentTimeMillis(), opened = frozen + 100;
                Models.Draw missing=draw(first,opened), ready=draw(first+1,opened), held=draw(first+2,opened);
                String taskClass=lane.equals("BACKLOG")?"BACKLOG":"LIVE_RETRY";
                store.coordinatorR36().runAtomicWriteOrThrowF01("R344_DRAIN_FIXTURE_PREOPEN",db -> {
                    for (int i=0;i<3;i++) {
                        Models.Draw current=i==0?missing:i==1?ready:held;
                        freezeFixture(db,current,draw(first+i-1,opened).issue,frozen);
                        taskFixture(db,current,taskClass);
                    }
                    db.execSQL("UPDATE "+TASKS+" SET status='RUNNING',lease_owner='fixture-held',lease_until=?,"
                            +"process_boot_id='independent-active' WHERE target_issue=?",
                            new Object[]{opened+600000,held.issue});
                    return null;
                });
                while (System.currentTimeMillis()<=opened) SystemClock.sleep(10);
                checks.require(store.saveDraw(ready)>0,"The second issue entered through normal draw ingestion");
                SQLiteDatabase db=store.readable();
                String original=scalar(db,"SELECT record_hash FROM "+SHADOWS+" WHERE target_issue=?",missing.issue);
                for (int pass=0;pass<14;pass++) {
                    store.coordinatorR36().runAtomicWriteOrThrowF01("R344_DRAIN_FIXTURE_TICK",tx -> {
                        tx.execSQL("UPDATE "+TASKS+" SET next_attempt_at=0 WHERE target_issue=? AND status='PENDING'",
                                new Object[]{missing.issue});
                        return null;
                    });
                    runLane(store,lane);
                }
                checks.equal("COMPLETED",scalar(db,"SELECT status FROM "+TASKS+" WHERE target_issue=?",ready.issue),
                        "The already-ready issue settled while the first source was absent");
                checks.equal("PENDING|5|7",scalar(db,"SELECT status||'|'||attempts||'|'||lease_generation FROM "+TASKS
                        +" WHERE target_issue=?",missing.issue),"Source absence preserved the original retry allowance");
                checks.equal("RUNNING|fixture-held|7",scalar(db,"SELECT status||'|'||lease_owner||'|'||lease_generation FROM "
                        +TASKS+" WHERE target_issue=?",held.issue),"The active independent owner retained its lease");
                checks.require(store.saveDraw(missing)>0,"The exact original became durable through normal draw ingestion");
                SystemClock.sleep(1050L);
                runLane(store,lane);
                String receipt=scalar(db,"SELECT settlement_hash FROM "+TASKS+" WHERE status='COMPLETED' AND target_issue=?",missing.issue);
                checks.require(receipt.matches("[0-9a-f]{64}"),"The recovered issue has an exact terminal hash");
                runLane(store,lane);
                checks.equal(receipt,scalar(db,"SELECT settlement_hash FROM "+TASKS+" WHERE target_issue=?",missing.issue),
                        "Redelivery reused the terminal original");
                checks.equal(original,scalar(db,"SELECT record_hash FROM "+SHADOWS+" WHERE target_issue=?",missing.issue),
                        "Recovery retained the original predraw");
                checks.equal("1",scalar(db,"SELECT count(*) FROM "+DbHelper.TABLE_R35_OOS_LABEL+" WHERE target_issue=?",missing.issue),
                        "Exactly one label persisted");
                checks.database("ENGINEERING_SYNTHETIC",missing.issue,opened,RuntimeObservationScopeR341.databaseIdentity(db));
                checks.record("lane",lane);
                checks.record("missedInputPasses",14);
                checks.record("terminal",receipt);
                checks.record("frozen",original);
            } finally { store.close(); }
        });
    }
}
