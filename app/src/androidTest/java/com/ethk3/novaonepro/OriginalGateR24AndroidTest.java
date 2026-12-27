package com.ethk3.novaonepro;

import android.database.Cursor;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.R30DecisionChainAndroidTest.*;

/** In-process only. No network, external order or qualification. */
public final class OriginalGateR24AndroidTest {
    static void sameOwner(DbStore store,String target,RealConsentR24.Route route){
        var v=TradeHistoryR24.read(store.readable(),target);
        assertTrue("history="+v.state+" "+v.reason+" "+v.later,v.exact());
        assertEquals(route,v.origin.route);
    }
    static Models.Draw outcome(String issue,long at){
        var d=new Models.Draw();d.issue=issue;d.openTime=at;d.fetchTime=System.currentTimeMillis();
        for(int i=0;i<10;i++)d.numbers[i]=i+1;
        return d;
    }
    static void settle(DbStore store,String target,Models.Draw d,RealConsentR24.Route route){
        assertEquals(1,store.saveDraws(Collections.singletonList(d)));
        settleSaved(store,target,d,route);
    }
    static void settleLive(DbStore store,String target,Models.Draw d,RealConsentR24.Route route){
        assertEquals(com.ethk3.novaonepro.research.slowstage.StageClock.due(target),d.openTime);
        assertTrue(System.currentTimeMillis()>=d.openTime);
        assertEquals(1,ClockedHistoryR35.save(store,Collections.singletonList(d)));
        settleSaved(store,target,store.getLatestDraw(),route);
    }
    static void settleSaved(DbStore store,String target,Models.Draw d,RealConsentR24.Route route){
        var engine=new SettlementEngine();
        var report=engine.settleAfterDrawSaved(store,d);
        var terminal=SettlementTaskStoreR36.terminal(store,target);
        assertNotNull(report.detail,terminal);
        assertEquals(report.detail+" "+terminal.error,"COMPLETED",terminal.status);
        sameOwner(store,target,route);
        var db=store.readable();
        assertEquals(1,count(db,"SELECT count(*) FROM trades WHERE target_issue='"+target+"' AND settled=1"));
        assertEquals(1,count(db,"SELECT count(*) FROM "+ExposureResultR24.TABLE+" WHERE target_issue='"+target+"'"));
        engine.settleAfterDrawSaved(store,d);
        assertEquals(terminal.settlementHash,SettlementTaskStoreR36.terminal(store,target).settlementHash);
        assertEquals(1,count(db,"SELECT count(*) FROM "+ExposureResultR24.TABLE+" WHERE target_issue='"+target+"'"));
        System.out.println("R24_ORIGINAL_SETTLED "+route+" "+terminal.status+" "+target+" "+terminal.attempts);
    }
    @Test public void selectedSU2ReplaysAndSettlesOnce()throws Exception{
        try(Fixture f=new Fixture()){
            var outcome=originalOwnerAttempt(f,"SYNTHETIC_OWNER_R24");
            assertTrue(outcome.runtime.success);
            assertNotNull(outcome.commit);assertTrue(outcome.commit.success);
            assertEquals(V51Enums.DecisionAction.BET,outcome.runtime.authorized.action);
            long observed=System.currentTimeMillis();
            assertEquals(1,count(f.db,"SELECT count(*) FROM trades"));
            System.out.println("R24_OBSERVED SU2 age="+(observed-f.history.get(239).openTime));
            sameOwner(f.store,f.target,RealConsentR24.Route.SU2);
            assertEquals(V51Enums.RejectCode.DUPLICATE_TRADE,
                    new DecisionGateEngine().decideV51B12(f.store,outcome.runtime.contract).rejectCode);
            OriginalDecisionFixtureR24.off(f.store);
            sameOwner(f.store,f.target,RealConsentR24.Route.SU2);
            // Fast mechanics case. No claim about deadline or a 60-second round.
            settle(f.store,f.target,outcome(f.target,System.currentTimeMillis()),RealConsentR24.Route.SU2);
        }
    }

