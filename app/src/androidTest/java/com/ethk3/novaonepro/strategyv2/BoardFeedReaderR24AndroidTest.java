package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankedResultR24AndroidTest.commit;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.BoardFeedbackR24.*;

/** All data, times and models here are controlled test inputs. */
@RunWith(AndroidJUnit4.class)
public final class BoardFeedReaderR24AndroidTest {
    static ReplayDatasetR27 data(boolean reversed){
        var all=new ArrayList<ReplayDatasetR27.Row>();
        var rng=new StatsR27.SplitMix(407);
        for(int t=0;t<1800;t++){
            int[] z=ReplayDatasetR27.randomPermutation(rng);
            if(t>=3){
                z=all.get(t-3).numbers.clone();
                if(reversed&&t>=84)for(int i=0;i<10;i++)z[i]=z[i]%10+1;
            }
            all.add(new ReplayDatasetR27.Row(issue(t),ORD+t,z,AT+60000L*t,AT+60000L*t+10,
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(all);
    }
    static String enroll(SQLiteDatabase db,PolicySpecR27 p){
        String id=RuntimeR27.observerId(p.policyHash());
        db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,"+
                        "promoted_at,updated_at,base_policy) VALUES(?,?,1,?,0,?,'EXPLORATION_H_SELECT_G1',1,1,?)",
                new Object[]{id,p.fullJson(),new byte[80],RuntimeR27.OBSERVE,p.policyHash()});
        return id;
    }
    static void submit(SQLiteDatabase db,ReplayDatasetR27 d,PolicySpecR27 p,int t,boolean save)throws Exception{
        submit(db,d,p,t,save,true);
    }
    static void submit(SQLiteDatabase db,ReplayDatasetR27 d,PolicySpecR27 p,int t,boolean save,boolean settled)throws Exception{
        long target=d.ordinals[t],open=d.openTimeR31[t],at=open-10000;
        int pos=1+t%10;
        int[] masks=new int[10];Arrays.fill(masks,7);
        double[] raw=new double[100],rank=new double[10],weights={.25,.25,.25,.25};
        for(int i=0;i<10;i++){
            Arrays.fill(raw,i*10,i*10+10,.52/7);
            raw[i*10]=.17;raw[i*10+1]=.16;raw[i*10+2]=.15;rank[i]=i==pos-1?.48:.42;
        }
        var frame=new BoardFieldR24.Frame(t,target,pos,t-3,raw,rank,masks,weights);
        var s=new LiveShadowsR27.Shadow();s.spec=p;s.id=RuntimeR27.observerId(p.policyHash());s.tau=1.;
        var q=new ResearchWriteQueueR27.Batch();
        LiveShadowsR27.addOriginalR24(q,s,target,issue(t),open,true,Arrays.copyOf(raw,10),1,2,3,t%2,
                "FROZEN",null,frame,d.datasetHash,12,15);
        var insert=q.ops.get(0);
        int start=insert.sql.indexOf("CAST(strftime("),end=insert.sql.lastIndexOf(",?)");
        q.ops.set(0,new ResearchWriteQueueR27.Op(insert.sql.substring(0,start)+at+insert.sql.substring(end),insert.args));
        var receipt=new FreezeReturnR24.Attempt(q,Collections.singletonList(new FreezeReturnR24.Key(s.id,target)),
                new FreezeReturnR24.Edge("FIXTURE",at-10,40));
        commit(db,q,true);
        commit(db,receipt.returned(new FreezeReturnR24.Edge("FIXTURE",at+10,60)).get(0),true);
        if(!settled)return;
        if(save){
            var draw=new Models.Draw();draw.issue=issue(t);draw.openTime=open;draw.numbers=d.draws[t].clone();
            tx(db,()->RollingFixtureR24.save(db,draw));
        }
        var f=FreezeReturnR24.one(db,s.id,target);
        var original=DrawDependencyInputCP12.originalsR24(db,Collections.singletonList(issue(t))).get(issue(t));
        var verdict=new FreezeReturnR24.Verdict(f,original,open+100);
        assertEquals("VALID",verdict.reason);
        var b=new ResearchWriteQueueR27.Batch();verdict.append(b,f);
        b.add("UPDATE r27_live_frozen SET hit=?,settled_at=? WHERE policy_hash=? AND target_ordinal=?",
                verdict.hit,verdict.settled,s.id,target);
        commit(db,b,true);
    }
    public static String sampleChart(SQLiteDatabase db)throws Exception{
        var d=data(false);
        var p=BoardMatrixR24AndroidTest.program(BoardAdaptiveR24.LOCAL,1);
        setup(db,true);db.execSQL(LiveShadowsR27.PIT_DDL_R30);
        String id=enroll(db,p);
        for(int i=44;i<48;i++)submit(db,d,p,i,true);
        return id;
    }
    public static String chartWithPending(SQLiteDatabase db)throws Exception{
        String id=sampleChart(db);
        var p=BoardMatrixR24AndroidTest.program(BoardAdaptiveR24.LOCAL,1);
        var d=data(false);
        for(int t=48;t<50;t++)submit(db,d,p,t,false,false);
        return id;
    }
    @Test public void selectorComparisonCommitsOnceUnderItsOwnPhysicalTargets()throws Exception{
        comparison(BoardTimingR24.CHANGE);
    }
    @Test public void renewalComparisonUsesTheOriginalBoardAndReopensExactlyOnce()throws Exception{
        comparison(BoardRenewalR24.KIND);
    }
    private static void comparison(int kind)throws Exception{
        var file=ResearchDutyR24AndroidTest.file();
        ReplayDatasetR27 d;
        var base=BoardMatrixR24AndroidTest.program(BoardProgramR24.TRANSPORT,0);
        var p=base.withProgram(BoardTimingR24.rule(kind,0,2),.30,
                new PolicySpecR27.Meta("I13",BoardTimingR24.OP,Collections.singletonList(base.policyHash()),1,1,"TEST"));
        String saved;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                d=PinColdR24AndroidTest.create(db,1600,false,true);
                FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
                for(String sql:SchemaR27.DDL)db.execSQL(sql);
                db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                        new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,1,"",d.datasetHash,"ACTIVE","TEST",1,1});
                try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                    long revision=ResearchInputPinR30R1.revision(db,d.datasetHash);
                    var owner=new ResearchContractR30R1(d.datasetHash,p.policyHash(),
                            FrozenConfirmationR30.currentSemantics(),BuildConfig.SOURCE_COMMIT_R26,StatsR27.sha256("BOARD_TEST"),
                            ResearchContractR30R1.Role.SELECT,d.ordinals[c.split.selectFrom],d.ordinals[c.split.selectTo-1],2,revision);
                    var pair=new PairedReplayRunnerR30R1(owner,p,"selector",c,1.,2,64);
                    while(!pair.complete())pair.advance(c,127);
                    saved=pair.snapshot();
                    assertTrue(pair.gain().estimate().evaluatedIssues>0);
                    var b=ResearchStoreR30R1.paired(pair,System.currentTimeMillis());
                    AtomLedgerR24AndroidTest.apply(db,b);
                    AtomLedgerR24AndroidTest.apply(db,b);
                }
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null);
                var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                assertEquals("1",AtomLedgerR24AndroidTest.count(db,"r30r1_research_measure WHERE kind='ATOM_PAIRED_GAIN'"));
                assertEquals("0",AtomLedgerR24AndroidTest.count(db,"r30r1_proposal WHERE kind='PRUNE_COMPONENT'"));
                assertEquals("1",AtomLedgerR24AndroidTest.count(db,"r30r1_research_measure WHERE kind='MATRIX_COUNTERFACTUAL'"));
                assertEquals("1",AtomLedgerR24AndroidTest.count(db,"research_matrix_snapshot_r930 WHERE kind='COUNTERFACTUAL'"));
                try(var rows=db.rawQuery("SELECT r.summary_json FROM r30r1_analysis_run r "
                        +"JOIN r30r1_research_measure m ON m.run_id=r.run_id AND m.kind='ATOM_PAIRED_GAIN' "
                        +"WHERE r.policy_hash=?",new String[]{p.policyHash()})){
                    assertTrue(rows.moveToFirst());
                    var stored=(String)((Map<?,?>)JsonR27.parse(rows.getString(0))).get("checkpoint");
                    assertEquals(saved,stored);
                    assertEquals(saved,PairedReplayRunnerR30R1.restore(stored,c).snapshot());
                    assertFalse(rows.moveToNext());
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void fourSealedBoardsAndThreeAfterCorruption()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            String id=sampleChart(db);
            var expected=data(false);
            var description=BoardMatrixR24AndroidTest.program(BoardAdaptiveR24.LOCAL,1);
            var formula=FormulaDescriptionR24.read(description.policyHash(),description.fullJson());
            for(int count=4;count>2;count--){
                List<BoardReceiptR24> result=new ArrayList<>();
                var rows=RankedResultR24.observations(db,id,Long.MAX_VALUE,60,null);
                var page=BoardOriginalR24.page(db,null,id,formula,rows,Long.MAX_VALUE,result);
                assertEquals(count,result.size());
                assertTrue(page.accepts(rows.peekLast()));
                assertEquals(count==4,page.accepts(rows.peekFirst()));
                for(int j=0;j<count;j++){
                    var frame=result.get(j);assertEquals(issue(47-j),frame.issue);
                    assertEquals(8-j,frame.position);assertEquals(1-j%2,frame.acted?1:0);
                    assertTrue(frame.settled);assertEquals("1 / 2 / 3",frame.members(frame.position-1));
                    for(int site=0;site<10;site++)assertEquals(expected.draws[47-j][site],frame.opened(site));
                    assertEquals("十位中有 3 位的候选包含对应开奖号",frame.comparison());
                    assertEquals(.17,frame.probability(9,0),0.);
                    assertTrue(frame.included(7,2));assertFalse(frame.included(6,3));
                }
                String account=BoardReceiptR24.account(result);
                assertTrue(account,account.contains("已核实 "+count+" 期    十位平均 30.00%"));
                int correct=0,active=0,hits=0;
                for(var receipt:result){
                    if(receipt.actual<=3)correct++;
                    if(receipt.acted){active++;if(receipt.actual<=3)hits++;}
                }
                assertTrue(account.contains("原选位置 "+correct+"/"+count));
                assertTrue(account.contains("按规则出手 "+hits+"/"+active));
                var byPosition=BoardReceiptR24.positions(result);
                assertEquals(count,byPosition.distinct);assertEquals(count-1,byPosition.changes);
                assertEquals(count-active,byPosition.abstained);
                assertEquals(active,byPosition.signals);assertEquals(hits,byPosition.hits);assertEquals(0,byPosition.waiting);
                for(var r:result){
                    int j=r.position-1;assertEquals(1,byPosition.forecasts(j));
                    assertEquals(r.acted?1:0,byPosition.actions(j));assertEquals(r.hit?1:0,byPosition.wins(j));
                }
                var duplicated=new ArrayList<>(result);duplicated.add(result.get(0));
                assertThrows(IllegalArgumentException.class,()->BoardReceiptR24.positions(duplicated));
                if(count==4){
                    db.execSQL("DROP TRIGGER r24_board_predraw_no_update");
                    db.execSQL("UPDATE r24_board_predraw SET binding='invalid' WHERE target_ordinal=?",new Object[]{ORD+44});
                }
            }
        }
    }
    @Test public void breakInTheLastBlockVetoesTheSelectedPathAndConsumesTheClock()throws Exception{
        var run=new ArrayList<Map<String,Object>>();
        for(boolean flip:new boolean[]{false,true}){
            var d=data(flip);
            try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                var rows=new ArrayList<Sample>();
                var audit=new LinkedHashMap<String,Object>();var stats=new LinkedHashMap<String,Object>();
                for(int i=44;i<104;i++){
                    double[] p=new double[100];Arrays.fill(p,.1);
                    int[] k=new int[10];Arrays.fill(k,7);
                    var b=new BoardFieldR24.Frame(i,d.ordinals[i],1+i%10,i-3,p,new double[10],k,new double[]{.25,.25,.25,.25});
                    rows.add(new Sample(i,d.knownAtR31[i]+10,b));
                }
                int path=nominate(c,180,rows,String.format(Locale.ROOT,"%064d",0),stats,audit);
                assertEquals(flip?0:2,path);assertEquals(2,audit.get("candidate"));assertEquals(ORD+103,last(stats));
                assertEquals(flip?"VETO_NO_REPEATED_RESIDUAL":"QUESTION_ONLY",audit.get("state"));
                assertThrows(RuntimeException.class,()->nominate(c,180,rows,String.format(Locale.ROOT,"%064d",0),stats,audit));
                run.add(audit);
            }
        }
        assertEquals(run.get(0).get("firstBlock"),run.get(1).get("firstBlock"));
        assertNotEquals(run.get(0).get("residual"),run.get(1).get("residual"));
    }
    @Test public void firstPublicationKeepsItsIdentityWithoutReopeningConfirmedOrControlRows()throws Exception{
        var p=BoardMatrixR24AndroidTest.program(BoardProgramR24.TRANSPORT,0);
        try(var db=SQLiteDatabase.create(null)){
            setup(db,true);
            String id=enroll(db,p);
            String query="r27_live_shadow s WHERE s.global_index=0 AND s.semantic_abi=''"+ObservationScopeR24.ONLY;
            String change="UPDATE r27_live_shadow SET reason=?,status=?";
            for(String x:new String[]{"INITIAL_H_SELECT_G0","INITIAL_H_SELECT_G17","EXPLORATION_H_SELECT_G9"}){
                db.execSQL(change,new Object[]{x,RuntimeR27.OBSERVE});
                assertEquals(x,"1",AtomLedgerR24AndroidTest.count(db,query));
            }
            for(String x:new String[]{"INITIAL_H_SELECT_G","INITIAL_H_SELECT_G01","INITIAL_H_SELECT_G-1",
                    "EXPLORATION_H_SELECT_G9copy","LEFT_EXPLORATION_G2","INITIAL_H_SELECT_G2147483648",
                    "INITIAL_H_SELECT_G8.0","INITIAL_H_SELECT_G2 ","CONFIRMATION_QUEUE_PROTECTED"}){
                db.execSQL(change,new Object[]{x,RuntimeR27.OBSERVE});
                assertEquals(x,"0",AtomLedgerR24AndroidTest.count(db,query));
            }
            for(String status:new String[]{"CONTROL_I00","CONTROL_NULL","ACTIVE",RuntimeR27.OBSERVE_RETIRED}){
                db.execSQL(change,new Object[]{"INITIAL_H_SELECT_G0",status});
                assertEquals(status,"0",AtomLedgerR24AndroidTest.count(db,query));
            }
            db.execSQL(change,new Object[]{"LEFT_EXPLORATION_G12",RuntimeR27.OBSERVE_RETIRED});
            assertEquals("1",AtomLedgerR24AndroidTest.count(db,query));
            for(String protectedName:new String[]{id,p.policyHash()}){
                db.execSQL("INSERT INTO r27_eprocess VALUES(?,42,.01,0,0,0,0,0,0,0,-1,'PENDING',.15,1)",new Object[]{protectedName});
                assertEquals("0",AtomLedgerR24AndroidTest.count(db,query));
                db.execSQL("DELETE FROM r27_eprocess WHERE policy_hash=?",new Object[]{protectedName});
            }
        }
    }
    @Test public void jointFeedbackIsReadOnceAndCanOnlyNominateAPathBeforeFitting()throws Exception{
        var file=ResearchDutyR24AndroidTest.file();
        var d=data(false);
        var p=BoardMatrixR24AndroidTest.program(BoardProgramR24.TRANSPORT,0);
        var other=BoardMatrixR24AndroidTest.program(BoardSequenceR24.LINK,1);
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                setup(db,true);db.execSQL(LiveShadowsR27.PIT_DDL_R30);enroll(db,p);enroll(db,other);
                db.execSQL("UPDATE r27_live_shadow SET reason='INITIAL_H_SELECT_G0' WHERE policy_hash=?",
                        new Object[]{RuntimeR27.observerId(p.policyHash())});
                for(int i=44;i<104;i++){
                    submit(db,d,p,i,true);
                    if((i&3)==0)submit(db,d,other,i,false);
                }
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null);var f=new FeatureCacheR27(d);
                var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                var stats=new LinkedHashMap<String,Object>();
                var b=new CreationBudgetR31(42,1L<<40,1L<<32);
                var driver=new BoardGrowthR24(c,b,1,stats);
                var r=new ResearchIntakeR24(db);driver.field=r.field;assertTrue(r.field.ready());
                var born=driver.create(new StatsR27.SplitMix(663),null,null,BoardAdaptiveR24.LOCAL);
                assertNotNull(String.valueOf(stats),born);
                var m=(Map<?,?>)stats.get(KEY);assertNotNull(String.valueOf(stats),m);
                assertEquals("QUESTION_ONLY",m.get("state"));assertEquals(60,m.get("observations"));
                assertEquals("[6, 6, 6, 6, 6, 6, 6, 6, 6, 6]",m.get("selectedSites"));
                assertTrue((int)m.get("nomination")!=0);
                assertEquals(m.get("nomination"),driver.issued.get(born.ast).get("observationPath"));
                assertEquals(ORD+103,last(stats));assertEquals(0,born.position);assertTrue(born.meta.parents.isEmpty());
                assertNull(r.collect(c,1,0,null)); // the fixed-site reader cannot count them again
                var check=new ResearchWriteQueueR27.Batch();r.guard(check);commit(db,check,true);
                var restored=new LinkedHashMap<String,Object>();restored.put(MEMORY,JsonR27.parse(JsonR27.write(carry(stats))));
                assertEquals(0,new BoardFeedReaderR24(db).collect(c,2,180,restored));
                assertEquals(ORD+103,last(restored));
                db.execSQL("UPDATE draws SET dirty=1 WHERE issue=?",new Object[]{issue(45)});
                assertThrows(ResearchStoreR30R1.StaleResearch.class,()->commit(db,check,true));
                var invalid=new LinkedHashMap<String,Object>();
                assertEquals(0,new BoardFeedReaderR24(db).collect(c,1,180,invalid));
                assertFalse(invalid.containsKey(MEMORY));
                db.execSQL("UPDATE draws SET dirty=0");
                db.execSQL("DROP TRIGGER r24_board_predraw_no_update");
                db.execSQL("UPDATE r24_board_predraw SET board=zeroblob(960)");
                assertEquals(0,new BoardFeedReaderR24(db).collect(c,1,180,invalid));
                assertFalse(invalid.containsKey(MEMORY));
                assertThrows(ResearchStoreR30R1.StaleResearch.class,()->commit(db,check,true));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
