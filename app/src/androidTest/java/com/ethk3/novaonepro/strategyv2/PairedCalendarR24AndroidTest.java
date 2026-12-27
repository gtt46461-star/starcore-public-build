package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import java.io.File;
import com.ethk3.novaonepro.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.tx;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.LateSegmentR24AndroidTest.target;
import static com.ethk3.novaonepro.strategyv2.LateSegmentR24AndroidTest.end;
import static com.ethk3.novaonepro.strategyv2.LateSegmentR24AndroidTest.save;
import static com.ethk3.novaonepro.strategyv2.PairedFenceR24.*;
import org.junit.runner.RunWith;
import org.junit.Test;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PairedCalendarR24AndroidTest {
    // Isolated synthetic engineering calendar. No recipe, labels or rights
    // from this test are saved in the installed application.
    static ControlRegistryR24.Scope historical(SQLiteDatabase db)throws Exception{
        var t=ControlSupportR24AndroidTest.confirmed(db,OPEN-60000);
        String id=t.champion.policyHash;
        tx(db,()->{
            db.execSQL("UPDATE r30_confirm_read SET read_at=?",new Object[]{OPEN-59000});
            db.execSQL("UPDATE r30_confirm_trace SET recorded_at=?",new Object[]{OPEN-58000});
            db.execSQL("UPDATE r30_frozen_confirm SET completed_at=?",new Object[]{OPEN-57000});
            QualificationInboxR29.ensureLegacyReceiptGuardsR31(db);
            var plan=new ControlRegistryR24.Plan(db,t,s->ABI);
            assertTrue("original role traces",plan.valid());
            long at=OPEN-50000;
            String head=RuntimeR27.latestIssue(db);
            var pair=ControlRegistryR24.enroll(db,t,plan,head,FIRST,at,null);
            StoreR27.insertShadow(db,t.champion.spec(),1,"INDEPENDENT_CONFIRMATION:"+t.key,ABI,id,id,()->at);
            String original=RegistrationProofR24.verify(db,t,ABI,id,head,OPEN-60000,at,true);
            assertNotNull(original);
            pair.bind(db,id,t.key,FIRST,at,original);
            db.execSQL("UPDATE r30_frozen_confirm SET registered_at=?,registration_state='REGISTERED',registration_experiment_id=? WHERE task_key=?",
                    new Object[]{at,id,t.key});
        });
        var scope=ControlRegistryR24.scope(db,id);
        assertNotNull(scope);
        return scope;
    }

    enum Kind { GOOD, HOLD, MISSED, WRONG_POSITION, OMIT, WIN, LOSS, LATE, POLICY_ONLY_WIN }
    static int pos(ControlRegistryR24.Scope scope,int j){
        return j==0?scope.spec.position:j==1?scope.pair.random.spec.position:scope.pair.shuffled.spec.position;
    }
    static boolean hit(int j,int i){return i%(j==0?2:j==1?4:5)==0;}
    static void add(SQLiteDatabase db,ControlRegistryR24.Scope scope,int i,int special,Kind kind)throws Exception{
        String[] ids=scope.ids();
        long at=end(i)-(kind==Kind.LATE?5049:9000);
        var keys=new ArrayList<FreezeReturnR24.Key>();
        var b=new ResearchWriteQueueR27.Batch();
        for(int j=0;j<3;j++){
            Kind mode=special==j?kind:Kind.GOOD;
            if(kind==Kind.POLICY_ONLY_WIN)mode=j==0?Kind.WIN:Kind.LOSS;
            if(mode==Kind.OMIT)continue;
            int p=pos(scope,j);
            if(mode==Kind.WRONG_POSITION)p=1+p%10;
            if(mode==Kind.MISSED){
                b.add("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,0,0,0,0,'DEADLINE_MISSED',?,?,-1,0)",
                        ids[j],FIRST+i,target(i),p,new byte[80],end(i)-3000,end(i));
                continue;
            }
            keys.add(new FreezeReturnR24.Key(ids[j],FIRST+i));
            boolean hold=mode==Kind.HOLD;
            double[] prob=new double[10];
            int[] top=new int[3];
            if(!hold||!SetIntersectionPolicyR30.exact(j==0?scope.spec:j==1?scope.pair.random.spec:scope.pair.shuffled.spec)){
                Arrays.fill(prob,.07);
                boolean won=mode==Kind.WIN||mode!=Kind.LOSS&&hit(j,i);
                for(int k=0;k<3;k++){
                    top[k]=(p+(won?0:1)+k-1)%10+1;
                    prob[top[k]-1]=k==0?.21:k==1?.20:.10;
                }
                Arrays.sort(top);
            }
            b.add("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,?,?,?,-1,0)",ids[j],FIRST+i,target(i),
                    p,StoreR27.pack(prob),top[0],top[1],top[2],hold?0:1,top[0]==0?"ABSTAIN_SET_SUPPORT":"FROZEN",at,end(i));
        }
        var stamp=new FreezeReturnR24.Attempt(b,keys,new FreezeReturnR24.Edge("boot",at-50,50));
        apply(db,b,true);
        for(var batch:stamp.returned(new FreezeReturnR24.Edge("boot",at+50,150)))apply(db,batch,true);
        save(db,i);
    }
    static long close(SQLiteDatabase db,int last)throws Exception{
        return close(db,last,FIRST);
    }
    static long close(SQLiteDatabase db,int last,long firstOrdinal)throws Exception{
        long n=0;
        for(int i=0;i<=last+5;i++){
            var chunks=LiveShadowsR27.settleOutcomeChunksR31(db,firstOrdinal+last,new long[1],12);
            for(var b:chunks)apply(db,b,true);
            if(chunks.isEmpty())break;
        }
        for(int i=0;i<=last+5;i++){
            var pass=QualificationInboxR29.consume(db,(op,b)->{apply(db,b,true);return true;},LiveShadowsR27.LIVE_STATES,firstOrdinal+last);
            n+=pass.consumed;
            if(pass.consumed==0)break;
        }
        return n;
    }
    @Test public void holdPaysOneOpportunityAndAnActualZeroUtility()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var scope=historical(db);
            add(db,scope,0,1,Kind.HOLD);
            add(db,scope,1,-1,Kind.GOOD);
            assertEquals(6,close(db,1));
            var b=PairedSupportR27.prepare(db,scope.id,FIRST+1);
            assertNotNull(b);
            apply(db,b,true);
            var v=PairedSupportR27.read(db,scope.id,FIRST+1);
            assertNull(v.reason,v.reason);
            assertEquals(2,v.fold.random.n);
            assertEquals(1,value(db,"SELECT count(*) FROM r29_qual_receipt WHERE act=0 AND hit=-1 AND u=0"));
            assertEquals(0,value(db,"SELECT count(*) FROM "+DEBT));
        }
    }

    static PairedSupportR27.Page audit(SQLiteDatabase db,String id,int last){
        var s=new PairedSupportR27.Source(db,ControlRegistryR24.scope(db,id));
        assertTrue(s.consistent());
        return new PairedSupportR27.Page(db,s,s.empty(),FIRST+last);
    }
    @Test public void twoLateControlEntriesWithLegacyHitZeroMustStillBeTwoGaps()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var scope=historical(db);
            for(int i=0;i<2;i++)add(db,scope,i,1,Kind.MISSED);
            db.execSQL("UPDATE r27_live_frozen SET hit=0,settled_at=? WHERE status='DEADLINE_MISSED'",new Object[]{OPEN+120000});
            assertEquals(4,close(db,1));
            var p=audit(db,scope.id,1);
            assertEquals(0,p.valid);assertArrayEquals(new int[]{0,2,0},p.gaps);
            assertArrayEquals(new int[]{0,2},p.pairs);
            assertEquals("I00_CONTROL_OR_POLICY_MISSED",p.reason);
            apply(db,PairedSupportR27.prepare(db,scope.id,FIRST+1),true);
            assertEquals(1,value(db,"SELECT count(*) FROM "+DEBT+" WHERE reason='I00_CONTROL_OR_POLICY_MISSED'"));
            assertEquals(0,value(db,"SELECT count(*) FROM "+TIP));
            assertNull(PairedSupportR27.prepare(db,scope.id,FIRST+1));
            assertTrue(Double.isNaN(LiveShadowsR27.paired(db,scope.id,scope.pair.random.id)));
        }
    }
    @Test public void missingMiddleDoesNotAllowIntersectedSuffix()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var scope=historical(db);
            for(int i=0;i<3;i++)add(db,scope,i,2,i==1?Kind.OMIT:Kind.GOOD);
            assertEquals(7,close(db,2));
            var p=audit(db,scope.id,2);
            assertEquals(3,p.expected);assertEquals(1,p.valid);
            assertEquals("SHUFFLED_MISSING",p.reason);
            assertArrayEquals(new int[]{3,1},p.pairs);
            assertEquals(Long.valueOf(1),p.failures.get("SHUFFLED_UNCONSUMED"));
            assertNull(PairedSupportR27.read(db,scope.id,FIRST+2).record);
            apply(db,PairedSupportR27.prepare(db,scope.id,FIRST+2),true);
            assertEquals(0,value(db,"SELECT count(*) FROM "+TIP));
        }
    }
    @Test public void genuineTimelyReceiptAtAnotherPositionCannotReplaceSlot()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var scope=historical(db);
            add(db,scope,0,1,Kind.WRONG_POSITION);
            close(db,0);
            var p=audit(db,scope.id,0);
            assertEquals("I00_WRONG_POSITION",p.reason);
            assertEquals(0,p.valid);
            assertNull(PairedSupportR27.read(db,scope.id,FIRST).record);
        }
    }
    static CertificateGateR27.Evidence evidence(PairedSupportR27.Review v){
        var e=new CertificateGateR27.Evidence();
        e.policyHash=v.scope.id;e.acts=v.fold.paid.acts;e.hits=v.fold.paid.hits;
        e.logE=v.fold.paid.logUp;e.sequentialState=v.fold.paid.state;
        e.maxLosingStreak=v.fold.longest();e.worstBlock=v.fold.worstBlock();
        e.pairedLcbVsI00=v.lcb(v.scope.pair.random.id);
        e.pairedLcbVsNull=v.lcb(v.scope.pair.shuffled.id);
        return e;
    }
    @Test public void fullPageThenRestartAndOneTailThenRejectScoreMutation()throws Exception{
        File file=File.createTempFile("pair-","r24.db");
        String id;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var scope=historical(db);id=scope.id;
                for(int i=0;i<65;i++)add(db,scope,i,-1,Kind.GOOD);
                assertEquals(195,close(db,64));
                var a=PairedSupportR27.prepare(db,id,FIRST+64);
                assertNotNull(a);apply(db,a,false);
                assertEquals(0,value(db,"SELECT count(*) FROM "+PAGE));
                apply(db,a,true);
                assertEquals(1,value(db,"SELECT count(*) FROM "+PAGE));
                assertEquals(FIRST+63,value(db,"SELECT through_ordinal FROM "+TIP));
                assertEquals("PAGING",PairedSupportR27.read(db,id,FIRST+64).reason);
                assertEquals(Integer.valueOf(-1),a.before.call(db));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals(1L,PairedSupportR27.advance(db,(op,b)->{apply(db,b,true);return true;},FIRST+64));
                assertEquals(0L,PairedSupportR27.advance(db,(op,b)->{fail("duplicate page");return false;},FIRST+64));
                var v=PairedSupportR27.read(db,id,FIRST+64);
                assertNull(v.reason,v.reason);
                var e=evidence(v);
                var compact=QualityFoldR24.report(db,id,FIRST+64,v,v.fold.paid);
                var rawFuture=GateV2R29.evidence(db,id,FIRST+64);
                assertNotNull(compact.fold);
                assertEquals(0,compact.actOrdinal.length);
                var a=GateV2R29.evaluate(compact);var b=GateV2R29.evaluate(rawFuture);
                assertEquals(b.failing,a.failing);
                for(String name:new String[]{"statistics","calibration","frequency","timeBlocks"})
                    assertEquals(name,JsonR27.write(b.sections.get(name)),JsonR27.write(a.sections.get(name)));
                var q=QualityDecisionR24.review(id,v,new java.util.LinkedHashMap<>(),new LineageDecisionR24.Result("PENDING_FIXED_WINDOW"));
                assertTrue(q.veto.contains("Q01_BELOW_250"));
                assertFalse(QualityDecisionR24.matches(JsonR27.parse(JsonR27.write(q.document)),q));
                double committed=e.logE;
                e.logE=Math.nextUp(committed);
                assertFalse(PairedSupportR27.current(db,id,v.record,FIRST,FIRST+64,e));
                e.logE=committed;
                assertEquals(65,e.acts);assertEquals(33,e.hits);assertEquals(1,e.maxLosingStreak);
                for(int j=1;j<=2;j++){
                    var raw=new StatsR27.Moments();
                    for(int i=0;i<65;i++)raw.add(((hit(0,i)?1:0)-StatsR27.BASE)-((hit(j,i)?1:0)-StatsR27.BASE));
                    assertEquals(raw.lcb(StatsR27.Z95_ONE_SIDED),v.lcb(v.scope.ids()[j]),0);
                }
                assertTrue(Double.isNaN(v.lcb(id)));
                var saved=JsonR27.parse(JsonR27.write(v.record));
                assertTrue(PairedSupportR27.current(db,id,saved,FIRST,FIRST+64,e));
                assertFalse(PairedSupportR27.current(db,id,saved,FIRST+1,FIRST+64,e));
                assertFalse(PairedSupportR27.current(db,id,saved,FIRST,FIRST+63,e));
                e.hits++;
                assertFalse(PairedSupportR27.current(db,id,saved,FIRST,FIRST+64,e));
                e.hits--;
                db.execSQL("UPDATE r27_live_frozen SET hit=1-hit WHERE target_ordinal=? AND policy_hash=?",new Object[]{FIRST+23,id});
                assertFalse(PairedSupportR27.current(db,id,saved,FIRST,FIRST+64,e));
                assertNull(PairedSupportR27.read(db,id,FIRST+64).record);
                var first=audit(db,id,63);
                assertEquals(1,first.gaps[0]);assertArrayEquals(new int[]{63,63},first.pairs);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