    @Test public void liveIntervalReachesFeedbackOwnerSU2()throws Exception{
        try(Fixture f=new Fixture(true)){
            var outcome=originalOwnerAttempt(f,"SYNTHETIC_JOURNEY_R24");
            long observed=System.currentTimeMillis();
            assertEquals(V51Enums.DecisionAction.BET,outcome.runtime.authorized.action);
            assertTrue(outcome.commit.success);
            assertEquals(V51Enums.RejectCode.DUPLICATE_TRADE,
                    new DecisionGateEngine().decideV51B12(f.store,outcome.runtime.contract).rejectCode);
            long wait;
            while((wait=f.deadline-System.currentTimeMillis())>0){
                assertTrue(wait<=60_000L);Thread.sleep(wait);
            }
            var draw=outcome(f.target,f.deadline);
            settleLive(f.store,f.target,draw,RealConsentR24.Route.SU2);
            TransferJourneyR24.reach(f.store,outcome,observed,draw,RealConsentR24.Route.SU2);
        }
    }

    static V51CompiledActionContract rollbackAtCommit(Fixture f)throws Exception{
        // The gate ran, but the very last owner binding must also succeed.
        f.store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_ATOMIC_NEGATIVE",db->{
            db.execSQL("CREATE TRIGGER test_commit_failure BEFORE INSERT ON "+ExactOriginR24.TABLE+
                    " BEGIN SELECT RAISE(ABORT,'R24_OWNER_ROLLBACK'); END");
            return 0;
        });
        try{
            var result=originalOwnerAttempt(f,"SYNTHETIC_GATE_ROLLBACK");
            assertTrue(result.commit==null||!result.commit.success);
        }catch(RuntimeException failure){
            boolean owner=false;
            for(Throwable t=failure;t!=null;t=t.getCause())if(String.valueOf(t.getMessage()).contains("R24_OWNER_ROLLBACK"))owner=true;
            if(!owner)throw failure;
        }
        var request=new AnalysisRequestStoreR36(f.store).read(f.target);
        var prepared=PreparedCanonicalStoreR335.load(f.store,request);
        assertNotNull(prepared);
        assertEquals(V51Enums.DecisionAction.BET,prepared.result.authorized.action);
        for(String table:List.of("trades",DbHelper.TABLE_R35_SHADOW_OBSERVATION,ExactOriginR24.TABLE,
                "r974_exact_real_receipt","research_exact_probability_f05",ExposureResultR24.TABLE))
            assertEquals(table,0,count(f.db,"SELECT count(*) FROM "+table+" WHERE target_issue='"+f.target+"'"));
        assertTrue(V51AuthorizationCore.verify(prepared.result.authorized,prepared.result.contract));
        assertFalse("A signature alone cannot authorize",V51CandidateRealGateR915.verifyAuthorized(
                null,prepared.result.contract,prepared.result.authorized));
        System.out.println("R24_NEGATIVE rollback gate="+prepared.result.authorized.rejectCode+" durableTrades=0");
        return prepared.result.contract;
    }
    @Test public void failedOwnerRetainsTheOriginalButNeverATrade()throws Exception{
        try(Fixture f=new Fixture()){
            var contract=rollbackAtCommit(f);
            assertNotNull(contract.certifiedPrediction);
        }
    }
    private static V51CompiledActionContract changed(V51CompiledActionContract c,String mode)throws Exception{
        var e=c.selected;var a=e.action;var p=e.context;
        var lane="legacyLane".equals(mode)?V51Enums.Lane.DYNAMIC_CONFIRMED:c.policy.lane;
        if("duplicateDigit".equals(mode)||"positionRebind".equals(mode))
            a=new V51Models.PositionAction("positionRebind".equals(mode)?a.position%10+1:a.position,
                a.n1,"duplicateDigit".equals(mode)?a.n1:a.n2,a.n3,a.n4,a.rawActionP,
                a.rankScore,a.rankMargin,a.thirdMargin,a.entropy,a.stability,a.metaFeatures,a.fingerprint,a.rank,a.checksum);
        if("futureInput".equals(mode))p=new V51Models.PredictionContext(p.baseIssue,p.targetIssue,p.targetIssue,
                p.historyHash,p.cohortId,p.artifactBundleHash,p.createdAt,p.historyRows);
        double value="NaN".equals(mode)?Double.NaN:"probability0".equals(mode)?0:"probability1".equals(mode)?1:e.selectedHitP;
        var selected=new V51Models.SelectedActionEnvelope(p,a,value,e.predictability,e.domain,lane,e.uncertainty,
                e.falsifierScore,e.contractHash,"proofMismatch".equals(mode)?V51ChecksumEngine.sha256("OTHER"):e.selectionPolicyHash);
        var policy=new V51SelectiveRiskController.Result(lane,c.policy.rejectCode,c.policy.cell,!"ineligible".equals(mode),c.policy.proofReason);
        var copy=new V51CompiledActionContract(selected,policy,c.stability,"missingFeatures".equals(mode)?"":c.featureHash,
                c.stateHash,c.expertHash,c.probabilityHash,c.actionHash,"missingProof".equals(mode)?null:c.certifiedPrediction);
        if("missingChecksum".equals(mode)||"swappedChecksum".equals(mode)){
            var field=V51CompiledActionContract.class.getDeclaredField("checksum");
            field.setAccessible(true);
            field.set(copy,"missingChecksum".equals(mode)?"":V51ChecksumEngine.sha256("OTHER"));
            assertNotEquals(c.checksum,copy.checksum);
        }
        return copy;
    }
    private static String observe(DbStore store,V51CompiledActionContract c,String test,String code){
        var auth=new DecisionGateEngine().decideV51B12(store,c);
        boolean verified=V51CandidateRealGateR915.verifyAuthorized(store,c,auth);
        String refusal=V51CandidateRealGateR915.authorizationRefusalR24(store,c,auth);
        assertEquals("same gate status "+test,verified,refusal==null);
        if("controlled".equals(test)){
            assertNull(V51CandidateRealGateR915.envelopeRefusalR24(c,auth));
            assertNull(V51OwnerReceiptR24.canonicalRefusal(true,1,c,auth,c.selected));
            assertEquals("SELECTION_REBOUND",V51OwnerReceiptR24.canonicalRefusal(true,1,c,auth,null));
            assertEquals("TRANSACTION_REQUIRED",V51OwnerReceiptR24.canonicalRefusal(false,1,c,auth,c.selected));
            assertEquals("TRADE_NOT_INSERTED",V51OwnerReceiptR24.canonicalRefusal(true,0,c,auth,c.selected));
            var changed=new V51Models.AuthorizedDecision(auth.action,auth.rejectCode,auth.selected,
                    auth.decisionId,auth.authorizationHash+"0",auth.artifactBundleHash);
            assertEquals("AUTHORIZATION_SIGNATURE",V51CandidateRealGateR915.envelopeRefusalR24(c,changed));
            assertEquals("AUTHORIZATION_SIGNATURE",V51OwnerReceiptR24.canonicalRefusal(true,1,c,changed,c.selected));
            assertFalse(V51CandidateRealGateR915.verifyAuthorizedEnvelopeR24(c,changed));
            var withheld=new V51Models.AuthorizedDecision(V51Enums.DecisionAction.HOLD,auth.rejectCode,auth.selected,
                    auth.decisionId,auth.authorizationHash,auth.artifactBundleHash);
            assertEquals("NOT_AUTHORIZED_BET",V51CandidateRealGateR915.envelopeRefusalR24(c,withheld));
        }
        if(refusal!=null)assertTrue(refusal.matches("[A-Z][A-Z_0-9]{0,95}"));
        assertEquals("ORIGINAL_STORE_REQUIRED",V51CandidateRealGateR915.authorizationRefusalR24(null,c,auth));
        System.out.println("R24_GATE "+test+" "+auth.rejectCode+" "+auth.action+" "+verified);
        if(("NONE".equals(code)!=(auth.action==V51Enums.DecisionAction.BET))
                ||(!"NONE".equals(code)&&verified)||("NONE".equals(code)&&!verified)||!code.equals(auth.rejectCode.name()))
            return test+"="+auth.rejectCode+"/"+auth.action+"/"+verified+" expected "+code+"; ";
        return "";
    }
    @Test public void onlyControlledOriginalMayAct()throws Exception{
        try(Fixture f=new Fixture()){
            var c=rollbackAtCommit(f);
            String errors=observe(f.store,c,"controlled","NONE");
            String reject="MODEL_NOT_PROVEN";
            for(String mode:List.of("NaN","probability0","probability1","nullStore","missingProof","proofMismatch",
                    "legacyLane","ineligible","duplicateDigit","positionRebind","futureInput","missingFeatures","missingChecksum","swappedChecksum")){
                String code="duplicateDigit".equals(mode)?"FIXED_K3_CONTRACT_FAILED":
                    "futureInput".equals(mode)?"HISTORY_NOT_POINT_IN_TIME":reject;
                errors+=observe("nullStore".equals(mode)?null:f.store,changed(c,mode),mode,code);
            }
            f.store.setState(BuildIdentity.STATE_STATUS,"BUILD_IDENTITY_HARD_BLOCK");
            errors+=observe(f.store,c,"buildMismatch",reject);
            assertTrue(BuildIdentity.isBetCompatible(BuildIdentity.verifyAndPersist(f.app,f.store)));
            errors+=observe(f.store,c,"reentry","NONE");
            f.store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_AUTHORITY_REVOKED",db->{
                db.execSQL("INSERT INTO r26_certificate_revocation VALUES(?,'SYNTHETIC_ISOLATION_ONLY',?)",
                        new Object[]{f.certificate,System.currentTimeMillis()});return 0;
            });
            errors+=observe(f.store,c,"revoked",reject);
            assertEquals(0,count(f.db,"SELECT count(*) FROM trades"));
            assertEquals("",errors);
        }
    }
    @Test public void afterDrawBlocksTheExactPreDrawDecision()throws Exception{
        try(Fixture f=new Fixture()){
            var c=rollbackAtCommit(f);
            var d=outcome(f.target,System.currentTimeMillis());
            assertEquals(1,f.store.saveDraws(Collections.singletonList(d)));
            assertEquals("",observe(f.store,c,"afterDraw","MODEL_NOT_PROVEN"));
            assertEquals(0,count(f.db,"SELECT count(*) FROM trades"));
        }
    }
    @Test public void legacyTradeBlocksEvenWithoutACanonicalReceipt()throws Exception{
        try(Fixture f=new Fixture()){
            var c=rollbackAtCommit(f);
            // Historical partial row, with no newer authority, simulated only
            // in a disposable DB. It must block duplicate issuance but cannot
            // acquire a credential, feedback or settlement of its own.
            f.store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_EXISTING_TRADE",db->{
                db.execSQL("INSERT INTO trades(target_issue) VALUES(?)",new Object[]{f.target});
                return 0;
            });
            assertTrue(TradeHistoryR24.any(f.db,f.target));
            assertFalse(CertifiedPredictionR974.hasCanonicalBetR34(f.db,f.target));
            assertEquals("",observe(f.store,c,"tradeExists","DUPLICATE_TRADE"));
            assertEquals(1,count(f.db,"SELECT count(*) FROM trades"));
            assertEquals(0,count(f.db,"SELECT count(*) FROM "+ExactOriginR24.TABLE));
            assertEquals(0,count(f.db,"SELECT count(*) FROM "+ExposureResultR24.TABLE));
            assertFalse(TradeHistoryR24.read(f.db,f.target).exact());
        }
    }

    @Test public void canonicalReceiptBlocksEvenWithoutALegacyTradeRow()throws Exception{
        try(Fixture f=new Fixture()){
            var c=rollbackAtCommit(f);
            f.store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_OCCUPIED",db->{
                db.execSQL("INSERT INTO "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+
                        "(target_issue,game_code,base_issue,position,n1,n2,n3,lane,decision_action,reject_code,bundle_hash,"+
                        "contract_hash,authorization_hash,record_hash,created_at)"+
                        " VALUES(?,?,?,1,1,2,3,'SYNTHETIC','BET','NONE','synthetic','synthetic','synthetic',?,?)",
                        new Object[]{f.target,V51Repository.GAME_CODE,f.base,V51ChecksumEngine.sha256("SEEDED_OBSERVATION"),System.currentTimeMillis()});
                return 0;
            });
            assertTrue(CertifiedPredictionR974.hasCanonicalBetR34(f.db,f.target));
            assertEquals("",observe(f.store,c,"canonicalExists","DUPLICATE_TRADE"));
            assertEquals(0,count(f.db,"SELECT count(*) FROM trades"));
        }
    }}
