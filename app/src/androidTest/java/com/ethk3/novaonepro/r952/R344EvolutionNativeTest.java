package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.R344B05CheckpointNativeTest;
import com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.FrozenCandidateAdapterR958;
import com.ethk3.novaonepro.ResearchEvaluationRunR967;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.SettlementTaskStoreR36;
import com.ethk3.novaonepro.ResearchWorkBudgetR927;
import com.ethk3.novaonepro.RuntimeObservationScopeR341;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.V51ChecksumEngine;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                        DatabaseCoordinator.WriteClass.MIGRATION,"B07_COLD_HEALTH_SCHEMA"),tx -> {
                    RuntimeSchemaR26.ensure(tx);
                    SchemaR27.ensure(tx);
                    return 0;
                });
                String cutoff=store.getLatestDrawIssue(), boundary=TargetIssueResolver.next(cutoff).targetIssue;
                String lifetime=engineeringParentCheckpoint(store,parentId,parent,boundary,checks);
                checks.record("eligibleRoster", populateUnrelatedAtoms(store,parent.position));
                String evidence=V51ChecksumEngine.sha256("R344 independent graph mutation fixture");
                String action=enqueueMutation(store,parentId,parent,lifetime,cutoff,boundary,evidence);
                String protocol;
                try (Cursor row=db.rawQuery("SELECT protocol_hash FROM research_action_v2 WHERE action_id=?",new String[]{action})) {
                    assertTrue(row.moveToFirst());
                    protocol=row.getString(0);
                }
                checks.record("parentLifetime",lifetime);
                String astHash, canonical;
                awaitEvolution(store,action,false);
                try (Cursor proposal = db.rawQuery("SELECT ast_hash,ast_json FROM research_action_proposal_cp12"
                        + " WHERE action_id=?", new String[]{action})) {
                    assertTrue("The original action must durably stage a compiled graph", proposal.moveToFirst());
                    astHash = proposal.getString(0);
                    canonical = proposal.getString(1);
                }
                CandidateAstR952 child = CandidateAstR952.parse(canonical);
                checks.equal(astHash, child.structuralHash, "The staged graph hash matches the compiled AST");
                checks.require(!child.semanticHashCP12.equals(parent.semanticHashCP12)
                        && child.graphSpec.nodes.size() == parent.graphSpec.nodes.size() + 1,
                        "A changed operator is present on an existing output path");
                awaitEvolution(store,action,true);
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
                try (Cursor row = db.rawQuery("SELECT knowledge_hash,payload_hash FROM r952_knowledge WHERE candidate_id=? AND kind='R343_CREATION_CLASSIFICATION'",
                        new String[]{childId})) {
                    checks.require(row.moveToFirst(), "Original classification committed with the child");
                    String body = KnowledgeLedgerR952.require(db, row.getString(0));
                    checks.equal(V51ChecksumEngine.sha256(body),row.getString(1),"Exact classification payload");
                    Map<String,Object> classified = StrictCanonicalJson.readContextObject(body);
                    checks.equal("STRUCTURE_CHANGE_UNVALIDATED",classified.get("variation_class"),"Structural change before quality evaluation");
                    checks.equal("NOT_EVALUATED",classified.get("quality_status"),"No natural quality from construction");
                    checks.record("classification",classified);
                }
                compareParameterAndSourceRefusals(db,child,action,evidence,checks);
                String repeated = store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R344_REPLAY_ACTION", tx ->
                        ResearchTaskQueueR967.enqueue(tx, "RESEARCH_ACTION", action, cutoff, protocol, protocol, action));
                checks.require(repeated.matches("[a-f0-9]{64}"),"Original queue resolves the action identity");
                EvolutionControllerR952.drainActionCP12(store, System.nanoTime()+2_000_000_000L);
                checks.equal(1L,android.database.DatabaseUtils.longForQuery(db, "SELECT count(*) FROM "+ResearchTaskQueueR967.TABLE
                        +" WHERE authority_ref=? AND kind='TRAIN_CANDIDATE'",new String[]{action}),"Retry has one TRAIN task");
                checks.record("duplicateActionTask",repeated);
                try {
                    CandidateCompilerR952.compile(child, child.graphSpec.manifest, Collections.emptyList());
                    throw new AssertionError("Undeclared atom accepted");
                } catch (IllegalArgumentException missing) {
                    checks.require(missing.getMessage().contains("UNKNOWN_ATOM"),"Exact missing atom refusal: "+missing.getMessage());
                    checks.record("missingAtom",missing.getMessage());
                }
                long end = SystemClock.elapsedRealtime() + 240_000L;
                while (SystemClock.elapsedRealtime() < end && !developmentReceipt(db, childId, checks)) {
                    com.ethk3.novaonepro.R344B05CheckpointNativeTest.drainWriter(store);
                    ResearchWorkBudgetR927.Scope scope = ResearchWorkBudgetR927.enter(1700);
                    try {
                        ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store, System.nanoTime() + 1_700_000_000L);
                    } finally {
                        ResearchWorkBudgetR927.leave(scope);
                    }
                    SystemClock.sleep(200);
                }
                assertTrue("The compiled child must emit an actual numerical development receipt",
                        developmentReceipt(db, childId, null));
                checks.record("parentAst", parent.structuralHash);
                checks.record("childAst", astHash);
                checks.record("action", action);
                checks.database("ENGINEERING_SYNTHETIC", boundary, store.getDrawByIssue(cutoff).openTime,
                        RuntimeObservationScopeR341.databaseIdentity(db));
            } finally {
                store.close();
            }
        });
    }

    /** Replays the isolated input boundary specified by B07_GRAPH_TEST at 7e3675f8. */
    private static String engineeringParentCheckpoint(DbStore store,String learner,CandidateAstR952 parent,
            String boundary,Field173NativeEvidence.Checks checks) throws Exception {
        SQLiteDatabase db=store.readable();
        for (int page=0;page<3;page++) {
            R344B05CheckpointNativeTest.drainWriter(store);
            SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store,500);
        }
        long deadline=SystemClock.elapsedRealtime()+240_000L;
        while (SystemClock.elapsedRealtime()<deadline) {
            try (Cursor row=db.rawQuery("SELECT f.candidate_id,f.model_hash,t.task_id,t.input_hash,t.stream_seq,"
                    +"d.artifact_hash,d.receipt_hash,d.receipt_json,a.numeric_updates,a.validation_sample_n"
                    +" FROM "+ResearchEvaluationRunR967.EVAL+" f JOIN r952_artifact a ON a.artifact_hash=f.source_artifact"
                    +" AND a.candidate_id=f.learner_id AND a.payload_hash=f.model_hash"
                    +" JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash"
                    +" JOIN "+ResearchTaskQueueR967.TABLE+" t ON t.result_hash=a.artifact_hash AND t.candidate_id=f.learner_id"
                    +" AND t.kind='TRAIN_CANDIDATE' AND t.status='COMPLETED' AND t.stream_seq=d.protocol_hash"
                    +" WHERE f.learner_id=? ORDER BY f.created_issue,f.candidate_id LIMIT 1",new String[]{learner})) {
                if(row.moveToFirst()){
                    String frozen=row.getString(0), model=row.getString(1), receipt=row.getString(6);
                    FrozenCandidateAdapterR958.Frozen loaded=FrozenCandidateAdapterR958.load(db,frozen);
                    assertNotNull("Reopen the numerical parent",loaded);
                    assertEquals(parent.structuralHash,loaded.ast.structuralHash);
                    assertEquals(model,loaded.modelHash);
                    assertEquals(receipt,V51ChecksumEngine.sha256(row.getString(7)));
                    org.json.JSONObject body=new org.json.JSONObject(row.getString(7));
                    assertEquals(row.getString(3),body.getString("inputHash"));
                    assertEquals(row.getString(4),body.getString("protocolHash"));
                    assertTrue(row.getInt(8)>0);
                    assertEquals(120,row.getInt(9));
                    Map<String,Object> source=new TreeMap<>();
                    source.put("role","ENGINEERING_HANDOFF_NO_FORMAL_AUTHORITY");
                    source.put("freeze",frozen); source.put("model",model); source.put("receipt",receipt);
                    source.put("task",row.getString(2)); source.put("artifact",row.getString(5));
                    source.put("updates",row.getInt(8)); source.put("learner",learner);
                    String context=StrictCanonicalJson.writeContext(source), hash=V51ChecksumEngine.sha256(context);
                    String lifetime=V51ChecksumEngine.sha256("R344 isolated parent lifetime|"+frozen);
                    // This isolated row is the engineering action input. It has no window, alpha allocation,
                    // observation or certificate. Its fields are never submitted as formal calibration evidence.
                    store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R344_ISOLATED_ACTION_PARENT",tx->{
                        tx.execSQL("INSERT INTO research_cp4_frozen_lifetime VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                                new Object[]{lifetime,"algorithm:"+frozen,"R344_ENGINEERING",hash,context,
                                        hash,context,lifetime,context,boundary,boundary,System.currentTimeMillis()});
                        return 0;
                    });
                    checks.equal(0L,android.database.DatabaseUtils.longForQuery(db,
                            "SELECT COUNT(*) FROM research_cp4_window_binding WHERE lifetime_id=?",new String[]{lifetime}),
                            "Isolated input has no formal observation window");
                    checks.record("parentCheckpoint",source);
                    return lifetime;
                }
            }
            R344B05CheckpointNativeTest.drainWriter(store);
            ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,System.nanoTime()+1_700_000_000L);
            SystemClock.sleep(75L);
        }
        throw new AssertionError("The development task, numerical artifact, receipt and frozen parent must reopen together");
    }

    @Test public void refusesLearnerIdUsedAsAnUnregisteredFrozenLifetime() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            R342DevelopmentTestCases.independentFamilyRegistration(app);
            DbStore store=new DbStore(app);
            try {
                SQLiteDatabase db=store.readable();
                String id;
                CandidateAstR952 parent;
                try (Cursor row=db.rawQuery("SELECT candidate_id,ast FROM r952_candidate WHERE candidate_id LIKE 'CP12-FAMILY-%'",null)) {
                    assertTrue(row.moveToFirst());
                    id=row.getString(0);
                    parent=CandidateAstR952.parse(row.getString(1));
                }
                String cutoff=store.getLatestDrawIssue(), boundary=TargetIssueResolver.next(cutoff).targetIssue;
                String action=enqueueMutation(store,id,parent,id,cutoff,boundary,V51ChecksumEngine.sha256("R344 unregistered parent lifetime"));
                long until=SystemClock.elapsedRealtime()+60_000;
                String reason="";
                do {
                    R344B05CheckpointNativeTest.drainWriter(store);
                    EvolutionControllerR952.drainActionCP12(store,System.nanoTime()+2_000_000_000L);
                    try (Cursor row=db.rawQuery("SELECT last_error FROM research_action_v2 WHERE action_id=? AND state='REJECTED'",new String[]{action})) {
                        if (row.moveToFirst()) { reason=row.getString(0); break; }
                    }
                    SystemClock.sleep(100);
                } while (SystemClock.elapsedRealtime()<until);
                checks.equal("EVOLUTION_PARENT_LIFETIME_UNBOUND",reason,"Original action owner rejects the unresolved parent");
                checks.equal(0L,android.database.DatabaseUtils.longForQuery(db,"SELECT COUNT(*) FROM research_action_proposal_cp12 WHERE action_id=?",new String[]{action}),"Refused action has no proposal");
                checks.equal(0L,android.database.DatabaseUtils.longForQuery(db,"SELECT COUNT(*) FROM "+ResearchTaskQueueR967.TABLE+" WHERE kind='TRAIN_CANDIDATE' AND authority_ref=?",new String[]{action}),"Refused action has no child training task");
                checks.record("action",action);
                checks.record("reason",reason);
                checks.database("ENGINEERING_SYNTHETIC",boundary,store.getDrawByIssue(cutoff).openTime,RuntimeObservationScopeR341.databaseIdentity(db));
            } finally {store.close();}
        });
    }

    private static String enqueueMutation(DbStore store,String parentId,CandidateAstR952 parent,String lifetime,
            String cutoff,String boundary,String evidence) {
        String finding = V51ChecksumEngine.sha256(lifetime + "|" + parentId + "|" + evidence);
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
            return 0;
        });
        return action;
    }

    private static long populateUnrelatedAtoms(DbStore store,int position) {
        // Use real, independently hash-checked frequency formulas. Keep the writer slices bounded.
        for (int start=1;start<=4100;start+=64) {
            List<AtomSpecCP4> page=new ArrayList<>();
            for (int window=start;window<start+64 && window<=4100;window++) {
                String spec=StrictCanonicalJson.writeAtom(Map.of("family","FREQUENCY","context","PIT_DRAW",
                        "params",Map.of("digit",0,"window",window),"position",position,"version","CP2",
                        "regime","ALL","transform","IDENTITY"));
                String hash=V51ChecksumEngine.sha256(spec);
                page.add(AtomSpecCP4.fromRegistry("ATOM2-"+hash.substring(0,24),hash,spec,"SCALAR",window,
                        "INSUFFICIENT_HISTORY; NEVER_DEFAULT_ZERO","DISCOVERED"));
            }
            R344B05CheckpointNativeTest.drainWriter(store);
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B07_ENGINEERING_ATOM_PAGE",tx -> {
                for (AtomSpecCP4 spec:page)
                    tx.execSQL("INSERT OR IGNORE INTO research_atom_spec_v2(atom_id,family,spec_version,params_json,"
                            +"position,output_type,min_history,spec_hash,missing_policy,state) VALUES(?,?,?,?,?,?,?,?,?,?)",
                            new Object[]{spec.atomId,spec.family,spec.version,spec.canonicalSpec,spec.position,
                                    spec.outputType,spec.minimumHistory,spec.specHash,spec.missingPolicy,spec.state});
                return 0;
            });
        }
        long count=android.database.DatabaseUtils.longForQuery(store.readable(),
                "SELECT count(*) FROM research_atom_spec_v2 WHERE position=? AND spec_version='CP2'"
                +" AND state IN ('DISCOVERED','OBSERVING','VALIDATED','ACTIVE','DOWNWEIGHTED')",
                new String[]{Integer.toString(position)});
        assertTrue("The exact graph must be usable beyond the broad registry limit",count>4096);
        return count;
    }

    private static void awaitEvolution(DbStore store,String action,boolean commit) {
        long end=SystemClock.elapsedRealtime()+90_000L;
        String state="";
        do {
            R344B05CheckpointNativeTest.drainWriter(store);
            EvolutionControllerR952.drainActionCP12(store,System.nanoTime()+10_000_000_000L);
            try (Cursor row=store.readable().rawQuery("SELECT a.state,t.status,t.generation,"
                    +"EXISTS(SELECT 1 FROM research_action_proposal_cp12 p WHERE p.action_id=a.action_id),"
                    +"EXISTS(SELECT 1 FROM r952_candidate c WHERE c.candidate_id=a.child_id) FROM research_action_v2 a "
                    +"JOIN "+ResearchTaskQueueR967.TABLE+" t ON t.authority_ref=a.action_id AND t.kind='RESEARCH_ACTION' "
                    +"WHERE a.action_id=?",new String[]{action})) {
                assertTrue("The original action and queue task must remain bound",row.moveToFirst());
                state=row.getString(0)+"/"+row.getString(1)+"/"+row.getLong(2);
                if (row.getInt(3)==1 && (!commit || row.getInt(4)==1)) return;
                assertEquals("Unexpected terminal action at "+state,"PROPOSED",row.getString(0));
            }
            SystemClock.sleep(150L);
        } while (SystemClock.elapsedRealtime()<end);
        fail("No committed "+(commit?"child":"proposal")+" at "+state);
    }

    @SuppressWarnings("unchecked")
    private static void compareParameterAndSourceRefusals(SQLiteDatabase db, CandidateAstR952 child,String action,String evidence,
            Field173NativeEvidence.Checks checks) throws Exception {
        java.util.List<AtomSpecCP4> registry=new java.util.ArrayList<>();
        java.util.Set<String> ids=new java.util.TreeSet<>();
        for(com.ethk3.novaonepro.TypedAtomMoleculeGraphR930.NodeSpec n:child.graphSpec.nodes)
            if(n.kind==com.ethk3.novaonepro.TypedAtomMoleculeGraphR930.NodeKind.ATOM)ids.add(n.source);
        for(String id:ids)try(Cursor r=db.rawQuery("SELECT atom_id,spec_hash,params_json,output_type,min_history,missing_policy,state FROM research_atom_spec_v2 WHERE atom_id=?",new String[]{id})){
            checks.require(r.moveToFirst(),"Read the original referenced atom row");
            registry.add(AtomSpecCP4.fromRegistry(r.getString(0),r.getString(1),r.getString(2),r.getString(3),r.getInt(4),r.getString(5),r.getString(6)));
            try{
                AtomSpecCP4.fromRegistry(r.getString(0),V51ChecksumEngine.sha256("wrong spec"),r.getString(2),r.getString(3),r.getInt(4),r.getString(5),r.getString(6));
                throw new AssertionError("Wrong atom digest accepted");
            }catch(IllegalArgumentException expected){checks.require(expected.getMessage().contains("ATOM_SPEC_HASH_MISMATCH"),"Reject substituted spec");}
        }
        Map<String,Object> graph=new TreeMap<>(child.graphSpec.canonicalObject());
        java.util.List<Map<String,Object>> nodes=new java.util.ArrayList<>((java.util.List<Map<String,Object>>)graph.get("nodes"));
        Map<String,Object> clip=new TreeMap<>(nodes.get(nodes.size()-1));
        nodes.set(nodes.size()-1,clip);
        graph.put("nodes",nodes);
        checks.equal("CLIP",clip.get("operator"),"Fixed graph mutation adds a typed score clip");
        java.util.List<String> params=new java.util.ArrayList<>((java.util.List<String>)clip.get("parameters"));
        double prior=Double.valueOf(params.get(1));
        params.set(1,Double.toHexString(prior==0.5?0.75:0.5));
        clip.put("parameters",params);
        graph.put("featureManifest",new TreeMap<>((Map<String,Object>)graph.get("featureManifest")));
        MutationGraphCP12.rebuildManifest(graph,registry);
        CandidateAstR952 parameter=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(graph));
        CandidateCompilerR952.compile(parameter,parameter.graphSpec.manifest,registry);
        Map<String,Object> classification=StrictCanonicalJson.readContextObject(CreationChangeKindR343.receipt(child,parameter,null,
                action,"THRESHOLD_MUTATION",evidence,registry));
        checks.equal("PARAMETER_OR_SOURCE_ITERATION",classification.get("variation_class"),"Changed numerical clip is a parameter control");
        checks.equal(classification.get("parent_shape_hash"),classification.get("child_shape_hash"),"Same mathematical structure");
        checks.require(!child.structuralHash.equals(parameter.structuralHash),"The parameter control has different original bytes");
        Map<String,Object> noChange=StrictCanonicalJson.readContextObject(CreationChangeKindR343.receipt(child,child,null,
                action,"SUBTREE_MUTATION",evidence,registry));
        checks.equal("NO_OP",noChange.get("variation_class"),"Identical parent remains a no-op");
        checks.record("parameterControl",classification);
        checks.record("identicalGraph",noChange.get("variation_class"));
        checks.record("originalAtoms",ids);
        Map<String,Object> badRoot=new TreeMap<>(child.graphSpec.canonicalObject());
        Map<String,Object> badManifest=new TreeMap<>((Map<String,Object>)badRoot.get("featureManifest"));
        java.util.List<String> hashes=new java.util.ArrayList<>(child.graphSpec.manifest.atomSpecHashes);
        hashes.set(0,V51ChecksumEngine.sha256("R344 isolated negative parent binding"));
        Collections.sort(hashes);
        badManifest.put("atomSpecHashes",hashes);
        badRoot.put("featureManifest",badManifest);
        CandidateAstR952 badParent=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(badRoot));
        for (boolean asSecondary : new boolean[]{false,true}) {
            try {
                MutationGraphCP12.propose(asSecondary ? child : badParent, asSecondary ? badParent : null,
                        action, asSecondary ? "CROSSOVER_SAME_TYPE" : "SUBTREE_MUTATION", registry,
                        Collections.emptySet(), Collections.emptyList(), null, System.nanoTime()+2_000_000_000L);
                throw new AssertionError("A changed input manifest reached child generation");
            } catch (IllegalArgumentException expected) {
                checks.equal("ATOM_SPEC_HASH_MISMATCH",expected.getMessage(),"Original parent manifest is required");
                checks.record(asSecondary ? "secondaryManifestRefusal" : "parentManifestRefusal",expected.getMessage());
            }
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
