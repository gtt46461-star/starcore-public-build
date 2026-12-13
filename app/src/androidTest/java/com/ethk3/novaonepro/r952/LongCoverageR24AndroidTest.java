package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.LongScaleSummaryR80.*;
import static com.ethk3.novaonepro.r952.LongSummaryBindingsR80.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** Controlled contiguous permutations, not a harvested epoch or a future. */
@RunWith(AndroidJUnit4.class)
public final class LongCoverageR24AndroidTest {
    static final String FIXED=sha256("R24-test-epoch"),CLOCK="R24_TEST_SESSION";
    static final String SETTLED=DbHelper.TABLE_R36_SETTLEMENT_TASK,CANON=DbHelper.TABLE_R811_DRAW_CANONICAL;
    static List<Models.Draw> rows(){return CrossTrialR24AndroidTest.rows(461806L,false,false);}
    static String source(List<Models.Draw> rows){return rows.get(rows.size()-1).issue;}
    static String next(String source){return TargetIssueResolver.next(source).targetIssue;}
    static void timeline(SQLiteDatabase db,List<Models.Draw> rows){
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
        db.execSQL("INSERT INTO app_state VALUES('cp12_training_history_generation','1024',1)");
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER,draw_hash_v2 TEXT)");
        db.execSQL("CREATE TABLE "+CANON+"(target_issue TEXT PRIMARY KEY,status,canonical_draw_hash)");
        db.execSQL("CREATE TABLE "+SETTLED+"(target_issue TEXT PRIMARY KEY,status)");
        for(Models.Draw d:rows){
            String h=DrawHashR36.sha256V2(d);
            db.execSQL("INSERT INTO draws VALUES(?,0,?)",new Object[]{d.issue,h});
            db.execSQL("INSERT INTO "+CANON+" VALUES(?,'CONFIRMED_CANONICAL_DRAW',?)",new Object[]{d.issue,h});
            db.execSQL("INSERT INTO "+SETTLED+" VALUES(?,'COMPLETED')",new Object[]{d.issue});
        }
        db.execSQL("CREATE TABLE "+TOKEN+"(singleton INTEGER PRIMARY KEY,generation)");
        db.execSQL("INSERT INTO "+TOKEN+" VALUES(1,347)");
        db.execSQL("CREATE TABLE "+HEAD+"(singleton INTEGER PRIMARY KEY,epoch_hash,status)");
        db.execSQL("INSERT INTO "+HEAD+" VALUES(1,?,'ACTIVE')",new Object[]{FIXED});
        db.execSQL("CREATE TABLE "+EPOCH+"(epoch_hash TEXT PRIMARY KEY,first_issue,protocol_hash)");
        db.execSQL("CREATE TABLE "+SNAPSHOT+"(snapshot_hash TEXT PRIMARY KEY,epoch_hash,through_issue,prepared_at,payload_json,"
                +"UNIQUE(epoch_hash,through_issue))");
        db.execSQL("CREATE TABLE "+PUBLICATION+"(snapshot_hash TEXT PRIMARY KEY,through_issue,available_at,mode,clock_session,receipt_hash)");
        long start=TargetIssueResolver.sequenceOrdinalSU1(rows.get(0).issue)-43200;
        String first=TargetIssueResolver.fromSequenceOrdinalSU1(start);
        db.execSQL("INSERT INTO "+EPOCH+" VALUES(?,?,?)",new Object[]{FIXED,first,PROTOCOL});
        int[] permutation=new int[10];
        LongScaleCountsR80 counts=new LongScaleCountsR80();
        for(int i=0;i<43200;i++){
            for(int p=0;p<10;p++)permutation[p]=(p+i)%10;
            counts.append(start+i,permutation);
        }
        String chain=sha256(first);
        for(int i=0;i<rows.size();i++){
            Models.Draw d=rows.get(i);
            for(int p=0;p<10;p++)permutation[p]=d.numbers[p]-1;
            counts.append(start+43200+i,permutation);
            chain=sha256(chain+DrawHashR36.sha256V2(d));
            if(i<rows.size()-422)continue;
            String json=snapshotJson(FIXED,first,d.issue,i+1,chain,sha256("fixture"+chain),d.openTime+8,d.openTime+10,counts);
            String h=sha256(json);
            db.execSQL("INSERT INTO "+SNAPSHOT+" VALUES(?,?,?,?,?)",new Object[]{h,FIXED,d.issue,d.openTime+10,json});
            sealAvailability(db,h,d.openTime+15,"ORIGINAL_RETURN",CLOCK);
        }
    }
    static LongCandidateLifecycleR81.Coverage coverage(SQLiteDatabase db,CandidateAstR952 parent,List<Models.Draw> rows){
        return LongCandidateLifecycleR81.verifyCoverage(db,parent,FIXED,source(rows),rows,1024,347);
    }
    static CandidateCompilerR952.Program compiled(ModernFamilyFactoryCP12.Proposal child){
        return CandidateCompilerR952.compile(child.ast,child.ast.graphSpec.manifest,child.specs);
    }
    static void frozen(SQLiteDatabase db,CandidateAstR952 ast){
        db.execSQL("CREATE TABLE "+ResearchEvaluationRunR967.EVAL+"(structural_hash TEXT PRIMARY KEY)");
        db.execSQL("CREATE TABLE "+ResearchEvaluationRunR967.ALL+"(structural_hash TEXT PRIMARY KEY,ast TEXT)");
        db.execSQL("INSERT INTO "+ResearchEvaluationRunR967.EVAL+" VALUES(?)",new Object[]{ast.structuralHash});
        db.execSQL("INSERT INTO "+ResearchEvaluationRunR967.ALL+" VALUES(?,?)",new Object[]{ast.structuralHash,ast.canonical});
        registerFrozenSourcesR81(db,ast.structuralHash,Collections.singletonList(FIXED));
    }
    @Test public void usesAllOriginalClocksAndReopensPreciseFrozenSources()throws Exception{
        File f=file();
        List<Models.Draw> rows=rows();
        Models.Draw target=rows.get(599),prior=rows.get(598);
        List<AtomSpecCP4> atoms=CrossTrialR24AndroidTest.registry();
        CandidateAstR952 shortAst=CrossTrialR24AndroidTest.graph(atoms.get(0),atoms,true,false);
        LongRecipeR24 recipe=new LongRecipeR24(shortAst,Collections.singletonList(atoms.get(0)),FIXED,"L R ADD");
        CandidateCompilerR952.Program p=compiled(recipe.child);
        String freeze=recipe.child.ast.structuralHash;
        try{
            String identity,original;long n=0;
            // In the most recent 43,200 rows before the target, remove the
            // oldest 599 permutations. Recompute independently of the ring.
            for(int i=599;i<43200;i++)if(i%10==recipe.digit)n++;
            for(int i=0;i<599;i++)if(rows.get(i).numbers[0]-1==recipe.digit)n++;
            try(SQLiteDatabase db=open(f)){
                tx(db,()->{
                    LongCandidateLifecycleR81.schema(db);timeline(db,rows);
                    frozen(db,recipe.child.ast);
                });
                assertTrue(LongCandidateLifecycleR81.ready(db));
                LongCandidateLifecycleR81.Coverage proof=coverage(db,shortAst,rows);
                assertEquals(rows.get(178).issue,proof.firstSource);
                identity=proof.hash;
                Map<String,Frozen> captured=historical(db,p,target.issue,target.openTime);
                assertEquals(6,captured.size());
                int measured=0;
                for(Frozen ref:captured.values()){
                    TypedAtomMoleculeGraphR930.Value v=ref.value(1);
                    assertEquals(prior.issue,v.maxSourceIssue);
                    assertTrue(v.availableAtMs<target.openTime);
                    if(ref.ref.window==43200&&"FREQUENCY".equals(ref.ref.metric)){
                        assertEquals(n/43200d,v.get(0),0);measured++;
                    }
                }
                assertEquals(1,measured);
                original=StrictCanonicalJson.writeContext(canonicalObject(captured));
                assertEquals(original,StrictCanonicalJson.writeContext(canonicalObject(
                        fromCanonicalObject(StrictCanonicalJson.readContextObject(original)))));
            }
            try(SQLiteDatabase db=open(f)){
                assertEquals(identity,coverage(db,shortAst,rows).hash);
                assertEquals("",frozenDependencyReasonR81(db,freeze,target.issue));
                assertEquals(original,StrictCanonicalJson.writeContext(canonicalObject(historical(db,p,target.issue,target.openTime))));
                assertEquals("WAIT_LONG_HISTORICAL_SOURCE_LATE",assertThrows(DevelopmentProductionCP12.Wait.class,
                        ()->historical(db,p,target.issue,prior.openTime+15)).reason);
                String snapshot=value(db,"SELECT snapshot_hash FROM "+SNAPSHOT+" WHERE through_issue='"+prior.issue+"'");
                tx(db,()->{
                    db.execSQL("DELETE FROM "+PUBLICATION+" WHERE snapshot_hash=?",new Object[]{snapshot});
                    sealAvailability(db,snapshot,target.openTime,"RECOVERED_AVAILABLE_NOW",CLOCK);
                });
                assertEquals("WAIT_LONG_ORIGINAL_COVERAGE",assertThrows(DevelopmentProductionCP12.Wait.class,
                        ()->coverage(db,shortAst,rows)).reason);
                tx(db,()->db.execSQL("DELETE FROM "+PUBLICATION+" WHERE snapshot_hash=?",new Object[]{snapshot}));
                assertEquals("WAIT_LONG_ORIGINAL_SUMMARY",assertThrows(DevelopmentProductionCP12.Wait.class,
                        ()->historical(db,p,target.issue,target.openTime)).reason);
                assertEquals("WAIT_LONG_ORIGINAL_COVERAGE",assertThrows(DevelopmentProductionCP12.Wait.class,
                        ()->coverage(db,shortAst,rows)).reason);
                assertTrue(historical(db,CandidateCompilerR952.compile(shortAst,shortAst.graphSpec.manifest,
                        Collections.singletonList(atoms.get(0))),target.issue,target.openTime).isEmpty());
                // Remove just the middle scale and recompute *both* hashes.
                // A syntactically valid replacement must still fail as incomplete.
                Map<String,Object> body=new TreeMap<>(StrictCanonicalJson.readContextObject(
                        value(db,"SELECT payload_json FROM "+SNAPSHOT+" WHERE snapshot_hash='"+snapshot+"'")));
                List<Object> scales=new ArrayList<>(ModernSeedFactoryCP12.list(body.get("scales")));
                scales.remove(1);body.put("scales",scales);
                String changed=StrictCanonicalJson.writeContext(body);
                tx(db,()->{
                    db.execSQL("UPDATE "+SNAPSHOT+" SET snapshot_hash=?,payload_json=? WHERE snapshot_hash=?",
                            new Object[]{sha256(changed),changed,snapshot});
                    sealAvailability(db,sha256(changed),prior.openTime+15,"ORIGINAL_RETURN",CLOCK);
                });
                assertEquals("LONG_SNAPSHOT_SCALES",assertThrows(IllegalArgumentException.class,
                        ()->historical(db,p,target.issue,target.openTime)).getMessage());
                tx(db,()->db.execSQL("UPDATE "+HEAD+" SET status='REVOKED'"));
                assertEquals("LONG_SOURCE_EPOCH_INVALID",frozenDependencyReasonR81(db,freeze,target.issue));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
