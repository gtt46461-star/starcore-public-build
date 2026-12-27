package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import com.ethk3.novaonepro.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.tx;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.ChampionPairR24AndroidTest.scalar;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import org.junit.runner.RunWith;
import org.junit.Test;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class LineageLedgerR24AndroidTest {
    static PolicySpecR27 signal(int n){
        return new PolicySpecR27(op("zscore",leaf("cross",n+1,1)),1,PolicySpecR27.Rule.ALWAYS,0,1,.6,false,
                n==1?.10:.12,.08,new PolicySpecR27.Meta("I0"+n,"SEED",List.of(),0,n,"isolated fixture"));
    }
    static PolicySpecR27 child(String op){
        return FusionOpsR27.pairedR24(signal(1),signal(2),.6,.6,op,83,4);
    }
    static void member(EvolutionLoopR27 loop,PolicySpecR27 p,double tau,double u){
        var m=new EvolutionLoopR27.Member();
        m.spec=p;m.tau=tau;m.u=u;m.island="fixture";m.sig=new int[]{1,2,3};loop.population.add(m);
    }
    static void setup(SQLiteDatabase db){
        setup(db,System.currentTimeMillis());
    }
    static void setup(SQLiteDatabase db,long now){
        db.execSQL(HoldoutLedgerR27.CONFIRM_DDL);schema(db);
        for(String s:MainlineChoiceStoreR31.DDL)db.execSQL(s);
        var d=sample(-1,new int[]{1,2,3,4,5,6,7,8,9,10});
        d.openTime=now-2000;d.fetchTime=now-1999;RollingFixtureR24.save(db,d);
    }
    static void record(SQLiteDatabase db,PolicySpecR27 p){
        long t=OPEN-59000;
        db.execSQL("INSERT OR IGNORE INTO r27_policy(policy_hash,spec_json,idea_family,birth_generation,birth_issue,dataset_hash,state,state_reason,created_at,updated_at) "+
                "VALUES(?,?,?,?,?,?,'BORN','CONTROLLED',?,?)",new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,p.meta.generation,
                LateSegmentR24AndroidTest.target(-3),StatsR27.sha256("fixture"),t,t});
        for(String id:p.meta.parents)
            db.execSQL("INSERT OR IGNORE INTO r27_lineage(child_hash,parent_hash,role,operator,generation,created_at,origin) "+
                    "VALUES(?,?,'FUSION',?,?,?,?)",new Object[]{p.policyHash(),id,p.meta.operator,p.meta.generation,t,RuntimeR27.LOOP});
    }
    static ReplayDatasetR27 dataset(){
        var data=new ArrayList<ReplayDatasetR27.Row>();
        var rnd=new StatsR27.SplitMix(5287);
        for(int i=-2520;i<0;i++){
            var d=sample(i,ReplayDatasetR27.randomPermutation(rnd));
            data.add(new ReplayDatasetR27.Row(d.issue,FIRST+i,d.numbers,d.openTime,d.fetchTime,
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(data);
    }
    static FrozenConfirmationR30.Task file(SQLiteDatabase db,PolicySpecR27 p,boolean intact)throws Exception{
        return file(db,p,intact,0);
    }
    static FrozenConfirmationR30.Task file(SQLiteDatabase db,PolicySpecR27 p,boolean intact,long frozenAt)throws Exception{
        return file(db,p,intact,frozenAt,signal(1),signal(2),.6);
    }
    static FrozenConfirmationR30.Task file(SQLiteDatabase db,PolicySpecR27 p,boolean intact,long frozenAt,
                                            PolicySpecR27 left,PolicySpecR27 right,double tau)throws Exception{
        record(db,left);record(db,right);record(db,p);
        if(!intact)db.execSQL("DELETE FROM r27_lineage WHERE child_hash=? AND parent_hash=?",
                new Object[]{p.policyHash(),right.policyHash()});
        var data=dataset();
        try(var cache=new FeatureCacheR27(data)){
            var loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),cache,null,System::currentTimeMillis);
            loop.sourceCommit=BuildConfig.SOURCE_COMMIT_R26;loop.generation=4;
            loop.creation.record(p.meta.idea,"attempts",57);
            loop.champion=p;loop.championTau=1;
            loop.previousChampion=right;loop.previousTau=tau;
            member(loop,p,1,.18);member(loop,left,tau,.14);member(loop,right,tau,.1);
            var t=FrozenConfirmationR30.freeze(loop,frozenAt==0?System.currentTimeMillis():frozenAt);
            assertNotNull(t);loop.pendingConfirmation=t;
            var b=new ResearchWriteQueueR27.Batch();
            FrozenConfirmationStoreR30.freeze(b,t,data);
            if(frozenAt==0)LineageLedgerR24.offer(b,db,loop,null);
            else{
                var original=new Offer(new LineageSourceR24(db,t,null).compile(db,loop));
                b.guardAfter(store->{original.commit(store,frozenAt+100);return 0;});
            }
            apply(db,b,false);
            assertEquals(0,number(db,"SELECT count(*) FROM "+REQUEST+" WHERE id=?",t.key));
            apply(db,b,true);
            assertEquals(1,number(db,"SELECT count(*) FROM "+REQUEST+" WHERE id=?",t.key));
            var replay=new ResearchWriteQueueR27.Batch();
            LineageLedgerR24.offer(replay,db,loop,null);
            assertTrue(replay.ops.isEmpty());assertNull(replay.after);
            return t;
        }
    }
    static Window book(SQLiteDatabase db)throws Exception{
        var b=schedule(db,System.currentTimeMillis());
        assertNotNull(b);apply(db,b,false);apply(db,b,true);
        assertEquals(Integer.valueOf(-1),b.before.call(db));
        return open(db,number(db,"SELECT max(id) FROM "+SLOT));
    }
    @Test public void tenSiteChildCommitsBothDonorsAndSeparateDistributionAndEqualWeightControls()throws Exception{
        var left=BoardMatrixR24AndroidTest.program(BoardProgramR24.TRANSPORT,0);
        var right=BoardMatrixR24AndroidTest.program(BoardSequenceR24.LINK,1);
        var child=BoardOriginalR24AndroidTest.contest(left,right);
        for(boolean intact:new boolean[]{false,true})try(var db=SQLiteDatabase.create(null)){
            setup(db);
            var t=file(db,child,intact,0,left,right,1.);
            var entry=read(db,t.key);
            if(!intact){
                assertNull(entry);assertEquals("MISSING_OR_CONFLICTING_PARENTS",scalar(db,"SELECT state FROM "+REQUEST));
                assertNull(schedule(db,System.currentTimeMillis()));continue;
            }
            assertNotNull(scalar(db,"SELECT state FROM "+REQUEST),entry);
            assertTrue(entry.versions(db));assertEquals(5,entry.arms);assertEquals(8,entry.tests);
            var roles=entry.programs.roles;
            assertEquals(roles.get("PARENT_0"),roles.get("REMOVE_1"));
            assertEquals(roles.get("PARENT_1"),roles.get("REMOVE_0"));
            assertNotNull(roles.get("DISTRIBUTION_ONLY"));
            assertNotEquals(roles.get(LineageProgramsR24.BASELINE),roles.get("DISTRIBUTION_ONLY"));
            for(var arm:entry.programs.unique.values())assertTrue(BoardProgramR24.contract(arm.spec));
            var window=book(db);assertNotNull(window);assertEquals(t.key,window.e.task);
            assertEquals(720,window.to-window.from+1);
            assertEquals(0,number(db,"SELECT count(*) FROM r27_eprocess"));
        }
    }
    @Test public void parentMismatchIsChargedNeverQueued()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db);
            var t=file(db,child("sub"),false);
            assertNull(read(db,t.key));
            assertEquals("MISSING_OR_CONFLICTING_PARENTS",scalar(db,"SELECT state FROM "+REQUEST));
            assertEquals(1,number(db,"SELECT max(ticket) FROM "+REQUEST));
            assertEquals(0,number(db,"SELECT count(*) FROM "+QUEUE));
            assertNull(schedule(db,System.currentTimeMillis()));
        }
    }
    @Test public void firstPermanentIndexTwoParentArmsContendedWindowAndIdempotentReadback()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db);
            var t=file(db,child("sub"),true);
            var a=read(db,t.key);
            assertNotNull(scalar(db,"SELECT state FROM "+REQUEST),a);
            assertEquals(1,a.ticket);assertEquals(9,a.arms);assertEquals(10,a.tests);
            assertTrue(a.versions(db));
            var next=file(db,child("mul"),true);assertEquals(2,read(db,next.key).ticket);
            var w=book(db);
            assertNotNull(w);assertEquals(t.key,w.e.task);
            assertEquals(720,w.to-w.from+1);assertEquals(0,w.from%720);
            assertEquals(1,number(db,"SELECT count(*) FROM "+SLOT));
            assertEquals(next.key,scalar(db,"SELECT id FROM "+QUEUE));
            assertNull(schedule(db,System.currentTimeMillis()));
            assertEquals(0,number(db,"SELECT count(*) FROM r30_confirm_read"));
            assertEquals(0,number(db,"SELECT count(*) FROM r27_eprocess"));
        }
    }

    static Window isolated(SQLiteDatabase db)throws Exception{
        setup(db,OPEN-58000);
        file(db,child("sub"),true,OPEN-57000);
        var scheduled=schedule(db,OPEN-56000,()->OPEN-55900);
        assertNotNull(scheduled);apply(db,scheduled,true);
        var w=open(db,number(db,"SELECT max(id) FROM "+SLOT));
        assertNotNull(w);assertEquals(9,LineageObserverR24.reserve(db));
        var active=LineageObserverR24.route(db,OPEN-55000);
        assertNotNull(active);apply(db,active,true);
        assertNull(LineageObserverR24.route(db,OPEN-54900));
        return w;
    }
    static final class Period {
        final ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        final FreezeReturnR24.Attempt stamp;
        final String issue;
        final long at,deadline;
        final int i;
        Period(SQLiteDatabase db,Window w,int i,String fault){
            this(db,w,i,fault,OPEN);
        }
        Period(SQLiteDatabase db,Window w,int i,String fault,long epoch){
            this.i=i;
            long target=w.from+i;
            issue=TargetIssueResolver.fromSequenceOrdinalSU1(target);
            deadline=epoch+60000L*(target-FIRST);at=deadline-10000;
            var rows=LiveShadowsR27.shadows(db,LineageObserverR24.STATES);
            var snapshot=LineageObserverR24.snapshot(db,rows,target);
            assertNotNull(snapshot);assertEquals(w.seal,snapshot.seal);
            var costs=new HashMap<String,Long>();var keys=new ArrayList<FreezeReturnR24.Key>();
            var ids=w.ids();
            for(var r:rows){
                boolean child=r.id.equals(ids[0]);
                boolean same=fault.equals("oneEqual")&&r.id.equals(key(w.e.task,w.e.programs.roles.get("FIX_LEFT_UPDATER")));
                boolean success=child||same?i%10<9:i%10==(fault.equals("equal")?1:9);
                int k=success?1:4;
                if(r.id.equals(ids[1])&&fault.equals("missing"))continue;
                double[] prob=new double[10];Arrays.fill(prob,.07);
                prob[k-1]=.21;prob[k]=.20;prob[k+1]=.10;
                if((child||same)&&!fault.equals("uncalibrated")){
                    // Predefined alternating ten-period blocks. Both masses
                    // are close to the fixture frequency of nine hits in ten.
                    double mass=i/10%2==0?.89:.91;
                    Arrays.fill(prob,(1-mass)/7);
                    prob[k-1]=.34;prob[k]=.30;prob[k+1]=mass-.64;
                }
                b.add("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,1,'FROZEN',?,?,-1,0)",r.id,target,issue,
                        r.spec.position,StoreR27.pack(prob),k,k+1,k+2,at,deadline);
                costs.put(r.id,child?fault.equals("cost")?2500L:1000L:2000L);
                keys.add(new FreezeReturnR24.Key(r.id,target));
            }
            OpportunityR24.register(b,rows,target,issue,at-60);
            LineageObserverR24.guard(w,rows,target,costs,b);
            stamp=new FreezeReturnR24.Attempt(b,keys,new FreezeReturnR24.Edge("test-boot",at-50,50));
        }
        void pay(SQLiteDatabase db)throws Exception{
            apply(db,b,true);
            for(var ack:stamp.returned(new FreezeReturnR24.Edge("test-boot",at+50,150)))apply(db,ack,true);
            var d=sample(0,new int[]{1,2,3,4,5,6,7,8,9,10});
            d.issue=issue;d.openTime=deadline;d.fetchTime=deadline+10;
            RollingFixtureR24.save(db,d);
        }
    }
    @Test public void simultaneousNineArmsRejectPartialCostsChangedRoleAndDuplicate()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var w=isolated(db);
            assertEquals(9,number(db,"SELECT count(*) FROM r27_live_shadow WHERE global_index=0 AND status=?",LineageObserverR24.ACTIVE));
            assertEquals(0,number(db,"SELECT count(*) FROM r27_eprocess"));
            var rows=LiveShadowsR27.shadows(db,LineageObserverR24.STATES);
            assertNull(LineageObserverR24.snapshot(db,rows,w.from-1));
            assertNull(LineageObserverR24.snapshot(db,rows,w.to+1));
            var missing=new Period(db,w,0,"missing");
            assertEquals(Integer.valueOf(-1),missing.b.before.call(db));
            var period=new Period(db,w,0,"ok");
            db.beginTransaction();
            try{
                db.execSQL("UPDATE r27_live_shadow SET temperature=9.8 WHERE policy_hash=?",new Object[]{w.ids()[1]});
                assertEquals(Integer.valueOf(-1),period.b.before.call(db));
            }finally{db.endTransaction();}
            apply(db,period.b,false);
            assertEquals(0,number(db,"SELECT count(*) FROM "+COST));
            period.pay(db);
            assertEquals(9,number(db,"SELECT count(*) FROM "+COST));
            assertEquals(Integer.valueOf(-1),period.b.before.call(db));
            for(var batch:LiveShadowsR27.settleOutcomeChunksR31(db,w.from,new long[1],12))apply(db,batch,true);
            assertEquals(9,number(db,"SELECT count(*) FROM r29_freeze_verdict_r24 WHERE reason='VALID'"));
            assertEquals(0,number(db,"SELECT count(*) FROM r29_qual_receipt"));
            assertEquals(0,number(db,"SELECT count(*) FROM r27_certificate"));
        }
    }
}
