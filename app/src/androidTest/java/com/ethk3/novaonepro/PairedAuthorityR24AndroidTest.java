package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.R30DecisionChainAndroidTest.*;

public final class PairedAuthorityR24AndroidTest implements AutoCloseable {
    final Sandbox app=new Sandbox(InstrumentationRegistry.getInstrumentation().getTargetContext());
    final DbStore store=new DbStore(app);
    final SQLiteDatabase db=store.readable();
    public final PairedOwnerR24 world;
    public PairedAuthorityR24AndroidTest()throws Exception{this(false,1,true);}
    public PairedAuthorityR24AndroidTest(boolean full,int planted,boolean permutation)throws Exception{
        if(full){
            long until=System.nanoTime()+2_400_000_000_000L;
            while(!ResearchSchemaCoordinatorR926.ensureToReady(store.coordinatorForResearchR952(),8))
                org.junit.Assert.assertTrue(ResearchSchemaCoordinatorR926.summary(),System.nanoTime()<until);
        }
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R27_ISSUANCE",w->{
            RuntimeSchemaR26.ensure(w);R31FixtureSchemaOwners.installSu1WithinWriterR31(w);
            StrategySchemaSU2.ensure(w);SchemaR27.ensure(w);R30OriginalReceiptFixture.schema(w);
            return 0;
        });
        if(full){
            SchemaDomainCoordinatorR926.prepareResearchFunnelR344(db,store.coordinatorForResearchR952(),()->false);
            // The production coordinator installs freeze and quota objects in
            // bounded lifecycle units, after the ordinary research migration.
            var migration=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"R31_LIFECYCLE_SCHEMA_UNIT");
            for(int i=0;i<400;i++){
                if(store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration,
                        w->LifecycleSchemaR31.advanceWithinMigration(w).ready))break;
            }
            assertTrue("lifecycle owner",LifecycleSchemaR31.ready(db));
            assertTrue("mainline freeze owner",MainlineFreezeProofR31.ready(db));
        }
        OriginalDecisionFixtureR24.drainAfterSchema(store);
        world=new PairedOwnerR24(store,planted,permutation,full&&planted==1&&permutation);
    }
    @Override public void close(){world.close();store.close();remove(app.root);}

    public void exerciseOwner()throws Exception{
        world.semantic();
        world.prefix(1439);
        OriginalDecisionFixtureR24.drainAfterSchema(store);
        String previous=store.getState(BuildIdentity.STATE_STATUS,"");
        String identity=BuildIdentity.verifyAndPersist(store.contextForR26(),store);
        System.out.println("R24_LAB_BUILD prior="+previous+" current="+identity);
        assertTrue(identity,BuildIdentity.isBetCompatible(identity));
        var route=RealConsentR24.Route.R31_R27;
        assertFalse(RealConsentR24.read(db).enabled(route));
        var head=world.head();
        long ingested=System.currentTimeMillis();
        String cert=world.select(head);
        long reviewed=System.currentTimeMillis();
        assertEquals(0,count(db,"SELECT count(*) FROM trades"));
        OriginalDecisionFixtureR24.confirm(store,route,cert);
        assertTrue(RealConsentR24.read(db).enabled(route));
        long consented=System.currentTimeMillis();
        String base=head.issue,target=TargetIssueResolver.next(base).targetIssue;
        long cutoff=TargetIssueResolver.predrawDeadlineWallR20261008(head);
        long ordinal=TargetIssueResolver.sequenceOrdinalSU1(target);
        // These are two independent diagnostic reads in addition to all
        // production checks. Neither value is ever supplied to the owner.
        var diagnostic=new java.util.concurrent.FutureTask<MainlineFreezeProofR31.Authority>(()->{
            var original=MainlineFreezeProofR31.read(db,ordinal,System.currentTimeMillis());
            assertNotNull("original typed proof",original);
            boolean active=MainlineFreezeProofR31.allows(store,original,target,cutoff);
            assertTrue("current activation",active);
            System.out.println("R24_LAB_AUTHORITY frozen="+count(db,"SELECT count(*) FROM r31_mainline_freeze")+
                    " proof="+(original!=null)+" active="+active);
            return original;
        });
        Thread verifier=new Thread(diagnostic,"R35-paired-independent-read");
        verifier.start();
        long beforeSchema=count(db,"PRAGMA schema_version");
        assertEquals(1,count(db,"SELECT count(*) FROM sqlite_master WHERE type='table' AND name='v57_exploration_r83'"));
        System.out.println("R35_PAIRED_HANDOFF ingestAt="+(ingested-head.openTime)
                +" reviewAt="+(reviewed-head.openTime)+" consentAt="+(consented-head.openTime)
                +" submitAt="+(System.currentTimeMillis()-head.openTime));
        V51RuntimeOrchestrator.OutcomeR36 result;
        long observed;
        try{
            result=R342QualificationTestCases.runOriginalAnalysis(store,new Field173NativeEvidence.Checks(),
                    base,target,cutoff,"SYNTHETIC_PAIRED_R24");
            observed=System.currentTimeMillis();
        }finally{
            verifier.join();
        }
        var reviewedProof=diagnostic.get();
        System.out.println("R24_SYNTHETIC_R27_DECISION "+result.runtime.authorized.action+" "+
                result.runtime.authorized.rejectCode+" "+(observed-head.openTime));
        if(result.runtime.authorized.action!=V51Enums.DecisionAction.BET){
            if(result.runtime.contract!=null){
                var contract=result.runtime.contract;
                var gate=CertifiedPredictionR974.evaluate(store,contract.selected,contract.certifiedPrediction);
                System.out.println("R24_LAB_GATE_READ "+gate.code);
            }
            System.out.println("R24_LAB_CHOICE "+UnifiedResearchChoiceR932.currentChoiceReasonCP12(store,target));
            try(var c=db.rawQuery("SELECT dispatch,reason,returned_at,request_at,first_check_at FROM "+
                    SelectionReceiptR24.TABLE+" WHERE target_issue=?",new String[]{target})){
                while(c.moveToNext())System.out.println("R24_LAB_CUT "+c.getString(0)+" "+c.getString(1)+
                        " "+c.getLong(2)+" "+c.getLong(3)+" "+c.getLong(4));
            }
            if(result.runtime.contract!=null)System.out.println("R24_LAB_POLICY "+result.runtime.contract.policy.lane+
                    " "+result.runtime.contract.policy.proofReason+" proof="+(result.runtime.contract.certifiedPrediction!=null));
        }
        world.joinObservations();
        assertEquals(cert,world.auditCertificate(head));
        assertEquals(V51Enums.DecisionAction.BET,result.runtime.authorized.action);
        assertFalse("a committed trade cannot be authorized a second time",
                MainlineFreezeProofR31.allows(store,reviewedProof,target,cutoff));
        assertEquals(beforeSchema,count(db,"PRAGMA schema_version"));
        assertEquals(1,count(db,"SELECT count(*) FROM v57_exploration_r83 WHERE target_issue='"+target+"'"));
        try(var c=db.rawQuery("SELECT reason,returned_at,request_at,first_check_at FROM "+
                SelectionReceiptR24.TABLE+" WHERE target_issue=?",new String[]{target})){
            assertTrue(c.moveToFirst());
            assertEquals(SelectionReceiptR24.VALID,c.getString(0));
            assertTrue(c.getLong(1)<c.getLong(3));
            System.out.println("R24_LAB_RETURN "+c.getString(0)+" at="+c.getLong(1)+
                    " request="+c.getLong(2)+" first="+c.getLong(3));
            assertFalse(c.moveToNext());
        }
        var proof=result.runtime.contract.certifiedPrediction;
        var action=result.runtime.contract.selected.action;
        var auth=result.runtime.authorized.authorizationHash;
        var canonical=result.commit.bundleHash;
        assertEquals(cert,proof.certificate);
        assertFalse(MainlineAdapterR31.verifyWritten(db,proof,action,auth,canonical));
        assertFalse(MainlineAdapterR31.verifyFrozen(store,proof,action));
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R24_AUDIT_NEGATIVES",w->{
            assertFalse(MainlineAdapterR31.verifyWritten(w,proof,action,"wrong",canonical));
            assertFalse(MainlineAdapterR31.verifyWritten(w,proof,action,auth,"wrong"));
            assertFalse(MainlineAdapterR31.verifyWritten(w,proof,null,auth,canonical));
            return 0;
        });
        assertEquals(V51Enums.RejectCode.DUPLICATE_TRADE,
                new DecisionGateEngine().decideV51B12(store,result.runtime.contract).rejectCode);
        R342QualificationTestCases.waitForOpeningR24(cutoff);
        var actual=OriginalGateR24AndroidTest.outcome(target,cutoff);
        OriginalGateR24AndroidTest.settleLive(store,target,actual,route);
        TransferJourneyR24.reach(store,result,observed,actual,route);
        OriginalDecisionFixtureR24.off(store);
        assertFalse(RealConsentR24.read(db).enabled(route));
    }
}
