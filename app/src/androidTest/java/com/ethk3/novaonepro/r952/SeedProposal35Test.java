package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.Models;
import com.ethk3.novaonepro.SeedLedgerR35;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.util.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.file;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.open;
import static com.ethk3.novaonepro.r952.LongCoverageR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.SeedPrefix35Test.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.SeedRow;
import static org.junit.Assert.*;

/** Six synthetic incumbent graphs, pre-existing R24 pointer order, actual
 * RuleDirector proposal, then an independent CP9 numerical development fit. */
@RunWith(AndroidJUnit4.class)
public final class SeedProposal35Test {
    private static List<String> candidates(SQLiteDatabase db){
        List<String> out=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT candidate_id,ast,structural_hash,state,future_n,may_create_real"
                +" FROM r952_candidate ORDER BY candidate_id",null)){
            while(c.moveToNext())out.add(c.getString(0)+"|"+c.getString(1)+"|"+c.getString(2)
                    +"|"+c.getString(3)+"|"+c.getInt(4)+"|"+c.getInt(5));
        }
        return out;
    }

    @Test public void reopenExistingIndexProposeAndFitWithoutInventingBirth()throws Exception{
        List<Models.Draw> history=rows();
        File f=file();List<String> before;
        try(SQLiteDatabase db=open(f)){
            LongOpenR24AndroidTest.setupStore(db,history);
            tx(db,()->{
                for(int i=1;i<=6;i++){
                    CandidateAstR952 g=CreationLedgerR24AndroidTest.source(db,i,1);
                    db.execSQL("INSERT INTO r952_candidate VALUES(?,?,?,?,'','NURSERY',0,?,0,1)",
                            new Object[]{"prior-"+i,"prior-intent-"+i,g.canonical,g.structuralHash,source(history)});
                }
            });
            before=candidates(db);assertEquals(6,before.size());
            db.beginTransaction();
            try{legacyCheckpoint(db,40);db.setTransactionSuccessful();}finally{db.endTransaction();}
            SeedLedgerR35.ensure(db);
            assertThrows(DevelopmentProductionCP12.Wait.class,()->RuleDirectorR24.source(db,
                    number(db,"SELECT entry FROM "+INDEX+" WHERE position=1 AND ordinal=1"),1));
            restore(db,40);
            final Ticket[] take=new Ticket[1];
            tx(db,()->{
                assertEquals(0,appendPage(db,40,Long.MAX_VALUE));
                appendRule(db,new RuleProgramR24(RECIPES[0]),1);
                assertNotNull(enqueue(db,2));
                take[0]=claim(db,System.currentTimeMillis(),RuleDirectorR24.mono());
            });
            Ticket t=take[0];assertNotNull(t);
            SeedRow a=RuleDirectorR24.source(db,t.left,t.position),b=RuleDirectorR24.source(db,t.right,t.position);
            CandidateAstR952 g=RuleDirectorR24.lower(db,t,a,b);
            GraphMeaningR24 meaning=new GraphMeaningR24(g,ModernFamilyFactoryCP12.registered(db,g));
            db.beginTransaction();
            try{
                assertTrue(RuleDirectorR24.propose(db,t,g,meaning,a,b,source(history)));
                assertEquals(2,number(db,"SELECT count(*) FROM "+SeedLedgerR35.USE));
            }finally{db.endTransaction();}
            assertEquals(0,number(db,"SELECT count(*) FROM "+SeedLedgerR35.USE));
            assertEquals(0,number(db,"SELECT count(*) FROM research_action_v2"));
            tx(db,()->assertTrue(RuleDirectorR24.propose(db,t,g,meaning,a,b,source(history))));
        }
        try(SQLiteDatabase db=open(f)){
            SeedLedgerR35.ensure(db);
            assertEquals(before,candidates(db));
            assertEquals(1,number(db,"SELECT count(*) FROM research_action_v2 WHERE state='PROPOSED'"));
            assertEquals(2,number(db,"SELECT count(*) FROM r35_seed_proposal u JOIN r35_seed_link l ON l.seq=u.seq"
                    +" JOIN r35_seed_link h ON h.seq=u.through_seq JOIN r24_rule_work w ON w.action_id=u.action_id"
                    +" WHERE u.input_ast=l.ast_hash AND w.ast_hash=u.output_ast AND u.last_prefix=h.prefix AND u.through_seq=40"));
            Ticket[] task=new Ticket[1];
            tx(db,()->task[0]=claim(db,System.currentTimeMillis(),RuleDirectorR24.mono()));
            Ticket t=task[0];assertNotNull(t);assertNotNull(t.action);
            SeedRow a=RuleDirectorR24.source(db,t.left,t.position),b=RuleDirectorR24.source(db,t.right,t.position);
            CandidateAstR952 graph=RuleDirectorR24.lower(db,t,a,b);
            assertEquals(t.ast,graph.canonical);
            tx(db,()->SeedBindingR35.use(db,t.action,0,a,t.program,t.astHash,t.selection,1));
            assertThrows(IllegalArgumentException.class,()->tx(db,()->SeedBindingR35.use(db,t.action,0,b,
                    t.program,t.astHash,t.selection,1)));
            assertEquals(2,number(db,"SELECT count(*) FROM "+SeedLedgerR35.USE));
            LongOpenR24AndroidTest.Run fit=new LongOpenR24AndroidTest.Run(db,graph,
                    ModernFamilyFactoryCP12.registered(db,graph),history);
            assertEquals(300,fit.fit.train);assertEquals(420,fit.data.size());
            assertNotEquals(fit.fit.initial,fit.fit.weights);
            assertEquals(before,candidates(db));
            System.out.println("SYNTHETIC_CP9 action="+t.action+" protocol="+fit.protocol+" model="+fit.trained
                    +" steps="+fit.fit.steps+" train=300 validation=120 ce="+fit.fit.score.ce
                    +" developmentOnly=true registeredNew=0");
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
