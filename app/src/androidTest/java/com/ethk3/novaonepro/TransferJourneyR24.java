package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.TransferOwnerR24;
import com.ethk3.novaonepro.r952.ResearchDirectorR952;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.TransferStoreR24.*;

/** Capture values at their original owners. HOST_CONTROL rows must never
 * enter application or future verification manifests. */
final class TransferJourneyR24 {
    private static List<Object> original(SQLiteDatabase db,String sql,String target){
        assertTrue(db.inTransaction());
        var result=new ArrayList<Object>();
        try(Cursor c=db.rawQuery(sql,new String[]{target})){
            assertTrue("absent source",c.moveToFirst());
            for(int i=0;i<c.getColumnCount();i++){
                switch(c.getType(i)){
                    case Cursor.FIELD_TYPE_INTEGER:result.add(c.getLong(i));break;
                    case Cursor.FIELD_TYPE_FLOAT:result.add(c.getDouble(i));break;
                    case Cursor.FIELD_TYPE_STRING:result.add(c.getString(i));break;
                    default:throw new AssertionError("ambiguous source column "+i);
                }
            }
            assertFalse("duplicate source",c.moveToNext());
        }
        return result;
    }
    // Independent direct reads. Expose the issuer and transfer columns to the
    // offline verifier only for the isolated host exercise. No real user data.
    private static void reopenSources(SQLiteDatabase db,String route,String target){
        var rows=new LinkedHashMap<String,Object>();
        rows.put("request",original(db,"SELECT target_issue,base_issue,generation,request_hash,request_at,deadline_at FROM "+
                DbHelper.TABLE_R36_ANALYSIS_REQUEST+" WHERE target_issue=?",target));
        rows.put("opening",original(db,"SELECT target_issue,bundle_hash,candidate_id,certificate_hash,roster_hash,frozen_at,"+
                "game,base_issue,generation,request_hash,deadline_at,boot,handed_at,handed_elapsed,limit_elapsed,"+
                "reserve_ms,live_fence,dispatch,reason,proof_hash,returned_at,returned_elapsed,request_at,first_check_at,receipt "+
                "FROM research_opening_r24 WHERE target_issue=?",target));
        rows.put("settlement",original(db,"SELECT target_issue,trade_id,version_id,origin_seal,grant_id,generation,"+
                "proof_hash,authorization_digest,candidate_id,model_hash,certificate_hash,position,n1,n2,n3,actual_number,"+
                "hit,pnl,draw_hash,committed_at,settled_at,seal FROM research_exact_result_r24 WHERE target_issue=?",target));
        rows.put("posted",original(db,"SELECT seq,target,terminal,result_seal,posted_at FROM r24_transfer_queue WHERE target=?",target));
        rows.put("step",original(db,"SELECT seq,target,revision,terminal,result_seal,route,position,inputs,label,learning_base,"+
                "next_model,updated_at,reason,seal FROM r24_transfer_step WHERE target=?",target));
        rows.put("use",original(db,"SELECT seq,base_issue,used_for,used_at,deadline,inputs,model,lower(hex(probabilities)),preference,seal "+
                "FROM r24_transfer_forecast WHERE seq=(SELECT seq FROM r24_transfer_queue WHERE target=?)",target));
        System.out.println("R24_SOURCE_ROWS "+route+" "+com.ethk3.novaonepro.strategyv2.JsonR27.write(rows));
    }
    static long count(SQLiteDatabase db,String table,String target){
        try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM "+table+" WHERE target_issue=?",new String[]{target})){
            assertTrue(c.moveToFirst());return c.getLong(0);
        }
    }
    private TransferJourneyR24(){}
    static void reach(DbStore store,V51RuntimeOrchestrator.OutcomeR36 decision,long observed,
                      Models.Draw draw,RealConsentR24.Route route)throws Exception{
        var db=store.readable();
        var terminal=SettlementTaskStoreR36.terminal(store,draw.issue);
        assertNotNull(terminal);assertEquals("COMPLETED",terminal.status);
        var verdict=TradeHistoryR24.read(db,draw.issue);
        assertTrue(verdict.reason,verdict.exact());
        var t=verdict.origin;
        assertEquals(route,t.route);assertEquals(draw.issue,t.target);
        var proof=decision.runtime.contract.certifiedPrediction;
        assertEquals(t.proof,proof.hash);
        Map<String,Object> r=new LinkedHashMap<>();
        r.put("source",BuildConfig.SOURCE_COMMIT_R26);
        r.put("route",t.route.name());
        r.put("base",t.base);r.put("target",t.target);
        r.put("action",decision.runtime.authorized.action.name());
        r.put("gate","DecisionGateEngine.decideV51B12");
        r.put("writer","DbStore.insertAuthorizedTradeWithinCanonicalR915");
        r.put("tradeId",t.trade);r.put("commitObservedAt",observed);
        r.put("position",t.position);r.put("numbers",List.of(t.n1,t.n2,t.n3));
        r.put("canonical",t.record);r.put("ownerCommittedAt",t.committed);
        r.put("actionHash",proof.actionHash);r.put("history",proof.history);
        r.put("auth",V51ChecksumEngine.sha256(decision.runtime.authorized.authorizationHash));
        r.put("predictionModel",proof.modelHash);r.put("certificate",proof.certificate);
        r.put("model",t.model);r.put("commitCertificate",t.certificate);
        r.put("draw",draw.numbers);r.put("terminal",terminal.settlementHash);
        r.put("canonicalRows",count(db,DbHelper.TABLE_R35_SHADOW_OBSERVATION,t.target));
        r.put("tradeRows",count(db,DbHelper.TABLE_TRADES,t.target));
        r.put("terminalRows",count(db,DbHelper.TABLE_R36_SETTLEMENT_TASK,t.target));
        try(Cursor c=db.rawQuery("SELECT a.request_at,b.open_time,d.open_time,d.first_seen_at,d.draw_hash_v2,"+
                "s.snapshot_hash,s.action_space_hash,o.record_hash,o.actual_number,o.hit_label,x.completed_at,"+
                "g.generation,r.generation,g.grant_id,r.grant_id,h.authorization_id,h.n1,h.n2,h.n3,s.commit_at,h.position "+
                "FROM "+DbHelper.TABLE_R36_ANALYSIS_REQUEST+" a JOIN draws b ON b.issue=a.base_issue JOIN draws d "+
                "ON d.issue=a.target_issue JOIN "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" s ON s.target_issue=d.issue "+
                "JOIN "+DbHelper.TABLE_R35_OOS_LABEL+" o ON o.target_issue=d.issue JOIN "+
                DbHelper.TABLE_R36_SETTLEMENT_TASK+" x ON x.target_issue=d.issue JOIN "+
                RealConsentR24.TABLE+" g ON g.target_issue=d.issue JOIN "+ExactOriginR24.TABLE+" r ON r.target_issue=d.issue "+
                "JOIN trades h ON h.target_issue=d.issue WHERE d.issue=?",new String[]{t.target})){
            assertTrue("Original timeline",c.moveToFirst());
            String[] keys={"requestAt","baseOpen","openAt","knownAt","drawHash","snapshot","space","oos","actual","hit",
                    "settledAt","authority","atCommit"};
            for(int i=0;i<keys.length;i++){
                if(i>=4&&i<=7)r.put(keys[i],c.getString(i));else r.put(keys[i],c.getLong(i));
            }
            r.put("canonicalAt",c.getLong(19));
            r.put("ledgerPosition",c.getInt(20));
            assertEquals(c.getString(13),c.getString(14));assertEquals(t.grant,c.getString(13));
            r.put("enabled",RealConsentR24.read(db).enabled(route));
            r.put("ledgerAuth",V51ChecksumEngine.sha256(c.getString(15)));
            r.put("ledgerNumbers",List.of(c.getInt(16),c.getInt(17),c.getInt(18)));
            r.put("real",V51ChecksumEngine.sha256("R36_REAL|"+t.trade+"|"+c.getString(4)+"|"+c.getInt(8)+"|"+c.getInt(9)));
            assertFalse(c.moveToNext());
        }
        System.out.println("R24_TIMELINE_CONTROL "+route+" decisionMs="+(observed-(Long)r.get("baseOpen"))+" settlementMs="+((Long)r.get("settledAt")-(Long)r.get("openAt")));
        long settledAt=(Long)r.get("settledAt");
        ResearchDirectorR952.onSettlementCompleted(store,draw,terminal.settlementHash,settledAt);
        try(Cursor c=db.rawQuery("SELECT state,reason FROM r24_post_retry WHERE source='BRIDGE' AND target=?",new String[]{t.target})){
            assertTrue(c.moveToFirst());assertEquals("ACK "+c.getString(1),"DONE",c.getString(0));
        }
        TransferOwnerR24.advance(store);
        try(Cursor c=db.rawQuery("SELECT q.terminal,q.posted_at,s.updated_at,s.learning_base,s.next_model,s.reason,"+
                "f.used_at,f.used_for,f.deadline,f.model,f.preference FROM "+IN+" q JOIN "+STEP+" s ON s.seq=q.seq "+
                "LEFT JOIN "+READ+" f ON f.seq=q.seq WHERE q.target=?",new String[]{t.target})){
            assertTrue("feedback queue/step",c.moveToFirst());
            assertEquals("",c.getString(5));assertNotNull("forecast",c.getString(7));
            r.put("feedbackTerminal",c.getString(0));r.put("postedAt",c.getLong(1));r.put("updatedAt",c.getLong(2));
            r.put("learningBase",c.getString(3));r.put("nextModel",c.getString(4));
            r.put("usedAt",c.getLong(6));r.put("usedFor",c.getString(7));r.put("nextOpenAt",c.getLong(8));
            r.put("consumedModel",c.getString(9));r.put("search",c.getString(10));
            assertFalse(c.moveToNext());
        }
        try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM "+STEP+" WHERE target=? AND reason=''",new String[]{t.target})){
            assertTrue(c.moveToFirst());assertEquals(1,c.getInt(0));r.put("learningUpdates",c.getInt(0));
        }
        assertEquals(r.get("nextModel"),r.get("consumedModel"));
        assertNotEquals(r.get("nextModel"),r.get("learningBase"));
        r.put("proposal",com.ethk3.novaonepro.r952.TransferProposalR24.afterClaim(store));
        long network=ApiClient.connectionAttemptsR24();
        assertEquals(0L,network);r.put("externalCalls",network);
        // Re-read the real holder and payment from the same public A29
        // read model used on the phone. These controlled observations have
        // no independent score or authority of their own.
        long inspectAt=System.currentTimeMillis();
        var decisionView=ArbitrationR24.read(db,t.target,inspectAt,null);
        assertEquals("VERIFIED",decisionView.original);
        assertEquals(t.candidate,decisionView.winner);
        assertEquals(t.certificate,decisionView.certificate);
        assertEquals(t.trade,decisionView.trade);assertEquals(t.generation,decisionView.generation);
        assertEquals("SETTLED_EXACT",decisionView.ledger);assertNotNull(decisionView.net);
        assertEquals(t.proof,decisionView.proof);assertEquals(t.version,decisionView.version);
        assertEquals("UPDATED_AND_USED",decisionView.learning.get("state"));
        for(String key:new String[]{"postedAt","updatedAt","learningBase","nextModel","usedAt","usedFor","search"})
            assertEquals(key,r.get(key),decisionView.learning.get(key));
        assertEquals(r.get("feedbackTerminal"),decisionView.learning.get("terminal"));
        System.out.println("R24_POOL_CONTROL "+route+" "+com.ethk3.novaonepro.strategyv2.JsonR27.write(decisionView.details()));
        // Reopen the terminal through the new A30 production projection.
        // Direct owner controls remain distinct from a real service hand-off.
        db.beginTransactionNonExclusive();
        try {
            Map<String,Object> w=new LinkedHashMap<>();
            w.put("factsReadAt",inspectAt);w.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
            w.put("reportJobId",V51ChecksumEngine.sha256("ISOLATED_REPORT|"+t.target));
            w.put("sourceManifest",Map.of("snapshotSha256",V51ChecksumEngine.sha256("ISOLATED_COPY|"+t.proof)));
            var chain=ReportJourneyR24.capture(db,w,true,null);
            var paid=(Map<?,?>)chain.get(ReportJourneyR24.PAID);
            assertEquals("stop="+paid.get("reason"),"SETTLED_UPDATED_AND_USED",paid.get("stage"));
            assertEquals(t.target,paid.get("target"));assertEquals(t.proof,paid.get("proof"));
            assertEquals(t.certificate,paid.get("certificate"));assertEquals(t.generation,paid.get("authorityGeneration"));
            assertEquals(route.name(),paid.get("route"));
            assertEquals(r.get("usedFor"),((Map<?,?>)paid.get("learning")).get("usedFor"));
            assertEquals(r.get("nextModel"),((Map<?,?>)paid.get("learning")).get("nextModel"));
            ReportLayersR24.journey(Map.of(ReportJourneyR24.KEY,chain),w);
            if(!System.getProperty("r24.control","").isEmpty())reopenSources(db,route.name(),t.target);
            System.out.println("R24_REOPEN_CONTROL "+route+" "+com.ethk3.novaonepro.strategyv2.JsonR27.write(paid));
        } finally {db.endTransaction();}
        var inventory=AssetAuditR24.read(db,inspectAt,null);
        assertTrue(inventory.inventory.stage(AssetProgressR24.Stage.frozen).rows().stream()
                .anyMatch(x->t.target.equals(x.id)&&t.proof.equals(x.evidence)&&t.candidate.equals(x.identity)&&x.scope.endsWith("|"+t.version)));
        assertTrue(inventory.inventory.stage(AssetProgressR24.Stage.settled).rows().stream()
                .anyMatch(x->t.target.equals(x.id)&&t.candidate.equals(x.identity)));
        assertTrue(inventory.inventory.stage(AssetProgressR24.Stage.certified).rows().stream()
                .anyMatch(x->t.version.equals(x.id)&&t.candidate.equals(x.identity)&&x.scope.endsWith("|"+t.certificate)));
        System.out.println("R24_AUDIT_CONTROL "+route+" "+com.ethk3.novaonepro.strategyv2.JsonR27.write(inventory.details()));
        var instrumentation=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();
        var arguments=androidx.test.platform.app.InstrumentationRegistry.getArguments();
        // The host JVM has no Android test runner. Do not even resolve that
        // class unless this process received the explicit device sandbox token.
        boolean isolated=arguments!=null&&arguments.getString("r30Sandbox","").matches("[A-Za-z0-9_-]{1,80}")
                &&!"true".equals(arguments.getString("r31qRealService"))
                &&instrumentation instanceof R30FaultAndroidRunner;
        r.put("mode",isolated?"ISOLATED_APP":"HOST_CONTROL");
        String trace=new org.json.JSONObject(r).toString();
        String readback=JourneyReadbackR24.acquire(store,draw.issue,observed,(String)r.get("mode"));
        if(isolated){
            var report=new android.os.Bundle();
            report.putString("r344Journey24",trace);
            report.putString("r344Readback24",readback);
            String scope=arguments.getString("r30Sandbox","");
            report.putString("r344JourneyScope",scope);
            report.putString("r344JourneyPair",V51ChecksumEngine.sha256(scope+"\n"+trace+"\n"+readback));
            instrumentation.sendStatus(2,report);
        }
        System.out.println("R24_TRANSFER_CONTROL "+trace);
        System.out.println("R24_READBACK_ORIGINAL "+readback);
    }
}
