package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.TeacherTapeR24.*;
import static com.ethk3.novaonepro.r952.WindowClockR24.*;
import static com.ethk3.novaonepro.r952.CrossTrialR24AndroidTest.graph;
import static com.ethk3.novaonepro.r952.CrossTrialR24AndroidTest.registry;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

/** Controlled canonical revisions. All original legacy code, actual compiler
 * and feature bank. No authorizations, forecasting qualification or future data. */
@RunWith(AndroidJUnit4.class)
public final class TeacherTapeR24AndroidTest {
    static final String BASE="202612060401";
    static final long START=1796515260000L,NOW=START+121*60000L+8500L;
    static void tx(SQLiteDatabase db,Runnable job) {
        db.beginTransaction();
        try{job.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static void schema(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY, open_time INTEGER,fetch_time INTEGER,"+
                "first_seen_at INTEGER,n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,"+
                "n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER,draw_hash_v2 TEXT,dirty INTEGER)");
        db.execSQL("CREATE TABLE "+AUTH+"(target_issue TEXT PRIMARY KEY,evidence_hash TEXT,canonical_draw_hash TEXT,"+
                "status TEXT,conflict_count INTEGER,source_count INTEGER,updated_at INTEGER)");
        db.execSQL("CREATE TABLE "+TASK+"(target_issue TEXT)");
        db.execSQL("CREATE TABLE "+PRE+"(target_issue TEXT)");
        db.execSQL("CREATE TABLE "+REV+"(source_table TEXT,source_rowid INTEGER)");
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT)");
        db.execSQL("INSERT INTO app_state VALUES('cp12_training_history_generation','1'),('r343_rolling_canonical_epoch','1')");
        db.execSQL("CREATE TABLE research_action_v2(action_id TEXT PRIMARY KEY,proposal_json TEXT)");
        db.execSQL("CREATE TABLE research_atom_spec_v2(atom_id TEXT PRIMARY KEY,spec_hash TEXT,params_json TEXT,"+
                "output_type TEXT,min_history INTEGER,missing_policy TEXT,state TEXT)");
        tx(db,()->{WindowClockR24.attach(db);TeacherTapeR24.install(db);});
    }

    static void originals(SQLiteDatabase db,long start) {
        Random r=new Random(23);
        List<Integer> shifts=new ArrayList<>();
        for(int b=0;b<12;b++) {
            List<Integer> block=new ArrayList<>();
            for(int p=0;p<10;p++)block.add(p);
            Collections.shuffle(block,r);
            shifts.addAll(block);
        }
        shifts.add(1);shifts.add(2);
        for(int i=0;i<122;i++){
            Models.Draw d=new Models.Draw();
            d.issue=""+(202612060280L+i);d.openTime=start+i*60000L;d.fetchTime=d.openTime+10;
            for(int p=0;p<10;p++)d.numbers[p]=(shifts.get(i)+p)%10+1;
            String hash=DrawHashR36.sha256V2(d);
            List<Object> args=new ArrayList<>(Arrays.asList(d.issue,d.openTime,d.fetchTime,d.openTime+12L));
            for(int digit:d.numbers)args.add(digit);
            args.add(hash);
            db.execSQL("INSERT INTO draws VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,0)",args.toArray());
            db.execSQL("INSERT INTO "+AUTH+" VALUES(?,?,?,'CONFIRMED_CANONICAL_DRAW',0,1,?)",
                    new Object[]{d.issue,sha256("rev:"+d.issue+":"+shifts.get(i)),hash,d.openTime+18});
        }
    }

