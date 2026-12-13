package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.r952.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ResearchFeedbackCP12.*;
import static com.ethk3.novaonepro.FamilyHistoryR24.*;
import static com.ethk3.novaonepro.FindingWorkR24.read;
import static com.ethk3.novaonepro.FindingWorkR24.h;
import static com.ethk3.novaonepro.FindingWorkR24AndroidTest.issue;
import static com.ethk3.novaonepro.FindingWorkR24AndroidTest.tx;
import static com.ethk3.novaonepro.FindingWorkR24AndroidTest.count;
import static com.ethk3.novaonepro.PeerSearchR24AndroidTest.*;

/** Isolated clock and order faults, never future performance. */
@RunWith(AndroidJUnit4.class)
public final class FamilyHistoryR24AndroidTest {
    static final class Fixture implements AutoCloseable{
        final SQLiteDatabase db=SQLiteDatabase.create(null);
        final PeerFixtureR24 left=new PeerFixtureR24(false),right=new PeerFixtureR24(true);
        final Source early=at(101);
        Source at(int n){
            Source s=source(left,0);s.issue=issue(n);s.hash=h("settled|"+n);s.fingerprint=h("observed|"+s.hash);
            return s;
        }
        Fixture(){
            tx(db,()->{
                schema(db,left,right);actionTables(db,early,source(right,1));
                db.execSQL("ALTER TABLE r952_candidate ADD COLUMN created_issue TEXT");
                db.execSQL("ALTER TABLE r952_candidate ADD COLUMN created_at INTEGER");
                db.execSQL("UPDATE r952_candidate SET created_issue=?,created_at=1",new Object[]{issue(-1)});
                db.execSQL("INSERT INTO research_cp4_window_binding VALUES(?,?,?)",
                        new Object[]{early.window,early.life,h("test-plan")});
                FamilyHistoryR24.install(db);FamilyHistoryR24.install(db);
                observations(db,early,1,100,true);
            });
            assertEquals(CandidateAstR952.Family.LINEAR,family(left.ast.canonical));
        }
        void closeAt(Source s){
            tx(db,()->capture(db,s.hash,s.window,s.issue,System.currentTimeMillis()));
        }
        Finding propose(int n){
            Source s=at(n);
            Finding f=FindingWorkR24AndroidTest.finding(s,"CALIBRATION_ERROR",issue(n-7),100);
            tx(db,()->commitFinding(db,s,f));
            assertEquals("PROPOSED",read(db,"SELECT state FROM research_action_v2 WHERE action_id=?",f.actionId));
            return f;
        }
        void noOp(Finding f){
            db.execSQL("UPDATE research_action_v2 SET state='NO_OP',last_error='NO_OP_EXISTING_STRUCTURE'"
                    +" WHERE action_id=? AND state='PROPOSED'",new Object[]{f.actionId});
            assertEquals("1",read(db,"SELECT changes()"));
            terminal(db,f.actionId,null);
        }
        void failed(int n){
            Finding f=propose(n);tx(db,()->noOp(f));
        }
        Decision choice(Source s){return choose(db,s,LIMIT);}
        public void close(){db.close();}
    }
    @Test public void lateFinishBackdatedInsertAndRollbackCanNeverMoveThePreviousThreshold(){
        try(Fixture f=new Fixture()){
            SQLiteDatabase db=f.db;
            assertEquals("UNRECONSTRUCTABLE_NO_SETTLEMENT_CUT",f.choice(f.early).record.get("status"));
            f.failed(31);f.failed(32);Finding waiting=f.propose(33);
            db.beginTransaction();
            try{f.noOp(waiting);assertEquals(3L,count(db,OUTCOME));}finally{db.endTransaction();}
            assertEquals(2L,count(db,OUTCOME));
            f.closeAt(f.early);
            Decision before=f.choice(f.early);
            assertTrue(before.proposed.isEmpty());assertEquals(2,((List<?>)before.record.get("votes")).size());
            tx(db,()->f.noOp(waiting));f.failed(27);
            assertEquals(4L,count(db,OUTCOME));
            assertEquals(before.record,f.choice(f.early).record);
            Source next=f.at(102);f.closeAt(next);
            Decision later=f.choice(next);assertFalse(later.proposed.isEmpty());
            assertEquals(3,((List<?>)later.record.get("votes")).size());
            assertTrue(((List<?>)later.record.get("votes")).contains(waiting.actionId));
            assertEquals("QUORUM",later.record.get("status"));
            tx(db,()->{
                db.execSQL("UPDATE r952_candidate SET state='QUALITY_PRUNED' WHERE candidate_id=?",new Object[]{f.left.learner});
                db.execSQL("INSERT INTO r952_candidate VALUES(?,?,?,'NURSERY',?,1)",new Object[]{
                        "late",f.right.ast.canonical,h("late"),issue(17)});
            });
            assertEquals(later.record,f.choice(next).record);
            assertEquals(before.record,f.choice(f.early).record);
            Source newest=f.at(103);f.closeAt(newest);
            assertNotEquals(later.record.get("member_root"),f.choice(newest).record.get("member_root"));
            assertEquals(2L,count(db,MEMBER));
            try{tx(db,()->db.execSQL("UPDATE "+OUTCOME+" SET terminal='CONFIRMED'"));fail();}
            catch(android.database.sqlite.SQLiteException expected){assertTrue(expected.getMessage().contains("R24_FAMILY_HISTORY_FIXED"));}
        }
    }
    @Test public void threeLaterSourcesAndUnobservableEarlierOutcomesAreNeverEarlyEvidence(){
        try(Fixture f=new Fixture()){
            SQLiteDatabase db=f.db;
            Finding delayed=f.propose(25);
            tx(db,()->db.execSQL("INSERT INTO draws(issue,dirty) VALUES(?,0)",new Object[]{issue(105)}));
            tx(db,()->f.noOp(delayed));
            f.failed(102);f.failed(103);f.failed(104);
            f.closeAt(f.early);
            assertEquals(0,((List<?>)f.choice(f.early).record.get("votes")).size());
            Source late=f.at(106);f.closeAt(late);
            assertEquals(3,((List<?>)f.choice(late).record.get("votes")).size());
            assertEquals(0L,count(db,CHOICE));
        }
    }
    @Test public void selectionBoundToTheIssuedActionAndItsOriginalEvidence(){
        try(Fixture f=new Fixture()){
            SQLiteDatabase db=f.db;
            f.failed(31);f.failed(32);f.failed(33);f.closeAt(f.early);
            Source source=f.early;Decision picked=f.choice(source);
            assertEquals("FREQUENCY",picked.proposed);
            Finding plan=FindingWorkR24AndroidTest.finding(source,"CALIBRATION_ERROR",issue(88),100);
            plan.familyCut=picked.record;plan.reason="THREE_UNCONFIRMED_ACTIONS_LAST_300";
            plan.type=plan.operator="NEW_FAMILY";
            plan.json=StrictCanonicalJson.writeContext(Map.of("family_selection_r24",picked.record));
            plan.evidence=h(plan.json);
            finishProposal(source,plan,"","",picked.proposed,Collections.emptyList());
            tx(db,()->commitFinding(db,source,plan));
            String original=read(db,"SELECT proposal_json FROM research_action_v2 WHERE action_id=?",plan.actionId);
            requireAction(db,plan.actionId,original);
            assertEquals(1L,count(db,CHOICE));
            assertEquals(4L,count(db,ResearchTaskQueueR967.TABLE));
            Map<String,Object> changed=new TreeMap<>(StrictCanonicalJson.readContextObject(original));
            changed.put("new_family","TREE");
            try{requireAction(db,plan.actionId,StrictCanonicalJson.writeContext(changed));fail();}
            catch(IllegalStateException expected){assertEquals("R24_FAMILY_CHOICE_CHANGED",expected.getMessage());}
            assertEquals(original,read(db,"SELECT proposal_json FROM research_action_v2 WHERE action_id=?",plan.actionId));
        }
    }
}
