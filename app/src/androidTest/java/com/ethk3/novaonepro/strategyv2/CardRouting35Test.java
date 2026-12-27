package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.CardLedgerR35;
import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CardChain35Test.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.file;

public final class CardRouting35Test {
    @Test public void guardAppliesBeforeNumericsAndOnlyPredecessorCanDriveSearch()throws Exception{
        var d=data(true);var split=SplitR27.of(d,null);
        File file=file();
        try(var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,split,null)){
            int emitted=0,requested=0;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                CardLedgerR35.ensure(db);
                Map<String,Object> report=new LinkedHashMap<>();
                var b=new CreationBudgetR31(123,CardStudyR35.units(8)-1,CardStudyR35.units(8)-1);
                var s=new CardStudyR35(new BoardGrowthR24(ctx,b,0,report),SOURCE,report);
                assertNull(s.advance(db));assertEquals(0,b.spentThisGeneration());
                assertTrue(JsonR27.write(report).contains("WAIT_BUDGET"));
            }
            String prior=null;
            for(int generation=0;generation<4;generation++)try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                Map<String,Object> report=new LinkedHashMap<>();
                var b=new CreationBudgetR31(123,1L<<40,1L<<32);
                var growth=new BoardGrowthR24(ctx,b,generation,report);
                var s=new CardStudyR35(growth,SOURCE,report);
                var page=s.advance(db);assertNotNull(JsonR27.write(report),page);
                assertEquals(CardStudyR35.units(8),b.studyCostR35());
                if(prior!=null)assertEquals(prior,page.header[12]);
                prior=(String)page.header[13];
                assertTrue(page.header[14].toString().matches("[a-f0-9]{64}"));
                var candidates=new ArrayList<EvolutionLoopR27.Pending>();
                if(generation==0)assertFalse(s.requested());
                if(s.requested()){
                    requested++;
                    PolicySpecR27 spec=s.commission();
                    if(spec!=null){
                        assertTrue(BirthGateR27.candidateContract(spec).ok);
                        assertTrue(spec.meta.parents.isEmpty());emitted++;
                        var p=new EvolutionLoopR27.Pending();
                        p.spec=spec;candidates.add(p);
                        try{CardStudyR35.checkDraft(report,Collections.emptyList(),ctx,generation);fail();}
                        catch(IllegalStateException expected){assertEquals("R35_CARD_DRAFT_MISSING",expected.getMessage());}
                    }
                }
                CardStudyR35.checkDraft(report,candidates,ctx,generation);
                var batch=new ResearchWriteQueueR27.Batch();
                page.append(batch);apply(db,batch,true);
                System.out.println("SYNTHETIC_CARD_SCHEDULE round="+(generation+1)+" result="+page.header[15]
                        +" changed="+page.header[17]+" requests="+requested+" emitted="+emitted+" net="+page.header[18]);
            }
            assertTrue(requested>0);assertTrue(emitted>0);
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var b=new CreationBudgetR31(123,1L<<40,1L<<32);Map<String,Object> stats=new TreeMap<>();
                assertNull(new CardStudyR35(new BoardGrowthR24(ctx,b,4,stats),SOURCE,stats).advance(db));
                assertEquals(0,b.spentThisGeneration());
                assertTrue(JsonR27.write(stats).contains("WAIT_FRESH_CALENDAR"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