    static void catalog(SQLiteDatabase db)throws Exception {
        Context app=ApplicationProvider.getApplicationContext();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(
                app.getAssets().open("cp4_atom_registry.jsonl"),"UTF-8"))) {
            String record;
            while((record=in.readLine())!=null) {
                if(!record.contains("\"position\":1,"))continue;
                if(!record.contains("\"family\":\"FREQUENCY\"")&&!record.contains("\"family\":\"ENTROPY\"")&&
                        !record.contains("\"family\":\"OMISSION\""))continue;
                AtomSpecCP4 atom=AtomSpecCP4.fromAssetLine(record);
                db.execSQL("INSERT INTO research_atom_spec_v2 VALUES(?,?,?,?,?,?,'VALIDATED')",
                        new Object[]{atom.atomId,atom.specHash,atom.canonicalSpec,atom.outputType,
                                atom.minimumHistory,atom.missingPolicy});
            }
        }
    }

    static void predraw(CandidateCompilerR952.Program program,List<Models.Draw> calendar,int size,DevelopmentTrainerCP9.Row feature) {
        String target=calendar.get(size).issue;
        long freeze=calendar.get(size).openTime-5000;
        StringBuilder hash=new StringBuilder("R958_PIT_V2|").append(target);
        for(int i=size-1;i>=0;i--)hash.append('|').append(calendar.get(i).issue).append(':').append(calendar.get(i).numbersText());
        PITSnapshotContractR952 pit=PITSnapshotContractR952.fromFrozenHistory(target,calendar.subList(0,size),sha256(hash.toString()));
        pit.requireConsecutive();
        Map<String,TypedAtomMoleculeGraphR930.Value> atoms=new TreeMap<>();
        try(AtomWindowCP4 w=new AtomWindowCP4(RuntimeMemoryGuardR811.algorithmAtomMatrixBudget())){
            for(int i=0;i<size;i++)w.append(i,calendar.get(i).numbers[0]-1);
            for(TypedAtomMoleculeGraphR930.NodeSpec node:program.ast.graphSpec.nodes)
                if(node.kind==TypedAtomMoleculeGraphR930.NodeKind.ATOM)
                    atoms.put(node.qualifiedId(),FrozenCandidateAdapterR958.evaluateOriginalAtomR24(
                            program.specById(node.source),w,null,pit,freeze));
        }
        String context=sha256("PRE_LABEL|"+pit.snapshotHash+"|"+program.codeHash);
        TypedAtomMoleculeGraphR930.Evaluation evaluation=TypedAtomMoleculeGraphR930.evaluate(
                program.ast.graphSpec.typedGraph,new TypedAtomMoleculeGraphR930.FrozenInputs(target,freeze,context,atoms));
        int n=feature.valuesCopy().length;
        double[] std=new double[n];Arrays.fill(std,1d);
        double[] results=WorldFeatureComputationR974.frozenFeaturesCP12(program,evaluation,Collections.emptyList(),
                new double[n],std,target,pit.snapshotHash,context).values();
        assertEquals(2*n,results.length);
        for(int i=0;i<n;i++){
            assertEquals(feature.valuesCopy()[i],results[i],0);
            assertEquals(feature.presentCopy()[i]?1d:0d,results[n+i],0);
        }
    }
    @Test public void lessonSelectsAnActualCompiledChannelThenReopensFromTheOriginals()throws Exception {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);tx(db,()->originals(db,START));catalog(db);
            TeacherLessonR24 lesson=TeacherLessonR24.load(db,BASE,NOW);
            Choice choice=new Choice(lesson,1,WindowClockR24.read(db));
            CandidateAstR952 seed=graph(registry().get(0),registry(),true,false);
            CandidateAstR952.Family family=CandidateAstR952.Family.LINEAR;
            ModernFamilyFactoryCP12.Proposal control=ModernFamilyFactoryCP12.fromSeedR24(
                    db,seed,seed.structuralHash,family,0,null);
            ModernFamilyFactoryCP12.Proposal p=ModernFamilyFactoryCP12.fromSeedR24(
                    db,seed,seed.structuralHash,family,0,choice);
            CandidateAstR952 ast=p.ast;
            assertNotNull(choice.feature);
            assertEquals(control.ast.graphSpec.featureOutputIds.size()+1,ast.graphSpec.featureOutputIds.size());
            assertTrue(ast.graphSpec.featureOutputIds.contains(choice.feature));
            assertNotEquals(control.ast.structuralHash,ast.structuralHash);
            CandidateCompilerR952.Program actual=CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,p.specs);
            assertNotNull(actual);
            int column=ast.graphSpec.featureOutputIds.indexOf(choice.feature);
            List<Models.Draw> calendar=CrossTrialR24AndroidTest.rows(206L,false,false);
            try(DevelopmentInputCP9.Input input=CrossTrialR24AndroidTest.input(calendar);
                DevelopmentProductionCP12.FeatureAtomHistoryR79 cursor=
                        new DevelopmentProductionCP12.FeatureAtomHistoryR79(input,1,
                                RuntimeMemoryGuardR811.algorithmAtomMatrixBudget(),TrainingEvidenceR24.DEV)){
                DevelopmentTrainerCP9.Row feature=DevelopmentProductionCP12.probeRowR24(
                        actual,input,535,cursor,sha256("TEACHER_FEATURE_PROBE"));
                predraw(actual,calendar,535,feature);
                assertTrue(feature.presentCopy()[column]);
                assertNotEquals(0d,feature.valuesCopy()[column],0);
                System.out.println("R24_TEACHER_FEATURE id="+choice.feature+" digit="+choice.digit+
                        " value="+feature.valuesCopy()[column]+" ast="+ast.structuralHash+" lesson="+lesson.proof);
            }
            String action=sha256("TEACHER_PROPOSAL_TEST"),candidate="C";
            tx(db,()->{
                choice.insert(db,action,candidate,ast,NOW+10);
                db.execSQL("INSERT INTO research_action_v2 VALUES(?,?)",
                        new Object[]{action,description(choice,family.name())});
            });
            verify(db,action,candidate,ast,BASE,lesson.proof);
            // Consumer sees a pinned capsule, even after rolling retention.
            db.execSQL("DELETE FROM draws");
            verify(db,action,candidate,ast,BASE,lesson.proof);
            try{verify(db,action,candidate,control.ast,BASE,lesson.proof);fail();}
            catch(LegacyPrefixR24.Unavailable wrong){assertEquals("R24_PREFIX_MISSING_READER",wrong.reason);}
            db.execSQL("UPDATE research_action_v2 SET proposal_json='{}'");
            try{verify(db,action,candidate,ast,BASE,lesson.proof);fail();}
            catch(LegacyPrefixR24.Unavailable wrong){assertEquals("R24_PREFIX_PROPOSAL_READBACK",wrong.reason);}
            try{db.execSQL("UPDATE "+TABLE+" SET digit=5");fail();}
            catch(android.database.sqlite.SQLiteException immutable){
                assertTrue(immutable.toString(),immutable.toString().contains("TEACHER_FACTOR_IMMUTABLE"));
            }
        }
    }

    @Test public void lateRowsWrongLabelsAndConcurrentChangesCannotEarnConsumption()throws Exception {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);tx(db,()->originals(db,START));catalog(db);
            Choice choice=new Choice(TeacherLessonR24.load(db,BASE,NOW),1,WindowClockR24.read(db));
            CandidateAstR952 seed=graph(registry().get(0),registry(),true,false);
            CandidateAstR952 ast=ModernFamilyFactoryCP12.fromSeedR24(
                    db,seed,seed.structuralHash,CandidateAstR952.Family.LINEAR,0,choice).ast;
            tx(db,()->db.execSQL("INSERT INTO "+REV+"(source_table,source_rowid)VALUES('draws',1)"));
            try{tx(db,()->choice.insert(db,"action","candidate",ast,NOW+1));fail();}
            catch(DevelopmentProductionCP12.Wait expected){assertEquals("WAIT_TEACHER_SOURCE_CHANGED",expected.reason);}
            try(Cursor c=db.rawQuery("SELECT count(*) FROM "+TABLE,null)){
                assertTrue(c.moveToFirst());assertEquals(0,c.getInt(0));
            }
            db.execSQL("UPDATE "+AUTH+" SET updated_at=? WHERE target_issue=?",new Object[]{NOW,BASE});
            try{TeacherLessonR24.load(db,BASE,NOW);fail();}
            catch(LegacyPrefixR24.Unavailable expected){assertEquals("R24_PREFIX_NO_VISIBLE_HEAD",expected.reason);}
            db.execSQL("UPDATE "+AUTH+" SET updated_at=?,canonical_draw_hash=? WHERE target_issue=?",
                    new Object[]{NOW-1,sha256("unrelated"),BASE});
            try{TeacherLessonR24.load(db,BASE,NOW);fail();}
            catch(LegacyPrefixR24.Unavailable expected){assertEquals("R24_PREFIX_SOURCE_AUTHORITY",expected.reason);}
        }
    }

    @Test public void actualStudyOnlyAdmitsATimelyCanonicalSource(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            tx(db,()->originals(db,System.currentTimeMillis()-121*60000L-3000));
            Choice study=TeacherTapeR24.prepare(db,BASE,1,Long.MAX_VALUE);
            assertNotNull(study.reason,study.lesson);
            assertEquals("MEASURED",study.reason);
            assertEquals("WAIT_RESEARCH_BUDGET",TeacherTapeR24.prepare(db,BASE,1,0).reason);
            db.execSQL("UPDATE draws SET open_time=open_time-60000 WHERE issue=?",new Object[]{BASE});
            assertEquals("NO_TIMELY_DRAW_HEAD",TeacherTapeR24.prepare(db,BASE,1,Long.MAX_VALUE).reason);
        }
    }
}
