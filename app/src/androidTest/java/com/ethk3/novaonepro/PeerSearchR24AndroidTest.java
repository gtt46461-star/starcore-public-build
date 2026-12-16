package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.r952.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ResearchFeedbackCP12.*;
import static com.ethk3.novaonepro.PeerSearchR24.*;
import static com.ethk3.novaonepro.FindingWorkR24.h;
import static com.ethk3.novaonepro.FindingWorkR24.read;
import static com.ethk3.novaonepro.FindingWorkR24AndroidTest.issue;
import static com.ethk3.novaonepro.FindingWorkR24AndroidTest.tx;
import static com.ethk3.novaonepro.FindingWorkR24AndroidTest.count;

/** Engineering-only cohort. These controlled outcomes never enter a phone store. */
@RunWith(AndroidJUnit4.class)
public final class PeerSearchR24AndroidTest {
    static final long LIMIT=Long.MAX_VALUE;
    static String life(int i){return "L"+(i<10?"0":"")+i;}
    static Source source(PeerFixtureR24 fixture,int rank){
        Source s=FindingWorkR24AndroidTest.source(101,0);
        s.parent=fixture.learner;s.key=fixture.key;s.parentHash=fixture.ast.structuralHash;
        s.freezeHash=fixture.structure;s.ast=fixture.ast;s.position=1;s.modelHash=fixture.model.hash();
        s.manifestHash=FeatureManifestR952.forAst(fixture.ast).hash;s.life=life(rank);
        s.fingerprint=h("fixture|"+s.life+"|"+s.key);return s;
    }
    static void graph(SQLiteDatabase db,PeerFixtureR24 f){
        db.execSQL("INSERT INTO "+ResearchEvaluationRunR967.ALL+" VALUES(?,?,?,?,?,?,?,?,'','','',0,?,?)",
                new Object[]{f.id,f.learner,f.ast.canonical,f.model.payload(),f.structure,f.model.hash(),issue(-2),issue(-1),1L,h("fixture|"+f.id)});
        db.execSQL("INSERT INTO r952_candidate VALUES(?,?,?,'ACTIVE')",new Object[]{f.learner,f.ast.canonical,f.ast.structuralHash});
        db.execSQL("INSERT INTO "+ResearchLifecycleR932.TABLE+" VALUES(?,'OBSERVING')",new Object[]{f.key});
    }
    static void schema(SQLiteDatabase db,PeerFixtureR24 left,PeerFixtureR24 right){
        FeedbackCursorR24AndroidTest.schema(db);
        db.execSQL("CREATE TABLE "+REV+"(generation INTEGER PRIMARY KEY AUTOINCREMENT,source_table TEXT NOT NULL,"
                +"source_rowid INTEGER NOT NULL,UNIQUE(source_table,source_rowid))");
        db.execSQL("CREATE TRIGGER cp12_revision_research_formal_observation_cp12_insert AFTER INSERT ON "+OBS+
                " BEGIN INSERT OR REPLACE INTO "+REV+"(source_table,source_rowid) VALUES('"+OBS+"',NEW.rowid); END");
        db.execSQL("CREATE TABLE "+ResearchLifecycleR932.TABLE+"(candidate_key TEXT PRIMARY KEY,state TEXT)");
        db.execSQL("CREATE TABLE research_cp4_candidate_resource(candidate_key,target_issue,prediction_hash,execution_proof_hash,"
                +"position,regime_id,regime_policy_hash,drift_js,elapsed_ns,heap_increment_bytes,heap_samples,measured,"
                +"history_n,created_at,record_hash)");
        db.execSQL("CREATE TABLE research_candidate_execution_r932(candidate_key,target_issue,proof_hash,structural_hash)");
        graph(db,left);graph(db,right);
    }
    static void observations(SQLiteDatabase db,Source member,int from,int to,boolean left){
        for(int i=from;i<=to;i++){
            String issue=issue(i),settled=h("same-draw|"+issue);
            String original=h(member.key+"|"+issue),receipt=h(member.life+"|"+original);
            int hit=left?i%2:1-i%2;
            int first=hit==1?1:4,second=left?2:5,third=left?3:6;
            String label=h("R958_EVAL_LABEL|"+original+"|"+settled+"|1");
            long at=1_770_000_000_000L+i*60000L;
            db.execSQL("INSERT INTO "+OBS+" VALUES(?,?,?,?,?,?,1,1,?,?,?, ?,?,?,?,?)",new Object[]{original,
                    member.life,member.life,member.key,member.parent,issue,AppConfig.buildK3Mask(first,second,third),
                    .30,hit,label,settled,at,receipt,at+60_000});
            db.execSQL("INSERT INTO "+PREDRAW+" VALUES(?,?,?,1,?,?,?, ?,1,?,?,?,'',?)",
                    new Object[]{member.key.substring(10),issue,original,first,second,third,hit,label,settled,at,h("pit"+issue)});
        }
    }
    static void actionTables(SQLiteDatabase db,Source s,Source other){
        // The rolling fixture declares a minimal three-column input pin.
        // Require that exact empty stub before switching to the real queue.
        try(android.database.Cursor pin=db.rawQuery("SELECT sql FROM sqlite_master WHERE type='table' AND name=?",
                new String[]{ResearchTaskQueueR967.PIN})){
            assertTrue(pin.moveToFirst());
            assertEquals("CREATE TABLE v57_research_input_pin_r967(task_id,source_table,source_issue)",pin.getString(0));
        }
        assertEquals(0L,android.database.DatabaseUtils.queryNumEntries(db,ResearchTaskQueueR967.PIN));
        for(String table:List.of("research_action_v2","research_finding_v2",ResearchTaskQueueR967.PIN,ResearchTaskQueueR967.TABLE))
            db.execSQL("DROP TABLE "+table);
        db.execSQL("ALTER TABLE research_cp4_frozen_lifetime ADD COLUMN candidate_key TEXT");
        for(Source member:new Source[]{s,other})db.execSQL("INSERT INTO research_cp4_frozen_lifetime"
                +"(lifetime_id,first_issue,last_issue,candidate_key) VALUES(?,?,?,?)",
                new Object[]{member.life,issue(-1),issue(3001),member.key});
        db.execSQL("CREATE TABLE IF NOT EXISTS research_family_creation_cp12(action_id TEXT PRIMARY KEY)");
        db.execSQL("CREATE TRIGGER cp8_revision_r958_frozen_predraw_update AFTER UPDATE ON "+PREDRAW
                +" BEGIN INSERT OR REPLACE INTO "+REV+"(source_table,source_rowid) VALUES('"+PREDRAW+"',NEW.rowid); END");
        FindingWorkR24AndroidTest.actionSchema(db);
    }
    static Finding fusion(SQLiteDatabase db,Source s,Source other){
        Scan scan=commitPage(db,s,load(db,s));assertTrue(scan.done);
        Peer peer=evaluate(db,s,new Member(other.life,other.key),scan,Collections.emptyMap(),LIMIT).selected;
        assertNotNull(peer);peer.chain=scan.chain;
        Finding f=FindingWorkR24AndroidTest.finding(s,"CALIBRATION_ERROR",issue(1),100);
        f.type="FUSION";f.operator="FIXED_TWO_EXPERT_MIX";f.reason="FORMAL_COMPLEMENTARY_PEER";
        f.witness=peer.witness(s);f.json=StrictCanonicalJson.writeContext(Map.of("paired_witness_r24",f.witness));
        f.evidence=h(f.json);
        return finishProposal(s,f,peer.parent,peer.parentHash,"",List.of(
                expert(s.freezeHash,s.modelHash,s.manifestHash,s.position),
                expert(peer.freezeHash,peer.modelHash,peer.manifestHash,s.position)));
    }
    @Test public void onlyTheOriginalPairCanDriveTheClaimedCompiler(){
        PeerFixtureR24 left=new PeerFixtureR24(false),right=new PeerFixtureR24(true);
        Source s=source(left,0),other=source(right,1);
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            tx(db,()->{
                schema(db,left,right);actionTables(db,s,other);
                observations(db,s,1,100,true);observations(db,other,1,100,false);begin(db,s,1);
            });
            Finding f=fusion(db,s,other);
            tx(db,()->commitFinding(db,s,f));
            assertEquals(1L,count(db,FindingWorkR24.CHARGE));
            ResearchTaskQueueR967.Lease[] claim=new ResearchTaskQueueR967.Lease[1];
            tx(db,()->claim[0]=ResearchTaskQueueR967.claimEvolutionR24(db,System.currentTimeMillis()));
            assertNotNull(claim[0]);assertEquals(f.actionId,claim[0].authorityRef);
            MutationGraphCP12.Proposal proposal=PeerFixtureR24.propose(db,claim[0],left,right);
            assertNotNull(proposal.reason,proposal.ast);
            assertEquals(CandidateAstR952.Family.ENSEMBLE,proposal.ast.family);
            assertNotEquals(left.ast.structuralHash,proposal.ast.structuralHash);
            assertNotEquals(right.ast.structuralHash,proposal.ast.structuralHash);
            String original=proposal.ast.structuralHash;
            tx(db,()->{
                observations(db,s,102,102,true);observations(db,other,102,102,false);
                db.execSQL("UPDATE "+PREDRAW+" SET proof_error='LATE' WHERE target_issue=?",new Object[]{issue(102)});
                requireFusionR24(db,f.actionId,f.proposal);
            });
            assertEquals(original,PeerFixtureR24.propose(db,claim[0],left,right).ast.structuralHash);
            Map<String,Object> exchanged=StrictCanonicalJson.readContextObject(f.proposal);
            exchanged=new TreeMap<>(exchanged);
            exchanged.put("experts",List.of(expert(other.freezeHash,other.modelHash,other.manifestHash,1),
                    expert(s.freezeHash,s.modelHash,s.manifestHash,1)));
            try{validate(db,exchanged,f.witness);fail("swapped teachers");}
            catch(Withdrawn expected){assertEquals("R24_PEER_EXPERT_BINDING",expected.getMessage());}
            db.beginTransaction();
            try{
                db.execSQL("UPDATE "+ResearchLifecycleR932.TABLE+" SET state='REVOKED' WHERE candidate_key=?",
                        new Object[]{other.key});
                try{requireFusionR24(db,f.actionId,f.proposal);fail("revoked peer");}
                catch(Withdrawn expected){assertEquals("R24_PEER_LIFETIME_CHANGED",expected.getMessage());}
            }finally{db.endTransaction();}
            tx(db,()->db.execSQL("UPDATE "+PREDRAW+" SET hit=1-hit WHERE target_issue=? AND candidate_id=?",
                    new Object[]{issue(87),other.key.substring(10)}));
            try{PeerFixtureR24.propose(db,claim[0],left,right);fail("corrected label");}
            catch(Withdrawn expected){assertEquals("R24_PEER_PAIRS_CHANGED",expected.getMessage());}
            assertEquals(2L,count(db,"r952_candidate"));assertEquals(0L,count(db,"research_action_proposal_cp12"));
        }
    }
    @Test public void delayedPeerWithdrawalCannotSpendAnotherDayOrLoop(){
        PeerFixtureR24 left=new PeerFixtureR24(false),right=new PeerFixtureR24(true);
        Source s=source(left,0),other=source(right,1);
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            tx(db,()->{
                schema(db,left,right);actionTables(db,s,other);
                observations(db,s,1,100,true);observations(db,other,1,100,false);begin(db,s,1);
                for(int k=0;k<4;k++)commitFinding(db,s,
                        FindingWorkR24AndroidTest.finding(s,"LOSS_STREAK",issue(25+k),100));
            });
            Finding f=fusion(db,s,other);
            tx(db,()->commitFinding(db,s,f));
            assertEquals(1L,count(db,FindingWorkR24.DEBT+" WHERE state='WAIT'"));
            tx(db,()->{
                db.execSQL("UPDATE r952_candidate SET state='RETIRED' WHERE candidate_id=?",new Object[]{other.parent});
                assertTrue(FindingWorkR24.resume(db,f.actionId,issue(1450),s,"",911));
                assertFalse(FindingWorkR24.resume(db,f.actionId,issue(1451),s,"",912));
            });
            assertEquals(1L,count(db,FindingWorkR24.DEBT+" WHERE state='QUARANTINE' AND reason='R24_PEER_LIFETIME_CHANGED'"));
            assertEquals(4L,count(db,FindingWorkR24.CHARGE));assertEquals(4L,count(db,"research_action_v2"));
        }
    }
    static void shortPeers(SQLiteDatabase db,int exclusive,int max){
        for(int i=1;i<=max;i++){
            if(i==exclusive)continue;
            String life=life(i);
            db.execSQL("INSERT INTO "+OBS+" VALUES(?,?,?,?,?,?,1,1,7,.3,1,?,?,1,?,2)",new Object[]{
                    h(life),life,life,"algorithm:short"+i,"short"+i,issue(1),h("l"+life),h("s"),h("r"+life)});
        }
    }
    static List<Trial> slice(SQLiteDatabase db,Source s,Scan scan,List<Member> roster){
        List<Trial> all=new ArrayList<>();
        for(Member member:roster.subList(0,Math.min(roster.size(),PAGE)))
            all.add(evaluate(db,s,member,scan,Collections.emptyMap(),LIMIT));
        return all;
    }
    static Scan commitPage(SQLiteDatabase db,Source s,Scan scan){
        List<Member> roster=page(db,s,scan);List<Trial> actual=slice(db,s,scan,roster);
        tx(db,()->{
            assertTrue(save(db,s,scan,actual,roster.size()==actual.size(),11));
            assertFalse(save(db,s,scan,actual,roster.size()==actual.size(),11));
        });
        return load(db,s);
    }
    @Test public void rankedOneSixteenSeventeenAndThirtyThreeAndSnapshotReopen()throws Exception{
        PeerFixtureR24 left=new PeerFixtureR24(false),right=new PeerFixtureR24(true);
        for(int rank:new int[]{1,16,17,33}){
            File file=File.createTempFile("peer-scan-",".db");
            Source source=source(left,0),peer=source(right,rank);
            Scan first;
            try{
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    tx(db,()->{
                        schema(db,left,right);observations(db,source,1,100,true);
                        observations(db,peer,1,100,false);shortPeers(db,rank,33);
                        begin(db,source,10);
                    });
                    Scan scan=load(db,source);assertNotNull(scan);
                    List<Member> roster=page(db,source,scan);
                    List<Trial> actual=slice(db,source,scan,roster);
                    db.beginTransaction();
                    try{assertTrue(save(db,source,scan,actual,false,11));}finally{db.endTransaction();}
                    assertEquals(0,load(db,source).visited);assertEquals(0,count(db,TRIAL));
                    first=commitPage(db,source,scan);assertFalse(first.done);assertEquals(PAGE,first.visited);
                    // Backdated row after the cut. Must not enter the frozen search.
                    tx(db,()->db.execSQL("INSERT INTO "+OBS+" VALUES(?,?,?,?,?,?,1,1,7,.3,1,?,?,1,?,2)",new Object[]{
                            h("late"),"late",life(51),"algorithm:late","late",issue(1),h("ll"),h("s"),h("late-r")}));
                }
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    Scan scan=load(db,source);assertNotNull(scan);assertEquals(first.chain,scan.chain);
                    for(int i=0;i<2;i++)scan=commitPage(db,source,scan);
                    assertTrue(scan.done);assertEquals(33,scan.visited);assertEquals(3,scan.pages);
                    assertEquals("rank "+rank,peer.life,scan.bestLife);
                    assertEquals(peer.key,scan.bestKey);assertEquals(32,count(db,TRIAL+" WHERE reason='INSUFFICIENT_HISTORY'"));
                    assertEquals(1,count(db,TRIAL+" WHERE n=100 AND reason='QUALIFIED_PEER'"));
                    Trial verified=evaluate(db,source,new Member(peer.life,peer.key),scan,Collections.emptyMap(),LIMIT);
                    assertNotNull(verified.reason,verified.selected);assertEquals(verified.proof,scan.bestProof);
                    assertEquals(100,verified.n);assertEquals(0,verified.loss,0);
                }
            }finally{SQLiteDatabase.deleteDatabase(file);}
        }
    }
    @Test public void rejectSameSourceMissingPairDuplicateLabelAndRevokedWinner(){
        PeerFixtureR24 left=new PeerFixtureR24(false),right=new PeerFixtureR24(true);
        Source s=source(left,0),other=source(right,1);
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            tx(db,()->{
                schema(db,left,right);observations(db,s,1,100,true);
                observations(db,other,1,99,false);begin(db,s,1);
            });
            Scan old=load(db,s);
            Member m=new Member(other.life,other.key);
            assertEquals("SAME_SOURCE",evaluate(db,s,new Member(other.life,s.key),old,Collections.emptyMap(),LIMIT).reason);
            assertEquals("INSUFFICIENT_HISTORY",evaluate(db,s,m,old,Collections.emptyMap(),LIMIT).reason);
            tx(db,()->observations(db,other,100,100,false));
            assertEquals("INSUFFICIENT_HISTORY",evaluate(db,s,m,old,Collections.emptyMap(),LIMIT).reason);
            Scan exhausted=commitPage(db,s,old);
            assertTrue(exhausted.done);assertTrue(exhausted.bestKey.isEmpty());
            s.hash=h("next-source");s.issue=issue(102);s.fingerprint=h("next-fingerprint");
            tx(db,()->begin(db,s,2));
            Scan newer=load(db,s);assertTrue(newer.cut>old.cut);
            db.beginTransaction();
            try{
                db.execSQL("UPDATE "+PREDRAW+" SET label_hash=(SELECT label_hash FROM "+PREDRAW
                        +" WHERE candidate_id=? AND target_issue=?) WHERE candidate_id=? AND target_issue=?",
                        new Object[]{right.id,issue(2),right.id,issue(1)});
                assertEquals("ORIGINAL_OR_LABEL_MISMATCH",evaluate(db,s,m,newer,Collections.emptyMap(),LIMIT).reason);
            }finally{db.endTransaction();}
            Scan winner=commitPage(db,s,newer);assertEquals(other.key,winner.bestKey);
            db.execSQL("UPDATE r952_candidate SET state='QUALITY_PRUNED' WHERE candidate_id=?",new Object[]{right.learner});
            Trial invalid=evaluate(db,s,m,winner,Collections.emptyMap(),LIMIT);
            assertEquals("RETIRED_OR_REVOKED",invalid.reason);
            tx(db,()->{assertTrue(retire(db,winner,invalid,3));assertFalse(retire(db,winner,invalid,4));});
            Scan finalScan=load(db,s);assertTrue(finalScan.done);assertTrue(finalScan.bestProof.isEmpty());
            assertEquals(1,count(db,"r24_peer_withdrawal"));
            assertEquals(1,count(db,TRIAL+" WHERE reason='QUALIFIED_PEER'"));
        }
        assertEquals("QUALIFIED_PEER",reason(100,.499,.45,.799));
        assertEquals("INSUFFICIENT_COMMON_TARGETS",reason(99,0,0,0));
        assertEquals("FEATURE_OVERLAP",reason(100,0,.45,.8));
        assertEquals("RESIDUAL_CORRELATION",reason(100,.5,.45,.1));
        assertEquals("JOINT_MISS",reason(100,0,.451,.1));
        assertEquals("UNDEFINED_COMPLEMENT",reason(100,Double.NaN,0,0));
    }
}
