package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import com.ethk3.novaonepro.*;
import static com.ethk3.novaonepro.strategyv2.ChampionPairR24AndroidTest.map;
import static com.ethk3.novaonepro.strategyv2.ChampionPairR24AndroidTest.execute;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original.ABI;
import org.junit.runner.RunWith;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LateSegmentR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original.FIRST;

@RunWith(AndroidJUnit4.class)
public class ControlSupportR24AndroidTest {
    @Test public void twoSameRoleRecordsAreAmbiguousEvenWithDifferentRegistrationTimes(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setupLive(db);
            String old=add(db,32,1,0),next=add(db,64,2,0);
            db.execSQL("UPDATE r27_live_shadow SET status='CONTROL_I00'");
            db.execSQL("UPDATE r27_live_shadow SET promoted_at=promoted_at+1 WHERE policy_hash=?",new Object[]{next});
            assertNull(LiveShadowsR27.controlId(db,"CONTROL_I00"));
            assertEquals(2,value(db,"SELECT count(*) FROM r27_live_shadow"));
        }
    }
    @Test public void settledRowsCannotBeUsedAsQualificationReceipts()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setupLive(db);
            String a=add(db,32,1,0),b=add(db,64,2,0);
            for(int i=0;i<2;i++){
                record(db,a,i,50,"boot");record(db,b,i,50,"boot");save(db,i);
            }
            for(var batch:LiveShadowsR27.settleOutcomeChunksR31(db,FIRST+1,new long[1],12))
                apply(db,batch,true);
            assertEquals(4,value(db,"SELECT count(*) FROM r27_live_frozen WHERE hit=1"));
            assertEquals(0,value(db,"SELECT count(*) FROM r29_qual_receipt"));
            assertTrue(Double.isNaN(LiveShadowsR27.paired(db,a,b)));
        }
    }

    /** Deterministic planted signal for checking admission only. A genuine
     * historical reader pays for all three traces against an isolated ledger. */
    static Map<String,Object> transitionArm(){
        var law=PolicyAstR27.op("zscore",PolicyAstR27.leaf("trans1"));
        var spec=new PolicySpecR27(law,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                new PolicySpecR27.Meta("I03","GENERATE",List.of(),0,9,"conditional transition fixture"));
        assertTrue(FormulaMechanismR24.structural(spec));
        assertTrue(FormulaMechanismR24.applicationInput(spec));
        return map("spec",spec.fullJson(),"tau",1.0,"kind","MAIN","seed",0L);
    }
    /** Separate isolated distribution for the owner wiring test. The earlier
     * periodic law is retained as a failed calibration control. This generator
     * has no access to a forecast, action, gates, scores or later labels. */
    static int[] mixture35(StatsR27.SplitMix rng,int planted){
        int[] row=ReplayDatasetR27.randomPermutation(rng);
        if(rng.nextInt(16)!=0)for(int j=1;j<10;j++)if(row[j]==planted){
            row[j]=row[0];row[0]=planted;break;
        }
        return row;
    }
    static Map<String,Object> mixtureArm35(){
        // Historical failure control. The reciprocal treats tau as a divisor,
        // which gives 9.157:1 under the production logit multiplier. Retained
        // with both mandatory ablations and its original two seed streams.
        double tau=(10./3.)/Math.log(151.);
        var law=PolicyAstR27.op("zscore",PolicyAstR27.op("add",
                PolicyAstR27.leaf("trans1"),PolicyAstR27.leaf("freq",1,128)));
        var spec=new PolicySpecR27(law,1,PolicySpecR27.Rule.ALWAYS,0,1,tau,false,0,0,
                new PolicySpecR27.Meta("I03","GENERATE",List.of(),0,9,"iid mixture control"));
        assertTrue(FormulaMechanismR24.structural(spec));
        assertTrue(FormulaMechanismR24.applicationInput(spec));
        return map("spec",spec.fullJson(),"tau",tau,"kind","MAIN","seed",0L);
    }
    static Map<String,Object> singleMixture35(){
        // Independent isolation case. The generator has fixed odds 151:1,
        // and zscore of an ideal one-hot vector gives a logit gap of 10/3.
        // No fitting or correction from future labels.
        double tau=Math.log(151.)/(10./3.);
        var law=PolicyAstR27.op("zscore",PolicyAstR27.leaf("trans1"));
        var spec=new PolicySpecR27(law,1,PolicySpecR27.Rule.ALWAYS,0,1,tau,false,0,0,
                new PolicySpecR27.Meta("I03","GENERATE",List.of(),0,9,"one-step transition control"));
        assertTrue(FormulaMechanismR24.structural(spec));
        assertTrue(FormulaMechanismR24.applicationInput(spec));
        return map("spec",spec.fullJson(),"tau",tau,"kind","MAIN","seed",0L);
    }
    static FrozenConfirmationR30.Task confirmed(SQLiteDatabase db)throws Exception{
        return confirmed(db,System.currentTimeMillis()-2000);
    }
    static FrozenConfirmationR30.Task confirmed(SQLiteDatabase db,long open)throws Exception{
        return confirmed(db,open,false);
    }
    static FrozenConfirmationR30.Task confirmed(SQLiteDatabase db,long open,boolean preregister)throws Exception{
        return confirmed(db,open,preregister,false);
    }
    static FrozenConfirmationR30.Task confirmed(SQLiteDatabase db,long open,boolean preregister,boolean installed)throws Exception{
        return confirmed(db,open,preregister,installed,1,false);
    }
    static FrozenConfirmationR30.Task confirmed(SQLiteDatabase db,long open,boolean preregister,boolean installed,int planted,boolean permutation)throws Exception{
        return confirmed(db,open,preregister,installed,planted,permutation,FIRST,false);
    }
    static FrozenConfirmationR30.Task confirmed(SQLiteDatabase db,long open,boolean preregister,boolean installed,
                                                  int planted,boolean permutation,long firstOrdinal,boolean withTransition)throws Exception{
        return confirmed(db,open,preregister,installed,planted,permutation,firstOrdinal,withTransition,false);
    }
    static FrozenConfirmationR30.Task confirmed(SQLiteDatabase db,long open,boolean preregister,boolean installed,
                     int planted,boolean permutation,long firstOrdinal,boolean withTransition,boolean single)throws Exception{
        assertFalse(single&&!withTransition);
        db.execSQL(HoldoutLedgerR27.CONFIRM_DDL);
        if(!installed)CalibrationVersionR24AndroidTest.Original.schema(db);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        var rng=new StatsR27.SplitMix(single?351011:419);
        for(int i=-2520;i<0;i++){
            int[] numbers=withTransition?mixture35(rng,planted):ReplayDatasetR27.randomPermutation(rng);
            if(!withTransition&&(!installed||i%4!=0))for(int j=1;j<10;j++)if(numbers[j]==planted){numbers[j]=numbers[0];numbers[0]=planted;break;}
            var d=CalibrationVersionR24AndroidTest.Original.sample(i,numbers);
            d.issue=com.ethk3.novaonepro.TargetIssueResolver.fromSequenceOrdinalSU1(firstOrdinal+i);
            d.openTime=open+(i+1)*60_000L;d.fetchTime=d.openTime+10;
            if(installed||i==-1)RollingFixtureR24.save(db,d);
            rows.add(new ReplayDatasetR27.Row(d.issue,firstOrdinal+i,d.numbers,d.openTime,d.fetchTime,
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        var data=ReplayDatasetR27.of(rows);
        SplitR27 split=SplitR27.of(data,null);assertTrue(split.holdoutAvailable);
        if(installed){
            long revision=SchemaR27.liveSourceRevision(db),at=open+100;
            var pin=new ResearchWriteQueueR27.Batch();
            ResearchInputPinR30R1.append(pin,data,revision,at);
            ReplayKnowledgeStoreR31.appendR31(pin,data,revision,"NEW_INPUT_PINNED",at);
            pin.add("INSERT INTO r27_replay_dataset VALUES(?,?,?,?,?,?,?,?)",data.datasetHash,data.issues[0],
                    data.issues[data.size()-1],data.size(),data.segments(),split.describe(),at,1);
            apply(db,pin,true);
        }
        var selection=ChampionPairR24AndroidTest.selection();
        selection.put("datasetHash",data.datasetHash);selection.put("split",split.describe());
        PairedEnrollmentR24.cuts(selection,data,split);
        var uniform=new IdeaI00RandomBaselineR27().generate(new StatsR27.SplitMix(1501),null);
        var random=map("kind","I00","seed",0L,"tau",1.0,"spec",uniform.fullJson(),"evaluationDatasetHash",data.datasetHash);
        String shuffledData=ReplayEvaluatorR27.shuffledDataset(data,split.trainFrom,split.selectTo,33L).datasetHash;
        assertNotEquals(shuffledData,data.datasetHash);
        var nullSpec=new PolicySpecR27(PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",2,32)),2,
                PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,new PolicySpecR27.Meta("I01","GENERATE",List.of(),3,33,"shuffled search fixture"));
        var shuffled=map("kind","NULL","tau",1.0,"seed",33L,"spec",nullSpec.fullJson(),"evaluationDatasetHash",shuffledData);
        // The frequency-only arm is a descriptive negative and remains in the original
        // control cases. For a positive issuer freeze a conditional transition law before
        // the independent confirmation, with the same position, seed and calendar.
        var champion=single?singleMixture35():withTransition?mixtureArm35():ChampionPairR24AndroidTest.arm(32);
        var t=FrozenConfirmationR30.Task.parse(JsonR27.write(map("dataset",data.datasetHash,"sourceCommit",BuildConfig.SOURCE_COMMIT_R26,
                "generation",3,"block",split.holdoutBlock,"from",split.holdoutFrom,"to",split.holdoutTo,"frozenAt",open+200,
                "champion",champion,"i00",random,"nullRequired",true,"null",shuffled,
                "selectionProcessR31",selection,"researchSemanticHash",FrozenConfirmationR30.currentSemantics())));
        assertTrue(PairedEnrollmentR24.exactPacket(t,data));
        assertTrue(ControlOriginR24.complete(t));
        var frozen=new ResearchWriteQueueR27.Batch();
        FrozenConfirmationStoreR30.freeze(frozen,t,data);
        if(preregister)LineageDecisionR24AndroidTest.offer(db,frozen,t,data,installed?open+250:0,permutation);
        apply(db,frozen,true);
        var original=FrozenConfirmationStoreR30.originalDataset(db,t);
        var ledger=new HoldoutLedgerR27();
        ledger.setConfirmPersistence(r->execute(db,"CONFIRM_READ",ConfirmReadStoreR30.reservation(r)));
        try(var features=new FeatureCacheR27(original);var ctx=new EvalContextR27(features,split,null)){
            var result=FrozenConfirmationR30.evaluate(t,ctx,ledger,
                    FrozenConfirmationStoreR30.evidence(db,(op,b)->execute(db,op,b)));
            assertTrue(String.valueOf(result.report.get("reason")),result.verified);
            assertNotNull(result.report.get(ControlOriginR24.KEY));
            var b=new ResearchWriteQueueR27.Batch();
            FrozenConfirmationStoreR30.complete(b,t,result);
            apply(db,b,true);
        }
        assertEquals(1,ledger.exposures(t.block));assertEquals(2,ledger.controlExposures(t.block));
        assertNotNull(ControlOriginR24.read(db,t));
        return t;
    }
    static void serve(SQLiteDatabase db)throws Exception{
        RuntimeR27.serveRegistrationR24(db,32,null,s->ABI,(op,b)->execute(db,op,b));
    }
    @Test public void oneIndependentConfirmationRegistersBothIdentitiesBeforeTheCandidate()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var t=confirmed(db);
            var plan=new ControlRegistryR24.Plan(db,t,s->ABI);
            assertTrue("control plan",plan.valid());
            assertTrue("control source identity "+JsonR27.write(t.selectionProcessR31),
                    plan.source.current(db,t,System.currentTimeMillis(),RuntimeR27.latestIssue(db),FIRST));
            serve(db);serve(db);
            assertEquals(ChampionPairR24AndroidTest.scalar(db,"SELECT registration_state||'/'||dependency_kind FROM r30_frozen_confirm"),1,seats(db));
            assertEquals(2,value(db,"SELECT count(*) FROM r27_eprocess WHERE state='CONTROL_NOT_ELIGIBLE'"));
            var scope=ControlRegistryR24.scope(db,t.champion.policyHash);
            assertNotNull(scope);
            // The historical confirmation can take longer than the first
            // minute under software emulation. Registration must never claim
            // a slot whose strict five-second lead has already elapsed.
            long opened=t.frozenAt-200;
            long expected=FIRST+Math.floorDiv(scope.at-opened+5000,60000);
            assertEquals(expected,scope.first);
            assertEquals(expected,scope.pair.random.first);assertEquals(expected,scope.pair.shuffled.first);
            assertEquals(scope.at,scope.pair.random.at);assertEquals(scope.at,scope.pair.shuffled.at);
            assertTrue(opened+60000L*(scope.first-FIRST+1)-scope.at>5000);
            assertEquals(t.key,scope.task);
            assertEquals(t.i00.policyHash,scope.pair.random.policy);
            assertEquals(t.nullPolicy.policyHash,scope.pair.shuffled.policy);
            assertTrue(scope.pair.random.index<3&&scope.pair.shuffled.index<3);
            assertEquals(3,ClosedSegmentR24.read(db,scope.id).globalIndex);
            assertEquals(3,value(db,"SELECT count(*) FROM r27_eprocess WHERE n=0"));
            assertEquals(0,value(db,"SELECT count(*) FROM r29_qual_receipt"));
            assertEquals(0,value(db,"SELECT count(*) FROM r27_certificate"));
            for(String sql:new String[]{"UPDATE r27_live_shadow SET semantic_abi='swap' WHERE status='CONTROL_NULL'",
                    "UPDATE r27_live_shadow SET temperature=1.1 WHERE status='CONTROL_I00'",
                    "UPDATE r27_live_shadow SET status='CONTROL_I00' WHERE status='CONTROL_NULL'",
                    "UPDATE r30_confirm_read SET range_to=range_to-1 WHERE control=1",
                    "UPDATE r30_confirm_trace SET trace_json='{}'",
                    "UPDATE r30_frozen_confirm SET packet_json='{}'",
                    "DELETE FROM r30_confirm_dataset"}){
                db.beginTransaction();
                try{db.execSQL(sql);assertNull(sql,ControlRegistryR24.scope(db,scope.id));}
                finally{db.endTransaction();}
                assertNotNull(ControlRegistryR24.scope(db,scope.id));
            }
            db.execSQL("UPDATE r27_live_shadow SET status='ARCHIVED' WHERE status='CONTROL_NULL'");
            db.execSQL("INSERT INTO r27_live_shadow SELECT 'newer',spec_json,temperature,bias,global_index+100,'CONTROL_NULL',"+
                    "reason,promoted_at+1,updated_at+1,through_ordinal,base_policy,semantic_abi FROM r27_live_shadow WHERE status='ARCHIVED'");
            assertNull(ControlRegistryR24.scope(db,scope.id));
        }
    }
}
