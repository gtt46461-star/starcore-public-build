package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.ResearchEvaluationRunR967;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.ResearchWorkBudgetR927;
import com.ethk3.novaonepro.RuntimeObservationScopeR341;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.V51ChecksumEngine;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class R344EvolutionNativeTest {
    @Test public void durableGraphMutationReachesDirectorWithAnOversizedUnrelatedRoster() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            R342DevelopmentTestCases.independentFamilyRegistration(app);
            DbStore store = new DbStore(app);
            try {
                SQLiteDatabase db = store.readable();
                String parentId;
                CandidateAstR952 parent;
                try (Cursor row = db.rawQuery("SELECT candidate_id,ast FROM r952_candidate"
                        + " WHERE candidate_id LIKE 'CP12-FAMILY-%'", null)) {
                    assertTrue(row.moveToFirst());
                    parentId = row.getString(0);
                    parent = CandidateAstR952.parse(row.getString(1));
                }
                String cutoff = store.getLatestDrawIssue();
                String boundary = TargetIssueResolver.next(cutoff).targetIssue;
                String frozen = awaitFirstFreeze(store, parentId);
                String lifetime = V51ChecksumEngine.sha256("R344 isolated parent lifetime|" + frozen);
                String evidence = V51ChecksumEngine.sha256("R344 independent graph mutation fixture");
                String finding = V51ChecksumEngine.sha256(parentId + "|" + evidence);
                Map<String, Object> input = new TreeMap<>();
                input.put("parent_lifetime", lifetime);
                input.put("parent_id", parentId);
                input.put("parent_hash", parent.structuralHash);
                input.put("secondary_id", "");
                input.put("secondary_hash", "");
                input.put("reason", "R344_ENGINEERING_SUBTREE");
                input.put("new_family", "");
                input.put("train_std_by_node", Collections.emptyMap());
                input.put("experts", Collections.emptyList());
                String json = StrictCanonicalJson.writeContext(input);
                String protocol = V51ChecksumEngine.sha256(json);
                long seed = Long.parseUnsignedLong(protocol.substring(0, 16), 16);
                String action = V51ChecksumEngine.sha256("RESEARCH_ACTION_CP12|" + finding + "|" + protocol + "|" + seed);
                String identity = V51ChecksumEngine.sha256("CP12_ACTION_BOUNDARY|" + action + "|" + cutoff + "|"
                        + boundary + "|" + evidence);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R344_MUTATION_FIXTURE", w -> {
                    // This fixture begins at the output of formal feedback, after the real parent
                    // freeze. Its isolated lifetime identity grants no formal or REAL eligibility.
                    String context = StrictCanonicalJson.writeContext(Collections.singletonMap("fixture", frozen));
                    String contextHash = V51ChecksumEngine.sha256(context);
                    w.execSQL("INSERT INTO research_cp4_frozen_lifetime VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                            new Object[]{lifetime, "algorithm:" + frozen, "R344_ENGINEERING", contextHash, context,
                                    contextHash, context, lifetime, context, boundary, boundary, System.currentTimeMillis()});
                    w.execSQL("INSERT INTO research_finding_v2 VALUES(?,'PK10',?,?,?,'R344_FIXTURE','P2',?,'{}',"
                            + "'Engineering structure probe','Independent fixture','PLANNED',1,1)",
                            new Object[]{finding, lifetime, cutoff, cutoff, evidence});
                    w.execSQL("INSERT INTO research_action_v2(action_id,finding_id,action_type,operator,"
                            + "proposal_json,evidence_hash,seed,parent_hashes_json,protocol_hash,planned_endpoint,alpha_identity,state)"
                            + " VALUES(?,?,'MUTATE','SUBTREE_MUTATION',?,?,?,?,?,360,'','PROPOSED')",
                            new Object[]{action, finding, json, evidence, seed,
                                    StrictCanonicalJson.writeContext(Collections.singletonList(parent.structuralHash)), protocol});
                    w.execSQL("INSERT INTO research_action_input_boundary_cp12 VALUES(?,?,?,?,?,1)",
                            new Object[]{action, cutoff, boundary, evidence, identity});
                    ResearchTaskQueueR967.enqueue(w, "RESEARCH_ACTION", action, cutoff, protocol, protocol, action);
                    w.execSQL("WITH RECURSIVE n(i) AS (VALUES(1) UNION ALL SELECT i+1 FROM n WHERE i<4100)"
                            + " INSERT INTO research_atom_spec_v2 SELECT printf('zz-r344-unrelated-%05d',i),"
                            + " 'FREQUENCY','R344_FIXTURE','{}',?,'SCALAR',1,printf('f%063x',i),'MASK','DISCOVERED' FROM n",
                            new Object[]{parent.position});
                    return 0;
                });
                String astHash, canonical;
                driveUntil(store, "SELECT count(*) FROM research_action_proposal_cp12 WHERE action_id=?", action);
                try (Cursor proposal = db.rawQuery("SELECT ast_hash,ast_json,parent_lifetime_id FROM research_action_proposal_cp12"
                        + " WHERE action_id=?", new String[]{action})) {
                    assertTrue("The original action must durably stage a compiled graph: " + actionState(db, action),
                            proposal.moveToFirst());
                    astHash = proposal.getString(0);
                    canonical = proposal.getString(1);
                    checks.equal(lifetime, proposal.getString(2), "The proposal keeps the original parent lifetime");
                }
                CandidateAstR952 child = CandidateAstR952.parse(canonical);
                checks.equal(astHash, child.structuralHash, "The staged graph hash matches the compiled AST");
                checks.require(!child.semanticHashCP12.equals(parent.semanticHashCP12)
                        && child.graphSpec.nodes.size() == parent.graphSpec.nodes.size() + 1,
                        "A changed operator is present on an existing output path");
                driveUntil(store, "SELECT count(*) FROM research_action_v2 WHERE action_id=? AND state<>'PROPOSED'",
                        action);
                String childId;
                try (Cursor row = db.rawQuery("SELECT a.state,a.last_error,c.candidate_id,c.parent_id,c.ast,c.future_n,c.may_create_real,"
                        + " t.input_hash,t.authority_ref FROM research_action_v2 a LEFT JOIN r952_candidate c ON c.candidate_id=a.child_id"
                        + " LEFT JOIN " + ResearchTaskQueueR967.TABLE + " t ON t.candidate_id=c.candidate_id AND t.kind='TRAIN_CANDIDATE'"
                        + " WHERE a.action_id=?", new String[]{action})) {
                    assertTrue(row.moveToFirst());
                    checks.equal("WAIT_FUTURE", row.getString(0), "Original Director consumes the proposal: " + row.getString(1));
                    childId = row.getString(2);
                    checks.equal(parentId, row.getString(3), "The child retains the original parent");
                    checks.equal(canonical, row.getString(4), "The persisted child is exactly the staged graph");
                    checks.equal(0, row.getInt(5), "Development creates no Future evidence");
                    checks.equal(0, row.getInt(6), "Development grants no REAL authority");
                    checks.require(row.getString(7).matches("[a-f0-9]{64}"), "Actual training input is committed");
                    checks.equal(action, row.getString(8), "Original TRAIN task refers to the consumed action");
                    checks.record("trainingInput", row.getString(7));
                }
                long end = SystemClock.elapsedRealtime() + 120_000L;
                while (SystemClock.elapsedRealtime() < end && !developmentReceipt(db, childId, checks)) {
                    runTrainingSlice(store);
                    SystemClock.sleep(200);
                }
                assertTrue("The compiled child must emit an actual numerical development receipt",
                        developmentReceipt(db, childId, null));
                checks.record("parentAst", parent.structuralHash);
                checks.record("parentFreeze", frozen);
                checks.record("childAst", astHash);
                checks.record("action", action);
                checks.database("ENGINEERING_SYNTHETIC", boundary, store.getDrawByIssue(cutoff).openTime,
                        RuntimeObservationScopeR341.databaseIdentity(db));
            } finally {
                store.close();
            }
        });
    }

    private static String awaitFirstFreeze(DbStore store, String learner) {
        long end = SystemClock.elapsedRealtime() + 120_000L;
        while (SystemClock.elapsedRealtime() < end) {
            runTrainingSlice(store);
            try (Cursor row = store.readable().rawQuery("SELECT f.candidate_id FROM "
                    + ResearchEvaluationRunR967.EVAL + " f JOIN research_development_receipt_v2 d"
                    + " ON d.artifact_hash=f.source_artifact WHERE f.learner_id=?", new String[]{learner})) {
                if (row.moveToFirst()) return row.getString(0);
            }
            SystemClock.sleep(200L);
        }
        throw new AssertionError("The original development owner must freeze the parent before mutation");
    }

    private static void runTrainingSlice(DbStore store) {
        ResearchWorkBudgetR927.Scope scope = ResearchWorkBudgetR927.enter(850);
        try {
            ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store, System.nanoTime() + 850_000_000L);
        } finally {
            ResearchWorkBudgetR927.leave(scope);
        }
    }

    private static void driveUntil(DbStore store, String sql, String action) {
        long end = SystemClock.elapsedRealtime() + 15_000L;
        while (SystemClock.elapsedRealtime() < end
                && DatabaseUtils.longForQuery(store.readable(), sql, new String[]{action}) == 0L) {
            EvolutionControllerR952.drainActionCP12(store, System.nanoTime() + 850_000_000L);
            SystemClock.sleep(100L);
        }
    }

    private static String actionState(SQLiteDatabase db, String action) {
        try (Cursor row = db.rawQuery("SELECT a.state,a.last_error,t.status,t.last_error,t.cursor"
                + " FROM research_action_v2 a JOIN " + ResearchTaskQueueR967.TABLE
                + " t ON t.authority_ref=a.action_id WHERE a.action_id=?", new String[]{action})) {
            if (!row.moveToFirst()) return "ACTION_OR_TASK_MISSING";
            return row.getString(0) + "|" + row.getString(1) + "|" + row.getString(2)
                    + "|" + row.getString(3) + "|" + row.getString(4);
        }
    }

    private static boolean developmentReceipt(SQLiteDatabase db, String child, Field173NativeEvidence.Checks checks)
            throws Exception {
        try (Cursor row = db.rawQuery("SELECT a.numeric_updates,a.validation_sample_n,d.receipt_hash"
                + " FROM r952_artifact a JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash"
                + " WHERE a.candidate_id=? AND a.training_kind='DEVELOPMENT_AST3'", new String[]{child})) {
            if (!row.moveToFirst()) return false;
            assertTrue(row.getInt(0) > 0);
            assertEquals(120, row.getInt(1));
            if (checks != null) {
                checks.record("developmentReceipt", row.getString(2));
                checks.record("numericUpdates", row.getInt(0));
            }
            return true;
        }
    }
}
