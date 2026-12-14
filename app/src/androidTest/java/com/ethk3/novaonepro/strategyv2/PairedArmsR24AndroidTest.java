package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.strategyv2.ChampionPairR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.ImprovementStoreR31.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PairedArmsR24AndroidTest {
    @SuppressWarnings("unchecked")
    static FrozenConfirmationR30.Task change(FrozenConfirmationR30.Task t,String k,long v){
        var m=(Map<String,Object>)JsonR27.parse(t.json());
        ((Map<String,Object>)m.get("selectionProcessR31")).put(k,v);
        return FrozenConfirmationR30.Task.parse(JsonR27.write(m));
    }
    @Test public void noReuseOfTheSelectionIntervalAsAFutureBlock(){
        try(SQLiteDatabase db=open()){
            long head=TargetIssueResolver.sequenceOrdinalSU1(RuntimeR27.latestIssue(db));
            var overlapping=change(task(128,32),"selectedThrough",head+2L*WINDOW);
            tx(db,()->registerWithin(db,overlapping,BASE));
            assertEquals(0,count(db,"r31_improvement_registration"));
            assertEquals("SELECTION_OR_CONFIRMATION_REUSED",scalar(db,"SELECT result FROM "+ChampionPairR24.TABLE));
        }
    }

    static void publicationTables(SQLiteDatabase db){
        for(String ddl:AtomNetPublicationR31.DDL)
            if(ddl.startsWith("CREATE TABLE IF NOT EXISTS r31_atomnet_publication("))db.execSQL(ddl);
        db.execSQL(FutureModelRegistrationR34.DEFINITION);
        db.execSQL(FutureModelRegistrationR34.GUARD);
    }
    @SuppressWarnings("unchecked")
    static FrozenConfirmationR30.Task dynamic(){
        var m=(Map<String,Object>)JsonR27.parse(task(128,32).json());
        var term=PolicyAstR27.leaf("model_surface",1);
        var spec=new PolicySpecR27(PolicyAstR27.op("zscore",term),1,PolicySpecR27.Rule.ALWAYS,
                0,1,1,false,0,0,new PolicySpecR27.Meta("I01","GENERATE",Collections.emptyList(),0,17,"queue"));
        m.put("champion",map("spec",spec.fullJson(),"tau",1.0,"kind","MAIN","seed",0L));
        return FrozenConfirmationR30.Task.parse(JsonR27.write(m));
    }
    @Test public void dynamicArmCannotFloatToALaterLearnerOrOutliveItsActualWeights()throws Exception{
        try(SQLiteDatabase db=open()){
            publicationTables(db);
            var t=dynamic();assertTrue(PairedEnrollmentR24.needsModel(t));
            tx(db,()->registerWithin(db,t,BASE));
            assertEquals(0,count(db,"r31_improvement_registration"));
            assertEquals("DYNAMIC_MODEL_NOT_FROZEN",scalar(db,"SELECT result FROM "+ChampionPairR24.TABLE));
            var ref=RegistrationQueueR24AndroidTest.publish(db,3);
            tx(db,()->registerWithin(db,t,BASE,ref));
            assertEquals(1,count(db,"r31_improvement_registration"));
            assertEquals(1,count(db,FutureModelRegistrationR34.TABLE));
            String id=scalar(db,"SELECT child_runtime_id FROM r31_improvement_registration");
            long from=Long.parseLong(scalar(db,"SELECT window_from FROM r31_improvement_registration"));
            draw(db,TargetIssueResolver.fromSequenceOrdinalSU1(from-1),BASE-100,BASE-99);
            assertTrue(routePair(db,(op,batch)->execute(db,op,batch)));
            var arms=LiveShadowsR27.shadows(db,LiveShadowsR27.PAIR_STATES);
            String hash=pairSnapshot(db,arms,from);assertNotNull(hash);assertEquals(2,arms.size());
            var later=RegistrationQueueR24AndroidTest.publish(db,7);
            assertNotEquals(later.modelHash,ref.modelHash);
            assertEquals(hash,pairSnapshot(db,arms,from));
            assertArrayEquals(ref.weights(),FutureModelRegistrationR34.read(db,id).weights());
            var batch=freeze(db,arms,from,hash);
            assertEquals(0,(int)batch.before.call(db));
            db.execSQL("UPDATE r31_atomnet_publication SET weights_ref=? WHERE model_hash=?",
                    new Object[]{later.weights(),ref.modelHash});
            assertFalse(permitsPairFreeze(db,id,from));
            assertNull(pairSnapshot(db,arms,from));
            assertEquals(-1,(int)batch.before.call(db));
            try{execute(db,"OBSERVE_PAIR_FREEZE",batch);fail("writer accepted mixed model");}
            catch(IllegalStateException denied){assertTrue(denied.toString(),denied.toString().contains("R27_WRITE_PRECONDITION"));}
            assertEquals(0,count(db,"r31_improvement_cost"));
            assertEquals(0,count(db,"r27_live_frozen"));
            db.execSQL("DELETE FROM r31_atomnet_publication WHERE model_hash=?",new Object[]{ref.modelHash});
            assertNull(pairSnapshot(db,arms,from));
            assertNull(FutureModelRegistrationR34.read(db,id));
            assertEquals(0,count(db,"r27_eprocess"));
        }
    }
    @Test public void modelPayloadCorruptBeforeEnrollmentOrArrivingAfterPacketIsNeverBound()throws Exception{
        try(SQLiteDatabase db=open()){
            publicationTables(db);
            var ref=RegistrationQueueR24AndroidTest.publish(db,3);
            var t=dynamic();
            db.execSQL("UPDATE r31_atomnet_publication SET published_at=?",new Object[]{BASE+1});
            tx(db,()->registerWithin(db,t,BASE+2,ref));
            db.execSQL("UPDATE r31_atomnet_publication SET published_at=1000,weights_ref=X'012345'");
            tx(db,()->registerWithin(db,t,BASE+3,ref));
            assertEquals(0,count(db,"r31_improvement_registration"));
            assertEquals(0,count(db,FutureModelRegistrationR34.TABLE));
        }
    }
    @Test @SuppressWarnings("unchecked") public void packetComparesAllCutsAgainstHistoryAndConfirmsOnSeparateRows(){
        var d=ReplayDatasetR27.synthetic(3342,919,null);
        var split=SplitR27.of(d,null);
        assertTrue(split.holdoutAvailable);
        var s=selection();s.put("split",split.describe());s.put("datasetHash",d.datasetHash);
        PairedEnrollmentR24.cuts(s,d,split);
        var m=(Map<String,Object>)JsonR27.parse(task(128,32).json());
        m.put("dataset",d.datasetHash);m.put("selectionProcessR31",s);
        m.put("block",split.holdoutBlock);m.put("from",split.holdoutFrom);m.put("to",split.holdoutTo);
        var original=FrozenConfirmationR30.Task.parse(JsonR27.write(m));
        assertTrue(PairedEnrollmentR24.exactPacket(original,d));
        for(String key:new String[]{"trainThrough","selectedFrom","selectedThrough","confirmFrom",
                "confirmThrough","snapshotThrough","confirmBeginIndex","confirmEndIndex","block"})
            assertFalse(key,PairedEnrollmentR24.exactPacket(change(original,key,1L),d));
        assertFalse(PairedEnrollmentR24.exactPacket(original,ReplayDatasetR27.synthetic(3342,920,null)));
        try(SQLiteDatabase db=open()){
            var wrong=change(task(128,32),"generation",8);
            tx(db,()->registerWithin(db,wrong,BASE));
            assertEquals("PAIRED_INPUT_MIXED_VERSION",scalar(db,"SELECT result FROM "+ChampionPairR24.TABLE));
            assertEquals(0,count(db,"r31_improvement_registration"));
        }
    }

    private static Map<String,Object> decision(int r,long rows,long p,long c,String blocked){
        return map("armOutcome",r==0||rows!=720?blocked:p>c?"CONTROL":"CHALLENGER",
                "details",map("enrolled",r,"calendar",720,"sameTargetSettled",rows,"unknown",720-rows,
                "controlHits",p,"challengerHits",c));
    }
    // Independent raw query for this deterministic fixture only. In particular it
    // re-derives each hit from the original draw, never from the stored hit bits.
    static final String ORIGINALS="SELECT count(*),coalesce(sum(d.n1 IN (p.n1,p.n2,p.n3)),0),"
            +"coalesce(sum(d.n1 IN (c.n1,c.n2,c.n3)),0) FROM r31_improvement_registration r "
            +"JOIN r27_live_frozen p ON p.policy_hash=r.parent_runtime_id AND p.target_ordinal BETWEEN r.window_from AND r.window_to "
            +"JOIN r27_live_frozen c ON c.policy_hash=r.child_runtime_id AND c.target_ordinal=p.target_ordinal AND c.target_issue=p.target_issue "
            +"JOIN draws d ON d.issue=c.target_issue JOIN r31_improvement_cost pc ON pc.policy_hash=p.policy_hash AND pc.target_ordinal=p.target_ordinal "
            +"JOIN r31_improvement_cost cc ON cc.policy_hash=c.policy_hash AND cc.target_ordinal=c.target_ordinal "
            +"WHERE p.deadline_at=d.open_time AND c.deadline_at=d.open_time AND p.position=1 AND c.position=1 "
            +"AND c.frozen_at<=d.open_time-5000 AND p.frozen_at<=d.open_time-5000 AND min(p.frozen_at,c.frozen_at)>r.registered_at "
            +"AND p.act=1 AND c.act=1 AND min(p.settled_at,c.settled_at)>=d.first_seen_at AND min(pc.cpu_nanos,cc.cpu_nanos)>0";
    static void calendar(SQLiteDatabase db,String fault){
        long start=Long.parseLong(scalar(db,"SELECT window_from FROM r31_improvement_registration"));
        String parent=scalar(db,"SELECT parent_runtime_id FROM r31_improvement_registration");
        String child=scalar(db,"SELECT child_runtime_id FROM r31_improvement_registration");
        double[] probabilities=new double[10];Arrays.fill(probabilities,.1);
        byte[] bytes=StoreR27.pack(probabilities);
        tx(db,()->{
            for(int i=0;i<720;i++){
                long target=start+i,at=BASE+60_000L*(i+1);
                String issue=TargetIssueResolver.fromSequenceOrdinalSU1(target);
                draw(db,issue,at,at+20);
                for(String id:Arrays.asList(parent,child)){
                    boolean challenged=id.equals(child),last=challenged&&i==719;
                    if(last&&fault.equals("missing"))continue;
                    long freeze=at-(last&&fault.equals("late")?4999:40000);
                    boolean hit=challenged!=fault.equals("control");
                    db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,'FROZEN',?,?,?,?)",
                            new Object[]{id,target,issue,1,bytes,hit?1:4,2,3,1,freeze,at,hit?1:0,at+60});
                    db.execSQL("INSERT INTO r31_improvement_cost VALUES(?,?,?,?,?)",new Object[]{
                            id,target,challenged?100:200,freezeHash(db,id,target),freeze+1});
                }
            }
        });
    }
    static final String SELECT_ID="SELECT count(*) FROM r31_improvement_registration";
    @SuppressWarnings("unchecked")
    static Map<String,Object> case23(SQLiteDatabase db,String scenario)throws Exception{
        var packet=task(128,32);
        ModelSurfaceProviderR30.FrozenModelRef publication=null,other=null;
        boolean mixed=scenario.equals("mixedVersion");
        if(mixed){
            publicationTables(db);packet=dynamic();
            publication=RegistrationQueueR24AndroidTest.publish(db,5);
            other=RegistrationQueueR24AndroidTest.publish(db,6);
        }
        if(scenario.equals("reusedSelection"))packet=change(packet,"selectedThrough",3599);
        final var t=packet;
        final var ref=publication;
        var input=map("version",BuildConfig.SOURCE_COMMIT_R26,"packet",sha256(t.json()),"seed",5,
                "role","ISOLATED_SYNTHETIC","faultOrWinner",scenario,"openingBase",BASE,
                "window",720,"trainingCut",1600,"confirmationCut",3599,
                "rawRule",sha256(ORIGINALS),"weights",ref==null?"NO_LEARNER":ref.weightsHash);
        // Predeclared business expectations before calling the production writer.
        String fault=scenario.equals("late")?"NOT_REGISTERED_PREOUTCOME_OR_INVALID_ORIGINAL":
                scenario.equals("missing")?"MISSING_DUAL_ARM_ORIGINAL":mixed?"UNVERIFIED_PAIR_REGISTRATION":
                scenario.equals("reusedSelection")?"SELECTION_OR_CONFIRMATION_REUSED":"COMPLETE";
        int required=scenario.equals("reusedSelection")?0:1;
        int requiredPairs=required==0||mixed?0:"COMPLETE".equals(fault)?720:719;
        tx(db,()->registerWithin(db,t,BASE,ref));
        int r=Integer.parseInt(scalar(db,SELECT_ID));
        assertEquals(required,r);
        long np=0,pp=0,cp=0;
        String unknown;
        if(r==1){
            calendar(db,scenario);
            if(mixed)db.execSQL("UPDATE r31_atomnet_publication SET weights_ref=? WHERE model_hash=?",
                    new Object[]{other.weights(),ref.modelHash});
            Prepared result=compute(db,BASE+60_000L*721);
            Map<String,Object> audited=(Map<String,Object>)JsonR27.parse(result.claim);
            np=(long)audited.get("validPairedOpportunities");pp=(long)audited.get("parentHitsOnPairedTargets");
            cp=(long)audited.get("childHitsOnPairedTargets");
            Map<String,Object> missing=(Map<String,Object>)audited.get("unknownOrInvalidByReason");
            assertEquals(720L,audited.get("expectedCalendarOpportunities"));
            assertEquals(false,audited.get("eligibleForQ06"));
            unknown=missing.isEmpty()?"COMPLETE":missing.keySet().iterator().next();
            if(!missing.isEmpty()){assertEquals(720-np,missing.get(unknown));assertEquals("PROVISIONAL",audited.get("status"));}
        }else unknown=scalar(db,"SELECT result FROM "+ChampionPairR24.TABLE);
        var observed=decision(r,np,pp,cp,unknown);
        boolean compatible=true;
        if(mixed)try(Cursor actual=db.rawQuery("SELECT weights_ref FROM r31_atomnet_publication WHERE model_hash=?",new String[]{ref.modelHash})){
            assertTrue(actual.moveToFirst());
            compatible=Arrays.equals(actual.getBlob(0),ref.weights());
        }
        try(Cursor raw=db.rawQuery(ORIGINALS,null)){
            assertTrue(raw.moveToFirst());
            long n=compatible?raw.getLong(0):0;
            assertEquals(requiredPairs,n);
            var expected=decision(required,n,compatible?raw.getLong(1):0,compatible?raw.getLong(2):0,fault);
            assertEquals(expected.toString(),JsonR27.write(expected),JsonR27.write(observed));
            assertEquals(0,count(db,"r27_eprocess"));
            return map("scenario",scenario,"input",input,"observed",observed,"expected",expected);
        }
    }
    @Test public void sixArmCasesOnSeparateIsolatedCalendarsAndIndependentQuery()throws Exception{
        List<Map<String,Object>> results=new ArrayList<>();
        for(String scenario:Arrays.asList("challenger","control","late","missing","mixedVersion","reusedSelection"))
            try(SQLiteDatabase db=open()){
                var row=case23(db,scenario);results.add(row);
                System.out.println("R24_A26_ARM "+JsonR27.write(row));
            }
        assertEquals(6,results.size());
    }

    @Test public void aTypedSetAbstentionNeedsItsOriginalAndCannotBeSubstitutedForAnAction(){
        var declared=new SetIntersectionPolicyR30().generate(new StatsR27.SplitMix(11),null);
        assertTrue(SetIntersectionPolicyR30.exact(declared));
        var plain=new PolicySpecR27(PolicyAstR27.leaf("freq",declared.position,32),declared.position,PolicySpecR27.Rule.ALWAYS,
                0,1,1,false,0,0,declared.meta);
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            for(String status:new String[]{"ABSTAIN_SET_SUPPORT","FROZEN","SKIPPED_GAP","DEADLINE_MISSED"}){
                try(Cursor c=db.rawQuery("SELECT 'issue',"+declared.position+",zeroblob(80),0,0,0,0,?,2000,9000",
                        new String[]{status})){
                    assertTrue(c.moveToFirst());
                    assertEquals("ABSTAIN_SET_SUPPORT".equals(status),validArm(c,0,1000,8500,declared,true));
                    assertFalse(validArm(c,0,1000,8500,declared,false));
                    assertFalse(validArm(c,0,1000,8500,plain,true));
                }
            }
        }
    }
}
