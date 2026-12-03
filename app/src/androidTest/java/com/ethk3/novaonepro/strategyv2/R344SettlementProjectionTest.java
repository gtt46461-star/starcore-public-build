package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.DbHelper;
import com.ethk3.novaonepro.ResearchMainlineContributionAuditR922;
import com.ethk3.novaonepro.V51ChecksumEngine;
import com.ethk3.novaonepro.V51Repository;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class R344SettlementProjectionTest {
    private static final String EXPERIMENT = "fixture-experiment";
    private static final String POLICY = MainlineFreezeProofR31.PREFIX + EXPERIMENT;
    private static final String ISSUE = "202611270881";
    private static final String AUTH = "fixture-auth";
    private static final String SHADOW = DbHelper.TABLE_R35_SHADOW_OBSERVATION;
    private static final String TRADE = DbHelper.TABLE_TRADES;
    private static final String SETTLEMENT = DbHelper.TABLE_R36_SETTLEMENT_TASK;

    @Test public void actualSqlAndReadOnlyGraphKeepDistinctSettlementStates() {
        ReplayDatasetR27 rows = ReplayDatasetR27.synthetic(5000, 440, new int[0]);
        EvalContextR27 context = new EvalContextR27(new FeatureCacheR27(rows), SplitR27.of(rows, null), null);
        try (SQLiteDatabase db = SQLiteDatabase.create(null)) {
            prepareRows(db);
            assertState(db, context, "REAL结算", 0, true);
            db.execSQL("UPDATE " + TRADE + " SET settled=0");
            assertState(db, context, "REAL待结算", null, false);
            db.execSQL("UPDATE " + TRADE + " SET settled=1");
            db.execSQL("UPDATE " + SETTLEMENT + " SET settlement_hash='mismatched'");
            assertState(db, context, "REAL结算未验证", null, false);
            db.execSQL("UPDATE " + SETTLEMENT + " SET settlement_hash=?", new Object[]{terminal()});
            db.execSQL("UPDATE draws SET open_time=1000");
            assertState(db, context, "REAL结算未验证", null, false);
            db.execSQL("UPDATE draws SET open_time=2000");
            db.execSQL("UPDATE r30_frozen_confirm SET registration_experiment_id='wrong'");
            assertState(db, context, "REAL缺证", null, false);
            db.execSQL("UPDATE r30_frozen_confirm SET registration_experiment_id=?", new Object[]{EXPERIMENT});
            db.execSQL("UPDATE r974_exact_real_receipt SET authorization_hash='wrong'");
            assertState(db, context, "REAL缺证", null, false);
            db.execSQL("DELETE FROM r974_exact_real_receipt");
            assertState(db, context, "REAL缺证", null, false);
        }
    }

    private static void assertState(SQLiteDatabase db, EvalContextR27 context, String label,
            Object value, boolean terminal) {
        db.execSQL("PRAGMA query_only=ON");
        try {
            Map<String, Object> frame = ResearchObservatoryR30R1.stored("R18", context, db, null);
            assertEquals(true, frame.get("formalReadOnly"));
            Map<?, ?> node = null;
            for (Object raw : ResearchObservatoryR30R1.points(frame)) {
                Map<?, ?> point = (Map<?, ?>) raw;
                if (("1 " + label).equals(point.get("label"))) node = point;
            }
            assertNotNull("Missing exact " + label + " graph node", node);
            assertEquals(value, node.get("value"));
            boolean hasTerminal = ((List<?>) frame.get("edges")).stream().anyMatch(raw ->
                    "EXACT_AUTHORITATIVE_SETTLEMENT_RECEIPT".equals(((Map<?, ?>) raw).get("label")));
            assertEquals(terminal, hasTerminal);
        } finally {
            db.execSQL("PRAGMA query_only=OFF");
        }
    }

    private static String sha(String value) { return V51ChecksumEngine.sha256(value); }

    private static String terminal() {
        String draw = sha("fixture-draw"), result = sha("fixture-label");
        return sha("R36_SETTLEMENT|" + draw + "|" + result + "|"
                + sha("R36_REAL|42|" + draw + "|9|0") + "|COMPLETED");
    }

    private static void prepareRows(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE r974_exact_real_receipt(target_issue,candidate_id,model_hash,certificate_hash,proof_hash,authorization_hash,trade_id,action_hash)");
        db.execSQL("CREATE TABLE " + TRADE + "(_id,target_issue,authorization_id,settled,actual_number,hit,pnl,result,settled_at,settle_time,action,stat_scope,position,n1,n2,n3)");
        db.execSQL("CREATE TABLE " + SHADOW + "(target_issue,authorization_hash,bundle_hash,contract_hash,record_hash,settlement_hash,commit_at,game_code,pre_draw_frozen,decision_action,position,n1,n2,n3)");
        db.execSQL("CREATE TABLE " + V51Repository.AUTH + "(target_issue,authorization_hash,bundle_hash,contract_hash)");
        db.execSQL("CREATE TABLE " + ResearchMainlineContributionAuditR922.TABLE + "(target_issue,candidate_id,rank1_hash,applied)");
        db.execSQL("CREATE TABLE " + SETTLEMENT + "(target_issue,status,draw_hash,settlement_hash)");
        db.execSQL("CREATE TABLE draws(issue,dirty,open_time,first_seen_at)");
        db.execSQL("CREATE TABLE r30r1_proposal(run_id,proposal_id,created_at)");
        db.execSQL("CREATE TABLE r30r1_consume(proposal_id,child_policy_hash)");
        db.execSQL("CREATE TABLE r27_policy(policy_hash,state)");
        db.execSQL("CREATE TABLE r30_frozen_confirm(policy_hash,task_key,state,verified,registration_experiment_id)");
        db.execSQL("CREATE TABLE r27_certificate(policy_hash,status)");
        db.execSQL("CREATE TABLE r27_eprocess(policy_hash,state)");
        db.execSQL("INSERT INTO r974_exact_real_receipt VALUES(?,?,?,?,?,?,42,'rank')",
                new Object[]{ISSUE, POLICY, sha("model"), sha("certificate"), sha("proof"), AUTH});
        db.execSQL("INSERT INTO " + TRADE + " VALUES(42,?,?,1,9,0,-1.0,'LOSS',4000,4000,'BET','REAL_TRADE',1,1,2,3)",
                new Object[]{ISSUE, AUTH});
        db.execSQL("INSERT INTO " + SHADOW + " VALUES(?,?,'bundle','contract','canonical',?,1000,?,1,'BET',1,1,2,3)",
                new Object[]{ISSUE, AUTH, sha("fixture-label"), V51Repository.GAME_CODE});
        db.execSQL("INSERT INTO " + V51Repository.AUTH + " VALUES(?,?,'bundle','contract')", new Object[]{ISSUE, AUTH});
        db.execSQL("INSERT INTO " + ResearchMainlineContributionAuditR922.TABLE + " VALUES(?,?,'rank',1)",
                new Object[]{ISSUE, POLICY});
        db.execSQL("INSERT INTO " + SETTLEMENT + " VALUES(?,'COMPLETED',?,?)",
                new Object[]{ISSUE, sha("fixture-draw"), terminal()});
        db.execSQL("INSERT INTO draws VALUES(?,0,2000,3000)", new Object[]{ISSUE});
        db.execSQL("INSERT INTO r30r1_proposal VALUES('run','proposal',1)");
        db.execSQL("INSERT INTO r30r1_consume VALUES('proposal','child')");
        db.execSQL("INSERT INTO r27_policy VALUES('child','ACTIVE')");
        db.execSQL("INSERT INTO r30_frozen_confirm VALUES('child','confirmation','DONE',1,?)",
                new Object[]{EXPERIMENT});
    }
}
