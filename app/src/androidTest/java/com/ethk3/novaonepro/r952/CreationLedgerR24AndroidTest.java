package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.ModernFamilyFactoryCP12.registered;
import static com.ethk3.novaonepro.r952.CreationLedgerR24.*;
import static com.ethk3.novaonepro.r952.TrainingEvidenceR24.DEV;

/** Real CP12 compiler. Synthetic tapes exercise only equivalence on a common
 * development calendar. No comparison here represents independent outcomes. */
@RunWith(AndroidJUnit4.class)
public final class CreationLedgerR24AndroidTest {
    static void seed(SQLiteDatabase db)throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        db.beginTransaction();
        try{
            setupDatabase(db);sourceFile(app,db,40);atoms(app,db);
            assertEquals(40,appendPage(db,40,Long.MAX_VALUE));
            DevelopmentScreenR24.install(db);db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static CandidateAstR952 source(SQLiteDatabase db,int p,int n){
        long entry=number(db,"SELECT entry FROM "+INDEX+" WHERE position="+p+" AND ordinal="+n);
        return RuleDirectorR24.source(db,entry,p).ast;
    }
    static CandidateAstR952 lower(SQLiteDatabase db,String expression,CandidateAstR952 a,CandidateAstR952 b){
        Map<String,AtomSpecCP4> used=new TreeMap<>();
        for(CandidateAstR952 graph:new CandidateAstR952[]{a,b})for(AtomSpecCP4 spec:registered(db,graph))
            used.put(spec.atomId,spec);
        return ModernFamilyFactoryCP12.lowerR24(new RuleProgramR24(expression),a,b,new ArrayList<>(used.values()));
    }
    static GraphMeaningR24 meaning(SQLiteDatabase db,CandidateAstR952 ast){
        return new GraphMeaningR24(ast,registered(db,ast));
    }
    @Test public void commutationAndOrientationAreNotInterchangeable()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            seed(db);
            CandidateAstR952 a=source(db,1,1),b=source(db,1,2);
            GraphMeaningR24 ab=meaning(db,lower(db,"L R ADD",a,b));
            GraphMeaningR24 ba=meaning(db,lower(db,"L R ADD",b,a));
            assertEquals(ab.idea,ba.idea);assertEquals(ab.mechanism,ba.mechanism);
            assertEquals(ab.structure,ba.structure);assertEquals(ab.parameters,ba.parameters);
            GraphMeaningR24 minus=meaning(db,lower(db,"L R SUBTRACT",a,b));
            GraphMeaningR24 inverse=meaning(db,lower(db,"L R SUBTRACT",b,a));
            assertEquals(ab.idea,minus.idea);assertNotEquals(ab.mechanism,minus.mechanism);
            assertNotEquals(minus.parameters,inverse.parameters);assertTrue(minus.activeNodes>=3);
            assertTrue(minus.activeNodes<=minus.declaredNodes);
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    static DevelopmentScreenR24.Score score(int period,double top)throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        for(int i=0;i<120;i++){
            out.writeUTF(issue(10+i));out.writeUTF(sha("example"+i));
            for(int k=0;k<10;k++)out.writeDouble((k+10-i%period)%10<3?top:(1-3*top)/7);
            out.writeByte(i%10);
        }
        byte[] data=bytes.toByteArray();
        return new DevelopmentScreenR24.Score(data,TrainingCasCP12.hex(TrainingCasCP12.sha().digest(data)));
    }
    static void submit(SQLiteDatabase db,CandidateAstR952 graph,String k,String calendar,DevelopmentScreenR24.Score score){
        GraphMeaningR24 m=meaning(db,graph);
        tx(db,()->{
            db.execSQL("INSERT INTO "+DevelopmentScreenR24.PLAN+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                    sha(k),k,sha("data"),DEV,m.mechanism,graph.structuralHash,graph.position,score.first,score.last,calendar,DevelopmentScreenR24.POLICY});
            CreationLedgerR24.bind(db,sha(k),k,sha("data"),DEV,graph.structuralHash,m);
            score.insert(db,k,k,DEV,sha(k),sha("weights"+k),101);
        });
    }
    @Test public void comparesActionsAndScoresSeparatelyAndNeverAcrossCalendars()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            seed(db);
            CandidateAstR952 a=source(db,1,1),b=source(db,1,2),g=lower(db,"L R ADD",a,b);
            DevelopmentScreenR24.Score p=score(10,.21),q=score(10,.24);
            assertEquals(p.maskHash,q.maskHash);assertNotEquals(p.probabilityHash,q.probabilityHash);
            submit(db,g,"one","A",p);
            submit(db,lower(db,"L R MULTIPLY",a,b),"two","A",q);
            submit(db,g,"flat","A",score(1,.25));
            submit(db,g,"later","B",q);
            submit(db,g,"different","A",score(7,.24));
            assertEquals("REPEATED_ACTIONS",value(db,"SELECT result FROM "+TRACE+" WHERE artifact='two'"));
            assertEquals("one",value(db,"SELECT original FROM "+TRACE+" WHERE artifact='two'"));
            assertEquals("CONSTANT_ACTION",value(db,"SELECT result FROM "+TRACE+" WHERE artifact='flat'"));
            assertEquals(3,number(db,"SELECT count(*) FROM "+TRACE+" WHERE result='FIRST_ON_CALENDAR'"));
            assertThrows(RuntimeException.class,()->db.execSQL("UPDATE "+TRACE+" SET result='CERTIFIED'"));
            assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM "+FORM));
            assertThrows(RuntimeException.class,()->db.execSQL("INSERT OR REPLACE INTO "+FORM+" SELECT * FROM "+FORM));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    static GraphMeaningR24 fixed(CandidateAstR952 parent,List<AtomSpecCP4> specs,CandidateAstR952.Family family,int variant){
        CandidateAstR952 ast=ModernFamilyFactoryCP12.newFamilyFromParentCP12(parent,family,specs,Collections.emptyList(),variant);
        return new GraphMeaningR24(ast,specs);
    }
    @Test public void movingADigitWindowOrPositionChangesBindingsNotTheResearchQuestion()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            seed(db);
            CandidateAstR952 a=source(db,1,1),b=source(db,2,1);
            Context app=ApplicationProvider.getApplicationContext();
            List<AtomSpecCP4> bank=new ArrayList<>();
            try(BufferedReader r=new BufferedReader(new InputStreamReader(app.getAssets().open("cp4_atom_registry.jsonl"),"UTF-8"))){
                String line;
                while((line=r.readLine())!=null)if(line.contains("\"family\":\"FREQUENCY\"")
                        &&(line.contains("\"position\":1,")||line.contains("\"position\":2,"))
                        &&(line.contains("\"window\":50}")||line.contains("\"window\":120}")))
                    bank.add(AtomSpecCP4.fromAssetLine(line));
            }
            assertTrue(bank.size()>=40);
            CandidateAstR952.Family f0=CandidateAstR952.Family.FREQUENCY;
            GraphMeaningR24 base=fixed(a,bank,f0,0),other=fixed(b,bank,f0,1),longer=fixed(a,bank,f0,10);
            for(GraphMeaningR24 alias:new GraphMeaningR24[]{other,longer}){
                assertEquals(base.idea,alias.idea);assertEquals(base.mechanism,alias.mechanism);
                assertEquals(base.structure,alias.structure);assertNotEquals(base.parameters,alias.parameters);
            }
            GraphMeaningR24 cross=fixed(a,bank,CandidateAstR952.Family.TRANSITION,0);
            assertTrue(cross.declaredNodes>cross.activeNodes);
            assertNotEquals(base.idea,cross.idea);assertNotEquals(base.mechanism,cross.mechanism);
            assertNotEquals(base.structure,cross.structure);
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void unproductiveRuleChangesNextQuestionExactlyOnceAfterRestart()throws Exception{
        File f=file();RuleSearchR24.Proposal[] old=new RuleSearchR24.Proposal[1];
        try{
            try(SQLiteDatabase db=open(f)){
                seed(db);RuleSearchR24.Proposal p=RuleSearchR24.prepare(db,1);
                Ticket[] ref=new Ticket[1];
                tx(db,()->{
                    assertEquals("OPERATOR_READY",RuleSearchR24.commit(db,p,1));
                    enqueue(db,10);ref[0]=claim(db,11,RuleDirectorR24.mono());
                });
                Ticket t=ref[0];
                ModernSeedFactoryCP12.SeedRow a=RuleDirectorR24.source(db,t.left,1),b=RuleDirectorR24.source(db,t.right,1);
                CandidateAstR952 graph=RuleDirectorR24.lower(db,t,a,b);
                GraphMeaningR24 m=meaning(db,graph);
                tx(db,()->{
                    assertEquals("",RuleSearchR24.link(db,t,graph.structuralHash,m,a.hash,b.hash,12));
                    db.execSQL("UPDATE "+WORK+" SET ast_hash=?,ast=?,action_id='testAction' WHERE work_id=?",
                            new Object[]{graph.structuralHash,graph.canonical,t.work});
                    release(db,t,"REGISTERED","TEST_ONLY","fixtureTask",13,0);
                });
                old[0]=RuleSearchR24.prepare(db,14);
                submit(db,graph,"flat","A",score(1,.22));
                assertEquals(1,RuleReactionR24.next(db).id);
                assertEquals(p.design.question,RuleReactionR24.next(db).question);
                tx(db,()->assertEquals("STALE_SELECTION",RuleSearchR24.commit(db,old[0],101)));
                RuleSearchR24.Proposal next=RuleSearchR24.prepare(db,102);
                db.beginTransaction();
                try{
                    assertEquals("OPERATOR_READY",RuleSearchR24.commit(db,next,102));
                    assertEquals(0,RuleReactionR24.next(db).id);
                }finally{db.endTransaction();}
            }
            try(SQLiteDatabase db=open(f)){
                RuleSearchR24.Proposal next=RuleSearchR24.prepare(db,103);
                assertEquals(1,next.redirect);
                assertNotEquals(RuleReactionR24.next(db).question,next.design.question);
                tx(db,()->{
                    assertEquals("OPERATOR_READY",RuleSearchR24.commit(db,next,103));
                    assertEquals("STALE_SELECTION",RuleSearchR24.commit(db,next,104));
                    RuleReactionR24.request(db,"flat","CONSTANT_ACTION",105);
                });
                assertEquals(0,RuleReactionR24.next(db).id);
                assertEquals(1,number(db,"SELECT count(*) FROM "+RuleReactionR24.RECEIPT));
                assertEquals(1,number(db,"SELECT count(*) FROM "+RuleReactionR24.REQUEST));
                assertEquals(next.program.id,value(db,"SELECT rule FROM "+RuleReactionR24.RECEIPT));
                assertEquals(10,number(db,"SELECT count(*) FROM "+STREAM+" WHERE rule='"+next.program.id+"'"));
                assertEquals(1,number(db,"SELECT count(*) FROM "+WORK));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
