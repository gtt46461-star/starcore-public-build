package com.ethk3.novaonepro;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Isolated Android mechanics tests. Seeded certificates never count as natural quality or device endurance. */
@RunWith(AndroidJUnit4.class)
public final class R30DecisionChainAndroidTest {
    static final class Sandbox extends Application {
        final File root;final String prefix="r30-synthetic-decision-"+UUID.randomUUID();
        Sandbox(Context base){attachBaseContext(base);root=new File(base.getCacheDir(),prefix);if(!root.mkdirs())throw new IllegalStateException("sandbox");}
        File dir(String name){File f=new File(root,name);if(!f.isDirectory()&&!f.mkdirs())throw new IllegalStateException("sandbox directory");return f;}
        @Override public Context getApplicationContext(){return this;}
        @Override public Context createDeviceProtectedStorageContext(){return this;}
        @Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(prefix+"-"+name,mode);}
        @Override public File getFilesDir(){return dir("files");}
        @Override public File getCacheDir(){return dir("cache");}
        @Override public File getDatabasePath(String name){return new File(dir("databases"),name);}
        @Override public ApplicationInfo getApplicationInfo(){ApplicationInfo info=new ApplicationInfo(super.getApplicationInfo());info.dataDir=root.getPath();return info;}
        @Override public SQLiteDatabase openOrCreateDatabase(String name,int mode,SQLiteDatabase.CursorFactory factory){return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name),factory);}
        @Override public SQLiteDatabase openOrCreateDatabase(String name,int mode,SQLiteDatabase.CursorFactory factory,DatabaseErrorHandler handler){return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name).getPath(),factory,handler);}
        @Override public boolean deleteDatabase(String name){return SQLiteDatabase.deleteDatabase(getDatabasePath(name));}
    }
    static final class Fixture implements AutoCloseable {
        final Sandbox app=new Sandbox(InstrumentationRegistry.getInstrumentation().getTargetContext());final DbStore store=new DbStore(app);final SQLiteDatabase db=store.readable();
        final ArrayList<Models.Draw> history=new ArrayList<>();final String base="202610310240",target="202610310241";final long seq=TargetIssueResolver.sequenceOrdinalSU1(target);
        final String certificate;
        final ModelGenomeSU2 genome;
        final long deadline;
        Fixture()throws Exception {this(false);}
        Fixture(boolean full)throws Exception {
            if(full){
                long limit=System.nanoTime()+2_400_000_000_000L;
                while(!ResearchSchemaCoordinatorR926.ensureToReady(store.coordinatorForResearchR952(),8)){
                    assertTrue(ResearchSchemaCoordinatorR926.summary(),System.nanoTime()<limit);
                }
            }
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R30_DECISION_SCHEMA",w->{RuntimeSchemaR26.ensure(w);R31FixtureSchemaOwners.installSu1WithinWriterR31(w);StrategySchemaSU2.ensure(w);SchemaR27.ensure(w);R30OriginalReceiptFixture.schema(w);return 0;});
            OriginalDecisionFixtureR24.localCredential(app);
            OriginalDecisionFixtureR24.drainAfterSchema(store);
            CertificateSU2.Authority authority=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                    "SYNTHETIC_R24_COHORT_ISSUER",w->{
                        try{return CohortFinalR24AndroidTest.originalGateFixture(w,System.currentTimeMillis());}
                        catch(Exception failure){throw new IllegalStateException("R24_COHORT_ISSUER",failure);}
                    });
            certificate=authority.certificate;
            try(Cursor row=db.rawQuery("SELECT canonical_text FROM su2_model_genome WHERE genome_key=?",
                    new String[]{authority.genome})){
                assertTrue(row.moveToFirst());genome=ModelGenomeSU2.parse(row.getString(0));
                assertEquals(authority.genome,genome.key());assertFalse(row.moveToNext());
            }
            long latest=System.currentTimeMillis();
            for(int i=1;i<=240;i++){Models.Draw d=new Models.Draw();d.issue=String.format(Locale.ROOT,"20261031%04d",i);d.openTime=latest-(240-i)*60000L;d.fetchTime=d.openTime+500;for(int p=0;p<10;p++)d.numbers[p]=(p+i-1)%10+1;history.add(d);}
            // Seed old history first. The 240th draw is a separate live input with both original clocks.
            assertEquals(239,store.saveDraws(history.subList(0,239)));
            assertEquals("0",store.getState(RealAuthoritySU2.USER_SWITCH,"0"));
            OriginalDecisionFixtureR24.confirm(store,RealConsentR24.Route.SU2,certificate);
            Models.Draw current=history.get(239);
            // Keep the immutable period agreed at consent. Saving 239 past rows
            // and reviewing a candidate consumes time, but only moves receipt time.
            current.fetchTime=System.currentTimeMillis();
            assertEquals(TargetIssueResolver.predrawDeadlineWallR20261008(history.get(238)),current.openTime);
            assertTrue(current.fetchTime>=current.openTime);
            assertEquals(1,store.saveDraws(Collections.singletonList(current)));
            deadline=TargetIssueResolver.predrawDeadlineWallR20261008(store.getLatestDraw());
            long sourceStarted=android.os.SystemClock.elapsedRealtime();
            String sourceRequest=FetchLedgerR925.begin(store,"SYNTHETIC_FIXTURE","https://127.0.0.1/SYNTHETIC_NOT_NETWORK_OR_NATURAL");assertFalse(sourceRequest.isEmpty());
            ApiClient.RawHttpResult source=new ApiClient.RawHttpResult();source.ok=true;source.httpCode=200;
            source.body=new org.json.JSONObject(Collections.singletonMap("SYNTHETIC_NOT_NETWORK_OR_NATURAL",base)).toString();
            FetchLedgerR925.complete(store,sourceRequest,android.os.SystemClock.elapsedRealtime()-sourceStarted,source);
            FetchLedgerR925.payload(store,sourceRequest,"SYNTHETIC_FIXTURE_NOT_NETWORK_OR_NATURAL",base,true,"SYNTHETIC_INPUT_MECHANICS_ONLY");
            try(Cursor receipt=db.rawQuery("SELECT status,payload_hash,first_available_at,received_at FROM "+SchemaRevisionR925.TABLE_FETCH_LEDGER+" WHERE request_id=?",new String[]{sourceRequest})){
                assertTrue(receipt.moveToFirst());assertEquals("HTTP_PAYLOAD_ACCEPTED",receipt.getString(0));assertEquals(V51ChecksumEngine.sha256(source.body),receipt.getString(1));assertTrue(receipt.getLong(2)>0);assertTrue(receipt.getLong(3)>=receipt.getLong(2));
            }
            assertEquals("1",store.getState(RealAuthoritySU2.USER_SWITCH,"0"));
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(DataOutputStream out=new DataOutputStream(bytes)){for(int i=0;i<100;i++)out.writeFloat(.1f);}
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R30_CERTIFICATE_AND_FORECAST",w->{
                long now=System.currentTimeMillis();String key=genome.key();
                w.execSQL("INSERT INTO su2_mainline_choice VALUES(?,?,1,0,'R30_SYNTHETIC',?,?)",new Object[]{seq,"SU2:"+key,seq-1,now});
                com.ethk3.novaonepro.strategyv2.Su2OriginalR24AndroidTest.bindControlled(w,key,seq,now,deadline,
                        EventFrameBuilderSU1.generation(w),bytes.toByteArray());
                return 0;
            });
            assertTrue("SU2 preflight, remaining="+(deadline-System.currentTimeMillis()),RealAuthoritySU2.allows(store,candidate(),certificate,target,deadline));
        }
        String candidate(){return CertificateSU2.PREFIX+genome.key();}
        @Override public void close(){store.close();remove(app.root);}
    }
    static void remove(File file){File[] children=file.listFiles();if(children!=null)for(File child:children)remove(child);if(file.exists()&&!file.delete())throw new IllegalStateException("synthetic cleanup");}
    static long count(SQLiteDatabase db,String sql){try(Cursor c=db.rawQuery(sql,null)){return c.moveToFirst()?c.getLong(0):0;}}
    static String authorityTraceR24(V51RuntimeResult r) {
        if(r==null||r.authorized==null||r.contract==null||r.contract.policy==null)return "INCOMPLETE";
        var q=r.opportunityAuditR922;
        return "reject="+r.authorized.rejectCode+" lane="+r.contract.policy.lane
                +" proof="+(r.contract.certifiedPrediction!=null)
                +(q==null?" gate=ABSENT":" gate="+q.gateCode+" eligible="+q.gateEligible
                    +" governed="+q.governanceApplied+" influence="+q.controlledInfluenceEligible);
    }
    static V51RuntimeOrchestrator.OutcomeR36 originalOwnerAttempt(Fixture f,String label)throws Exception{
        String identity=BuildIdentity.verifyAndPersist(f.app,f.store);assertTrue(identity,BuildIdentity.isBetCompatible(identity));
        AnalysisRequestStoreR36 requests=new AnalysisRequestStoreR36(f.store);
        AnalysisSingleFlightR36.Request request=requests.ensurePending(f.base,f.target,f.deadline,label);
        AnalysisSingleFlightR36.SubmitResult submit=AnalysisSingleFlightR36.shared().submit(request);assertTrue(submit.startNow);
        AnalysisSingleFlightR36.Lease lease=submit.lease;assertNotNull(lease);lease.bindCurrentThread();
        RuntimeResourceAuditR927.Scope resources=null;boolean committed=false;
        try{
            request=requests.claim(request,lease.ownerId,System.currentTimeMillis());assertNotNull(request);
            lease.token.claimDurablePulse(System.currentTimeMillis(),true);resources=RuntimeResourceAuditR927.begin(f.store,lease);
            V51RuntimeInputR36 input=V51RuntimeInputR36.freeze(f.history,request);request=requests.bindHistoryHash(request,input.historyHash,lease.ownerId);
            V51RuntimeOrchestrator.OutcomeR36 outcome=V51AutoFetchBridge.runR36(f.store,input,request,lease);
            assertNotNull(outcome);assertNotNull(outcome.runtime);committed=outcome.commit!=null&&outcome.commit.success;return outcome;
        }finally{try{RuntimeResourceAuditR927.finish(f.store,resources,committed,"SYNTHETIC_ORIGINAL_OWNER_TEST");}finally{AnalysisSingleFlightR36.shared().releaseAndTakeNext(lease);}}
    }

    @Test public void correctionRevokesAndNextAuthorityReadRejectsWithinFiveSeconds()throws Exception {
        try(Fixture f=new Fixture()) {
            try {
                f.store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R30_REVOCATION_ROLLBACK",w->{
                    w.execSQL("UPDATE draws SET n1=n2,n2=n1 WHERE issue=?",new Object[]{f.base});
                    assertNull("Revoked in the same source transaction",CertificateSU2.read(w,f.genome.key(),System.currentTimeMillis()));
                    throw new IllegalStateException("SYNTHETIC_EXPECTED_REVOCATION_ROLLBACK");
                });
                fail("Rollback injection missing");
            }catch(RuntimeException expected){boolean injected=false;for(Throwable t=expected;t!=null;t=t.getCause()){if(String.valueOf(t.getMessage()).contains("SYNTHETIC_EXPECTED_REVOCATION_ROLLBACK"))injected=true;if(t.getCause()==t)break;}assertTrue("Specific rollback injection must be preserved",injected);}
            assertTrue("Source and revocation roll back together",RealAuthoritySU2.allows(f.store,f.candidate(),f.certificate,f.target,f.deadline));
            long start=android.os.SystemClock.elapsedRealtime();
            f.store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R30_REVISION_COMMIT",w->{w.execSQL("UPDATE draws SET n1=n2,n2=n1 WHERE issue=?",new Object[]{f.base});return 0;});
            assertFalse(RealAuthoritySU2.allows(f.store,f.candidate(),f.certificate,f.target,f.deadline));
            long elapsed=android.os.SystemClock.elapsedRealtime()-start;assertTrue("Actual Android revoke-to-reject ms="+elapsed,elapsed<=5000);
            assertEquals("R30_SOURCE_REVISION_REQUIRES_NEW_FUTURE_BINDING",CertificateSU2.maintain(f.store,f.seq));
            assertEquals(1,count(f.db,"SELECT count(*) FROM su2_certificate"));
            System.out.println("R30_ANDROID_REVOCATION|SAME_TX_ROLLBACK|ACTUAL_NEXT_AUTHORITY_REJECT|MS="+elapsed+"|OLD_EVIDENCE_REISSUE_BLOCKED|ANDROID_TEST_ENVIRONMENT_NOT_PHYSICAL_ACCEPTANCE|PASS");
        }
    }
    @Test public void originalOwnerPositiveAndIndependentNegativeAuthorities()throws Exception {
        // Each independent counterexample starts with an allowed original lane and no previous REAL.
        String selected=InstrumentationRegistry.getArguments().getString("r30DecisionMode","positive");
        assertTrue("one explicit process per original-owner fixture",Arrays.asList("positive","expired","missing-freeze","existing-real","user-off").contains(selected));
        List<String> cases=selected.equals("positive")?Collections.emptyList():Collections.singletonList(selected);
        for(String mode:cases)try(Fixture f=new Fixture()){
            assertEquals(0,count(f.db,"SELECT count(*) FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" WHERE decision_action='BET'"));
            if(mode.equals("user-off"))OriginalDecisionFixtureR24.off(f.store);
            else f.store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R30_"+mode,w->{
                if(mode.equals("expired"))w.execSQL("UPDATE su2_certificate SET expires_at=issued_at+1 WHERE certificate_id=?",new Object[]{f.certificate});
                // Loss injection affects only this disposable synthetic database.
                if(mode.equals("missing-freeze"))w.execSQL("DELETE FROM r26_frozen WHERE policy_hash=?",new Object[]{f.genome.key()});
                if(mode.equals("existing-real"))w.execSQL("INSERT INTO "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+"(target_issue,game_code,base_issue,position,n1,n2,n3,lane,decision_action,reject_code,bundle_hash,contract_hash,authorization_hash,record_hash,created_at) VALUES(?,'Binance1-PK10',?,1,1,2,3,'SYNTHETIC','BET','NONE','synthetic','synthetic','synthetic',?,?)",new Object[]{f.target,f.base,HashingSU1.text("SYNTHETIC_EXISTING_REAL"),System.currentTimeMillis()});return 0;
            });
            assertFalse(mode,RealAuthoritySU2.allows(f.store,f.candidate(),f.certificate,f.target,f.deadline));
            if(!mode.equals("existing-real")){
                V51RuntimeOrchestrator.OutcomeR36 rejected=originalOwnerAttempt(f,"R30_SYNTHETIC_NEGATIVE_"+mode);
                if(rejected.runtime.authorized!=null)assertNotEquals(mode,V51Enums.DecisionAction.BET,rejected.runtime.authorized.action);
                assertEquals(mode,0,count(f.db,"SELECT count(*) FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" WHERE decision_action='BET'"));
                assertNull(mode,f.store.getTradeByTargetIssue(f.target));
                System.out.println("R30_ANDROID_ORIGINAL_OWNER_NEGATIVE|"+mode+"|NO_REAL|runtime_success="+rejected.runtime.success+"|SYNTHETIC");
            }
            System.out.println("R30_ANDROID_INDEPENDENT_AUTHORITY_REJECT|"+mode+"|SYNTHETIC");
        }
        if(!selected.equals("positive"))return;
        try(Fixture f=new Fixture()) {
            String identity=BuildIdentity.verifyAndPersist(f.app,f.store);assertTrue(identity,BuildIdentity.isBetCompatible(identity));
            AnalysisRequestStoreR36 requests=new AnalysisRequestStoreR36(f.store);AnalysisSingleFlightR36.Request request=requests.ensurePending(f.base,f.target,f.deadline,"R30_SYNTHETIC_LEGAL_POSITIVE");
            AnalysisSingleFlightR36.SubmitResult submit=AnalysisSingleFlightR36.shared().submit(request);assertTrue(submit.startNow);AnalysisSingleFlightR36.Lease lease=submit.lease;assertNotNull(lease);lease.bindCurrentThread();
            RuntimeResourceAuditR927.Scope resources=null;boolean committed=false;
            try {
                request=requests.claim(request,lease.ownerId,System.currentTimeMillis());assertNotNull(request);lease.token.claimDurablePulse(System.currentTimeMillis(),true);resources=RuntimeResourceAuditR927.begin(f.store,lease);V51RuntimeInputR36 input=V51RuntimeInputR36.freeze(f.history,request);request=requests.bindHistoryHash(request,input.historyHash,lease.ownerId);
                V51RuntimeOrchestrator.OutcomeR36 outcome=V51AutoFetchBridge.runR36(f.store,input,request,lease);
                committed=outcome.commit!=null&&outcome.commit.success;
                assertTrue(outcome.runtime.success);assertTrue(outcome.commit.success);
                assertNotNull("The selected valid SU2 certificate must reach the existing typed proof",outcome.runtime.contract.certifiedPrediction);
                assertEquals("Original gate "+authorityTraceR24(outcome.runtime),V51Enums.DecisionAction.BET,outcome.runtime.authorized.action);
                assertEquals(1,count(f.db,"SELECT count(*) FROM r30_decision_explain WHERE original_allow=1 AND explain_allow=1"));assertEquals(0,count(f.db,"SELECT count(*) FROM r30_decision_mismatch WHERE direction='ORIGINAL_MORE_PERMISSIVE'"));
                try(Cursor receipts=f.db.rawQuery("SELECT e.trade_id,e.proof_hash,q.proof_hash,e.authorization_hash,q.authorization_hash,q.selected_hit_p,t.final_p FROM r974_exact_real_receipt e JOIN research_exact_probability_f05 q ON q.target_issue=e.target_issue AND q.trade_id=e.trade_id JOIN trades t ON t._id=e.trade_id AND t.target_issue=e.target_issue WHERE e.target_issue=?",new String[]{f.target})){
                    assertTrue("Original REAL and exact probability receipts must commit with the actual trade",receipts.moveToFirst());
                    assertTrue(receipts.getLong(0)>0);assertEquals(receipts.getString(1),receipts.getString(2));assertEquals(receipts.getString(3),receipts.getString(4));
                    assertEquals(outcome.runtime.contract.certifiedPrediction.selectedHitP,receipts.getDouble(5),0);assertEquals(receipts.getDouble(5),receipts.getDouble(6),0);assertFalse(receipts.moveToNext());
                }
                assertFalse("Canonical REAL must close the target",RealAuthoritySU2.allows(f.store,f.candidate(),f.certificate,f.target,f.deadline));
                V51Models.AuthorizedDecision duplicate=new DecisionGateEngine().decideV51B12(f.store,outcome.runtime.contract);assertNotEquals(V51Enums.DecisionAction.BET,duplicate.action);
                System.out.println("R30_ANDROID_ORIGINAL_OWNER_POSITIVE|1200_ACTIONS|CERTIFICATE_FROZEN_MAINLINE_REAL|EXPLAIN_MATCH|CANONICAL_DUPLICATE_REJECTED|SYNTHETIC_NOT_NATURAL_OR_PHYSICAL_QUALITY|PASS");
            }finally{try{RuntimeResourceAuditR927.finish(f.store,resources,committed,"SYNTHETIC_ORIGINAL_OWNER_POSITIVE");}finally{AnalysisSingleFlightR36.shared().releaseAndTakeNext(lease);}}
        }
    }
}
