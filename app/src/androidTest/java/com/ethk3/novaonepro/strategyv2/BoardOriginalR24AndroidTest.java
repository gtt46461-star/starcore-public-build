package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.AtomReplayR27;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import static com.ethk3.novaonepro.strategyv2.RankedResultR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.ForecastWindowR24AndroidTest.edge;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Disposable all-position forecast; does not issue a real qualification label. */
@RunWith(AndroidJUnit4.class)
public final class BoardOriginalR24AndroidTest {
    private static final int T=934;
    private static final String COUNT="SELECT count(*) FROM "+BoardOriginalR24.TABLE;
    static final class Original {
        final long target=ordinal(T),end=System.currentTimeMillis()+120000;
        final LiveShadowsR27.Shadow s=new LiveShadowsR27.Shadow();
        final BoardFieldR24.Frame frame;
        final String dataset;
        final int a,b,c,act;
        final double[] p;
        Original(SQLiteDatabase db){this(db,null);}
        Original(SQLiteDatabase db,PolicySpecR27 model){
            if(model==null)fixture(db);
            else{
                RetainedSettlementR24AndroidTest.setup(db,true);
                db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at)"+
                        " VALUES(?,'{}',1.0,?,0,'OBSERVE','fixture',1,1)",new Object[]{ID,new byte[80]});
            }
            s.id=ID;s.tau=1.;
            s.spec=model!=null?model:BoardProgramR24.policy(PolicyAstR27.leaf(BoardProgramR24.RELATION,0,1),
                    IdeaFamilyR27.meta("I04","GENERATE",1,501,"fixture"));
            db.execSQL("UPDATE r27_live_shadow SET spec_json=?,base_policy=?,global_index=0,status='OBSERVE' WHERE policy_hash=?",
                    new Object[]{s.spec.fullJson(),s.spec.policyHash(),s.id});
            var history=ForecastWindowR24AndroidTest.data(target,System.currentTimeMillis());
            dataset=history.datasetHash;
            var box=new BoardFieldR24.Frame[1];
            try(var cache=new FeatureCacheR27(history)){
                double[] x=ReplayEvaluatorR27.predictNext(s.spec,cache,s.tau,null,null,box);
                assertTrue(Double.isFinite(x[0]));frame=box[0];assertNotNull(frame);
                p=Arrays.copyOf(x,10);a=1+(int)x[10];b=1+(int)x[11];c=1+(int)x[12];act=(int)x[13];
                assertEquals(x[14],frame.selected,0.);
            }
        }
        ResearchWriteQueueR27.Batch batch(){return batch(act);}
        ResearchWriteQueueR27.Batch batch(int decision){
            var q=new ResearchWriteQueueR27.Batch();
            LiveShadowsR27.addOriginalR24(q,s,target,issue(T),end,true,p,a,b,c,decision,"FROZEN",null,frame,dataset,4,5);
            assertEquals(2,q.ops.size());return q;
        }
    }
    private static ResearchWriteQueueR27.Batch withPrior(Original x){
        var q=new ResearchWriteQueueR27.Batch();
        LiveShadowsR27.addOriginalR24(q,x.s,x.target,issue(T),x.end,true,x.p,x.a,x.b,x.c,x.act,
                "FROZEN",null,x.frame,x.dataset,4,5);
        assertEquals(3,q.ops.size());return q;
    }
    static BoardReceiptR24 restored(SQLiteDatabase db,Original x){
        var rows=RankedResultR24.observations(db,ID,Long.MAX_VALUE,10,null);
        var desc=FormulaDescriptionR24.read(x.s.spec.policyHash(),x.s.spec.fullJson());
        var out=new ArrayList<BoardReceiptR24>();
        var page=BoardOriginalR24.page(db,null,ID,desc,rows,Long.MAX_VALUE,out);
        assertEquals(1,rows.size());assertTrue(page.accepts(rows.peekFirst()));
        assertEquals(1,out.size());return out.get(0);
    }
    private static void commitWithProof(SQLiteDatabase db,Original x)throws Exception{
        var q=new ResearchWriteQueueR27.Batch();
        LiveShadowsR27.addOriginalR24(q,x.s,x.target,issue(T),x.end,true,x.p,x.a,x.b,x.c,1,
                "FROZEN",null,x.frame,x.dataset,4,5);
        assertEquals(3,q.ops.size());
        long at=AT-10000;
        var head=q.ops.get(0);
        int start=head.sql.indexOf("CAST(strftime("),end=head.sql.lastIndexOf(",?)");
        assertTrue(start>0&&end>start);
        q.ops.set(0,new ResearchWriteQueueR27.Op(head.sql.substring(0,start)+at+head.sql.substring(end),head.args));
        var proof=new FreezeReturnR24.Attempt(q,Collections.singletonList(new FreezeReturnR24.Key(ID,x.target)),
                new FreezeReturnR24.Edge("TEST_CLOCK",at-10,1));
        commit(db,q,true);
        commit(db,proof.returned(new FreezeReturnR24.Edge("TEST_CLOCK",at+10,21)).get(0),true);
    }
    @Test public void branchContributionsAreFrozenBeforeAnyOutcomeAndNeverCountAsAnotherAction()throws Exception{
        var file=ResearchDutyR24AndroidTest.file();
        int tag=BoardJourneyR24.TAG;
        var p=BoardProgramR24.policy(PolicyAstR27.leaf(BoardMotionTreeR24.OP,tag,tag|1),
                IdeaFamilyR27.meta("I07","GENERATE",1,817,"controlled tree"));
        String table="r24_tree_origin",sql="SELECT count(*) FROM "+table;
        Original x;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                x=new Original(db,p);
                assertNotNull(x.frame.tree);assertNull(x.frame.comparison);
                commitWithProof(db,x);
                assertEquals(1,count(db,sql));
                assertEquals(1696,count(db,"SELECT length(receipt) FROM "+table));
                for(String change:new String[]{"DELETE FROM "+table,"UPDATE "+table+" SET receipt=zeroblob(1696)",
                        "INSERT OR REPLACE INTO "+table+" SELECT * FROM "+table}){
                    try{db.execSQL(change);fail("changed after sealing");}
                    catch(RuntimeException denied){assertEquals(1,count(db,sql));}
                }
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var before=restored(db,x);
                assertFalse(before.paired());assertFalse(before.settled);
                assertTrue(before.prior().contains(x.frame.tree.headline(x.frame.selected,x.frame.masks)));
                assertTrue(before.weights().contains(x.frame.tree.path()));
                var d=new com.ethk3.novaonepro.Models.Draw();d.issue=issue(T);d.openTime=AT;
                for(int j=0;j<10;j++)d.numbers[j]=10-j;
                RetainedSettlementR24AndroidTest.tx(db,()->com.ethk3.novaonepro.RollingFixtureR24.save(db,d));
                var pieces=LiveShadowsR27.settleOutcomeChunksR31(db,x.target,new long[1],16);
                assertEquals(1,pieces.size());commit(db,pieces.get(0),true);
                assertTrue(LiveShadowsR27.settleOutcomeChunksR31(db,x.target,new long[1],16).isEmpty());
                var after=restored(db,x);assertTrue(after.settled);
                assertEquals(before.weights(),after.weights());assertEquals(before.prior(),after.prior());
                assertEquals(1,count(db,"SELECT count(*) FROM "+FreezeReturnR24.RESULT));
                assertEquals(1,count(db,"SELECT count(*) FROM r27_live_frozen"));
                db.execSQL("DROP TABLE r24_board_reference");
                assertEquals(before.weights(),restored(db,x).weights());
                db.execSQL("DROP TRIGGER r24_tree_origin_no_update");
                db.execSQL("UPDATE "+table+" SET seal='changed'");
                var damaged=restored(db,x);
                assertTrue(damaged.prior().contains("缺少可核实"));
                assertFalse(damaged.weights().contains("整盘迁移"));
                assertEquals(after.hit,damaged.hit);assertEquals(after.position,damaged.position);
                db.execSQL("DROP TRIGGER r24_tree_origin_no_delete");
                db.execSQL("DELETE FROM "+table);
                try{
                    db.execSQL("INSERT INTO "+table+" SELECT policy_hash,target_ordinal,binding,zeroblob(1696),'x' FROM r24_board_predraw");
                    fail("late attribution");
                }catch(RuntimeException denied){assertEquals(0,count(db,sql));}
                db.execSQL("DROP TABLE "+table);
                assertTrue(restored(db,x).prior().contains("缺少可核实"));
                assertTrue(BoardOriginalR24.matches(db,p,ID,x.target,x.frame.selected));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void pairedCandidatesPersistAcrossRestartWithoutCreatingAnotherAction()throws Exception{
        var file=ResearchDutyR24AndroidTest.file();
        var p=BoardProgramR24.policy(PolicyAstR27.leaf(BoardChoiceR24.OP,1,2),
                IdeaFamilyR27.meta("I06","GENERATE",1,555,"controlled contrast"));
        String table="r24_k3_contrast",sql="SELECT count(*) FROM "+table;
        Original x;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                x=new Original(db,p);
                assertNotNull(x.frame.comparison);
                commitWithProof(db,x);
                assertEquals(1,count(db,sql));
                assertEquals(BoardChoiceProofR24.BYTES,count(db,"SELECT length(receipt) FROM "+table));
                for(String change:new String[]{"DELETE FROM "+table,"UPDATE "+table+" SET receipt=zeroblob(260)",
                        "INSERT OR REPLACE INTO "+table+" SELECT * FROM "+table}){
                    try{db.execSQL(change);fail("changed after sealing");}
                    catch(RuntimeException denied){assertEquals(1,count(db,sql));}
                }
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var before=restored(db,x);assertTrue(before.paired());assertFalse(before.settled);
                String first=before.pairedDetail(false);
                assertEquals(x.frame.comparison.detail(x.frame.selected-1,x.frame.masks,null),first);
                assertEquals(first,before.pairedDetail(true));
                assertTrue(before.weights(true).contains("半衰期"));
                var d=new com.ethk3.novaonepro.Models.Draw();d.issue=issue(T);d.openTime=AT;
                for(int j=0;j<10;j++)d.numbers[j]=10-j;
                RetainedSettlementR24AndroidTest.tx(db,()->com.ethk3.novaonepro.RollingFixtureR24.save(db,d));
                var pieces=LiveShadowsR27.settleOutcomeChunksR31(db,x.target,new long[1],16);
                assertEquals(1,pieces.size());commit(db,pieces.get(0),true);
                assertTrue(LiveShadowsR27.settleOutcomeChunksR31(db,x.target,new long[1],16).isEmpty());
                var after=restored(db,x);
                assertTrue(after.settled);assertEquals(first,after.pairedDetail(false));
                assertEquals(x.frame.comparison.detail(x.frame.selected-1,x.frame.masks,d.numbers),after.pairedDetail(true));
                assertNotEquals(after.pairedSets(false),after.pairedSets(true));
                assertEquals(1,count(db,"SELECT count(*) FROM "+FreezeReturnR24.RESULT));
                assertEquals(1,count(db,"SELECT count(*) FROM r27_live_frozen"));
                // A missing reference table must not shift the two joined columns.
                db.execSQL("DROP TABLE r24_board_reference");
                assertEquals(first,restored(db,x).pairedDetail(false));
                db.execSQL("DROP TRIGGER r24_k3_contrast_no_update");
                db.execSQL("UPDATE "+table+" SET seal='changed'");
                var damaged=restored(db,x);
                assertFalse(damaged.paired());assertEquals("",damaged.pairedDetail(true));
                assertEquals(after.hit,damaged.hit);assertEquals(after.position,damaged.position);
                db.execSQL("DROP TRIGGER r24_k3_contrast_no_delete");
                db.execSQL("DELETE FROM "+table);
                try{
                    db.execSQL("INSERT INTO "+table+" SELECT policy_hash,target_ordinal,binding,zeroblob(260),'x' FROM r24_board_predraw");
                    fail("late comparison");
                }catch(RuntimeException denied){assertEquals(0,count(db,sql));}
                db.execSQL("DROP TABLE "+table);
                assertFalse(restored(db,x).paired());
                assertTrue(BoardOriginalR24.matches(db,p,ID,x.target,x.frame.selected));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void cohortFormulaStoresAllTenRowsForThePositionScreen()throws Exception{
        var p=BoardProgramR24.policy(PolicyAstR27.leaf(BoardCohortR24.OP,1,2),
                IdeaFamilyR27.meta("I05","GENERATE",1,555,"test"));
        assertEquals(0,p.position);
        var file=ResearchDutyR24AndroidTest.file();
        try{
            Original x;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                x=new Original(db,p);
                var q=withPrior(x);
                var proof=new FreezeReturnR24.Attempt(q,Collections.singletonList(new FreezeReturnR24.Key(ID,x.target)),edge());
                commit(db,q,true);
                commit(db,proof.returned(edge()).get(0),true);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var b=restored(db,x);
                assertEquals(x.frame.selected,b.position);
                assertEquals(x.act==1,b.acted);
                assertFalse(b.settled);
                assertEquals(1,count(db,"SELECT count(*) FROM r27_live_frozen"));
                assertTrue(BoardOriginalR24.matches(db,p,ID,x.target,b.position));
                assertFalse(BoardOriginalR24.matches(db,p,ID,x.target,b.position%10+1));
                for(int i=0;i<10;i++){
                    int total=0;
                    for(int j=0;j<10;j++){
                        assertEquals(x.frame.values[10*i+j],b.probability(i,j),0.);
                        if(b.included(i,j))total++;
                    }
                    assertEquals(3,total);
                    assertEquals(0,b.opened(i));
                }
                int[] ranking=b.ranking();
                assertEquals(b.position-1,ranking[0]);int mask=0;
                for(int j=0;j<10;j++){
                    int row=ranking[j];mask|=1<<row;
                    if(j>0)assertTrue(x.frame.merit[ranking[j-1]]>=x.frame.merit[row]);
                    assertEquals(j==0,b.rankingLine(row).contains("原选"));
                    assertTrue(b.rankingLine(row).contains(b.members(row)));
                    assertFalse(b.rankingLine(row).contains("开出"));
                }
                assertEquals(1023,mask);ranking[0]=-1;
                assertEquals(b.position-1,b.ranking()[0]);
                assertTrue(b.margin().contains("领先次高"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void exactIncumbentClockAndTenRowsSurviveIndependentDatabases()throws Exception{
        int gene=BoardPreferenceR24.code(0,1,4,1)|BoardRoutingR24.MARK;
        var p=BoardProgramR24.policy(PolicyAstR27.leaf(BoardPreferenceR24.OP,1,2,gene),
                IdeaFamilyR27.meta("I04","GENERATE",1,501,"test"));
        var s=BoardProgramR24.policy(BoardMatchedR24.offer(p),
                IdeaFamilyR27.meta("I10","REPAIR",2,503,"test",p.policyHash()));
        var file=ResearchDutyR24AndroidTest.file();
        var other=ResearchDutyR24AndroidTest.file();
        try{
            Original x,old;
            try(var db=SQLiteDatabase.openOrCreateDatabase(other,null)){
                old=new Original(db,p);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                x=new Original(db,s);
                assertEquals(old.frame.selected,x.frame.reference.prior);
                assertEquals(BoardReferenceR24.SIGNAL,x.frame.reference.kind);
                assertEquals(old.act,x.act);
                assertArrayEquals(old.frame.masks,x.frame.masks);
                assertArrayEquals(old.frame.values,x.frame.values,0.);
                var q=withPrior(x);
                var proof=new FreezeReturnR24.Attempt(q,Collections.singletonList(new FreezeReturnR24.Key(ID,x.target)),edge());
                commit(db,q,true);
                commit(db,proof.returned(edge()).get(0),true);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals(1,count(db,COUNT));
                assertEquals(1,count(db,"SELECT count(*) FROM r27_live_frozen"));
                assertEquals(old.frame.selected,count(db,"SELECT prior FROM r24_board_reference"));
                assertEquals(x.frame.selected,count(db,"SELECT position FROM r27_live_frozen"));
                assertTrue(BoardOriginalR24.matches(db,s,ID,x.target,x.frame.selected));
                assertTrue(restored(db,x).prior().contains("同日比较"));
            }
        }finally{
            SQLiteDatabase.deleteDatabase(file);
            SQLiteDatabase.deleteDatabase(other);
        }
    }
    @Test public void sameDateAlternativeBoundBeforeRevealDoesNotReplaceAction()throws Exception{
        int gene=BoardPreferenceR24.code(0,1,4,1)|BoardRoutingR24.MARK|BoardSignalR24.MARK;
        var policy=BoardProgramR24.policy(PolicyAstR27.leaf(BoardPreferenceR24.OP,1,2,gene),
                IdeaFamilyR27.meta("I04","GENERATE",1,501,"test"));
        var file=ResearchDutyR24AndroidTest.file();
        final String sql="SELECT count(*) FROM r24_board_reference";
        try{
            Original x;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                x=new Original(db,policy);assertNotNull(x.frame.reference);
                assertEquals(BoardReferenceR24.SIGNAL,x.frame.reference.kind);
                commit(db,withPrior(x),false);assertEquals(0,count(db,sql));assertEquals(0,count(db,COUNT));
                var q=withPrior(x);
                var proof=new FreezeReturnR24.Attempt(q,Collections.singletonList(new FreezeReturnR24.Key(ID,x.target)),edge());
                commit(db,q,true);
                commit(db,proof.returned(edge()).get(0),true);
                commit(db,withPrior(x),true);
                assertEquals(1,count(db,sql));assertEquals(1,count(db,COUNT));
                assertEquals(x.frame.reference.prior,count(db,"SELECT prior FROM r24_board_reference"));
                assertEquals(x.frame.selected,count(db,"SELECT position FROM r27_live_frozen"));
                for(String change:new String[]{"UPDATE r24_board_reference SET prior=1","DELETE FROM r24_board_reference",
                        "INSERT OR REPLACE INTO r24_board_reference SELECT * FROM r24_board_reference"}){
                    try{db.execSQL(change);fail(change);}catch(RuntimeException denied){assertEquals(1,count(db,sql));}
                }
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var b=restored(db,x);
                assertTrue(b.prior(),b.prior().contains("同日比较"));
                assertTrue(BoardReceiptR24.changes(Collections.singletonList(b)).contains("暂无已结"));
                db.execSQL("DROP TRIGGER r24_board_reference_no_update");
                db.execSQL("UPDATE r24_board_reference SET seal='tampered'");
                assertEquals("",restored(db,x).prior());
                assertTrue(BoardOriginalR24.matches(db,x.s.spec,ID,x.target,x.frame.selected));
                db.execSQL("DROP TABLE r24_board_reference");
                assertEquals("",restored(db,x).prior());
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    /** Isolated paired outcomes. Explicitly exercise the accounting
     * boundary with both opposite results on a single permutation. */
    @Test public void alternativeCanExplainRescueOrLossButCannotSettleTwice()throws Exception{
        for(int result=0;result<=1;result++){
            var file=ResearchDutyR24AndroidTest.file();
            try{
                Original x;
                int prior;
                try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    // Use the settlement schema, including the rolling store's
                    // row key. The ranking-only miniature has no _id column.
                    var parent=BoardProgramR24.policy(PolicyAstR27.leaf(BoardProgramR24.RELATION,0,1),
                            IdeaFamilyR27.meta("I04","GENERATE",1,501,"paired-outcomes"));
                    x=new Original(db,parent);var f=x.frame;
                    prior=f.selected%10+1;
                    var r=new BoardReferenceR24(BoardReferenceR24.ROLE,prior,0,0);
                    var proposal=new BoardFieldR24.Frame(f.index,f.ordinal,f.selected,f.settled,
                            f.values,f.merit,f.masks,f.mixture,f.modelVersion,r);
                    var q=new ResearchWriteQueueR27.Batch();
                    LiveShadowsR27.addOriginalR24(q,x.s,x.target,issue(T),x.end,true,x.p,x.a,x.b,x.c,1,
                            "FROZEN",null,proposal,x.dataset,4,5);
                    assertEquals(3,q.ops.size());
                    long at=AT-10000;
                    var head=q.ops.get(0);
                    int start=head.sql.indexOf("CAST(strftime("),end=head.sql.lastIndexOf(",?)");
                    assertTrue(start>0&&end>start);
                    q.ops.set(0,new ResearchWriteQueueR27.Op(head.sql.substring(0,start)+at+head.sql.substring(end),head.args));
                    var proof=new FreezeReturnR24.Attempt(q,Collections.singletonList(new FreezeReturnR24.Key(ID,x.target)),
                            new FreezeReturnR24.Edge("TEST_CLOCK",at-10,1));
                    commit(db,q,true);
                    commit(db,proof.returned(new FreezeReturnR24.Edge("TEST_CLOCK",at+10,21)).get(0),true);
                }
                try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    var d=new com.ethk3.novaonepro.Models.Draw();d.issue=issue(T);d.openTime=AT;
                    int i=x.frame.selected-1,j=prior-1;
                    int a=0,b=0;
                    while(((x.frame.masks[i]>>>a)&1)!=result)a++;
                    while(a==b||((x.frame.masks[j]>>>b)&1)==result)b++;
                    int[] y=d.numbers;y[i]=a+1;y[j]=b+1;
                    int v=0;
                    for(int k=0;k<10;k++)if(k!=i&&k!=j){
                        while(v==a||v==b)v++;
                        y[k]=++v;
                    }
                    assertTrue(ReplayDatasetR27.legal(y));
                    RetainedSettlementR24AndroidTest.tx(db,()->com.ethk3.novaonepro.RollingFixtureR24.save(db,d));
                    var pieces=LiveShadowsR27.settleOutcomeChunksR31(db,x.target,new long[1],16);
                    assertEquals(1,pieces.size());commit(db,pieces.get(0),true);
                    assertTrue(LiveShadowsR27.settleOutcomeChunksR31(db,x.target,new long[1],16).isEmpty());
                    var receipt=restored(db,x);
                    assertTrue(receipt.settled);assertEquals(result==1,receipt.hit);
                    String text=BoardReceiptR24.changes(Collections.singletonList(receipt));
                    assertTrue(text,text.contains("挽回 "+result+"    丢失 "+(1-result)));
                    assertEquals(1,count(db,"SELECT count(*) FROM "+FreezeReturnR24.RESULT));
                    // No insertion after the opening, even if an external
                    // maintenance error has removed the original diagnostic.
                    db.execSQL("DROP TRIGGER r24_board_reference_no_delete");
                    db.execSQL("DELETE FROM r24_board_reference");
                    try{
                        db.execSQL("INSERT INTO r24_board_reference SELECT policy_hash,target_ordinal,binding,1,1,0,0,'x' FROM r24_board_predraw");
                        fail("added after opening");
                    }catch(RuntimeException denied){assertEquals(0,count(db,"SELECT count(*) FROM r24_board_reference"));}
                    assertEquals(result==1,restored(db,x).hit);
                }
            }finally{SQLiteDatabase.deleteDatabase(file);}
        }
    }
    static PolicySpecR27 contest(PolicySpecR27 a,PolicySpecR27 b){
        return BoardProgramR24.policy(BoardBlendR24.contest(a.ast,b.ast),
                IdeaFamilyR27.meta("I11",BoardGrowthR24.COMBINE,4,105,"fixture",a.policyHash(),b.policyHash()));
    }
    @Test public void contestSettlesOnlyThePredrawSiteWithItsOppositeNextDoor()throws Exception{
        var p=contest(BoardMatrixR24AndroidTest.program(BoardProgramR24.TRANSPORT,0),
                BoardMatrixR24AndroidTest.program(BoardSequenceR24.LINK,1));
        for(int expected=0;expected<=1;expected++){
            var file=ResearchDutyR24AndroidTest.file();
            try{
                long at=AT-10000;
                Original x;
                try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    x=new Original(db,p);assertEquals(0,p.position);
                    var q=x.batch();
                    // Only the fixture clock is replaced. The second INSERT still seals the original.
                    var insert=q.ops.get(0);
                    int start=insert.sql.indexOf("CAST(strftime("),end=insert.sql.lastIndexOf(",?)");
                    assertTrue(start>0&&end>start);
                    q.ops.set(0,new ResearchWriteQueueR27.Op(insert.sql.substring(0,start)+at+insert.sql.substring(end),insert.args));
                    var receipt=new FreezeReturnR24.Attempt(q,Collections.singletonList(new FreezeReturnR24.Key(ID,x.target)),
                            new FreezeReturnR24.Edge("LOCAL_TEST",at-10,40));
                    commit(db,q,true);
                    commit(db,receipt.returned(new FreezeReturnR24.Edge("LOCAL_TEST",at+10,60)).get(0),true);
                    assertNull(FreezeReturnR24.one(db,ID,x.target).predraw());
                    assertEquals(-1,count(db,"SELECT hit FROM r27_live_frozen"));
                }
                try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    int pos=x.frame.selected;
                    assertTrue(BoardOriginalR24.matches(db,p,ID,x.target,pos));
                    var draw=new com.ethk3.novaonepro.Models.Draw();draw.issue=issue(T);draw.openTime=AT;
                    int miss=1;
                    while(miss==x.a||miss==x.b||miss==x.c)miss++;
                    int[] row=draw.numbers;
                    row[pos-1]=expected==1?x.a:miss;row[pos%10]=expected==0?x.a:miss;
                    int num=0;
                    for(int i=0;i<10;i++)if(i!=pos-1&&i!=pos%10){
                        do{num++;}while(num==x.a||num==miss);
                        row[i]=num;
                    }
                    RetainedSettlementR24AndroidTest.tx(db,()->com.ethk3.novaonepro.RollingFixtureR24.save(db,draw));
                    long[] planned={0};
                    var list=LiveShadowsR27.settleOutcomeChunksR31(db,x.target,planned,16);
                    assertEquals(1,list.size());assertEquals(1,planned[0]);
                    commit(db,list.get(0),false);assertNull(FreezeReturnR24.one(db,ID,x.target).verdict);
                    commit(db,list.get(0),true);
                    var fact=FreezeReturnR24.one(db,ID,x.target);
                    assertTrue(fact.verdict.reason,fact.valid());
                    assertEquals(pos,fact.f.pos);assertEquals(row[pos-1],fact.verdict.actual);
                    assertEquals(expected,fact.f.hit);assertEquals(1-expected,fact.hit(row[pos%10]));
                    assertTrue(LiveShadowsR27.settleOutcomeChunksR31(db,x.target,new long[1],16).isEmpty());
                    assertEquals(1,count(db,"SELECT count(*) FROM "+FreezeReturnR24.RESULT));
                }
            }finally{SQLiteDatabase.deleteDatabase(file);}
        }
    }
    @Test public void selectedPositionAndOtherNineRowsSurviveRestartAndCannotChange()throws Exception{
        var file=ResearchDutyR24AndroidTest.file();
        try{
            Original x;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                x=new Original(db);
                var q=x.batch();
                commit(db,q,false);assertEquals(0,count(db,COUNT));assertEquals(0,count(db,"SELECT count(*) FROM r27_live_frozen"));
                var proof=new FreezeReturnR24.Attempt(q,Collections.singletonList(new FreezeReturnR24.Key(ID,x.target)),edge());
                commit(db,q,true);
                commit(db,proof.returned(edge()).get(0),true);
                commit(db,x.batch(),true);assertEquals(1,count(db,COUNT));
                assertEquals(1,count(db,"SELECT count(*) FROM r27_live_frozen"));
                assertEquals(x.frame.selected,count(db,"SELECT position FROM r27_live_frozen"));
                assertTrue(BoardOriginalR24.matches(db,x.s.spec,ID,x.target,x.frame.selected));
                assertFalse(BoardOriginalR24.matches(db,x.s.spec,ID,x.target,x.frame.selected%10+1));
                assertTrue(new BoardOriginalR24.Owners(db).accepts(FreezeReturnR24.one(db,ID,x.target).f));
                for(String sql:new String[]{"UPDATE r24_board_predraw SET source_revision=9",
                        "DELETE FROM r24_board_predraw","INSERT OR REPLACE INTO r24_board_predraw SELECT * FROM r24_board_predraw"}){
                    try{db.execSQL(sql);fail(sql);}catch(RuntimeException immutable){assertEquals(1,count(db,COUNT));}
                }
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var rows=RankedResultR24.observations(db,ID,Long.MAX_VALUE,10,null);
                assertEquals(1,rows.size());assertEquals("PENDING",rows.peekFirst().status);
                var formula=FormulaDescriptionR24.read(x.s.spec.policyHash(),x.s.spec.fullJson());
                var page=BoardOriginalR24.page(db,null,ID,formula,rows,Long.MAX_VALUE);
                assertTrue(page.accepts(rows.peekFirst()));
                assertTrue(page.detail(),page.detail().contains("选第 "+x.frame.selected+" 位"));
                assertTrue(page.detail().contains("4096 期"));
                // Deliberately damage this disposable DB after restart.
                db.execSQL("DROP TRIGGER r24_board_predraw_no_update");
                db.execSQL("UPDATE r24_board_predraw SET board=zeroblob("+BoardOriginalR24.BYTES+")");
                assertFalse(BoardOriginalR24.matches(db,x.s.spec,ID,x.target,x.frame.selected));
                assertFalse(new BoardOriginalR24.Owners(db).accepts(FreezeReturnR24.one(db,ID,x.target).f));
                assertFalse(BoardOriginalR24.page(db,null,ID,formula,rows,Long.MAX_VALUE).accepts(rows.peekFirst()));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void proofRequiresTheSameSiteSourceAndOriginalDecision()throws Exception{
        for(int decision=0;decision<=1;decision++){
            var file=ResearchDutyR24AndroidTest.file();
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                Original x=new Original(db);
                commit(db,x.batch(decision),true);
                int pos=x.frame.selected,wrong=pos%10+1;
                assertArrayEquals(new int[]{0,pos,0},BoardOriginalR24.sites(db,x.s.spec,ID,x.target-1,x.target+1));
                assertArrayEquals(new int[]{0},BoardOriginalR24.sites(db,x.s.spec,"wrong",x.target,x.target));
                var proof=new LinkedHashMap<String,Object>();
                assertFalse(BoardOriginalR24.bindChoice(db,x.s.spec,ID,x.target,wrong,4,5,proof));
                assertFalse(BoardOriginalR24.bindChoice(db,x.s.spec,ID,x.target,pos,5,5,proof));
                assertFalse(BoardOriginalR24.bindChoice(db,x.s.spec,ID,x.target,pos,4,6,proof));
                assertTrue(proof.isEmpty());
                boolean action=BoardOriginalR24.bindChoice(db,x.s.spec,ID,x.target,pos,4,5,proof);
                assertEquals(decision==1,action);
                if(!action){assertTrue(proof.isEmpty());continue;}
                assertFalse(BoardOriginalR24.bindChoice(db,x.s.spec,ID,x.target,pos,4,5,proof));
                byte[] bytes=StoreR27.pack(x.p);
                assertTrue(BoardOriginalR24.archived(proof,x.s.spec,ID,x.target,issue(T),pos,bytes,x.a,x.b,x.c,x.end,4,5));
                assertFalse(BoardOriginalR24.archived(proof,x.s.spec,ID,x.target,issue(T),wrong,bytes,x.a,x.b,x.c,x.end,4,5));
                assertFalse(BoardOriginalR24.archived(proof,x.s.spec,ID,x.target,issue(T),pos,bytes,x.a,x.b,x.c,x.end,5,5));
                assertFalse(BoardOriginalR24.archived(proof,x.s.spec,ID,x.target,issue(T),pos,bytes,x.a,x.b,x.c,x.end,4,6));
                var surface=BoardActionSurfaceR24.read(proof,x.s.spec,ID,x.target,issue(T),pos,x.p,x.a,x.b,x.c,x.end,4,5);
                assertTrue(surface.joint());
                int selected=0;
                for(var id:com.ethk3.novaonepro.K3ActionSpaceEngine.enumerateIdentityUniverse()){
                    int other=1;while(other==id.n1||other==id.n2||other==id.n3)other++;
                    var row=new com.ethk3.novaonepro.V51Models.PositionAction(id.position,id.n1,id.n2,id.n3,
                            other,.30,.30,0.,0.,0.,0.,new double[0],"fixture",id.globalOrdinal+1,"test");
                    int base=10*(id.position-1);
                    assertEquals(x.frame.values[base+id.n1-1]+x.frame.values[base+id.n2-1]+x.frame.values[base+id.n3-1],
                            surface.mass(row),0.);
                    if(surface.selected(row)){assertEquals(pos,id.position);selected++;}
                }
                assertEquals(1,selected);
                var archive=(Map<String,Object>)proof.get("predrawBoardR24");
                String edges=(String)archive.get("edges");
                archive.put("edges",edges.substring(0,edges.length()-1)+(edges.endsWith("0")?"1":"0"));
                assertThrows(IllegalArgumentException.class,()->BoardActionSurfaceR24.read(proof,x.s.spec,ID,x.target,
                        issue(T),pos,x.p,x.a,x.b,x.c,x.end,4,5));
                assertFalse(BoardOriginalR24.archived(proof,x.s.spec,ID,x.target,issue(T),pos,bytes,x.a,x.b,x.c,x.end,4,5));
            }finally{SQLiteDatabase.deleteDatabase(file);}
        }
    }
    @Test public void tenNeuralCallsAndOnlyOneFrozenPositionMustSurviveTogether() throws Exception {
        try(var db=SQLiteDatabase.create(null)){
            RetainedSettlementR24AndroidTest.setup(db,true);
            for(String sql:ModelSurfaceStoreR30.DDL)db.execSQL(sql);
            long now=System.currentTimeMillis(),target=ordinal(T),deadline=now+120000;
            var history=ForecastWindowR24AndroidTest.data(target,now);
            int last=history.size()-1;
            var s=new LiveShadowsR27.Shadow();s.id=ID;s.tau=1.;
            s.spec=BoardProgramR24.policy(PolicyAstR27.leaf(BoardNeuralR24.OP,0,0),
                    IdeaFamilyR27.meta("I08","GENERATE",1,511,"fixture"));
            db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at,base_policy)"+
                    " VALUES(?,?,1.0,?,0,'OBSERVE','fixture',1,1,?)",new Object[]{ID,s.spec.fullJson(),new byte[80],s.spec.policyHash()});
            try(var cache=new FeatureCacheR27(history)){
                var input=AtomReplayR27.buildAsOf(history,last,now);
                assertNotNull(input);
                var a=input.frame;
                int width=10+AtomReplayR27.features(a.values[0],a.present[0],true).length;
                var ref=new ModelSurfaceProviderR30.FrozenModelRef(new AtomNetR27(width,7).encode(),target-1,now-10);
                var prepared=ModelSurfaceStoreR30.prepareLive(new ModelSurfaceStoreR30.Prepared(),cache,deadline,ref,false);
                assertEquals(10,prepared.rows.size());
                var box=new BoardFieldR24.Frame[1];
                double[] x=ReplayEvaluatorR27.predictNext(s.spec,cache,s.tau,null,null,box);
                assertTrue(Double.isFinite(x[0]));var b=box[0];assertNotNull(b);
                assertTrue(BoardPublicationR24.aligned(cache,prepared,target,last,b.modelVersion));
                int pos=b.selected;
                var batch=new ResearchWriteQueueR27.Batch();
                // Force only the eligibility of this isolated proof fixture.
                // No deployment, provider, or external order exists.
                LiveShadowsR27.addOriginalR24(batch,s,target,issue(T),deadline,true,Arrays.copyOf(x,10),
                        1+(int)x[10],1+(int)x[11],1+(int)x[12],1,"FROZEN",null,b,history.datasetHash,4,5);
                ModelSurfaceStoreR30.calls(batch,ID,s.spec,target,cache,prepared,true,null);
                commit(db,batch,false);
                assertEquals(0,count(db,COUNT));
                assertEquals(0,count(db,"SELECT count(*) FROM r30_model_call"));
                for(String table:new String[]{"r30_model_surface","r30_model_call"})for(int k:new int[]{1,9,10}){
                    db.execSQL("CREATE TRIGGER omit BEFORE INSERT ON "+table+" WHEN NEW.position="+k+
                            " BEGIN SELECT RAISE(IGNORE); END");
                    try{
                        assertFalse(table+" dropped position "+k,AtomStep35Test.transaction(db,batch));
                    }finally{db.execSQL("DROP TRIGGER omit");}
                    assertEquals(0,count(db,COUNT));
                    assertEquals(0,count(db,"SELECT count(*) FROM r27_live_frozen"));
                    assertEquals(0,count(db,"SELECT count(*) FROM r30_model_surface"));
                    assertEquals(0,count(db,"SELECT count(*) FROM r30_model_call"));
                }
                for(String bad:new String[]{"probability_hash='wrong'","required_count=1",
                        "model_hash='other'","frozen_at=frozen_at+1","called_at=frozen_at+1","position=1"}){
                    db.execSQL("CREATE TRIGGER alter_call AFTER INSERT ON r30_model_call WHEN NEW.position=9 "+
                            "BEGIN UPDATE r30_model_call SET "+bad+" WHERE call_key=NEW.call_key; END");
                    try{assertFalse(bad,AtomStep35Test.transaction(db,batch));}
                    finally{db.execSQL("DROP TRIGGER alter_call");}
                    assertEquals(0,count(db,COUNT));
                    assertEquals(0,count(db,"SELECT count(*) FROM r30_model_call"));
                }
                commit(db,batch,true);
                assertEquals(1,count(db,COUNT));
                assertEquals(1,count(db,"SELECT count(*) FROM r27_live_frozen"));
                assertEquals(10,count(db,"SELECT count(DISTINCT position) FROM r30_model_call WHERE status='MATCHED' AND required_count=10"));
                var proof=new LinkedHashMap<String,Object>();
                assertTrue(BoardOriginalR24.bindChoice(db,s.spec,ID,target,pos,4,5,proof));
                assertFalse(BoardOriginalR24.bindChoice(db,s.spec,ID,target,pos%10+1,4,5,new LinkedHashMap<>()));
                prepared.bind(cache);
                assertFalse(BoardPublicationR24.aligned(cache,prepared,target,last,b.modelVersion));
                // Removing an unselected input must also revoke proof.
                db.execSQL("DELETE FROM r30_model_call WHERE position=?",new Object[]{pos%10+1});
                assertFalse(BoardOriginalR24.bindChoice(db,s.spec,ID,target,pos,4,5,new LinkedHashMap<>()));
            }
        }
    }
    @Test public void noRetrofitOrReplacementFromAnIdenticalForecast()throws Exception{
        var file=ResearchDutyR24AndroidTest.file();
        try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            Original x=new Original(db);
            var q=x.batch();var op=q.ops.get(0);
            db.execSQL(op.sql,op.args); // legacy or incomplete original
            commit(db,x.batch(),true);
            assertEquals(0,count(db,COUNT));
            assertFalse(BoardOriginalR24.matches(db,x.s.spec,ID,x.target,x.frame.selected));
            assertNull(BoardOriginalR24.unpack(BoardOriginalR24.pack(x.frame),x.target,x.frame.selected%10+1,
                    StoreR27.pack(x.p),x.a,x.b,x.c,x.act));
            double[] corrupt=x.p.clone();corrupt[0]+=1e-7;
            assertNull(BoardOriginalR24.unpack(BoardOriginalR24.pack(x.frame),x.target,x.frame.selected,
                    StoreR27.pack(corrupt),x.a,x.b,x.c,x.act));
            x.frame.merit[x.frame.selected%10]=x.frame.merit[x.frame.selected-1];
            try{x.batch();fail("tied site");}catch(IllegalArgumentException expected){assertEquals(0,count(db,COUNT));}
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
